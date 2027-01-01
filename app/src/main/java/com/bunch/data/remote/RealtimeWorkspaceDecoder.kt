package com.bunch.data.remote

import com.bunch.workspace.WorkspaceEvent
import io.github.jan.supabase.realtime.PostgresAction
import io.github.jan.supabase.realtime.decodeRecordOrNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Translates Supabase Realtime actions into Workspace events; returns null to request a refresh. */
internal object RealtimeWorkspaceDecoder {
    fun decode(
        action: PostgresAction,
        activeChatId: String?,
        currentUserId: String?,
        userIdToName: Map<String, String>,
        nowMs: Long,
    ): WorkspaceEvent? = when (action) {
        is PostgresAction.Insert -> decodeInsert(action, activeChatId, currentUserId, userIdToName, nowMs)
        is PostgresAction.Update -> decodeUpdate(action)
        else -> null
    }

    private fun decodeInsert(
        action: PostgresAction.Insert,
        activeChatId: String?,
        currentUserId: String?,
        userIdToName: Map<String, String>,
        nowMs: Long,
    ): WorkspaceEvent? {
        val metaKind = runCatching {
            action.decodeRecordOrNull<JsonObject>()?.get("meta")?.jsonObject?.get("kind")?.jsonPrimitive?.content
        }.getOrNull()
        if (metaKind == "new_device_login" || metaKind == "device_verification_prompt") {
            return WorkspaceEvent.SecurityAlert
        }
        val dto = runCatching { action.decodeRecordOrNull<MessageDto>() }.getOrNull() ?: return null
        val senderName = dto.sender_id?.let { userIdToName[it] }.orEmpty()
        val message = dto.toChatMessage(
            meId = currentUserId,
            senderName = senderName,
            userIdToName = userIdToName,
            nowMs = nowMs,
        )
        return WorkspaceEvent.IncomingMessage(
            chatId = dto.chat_id,
            message = message,
            senderId = dto.sender_id,
            currentUserId = currentUserId,
            activeChatId = activeChatId,
        )
    }

    private fun decodeUpdate(action: PostgresAction.Update): WorkspaceEvent? {
        val dto = runCatching { action.decodeRecordOrNull<MessageDto>() }.getOrNull()
            ?: return WorkspaceEvent.RefreshRequested
        if (dto.kind == "poll" || dto.kind == "contact" || dto.kind == "file") {
            return WorkspaceEvent.RefreshRequested
        }
        val status = statusFromRemote(dto.status) ?: return WorkspaceEvent.RefreshRequested
        return WorkspaceEvent.MessageStatusChanged(dto.chat_id, dto.id, status, dto.pinned)
    }
}
