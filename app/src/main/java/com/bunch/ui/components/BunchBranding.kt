package com.bunch.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.bunch.R
import com.bunch.ui.theme.BunchTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue



/**
 * Exact Bunch Kitty mascot from the HTML file, with animated whisker wiggle.
 */
@Composable
fun BunchKittyMascot(
    modifier: Modifier = Modifier,
    animateWhiskers: Boolean = true,
    showEyesAndFx: Boolean = true,
    backgroundColor: Color? = null,
    furColor: Color? = null,
    inkColor: Color? = null,
) {
    val themeColors = BunchTheme.colors
    val activeFur = furColor ?: themeColors.catFur
    val activeInk = inkColor ?: themeColors.catInk
    val whiskerAngle by if (animateWhiskers) {
        rememberInfiniteTransition(label = "whiskers").animateFloat(
            initialValue = 0f,
            targetValue = 2f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1000, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "whisker_deg",
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }

    val paths = remember {
        val body = Path().apply {
            moveTo(11f, 45f)
            quadraticTo(10f, 14f, 19f, 6f)
            quadraticTo(28f, 0f, 52f, 17f)
            quadraticTo(65f, 12f, 80f, 13f)
            quadraticTo(96f, -4f, 104f, 2f)
            quadraticTo(117f, 14f, 120f, 40f)
            quadraticTo(134f, 62f, 124f, 82f)
            quadraticTo(110f, 101f, 70f, 102f)
            quadraticTo(18f, 103f, 11f, 77f)
            quadraticTo(6f, 62f, 11f, 45f)
            close()
        }
        val innerEars = Path().apply {
            moveTo(23f, 42f)
            quadraticTo(23f, 22f, 28f, 18f)
            lineTo(43f, 26f)
            quadraticTo(31f, 31f, 23f, 42f)
            close()
            moveTo(87f, 22f)
            quadraticTo(101f, 11f, 105f, 15f)
            quadraticTo(110f, 22f, 108f, 33f)
            quadraticTo(99f, 24f, 87f, 22f)
            close()
        }
        val whiskers = Path().apply {
            moveTo(13f, 68f); lineTo(1f, 66f)
            moveTo(16f, 78f); lineTo(5f, 83f)
            moveTo(129f, 61f); lineTo(140f, 56f)
            moveTo(129f, 71f); lineTo(140f, 75f)
        }
        val eyes = Path().apply {
            moveTo(37f, 69f)
            quadraticTo(45f, 54f, 59f, 65f)
            moveTo(87f, 59f)
            quadraticTo(100f, 45f, 108f, 60f)
            moveTo(62f, 71f)
            quadraticTo(67f, 80f, 73f, 71f)
            quadraticTo(80f, 78f, 85f, 68f)
        }
        listOf(body, innerEars, whiskers, eyes)
    }

    Canvas(
        modifier = modifier.semantics { contentDescription = "Bunch kitty" }
    ) {
        val vbW = if (backgroundColor != null) 190f else 166f
        val vbH = if (backgroundColor != null) 190f else 118f
        val offX = if (backgroundColor != null) 22f else 10f
        val offY = if (backgroundColor != null) 40f else 8f
        val scale = minOf(size.width / vbW, size.height / vbH)
        val dx = (size.width - vbW * scale) / 2f + offX * scale
        val dy = (size.height - vbH * scale) / 2f + offY * scale

        if (backgroundColor != null) {
            drawRect(color = backgroundColor)
        }

        withTransform({
            translate(left = dx, top = dy)
            scale(scaleX = scale, scaleY = scale, pivot = Offset.Zero)
        }) {
            drawPath(paths[0], color = activeFur)
            drawPath(paths[1], color = Color.White)
            withTransform({
                rotate(degrees = whiskerAngle, pivot = Offset(70f, 68f))
            }) {
                drawPath(
                    paths[2],
                    color = activeFur,
                    style = Stroke(width = 7f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
            }
            if (showEyesAndFx) {
                drawPath(
                    paths[3],
                    color = activeInk,
                    style = Stroke(width = 5f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
            }
        }
    }
}

/**
 * Dynamic Bunch header logo combining the color-scheme kitty mascot + white wordmark.
 */
@Composable
fun BunchLogoWordmark(
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        BunchKittyMascot(
            modifier = Modifier
                .height(38.dp)
                .width(46.dp),
            animateWhiskers = false,
            showEyesAndFx = true,
        )
        BunchWordmarkText(
            modifier = Modifier.height(26.5.dp),
            tint = Color.White,
        )
    }
}

/**
 * Cropped "Bunch" text-only wordmark tinted for headers and splash screen.
 */
@Composable
fun BunchWordmarkText(
    modifier: Modifier = Modifier,
    tint: Color = Color.White,
) {
    Image(
        painter = painterResource(id = R.drawable.bunch_wordmark_text),
        contentDescription = "Bunch",
        contentScale = ContentScale.Fit,
        colorFilter = ColorFilter.tint(tint),
        modifier = modifier,
    )
}
