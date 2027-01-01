package com.bunch.data.remote

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.MemoryCodeVerifierCache
import io.github.jan.supabase.auth.MemorySessionManager
import io.github.jan.supabase.auth.status.SessionStatus
import io.github.jan.supabase.auth.user.UserInfo
import io.github.jan.supabase.auth.user.UserSession
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.serializer.KotlinXSerializer
import io.ktor.client.engine.okhttp.OkHttp
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

/**
 * A cold start with the server unreachable must keep the signed-in account usable so the
 * cached Workspace stays readable. Nothing here may log the user out or fall back to the
 * login screen: only a real revocation (401/403 from a reachable server) may do that.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OfflineSessionTest {

    private val userId = "9f1c3e7a-1111-4222-8333-444444444444"

    /** Nothing listens on port 1, so every request fails immediately with "connection refused". */
    private val deadServer = "http://127.0.0.1:1"

    private fun storedSession(expiresAt: kotlin.time.Instant) = UserSession(
        accessToken = "stale-access-token",
        refreshToken = "stale-refresh-token",
        expiresIn = 3600,
        tokenType = "bearer",
        user = UserInfo(aud = "authenticated", id = userId, phone = "+919000000000"),
        expiresAt = expiresAt,
    )

    private fun clientWith(session: UserSession): SupabaseClient = createSupabaseClient(
        supabaseUrl = deadServer,
        supabaseKey = "anon-key-for-offline-test",
    ) {
        httpEngine = OkHttp.create()
        defaultSerializer = KotlinXSerializer(Json { ignoreUnknownKeys = true; encodeDefaults = true })
        install(Auth) {
            sessionManager = MemorySessionManager(session)
            codeVerifierCache = MemoryCodeVerifierCache()
        }
        install(Postgrest)
    }

    @Test
    fun `a stored session with an expired token survives a cold start with the server down`() = runBlocking {
        val client = clientWith(storedSession(Clock.System.now() - 2.hours))
        val adapter = SupabaseWorkspaceAdapter(client)

        assertEquals(userId, adapter.awaitSession())
        assertEquals("The account must stay signed in offline", userId, adapter.currentUserId())
        assertFalse(
            "Offline must never be reported as signed out",
            client.auth.sessionStatus.value is SessionStatus.NotAuthenticated,
        )
        assertTrue(
            "An unreachable server is not a revoked session",
            adapter.isSessionValid(),
        )
    }

    @Test
    fun `a stored session within its refresh window stays signed in with the server down`() = runBlocking {
        val client = clientWith(storedSession(Clock.System.now() + 30.minutes))
        val adapter = SupabaseWorkspaceAdapter(client)

        assertEquals(userId, adapter.awaitSession())
        assertEquals(userId, adapter.currentUserId())
        assertTrue(adapter.isSessionValid())
    }

    @Test
    fun `no stored session still means signed out`() = runBlocking {
        val client = createSupabaseClient(
            supabaseUrl = deadServer,
            supabaseKey = "anon-key-for-offline-test",
        ) {
            httpEngine = OkHttp.create()
            defaultSerializer = KotlinXSerializer(Json { ignoreUnknownKeys = true; encodeDefaults = true })
            install(Auth) {
                sessionManager = MemorySessionManager()
                codeVerifierCache = MemoryCodeVerifierCache()
            }
            install(Postgrest)
        }
        val adapter = SupabaseWorkspaceAdapter(client)

        assertEquals(null, adapter.awaitSession())
        assertEquals(null, adapter.currentUserId())
    }
}
