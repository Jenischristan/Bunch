package com.bunch.data.remote

import android.util.Log
import com.bunch.data.formatDateHeader
import com.bunch.data.formatTime24
import com.bunch.workspace.MESSAGES_PAGE_SIZE
import com.bunch.workspace.MessageCursor
import com.bunch.workspace.MessagePage
import com.bunch.workspace.WorkspaceCommand
import com.bunch.workspace.WorkspaceEvent
import com.bunch.workspace.WorkspaceGateway
import com.bunch.workspace.WorkspaceResult
import com.bunch.workspace.WorkspaceSnapshot
import com.bunch.workspace.WorkspaceSyncResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import com.bunch.data.ChatMessage
import com.bunch.data.MsgStatus
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Phone
import io.github.jan.supabase.auth.status.SessionSource
import io.github.jan.supabase.auth.status.SessionStatus
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.postgrest.rpc
import io.github.jan.supabase.realtime.PostgresAction
import io.github.jan.supabase.realtime.RealtimeChannel
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.postgresChangeFlow
import io.github.jan.supabase.realtime.realtime
import io.github.jan.supabase.storage.UploadData
import io.github.jan.supabase.storage.storage
import io.ktor.utils.io.ByteReadChannel
import io.ktor.utils.io.streams.asInput
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.io.File
import java.io.IOException
import java.util.UUID
import java.time.Instant
import java.net.URI
import kotlin.time.Duration.Companion.seconds
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue



private data class WorkspaceRows(
    val profiles: List<ProfileDto>,
    val chats: List<ChatDto>,
    val members: List<ChatMemberDto>,
    val messages: List<MessageDto>,
    val reactions: List<ReactionDto>,
    val contacts: List<ContactDto>,
    val settingsRow: SettingsDto?,
    val devices: List<DeviceDto>,
    val blocks: List<BlockDto>,
    val presence: List<PresenceDto>,
    val deletedForMe: Set<String>,
    val hasMoreByChat: Map<String, Boolean>,
)

internal const val ATTACHMENT_BUCKET = "chat-attachments"
internal const val AVATAR_BUCKET = "avatars"

/**
 * How long a cold start waits for supabase-kt to restore the session before falling back to
 * the stored one. The SDK retries a failed refresh every 10s while the server is unreachable.
 */
private val SESSION_INIT_TIMEOUT = 2.seconds

/** Upper bound for one token refresh attempt; an unreachable host would wait for the connect timeout. */
private val REFRESH_TIMEOUT = 2.seconds

private val NON_DIGIT_REGEX = Regex("\\D")
private val SAFE_FILE_NAME_REGEX = Regex("[^A-Za-z0-9._-]")
private val UUID_REGEX = Regex("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$")

fun normalizePhoneE164(displayPhone: String): String = "+" + displayPhone.replace(NON_DIGIT_REGEX, "")

/** Thin, suspendable gateway to Supabase Auth / Postgrest / Storage / Realtime. */
class SupabaseWorkspaceAdapter(private val client: SupabaseClient) : WorkspaceGateway {
    @Volatile
    private var lastKnownUserId: String? = null

    internal fun rawClient(): SupabaseClient = client

    override suspend fun awaitSession(): String? {
        awaitAuth()
        return currentUserId()
    }

    @Volatile
    private var lastSupportHistory: Pair<String, List<ChatMessage>>? = null

    override suspend fun loadSupportHistory(): List<ChatMessage> {
        val meId = currentUserId() ?: error("Not signed in to Supabase")
        val loaded = loadSupportMessages()
        lastSupportHistory = meId to loaded
        return loaded
    }

    override suspend fun syncWorkspace(deviceKey: String?): WorkspaceSyncResult = coroutineScope {
        val meId = currentUserId()
        val snapshot = async { loadWorkspace(deviceKey) }
        val history = async {
            try {
                loadSupportHistory()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("SupabaseWorkspace", "Support history load failed; keeping previous copy", e)
                lastSupportHistory?.takeIf { it.first == meId }?.second.orEmpty()
            }
        }
        WorkspaceSyncResult(snapshot.await(), history.await())
    }

    override fun observeEvents(userIdToName: () -> Map<String, String>): Flow<WorkspaceEvent> = channelFlow {
        var refreshJob: Job? = null
        subscribeChanges(
            scope = this,
            onReconnect = { send(WorkspaceEvent.RefreshRequested) },
        ) { table, action ->
            val event = WorkspaceRealtimeRouter.route(
                table = table,
                action = action,
                activeChatId = null,
                currentUserId = currentUserId(),
                userIdToName = userIdToName(),
                nowMs = System.currentTimeMillis(),
            )
            when (event) {
                null -> Unit
                WorkspaceEvent.RefreshRequested -> {
                    // Coalesce bursts from related tables into a single Workspace sync.
                    refreshJob?.cancel()
                    refreshJob = launch {
                        delay(300)
                        send(WorkspaceEvent.RefreshRequested)
                    }
                }
                else -> send(event)
            }
        }
        awaitCancellation()
    }

    override suspend fun submit(command: WorkspaceCommand): WorkspaceResult? = applyCommand(command)


    suspend fun awaitAuth() {
        val auth = client.auth
        // supabase-kt blocks initialization while it retries a failed refresh (10s between
        // attempts) and, while it cannot reach the server, reports SessionStatus.RefreshFailure
        // — which makes currentSessionOrNull() and currentUserOrNull() return null. That must
        // never be read as a sign-out: a cold start offline would land on the login screen with
        // no way in and no access to the cached Workspace.
        withTimeoutOrNull(SESSION_INIT_TIMEOUT) { auth.awaitInitialization() }

        // The access token is short-lived (1 hour in local dev). After a cold start with an
        // expired token a single failed refresh must never be treated as a sign-out.
        val margin = 60.seconds
        repeat(4) { attempt ->
            val status = auth.sessionStatus.value
            if (status is SessionStatus.NotAuthenticated && status.isSignOut) return
            if (auth.currentSessionOrNull() == null) {
                runCatching { auth.loadFromStorage(true) }
            }
            val session = auth.currentSessionOrNull()
            if (session == null) {
                if (attempt < 3) delay(350L * (attempt + 1))
                return@repeat
            }
            val freshEnough = session.expiresAt > kotlin.time.Clock.System.now() + margin
            if (freshEnough && status !is SessionStatus.RefreshFailure) {
                lastKnownUserId = session.user?.id ?: lastKnownUserId
                runCatching { auth.startAutoRefreshForCurrentSession() }
                return
            }
            // Bounded: a request to an unreachable host can take the whole connect timeout.
            runCatching { withTimeoutOrNull(REFRESH_TIMEOUT) { auth.refreshCurrentSession() } }
            val refreshed = auth.currentSessionOrNull()
            if (refreshed != null && refreshed.expiresAt > kotlin.time.Clock.System.now() + margin) {
                lastKnownUserId = refreshed.user?.id ?: lastKnownUserId
                runCatching { auth.startAutoRefreshForCurrentSession() }
                return
            }
            if (attempt < 3) delay(350L * (attempt + 1))
        }
        restoreStoredSession()
    }

    /**
     * Puts the persisted session back into `SessionStatus.Authenticated` without touching the
     * network. The SDK keeps the stored session when a refresh fails for network reasons, it
     * just stops exposing it, so re-importing it (without auto refresh) is what keeps the
     * signed-in account — and therefore the cached Workspace — usable while offline.
     *
     * A real sign-out or a revoked session is left alone: both clear the stored session, so
     * there is nothing to restore.
     */
    private suspend fun restoreStoredSession() {
        val auth = client.auth
        when (val status = auth.sessionStatus.value) {
            is SessionStatus.Authenticated -> {
                lastKnownUserId = auth.currentUserOrNull()?.id ?: lastKnownUserId
                return
            }
            is SessionStatus.NotAuthenticated -> if (status.isSignOut) {
                lastKnownUserId = null
                return
            }
            else -> Unit
        }
        val stored = runCatching { auth.sessionManager.loadSessionOrNull() }.getOrNull() ?: return
        lastKnownUserId = stored.user?.id ?: lastKnownUserId
        runCatching {
            // Stop the SDK's failed-refresh retry loop from overwriting the restored status.
            auth.stopAutoRefreshForCurrentSession()
            auth.importSession(stored, autoRefresh = false, source = SessionSource.Storage)
        }
    }

    private fun isConfirmedSessionRevocation(error: Throwable): Boolean {
        var cur: Throwable? = error
        while (cur != null) {
            if (cur is IOException) return false
            cur = cur.cause
        }
        val rest = error as? RestException ?: return false
        if (rest.statusCode != 401 && rest.statusCode != 403) return false
        val detail = listOfNotNull(rest.error, rest.description, rest.message)
            .joinToString(" ")
            .lowercase()
        return detail.contains("session_not_found") ||
            detail.contains("session from session_id") ||
            detail.contains("user_not_found") ||
            detail.contains("user_banned") ||
            detail.contains("refresh_token_not_found") ||
            detail.contains("invalid_grant")
    }

    override suspend fun isSessionValid(): Boolean {
        val auth = client.auth
        val status = auth.sessionStatus.value
        if (status is SessionStatus.NotAuthenticated && status.isSignOut) {
            lastKnownUserId = null
            return false
        }
        val hasStored = runCatching { auth.sessionManager.loadSessionOrNull() != null }.getOrDefault(false)
        if (currentUserId() == null) {
            if (!hasStored) return false
            // SDK dropped the live session during a background refresh outage; restore locally.
            restoreStoredSession()
            return true
        }
        val session = auth.currentSessionOrNull()
        if (session != null && session.expiresAt <= kotlin.time.Clock.System.now() + 30.seconds) {
            // Try refreshing an expired access token before checking validity; if the server
            // is down or times out, keep the stored session alive for offline reading.
            val refreshAttempt = try {
                withTimeoutOrNull(REFRESH_TIMEOUT) {
                    auth.refreshCurrentSession()
                    true
                } ?: false
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (isConfirmedSessionRevocation(e)) {
                    lastKnownUserId = null
                    runCatching { auth.clearSession() }
                    runCatching { client.realtime.disconnect() }
                    ATTACHMENT_URL_CACHE.clear()
                    AVATAR_URL_CACHE.clear()
                    return false
                }
                false
            }
            if (!refreshAttempt) {
                restoreStoredSession()
                return true
            }
        }
        return try {
            val checked = withTimeoutOrNull(REFRESH_TIMEOUT) {
                auth.retrieveUserForCurrentSession(updateSession = false)
                true
            }
            if (checked == null) restoreStoredSession()
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (isConfirmedSessionRevocation(e)) {
                // Only explicit server-side revocation (e.g. removed from Manage devices)
                // clears the local session and signs this device out.
                lastKnownUserId = null
                runCatching { auth.clearSession() }
                runCatching { client.realtime.disconnect() }
                ATTACHMENT_URL_CACHE.clear()
                AVATAR_URL_CACHE.clear()
                false
            } else {
                // Server is unreachable, returning 5xx, or rejecting a stale token while
                // offline: keep the persisted session so cached chats stay readable.
                restoreStoredSession()
                true
            }
        }
    }

    override fun currentUserId(): String? {
        client.auth.currentUserOrNull()?.id?.let {
            lastKnownUserId = it
            return it
        }
        val status = client.auth.sessionStatus.value
        if (status is SessionStatus.NotAuthenticated && status.isSignOut) {
            lastKnownUserId = null
            return null
        }
        return lastKnownUserId
    }

    suspend fun updatePresence(online: Boolean, deviceKey: String? = null) {
        if (currentUserId() == null) return
        client.postgrest.rpc("update_presence", buildJsonObject {
            put("p_online", online)
            if (deviceKey != null) put("p_device_key", deviceKey)
        })
    }

    suspend fun registerDevice(deviceKey: String, name: String, subtitle: String) {
        if (currentUserId() == null) return
        client.postgrest.rpc("register_device", buildJsonObject {
            put("p_device_key", deviceKey)
            put("p_name", name)
            put("p_subtitle", subtitle)
        })
    }

    suspend fun markChatDelivered(chatId: String) {
        if (currentUserId() == null) return
        client.postgrest.rpc("mark_chat_delivered", buildJsonObject { put("p_chat_id", chatId) })
    }

    suspend fun signUp(
        phoneDisplay: String,
        password: String,
        meta: Map<String, String>,
    ): String {
        val data = buildJsonObject { meta.forEach { (k, v) -> put(k, v) } }
        val result = client.auth.signUpWith(Phone) {
            phone = normalizePhoneE164(phoneDisplay)
            this.password = password
            this.data = data
        }
        return result?.id ?: currentUserId() ?: error("Sign up did not return a user")
    }

    suspend fun signIn(phoneDisplay: String, password: String) {
        client.auth.signInWith(Phone) {
            phone = normalizePhoneE164(phoneDisplay)
            this.password = password
        }
    }

    suspend fun signOut() {
        // Clear presence while the auth session is still valid so the account
        // goes offline immediately instead of waiting for the staleness window.
        runCatching { updatePresence(false) }
        lastKnownUserId = null
        lastSupportHistory = null
        ATTACHMENT_URL_CACHE.clear()
        AVATAR_URL_CACHE.clear()
        try {
            client.auth.signOut()
        } catch (_: Exception) {
        }
        try {
            client.realtime.disconnect()
        } catch (_: Exception) {
        }
    }

    suspend fun checkPhoneRegistered(phoneDisplay: String): Boolean =
        client.postgrest.rpc(
            "check_phone_registered",
            buildJsonObject { put("p_phone", normalizePhoneE164(phoneDisplay)) },
        ).decodeAs<Boolean>()

    suspend fun isUsernameAvailable(username: String): Boolean =
        client.postgrest.rpc(
            "username_available",
            buildJsonObject { put("p_username", username.trim().lowercase()) },
        ).decodeAs<Boolean>()

    suspend fun lookupProfile(query: String): ProfileLookupDto? {
        val profile = client.postgrest.rpc(
            "lookup_profile",
            buildJsonObject { put("p_query", query) },
        ).decodeSingleOrNull<ProfileLookupDto>() ?: return null
        return profile.copy(avatar_url = signAvatarUrl(profile.avatar_url))
    }

    suspend fun redeemRecoveryCode(phoneDisplay: String, code: String, newPassword: String): String =
        client.postgrest.rpc(
            "redeem_recovery_code",
            buildJsonObject {
                put("p_phone", normalizePhoneE164(phoneDisplay))
                put("p_code", code)
                put("p_new_password", newPassword)
            },
        ).decodeAs<String>()

    suspend fun rotateRecoveryCode(): String =
        client.postgrest.rpc("rotate_recovery_code", JsonObject(emptyMap())).decodeAs<String>()

    suspend fun changePassword(currentPassword: String, newPassword: String) {
        val phone = client.auth.currentUserOrNull()?.phone
            ?: error("Current phone is unavailable")
        client.auth.signInWith(Phone) {
            this.phone = normalizePhoneE164(phone)
            password = currentPassword
        }
        client.auth.updateUser { password = newPassword }
    }

    suspend fun changePhone(newPhoneDisplay: String) {
        client.postgrest.rpc(
            "change_my_phone",
            buildJsonObject { put("p_phone_display", newPhoneDisplay) },
        )
        client.auth.refreshCurrentSession()
    }

    suspend fun deleteMyAccount() {
        client.postgrest.rpc("delete_my_account", JsonObject(emptyMap()))
        signOut()
    }

    suspend fun loadWorkspace(currentDeviceKey: String? = null): WorkspaceSnapshot {
        val meId = currentUserId() ?: error("Not signed in to Supabase")
        // Run independent PostgREST queries concurrently: over the internet this
        // turns the sequential round trips into a single round trip.
        val rows = coroutineScope {
            val profilesDeferred = async { client.postgrest["visible_profiles"].select().decodeList<ProfileDto>() }
            val chatsDeferred = async { client.postgrest["chats"].select().decodeList<ChatDto>() }
            val membersDeferred = async { client.postgrest["chat_members"].select().decodeList<ChatMemberDto>() }
            val contactsDeferred = async { client.postgrest["contacts"].select().decodeList<ContactDto>() }
            val settingsDeferred = async {
                client.postgrest["user_settings"].select { filter { eq("user_id", meId) } }
                    .decodeSingleOrNull<SettingsDto>()
            }
            val devicesDeferred = async { client.postgrest["user_devices"].select().decodeList<DeviceDto>() }
            val blocksDeferred = async { client.postgrest["user_blocks"].select().decodeList<BlockDto>() }
            val presenceDeferred = async { client.postgrest["user_presence"].select().decodeList<PresenceDto>() }
            val deletedDeferred = async {
                try {
                    client.postgrest["deleted_messages"].select {
                        filter { eq("user_id", meId) }
                    }.decodeList<DeletedMessageDto>().map { it.message_id }.toSet()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w("SupabaseWorkspace", "Failed to load deleted_messages", e)
                    emptySet()
                }
            }

            val members = membersDeferred.await()
            val myChatIds = members.filter { it.user_id == meId && !it.is_hidden }
                .map { it.chat_id }.distinct()
            // PostgREST caps a single response at max_rows = 1000. Fetching every
            // message oldest-first dropped the newest ones past that cap, so load
            // the newest bounded page per chat and page older ones on scroll.
            val gate = Semaphore(8)
            val pages = myChatIds.map { chatId ->
                async {
                    gate.withPermit {
                        val latest = client.postgrest["messages"].select {
                            filter { eq("chat_id", chatId) }
                            order("created_at", Order.DESCENDING)
                            order("id", Order.DESCENDING)
                            limit(MESSAGES_PAGE_SIZE + 1L)
                        }.decodeList<MessageDto>()
                        chatId to (latest.take(MESSAGES_PAGE_SIZE).asReversed() to (latest.size > MESSAGES_PAGE_SIZE))
                    }
                }
            }.awaitAll().toMap()
            val messages = pages.values.flatMap { it.first }
            val hasMoreByChat = pages.mapValues { it.value.second }

            WorkspaceRows(
                profiles = profilesDeferred.await(),
                chats = chatsDeferred.await(),
                members = members,
                messages = messages,
                reactions = loadReactionsForMessages(messages.map { it.id }),
                contacts = contactsDeferred.await(),
                settingsRow = settingsDeferred.await(),
                devices = devicesDeferred.await(),
                blocks = blocksDeferred.await(),
                presence = presenceDeferred.await(),
                deletedForMe = deletedDeferred.await(),
                hasMoreByChat = hasMoreByChat,
            )
        }

        return RemoteWorkspaceMapper.map(
            meId = meId,
            profiles = hydrateProfileAvatars(rows.profiles),
            chats = hydrateChatAvatars(rows.chats),
            members = rows.members,
            messages = hydrateAttachmentUrls(rows.messages),
            reactions = rows.reactions,
            contacts = rows.contacts,
            settingsRow = rows.settingsRow,
            devices = rows.devices,
            blocks = rows.blocks,
            presence = rows.presence,
            hiddenMessageIds = rows.deletedForMe,
            currentDeviceKey = currentDeviceKey,
            hasMoreByChat = rows.hasMoreByChat,
        )
    }

    /** Loads the next older page using the (created_at, id) keyset of the oldest loaded row. */
    override suspend fun loadOlderMessages(
        chatId: String,
        before: MessageCursor,
        userIdToName: () -> Map<String, String>,
        limit: Int,
    ): MessagePage {
        val meId = currentUserId() ?: error("Not signed in to Supabase")
        val pageSize = limit.coerceIn(1, MESSAGES_PAGE_SIZE)
        val clearedAt = client.postgrest["chat_members"].select {
            filter { eq("chat_id", chatId); eq("user_id", meId) }
        }.decodeSingleOrNull<ChatMemberDto>()?.cleared_at
        val rows = client.postgrest["messages"].select {
            filter {
                eq("chat_id", chatId)
                or {
                    lt("created_at", before.createdAt)
                    and {
                        eq("created_at", before.createdAt)
                        lt("id", before.id)
                    }
                }
            }
            order("created_at", Order.DESCENDING)
            order("id", Order.DESCENDING)
            limit(pageSize + 1L)
        }.decodeList<MessageDto>()
        val hasMore = rows.size > pageSize
        val clearedMs = clearedAt?.let(::parseTimestamp)
        val visible = rows.take(pageSize).asReversed().let { page ->
            if (clearedMs == null) page else page.filter { m ->
                val ms = parseTimestamp(m.created_at)
                ms == null || ms > clearedMs
            }
        }
        if (visible.isEmpty()) return MessagePage(emptyList(), hasMore)
        val hydrated = hydrateAttachmentUrls(visible)
        val reactions = loadReactionsForMessages(hydrated.map { it.id })
        val names = userIdToName()
        val nowMs = System.currentTimeMillis()
        return MessagePage(
            messages = hydrated.map { dto ->
                dto.toChatMessage(
                    meId = meId,
                    senderName = dto.sender_id?.let { names[it] }.orEmpty(),
                    userIdToName = names,
                    nowMs = nowMs,
                    reactions = reactions.filter { it.message_id == dto.id },
                )
            },
            hasMore = hasMore,
        )
    }

    /** Reactions are queried in small chunks so a busy chat can't hit `max_rows`. */
    private suspend fun loadReactionsForMessages(messageIds: List<String>): List<ReactionDto> {
        if (messageIds.isEmpty()) return emptyList()
        return coroutineScope {
            messageIds.chunked(50).map { chunk ->
                async {
                    client.postgrest["message_reactions"].select {
                        filter { isIn("message_id", chunk) }
                    }.decodeList<ReactionDto>()
                }
            }.awaitAll().flatten()
        }
    }

    /** Signs only paths whose cached URL is missing or close to expiry. */
    private suspend fun signFreshPaths(
        paths: List<String>,
        bucket: String,
        cache: SignedUrlCache,
        ttlSeconds: Int,
        label: String,
    ) {
        if (paths.isEmpty()) return
        cache.syncOwner(currentUserId())
        val missing = paths.filter { cache.freshUrl(it) == null }.distinct()
        missing.chunked(50).forEach { chunk ->
            try {
                client.storage[bucket]
                    .createSignedUrls(ttlSeconds.seconds, chunk)
                    .forEach { cache.remember(it.path, it.signedURL) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("SupabaseWorkspace", "Failed to sign $label URLs chunk", e)
            }
        }
    }

    /** Refresh signed URLs for stored attachments as their 30-day links approach expiry. */
    private suspend fun hydrateAttachmentUrls(messages: List<MessageDto>): List<MessageDto> {
        val paths = messages.mapNotNull { m -> RemoteJson.storagePath(m.file) }
        if (paths.isEmpty()) return messages
        signFreshPaths(paths, ATTACHMENT_BUCKET, ATTACHMENT_URL_CACHE, 30 * 24 * 3600, "attachment")
        return messages.map { m ->
            val p = RemoteJson.storagePath(m.file)
            val url = p?.let { ATTACHMENT_URL_CACHE.freshUrl(it) ?: ATTACHMENT_URL_CACHE.anyUrl(it) }
                ?: RemoteJson.decodeFile(m.file)?.uriString
            if (url != null) m.copy(file = RemoteJson.withSignedUrl(m.file, url)) else m
        }
    }

    /** Sign permitted avatar objects; private storage RLS is the authority for access. */
    private suspend fun hydrateProfileAvatars(profiles: List<ProfileDto>): List<ProfileDto> {
        val paths = profiles.mapNotNull { avatarStoragePath(it.avatar_url) }
        signFreshPaths(paths, AVATAR_BUCKET, AVATAR_URL_CACHE, 10 * 60, "avatar")
        return profiles.map { profile ->
            val path = avatarStoragePath(profile.avatar_url)
            val url = path?.let { AVATAR_URL_CACHE.freshUrl(it) ?: AVATAR_URL_CACHE.anyUrl(it) }
            if (url != null) profile.copy(avatar_url = url) else profile
        }
    }

    /** Sign permitted group avatar objects; private storage RLS is the authority for access. */
    private suspend fun hydrateChatAvatars(chats: List<ChatDto>): List<ChatDto> {
        val paths = chats.flatMap { chat -> chat.avatar_refs.mapNotNull(::avatarStoragePath) }
        if (paths.isEmpty()) return chats
        signFreshPaths(paths, AVATAR_BUCKET, AVATAR_URL_CACHE, 10 * 60, "group avatar")
        return chats.map { chat ->
            if (chat.avatar_refs.isEmpty()) {
                chat
            } else {
                chat.copy(
                    avatar_refs = chat.avatar_refs.map { ref ->
                        val path = avatarStoragePath(ref)
                        path?.let { AVATAR_URL_CACHE.freshUrl(it) ?: AVATAR_URL_CACHE.anyUrl(it) } ?: ref
                    },
                )
            }
        }
    }

    private suspend fun signAvatarUrl(rawUrl: String?): String? {
        val path = avatarStoragePath(rawUrl) ?: return rawUrl
        AVATAR_URL_CACHE.syncOwner(currentUserId())
        AVATAR_URL_CACHE.freshUrl(path)?.let { return it }
        return try {
            client.storage[AVATAR_BUCKET]
                .createSignedUrls((10 * 60).seconds, listOf(path))
                .firstOrNull()?.signedURL
                ?.also { AVATAR_URL_CACHE.remember(path, it) }
                ?: AVATAR_URL_CACHE.anyUrl(path)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("SupabaseWorkspace", "Failed to sign avatar URL", e)
            AVATAR_URL_CACHE.anyUrl(path)
        }
    }

    /** Extract the object path from either the old public URL or a stored path. */
    private fun avatarStoragePath(rawUrl: String?): String? {
        val value = rawUrl?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val uri = runCatching { URI(value) }.getOrNull() ?: return null
        if (uri.scheme.isNullOrEmpty()) {
            val path = uri.path ?: value
            return path.trimStart('/').takeIf { '/' in it }
        }
        val path = uri.path ?: return null
        val markers = listOf("/object/public/avatars/", "/object/sign/avatars/")
        val marker = markers.firstOrNull { it in path }
        return marker?.let { path.substringAfter(it).takeIf { objectPath -> objectPath.isNotBlank() } }
    }

    @kotlinx.serialization.Serializable
    private data class DeletedMessageDto(val message_id: String)

    @kotlinx.serialization.Serializable
    private data class SupportMessageDto(
        val id: String,
        val user_id: String,
        val thread: String = "support",
        val body: String = "",
        val meta: JsonObject? = null,
        val created_at: String = "",
    )

    private fun supportMessageToUi(dto: SupportMessageDto, dateHeader: String? = null): ChatMessage {
        val ms = parseTimestamp(dto.created_at) ?: System.currentTimeMillis()
        val kind = dto.meta?.get("kind")?.jsonPrimitive?.content.orEmpty()
        val fromBunch = kind in setOf("new_device_login", "device_verification_prompt", "device_trusted")
        return ChatMessage(
            id = dto.id,
            dateHeader = dateHeader,
            isMe = !fromBunch,
            sender = if (fromBunch) "Bunch" else "",
            text = dto.body,
            time = formatTime24(ms),
            status = MsgStatus.SENT,
            isSecurityAlert = kind == "new_device_login",
            createdAt = dto.created_at,
        )
    }

    suspend fun loadSupportMessages(): List<ChatMessage> {
        val meId = currentUserId() ?: error("Not signed in to Supabase")
        val rows = client.postgrest["support_messages"].select {
            filter { eq("user_id", meId); eq("thread", "support") }
            order("created_at", Order.DESCENDING)
            limit(1000)
        }.decodeList<SupportMessageDto>().asReversed()
        var prevHeader: String? = null
        return rows.map { row ->
            val header = parseTimestamp(row.created_at)?.let { formatDateHeader(it) }
            val ui = supportMessageToUi(row, if (header != prevHeader) header else null)
            prevHeader = header
            ui
        }
    }

    suspend fun sendSupportMessage(
        text: String,
        thread: String = "support",
        meta: JsonObject? = null,
    ): ChatMessage {
        val meId = currentUserId() ?: error("Not signed in to Supabase")
        val id = UUID.randomUUID().toString()
        val inserted = client.postgrest["support_messages"].insert(
            buildJsonObject {
                put("id", id)
                put("user_id", meId)
                put("thread", thread)
                put("body", text)
                if (meta != null) put("meta", meta)
            },
        ) {
            select()
        }.decodeSingleOrNull<SupportMessageDto>()
        return supportMessageToUi(
            inserted ?: SupportMessageDto(id, meId, thread, text, meta, Instant.now().toString()),
        )
    }

    suspend fun deleteSupportMessage(messageId: String) {
        client.postgrest["support_messages"].delete {
            filter { eq("id", messageId) }
            filter { eq("user_id", currentUserId().orEmpty()) }
        }
    }

    suspend fun updateProfile(updates: Map<String, String?>) {
        val body = buildJsonObject {
            updates.forEach { (k, v) -> if (v == null) put(k, kotlinx.serialization.json.JsonNull) else put(k, v) }
        }
        client.postgrest.rpc("update_my_profile", buildJsonObject { put("p_updates", body) })
    }

    suspend fun updateSettings(updates: Map<String, kotlinx.serialization.json.JsonElement>) {
        client.postgrest["user_settings"].upsert(
            listOf(
                buildJsonObject {
                    put("user_id", currentUserId().orEmpty())
                    updates.forEach { (k, v) -> put(k, v) }
                },
            ),
        )
    }

    suspend fun saveContact(contact: ContactDto) {
        val meId = currentUserId() ?: error("Not signed in")
        val scoped = contact.copy(owner_id = meId)
        val existingByLinkedUser = scoped.contact_id?.let { cid ->
            client.postgrest["contacts"].select {
                filter {
                    eq("owner_id", meId)
                    eq("contact_id", cid)
                }
                limit(1)
            }.decodeSingleOrNull<ContactDto>()
        }
        if (existingByLinkedUser != null) {
            client.postgrest["contacts"].update(
                body = buildJsonObject {
                    put("display_name", scoped.display_name)
                    if (scoped.username != null) put("username", scoped.username)
                    if (scoped.phone != null) put("phone", scoped.phone)
                },
            ) {
                filter {
                    eq("id", existingByLinkedUser.id)
                    eq("owner_id", meId)
                }
            }
            return
        }
        client.postgrest["contacts"].upsert(scoped) {
            onConflict = "id"
        }
    }

    suspend fun updateContactName(contactId: String, displayName: String) {
        val meId = currentUserId() ?: return
        client.postgrest["contacts"].update(
            body = buildJsonObject { put("display_name", displayName) },
        ) {
            filter {
                eq("id", contactId)
                eq("owner_id", meId)
            }
        }
    }

    suspend fun updateContactDisplayName(oldName: String, newName: String) {
        val meId = currentUserId() ?: return
        client.postgrest["contacts"].update(
            body = buildJsonObject { put("display_name", newName) },
        ) {
            filter { eq("owner_id", meId) }
            filter { eq("display_name", oldName) }
        }
    }

    suspend fun deleteContact(contactId: String) {
        val meId = currentUserId() ?: return
        client.postgrest["contacts"].delete {
            filter {
                eq("id", contactId)
                eq("owner_id", meId)
            }
        }
    }

    suspend fun replaceBlockedNames(names: List<String>) {
        val meId = currentUserId() ?: return
        val desired = names.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        val desiredLower = desired.map { it.lowercase() }.toSet()
        val existing = client.postgrest["user_blocks"].select {
            filter { eq("owner_id", meId) }
        }.decodeList<BlockDto>()
        val existingLower = existing.map { it.name.lowercase() }.toSet()
        val toAdd = desired.filter { it.lowercase() !in existingLower }
        if (toAdd.isNotEmpty()) {
            // Best-effort resolve profile_id so server-side push blocking matches by UUID too.
            val profileIdByName = buildMap {
                runCatching {
                    client.postgrest["visible_profiles"].select().decodeList<ProfileDto>()
                        .forEach { p ->
                            if (p.full_name.isNotBlank()) put(p.full_name.lowercase(), p.id)
                            if (p.username.isNotBlank()) put(p.username.lowercase(), p.id)
                        }
                }
                runCatching {
                    client.postgrest["contacts"].select {
                        filter { eq("owner_id", meId) }
                    }.decodeList<ContactDto>().forEach { c ->
                        if (c.contact_id != null && c.display_name.isNotBlank()) {
                            put(c.display_name.lowercase(), c.contact_id)
                        }
                    }
                }
            }
            // Insert new blocks before removing old ones so a failed insert never unblocks everyone.
            client.postgrest["user_blocks"].insert(
                toAdd.map { name ->
                    buildJsonObject {
                        put("owner_id", meId)
                        put("name", name)
                        profileIdByName[name.lowercase()]?.let { put("profile_id", it) }
                    }
                },
            )
        }
        val toRemove = existing.filter { it.name.lowercase() !in desiredLower }
        for (block in toRemove) {
            client.postgrest["user_blocks"].delete {
                filter {
                    eq("owner_id", meId)
                    eq("name", block.name)
                }
            }
        }
    }

    suspend fun deleteDevice(deviceKey: String) {
        // RPC removes the row and revokes the GoTrue session belonging to that
        // device, so it cannot simply re-register on its next heartbeat.
        client.postgrest.rpc("delete_device", buildJsonObject { put("p_device_key", deviceKey) })
    }

    suspend fun updateChatPrefs(chatId: String, updates: Map<String, kotlinx.serialization.json.JsonElement>) {
        val body = buildJsonObject { updates.forEach { (k, v) -> put(k, v) } }
        client.postgrest["chat_members"].update(body = body) {
            filter { eq("chat_id", chatId) }
            filter { eq("user_id", currentUserId().orEmpty()) }
        }
    }

    suspend fun markChatRead(chatId: String) {
        client.postgrest.rpc("mark_chat_read", buildJsonObject { put("p_chat_id", chatId) })
    }

    suspend fun markAllChatsRead() {
        client.postgrest.rpc("mark_all_chats_read", JsonObject(emptyMap()))
    }

    suspend fun markChatUnread(chatId: String, count: Int = 1) {
        client.postgrest.rpc(
            "mark_chat_unread",
            buildJsonObject {
                put("p_chat_id", chatId)
                put("p_count", count)
            },
        )
    }

    suspend fun createDirectChat(otherUserId: String, localChatId: String? = null): String {
        val params = buildJsonObject {
            put("p_other_user_id", otherUserId)
            if (localChatId != null && isUuid(localChatId)) put("p_id", localChatId)
        }
        return client.postgrest.rpc("get_or_create_direct_chat", params).decodeAs<String>()
    }

    suspend fun createGroupChat(
        id: String,
        name: String,
        memberIds: List<String>,
        avatarRefs: List<String> = emptyList(),
        description: String = "",
    ): String = client.postgrest.rpc(
        "create_group_chat",
        buildJsonObject {
            put("p_id", id)
            put("p_name", name)
            put("p_description", description)
            put("p_member_ids", memberIds.map { kotlinx.serialization.json.JsonPrimitive(it) }.let {
                kotlinx.serialization.json.JsonArray(it)
            })
            put("p_avatar_refs", avatarRefs.map { kotlinx.serialization.json.JsonPrimitive(it) }.let {
                kotlinx.serialization.json.JsonArray(it)
            })
        },
    ).decodeAs<String>()

    suspend fun addChatMembers(chatId: String, userIds: List<String>) {
        client.postgrest.rpc(
            "add_chat_members",
            buildJsonObject {
                put("p_chat_id", chatId)
                put("p_user_ids", kotlinx.serialization.json.JsonArray(userIds.map {
                    kotlinx.serialization.json.JsonPrimitive(it)
                }))
            },
        )
    }

    suspend fun removeChatMember(chatId: String, userId: String) {
        client.postgrest.rpc(
            "remove_chat_member",
            buildJsonObject {
                put("p_chat_id", chatId)
                put("p_user_id", userId)
            },
        )
    }

    suspend fun setChatAdmin(chatId: String, userId: String, isAdmin: Boolean) {
        client.postgrest.rpc(
            "set_chat_admin",
            buildJsonObject {
                put("p_chat_id", chatId)
                put("p_user_id", userId)
                put("p_is_admin", isAdmin)
            },
        )
    }

    suspend fun updateChatDetails(
        chatId: String,
        name: String? = null,
        avatarRefs: List<String>? = null,
        description: String? = null,
    ) {
        client.postgrest.rpc(
            "update_chat_details",
            buildJsonObject {
                put("p_chat_id", chatId)
                if (name != null) put("p_name", name)
                if (avatarRefs != null) {
                    put("p_avatar_refs", kotlinx.serialization.json.JsonArray(avatarRefs.map {
                        kotlinx.serialization.json.JsonPrimitive(it)
                    }))
                }
                if (description != null) put("p_description", description)
            },
        )
    }

    suspend fun sendMessage(
        message: ChatMessage,
        chatId: String,
        attachmentBytes: ByteArray? = null,
        nameToUserId: Map<String, String> = emptyMap(),
        attachmentFilePath: String? = null,
    ) {
        var fileJson = RemoteJson.encodeFile(message.file)
        val staged = attachmentFilePath?.let { File(it).takeIf { f -> f.isFile && f.length() > 0 } }
        if ((staged != null || attachmentBytes != null) && message.file != null) {
            val meId = currentUserId() ?: error("Not signed in")
            val safeName = message.file.fileName.replace(SAFE_FILE_NAME_REGEX, "_")
            val path = "$chatId/$meId/${message.id}/$safeName"
            val channel = if (staged != null) {
                ByteReadChannel(staged.inputStream().asInput())
            } else {
                ByteReadChannel(attachmentBytes!!)
            }
            val size = staged?.length() ?: attachmentBytes!!.size.toLong()
            try {
                client.storage[ATTACHMENT_BUCKET].upload(path, UploadData(channel, size)) {
                    upsert = true
                }
            } finally {
                channel.cancel(null)
            }
            val url = client.storage[ATTACHMENT_BUCKET]
                .createSignedUrls((30 * 24 * 3600).seconds, listOf(path))
                .firstOrNull()?.signedURL
                ?.also { ATTACHMENT_URL_CACHE.remember(path, it) }
            fileJson = RemoteJson.withSignedUrl(RemoteJson.withStoragePath(fileJson, path), url)
        }
        client.postgrest["messages"].insert(
            buildJsonObject {
                put("id", message.id)
                put("chat_id", chatId)
                val meId = currentUserId().orEmpty()
                if (message.isMe) put("sender_id", meId)
                put("body", message.text)
                put("kind", when {
                    message.poll != null -> "poll"
                    message.file != null -> "file"
                    message.sharedContact != null -> "contact"
                    else -> "text"
                })
                if (message.quote != null) put("quote", message.quote)
                put("forwarded", message.forwarded)
                put("pinned", message.pinned)
                put("status", statusToRemote(message.status))
                if (fileJson != null) put("file", fileJson)
                val pollJson = message.poll?.let { poll ->
                    RemoteJson.encodePoll(
                        poll.copy(
                            options = poll.options.map { opt ->
                                opt.copy(voters = opt.voters.map { name -> nameToUserId[name] ?: name })
                            },
                        ),
                    )
                }
                if (pollJson != null) put("poll", pollJson)
                val sharedJson = RemoteJson.encodeSharedContact(message.sharedContact)
                if (sharedJson != null) put("shared_contact", sharedJson)
            },
        )
    }

    suspend fun deleteMessage(messageId: String) {
        client.postgrest["messages"].delete {
            filter { eq("id", messageId) }
        }
    }

    suspend fun deleteMessageForMe(messageId: String) {
        val meId = currentUserId() ?: error("Not signed in")
        client.postgrest["deleted_messages"].upsert(
            listOf(
                buildJsonObject {
                    put("user_id", meId)
                    put("message_id", messageId)
                },
            ),
        ) {
            onConflict = "user_id,message_id"
        }
    }

    suspend fun setReaction(messageId: String, emoji: String, active: Boolean) {
        val meId = currentUserId() ?: return
        if (active) {
            client.postgrest["message_reactions"].upsert(
                listOf(
                    buildJsonObject {
                        put("message_id", messageId)
                        put("user_id", meId)
                        put("emoji", emoji)
                    },
                ),
            ) {
                onConflict = "message_id,user_id"
            }
        } else {
            client.postgrest["message_reactions"].delete {
                filter { eq("message_id", messageId) }
                filter { eq("user_id", meId) }
                filter { eq("emoji", emoji) }
            }
        }
    }

    suspend fun votePoll(messageId: String, optionId: String): JsonObject? =
        client.postgrest.rpc(
            "vote_poll",
            buildJsonObject {
                put("p_message_id", messageId)
                put("p_option_id", optionId)
            },
        ).decodeAsOrNull<JsonObject>()

    suspend fun setPinnedMessage(messageId: String, pinned: Boolean) {
        client.postgrest.rpc(
            "toggle_pinned_message",
            buildJsonObject {
                put("p_message_id", messageId)
                put("p_pinned", pinned)
            },
        )
    }

    suspend fun uploadAvatar(bytes: ByteArray, mimeType: String): String {
        val meId = currentUserId() ?: error("Not signed in")
        val ext = when (mimeType) {
            "image/png" -> "png"
            "image/webp" -> "webp"
            "image/gif" -> "gif"
            else -> "jpg"
        }
        val path = "$meId/avatar-${Instant.now().toEpochMilli()}-${UUID.randomUUID().toString().take(8)}.$ext"
        client.storage[AVATAR_BUCKET].upload(path, bytes) {
            upsert = true
        }
        return client.storage[AVATAR_BUCKET].publicUrl(path)
    }

    /**
     * Subscribes only to the public tables that can change the Workspace, retries
     * connection/join failures with backoff and asks for one replay sync on reconnect.
     * `user_presence` is deliberately excluded: presence heartbeats from other devices
     * must not trigger full Workspace reloads every 15 seconds.
     */
    fun subscribeChanges(
        scope: CoroutineScope,
        onReconnect: suspend () -> Unit = {},
        onChange: suspend (table: String, action: PostgresAction) -> Unit,
    ) {
        scope.launch {
            // supabase-kt caches channels by name and refuses postgresChangeFlow on an
            // already-joined channel, so drop only this adapter's own stale channel.
            client.realtime.subscriptions.values
                .firstOrNull { it.topic.endsWith(WORKSPACE_REALTIME_CHANNEL) }
                ?.let { old -> runCatching { client.realtime.removeChannel(old) } }
            val channel = client.realtime.channel(WORKSPACE_REALTIME_CHANNEL)
            WorkspaceRealtimeRouter.SUBSCRIBED_TABLES.forEach { table ->
                channel.postgresChangeFlow<PostgresAction>(schema = "public") {
                    this.table = table
                }.onEach { action -> onChange(table, action) }.launchIn(scope)
            }
            var hadJoined = false
            var backoffMs = 500L
            while (isActive) {
                val joined = runCatching {
                    client.realtime.connect()
                    channel.subscribe()
                }.isSuccess
                if (joined && channel.status.value == RealtimeChannel.Status.SUBSCRIBED) {
                    if (hadJoined) runCatching { onReconnect() }
                    hadJoined = true
                    backoffMs = 500L
                    // Wait for a disconnect or socket drop, then rejoin and replay missed changes.
                    channel.status.first { it != RealtimeChannel.Status.SUBSCRIBED || !isActive }
                } else {
                    hadJoined = false
                }
                if (!isActive) break
                delay(backoffMs)
                backoffMs = (backoffMs * 2).coerceAtMost(30_000L)
            }
            runCatching { client.realtime.removeChannel(channel) }
        }
    }

    internal companion object {
        const val WORKSPACE_REALTIME_CHANNEL = "bunch-workspace"
    }

    private fun isUuid(value: String): Boolean = UUID_REGEX.matches(value)

}
