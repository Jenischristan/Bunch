package com.bunch.ui

import com.bunch.data.AppSettings
import com.bunch.data.BunchFormatting
import com.bunch.data.ChatItem
import com.bunch.data.ChatMessage
import com.bunch.data.DeviceEntry
import com.bunch.data.DialogState
import com.bunch.data.MainTab
import com.bunch.data.OnboardingStep
import com.bunch.data.PersonInfo
import com.bunch.data.PreviewMode
import com.bunch.data.RecentFileEntry
import com.bunch.workspace.WorkspaceReconciler



internal val SUPPORT_CHAT_ID = WorkspaceReconciler.SUPPORT_CHAT_ID
internal val SUPPORT_CHAT_NAME = WorkspaceReconciler.SUPPORT_CHAT_NAME

sealed interface NewChatRoute {
    data object List : NewChatRoute
    data object Contact : NewChatRoute
    data object GroupName : NewChatRoute
    data class Forward(val message: ChatMessage) : NewChatRoute
    data class AddMembers(val chatId: String) : NewChatRoute
    data class EditGroup(val chatId: String) : NewChatRoute
    data class EditName(val chatId: String) : NewChatRoute
    data object EditMe : NewChatRoute
}

/**
 * A chat attachment being downloaded (or already saved) on this device.
 *
 * @param progress 0f..1f, derived from the bytes actually received.
 * @param savedUri content URI of the local copy once the download finished.
 * @param failed true when the last attempt failed, so the badge returns to its idle state.
 */
data class AttachmentDownload(
    val fileName: String = "",
    val progress: Float = 0f,
    val savedUri: String? = null,
    val failed: Boolean = false,
    val hasTotalSize: Boolean = true,
    val showDoneTick: Boolean = false,
)

enum class AppLockMode {
    UNLOCK,
    SETUP_CREATE,
    SETUP_CONFIRM,
    CHANGE_VERIFY,
    CHANGE_CREATE,
    CHANGE_CONFIRM,
    DISABLE_VERIFY,
}

data class BunchUiState(
    val showSplash: Boolean = true,
    val showOnboarding: Boolean = false,
    val onboardingStep: OnboardingStep = OnboardingStep.WELCOME,
    val onboardingDir: Int = 1,
    val onboardingHistory: List<OnboardingStep> = emptyList(),
    val onboardingError: String = "",
    val onboardingCountryIso: String = "IN",
    val onboardingPhoneDigits: String = "",
    val onboardingFullPhone: String = "",
    val onboardingFirst: String = "",
    val onboardingLast: String = "",
    val onboardingUname: String = "",
    val onboardingDob: String = "",
    val onboardingBio: String = "",
    val onboardingPhotoUri: String? = null,
    val onboardingRecoveryCode: String = "",
    val showTermsOverlay: Boolean = false,

    val darkOverride: Boolean? = null,
    val recentColorSchemes: List<String> = emptyList(),
    val currentTab: MainTab = MainTab.CHATS,
    val tabSlideDir: Int = 0,
    val previewMode: PreviewMode = PreviewMode.NORMAL,
    val searchQuery: String = "",
    val showMainMenu: Boolean = false,
    val selectedChatRowIds: Set<String> = emptySet(),
    val backendError: String? = null,
    val isOffline: Boolean = false,

    val meName: String = "",
    val meFirst: String = "",
    val meLast: String = "",
    val meDob: String = "",
    val mePhone: String = "",
    val mePhoto: String? = null,
    val chats: List<ChatItem> = emptyList(),
    val personInfo: Map<String, PersonInfo> = emptyMap(),
    val usernames: Map<String, String> = emptyMap(),
    val picsMap: Map<String, String> = emptyMap(),
    val baseContacts: List<String> = emptyList(),
    val extraContacts: List<String> = emptyList(),
    val blockedNames: Set<String> = emptySet(),
    /** Profile ids this account blocked; their messages and notifications are dropped. */
    val blockedUserIds: Set<String> = emptySet(),
    val devices: List<DeviceEntry> = emptyList(),
    val settings: AppSettings = AppSettings(),
    val recentFiles: List<RecentFileEntry> = emptyList(),
    val networkRxBytes: Long = 0L,
    val networkTxBytes: Long = 0L,

    // Chat screen
    val activeChatId: String? = null,
    val selectedMessageId: String? = null,
    val replyQuote: String? = null,
    val chatSearchOpen: Boolean = false,
    val chatSearchQuery: String = "",
    val lastSentMessageId: String? = null,

    // Profile screen (null chatId = own profile)
    val profileOpen: Boolean = false,
    val profileChatId: String? = null,
    val profileDocsOrLinksView: String? = null,

    // Settings sub-pages
    val settingsPath: List<String> = emptyList(),
    val settingsReturnToProfile: Boolean = false,
    val blockedPickerSelected: Set<String> = emptySet(),

    // New chat / edit / forward / add members overlay
    val newChatRoute: NewChatRoute? = null,
    val newChatPickMode: Boolean = false,
    val newChatSearchOpen: Boolean = false,
    val newChatSearchQuery: String = "",
    val newChatSelectedPeople: Set<String> = emptySet(),

    // App lock
    val appLockEnabled: Boolean = false,
    val appLockTimeoutSec: Int = 0,
    val appLockMode: AppLockMode? = null,
    val appLockError: String = "",
    val appLockErrorNonce: Int = 0,

    // Overlays
    val dialog: DialogState? = null,
    val toastMessage: String? = null,
) {
    val activeChat: ChatItem? get() = chats.firstOrNull { it.id == activeChatId }
    val profileChat: ChatItem? get() = profileChatId?.let { id -> chats.firstOrNull { it.id == id } }
    val selectedChatRowId: String? get() = selectedChatRowIds.singleOrNull()
    val selectedChatRow: ChatItem? get() = selectedChatRowId?.let { id -> chats.firstOrNull { it.id == id } }
    val selectedChatRows: List<ChatItem> get() = chats.filter { it.id in selectedChatRowIds }
    /** Resolved from [selectedMessageId] on every read so prepended history never shifts selection. */
    val selectedMessageIndex: Int?
        get() = selectedMessageId?.let { id -> activeChat?.history?.indexOfFirst { it.id == id } }

    fun allPeople(): List<String> {
        val fromChats = chats.filter { !it.isGroup && !it.isSupport }.map { it.name }
        return (fromChats + baseContacts + extraContacts).distinct()
    }

    fun isBlockedName(name: String): Boolean {
        return blockedNames.contains(name) || chats.any { it.name == name && it.isBlocked }
    }

    fun usernameFor(name: String): String {
        val override = usernames[name] ?: if (name == meName && settings.uname.isNotBlank()) settings.uname else null
        return BunchFormatting.formatUsername(name, override)
    }

    fun picFor(name: String): String? {
        chats.firstOrNull { it.name == name && !it.isGroup }?.avatar?.firstOrNull()?.let { return it }
        return picsMap[name]
    }
}
