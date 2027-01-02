package com.bunch.ui

import com.bunch.workspace.WorkspaceCommand
import androidx.lifecycle.viewModelScope
import com.bunch.data.ChatItem
import com.bunch.data.MainTab
import com.bunch.data.OnboardingStep
import com.bunch.data.PreviewMode
import com.bunch.data.SheetAction
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch



internal fun BunchViewModel.selectTabImpl(tab: MainTab) {
    val order = listOf(MainTab.CHATS, MainTab.FAVOURITES, MainTab.GROUPS, MainTab.SETTINGS, MainTab.PROFILE)
    updateUiState { s ->
        val dir = (order.indexOf(tab) - order.indexOf(s.currentTab)).coerceIn(-1, 1)
        s.copy(
            currentTab = tab,
            tabSlideDir = dir,
            selectedChatRowIds = emptySet(),
            showMainMenu = false,
            settingsPath = emptyList(),
            settingsReturnToProfile = false,
            profileOpen = tab == MainTab.PROFILE,
            profileChatId = null,
            profileDocsOrLinksView = null,
        )
    }
    }

internal fun BunchViewModel.setMainSearchQueryImpl(q: String) {
    updateUiState { it.copy(searchQuery = q) }
    }

internal fun BunchViewModel.setMainMenuOpenImpl(open: Boolean) {
    updateUiState { it.copy(showMainMenu = open) }
    }

internal fun BunchViewModel.retryLoadChatsImpl() {
    val repo = gateway ?: return
    val needsHeartbeat = !remoteSessionActive
    updateUiState {
        it.copy(
            showSplash = false,
            showOnboarding = false,
            previewMode = PreviewMode.NORMAL,
            backendError = null,
        )
    }
    viewModelScope.launch {
        try {
            val userId = repo.awaitSession()
            if (userId != null && !repo.isSessionValid()) {
                handleRemoteSignOut()
                return@launch
            }
            if (userId == null) {
                if (_state.value.chats.isEmpty()) {
                    updateUiState {
                        it.copy(showOnboarding = true, onboardingStep = OnboardingStep.WELCOME)
                    }
                } else {
                    goOffline("Offline — showing saved chats")
                }
                return@launch
            }
            applySync(repo.syncWorkspace(deviceKey))
            startRemoteSync()
            if (needsHeartbeat) startPresenceHeartbeat()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val hasCachedChats = _state.value.chats.isNotEmpty()
            updateUiState {
                it.copy(previewMode = if (hasCachedChats) PreviewMode.NORMAL else PreviewMode.ERROR)
            }
            goOffline("Can’t reach the backend: ${e.message?.take(80) ?: "connection error"}")
        }
    }
    }

internal fun BunchViewModel.markAllReadImpl() {
    updateUiState { s ->
        s.copy(
            showMainMenu = false,
            chats = s.chats.map { it.copy(unreadCount = 0) },
        )
    }
    if (remoteSessionActive) {
        remoteCall(refresh = false) { it.submit(WorkspaceCommand.ManageChat(WorkspaceCommand.ChatAction.MarkAllRead)) }
    }
    showToast("All chats marked as read")
    }

internal fun BunchViewModel.selectChatRowImpl(chatId: String?) {
    updateUiState { it.copy(selectedChatRowIds = if (chatId == null) emptySet() else setOf(chatId)) }
    }

internal fun BunchViewModel.toggleChatRowSelectionImpl(chatId: String) {
    updateUiState { s ->
        val next = if (chatId in s.selectedChatRowIds) {
            s.selectedChatRowIds - chatId
        } else {
            s.selectedChatRowIds + chatId
        }
        s.copy(selectedChatRowIds = next)
    }
    }

internal fun BunchViewModel.clearSelectedChatRowsImpl() {
    updateUiState { it.copy(selectedChatRowIds = emptySet()) }
    }

internal fun BunchViewModel.selectedNonSupportRowsImpl(): List<ChatItem> =
    _state.value.selectedChatRows.filterNot { it.isSupport }

internal fun BunchViewModel.selectedNonSupportRowImpl(): ChatItem? =
    selectedNonSupportRowsImpl().singleOrNull()

internal fun BunchViewModel.togglePinSelectedRowImpl() {
    val rows = selectedNonSupportRowsImpl()
    if (rows.isEmpty()) return
    val targetPinned = !rows.all { it.isPinned }
    val ids = rows.mapTo(mutableSetOf()) { it.id }
    updateUiState { s ->
        s.copy(
            selectedChatRowIds = emptySet(),
            chats = s.chats.map { if (it.id in ids) it.copy(isPinned = targetPinned) else it },
        )
    }
    rows.forEach { syncChatPrefs(it.id, WorkspaceCommand.ChatPreferences(pinned = targetPinned)) }
    showToast(
        when {
            rows.size == 1 && targetPinned -> "Chat pinned"
            rows.size == 1 -> "Chat unpinned"
            targetPinned -> "${rows.size} chats pinned"
            else -> "${rows.size} chats unpinned"
        }
    )
    }

internal fun BunchViewModel.toggleFavSelectedRowImpl() {
    val rows = selectedNonSupportRowsImpl()
    if (rows.isEmpty()) return
    val targetFav = !rows.all { it.isFav }
    val ids = rows.mapTo(mutableSetOf()) { it.id }
    updateUiState { s ->
        s.copy(
            selectedChatRowIds = emptySet(),
            chats = s.chats.map { if (it.id in ids) it.copy(isFav = targetFav) else it },
        )
    }
    rows.forEach { syncChatPrefs(it.id, WorkspaceCommand.ChatPreferences(favourite = targetFav)) }
    showToast(
        when {
            rows.size == 1 && targetFav -> "Added to favourites"
            rows.size == 1 -> "Removed from favourites"
            targetFav -> "${rows.size} added to favourites"
            else -> "${rows.size} removed from favourites"
        }
    )
    }

internal fun BunchViewModel.deleteSelectedRowImpl() {
    val rows = selectedNonSupportRowsImpl()
    if (rows.isEmpty()) return
    val single = rows.singleOrNull()
    val ids = rows.mapTo(mutableSetOf()) { it.id }
    openActionSheet(
        title = if (single != null) "Delete chat with ${single.name}?" else "Delete ${rows.size} chats?",
        actions = listOf(
            SheetAction(if (single != null) "Delete chat" else "Delete ${rows.size} chats", isDanger = true) {
                updateUiState { s ->
                    s.copy(
                        selectedChatRowIds = emptySet(),
                        chats = s.chats.filterNot { it.id in ids },
                    )
                }
                rows.forEach { syncChatPrefs(it.id, WorkspaceCommand.ChatPreferences(hidden = true)) }
            },
        ),
    )
    }

internal fun BunchViewModel.openSelectedRowMoreImpl() {
    val rows = selectedNonSupportRowsImpl()
    if (rows.isEmpty()) return
    val c = rows.singleOrNull()
    if (c == null) {
        val ids = rows.mapTo(mutableSetOf()) { it.id }
        openActionSheet(
            title = "${rows.size} chats selected",
            actions = listOf(
                SheetAction("Mark as unread") {
                    updateUiState { s ->
                        s.copy(
                            selectedChatRowIds = emptySet(),
                            chats = s.chats.map {
                                if (it.id in ids) it.copy(unreadCount = if (it.unreadCount > 0) it.unreadCount else 1) else it
                            },
                        )
                    }
                    rows.forEach { row ->
                        remoteCall(refresh = false) {
                            it.submit(WorkspaceCommand.ManageChat(WorkspaceCommand.ChatAction.MarkUnread(row.id)))
                        }
                    }
                },
                SheetAction("Export chats") {
                    exportChats(rows)
                    clearSelectedChatRows()
                },
                SheetAction("Clear chats", isDanger = true) {
                    later {
                        openActionSheet(
                            title = "Clear messages in ${rows.size} chats?",
                            actions = listOf(
                                SheetAction("Clear chats", isDanger = true) {
                                    val nowIso = java.time.Instant.now().toString()
                                    updateUiState { s ->
                                        s.copy(
                                            selectedChatRowIds = emptySet(),
                                            chats = s.chats.map {
                                                if (it.id in ids) it.copy(history = emptyList(), lastMessage = "", lastTime = "", status = null) else it
                                            },
                                        )
                                    }
                                    rows.forEach { row ->
                                        syncChatPrefs(row.id, WorkspaceCommand.ChatPreferences(clearedAt = nowIso))
                                    }
                                },
                            ),
                        )
                    }
                },
            ),
        )
        return
    }
    openActionSheet(
        title = c.name,
        actions = listOf(
            SheetAction("View profile") {
                clearSelectedChatRows()
                openProfile(c.id)
            },
            SheetAction("Clear chat") {
                later {
                    openActionSheet(
                        title = "Clear all messages?",
                        actions = listOf(
                            SheetAction("Clear chat", isDanger = true) {
                                clearChatLocally(c.id)
                                syncChatPrefs(c.id, WorkspaceCommand.ChatPreferences(clearedAt = java.time.Instant.now().toString()))
                            },
                        ),
                    )
                }
            },
            SheetAction(
                label = if (c.isBlocked) "Unblock" else if (c.isGroup) "Block group" else "Block user",
                isDanger = !c.isBlocked,
            ) {
                clearSelectedChatRows()
                askBlock(c.id)
            },
            SheetAction("Export chat") {
                exportChats(listOf(c))
                clearSelectedChatRows()
            },
            SheetAction("Mark as unread") {
                updateUiState { s ->
                    s.copy(
                        selectedChatRowIds = emptySet(),
                        chats = s.chats.map {
                            if (it.id == c.id) it.copy(unreadCount = if (it.unreadCount > 0) it.unreadCount else 1) else it
                        },
                    )
                }
                remoteCall(refresh = false) { it.submit(WorkspaceCommand.ManageChat(WorkspaceCommand.ChatAction.MarkUnread(c.id))) }
            },
        ),
    )
    }

internal fun BunchViewModel.clearChatLocallyImpl(chatId: String) {
    updateUiState { s ->
        s.copy(
            selectedChatRowIds = emptySet(),
            chats = s.chats.map {
                if (it.id == chatId) it.copy(history = emptyList(), lastMessage = "", lastTime = "", status = null) else it
            },
        )
    }
    }
