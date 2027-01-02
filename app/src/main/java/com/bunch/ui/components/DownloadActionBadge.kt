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
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bunch.ui.theme.BunchTheme
import com.bunch.ui.theme.HankenGrotesk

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
    hasTotalSize: Boolean = true,
    containerColor: Color = BunchTheme.colors.hot.copy(alpha = 0.14f),
    doneContainerColor: Color = BunchTheme.colors.hot,
    contentColor: Color = BunchTheme.colors.hot,
    doneContentColor: Color = if (BunchTheme.colors.isDark) BunchTheme.colors.bg else Color.White,
    trackColor: Color = contentColor.copy(alpha = 0.24f),
    visualSize: Dp = 40.dp,
    iconSize: Dp = 19.dp,
    contentDescription: String = when (state) {
        DownloadBadgeState.IDLE -> "Download attachment"
        DownloadBadgeState.DOWNLOADING -> if (hasTotalSize) "Downloading ${(progress.coerceIn(0f, 1f) * 100).toInt()}%" else "Downloading attachment"
        DownloadBadgeState.DONE -> "Downloaded"
    },
) {
    val clampedProgress = progress.coerceIn(0f, 1f)
    val smoothProgress by animateFloatAsState(
        targetValue = clampedProgress,
        animationSpec = tween(durationMillis = 120, easing = FastOutSlowInEasing),
        label = "download_progress",
    )
    val doneScale by animateFloatAsState(
        targetValue = if (state == DownloadBadgeState.DONE) 1.0f else 0.96f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "download_done_scale",
    )
    val showDeterminate = hasTotalSize && clampedProgress > 0f
    val displayPercent = (clampedProgress * 100f).toInt().coerceIn(0, 100)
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
        if (state == DownloadBadgeState.DOWNLOADING && showDeterminate) {
            Canvas(modifier = Modifier.size(visualSize)) {
                val strokeWidth = 2.8.dp.toPx()
                drawCircle(
                    color = trackColor,
                    radius = (size.minDimension - strokeWidth) / 2f,
                    style = Stroke(width = strokeWidth),
                )
                drawArc(
                    color = contentColor,
                    startAngle = -90f,
                    sweepAngle = (smoothProgress * 360f).coerceAtLeast(10f),
                    useCenter = false,
                    topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f),
                    size = Size(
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
                (fadeIn(tween(180)) + scaleIn(initialScale = 0.72f, animationSpec = tween(220)))
                    .togetherWith(fadeOut(tween(120)) + scaleOut(targetScale = 0.72f, animationSpec = tween(120)))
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
                    if (showDeterminate) {
                        Text(
                            text = "$displayPercent%",
                            color = contentColor,
                            fontFamily = HankenGrotesk,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.5.sp,
                            maxLines = 1,
                        )
                    } else {
                        IndeterminateDownloadIndicator(
                            visualSize = visualSize,
                            iconSize = iconSize,
                            trackColor = trackColor,
                            contentColor = contentColor,
                            contentDescription = contentDescription,
                        )
                    }
                }
                DownloadBadgeState.DONE -> {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = contentDescription,
                        tint = doneContentColor,
                        modifier = Modifier.size(iconSize),
                    )
                }
            }
        }
    }
}

/**
 * Isolated so infinite Choreographer frames only run while a download is actively
 * waiting for its first byte or has an unknown content length.
 */
@Composable
private fun IndeterminateDownloadIndicator(
    visualSize: Dp,
    iconSize: Dp,
    trackColor: Color,
    contentColor: Color,
    contentDescription: String,
) {
    val infinite = rememberInfiniteTransition(label = "download_motion")
    val pulseY by infinite.animateFloat(
        initialValue = -2f,
        targetValue = 2f,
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
            animation = tween(durationMillis = 1000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "download_spinner_angle",
    )
    Box(
        modifier = Modifier.size(visualSize),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(visualSize)) {
            val strokeWidth = 2.8.dp.toPx()
            drawCircle(
                color = trackColor,
                radius = (size.minDimension - strokeWidth) / 2f,
                style = Stroke(width = strokeWidth),
            )
            drawArc(
                color = contentColor,
                startAngle = -90f + spinnerAngle,
                sweepAngle = 82f,
                useCenter = false,
                topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f),
                size = Size(
                    width = size.width - strokeWidth,
                    height = size.height - strokeWidth,
                ),
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
            )
        }
        Icon(
            imageVector = Icons.Rounded.ArrowDownward,
            contentDescription = contentDescription,
            tint = contentColor,
            modifier = Modifier
                .size(iconSize - 2.dp)
                .graphicsLayer { translationY = pulseY.dp.toPx() },
        )
    }
}
