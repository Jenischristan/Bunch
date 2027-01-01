package com.bunch.data.remote

import com.bunch.workspace.WorkspaceEvent
import io.github.jan.supabase.realtime.PostgresAction

/**
 * Decides which Realtime actions matter to the Workspace.
 *
 * Subscriptions are table-scoped (see [SUBSCRIBED_TABLES]) so high-frequency
 * tables such as `user_presence` never produce events or full Workspace reloads.
 * Actions that need no reaction return `null`; a `RefreshRequested` is emitted
 * only when a subscribed table changed something that requires a server sync.
 */
internal object WorkspaceRealtimeRouter {
    val SUBSCRIBED_TABLES: List<String> = listOf(
        "messages",
        "support_messages",
        "message_reactions",
        "chat_members",
        "chats",
        "contacts",
        "user_settings",
    )

    fun route(
        table: String,
        action: PostgresAction,
        activeChatId: String?,
        currentUserId: String?,
        userIdToName: Map<String, String>,
        nowMs: Long,
    ): WorkspaceEvent? {
        if (table !in SUBSCRIBED_TABLES) return null
        return when (table) {
            "messages" -> when (action) {
                is PostgresAction.Insert, is PostgresAction.Update ->
                    RealtimeWorkspaceDecoder.decode(action, activeChatId, currentUserId, userIdToName, nowMs)
                else -> null
            }
            "support_messages" -> when (action) {
                is PostgresAction.Insert ->
                    RealtimeWorkspaceDecoder.decode(action, activeChatId, currentUserId, userIdToName, nowMs)
                        ?: WorkspaceEvent.RefreshRequested
                is PostgresAction.Delete -> WorkspaceEvent.RefreshRequested
                else -> null
            }
            else -> when (action) {
                is PostgresAction.Insert, is PostgresAction.Update, is PostgresAction.Delete ->
                    WorkspaceEvent.RefreshRequested
                else -> null
            }
        }
    }
}
