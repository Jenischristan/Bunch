package com.bunch.ui

import android.app.Application
import android.util.Log
import androidx.lifecycle.viewModelScope
import com.bunch.data.AttachmentDownloader
import com.bunch.data.FileAttachment
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

/**
 * Fetches a chat attachment from its signed storage URL and saves it on this device.
 *
 * [AttachmentDownload.progress] tracks the bytes actually received, so the badge in the
 * bubble is the real download rather than a decoration.
 */
internal fun BunchViewModel.downloadAttachmentImpl(messageId: String, file: FileAttachment) {
    val url = file.uriString?.takeIf { it.isNotBlank() }
    val name = file.fileName.ifBlank { "attachment" }
    if (url == null) {
        showToast("This attachment isn’t available any more")
        return
    }
    val current = _downloads.value[messageId]
    if (current?.savedUri != null) return
    if (current != null && !current.failed) return

    _downloads.putDownload(messageId, AttachmentDownload(fileName = name, progress = 0f))

    viewModelScope.launch(Dispatchers.IO) {
        val app = getApplication<Application>()
        val temp = File(app.cacheDir, "bunch-download-${messageId.hashCode().toUInt()}")
        try {
            var lastPercent = -1
            val bytes = AttachmentDownloader.stream(url, temp) { read, total ->
                val fraction = if (total > 0) (read.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
                val percent = (fraction * 100).toInt()
                if (percent != lastPercent) {
                    lastPercent = percent
                    _downloads.putDownload(
                        messageId,
                        AttachmentDownload(fileName = name, progress = fraction),
                    )
                }
            }
            if (bytes <= 0L) error("Empty download")
            val uri = AttachmentDownloader.publish(app, temp, name, file.mimeType)
                ?: error("Couldn’t save the file")
            _downloads.putDownload(
                messageId,
                AttachmentDownload(fileName = name, progress = 1f, savedUri = uri.toString()),
            )
            showToast("Saved $name")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("BunchViewModel", "Attachment download failed for $messageId", e)
            _downloads.putDownload(
                messageId,
                AttachmentDownload(fileName = name, progress = 0f, failed = true),
            )
            showToast("Couldn’t download $name")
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
