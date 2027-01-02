package com.bunch.data

import kotlinx.serialization.Serializable

import androidx.compose.runtime.Immutable
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

const val DELETED_MESSAGE_TEXT = "This message was deleted"

/** Shown instead of the real name when the account owner has blocked the viewer. */
const val BLOCKED_USER_NAME = "Bunch User"

@Serializable
enum class MsgStatus { PENDING, SENT, DELIVERED, READ }

enum class MainTab { CHATS, GROUPS, SETTINGS, PROFILE, FAVOURITES }

enum class PreviewMode { NORMAL, LOADING, ERROR, EMPTY }

@Serializable
@Immutable
data class FileAttachment(
    val size: String,
    val uriString: String? = null,
    val fileName: String = "",
    val mimeType: String = "",
    val isImage: Boolean = false,
    val isVideo: Boolean = false,
) {
    val isGif: Boolean
        get() = mimeType.equals("image/gif", ignoreCase = true) ||
            fileName.lowercase(Locale.US).endsWith(".gif")

    val isVisualMedia: Boolean
        get() = isImage || isVideo || isGif
}

@Serializable
@Immutable
data class PollOption(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val voters: List<String> = emptyList(),
)

@Serializable
@Immutable
data class PollData(
    val question: String,
    val options: List<PollOption>,
    val showVoters: Boolean = true,
    val allowRevote: Boolean = true,
    val allowMultiple: Boolean = false,
)

@Serializable
@Immutable
data class SharedContactData(
    val name: String,
    val username: String,
    val avatarRef: String? = null,
    val colorIndex: Int = 0,
)

@Immutable
data class RecentFileEntry(
    val name: String,
    val size: String,
    val uriString: String,
    val mimeType: String,
    val timestampMs: Long = System.currentTimeMillis(),
) {
    val isImage: Boolean get() = mimeType.startsWith("image/") ||
        listOf(".jpg", ".jpeg", ".png", ".webp", ".gif", ".heic").any { name.lowercase().endsWith(it) }
    val isVideo: Boolean get() = mimeType.startsWith("video/") ||
        listOf(".mp4", ".mov", ".mkv", ".webm", ".avi").any { name.lowercase().endsWith(it) }
}

// No @Immutable: ChatMessage is a lazy-layout item model with nested poll/reaction
// collections. Under Strong Skipping Mode, reference equality (===) avoids O(N)
// structural comparisons of full message bodies while scrolling.
@Serializable
data class ChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val dateHeader: String? = null,
    val isMe: Boolean = false,
    val sender: String = "",
    val text: String,
    val time: String,
    val status: MsgStatus? = null,
    val quote: String? = null,
    val forwarded: Boolean = false,
    val pinned: Boolean = false,
    val file: FileAttachment? = null,
    val poll: PollData? = null,
    val sharedContact: SharedContactData? = null,
    val reactions: Map<String, Int> = emptyMap(),
    val myReaction: String? = null,
    val isSecurityAlert: Boolean = false,
    val isSystem: Boolean = false,
    val isDeleted: Boolean = false,
    /** ISO-8601 creation timestamp from the server; blank for local-only sends. */
    val createdAt: String = "",
)

@Serializable
@Immutable
data class GroupMember(
    val name: String,
    val isAdmin: Boolean,
)

// No @Immutable: ChatItem carries the entire chat history (List<ChatMessage>) and
// feeds MainShellScreen's LazyColumn. @Immutable would force recursive O(N)
// .equals() over every message on each recomposition pass during scrolling.
@Serializable
data class ChatItem(
    val id: String,
    val name: String,
    val originalName: String? = null,
    val isGroup: Boolean = false,
    val isSupport: Boolean = false,
    val avatar: List<String> = emptyList(), // 1 item for single photo, >1 for collage, "support" for kitty icon
    val lastMessage: String,
    val lastTime: String,
    val unreadCount: Int = 0,
    val status: MsgStatus? = null,
    val isFav: Boolean = false,
    val isPinned: Boolean = false,
    val isOnline: Boolean = false,
    val lastSeen: String? = null,
    val isMuted: Boolean = false,
    val isBlocked: Boolean = false,
    val members: List<GroupMember> = emptyList(),
    val flares: Map<String, String> = emptyMap(),
    val history: List<ChatMessage>? = null,
    val colorIndex: Int = 0,
    /** True when older messages exist on the server beyond the loaded page. */
    val hasMoreHistory: Boolean = false,
    val loadingOlderHistory: Boolean = false,
)

@Serializable
@Immutable
data class PersonInfo(
    val bio: String = "",
    val birthday: String = "",
    val phone: String = "",
)

@Serializable
@Immutable
data class DeviceEntry(
    val name: String,
    val subtitle: String,
    val isCurrent: Boolean = false,
)

@Immutable
data class CountryCode(
    val iso: String,
    val name: String,
    val dial: String,
)

@Serializable
@Immutable
data class AppSettings(
    val enterSends: Boolean = true,
    val receipts: Boolean = true,
    val fontSize: String = "Medium",
    val defaultEmoji: String = "👍",
    val themeMode: String = "System",
    val colorScheme: String = "Lagoon",
    val doodleStyle: String = "Classic Cats",
    val appIcon: String = "Lagoon",
    val uname: String = "",
    val hasPass: Boolean = false,
    val photoPrivacy: String = "My contacts",
    val seenPrivacy: String = "My contacts",
    val onlinePrivacy: String = "Everyone",
    val aboutPrivacy: String = "Everyone",
    val linksPrivacy: String = "My contacts",
    val groupsPrivacy: String = "Everyone",
    val autoDownload: String = "Wi-Fi only",
    val notifications: Boolean = true,
    val backupLabel: String = "Never",
) {
    val fontScale: Float
        get() = when (fontSize) {
            "Small" -> 0.88f
            "Large" -> 1.18f
            else -> 1.0f
        }
}

@Immutable
data class SheetAction(
    val label: String,
    val isDanger: Boolean = false,
    val onClick: () -> Unit,
)

@Immutable
data class FormFieldSpec(
    val key: String,
    val placeholder: String,
    val initialValue: String = "",
    val isPassword: Boolean = false,
    val isMultiline: Boolean = false,
    val isPhone: Boolean = false,
    val maxLength: Int = 60,
)

sealed interface DialogState {
    data class ActionSheet(
        val title: String,
        val actions: List<SheetAction>,
    ) : DialogState

    data class FormSheet(
        val title: String,
        val fields: List<FormFieldSpec>,
        val submitLabel: String,
        val onSubmit: suspend (List<String>) -> String?, // returns error message or null on success
    ) : DialogState
}

enum class OnboardingStep(val dot: Int) {
    WELCOME(0),
    PHONE(1),
    LOGIN(2),
    FORGOT(2),
    ACCOUNT(2),
    PROFILE(3),
    CODE(3),
}

object BunchFormatting {
    private val PHOTO_PATH_REGEX = Regex("^\\d{4}/\\d{2}/\\d{2}/.*")
    private val TIME_24_REGEX = Regex("^(\\d{1,2}):(\\d\\d)$")
    private val UNSAFE_NAME_REGEX = Regex("[<>&\"'`]")
    private val USERNAME_REGEX = Regex("[^a-z0-9_]")
    private val RECOVERY_CODE_REGEX = Regex("[^A-Z0-9]")
    private val CLEAN_URL_REGEX = Regex("^https?://(www\\.)?")
    private val TIME_24_FMT = ThreadLocal.withInitial { SimpleDateFormat("HH:mm", Locale.US) }
    private val ISO_DATE_FMT = ThreadLocal.withInitial { SimpleDateFormat("yyyy-MM-dd", Locale.US) }
    private val LONG_DATE_FMT = ThreadLocal.withInitial { SimpleDateFormat("d MMMM yyyy", Locale.UK) }

    fun px(pathOrUri: String): String = when {
        pathOrUri.isBlank() -> ""
        pathOrUri.startsWith("http") ||
            pathOrUri.startsWith("content:") ||
            pathOrUri.startsWith("file:") ||
            pathOrUri.startsWith("data:") ||
            pathOrUri == "support" -> pathOrUri
        PHOTO_PATH_REGEX.matches(pathOrUri) ->
            "https://cdn.pixabay.com/photo/$pathOrUri.jpg"
        else -> {
            val base = com.bunch.data.remote.SupabaseConfig.url.trimEnd('/')
            if (base.isEmpty()) "" else "$base/storage/v1/object/public/avatars/${pathOrUri.trimStart('/')}"
        }
    }

    fun formatTime12(raw: String): String {
        val match = TIME_24_REGEX.matchEntire(raw.trim()) ?: return raw
        val h = match.groupValues[1].toIntOrNull() ?: return raw
        val m = match.groupValues[2]
        val h12 = if (h % 12 == 0) 12 else h % 12
        val suffix = if (h < 12) "AM" else "PM"
        return "$h12:$m $suffix"
    }

    fun currentTime24(): String {
        return TIME_24_FMT.get()!!.format(Date())
    }

    fun sanitizeName(input: String): String {
        return input.replace(UNSAFE_NAME_REGEX, "").trim()
    }

    fun formatUsername(name: String, overrideUname: String?): String {
        val raw = (overrideUname?.takeIf { it.isNotBlank() } ?: name)
            .lowercase(Locale.US)
            .replace(USERNAME_REGEX, "")
        return "@$raw"
    }

    fun formatRecoveryCode(code: String): String {
        val clean = code.uppercase(Locale.US).replace(RECOVERY_CODE_REGEX, "")
        return if (clean.length >= 10) "${clean.substring(0, 5)}-${clean.substring(5, 10)}" else clean
    }

    fun formatBirthdayLong(isoDate: String): String {
        return try {
            val date = ISO_DATE_FMT.get()?.parse(isoDate) ?: return isoDate
            LONG_DATE_FMT.get()!!.format(date)
        } catch (_: Exception) {
            isoDate
        }
    }

    fun fileSizeLabel(bytes: Long): String {
        return if (bytes < 1048576L) {
            "${maxOf(1L, Math.round(bytes / 1024.0))} KB"
        } else {
            String.format(Locale.US, "%.1f MB", bytes / 1048576.0)
        }
    }

    fun fileExtension(name: String): String {
        return if (name.contains('.')) name.substringAfterLast('.').uppercase(Locale.US) else ""
    }

    fun cleanUrlDisplay(url: String): String {
        return url.replaceFirst(CLEAN_URL_REGEX, "")
    }
}
