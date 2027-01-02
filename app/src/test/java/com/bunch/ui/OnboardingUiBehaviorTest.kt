@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package com.bunch.ui

import kotlinx.coroutines.test.UnconfinedTestDispatcher
import android.app.Application
import android.os.Looper
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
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
import com.bunch.data.OnboardingStep
import com.bunch.fake.InMemoryWorkspaceAdapter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.util.concurrent.TimeUnit

/** Drives the real onboarding screens through Compose, backed by the InMemory fake. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OnboardingUiBehaviorTest {

    @get:Rule
    val composeRule = createComposeRule(effectContext = UnconfinedTestDispatcher())

    private val app: Application get() = ApplicationProvider.getApplicationContext()
    private lateinit var backend: InMemoryWorkspaceAdapter
    private lateinit var vm: BunchViewModel

    @Before
    fun setUp() {
        BunchLocalStore(app).clearCachedWorkspace()
        backend = InMemoryWorkspaceAdapter()
        vm = BunchViewModel(app, backend)
        vm.finishSplash()
        flush()
    }

    private fun flush() {
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(2, TimeUnit.SECONDS)
        composeRule.waitForIdle()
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

    private fun typeTag(tag: String, text: String) {
        composeRule.onNodeWithTag(tag).performScrollTo().performTextInput(text)
        flush()
    }

    private fun primary() {
        composeRule.onNodeWithTag("onboarding_primary_btn").performClick()
        flush()
    }

    @Test
    fun `signing up walks every onboarding step and lands on an empty chats workspace`() {
        renderApp()
        assertEquals(OnboardingStep.WELCOME, vm.state.value.onboardingStep)
        assertTrue(vm.state.value.showOnboarding)

        primary() // Continue
        assertEquals(OnboardingStep.PHONE, vm.state.value.onboardingStep)

        typeTag("onboarding_phone_input", "9876543210")
        primary()
        assertEquals(OnboardingStep.ACCOUNT, vm.state.value.onboardingStep)

        typeTag("onboarding_first_name", "Ada")
        typeTag("onboarding_last_name", "Lovelace")
        typeTag("onboarding_username", "ada_ui")
        typeTag("onboarding_password", "password123")
        typeTag("onboarding_password_confirm", "password123")
        primary()
        assertEquals(OnboardingStep.PROFILE, vm.state.value.onboardingStep)

        // The date of birth picker is a platform dialog, so seed the value it would write.
        vm.updateOnboardingDraft(dob = "1995-04-02")
        flush()
        composeRule.onNodeWithTag("onboarding_terms_check").performScrollTo().performClick()
        flush()
        primary()
        assertEquals(OnboardingStep.CODE, vm.state.value.onboardingStep)
        assertTrue(vm.state.value.onboardingRecoveryCode.isNotBlank())

        primary() // I've saved it
        assertFalse(vm.state.value.showOnboarding)
        assertEquals(MainTab.CHATS, vm.state.value.currentTab)
        assertEquals("Ada Lovelace", vm.state.value.meName)
        assertEquals("ada_ui", vm.state.value.settings.uname)
        assertTrue(vm.state.value.chats.isEmpty())
        assertEquals(1, vm.state.value.devices.size)
        assertTrue(vm.state.value.devices.single().isCurrent)

        // The shell replaced onboarding: the bottom tabs are now on screen.
        composeRule.onNodeWithTag("bottom_tabs").assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_primary_btn").assertDoesNotExist()
    }

    @Test
    fun `an invalid phone number keeps the user on the phone step with an error`() {
        renderApp()
        primary() // Continue → phone
        typeTag("onboarding_phone_input", "12345")
        primary()

        assertEquals(OnboardingStep.PHONE, vm.state.value.onboardingStep)
        composeRule.onNodeWithText("Enter a valid phone number.").assertExists()
    }

    @Test
    fun `an existing account is asked for its password and signs in`() {
        kotlinx.coroutines.runBlocking {
            backend.createUser(
                "+91 98765 00001",
                "password123",
                mapOf("username" to "existing_ui", "first_name" to "Exist", "last_name" to "Ing", "full_name" to "Exist Ing"),
            )
        }
        renderApp()
        primary() // Continue → phone
        typeTag("onboarding_phone_input", "9876500001")
        primary()

        assertEquals(OnboardingStep.LOGIN, vm.state.value.onboardingStep)
        typeTag("onboarding_login_password", "password123")
        primary()

        assertFalse(vm.state.value.showOnboarding)
        assertEquals("Exist Ing", vm.state.value.meName)
        assertEquals(MainTab.CHATS, vm.state.value.currentTab)
    }

    @Test
    fun `a wrong password on the login step shows an error and stays put`() {
        kotlinx.coroutines.runBlocking {
            backend.createUser(
                "+91 98765 00002",
                "password123",
                mapOf("username" to "wrong_pw", "first_name" to "Wrong", "last_name" to "Pass", "full_name" to "Wrong Pass"),
            )
        }
        renderApp()
        primary()
        typeTag("onboarding_phone_input", "9876500002")
        primary()
        assertEquals(OnboardingStep.LOGIN, vm.state.value.onboardingStep)

        typeTag("onboarding_login_password", "nottherightone")
        primary()

        assertEquals(OnboardingStep.LOGIN, vm.state.value.onboardingStep)
        assertTrue(vm.state.value.showOnboarding)
        assertTrue(vm.state.value.onboardingError.isNotBlank())
    }

    @Test
    fun `a taken username is reported on the account step`() {
        kotlinx.coroutines.runBlocking {
            backend.createUser(
                "+91 98765 00003",
                "password123",
                mapOf("username" to "taken_name", "first_name" to "Taken", "last_name" to "Name", "full_name" to "Taken Name"),
            )
        }
        renderApp()
        primary()
        typeTag("onboarding_phone_input", "9876500005")
        primary()
        assertEquals(OnboardingStep.ACCOUNT, vm.state.value.onboardingStep)

        typeTag("onboarding_first_name", "New")
        typeTag("onboarding_last_name", "Person")
        typeTag("onboarding_username", "taken_name")
        typeTag("onboarding_password", "password123")
        typeTag("onboarding_password_confirm", "password123")
        primary()

        assertEquals(OnboardingStep.ACCOUNT, vm.state.value.onboardingStep)
        composeRule.onNodeWithText("That username is taken.").assertExists()
    }

    @Test
    fun `mismatched passwords stay on the account step`() {
        renderApp()
        primary()
        typeTag("onboarding_phone_input", "9876500004")
        primary()
        typeTag("onboarding_first_name", "Ada")
        typeTag("onboarding_last_name", "Mismatch")
        typeTag("onboarding_username", "mismatch_ui")
        typeTag("onboarding_password", "password123")
        typeTag("onboarding_password_confirm", "password124")
        primary()

        assertEquals(OnboardingStep.ACCOUNT, vm.state.value.onboardingStep)
        composeRule.onNodeWithText("The passwords don’t match.").assertExists()
    }
}
