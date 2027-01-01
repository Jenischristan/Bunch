package com.bunch.workspace

import kotlinx.serialization.Serializable
import com.bunch.data.AppSettings
import com.bunch.data.ChatItem
import com.bunch.data.DeviceEntry
import com.bunch.data.PersonInfo

/** Everything the UI needs to render the signed-in account's Workspace. */
@Serializable
data class WorkspaceSnapshot(
    val meId: String,
    val meName: String,
    val meFirst: String,
    val meLast: String,
    val meDob: String,
    val mePhone: String,
    val mePhoto: String?,
    val chats: List<ChatItem>,
    val personInfo: Map<String, PersonInfo>,
    val usernames: Map<String, String>,
    val picsMap: Map<String, String>,
    val baseContacts: List<String>,
    val extraContacts: List<String>,
    val blockedNames: Set<String>,
    /** Profile ids the signed-in account blocked; used to drop their live messages. */
    val blockedUserIds: Set<String> = emptySet(),
    val devices: List<DeviceEntry>,
    val deviceKeys: Map<String, String>,
    val settings: AppSettings,
    val nameToUserId: Map<String, String>,
    val userIdToName: Map<String, String>,
    val chatDirectOtherId: Map<String, String>,
    val hiddenMessageIds: Set<String> = emptySet(),
)
