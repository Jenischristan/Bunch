package com.bunch.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.xmlpull.v1.XmlPullParser
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class BackupRulesTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()

    private fun excludedPaths(xmlRes: Int): Set<String> {
        val xml = context.resources.getXml(xmlRes)
        val paths = mutableSetOf<String>()
        var depth = 0
        while (xml.eventType != XmlPullParser.END_DOCUMENT) {
            when (xml.eventType) {
                XmlPullParser.START_TAG -> {
                    if (xml.name == "exclude") {
                        val domain = xml.getAttributeValue(null, "domain")
                        val path = xml.getAttributeValue(null, "path")
                        if (domain == "sharedpref" && path != null) paths.add(path)
                    }
                    depth++
                }
                XmlPullParser.END_TAG -> depth--
            }
            xml.next()
        }
        xml.close()
        return paths
    }

    @Test
    fun `full backup excludes device-local prefs and Supabase auth session prefs`() {
        val excluded = excludedPaths(com.bunch.R.xml.backup_rules)
        assertTrue(excluded.contains("bunch_lagoon_prefs.xml"))
        assertTrue(excluded.contains("com.bunch.messenger_preferences.xml"))
        assertTrue(excluded.contains("com.bunch.messenger.alt_preferences.xml"))
    }

    @Test
    fun `cloud backup and device transfer exclude device-local prefs and Supabase auth session prefs`() {
        val excluded = excludedPaths(com.bunch.R.xml.data_extraction_rules)
        assertTrue(excluded.contains("bunch_lagoon_prefs.xml"))
        assertTrue(excluded.contains("com.bunch.messenger_preferences.xml"))
        assertTrue(excluded.contains("com.bunch.messenger.alt_preferences.xml"))
    }
}
