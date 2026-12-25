package com.example.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.security.SecureRandom

object BunchSeedData {
    const val DEFAULT_ME = "Jenis"
    const val DEFAULT_ME_AVATAR = "2016/07/10/21/47/cat-1508613_640"

    val privacyOptions = listOf("Everyone", "My contacts", "Nobody")
    val fontOptions = listOf("Small", "Medium", "Large")
    val emojiOptions = listOf("👍", "❤️", "😂", "😮", "😢", "🙏", "🔥", "🎉")
    val themeOptions = listOf("System", "Light", "Dark")
    val iconOptions = listOf("Lagoon", "Midnight", "Coral", "Mono")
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

    val initialPics: Map<String, String> = mapOf(
        "Karthik" to "2014/04/13/20/49/cat-323262_640",
        "Divya" to "2018/07/20/13/52/sunflower-3550693_1280",
        "Rohit Menon" to "2021/04/07/05/39/labrador-retriever-6158095_640",
        "Arjun" to "2018/03/18/18/06/australian-shepherd-3237735_640",
    )

    val baseContacts: List<String> = listOf("Divya", "Karthik")

    fun initialDevices(): List<DeviceEntry> = listOf(
        DeviceEntry("This phone", "Android app · active now"),
        DeviceEntry("Windows laptop", "Chrome · 2 hours ago"),
        DeviceEntry("iPad", "iPad app · yesterday"),
    )

    fun initialInfo(): MutableMap<String, PersonInfo> = mutableMapOf(
        DEFAULT_ME to PersonInfo("Cat person. Replies after coffee.", "2 June 2005", "+91 90000 00000"),
        "Ananya Raman" to PersonInfo("Books, cats and filter coffee.", "14 March 2005", "+91 90000 00001"),
        "Weekend Trek Bunch" to PersonInfo("Weekend plans, routes and photos.", "", ""),
        "Rohit Menon" to PersonInfo("Always has the notes.", "8 August 2004", ""),
        "Priya Subramanian Venkatakrishnan" to PersonInfo("Deadline survivor.", "21 November 2004", "+91 90000 00002"),
        "Mum" to PersonInfo("Eat on time.", "5 January", "+91 90000 00003"),
        "Film Club" to PersonInfo("One film every Friday.", "", ""),
        "Arjun" to PersonInfo("haha", "19 July", ""),
    )

    fun initialChats(meName: String = DEFAULT_ME): List<ChatItem> = listOf(
        ChatItem(
            id = "chat_0",
            name = "Ananya Raman",
            avatar = listOf("2014/04/13/20/49/cat-323262_640"),
            lastMessage = "See you at the library at 5",
            lastTime = "10:42",
            unreadCount = 2,
            isFav = true,
            isPinned = true,
            isOnline = true,
            colorIndex = 0,
        ),
        ChatItem(
            id = "chat_1",
            name = "Weekend Trek Bunch",
            isGroup = true,
            avatar = listOf("2023/03/21/04/09/mountain-7866362_640"),
            lastMessage = "Karthik: bus leaves 6 sharp, don’t be late",
            lastTime = "10:15",
            unreadCount = 14,
            isFav = true,
            members = listOf(
                GroupMember("Karthik", true),
                GroupMember(meName, true),
                GroupMember("Divya", false),
                GroupMember("Rohit Menon", false),
            ),
            flares = mapOf("Karthik" to "Trail lead", "Divya" to "Photos"),
            colorIndex = 1,
        ),
        ChatItem(
            id = "chat_2",
            name = "Rohit Menon",
            avatar = listOf("2021/04/07/05/39/labrador-retriever-6158095_640"),
            lastMessage = "Sent you the notes",
            lastTime = "09:58",
            status = MsgStatus.READ,
            isOnline = true,
            colorIndex = 2,
        ),
        ChatItem(
            id = "chat_3",
            name = "Priya Subramanian Venkatakrishnan",
            avatar = listOf("2018/07/20/13/52/sunflower-3550693_1280"),
            lastMessage = "Can you check the second page before I submit it tonight?",
            lastTime = "09:30",
            unreadCount = 1,
            colorIndex = 3,
        ),
        ChatItem(
            id = "chat_4",
            name = "Mum",
            avatar = listOf("2016/01/08/05/24/sunflower-1127174_1280"),
            lastMessage = "Did you eat?",
            lastTime = "Yesterday",
            status = MsgStatus.DELIVERED,
            isFav = true,
            colorIndex = 4,
        ),
        ChatItem(
            id = "chat_5",
            name = "Film Club",
            isGroup = true,
            avatar = listOf("2023/01/08/05/52/sunset-7704594_640"),
            lastMessage = "Script draft is up",
            lastTime = "Yesterday",
            status = MsgStatus.SENT,
            members = listOf(
                GroupMember("Divya", true),
                GroupMember(meName, false),
                GroupMember("Arjun", false),
            ),
            flares = mapOf("Divya" to "Director"),
            colorIndex = 5,
        ),
        ChatItem(
            id = "chat_6",
            name = "Arjun",
            avatar = listOf("2018/03/18/18/06/australian-shepherd-3237735_640"),
            lastMessage = "haha okay",
            lastTime = "Sun",
            status = MsgStatus.READ,
            colorIndex = 6,
        ),
    )

    fun buildHistoryFor(chat: ChatItem): List<ChatMessage> {
        val day = when (chat.lastTime) {
            "Yesterday" -> "Yesterday"
            "Sun" -> "20 Dec 2026"
            else -> "Today"
        }
        val (who, text) = if (chat.isGroup && chat.lastMessage.contains(": ")) {
            val idx = chat.lastMessage.indexOf(": ")
            chat.lastMessage.substring(0, idx) to chat.lastMessage.substring(idx + 2)
        } else {
            (if (chat.isGroup) "Divya" else "") to chat.lastMessage
        }

        val other = if (chat.isGroup) "Divya" else ""
        val seedShared = listOf(
            "Trip budget.xlsx",
            "Lecture slides.pptx",
            "Reading list.pdf",
            "Timetable.pdf",
            "Poster.png",
            "https://en.wikipedia.org/wiki/Cat",
            "https://openstreetmap.org",
            "https://developer.mozilla.org",
            "https://www.khanacademy.org",
        ).mapIndexed { i, x ->
            ChatMessage(
                sender = other,
                text = x,
                isMe = i % 2 == 1,
                status = if (i % 2 == 1) MsgStatus.READ else null,
                time = "16:2$i",
                dateHeader = if (i == 0) "12 Oct 2026" else null,
                file = if (i < 5) FileAttachment(size = "${(i + 1) * 120} KB") else null,
            )
        }

        val middle = mutableListOf(
            ChatMessage(
                dateHeader = "30 Oct 2026",
                sender = who,
                text = "Are you free this weekend?",
                time = "18:04",
            ),
            ChatMessage(
                isMe = true,
                text = "Should be. What’s the plan?",
                time = "18:10",
                status = MsgStatus.READ,
                reactions = mapOf("👍" to 1),
            ),
            ChatMessage(
                sender = who,
                text = "Nothing big. Food, a long walk, and no talking about assignments.",
                time = "18:12",
            ),
        )

        val extraFileName = when (chat.name) {
            "Rohit Menon" -> "Chemistry notes.pdf"
            "Priya Subramanian Venkatakrishnan" -> "Project report.docx"
            else -> null
        }
        val lastMsgTime = if (chat.lastTime.contains(":")) chat.lastTime else "21:15"
        if (extraFileName != null) {
            middle.add(
                ChatMessage(
                    dateHeader = day,
                    isMe = chat.status != null,
                    status = chat.status,
                    text = extraFileName,
                    time = lastMsgTime,
                    file = FileAttachment(size = "1.2 MB"),
                )
            )
            middle.add(
                ChatMessage(
                    dateHeader = null,
                    isMe = chat.status != null,
                    sender = who,
                    status = chat.status,
                    text = text,
                    time = lastMsgTime,
                )
            )
        } else {
            middle.add(
                ChatMessage(
                    dateHeader = day,
                    isMe = chat.status != null,
                    sender = who,
                    status = chat.status,
                    text = text,
                    time = lastMsgTime,
                )
            )
        }

        return seedShared + middle
    }
}

sealed interface BookOp {
    data class Add(val name: String, val uname: String?, val phone: String?) : BookOp
    data class Rename(val oldName: String, val newName: String) : BookOp
}

/**
 * Lightweight local persistence mirroring the HTML's localStorage (`bunch.*`).
 */
class BunchLocalStore(context: Context) {
    private val prefs = context.getSharedPreferences("bunch_lagoon_prefs", Context.MODE_PRIVATE)
    private val random = SecureRandom()

    fun sha256(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun newRecoveryCode(): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return buildString(10) {
            repeat(10) { append(alphabet[random.nextInt(alphabet.length)]) }
        }
    }

    fun loadAccounts(): MutableMap<String, AccountRecord> {
        val raw = prefs.getString("accts", null) ?: return mutableMapOf()
        val result = mutableMapOf<String, AccountRecord>()
        try {
            val obj = JSONObject(raw)
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val a = obj.getJSONObject(k)
                result[k] = AccountRecord(
                    phone = a.optString("phone", k),
                    salt = a.optString("salt", k),
                    first = a.optString("first", ""),
                    last = a.optString("last", ""),
                    name = a.optString("name", ""),
                    uname = a.optString("uname", ""),
                    dob = a.optString("dob", "2005-06-02"),
                    bio = a.optString("bio", ""),
                    photoUri = a.optString("photo", "").takeIf { it.isNotBlank() },
                    passwordHash = a.optString("hash", ""),
                    recoveryHash = a.optString("rec", "").takeIf { it.isNotBlank() },
                )
            }
        } catch (_: Exception) {
        }
        return result
    }

    fun saveAccounts(accounts: Map<String, AccountRecord>) {
        val obj = JSONObject()
        accounts.forEach { (k, a) ->
            val j = JSONObject().apply {
                put("phone", a.phone)
                put("salt", a.salt)
                put("first", a.first)
                put("last", a.last)
                put("name", a.name)
                put("uname", a.uname)
                put("dob", a.dob)
                put("bio", a.bio)
                put("photo", a.photoUri ?: "")
                put("hash", a.passwordHash)
                put("rec", a.recoveryHash ?: "")
            }
            obj.put(k, j)
        }
        prefs.edit().putString("accts", obj.toString()).apply()
    }

    fun getCurrentPhone(): String? = prefs.getString("cur", null)?.takeIf { it.isNotBlank() }

    fun setCurrentPhone(phone: String?) {
        if (phone.isNullOrBlank()) prefs.edit().remove("cur").apply()
        else prefs.edit().putString("cur", phone).apply()
    }

    fun loadDarkOverride(): Boolean? =
        if (prefs.contains("dark_override")) prefs.getBoolean("dark_override", false) else null

    fun saveDarkOverride(dark: Boolean?) {
        if (dark == null) prefs.edit().remove("dark_override").apply()
        else prefs.edit().putBoolean("dark_override", dark).apply()
    }

    fun loadAppLockEnabled(): Boolean = prefs.getBoolean("applock_enabled", false)

    fun saveAppLockEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("applock_enabled", enabled).apply()
    }

    fun loadAppLockPinHash(): String? = prefs.getString("applock_pin_hash", null)?.takeIf { it.isNotBlank() }

    fun saveAppLockPinHash(hash: String?) {
        if (hash.isNullOrBlank()) prefs.edit().remove("applock_pin_hash").apply()
        else prefs.edit().putString("applock_pin_hash", hash).apply()
    }

    fun loadAppLockTimeoutSec(): Int = prefs.getInt("applock_timeout_sec", 0)

    fun saveAppLockTimeoutSec(seconds: Int) {
        prefs.edit().putInt("applock_timeout_sec", seconds).apply()
    }

    fun loadColorScheme(): String = prefs.getString("color_scheme", "Lagoon") ?: "Lagoon"

    fun saveColorScheme(label: String) {
        prefs.edit().putString("color_scheme", label).apply()
    }

    fun loadDoodleStyle(): String = prefs.getString("doodle_style", "Classic Cats") ?: "Classic Cats"

    fun saveDoodleStyle(label: String) {
        prefs.edit().putString("doodle_style", label).apply()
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
        prefs.edit().putString("recent_files", arr.toString()).apply()
    }

    fun loadBookOps(keySuffix: String): List<BookOp> {
        val raw = prefs.getString("book_$keySuffix", null) ?: return emptyList()
        val list = mutableListOf<BookOp>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val item = arr.getJSONObject(i)
                when (item.optString("k")) {
                    "add" -> list.add(
                        BookOp.Add(
                            name = item.optString("n"),
                            uname = item.optString("u").takeIf { it.isNotBlank() },
                            phone = item.optString("p").takeIf { it.isNotBlank() },
                        )
                    )
                    "name" -> list.add(BookOp.Rename(item.optString("o"), item.optString("n")))
                }
            }
        } catch (_: Exception) {
        }
        return list
    }

    fun appendBookOp(keySuffix: String, op: BookOp) {
        val arr = try {
            JSONArray(prefs.getString("book_$keySuffix", "[]"))
        } catch (_: Exception) {
            JSONArray()
        }
        val item = JSONObject()
        when (op) {
            is BookOp.Add -> {
                item.put("k", "add")
                item.put("n", op.name)
                item.put("u", op.uname ?: "")
                item.put("p", op.phone ?: "")
            }
            is BookOp.Rename -> {
                item.put("k", "name")
                item.put("o", op.oldName)
                item.put("n", op.newName)
            }
        }
        arr.put(item)
        prefs.edit().putString("book_$keySuffix", arr.toString()).apply()
    }
}
