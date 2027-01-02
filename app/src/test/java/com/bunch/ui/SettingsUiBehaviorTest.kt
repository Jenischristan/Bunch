@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package com.bunch.ui

import kotlinx.coroutines.test.UnconfinedTestDispatcher
import android.app.Application
import android.os.Looper
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.bunch.BunchAppRoot
import com.bunch.data.BunchLocalStore
import com.bunch.data.ChatMessage
import com.bunch.data.MainTab
import com.bunch.data.MsgStatus
import com.bunch.fake.InMemoryWorkspaceAdapter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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

/** Settings navigation, privacy changes, blocking and logout through the real screens. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SettingsUiBehaviorTest {

    @get:Rule
    val composeRule = createComposeRule(effectContext = UnconfinedTestDispatcher())

    private val app: Application get() = ApplicationProvider.getApplicationContext()
    private lateinit var backend: InMemoryWorkspaceAdapter
    private lateinit var vm: BunchViewModel
    private var themeToggleRequests = 0
    private lateinit var otherId: String
    private lateinit var chatId: String

    @Before
    fun setUp() {
        BunchLocalStore(app).clearCachedWorkspace()
        backend = InMemoryWorkspaceAdapter()
        themeToggleRequests = 0
    }

    private fun flush() {
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(2, TimeUnit.SECONDS)
        composeRule.waitForIdle()
    }

    private fun seedWorkspace() {
        kotlinx.coroutines.runBlocking {
            backend.createUser(
                "+91 90000 00200", "password123",
                mapOf("username" to "set_me", "first_name" to "Set", "full_name" to "Set Me"),
            )
            otherId = backend.createUser(
                "+91 90000 00201", "password123",
                mapOf("username" to "set_other", "first_name" to "Other", "full_name" to "Other Person"),
            )
            backend.signIn("+91 90000 00200", "password123")
            chatId = backend.createDirectChat(otherId)
            backend.sendMessage(
                ChatMessage(
                    id = UUID.randomUUID().toString(), isMe = true, text = "Hey there",
                    time = "10:00", status = MsgStatus.SENT,
                ),
                chatId,
            )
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
                onToggleThemeWithReveal = { themeToggleRequests++ },
                revealSnapshot = null,
                revealOrigin = Offset.Zero,
                onRevealFinished = {},
            )
        }
        flush()
    }

    private fun openSettings() {
        renderApp()
        vm.selectTab(MainTab.SETTINGS)
        flush()
    }

    private fun openPrivacy() {
        openSettings()
        composeRule.onNodeWithTag("settings_item_privacy").performClick()
        flush()
    }

    @Test
    fun `settings tab lists the sections and opens a sub screen`() {
        seedWorkspace()
        openSettings()
        composeRule.onNodeWithTag("settings_home_list", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("settings_item_privacy").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_item_appearance").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_item_devices").assertIsDisplayed()

        composeRule.onNodeWithTag("settings_item_privacy").performClick()
        flush()
        composeRule.onNodeWithText("Profile photo").assertExists()
        composeRule.onNodeWithTag("settings_sub_back").performClick()
        flush()
        composeRule.onNodeWithTag("settings_home_list", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `changing profile photo privacy in the sheet updates the account`() {
        seedWorkspace()
        openPrivacy()
        composeRule.onNodeWithText("Profile photo").performScrollTo().performClick()
        flush()
        composeRule.onNodeWithText("Nobody").performClick()
        flush()

        assertEquals("Nobody", vm.state.value.settings.photoPrivacy)
        assertEquals("Nobody", backend.settingSnapshot().photo_privacy)
        assertEquals("Nobody", kotlinx.coroutines.runBlocking { backend.loadWorkspace().settings.photoPrivacy })
    }

    @Test
    fun `blocking a contact from the privacy picker blocks their chat`() {
        seedWorkspace()
        openPrivacy()
        composeRule.onNodeWithText("Blocked accounts").performScrollTo().performClick()
        flush()
        composeRule.onNodeWithText("No blocked accounts").assertExists()

        composeRule.onNodeWithContentDescription("Block contacts").performClick()
        flush()
        composeRule.onNodeWithText("Other Person").performScrollTo().performClick()
        flush()
        composeRule.onNodeWithText("Block selected (1)").performScrollTo().performClick()
        flush()
        composeRule.onNodeWithText("Block").performClick()
        flush()

        assertTrue("Other Person" in vm.state.value.blockedNames)
        assertTrue(vm.state.value.chats.first { it.id == chatId }.isBlocked)
        val stored = kotlinx.coroutines.runBlocking { backend.loadWorkspace().blockedNames }
        assertTrue("Other Person" in stored)
    }

    @Test
    fun `logging out returns to onboarding and clears the workspace`() {
        seedWorkspace()
        openSettings()
        composeRule.onNodeWithTag("settings_item_account").performClick()
        flush()
        composeRule.onNodeWithText("Log out").performScrollTo().performClick()
        flush()
        composeRule.onNodeWithText("Log out of Bunch?").assertExists()
        val logoutNodes = composeRule.onAllNodesWithText("Log out")
        logoutNodes[logoutNodes.fetchSemanticsNodes().size - 1].performClick()
        flush()

        assertTrue(vm.state.value.showOnboarding)
        assertTrue(vm.state.value.chats.isEmpty())
        assertEquals("", vm.state.value.meName)
        assertNull(backend.currentUserId())
        assertNull(kotlinx.coroutines.runBlocking { backend.awaitSession() })
    }

    @Test
    fun `the theme toggle button asks the host to switch the theme`() {
        seedWorkspace()
        renderApp()
        themeToggleRequests = 0
        composeRule.onNodeWithTag("theme_toggle_button").performClick()
        flush()
        assertEquals(1, themeToggleRequests)
    }

    @Test
    fun `turning read receipts off in privacy is persisted`() {
        seedWorkspace()
        openPrivacy()
        assertTrue(vm.state.value.settings.receipts)
        composeRule.onNodeWithText("Read receipts").performScrollTo().performClick()
        flush()
        assertFalse(vm.state.value.settings.receipts)
        assertFalse(backend.settingSnapshot().receipts)
    }
}
