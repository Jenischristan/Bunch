package com.bunch.data.remote

import java.util.Base64
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes

/**
 * Remembers freshly signed storage URLs so repeated workspace syncs do not re-sign every
 * attachment and avatar on every poll. Entries are dropped when their expiry is close, when
 * the signed-in account changes, or on sign-out.
 */
internal class SignedUrlCache(
    private val minRemaining: Duration = 1.days,
    private val defaultTtl: Duration = 30.days,
    private val clock: () -> Long = { System.currentTimeMillis() },
) {
    private data class Entry(val url: String, val expiresAtMs: Long)

    private val entries = ConcurrentHashMap<String, Entry>()
    @Volatile
    private var owner: String? = null

    /** Drops cached URLs when the account changes so one account never sees another's links. */
    fun syncOwner(userId: String?) {
        if (owner != userId) {
            entries.clear()
            owner = userId
        }
    }

    fun freshUrl(path: String): String? {
        val entry = entries[path] ?: return null
        return entry.url.takeIf { entry.expiresAtMs - clock() > minRemaining.inWholeMilliseconds }
    }

    /** Last known URL even if near expiry, used as a fallback when signing fails. */
    fun anyUrl(path: String): String? = entries[path]?.url

    fun remember(path: String, url: String?) {
        if (url.isNullOrBlank()) return
        val expiresAtMs = expiryFromUrl(url) ?: (clock() + defaultTtl.inWholeMilliseconds)
        entries[path] = Entry(url, expiresAtMs)
    }

    fun clear() = entries.clear()

    companion object {
        /**
         * Reads the expiry from either Supabase signed-URL form: hosted URLs carry `?t=<unix
         * seconds>` while local storage returns `?token=<JWT>` with an `exp` claim.
         * Returns null when the expiry cannot be determined, so callers can treat the URL
         * conservatively.
         */
        internal fun expiryFromUrl(url: String): Long? {
            val queryT = Regex("[?&]t=(\\d+)").find(url)?.groupValues?.getOrNull(1)?.toLongOrNull()
            if (queryT != null) return queryT * 1000L
            val token = Regex("[?&]token=([A-Za-z0-9._-]+)").find(url)?.groupValues?.getOrNull(1)
                ?: return null
            val payload = token.split('.').getOrNull(1) ?: return null
            return runCatching {
                val padded = payload.replace('-', '+').replace('_', '/').let {
                    it + "=".repeat((4 - it.length % 4) % 4)
                }
                val claims = String(Base64.getDecoder().decode(padded), Charsets.UTF_8)
                Regex("\"exp\"\\s*:\\s*(\\d+)").find(claims)?.groupValues?.getOrNull(1)
                    ?.toLongOrNull()?.takeIf { it > 0 }?.times(1000L)
            }.getOrNull()
        }
    }
}

/** Cache for 30-day signed chat attachment URLs; refresh a day before expiry. */
internal val ATTACHMENT_URL_CACHE = SignedUrlCache(
    minRemaining = 1.days,
    defaultTtl = 30.days,
)

/** Cache for 10-minute signed avatar URLs; refresh two minutes before expiry. */
internal val AVATAR_URL_CACHE = SignedUrlCache(
    minRemaining = 2.minutes,
    defaultTtl = 10.minutes,
)
