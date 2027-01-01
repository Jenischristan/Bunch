package com.bunch.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bunch.ui.BunchUiState
import com.bunch.ui.BunchViewModel
import com.bunch.ui.components.BunchIcons
import com.bunch.ui.theme.BunchTheme
import com.bunch.ui.theme.HankenGrotesk



@Composable
internal fun SettingsAccountSection(
    screenKey: String,
    state: BunchUiState,
    vm: BunchViewModel,
) {
    val colors = BunchTheme.colors
    val s = state.settings
    val meInfo = state.personInfo[state.meName]
    when (screenKey) {
        "devices" -> {
            state.devices.forEach { dev ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Icon(
                        imageVector = BunchIcons.PhoneLine,
                        contentDescription = null,
                        tint = colors.soft,
                        modifier = Modifier.size(28.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = dev.name,
                            color = colors.ink,
                            fontFamily = HankenGrotesk,
                            fontWeight = FontWeight.Medium,
                            fontSize = 18.5.sp,
                        )
                        Text(
                            text = dev.subtitle,
                            color = colors.ink.copy(alpha = 0.7f),
                            fontFamily = HankenGrotesk,
                            fontSize = 15.sp,
                        )
                    }
                }
                if (!dev.isCurrent) {
                    SettingsRow(
                        label = "Remove this device",
                        icon = BunchIcons.CloseLine,
                        isDanger = true,
                        onClick = { vm.promptRemoveDevice(state.devices.indexOf(dev)) },
                    )
                }
            }
        }
        "account" -> {
            SettingsRow("Change username", state.usernameFor(state.meName)) { vm.openChangeUsernameSheet() }
            SettingsRow(
                label = if (!meInfo?.phone.isNullOrBlank()) "Change phone number" else "Add phone number",
                value = meInfo?.phone.orEmpty(),
            ) { vm.openChangePhoneSheet() }
            SettingsRow(if (s.hasPass) "Change password" else "Add or change password") { vm.openChangePasswordSheet() }
            Spacer(modifier = Modifier.height(8.dp))
            SettingsRow("Log out", isDanger = true) { vm.promptLogout() }
            SettingsRow("Delete account", isDanger = true) { vm.promptDeleteAccount() }
        }
        "privacy" -> {
            SettingsRow("Last seen", s.seenPrivacy) { vm.openSettingOptionSheet("seen") }
            SettingsRow("Online status", s.onlinePrivacy) { vm.openSettingOptionSheet("online") }
            SettingsRow("Profile photo", s.photoPrivacy) { vm.openSettingOptionSheet("photo") }
            SettingsRow("About", s.aboutPrivacy) { vm.openSettingOptionSheet("about") }
            SettingsRow("Links I share", s.linksPrivacy) { vm.openSettingOptionSheet("links") }
            SettingsRow("Who can add me to groups", s.groupsPrivacy) { vm.openSettingOptionSheet("groups") }
            SettingsRow("Read receipts", if (s.receipts) "On" else "Off") { vm.toggleSettingSwitch("receipts") }
            Spacer(modifier = Modifier.height(8.dp))
            val blockedCount = state.allPeople().count { state.isBlockedName(it) }
            SettingsRow("Blocked accounts", blockedCount.toString()) { vm.openSettingsScreen("blocked") }
            SettingsRow("App lock", if (state.appLockEnabled) "On" else "Off") { vm.openSettingsScreen("applock") }
        }
        "chat" -> {
            SettingsRow("Enter key sends", if (s.enterSends) "On" else "Off") { vm.toggleSettingSwitch("enter") }
            SettingsRow("Font size", s.fontSize) { vm.openSettingOptionSheet("font") }
            SettingsRow("Default reaction", s.defaultEmoji) { vm.openSettingOptionSheet("emoji") }
            Text(
                text = "Double tap a message to react with your default.",
                color = colors.soft,
                fontFamily = HankenGrotesk,
                fontSize = 15.sp,
                lineHeight = 22.sp,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            )
        }
    }
}
