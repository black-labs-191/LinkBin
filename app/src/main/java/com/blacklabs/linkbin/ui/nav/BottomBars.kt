package com.blacklabs.linkbin.ui.nav

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.shape.CutCornerShape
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
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderSpecial
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material.icons.rounded.Widgets
import com.blacklabs.linkbin.ui.common.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.blacklabs.linkbin.R
import com.blacklabs.linkbin.data.Prefs
import com.blacklabs.linkbin.ui.common.softShadow
import com.blacklabs.linkbin.ui.theme.Cat
import com.blacklabs.linkbin.ui.theme.Studio
import com.blacklabs.linkbin.ui.theme.ornament
import com.blacklabs.linkbin.ui.common.LocalPack
import com.blacklabs.linkbin.ui.theme.LocalLook
import com.blacklabs.linkbin.ui.theme.ThemeSpec
import com.blacklabs.linkbin.ui.theme.mix

/** A destination that can sit in the bottom bar. */
data class BarTab(val key: String, val label: String, val icon: ImageVector)

val AllBarTabs = listOf(
    BarTab("home", "Home", Icons.Rounded.Home),
    BarTab("clone", "AppClone", Icons.Rounded.ContentCopy),
    BarTab("files", "LinkFiles", Icons.Rounded.Folder),
    BarTab("apps", "Apps", Icons.Rounded.Android),
    BarTab("tools", "Tools", Icons.Rounded.Widgets),
    BarTab("office", "Office", Icons.Rounded.Description),
    BarTab("media", "Media", Icons.Rounded.PhotoLibrary),
    BarTab("bins", "Bins", Icons.Rounded.FolderSpecial),
    BarTab("tags", "Tags", Icons.Rounded.Tag),
    BarTab("backup", "Backup", Icons.Rounded.CloudSync),
    BarTab("settings", "Settings", Icons.Rounded.Settings)
)

fun barTabsFrom(csv: String): List<BarTab> {
    // Layouts saved before AppClone existed used "vault" (Links); it now opens AppClone.
    val keys = csv.split(',').map { it.trim() }.filter { it.isNotEmpty() }.map { if (it == "vault") "clone" else it }
    val list = keys.mapNotNull { k -> AllBarTabs.firstOrNull { it.key == k } }.distinctBy { it.key }
    return if (list.size >= 2) list.take(6) else AllBarTabs.filter { it.key in setOf("home", "clone", "files", "apps", "tools", "settings") }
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
    val size: String = "xl",
    val iconSize: String = "m"
) {
    fun encode(): String = listOf(shape, basket, pill, icons, frame, labels, color, size, iconSize).joinToString("|")

    companion object {
        fun decode(s: String): BarConfig? {
            val p = s.trim().split('|')
            if (p.size < 7) return null
            return BarConfig(p[0], p[1], p[2], p[3], p[4], p[5], p[6], p.getOrElse(7) { "m" }, p.getOrElse(8) { "m" })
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
        BarOption("bubbleisland", "Bubble island", "Round island with big margins"),
        BarOption("bevel", "Bevel", "Chamfered corners"),
        BarOption("leaf", "Leaf", "Two rounded corners on opposite sides"),
        BarOption("banner", "Banner", "Sloping ends"),
        BarOption("arch", "Arch", "Domed upper edge"),
        BarOption("keel", "Keel", "Cut lower corners"),
        BarOption("flag", "Pennant", "One round end and one flat end"),
        BarOption("double", "Double rail", "Thin rails above and below the controls"),
        BarOption("porthole", "Portholes", "Each tab in its own capsule"),
        BarOption("diamonds", "Gems", "Each tab in its own cut frame"),
        BarOption("splitleaf", "Wings", "Mirrored rounded panels")
    ) + Studio.silhouettes.mapIndexed { i, name -> BarOption("art$i-${(i+0) % Studio.finishes.size}", name + " · " + Studio.finishes[(i+0) % Studio.finishes.size]) }
    val baskets = listOf(
        BarOption("logo", "Bare basket", "No background"),
        BarOption("bubbleBasket", "Basket in bubble", "Raised panel behind the basket"),
        BarOption("label", "Raised basket"),
        BarOption("plain", "Compact"),
        BarOption("corner", "Right tilt"),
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
        BarOption("plus", "Tangerine"),
        BarOption("light", "Soft light"),
        BarOption("line", "Underlined"),
        BarOption("halo", "Halo"),
        BarOption("sticker", "Sticker"),
        BarOption("glassdisc", "Glass disc"),
        BarOption("duo", "Two-tone tile"),
        BarOption("pillbtn", "Add pill"),
        BarOption("shadowbox", "White box"),
        BarOption("bottomplus", "Low basket")
    ) + Studio.silhouettes.mapIndexed { i, name -> BarOption("art$i-${(i+2) % Studio.finishes.size}", name + " · " + Studio.finishes[(i+2) % Studio.finishes.size]) }
    val pills = listOf(
        BarOption("pill", "Pill"), BarOption("capsule", "Capsule"), BarOption("bubble", "Bubble"),
        BarOption("gradient", "Gradient pill"), BarOption("outline", "Outline pill"), BarOption("shadow", "Raised chip"),
        BarOption("blob", "Circle"), BarOption("square", "Square"), BarOption("ring", "Ring"),
        BarOption("glow", "Glow"), BarOption("dot", "Dot"), BarOption("underline", "Underline"),
        BarOption("topline", "Top line"), BarOption("lift", "Lift"), BarOption("tint", "Colour only"),
        BarOption("frame", "Frame"), BarOption("cornerdot", "Corner dot"), BarOption("glowline", "Glow line"),
        BarOption("chip", "Name chip"), BarOption("scale", "Grow"), BarOption("softsquare", "Soft square"),
        BarOption("double", "Dot + line")
    ) + Studio.silhouettes.mapIndexed { i, name -> BarOption("art$i-${(i+4) % Studio.finishes.size}", name + " · " + Studio.finishes[(i+4) % Studio.finishes.size]) }
    val iconSets = listOf(
        BarOption("rounded", "Rounded"), BarOption("outlined", "Outlined"), BarOption("filled", "Filled"),
        BarOption("sharp", "Sharp"), BarOption("twotone", "Two-tone")
    ) + com.blacklabs.linkbin.ui.common.packNames.mapIndexedNotNull { i, name -> if (i % 5 == 0) BarOption("pack$i", name) else null }
    val frames = listOf(
        BarOption("none", "Plain"), BarOption("colorful", "Colourful"), BarOption("circle", "Soft circles"),
        BarOption("squircle", "Soft squares"), BarOption("gradient", "Colour discs"),
        BarOption("ring", "Rings"), BarOption("chips", "White chips")
    ) + Studio.silhouettes.mapIndexed { i, name -> BarOption("art$i-${(i+6) % Studio.finishes.size}", name + " · " + Studio.finishes[(i+6) % Studio.finishes.size]) }
    val labelModes = listOf(BarOption("all", "All names"), BarOption("selected", "Selected only"), BarOption("none", "No names"))
    val colors = listOf(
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
        while (out.size < 360) {
            val shape = shapeKeys[i % shapeKeys.size]
            val color = colorKeys[(i * 5 + i / shapeKeys.size) % colorKeys.size]
            val c = BarConfig(
                shape = shape, basket = basketKeys[(i * 3 + 1) % basketKeys.size], pill = pillKeys[(i * 7 + 2) % pillKeys.size],
                icons = iconKeys[(i / 2) % iconKeys.size], frame = frameKeys[i % frameKeys.size], labels = labelKeys[(i / 3) % labelKeys.size],
                color = color, size = listOf("s", "m", "m", "l")[i % 4], iconSize = listOf("m", "m", "s", "l")[(i / 4) % 4]
            )
            val name = (colorNames[color] ?: color) + " " + (shapeNames[shape] ?: shapes[i % shapes.size].label) + " " + (i / shapes.size + 1)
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
        (hand + generated()).distinctBy { it.second }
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
        frame = custom("bar.frame", "none"),
        labels = custom("bar.labels", if (navLabels) "all" else "none"),
        color = custom("bar.color", when (navStyle) { "neon" -> "neon"; "outline" -> "outline"; "classic" -> "theme"; else -> "glass" }),
        size = custom("bar.size", basketSize),
        iconSize = custom("bar.iconSize", "m")
    )
}

fun Prefs.saveBar(c: BarConfig) {
    saveCustom("bar.shape", c.shape); saveCustom("bar.basket", c.basket); saveCustom("bar.pill", c.pill)
    saveCustom("bar.icons", c.icons); saveCustom("bar.frame", c.frame); saveCustom("bar.labels", c.labels)
    saveCustom("bar.color", c.color); saveCustom("bar.size", c.size); saveCustom("bar.iconSize", c.iconSize)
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
fun barHeight(cfg: BarConfig): Dp = when (cfg.labels) { "none" -> 58.dp; "selected" -> 62.dp; else -> 66.dp }

/** Extra room above the bar for shapes where the basket rises over the top edge. */
fun barRise(cfg: BarConfig): Dp = when {
    cfg.shape == "notch" || cfg.shape == "curve" -> 22.dp
    cfg.basket == "raised" -> 12.dp
    else -> 0.dp
}

/** Kept for older callers. */
fun barHeight(labels: Boolean): Dp = if (labels) 66.dp else 58.dp

fun basketWidth(size: String): Dp = when (size) { "xs" -> 52.dp; "s" -> 58.dp; "l" -> 76.dp; "xl" -> 86.dp; else -> 68.dp }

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
    "clone" -> look.cat(Cat.APPS)
    "files" -> look.cat(Cat.DOCS)
    "apps" -> look.cat(Cat.APPS)
    "tools" -> look.accent2
    "office" -> look.cat(Cat.SHEETS)
    "media" -> look.cat(Cat.MEDIA)
    "bins" -> Color(0xFFF2A60D)
    "tags" -> Color(0xFF8259DC)
    "backup" -> look.cat(Cat.BACKUP)
    else -> Color(0xFF64748B)
}

fun tabIcon(key: String, set: String, fallback: ImageVector): ImageVector = when (set) {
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
    val bw = basketWidth(cfg.size).coerceAtMost((androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp * .23f).dp)
    val segment = when (cfg.shape) {
        "diamonds" -> CutCornerShape(12.dp)
        "porthole" -> RoundedCornerShape(50)
        else -> RoundedCornerShape(18.dp)
    }
    val basket: @Composable () -> Unit = {
        if (cfg.basket == "bubbleBasket") {
            Box(
                Modifier.size(bw, h).barSurface(segment, paint, 6.dp),
                contentAlignment = Alignment.Center
            ) { BasketView("logo", bw, paint, onAdd) }
        } else BasketView(cfg.basket, bw, paint, onAdd)
    }

    when (cfg.shape) {
        "split", "splitleaf" -> Row(
            modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = bottomInset + 10.dp).height(h),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.weight(1f).fillMaxHeight().barSurface(if (cfg.shape == "splitleaf") RoundedCornerShape(32.dp, 4.dp, 32.dp, 4.dp) else RoundedCornerShape(26.dp), paint)) {
                Row(Modifier.fillMaxSize().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    left.forEach { TabItem(it, it.key == selected, cfg, paint, tabWeight(cfg, it.key == selected)) { onSelect(it.key) } }
                }
            }
            Box(Modifier.padding(horizontal = 6.dp).offset(y = -raisedLift(cfg)), contentAlignment = Alignment.Center) { basket() }
            Box(Modifier.weight(1f).fillMaxHeight().barSurface(if (cfg.shape == "splitleaf") RoundedCornerShape(4.dp, 32.dp, 4.dp, 32.dp) else RoundedCornerShape(26.dp), paint)) {
                Row(Modifier.fillMaxSize().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    right.forEach { TabItem(it, it.key == selected, cfg, paint, tabWeight(cfg, it.key == selected)) { onSelect(it.key) } }
                }
            }
        }
        "segmented", "porthole", "diamonds" -> Row(
            modifier.fillMaxWidth().padding(start = 10.dp, end = 10.dp, bottom = bottomInset + 10.dp).height(h),
            verticalAlignment = Alignment.CenterVertically
        ) {
            left.forEach { t ->
                Box(Modifier.weight(1f).fillMaxHeight().padding(horizontal = 2.dp).barSurface(segment, paint, 6.dp)) {
                    TabItem(t, t.key == selected, cfg, paint, Modifier.fillMaxSize()) { onSelect(t.key) }
                }
            }
            Box(Modifier.padding(horizontal = 5.dp).offset(y = -raisedLift(cfg)), contentAlignment = Alignment.Center) { basket() }
            right.forEach { t ->
                Box(Modifier.weight(1f).fillMaxHeight().padding(horizontal = 2.dp).barSurface(segment, paint, 6.dp)) {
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
            val barArt = Studio.parse(cfg.shape)
            val (shape, side, maxW, bh) = when (cfg.shape) {
                "bevel" -> BarFrame(CutCornerShape(14.dp), 12.dp, 560.dp, h)
                "leaf" -> BarFrame(RoundedCornerShape(32.dp, 4.dp, 32.dp, 4.dp), 12.dp, 560.dp, h)
                "banner" -> BarFrame(CutCornerShape(16.dp, 0.dp, 16.dp, 0.dp), 10.dp, 540.dp, h)
                "arch" -> BarFrame(RoundedCornerShape(38.dp, 38.dp, 6.dp, 6.dp), 16.dp, 560.dp, h)
                "keel" -> BarFrame(CutCornerShape(2.dp, 2.dp, 19.dp, 19.dp), 10.dp, 560.dp, h)
                "flag" -> BarFrame(RoundedCornerShape(3.dp, 32.dp, 32.dp, 3.dp), 16.dp, 560.dp, h)
                "double" -> BarFrame(RoundedCornerShape(10.dp), 10.dp, 580.dp, h)
                "island" -> BarFrame(RoundedCornerShape(30.dp), 30.dp, 420.dp, h)
                "capsule" -> BarFrame(RoundedCornerShape(50), 18.dp, 560.dp, h - 2.dp)
                "squircle" -> BarFrame(RoundedCornerShape(18.dp), 16.dp, 560.dp, h)
                "wide" -> BarFrame(RoundedCornerShape(24.dp), 6.dp, 900.dp, h)
                "compact" -> BarFrame(RoundedCornerShape(26.dp), 24.dp, 360.dp, h - 4.dp)
                "sharp" -> BarFrame(RoundedCornerShape(8.dp), 14.dp, 560.dp, h)
                "bubbleisland" -> BarFrame(RoundedCornerShape(50), 40.dp, 400.dp, h)
                else -> BarFrame(barArt?.shape ?: RoundedCornerShape(32.dp), 16.dp, 560.dp, h)
            }
            Box(modifier.fillMaxWidth().padding(bottom = bottomInset + 12.dp), contentAlignment = Alignment.BottomCenter) {
                Box(Modifier.widthIn(max = maxW).fillMaxWidth().padding(horizontal = side).height(bh).barSurface(shape, paint).ornament(barArt, paint.selected)) {
                    if (cfg.shape == "double") {
                        val rail = Modifier.fillMaxWidth().padding(horizontal = 10.dp).height(2.dp)
                            .background(Brush.horizontalGradient(listOf(look.accent, look.accent2)))
                        Box(rail.align(Alignment.TopCenter))
                        Box(rail.align(Alignment.BottomCenter))
                    }
                    BarRow(Modifier.fillMaxSize(), left, right, selected, cfg, paint, onSelect, basket)
                }
            }
        }
    }
}

private data class BarFrame(val shape: Shape, val side: Dp, val maxWidth: Dp, val height: Dp)

private fun raisedLift(cfg: BarConfig): Dp = if (cfg.basket == "raised") 10.dp else 0.dp

private fun androidx.compose.foundation.layout.RowScope.tabWeight(cfg: BarConfig, selected: Boolean): Modifier =
    Modifier.weight(if (cfg.pill in listOf("bubble", "chip") && selected && cfg.labels != "none") 1.8f else 1f)

@Composable
private fun BarRow(
    modifier: Modifier, left: List<BarTab>, right: List<BarTab>, selected: String, cfg: BarConfig, paint: BarPaint,
    onSelect: (String) -> Unit, basket: @Composable () -> Unit, basketLift: Dp = 0.dp, gap: Dp = 0.dp
) {
    Row(modifier.fillMaxWidth().padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f).fillMaxHeight()) {
            left.forEach { TabItem(it, it.key == selected, cfg, paint, tabWeight(cfg, it.key == selected)) { onSelect(it.key) } }
        }
        Box(
            Modifier.padding(horizontal = 4.dp).then(if (gap > 0.dp) Modifier.width(gap * 2) else Modifier)
                .offset(y = -(basketLift + raisedLift(cfg))),
            contentAlignment = Alignment.Center
        ) { basket() }
        Row(Modifier.weight(1f).fillMaxHeight()) {
            right.forEach { TabItem(it, it.key == selected, cfg, paint, tabWeight(cfg, it.key == selected)) { onSelect(it.key) } }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Tabs
// ---------------------------------------------------------------------------------------------

@Composable
private fun TabItem(tab: BarTab, selected: Boolean, cfg: BarConfig, paint: BarPaint, modifier: Modifier, onClick: () -> Unit) {
    val pack = cfg.icons.removePrefix("pack").toIntOrNull()
    androidx.compose.runtime.CompositionLocalProvider(LocalPack provides (pack ?: if (cfg.icons == "rounded") LocalPack.current else -1)) {
        TabContent(tab, selected, cfg, paint, modifier, onClick)
    }
}

@Composable
private fun TabContent(tab: BarTab, selected: Boolean, cfg: BarConfig, paint: BarPaint, modifier: Modifier, onClick: () -> Unit) {
    val look = LocalLook.current
    val own = if (cfg.frame == "colorful" || cfg.frame == "gradient") tabColor(tab.key, look) else null
    val selColor = own ?: paint.selected
    val icon = tabIcon(tab.key, cfg.icons, tab.icon)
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
        if (cfg.pill == "chip") {
            Row(
                Modifier.clip(RoundedCornerShape(16.dp)).background(if (selected) selColor else Color.Transparent).padding(horizontal = 4.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(icon, tab.label, tint = if (selected) Color.White else iconTint, modifier = Modifier.size(iconDp(cfg)))
                if (selected && showLabel) Text(tab.label, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, modifier = Modifier.padding(start = 5.dp))
            }
        } else if (cfg.pill == "bubble") {
            Row(
                Modifier.clip(RoundedCornerShape(20.dp))
                    .background(if (selected) Brush.horizontalGradient(listOf(look.accent, look.accent2)) else SolidColor(Color.Transparent))
                    .padding(horizontal = 4.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(icon, tab.label, tint = if (selected) Color.White else iconTint, modifier = Modifier.size(iconDp(cfg)))
                AnimatedVisibility(selected && showLabel, enter = fadeIn() + expandHorizontally(), exit = fadeOut() + shrinkHorizontally()) {
                    Text(tab.label, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, modifier = Modifier.padding(start = 6.dp))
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
            // Reserve identical slots for every icon. Indicators never affect measurement.
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.height(36.dp), contentAlignment = Alignment.Center) {
                    IconSlot(icon, tab.label, selected, cfg, paint, selColor, own, iconTint, scale)
                }
                if (cfg.labels != "none") {
                    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth().height(16.dp), contentAlignment = Alignment.Center) {
                        val fit = maxWidth.value / (tab.label.length.coerceAtLeast(1) * .54f)
                        val labelSize = minOf(10.5f, fit / androidx.compose.ui.platform.LocalDensity.current.fontScale)
                        if (showLabel && labelSize >= 7f) Text(tab.label, color = labelTint, fontSize = labelSize.sp, lineHeight = (labelSize * 1.2f).sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1)
                    }
                }
            }
            Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 1.dp)) {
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
    icon: ImageVector, desc: String, selected: Boolean, cfg: BarConfig, paint: BarPaint,
    selColor: Color, own: Color?, tint: Color, scale: Float
) {
    val look = LocalLook.current
    val frameArt = Studio.parse(cfg.frame)
    val indicator = if (selected) Studio.parse(cfg.pill) else null
    val framed = frameArt != null || cfg.frame in setOf("circle", "squircle", "gradient", "ring", "chips")
    val wide = !framed && (indicator != null || cfg.pill in setOf("pill", "gradient", "outline", "shadow", "softsquare"))
    val shape: Shape = when {
        indicator != null -> indicator.shape
        frameArt != null -> frameArt.shape
        cfg.frame == "squircle" || cfg.frame == "chips" || cfg.pill == "square" -> RoundedCornerShape(11.dp)
        cfg.pill == "softsquare" -> RoundedCornerShape(12.dp)
        framed || cfg.pill in setOf("blob", "ring", "glow") -> CircleShape
        else -> RoundedCornerShape(16.dp)
    }
    val fill: Brush? = when {
        indicator != null -> Brush.linearGradient(listOf(paint.indicator, selColor.copy(alpha = .22f)))
        frameArt != null -> SolidColor((if (selected) selColor else paint.content).copy(alpha = .12f))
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
            .ornament(indicator ?: frameArt, if (selected) selColor else paint.content)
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
        Icon(icon, desc, tint = tint, modifier = Modifier.size(if (framed) iconDp(cfg) - 2.dp else iconDp(cfg)).graphicsLayer { scaleX = scale; scaleY = scale })
        if (selected && cfg.pill == "cornerdot") Box(Modifier.align(Alignment.TopEnd).padding(2.dp).size(7.dp).clip(CircleShape).background(selColor))
    }
}

// ---------------------------------------------------------------------------------------------
// Baskets
// ---------------------------------------------------------------------------------------------

private val orangeGrad = Brush.verticalGradient(listOf(Color(0xFFFF9A4D), Color(0xFFE8561A)))

/** All bar styles and previews share the same basket, including its built-in plus. */
@Composable
fun BasketView(kind: String, width: Dp, paint: BarPaint, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val look = LocalLook.current
    val press = remember { MutableInteractionSource() }
    val pressed by press.collectIsPressedAsState()
    val s by animateFloatAsState(if (pressed) 0.86f else 1f, spring(dampingRatio = 0.45f, stiffness = 520f), label = "basket")
    val disc = width * 0.84f
    val tap = Modifier.graphicsLayer { scaleX = s; scaleY = s }
        .clickable(interactionSource = press, indication = null, onClick = onClick)

    @Composable
    fun basket(w: Dp, style: Modifier = Modifier) {
        Image(
            painterResource(R.drawable.basket_plus), "Add to LinkBin",
            style.size(w, w * (2f / 3f)),
            colorFilter = if (kind == "mono") androidx.compose.ui.graphics.ColorFilter.colorMatrix(
                androidx.compose.ui.graphics.ColorMatrix().apply { setToSaturation(0f) }
            ) else null
        )
    }

    val art = Studio.parse(kind)
    if (art != null) {
        Box(modifier.size(width, disc).then(tap).barSurface(art.shape, paint, 5.dp)
            .ornament(art, paint.selected), contentAlignment = Alignment.Center) { basket(width * .98f) }
        return
    }
    when (kind) {
        "label", "plain", "corner", "tilted", "glow", "logo", "mono", "light", "line", "bottomplus" -> {
            val style = when (kind) {
                "label" -> Modifier.offset(y = (-6).dp)
                "bottomplus" -> Modifier.offset(y = 5.dp)
                "tilted" -> Modifier.rotate(-9f)
                "corner" -> Modifier.rotate(9f)
                "line" -> Modifier.drawBehind {
                    drawLine(paint.selected, Offset(0f, size.height), Offset(size.width, size.height), 2.dp.toPx())
                }
                "glow", "light" -> Modifier.drawBehind {
                    val color = if (kind == "light") Color.White else look.accent
                    val radius = size.width * 0.58f
                    drawCircle(Brush.radialGradient(listOf(color.copy(alpha = 0.75f), Color.Transparent), center, radius), radius)
                }
                else -> Modifier
            }
            Box(modifier.size(width, width * 0.8f).then(tap), contentAlignment = Alignment.Center) {
                basket(if (kind == "plain") width * 0.97f else width * 1.04f, style)
            }
        }
        "plus" -> Box(
            modifier.size(disc).then(tap).softShadow(CircleShape, 6.dp, Color(0xFFE8561A), 0.25f).clip(CircleShape).background(orangeGrad),
            contentAlignment = Alignment.Center
        ) { basket(disc * 0.96f) }
        "pillbtn" -> Box(
            modifier.size(width * 1.16f, disc * 0.78f).then(tap).softShadow(RoundedCornerShape(50), 6.dp, look.accent, 0.25f).clip(RoundedCornerShape(50))
                .background(Brush.horizontalGradient(listOf(look.accent, look.accent2))),
            contentAlignment = Alignment.Center
        ) { basket(disc * 1.1f) }
        "outline" -> Box(
            modifier.size(disc).then(tap).drawBehind {
                drawCircle(
                    paint.selected, size.minDimension / 2f - 2.dp.toPx(), center,
                    style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(9f, 7f)))
                )
            },
            contentAlignment = Alignment.Center
        ) {
            basket(disc * 0.88f)
        }
        "mini" -> Box(modifier.size(disc * 0.92f).then(tap).clip(CircleShape).background(paint.indicator), contentAlignment = Alignment.Center) {
            basket(disc * 0.78f)
        }
        "halo" -> Box(modifier.size(disc * 1.05f).then(tap), contentAlignment = Alignment.Center) {
            Box(Modifier.matchParentSize().border(2.dp, Brush.sweepGradient(listOf(look.accent, look.accent2, look.accent)), CircleShape))
            Box(Modifier.size(disc * 0.86f).clip(CircleShape).background(look.accent.copy(alpha = 0.14f)))
            basket(disc * 0.82f)
        }
        "sticker" -> Box(
            modifier.size(disc * 1.1f, disc * 0.9f).then(tap).rotate(-6f).softShadow(RoundedCornerShape(16.dp), 6.dp)
                .clip(RoundedCornerShape(16.dp)).background(Color.White).border(2.dp, look.accent.copy(alpha = 0.5f), RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center
        ) {
            basket(disc * 0.96f)
        }
        "duo" -> Box(
            modifier.size(disc).then(tap).clip(RoundedCornerShape(width * 0.26f))
                .background(Brush.linearGradient(listOf(look.accent.copy(alpha = 0.30f), look.accent2.copy(alpha = 0.30f)))),
            contentAlignment = Alignment.Center
        ) {
            basket(disc * 0.88f)
        }
        "shadowbox" -> Box(
            modifier.size(disc).then(tap).softShadow(RoundedCornerShape(width * 0.24f), 8.dp).clip(RoundedCornerShape(width * 0.24f))
                .background(if (paint.darkBar) Color(0xFF262D44) else Color.White),
            contentAlignment = Alignment.Center
        ) {
            basket(disc * 0.88f)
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
                basket(size * 0.94f)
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
