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
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Edit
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.blacklabs.linkbin.VaultViewModel
import com.blacklabs.linkbin.data.FileEntity
import com.blacklabs.linkbin.office.OfficePdf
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
    val cs = MaterialTheme.colorScheme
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

    LaunchedEffect(file.id) {
        try {
            val s = withContext(Dispatchers.IO) { PdfSource(File(file.path)) }
            src = s
            pages.clear(); repeat(s.count) { pages.add(PageItem(it)) }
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

    BackHandler { if (annotate != null) annotate = null else if (edited) confirmExit = true else onClose() }

    Column(Modifier.fillMaxSize().background(Color(0xFF2B2F38)).statusBarsPadding().navigationBarsPadding()) {
        if (pages.isNotEmpty() && mode == "read") {
            val key = "pdf.mark.${file.id}"
            val mark = vm.prefs.custom(key, "").toIntOrNull()?.takeIf { it in pages.indices }
            val page = listState.firstVisibleItemIndex.coerceIn(pages.indices)
            com.blacklabs.linkbin.ui.common.ToolControls("Page ${page + 1} / ${pages.size}", listOf("Mark page") +
                (if (mark != null) listOf("Go to ${mark + 1}", "Clear mark") else emptyList()) + "Fit width") {
                when (it) {
                    "Mark page" -> vm.prefs.saveCustom(key, page.toString())
                    "Clear mark" -> vm.prefs.saveCustom(key, "")
                    "Fit width" -> zoom = 1f
                    else -> if (mark != null) co.launch { listState.scrollToItem(mark) }
                }
            }
        }
        Surface(color = cs.surface) {
            Row(Modifier.fillMaxWidth().background(androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(cs.primaryContainer, cs.surface))).padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { if (edited) confirmExit = true else onClose() }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
                Column(Modifier.weight(1f)) {
                    Text(file.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${pages.size} pages" + if (edited) " · edited" else "", fontSize = 11.sp, color = cs.onSurfaceVariant)
                }
                IconButton(onClick = { mode = if (mode == "read") "pages" else "read" }) { Icon(if (mode == "read") Icons.Rounded.GridView else Icons.Rounded.MenuBook, "Switch view") }
                if (mode == "read") {
                    IconButton(onClick = { zoom = (zoom - 0.5f).coerceAtLeast(1f) }) { Icon(Icons.Rounded.ZoomOut, "Zoom out") }
                    IconButton(onClick = { zoom = (zoom + 0.5f).coerceAtMost(4f) }) { Icon(Icons.Rounded.ZoomIn, "Zoom in") }
                }
                Box {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, "More") }
                    DropdownMenu(menu, { menu = false }) {
                        DropdownMenuItem(text = { Text("Draw or write on current page") }, onClick = {
                            menu = false
                            val idx = if (mode == "read") listState.firstVisibleItemIndex else selectedPage.coerceAtLeast(0)
                            annotate = pages.getOrNull(idx)
                        })
                        DropdownMenuItem(text = { Text("Go to page…") }, onClick = { menu = false; gotoDialog = true })
                        DropdownMenuItem(text = { Text("Merge with other PDFs…") }, onClick = { menu = false; mergePicker.launch(arrayOf("application/pdf")) })
                        DropdownMenuItem(text = { Text("Save all pages as pictures") }, onClick = {
                            menu = false
                            val s = src ?: return@DropdownMenuItem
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
                        })
                        DropdownMenuItem(text = { Text("Print or save as PDF") }, onClick = {
                            menu = false
                            val pm = ctx.getSystemService(android.content.Context.PRINT_SERVICE) as PrintManager
                            pm.print(file.name, FilePrintAdapter(File(file.path), file.name), PrintAttributes.Builder().build())
                        })
                        DropdownMenuItem(text = { Text("Save to phone…") }, onClick = { menu = false; exportTarget.value = File(file.path); saver.launch(file.name) })
                        DropdownMenuItem(text = { Text("Share") }, onClick = { menu = false; vm.shareFile(ctx, file) })
                        DropdownMenuItem(text = { Text("Open in another app") }, onClick = { menu = false; vm.openExternally(ctx, file) })
                    }
                }
            }
        }
        busy?.let { Text(it, Modifier.fillMaxWidth().background(cs.primaryContainer).padding(8.dp), color = cs.onPrimaryContainer, fontSize = 13.sp) }
        if (edited) {
            Row(Modifier.fillMaxWidth().background(cs.secondaryContainer).padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Pages changed", Modifier.weight(1f), color = cs.onSecondaryContainer, fontWeight = FontWeight.Medium)
                TextButton(onClick = { saveEdited(false) }) { Text("Save as new") }
                TextButton(onClick = { saveEdited(true) }) { Text("Save") }
            }
        }

        val s = src
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when {
                error != null -> Column(Modifier.align(Alignment.Center).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(error!!, color = Color.White)
                    TextButton(onClick = { vm.openExternally(ctx, file) }) { Text("Open in another app") }
                }
                s == null -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                mode == "read" -> BoxWithConstraints(
                    Modifier.fillMaxSize().pointerInput(Unit) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            do {
                                val ev = awaitPointerEvent()
                                if (ev.changes.count { it.pressed } >= 2) {
                                    val z = ev.calculateZoom()
                                    if (z != 1f) { zoom = (zoom * z).coerceIn(1f, 4f); ev.changes.forEach { it.consume() } }
                                }
                            } while (ev.changes.any { it.pressed })
                        }
                    }
                ) {
                    val density = LocalDensity.current
                    val viewW = maxWidth
                    val pageW = viewW * zoom
                    val renderW = with(density) { (viewW * (Math.round(zoom * 2) / 2f)).toPx() }.toInt().coerceIn(400, 2600)
                    val hs = rememberScrollState()
                    Box(Modifier.fillMaxSize().horizontalScroll(hs, enabled = zoom > 1f)) {
                        LazyColumn(state = listState, modifier = Modifier.width(pageW).fillMaxSize(), contentPadding = PaddingValues(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(pages.size, key = { pages[it].key }) { i ->
                                val item = pages[i]
                                val ratio = remember(item.index) { s.ratio(item.index) }
                                val img by produceState<ImageBitmap?>(null, item.index, renderW) { value = s.page(item.index, renderW) }
                                Box(
                                    Modifier.fillMaxWidth().padding(horizontal = 8.dp)
                                        .aspectRatio(if (item.rotation % 180 != 0) 1f / ratio else ratio)
                                        .background(Color.White)
                                ) {
                                    img?.let { Image(it, "Page ${i + 1}", Modifier.fillMaxSize().graphicsLayer { rotationZ = item.rotation.toFloat() }, contentScale = ContentScale.Fit) }
                                    item.overlay?.let { ov -> Image(ov.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds) }
                                    Text("${i + 1}", Modifier.align(Alignment.BottomEnd).padding(6.dp).clip(RoundedCornerShape(8.dp)).background(Color(0x99000000)).padding(horizontal = 8.dp, vertical = 2.dp), color = Color.White, fontSize = 11.sp)
                                }
                            }
                        }
                    }
                    Text(
                        "${(listState.firstVisibleItemIndex + 1).coerceAtMost(pages.size)} / ${pages.size}",
                        Modifier.align(Alignment.TopCenter).padding(top = 10.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xAA000000)).padding(horizontal = 12.dp, vertical = 4.dp),
                        color = Color.White, fontSize = 12.sp
                    )
                }
                else -> Column(Modifier.fillMaxSize()) {
                    LazyVerticalGrid(GridCells.Adaptive(110.dp), Modifier.weight(1f), contentPadding = PaddingValues(10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(pages.size, key = { pages[it].key }) { i ->
                            val item = pages[i]
                            val img by produceState<ImageBitmap?>(null, item.index) { value = s.page(item.index, 300) }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(
                                    Modifier.fillMaxWidth().aspectRatio(0.72f).clip(RoundedCornerShape(8.dp)).background(Color.White)
                                        .border(if (selectedPage == i) 3.dp else 0.dp, cs.primary, RoundedCornerShape(8.dp))
                                        .clickable { selectedPage = if (selectedPage == i) -1 else i },
                                    contentAlignment = Alignment.Center
                                ) {
                                    img?.let { Image(it, null, Modifier.fillMaxSize().padding(4.dp).graphicsLayer { rotationZ = item.rotation.toFloat() }, contentScale = ContentScale.Fit) }
                                    if (item.overlay != null) Text("✎", Modifier.align(Alignment.TopEnd).padding(4.dp), color = cs.primary)
                                }
                                Text("Page ${i + 1}", color = Color.White, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
                            }
                        }
                    }
                    if (selectedPage in pages.indices) {
                        LazyRow(Modifier.fillMaxWidth().background(cs.surface), contentPadding = PaddingValues(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                        Text("Tap a page to rotate, move, duplicate, draw on, save or delete it.", Modifier.fillMaxWidth().background(cs.surface).padding(12.dp), fontSize = 13.sp, color = cs.onSurfaceVariant)
                    }
                }
            }
        }
    }

    annotate?.let { item ->
        val s = src ?: return@let
        AnnotatePage(s, item, onCancel = { annotate = null }) { overlay ->
            val i = pages.indexOfFirst { it.key == item.key }
            if (i >= 0) pages[i] = item.with(overlay = overlay)
            edited = true
            annotate = null
        }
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
    BackHandler { onCancel() }
    Column(Modifier.fillMaxSize().background(Color(0xFF1E2128)).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().background(cs.surface).padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onCancel) { Text("Cancel") }
            Text("Draw on page", Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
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
