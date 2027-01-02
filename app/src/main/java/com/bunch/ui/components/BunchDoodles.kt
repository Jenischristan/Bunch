package com.bunch.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.asAndroidBitmap
import com.bunch.ui.theme.BunchTheme
import com.bunch.ui.theme.ChatDoodleStyle



internal val DANGER_ACTION_REGEX = Regex("^(Block|Report|Delete|Log out|Remove|Leave)\\b")

internal data class DoodleItem(val tx: Float, val ty: Float, val rot: Float, val s: Float, val path: Path)

internal fun buildDoodleTile(style: ChatDoodleStyle): List<DoodleItem> {
    val plus = PathParser().parsePathString("M-2 0h4M0-2v4").toPath()
    val pluses = listOf(60f, 120f, 180f, 240f).flatMap { x ->
        listOf(60f, 120f, 180f, 240f).map { y ->
            DoodleItem(x, y, 0f, 1f, plus)
        }
    }
    return when (style) {
        ChatDoodleStyle.CATS -> {
            val catA = PathParser().parsePathString("M-18-4V-22l11 8q7-3 14 0l11-8v18c0 24-36 24-36 0zM-8-3v3M8-3v3M-3 6l3 3 3-3M-16 4l-9-1M-15 10l-9 3M16 4l9-1M15 10l9 3").toPath()
            val paw = PathParser().parsePathString("M-8 8c-6-16 22-16 16 0q-8 9-16 0zM-12-4v1M-5-11v1M5-11v1M12-4v1").toPath()
            val loaf = PathParser().parsePathString("M-22 8c-4-26 40-34 46-4 4 20-30 26-44 8M-22 8l-2-16 9 6 9-6 1 15c-1 10-16 10-17 1M-18 6q2 2 4 0M-11 6q2 2 4 0M24 4c2 18-20 20-34 16").toPath()
            val sitCat = PathParser().parsePathString("M-12-8v-16l7 6h10l7-6v16c0 14-24 14-24 0zM-9 2c-14 12-14 22-6 23h30c8-1 6-12-9-23M-5-10v2M5-10v2M-4 25v-8M4 25v-8M15 24c14 2 13-18 5-15").toPath()
            val happyCat = PathParser().parsePathString("M-18-4V-22l11 8q7-3 14 0l11-8v18c0 24-36 24-36 0zM-11-2q3-4 6 0M5-2q3-4 6 0M-6 7q3 4 6 0q3 4 6 0").toPath()
            val fish = PathParser().parsePathString("M-14 0q14-16 28 0-14 16-28 0l-9-9V9zM8-2v1").toPath()
            val yarn = PathParser().parsePathString("M0-14a14 14 0 1 0 .1 0M-11-9Q6-7 13 6M-14 0q12 0 18 14M-4-13q14 6 18 14M0 14q10 10 22 2").toPath()
            val heart = PathParser().parsePathString("M0 10c-22-14-8-28 0-16 8-12 22 2 0 16z").toPath()
            val boxCat = PathParser().parsePathString("M-19 2h38v22h-38zM-19 2l-6-8M19 2l6-8M-11 2v-19l7 6h8l7-6V2M-4-6v1M4-6v1M-2-1l2 1 2-1").toPath()
            listOf(
                DoodleItem(30f, 30f, -12f, 1f, catA),
                DoodleItem(95f, 35f, 13f, 0.85f, paw),
                DoodleItem(165f, 30f, 8f, 0.95f, loaf),
                DoodleItem(245f, 35f, -7f, 0.95f, sitCat),
                DoodleItem(45f, 105f, -10f, 0.85f, fish),
                DoodleItem(120f, 100f, 10f, 0.95f, happyCat),
                DoodleItem(200f, 105f, 8f, 0.8f, yarn),
                DoodleItem(265f, 100f, 0f, 0.8f, heart),
                DoodleItem(40f, 180f, -8f, 0.95f, boxCat),
                DoodleItem(115f, 175f, 12f, 0.8f, paw),
                DoodleItem(185f, 180f, -10f, 0.9f, catA),
                DoodleItem(255f, 180f, 6f, 0.85f, fish),
                DoodleItem(40f, 255f, 0f, 0.8f, heart),
                DoodleItem(115f, 250f, -8f, 0.95f, loaf),
                DoodleItem(195f, 255f, 12f, 0.85f, yarn),
                DoodleItem(260f, 250f, -6f, 0.9f, happyCat),
            ) + pluses
        }
        ChatDoodleStyle.ANIMALS -> {
            val bear = PathParser().parsePathString("M-16 0a16 14 0 1 0 32 0a16 14 0 1 0 -32 0M-14-10a6 6 0 1 0 10-4M14-10a6 6 0 1 0 -10-4M-6-2v2M6-2v2M-2 5h4M0 5v3").toPath()
            val bird = PathParser().parsePathString("M-16 4q8-18 24-10q8 4 10-2l-6 10q-10 14-28 2zM-16 4l-8 6M6-2v1M12-2l6 2-5 3").toPath()
            val fish = PathParser().parsePathString("M-14 0q14-16 28 0-14 16-28 0l-9-9V9zM8-2v1").toPath()
            val paw = PathParser().parsePathString("M-8 8c-6-16 22-16 16 0q-8 9-16 0zM-12-4v1M-5-11v1M5-11v1M12-4v1").toPath()
            val leaf = PathParser().parsePathString("M-14 12Q-12-14 14-12Q12 14-14 12zM-14 12L8-6M-4 2l6 2M0-2l-2-6").toPath()
            val bunny = PathParser().parsePathString("M-12 4a12 10 0 1 0 24 0a12 10 0 1 0 -24 0M-8-4q-6-18 0-18q4 0 4 16M8-4q6-18 0-18q-4 0-4 16M-4 2v2M4 2v2M0 7h2").toPath()
            val butterfly = PathParser().parsePathString("M0-10v22M0 0q-18-16-14 4q2 10 14 2M0 0q18-16 14 4q-2 10-14 2").toPath()
            listOf(
                DoodleItem(38f, 38f, -10f, 0.95f, bear),
                DoodleItem(120f, 35f, 12f, 0.95f, bird),
                DoodleItem(205f, 40f, -8f, 0.95f, bunny),
                DoodleItem(270f, 42f, 14f, 0.85f, leaf),
                DoodleItem(45f, 115f, 10f, 0.9f, fish),
                DoodleItem(130f, 110f, -12f, 0.9f, paw),
                DoodleItem(215f, 115f, 8f, 0.95f, butterfly),
                DoodleItem(45f, 190f, -14f, 0.9f, leaf),
                DoodleItem(125f, 190f, 8f, 0.95f, bunny),
                DoodleItem(205f, 190f, -10f, 0.9f, bear),
                DoodleItem(270f, 195f, 10f, 0.85f, bird),
                DoodleItem(45f, 262f, 12f, 0.95f, butterfly),
                DoodleItem(130f, 260f, -6f, 0.9f, fish),
                DoodleItem(215f, 262f, 14f, 0.9f, paw),
            ) + pluses
        }
        ChatDoodleStyle.TECH -> {
            val chip = PathParser().parsePathString("M-12-12h24v24h-24zM-6-6h12v12h-12zM-8-12v-5M0-12v-5M8-12v-5M-8 12v5M0 12v5M8 12v5M-12-8h-5M-12 0h-5M-12 8h-5M12-8h5M12 0h5M12 8h5").toPath()
            val code = PathParser().parsePathString("M-10-10l-9 10 9 10M10-10l9 10-9 10M3-12l-6 24").toPath()
            val wifi = PathParser().parsePathString("M-16-4q16-14 32 0M-10 3q10-9 20 0M-4 9q4-4 8 0M0 14v1").toPath()
            val bolt = PathParser().parsePathString("M2-16L-10 2h9l-3 14L10-2H1z").toPath()
            val phone = PathParser().parsePathString("M-9-16h18v32h-18zM-9 10h18M-2 13h4").toPath()
            val node = PathParser().parsePathString("M-14 0h10M4 0h10M0-14v10M0 4v10M-4 0a4 4 0 1 0 8 0a4 4 0 1 0 -8 0").toPath()
            listOf(
                DoodleItem(40f, 38f, -6f, 0.95f, chip),
                DoodleItem(128f, 36f, 10f, 0.95f, code),
                DoodleItem(218f, 40f, -8f, 0.9f, wifi),
                DoodleItem(275f, 95f, 12f, 0.9f, bolt),
                DoodleItem(48f, 115f, 12f, 0.9f, bolt),
                DoodleItem(132f, 112f, -10f, 0.9f, phone),
                DoodleItem(212f, 118f, 6f, 0.95f, node),
                DoodleItem(40f, 190f, -10f, 0.95f, code),
                DoodleItem(122f, 192f, 6f, 0.95f, chip),
                DoodleItem(210f, 190f, -12f, 0.9f, phone),
                DoodleItem(272f, 195f, 10f, 0.85f, wifi),
                DoodleItem(45f, 260f, 8f, 0.95f, wifi),
                DoodleItem(130f, 258f, -8f, 0.95f, node),
                DoodleItem(215f, 260f, 12f, 0.9f, bolt),
            ) + pluses
        }
        ChatDoodleStyle.SPACE -> {
            val planet = PathParser().parsePathString("M-11 0a11 11 0 1 0 22 0a11 11 0 1 0 -22 0M-20 5Q0 14 20-5").toPath()
            val moon = PathParser().parsePathString("M6-14a14 14 0 1 0 10 22a11 11 0 1 1 -10-22z").toPath()
            val rocket = PathParser().parsePathString("M0-18q10 10 8 24h-16q-2-14 8-24zM-8 6l-7 8h7M8 6l7 8h-7M-3-4a3 3 0 1 0 6 0a3 3 0 1 0 -6 0M-3 10l3 8 3-8").toPath()
            val star = PathParser().parsePathString("M0-14L4-4L14 0L4 4L0 14L-4 4L-14 0L-4-4z").toPath()
            val comet = PathParser().parsePathString("M6-6a6 6 0 1 0 8 8a6 6 0 1 0 -8-8M4 2l-18 10M0-2l-14 4M6 6l-8 10").toPath()
            val orbit = PathParser().parsePathString("M-16 0a16 7 0 1 0 32 0a16 7 0 1 0 -32 0M-3-12l3-3 3 3M0-15v30").toPath()
            listOf(
                DoodleItem(42f, 40f, -18f, 0.95f, planet),
                DoodleItem(128f, 36f, 12f, 0.9f, moon),
                DoodleItem(218f, 42f, 22f, 0.95f, rocket),
                DoodleItem(275f, 105f, 0f, 0.75f, star),
                DoodleItem(48f, 118f, 8f, 0.85f, star),
                DoodleItem(132f, 115f, -12f, 0.95f, comet),
                DoodleItem(212f, 120f, 16f, 0.9f, orbit),
                DoodleItem(42f, 192f, 20f, 0.95f, rocket),
                DoodleItem(125f, 190f, -10f, 0.85f, star),
                DoodleItem(210f, 192f, -18f, 0.95f, planet),
                DoodleItem(272f, 198f, 12f, 0.85f, moon),
                DoodleItem(48f, 262f, -10f, 0.9f, moon),
                DoodleItem(132f, 260f, 14f, 0.9f, orbit),
                DoodleItem(218f, 260f, -8f, 0.9f, comet),
            ) + pluses
        }
        ChatDoodleStyle.MINIMAL -> {
            val dot = PathParser().parsePathString("M-2.5 0a2.5 2.5 0 1 0 5 0a2.5 2.5 0 1 0 -5 0").toPath()
            val ring = PathParser().parsePathString("M-6 0a6 6 0 1 0 12 0a6 6 0 1 0 -12 0").toPath()
            val wave = PathParser().parsePathString("M-16 0q8-8 16 0t16 0").toPath()
            listOf(
                DoodleItem(36f, 36f, 0f, 1f, dot),
                DoodleItem(112f, 44f, 0f, 0.9f, ring),
                DoodleItem(198f, 38f, 0f, 1f, wave),
                DoodleItem(268f, 46f, 0f, 1f, dot),
                DoodleItem(54f, 112f, 0f, 1f, wave),
                DoodleItem(142f, 108f, 0f, 1f, dot),
                DoodleItem(228f, 116f, 0f, 0.9f, ring),
                DoodleItem(42f, 188f, 0f, 0.9f, ring),
                DoodleItem(124f, 186f, 0f, 1f, wave),
                DoodleItem(212f, 194f, 0f, 1f, dot),
                DoodleItem(272f, 188f, 0f, 0.9f, ring),
                DoodleItem(52f, 260f, 0f, 1f, dot),
                DoodleItem(140f, 258f, 0f, 0.9f, ring),
                DoodleItem(228f, 262f, 0f, 1f, wave),
            )
        }
    }
}

private val DOODLE_TILE_CACHE = java.util.concurrent.ConcurrentHashMap<ChatDoodleStyle, List<DoodleItem>>()

internal fun cachedDoodleTile(style: ChatDoodleStyle): List<DoodleItem> =
    DOODLE_TILE_CACHE.getOrPut(style) { buildDoodleTile(style) }

/**
 * Cached repeating doodle wallpaper supporting 5 selectable styles. Pre-renders one tile
 * into a repeating BitmapShader inside drawWithCache so redraws cost a single GPU rect draw.
 */
@Composable
fun ChatDoodleBackground(
    tint: Color,
    modifier: Modifier = Modifier,
    styleLabel: String = "Classic Cats",
) {
    val style = remember(styleLabel) { ChatDoodleStyle.fromLabel(styleLabel) }
    val tilePaths = remember(style) { cachedDoodleTile(style) }

    Spacer(
        modifier = modifier
            .fillMaxSize()
            .drawWithCache {
                val tilePx = 290.dp.toPx()
                val tilePxInt = tilePx.toInt().coerceAtLeast(1)
                val unit = tilePxInt / 300f
                val stroke = Stroke(
                    width = (if (style == ChatDoodleStyle.MINIMAL) 1.5f else 1.7f) * unit,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                )
                val doodleColor = tint.copy(alpha = if (style == ChatDoodleStyle.MINIMAL) 0.08f else 0.11f)
                val shaderBrush = try {
                    val tileBitmap = androidx.compose.ui.graphics.ImageBitmap(tilePxInt, tilePxInt)
                    val tileCanvas = androidx.compose.ui.graphics.Canvas(tileBitmap)
                    val tileDrawScope = androidx.compose.ui.graphics.drawscope.CanvasDrawScope()
                    tileDrawScope.draw(
                        density = this,
                        layoutDirection = layoutDirection,
                        canvas = tileCanvas,
                        size = androidx.compose.ui.geometry.Size(tilePxInt.toFloat(), tilePxInt.toFloat()),
                    ) {
                        for (i in tilePaths.indices) {
                            val item = tilePaths[i]
                            withTransform({
                                translate(left = item.tx * unit, top = item.ty * unit)
                                rotate(degrees = item.rot, pivot = Offset.Zero)
                                scale(scaleX = item.s * unit, scaleY = item.s * unit, pivot = Offset.Zero)
                            }) {
                                drawPath(item.path, color = doodleColor, style = stroke)
                            }
                        }
                    }
                    val shader = android.graphics.BitmapShader(
                        tileBitmap.asAndroidBitmap(),
                        android.graphics.Shader.TileMode.REPEAT,
                        android.graphics.Shader.TileMode.REPEAT,
                    )
                    androidx.compose.ui.graphics.ShaderBrush(shader)
                } catch (_: OutOfMemoryError) {
                    null
                }
                if (shaderBrush != null) {
                    onDrawBehind {
                        drawRect(brush = shaderBrush)
                    }
                } else {
                    val cols = (size.width / tilePx).toInt() + 1
                    val rows = (size.height / tilePx).toInt() + 1
                    onDrawBehind {
                        for (r in 0..rows) {
                            val oy = r * tilePx
                            for (c in 0..cols) {
                                val ox = c * tilePx
                                for (i in tilePaths.indices) {
                                    val item = tilePaths[i]
                                    withTransform({
                                        translate(left = ox + item.tx * unit, top = oy + item.ty * unit)
                                        rotate(degrees = item.rot, pivot = Offset.Zero)
                                        scale(scaleX = item.s * unit, scaleY = item.s * unit, pivot = Offset.Zero)
                                    }) {
                                        drawPath(item.path, color = doodleColor, style = stroke)
                                    }
                                }
                            }
                        }
                    }
                }
            },
    )
}

@Composable
fun DoodlePreviewCard(
    style: ChatDoodleStyle,
    modifier: Modifier = Modifier,
) {
    val colors = BunchTheme.colors
    val tilePaths = remember(style) { cachedDoodleTile(style) }
    Box(
        modifier = modifier
            .background(if (colors.isDark) colors.bg else colors.fill)
            .drawWithCache {
                val unit = minOf(size.width, size.height) / 170f
                val stroke = Stroke(
                    width = 1.6f * unit,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                )
                val doodleColor = colors.ink.copy(alpha = 0.24f)
                val previewCount = minOf(9, tilePaths.size)
                onDrawBehind {
                    for (i in 0 until previewCount) {
                        val item = tilePaths[i]
                        withTransform({
                            translate(left = item.tx * unit * 0.72f, top = item.ty * unit * 0.72f)
                            rotate(degrees = item.rot, pivot = Offset.Zero)
                            scale(scaleX = item.s * unit * 0.72f, scaleY = item.s * unit * 0.72f, pivot = Offset.Zero)
                        }) {
                            drawPath(item.path, color = doodleColor, style = stroke)
                        }
                    }
                }
            },
    )
}

/**
 * Centered fallback initial letter eliminating Android font padding drift.
 */
