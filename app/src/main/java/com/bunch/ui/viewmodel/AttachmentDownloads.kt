package com.bunch.ui

import android.app.Application
import android.util.Log
import androidx.lifecycle.viewModelScope
import com.bunch.data.AttachmentDownloader
import com.bunch.data.ChatMessage
import com.bunch.data.FileAttachment
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

/**
 * Checks the app's private internal storage for attachments already saved for [messages]
 * so previously downloaded files stay marked as saved after switching chats or restarting.
 */
internal fun BunchViewModel.hydrateSavedDownloadsImpl(messages: List<ChatMessage>) {
    val candidates = messages.mapNotNull { msg ->
        val file = msg.file ?: return@mapNotNull null
        if (msg.isMe || file.isVisualMedia) return@mapNotNull null
        if (_downloads.value[msg.id]?.savedUri != null) return@mapNotNull null
        msg.id to file.fileName.ifBlank { "attachment" }
    }
    if (candidates.isEmpty()) return
    viewModelScope.launch(Dispatchers.IO) {
        val app = getApplication<Application>()
        val found = mutableMapOf<String, AttachmentDownload>()
        candidates.forEach { (id, name) ->
            val saved = AttachmentDownloader.existingSavedFile(app, id, name)
            if (saved != null) {
                found[id] = AttachmentDownload(
                    fileName = name,
                    progress = 1f,
                    savedUri = saved.toString(),
                    hasTotalSize = true,
                )
            }
        }
        if (found.isNotEmpty()) {
            _downloads.update { current ->
                val merged = current.toMutableMap()
                found.forEach { (id, entry) ->
                    if (merged[id]?.savedUri == null) merged[id] = entry
                }
                merged
            }
        }
    }
}

/**
 * Fetches a chat attachment from its signed storage URL and saves it in the app's private
 * internal storage (`filesDir/downloads/`).
 *
 * [AttachmentDownload.progress] tracks the bytes actually received from the server, so the
 * badge ring and percentage match real transfer progress.
 */
internal fun BunchViewModel.downloadAttachmentImpl(
    messageId: String,
    file: FileAttachment,
    silent: Boolean = false,
) {
    if (file.isVisualMedia) return
    val url = file.uriString?.takeIf { it.isNotBlank() }
    val name = file.fileName.ifBlank { "attachment" }
    if (url == null) {
        if (!silent) showToast("This attachment isn’t available any more")
        return
    }
    if (!url.startsWith("http://", ignoreCase = true) && !url.startsWith("https://", ignoreCase = true)) {
        if (!silent) showToast("This file is already on this device")
        return
    }
    val current = _downloads.value[messageId]
    if (current?.savedUri != null) return
    if (current != null && !current.failed) return

    val app = getApplication<Application>()
    AttachmentDownloader.existingSavedFile(app, messageId, name)?.let { existing ->
        _downloads.putDownload(
            messageId,
            AttachmentDownload(fileName = name, progress = 1f, savedUri = existing.toString(), hasTotalSize = true),
        )
        return
    }

    _downloads.putDownload(
        messageId,
        AttachmentDownload(fileName = name, progress = 0f, hasTotalSize = false),
    )

    viewModelScope.launch(Dispatchers.IO) {
        val temp = File(app.cacheDir, "bunch-download-${UUID.randomUUID()}")
        try {
            var lastPercent = -1
            var lastHasTotal = false
            val bytes = AttachmentDownloader.stream(url, temp) { read, total ->
                val hasTotal = total > 0L
                val fraction = if (hasTotal) (read.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
                val percent = (fraction * 100f).toInt().coerceIn(0, 100)
                if (percent != lastPercent || hasTotal != lastHasTotal) {
                    lastPercent = percent
                    lastHasTotal = hasTotal
                    _downloads.putDownload(
                        messageId,
                        AttachmentDownload(
                            fileName = name,
                            progress = fraction,
                            hasTotalSize = hasTotal,
                        ),
                    )
                }
            }
            if (bytes <= 0L) error("Empty download")
            val uri = AttachmentDownloader.publish(app, temp, name, file.mimeType, messageId)
                ?: error("Couldn’t save the file")
            val savedEntry = AttachmentDownload(
                fileName = name,
                progress = 1f,
                savedUri = uri.toString(),
                hasTotalSize = true,
                showDoneTick = true,
            )
            _downloads.putDownload(messageId, savedEntry)
            if (!silent) showToast("Saved $name")
            viewModelScope.launch {
                delay(1800L)
                _downloads.update { current ->
                    val latest = current[messageId]
                    if (latest != null && latest.savedUri == savedEntry.savedUri && latest.showDoneTick) {
                        current + (messageId to latest.copy(showDoneTick = false))
                    } else {
                        current
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("BunchViewModel", "Attachment download failed for $messageId", e)
            _downloads.putDownload(
                messageId,
                AttachmentDownload(fileName = name, progress = 0f, failed = true, hasTotalSize = false),
            )
            if (!silent) showToast("Couldn’t download $name")
        } finally {
            runCatching { temp.delete() }
        }
    }
}

private fun MutableStateFlow<Map<String, AttachmentDownload>>.putDownload(
    messageId: String,
    download: AttachmentDownload,
) {
    update { it + (messageId to download) }
}
