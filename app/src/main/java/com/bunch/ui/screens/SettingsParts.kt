package com.bunch.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bunch.ui.theme.BunchTheme
import com.bunch.ui.theme.HankenGrotesk



@Composable
internal fun SettingsRow(
    label: String,
    value: String = "",
    icon: ImageVector? = null,
    isDanger: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val colors = BunchTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 62.dp)
            .clip(RoundedCornerShape(12.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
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
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 160.dp),
            )
        }
    }
}

@Composable
internal fun AboutBlock(title: String, body: String) {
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
