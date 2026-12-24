package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.BunchFormatting
import com.example.data.DialogState
import com.example.data.MainTab
import com.example.ui.theme.BunchTheme
import com.example.ui.theme.HankenGrotesk
import com.example.ui.theme.LagoonMint
import com.example.ui.theme.LagoonTop
import com.example.ui.theme.avatarColorsFor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Exact Bunch Kitty mascot from the HTML file, with animated whisker wiggle.
 */
@Composable
fun BunchKittyMascot(
    modifier: Modifier = Modifier,
    animateWhiskers: Boolean = true,
    showEyesAndFx: Boolean = true,
    backgroundColor: Color? = null,
) {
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
        remember { mutableStateOf(0f) }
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
            drawPath(paths[0], color = LagoonMint)
            drawPath(paths[1], color = Color.White)
            withTransform({
                rotate(degrees = whiskerAngle, pivot = Offset(70f, 68f))
            }) {
                drawPath(
                    paths[2],
                    color = LagoonMint,
                    style = Stroke(width = 7f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
            }
            if (showEyesAndFx) {
                drawPath(
                    paths[3],
                    color = Color(0xFF00343F),
                    style = Stroke(width = 5f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
            }
        }
    }
}

/**
 * Exact full-color Bunch Lagoon header logo PNG (mint kitty + white wordmark) from the HTML reference.
 */
@Composable
fun BunchLogoWordmark(
    modifier: Modifier = Modifier,
) {
    Image(
        painter = painterResource(id = R.drawable.bunch_wordmark),
        contentDescription = "Bunch",
        contentScale = ContentScale.Fit,
        modifier = modifier,
    )
}

/**
 * Cropped "Bunch" text-only wordmark (357x102, x=154..511) tinted for the splash screen,
 * matching the HTML SVG alpha mask.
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

/**
 * Exact repeating doodle wallpaper from `.chat::before` masked at 0.11 opacity in ink color.
 */
@Composable
fun ChatDoodleBackground(
    tint: Color,
    modifier: Modifier = Modifier,
) {
    val tilePaths = remember {
        data class DoodleItem(val tx: Float, val ty: Float, val rot: Float, val s: Float, val path: Path)
        val catA = PathParser().parsePathString("M-18-4V-22l11 8q7-3 14 0l11-8v18c0 24-36 24-36 0zM-8-3v3M8-3v3M-3 6l3 3 3-3M-16 4l-9-1M-15 10l-9 3M16 4l9-1M15 10l9 3").toPath()
        val paw = PathParser().parsePathString("M-8 8c-6-16 22-16 16 0q-8 9-16 0zM-12-4v1M-5-11v1M5-11v1M12-4v1").toPath()
        val loaf = PathParser().parsePathString("M-22 8c-4-26 40-34 46-4 4 20-30 26-44 8M-22 8l-2-16 9 6 9-6 1 15c-1 10-16 10-17 1M-18 6q2 2 4 0M-11 6q2 2 4 0M24 4c2 18-20 20-34 16").toPath()
        val sitCat = PathParser().parsePathString("M-12-8v-16l7 6h10l7-6v16c0 14-24 14-24 0zM-9 2c-14 12-14 22-6 23h30c8-1 6-12-9-23M-5-10v2M5-10v2M-4 25v-8M4 25v-8M15 24c14 2 13-18 5-15").toPath()
        val happyCat = PathParser().parsePathString("M-18-4V-22l11 8q7-3 14 0l11-8v18c0 24-36 24-36 0zM-11-2q3-4 6 0M5-2q3-4 6 0M-6 7q3 4 6 0q3 4 6 0").toPath()
        val fish = PathParser().parsePathString("M-14 0q14-16 28 0-14 16-28 0l-9-9V9zM8-2v1").toPath()
        val tallCat = PathParser().parsePathString("M-7-10l-3-14 8 7h4l8-7-3 14q3 5-1 10c14 10 14 25 2 25H-8c-12 0-12-15 2-25q-4-5-1-10M8 25c18 4 21-13 11-15").toPath()
        val yarn = PathParser().parsePathString("M0-14a14 14 0 1 0 .1 0M-11-9Q6-7 13 6M-14 0q12 0 18 14M-4-13q14 6 18 14M0 14q10 10 22 2").toPath()
        val peekCat = PathParser().parsePathString("M-22 18c0-20 8-24 16-22l-1-14 8 8h8l8-8-1 16c10 6 8 20-2 20zM0-1h4M11-1h4M6 5l2 2 2-2M-2 18q4-6 8 0q4-6 8 0").toPath()
        val heart = PathParser().parsePathString("M0 10c-22-14-8-28 0-16 8-12 22 2 0 16z").toPath()
        val tableCat = PathParser().parsePathString("M-24 12h48M-14 12q-2-10 2-18l-1-14 9 8H8l9-8-1 14q4 8 2 18M-13 12q4-7 8 0M5 12q4-7 8 0M-5-3v2M5-3v2M-2 3l2 2 2-2").toPath()
        val mouse = PathParser().parsePathString("M-16 8q2-18 20-16 10 2 14 16zM-6-7a5 5 0 1 1 7-3M-16 8q-10 0-8-10M10 2v1").toPath()
        val boxCat = PathParser().parsePathString("M-19 2h38v22h-38zM-19 2l-6-8M19 2l6-8M-11 2v-19l7 6h8l7-6V2M-4-6v1M4-6v1M-2-1l2 1 2-1").toPath()
        val standCat = PathParser().parsePathString("M-18 24V8q0-8 10-8h14l-1-15 7 6h6l6-6-1 17q-1 9-9 10v12h-6V14H-10v10zM-17 4c-10-5-8-22 3-21M12-2v1M18-2v1").toPath()
        val wideCat = PathParser().parsePathString("M-18-4V-22l11 8q7-3 14 0l11-8v18c0 24-36 24-36 0zM-9-2a2 2 0 1 0 .1 0M9-2a2 2 0 1 0 .1 0M0 7a3 3 0 1 0 .1 0M-7-13l2 5M0-14v5M7-13l-2 5").toPath()
        val plus = PathParser().parsePathString("M-2 0h4M0-2v4").toPath()

        val items = listOf(
            DoodleItem(30f, 30f, -12f, 1f, catA),
            DoodleItem(90f, 30f, 13f, 0.8f, paw),
            DoodleItem(150f, 30f, 8f, 1f, loaf),
            DoodleItem(210f, 30f, -7f, 1f, sitCat),
            DoodleItem(270f, 30f, 0f, 1f, happyCat),
            DoodleItem(30f, 90f, -12f, 0.8f, fish),
            DoodleItem(90f, 90f, 13f, 1f, tallCat),
            DoodleItem(150f, 90f, 8f, 0.8f, yarn),
            DoodleItem(210f, 90f, -7f, 1f, peekCat),
            DoodleItem(270f, 90f, 0f, 0.8f, heart),
            DoodleItem(30f, 150f, -12f, 1f, tableCat),
            DoodleItem(90f, 150f, 13f, 0.8f, mouse),
            DoodleItem(150f, 150f, 8f, 1f, boxCat),
            DoodleItem(210f, 150f, -7f, 1f, standCat),
            DoodleItem(270f, 150f, 0f, 1f, wideCat),
            DoodleItem(30f, 210f, -12f, 0.8f, paw),
            DoodleItem(90f, 210f, 13f, 1f, catA),
            DoodleItem(150f, 210f, 8f, 0.8f, fish),
            DoodleItem(210f, 210f, -7f, 1f, loaf),
            DoodleItem(270f, 210f, 0f, 0.8f, yarn),
            DoodleItem(30f, 270f, -12f, 1f, sitCat),
            DoodleItem(90f, 270f, 13f, 0.8f, heart),
            DoodleItem(150f, 270f, 8f, 1f, happyCat),
            DoodleItem(210f, 270f, -7f, 1f, tallCat),
            DoodleItem(270f, 270f, 0f, 1f, peekCat),
        )
        val pluses = listOf(60f, 120f, 180f, 240f).flatMap { x ->
            listOf(60f, 120f, 180f, 240f).map { y ->
                DoodleItem(x, y, 0f, 1f, plus)
            }
        }
        items + pluses
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val tilePx = 290.dp.toPx()
        val unit = tilePx / 300f
        val stroke = Stroke(
            width = 1.7f * unit,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
        )
        val doodleColor = tint.copy(alpha = 0.11f)
        val cols = (size.width / tilePx).toInt() + 1
        val rows = (size.height / tilePx).toInt() + 1
        for (r in 0..rows) {
            for (c in 0..cols) {
                val ox = c * tilePx
                val oy = r * tilePx
                withTransform({ translate(left = ox, top = oy) }) {
                    for (item in tilePaths) {
                        withTransform({
                            translate(left = item.tx * unit, top = item.ty * unit)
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
}

/**
 * Single avatar photo with Coil loading & exact Lagoon initial fallback.
 */
@Composable
fun AvatarPhoto(
    photoRef: String?,
    name: String,
    size: Dp,
    modifier: Modifier = Modifier,
    colorIndex: Int = 0,
    shape: androidx.compose.ui.graphics.Shape = CircleShape,
    forceColors: Pair<Color, Color>? = null,
    fontScale: Float = 1f,
) {
    val colors = BunchTheme.colors
    val (bg, fg) = forceColors ?: avatarColorsFor(colorIndex, colors.isDark)
    val initial = name.firstOrNull()?.uppercaseChar()?.toString() ?: "?"
    val fontSize = (size.value * 0.4f * fontScale).coerceAtLeast(10f).sp

    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(bg),
        contentAlignment = Alignment.Center,
    ) {
        when {
            photoRef == "support" -> {
                BunchKittyMascot(
                    modifier = Modifier.fillMaxSize(),
                    animateWhiskers = false,
                    showEyesAndFx = true,
                    backgroundColor = LagoonTop,
                )
            }
            !photoRef.isNullOrBlank() -> {
                val url = BunchFormatting.px(photoRef)
                SubcomposeAsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(url)
                        .crossfade(true)
                        .build(),
                    contentDescription = name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                    loading = {
                        Text(
                            text = initial,
                            color = fg,
                            fontFamily = HankenGrotesk,
                            fontWeight = FontWeight.Bold,
                            fontSize = fontSize,
                        )
                    },
                    error = {
                        Text(
                            text = initial,
                            color = fg,
                            fontFamily = HankenGrotesk,
                            fontWeight = FontWeight.Bold,
                            fontSize = fontSize,
                        )
                    },
                )
            }
            else -> {
                Text(
                    text = initial,
                    color = fg,
                    fontFamily = HankenGrotesk,
                    fontWeight = FontWeight.Bold,
                    fontSize = fontSize,
                )
            }
        }
    }
}

/**
 * Matches `pics(c)` from HTML: single circular photo or 2x2 collage grid where first child spans 2 rows.
 */
@Composable
fun ChatAvatar(
    avatars: List<String>,
    name: String,
    size: Dp,
    modifier: Modifier = Modifier,
    colorIndex: Int = 0,
    isOnline: Boolean = false,
    onlineBorderColor: Color = BunchTheme.colors.bg,
    forceColors: Pair<Color, Color>? = null,
) {
    Box(modifier = modifier.size(size)) {
        if (avatars.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color.White),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                AvatarPhoto(
                    photoRef = avatars.getOrNull(0),
                    name = name,
                    size = size,
                    colorIndex = colorIndex,
                    shape = RoundedCornerShape(0.dp),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    AvatarPhoto(
                        photoRef = avatars.getOrNull(1),
                        name = name,
                        size = size / 2,
                        colorIndex = colorIndex,
                        shape = RoundedCornerShape(0.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                    )
                    if (avatars.size > 2) {
                        AvatarPhoto(
                            photoRef = avatars.getOrNull(2),
                            name = name,
                            size = size / 2,
                            colorIndex = colorIndex,
                            shape = RoundedCornerShape(0.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                        )
                    }
                }
            }
        } else {
            AvatarPhoto(
                photoRef = avatars.firstOrNull(),
                name = name,
                size = size,
                colorIndex = colorIndex,
                forceColors = forceColors,
            )
        }
        if (isOnline) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 0.dp, y = (-1).dp)
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(onlineBorderColor)
                    .padding(2.dp)
                    .clip(CircleShape)
                    .background(BunchTheme.colors.online)
                    .semantics { contentDescription = "Online" },
            )
        }
    }
}

/**
 * Exact floating pill bottom navigation bar with sliding active pill highlight (`--i`).
 */
@Composable
fun BunchTabsBar(
    currentTab: MainTab,
    meName: String,
    mePhoto: String?,
    onSelect: (MainTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = BunchTheme.colors
    val tabItems = remember {
        listOf(
            MainTab.CHATS to "Chats",
            MainTab.GROUPS to "Groups",
            MainTab.SETTINGS to "Settings",
            MainTab.PROFILE to "Profile",
        )
    }
    val activeIdx = tabItems.indexOfFirst { it.first == currentTab }
    val showPill = activeIdx >= 0
    val pillAlpha by animateFloatAsState(
        targetValue = if (showPill) 1f else 0f,
        animationSpec = tween(200),
        label = "tab_pill_alpha",
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(bottom = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = CircleShape,
            color = colors.chip,
            shadowElevation = 0.dp,
            modifier = Modifier
                .widthIn(max = 340.dp)
                .fillMaxWidth()
                .padding(horizontal = 14.dp)
                .testTag("bottom_tabs"),
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(5.dp),
            ) {
                val gap = 2.dp
                val tabWidth = (maxWidth - gap * 3) / 4
                val targetX = if (activeIdx >= 0) (tabWidth + gap) * activeIdx else 0.dp
                val indicatorX by animateDpAsState(
                    targetValue = targetX,
                    animationSpec = tween(
                        durationMillis = 350,
                        easing = CubicBezierEasing(0.3f, 0.8f, 0.3f, 1f),
                    ),
                    label = "tab_pill_x",
                )

                // Sliding active pill
                Box(
                    modifier = Modifier
                        .offset(x = indicatorX)
                        .width(tabWidth)
                        .height(52.dp)
                        .alpha(pillAlpha)
                        .clip(CircleShape)
                        .background(colors.tabActive),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(gap),
                ) {
                    tabItems.forEach { (tab, label) ->
                        val selected = currentTab == tab
                        val interaction = remember { MutableInteractionSource() }
                        val pressed by interaction.collectIsPressedAsState()
                        val pressScale by animateFloatAsState(
                            targetValue = if (pressed) 0.94f else 1f,
                            animationSpec = tween(150),
                            label = "tab_press",
                        )
                        val contentColor = if (selected) Color.White else colors.ink

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                                .scale(pressScale)
                                .clip(CircleShape)
                                .clickable(
                                    interactionSource = interaction,
                                    indication = null,
                                ) { onSelect(tab) }
                                .testTag("tab_${label.lowercase()}"),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            when (tab) {
                                MainTab.CHATS -> Icon(
                                    imageVector = BunchIcons.Chat3Fill,
                                    contentDescription = label,
                                    tint = contentColor,
                                    modifier = Modifier.size(23.dp),
                                )
                                MainTab.GROUPS -> Icon(
                                    imageVector = BunchIcons.GroupFill,
                                    contentDescription = label,
                                    tint = contentColor,
                                    modifier = Modifier.size(23.dp),
                                )
                                MainTab.SETTINGS -> Icon(
                                    imageVector = BunchIcons.Settings3Fill,
                                    contentDescription = label,
                                    tint = contentColor,
                                    modifier = Modifier.size(23.dp),
                                )
                                MainTab.PROFILE -> AvatarPhoto(
                                    photoRef = mePhoto,
                                    name = meName,
                                    size = 23.dp,
                                    colorIndex = 0,
                                )
                                MainTab.FAVOURITES -> Unit
                            }
                            Text(
                                text = label,
                                color = contentColor,
                                fontFamily = HankenGrotesk,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.5.sp,
                                lineHeight = 14.sp,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Exact HTML `<dialog>` bottom sheet modal with slide-up cubic-bezier(.2,.8,.2,1) 280ms
 * and backdrop fade 280ms.
 */
@Composable
fun BunchBottomSheetOverlay(
    dialog: DialogState?,
    onDismiss: () -> Unit,
    onErrorToast: (String) -> Unit,
) {
    val colors = BunchTheme.colors
    var visibleDialog by remember { mutableStateOf<DialogState?>(null) }
    var isShown by remember { mutableStateOf(false) }

    LaunchedEffect(dialog) {
        if (dialog != null) {
            visibleDialog = dialog
            isShown = true
        } else {
            isShown = false
            kotlinx.coroutines.delay(220)
            visibleDialog = null
        }
    }

    if (visibleDialog != null) {
        Box(modifier = Modifier.fillMaxSize()) {
            AnimatedVisibility(
                visible = isShown,
                enter = fadeIn(tween(280)),
                exit = fadeOut(tween(200)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(colors.backdrop)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) { onDismiss() },
                )
            }

            AnimatedVisibility(
                visible = isShown,
                enter = slideInVertically(
                    initialOffsetY = { it },
                    animationSpec = tween(280, easing = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)),
                ),
                exit = slideOutVertically(
                    targetOffsetY = { it },
                    animationSpec = tween(200, easing = CubicBezierEasing(0.4f, 0f, 1f, 1f)),
                ),
                modifier = Modifier.align(Alignment.BottomCenter),
            ) {
                val active = visibleDialog ?: return@AnimatedVisibility
                Surface(
                    color = if (colors.isDark) colors.surface else Color.White,
                    shape = RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp),
                    shadowElevation = 0.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 640.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) {},
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .imePadding()
                            .padding(horizontal = 8.dp, vertical = 14.dp)
                            .heightIn(max = 520.dp)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        when (active) {
                            is DialogState.ActionSheet -> {
                                Text(
                                    text = active.title,
                                    color = colors.ink,
                                    fontFamily = HankenGrotesk,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp,
                                    modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 8.dp),
                                )
                                active.actions.forEach { action ->
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .clickable {
                                                onDismiss()
                                                action.onClick()
                                            }
                                            .padding(horizontal = 14.dp),
                                        contentAlignment = Alignment.CenterStart,
                                    ) {
                                        Text(
                                            text = action.label,
                                            color = if (action.isDanger) colors.danger else colors.ink,
                                            fontFamily = HankenGrotesk,
                                            fontWeight = FontWeight.Medium,
                                            fontSize = 16.sp,
                                        )
                                    }
                                }
                            }
                            is DialogState.FormSheet -> {
                                val values = remember(active) {
                                    mutableStateListOf<String>().apply {
                                        active.fields.forEach { add(it.initialValue) }
                                    }
                                }
                                Text(
                                    text = active.title,
                                    color = colors.ink,
                                    fontFamily = HankenGrotesk,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp,
                                    modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 8.dp),
                                )
                                active.fields.forEachIndexed { idx, spec ->
                                    TextField(
                                        value = values[idx],
                                        onValueChange = {
                                            if (spec.isMultiline || it.length <= spec.maxLength) {
                                                values[idx] = it
                                            }
                                        },
                                        placeholder = {
                                            Text(
                                                spec.placeholder,
                                                color = colors.soft,
                                                fontFamily = HankenGrotesk,
                                            )
                                        },
                                        singleLine = !spec.isMultiline,
                                        minLines = if (spec.isMultiline) 4 else 1,
                                        maxLines = if (spec.isMultiline) 6 else 1,
                                        visualTransformation = if (spec.isPassword) PasswordVisualTransformation() else VisualTransformation.None,
                                        keyboardOptions = KeyboardOptions(
                                            keyboardType = when {
                                                spec.isPassword -> KeyboardType.Password
                                                spec.isPhone -> KeyboardType.Phone
                                                else -> KeyboardType.Text
                                            }
                                        ),
                                        shape = RoundedCornerShape(10.dp),
                                        colors = TextFieldDefaults.colors(
                                            focusedContainerColor = colors.fill,
                                            unfocusedContainerColor = colors.fill,
                                            focusedIndicatorColor = Color.Transparent,
                                            unfocusedIndicatorColor = Color.Transparent,
                                            focusedTextColor = colors.ink,
                                            unfocusedTextColor = colors.ink,
                                            cursorColor = colors.hot,
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 8.dp, vertical = 6.dp)
                                            .testTag("sheet_field_${spec.key}"),
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable {
                                            val err = active.onSubmit(values.toList())
                                            if (err == null) {
                                                onDismiss()
                                            } else {
                                                onErrorToast(err)
                                            }
                                        }
                                        .padding(horizontal = 14.dp)
                                        .testTag("sheet_submit"),
                                    contentAlignment = Alignment.CenterStart,
                                ) {
                                    Text(
                                        text = active.submitLabel,
                                        color = if (Regex("^(Block|Report|Delete|Log out|Remove|Leave)\\b").containsMatchIn(active.submitLabel)) {
                                            colors.danger
                                        } else {
                                            colors.ink
                                        },
                                        fontFamily = HankenGrotesk,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Exact floating toast matching `.toast`.
 */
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
        Canvas(modifier = Modifier.fillMaxSize()) {
            val endRadius = hypot(
                max(origin.x, size.width - origin.x),
                max(origin.y, size.height - origin.y),
            )
            val currentRadius = endRadius * progress.value
            val circlePath = Path().apply {
                addOval(
                    Rect(
                        center = origin,
                        radius = currentRadius.coerceAtLeast(1f),
                    )
                )
            }
            clipPath(path = circlePath, clipOp = ClipOp.Difference) {
                drawImage(
                    image = imageBitmap,
                    dstOffset = IntOffset.Zero,
                    dstSize = androidx.compose.ui.unit.IntSize(
                        size.width.roundToInt(),
                        size.height.roundToInt(),
                    ),
                )
            }
        }
    }
}

/**
 * Empty / Error state matching `.state` in HTML.
 */
@Composable
fun BunchStateView(
    title: String,
    subtitle: String,
    buttonLabel: String? = null,
    onButtonClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val colors = BunchTheme.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 56.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = title,
            color = colors.ink,
            fontFamily = HankenGrotesk,
            fontWeight = FontWeight.Bold,
            fontSize = 19.2.sp,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = subtitle,
            color = colors.soft,
            fontFamily = HankenGrotesk,
            fontSize = 15.5.sp,
            textAlign = TextAlign.Center,
        )
        if (buttonLabel != null && onButtonClick != null) {
            Spacer(modifier = Modifier.height(16.dp))
            Box(
                modifier = Modifier
                    .heightIn(min = 44.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (colors.isDark) Color(0xFF00667D) else Color(0xFF005066))
                    .clickable(onClick = onButtonClick)
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = buttonLabel,
                    color = Color.White,
                    fontFamily = HankenGrotesk,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                )
            }
        }
    }
}

/**
 * Subtle Lagoon gradient header backdrop matching exact CSS stops.
 */
@Composable
fun LagoonTopGradient(
    topHeight: Dp = 170.dp,
    midStop: Float = 0.44f,
    lowStop: Float = 0.71f,
    endColor: Color = BunchTheme.colors.bg,
    modifier: Modifier = Modifier,
) {
    val colors = BunchTheme.colors
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(topHeight)
            .background(
                Brush.verticalGradient(
                    0f to colors.top,
                    midStop to colors.mid,
                    lowStop to colors.low,
                    1f to endColor,
                )
            ),
    )
}
