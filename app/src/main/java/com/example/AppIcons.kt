package com.example

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build

/** Launcher icons. Each one is an activity-alias in the manifest; exactly one is enabled. */
object AppIcons {
    const val MATCH_THEME = "Match theme"

    private val art = linkedMapOf(
        "Starry Night" to "Starry", "Pirate" to "Pirate", "Blossom" to "Blossom", "Samurai" to "Samurai", "Cyberpunk" to "Cyberpunk", "Tiger" to "Tiger",
    )
    private val schemes = listOf("Lagoon", "Crimson", "Amber", "Emerald", "Violet", "Coral", "Rose", "Slate", "Indigo", "Teal", "Moss", "Plum", "Copper", "Sapphire", "Sand", "Midnight")

    val options: List<String> = listOf(MATCH_THEME) + art.keys

    /** Older saved values ("Lagoon", "Mono", ...) fall back to following the theme. */
    fun label(saved: String): String = if (saved in art) saved else MATCH_THEME

    private fun key(icon: String, colorScheme: String): String =
        art[icon] ?: schemes.firstOrNull { it.equals(colorScheme, ignoreCase = true) } ?: "Lagoon"

    fun iconRes(icon: String, colorScheme: String): Int = when (key(icon, colorScheme)) {
        "Crimson" -> R.mipmap.ic_launcher_crimson
        "Amber" -> R.mipmap.ic_launcher_amber
        "Emerald" -> R.mipmap.ic_launcher_emerald
        "Violet" -> R.mipmap.ic_launcher_violet
        "Coral" -> R.mipmap.ic_launcher_coral
        "Rose" -> R.mipmap.ic_launcher_rose
        "Slate" -> R.mipmap.ic_launcher_slate
        "Indigo" -> R.mipmap.ic_launcher_indigo
        "Teal" -> R.mipmap.ic_launcher_teal
        "Moss" -> R.mipmap.ic_launcher_moss
        "Plum" -> R.mipmap.ic_launcher_plum
        "Copper" -> R.mipmap.ic_launcher_copper
        "Sapphire" -> R.mipmap.ic_launcher_sapphire
        "Sand" -> R.mipmap.ic_launcher_sand
        "Midnight" -> R.mipmap.ic_launcher_midnight
        "Starry" -> R.mipmap.ic_launcher_starry
        "Pirate" -> R.mipmap.ic_launcher_pirate
        "Blossom" -> R.mipmap.ic_launcher_blossom
        "Samurai" -> R.mipmap.ic_launcher_samurai
        "Cyberpunk" -> R.mipmap.ic_launcher_cyberpunk
        "Tiger" -> R.mipmap.ic_launcher_tiger
        else -> R.mipmap.ic_launcher
    }

    fun sync(context: Context, icon: String, colorScheme: String) {
        val wanted = "Icon" + key(icon, colorScheme)
        val pm = context.packageManager
        // Enable the new icon first so the launcher never sees zero entries.
        val names = listOf(wanted) + (schemes + art.values).map { "Icon$it" }.filter { it != wanted }
        val changes = names.mapNotNull { name ->
            val component = ComponentName(context.packageName, "com.example.$name")
            val current = pm.getComponentEnabledSetting(component)
            val enabled = current == PackageManager.COMPONENT_ENABLED_STATE_ENABLED ||
                (current == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT && name == "IconLagoon")
            val target = name == wanted
            if (enabled == target) null else component to
                if (target) PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                else PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        }
        if (changes.isEmpty()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.setComponentEnabledSettings(changes.map { (component, state) ->
                PackageManager.ComponentEnabledSetting(component, state, PackageManager.DONT_KILL_APP)
            })
        } else {
            changes.forEach { (component, state) ->
                pm.setComponentEnabledSetting(component, state, PackageManager.DONT_KILL_APP)
            }
        }
    }
}
