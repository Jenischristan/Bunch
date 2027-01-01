package com.bunch.push

import androidx.test.core.app.ApplicationProvider
import com.google.firebase.messaging.RemoteMessage
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BunchMessagingServiceTest {

    private class RecordingNotifier : PushNotifier {
        val shown = mutableListOf<PushMessage>()
        override fun ensureChannel() = Unit
        override fun show(message: PushMessage) { shown += message }
        override fun cancel(chatId: String) = Unit
        override fun areNotificationsEnabled(): Boolean = true
        override fun isPermissionGranted(): Boolean = true
    }

    private lateinit var notifier: RecordingNotifier
    private lateinit var service: BunchMessagingService

    @Before
    fun setUp() {
        notifier = RecordingNotifier()
        PushNotifierHolder.override = notifier
        service = Robolectric.buildService(BunchMessagingService::class.java).create().get()
    }

    private fun message(chatId: String, body: String = "Hi", isGroup: Boolean = false): RemoteMessage =
        RemoteMessage.Builder("fcm-token")
            .addData("chat_id", chatId)
            .addData("body", body)
            .addData("sender_name", "Ada")
            .addData("chat_name", if (isGroup) "Hikers" else "Ada")
            .addData("is_group", isGroup.toString())
            .build()

    @Test
    fun `muted groups and chats do not post notifications while unmuted ones do`() {
        PushRuntime.setAppInForeground(false)
        PushRuntime.update(mutedChatIds = setOf("group-1"), notificationsEnabled = true)

        service.onMessageReceived(message("group-1", "Trail at 6", isGroup = true))
        assertEquals(emptyList<PushMessage>(), notifier.shown)

        service.onMessageReceived(message("direct-1", "Hello"))
        assertEquals(listOf("direct-1"), notifier.shown.map { it.chatId })

        PushRuntime.update(mutedChatIds = emptySet(), notificationsEnabled = true)
        service.onMessageReceived(message("group-1", "Trail at 6", isGroup = true))
        assertEquals(listOf("direct-1", "group-1"), notifier.shown.map { it.chatId })
        assertEquals("Ada: Trail at 6", notifier.shown.last().let { "${it.senderName}: ${it.body}" })
    }

    @Test
    fun `global switch and foreground suppress notifications while background posts normally`() {
        PushRuntime.setAppInForeground(false)
        PushRuntime.update(emptySet(), notificationsEnabled = false)
        service.onMessageReceived(message("direct-1"))
        assertEquals(emptyList<PushMessage>(), notifier.shown)

        PushRuntime.update(emptySet(), notificationsEnabled = true)
        PushRuntime.setAppInForeground(true)
        service.onMessageReceived(message("direct-1"))
        assertEquals(emptyList<PushMessage>(), notifier.shown)

        PushRuntime.setAppInForeground(false)
        service.onMessageReceived(message("direct-1"))
        assertEquals(listOf("direct-1"), notifier.shown.map { it.chatId })
    }
}
