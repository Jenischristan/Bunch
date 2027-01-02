@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package com.bunch.ui

import kotlinx.coroutines.test.UnconfinedTestDispatcher
import android.app.Application
import android.os.Looper
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import com.bunch.BunchAppRoot
import com.bunch.fake.InMemoryWorkspaceAdapter
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppLockUiBehaviorTest {
    @get:Rule
    val composeRule = createComposeRule(effectContext = UnconfinedTestDispatcher())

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

    @Test
    fun `app lock removes unlocked content from composition and semantics`() = kotlinx.coroutines.runBlocking {
        val phone = "+91 90000 00099"
        backend.createUser(phone, "password123", mapOf("username" to "locked_me", "first_name" to "Locked", "full_name" to "Locked Me"))
        backend.signIn(phone, "password123")
        vm = BunchViewModel(app, backend)
        vm.finishSplash()
        flush()

        vm.startAppLockFlow(AppLockMode.SETUP_CREATE)
        vm.submitAppLockPin("1234")
        vm.submitAppLockPin("1234")
        flush()
        assertTrue(vm.state.value.appLockEnabled)

        composeRule.setContent {
            val state by vm.state.collectAsState()
            BunchAppRoot(
                state = state,
                vm = vm,
                onToggleThemeWithReveal = {},
                revealSnapshot = null,
                revealOrigin = androidx.compose.ui.geometry.Offset.Zero,
                onRevealFinished = {},
            )
        }
        flush()
        composeRule.onNodeWithTag("app_lock_screen").assertDoesNotExist()
        composeRule.onNodeWithText("Chats").assertExists()

        vm.lockAppNow()
        flush()
        composeRule.onNodeWithTag("app_lock_screen").assertExists()
        composeRule.onNodeWithText("Chats").assertDoesNotExist()
    }
}
