package com.example.ui

import android.app.Application
import android.content.Intent
import android.os.Looper
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.ChatMessage
import com.example.data.MainTab
import com.example.data.MsgStatus
import com.example.fake.InMemoryWorkspaceAdapter
import com.example.ui.screens.ChatScreen
import com.example.ui.components.BunchBottomSheetOverlay
import com.example.ui.screens.MainShellScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.util.UUID
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ChatUiBehaviorTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val app: Application get() = ApplicationProvider.getApplicationContext()
    private lateinit var backend: InMemoryWorkspaceAdapter
    private lateinit var vm: BunchViewModel

    @Before
    fun setUp() {
        backend = InMemoryWorkspaceAdapter()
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
        assertEquals(uri, shareIntent.getParcelableExtra(Intent.EXTRA_STREAM))
        assertEquals("Other_User.txt", shareIntent.getStringExtra(Intent.EXTRA_SUBJECT))
        assertEquals(null, shareIntent.getStringExtra(Intent.EXTRA_TEXT))
    }
}
