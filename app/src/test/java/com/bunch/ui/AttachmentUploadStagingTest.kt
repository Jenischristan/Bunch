package com.bunch.ui

import android.app.Application
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.bunch.data.AttachmentStager
import com.bunch.data.ChatMessage
import com.bunch.data.MsgStatus
import com.bunch.fake.InMemoryWorkspaceAdapter
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.util.UUID

/** Large outgoing attachments are staged and streamed instead of held in heap as ByteArray. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class AttachmentUploadStagingTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val app: Application get() = ApplicationProvider.getApplicationContext()
    private lateinit var backend: InMemoryWorkspaceAdapter

    @Before
    fun setUp() {
        backend = InMemoryWorkspaceAdapter()
    }

    private fun signInAndOpenChat(): BunchViewModel = runBlocking {
        backend.createUser("+91 90000 00700", "password123", mapOf("username" to "stager_me", "first_name" to "Me"))
        val otherId = backend.createUser("+91 90000 00701", "password123", mapOf("username" to "stager_other", "first_name" to "Other"))
        backend.signIn("+91 90000 00700", "password123")
        val vm = BunchViewModel(app, backend)
        vm.finishSplash()
        mainDispatcherRule.dispatcher.scheduler.runCurrent()
        val chatId = backend.createDirectChat(otherId)
        backend.sendMessage(
            ChatMessage(id = UUID.randomUUID().toString(), isMe = true, text = "Hi", time = "10:00", status = MsgStatus.SENT),
            chatId,
        )
        vm.retryLoadChats()
        mainDispatcherRule.dispatcher.scheduler.runCurrent()
        vm.openChat(chatId)
        vm
    }

    @Test
    fun `attaching a file stages it on disk without keeping its bytes in memory`() {
        val vm = signInAndOpenChat()
        backend.offline = true // keep the queued send so the staged path is observable
        val payload = ByteArray(256 * 1024) { it.toByte() }
        val source = File(app.cacheDir, "outgoing-${UUID.randomUUID()}.bin")
        source.writeBytes(payload)
        try {
            vm.attachFileUri(Uri.fromFile(source))
            mainDispatcherRule.dispatcher.scheduler.runCurrent()

            val send = vm.workspace.pendingSends.single()
            assertNull("Attachment must not be loaded into a ByteArray", send.attachmentBytes)
            val stagedPath = send.attachmentFilePath
            assertNotNull(stagedPath)
            assertTrue(vm.remoteAttachmentPaths.containsValue(stagedPath!!))

            assertTrue(runBlocking { vm.pendingAttachmentStaging[send.message.id]?.await() == true })
            val staged = File(stagedPath)
            assertTrue(staged.isFile)
            assertArrayEquals(payload, staged.readBytes())
        } finally {
            source.delete()
        }
    }

    @Test
    fun `stager copies stream and removes partial output on failure`() {
        val source = File(app.cacheDir, "stage-input-${UUID.randomUUID()}.bin")
        val dest = File(app.cacheDir, "stage-output-${UUID.randomUUID()}.bin")
        val payload = ByteArray(128 * 1024) { (it % 251).toByte() }
        source.writeBytes(payload)
        try {
            assertTrue(AttachmentStager.stage(app, Uri.fromFile(source).toString(), dest))
            assertArrayEquals(payload, dest.readBytes())
            assertFalse(AttachmentStager.stage(app, "file:///nonexistent/path.bin", dest))
            assertFalse(dest.exists())
        } finally {
            source.delete()
            dest.delete()
        }
    }
}
