package com.example.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

val LagoonTop = Color(0xFF003B4B)
val LagoonOnline = Color(0xFF0EA5C6)
val LagoonChatDanger = Color(0xFFFF6B6B)

val LightDanger = Color(0xFFC0392B)
val LightSearchBg = Color(0x2BFFFFFF)
val LightSearchPlaceholder = Color(0xC7FFFFFF)

val DarkDanger = Color(0xFFFF9D96)
val DarkSearchBg = Color(0x2BFFFFFF)
val DarkSearchPlaceholder = Color(0xC7FFFFFF)

val AvatarLightBg0 = Color(0xFFC4EEF6)

private val SENDER_PALETTE = listOf(
    Color(0xFF0E7490),
    Color(0xFFC2410C),
    Color(0xFFA21CAF),
    Color(0xFF15803D),
    Color(0xFF1D4ED8),
    Color(0xFFB45309),
)

/** Deterministic group sender colour derived from the sender name. */
fun senderColor(name: String, isDark: Boolean): Color {
    val base = SENDER_PALETTE[name.hashCode().and(Int.MAX_VALUE) % SENDER_PALETTE.size]
    return if (isDark) lerp(Color.White, base, 0.45f) else base
}
