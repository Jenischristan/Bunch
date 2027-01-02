package com.bunch.ui

import com.bunch.workspace.WorkspaceCommand
import android.app.Application
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.viewModelScope
import com.bunch.data.AttachmentStager
import com.bunch.data.BunchFormatting
import com.bunch.data.ChatMessage
import com.bunch.data.FileAttachment
import com.bunch.data.MsgStatus
import com.bunch.data.PollData
import com.bunch.data.RecentFileEntry
import com.bunch.data.SharedContactData
import com.bunch.data.SheetAction
import com.bunch.push.PushNotifierHolder
import com.bunch.workspace.PendingSend
import com.bunch.workspace.WorkspaceEvent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import java.util.UUID
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue



internal fun BunchViewModel.openChatImpl(chatId: String) {
    updateUiState { s ->
        s.copy(
            chats = s.chats.map { c -> if (c.id == chatId) c.copy(unreadCount = 0) else c },
            activeChatId = chatId,
            selectedMessageId = null,
            replyQuote = null,
            chatSearchOpen = false,
            chatSearchQuery = "",
            showMainMenu = false,
            selectedChatRowIds = emptySet(),
        )
    }
    runCatching { PushNotifierHolder.get(getApplication()).cancel(chatId) }
    if (remoteSessionActive && chatId != SUPPORT_CHAT_ID) {
        remoteCall(refresh = true) { repo ->
            runCatching { repo.submit(WorkspaceCommand.ManageAccount(WorkspaceCommand.AccountAction.UpdatePresence(true, deviceKey))) }
            repo.submit(WorkspaceCommand.ManageChat(WorkspaceCommand.ChatAction.MarkRead(chatId)))
        }
    }
    }

internal fun BunchViewModel.closeChatImpl() {
    updateUiState {
        it.copy(
            activeChatId = null,
            selectedMessageId = null,
            replyQuote = null,
            chatSearchOpen = false,
            chatSearchQuery = "",
        )
    }
    }

internal fun BunchViewModel.toggleChatSearchImpl() {
    updateUiState { s ->
        val next = !s.chatSearchOpen
        s.copy(
            chatSearchOpen = next,
            chatSearchQuery = "",
            selectedMessageId = null,
        )
    }
    }

internal fun BunchViewModel.openChatSearchDirectlyImpl() {
    updateUiState {
        it.copy(
            profileOpen = false,
            chatSearchOpen = true,
            chatSearchQuery = "",
            selectedMessageId = null,
        )
    }
    }

internal fun BunchViewModel.setChatSearchQueryImpl(q: String) {
    updateUiState { it.copy(chatSearchQuery = q, selectedMessageId = null) }
    }

internal fun BunchViewModel.selectMessageImpl(index: Int?) {
    val id = index?.let { _state.value.activeChat?.history?.getOrNull(it)?.id }
    updateUiState { it.copy(selectedMessageId = id) }
    }

internal fun BunchViewModel.selectMessageByIdImpl(messageId: String?) {
    updateUiState { it.copy(selectedMessageId = messageId) }
    }

internal fun BunchViewModel.toggleActiveChatFavImpl() {
    val c = _state.value.activeChat?.takeUnless { it.isSupport } ?: return
    val nextFav = !c.isFav
    updateUiState { s ->
        s.copy(chats = s.chats.map { if (it.id == c.id) it.copy(isFav = nextFav) else it })
    }
    syncChatPrefs(c.id, WorkspaceCommand.ChatPreferences(favourite = nextFav))
    showToast(if (nextFav) "Added to favourites" else "Removed from favourites")
    }

internal fun BunchViewModel.startReplyImpl(index: Int) {
    val c = _state.value.activeChat ?: return
    val msg = c.history?.getOrNull(index) ?: return
    updateUiState { it.copy(replyQuote = msg.text, selectedMessageId = null) }
    }

internal fun BunchViewModel.cancelReplyImpl() {
    updateUiState { it.copy(replyQuote = null) }
    }

internal fun BunchViewModel.reactToMessageImpl(index: Int, emoji: String) {
    val c = _state.value.activeChat?.takeUnless { it.isSupport } ?: return
    val history = c.history?.toMutableList() ?: return
    val msg = history.getOrNull(index) ?: return
    val map = msg.reactions.toMutableMap()
    msg.myReaction?.let { prev ->
        val n = (map[prev] ?: 1) - 1
        if (n <= 0) map.remove(prev) else map[prev] = n
    }
    val nextMy = if (msg.myReaction == emoji) null else {
        map[emoji] = (map[emoji] ?: 0) + 1
        emoji
    }
    history[index] = msg.copy(reactions = map, myReaction = nextMy)
    updateUiState { s ->
        s.copy(
            selectedMessageId = null,
            chats = s.chats.map { if (it.id == c.id) it.copy(history = history) else it },
        )
    }
    val previous = msg.myReaction
    if (previous != null && previous != nextMy) {
        remoteCall(refresh = true) { it.submit(WorkspaceCommand.ManageMessage(WorkspaceCommand.MessageAction.React(msg.id, previous, false))) }
    }
    if (nextMy != null) {
        remoteCall(refresh = true) { it.submit(WorkspaceCommand.ManageMessage(WorkspaceCommand.MessageAction.React(msg.id, nextMy, true))) }
    }
    }

internal fun BunchViewModel.togglePinSelectedMessageImpl() {
    val c = _state.value.activeChat?.takeUnless { it.isSupport } ?: return
    val selectedId = _state.value.selectedMessageId ?: return
    val history = c.history ?: return
    val target = history.firstOrNull { it.id == selectedId } ?: return
    if (target.status == MsgStatus.PENDING) {
        showToast("Wait until the message is sent")
        return
    }
    if (!remoteSessionActive || gateway == null) {
        showToast("Not connected to backend")
        return
    }
    val wasPinned = target.pinned
    // Only one pinned message per chat; a message hidden for me (deleted for
    // me only) still keeps its server pin, so keep local pin state scoped to
    // the visible history and let the server RPC clear all other pins.
    val updated = history.map { m -> m.copy(pinned = m.id == target.id && !wasPinned) }
    updateUiState { s ->
        s.copy(
            selectedMessageId = null,
            chats = s.chats.map { if (it.id == c.id) it.copy(history = updated) else it },
        )
    }
    viewModelScope.launch {
        try {
            withWorkspace { it.submit(WorkspaceCommand.ManageMessage(WorkspaceCommand.MessageAction.Pin(target.id, !wasPinned))) }
            scheduleRemoteRefresh()
            showToast(if (wasPinned) "Message unpinned" else "Message pinned")
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            updateUiState { s ->
                s.copy(chats = s.chats.map { if (it.id == c.id) it.copy(history = history) else it })
            }
            showToast("Couldn’t sync pin")
        }
    }
    }

internal fun BunchViewModel.removeMessageLocallyImpl(chatId: String, messageId: String) {
    remoteAttachmentBytes.remove(messageId)
    pendingAttachmentStaging.remove(messageId)?.cancel()
    val stagedPath = remoteAttachmentPaths.remove(messageId)
    if (stagedPath != null) {
        viewModelScope.launch(Dispatchers.IO) { runCatching { File(stagedPath).delete() } }
    }
    dispatch(WorkspaceEvent.CancelLocalMessage(chatId, messageId))
    updateUiState { it.copy(selectedMessageId = null) }
    }

internal fun BunchViewModel.retryPendingMessageImpl(chatId: String, messageId: String) {
    val c = _state.value.chats.firstOrNull { it.id == chatId } ?: return
    val target = c.history?.firstOrNull { it.id == messageId } ?: return
    val repo = gateway
    if (!remoteSessionActive || repo == null) {
        showToast("Not connected to backend")
        return
    }
    updateUiState { it.copy(selectedMessageId = null) }
    val alreadyQueued = workspace.pendingSends.any { it.message.id == messageId && it.chatId == chatId }
    if (alreadyQueued) {
        drainPendingSends()
        showToast("Retrying message…")
        return
    }
    viewModelScope.launch {
        try {
            val staging = remoteAttachmentPaths[messageId]?.let { pendingAttachmentStaging[messageId] }
            if (staging != null && staging.await() != true) {
                showToast("Couldn’t read attachment file")
                return@launch
            }
            val action = if (c.isSupport) {
                WorkspaceCommand.MessageAction.SendSupport(target.text, thread = "support")
            } else {
                WorkspaceCommand.MessageAction.Send(
                    message = target,
                    chatId = chatId,
                    attachmentBytes = remoteAttachmentBytes[messageId],
                    nameToUserId = workspace.nameToUserId,
                    attachmentFilePath = remoteAttachmentPaths[messageId],
                )
            }
            repo.submit(WorkspaceCommand.ManageMessage(action))
            remoteAttachmentBytes.remove(messageId)
            pendingAttachmentStaging.remove(messageId)
            val stagedPath = remoteAttachmentPaths.remove(messageId)
            if (stagedPath != null) {
                withContext(Dispatchers.IO) { runCatching { File(stagedPath).delete() } }
            }
            dispatch(WorkspaceEvent.SendSettled(chatId, messageId, MsgStatus.SENT))
            if (c.isSupport) refreshSupportThread() else scheduleRemoteRefresh()
            showToast("Message sent")
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            showToast(errorMessage(e, "Couldn’t send message"))
        }
    }
}

internal fun BunchViewModel.openPendingMessageSheetImpl(chatId: String, messageId: String) {
    val c = _state.value.chats.firstOrNull { it.id == chatId } ?: return
    val target = c.history?.firstOrNull { it.id == messageId } ?: return
    if (target.status != MsgStatus.PENDING) return
    openActionSheet(
        title = "This message is still waiting to be sent.",
        actions = listOf(
            SheetAction("Retry sending") {
                retryPendingMessage(chatId, messageId)
            },
            SheetAction("Cancel sending", isDanger = true) {
                removeMessageLocally(chatId, messageId)
                showToast("Message cancelled")
            },
            SheetAction("Keep") {},
        ),
    )
}

internal fun BunchViewModel.deleteSelectedMessageImpl() {
    val c = _state.value.activeChat ?: return
    val selectedId = _state.value.selectedMessageId ?: return
    val target = c.history?.firstOrNull { it.id == selectedId } ?: return
    if (target.status == MsgStatus.PENDING) {
        openPendingMessageSheetImpl(c.id, target.id)
        return
    }
    if (!remoteSessionActive || gateway == null) {
        showToast("Not connected to backend")
        return
    }
    val deleteForMe = SheetAction("Delete for me", isDanger = true) {
        viewModelScope.launch {
            try {
                withWorkspace { it.submit(WorkspaceCommand.ManageMessage(WorkspaceCommand.MessageAction.Delete(target.id, WorkspaceCommand.DeleteScope.FOR_ME))) }
                dispatch(WorkspaceEvent.DeleteLocalMessage(c.id, target.id))
                updateUiState { it.copy(selectedMessageId = null) }
                scheduleRemoteRefresh()
                showToast("Message deleted for you")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                showToast(errorMessage(e, "Couldn’t delete message"))
            }
        }
    }
    val actions = when {
        c.isSupport -> listOf(
            SheetAction("Delete message", isDanger = true) {
                viewModelScope.launch {
                    try {
                        withWorkspace { it.submit(WorkspaceCommand.ManageMessage(WorkspaceCommand.MessageAction.Delete(target.id, WorkspaceCommand.DeleteScope.SUPPORT))) }
                        dispatch(WorkspaceEvent.DeleteLocalMessage(c.id, target.id))
                        updateUiState { it.copy(selectedMessageId = null) }
                        refreshSupportThread()
                        showToast("Message deleted")
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        showToast(errorMessage(e, "Couldn’t delete message"))
                    }
                }
            },
        )
        // Only the sender may delete a message for everyone; other people's
        // messages can only be removed from this device.
        target.isMe -> listOf(
            SheetAction("Delete for everyone", isDanger = true) {
                viewModelScope.launch {
                    try {
                        withWorkspace { it.submit(WorkspaceCommand.ManageMessage(WorkspaceCommand.MessageAction.Delete(target.id, WorkspaceCommand.DeleteScope.FOR_EVERYONE))) }
                        dispatch(WorkspaceEvent.DeleteLocalMessage(c.id, target.id))
                        updateUiState { it.copy(selectedMessageId = null) }
                        scheduleRemoteRefresh()
                        showToast("Message deleted for everyone")
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        showToast(errorMessage(e, "Couldn’t delete message"))
                    }
                }
            },
            deleteForMe,
            SheetAction("Cancel") {},
        )
        else -> listOf(deleteForMe, SheetAction("Cancel") {})
    }
    openActionSheet(title = "Delete this message?", actions = actions)
    }

internal fun BunchViewModel.sendMessageImpl(
    text: String,
    chatIdOverride: String? = null,
    forwarded: Boolean = false,
    file: FileAttachment? = null,
    poll: PollData? = null,
    sharedContact: SharedContactData? = null,
    ) {
    val targetId = chatIdOverride ?: _state.value.activeChatId ?: return
    val c = _state.value.chats.firstOrNull { it.id == targetId } ?: return
    val app = getApplication<Application>()
    // Local content URIs are staged to a cache file on IO so a 60+ MiB attachment is
    // streamed to Storage instead of being loaded whole into heap memory.
    val localUri = file?.uriString?.takeIf {
        it.startsWith("content:") || it.startsWith("file:")
    }
    val stagedPath = localUri?.let { File(app.cacheDir, "bunch-outgoing-${UUID.randomUUID()}.bin").absolutePath }
    val bytes = if (file != null && localUri == null) readUriBytes(file.uriString) else null
    val msg = ChatMessage(
        isMe = true,
        text = text,
        time = "", // Stamped by the Workspace reconciler.
        status = MsgStatus.PENDING,
        quote = if (forwarded) null else _state.value.replyQuote,
        forwarded = forwarded,
        file = file,
        poll = poll,
        sharedContact = sharedContact,
    )
    dispatch(
        WorkspaceEvent.LocalMessageSent(
            PendingSend(
                message = msg,
                chatId = targetId,
                attachmentBytes = bytes,
                nameToUserId = workspace.nameToUserId,
                isSupport = c.isSupport,
                attachmentFilePath = stagedPath,
            ),
        ),
    )
    val sent = workspace.pendingSends.lastOrNull { it.message.id == msg.id }?.message ?: msg
    bytes?.let { remoteAttachmentBytes[sent.id] = it }
    if (localUri != null && stagedPath != null) {
        val ready = CompletableDeferred<Boolean>()
        pendingAttachmentStaging[sent.id] = ready
        remoteAttachmentPaths[sent.id] = stagedPath
        viewModelScope.launch(Dispatchers.IO) {
            val ok = AttachmentStager.stage(app, localUri, File(stagedPath))
            ready.complete(ok)
            if (!ok) {
                pendingAttachmentStaging.remove(sent.id)
                remoteAttachmentPaths.remove(sent.id)
                dispatch(WorkspaceEvent.CancelLocalMessage(targetId, sent.id))
                showToast("Couldn’t attach ${file.fileName.ifBlank { "file" }}")
            }
        }
    }
    updateUiState { s ->
        s.copy(
            replyQuote = null,
            selectedMessageId = null,
            chatSearchQuery = "",
            lastSentMessageId = sent.id,
        )
    }
    drainPendingSends()
    }

internal fun BunchViewModel.sendPollImpl(poll: PollData) {
    sendMessage(text = "Poll: ${poll.question}", poll = poll)
    }

internal fun BunchViewModel.votePollImpl(msgIndex: Int, optionId: String) {
    val c = _state.value.activeChat?.takeUnless { it.isSupport } ?: return
    val history = c.history?.toMutableList() ?: return
    val msg = history.getOrNull(msgIndex) ?: return
    val poll = msg.poll ?: return
    val me = _state.value.meName

    val alreadyVotedThis = poll.options.any { it.id == optionId && me in it.voters }
    val alreadyVotedAny = poll.options.any { me in it.voters }

    if (!poll.allowRevote && !poll.allowMultiple && alreadyVotedAny && !alreadyVotedThis) {
        showToast("Revoting is turned off for this poll")
        return
    }
    if (!poll.allowRevote && alreadyVotedThis) {
        showToast("Your vote is locked")
        return
    }

    val updatedOptions = poll.options.map { opt ->
        val hasMe = me in opt.voters
        when {
            opt.id == optionId && hasMe -> opt.copy(voters = opt.voters - me)
            opt.id == optionId && !hasMe -> opt.copy(voters = opt.voters + me)
            !poll.allowMultiple && hasMe -> opt.copy(voters = opt.voters - me)
            else -> opt
        }
    }
    history[msgIndex] = msg.copy(poll = poll.copy(options = updatedOptions))
    updateUiState { s ->
        s.copy(chats = s.chats.map { if (it.id == c.id) it.copy(history = history) else it })
    }
    remoteCall(refresh = true) { it.submit(WorkspaceCommand.ManageMessage(WorkspaceCommand.MessageAction.VotePoll(msg.id, optionId))) }
    }

internal fun BunchViewModel.sendSharedContactImpl(contact: SharedContactData) {
    sendMessage(text = "Contact: ${contact.name}", sharedContact = contact)
    }

internal fun BunchViewModel.attachFileUriImpl(uri: Uri) {
    val resolver = getApplication<Application>().contentResolver
    try {
        resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
    } catch (_: Exception) {
    }
    var fileName = "attachment"
    var fileSize = 1024L
    try {
        resolver.query(uri, null, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIdx >= 0) fileName = cursor.getString(nameIdx) ?: fileName
                if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) fileSize = cursor.getLong(sizeIdx).coerceAtLeast(0L)
            }
        }
    } catch (_: Exception) {
    }
    val mimeType = try {
        resolver.getType(uri) ?: "*/*"
    } catch (_: Exception) {
        "*/*"
    }
    val lowerName = fileName.lowercase(Locale.US)
    val isImage = mimeType.startsWith("image/") ||
        listOf(".jpg", ".jpeg", ".png", ".webp", ".gif", ".heic").any { lowerName.endsWith(it) }
    val isVideo = mimeType.startsWith("video/") ||
        listOf(".mp4", ".mov", ".mkv", ".webm", ".avi").any { lowerName.endsWith(it) }
    val sizeLabel = BunchFormatting.fileSizeLabel(fileSize)
    val uriString = uri.toString()

    val entry = RecentFileEntry(
        name = fileName,
        size = sizeLabel,
        uriString = uriString,
        mimeType = mimeType,
    )
    store.addRecentFile(entry)
    updateUiState { it.copy(recentFiles = store.loadRecentFiles()) }

    sendMessage(
        text = fileName,
        file = FileAttachment(
            size = sizeLabel,
            uriString = uriString,
            fileName = fileName,
            mimeType = mimeType,
            isImage = isImage,
            isVideo = isVideo,
        ),
    )
    }

internal fun BunchViewModel.attachRecentFileImpl(entry: RecentFileEntry) {
    store.addRecentFile(entry.copy(timestampMs = System.currentTimeMillis()))
    updateUiState { it.copy(recentFiles = store.loadRecentFiles()) }
    sendMessage(
        text = entry.name,
        file = FileAttachment(
            size = entry.size,
            uriString = entry.uriString,
            fileName = entry.name,
            mimeType = entry.mimeType,
            isImage = entry.isImage,
            isVideo = entry.isVideo,
        ),
    )
    }

internal fun BunchViewModel.unblockActiveChatImpl() {
    val c = _state.value.activeChat ?: return
    val otherId = workspace.chatDirectOtherId[c.id] ?: workspace.nameToUserId[c.name]
    updateUiState { s ->
        s.copy(
            blockedNames = s.blockedNames - c.name,
            blockedUserIds = if (otherId != null) s.blockedUserIds - otherId else s.blockedUserIds,
            chats = s.chats.map { if (it.id == c.id) it.copy(isBlocked = false) else it },
        )
    }
    syncBlockedNames()
    }
