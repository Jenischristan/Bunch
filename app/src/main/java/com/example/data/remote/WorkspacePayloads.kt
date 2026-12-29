package com.example.data.remote

import com.example.data.AppSettings
import com.example.workspace.WorkspaceCommand.ChatPreferences
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

internal fun AppSettings.toRemoteSettings() = buildJsonObject {
    put("enter_sends", enterSends)
    put("receipts", receipts)
    put("font_size", fontSize)
    put("default_emoji", defaultEmoji)
    put("app_icon", appIcon)
    put("photo_privacy", photoPrivacy)
    put("seen_privacy", seenPrivacy)
    put("online_privacy", onlinePrivacy)
    put("about_privacy", aboutPrivacy)
    put("links_privacy", linksPrivacy)
    put("groups_privacy", groupsPrivacy)
    put("auto_download", autoDownload)
    put("notifications", notifications)
    put("backup_label", backupLabel)
}

internal fun ChatPreferences.toRemotePrefs() = buildJsonObject {
    pinned?.let { put("is_pinned", it) }
    favourite?.let { put("is_fav", it) }
    hidden?.let { put("is_hidden", it) }
    muted?.let { put("is_muted", it) }
    clearedAt?.let { put("cleared_at", it) }
    flare?.let { put("flare", if (it.isEmpty()) JsonNull else JsonPrimitive(it)) }
}
