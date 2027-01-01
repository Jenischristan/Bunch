package com.bunch.data

import com.bunch.workspace.WorkspaceSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkspaceCacheTest {

    @Test
    fun `round trips a workspace snapshot and support history`() {
        val message = ChatMessage(
            id = "msg-1",
            isMe = false,
            sender = "Ada Lovelace",
            text = "Hello offline",
            time = "12:30",
            status = MsgStatus.READ,
            file = FileAttachment(size = "1.2 MB", fileName = "photo.png", isImage = true),
            poll = PollData(question = "Lunch?", options = listOf(PollOption(id = "o1", text = "Yes", voters = listOf("Ada")))),
            reactions = mapOf("👍" to 2),
        )
        val snapshot = WorkspaceSnapshot(
            meId = "user-1",
            meName = "Ada Lovelace",
            meFirst = "Ada",
            meLast = "Lovelace",
            meDob = "1990-01-01",
            mePhone = "+910000000001",
            mePhoto = null,
            chats = listOf(
                ChatItem(
                    id = "chat-1",
                    name = "Grace Hopper",
                    lastMessage = "Hello offline",
                    lastTime = "12:30",
                    history = listOf(message),
                    members = listOf(GroupMember("Grace Hopper", true)),
                ),
            ),
            personInfo = mapOf("user-2" to PersonInfo(bio = "Hi")),
            usernames = mapOf("user-2" to "grace"),
            picsMap = emptyMap(),
            baseContacts = listOf("Grace Hopper"),
            extraContacts = emptyList(),
            blockedNames = setOf("Spam"),
            devices = listOf(DeviceEntry("Phone", "Android app", isCurrent = true)),
            deviceKeys = mapOf("key-1" to "Phone"),
            settings = AppSettings(),
            nameToUserId = mapOf("Grace Hopper" to "user-2"),
            userIdToName = mapOf("user-2" to "Grace Hopper"),
            chatDirectOtherId = mapOf("chat-1" to "user-2"),
            hiddenMessageIds = setOf("old-1"),
        )
        val support = listOf(ChatMessage(text = "New sign-in detected", time = "12:00", sender = "Bunch", isSecurityAlert = true))

        val decoded = WorkspaceCache.decode(WorkspaceCache.encode(snapshot, support))
        assertNotNull(decoded)
        assertEquals("user-1", decoded!!.snapshot.meId)
        assertEquals("Hello offline", decoded.snapshot.chats.single().history!!.single().text)
        assertEquals(MsgStatus.READ, decoded.snapshot.chats.single().history!!.single().status)
        assertEquals("photo.png", decoded.snapshot.chats.single().history!!.single().file!!.fileName)
        assertEquals("Lunch?", decoded.snapshot.chats.single().history!!.single().poll!!.question)
        assertTrue(decoded.snapshot.hiddenMessageIds.contains("old-1"))
        assertEquals("New sign-in detected", decoded.supportHistory.single().text)
    }
}
