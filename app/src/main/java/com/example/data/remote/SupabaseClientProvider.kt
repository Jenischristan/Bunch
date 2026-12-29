package com.example.data.remote

import com.example.BuildConfig
import com.russhwolf.settings.Settings
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.SettingsCodeVerifierCache
import io.github.jan.supabase.auth.SettingsSessionManager
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.realtime.Realtime
import io.github.jan.supabase.serializer.KotlinXSerializer
import io.github.jan.supabase.storage.Storage
import io.ktor.client.engine.okhttp.OkHttp
import kotlinx.serialization.json.Json

object SupabaseConfig {
    val url: String = BuildConfig.SUPABASE_URL.orEmpty().trim().trimEnd('/')
    val anonKey: String = BuildConfig.SUPABASE_ANON_KEY.orEmpty().trim()
    val isConfigured: Boolean = url.startsWith("http") &&
        anonKey.isNotBlank() &&
        !anonKey.startsWith("YOUR_")
}

object SupabaseClientProvider {
    @Volatile
    private var cached: SupabaseClient? = null

    val client: SupabaseClient?
        get() {
            if (!SupabaseConfig.isConfigured) return null
            return cached ?: synchronized(this) {
                cached ?: createSupabaseClient(
                    supabaseUrl = SupabaseConfig.url,
                    supabaseKey = SupabaseConfig.anonKey,
                ) {
                    httpEngine = OkHttp.create()
                    defaultSerializer = KotlinXSerializer(
                        Json {
                            ignoreUnknownKeys = true
                            encodeDefaults = true
                        },
                    )
                    install(Auth) {
                        // Fixed settings keys keep the saved session even when the backend URL
                        // changes (e.g. switching between an emulator tunnel and a LAN address).
                        sessionManager = SettingsSessionManager(Settings(), "bunch_supabase_session")
                        codeVerifierCache = SettingsCodeVerifierCache(Settings(), "bunch_code_verifier")
                        autoLoadFromStorage = true
                        autoSaveToStorage = true
                        alwaysAutoRefresh = true
                    }
                    install(Postgrest)
                    install(Realtime) {
                        // Realtime connects lazily when a channel is subscribed.
                    }
                    install(Storage)
                }.also { cached = it }
            }
        }

    val gateway: com.example.workspace.WorkspaceGateway?
        get() = client?.let { SupabaseWorkspaceAdapter(it) }
}
