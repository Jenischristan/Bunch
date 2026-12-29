package com.example.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ThemeTest {
    @Test
    fun `color schemes have unique labels and resolve case insensitively`() {
        assertEquals(16, AppColorScheme.entries.size)
        assertEquals(
            AppColorScheme.entries.size,
            AppColorScheme.entries.map { it.label.lowercase() }.toSet().size,
        )
        assertEquals(AppColorScheme.MOSS, AppColorScheme.fromLabel("moss"))
        assertEquals(AppColorScheme.MIDNIGHT, AppColorScheme.fromLabelOrNull("Midnight"))
        assertNull(AppColorScheme.fromLabelOrNull("Not a scheme"))
        assertEquals(AppColorScheme.LAGOON, AppColorScheme.fromLabel("Not a scheme"))
    }

    @Test
    fun `quick colors start with theme presets and prioritize recent selections`() {
        assertEquals(6, AppColorScheme.DEFAULT_QUICK_SCHEMES.size)
        assertEquals(
            AppColorScheme.DEFAULT_QUICK_SCHEMES,
            AppColorScheme.quickColors(emptyList()),
        )
        assertEquals(
            listOf(
                AppColorScheme.CORAL,
                AppColorScheme.VIOLET,
                AppColorScheme.LAGOON,
                AppColorScheme.CRIMSON,
                AppColorScheme.AMBER,
                AppColorScheme.EMERALD,
            ),
            AppColorScheme.quickColors(listOf("Coral", "violet", "Unknown", "Coral", "Violet")),
        )
    }
}
