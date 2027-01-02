package com.bunch.data.remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Base64
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes

class SignedUrlCacheTest {
    private val now = 1_800_000_000_000L // epoch ms
    private val cache = SignedUrlCache(
        minRemaining = 1.days,
        defaultTtl = 30.days,
        clock = { now },
    )

    @Test
    fun `reads expiry from hosted t parameter and local JWT token`() {
        val hosted = "https://example.supabase.co/storage/v1/object/sign/chat-attachments/a/b?t=${now / 1000 + 86400}&s=abc"
        assertEquals(now + 86400_000L, SignedUrlCache.expiryFromUrl(hosted))

        // JWT payload with exp = now/1000 + 86400
        val payload = "{\"exp\":${now / 1000 + 86400}}"
        val encoded = Base64.getUrlEncoder().withoutPadding().encodeToString(payload.toByteArray())
        val local = "http://127.0.0.1:54321/object/sign/avatars/a.png?token=header.$encoded.sig"
        assertEquals(now + 86400_000L, SignedUrlCache.expiryFromUrl(local))

        // When both a cache-busting ?t= and a JWT ?token= are present, JWT exp must win.
        val combined = "http://127.0.0.1:54321/object/sign/avatars/a.png?t=1700000000&token=header.$encoded.sig"
        assertEquals(now + 86400_000L, SignedUrlCache.expiryFromUrl(combined))
    }

    @Test
    fun `fresh urls are reused and near-expiry urls are refreshed`() {
        val path = "chat/a.png"
        val fresh = "https://example.com/signed?t=${now / 1000 + 10 * 86400}"
        cache.remember(path, fresh)
        assertEquals(fresh, cache.freshUrl(path))

        // One day left is at the refresh threshold, so it must be treated as stale.
        cache.remember(path, "https://example.com/signed?t=${now / 1000 + 3600}")
        assertNull(cache.freshUrl(path))
        assertEquals("https://example.com/signed?t=${now / 1000 + 3600}", cache.anyUrl(path))
    }

    @Test
    fun `switching account clears cached urls`() {
        cache.syncOwner("alice")
        cache.remember("a/b", "https://example.com/signed?t=${now / 1000 + 10 * 86400}")
        assertNotNull(cache.freshUrl("a/b"))

        cache.syncOwner("bob")
        assertNull(cache.freshUrl("a/b"))
    }

    @Test
    fun `avatar cache uses a shorter remaining window`() {
        val shortLived = SignedUrlCache(
            minRemaining = 2.minutes,
            defaultTtl = 10.minutes,
            clock = { now },
        )
        val url = "https://example.com/avatar?t=${now / 1000 + 180}"
        shortLived.remember("avatar.png", url)
        assertEquals(url, shortLived.freshUrl("avatar.png"))
    }
}
