package com.bunch.ui.theme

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
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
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
    ),
    INDIGO(
        label = "Indigo",
        previewColor = Color(0xFF292DAE),
        topLight = Color(0xFF0C0E50), midLight = Color(0xFF292DAE), lowLight = Color(0xFF8E90D7),
        hotLight = Color(0xFF272BA5), bubbleLight = Color(0xFF1D2190), tabLight = Color(0xFF131776),
        catFur = Color(0xFFA8AADC), catInk = Color(0xFF0A0C3D),
        bgLight = Color(0xFFF6F7FB), inkLight = Color(0xFF090B34), softLight = Color(0xFF303382),
        fillLight = Color(0xFFE6E7F6), pinLight = Color(0xFFDADBF3),
        bgDark = Color(0xFF080814), surfaceDark = Color(0xFF10112B), inkDark = Color(0xFFF1F2F8),
        softDark = Color(0xFFA1A2CE), fillDark = Color(0xFF17183D), pinDark = Color(0xFF1B1C49),
        fieldDark = Color(0xFF1C1E4C), topDark = Color(0xFF131432), midDark = Color(0xFF0E0F27),
        lowDark = Color(0xFF0A0B1C), hotDark = Color(0xFFABACD9), bubbleDark = Color(0xFF2D307B),
    ),
    TEAL(
        label = "Teal",
        previewColor = Color(0xFF22B4A5),
        topLight = Color(0xFF09534B), midLight = Color(0xFF22B4A5), lowLight = Color(0xFF89DCD4),
        hotLight = Color(0xFF21AB9D), bubbleLight = Color(0xFF189589), tabLight = Color(0xFF0F7B70),
        catFur = Color(0xFFA4DFD9), catInk = Color(0xFF08403A),
        bgLight = Color(0xFFF6FBFA), inkLight = Color(0xFF073631), softLight = Color(0xFF2D867D),
        fillLight = Color(0xFFE6F6F5), pinLight = Color(0xFFDAF3F1),
        bgDark = Color(0xFF071514), surfaceDark = Color(0xFF0F2C29), inkDark = Color(0xFFF1F8F8),
        softDark = Color(0xFF9ED1CC), fillDark = Color(0xFF153F3B), pinDark = Color(0xFF194B46),
        fieldDark = Color(0xFF1A4E49), topDark = Color(0xFF113430), midDark = Color(0xFF0D2825),
        lowDark = Color(0xFF0A1D1B), hotDark = Color(0xFFA8DCD6), bubbleDark = Color(0xFF2A7E76),
    ),
    MOSS(
        label = "Moss",
        previewColor = Color(0xFF56983E),
        topLight = Color(0xFF224715), midLight = Color(0xFF56983E), lowLight = Color(0xFFA9C89D),
        hotLight = Color(0xFF52913B), bubbleLight = Color(0xFF447F2F), tabLight = Color(0xFF346921),
        catFur = Color(0xFFBCCFB4), catInk = Color(0xFF1B3611),
        bgLight = Color(0xFFF8FBF6), inkLight = Color(0xFF172E0F), softLight = Color(0xFF4C763D),
        fillLight = Color(0xFFEBF6E6), pinLight = Color(0xFFE1F3DA),
        bgDark = Color(0xFF0C130A), surfaceDark = Color(0xFF192714), inkDark = Color(0xFFF3F8F1),
        softDark = Color(0xFFB2C4AB), fillDark = Color(0xFF24381D), pinDark = Color(0xFF2A4222),
        fieldDark = Color(0xFF2C4524), topDark = Color(0xFF1D2D17), midDark = Color(0xFF172312),
        lowDark = Color(0xFF10190D), hotDark = Color(0xFFBBD0B3), bubbleDark = Color(0xFF486F39),
    ),
    PLUM(
        label = "Plum",
        previewColor = Color(0xFF9B33A3),
        topLight = Color(0xFF47114B), midLight = Color(0xFF9B33A3), lowLight = Color(0xFFCC95D0),
        hotLight = Color(0xFF94319B), bubbleLight = Color(0xFF812687), tabLight = Color(0xFF6A1A70),
        catFur = Color(0xFFD3AED5), catInk = Color(0xFF370E3A),
        bgLight = Color(0xFFFBF6FB), inkLight = Color(0xFF2F0C31), softLight = Color(0xFF77377B),
        fillLight = Color(0xFFF5E6F6), pinLight = Color(0xFFF2DAF3),
        bgDark = Color(0xFF130913), surfaceDark = Color(0xFF271228), inkDark = Color(0xFFF8F1F8),
        softDark = Color(0xFFC6A6C9), fillDark = Color(0xFF381A3A), pinDark = Color(0xFF421F45),
        fieldDark = Color(0xFF452048), topDark = Color(0xFF2E1530), midDark = Color(0xFF241125),
        lowDark = Color(0xFF190C1A), hotDark = Color(0xFFD2AFD4), bubbleDark = Color(0xFF703474),
    ),
    COPPER(
        label = "Copper",
        previewColor = Color(0xFFB45822),
        topLight = Color(0xFF532409), midLight = Color(0xFFB45822), lowLight = Color(0xFFDCA789),
        hotLight = Color(0xFFAB5421), bubbleLight = Color(0xFF954618), tabLight = Color(0xFF7B370F),
        catFur = Color(0xFFDFBAA4), catInk = Color(0xFF401C08),
        bgLight = Color(0xFFFBF8F6), inkLight = Color(0xFF361807), softLight = Color(0xFF844E2E),
        fillLight = Color(0xFFF6ECE6), pinLight = Color(0xFFF3E3DA),
        bgDark = Color(0xFF150C07), surfaceDark = Color(0xFF2B1A0F), inkDark = Color(0xFFF8F4F1),
        softDark = Color(0xFFD0B19F), fillDark = Color(0xFF3E2516), pinDark = Color(0xFF4A2B1A),
        fieldDark = Color(0xFF4D2E1B), topDark = Color(0xFF331E12), midDark = Color(0xFF28170E),
        lowDark = Color(0xFF1C110A), hotDark = Color(0xFFDABBA9), bubbleDark = Color(0xFF7D492C),
    ),
    SAPPHIRE(
        label = "Sapphire",
        previewColor = Color(0xFF1C61BA),
        topLight = Color(0xFF072955), midLight = Color(0xFF1C61BA), lowLight = Color(0xFF85ACE0),
        hotLight = Color(0xFF1B5CB1), bubbleLight = Color(0xFF134E9A), tabLight = Color(0xFF0B3D7F),
        catFur = Color(0xFFA1BDE3), catInk = Color(0xFF062042),
        bgLight = Color(0xFFF6F8FB), inkLight = Color(0xFF061B38), softLight = Color(0xFF295389),
        fillLight = Color(0xFFE6EDF6), pinLight = Color(0xFFDAE5F3),
        bgDark = Color(0xFF060D16), surfaceDark = Color(0xFF0D1B2D), inkDark = Color(0xFFF1F4F8),
        softDark = Color(0xFF9BB4D4), fillDark = Color(0xFF132741), pinDark = Color(0xFF172E4D),
        fieldDark = Color(0xFF183151), topDark = Color(0xFF102035), midDark = Color(0xFF0C1929),
        lowDark = Color(0xFF09121D), hotDark = Color(0xFFA6BEDE), bubbleDark = Color(0xFF274E82),
    ),
    SAND(
        label = "Sand",
        previewColor = Color(0xFF9A783C),
        topLight = Color(0xFF483514), midLight = Color(0xFF9A783C), lowLight = Color(0xFFC9B99C),
        hotLight = Color(0xFF937239), bubbleLight = Color(0xFF80622D), tabLight = Color(0xFF6A4F20),
        catFur = Color(0xFFD0C6B3), catInk = Color(0xFF372910),
        bgLight = Color(0xFFFBF9F6), inkLight = Color(0xFF2F230F), softLight = Color(0xFF74603E),
        fillLight = Color(0xFFF6F1E6), pinLight = Color(0xFFF3EADA),
        bgDark = Color(0xFF120F0A), surfaceDark = Color(0xFF262015), inkDark = Color(0xFFF8F6F1),
        softDark = Color(0xFFC3BBAC), fillDark = Color(0xFF372D1D), pinDark = Color(0xFF413623),
        fieldDark = Color(0xFF443825), topDark = Color(0xFF2D2518), midDark = Color(0xFF231D13),
        lowDark = Color(0xFF19150D), hotDark = Color(0xFFCFC5B4), bubbleDark = Color(0xFF6D5B3B),
    ),
    MIDNIGHT(
        label = "Midnight",
        previewColor = Color(0xFF4D5F89),
        topLight = Color(0xFF1C2740), midLight = Color(0xFF4D5F89), lowLight = Color(0xFFA5ADC0),
        hotLight = Color(0xFF495B83), bubbleLight = Color(0xFF3B4C72), tabLight = Color(0xFF2B3A5F),
        catFur = Color(0xFFB9BECB), catInk = Color(0xFF161E31),
        bgLight = Color(0xFFF6F8FB), inkLight = Color(0xFF141A2A), softLight = Color(0xFF44516F),
        fillLight = Color(0xFFE6EBF6), pinLight = Color(0xFFDAE2F3),
        bgDark = Color(0xFF0B0D11), surfaceDark = Color(0xFF161B24), inkDark = Color(0xFFF1F3F8),
        softDark = Color(0xFFB0B5BF), fillDark = Color(0xFF202634), pinDark = Color(0xFF262D3E),
        fieldDark = Color(0xFF282F41), topDark = Color(0xFF1A1F2B), midDark = Color(0xFF141821),
        lowDark = Color(0xFF0F1118), hotDark = Color(0xFFB8BECC), bubbleDark = Color(0xFF404C68),
    );

    /** Checkmark tint that stays legible on both light and dark preview swatches. */
    val checkTint: Color get() = if (previewColor.luminance() > 0.45f) Color(0xFF0D1F26) else Color.White

    companion object {
        /** Curated quick colors shown before the user has built up a recency list. */
        val DEFAULT_QUICK_SCHEMES: List<AppColorScheme> =
            listOf(LAGOON, CRIMSON, AMBER, EMERALD, VIOLET, CORAL)

        fun fromLabel(label: String): AppColorScheme =
            fromLabelOrNull(label) ?: LAGOON

        fun fromLabelOrNull(label: String): AppColorScheme? =
            entries.firstOrNull { it.label.equals(label, ignoreCase = true) }

        /**
         * Keeps the quick-color slots in stable order: tapping an existing slot changes nothing,
         * and applying a new scheme replaces the rightmost generic preset (or the last slot once
         * all slots are user-chosen). No slot ever jumps to another position.
         */
        fun updateQuickColors(current: List<AppColorScheme>, applied: AppColorScheme): List<AppColorScheme> {
            if (current.contains(applied)) return current.take(6)
            val updated = current.take(6).toMutableList()
            val lastPreset = updated.indices.reversed().firstOrNull { updated[it] in DEFAULT_QUICK_SCHEMES }
            val slot = lastPreset ?: updated.lastIndex
            if (slot in updated.indices) updated[slot] = applied else updated.add(applied)
            return updated
        }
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

val LocalLagoonColors = compositionLocalOf { buildLagoonColors(false, AppColorScheme.LAGOON) }

/**
 * Width-based visual scale (< 1f only on narrow screens under 400dp) so layouts ported
 * from wider mobile designs stay proportional without shrinking 48dp touch targets.
 */
val LocalUiScale = compositionLocalOf { 1f }

private fun androidx.compose.ui.text.TextStyle.scaled(factor: Float): androidx.compose.ui.text.TextStyle =
    if (factor >= 0.999f) this else copy(
        fontSize = fontSize * factor,
        lineHeight = lineHeight * factor,
    )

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
    val uiScale = LocalUiScale.current
    val scaledTypography = remember(uiScale) {
        if (uiScale >= 0.999f) {
            Typography
        } else {
            Typography.copy(
                displayLarge = Typography.displayLarge.scaled(uiScale),
                headlineSmall = Typography.headlineSmall.scaled(uiScale),
                titleLarge = Typography.titleLarge.scaled(uiScale),
                titleMedium = Typography.titleMedium.scaled(uiScale),
                titleSmall = Typography.titleSmall.scaled(uiScale),
                bodyLarge = Typography.bodyLarge.scaled(uiScale),
                bodyMedium = Typography.bodyMedium.scaled(uiScale),
                bodySmall = Typography.bodySmall.scaled(uiScale),
                labelLarge = Typography.labelLarge.scaled(uiScale),
                labelMedium = Typography.labelMedium.scaled(uiScale),
                labelSmall = Typography.labelSmall.scaled(uiScale),
            )
        }
    }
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
            typography = scaledTypography,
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
