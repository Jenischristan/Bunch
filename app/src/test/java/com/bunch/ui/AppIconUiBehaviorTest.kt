@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package com.bunch.ui

import kotlinx.coroutines.test.UnconfinedTestDispatcher
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.bunch.data.AppSettings
import com.bunch.fake.InMemoryWorkspaceAdapter
import com.bunch.ui.screens.SettingsSubScreen
import com.bunch.ui.theme.BunchLagoonTheme
import com.bunch.workspace.WorkspaceSnapshot
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppIconUiBehaviorTest {

    @get:Rule
    val composeRule = createComposeRule(effectContext = UnconfinedTestDispatcher())

    private val app get() = ApplicationProvider.getApplicationContext<android.app.Application>()
    private lateinit var vm: BunchViewModel

    @Before
    fun setUp() {
        app.getSharedPreferences("bunch_lagoon_prefs", android.content.Context.MODE_PRIVATE)
            .edit().clear().commit()
        vm = BunchViewModel(app, InMemoryWorkspaceAdapter())
    }

    private fun render() {
        composeRule.setContent {
            val state = vm.state.collectAsState().value
            BunchLagoonTheme(darkTheme = false, colorSchemeName = state.settings.colorScheme) {
                SettingsSubScreen(screenKey = "icons", state = state, vm = vm)
            }
        }
        composeRule.waitForIdle()
    }

    private fun staleRemoteWorkspace(icon: String) = WorkspaceSnapshot(
        meId = "me",
        meName = "Me",
        meFirst = "Me",
        meLast = "",
        meDob = "",
        mePhone = "",
        mePhoto = null,
        chats = emptyList(),
        personInfo = emptyMap(),
        usernames = emptyMap(),
        picsMap = emptyMap(),
        baseContacts = emptyList(),
        extraContacts = emptyList(),
        blockedNames = emptySet(),
        devices = emptyList(),
        deviceKeys = emptyMap(),
        settings = AppSettings(appIcon = icon),
        nameToUserId = emptyMap(),
        userIdToName = emptyMap(),
        chatDirectOtherId = emptyMap(),
    )

    @Test
    fun `selected icon survives a stale remote workspace refresh`() {
        render()

        vm.applyAppIcon("Cyberpunk")
        composeRule.waitForIdle()
        assertEquals("Cyberpunk", vm.state.value.settings.appIcon)
        composeRule.onNodeWithTag("app_icon_row_Cyberpunk").assertIsSelected()

        vm.applyRemoteWorkspace(staleRemoteWorkspace("Starry Night"))
        composeRule.waitForIdle()

        assertEquals("Cyberpunk", vm.state.value.settings.appIcon)
        composeRule.onNodeWithTag("app_icon_row_Cyberpunk").assertIsSelected()
        assertEquals(1, composeRule.onAllNodesWithContentDescription("Selected").fetchSemanticsNodes().size)
    }

    @Test
    fun `rapid icon taps leave exactly one selected row`() {
        render()

        listOf("Starry Night", "Pirate", "Match theme").forEach { option ->
            composeRule.onNodeWithTag("app_icon_row_$option").performClick()
            composeRule.waitForIdle()
        }

        assertEquals("Match theme", vm.state.value.settings.appIcon)
        assertEquals(1, composeRule.onAllNodesWithContentDescription("Selected").fetchSemanticsNodes().size)
        composeRule.onNodeWithTag("app_icon_row_Match theme").assertIsSelected()
    }
}
