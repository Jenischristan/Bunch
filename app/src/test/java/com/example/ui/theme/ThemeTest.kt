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
    fun `quick colors keep stable slots when applied schemes are already shown`() {
        val slots = AppColorScheme.DEFAULT_QUICK_SCHEMES
        assertEquals(6, slots.size)
        assertEquals(slots, AppColorScheme.updateQuickColors(slots, AppColorScheme.CORAL))
        assertEquals(slots, AppColorScheme.updateQuickColors(slots, AppColorScheme.EMERALD))
    }

    @Test
    fun `applying a new scheme replaces the rightmost preset without reordering other slots`() {
        val initial = AppColorScheme.DEFAULT_QUICK_SCHEMES
        val afterRose = AppColorScheme.updateQuickColors(initial, AppColorScheme.ROSE)
        assertEquals(
            listOf(
                AppColorScheme.LAGOON,
                AppColorScheme.CRIMSON,
                AppColorScheme.AMBER,
                AppColorScheme.EMERALD,
                AppColorScheme.VIOLET,
                AppColorScheme.ROSE,
            ),
            afterRose,
        )
        val afterSlate = AppColorScheme.updateQuickColors(afterRose, AppColorScheme.SLATE)
        assertEquals(
            listOf(
                AppColorScheme.LAGOON,
                AppColorScheme.CRIMSON,
                AppColorScheme.AMBER,
                AppColorScheme.EMERALD,
                AppColorScheme.SLATE,
                AppColorScheme.ROSE,
            ),
            afterSlate,
        )
    }
}
