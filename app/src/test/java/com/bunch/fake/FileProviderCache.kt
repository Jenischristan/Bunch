package com.bunch.fake

/**
 * Robolectric gives every test method its own app data directory, but
 * `androidx.core.content.FileProvider` caches the roots parsed from `file_paths.xml`
 * (absolute paths such as `filesDir/downloads`) statically, keyed by authority.
 *
 * The first test in a sandbox to build a provider URI therefore fixes those roots for the
 * whole sandbox, and every later test fails with "Failed to find configured root that
 * contains <this test's files dir>". Clearing the cache before each test makes every test
 * parse the roots against its own data directory.
 */
object FileProviderCache {

    fun clear() {
        runCatching {
            val field = Class.forName("androidx.core.content.FileProvider")
                .getDeclaredField("sCache")
                .apply { isAccessible = true }
            @Suppress("UNCHECKED_CAST")
            val cache = field.get(null) as MutableMap<Any?, Any?>
            cache.clear()
        }
    }
}
