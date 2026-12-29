package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.example.ui.theme.BunchTheme
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import androidx.compose.runtime.setValue

enum class BunchCatAnim(val label: String, val durationMs: Int) {
    RUNNING("Running", 700),
    ROLLING("Rolling", 3500),
    SLEEPING("Sleeping", 3200),
    LOVE_JUMP("Star jump", 1700),
}

private val StarGold = Color(0xFFFFC93C)
private val BubbleCyan = Color(0xFFCDF4FB)

private val WhiskerStroke = Stroke(width = 7f, cap = StrokeCap.Round, join = StrokeJoin.Round)
private val HappyFaceStroke = Stroke(width = 5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
private val DizzyFaceStroke = Stroke(width = 3.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
private val GroundStroke = Stroke(width = 4f, cap = StrokeCap.Round, join = StrokeJoin.Round)
private val ArcStroke = Stroke(width = 4f, cap = StrokeCap.Round, join = StrokeJoin.Round)
private val BubbleStroke = Stroke(width = 1.5f)
private val ZStroke = Stroke(width = 3.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
private val StarStroke = Stroke(width = 1.8f, cap = StrokeCap.Round, join = StrokeJoin.Round)
private val GroundDashX = listOf(0f, 80f, 160f)

private fun smoothKeys(t: Float, points: List<Pair<Float, Float>>): Float {
    for (i in 1 until points.size) {
        val (a, va) = points[i - 1]
        val (b, vb) = points[i]
        if (t <= b) {
            val u = ((t - a) / (b - a)).coerceIn(0f, 1f)
            return va + (vb - va) * u * u * (3f - 2f * u)
        }
    }
    return points.last().second
}

private class CatAnimPaths {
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
    val happyFace = Path().apply {
        moveTo(37f, 69f)
        quadraticTo(45f, 54f, 59f, 65f)
        moveTo(87f, 59f)
        quadraticTo(100f, 45f, 108f, 60f)
        moveTo(62f, 71f)
        quadraticTo(67f, 80f, 73f, 71f)
        quadraticTo(80f, 78f, 85f, 68f)
    }
    val sleepFace = Path().apply {
        moveTo(37f, 61f)
        quadraticTo(48f, 70f, 59f, 60f)
        moveTo(87f, 56f)
        quadraticTo(98f, 64f, 108f, 53f)
        moveTo(62f, 71f)
        quadraticTo(67f, 80f, 73f, 71f)
        quadraticTo(80f, 78f, 85f, 68f)
    }
    val dizzyFace = Path().apply {
        addSpiral(47f, 61f)
        addSpiral(96f, 56f)
        moveTo(62f, 78f)
        quadraticTo(68f, 70f, 73f, 76f)
        quadraticTo(79f, 82f, 85f, 74f)
    }
    val rollArcTop = Path().apply {
        moveTo(40f, 70f)
        quadraticTo(52f, 40f, 84f, 34f)
    }
    val rollArcBottom = Path().apply {
        moveTo(160f, 138f)
        quadraticTo(148f, 166f, 116f, 172f)
    }
    val sparkleStar = Path().apply {
        val r = 12f
        moveTo(0f, -r)
        quadraticTo(0f, 0f, r, 0f)
        quadraticTo(0f, 0f, 0f, r)
        quadraticTo(0f, 0f, -r, 0f)
        quadraticTo(0f, 0f, 0f, -r)
        close()
    }

    private fun Path.addSpiral(cx: Float, cy: Float) {
        // Matches SVG spiral(x,y): a2 2, a4 4, a6 6, a8 8 alternating semicircles
        val radii = listOf(2f to 1f, 4f to -1f, 6f to 1f, 8f to -1f)
        var x = cx
        moveTo(x, cy)
        for ((r, dir) in radii) {
            val endX = x + dir * 2f * r
            val midX = (x + endX) / 2f
            val cpY = cy - dir * r * 1.25f
            quadraticTo(midX, cpY, endX, cy)
            x = endX
        }
    }
}

private val RollAngles = listOf(
    0f to 0f,
    0.1f to -18f,
    0.2f to 20f,
    0.3f to -30f,
    0.38f to -38f,
    0.6f to 372f,
    0.68f to 353f,
    0.75f to 360f,
    1f to 360f,
)

private val RollXs = listOf(
    0f to 0f,
    0.1f to -7f,
    0.2f to 8f,
    0.3f to -13f,
    0.38f to -30f,
    0.6f to 22f,
    0.82f to 22f,
    1f to 0f,
)

private val LoveJumpY = listOf(
    0f to 0f,
    0.16f to 0f,
    0.45f to -46f,
    0.74f to 0f,
    1f to 0f,
)

private val LoveJumpSq = listOf(
    0f to 0f,
    0.14f to 0.2f,
    0.26f to -0.1f,
    0.45f to 0f,
    0.66f to -0.1f,
    0.78f to 0.22f,
    0.9f to -0.05f,
    1f to 0f,
)

private data class JumpStarSpec(
    val dx: Float,
    val dy: Float,
    val baseScale: Float,
    val phaseOffset: Float,
    val spinDeg: Float,
)

private val JumpStarSpecs = listOf(
    JumpStarSpec(dx = -64f, dy = -26f, baseScale = 0.85f, phaseOffset = 0.00f, spinDeg = -28f),
    JumpStarSpec(dx = 64f, dy = -32f, baseScale = 0.90f, phaseOffset = 0.03f, spinDeg = 32f),
    JumpStarSpec(dx = -40f, dy = -60f, baseScale = 0.72f, phaseOffset = 0.06f, spinDeg = 22f),
    JumpStarSpec(dx = 44f, dy = -64f, baseScale = 0.78f, phaseOffset = 0.09f, spinDeg = -24f),
    JumpStarSpec(dx = 0f, dy = -76f, baseScale = 1.05f, phaseOffset = 0.12f, spinDeg = 18f),
    JumpStarSpec(dx = -70f, dy = -48f, baseScale = 0.45f, phaseOffset = 0.15f, spinDeg = -40f),
    JumpStarSpec(dx = 70f, dy = -54f, baseScale = 0.48f, phaseOffset = 0.17f, spinDeg = 42f),
)

/**
 * Animated Bunch kitty mascot matching the HTML `<bunch-cat>` animations:
 * running, rolling, sleeping, and love-jump. Colors follow the active theme.
 */
@Composable
fun BunchAnimatedCat(
    anim: BunchCatAnim,
    modifier: Modifier = Modifier,
    furColor: Color? = null,
    inkColor: Color? = null,
    fxColor: Color? = null,
) {
    val colors = BunchTheme.colors
    val activeFur = furColor ?: colors.catFur
    val activeInk = inkColor ?: colors.catInk
    val activeFx = fxColor ?: colors.soft
    val paths = remember { CatAnimPaths() }

    val transition = rememberInfiniteTransition(label = "bunch_cat_${anim.name}")
    val t by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = anim.durationMs, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "bunch_cat_t",
    )

    val tempPath = remember { Path() }

    Canvas(
        modifier = modifier.semantics { contentDescription = "Bunch cat ${anim.label.lowercase()}" }
    ) {
        val scale = min(size.width / 200f, size.height / 200f)
        val dx = (size.width - 200f * scale) / 2f
        val dy = (size.height - 200f * scale) / 2f

        withTransform({
            translate(left = dx, top = dy)
            scale(scaleX = scale, scaleY = scale, pivot = Offset.Zero)
        }) {
            when (anim) {
                BunchCatAnim.RUNNING -> drawRunning(t, paths, activeFur, activeInk, activeFx)
                BunchCatAnim.ROLLING -> drawRolling(t, paths, tempPath, activeFur, activeInk, activeFx)
                BunchCatAnim.SLEEPING -> drawSleeping(t, paths, tempPath, activeFur, activeInk, activeFx)
                BunchCatAnim.LOVE_JUMP -> drawLoveJump(t, paths, activeFur, activeInk, activeFx)
            }
        }
    }
}

private fun DrawScope.drawCatPose(
    paths: CatAnimPaths,
    x: Float,
    y: Float,
    rotationDeg: Float = 0f,
    sx: Float = 1f,
    sy: Float = 1f,
    face: String = "happy",
    furColor: Color,
    inkColor: Color,
) {
    withTransform({
        translate(left = x, top = y)
        rotate(degrees = rotationDeg, pivot = Offset.Zero)
        scale(scaleX = 0.82f * sx, scaleY = 0.82f * sy, pivot = Offset.Zero)
        translate(left = -70.5f, top = -51.5f)
    }) {
        drawPath(paths.body, color = furColor)
        drawPath(paths.innerEars, color = Color.White)
        drawPath(paths.whiskers, color = furColor, style = WhiskerStroke)
        val facePath = when (face) {
            "sleep" -> paths.sleepFace
            "dizzy" -> paths.dizzyFace
            else -> paths.happyFace
        }
        drawPath(
            facePath,
            color = inkColor,
            style = if (face == "dizzy") DizzyFaceStroke else HappyFaceStroke,
        )
    }
}

private fun DrawScope.drawShadow(cx: Float, rx: Float, color: Color = Color.Black) {
    drawOval(
        color = color.copy(alpha = 0.18f),
        topLeft = Offset(cx - rx, 160f - 6f),
        size = Size(rx * 2f, 12f),
    )
}

private fun DrawScope.drawRunning(
    t: Float,
    paths: CatAnimPaths,
    furColor: Color,
    inkColor: Color,
    fxColor: Color,
) {
    val twoPi = (2.0 * PI).toFloat()
    val h = abs(sin(twoPi * t))
    val sq = (1f - h).pow(3)

    // Ground dashes
    for (i in GroundDashX.indices) {
        val px = (((GroundDashX[i] - t * 240f) % 240f) + 240f) % 240f - 20f
        drawLine(
            color = fxColor.copy(alpha = 0.45f),
            start = Offset(px, 168f),
            end = Offset(px + 18f, 168f),
            strokeWidth = GroundStroke.width,
            cap = StrokeCap.Round,
        )
    }

    // Wind lines
    listOf(72f, 104f, 132f).forEachIndexed { i, y ->
        val p = (t * 2f + i / 3f) % 1f
        val startX = 42f - p * 34f
        drawLine(
            color = fxColor.copy(alpha = (1f - p).coerceIn(0f, 1f)),
            start = Offset(startX, y),
            end = Offset(startX - 20f * (1f - p), y),
            strokeWidth = GroundStroke.width,
            cap = StrokeCap.Round,
        )
    }

    // Dust puffs
    for (i in 0 until 3) {
        val p = (t * 2f + i / 3f) % 1f
        drawCircle(
            color = fxColor.copy(alpha = (0.35f * (1f - p)).coerceIn(0f, 1f)),
            radius = 3f + p * 7f,
            center = Offset(66f - p * 52f, 156f - p * 14f),
        )
    }

    drawShadow(cx = 108f, rx = 44f - h * 14f)
    drawCatPose(
        paths = paths,
        x = 108f,
        y = 120f - h * 26f + sq * 5f,
        rotationDeg = 8f + 4f * sin(4f * PI.toFloat() * t),
        sx = 1f + 0.14f * sq - 0.04f * h,
        sy = 1f - 0.14f * sq + 0.06f * h,
        face = "happy",
        furColor = furColor,
        inkColor = inkColor,
    )
}

private fun DrawScope.drawRolling(
    t: Float,
    paths: CatAnimPaths,
    starPath: Path,
    furColor: Color,
    inkColor: Color,
    fxColor: Color,
) {
    val rot = smoothKeys(t, RollAngles)
    val x = 100f + smoothKeys(t, RollXs)
    val hop = if (t > 0.38f && t < 0.6f) sin(PI.toFloat() * (t - 0.38f) / 0.22f) * 24f else 0f
    val dizzy = t > 0.6f && t < 0.88f

    drawShadow(cx = x, rx = 42f - hop * 0.4f)
    drawCatPose(
        paths = paths,
        x = x,
        y = 115f - hop,
        rotationDeg = rot,
        face = if (dizzy) "dizzy" else "happy",
        furColor = furColor,
        inkColor = inkColor,
    )

    if (t > 0.42f && t < 0.58f) {
        drawPath(paths.rollArcTop, color = fxColor.copy(alpha = 0.7f), style = ArcStroke)
        drawPath(paths.rollArcBottom, color = fxColor.copy(alpha = 0.7f), style = ArcStroke)
    }

    if (dizzy) {
        for (i in 0 until 3) {
            val a = t * 22f + i * 2.09f
            val sx = x + 38f * cos(a)
            val sy = 62f + 9f * sin(a)
            val r = 7f
            starPath.rewind()
            starPath.moveTo(sx, sy - r)
            starPath.quadraticTo(sx, sy, sx + r, sy)
            starPath.quadraticTo(sx, sy, sx, sy + r)
            starPath.quadraticTo(sx, sy, sx - r, sy)
            starPath.quadraticTo(sx, sy, sx, sy - r)
            starPath.close()
            drawPath(starPath, color = StarGold)
        }
    }
}

private fun DrawScope.drawSleeping(
    t: Float,
    paths: CatAnimPaths,
    zPath: Path,
    furColor: Color,
    inkColor: Color,
    fxColor: Color,
) {
    val b = sin((2.0 * PI).toFloat() * t)
    val q = 4f + 11f * (b + 1f) / 2f

    drawShadow(cx = 100f, rx = 50f + b * 2f)
    drawCatPose(
        paths = paths,
        x = 100f,
        y = 118f - b * 2.5f,
        rotationDeg = -7f,
        sx = 1f - b * 0.02f,
        sy = 1f + b * 0.05f,
        face = "sleep",
        furColor = furColor,
        inkColor = inkColor,
    )

    // Sleep bubble
    val bubbleCenter = Offset(112f + q * 0.6f, 128f + q * 0.35f)
    drawCircle(
        color = BubbleCyan.copy(alpha = 0.55f),
        radius = q,
        center = bubbleCenter,
    )
    drawCircle(
        color = Color.White,
        radius = q,
        center = bubbleCenter,
        style = BubbleStroke,
    )

    // Rising Zs
    for (i in 0 until 3) {
        val p = (t + i / 3f) % 1f
        val s = 5f + p * 9f
        val zx = 140f + p * 30f + sin(p * 9f) * 5f
        val zy = 80f - p * 62f
        val alpha = sin(PI.toFloat() * p).coerceIn(0f, 1f)
        zPath.rewind()
        zPath.moveTo(zx, zy)
        zPath.lineTo(zx + s, zy)
        zPath.lineTo(zx, zy + s)
        zPath.lineTo(zx + s, zy + s)
        drawPath(zPath, color = fxColor.copy(alpha = alpha), style = ZStroke)
    }
}

private fun DrawScope.drawLoveJump(
    t: Float,
    paths: CatAnimPaths,
    furColor: Color,
    inkColor: Color,
    fxColor: Color,
) {
    val y = smoothKeys(t, LoveJumpY)
    val sq = smoothKeys(t, LoveJumpSq)

    for (i in JumpStarSpecs.indices) {
        val star = JumpStarSpecs[i]
        val p = (t - 0.28f - star.phaseOffset + 1f) % 1f
        if (p < 0.62f) {
            val k = star.baseScale * (0.45f + p * 0.7f)
            val alpha = min(1f, (0.62f - p) * 2.8f).coerceIn(0f, 1f)
            withTransform({
                translate(
                    left = 100f + star.dx * (0.48f + p * 0.95f),
                    top = 108f + star.dy * (0.48f + p * 0.95f),
                )
                rotate(degrees = star.spinDeg * p, pivot = Offset.Zero)
                scale(scaleX = k, scaleY = k, pivot = Offset.Zero)
            }) {
                drawPath(paths.sparkleStar, color = Color.White.copy(alpha = alpha))
                drawPath(
                    paths.sparkleStar,
                    color = fxColor.copy(alpha = alpha * 0.22f),
                    style = StarStroke,
                )
            }
        }
    }

    drawShadow(cx = 100f, rx = 48f + y * 0.35f)
    drawCatPose(
        paths = paths,
        x = 100f,
        y = 116f + y + sq * 34f,
        sx = 1f + sq * 0.8f,
        sy = 1f - sq,
        face = "happy",
        furColor = furColor,
        inkColor = inkColor,
    )
}
