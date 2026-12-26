package com.blacklabs.linkbin.keyboard

import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import java.util.Calendar

/**
 * Procedural theme catalog — deduplicated by construction.
 *
 * Layers, generated from a compact id ("t<index>") so nothing heavy is stored:
 *  - 36 palettes x 6 backdrops x 4 key shapes x 2 key tones = 1,728 themes;
 *  - curated photo-style scenes (sunset, ocean, marble, wood, autumn, rainbow, city
 *    night, festive, neon, space...) x 4 key shapes x 2 key tones, appended after them
 *    (appending scenes keeps every earlier id pointing at the same family).
 *
 * Why no two themes repeat: every variant inside a family is passed through an
 * orthogonal "style recipe" (see [recipe]) whose axes — background overlay, key style
 * (matte/glass/gradient/outline/neon/gloss), key opacity ladder, border width, shadow,
 * corner scale, gradient angle, hue rotation, lightness step and label tint — cycle with
 * coprime strides, so the recipe tuple is unique for all 48 variants of a palette and all
 * 8 variants of a scene, on top of distinct backdrop/scene/shade colours. The old catalog
 * let the scene silently override the pattern (Nature/Floral flat= dots=stripes, Gradient
 * vertical=diagonal), collapsing 2,152 ids to ~1,656 visuals; the overlay is now its own
 * rendered axis, so that collapse cannot happen. [visualSignature]/[distinctVisualCount]
 * audit the rendered fields (seed/name/id excluded) so distinctness is checkable, and the
 * gallery interleaves families round-robin so neighbours never share a backdrop.
 *
 * The real keyboard (LinkKeysView) and gallery mini-previews render the same fields, so a
 * card looks like the keyboard you actually get. Plus the user's own custom theme.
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
    val bgImageUri: String = "",
    // --- gallery / scene / key-style (defaults keep old constructions valid) ---
    val category: String = "Minimal",    // Yours|Festive|Nature|Neon|Minimal|Photo|Gradient|AMOLED|Sports|Floral|Dark|Light
    val scene: String = "minimal",       // minimal|gradient|sunset|ocean|forest|city|flowers|hearts|sports|festive|neon|photo|space|dots|stripes
    val bgMid: Int = bg2,                // middle gradient stop (photo-like 3-stop blend)
    val keyAlpha: Float = 1f,            // key fill opacity 0.35..1 (photo themes let the scene show through)
    val borderWidth: Float = 0f,         // key outline width in dp, 0 = none
    val borderColor: Int = 0,            // key outline colour (0 = derive from subText)
    val shadow: Float = 0f,              // key drop-shadow strength 0..1
    val radiusScale: Float = 1f,         // multiplies the shape's corner radius
    val seed: Int = 0,                   // deterministic seed for procedural scene details
    // --- distinctness axes (rendered by both the IME view and gallery cards) ---
    val overlay: String = "none",        // none|dots|stripes|rings|grid|waves|stars|sparkle
    val keyStyle: String = "matte",      // matte|glass|gradient|outline|neon|gloss
    val keyTop: Int = key,               // top stop for gradient/glass/gloss key fills
    val bgAngle: Int = 90,               // background gradient direction, degrees (90 = top→bottom)
    val decorAlpha: Float = 1f           // strength of scene + overlay decoration
)

object LinkKeysThemes {
    /** Gallery chips, in display order ("Yours" is assembled from custom/favourites/recents). */
    val CATEGORIES = listOf(
        "Yours", "Festive", "Nature", "Neon", "Minimal", "Photo",
        "Gradient", "AMOLED", "Sports", "Floral", "Dark", "Light"
    )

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
    private val PATTERNS = listOf("flat" to "Studio", "vgrad" to "Aurora", "dgrad" to "Prism", "dots" to "Confetti", "stripes" to "Ribbon", "glow" to "Neon Glow")
    private val OVERLAYS = listOf("none", "dots", "stripes", "rings", "grid", "waves", "stars", "sparkle")
    private val KEY_STYLES = listOf("matte", "glass", "gradient", "outline", "neon", "gloss")
    private val SHAPES = listOf("rounded" to "Rounded", "pill" to "Pill", "square" to "Square", "circle" to "Round")
    private val TONES = listOf("Soft keys", "Bold keys")

    private val LEGACY_COUNT = PALETTES.size * PATTERNS.size * SHAPES.size * TONES.size // 1728

    /** Curated photo-style scene: name, category, scene, stop1, stopMid, stop2, key, text, accent. */
    private data class SceneDef(
        val name: String, val category: String, val scene: String,
        val c1: String, val cMid: String, val c2: String,
        val key: String, val text: String, val accent: String
    )

    private val SCENES = listOf(
        // Festive
        SceneDef("Christmas Pine", "Festive", "festive", "0B2E1F", "14532D", "3B0A14", "FFFFFF", "FFFFFF", "EAB308"),
        SceneDef("Christmas Night", "Festive", "festive", "0A1430", "1E3A5F", "7F1D2D", "0F1E3D", "FFF7E6", "EF4444"),
        SceneDef("Eid Night", "Festive", "festive", "04211F", "0A4A44", "123B6D", "FFFFFF", "FFF8E1", "F5C451"),
        SceneDef("Diwali Lights", "Festive", "festive", "2B0A2E", "7C2D12", "B45309", "2A1207", "FFF3D6", "FBBF24"),
        SceneDef("New Year Fireworks", "Festive", "festive", "070B26", "2E1065", "831843", "141B4D", "FFFFFF", "F472B6"),
        SceneDef("Halloween Pumpkin", "Festive", "festive", "1A0B02", "431407", "7C2D12", "2A1408", "FFE9D6", "FB923C"),
        // Sports
        SceneDef("Football Pitch", "Sports", "sports", "14532D", "16A34A", "052E16", "FFFFFF", "FFFFFF", "FACC15"),
        SceneDef("Cricket Stadium", "Sports", "sports", "0C2D48", "146B3A", "0A1F33", "0E3A2E", "EFFFF4", "38BDF8"),
        SceneDef("Basketball Court", "Sports", "sports", "431407", "9A3412", "1C0A02", "FFFFFF", "FFF4E6", "FB923C"),
        SceneDef("Tennis Court", "Sports", "sports", "0B3B5E", "0E7490", "14532D", "FFFFFF", "FFFFFF", "A3E635"),
        SceneDef("Racing Night", "Sports", "city", "0A0A14", "1F2937", "450A0A", "16161F", "FFFFFF", "EF4444"),
        SceneDef("Podium Gold", "Sports", "sports", "1C1408", "713F12", "0A0A0A", "2A1E08", "FFF7DB", "F5C451"),
        // Floral
        SceneDef("Rose Garden", "Floral", "flowers", "4A0E24", "9D174D", "F9A8D4", "FFFFFF", "4A1030", "E11D63"),
        SceneDef("Cherry Blossom", "Floral", "flowers", "FDE7F1", "FBCFE8", "F9A8D4", "FFFFFF", "5B1030", "EC4899"),
        SceneDef("Sunflower Field", "Floral", "flowers", "713F12", "EAB308", "365314", "FFF8E1", "3A2A05", "D97706"),
        SceneDef("Lavender Field", "Floral", "flowers", "2E1065", "7C3AED", "C4B5FD", "FFFFFF", "2A1B5E", "8B5CF6"),
        SceneDef("Tulip Spring", "Floral", "flowers", "052E22", "0F766E", "FDE68A", "FFFFFF", "07332A", "F43F5E"),
        SceneDef("Jasmine Cream", "Floral", "flowers", "FFF8EC", "FDEBD3", "D9F99D", "FFFFFF", "3B2E1E", "65A30D"),
        // Nature
        SceneDef("Sunset Beach", "Nature", "sunset", "312E81", "C2410C", "F59E0B", "FFFFFF", "FFF7ED", "FB7185"),
        SceneDef("Ocean Deep", "Nature", "ocean", "082F49", "0369A1", "0E7490", "062A3A", "E6F7FF", "22C3E6"),
        SceneDef("Forest Mist", "Nature", "forest", "052E1B", "14532D", "365314", "0C2418", "E9FFF2", "34D399"),
        SceneDef("Mountain Dawn", "Nature", "sunset", "1E1B4B", "9D4EDD", "FDBA74", "221A3D", "FFF1E6", "FB923C"),
        SceneDef("Desert Dunes", "Nature", "sunset", "451A03", "B45309", "FDE68A", "FFF8E1", "452312", "D97706"),
        SceneDef("Rainforest", "Nature", "forest", "022C22", "065F46", "16A34A", "04241B", "ECFDF5", "4ADE80"),
        SceneDef("Snow Peak", "Nature", "forest", "DBEAFE", "EFF6FF", "BAE6FD", "FFFFFF", "16324A", "0284C7"),
        SceneDef("Aurora Sky", "Nature", "space", "020617", "134E4A", "312E81", "0B1F2A", "E0FFFA", "2DD4BF"),
        // Neon
        SceneDef("Neon Tokyo", "Neon", "city", "0F0529", "4C1D95", "831843", "160A33", "F5EFFF", "22D3EE"),
        SceneDef("Cyber Grid", "Neon", "neon", "030712", "111827", "1E1B4B", "0B1220", "E0F2FE", "22D3EE"),
        SceneDef("Vaporwave", "Neon", "neon", "2E1065", "86198F", "0E7490", "2A0E4A", "FDF4FF", "F0ABFC"),
        SceneDef("Laser Party", "Neon", "neon", "0A0014", "3B0764", "500724", "17052E", "FFFFFF", "A3E635"),
        SceneDef("Midnight Arcade", "Neon", "neon", "090014", "1E1B4B", "4A044E", "14082E", "F5EFFF", "FACC15"),
        // Photo
        SceneDef("City Lights", "Photo", "city", "0B1026", "1F2A44", "3B2F4A", "141B33", "FFF7E6", "F5C451"),
        SceneDef("Golden Hour", "Photo", "sunset", "3B0764", "9A3412", "FBBF24", "FFFFFF", "FFF7ED", "F97316"),
        SceneDef("Beach Photo", "Photo", "ocean", "0C4A6E", "0284C7", "FDE68A", "FFFFFF", "0B2A45", "F59E0B"),
        SceneDef("Coffee Shop", "Photo", "photo", "211207", "5B3421", "A16207", "2E1A0E", "FFF3E4", "F59E0B"),
        SceneDef("Bokeh Dream", "Photo", "photo", "1D1836", "6D28D9", "DB2777", "241B45", "F1EFFF", "F9A8D4"),
        SceneDef("Galaxy", "Photo", "space", "000000", "1E1B4B", "4C1D95", "0B0B1E", "FFFFFF", "A78BFA"),
        // Gradient
        SceneDef("Peach Sorbet", "Gradient", "gradient", "FFF1E6", "FDBA74", "FB7185", "FFFFFF", "452312", "EA580C"),
        SceneDef("Berry Smoothie", "Gradient", "gradient", "2A0A3D", "86198F", "DB2777", "FFFFFF", "FBEAFF", "F472B6"),
        SceneDef("Mint Lagoon", "Gradient", "gradient", "022C22", "0F766E", "22D3EE", "FFFFFF", "07332A", "0D9488"),
        SceneDef("Royal Velvet", "Gradient", "gradient", "12082E", "4C1D95", "9D174D", "1E1042", "F0E9FF", "F5C451"),
        SceneDef("Candy Sky", "Gradient", "gradient", "BAE6FD", "FBCFE8", "FDE68A", "FFFFFF", "1F2937", "EC4899"),
        // Minimal
        SceneDef("Porcelain", "Minimal", "minimal", "FAFAF9", "F5F5F4", "E7E5E4", "FFFFFF", "1C1917", "57534E"),
        SceneDef("Graphite", "Minimal", "minimal", "27272A", "18181B", "09090B", "2E2E33", "FAFAFA", "A1A1AA"),
        SceneDef("Cream Paper", "Minimal", "minimal", "FFF8EC", "F7ECD7", "EFE0C4", "FFFDF7", "3B2E1E", "B45309"),
        SceneDef("Ink Black", "Minimal", "minimal", "000000", "050505", "111111", "141414", "FFFFFF", "FFFFFF"),
        // Appended later (hearts + true-black): appending keeps every earlier theme id stable.
        SceneDef("Sweet Hearts", "Floral", "hearts", "3B0A1E", "9D174D", "F472B6", "FFFFFF", "FFF1F6", "E11D63"),
        SceneDef("Valentine Night", "Floral", "hearts", "160410", "4A0E24", "831843", "2A0A1A", "FFE4EE", "FB7185"),
        SceneDef("Candy Hearts", "Photo", "hearts", "FDE7F1", "FBCFE8", "BAE6FD", "FFFFFF", "5B1030", "EC4899"),
        SceneDef("Christmas Lights", "Festive", "festive", "04150E", "14532D", "450A0A", "0B2418", "FFF7E6", "F5C451"),
        SceneDef("True Black", "AMOLED", "minimal", "000000", "000000", "050505", "101010", "FFFFFF", "38BDF8"),
        SceneDef("AMOLED Violet", "AMOLED", "space", "000000", "0D0524", "1E1B4B", "0B0B1E", "FFFFFF", "A78BFA"),
        SceneDef("AMOLED Emerald", "AMOLED", "forest", "000000", "02120B", "052E1B", "061A12", "ECFDF5", "34D399"),
        // Round-5 appended scenes (append-only: earlier ids keep their family).
        SceneDef("White Marble", "Photo", "marble", "F8F7F4", "EDEAE3", "D8D2C4", "FFFFFF", "2B2620", "B08D57"),
        SceneDef("Black Marble", "Photo", "marble", "0B0B0E", "1C1C22", "33333D", "17171D", "F5F2EA", "D4AF6A"),
        SceneDef("Walnut Wood", "Photo", "wood", "2A1608", "5B3418", "8A5A2B", "3A2010", "FFF1DE", "E8B36A"),
        SceneDef("Pastel Clouds", "Gradient", "clouds", "BAE6FD", "FBCFE8", "FEF3C7", "FFFFFF", "334155", "F472B6"),
        SceneDef("Rainbow Arc", "Gradient", "rainbow", "1E1B4B", "7C3AED", "0EA5E9", "FFFFFF", "FFFFFF", "FACC15"),
        SceneDef("Autumn Leaves", "Nature", "autumn", "431407", "9A3412", "D97706", "FFF7E6", "431407", "B45309"),
        SceneDef("Winter Snow", "Nature", "snow", "0F2A4A", "2563EB", "BAE6FD", "FFFFFF", "0B2A45", "38BDF8"),
        SceneDef("Monsoon Rain", "Nature", "ocean", "0B1E2E", "155E75", "334155", "0E2A3A", "E0F2FE", "7DD3FC"),
        SceneDef("Sakura Night", "Floral", "flowers", "160A1E", "4A1042", "9D174D", "24102E", "FDE7F1", "F9A8D4"),
        SceneDef("Rose Gold", "Floral", "photo", "3D1A24", "9D5C63", "E8B4A0", "FFFFFF", "4A2432", "E11D63"),
        SceneDef("Holi Colours", "Festive", "photo", "2E1065", "DB2777", "F59E0B", "FFFFFF", "FFFFFF", "22D3EE"),
        SceneDef("Ramadan Lanterns", "Festive", "festive", "04211F", "0B3B4A", "7C2D12", "0A2E2A", "FFF8E1", "F5C451"),
        SceneDef("Wedding Ivory", "Festive", "flowers", "FFF8EC", "FDEBD3", "F5D0C5", "FFFFFF", "5B3A2A", "C98A2D"),
        SceneDef("Formula Night", "Sports", "city", "05050A", "1F2937", "7F1D1D", "12121A", "FFFFFF", "EF4444"),
        SceneDef("Stadium Floodlights", "Sports", "sports", "052E16", "15803D", "0C2D48", "0B2E1F", "EFFFF4", "FACC15"),
        SceneDef("Carbon Fibre", "Minimal", "grid", "0A0A0A", "171717", "262626", "1F1F1F", "FAFAFA", "EAB308"),
        SceneDef("Denim Blue", "Minimal", "stripes", "172554", "1E3A8A", "3B82F6", "1E40AF", "EFF6FF", "F59E0B"),
        SceneDef("Nebula Drift", "Photo", "space", "0B0620", "4C1D95", "0E7490", "150B33", "F5EFFF", "22D3EE"),
        SceneDef("Underwater Reef", "Nature", "ocean", "022C3A", "0E7490", "F59E0B", "06384A", "E6FFFA", "FB7185"),
        SceneDef("Savanna Dusk", "Nature", "sunset", "451A03", "B45309", "FDE68A", "FFF8E1", "452312", "92400E"),
        SceneDef("Arctic Aurora", "Nature", "space", "020617", "065F46", "1D4ED8", "081826", "E0FFFA", "4ADE80"),
        SceneDef("Bamboo Grove", "Nature", "forest", "0A2410", "166534", "84CC16", "0E3016", "F0FDF4", "A3E635"),
        SceneDef("Mint Chocolate", "Gradient", "gradient", "1A0F0A", "3A2010", "065F46", "2E1A0E", "ECFDF5", "34D399"),
        SceneDef("Blueberry Cream", "Gradient", "gradient", "1E1B4B", "4338CA", "C7D2FE", "FFFFFF", "1E1B4B", "6366F1")
    )

    /** Total built-in themes: 1,728 palette themes + curated scenes x shapes x tones. */
    val count: Int = LEGACY_COUNT + SCENES.size * SHAPES.size * TONES.size

    private fun hex(s: String): Int = Color.parseColor("#$s")
    private fun mix(a: Int, b: Int, t: Float): Int = Color.rgb(
        (Color.red(a) + (Color.red(b) - Color.red(a)) * t).toInt(),
        (Color.green(a) + (Color.green(b) - Color.green(a)) * t).toInt(),
        (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t).toInt()
    )
    private fun isDark(c: Int): Boolean =
        (0.299 * Color.red(c) + 0.587 * Color.green(c) + 0.114 * Color.blue(c)) < 140

    private fun paletteCategory(name: String, pattern: String, dark: Boolean): String = when {
        pattern == "glow" -> "Neon"
        pattern == "vgrad" || pattern == "dgrad" -> "Gradient"
        name in setOf("Rose", "Blossom", "Berry", "Lavender", "Lilac Light") -> "Floral"
        name in setOf("Forest", "Emerald", "Pine", "Lime", "Ocean", "Teal Night", "Mint", "Ice Mint") -> "Nature"
        !dark -> "Light"
        name in setOf("Charcoal", "Amoled", "Midnight", "Slate", "Steel") -> "Dark"
        else -> "Minimal"
    }

    private fun paletteScene(category: String, pattern: String): String = when {
        pattern == "glow" -> "neon"
        category == "Nature" -> if (pattern == "dots") "forest" else "forest"
        category == "Floral" -> "flowers"
        pattern == "vgrad" || pattern == "dgrad" -> "gradient"
        pattern == "dots" -> "dots"
        pattern == "stripes" -> "stripes"
        else -> "minimal"
    }


    // ---------- distinctness recipe ----------
    /** Shift hue by [deg] degrees (greys/black/white are unchanged, lightness steps cover them). */
    private fun hueShift(c: Int, deg: Float): Int {
        if (deg == 0f) return c
        val hsv = FloatArray(3); Color.colorToHSV(c, hsv)
        if (hsv[1] < 0.04f) return c
        hsv[0] = (hsv[0] + deg + 360f) % 360f
        return Color.HSVToColor(hsv)
    }
    /** Lighten (t>0, toward white) or darken (t<0, toward black) by |t|. */
    private fun nearBlack(c: Int): Boolean =
        maxOf(Color.red(c), Color.green(c), Color.blue(c)) <= 10
    private fun shade(c: Int, t: Float): Int =
        if (t >= 0f) mix(c, Color.WHITE, t.coerceAtMost(0.6f)) else mix(c, Color.BLACK, (-t).coerceAtMost(0.6f))

    private data class Recipe(
        val overlay: String, val keyStyle: String, val alpha: Float, val border: Float,
        val shadow: Float, val radius: Float, val angle: Int, val hue: Float,
        val light: Float, val labelTint: Float, val decorAlpha: Float
    )

    /**
     * Orthogonal style recipe for variant [v] of family [family]. Axes cycle with coprime
     * strides (overlay /8, key style /6, alpha /6, angle /8, hue /9, lightness /6), so the
     * combined tuple repeats only after lcm(8,6,9)=72 steps — beyond the 48 variants of a
     * palette family and the 8 of a scene family. No two variants of a family can share a
     * recipe, and families differ in base colours/scene, so themes cannot repeat.
     */
    private fun recipe(v: Int, family: Int, scenic: Boolean, minimal: Boolean): Recipe {
        val overlay = OVERLAYS[(v * 5 + family * 3) % OVERLAYS.size]
        val keyStyle = KEY_STYLES[(v * 5 + family) % KEY_STYLES.size]
        val alpha = when {
            minimal -> 0.84f + (v % 4) * 0.05f
            scenic -> 0.56f + (v % 6) * 0.075f          // 0.56..0.935, photo shows through
            else -> 0.80f + (v % 5) * 0.045f            // 0.80..0.98
        }
        val border = when (keyStyle) {
            "outline" -> 1.6f + (v % 3) * 0.4f
            "neon" -> 1.3f + (v % 3) * 0.35f
            "glass" -> 0.9f
            else -> listOf(0f, 0.8f, 1.2f, 0f, 1.6f)[(v + family) % 5]
        }
        return Recipe(
            overlay = overlay, keyStyle = keyStyle, alpha = alpha.coerceAtMost(1f),
            border = border,
            shadow = 0.10f + ((v * 3 + family) % 6) * 0.11f,
            radius = listOf(0.65f, 1f, 1.4f)[v % 3],
            angle = listOf(90, 45, 135, 0, 180, 225, 270, 315)[(v * 3 + family) % 8],
            hue = ((v % 9) - 4) * 5f,
            light = ((v % 6) - 2.5f) * 0.042f,
            labelTint = (v % 5) * 0.09f,
            decorAlpha = 0.55f + ((v * 7 + family) % 5) * 0.11f
        )
    }

    /** Human label for cards/search, e.g. "Glass keys · Rings". */
    fun styleLabel(t: LinkKeysTheme): String {
        val ks = t.keyStyle.replaceFirstChar { it.uppercase() } + " keys"
        return if (t.overlay == "none") ks else "$ks · ${t.overlay.replaceFirstChar { it.uppercase() }}"
    }

    /**
     * Everything that is actually rendered, as one comparable string. Name/id/category/seed
     * are excluded on purpose: distinctness must come from the visuals, not labels or the
     * procedural seed. Used by the gallery stats and as a regression audit.
     */
    fun visualSignature(t: LinkKeysTheme): String = listOf(
        t.bg, t.bgMid, t.bg2, t.key, t.keyTop, t.specialKey, t.text, t.subText, t.accent,
        t.scene, t.overlay, t.shape, t.keyStyle, t.bgAngle,
        (t.keyAlpha * 100).toInt(), (t.borderWidth * 10).toInt(), t.borderColor,
        (t.shadow * 100).toInt(), (t.radiusScale * 100).toInt(), (t.decorAlpha * 100).toInt()
    ).joinToString("|")

    /** Number of visually distinct built-in themes (should equal [count]). */
    fun distinctVisualCount(): Int {
        val seen = HashSet<String>(count * 2)
        for (i in 0 until count) seen.add(visualSignature(byIndex(i)))
        return seen.size
    }

    fun byIndex(index: Int): LinkKeysTheme {
        val i = ((index % count) + count) % count
        return if (i < LEGACY_COUNT) legacyByIndex(i) else sceneByIndex(i - LEGACY_COUNT)
    }

    private fun legacyByIndex(i: Int): LinkKeysTheme {
        val tone = i % TONES.size
        val shape = (i / TONES.size) % SHAPES.size
        val pattern = (i / (TONES.size * SHAPES.size)) % PATTERNS.size
        val family = i / (TONES.size * SHAPES.size * PATTERNS.size)
        val pal = PALETTES[family]
        val variant = pattern * SHAPES.size * TONES.size + shape * TONES.size + tone // 0..47
        val patternId = PATTERNS[pattern].first
        val bgBase = hex(pal[1]); val keyBase = hex(pal[2]); val textBase = hex(pal[3]); val accentBase = hex(pal[4])
        val dark = isDark(bgBase)
        val category = paletteCategory(pal[0], patternId, dark)
        val scene = paletteScene(category, patternId)
        val scenic = scene in setOf("forest", "flowers", "neon")
        val r = recipe(variant, family, scenic, minimal = scene == "minimal")
        // Backdrop colours: each pattern gets its own stop recipe (the old flat/dots/stripes
        // and vertical/diagonal pairs collapsed to identical gradients), then the variant's
        // hue/lightness step separates variants that share a backdrop.
        val accent = hueShift(accentBase, r.hue * 0.5f)
        val bg = shade(hueShift(bgBase, r.hue), if (nearBlack(bgBase)) minOf(r.light, 0f) else if (dark) r.light * 0.7f else r.light)
        val bg2raw = when (patternId) {
            "flat" -> mix(bg, accent, 0.07f)
            "vgrad" -> mix(bg, accent, if (dark) 0.34f else 0.20f)
            "dgrad" -> mix(bg, hueShift(accent, 28f), if (dark) 0.46f else 0.30f)
            "dots" -> shade(bg, if (dark) 0.10f else -0.07f)
            "stripes" -> mix(bg, accent, 0.20f)
            else -> mix(bg, accent, if (dark) 0.42f else 0.26f) // glow
        }
        val bg2 = shade(bg2raw, -r.light * 0.8f)
        val bgMid = mix(bg, bg2, listOf(0.30f, 0.45f, 0.60f, 0.38f, 0.52f, 0.66f)[pattern])
        val keyRaw = shade(hueShift(keyBase, r.hue * 0.7f), -r.light * 0.9f)
        val key = if (tone == 0) mix(keyRaw, bg, 0.06f) else mix(keyRaw, accent, 0.24f)
        val special = mix(mix(keyRaw, bg, 0.45f), accent, 0.05f + (variant % 4) * 0.05f)
        val text = mix(textBase, accent, if (dark) r.labelTint else r.labelTint * 0.55f)
        return LinkKeysTheme(
            id = "t$i",
            name = "${pal[0]} · ${PATTERNS[pattern].second} · ${SHAPES[shape].second}" +
                if (tone == 1) " · Bold" else "",
            bg = bg, bg2 = bg2, key = key, specialKey = special,
            text = text, subText = mix(text, bg, 0.45f), accent = accent,
            pattern = patternId, shape = SHAPES[shape].first, dark = dark,
            category = category, scene = scene, bgMid = bgMid,
            keyAlpha = r.alpha,
            borderWidth = r.border,
            borderColor = when (r.keyStyle) {
                "neon" -> accent
                "outline" -> mix(accent, text, 0.30f)
                else -> if (r.border > 0f) mix(accent, text, 0.45f) else 0
            },
            shadow = r.shadow,
            radiusScale = r.radius * if (SHAPES[shape].first == "square") 1.6f else 1f,
            seed = i * 31 + 7,
            overlay = r.overlay, keyStyle = r.keyStyle,
            keyTop = shade(key, if (dark) 0.16f else 0.10f),
            bgAngle = r.angle, decorAlpha = r.decorAlpha
        )
    }

    private fun sceneByIndex(j: Int): LinkKeysTheme {
        val tone = j % TONES.size
        val shape = (j / TONES.size) % SHAPES.size
        val family = j / (TONES.size * SHAPES.size)
        val def = SCENES[family]
        val variant = shape * TONES.size + tone // 0..7, recipe makes all 8 visibly different
        val minimal = def.scene == "minimal"
        val r = recipe(variant, family + 11, scenic = !minimal, minimal = minimal)
        val accent = hueShift(hex(def.accent), r.hue * 0.5f)
        // Slide the three photo stops toward each other by a variant step, so the same
        // scene in another shape/tone is a different photograph, not a re-skin.
        val c1 = hex(def.c1); val cMid = hex(def.cMid); val c2 = hex(def.c2)
        val bg = shade(hueShift(mix(c1, cMid, (variant % 4) * 0.13f), r.hue), if (nearBlack(c1)) minOf(r.light, 0f) else r.light * 0.6f)
        val bgMid = shade(mix(cMid, c2, ((variant + 1) % 4) * 0.11f), -r.light * 0.5f)
        val bg2 = shade(hueShift(mix(c2, c1, ((variant + 2) % 4) * 0.10f), -r.hue), if (nearBlack(c2)) minOf(-r.light, 0f) else -r.light * 0.7f)
        val keyBase = shade(hueShift(hex(def.key), r.hue * 0.7f), -r.light)
        val key = if (tone == 0) keyBase else mix(keyBase, accent, 0.24f)
        val special = mix(mix(keyBase, bg, 0.40f), accent, 0.04f + (variant % 4) * 0.05f)
        val dark = isDark(mix(bg, bg2, 0.5f))
        val text = mix(hex(def.text), accent, if (dark) r.labelTint else r.labelTint * 0.55f)
        return LinkKeysTheme(
            id = "t${LEGACY_COUNT + j}",
            name = def.name + " · " + SHAPES[shape].second + if (tone == 1) " · Bold" else "",
            bg = bg, bg2 = bg2, key = key, specialKey = special,
            text = text, subText = mix(text, bgMid, 0.40f), accent = accent,
            pattern = if (def.scene == "gradient") "dgrad" else "vgrad",
            shape = SHAPES[shape].first, dark = dark,
            category = def.category, scene = def.scene, bgMid = bgMid,
            keyAlpha = r.alpha,
            borderWidth = r.border,
            borderColor = when (r.keyStyle) {
                "neon" -> accent
                "outline" -> mix(accent, text, 0.30f)
                else -> if (dark) Color.WHITE else mix(text, bg, 0.55f)
            },
            shadow = r.shadow,
            radiusScale = r.radius * if (SHAPES[shape].first == "square") 1.6f else 1f,
            seed = (LEGACY_COUNT + j) * 31 + 11,
            overlay = r.overlay, keyStyle = r.keyStyle,
            keyTop = shade(key, if (dark) 0.16f else 0.10f),
            bgAngle = r.angle, decorAlpha = r.decorAlpha
        )
    }

    fun byId(id: String, prefs: LinkKeysPrefs): LinkKeysTheme {
        if (id == "custom") {
            val dark = isDark(prefs.customBg)
            val scene = prefs.customScene
            return LinkKeysTheme(
                id = "custom", name = "My theme",
                bg = prefs.customBg, bg2 = mix(prefs.customBg, prefs.customAccent, 0.25f),
                key = prefs.customKey, specialKey = mix(prefs.customKey, prefs.customBg, 0.45f),
                text = prefs.customText, subText = mix(prefs.customText, prefs.customBg, 0.45f),
                accent = prefs.customAccent,
                pattern = if (scene == "gradient") "dgrad" else "vgrad",
                shape = prefs.customShape, dark = dark,
                bgImageUri = prefs.customBgImage,
                category = "Yours", scene = scene,
                bgMid = mix(prefs.customBg, prefs.customAccent, 0.12f),
                keyAlpha = prefs.customKeyAlpha.coerceIn(35, 100) / 100f,
                borderWidth = if (prefs.customKeyBorder) 1f else 0f,
                borderColor = mix(prefs.customAccent, prefs.customText, 0.35f),
                shadow = 0.4f, seed = 4242,
                overlay = prefs.customOverlay, keyStyle = prefs.customKeyStyle,
                keyTop = shade(prefs.customKey, if (dark) 0.16f else 0.10f),
                bgAngle = 135, decorAlpha = 0.9f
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

    /**
     * Auto-change check when the keyboard opens, so Daily/Hourly/Every-open
     * LinkKeys themes rotate even if LinkBin itself was not opened. Settings
     * live with the other categories in app Prefs (c.rotate.linkkeys.theme.*);
     * this mirrors StyleRotation's due/pool rules for the IME process.
     */
    fun onKeyboardOpen(ctx: Context, prefs: LinkKeysPrefs) {
        val sp = ctx.getSharedPreferences(
            com.blacklabs.linkbin.backup.FullBackup.preferencesName(ctx), Context.MODE_PRIVATE
        )
        val interval = sp.getString("c.rotate.linkkeys.theme.interval", "0") ?: "0"
        val now = System.currentTimeMillis()
        val last = sp.getString("c.rotate.linkkeys.theme.last", "0")?.toLongOrNull() ?: 0L
        val due = if (interval == "open") true else {
            val minutes = interval.toLongOrNull() ?: return
            minutes in 1L..10080L && (now < last || now - last >= minutes * 60_000L)
        }
        if (!due) return
        val pool = if (sp.getString("c.rotate.linkkeys.theme.source", "all") == "fav") {
            prefs.themeFavs().filter { it.removePrefix("t").toIntOrNull() in 0 until count }
        } else (0 until count).map { "t$it" }
        if (pool.isEmpty() || (pool.size == 1 && pool[0] == prefs.themeId)) {
            if (pool.isNotEmpty()) sp.edit().putString("c.rotate.linkkeys.theme.last", now.toString()).apply()
            return
        }
        val index = pool.indexOf(prefs.themeId)
        val next = when {
            sp.getString("c.rotate.order", "random") == "next" -> (index + 1) % pool.size
            index < 0 -> pool.indices.random()
            else -> (index + (1 until pool.size).random()) % pool.size
        }
        prefs.themeMode = "manual"
        prefs.themeId = pool[next]
        prefs.pushThemeRecent(pool[next])
        sp.edit().putString("c.rotate.linkkeys.theme.last", now.toString()).apply()
    }

    /** Rotating featured picks for the gallery banner: mostly curated scenes. */
    fun featured(limit: Int = 6): List<LinkKeysTheme> {
        val day = Calendar.getInstance().get(Calendar.DAY_OF_YEAR)
        val out = ArrayList<LinkKeysTheme>()
        var k = 0
        while (out.size < limit && k < SCENES.size * 2) {
            val sceneIdx = (day * 5 + k * 7) % SCENES.size
            val t = byIndex(LEGACY_COUNT + sceneIdx * SHAPES.size * TONES.size)
            if (out.none { it.name.substringBefore(" ·") == t.name.substringBefore(" ·") }) out.add(t)
            k++
        }
        return out
    }

    /** True-black themes (AMOLED chip): near-black background, whatever their home category. */
    fun isAmoled(t: LinkKeysTheme): Boolean =
        t.category == "AMOLED" || (isDark(t.bg) && maxOf(Color.red(t.bg), Color.green(t.bg), Color.blue(t.bg)) <= 8 &&
            maxOf(Color.red(t.bg2), Color.green(t.bg2), Color.blue(t.bg2)) <= 24)

    fun inCategory(t: LinkKeysTheme, category: String): Boolean =
        if (category == "AMOLED") isAmoled(t) else t.category == category

    /**
     * Round-robin by family (name before " ·"): the gallery must never show 8 variants of
     * one scene or 48 of one palette in a row — that adjacency is what made distinct
     * themes *look* repeated. Curated scenes lead each round.
     */
    private fun interleave(themes: List<LinkKeysTheme>): List<LinkKeysTheme> {
        val groups = LinkedHashMap<String, ArrayDeque<LinkKeysTheme>>()
        for (t in themes) groups.getOrPut(t.name.substringBefore(" ·")) { ArrayDeque() }.add(t)
        val out = ArrayList<LinkKeysTheme>(themes.size)
        var remaining = themes.size
        while (remaining > 0) {
            for (g in groups.values) if (g.isNotEmpty()) { out.add(g.removeFirst()); remaining-- }
        }
        return out
    }

    /** First [limit] themes in a gallery category, families interleaved (scenes first). */
    fun byCategory(category: String, limit: Int = 80): List<LinkKeysTheme> {
        val all = ArrayList<LinkKeysTheme>()
        for (i in LEGACY_COUNT until count) { val t = byIndex(i); if (inCategory(t, category)) all.add(t) }
        for (i in 0 until LEGACY_COUNT) { val t = byIndex(i); if (inCategory(t, category)) all.add(t) }
        return interleave(all).take(limit)
    }

    fun categoryCount(category: String): Int {
        var n = 0
        for (i in 0 until count) if (inCategory(byIndex(i), category)) n++
        return n
    }

    fun search(query: String, limit: Int = 240): List<LinkKeysTheme> {
        val q = query.trim().lowercase()
        fun matches(t: LinkKeysTheme): Boolean = q.isEmpty() ||
            t.name.lowercase().contains(q) || t.category.lowercase().contains(q) ||
            t.scene.contains(q) || t.shape.contains(q) || t.overlay.contains(q) ||
            t.keyStyle.contains(q) || styleLabel(t).lowercase().contains(q) ||
            (q.length >= 2 && "amoled".startsWith(q) && isAmoled(t)) ||
            (q == "dark" && t.dark) || (q == "light" && !t.dark)
        val all = ArrayList<LinkKeysTheme>()
        for (i in LEGACY_COUNT until count) { val t = byIndex(i); if (matches(t)) all.add(t) }
        for (i in 0 until LEGACY_COUNT) { val t = byIndex(i); if (matches(t)) all.add(t) }
        return interleave(all).take(limit)
    }
}
