package com.bunch.push

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.bunch.data.BunchLocalStore

internal data class PushRuntimeState(
    val mutedChatIds: Set<String> = emptySet(),
    val notificationsEnabled: Boolean = true,
    val systemNotificationsEnabled: Boolean = true,
    val appInForeground: Boolean = false,
)

/** In-memory bridge between the UI process and the FCM service, seeded from local prefs. */
internal object PushRuntime {
    @Volatile
    private var mutedChatIds: Set<String> = emptySet()
    @Volatile
    private var notificationsEnabled: Boolean = true
    @Volatile
    private var appInForeground: Boolean = false
    @Volatile
    private var initialized = false

    fun init(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            val store = BunchLocalStore(context)
            mutedChatIds = store.loadMutedChatIds()
            notificationsEnabled = store.loadNotificationsEnabled()
            initialized = true
        }
    }

    fun update(mutedChatIds: Set<String>, notificationsEnabled: Boolean) {
        this.mutedChatIds = mutedChatIds
        this.notificationsEnabled = notificationsEnabled
        initialized = true
    }

    fun setAppInForeground(foreground: Boolean) {
        appInForeground = foreground
    }

    fun snapshot(context: Context? = null): PushRuntimeState {
        if (context != null) init(context)
        return PushRuntimeState(
            mutedChatIds = mutedChatIds,
            notificationsEnabled = notificationsEnabled,
            systemNotificationsEnabled = context?.let { PushNotifierHolder.get(it).areNotificationsEnabled() } ?: true,
            appInForeground = appInForeground,
        )
    }
}

internal object PushNotifierHolder {
    @Volatile
    var override: PushNotifier? = null

    fun get(context: Context): PushNotifier =
        override ?: AndroidPushNotifier(context)
}

/** Compose-visible state for the system notification permission and channel state. */
internal object PushPermissionState {
    var granted by mutableStateOf(true)
        private set

    fun refresh(context: Context) {
        val notifier = PushNotifierHolder.get(context)
        granted = notifier.isPermissionGranted() && notifier.areNotificationsEnabled()
    }
}
