package com.bunch.data

import androidx.core.net.toUri
import android.content.Context
import java.io.File

/**
 * Streams a locally picked attachment URI into a cache file so large outgoing files are
 * uploaded chunk by chunk instead of being loaded whole into heap memory.
 */
internal object AttachmentStager {
    private const val BUFFER_SIZE = 64 * 1024

    fun stage(context: Context, uriString: String, destination: File): Boolean = runCatching {
        val input = context.contentResolver.openInputStream(uriString.toUri())
            ?: error("Couldn't open the selected file")
        destination.parentFile?.mkdirs()
        input.use { source ->
            destination.outputStream().use { out ->
                val buffer = ByteArray(BUFFER_SIZE)
                while (true) {
                    val read = source.read(buffer)
                    if (read <= 0) break
                    out.write(buffer, 0, read)
                }
                out.flush()
            }
        }
        destination.length() > 0L
    }.getOrDefault(false).also { ok ->
        if (!ok) runCatching { destination.delete() }
    }
}
