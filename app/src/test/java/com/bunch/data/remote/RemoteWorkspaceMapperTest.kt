package com.bunch.data.remote

import com.bunch.data.formatDateHeader
import com.bunch.data.MsgStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.util.UUID

class RemoteWorkspaceMapperTest {

    private val me = UUID.randomUUID().toString()
    private val other = UUID.randomUUID().toString()
    private val third = UUID.randomUUID().toString()
    private val now = Instant.now()
    private val minuteAgo = now.minusSeconds(60).toString()
    private val fiveMinAgo = now.minusSeconds(300).toString()
    private val yesterday = now.minusSeconds(86400).toString()

    @Test
    fun `maps profiles contacts chats messages reactions and settings`() {
        val profiles = listOf(
            ProfileDto(me, "+91 90000 00011", "Ada", "Lovelace", "Ada Lovelace", "ada_l", "1995-04-02", "Engineer"),
            ProfileDto(other, "+91 90000 00012", "Grace", "Hopper", "Grace Hopper", "grace_h", "1990-12-09", "Compiler"),
        )
        val directId = UUID.randomUUID().toString()
        val groupId = UUID.randomUUID().toString()
        val chats = listOf(
            ChatDto(directId, "direct", null, direct_key = "$me:$other"),
            ChatDto(groupId, "group", "Builders", avatar_refs = listOf("a.jpg")),
        )
        val members = listOf(
            ChatMemberDto(directId, me, "admin", last_read_at = yesterday),
            ChatMemberDto(directId, other, "member", last_read_at = now.toString()),
            ChatMemberDto(groupId, me, "admin", is_fav = true, is_pinned = true, flare = "Lead"),
            ChatMemberDto(groupId, other, "member", flare = "Design"),
        )
        val msg1Id = UUID.randomUUID().toString()
        val msg2Id = UUID.randomUUID().toString()
        val groupMsgId = UUID.randomUUID().toString()
        val messages = listOf(
            MessageDto(msg1Id, directId, other, "Hello Ada", created_at = fiveMinAgo, status = "delivered"),
            MessageDto(msg2Id, directId, me, "Hi Grace", created_at = minuteAgo, status = "read", quote = "Hello Ada"),
            MessageDto(groupMsgId, groupId, other, "Standup at 9", created_at = yesterday, status = "sent"),
        )
        val reactions = listOf(ReactionDto(msg1Id, me, "👍"), ReactionDto(msg1Id, other, "👍"))
        val contacts = listOf(
            ContactDto(UUID.randomUUID().toString(), me, other, "Grace", "grace_h", "+91 90000 00012"),
            ContactDto(UUID.randomUUID().toString(), me, null, "Unknown", null, "+91 90000 00013"),
        )
        val settings = SettingsDto(me, enter_sends = false, font_size = "Large", theme_mode = "Dark", color_scheme = "Coral")
        val devices = listOf(DeviceDto(UUID.randomUUID().toString(), me, "this_phone", "This phone", "Android app · active now"))
        val blocks = listOf(BlockDto(me, "Spammer"))

        val ws = RemoteWorkspaceMapper.map(
            meId = me,
            profiles = profiles,
            chats = chats,
            members = members,
            messages = messages,
            reactions = reactions,
            contacts = contacts,
            settingsRow = settings,
            devices = devices,
            blocks = blocks,
        )

        assertEquals(me, ws.meId)
        assertEquals("Ada Lovelace", ws.meName)
        assertEquals("Ada", ws.meFirst)
        assertEquals("Lovelace", ws.meLast)
        assertEquals("1995-04-02", ws.meDob)
        assertEquals("+91 90000 00011", ws.mePhone)
        assertFalse(ws.settings.enterSends)
        assertEquals("Large", ws.settings.fontSize)
        assertEquals("Dark", ws.settings.themeMode)
        assertEquals("Coral", ws.settings.colorScheme)
        assertEquals("ada_l", ws.settings.uname)
        assertTrue(ws.settings.hasPass)
        assertEquals(listOf("Grace", "Unknown"), ws.extraContacts)
        assertTrue(ws.baseContacts.isEmpty())
        assertEquals(setOf("Spammer"), ws.blockedNames)
        assertEquals("this_phone", ws.deviceKeys["This phone"])
        assertEquals(other, ws.nameToUserId["Grace"])
        assertEquals(other, ws.chatDirectOtherId[directId])
        assertEquals("grace_h", ws.usernames["Grace"])
        assertEquals("+91 90000 00012", ws.personInfo["Grace"]?.phone)
        assertEquals(2, ws.chats.size)
        assertTrue(ws.chats.none { it.isSupport })

        val direct = ws.chats.first { it.id == directId }
        assertEquals("Grace", direct.name)
        assertEquals(listOf("Hello Ada", "Hi Grace"), direct.history?.map { it.text })
        assertEquals("Hi Grace", direct.lastMessage)
        assertEquals(MsgStatus.READ, direct.status)
        assertEquals("Hello Ada", direct.history?.last()?.quote)
        assertEquals(1, direct.unreadCount)
        assertEquals("👍", direct.history?.first()?.myReaction)
        assertEquals(2, direct.history?.first()?.reactions?.get("👍"))

        val group = ws.chats.first { it.id == groupId }
        assertTrue(group.isGroup)
        assertEquals("Builders", group.name)
        assertTrue(group.isFav)
        assertTrue(group.isPinned)
        assertEquals("Lead", group.flares["Ada Lovelace"])
        assertEquals("Design", group.flares["Grace"])
        assertEquals("Grace: Standup at 9", group.lastMessage)
        assertTrue(group.history?.first()?.dateHeader?.isNotBlank() == true)
    }

    @Test
    fun `cleared messages are hidden and unread count respects last read`() {
        val chatId = UUID.randomUUID().toString()
        val oldId = UUID.randomUUID().toString()
        val newId = UUID.randomUUID().toString()
        val ws = RemoteWorkspaceMapper.map(
            meId = me,
            profiles = listOf(ProfileDto(me, full_name = "Me", username = "me_user"), ProfileDto(other, full_name = "Other", username = "other_u")),
            chats = listOf(ChatDto(chatId, "direct")),
            members = listOf(
                ChatMemberDto(chatId, me, cleared_at = fiveMinAgo, last_read_at = minuteAgo),
                ChatMemberDto(chatId, other),
            ),
            messages = listOf(
                MessageDto(oldId, chatId, other, "Before clear", created_at = yesterday),
                MessageDto(newId, chatId, other, "After clear", created_at = now.minusSeconds(30).toString()),
            ),
            reactions = emptyList(),
            contacts = emptyList(),
            settingsRow = null,
            devices = emptyList(),
            blocks = emptyList(),
        )
        val chat = ws.chats.single()
        assertEquals(listOf("After clear"), chat.history?.map { it.text })
        assertNull(chat.history?.first()?.dateHeader?.takeIf { it == "Yesterday" })
        assertEquals(1, chat.unreadCount)
    }

    @Test
    fun `maps file poll and shared contact payloads`() {
        val chatId = UUID.randomUUID().toString()
        val msgId = UUID.randomUUID().toString()
        val file = RemoteJson.encodeFile(
            com.bunch.data.FileAttachment("12 KB", "https://example.com/a.txt", "a.txt", "text/plain"),
        )
        val poll = RemoteJson.encodePoll(
            com.bunch.data.PollData(
                "Lunch?",
                listOf(com.bunch.data.PollOption(id = "opt1", text = "Pizza", voters = listOf(other))),
            ),
        )
        val contact = RemoteJson.encodeSharedContact(
            com.bunch.data.SharedContactData("Grace", "grace_h"),
        )
        val ws = RemoteWorkspaceMapper.map(
            meId = me,
            profiles = listOf(ProfileDto(me, full_name = "Me", username = "me_user"), ProfileDto(other, full_name = "Other", username = "other_u")),
            chats = listOf(ChatDto(chatId, "group", "Group")),
            members = listOf(ChatMemberDto(chatId, me)),
            messages = listOf(
                MessageDto(msgId, chatId, me, "a.txt", kind = "file", file = file, created_at = minuteAgo),
                MessageDto(UUID.randomUUID().toString(), chatId, me, "Poll: Lunch?", kind = "poll", poll = poll, created_at = minuteAgo),
                MessageDto(UUID.randomUUID().toString(), chatId, me, "Contact: Grace", kind = "contact", shared_contact = contact, created_at = minuteAgo),
            ),
            reactions = emptyList(),
            contacts = emptyList(),
            settingsRow = null,
            devices = emptyList(),
            blocks = emptyList(),
        )
        val history = ws.chats.single().history.orEmpty()
        assertEquals("a.txt", history[0].file?.fileName)
        assertEquals("Pizza", history[1].poll?.options?.first()?.text)
        assertEquals(listOf("Other"), history[1].poll?.options?.first()?.voters)
        assertEquals("grace_h", history[2].sharedContact?.username)
    }

    @Test
    fun `timestamp parsing and formatting`() {
        assertEquals(parseTimestamp(now.toString()), now.toEpochMilli())
        assertNull(parseTimestamp(""))
        assertNull(parseTimestamp("not-a-date"))
        assertEquals("Today", formatDateHeader(System.currentTimeMillis()))
        assertEquals("Yesterday", formatDateHeader(System.currentTimeMillis() - 86400_000L))
        assertEquals(MsgStatus.READ, statusFromRemote("read"))
        assertEquals(MsgStatus.DELIVERED, statusFromRemote("DELIVERED"))
        assertEquals("sent", statusToRemote(null))
        assertEquals("2 June 2005", formatBirthdayLong("2005-06-02"))
    }

    @Test
    fun `ignores non portable local avatar uris and maps presence`() {
        val directId = UUID.randomUUID().toString()
        val publicAvatar = "http://10.0.2.2:54321/storage/v1/object/public/avatars/grace.png"
        val profiles = listOf(
            ProfileDto(me, "+91 90000 00011", "Ada", "Lovelace", "Ada Lovelace", "ada_l", avatar_url = "content://media/picker/99"),
            ProfileDto(other, "+91 90000 00012", "Grace", "Hopper", "Grace Hopper", "grace_h", avatar_url = publicAvatar),
        )
        val chats = listOf(ChatDto(directId, "direct", null, direct_key = "$me:$other"))
        val members = listOf(ChatMemberDto(directId, me), ChatMemberDto(directId, other))
        val ws = RemoteWorkspaceMapper.map(
            meId = me,
            profiles = profiles,
            chats = chats,
            members = members,
            messages = emptyList(),
            reactions = emptyList(),
            contacts = emptyList(),
            settingsRow = null,
            devices = emptyList(),
            blocks = emptyList(),
            presence = listOf(PresenceDto(other, true, now.toString())),
        )

        assertNull(ws.mePhoto)
        assertEquals(publicAvatar, ws.picsMap["Grace Hopper"])
        val direct = ws.chats.first()
        assertEquals(listOf(publicAvatar), direct.avatar)
        assertTrue(direct.isOnline)
    }

    @Test
    fun `blocker keeps profile details but receives no blocked account messages reactions or presence`() {
        val directId = UUID.randomUUID().toString()
        val incomingId = UUID.randomUUID().toString()
        val outgoingId = UUID.randomUUID().toString()
        val avatar = "https://example.com/blocked-avatar.png"
        val ws = RemoteWorkspaceMapper.map(
            meId = me,
            profiles = listOf(
                ProfileDto(me, full_name = "Ada Lovelace"),
                ProfileDto(
                    other,
                    phone = "+1 555 0100",
                    full_name = "Grace Hopper",
                    username = "grace_h",
                    bio = "Compiler pioneer",
                    avatar_url = avatar,
                ),
            ),
            chats = listOf(ChatDto(directId, "direct", direct_key = "$me:$other")),
            members = listOf(ChatMemberDto(directId, me), ChatMemberDto(directId, other)),
            messages = listOf(
                MessageDto(incomingId, directId, other, "Blocked incoming", created_at = minuteAgo),
                MessageDto(outgoingId, directId, me, "My outgoing", created_at = now.toString()),
            ),
            reactions = listOf(ReactionDto(outgoingId, other, "👍")),
            contacts = emptyList(),
            settingsRow = null,
            devices = emptyList(),
            blocks = listOf(BlockDto(me, "Grace Hopper", profile_id = other)),
            presence = listOf(PresenceDto(other, true, now.toString())),
        )

        val direct = ws.chats.single()
        assertEquals(setOf(other), ws.blockedUserIds)
        assertEquals("Grace Hopper", direct.name)
        assertEquals(listOf(avatar), direct.avatar)
        assertEquals("+1 555 0100", ws.personInfo["Grace Hopper"]?.phone)
        assertEquals("Compiler pioneer", ws.personInfo["Grace Hopper"]?.bio)
        assertEquals(listOf("My outgoing"), direct.history?.map { it.text })
        assertTrue(direct.history?.single()?.reactions.isNullOrEmpty())
        assertFalse(direct.isOnline)
        assertNull(direct.lastSeen)
    }

    @Test
    fun `blocked viewer sees masked blocker identity despite saved contact details and presence`() {
        val directId = UUID.randomUUID().toString()
        val contactId = UUID.randomUUID().toString()
        val ws = RemoteWorkspaceMapper.map(
            meId = me,
            profiles = listOf(
                ProfileDto(me, full_name = "Blocked viewer"),
                ProfileDto(
                    other,
                    phone = "+1 555 0199",
                    first_name = "Ada",
                    last_name = "Lovelace",
                    full_name = "Bunch User",
                    username = "",
                    bio = "Private biography",
                    avatar_url = "https://example.com/private-avatar.png",
                    blocked_by = true,
                ),
            ),
            chats = listOf(ChatDto(directId, "direct", direct_key = "$me:$other")),
            members = listOf(ChatMemberDto(directId, me), ChatMemberDto(directId, other)),
            messages = emptyList(),
            reactions = emptyList(),
            contacts = listOf(
                ContactDto(contactId, me, other, "Ada Saved", "ada_saved", "+1 555 0199"),
            ),
            settingsRow = null,
            devices = emptyList(),
            blocks = emptyList(),
            presence = listOf(PresenceDto(other, true, now.toString())),
        )

        val direct = ws.chats.single()
        assertEquals("Bunch User", ws.userIdToName[other])
        assertEquals("Bunch User", direct.name)
        assertNull(direct.originalName)
        assertTrue(direct.avatar.isEmpty())
        assertFalse(direct.isOnline)
        assertNull(direct.lastSeen)
        assertFalse("Ada Saved" in ws.extraContacts)
        assertFalse(ws.usernames.containsKey("Bunch User"))
        assertFalse(ws.picsMap.containsKey("Bunch User"))
        assertFalse(ws.personInfo.containsKey("Ada Saved"))
        assertFalse(ws.personInfo.containsKey("Bunch User"))
    }
}
