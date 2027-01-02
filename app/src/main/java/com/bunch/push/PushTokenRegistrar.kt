package com.bunch.push

import android.content.Context
import com.bunch.data.remote.SupabaseClientProvider
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.rpc
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

internal interface PushTokenRegistrar {
    suspend fun register(token: String)
}

/**
 * True only when the app has a real Firebase config (google-services.json).
 * Reflection is required because R.string.google_app_id only exists when that optional file is present.
 */
@android.annotation.SuppressLint("DiscouragedApi")
internal fun isFirebasePushConfigured(context: Context): Boolean =
    runCatching {
        if (context.resources.getIdentifier("google_app_id", "string", context.packageName) == 0) {
            return@runCatching false
        }
        FirebaseApp.getApps(context).isNotEmpty() || FirebaseApp.initializeApp(context) != null
    }.getOrDefault(false)

@Suppress("DEPRECATION")
internal fun fetchFirebaseToken(context: Context, onToken: (String?) -> Unit) {
    if (!isFirebasePushConfigured(context)) {
        onToken(null)
        return
    }
    val messaging = runCatching { FirebaseMessaging.getInstance() }.getOrNull()
    if (messaging == null) {
        onToken(null)
        return
    }
    runCatching {
        messaging.token.addOnCompleteListener { task ->
            onToken(if (task.isSuccessful) task.result else null)
        }
    }.onFailure { onToken(null) }
}

internal class SupabasePushTokenRegistrar(private val deviceKey: String) : PushTokenRegistrar {
    override suspend fun register(token: String) {
        val client = SupabaseClientProvider.client ?: return
        if (client.auth.currentUserOrNull() == null) return
        client.postgrest.rpc(
            "update_push_token",
            buildJsonObject {
                put("p_device_key", deviceKey)
                put("p_fcm_token", token)
            },
        )
    }
}

internal object PushRegistrarHolder {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    var override: PushTokenRegistrar? = null

    fun get(context: Context): PushTokenRegistrar {
        override?.let { return it }
        val deviceKey = com.bunch.data.BunchLocalStore(context).loadDeviceKey()
        return SupabasePushTokenRegistrar(deviceKey)
    }

    fun refresh(context: Context) {
        fetchFirebaseToken(context) { token ->
            if (token.isNullOrBlank()) return@fetchFirebaseToken
            scope.launch { runCatching { get(context).register(token) } }
        }
    }
}
