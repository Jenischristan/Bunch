package com.bunch.ui

import androidx.core.net.toUri
import android.app.Application
import android.content.Context
import android.util.Log
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.bunch.data.AppSettings
import com.bunch.data.BunchLocalStore
import com.bunch.data.ChatItem
import com.bunch.data.ChatMessage
import com.bunch.data.DialogState
import com.bunch.data.FileAttachment
import com.bunch.data.FormFieldSpec
import com.bunch.data.MainTab
import com.bunch.data.MsgStatus
import com.bunch.data.OnboardingStep
import com.bunch.data.PollData
import com.bunch.data.PreviewMode
import com.bunch.data.RecentFileEntry
import com.bunch.data.SharedContactData
import com.bunch.data.SheetAction
import com.bunch.data.WorkspaceCache
import com.bunch.data.remote.SupabaseClientProvider
import com.bunch.push.PushMessage
import com.bunch.push.PushNotifierHolder
import com.bunch.push.PushPolicy
import com.bunch.push.PushRegistrarHolder
import com.bunch.push.PushRuntime
import com.bunch.ui.theme.AppColorScheme
import com.bunch.workspace.MESSAGES_PAGE_SIZE
import com.bunch.workspace.MessageCursor
import com.bunch.workspace.WorkspaceCommand
import com.bunch.workspace.WorkspaceEffect
import com.bunch.workspace.WorkspaceEvent
import com.bunch.workspace.WorkspaceGateway
import com.bunch.workspace.WorkspaceReconciler
import com.bunch.workspace.WorkspaceResult
import com.bunch.workspace.WorkspaceSnapshot
import com.bunch.workspace.WorkspaceState
import com.bunch.workspace.WorkspaceSyncResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue



class BunchViewModel(
    application: Application,
    internal val gateway: WorkspaceGateway?,
    internal val clock: () -> Long = { System.currentTimeMillis() },
) : AndroidViewModel(application) {
    /** Public (Application) constructor required by AndroidViewModelFactory reflection. */
    constructor(application: Application) : this(application, SupabaseClientProvider.gateway)

    internal val store = BunchLocalStore(application)
    internal val deviceKey: String = store.loadDeviceKey()
    internal val deviceModelLabel: String = store.deviceModelLabel()
    internal val reconciler = WorkspaceReconciler(clock)
    internal var workspace = WorkspaceState(seenSupportMessageIds = store.loadSeenSupportMessageIds())
    internal var remoteSessionActive = false
    internal var remoteSyncJob: Job? = null
    internal var remoteRefreshJob: Job? = null
    internal var presenceJob: Job? = null
    internal var sendQueueJob: Job? = null
    internal var pendingPasswordPlain: String? = null
    internal val remoteAttachmentBytes: MutableMap<String, ByteArray> = mutableMapOf()
    /** messageId -> staged file path for outgoing attachments uploaded without holding them in heap. */
    internal val remoteAttachmentPaths: MutableMap<String, String> = mutableMapOf()
    /** messageId -> completion of the background copy that stages an outgoing attachment. */
    internal val pendingAttachmentStaging: MutableMap<String, CompletableDeferred<Boolean>> = mutableMapOf()
    private val stateLock = Any()
    private var lastSavedMutedIds: Set<String>? = null
    private var lastSavedNotifications: Boolean? = null

    /**
     * Single writer for UI state and the reconciler's Workspace projection.
     * Optimistic UI mutations update both so the next WorkspaceEvent cannot
     * silently revert them before the server snapshot arrives.
     */
    internal fun updateUiState(transform: (BunchUiState) -> BunchUiState) {
        synchronized(stateLock) {
            _state.update { before ->
                val after = transform(before)
                if (after.chats !== before.chats ||
                    after.blockedNames !== before.blockedNames ||
                    after.blockedUserIds !== before.blockedUserIds ||
                    after.devices !== before.devices
                ) {
                    workspace = workspace.copy(
                        chats = after.chats,
                        blockedNames = after.blockedNames,
                        blockedUserIds = after.blockedUserIds,
                        devices = after.devices,
                    )
                }
                after
            }
        }
    }

    /** Drops stale labels and seeds the six quick-color slots with theme presets on first run. */
    private fun sanitizedRecentColorSchemes(): List<String> {
        val raw = store.loadRecentColorSchemes()
        val valid = raw.mapNotNull { AppColorScheme.fromLabelOrNull(it)?.label }
            .distinctBy { it.lowercase() }
            .take(6)
            .ifEmpty { AppColorScheme.DEFAULT_QUICK_SCHEMES.map { it.label } }
        if (valid != raw) store.saveRecentColorSchemes(valid)
        if (AppColorScheme.fromLabelOrNull(store.loadColorScheme()) == null) {
            store.saveColorScheme(AppColorScheme.LAGOON.label)
        }
        return valid
    }

    internal val _state = MutableStateFlow(
        BunchUiState(
            darkOverride = store.loadDarkOverride(),
            recentColorSchemes = sanitizedRecentColorSchemes(),
            appLockEnabled = store.loadAppLockEnabled() && store.loadAppLockPinHash() != null,
            appLockTimeoutSec = store.loadAppLockTimeoutSec(),
            settings = AppSettings(
                themeMode = localThemeMode(),
                colorScheme = store.loadColorScheme(),
                doodleStyle = store.loadDoodleStyle(),
            ),
            recentFiles = store.loadRecentFiles(),
            backendError = if (gateway == null) "Backend is not configured." else null,
        )
    )
    val state: StateFlow<BunchUiState> = _state.asStateFlow()

    /**
     * Per-message attachment downloads, kept separate from the main Workspace UI state.
     */
    internal val _downloads = MutableStateFlow<Map<String, AttachmentDownload>>(emptyMap())
    val downloads: StateFlow<Map<String, AttachmentDownload>> = _downloads.asStateFlow()

    internal var toastJob: Job? = null
    internal var pendingPushChatId: String? = null
    internal var splashDone = false
    internal var pendingLockPin: String? = null
    internal var backgroundedAtMs: Long = 0L

    init {
        PushRuntime.init(getApplication())
        // Cache the last persisted values so every toast/scroll state emission does not hit disk.
        lastSavedMutedIds = store.loadMutedChatIds()
        lastSavedNotifications = store.loadNotificationsEnabled()
        viewModelScope.launch {
            _state
                .map { s -> s.chats to s.settings.notifications }
                .distinctUntilChanged { old, new -> old.first === new.first && old.second == new.second }
                .collect { (chats, notifications) ->
                    val muted = chats.asSequence().filter { it.isMuted }.map { it.id }.toSet()
                    PushRuntime.update(muted, notifications)
                    if (muted != lastSavedMutedIds) {
                        lastSavedMutedIds = muted
                        store.saveMutedChatIds(muted)
                    }
                    if (notifications != lastSavedNotifications) {
                        lastSavedNotifications = notifications
                        store.saveNotificationsEnabled(notifications)
                    }
                }
        }
        // Show the last saved Workspace immediately, even when the server is offline.
        store.loadCachedWorkspaceUserId()?.let { cachedUserId ->
            store.loadCachedWorkspace(cachedUserId)?.let { raw ->
                WorkspaceCache.decode(raw)?.let { cached ->
                    // Presence is only meaningful while the server connection is live. Never
                    // render a cached online dot while the first sync is still in flight.
                    val cachedSnapshot = cached.snapshot.copy(
                        chats = cached.snapshot.chats.map { chat ->
                            if (chat.isOnline) chat.copy(isOnline = false) else chat
                        },
                    )
                    applyRemoteWorkspace(cachedSnapshot)
                    dispatch(WorkspaceEvent.SupportHistoryLoaded(cached.supportHistory, null))
                }
            }
        }
        viewModelScope.launch {
            delay(600)
            finishSplash()
        }
    }

    /** Opens a chat tapped in a push notification once the workspace is loaded. */
    fun openChatFromNotification(chatId: String) {
        if (chatId.isBlank()) return
        pendingPushChatId = chatId
        drainPendingPushChat()
    }

    internal fun drainPendingPushChat() {
        val chatId = pendingPushChatId ?: return
        val s = _state.value
        if (s.appLockMode != null) return
        if (chatId != SUPPORT_CHAT_ID && s.chats.none { it.id == chatId }) return
        pendingPushChatId = null
        if (chatId == SUPPORT_CHAT_ID) openSupportChat() else openChat(chatId)
    }

    fun finishSplash() {
        if (splashDone) return
        splashDone = true
        viewModelScope.launch {
            val gw = gateway
            if (gw == null) {
                updateUiState {
                    it.copy(
                        showSplash = false,
                        showOnboarding = true,
                        onboardingStep = OnboardingStep.WELCOME,
                        backendError = "Backend is not configured. Set SUPABASE_URL and SUPABASE_ANON_KEY.",
                    )
                }
                showToast("Backend is not configured")
                return@launch
            }
            try {
                val userId = gw.awaitSession()
                if (userId != null && !gw.isSessionValid()) {
                    handleRemoteSignOut()
                    return@launch
                }
                if (userId != null) {
                    // A transient failure while loading the workspace must never log the user out.
                    var lastError: Exception? = null
                    for (attempt in 0 until 3) {
                        try {
                            val result = gw.syncWorkspace(deviceKey)
                            applyRemoteWorkspace(result.snapshot)
                            dispatch(WorkspaceEvent.SupportHistoryLoaded(result.supportHistory, _state.value.activeChatId))
                            persistWorkspaceCache(result.snapshot, result.supportHistory)
                            finishAuth(lockImmediately = _state.value.appLockEnabled)
                            startRemoteSync()
                            startPresenceHeartbeat()
                            return@launch
                        } catch (e: kotlinx.coroutines.CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            lastError = e
                            if (attempt < 2) delay(500L * (attempt + 1))
                        }
                    }
                    val hasCachedChats = _state.value.chats.isNotEmpty()
                    val wasOffline = _state.value.isOffline
                    updateUiState {
                        it.copy(
                            showSplash = false,
                            showOnboarding = false,
                            previewMode = if (hasCachedChats) PreviewMode.NORMAL else PreviewMode.ERROR,
                            isOffline = true,
                            chats = if (it.chats.any { c -> c.isOnline }) {
                                it.chats.map { c -> if (c.isOnline) c.copy(isOnline = false) else c }
                            } else it.chats,
                            // Starting offline must not skip the device PIN gate.
                            appLockMode = if (it.appLockEnabled) AppLockMode.UNLOCK else it.appLockMode,
                            appLockError = "",
                            backendError = "Can’t reach the backend: ${lastError?.message?.take(80) ?: "connection error"}",
                        )
                    }
                    if (!wasOffline) {
                        showToast(if (hasCachedChats) "Offline — showing saved chats" else "Can’t reach the backend")
                    }
                    // Keep the app live: the heartbeat retries and picks the server up again.
                    startRemoteSync()
                    startPresenceHeartbeat()
                    return@launch
                }
                updateUiState {
                    it.copy(
                        showSplash = false,
                        showOnboarding = true,
                        onboardingStep = OnboardingStep.WELCOME,
                        onboardingHistory = emptyList(),
                        onboardingError = "",
                        backendError = null,
                    )
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                // If a persisted session still exists, keep the user signed in and let them retry.
                if (gw.currentUserId() != null) {
                    val hasCachedChats = _state.value.chats.isNotEmpty()
                    val wasOffline = _state.value.isOffline
                    updateUiState {
                        it.copy(
                            showSplash = false,
                            showOnboarding = false,
                            previewMode = if (hasCachedChats) PreviewMode.NORMAL else PreviewMode.ERROR,
                            isOffline = true,
                            chats = if (it.chats.any { c -> c.isOnline }) {
                                it.chats.map { c -> if (c.isOnline) c.copy(isOnline = false) else c }
                            } else it.chats,
                            // Starting offline must not skip the device PIN gate.
                            appLockMode = if (it.appLockEnabled) AppLockMode.UNLOCK else it.appLockMode,
                            appLockError = "",
                            backendError = "Can’t reach the backend: ${e.message?.take(80) ?: "connection error"}",
                        )
                    }
                    if (!wasOffline) {
                        showToast(if (hasCachedChats) "Offline — showing saved chats" else "Can’t reach the backend")
                    }
                    startRemoteSync()
                    startPresenceHeartbeat()
                } else {
                    updateUiState {
                        it.copy(
                            showSplash = false,
                            showOnboarding = true,
                            onboardingStep = OnboardingStep.WELCOME,
                            backendError = "Can’t reach the backend: ${e.message?.take(80) ?: "connection error"}",
                        )
                    }
                    showToast("Can’t reach the backend")
                }
            }
        }
    }

    // ---- Supabase sync ----

    internal fun localThemeMode(): String = when (store.loadDarkOverride()) {
        true -> "Dark"
        false -> "Light"
        null -> "System"
    }

    /** Single entry point into the Workspace module; callers and tests share this seam. */
    internal fun dispatch(event: WorkspaceEvent) {
        val effects = synchronized(stateLock) {
            val result = reconciler.reconcile(workspace, event)
            workspace = result.state
            if (event is WorkspaceEvent.SupportHistoryLoaded && workspace.seenSupportMessageIds.isNotEmpty()) {
                store.saveSeenSupportMessageIds(workspace.seenSupportMessageIds)
            }
            val w = workspace
            _state.update { s ->
                s.copy(
                    chats = w.chats,
                    meName = w.meName,
                    meFirst = w.meFirst,
                    meLast = w.meLast,
                    meDob = w.meDob,
                    mePhone = w.mePhone,
                    mePhoto = w.mePhoto,
                    personInfo = w.personInfo,
                    usernames = w.usernames,
                    picsMap = w.picsMap,
                    baseContacts = w.baseContacts,
                    extraContacts = w.extraContacts,
                    blockedNames = w.blockedNames,
                    blockedUserIds = w.blockedUserIds,
                    devices = w.devices,
                    // Only a server snapshot brings new settings. Other events hold the copy from the
                    // last snapshot, which would briefly undo a choice the user has just made.
                    settings = if (event is WorkspaceEvent.SnapshotLoaded) w.settings else s.settings,
                )
            }
            result.effects
        }
        if (event is WorkspaceEvent.IncomingMessage) notifyFromRealtime(event, _state.value)
        effects.forEach { effect ->
            when (effect) {
                is WorkspaceEffect.Toast -> showToast(effect.message)
                is WorkspaceEffect.Receipt -> remoteCall(refresh = false) { gateway ->
                    gateway.submit(
                        WorkspaceCommand.ManageChat(
                            if (effect.isRead) WorkspaceCommand.ChatAction.MarkRead(effect.chatId)
                            else WorkspaceCommand.ChatAction.MarkDelivered(effect.chatId),
                        ),
                    )
                }
                WorkspaceEffect.RefreshWorkspace -> scheduleRemoteRefresh()
            }
        }
    }

    internal fun applySync(result: WorkspaceSyncResult) {
        applyRemoteWorkspace(result.snapshot)
        dispatch(WorkspaceEvent.SupportHistoryLoaded(result.supportHistory, _state.value.activeChatId))
        persistWorkspaceCache(result.snapshot, result.supportHistory)
    }

    private fun persistWorkspaceCache(snapshot: WorkspaceSnapshot, supportHistory: List<ChatMessage>) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                store.saveCachedWorkspace(snapshot.meId, WorkspaceCache.encode(snapshot, supportHistory))
            }
        }
    }

    /** Realtime fallback so messages notify while the app is running, even before FCM is configured. */
    internal fun notifyFromRealtime(event: WorkspaceEvent.IncomingMessage, s: BunchUiState) {
        if (event.message.isMe || event.senderId == event.currentUserId) return
        if (event.senderId != null && event.senderId in s.blockedUserIds) return
        val chat = s.chats.firstOrNull { it.id == event.chatId } ?: return
        if (chat.isBlocked) return
        val sender = event.message.sender.ifBlank { chat.name }
        if (s.isBlockedName(sender)) return
        val push = PushMessage(
            messageId = event.message.id,
            chatId = chat.id,
            chatName = chat.name,
            senderName = sender,
            body = event.message.text.ifBlank { "Sent an attachment" },
            isGroup = chat.isGroup,
            isSupport = chat.isSupport,
        )
        val notifier = PushNotifierHolder.get(getApplication())
        if (PushPolicy.shouldNotify(
                message = push,
                notificationsEnabled = s.settings.notifications,
                mutedChatIds = s.chats.filter { it.isMuted }.map { it.id }.toSet(),
                systemNotificationsEnabled = notifier.areNotificationsEnabled(),
                appInForeground = PushRuntime.snapshot().appInForeground,
            )
        ) {
            runCatching { notifier.show(push) }
        }
    }

    internal fun applyRemoteWorkspace(ws: WorkspaceSnapshot) {
        // Theme, colour scheme, doodle style and app icon are device-local only:
        // never let a remote workspace refresh overwrite what this device has chosen.
        val synced = ws.copy(
            settings = ws.settings.copy(
                themeMode = localThemeMode(),
                colorScheme = store.loadColorScheme(),
                doodleStyle = store.loadDoodleStyle(),
                appIcon = store.loadAppIcon(),
                hasPass = true,
            ),
        )
        dispatch(WorkspaceEvent.SnapshotLoaded(synced, _state.value.activeChatId))
        updateUiState { s ->
            s.copy(
                showSplash = false,
                // Don't dismiss the initial recovery-code screen when a background
                // refresh finishes during sign-up.
                showOnboarding = s.showOnboarding && s.onboardingStep == OnboardingStep.CODE,
                previewMode = PreviewMode.NORMAL,
                isOffline = false,
                backendError = null,
            )
        }
        drainPendingSends()
        drainPendingPushChat()
    }

    /** Flush the outbound queue in send order as soon as the server is reachable. */
    internal fun drainPendingSends() {
        val repo = gateway
        if (repo == null || !remoteSessionActive || workspace.pendingSends.isEmpty()) return
        if (sendQueueJob?.isActive == true) return
        sendQueueJob = viewModelScope.launch {
            while (isActive && remoteSessionActive && workspace.pendingSends.isNotEmpty()) {
                val next = workspace.pendingSends.first()
                // A large attachment is staged on IO before it can be streamed to Storage.
                val staging = next.attachmentFilePath?.let { pendingAttachmentStaging[next.message.id] }
                if (staging != null && staging.await() != true) break
                val sent = try {
                    runCatching { repo.awaitSession() }
                    val action = if (next.isSupport) {
                        WorkspaceCommand.MessageAction.SendSupport(
                            next.message.text.ifBlank { next.message.file?.fileName.orEmpty() },
                            "support",
                        )
                    } else {
                        WorkspaceCommand.MessageAction.Send(
                            message = next.message,
                            chatId = next.chatId,
                            attachmentBytes = next.attachmentBytes,
                            nameToUserId = next.nameToUserId,
                            attachmentFilePath = next.attachmentFilePath,
                        )
                    }
                    repo.submit(WorkspaceCommand.ManageMessage(action))
                    remoteAttachmentBytes.remove(next.message.id)
                    pendingAttachmentStaging.remove(next.message.id)
                    val stagedPath = remoteAttachmentPaths.remove(next.message.id)
                    if (stagedPath != null) {
                        withContext(Dispatchers.IO) { runCatching { File(stagedPath).delete() } }
                    }
                    dispatch(WorkspaceEvent.SendSettled(next.chatId, next.message.id, MsgStatus.SENT))
                    if (next.isSupport) refreshSupportThread() else scheduleRemoteRefresh()
                    true
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (_: Exception) {
                    false
                }
                // One pass per trigger; the presence heartbeat, Realtime events
                // and workspace refreshes retry once the server comes back.
                if (!sent) break
            }
        }
    }

    internal fun startRemoteSync() {
        val gw = gateway ?: return
        remoteSessionActive = true
        if (remoteSyncJob?.isActive == true) return
        remoteSyncJob = gw.observeEvents { workspace.userIdToName }
            .onEach { handleWorkspaceEvent(it) }
            .launchIn(viewModelScope)
    }

    /** Called when the server has revoked this device's session (e.g. device removed). */
    internal fun handleRemoteSignOut() {
        stopRemoteSync()
        store.clearCachedWorkspace()
        dispatch(WorkspaceEvent.SignedOut)
        updateUiState {
            it.copy(
                showSplash = false,
                showOnboarding = true,
                isOffline = false,
                onboardingStep = OnboardingStep.WELCOME,
                onboardingHistory = emptyList(),
                chats = emptyList(),
                devices = emptyList(),
                activeChatId = null,
                profileOpen = false,
                settingsPath = emptyList(),
                currentTab = MainTab.CHATS,
            )
        }
        showToast("This device was signed out")
    }

    internal fun startPresenceHeartbeat() {
        presenceJob?.cancel()
        // First heartbeat is immediate and runs on the caller's dispatcher so
        // sign-in and device registration settle deterministically.
        viewModelScope.launch {
            updateRemotePresence()
            scheduleRemoteRefresh()
            drainPendingSends()
        }
        presenceJob = viewModelScope.launch(Dispatchers.IO) {
            while (isActive) {
                // Poll faster while messages are waiting so queued sends flush
                // promptly as soon as the server comes back online.
                delay(if (workspace.pendingSends.isNotEmpty()) 3_000 else 15_000)
                val repo = gateway
                if (repo != null && !repo.isSessionValid()) {
                    withContext(Dispatchers.Main) { handleRemoteSignOut() }
                    break
                }
                updateRemotePresence()
                drainPendingSends()
                // Fallback when Realtime is unavailable: keep presence, read
                // receipts and the outbound queue fresh while the app is open.
                // While offline this is also the reconnect loop: a successful sync
                // clears isOffline and restores live presence.
                if (_state.value.isOffline || _state.value.activeChatId != null) {
                    runCatching { refreshRemoteWorkspace() }
                }
            }
        }
    }

    /** A failed heartbeat also invalidates presence when no chat refresh is active. */
    internal suspend fun updateRemotePresence() {
        val gw = gateway ?: return
        try {
            gw.submit(WorkspaceCommand.ManageAccount(WorkspaceCommand.AccountAction.RegisterDevice(deviceKey, deviceModelLabel, "Android app")))
            gw.submit(WorkspaceCommand.ManageAccount(WorkspaceCommand.AccountAction.UpdatePresence(true, deviceKey)))
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            goOffline("Can’t reach the backend: ${e.message?.take(80) ?: "connection error"}")
        }
    }

    internal fun stopRemoteSync() {
        remoteSessionActive = false
        remoteSyncJob?.cancel()
        remoteSyncJob = null
        remoteRefreshJob?.cancel()
        remoteRefreshJob = null
        presenceJob?.cancel()
        presenceJob = null
        sendQueueJob?.cancel()
        sendQueueJob = null
        dispatch(WorkspaceEvent.QueueCleared)
        remoteAttachmentBytes.clear()
        pendingAttachmentStaging.values.forEach { it.cancel() }
        pendingAttachmentStaging.clear()
        val stagedPaths = remoteAttachmentPaths.values.toList()
        remoteAttachmentPaths.clear()
        viewModelScope.launch(Dispatchers.IO) {
            stagedPaths.forEach { runCatching { File(it).delete() } }
        }
        _downloads.value = emptyMap()
    }

    internal suspend fun handleWorkspaceEvent(event: WorkspaceEvent) {
        if (!remoteSessionActive) return
        drainPendingSends()
        dispatch(if (event is WorkspaceEvent.IncomingMessage) event.copy(activeChatId = _state.value.activeChatId) else event)
    }

    /** Loads the next older page when the user scrolls to the top of a chat. */
    fun loadOlderMessages(chatId: String) {
        val gw = gateway ?: return
        if (!remoteSessionActive) return
        val chat = workspace.chats.firstOrNull { it.id == chatId } ?: return
        if (!chat.hasMoreHistory || chat.loadingOlderHistory) return
        val oldest = chat.history.orEmpty().firstOrNull { it.createdAt.isNotBlank() } ?: return
        dispatch(WorkspaceEvent.LoadingOlderMessages(chatId, true))
        viewModelScope.launch {
            try {
                val page = gw.loadOlderMessages(
                    chatId = chatId,
                    before = MessageCursor(oldest.createdAt, oldest.id),
                    userIdToName = { workspace.userIdToName },
                    limit = MESSAGES_PAGE_SIZE,
                )
                dispatch(WorkspaceEvent.OlderMessagesLoaded(chatId, page.messages, page.hasMore))
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("BunchViewModel", "Failed to load older messages for $chatId", e)
                dispatch(WorkspaceEvent.LoadingOlderMessages(chatId, false))
                showToast("Couldn’t load older messages")
            }
        }
    }

    internal fun scheduleRemoteRefresh() {
        if (!remoteSessionActive) return
        remoteRefreshJob?.cancel()
        remoteRefreshJob = viewModelScope.launch {
            delay(400)
            refreshRemoteWorkspace()
        }
    }

    internal suspend fun refreshRemoteWorkspace() {
        val gw = gateway ?: return
        try {
            val result = gw.syncWorkspace(deviceKey)
            applyRemoteWorkspace(result.snapshot)
            dispatch(WorkspaceEvent.SupportHistoryLoaded(result.supportHistory, _state.value.activeChatId))
        } catch (e: kotlinx.coroutines.CancellationException) {
            // Cancellation is a lifecycle event (sign-out or a rescheduled refresh), not an outage.
            throw e
        } catch (e: Exception) {
            // Keep the last known UI state when the connection drops, but stop pretending
            // the accounts in it are still online: presence is server-owned.
            Log.w("BunchViewModel", "Workspace refresh failed", e)
            goOffline("Can’t reach the backend: ${e.message?.take(80) ?: "connection error"}")
        }
    }

    /**
     * Marks the workspace offline. The cached chats stay readable, but presence from the last
     * snapshot is stale, so every other account reads as offline until a sync succeeds.
     * The toast fires once per transition so a flapping connection cannot spam it.
     */
    internal fun goOffline(errorMessage: String? = null) {
        val wasOffline = _state.value.isOffline
        val hasCachedChats = _state.value.chats.isNotEmpty()
        updateUiState { s ->
            val chats = if (s.chats.any { it.isOnline }) {
                s.chats.map { if (it.isOnline) it.copy(isOnline = false) else it }
            } else s.chats
            s.copy(
                isOffline = true,
                chats = chats,
                backendError = errorMessage ?: s.backendError,
            )
        }
        if (!wasOffline) {
            showToast(if (hasCachedChats) "Offline — showing saved chats" else "Can’t reach the backend")
        }
    }

    internal suspend fun refreshSupportThread() {
        val repo = gateway ?: return
        val history = try {
            repo.loadSupportHistory()
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("BunchViewModel", "Support thread refresh failed", e)
            return
        }
        dispatch(WorkspaceEvent.SupportHistoryLoaded(history, _state.value.activeChatId))
    }

    internal fun remoteCall(
        refresh: Boolean = true,
        block: suspend (WorkspaceGateway) -> Unit,
    ) {
        val repo = gateway
        if (!remoteSessionActive || repo == null) {
            showToast("Not connected to backend")
            return
        }
        viewModelScope.launch {
            try {
                block(repo)
                if (refresh) scheduleRemoteRefresh()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                showToast("Couldn’t sync: ${e.message?.take(60) ?: "connection error"}")
                scheduleRemoteRefresh()
            }
        }
    }

    internal suspend fun submitNow(command: WorkspaceCommand): WorkspaceResult? =
        checkNotNull(gateway) { "Backend is not configured" }.submit(command)

    internal suspend fun <T> withWorkspace(block: suspend (WorkspaceGateway) -> T): T {
        val repo = gateway ?: throw IllegalStateException("Backend is not configured")
        if (!remoteSessionActive) throw IllegalStateException("Not signed in")
        return block(repo)
    }

    internal fun syncSettings() {
        val settings = _state.value.settings
        remoteCall(refresh = false) { it.submit(WorkspaceCommand.ManageAccount(WorkspaceCommand.AccountAction.UpdateSettings(settings))) }
    }

    internal fun syncBlockedNames() {
        val names = _state.value.blockedNames.toList()
        remoteCall(refresh = false) { it.submit(WorkspaceCommand.ManageAccount(WorkspaceCommand.AccountAction.ReplaceBlockedNames(names))) }
    }

    internal fun syncChatPrefs(chatId: String, preferences: WorkspaceCommand.ChatPreferences) {
        remoteCall(refresh = false) { it.submit(WorkspaceCommand.ManageChat(WorkspaceCommand.ChatAction.UpdatePrefs(chatId, preferences))) }
    }

    internal fun readUriBytes(uriString: String?): ByteArray? {
        if (uriString.isNullOrBlank()) return null
        return try {
            val uri = uriString.toUri()
            getApplication<Application>().contentResolver.openInputStream(uri)?.use { it.readBytes() }
        } catch (_: Exception) {
            null
        }
    }

    internal suspend fun uploadAvatarIfNeeded(photoUri: String?): String? {
        if (photoUri.isNullOrBlank()) return null
        // A content:/file: URI is only valid on this device until its permission expires.
        // Always upload it to Storage and store the returned public URL on the account.
        if (!photoUri.startsWith("content:") && !photoUri.startsWith("file:")) return photoUri
        val repo = gateway ?: return null
        val bytes = readUriBytes(photoUri) ?: return null
        val mime = try {
            getApplication<Application>().contentResolver.getType(photoUri.toUri()) ?: "image/jpeg"
        } catch (_: Exception) {
            "image/jpeg"
        }
        return try {
            val url = (repo.submit(WorkspaceCommand.UploadAvatar(bytes, mime)) as WorkspaceResult.Text).value
            url.takeIf { it.startsWith("http") }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            // Never persist a content:/file: URI that won't survive a restart or permission expiry.
            null
        }
    }

    fun showToast(message: String) {
        toastJob?.cancel()
        updateUiState { it.copy(toastMessage = message) }
        toastJob = viewModelScope.launch {
            delay(2200)
            updateUiState { it.copy(toastMessage = null) }
        }
    }

    fun dismissDialog() {
        updateUiState { it.copy(dialog = null) }
    }

    fun openActionSheet(title: String, actions: List<SheetAction>) {
        updateUiState { it.copy(dialog = DialogState.ActionSheet(title, actions)) }
    }

    fun openFormSheet(
        title: String,
        fields: List<FormFieldSpec>,
        submitLabel: String,
        onSubmit: suspend (List<String>) -> String?,
    ) {
        updateUiState { it.copy(dialog = DialogState.FormSheet(title, fields, submitLabel, onSubmit)) }
    }

    internal fun later(block: () -> Unit) {
        viewModelScope.launch {
            delay(230)
            block()
        }
    }

    internal fun errorMessage(e: Exception, fallback: String): String =
        e.message?.take(100)?.ifBlank { fallback } ?: fallback

    // ---- Theme ----

    fun toggleDarkTheme(currentlyDark: Boolean) {
        val next = !currentlyDark
        store.saveDarkOverride(next)
        updateUiState {
            it.copy(
                darkOverride = next,
                settings = it.settings.copy(themeMode = if (next) "Dark" else "Light"),
            )
        }
    }

    fun applyThemeModeSetting(mode: String) {
        val override = when (mode) {
            "Dark" -> true
            "Light" -> false
            else -> null
        }
        store.saveDarkOverride(override)
        updateUiState {
            it.copy(
                darkOverride = override,
                settings = it.settings.copy(themeMode = mode),
            )
        }
    }

    fun applyColorScheme(label: String) {
        val scheme = AppColorScheme.fromLabelOrNull(label) ?: return
        val current = store.loadRecentColorSchemes().mapNotNull(AppColorScheme::fromLabelOrNull)
            .ifEmpty { AppColorScheme.DEFAULT_QUICK_SCHEMES }
        val slots = AppColorScheme.updateQuickColors(current, scheme).map { it.label }
        val saved = store.applyColorScheme(scheme.label, slots)
        updateUiState {
            it.copy(
                settings = it.settings.copy(colorScheme = scheme.label),
                recentColorSchemes = saved,
            )
        }
        showToast("Color scheme: ${scheme.label}")
    }

    fun applyDoodleStyle(label: String) {
        store.saveDoodleStyle(label)
        updateUiState { it.copy(settings = it.settings.copy(doodleStyle = label)) }
        showToast("Chat doodles: $label")
    }

    // ---- App Lock ----


    // AppLockFlows.kt
    fun appLockTimeoutLabel(seconds: Int = _state.value.appLockTimeoutSec): String = appLockTimeoutLabelImpl(seconds)
    fun startAppLockFlow(mode: AppLockMode) = startAppLockFlowImpl(mode)
    fun dismissAppLockFlow() = dismissAppLockFlowImpl()
    fun clearAppLockError() = clearAppLockErrorImpl()
    fun lockAppNow() = lockAppNowImpl()
    fun onAppStopped() = onAppStoppedImpl()
    fun onAppStarted() = onAppStartedImpl()
    internal fun hashAppLockPin(pin: String): String = hashAppLockPinImpl(pin)

    fun submitAppLockPin(pin: String) = submitAppLockPinImpl(pin)
    fun openAppLockTimeoutSheet() = openAppLockTimeoutSheetImpl()

    // AuthFlows.kt
    fun setTermsVisible(visible: Boolean) = setTermsVisibleImpl(visible)
    fun onboardingBack() = onboardingBackImpl()
    fun onboardingGo(next: OnboardingStep, clearHistory: Boolean = false) = onboardingGoImpl(next, clearHistory)
    fun setOnboardingError(msg: String) = setOnboardingErrorImpl(msg)
    fun updateOnboardingDraft(
        countryIso: String? = null,
        phoneDigits: String? = null,
        first: String? = null,
        last: String? = null,
        uname: String? = null,
        dob: String? = null,
        bio: String? = null,
        photoUri: String? = null,
    ) = updateOnboardingDraftImpl(countryIso, phoneDigits, first, last, uname, dob, bio, photoUri)
    fun submitPhone(countryIso: String, rawPhone: String) = submitPhoneImpl(countryIso, rawPhone)
    fun submitLogin(password: String) = submitLoginImpl(password)
    fun submitForgotPassword(codeInput: String, newPw: String, confirmPw: String) = submitForgotPasswordImpl(codeInput, newPw, confirmPw)
    fun submitCreateAccountStep(
        firstRaw: String,
        lastRaw: String,
        unameRaw: String,
        pw: String,
        confirmPw: String,
    ) = submitCreateAccountStepImpl(firstRaw, lastRaw, unameRaw, pw, confirmPw)
    fun isOldEnough(isoDob: String): Boolean = isOldEnoughImpl(isoDob)
    fun submitProfileStep(dob: String, bio: String, agreed: Boolean) = submitProfileStepImpl(dob, bio, agreed)
    fun finishRecoveryCodeStep() = finishRecoveryCodeStepImpl()
    internal fun finishAuth(lockImmediately: Boolean = false) = finishAuthImpl(lockImmediately)
    fun regenerateRecoveryCode() = regenerateRecoveryCodeImpl()
    fun promptLogout() = promptLogoutImpl()
    internal fun performLogout() = performLogoutImpl()
    fun promptDeleteAccount() = promptDeleteAccountImpl()

    // ChatListFlows.kt
    fun selectTab(tab: MainTab) = selectTabImpl(tab)
    fun setMainSearchQuery(q: String) = setMainSearchQueryImpl(q)
    fun setMainMenuOpen(open: Boolean) = setMainMenuOpenImpl(open)
    fun retryLoadChats() = retryLoadChatsImpl()
    fun markAllRead() = markAllReadImpl()
    fun selectChatRow(chatId: String?) = selectChatRowImpl(chatId)
    fun toggleChatRowSelection(chatId: String) = toggleChatRowSelectionImpl(chatId)
    fun clearSelectedChatRows() = clearSelectedChatRowsImpl()
    fun togglePinSelectedRow() = togglePinSelectedRowImpl()
    fun toggleFavSelectedRow() = toggleFavSelectedRowImpl()
    fun deleteSelectedRow() = deleteSelectedRowImpl()
    fun openSelectedRowMore() = openSelectedRowMoreImpl()
    internal fun clearChatLocally(chatId: String) = clearChatLocallyImpl(chatId)

    // MessageActions.kt
    fun openChat(chatId: String) = openChatImpl(chatId)
    fun closeChat() = closeChatImpl()
    fun toggleChatSearch() = toggleChatSearchImpl()
    fun openChatSearchDirectly() = openChatSearchDirectlyImpl()
    fun setChatSearchQuery(q: String) = setChatSearchQueryImpl(q)
    fun selectMessage(index: Int?) = selectMessageImpl(index)
    fun selectMessageById(messageId: String?) = selectMessageByIdImpl(messageId)
    fun toggleActiveChatFav() = toggleActiveChatFavImpl()
    fun startReply(index: Int) = startReplyImpl(index)
    fun cancelReply() = cancelReplyImpl()
    fun reactToMessage(index: Int, emoji: String) = reactToMessageImpl(index, emoji)
    fun togglePinSelectedMessage() = togglePinSelectedMessageImpl()
    internal fun removeMessageLocally(chatId: String, messageId: String) = removeMessageLocallyImpl(chatId, messageId)
    fun retryPendingMessage(chatId: String, messageId: String) = retryPendingMessageImpl(chatId, messageId)
    fun openPendingMessageSheet(chatId: String, messageId: String) = openPendingMessageSheetImpl(chatId, messageId)
    fun clearLastSentMessageId(messageId: String) {
        updateUiState { if (it.lastSentMessageId == messageId) it.copy(lastSentMessageId = null) else it }
    }
    fun deleteSelectedMessage() = deleteSelectedMessageImpl()
    fun sendMessage(
        text: String,
        chatIdOverride: String? = null,
        forwarded: Boolean = false,
        file: FileAttachment? = null,
        poll: PollData? = null,
        sharedContact: SharedContactData? = null,
    ) = sendMessageImpl(text, chatIdOverride, forwarded, file, poll, sharedContact)
    fun sendPoll(poll: PollData) = sendPollImpl(poll)
    fun votePoll(msgIndex: Int, optionId: String) = votePollImpl(msgIndex, optionId)
    fun sendSharedContact(contact: SharedContactData) = sendSharedContactImpl(contact)
    fun attachFileUri(uri: Uri) = attachFileUriImpl(uri)
    fun downloadAttachment(messageId: String, file: FileAttachment, silent: Boolean = false) =
        downloadAttachmentImpl(messageId, file, silent)
    fun hydrateSavedDownloads(messages: List<ChatMessage>) = hydrateSavedDownloadsImpl(messages)
    fun attachRecentFile(entry: RecentFileEntry) = attachRecentFileImpl(entry)
    fun unblockActiveChat() = unblockActiveChatImpl()

    // ChatModeration.kt
    fun openChatMoreSheet() = openChatMoreSheetImpl()
    fun askBlock(chatId: String) = askBlockImpl(chatId)
    fun askReport(chatId: String) = askReportImpl(chatId)
    fun toggleMute(chatId: String) = toggleMuteImpl(chatId)
    fun toggleProfileFav(chatId: String) = toggleProfileFavImpl(chatId)
    fun openProfile(chatId: String?) = openProfileImpl(chatId)
    fun closeProfile() = closeProfileImpl()
    fun openProfileDocsOrLinks(kind: String) = openProfileDocsOrLinksImpl(kind)
    fun openMemberSheet(chatId: String, memberIndex: Int) = openMemberSheetImpl(chatId, memberIndex)
    fun openFlareSheet(chatId: String) = openFlareSheetImpl(chatId)
    fun openAddPersonToGroupSheet(personName: String) = openAddPersonToGroupSheetImpl(personName)
    fun addPersonToGroup(groupId: String, personName: String) = addPersonToGroupImpl(groupId, personName)
    fun promptLeaveGroup(chatId: String) = promptLeaveGroupImpl(chatId)
    fun openSupportChat() = openSupportChatImpl()

    // SettingsFlows.kt
    fun refreshNetworkUsage() = refreshNetworkUsageImpl()
    fun openSettingsScreen(key: String) = openSettingsScreenImpl(key)
    fun settingsBack() = settingsBackImpl()
    fun toggleSettingSwitch(key: String) = toggleSettingSwitchImpl(key)
    fun openSettingOptionSheet(key: String) = openSettingOptionSheetImpl(key)
    fun promptRemoveDevice(index: Int) = promptRemoveDeviceImpl(index)
    fun unblockPerson(name: String) = unblockPersonImpl(name)
    fun toggleBlockedPicker(name: String) = toggleBlockedPickerImpl(name)
    fun commitBlockedPicker() = commitBlockedPickerImpl()
    fun openChangeUsernameSheet() = openChangeUsernameSheetImpl()
    fun openChangePhoneSheet() = openChangePhoneSheetImpl()
    fun openChangePasswordSheet() = openChangePasswordSheetImpl()
    fun openFeedbackSheet() = openFeedbackSheetImpl()
    fun backupAllChats() = backupAllChatsImpl()

    // DirectoryFlows.kt
    fun openNewChatList() = openNewChatListImpl()
    fun openForwardOverlay(msg: ChatMessage) = openForwardOverlayImpl(msg)
    fun forwardMessageTo(chatId: String, msg: ChatMessage) = forwardMessageToImpl(chatId, msg)
    fun openAddMembersOverlay(chatId: String) = openAddMembersOverlayImpl(chatId)
    fun commitAddMembers(chatId: String) = commitAddMembersImpl(chatId)
    fun openEditGroupOverlay(chatId: String) = openEditGroupOverlayImpl(chatId)
    fun saveEditGroup(chatId: String, rawName: String, desc: String, newPhotoUri: String?) = saveEditGroupImpl(chatId, rawName, desc, newPhotoUri)
    fun openEditContactNameOverlay(chatId: String) = openEditContactNameOverlayImpl(chatId)
    fun saveContactName(chatId: String, newNameRaw: String) = saveContactNameImpl(chatId, newNameRaw)
    fun openEditMeOverlay() = openEditMeOverlayImpl()
    fun saveEditMe(
        firstRaw: String,
        lastRaw: String,
        unameRaw: String,
        bioRaw: String,
        dobRaw: String,
        photoUri: String?,
    ) = saveEditMeImpl(firstRaw, lastRaw, unameRaw, bioRaw, dobRaw, photoUri)
    fun closeNewChatOverlay() = closeNewChatOverlayImpl()
    fun setNewChatRoute(route: NewChatRoute?) = setNewChatRouteImpl(route)
    fun setNewChatPickMode(pick: Boolean) = setNewChatPickModeImpl(pick)
    fun toggleNewChatSearch() = toggleNewChatSearchImpl()
    fun setNewChatSearchQuery(q: String) = setNewChatSearchQueryImpl(q)
    fun toggleNewChatSelectedPerson(name: String, enterPickMode: Boolean = false) = toggleNewChatSelectedPersonImpl(name, enterPickMode)
    fun startChatWithPerson(name: String) = startChatWithPersonImpl(name)
    fun openSelfChat() = openSelfChatImpl()
    fun proceedToGroupName() = proceedToGroupNameImpl()
    fun createGroup(
        rawName: String,
        description: String = "",
        photoUri: String? = null,
    ) = createGroupImpl(rawName, description, photoUri)
    fun lookupContact(id: String): Triple<String, String?, String?>? = lookupContactImpl(id)
    fun saveNewContact(idRaw: String, firstRaw: String, lastRaw: String) = saveNewContactImpl(idRaw, firstRaw, lastRaw)
    fun copyToClipboard(text: String, successToast: String) = copyToClipboardImpl(text, successToast)
    fun shareUsername(name: String) = shareUsernameImpl(name)
    fun buildChatExportText(targets: List<ChatItem>): String = buildChatExportTextImpl(targets)
    internal fun exportFileUri(fileName: String, text: String): Uri? = exportFileUriImpl(fileName, text)
    fun exportChats(targets: List<ChatItem>) = exportChatsImpl(targets)
    internal fun buildExportShareIntent(context: Context, fileName: String, uri: Uri): Intent =
        buildExportShareIntentImpl(context, fileName, uri)
}
