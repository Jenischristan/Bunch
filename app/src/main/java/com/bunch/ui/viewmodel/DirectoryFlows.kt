package com.bunch.ui

import com.bunch.workspace.usernameAvailable
import com.bunch.workspace.WorkspaceCommand
import com.bunch.workspace.WorkspaceResult
import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.bunch.data.BunchFormatting
import com.bunch.data.ChatItem
import com.bunch.data.ChatMessage
import com.bunch.data.MainTab
import kotlinx.coroutines.flow.update
import java.io.File
import java.util.Locale
import java.util.UUID
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue



internal fun BunchViewModel.openNewChatListImpl() {
    updateUiState {
        it.copy(
            newChatRoute = NewChatRoute.List,
            newChatPickMode = false,
            newChatSearchOpen = false,
            newChatSearchQuery = "",
            newChatSelectedPeople = emptySet(),
        )
    }
    }

internal fun BunchViewModel.openForwardOverlayImpl(msg: ChatMessage) {
    updateUiState {
        it.copy(
            selectedMessageId = null,
            newChatRoute = NewChatRoute.Forward(msg),
        )
    }
    }

internal fun BunchViewModel.forwardMessageToImpl(chatId: String, msg: ChatMessage) {
    updateUiState { it.copy(newChatRoute = null) }
    openChat(chatId)
    sendMessage(
        text = msg.text,
        chatIdOverride = chatId,
        forwarded = true,
        file = msg.file,
        poll = msg.poll,
        sharedContact = msg.sharedContact,
    )
    showToast("Forwarded")
    }

internal fun BunchViewModel.openAddMembersOverlayImpl(chatId: String) {
    val s = _state.value
    val c = s.chats.firstOrNull { it.id == chatId } ?: return
    if (!c.members.any { it.name == s.meName && it.isAdmin }) {
        showToast("Only admins can add members")
        return
    }
    updateUiState {
        it.copy(
            newChatRoute = NewChatRoute.AddMembers(chatId),
            newChatSelectedPeople = emptySet(),
        )
    }
    }

internal fun BunchViewModel.commitAddMembersImpl(chatId: String) {
    val sel = _state.value.newChatSelectedPeople
    if (sel.isEmpty()) {
        showToast("Select at least one person")
        return
    }
    sel.forEach { n -> addPersonToGroup(chatId, n) }
    updateUiState { it.copy(newChatRoute = null, newChatSelectedPeople = emptySet()) }
    }

internal fun BunchViewModel.openEditGroupOverlayImpl(chatId: String) {
    val s = _state.value
    val c = s.chats.firstOrNull { it.id == chatId } ?: return
    if (!c.members.any { it.name == s.meName && it.isAdmin }) {
        showToast("Only admins can edit the group")
        return
    }
    updateUiState { it.copy(newChatRoute = NewChatRoute.EditGroup(chatId)) }
    }

internal fun BunchViewModel.saveEditGroupImpl(chatId: String, rawName: String, desc: String, newPhotoUri: String?) {
    val s = _state.value
    val c = s.chats.firstOrNull { it.id == chatId } ?: return
    val name = BunchFormatting.sanitizeName(rawName)
    if (name.isBlank() || s.chats.any { it.id != chatId && it.name == name }) {
        showToast("Enter a name that isn’t used")
        return
    }
    remoteCall(refresh = true) { repo ->
        val ref = newPhotoUri?.let { uploadAvatarIfNeeded(it) }
        repo.submit(WorkspaceCommand.ManageChat(WorkspaceCommand.ChatAction.UpdateDetails(
            chatId = chatId,
            name = name,
            description = desc.trim(),
            avatarRefs = ref?.let { listOf(it) } ?: c.avatar,
        )))
    }
    updateUiState { it.copy(newChatRoute = null) }
    showToast("Group saved")
    }

internal fun BunchViewModel.openEditContactNameOverlayImpl(chatId: String) {
    updateUiState { it.copy(newChatRoute = NewChatRoute.EditName(chatId)) }
    }

internal fun BunchViewModel.saveContactNameImpl(chatId: String, newNameRaw: String) {
    val c = _state.value.chats.firstOrNull { it.id == chatId } ?: return
    val newName = BunchFormatting.sanitizeName(newNameRaw)
    val oldName = c.name
    if (newName.isBlank() || newName == _state.value.meName ||
        _state.value.allPeople().filterNot { it == oldName }.contains(newName)
    ) {
        showToast("That name is empty or already used")
        return
    }
    if (oldName != newName) {
        val otherUserId = if (!c.isGroup && !c.isSupport) workspace.chatDirectOtherId[chatId] else null
        val wasBlocked = oldName in _state.value.blockedNames
        if (wasBlocked) {
            updateUiState { s ->
                s.copy(blockedNames = (s.blockedNames - oldName) + newName)
            }
        }
        remoteCall(refresh = true) { repo ->
            if (otherUserId != null) {
                repo.submit(
                    WorkspaceCommand.ManageAccount(
                        WorkspaceCommand.AccountAction.SaveContact(
                            id = UUID.randomUUID().toString(),
                            ownerId = repo.currentUserId().orEmpty(),
                            contactId = otherUserId,
                            displayName = newName,
                            username = _state.value.usernames[oldName]?.takeIf { it.isNotBlank() },
                            phone = _state.value.personInfo[oldName]?.phone?.takeIf { it.isNotBlank() },
                        ),
                    ),
                )
            } else {
                repo.submit(WorkspaceCommand.ManageAccount(WorkspaceCommand.AccountAction.RenameContactByDisplayName(oldName, newName)))
            }
            if (wasBlocked) {
                repo.submit(
                    WorkspaceCommand.ManageAccount(
                        WorkspaceCommand.AccountAction.ReplaceBlockedNames(_state.value.blockedNames.toList()),
                    ),
                )
            }
        }
    }
    updateUiState { it.copy(newChatRoute = null) }
    }

internal fun BunchViewModel.openEditMeOverlayImpl() {
    updateUiState { it.copy(newChatRoute = NewChatRoute.EditMe) }
    }

internal fun BunchViewModel.saveEditMeImpl(
    firstRaw: String,
    lastRaw: String,
    unameRaw: String,
    bioRaw: String,
    dobRaw: String,
    photoUri: String?,
    ) {
    val s = _state.value
    val first = BunchFormatting.sanitizeName(firstRaw)
    val last = BunchFormatting.sanitizeName(lastRaw)
    val fullName = "$first $last".trim()
    val u = unameRaw.trim().lowercase(Locale.US)
    if (first.isBlank()) {
        showToast("Enter your first name")
        return
    }
    if (!Regex("^[a-z0-9_]{3,20}$").matches(u)) {
        showToast("Username: 3–20 letters, numbers or _")
        return
    }
    if (!isOldEnough(dobRaw)) {
        showToast("You need to be 13 or older")
        return
    }
    if (fullName != s.meName && (s.allPeople().contains(fullName) || s.chats.any { it.name == fullName })) {
        showToast("That name is already used")
        return
    }
    remoteCall(refresh = true) { repo ->
        if (u != s.settings.uname && !repo.usernameAvailable(u)) {
            showToast("That username is taken")
            return@remoteCall
        }
        val ref = uploadAvatarIfNeeded(photoUri)
        val localUploadFailed = !photoUri.isNullOrBlank() &&
            (photoUri.startsWith("content:") || photoUri.startsWith("file:")) && ref == null
        if (localUploadFailed) {
            showToast("Couldn’t upload photo")
        }
        val updates = mutableMapOf<String, String?>(
            "first_name" to first,
            "last_name" to last,
            "full_name" to fullName,
            "username" to u,
            "dob" to dobRaw,
            "bio" to bioRaw.trim(),
        )
        if (!localUploadFailed) updates["avatar_url"] = ref
        repo.submit(WorkspaceCommand.ManageAccount(WorkspaceCommand.AccountAction.UpdateProfile(updates)))
    }
    updateUiState { st ->
        st.copy(
            newChatRoute = null,
            currentTab = MainTab.PROFILE,
            profileOpen = true,
            profileChatId = null,
        )
    }
    showToast("Profile saved")
    }

internal fun BunchViewModel.closeNewChatOverlayImpl() {
    updateUiState { s ->
        when (s.newChatRoute) {
            is NewChatRoute.List -> if (s.newChatPickMode) {
                s.copy(newChatPickMode = false, newChatSelectedPeople = emptySet())
            } else {
                s.copy(newChatRoute = null)
            }
            is NewChatRoute.Contact, is NewChatRoute.GroupName -> s.copy(newChatRoute = NewChatRoute.List)
            else -> s.copy(newChatRoute = null)
        }
    }
    }

internal fun BunchViewModel.setNewChatRouteImpl(route: NewChatRoute?) {
    updateUiState { it.copy(newChatRoute = route) }
    }

internal fun BunchViewModel.setNewChatPickModeImpl(pick: Boolean) {
    updateUiState { it.copy(newChatPickMode = pick) }
    }

internal fun BunchViewModel.toggleNewChatSearchImpl() {
    updateUiState { s ->
        s.copy(newChatSearchOpen = !s.newChatSearchOpen, newChatSearchQuery = "")
    }
    }

internal fun BunchViewModel.setNewChatSearchQueryImpl(q: String) {
    updateUiState { it.copy(newChatSearchQuery = q) }
    }

internal fun BunchViewModel.toggleNewChatSelectedPersonImpl(name: String, enterPickMode: Boolean = false) {
    updateUiState { s ->
        val next = if (name in s.newChatSelectedPeople) s.newChatSelectedPeople - name else s.newChatSelectedPeople + name
        s.copy(
            newChatPickMode = enterPickMode || s.newChatPickMode,
            newChatSelectedPeople = next,
        )
    }
    }

internal fun BunchViewModel.startChatWithPersonImpl(name: String) {
    val s = _state.value
    if (name == s.meName && s.meName.isNotBlank()) {
        openSelfChat()
        return
    }
    if (remoteSessionActive) {
        val uid = workspace.nameToUserId[name]
            ?: workspace.userIdToName.entries.firstOrNull { it.value == name }?.key
        if (uid == null) {
            showToast("Couldn’t find $name on the server")
            return
        }
        remoteCall(refresh = false) { repo ->
            val chatId = (repo.submit(WorkspaceCommand.ManageChat(WorkspaceCommand.ChatAction.CreateDirect(uid))) as WorkspaceResult.Text).value
            refreshRemoteWorkspace()
            updateUiState { it.copy(newChatRoute = null, currentTab = MainTab.CHATS, profileOpen = false) }
            openChat(chatId)
        }
        return
    }
    showToast("Not connected to backend")
    }

internal fun BunchViewModel.openSelfChatImpl() {
    val meId = gateway?.currentUserId()
    if (meId == null || !remoteSessionActive) {
        showToast("Not connected to backend")
        return
    }
    remoteCall(refresh = false) { repo ->
        val chatId = (repo.submit(WorkspaceCommand.ManageChat(WorkspaceCommand.ChatAction.CreateDirect(meId))) as WorkspaceResult.Text).value
        refreshRemoteWorkspace()
        updateUiState { it.copy(newChatRoute = null, currentTab = MainTab.CHATS, profileOpen = false) }
        openChat(chatId)
    }
    }

internal fun BunchViewModel.proceedToGroupNameImpl() {
    if (_state.value.newChatSelectedPeople.isEmpty()) {
        showToast("Select at least one person")
        return
    }
    updateUiState { it.copy(newChatRoute = NewChatRoute.GroupName) }
    }

internal fun BunchViewModel.createGroupImpl(
    rawName: String,
    description: String = "",
    photoUri: String? = null,
    ) {
    val s = _state.value
    val name = BunchFormatting.sanitizeName(rawName)
    if (name.isBlank() || s.chats.any { it.name == name }) {
        showToast("Enter a new group name")
        return
    }
    val memberIds = s.newChatSelectedPeople.mapNotNull { workspace.nameToUserId[it] }
    if (memberIds.isEmpty() && s.newChatSelectedPeople.isNotEmpty()) {
        showToast("None of the selected people were found on the server")
        return
    }
    remoteCall(refresh = false) { repo ->
        val avatarRef = uploadAvatarIfNeeded(photoUri)
        val chatId = (repo.submit(WorkspaceCommand.ManageChat(WorkspaceCommand.ChatAction.CreateGroup(
            id = UUID.randomUUID().toString(),
            name = name,
            memberIds = memberIds,
            avatarRefs = avatarRef?.let { listOf(it) }.orEmpty(),
            description = description.trim(),
        ))) as WorkspaceResult.Text).value
        refreshRemoteWorkspace()
        updateUiState {
            it.copy(
                newChatRoute = null,
                newChatPickMode = false,
                newChatSelectedPeople = emptySet(),
                currentTab = MainTab.GROUPS,
                profileOpen = false,
            )
        }
        openChat(chatId)
    }
    }

internal fun BunchViewModel.lookupContactImpl(id: String): Triple<String, String?, String?>? {
    val s = _state.value
    val u = id.trim().lowercase(Locale.US).removePrefix("@")
    val digits = id.replace(Regex("\\D"), "")
    fun samePhone(p: String?): Boolean {
        if (digits.length < 10) return false
        val cleaned = p.orEmpty().replace(Regex("\\D"), "")
        return cleaned.endsWith(digits)
    }
    val known = s.usernames.entries.firstOrNull { it.value == u }?.key
        ?: s.personInfo.entries.firstOrNull { samePhone(it.value.phone) }?.key
    if (known != null) return Triple(known, s.usernames[known], s.personInfo[known]?.phone)
    val directChat = s.chats.firstOrNull { c ->
        !c.isGroup && !c.isSupport && s.usernameFor(c.name).removePrefix("@") == u
    }
    if (directChat != null) return Triple(directChat.name, s.usernames[directChat.name], s.personInfo[directChat.name]?.phone)
    return null
    }

internal fun BunchViewModel.saveNewContactImpl(idRaw: String, firstRaw: String, lastRaw: String) {
    val id = idRaw.trim()
    val typed = BunchFormatting.sanitizeName("$firstRaw $lastRaw")
    val isPhone = Regex("^\\+?[\\d ]{8,}$").matches(id)
    if (id.isBlank() && typed.isBlank()) {
        showToast("Enter a username or phone number")
        return
    }
    remoteCall(refresh = true) { repo ->
        // lookup_profile is security-definer and can resolve profiles that RLS hides from
        // loadWorkspace(), so use its id directly instead of looking it up by display name.
        val profile = if (id.isNotBlank()) {
            try {
                repo.submit(WorkspaceCommand.Lookup(WorkspaceCommand.LookupAction.Profile(id))) as? WorkspaceResult.ProfileLookup
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                showToast(errorMessage(e, "Couldn’t look up that user"))
                return@remoteCall
            }
        } else null
        val localHit = if (profile == null) lookupContact(id) else null
        val foundName = profile?.fullName?.ifBlank { profile.username } ?: localHit?.first
        val foundUsername = profile?.username?.ifBlank { null } ?: localHit?.second
        val foundPhone = profile?.phone ?: localHit?.third
        val foundUserId = profile?.id ?: foundName?.let { workspace.nameToUserId[it] }
        val meId = repo.currentUserId()
        if (foundUserId != null && meId != null && foundUserId == meId) {
            showToast("That’s your own account")
            return@remoteCall
        }
        val desiredName = typed.ifBlank { foundName.orEmpty() }
        if (desiredName.isBlank()) {
            showToast(if (!isPhone) "No one found with that username" else "Enter a first name")
            return@remoteCall
        }
        if (foundUserId == null && !isPhone) {
            showToast("No one found with that username")
            return@remoteCall
        }
        repo.submit(WorkspaceCommand.ManageAccount(WorkspaceCommand.AccountAction.SaveContact(
                id = UUID.randomUUID().toString(),
                ownerId = meId.orEmpty(),
                contactId = foundUserId,
                displayName = desiredName,
                username = foundUsername,
                phone = foundPhone ?: id.takeIf { isPhone },
        )))
        showToast("Contact saved")
        updateUiState {
            it.copy(
                newChatRoute = NewChatRoute.List,
                newChatPickMode = false,
                newChatSearchOpen = false,
                newChatSearchQuery = "",
            )
        }
    }
    }

internal fun BunchViewModel.copyToClipboardImpl(text: String, successToast: String) {
    val cm = getApplication<Application>().getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    if (cm != null) {
        cm.setPrimaryClip(ClipData.newPlainText("Bunch", text))
        showToast(successToast)
    } else {
        showToast("Couldn’t copy")
    }
    }

internal fun BunchViewModel.shareUsernameImpl(name: String) {
    val handle = _state.value.usernameFor(name)
    try {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TITLE, name)
            putExtra(Intent.EXTRA_TEXT, handle)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val chooser = Intent.createChooser(intent, name).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        getApplication<Application>().startActivity(chooser)
    } catch (_: Exception) {
        copyToClipboard(handle, "Username copied")
    }
    }

internal fun BunchViewModel.buildChatExportTextImpl(targets: List<ChatItem>): String =
    targets.joinToString("\n\n") { c ->
        var currentDay = ""
        val lines = c.history.orEmpty().joinToString("\n") { m ->
            if (!m.dateHeader.isNullOrBlank()) currentDay = m.dateHeader
            val author = if (m.isMe) _state.value.meName else m.sender.ifBlank { c.name }
            "[$currentDay ${BunchFormatting.formatTime12(m.time)}] $author: ${m.text}"
        }
        "# ${c.name}\n$lines"
    }


internal fun BunchViewModel.exportFileUriImpl(fileName: String, text: String): Uri? {
    val app = getApplication<Application>()
    val bytes = text.toByteArray(Charsets.UTF_8)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, fileName)
            put(MediaStore.Downloads.MIME_TYPE, "text/plain")
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val uri = runCatching {
            app.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
        }.getOrNull()
        if (uri != null) {
            val written = runCatching {
                app.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                app.contentResolver.update(uri, values, null, null)
                true
            }.getOrDefault(false)
            if (written) return uri
        }
    }
    // Fallback for older devices or when MediaStore is unavailable.
    val dir = app.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: app.cacheDir
    val file = File(dir, fileName)
    return runCatching {
        file.writeBytes(bytes)
        FileProvider.getUriForFile(app, "${app.packageName}.fileprovider", file)
    }.getOrNull()
    }

internal fun BunchViewModel.exportChatsImpl(targets: List<ChatItem>) {
    if (targets.isEmpty()) return
    val text = buildChatExportText(targets)
    val safeName = if (targets.size == 1) {
        targets.first().name.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "chat" }
    } else "bunch-backup"
    val fileName = "$safeName.txt"
    val uri = exportFileUri(fileName, text)
    if (uri == null) {
        showToast("Couldn’t export chat")
        return
    }
    showToast("Saved $fileName to Downloads")
    try {
        val app = getApplication<Application>()
        val intent = buildExportShareIntent(app, fileName, uri)
        app.startActivity(
            Intent.createChooser(intent, if (targets.size > 1) "Export chats" else "Export chat")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    } catch (_: Exception) {
        // The file is already saved to Downloads even if no share target is available.
    }
    }

internal fun BunchViewModel.buildExportShareIntentImpl(context: Context, fileName: String, uri: Uri): Intent =
    Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, fileName)
        putExtra(Intent.EXTRA_STREAM, uri)
        clipData = ClipData.newUri(context.contentResolver, fileName, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
