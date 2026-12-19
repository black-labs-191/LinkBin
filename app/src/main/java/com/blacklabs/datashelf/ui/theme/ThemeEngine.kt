package com.blacklabs.datashelf.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils

/** How cards, tiles and bars are drawn for a theme. */
enum class LookStyle(val label: String, val dark: Boolean) {
    GLASS("Pastel Glass", false),
    VIVID("Vivid Pastel", false),
    CLAY("Soft Clay", false),
    PAPER("Paper", false),
    SUNSET("Gradient Light", false),
    MONO("Minimal Light", false),
    NEON("Neon Night", true),
    FROST("Midnight Glass", true),
    AURORA("Aurora", true),
    AMOLED("AMOLED Black", true),
    GRAPHITE("Minimal Dark", true)
}

data class Palette(val key: String, val name: String, val accent: Long, val accent2: Long)

val Palettes = listOf(
    Palette("teal", "Teal", 0xFF12857A, 0xFFE8631C),
    Palette("ocean", "Ocean", 0xFF1E6BD6, 0xFF22C3E6),
    Palette("violet", "Violet", 0xFF6C47E0, 0xFFE056A0),
    Palette("rose", "Rose", 0xFFD6336C, 0xFFFF9F68),
    Palette("sunset", "Sunset", 0xFFE8590C, 0xFFFFB020),
    Palette("emerald", "Emerald", 0xFF2B9348, 0xFF9BD34A),
    Palette("gold", "Gold", 0xFFB7860B, 0xFFE8631C),
    Palette("crimson", "Crimson", 0xFFC92A2A, 0xFF7B2FF7),
    Palette("indigo", "Indigo", 0xFF3B4CC0, 0xFF00B4D8),
    Palette("slate", "Slate", 0xFF475569, 0xFF0EA5E9),
    Palette("mint", "Mint", 0xFF12A594, 0xFF7AD3FF),
    Palette("magenta", "Magenta", 0xFFAE3EC9, 0xFFFF6FB5),
    Palette("coral", "Coral", 0xFFE85D4A, 0xFFFFB36B),
    Palette("peach", "Peach", 0xFFF08A5D, 0xFFFFC870),
    Palette("cherry", "Cherry", 0xFFD7263D, 0xFFFF7A8A),
    Palette("ruby", "Ruby", 0xFFA4133C, 0xFFE85D75),
    Palette("wine", "Wine", 0xFF7B1E3A, 0xFFC94B6D),
    Palette("berry", "Berry", 0xFF9C2C77, 0xFFE35D9B),
    Palette("orchid", "Orchid", 0xFFA44BC8, 0xFFF088D8),
    Palette("lavender", "Lavender", 0xFF7E6BD9, 0xFFB9A6FF),
    Palette("grape", "Grape", 0xFF5E35B1, 0xFFAB47BC),
    Palette("plum", "Plum", 0xFF6A2C70, 0xFFB83B5E),
    Palette("royal", "Royal Blue", 0xFF2541B2, 0xFF5C7CFA),
    Palette("cobalt", "Cobalt", 0xFF0047AB, 0xFF3FA9F5),
    Palette("azure", "Azure", 0xFF1C7ED6, 0xFF74C0FC),
    Palette("sky", "Sky", 0xFF1E9BD7, 0xFF7FD8FF),
    Palette("cyan", "Cyan", 0xFF0BA5C4, 0xFF5CE1E6),
    Palette("lagoon", "Lagoon", 0xFF06857A, 0xFF3CCFCF),
    Palette("aqua", "Aqua", 0xFF00A8A8, 0xFF7EE8C3),
    Palette("jade", "Jade", 0xFF0F9D58, 0xFF67D39B),
    Palette("forest", "Forest", 0xFF1F6E43, 0xFF8BC34A),
    Palette("lime", "Lime", 0xFF7CB518, 0xFFD4E157),
    Palette("olive", "Olive", 0xFF6B7F2A, 0xFFC0A24A),
    Palette("moss", "Moss", 0xFF4F6F3A, 0xFF9DBF6B),
    Palette("sage", "Sage", 0xFF5E8C6A, 0xFFA8C69F),
    Palette("amber", "Amber", 0xFFD98E04, 0xFFFFC93C),
    Palette("honey", "Honey", 0xFFC88A12, 0xFFF4D35E),
    Palette("mustard", "Mustard", 0xFFB8860B, 0xFFE3B505),
    Palette("copper", "Copper", 0xFFB5651D, 0xFFE89A4B),
    Palette("bronze", "Bronze", 0xFF8C6239, 0xFFC9A066),
    Palette("caramel", "Caramel", 0xFFA86B32, 0xFFE0B07A),
    Palette("coffee", "Coffee", 0xFF6F4E37, 0xFFB08968),
    Palette("chocolate", "Chocolate", 0xFF5D3A1A, 0xFFA0522D),
    Palette("sand", "Sand", 0xFFA68A64, 0xFFE6CCB2),
    Palette("stone", "Stone", 0xFF6B6F76, 0xFFA3A9B3),
    Palette("steel", "Steel", 0xFF4A6A8A, 0xFF8FB3D9),
    Palette("navy", "Navy", 0xFF1B2A6B, 0xFF3D5AFE),
    Palette("midnight", "Midnight", 0xFF23285A, 0xFF6C63FF),
    Palette("charcoal", "Charcoal", 0xFF2F3640, 0xFF718093),
    Palette("graphite", "Graphite", 0xFF3D4451, 0xFF9AA5B1),
    Palette("silver", "Silver", 0xFF7D8794, 0xFFC3CAD3),
    Palette("ice", "Ice", 0xFF4BA3C3, 0xFFBDE0FE),
    Palette("arctic", "Arctic", 0xFF3A86FF, 0xFF8ECAE6),
    Palette("hotpink", "Hot Pink", 0xFFFF2E88, 0xFF7B2FF7),
    Palette("electricgreen", "Electric Green", 0xFF00C853, 0xFF00E5FF),
    Palette("electricblue", "Electric Blue", 0xFF2979FF, 0xFF00E5FF),
    Palette("lemon", "Lemon", 0xFFC9B400, 0xFFFFE14D),
    Palette("tangerine", "Tangerine", 0xFFF76707, 0xFFFFA94D),
    Palette("flamingo", "Flamingo", 0xFFF06595, 0xFFFFA8A8),
    Palette("bubblegum", "Bubblegum", 0xFFE64980, 0xFF74C0FC),
    Palette("tropical", "Tropical", 0xFF00B894, 0xFFFDCB6E)
)

// Keep the full palette registry for saved themes and custom accent choices.
val ThemePalettes = listOf("teal", "ocean", "violet", "rose", "sunset", "emerald", "gold", "crimson",
    "indigo", "slate", "mint", "magenta", "coral", "lavender", "sky", "lime", "copper", "coffee",
    "midnight", "tropical").map { key -> Palettes.first { it.key == key } }

/** The six things LinkBin holds; every theme gives each its own colour. */
enum class Cat(val label: String) { LINKS("Web Links"), DOCS("PDFs & Docs"), SHEETS("Excel & Word"), MEDIA("Photos & Videos"), APPS("APKs & Apps"), BACKUP("Backup & Restore") }

val CategoryColors = mapOf(
    Cat.LINKS to Color(0xFF14A196),
    Cat.DOCS to Color(0xFFE5484D),
    Cat.SHEETS to Color(0xFF2E9E5B),
    Cat.MEDIA to Color(0xFFF2A60D),
    Cat.APPS to Color(0xFF5B6CFF),
    Cat.BACKUP to Color(0xFFF76B15)
)

data class ThemeSpec(
    val id: String,
    val name: String,
    val style: LookStyle,
    /** The theme type it belongs to (see ThemeFamilies). */
    val family: String = style.name.lowercase(),
    val palette: Palette,
    val dark: Boolean,
    /** Page background gradient (top-left to bottom-right). */
    val bg: List<Color>,
    val accent: Color,
    val accent2: Color,
    /** Card / panel fill and border. */
    val card: Color,
    val cardBorder: Color,
    val text: Color,
    val subText: Color,
    /** Opaque colour used for dialogs, sheets and editors. */
    val solid: Color,
    val glow: Boolean,
    val cats: Map<Cat, Color>,
    val design: Design? = null
) {
    fun cat(c: Cat): Color = cats[c] ?: accent
}

fun mix(a: Color, b: Color, t: Float): Color = Color(ColorUtils.blendARGB(a.toArgb(), b.toArgb(), t))
private fun lum(c: Color) = ColorUtils.calculateLuminance(c.toArgb())
fun onColor(bg: Color): Color = if (lum(bg) > 0.45) Color(0xFF141B2B) else Color.White

/** A theme type: one way of drawing LinkBin, in every colour. */
data class ThemeFamily(val key: String, val label: String, val group: String, val style: LookStyle, val dark: Boolean, val about: String, val design: Design? = null)

/** The tabs of the theme gallery. */
val ThemeGroups = listOf("glass" to "Glass") + Studio.groups + listOf(
    "darkglass" to "Dark glass", "pastel" to "Pastel", "clay" to "Soft clay", "paper" to "Paper",
    "gradient" to "Gradient", "minimal" to "Minimal", "minimaldark" to "Minimal dark", "neon" to "Neon",
    "amoled" to "AMOLED", "nature" to "Nature", "retro" to "Retro"
)

val ThemeFamilies = listOf(
    ThemeFamily("glass", "Pastel Glass", "glass", LookStyle.GLASS, false, "Frosted cards on a soft pastel wash"),
    ThemeFamily("clearglass", "Clear Glass", "glass", LookStyle.GLASS, false, "Very see-through cards, bright and airy"),
    ThemeFamily("milkglass", "Milk Glass", "glass", LookStyle.GLASS, false, "Milky white cards, calm background"),
    ThemeFamily("tintglass", "Tinted Glass", "glass", LookStyle.GLASS, false, "Glass tinted with your colour"),
    ThemeFamily("iceglass", "Ice Glass", "glass", LookStyle.GLASS, false, "Cool icy blue glass"),
    ThemeFamily("prismglass", "Prism Glass", "glass", LookStyle.GLASS, false, "Three-colour glass like light through a prism"),
    ThemeFamily("frost", "Midnight Glass", "darkglass", LookStyle.FROST, true, "Dark frosted glass"),
    ThemeFamily("smokeglass", "Smoke Glass", "darkglass", LookStyle.FROST, true, "Smoky grey glass"),
    ThemeFamily("deepsea", "Deep Sea Glass", "darkglass", LookStyle.FROST, true, "Deep blue water under glass"),
    ThemeFamily("aurora", "Aurora", "darkglass", LookStyle.AURORA, true, "Northern lights glow behind glass"),
    ThemeFamily("galaxy", "Galaxy", "darkglass", LookStyle.AURORA, true, "Space purples with soft glow"),
    ThemeFamily("vivid", "Vivid Pastel", "pastel", LookStyle.VIVID, false, "Bright pastel tiles"),
    ThemeFamily("candy", "Candy", "pastel", LookStyle.VIVID, false, "Sweet pink-tinted pastel"),
    ThemeFamily("sorbet", "Sorbet", "pastel", LookStyle.VIVID, false, "Fruity two-colour pastel"),
    ThemeFamily("macaron", "Macaron", "pastel", LookStyle.VIVID, false, "Creamy pastel with white cards"),
    ThemeFamily("cotton", "Cotton", "pastel", LookStyle.VIVID, false, "Soft lilac cotton look"),
    ThemeFamily("clay", "Soft Clay", "clay", LookStyle.CLAY, false, "Solid soft cards with gentle shadows"),
    ThemeFamily("neumorph", "Neumorph", "clay", LookStyle.CLAY, false, "Soft grey raised cards"),
    ThemeFamily("cloud", "Cloud", "clay", LookStyle.CLAY, false, "White cards on a light sky"),
    ThemeFamily("marshmallow", "Marshmallow", "clay", LookStyle.CLAY, false, "Puffy white on a warm tint"),
    ThemeFamily("paper", "Paper", "paper", LookStyle.PAPER, false, "Warm paper with ink lines"),
    ThemeFamily("notebook", "Notebook", "paper", LookStyle.PAPER, false, "Clean notebook pages"),
    ThemeFamily("parchment", "Parchment", "paper", LookStyle.PAPER, false, "Old golden parchment"),
    ThemeFamily("newsprint", "Newsprint", "paper", LookStyle.PAPER, false, "Grey newspaper, one colour"),
    ThemeFamily("kraft", "Kraft", "paper", LookStyle.PAPER, false, "Brown kraft paper"),
    ThemeFamily("sunset", "Gradient Light", "gradient", LookStyle.SUNSET, false, "Two-colour light gradient"),
    ThemeFamily("duotone", "Duotone", "gradient", LookStyle.SUNSET, false, "Strong two-colour gradient"),
    ThemeFamily("sunrise", "Sunrise", "gradient", LookStyle.SUNSET, false, "Morning orange into your colour"),
    ThemeFamily("peach", "Peach Fuzz", "gradient", LookStyle.SUNSET, false, "Soft peach blend"),
    ThemeFamily("holo", "Holographic", "gradient", LookStyle.SUNSET, false, "Shiny holographic pastels"),
    ThemeFamily("mono", "Minimal Light", "minimal", LookStyle.MONO, false, "Plain light grey, one colour"),
    ThemeFamily("purewhite", "Pure White", "minimal", LookStyle.MONO, false, "All white, very clean"),
    ThemeFamily("softgrey", "Soft Grey", "minimal", LookStyle.MONO, false, "Light grey with white cards"),
    ThemeFamily("swiss", "Swiss", "minimal", LookStyle.MONO, false, "Black text, white and grey blocks"),
    ThemeFamily("graphite", "Minimal Dark", "minimaldark", LookStyle.GRAPHITE, true, "Plain dark grey"),
    ThemeFamily("charcoal", "Charcoal", "minimaldark", LookStyle.GRAPHITE, true, "Warm charcoal"),
    ThemeFamily("slatedark", "Slate Dark", "minimaldark", LookStyle.GRAPHITE, true, "Blue-grey slate"),
    ThemeFamily("ink", "Ink", "minimaldark", LookStyle.GRAPHITE, true, "Dark tinted with your colour"),
    ThemeFamily("dim", "Dim", "minimaldark", LookStyle.GRAPHITE, true, "Softer dark, easy on the eyes"),
    ThemeFamily("neon", "Neon Night", "neon", LookStyle.NEON, true, "Glowing neon edges"),
    ThemeFamily("cyber", "Cyberpunk", "neon", LookStyle.NEON, true, "Purple city lights"),
    ThemeFamily("synthwave", "Synthwave", "neon", LookStyle.NEON, true, "80s purple and blue"),
    ThemeFamily("laser", "Laser", "neon", LookStyle.NEON, true, "Thin laser lines on black"),
    ThemeFamily("electric", "Electric", "neon", LookStyle.NEON, true, "Deep blue electric glow"),
    ThemeFamily("amoled", "AMOLED Black", "amoled", LookStyle.AMOLED, true, "True black saves battery"),
    ThemeFamily("pitch", "Pitch Outline", "amoled", LookStyle.AMOLED, true, "Black with coloured outlines"),
    ThemeFamily("oledglow", "OLED Glow", "amoled", LookStyle.AMOLED, true, "Black with a soft colour glow"),
    ThemeFamily("woods", "Forest", "nature", LookStyle.FROST, true, "Dark green woods"),
    ThemeFamily("ocean", "Ocean", "nature", LookStyle.GLASS, false, "Light sea blue"),
    ThemeFamily("desert", "Desert", "nature", LookStyle.CLAY, false, "Warm sand"),
    ThemeFamily("sakura", "Sakura", "nature", LookStyle.GLASS, false, "Cherry blossom pink"),
    ThemeFamily("autumn", "Autumn", "nature", LookStyle.CLAY, false, "Orange leaves"),
    ThemeFamily("retro80s", "Retro 80s", "retro", LookStyle.NEON, true, "Arcade purple night"),
    ThemeFamily("vintage", "Vintage", "retro", LookStyle.PAPER, false, "Faded old print"),
    ThemeFamily("sepia", "Sepia", "retro", LookStyle.PAPER, false, "Brown photo tones"),
    ThemeFamily("terminal", "Terminal", "retro", LookStyle.GRAPHITE, true, "Green text on black")
) + Studio.families

object ThemeEngine {
    private val white = Color.White
    private val black = Color.Black
    private val cream = Color(0xFFF7F4EE)
    private val ink = Color(0xFF151C2C)

    private val familiesByKey = ThemeFamilies.associateBy { it.key }
    private val palettesByKey = Palettes.associateBy { it.key }

    fun family(key: String): ThemeFamily = familiesByKey[key] ?: ThemeFamilies[0]

    private fun build(f: ThemeFamily, p: Palette): ThemeSpec {
        val a = Color(p.accent)
        val a2 = Color(p.accent2)
        val style = f.style
        val monoFamilies = setOf("mono", "graphite", "newsprint", "sepia", "terminal", "swiss")
        val cats = if (f.key in monoFamilies) Cat.values().associateWith { a } else CategoryColors
        val id = f.key + "_" + p.key
        val name = (if (f.design == null) f.label else f.about) + " · " + p.name
        fun light(bg: List<Color>, card: Color, border: Color, solid: Color, acc: Color = a, text: Color = ink, sub: Color = Color(0xFF5B6478)) =
            ThemeSpec(id, name, style, f.key, p, false, bg, acc, a2, card, border, text, sub, solid, false, cats)
        fun dark(bg: List<Color>, card: Color, border: Color, solid: Color, glow: Boolean = false, acc: Color = mix(a, white, 0.35f), acc2: Color = mix(a2, white, 0.3f), text: Color = Color(0xFFEDF2F7), sub: Color = Color(0xFFB4BFCD)) =
            ThemeSpec(id, name, style, f.key, p, true, bg, acc, acc2, card, border, text, sub, solid, glow, cats)
        f.design?.let { d ->
            val base = if (f.dark) Color(0xFF111624) else white
            val text = if (f.dark) Color(0xFFF4F6FF) else ink
            // Each pattern and silhouette gives its 20 swatches a different supporting tone.
            val support = mix(a2, a, .04f * (d.pattern % 6))
            val main = mix(a, support, .025f * (d.form % 5))
            val accent = if (f.dark) mix(main, white, .39f) else mix(main, ink, .21f)
            val second = if (f.dark) mix(support, white, .34f) else mix(support, ink, .12f)
            val strength = .15f + (d.pattern % 4) * .035f
            val bg = listOf(mix(base, main, strength), mix(base, support, .055f), mix(base, support, strength))
            val solid = mix(base, accent, .045f)
            val panel = solid.copy(alpha = .76f + (d.form % 4) * .07f)
            return ThemeSpec(id, name, style, f.key, p, f.dark, bg, accent, second, panel,
                accent.copy(alpha = .32f), text, mix(text, solid, .25f), solid, style == LookStyle.NEON,
                cats.mapValues { mix(it.value, a, .22f) }, d)
        }
        return when (f.key) {
            // Glass
            "glass" -> light(listOf(mix(a, white, 0.86f), cream, mix(a2, white, 0.9f)), white.copy(alpha = 0.62f), white.copy(alpha = 0.9f), mix(a, white, 0.965f))
            "clearglass" -> light(listOf(mix(a, white, 0.92f), white, mix(a2, white, 0.94f)), white.copy(alpha = 0.45f), white.copy(alpha = 0.95f), mix(a, white, 0.97f))
            "milkglass" -> light(listOf(mix(a, white, 0.9f), Color(0xFFF8F8F6)), white.copy(alpha = 0.82f), white, mix(a, white, 0.97f))
            "tintglass" -> light(listOf(mix(a, white, 0.76f), mix(a2, white, 0.84f)), mix(a, white, 0.9f).copy(alpha = 0.7f), white.copy(alpha = 0.8f), mix(a, white, 0.95f))
            "iceglass" -> light(listOf(Color(0xFFE6F4FF), mix(a, Color(0xFFF2FAFF), 0.88f), Color(0xFFEAF6FB)), white.copy(alpha = 0.6f), white, Color(0xFFF4FAFF), sub = Color(0xFF4F6378))
            "prismglass" -> light(listOf(mix(a, white, 0.8f), mix(a2, white, 0.82f), mix(Color(0xFFB197FC), white, 0.8f)), white.copy(alpha = 0.6f), white.copy(alpha = 0.92f), mix(a, white, 0.96f))
            // Dark glass
            "frost" -> dark(listOf(mix(a, black, 0.76f), mix(a2, black, 0.86f)), white.copy(alpha = 0.09f), white.copy(alpha = 0.16f), mix(a, black, 0.82f))
            "smokeglass" -> dark(listOf(Color(0xFF1A1C22), Color(0xFF2A2D35)), white.copy(alpha = 0.07f), white.copy(alpha = 0.13f), Color(0xFF22252C))
            "deepsea" -> dark(listOf(mix(a, Color(0xFF021526), 0.8f), Color(0xFF03203A), mix(a2, Color(0xFF021526), 0.88f)), white.copy(alpha = 0.08f), white.copy(alpha = 0.15f), Color(0xFF0A2238))
            "aurora" -> dark(listOf(mix(a, black, 0.55f), mix(a2, black, 0.68f), Color(0xFF0A0E1C)), white.copy(alpha = 0.11f), white.copy(alpha = 0.18f), mix(a, black, 0.8f), true, mix(a, white, 0.4f), mix(a2, white, 0.35f), Color(0xFFF1F4FA), Color(0xFFC0C8D6))
            "galaxy" -> dark(listOf(Color(0xFF0B0820), mix(a2, black, 0.72f), Color(0xFF120E2E)), white.copy(alpha = 0.08f), white.copy(alpha = 0.15f), Color(0xFF15112E), true)
            // Pastel
            "vivid" -> light(listOf(mix(a, white, 0.9f), Color(0xFFFFFBF4), mix(a2, white, 0.9f)), white.copy(alpha = 0.82f), white, mix(a, white, 0.97f), sub = Color(0xFF4F5A70))
            "candy" -> light(listOf(mix(a, white, 0.85f), Color(0xFFFFE3EF), mix(a2, white, 0.86f)), white.copy(alpha = 0.88f), white, Color(0xFFFFF6FA))
            "sorbet" -> light(listOf(mix(a2, white, 0.8f), mix(a, white, 0.86f)), white.copy(alpha = 0.85f), white, mix(a2, white, 0.96f))
            "macaron" -> light(listOf(mix(a, white, 0.9f), Color(0xFFFFF8F0)), white, mix(a, white, 0.8f), white)
            "cotton" -> light(listOf(mix(a, white, 0.93f), Color(0xFFEFE8FF), mix(a2, white, 0.92f)), white.copy(alpha = 0.85f), white, Color(0xFFFBF8FF))
            // Soft clay
            "clay" -> light(listOf(mix(a, Color(0xFFEFEDE8), 0.9f), mix(a, Color(0xFFEFEDE8), 0.94f)), white, mix(a, white, 0.85f), white, sub = Color(0xFF5E6472))
            "neumorph" -> light(listOf(Color(0xFFE9EDF2), Color(0xFFE4E9EF)), Color(0xFFF0F3F7), white, Color(0xFFF0F3F7), sub = Color(0xFF5E6878))
            "cloud" -> light(listOf(Color(0xFFF4F7FB), mix(a, Color(0xFFEAF0F8), 0.92f)), white, Color(0xFFE6ECF4), white)
            "marshmallow" -> light(listOf(mix(a, Color(0xFFFFF5F8), 0.9f), Color(0xFFFFF7FA)), white, mix(a, white, 0.88f), white)
            // Paper
            "paper" -> light(listOf(Color(0xFFF6F1E7), Color(0xFFF2ECDF)), Color(0xFFFFFDF8), mix(a, Color(0xFFD9D1C1), 0.8f), Color(0xFFFFFDF8), mix(a, black, 0.1f), Color(0xFF2B2722), Color(0xFF6E665A))
            "notebook" -> light(listOf(Color(0xFFFBFAF5), Color(0xFFF7F5EE)), white, Color(0xFFE4E1D6), white, text = Color(0xFF1F2933), sub = Color(0xFF616B76))
            "parchment" -> light(listOf(Color(0xFFF3E9D2), Color(0xFFEADBB8)), Color(0xFFFBF4E2), Color(0xFFDCC9A0), Color(0xFFFBF4E2), mix(a, black, 0.15f), Color(0xFF3B2F1E), Color(0xFF75644A))
            "newsprint" -> light(listOf(Color(0xFFEDEDE8), Color(0xFFE6E6E0)), Color(0xFFF7F7F2), Color(0xFFD4D4CC), Color(0xFFF7F7F2), mix(a, black, 0.2f), Color(0xFF111111), Color(0xFF55554F))
            "kraft" -> light(listOf(Color(0xFFD9C3A0), Color(0xFFCFB48A)), Color(0xFFEBDDC4), Color(0xFFC4A87A), Color(0xFFEBDDC4), mix(a, black, 0.15f), Color(0xFF2E2316), Color(0xFF5E4C33))
            // Gradient
            "sunset" -> light(listOf(mix(a, white, 0.72f), mix(a2, white, 0.78f), mix(a, white, 0.88f)), white.copy(alpha = 0.7f), white.copy(alpha = 0.95f), mix(a, white, 0.96f), mix(a, black, 0.08f), sub = Color(0xFF4D566A))
            "duotone" -> light(listOf(mix(a, white, 0.58f), mix(a2, white, 0.62f)), white.copy(alpha = 0.74f), white, mix(a, white, 0.95f), mix(a, black, 0.15f), sub = Color(0xFF3F475A))
            "sunrise" -> light(listOf(mix(Color(0xFFFFB86B), white, 0.55f), mix(a2, white, 0.75f), mix(a, white, 0.84f)), white.copy(alpha = 0.72f), white, Color(0xFFFFF8F0), mix(a, black, 0.08f))
            "peach" -> light(listOf(Color(0xFFFFE5D9), mix(a, white, 0.86f), Color(0xFFFFF1E6)), white.copy(alpha = 0.78f), white, Color(0xFFFFF8F3))
            "holo" -> light(listOf(mix(a, Color(0xFFE0F7FA), 0.88f), mix(a2, Color(0xFFF3E5F5), 0.86f), Color(0xFFFFF9D6)), white.copy(alpha = 0.6f), white, Color(0xFFFBFAFF))
            // Minimal
            "mono" -> light(listOf(Color(0xFFF4F5F7), Color(0xFFF4F5F7)), white, Color(0xFFE3E6EC), white, text = Color(0xFF111827), sub = Color(0xFF6B7280))
            "purewhite" -> light(listOf(white, white), white, Color(0xFFECEEF2), white, text = Color(0xFF111827), sub = Color(0xFF6B7280))
            "softgrey" -> light(listOf(Color(0xFFECEEF1), Color(0xFFE7E9ED)), Color(0xFFF8F9FA), Color(0xFFDDE0E5), Color(0xFFF8F9FA), text = Color(0xFF1F2937), sub = Color(0xFF6B7280))
            "swiss" -> light(listOf(white, Color(0xFFF7F7F7)), Color(0xFFF2F2F2), Color(0x1F000000), white, text = black, sub = Color(0xFF555555))
            // Minimal dark
            "graphite" -> dark(listOf(Color(0xFF121418), Color(0xFF16191F)), Color(0xFF1C1F26), Color(0xFF2A2F38), Color(0xFF1C1F26), acc2 = a2, text = Color(0xFFE8EAEE), sub = Color(0xFF9AA1AD))
            "charcoal" -> dark(listOf(Color(0xFF1B1D21), Color(0xFF202227)), Color(0xFF24272D), Color(0xFF33363D), Color(0xFF24272D), text = Color(0xFFECECEC), sub = Color(0xFFA0A3A8))
            "slatedark" -> dark(listOf(Color(0xFF0F172A), Color(0xFF111827)), Color(0xFF1E293B), Color(0xFF334155), Color(0xFF1E293B), text = Color(0xFFE2E8F0), sub = Color(0xFF94A3B8))
            "ink" -> dark(listOf(mix(a, Color(0xFF0A0A12), 0.9f), mix(a2, Color(0xFF0A0A12), 0.92f)), mix(a, Color(0xFF14141E), 0.88f), mix(a, Color(0xFF14141E), 0.72f), mix(a, Color(0xFF14141E), 0.88f))
            "dim" -> dark(listOf(Color(0xFF22252B), Color(0xFF2A2E35)), Color(0xFF30343C), Color(0xFF3B4049), Color(0xFF30343C), text = Color(0xFFE6E8EB), sub = Color(0xFFA9AEB6))
            // Neon
            "neon" -> dark(listOf(Color(0xFF0A1122), mix(a, Color(0xFF0B1020), 0.84f), Color(0xFF130B26)), mix(a, Color(0xFF0D1426), 0.9f).copy(alpha = 0.78f), mix(a, white, 0.2f).copy(alpha = 0.55f), mix(a, Color(0xFF0D1426), 0.9f), true, mix(a, white, 0.25f), mix(a2, white, 0.2f), Color(0xFFEFF3FF), Color(0xFFA9B4CC))
            "cyber" -> dark(listOf(Color(0xFF0D0221), Color(0xFF190535), mix(a2, Color(0xFF0D0221), 0.8f)), mix(a, Color(0xFF0D0221), 0.86f).copy(alpha = 0.82f), mix(a, white, 0.15f).copy(alpha = 0.6f), Color(0xFF14062B), true, mix(a, white, 0.2f), mix(a2, white, 0.2f))
            "synthwave" -> dark(listOf(Color(0xFF1A0B2E), Color(0xFF3B0F4F), Color(0xFF0B1D3A)), Color(0xFF241040).copy(alpha = 0.82f), mix(a2, white, 0.2f).copy(alpha = 0.55f), Color(0xFF1E0E36), true, mix(a, white, 0.25f), mix(a2, white, 0.25f))
            "laser" -> dark(listOf(Color(0xFF05060A), Color(0xFF080A10)), Color(0xFF0C0E14).copy(alpha = 0.92f), mix(a, white, 0.2f).copy(alpha = 0.7f), Color(0xFF0C0E14), true, mix(a, white, 0.25f))
            "electric" -> dark(listOf(mix(a, Color(0xFF000814), 0.85f), Color(0xFF001D3D)), mix(a, Color(0xFF001D3D), 0.85f).copy(alpha = 0.8f), mix(a, white, 0.3f).copy(alpha = 0.5f), Color(0xFF00142B), true)
            // AMOLED
            "amoled" -> dark(listOf(black, black), Color(0xFF0E0F12), mix(a, black, 0.55f), Color(0xFF0E0F12), true, mix(a, white, 0.3f), mix(a2, white, 0.3f), Color(0xFFF2F2F2), Color(0xFFA3A3A3))
            "pitch" -> dark(listOf(black, black), black, mix(a, white, 0.2f).copy(alpha = 0.8f), Color(0xFF0A0A0A), false, mix(a, white, 0.3f), mix(a2, white, 0.3f), Color(0xFFF2F2F2), Color(0xFFA3A3A3))
            "oledglow" -> dark(listOf(black, mix(a, black, 0.9f)), Color(0xFF08080A), mix(a, black, 0.45f), Color(0xFF0A0A0C), true, mix(a, white, 0.3f), mix(a2, white, 0.3f), Color(0xFFF2F2F2), Color(0xFFA3A3A3))
            // Nature
            "woods" -> dark(listOf(mix(a, Color(0xFF0F2419), 0.85f), Color(0xFF1B3A2A)), white.copy(alpha = 0.08f), white.copy(alpha = 0.14f), Color(0xFF16301F), text = Color(0xFFEAF5EE), sub = Color(0xFFAFC7B8))
            "ocean" -> light(listOf(Color(0xFFE3F2FD), mix(a, white, 0.86f), Color(0xFFE0F7FA)), white.copy(alpha = 0.66f), white, Color(0xFFF3FAFF))
            "desert" -> light(listOf(Color(0xFFF6E7CB), Color(0xFFEAD2AC)), Color(0xFFFFF8EC), Color(0xFFE6D2AE), Color(0xFFFFF8EC), mix(a, black, 0.1f), Color(0xFF3A2C18), Color(0xFF6E5B3E))
            "sakura" -> light(listOf(Color(0xFFFFF0F5), mix(a, Color(0xFFFDE2E4), 0.9f), Color(0xFFFDE2E4)), white.copy(alpha = 0.8f), white, Color(0xFFFFF7FA))
            "autumn" -> light(listOf(Color(0xFFFCEBD5), Color(0xFFF4D3B5)), Color(0xFFFFF7EE), Color(0xFFEBCBA6), Color(0xFFFFF7EE), mix(a, black, 0.08f), Color(0xFF3B2414), Color(0xFF6F5240))
            // Retro
            "retro80s" -> dark(listOf(Color(0xFF2D1B4E), Color(0xFF11052C)), Color(0xFF2A1748).copy(alpha = 0.85f), mix(a2, white, 0.3f).copy(alpha = 0.5f), Color(0xFF22113E), true, mix(a, white, 0.3f), mix(a2, white, 0.3f))
            "vintage" -> light(listOf(Color(0xFFEFE6D5), Color(0xFFE8DCC4)), Color(0xFFF8F1E3), Color(0xFFDCCDB0), Color(0xFFF8F1E3), mix(a, Color(0xFF6B5A44), 0.35f), Color(0xFF3B3226), Color(0xFF76684F))
            "sepia" -> light(listOf(Color(0xFFE8DCC5), Color(0xFFE0D0B3)), Color(0xFFF3EADA), Color(0xFFD5C2A0), Color(0xFFF3EADA), mix(a, Color(0xFF704214), 0.5f), Color(0xFF3E2C1C), Color(0xFF7A6046))
            "terminal" -> dark(listOf(Color(0xFF050805), Color(0xFF070D07)), Color(0xFF0A110A), Color(0xFF1B3A1B), Color(0xFF0A110A), false, mix(a, Color(0xFF33FF66), 0.55f), mix(a2, Color(0xFF33FF66), 0.4f), Color(0xFFB6F2B6), Color(0xFF6FBF6F))
            else -> light(listOf(mix(a, white, 0.86f), cream, mix(a2, white, 0.9f)), white.copy(alpha = 0.62f), white.copy(alpha = 0.9f), mix(a, white, 0.965f))
        }
    }

    private val cache = HashMap<String, ThemeSpec>()

    /** One theme of one type in one colour. */
    fun get(familyKey: String, paletteKey: String): ThemeSpec = byId(familyKey + "_" + paletteKey)

    /** Every type in every colour. */
    val all: List<ThemeSpec> by lazy { ThemeFamilies.flatMap { f -> ThemePalettes.map { byId(f.key + "_" + it.key) } } }

    fun ofFamily(key: String): List<ThemeSpec> = ThemePalettes.map { get(key, it.key) }

    fun ofGroup(group: String): List<ThemeSpec> = ThemeFamilies.filter { it.group == group }.flatMap { ofFamily(it.key) }

    val count: Int get() = ThemeFamilies.size * ThemePalettes.size

    val default: ThemeSpec by lazy { byId("glass_teal") }

    fun byId(id: String): ThemeSpec = synchronized(cache) {
        cache.getOrPut(id) {
            val i = id.indexOf('_')
            val f = if (i > 0) familiesByKey[id.substring(0, i)] else null
            val p = if (i > 0) palettesByKey[id.substring(i + 1)] else null
            if (f != null && p != null) build(f, p) else build(ThemeFamilies[0], Palettes[0])
        }
    }

    /** Same colours in the opposite brightness (used when a photo wallpaper needs light text). */
    fun counterpart(spec: ThemeSpec, dark: Boolean): ThemeSpec {
        if (spec.dark == dark) return spec
        if (spec.design != null) return get(spec.family.dropLast(1) + if (dark) "n" else "d", spec.palette.key)
        return get(if (dark) "frost" else "glass", spec.palette.key)
    }

    fun withAccent(spec: ThemeSpec, accent: Color): ThemeSpec =
        spec.copy(accent = if (spec.dark) mix(accent, white, 0.3f) else accent)

    fun scheme(s: ThemeSpec): ColorScheme {
        val a = s.accent
        return if (!s.dark) lightColorScheme(
            primary = a, onPrimary = onColor(a),
            primaryContainer = mix(a, white, 0.82f), onPrimaryContainer = mix(a, black, 0.7f),
            inversePrimary = mix(a, white, 0.45f),
            secondary = s.accent2, onSecondary = onColor(s.accent2),
            secondaryContainer = mix(s.accent2, white, 0.85f), onSecondaryContainer = mix(s.accent2, black, 0.72f),
            tertiary = Color(0xFFE0A100), onTertiary = Color(0xFF1C2438),
            tertiaryContainer = Color(0xFFFFEFB8), onTertiaryContainer = Color(0xFF4A3600),
            background = s.bg.first(), onBackground = s.text,
            surface = s.solid, onSurface = s.text,
            surfaceVariant = mix(a, white, 0.88f), onSurfaceVariant = s.subText,
            surfaceTint = a,
            surfaceContainerLowest = white,
            surfaceContainerLow = mix(s.solid, white, 0.5f),
            surfaceContainer = white,
            surfaceContainerHigh = mix(a, white, 0.94f),
            surfaceContainerHighest = mix(a, white, 0.9f),
            outline = mix(s.subText, white, 0.25f), outlineVariant = mix(a, white, 0.8f)
        ) else darkColorScheme(
            primary = a, onPrimary = onColor(a),
            primaryContainer = mix(s.palette.let { Color(it.accent) }, black, 0.45f), onPrimaryContainer = Color.White,
            inversePrimary = Color(s.palette.accent),
            secondary = s.accent2, onSecondary = onColor(s.accent2),
            secondaryContainer = mix(Color(s.palette.accent2), black, 0.5f), onSecondaryContainer = Color.White,
            tertiary = Color(0xFFFFD257), onTertiary = Color(0xFF2E2200),
            tertiaryContainer = Color(0xFF5A4300), onTertiaryContainer = Color(0xFFFFEFB8),
            background = s.bg.first(), onBackground = s.text,
            surface = s.solid, onSurface = s.text,
            surfaceVariant = mix(s.solid, white, 0.08f), onSurfaceVariant = s.subText,
            surfaceTint = a,
            surfaceContainerLowest = mix(s.solid, black, 0.3f),
            surfaceContainerLow = mix(s.solid, black, 0.1f),
            surfaceContainer = mix(s.solid, white, 0.04f),
            surfaceContainerHigh = mix(s.solid, white, 0.08f),
            surfaceContainerHighest = mix(s.solid, white, 0.12f),
            outline = mix(s.subText, black, 0.2f), outlineVariant = mix(s.solid, white, 0.18f)
        )
    }
}

/** The active theme, for anything that draws glass, glow or category colours. */
val LocalLook = staticCompositionLocalOf { ThemeEngine.default }
