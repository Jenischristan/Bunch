package com.bunch.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bunch.ui.components.BunchIcons
import com.bunch.ui.theme.BunchTheme
import com.bunch.ui.theme.HankenGrotesk
import com.bunch.ui.theme.LocalUiScale
import androidx.compose.runtime.Composable



@Composable
internal fun SettingsHomeList(onSelect: (String) -> Unit) {
    val colors = BunchTheme.colors
    val uiScale = LocalUiScale.current
    val menu: List<Triple<String, String, ImageVector>> = remember {
        listOf(
            Triple("devices", "Manage devices", BunchIcons.PhoneLine),
            Triple("account", "Account", BunchIcons.Edit2Line),
            Triple("privacy", "Privacy", BunchIcons.LockFill),
            Triple("chat", "Chat", BunchIcons.Chat3Fill),
            Triple("appearance", "Appearance", BunchIcons.SunFill),
            Triple("notify", "Notifications", BunchIcons.NotificationLine),
            Triple("storage", "Storage and data", BunchIcons.FileFill),
            Triple("help", "Help and feedback", BunchIcons.InformationLine),
        )
    }
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("settings_home_list"),
        contentPadding = PaddingValues(start = 16.dp * uiScale, end = 16.dp * uiScale, top = 22.dp * uiScale, bottom = 108.dp),
    ) {
        items(menu, key = { it.first }, contentType = { "settings_row" }) { (key, label, icon) ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = (64f * uiScale).coerceAtLeast(52f).dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onSelect(key) }
                    .padding(horizontal = 14.dp * uiScale, vertical = 14.dp * uiScale)
                    .testTag("settings_item_$key"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp * uiScale),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = colors.ink,
                    modifier = Modifier.size(28.dp * uiScale),
                )
                Text(
                    text = label,
                    color = colors.ink,
                    fontFamily = HankenGrotesk,
                    fontWeight = FontWeight.Medium,
                    fontSize = (19f * uiScale).sp,
                )
            }
        }
    }
}
