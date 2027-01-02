package com.bunch.data

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Downloads a chat attachment from its signed storage URL into a file on this device.
 *
 * The body is streamed straight to disk so a large file is never held in memory, and the
 * reported byte counts are what the download badge renders as progress.
 */
internal object AttachmentDownloader {

    private const val BUFFER_SIZE = 64 * 1024
    private const val CONNECT_TIMEOUT_MS = 15_000
    private const val READ_TIMEOUT_MS = 30_000

    /**
     * Streams [url] into [destination], calling [onProgress] with `(bytesRead, totalBytes)`.
     * `totalBytes` is `-1` when the server does not report a Content-Length.
     *
     * @return the number of bytes written.
     */
    fun stream(url: String, destination: File, onProgress: (Long, Long) -> Unit): Long {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            instanceFollowRedirects = true
        }
        try {
            connection.connect()
            val code = connection.responseCode
            if (code !in 200..299) throw IllegalStateException("Download failed (HTTP $code)")
            val total = connection.contentLengthLong
            var read = 0L
            destination.parentFile?.mkdirs()
            connection.inputStream.use { input ->
                destination.outputStream().use { output ->
                    val buffer = ByteArray(BUFFER_SIZE)
                    while (true) {
                        val n = input.read(buffer)
                        if (n <= 0) break
                        output.write(buffer, 0, n)
                        read += n
                        onProgress(read, total)
                    }
                    output.flush()
                }
            }
            if (total >= 0 && read != total) {
                throw IOException("Incomplete download ($read of $total bytes)")
            }
            onProgress(read, if (total > 0) total else read)
            return read
        } finally {
            connection.disconnect()
        }
    }

    /**
     * Strips directory components and unsafe characters from a remote attachment name so it can
     * never escape the destination directory or break MediaStore insertion.
     */
    internal fun sanitizeDownloadFileName(raw: String?): String {
        val base = raw.orEmpty().substringAfterLast('/').substringAfterLast('\\').trim()
        val cleaned = base.map { ch ->
            if (ch.isLetterOrDigit() || ch == '.' || ch == '_' || ch == '-') ch else '_'
        }.joinToString("").trim('.', '_')
        return cleaned.take(120).takeIf { it.isNotBlank() && it != "." && it != ".." } ?: "attachment"
    }

    /** Picks a non-colliding file name in [dir], preserving the extension. */
    private fun uniqueTarget(dir: File, name: String): File {
        val extension = name.substringAfterLast('.').takeIf { '.' in name }?.let { ".$it" }.orEmpty()
        val stem = name.removeSuffix(extension)
        var candidate = File(dir, name)
        var suffix = 2
        while (candidate.exists()) {
            candidate = File(dir, "$stem ($suffix)$extension")
            suffix++
        }
        return candidate
    }

    /**
     * Copies a finished download into the shared Downloads folder (API 29+) or the app's
     * external files directory, returning a URI another app can open.
     */
    fun publish(context: Context, source: File, fileName: String, mimeType: String?): Uri? {
        val name = sanitizeDownloadFileName(fileName)
        val type = mimeType?.takeIf { it.isNotBlank() && it != "*/*" } ?: "application/octet-stream"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, name)
                put(MediaStore.Downloads.MIME_TYPE, type)
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = runCatching {
                context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            }.getOrNull()
            if (uri != null) {
                val written = runCatching {
                    val out = context.contentResolver.openOutputStream(uri) ?: error("No output stream")
                    out.use { stream ->
                        source.inputStream().use { input -> input.copyTo(stream, BUFFER_SIZE) }
                    }
                    values.clear()
                    values.put(MediaStore.Downloads.IS_PENDING, 0)
                    context.contentResolver.update(uri, values, null, null)
                    true
                }.getOrDefault(false)
                if (written) return uri
                runCatching { context.contentResolver.delete(uri, null, null) }
            }
        }
        val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
        val target = uniqueTarget(dir, name)
        return runCatching {
            source.inputStream().use { input ->
                target.outputStream().use { output -> input.copyTo(output, BUFFER_SIZE) }
            }
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", target)
        }.getOrNull()
    }
}
