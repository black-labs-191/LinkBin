package com.blacklabs.linkbin.ui.files

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.blacklabs.linkbin.DragPayload
import com.blacklabs.linkbin.PinAsk
import com.blacklabs.linkbin.VaultViewModel
import com.blacklabs.linkbin.data.FileEntity
import com.blacklabs.linkbin.data.FolderEntity
import com.blacklabs.linkbin.data.LinkEntity
import com.blacklabs.linkbin.ui.common.AlertDialog
import com.blacklabs.linkbin.ui.common.ConfirmDialog
import com.blacklabs.linkbin.ui.common.DragGhost
import com.blacklabs.linkbin.ui.common.DragHandle
import com.blacklabs.linkbin.ui.common.DropUpBar
import com.blacklabs.linkbin.ui.common.EdgeScroll
import com.blacklabs.linkbin.ui.common.FolderIcon
import com.blacklabs.linkbin.ui.common.FolderPickerDialog
import com.blacklabs.linkbin.ui.common.Icon
import com.blacklabs.linkbin.ui.common.IconPickerDialog
import com.blacklabs.linkbin.ui.common.PasteBar
import com.blacklabs.linkbin.ui.common.SelectTick
import com.blacklabs.linkbin.ui.common.SelectionBar
import com.blacklabs.linkbin.ui.common.SingleInputDialog
import com.blacklabs.linkbin.ui.common.TabTitle
import com.blacklabs.linkbin.ui.common.dragToSelect
import com.blacklabs.linkbin.ui.common.dropHighlight
import com.blacklabs.linkbin.ui.common.dropTarget
import com.blacklabs.linkbin.ui.common.keyAt
import com.blacklabs.linkbin.ui.common.rememberDropZone
import com.blacklabs.linkbin.ui.common.rememberEdgeSpeed
import com.blacklabs.linkbin.ui.common.sizeText
import com.blacklabs.linkbin.ui.explorer.ViewOptionsRow
import java.text.DateFormat
import java.util.Date

class KindStyle(val icon: ImageVector, val color: Color, val label: String) {
    companion object {
        fun of(kind: String): KindStyle = when (kind) {
            "pdf" -> KindStyle(Icons.Rounded.PictureAsPdf, Color(0xFFE5384F), "PDF")
            "doc" -> KindStyle(Icons.Rounded.Description, Color(0xFF2F6BD6), "Document")
            "sheet" -> KindStyle(Icons.Rounded.TableChart, Color(0xFF289650), "Spreadsheet")
            "image" -> KindStyle(Icons.Rounded.Image, Color(0xFFE6A032), "Image")
            "video" -> KindStyle(Icons.Rounded.VideoFile, Color(0xFFD6336C), "Video")
            "audio" -> KindStyle(Icons.Rounded.AudioFile, Color(0xFF8259DC), "Audio")
            "apk" -> KindStyle(Icons.Rounded.Android, Color(0xFF3DAA5C), "App (APK)")
            "archive" -> KindStyle(Icons.Rounded.FolderZip, Color(0xFF8D6E63), "Archive")
            else -> KindStyle(Icons.Rounded.InsertDriveFile, Color(0xFF607D8B), "File")
        }
    }
}

private val Filters = listOf(
    "All" to emptySet<String>(),
    "PDFs & Docs" to setOf("pdf", "doc"),
    "Sheets" to setOf("sheet"),
    "Media" to setOf("image", "video", "audio"),
    "APKs" to setOf("apk"),
    "Other" to setOf("archive", "other")
)

/**
 * LinkFiles: folders first, then the links saved in the open folder, then its files.
 * The top level never dumps every link flat — links without a folder live behind the
 * "Unsorted links" row. Moving things is cut/copy, browse, paste (the picker stays as
 * a secondary route in the selection bar).
 */
@Composable
fun FilesScreen(vm: VaultViewModel, padding: PaddingValues, onUpload: () -> Unit) {
    val ctx = LocalContext.current
    val prefs = vm.prefs
    val files by vm.files.collectAsStateWithLifecycle()
    val folders by vm.folders.collectAsStateWithLifecycle()
    val links by vm.allLinks.collectAsStateWithLifecycle()

    var renaming by remember { mutableStateOf<FileEntity?>(null) }
    var moving by remember { mutableStateOf<FileEntity?>(null) }
    var deleting by remember { mutableStateOf<FileEntity?>(null) }
    var deletingLink by remember { mutableStateOf<LinkEntity?>(null) }
    var renamingFolder by remember { mutableStateOf<FolderEntity?>(null) }
    var iconForFolder by remember { mutableStateOf<FolderEntity?>(null) }
    var newMenu by remember { mutableStateOf(false) }
    var newFolder by remember { mutableStateOf(false) }
    var sel by remember { mutableStateOf(setOf<String>()) }
    var askDeleteMany by remember { mutableStateOf(false) }
    var deepDelete by remember { mutableStateOf(false) }
    var moveMany by remember { mutableStateOf(false) }
    var copyMany by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var showUnsorted by remember { mutableStateOf(false) }
    var view by remember { mutableStateOf(prefs.custom("lf.view", "list")) }
    var sort by remember {
        mutableStateOf(prefs.custom("lf.sort", when (prefs.custom("files.order", "Default")) {
            "Largest" -> "size"; "Recent" -> "date"; else -> "name"
        }))
    }
    val exportTarget = remember { mutableStateOf<FileEntity?>(null) }
    val saver = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.CreateDocument("*/*")) { uri ->
        val f = exportTarget.value
        if (uri != null && f != null) vm.exportFileTo(f, uri)
        exportTarget.value = null
    }

    val kinds = vm.filesKinds
    val current = vm.filesFolder?.let { id -> folders.firstOrNull { it.id == id } }
    if (vm.filesFolder != null && current == null) vm.filesFolder = null
    val searching = query.isNotBlank()
    val filtering = kinds.isNotEmpty()

    val byId = folders.associateBy { it.id }
    val path = ArrayList<FolderEntity>()
    run {
        var c = current
        var guard = 0
        while (c != null && guard++ < 64) { path.add(0, c); c = c.parentId?.let { byId[it] } }
    }

    // Links with no folder (or a folder that no longer exists) are "unsorted".
    val unsortedLinks = remember(links, folders) {
        links.filter { it.folderId == null || it.folderId !in byId }
    }

    fun <T> sorted(list: List<T>, name: (T) -> String, date: (T) -> Long, size: (T) -> Long, type: (T) -> String): List<T> =
        when (sort) {
            "date" -> list.sortedByDescending(date)
            "size" -> list.sortedByDescending(size)
            "type" -> list.sortedWith(compareBy<T> { type(it).lowercase() }.thenBy { name(it).lowercase() })
            else -> list.sortedBy { name(it).lowercase() }
        }

    val q = query.trim().lowercase()
    val shownFolders: List<FolderEntity> = remember(folders, vm.filesFolder, searching, filtering, showUnsorted, q, sort) {
        val base = when {
            searching -> folders.filter { it.name.lowercase().contains(q) }
            filtering || showUnsorted -> emptyList()
            else -> folders.filter { it.parentId == vm.filesFolder }
        }
        sorted(base, { it.name }, { it.createdAt }, { 0L }, { "" })
    }
    val shownLinks: List<LinkEntity> = remember(links, unsortedLinks, vm.filesFolder, searching, filtering, showUnsorted, q, sort) {
        val base = when {
            searching -> links.filter {
                it.displayTitle().lowercase().contains(q) || it.url.lowercase().contains(q) || it.domain.lowercase().contains(q)
            }
            filtering -> emptyList()
            showUnsorted -> unsortedLinks
            vm.filesFolder == null -> emptyList()   // top level: folders + Unsorted row, never a flat link dump
            else -> links.filter { it.folderId == vm.filesFolder }
        }
        sorted(base, { it.displayTitle() }, { it.createdAt }, { 0L }, { it.domain })
    }
    val shownFiles: List<FileEntity> = remember(files, vm.filesFolder, searching, filtering, showUnsorted, kinds, q, sort) {
        val base = when {
            searching -> files.filter { it.name.lowercase().contains(q) }
            filtering -> files.filter { it.kind in kinds }
            showUnsorted -> emptyList()
            else -> files.filter { it.folderId == vm.filesFolder }
        }
        sorted(base, { it.name }, { it.createdAt }, { it.size }, { it.kind })
    }
    val showUnsortedRow = !searching && !filtering && !showUnsorted && vm.filesFolder == null && unsortedLinks.isNotEmpty()

    val keys: List<String> = (if (showUnsortedRow) listOf("unsorted") else emptyList()) +
        shownFolders.map { "d" + it.id } + shownLinks.map { "l" + it.id } + shownFiles.map { "f" + it.id }
    val selecting = sel.isNotEmpty()
    val selFolders = folders.filter { "d" + it.id in sel }
    val selLinks = links.filter { "l" + it.id in sel }
    val selFiles = files.filter { "f" + it.id in sel }
    fun toggle(k: String) { sel = if (k in sel) sel - k else sel + k }
    fun payload() = DragPayload(
        folders = selFolders.map { it.id }, links = selLinks.map { it.id }, files = selFiles.map { it.id },
        label = listOfNotNull(
            selFolders.size.takeIf { it > 0 }?.let { "$it folder(s)" },
            selLinks.size.takeIf { it > 0 }?.let { "$it link(s)" },
            selFiles.size.takeIf { it > 0 }?.let { "$it file(s)" }
        ).joinToString(" + ")
    )
    LaunchedEffect(vm.filesFolder, kinds, showUnsorted) { sel = emptySet() }
    if (selecting) androidx.activity.compose.BackHandler { sel = emptySet() }
    else if (showUnsorted) androidx.activity.compose.BackHandler { showUnsorted = false }
    else if (searching) androidx.activity.compose.BackHandler { query = "" }

    val treeSaver = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) vm.exportFilesToTree(selFiles, uri)
        sel = emptySet()
    }
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    val edge = rememberEdgeSpeed()
    val haptic = LocalHapticFeedback.current
    val latestKeys = rememberUpdatedState(keys)
    val selector = remember { com.blacklabs.linkbin.ui.common.DragSelector({ latestKeys.value }, { sel }, { s -> sel = s.filterIsInstance<String>().toSet() }) }
    EdgeScroll(edge.floatValue) { sp -> listState.scrollBy(sp) }
    val zone = rememberDropZone()
    val onDrop: (DragPayload, Long) -> Unit = { p, target -> vm.askDrop(p, target); sel = emptySet() }

    fun folderCount(f: FolderEntity): Int =
        folders.count { it.parentId == f.id } + links.count { it.folderId == f.id } + files.count { it.folderId == f.id }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(top = padding.calculateTopPadding())) {
            if (selecting) SelectionBar(
                count = sel.size, total = keys.size,
                onClose = { sel = emptySet() }, onSelectAll = { sel = keys.toSet() }, onSelectNone = { sel = emptySet() },
                modifier = Modifier.padding(top = 8.dp),
                actions = {
                    IconButton(onClick = { vm.cutOrCopy(payload(), copy = false); sel = emptySet() }) { Icon(Icons.Rounded.ContentCut, "Cut") }
                    IconButton(onClick = { vm.cutOrCopy(payload(), copy = true); sel = emptySet() }) { Icon(Icons.Rounded.ContentCopy, "Copy") }
                    if (selFiles.isNotEmpty() || selLinks.isNotEmpty()) IconButton(onClick = {
                        if (selFiles.isNotEmpty()) vm.shareFiles(ctx, selFiles)
                        if (selLinks.isNotEmpty()) vm.shareLinks(ctx, selLinks)
                    }) { Icon(Icons.Rounded.Share, "Share") }
                    IconButton(onClick = { moveMany = true }) { Icon(Icons.Rounded.DriveFileMove, "Move to…") }
                    IconButton(onClick = { deepDelete = false; askDeleteMany = true }) { Icon(Icons.Rounded.Delete, "Delete") }
                },
                menu = { close ->
                    DropdownMenuItem(text = { Text("Copy to…") }, onClick = { close(); copyMany = true })
                    if (selFiles.isNotEmpty()) DropdownMenuItem(text = { Text("Save to phone…") }, onClick = { close(); treeSaver.launch(null) })
                    if (selFiles.isNotEmpty()) com.blacklabs.linkbin.archive.Archives.makeFormats.forEach { (fmt, label) ->
                        DropdownMenuItem(text = { Text("Compress ${selFiles.size} as $label") }, onClick = {
                            close(); vm.compressFiles(selFiles, if (selFiles.size == 1) selFiles[0].name.substringBeforeLast('.') else "LinkBin ${selFiles.size} files", vm.filesFolder, fmt); sel = emptySet()
                        })
                    }
                    selFiles.filter { it.kind == "archive" || com.blacklabs.linkbin.archive.Archives.isZip(it.name) }.takeIf { it.isNotEmpty() }?.let { arcs ->
                        DropdownMenuItem(text = { Text("Unpack ${arcs.size} archive(s)") }, onClick = { close(); arcs.forEach { vm.extractZip(it) }; sel = emptySet() })
                    }
                    val apks = selFiles.filter { it.kind == "apk" }
                    if (apks.isNotEmpty()) DropdownMenuItem(text = { Text("Install ${apks.size} APK(s)") }, onClick = {
                        close(); com.blacklabs.linkbin.apps.InstallQueue.addFiles(apks.map { java.io.File(it.path) to it.name }); sel = emptySet()
                    })
                    val imgs = selFiles.filter { it.kind == "image" }
                    if (imgs.isNotEmpty()) DropdownMenuItem(text = { Text("Make a PDF of ${imgs.size} photo(s)") }, onClick = { close(); vm.imagesFilesToPdf(imgs); sel = emptySet() })
                    val vids = selFiles.filter { it.kind == "video" }
                    if (vids.size > 1) DropdownMenuItem(text = { Text("Join ${vids.size} videos") }, onClick = { close(); vm.overlay = com.blacklabs.linkbin.Overlay.VideoEdit(vids.map { it.id }); sel = emptySet() })
                    DropdownMenuItem(text = { Text("Select only folders") }, onClick = { close(); sel = shownFolders.map { "d" + it.id }.toSet() })
                    if (shownLinks.isNotEmpty()) DropdownMenuItem(text = { Text("Select only links") }, onClick = { close(); sel = shownLinks.map { "l" + it.id }.toSet() })
                    DropdownMenuItem(text = { Text("Select only files") }, onClick = { close(); sel = shownFiles.map { "f" + it.id }.toSet() })
                }
            ) else Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 16.dp, top = 12.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                if (showUnsorted || (current != null && !filtering)) {
                    IconButton(onClick = { if (showUnsorted) showUnsorted = false else vm.filesFolder = current?.parentId }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back")
                    }
                } else Box(Modifier.size(8.dp))
                Column(Modifier.weight(1f)) {
                    TabTitle(
                        when { showUnsorted -> "Unsorted links"; current != null && !filtering -> current.name; else -> "LinkFiles" },
                        Modifier.fillMaxWidth(), MaterialTheme.typography.headlineSmall,
                        allowCustom = current == null && !showUnsorted
                    )
                    Text(
                        when {
                            searching -> "${shownFolders.size + shownLinks.size + shownFiles.size} result(s)"
                            showUnsorted -> "${unsortedLinks.size} link(s) without a folder"
                            else -> listOfNotNull(
                                shownFolders.size.takeIf { it > 0 }?.let { "$it folder(s)" },
                                (if (vm.filesFolder == null) unsortedLinks.size else shownLinks.size).takeIf { it > 0 }?.let { "$it link(s)" },
                                shownFiles.size.takeIf { it > 0 }?.let { "$it file(s)" }
                            ).joinToString(" · ").ifBlank { "Empty" }
                        },
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Box {
                    TextButton(onClick = { newMenu = true }) { Text("+ New") }
                    DropdownMenu(expanded = newMenu, onDismissRequest = { newMenu = false }) {
                        DropdownMenuItem(text = { Text("New folder here") }, onClick = { newMenu = false; newFolder = true })
                        DropdownMenuItem(text = { Text("New Excel sheet here") }, onClick = { newMenu = false; vm.newOffice("sheet", vm.filesFolder) })
                        DropdownMenuItem(text = { Text("New Word document here") }, onClick = { newMenu = false; vm.newOffice("doc", vm.filesFolder) })
                        DropdownMenuItem(text = { Text("New bin here") }, onClick = { newMenu = false; vm.addMenu = true })
                    }
                }
                FilledTonalButton(onClick = onUpload) { Icon(Icons.Rounded.UploadFile, null, Modifier.size(18.dp)); Text("  Upload") }
            }

            OutlinedTextField(
                value = query, onValueChange = { query = it }, singleLine = true,
                placeholder = { Text("Search folders, links and files") },
                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                trailingIcon = { if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Rounded.Close, "Clear search") } },
                shape = RoundedCornerShape(28.dp),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
            )
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    sizeText(shownFiles.sumOf { it.size }),
                    Modifier.padding(start = 16.dp), style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold
                )
                ViewOptionsRow(view, sort,
                    onView = { view = it; prefs.saveCustom("lf.view", it) },
                    onSort = { sort = it; prefs.saveCustom("lf.sort", it) },
                    modifier = Modifier.weight(1f))
            }
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(Filters) { (label, set) ->
                    val active = kinds == set
                    Surface(
                        onClick = { vm.filesKinds = set; showUnsorted = false },
                        shape = RoundedCornerShape(18.dp),
                        color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = if (active) 0f else 0.18f))
                    ) {
                        Text(label, Modifier.padding(horizontal = 14.dp, vertical = 8.dp), style = MaterialTheme.typography.labelLarge,
                            color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
            if (!filtering && !searching) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    Row(Modifier.clickable { vm.filesFolder = null; showUnsorted = false }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Home, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                        Text(" LinkFiles", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    }
                    if (showUnsorted) {
                        Icon(Icons.Rounded.ChevronRight, null, Modifier.size(18.dp))
                        Text("Unsorted links", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    } else path.forEach { f ->
                        Icon(Icons.Rounded.ChevronRight, null, Modifier.size(18.dp))
                        Text(f.name, Modifier.clickable { vm.filesFolder = f.id }.padding(vertical = 4.dp),
                            style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            fontWeight = if (f.id == current?.id) FontWeight.Bold else FontWeight.Normal)
                    }
                }
            }

            val empty = shownFolders.isEmpty() && shownLinks.isEmpty() && shownFiles.isEmpty() && !showUnsortedRow
            if (empty) {
                Column(Modifier.fillMaxSize().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Icon(if (searching) Icons.Rounded.Search else Icons.Rounded.UploadFile, null, Modifier.size(56.dp), tint = MaterialTheme.colorScheme.primary)
                    Text(if (searching) "Nothing matches \"$query\"" else "Nothing here yet", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 12.dp))
                    Text(
                        if (searching) "Try a folder name, a link title or a file name."
                        else "Upload any file from your phone, or save links into this folder and they will live here beside your files.",
                        textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp, bottom = 16.dp)
                    )
                    if (!searching) FilledTonalButton(onClick = onUpload) { Text("Upload files") }
                }
            } else {
                if (current != null && !filtering && !searching && view != "grid") DropUpBar(
                    zone, current.parentId, current.parentId?.let { id -> folders.firstOrNull { it.id == id }?.name } ?: "LinkFiles",
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
                )
                val callbacks = RowCallbacks(
                    onFolder = { f -> if (selecting) toggle("d" + f.id) else { vm.filesFolder = f.id; showUnsorted = false; query = "" } },
                    onFolderLong = { f -> sel = sel + ("d" + f.id) },
                    onLink = { l -> if (selecting) toggle("l" + l.id) else vm.openLink(ctx, l) },
                    onLinkLong = { l -> sel = sel + ("l" + l.id) },
                    onFile = { f ->
                        if (selecting) toggle("f" + f.id)
                        else if (f.kind == "apk") com.blacklabs.linkbin.apps.InstallQueue.addFiles(listOf(java.io.File(f.path) to f.name))
                        else vm.openFile(ctx, f)
                    },
                    onFileLong = { f -> sel = sel + ("f" + f.id) }
                )
                if (view == "grid") {
                    LazyVerticalGrid(
                        GridCells.Adaptive(104.dp), Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = padding.calculateBottomPadding() + 72.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (showUnsortedRow) item(key = "unsorted") {
                            UnsortedCard(unsortedLinks.size) { showUnsorted = true }
                        }
                        if (searching && shownFolders.isNotEmpty()) item(span = { GridItemSpan(maxLineSpan) }) { SectionHeader("Folders") }
                        gridItems(shownFolders, key = { "d" + it.id }) { f ->
                            FolderCard(vm, f, folderCount(f), "d" + f.id in sel, selecting, callbacks,
                                onRename = { renamingFolder = f }, onIcon = { iconForFolder = f })
                        }
                        if (searching && shownLinks.isNotEmpty()) item(span = { GridItemSpan(maxLineSpan) }) { SectionHeader("Links") }
                        gridItems(shownLinks, key = { "l" + it.id }) { l ->
                            LinkCard(vm, l, "l" + l.id in sel, selecting, callbacks, onDelete = { deletingLink = l })
                        }
                        if (searching && shownFiles.isNotEmpty()) item(span = { GridItemSpan(maxLineSpan) }) { SectionHeader("Files") }
                        gridItems(shownFiles, key = { "f" + it.id }) { f ->
                            FileCard(vm, f, "f" + f.id in sel, selecting, callbacks,
                                onRename = { renaming = f }, onMove = { moving = f }, onDelete = { deleting = f },
                                onExport = { exportTarget.value = f; saver.launch(f.name) })
                        }
                    }
                } else {
                    val compact = view == "compact"
                    LazyColumn(
                        Modifier.fillMaxSize().dragToSelect(
                            selector, { p -> listState.keyAt(p) as? String }, { edge.floatValue = it },
                            { haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress) }
                        ),
                        state = listState,
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = padding.calculateBottomPadding() + 72.dp),
                        verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 8.dp)
                    ) {
                        if (showUnsortedRow) item(key = "unsorted") {
                            UnsortedRow(vm, unsortedLinks.size, compact) { showUnsorted = true }
                        }
                        if (searching && shownFolders.isNotEmpty()) item { SectionHeader("Folders") }
                        items(shownFolders, key = { "d" + it.id }) { f ->
                            FolderRow(vm, f, folderCount(f), "d" + f.id in sel, selecting, compact, callbacks, zone, ::payload, onDrop,
                                onRename = { renamingFolder = f }, onIcon = { iconForFolder = f })
                        }
                        if ((searching || shownFolders.isNotEmpty() || showUnsortedRow) && shownLinks.isNotEmpty()) item { SectionHeader("Links") }
                        items(shownLinks, key = { "l" + it.id }) { l ->
                            LinkRow(vm, l, "l" + l.id in sel, selecting, compact, callbacks, zone, ::payload, onDrop,
                                onDelete = { deletingLink = l })
                        }
                        if ((searching || shownFolders.isNotEmpty() || shownLinks.isNotEmpty()) && shownFiles.isNotEmpty()) item { SectionHeader("Files") }
                        items(shownFiles, key = { "f" + it.id }) { f ->
                            FileRow(vm, f, "f" + f.id in sel, selecting, compact, callbacks, zone, ::payload, onDrop,
                                onRename = { renaming = f }, onMove = { moving = f }, onDelete = { deleting = f },
                                onExport = { exportTarget.value = f; saver.launch(f.name) })
                        }
                    }
                }
            }
        }
        PasteBar(
            vm, if (filtering || searching) null else vm.filesFolder,
            if (filtering || searching) "LinkFiles" else (current?.name ?: "LinkFiles"),
            Modifier.align(Alignment.BottomCenter).padding(start = 16.dp, end = 16.dp, bottom = padding.calculateBottomPadding() + 4.dp)
        )
        DragGhost(zone)
    }

    if (askDeleteMany) {
        AlertDialog(
            onDismissRequest = { askDeleteMany = false },
            title = { Text("Delete ${sel.size} item(s)?") },
            text = {
                Column {
                    Text("Selected links and files are removed from LinkBin and cannot be recovered without a backup.")
                    if (selFolders.isNotEmpty()) Row(Modifier.fillMaxWidth().clickable { deepDelete = !deepDelete }.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        androidx.compose.material3.Checkbox(deepDelete, { deepDelete = it })
                        Text("Also delete everything inside the ${selFolders.size} folder(s)")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    askDeleteMany = false
                    if (selLinks.isNotEmpty()) vm.delete(selLinks.map { it.id })
                    if (selFiles.isNotEmpty()) vm.deleteFiles(selFiles)
                    if (selFolders.isNotEmpty()) vm.deleteFolders(selFolders, deepDelete)
                    sel = emptySet()
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { askDeleteMany = false }) { Text("Cancel") } }
        )
    }
    if (moveMany) FolderPickerDialog("Move ${sel.size} item(s) to", folders, exclude = selFolders.map { it.id }.toSet(), onNew = { n -> vm.addFolder(n) }, onDismiss = { moveMany = false }) { target ->
        vm.transfer(payload(), target, copy = false)
        sel = emptySet()
    }
    if (copyMany) FolderPickerDialog("Copy ${sel.size} item(s) to", folders, onNew = { n -> vm.addFolder(n) }, onDismiss = { copyMany = false }) { target ->
        vm.transfer(payload(), target, copy = true)
        sel = emptySet()
    }
    if (newFolder) SingleInputDialog("New folder", "Name", "", "Create", { newFolder = false }) { vm.addFolder(it, vm.filesFolder) }
    iconForFolder?.let { f ->
        IconPickerDialog(current = f.iconKey, currentColor = f.color, initialQuery = f.name, onDismiss = { iconForFolder = null }) { key, color ->
            vm.setFolderIcon(f, key, color)
        }
    }
    renaming?.let { f -> SingleInputDialog("Rename file", "Name", f.name, "Rename", { renaming = null }) { vm.renameFile(f, it) } }
    renamingFolder?.let { f -> SingleInputDialog("Rename folder", "Name", f.name, "Rename", { renamingFolder = null }) { vm.renameFolder(f, it) } }
    deleting?.let { f -> ConfirmDialog("Delete \"${f.name}\"?", "The file is removed from LinkBin and cannot be recovered.", "Delete", { deleting = null }) { vm.deleteFile(f) } }
    deletingLink?.let { l -> ConfirmDialog("Delete this link?", "\"${l.displayTitle()}\" is removed from LinkBin.", "Delete", { deletingLink = null }) { vm.delete(listOf(l.id)) } }
    moving?.let { f -> FolderPickerDialog("Move \"${f.name}\" to", folders, onNew = { n -> vm.addFolder(n) }, onDismiss = { moving = null }) { vm.moveFile(f, it) } }
}

private class RowCallbacks(
    val onFolder: (FolderEntity) -> Unit,
    val onFolderLong: (FolderEntity) -> Unit,
    val onLink: (LinkEntity) -> Unit,
    val onLinkLong: (LinkEntity) -> Unit,
    val onFile: (FileEntity) -> Unit,
    val onFileLong: (FileEntity) -> Unit
)

@Composable
private fun SectionHeader(label: String) {
    Text(label, Modifier.padding(top = 10.dp, bottom = 2.dp), style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun RowCard(
    onClick: () -> Unit, onLongClick: () -> Unit, selected: Boolean, compact: Boolean,
    modifier: Modifier = Modifier, content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit
) {
    Surface(
        shape = RoundedCornerShape(if (compact) 14.dp else 18.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
        border = if (selected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.12f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            Modifier.combinedClickable(onClick = onClick, onLongClick = onLongClick)
                .padding(start = 10.dp, end = 4.dp, top = if (compact) 4.dp else 8.dp, bottom = if (compact) 4.dp else 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) { content() }
    }
}

@Composable
private fun UnsortedRow(vm: VaultViewModel, count: Int, compact: Boolean, onOpen: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    RowCard(onClick = onOpen, onLongClick = onOpen, selected = false, compact = compact) {
        Box(Modifier.size(if (compact) 32.dp else 42.dp).clip(RoundedCornerShape(13.dp))
            .background(MaterialTheme.colorScheme.tertiaryContainer), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Link, null, tint = MaterialTheme.colorScheme.onTertiaryContainer, modifier = Modifier.size(22.dp))
        }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text("Unsorted links", fontWeight = FontWeight.Medium, maxLines = 1)
            if (!compact) Text("$count link(s) without a folder", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (compact) Text("$count", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Box {
            IconButton(onClick = { menu = true }, modifier = Modifier.size(36.dp)) { Icon(Icons.Rounded.MoreVert, "Options") }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text("Open") }, onClick = { menu = false; onOpen() })
                if (vm.clip != null) DropdownMenuItem(text = { Text("Paste here (${vm.clip?.items?.count})") }, onClick = { menu = false; vm.paste(null) })
            }
        }
    }
}

@Composable
private fun FolderRow(
    vm: VaultViewModel, f: FolderEntity, inside: Int, selected: Boolean, selecting: Boolean, compact: Boolean,
    cb: RowCallbacks, zone: com.blacklabs.linkbin.ui.common.DropZone, payload: () -> DragPayload,
    onDrop: (DragPayload, Long) -> Unit, onRename: () -> Unit, onIcon: () -> Unit
) {
    var menu by remember { mutableStateOf(false) }
    RowCard(
        onClick = { cb.onFolder(f) }, onLongClick = { cb.onFolderLong(f) }, selected = selected, compact = compact,
        modifier = Modifier.dropTarget(zone, f.id).dropHighlight(zone, f.id)
    ) {
        if (selecting) SelectTick(selected, Modifier.padding(end = 8.dp))
        FolderIcon(f.iconKey, f.color, if (compact) 32.dp else 42.dp)
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(f.name, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                fontSize = if (compact) 13.sp else 15.sp)
            if (!compact) Text("$inside item(s)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (compact) Text("$inside", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (selecting && selected) DragHandle(zone, payload, onDrop)
        else Box {
            IconButton(onClick = { menu = true }, modifier = Modifier.size(36.dp)) { Icon(Icons.Rounded.MoreVert, "Options") }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text("Open") }, onClick = { menu = false; cb.onFolder(f) })
                if (vm.clip != null) DropdownMenuItem(text = { Text("Paste here (${vm.clip?.items?.count})") }, onClick = { menu = false; vm.paste(f.id) })
                DropdownMenuItem(text = { Text("Cut") }, onClick = { menu = false; vm.cutOrCopy(DragPayload(folders = listOf(f.id), label = f.name), false) })
                DropdownMenuItem(text = { Text("Copy") }, onClick = { menu = false; vm.cutOrCopy(DragPayload(folders = listOf(f.id), label = f.name), true) })
                DropdownMenuItem(text = { Text("Folder icon…") }, onClick = { menu = false; onIcon() })
                DropdownMenuItem(text = { Text("Rename") }, onClick = { menu = false; onRename() })
                DropdownMenuItem(text = { Text("Add to home screen") }, onClick = { menu = false; vm.pinAsk = PinAsk("bin:" + f.id, f.name, 0xFFF2B705) })
                DropdownMenuItem(text = { Text("Delete folder") }, onClick = { menu = false; vm.deleteFolder(f) })
            }
        }
    }
}

@Composable
private fun LinkRow(
    vm: VaultViewModel, l: LinkEntity, selected: Boolean, selecting: Boolean, compact: Boolean,
    cb: RowCallbacks, zone: com.blacklabs.linkbin.ui.common.DropZone, payload: () -> DragPayload,
    onDrop: (DragPayload, Long) -> Unit, onDelete: () -> Unit
) {
    val ctx = LocalContext.current
    var menu by remember { mutableStateOf(false) }
    RowCard(onClick = { cb.onLink(l) }, onLongClick = { cb.onLinkLong(l) }, selected = selected, compact = compact) {
        if (selecting) SelectTick(selected, Modifier.padding(end = 8.dp))
        Box(Modifier.size(if (compact) 32.dp else 42.dp).clip(RoundedCornerShape(13.dp))
            .background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
            if (l.faviconUrl.isNotBlank()) AsyncImage(l.faviconUrl, null, Modifier.size(24.dp), contentScale = ContentScale.Fit)
            else Icon(Icons.Rounded.Link, null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(22.dp))
        }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(l.displayTitle(), fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                fontSize = if (compact) 13.sp else 15.sp)
            if (!compact) Text(l.domain.ifBlank { l.url }, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (selecting && selected) DragHandle(zone, payload, onDrop)
        else Box {
            IconButton(onClick = { menu = true }, modifier = Modifier.size(36.dp)) { Icon(Icons.Rounded.MoreVert, "Options") }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text("Open") }, onClick = { menu = false; vm.openLink(ctx, l) })
                DropdownMenuItem(text = { Text("Edit") }, onClick = { menu = false; vm.openEditor(l.id) })
                DropdownMenuItem(text = { Text("Cut") }, onClick = { menu = false; vm.cutOrCopy(DragPayload(links = listOf(l.id), label = l.displayTitle()), false) })
                DropdownMenuItem(text = { Text("Copy") }, onClick = { menu = false; vm.cutOrCopy(DragPayload(links = listOf(l.id), label = l.displayTitle()), true) })
                DropdownMenuItem(text = { Text("Copy link address") }, onClick = { menu = false; vm.copyLink(ctx, l) })
                DropdownMenuItem(text = { Text("Share") }, onClick = { menu = false; vm.shareLinks(ctx, listOf(l)) })
                DropdownMenuItem(text = { Text("Delete") }, onClick = { menu = false; onDelete() })
            }
        }
    }
}

@Composable
private fun FileRow(
    vm: VaultViewModel, f: FileEntity, selected: Boolean, selecting: Boolean, compact: Boolean,
    cb: RowCallbacks, zone: com.blacklabs.linkbin.ui.common.DropZone, payload: () -> DragPayload,
    onDrop: (DragPayload, Long) -> Unit, onRename: () -> Unit, onMove: () -> Unit, onDelete: () -> Unit, onExport: () -> Unit
) {
    val ctx = LocalContext.current
    var menu by remember { mutableStateOf(false) }
    val ks = KindStyle.of(f.kind)
    RowCard(onClick = { cb.onFile(f) }, onLongClick = { cb.onFileLong(f) }, selected = selected, compact = compact) {
        if (selecting) SelectTick(selected, Modifier.padding(end = 8.dp))
        Box(Modifier.size(if (compact) 32.dp else 42.dp).clip(RoundedCornerShape(13.dp)).background(ks.color), contentAlignment = Alignment.Center) {
            Icon(ks.icon, null, tint = Color.White, modifier = Modifier.size(if (compact) 18.dp else 24.dp))
        }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(f.name, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                fontSize = if (compact) 13.sp else 15.sp)
            if (!compact) Text(
                sizeText(f.size) + " · " + DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(f.createdAt)),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1
            )
        }
        if (compact) Text(sizeText(f.size), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (selecting && selected) DragHandle(zone, payload, onDrop)
        else Box {
            IconButton(onClick = { menu = true }, modifier = Modifier.size(36.dp)) { Icon(Icons.Rounded.MoreVert, "Options") }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text("Open") }, onClick = { menu = false; vm.openFile(ctx, f) })
                DropdownMenuItem(text = { Text("Cut") }, onClick = { menu = false; vm.cutOrCopy(DragPayload(files = listOf(f.id), label = f.name), false) })
                DropdownMenuItem(text = { Text("Copy") }, onClick = { menu = false; vm.cutOrCopy(DragPayload(files = listOf(f.id), label = f.name), true) })
                DropdownMenuItem(text = { Text("Open in another app") }, onClick = { menu = false; vm.openExternally(ctx, f) })
                if (f.kind == "image") DropdownMenuItem(text = { Text("Edit photo") }, onClick = { menu = false; vm.overlay = com.blacklabs.linkbin.Overlay.ImageEdit(f.id) })
                if (f.kind == "video") DropdownMenuItem(text = { Text("Edit video") }, onClick = { menu = false; vm.overlay = com.blacklabs.linkbin.Overlay.VideoEdit(listOf(f.id)) })
                if (f.kind == "apk") {
                    DropdownMenuItem(text = { Text("Install") }, onClick = { menu = false; com.blacklabs.linkbin.apps.InstallQueue.addFiles(listOf(java.io.File(f.path) to f.name)) })
                    DropdownMenuItem(text = { Text("Install as clone") }, onClick = { menu = false; com.blacklabs.linkbin.apps.InstallQueue.addFiles(listOf(java.io.File(f.path) to f.name), clone = true) })
                    if (com.blacklabs.linkbin.apps.Installer.isBundleName(f.name)) DropdownMenuItem(text = { Text("Extract bundle") }, onClick = {
                        menu = false; com.blacklabs.linkbin.apps.Installer.extractFileAsync(ctx, java.io.File(f.path)) { vm.say(it) }
                    })
                }
                DropdownMenuItem(text = { Text("Save to phone…") }, onClick = { menu = false; onExport() })
                DropdownMenuItem(text = { Text("Share") }, onClick = { menu = false; vm.shareFile(ctx, f) })
                DropdownMenuItem(text = { Text("Rename") }, onClick = { menu = false; onRename() })
                DropdownMenuItem(text = { Text("Move to…") }, onClick = { menu = false; onMove() })
                DropdownMenuItem(text = { Text("Add to home screen") }, onClick = { menu = false; vm.pinAsk = PinAsk("file:" + f.id, f.name, 0xFF0B7A75) })
                DropdownMenuItem(text = { Text("Delete") }, onClick = { menu = false; onDelete() })
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Grid cards
// ---------------------------------------------------------------------------------------------

@Composable
private fun GridCard(selected: Boolean, onClick: () -> Unit, onLongClick: () -> Unit, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
        border = if (selected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.12f))
    ) {
        Column(
            Modifier.combinedClickable(onClick = onClick, onLongClick = onLongClick).padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) { content() }
    }
}

@Composable
private fun CardMenu(items: @Composable (close: () -> Unit) -> Unit) {
    var menu by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth()) {
        IconButton(onClick = { menu = true }, modifier = Modifier.size(30.dp).align(Alignment.CenterEnd)) {
            Icon(Icons.Rounded.MoreVert, "Options", Modifier.size(18.dp))
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) { items { menu = false } }
    }
}

@Composable
private fun UnsortedCard(count: Int, onOpen: () -> Unit) {
    GridCard(selected = false, onClick = onOpen, onLongClick = onOpen) {
        Box(Modifier.size(52.dp).clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.tertiaryContainer),
            contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Link, null, tint = MaterialTheme.colorScheme.onTertiaryContainer, modifier = Modifier.size(28.dp))
        }
        Text("Unsorted links", Modifier.padding(top = 6.dp), fontSize = 12.sp, maxLines = 2,
            overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, fontWeight = FontWeight.Medium)
        Text("$count link(s)", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun FolderCard(
    vm: VaultViewModel, f: FolderEntity, inside: Int, selected: Boolean, selecting: Boolean,
    cb: RowCallbacks, onRename: () -> Unit, onIcon: () -> Unit
) {
    GridCard(selected = selected, onClick = { cb.onFolder(f) }, onLongClick = { cb.onFolderLong(f) }) {
        if (selecting) SelectTick(selected, Modifier.align(Alignment.End)) else CardMenu { close ->
            DropdownMenuItem(text = { Text("Open") }, onClick = { close(); cb.onFolder(f) })
            if (vm.clip != null) DropdownMenuItem(text = { Text("Paste here (${vm.clip?.items?.count})") }, onClick = { close(); vm.paste(f.id) })
            DropdownMenuItem(text = { Text("Cut") }, onClick = { close(); vm.cutOrCopy(DragPayload(folders = listOf(f.id), label = f.name), false) })
            DropdownMenuItem(text = { Text("Copy") }, onClick = { close(); vm.cutOrCopy(DragPayload(folders = listOf(f.id), label = f.name), true) })
            DropdownMenuItem(text = { Text("Folder icon…") }, onClick = { close(); onIcon() })
            DropdownMenuItem(text = { Text("Rename") }, onClick = { close(); onRename() })
            DropdownMenuItem(text = { Text("Delete folder") }, onClick = { close(); vm.deleteFolder(f) })
        }
        FolderIcon(f.iconKey, f.color, 52.dp)
        Text(f.name, Modifier.padding(top = 6.dp), fontSize = 12.sp, maxLines = 2,
            overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, fontWeight = FontWeight.Medium)
        Text("$inside item(s)", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun LinkCard(
    vm: VaultViewModel, l: LinkEntity, selected: Boolean, selecting: Boolean,
    cb: RowCallbacks, onDelete: () -> Unit
) {
    val ctx = LocalContext.current
    GridCard(selected = selected, onClick = { cb.onLink(l) }, onLongClick = { cb.onLinkLong(l) }) {
        if (selecting) SelectTick(selected, Modifier.align(Alignment.End)) else CardMenu { close ->
            DropdownMenuItem(text = { Text("Open") }, onClick = { close(); vm.openLink(ctx, l) })
            DropdownMenuItem(text = { Text("Edit") }, onClick = { close(); vm.openEditor(l.id) })
            DropdownMenuItem(text = { Text("Cut") }, onClick = { close(); vm.cutOrCopy(DragPayload(links = listOf(l.id), label = l.displayTitle()), false) })
            DropdownMenuItem(text = { Text("Copy") }, onClick = { close(); vm.cutOrCopy(DragPayload(links = listOf(l.id), label = l.displayTitle()), true) })
            DropdownMenuItem(text = { Text("Copy link address") }, onClick = { close(); vm.copyLink(ctx, l) })
            DropdownMenuItem(text = { Text("Share") }, onClick = { close(); vm.shareLinks(ctx, listOf(l)) })
            DropdownMenuItem(text = { Text("Delete") }, onClick = { close(); onDelete() })
        }
        Box(Modifier.size(52.dp).clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center) {
            if (l.faviconUrl.isNotBlank()) AsyncImage(l.faviconUrl, null, Modifier.size(30.dp), contentScale = ContentScale.Fit)
            else Icon(Icons.Rounded.Link, null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(28.dp))
        }
        Text(l.displayTitle(), Modifier.padding(top = 6.dp), fontSize = 12.sp, maxLines = 2,
            overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, fontWeight = FontWeight.Medium)
        Text(l.domain.ifBlank { l.url }, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun FileCard(
    vm: VaultViewModel, f: FileEntity, selected: Boolean, selecting: Boolean,
    cb: RowCallbacks, onRename: () -> Unit, onMove: () -> Unit, onDelete: () -> Unit, onExport: () -> Unit
) {
    val ctx = LocalContext.current
    val ks = KindStyle.of(f.kind)
    GridCard(selected = selected, onClick = { cb.onFile(f) }, onLongClick = { cb.onFileLong(f) }) {
        if (selecting) SelectTick(selected, Modifier.align(Alignment.End)) else CardMenu { close ->
            DropdownMenuItem(text = { Text("Open") }, onClick = { close(); vm.openFile(ctx, f) })
            DropdownMenuItem(text = { Text("Cut") }, onClick = { close(); vm.cutOrCopy(DragPayload(files = listOf(f.id), label = f.name), false) })
            DropdownMenuItem(text = { Text("Copy") }, onClick = { close(); vm.cutOrCopy(DragPayload(files = listOf(f.id), label = f.name), true) })
            DropdownMenuItem(text = { Text("Open in another app") }, onClick = { close(); vm.openExternally(ctx, f) })
            if (f.kind == "apk") {
                DropdownMenuItem(text = { Text("Install") }, onClick = { close(); com.blacklabs.linkbin.apps.InstallQueue.addFiles(listOf(java.io.File(f.path) to f.name)) })
                DropdownMenuItem(text = { Text("Install as clone") }, onClick = { close(); com.blacklabs.linkbin.apps.InstallQueue.addFiles(listOf(java.io.File(f.path) to f.name), clone = true) })
                if (com.blacklabs.linkbin.apps.Installer.isBundleName(f.name)) DropdownMenuItem(text = { Text("Extract bundle") }, onClick = {
                    close(); com.blacklabs.linkbin.apps.Installer.extractFileAsync(ctx, java.io.File(f.path)) { vm.say(it) }
                })
            }
            DropdownMenuItem(text = { Text("Save to phone…") }, onClick = { close(); onExport() })
            DropdownMenuItem(text = { Text("Share") }, onClick = { close(); vm.shareFile(ctx, f) })
            DropdownMenuItem(text = { Text("Rename") }, onClick = { close(); onRename() })
            DropdownMenuItem(text = { Text("Move to…") }, onClick = { close(); onMove() })
            DropdownMenuItem(text = { Text("Delete") }, onClick = { close(); onDelete() })
        }
        Box(Modifier.size(52.dp).clip(RoundedCornerShape(16.dp)).background(ks.color), contentAlignment = Alignment.Center) {
            Icon(ks.icon, null, tint = Color.White, modifier = Modifier.size(28.dp))
        }
        Text(f.name, Modifier.padding(top = 6.dp), fontSize = 12.sp, maxLines = 2,
            overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, fontWeight = FontWeight.Medium)
        Text(sizeText(f.size), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
