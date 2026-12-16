package com.blacklabs.datashelf.ui.theme

import com.blacklabs.datashelf.data.Prefs

/**
 * Changes the theme by itself after a time the user picks.
 *  c.theme.auto.every  minutes between changes ("0" off, "open" = every time LinkBin opens)
 *  c.theme.auto.scope  family (same type) · group (same tab) · colour (same colour, any type) · light · dark · all
 *  c.theme.auto.order  random · next
 *  c.theme.auto.last   time of the last change (ms)
 */
object ThemeAuto {
    val intervals = listOf(
        "0" to "Off", "open" to "Every time I open LinkBin", "15" to "Every 15 minutes", "30" to "Every 30 minutes",
        "60" to "Every hour", "180" to "Every 3 hours", "360" to "Every 6 hours", "720" to "Every 12 hours",
        "1440" to "Every day", "10080" to "Every week"
    )
    val scopes = listOf(
        "family" to "Same type as now (e.g. only Glass themes)",
        "group" to "Same tab as now (e.g. all glass types)",
        "colour" to "Same colour, any type",
        "light" to "Only light themes",
        "dark" to "Only dark themes",
        "all" to "Any theme at all"
    )
    val orders = listOf("random" to "Random", "next" to "One after another")

    fun label(prefs: Prefs): String {
        val every = prefs.custom("theme.auto.every", "0")
        if (every == "0") return "Off"
        val i = intervals.firstOrNull { it.first == every }?.second ?: "On"
        val s = scopes.firstOrNull { it.first == prefs.custom("theme.auto.scope", "family") }?.second?.substringBefore(" (") ?: ""
        return "$i · $s"
    }

    private fun pool(prefs: Prefs, now: ThemeSpec): List<ThemeSpec> = when (prefs.custom("theme.auto.scope", "family")) {
        "group" -> ThemeEngine.ofGroup(ThemeEngine.family(now.family).group)
        "colour" -> ThemeFamilies.map { ThemeEngine.get(it.key, now.palette.key) }
        "light" -> ThemeEngine.all.filter { !it.dark }
        "dark" -> ThemeEngine.all.filter { it.dark }
        "all" -> ThemeEngine.all
        else -> ThemeEngine.ofFamily(now.family)
    }

    /** Picks the next theme and applies it. */
    fun switchNow(prefs: Prefs) {
        val now = ThemeEngine.byId(prefs.themeId)
        val list = pool(prefs, now).filter { it.id != now.id }
        if (list.isEmpty()) return
        val next = if (prefs.custom("theme.auto.order", "random") == "next") {
            val full = pool(prefs, now)
            val i = full.indexOfFirst { it.id == now.id }
            full[(i + 1).mod(full.size)]
        } else list.random()
        prefs.saveThemeId(next.id)
        if (prefs.accent != "theme") prefs.saveAccent("theme")
        prefs.saveCustom("theme.auto.last", System.currentTimeMillis().toString())
    }

    /** Called when LinkBin opens. */
    fun onOpen(prefs: Prefs) {
        val every = prefs.custom("theme.auto.every", "0")
        if (every == "open") switchNow(prefs) else tick(prefs)
    }

    /** Called every little while when LinkBin is on screen. */
    fun tick(prefs: Prefs) {
        val mins = prefs.custom("theme.auto.every", "0").toLongOrNull() ?: return
        if (mins <= 0) return
        val last = prefs.custom("theme.auto.last", "0").toLongOrNull() ?: 0L
        if (last == 0L) { prefs.saveCustom("theme.auto.last", System.currentTimeMillis().toString()); return }
        if (System.currentTimeMillis() - last >= mins * 60_000L) switchNow(prefs)
    }
}
