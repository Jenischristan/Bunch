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
    updateUiState { it.copy(selectedChatRowId = chatId) }
    }

internal fun BunchViewModel.selectedNonSupportRowImpl(): ChatItem? =
    _state.value.selectedChatRow?.takeUnless { it.isSupport }

internal fun BunchViewModel.togglePinSelectedRowImpl() {
    val c = selectedNonSupportRowImpl() ?: return
    val wasPinned = c.isPinned
    updateUiState { s ->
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
    updateUiState { s ->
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
                updateUiState { s ->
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
                updateUiState { s ->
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
    updateUiState { s ->
        s.copy(
            selectedChatRowId = null,
            chats = s.chats.map {
                if (it.id == chatId) it.copy(history = emptyList(), lastMessage = "", lastTime = "", status = null) else it
            },
        )
    }
    }
