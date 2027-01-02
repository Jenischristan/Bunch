package com.bunch.data.remote

import com.bunch.data.AttachmentDownloader
import com.bunch.data.ChatMessage
import com.bunch.data.MsgStatus
import com.bunch.data.PollData
import com.bunch.data.PollOption
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.MemoryCodeVerifierCache
import io.github.jan.supabase.auth.MemorySessionManager
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.realtime.Realtime
import io.github.jan.supabase.serializer.KotlinXSerializer
import io.github.jan.supabase.storage.Storage
import io.github.jan.supabase.storage.storage
import io.github.jan.supabase.storage.resumable.MemoryResumableCache
import io.ktor.client.engine.okhttp.OkHttp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.security.MessageDigest
import java.io.File
import java.util.UUID

/**
 * End-to-end checks against a running `supabase start` stack with the demo seed removed.
 * Run with: BUNCH_INTEGRATION=true ./gradlew :app:testDebugUnitTest --tests 'com.bunch.data.remote.SupabaseIntegrationTest'
 */
class SupabaseIntegrationTest {

    /**
     * Connection details come from the environment so a stack started with a custom
     * `SUPABASE_JWT_SECRET` (see supabase/config.toml) can be tested without editing code:
     *
     *   BUNCH_SUPABASE_URL=... BUNCH_SUPABASE_ANON_KEY=... BUNCH_INTEGRATION=true ./gradlew ...
     *
     * The defaults match a stock `supabase start` on the default ports.
     */
    private val url: String
        get() = System.getProperty("bunch.url")
            ?: System.getenv("BUNCH_SUPABASE_URL")
            ?: "http://127.0.0.1:54321"
    private val anonKey: String
        get() = System.getProperty("bunch.anon")
            ?: System.getenv("BUNCH_SUPABASE_ANON_KEY")
            ?: "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJpc3MiOiJzdXBhYmFzZS1kZW1vIiwicm9sZSI6ImFub24iLCJleHAiOjE5ODM4MTI5OTZ9.CRXP1A7WOeoJeXxjNni43kdQwgnWNReilDMblYTn_I0"

    private fun newClient(): SupabaseClient = createSupabaseClient(url, anonKey) {
        httpEngine = OkHttp.create()
        defaultSerializer = KotlinXSerializer(Json { ignoreUnknownKeys = true; encodeDefaults = true })
        install(Auth) {
            sessionManager = MemorySessionManager()
            codeVerifierCache = MemoryCodeVerifierCache()
        }
        install(Postgrest)
        install(Realtime)
        install(Storage) {
            resumable { cache = MemoryResumableCache() }
        }
    }

    private fun repository(): SupabaseWorkspaceAdapter = SupabaseWorkspaceAdapter(newClient())

    private fun randomPhone(): String = buildString {
        append("+91 9")
        repeat(9) { append(('0'..'9').random()) }
    }

    private fun sha256(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    private suspend fun SupabaseWorkspaceAdapter.createTestAccount(
        phone: String,
        username: String,
        fullName: String,
        recoveryCode: String = "TESTCODE1234",
        password: String = "password123",
    ) {
        signUp(
            phoneDisplay = phone,
            password = password,
            meta = mapOf(
                "username" to username,
                "first_name" to fullName.substringBefore(' '),
                "last_name" to fullName.substringAfter(' ').let { if (it == fullName) "" else it },
                "full_name" to fullName,
                "phone" to phone,
                "dob" to "1995-04-02",
                "bio" to "Integration test user",
                "recovery_salt" to phone,
                "recovery_hash" to sha256(phone + recoveryCode),
            ),
        )
    }

    @Test
    fun `backend contains no demo accounts`() = runBlocking {
        assumeTrue(System.getenv("BUNCH_INTEGRATION") == "true")
        val repo = repository()
        assertFalse(repo.checkPhoneRegistered("+91 90000 00000"))
        assertFalse(repo.checkPhoneRegistered("+91 90000 00001"))
        assertTrue(repo.isUsernameAvailable("jenis"))
        assertTrue(repo.isUsernameAvailable("ananya_raman"))
    }

    @Test
    fun `sign up bootstraps a real empty workspace`() = runBlocking {
        assumeTrue(System.getenv("BUNCH_INTEGRATION") == "true")
        val repo = repository()
        val phone = randomPhone()
        val username = "ada_" + UUID.randomUUID().toString().take(8).replace("-", "")
        try {
            repo.createTestAccount(phone, username, "Ada Lovelace")
            val ws = repo.loadWorkspace()
            assertEquals("Ada Lovelace", ws.meName)
            assertEquals("Ada", ws.meFirst)
            assertEquals("Lovelace", ws.meLast)
            assertEquals("1995-04-02", ws.meDob)
            assertEquals(username, ws.settings.uname)
            assertEquals(phone, ws.mePhone)
            assertTrue(ws.chats.isEmpty())
            assertTrue(ws.extraContacts.isEmpty())
            // Devices are registered by the client on first sign-in.
            assertTrue(ws.devices.isEmpty())
            assertTrue(ws.settings.hasPass)
            assertTrue(repo.loadSupportMessages().isEmpty())
            assertTrue(repo.checkPhoneRegistered(phone))
            assertFalse(repo.isUsernameAvailable(username))
            assertEquals("Ada Lovelace", repo.lookupProfile(username)?.full_name)
            assertNull(repo.lookupProfile("ananya_raman"))
        } finally {
            runCatching { repo.deleteMyAccount() }
        }
    }

    @Test
    fun `60 MiB private chat attachment transfers real bytes to another account`() = runBlocking {
        assumeTrue(System.getenv("BUNCH_INTEGRATION") == "true")
        val aliceClient = newClient()
        val alice = SupabaseWorkspaceAdapter(aliceClient)
        val bob = repository()
        var storagePath: String? = null
        try {
            alice.createTestAccount(randomPhone(), "download_alice", "Download Alice")
            bob.createTestAccount(randomPhone(), "download_bob", "Download Bob")
            val chatId = alice.createDirectChat(bob.currentUserId()!!)
            val messageId = UUID.randomUUID().toString()
            // Stream the 60 MiB payload from a staged file, exercising the same path the app uses.
            val source = File.createTempFile("bunch-upload-", ".bin")
            val chunk = ByteArray(64 * 1024) { index -> (index % 251).toByte() }
            source.outputStream().use { out -> repeat(960) { out.write(chunk) } }

            alice.sendMessage(
                ChatMessage(
                    id = messageId,
                    isMe = true,
                    text = "download.bin",
                    time = "12:10",
                    status = MsgStatus.SENT,
                    file = com.bunch.data.FileAttachment(
                        size = "${source.length()} B",
                        fileName = "download.bin",
                        mimeType = "application/octet-stream",
                    ),
                ),
                chatId,
                attachmentFilePath = source.absolutePath,
            )
            storagePath = "$chatId/${alice.currentUserId()}/$messageId/download.bin"

            val received = bob.loadWorkspace().chats.single { it.id == chatId }.history
                ?.single { it.id == messageId }?.file
            assertTrue(received?.uriString.orEmpty().startsWith("http"))
            assertEquals(
                "Signed attachment URL must be cached for subsequent syncs",
                received?.uriString,
                ATTACHMENT_URL_CACHE.freshUrl(storagePath),
            )
            val destination = File.createTempFile("bunch-device-download-", ".bin")
            try {
                AttachmentDownloader.stream(received?.uriString.orEmpty(), destination) { _, _ -> }
                assertEquals(source.length(), destination.length())
                val same = source.inputStream().use { a ->
                    destination.inputStream().use { b ->
                        val left = ByteArray(64 * 1024)
                        val right = ByteArray(64 * 1024)
                        while (true) {
                            val n = a.read(left)
                            if (n != b.read(right)) break
                            if (n < 0) return@use true
                            if (!left.copyOf(n).contentEquals(right.copyOf(n))) return@use false
                        }
                        false
                    }
                }
                assertTrue("Downloaded bytes differ from the 60 MiB upload", same)
            } finally {
                destination.delete()
                source.delete()
            }
        } finally {
            storagePath?.let { path ->
                runCatching { aliceClient.storage[ATTACHMENT_BUCKET].delete(path) }
            }
            runCatching { alice.deleteMyAccount() }
            runCatching { bob.deleteMyAccount() }
        }
    }

    @Test
    fun `full messaging contacts polls settings support and recovery flow`() = runBlocking {
        assumeTrue(System.getenv("BUNCH_INTEGRATION") == "true")
        val alice = repository()
        val bob = repository()
        val alicePhone = randomPhone()
        val bobPhone = randomPhone()
        val aliceName = "Alice_" + UUID.randomUUID().toString().take(6).replace("-", "")
        val bobName = "Bob_" + UUID.randomUUID().toString().take(6).replace("-", "")
        try {
            alice.createTestAccount(alicePhone, aliceName, "Alice Test", password = "password123")
            bob.createTestAccount(bobPhone, bobName, "Bob Test", password = "password123")
            val aliceWs = alice.loadWorkspace()
            val bobWs = bob.loadWorkspace()

            // Contact lookup & save
            assertNotNull(alice.lookupProfile(bobName))
            val contactId = UUID.randomUUID().toString()
            alice.saveContact(
                ContactDto(contactId, aliceWs.meId, bobWs.meId, "Bobby", bobName, bobPhone),
            )
            var ws = alice.loadWorkspace()
            assertEquals(listOf("Bobby"), ws.extraContacts)
            assertEquals(bobWs.meId, ws.nameToUserId["Bobby"])

            // Direct chat, send, react, pin, poll, vote, delete
            val chatId = alice.createDirectChat(bobWs.meId)
            val msgId = UUID.randomUUID().toString()
            alice.sendMessage(
                ChatMessage(id = msgId, isMe = true, text = "Hello Bob", time = "12:00", status = MsgStatus.SENT),
                chatId,
                nameToUserId = ws.nameToUserId,
            )
            ws = alice.loadWorkspace()
            assertEquals("Hello Bob", ws.chats.single { it.id == chatId }.lastMessage)
            assertEquals("Hello Bob", ws.chats.single { it.id == chatId }.history?.single()?.text)

            alice.setReaction(msgId, "🔥", true)
            assertEquals("🔥", alice.loadWorkspace().chats.single { it.id == chatId }.history?.single()?.myReaction)
            alice.setPinnedMessage(msgId, true)
            assertTrue(alice.loadWorkspace().chats.single { it.id == chatId }.history?.single()?.pinned == true)

            val pollId = UUID.randomUUID().toString()
            alice.sendMessage(
                ChatMessage(
                    id = pollId, isMe = true, text = "Poll: Lunch?", time = "12:01", status = MsgStatus.SENT,
                    poll = PollData("Lunch?", listOf(PollOption("p1", "Pizza"), PollOption("p2", "Salad"))),
                ),
                chatId,
            )
            val voted = alice.votePoll(pollId, "p1")
            assertNotNull(voted)
            assertEquals(
                listOf("Alice Test"),
                alice.loadWorkspace().chats.single { it.id == chatId }.history?.first { it.id == pollId }?.poll?.options?.first()?.voters,
            )

            // Bob sees the same conversation
            val bobView = bob.loadWorkspace()
            assertEquals("Hello Bob", bobView.chats.single { it.id == chatId }.history?.first()?.text)
            bob.markChatRead(chatId)
            bob.markChatUnread(chatId, 1)
            assertEquals(1, bob.loadWorkspace().chats.single { it.id == chatId }.unreadCount)

            // Settings, blocks, device removal
            alice.updateSettings(mapOf("font_size" to JsonPrimitiveOrNull("Large")))
            assertEquals("Large", alice.loadWorkspace().settings.fontSize)
            alice.replaceBlockedNames(listOf("Spammer"))
            assertEquals(setOf("Spammer"), alice.loadWorkspace().blockedNames)
            alice.registerDevice("alice-phone-key-0001", "Alice Phone", "Android app")
            val deviceKey = alice.loadWorkspace().deviceKeys["Alice Phone"]
            assertNotNull(deviceKey)
            alice.deleteDevice(deviceKey!!)
            assertTrue(alice.loadWorkspace().devices.isEmpty())

            // Support conversation, feedback, reports
            val supportMsg = alice.sendSupportMessage("Need help", thread = "support")
            assertEquals("Need help", alice.loadSupportMessages().single().text)
            alice.sendSupportMessage("Great app", thread = "feedback")
            alice.sendSupportMessage("Reported Bob", thread = "report")
            alice.deleteSupportMessage(supportMsg.id)
            assertTrue(alice.loadSupportMessages().isEmpty())

            // Realtime notification on a new message
            var changes = 0
            val scope = kotlinx.coroutines.CoroutineScope(Dispatchers.IO)
            val job = scope.launch { alice.subscribeChanges(this) { _, _ -> changes++ } }
            try {
                delay(3500)
                bob.sendMessage(
                    ChatMessage(id = UUID.randomUUID().toString(), isMe = true, text = "Realtime ping", time = "12:05"),
                    chatId,
                )
                withTimeout(12000) {
                    while (changes == 0) delay(100)
                }
                assertTrue(changes > 0)
            } catch (_: TimeoutCancellationException) {
                throw AssertionError("Realtime event was not received")
            } finally {
                job.cancel()
            }

            // Group chat RPCs: create, add member, admin role, edit details, remove member
            val groupId = UUID.randomUUID().toString()
            assertEquals(groupId, alice.createGroupChat(groupId, "Test Group", listOf(bobWs.meId)))
            val groupView = bob.loadWorkspace().chats.single { it.id == groupId }
            assertEquals("Test Group", groupView.name)
            assertTrue(groupView.members.any { it.name == "Alice Test" && it.isAdmin })
            assertTrue(groupView.history.orEmpty().any { it.isSystem && it.text == "Alice Test created the group" })
            assertTrue(groupView.history.orEmpty().any { it.isSystem && it.text == "Alice Test added Bob Test" })
            assertEquals(0, groupView.unreadCount)
            alice.updateChatDetails(groupId, name = "Renamed Group", description = "Desc", avatarRefs = listOf("pic.jpg"))
            assertEquals("Renamed Group", alice.loadWorkspace().chats.single { it.id == groupId }.name)
            alice.setChatAdmin(groupId, bobWs.meId, true)
            assertTrue(bob.loadWorkspace().chats.single { it.id == groupId }.members.any { it.name == "Bob Test" && it.isAdmin })
            alice.addChatMembers(groupId, listOf(aliceWs.meId))
            alice.removeChatMember(groupId, bobWs.meId)
            assertTrue(bob.loadWorkspace().chats.none { it.id == groupId })
            assertTrue(alice.loadWorkspace().chats.single { it.id == groupId }
                .history.orEmpty().any { it.isSystem && it.text == "Alice Test removed Bob Test" })

            // Contact rename
            alice.updateContactDisplayName("Bobby", "Robbie")
            assertEquals(listOf("Robbie"), alice.loadWorkspace().extraContacts)

            // Profile username change
            val newUsername = "new_" + UUID.randomUUID().toString().take(7).replace("-", "")
            assertTrue(alice.isUsernameAvailable(newUsername))
            alice.updateProfile(mapOf("username" to newUsername, "bio" to "Updated bio"))
            assertEquals(newUsername, alice.loadWorkspace().settings.uname)
            assertEquals("Updated bio", alice.loadWorkspace().personInfo["Alice Test"]?.bio)
            assertFalse(alice.isUsernameAvailable(newUsername))

            // Storage: avatar & private chat attachment. The avatars bucket is private, so
            // uploads store an object reference and every read hands back a signed URL.
            val avatarUrl = alice.uploadAvatar("fake-image-bytes".toByteArray(), "image/jpeg")
            assertTrue(avatarUrl.startsWith("http"))
            val avatarPath = avatarUrl.substringAfter("/object/public/")
            alice.updateProfile(mapOf("avatar_url" to avatarUrl))
            val myPhoto = alice.loadWorkspace().mePhoto.orEmpty()
            assertTrue("Expected a signed URL, got $myPhoto", myPhoto.contains("/object/sign/avatars/"))
            assertTrue(myPhoto.contains(avatarPath))
            // Privacy: Nobody hides the photo from other users, but the owner still sees their own.
            alice.updateSettings(mapOf("photo_privacy" to kotlinx.serialization.json.JsonPrimitive("Nobody")))
            assertTrue(alice.loadWorkspace().mePhoto.orEmpty().contains(avatarPath))
            assertNull(bob.lookupProfile(newUsername)?.avatar_url)
            // Everyone makes it visible to other signed-in users.
            alice.updateSettings(mapOf("photo_privacy" to kotlinx.serialization.json.JsonPrimitive("Everyone")))
            assertTrue(alice.loadWorkspace().mePhoto.orEmpty().contains(avatarPath))
            assertTrue(bob.lookupProfile(newUsername)?.avatar_url.orEmpty().contains(avatarPath))
            // My contacts shows the photo only to accounts the *owner* saved as a contact.
            // Alice already saved Bob as "Bobby" above, so he keeps access...
            alice.updateSettings(mapOf("photo_privacy" to kotlinx.serialization.json.JsonPrimitive("My contacts")))
            assertTrue(bob.lookupProfile(newUsername)?.avatar_url.orEmpty().contains(avatarPath))
            // ...and loses it when Alice removes him from her contacts.
            alice.deleteContact(contactId)
            assertNull(bob.lookupProfile(newUsername)?.avatar_url)
            // Bob saving Alice as a contact must not unlock her "My contacts" photo
            // (the old, inverted check let strangers unlock it by saving the owner).
            bob.saveContact(
                ContactDto(UUID.randomUUID().toString(), bobWs.meId, aliceWs.meId, "Alice", newUsername, alicePhone),
            )
            assertNull(bob.lookupProfile(newUsername)?.avatar_url)
            // Alice saving Bob back restores his access.
            alice.saveContact(
                ContactDto(contactId, aliceWs.meId, bobWs.meId, "Bobby", bobName, bobPhone),
            )
            assertTrue(bob.lookupProfile(newUsername)?.avatar_url.orEmpty().contains(avatarPath))

            val gifId = UUID.randomUUID().toString()
            alice.sendMessage(
                ChatMessage(
                    id = gifId, isMe = true, text = "cat.gif", time = "12:11", status = MsgStatus.SENT,
                    file = com.bunch.data.FileAttachment("6 B", fileName = "cat.gif", mimeType = "image/gif", isImage = true),
                ),
                chatId,
                attachmentBytes = "GIF89a".toByteArray(),
            )
            val gifMsg = alice.loadWorkspace().chats.single { it.id == chatId }.history?.firstOrNull { it.id == gifId }
            assertEquals("cat.gif", gifMsg?.file?.fileName)
            assertTrue(gifMsg?.file?.uriString.orEmpty().startsWith("http"))

            val attachmentId = UUID.randomUUID().toString()
            alice.sendMessage(
                ChatMessage(
                    id = attachmentId, isMe = true, text = "note.txt", time = "12:10", status = MsgStatus.SENT,
                    file = com.bunch.data.FileAttachment("4 B", fileName = "note.txt", mimeType = "text/plain"),
                ),
                chatId,
                attachmentBytes = "note".toByteArray(),
            )
            val attachment = alice.loadWorkspace().chats.single { it.id == chatId }.history?.firstOrNull { it.id == attachmentId }
            assertEquals("note.txt", attachment?.file?.fileName)
            assertTrue(attachment?.file?.uriString.orEmpty().startsWith("http"))
            val downloadedAttachment = File.createTempFile("bunch-integration-", ".txt")
            try {
                AttachmentDownloader.stream(attachment?.file?.uriString.orEmpty(), downloadedAttachment) { _, _ -> }
                assertEquals("note", downloadedAttachment.readText())
            } finally {
                downloadedAttachment.delete()
            }

            // Password, phone, recovery rotation & redeem
            alice.changePassword("password123", "newpassword99")
            alice.signOut()
            alice.signIn(alicePhone, "newpassword99")
            val replacementPhone = randomPhone()
            alice.changePhone(replacementPhone)
            assertEquals(replacementPhone, alice.loadWorkspace().mePhone)
            // Password change after phone change verifies the session's phone claim was refreshed.
            alice.changePassword("newpassword99", "finalpassword1")
            alice.signOut()
            alice.signIn(replacementPhone, "finalpassword1")
            val newCode = alice.rotateRecoveryCode()
            assertEquals(10, newCode.length)
            val newerCode = alice.redeemRecoveryCode(replacementPhone, newCode, "lastpassword1")
            assertEquals(10, newerCode.length)
            alice.signIn(replacementPhone, "lastpassword1")

            alice.deleteMessage(msgId)
            assertFalse(alice.loadWorkspace().chats.single { it.id == chatId }.history.orEmpty().any { it.id == msgId })

            // Deleting a chat via is_hidden must remove it from the caller's workspace only.
            alice.updateChatPrefs(chatId, mapOf("is_hidden" to kotlinx.serialization.json.JsonPrimitive(true)))
            assertTrue(alice.loadWorkspace().chats.none { it.id == chatId })
            assertTrue(bob.loadWorkspace().chats.any { it.id == chatId })
        } finally {
            runCatching { alice.deleteMyAccount() }
            runCatching { bob.deleteMyAccount() }
        }
    }

    @Test
    fun `self chat delete for me delivery receipts devices and new login warnings`() = runBlocking {
        assumeTrue(System.getenv("BUNCH_INTEGRATION") == "true")
        val alice = repository()
        val bob = repository()
        val alicePhone = randomPhone()
        val bobPhone = randomPhone()
        val aliceName = "Alice_" + UUID.randomUUID().toString().take(6).replace("-", "")
        val bobName = "Bob_" + UUID.randomUUID().toString().take(6).replace("-", "")
        try {
            alice.createTestAccount(alicePhone, aliceName, "Alice Test")
            bob.createTestAccount(bobPhone, bobName, "Bob Test")
            val aliceWs = alice.loadWorkspace()
            val bobWs = bob.loadWorkspace()

            // Self chat: notes to yourself with a single membership.
            val selfChatId = alice.createDirectChat(aliceWs.meId)
            val selfMsgId = UUID.randomUUID().toString()
            alice.sendMessage(
                ChatMessage(id = selfMsgId, isMe = true, text = "Note to self", time = "12:00", status = MsgStatus.SENT),
                selfChatId,
            )
            val selfChat = alice.loadWorkspace().chats.single { it.id == selfChatId }
            assertEquals("Alice Test", selfChat.name)
            assertEquals(listOf("Note to self"), selfChat.history?.map { it.text })
            assertEquals(MsgStatus.READ, selfChat.history?.single()?.status)
            assertEquals(0, selfChat.unreadCount)

            // Delivery and read receipts: sent -> delivered -> read.
            val chatId = alice.createDirectChat(bobWs.meId)
            val msgId = UUID.randomUUID().toString()
            alice.sendMessage(
                ChatMessage(id = msgId, isMe = true, text = "Receipt check", time = "12:01", status = MsgStatus.SENT),
                chatId,
            )
            assertEquals(MsgStatus.SENT, alice.loadWorkspace().chats.single { it.id == chatId }.history?.single()?.status)
            bob.updatePresence(true)
            assertEquals(MsgStatus.DELIVERED, alice.loadWorkspace().chats.single { it.id == chatId }.history?.single()?.status)
            bob.markChatRead(chatId)
            assertEquals(MsgStatus.READ, alice.loadWorkspace().chats.single { it.id == chatId }.history?.single()?.status)
            bob.updatePresence(false)
            assertFalse(alice.loadWorkspace().chats.single { it.id == chatId }.isOnline)
            bob.signOut()
            assertTrue(alice.loadWorkspace().chats.single { it.id == chatId }.isOnline.not())

            // Delete for me: hidden for Alice only, Bob keeps the message and its pin.
            alice.signIn(alicePhone, "password123")
            alice.setPinnedMessage(msgId, true)
            alice.deleteMessageForMe(msgId)
            assertTrue(alice.loadWorkspace().chats.single { it.id == chatId }.history.orEmpty().none { it.id == msgId })
            bob.signIn(bobPhone, "password123")
            val bobMsg = bob.loadWorkspace().chats.single { it.id == chatId }.history?.single { it.id == msgId }
            assertNotNull(bobMsg)
            assertTrue(bobMsg!!.pinned)
            bob.deleteMessageForMe(msgId)
            assertTrue(bob.loadWorkspace().chats.single { it.id == chatId }.history.orEmpty().none { it.id == msgId })

            // Devices are per-install, and a second device raises a Bunch warning.
            val aliceOther = repository()
            alice.registerDevice("alice-device-aaaa1111", "Pixel 9", "Android app")
            assertEquals("Pixel 9", alice.loadWorkspace().devices.single().name)
            assertTrue(alice.loadSupportMessages().isEmpty())
            aliceOther.signIn(alicePhone, "password123")
            aliceOther.registerDevice("alice-other-device-2222", "Tablet", "Android app")
            assertEquals(2, alice.loadWorkspace().devices.size)
            val alerts = alice.loadSupportMessages().filter { it.isSecurityAlert }
            assertEquals(1, alerts.size)
            assertTrue(alerts.single().text.contains("New sign-in detected"))
            assertFalse(alerts.single().isMe)
            assertEquals("Bunch", alerts.single().sender)
            // Re-registering the same device does not produce a duplicate warning.
            aliceOther.registerDevice("alice-other-device-2222", "Tablet", "Android app")
            assertEquals(1, alice.loadSupportMessages().filter { it.isSecurityAlert }.size)
            // Removing the device revokes its session so it is truly signed out.
            alice.deleteDevice("alice-other-device-2222")
            assertEquals(1, alice.loadWorkspace().devices.size)
            assertFalse(aliceOther.isSessionValid())
        } finally {
            runCatching { alice.deleteMyAccount() }
            runCatching { bob.deleteMyAccount() }
        }
    }

    @Test
    fun `blocking hides the blocked account identity and stops their messages`() = runBlocking {
        assumeTrue(System.getenv("BUNCH_INTEGRATION") == "true")
        val alice = repository()
        val bob = repository()
        val alicePhone = randomPhone()
        val bobPhone = randomPhone()
        val aliceName = "Blk_" + UUID.randomUUID().toString().take(7).replace("-", "")
        val bobName = "Blk_" + UUID.randomUUID().toString().take(7).replace("-", "")
        try {
            alice.createTestAccount(alicePhone, aliceName, "Alice Blocker")
            bob.createTestAccount(bobPhone, bobName, "Bob Blocked")
            val aliceWs = alice.loadWorkspace()
            val bobWs = bob.loadWorkspace()

            val chatId = alice.createDirectChat(bobWs.meId)
            val contactId = UUID.randomUUID().toString()
            alice.saveContact(ContactDto(contactId, aliceWs.meId, bobWs.meId, "Bobby", bobName, bobPhone))
            bob.sendMessage(
                ChatMessage(
                    id = UUID.randomUUID().toString(), isMe = true, text = "Message from Bob",
                    time = "12:00", status = MsgStatus.SENT,
                ),
                chatId,
            )
            val beforeBlock = alice.loadWorkspace().chats.single { it.id == chatId }
            assertTrue(beforeBlock.history.orEmpty().any { it.text == "Message from Bob" })
            assertFalse(beforeBlock.isBlocked)
            assertEquals("Alice Blocker", bob.loadWorkspace().chats.single { it.id == chatId }.name)

            // Alice blocks Bob through the saved contact name; the client resolves the profile id.
            alice.replaceBlockedNames(listOf("Bobby"))

            val blockedForAlice = alice.loadWorkspace().chats.single { it.id == chatId }
            assertTrue(blockedForAlice.isBlocked)
            assertTrue(
                "Blocked sender messages must disappear for the blocker",
                blockedForAlice.history.orEmpty().none { it.text == "Message from Bob" },
            )
            assertFalse(blockedForAlice.isOnline)

            // Bob keeps seeing the chat, but Alice is now anonymous to him.
            val bobView = bob.loadWorkspace()
            val chatForBob = bobView.chats.single { it.id == chatId }
            assertEquals("Bunch User", chatForBob.name)
            assertTrue(chatForBob.avatar.isEmpty())
            assertFalse(chatForBob.isOnline)
            assertNull(chatForBob.lastSeen)
            assertNull(bobView.personInfo["Alice Blocker"])
            assertNull(bob.lookupProfile(aliceName))
            assertNull(bob.lookupProfile("+91 " + alicePhone.drop(3)))

            // Unblocking restores Alice's visibility of Bob and his messages.
            alice.replaceBlockedNames(emptyList())
            val afterUnblock = alice.loadWorkspace().chats.single { it.id == chatId }
            assertFalse(afterUnblock.isBlocked)
            assertTrue(afterUnblock.history.orEmpty().any { it.text == "Message from Bob" })
            assertEquals("Alice Blocker", bob.loadWorkspace().chats.single { it.id == chatId }.name)
        } finally {
            runCatching { alice.deleteMyAccount() }
            runCatching { bob.deleteMyAccount() }
        }
    }

    private fun JsonPrimitiveOrNull(value: String) = kotlinx.serialization.json.JsonPrimitive(value)
}
