package com.example.ui

import com.example.workspace.WorkspaceCommand
import androidx.lifecycle.viewModelScope
import com.example.data.ChatItem
import com.example.data.MainTab
import com.example.data.OnboardingStep
import com.example.data.PreviewMode
import com.example.data.SheetAction
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch



internal fun BunchViewModel.selectTabImpl(tab: MainTab) {
    val order = listOf(MainTab.CHATS, MainTab.FAVOURITES, MainTab.GROUPS, MainTab.SETTINGS, MainTab.PROFILE)
    _state.update { s ->
        val dir = (order.indexOf(tab) - order.indexOf(s.currentTab)).coerceIn(-1, 1)
        s.copy(
            currentTab = tab,
            tabSlideDir = dir,
            selectedChatRowId = null,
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
    _state.update { it.copy(searchQuery = q) }
    }

internal fun BunchViewModel.setMainMenuOpenImpl(open: Boolean) {
    _state.update { it.copy(showMainMenu = open) }
    }

internal fun BunchViewModel.retryLoadChatsImpl() {
    val repo = gateway ?: return
    val needsHeartbeat = !remoteSessionActive
    _state.update {
        it.copy(
            showSplash = false,
            showOnboarding = false,
            previewMode = PreviewMode.NORMAL,
            backendError = null,
        )
    }
    viewModelScope.launch {
        try {
            repo.awaitSession()
            if (repo.currentUserId() != null && !repo.isSessionValid()) {
                handleRemoteSignOut()
                return@launch
            }
            if (repo.currentUserId() == null) {
                _state.update {
                    it.copy(showOnboarding = true, onboardingStep = OnboardingStep.WELCOME)
                }
                return@launch
            }
            applySync(repo.syncWorkspace(deviceKey))
            startRemoteSync()
            if (needsHeartbeat) startPresenceHeartbeat()
        } catch (e: Exception) {
            _state.update {
                it.copy(
                    previewMode = PreviewMode.ERROR,
                    backendError = "Can’t reach the backend: ${e.message?.take(80) ?: "connection error"}",
                )
            }
            showToast("Can’t reach the backend")
        }
    }
    }

internal fun BunchViewModel.markAllReadImpl() {
    _state.update { s ->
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
    _state.update { it.copy(selectedChatRowId = chatId) }
    }

internal fun BunchViewModel.selectedNonSupportRowImpl(): ChatItem? =
    _state.value.selectedChatRow?.takeUnless { it.isSupport }

internal fun BunchViewModel.togglePinSelectedRowImpl() {
    val c = selectedNonSupportRowImpl() ?: return
    val wasPinned = c.isPinned
    _state.update { s ->
        s.copy(
            selectedChatRowId = null,
            chats = s.chats.map { if (it.id == c.id) it.copy(isPinned = !wasPinned) else it },
        )
    }
    syncChatPrefs(c.id, WorkspaceCommand.ChatPreferences(pinned = !wasPinned))
    showToast(if (wasPinned) "Chat unpinned" else "Chat pinned")
    }

internal fun BunchViewModel.toggleFavSelectedRowImpl() {
    val c = selectedNonSupportRowImpl() ?: return
    val wasFav = c.isFav
    _state.update { s ->
        s.copy(
            selectedChatRowId = null,
            chats = s.chats.map { if (it.id == c.id) it.copy(isFav = !wasFav) else it },
        )
    }
    syncChatPrefs(c.id, WorkspaceCommand.ChatPreferences(favourite = !wasFav))
    showToast(if (wasFav) "Removed from favourites" else "Added to favourites")
    }

internal fun BunchViewModel.deleteSelectedRowImpl() {
    val c = selectedNonSupportRowImpl() ?: return
    openActionSheet(
        title = "Delete chat with ${c.name}?",
        actions = listOf(
            SheetAction("Delete chat", isDanger = true) {
                _state.update { s ->
                    s.copy(
                        selectedChatRowId = null,
                        chats = s.chats.filterNot { it.id == c.id },
                    )
                }
                syncChatPrefs(c.id, WorkspaceCommand.ChatPreferences(hidden = true))
            },
        ),
    )
    }

internal fun BunchViewModel.openSelectedRowMoreImpl() {
    val c = selectedNonSupportRowImpl() ?: return
    openActionSheet(
        title = c.name,
        actions = listOf(
            SheetAction("View profile") {
                selectChatRow(null)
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
                selectChatRow(null)
                askBlock(c.id)
            },
            SheetAction("Export chat") {
                exportChats(listOf(c))
                selectChatRow(null)
            },
            SheetAction("Mark as unread") {
                _state.update { s ->
                    s.copy(
                        selectedChatRowId = null,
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
    _state.update { s ->
        s.copy(
            selectedChatRowId = null,
            chats = s.chats.map {
                if (it.id == chatId) it.copy(history = emptyList(), lastMessage = "", lastTime = "", status = null) else it
            },
        )
    }
    }
