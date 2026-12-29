package com.example.data.remote

import com.example.data.formatTime24
import com.example.workspace.WorkspaceEvent
import io.github.jan.supabase.realtime.PostgresAction
import io.github.jan.supabase.serializer.KotlinXSerializer
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class RealtimeWorkspaceDecoderTest {
    private val serializer = KotlinXSerializer(RemoteJson.json)
    private val nowMs = 1_700_000_000_000L

    private fun insert(vararg pairs: Pair<String, kotlinx.serialization.json.JsonElement>) =
        PostgresAction.Insert(
            record = kotlinx.serialization.json.buildJsonObject { pairs.forEach { (k, v) -> put(k, v) } },
            columns = emptyList(),
            commitTimestamp = kotlin.time.Instant.fromEpochMilliseconds(nowMs),
            serializer = serializer,
        )

    private fun dtoAction(dto: MessageDto, update: Boolean = false): PostgresAction {
        val record = RemoteJson.json.encodeToJsonElement(dto).jsonObject
        return if (update) {
            PostgresAction.Update(record, record, emptyList(), kotlin.time.Instant.fromEpochMilliseconds(nowMs), serializer)
        } else {
            PostgresAction.Insert(record, emptyList(), kotlin.time.Instant.fromEpochMilliseconds(nowMs), serializer)
        }
    }

    @Test
    fun `decodes message insert into a domain event`() {
        val dto = MessageDto(
            id = "m1",
            chat_id = "c1",
            sender_id = "u2",
            body = "Hello",
            created_at = "2026-12-29T10:00:00Z",
            status = "delivered",
        )
        val event = RealtimeWorkspaceDecoder.decode(
            action = dtoAction(dto),
            activeChatId = "c1",
            currentUserId = "u1",
            userIdToName = mapOf("u2" to "Grace"),
            nowMs = nowMs,
        )
        assertNotNull(event)
        val incoming = event as WorkspaceEvent.IncomingMessage
        assertEquals("c1", incoming.chatId)
        assertEquals("m1", incoming.message.id)
        assertEquals("Grace", incoming.message.sender)
        assertEquals(false, incoming.message.isMe)
        assertEquals(com.example.data.MsgStatus.DELIVERED, incoming.message.status)
        assertEquals(formatTime24(parseTimestamp("2026-12-29T10:00:00Z")!!), incoming.message.time)
    }

    @Test
    fun `decodes status update into a domain event`() {
        val dto = MessageDto(id = "m1", chat_id = "c1", sender_id = "u1", body = "Hi", status = "read", pinned = true)
        val event = RealtimeWorkspaceDecoder.decode(dtoAction(dto, update = true), "c1", "u1", emptyMap(), nowMs)
        assertEquals(WorkspaceEvent.MessageStatusChanged("c1", "m1", com.example.data.MsgStatus.READ, true), event)
    }

    @Test
    fun `decodes new device login security alert`() {
        val event = RealtimeWorkspaceDecoder.decode(
            insert("meta" to kotlinx.serialization.json.buildJsonObject { put("kind", kotlinx.serialization.json.JsonPrimitive("new_device_login")) }),
            "c1", "u1", emptyMap(), nowMs,
        )
        assertEquals(WorkspaceEvent.SecurityAlert, event)
    }

    @Test
    fun `returns null on malformed payload to request a refresh`() {
        assertNull(RealtimeWorkspaceDecoder.decode(insert("unexpected" to kotlinx.serialization.json.JsonPrimitive(1)), "c1", "u1", emptyMap(), nowMs))
    }
}
