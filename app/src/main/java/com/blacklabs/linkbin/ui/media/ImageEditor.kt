package com.blacklabs.linkbin.ui.media

import android.graphics.Bitmap
import android.graphics.RectF
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.blacklabs.linkbin.VaultViewModel
import com.blacklabs.linkbin.data.FileEntity
import com.blacklabs.linkbin.media.FilterPresets
import com.blacklabs.linkbin.media.ImageEdit
import com.blacklabs.linkbin.media.ImageOps
import com.blacklabs.linkbin.office.OfficePdf
import com.blacklabs.linkbin.ui.common.MarkupState
import com.blacklabs.linkbin.ui.common.MarkupSurface
import com.blacklabs.linkbin.ui.common.MarkupTools
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs

private val Params = listOf(
    "brightness" to "Brightness", "contrast" to "Contrast", "saturation" to "Saturation", "warmth" to "Warmth",
    "tint" to "Tint", "highlights" to "Highlights", "shadows" to "Shadows", "vignette" to "Vignette"
)

private fun ImageEdit.get(k: String) = when (k) {
    "brightness" -> brightness; "contrast" -> contrast; "saturation" -> saturation; "warmth" -> warmth
    "tint" -> tint; "highlights" -> highlights; "shadows" -> shadows; else -> vignette
}

private fun ImageEdit.set(k: String, v: Float) = when (k) {
    "brightness" -> copy(brightness = v); "contrast" -> copy(contrast = v); "saturation" -> copy(saturation = v); "warmth" -> copy(warmth = v)
    "tint" -> copy(tint = v); "highlights" -> copy(highlights = v); "shadows" -> copy(shadows = v); else -> copy(vignette = v)
}

/** Photo editor in the spirit of Google Photos: crop & rotate, adjust, filters, draw and text. Saves a copy or replaces the photo. */
@Composable
fun ImageEditor(vm: VaultViewModel, file: FileEntity, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val co = rememberCoroutineScope()
    val cs = MaterialTheme.colorScheme
    var base by remember { mutableStateOf<Bitmap?>(null) }
    var edit by remember { mutableStateOf(ImageEdit()) }
    var savedLook by remember { mutableStateOf<ImageEdit?>(null) }
    var original by remember { mutableStateOf(false) }
    var tab by remember { mutableStateOf("crop") }
    var param by remember { mutableStateOf("brightness") }
    var aspect by remember { mutableStateOf(0f) }    // 0 = free
    var saving by remember { mutableStateOf(false) }
    var saveMenu by remember { mutableStateOf(false) }
    val markup = remember { MarkupState() }

    LaunchedEffect(file.id) { base = withContext(Dispatchers.IO) { OfficePdf.loadUpright(File(file.path), 1440) } }
    BackHandler { onClose() }

    val b = base
    val geo by produceState<ImageBitmap?>(null, b, edit.rotate90, edit.flipH, edit.flipV, edit.straighten) {
        if (b != null) { delay(30); value = withContext(Dispatchers.Default) { ImageOps.geometry(b, edit).asImageBitmap() } }
    }
    val full by produceState<ImageBitmap?>(null, b, edit) {
        if (b != null) { delay(60); value = withContext(Dispatchers.Default) { ImageOps.apply(b, edit).asImageBitmap() } }
    }
    val thumbs by produceState<Map<String, ImageBitmap>>(emptyMap(), b) {
        if (b != null) value = withContext(Dispatchers.Default) {
            val small = ImageOps.scaled(b, 160)
            FilterPresets.associate { it.key to ImageOps.color(small, ImageEdit(filter = it.key)).asImageBitmap() }
        }
    }

    fun save(replace: Boolean) {
        saving = true
        co.launch {
            try {
                val out = withContext(Dispatchers.Default) {
                    val src = OfficePdf.loadUpright(File(file.path), 4096) ?: throw IllegalStateException()
                    val res = ImageOps.apply(src, edit)
                    val mutable = if (res.isMutable) res else res.copy(Bitmap.Config.ARGB_8888, true)
                    if (!markup.isEmpty) markup.renderOnto(mutable)
                    val png = file.name.endsWith(".png", true)
                    val f = File(ctx.cacheDir, file.name.substringBeforeLast('.') + " (edited)" + if (png) ".png" else ".jpg")
                    f.outputStream().use { mutable.compress(if (png) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG, 95, it) }
                    f
                }
                if (replace) {
                    withContext(Dispatchers.IO) { out.copyTo(File(file.path), true); out.delete() }
                    vm.fileChanged(file); vm.say("Photo saved")
                } else vm.addToLibrary(out, out.name, if (out.name.endsWith(".png")) "image/png" else "image/jpeg", file.folderId, move = true, message = "Saved a copy in LinkBin")
                onClose()
            } catch (e: Throwable) { vm.say("Could not save the photo") }
            saving = false
        }
    }

    Column(Modifier.fillMaxSize().background(Color(0xFF111316)).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().background(androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(Color(0xFF14161A), Color(0xFF0B0B0D)))).padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onClose) { Text("Cancel", color = Color.White) }
            Box(Modifier.weight(1f)) { Pill(if (original) "After" else "Before", original) { original = !original } }
            TextButton(onClick = { edit = ImageEdit(); markup.clear(); aspect = 0f }) { Text("Reset", color = Color.White) }
            Box {
                Button(onClick = { saveMenu = true }, enabled = !saving && b != null) { Text(if (saving) "Saving…" else "Save") }
                DropdownMenu(saveMenu, { saveMenu = false }) {
                    DropdownMenuItem(text = { Text("Save as copy") }, onClick = { saveMenu = false; save(false) })
                    DropdownMenuItem(text = { Text("Replace original") }, onClick = { saveMenu = false; save(true) })
                }
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth().padding(12.dp), contentAlignment = Alignment.Center) {
            when {
                b == null -> CircularProgressIndicator()
                original -> Image(b.asImageBitmap(), "Original", Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                tab == "crop" -> geo?.let { g -> CropBox(g, edit.crop, aspect) { edit = edit.copy(crop = it) } }
                tab == "markup" -> full?.let { MarkupSurface(it, markup, Modifier.fillMaxSize()) }
                else -> full?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit) }
            }
        }
        // tool panel
        Column(Modifier.fillMaxWidth().background(Color(0xFF16171B)).padding(vertical = 8.dp)) {
            when (tab) {
                "crop" -> {
                    LazyRow(contentPadding = PaddingValues(horizontal = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item { Pill("⟲ Left") { edit = edit.copy(rotate90 = (edit.rotate90 + 270) % 360, crop = RectF(0f, 0f, 1f, 1f)) } }
                        item { Pill("⟳ Right") { edit = edit.copy(rotate90 = (edit.rotate90 + 90) % 360, crop = RectF(0f, 0f, 1f, 1f)) } }
                        item { Pill("⇋ Flip") { edit = edit.copy(flipH = !edit.flipH) } }
                        item { Pill("⇵ Flip") { edit = edit.copy(flipV = !edit.flipV) } }
                        items(listOf(0f to "Free", 1f to "1:1", 4f / 3f to "4:3", 3f / 4f to "3:4", 16f / 9f to "16:9", 9f / 16f to "9:16", 3f / 2f to "3:2", 2f / 3f to "2:3")) { (r, l) ->
                            Pill(l, aspect == r) {
                                aspect = r
                                val g = geo
                                if (r > 0f && g != null) {
                                    val imgR = g.width.toFloat() / g.height
                                    val w: Float; val h: Float
                                    if (r > imgR) { w = 1f; h = imgR / r } else { h = 1f; w = r / imgR }
                                    edit = edit.copy(crop = RectF((1f - w) / 2f, (1f - h) / 2f, (1f + w) / 2f, (1f + h) / 2f))
                                } else if (r == 0f) edit = edit.copy(crop = RectF(0f, 0f, 1f, 1f))
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Straighten ${edit.straighten.toInt()}°", color = Color.White, fontSize = 13.sp)
                        Slider(edit.straighten, { edit = edit.copy(straighten = if (abs(it) < 0.6f) 0f else it) }, valueRange = -45f..45f, modifier = Modifier.weight(1f).padding(start = 10.dp))
                    }
                }
                "adjust" -> {
                    LazyRow(contentPadding = PaddingValues(horizontal = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item { Pill("Save look") { savedLook = edit; vm.say("Look saved for this session") } }
                        if (savedLook != null) item { Pill("Recall look") {
                            edit = savedLook!!.copy(crop = edit.crop, rotate90 = edit.rotate90, flipH = edit.flipH,
                                flipV = edit.flipV, straighten = edit.straighten)
                        } }
                        item { Pill("Reset tone") { edit = Params.fold(edit) { state, param -> state.set(param.first, 0f) } } }
                        items(Params) { (k, l) -> Pill(l + if (edit.get(k) != 0f) " •" else "", param == k) { param = k } }
                    }
                    val range = if (param == "vignette") 0f..1f else -1f..1f
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("${(edit.get(param) * 100).toInt()}", color = Color.White, fontSize = 13.sp, modifier = Modifier.size(40.dp, 20.dp))
                        Slider(edit.get(param), { edit = edit.set(param, if (abs(it) < 0.02f) 0f else it) }, valueRange = range, modifier = Modifier.weight(1f))
                    }
                }
                "filters" -> LazyRow(contentPadding = PaddingValues(horizontal = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    item { Pill("Portrait") { edit = edit.copy(filter="warm", shadows=.25f, highlights=-.2f, contrast=.08f) } }
                    item { Pill("Low light") { edit = edit.copy(filter="none", shadows=.55f, brightness=.16f, contrast=.10f) } }
                    item { Pill("Print") { edit = edit.copy(filter="bw", brightness=.2f, contrast=.55f, shadows=.1f) } }
                    items(FilterPresets) { f ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { edit = edit.copy(filter = f.key) }) {
                            val t = thumbs[f.key]
                            Box(
                                Modifier.size(68.dp).clip(RoundedCornerShape(12.dp)).background(Color.DarkGray)
                                    .border(if (edit.filter == f.key) 3.dp else 0.dp, cs.primary, RoundedCornerShape(12.dp))
                            ) { if (t != null) Image(t, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                            Text(f.label, color = Color.White, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
                        }
                    }
                }
                "markup" -> MarkupTools(markup, Modifier.fillMaxWidth())
            }
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                listOf("crop" to "Crop & rotate", "adjust" to "Adjust", "filters" to "Filters", "markup" to "Draw & text").forEach { (k, l) ->
                    Text(
                        l, Modifier.clip(RoundedCornerShape(14.dp)).background(if (tab == k) cs.primary else Color.Transparent)
                            .clickable { tab = k }.padding(horizontal = 12.dp, vertical = 8.dp),
                        color = if (tab == k) cs.onPrimary else Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

@Composable
fun Pill(label: String, selected: Boolean = false, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Text(
        label,
        Modifier.clip(RoundedCornerShape(12.dp)).background(if (selected) Color(0xFF8CEAD9) else Color(0xFF252F41)).clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        color = if (selected) Color(0xFF102843) else Color.White, fontSize = 13.sp
    )
}

/** Picture with a crop frame you can drag by its corners or move. */
@Composable
private fun CropBox(img: ImageBitmap, rect: RectF, aspect: Float, onChange: (RectF) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val ratio = img.width.toFloat() / img.height
        Box(Modifier.aspectRatio(ratio, matchHeightConstraintsFirst = maxWidth / maxHeight > ratio)) {
            Image(img, null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
            var drag by remember { mutableStateOf("") }
            val cur by androidx.compose.runtime.rememberUpdatedState(rect)
            Canvas(
                Modifier.fillMaxSize().pointerInput(aspect, ratio) {
                    detectDragGestures(
                        onDragStart = { o ->
                            val r = cur
                            val x = o.x / size.width; val y = o.y / size.height
                            val near = 0.08f
                            drag = when {
                                abs(x - r.left) < near && abs(y - r.top) < near -> "tl"
                                abs(x - r.right) < near && abs(y - r.top) < near -> "tr"
                                abs(x - r.left) < near && abs(y - r.bottom) < near -> "bl"
                                abs(x - r.right) < near && abs(y - r.bottom) < near -> "br"
                                x in r.left..r.right && y in r.top..r.bottom -> "move"
                                else -> ""
                            }
                        },
                        onDrag = { ch, d ->
                            ch.consume()
                            val dx = d.x / size.width; val dy = d.y / size.height
                            val r = RectF(cur)
                            val min = 0.08f
                            when (drag) {
                                "move" -> {
                                    val w = r.width(); val h = r.height()
                                    r.left = (r.left + dx).coerceIn(0f, 1f - w); r.top = (r.top + dy).coerceIn(0f, 1f - h)
                                    r.right = r.left + w; r.bottom = r.top + h
                                }
                                "tl" -> { r.left = (r.left + dx).coerceIn(0f, r.right - min); r.top = (r.top + dy).coerceIn(0f, r.bottom - min) }
                                "tr" -> { r.right = (r.right + dx).coerceIn(r.left + min, 1f); r.top = (r.top + dy).coerceIn(0f, r.bottom - min) }
                                "bl" -> { r.left = (r.left + dx).coerceIn(0f, r.right - min); r.bottom = (r.bottom + dy).coerceIn(r.top + min, 1f) }
                                "br" -> { r.right = (r.right + dx).coerceIn(r.left + min, 1f); r.bottom = (r.bottom + dy).coerceIn(r.top + min, 1f) }
                            }
                            if (aspect > 0f && drag != "move" && drag.isNotEmpty()) {
                                // keep the chosen shape: height follows width
                                val wantH = r.width() * ratio / aspect
                                if (drag.startsWith("t")) r.top = (r.bottom - wantH).coerceAtLeast(0f) else r.bottom = (r.top + wantH).coerceAtMost(1f)
                            }
                            onChange(r)
                        },
                        onDragEnd = { drag = "" }
                    )
                }
            ) {
                val l = rect.left * size.width; val t = rect.top * size.height
                val r = rect.right * size.width; val bt = rect.bottom * size.height
                val shade = Color(0x99000000)
                drawRect(shade, Offset.Zero, Size(size.width, t))
                drawRect(shade, Offset(0f, bt), Size(size.width, size.height - bt))
                drawRect(shade, Offset(0f, t), Size(l, bt - t))
                drawRect(shade, Offset(r, t), Size(size.width - r, bt - t))
                drawRect(Color.White, Offset(l, t), Size(r - l, bt - t), style = Stroke(2.dp.toPx()))
                for (k in 1..2) {
                    drawLine(Color.White.copy(alpha = 0.5f), Offset(l + (r - l) * k / 3f, t), Offset(l + (r - l) * k / 3f, bt), 1f)
                    drawLine(Color.White.copy(alpha = 0.5f), Offset(l, t + (bt - t) * k / 3f), Offset(r, t + (bt - t) * k / 3f), 1f)
                }
                val hl = 18.dp.toPx(); val sw = 4.dp.toPx()
                listOf(Offset(l, t) to Offset(1f, 1f), Offset(r, t) to Offset(-1f, 1f), Offset(l, bt) to Offset(1f, -1f), Offset(r, bt) to Offset(-1f, -1f)).forEach { (p, dir) ->
                    drawLine(Color.White, p, Offset(p.x + hl * dir.x, p.y), sw)
                    drawLine(Color.White, p, Offset(p.x, p.y + hl * dir.y), sw)
                }
            }
        }
    }
}
