package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.BunchUiState
import com.example.ui.BunchViewModel
import com.example.ui.components.BunchIcons
import com.example.ui.theme.BricolageGrotesque
import com.example.ui.theme.BunchTheme





@Composable
fun SettingsSubScreen(
    screenKey: String,
    state: BunchUiState,
    vm: BunchViewModel,
    modifier: Modifier = Modifier,
    onRequestNotificationPermission: () -> Unit = {},
) {
    val colors = BunchTheme.colors
    val scrollState = rememberScrollState()
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val s = state.settings
    val meInfo = state.personInfo[state.meName]

    BackHandler { vm.settingsBack() }

    val title = when (screenKey) {
        "devices" -> "Manage devices"
        "account" -> "Account"
        "privacy" -> "Privacy"
        "chat" -> "Chat"
        "appearance" -> "Appearance"
        "colors" -> "Color scheme"
        "doodles" -> "Chat doodles"
        "icons" -> "App icon"
        "notify" -> "Notifications"
        "storage" -> "Storage and data"
        "net" -> "Network usage"
        "applock" -> "App lock"
        "help" -> "Help and feedback"
        "app" -> "App info"
        "about" -> "About us"
        "terms" -> "Terms and Conditions"
        "blocked" -> "Blocked accounts"
        "pick" -> "Block contacts"
        else -> screenKey
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.bg),
    ) {
        // Exact `#set` gradient from HTML
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(statusBarTop + 112.dp)
                .background(
                    Brush.verticalGradient(
                        0f to colors.top,
                        0.5f to colors.mid,
                        1f to colors.bg,
                    )
                ),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 8.dp, end = 8.dp, top = 10.dp, bottom = 30.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = { vm.settingsBack() },
                    modifier = Modifier.testTag("settings_sub_back"),
                ) {
                    Icon(
                        imageVector = BunchIcons.ArrowLeftLine,
                        contentDescription = "Back",
                        tint = Color.White,
                        modifier = Modifier.size(26.dp),
                    )
                }
                Text(
                    text = title,
                    color = Color.White,
                    fontFamily = BricolageGrotesque,
                    fontWeight = FontWeight.Bold,
                    fontSize = 22.sp,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (screenKey == "blocked") {
                    IconButton(onClick = { vm.openSettingsScreen("pick") }) {
                        Icon(
                            imageVector = BunchIcons.UserAddLine,
                            contentDescription = "Block contacts",
                            tint = Color.White,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.size(48.dp))
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(scrollState)
                    .padding(horizontal = 16.dp),
            ) {
                when (screenKey) {
                    "devices", "account", "privacy", "chat" -> SettingsAccountSection(screenKey, state, vm)
                    "appearance", "colors", "doodles", "icons" -> SettingsAppearanceSection(screenKey, state, vm, scrollState)
                    "notify", "storage", "net", "applock" -> SettingsSystemSection(
                        screenKey, state, vm, onRequestNotificationPermission,
                    )
                    else -> SettingsInfoSection(screenKey, state, vm)
                }
                Spacer(modifier = Modifier.height(100.dp))
            }
        }
    }
}
