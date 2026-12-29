package com.example.push

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PushNotificationsTest {

    private val direct = PushMessage(
        chatId = "direct-1",
        chatName = "Ada Lovelace",
        senderName = "Ada Lovelace",
        body = "Hello there",
    )
    private val group = PushMessage(
        chatId = "group-1",
        chatName = "Hikers",
        senderName = "Grace Hopper",
        body = "Trail at 6",
        isGroup = true,
    )

    @Before
    fun setUp() {
        PushNotifierHolder.override = null
    }

    @Test
    fun `policy respects global switch system permission active chat and mute per chat or group`() {
        assertTrue(PushPolicy.shouldNotify(direct, true, emptySet(), null, true))
        assertTrue(PushPolicy.shouldNotify(group, true, emptySet(), null, true))

        assertFalse(PushPolicy.shouldNotify(direct, false, emptySet(), null, true))
        assertFalse(PushPolicy.shouldNotify(group, true, emptySet(), null, false))
        assertFalse(PushPolicy.shouldNotify(direct, true, emptySet(), "direct-1", true))
        assertFalse(PushPolicy.shouldNotify(direct, true, setOf("direct-1"), null, true))
        assertFalse(PushPolicy.shouldNotify(group, true, setOf("group-1"), null, true))

        // Muting one chat does not mute another.
        assertTrue(PushPolicy.shouldNotify(group, true, setOf("direct-1"), null, true))
        assertTrue(PushPolicy.shouldNotify(direct, true, setOf("group-1"), null, true))

        // Unmuting restores notifications immediately.
        assertTrue(PushPolicy.shouldNotify(direct, true, emptySet(), null, true))
        assertTrue(PushPolicy.shouldNotify(group, true, emptySet(), null, true))
        assertFalse(PushPolicy.shouldNotify(direct.copy(body = ""), true, emptySet(), null, true))
    }

    @Test
    fun `notification titles and texts distinguish direct chats and groups`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val notifier = AndroidPushNotifier(context)
        val directNotification = notifier.buildNotification(direct)
        val groupNotification = notifier.buildNotification(group)

        assertEquals("Ada Lovelace", directNotification.extras.getString("android.title"))
        assertEquals("Hello there", directNotification.extras.getString("android.text"))
        assertEquals("Hikers", groupNotification.extras.getString("android.title"))
        assertEquals("Grace Hopper: Trail at 6", groupNotification.extras.getString("android.text"))
        assertEquals(
            direct.chatId,
            Shadows.shadowOf(directNotification.contentIntent).savedIntent.getStringExtra(PUSH_CHAT_ID_EXTRA),
        )
        assertEquals(
            group.chatId,
            Shadows.shadowOf(groupNotification.contentIntent).savedIntent.getStringExtra(PUSH_CHAT_ID_EXTRA),
        )
    }
}
