package com.blacklabs.linkbin.ui.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.blacklabs.linkbin.media.ImageOps
import com.blacklabs.linkbin.media.typefaceFor
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * One thing placed on a photo: text, sticker, shape, brush stroke, mosaic/blur brush or heal spot.
 * Positions and sizes are fractions of the picture, so they render the same at any resolution.
 */
class PhotoElement(val kind: String) {
    var text by mutableStateOf("")
    var emoji by mutableStateOf("")
    var iconKey by mutableStateOf("")
    var imagePath by mutableStateOf("")
    var shape by mutableStateOf("rect")          // rect, circle, line, arrow, triangle, star
    var x by mutableFloatStateOf(0.5f)
    var y by mutableFloatStateOf(0.5f)
    var scale by mutableFloatStateOf(1f)
    var rotation by mutableFloatStateOf(0f)
    var opacity by mutableFloatStateOf(1f)
    var color by mutableIntStateOf(0xFFFFFFFF.toInt())
    var fontKey by mutableStateOf("sans-bold")
    var textSize by mutableFloatStateOf(0.07f)   // fraction of picture width
    var strokeColor by mutableIntStateOf(0)
    var strokeWidth by mutableFloatStateOf(0f)   // fraction of picture width
    var bgColor by mutableIntStateOf(0)
    var shadow by mutableStateOf(true)
    var filled by mutableStateOf(false)
    var brushWidth by mutableFloatStateOf(0.012f) // fraction of picture width
    var eraser by mutableStateOf(false)
    val points: SnapshotStateList<Offset> = mutableStateListOf()

    fun copy(): PhotoElement {
        val e = PhotoElement(kind)
        e.text = text; e.emoji = emoji; e.iconKey = iconKey; e.imagePath = imagePath; e.shape = shape
        e.x = x; e.y = y; e.scale = scale; e.rotation = rotation; e.opacity = opacity; e.color = color
        e.fontKey = fontKey; e.textSize = textSize; e.strokeColor = strokeColor; e.strokeWidth = strokeWidth
        e.bgColor = bgColor; e.shadow = shadow; e.filled = filled; e.brushWidth = brushWidth; e.eraser = eraser
        e.points.addAll(points)
        return e
    }
}

val StickerEmojis = listOf(
    "😀", "😂", "😍", "😎", "🤔", "😴", "🥳", "😭", "🔥", "⭐", "❤️", "💯", "👍", "👏", "🙏", "💪",
    "🎉", "🎂", "🌸", "🌈", "☀️", "🌙", "🍕", "☕", "⚽", "🎵", "✈️", "🚗", "🐶", "🐱", "🦋", "🌍"
)

object PhotoRender {

    fun stickerBitmap(ctx: Context, e: PhotoElement): Bitmap? = when {
        e.imagePath.isNotEmpty() -> try {
            BitmapFactory.decodeFile(e.imagePath, BitmapFactory.Options().apply { inSampleSize = 2 })
        } catch (ex: Exception) { null }
        e.iconKey.isNotEmpty() -> try {
            ctx.assets.open("icons/${e.iconKey}.webp").use { BitmapFactory.decodeStream(it) }
        } catch (ex: Exception) { null }
        e.emoji.isNotEmpty() -> {
            val size = 384
            val b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = size * 0.78f; textAlign = Paint.Align.CENTER }
            Canvas(b).drawText(e.emoji, size / 2f, size * 0.82f, p)
            b
        }
        else -> null
    }

    /**
     * Draws [elements] onto [target] (must be mutable). [source] is the picture before elements,
     * used as the sample for mosaic, blur-brush and heal. Brush strokes go through a transparent
     * layer so the eraser only removes ink, never the photo.
     */
    fun render(ctx: Context, target: Bitmap, source: Bitmap, elements: List<PhotoElement>) {
        val w = target.width.toFloat(); val h = target.height.toFloat()
        val c = Canvas(target)
        var layer: Bitmap? = null
        var layerCanvas: Canvas? = null
        fun flushLayer() {
            layer?.let { c.drawBitmap(it, 0f, 0f, null); it.recycle() }
            layer = null; layerCanvas = null
        }
        for (e in elements) {
            if (e.kind == "stroke") {
                if (layer == null) {
                    layer = Bitmap.createBitmap(target.width, target.height, Bitmap.Config.ARGB_8888)
                    layerCanvas = Canvas(layer!!)
                }
                drawStroke(layerCanvas!!, e, w, h)
                continue
            }
            flushLayer()
            when (e.kind) {
                "text" -> drawText(c, e, w, h)
                "sticker" -> stickerBitmap(ctx, e)?.let { bmp ->
                    val dw = w * 0.34f * e.scale
                    val dh = dw * bmp.height / bmp.width
                    c.save()
                    c.translate(e.x * w, e.y * h); c.rotate(e.rotation)
                    val p = Paint(Paint.FILTER_BITMAP_FLAG).apply { alpha = (e.opacity * 255).toInt() }
                    c.drawBitmap(bmp, Rect(0, 0, bmp.width, bmp.height), RectF(-dw / 2, -dh / 2, dw / 2, dh / 2), p)
                    c.restore()
                    bmp.recycle()
                }
                "shape" -> drawShape(c, e, w, h)
                "mosaic" -> maskedBrush(c, e, w, h, ImageOps.pixelate(source, 36))
                "blurbrush" -> maskedBrush(c, e, w, h, ImageOps.boxBlur(source, 0.92f))
                "heal" -> heal(c, e, w, h, source)
            }
        }
        flushLayer()
    }

    private fun strokePath(points: List<Offset>, w: Float, h: Float): Path {
        val path = Path()
        points.forEachIndexed { i, o ->
            if (i == 0) path.moveTo(o.x * w, o.y * h) else path.lineTo(o.x * w, o.y * h)
        }
        if (points.size == 1) path.lineTo(points[0].x * w + 0.1f, points[0].y * h)
        return path
    }

    private fun drawStroke(c: Canvas, e: PhotoElement, w: Float, h: Float) {
        if (e.points.isEmpty()) return
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
            strokeWidth = e.brushWidth * w
            if (e.eraser) xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
            else color = e.color
            alpha = if (e.eraser) 255 else (e.opacity * 255).toInt()
        }
        c.drawPath(strokePath(e.points, w, h), p)
    }

    /** Paints [overlay] only where the brush went (mosaic / blur brush). */
    private fun maskedBrush(c: Canvas, e: PhotoElement, w: Float, h: Float, overlay: Bitmap) {
        if (e.points.isEmpty()) { overlay.recycle(); return }
        val saved = c.saveLayer(null, null)
        c.drawBitmap(overlay, Rect(0, 0, overlay.width, overlay.height), RectF(0f, 0f, w, h), Paint(Paint.FILTER_BITMAP_FLAG))
        val mask = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
            strokeWidth = e.brushWidth * w; color = 0xFFFFFFFF.toInt()
            xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
        }
        c.drawPath(strokePath(e.points, w, h), mask)
        c.restoreToCount(saved)
        overlay.recycle()
    }

    /** Spot heal: blends a patch sampled from just above each spot over the spot itself. */
    private fun heal(c: Canvas, e: PhotoElement, w: Float, h: Float, source: Bitmap) {
        val r = e.brushWidth * w * 1.6f
        if (r < 2f) return
        for (o in e.points) {
            val cx = o.x * w; val cy = o.y * h
            val sx = cx.coerceIn(r, w - r)
            val sy = (cy - r * 3.2f).coerceIn(r, h - r)
            val srcRect = Rect(
                ((sx - r) / w * source.width).toInt().coerceIn(0, source.width - 1),
                ((sy - r) / h * source.height).toInt().coerceIn(0, source.height - 1),
                ((sx + r) / w * source.width).toInt().coerceIn(1, source.width),
                ((sy + r) / h * source.height).toInt().coerceIn(1, source.height)
            )
            if (srcRect.width() < 2 || srcRect.height() < 2) continue
            c.save()
            val clip = Path().apply { addCircle(cx, cy, r, Path.Direction.CW) }
            c.clipPath(clip)
            val p = Paint(Paint.FILTER_BITMAP_FLAG).apply { alpha = 225 }
            c.drawBitmap(source, srcRect, RectF(cx - r, cy - r, cx + r, cy + r), p)
            c.restore()
        }
    }

    private fun drawText(c: Canvas, e: PhotoElement, w: Float, h: Float) {
        val sizePx = e.textSize * w * e.scale
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = typefaceFor(e.fontKey); textSize = sizePx; color = e.color
            alpha = (e.opacity * 255).toInt()
            if (e.shadow) setShadowLayer(sizePx * 0.08f, 2f, 3f, 0xAA000000.toInt())
        }
        val lines = e.text.ifBlank { " " }.split('\n')
        val textW = lines.maxOf { paint.measureText(it) }
        val lineH = sizePx * 1.25f
        val textH = lineH * lines.size
        c.save()
        c.translate(e.x * w, e.y * h); c.rotate(e.rotation)
        if (e.bgColor != 0) {
            val pad = sizePx * 0.35f
            val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = e.bgColor; alpha = (e.opacity * 255).toInt() }
            c.drawRoundRect(-textW / 2 - pad, -textH / 2 - pad * 0.6f, textW / 2 + pad, textH / 2 + pad * 0.6f, 18f, 18f, bg)
        }
        lines.forEachIndexed { i, line ->
            val x = -paint.measureText(line) / 2f
            val y = -textH / 2 + sizePx * 0.9f + i * lineH
            if (e.strokeWidth > 0f && e.strokeColor != 0) {
                val sp = Paint(paint).apply {
                    style = Paint.Style.STROKE; strokeWidth = e.strokeWidth * w; color = e.strokeColor; clearShadowLayer()
                }
                c.drawText(line, x, y, sp)
            }
            c.drawText(line, x, y, paint)
        }
        c.restore()
    }

    private fun drawShape(c: Canvas, e: PhotoElement, w: Float, h: Float) {
        val size = w * 0.3f * e.scale
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = e.color; alpha = (e.opacity * 255).toInt()
            style = if (e.filled) Paint.Style.FILL else Paint.Style.STROKE
            strokeWidth = max(2f, e.brushWidth * w); strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
        }
        c.save()
        c.translate(e.x * w, e.y * h); c.rotate(e.rotation)
        val half = size / 2
        when (e.shape) {
            "circle" -> c.drawOval(RectF(-half, -half * 0.75f, half, half * 0.75f), p)
            "line" -> c.drawLine(-half, 0f, half, 0f, p)
            "arrow" -> {
                c.drawLine(-half, 0f, half, 0f, p)
                val head = size * 0.18f
                c.drawLine(half, 0f, half - head, -head * 0.6f, p)
                c.drawLine(half, 0f, half - head, head * 0.6f, p)
            }
            "triangle" -> {
                val path = Path().apply { moveTo(0f, -half); lineTo(half, half); lineTo(-half, half); close() }
                c.drawPath(path, p)
            }
            "star" -> {
                val path = Path()
                for (i in 0 until 10) {
                    val r = if (i % 2 == 0) half else half * 0.45f
                    val a = -Math.PI / 2 + i * Math.PI / 5
                    val px = (r * cos(a)).toFloat(); val py = (r * sin(a)).toFloat()
                    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                path.close(); c.drawPath(path, p)
            }
            else -> c.drawRoundRect(RectF(-half, -half * 0.7f, half, half * 0.7f), 16f, 16f, p)
        }
        c.restore()
    }

    /** Grid collage: each picture centre-cropped into its cell. */
    fun collage(bitmaps: List<Bitmap>, cols: Int, spacingFraction: Float, bgColor: Int, maxSide: Int = 2048): Bitmap {
        val n = bitmaps.size.coerceAtLeast(1)
        val c = cols.coerceIn(1, n)
        val rows = (n + c - 1) / c
        val cell = maxSide / max(c, rows)
        val gap = (spacingFraction * cell).toInt()
        val outW = cell * c + gap * (c + 1)
        val outH = cell * rows + gap * (rows + 1)
        val out = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(bgColor)
        bitmaps.forEachIndexed { i, bmp ->
            val col = i % c; val row = i / c
            val dx = gap + col * (cell + gap); val dy = gap + row * (cell + gap)
            val scale = max(cell.toFloat() / bmp.width, cell.toFloat() / bmp.height)
            val sw = (cell / scale).toInt().coerceIn(1, bmp.width)
            val sh = (cell / scale).toInt().coerceIn(1, bmp.height)
            val sx = (bmp.width - sw) / 2; val sy = (bmp.height - sh) / 2
            canvas.drawBitmap(bmp, Rect(sx, sy, sx + sw, sy + sh), Rect(dx, dy, dx + cell, dy + cell), Paint(Paint.FILTER_BITMAP_FLAG))
        }
        return out
    }
}

/**
 * The editors' own light theme. Video and photo editing always open on this
 * bright, premium surface — whatever theme the rest of LinkBin is wearing —
 * so the picture, not the chrome, carries the colour. There is no editor
 * theme toggle; if one is ever added, it should switch this wrapper.
 */
object EditorLight {
    val Bg = Color(0xFFF4F6F8)          // page behind the stage
    val Stage = Color(0xFFE8EDF1)       // mat around the picture
    val Panel = Color(0xFFFFFFFF)       // tool sheets / bars
    val Card = Color(0xFFF0F3F6)        // inset cards & tiles
    val Chip = Color(0xFFEDF1F4)        // unselected pills
    val Ink = Color(0xFF151A20)         // primary text
    val Muted = Color(0xFF68727E)       // secondary text
    val Hairline = Color(0xFFE1E7EC)    // dividers & borders
    val Accent = Color(0xFF0B7A75)      // LinkBin teal
    val AccentSoft = Color(0xFFDFF2EF)  // selected tool wash
    val OnAccent = Color(0xFFFFFFFF)
    val Playhead = Color(0xFFE5484D)
    val OverlayChip = Color(0xFFE9E4FA) // text/sticker track
    val MusicChip = Color(0xFFDCEEFF)   // music track
    val VoiceChip = Color(0xFFFFE1E8)   // voiceover track
}

@Composable
fun EditorLightTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = EditorLight.Accent,
            onPrimary = EditorLight.OnAccent,
            primaryContainer = EditorLight.AccentSoft,
            onPrimaryContainer = EditorLight.Ink,
            secondary = EditorLight.Accent,
            onSecondary = EditorLight.OnAccent,
            background = EditorLight.Bg,
            onBackground = EditorLight.Ink,
            surface = EditorLight.Panel,
            onSurface = EditorLight.Ink,
            surfaceVariant = EditorLight.Card,
            onSurfaceVariant = EditorLight.Muted,
            outline = EditorLight.Hairline,
            outlineVariant = EditorLight.Hairline
        ),
        content = content
    )
}


// ---- shared CapCut-class editor chrome (photo + video) ---------------------
// Layout rules both editors follow: clean top bar (close / undo / redo /
// export), canvas centred on the stage, a horizontally scrollable tool rail
// whose items size to their label (never a fixed width that clips at large
// font scales), and one tool panel at a time above the rail. Panels scroll
// internally, so large fonts grow the content, not the clipping.

data class EditorTool(val key: String, val icon: String, val label: String)

/** Round 40dp top-bar / panel button. Disabled state is visibly dimmed and inert. */
@Composable
fun EditorIconButton(glyph: String, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        Modifier.size(40.dp).clip(RoundedCornerShape(20.dp))
            .background(EditorLight.Chip)
            .border(1.dp, EditorLight.Hairline, RoundedCornerShape(20.dp))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            glyph, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, softWrap = false,
            color = if (enabled) EditorLight.Ink else EditorLight.Muted.copy(alpha = 0.45f)
        )
    }
}

/** Panel header: back to the tool root, the tool's name, and Done (also root). */
@Composable
fun EditorPanelHeader(title: String, onBack: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        EditorIconButton("‹") { onBack() }
        Text(
            title, color = EditorLight.Ink, fontSize = 15.sp, fontWeight = FontWeight.Bold,
            softWrap = false, modifier = Modifier.weight(1f).padding(horizontal = 10.dp)
        )
        Text(
            "Done", color = EditorLight.OnAccent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
            softWrap = false,
            modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(EditorLight.Accent)
                .clickable { onBack() }.padding(horizontal = 16.dp, vertical = 9.dp)
        )
    }
}

/** Scrollable tool rail: every tool reachable, labels never clipped. */
@Composable
fun EditorToolRail(tools: List<EditorTool>, selected: String, onSelect: (String) -> Unit) {
    LazyRow(
        Modifier.fillMaxWidth().background(EditorLight.Panel).padding(vertical = 6.dp),
        contentPadding = PaddingValues(horizontal = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        items(tools) { tool ->
            val isSelected = selected == tool.key
            Column(
                Modifier.widthIn(min = 64.dp).clip(RoundedCornerShape(16.dp))
                    .background(if (isSelected) EditorLight.AccentSoft else Color.Transparent)
                    .clickable { onSelect(tool.key) }
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    tool.icon, fontSize = 18.sp, softWrap = false,
                    color = if (isSelected) EditorLight.Accent else EditorLight.Muted
                )
                Text(
                    tool.label, fontSize = 11.sp, softWrap = false,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    color = if (isSelected) EditorLight.Accent else EditorLight.Muted
                )
            }
        }
    }
}

/**
 * One adjustment slider: label and value on their own row, slider full width
 * underneath — nothing shares a fixed-width row, so large fonts wrap/scroll
 * instead of squeezing the track. [onStart] fires once per drag (history).
 */
@Composable
fun EditorSlider(
    label: String, value: Float, range: ClosedFloatingPointRange<Float>,
    valueText: String = String.format(java.util.Locale.US, "%.2f", value),
    onStart: () -> Unit = {}, onChange: (Float) -> Unit, onFinish: () -> Unit = {}
) {
    var started by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(label, color = EditorLight.Ink, fontSize = 12.sp, fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f))
            Text(valueText, color = EditorLight.Muted, fontSize = 11.sp, softWrap = false)
        }
        Slider(
            value.coerceIn(range.start, range.endInclusive),
            { if (!started) { started = true; onStart() }; onChange(it) },
            valueRange = range, modifier = Modifier.fillMaxWidth().heightIn(min = 32.dp),
            onValueChangeFinished = { started = false; onFinish() }
        )
    }
}
