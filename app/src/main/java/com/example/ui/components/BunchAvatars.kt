package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import com.example.data.BunchFormatting
import com.example.ui.theme.BunchTheme
import com.example.ui.theme.HankenGrotesk
import com.example.ui.theme.avatarColorsFor
import kotlin.math.roundToInt
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue



/**
 * Centered fallback initial letter eliminating Android font padding drift.
 */
@Composable
internal fun CenteredInitial(
    initial: String,
    color: Color,
    fontSize: androidx.compose.ui.unit.TextUnit,
) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = initial,
            color = color,
            textAlign = TextAlign.Center,
            maxLines = 1,
            style = TextStyle(
                fontFamily = HankenGrotesk,
                fontWeight = FontWeight.Bold,
                fontSize = fontSize,
                lineHeight = fontSize,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
            ),
        )
    }
}

/**
 * Single avatar photo with Coil downsampled loading & dead-center initial fallback.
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
    val density = LocalDensity.current
    val sizePx = remember(size, density) { with(density) { (size.toPx() * 1.5f).roundToInt().coerceAtLeast(48) } }
    val (bg, fg) = forceColors ?: avatarColorsFor(colorIndex, colors.isDark, colors.scheme)
    val initial = name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?"
    val fontSize = (size.value * 0.42f * fontScale).coerceAtLeast(10f).sp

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
                    backgroundColor = colors.top,
                )
            }
            !photoRef.isNullOrBlank() -> {
                var retry by remember(photoRef) { mutableStateOf(0) }
                var errorCount by remember(photoRef) { mutableIntStateOf(0) }
                val baseUrl = BunchFormatting.px(photoRef)
                val url = if (retry > 0 && baseUrl.startsWith("http")) {
                    val sep = if ("?" in baseUrl) "&" else "?"
                    "$baseUrl${sep}bunch_retry=$retry"
                } else baseUrl
                val context = LocalContext.current
                val req = remember(url, sizePx, context) {
                    ImageRequest.Builder(context)
                        .data(url)
                        .size(sizePx, sizePx)
                        .memoryCachePolicy(CachePolicy.ENABLED)
                        .diskCachePolicy(CachePolicy.ENABLED)
                        .networkCachePolicy(CachePolicy.ENABLED)
                        .crossfade(true)
                        .build()
                }
                LaunchedEffect(url, errorCount) {
                    if (errorCount > 0 && retry < 2 && baseUrl.startsWith("http")) {
                        delay(500)
                        retry += 1
                    }
                }
                // Keep the initial behind the photo so a failed, empty or transparent
                // response never leaves a blank avatar circle.
                CenteredInitial(initial = initial, color = fg, fontSize = fontSize)
                AsyncImage(
                    model = req,
                    contentDescription = name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                    onError = { errorCount += 1 },
                )
            }
            else -> {
                CenteredInitial(initial = initial, color = fg, fontSize = fontSize)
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
