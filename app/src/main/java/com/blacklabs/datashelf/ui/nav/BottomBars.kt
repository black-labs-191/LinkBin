package com.blacklabs.datashelf.ui.nav

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.FolderSpecial
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material.icons.rounded.Widgets
import com.blacklabs.datashelf.ui.common.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.blacklabs.datashelf.R
import com.blacklabs.datashelf.data.Prefs
import com.blacklabs.datashelf.ui.common.PlusBadge
import com.blacklabs.datashelf.ui.common.softShadow
import com.blacklabs.datashelf.ui.theme.Cat
import com.blacklabs.datashelf.ui.theme.LocalLook
import com.blacklabs.datashelf.ui.theme.ThemeSpec
import com.blacklabs.datashelf.ui.theme.mix

/** A destination that can sit in the bottom bar. */
data class BarTab(val key: String, val label: String, val icon: ImageVector)

val AllBarTabs = listOf(
    BarTab("home", "Home", Icons.Rounded.Home),
    BarTab("vault", "Links", Icons.Rounded.Link),
    BarTab("souls", "LinkSouls", Icons.Rounded.Forum),
    BarTab("files", "Files", Icons.Rounded.Folder),
    BarTab("apps", "Apps", Icons.Rounded.Android),
    BarTab("tools", "Tools", Icons.Rounded.Widgets),
    BarTab("office", "Office", Icons.Rounded.Description),
    BarTab("media", "Media", Icons.Rounded.PhotoLibrary),
    BarTab("bins", "Bins", Icons.Rounded.FolderSpecial),
    BarTab("tags", "Tags", Icons.Rounded.Tag),
    BarTab("backup", "Backup", Icons.Rounded.CloudSync),
    BarTab("themes", "Themes", Icons.Rounded.Palette),
    BarTab("cleaner", "Cleaner", Icons.Rounded.CleaningServices),
    BarTab("network", "Speed", Icons.Rounded.Speed),
    BarTab("passwords", "Passwords", Icons.Rounded.Key),
    BarTab("explorer", "Explorer", Icons.Rounded.FolderOpen),
    BarTab("inbox", "Inbox", Icons.Rounded.Notifications),
    BarTab("services", "Services", Icons.Rounded.Apps),
    BarTab("barstudio", "Bar studio", Icons.Rounded.Tune),
    BarTab("account", "Account", Icons.Rounded.AccountCircle),
    BarTab("settings", "Settings", Icons.Rounded.Settings)
)

fun barTabsFrom(csv: String): List<BarTab> {
    val keys = csv.split(',').map { it.trim() }.filter { it.isNotEmpty() }
    val list = keys.mapNotNull { k -> AllBarTabs.firstOrNull { it.key == k } }.distinctBy { it.key }
    return if (list.size >= 2) list.take(6) else AllBarTabs.filter { it.key in setOf("home", "vault", "files", "apps", "tools", "settings") }
}

// ---------------------------------------------------------------------------------------------
// Bar recipe: every part can be mixed with every other part.
// ---------------------------------------------------------------------------------------------

data class BarConfig(
    val shape: String = "split",
    val basket: String = "logo",
    val pill: String = "pill",
    val icons: String = "rounded",
    val frame: String = "none",
    val labels: String = "all",
    val color: String = "glass",
    val size: String = "m",
    val iconSize: String = "m",
    val gap: Int = 3,
    val shift: Int = 0
) {
    fun encode(): String = listOf(shape, basket, pill, icons, frame, labels, color, size, iconSize, gap, shift).joinToString("|")

    companion object {
        fun decode(s: String): BarConfig? {
            val p = s.trim().split('|')
            if (p.size < 7) return null
            return BarConfig(p[0], p[1], p[2], p[3], p[4], p[5], p[6], p.getOrElse(7) { "m" }, p.getOrElse(8) { "m" },
                p.getOrNull(9)?.toIntOrNull()?.coerceIn(0,10) ?: 3,
                p.getOrNull(10)?.toIntOrNull()?.coerceIn(-5,5) ?: 0)
        }
    }
}

data class BarOption(val key: String, val label: String, val about: String = "")

object BarKit {
    val shapes = listOf(
        BarOption("split", "Split glass", "Two pills with the basket between them"),
        BarOption("floating", "Floating pill", "One floating bar"),
        BarOption("island", "Island", "Narrow bar in the middle"),
        BarOption("capsule", "Capsule", "Fully round floating bar"),
        BarOption("squircle", "Soft square", "Floating bar with gentle corners"),
        BarOption("docked", "Docked", "Full width, round top corners"),
        BarOption("sheet", "Sheet", "Docked with a grab handle"),
        BarOption("tray", "Tray", "Docked with side margins"),
        BarOption("classic", "Classic", "Flat Material bar"),
        BarOption("notch", "Notch", "Basket sits in a cut-out"),
        BarOption("curve", "Hill", "Basket sits on a raised curve"),
        BarOption("segmented", "Segments", "Every tab is its own tile"),
        BarOption("minimal", "Minimal", "No bar, just icons"),
        BarOption("wide", "Wide", "Floating, almost edge to edge"),
        BarOption("compact", "Compact", "Small floating bar in the middle"),
        BarOption("sharp", "Sharp", "Floating bar with small corners"),
        BarOption("dockline", "Docked line", "Flat bar with a coloured top line"),
        BarOption("bubbleisland", "Bubble island", "Round island with big margins")
    )
    val baskets = listOf(
        BarOption("logo", "Big plus"), BarOption("linked", "Chain basket"),
        BarOption("label", "Plus on label"),
        BarOption("plain", "Basket only"),
        BarOption("corner", "Corner plus"),
        BarOption("tilted", "Tilted"),
        BarOption("glow", "Glowing"),
        BarOption("circle", "White disc"),
        BarOption("ring", "Gradient ring"),
        BarOption("raised", "Raised disc"),
        BarOption("orange", "Orange disc"),
        BarOption("accent", "Theme disc"),
        BarOption("squircle", "Square button"),
        BarOption("mono", "One colour"),
        BarOption("neon", "Neon"),
        BarOption("outline", "Dashed"),
        BarOption("mini", "Mini"),
        BarOption("plus", "Plus only"),
        BarOption("light", "Light basket"),
        BarOption("line", "Line art"),
        BarOption("halo", "Halo"),
        BarOption("sticker", "Sticker"),
        BarOption("glassdisc", "Glass disc"),
        BarOption("duo", "Two-tone tile"),
        BarOption("pillbtn", "Add pill"),
        BarOption("shadowbox", "White box"),
        BarOption("bottomplus", "Plus below")
    )
    val pills = listOf(
        BarOption("pill", "Pill"), BarOption("capsule", "Capsule"), BarOption("bubble", "Bubble"),
        BarOption("gradient", "Gradient pill"), BarOption("outline", "Outline pill"), BarOption("shadow", "Raised chip"),
        BarOption("blob", "Circle"), BarOption("square", "Square"), BarOption("ring", "Ring"),
        BarOption("glow", "Glow"), BarOption("dot", "Dot"), BarOption("underline", "Underline"),
        BarOption("topline", "Top line"), BarOption("lift", "Lift"), BarOption("tint", "Colour only"),
        BarOption("frame", "Frame"), BarOption("cornerdot", "Corner dot"), BarOption("glowline", "Glow line"),
        BarOption("chip", "Name chip"), BarOption("scale", "Grow"), BarOption("softsquare", "Soft square"),
        BarOption("double", "Dot + line"),
        BarOption("leaf","Leaf"), BarOption("ticket","Ticket"), BarOption("orbit","Orbit"),
        BarOption("ribbon","Ribbon"), BarOption("frosted","Frost"), BarOption("duet","Duet"),
        BarOption("lozenge","Lozenge"), BarOption("bookmark","Bookmark")
    )
    val iconSets = listOf(
        BarOption("play", "Playful"), BarOption("studio", "Studio"), BarOption("rounded", "Rounded"), BarOption("outlined", "Outlined"), BarOption("filled", "Filled"),
        BarOption("sharp", "Sharp"), BarOption("twotone", "Two-tone")
    )
    val frames = listOf(
        BarOption("jewel", "Jewels"), BarOption("soda", "Pastel squares"), BarOption("halo", "Colour rings"), BarOption("petal", "Petals"),
        BarOption("none", "Plain"), BarOption("colorful", "Colourful"), BarOption("circle", "Soft circles"),
        BarOption("squircle", "Soft squares"), BarOption("gradient", "Colour discs"),
        BarOption("ring", "Rings"), BarOption("chips", "White chips"),
        BarOption("cut","Bevel"), BarOption("drop","Drop"), BarOption("tile","Tile"),
        BarOption("sun","Sunset"), BarOption("ink","Ink"), BarOption("mint","Mint"),
        BarOption("prism","Prism"), BarOption("orbit","Double ring")
    )
    val iconStyles = frames.flatMap { frame -> iconSets.map { set -> set to frame } }
    val labelModes = listOf(BarOption("all", "All names"), BarOption("selected", "Selected only"), BarOption("none", "No names"))
    val colors = listOf(
        BarOption("lagoon", "Sea glass"), BarOption("lilac", "Lilac sky"), BarOption("orchid", "Berry night"), BarOption("twilight", "Blue hour"),
        BarOption("glass", "Glass"), BarOption("theme", "Theme"), BarOption("white", "White"), BarOption("tinted", "Tinted"),
        BarOption("pastel", "Pastel"), BarOption("outline", "Outlined"), BarOption("accent", "Accent"), BarOption("gradient", "Gradient"),
        BarOption("dark", "Dark"), BarOption("black", "Black"), BarOption("neon", "Neon"),
        BarOption("frost", "Frost"), BarOption("sunset", "Sunset"), BarOption("ocean", "Ocean"),
        BarOption("forest", "Forest"), BarOption("candy", "Candy"), BarOption("midnight", "Midnight"),
        BarOption("sand", "Sand"), BarOption("clear", "Clear")
    )
    val sizes = listOf(BarOption("xs", "Tiny"), BarOption("s", "Small"), BarOption("m", "Medium"), BarOption("l", "Large"), BarOption("xl", "Huge"))
    val iconSizes = listOf(BarOption("s", "Small icons"), BarOption("m", "Normal icons"), BarOption("l", "Big icons"))

    private val presetLines = listOf(
        "Galaxy Split|split|logo|pill|rounded|jewel|all|glass|m|m",
        "Pearl Float|floating|logo|dot|outlined|none|all|white|m|m",
        "Midnight Dock|docked|logo|dot|rounded|halo|all|twilight|m|m",
        "Mint Island|capsule|logo|lift|play|soda|selected|lagoon|m|m",
        "LinkSouls Bloom|split|logo|dot|play|jewel|all|lagoon|m|m",
        "Lavender Soda|floating|ring|underline|studio|soda|all|lilac|m|m",
        "Orchid Lights|capsule|glow|dot|outlined|halo|selected|orchid|m|l",
        "Sunrise Petals|split|logo|lift|rounded|petal|all|sand|m|m",
        "Blue Hour|docked|raised|dot|studio|jewel|all|twilight|m|m",
        "Mint Pop|squircle|logo|lift|rounded|soda|selected|lagoon|m|m",
        "Rose Garden|tray|ring|scale|play|petal|none|candy|m|m",
        "Prism|wide|logo|dot|twotone|halo|all|theme|m|m",
        "LinkBin Glass|split|logo|pill|rounded|none|all|glass|m",
        "Floating Pill|floating|logo|pill|rounded|none|all|glass|m",
        "Docked Classic|docked|logo|pill|rounded|none|all|theme|m",
        "Material|classic|logo|capsule|rounded|none|all|theme|m",
        "Bubble Pop|floating|logo|bubble|rounded|none|none|white|m",
        "Minimal Dots|minimal|plain|dot|outlined|none|none|glass|m",
        "Neon Night|floating|neon|glow|rounded|none|all|neon|m",
        "Outline Clean|floating|logo|outline|outlined|none|all|outline|m",
        "Island|island|corner|blob|rounded|none|none|white|m",
        "Capsule|capsule|logo|pill|rounded|none|selected|glass|m",
        "Notch Disc|notch|circle|dot|rounded|none|all|white|m",
        "Hill Top|curve|raised|tint|rounded|none|all|theme|m",
        "Segments|segmented|logo|capsule|rounded|none|all|glass|s",
        "Bottom Sheet|sheet|logo|pill|rounded|none|all|theme|m",
        "Soft Square|squircle|squircle|square|rounded|none|none|white|m",
        "Tray|tray|logo|underline|rounded|none|all|glass|m",
        "Ocean Gradient|floating|logo|lift|rounded|none|all|gradient|m",
        "Accent Solid|docked|orange|topline|rounded|none|all|accent|m",
        "AMOLED|docked|mono|dot|outlined|none|none|black|m",
        "Dark Glass|split|glow|glow|rounded|none|all|dark|m",
        "Colourful|floating|logo|tint|rounded|colorful|all|white|m",
        "Candy Discs|floating|logo|pill|rounded|gradient|none|white|m",
        "Soft Circles|floating|logo|blob|outlined|circle|none|glass|m",
        "Square Icons|split|logo|square|rounded|squircle|none|glass|m",
        "Sharp Pro|docked|plain|underline|sharp|none|all|white|m",
        "Two-Tone|floating|logo|pill|twotone|none|all|white|m",
        "Filled Bold|classic|logo|capsule|filled|none|all|theme|m",
        "Pastel Dream|floating|logo|shadow|rounded|none|all|pastel|m",
        "Tinted Glass|split|label|pill|rounded|none|all|tinted|m",
        "Ring Tone|island|ring|ring|outlined|none|none|white|m",
        "Lift Off|capsule|raised|lift|rounded|none|selected|glass|m",
        "Gradient Pills|floating|accent|gradient|rounded|none|selected|white|m",
        "Neon Notch|notch|neon|glow|outlined|none|none|neon|m",
        "Night Hill|curve|orange|dot|rounded|none|none|dark|m",
        "Paper|tray|plain|underline|outlined|none|all|white|m",
        "Playful|floating|tilted|bubble|rounded|colorful|none|white|m",
        "Mono Black|capsule|mono|blob|filled|none|none|black|m",
        "Orange Pop|docked|orange|square|rounded|none|all|white|m",
        "Accent Island|island|accent|tint|rounded|none|selected|accent|m",
        "Halo|split|ring|glow|outlined|circle|none|dark|m",
        "Raised Chips|segmented|logo|shadow|rounded|none|all|pastel|s",
        "Underlined|classic|plain|underline|outlined|none|all|white|m",
        "Top Lines|docked|logo|topline|sharp|none|all|theme|m",
        "Dotty Island|island|mini|dot|rounded|none|none|glass|m",
        "Plus Centre|floating|plus|pill|rounded|none|all|white|m",
        "Outline Notch|notch|outline|outline|outlined|none|all|outline|m",
        "Gradient Hill|curve|squircle|lift|rounded|none|all|gradient|m",
        "Frosted Tiles|segmented|glow|blob|rounded|circle|none|tinted|s",
        "Sheet Bubble|sheet|corner|bubble|rounded|none|none|white|m",
        "Midnight Pill|floating|mono|pill|rounded|none|all|dark|m",
        "Rainbow Tray|tray|logo|tint|rounded|gradient|none|white|m",
        "Corner Plus|split|corner|capsule|outlined|none|all|white|m",
        "Square Dock|docked|squircle|square|sharp|squircle|none|white|m",
        "Neon Split|split|neon|ring|outlined|none|all|neon|m",
        "Calm Minimal|minimal|mini|lift|rounded|none|selected|glass|m",
        "Classic Two-Tone|classic|label|pill|twotone|none|all|theme|m",
        "Big Basket|floating|logo|pill|rounded|none|all|glass|l",
        "Small & Neat|capsule|logo|dot|rounded|none|none|white|s"
    )

    private val moreLines = listOf(
        "Frost Wide|wide|light|frame|outlined|none|all|frost|m",
        "Sunset Pill|floating|pillbtn|chip|rounded|none|none|sunset|m",
        "Ocean Dock|dockline|halo|glowline|rounded|none|all|ocean|m",
        "Forest Night|docked|line|dot|outlined|none|none|forest|m",
        "Candy Shop|bubbleisland|sticker|softsquare|rounded|colorful|none|candy|m",
        "Midnight Notch|notch|glassdisc|glow|rounded|none|none|midnight|m",
        "Sand Dunes|curve|duo|underline|rounded|none|all|sand|m",
        "Clear Sky|minimal|light|scale|outlined|none|none|clear|m",
        "Compact Pro|compact|plus|cornerdot|sharp|none|none|white|s",
        "Sharp Edge|sharp|shadowbox|frame|sharp|none|all|theme|m",
        "Ring Leader|floating|halo|ring|outlined|ring|none|white|m",
        "White Chips|wide|logo|softsquare|rounded|chips|none|pastel|m",
        "Big Icons|docked|logo|pill|rounded|none|none|theme|m|l",
        "Tiny Basket|floating|logo|dot|rounded|none|all|glass|xs",
        "Huge Basket|curve|logo|tint|rounded|none|none|white|xl",
        "Neon Chips|island|neon|chip|rounded|none|none|neon|m",
        "Dot Line|tray|plus|double|rounded|none|all|white|m",
        "Glow Line Dark|dockline|light|glowline|outlined|none|all|dark|m",
        "Frosted Glass|split|glassdisc|softsquare|rounded|circle|none|frost|m",
        "Bottom Plus|floating|bottomplus|pill|rounded|none|all|white|m"
    )

    private val shapeNames = mapOf(
        "split" to "Split", "floating" to "Float", "island" to "Island", "capsule" to "Capsule", "squircle" to "Soft",
        "docked" to "Dock", "sheet" to "Sheet", "tray" to "Tray", "classic" to "Classic", "notch" to "Notch",
        "curve" to "Hill", "segmented" to "Tiles", "minimal" to "Bare", "wide" to "Wide", "compact" to "Mini",
        "sharp" to "Edge", "dockline" to "Line Dock", "bubbleisland" to "Bubble"
    )
    private val colorNames = mapOf(
        "lagoon" to "Sea glass", "lilac" to "Lilac", "orchid" to "Berry", "twilight" to "Blue hour",
        "glass" to "Glass", "theme" to "Theme", "white" to "Snow", "tinted" to "Tint", "pastel" to "Pastel",
        "outline" to "Outline", "accent" to "Accent", "gradient" to "Gradient", "dark" to "Dark", "black" to "Onyx",
        "neon" to "Neon", "frost" to "Frost", "sunset" to "Sunset", "ocean" to "Ocean", "forest" to "Forest",
        "candy" to "Candy", "midnight" to "Midnight", "sand" to "Sand", "clear" to "Clear"
    )

    /** More bars made by mixing shapes, colours, baskets and pills (each one different). */
    private fun generated(): List<Pair<String, BarConfig>> {
        val shapeKeys = shapes.map { it.key }
        val colorKeys = colors.map { it.key }
        val basketKeys = baskets.map { it.key }
        val pillKeys = pills.map { it.key }
        val iconKeys = iconSets.map { it.key }
        val frameKeys = listOf("none", "none", "colorful", "circle", "none", "gradient", "ring", "none")
        val labelKeys = listOf("all", "none", "selected")
        val out = ArrayList<Pair<String, BarConfig>>()
        var i = 0
        while (out.size < 90) {
            val shape = shapeKeys[(i * 7) % shapeKeys.size]
            val color = colorKeys[(i * 5 + i / shapeKeys.size) % colorKeys.size]
            val c = BarConfig(
                shape = shape, basket = basketKeys[(i * 3 + 1) % basketKeys.size], pill = pillKeys[(i * 11 + 2) % pillKeys.size],
                icons = iconKeys[(i / 2) % iconKeys.size], frame = frameKeys[i % frameKeys.size], labels = labelKeys[(i / 3) % labelKeys.size],
                color = color, size = listOf("s", "m", "m", "l")[i % 4], iconSize = listOf("m", "m", "s", "l")[(i / 4) % 4]
            )
            val name = (colorNames[color] ?: color) + " " + (shapeNames[shape] ?: shape) + " " + (i / 18 + 1)
            out.add(name to c)
            i++
        }
        return out
    }

    /** Ready-made bars (name to recipe). */
    val presets: List<Pair<String, BarConfig>> by lazy {
        val hand = (presetLines + moreLines).mapNotNull { line ->
            val i = line.indexOf('|')
            if (i <= 0) null else BarConfig.decode(line.substring(i + 1))?.let { line.substring(0, i) to it }
        }
        val seen = hand.map { it.second }.toMutableSet()
        hand + generated().filter { seen.add(it.second) }
    }
}

/** The bar recipe saved in settings (falls back to the older single style setting). */
fun Prefs.barConfig(): BarConfig {
    val oldShape = if (BarKit.shapes.any { it.key == navStyle }) navStyle else when (navStyle) { "bubble" -> "floating"; "outline" -> "floating"; "neon" -> "floating"; else -> "split" }
    return BarConfig(
        shape = custom("bar.shape", oldShape),
        basket = custom("bar.basket", if (basketPlus == "center") "label" else "logo"),
        pill = custom("bar.pill", when (navStyle) { "bubble" -> "bubble"; "minimal" -> "dot"; "neon" -> "glow"; else -> "pill" }),
        icons = custom("bar.icons", "rounded"),
        frame = custom("bar.frame", "jewel"),
        labels = custom("bar.labels", if (navLabels) "all" else "none"),
        color = custom("bar.color", when (navStyle) { "neon" -> "neon"; "outline" -> "outline"; "classic" -> "theme"; else -> "glass" }),
        size = custom("bar.size", basketSize),
        iconSize = custom("bar.iconSize", "m"),
        gap = custom("bar.gap","3").toIntOrNull()?.coerceIn(0,10) ?: 3,
        shift = custom("bar.shift","0").toIntOrNull()?.coerceIn(-5,5) ?: 0
    )
}

fun Prefs.saveBar(c: BarConfig) {
    saveCustom("bar.shape", c.shape); saveCustom("bar.basket", c.basket); saveCustom("bar.pill", c.pill)
    saveCustom("bar.icons", c.icons); saveCustom("bar.frame", c.frame); saveCustom("bar.labels", c.labels)
    saveCustom("bar.color", c.color); saveCustom("bar.size", c.size); saveCustom("bar.iconSize", c.iconSize)
    saveCustom("bar.gap", c.gap.toString()); saveCustom("bar.shift", c.shift.toString())
}

/** Bars the user built and saved under a name. */
fun Prefs.savedBars(): List<Pair<String, BarConfig>> =
    custom("bar.saved", "").split('\n').mapNotNull { line ->
        val i = line.indexOf('=')
        if (i <= 0) null else BarConfig.decode(line.substring(i + 1))?.let { line.substring(0, i) to it }
    }

fun Prefs.saveSavedBars(list: List<Pair<String, BarConfig>>) {
    saveCustom("bar.saved", list.joinToString("\n") { (n, c) -> n.replace("\n", " ").replace("=", "-") + "=" + c.encode() })
}

/** Height of the bar row itself (screens add the navigation inset and some air). */
fun barHeight(cfg: BarConfig): Dp {
    val extra = (cfg.gap - 4).coerceAtLeast(0) + kotlin.math.abs(cfg.shift) * 2
    return if (cfg.labels == "none") 58.dp else (66 + extra + if (cfg.iconSize == "l") 4 else 0).dp
}

/** Extra room above the bar for shapes where the basket rises over the top edge. */
fun barRise(cfg: BarConfig): Dp = when {
    cfg.shape == "notch" || cfg.shape == "curve" -> 22.dp
    cfg.basket == "raised" -> 12.dp
    else -> 0.dp
}

/** Kept for older callers. */
fun barHeight(labels: Boolean): Dp = if (labels) 66.dp else 58.dp

fun basketWidth(size: String): Dp = when (size) { "xs" -> 44.dp; "s" -> 50.dp; "l" -> 66.dp; "xl" -> 74.dp; else -> 58.dp }

private fun iconDp(cfg: BarConfig): Dp = when (cfg.iconSize) { "s" -> 20.dp; "l" -> 27.dp; else -> 23.dp }

// ---------------------------------------------------------------------------------------------
// Colours
// ---------------------------------------------------------------------------------------------

class BarPaint(
    val fill: Brush,
    val border: BorderStroke?,
    val content: Color,
    val selected: Color,
    val indicator: Color,
    val glow: Color?,
    val darkBar: Boolean
)

@Composable
fun barPaint(color: String): BarPaint {
    val look = LocalLook.current
    val cs = MaterialTheme.colorScheme
    val softEdge = BorderStroke(1.dp, if (look.dark) Color.White.copy(alpha = 0.14f) else Color.White)
    return when (color) {
        "lagoon", "lilac", "orchid", "twilight" -> {
            val bg = when (color) {
                "lagoon" -> listOf(Color(0xFFD1F8F2),Color.White,Color(0xFFFFE8D5))
                "lilac" -> listOf(Color(0xFFE6DDFF),Color(0xFFFFEFF7),Color(0xFFDBF6FF))
                "orchid" -> listOf(Color(0xFF301C50),Color(0xFF642359),Color(0xFF36214F))
                else -> listOf(Color(0xFF092238),Color(0xFF163960),Color(0xFF103F49))
            }
            val night = color == "orchid" || color == "twilight"
            BarPaint(Brush.horizontalGradient(bg), null, if (night) Color(0xFFE2E8FF) else Color(0xFF425066),
                if (night) Color.White else Color(0xFF18385B), Color.White.copy(alpha=if (night) .2f else .74f), null, night)
        }
        "theme" -> BarPaint(SolidColor(look.solid), BorderStroke(1.dp, cs.outline.copy(alpha = 0.16f)), cs.onSurfaceVariant, look.accent, look.accent.copy(alpha = 0.16f), null, look.dark)
        "white" -> BarPaint(SolidColor(Color.White), BorderStroke(1.dp, Color.Black.copy(alpha = 0.06f)), Color(0xFF5B6475), look.accent, look.accent.copy(alpha = 0.14f), null, false)
        "tinted" -> BarPaint(
            SolidColor(if (look.dark) mix(look.solid, look.accent, 0.22f) else mix(Color.White, look.accent, 0.12f)),
            BorderStroke(1.dp, look.accent.copy(alpha = 0.25f)), if (look.dark) Color(0xFFC9D1E3) else Color(0xFF4A5568), look.accent, look.accent.copy(alpha = 0.2f), null, look.dark
        )
        "pastel" -> BarPaint(
            Brush.horizontalGradient(listOf(mix(Color.White, look.cat(Cat.LINKS), 0.22f), mix(Color.White, look.cat(Cat.MEDIA), 0.16f), mix(Color.White, look.cat(Cat.BACKUP), 0.22f))),
            BorderStroke(1.dp, Color.White), Color(0xFF4A5568), look.accent, Color.White.copy(alpha = 0.75f), null, false
        )
        "outline" -> BarPaint(SolidColor(if (look.dark) look.solid else Color.White), BorderStroke(1.5.dp, look.accent), cs.onSurfaceVariant, look.accent, look.accent.copy(alpha = 0.12f), null, look.dark)
        "accent" -> BarPaint(SolidColor(look.accent), null, Color.White.copy(alpha = 0.72f), Color.White, Color.White.copy(alpha = 0.22f), null, true)
        "gradient" -> BarPaint(Brush.horizontalGradient(listOf(look.accent, look.accent2)), null, Color.White.copy(alpha = 0.75f), Color.White, Color.White.copy(alpha = 0.24f), null, true)
        "dark" -> BarPaint(SolidColor(Color(0xFF161B2B)), BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)), Color(0xFFAEB7CB), Color.White, look.accent.copy(alpha = 0.45f), null, true)
        "black" -> BarPaint(SolidColor(Color.Black), BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)), Color(0xFF9AA3B5), look.accent, look.accent.copy(alpha = 0.22f), null, true)
        "frost" -> BarPaint(SolidColor(Color(0xFFEAF1F8)), BorderStroke(1.dp, Color.White), Color(0xFF51627A), look.accent, Color.White, null, false)
        "sunset" -> BarPaint(Brush.horizontalGradient(listOf(Color(0xFFFF8A4C), Color(0xFFE8457C))), null, Color.White.copy(alpha = 0.78f), Color.White, Color.White.copy(alpha = 0.24f), null, true)
        "ocean" -> BarPaint(Brush.horizontalGradient(listOf(Color(0xFF1E6BD6), Color(0xFF14B8C4))), null, Color.White.copy(alpha = 0.78f), Color.White, Color.White.copy(alpha = 0.24f), null, true)
        "forest" -> BarPaint(SolidColor(Color(0xFF173A2C)), BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)), Color(0xFFA9C7B6), Color(0xFF8BE3A8), Color(0xFF8BE3A8).copy(alpha = 0.18f), null, true)
        "candy" -> BarPaint(Brush.horizontalGradient(listOf(Color(0xFFFFE1EE), Color(0xFFE6E0FF))), BorderStroke(1.dp, Color.White), Color(0xFF6B5A7A), Color(0xFFD6336C), Color.White.copy(alpha = 0.8f), null, false)
        "midnight" -> BarPaint(Brush.verticalGradient(listOf(Color(0xFF232B52), Color(0xFF10142A))), BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)), Color(0xFFAAB4D6), Color(0xFFFFC857), Color(0xFFFFC857).copy(alpha = 0.18f), null, true)
        "sand" -> BarPaint(SolidColor(Color(0xFFF3E9D7)), BorderStroke(1.dp, Color(0xFFE4D4B7)), Color(0xFF7A6A50), Color(0xFFB7860B), Color(0xFFB7860B).copy(alpha = 0.16f), null, false)
        "clear" -> BarPaint(SolidColor(if (look.dark) Color.White.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.55f)), BorderStroke(1.dp, Color.White.copy(alpha = if (look.dark) 0.18f else 0.9f)), cs.onSurfaceVariant, look.accent, look.accent.copy(alpha = 0.15f), null, look.dark)
        "neon" -> BarPaint(
            SolidColor(Color(0xF20B1020)), BorderStroke(1.5.dp, Brush.horizontalGradient(listOf(look.accent, look.accent2, look.accent))),
            Color(0xFFB9C3D9), look.accent, look.accent.copy(alpha = 0.18f), look.accent, true
        )
        else -> BarPaint(
            SolidColor(if (look.dark) look.solid.copy(alpha = 0.95f) else Color.White.copy(alpha = 0.95f)), softEdge,
            cs.onSurfaceVariant, look.accent, look.accent.copy(alpha = 0.15f), null, look.dark
        )
    }
}

private fun tabColor(key: String, look: ThemeSpec): Color = when (key) {
    "home" -> look.accent
    "vault" -> look.cat(Cat.LINKS)
    "files" -> look.cat(Cat.DOCS)
    "apps" -> look.cat(Cat.APPS)
    "tools" -> look.accent2
    "office" -> look.cat(Cat.SHEETS)
    "media" -> look.cat(Cat.MEDIA)
    "bins" -> Color(0xFFF2A60D)
    "souls" -> Color(0xFFE8A317)
    "tags" -> Color(0xFF8259DC)
    "backup" -> look.cat(Cat.BACKUP)
    else -> Color(0xFF64748B)
}

@Composable
fun TabGlyph(key: String, icon: ImageVector, desc: String?, tint: Color, modifier: Modifier) {
    Icon(icon, desc, tint = tint, modifier = modifier)
}

fun tabIcon(key: String, set: String, fallback: ImageVector): ImageVector = alternateIcon(key,set) ?: when (set) {
    "outlined" -> outlinedTabIcon(key)
    "filled" -> filledTabIcon(key)
    "sharp" -> sharpTabIcon(key)
    "twotone" -> twotoneTabIcon(key)
    else -> roundedTabIcon(key)
} ?: fallback

// ---------------------------------------------------------------------------------------------
// Shapes with a notch or a hill for the basket
// ---------------------------------------------------------------------------------------------

private class NotchShape(private val radius: Dp, private val corner: Dp) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val r = with(density) { radius.toPx() }
        val c = with(density) { corner.toPx() }
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val d = r * 0.92f
        val s = r * 0.42f
        val p = Path().apply {
            moveTo(c, 0f)
            lineTo(cx - r - s, 0f)
            cubicTo(cx - r * 0.55f, 0f, cx - r * 0.85f, d, cx, d)
            cubicTo(cx + r * 0.85f, d, cx + r * 0.55f, 0f, cx + r + s, 0f)
            lineTo(w - c, 0f)
            cubicTo(w - c * 0.45f, 0f, w, c * 0.45f, w, c)
            lineTo(w, h)
            lineTo(0f, h)
            lineTo(0f, c)
            cubicTo(0f, c * 0.45f, c * 0.45f, 0f, c, 0f)
            close()
        }
        return Outline.Generic(p)
    }
}

private class HillShape(private val radius: Dp, private val rise: Dp, private val corner: Dp) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val r = with(density) { radius.toPx() }
        val b = with(density) { rise.toPx() }
        val c = with(density) { corner.toPx() }
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val s = r * 0.5f
        val p = Path().apply {
            moveTo(c, b)
            lineTo(cx - r - s, b)
            cubicTo(cx - r * 0.5f, b, cx - r * 0.7f, 0f, cx, 0f)
            cubicTo(cx + r * 0.7f, 0f, cx + r * 0.5f, b, cx + r + s, b)
            lineTo(w - c, b)
            cubicTo(w - c * 0.45f, b, w, b + c * 0.45f, w, b + c)
            lineTo(w, h)
            lineTo(0f, h)
            lineTo(0f, b + c)
            cubicTo(0f, b + c * 0.45f, c * 0.45f, b, c, b)
            close()
        }
        return Outline.Generic(p)
    }
}

private fun Modifier.barSurface(shape: Shape, paint: BarPaint, elevation: Dp = 10.dp): Modifier =
    this.softShadow(shape, if (paint.glow != null) elevation + 6.dp else elevation, paint.glow ?: Color.Black, if (paint.glow != null) 0.32f else 0.12f)
        .background(paint.fill, shape)
        .then(if (paint.border != null) Modifier.border(paint.border, shape) else Modifier)

// ---------------------------------------------------------------------------------------------
// The bar
// ---------------------------------------------------------------------------------------------

/**
 * The LinkBin bottom bar. Tabs are split evenly left and right of the basket, which sits in the
 * centre, lined up with the tab icons.
 */
@Composable
fun LinkBinBottomBar(
    cfg: BarConfig,
    tabs: List<BarTab>,
    selected: String,
    bottomInset: Dp,
    onSelect: (String) -> Unit,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier
) {
    val look = LocalLook.current
    val paint = barPaint(cfg.color)
    val leftCount = (tabs.size + 1) / 2
    val left = tabs.take(leftCount)
    val right = tabs.drop(leftCount)
    val h = barHeight(cfg)
    val bw = basketWidth(cfg.size)
    val basket: @Composable () -> Unit = { BasketView(cfg.basket, bw, paint, onAdd) }

    when (cfg.shape) {
        "split" -> Row(
            modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = bottomInset + 10.dp).height(h),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.weight(1f).fillMaxHeight().barSurface(RoundedCornerShape(26.dp), paint)) {
                Row(Modifier.fillMaxSize().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    left.forEach { TabItem(it, it.key == selected, cfg, paint, tabWeight(cfg, it.key == selected)) { onSelect(it.key) } }
                }
            }
            Box(Modifier.padding(horizontal = 6.dp).offset(y = -raisedLift(cfg)), contentAlignment = Alignment.Center) { basket() }
            Box(Modifier.weight(1f).fillMaxHeight().barSurface(RoundedCornerShape(26.dp), paint)) {
                Row(Modifier.fillMaxSize().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    right.forEach { TabItem(it, it.key == selected, cfg, paint, tabWeight(cfg, it.key == selected)) { onSelect(it.key) } }
                }
            }
        }
        "segmented" -> Row(
            modifier.fillMaxWidth().padding(start = 10.dp, end = 10.dp, bottom = bottomInset + 10.dp).height(h),
            verticalAlignment = Alignment.CenterVertically
        ) {
            left.forEach { t ->
                Box(Modifier.weight(1f).fillMaxHeight().padding(horizontal = 2.dp).barSurface(RoundedCornerShape(18.dp), paint, 6.dp)) {
                    TabItem(t, t.key == selected, cfg, paint, Modifier.fillMaxSize()) { onSelect(t.key) }
                }
            }
            Box(Modifier.padding(horizontal = 5.dp).offset(y = -raisedLift(cfg)), contentAlignment = Alignment.Center) { basket() }
            right.forEach { t ->
                Box(Modifier.weight(1f).fillMaxHeight().padding(horizontal = 2.dp).barSurface(RoundedCornerShape(18.dp), paint, 6.dp)) {
                    TabItem(t, t.key == selected, cfg, paint, Modifier.fillMaxSize()) { onSelect(t.key) }
                }
            }
        }
        "docked" -> Box(modifier.fillMaxWidth().barSurface(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp), paint, 14.dp)) {
            BarRow(Modifier.padding(bottom = bottomInset).height(h + 4.dp), left, right, selected, cfg, paint, onSelect, basket)
        }
        "sheet" -> Box(modifier.fillMaxWidth().barSurface(RoundedCornerShape(topStart = 36.dp, topEnd = 36.dp), paint, 14.dp)) {
            Column {
                Box(Modifier.align(Alignment.CenterHorizontally).padding(top = 7.dp).size(38.dp, 4.dp).clip(CircleShape).background(paint.content.copy(alpha = 0.35f)))
                BarRow(Modifier.padding(bottom = bottomInset).height(h), left, right, selected, cfg, paint, onSelect, basket)
            }
        }
        "tray" -> Box(modifier.fillMaxWidth().padding(horizontal = 10.dp).barSurface(RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp), paint, 12.dp)) {
            BarRow(Modifier.padding(bottom = bottomInset).height(h + 2.dp), left, right, selected, cfg, paint, onSelect, basket)
        }
        "dockline" -> Box(modifier.fillMaxWidth().barSurface(RectangleShape, paint, 6.dp)) {
            Box(Modifier.fillMaxWidth().height(3.dp).background(Brush.horizontalGradient(listOf(look.accent, look.accent2))))
            BarRow(Modifier.padding(top = 3.dp, bottom = bottomInset).height(h + 4.dp), left, right, selected, cfg, paint, onSelect, basket)
        }
        "classic" -> Box(modifier.fillMaxWidth().barSurface(RectangleShape, paint, 6.dp)) {
            BarRow(Modifier.padding(bottom = bottomInset).height(h + 6.dp), left, right, selected, cfg, paint, onSelect, basket)
        }
        "notch" -> Box(modifier.fillMaxWidth().height(h + bottomInset + barRise(cfg))) {
            Box(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(h + bottomInset)
                    .barSurface(NotchShape(bw / 2 + 9.dp, 26.dp), paint, 14.dp)
            )
            BarRow(
                Modifier.align(Alignment.BottomCenter).padding(bottom = bottomInset).height(h),
                left, right, selected, cfg, paint, onSelect, basket, basketLift = h / 2 - 2.dp, gap = bw / 2 + 14.dp
            )
        }
        "curve" -> Box(modifier.fillMaxWidth().height(h + bottomInset + barRise(cfg))) {
            Box(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(h + bottomInset + barRise(cfg))
                    .barSurface(HillShape(bw / 2 + 10.dp, barRise(cfg), 26.dp), paint, 14.dp)
            )
            BarRow(
                Modifier.align(Alignment.BottomCenter).padding(bottom = bottomInset).height(h),
                left, right, selected, cfg, paint, onSelect, basket, basketLift = barRise(cfg) * 0.6f
            )
        }
        "minimal" -> {
            val fade = look.bg.last()
            Box(
                modifier.fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(fade.copy(alpha = 0f), fade.copy(alpha = 0.92f), fade)))
                    .padding(top = 10.dp, bottom = bottomInset + 4.dp)
            ) {
                BarRow(Modifier.height(h), left, right, selected, cfg, paint, onSelect, basket)
            }
        }
        else -> {
            val (shape, side, maxW, bh) = when (cfg.shape) {
                "island" -> BarFrame(RoundedCornerShape(30.dp), 30.dp, 420.dp, h)
                "capsule" -> BarFrame(RoundedCornerShape(50), 18.dp, 560.dp, h - 2.dp)
                "squircle" -> BarFrame(RoundedCornerShape(18.dp), 16.dp, 560.dp, h)
                "wide" -> BarFrame(RoundedCornerShape(24.dp), 6.dp, 900.dp, h)
                "compact" -> BarFrame(RoundedCornerShape(26.dp), 24.dp, 360.dp, h - 4.dp)
                "sharp" -> BarFrame(RoundedCornerShape(8.dp), 14.dp, 560.dp, h)
                "bubbleisland" -> BarFrame(RoundedCornerShape(50), 40.dp, 400.dp, h)
                else -> BarFrame(RoundedCornerShape(32.dp), 16.dp, 560.dp, h)
            }
            Box(modifier.fillMaxWidth().padding(bottom = bottomInset + 12.dp), contentAlignment = Alignment.BottomCenter) {
                Box(Modifier.widthIn(max = maxW).fillMaxWidth().padding(horizontal = side).height(bh).barSurface(shape, paint)) {
                    BarRow(Modifier.fillMaxSize(), left, right, selected, cfg, paint, onSelect, basket)
                }
            }
        }
    }
}

private data class BarFrame(val shape: Shape, val side: Dp, val maxWidth: Dp, val height: Dp)

private fun raisedLift(cfg: BarConfig): Dp = if (cfg.basket == "raised") 10.dp else 0.dp

private fun androidx.compose.foundation.layout.RowScope.tabWeight(cfg: BarConfig, selected: Boolean): Modifier =
    Modifier.weight(if (cfg.pill in setOf("bubble","chip") && selected) 1.85f else 1f)

@Composable
private fun BarRow(
    modifier: Modifier, left: List<BarTab>, right: List<BarTab>, selected: String, cfg: BarConfig, paint: BarPaint,
    onSelect: (String) -> Unit, basket: @Composable () -> Unit, basketLift: Dp = 0.dp, gap: Dp = 0.dp
) {
    Row(modifier.fillMaxWidth().padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        left.forEach { TabItem(it, it.key == selected, cfg, paint, tabWeight(cfg, it.key == selected)) { onSelect(it.key) } }
        Box(
            Modifier.padding(horizontal = 4.dp).then(if (gap > 0.dp) Modifier.width(gap * 2) else Modifier)
                .offset(y = -(basketLift + raisedLift(cfg))),
            contentAlignment = Alignment.Center
        ) { basket() }
        right.forEach { TabItem(it, it.key == selected, cfg, paint, tabWeight(cfg, it.key == selected)) { onSelect(it.key) } }
    }
}

// ---------------------------------------------------------------------------------------------
// Tabs
// ---------------------------------------------------------------------------------------------

@Composable
private fun TabItem(tab: BarTab, selected: Boolean, cfg: BarConfig, paint: BarPaint, modifier: Modifier, onClick: () -> Unit) {
    val look = LocalLook.current
    val own = if (cfg.frame == "colorful" || cfg.frame == "gradient") tabColor(tab.key, look) else null
    val selColor = own ?: paint.selected
    val icon = tabIcon(tab.key, if(com.blacklabs.datashelf.ui.common.LocalPack.current>=0) "rounded" else cfg.icons, tab.icon)
    val showLabel = when (cfg.labels) { "none" -> false; "selected" -> selected; else -> true }
    val filled = selected && cfg.pill in setOf("square", "blob", "gradient")
    val onFill = cfg.frame == "gradient" || filled
    val scale by animateFloatAsState(
        when {
            selected && cfg.pill == "scale" -> 1.3f
            selected && cfg.pill in setOf("lift", "glow", "ring", "tint", "dot", "glowline", "double", "cornerdot") -> 1.14f
            else -> 1f
        }, spring(dampingRatio = 0.55f, stiffness = 420f), label = "tabScale"
    )
    val lift by animateDpAsState(if (selected && cfg.pill == "lift") (-4).dp else 0.dp, tween(220), label = "tabLift")
    val iconTint by animateColorAsState(
        when {
            onFill -> Color.White
            selected && cfg.pill == "bubble" -> Color.White
            selected -> selColor
            own != null -> own.copy(alpha = 0.85f)
            else -> paint.content
        }, tween(240), label = "tabTint"
    )
    val labelTint by animateColorAsState(if (selected) selColor else paint.content, tween(240), label = "labelTint")

    Box(modifier.fillMaxHeight().clip(RoundedCornerShape(20.dp)).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        if (selected) {
            val panel: Shape? = when (cfg.pill) {
                "leaf" -> RoundedCornerShape(50,12,50,12)
                "ticket" -> androidx.compose.foundation.shape.CutCornerShape(9.dp)
                "orbit" -> RoundedCornerShape(50)
                "ribbon" -> RoundedCornerShape(4,35,4,35)
                "frosted" -> RoundedCornerShape(14.dp)
                "duet" -> RoundedCornerShape(35,4,35,4)
                "lozenge" -> androidx.compose.foundation.shape.CutCornerShape(32)
                "bookmark" -> RoundedCornerShape(5,5,45,45)
                else -> null
            }
            if (panel != null) {
                val soft = selColor.copy(alpha = .18f)
                val wash = when (cfg.pill) {
                    "duet","ribbon" -> Brush.linearGradient(listOf(soft,look.accent2.copy(alpha=.22f)))
                    "frosted","bookmark" -> Brush.verticalGradient(listOf(soft,Color.Transparent))
                    else -> SolidColor(soft)
                }
                Box(Modifier.fillMaxSize().padding(2.dp).background(wash,panel)
                    .then(if (cfg.pill in setOf("ticket","orbit","frosted")) Modifier.border(1.dp,selColor,panel) else Modifier))
            }
        }
        if (cfg.pill == "chip" && selected) {
            Row(
                Modifier.offset(y = cfg.shift.dp).clip(RoundedCornerShape(16.dp)).background(selColor).padding(horizontal = 3.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TabGlyph(tab.key, icon, tab.label, Color.White, Modifier.size(iconDp(cfg) - 3.dp))
                Text(tab.label, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, modifier = Modifier.padding(start = cfg.gap.dp))
            }
        } else if (cfg.pill == "bubble") {
            Row(
                Modifier.offset(y = cfg.shift.dp).clip(RoundedCornerShape(20.dp))
                    .background(if (selected) Brush.horizontalGradient(listOf(look.accent, look.accent2)) else SolidColor(Color.Transparent))
                    .padding(horizontal = 3.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TabGlyph(tab.key, icon, tab.label, if (selected) Color.White else iconTint, Modifier.size(22.dp))
                AnimatedVisibility(selected, enter = fadeIn() + expandHorizontally(), exit = fadeOut() + shrinkHorizontally()) {
                    Text(tab.label, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, modifier = Modifier.padding(start = cfg.gap.dp))
                }
            }
        } else {
            if (selected && cfg.pill == "capsule") {
                Box(Modifier.fillMaxSize().padding(horizontal = 2.dp, vertical = 5.dp).clip(RoundedCornerShape(18.dp)).background(paint.indicator))
            }
            if (selected && cfg.pill == "topline") {
                Box(Modifier.align(Alignment.TopCenter).padding(top = 3.dp).size(24.dp, 3.dp).clip(CircleShape).background(selColor))
            }
            if (selected && cfg.pill == "frame") {
                Box(Modifier.fillMaxSize().padding(horizontal = 3.dp, vertical = 6.dp).border(1.5.dp, selColor, RoundedCornerShape(16.dp)))
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.offset(y = lift + cfg.shift.dp)) {
                Box(Modifier.height(iconDp(cfg) + 12.dp), contentAlignment = Alignment.Center) {
                    IconSlot(tab.key, icon, tab.label, selected, cfg, paint, selColor, own, iconTint, scale)
                }
                if (showLabel) {
                    Text(tab.label, color = labelTint, fontSize = 10.sp, lineHeight = 12.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1, modifier = Modifier.padding(top = cfg.gap.dp))
                }
            }
            Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 2.dp)) {
                when {
                    selected && (cfg.pill == "dot" || cfg.pill == "lift") -> Box(Modifier.padding(top = 3.dp).size(5.dp).clip(CircleShape).background(selColor))
                    selected && cfg.pill == "underline" -> Box(Modifier.padding(top = 3.dp).size(18.dp, 3.dp).clip(CircleShape).background(selColor))
                    selected && cfg.pill == "double" -> Row(Modifier.padding(top = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(4.dp).clip(CircleShape).background(selColor))
                        Box(Modifier.padding(start = 3.dp).size(14.dp, 3.dp).clip(CircleShape).background(selColor))
                    }
                    selected && cfg.pill == "glowline" -> Box(
                        Modifier.padding(top = 3.dp).size(26.dp, 3.dp).softShadow(CircleShape, 5.dp, selColor, 0.5f).clip(CircleShape)
                            .background(Brush.horizontalGradient(listOf(selColor.copy(alpha = 0.3f), selColor, selColor.copy(alpha = 0.3f))))
                    )
                }
            }
        }
    }
}

@Composable
private fun IconSlot(
    key: String, icon: ImageVector, desc: String, selected: Boolean, cfg: BarConfig, paint: BarPaint,
    selColor: Color, own: Color?, tint: Color, scale: Float
) {
    val look = LocalLook.current
    if (cfg.frame in setOf("cut","drop","tile","sun","ink","mint","prism","orbit")) {
        val shape: Shape = when(cfg.frame) {
            "cut" -> androidx.compose.foundation.shape.CutCornerShape(7.dp)
            "drop" -> RoundedCornerShape(50,10,50,50)
            "tile" -> RoundedCornerShape(5.dp)
            "prism" -> RoundedCornerShape(12,45,12,45)
            else -> CircleShape
        }
        val tone = tabColor(key,look)
        val dark = if (tone.luminance() > .25f) mix(tone,Color.Black,.38f) else tone
        val fill = when(cfg.frame) {
            "sun" -> Brush.verticalGradient(listOf(Color(0xFFE86B13), Color(0xFFAE105E)))
            "ink" -> SolidColor(Color(0xFF172842))
            "mint" -> SolidColor(Color(0xFFC9F7E7))
            "prism" -> Brush.linearGradient(listOf(Color(0xFF4424B8),Color(0xFFB31671)))
            "orbit" -> SolidColor(Color.Transparent)
            "drop" -> Brush.verticalGradient(listOf(dark, mix(dark,Color.Black,.32f)))
            else -> SolidColor(dark)
        }
        val ink = when(cfg.frame) {
            "mint" -> Color(0xFF065746)
            "orbit" -> if (paint.darkBar) Color.White else dark
            else -> Color.White
        }
        Box(Modifier.size(iconDp(cfg)+10.dp).background(fill,shape)
            .then(if (cfg.frame=="orbit") Modifier.border(1.dp,ink,shape).padding(3.dp).border(1.dp,ink,shape)
                  else if (selected) Modifier.border(2.dp,ink.copy(alpha=.62f),shape) else Modifier),
            contentAlignment=Alignment.Center) {
            TabGlyph(key, icon, desc, ink, Modifier.size(iconDp(cfg)-3.dp))
        }
        return
    }
    if (cfg.frame in setOf("jewel","soda","halo","petal")) {
        val base = when(key) {
            "home" -> Color(0xFF087B71)
            "vault" -> Color(0xFF315EDA)
            "souls" -> look.accent
            "files" -> Color(0xFFD35C12)
            "tools" -> Color(0xFF7741CF)
            "settings" -> Color(0xFFCF3566)
            else -> listOf(Color(0xFF4961CF), Color(0xFFAF377F), Color(0xFF00877D),Color(0xFFB95D14))[(key.hashCode() and 0x7fffffff)%4]
        }
        val tone = if (base.luminance() > .36f) mix(base,Color.Black,.32f) else base
        val shape = when(cfg.frame) {
            "halo" -> CircleShape
            "petal" -> RoundedCornerShape(50, 50, 12, 50)
            else -> RoundedCornerShape(31)
        }
        val solid = cfg.frame == "jewel" || cfg.frame == "petal"
        val ink = if (solid) Color.White else if (paint.darkBar) mix(tone,Color.White,.64f) else tone
        val fill = if (solid) Brush.linearGradient(listOf(mix(tone,Color.White,.24f),tone,mix(tone,Color.Black,.12f)))
            else SolidColor(if (paint.darkBar) mix(tone, Color.Black,.58f) else mix(tone,Color.White,.84f))
        Box(Modifier.size(iconDp(cfg) + (if (selected) 12.dp else 8.dp)).clip(shape).background(fill)
            .then(if (selected || cfg.frame == "halo") Modifier.border(if (selected) 2.dp else 1.dp,
                if (solid) Color.White.copy(alpha=.7f) else ink,shape) else Modifier),contentAlignment = Alignment.Center) {
            TabGlyph(key, icon, desc, ink, Modifier.size(iconDp(cfg) - 2.dp))
        }
        return
    }
    val framed = cfg.frame in setOf("circle", "squircle", "gradient", "ring", "chips")
    val wide = !framed && cfg.pill in setOf("pill", "gradient", "outline", "shadow", "softsquare")
    val shape: Shape = when {
        cfg.frame == "squircle" || cfg.frame == "chips" || cfg.pill == "square" -> RoundedCornerShape(11.dp)
        cfg.pill == "softsquare" -> RoundedCornerShape(12.dp)
        framed || cfg.pill in setOf("blob", "ring", "glow") -> CircleShape
        else -> RoundedCornerShape(16.dp)
    }
    val fill: Brush? = when {
        selected && cfg.pill == "pill" -> SolidColor(paint.indicator)
        selected && cfg.pill == "gradient" -> Brush.horizontalGradient(listOf(look.accent, look.accent2))
        selected && (cfg.pill == "square" || cfg.pill == "blob") -> SolidColor(selColor)
        selected && cfg.pill == "shadow" -> SolidColor(if (paint.darkBar) Color.White.copy(alpha = 0.18f) else Color.White)
        selected && cfg.pill == "softsquare" -> SolidColor(selColor.copy(alpha = 0.16f))
        cfg.frame == "gradient" -> Brush.linearGradient(listOf(mix(own ?: selColor, Color.White, 0.2f), own ?: selColor))
        cfg.frame == "chips" -> SolidColor(if (paint.darkBar) Color.White.copy(alpha = if (selected) 0.22f else 0.10f) else Color.White)
        cfg.frame == "ring" -> null
        framed -> SolidColor(paint.content.copy(alpha = if (selected) 0.18f else 0.10f))
        else -> null
    }
    val box = iconDp(cfg) + 13.dp
    val w = if (wide) box + 18.dp else box
    val h = if (wide) box - 4.dp else box
    Box(
        Modifier.size(w, h)
            .then(if ((selected && cfg.pill == "shadow") || (cfg.frame == "chips" && !paint.darkBar)) Modifier.softShadow(shape, 5.dp) else Modifier)
            .then(
                if (selected && cfg.pill == "glow") Modifier.drawBehind {
                    drawCircle(Brush.radialGradient(listOf(selColor.copy(alpha = 0.42f), Color.Transparent), center, size.minDimension), size.minDimension, center)
                } else Modifier
            )
            .clip(shape)
            .then(if (fill != null) Modifier.background(fill) else Modifier)
            .then(
                when {
                    selected && cfg.pill == "outline" -> Modifier.border(1.5.dp, selColor, shape)
                    selected && cfg.pill == "ring" -> Modifier.border(2.dp, selColor, shape)
                    cfg.frame == "ring" -> Modifier.border(1.5.dp, if (selected) selColor else paint.content.copy(alpha = 0.45f), shape)
                    else -> Modifier
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        TabGlyph(key, icon, desc, tint, Modifier.size(if (framed) iconDp(cfg) - 2.dp else iconDp(cfg)).graphicsLayer { scaleX = scale; scaleY = scale })
        if (selected && cfg.pill == "cornerdot") Box(Modifier.align(Alignment.TopEnd).padding(2.dp).size(7.dp).clip(CircleShape).background(selColor))
    }
}

// ---------------------------------------------------------------------------------------------
// Baskets
// ---------------------------------------------------------------------------------------------

private val orangeGrad = Brush.verticalGradient(listOf(Color(0xFFFF9A4D), Color(0xFFE8561A)))

/**
 * The centre "add" button. Its size is the basket body only, so it lines up with the tab icons;
 * the plus badge may stick out above it.
 */
@Composable
fun BasketView(kind: String, width: Dp, paint: BarPaint, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val look = LocalLook.current
    val press = remember { MutableInteractionSource() }
    val pressed by press.collectIsPressedAsState()
    val s by animateFloatAsState(if (pressed) 0.86f else 1f, spring(dampingRatio = 0.45f, stiffness = 520f), label = "basket")
    val bh = width * (248f / 378f)
    val badge = width * 0.40f
    val disc = width * 0.84f
    // the coloured basket on light bars, a light-wired basket on dark bars, and a line version for tinting
    val colored = painterResource(if (paint.darkBar) R.drawable.basket_light else R.drawable.basket_empty)
    // white wires + white label with orange "LinkBin": stays readable on any coloured button
    val white = painterResource(R.drawable.basket_white)
    val tap = Modifier.graphicsLayer { scaleX = s; scaleY = s }.clickable(interactionSource = press, indication = null, onClick = onClick)

    when (kind) {
        "logo" -> Image(painterResource(R.drawable.basket_plus), "Add to LinkBin", modifier.size(width).then(tap))
        "linked" -> Image(painterResource(R.drawable.basket_add), "Add to LinkBin", modifier.size(width).then(tap))
        "label", "plain", "corner", "tilted", "glow", "mono", "light", "line", "bottomplus" -> Box(modifier.size(width, bh).then(tap)) {
            if (kind == "glow") {
                Box(Modifier.align(Alignment.Center).size(width * 1.25f).drawBehind {
                    drawCircle(Brush.radialGradient(listOf(look.accent.copy(alpha = 0.45f), Color.Transparent), center, size.minDimension / 2f), size.minDimension / 2f, center)
                })
            }
            when (kind) {
                "mono" -> Image(colored, "Add to LinkBin", Modifier.fillMaxSize())
                "line" -> Image(if (paint.darkBar) white else colored, "Add to LinkBin", Modifier.fillMaxSize())
                "light" -> Image(painterResource(R.drawable.basket_light), "Add to LinkBin", Modifier.fillMaxSize())
                else -> Image(colored, "Add to LinkBin", Modifier.fillMaxSize().then(if (kind == "tilted") Modifier.rotate(-9f) else Modifier))
            }
            when (kind) {
                "glow", "tilted", "mono", "light", "line" -> PlusBadge(badge, Modifier.align(Alignment.TopCenter).offset(y = -badge * 0.55f))
                "label" -> PlusBadge(badge * 0.9f, Modifier.align(Alignment.BottomCenter).offset(y = -bh * 0.12f))
                "corner" -> PlusBadge(badge * 0.74f, Modifier.align(Alignment.TopEnd).offset(x = badge * 0.25f, y = -badge * 0.3f))
                "bottomplus" -> PlusBadge(badge * 0.8f, Modifier.align(Alignment.BottomCenter).offset(y = badge * 0.45f))
            }
        }
        "plus" -> Box(
            modifier.size(disc).then(tap).softShadow(CircleShape, 6.dp, Color(0xFFE8561A), 0.25f).clip(CircleShape).background(orangeGrad),
            contentAlignment = Alignment.Center
        ) { Icon(Icons.Rounded.Add, "Add to LinkBin", tint = Color.White, modifier = Modifier.size(disc * 0.62f)) }
        "pillbtn" -> Row(
            modifier.height(disc * 0.78f).then(tap).softShadow(RoundedCornerShape(50), 6.dp, look.accent, 0.25f).clip(RoundedCornerShape(50))
                .background(Brush.horizontalGradient(listOf(look.accent, look.accent2))).padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(white, null, Modifier.size(disc * 0.5f, disc * 0.5f * 248f / 378f))
            Icon(Icons.Rounded.Add, "Add to LinkBin", tint = Color.White, modifier = Modifier.size(disc * 0.34f))
        }
        "outline" -> Box(
            modifier.size(disc).then(tap).drawBehind {
                drawCircle(
                    paint.selected, size.minDimension / 2f - 2.dp.toPx(), center,
                    style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(9f, 7f)))
                )
            },
            contentAlignment = Alignment.Center
        ) {
            Image(colored, "Add to LinkBin", Modifier.size(disc * 0.72f, disc * 0.72f * 248f / 378f))
            PlusBadge(badge * 0.7f, Modifier.align(Alignment.TopEnd))
        }
        "mini" -> Box(modifier.size(disc * 0.92f).then(tap).clip(CircleShape).background(paint.indicator), contentAlignment = Alignment.Center) {
            Image(colored, "Add to LinkBin", Modifier.size(disc * 0.62f, disc * 0.62f * 248f / 378f))
            PlusBadge(badge * 0.55f, Modifier.align(Alignment.TopEnd).offset(x = (-2).dp, y = 2.dp))
        }
        "halo" -> Box(modifier.size(disc * 1.05f).then(tap), contentAlignment = Alignment.Center) {
            Box(Modifier.matchParentSize().border(2.dp, Brush.sweepGradient(listOf(look.accent, look.accent2, look.accent)), CircleShape))
            Box(Modifier.size(disc * 0.86f).clip(CircleShape).background(look.accent.copy(alpha = 0.14f)))
            Image(colored, "Add to LinkBin", Modifier.size(disc * 0.66f, disc * 0.66f * 248f / 378f))
            PlusBadge(badge * 0.6f, Modifier.align(Alignment.TopEnd))
        }
        "sticker" -> Box(
            modifier.size(disc * 1.1f, disc * 0.9f).then(tap).rotate(-6f).softShadow(RoundedCornerShape(16.dp), 6.dp)
                .clip(RoundedCornerShape(16.dp)).background(Color.White).border(2.dp, look.accent.copy(alpha = 0.5f), RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center
        ) {
            Image(painterResource(R.drawable.basket_empty), "Add to LinkBin", Modifier.size(disc * 0.8f, disc * 0.8f * 248f / 378f))
            PlusBadge(badge * 0.55f, Modifier.align(Alignment.TopEnd).padding(3.dp))
        }
        "duo" -> Box(
            modifier.size(disc).then(tap).clip(RoundedCornerShape(width * 0.26f))
                .background(Brush.linearGradient(listOf(look.accent.copy(alpha = 0.30f), look.accent2.copy(alpha = 0.30f)))),
            contentAlignment = Alignment.Center
        ) {
            Image(colored, "Add to LinkBin", Modifier.size(disc * 0.72f, disc * 0.72f * 248f / 378f))
            PlusBadge(badge * 0.55f, Modifier.align(Alignment.TopEnd).padding(2.dp))
        }
        "shadowbox" -> Box(
            modifier.size(disc).then(tap).softShadow(RoundedCornerShape(width * 0.24f), 8.dp).clip(RoundedCornerShape(width * 0.24f))
                .background(if (paint.darkBar) Color(0xFF262D44) else Color.White),
            contentAlignment = Alignment.Center
        ) {
            Image(colored, "Add to LinkBin", Modifier.size(disc * 0.72f, disc * 0.72f * 248f / 378f))
            PlusBadge(badge * 0.55f, Modifier.align(Alignment.TopEnd).padding(2.dp))
        }
        else -> {
            // disc styles: circle, ring, raised, orange, accent, squircle, neon, glassdisc
            val shape: Shape = if (kind == "squircle") RoundedCornerShape(width * 0.28f) else CircleShape
            val size = if (kind == "raised") disc * 1.08f else disc
            val darkDisc = paint.darkBar && kind in setOf("circle", "raised", "ring")
            val bg: Brush = when {
                kind == "orange" -> orangeGrad
                kind == "accent" || kind == "squircle" -> Brush.linearGradient(listOf(look.accent, look.accent2))
                kind == "neon" -> SolidColor(Color(0xFF0B1020))
                kind == "glassdisc" -> SolidColor(if (paint.darkBar) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.6f))
                darkDisc -> SolidColor(Color(0xFF262D44))
                else -> SolidColor(Color.White)
            }
            val tinted = kind == "orange" || kind == "accent" || kind == "squircle" || kind == "neon"
            Box(
                modifier.size(size).then(tap)
                    .softShadow(shape, if (kind == "raised") 10.dp else 6.dp, if (kind == "neon") look.accent else Color.Black, if (kind == "neon") 0.45f else 0.16f)
                    .clip(shape).background(bg)
                    .then(
                        when {
                            kind == "ring" -> Modifier.border(2.5.dp, Brush.linearGradient(listOf(look.accent, look.accent2)), shape)
                            kind == "neon" -> Modifier.border(1.5.dp, look.accent, shape)
                            kind == "glassdisc" -> Modifier.border(1.dp, Color.White.copy(alpha = if (paint.darkBar) 0.3f else 0.95f), shape)
                            darkDisc -> Modifier.border(1.dp, look.accent.copy(alpha = 0.6f), shape)
                            kind == "circle" || kind == "raised" -> Modifier.border(1.dp, Color.Black.copy(alpha = 0.06f), shape)
                            else -> Modifier
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (tinted) {
                    // coloured buttons get the white basket; the neon (dark) one gets the light-wire basket
                    Image(if (kind == "neon") painterResource(R.drawable.basket_light) else white, "Add to LinkBin", Modifier.size(size * 0.72f, size * 0.72f * 248f / 378f))
                } else {
                    Image(colored, "Add to LinkBin", Modifier.size(size * 0.7f, size * 0.7f * 248f / 378f))
                }
                Box(
                    Modifier.align(Alignment.TopEnd).padding(top = size * 0.1f, end = size * 0.1f).size(size * 0.26f).clip(CircleShape)
                        .background(if (tinted) Color.White else Color(0xFFE8561A)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Add, null, tint = if (tinted) (if (kind == "neon") look.accent else Color(0xFFE8561A)) else Color.White, modifier = Modifier.size(size * 0.2f))
                }
            }
        }
    }
}

/** Non-interactive copy of a bar for the chooser screens. */
@Composable
fun BarPreview(cfg: BarConfig, tabs: List<BarTab>, modifier: Modifier = Modifier, selected: String? = null) {
    Box(modifier) {
        LinkBinBottomBar(cfg, tabs, selected ?: (tabs.firstOrNull()?.key ?: "home"), 0.dp, {}, {}, Modifier.align(Alignment.BottomCenter))
        // swallow touches so previews don't react
        Box(Modifier.fillMaxSize().clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { })
    }
}

/** Space to leave under screens so their last items clear the bar. */
fun barSpace(cfg: BarConfig): Dp = barHeight(cfg) + barRise(cfg) + when (cfg.shape) {
    "docked", "sheet", "tray", "classic", "notch", "curve", "minimal", "dockline" -> 12.dp
    else -> 24.dp
}
