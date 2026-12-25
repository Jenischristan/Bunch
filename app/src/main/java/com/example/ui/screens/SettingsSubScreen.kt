package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.AppLockMode
import com.example.ui.BunchUiState
import com.example.ui.BunchViewModel
import com.example.ui.components.BunchAnimatedCat
import com.example.ui.components.BunchCatAnim
import com.example.ui.components.BunchIcons
import com.example.ui.theme.BricolageGrotesque
import com.example.ui.components.DoodlePreviewCard
import com.example.ui.theme.AppColorScheme
import com.example.ui.theme.BunchTheme
import com.example.ui.theme.ChatDoodleStyle
import com.example.ui.theme.HankenGrotesk

@Composable
fun SettingsSubScreen(
    screenKey: String,
    state: BunchUiState,
    vm: BunchViewModel,
    modifier: Modifier = Modifier,
) {
    val colors = BunchTheme.colors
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
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
            ) {
                when (screenKey) {
                    "devices" -> {
                        state.devices.forEachIndexed { idx, dev ->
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
                                Column {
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
                            if (idx > 0) {
                                SettingsRow(
                                    label = "Remove this device",
                                    icon = BunchIcons.CloseLine,
                                    isDanger = true,
                                    onClick = { vm.promptRemoveDevice(idx) },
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

                    "appearance" -> {
                        SettingsRow("Theme", s.themeMode) { vm.openSettingOptionSheet("mode") }
                        SettingsRow("Color scheme", s.colorScheme) { vm.openSettingsScreen("colors") }
                        SettingsRow("Chat doodles", s.doodleStyle) { vm.openSettingsScreen("doodles") }
                        SettingsRow("App icon", s.appIcon) { vm.openSettingOptionSheet("icon") }
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Quick colors",
                            color = colors.soft,
                            fontFamily = HankenGrotesk,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            AppColorScheme.entries.take(6).forEach { scheme ->
                                val selected = scheme.label == s.colorScheme
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(scheme.previewColor)
                                        .clickable { vm.applyColorScheme(scheme.label) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (selected) {
                                        Icon(
                                            imageVector = BunchIcons.CheckLine,
                                            contentDescription = "Selected ${scheme.label}",
                                            tint = Color.White,
                                            modifier = Modifier.size(24.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    "colors" -> {
                        Text(
                            text = "Updates the entire app theme and the Bunch cat logo.",
                            color = colors.soft,
                            fontFamily = HankenGrotesk,
                            fontSize = 15.5.sp,
                            lineHeight = 22.sp,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
                        )
                        AppColorScheme.entries.forEach { scheme ->
                            val selected = scheme.label == s.colorScheme
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 68.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (selected) colors.fill else Color.Transparent)
                                    .clickable { vm.applyColorScheme(scheme.label) }
                                    .padding(horizontal = 12.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(CircleShape)
                                        .background(scheme.previewColor),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (selected) {
                                        Icon(
                                            imageVector = BunchIcons.CheckLine,
                                            contentDescription = "Selected",
                                            tint = Color.White,
                                            modifier = Modifier.size(24.dp),
                                        )
                                    }
                                }
                                Text(
                                    text = scheme.label,
                                    color = colors.ink,
                                    fontFamily = HankenGrotesk,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                    fontSize = 18.sp,
                                    modifier = Modifier.weight(1f),
                                )
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(scheme.catFur),
                                )
                            }
                        }
                    }

                    "doodles" -> {
                        Text(
                            text = "Choose the background doodle pattern shown inside chats.",
                            color = colors.soft,
                            fontFamily = HankenGrotesk,
                            fontSize = 15.5.sp,
                            lineHeight = 22.sp,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
                        )
                        ChatDoodleStyle.entries.forEach { doodle ->
                            val selected = doodle.label == s.doodleStyle
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 10.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(if (selected) colors.fill else colors.chip)
                                    .clickable { vm.applyDoodleStyle(doodle.label) }
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                            ) {
                                DoodlePreviewCard(
                                    style = doodle,
                                    modifier = Modifier
                                        .size(width = 92.dp, height = 68.dp)
                                        .clip(RoundedCornerShape(14.dp)),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = doodle.label,
                                        color = colors.ink,
                                        fontFamily = HankenGrotesk,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 18.sp,
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = doodle.subtitle,
                                        color = colors.soft,
                                        fontFamily = HankenGrotesk,
                                        fontSize = 14.5.sp,
                                    )
                                }
                                if (selected) {
                                    Icon(
                                        imageVector = BunchIcons.CheckLine,
                                        contentDescription = "Selected",
                                        tint = colors.hot,
                                        modifier = Modifier.size(26.dp),
                                    )
                                }
                            }
                        }
                    }

                    "notify" -> {
                        SettingsRow("Message notifications", if (s.notifications) "On" else "Off") { vm.toggleSettingSwitch("notify") }
                    }

                    "storage" -> {
                        SettingsRow("Back up all chats", s.backupLabel) { vm.backupAllChats() }
                        SettingsRow("Network usage") { vm.openSettingsScreen("net") }
                        SettingsRow("Auto-download files", s.autoDownload) { vm.openSettingOptionSheet("dl") }
                    }

                    "net" -> {
                        SettingsRow("Messages", "4.2 MB") {}
                        SettingsRow("Media and files", "186 MB") {}
                        SettingsRow("Backups", "12 MB") {}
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

                    "help" -> {
                        SettingsRow("App info") { vm.openSettingsScreen("app") }
                        SettingsRow("Contact us") { vm.openSettingsScreen("contact") }
                        SettingsRow("About us") { vm.openSettingsScreen("about") }
                        SettingsRow("Send feedback") { vm.openFeedbackSheet() }
                    }

                    "app" -> {
                        Text(
                            text = "Bunch\nVersion 0.1 (prototype)",
                            color = colors.ink,
                            fontFamily = HankenGrotesk,
                            fontSize = 18.sp,
                            lineHeight = 26.sp,
                            modifier = Modifier.padding(12.dp),
                        )
                    }

                    "about" -> {
                        var animIndex by remember { mutableStateOf(0) }
                        val anims = remember { BunchCatAnim.entries }
                        val currentAnim = anims[animIndex % anims.size]
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(148.dp)
                                    .clip(RoundedCornerShape(32.dp))
                                    .background(colors.top)
                                    .clickable { animIndex = (animIndex + 1) % anims.size }
                                    .testTag("about_animated_cat"),
                                contentAlignment = Alignment.Center,
                            ) {
                                BunchAnimatedCat(
                                    anim = currentAnim,
                                    modifier = Modifier.size(132.dp),
                                    fxColor = Color.White,
                                )
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(colors.fill)
                                    .clickable { animIndex = (animIndex + 1) % anims.size }
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                            ) {
                                Text(
                                    text = "${currentAnim.label} · tap to switch",
                                    color = colors.soft,
                                    fontFamily = HankenGrotesk,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp,
                                )
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "Bunch",
                                color = colors.ink,
                                fontFamily = BricolageGrotesque,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 32.sp,
                            )
                            Text(
                                text = "Version 0.1 (prototype)",
                                color = colors.soft,
                                fontFamily = HankenGrotesk,
                                fontSize = 15.sp,
                            )
                        }
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                            AboutBlock("What is Bunch?", "A messaging app for your people and your groups, made to keep plans and conversations in one cosy place.")
                            AboutBlock("What you can do", "Chat one to one or in groups, keep favourites close, pin and react to messages, and switch between light and dark.")
                            AboutBlock("Help", "Open Contact us to message Bunch support.")
                            Text(
                                text = "Legal",
                                color = colors.ink,
                                fontFamily = HankenGrotesk,
                                fontWeight = FontWeight.Bold,
                                fontSize = 17.sp,
                                modifier = Modifier.padding(top = 14.dp, bottom = 4.dp),
                            )
                            Text(
                                text = "Terms and Conditions",
                                color = colors.hot,
                                fontFamily = HankenGrotesk,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.5.sp,
                                textDecoration = TextDecoration.Underline,
                                modifier = Modifier
                                    .clickable { vm.openSettingsScreen("terms") }
                                    .padding(vertical = 6.dp),
                            )
                            AboutBlock("Credits", "Icons: MingCute (Apache License 2.0). Sample photos: Pixabay.")
                        }
                    }

                    "terms" -> {
                        Column(modifier = Modifier.padding(12.dp)) {
                            TermsLegalContent()
                        }
                    }

                    "blocked" -> {
                        val blockedList = state.allPeople().filter { state.isBlockedName(it) }
                        if (blockedList.isEmpty()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 24.dp, vertical = 32.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                BunchAnimatedCat(
                                    anim = BunchCatAnim.SLEEPING,
                                    modifier = Modifier.size(156.dp),
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = "No blocked accounts",
                                    color = colors.ink,
                                    fontFamily = BricolageGrotesque,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 20.sp,
                                    textAlign = TextAlign.Center,
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Tap the person icon above to block someone.",
                                    color = colors.soft,
                                    fontFamily = HankenGrotesk,
                                    fontSize = 16.sp,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        } else {
                            blockedList.forEach { n ->
                                SettingsRow(n, "Unblock") { vm.unblockPerson(n) }
                            }
                        }
                    }

                    "pick" -> {
                        val candidates = state.allPeople().filter { !state.isBlockedName(it) }
                        candidates.forEach { n ->
                            val checked = n in state.blockedPickerSelected
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 60.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { vm.toggleBlockedPicker(n) }
                                    .padding(horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { vm.toggleBlockedPicker(n) },
                                    colors = CheckboxDefaults.colors(checkedColor = colors.hot),
                                )
                                Text(
                                    text = n,
                                    color = colors.ink,
                                    fontFamily = HankenGrotesk,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 17.5.sp,
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        SettingsRow(
                            label = "Block selected (${state.blockedPickerSelected.size})",
                            icon = BunchIcons.ForbidCircleLine,
                            isDanger = true,
                            onClick = { vm.commitBlockedPicker() },
                        )
                    }
                }
                Spacer(modifier = Modifier.height(100.dp))
            }
        }
    }
}

@Composable
private fun SettingsRow(
    label: String,
    value: String = "",
    icon: ImageVector? = null,
    isDanger: Boolean = false,
    onClick: () -> Unit,
) {
    val colors = BunchTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 62.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (isDanger) colors.danger else colors.soft,
                modifier = Modifier.size(26.dp),
            )
        }
        Text(
            text = label,
            color = if (isDanger) colors.danger else colors.ink,
            fontFamily = HankenGrotesk,
            fontWeight = FontWeight.Medium,
            fontSize = 18.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (value.isNotEmpty()) {
            Text(
                text = value,
                color = colors.ink.copy(alpha = 0.65f),
                fontFamily = HankenGrotesk,
                fontSize = 15.5.sp,
            )
        }
    }
}

@Composable
private fun AboutBlock(title: String, body: String) {
    val colors = BunchTheme.colors
    Spacer(modifier = Modifier.height(14.dp))
    Text(
        text = title,
        color = colors.ink,
        fontFamily = HankenGrotesk,
        fontWeight = FontWeight.Bold,
        fontSize = 17.sp,
    )
    Spacer(modifier = Modifier.height(4.dp))
    Text(
        text = body,
        color = colors.ink.copy(alpha = 0.9f),
        fontFamily = HankenGrotesk,
        fontSize = 16.sp,
        lineHeight = 23.sp,
    )
}
