package com.bunch.data

import android.content.Context
import androidx.core.content.edit
import android.os.Build
import java.io.File
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.UUID
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/** Static UI option lists and country codes. No demo accounts, contacts or chats. */
object BunchOptions {
    val privacyOptions = listOf("Everyone", "My contacts", "Nobody")
    val fontOptions = listOf("Small", "Medium", "Large")
    val emojiOptions = listOf("👍", "❤️", "😂", "😮", "😢", "🙏", "🔥", "🎉")
    val themeOptions = listOf("System", "Light", "Dark")
    val iconOptions = com.bunch.AppIcons.options
    val autoDownloadOptions = listOf("Always", "Wi-Fi only", "Never")

    val countries: List<CountryCode> = listOf(
        CountryCode("IN", "India", "91"),
        CountryCode("LK", "Sri Lanka", "94"),
        CountryCode("SG", "Singapore", "65"),
        CountryCode("MY", "Malaysia", "60"),
        CountryCode("AE", "United Arab Emirates", "971"),
        CountryCode("SA", "Saudi Arabia", "966"),
        CountryCode("QA", "Qatar", "974"),
        CountryCode("KW", "Kuwait", "965"),
        CountryCode("OM", "Oman", "968"),
        CountryCode("BD", "Bangladesh", "880"),
        CountryCode("PK", "Pakistan", "92"),
        CountryCode("NP", "Nepal", "977"),
        CountryCode("US", "United States", "1"),
        CountryCode("CA", "Canada", "1"),
        CountryCode("GB", "United Kingdom", "44"),
        CountryCode("IE", "Ireland", "353"),
        CountryCode("DE", "Germany", "49"),
        CountryCode("FR", "France", "33"),
        CountryCode("IT", "Italy", "39"),
        CountryCode("ES", "Spain", "34"),
        CountryCode("NL", "Netherlands", "31"),
        CountryCode("AU", "Australia", "61"),
        CountryCode("NZ", "New Zealand", "64"),
        CountryCode("JP", "Japan", "81"),
        CountryCode("KR", "South Korea", "82"),
        CountryCode("CN", "China", "86"),
        CountryCode("ID", "Indonesia", "62"),
        CountryCode("PH", "Philippines", "63"),
        CountryCode("TH", "Thailand", "66"),
        CountryCode("VN", "Vietnam", "84"),
        CountryCode("BR", "Brazil", "55"),
        CountryCode("MX", "Mexico", "52"),
        CountryCode("ZA", "South Africa", "27"),
        CountryCode("NG", "Nigeria", "234"),
        CountryCode("KE", "Kenya", "254"),
        CountryCode("EG", "Egypt", "20"),
        CountryCode("TR", "Turkey", "90"),
        CountryCode("RU", "Russia", "7"),
    )
}

/**
 * Device-local preferences only (theme, app lock PIN, recently picked files).
 * Accounts, contacts, chats and messages live exclusively in Supabase.
 */
class BunchLocalStore(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("bunch_lagoon_prefs", Context.MODE_PRIVATE)
    private val random = SecureRandom()

    fun sha256(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    private val pinIterations = 120_000

    /** Creates a salted, slow PBKDF2 hash for a 4-digit AppLock PIN. */
    fun hashPin(pin: String): String {
        val salt = ByteArray(16).also { random.nextBytes(it) }
        val hash = pbkdf2Pin(pin, salt, pinIterations)
        return "pbkdf2$$pinIterations$${hex(salt)}$${hex(hash)}"
    }

    /** Verifies a PIN against a stored PBKDF2 hash, migrating legacy SHA-256 hashes on success. */
    fun verifyPin(pin: String, encoded: String?): Boolean {
        if (encoded == null) return true
        val parts = encoded.split('$')
        if (parts.size == 4 && parts[0] == "pbkdf2") {
            val iterations = parts[1].toIntOrNull() ?: return false
            val salt = unhex(parts[2]) ?: return false
            val expected = unhex(parts[3]) ?: return false
            return !(iterations < 10_000 || salt.size < 8 || expected.size < 16) && MessageDigest.isEqual(pbkdf2Pin(pin, salt, iterations), expected)
        }
        // Legacy unsalted hash from earlier builds: verify once, then upgrade to PBKDF2.
        if (MessageDigest.isEqual(
                sha256("bunch_applock_v1|$pin").toByteArray(Charsets.UTF_8),
                encoded.toByteArray(Charsets.UTF_8),
            )
        ) {
            saveAppLockPinHash(hashPin(pin))
            return true
        }
        return false
    }

    private fun pbkdf2Pin(pin: String, salt: ByteArray, iterations: Int): ByteArray =
        SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            .generateSecret(PBEKeySpec(pin.toCharArray(), salt, iterations, 256))
            .encoded

    private fun hex(bytes: ByteArray): String = bytes.joinToString("") { "%02x".format(it) }

    private fun unhex(value: String): ByteArray? = runCatching {
        if (value.length % 2 != 0) return null
        ByteArray(value.length / 2) { i ->
            value.substring(i * 2, i * 2 + 2).toInt(16).toByte()
        }
    }.getOrNull()

    fun loadAppLockFailedAttempts(): Int = prefs.getInt("applock_failed_attempts", 0)

    fun saveAppLockFailedAttempts(count: Int) {
        prefs.edit { putInt("applock_failed_attempts", count) }
    }

    fun loadAppLockLockedUntilMs(): Long = prefs.getLong("applock_locked_until_ms", 0L)

    fun saveAppLockLockedUntilMs(untilMs: Long) {
        prefs.edit { putLong("applock_locked_until_ms", untilMs) }
    }

    fun clearAppLockFailures() {
        prefs.edit {
            remove("applock_failed_attempts")
            remove("applock_locked_until_ms")
        }
    }

    fun newRecoveryCode(): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return buildString(10) {
            repeat(10) { append(alphabet[random.nextInt(alphabet.length)]) }
        }
    }

    fun loadDarkOverride(): Boolean? =
        if (prefs.contains("dark_override")) prefs.getBoolean("dark_override", false) else null

    fun saveDarkOverride(dark: Boolean?) {
        if (dark == null) prefs.edit { remove("dark_override") }
        else prefs.edit { putBoolean("dark_override", dark) }
    }

    fun loadAppLockEnabled(): Boolean = prefs.getBoolean("applock_enabled", false)

    fun saveAppLockEnabled(enabled: Boolean) {
        prefs.edit { putBoolean("applock_enabled", enabled) }
    }

    fun loadAppLockPinHash(): String? = prefs.getString("applock_pin_hash", null)?.takeIf { it.isNotBlank() }

    fun saveAppLockPinHash(hash: String?) {
        if (hash.isNullOrBlank()) prefs.edit { remove("applock_pin_hash") }
        else prefs.edit { putString("applock_pin_hash", hash) }
    }

    fun loadAppLockTimeoutSec(): Int = prefs.getInt("applock_timeout_sec", 0)

    fun saveAppLockTimeoutSec(seconds: Int) {
        prefs.edit { putInt("applock_timeout_sec", seconds) }
    }

    fun loadAppIcon(): String = prefs.getString("launcher_icon", "") ?: ""

    fun saveAppIcon(label: String) {
        prefs.edit { putString("launcher_icon", label) }
    }

    fun loadColorScheme(): String = prefs.getString("color_scheme", "Lagoon") ?: "Lagoon"

    fun saveColorScheme(label: String) {
        val trimmed = label.trim()
        if (trimmed.isEmpty()) return
        prefs.edit { putString("color_scheme", trimmed) }
    }

    /** Most recently chosen color schemes, newest first, capped at six. */
    fun loadRecentColorSchemes(): List<String> =
        prefs.getString("recent_color_schemes", null)
            ?.split(',')
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?.distinctBy { it.lowercase() }
            ?.take(6)
            ?: emptyList()

    fun saveRecentColorScheme(label: String) {
        val trimmed = label.trim()
        if (trimmed.isEmpty()) return
        prefs.edit {
            putString("recent_color_schemes", recencyList(trimmed, loadRecentColorSchemes()).joinToString(","))
        }
    }

    fun saveRecentColorSchemes(labels: List<String>) {
        prefs.edit { putString("recent_color_schemes", labels.take(6).joinToString(",")) }
    }

    /**
     * Applies a color scheme and its stable quick-color slots in a single edit, so rapid taps
     * can never leave the selected scheme and quick colors out of sync. Returns the slots saved.
     */
    fun applyColorScheme(label: String, quickSlots: List<String>): List<String> {
        val trimmed = label.trim()
        if (trimmed.isEmpty()) return loadRecentColorSchemes()
        val slots = quickSlots.distinctBy { it.lowercase() }.take(6)
        prefs.edit {
            putString("color_scheme", trimmed)
            putString("recent_color_schemes", slots.joinToString(","))
        }
        return slots
    }

    private fun recencyList(label: String, existing: List<String>): List<String> =
        (listOf(label) + existing.filterNot { it.equals(label, ignoreCase = true) })
            .distinctBy { it.lowercase() }
            .take(6)

    fun loadMutedChatIds(): Set<String> =
        prefs.getStringSet("push_muted_chats", emptySet())?.toSet() ?: emptySet()

    fun saveMutedChatIds(ids: Set<String>) {
        prefs.edit { putStringSet("push_muted_chats", ids) }
    }

    fun loadNotificationsEnabled(): Boolean = prefs.getBoolean("notifications_enabled", true)

    fun saveNotificationsEnabled(enabled: Boolean) {
        prefs.edit { putBoolean("notifications_enabled", enabled) }
    }

    fun loadNotificationPromptShown(): Boolean = prefs.getBoolean("notification_prompt_shown", false)

    fun saveNotificationPromptShown() {
        prefs.edit { putBoolean("notification_prompt_shown", true) }
    }

    fun loadDoodleStyle(): String = prefs.getString("doodle_style", "Classic Cats") ?: "Classic Cats"

    fun saveDoodleStyle(label: String) {
        prefs.edit { putString("doodle_style", label) }
    }

    fun loadRecentFiles(): List<RecentFileEntry> {
        val raw = prefs.getString("recent_files", null) ?: return emptyList()
        val list = mutableListOf<RecentFileEntry>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val uri = o.optString("uri", "")
                if (uri.isNotBlank()) {
                    list.add(
                        RecentFileEntry(
                            name = o.optString("name", "File"),
                            size = o.optString("size", ""),
                            uriString = uri,
                            mimeType = o.optString("mime", "*/*"),
                            timestampMs = o.optLong("ts", 0L),
                        )
                    )
                }
            }
        } catch (_: Exception) {
        }
        return list
    }

    /** Stable per-install identity so two devices on one account are distinct. */
    fun loadDeviceKey(): String {
        val existing = prefs.getString("device_key", null)?.takeIf { it.length >= 12 }
        if (existing != null) return existing
        val fresh = UUID.randomUUID().toString()
        prefs.edit { putString("device_key", fresh) }
        return fresh
    }

    fun saveDeviceKey(key: String) {
        prefs.edit { putString("device_key", key) }
    }

    private fun cachedWorkspaceFile(userId: String): File =
        File(appContext.filesDir, "bunch_cache_${sha256(userId).take(16)}.json")

    fun loadCachedWorkspaceUserId(): String? = prefs.getString("cached_workspace_user", null)

    fun loadCachedWorkspace(userId: String): String? =
        cachedWorkspaceFile(userId).takeIf { it.exists() }?.readText()

    fun saveCachedWorkspace(userId: String, json: String) {
        val file = cachedWorkspaceFile(userId)
        val tmp = File(file.parentFile, file.name + ".tmp")
        runCatching {
            tmp.writeText(json)
            if (!tmp.renameTo(file)) {
                tmp.copyTo(file, overwrite = true)
                tmp.delete()
            }
            prefs.edit { putString("cached_workspace_user", userId) }
        }
    }

    fun clearCachedWorkspace() {
        prefs.edit { remove("cached_workspace_user") }
        appContext.filesDir.listFiles { _, name -> name.startsWith("bunch_cache_") }
            ?.forEach { runCatching { it.delete() } }
    }

    fun deviceModelLabel(): String {
        val maker = Build.MANUFACTURER.orEmpty().trim().replaceFirstChar { it.uppercaseChar() }
        val model = Build.MODEL.orEmpty().trim()
        val raw = when {
            model.startsWith(maker, ignoreCase = true) -> model
            maker.isNotBlank() && model.isNotBlank() -> "$maker $model"
            model.isNotBlank() -> model
            else -> "Android device"
        }
        val cleaned = raw.replace(CLEAN_DEVICE_LABEL_REGEX, "")
        // Distinguish the second Bunch app instance on the same device in Manage devices.
        val suffix = if (appContext.packageName.endsWith(".alt")) " (Bunch 2)" else ""
        return cleaned.take(60 - suffix.length) + suffix
    }

    private val CLEAN_DEVICE_LABEL_REGEX = Regex("[\\r\\n<>\"'`]")

    fun addRecentFile(entry: RecentFileEntry) {
        val current = loadRecentFiles().filterNot { it.uriString == entry.uriString }
        val updated = (listOf(entry) + current).take(20)
        val arr = JSONArray()
        updated.forEach { f ->
            arr.put(
                JSONObject().apply {
                    put("name", f.name)
                    put("size", f.size)
                    put("uri", f.uriString)
                    put("mime", f.mimeType)
                    put("ts", f.timestampMs)
                }
            )
        }
        prefs.edit { putString("recent_files", arr.toString()) }
    }

    /** Support messages already acknowledged on this device, so alerts and unread counts survive restarts. */
    fun loadSeenSupportMessageIds(): Set<String> {
        val raw = prefs.getString("seen_support_message_ids", null) ?: return emptySet()
        return runCatching {
            val arr = JSONArray(raw)
            buildSet {
                for (i in 0 until arr.length()) {
                    arr.optString(i, "").takeIf { it.isNotBlank() }?.let { add(it) }
                }
            }
        }.getOrDefault(emptySet())
    }

    private var lastSavedSeenSupportIds: Set<String>? = null

    fun saveSeenSupportMessageIds(ids: Set<String>) {
        if (ids == lastSavedSeenSupportIds) return
        lastSavedSeenSupportIds = ids.toSet()
        val arr = JSONArray()
        ids.toList().takeLast(1000).forEach { arr.put(it) }
        prefs.edit { putString("seen_support_message_ids", arr.toString()) }
    }
}
