package com.blacklabs.linkbin.ui.explorer

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.ViewCompact
import androidx.compose.material.icons.rounded.ViewList
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.blacklabs.linkbin.data.Prefs
import com.blacklabs.linkbin.explorer.ConflictPolicy
import com.blacklabs.linkbin.explorer.TransferProgress
import com.blacklabs.linkbin.ui.common.AlertDialog
import com.blacklabs.linkbin.ui.common.FolderIcon
import com.blacklabs.linkbin.ui.common.Icon
import com.blacklabs.linkbin.ui.common.ToolPill
import com.blacklabs.linkbin.ui.common.sizeText
import java.io.File

// ---------------------------------------------------------------------------------------------
// Custom icons for real folders on the phone, keyed by absolute path.
// Stored in one prefs value ("fx.folderIcons"), one line per folder: path<TAB>iconKey<TAB>color.
// ---------------------------------------------------------------------------------------------

object FolderIconStore {
    private const val KEY = "fx.folderIcons"

    fun all(prefs: Prefs): Map<String, Pair<String, Long>> =
        prefs.custom(KEY, "").split('\n').mapNotNull { line ->
            val parts = line.split('\t')
            if (parts.size < 2 || parts[0].isBlank()) null
            else parts[0] to (parts[1] to (parts.getOrNull(2)?.toLongOrNull() ?: 0L))
        }.toMap()

    /** The chosen icon key + tint for [path], or null when the folder uses the default look. */
    fun get(prefs: Prefs, path: String): Pair<String, Long>? = all(prefs)[path]

    fun save(prefs: Prefs, path: String, iconKey: String, color: Long) {
        val map = all(prefs).toMutableMap()
        if (iconKey.isBlank() && color == 0L) map.remove(path) else map[path] = iconKey to color
        prefs.saveCustom(KEY, map.entries.joinToString("\n") { (p, v) -> "$p\t${v.first}\t${v.second}" })
    }
}

/** A real folder's picture: its chosen pack icon when one is set, else the default folder. */
@Composable
fun FxFolderIcon(prefs: Prefs, path: String, size: Dp, modifier: Modifier = Modifier) {
    val chosen = FolderIconStore.get(prefs, path)
    FolderIcon(chosen?.first ?: "", chosen?.second ?: 0L, size, modifier)
}

// ---------------------------------------------------------------------------------------------
// Breadcrumb path bar: Internal › Download › … — tap any crumb to jump there.
// [roots] are the storage roots (label to path); the longest matching root starts the trail,
// so SD-card paths breadcrumb from the card, not from internal storage.
// ---------------------------------------------------------------------------------------------

@Composable
fun BreadcrumbBar(path: String, roots: List<Pair<String, String>>, modifier: Modifier = Modifier, onJump: (String) -> Unit) {
    val root = roots.filter { path == it.second || path.startsWith(it.second + "/") }
        .maxByOrNull { it.second.length }
    val crumbs: List<Pair<String, String>> = if (root != null) {
        val rel = path.removePrefix(root.second).trim('/')
        val parts = if (rel.isEmpty()) emptyList() else rel.split('/')
        listOf(root.first to root.second) + parts.indices.map { i ->
            parts[i] to (root.second + "/" + parts.take(i + 1).joinToString("/"))
        }
    } else {
        // Outside every known root (e.g. /storage/… typed by a bookmark): crumb the whole path.
        val parts = path.trim('/').split('/').filter { it.isNotBlank() }
        parts.indices.map { i -> parts[i] to ("/" + parts.take(i + 1).joinToString("/")) }
    }
    Row(
        modifier.horizontalScroll(rememberScrollState()),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(1.dp)
    ) {
        crumbs.forEachIndexed { i, (label, target) ->
            if (i > 0) Icon(Icons.Rounded.ChevronRight, null, Modifier.size(15.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                label,
                Modifier.clip(RoundedCornerShape(9.dp))
                    .background(if (i == crumbs.lastIndex) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer)
                    .clickable { onJump(target) }
                    .padding(horizontal = 9.dp, vertical = 5.dp),
                fontSize = 13.sp,
                fontWeight = if (i == crumbs.lastIndex) FontWeight.Bold else FontWeight.Normal,
                maxLines = 1
            )
        }
    }
}

// ---------------------------------------------------------------------------------------------
// View options shared by the explorer and LinkFiles: list / grid / compact + sort order.
// ---------------------------------------------------------------------------------------------

val ViewModes = listOf("list" to "List", "grid" to "Grid", "compact" to "Compact")
val SortModes = listOf("name" to "Name", "date" to "Date", "size" to "Size", "type" to "Type")

@Composable
fun ViewOptionsRow(
    view: String,
    sort: String,
    onView: (String) -> Unit,
    onSort: (String) -> Unit,
    modifier: Modifier = Modifier,
    extra: (@Composable () -> Unit)? = null
) {
    var sortMenu by remember { mutableStateOf(false) }
    Row(
        modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        ViewModes.forEach { (key, label) ->
            ToolPill(selected = view == key, onClick = { onView(key) }, label = { Text(label) },
                leadingIcon = {
                    Icon(
                        when (key) { "grid" -> Icons.Rounded.GridView; "compact" -> Icons.Rounded.ViewCompact; else -> Icons.Rounded.ViewList },
                        null, Modifier.size(16.dp)
                    )
                })
        }
        androidx.compose.foundation.layout.Box {
            ToolPill(selected = false, onClick = { sortMenu = true },
                label = { Text("Sort: " + (SortModes.firstOrNull { it.first == sort }?.second ?: "Name")) })
            DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                SortModes.forEach { (key, label) ->
                    DropdownMenuItem(
                        text = { Text(label) },
                        leadingIcon = { if (sort == key) Icon(Icons.Rounded.Check, null, Modifier.size(18.dp)) },
                        onClick = { sortMenu = false; onSort(key) }
                    )
                }
            }
        }
        extra?.invoke()
    }
}

// ---------------------------------------------------------------------------------------------
// Floating paste bar: stays up while browsing until the user pastes or cancels.
// ---------------------------------------------------------------------------------------------

@Composable
fun FxPasteBar(
    count: Int,
    cut: Boolean,
    destination: String?,
    modifier: Modifier = Modifier,
    onCancel: () -> Unit,
    onPaste: () -> Unit
) {
    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.inverseSurface, shadowElevation = 10.dp, modifier = modifier) {
        Row(Modifier.padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                if (cut) Icons.Rounded.ContentCut else Icons.Rounded.ContentCopy, null,
                tint = MaterialTheme.colorScheme.inverseOnSurface, modifier = Modifier.size(18.dp)
            )
            Text(
                "  $count ${if (cut) "to move" else "to copy"}" +
                    if (destination != null) " · into $destination" else " · open a folder to paste",
                color = MaterialTheme.colorScheme.inverseOnSurface, fontSize = 13.sp, maxLines = 1,
                overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onCancel) { Text("Cancel", color = MaterialTheme.colorScheme.inverseOnSurface.copy(alpha = 0.7f)) }
            TextButton(onClick = onPaste, enabled = destination != null) {
                Text("Paste here", color = MaterialTheme.colorScheme.inversePrimary, fontWeight = FontWeight.Bold)
            }
        }
    }
}

/** Asked once per paste when names clash: skip, replace, or keep both. */
@Composable
fun ConflictDialog(names: List<String>, cut: Boolean, onDismiss: () -> Unit, onPick: (ConflictPolicy) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (names.size == 1) "\"${names[0]}\" already exists here" else "${names.size} items already exist here") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    names.take(6).joinToString("\n") { "• $it" } + if (names.size > 6) "\n• …and ${names.size - 6} more" else "",
                    fontSize = 13.sp
                )
                Text("What should happen to ${if (names.size == 1) "it" else "them"} while ${if (cut) "moving" else "copying"}?", fontSize = 13.sp)
            }
        },
        confirmButton = {
            Row {
                TextButton(onClick = { onPick(ConflictPolicy.SKIP) }) { Text("Skip") }
                TextButton(onClick = { onPick(ConflictPolicy.KEEP_BOTH) }) { Text("Keep both") }
                TextButton(onClick = { onPick(ConflictPolicy.REPLACE) }) { Text("Replace", color = MaterialTheme.colorScheme.error) }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel paste") } }
    )
}

/** Blocking progress while a paste runs: bytes, files and the current name. */
@Composable
fun TransferProgressDialog(label: String, progress: TransferProgress?) {
    AlertDialog(
        onDismissRequest = {},
        title = { Text(label) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val p = progress
                if (p == null || p.totalBytes <= 0L) LinearProgressIndicator(Modifier.fillMaxWidth())
                else LinearProgressIndicator(
                    progress = { (p.doneBytes.toFloat() / p.totalBytes).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth()
                )
                if (p != null) {
                    Text(
                        "${sizeText(p.doneBytes)} of ${sizeText(p.totalBytes)} · ${p.doneFiles}/${p.totalFiles} file(s)",
                        fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (p.current.isNotBlank()) Text(p.current, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        },
        confirmButton = {}
    )
}

/** True when [file] sits inside (or is) one of [dirs] — used to guard paste targets. */
fun isInsideAny(file: File, dirs: List<File>): Boolean {
    val p = try { file.canonicalPath } catch (e: Exception) { file.path }
    return dirs.any { d ->
        val dp = try { d.canonicalPath } catch (e: Exception) { d.path }
        p == dp || p.startsWith(dp + File.separator)
    }
}
