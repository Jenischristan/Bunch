package com.bunch.data.remote

import com.bunch.workspace.WorkspaceEvent
import io.github.jan.supabase.realtime.PostgresAction
import io.github.jan.supabase.serializer.KotlinXSerializer
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkspaceRealtimeRouterTest {
    private val serializer = KotlinXSerializer(RemoteJson.json)
    private val nowMs = 1_700_000_000_000L
    private val instant = kotlin.time.Instant.fromEpochMilliseconds(nowMs)

    private fun insert(fields: Map<String, kotlinx.serialization.json.JsonElement> = emptyMap()) =
        PostgresAction.Insert(buildJsonObject { fields.forEach { (k, v) -> put(k, v) } }, emptyList(), instant, serializer)

    private fun update(fields: Map<String, kotlinx.serialization.json.JsonElement> = emptyMap()) =
        PostgresAction.Update(
            buildJsonObject { fields.forEach { (k, v) -> put(k, v) } },
            buildJsonObject { },
            emptyList(),
            instant,
            serializer,
        )

    private fun route(table: String, action: PostgresAction) =
        WorkspaceRealtimeRouter.route(table, action, "c1", "u1", mapOf("u2" to "Grace"), nowMs)

    @Test
    fun `presence heartbeat never produces an event or refresh`() {
        assertNull(route("user_presence", update(mapOf("is_online" to JsonPrimitive(true)))))
        assertNull(route("user_presence", insert(mapOf("user_id" to JsonPrimitive("u2")))))
    }

    @Test
    fun `profiles changes are ignored so masked fields are not requested`() {
        assertNull(route("profiles", update(mapOf("full_name" to JsonPrimitive("Grace")))))
    }

    @Test
    fun `subscribed tables are scoped and exclude presence and profiles`() {
        val tables = WorkspaceRealtimeRouter.SUBSCRIBED_TABLES
        assertTrue(tables.contains("messages"))
        assertTrue(tables.contains("support_messages"))
        assertFalse(tables.contains("user_presence"))
        assertFalse(tables.contains("profiles"))
        assertFalse(tables.contains("user_devices"))
    }

    @Test
    fun `message insert takes the fast path without a full refresh`() {
        val dto = MessageDto(
            id = "m1",
            chat_id = "c1",
            sender_id = "u2",
            body = "Hello",
            created_at = "2026-12-29T10:00:00Z",
            status = "delivered",
        )
        val event = route("messages", insert(RemoteJson.json.encodeToJsonElement(dto).jsonObject))
        assertEquals("m1", (event as WorkspaceEvent.IncomingMessage).message.id)
    }

    @Test
    fun `message status update emits a status change`() {
        val dto = MessageDto(id = "m1", chat_id = "c1", sender_id = "u1", body = "Hi", status = "read", pinned = true)
        assertEquals(
            WorkspaceEvent.MessageStatusChanged("c1", "m1", com.bunch.data.MsgStatus.READ, true),
            route("messages", update(RemoteJson.json.encodeToJsonElement(dto).jsonObject)),
        )
    }

    @Test
    fun `malformed message update triggers a full sync`() {
        assertEquals(
            WorkspaceEvent.RefreshRequested,
            route("messages", update(mapOf("unexpected" to JsonPrimitive(1)))),
        )
    }

    @Test
    fun `new device login security alert is routed`() {
        val payload = insert(mapOf(
            "meta" to buildJsonObject { put("kind", JsonPrimitive("new_device_login")) },
        ))
        assertEquals(WorkspaceEvent.SecurityAlert, route("support_messages", payload))
    }

    @Test
    fun `other subscribed tables request a refresh while deletes are ignored for messages`() {
        assertEquals(WorkspaceEvent.RefreshRequested, route("chat_members", update()))
        assertEquals(WorkspaceEvent.RefreshRequested, route("chats", insert()))
        assertEquals(WorkspaceEvent.RefreshRequested, route("message_reactions", insert()))
        assertEquals(WorkspaceEvent.RefreshRequested, route("support_messages", insert()))
        assertNull(route("messages", PostgresAction.Delete(buildJsonObject { }, emptyList(), instant, serializer)))
    }
}
