package com.blacklabs.linkbin.ui.theme

import com.blacklabs.linkbin.data.Prefs
import com.blacklabs.linkbin.ui.common.ThemeCatalog2

/**
 * Changes the theme by itself after a time the user picks.
 *  c.theme.auto.every  minutes between changes ("0" off, "open" = every time LinkBin opens)
 *  c.theme.auto.scope  family (same type) · group (same tab) · colour (same colour, any type) · light · dark · all
 *  c.theme.auto.source all (the scope above) · fav (only starred styles, c.cat.fav.theme)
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
        val s = if (prefs.custom("theme.auto.source", "all") == "fav") "Favourites"
            else scopes.firstOrNull { it.first == prefs.custom("theme.auto.scope", "family") }?.second?.substringBefore(" (") ?: ""
        return "$i · $s"
    }

    /** Starred style families that still exist in the catalog. */
    fun favouriteFamilies(prefs: Prefs): List<ThemeFamily> =
        prefs.custom("cat.fav.theme", "").split(',').filter { it.isNotBlank() }
            .mapNotNull { ThemeCatalog2.family(it) }.distinctBy { it.key }

    /**
     * Picks and applies a different theme from the chosen source/scope (old and
     * new catalog families alike). Returns false and changes nothing when the
     * pool cannot produce a different theme, e.g. Favourites with none starred.
     * Select by index so switching never builds the entire gallery.
     */
    fun switchNow(prefs: Prefs): Boolean {
        val now = ThemeCatalog2.resolve(prefs.themeId)
        val current = ThemeCatalog2.family(now.family) ?: ThemeEngine.family(now.family)
        val favSource = prefs.custom("theme.auto.source", "all") == "fav"
        val scope = prefs.custom("theme.auto.scope", "family")
        val families = when {
            favSource -> favouriteFamilies(prefs)
            scope == "group" -> ThemeCatalog2.allFamilies.filter { it.group == current.group }
            scope == "colour" || scope == "all" -> ThemeCatalog2.allFamilies
            scope == "light" -> ThemeCatalog2.allFamilies.filterNot { it.dark }
            scope == "dark" -> ThemeCatalog2.allFamilies.filter { it.dark }
            else -> listOf(current)
        }
        val palettes = if (!favSource && scope == "colour") listOf(now.palette) else ThemeCatalog2.palettes
        val size = families.size * palettes.size
        if (size == 0) return false
        val family = families.indexOfFirst { it.key == current.key }
        val color = palettes.indexOfFirst { it.key == now.palette.key }
        val index = if (family < 0 || color < 0) -1 else family * palettes.size + color
        if (size == 1 && index == 0) return false
        val next = when {
            prefs.custom("theme.auto.order", "random") == "next" -> (index + 1) % size
            index < 0 -> (0 until size).random()
            else -> (index + (1 until size).random()) % size
        }
        val id = families[next / palettes.size].key + "_" + palettes[next % palettes.size].key
        if (id == prefs.themeId) return false
        prefs.saveThemeId(id)
        if (prefs.accent != "theme") prefs.saveAccent("theme")
        prefs.saveCustom("theme.auto.last", System.currentTimeMillis().toString())
        return true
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
