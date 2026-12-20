package com.blacklabs.linkbin.ui.vault

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Share
import androidx.compose.foundation.gestures.scrollBy
import com.blacklabs.linkbin.ui.common.dragToSelect
import com.blacklabs.linkbin.ui.common.keyAt
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material.icons.rounded.Unarchive
import com.blacklabs.linkbin.ui.common.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import com.blacklabs.linkbin.ui.common.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.blacklabs.linkbin.R
import com.blacklabs.linkbin.SortMode
import com.blacklabs.linkbin.StatusFilter
import com.blacklabs.linkbin.UNSORTED
import com.blacklabs.linkbin.VaultViewModel
import com.blacklabs.linkbin.ui.common.ChoiceDialog
import com.blacklabs.linkbin.ui.common.ConfirmDialog
import com.blacklabs.linkbin.ui.common.rememberExporter

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun VaultScreen(vm: VaultViewModel, padding: PaddingValues) {
    val ctx = LocalContext.current
    val results by vm.visible.collectAsStateWithLifecycle()
    var subset by remember { mutableStateOf("Any") }
    val links = remember(results, subset) { results.filter { link -> when (subset) {
        "Offline" -> link.hasSnapshot
        "Notes" -> link.notes.isNotBlank()
        "Untagged" -> link.tagList().isEmpty()
        else -> true
    } } }
    val query by vm.query.collectAsStateWithLifecycle()
    val folders by vm.folders.collectAsStateWithLifecycle()
    val selected = vm.selected
    val selecting = selected.isNotEmpty()
    val folderNames = folders.associate { it.id to it.name }
    val export = rememberExporter(vm)

    var tagDialog by remember { mutableStateOf(false) }
    var moveDialog by remember { mutableStateOf(false) }
    var exportDialog by remember { mutableStateOf(false) }
    var deleteConfirm by remember { mutableStateOf(false) }
    var sortMenu by remember { mutableStateOf(false) }
    var moreMenu by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().padding(top = padding.calculateTopPadding())) {
        if (selecting) {
            androidx.activity.compose.BackHandler { vm.clearSelection() }
            com.blacklabs.linkbin.ui.common.SelectionBar(
                count = selected.size, total = links.size,
                onClose = { vm.clearSelection() }, onSelectAll = { vm.selectAll() }, onSelectNone = { vm.clearSelection() },
                actions = {
                    IconButton(onClick = { vm.shareLinks(ctx, vm.selectedLinks()) }) { Icon(Icons.Rounded.Share, "Share") }
                    IconButton(onClick = { moveDialog = true }) { Icon(Icons.Rounded.DriveFileMove, "Move to folder") }
                    IconButton(onClick = { deleteConfirm = true }) { Icon(Icons.Rounded.Delete, "Delete") }
                },
                menu = { close ->
                    val anyActive = vm.selectedLinks().any { !it.archived }
                    DropdownMenuItem(text = { Text("Cut (paste in a folder)") }, onClick = {
                        close(); vm.cutOrCopy(com.blacklabs.linkbin.DragPayload(links = selected.toList(), label = "${selected.size} link(s)"), false); vm.clearSelection()
                    })
                    DropdownMenuItem(text = { Text("Copy (paste in a folder)") }, onClick = {
                        close(); vm.cutOrCopy(com.blacklabs.linkbin.DragPayload(links = selected.toList(), label = "${selected.size} link(s)"), true); vm.clearSelection()
                    })
                    DropdownMenuItem(text = { Text("Add tags") }, onClick = { close(); tagDialog = true })
                    DropdownMenuItem(text = { Text(if (anyActive) "Archive" else "Unarchive") }, onClick = { close(); vm.setArchived(selected.toList(), anyActive); vm.clearSelection() })
                    DropdownMenuItem(text = { Text("Pin") }, onClick = { close(); vm.setPinned(selected.toList(), true); vm.clearSelection() })
                    DropdownMenuItem(text = { Text("Unpin") }, onClick = { close(); vm.setPinned(selected.toList(), false); vm.clearSelection() })
                    DropdownMenuItem(text = { Text("Add to favorites") }, onClick = { close(); vm.setFavorite(selected.toList(), true); vm.clearSelection() })
                    DropdownMenuItem(text = { Text("Remove from favorites") }, onClick = { close(); vm.setFavorite(selected.toList(), false); vm.clearSelection() })
                    DropdownMenuItem(text = { Text("Mark as read") }, onClick = { close(); vm.setRead(selected.toList(), true); vm.clearSelection() })
                    DropdownMenuItem(text = { Text("Mark as unread") }, onClick = { close(); vm.setRead(selected.toList(), false); vm.clearSelection() })
                    DropdownMenuItem(text = { Text("Open all") }, onClick = { close(); vm.requestBatchOpen(ctx, vm.selectedLinks()) })
                    DropdownMenuItem(text = { Text("Copy links") }, onClick = {
                        close()
                        val cm = ctx.getSystemService(android.content.ClipboardManager::class.java)
                        cm?.setPrimaryClip(android.content.ClipData.newPlainText("Links", vm.selectedLinks().joinToString("\n") { it.url }))
                        vm.say("${selected.size} link(s) copied")
                    })
                    DropdownMenuItem(text = { Text("Export selected") }, onClick = { close(); exportDialog = true })
                }
            )
        } else {
            HomeHeader(vm, query.text) { vm.setText(it) }
        }

        if (!selecting) com.blacklabs.linkbin.ui.common.ToolControls("${links.size} links", listOf("Any", "Offline", "Notes", "Untagged"), subset) { subset = it }
        val clip = vm.clipUrl
        if (clip != null && !selecting) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer).padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Copied link: ${clip.removePrefix("https://").removePrefix("http://").take(40)}",
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    maxLines = 1,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = { vm.saveClip() }) { Text("Save") }
                IconButton(onClick = { vm.dismissClip() }) { Icon(Icons.Rounded.Close, "Dismiss") }
            }
        }

        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val filters = listOf(
                StatusFilter.ALL to "All", StatusFilter.UNREAD to "Unread", StatusFilter.PINNED to "Pinned",
                StatusFilter.FAVORITES to "Favorites", StatusFilter.ARCHIVED to "Archived"
            )
            items(filters) { (f, label) ->
                FilterChip(selected = query.status == f, onClick = { vm.setStatus(f) }, label = { Text(label) })
            }
        }

        if (query.tag != null || query.folderId != null || query.domain != null) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                query.tag?.let { t ->
                    item { FilterChip(selected = true, onClick = { vm.filterTag(null) }, label = { Text("#$t") }, trailingIcon = { Icon(Icons.Rounded.Close, null, Modifier.size(16.dp)) }) }
                }
                query.folderId?.let { f ->
                    val name = if (f == UNSORTED) "Unsorted" else folderNames[f] ?: "Folder"
                    item { FilterChip(selected = true, onClick = { vm.filterFolder(null) }, label = { Text(name) }, trailingIcon = { Icon(Icons.Rounded.Close, null, Modifier.size(16.dp)) }) }
                }
                query.domain?.let { d ->
                    item { FilterChip(selected = true, onClick = { vm.filterDomain(null) }, label = { Text(d) }, trailingIcon = { Icon(Icons.Rounded.Close, null, Modifier.size(16.dp)) }) }
                }
            }
        }

        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("${links.size} link(s)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.outline, modifier = Modifier.weight(1f))
            IconButton(onClick = { vm.viewDialog = "links" }) { Icon(Icons.Rounded.ViewAgenda, "Change view") }
            Box {
                IconButton(onClick = { sortMenu = true }) { Icon(Icons.Rounded.Sort, "Sort") }
                DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                    listOf(
                        SortMode.NEWEST to "Newest first", SortMode.OLDEST to "Oldest first",
                        SortMode.MOST_OPENED to "Most opened", SortMode.ALPHA to "Alphabetical"
                    ).forEach { (m, label) ->
                        DropdownMenuItem(
                            text = { Text(if (query.sort == m) "• $label" else label) },
                            onClick = { sortMenu = false; vm.setSort(m) }
                        )
                    }
                }
            }
        }

        if (links.isEmpty()) {
            Column(Modifier.fillMaxSize().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                androidx.compose.foundation.Image(painterResource(R.drawable.linkbin_logo), null, Modifier.height(120.dp))
                Text("Nothing here yet", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 12.dp))
                Text(
                    "Share a link from any app to LinkBin, or tap + to add one.",
                    textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        } else {
            val lv = vm.prefs.linkView
            val showThumb = vm.prefs.showThumbs
            val showDesc = vm.prefs.showDesc
            val showTags = vm.prefs.showTags
            val listState = androidx.compose.foundation.lazy.rememberLazyListState()
            val gridState = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
            val edge = com.blacklabs.linkbin.ui.common.rememberEdgeSpeed()
            val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
            val selector = remember {
                com.blacklabs.linkbin.ui.common.DragSelector({ vm.visible.value.map { it.id } }, { vm.selected }, { s -> vm.selected = s.filterIsInstance<Long>().toSet() })
            }
            val isGrid = lv == "grid2" || lv == "grid3"
            com.blacklabs.linkbin.ui.common.EdgeScroll(edge.floatValue) { sp -> if (isGrid) gridState.scrollBy(sp) else listState.scrollBy(sp) }
            val dragSelect = Modifier.dragToSelect(
                selector,
                { p -> (if (isGrid) gridState.keyAt(p) else listState.keyAt(p)) as? Long },
                { edge.floatValue = it },
                { haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress) }
            )
            fun actionsFor(link: com.blacklabs.linkbin.data.LinkEntity) = CardActions(
                onOpen = { vm.openLink(ctx, link) },
                onCopy = { vm.copyLink(ctx, link) },
                onShare = { vm.shareLinks(ctx, listOf(link)) },
                onPin = { vm.setPinned(listOf(link.id), !link.pinned) },
                onArchive = { vm.setArchived(listOf(link.id), !link.archived) },
                onEdit = { vm.openEditor(link.id) },
                onFavorite = { vm.setFavorite(listOf(link.id), !link.favorite) },
                onRead = { vm.setRead(listOf(link.id), !link.read) },
                onRefresh = { vm.refreshMetadata(link.id) },
                onReader = { vm.overlay = com.blacklabs.linkbin.Overlay.Reader(link.id) },
                onDelete = { vm.delete(listOf(link.id)) },
                onClick = { if (selecting) vm.toggleSelect(link.id) else vm.openLink(ctx, link) },
                onLongClick = { /* hold-and-drag selection is handled by the list */ }
            )
            if (lv == "grid2" || lv == "grid3") {
                androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
                    columns = androidx.compose.foundation.lazy.grid.GridCells.Fixed(if (lv == "grid2") 2 else 3),
                    state = gridState,
                    modifier = Modifier.fillMaxSize().then(dragSelect),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = padding.calculateBottomPadding() + 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    gridItems(links, key = { it.id }) { link ->
                        LinkGridTile(link, link.id in selected, actionsFor(link), big = lv == "grid2", showThumb = showThumb)
                    }
                }
            } else LazyColumn(
                Modifier.fillMaxSize().then(dragSelect),
                state = listState,
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = padding.calculateBottomPadding() + 8.dp),
                verticalArrangement = Arrangement.spacedBy(if (lv == "compact") 6.dp else 10.dp)
            ) {
                items(links, key = { it.id }) { link ->
                    val current by rememberUpdatedState(link)
                    val dismiss = rememberSwipeToDismissBoxState(
                        confirmValueChange = { v ->
                            when (v) {
                                SwipeToDismissBoxValue.StartToEnd -> vm.setArchived(listOf(current.id), !current.archived)
                                SwipeToDismissBoxValue.EndToStart -> vm.delete(listOf(current.id))
                                SwipeToDismissBoxValue.Settled -> Unit
                            }
                            false
                        }
                    )
                    SwipeToDismissBox(
                        modifier = Modifier.animateItemPlacement(),
                        state = dismiss,
                        enableDismissFromStartToEnd = !selecting,
                        enableDismissFromEndToStart = !selecting,
                        backgroundContent = {
                            val dir = dismiss.dismissDirection
                            Box(
                                Modifier.fillMaxSize().clip(RoundedCornerShape(18.dp))
                                    .background(if (dir == SwipeToDismissBoxValue.EndToStart) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer)
                                    .padding(horizontal = 20.dp),
                                contentAlignment = if (dir == SwipeToDismissBoxValue.EndToStart) Alignment.CenterEnd else Alignment.CenterStart
                            ) {
                                Icon(if (dir == SwipeToDismissBoxValue.EndToStart) Icons.Rounded.Delete else Icons.Rounded.Archive, null)
                            }
                        }
                    ) {
                        val fname = link.folderId?.let { folderNames[it] }
                        when (lv) {
                            "compact" -> LinkCompactRow(link, fname, link.id in selected, actionsFor(link))
                            "large" -> LinkLargeCard(link, fname, link.id in selected, actionsFor(link), showThumb, showDesc)
                            else -> LinkCard(
                                link = link, folderName = fname, selected = link.id in selected, actions = actionsFor(link),
                                onTagClick = { vm.filterTag(it) }, onDomainClick = { vm.filterDomain(it) },
                                showThumb = showThumb, showDesc = showDesc, showTags = showTags
                            )
                        }
                    }
                }
            }
        }
    }

    if (tagDialog) {
        var text by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { tagDialog = false },
            title = { Text("Add tags to ${selected.size} link(s)") },
            text = {
                OutlinedTextField(value = text, onValueChange = { text = it }, label = { Text("Tags, separated by commas") }, modifier = Modifier.fillMaxWidth())
            },
            confirmButton = {
                TextButton(onClick = { vm.addTags(selected.toList(), text); tagDialog = false; vm.clearSelection() }) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { tagDialog = false }) { Text("Cancel") } }
        )
    }
    if (moveDialog) {
        com.blacklabs.linkbin.ui.common.FolderPickerDialog(
            title = "Move to folder", folders = folders, onNew = { n -> vm.addFolder(n) },
            onDismiss = { moveDialog = false }
        ) { id ->
            vm.moveTo(selected.toList(), id)
            vm.clearSelection()
        }
    }
    if (exportDialog) {
        ChoiceDialog(
            title = "Export selected as",
            options = listOf("json" to "JSON", "csv" to "CSV", "html" to "HTML bookmarks"),
            onDismiss = { exportDialog = false }
        ) { fmt -> export(fmt, selected) }
    }
    if (deleteConfirm) {
        ConfirmDialog(
            title = "Delete ${selected.size} link(s)?",
            message = "You can undo right after deleting.",
            confirm = "Delete",
            onDismiss = { deleteConfirm = false }
        ) { vm.delete(selected.toList()); vm.clearSelection() }
    }
    vm.confirmBatch?.let { batch ->
        ConfirmDialog(
            title = "Open ${batch.size} links?",
            message = "They will open one after another in your browser.",
            confirm = "Open all",
            onDismiss = { vm.confirmBatch = null }
        ) { vm.runBatch(ctx, batch) }
    }
}
