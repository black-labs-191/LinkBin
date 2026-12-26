package com.blacklabs.linkbin.ui.media

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.RectF
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.blacklabs.linkbin.VaultViewModel
import com.blacklabs.linkbin.data.FileEntity
import com.blacklabs.linkbin.data.IconCatalog
import com.blacklabs.linkbin.media.FilterPresets
import com.blacklabs.linkbin.media.FontChoices
import com.blacklabs.linkbin.media.ImageEdit
import com.blacklabs.linkbin.media.ImageOps
import com.blacklabs.linkbin.media.VideoFx
import com.blacklabs.linkbin.office.OfficePdf
import com.blacklabs.linkbin.ui.common.AlertDialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToInt

private val Params = listOf(
    "brightness" to "Brightness", "contrast" to "Contrast", "saturation" to "Saturation",
    "exposure" to "Exposure", "highlights" to "Highlights", "shadows" to "Shadows",
    "warmth" to "Temperature", "tint" to "Tint", "sharpness" to "Sharpness", "blur" to "Blur",
    "vignette" to "Vignette", "grain" to "Grain", "fade" to "Fade"
)

private fun ImageEdit.get(k: String) = when (k) {
    "brightness" -> brightness; "contrast" -> contrast; "saturation" -> saturation; "warmth" -> warmth
    "tint" -> tint; "highlights" -> highlights; "shadows" -> shadows; "exposure" -> exposure
    "sharpness" -> sharpness; "blur" -> blur; "grain" -> grain; "fade" -> fade; else -> vignette
}

private fun ImageEdit.set(k: String, v: Float) = when (k) {
    "brightness" -> copy(brightness = v); "contrast" -> copy(contrast = v); "saturation" -> copy(saturation = v)
    "warmth" -> copy(warmth = v); "tint" -> copy(tint = v); "highlights" -> copy(highlights = v)
    "shadows" -> copy(shadows = v); "exposure" -> copy(exposure = v); "sharpness" -> copy(sharpness = v)
    "blur" -> copy(blur = v); "grain" -> copy(grain = v); "fade" -> copy(fade = v); else -> copy(vignette = v)
}

private fun paramRange(k: String) = if (k in listOf("vignette", "sharpness", "blur", "grain", "fade")) 0f..1f else -1f..1f

private val PhotoColors = listOf(
    0xFFFFFFFF.toInt(), 0xFF000000.toInt(), 0xFFE5484D.toInt(), 0xFFF76B15.toInt(), 0xFFFFD600.toInt(),
    0xFF2E9E5B.toInt(), 0xFF12857A.toInt(), 0xFF1E6BD6.toInt(), 0xFF8259DC.toInt(), 0xFFD6336C.toInt()
)

private class PhotoSnapshot(
    val edit: ImageEdit, val elements: List<PhotoElement>, val aspect: Float,
    val collagePaths: List<String>, val collageCols: Int, val collageGap: Float, val collageBg: Int
)

/**
 * Photo editor: crop/rotate/straighten/resize, full adjustments, filters with strength and saved
 * looks, text, stickers and shapes, brush drawing, mosaic/blur/heal retouch, frames, collage,
 * undo/redo, hold-to-compare, and PNG/JPG export with quality, gallery and share.
 */
@Composable
fun ImageEditor(vm: VaultViewModel, file: FileEntity, onClose: () -> Unit) {
    // The editor always opens light, whatever theme the rest of LinkBin wears.
    EditorLightTheme { ImageEditorContent(vm, file, onClose) }
}

@Composable
private fun ImageEditorContent(vm: VaultViewModel, file: FileEntity, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val co = rememberCoroutineScope()
    var base by remember { mutableStateOf<Bitmap?>(null) }
    var edit by remember { mutableStateOf(ImageEdit()) }
    var original by remember { mutableStateOf(false) }
    var tab by remember { mutableStateOf("") }   // "" = tool root, else the open panel
    var param by remember { mutableStateOf("brightness") }
    var aspect by remember { mutableFloatStateOf(0f) }
    var saving by remember { mutableStateOf(false) }
    var exportResult by remember { mutableStateOf<String?>(null) }
    var exportFailed by remember { mutableStateOf(false) }
    var saveDialog by remember { mutableStateOf(false) }
    var confirmExit by remember { mutableStateOf(false) }
    var exportPng by remember { mutableStateOf(file.name.endsWith(".png", true)) }
    var exportQuality by remember { mutableFloatStateOf(92f) }
    var toGallery by remember { mutableStateOf(false) }
    var shareAfter by remember { mutableStateOf(false) }
    val elements = remember { mutableStateListOf<PhotoElement>() }
    var selElement by remember { mutableIntStateOf(-1) }
    var elementsVersion by remember { mutableIntStateOf(0) }
    var textDialogFor by remember { mutableIntStateOf(-2) }
    var iconQuery by remember { mutableStateOf("") }
    // brush / retouch settings
    var brushColor by remember { mutableIntStateOf(0xFFE5484D.toInt()) }
    var brushWidth by remember { mutableFloatStateOf(0.014f) }
    var brushOpacity by remember { mutableFloatStateOf(1f) }
    var eraser by remember { mutableStateOf(false) }
    var retouchTool by remember { mutableStateOf("mosaic") }
    val livePoints = remember { mutableStateListOf<Offset>() }
    // collage
    val collagePaths = remember { mutableStateListOf<String>() }
    var collageCols by remember { mutableIntStateOf(2) }
    var collageGap by remember { mutableFloatStateOf(0.02f) }
    var collageBg by remember { mutableIntStateOf(0xFFFFFFFF.toInt()) }
    // history
    val undoStack = remember { mutableStateListOf<PhotoSnapshot>() }
    val redoStack = remember { mutableStateListOf<PhotoSnapshot>() }
    var pendingSnapshot by remember { mutableStateOf<PhotoSnapshot?>(null) }

    fun snapshot() = PhotoSnapshot(
        edit.copy(crop = RectF(edit.crop)), elements.map { it.copy() }, aspect,
        collagePaths.toList(), collageCols, collageGap, collageBg
    )
    fun pushHistory() {
        undoStack.add(snapshot())
        if (undoStack.size > 40) undoStack.removeAt(0)
        redoStack.clear()
    }
    fun applySnapshot(s: PhotoSnapshot) {
        edit = s.edit.copy(crop = RectF(s.edit.crop))
        elements.clear(); elements.addAll(s.elements.map { it.copy() })
        aspect = s.aspect; selElement = -1; elementsVersion++
        collagePaths.clear(); collagePaths.addAll(s.collagePaths)
        collageCols = s.collageCols; collageGap = s.collageGap; collageBg = s.collageBg
    }
    fun undo() {
        val s = undoStack.removeLastOrNull() ?: return
        redoStack.add(snapshot()); applySnapshot(s)
    }
    fun redo() {
        val s = redoStack.removeLastOrNull() ?: return
        undoStack.add(snapshot()); applySnapshot(s)
    }

    val prefs = remember { ctx.getSharedPreferences("linkbin_photo_looks", android.content.Context.MODE_PRIVATE) }
    var savedLook by remember {
        mutableStateOf<ImageEdit?>(try {
            prefs.getString("look", null)?.split(',')?.map { it.toFloat() }?.let { v ->
                if (v.size >= 13) ImageEdit(
                    brightness = v[0], contrast = v[1], saturation = v[2], warmth = v[3], tint = v[4],
                    highlights = v[5], shadows = v[6], vignette = v[7], exposure = v[8], sharpness = v[9],
                    blur = v[10], grain = v[11], fade = v[12],
                    filter = prefs.getString("lookFilter", "none") ?: "none",
                    filterIntensity = prefs.getFloat("lookIntensity", 1f)
                ) else null
            }
        } catch (e: Exception) { null })
    }

    LaunchedEffect(file.id) {
        base = withContext(Dispatchers.IO) { OfficePdf.loadUpright(File(file.path), 1440) }
        withContext(Dispatchers.IO) { IconCatalog.load(ctx) }
    }
    // Everything that changes the exported picture, as one comparable key.
    // Dirty = differs from the picture as opened (undoing back to it is clean
    // again, and crop drags / collage count even though they push no pill).
    fun photoKey(): String = buildString {
        append(edit.toString()).append('|').append(edit.crop.left).append(',').append(edit.crop.top)
            .append(',').append(edit.crop.right).append(',').append(edit.crop.bottom)
            .append('|').append(aspect).append('|').append(collagePaths.joinToString(","))
            .append('|').append(collageCols).append(',').append(collageGap).append(',').append(collageBg)
        for (e in elements) {
            append('|').append(e.kind).append(',').append(e.text).append(',').append(e.emoji).append(',')
                .append(e.iconKey).append(',').append(e.imagePath).append(',').append(e.shape).append(',')
                .append(e.x).append(',').append(e.y).append(',').append(e.scale).append(',').append(e.rotation)
                .append(',').append(e.opacity).append(',').append(e.color).append(',').append(e.fontKey)
                .append(',').append(e.textSize).append(',').append(e.strokeColor).append(',').append(e.strokeWidth)
                .append(',').append(e.bgColor).append(',').append(e.shadow).append(',').append(e.filled)
                .append(',').append(e.brushWidth).append(',').append(e.eraser).append(',').append(e.points.size)
            for (pt in e.points) append(';').append(pt.x).append(':').append(pt.y)
        }
    }
    var baselineKey by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { if (baselineKey == null) baselineKey = photoKey() }
    val dirty = baselineKey != null && photoKey() != baselineKey
    fun closeEditor() { if (dirty) confirmExit = true else onClose() }
    fun editorBack() {
        when {
            saving -> Unit   // an export is rendering; let it finish
            selElement >= 0 -> selElement = -1
            tab.isNotEmpty() -> tab = ""
            dirty -> confirmExit = true
            else -> onClose()
        }
    }
    com.blacklabs.linkbin.InnerBackHandler { editorBack() }

    val collageBmp by produceState<Bitmap?>(null, collagePaths.toList(), collageCols, collageGap, collageBg) {
        value = if (collagePaths.isEmpty()) null else withContext(Dispatchers.Default) {
            val bmps = collagePaths.mapNotNull { OfficePdf.loadUpright(File(it), 900) }
            if (bmps.isEmpty()) null else PhotoRender.collage(bmps, collageCols, collageGap, collageBg, 1440)
        }
    }
    val effectiveBase = collageBmp ?: base

    val geo by produceState<ImageBitmap?>(null, effectiveBase, edit.rotate90, edit.flipH, edit.flipV, edit.straighten) {
        val b = effectiveBase
        if (b != null) { delay(30); value = withContext(Dispatchers.Default) { ImageOps.geometry(b, edit).asImageBitmap() } }
    }
    // edited photo without elements (element tabs draw elements as an interactive overlay)
    val editedOnly by produceState<ImageBitmap?>(null, effectiveBase, edit) {
        val b = effectiveBase
        if (b != null) { delay(50); value = withContext(Dispatchers.Default) { ImageOps.apply(b, edit).asImageBitmap() } }
    }
    // fully rendered preview (draw / retouch tabs, and final look)
    val rendered by produceState<ImageBitmap?>(null, effectiveBase, edit, elementsVersion) {
        val b = effectiveBase
        if (b != null) {
            delay(60)
            val elementCopies = elements.map { it.copy() }
            value = withContext(Dispatchers.Default) {
                val applied = ImageOps.apply(b, edit)
                val mutable = if (applied.isMutable) applied else applied.copy(Bitmap.Config.ARGB_8888, true)
                if (elements.isNotEmpty()) {
                    val srcCopy = mutable.copy(Bitmap.Config.ARGB_8888, false)
                    PhotoRender.render(ctx, mutable, srcCopy, elementCopies)
                    srcCopy.recycle()
                }
                mutable.asImageBitmap()
            }
        }
    }
    val thumbs by produceState<Map<String, ImageBitmap>>(emptyMap(), effectiveBase) {
        val b = effectiveBase
        if (b != null) value = withContext(Dispatchers.Default) {
            val small = ImageOps.scaled(b, 160)
            FilterPresets.associate { it.key to ImageOps.color(small, ImageEdit(filter = it.key)).asImageBitmap() }
        }
    }

    val stickerPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) co.launch {
            val f = vm.repo.importFile(ctx, uri, null) ?: return@launch
            pushHistory()
            elements.add(PhotoElement("sticker").apply { imagePath = f.path })
            selElement = elements.size - 1; elementsVersion++
        }
    }
    val collagePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        co.launch {
            if (uris.isNotEmpty()) pushHistory()
            var skipped = 0
            uris.forEach { u ->
                val f = vm.repo.importFile(ctx, u, null) ?: return@forEach
                if (collagePaths.size < 9) collagePaths.add(f.path) else skipped++
            }
            if (collagePaths.isNotEmpty()) vm.say(
                "Collage with ${collagePaths.size} pictures" +
                    if (skipped > 0) " ($skipped skipped — 9 max)" else " — adjust it in the Collage panel"
            )
        }
    }

    fun save(replace: Boolean) {
        if (saving) return
        saving = true; saveDialog = false
        // Replacing keeps the original file's format, so its name stays honest.
        val png = if (replace) file.name.endsWith(".png", true) else exportPng
        val elementCopies = elements.map { it.copy() }
        val editCopy = edit.copy(crop = RectF(edit.crop))
        val collageCopy = collagePaths.toList()
        val saveKey = photoKey()
        co.launch {
            try {
                val out = withContext(Dispatchers.Default) {
                    val src: Bitmap = if (collageCopy.isNotEmpty()) {
                        val bmps = collageCopy.mapNotNull { OfficePdf.loadUpright(File(it), 1600) }
                        if (bmps.isEmpty()) throw IllegalStateException("collage pictures could not be read")
                        PhotoRender.collage(bmps, collageCols, collageGap, collageBg, 3072)
                    } else OfficePdf.loadUpright(File(file.path), 4096)
                        ?: throw IllegalStateException("the original picture could not be read")
                    val applied = ImageOps.apply(src, editCopy)
                    val mutable = if (applied.isMutable) applied else applied.copy(Bitmap.Config.ARGB_8888, true)
                    if (elementCopies.isNotEmpty()) {
                        val srcCopy = mutable.copy(Bitmap.Config.ARGB_8888, false)
                        PhotoRender.render(ctx, mutable, srcCopy, elementCopies)
                        srcCopy.recycle()
                    }
                    val ext = if (png) ".png" else ".jpg"
                    val f = File(ctx.cacheDir, file.name.substringBeforeLast('.') + " (edited)" + ext)
                    val wrote = f.outputStream().use {
                        mutable.compress(
                            if (png) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG,
                            exportQuality.toInt().coerceIn(10, 100), it
                        )
                    }
                    if (!wrote || f.length() == 0L) throw IllegalStateException("the picture could not be written")
                    f
                }
                val mime = if (png) "image/png" else "image/jpeg"
                var galleryNote = ""
                if (toGallery) {
                    val ok = withContext(Dispatchers.IO) { VideoFx.saveToGallery(ctx, out, mime) }
                    galleryNote = if (ok) " Also saved to your gallery." else " The gallery copy could not be saved."
                }
                var shareNote = ""
                if (shareAfter) {
                    try {
                        val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".fileprovider", out)
                        val send = Intent(Intent.ACTION_SEND).setType(mime)
                            .putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        ctx.startActivity(Intent.createChooser(send, "Share photo"))
                    } catch (_: Exception) { shareNote = " Sharing could not be opened." }
                }
                if (replace) {
                    withContext(Dispatchers.IO) { out.copyTo(File(file.path), true) }
                    vm.fileChanged(file)
                    exportResult = "“${file.name}” was replaced with your edited photo.$galleryNote$shareNote"
                } else {
                    vm.addToLibrary(out, out.name, mime, file.folderId, move = false, message = "Saved a copy in LinkBin")
                    exportResult = "Saved as “${out.name}” in LinkBin.$galleryNote$shareNote"
                }
                exportFailed = false
                baselineKey = saveKey   // the exported state is saved; later edits stay dirty
            } catch (e: Throwable) {
                exportFailed = true
                exportResult = "The photo could not be saved" +
                    (e.message?.let { " — $it" } ?: "") + ". Your edits are still here."
                vm.say("Could not save the photo")
            }
            saving = false
        }
    }

    val element = elements.getOrNull(selElement)
    val overlayTabs = tab in listOf("text", "sticker")

    BoxWithConstraints(Modifier.fillMaxSize().background(EditorLight.Bg).statusBarsPadding().navigationBarsPadding()) {
        // Panel takes a share of the screen (content scrolls inside it), so the
        // canvas stays centred and nothing clips at large font scales.
        val panelHeight = (maxHeight * 0.36f).coerceIn(190.dp, 350.dp)
        Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().background(EditorLight.Panel)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            EditorIconButton("✕", enabled = !saving) { closeEditor() }
            EditorIconButton("↶", enabled = undoStack.isNotEmpty() && !saving) { undo() }
            EditorIconButton("↷", enabled = redoStack.isNotEmpty() && !saving) { redo() }
            Column(Modifier.weight(1f)) {
                Text("Photo editor", color = EditorLight.Ink, fontSize = 15.sp, fontWeight = FontWeight.Bold,
                    maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                Text(
                    file.name + if (dirty) " · unsaved edits" else "",
                    color = EditorLight.Muted, fontSize = 11.sp, maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                )
            }
            Pill("Original", original) { original = !original }
            Button(
                onClick = { saveDialog = true }, enabled = !saving && effectiveBase != null,
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(if (saving) "Saving…" else "Export", softWrap = false)
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(EditorLight.Hairline))
        Box(
            Modifier.weight(1f).fillMaxWidth().background(EditorLight.Stage).padding(16.dp)
                .clip(RoundedCornerShape(20.dp)).background(EditorLight.Panel)
                .border(1.dp, EditorLight.Hairline, RoundedCornerShape(20.dp)).padding(10.dp),
            contentAlignment = Alignment.Center
        ) {
            val b = effectiveBase
            when {
                b == null -> CircularProgressIndicator()
                original -> Image(b.asImageBitmap(), "Original", Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                tab == "crop" -> geo?.let { g -> CropBox(g, edit.crop, aspect, onDragStart = { pushHistory() }) { edit = edit.copy(crop = it) } }
                tab == "draw" || tab == "retouch" -> rendered?.let { img ->
                    BrushSurface(img, livePoints, brushWidth,
                        if (tab == "draw") Color(brushColor).copy(alpha = brushOpacity) else Color.White.copy(alpha = 0.45f),
                        onStart = { livePoints.clear(); livePoints.add(it) },
                        onMove = { livePoints.add(it) },
                        onEnd = {
                            if (livePoints.isNotEmpty()) {
                                pushHistory()
                                val e = PhotoElement(if (tab == "draw") "stroke" else retouchTool).apply {
                                    color = brushColor; brushWidth = brushWidth
                                    opacity = brushOpacity; eraser = eraser && tab == "draw"
                                    points.addAll(livePoints)
                                }
                                elements.add(e); elementsVersion++
                            }
                            livePoints.clear()
                        })
                }
                overlayTabs -> editedOnly?.let { img ->
                    ElementSurface(img, elements, selElement,
                        onSelect = { selElement = it },
                        onTransformStart = { pushHistory() },
                        onChanged = { elementsVersion++ })
                }
                else -> rendered?.let { img ->
                    Image(
                        img, null,
                        Modifier.fillMaxSize().pointerInput(Unit) {
                            detectTapGestures(onPress = {
                                original = true
                                tryAwaitRelease()
                                original = false
                            })
                        },
                        contentScale = ContentScale.Fit
                    )
                }
            }
        }
        if (tab !in listOf("draw", "retouch", "crop", "text", "sticker")) {
            Text(
                "Hold the picture to compare with the original", color = EditorLight.Muted, fontSize = 11.sp,
                modifier = Modifier.fillMaxWidth().background(EditorLight.Stage).padding(horizontal = 16.dp, vertical = 2.dp)
            )
        }

        // ---- tool panel (root strip, or the open tool) ----
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                .background(EditorLight.Panel)
                .then(if (tab.isEmpty()) Modifier else Modifier.height(panelHeight))
        ) {
            if (tab.isEmpty()) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            if (dirty) "Unsaved edits" else "Pick a tool to start editing",
                            color = EditorLight.Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "Hold the picture to compare with the original",
                            color = EditorLight.Muted, fontSize = 11.sp
                        )
                    }
                    Pill("Reset all", false, enabled = dirty) {
                        pushHistory(); edit = ImageEdit(); elements.clear(); selElement = -1
                        aspect = 0f; collagePaths.clear(); elementsVersion++
                    }
                }
            } else {
                EditorPanelHeader(
                    when (tab) {
                        "crop" -> "Crop & rotate"; "adjust" -> "Adjust"; "filters" -> "Filters"
                        "text" -> "Text"; "sticker" -> "Stickers & shapes"; "draw" -> "Draw"
                        "retouch" -> "Retouch"; "frame" -> "Frame & background"; else -> "Collage"
                    }
                ) { selElement = -1; tab = "" }
                Box(Modifier.fillMaxWidth().height(1.dp).background(EditorLight.Hairline))
                Box(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())) {
                Column(Modifier.padding(vertical = 8.dp)) {
                    when (tab) {
                        "crop" -> {
                            LazyRow(contentPadding = PaddingValues(horizontal = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                item { Pill("⟲ Left") { pushHistory(); edit = edit.copy(rotate90 = (edit.rotate90 + 270) % 360, crop = RectF(0f, 0f, 1f, 1f)) } }
                                item { Pill("⟳ Right") { pushHistory(); edit = edit.copy(rotate90 = (edit.rotate90 + 90) % 360, crop = RectF(0f, 0f, 1f, 1f)) } }
                                item { Pill("⇋ Flip", edit.flipH) { pushHistory(); edit = edit.copy(flipH = !edit.flipH) } }
                                item { Pill("⇵ Flip", edit.flipV) { pushHistory(); edit = edit.copy(flipV = !edit.flipV) } }
                                items(listOf(0f to "Free", 1f to "1:1", 4f / 5f to "4:5", 5f / 4f to "5:4", 4f / 3f to "4:3", 3f / 4f to "3:4", 16f / 9f to "16:9", 9f / 16f to "9:16", 3f / 2f to "3:2", 2f / 3f to "2:3")) { (r, l) ->
                                    Pill(l, aspect == r) {
                                        pushHistory(); aspect = r
                                        val g = effectiveBase
                                        if (r > 0f && g != null) {
                                            val imgR = g.width.toFloat() / g.height
                                            val w: Float; val h: Float
                                            if (r > imgR) { w = 1f; h = imgR / r } else { h = 1f; w = r / imgR }
                                            edit = edit.copy(crop = RectF((1f - w) / 2f, (1f - h) / 2f, (1f + w) / 2f, (1f + h) / 2f))
                                        } else if (r == 0f) edit = edit.copy(crop = RectF(0f, 0f, 1f, 1f))
                                    }
                                }
                            }
                            PSlider("Straighten ${edit.straighten.toInt()}°", edit.straighten, -45f..45f,
                                onStart = { pendingSnapshot = snapshot() },
                                onChange = { edit = edit.copy(straighten = if (abs(it) < 0.6f) 0f else it) },
                                onFinish = { pendingSnapshot?.let { undoStack.add(it); redoStack.clear() }; pendingSnapshot = null })
                            Text("Resize on export (long side)", color = EditorLight.Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 16.dp, top = 4.dp))
                            LazyRow(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(listOf(0 to "Original", 4096 to "4096", 2048 to "2048", 1440 to "1440", 1080 to "1080", 720 to "720")) { (v, l) ->
                                    Pill(l, edit.resizeMaxSide == v) { pushHistory(); edit = edit.copy(resizeMaxSide = v) }
                                }
                            }
                        }
                        "adjust" -> {
                            LazyRow(contentPadding = PaddingValues(horizontal = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(Params) { (k, l) -> Pill(l + if (edit.get(k) != 0f) " •" else "", param == k) { param = k } }
                            }
                            PSlider(Params.firstOrNull { it.first == param }?.second ?: param, edit.get(param), paramRange(param),
                                onStart = { pendingSnapshot = snapshot() },
                                onChange = { edit = edit.set(param, if (abs(it) < 0.02f) 0f else it) },
                                onFinish = { pendingSnapshot?.let { undoStack.add(it); redoStack.clear() }; pendingSnapshot = null })
                            LazyRow(contentPadding = PaddingValues(horizontal = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                item { Pill("Auto enhance") {
                                    pushHistory()
                                    edit = edit.copy(brightness = 0.06f, contrast = 0.14f, saturation = 0.16f, shadows = 0.22f, highlights = -0.14f, sharpness = 0.25f)
                                } }
                                item { Pill("Reset adjustments") {
                                    pushHistory()
                                    edit = Params.fold(edit) { state, p -> state.set(p.first, 0f) }
                                } }
                            }
                        }
                        "filters" -> {
                            LazyRow(contentPadding = PaddingValues(horizontal = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                item { Pill("Save look") {
                                    savedLook = edit
                                    prefs.edit()
                                        .putString("look", listOf(edit.brightness, edit.contrast, edit.saturation, edit.warmth, edit.tint,
                                            edit.highlights, edit.shadows, edit.vignette, edit.exposure, edit.sharpness,
                                            edit.blur, edit.grain, edit.fade).joinToString(","))
                                        .putString("lookFilter", edit.filter)
                                        .putFloat("lookIntensity", edit.filterIntensity)
                                        .apply()
                                    vm.say("Look saved — it will be here next time too")
                                } }
                                if (savedLook != null) item { Pill("Recall look") {
                                    pushHistory()
                                    edit = savedLook!!.copy(crop = edit.crop, rotate90 = edit.rotate90, flipH = edit.flipH,
                                        flipV = edit.flipV, straighten = edit.straighten,
                                        frameWidth = edit.frameWidth, frameColor = edit.frameColor,
                                        bgPad = edit.bgPad, bgColor = edit.bgColor, bgBlur = edit.bgBlur,
                                        resizeMaxSide = edit.resizeMaxSide)
                                } }
                                item { Pill("Portrait") { pushHistory(); edit = edit.copy(filter = "warm", shadows = .25f, highlights = -.2f, contrast = .08f) } }
                                item { Pill("Low light") { pushHistory(); edit = edit.copy(filter = "none", shadows = .55f, brightness = .16f, contrast = .10f) } }
                                item { Pill("Print") { pushHistory(); edit = edit.copy(filter = "bw", brightness = .2f, contrast = .55f, shadows = .1f) } }
                            }
                            LazyRow(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(FilterPresets) { f ->
                                    Column(horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier.clickable { pushHistory(); edit = edit.copy(filter = f.key) }) {
                                        val t = thumbs[f.key]
                                        Box(
                                            Modifier.size(72.dp).clip(RoundedCornerShape(16.dp)).background(EditorLight.Card)
                                                .border(
                                                    if (edit.filter == f.key) 3.dp else 1.dp,
                                                    if (edit.filter == f.key) EditorLight.Accent else EditorLight.Hairline,
                                                    RoundedCornerShape(16.dp)
                                                )
                                        ) { if (t != null) Image(t, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                                        Text(
                                            f.label,
                                            color = if (edit.filter == f.key) EditorLight.Accent else EditorLight.Muted,
                                            fontSize = 11.sp,
                                            fontWeight = if (edit.filter == f.key) FontWeight.Bold else FontWeight.Medium,
                                            modifier = Modifier.padding(top = 5.dp)
                                        )
                                    }
                                }
                            }
                            if (edit.filter != "none") PSlider("Filter strength", edit.filterIntensity, 0f..1f,
                                onStart = { pendingSnapshot = snapshot() },
                                onChange = { edit = edit.copy(filterIntensity = it) },
                                onFinish = { pendingSnapshot?.let { undoStack.add(it); redoStack.clear() }; pendingSnapshot = null })
                        }
                        "text" -> {
                            LazyRow(contentPadding = PaddingValues(horizontal = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                item { Pill("+ Add text") { textDialogFor = -1 } }
                                items(elements.indices.filter { elements[it].kind == "text" }) { i ->
                                    Pill(elements[i].text.take(12).ifBlank { "Text" }, i == selElement) { selElement = i }
                                }
                            }
                            val e = element?.takeIf { it.kind == "text" }
                            if (e != null) {
                                LazyRow(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    item { Pill("Edit words") { textDialogFor = selElement } }
                                    items(FontChoices) { (k, l) -> Pill(l, e.fontKey == k) { pushHistory(); e.fontKey = k; elementsVersion++ } }
                                }
                                PColorRow(PhotoColors, e.color) { pushHistory(); e.color = it; elementsVersion++ }
                                PSlider("Size", e.textSize, 0.02f..0.2f,
                                    onStart = { pendingSnapshot = snapshot() },
                                    onChange = { e.textSize = it },
                                    onFinish = { pendingSnapshot?.let { undoStack.add(it); redoStack.clear() }; pendingSnapshot = null; elementsVersion++ })
                                ElementControls(e,
                                    onDelete = { pushHistory(); elements.removeAt(selElement); selElement = -1; elementsVersion++ },
                                    onDuplicate = {
                                        pushHistory()
                                        val copy = e.copy().apply { y += 0.08f }
                                        elements.add(copy); selElement = elements.size - 1; elementsVersion++
                                    },
                                    onChanged = { pendingSnapshot?.let { undoStack.add(it); redoStack.clear() }; pendingSnapshot = null; elementsVersion++ },
                                    onBringToFront = {
                                        pushHistory(); val moved = elements.removeAt(selElement)
                                        elements.add(moved); selElement = elements.size - 1; elementsVersion++
                                    },
                                    onEditStart = { pendingSnapshot = snapshot() })
                                LazyRow(contentPadding = PaddingValues(horizontal = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    item { Pill("Outline: none", e.strokeWidth == 0f) { pushHistory(); e.strokeWidth = 0f; elementsVersion++ } }
                                    item { Pill("Outline: black", e.strokeColor == 0xFF000000.toInt() && e.strokeWidth > 0f) { pushHistory(); e.strokeColor = 0xFF000000.toInt(); e.strokeWidth = 0.006f; elementsVersion++ } }
                                    item { Pill("Outline: white", e.strokeColor == 0xFFFFFFFF.toInt() && e.strokeWidth > 0f) { pushHistory(); e.strokeColor = 0xFFFFFFFF.toInt(); e.strokeWidth = 0.006f; elementsVersion++ } }
                                    item { Pill("Background", e.bgColor != 0) { pushHistory(); e.bgColor = if (e.bgColor == 0) 0x66000000 else 0; elementsVersion++ } }
                                    item { Pill("Shadow", e.shadow) { pushHistory(); e.shadow = !e.shadow; elementsVersion++ } }
                                }
                            } else Text("Add text, then drag it on the picture. Pinch to scale, twist to rotate.",
                                color = EditorLight.Muted, fontSize = 12.sp, modifier = Modifier.padding(16.dp))
                        }
                        "sticker" -> {
                            LazyRow(contentPadding = PaddingValues(horizontal = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                item { Pill("+ Photo") { stickerPicker.launch(arrayOf("image/*")) } }
                                items(StickerEmojis) { emoji ->
                                    Text(emoji, fontSize = 26.sp, modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(EditorLight.Card)
                                        .clickable {
                                            pushHistory()
                                            elements.add(PhotoElement("sticker").apply { this.emoji = emoji })
                                            selElement = elements.size - 1; elementsVersion++
                                        }.padding(6.dp))
                                }
                            }
                            Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                                OutlinedTextField(iconQuery, { iconQuery = it }, label = { Text("Search icon stickers") },
                                    singleLine = true, modifier = Modifier.weight(1f))
                            }
                            val icons = remember(iconQuery) {
                                if (iconQuery.isBlank()) emptyList() else IconCatalog.search(iconQuery).take(24)
                            }
                            if (iconQuery.isNotBlank() && icons.isEmpty()) Text(
                                "No icon stickers match “$iconQuery”",
                                color = EditorLight.Muted, fontSize = 12.sp,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                            )
                            if (icons.isNotEmpty()) LazyRow(contentPadding = PaddingValues(horizontal = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(icons) { entry ->
                                    val bmp by produceState<Bitmap?>(null, entry.key) {
                                        value = withContext(Dispatchers.IO) {
                                            try { ctx.assets.open("icons/${entry.key}.webp").use { android.graphics.BitmapFactory.decodeStream(it) } }
                                            catch (ex: Exception) { null }
                                        }
                                    }
                                    Box(
                                        Modifier.size(52.dp).clip(RoundedCornerShape(10.dp)).background(EditorLight.Card).clickable {
                                            pushHistory()
                                            elements.add(PhotoElement("sticker").apply { iconKey = entry.key })
                                            selElement = elements.size - 1; elementsVersion++
                                        }, contentAlignment = Alignment.Center
                                    ) { bmp?.let { Image(it.asImageBitmap(), entry.name, Modifier.size(40.dp), contentScale = ContentScale.Fit) } }
                                }
                            }
                            Text("Shapes", color = EditorLight.Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 16.dp, top = 8.dp))
                            LazyRow(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(listOf("rect" to "▭ Box", "circle" to "◯ Circle", "line" to "― Line", "arrow" to "→ Arrow", "triangle" to "△ Triangle", "star" to "★ Star")) { (k, l) ->
                                    Pill(l) {
                                        pushHistory()
                                        elements.add(PhotoElement("shape").apply { shape = k; color = brushColor })
                                        selElement = elements.size - 1; elementsVersion++
                                    }
                                }
                            }
                            val e = element?.takeIf { it.kind == "sticker" || it.kind == "shape" }
                            if (e != null) {
                                if (e.kind == "shape") {
                                    PColorRow(PhotoColors, e.color) { pushHistory(); e.color = it; elementsVersion++ }
                                    LazyRow(contentPadding = PaddingValues(horizontal = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        item { Pill("Filled", e.filled) { pushHistory(); e.filled = !e.filled; elementsVersion++ } }
                                        item { Pill("Outline", !e.filled) { pushHistory(); e.filled = false; elementsVersion++ } }
                                    }
                                    if (!e.filled) PSlider("Outline width", e.brushWidth, 0.003f..0.06f,
                                        onStart = { pendingSnapshot = snapshot() },
                                        onChange = { e.brushWidth = it },
                                        onFinish = { pendingSnapshot?.let { undoStack.add(it); redoStack.clear() }; pendingSnapshot = null; elementsVersion++ })
                                }
                                ElementControls(e,
                                    onDelete = { pushHistory(); elements.removeAt(selElement); selElement = -1; elementsVersion++ },
                                    onDuplicate = {
                                        pushHistory()
                                        val copy = e.copy().apply { y += 0.08f }
                                        elements.add(copy); selElement = elements.size - 1; elementsVersion++
                                    },
                                    onChanged = { pendingSnapshot?.let { undoStack.add(it); redoStack.clear() }; pendingSnapshot = null; elementsVersion++ },
                                    onBringToFront = {
                                        pushHistory(); val moved = elements.removeAt(selElement)
                                        elements.add(moved); selElement = elements.size - 1; elementsVersion++
                                    },
                                    onEditStart = { pendingSnapshot = snapshot() })
                            }
                        }
                        "draw" -> {
                            LazyRow(contentPadding = PaddingValues(horizontal = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                item { Pill("✎ Brush", !eraser) { eraser = false } }
                                item { Pill("⌫ Eraser", eraser) { eraser = true } }
                                item { Pill("Clear drawing", false, enabled = elements.any { it.kind == "stroke" }) {
                                    pushHistory()
                                    elements.removeAll { it.kind == "stroke" }; elementsVersion++
                                } }
                            }
                            PColorRow(PhotoColors, brushColor) { brushColor = it; eraser = false }
                            PSlider("Brush size", brushWidth, 0.003f..0.06f, onChange = { brushWidth = it })
                            PSlider("Opacity", brushOpacity, 0.1f..1f, onChange = { brushOpacity = it })
                            Text("Draw on the picture. The eraser only removes ink, never the photo.",
                                color = EditorLight.Muted, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 16.dp))
                        }
                        "retouch" -> {
                            LazyRow(contentPadding = PaddingValues(horizontal = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                item { Pill("▦ Mosaic", retouchTool == "mosaic") { retouchTool = "mosaic" } }
                                item { Pill("◌ Blur brush", retouchTool == "blurbrush") { retouchTool = "blurbrush" } }
                                item { Pill("✦ Spot heal", retouchTool == "heal") { retouchTool = "heal" } }
                                item { Pill("Clear retouch", false, enabled = elements.any { it.kind in listOf("mosaic", "blurbrush", "heal") }) {
                                    pushHistory()
                                    elements.removeAll { it.kind in listOf("mosaic", "blurbrush", "heal") }; elementsVersion++
                                } }
                            }
                            PSlider("Brush size", brushWidth, 0.01f..0.12f, onChange = { brushWidth = it })
                            Text(
                                when (retouchTool) {
                                    "mosaic" -> "Paint over faces, plates or anything private to pixelate it."
                                    "blurbrush" -> "Paint to soften skin or backgrounds."
                                    else -> "Tap or paint over a spot; nearby texture is blended over it."
                                },
                                color = EditorLight.Muted, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }
                        "frame" -> {
                            PSlider("Border width", edit.frameWidth, 0f..0.15f,
                                onStart = { pendingSnapshot = snapshot() },
                                onChange = { edit = edit.copy(frameWidth = it) },
                                onFinish = { pendingSnapshot?.let { undoStack.add(it); redoStack.clear() }; pendingSnapshot = null })
                            if (edit.frameWidth > 0f) PColorRow(PhotoColors, edit.frameColor) { pushHistory(); edit = edit.copy(frameColor = it) }
                            PSlider("Background padding", edit.bgPad, 0f..0.4f,
                                onStart = { pendingSnapshot = snapshot() },
                                onChange = { edit = edit.copy(bgPad = it) },
                                onFinish = { pendingSnapshot?.let { undoStack.add(it); redoStack.clear() }; pendingSnapshot = null })
                            if (edit.bgPad > 0f) {
                                LazyRow(contentPadding = PaddingValues(horizontal = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    item { Pill("Blurred background", edit.bgBlur) { pushHistory(); edit = edit.copy(bgBlur = true) } }
                                    item { Pill("Colour background", !edit.bgBlur) { pushHistory(); edit = edit.copy(bgBlur = false) } }
                                }
                                if (!edit.bgBlur) PColorRow(PhotoColors, edit.bgColor) { pushHistory(); edit = edit.copy(bgColor = it) }
                            }
                            Text("A padded canvas is handy for fitting a photo into a square or story shape without cropping.",
                                color = EditorLight.Muted, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
                        }
                        "collage" -> {
                            LazyRow(contentPadding = PaddingValues(horizontal = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                item { Pill("+ Add pictures") { collagePicker.launch(arrayOf("image/*")) } }
                                if (collagePaths.isNotEmpty()) item { Pill("Clear collage") { pushHistory(); collagePaths.clear() } }
                                items(listOf(2, 3, 4)) { n -> Pill("$n across", collageCols == n) { if (collageCols != n) { pushHistory(); collageCols = n } } }
                            }
                            if (collagePaths.isNotEmpty()) {
                                Text("${collagePaths.size} pictures in the grid. Crop, filters and text still apply on top.",
                                    color = EditorLight.Ink, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
                                PSlider("Gap", collageGap, 0f..0.08f,
                                    onStart = { pendingSnapshot = snapshot() },
                                    onChange = { collageGap = it },
                                    onFinish = { pendingSnapshot?.let { undoStack.add(it); redoStack.clear() }; pendingSnapshot = null })
                                PColorRow(PhotoColors, collageBg) { if (collageBg != it) { pushHistory(); collageBg = it } }
                            } else Text("Pick up to 9 pictures to build a grid collage.",
                                color = EditorLight.Muted, fontSize = 12.sp, modifier = Modifier.padding(16.dp))
                        }
                    }
                }
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(EditorLight.Hairline))
        EditorToolRail(
            listOf(
                EditorTool("crop", "⧉", "Crop"), EditorTool("adjust", "◐", "Adjust"),
                EditorTool("filters", "✦", "Filters"), EditorTool("text", "T", "Text"),
                EditorTool("sticker", "★", "Sticker"), EditorTool("draw", "✎", "Draw"),
                EditorTool("retouch", "✧", "Retouch"), EditorTool("frame", "▭", "Frame"),
                EditorTool("collage", "▦", "Collage")
            ),
            selected = tab
        ) { k -> tab = if (tab == k) "" else k }
        }
    }

    if (textDialogFor >= -1 && textDialogFor != -2) {
        val existing = elements.getOrNull(textDialogFor)
        var t by remember(textDialogFor) { mutableStateOf(existing?.text ?: "") }
        AlertDialog(
            onDismissRequest = { textDialogFor = -2 },
            title = { Text(if (existing == null) "Add text" else "Edit text") },
            text = { OutlinedTextField(t, { t = it }, label = { Text("Text") }) },
            confirmButton = {
                TextButton(enabled = t.isNotBlank(), onClick = {
                    if (t.isNotBlank()) {
                        pushHistory()
                        if (existing != null) existing.text = t
                        else {
                            elements.add(PhotoElement("text").apply { text = t; y = 0.82f })
                            selElement = elements.size - 1
                        }
                        elementsVersion++
                    }
                    textDialogFor = -2
                }) { Text("Done") }
            },
            dismissButton = { TextButton(onClick = { textDialogFor = -2 }) { Text("Cancel") } }
        )
    }
    if (confirmExit) {
        AlertDialog(
            onDismissRequest = { confirmExit = false },
            title = { Text("Leave without saving?") },
            text = { Text("Your photo edits have not been saved yet.") },
            confirmButton = { TextButton(onClick = { confirmExit = false; onClose() }) { Text("Leave") } },
            dismissButton = { TextButton(onClick = { confirmExit = false }) { Text("Keep editing") } }
        )
    }
    if (saveDialog) {
        AlertDialog(
            onDismissRequest = { saveDialog = false },
            title = { Text("Save photo") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item { Pill("JPG", !exportPng) { exportPng = false } }
                        item { Pill("PNG", exportPng) { exportPng = true } }
                    }
                    if (!exportPng) PSlider("JPG quality", exportQuality, 40f..100f, onChange = { exportQuality = it })
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
                        Text("Also save to gallery", Modifier.weight(1f))
                        Switch(toGallery, { toGallery = it })
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Share when done", Modifier.weight(1f))
                        Switch(shareAfter, { shareAfter = it })
                    }
                }
            },
            confirmButton = {
                Column(horizontalAlignment = Alignment.End) {
                    Button(onClick = { save(false) }) { Text("Save as copy") }
                    TextButton(onClick = { save(true) }) { Text("Replace original") }
                    TextButton(onClick = { saveDialog = false }) { Text("Cancel") }
                }
            }
        )
    }
    if (saving) {
        AlertDialog(
            onDismissRequest = { },
            title = { Text("Rendering photo…") },
            text = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    CircularProgressIndicator()
                    Text("Applying your edits at full size and saving the picture.")
                }
            },
            confirmButton = { }
        )
    }
    exportResult?.let { result ->
        AlertDialog(
            onDismissRequest = { exportResult = null },
            title = { Text(if (exportFailed) "Export failed" else "Photo saved ✓") },
            text = { Text(result) },
            confirmButton = {
                if (exportFailed) Button(onClick = { exportResult = null; saveDialog = true }) { Text("Try again") }
                else Button(onClick = { exportResult = null; if (dirty) confirmExit = true else onClose() }) { Text("Done") }
            },
            dismissButton = { TextButton(onClick = { exportResult = null }) { Text("Keep editing") } }
        )
    }
}

@Composable
fun Pill(label: String, selected: Boolean = false, enabled: Boolean = true, onClick: () -> Unit) {
    Text(
        label,
        Modifier.clip(RoundedCornerShape(14.dp))
            .background(
                when {
                    !enabled -> EditorLight.Chip.copy(alpha = 0.5f)
                    selected -> EditorLight.Accent
                    else -> EditorLight.Chip
                }
            )
            .border(1.dp, if (selected && enabled) EditorLight.Accent else EditorLight.Hairline, RoundedCornerShape(14.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        color = when {
            !enabled -> EditorLight.Muted.copy(alpha = 0.55f)
            selected -> EditorLight.OnAccent
            else -> EditorLight.Ink
        },
        fontSize = 13.sp, softWrap = false,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
    )
}

@Composable
private fun PSlider(
    label: String, value: Float, range: ClosedFloatingPointRange<Float>,
    onStart: () -> Unit = {}, onChange: (Float) -> Unit, onFinish: () -> Unit = {}
) {
    EditorSlider(label.replaceFirstChar { it.uppercase() }, value, range,
        onStart = onStart, onChange = onChange, onFinish = onFinish)
}

@Composable
private fun PColorRow(colors: List<Int>, selected: Int, onPick: (Int) -> Unit) {
    LazyRow(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(colors) { col ->
            Box(
                Modifier.size(30.dp).clip(RoundedCornerShape(15.dp)).background(Color(col))
                    .border(if (selected == col) 3.dp else 1.dp, if (selected == col) EditorLight.Accent else EditorLight.Hairline, RoundedCornerShape(15.dp))
                    .clickable { onPick(col) }
            )
        }
    }
}

@Composable
private fun ElementControls(
    e: PhotoElement, onDelete: () -> Unit, onDuplicate: () -> Unit, onChanged: () -> Unit,
    onBringToFront: () -> Unit = {}, onEditStart: () -> Unit = {}
) {
    PSlider("Opacity", e.opacity, 0f..1f, onStart = onEditStart, onChange = { e.opacity = it }, onFinish = onChanged)
    PSlider("Scale", e.scale, 0.2f..3f, onStart = onEditStart, onChange = { e.scale = it }, onFinish = onChanged)
    PSlider("Rotate", e.rotation, -180f..180f, onStart = onEditStart, onChange = { e.rotation = it }, onFinish = onChanged)
    LazyRow(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        item { Pill("Duplicate") { onDuplicate() } }
        item { Pill("Bring to front") { onBringToFront() } }
        item { Pill("Delete") { onDelete() } }
    }
}

/** Picture with interactive text/sticker/shape elements over it (drag, pinch, twist). */
@Composable
private fun ElementSurface(
    image: ImageBitmap, elements: List<PhotoElement>, selElement: Int,
    onSelect: (Int) -> Unit, onTransformStart: () -> Unit, onChanged: () -> Unit
) {
    val ctx = LocalContext.current
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val ratio = image.width.toFloat() / image.height
        var boxSize by remember { mutableStateOf(IntSize.Zero) }
        Box(
            Modifier.aspectRatio(ratio, matchHeightConstraintsFirst = maxWidth / maxHeight > ratio)
                .onSizeChanged { boxSize = it }
        ) {
            Image(image, null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
            // strokes and retouch areas, shown as they will render
            Canvas(Modifier.fillMaxSize()) {
                for (e in elements) {
                    if (e.kind !in listOf("stroke", "mosaic", "blurbrush", "heal") || e.points.isEmpty()) continue
                    val path = Path()
                    e.points.forEachIndexed { i, o ->
                        if (i == 0) path.moveTo(o.x * size.width, o.y * size.height)
                        else path.lineTo(o.x * size.width, o.y * size.height)
                    }
                    if (e.points.size == 1) path.lineTo(e.points[0].x * size.width + 0.1f, e.points[0].y * size.height)
                    val col = when (e.kind) {
                        "stroke" -> if (e.eraser) Color.Transparent else Color(e.color).copy(alpha = e.opacity)
                        "heal" -> Color.White.copy(alpha = 0.35f)
                        else -> Color.Gray.copy(alpha = 0.55f)
                    }
                    if (col != Color.Transparent) drawPath(path, col,
                        style = Stroke(e.brushWidth * size.width, cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
            }
            for ((index, e) in elements.withIndex()) {
                if (e.kind !in listOf("text", "sticker", "shape")) continue
                val selected = index == selElement
                val gesture = if (selected) Modifier.pointerInput(index) {
                    var pushed = false
                    detectTransformGestures { _, pan, zoomChange, rotationChange ->
                        if (!pushed) { pushed = true; onTransformStart() }
                        if (boxSize.width > 0) {
                            e.x = (e.x + pan.x / boxSize.width).coerceIn(0f, 1f)
                            e.y = (e.y + pan.y / boxSize.height).coerceIn(0f, 1f)
                        }
                        e.scale = (e.scale * zoomChange).coerceIn(0.1f, 6f)
                        e.rotation += rotationChange
                    }
                } else Modifier.clickable { onSelect(index) }
                Box(
                    Modifier.offset { IntOffset((e.x * boxSize.width).roundToInt(), (e.y * boxSize.height).roundToInt()) }
                        .graphicsLayer {
                            translationX = -size.width / 2f; translationY = -size.height / 2f
                            rotationZ = e.rotation; alpha = e.opacity.coerceIn(0f, 1f)
                        }
                        .then(if (selected) Modifier.border(1.5.dp, Color(0xFF67F7DF), RoundedCornerShape(6.dp)) else Modifier)
                        .then(gesture)
                        .padding(4.dp)
                ) {
                    when (e.kind) {
                        "text" -> Text(
                            e.text.ifBlank { "Text" },
                            color = Color(e.color),
                            fontSize = (e.textSize * e.scale * 420f).coerceIn(10f, 160f).sp,
                            fontFamily = when (e.fontKey) {
                                "serif", "serif-bold" -> FontFamily.Serif
                                "mono" -> FontFamily.Monospace
                                "cursive" -> FontFamily.Cursive
                                else -> FontFamily.SansSerif
                            },
                            fontWeight = if (e.fontKey.contains("bold")) FontWeight.Bold else FontWeight.Normal,
                            modifier = Modifier.background(Color(e.bgColor), RoundedCornerShape(8.dp)).padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                        "sticker" -> {
                            val bmp by produceState<Bitmap?>(null, e.imagePath, e.iconKey, e.emoji) {
                                value = withContext(Dispatchers.IO) { PhotoRender.stickerBitmap(ctx, e.copy()) }
                            }
                            val widthDp = (420f * 0.34f * e.scale).coerceIn(24f, 600f)
                            bmp?.let { Image(it.asImageBitmap(), null, Modifier.width(widthDp.dp), contentScale = ContentScale.Fit) }
                                ?: Text(e.emoji.ifBlank { "★" }, fontSize = 40.sp)
                        }
                        else -> Canvas(Modifier.size((110 * e.scale).coerceIn(30f, 420f).dp)) {
                            val half = size.minDimension / 2
                            val style = if (e.filled) androidx.compose.ui.graphics.drawscope.Fill
                                else Stroke(width = (e.brushWidth * size.width * 3f).coerceAtLeast(3f))
                            when (e.shape) {
                                "circle" -> drawOval(Color(e.color), topLeft = Offset(size.width / 2 - half, size.height / 2 - half * 0.75f),
                                    size = Size(half * 2, half * 1.5f), style = style)
                                "line" -> drawLine(Color(e.color), Offset(0f, size.height / 2), Offset(size.width, size.height / 2),
                                    strokeWidth = (e.brushWidth * size.width * 3f).coerceAtLeast(3f), cap = StrokeCap.Round)
                                "arrow" -> {
                                    drawLine(Color(e.color), Offset(0f, size.height / 2), Offset(size.width, size.height / 2),
                                        strokeWidth = (e.brushWidth * size.width * 3f).coerceAtLeast(3f), cap = StrokeCap.Round)
                                    drawLine(Color(e.color), Offset(size.width, size.height / 2), Offset(size.width * 0.82f, size.height * 0.38f),
                                        strokeWidth = (e.brushWidth * size.width * 3f).coerceAtLeast(3f), cap = StrokeCap.Round)
                                    drawLine(Color(e.color), Offset(size.width, size.height / 2), Offset(size.width * 0.82f, size.height * 0.62f),
                                        strokeWidth = (e.brushWidth * size.width * 3f).coerceAtLeast(3f), cap = StrokeCap.Round)
                                }
                                "triangle" -> {
                                    val path = Path().apply {
                                        moveTo(size.width / 2, 0f); lineTo(size.width, size.height); lineTo(0f, size.height); close()
                                    }
                                    drawPath(path, Color(e.color), style = style)
                                }
                                "star" -> {
                                    val path = Path()
                                    for (i in 0 until 10) {
                                        val r = if (i % 2 == 0) half else half * 0.45f
                                        val a = -Math.PI / 2 + i * Math.PI / 5
                                        val px = size.width / 2 + (r * kotlin.math.cos(a)).toFloat()
                                        val py = size.height / 2 + (r * kotlin.math.sin(a)).toFloat()
                                        if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                                    }
                                    path.close(); drawPath(path, Color(e.color), style = style)
                                }
                                else -> drawRoundRect(Color(e.color),
                                    topLeft = Offset(size.width / 2 - half, size.height / 2 - half * 0.7f),
                                    size = Size(half * 2, half * 1.4f),
                                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(16f, 16f), style = style)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Picture that captures brush / retouch strokes as 0..1 points. */
@Composable
private fun BrushSurface(
    image: ImageBitmap, livePoints: List<Offset>, brushWidth: Float, liveColor: Color,
    onStart: (Offset) -> Unit, onMove: (Offset) -> Unit, onEnd: () -> Unit
) {
    val curStart by rememberUpdatedState(onStart)
    val curMove by rememberUpdatedState(onMove)
    val curEnd by rememberUpdatedState(onEnd)
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val ratio = image.width.toFloat() / image.height
        Box(Modifier.aspectRatio(ratio, matchHeightConstraintsFirst = maxWidth / maxHeight > ratio)) {
            Image(image, null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
            Canvas(
                Modifier.fillMaxSize().pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { o -> curStart(Offset(o.x / size.width, o.y / size.height)) },
                        onDrag = { ch, _ -> ch.consume(); curMove(Offset(ch.position.x / size.width, ch.position.y / size.height)) },
                        onDragEnd = { curEnd() },
                        onDragCancel = { curEnd() }
                    )
                }.pointerInput(Unit) {
                    detectTapGestures { o ->
                        curStart(Offset(o.x / size.width, o.y / size.height)); curEnd()
                    }
                }
            ) {
                if (livePoints.isNotEmpty()) {
                    val path = Path()
                    livePoints.forEachIndexed { i, o ->
                        if (i == 0) path.moveTo(o.x * size.width, o.y * size.height)
                        else path.lineTo(o.x * size.width, o.y * size.height)
                    }
                    if (livePoints.size == 1) path.lineTo(livePoints[0].x * size.width + 0.1f, livePoints[0].y * size.height)
                    drawPath(path, liveColor, style = Stroke(brushWidth * size.width, cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
            }
        }
    }
}

/** Picture with a crop frame you can drag by its corners or move. */
@Composable
private fun CropBox(img: ImageBitmap, rect: RectF, aspect: Float, onDragStart: () -> Unit = {}, onChange: (RectF) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val ratio = img.width.toFloat() / img.height
        Box(Modifier.aspectRatio(ratio, matchHeightConstraintsFirst = maxWidth / maxHeight > ratio)) {
            Image(img, null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
            var drag by remember { mutableStateOf("") }
            val cur by rememberUpdatedState(rect)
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
                            if (drag.isNotEmpty()) onDragStart()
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
                    drawLine(Color(0xFF14B8A6), p, Offset(p.x + hl * dir.x, p.y), sw)
                    drawLine(Color(0xFF14B8A6), p, Offset(p.x, p.y + hl * dir.y), sw)
                }
            }
        }
    }
}
