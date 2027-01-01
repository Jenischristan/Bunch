package com.bunch.data.remote

import com.bunch.data.formatDateHeader
import com.bunch.data.formatTime24
import com.bunch.workspace.WorkspaceSnapshot
import com.bunch.data.AppSettings
import com.bunch.data.BLOCKED_USER_NAME
import com.bunch.data.ChatItem
import com.bunch.data.DeviceEntry
import com.bunch.data.GroupMember
import com.bunch.data.PersonInfo



internal object RemoteWorkspaceMapper {
    /** Only HTTP(S) URLs are portable across devices and survive permission expiry. */
    private fun portableRef(ref: String?): String? =
        ref?.takeIf { it.isNotBlank() && (it.startsWith("http://") || it.startsWith("https://")) }

    fun map(
        meId: String,
        profiles: List<ProfileDto>,
        chats: List<ChatDto>,
        members: List<ChatMemberDto>,
        messages: List<MessageDto>,
        reactions: List<ReactionDto>,
        contacts: List<ContactDto>,
        settingsRow: SettingsDto?,
        devices: List<DeviceDto>,
        blocks: List<BlockDto>,
        presence: List<PresenceDto> = emptyList(),
        hiddenMessageIds: Set<String> = emptySet(),
        currentDeviceKey: String? = null,
        hasMoreByChat: Map<String, Boolean> = emptyMap(),
    ): WorkspaceSnapshot {
        val profileById = profiles.associateBy { it.id }
        val me = profileById[meId]
        val myMemberships = members.filter { it.user_id == meId && !it.is_hidden }
        val myChatIds = myMemberships.map { it.chat_id }.toSet()
        val messagesByChat = messages.filter { it.chat_id in myChatIds }.groupBy { it.chat_id }
        val membersByChat = members.groupBy { it.chat_id }
        val contactByUserId = contacts.filter { it.contact_id != null }.associateBy { it.contact_id }
        val contactById = contacts.associateBy { it.id }
        val blockedNames = blocks.map { it.name }.toSet()
        // Accounts that blocked the viewer: server-side masking already hides their
        // fields, but the client must not restore a saved contact name or picture.
        val maskedIds = profiles.filter { it.blocked_by && it.id != meId }.map { it.id }.toSet()
        val nowMs = System.currentTimeMillis()

        val userIdToName = mutableMapOf<String, String>()
        val nameToUserId = mutableMapOf<String, String>()
        val usernames = mutableMapOf<String, String>()
        val picsMap = mutableMapOf<String, String>()
        val personInfo = mutableMapOf<String, PersonInfo>()

        profiles.forEach { p ->
            val masked = p.id in maskedIds
            val name = when {
                p.id == meId -> me?.full_name?.ifBlank { "Me" }.orEmpty()
                masked -> BLOCKED_USER_NAME
                else -> p.full_name.ifBlank { p.username }
            }
            if (name.isNotBlank()) {
                userIdToName[p.id] = name
                if (p.id != meId || name !in nameToUserId) nameToUserId[name] = p.id
                if (!masked) {
                    if (p.username.isNotBlank()) usernames[name] = p.username
                    portableRef(p.avatar_url)?.let { picsMap[name] = it }
                    personInfo[name] = PersonInfo(
                        bio = p.bio,
                        birthday = formatBirthdayLong(p.dob),
                        phone = p.phone.orEmpty(),
                    )
                }
            }
        }
        contacts.forEach { c ->
            // A saved contact name must never reveal an account that blocked the viewer.
            if (c.contact_id != null && c.contact_id in maskedIds) return@forEach
            val name = c.display_name
            if (name.isNotBlank()) {
                c.username?.takeIf { it.isNotBlank() }?.let { usernames[name] = it }
                if (!personInfo.containsKey(name)) personInfo[name] = PersonInfo(phone = c.phone.orEmpty())
                if (c.contact_id != null) {
                    // The contact's custom display name is what the UI shows everywhere.
                    nameToUserId[name] = c.contact_id
                    userIdToName[c.contact_id] = name
                    val linkedProfile = profileById[c.contact_id]
                    portableRef(linkedProfile?.avatar_url)?.let { picsMap[name] = it }
                    if (linkedProfile != null) {
                        personInfo[name] = PersonInfo(
                            bio = linkedProfile.bio,
                            birthday = formatBirthdayLong(linkedProfile.dob),
                            phone = linkedProfile.phone.orEmpty(),
                        )
                    } else {
                        personInfo[name] = PersonInfo(phone = c.phone.orEmpty())
                    }
                }
            }
        }

        // Senders the viewer blocked. RLS hides their messages server side; filtering
        // here covers the cached workspace and Realtime events too. Resolves by saved
        // contact name when an older block row has no profile_id yet.
        val blockedUserIds = blocks.mapNotNull { block ->
            block.profile_id ?: profiles.firstOrNull { profile ->
                profile.id != meId && (
                    profile.full_name.equals(block.name, ignoreCase = true) ||
                        profile.username.equals(block.name, ignoreCase = true)
                    )
            }?.id
        }.toSet()
        val reactionsByMessage = reactions
            .filterNot { it.user_id in blockedUserIds }
            .groupBy { it.message_id }
        val onlineByUserId = presence
            .filterNot { it.user_id in maskedIds || it.user_id in blockedUserIds }
            .associate { p ->
                val seenMs = parseTimestamp(p.last_seen)
                // Heartbeats run every 15s; anything older than 45s is a disconnected device.
                val online = p.is_online && seenMs != null && nowMs - seenMs < 45 * 1000L
                p.user_id to (online to seenMs?.let { formatTime24(it) })
            }

        val chatDirectOtherId = mutableMapOf<String, String>()
        val chatItems = myMemberships.mapNotNull { mine ->
            val chat = chats.firstOrNull { it.id == mine.chat_id } ?: return@mapNotNull null
            val otherMembers = membersByChat[chat.id].orEmpty().filter { it.user_id != meId }
            val isSelfChat = chat.kind == "direct" && chat.direct_key == "self:$meId"
            val otherId = if (chat.kind == "direct" && !isSelfChat) otherMembers.firstOrNull()?.user_id else null
            if (otherId != null) chatDirectOtherId[chat.id] = otherId
            val displayName = when {
                isSelfChat -> me?.full_name?.ifBlank { "Me" } ?: "Me"
                otherId != null -> if (otherId in maskedIds) {
                    BLOCKED_USER_NAME
                } else {
                    contactByUserId[otherId]?.display_name
                        ?: profileById[otherId]?.full_name?.ifBlank { profileById[otherId]?.username }.orEmpty()
                }
                else -> chat.name.orEmpty()
            }

            val memberNames = membersByChat[chat.id].orEmpty().mapNotNull { m ->
                userIdToName[m.user_id]?.let { name -> GroupMember(name, m.role == "admin") }
            }
            val flares = membersByChat[chat.id].orEmpty().mapNotNull { m ->
                val name = userIdToName[m.user_id] ?: return@mapNotNull null
                m.flare?.takeIf { it.isNotBlank() }?.let { name to it }
            }.toMap()
            val avatar = when {
                isSelfChat -> listOfNotNull(portableRef(me?.avatar_url))
                otherId != null -> if (otherId in maskedIds) {
                    emptyList()
                } else {
                    listOfNotNull(portableRef(profileById[otherId]?.avatar_url))
                }
                else -> chat.avatar_refs.mapNotNull { portableRef(it) }
            }
            val rawMessages = messagesByChat[chat.id].orEmpty()
            val clearedMs = mine.cleared_at?.let { parseTimestamp(it) }
            val lastReadMs = mine.last_read_at?.let { parseTimestamp(it) }
            val visibleMessages = rawMessages.filter { m ->
                val ms = parseTimestamp(m.created_at)
                val blockedSender = m.sender_id != null && m.sender_id in blockedUserIds
                !blockedSender && m.id !in hiddenMessageIds &&
                    (clearedMs == null || (ms != null && ms > clearedMs))
            }
            val history = visibleMessages.map { m ->
                val senderProfile = m.sender_id?.let { profileById[it] }
                val senderName = senderProfile?.full_name?.ifBlank { senderProfile.username }.orEmpty()
                m.toChatMessage(
                    meId = meId,
                    senderName = senderName,
                    userIdToName = userIdToName,
                    nowMs = nowMs,
                    reactions = reactionsByMessage[m.id].orEmpty(),
                )
            }.mapIndexed { idx, msg ->
                val ms = parseTimestamp(visibleMessages[idx].created_at)
                val header = ms?.let { formatDateHeader(it) }
                val prevMs = visibleMessages.getOrNull(idx - 1)?.let { parseTimestamp(it.created_at) }
                val prevHeader = prevMs?.let { formatDateHeader(it) }
                if (header != null && header != prevHeader) msg.copy(dateHeader = header) else msg
            }
            val last = history.lastOrNull()
            val lastMsg = visibleMessages.lastOrNull()
            val lastMs = lastMsg?.let { parseTimestamp(it.created_at) }
            val previewBody = when {
                lastMsg == null -> ""
                lastMsg.body.isNotBlank() -> lastMsg.body
                last?.file != null -> last.file.fileName.ifBlank { "Attachment" }
                last?.poll != null -> "Poll: ${last.poll.question}"
                last?.sharedContact != null -> "Contact: ${last.sharedContact.name}"
                else -> ""
            }
            val lastText = when {
                lastMsg == null -> ""
                lastMsg.sender_id == meId -> previewBody
                chat.kind == "group" -> {
                    val s = userIdToName[lastMsg.sender_id].orEmpty()
                    if (s.isNotBlank() && previewBody.isNotBlank()) "$s: $previewBody" else previewBody
                }
                else -> previewBody
            }
            val unread = visibleMessages.count { m ->
                m.kind != "system" && m.sender_id != meId &&
                    (lastReadMs == null || (parseTimestamp(m.created_at) ?: 0L) > lastReadMs)
            }
            if (chat.kind == "group") {
                personInfo[displayName] = PersonInfo(bio = chat.description)
            }
            ChatItem(
                id = chat.id,
                name = displayName,
                originalName = if (otherId != null && otherId in maskedIds) null else if (otherId != null) profileById[otherId]?.full_name else null,
                isGroup = chat.kind == "group",
                isSupport = false,
                avatar = avatar,
                lastMessage = lastText,
                lastTime = lastMs?.let { formatTime24(it) }.orEmpty(),
                unreadCount = unread,
                status = if (last?.isMe == true) last.status else null,
                isFav = mine.is_fav,
                isPinned = mine.is_pinned,
                isOnline = isSelfChat || (otherId != null && otherId !in maskedIds && onlineByUserId[otherId]?.first == true),
                lastSeen = if (isSelfChat || otherId in maskedIds) null else otherId?.let { onlineByUserId[it]?.second },
                isMuted = mine.is_muted,
                // "Blocked" is only ever the viewer's own block; a runtime block by the
                // other party is rendered as a masked profile, not as a blocked chat.
                isBlocked = (otherId != null && otherId in blockedUserIds) || displayName in blockedNames,
                members = memberNames,
                flares = flares,
                history = history,
                colorIndex = (chat.id.hashCode() and Int.MAX_VALUE) % 7,
                hasMoreHistory = hasMoreByChat[chat.id] == true,
            )
        }.sortedWith(
            compareByDescending<ChatItem> { it.isPinned }
                .thenByDescending { parseTimestamp(messagesByChat[it.id]?.lastOrNull()?.created_at) ?: 0L },
        )

        val settings = settingsRow?.let { r ->
            AppSettings(
                enterSends = r.enter_sends,
                receipts = r.receipts,
                fontSize = r.font_size,
                defaultEmoji = r.default_emoji,
                themeMode = r.theme_mode,
                colorScheme = r.color_scheme,
                doodleStyle = r.doodle_style,
                appIcon = r.app_icon,
                uname = me?.username.orEmpty(),
                hasPass = true,
                photoPrivacy = r.photo_privacy,
                seenPrivacy = r.seen_privacy,
                onlinePrivacy = r.online_privacy,
                aboutPrivacy = r.about_privacy,
                linksPrivacy = r.links_privacy,
                groupsPrivacy = r.groups_privacy,
                autoDownload = r.auto_download,
                notifications = r.notifications,
                backupLabel = r.backup_label,
            )
        } ?: AppSettings(uname = me?.username.orEmpty(), hasPass = true)

        val contactNames = contacts
            .filterNot { it.contact_id != null && it.contact_id in maskedIds }
            .map { it.display_name }
            .distinct()
        fun displayDevice(dev: DeviceDto): DeviceEntry {
            val isCurrent = dev.device_key == currentDeviceKey
            return DeviceEntry(
                name = if (isCurrent) "This phone" else dev.name,
                subtitle = if (isCurrent) {
                    listOf(dev.name, dev.subtitle)
                        .filter { s -> s.isNotBlank() && !s.equals("This phone", ignoreCase = true) }
                        .distinct().joinToString(" · ")
                } else dev.subtitle,
                isCurrent = isCurrent,
            )
        }
        val deviceEntries = devices.map(::displayDevice)
        return WorkspaceSnapshot(
            meId = meId,
            meName = me?.full_name?.ifBlank { "Me" }.orEmpty().ifBlank { "Me" },
            meFirst = me?.first_name.orEmpty(),
            meLast = me?.last_name.orEmpty(),
            meDob = me?.dob.orEmpty(),
            mePhone = me?.phone.orEmpty(),
            mePhoto = portableRef(me?.avatar_url),
            chats = chatItems,
            personInfo = personInfo,
            usernames = usernames,
            picsMap = picsMap,
            baseContacts = emptyList(),
            extraContacts = contactNames,
            blockedNames = blockedNames,
            blockedUserIds = blockedUserIds,
            devices = deviceEntries,
            deviceKeys = devices.associate { displayDevice(it).name to it.device_key },
            settings = settings,
            nameToUserId = nameToUserId,
            userIdToName = userIdToName,
            chatDirectOtherId = chatDirectOtherId,
            hiddenMessageIds = hiddenMessageIds,
        )
    }
}
