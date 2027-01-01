package com.bunch.data.remote

import com.bunch.data.ChatMessage
import com.bunch.data.MsgStatus
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.MemoryCodeVerifierCache
import io.github.jan.supabase.auth.MemorySessionManager
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.rpc
import io.github.jan.supabase.serializer.KotlinXSerializer
import io.ktor.client.engine.okhttp.OkHttp
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.security.MessageDigest
import java.util.UUID

/**
 * Backend push outbox checks against a running `supabase start` stack.
 * Run with: BUNCH_INTEGRATION=true ./gradlew :app:testDebugUnitTest --tests 'com.bunch.data.remote.SupabasePushIntegrationTest'
 */
class SupabasePushIntegrationTest {

    // Same environment overrides as SupabaseIntegrationTest: a stack started with a custom
    // SUPABASE_JWT_SECRET cannot be reached with the stock demo anon key.
    private val url: String
        get() = System.getProperty("bunch.url")
            ?: System.getenv("BUNCH_SUPABASE_URL")
            ?: "http://127.0.0.1:54321"
    private val anonKey: String
        get() = System.getProperty("bunch.anon")
            ?: System.getenv("BUNCH_SUPABASE_ANON_KEY")
            ?: "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJpc3MiOiJzdXBhYmFzZS1kZW1vIiwicm9sZSI6ImFub24iLCJleHAiOjE5ODM4MTI5OTZ9.CRXP1A7WOeoJeXxjNni43kdQwgnWNReilDMblYTn_I0"

    private fun serviceRoleKey(): String {
        System.getenv("SUPABASE_SERVICE_ROLE_KEY")?.takeIf { it.isNotBlank() }?.let { return it }
        val output = ProcessBuilder("supabase", "status", "-o", "env")
            .redirectErrorStream(true).start().inputStream.bufferedReader().readText()
        return Regex("SERVICE_ROLE_KEY=\"?([^\"\\r\\n]+)\"?")
            .find(output)?.groupValues?.get(1)
            ?: error("SERVICE_ROLE_KEY not found; set env or run `supabase status`")
    }

    private fun newClient(key: String = anonKey, withAuth: Boolean = true): SupabaseClient =
        createSupabaseClient(url, key) {
            httpEngine = OkHttp.create()
            defaultSerializer = KotlinXSerializer(Json { ignoreUnknownKeys = true; encodeDefaults = true })
            if (withAuth) {
                install(Auth) {
                    sessionManager = MemorySessionManager()
                    codeVerifierCache = MemoryCodeVerifierCache()
                }
            }
            install(Postgrest)
        }

    private fun repository(): SupabaseWorkspaceAdapter = SupabaseWorkspaceAdapter(newClient())

    private fun randomPhone(): String = buildString {
        append("+91 9")
        repeat(9) { append(('0'..'9').random()) }
    }

    private fun sha256(input: String): String =
        MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
            .joinToString("") { "%02x".format(it) }

    private suspend fun SupabaseWorkspaceAdapter.createTestAccount(phone: String, username: String, fullName: String) {
        signUp(
            phoneDisplay = phone,
            password = "password123",
            meta = mapOf(
                "username" to username,
                "first_name" to fullName.substringBefore(' '),
                "last_name" to fullName.substringAfter(' '),
                "full_name" to fullName,
                "phone" to phone,
                "dob" to "1995-04-02",
                "bio" to "Push integration test",
                "recovery_salt" to phone,
                "recovery_hash" to sha256(phone + "TESTCODE1234"),
            ),
        )
    }

    private suspend fun SupabaseClient.rpcUnit(name: String, args: JsonObject) {
        postgrest.rpc(name, args)
    }

    private suspend fun jobCount(service: SupabaseClient, messageId: String, deviceKey: String): Int =
        service.postgrest["push_notification_jobs"]
            .select {
                filter {
                    eq("message_id", messageId)
                    eq("device_key", deviceKey)
                }
            }.decodeList<PushJobDto>().size

    private suspend fun jobFor(service: SupabaseClient, messageId: String, deviceKey: String): PushJobDto? =
        service.postgrest["push_notification_jobs"]
            .select {
                filter {
                    eq("message_id", messageId)
                    eq("device_key", deviceKey)
                }
            }.decodeList<PushJobDto>().firstOrNull()

    @kotlinx.serialization.Serializable
    private data class PushJobDto(
        val message_id: String,
        val chat_id: String,
        val device_key: String,
        val title: String,
        val body: String,
        val is_group: Boolean,
        val is_support: Boolean,
        val status: String,
    )

    @Test
    fun `push outbox respects per chat and per group mute unmute and global switch`() = runBlocking {
        assumeTrue(System.getenv("BUNCH_INTEGRATION") == "true")
        val alice = repository()
        val bob = repository()
        val service = newClient(serviceRoleKey(), withAuth = false)
        val suffix = UUID.randomUUID().toString().take(8).replace("-", "")
        val alicePhone = randomPhone()
        val bobPhone = randomPhone()
        val aliceDevice = "alice-device-$suffix"
        val bobDevice = "bob-device-$suffix"
        try {
            alice.createTestAccount(alicePhone, "alice_p_$suffix", "Alice Push")
            bob.createTestAccount(bobPhone, "bob_p_$suffix", "Bob Push")
            val aliceId = alice.loadWorkspace().meId
            val bobId = bob.loadWorkspace().meId

            alice.rawClient().rpcUnit("register_device", buildJsonObject {
                put("p_device_key", aliceDevice); put("p_name", "Alice Phone"); put("p_subtitle", "Android")
            })
            bob.rawClient().rpcUnit("register_device", buildJsonObject {
                put("p_device_key", bobDevice); put("p_name", "Bob Phone"); put("p_subtitle", "Android")
            })
            alice.rawClient().rpcUnit("update_push_token", buildJsonObject {
                put("p_device_key", aliceDevice); put("p_fcm_token", "alice-fcm-$suffix")
            })
            bob.rawClient().rpcUnit("update_push_token", buildJsonObject {
                put("p_device_key", bobDevice); put("p_fcm_token", "bob-fcm-$suffix")
            })

            val directId = alice.createDirectChat(bobId)
            val groupId = alice.createGroupChat(UUID.randomUUID().toString(), "Hikers", listOf(bobId))

            suspend fun send(chatId: String, text: String): String {
                val id = UUID.randomUUID().toString()
                alice.sendMessage(
                    ChatMessage(id = id, isMe = true, text = text, time = "12:00", status = MsgStatus.SENT),
                    chatId,
                )
                return id
            }

            suspend fun setMute(chatId: String, muted: Boolean) {
                bob.rawClient().postgrest["chat_members"].update(buildJsonObject { put("is_muted", muted) }) {
                    filter { eq("chat_id", chatId); eq("user_id", bobId) }
                }
            }

            // Direct chat: recipient notified, sender excluded.
            val directMsg = send(directId, "Hello Bob")
            assertEquals(1, jobCount(service, directMsg, bobDevice))
            assertEquals(0, jobCount(service, directMsg, aliceDevice))
            assertEquals("Hello Bob", jobFor(service, directMsg, bobDevice)?.body)

            // Mute direct chat: no push; unmute restores it.
            setMute(directId, true)
            val mutedDirect = send(directId, "Silent direct")
            assertEquals(0, jobCount(service, mutedDirect, bobDevice))
            setMute(directId, false)
            val unmutedDirect = send(directId, "Audible direct")
            assertEquals(1, jobCount(service, unmutedDirect, bobDevice))

            // Group chat: mute and unmute are independent of the direct chat.
            val groupMsg = send(groupId, "Trail at 6")
            val groupJob = jobFor(service, groupMsg, bobDevice)
            assertNotNull(groupJob)
            assertTrue(groupJob!!.is_group)
            assertEquals("Hikers", groupJob.title)
            assertEquals("Alice Push: Trail at 6", groupJob.body)

            setMute(groupId, true)
            val mutedGroup = send(groupId, "Silent group")
            assertEquals(0, jobCount(service, mutedGroup, bobDevice))
            setMute(groupId, false)
            val unmutedGroup = send(groupId, "Audible group")
            assertEquals(1, jobCount(service, unmutedGroup, bobDevice))

            // Global notifications switch suppresses every chat.
            bob.rawClient().postgrest["user_settings"].update(buildJsonObject { put("notifications", false) }) {
                filter { eq("user_id", bobId) }
            }
            val globallyMuted = send(directId, "Global off")
            assertEquals(0, jobCount(service, globallyMuted, bobDevice))
            bob.rawClient().postgrest["user_settings"].update(buildJsonObject { put("notifications", true) }) {
                filter { eq("user_id", bobId) }
            }
            val globallyOn = send(directId, "Global on")
            assertEquals(1, jobCount(service, globallyOn, bobDevice))
            assertFalse(jobFor(service, globallyOn, bobDevice)!!.status == "failed")
        } finally {
            runCatching { alice.deleteMyAccount() }
            runCatching { bob.deleteMyAccount() }
        }
    }
}
