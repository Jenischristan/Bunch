package com.bunch.push

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class BunchMessagingService : FirebaseMessagingService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Suppress("DEPRECATION")
    override fun onCreate() {
        super.onCreate()
        PushRuntime.init(this)
        PushNotifierHolder.get(this).ensureChannel()
    }

    @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
    override fun onNewToken(token: String) {
        super.onNewToken(token)
        serviceScope.launch {
            runCatching { PushRegistrarHolder.get(applicationContext).register(token) }
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val data = message.data
        val push = PushMessage(
            messageId = data["message_id"].orEmpty(),
            chatId = data["chat_id"].orEmpty(),
            chatName = data["chat_name"].orEmpty(),
            senderName = data["sender_name"].orEmpty(),
            body = data["body"] ?: message.notification?.body.orEmpty(),
            isGroup = data["is_group"] == "true",
            isSupport = data["is_support"] == "true",
        )
        val state = PushRuntime.snapshot(applicationContext)
        val notifier = PushNotifierHolder.get(applicationContext)
        if (PushPolicy.shouldNotify(
                message = push,
                notificationsEnabled = state.notificationsEnabled,
                mutedChatIds = state.mutedChatIds,
                systemNotificationsEnabled = state.systemNotificationsEnabled,
                appInForeground = state.appInForeground,
            )
        ) {
            notifier.show(push)
        }
    }
}
