package com.bunch.data

import android.provider.MediaStore
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AttachmentDownloaderTest {

    @Test
    fun `remote file names are stripped of paths and unsafe characters`() {
        assertEquals("passwd", AttachmentDownloader.sanitizeDownloadFileName("../../etc/passwd"))
        assertEquals("a_b.txt", AttachmentDownloader.sanitizeDownloadFileName("C:\\users\\a b.txt"))
        assertEquals("c.txt", AttachmentDownloader.sanitizeDownloadFileName("C:\\users\\a b/c.txt"))
        assertEquals("attachment", AttachmentDownloader.sanitizeDownloadFileName("..."))
        assertEquals("attachment", AttachmentDownloader.sanitizeDownloadFileName(""))
        assertEquals(120, AttachmentDownloader.sanitizeDownloadFileName("x".repeat(300)).length)
        assertTrue(AttachmentDownloader.sanitizeDownloadFileName("movie.mp4").endsWith(".mp4"))
    }

    @Test
    fun `publish saves traversal names under a safe display name`() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val source = File.createTempFile("bunch-source-", ".txt")
        try {
            source.writeText("hello")
            val uri = AttachmentDownloader.publish(app, source, "../../../evil name.txt", "text/plain")
            assertNotNull(uri)

            val cursor = app.contentResolver.query(
                MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                arrayOf(MediaStore.Downloads.DISPLAY_NAME, MediaStore.Downloads._ID),
                "${MediaStore.Downloads.DISPLAY_NAME} = ?",
                arrayOf("evil_name.txt"),
                null,
            )
            assertTrue("Sanitized file was not published", cursor?.use { it.moveToFirst() } == true)
            val content = app.contentResolver.openInputStream(uri!!)?.use { it.readBytes() }
            assertEquals("hello", content?.let { String(it) })
        } finally {
            source.delete()
        }
    }
}
