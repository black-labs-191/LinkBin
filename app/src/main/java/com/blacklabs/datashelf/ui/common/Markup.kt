package com.blacklabs.datashelf.ui.common

import android.graphics.Bitmap
import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** A pen / highlighter line. Points and width are fractions of the picture size, so they fit any resolution. */
class MarkStroke(val points: List<Offset>, val color: Color, val width: Float, val highlighter: Boolean)

/** A piece of text placed on the picture. */
class MarkText(val at: Offset, val text: String, val color: Color, val size: Float)

class MarkupState {
    val strokes: SnapshotStateList<MarkStroke> = mutableStateListOf()
    val texts: SnapshotStateList<MarkText> = mutableStateListOf()
    private val order = ArrayList<Any>()
    var tool by mutableStateOf("pen")       // pen, marker, text, none
    var color by mutableStateOf(Color(0xFFE5484D))
    var width by mutableStateOf(0.008f)
    val isEmpty get() = strokes.isEmpty() && texts.isEmpty()

    fun add(s: MarkStroke) { strokes.add(s); order.add(s) }
    fun add(t: MarkText) { texts.add(t); order.add(t) }
    fun undo() {
        val last = order.removeLastOrNull() ?: return
        if (last is MarkStroke) strokes.remove(last) else if (last is MarkText) texts.remove(last)
    }
    fun clear() { strokes.clear(); texts.clear(); order.clear() }

    /** Draws everything onto a bitmap of the picture's real size. */
    fun renderOnto(bmp: Bitmap) {
        val c = android.graphics.Canvas(bmp)
        val w = bmp.width.toFloat(); val h = bmp.height.toFloat()
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
        for (s in strokes) {
            p.color = s.color.copy(alpha = if (s.highlighter) 0.38f else 1f).toArgb()
            p.strokeWidth = s.width * w * (if (s.highlighter) 3f else 1f)
            val path = android.graphics.Path()
            s.points.forEachIndexed { i, o -> if (i == 0) path.moveTo(o.x * w, o.y * h) else path.lineTo(o.x * w, o.y * h) }
            if (s.points.size == 1) path.lineTo(s.points[0].x * w + 0.1f, s.points[0].y * h)
            c.drawPath(path, p)
        }
        val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply { isFakeBoldText = true }
        for (t in texts) {
            tp.color = t.color.toArgb(); tp.textSize = t.size * w
            var y = t.at.y * h
            t.text.split('\n').forEach { line -> c.drawText(line, t.at.x * w, y, tp); y += tp.textSize * 1.2f }
        }
    }
}

val MarkColors = listOf(
    Color(0xFFE5484D), Color(0xFFF76B15), Color(0xFFFFD600), Color(0xFF2E9E5B), Color(0xFF12857A),
    Color(0xFF1E6BD6), Color(0xFF8259DC), Color(0xFFD6336C), Color.Black, Color.White
)

/**
 * Shows a picture and lets you draw / write on it. The picture keeps its proportions; marks are
 * stored relative to it.
 */
@Composable
fun MarkupSurface(image: ImageBitmap, state: MarkupState, modifier: Modifier = Modifier) {
    var live by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var askText by remember { mutableStateOf<Offset?>(null) }
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val ratio = image.width.toFloat() / image.height
        Box(Modifier.aspectRatio(ratio, matchHeightConstraintsFirst = maxWidth / maxHeight > ratio)) {
            Image(image, null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
            Canvas(
                Modifier.fillMaxSize()
                    .pointerInput(state.tool) {
                        if (state.tool == "pen" || state.tool == "marker") {
                            detectDragGestures(
                                onDragStart = { o -> live = listOf(Offset(o.x / size.width, o.y / size.height)) },
                                onDrag = { ch, _ -> live = live + Offset(ch.position.x / size.width, ch.position.y / size.height); ch.consume() },
                                onDragEnd = { if (live.isNotEmpty()) state.add(MarkStroke(live, state.color, state.width, state.tool == "marker")); live = emptyList() },
                                onDragCancel = { live = emptyList() }
                            )
                        }
                    }
                    .pointerInput(state.tool) {
                        if (state.tool == "text") detectTapGestures { o -> askText = Offset(o.x / size.width, o.y / size.height) }
                        else if (state.tool == "pen" || state.tool == "marker") detectTapGestures { o -> state.add(MarkStroke(listOf(Offset(o.x / size.width, o.y / size.height)), state.color, state.width, state.tool == "marker")) }
                    }
            ) {
                val w = size.width; val h = size.height
                fun drawS(pts: List<Offset>, color: Color, width: Float, hl: Boolean) {
                    if (pts.isEmpty()) return
                    val path = Path()
                    pts.forEachIndexed { i, o -> if (i == 0) path.moveTo(o.x * w, o.y * h) else path.lineTo(o.x * w, o.y * h) }
                    if (pts.size == 1) path.lineTo(pts[0].x * w + 0.1f, pts[0].y * h)
                    drawPath(path, color.copy(alpha = if (hl) 0.38f else 1f), style = Stroke(width * w * (if (hl) 3f else 1f), cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
                state.strokes.forEach { drawS(it.points, it.color, it.width, it.highlighter) }
                drawS(live, state.color, state.width, state.tool == "marker")
                drawIntoCanvas { c ->
                    val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply { isFakeBoldText = true }
                    state.texts.forEach { t ->
                        tp.color = t.color.toArgb(); tp.textSize = t.size * w
                        var y = t.at.y * h
                        t.text.split('\n').forEach { line -> c.nativeCanvas.drawText(line, t.at.x * w, y, tp); y += tp.textSize * 1.2f }
                    }
                }
            }
        }
    }
    askText?.let { at ->
        var txt by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { askText = null },
            title = { Text("Add text") },
            text = { OutlinedTextField(txt, { txt = it }, label = { Text("Text") }) },
            confirmButton = { TextButton(onClick = { if (txt.isNotBlank()) state.add(MarkText(at, txt, state.color, state.width * 5f)); askText = null }) { Text("Add") } },
            dismissButton = { TextButton(onClick = { askText = null }) { Text("Cancel") } }
        )
    }
}

/** Pen / marker / text / colour / size controls for MarkupSurface. */
@Composable
fun MarkupTools(state: MarkupState, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    androidx.compose.foundation.layout.Column(modifier) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            listOf("pen" to "✎ Pen", "marker" to "▮ Highlight", "text" to "T Text").forEach { (k, l) ->
                Text(
                    l, Modifier.clip(RoundedCornerShape(12.dp)).background(if (state.tool == k) cs.primaryContainer else cs.surfaceContainerHigh)
                        .clickable { state.tool = k }.padding(horizontal = 12.dp, vertical = 8.dp),
                    fontWeight = if (state.tool == k) FontWeight.SemiBold else FontWeight.Normal, fontSize = 13.sp
                )
            }
            Text("↶ Undo", Modifier.clip(RoundedCornerShape(12.dp)).background(cs.surfaceContainerHigh).clickable { state.undo() }.padding(horizontal = 12.dp, vertical = 8.dp), fontSize = 13.sp)
        }
        LazyRow(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp)) {
            items(MarkColors) { c ->
                Box(
                    Modifier.size(30.dp).clip(CircleShape).background(c)
                        .border(if (state.color == c) 3.dp else 1.dp, if (state.color == c) cs.primary else Color(0x33000000), CircleShape)
                        .clickable { state.color = c }
                )
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Size", fontSize = 13.sp)
            Slider(state.width, { state.width = it }, valueRange = 0.002f..0.03f, modifier = Modifier.weight(1f).padding(start = 10.dp))
        }
    }
}
