package com.bunch.workspace

import com.bunch.data.ChatItem
import com.bunch.data.ChatMessage
import com.bunch.data.DELETED_MESSAGE_TEXT
import com.bunch.data.MsgStatus
import com.bunch.data.formatDateHeader
import com.bunch.data.parseIsoTimestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests cross the same [WorkspaceReconciler.reconcile] interface as production callers. */
class WorkspaceReconcilerTest {
    private val fixedNow = 1_700_000_000_000L
    private val reconciler = WorkspaceReconciler { fixedNow }

    private fun message(
        id: String,
        text: String = "Hello",
        isMe: Boolean = false,
        sender: String = "Grace",
        status: MsgStatus? = MsgStatus.SENT,
        dateHeader: String? = null,
        pinned: Boolean = false,
        isSystem: Boolean = false,
        isSecurityAlert: Boolean = false,
        createdAt: String = "",
    ) = ChatMessage(
        id = id,
        dateHeader = dateHeader,
        isMe = isMe,
        sender = sender,
        text = text,
        time = "12:00",
        status = status,
        pinned = pinned,
        isSystem = isSystem,
        isSecurityAlert = isSecurityAlert,
        createdAt = createdAt,
    )

    private fun chat(
        id: String = "c1",
        history: List<ChatMessage> = emptyList(),
        isGroup: Boolean = false,
        unreadCount: Int = 0,
        lastMessage: String = "",
        lastTime: String = "",
        status: MsgStatus? = null,
    ) = ChatItem(
        id = id,
        name = "Chat $id",
        isGroup = isGroup,
        history = history,
        unreadCount = unreadCount,
        lastMessage = lastMessage,
        lastTime = lastTime,
        status = status,
    )

    private fun snapshot(vararg chats: ChatItem, hidden: Set<String> = emptySet()): WorkspaceSnapshot =
        WorkspaceSnapshot(
            meId = "me",
            meName = "Ada",
            meFirst = "Ada",
            meLast = "Lovelace",
            meDob = "",
            mePhone = "",
            mePhoto = null,
            chats = chats.toList(),
            personInfo = emptyMap(),
            usernames = emptyMap(),
            picsMap = emptyMap(),
            baseContacts = emptyList(),
            extraContacts = emptyList(),
            blockedNames = emptySet(),
            devices = emptyList(),
            deviceKeys = emptyMap(),
            settings = com.bunch.data.AppSettings(),
            nameToUserId = mapOf("Grace" to "g1"),
            userIdToName = mapOf("g1" to "Grace"),
            chatDirectOtherId = mapOf("c1" to "g1"),
            hiddenMessageIds = hidden,
        )

    @Test
    fun `snapshot projects tombstones, queued sends and derived summaries`() {
        val pending = message("p1", "Queued", isMe = true, status = MsgStatus.PENDING)
        val state = WorkspaceState(
            chats = listOf(chat("c1", history = listOf(message("m0", "Old", dateHeader = "Yesterday")))),
            pendingSends = listOf(PendingSend(pending, "c1")),
            tombstones = mapOf("m1" to Tombstone("c1", WorkspaceReconciler.deletedPlaceholder(message("m1")))),
        )
        val serverHistory = listOf(
            message("m0", "Old", dateHeader = "Yesterday"),
            message("m1", "Secret"),
            message("m2", "Fresh"),
        )
        val result = reconciler.reconcile(state, WorkspaceEvent.SnapshotLoaded(snapshot(chat("c1", serverHistory), hidden = setOf("m1")), null))
        val history = result.state.chats.single().history!!
        assertEquals(listOf("m0", "m1", "m2", "p1"), history.map { it.id })
        assertEquals(DELETED_MESSAGE_TEXT, history[1].text)
        assertTrue(history[1].isDeleted)
        assertEquals(null, history[3].dateHeader)
        assertEquals(MsgStatus.PENDING, history[3].status)
        assertEquals("Queued", result.state.chats.single().lastMessage)
        assertEquals(MsgStatus.PENDING, result.state.chats.single().status)
    }

    @Test
    fun `incoming message updates unread and emits the right receipt effect`() {
        val state = reconciler.reconcile(
            WorkspaceState(),
            WorkspaceEvent.SnapshotLoaded(snapshot(chat("c1", listOf(message("m0", dateHeader = "Today")))), activeChatId = null),
        ).state
        val incoming = message("m1", "Instant")
        val background = reconciler.reconcile(
            state,
            WorkspaceEvent.IncomingMessage("c1", incoming, "g1", "me", activeChatId = null),
        )
        assertEquals(listOf(WorkspaceEffect.Receipt("c1", isRead = false)), background.effects)
        assertEquals(1, background.state.chats.single().unreadCount)
        assertEquals("Instant", background.state.chats.single().lastMessage)
        assertEquals(null, background.state.chats.single().history!!.last().dateHeader)

        val yesterdayState = state.copy(chats = listOf(chat("c1", listOf(message("m0", dateHeader = "Yesterday")))))
        val dayBoundary = reconciler.reconcile(
            yesterdayState,
            WorkspaceEvent.IncomingMessage("c1", message("m1", "After yesterday"), "g1", "me", null),
        )
        assertEquals("Today", dayBoundary.state.chats.single().history!!.last().dateHeader)

        val active = reconciler.reconcile(
            state,
            WorkspaceEvent.IncomingMessage("c1", incoming, "g1", "me", activeChatId = "c1"),
        )
        assertEquals(listOf(WorkspaceEffect.Receipt("c1", isRead = true)), active.effects)
        assertEquals(0, active.state.chats.single().unreadCount)

        val own = reconciler.reconcile(
            state,
            WorkspaceEvent.IncomingMessage("c1", incoming, "me", "me", activeChatId = null),
        )
        assertTrue(own.effects.isEmpty())
        assertEquals(0, own.state.chats.single().unreadCount)
    }

    @Test
    fun `duplicate hidden and unknown incoming messages are handled without applying`() {
        val state = WorkspaceState(chats = listOf(chat("c1", listOf(message("m0"), message("m1")))), hiddenMessageIds = setOf("m2"))
        val duplicate = reconciler.reconcile(state, WorkspaceEvent.IncomingMessage("c1", message("m1"), "g1", "me", null))
        assertEquals(2, duplicate.state.chats.single().history!!.size)
        assertTrue(duplicate.effects.isEmpty())

        val hidden = reconciler.reconcile(state, WorkspaceEvent.IncomingMessage("c1", message("m2"), "g1", "me", null))
        assertEquals(2, hidden.state.chats.single().history!!.size)
        assertTrue(hidden.effects.isEmpty())

        val unknown = reconciler.reconcile(state, WorkspaceEvent.IncomingMessage("other", message("m3"), "g1", "me", null))
        assertEquals(listOf(WorkspaceEffect.RefreshWorkspace), unknown.effects)
    }

    @Test
    fun `pinned status update clears other pins and local tick preserves them`() {
        val state = WorkspaceState(chats = listOf(chat("c1", listOf(
            message("m0", pinned = true),
            message("m1", isMe = true, status = MsgStatus.SENT, pinned = false),
        ))))
        val pinned = reconciler.reconcile(state, WorkspaceEvent.MessageStatusChanged("c1", "m1", MsgStatus.READ, pinned = true))
        val history = pinned.state.chats.single().history!!
        assertFalse(history[0].pinned)
        assertTrue(history[1].pinned)
        assertEquals(MsgStatus.READ, history[1].status)
        assertEquals(MsgStatus.READ, pinned.state.chats.single().status)

        val tick = reconciler.reconcile(pinned.state, WorkspaceEvent.MessageStatusChanged("c1", "m1", MsgStatus.DELIVERED))
        assertTrue(tick.state.chats.single().history!![0].pinned == false)
        assertTrue(tick.state.chats.single().history!![1].pinned)
        assertEquals(MsgStatus.DELIVERED, tick.state.chats.single().status)

        val missing = reconciler.reconcile(state, WorkspaceEvent.MessageStatusChanged("c1", "nope", MsgStatus.READ))
        assertEquals(listOf(WorkspaceEffect.RefreshWorkspace), missing.effects)
    }

    @Test
    fun `delete for everyone tombstone survives server refresh and ignores late realtime insert`() {
        var state = WorkspaceState()
        state = reconciler.reconcile(
            state,
            WorkspaceEvent.SnapshotLoaded(snapshot(chat("c1", listOf(message("m0", dateHeader = "Today")))), activeChatId = "c1"),
        ).state
        state = reconciler.reconcile(
            state,
            WorkspaceEvent.LocalMessageSent(PendingSend(message("p1", "Going", isMe = true), "c1")),
        ).state
        assertEquals(1, state.pendingSends.size)
        state = reconciler.reconcile(state, WorkspaceEvent.DeleteLocalMessage("c1", "p1")).state
        assertEquals(0, state.pendingSends.size)
        assertTrue(state.hiddenMessageIds.contains("p1"))
        assertEquals(DELETED_MESSAGE_TEXT, state.chats.single().history!!.last().text)

        // Server confirms deletion by omitting the row; tombstone is restored at its old position.
        state = reconciler.reconcile(
            state,
            WorkspaceEvent.SnapshotLoaded(snapshot(chat("c1", listOf(message("m0", dateHeader = "Today"), message("m1", "Next")))), activeChatId = "c1"),
        ).state
        assertEquals(listOf("m0", "p1", "m1"), state.chats.single().history!!.map { it.id })
        assertEquals(DELETED_MESSAGE_TEXT, state.chats.single().history!![1].text)

        val late = reconciler.reconcile(state, WorkspaceEvent.IncomingMessage("c1", message("p1", "Going"), "me", "me", "c1"))
        assertTrue(late.effects.isEmpty())
        assertEquals(3, late.state.chats.single().history!!.size)

        state = reconciler.reconcile(
            state,
            WorkspaceEvent.SendSettled("c1", "m1", MsgStatus.SENT),
        ).state
        assertTrue(state.pendingSends.isEmpty())
    }

    @Test
    fun `cancel pending send transfers day header and recomputes summary`() {
        val state = WorkspaceState(chats = listOf(chat("c1", listOf(
            message("m0", "First", dateHeader = "Today"),
            message("p1", "Pending", isMe = true, status = MsgStatus.PENDING, dateHeader = "Today"),
        ))), pendingSends = listOf(PendingSend(message("p1", "Pending", isMe = true), "c1")))
        val result = reconciler.reconcile(state, WorkspaceEvent.CancelLocalMessage("c1", "p1"))
        assertEquals(listOf("m0"), result.state.chats.single().history!!.map { it.id })
        assertEquals("Today", result.state.chats.single().history!!.single().dateHeader)
        assertEquals("First", result.state.chats.single().lastMessage)
        assertTrue(result.state.pendingSends.isEmpty())
    }

    @Test
    fun `support history computes unread delta and announces fresh security alerts once`() {
        val alert = message("a1", "New sign-in", isSecurityAlert = true)
        val first = reconciler.reconcile(WorkspaceState(), WorkspaceEvent.SupportHistoryLoaded(listOf(alert), activeChatId = null))
        assertEquals(listOf(WorkspaceEffect.Toast("New sign-in detected — check Bunch")), first.effects)
        assertEquals(1, first.state.chats.single { it.isSupport }.unreadCount)

        val second = reconciler.reconcile(first.state, WorkspaceEvent.SupportHistoryLoaded(listOf(alert), activeChatId = null))
        assertTrue(second.effects.isEmpty())
        assertEquals(1, second.state.chats.single { it.isSupport }.unreadCount)

        val active = reconciler.reconcile(first.state, WorkspaceEvent.SupportHistoryLoaded(listOf(alert), activeChatId = WorkspaceReconciler.SUPPORT_CHAT_ID))
        assertEquals(0, active.state.chats.single { it.isSupport }.unreadCount)

        val cleared = reconciler.reconcile(first.state, WorkspaceEvent.SupportHistoryLoaded(emptyList(), activeChatId = null))
        assertFalse(cleared.state.chats.any { it.isSupport })
    }

    @Test
    fun `persisted support read state suppresses repeat alerts and unread across cold starts`() {
        val oldAlert = message("a1", "Old sign-in", isSecurityAlert = true)
        val coldStart = WorkspaceState(seenSupportMessageIds = setOf("a1"))
        val reload = reconciler.reconcile(coldStart, WorkspaceEvent.SupportHistoryLoaded(listOf(oldAlert), activeChatId = null))
        assertTrue(reload.effects.isEmpty())
        assertEquals(0, reload.state.chats.single { it.isSupport }.unreadCount)

        val newAlert = message("a2", "New sign-in", isSecurityAlert = true)
        val fresh = reconciler.reconcile(reload.state, WorkspaceEvent.SupportHistoryLoaded(listOf(oldAlert, newAlert), activeChatId = null))
        assertEquals(listOf(WorkspaceEffect.Toast("New sign-in detected — check Bunch")), fresh.effects)
        assertEquals(1, fresh.state.chats.single { it.isSupport }.unreadCount)
    }

    @Test
    fun `older messages prepend in order with recomputed headers and tombstone projection`() {
        val m0 = message("m0", "Two days ago", createdAt = "2023-11-12T10:00:00Z")
        val m0b = message("m0b", "Two days ago later", createdAt = "2023-11-12T11:00:00Z")
        val m1 = message("m1", "Yesterday", createdAt = "2023-11-13T10:00:00Z")
        val m2 = message("m2", "Today", createdAt = "2023-11-14T10:00:00Z")
        val loaded = reconciler.reconcile(
            WorkspaceState(),
            WorkspaceEvent.SnapshotLoaded(
                snapshot(chat("c1", listOf(m2)), hidden = setOf("m1")),
                activeChatId = "c1",
            ),
        ).state
        val loading = reconciler.reconcile(loaded, WorkspaceEvent.LoadingOlderMessages("c1", true)).state
        assertTrue(loading.chats.single().loadingOlderHistory)

        val older = listOf(m0, m0b, m1)
        val appended = reconciler.reconcile(
            loading,
            WorkspaceEvent.OlderMessagesLoaded("c1", older, hasMore = false),
        ).state
        val history = appended.chats.single().history!!
        assertEquals(listOf("m0", "m0b", "m1", "m2"), history.map { it.id })
        assertEquals(DELETED_MESSAGE_TEXT, history[2].text)
        fun headerFor(msg: ChatMessage) = formatDateHeader(parseIsoTimestamp(msg.createdAt)!!, fixedNow)
        assertEquals(
            listOf(headerFor(m0), null, headerFor(m1), headerFor(m2)),
            history.map { it.dateHeader },
        )
        assertFalse(appended.chats.single().hasMoreHistory)
        assertFalse(appended.chats.single().loadingOlderHistory)
        assertEquals("Today", appended.chats.single().lastMessage)

        // Re-delivering the same page must not duplicate messages.
        val repeat = reconciler.reconcile(
            appended,
            WorkspaceEvent.OlderMessagesLoaded("c1", older, hasMore = true),
        ).state
        assertEquals(listOf("m0", "m0b", "m1", "m2"), repeat.chats.single().history!!.map { it.id })
        assertTrue(repeat.chats.single().hasMoreHistory)
    }

    @Test
    fun `group summary includes sender prefix and signed out clears workspace`() {
        val state = reconciler.reconcile(
            WorkspaceState(),
            WorkspaceEvent.SnapshotLoaded(snapshot(chat("g1", listOf(message("m0", "Standup", sender = "Grace")), isGroup = true)), null),
        ).state
        assertEquals("Grace: Standup", state.chats.single().lastMessage)
        val signedOut = reconciler.reconcile(state, WorkspaceEvent.SignedOut)
        assertEquals(WorkspaceState(), signedOut.state)
    }

    @Test
    fun `signing out preserves seen support messages so re-login does not re-flag old Bunch chats`() {
        val state = WorkspaceState(seenSupportMessageIds = setOf("old-support-1", "old-support-2"))
        val signedOut = reconciler.reconcile(state, WorkspaceEvent.SignedOut).state
        assertEquals(setOf("old-support-1", "old-support-2"), signedOut.seenSupportMessageIds)
    }
}
