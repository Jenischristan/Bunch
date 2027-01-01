package com.bunch.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.draw.drawWithCache
import com.bunch.ui.theme.BunchTheme
import com.bunch.ui.theme.HankenGrotesk
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt



@Composable
fun BunchToast(
    message: String?,
    bottomPadding: Dp,
    modifier: Modifier = Modifier,
) {
    val colors = BunchTheme.colors
    AnimatedVisibility(
        visible = message != null,
        enter = fadeIn(tween(220)) + slideInVertically(initialOffsetY = { -16 }, animationSpec = tween(260)),
        exit = fadeOut(tween(200)),
        modifier = modifier
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, bottom = bottomPadding),
    ) {
        Surface(
            color = colors.toastBg,
            shape = RoundedCornerShape(8.dp),
            shadowElevation = 0.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = message.orEmpty(),
                color = colors.toastFg,
                fontFamily = HankenGrotesk,
                fontWeight = FontWeight.Normal,
                fontSize = 14.8.sp,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            )
        }
    }
}

/**
 * Exact circular reveal animation from HTML `document.startViewTransition` growing the new theme
 * radially out of the theme toggle button center over 500ms ease-in-out.
 */
@Composable

fun CircularRevealSnapshotOverlay(
    snapshot: Bitmap?,
    origin: Offset,
    onFinished: () -> Unit,
) {
    val progress = remember(snapshot) { Animatable(0f) }

    LaunchedEffect(snapshot) {
        if (snapshot != null) {
            progress.snapTo(0f)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 500, easing = FastOutSlowInEasing),
            )
            onFinished()
        }
    }

    if (snapshot != null) {
        val imageBitmap = remember(snapshot) { snapshot.asImageBitmap() }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val endRadius = hypot(
                        max(origin.x, size.width - origin.x),
                        max(origin.y, size.height - origin.y),
                    )
                    val dstSize = androidx.compose.ui.unit.IntSize(
                        size.width.roundToInt(),
                        size.height.roundToInt(),
                    )
                    val circlePath = Path()
                    onDrawBehind {
                        if (imageBitmap.width != dstSize.width || imageBitmap.height != dstSize.height) {
                            return@onDrawBehind
                        }
                        // rewind() retains the native path buffers across animation frames.
                        circlePath.rewind()
                        circlePath.addOval(
                            Rect(
                                center = origin,
                                radius = (endRadius * progress.value).coerceAtLeast(1f),
                            ),
                        )
                        clipPath(path = circlePath, clipOp = ClipOp.Difference) {
                            drawImage(
                                image = imageBitmap,
                                dstOffset = IntOffset.Zero,
                                dstSize = dstSize,
                            )
                        }
                    }
                },
        )
    }
}
