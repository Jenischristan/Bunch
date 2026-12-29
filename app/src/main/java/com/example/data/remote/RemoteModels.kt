package com.example.data.remote

import com.example.data.FileAttachment
import com.example.data.MsgStatus
import com.example.data.PollData
import com.example.data.PollOption
import com.example.data.SharedContactData
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.text.SimpleDateFormat
import java.time.Instant
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

@Serializable
data class ProfileDto(
    val id: String,
    val phone: String? = null,
    val first_name: String = "",
    val last_name: String = "",
    val full_name: String = "",
    val username: String = "",
    val dob: String? = null,
    val bio: String = "",
    val avatar_url: String? = null,
)

@Serializable
data class ChatDto(
    val id: String,
    val kind: String = "group",
    val name: String? = null,
    val avatar_refs: List<String> = emptyList(),
    val description: String = "",
    val created_by: String? = null,
    val direct_key: String? = null,
    val created_at: String = "",
    val updated_at: String = "",
)

@Serializable
data class ChatMemberDto(
    val chat_id: String,
    val user_id: String,
    val role: String = "member",
    val is_pinned: Boolean = false,
    val is_fav: Boolean = false,
    val is_muted: Boolean = false,
    val is_hidden: Boolean = false,
    val flare: String? = null,
    val last_read_at: String? = null,
    val cleared_at: String? = null,
)

@Serializable
data class MessageDto(
    val id: String,
    val chat_id: String,
    val sender_id: String? = null,
    val body: String = "",
    val kind: String = "text",
    val quote: String? = null,
    val forwarded: Boolean = false,
    val pinned: Boolean = false,
    val status: String = "sent",
    val file: JsonObject? = null,
    val poll: JsonObject? = null,
    val shared_contact: JsonObject? = null,
    val created_at: String = "",
    val updated_at: String = "",
)

@Serializable
data class ReactionDto(
    val message_id: String,
    val user_id: String,
    val emoji: String,
)

@Serializable
data class ContactDto(
    val id: String,
    val owner_id: String,
    val contact_id: String? = null,
    val display_name: String,
    val username: String? = null,
    val phone: String? = null,
)

@Serializable
data class SettingsDto(
    val user_id: String,
    val enter_sends: Boolean = true,
    val receipts: Boolean = true,
    val font_size: String = "Medium",
    val default_emoji: String = "👍",
    val theme_mode: String = "System",
    val color_scheme: String = "Lagoon",
    val doodle_style: String = "Classic Cats",
    val app_icon: String = "Lagoon",
    val photo_privacy: String = "My contacts",
    val seen_privacy: String = "My contacts",
    val online_privacy: String = "Everyone",
    val about_privacy: String = "Everyone",
    val links_privacy: String = "My contacts",
    val groups_privacy: String = "Everyone",
    val auto_download: String = "Wi-Fi only",
    val notifications: Boolean = true,
    val backup_label: String = "Never",
)

@Serializable
data class DeviceDto(
    val id: String,
    val user_id: String,
    val device_key: String,
    val name: String,
    val subtitle: String = "",
)

@Serializable
data class BlockDto(
    val owner_id: String,
    val name: String,
    val profile_id: String? = null,
)

@Serializable
data class PresenceDto(
    val user_id: String,
    val is_online: Boolean = false,
    val last_seen: String = "",
)

@Serializable
data class ProfileLookupDto(
    val id: String,
    val full_name: String = "",
    val username: String = "",
    val phone: String? = null,
    val avatar_url: String? = null,
    val bio: String = "",
    val dob: String? = null,
)

@Serializable
data class FilePayloadDto(
    val fileName: String = "",
    val size: String = "",
    val mimeType: String = "",
    val uriString: String? = null,
    val storagePath: String? = null,
    val isImage: Boolean = false,
    val isVideo: Boolean = false,
)

@Serializable
data class PollOptionPayloadDto(
    val id: String,
    val text: String,
    val voters: List<String> = emptyList(),
)

@Serializable
data class PollPayloadDto(
    val question: String,
    val options: List<PollOptionPayloadDto>,
    val showVoters: Boolean = true,
    val allowRevote: Boolean = true,
    val allowMultiple: Boolean = false,
)

@Serializable
data class SharedContactPayloadDto(
    val name: String,
    val username: String = "",
    val avatarRef: String? = null,
    val colorIndex: Int = 0,
)

object RemoteJson {
    val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    fun encodeFile(file: FileAttachment?): JsonObject? =
        file?.let {
            json.encodeToJsonElement(
                FilePayloadDto(
                    fileName = it.fileName,
                    size = it.size,
                    mimeType = it.mimeType,
                    uriString = it.uriString,
                    isImage = it.isImage,
                    isVideo = it.isVideo,
                ),
            ).jsonObject
        }

    fun decodeFile(obj: JsonObject?): FileAttachment? {
        if (obj == null) return null
        return runCatching {
            val d = json.decodeFromJsonElement<FilePayloadDto>(obj)
            FileAttachment(
                size = d.size,
                uriString = d.uriString,
                fileName = d.fileName,
                mimeType = d.mimeType,
                isImage = d.isImage,
                isVideo = d.isVideo,
            )
        }.getOrNull()
    }

    fun withSignedUrl(obj: JsonObject?, url: String?): JsonObject? {
        if (obj == null || url.isNullOrBlank()) return obj
        return buildJsonObject {
            obj.forEach { (k, v) -> put(k, v) }
            put("uriString", url)
        }
    }

    fun storagePath(obj: JsonObject?): String? =
        obj?.get("storagePath")?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }

    fun withStoragePath(obj: JsonObject?, path: String): JsonObject? {
        if (obj == null) return null
        return buildJsonObject {
            obj.forEach { (k, v) -> put(k, v) }
            put("storagePath", path)
        }
    }

    fun encodePoll(poll: PollData?): JsonObject? =
        poll?.let {
            json.encodeToJsonElement(
                PollPayloadDto(
                    question = it.question,
                    options = it.options.map { o -> PollOptionPayloadDto(o.id, o.text, o.voters) },
                    showVoters = it.showVoters,
                    allowRevote = it.allowRevote,
                    allowMultiple = it.allowMultiple,
                ),
            ).jsonObject
        }

    fun decodePoll(obj: JsonObject?): PollData? {
        if (obj == null) return null
        return runCatching {
            val d = json.decodeFromJsonElement<PollPayloadDto>(obj)
            PollData(
                question = d.question,
                options = d.options.map { PollOption(it.id, it.text, it.voters) },
                showVoters = d.showVoters,
                allowRevote = d.allowRevote,
                allowMultiple = d.allowMultiple,
            )
        }.getOrNull()
    }

    fun encodeSharedContact(contact: SharedContactData?): JsonObject? =
        contact?.let {
            json.encodeToJsonElement(
                SharedContactPayloadDto(it.name, it.username, it.avatarRef, it.colorIndex),
            ).jsonObject
        }

    fun decodeSharedContact(obj: JsonObject?): SharedContactData? {
        if (obj == null) return null
        return runCatching {
            val d = json.decodeFromJsonElement<SharedContactPayloadDto>(obj)
            SharedContactData(d.name, d.username, d.avatarRef, d.colorIndex)
        }.getOrNull()
    }
}

internal fun parseTimestamp(raw: String?): Long? {
    if (raw.isNullOrBlank()) return null
    return runCatching { Instant.parse(raw).toEpochMilli() }.getOrNull()
        ?: runCatching {
            SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSX", Locale.US)
                .apply { timeZone = TimeZone.getTimeZone("UTC") }
                .parse(raw)?.time
        }.getOrNull()
}

internal fun formatBirthdayLong(iso: String?): String {
    if (iso.isNullOrBlank()) return ""
    val parts = iso.split("-")
    if (parts.size != 3) return iso
    val month = parts[1].toIntOrNull() ?: return iso
    val monthName = SimpleDateFormat("MMMM", Locale.US).format(
        Calendar.getInstance().apply { set(Calendar.MONTH, month - 1) }.time,
    )
    return "${parts[2].toIntOrNull() ?: parts[2]} $monthName ${parts[0]}"
}

internal fun statusFromRemote(raw: String?): MsgStatus? = when (raw?.lowercase()) {
    "pending" -> MsgStatus.PENDING
    "sent" -> MsgStatus.SENT
    "delivered" -> MsgStatus.DELIVERED
    "read" -> MsgStatus.READ
    else -> null
}

internal fun statusToRemote(status: MsgStatus?): String = when (status) {
    MsgStatus.READ -> "read"
    MsgStatus.DELIVERED -> "delivered"
    else -> "sent"
}

internal fun JsonElement?.asText(): String? = this?.jsonPrimitive?.content
