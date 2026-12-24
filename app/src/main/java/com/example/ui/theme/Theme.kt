package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class LagoonColors(
    val isDark: Boolean,
    val bg: Color,
    val surface: Color,
    val ink: Color,
    val soft: Color,
    val fill: Color,
    val chip: Color,
    val pin: Color,
    val hot: Color,
    val top: Color,
    val mid: Color,
    val low: Color,
    val danger: Color,
    val dangerChat: Color,
    val field: Color,
    val bubbleMe: Color,
    val tabActive: Color,
    val fab: Color,
    val online: Color,
    val toastBg: Color,
    val toastFg: Color,
    val backdrop: Color,
)

private val LightLagoonColors = LagoonColors(
    isDark = false,
    bg = LightBg,
    surface = LightSurface,
    ink = LightInk,
    soft = LightSoft,
    fill = LightFill,
    chip = LightChip,
    pin = LightPin,
    hot = LightHot,
    top = LightTop,
    mid = LightMid,
    low = LightLow,
    danger = LightDanger,
    dangerChat = LagoonChatDanger,
    field = LightField,
    bubbleMe = LightBubbleMe,
    tabActive = LightTabActive,
    fab = LagoonBlue,
    online = LagoonOnline,
    toastBg = LightInk,
    toastFg = Color.White,
    backdrop = Color(0x80000000),
)

private val DarkLagoonColors = LagoonColors(
    isDark = true,
    bg = DarkBg,
    surface = DarkSurface,
    ink = DarkInk,
    soft = DarkSoft,
    fill = DarkFill,
    chip = DarkChip,
    pin = DarkPin,
    hot = DarkHot,
    top = DarkTop,
    mid = DarkMid,
    low = DarkLow,
    danger = DarkDanger,
    dangerChat = LagoonChatDanger,
    field = DarkField,
    bubbleMe = DarkBubbleMe,
    tabActive = DarkTabActive,
    fab = LagoonDarkAccent,
    online = LagoonOnline,
    toastBg = DarkSurface,
    toastFg = DarkInk,
    backdrop = Color(0x99000000),
)

val LocalLagoonColors = staticCompositionLocalOf { LightLagoonColors }

val LagoonShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

private val LightColorScheme = lightColorScheme(
    primary = LagoonBlue,
    onPrimary = Color.White,
    primaryContainer = LightFill,
    onPrimaryContainer = LightInk,
    secondary = LagoonIndigo,
    onSecondary = Color.White,
    secondaryContainer = LightPin,
    onSecondaryContainer = LightInk,
    tertiary = LagoonMint,
    onTertiary = LightTop,
    background = LightBg,
    onBackground = LightInk,
    surface = LightChip,
    onSurface = LightInk,
    surfaceVariant = LightFill,
    onSurfaceVariant = LightSoft,
    error = LightDanger,
    onError = Color.White,
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkHot,
    onPrimary = DarkBg,
    primaryContainer = LagoonDarkAccent,
    onPrimaryContainer = Color.White,
    secondary = LagoonDarkAccent,
    onSecondary = Color.White,
    secondaryContainer = DarkFill,
    onSecondaryContainer = DarkInk,
    tertiary = LagoonMint,
    onTertiary = DarkBg,
    background = DarkBg,
    onBackground = DarkInk,
    surface = DarkSurface,
    onSurface = DarkInk,
    surfaceVariant = DarkFill,
    onSurfaceVariant = DarkSoft,
    error = DarkDanger,
    onError = DarkBg,
)

@Composable
fun BunchLagoonTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val lagoon = if (darkTheme) DarkLagoonColors else LightLagoonColors
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    CompositionLocalProvider(LocalLagoonColors provides lagoon) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = LagoonShapes,
            content = content,
        )
    }
}

object BunchTheme {
    val colors: LagoonColors
        @Composable get() = LocalLagoonColors.current
}

fun avatarColorsFor(index: Int, isDark: Boolean): Pair<Color, Color> {
    if (isDark) return AvatarDarkBg to AvatarDarkFg
    return when (index) {
        1, 4 -> AvatarLightBg1 to AvatarLightFg1
        2, 5 -> AvatarLightBg2 to AvatarLightFg2
        else -> AvatarLightBg0 to AvatarLightFg0
    }
}
