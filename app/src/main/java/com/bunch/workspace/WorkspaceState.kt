package com.bunch.workspace

import com.bunch.data.AppSettings
import com.bunch.data.ChatItem
import com.bunch.data.ChatMessage
import com.bunch.data.DeviceEntry
import com.bunch.data.MsgStatus
import com.bunch.data.PersonInfo

/** Local record of a deleted [ChatMessage], kept so its placeholder survives refreshes. */
data class Tombstone(val chatId: String, val message: ChatMessage)

/** A locally composed message waiting for server confirmation. */
data class PendingSend(
    val message: ChatMessage,
    val chatId: String,
    val attachmentBytes: ByteArray? = null,
    val nameToUserId: Map<String, String> = emptyMap(),
    val isSupport: Boolean = false,
    /** Staged file path for large attachments streamed to Storage without loading them into heap. */
    val attachmentFilePath: String? = null,
)

/** The signed-in account's Workspace projection, including reconciliation-only state. */
data class WorkspaceState(
    val chats: List<ChatItem> = emptyList(),
    val meId: String = "",
    val meName: String = "",
    val meFirst: String = "",
    val meLast: String = "",
    val meDob: String = "",
    val mePhone: String = "",
    val mePhoto: String? = null,
    val personInfo: Map<String, PersonInfo> = emptyMap(),
    val usernames: Map<String, String> = emptyMap(),
    val picsMap: Map<String, String> = emptyMap(),
    val baseContacts: List<String> = emptyList(),
    val extraContacts: List<String> = emptyList(),
    val blockedNames: Set<String> = emptySet(),
    val blockedUserIds: Set<String> = emptySet(),
    val devices: List<DeviceEntry> = emptyList(),
    val deviceKeys: Map<String, String> = emptyMap(),
    val settings: AppSettings = AppSettings(),
    val nameToUserId: Map<String, String> = emptyMap(),
    val userIdToName: Map<String, String> = emptyMap(),
    val chatDirectOtherId: Map<String, String> = emptyMap(),
    val hiddenMessageIds: Set<String> = emptySet(),
    val tombstones: Map<String, Tombstone> = emptyMap(),
    val pendingSends: List<PendingSend> = emptyList(),
    val seenSupportMessageIds: Set<String> = emptySet(),
)

/** Everything that can change the Workspace, expressed without transport or platform types. */
sealed interface WorkspaceEvent {
    data class SnapshotLoaded(
        val workspace: WorkspaceSnapshot,
        val activeChatId: String?,
    ) : WorkspaceEvent

    data class IncomingMessage(
        val chatId: String,
        val message: ChatMessage,
        val senderId: String?,
        val currentUserId: String?,
        val activeChatId: String?,
    ) : WorkspaceEvent

    data class LoadingOlderMessages(val chatId: String, val loading: Boolean) : WorkspaceEvent

    data class OlderMessagesLoaded(
        val chatId: String,
        val messages: List<ChatMessage>,
        val hasMore: Boolean,
    ) : WorkspaceEvent

    data class MessageStatusChanged(
        val chatId: String,
        val messageId: String,
        val status: MsgStatus,
        val pinned: Boolean? = null,
    ) : WorkspaceEvent

    data class SupportHistoryLoaded(
        val history: List<ChatMessage>,
        val activeChatId: String?,
    ) : WorkspaceEvent

    data class LocalMessageSent(val send: PendingSend) : WorkspaceEvent

    data class CancelLocalMessage(val chatId: String, val messageId: String) : WorkspaceEvent

    data class DeleteLocalMessage(val chatId: String, val messageId: String) : WorkspaceEvent

    data class SendSettled(val chatId: String, val messageId: String, val status: MsgStatus) : WorkspaceEvent

    data object RefreshRequested : WorkspaceEvent

    data object SecurityAlert : WorkspaceEvent

    data object QueueCleared : WorkspaceEvent

    data object SignedOut : WorkspaceEvent
}

/** Side effects the reconciler asks its caller to perform; the reconciler stays pure. */
sealed interface WorkspaceEffect {
    data class Toast(val message: String) : WorkspaceEffect
    data class Receipt(val chatId: String, val isRead: Boolean) : WorkspaceEffect
    data object RefreshWorkspace : WorkspaceEffect
}

data class Reconciliation(
    val state: WorkspaceState,
    val effects: List<WorkspaceEffect> = emptyList(),
)
