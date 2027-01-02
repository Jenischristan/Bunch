package com.bunch.workspace

import com.bunch.data.ChatMessage
import com.bunch.data.AppSettings

/** Coarse domain intents that cross the Workspace seam; no RPC, JSON or DTO types. */
sealed interface WorkspaceCommand {
    sealed interface AuthAction {
        data class SignUp(val phoneDisplay: String, val password: String, val meta: Map<String, String>) : AuthAction
        data class SignIn(val phoneDisplay: String, val password: String) : AuthAction
        data object SignOut : AuthAction
        data class Recover(val phoneDisplay: String, val code: String, val newPassword: String) : AuthAction
        data object RotateRecoveryCode : AuthAction
        data class ChangePassword(val currentPassword: String, val newPassword: String) : AuthAction
        data class ChangePhone(val newPhoneDisplay: String) : AuthAction
        data object DeleteAccount : AuthAction
    }

    sealed interface LookupAction {
        data class PhoneRegistered(val phoneDisplay: String) : LookupAction
        data class UsernameAvailable(val username: String) : LookupAction
        data class Profile(val query: String) : LookupAction
    }

    /** Coarse account mutation: profile fields, settings, blocked names, devices, presence, contacts. */
    sealed interface AccountAction {
        data class UpdateProfile(val updates: Map<String, String?>) : AccountAction
        data class UpdateSettings(val settings: AppSettings) : AccountAction
        data class ReplaceBlockedNames(val names: List<String>) : AccountAction
        data class UpdatePresence(val online: Boolean, val deviceKey: String?) : AccountAction
        data class RegisterDevice(val deviceKey: String, val name: String, val subtitle: String) : AccountAction
        data class DeleteDevice(val deviceKey: String) : AccountAction
        data class SaveContact(
            val id: String,
            val ownerId: String,
            val contactId: String?,
            val displayName: String,
            val username: String?,
            val phone: String?,
        ) : AccountAction
        data class RenameContact(val contactId: String, val displayName: String) : AccountAction
        data class RenameContactByDisplayName(val oldName: String, val newName: String) : AccountAction
        data class DeleteContact(val contactId: String) : AccountAction
    }

    /** Coarse Chat mutation: read state, preferences, membership and details. */
    sealed interface ChatAction {
        data class MarkRead(val chatId: String) : ChatAction
        data class MarkDelivered(val chatId: String) : ChatAction
        data object MarkAllRead : ChatAction
        data class MarkUnread(val chatId: String, val count: Int = 1) : ChatAction
        data class UpdatePrefs(val chatId: String, val preferences: ChatPreferences) : ChatAction
        data class CreateDirect(val otherUserId: String, val localChatId: String? = null) : ChatAction
        data class CreateGroup(
            val id: String,
            val name: String,
            val memberIds: List<String>,
            val avatarRefs: List<String>,
            val description: String,
        ) : ChatAction
        data class AddMembers(val chatId: String, val userIds: List<String>) : ChatAction
        data class RemoveMember(val chatId: String, val userId: String) : ChatAction
        data class SetAdmin(val chatId: String, val userId: String, val isAdmin: Boolean) : ChatAction
        data class UpdateDetails(
            val chatId: String,
            val name: String?,
            val avatarRefs: List<String>?,
            val description: String?,
        ) : ChatAction
    }

    /** Coarse Message mutation: sending, deletion, reactions, polls and pins. */
    sealed interface MessageAction {
        data class Send(
            val message: ChatMessage,
            val chatId: String,
            val attachmentBytes: ByteArray? = null,
            val nameToUserId: Map<String, String> = emptyMap(),
            val attachmentFilePath: String? = null,
        ) : MessageAction
        data class SendSupport(val text: String, val thread: String, val metadata: Map<String, String> = emptyMap()) : MessageAction
        data class Delete(val messageId: String, val scope: DeleteScope) : MessageAction
        data class React(val messageId: String, val emoji: String, val active: Boolean) : MessageAction
        data class VotePoll(val messageId: String, val optionId: String) : MessageAction
        data class Pin(val messageId: String, val pinned: Boolean) : MessageAction
    }

    data class ChatPreferences(
        val pinned: Boolean? = null,
        val favourite: Boolean? = null,
        val hidden: Boolean? = null,
        val muted: Boolean? = null,
        val clearedAt: String? = null,
        val flare: String? = null,
    )

    enum class DeleteScope { FOR_EVERYONE, FOR_ME, SUPPORT }

    data class Authenticate(val action: AuthAction) : WorkspaceCommand
    data class Lookup(val action: LookupAction) : WorkspaceCommand
    data class ManageAccount(val action: AccountAction) : WorkspaceCommand
    data class ManageChat(val action: ChatAction) : WorkspaceCommand
    data class ManageMessage(val action: MessageAction) : WorkspaceCommand
    data class UploadAvatar(val bytes: ByteArray, val mimeType: String) : WorkspaceCommand
}

/** Domain result for the rare command whose caller needs a value back. */
sealed interface WorkspaceResult {
    data class Text(val value: String) : WorkspaceResult
    data class Flag(val value: Boolean) : WorkspaceResult
    data class ProfileLookup(
        val id: String,
        val fullName: String,
        val username: String,
        val phone: String?,
        val avatarUrl: String?,
        val bio: String,
        val dob: String?,
    ) : WorkspaceResult
}

data class WorkspaceSyncResult(
    val snapshot: WorkspaceSnapshot,
    val supportHistory: List<ChatMessage>,
)
