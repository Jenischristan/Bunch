package com.bunch.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bunch.data.BunchFormatting
import com.bunch.push.PushPermissionState
import com.bunch.ui.AppLockMode
import com.bunch.ui.BunchUiState
import com.bunch.ui.BunchViewModel
import com.bunch.ui.components.BunchIcons
import com.bunch.ui.theme.BricolageGrotesque
import com.bunch.ui.theme.BunchTheme
import com.bunch.ui.theme.HankenGrotesk
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue



@Composable
internal fun SettingsSystemSection(
    screenKey: String,
    state: BunchUiState,
    vm: BunchViewModel,
    onRequestNotificationPermission: () -> Unit = {},
) {
    val colors = BunchTheme.colors
    val s = state.settings
    val meInfo = state.personInfo[state.meName]
    when (screenKey) {
        "notify" -> {
            val enabled = s.notifications && PushPermissionState.granted
            SettingsRow("Message notifications", if (enabled) "On" else "Off") {
                if (!PushPermissionState.granted) {
                    onRequestNotificationPermission()
                } else {
                    vm.toggleSettingSwitch("notify")
                }
            }
            Text(
                text = if (!PushPermissionState.granted) {
                    "Allow notifications in Android settings to receive messages when Bunch is in the background."
                } else {
                    "Muted chats and groups stay silent even when this is on."
                },
                color = colors.soft,
                fontFamily = HankenGrotesk,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }
        "storage" -> {
            SettingsRow("Back up all chats", s.backupLabel) { vm.backupAllChats() }
            SettingsRow("Network usage") { vm.openSettingsScreen("net") }
            SettingsRow("Auto-download files", s.autoDownload) { vm.openSettingOptionSheet("dl") }
        }
        "net" -> {
            val rx = state.networkRxBytes
            val tx = state.networkTxBytes
            SettingsRow("Received", BunchFormatting.fileSizeLabel(rx), onClick = null)
            SettingsRow("Sent", BunchFormatting.fileSizeLabel(tx), onClick = null)
            SettingsRow("Total", BunchFormatting.fileSizeLabel(rx + tx), onClick = null)
            Text(
                text = "Actual data used by Bunch on this device (Wi-Fi and mobile) since the device was last booted.",
                color = colors.soft,
                fontFamily = HankenGrotesk,
                fontSize = 13.5.sp,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
            )
        }
        "applock" -> {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .size(80.dp)
                        .clip(CircleShape)
                        .background(if (state.appLockEnabled) colors.hot.copy(alpha = 0.16f) else colors.fill),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = BunchIcons.LockFill,
                        contentDescription = "App lock",
                        tint = if (state.appLockEnabled) colors.hot else colors.soft,
                        modifier = Modifier.size(38.dp),
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = if (state.appLockEnabled) "App lock is on" else "App lock is off",
                    color = colors.ink,
                    fontFamily = BricolageGrotesque,
                    fontWeight = FontWeight.Bold,
                    fontSize = 23.sp,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (state.appLockEnabled) {
                        "Require your 4-digit PIN when opening Bunch."
                    } else {
                        "Protect your chats with a 4-digit PIN."
                    },
                    color = colors.soft,
                    fontFamily = HankenGrotesk,
                    fontSize = 16.sp,
                    lineHeight = 22.sp,
                    textAlign = TextAlign.Center,
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            SettingsRow(
                label = if (state.appLockEnabled) "Turn off app lock" else "Turn on app lock",
                value = if (state.appLockEnabled) "On" else "Off",
                onClick = {
                    if (state.appLockEnabled) vm.startAppLockFlow(AppLockMode.DISABLE_VERIFY)
                    else vm.startAppLockFlow(AppLockMode.SETUP_CREATE)
                },
            )
            if (state.appLockEnabled) {
                SettingsRow(
                    label = "Change PIN",
                    onClick = { vm.startAppLockFlow(AppLockMode.CHANGE_VERIFY) },
                )
                SettingsRow(
                    label = "Auto-lock",
                    value = vm.appLockTimeoutLabel(state.appLockTimeoutSec),
                    onClick = { vm.openAppLockTimeoutSheet() },
                )
                Spacer(modifier = Modifier.height(8.dp))
                SettingsRow(
                    label = "Lock now",
                    icon = BunchIcons.LockFill,
                    onClick = { vm.lockAppNow() },
                )
            }
        }
    }
}
