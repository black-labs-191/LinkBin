package com.blacklabs.linkbin.ui.files

import com.blacklabs.linkbin.ui.common.AlertDialog
import com.blacklabs.linkbin.ui.common.keyAt
import com.blacklabs.linkbin.ui.common.dragToSelect
import com.blacklabs.linkbin.ui.common.dropHighlight
import com.blacklabs.linkbin.ui.common.dropTarget
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.material.icons.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Share
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import com.blacklabs.linkbin.ui.common.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.blacklabs.linkbin.VaultViewModel
import com.blacklabs.linkbin.data.FileEntity
import com.blacklabs.linkbin.data.FolderEntity
import com.blacklabs.linkbin.ui.common.ConfirmDialog
import com.blacklabs.linkbin.ui.common.FolderIcon
import com.blacklabs.linkbin.ui.common.FolderPickerDialog
import com.blacklabs.linkbin.ui.common.SingleInputDialog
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

private fun sizeText(b: Long): String = when {
    b >= 1_000_000_000L -> String.format("%.1f GB", b / 1e9)
    b >= 1_000_000L -> String.format("%.1f MB", b / 1e6)
    b >= 1_000L -> String.format("%.0f KB", b / 1e3)
    else -> "$b B"
}

private val Filters = listOf(
    "All" to emptySet<String>(),
    "PDFs & Docs" to setOf("pdf", "doc"),
    "Sheets" to setOf("sheet"),
    "Media" to setOf("image", "video", "audio"),
    "APKs" to setOf("apk"),
    "Other" to setOf("archive", "other")
)

/** Drive-style browser: folders and files together, upload anywhere, filter by type. */
@Composable
fun FilesScreen(vm: VaultViewModel, padding: PaddingValues, onUpload: () -> Unit) {
    val ctx = LocalContext.current
    val files by vm.files.collectAsStateWithLifecycle()
    val folders by vm.folders.collectAsStateWithLifecycle()
    var renaming by remember { mutableStateOf<FileEntity?>(null) }
    var moving by remember { mutableStateOf<FileEntity?>(null) }
    var deleting by remember { mutableStateOf<FileEntity?>(null) }
    var renamingFolder by remember { mutableStateOf<FolderEntity?>(null) }
    var newMenu by remember { mutableStateOf(false) }
    var sel by remember { mutableStateOf(setOf<String>()) }
    var askDeleteMany by remember { mutableStateOf(false) }
    var deepDelete by remember { mutableStateOf(false) }
    var moveMany by remember { mutableStateOf(false) }
    var copyMany by remember { mutableStateOf(false) }
    val exportTarget = remember { mutableStateOf<FileEntity?>(null) }
    val saver = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.CreateDocument("*/*")) { uri ->
        val f = exportTarget.value
        if (uri != null && f != null) vm.exportFileTo(f, uri)
        exportTarget.value = null
    }

    val kinds = vm.filesKinds
    val current = vm.filesFolder?.let { id -> folders.firstOrNull { it.id == id } }
    if (vm.filesFolder != null && current == null) vm.filesFolder = null

    val byId = folders.associateBy { it.id }
    val path = ArrayList<FolderEntity>()
    run {
        var c = current
        var guard = 0
        while (c != null && guard++ < 64) { path.add(0, c); c = c.parentId?.let { byId[it] } }
    }
    val subfolders = if (kinds.isEmpty()) folders.filter { it.parentId == vm.filesFolder }.sortedBy { it.name.lowercase() } else emptyList()
    val sort = vm.prefs.custom("files.order", "Default")
    val shown = remember(files, kinds, vm.filesFolder, sort) {
        val local = if (kinds.isEmpty()) files.filter { it.folderId == vm.filesFolder } else files.filter { it.kind in kinds }
        when (sort) {
            "Largest" -> local.sortedByDescending { it.size }
            "A–Z" -> local.sortedBy { it.name.lowercase() }
            "Recent" -> local.sortedByDescending { it.createdAt }
            else -> local
        }
    }
    val keys: List<String> = subfolders.map { "d" + it.id } + shown.map { "f" + it.id }
    val selecting = sel.isNotEmpty()
    val selFiles = shown.filter { "f" + it.id in sel }
    val selFolders = subfolders.filter { "d" + it.id in sel }
    fun toggle(k: String) { sel = if (k in sel) sel - k else sel + k }
    androidx.compose.runtime.LaunchedEffect(vm.filesFolder, kinds) { sel = emptySet() }
    if (selecting) androidx.activity.compose.BackHandler { sel = emptySet() }
    val treeSaver = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) vm.exportFilesToTree(selFiles, uri)
        sel = emptySet()
    }
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    val edge = com.blacklabs.linkbin.ui.common.rememberEdgeSpeed()
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val latestKeys = androidx.compose.runtime.rememberUpdatedState(keys)
    val selector = remember { com.blacklabs.linkbin.ui.common.DragSelector({ latestKeys.value }, { sel }, { s -> sel = s.filterIsInstance<String>().toSet() }) }
    com.blacklabs.linkbin.ui.common.EdgeScroll(edge.floatValue) { sp -> listState.scrollBy(sp) }
    val zone = com.blacklabs.linkbin.ui.common.rememberDropZone()
    fun payload() = com.blacklabs.linkbin.DragPayload(
        folders = selFolders.map { it.id }, files = selFiles.map { it.id },
        label = listOfNotNull(selFolders.size.takeIf { it > 0 }?.let { "$it folder(s)" }, selFiles.size.takeIf { it > 0 }?.let { "$it file(s)" }).joinToString(" + ")
    )
    val onDrop: (com.blacklabs.linkbin.DragPayload, Long) -> Unit = { p, target -> vm.askDrop(p, target); sel = emptySet() }

    Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize().padding(top = padding.calculateTopPadding())) {
        if (selecting) com.blacklabs.linkbin.ui.common.SelectionBar(
            count = sel.size, total = keys.size,
            onClose = { sel = emptySet() }, onSelectAll = { sel = keys.toSet() }, onSelectNone = { sel = emptySet() },
            modifier = Modifier.padding(top = 8.dp),
            actions = {
                if (selFiles.isNotEmpty()) IconButton(onClick = { vm.shareFiles(ctx, selFiles) }) { Icon(Icons.Rounded.Share, "Share") }
                IconButton(onClick = { moveMany = true }) { Icon(Icons.Rounded.DriveFileMove, "Move") }
                IconButton(onClick = { deepDelete = false; askDeleteMany = true }) { Icon(Icons.Rounded.Delete, "Delete") }
            },
            menu = { close ->
                DropdownMenuItem(text = { Text("Cut") }, onClick = { close(); vm.cutOrCopy(payload(), copy = false); sel = emptySet() })
                DropdownMenuItem(text = { Text("Copy") }, onClick = { close(); vm.cutOrCopy(payload(), copy = true); sel = emptySet() })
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
                DropdownMenuItem(text = { Text("Select only files") }, onClick = { close(); sel = shown.map { "f" + it.id }.toSet() })
                DropdownMenuItem(text = { Text("Select only folders") }, onClick = { close(); sel = subfolders.map { "d" + it.id }.toSet() })
            }
        ) else Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 16.dp, top = 12.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            if (current != null && kinds.isEmpty()) {
                IconButton(onClick = { vm.filesFolder = current.parentId }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
            } else Box(Modifier.size(8.dp))
            Column(Modifier.weight(1f)) {
                com.blacklabs.linkbin.ui.common.TabTitle(current?.name ?: "Files", Modifier.fillMaxWidth(), MaterialTheme.typography.headlineSmall, allowCustom = current == null)
                Text("${shown.size} file(s)" + if (subfolders.isNotEmpty()) " · ${subfolders.size} folder(s)" else "", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Box {
                TextButton(onClick = { newMenu = true }) { Text("+ New") }
                DropdownMenu(expanded = newMenu, onDismissRequest = { newMenu = false }) {
                    DropdownMenuItem(text = { Text("New Excel sheet here") }, onClick = { newMenu = false; vm.newOffice("sheet", vm.filesFolder) })
                    DropdownMenuItem(text = { Text("New Word document here") }, onClick = { newMenu = false; vm.newOffice("doc", vm.filesFolder) })
                    DropdownMenuItem(text = { Text("New bin here") }, onClick = { newMenu = false; vm.addMenu = true })
                }
            }
            FilledTonalButton(onClick = onUpload) { Icon(Icons.Rounded.UploadFile, null, Modifier.size(18.dp)); Text("  Upload") }
        }
        com.blacklabs.linkbin.ui.common.ToolControls(com.blacklabs.linkbin.ui.common.sizeText(shown.sumOf { it.size }), listOf("Default", "Recent", "Largest", "A–Z"), sort) {
            vm.prefs.saveCustom("files.order", it)
        }
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(Filters) { (label, set) ->
                val sel = kinds == set
                Surface(
                    onClick = { vm.filesKinds = set },
                    shape = RoundedCornerShape(18.dp),
                    color = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = if (sel) 0f else 0.18f))
                ) {
                    Text(label, Modifier.padding(horizontal = 14.dp, vertical = 8.dp), style = MaterialTheme.typography.labelLarge,
                        color = if (sel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface)
                }
            }
        }
        if (kinds.isEmpty()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.clickable { vm.filesFolder = null }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Home, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                    Text(" LinkBin", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                }
                path.forEach { f ->
                    Icon(Icons.Rounded.ChevronRight, null, Modifier.size(18.dp))
                    Text(f.name, Modifier.clickable { vm.filesFolder = f.id }.padding(vertical = 4.dp), style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        if (subfolders.isEmpty() && shown.isEmpty()) {
            Column(Modifier.fillMaxSize().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Icon(Icons.Rounded.UploadFile, null, Modifier.size(56.dp), tint = MaterialTheme.colorScheme.primary)
                Text("Nothing here yet", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 12.dp))
                Text(
                    "Upload any file from your phone, PDFs, documents, sheets, photos, videos or APKs. Use the basket + button for folders.",
                    textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp, bottom = 16.dp)
                )
                FilledTonalButton(onClick = onUpload) { Text("Upload files") }
            }
        } else {
            if (current != null && kinds.isEmpty()) com.blacklabs.linkbin.ui.common.DropUpBar(
                zone, current.parentId, current.parentId?.let { id -> folders.firstOrNull { it.id == id }?.name } ?: "Files",
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
            )
            LazyColumn(
                Modifier.fillMaxSize().dragToSelect(
                    selector, { p -> listState.keyAt(p) as? String }, { edge.floatValue = it },
                    { haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress) }
                ),
                state = listState,
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = padding.calculateBottomPadding()), verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(subfolders, key = { "d" + it.id }) { f ->
                    var menu by remember { mutableStateOf(false) }
                    val inside = folders.count { it.parentId == f.id } + files.count { it.folderId == f.id }
                    RowCard(
                        onClick = { if (selecting) toggle("d" + f.id) else vm.filesFolder = f.id }, selected = "d" + f.id in sel,
                        modifier = Modifier.dropTarget(zone, f.id).dropHighlight(zone, f.id)
                    ) {
                        if (selecting) com.blacklabs.linkbin.ui.common.SelectTick("d" + f.id in sel, Modifier.padding(end = 8.dp))
                        FolderIcon(f.iconKey, f.color, 42.dp)
                        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                            Text(f.name, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("$inside item(s)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (selecting && "d" + f.id in sel) com.blacklabs.linkbin.ui.common.DragHandle(zone, { payload() }, onDrop)
                        else Box {
                            IconButton(onClick = { menu = true }, modifier = Modifier.size(36.dp)) { Icon(Icons.Rounded.MoreVert, "Options") }
                            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                if (vm.clip != null) DropdownMenuItem(text = { Text("Paste here (${vm.clip?.items?.count})") }, onClick = { menu = false; vm.paste(f.id) })
                                DropdownMenuItem(text = { Text("Cut") }, onClick = { menu = false; vm.cutOrCopy(com.blacklabs.linkbin.DragPayload(folders = listOf(f.id), label = f.name), false) })
                                DropdownMenuItem(text = { Text("Copy") }, onClick = { menu = false; vm.cutOrCopy(com.blacklabs.linkbin.DragPayload(folders = listOf(f.id), label = f.name), true) })
                                DropdownMenuItem(text = { Text("Rename") }, onClick = { menu = false; renamingFolder = f })
                                DropdownMenuItem(text = { Text("Add to home screen") }, onClick = { menu = false; vm.pinAsk = com.blacklabs.linkbin.PinAsk("bin:" + f.id, f.name, 0xFFF2B705) })
                                DropdownMenuItem(text = { Text("Delete folder") }, onClick = { menu = false; vm.deleteFolder(f) })
                            }
                        }
                    }
                }
                items(shown, key = { "f" + it.id }) { f ->
                    var menu by remember { mutableStateOf(false) }
                    val ks = KindStyle.of(f.kind)
                    RowCard(onClick = { if (selecting) toggle("f" + f.id) else vm.openFile(ctx, f) }, selected = "f" + f.id in sel) {
                        if (selecting) com.blacklabs.linkbin.ui.common.SelectTick("f" + f.id in sel, Modifier.padding(end = 8.dp))
                        Box(Modifier.size(42.dp).clip(RoundedCornerShape(13.dp)).background(ks.color), contentAlignment = Alignment.Center) {
                            Icon(ks.icon, null, tint = Color.White, modifier = Modifier.size(24.dp))
                        }
                        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                            Text(f.name, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                sizeText(f.size) + " · " + DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(f.createdAt)),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1
                            )
                        }
                        if (selecting && "f" + f.id in sel) com.blacklabs.linkbin.ui.common.DragHandle(zone, { payload() }, onDrop)
                        else Box {
                            IconButton(onClick = { menu = true }, modifier = Modifier.size(36.dp)) { Icon(Icons.Rounded.MoreVert, "Options") }
                            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                DropdownMenuItem(text = { Text("Open") }, onClick = { menu = false; vm.openFile(ctx, f) })
                                DropdownMenuItem(text = { Text("Cut") }, onClick = { menu = false; vm.cutOrCopy(com.blacklabs.linkbin.DragPayload(files = listOf(f.id), label = f.name), false) })
                                DropdownMenuItem(text = { Text("Copy") }, onClick = { menu = false; vm.cutOrCopy(com.blacklabs.linkbin.DragPayload(files = listOf(f.id), label = f.name), true) })
                                DropdownMenuItem(text = { Text("Open in another app") }, onClick = { menu = false; vm.openExternally(ctx, f) })
                                if (f.kind == "image") DropdownMenuItem(text = { Text("Edit photo") }, onClick = { menu = false; vm.overlay = com.blacklabs.linkbin.Overlay.ImageEdit(f.id) })
                                if (f.kind == "video") DropdownMenuItem(text = { Text("Edit video") }, onClick = { menu = false; vm.overlay = com.blacklabs.linkbin.Overlay.VideoEdit(listOf(f.id)) })
                                if (f.kind == "apk") DropdownMenuItem(text = { Text("Install") }, onClick = { menu = false; com.blacklabs.linkbin.apps.InstallQueue.addFiles(listOf(java.io.File(f.path) to f.name)) })
                                DropdownMenuItem(text = { Text("Save to phone…") }, onClick = { menu = false; exportTarget.value = f; saver.launch(f.name) })
                                DropdownMenuItem(text = { Text("Share") }, onClick = { menu = false; vm.shareFile(ctx, f) })
                                DropdownMenuItem(text = { Text("Rename") }, onClick = { menu = false; renaming = f })
                                DropdownMenuItem(text = { Text("Move to…") }, onClick = { menu = false; moving = f })
                                DropdownMenuItem(text = { Text("Add to home screen") }, onClick = { menu = false; vm.pinAsk = com.blacklabs.linkbin.PinAsk("file:" + f.id, f.name, 0xFF0B7A75) })
                                DropdownMenuItem(text = { Text("Delete") }, onClick = { menu = false; deleting = f })
                            }
                        }
                    }
                }
            }
        }
    }
        com.blacklabs.linkbin.ui.common.PasteBar(
            vm, if (kinds.isEmpty()) vm.filesFolder else null, if (kinds.isEmpty()) (current?.name ?: "Files") else "Files",
            Modifier.align(Alignment.BottomCenter).padding(start = 16.dp, end = 16.dp, bottom = padding.calculateBottomPadding() + 4.dp)
        )
        com.blacklabs.linkbin.ui.common.DragGhost(zone)
    }

    if (askDeleteMany) {
        com.blacklabs.linkbin.ui.common.AlertDialog(
            onDismissRequest = { askDeleteMany = false },
            title = { Text("Delete ${sel.size} item(s)?") },
            text = {
                Column {
                    Text("Selected files are removed from LinkBin and cannot be recovered without a backup.")
                    if (selFolders.isNotEmpty()) Row(Modifier.fillMaxWidth().clickable { deepDelete = !deepDelete }.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        androidx.compose.material3.Checkbox(deepDelete, { deepDelete = it })
                        Text("Also delete everything inside the ${selFolders.size} folder(s)")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    askDeleteMany = false
                    if (selFiles.isNotEmpty()) vm.deleteFiles(selFiles)
                    if (selFolders.isNotEmpty()) vm.deleteFolders(selFolders, deepDelete)
                    sel = emptySet()
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { askDeleteMany = false }) { Text("Cancel") } }
        )
    }
    if (moveMany) FolderPickerDialog("Move ${sel.size} item(s) to", folders, exclude = selFolders.map { it.id }.toSet(), onNew = { n -> vm.addFolder(n) }, onDismiss = { moveMany = false }) { target ->
        if (selFiles.isNotEmpty()) vm.moveFiles(selFiles, target)
        if (selFolders.isNotEmpty()) vm.moveFolders(selFolders, target)
        sel = emptySet()
    }
    if (copyMany) FolderPickerDialog("Copy ${sel.size} item(s) to", folders, onNew = { n -> vm.addFolder(n) }, onDismiss = { copyMany = false }) { target ->
        vm.transfer(payload(), target, copy = true)
        sel = emptySet()
    }
    renaming?.let { f -> SingleInputDialog("Rename file", "Name", f.name, "Rename", { renaming = null }) { vm.renameFile(f, it) } }
    renamingFolder?.let { f -> SingleInputDialog("Rename folder", "Name", f.name, "Rename", { renamingFolder = null }) { vm.renameFolder(f, it) } }
    deleting?.let { f -> ConfirmDialog("Delete \"${f.name}\"?", "The file is removed from LinkBin and cannot be recovered.", "Delete", { deleting = null }) { vm.deleteFile(f) } }
    moving?.let { f -> FolderPickerDialog("Move \"${f.name}\" to", folders, onNew = { n -> vm.addFolder(n) }, onDismiss = { moving = null }) { vm.moveFile(f, it) } }
}

@Composable
private fun RowCard(onClick: () -> Unit, selected: Boolean = false, modifier: Modifier = Modifier, content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    Surface(
        onClick = onClick, shape = RoundedCornerShape(18.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
        border = if (selected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.12f)),
        modifier = modifier.fillMaxWidth()
    ) { Row(Modifier.padding(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) { content() } }
}
