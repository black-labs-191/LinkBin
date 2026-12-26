package com.blacklabs.linkbin.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.blacklabs.linkbin.data.IconCatalog

val FolderColors = listOf(
    0xFF0B7A75L, 0xFF1E6BD6L, 0xFF6C47E0L, 0xFFD6336CL, 0xFFE8590CL, 0xFF2B9348L, 0xFFB7860BL, 0xFF475569L
)

/** A folder's picture: the chosen pack icon, or a tinted default folder. */
@Composable
fun FolderIcon(iconKey: String, color: Long, size0: Dp, modifier: Modifier = Modifier) {
    val il = LocalItemLook.current
    val size = size0 * (il.folderIcon.value / 40f)
    val tint = when {
        il.folderStyle == "mono" -> MaterialTheme.colorScheme.onSurfaceVariant
        color != 0L -> Color(color)
        else -> MaterialTheme.colorScheme.primary
    }
    Box(
        modifier.size(size).clip(RoundedCornerShape(size / 3.2f))
            .background(if (il.folderStyle == "outline") Color.Transparent else tint.copy(alpha = 0.16f))
            .then(if (il.folderStyle == "outline") Modifier.border(1.5.dp, tint, RoundedCornerShape(size / 3.2f)) else Modifier),
        contentAlignment = Alignment.Center
    ) {
        if (iconKey.isBlank()) {
            Icon(Icons.Rounded.Folder, null, tint = tint, modifier = Modifier.size(size * 0.58f))
        } else {
            AsyncImage(
                model = IconCatalog.assetUri(iconKey),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(size * 0.78f)
            )
        }
    }
}

/** Full-screen searchable picker for the whole icon pack. */
@Composable
fun IconPickerDialog(
    current: String,
    currentColor: Long,
    initialQuery: String = "",
    onDismiss: () -> Unit,
    onPick: (key: String, color: Long) -> Unit
) {
    var query by remember { mutableStateOf(initialQuery) }
    var color by remember { mutableStateOf(currentColor) }
    val results = remember(query) { IconCatalog.search(query) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxSize().padding(top = 28.dp)) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, "Close") }
                    Text("Choose an icon", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    TextButton(onClick = { onPick("", color); onDismiss() }) { Text("Default") }
                }
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search ${IconCatalog.all().size} icons, e.g. google") },
                    leadingIcon = { Icon(Icons.Rounded.Search, null) },
                    singleLine = true,
                    shape = RoundedCornerShape(28.dp),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Box(
                            Modifier.size(30.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant)
                                .border(if (color == 0L) 2.dp else 0.dp, MaterialTheme.colorScheme.primary, CircleShape)
                                .clickable { color = 0L },
                            contentAlignment = Alignment.Center
                        ) { Text("A", style = MaterialTheme.typography.labelMedium) }
                    }
                    items(FolderColors) { c ->
                        Box(
                            Modifier.size(30.dp).clip(CircleShape).background(Color(c))
                                .border(if (color == c) 3.dp else 0.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                .clickable { color = c }
                        )
                    }
                }
                if (results.isEmpty()) {
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { Text("No icons match \"$query\"") }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(78.dp),
                        contentPadding = PaddingValues(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        // weight, not fillMaxSize: fillMaxSize takes the whole column
                        // height and pushes the grid's last rows off the bottom.
                        modifier = Modifier.weight(1f)
                    ) {
                        items(results, key = { it.key }) { e ->
                            Column(
                                Modifier.clip(RoundedCornerShape(14.dp))
                                    .background(if (e.key == current) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                                    .clickable { onPick(e.key, color); onDismiss() }
                                    .padding(6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                AsyncImage(
                                    model = IconCatalog.assetUri(e.key),
                                    contentDescription = e.name,
                                    modifier = Modifier.size(52.dp)
                                )
                                Text(e.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }
    }
}

data class FolderRow(val folder: com.blacklabs.linkbin.data.FolderEntity, val depth: Int)

/** Depth-first flattening of the folder tree, children sorted by name. */
fun flattenFolders(all: List<com.blacklabs.linkbin.data.FolderEntity>, exclude: Set<Long> = emptySet()): List<FolderRow> {
    val byParent = all.groupBy { it.parentId }
    val out = ArrayList<FolderRow>()
    fun walk(parent: Long?, depth: Int) {
        byParent[parent]?.sortedBy { it.name.lowercase() }?.forEach { f ->
            if (f.id in exclude) return@forEach
            out.add(FolderRow(f, depth)); walk(f.id, depth + 1)
        }
    }
    walk(null, 0)
    // orphans (parent missing) are shown at top level so nothing is unreachable
    val seen = out.map { it.folder.id }.toSet()
    all.filter { it.id !in seen && it.id !in exclude }.forEach { out.add(FolderRow(it, 0)) }
    return out
}

@Composable
fun FolderPickerDialog(
    title: String,
    folders: List<com.blacklabs.linkbin.data.FolderEntity>,
    exclude: Set<Long> = emptySet(),
    noneLabel: String = "No folder (top level)",
    onNew: ((String) -> Unit)? = null,
    onDismiss: () -> Unit,
    onPick: (Long?) -> Unit
) {
    val rows = remember(folders, exclude) { flattenFolders(folders, exclude) }
    var creating by remember { mutableStateOf(false) }
    if (creating && onNew != null) {
        SingleInputDialog("New folder", "Name", "", "Create", { creating = false }) { onNew(it) }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            androidx.compose.foundation.lazy.LazyColumn(Modifier.fillMaxWidth().heightIn(max = 400.dp)) {
                item {
                    Row(
                        Modifier.fillMaxWidth().clickable { onPick(null); onDismiss() }.padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FolderIcon("", 0L, 34.dp)
                        Text(noneLabel, Modifier.padding(start = 12.dp), style = MaterialTheme.typography.bodyLarge)
                    }
                }
                items(rows, key = { it.folder.id }) { r ->
                    Row(
                        Modifier.fillMaxWidth().clickable { onPick(r.folder.id); onDismiss() }
                            .padding(start = (r.depth * 20).dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FolderIcon(r.folder.iconKey, r.folder.color, 34.dp)
                        Text(r.folder.name, Modifier.padding(start = 12.dp), maxLines = 1, overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        },
        confirmButton = { if (onNew != null) TextButton(onClick = { creating = true }) { Text("+ New folder") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
