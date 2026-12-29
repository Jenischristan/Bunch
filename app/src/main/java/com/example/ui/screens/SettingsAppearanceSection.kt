package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.BunchUiState
import com.example.ui.BunchViewModel
import com.example.ui.components.BunchIcons
import com.example.ui.components.DoodlePreviewCard
import com.example.ui.theme.AppColorScheme
import com.example.ui.theme.BunchTheme
import com.example.ui.theme.ChatDoodleStyle
import com.example.ui.theme.HankenGrotesk



@Composable
internal fun SettingsAppearanceSection(
    screenKey: String,
    state: BunchUiState,
    vm: BunchViewModel,
) {
    val colors = BunchTheme.colors
    val s = state.settings
    val meInfo = state.personInfo[state.meName]
    when (screenKey) {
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
            val recentSchemes = state.recentColorSchemes.mapNotNull(AppColorScheme::fromLabelOrNull)
            if (recentSchemes.isEmpty()) {
                Text(
                    text = "Recently used color schemes appear here.",
                    color = colors.soft,
                    fontFamily = HankenGrotesk,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                recentSchemes.forEach { scheme ->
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
    }
}
