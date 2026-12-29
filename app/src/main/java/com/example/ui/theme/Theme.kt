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
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp

enum class AppColorScheme(
    val label: String,
    val previewColor: Color,
    val topLight: Color,
    val midLight: Color,
    val lowLight: Color,
    val hotLight: Color,
    val bubbleLight: Color,
    val tabLight: Color,
    val catFur: Color,
    val catInk: Color,
    val bgLight: Color,
    val inkLight: Color,
    val softLight: Color,
    val fillLight: Color,
    val pinLight: Color,
    val bgDark: Color,
    val surfaceDark: Color,
    val inkDark: Color,
    val softDark: Color,
    val fillDark: Color,
    val pinDark: Color,
    val fieldDark: Color,
    val topDark: Color,
    val midDark: Color,
    val lowDark: Color,
    val hotDark: Color,
    val bubbleDark: Color,
) {
    LAGOON(
        label = "Lagoon",
        previewColor = Color(0xFF00758F),
        topLight = Color(0xFF003B4B), midLight = Color(0xFF00758F), lowLight = Color(0xFF5CC9DE),
        hotLight = Color(0xFF00758F), bubbleLight = Color(0xFF00667D), tabLight = Color(0xFF005066),
        catFur = Color(0xFF6FDCEF), catInk = Color(0xFF00343F),
        bgLight = Color(0xFFF2FBFD), inkLight = Color(0xFF062B33), softLight = Color(0xFF3F6670),
        fillLight = Color(0xFFDDF4F8), pinLight = Color(0xFFD3F0F6),
        bgDark = Color(0xFF03141A), surfaceDark = Color(0xFF0C282F), inkDark = Color(0xFFE9FBFE),
        softDark = Color(0xFF9CC5CE), fillDark = Color(0xFF12343D), pinDark = Color(0xFF0F3B46),
        fieldDark = Color(0xFF17424E), topDark = Color(0xFF06303B), midDark = Color(0xFF052630),
        lowDark = Color(0xFF041D25), hotDark = Color(0xFF6FDCEF), bubbleDark = Color(0xFF00667D),
    ),
    CRIMSON(
        label = "Crimson",
        previewColor = Color(0xFFC92A3E),
        topLight = Color(0xFF6E111E), midLight = Color(0xFFC92A3E), lowLight = Color(0xFFEF7A8A),
        hotLight = Color(0xFFC92A3E), bubbleLight = Color(0xFFA61E31), tabLight = Color(0xFF8C1728),
        catFur = Color(0xFFFF9EA8), catInk = Color(0xFF4A0A13),
        bgLight = Color(0xFFFFF5F6), inkLight = Color(0xFF380D14), softLight = Color(0xFF78424A),
        fillLight = Color(0xFFFCE2E6), pinLight = Color(0xFFF9D5DA),
        bgDark = Color(0xFF170609), surfaceDark = Color(0xFF2B1015), inkDark = Color(0xFFFFECEF),
        softDark = Color(0xFFD19EA6), fillDark = Color(0xFF3A181F), pinDark = Color(0xFF451B23),
        fieldDark = Color(0xFF471E26), topDark = Color(0xFF3B0D16), midDark = Color(0xFF2D0A11),
        lowDark = Color(0xFF21070C), hotDark = Color(0xFFFF8F9B), bubbleDark = Color(0xFF9C1D2F),
    ),
    AMBER(
        label = "Amber",
        previewColor = Color(0xFFC98A00),
        topLight = Color(0xFF664200), midLight = Color(0xFFC98A00), lowLight = Color(0xFFF5C954),
        hotLight = Color(0xFFB37700), bubbleLight = Color(0xFF996500), tabLight = Color(0xFF7D5200),
        catFur = Color(0xFFFFDF73), catInk = Color(0xFF452D00),
        bgLight = Color(0xFFFFFBF0), inkLight = Color(0xFF362400), softLight = Color(0xFF735D30),
        fillLight = Color(0xFFFAF0D1), pinLight = Color(0xFFF5E6B8),
        bgDark = Color(0xFF161002), surfaceDark = Color(0xFF291F08), inkDark = Color(0xFFFFF8E6),
        softDark = Color(0xFFD1BD8E), fillDark = Color(0xFF382A0C), pinDark = Color(0xFF42320E),
        fieldDark = Color(0xFF473610), topDark = Color(0xFF382605), midDark = Color(0xFF291C04),
        lowDark = Color(0xFF1E1402), hotDark = Color(0xFFFFD45E), bubbleDark = Color(0xFF8F5F00),
    ),
    EMERALD(
        label = "Emerald",
        previewColor = Color(0xFF118A56),
        topLight = Color(0xFF064228), midLight = Color(0xFF118A56), lowLight = Color(0xFF69D4A3),
        hotLight = Color(0xFF118A56), bubbleLight = Color(0xFF0E7046), tabLight = Color(0xFF0A5937),
        catFur = Color(0xFF7CF0BE), catInk = Color(0xFF04301D),
        bgLight = Color(0xFFF2FCF7), inkLight = Color(0xFF082E1E), softLight = Color(0xFF3D6B57),
        fillLight = Color(0xFFDDF5E9), pinLight = Color(0xFFCDEEDD),
        bgDark = Color(0xFF03140D), surfaceDark = Color(0xFF0B261A), inkDark = Color(0xFFE8FCF2),
        softDark = Color(0xFF9AC9B3), fillDark = Color(0xFF123626), pinDark = Color(0xFF14402D),
        fieldDark = Color(0xFF174530), topDark = Color(0xFF062E1D), midDark = Color(0xFF052416),
        lowDark = Color(0xFF041C11), hotDark = Color(0xFF73EBB7), bubbleDark = Color(0xFF0E7046),
    ),
    VIOLET(
        label = "Violet",
        previewColor = Color(0xFF6D39D6),
        topLight = Color(0xFF341473), midLight = Color(0xFF6D39D6), lowLight = Color(0xFFB394F2),
        hotLight = Color(0xFF6D39D6), bubbleLight = Color(0xFF5A2CB5), tabLight = Color(0xFF472094),
        catFur = Color(0xFFCBB2FF), catInk = Color(0xFF280D5C),
        bgLight = Color(0xFFF7F4FF), inkLight = Color(0xFF210E45), softLight = Color(0xFF5B497D),
        fillLight = Color(0xFFEBE4FA), pinLight = Color(0xFFE2D6F7),
        bgDark = Color(0xFF0E071C), surfaceDark = Color(0xFF1E1336), inkDark = Color(0xFFF3EEFF),
        softDark = Color(0xFFB8A8D9), fillDark = Color(0xFF2A1C4A), pinDark = Color(0xFF332259),
        fieldDark = Color(0xFF35245C), topDark = Color(0xFF230F4A), midDark = Color(0xFF1A0B38),
        lowDark = Color(0xFF130829), hotDark = Color(0xFFC4A6FF), bubbleDark = Color(0xFF592BB3),
    ),
    CORAL(
        label = "Coral",
        previewColor = Color(0xFFD9532F),
        topLight = Color(0xFF75230C), midLight = Color(0xFFD9532F), lowLight = Color(0xFFF59E82),
        hotLight = Color(0xFFC94724), bubbleLight = Color(0xFFB03B1C), tabLight = Color(0xFF8F2F16),
        catFur = Color(0xFFFFB299), catInk = Color(0xFF4D1405),
        bgLight = Color(0xFFFFF6F3), inkLight = Color(0xFF381208), softLight = Color(0xFF7A4B3E),
        fillLight = Color(0xFFFCE5DD), pinLight = Color(0xFFF7D7CC),
        bgDark = Color(0xFF170804), surfaceDark = Color(0xFF2B130C), inkDark = Color(0xFFFFF0EB),
        softDark = Color(0xFFD4A79A), fillDark = Color(0xFF3B1D14), pinDark = Color(0xFF452217),
        fieldDark = Color(0xFF4A2418), topDark = Color(0xFF3D150A), midDark = Color(0xFF2E1007),
        lowDark = Color(0xFF210B05), hotDark = Color(0xFFFFA085), bubbleDark = Color(0xFFA8391B),
    ),
    ROSE(
        label = "Rose",
        previewColor = Color(0xFFC42D7A),
        topLight = Color(0xFF69103D), midLight = Color(0xFFC42D7A), lowLight = Color(0xFFED8BBC),
        hotLight = Color(0xFFC42D7A), bubbleLight = Color(0xFFA12263), tabLight = Color(0xFF82194F),
        catFur = Color(0xFFFFA8D3), catInk = Color(0xFF470828),
        bgLight = Color(0xFFFFF4F9), inkLight = Color(0xFF360B21), softLight = Color(0xFF75425C),
        fillLight = Color(0xFFFAE1EE), pinLight = Color(0xFFF5D0E4),
        bgDark = Color(0xFF17050E), surfaceDark = Color(0xFF2B0F1E), inkDark = Color(0xFFFFECF6),
        softDark = Color(0xFFD19FB8), fillDark = Color(0xFF3B172A), pinDark = Color(0xFF451B31),
        fieldDark = Color(0xFF4A1D35), topDark = Color(0xFF3B0C24), midDark = Color(0xFF2B091A),
        lowDark = Color(0xFF1F0613), hotDark = Color(0xFFFF94C9), bubbleDark = Color(0xFF9E2161),
    ),
    SLATE(
        label = "Slate",
        previewColor = Color(0xFF475569),
        topLight = Color(0xFF1E293B), midLight = Color(0xFF475569), lowLight = Color(0xFF94A3B8),
        hotLight = Color(0xFF334155), bubbleLight = Color(0xFF334155), tabLight = Color(0xFF1E293B),
        catFur = Color(0xFFCBD5E1), catInk = Color(0xFF0F172A),
        bgLight = Color(0xFFF4F6F9), inkLight = Color(0xFF0F172A), softLight = Color(0xFF475569),
        fillLight = Color(0xFFE2E8F0), pinLight = Color(0xFFD8E0EA),
        bgDark = Color(0xFF0B0F14), surfaceDark = Color(0xFF161D26), inkDark = Color(0xFFEDF2F7),
        softDark = Color(0xFF94A3B8), fillDark = Color(0xFF222C38), pinDark = Color(0xFF293544),
        fieldDark = Color(0xFF2B3847), topDark = Color(0xFF1A222E), midDark = Color(0xFF131922),
        lowDark = Color(0xFF0D1218), hotDark = Color(0xFFCBD5E1), bubbleDark = Color(0xFF334155),
    );

    companion object {
        fun fromLabel(label: String): AppColorScheme =
            entries.firstOrNull { it.label.equals(label, ignoreCase = true) } ?: LAGOON
    }
}

enum class ChatDoodleStyle(val label: String, val subtitle: String) {
    CATS("Classic Cats", "Playful kitties, paws & yarn"),
    ANIMALS("Animals", "Bears, birds, fish & leaves"),
    TECH("Technology", "Circuits, code & signals"),
    SPACE("Space & Stars", "Planets, moons & rockets"),
    MINIMAL("Minimal Dots", "Clean dots & soft waves");

    companion object {
        fun fromLabel(label: String): ChatDoodleStyle =
            entries.firstOrNull { it.label.equals(label, ignoreCase = true) } ?: CATS
    }
}

@Immutable
data class LagoonColors(
    val isDark: Boolean,
    val scheme: AppColorScheme,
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
    val catFur: Color,
    val catInk: Color,
)

private fun buildLagoonColors(dark: Boolean, scheme: AppColorScheme): LagoonColors =
    if (dark) {
        LagoonColors(
            isDark = true,
            scheme = scheme,
            bg = scheme.bgDark,
            surface = scheme.surfaceDark,
            ink = scheme.inkDark,
            soft = scheme.softDark,
            fill = scheme.fillDark,
            chip = scheme.surfaceDark,
            pin = scheme.pinDark,
            hot = scheme.hotDark,
            top = scheme.topDark,
            mid = scheme.midDark,
            low = scheme.lowDark,
            danger = DarkDanger,
            dangerChat = LagoonChatDanger,
            field = scheme.fieldDark,
            bubbleMe = scheme.bubbleDark,
            tabActive = scheme.bubbleDark,
            fab = scheme.bubbleDark,
            online = scheme.hotDark,
            toastBg = scheme.surfaceDark,
            toastFg = scheme.inkDark,
            backdrop = Color(0x99000000),
            catFur = scheme.catFur,
            catInk = scheme.catInk,
        )
    } else {
        LagoonColors(
            isDark = false,
            scheme = scheme,
            bg = scheme.bgLight,
            surface = Color.White,
            ink = scheme.inkLight,
            soft = scheme.softLight,
            fill = scheme.fillLight,
            chip = Color.White,
            pin = scheme.pinLight,
            hot = scheme.hotLight,
            top = scheme.topLight,
            mid = scheme.midLight,
            low = scheme.lowLight,
            danger = LightDanger,
            dangerChat = LagoonChatDanger,
            field = Color.White,
            bubbleMe = scheme.bubbleLight,
            tabActive = scheme.tabLight,
            fab = scheme.midLight,
            online = if (scheme == AppColorScheme.LAGOON) LagoonOnline else scheme.hotLight,
            toastBg = scheme.pinLight,
            toastFg = scheme.inkLight,
            backdrop = Color(0x80000000),
            catFur = scheme.catFur,
            catInk = scheme.catInk,
        )
    }

val LocalLagoonColors = staticCompositionLocalOf { buildLagoonColors(false, AppColorScheme.LAGOON) }

val LagoonShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun BunchLagoonTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    colorSchemeName: String = "Lagoon",
    content: @Composable () -> Unit,
) {
    val appScheme = remember(colorSchemeName) { AppColorScheme.fromLabel(colorSchemeName) }
    val lagoon = remember(darkTheme, appScheme) { buildLagoonColors(darkTheme, appScheme) }
    val m3Scheme = remember(darkTheme, lagoon) {
        if (darkTheme) {
            darkColorScheme(
                primary = lagoon.hot,
                onPrimary = lagoon.bg,
                primaryContainer = lagoon.bubbleMe,
                onPrimaryContainer = Color.White,
                secondary = lagoon.bubbleMe,
                onSecondary = Color.White,
                secondaryContainer = lagoon.fill,
                onSecondaryContainer = lagoon.ink,
                tertiary = lagoon.catFur,
                onTertiary = lagoon.bg,
                background = lagoon.bg,
                onBackground = lagoon.ink,
                surface = lagoon.surface,
                onSurface = lagoon.ink,
                surfaceVariant = lagoon.fill,
                onSurfaceVariant = lagoon.soft,
                error = lagoon.danger,
                onError = lagoon.bg,
            )
        } else {
            lightColorScheme(
                primary = lagoon.hot,
                onPrimary = Color.White,
                primaryContainer = lagoon.fill,
                onPrimaryContainer = lagoon.ink,
                secondary = lagoon.tabActive,
                onSecondary = Color.White,
                secondaryContainer = lagoon.pin,
                onSecondaryContainer = lagoon.ink,
                tertiary = lagoon.catFur,
                onTertiary = lagoon.top,
                background = lagoon.bg,
                onBackground = lagoon.ink,
                surface = lagoon.chip,
                onSurface = lagoon.ink,
                surfaceVariant = lagoon.fill,
                onSurfaceVariant = lagoon.soft,
                error = lagoon.danger,
                onError = Color.White,
            )
        }
    }

    CompositionLocalProvider(LocalLagoonColors provides lagoon) {
        MaterialTheme(
            colorScheme = m3Scheme,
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

fun avatarColorsFor(index: Int, isDark: Boolean, scheme: AppColorScheme = AppColorScheme.LAGOON): Pair<Color, Color> {
    if (isDark) return lerp(scheme.surfaceDark, scheme.fillDark, 0.55f) to lerp(scheme.inkDark, scheme.catFur, 0.3f)
    return when (index) {
        1, 4 -> scheme.midLight to Color.White
        2, 5 -> scheme.topLight to Color.White
        else -> lerp(scheme.fillLight, scheme.lowLight, 0.3f) to scheme.topLight
    }
}
