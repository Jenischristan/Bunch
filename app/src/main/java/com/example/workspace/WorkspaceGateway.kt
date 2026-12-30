package com.example.workspace

import com.example.data.ChatMessage
import kotlinx.coroutines.flow.Flow

/** Server page size for chat histories, kept below PostgREST's `max_rows = 1000`. */
const val MESSAGES_PAGE_SIZE = 50

/** Keyset cursor pointing at the oldest message currently loaded in a chat. */
data class MessageCursor(val createdAt: String, val id: String)

/** One page of older messages plus whether more history exists beyond it. */
data class MessagePage(
    val messages: List<ChatMessage>,
    val hasMore: Boolean,
)

/**
 * The single domain seam over the signed-in Workspace.
 *
 * All transport details — RPC names, JSON columns, DTOs, signed URLs and
 * Realtime action decoding — sit behind this interface in its adapters.
 */
interface WorkspaceGateway {
    suspend fun awaitSession(): String?
    fun currentUserId(): String?
    suspend fun isSessionValid(): Boolean
    suspend fun syncWorkspace(deviceKey: String? = null): WorkspaceSyncResult
    suspend fun loadOlderMessages(
        chatId: String,
        before: MessageCursor,
        userIdToName: () -> Map<String, String> = { emptyMap() },
        limit: Int = MESSAGES_PAGE_SIZE,
    ): MessagePage
    suspend fun loadSupportHistory(): List<ChatMessage>
    suspend fun submit(command: WorkspaceCommand): WorkspaceResult?
    fun observeEvents(userIdToName: () -> Map<String, String>): Flow<WorkspaceEvent>
}

internal suspend fun WorkspaceGateway.usernameAvailable(username: String): Boolean =
    (submit(WorkspaceCommand.Lookup(WorkspaceCommand.LookupAction.UsernameAvailable(username))) as WorkspaceResult.Flag).value
