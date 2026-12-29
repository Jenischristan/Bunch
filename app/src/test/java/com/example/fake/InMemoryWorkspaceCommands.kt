package com.example.fake

import com.example.data.remote.ContactDto
import com.example.data.remote.toRemotePrefs
import com.example.data.remote.toRemoteSettings

import com.example.workspace.WorkspaceCommand
import com.example.workspace.WorkspaceResult
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Translates coarse Workspace commands into transport operations; shared by both adapters. */
internal suspend fun InMemoryWorkspaceAdapter.applyCommand(command: WorkspaceCommand): WorkspaceResult? = when (command) {
    is WorkspaceCommand.Authenticate -> authenticate(command.action)
    is WorkspaceCommand.Lookup -> lookup(command.action)
    is WorkspaceCommand.ManageAccount -> manageAccount(command.action)
    is WorkspaceCommand.ManageChat -> manageChat(command.action)
    is WorkspaceCommand.ManageMessage -> manageMessage(command.action)
    is WorkspaceCommand.UploadAvatar -> uploadAvatar(command.bytes, command.mimeType).let(WorkspaceResult::Text)
}

private suspend fun InMemoryWorkspaceAdapter.authenticate(action: WorkspaceCommand.AuthAction): WorkspaceResult? = when (action) {
    is WorkspaceCommand.AuthAction.SignUp ->
        signUp(action.phoneDisplay, action.password, action.meta).let(WorkspaceResult::Text)
    is WorkspaceCommand.AuthAction.SignIn -> {
        signIn(action.phoneDisplay, action.password)
        null
    }
    WorkspaceCommand.AuthAction.SignOut -> {
        signOut()
        null
    }
    is WorkspaceCommand.AuthAction.Recover ->
        redeemRecoveryCode(action.phoneDisplay, action.code, action.newPassword).let(WorkspaceResult::Text)
    WorkspaceCommand.AuthAction.RotateRecoveryCode -> rotateRecoveryCode().let(WorkspaceResult::Text)
    is WorkspaceCommand.AuthAction.ChangePassword -> {
        changePassword(action.currentPassword, action.newPassword)
        null
    }
    is WorkspaceCommand.AuthAction.ChangePhone -> {
        changePhone(action.newPhoneDisplay)
        null
    }
    WorkspaceCommand.AuthAction.DeleteAccount -> {
        deleteMyAccount()
        null
    }
}

private suspend fun InMemoryWorkspaceAdapter.lookup(action: WorkspaceCommand.LookupAction): WorkspaceResult? = when (action) {
    is WorkspaceCommand.LookupAction.PhoneRegistered ->
        WorkspaceResult.Flag(checkPhoneRegistered(action.phoneDisplay))
    is WorkspaceCommand.LookupAction.UsernameAvailable ->
        WorkspaceResult.Flag(isUsernameAvailable(action.username))
    is WorkspaceCommand.LookupAction.Profile -> lookupProfile(action.query)?.let { dto ->
        WorkspaceResult.ProfileLookup(
            id = dto.id,
            fullName = dto.full_name,
            username = dto.username,
            phone = dto.phone,
            avatarUrl = dto.avatar_url,
            bio = dto.bio,
            dob = dto.dob,
        )
    }
}

private suspend fun InMemoryWorkspaceAdapter.manageAccount(action: WorkspaceCommand.AccountAction): WorkspaceResult? {
    when (action) {
        is WorkspaceCommand.AccountAction.UpdateProfile -> updateProfile(action.updates)
        is WorkspaceCommand.AccountAction.UpdateSettings -> updateSettings(action.settings.toRemoteSettings())
        is WorkspaceCommand.AccountAction.ReplaceBlockedNames -> replaceBlockedNames(action.names)
        is WorkspaceCommand.AccountAction.UpdatePresence -> updatePresence(action.online, action.deviceKey)
        is WorkspaceCommand.AccountAction.RegisterDevice ->
            registerDevice(action.deviceKey, action.name, action.subtitle)
        is WorkspaceCommand.AccountAction.DeleteDevice -> deleteDevice(action.deviceKey)
        is WorkspaceCommand.AccountAction.SaveContact -> saveContact(
            ContactDto(
                id = action.id,
                owner_id = action.ownerId,
                contact_id = action.contactId,
                display_name = action.displayName,
                username = action.username,
                phone = action.phone,
            ),
        )
        is WorkspaceCommand.AccountAction.RenameContact -> updateContactName(action.contactId, action.displayName)
        is WorkspaceCommand.AccountAction.RenameContactByDisplayName ->
            updateContactDisplayName(action.oldName, action.newName)
        is WorkspaceCommand.AccountAction.DeleteContact -> deleteContact(action.contactId)
    }
    return null
}

private suspend fun InMemoryWorkspaceAdapter.manageChat(action: WorkspaceCommand.ChatAction): WorkspaceResult? {
    when (action) {
        is WorkspaceCommand.ChatAction.MarkRead -> markChatRead(action.chatId)
        is WorkspaceCommand.ChatAction.MarkDelivered -> markChatDelivered(action.chatId)
        WorkspaceCommand.ChatAction.MarkAllRead -> markAllChatsRead()
        is WorkspaceCommand.ChatAction.MarkUnread -> markChatUnread(action.chatId, action.count)
        is WorkspaceCommand.ChatAction.UpdatePrefs ->
            updateChatPrefs(action.chatId, action.preferences.toRemotePrefs())
        is WorkspaceCommand.ChatAction.CreateDirect ->
            return createDirectChat(action.otherUserId, action.localChatId).let(WorkspaceResult::Text)
        is WorkspaceCommand.ChatAction.CreateGroup ->
            return createGroupChat(
                id = action.id,
                name = action.name,
                memberIds = action.memberIds,
                avatarRefs = action.avatarRefs,
                description = action.description,
            ).let(WorkspaceResult::Text)
        is WorkspaceCommand.ChatAction.AddMembers -> addChatMembers(action.chatId, action.userIds)
        is WorkspaceCommand.ChatAction.RemoveMember -> removeChatMember(action.chatId, action.userId)
        is WorkspaceCommand.ChatAction.SetAdmin -> setChatAdmin(action.chatId, action.userId, action.isAdmin)
        is WorkspaceCommand.ChatAction.UpdateDetails -> updateChatDetails(
            chatId = action.chatId,
            name = action.name,
            avatarRefs = action.avatarRefs,
            description = action.description,
        )
    }
    return null
}

private suspend fun InMemoryWorkspaceAdapter.manageMessage(action: WorkspaceCommand.MessageAction): WorkspaceResult? {
    when (action) {
        is WorkspaceCommand.MessageAction.Send ->
            sendMessage(action.message, action.chatId, action.attachmentBytes, action.nameToUserId)
        is WorkspaceCommand.MessageAction.SendSupport -> {
            val metadata = action.metadata.takeIf { it.isNotEmpty() }?.let { values ->
                buildJsonObject { values.forEach { (key, value) -> put(key, value) } }
            }
            sendSupportMessage(action.text, action.thread, metadata)
        }
        is WorkspaceCommand.MessageAction.Delete -> when (action.scope) {
            WorkspaceCommand.DeleteScope.FOR_EVERYONE -> deleteMessage(action.messageId)
            WorkspaceCommand.DeleteScope.FOR_ME -> deleteMessageForMe(action.messageId)
            WorkspaceCommand.DeleteScope.SUPPORT -> deleteSupportMessage(action.messageId)
        }
        is WorkspaceCommand.MessageAction.React -> setReaction(action.messageId, action.emoji, action.active)
        is WorkspaceCommand.MessageAction.VotePoll ->
            votePoll(action.messageId, action.optionId)
        is WorkspaceCommand.MessageAction.Pin -> setPinnedMessage(action.messageId, action.pinned)
    }
    return null
}
