package com.blacklabs.linkbin.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.blacklabs.linkbin.data.Prefs
import com.blacklabs.linkbin.ui.theme.Cat
import com.blacklabs.linkbin.ui.theme.CategoryColors
import com.blacklabs.linkbin.ui.theme.Design
import com.blacklabs.linkbin.ui.theme.LookStyle
import com.blacklabs.linkbin.ui.theme.Palette
import com.blacklabs.linkbin.ui.theme.Palettes
import com.blacklabs.linkbin.ui.theme.Studio
import com.blacklabs.linkbin.ui.theme.ThemeEngine
import com.blacklabs.linkbin.ui.theme.ThemeFamilies
import com.blacklabs.linkbin.ui.theme.ThemeFamily
import com.blacklabs.linkbin.ui.theme.ThemeSpec
import com.blacklabs.linkbin.ui.theme.mix
import com.blacklabs.linkbin.ui.theme.onColor
import com.blacklabs.linkbin.ui.theme.ornament
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt

// ---------------------------------------------------------------------------------------------
// Shared catalog behaviour: search, favourites, recently used and shuffle for every picker.
// Favourites / recents live in the free-form prefs map, e.g. c.cat.fav.theme = "glass,x23n".
// ---------------------------------------------------------------------------------------------

object CatalogPrefs {
    fun favourites(prefs: Prefs, kind: String): List<String> =
        prefs.custom("cat.fav.$kind", "").split(',').filter { it.isNotBlank() }

    fun recent(prefs: Prefs, kind: String): List<String> =
        prefs.custom("cat.recent.$kind", "").split(',').filter { it.isNotBlank() }

    fun isFavourite(prefs: Prefs, kind: String, id: String): Boolean = id in favourites(prefs, kind)

    fun toggleFavourite(prefs: Prefs, kind: String, id: String): Boolean {
        val now = favourites(prefs, kind)
        val next = if (id in now) now - id else now + id
        prefs.saveCustom("cat.fav.$kind", next.joinToString(","))
        return id in next
    }

    fun pushRecent(prefs: Prefs, kind: String, id: String) {
        if (id.isBlank()) return
        val next = (listOf(id) + recent(prefs, kind).filter { it != id }).take(24)
        prefs.saveCustom("cat.recent.$kind", next.joinToString(","))
    }

    /** Applies the All / Favourites / Recent chip plus the search text to a catalog. */
    fun <T> filter(
        prefs: Prefs, kind: String, filter: String, query: String,
        items: List<T>, idOf: (T) -> String, labelOf: (T) -> String
    ): List<T> {
        val q = query.trim()
        var out = items.filter { q.isEmpty() || labelOf(it).contains(q, ignoreCase = true) || idOf(it).contains(q, ignoreCase = true) }
        out = when (filter) {
            "fav" -> favourites(prefs, kind).mapNotNull { id -> out.firstOrNull { idOf(it) == id } }
            "recent" -> recent(prefs, kind).mapNotNull { id -> out.firstOrNull { idOf(it) == id } }
            else -> out
        }
        return out
    }
}

/** Search field, All/Favourites/Recent chips and a Shuffle button, shared by every catalog picker. */
@Composable
fun CatalogTools(
    query: String, onQuery: (String) -> Unit,
    filter: String, onFilter: (String) -> Unit,
    onShuffle: () -> Unit,
    placeholder: String = "Search styles",
    modifier: Modifier = Modifier
) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(
                query, onQuery, Modifier.weight(1f), singleLine = true,
                placeholder = { Text(placeholder) }, shape = RoundedCornerShape(20.dp)
            )
            IconButton(onClick = onShuffle) {
                androidx.compose.material3.Icon(Icons.Rounded.Shuffle, "Shuffle")
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("all" to "All", "fav" to "Favourites", "recent" to "Recent").forEach { (id, label) ->
                ToolPill(filter == id, { onFilter(id) }, label = { Text(label) })
            }
            if (query.isNotEmpty()) TextButton(onClick = { onQuery("") }) { Text("Clear") }
        }
    }
}

/** Star toggle persisted through [CatalogPrefs]. */
@Composable
fun CatalogFavButton(prefs: Prefs, kind: String, id: String, modifier: Modifier = Modifier) {
    val fav = CatalogPrefs.isFavourite(prefs, kind, id)
    Box(
        modifier.size(30.dp).clip(CircleShape)
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.82f))
            .clickable { CatalogPrefs.toggleFavourite(prefs, kind, id) }
            .padding(5.dp),
        contentAlignment = Alignment.Center
    ) {
        androidx.compose.material3.Icon(
            if (fav) Icons.Rounded.Star else Icons.Rounded.StarBorder,
            if (fav) "Remove favourite" else "Add favourite",
            tint = if (fav) Color(0xFFF2A60D) else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp)
        )
    }
}

// ---------------------------------------------------------------------------------------------
// Procedural surface styles shared by tiles, pinned shortcuts, LinkSouls bubbles and popups.
// Old ids ("art<form>-<finish>", see Studio) keep working everywhere. New ids:
//   surf2-<shape>-<finish>  tiles / pinned      bub2-<shape>-<finish>  LinkSouls bubbles
//   pop2-<shape>-<finish>   popups
// LinkSouls (and the home tiles) consume a saved style like this:
//   val shape = SurfaceStyles2.shape(styleId, mine) ?: existingShape
//   Modifier.surface2(styleId, accent, accent2, solid, dark, mine, base = bubbleColour)
// surface2() is a no-op for "theme"/"inherit"/unknown ids, and draws the old Studio
// ornament for art ids, so it can replace the plain background+ornament chain safely.
// ---------------------------------------------------------------------------------------------

data class Surface2(val id: String, val label: String, val shapeIndex: Int, val finish: Int, val bubble: Boolean)

object SurfaceStyles2 {
    /**
     * Finish = decoration + material pairing. Index is part of the saved id; append only.
     * 0-11 are the original corner ornaments. 12+ are full-surface procedural patterns
     * (22 families, each in a fine and a Bold variant) so popup / tile / bubble previews
     * genuinely differ instead of repeating the same few corner accents.
     */
    val finishes = listOf(
        "Theme Rail", "Paper Seam", "Glass Orbit", "Gradient Corner", "Outline Inset", "Royal Crown",
        "Playful Rays", "Neon Dotted", "Duotone Underline", "Minimal Ribbon", "Frost Sparkle", "AMOLED Wave",
        "Dot Grid", "Dot Grid Bold", "Polka Rings", "Polka Rings Bold",
        "Diagonal Stripes", "Diagonal Stripes Bold", "Crosshatch", "Crosshatch Bold",
        "Checker", "Checker Bold", "Diamond Grid", "Diamond Grid Bold",
        "Wave Rows", "Wave Rows Bold", "Chevron", "Chevron Bold",
        "Hexagons", "Hexagons Bold", "Triangles", "Triangles Bold",
        "Star Field", "Star Field Bold", "Confetti", "Confetti Bold",
        "Circuit", "Circuit Bold", "Topo Rings", "Topo Rings Bold",
        "Sunburst", "Sunburst Bold", "Scales", "Scales Bold",
        "Leaves", "Leaves Bold", "Mesh Grid", "Mesh Grid Bold",
        "Brickwork", "Brickwork Bold", "Bubbles", "Bubbles Bold",
        "Plaid", "Plaid Bold", "Hearts", "Hearts Bold"
    )
    val materials = listOf(
        "theme", "paper", "glass", "gradient", "outline", "royal",
        "playful", "neon", "duotone", "minimal", "frost", "amoled",
        "theme", "frost", "glass", "outline",
        "minimal", "duotone", "paper", "theme",
        "frost", "playful", "outline", "gradient",
        "glass", "duotone", "theme", "playful",
        "neon", "outline", "minimal", "frost",
        "royal", "playful", "playful", "paper",
        "neon", "amoled", "frost", "glass",
        "gradient", "royal", "glass", "theme",
        "paper", "minimal", "outline", "neon",
        "theme", "minimal", "frost", "glass",
        "paper", "duotone", "playful", "gradient"
    )

    private fun r(tl: Int, tr: Int, br: Int, bl: Int) =
        RoundedCornerShape(tl.dp, tr.dp, br.dp, bl.dp)
    private fun c(tl: Int, tr: Int, br: Int, bl: Int) =
        CutCornerShape(tl.dp, tr.dp, br.dp, bl.dp)

    /** Tile / popup silhouettes. Index is part of the saved id; append only. */
    val tileShapes: List<Pair<String, Shape>> = listOf(
        "Soft" to r(18, 18, 18, 18), "Squircle" to RoundedCornerShape(30),
        "Pill" to RoundedCornerShape(50), "Arch" to r(28, 28, 6, 6),
        "Petal" to r(26, 5, 26, 5), "Sail" to r(4, 30, 4, 30),
        "Ticket" to c(0, 14, 0, 14), "Shield" to c(2, 2, 18, 18),
        "Chisel" to c(12, 12, 12, 12), "Facet" to c(18, 0, 18, 0),
        "Tab" to r(0, 19, 19, 0), "Ledger" to r(4, 4, 4, 4),
        "Flag" to c(18, 0, 0, 0), "Dune" to r(6, 26, 26, 6),
        "Fold" to c(0, 22, 0, 0), "Bridge" to c(15, 15, 0, 0),
        "Pebble" to r(26, 26, 26, 4), "Arrow" to c(0, 16, 16, 0),
        "Bubble" to r(32, 32, 32, 32), "Leaf" to r(2, 32, 2, 32),
        "Teardrop" to r(32, 32, 32, 4), "Moon" to r(32, 8, 32, 8),
        "Wave" to r(12, 28, 12, 28), "Diamond" to c(20, 20, 20, 20),
        "Octagon" to c(14, 14, 14, 14), "Hex" to c(22, 6, 22, 6),
        "Crown" to r(20, 20, 4, 4), "Dome" to r(36, 36, 10, 10),
        "Bowl" to r(8, 8, 32, 32), "Slope" to c(0, 0, 24, 0),
        "Notch" to c(12, 12, 0, 0), "Ribbon" to r(0, 24, 0, 24),
        "Cloud" to r(28, 28, 28, 12), "Egg" to r(24, 24, 18, 18),
        "Capsule" to r(40, 40, 40, 40), "Stamp" to c(6, 6, 6, 6)
    )

    // Bubble silhouettes for a received message (tail at bottom-start); sent mirrors them.
    // tl, tr, br, bl in dp, plus whether corners are cut instead of rounded.
    private data class BubbleShape(val name: String, val tl: Int, val tr: Int, val br: Int, val bl: Int, val cut: Boolean = false)
    private val bubbleShapes = listOf(
        BubbleShape("Tail Round", 18, 18, 18, 2), BubbleShape("Round", 18, 18, 18, 18),
        BubbleShape("Tail Pill", 26, 26, 26, 4), BubbleShape("Pill", 26, 26, 26, 26),
        BubbleShape("Soft Square", 10, 10, 10, 10), BubbleShape("Sharp", 4, 4, 4, 4),
        BubbleShape("Arch", 24, 24, 8, 8), BubbleShape("Petal", 22, 6, 22, 6),
        BubbleShape("Sail", 6, 26, 6, 26), BubbleShape("Ticket", 0, 14, 0, 14, true),
        BubbleShape("Shield", 4, 4, 18, 18, true), BubbleShape("Cloud", 24, 24, 24, 10),
        BubbleShape("Egg", 22, 22, 16, 16), BubbleShape("Teardrop Tail", 26, 26, 26, 2),
        BubbleShape("Leaf", 4, 26, 4, 26), BubbleShape("Moon", 26, 8, 26, 8),
        BubbleShape("Wave", 10, 24, 10, 24), BubbleShape("Diamond", 16, 16, 16, 16, true),
        BubbleShape("Octagon", 12, 12, 12, 12, true), BubbleShape("Ribbon", 0, 22, 0, 22),
        BubbleShape("Dune", 6, 24, 24, 6), BubbleShape("Pebble", 24, 24, 24, 6),
        BubbleShape("Flag", 16, 0, 0, 0, true), BubbleShape("Bridge", 14, 14, 0, 0, true)
    )
    val bubbleShapeNames: List<String> get() = bubbleShapes.map { it.name }

    val tileChoices: List<Pair<String, String>> = tileShapes.flatMapIndexed { i, (name, _) ->
        finishes.mapIndexed { j, finish -> "surf2-$i-$j" to "$name · $finish" }
    }
    val bubbleChoices: List<Pair<String, String>> = bubbleShapes.flatMapIndexed { i, shape ->
        finishes.mapIndexed { j, finish -> "bub2-$i-$j" to "${shape.name} · $finish" }
    }
    val popupChoices: List<Pair<String, String>> = tileShapes.flatMapIndexed { i, (name, _) ->
        finishes.mapIndexed { j, finish -> "pop2-$i-$j" to "$name · $finish" }
    }

    fun parse(id: String): Surface2? {
        val bubble = id.startsWith("bub2-")
        if (!bubble && !id.startsWith("surf2-") && !id.startsWith("pop2-")) return null
        val parts = id.substringAfter('-').split('-')
        if (parts.size != 2) return null
        val shape = parts[0].toIntOrNull() ?: return null
        val finish = parts[1].toIntOrNull() ?: return null
        if (finish !in finishes.indices) return null
        val name = if (bubble) bubbleShapes.getOrNull(shape)?.name else tileShapes.getOrNull(shape)?.first
            ?: return null
        return Surface2(id, "$name · ${finishes[finish]}", shape, finish, bubble)
    }

    fun label(id: String): String? =
        parse(id)?.label ?: Studio.choices.firstOrNull { it.first == id }?.second

    /** Shape for any saved style id (new, old art, or null for theme/inherit/unknown). */
    fun shape(id: String, mine: Boolean = false): Shape? {
        val s = parse(id) ?: return Studio.parse(id)?.shape
        if (!s.bubble) return tileShapes[s.shapeIndex].second
        val b = bubbleShapes[s.shapeIndex]
        val (tl, tr, br, bl) = if (mine) listOf(b.tr, b.tl, b.bl, b.br) else listOf(b.tl, b.tr, b.br, b.bl)
        return if (b.cut) c(tl, tr, br, bl) else r(tl, tr, br, bl)
    }

    fun material(id: String): String? = parse(id)?.let { materials[it.finish] }

    /** Fill for a new style; null for old/theme ids so callers keep their current fill. */
    fun brush(id: String, accent: Color, accent2: Color, solid: Color, dark: Boolean, base: Color = accent): Brush? {
        val s = parse(id) ?: return null
        val w = Color.White
        val k = Color.Black
        return when (materials[s.finish]) {
            "paper" -> Brush.linearGradient(listOf(Color(0xFFFFFDF8), Color(0xFFF3ECDD)))
            "glass" -> Brush.linearGradient(
                listOf(
                    if (dark) w.copy(alpha = 0.16f) else w.copy(alpha = 0.72f),
                    mix(base, if (dark) k else w, if (dark) 0.55f else 0.82f).copy(alpha = if (dark) 0.55f else 0.85f)
                )
            )
            "gradient" -> Brush.linearGradient(listOf(base, accent2))
            "outline" -> Brush.linearGradient(listOf(solid.copy(alpha = 0.92f), solid.copy(alpha = 0.92f)))
            "royal" -> Brush.linearGradient(listOf(Color(0xFFFFE9A8), Color(0xFFF2C14E), mix(base, Color(0xFFB7860B), 0.45f)))
            "playful" -> Brush.linearGradient(listOf(mix(base, w, 0.45f), mix(accent2, w, 0.4f)))
            "neon" -> Brush.linearGradient(listOf(Color(0xFF0B1020), mix(base, Color(0xFF0B1020), 0.72f)))
            "duotone" -> Brush.linearGradient(listOf(base, mix(base, accent2, 0.55f)))
            "minimal" -> Brush.linearGradient(listOf(solid, solid))
            "frost" -> Brush.linearGradient(
                listOf(mix(solid, w, if (dark) 0.10f else 0.55f), mix(base, solid, 0.86f))
            )
            "amoled" -> Brush.linearGradient(listOf(k, Color(0xFF0A0A0C)))
            else -> Brush.linearGradient(listOf(mix(solid, base, 0.12f), mix(solid, accent2, 0.08f)))
        }
    }

    fun border(id: String, accent: Color, accent2: Color, dark: Boolean): Pair<Dp, Brush>? {
        val s = parse(id) ?: return null
        return when (materials[s.finish]) {
            "outline" -> 1.6.dp to Brush.linearGradient(listOf(accent, accent2))
            "neon" -> 1.5.dp to Brush.linearGradient(listOf(accent, accent2))
            "royal" -> 1.4.dp to Brush.linearGradient(listOf(Color(0xFFF2C14E), Color(0xFFB7860B)))
            "glass" -> 1.dp to Brush.linearGradient(
                listOf(Color.White.copy(alpha = if (dark) 0.35f else 0.95f), Color.White.copy(alpha = 0.18f))
            )
            "amoled" -> 1.dp to Brush.linearGradient(listOf(accent.copy(alpha = 0.65f), accent2.copy(alpha = 0.4f)))
            "minimal" -> 1.dp to Brush.linearGradient(listOf(accent.copy(alpha = 0.22f), accent.copy(alpha = 0.22f)))
            else -> 1.dp to Brush.linearGradient(listOf(accent.copy(alpha = 0.38f), accent2.copy(alpha = 0.28f)))
        }
    }

    /** Readable text colour on a new style; null keeps the caller's colour. */
    fun textColor(id: String, fallback: Color, base: Color): Color? {
        val s = parse(id) ?: return null
        return when (materials[s.finish]) {
            "gradient", "duotone" -> onColor(base)
            "neon", "amoled" -> Color(0xFFEFF3FF)
            "royal", "playful", "paper" -> Color(0xFF2B2110)
            else -> fallback
        }
    }

    /** Decoration drawn inside an already-clipped surface (new finishes only). */
    fun Modifier.ornament2(id: String, ink: Color): Modifier {
        val s = parse(id) ?: return this
        return drawWithCache {
            val w = size.width
            val h = size.height
            val u = minOf(1.dp.toPx(), size.minDimension / 30f).coerceAtLeast(0.01f)
            val pale = ink.copy(alpha = 0.14f)
            val strong = ink.copy(alpha = 0.72f)
            val stitch = PathEffect.dashPathEffect(floatArrayOf(4 * u, 3 * u))
            onDrawBehind {
                when (s.finish) {
                    0 -> drawRect(strong, Offset(0f, h * 0.16f), Size(4 * u, h * 0.68f))
                    1 -> {
                        drawLine(strong, Offset(0f, 6 * u), Offset(w, 6 * u), 1.5f * u, pathEffect = stitch)
                        drawLine(strong, Offset(0f, h - 6 * u), Offset(w, h - 6 * u), 1.5f * u, pathEffect = stitch)
                    }
                    2 -> repeat(3) { drawCircle(pale, (14 + it * 9) * u, Offset(w - 3 * u, 3 * u), style = Stroke(4 * u)) }
                    3 -> drawLine(ink.copy(alpha = 0.35f), Offset(w - 22 * u, -2 * u), Offset(w + 2 * u, 22 * u), 10 * u)
                    4 -> drawRoundRect(ink.copy(alpha = 0.45f), Offset(5 * u, 5 * u), Size(w - 10 * u, h - 10 * u), CornerRadius(10 * u), Stroke(u))
                    5 -> {
                        drawRoundRect(strong, Offset(w * 0.29f, 3 * u), Size(w * 0.42f, 4 * u), CornerRadius(2 * u))
                        repeat(3) { drawCircle(strong, 1.8f * u, Offset(w * (0.38f + it * 0.12f), 11 * u)) }
                    }
                    6 -> repeat(8) { drawLine(pale, Offset(w, h), Offset(w - (it + 1) * 10 * u, 0f), 2 * u) }
                    7 -> repeat(12) { drawCircle(ink.copy(alpha = 0.45f), 1.4f * u, Offset(w - (it % 4 * 6 + 9) * u, (it / 4 * 6 + 9) * u)) }
                    8 -> {
                        drawRect(pale, Offset(0f, h * 0.68f), Size(w, h * 0.32f))
                        drawLine(strong, Offset(w * 0.2f, h - 3 * u), Offset(w * 0.8f, h - 3 * u), 2 * u)
                    }
                    9 -> repeat(3) { drawLine(ink.copy(alpha = 0.22f), Offset(-2 * u, (it * 8 + 3) * u), Offset((it * 8 + 3) * u, -2 * u), 4 * u) }
                    10 -> repeat(6) { i ->
                        val cx = w - (10 + (i % 3) * 14) * u
                        val cy = (10 + (i / 3) * 16) * u
                        val path = Path().apply {
                            moveTo(cx, cy - 4 * u); lineTo(cx + 1.2f * u, cy - 1.2f * u); lineTo(cx + 4 * u, cy)
                            lineTo(cx + 1.2f * u, cy + 1.2f * u); lineTo(cx, cy + 4 * u); lineTo(cx - 1.2f * u, cy + 1.2f * u)
                            lineTo(cx - 4 * u, cy); lineTo(cx - 1.2f * u, cy - 1.2f * u); close()
                        }
                        drawPath(path, ink.copy(alpha = 0.5f))
                    }
                    11 -> repeat(3) { row ->
                        val y = h - (8 + row * 7) * u
                        val path = Path().apply {
                            moveTo(0f, y)
                            cubicTo(w * 0.33f, y - 6 * u, w * 0.67f, y + 6 * u, w, y)
                        }
                        drawPath(path, ink.copy(alpha = 0.4f), style = Stroke(1.6f * u))
                    }
                    else -> drawPattern(s.finish - 12, ink, w, h, u)
                }
            }
        }
    }

    /** Deterministic 0..1 hash, so a pattern looks the same on every redraw. */
    private fun hash(n: Int): Float {
        val x = sin(n * 127.1f) * 43758.5453f
        return x - floor(x)
    }

    /**
     * Full-surface procedural patterns for finishes 12+ (index = finish - 12).
     * Even indices are the fine variant, odd indices the Bold one (bigger cells,
     * stronger ink, shifted phase), so each family reads as two distinct styles.
     * Drawn inside an already-clipped surface; ink alpha stays low enough for text.
     */
    private fun DrawScope.drawPattern(idx: Int, ink: Color, w: Float, h: Float, u: Float) {
        val family = idx / 2
        val bold = idx % 2 == 1
        val a = if (bold) 0.30f else 0.17f
        val inkA = ink.copy(alpha = a)
        val inkB = ink.copy(alpha = a * 0.55f)
        val inkC = ink.copy(alpha = (a * 1.6f).coerceAtMost(0.55f))
        var c = (if (bold) 27f else 18f) * u
        val cols = (w / c).toInt().coerceIn(2, 24)
        c = w / cols
        val rows = ((h / c).toInt() + 2).coerceAtMost(36)
        val phase = if (bold) c * 0.5f else 0f
        fun cx(col: Int, row: Int) = (col + 0.5f) * c + if (row % 2 == 1) c * 0.5f else 0f
        when (family) {
            0 -> for (row in 0 until rows) for (col in -1..cols)
                drawCircle(if ((row + col) % 2 == 0) inkA else inkB, c * if (bold) 0.17f else 0.11f, Offset(cx(col, row), (row + 0.5f) * c))
            1 -> for (row in 0 until rows) for (col in -1..cols)
                drawCircle(if ((row + col) % 2 == 0) inkA else inkB, c * 0.32f, Offset(cx(col, row), (row + 0.5f) * c), style = Stroke((if (bold) 2.4f else 1.5f) * u))
            2 -> {
                val step = c * 0.8f
                var i = -rows - 2
                while (i < cols + rows + 2) {
                    drawLine(inkA, Offset(i * step + phase, -2f), Offset(i * step + phase - h, h + 2f), (if (bold) 5f else 2.4f) * u)
                    if (bold) drawLine(inkB, Offset(i * step + step * 0.45f, -2f), Offset(i * step + step * 0.45f - h, h + 2f), 1.6f * u)
                    i++
                }
            }
            3 -> {
                val step = c * 0.75f
                var i = -rows - 2
                while (i < cols + rows + 2) {
                    drawLine(inkB, Offset(i * step, -2f), Offset(i * step - h, h + 2f), (if (bold) 2f else 1.3f) * u)
                    drawLine(inkB, Offset(i * step, -2f), Offset(i * step + h, h + 2f), (if (bold) 2f else 1.3f) * u)
                    i++
                }
            }
            4 -> for (row in 0 until rows) for (col in 0 until cols)
                if ((row + col) % 2 == 0) drawRect(if (bold) inkA else inkB, Offset(col * c, row * c), Size(c, c))
            5 -> for (row in 0 until rows) for (col in -1..cols) {
                val x = cx(col, row); val y = (row + 0.5f) * c; val r = c * 0.42f
                val path = Path().apply { moveTo(x, y - r); lineTo(x + r, y); lineTo(x, y + r); lineTo(x - r, y); close() }
                if ((row + col) % 2 == 0) drawPath(path, inkB) else drawPath(path, inkA, style = Stroke(1.5f * u))
            }
            6 -> for (row in 0 until rows) {
                val y = (row + 0.5f) * c
                val path = Path()
                var x = 0f
                while (x <= w) {
                    val yy = y + sin((x / c) * PI.toFloat() + if (bold) PI.toFloat() else 0f) * c * 0.22f
                    if (x == 0f) path.moveTo(x, yy) else path.lineTo(x, yy)
                    x += c * 0.25f
                }
                drawPath(path, if (row % 2 == 0) inkA else inkB, style = Stroke((if (bold) 2.6f else 1.7f) * u))
            }
            7 -> for (row in 0 until rows) {
                val y = row * c + phase * 0.4f
                val path = Path()
                var i = 0
                while (i <= cols * 2) {
                    val x = i * c * 0.5f
                    val yy = y + if (i % 2 == 0) c * 0.15f else c * 0.55f
                    if (i == 0) path.moveTo(x, yy) else path.lineTo(x, yy)
                    i++
                }
                drawPath(path, if (row % 2 == 0) inkA else inkB, style = Stroke((if (bold) 3f else 2f) * u))
            }
            8 -> {
                val r = c * 0.5f
                val dx = r * 1.5f
                val dy = r * 1.732f
                var col = 0
                while (col * dx < w + dx) {
                    var row = 0
                    while (row * dy < h + dy) {
                        val x = col * dx
                        val y = row * dy + if (col % 2 == 1) dy * 0.5f else 0f
                        val path = Path()
                        for (k in 0 until 6) {
                            val ang = PI.toFloat() / 3f * k
                            val px = x + r * cos(ang); val py = y + r * sin(ang)
                            if (k == 0) path.moveTo(px, py) else path.lineTo(px, py)
                        }
                        path.close()
                        if ((row + col) % 3 == 0) drawPath(path, inkB)
                        drawPath(path, inkA, style = Stroke((if (bold) 2f else 1.3f) * u))
                        row++
                    }
                    col++
                }
            }
            9 -> for (row in 0 until rows) for (col in -1..cols) {
                val x = col * c; val y = row * c * 0.87f
                val up = (row + col) % 2 == 0
                val path = Path().apply {
                    if (up) { moveTo(x, y + c * 0.87f); lineTo(x + c * 0.5f, y); lineTo(x + c, y + c * 0.87f) }
                    else { moveTo(x, y); lineTo(x + c, y); lineTo(x + c * 0.5f, y + c * 0.87f) }
                    close()
                }
                if (up) drawPath(path, inkB) else drawPath(path, inkA, style = Stroke(1.4f * u))
            }
            10 -> for (row in 0 until rows) for (col in 0 until cols) {
                val n = row * 31 + col * 7 + if (bold) 500 else 0
                val x = (col + 0.2f + hash(n) * 0.6f) * c
                val y = (row + 0.2f + hash(n + 1) * 0.6f) * c
                val r = c * (0.16f + hash(n + 2) * 0.22f)
                val path = Path().apply {
                    moveTo(x, y - r); lineTo(x + r * 0.28f, y - r * 0.28f); lineTo(x + r, y)
                    lineTo(x + r * 0.28f, y + r * 0.28f); lineTo(x, y + r); lineTo(x - r * 0.28f, y + r * 0.28f)
                    lineTo(x - r, y); lineTo(x - r * 0.28f, y - r * 0.28f); close()
                }
                drawPath(path, ink.copy(alpha = a * (0.6f + hash(n + 3) * 0.9f)))
            }
            11 -> for (row in 0 until rows) for (col in 0 until cols) {
                val n = row * 41 + col * 13 + if (bold) 900 else 0
                val x = (col + 0.15f + hash(n) * 0.7f) * c
                val y = (row + 0.15f + hash(n + 1) * 0.7f) * c
                val colr = ink.copy(alpha = a * (0.7f + hash(n + 2) * 1.1f))
                when ((hash(n + 3) * 3).toInt()) {
                    0 -> {
                        val ang = hash(n + 4) * PI.toFloat()
                        val len = c * 0.34f; val wid = c * 0.13f
                        val ca = cos(ang); val sa = sin(ang)
                        val path = Path()
                        listOf(-1f to -1f, 1f to -1f, 1f to 1f, -1f to 1f).forEachIndexed { i, (sx, sy) ->
                            val px = x + (sx * len * ca - sy * wid * sa)
                            val py = y + (sx * len * sa + sy * wid * ca)
                            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                        }
                        path.close(); drawPath(path, colr)
                    }
                    1 -> drawCircle(colr, c * 0.13f, Offset(x, y))
                    else -> {
                        val r = c * 0.2f
                        val path = Path().apply { moveTo(x, y - r); lineTo(x + r, y + r * 0.8f); lineTo(x - r, y + r * 0.8f); close() }
                        drawPath(path, colr)
                    }
                }
            }
            12 -> for (row in 0 until rows) {
                val y = (row + 0.5f) * c
                var x = -c * hash(row * 3 + if (bold) 77 else 0)
                var seg = 0
                while (x < w) {
                    val len = c * (0.8f + hash(row * 17 + seg) * 1.6f)
                    val jog = (hash(row * 23 + seg) - 0.5f) * c * 0.7f
                    val path = Path().apply {
                        moveTo(x, y); lineTo(x + len * 0.6f, y); lineTo(x + len * 0.6f, y + jog); lineTo(x + len, y + jog)
                    }
                    drawPath(path, inkA, style = Stroke((if (bold) 2.2f else 1.5f) * u))
                    drawCircle(inkC, 2.6f * u, Offset(x + len, y + jog))
                    drawCircle(inkB, 4.6f * u, Offset(x, y), style = Stroke(1.3f * u))
                    x += len + c * 0.35f; seg++
                }
            }
            13 -> {
                val centers = if (bold) listOf(Offset(w * 0.16f, h * 0.9f), Offset(w * 0.9f, h * 0.05f))
                    else listOf(Offset(w * 0.82f, h * 0.14f), Offset(w * 0.05f, h * 1.02f))
                val diag = sqrt(w * w + h * h)
                centers.forEachIndexed { ci, center ->
                    var r = c * 0.55f
                    var ring = 0
                    while (r < diag) {
                        drawCircle(if (ring % 2 == 0) inkA else inkB, r, center, style = Stroke((if (bold) 2.2f else 1.4f) * u))
                        r += c * (0.62f + 0.14f * sin(ring * 1.7f + ci * 2f)); ring++
                    }
                }
            }
            14 -> {
                val origin = if (bold) Offset(w * 1.02f, -h * 0.05f) else Offset(-w * 0.02f, h * 1.05f)
                val diag = sqrt(w * w + h * h) * 1.1f
                val rays = if (bold) 18 else 26
                for (i in 0..rays) {
                    val ang = PI.toFloat() * i / rays + if (bold) PI.toFloat() * 0.5f else -PI.toFloat() * 0.5f
                    drawLine(
                        if (i % 2 == 0) inkA else inkB, origin,
                        Offset(origin.x + diag * cos(ang), origin.y + diag * sin(ang)),
                        (if (bold) 5f else 2.6f) * u
                    )
                }
            }
            15 -> for (row in 0 until rows + 1) for (col in -1..cols) {
                val x = cx(col, row); val y = row * c * 0.52f
                drawArc(
                    if ((row + col) % 2 == 0) inkA else inkB, 0f, 180f, false,
                    Offset(x - c * 0.5f, y - c * 0.5f), Size(c, c),
                    style = Stroke((if (bold) 2.4f else 1.6f) * u)
                )
            }
            16 -> for (row in 0 until rows) for (col in -1..cols) {
                val x = cx(col, row); val y = (row + 0.5f) * c
                val ang = (if ((row + col) % 2 == 0) -0.65f else 0.65f) + if (bold) 0.35f else 0f
                val len = c * 0.46f; val wid = c * 0.2f
                val ca = cos(ang); val sa = sin(ang)
                fun pt(lx: Float, ly: Float) = Offset(x + lx * ca - ly * sa, y + lx * sa + ly * ca)
                val tip = pt(0f, -len); val base = pt(0f, len)
                val left = pt(-wid, 0f); val right = pt(wid, 0f)
                val path = Path().apply {
                    moveTo(base.x, base.y)
                    quadraticBezierTo(left.x, left.y, tip.x, tip.y)
                    quadraticBezierTo(right.x, right.y, base.x, base.y)
                    close()
                }
                drawPath(path, if ((row + col) % 2 == 0) inkA else inkB)
                drawLine(inkC, base, tip, 1.2f * u)
            }
            17 -> {
                val step = c * 0.62f
                var x = phase * 0.5f
                while (x < w + step) { drawLine(inkB, Offset(x, 0f), Offset(x, h), 1.2f * u); x += step }
                var y = 0f
                while (y < h + step) { drawLine(inkB, Offset(0f, y), Offset(w, y), 1.2f * u); y += step }
                var gy = 0
                while (gy * step < h + step) {
                    var gx = 0
                    while (gx * step < w + step) {
                        if ((gx + gy) % 2 == 0) drawCircle(inkA, (if (bold) 2.6f else 1.9f) * u, Offset(gx * step + phase * 0.5f, gy * step))
                        gx++
                    }
                    gy++
                }
            }
            18 -> {
                val bh = c * 0.55f; val bw2 = c * 1.45f
                var row = 0
                while (row * bh < h + bh) {
                    var x = if (row % 2 == 1) -bw2 * 0.5f else 0f
                    var col = 0
                    while (x < w + bw2) {
                        if ((row + col) % 3 == 0) drawRect(inkB, Offset(x, row * bh), Size(bw2, bh))
                        drawRect(inkA, Offset(x, row * bh), Size(bw2, bh), style = Stroke((if (bold) 2f else 1.3f) * u))
                        x += bw2; col++
                    }
                    row++
                }
            }
            19 -> for (row in 0 until rows) for (col in 0 until cols) {
                val n = row * 53 + col * 19 + if (bold) 300 else 0
                val x = (col + 0.15f + hash(n) * 0.7f) * c
                val y = (row + 0.15f + hash(n + 1) * 0.7f) * c
                val r = c * (0.13f + hash(n + 2) * 0.3f)
                drawCircle(inkA, r, Offset(x, y), style = Stroke((if (bold) 2.2f else 1.5f) * u))
                drawCircle(inkC, r * 0.22f, Offset(x - r * 0.38f, y - r * 0.38f))
            }
            20 -> {
                var x = phase
                while (x < w) { drawRect(inkB, Offset(x, 0f), Size(c * 0.45f, h)); x += c * 1.15f }
                var y = 0f
                while (y < h) { drawRect(inkB, Offset(0f, y), Size(w, c * 0.45f)); y += c * 1.15f }
                var lx = phase
                while (lx < w) { drawLine(inkA, Offset(lx + c * 0.45f, 0f), Offset(lx + c * 0.45f, h), 1.4f * u); lx += c * 1.15f }
            }
            else -> for (row in 0 until rows) for (col in -1..cols) {
                val x = cx(col, row); val y = (row + 0.5f) * c
                val r = c * if (bold) 0.34f else 0.27f
                val path = Path().apply {
                    moveTo(x, y + r * 0.95f)
                    cubicTo(x - r * 1.25f, y + r * 0.1f, x - r * 0.95f, y - r * 0.95f, x - r * 0.42f, y - r * 0.95f)
                    cubicTo(x - r * 0.14f, y - r * 0.95f, x, y - r * 0.62f, x, y - r * 0.4f)
                    cubicTo(x, y - r * 0.62f, x + r * 0.14f, y - r * 0.95f, x + r * 0.42f, y - r * 0.95f)
                    cubicTo(x + r * 0.95f, y - r * 0.95f, x + r * 1.25f, y + r * 0.1f, x, y + r * 0.95f)
                    close()
                }
                drawPath(path, if ((row + col) % 2 == 0) inkA else inkB)
            }
        }
    }
}

/**
 * One-call surface for a saved tile/bubble/popup style: clip, fill, border and decoration.
 * Old art ids keep their Studio ornament (fill stays with the caller); theme/inherit/unknown
 * ids return the modifier unchanged, so existing call sites can adopt this safely.
 */
fun Modifier.surface2(
    id: String, accent: Color, accent2: Color, solid: Color, dark: Boolean,
    mine: Boolean = false, base: Color = accent
): Modifier {
    val shape = SurfaceStyles2.shape(id, mine) ?: return this
    val brush = SurfaceStyles2.brush(id, accent, accent2, solid, dark, base)
    val edge = SurfaceStyles2.border(id, accent, accent2, dark)
    var m = this.clip(shape)
    if (brush != null) m = m.background(brush)
    if (edge != null) m = m.border(edge.first, edge.second, shape)
    m = if (SurfaceStyles2.parse(id) != null) {
        with(SurfaceStyles2) { m.ornament2(id, SurfaceStyles2.textColor(id, accent, base) ?: accent) }
    } else {
        m.ornament(Studio.parse(id), accent)
    }
    return m
}

/** Tile & pinned-shortcut catalog: the original Studio designs plus the procedural set. */
object TileStyles {
    val list: List<Pair<String, String>> = Studio.choices + SurfaceStyles2.tileChoices
    fun label(id: String): String? = SurfaceStyles2.label(id)
}

/** LinkSouls bubble catalog: the original Studio designs plus tail-aware bubble styles. */
object BubbleStyles {
    val list: List<Pair<String, String>> = Studio.choices + SurfaceStyles2.bubbleChoices
    fun label(id: String): String? = SurfaceStyles2.label(id)
    fun shape(id: String, mine: Boolean): Shape? = SurfaceStyles2.shape(id, mine)
}

// ---------------------------------------------------------------------------------------------
// Theme catalog expansion. Old theme ids ("glass_teal", studio "studio3f7n_rose", ...) are
// untouched and still resolve through ThemeEngine. New families are day/night pairs with keys
// "x2<base>d" / "x2<base>n" (e.g. "x214n_ocean"); every family is offered in every palette in
// Palettes (the full registry, not just the old 20-colour subset).
// ---------------------------------------------------------------------------------------------

object ThemeCatalog2 {
    private data class Base(
        val name: String, val group: String, val pattern: Int, val form: Int,
        val glow: Boolean = false, val mono: Boolean = false, val dynamic: Boolean = false
    )

    // pattern/form index into Studio.patterns / Studio.silhouettes; pattern -1 = plain backdrop.
    private val bases = listOf(
        // AMOLED
        Base("Pitch Black", "amoled", -1, 11, glow = true, mono = true),
        Base("OLED Glow", "amoled", 15, 8, glow = true),
        Base("True Black Outline", "amoled", -1, 1, mono = true),
        Base("Battery Saver", "amoled", 2, 11, mono = true),
        // Pastel
        Base("Pastel Dream", "pastel", 6, 2), Base("Cotton Candy", "pastel", 14, 8),
        Base("Sorbet Pop", "pastel", 11, 16), Base("Macaron Cream", "pastel", 8, 3),
        Base("Baby Blue", "pastel", 0, 8), Base("Blush", "pastel", 6, 16),
        // Neon night
        Base("Neon Night", "neon", 9, 1, glow = true), Base("Neon City", "neon", 17, 10, glow = true),
        Base("Laser Grid", "neon", 2, 11, glow = true), Base("Cyber Glow", "neon", 15, 14, glow = true),
        Base("Synth Sunset", "neon", 16, 13, glow = true), Base("Arcade Neon", "neon", 14, 9, glow = true),
        // Nature: sunset, ocean, forest and friends
        Base("Sunset Glow", "nature", 16, 13), Base("Golden Hour", "nature", 16, 3),
        Base("Ocean Deep", "nature", 0, 13), Base("Lagoon", "nature", 0, 8),
        Base("Forest Canopy", "nature", 4, 3), Base("Moss Garden", "nature", 4, 16),
        Base("Sakura Drift", "nature", 6, 2), Base("Desert Dune", "nature", 13, 13),
        Base("Arctic Light", "nature", 8, 8), Base("Volcano", "nature", 7, 9, glow = true),
        // Royal gold
        Base("Royal Gold", "royal", 5, 7), Base("Imperial", "royal", 9, 7),
        Base("Velvet", "royal", 12, 8), Base("Crown Jewel", "royal", 5, 9, glow = true),
        // Cyber
        Base("Cyber Grid", "cyber", 2, 9, glow = true), Base("Terminal Rain", "cyber", 2, 11, glow = true, mono = true),
        Base("Circuit", "cyber", 9, 10, glow = true), Base("Hologram", "cyber", 15, 5, glow = true),
        // Minimal white / warm cream
        Base("Minimal White", "minimal", -1, 11, mono = true), Base("Paper White", "minimal", 2, 11, mono = true),
        Base("Warm Cream", "minimal", -1, 16), Base("Ivory", "minimal", -1, 0),
        Base("Stone Minimal", "minimal", -1, 11, mono = true), Base("Swiss Grid", "minimal", 2, 11, mono = true),
        // Glass
        Base("Crystal Glass", "glass", 5, 0), Base("Frosted Pearl", "glass", 8, 8),
        Base("Liquid Glass", "glass", 0, 16), Base("Prism Light", "glass", 5, 9),
        // Gradient
        Base("Aurora Flow", "gradient", 0, 13, glow = true), Base("Holo Shine", "gradient", 14, 2),
        Base("Duotone Pop", "gradient", 5, 17), Base("Mesh Gradient", "gradient", 3, 8),
        // Playful
        Base("Retro Arcade", "playful", 14, 9, glow = true), Base("Pixel Quest", "playful", 17, 11),
        Base("Anime Soft", "playful", 6, 8), Base("Kawaii Pop", "playful", 14, 16),
        Base("Manga Ink", "playful", 2, 11, mono = true),
        // Dynamic wallpaper colours
        Base("Dynamic Wallpaper", "dynamic", 8, 8, dynamic = true),
        Base("Material You", "dynamic", -1, 8, dynamic = true),
        Base("Wallpaper Tint", "dynamic", 0, 16, dynamic = true),
        // Materials
        Base("Marble", "material", 3, 3), Base("Denim", "material", 12, 11),
        Base("Leather", "material", 12, 4), Base("Chrome", "material", 10, 9),
        Base("Carbon", "material", 12, 11, mono = true), Base("Terrazzo Stone", "material", 3, 16)
    )

    val groups = listOf(
        "amoled" to "AMOLED", "pastel" to "Pastel", "neon" to "Neon night", "nature" to "Nature",
        "royal" to "Royal", "cyber" to "Cyber", "minimal" to "Minimal", "glass" to "Glass",
        "gradient" to "Gradient", "playful" to "Playful", "dynamic" to "Dynamic", "material" to "Materials"
    )

    private fun styleFor(group: String, dark: Boolean): LookStyle = when (group) {
        "amoled" -> if (dark) LookStyle.AMOLED else LookStyle.MONO
        "neon", "cyber" -> if (dark) LookStyle.NEON else LookStyle.SUNSET
        "pastel", "playful" -> if (dark) LookStyle.FROST else LookStyle.VIVID
        "minimal" -> if (dark) LookStyle.GRAPHITE else LookStyle.MONO
        "royal", "material" -> if (dark) LookStyle.FROST else LookStyle.PAPER
        "gradient" -> if (dark) LookStyle.AURORA else LookStyle.SUNSET
        "nature" -> if (dark) LookStyle.FROST else LookStyle.GLASS
        else -> if (dark) LookStyle.FROST else LookStyle.GLASS
    }

    /** New day/night theme families (append-only; keys are part of saved theme ids). */
    val families: List<ThemeFamily> = bases.flatMapIndexed { i, base ->
        listOf(false, true).map { dark ->
            val mode = if (dark) "Night" else "Day"
            val groupLabel = groups.first { it.first == base.group }.second
            ThemeFamily(
                "x2$i" + if (dark) "n" else "d", base.name, "x2" + base.group,
                styleFor(base.group, dark), dark,
                "$groupLabel · $mode" + if (base.pattern >= 0) " · " + Studio.patterns[base.pattern] + " pattern" else "",
                if (base.pattern >= 0) Design(base.pattern, base.form) else null
            )
        }
    }

    private val basesByKey: Map<String, Base> =
        families.associate { it.key to bases[it.key.drop(2).dropLast(1).toInt()] }
    private val familiesByKey: Map<String, ThemeFamily> = families.associateBy { it.key }
    private val palettesByKey: Map<String, Palette> = Palettes.associateBy { it.key }

    /** Every theme family, old and new. */
    val allFamilies: List<ThemeFamily> get() = ThemeFamilies + families

    /** Every colour a style can be picked in (the full palette registry). */
    val palettes: List<Palette> get() = Palettes

    val count: Int get() = allFamilies.size * palettes.size

    fun isNewFamily(key: String): Boolean = key in familiesByKey
    fun family(key: String): ThemeFamily? = familiesByKey[key] ?: ThemeFamilies.firstOrNull { it.key == key }
    fun familyLabel(key: String): String = family(key)?.let { it.design?.label ?: it.label } ?: key
    fun isDynamic(spec: ThemeSpec): Boolean = basesByKey[spec.family]?.dynamic == true

    private val cache = HashMap<String, ThemeSpec>()

    /** Resolves any saved theme id, old or new; unknown ids fall back like ThemeEngine does. */
    fun resolve(id: String): ThemeSpec {
        val i = id.indexOf('_')
        if (i > 0) {
            val f = familiesByKey[id.substring(0, i)]
            val p = palettesByKey[id.substring(i + 1)]
            if (f != null && p != null) return synchronized(cache) { cache.getOrPut(id) { build(f, p) } }
        }
        return ThemeEngine.byId(id)
    }

    fun resolve(familyKey: String, paletteKey: String): ThemeSpec = resolve(familyKey + "_" + paletteKey)

    /** All colours of one family, old or new. */
    fun ofFamily(familyKey: String): List<ThemeSpec> = palettes.map { resolve(familyKey, it.key) }

    /** Same style in the opposite brightness (day/night pair for new families). */
    fun counterpart(spec: ThemeSpec, dark: Boolean): ThemeSpec {
        if (spec.dark == dark) return spec
        if (isNewFamily(spec.family)) {
            return resolve(spec.family.dropLast(1) + if (dark) "n" else "d", spec.palette.key)
        }
        return ThemeEngine.counterpart(spec, dark)
    }

    /** Dynamic families take their accent from the chosen wallpaper colour. */
    fun applyDynamic(spec: ThemeSpec, prefs: Prefs): ThemeSpec {
        if (!isDynamic(spec)) return spec
        val wall = Color(prefs.wallpaperColor)
        val accent = if (spec.dark) mix(wall, Color.White, 0.35f) else mix(wall, Color.Black, 0.18f)
        return spec.copy(
            accent = accent,
            accent2 = mix(accent, spec.accent2, 0.45f),
            bg = spec.bg.map { mix(it, wall, if (spec.dark) 0.16f else 0.30f) }
        )
    }

    /** A random theme id from the whole catalog, optionally in one brightness. */
    fun shuffleId(dark: Boolean? = null, exclude: String = ""): String {
        val pool = allFamilies.filter { dark == null || it.dark == dark }
        repeat(12) {
            val id = pool.random().key + "_" + palettes.random().key
            if (id != exclude) return id
        }
        return pool.first().key + "_" + palettes.first().key
    }

    private fun build(f: ThemeFamily, p: Palette): ThemeSpec {
        val base = basesByKey.getValue(f.key)
        val a = Color(p.accent)
        val a2 = Color(p.accent2)
        val w = Color.White
        val k = Color.Black
        val ink = Color(0xFF151C2C)
        val cats = if (base.mono) Cat.values().associateWith { a }
        else CategoryColors.mapValues { mix(it.value, a, 0.18f) }
        val id = f.key + "_" + p.key
        val name = f.label + (if (f.dark) " Night" else " Day") + " · " + p.name
        val accent = if (f.dark) mix(a, w, 0.35f) else mix(a, ink, 0.10f)
        val accent2 = if (f.dark) mix(a2, w, 0.30f) else mix(a2, ink, 0.06f)

        val bg: List<Color>
        val solid: Color
        val card: Color
        val border: Color
        val text: Color
        val sub: Color
        if (f.dark) {
            val deep = when (base.group) {
                "amoled" -> k
                "neon", "cyber" -> Color(0xFF070B1C)
                "royal" -> Color(0xFF170D26)
                "nature" -> mix(a, Color(0xFF0A1F16), 0.82f)
                "minimal", "material" -> Color(0xFF14161A)
                "pastel", "playful" -> mix(a, Color(0xFF1B1626), 0.78f)
                else -> mix(a, k, 0.84f)
            }
            bg = if (base.group == "amoled") listOf(k, k, mix(a, k, 0.92f))
            else listOf(deep, mix(a2, deep, 0.72f), mix(a, deep, 0.66f))
            solid = when (base.group) {
                "amoled" -> Color(0xFF0B0B0D)
                "minimal" -> Color(0xFF1C1F26)
                else -> mix(deep, w, 0.07f)
            }
            card = solid.copy(alpha = if (base.group == "glass" || base.group == "gradient") 0.72f else 0.94f)
            border = if (base.glow) accent.copy(alpha = 0.55f) else w.copy(alpha = 0.14f)
            text = Color(0xFFF1F4FA)
            sub = Color(0xFFB4BFCD)
        } else {
            val pale = when (base.group) {
                "minimal" -> if (base.name == "Warm Cream" || base.name == "Ivory") Color(0xFFF8F1E3) else w
                "amoled" -> w
                "royal" -> Color(0xFFFBF3DF)
                "nature" -> mix(a, Color(0xFFEFF7EE), 0.86f)
                "pastel", "playful" -> mix(a, w, 0.86f)
                "neon", "cyber" -> mix(a, Color(0xFFF1EFFF), 0.84f)
                else -> mix(a, w, 0.88f)
            }
            bg = listOf(pale, mix(a2, w, 0.90f), mix(a, w, 0.82f))
            solid = when (base.group) {
                "minimal" -> if (base.name == "Warm Cream" || base.name == "Ivory") Color(0xFFFFFBF2) else w
                "royal" -> Color(0xFFFFF8E8)
                else -> mix(a, w, 0.965f)
            }
            card = w.copy(alpha = if (base.group == "glass" || base.group == "gradient") 0.62f else 0.94f)
            border = if (base.group == "royal") Color(0xFFF2C14E).copy(alpha = 0.65f) else w.copy(alpha = 0.9f)
            text = ink
            sub = Color(0xFF5B6478)
        }
        return ThemeSpec(
            id, name, f.style, f.key, p, f.dark, bg, accent, accent2, card, border,
            text, sub, solid, base.glow, cats, f.design
        )
    }
}
