package com.blacklabs.linkbin.ui.office

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.util.LruCache
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ViewList
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import com.blacklabs.linkbin.ui.common.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import com.blacklabs.linkbin.ui.common.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.blacklabs.linkbin.VaultViewModel
import com.blacklabs.linkbin.data.FileEntity
import com.blacklabs.linkbin.office.OfficePdf
import com.blacklabs.linkbin.office.PdfText
import com.blacklabs.linkbin.ui.common.MarkupState
import com.blacklabs.linkbin.ui.common.MarkupSurface
import com.blacklabs.linkbin.ui.common.MarkupTools
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/** Renders PDF pages one at a time (PdfRenderer allows only one open page). */
private class PdfSource(val file: File) {
    val fd: ParcelFileDescriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    val renderer = PdfRenderer(fd)
    val lock = Mutex()
    val cache = object : LruCache<String, ImageBitmap>(48 * 1024 * 1024) {
        override fun sizeOf(key: String, value: ImageBitmap) = value.width * value.height * 4
    }
    val count get() = renderer.pageCount
    suspend fun page(i: Int, width: Int): ImageBitmap {
        val key = "$i@$width"
        cache.get(key)?.let { return it }
        return lock.withLock {
            withContext(Dispatchers.IO) {
                val b = OfficePdf.renderPage(renderer, i, width).asImageBitmap()
                cache.put(key, b); b
            }
        }
    }
    suspend fun bitmap(i: Int, width: Int): Bitmap = lock.withLock { withContext(Dispatchers.IO) { OfficePdf.renderPage(renderer, i, width) } }
    fun ratio(i: Int): Float = try { renderer.openPage(i).use { it.width.toFloat() / it.height } } catch (e: Exception) { 0.707f }
    fun close() { try { renderer.close() } catch (_: Exception) { }; try { fd.close() } catch (_: Exception) { } }
}

private var pageKeys = 0L

private class PageItem(val index: Int, val rotation: Int = 0, val overlay: Bitmap? = null, val key: Long = ++pageKeys) {
    fun with(rotation: Int = this.rotation, overlay: Bitmap? = this.overlay) = PageItem(index, rotation, overlay, key)
}

/** PDF reader with zoom, page tools (rotate, delete, reorder, extract), drawing / notes, merge and print. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PdfViewer(vm: VaultViewModel, file: FileEntity, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val co = rememberCoroutineScope()
    var src by remember { mutableStateOf<PdfSource?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var mode by remember { mutableStateOf("read") }
    var zoom by remember { mutableFloatStateOf(1f) }
    var menu by remember { mutableStateOf(false) }
    val pages = remember { mutableStateListOf<PageItem>() }
    var edited by remember { mutableStateOf(false) }
    var selectedPage by remember { mutableIntStateOf(-1) }
    var annotate by remember { mutableStateOf<PageItem?>(null) }
    var gotoDialog by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf<String?>(null) }
    var confirmExit by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    var night by remember { mutableStateOf(false) }
    var showThumbs by remember { mutableStateOf(true) }
    var ribbonTab by remember { mutableStateOf("Home") }
    var ribbonCollapsed by remember { mutableStateOf(false) }
    var bookmarksDialog by remember { mutableStateOf(false) }
    var searchDialog by remember { mutableStateOf(false) }
    var signatureDialog by remember { mutableStateOf(false) }
    var limitsDialog by remember { mutableStateOf(false) }
    var recentsDialog by remember { mutableStateOf(false) }
    val hs = rememberScrollState()
    var viewWdp by remember { mutableFloatStateOf(360f) }
    var viewHdp by remember { mutableFloatStateOf(640f) }

    LaunchedEffect(file.id) {
        OfficeRecents.record(vm, file, "pdf")
        try {
            val s = withContext(Dispatchers.IO) { PdfSource(File(file.path)) }
            src = s
            pages.clear()
            val annotDir = OfficeDrafts.annotationDir(ctx, file)
            repeat(s.count) { i ->
                val sidecar = File(annotDir, "page-$i.png")
                val overlay = if (sidecar.exists()) withContext(Dispatchers.IO) {
                    try { android.graphics.BitmapFactory.decodeFile(sidecar.path) } catch (e: Exception) { null }
                } else null
                pages.add(PageItem(i, overlay = overlay))
            }
        } catch (e: SecurityException) { error = "This PDF is password protected. Open it in another app." }
        catch (e: Exception) { error = "Could not open this PDF." }
    }
    DisposableEffect(Unit) { onDispose { src?.close() } }

    val mergePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        co.launch {
            busy = "Adding pages…"
            val files = withContext(Dispatchers.IO) {
                uris.mapIndexedNotNull { i, u ->
                    try { File(ctx.cacheDir, "merge_$i.pdf").also { f -> ctx.contentResolver.openInputStream(u)?.use { inp -> f.outputStream().use { inp.copyTo(it) } } } } catch (e: Exception) { null }
                }
            }
            val out = File(ctx.cacheDir, file.name.substringBeforeLast('.') + " (merged).pdf")
            try {
                withContext(Dispatchers.IO) { OfficePdf.merge(listOf(File(file.path)) + files, out) }
                vm.addToLibrary(out, out.name, "application/pdf", file.folderId, move = true, open = false, message = "Merged PDF saved in LinkBin")
            } catch (e: Exception) { vm.say("Could not merge these PDFs") }
            busy = null
        }
    }
    val exportTarget = remember { mutableStateOf<File?>(null) }
    val saver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        val f = exportTarget.value
        if (uri != null && f != null) co.launch {
            withContext(Dispatchers.IO) { try { ctx.contentResolver.openOutputStream(uri)?.use { o -> f.inputStream().use { it.copyTo(o) } } } catch (_: Exception) { } }
            vm.say("Saved to your phone")
        }
    }

    fun saveEdited(replace: Boolean) {
        val s = src ?: return
        co.launch {
            busy = "Saving PDF…"
            val out = File(ctx.cacheDir, file.name.substringBeforeLast('.') + " (edited).pdf")
            try {
                withContext(Dispatchers.IO) { OfficePdf.rebuild(pages.map { OfficePdf.PageOp(s.file, it.index, it.rotation, it.overlay) }, out) }
                if (replace) {
                    s.close(); src = null
                    withContext(Dispatchers.IO) { out.copyTo(File(file.path), true); out.delete() }
                    vm.fileChanged(file)
                    val ns = withContext(Dispatchers.IO) { PdfSource(File(file.path)) }
                    src = ns; pages.clear(); repeat(ns.count) { pages.add(PageItem(it)) }
                    vm.say("PDF saved")
                } else vm.addToLibrary(out, out.name, "application/pdf", file.folderId, move = true, message = "Saved as a new PDF in LinkBin")
                edited = false
            } catch (e: Exception) { vm.say("Could not save the PDF") }
            busy = null
        }
    }

    fun setZoomAnchored(newZoom: Float, centroid: androidx.compose.ui.geometry.Offset? = null) {
        val z = newZoom.coerceIn(0.5f, 5f)
        if (centroid != null && zoom > 0f) {
            val ratio = z / zoom
            val targetX = ((hs.value + centroid.x) * ratio - centroid.x).toInt().coerceAtLeast(0)
            val idx = listState.firstVisibleItemIndex
            val off = listState.firstVisibleItemScrollOffset
            zoom = z
            co.launch {
                hs.scrollTo(targetX)
                if (idx in pages.indices) listState.scrollToItem(idx, (off * ratio).toInt())
            }
        } else zoom = z
    }
    fun rebuildTo(ops: List<OfficePdf.PageOp>, outName: String, renderWidth: Int = 1654, done: String) {
        co.launch {
            busy = "Working…"
            val out = File(ctx.cacheDir, outName)
            try {
                withContext(Dispatchers.IO) { OfficePdf.rebuild(ops, out, renderWidth) }
                vm.addToLibrary(out, out.name, "application/pdf", file.folderId, move = true, open = false, message = done)
            } catch (e: Exception) { vm.say("Could not create that PDF") }
            busy = null
        }
    }
    val imagesPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        co.launch {
            busy = "Making PDF from pictures…"
            val out = File(ctx.cacheDir, "Pictures.pdf")
            try {
                withContext(Dispatchers.IO) {
                    val bitmaps = uris.asSequence().mapNotNull { OfficePdf.loadUpright(ctx, it, 2000) }
                    OfficePdf.imagesToPdf(bitmaps, out)
                }
                vm.addToLibrary(out, out.name, "application/pdf", file.folderId, move = true, open = false, message = "PDF saved in LinkBin")
            } catch (e: Exception) { vm.say("Could not make a PDF from those pictures") }
            busy = null
        }
    }
    fun bookmarks(): List<Int> = vm.prefs.custom("pdf.bookmarks.${file.id}", "")
        .split(',').mapNotNull { it.trim().toIntOrNull() }.filter { it in pages.indices }.sorted()
    fun saveBookmarks(list: List<Int>) = vm.prefs.saveCustom("pdf.bookmarks.${file.id}", list.distinct().sorted().joinToString(","))


    fun currentIdx(): Int =
        (if (mode == "read") listState.firstVisibleItemIndex else selectedPage.coerceAtLeast(0))
            .coerceIn(0, maxOf(0, pages.size - 1))
    fun drawCurrent() { annotate = pages.getOrNull(currentIdx()) }
    fun printCurrent() {
        val pm = ctx.getSystemService(android.content.Context.PRINT_SERVICE) as PrintManager
        pm.print(file.name, FilePrintAdapter(File(file.path), file.name), PrintAttributes.Builder().build())
    }
    fun saveAllPictures() {
        val s = src ?: return
        co.launch {
            busy = "Saving pictures…"
            val folder = withContext(Dispatchers.IO) { vm.repo.findOrCreateFolder(file.name.substringBeforeLast('.') + " pages") }
            for (i in 0 until s.count) {
                val b = s.bitmap(i, 1654)
                val f = File(ctx.cacheDir, "page_${i + 1}.jpg")
                withContext(Dispatchers.IO) { FileOutputStream(f).use { b.compress(Bitmap.CompressFormat.JPEG, 92, it) } }
                vm.addToLibraryNow(f, file.name.substringBeforeLast('.') + " page ${i + 1}.jpg", "image/jpeg", folder, move = true)
            }
            busy = null
            vm.say("Saved ${s.count} pictures in the bin \"${file.name.substringBeforeLast('.')} pages\"")
        }
    }
    fun extractCurrent() {
        if (pages.isEmpty()) return
        val idx = currentIdx()
        val item = pages[idx]
        rebuildTo(listOf(OfficePdf.PageOp(File(file.path), item.index, item.rotation, item.overlay)),
            file.name.substringBeforeLast('.') + " page ${idx + 1}.pdf", done = "Page saved as a PDF in LinkBin")
    }
    fun splitCurrent() {
        if (pages.isEmpty()) return
        val idx = currentIdx()
        if (idx >= pages.size - 1) vm.say("Nothing after this page to split off")
        else {
            val base = file.name.substringBeforeLast('.')
            rebuildTo(pages.take(idx + 1).map { OfficePdf.PageOp(File(file.path), it.index, it.rotation, it.overlay) },
                "$base part 1.pdf", done = "Split part 1 saved in LinkBin")
            rebuildTo(pages.drop(idx + 1).map { OfficePdf.PageOp(File(file.path), it.index, it.rotation, it.overlay) },
                "$base part 2.pdf", done = "Split part 2 saved in LinkBin")
        }
    }
    fun compressCurrent() {
        rebuildTo(pages.map { OfficePdf.PageOp(File(file.path), it.index, it.rotation, it.overlay) },
            file.name.substringBeforeLast('.') + " (compressed).pdf", renderWidth = 900,
            done = "Compressed PDF saved in LinkBin")
    }
    fun saveText() {
        co.launch {
            busy = "Reading text…"
            val text = withContext(Dispatchers.IO) { PdfText.extract(File(file.path)) }
            busy = null
            if (text.isBlank()) vm.say("No readable text found — this PDF may be scanned pictures or use encoded fonts")
            else {
                val out = File(ctx.cacheDir, file.name.substringBeforeLast('.') + ".txt")
                withContext(Dispatchers.IO) { out.writeText(text) }
                vm.addToLibrary(out, out.name, "text/plain", file.folderId, move = true, message = "Text saved in LinkBin")
            }
        }
    }
    fun addBookmarkCurrent() {
        val idx = currentIdx()
        saveBookmarks(bookmarks() + idx)
        vm.say("Bookmarked page ${idx + 1}")
    }
    fun fitPageZoom(): Float {
        if (pages.isEmpty()) return 1f
        val idx = currentIdx()
        val ratio = src?.ratio(pages[idx].index) ?: 0.707f
        val pageHAtFitWidth = viewWdp / ratio
        return (viewHdp / pageHAtFitWidth).coerceIn(0.3f, 3f)
    }
    fun goToPage(i: Int) {
        if (pages.isEmpty()) return
        mode = "read"
        co.launch { listState.scrollToItem(i.coerceIn(pages.indices)) }
    }

    com.blacklabs.linkbin.InnerBackHandler { if (annotate != null) annotate = null else if (ribbonTab != "Home") ribbonTab = "Home" else if (edited) confirmExit = true else onClose() }

    val accent = OfficePalette.Pdf
    val curPage = if (pages.isEmpty()) 0 else listState.firstVisibleItemIndex.coerceIn(pages.indices)
    val mark = vm.prefs.custom("pdf.mark.${file.id}", "").toIntOrNull()?.takeIf { it in pages.indices }

    Column(Modifier.fillMaxSize().background(OfficePalette.CanvasDark).statusBarsPadding().navigationBarsPadding()) {
        OfficeTitleBar(
            accent, Icons.Rounded.PictureAsPdf, file.name,
            "${pages.size} pages" + if (edited) " · edited, not saved" else " · saved",
            onBack = { if (edited) confirmExit = true else onClose() }
        ) {
            IconButton(onClick = { showThumbs = !showThumbs }) {
                Icon(Icons.Rounded.ViewList, "Page thumbnails", tint = if (showThumbs) Color(0xFFFFE066) else Color.White)
            }
            IconButton(onClick = { mode = if (mode == "read") "pages" else "read" }) {
                Icon(if (mode == "read") Icons.Rounded.GridView else Icons.Rounded.MenuBook, "Switch view", tint = Color.White)
            }
            IconButton(onClick = { searchDialog = true }) { Icon(Icons.Rounded.Search, "Search text", tint = Color.White) }
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, "More", tint = Color.White) }
                DropdownMenu(menu, { menu = false }) {
                    DropdownMenuItem(text = { Text("Draw or write on current page") }, onClick = { menu = false; drawCurrent() })
                    DropdownMenuItem(text = { Text("Go to page…") }, onClick = { menu = false; gotoDialog = true })
                    DropdownMenuItem(text = { Text("Merge with other PDFs…") }, onClick = { menu = false; mergePicker.launch(arrayOf("application/pdf")) })
                    DropdownMenuItem(text = { Text("Save all pages as pictures") }, onClick = { menu = false; saveAllPictures() })
                    DropdownMenuItem(text = { Text("Search text…") }, onClick = { menu = false; searchDialog = true })
                    DropdownMenuItem(text = { Text(if (night) "Night mode off" else "Night mode") }, onClick = { menu = false; night = !night })
                    DropdownMenuItem(text = { Text(if (showThumbs) "Hide page thumbnails" else "Show page thumbnails") }, onClick = { menu = false; showThumbs = !showThumbs })
                    DropdownMenuItem(text = { Text("Bookmarks") }, onClick = { menu = false; bookmarksDialog = true })
                    DropdownMenuItem(text = { Text("Add bookmark on this page") }, onClick = { menu = false; addBookmarkCurrent() })
                    DropdownMenuItem(text = { Text("Sign this page…") }, onClick = { menu = false; signatureDialog = true })
                    DropdownMenuItem(text = { Text("Extract current page as PDF") }, onClick = { menu = false; extractCurrent() })
                    DropdownMenuItem(text = { Text("Split after current page") }, onClick = { menu = false; splitCurrent() })
                    DropdownMenuItem(text = { Text("Compress (smaller file)") }, onClick = { menu = false; compressCurrent() })
                    DropdownMenuItem(text = { Text("Pictures to PDF…") }, onClick = { menu = false; imagesPicker.launch(arrayOf("image/*")) })
                    DropdownMenuItem(text = { Text("Save text of this PDF (.txt)") }, onClick = { menu = false; saveText() })
                    DropdownMenuItem(text = { Text("Recent documents") }, onClick = { menu = false; recentsDialog = true })
                    DropdownMenuItem(text = { Text("About PDF limits (outline, forms, password)") }, onClick = { menu = false; limitsDialog = true })
                    DropdownMenuItem(text = { Text("Print or save as PDF") }, onClick = { menu = false; printCurrent() })
                    DropdownMenuItem(text = { Text("Save to phone…") }, onClick = { menu = false; exportTarget.value = File(file.path); saver.launch(file.name) })
                    DropdownMenuItem(text = { Text("Share") }, onClick = { menu = false; vm.shareFile(ctx, file) })
                    DropdownMenuItem(text = { Text("Open in another app") }, onClick = { menu = false; vm.openExternally(ctx, file) })
                }
            }
        }

        Ribbon(listOf("Home", "View", "Annotate", "Organize"), ribbonTab, { ribbonTab = it }, accent, ribbonCollapsed, { ribbonCollapsed = it }) {
            when (ribbonTab) {
                "Home" -> {
                    RibbonGroup("File") {
                        RibbonButton("Save", accent, icon = Icons.Rounded.Save, enabled = edited) { saveEdited(true) }
                        RibbonStack {
                            RibbonSmallButton("Save as new", accent, glyph = "＋") { saveEdited(false) }
                            RibbonSmallButton("Save to phone", accent, icon = Icons.Rounded.FolderOpen) { exportTarget.value = File(file.path); saver.launch(file.name) }
                            RibbonSmallButton("Share", accent, icon = Icons.Rounded.Share) { vm.shareFile(ctx, file) }
                        }
                        RibbonStack {
                            RibbonSmallButton("Print", accent, glyph = "⎙") { printCurrent() }
                            RibbonSmallButton("Recent", accent, icon = Icons.Rounded.History) { recentsDialog = true }
                            RibbonSmallButton("Other app", accent, icon = Icons.Rounded.FolderOpen) { vm.openExternally(ctx, file) }
                        }
                    }
                    RibbonGroup("Find") {
                        RibbonButton("Search", accent, icon = Icons.Rounded.Search) { searchDialog = true }
                        RibbonStack {
                            RibbonSmallButton("Go to page", accent, glyph = "#") { gotoDialog = true }
                            RibbonSmallButton("Bookmarks", accent, icon = Icons.Rounded.Bookmarks) { bookmarksDialog = true }
                            RibbonSmallButton("Add bookmark", accent, icon = Icons.Rounded.BookmarkAdd) { addBookmarkCurrent() }
                        }
                    }
                    RibbonGroup("Page") {
                        RibbonButton("Draw", accent, icon = Icons.Rounded.Brush) { drawCurrent() }
                        RibbonButton("Sign", accent, icon = Icons.Rounded.Edit) { signatureDialog = true }
                    }
                }
                "View" -> {
                    RibbonGroup("Zoom") {
                        RibbonButton("Fit page", accent, icon = Icons.Rounded.PictureAsPdf) { setZoomAnchored(fitPageZoom()) }
                        RibbonStack {
                            RibbonSmallButton("Fit width", accent, glyph = "↔") { setZoomAnchored(1f) }
                            RibbonSmallButton("100%", accent, glyph = "%") { setZoomAnchored(1.6f) }
                        }
                        RibbonStack {
                            RibbonSmallButton("Zoom in", accent, icon = Icons.Rounded.ZoomIn) { setZoomAnchored(zoom * 1.25f) }
                            RibbonSmallButton("Zoom out", accent, icon = Icons.Rounded.ZoomOut) { setZoomAnchored(zoom / 1.25f) }
                        }
                    }
                    RibbonGroup("Show") {
                        RibbonButton("Thumbnails", accent, icon = Icons.Rounded.ViewList, active = showThumbs) { showThumbs = !showThumbs }
                        RibbonStack {
                            RibbonSmallButton(if (mode == "read") "Organize pages" else "Read", accent, icon = if (mode == "read") Icons.Rounded.GridView else Icons.Rounded.MenuBook) { mode = if (mode == "read") "pages" else "read" }
                            RibbonSmallButton("Night mode", accent, icon = Icons.Rounded.Visibility, active = night) { night = !night }
                            RibbonSmallButton("Hide ribbon", accent, glyph = "⌃") { ribbonCollapsed = true }
                        }
                    }
                    RibbonGroup("Navigate") {
                        RibbonStack {
                            RibbonSmallButton("Previous page", accent, icon = Icons.Rounded.KeyboardArrowUp) { goToPage(curPage - 1) }
                            RibbonSmallButton("Next page", accent, icon = Icons.Rounded.KeyboardArrowDown) { goToPage(curPage + 1) }
                            RibbonSmallButton("Go to page", accent, glyph = "#") { gotoDialog = true }
                        }
                        RibbonStack {
                            RibbonSmallButton("Mark page", accent, icon = Icons.Rounded.Bookmark) { vm.prefs.saveCustom("pdf.mark.${file.id}", curPage.toString()); vm.say("Marked page ${curPage + 1}") }
                            if (mark != null) RibbonSmallButton("Go to mark ${mark + 1}", accent, glyph = "⚑") { goToPage(mark) }
                            if (mark != null) RibbonSmallButton("Clear mark", accent, glyph = "∅") { vm.prefs.saveCustom("pdf.mark.${file.id}", "") }
                        }
                    }
                }
                "Annotate" -> {
                    RibbonGroup("Draw") {
                        RibbonButton("Draw on page", accent, icon = Icons.Rounded.Brush) { drawCurrent() }
                        RibbonButton("Sign", accent, icon = Icons.Rounded.Edit) { signatureDialog = true }
                    }
                    RibbonGroup("Notes") {
                        RibbonStack {
                            RibbonSmallButton("Add bookmark", accent, icon = Icons.Rounded.BookmarkAdd) { addBookmarkCurrent() }
                            RibbonSmallButton("Bookmarks", accent, icon = Icons.Rounded.Bookmarks) { bookmarksDialog = true }
                            RibbonSmallButton("Search text", accent, icon = Icons.Rounded.Search) { searchDialog = true }
                        }
                    }
                    RibbonGroup("Save") {
                        RibbonButton("Save", accent, icon = Icons.Rounded.Save, enabled = edited) { saveEdited(true) }
                        RibbonStack {
                            RibbonSmallButton("Save as new", accent, glyph = "＋") { saveEdited(false) }
                        }
                    }
                }
                else -> { // Organize
                    RibbonGroup("Pages") {
                        RibbonButton(if (mode == "read") "Organize" else "Read", accent, icon = Icons.Rounded.GridView, active = mode != "read") { mode = if (mode == "read") "pages" else "read" }
                        RibbonStack {
                            RibbonSmallButton("Rotate page", accent, icon = Icons.Rounded.Refresh) {
                                if (pages.isNotEmpty()) { val i = currentIdx(); pages[i] = pages[i].with(rotation = (pages[i].rotation + 90) % 360); edited = true }
                            }
                            RibbonSmallButton("Duplicate page", accent, icon = Icons.Rounded.ContentCopy) {
                                if (pages.isNotEmpty()) { val i = currentIdx(); pages.add(i + 1, PageItem(pages[i].index, pages[i].rotation, pages[i].overlay)); edited = true }
                            }
                            RibbonSmallButton("Delete page", accent, icon = Icons.Rounded.Delete) {
                                if (pages.size > 1) { pages.removeAt(currentIdx()); edited = true } else vm.say("A PDF needs at least one page")
                            }
                        }
                        RibbonStack {
                            RibbonSmallButton("Reverse order", accent, glyph = "⇅") { pages.reverse(); edited = true }
                            RibbonSmallButton("Rotate all", accent, glyph = "⟳") {
                                pages.indices.forEach { i -> pages[i] = pages[i].with(rotation = (pages[i].rotation + 90) % 360) }
                                edited = true
                            }
                        }
                    }
                    RibbonGroup("Tools") {
                        RibbonStack {
                            RibbonSmallButton("Merge PDFs", accent, glyph = "⊕") { mergePicker.launch(arrayOf("application/pdf")) }
                            RibbonSmallButton("Pictures to PDF", accent, icon = Icons.Rounded.Image) { imagesPicker.launch(arrayOf("image/*")) }
                            RibbonSmallButton("Extract page", accent, glyph = "⤴") { extractCurrent() }
                        }
                        RibbonStack {
                            RibbonSmallButton("Split here", accent, glyph = "✂") { splitCurrent() }
                            RibbonSmallButton("Compress", accent, icon = Icons.Rounded.Archive) { compressCurrent() }
                            RibbonSmallButton("Save pictures", accent, icon = Icons.Rounded.Image) { saveAllPictures() }
                        }
                        RibbonStack {
                            RibbonSmallButton("Save text", accent, glyph = "Tx") { saveText() }
                            RibbonSmallButton("PDF limits", accent, icon = Icons.Rounded.Info) { limitsDialog = true }
                        }
                    }
                }
            }
        }
        busy?.let { Text(it, Modifier.fillMaxWidth().background(accent.copy(alpha = 0.16f)).padding(8.dp), color = Color.White, fontSize = 13.sp) }
        if (edited) {
            Row(Modifier.fillMaxWidth().background(Color(0xFFFFF3CD)).padding(horizontal = 12.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Pages changed", Modifier.weight(1f), color = Color(0xFF664D03), fontWeight = FontWeight.Medium, fontSize = 13.sp)
                TextButton(onClick = { saveEdited(false) }) { Text("Save as new") }
                TextButton(onClick = { saveEdited(true) }) { Text("Save") }
            }
        }

        val s = src
        Row(Modifier.weight(1f).fillMaxWidth()) {
            // left page-thumbnails sidebar, toggleable from the title bar / View tab
            if (showThumbs && mode == "read" && s != null && pages.isNotEmpty()) {
                val marks = bookmarks()
                LazyColumn(
                    Modifier.width(80.dp).fillMaxSize().background(Color(0xFF3A3E46)),
                    contentPadding = PaddingValues(vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    items(pages.size, key = { pages[it].key }) { i ->
                        val img by produceState<ImageBitmap?>(null, pages[i].index) { value = s.page(pages[i].index, 160) }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                Modifier.width(56.dp).aspectRatio(0.72f)
                                    .drawBehind { drawRect(Color.Black.copy(alpha = 0.35f), Offset(2f, 3f), size) }
                                    .background(Color.White)
                                    .border(if (i == curPage) 2.dp else 0.dp, accent)
                                    .clickable { goToPage(i) }
                            ) {
                                img?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit) }
                                if (i in marks) Text("★", Modifier.align(Alignment.TopEnd).padding(2.dp), color = accent, fontSize = 11.sp)
                                if (pages[i].overlay != null) Text("✎", Modifier.align(Alignment.TopStart).padding(2.dp), color = accent, fontSize = 11.sp)
                            }
                            Text("${i + 1}", color = if (i == curPage) Color.White else Color(0xFFB9BEC7), fontSize = 11.sp,
                                fontWeight = if (i == curPage) FontWeight.Bold else FontWeight.Normal, modifier = Modifier.padding(top = 2.dp))
                        }
                    }
                }
                Box(Modifier.width(1.dp).fillMaxSize().background(Color(0xFF2B2F38)))
            }
            Box(Modifier.weight(1f).fillMaxSize()) {
                when {
                    error != null -> Column(Modifier.align(Alignment.Center).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(error!!, color = Color.White)
                        TextButton(onClick = { vm.openExternally(ctx, file) }) { Text("Open in another app") }
                    }
                    s == null -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                    mode == "read" -> BoxWithConstraints(
                        Modifier.fillMaxSize()
                            .pinchZoom { factor, centroid -> setZoomAnchored(zoom * factor, centroid) }
                            .observeDoubleTap { pos -> setZoomAnchored(toggledZoom(zoom, 2.2f), pos) }
                    ) {
                        viewWdp = maxWidth.value; viewHdp = maxHeight.value
                        val density = LocalDensity.current
                        val viewW = maxWidth
                        val pageW = viewW * zoom
                        val renderW = with(density) { (viewW * (Math.round(zoom * 2) / 2f)).toPx() }.toInt().coerceIn(400, 2600)
                        Box(Modifier.fillMaxSize().horizontalScroll(hs, enabled = zoom > 1f).background(if (night) Color.Black else OfficePalette.CanvasDark)) {
                            LazyColumn(state = listState, modifier = Modifier.width(pageW).fillMaxSize(), contentPadding = PaddingValues(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                items(pages.size, key = { pages[it].key }) { i ->
                                    val item = pages[i]
                                    val ratio = remember(item.index) { s.ratio(item.index) }
                                    val img by produceState<ImageBitmap?>(null, item.index, renderW) { value = s.page(item.index, renderW) }
                                    Box(
                                        Modifier.fillMaxWidth().padding(horizontal = 10.dp)
                                            .aspectRatio(if (item.rotation % 180 != 0) 1f / ratio else ratio)
                                            .drawBehind { drawRect(Color.Black.copy(alpha = 0.4f), Offset(4f, 6f), size) }
                                            .background(Color.White)
                                    ) {
                                        img?.let { Image(it, "Page ${i + 1}", Modifier.fillMaxSize().graphicsLayer { rotationZ = item.rotation.toFloat() }, contentScale = ContentScale.Fit,
                                            colorFilter = if (night) ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(-1f,0f,0f,0f,255f, 0f,-1f,0f,0f,255f, 0f,0f,-1f,0f,255f, 0f,0f,0f,1f,0f))) else null) }
                                        item.overlay?.let { ov -> Image(ov.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds) }
                                    }
                                }
                            }
                        }
                    }
                    else -> Column(Modifier.fillMaxSize().background(OfficePalette.CanvasDark)) {
                        LazyVerticalGrid(GridCells.Adaptive(110.dp), Modifier.weight(1f), contentPadding = PaddingValues(10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(pages.size, key = { pages[it].key }) { i ->
                                val item = pages[i]
                                val img by produceState<ImageBitmap?>(null, item.index) { value = s.page(item.index, 300) }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Box(
                                        Modifier.fillMaxWidth().aspectRatio(0.72f)
                                            .drawBehind { drawRect(Color.Black.copy(alpha = 0.35f), Offset(3f, 4f), size) }
                                            .background(Color.White)
                                            .border(if (selectedPage == i) 3.dp else 0.dp, accent)
                                            .clickable { selectedPage = if (selectedPage == i) -1 else i },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        img?.let { Image(it, null, Modifier.fillMaxSize().padding(4.dp).graphicsLayer { rotationZ = item.rotation.toFloat() }, contentScale = ContentScale.Fit) }
                                        if (item.overlay != null) Text("✎", Modifier.align(Alignment.TopEnd).padding(4.dp), color = accent)
                                    }
                                    Text("Page ${i + 1}", color = Color.White, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
                                }
                            }
                        }
                        if (selectedPage in pages.indices) {
                            LazyRow(Modifier.fillMaxWidth().background(OfficePalette.Chrome), contentPadding = PaddingValues(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                item { OutlinedButton(onClick = { val p = pages[selectedPage]; pages[selectedPage] = p.with(rotation = (p.rotation + 90) % 360); edited = true }) { Text("Rotate ⟳") } }
                                item { OutlinedButton(onClick = { if (selectedPage > 0) { val p = pages.removeAt(selectedPage); pages.add(selectedPage - 1, p); selectedPage--; edited = true } }) { Text("◀ Move") } }
                                item { OutlinedButton(onClick = { if (selectedPage < pages.size - 1) { val p = pages.removeAt(selectedPage); pages.add(selectedPage + 1, p); selectedPage++; edited = true } }) { Text("Move ▶") } }
                                item { OutlinedButton(onClick = { pages.add(selectedPage + 1, PageItem(pages[selectedPage].index, pages[selectedPage].rotation, pages[selectedPage].overlay)); edited = true }) { Text("Duplicate") } }
                                item { OutlinedButton(onClick = {
                                    pages.reverse()
                                    selectedPage = pages.lastIndex - selectedPage
                                    edited = true
                                }) { Text("Reverse order") } }
                                item { OutlinedButton(onClick = {
                                    pages.indices.forEach { i -> pages[i] = pages[i].with(rotation = (pages[i].rotation + 90) % 360) }
                                    edited = true
                                }) { Text("Rotate all") } }
                                item { OutlinedButton(onClick = { annotate = pages[selectedPage] }) { Icon(Icons.Rounded.Edit, null, Modifier.size(16.dp)); Text(" Draw") } }
                                item {
                                    OutlinedButton(onClick = {
                                        val p = pages[selectedPage]
                                        co.launch {
                                            val b = s.bitmap(p.index, 1654)
                                            val f = File(ctx.cacheDir, "page.jpg")
                                            withContext(Dispatchers.IO) { FileOutputStream(f).use { b.compress(Bitmap.CompressFormat.JPEG, 92, it) } }
                                            vm.addToLibrary(f, file.name.substringBeforeLast('.') + " page ${selectedPage + 1}.jpg", "image/jpeg", file.folderId, move = true, message = "Page saved as a picture")
                                        }
                                    }) { Text("Save as picture") }
                                }
                                item { Button(onClick = { if (pages.size > 1) { pages.removeAt(selectedPage); selectedPage = -1; edited = true } else vm.say("A PDF needs at least one page") }) { Text("Delete") } }
                            }
                        } else {
                            Text("Tap a page to rotate, move, duplicate, draw on, save or delete it.", Modifier.fillMaxWidth().background(OfficePalette.Chrome).padding(12.dp), fontSize = 13.sp, color = OfficePalette.Muted)
                        }
                    }
                }
            }
        }
        OfficeStatusBar(
            accent, zoom, 0.5f, 5f, onZoom = { setZoomAnchored(it) },
            onFitPage = { setZoomAnchored(fitPageZoom()) },
            onFitWidth = { setZoomAnchored(1f) },
            onActualSize = { setZoomAnchored(1.6f) }
        ) {
            StatusText("Page ${if (pages.isEmpty()) 0 else curPage + 1} of ${pages.size}") { gotoDialog = true }
            if (edited) StatusText("● Edited")
            if (night) StatusText("Night")
        }
    }

    annotate?.let { item ->
        val s = src ?: return@let
        AnnotatePage(s, item, onCancel = { annotate = null }) { overlay ->
            val i = pages.indexOfFirst { it.key == item.key }
            if (i >= 0) pages[i] = item.with(overlay = overlay)
            co.launch(Dispatchers.IO) {
                try {
                    val f = File(OfficeDrafts.annotationDir(ctx, file), "page-${item.index}.png")
                    FileOutputStream(f).use { overlay.compress(Bitmap.CompressFormat.PNG, 100, it) }
                } catch (_: Exception) { }
            }
            edited = true
            annotate = null
        }
    }

    if (bookmarksDialog) {
        AlertDialog(
            onDismissRequest = { bookmarksDialog = false },
            title = { Text("Bookmarks") },
            text = {
                Column {
                    Text("This PDF's own outline (table of contents) can't be read by Android's PDF renderer, so LinkBin keeps your bookmarks for this file instead.", fontSize = 13.sp)
                    val marks = bookmarks()
                    if (marks.isEmpty()) Text("No bookmarks yet. Use “Add bookmark on this page” in the menu.", Modifier.padding(top = 8.dp))
                    marks.forEach { m ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = { bookmarksDialog = false; mode = "read"; co.launch { listState.scrollToItem(m) } }) { Text("Page ${m + 1}") }
                            TextButton(onClick = { saveBookmarks(bookmarks() - m) }) { Text("Remove") }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { bookmarksDialog = false }) { Text("Close") } }
        )
    }
    if (searchDialog) {
        var query by remember { mutableStateOf("") }
        var results by remember { mutableStateOf<List<Int>?>(null) }
        var searching by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { searchDialog = false },
            title = { Text("Search text") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(query, { query = it }, label = { Text("Find in this PDF") }, singleLine = true)
                    if (searching) Text("Searching…")
                    results?.let { r ->
                        if (r.isEmpty()) Text("Not found. Scanned PDFs and some encoded fonts have no readable text layer.")
                        else {
                            Text("Found on ${r.size} page(s):")
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(r.size) { i ->
                                    OutlinedButton(onClick = { searchDialog = false; mode = "read"; co.launch { listState.scrollToItem(r[i].coerceIn(pages.indices)) } }) { Text("${r[i] + 1}") }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    searching = true
                    co.launch {
                        results = withContext(Dispatchers.IO) { PdfText.search(File(file.path), query) }
                        searching = false
                    }
                }) { Text("Search") }
            },
            dismissButton = { TextButton(onClick = { searchDialog = false }) { Text("Close") } }
        )
    }
    if (signatureDialog) {
        SignaturePad(
            onCancel = { signatureDialog = false },
            onDone = { sig ->
                signatureDialog = false
                val idx = (if (mode == "read") listState.firstVisibleItemIndex else selectedPage.coerceAtLeast(0)).coerceIn(0, pages.size - 1)
                val item = pages[idx]
                val ratio = src?.ratio(item.index) ?: 0.707f
                val w = 1400
                val h = (w / ratio).toInt()
                val overlay = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                val canvas = android.graphics.Canvas(overlay)
                item.overlay?.let { canvas.drawBitmap(it, null, android.graphics.RectF(0f, 0f, w.toFloat(), h.toFloat()), null) }
                val sw = w * 0.42f
                val sh = sw * sig.height / sig.width
                canvas.drawBitmap(sig, null, android.graphics.RectF(w - sw - 60f, h - sh - 80f, w - 60f, h - 80f), null)
                pages[idx] = item.with(overlay = overlay)
                co.launch(Dispatchers.IO) {
                    try {
                        val f = File(OfficeDrafts.annotationDir(ctx, file), "page-${item.index}.png")
                        FileOutputStream(f).use { overlay.compress(Bitmap.CompressFormat.PNG, 100, it) }
                    } catch (_: Exception) { }
                }
                edited = true
                vm.say("Signature added to page ${idx + 1} — save the PDF to burn it in")
            }
        )
    }
    if (limitsDialog) {
        AlertDialog(
            onDismissRequest = { limitsDialog = false },
            title = { Text("About PDF limits") },
            text = {
                Text(
                    "Android's built-in PDF renderer can display and print pages, but it cannot:\n\n" +
                    "• read a PDF's outline / table of contents — use Bookmarks instead\n" +
                    "• fill in PDF form fields\n" +
                    "• add or remove a password, or open password-protected PDFs\n\n" +
                    "LinkBin won't fake these. For those, open the file in another app. " +
                    "Highlighting, drawing, notes and signatures are kept as an overlay layer saved with the file in LinkBin, " +
                    "and are burned into the pages when you save an edited copy. Text search works when the PDF has a readable text layer."
                )
            },
            confirmButton = { TextButton(onClick = { limitsDialog = false }) { Text("Got it") } }
        )
    }
    if (recentsDialog) {
        AlertDialog(
            onDismissRequest = { recentsDialog = false },
            title = { Text("Recent documents") },
            text = {
                Column {
                    val recents = OfficeRecents.list(vm)
                    if (recents.isEmpty()) Text("Nothing yet.")
                    recents.forEach { (n, _, k) -> Text("• $n  ($k)", Modifier.padding(vertical = 4.dp)) }
                }
            },
            confirmButton = { TextButton(onClick = { recentsDialog = false }) { Text("Close") } }
        )
    }

    if (gotoDialog) {
        var t by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { gotoDialog = false }, title = { Text("Go to page") },
            text = { OutlinedTextField(t, { t = it.filter { c -> c.isDigit() } }, label = { Text("1 to ${pages.size}") }, singleLine = true) },
            confirmButton = { TextButton(onClick = { val n = t.toIntOrNull(); if (n != null) co.launch { mode = "read"; listState.scrollToItem((n - 1).coerceIn(0, pages.size - 1)) }; gotoDialog = false }) { Text("Go") } },
            dismissButton = { TextButton(onClick = { gotoDialog = false }) { Text("Cancel") } }
        )
    }
    if (confirmExit) {
        AlertDialog(
            onDismissRequest = { confirmExit = false },
            title = { Text("Save your page changes?") },
            confirmButton = { TextButton(onClick = { confirmExit = false; saveEdited(false); onClose() }) { Text("Save as new PDF") } },
            dismissButton = {
                Row {
                    TextButton(onClick = { confirmExit = false; onClose() }) { Text("Discard") }
                    TextButton(onClick = { confirmExit = false }) { Text("Cancel") }
                }
            }
        )
    }
}

@Composable
private fun AnnotatePage(src: PdfSource, item: PageItem, onCancel: () -> Unit, onDone: (Bitmap) -> Unit) {
    val state = remember { MarkupState() }
    val img by produceState<Bitmap?>(null, item.index) { value = src.bitmap(item.index, 1400) }
    val cs = MaterialTheme.colorScheme
    com.blacklabs.linkbin.InnerBackHandler { onCancel() }
    Column(Modifier.fillMaxSize().background(Color(0xFF1E2128)).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().background(OfficePalette.Pdf).padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onCancel) { Text("Cancel", color = Color.White) }
            Text("Draw on page", Modifier.weight(1f), fontWeight = FontWeight.SemiBold, color = Color.White)
            Button(onClick = {
                val base = img ?: return@Button
                val ov = Bitmap.createBitmap(base.width, base.height, Bitmap.Config.ARGB_8888)
                item.overlay?.let { old -> android.graphics.Canvas(ov).drawBitmap(old, null, android.graphics.RectF(0f, 0f, ov.width.toFloat(), ov.height.toFloat()), null) }
                state.renderOnto(ov)
                onDone(ov)
            }) { Text("Done") }
        }
        Box(Modifier.weight(1f).fillMaxWidth().padding(8.dp), contentAlignment = Alignment.Center) {
            val b = img
            if (b == null) CircularProgressIndicator() else {
                val composed = remember(b) {
                    val c = b.copy(Bitmap.Config.ARGB_8888, true)
                    item.overlay?.let { android.graphics.Canvas(c).drawBitmap(it, null, android.graphics.RectF(0f, 0f, c.width.toFloat(), c.height.toFloat()), null) }
                    c.asImageBitmap()
                }
                MarkupSurface(composed, state, Modifier.fillMaxSize())
            }
        }
        Surface(color = cs.surface) { MarkupTools(state, Modifier.fillMaxWidth().padding(vertical = 6.dp)) }
    }
}


/** Draw-your-signature pad; returns a transparent bitmap of the strokes. */
@Composable
private fun SignaturePad(onCancel: () -> Unit, onDone: (Bitmap) -> Unit) {
    val strokes = remember { mutableStateListOf<List<androidx.compose.ui.geometry.Offset>>() }
    var live by remember { mutableStateOf<List<androidx.compose.ui.geometry.Offset>>(emptyList()) }
    val cs = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text("Sign") },
        text = {
            Column {
                Text("Draw your signature. It is placed at the bottom of the current page.", fontSize = 13.sp)
                Box(
                    Modifier.fillMaxWidth().height(180.dp).padding(top = 8.dp)
                        .clip(RoundedCornerShape(10.dp)).background(Color.White)
                        .border(1.dp, cs.outline, RoundedCornerShape(10.dp))
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragStart = { live = listOf(it) },
                                onDrag = { change, _ -> live = live + change.position; change.consume() },
                                onDragEnd = { if (live.size > 1) strokes.add(live); live = emptyList() }
                            )
                        }
                ) {
                    androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                        for (stroke in strokes + listOf(live)) {
                            for (i in 1 until stroke.size) {
                                drawLine(Color(0xFF1B2A6B), stroke[i - 1], stroke[i], strokeWidth = 5f,
                                    cap = androidx.compose.ui.graphics.StrokeCap.Round)
                            }
                        }
                    }
                }
                TextButton(onClick = { strokes.clear(); live = emptyList() }) { Text("Clear") }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (strokes.isEmpty()) { onCancel(); return@TextButton }
                val all = strokes.flatten()
                val minX = all.minOf { it.x }; val maxX = all.maxOf { it.x }
                val minY = all.minOf { it.y }; val maxY = all.maxOf { it.y }
                val w = (maxX - minX + 40).toInt().coerceAtLeast(60)
                val h = (maxY - minY + 40).toInt().coerceAtLeast(40)
                val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                val canvas = android.graphics.Canvas(bmp)
                val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                    color = android.graphics.Color.rgb(27, 42, 107)
                    style = android.graphics.Paint.Style.STROKE
                    strokeWidth = 5f
                    strokeCap = android.graphics.Paint.Cap.ROUND
                    strokeJoin = android.graphics.Paint.Join.ROUND
                }
                for (stroke in strokes) {
                    val path = android.graphics.Path()
                    stroke.forEachIndexed { i, o ->
                        val x = o.x - minX + 20f; val y = o.y - minY + 20f
                        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    canvas.drawPath(path, paint)
                }
                onDone(bmp)
            }) { Text("Place signature") }
        },
        dismissButton = { TextButton(onClick = onCancel) { Text("Cancel") } }
    )
}

/** Hands a PDF file to Android's print system (print, or "Save as PDF"). */
class FilePrintAdapter(private val file: File, private val name: String) : PrintDocumentAdapter() {
    override fun onLayout(old: PrintAttributes?, new: PrintAttributes?, cancel: CancellationSignal?, cb: PrintDocumentAdapter.LayoutResultCallback, extras: Bundle?) {
        if (cancel?.isCanceled == true) { cb.onLayoutCancelled(); return }
        cb.onLayoutFinished(PrintDocumentInfo.Builder(name).setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT).build(), true)
    }

    override fun onWrite(pages: Array<out PageRange>?, dest: ParcelFileDescriptor, cancel: CancellationSignal?, cb: PrintDocumentAdapter.WriteResultCallback) {
        try {
            file.inputStream().use { i -> FileOutputStream(dest.fileDescriptor).use { o -> i.copyTo(o) } }
            cb.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
        } catch (e: Exception) { cb.onWriteFailed(e.message) }
    }
}
