package com.bunch.push

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Debug-only trigger for testing the real notification policy/rendering without FCM credentials.
 * Example:
 *   adb shell am broadcast -a com.bunch.messenger.DEBUG_PUSH \
 *     --es chat_id test-chat --es body "Hello from Bunch" --es sender_name "Ada"
 */
class BunchPushDebugReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.getStringExtra("action") == "token") {
            fetchFirebaseToken(context) { token ->
                android.util.Log.i("BunchPushDebug", "fcm_token_available=${!token.isNullOrBlank()} prefix=${token?.take(16)}")
            }
            return
        }
        val push = PushMessage(
            messageId = intent.getStringExtra("message_id").orEmpty(),
            chatId = intent.getStringExtra("chat_id").orEmpty(),
            chatName = intent.getStringExtra("chat_name").orEmpty(),
            senderName = intent.getStringExtra("sender_name").orEmpty(),
            body = intent.getStringExtra("body").orEmpty(),
            isGroup = intent.getBooleanExtra("is_group", false),
            isSupport = intent.getBooleanExtra("is_support", false),
        )
        val state = PushRuntime.snapshot(context)
        val notifier = PushNotifierHolder.get(context)
        notifier.ensureChannel()
        android.util.Log.d("BunchPushDebug", "appInForeground=${state.appInForeground} chatId=${push.chatId}")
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
