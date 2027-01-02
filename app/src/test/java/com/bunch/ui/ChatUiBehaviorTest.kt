@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package com.bunch.ui

import kotlinx.coroutines.test.UnconfinedTestDispatcher
import android.app.Application
import android.content.Intent
import android.net.Uri
import android.os.Looper
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.core.content.IntentCompat
import androidx.test.core.app.ApplicationProvider
import com.bunch.data.ChatMessage
import com.bunch.data.FileAttachment
import com.bunch.data.MainTab
import com.bunch.data.MsgStatus
import com.bunch.fake.FileProviderCache
import com.bunch.fake.InMemoryWorkspaceAdapter
import com.bunch.ui.screens.ChatScreen
import com.bunch.ui.components.BunchBottomSheetOverlay
import com.bunch.ui.screens.MainShellScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ChatUiBehaviorTest {

    @get:Rule
    val composeRule = createComposeRule(effectContext = UnconfinedTestDispatcher())

    private val app: Application get() = ApplicationProvider.getApplicationContext()
    private lateinit var backend: InMemoryWorkspaceAdapter
    private lateinit var vm: BunchViewModel

    @Before
    fun setUp() {
        backend = InMemoryWorkspaceAdapter()
        FileProviderCache.clear()
    }

    private fun flush() {
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(2, TimeUnit.SECONDS)
        composeRule.waitForIdle()
    }

    private fun seedWorkspace() = kotlinx.coroutines.runBlocking {
        val mePhone = "+91 90000 00030"
        val otherPhone = "+91 90000 00031"
        backend.createUser(mePhone, "password123", mapOf("username" to "me_ui", "first_name" to "Me", "full_name" to "Me"))
        val otherId = backend.createUser(
            otherPhone, "password123",
            mapOf("username" to "other_ui", "first_name" to "Other", "full_name" to "Other User"),
        )
        backend.signIn(mePhone, "password123")
        vm = BunchViewModel(app, backend)
        vm.finishSplash()
        flush()

        val directWithMessage = backend.createDirectChat(otherId)
        backend.sendMessage(
            ChatMessage(id = UUID.randomUUID().toString(), isMe = true, text = "Hello there", time = "10:00", status = MsgStatus.SENT),
            directWithMessage,
        )
        val groupWithMessage = backend.createGroupChat(UUID.randomUUID().toString(), "Hikers", listOf(otherId))
        backend.sendMessage(
            ChatMessage(id = UUID.randomUUID().toString(), isMe = true, text = "Trail at 6", time = "10:05", status = MsgStatus.SENT),
            groupWithMessage,
        )
        val thirdId = backend.createUser(
            "+91 90000 00032", "password123",
            mapOf("username" to "third_ui", "first_name" to "Third", "full_name" to "Third User"),
        )
        backend.createDirectChat(thirdId) // empty chat: must not appear in list
        backend.createGroupChat(UUID.randomUUID().toString(), "Empty Group", listOf(thirdId)) // empty group

        vm.retryLoadChats()
        flush()
    }

    @Test
    fun `chats tab shows only direct chats with messages and groups tab only groups with messages`() {
        seedWorkspace()
        val direct = vm.state.value.chats.first { !it.isGroup && it.lastMessage == "Hello there" }
        val group = vm.state.value.chats.first { it.isGroup && it.name == "Hikers" }
        val emptyChat = vm.state.value.chats.first { !it.isGroup && it.history.isNullOrEmpty() }
        assertEquals(4, vm.state.value.chats.size)

        composeRule.setContent {
            val state = vm.state.collectAsState().value
            MainShellScreen(state = state, vm = vm, onToggleThemeWithReveal = {})
            BunchBottomSheetOverlay(state.dialog, onDismiss = vm::dismissDialog, onErrorToast = vm::showToast)
        }
        flush()
        composeRule.onNodeWithTag("chat_row_${direct.id}").assertIsDisplayed()
        composeRule.onNodeWithTag("chat_row_${group.id}").assertDoesNotExist()
        composeRule.onNodeWithTag("chat_row_${emptyChat.id}").assertDoesNotExist()

        vm.selectTab(MainTab.GROUPS)
        flush()
        composeRule.onNodeWithTag("chat_row_${group.id}").assertIsDisplayed()
        composeRule.onNodeWithTag("chat_row_${direct.id}").assertDoesNotExist()
    }

    @Test
    fun `deleting a chat row via confirmation hides chat on backend`() {
        seedWorkspace()
        val direct = vm.state.value.chats.first { !it.isGroup && it.lastMessage == "Hello there" }
        composeRule.setContent {
            val state = vm.state.collectAsState().value
            MainShellScreen(state = state, vm = vm, onToggleThemeWithReveal = {})
            BunchBottomSheetOverlay(state.dialog, onDismiss = vm::dismissDialog, onErrorToast = vm::showToast)
        }
        flush()
        composeRule.onNodeWithTag("chat_row_${direct.id}").performTouchInput { longClick() }
        composeRule.onNodeWithTag("sel_delete").performClick()
        composeRule.onNodeWithText("Delete chat").performClick()
        flush()

        assertTrue(vm.state.value.chats.firstOrNull { it.id == direct.id }?.history.orEmpty().isEmpty())
        assertTrue(backend.chatMembers(direct.id).first { it.user_id == backend.currentUserId() }.is_hidden)
    }

    @Test
    fun `deleting a message via confirmation removes it from backend`() {
        seedWorkspace()
        val direct = vm.state.value.chats.first { !it.isGroup && it.lastMessage == "Hello there" }
        vm.openChat(direct.id)
        vm.selectMessage(0)
        composeRule.setContent {
            val state = vm.state.collectAsState().value
            ChatScreen(chat = state.activeChat!!, state = state, vm = vm)
            BunchBottomSheetOverlay(state.dialog, onDismiss = vm::dismissDialog, onErrorToast = vm::showToast)
        }
        flush()
        composeRule.onNodeWithTag("msg_delete_btn").performClick()
        composeRule.onNodeWithText("Delete for everyone").performClick()
        flush()

        assertEquals(listOf("This message was deleted"), vm.state.value.activeChat?.history?.map { it.text })
        assertTrue(vm.state.value.activeChat?.history?.single()?.isDeleted == true)
        assertEquals(5, backend.messageCount()) // group message + four membership notices remain
        assertEquals(listOf("This message was deleted"), vm.state.value.chats.firstOrNull { it.id == direct.id }?.history?.map { it.text })
    }

    @Test
    fun `other users messages only allow delete for me and show deleted placeholder`() {
        seedWorkspace()
        val direct = vm.state.value.chats.first { !it.isGroup && it.lastMessage == "Hello there" }
        kotlinx.coroutines.runBlocking {
            backend.sendMessage(
                ChatMessage(id = UUID.randomUUID().toString(), isMe = false, sender = "Other User", text = "From other", time = "10:10", status = MsgStatus.SENT),
                direct.id,
            )
        }
        vm.retryLoadChats()
        flush()
        vm.openChat(direct.id)
        val otherIdx = vm.state.value.activeChat!!.history!!.indexOfFirst { it.text == "From other" }
        assertTrue(otherIdx >= 0)
        assertFalse(vm.state.value.activeChat!!.history!![otherIdx].isMe)

        composeRule.setContent {
            val state = vm.state.collectAsState().value
            ChatScreen(chat = state.activeChat!!, state = state, vm = vm)
            BunchBottomSheetOverlay(state.dialog, onDismiss = vm::dismissDialog, onErrorToast = vm::showToast)
        }
        flush()
        vm.selectMessage(otherIdx)
        flush()
        composeRule.onNodeWithTag("msg_delete_btn").performClick()
        flush()
        composeRule.onNodeWithText("Delete for everyone").assertDoesNotExist()
        composeRule.onNodeWithText("Delete for me").performClick()
        flush()

        assertEquals("This message was deleted", vm.state.value.activeChat!!.history!![otherIdx].text)
        assertTrue(vm.state.value.activeChat!!.history!![otherIdx].isDeleted)
        composeRule.onNodeWithText("This message was deleted").assertIsDisplayed()
    }

    @Test
    fun `tapping chat background clears selected message`() {
        seedWorkspace()
        val direct = vm.state.value.chats.first { !it.isGroup && it.lastMessage == "Hello there" }
        vm.openChat(direct.id)
        vm.selectMessage(0)
        composeRule.setContent {
            val state = vm.state.collectAsState().value
            ChatScreen(chat = state.activeChat!!, state = state, vm = vm)
            BunchBottomSheetOverlay(state.dialog, onDismiss = vm::dismissDialog, onErrorToast = vm::showToast)
        }
        flush()
        composeRule.onNodeWithTag("chat_background").performClick()
        flush()
        assertEquals(null, vm.state.value.selectedMessageIndex)
    }

    @Test
    fun `backup chat exports a text file uri instead of clipboard text`() {
        seedWorkspace()
        val direct = vm.state.value.chats.first { !it.isGroup && it.lastMessage == "Hello there" }
        assertEquals("Hello there", vm.buildChatExportText(listOf(direct)).substringAfter(": "))

        vm.exportChats(listOf(direct))
        flush()
        assertTrue(vm.state.value.toastMessage.orEmpty().startsWith("Saved "))
        val uri = vm.exportFileUri("Other_User.txt", vm.buildChatExportText(listOf(direct)))
        assertNotNull("Expected a content URI for the exported file", uri)
        val exported = app.contentResolver.openInputStream(uri!!)?.bufferedReader()?.use { it.readText() }.orEmpty()
        assertTrue(exported.contains("[Today"))
        assertTrue(exported.contains("Me: Hello there"))
        val shareIntent = vm.buildExportShareIntent(app, "Other_User.txt", uri)
        assertEquals(Intent.ACTION_SEND, shareIntent.action)
        assertEquals(uri, IntentCompat.getParcelableExtra(shareIntent, Intent.EXTRA_STREAM, Uri::class.java))
        assertEquals("Other_User.txt", shareIntent.getStringExtra(Intent.EXTRA_SUBJECT))
        assertEquals(null, shareIntent.getStringExtra(Intent.EXTRA_TEXT))
    }

    @Test
    fun `offline chats keep one persistent banner and repeated retries do not restart the toast`() {
        seedWorkspace()
        backend.offline = true

        vm.retryLoadChats()
        flush()
        val firstToast = vm.toastJob
        assertEquals("Offline — showing saved chats", vm.state.value.toastMessage)
        assertTrue(vm.state.value.backendError.orEmpty().startsWith("Can’t reach the backend"))

        composeRule.setContent {
            val state = vm.state.collectAsState().value
            MainShellScreen(state = state, vm = vm, onToggleThemeWithReveal = {})
        }
        flush()

        // The banner stays visible after the toast and offers a manual retry.
        composeRule.onNodeWithText("Retry").assertIsDisplayed()

        vm.retryLoadChats()
        composeRule.waitForIdle()
        assertSame("An already-visible offline toast must not be restarted", firstToast, vm.toastJob)
        composeRule.onNodeWithText("Retry").assertIsDisplayed()
    }

    @Test
    fun `attachment download waits for every byte and publishes the real file`() {
        val payload = ByteArray(128 * 1024) { index -> (index % 251).toByte() }
        val firstHalfSent = CountDownLatch(1)
        val releaseSecondHalf = CountDownLatch(1)
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val fileName = "transfer-${UUID.randomUUID()}.bin"
        server.createContext("/storage/v1/object/sign/chat-attachments/$fileName") { exchange ->
            exchange.responseHeaders.add("Content-Type", "application/octet-stream")
            exchange.sendResponseHeaders(200, payload.size.toLong())
            exchange.responseBody.use { output ->
                output.write(payload, 0, payload.size / 2)
                output.flush()
                firstHalfSent.countDown()
                releaseSecondHalf.await(30, TimeUnit.SECONDS)
                output.write(payload, payload.size / 2, payload.size - payload.size / 2)
            }
            exchange.close()
        }
        server.start()

        try {
            seedWorkspace()
            val direct = vm.state.value.chats.first { !it.isGroup && it.lastMessage == "Hello there" }
            val messageId = UUID.randomUUID().toString()
            kotlinx.coroutines.runBlocking {
                backend.sendMessage(
                    ChatMessage(
                        id = messageId,
                        isMe = false,
                        sender = "Other User",
                        text = fileName,
                        time = "10:10",
                        status = MsgStatus.DELIVERED,
                        file = FileAttachment(
                            size = "128 KB",
                            uriString = "http://127.0.0.1:${server.address.port}/storage/v1/object/sign/chat-attachments/$fileName",
                            fileName = fileName,
                            mimeType = "application/octet-stream",
                        ),
                    ),
                    direct.id,
                )
            }
            vm.retryLoadChats()
            flush()
            vm.openChat(direct.id)
            composeRule.setContent {
                val state = vm.state.collectAsState().value
                ChatScreen(chat = state.activeChat!!, state = state, vm = vm)
            }
            flush()

            composeRule.onNodeWithContentDescription("Download attachment").performClick()
            assertTrue("The device never requested the attachment", firstHalfSent.await(15, TimeUnit.SECONDS))
            composeRule.waitUntil(10_000) {
                composeRule.onAllNodesWithText("Downloading… 50%").fetchSemanticsNodes().isNotEmpty()
            }

            // Time passing is not download progress: the second half is still blocked on the server.
            Shadows.shadowOf(Looper.getMainLooper()).idleFor(2, TimeUnit.SECONDS)
            assertFalse(vm.state.value.toastMessage.orEmpty().startsWith("Saved "))

            releaseSecondHalf.countDown()
            // The download is only done once every byte has arrived; the saved URI is the
            // durable signal (the toast clears itself after a couple of seconds). Poll on
            // wall-clock time so a loaded machine cannot race the socket read.
            val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(45)
            while (vm.downloads.value[messageId]?.savedUri == null &&
                vm.downloads.value[messageId]?.failed != true &&
                System.nanoTime() < deadline
            ) {
                Thread.sleep(25)
            }
            val download = vm.downloads.value[messageId]
            assertNotNull("The attachment was not saved on this device: $download", download?.savedUri)

            val toastDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5)
            while (vm.state.value.toastMessage != "Saved $fileName" && System.nanoTime() < toastDeadline) {
                Thread.sleep(25)
            }
            assertEquals("Saved $fileName", vm.state.value.toastMessage)

            val downloaded = app.contentResolver.openInputStream(Uri.parse(download!!.savedUri!!))?.use { it.readBytes() }
            assertArrayEquals(payload, downloaded)
        } finally {
            releaseSecondHalf.countDown()
            server.stop(0)
        }
    }
}
