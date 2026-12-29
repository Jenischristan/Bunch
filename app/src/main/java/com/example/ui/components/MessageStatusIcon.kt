package com.example.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.MsgStatus
import androidx.compose.runtime.setValue

/**
 * Delivery indicator:
 * - timer (pulsing): waiting for the server to come back and accept the message
 * - single grey check: sent to the server
 * - double grey check: delivered to the other user's opened app, chat not read
 * - double blue check: the other user opened and read the chat
 */
@Composable
fun MessageStatusIcon(
    status: MsgStatus,
    deliveredTint: Color,
    readTint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 16.dp,
    contentDescription: String? = status.name.lowercase(),
) {
    if (status == MsgStatus.PENDING) {
        PendingMessageIcon(
            tint = deliveredTint,
            modifier = modifier,
            size = size,
            contentDescription = contentDescription,
        )
        return
    }
    val vector = if (status == MsgStatus.SENT) BunchIcons.CheckLine else BunchIcons.ChecksLine
    val tint = if (status == MsgStatus.READ) readTint else deliveredTint
    Icon(
        imageVector = vector,
        contentDescription = contentDescription,
        tint = tint,
        modifier = modifier.size(size),
    )
}

/** Isolated so the infinite animation only runs while a message is waiting to send. */
@Composable
private fun PendingMessageIcon(
    tint: Color,
    modifier: Modifier,
    size: Dp,
    contentDescription: String?,
) {
    val pulse by rememberInfiniteTransition(label = "pending_send").animateFloat(
        initialValue = 0.4f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(750),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pending_pulse",
    )
    Icon(
        imageVector = BunchIcons.TimeLine,
        contentDescription = contentDescription ?: "waiting to be sent",
        tint = tint.copy(alpha = pulse),
        modifier = modifier.size(size),
    )
}
