@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package com.bunch.ui

import kotlinx.coroutines.test.UnconfinedTestDispatcher
import android.app.Application
import android.os.Looper
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.bunch.data.BunchLocalStore
import com.bunch.data.ChatMessage
import com.bunch.data.MsgStatus
import com.bunch.fake.InMemoryWorkspaceAdapter
import com.bunch.ui.components.BunchBottomSheetOverlay
import com.bunch.ui.screens.ChatScreen
import org.junit.Assert.assertEquals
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

/** Composer sending and in-chat search, rendered through the real ChatScreen. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ChatComposerUiBehaviorTest {

    @get:Rule
    val composeRule = createComposeRule(effectContext = UnconfinedTestDispatcher())

    private val app: Application get() = ApplicationProvider.getApplicationContext()
    private lateinit var backend: InMemoryWorkspaceAdapter
    private lateinit var vm: BunchViewModel
    private lateinit var chatId: String

    @Before
    fun setUp() {
        BunchLocalStore(app).clearCachedWorkspace()
        backend = InMemoryWorkspaceAdapter()
    }

    private fun flush() {
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(2, TimeUnit.SECONDS)
        composeRule.waitForIdle()
    }

    private fun seedChat() {
        kotlinx.coroutines.runBlocking {
            backend.createUser(
                "+91 90000 00110", "password123",
                mapOf("username" to "composer_me", "first_name" to "Me", "full_name" to "Composer Me"),
            )
            val otherId = backend.createUser(
                "+91 90000 00111", "password123",
                mapOf("username" to "composer_other", "first_name" to "Other", "full_name" to "Other Person"),
            )
            backend.signIn("+91 90000 00110", "password123")
            chatId = backend.createDirectChat(otherId)
            backend.sendMessage(
                ChatMessage(
                    id = UUID.randomUUID().toString(), isMe = true, text = "First line",
                    time = "10:00", status = MsgStatus.SENT,
                ),
                chatId,
            )
            backend.sendMessage(
                ChatMessage(
                    id = UUID.randomUUID().toString(), isMe = false, sender = "Other Person",
                    text = "Second line", time = "10:01", status = MsgStatus.SENT,
                ),
                chatId,
            )
        }
        vm = BunchViewModel(app, backend)
        vm.finishSplash()
        flush()
        vm.retryLoadChats()
        flush()
        vm.openChat(chatId)
        flush()
    }

    private fun renderChat() {
        composeRule.setContent {
            val state = vm.state.collectAsState().value
            ChatScreen(chat = state.activeChat!!, state = state, vm = vm)
            BunchBottomSheetOverlay(state.dialog, onDismiss = vm::dismissDialog, onErrorToast = vm::showToast)
        }
        flush()
    }

    @Test
    fun `typing in the composer and tapping send adds the message for the backend`() {
        seedChat()
        renderChat()

        composeRule.onNodeWithTag("chat_composer_input").performTextInput("Hello from the UI")
        flush()
        composeRule.onNodeWithTag("chat_send_button").performClick()
        flush()

        val history = vm.state.value.activeChat!!.history!!
        assertEquals("Hello from the UI", history.last().text)
        assertTrue(history.last().isMe)
        composeRule.onNodeWithText("Hello from the UI").assertIsDisplayed()
        val stored = kotlinx.coroutines.runBlocking { backend.messageCount() }
        assertTrue(stored >= 3)
        // The composer is cleared, so its placeholder is visible again.
        composeRule.onNodeWithText("Message").assertExists()
    }

    @Test
    fun `a blank composer does not send anything`() {
        seedChat()
        val before = vm.state.value.activeChat!!.history!!.size
        renderChat()

        composeRule.onNodeWithTag("chat_composer_input").performTextInput("   ")
        flush()
        composeRule.onNodeWithTag("chat_send_button").performClick()
        flush()

        assertEquals(before, vm.state.value.activeChat!!.history!!.size)
    }

    @Test
    fun `searching in the chat filters the transcript to matching messages`() {
        seedChat()
        renderChat()
        composeRule.onNodeWithText("First line").assertIsDisplayed()
        composeRule.onNodeWithText("Second line").assertIsDisplayed()

        composeRule.onNodeWithTag("chat_search_button").performClick()
        flush()
        composeRule.onNodeWithTag("chat_search_input").performTextInput("Second")
        flush()

        composeRule.onNodeWithText("Second line").assertIsDisplayed()
        composeRule.onNodeWithText("First line").assertDoesNotExist()
    }

    @Test
    fun `closing search restores the whole transcript`() {
        seedChat()
        renderChat()
        composeRule.onNodeWithTag("chat_search_button").performClick()
        flush()
        composeRule.onNodeWithTag("chat_search_input").performTextInput("Second")
        flush()
        composeRule.onNodeWithText("First line").assertDoesNotExist()

        composeRule.onNodeWithContentDescription("Close search").performClick()
        flush()

        composeRule.onNodeWithText("First line").assertIsDisplayed()
        composeRule.onNodeWithText("Second line").assertIsDisplayed()
    }

    @Test
    fun `search with no matches hides every message`() {
        seedChat()
        renderChat()
        composeRule.onNodeWithTag("chat_search_button").performClick()
        flush()
        composeRule.onNodeWithTag("chat_search_input").performTextInput("zzz-no-such-text")
        flush()

        composeRule.onNodeWithText("First line").assertDoesNotExist()
        composeRule.onNodeWithText("Second line").assertDoesNotExist()
    }
}
