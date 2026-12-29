package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Poll
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.BunchTheme
import com.example.ui.theme.HankenGrotesk



enum class ChatAttachSheet {
    IMAGE,
    FILES,
    POLL,
    CONTACT,
}

@Composable
fun AttachMenuPopup(
    visible: Boolean,
    onDismiss: () -> Unit,
    onPickImage: () -> Unit,
    onPickFiles: () -> Unit,
    onCreatePoll: () -> Unit,
    onShareContact: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = BunchTheme.colors
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(140)) + scaleIn(
            initialScale = 0.86f,
            transformOrigin = TransformOrigin(0.85f, 1f),
            animationSpec = tween(180),
        ),
        exit = fadeOut(tween(110)) + scaleOut(
            targetScale = 0.9f,
            transformOrigin = TransformOrigin(0.85f, 1f),
            animationSpec = tween(140),
        ),
        modifier = modifier,
    ) {
        Surface(
            color = colors.surface,
            shape = RoundedCornerShape(22.dp),
            shadowElevation = 10.dp,
            modifier = Modifier
                .widthIn(min = 216.dp, max = 272.dp)
                .border(1.dp, colors.fill, RoundedCornerShape(22.dp)),
        ) {
            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    AttachOptionTile(
                        icon = Icons.Rounded.Image,
                        label = "Image",
                        badgeColor = Color(0xFF0E9F6E),
                        testTag = "attach_opt_image",
                        onClick = { onDismiss(); onPickImage() },
                        modifier = Modifier.weight(1f),
                    )
                    AttachOptionTile(
                        icon = Icons.Rounded.Description,
                        label = "Files",
                        badgeColor = Color(0xFF3F83F8),
                        testTag = "attach_opt_files",
                        onClick = { onDismiss(); onPickFiles() },
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    AttachOptionTile(
                        icon = Icons.Rounded.Poll,
                        label = "Polls",
                        badgeColor = Color(0xFFE3A008),
                        testTag = "attach_opt_poll",
                        onClick = { onDismiss(); onCreatePoll() },
                        modifier = Modifier.weight(1f),
                    )
                    AttachOptionTile(
                        icon = Icons.Rounded.Person,
                        label = "Contact",
                        badgeColor = Color(0xFFE05260),
                        testTag = "attach_opt_contact",
                        onClick = { onDismiss(); onShareContact() },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
internal fun AttachOptionTile(
    icon: ImageVector,
    label: String,
    badgeColor: Color,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = BunchTheme.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 6.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(badgeColor.copy(alpha = if (colors.isDark) 0.28f else 0.16f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = badgeColor,
                modifier = Modifier.size(24.dp),
            )
        }
        Text(
            text = label,
            color = colors.ink,
            fontFamily = HankenGrotesk,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            maxLines = 1,
        )
    }
}
