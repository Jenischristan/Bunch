@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package com.bunch.ui

import kotlinx.coroutines.test.UnconfinedTestDispatcher
import android.app.Application
import android.os.Looper
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.bunch.BunchAppRoot
import com.bunch.data.BunchLocalStore
import com.bunch.data.MainTab
import com.bunch.fake.InMemoryWorkspaceAdapter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.util.concurrent.TimeUnit

/** The new-chat overlay: group creation, direct chat start and contact search. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NewChatUiBehaviorTest {

    @get:Rule
    val composeRule = createComposeRule(effectContext = UnconfinedTestDispatcher())

    private val app: Application get() = ApplicationProvider.getApplicationContext()
    private lateinit var backend: InMemoryWorkspaceAdapter
    private lateinit var vm: BunchViewModel

    @Before
    fun setUp() {
        BunchLocalStore(app).clearCachedWorkspace()
        backend = InMemoryWorkspaceAdapter()
    }

    private fun flush() {
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(2, TimeUnit.SECONDS)
        composeRule.waitForIdle()
    }

    private fun seedWorkspace() {
        kotlinx.coroutines.runBlocking {
            backend.createUser(
                "+91 90000 00300", "password123",
                mapOf("username" to "nx_me", "first_name" to "Nx", "full_name" to "Nx Me"),
            )
            val otherId = backend.createUser(
                "+91 90000 00301", "password123",
                mapOf("username" to "nx_other", "first_name" to "Other", "full_name" to "Other Person"),
            )
            val secondId = backend.createUser(
                "+91 90000 00302", "password123",
                mapOf("username" to "nx_second", "first_name" to "Second", "full_name" to "Second Person"),
            )
            backend.signIn("+91 90000 00300", "password123")
            // Empty chats keep the people directory populated without adding chat rows.
            backend.createDirectChat(otherId)
            backend.createDirectChat(secondId)
        }
        vm = BunchViewModel(app, backend)
        vm.finishSplash()
        flush()
        vm.retryLoadChats()
        flush()
    }

    private fun renderApp() {
        composeRule.setContent {
            val state = vm.state.collectAsState().value
            BunchAppRoot(
                state = state,
                vm = vm,
                onToggleThemeWithReveal = {},
                revealSnapshot = null,
                revealOrigin = Offset.Zero,
                onRevealFinished = {},
            )
        }
        flush()
    }

    private fun openNewChat() {
        renderApp()
        composeRule.onNodeWithTag("new_chat_fab").performClick()
        flush()
    }

    @Test
    fun `creating a group from the new chat overlay adds it to the groups tab`() {
        seedWorkspace()
        openNewChat()
        composeRule.onNodeWithText("New group").performClick()
        flush()

        composeRule.onNodeWithText("Other Person").performScrollTo().performClick()
        flush()
        composeRule.onNodeWithText("Second Person").performScrollTo().performClick()
        flush()
        assertEquals(setOf("Other Person", "Second Person"), vm.state.value.newChatSelectedPeople)

        composeRule.onNodeWithText("Next").performClick()
        flush()
        composeRule.onNodeWithTag("nx_group_name").performTextInput("Weekend Hikers")
        flush()
        composeRule.onNodeWithText("Create group").performScrollTo().performClick()
        flush()

        val group = vm.state.value.chats.firstOrNull { it.isGroup && it.name == "Weekend Hikers" }
        assertNotNull("Group chat was not created", group)
        assertTrue(group!!.members.any { it.name == "Other Person" })
        assertTrue(group.members.any { it.name == "Second Person" })

        vm.selectTab(MainTab.GROUPS)
        flush()
        composeRule.onNodeWithTag("chat_row_${group.id}").assertIsDisplayed()
    }

    @Test
    fun `tapping a person in the new chat list opens their chat`() {
        seedWorkspace()
        openNewChat()
        composeRule.onNodeWithText("Other Person").performScrollTo().performClick()
        flush()

        val chat = vm.state.value.activeChat
        assertNotNull("Expected a chat to open", chat)
        assertEquals("Other Person", chat!!.name)
    }

    @Test
    fun `searching the new chat list filters the people`() {
        seedWorkspace()
        openNewChat()
        composeRule.onNodeWithText("Other Person").assertExists()
        composeRule.onNodeWithText("Second Person").assertExists()

        composeRule.onNodeWithTag("nx_search_button").performClick()
        flush()
        composeRule.onNodeWithTag("nx_search_input").performTextInput("Second")
        flush()

        composeRule.onNodeWithText("Second Person").assertExists()
        composeRule.onNodeWithText("Other Person").assertDoesNotExist()
    }

    @Test
    fun `back from the new chat overlay returns to the chats list`() {
        seedWorkspace()
        openNewChat()
        composeRule.onNodeWithText("New group").assertExists()
        composeRule.onNodeWithTag("nx_back_button").performClick()
        flush()
        composeRule.onNodeWithTag("new_chat_fab").assertIsDisplayed()
        composeRule.onNodeWithText("New group").assertDoesNotExist()
    }
}
