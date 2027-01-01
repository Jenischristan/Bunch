package com.bunch.ui

import com.bunch.workspace.usernameAvailable
import com.bunch.workspace.WorkspaceCommand
import android.net.TrafficStats
import com.bunch.data.BunchOptions
import com.bunch.data.FormFieldSpec
import com.bunch.data.MainTab
import com.bunch.data.SheetAction
import kotlinx.coroutines.flow.update
import java.util.Locale



internal fun BunchViewModel.refreshNetworkUsageImpl() {
    val uid = android.os.Process.myUid()
    val rx = TrafficStats.getUidRxBytes(uid).coerceAtLeast(0L)
    val tx = TrafficStats.getUidTxBytes(uid).coerceAtLeast(0L)
    updateUiState { it.copy(networkRxBytes = rx, networkTxBytes = tx) }
    }

internal fun BunchViewModel.openSettingsScreenImpl(key: String) {
    if (key == "net") refreshNetworkUsage()
    if (key == "contact") {
        openSupportChat()
        return
    }
    updateUiState { s ->
        val fromOwnProfile = s.currentTab == MainTab.PROFILE
        s.copy(
            currentTab = if (fromOwnProfile) MainTab.PROFILE else MainTab.SETTINGS,
            profileOpen = fromOwnProfile,
            settingsReturnToProfile = fromOwnProfile || (s.currentTab == MainTab.SETTINGS && s.settingsReturnToProfile),
            settingsPath = s.settingsPath + key,
            blockedPickerSelected = if (key == "pick") emptySet() else s.blockedPickerSelected,
        )
    }
    }

internal fun BunchViewModel.settingsBackImpl() {
    updateUiState { s ->
        val next = s.settingsPath.dropLast(1)
        if (next.isEmpty() && s.settingsReturnToProfile) {
            s.copy(
                settingsPath = emptyList(),
                settingsReturnToProfile = false,
                currentTab = MainTab.PROFILE,
                profileOpen = true,
                profileChatId = null,
                profileDocsOrLinksView = null,
            )
        } else {
            s.copy(settingsPath = next)
        }
    }
    }

internal fun BunchViewModel.toggleSettingSwitchImpl(key: String) {
    updateUiState { s ->
        val st = s.settings
        s.copy(
            settings = when (key) {
                "enter" -> st.copy(enterSends = !st.enterSends)
                "receipts" -> st.copy(receipts = !st.receipts)
                "notify" -> st.copy(notifications = !st.notifications)
                else -> st
            }
        )
    }
    syncSettings()
    }

internal fun BunchViewModel.openSettingOptionSheetImpl(key: String) {
    val st = _state.value.settings
    val (title, options, current) = when (key) {
        "photo" -> Triple("Profile photo", BunchOptions.privacyOptions, st.photoPrivacy)
        "seen" -> Triple("Last seen", BunchOptions.privacyOptions, st.seenPrivacy)
        "online" -> Triple("Online status", BunchOptions.privacyOptions, st.onlinePrivacy)
        "about" -> Triple("About", BunchOptions.privacyOptions, st.aboutPrivacy)
        "links" -> Triple("Links I share", BunchOptions.privacyOptions, st.linksPrivacy)
        "groups" -> Triple("Who can add me to groups", BunchOptions.privacyOptions, st.groupsPrivacy)
        "font" -> Triple("Font size", BunchOptions.fontOptions, st.fontSize)
        "emoji" -> Triple("Default reaction", BunchOptions.emojiOptions, st.defaultEmoji)
        "mode" -> Triple("Theme", BunchOptions.themeOptions, st.themeMode)
        "dl" -> Triple("Auto-download files", BunchOptions.autoDownloadOptions, st.autoDownload)
        else -> return
    }
    openActionSheet(
        title = title,
        actions = options.map { opt ->
            SheetAction(if (opt == current) "✓ $opt" else opt) {
                when (key) {
                    "mode" -> applyThemeModeSetting(opt)
                    else -> {
                        updateUiState { s ->
                            val cur = s.settings
                            s.copy(
                                settings = when (key) {
                                    "photo" -> cur.copy(photoPrivacy = opt)
                                    "seen" -> cur.copy(seenPrivacy = opt)
                                    "online" -> cur.copy(onlinePrivacy = opt)
                                    "about" -> cur.copy(aboutPrivacy = opt)
                                    "links" -> cur.copy(linksPrivacy = opt)
                                    "groups" -> cur.copy(groupsPrivacy = opt)
                                    "font" -> cur.copy(fontSize = opt)
                                    "emoji" -> cur.copy(defaultEmoji = opt)
                                    "dl" -> cur.copy(autoDownload = opt)
                                    else -> cur
                                }
                            )
                        }
                        syncSettings()
                    }
                }
            }
        },
    )
    }

internal fun BunchViewModel.promptRemoveDeviceImpl(index: Int) {
    val dev = _state.value.devices.getOrNull(index) ?: return
    if (dev.isCurrent) {
        showToast("You can’t remove this phone")
        return
    }
    openActionSheet(
        title = "Remove ${dev.name}?",
        actions = listOf(
            SheetAction("Remove device", isDanger = true) {
                updateUiState { s ->
                    s.copy(devices = s.devices.filterIndexed { i, _ -> i != index })
                }
                workspace.deviceKeys[dev.name]?.let { key ->
                    remoteCall(refresh = true) { it.submit(WorkspaceCommand.ManageAccount(WorkspaceCommand.AccountAction.DeleteDevice(key))) }
                }
            },
        ),
    )
    }

internal fun BunchViewModel.unblockPersonImpl(name: String) {
    val uid = workspace.nameToUserId[name]
    updateUiState { s ->
        s.copy(
            blockedNames = s.blockedNames - name,
            blockedUserIds = if (uid != null) s.blockedUserIds - uid else s.blockedUserIds,
            chats = s.chats.map { if (it.name == name) it.copy(isBlocked = false) else it },
        )
    }
    syncBlockedNames()
    showToast("$name unblocked")
    }

internal fun BunchViewModel.toggleBlockedPickerImpl(name: String) {
    updateUiState { s ->
        val set = if (name in s.blockedPickerSelected) s.blockedPickerSelected - name else s.blockedPickerSelected + name
        s.copy(blockedPickerSelected = set)
    }
    }

internal fun BunchViewModel.commitBlockedPickerImpl() {
    val chosen = _state.value.blockedPickerSelected
    if (chosen.isEmpty()) {
        showToast("Select a contact first")
        return
    }
    val chosenIds = chosen.mapNotNull { workspace.nameToUserId[it] }.toSet()
    openActionSheet(
        title = "Block ${chosen.size} selected?",
        actions = listOf(
            SheetAction("Block", isDanger = true) {
                updateUiState { s ->
                    s.copy(
                        blockedNames = s.blockedNames + chosen,
                        blockedUserIds = s.blockedUserIds + chosenIds,
                        chats = s.chats.map {
                            if (it.name in chosen) it.copy(isBlocked = true, isOnline = false, lastSeen = null) else it
                        },
                        blockedPickerSelected = emptySet(),
                        settingsPath = s.settingsPath.dropLast(1),
                    )
                }
                syncBlockedNames()
            },
            SheetAction("Cancel") {},
        ),
    )
    }

internal fun BunchViewModel.openChangeUsernameSheetImpl() {
    val s = _state.value
    openFormSheet(
        title = "Change username",
        fields = listOf(
            FormFieldSpec("u", "New username", s.settings.uname.ifBlank { s.meName.lowercase(Locale.US) })
        ),
        submitLabel = "Save username",
    ) { vals ->
        val u = vals.firstOrNull().orEmpty().trim().lowercase(Locale.US)
        if (!Regex("^[a-z0-9_]{3,20}$").matches(u)) {
            "Use 3–20 letters, numbers or _"
        } else {
            try {
                withWorkspace { repo ->
                    if (u != _state.value.settings.uname && !repo.usernameAvailable(u)) {
                        throw IllegalStateException("That username is taken")
                    }
                    repo.submit(WorkspaceCommand.ManageAccount(WorkspaceCommand.AccountAction.UpdateProfile(mapOf("username" to u))))
                }
                scheduleRemoteRefresh()
                null
            } catch (e: Exception) {
                errorMessage(e, "Couldn’t change username")
            }
        }
    }
    }

internal fun BunchViewModel.openChangePhoneSheetImpl() {
    val s = _state.value
    openFormSheet(
        title = "Phone number",
        fields = listOf(
            FormFieldSpec("phone", "Phone number with country code", s.mePhone, isPhone = true)
        ),
        submitLabel = "Save number",
    ) { vals ->
        val n = vals.firstOrNull().orEmpty().trim()
        if (!Regex("^\\+\\d[\\d ]{6,17}$").matches(n)) {
            "Enter an unused number like +91 98765 43210"
        } else {
            try {
                withWorkspace { it.submit(WorkspaceCommand.Authenticate(WorkspaceCommand.AuthAction.ChangePhone(n))) }
                scheduleRemoteRefresh()
                null
            } catch (e: Exception) {
                errorMessage(e, "Couldn’t change your phone number")
            }
        }
    }
    }

internal fun BunchViewModel.openChangePasswordSheetImpl() {
    openFormSheet(
        title = "Change password",
        fields = listOf(
            FormFieldSpec("old", "Current password", isPassword = true),
            FormFieldSpec("new", "New password (8 or more)", isPassword = true),
            FormFieldSpec("rep", "Repeat new password", isPassword = true),
        ),
        submitLabel = "Change password",
    ) { vals ->
        val old = vals.getOrNull(0).orEmpty()
        val n = vals.getOrNull(1).orEmpty()
        val m = vals.getOrNull(2).orEmpty()
        if (n.length < 8) {
            "Use at least 8 characters"
        } else if (n != m) {
            "New passwords don’t match"
        } else {
            try {
                withWorkspace { it.submit(WorkspaceCommand.Authenticate(WorkspaceCommand.AuthAction.ChangePassword(old, n))) }
                showToast("Password changed")
                null
            } catch (e: Exception) {
                errorMessage(e, "Current password is wrong")
            }
        }
    }
    }

internal fun BunchViewModel.openFeedbackSheetImpl() {
    openFormSheet(
        title = "Send feedback",
        fields = listOf(FormFieldSpec("msg", "What should we know?", isMultiline = true)),
        submitLabel = "Send feedback",
    ) { vals ->
        val text = vals.firstOrNull().orEmpty().trim()
        if (text.isBlank()) {
            "Write something first"
        } else {
            try {
                withWorkspace { it.submit(WorkspaceCommand.ManageMessage(WorkspaceCommand.MessageAction.SendSupport(text, "feedback"))) }
                showToast("Feedback sent")
                null
            } catch (e: Exception) {
                errorMessage(e, "Couldn’t send feedback")
            }
        }
    }
    }

internal fun BunchViewModel.backupAllChatsImpl() {
    updateUiState { it.copy(settings = it.settings.copy(backupLabel = "Today")) }
    syncSettings()
    exportChats(_state.value.chats)
    }

internal fun BunchViewModel.applyAppIcon(label: String) {
    store.saveAppIcon(label)
    updateUiState { it.copy(settings = it.settings.copy(appIcon = label)) }
    syncSettings()
    showToast("Icon updates when you leave the app")
}
