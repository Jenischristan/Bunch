@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package com.bunch.ui

import kotlinx.coroutines.test.UnconfinedTestDispatcher
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.test.core.app.ApplicationProvider
import com.bunch.fake.InMemoryWorkspaceAdapter
import com.bunch.ui.screens.SettingsSubScreen
import com.bunch.ui.theme.AppColorScheme
import com.bunch.ui.theme.BunchLagoonTheme
import com.bunch.ui.theme.BunchTheme
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ColorSchemeUiBehaviorTest {

    @get:Rule
    val composeRule = createComposeRule(effectContext = UnconfinedTestDispatcher())

    private val app get() = ApplicationProvider.getApplicationContext<android.app.Application>()
    private lateinit var backend: InMemoryWorkspaceAdapter
    private lateinit var vm: BunchViewModel
    private var resolvedScheme: AppColorScheme? = null

    @Before
    fun setUp() {
        app.getSharedPreferences("bunch_lagoon_prefs", android.content.Context.MODE_PRIVATE)
            .edit().clear().commit()
        backend = InMemoryWorkspaceAdapter()
        vm = BunchViewModel(app, backend)
    }

    private fun render(screenKey: String = "colors") {
        composeRule.setContent {
            val state = vm.state.collectAsState().value
            BunchLagoonTheme(darkTheme = false, colorSchemeName = state.settings.colorScheme) {
                resolvedScheme = BunchTheme.colors.scheme
                SettingsSubScreen(screenKey = screenKey, state = state, vm = vm)
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `scrolling color scheme list does not select a theme`() {
        val before = vm.state.value.settings.colorScheme
        render()

        composeRule.onNodeWithText("Crimson").performTouchInput {
            swipeUp(startY = bottom - 1f, endY = top - 200f)
        }
        composeRule.waitForIdle()

        assertEquals(before, vm.state.value.settings.colorScheme)
    }

    @Test
    fun `small drag on a scheme row does not select a theme`() {
        val before = vm.state.value.settings.colorScheme
        render()

        repeat(6) { index ->
            composeRule.onNodeWithTag("color_scheme_row_Emerald").performTouchInput {
                down(center)
                moveBy(Offset(0f, -(6f + index)))
                up()
            }
            composeRule.waitForIdle()
            assertEquals(before, vm.state.value.settings.colorScheme)
        }
    }

    @Test
    fun `rapid scheme taps leave exactly one selected scheme and matching theme colors`() {
        render()

        composeRule.onNodeWithTag("color_scheme_row_Crimson").performClick()
        composeRule.onNodeWithTag("color_scheme_row_Violet").performClick()
        composeRule.onNodeWithTag("color_scheme_row_Amber").performClick()
        composeRule.waitForIdle()

        assertEquals("Amber", vm.state.value.settings.colorScheme)
        assertEquals(AppColorScheme.AMBER, resolvedScheme)
        assertEquals(1, composeRule.onAllNodesWithContentDescription("Selected").fetchSemanticsNodes().size)
        composeRule.onNodeWithTag("color_scheme_row_Amber").assertIsSelected()
        composeRule.onNodeWithTag("color_scheme_row_Crimson").assertIsNotSelected()
        composeRule.onNodeWithTag("color_scheme_row_Violet").assertIsNotSelected()
    }

    @Test
    fun `quick colors show theme presets and replace generic slots with newly applied schemes`() {
        render("appearance")

        AppColorScheme.DEFAULT_QUICK_SCHEMES.forEach { scheme ->
            composeRule.onNodeWithTag("quick_color_${scheme.label}").assertIsDisplayed()
        }
        composeRule.onNodeWithTag("quick_color_Lagoon").assertIsSelected()

        vm.applyColorScheme("Rose")
        composeRule.waitForIdle()

        assertEquals(
            listOf("Lagoon", "Crimson", "Amber", "Emerald", "Violet", "Rose"),
            vm.state.value.recentColorSchemes,
        )
        composeRule.onNodeWithTag("quick_color_Rose").assertIsDisplayed()
        composeRule.onNodeWithTag("quick_color_Coral").assertDoesNotExist()
    }

    @Test
    fun `tapping a quick color never reorders quick colors`() {
        render("appearance")
        vm.applyColorScheme("Rose")
        composeRule.waitForIdle()

        val before = vm.state.value.recentColorSchemes
        assertEquals("Crimson", before[1])

        repeat(3) {
            composeRule.onNodeWithTag("quick_color_Crimson").performClick()
            composeRule.waitForIdle()
            assertEquals(before, vm.state.value.recentColorSchemes)
            assertEquals("Crimson", vm.state.value.settings.colorScheme)
            assertEquals(1, composeRule.onAllNodesWithContentDescription("Selected", substring = true).fetchSemanticsNodes().size)
            composeRule.onNodeWithTag("quick_color_Crimson").assertIsSelected()
        }
    }

    @Test
    fun `rapid applications keep canonical state and quick colors consistent`() {
        render("appearance")

        listOf("crimson", "Not a scheme", "Violet", "Amber", "Crimson").forEach(vm::applyColorScheme)
        composeRule.waitForIdle()

        assertEquals("Crimson", vm.state.value.settings.colorScheme)
        assertEquals(
            AppColorScheme.DEFAULT_QUICK_SCHEMES.map { it.label },
            vm.state.value.recentColorSchemes,
        )
        assertEquals(1, composeRule.onAllNodesWithContentDescription("Selected", substring = true).fetchSemanticsNodes().size)
        composeRule.onNodeWithTag("quick_color_Crimson").assertIsSelected()
    }

    @Test
    fun `quick colors replace all generic presets once six new schemes are applied`() {
        render("appearance")

        listOf("Rose", "Slate", "Plum", "Indigo", "Moss", "Teal").forEach(vm::applyColorScheme)
        composeRule.waitForIdle()

        assertEquals(
            listOf("Teal", "Moss", "Indigo", "Plum", "Slate", "Rose"),
            vm.state.value.recentColorSchemes,
        )
        composeRule.onNodeWithTag("quick_color_Lagoon").assertDoesNotExist()
        composeRule.onNodeWithTag("quick_color_Teal").assertIsSelected()
    }
}
