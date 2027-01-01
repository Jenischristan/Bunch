package com.bunch.ui

import com.bunch.workspace.WorkspaceCommand
import com.bunch.data.ChatItem
import com.bunch.data.FormFieldSpec
import com.bunch.data.MainTab
import com.bunch.data.SheetAction
import kotlinx.coroutines.flow.update



internal fun BunchViewModel.openChatMoreSheetImpl() {
    val c = _state.value.activeChat ?: return
    if (c.isSupport) {
        openActionSheet(
            c.name,
            listOf(
                SheetAction("Export chat") { exportChats(listOf(c)) },
                SheetAction("Clear history") {
                    later {
                        openActionSheet(
                            title = "Clear all messages?",
                            actions = listOf(
                                SheetAction("Clear history", isDanger = true) {
                                    clearChatLocally(c.id)
                                    c.history.orEmpty().forEach { msg ->
                                        remoteCall(refresh = false) { it.submit(WorkspaceCommand.ManageMessage(WorkspaceCommand.MessageAction.Delete(msg.id, WorkspaceCommand.DeleteScope.SUPPORT))) }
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
    val actions = buildList {
        add(SheetAction("View profile") { openProfile(c.id) })
        add(SheetAction(if (c.isGroup) "Share group" else "Share profile") { shareUsername(c.name) })
        if (c.isGroup) {
            add(SheetAction("Group members") { openProfile(c.id) })
            add(SheetAction("My flare") { later { openFlareSheet(c.id) } })
        }
        add(SheetAction("Export chat") { exportChats(listOf(c)) })
        add(SheetAction(if (c.isMuted) "Unmute notifications" else "Mute notifications") { toggleMute(c.id) })
        add(SheetAction("Clear history") {
            later {
                openActionSheet(
                    title = "Clear all messages?",
                    actions = listOf(
                        SheetAction("Clear history", isDanger = true) {
                            clearChatLocally(c.id)
                            syncChatPrefs(c.id, WorkspaceCommand.ChatPreferences(clearedAt = java.time.Instant.now().toString()))
                        },
                    ),
                )
            }
        })
        add(
            SheetAction(
                label = if (c.isBlocked) "Unblock" else if (c.isGroup) "Block group" else "Block user",
                isDanger = !c.isBlocked,
            ) { askBlock(c.id) }
        )
        add(SheetAction(if (c.isGroup) "Report group" else "Report user", isDanger = true) { askReport(c.id) })
    }
    openActionSheet(c.name, actions)
    }

internal fun BunchViewModel.askBlockImpl(chatId: String) {
    val c = _state.value.chats.firstOrNull { it.id == chatId } ?: return
    val otherId = workspace.chatDirectOtherId[chatId] ?: workspace.nameToUserId[c.name]
    if (c.isBlocked) {
        updateUiState { s ->
            s.copy(
                blockedNames = s.blockedNames - c.name,
                blockedUserIds = if (otherId != null) s.blockedUserIds - otherId else s.blockedUserIds,
                chats = s.chats.map { if (it.id == chatId) it.copy(isBlocked = false) else it },
            )
        }
        syncBlockedNames()
        showToast("Unblocked")
    } else {
        later {
            openActionSheet(
                title = "Block ${c.name}?",
                actions = listOf(
                    SheetAction("Block", isDanger = true) {
                        updateUiState { s ->
                            s.copy(
                                blockedNames = s.blockedNames + c.name,
                                blockedUserIds = if (otherId != null) s.blockedUserIds + otherId else s.blockedUserIds,
                                chats = s.chats.map {
                                    if (it.id == chatId) it.copy(isBlocked = true, isOnline = false, lastSeen = null) else it
                                },
                            )
                        }
                        syncBlockedNames()
                        showToast("Blocked")
                    },
                    SheetAction("Cancel") {},
                ),
            )
        }
    }
    }

internal fun BunchViewModel.askReportImpl(chatId: String) {
    val c = _state.value.chats.firstOrNull { it.id == chatId } ?: return
    val otherId = workspace.chatDirectOtherId[chatId] ?: workspace.nameToUserId[c.name]
    later {
        openActionSheet(
            title = "Report ${c.name}?",
            actions = listOf(
                SheetAction("Report", isDanger = true) {
                    remoteCall(refresh = false) { repo ->
                        repo.submit(WorkspaceCommand.ManageMessage(WorkspaceCommand.MessageAction.SendSupport(
                            "Reported ${c.name}", "report", mapOf("target" to c.name, "chatId" to chatId),
                            )))
                    }
                    showToast("Report sent")
                },
                SheetAction("Report and block", isDanger = true) {
                    updateUiState { s ->
                        s.copy(
                            blockedNames = s.blockedNames + c.name,
                            blockedUserIds = if (otherId != null) s.blockedUserIds + otherId else s.blockedUserIds,
                            chats = s.chats.map {
                                if (it.id == chatId) it.copy(isBlocked = true, isOnline = false, lastSeen = null) else it
                            },
                        )
                    }
                    syncBlockedNames()
                    remoteCall(refresh = false) { repo ->
                        repo.submit(WorkspaceCommand.ManageMessage(WorkspaceCommand.MessageAction.SendSupport(
                            "Reported and blocked ${c.name}", "report", mapOf("target" to c.name, "chatId" to chatId),
                            )))
                    }
                    showToast("Report sent and blocked")
                },
                SheetAction("Cancel") {},
            ),
        )
    }
    }

internal fun BunchViewModel.toggleMuteImpl(chatId: String) {
    val c = _state.value.chats.firstOrNull { it.id == chatId }?.takeUnless { it.isSupport } ?: return
    val next = !c.isMuted
    updateUiState { s ->
        s.copy(chats = s.chats.map { if (it.id == chatId) it.copy(isMuted = next) else it })
    }
    syncChatPrefs(chatId, WorkspaceCommand.ChatPreferences(muted = next))
    showToast(if (next) "Muted" else "Unmuted")
    }

internal fun BunchViewModel.toggleProfileFavImpl(chatId: String) {
    val c = _state.value.chats.firstOrNull { it.id == chatId }?.takeUnless { it.isSupport } ?: return
    val next = !c.isFav
    updateUiState { s ->
        s.copy(chats = s.chats.map { if (it.id == chatId) it.copy(isFav = next) else it })
    }
    syncChatPrefs(chatId, WorkspaceCommand.ChatPreferences(favourite = next))
    }

internal fun BunchViewModel.openProfileImpl(chatId: String?) {
    updateUiState { s ->
        s.copy(
            profileOpen = true,
            profileChatId = chatId,
            profileDocsOrLinksView = null,
        )
    }
    }

internal fun BunchViewModel.closeProfileImpl() {
    val s = _state.value
    if (s.profileDocsOrLinksView != null) {
        updateUiState { it.copy(profileDocsOrLinksView = null) }
    } else if (s.profileChatId != null) {
        updateUiState { it.copy(profileOpen = false, profileChatId = null) }
    } else {
        selectTab(MainTab.CHATS)
    }
    }

internal fun BunchViewModel.openProfileDocsOrLinksImpl(kind: String) {
    updateUiState { it.copy(profileDocsOrLinksView = kind) }
    }

internal fun BunchViewModel.openMemberSheetImpl(chatId: String, memberIndex: Int) {
    val s = _state.value
    val c = s.chats.firstOrNull { it.id == chatId } ?: return
    val m = c.members.getOrNull(memberIndex) ?: return
    if (m.name == s.meName) {
        openFlareSheet(chatId)
        return
    }
    val amAdmin = c.members.any { it.name == s.meName && it.isAdmin }
    if (!amAdmin) {
        showToast("Only admins can manage members")
        return
    }
    openActionSheet(
        title = m.name,
        actions = listOf(
            SheetAction(if (m.isAdmin) "Dismiss as admin" else "Make admin") {
                val newMem = c.members.mapIndexed { i, gm ->
                    if (i == memberIndex) gm.copy(isAdmin = !m.isAdmin) else gm
                }
                updateUiState { st ->
                    st.copy(chats = st.chats.map { if (it.id == chatId) it.copy(members = newMem) else it })
                }
                workspace.nameToUserId[m.name]?.let { uid ->
                    remoteCall(refresh = true) { it.submit(WorkspaceCommand.ManageChat(WorkspaceCommand.ChatAction.SetAdmin(chatId, uid, !m.isAdmin))) }
                }
            },
            SheetAction("Remove from group", isDanger = true) {
                val newMem = c.members.filterIndexed { i, _ -> i != memberIndex }
                updateUiState { st ->
                    st.copy(chats = st.chats.map { if (it.id == chatId) it.copy(members = newMem) else it })
                }
                workspace.nameToUserId[m.name]?.let { uid ->
                    remoteCall(refresh = true) { it.submit(WorkspaceCommand.ManageChat(WorkspaceCommand.ChatAction.RemoveMember(chatId, uid))) }
                }
            },
        ),
    )
    }

internal fun BunchViewModel.openFlareSheetImpl(chatId: String) {
    val s = _state.value
    val c = s.chats.firstOrNull { it.id == chatId }?.takeUnless { it.isSupport } ?: return
    openFormSheet(
        title = "Your flare in ${c.name}",
        fields = listOf(
            FormFieldSpec(
                key = "flare",
                placeholder = "Up to 20 characters, empty to remove",
                initialValue = c.flares[s.meName].orEmpty(),
                maxLength = 20,
            )
        ),
        submitLabel = "Save flare",
    ) { vals ->
        val v = vals.firstOrNull().orEmpty().trim().take(20)
        try {
            withWorkspace {
                it.submit(WorkspaceCommand.ManageChat(WorkspaceCommand.ChatAction.UpdatePrefs(
                    chatId, WorkspaceCommand.ChatPreferences(flare = v),
                )))
            }
            scheduleRemoteRefresh()
            null
        } catch (e: Exception) {
            errorMessage(e, "Couldn’t save your flare")
        }
    }
    }

internal fun BunchViewModel.openAddPersonToGroupSheetImpl(personName: String) {
    val groups = _state.value.chats.filter { it.isGroup }
    if (groups.isEmpty()) {
        showToast("Create a group first")
        return
    }
    openActionSheet(
        title = "Add to group",
        actions = groups.map { g ->
            SheetAction(g.name) { addPersonToGroup(g.id, personName) }
        },
    )
    }

internal fun BunchViewModel.addPersonToGroupImpl(groupId: String, personName: String) {
    val s = _state.value
    val g = s.chats.firstOrNull { it.id == groupId } ?: return
    val amAdmin = g.members.any { it.name == s.meName && it.isAdmin }
    if (!amAdmin) {
        showToast("Only admins can add members")
        return
    }
    if (g.members.any { it.name == personName }) {
        showToast("$personName is already in ${g.name}")
        return
    }
    val uid = workspace.nameToUserId[personName]
    if (uid == null) {
        showToast("Couldn’t find $personName on the server")
        return
    }
    remoteCall(refresh = true) { it.submit(WorkspaceCommand.ManageChat(WorkspaceCommand.ChatAction.AddMembers(groupId, listOf(uid)))) }
    showToast("Added to ${g.name}")
    }

internal fun BunchViewModel.promptLeaveGroupImpl(chatId: String) {
    val c = _state.value.chats.firstOrNull { it.id == chatId } ?: return
    later {
        openActionSheet(
            title = "Leave ${c.name}?",
            actions = listOf(
                SheetAction("Leave group", isDanger = true) {
                    updateUiState { s ->
                        s.copy(
                            chats = s.chats.filterNot { it.id == chatId },
                            profileOpen = false,
                            profileChatId = null,
                            activeChatId = null,
                            currentTab = MainTab.CHATS,
                        )
                    }
                    remoteCall(refresh = true) { repo ->
                        repo.currentUserId()?.let { repo.submit(WorkspaceCommand.ManageChat(WorkspaceCommand.ChatAction.RemoveMember(chatId, it))) }
                    }
                    showToast("You left ${c.name}")
                },
                SheetAction("Cancel") {},
            ),
        )
    }
    }

internal fun BunchViewModel.openSupportChatImpl() {
    selectTab(MainTab.CHATS)
    val support = _state.value.chats.firstOrNull { it.isSupport } ?: ChatItem(
        id = SUPPORT_CHAT_ID,
        name = SUPPORT_CHAT_NAME,
        isSupport = true,
        avatar = listOf("support"),
        lastMessage = "",
        lastTime = "",
        history = emptyList(),
        colorIndex = 0,
    )
    updateUiState { s ->
        s.copy(chats = s.chats.filterNot { it.isSupport } + support)
    }
    openChat(SUPPORT_CHAT_ID)
    remoteCall(refresh = false) { refreshSupportThread() }
    }
