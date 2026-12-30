package com.example.data.remote

import com.example.data.formatTime24
import com.example.data.ChatMessage
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

/** Shared DTO → domain conversion for workspace snapshots and Realtime messages. */
internal fun MessageDto.toChatMessage(
    meId: String?,
    senderName: String,
    userIdToName: Map<String, String>,
    nowMs: Long,
    reactions: List<ReactionDto> = emptyList(),
): ChatMessage = ChatMessage(
    id = id,
    dateHeader = null, // Filled by the Workspace reconciler on day boundaries.
    isMe = meId != null && sender_id == meId,
    sender = senderName,
    text = body,
    time = formatTime24(parseTimestamp(created_at) ?: nowMs),
    status = statusFromRemote(status),
    quote = quote,
    forwarded = forwarded,
    pinned = pinned,
    file = RemoteJson.decodeFile(file),
    poll = RemoteJson.decodePoll(poll)?.let { p ->
        p.copy(options = p.options.map { opt ->
            opt.copy(voters = opt.voters.map { v -> userIdToName[v] ?: v })
        })
    },
    sharedContact = RemoteJson.decodeSharedContact(shared_contact),
    reactions = reactions.groupingBy { it.emoji }.eachCount(),
    myReaction = reactions.firstOrNull { it.user_id == meId }?.emoji,
    isSystem = kind == "system",
    createdAt = created_at,
)
