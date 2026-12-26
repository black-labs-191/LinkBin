package com.blacklabs.linkbin.ui.collections

import com.blacklabs.linkbin.ui.common.AlertDialog
import androidx.compose.foundation.clickable
import com.blacklabs.linkbin.ui.common.selectedFrame
import com.blacklabs.linkbin.ui.common.dropHighlight
import com.blacklabs.linkbin.ui.common.dropTarget
import com.blacklabs.linkbin.ui.common.SelectTick
import com.blacklabs.linkbin.ui.common.keyAt
import com.blacklabs.linkbin.ui.common.dragToSelect
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.material.icons.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Share
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.ViewModule
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import com.blacklabs.linkbin.ui.common.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.blacklabs.linkbin.Tab
import com.blacklabs.linkbin.UNSORTED
import com.blacklabs.linkbin.VaultViewModel
import com.blacklabs.linkbin.data.FolderEntity
import com.blacklabs.linkbin.ui.common.ConfirmDialog
import com.blacklabs.linkbin.ui.common.FolderIcon
import com.blacklabs.linkbin.ui.common.FolderPickerDialog
import com.blacklabs.linkbin.ui.common.IconPickerDialog
import com.blacklabs.linkbin.ui.common.SingleInputDialog
import com.blacklabs.linkbin.ui.common.flattenFolders

/** Folders in four layouts: tree, cards list, 2-column grid and 3-column icon grid (see the view button). */
@Composable
fun CollectionsScreen(vm: VaultViewModel, padding: PaddingValues) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val folders by vm.folders.collectAsStateWithLifecycle()
    val links by vm.allLinks.collectAsStateWithLifecycle()
    val view = vm.prefs.folderView
    val expanded = remember { mutableStateListOf<Long>() }
    var createParent by remember { mutableStateOf<Long?>(null) }
    var showCreate by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<FolderEntity?>(null) }
    var deleting by remember { mutableStateOf<FolderEntity?>(null) }
    var iconFor by remember { mutableStateOf<FolderEntity?>(null) }
    var movingFolder by remember { mutableStateOf<FolderEntity?>(null) }
    val active = links.filter { !it.archived }

    fun subtree(root: Long): Set<Long> {
        val out = mutableSetOf(root)
        var grew = true
        while (grew) { grew = false; for (f in folders) if (f.parentId in out && out.add(f.id)) grew = true }
        return out
    }
    fun countIn(f: FolderEntity): Int { val s = subtree(f.id); return active.count { it.folderId in s } }
    fun openLinks(f: FolderEntity) { vm.clearFilters(); vm.filterFolder(f.id); vm.tab = Tab.VAULT }

    val here = vm.browseFolder?.let { id -> folders.firstOrNull { it.id == id } }
    if (vm.browseFolder != null && here == null) vm.browseFolder = null

    // ---- many at once
    var sel by remember { mutableStateOf(setOf<Long>()) }
    var askDeleteMany by remember { mutableStateOf(false) }
    var deepDelete by remember { mutableStateOf(false) }
    var moveMany by remember { mutableStateOf(false) }
    val selecting = sel.isNotEmpty()
    fun toggle(id: Long) { sel = if (id in sel) sel - id else sel + id }
    val keysNow: List<Long> = when (view) {
        "tree" -> {
            val byId = folders.associateBy { it.id }
            flattenFolders(folders).filter { r ->
                var ok = true
                var p = r.folder.parentId
                var guard = 0
                while (p != null && guard++ < 64) { if (p !in expanded) { ok = false; break }; p = byId[p]?.parentId }
                ok
            }.map { it.folder.id }
        }
        "list" -> flattenFolders(folders).map { it.folder.id }
        else -> folders.filter { it.parentId == vm.browseFolder }.sortedBy { it.name.lowercase() }.map { it.id }
    }
    val selFolders = folders.filter { it.id in sel }
    androidx.compose.runtime.LaunchedEffect(view, vm.browseFolder) { sel = emptySet() }
    if (selecting) com.blacklabs.linkbin.InnerBackHandler { sel = emptySet() }
    val latestKeys = androidx.compose.runtime.rememberUpdatedState(keysNow)
    val selector = remember { com.blacklabs.linkbin.ui.common.DragSelector({ latestKeys.value }, { sel }, { s -> sel = s.filterIsInstance<Long>().toSet() }) }
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    val gridState = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
    val edge = com.blacklabs.linkbin.ui.common.rememberEdgeSpeed()
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    com.blacklabs.linkbin.ui.common.EdgeScroll(edge.floatValue) { sp -> if (view == "tree" || view == "list") listState.scrollBy(sp) else gridState.scrollBy(sp) }
    val buzz = { haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress) }
    val listDrag = Modifier.dragToSelect(selector, { p -> listState.keyAt(p) as? Long }, { edge.floatValue = it }, buzz)
    val gridDrag = Modifier.dragToSelect(selector, { p -> gridState.keyAt(p) as? Long }, { edge.floatValue = it }, buzz)
    val zone = com.blacklabs.linkbin.ui.common.rememberDropZone()
    fun payload() = com.blacklabs.linkbin.DragPayload(folders = selFolders.map { it.id }, label = "${selFolders.size} folder(s)")
    val onDrop: (com.blacklabs.linkbin.DragPayload, Long) -> Unit = { p, target -> vm.askDrop(p, target); sel = emptySet() }
    var copyMany by remember { mutableStateOf(false) }
    @Composable
    fun Handle(f: FolderEntity) { if (selecting && f.id in sel) com.blacklabs.linkbin.ui.common.DragHandle(zone, { payload() }, onDrop) }

    @Composable
    fun FolderMenu(f: FolderEntity, open: Boolean, dismiss: () -> Unit) {
        DropdownMenu(expanded = open, onDismissRequest = dismiss) {
            DropdownMenuItem(text = { Text("Open links") }, onClick = { dismiss(); openLinks(f) })
            if (vm.clip != null) DropdownMenuItem(text = { Text("Paste here (${vm.clip?.items?.count})") }, onClick = { dismiss(); vm.paste(f.id) })
            DropdownMenuItem(text = { Text("Cut") }, onClick = { dismiss(); vm.cutOrCopy(com.blacklabs.linkbin.DragPayload(folders = listOf(f.id), label = f.name), false) })
            DropdownMenuItem(text = { Text("Copy") }, onClick = { dismiss(); vm.cutOrCopy(com.blacklabs.linkbin.DragPayload(folders = listOf(f.id), label = f.name), true) })
            DropdownMenuItem(text = { Text("New folder inside") }, onClick = { dismiss(); createParent = f.id; showCreate = true; if (f.id !in expanded) expanded.add(f.id) })
            DropdownMenuItem(text = { Text("Change icon") }, onClick = { dismiss(); iconFor = f })
            DropdownMenuItem(text = { Text("Rename") }, onClick = { dismiss(); renaming = f })
            DropdownMenuItem(text = { Text("Move to…") }, onClick = { dismiss(); movingFolder = f })
            DropdownMenuItem(text = { Text("Add to home screen") }, onClick = { dismiss(); vm.pinAsk = com.blacklabs.linkbin.PinAsk("bin:" + f.id, f.name, 0xFFF2B705) })
            DropdownMenuItem(text = { Text("Delete") }, onClick = { dismiss(); deleting = f })
        }
    }

    Box(Modifier.fillMaxSize().padding(top = padding.calculateTopPadding())) {
        Column(Modifier.fillMaxSize()) {
            if (selecting) com.blacklabs.linkbin.ui.common.SelectionBar(
                count = sel.size, total = keysNow.size,
                onClose = { sel = emptySet() }, onSelectAll = { sel = keysNow.toSet() }, onSelectNone = { sel = emptySet() },
                modifier = Modifier.padding(top = 8.dp),
                actions = {
                    IconButton(onClick = { vm.shareFolderLinks(ctx, selFolders) }) { Icon(Icons.Rounded.Share, "Share links inside") }
                    IconButton(onClick = { moveMany = true }) { Icon(Icons.Rounded.DriveFileMove, "Move") }
                    IconButton(onClick = { deepDelete = false; askDeleteMany = true }) { Icon(Icons.Rounded.Delete, "Delete") }
                },
                menu = { close ->
                    DropdownMenuItem(text = { Text("Cut") }, onClick = { close(); vm.cutOrCopy(payload(), false); sel = emptySet() })
                    DropdownMenuItem(text = { Text("Copy") }, onClick = { close(); vm.cutOrCopy(payload(), true); sel = emptySet() })
                    DropdownMenuItem(text = { Text("Copy to…") }, onClick = { close(); copyMany = true })
                    DropdownMenuItem(text = { Text("Open links of these folders") }, onClick = {
                        close(); if (selFolders.size == 1) openLinks(selFolders[0]) else { vm.clearFilters(); vm.tab = Tab.VAULT }; sel = emptySet()
                    })
                    if (selFolders.size == 1) DropdownMenuItem(text = { Text("Change icon") }, onClick = { close(); iconFor = selFolders[0]; sel = emptySet() })
                    if (selFolders.size == 1) DropdownMenuItem(text = { Text("Rename") }, onClick = { close(); renaming = selFolders[0]; sel = emptySet() })
                }
            ) else Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                if (view != "tree" && here != null) {
                    IconButton(onClick = { vm.browseFolder = here.parentId }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
                } else Box(Modifier.size(8.dp))
                Column(Modifier.weight(1f)) {
                    com.blacklabs.linkbin.ui.common.TabTitle(if (view != "tree" && here != null) here.name else "Folders", Modifier.fillMaxWidth(), MaterialTheme.typography.headlineSmall, allowCustom = !(view != "tree" && here != null))
                    Text(
                        if (view == "tree") "Tap a row to open its links. Tap the arrow to expand." else "Tap a folder to open it. Use ⋮ for more.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (view != "tree" && here != null) {
                    FilledTonalButton(onClick = { openLinks(here) }) { Text("Links") }
                }
                IconButton(onClick = { vm.viewDialog = "folders" }) { Icon(Icons.Rounded.ViewModule, "Change view") }
                FilledTonalButton(onClick = { createParent = if (view != "tree") vm.browseFolder else null; showCreate = true }) {
                    Icon(Icons.Rounded.CreateNewFolder, null, Modifier.size(18.dp)); Text("  New")
                }
            }

            if (view == "tree") com.blacklabs.linkbin.ui.common.ToolControls("${folders.size} bins", listOf("Expand all", "Collapse all")) {
                expanded.clear()
                if (it == "Expand all") expanded.addAll(folders.map { f -> f.id })
            }
            val bottom = padding.calculateBottomPadding()
            when (view) {
                "tree" -> {
                    val byId = folders.associateBy { it.id }
                    val rows = flattenFolders(folders).filter { r ->
                        var ok = true
                        var p = r.folder.parentId
                        var guard = 0
                        while (p != null && guard++ < 64) { if (p !in expanded) { ok = false; break }; p = byId[p]?.parentId }
                        ok
                    }
                    LazyColumn(Modifier.fillMaxSize().then(listDrag), state = listState, contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottom), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!selecting) item { SpecialRows(vm, active.size, active.count { it.folderId == null }) }
                        items(rows, key = { it.folder.id }) { r ->
                            val f = r.folder
                            val hasKids = folders.any { it.parentId == f.id }
                            val open = f.id in expanded
                            var menu by remember { mutableStateOf(false) }
                            Box(Modifier.selectedFrame(f.id in sel).dropTarget(zone, f.id).dropHighlight(zone, f.id)) {
                            TreeRow(
                                depth = r.depth,
                                icon = { Row(verticalAlignment = Alignment.CenterVertically) { if (selecting) SelectTick(f.id in sel, Modifier.padding(end = 6.dp)); FolderIcon(f.iconKey, f.color, 36.dp) } },
                                title = f.name, subtitle = "${countIn(f)} link(s)",
                                hasChildren = hasKids, isOpen = open,
                                onToggle = { if (open) expanded.remove(f.id) else expanded.add(f.id) },
                                onClick = { if (selecting) toggle(f.id) else openLinks(f) }
                            ) {
                                Handle(f)
                                if (!selecting) IconButton(onClick = { createParent = f.id; showCreate = true; if (f.id !in expanded) expanded.add(f.id) }, modifier = Modifier.size(36.dp)) {
                                    Icon(Icons.Rounded.CreateNewFolder, "Add folder inside", Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
                                }
                                if (!selecting) Box {
                                    IconButton(onClick = { menu = true }, modifier = Modifier.size(36.dp)) { Icon(Icons.Rounded.MoreVert, "Options") }
                                    FolderMenu(f, menu) { menu = false }
                                }
                            }
                            }
                        }
                    }
                }
                "list" -> {
                    val rows = flattenFolders(folders)
                    LazyColumn(Modifier.fillMaxSize().then(listDrag), state = listState, contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottom), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!selecting) item { SpecialRows(vm, active.size, active.count { it.folderId == null }) }
                        items(rows, key = { it.folder.id }) { r ->
                            val f = r.folder
                            var menu by remember { mutableStateOf(false) }
                            Box(Modifier.selectedFrame(f.id in sel).dropTarget(zone, f.id).dropHighlight(zone, f.id)) {
                            TreeRow(
                                depth = 0, icon = { Row(verticalAlignment = Alignment.CenterVertically) { if (selecting) SelectTick(f.id in sel, Modifier.padding(end = 6.dp)); FolderIcon(f.iconKey, f.color, 40.dp) } },
                                title = f.name, subtitle = (if (f.parentId != null) vm.folderPath(f.parentId) + " · " else "") + "${countIn(f)} link(s)",
                                hasChildren = false, isOpen = false, onToggle = {}, onClick = { if (selecting) toggle(f.id) else openLinks(f) }
                            ) {
                                Handle(f)
                                if (!selecting) Box {
                                    IconButton(onClick = { menu = true }, modifier = Modifier.size(36.dp)) { Icon(Icons.Rounded.MoreVert, "Options") }
                                    FolderMenu(f, menu) { menu = false }
                                }
                            }
                            }
                        }
                    }
                }
                else -> {
                    val cols = if (view == "icons") 3 else 2
                    val level = folders.filter { it.parentId == vm.browseFolder }.sortedBy { it.name.lowercase() }
                    if (here != null) com.blacklabs.linkbin.ui.common.DropUpBar(
                        zone, here.parentId, here.parentId?.let { id -> folders.firstOrNull { it.id == id }?.name } ?: "Folders",
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
                    )
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(cols), modifier = Modifier.fillMaxSize().then(gridDrag), state = gridState,
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottom),
                        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        gridItems(level, key = { it.id }) { f ->
                            val hasKids = folders.any { it.parentId == f.id }
                            var menu by remember { mutableStateOf(false) }
                            Box(Modifier.selectedFrame(f.id in sel, 22).dropTarget(zone, f.id).dropHighlight(zone, f.id, androidx.compose.foundation.shape.RoundedCornerShape(22.dp))) {
                                FolderTile(
                                    f = f, big = view != "icons", count = countIn(f), hasKids = hasKids,
                                    onClick = { if (selecting) toggle(f.id) else if (hasKids) vm.browseFolder = f.id else openLinks(f) },
                                    menu = {
                                        Box {
                                            IconButton(onClick = { menu = true }, modifier = Modifier.size(32.dp)) { Icon(Icons.Rounded.MoreVert, "Options", Modifier.size(18.dp)) }
                                            FolderMenu(f, menu) { menu = false }
                                        }
                                    }
                                )
                                if (selecting) SelectTick(f.id in sel, Modifier.align(Alignment.TopStart).padding(8.dp))
                                if (selecting && f.id in sel) Box(Modifier.align(Alignment.TopEnd).padding(4.dp)) { Handle(f) }
                            }
                        }
                    }
                    if (level.isEmpty()) {
                        Text(
                            if (here == null) "No folders yet. Tap New to create one." else "No folders inside. Tap Links to see its links, or New to add one.",
                            modifier = Modifier.fillMaxWidth().padding(24.dp), textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
        com.blacklabs.linkbin.ui.common.PasteBar(
            vm, if (view != "tree" && view != "list") vm.browseFolder else null,
            if (view != "tree" && view != "list") (here?.name ?: "Folders") else "the top level",
            Modifier.align(Alignment.BottomCenter).padding(start = 16.dp, end = 16.dp, bottom = padding.calculateBottomPadding() + 4.dp)
        )
        com.blacklabs.linkbin.ui.common.DragGhost(zone)
    }

    if (copyMany) FolderPickerDialog("Copy ${sel.size} folder(s) to", folders, onDismiss = { copyMany = false }) { target ->
        vm.transfer(payload(), target, copy = true); sel = emptySet()
    }
    if (showCreate) {
        val parent = createParent
        SingleInputDialog(if (parent != null) "New folder inside \"${vm.folderPath(parent)}\"" else "New folder", "Name", "", "Create", { showCreate = false }) {
            vm.addFolder(it, parent)
            if (parent != null && parent !in expanded) expanded.add(parent)
        }
    }
    if (askDeleteMany) {
        com.blacklabs.linkbin.ui.common.AlertDialog(
            onDismissRequest = { askDeleteMany = false },
            title = { Text("Delete ${sel.size} folder(s)?") },
            text = {
                Column {
                    Text(if (deepDelete) "The folders and EVERYTHING inside them (sub-folders, links and files) will be deleted." else "The folders are deleted; their links, files and sub-folders move up one level.")
                    Row(Modifier.fillMaxWidth().clickable { deepDelete = !deepDelete }.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        androidx.compose.material3.Checkbox(deepDelete, { deepDelete = it })
                        Text("Also delete everything inside")
                    }
                }
            },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = { askDeleteMany = false; vm.deleteFolders(selFolders, deepDelete); sel = emptySet() }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { androidx.compose.material3.TextButton(onClick = { askDeleteMany = false }) { Text("Cancel") } }
        )
    }
    if (moveMany) {
        val exclude = selFolders.flatMap { subtree(it.id) }.toSet()
        FolderPickerDialog("Move ${sel.size} folder(s) to", folders, exclude = exclude, onDismiss = { moveMany = false }) { target -> vm.moveFolders(selFolders, target); sel = emptySet() }
    }
    renaming?.let { f -> SingleInputDialog("Rename folder", "Name", f.name, "Rename", { renaming = null }) { vm.renameFolder(f, it) } }
    deleting?.let { f ->
        ConfirmDialog("Delete \"${f.name}\"?", "Links and folders inside move up one level. Nothing else is deleted.", "Delete", { deleting = null }) { vm.deleteFolder(f) }
    }
    iconFor?.let { f ->
        IconPickerDialog(current = f.iconKey, currentColor = f.color, initialQuery = f.name, onDismiss = { iconFor = null }) { key, color -> vm.setFolderIcon(f, key, color) }
    }
    movingFolder?.let { f ->
        FolderPickerDialog("Move \"${f.name}\" to", folders, exclude = subtree(f.id), onDismiss = { movingFolder = null }) { vm.moveFolder(f, it) }
    }
}

@Composable
private fun SpecialRows(vm: VaultViewModel, all: Int, unsorted: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        TreeRow(0, { FolderIcon("", 0xFF1E6BD6, 36.dp) }, "All links", "$all link(s)", false, false, {}, { vm.clearFilters(); vm.tab = Tab.VAULT }) {}
        TreeRow(0, { FolderIcon("", 0xFF475569, 36.dp) }, "Unsorted", "$unsorted link(s) not in a folder", false, false, {},
            { vm.clearFilters(); vm.filterFolder(UNSORTED); vm.tab = Tab.VAULT }) {}
    }
}

@Composable
private fun FolderTile(f: FolderEntity, big: Boolean, count: Int, hasKids: Boolean, onClick: () -> Unit, menu: @Composable () -> Unit) {
    Surface(
        onClick = onClick, shape = com.blacklabs.linkbin.ui.common.itemShape(), color = com.blacklabs.linkbin.ui.common.itemContainer(false),
        border = com.blacklabs.linkbin.ui.common.itemBorder(), modifier = Modifier.fillMaxWidth()
    ) {
        Box {
            Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = if (big) 18.dp else 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                FolderIcon(f.iconKey, f.color, if (big) 64.dp else 52.dp)
                Text(f.name, Modifier.padding(top = 8.dp), style = if (big) MaterialTheme.typography.titleMedium else MaterialTheme.typography.labelLarge, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                Text("$count link(s)" + if (hasKids) " · folders" else "", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
            Box(Modifier.align(Alignment.TopEnd)) { menu() }
        }
    }
}

@Composable
private fun TreeRow(
    depth: Int,
    icon: @Composable () -> Unit,
    title: String,
    subtitle: String,
    hasChildren: Boolean,
    isOpen: Boolean,
    onToggle: () -> Unit,
    onClick: () -> Unit,
    trailing: @Composable () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = com.blacklabs.linkbin.ui.common.itemShape(),
        color = com.blacklabs.linkbin.ui.common.itemContainer(false),
        border = com.blacklabs.linkbin.ui.common.itemBorder(),
        modifier = Modifier.fillMaxWidth().padding(start = (depth * 18).dp)
    ) {
        Row(Modifier.padding(start = 4.dp, end = 4.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            if (hasChildren) {
                IconButton(onClick = onToggle, modifier = Modifier.size(34.dp)) {
                    Icon(if (isOpen) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, if (isOpen) "Collapse" else "Expand")
                }
            } else Box(Modifier.size(8.dp))
            icon()
            Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            trailing()
        }
    }
}
