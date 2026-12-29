package com.example.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.ui.BunchUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class BunchDataAndFormattingTest {

    @Test
    fun `initial UI state contains no demo chats users contacts or devices`() {
        val state = BunchUiState()
        assertTrue(state.chats.isEmpty())
        assertTrue(state.personInfo.isEmpty())
        assertTrue(state.picsMap.isEmpty())
        assertTrue(state.usernames.isEmpty())
        assertTrue(state.baseContacts.isEmpty())
        assertTrue(state.extraContacts.isEmpty())
        assertTrue(state.devices.isEmpty())
        assertTrue(state.blockedNames.isEmpty())
        assertEquals("", state.meName)
        assertNull(state.mePhoto)
        assertTrue(state.allPeople().isEmpty())
    }

    @Test
    fun `options contain only static choices and country codes`() {
        assertEquals(listOf("Everyone", "My contacts", "Nobody"), BunchOptions.privacyOptions)
        assertEquals(listOf("Small", "Medium", "Large"), BunchOptions.fontOptions)
        assertEquals(listOf("System", "Light", "Dark"), BunchOptions.themeOptions)
        assertTrue(BunchOptions.countries.size >= 30)
        assertTrue(BunchOptions.countries.any { it.iso == "IN" && it.dial == "91" })
        assertFalse(BunchOptions.countries.any { it.name.contains("Demo", ignoreCase = true) })
    }

    @Test
    fun `formatting helpers`() {
        assertEquals("12:00 AM", BunchFormatting.formatTime12("00:00"))
        assertEquals("12:30 PM", BunchFormatting.formatTime12("12:30"))
        assertEquals("10:42 AM", BunchFormatting.formatTime12("10:42"))
        assertEquals("11:05 PM", BunchFormatting.formatTime12("23:05"))
        assertTrue(Regex("^\\d{2}:\\d{2}$").matches(BunchFormatting.currentTime24()))
        assertEquals("Jebnis", BunchFormatting.sanitizeName("  Je<b>nis  "))
        assertEquals("@ananyaraman", BunchFormatting.formatUsername("Ananya Raman", null))
        assertEquals("@custom", BunchFormatting.formatUsername("Ananya Raman", "custom"))
        assertEquals("ABCDE-23456", BunchFormatting.formatRecoveryCode("abcde23456"))
        assertEquals("2 June 2005", BunchFormatting.formatBirthdayLong("2005-06-02"))
        assertEquals("1 KB", BunchFormatting.fileSizeLabel(512))
        assertEquals("1.5 MB", BunchFormatting.fileSizeLabel(1572864))
        assertEquals("PDF", BunchFormatting.fileExtension("notes.pdf"))
        assertEquals("example.com/path", BunchFormatting.cleanUrlDisplay("https://www.example.com/path"))
        assertEquals("https://cdn.pixabay.com/photo/2016/07/10/cat.jpg", BunchFormatting.px("2016/07/10/cat"))
        assertEquals("support", BunchFormatting.px("support"))
        assertEquals("content://x", BunchFormatting.px("content://x"))
    }

    @Test
    fun `local store persists only preferences and app lock`() {
        val store = BunchLocalStore(ApplicationProvider.getApplicationContext<Context>())
        store.saveDarkOverride(true)
        assertEquals(true, store.loadDarkOverride())
        store.saveDarkOverride(null)
        assertNull(store.loadDarkOverride())
        store.saveColorScheme("Midnight")
        assertEquals("Midnight", store.loadColorScheme())
        store.saveDoodleStyle("Minimal")
        assertEquals("Minimal", store.loadDoodleStyle())
        store.saveAppLockTimeoutSec(300)
        assertEquals(300, store.loadAppLockTimeoutSec())
        val pinHash = store.sha256("bunch_applock_v1|1234")
        store.saveAppLockPinHash(pinHash)
        store.saveAppLockEnabled(true)
        assertEquals(pinHash, store.loadAppLockPinHash())
        assertEquals(true, store.loadAppLockEnabled())
        store.saveAppLockEnabled(false)
        store.saveAppLockPinHash(null)
        assertNull(store.loadAppLockPinHash())
        store.addRecentFile(RecentFileEntry("a.pdf", "10 KB", "content://a", "application/pdf", 1L))
        assertEquals(listOf("a.pdf"), store.loadRecentFiles().map { it.name })
    }

    @Test
    fun `recent color schemes track recency and stay capped at six`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences("bunch_lagoon_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        val store = BunchLocalStore(context)
        listOf("Lagoon", "Amber", "Violet", "Moss", "Indigo", "Teal", "Plum").forEach(store::saveRecentColorScheme)
        assertEquals(
            listOf("Plum", "Teal", "Indigo", "Moss", "Violet", "Amber"),
            store.loadRecentColorSchemes(),
        )
        store.saveRecentColorScheme("Teal")
        assertEquals("Teal", store.loadRecentColorSchemes().first())
        assertEquals(6, store.loadRecentColorSchemes().size)
    }

    @Test
    fun `applying a color scheme commits scheme and recency together`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences("bunch_lagoon_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        val store = BunchLocalStore(context)
        assertEquals(listOf("Lagoon"), store.applyColorScheme(" Lagoon "))
        assertEquals("Lagoon", store.loadColorScheme())

        val recents = store.applyColorScheme("Violet")
        assertEquals(listOf("Violet", "Lagoon"), recents)
        assertEquals("Violet", store.loadColorScheme())
        assertEquals(recents, store.loadRecentColorSchemes())
        assertEquals(listOf("violet", "Lagoon"), store.applyColorScheme("violet"))
        assertEquals("violet", store.loadColorScheme())
        assertEquals("violet", store.loadRecentColorSchemes().first())
    }
}
