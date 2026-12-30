package com.example.ui.screens

import com.example.ui.applyAppIcon
import com.example.AppIcons
import androidx.core.graphics.drawable.toBitmap
import androidx.core.content.ContextCompat
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.runtime.remember
import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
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
    scrollState: ScrollState = rememberScrollState(),
) {
    val colors = BunchTheme.colors
    val s = state.settings
    val onSelectScheme: (AppColorScheme) -> Unit = { scheme ->
        if (!scrollState.isScrollInProgress) vm.applyColorScheme(scheme.label)
    }
    when (screenKey) {
        "appearance" -> {
            SettingsRow("Theme", s.themeMode) { vm.openSettingOptionSheet("mode") }
            SettingsRow("Color scheme", s.colorScheme) { vm.openSettingsScreen("colors") }
            SettingsRow("Chat doodles", s.doodleStyle) { vm.openSettingsScreen("doodles") }
            SettingsRow("App icon", com.example.AppIcons.label(s.appIcon)) { vm.openSettingsScreen("icons") }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "Quick colors",
                color = colors.soft,
                fontFamily = HankenGrotesk,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
            )
            val quickSchemes = state.recentColorSchemes.mapNotNull(AppColorScheme::fromLabelOrNull)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                quickSchemes.forEach { scheme ->
                    val selected = scheme.label == s.colorScheme
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .sizeIn(maxWidth = 48.dp, maxHeight = 48.dp)
                            .clip(CircleShape)
                            .background(scheme.previewColor)
                            .border(
                                width = if (selected) 3.dp else 0.dp,
                                color = if (selected) colors.ink else Color.Transparent,
                                shape = CircleShape,
                            )
                            .colorSchemeChoice(selected) { onSelectScheme(scheme) }
                            .testTag("quick_color_${scheme.label}"),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (selected) {
                            Icon(
                                imageVector = BunchIcons.CheckLine,
                                contentDescription = "Selected ${scheme.label}",
                                tint = scheme.checkTint,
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
                        .colorSchemeChoice(selected) { onSelectScheme(scheme) }
                        .testTag("color_scheme_row_${scheme.label}")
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
                                tint = scheme.checkTint,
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
        "icons" -> {
            val context = LocalContext.current
            Text(
                text = "Changes the Bunch icon on your home screen.",
                color = colors.soft,
                fontFamily = HankenGrotesk,
                fontSize = 15.5.sp,
                lineHeight = 22.sp,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
            )
            AppIcons.options.forEach { option ->
                val selected = option == AppIcons.label(s.appIcon)
                val res = AppIcons.iconRes(option, s.colorScheme)
                val preview = remember(res) {
                    ContextCompat.getDrawable(context, res)!!.toBitmap(156, 156).asImageBitmap()
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 76.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (selected) colors.fill else Color.Transparent)
                        .colorSchemeChoice(selected) {
                            if (!scrollState.isScrollInProgress) vm.applyAppIcon(option)
                        }
                        .testTag("app_icon_row_$option")
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Image(bitmap = preview, contentDescription = null, modifier = Modifier.size(52.dp))
                    Text(
                        text = option,
                        color = colors.ink,
                        fontFamily = HankenGrotesk,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                        fontSize = 18.sp,
                        modifier = Modifier.weight(1f),
                    )
                    if (selected) {
                        Icon(
                            imageVector = BunchIcons.CheckLine,
                            contentDescription = "Selected",
                            tint = colors.ink,
                            modifier = Modifier.size(24.dp),
                        )
                    }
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
                        .colorSchemeChoice(selected) { vm.applyDoodleStyle(doodle.label) }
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
