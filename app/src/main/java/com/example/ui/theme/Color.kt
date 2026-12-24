package com.example.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

// Shared Lagoon monochrome constants
val LagoonTop = Color(0xFF003B4B)
val LagoonIndigo = Color(0xFF005066)
val LagoonBlue = Color(0xFF00758F)
val LagoonMint = Color(0xFF6FDCEF)
val LagoonDarkAccent = Color(0xFF00667D)
val LagoonOnline = Color(0xFF0EA5C6)
val LagoonChatDanger = Color(0xFFFF6B6B)
val LagoonStarGold = Color(0xFFF2B84B)

// Light palette exact values from HTML
val LightBg = Color(0xFFF2FBFD)
val LightSurface = Color(0xFFFFFFFF)
val LightInk = Color(0xFF062B33)
val LightSoft = Color(0xFF3F6670)
val LightFill = Color(0xFFDDF4F8)
val LightChip = Color(0xFFFFFFFF)
val LightPin = Color(0xFFD3F0F6)
val LightHot = Color(0xFF00758F)
val LightTop = Color(0xFF003B4B)
val LightMid = Color(0xFF00758F)
val LightLow = Color(0xFF5CC9DE)
val LightDanger = Color(0xFFC0392B)
val LightDangerAlt = Color(0xFFA32B2B)
val LightField = Color(0xFFFFFFFF)
val LightBubbleMe = Color(0xFF00667D)
val LightTabActive = Color(0xFF005066)
val LightSearchBg = Color(0x2BFFFFFF)
val LightSearchPlaceholder = Color(0xC7FFFFFF)

// Dark palette exact values from HTML (including "dark mode stays dark" overrides)
val DarkBg = Color(0xFF03141A)
val DarkSurface = Color(0xFF0C282F)
val DarkInk = Color(0xFFE9FBFE)
val DarkSoft = Color(0xFF9CC5CE)
val DarkFill = Color(0xFF12343D)
val DarkChip = Color(0xFF0C282F)
val DarkPin = Color(0xFF0F3B46)
val DarkHot = Color(0xFF6FDCEF)
val DarkTop = Color(0xFF06303B)
val DarkMid = Color(0xFF052630)
val DarkLow = Color(0xFF041D25)
val DarkDanger = Color(0xFFFF9D96)
val DarkField = Color(0xFF17424E)
val DarkBubbleMe = Color(0xFF00667D)
val DarkTabActive = Color(0xFF00667D)
val DarkSearchBg = Color(0x2BFFFFFF)
val DarkSearchPlaceholder = Color(0xC7FFFFFF)

// Avatar fallback palette (matches .row[data-i])
val AvatarLightBg0 = Color(0xFFC4EEF6)
val AvatarLightFg0 = Color(0xFF003B4B)
val AvatarLightBg1 = Color(0xFF00758F)
val AvatarLightFg1 = Color(0xFFFFFFFF)
val AvatarLightBg2 = Color(0xFF003B4B)
val AvatarLightFg2 = Color(0xFFFFFFFF)
val AvatarDarkBg = Color(0xFF123A45)
val AvatarDarkFg = Color(0xFFD6F4FA)

// Group sender colors (exact from hue(n))
fun senderColor(name: String, isDark: Boolean): Color {
    val base = when (name) {
        "Karthik" -> Color(0xFFC2410C)
        "Divya" -> Color(0xFFA21CAF)
        "Rohit Menon" -> Color(0xFF15803D)
        "Arjun" -> Color(0xFF1D4ED8)
        else -> Color(0xFF0E7490)
    }
    return if (isDark) lerp(Color.White, base, 0.45f) else base
}
