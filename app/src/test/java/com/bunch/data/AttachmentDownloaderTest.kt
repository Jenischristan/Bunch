package com.bunch.data

import androidx.test.core.app.ApplicationProvider
import com.bunch.fake.FileProviderCache
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AttachmentDownloaderTest {

    @Before
    fun setUp() {
        FileProviderCache.clear()
    }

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
    fun `publish saves traversal names inside app internal storage under a safe file name`() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val source = File.createTempFile("bunch-source-", ".txt")
        try {
            source.writeText("hello")
            val uri = AttachmentDownloader.publish(
                context = app,
                source = source,
                fileName = "../../../evil name.txt",
                mimeType = "text/plain",
                messageId = "msg-internal-1",
            )
            assertNotNull(uri)

            val saved = AttachmentDownloader.existingSavedFile(app, "msg-internal-1", "../../../evil name.txt")
            assertNotNull("Expected saved file in app internal storage", saved)
            assertEquals(uri.toString(), saved.toString())

            val downloadsRoot = File(app.filesDir, "downloads")
            val matching = downloadsRoot.walkTopDown().firstOrNull { it.isFile && it.name == "evil_name.txt" }
            assertNotNull("Sanitized file was not saved in internal downloads dir", matching)
            assertEquals("hello", matching?.readText())
        } finally {
            source.delete()
            File(app.filesDir, "downloads").deleteRecursively()
        }
    }
}
