package com.bunch.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.util.Log
import androidx.core.content.FileProvider
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Downloads chat attachments from their signed storage URLs straight into the app's private
 * internal storage (`filesDir/downloads/`).
 *
 * The response body is streamed directly to disk so large files are never held in memory, and
 * the byte counts reported via `onProgress` drive the live percentage in the download badge.
 */
internal object AttachmentDownloader {

    private const val BUFFER_SIZE = 64 * 1024
    private const val CONNECT_TIMEOUT_MS = 15_000
    private const val READ_TIMEOUT_MS = 30_000
    private const val INTERNAL_DOWNLOADS_DIR = "downloads"

    /**
     * Streams [url] into [destination], calling [onProgress] with `(bytesRead, totalBytes)`.
     * `totalBytes` is `-1` when the server does not report a Content-Length.
     *
     * @return the number of bytes written.
     */
    fun stream(url: String, destination: File, onProgress: (Long, Long) -> Unit): Long {
        val parsed = URL(url)
        val protocol = parsed.protocol.lowercase()
        require(protocol == "http" || protocol == "https") {
            "Unsupported attachment URL scheme: $protocol"
        }
        val connection = (parsed.openConnection() as HttpURLConnection).apply {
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
            onProgress(0L, total)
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
     * never escape the destination directory.
     */
    internal fun sanitizeDownloadFileName(raw: String?): String {
        val base = raw.orEmpty().substringAfterLast('/').substringAfterLast('\\').trim()
        val cleaned = base.map { ch ->
            if (ch.isLetterOrDigit() || ch == '.' || ch == '_' || ch == '-') ch else '_'
        }.joinToString("").trim('.', '_')
        return cleaned.take(120).takeIf { it.isNotBlank() && it != "." && it != ".." } ?: "attachment"
    }

    /** Deterministic, path-safe directory name for a message inside `filesDir/downloads/`. */
    private fun messageFolder(context: Context, messageId: String): File {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(messageId.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
            .take(24)
        return File(File(context.filesDir, INTERNAL_DOWNLOADS_DIR), digest)
    }

    /** Returns a FileProvider URI if this message's attachment is already saved in internal storage. */
    fun existingSavedFile(context: Context, messageId: String, fileName: String): Uri? {
        if (messageId.isBlank()) return null
        val target = File(messageFolder(context, messageId), sanitizeDownloadFileName(fileName))
        if (!target.isFile || target.length() <= 0L) return null
        return runCatching {
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", target)
        }.getOrNull()
    }

    /**
     * Saves a finished download inside the app's private internal storage (`filesDir/downloads/`)
     * and returns a FileProvider URI another app can open when the user taps the file.
     */
    fun publish(
        context: Context,
        source: File,
        fileName: String,
        @Suppress("UNUSED_PARAMETER") mimeType: String?,
        messageId: String = "",
    ): Uri? {
        val name = sanitizeDownloadFileName(fileName)
        val dir = if (messageId.isNotBlank()) {
            messageFolder(context, messageId)
        } else {
            File(context.filesDir, INTERNAL_DOWNLOADS_DIR)
        }
        if (!dir.exists() && !dir.mkdirs()) return null
        val target = if (messageId.isNotBlank()) File(dir, name) else uniqueTarget(dir, name)
        val tmp = File(dir, "$name.tmp")
        return runCatching {
            source.inputStream().use { input ->
                tmp.outputStream().use { output -> input.copyTo(output, BUFFER_SIZE) }
            }
            if (!tmp.renameTo(target)) {
                tmp.copyTo(target, overwrite = true)
                tmp.delete()
            }
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", target)
        }.onFailure {
            Log.w("AttachmentDownloader", "Could not publish $name for $messageId", it)
            runCatching { tmp.delete() }
        }.getOrNull()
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

    /** Evaluates the user's Auto-download files preference against the current network state. */
    fun shouldAutoDownload(context: Context, setting: String): Boolean = when (setting) {
        "Always" -> true
        "Never" -> false
        else -> { // "Wi-Fi only"
            val cm = context.getSystemService(ConnectivityManager::class.java) ?: return false
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
        }
    }
}
