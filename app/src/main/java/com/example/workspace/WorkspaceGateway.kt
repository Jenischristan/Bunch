package com.example.workspace

import com.example.data.ChatMessage
import kotlinx.coroutines.flow.Flow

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
    suspend fun loadSupportHistory(): List<ChatMessage>
    suspend fun submit(command: WorkspaceCommand): WorkspaceResult?
    fun observeEvents(userIdToName: () -> Map<String, String>): Flow<WorkspaceEvent>
}

internal suspend fun WorkspaceGateway.usernameAvailable(username: String): Boolean =
    (submit(WorkspaceCommand.Lookup(WorkspaceCommand.LookupAction.UsernameAvailable(username))) as WorkspaceResult.Flag).value
