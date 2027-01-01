package com.bunch.data

import com.bunch.workspace.WorkspaceSnapshot
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
internal data class CachedWorkspace(
    val snapshot: WorkspaceSnapshot,
    val supportHistory: List<ChatMessage> = emptyList(),
)

/** Serialisation for the device-local read-only offline snapshot. */
internal object WorkspaceCache {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    fun encode(snapshot: WorkspaceSnapshot, supportHistory: List<ChatMessage>): String =
        json.encodeToString(CachedWorkspace(snapshot, supportHistory))

    fun decode(raw: String): CachedWorkspace? =
        runCatching { json.decodeFromString<CachedWorkspace>(raw) }.getOrNull()
}
