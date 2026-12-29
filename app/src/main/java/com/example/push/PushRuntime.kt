package com.example.push

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.data.BunchLocalStore

internal data class PushRuntimeState(
    val mutedChatIds: Set<String> = emptySet(),
    val notificationsEnabled: Boolean = true,
    val activeChatId: String? = null,
    val systemNotificationsEnabled: Boolean = true,
)

/** In-memory bridge between the UI process and the FCM service, seeded from local prefs. */
internal object PushRuntime {
    @Volatile
    private var mutedChatIds: Set<String> = emptySet()
    @Volatile
    private var notificationsEnabled: Boolean = true
    @Volatile
    private var activeChatId: String? = null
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

    fun update(mutedChatIds: Set<String>, notificationsEnabled: Boolean, activeChatId: String?) {
        this.mutedChatIds = mutedChatIds
        this.notificationsEnabled = notificationsEnabled
        this.activeChatId = activeChatId
        initialized = true
    }

    fun snapshot(context: Context? = null): PushRuntimeState {
        if (context != null) init(context)
        return PushRuntimeState(
            mutedChatIds = mutedChatIds,
            notificationsEnabled = notificationsEnabled,
            activeChatId = activeChatId,
            systemNotificationsEnabled = context?.let { PushNotifierHolder.get(it).areNotificationsEnabled() } ?: true,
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
