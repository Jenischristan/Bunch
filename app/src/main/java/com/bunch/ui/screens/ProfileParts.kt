package com.bunch.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bunch.ui.components.BunchIcons
import com.bunch.ui.theme.BunchTheme
import com.bunch.ui.theme.HankenGrotesk



internal val URL_REGEX = Regex("https?://\\S+")

@Composable
internal fun ProfileQuickAction(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = BunchTheme.colors
    Column(
        modifier = modifier
            .widthIn(min = 66.dp)
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = colors.hot,
            modifier = Modifier.size(22.dp),
        )
        Text(
            text = label,
            color = colors.hot,
            fontFamily = HankenGrotesk,
            fontSize = 13.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun ProfileInfoRow(
    icon: ImageVector,
    value: String,
    label: String,
) {
    val colors = BunchTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = colors.soft,
            modifier = Modifier.size(22.dp),
        )
        Column {
            Text(
                text = value,
                color = colors.ink,
                fontFamily = HankenGrotesk,
                fontSize = 15.5.sp,
            )
            Text(
                text = label,
                color = colors.ink.copy(alpha = 0.7f),
                fontFamily = HankenGrotesk,
                fontSize = 12.5.sp,
            )
        }
    }
}

@Composable
internal fun ProfileRowButton(
    icon: ImageVector,
    label: String,
    trailingValue: String? = null,
    isDanger: Boolean = false,
    onClick: () -> Unit,
) {
    val colors = BunchTheme.colors
    val tint = if (isDanger) colors.danger else colors.soft
    val textColor = if (isDanger) colors.danger else colors.ink
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(22.dp),
        )
        Text(
            text = label,
            color = textColor,
            fontFamily = HankenGrotesk,
            fontSize = 15.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (trailingValue != null) {
            Text(
                text = trailingValue,
                color = colors.ink.copy(alpha = 0.65f),
                fontFamily = HankenGrotesk,
                fontSize = 13.5.sp,
            )
        }
    }
}

@Composable
internal fun ProfileMediaStrip(
    title: String,
    items: List<Pair<String, ImageVector>>,
    onSeeAll: () -> Unit,
    onItemClick: (Int) -> Unit,
) {
    val colors = BunchTheme.colors
    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onSeeAll)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = title,
                color = colors.ink,
                fontFamily = HankenGrotesk,
                fontWeight = FontWeight.Bold,
                fontSize = 14.5.sp,
            )
            Icon(
                imageVector = BunchIcons.RightLine,
                contentDescription = "See all",
                tint = colors.soft,
                modifier = Modifier.size(20.dp),
            )
        }
        if (items.isEmpty()) {
            Text(
                text = "Nothing shared yet.",
                color = colors.soft,
                fontFamily = HankenGrotesk,
                fontSize = 14.5.sp,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            )
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items.forEachIndexed { idx, (label, icon) ->
                    Column(
                        modifier = Modifier
                            .width(92.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.fill)
                            .clickable { onItemClick(idx) }
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = label,
                            tint = colors.soft,
                            modifier = Modifier.size(28.dp),
                        )
                        Text(
                            text = label,
                            color = colors.ink,
                            fontFamily = HankenGrotesk,
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}
