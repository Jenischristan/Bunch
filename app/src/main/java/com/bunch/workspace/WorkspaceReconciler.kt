package com.bunch.workspace

import com.bunch.data.ChatItem
import com.bunch.data.ChatMessage
import com.bunch.data.DELETED_MESSAGE_TEXT
import com.bunch.data.MsgStatus
import com.bunch.data.formatDateHeader
import com.bunch.data.formatTime24
import com.bunch.data.parseIsoTimestamp
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

/**
 * Single owner of derived Workspace state: chat summaries, day headers,
 * tombstones, pending-send projection, unread counts and support-thread effects.
 *
 * Pure JVM module: callers and tests cross the same [reconcile] interface.
 */
class WorkspaceReconciler(
    private val clock: () -> Long = { System.currentTimeMillis() },
) {
    fun reconcile(state: WorkspaceState, event: WorkspaceEvent): Reconciliation = when (event) {
        is WorkspaceEvent.SnapshotLoaded -> loadSnapshot(state, event)
        is WorkspaceEvent.IncomingMessage -> incomingMessage(state, event)
        is WorkspaceEvent.LoadingOlderMessages -> loadingOlderMessages(state, event)
        is WorkspaceEvent.OlderMessagesLoaded -> olderMessagesLoaded(state, event)
        is WorkspaceEvent.MessageStatusChanged -> messageStatusChanged(state, event)
        is WorkspaceEvent.SupportHistoryLoaded -> supportHistoryLoaded(state, event)
        is WorkspaceEvent.LocalMessageSent -> localMessageSent(state, event.send)
        is WorkspaceEvent.CancelLocalMessage -> cancelLocalMessage(state, event)
        is WorkspaceEvent.DeleteLocalMessage -> deleteLocalMessage(state, event)
        is WorkspaceEvent.SendSettled -> sendSettled(state, event)
        WorkspaceEvent.RefreshRequested -> Reconciliation(state, listOf(WorkspaceEffect.RefreshWorkspace))
        WorkspaceEvent.SecurityAlert -> Reconciliation(
            state,
            listOf(
                WorkspaceEffect.Toast("New sign-in detected — check Bunch"),
                WorkspaceEffect.RefreshWorkspace,
            ),
        )
        WorkspaceEvent.QueueCleared -> Reconciliation(state.copy(pendingSends = emptyList()))
        // Keep seen support message IDs so signing back in does not re-flag old Bunch
        // chat messages as unread on this device.
        WorkspaceEvent.SignedOut -> Reconciliation(
            WorkspaceState(seenSupportMessageIds = state.seenSupportMessageIds),
        )
    }

    private fun loadSnapshot(
        state: WorkspaceState,
        event: WorkspaceEvent.SnapshotLoaded,
    ): Reconciliation {
        val ws = event.workspace
        val hidden = state.hiddenMessageIds + ws.hiddenMessageIds
        val chats = ws.chats.map { chat ->
            deriveSummary(
                chat.copy(loadingOlderHistory = false),
                projectHistory(chat.id, chat.history.orEmpty(), state, hidden),
            )
        }
        val support = state.chats.firstOrNull { it.isSupport }
            ?.takeIf { !it.history.isNullOrEmpty() || event.activeChatId == SUPPORT_CHAT_ID }
            ?.let { sc ->
                deriveSummary(sc, projectHistory(SUPPORT_CHAT_ID, sc.history.orEmpty(), state, hidden))
            }
        return Reconciliation(
            state.copy(
                chats = chats + listOfNotNull(support),
                meId = ws.meId,
                meName = ws.meName,
                meFirst = ws.meFirst,
                meLast = ws.meLast,
                meDob = ws.meDob,
                mePhone = ws.mePhone,
                mePhoto = ws.mePhoto,
                personInfo = ws.personInfo,
                usernames = ws.usernames,
                picsMap = ws.picsMap,
                baseContacts = ws.baseContacts,
                extraContacts = ws.extraContacts,
                blockedNames = ws.blockedNames,
                blockedUserIds = ws.blockedUserIds,
                devices = ws.devices,
                deviceKeys = ws.deviceKeys,
                settings = ws.settings,
                nameToUserId = ws.nameToUserId,
                userIdToName = ws.userIdToName,
                chatDirectOtherId = ws.chatDirectOtherId,
                hiddenMessageIds = hidden,
            ),
        )
    }

    private fun incomingMessage(
        state: WorkspaceState,
        event: WorkspaceEvent.IncomingMessage,
    ): Reconciliation {
        val chat = state.chats.firstOrNull { it.id == event.chatId }
            ?: return Reconciliation(state, listOf(WorkspaceEffect.RefreshWorkspace))
        // A sender this account blocked never reaches the chat, the unread count or a receipt.
        if (event.senderId != null && event.senderId in state.blockedUserIds) {
            return Reconciliation(state)
        }
        if (event.message.id in state.hiddenMessageIds ||
            chat.history.orEmpty().any { it.id == event.message.id }
        ) return Reconciliation(state)

        val now = clock()
        val today = formatDateHeader(now, now)
        val prev = chat.history?.lastOrNull()
        val header = if (prev == null || (prev.dateHeader != null && prev.dateHeader != today)) today else null
        val isMe = event.senderId != null && event.senderId == event.currentUserId
        val history = projectHistory(
            event.chatId,
            chat.history.orEmpty() + event.message.copy(dateHeader = header),
            state,
            state.hiddenMessageIds,
        )
        val unread = if (event.activeChatId == event.chatId || isMe || event.message.isSystem) {
            0
        } else {
            chat.unreadCount + 1
        }
        val updated = deriveSummary(chat, history).copy(unreadCount = unread)
        val effects = buildList {
            if (event.senderId != null && event.senderId != event.currentUserId) {
                add(WorkspaceEffect.Receipt(event.chatId, isRead = event.activeChatId == event.chatId))
            }
        }
        return Reconciliation(replaceChat(state, updated), effects)
    }

    private fun loadingOlderMessages(
        state: WorkspaceState,
        event: WorkspaceEvent.LoadingOlderMessages,
    ): Reconciliation {
        val chat = state.chats.firstOrNull { it.id == event.chatId }
            ?: return Reconciliation(state)
        return Reconciliation(
            replaceChat(state, chat.copy(loadingOlderHistory = event.loading)),
        )
    }

    private fun olderMessagesLoaded(
        state: WorkspaceState,
        event: WorkspaceEvent.OlderMessagesLoaded,
    ): Reconciliation {
        val chat = state.chats.firstOrNull { it.id == event.chatId }
            ?: return Reconciliation(state)
        if (event.messages.isEmpty()) {
            return Reconciliation(
                replaceChat(state, chat.copy(hasMoreHistory = event.hasMore, loadingOlderHistory = false)),
            )
        }
        val existing = chat.history.orEmpty()
        val knownIds = existing.map { it.id }.toSet()
        val prepended = event.messages.filterNot { it.id in knownIds }
        if (prepended.isEmpty()) {
            return Reconciliation(
                replaceChat(state, chat.copy(hasMoreHistory = event.hasMore, loadingOlderHistory = false)),
            )
        }
        val now = clock()
        val combined = prepended.map { m ->
            val ms = parseIsoTimestamp(m.createdAt)
            m.copy(dateHeader = ms?.let { formatDateHeader(it, now) } ?: m.dateHeader)
        } + existing
        val projected = projectHistory(
            event.chatId,
            combined,
            state,
            state.hiddenMessageIds,
        )
        val history = recomputeDateHeaders(projected, now)
        val updated = deriveSummary(
            chat.copy(hasMoreHistory = event.hasMore, loadingOlderHistory = false),
            history,
        )
        return Reconciliation(replaceChat(state, updated))
    }

    /** Keeps day headers consistent where an older page meets the loaded page. */
    private fun recomputeDateHeaders(history: List<ChatMessage>, nowMs: Long): List<ChatMessage> {
        var prevHeader: String? = null
        return history.map { m ->
            val ms = parseIsoTimestamp(m.createdAt)
            if (ms == null) {
                // Local-only messages keep their existing header.
                if (m.dateHeader != null) prevHeader = m.dateHeader
                m
            } else {
                val header = formatDateHeader(ms, nowMs)
                val effective = header.takeIf { it != prevHeader }
                prevHeader = header
                m.copy(dateHeader = effective)
            }
        }
    }

    private fun messageStatusChanged(
        state: WorkspaceState,
        event: WorkspaceEvent.MessageStatusChanged,
    ): Reconciliation {
        val chat = state.chats.firstOrNull { it.id == event.chatId }
            ?: return Reconciliation(state, listOf(WorkspaceEffect.RefreshWorkspace))
        if (chat.history?.any { it.id == event.messageId } != true) {
            return Reconciliation(state, listOf(WorkspaceEffect.RefreshWorkspace))
        }
        val history = chat.history.map { m ->
            when {
                m.id == event.messageId -> m.copy(
                    status = event.status,
                    pinned = event.pinned ?: m.pinned,
                )
                event.pinned == true && m.pinned -> m.copy(pinned = false)
                else -> m
            }
        }
        return Reconciliation(replaceChat(state, deriveSummary(chat, history)))
    }

    private fun supportHistoryLoaded(
        state: WorkspaceState,
        event: WorkspaceEvent.SupportHistoryLoaded,
    ): Reconciliation {
        val fresh = event.history.filterNot { it.id in state.seenSupportMessageIds }
        val freshAlerts = fresh.filter { it.isSecurityAlert }
        val seen = state.seenSupportMessageIds + event.history.map { it.id }
        val effects = buildList {
            if (freshAlerts.isNotEmpty()) add(WorkspaceEffect.Toast("New sign-in detected — check Bunch"))
        }
        val visible = projectHistory(SUPPORT_CHAT_ID, event.history, state, state.hiddenMessageIds)
        val without = state.chats.filterNot { it.isSupport }
        val activeChanged = event.activeChatId == SUPPORT_CHAT_ID
        if (visible.isEmpty() && !activeChanged) {
            return Reconciliation(state.copy(chats = without, seenSupportMessageIds = seen), effects)
        }
        val existing = state.chats.firstOrNull { it.isSupport }
        val last = visible.lastOrNull()
        val support = ChatItem(
            id = SUPPORT_CHAT_ID,
            name = SUPPORT_CHAT_NAME,
            isSupport = true,
            avatar = listOf("support"),
            lastMessage = last?.text.orEmpty(),
            lastTime = last?.time.orEmpty(),
            unreadCount = if (activeChanged) {
                0
            } else {
                (existing?.unreadCount ?: 0) + fresh.count { !it.isMe }
            },
            history = visible,
            colorIndex = 0,
        )
        return Reconciliation(
            state.copy(chats = without + support, seenSupportMessageIds = seen),
            effects,
        )
    }

    private fun localMessageSent(state: WorkspaceState, send: PendingSend): Reconciliation {
        val chat = state.chats.firstOrNull { it.id == send.chatId }
            ?: return Reconciliation(state)
        val now = clock()
        val history = chat.history.orEmpty()
        val stamped = send.message.copy(
            time = formatTime24(now),
            dateHeader = if (history.any { it.dateHeader == "Today" }) null else "Today",
            status = MsgStatus.PENDING,
        )
        val updated = deriveSummary(chat, history + stamped)
        return Reconciliation(
            state.copy(
                chats = replaceChatList(state.chats, updated),
                pendingSends = state.pendingSends + send.copy(message = stamped),
            ),
        )
    }

    private fun cancelLocalMessage(
        state: WorkspaceState,
        event: WorkspaceEvent.CancelLocalMessage,
    ): Reconciliation {
        val chat = state.chats.firstOrNull { it.id == event.chatId }
            ?: return Reconciliation(state)
        val history = chat.history.orEmpty().toMutableList()
        val idx = history.indexOfFirst { it.id == event.messageId }
        if (idx < 0) return Reconciliation(state)
        val removed = history.removeAt(idx)
        if (removed.dateHeader != null && idx < history.size && history[idx].dateHeader == null) {
            history[idx] = history[idx].copy(dateHeader = removed.dateHeader)
        }
        return Reconciliation(
            state.copy(
                chats = replaceChatList(state.chats, deriveSummary(chat, history)),
                pendingSends = state.pendingSends.filterNot {
                    it.chatId == event.chatId && it.message.id == event.messageId
                },
            ),
        )
    }

    private fun deleteLocalMessage(
        state: WorkspaceState,
        event: WorkspaceEvent.DeleteLocalMessage,
    ): Reconciliation {
        val chat = state.chats.firstOrNull { it.id == event.chatId }
            ?: return Reconciliation(state)
        val target = chat.history.orEmpty().firstOrNull { it.id == event.messageId }
            ?: return Reconciliation(state)
        val placeholder = deletedPlaceholder(target)
        val history = chat.history.orEmpty().map { m ->
            if (m.id == event.messageId) placeholder else m
        }
        return Reconciliation(
            state.copy(
                chats = replaceChatList(state.chats, deriveSummary(chat, history)),
                hiddenMessageIds = state.hiddenMessageIds + event.messageId,
                tombstones = state.tombstones + (event.messageId to Tombstone(event.chatId, placeholder)),
                pendingSends = state.pendingSends.filterNot { it.message.id == event.messageId },
            ),
        )
    }

    private fun sendSettled(
        state: WorkspaceState,
        event: WorkspaceEvent.SendSettled,
    ): Reconciliation {
        val chat = state.chats.firstOrNull { it.id == event.chatId }
            ?: return Reconciliation(state.copy(pendingSends = state.pendingSends.filterNot {
                it.message.id == event.messageId
            }))
        val history = chat.history?.map { m ->
            if (m.id == event.messageId) m.copy(status = event.status) else m
        }
        return Reconciliation(
            state.copy(
                chats = replaceChatList(state.chats, deriveSummary(chat, history)),
                pendingSends = state.pendingSends.filterNot { it.message.id == event.messageId },
            ),
        )
    }

    /**
     * Project tombstones and queued sends onto a server history. Single owner of
     * deleted-message placeholders, tombstone reinsertion and "Today" headers.
     */
    private fun projectHistory(
        chatId: String,
        serverHistory: List<ChatMessage>,
        state: WorkspaceState,
        hidden: Set<String>,
    ): List<ChatMessage> {
        val serverIds = serverHistory.map { it.id }.toSet()
        val result = serverHistory.map { m ->
            if (m.id in hidden) state.tombstones[m.id]?.message ?: deletedPlaceholder(m) else m
        }.toMutableList()

        // "Delete for everyone" removes the row on the server; restore local
        // tombstones at their previous position in the local history.
        val localHistory = state.chats.firstOrNull { it.id == chatId }?.history.orEmpty()
        val missing = state.tombstones.values.filter { it.chatId == chatId && it.message.id !in serverIds }
        for (tombstone in missing) {
            val localIdx = localHistory.indexOfFirst { it.id == tombstone.message.id }
            var insertAt = result.size
            for (i in localIdx - 1 downTo 0) {
                val pos = result.indexOfFirst { it.id == localHistory[i].id }
                if (pos >= 0) {
                    insertAt = pos + 1
                    break
                }
            }
            if (insertAt == result.size && localIdx >= 0) {
                for (i in localIdx + 1 until localHistory.size) {
                    val pos = result.indexOfFirst { it.id == localHistory[i].id }
                    if (pos >= 0) {
                        insertAt = pos
                        break
                    }
                }
            }
            if (result.none { it.id == tombstone.message.id }) {
                result.add(insertAt, tombstone.message)
            }
        }

        state.pendingSends.filter { it.chatId == chatId }.forEach { queued ->
            if (result.none { it.id == queued.message.id }) {
                val prev = result.lastOrNull()
                val header = if (prev == null || (prev.dateHeader != null && prev.dateHeader != "Today")) "Today" else null
                result.add(queued.message.copy(status = MsgStatus.PENDING, dateHeader = header))
            }
        }
        return result
    }

    /** One derivation of Chat summary fields, used by every state transition. */
    private fun deriveSummary(chat: ChatItem, history: List<ChatMessage>?): ChatItem {
        val last = history?.lastOrNull()
        val preview = when {
            last == null -> ""
            last.text.isNotBlank() -> last.text
            last.file != null -> last.file.fileName.ifBlank { "Attachment" }
            last.poll != null -> "Poll: ${last.poll.question}"
            last.sharedContact != null -> "Contact: ${last.sharedContact.name}"
            else -> ""
        }
        val lastText = when {
            last == null -> ""
            last.isMe -> preview
            chat.isGroup && last.sender.isNotBlank() && preview.isNotBlank() -> "${last.sender}: $preview"
            else -> preview
        }
        return chat.copy(
            history = history,
            lastMessage = lastText,
            lastTime = last?.time.orEmpty(),
            status = if (last?.isMe == true) last.status else null,
        )
    }

    private fun replaceChat(state: WorkspaceState, chat: ChatItem): WorkspaceState =
        state.copy(chats = replaceChatList(state.chats, chat))

    private fun replaceChatList(chats: List<ChatItem>, chat: ChatItem): List<ChatItem> =
        chats.map { if (it.id == chat.id) chat else it }

    companion object {
        const val SUPPORT_CHAT_ID = "support"
        const val SUPPORT_CHAT_NAME = "Bunch"

        fun deletedPlaceholder(message: ChatMessage): ChatMessage = message.copy(
            text = DELETED_MESSAGE_TEXT,
            quote = null,
            file = null,
            poll = null,
            sharedContact = null,
            reactions = emptyMap(),
            myReaction = null,
            status = null,
            forwarded = false,
            pinned = false,
            isSecurityAlert = false,
            isDeleted = true,
        )
    }
}
