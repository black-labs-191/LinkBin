package com.blacklabs.linkbin.keyboard

import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import java.util.Calendar
import kotlin.math.max
import kotlin.math.min

/**
 * Procedural theme catalog: 36 palettes x 6 background styles x 4 key shapes x 2 key tones
 * = 1,728 built-in themes, plus the user's custom theme. Themes are generated from a compact
 * id ("t<index>") so nothing heavy is stored.
 */
data class LinkKeysTheme(
    val id: String,
    val name: String,
    val bg: Int, val bg2: Int,          // background gradient ends (bg2 == bg for flat)
    val key: Int, val specialKey: Int,
    val text: Int, val subText: Int,
    val accent: Int,
    val pattern: String,                 // flat|vgrad|dgrad|dots|stripes|glow
    val shape: String,                   // rounded|pill|square|circle
    val dark: Boolean,
    val bgImageUri: String = ""
)

object LinkKeysThemes {
    // name, bg, key, text, accent
    private val PALETTES = listOf(
        arrayOf("Midnight", "101828", "1F2A44", "FFFFFF", "7C5CFF"),
        arrayOf("Ocean", "062A3A", "0E4258", "E6F7FF", "22C3E6"),
        arrayOf("Forest", "0C2418", "173B28", "E9FFF2", "34D399"),
        arrayOf("Sunset", "2B1024", "47203C", "FFF1E6", "FF7A59"),
        arrayOf("Rose", "2A0E1C", "471A30", "FFEAF3", "FF5C9E"),
        arrayOf("Lavender", "1D1836", "2E2757", "F1EFFF", "A78BFA"),
        arrayOf("Sand", "F3E9D7", "FFF8EC", "3B2E1E", "C98A2D"),
        arrayOf("Paper", "F7F7F5", "FFFFFF", "171717", "2563EB"),
        arrayOf("Sky", "DCEEFF", "FFFFFF", "0B2A45", "0284C7"),
        arrayOf("Mint", "DFF7EC", "FFFFFF", "07332A", "059669"),
        arrayOf("Peach", "FFE9DC", "FFF7F0", "452312", "EA580C"),
        arrayOf("Lilac Light", "ECE7FF", "FFFFFF", "2A1B5E", "7C3AED"),
        arrayOf("Charcoal", "111111", "232323", "F5F5F5", "FACC15"),
        arrayOf("Amoled", "000000", "101010", "FFFFFF", "38BDF8"),
        arrayOf("Navy Gold", "0A1633", "16265C", "FFF7DB", "F5C451"),
        arrayOf("Teal Night", "04211F", "0A3A36", "E0FFFA", "2DD4BF"),
        arrayOf("Wine", "26060F", "45101F", "FFE9EE", "FB7185"),
        arrayOf("Cocoa", "211207", "3A2010", "FFF3E4", "F59E0B"),
        arrayOf("Slate", "1E293B", "334155", "F1F5F9", "94A3B8"),
        arrayOf("Indigo", "141B4D", "232C7A", "E8EBFF", "818CF8"),
        arrayOf("Emerald", "022C22", "064E3B", "ECFDF5", "10B981"),
        arrayOf("Crimson", "2D0606", "4C0D0D", "FFEAEA", "EF4444"),
        arrayOf("Amber Dark", "241A02", "3D2C05", "FFF8E1", "FBBF24"),
        arrayOf("Frost", "E8F1F8", "FFFFFF", "16324A", "3B82F6"),
        arrayOf("Blossom", "FDE7F1", "FFFFFF", "4A1030", "EC4899"),
        arrayOf("Lime", "16240A", "263D12", "F3FFD6", "A3E635"),
        arrayOf("Grape", "1E0A33", "341257", "F5EFFF", "C084FC"),
        arrayOf("Coffee Light", "EFE3D3", "FFFBF4", "33241A", "92400E"),
        arrayOf("Steel", "232A31", "37424D", "EDF4FA", "7DD3FC"),
        arrayOf("Coral", "33120D", "55211A", "FFF0EA", "FB923C"),
        arrayOf("Pine", "0A1F1A", "14362E", "E6FFFA", "5EEAD4"),
        arrayOf("Royal", "12082E", "22104F", "F0E9FF", "F472B6"),
        arrayOf("Desert Night", "1C1408", "33240F", "FFF3D6", "EAB308"),
        arrayOf("Ice Mint", "E2F6F0", "FFFFFF", "0A3328", "0D9488"),
        arrayOf("Cloud", "EEF2F7", "FFFFFF", "1F2937", "6366F1"),
        arrayOf("Berry", "220A2E", "3B124E", "FBEAFF", "E879F9")
    )
    private val PATTERNS = listOf("flat" to "Flat", "vgrad" to "Gradient", "dgrad" to "Diagonal", "dots" to "Dots", "stripes" to "Stripes", "glow" to "Glow")
    private val SHAPES = listOf("rounded" to "Rounded", "pill" to "Pill", "square" to "Square", "circle" to "Round")
    private val TONES = listOf("Soft keys", "Bold keys")

    val count: Int = PALETTES.size * PATTERNS.size * SHAPES.size * TONES.size // 1728

    private fun hex(s: String): Int = Color.parseColor("#$s")
    private fun shift(c: Int, f: Float): Int {
        fun ch(v: Int) = max(0, min(255, (v * f).toInt()))
        return Color.rgb(ch(Color.red(c)), ch(Color.green(c)), ch(Color.blue(c)))
    }
    private fun mix(a: Int, b: Int, t: Float): Int = Color.rgb(
        (Color.red(a) + (Color.red(b) - Color.red(a)) * t).toInt(),
        (Color.green(a) + (Color.green(b) - Color.green(a)) * t).toInt(),
        (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t).toInt()
    )
    private fun isDark(c: Int): Boolean =
        (0.299 * Color.red(c) + 0.587 * Color.green(c) + 0.114 * Color.blue(c)) < 140

    fun byIndex(index: Int): LinkKeysTheme {
        val i = ((index % count) + count) % count
        val tone = i % TONES.size
        val shape = (i / TONES.size) % SHAPES.size
        val pattern = (i / (TONES.size * SHAPES.size)) % PATTERNS.size
        val pal = PALETTES[i / (TONES.size * SHAPES.size * PATTERNS.size)]
        val bg = hex(pal[1]); val keyBase = hex(pal[2]); val text = hex(pal[3]); val accent = hex(pal[4])
        val dark = isDark(bg)
        val key = if (tone == 0) keyBase else mix(keyBase, accent, 0.18f)
        val special = mix(keyBase, bg, 0.45f)
        val bg2 = when (PATTERNS[pattern].first) {
            "vgrad", "dgrad" -> mix(bg, accent, if (dark) 0.28f else 0.16f)
            "glow" -> mix(bg, accent, if (dark) 0.20f else 0.10f)
            else -> bg
        }
        return LinkKeysTheme(
            id = "t$i",
            name = "${pal[0]} · ${PATTERNS[pattern].second} · ${SHAPES[shape].second}" + if (tone == 1) " · Bold" else "",
            bg = bg, bg2 = bg2, key = key, specialKey = special,
            text = text, subText = mix(text, bg, 0.45f), accent = accent,
            pattern = PATTERNS[pattern].first, shape = SHAPES[shape].first, dark = dark
        )
    }

    fun byId(id: String, prefs: LinkKeysPrefs): LinkKeysTheme {
        if (id == "custom") {
            val dark = isDark(prefs.customBg)
            return LinkKeysTheme(
                id = "custom", name = "My theme",
                bg = prefs.customBg, bg2 = prefs.customBg,
                key = prefs.customKey, specialKey = mix(prefs.customKey, prefs.customBg, 0.45f),
                text = prefs.customText, subText = mix(prefs.customText, prefs.customBg, 0.45f),
                accent = prefs.customAccent, pattern = "flat", shape = "rounded", dark = dark,
                bgImageUri = prefs.customBgImage
            )
        }
        return byIndex(id.removePrefix("t").toIntOrNull() ?: 0)
    }

    /** Resolve the theme that should actually show, honoring the auto mode. */
    fun active(ctx: Context, prefs: LinkKeysPrefs): LinkKeysTheme = when (prefs.themeMode) {
        "daily" -> byIndex(Calendar.getInstance().get(Calendar.DAY_OF_YEAR) * 37 + Calendar.getInstance().get(Calendar.YEAR))
        "random" -> byIndex((System.currentTimeMillis() / 1000).toInt() * 7919)
        "follow" -> {
            val night = (ctx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
            // Keep the chosen palette family but force a matching light/dark palette.
            val chosen = byId(prefs.themeId, prefs)
            if (chosen.dark == night) chosen else byIndex(if (night) 0 else 7)
        }
        else -> byId(prefs.themeId, prefs)
    }

    fun search(query: String, limit: Int = 240): List<LinkKeysTheme> {
        val q = query.trim().lowercase()
        val out = ArrayList<LinkKeysTheme>()
        var i = 0
        while (i < count && out.size < limit) {
            val t = byIndex(i)
            if (q.isEmpty() || t.name.lowercase().contains(q)) out.add(t)
            i++
        }
        return out
    }
}
