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
}
