package com.example.workspace

import com.example.data.AppSettings
import com.example.data.ChatItem
import com.example.data.DeviceEntry
import com.example.data.PersonInfo

/** Everything the UI needs to render the signed-in account's Workspace. */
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
    val devices: List<DeviceEntry>,
    val deviceKeys: Map<String, String>,
    val settings: AppSettings,
    val nameToUserId: Map<String, String>,
    val userIdToName: Map<String, String>,
    val chatDirectOtherId: Map<String, String>,
    val hiddenMessageIds: Set<String> = emptySet(),
)
