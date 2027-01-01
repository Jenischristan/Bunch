package com.bunch.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material3.Icon
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class DownloadBadgeState {
    IDLE,
    DOWNLOADING,
    DONE,
}

@Composable
fun DownloadActionBadge(
    state: DownloadBadgeState,
    progress: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = Color.Black.copy(alpha = 0.28f),
    doneContainerColor: Color = Color(0xFF1F9D68),
    contentColor: Color = Color.White,
    trackColor: Color = contentColor.copy(alpha = 0.28f),
    visualSize: Dp = 36.dp,
    iconSize: Dp = 19.dp,
    contentDescription: String = when (state) {
        DownloadBadgeState.IDLE -> "Download attachment"
        DownloadBadgeState.DOWNLOADING -> "Downloading attachment"
        DownloadBadgeState.DONE -> "Downloaded"
    },
) {
    val smoothProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 120, easing = FastOutSlowInEasing),
        label = "download_progress",
    )
    val doneScale by animateFloatAsState(
        targetValue = if (state == DownloadBadgeState.DONE) 1.0f else 0.94f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "download_done_scale",
    )
    val infinite = rememberInfiniteTransition(label = "download_motion")
    val pulseY by infinite.animateFloat(
        initialValue = -2.5f,
        targetValue = 2.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 520, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "download_arrow_bounce",
    )
    val spinnerAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "download_spinner_angle",
    )

    val bg = if (state == DownloadBadgeState.DONE) doneContainerColor else containerColor

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .size(visualSize)
            .graphicsLayer {
                scaleX = doneScale
                scaleY = doneScale
            }
            .clip(CircleShape)
            .background(bg)
            .clickable(
                enabled = state != DownloadBadgeState.DOWNLOADING,
                role = Role.Button,
                onClickLabel = contentDescription,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (state == DownloadBadgeState.DOWNLOADING) {
            Canvas(modifier = Modifier.size(visualSize)) {
                val strokeWidth = 2.8.dp.toPx()
                drawCircle(
                    color = trackColor,
                    radius = (size.minDimension - strokeWidth) / 2f,
                    style = Stroke(width = strokeWidth),
                )
                val sweep = (smoothProgress * 360f).coerceAtLeast(24f)
                drawArc(
                    color = contentColor,
                    startAngle = -90f + spinnerAngle * (1f - smoothProgress).coerceIn(0f, 0.35f),
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = androidx.compose.ui.geometry.Offset(strokeWidth / 2f, strokeWidth / 2f),
                    size = androidx.compose.ui.geometry.Size(
                        width = size.width - strokeWidth,
                        height = size.height - strokeWidth,
                    ),
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                )
            }
        }

        AnimatedContent(
            targetState = state,
            transitionSpec = {
                (fadeIn(tween(180)) + scaleIn(initialScale = 0.65f, animationSpec = tween(220)))
                    .togetherWith(fadeOut(tween(120)) + scaleOut(targetScale = 0.65f, animationSpec = tween(120)))
            },
            label = "download_icon_morph",
        ) { target ->
            when (target) {
                DownloadBadgeState.IDLE -> {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = contentDescription,
                        tint = contentColor,
                        modifier = Modifier.size(iconSize),
                    )
                }
                DownloadBadgeState.DOWNLOADING -> {
                    Icon(
                        imageVector = Icons.Rounded.ArrowDownward,
                        contentDescription = contentDescription,
                        tint = contentColor,
                        modifier = Modifier
                            .size(iconSize - 2.dp)
                            .graphicsLayer { translationY = pulseY.dp.toPx() },
                    )
                }
                DownloadBadgeState.DONE -> {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = contentDescription,
                        tint = Color.White,
                        modifier = Modifier.size(iconSize),
                    )
                }
            }
        }
    }
}
