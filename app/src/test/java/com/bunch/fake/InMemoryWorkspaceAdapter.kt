package com.bunch.fake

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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import com.bunch.data.ChatMessage
import com.bunch.data.MsgStatus
import com.bunch.data.remote.BlockDto
import com.bunch.data.remote.ChatDto
import com.bunch.data.remote.ChatMemberDto
import com.bunch.data.remote.ContactDto
import com.bunch.data.remote.DeviceDto
import com.bunch.data.remote.MessageDto
import com.bunch.data.remote.ProfileDto
import com.bunch.data.remote.PresenceDto
import com.bunch.data.remote.ProfileLookupDto
import com.bunch.data.remote.ReactionDto
import com.bunch.data.remote.RemoteJson
import com.bunch.data.remote.RemoteWorkspaceMapper
import com.bunch.data.remote.SettingsDto
import com.bunch.data.formatDateHeader
import com.bunch.data.formatTime24
import com.bunch.data.remote.normalizePhoneE164
import com.bunch.data.remote.parseTimestamp
import com.bunch.data.remote.statusToRemote
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import java.time.Instant
import java.util.UUID

/** Deterministic in-memory backend used to exercise BunchViewModel end to end. */
class InMemoryWorkspaceAdapter : WorkspaceGateway {
    override suspend fun awaitSession(): String? = currentUserId()

    override suspend fun loadSupportHistory(): List<ChatMessage> = loadSupportMessages()

    override suspend fun syncWorkspace(deviceKey: String?): WorkspaceSyncResult = WorkspaceSyncResult(
        loadWorkspace(deviceKey),
        try {
            loadSupportHistory()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyList()
        },
    )

    override fun observeEvents(userIdToName: () -> Map<String, String>): Flow<WorkspaceEvent> =
        realtimeEvents.asSharedFlow()

    override suspend fun submit(command: WorkspaceCommand): WorkspaceResult? = applyCommand(command)

    data class User(
        val id: String,
        var phoneDisplay: String,
        var password: String,
        var first: String,
        var last: String,
        var fullName: String,
        var username: String,
        var dob: String?,
        var bio: String,
        var avatarUrl: String?,
        var recoverySalt: String?,
        var recoveryHash: String?,
    ) {
        val phoneDigits: String get() = normalizePhoneE164(phoneDisplay).removePrefix("+")
    }

    data class SupportRow(
        val id: String,
        val userId: String,
        val thread: String,
        val body: String,
        val meta: JsonObject?,
        val createdAt: String,
    )

    private val users = mutableMapOf<String, User>()
    private val chats = mutableMapOf<String, ChatDto>()
    private val members = mutableListOf<ChatMemberDto>()
    private val messages = mutableMapOf<String, MessageDto>()
    private val reactions = mutableListOf<ReactionDto>()
    private val contacts = mutableMapOf<String, ContactDto>()
    private val settings = mutableMapOf<String, SettingsDto>()
    private val devices = mutableListOf<DeviceDto>()
    private val blocks = mutableListOf<BlockDto>()
    private val supportMessages = mutableListOf<SupportRow>()
    private var signedInId: String? = null
    private val hiddenMessages = mutableMapOf<String, MutableSet<String>>()
    private val onlineUsers = mutableSetOf<String>()
    var currentDeviceKey: String? = null
    /** Simulates a server that is temporarily unreachable. */
    var offline: Boolean = false
        set(value) {
            field = value
            if (value) onlineUsers.clear()
        }
    private val realtimeEvents = MutableSharedFlow<WorkspaceEvent>(extraBufferCapacity = 64)

    fun emit(event: WorkspaceEvent) {
        check(realtimeEvents.tryEmit(event))
    }

    var loadWorkspaceCalls = 0
        private set

    fun settingSnapshot(): SettingsDto = settings[signedInId.orEmpty()] ?: SettingsDto(signedInId.orEmpty())

    fun setRemoteTheme(themeMode: String, colorScheme: String, doodleStyle: String) {
        val id = signedInId ?: return
        val cur = settings[id] ?: SettingsDto(id)
        settings[id] = cur.copy(
            theme_mode = themeMode,
            color_scheme = colorScheme,
            doodle_style = doodleStyle,
        )
    }

    private fun me(): String = signedInId ?: error("Not authenticated")
    private fun nowIso(): String = Instant.now().toString()
    private fun requireOnline() {
        if (offline) error("Server unreachable")
    }

    private fun requireMember(chatId: String) {
        if (members.none { it.chat_id == chatId && it.user_id == me() }) {
            error("Not a member of this chat")
        }
    }

    suspend fun awaitAuth() = Unit

    override suspend fun isSessionValid(): Boolean = signedInId != null

    suspend fun updatePresence(online: Boolean, deviceKey: String? = null) {
        requireOnline()
        val id = signedInId ?: return
        if (online) {
            onlineUsers.add(id)
            deliverMessagesFor(id)
        } else {
            onlineUsers.remove(id)
        }
    }

    private fun deliverMessagesFor(userId: String) {
        if (settings[userId]?.receipts == false) return
        val myChatIds = members.filter { it.user_id == userId }.map { it.chat_id }.toSet()
        messages.values
            .filter { message ->
                message.chat_id in myChatIds && message.sender_id != userId && message.status == "sent" &&
                    message.sender_id?.let { senderId ->
                        !isBlockedByOwner(userId, senderId) && !isBlockedByOwner(senderId, userId)
                    } == true
            }
            .forEach { messages[it.id] = it.copy(status = "delivered") }
    }

    suspend fun registerDevice(deviceKey: String, name: String, subtitle: String) {
        requireOnline()
        val id = signedInId ?: return
        val existing = devices.filter { it.user_id == id }
        if (existing.none { it.device_key == deviceKey }) {
            val entry = DeviceDto(UUID.randomUUID().toString(), id, deviceKey, name, subtitle)
            devices.add(entry)
            if (existing.isNotEmpty()) {
                val body = buildString {
                    append("New sign-in detected on $name")
                    if (subtitle.isNotBlank()) append(" ($subtitle)")
                    append(". If this wasn’t you, change your password and remove the device from Manage devices.")
                }
                supportMessages.add(
                    SupportRow(
                        UUID.randomUUID().toString(),
                        id,
                        "support",
                        body,
                        buildJsonObject {
                            put("kind", kotlinx.serialization.json.JsonPrimitive("new_device_login"))
                            put("device_key", kotlinx.serialization.json.JsonPrimitive(deviceKey))
                            put("device_name", kotlinx.serialization.json.JsonPrimitive(name))
                        },
                        nowIso(),
                    ),
                )
            }
        } else {
            val idx = devices.indexOfFirst { it.user_id == id && it.device_key == deviceKey }
            devices[idx] = devices[idx].copy(name = name, subtitle = subtitle)
        }
    }

    suspend fun markChatDelivered(chatId: String) {
        requireOnline()
        val id = signedInId ?: return
        if (members.none { it.chat_id == chatId && it.user_id == id }) return
        if (settings[id]?.receipts == false) return
        messages.values
            .filter { message ->
                message.chat_id == chatId && message.sender_id != id && message.status == "sent" &&
                    message.sender_id?.let { senderId ->
                        !isBlockedByOwner(id, senderId) && !isBlockedByOwner(senderId, id)
                    } == true
            }
            .forEach { messages[it.id] = it.copy(status = "delivered") }
    }

    override fun currentUserId(): String? = signedInId

    suspend fun signUp(phoneDisplay: String, password: String, meta: Map<String, String>): String =
        createUser(phoneDisplay, password, meta, signIn = true)

    /** Registers another real account without switching the active session. */
    fun createUser(phoneDisplay: String, password: String, meta: Map<String, String>, signIn: Boolean = false): String {
        val digits = normalizePhoneE164(phoneDisplay)
        if (users.values.any { it.phoneDigits == digits.removePrefix("+") }) {
            error("Account already exists")
        }
        val username = meta["username"]?.trim()?.lowercase().orEmpty()
        if (username.length !in 3..20 || users.values.any { it.username == username }) {
            error("Username unavailable")
        }
        val id = UUID.randomUUID().toString()
        val first = meta["first_name"].orEmpty()
        val last = meta["last_name"].orEmpty()
        val user = User(
            id = id,
            phoneDisplay = phoneDisplay,
            password = password,
            first = first,
            last = last,
            fullName = meta["full_name"]?.ifBlank { "$first $last".trim() } ?: "$first $last".trim(),
            username = username,
            dob = meta["dob"],
            bio = meta["bio"].orEmpty(),
            avatarUrl = meta["avatar_url"]?.ifBlank { null },
            recoverySalt = meta["recovery_salt"],
            recoveryHash = meta["recovery_hash"],
        )
        users[id] = user
        settings[id] = SettingsDto(id)
        if (signIn) signedInId = id
        return id
    }

    suspend fun signIn(phoneDisplay: String, password: String) {
        val digits = normalizePhoneE164(phoneDisplay).removePrefix("+")
        val user = users.values.firstOrNull { it.phoneDigits == digits }
            ?: error("Account not found")
        if (user.password != password) error("Invalid password")
        signedInId = user.id
    }

    suspend fun signOut() {
        signedInId?.let { onlineUsers.remove(it) }
        signedInId = null
    }

    suspend fun checkPhoneRegistered(phoneDisplay: String): Boolean {
        val digits = normalizePhoneE164(phoneDisplay).removePrefix("+")
        return users.values.any { it.phoneDigits == digits }
    }

    suspend fun isUsernameAvailable(username: String): Boolean {
        val clean = username.trim().lowercase()
        return users.values.none { it.username == clean }
    }

    suspend fun lookupProfile(query: String): ProfileLookupDto? {
        val clean = query.trim().lowercase().removePrefix("@")
        val digits = query.replace(Regex("\\D"), "")
        return users.values.firstOrNull {
            it.username == clean || (digits.length >= 10 && it.phoneDigits.endsWith(digits))
        }?.let {
            ProfileLookupDto(it.id, it.fullName, it.username, it.phoneDisplay, it.avatarUrl, it.bio, it.dob)
        }
    }

    suspend fun redeemRecoveryCode(phoneDisplay: String, code: String, newPassword: String): String {
        val digits = normalizePhoneE164(phoneDisplay).removePrefix("+")
        val user = users.values.firstOrNull { it.phoneDigits == digits } ?: error("Account not found")
        val normalized = code.uppercase().replace(Regex("[^A-Z0-9]"), "")
        val hash = sha256("${user.recoverySalt.orEmpty()}$normalized")
        if (user.recoveryHash != hash) error("That recovery code doesn’t match.")
        user.password = newPassword
        val fresh = "NEWCODE12345"
        user.recoveryHash = sha256("${user.recoverySalt.orEmpty()}$fresh")
        return fresh
    }

    suspend fun rotateRecoveryCode(): String {
        val user = users[me()] ?: error("Not authenticated")
        val code = "ROTATED98765"
        user.recoveryHash = sha256("${user.recoverySalt.orEmpty()}$code")
        return code
    }

    suspend fun changePassword(currentPassword: String, newPassword: String) {
        val user = users[me()] ?: error("Not authenticated")
        if (user.password != currentPassword) error("Current password is wrong")
        user.password = newPassword
    }

    suspend fun changePhone(newPhoneDisplay: String) {
        val user = users[me()] ?: error("Not authenticated")
        val digits = normalizePhoneE164(newPhoneDisplay).removePrefix("+")
        if (users.values.any { it.phoneDigits == digits && it.id != user.id }) error("Phone already in use")
        user.phoneDisplay = newPhoneDisplay.trim()
        user.recoverySalt = user.phoneDisplay
    }

    suspend fun deleteMyAccount() {
        val id = me()
        users.remove(id)
        chats.values.filter { it.created_by == id }.forEach { chats.remove(it.id) }
        members.removeAll { it.user_id == id }
        messages.values.filter { it.sender_id == id }.forEach { messages.remove(it.id) }
        contacts.values.filter { it.owner_id == id }.forEach { contacts.remove(it.id) }
        settings.remove(id)
        devices.removeAll { it.user_id == id }
        blocks.removeAll { it.owner_id == id }
        supportMessages.removeAll { it.userId == id }
        signedInId = null
    }

    suspend fun loadWorkspace(currentDeviceKey: String? = null): WorkspaceSnapshot {
        requireOnline()
        loadWorkspaceCalls++
        val meId = me()
        val order = messageInsertionOrder()
        val pages = mutableMapOf<String, Pair<List<MessageDto>, Boolean>>()
        members.filter { it.user_id == meId && !it.is_hidden }.map { it.chat_id }.distinct().forEach { chatId ->
            val newestFirst = messages.values.filter { it.chat_id == chatId }
                .sortedWith(messageCursorComparator(order))
            val hasMore = newestFirst.size > MESSAGES_PAGE_SIZE
            pages[chatId] = newestFirst.take(MESSAGES_PAGE_SIZE).asReversed() to hasMore
        }
        val pageMessages = pages.values.flatMap { it.first }
        val pageIds = pageMessages.map { it.id }.toSet()
        return workspaceSnapshot(
            messageRows = pageMessages.sortedBy { parseTimestamp(it.created_at) ?: 0L },
            reactions = reactions.filter { it.message_id in pageIds },
            hasMoreByChat = pages.mapValues { it.value.second },
            currentDeviceKey = currentDeviceKey,
        )
    }

    override suspend fun loadOlderMessages(
        chatId: String,
        before: MessageCursor,
        userIdToName: () -> Map<String, String>,
        limit: Int,
    ): MessagePage {
        requireOnline()
        val meId = me()
        val pageSize = limit.coerceIn(1, MESSAGES_PAGE_SIZE)
        val order = messageInsertionOrder()
        val beforeMs = parseTimestamp(before.createdAt) ?: 0L
        val beforeOrder = order[before.id] ?: -1
        val newestFirst = messages.values.filter { it.chat_id == chatId }
            .filter { m ->
                val ms = parseTimestamp(m.created_at) ?: 0L
                ms < beforeMs || (ms == beforeMs && (order[m.id] ?: -1) < beforeOrder)
            }
            .sortedWith(messageCursorComparator(order))
        val hasMore = newestFirst.size > pageSize
        val page = newestFirst.take(pageSize).asReversed()
        val clearedAt = members.firstOrNull { it.chat_id == chatId && it.user_id == meId }
            ?.cleared_at?.let(::parseTimestamp)
        val visible = if (clearedAt == null) page else page.filter { m ->
            (parseTimestamp(m.created_at) ?: 0L) > clearedAt
        }
        if (visible.isEmpty()) return MessagePage(emptyList(), hasMore)
        val ids = visible.map { it.id }.toSet()
        val snapshot = workspaceSnapshot(
            messageRows = visible,
            reactions = reactions.filter { it.message_id in ids },
            hasMoreByChat = emptyMap(),
            currentDeviceKey = currentDeviceKey,
        )
        val history = snapshot.chats.firstOrNull { it.id == chatId }?.history.orEmpty()
        return MessagePage(history, hasMore)
    }

    /** Ties use insertion order so same-millisecond server notices stay deterministic. */
    private fun messageInsertionOrder(): Map<String, Int> =
        messages.keys.withIndex().associate { it.value to it.index }

    private fun messageCursorComparator(order: Map<String, Int>) =
        compareByDescending<MessageDto> { parseTimestamp(it.created_at) ?: 0L }
            .thenByDescending { order[it.id] ?: -1 }

    private fun isBlockedByOwner(ownerId: String, viewerId: String): Boolean {
        if (ownerId == viewerId) return false
        return blocks.any { b ->
            b.owner_id == ownerId && (
                b.profile_id == viewerId || (
                    b.profile_id == null && users[viewerId]?.let { u ->
                        b.name.equals(u.fullName, ignoreCase = true) ||
                            (u.username.isNotBlank() && b.name.equals(u.username, ignoreCase = true))
                    } == true
                    )
                )
        }
    }

    private fun workspaceSnapshot(
        messageRows: List<MessageDto>,
        reactions: List<ReactionDto>,
        hasMoreByChat: Map<String, Boolean>,
        currentDeviceKey: String?,
    ): WorkspaceSnapshot {
        val meId = me()
        // Mirror private.can_view_profile: own profile, linked contacts and shared chat members.
        val linkedContactIds = contacts.values.filter { it.owner_id == meId && it.contact_id != null }
            .mapNotNull { it.contact_id }.toSet()
        val chatMateIds = members.filter { it.user_id == meId }
            .flatMap { m -> members.filter { it.chat_id == m.chat_id }.map { it.user_id } }
            .toSet()
        val visibleProfiles = users.values.filter { it.id == meId || it.id in linkedContactIds || it.id in chatMateIds }
        val visibleMessages = messageRows.filterNot { m ->
            m.sender_id != null && isBlockedByOwner(meId, m.sender_id)
        }
        return RemoteWorkspaceMapper.map(
            meId = meId,
            profiles = visibleProfiles.map {
                val masked = it.id != meId && isBlockedByOwner(it.id, meId)
                if (masked) {
                    ProfileDto(it.id, null, "", "", com.bunch.data.BLOCKED_USER_NAME, "", null, "", null, blocked_by = true)
                } else {
                    ProfileDto(it.id, it.phoneDisplay, it.first, it.last, it.fullName, it.username, it.dob, it.bio, it.avatarUrl)
                }
            },
            chats = chats.values.toList(),
            members = members.toList(),
            messages = visibleMessages,
            reactions = reactions,
            contacts = contacts.values.toList(),
            settingsRow = settings[meId],
            devices = devices.filter { it.user_id == meId },
            blocks = blocks.filter { it.owner_id == meId },
            presence = onlineUsers.filterNot { userId ->
                userId != meId && (isBlockedByOwner(userId, meId) || isBlockedByOwner(meId, userId))
            }.map { PresenceDto(it, true, nowIso()) },
            hiddenMessageIds = hiddenMessages[meId].orEmpty().toSet(),
            currentDeviceKey = currentDeviceKey ?: this.currentDeviceKey,
            hasMoreByChat = hasMoreByChat,
        )
    }

    suspend fun loadSupportMessages(): List<ChatMessage> {
        requireOnline()
        val meId = me()
        val rows = supportMessages.filter { it.userId == meId && it.thread == "support" }
            .sortedByDescending { parseTimestamp(it.createdAt) ?: 0L }
            .take(1000)
            .asReversed()
        var prevHeader: String? = null
        return rows.map { row ->
            val header = parseTimestamp(row.createdAt)?.let { formatDateHeader(it) }
            val msg = ChatMessage(
                id = row.id,
                dateHeader = if (header != prevHeader) header else null,
                isMe = row.meta?.get("kind")?.jsonPrimitive?.content != "new_device_login",
                sender = if (row.meta?.get("kind")?.jsonPrimitive?.content == "new_device_login") "Bunch" else "",
                text = row.body,
                time = formatTime24(parseTimestamp(row.createdAt) ?: System.currentTimeMillis()),
                status = MsgStatus.SENT,
                isSecurityAlert = row.meta?.get("kind")?.jsonPrimitive?.content == "new_device_login",
                createdAt = row.createdAt,
            )
            prevHeader = header
            msg
        }
    }

    suspend fun sendSupportMessage(text: String, thread: String = "support", meta: JsonObject? = null): ChatMessage {
        requireOnline()
        val meId = me()
        val row = SupportRow(UUID.randomUUID().toString(), meId, thread, text, meta, nowIso())
        supportMessages.add(row)
        return ChatMessage(
            id = row.id,
            isMe = true,
            text = row.body,
            time = formatTime24(parseTimestamp(row.createdAt) ?: System.currentTimeMillis()),
            status = MsgStatus.SENT,
        )
    }

    suspend fun deleteSupportMessage(messageId: String) {
        supportMessages.removeAll { it.id == messageId && it.userId == me() }
    }

    fun supportRows(): List<SupportRow> = supportMessages.toList()

    suspend fun updateProfile(updates: Map<String, String?>) {
        val user = users[me()] ?: error("Not authenticated")
        updates.forEach { (k, v) ->
            when (k) {
                "first_name" -> user.first = v.orEmpty()
                "last_name" -> user.last = v.orEmpty()
                "full_name" -> user.fullName = v.orEmpty()
                "username" -> user.username = v.orEmpty()
                "dob" -> user.dob = v
                "bio" -> user.bio = v.orEmpty()
                "avatar_url" -> user.avatarUrl = v
                "phone" -> user.phoneDisplay = v.orEmpty()
            }
        }
    }

    suspend fun updateSettings(updates: Map<String, JsonElement>) {
        val id = me()
        val cur = settings[id] ?: SettingsDto(id)
        val s = cur.copy(
            enter_sends = updates["enter_sends"]?.jsonPrimitive?.boolean ?: cur.enter_sends,
            receipts = updates["receipts"]?.jsonPrimitive?.boolean ?: cur.receipts,
            font_size = updates["font_size"]?.jsonPrimitive?.content ?: cur.font_size,
            default_emoji = updates["default_emoji"]?.jsonPrimitive?.content ?: cur.default_emoji,
            theme_mode = updates["theme_mode"]?.jsonPrimitive?.content ?: cur.theme_mode,
            color_scheme = updates["color_scheme"]?.jsonPrimitive?.content ?: cur.color_scheme,
            doodle_style = updates["doodle_style"]?.jsonPrimitive?.content ?: cur.doodle_style,
            app_icon = updates["app_icon"]?.jsonPrimitive?.content ?: cur.app_icon,
            photo_privacy = updates["photo_privacy"]?.jsonPrimitive?.content ?: cur.photo_privacy,
            seen_privacy = updates["seen_privacy"]?.jsonPrimitive?.content ?: cur.seen_privacy,
            online_privacy = updates["online_privacy"]?.jsonPrimitive?.content ?: cur.online_privacy,
            about_privacy = updates["about_privacy"]?.jsonPrimitive?.content ?: cur.about_privacy,
            links_privacy = updates["links_privacy"]?.jsonPrimitive?.content ?: cur.links_privacy,
            groups_privacy = updates["groups_privacy"]?.jsonPrimitive?.content ?: cur.groups_privacy,
            auto_download = updates["auto_download"]?.jsonPrimitive?.content ?: cur.auto_download,
            notifications = updates["notifications"]?.jsonPrimitive?.boolean ?: cur.notifications,
            backup_label = updates["backup_label"]?.jsonPrimitive?.content ?: cur.backup_label,
        )
        settings[id] = s
    }

    suspend fun saveContact(contact: ContactDto) {
        contacts[contact.id] = contact
    }

    suspend fun updateContactName(contactId: String, displayName: String) {
        val c = contacts[contactId] ?: return
        contacts[contactId] = c.copy(display_name = displayName)
    }

    suspend fun updateContactDisplayName(oldName: String, newName: String) {
        contacts.values.filter { it.owner_id == me() && it.display_name == oldName }
            .forEach { contacts[it.id] = it.copy(display_name = newName) }
    }

    suspend fun deleteContact(contactId: String) {
        contacts.remove(contactId)
    }

    suspend fun replaceBlockedNames(names: List<String>) {
        val meId = me()
        blocks.removeAll { it.owner_id == meId }
        val idByName = buildMap {
            users.values.forEach { u ->
                if (u.fullName.isNotBlank()) put(u.fullName.lowercase(), u.id)
                if (u.username.isNotBlank()) put(u.username.lowercase(), u.id)
            }
            contacts.values.filter { it.owner_id == meId && it.contact_id != null && it.display_name.isNotBlank() }
                .forEach { put(it.display_name.lowercase(), it.contact_id!!) }
        }
        names.distinct().forEach { name ->
            blocks.add(BlockDto(meId, name, profile_id = idByName[name.lowercase()]))
        }
    }

    suspend fun deleteDevice(deviceKey: String) {
        requireOnline()
        val id = me()
        devices.removeAll { it.user_id == id && it.device_key == deviceKey }
        if (deviceKey != currentDeviceKey && devices.none { it.user_id == id && it.device_key == deviceKey }) {
            // The removed device's session was revoked server-side.
            onlineUsers.remove(id)
        }
    }

    suspend fun updateChatPrefs(chatId: String, updates: Map<String, JsonElement>) {
        val idx = members.indexOfFirst { it.chat_id == chatId && it.user_id == me() }
        if (idx < 0) return
        val m = members[idx]
        members[idx] = m.copy(
            is_pinned = updates["is_pinned"]?.jsonPrimitive?.boolean ?: m.is_pinned,
            is_fav = updates["is_fav"]?.jsonPrimitive?.boolean ?: m.is_fav,
            is_muted = updates["is_muted"]?.jsonPrimitive?.boolean ?: m.is_muted,
            is_hidden = updates["is_hidden"]?.jsonPrimitive?.boolean ?: m.is_hidden,
            flare = updates["flare"]?.jsonPrimitive?.content,
            last_read_at = updates["last_read_at"]?.jsonPrimitive?.content ?: m.last_read_at,
            cleared_at = updates["cleared_at"]?.jsonPrimitive?.content ?: m.cleared_at,
        )
    }

    suspend fun markChatRead(chatId: String) {
        requireOnline()
        requireMember(chatId)
        updateChatPrefs(chatId, mapOf("last_read_at" to kotlinx.serialization.json.JsonPrimitive(nowIso())))
        if (settings[me()]?.receipts == false) return
        val meId = me()
        messages.values.filter { message ->
            message.chat_id == chatId && message.sender_id != meId &&
                message.sender_id?.let { senderId ->
                    !isBlockedByOwner(meId, senderId) && !isBlockedByOwner(senderId, meId)
                } == true
        }
            .forEach { messages[it.id] = it.copy(status = "read") }
    }

    suspend fun markAllChatsRead() {
        val now = nowIso()
        val meId = me()
        members.replaceAll { m -> if (m.user_id == meId) m.copy(last_read_at = now) else m }
        messages.replaceAll { _, message ->
            if (message.sender_id != meId && message.sender_id?.let { senderId ->
                    !isBlockedByOwner(meId, senderId) && !isBlockedByOwner(senderId, meId)
                } == true
            ) message.copy(status = "read") else message
        }
    }

    suspend fun markChatUnread(chatId: String, count: Int = 1) {
        requireMember(chatId)
        val sorted = messages.values.filter { it.chat_id == chatId }.sortedByDescending { it.created_at }
        val idx = (count - 1).coerceIn(0, sorted.lastIndex)
        updateChatPrefs(chatId, mapOf("last_read_at" to kotlinx.serialization.json.JsonPrimitive(sorted[idx].created_at)))
    }

    suspend fun createDirectChat(otherUserId: String, localChatId: String? = null): String {
        val meId = me()
        if (!users.containsKey(otherUserId)) error("Profile not found")
        val isSelf = otherUserId == meId
        val key = if (isSelf) "self:$meId" else listOf(meId, otherUserId).sorted().joinToString(":")
        val existing = chats.values.firstOrNull { it.kind == "direct" && it.direct_key == key }
        val id = existing?.id ?: localChatId.takeIf { isUuid(it.orEmpty()) } ?: UUID.randomUUID().toString()
        if (existing == null) {
            val name = if (isSelf) users[meId]?.fullName else null
            chats[id] = ChatDto(id, "direct", name, direct_key = key, created_by = meId, created_at = nowIso())
        }
        upsertMember(id, meId, "admin")
        if (!isSelf) upsertMember(id, otherUserId, "member")
        return id
    }

    private fun upsertMember(chatId: String, userId: String, role: String) {
        val idx = members.indexOfFirst { it.chat_id == chatId && it.user_id == userId }
        if (idx >= 0) members[idx] = members[idx].copy(is_hidden = false)
        else members.add(ChatMemberDto(chatId, userId, role))
    }

    suspend fun createGroupChat(
        id: String,
        name: String,
        memberIds: List<String>,
        avatarRefs: List<String> = emptyList(),
        description: String = "",
    ): String {
        val creator = users[me()]?.fullName ?: "Someone"
        chats[id] = ChatDto(id, "group", name, avatar_refs = avatarRefs, description = description, created_by = me(), created_at = nowIso())
        upsertMember(id, me(), "admin")
        insertSystemMessage(id, "$creator created the group")
        memberIds.distinct().filter { it != me() && users.containsKey(it) }.forEach { uid ->
            upsertMember(id, uid, "member")
            insertSystemMessage(id, "$creator added ${users[uid]?.fullName ?: "a member"}")
        }
        return id
    }

    private fun insertSystemMessage(chatId: String, body: String) {
        val dto = MessageDto(
            id = UUID.randomUUID().toString(),
            chat_id = chatId,
            sender_id = null,
            body = body,
            kind = "system",
            status = "delivered",
            created_at = nowIso(),
        )
        messages[dto.id] = dto
    }

    suspend fun addChatMembers(chatId: String, userIds: List<String>) {
        if (members.none { it.chat_id == chatId && it.user_id == me() && it.role == "admin" }) {
            error("Only admins can add members")
        }
        val actor = users[me()]?.fullName ?: "Someone"
        userIds.distinct().filter { users.containsKey(it) }.forEach { uid ->
            val already = members.any { it.chat_id == chatId && it.user_id == uid }
            upsertMember(chatId, uid, "member")
            if (!already) {
                insertSystemMessage(chatId, "$actor added ${users[uid]?.fullName ?: "a member"}")
            }
        }
    }

    suspend fun removeChatMember(chatId: String, userId: String) {
        if (userId != me() && members.none { it.chat_id == chatId && it.user_id == me() && it.role == "admin" }) {
            error("Only admins can remove other members")
        }
        if (members.any { it.chat_id == chatId && it.user_id == userId }) {
            val actor = users[me()]?.fullName ?: "Someone"
            val member = users[userId]?.fullName ?: "a member"
            insertSystemMessage(
                chatId,
                if (userId == me()) "$member left the group" else "$actor removed $member",
            )
        }
        members.removeAll { it.chat_id == chatId && it.user_id == userId }
        if (members.none { it.chat_id == chatId }) chats.remove(chatId)
    }

    suspend fun setChatAdmin(chatId: String, userId: String, isAdmin: Boolean) {
        val idx = members.indexOfFirst { it.chat_id == chatId && it.user_id == userId }
        if (idx >= 0) members[idx] = members[idx].copy(role = if (isAdmin) "admin" else "member")
    }

    suspend fun updateChatDetails(
        chatId: String,
        name: String? = null,
        avatarRefs: List<String>? = null,
        description: String? = null,
    ) {
        val c = chats[chatId] ?: return
        chats[chatId] = c.copy(
            name = name?.takeIf { it.isNotBlank() } ?: c.name,
            avatar_refs = avatarRefs ?: c.avatar_refs,
            description = description ?: c.description,
        )
    }

    suspend fun sendMessage(
        message: ChatMessage,
        chatId: String,
        attachmentBytes: ByteArray? = null,
        nameToUserId: Map<String, String> = emptyMap(),
    ) {
        requireOnline()
        requireMember(chatId)
        val isSelfChat = chats[chatId]?.direct_key == "self:${me()}"
        val dto = MessageDto(
            id = message.id,
            chat_id = chatId,
            sender_id = if (message.isMe) me() else null,
            body = message.text,
            kind = when {
                message.poll != null -> "poll"
                message.file != null -> "file"
                message.sharedContact != null -> "contact"
                else -> "text"
            },
            quote = message.quote,
            forwarded = message.forwarded,
            pinned = message.pinned,
            status = if (isSelfChat) "read" else statusToRemote(message.status),
            file = RemoteJson.encodeFile(message.file),
            poll = message.poll?.let { poll ->
                RemoteJson.encodePoll(poll.copy(options = poll.options.map { opt ->
                    opt.copy(voters = opt.voters.map { nameToUserId[it] ?: it })
                }))
            },
            shared_contact = RemoteJson.encodeSharedContact(message.sharedContact),
            created_at = nowIso(),
        )
        messages[dto.id] = dto
    }

    suspend fun deleteMessage(messageId: String) {
        requireOnline()
        messages.remove(messageId)
        reactions.removeAll { it.message_id == messageId }
        hiddenMessages.values.forEach { it.remove(messageId) }
    }

    suspend fun deleteMessageForMe(messageId: String) {
        requireOnline()
        hiddenMessages.getOrPut(me()) { mutableSetOf() }.add(messageId)
    }

    suspend fun setReaction(messageId: String, emoji: String, active: Boolean) {
        if (active) {
            if (reactions.none { it.message_id == messageId && it.user_id == me() }) {
                reactions.add(ReactionDto(messageId, me(), emoji))
            } else {
                reactions.replaceAll { if (it.message_id == messageId && it.user_id == me()) it.copy(emoji = emoji) else it }
            }
        } else {
            reactions.removeAll { it.message_id == messageId && it.user_id == me() && it.emoji == emoji }
        }
    }

    suspend fun votePoll(messageId: String, optionId: String): JsonObject? {
        val msg = messages[messageId] ?: error("Message not found")
        val poll = RemoteJson.decodePoll(msg.poll) ?: error("Not a poll")
        val meText = me()
        val allowMulti = poll.allowMultiple
        val updated = poll.copy(options = poll.options.map { opt ->
            val voters = opt.voters.toMutableList()
            if (opt.id == optionId) {
                if (meText in voters) voters.remove(meText) else voters.add(meText)
            } else if (!allowMulti) {
                voters.remove(meText)
            }
            opt.copy(voters = voters)
        })
        messages[messageId] = msg.copy(poll = RemoteJson.encodePoll(updated))
        return RemoteJson.encodePoll(updated)
    }

    suspend fun setPinnedMessage(messageId: String, pinned: Boolean) {
        requireOnline()
        val msg = messages[messageId] ?: return
        if (pinned) {
            messages.values.filter { it.chat_id == msg.chat_id && it.pinned && it.id != messageId }
                .forEach { messages[it.id] = it.copy(pinned = false) }
        }
        messages[messageId] = msg.copy(pinned = pinned)
    }

    suspend fun uploadAvatar(bytes: ByteArray, mimeType: String): String =
        "https://example.com/avatar/${UUID.randomUUID()}.jpg"

    fun messageCount(): Int = messages.size

    fun chatMembers(chatId: String): List<ChatMemberDto> = members.filter { it.chat_id == chatId }

    fun contactForOwner(ownerFullName: String): ContactDto? {
        val ownerId = users.values.firstOrNull { it.fullName == ownerFullName }?.id
        return contacts.values.firstOrNull { it.owner_id == ownerId }
    }

    private fun isUuid(value: String): Boolean =
        Regex("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$").matches(value)

    private fun sha256(input: String): String {
        val bytes = java.security.MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }
}
