package com.bunch.push

import androidx.core.net.toUri
import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.bunch.MainActivity
import com.bunch.R

internal const val PUSH_CHANNEL_ID = "bunch_chat_messages"
internal const val PUSH_CHAT_ID_EXTRA = "bunch_chat_id"

internal data class PushMessage(
    val messageId: String = "",
    val chatId: String,
    val chatName: String = "",
    val senderName: String = "",
    val body: String = "",
    val isGroup: Boolean = false,
    val isSupport: Boolean = false,
)

/** Single source of truth for whether an incoming message should produce a notification. */
internal object PushPolicy {
    /** No notification at all while Bunch is in the foreground; the user is already looking at it. */
    fun shouldNotify(
        message: PushMessage,
        notificationsEnabled: Boolean,
        mutedChatIds: Set<String>,
        systemNotificationsEnabled: Boolean,
        appInForeground: Boolean = false,
    ): Boolean = !appInForeground &&
        notificationsEnabled &&
        systemNotificationsEnabled &&
        message.chatId.isNotBlank() &&
        message.body.isNotBlank() &&
        message.chatId !in mutedChatIds
}

internal interface PushNotifier {
    fun ensureChannel()
    fun show(message: PushMessage)
    fun cancel(chatId: String)
    fun areNotificationsEnabled(): Boolean
    fun isPermissionGranted(): Boolean
}

internal class AndroidPushNotifier(private val context: Context) : PushNotifier {
    override fun ensureChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val channel = NotificationChannel(
            PUSH_CHANNEL_ID,
            "Messages",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "Direct messages and group activity"
            enableVibration(true)
            lockscreenVisibility = NotificationCompat.VISIBILITY_PRIVATE
        }
        NotificationManagerCompat.from(context).createNotificationChannel(channel)
    }

    // POST_NOTIFICATIONS can be revoked between the check below and notify(); we handle the
    // resulting SecurityException explicitly, so suppress lint's missing-permission warning.
    @SuppressLint("MissingPermission")
    override fun show(message: PushMessage) {
        if (!isPermissionGranted()) return
        ensureChannel()
        val notification = buildNotification(message)
        try {
            NotificationManagerCompat.from(context).notify(message.chatId.hashCode(), notification)
        } catch (e: SecurityException) {
            Log.w("PushNotifications", "POST_NOTIFICATIONS revoked before notify; skipping", e)
        }
    }

    override fun cancel(chatId: String) {
        NotificationManagerCompat.from(context).cancel(chatId.hashCode())
    }

    override fun areNotificationsEnabled(): Boolean =
        NotificationManagerCompat.from(context).areNotificationsEnabled()

    override fun isPermissionGranted(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    internal fun buildNotification(message: PushMessage): android.app.Notification {
        val intent = Intent(Intent.ACTION_VIEW, "bunch://chat?$PUSH_CHAT_ID_EXTRA=${Uri.encode(message.chatId)}".toUri())
            .setClass(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .putExtra(PUSH_CHAT_ID_EXTRA, message.chatId)
        val pendingIntent = PendingIntent.getActivity(
            context,
            message.chatId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val title = if (message.isGroup || message.isSupport) {
            message.chatName.ifBlank { "Bunch" }
        } else {
            message.senderName.ifBlank { message.chatName.ifBlank { "Bunch" } }
        }
        val text = if (message.isGroup && message.senderName.isNotBlank()) {
            "${message.senderName}: ${message.body}"
        } else {
            message.body
        }
        return NotificationCompat.Builder(context, PUSH_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_bunch)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .build()
    }
}
