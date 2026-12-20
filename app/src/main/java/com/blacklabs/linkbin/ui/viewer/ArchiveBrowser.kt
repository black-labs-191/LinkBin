package com.blacklabs.linkbin.ui.viewer

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material.icons.rounded.ViewList
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import com.blacklabs.linkbin.ui.common.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.blacklabs.linkbin.VaultViewModel
import com.blacklabs.linkbin.archive.Archives
import com.blacklabs.linkbin.data.FileEntity
import com.blacklabs.linkbin.ui.common.sizeText
import com.blacklabs.linkbin.ui.theme.LocalLook
import com.blacklabs.linkbin.ui.theme.mix
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class Node(val name: String, val path: String, val folder: Boolean, val size: Long, val count: Int)

private fun typeOf(name: String): Triple<ImageVector, Color, String> {
    val e = name.substringAfterLast('.', "").lowercase()
    return when (e) {
        "jpg", "jpeg", "png", "gif", "webp", "bmp", "heic", "svg" -> Triple(Icons.Rounded.Image, Color(0xFFF2A60D), "image")
        "mp4", "mkv", "avi", "mov", "webm", "3gp" -> Triple(Icons.Rounded.VideoFile, Color(0xFFD6336C), "video")
        "mp3", "wav", "m4a", "aac", "ogg", "flac" -> Triple(Icons.Rounded.AudioFile, Color(0xFF8259DC), "audio")
        "pdf" -> Triple(Icons.Rounded.PictureAsPdf, Color(0xFFE5484D), "pdf")
        "doc", "docx", "txt", "md", "rtf", "odt" -> Triple(Icons.Rounded.Description, Color(0xFF2F6BD6), "doc")
        "xls", "xlsx", "csv", "ods" -> Triple(Icons.Rounded.TableChart, Color(0xFF2E9E5B), "sheet")
        "apk", "apks", "xapk" -> Triple(Icons.Rounded.Android, Color(0xFF3DAA5C), "apk")
        "zip", "rar", "7z", "tar", "gz", "bz2", "xz" -> Triple(Icons.Rounded.FolderZip, Color(0xFFE8561A), "archive")
        "kt", "java", "xml", "json", "js", "html", "css", "py", "kts", "gradle", "c", "cpp", "sh", "toml", "properties" -> Triple(Icons.Rounded.Code, Color(0xFF475569), "code")
        else -> Triple(Icons.Rounded.InsertDriveFile, Color(0xFF64748B), "file")
    }
}

/** Archive browser in the style of ZArchiver: folders, file types, search, sort, list/grid, select, unpack anywhere. */
@Composable
fun ArchiveView(vm: VaultViewModel, file: FileEntity, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val prefs = vm.prefs
    val look = LocalLook.current
    var problem by remember { mutableStateOf("") }
    val entries by produceState<List<Archives.Entry>?>(null, file.path) {
        value = withContext(Dispatchers.IO) {
            try { Archives.list(java.io.File(file.path)) } catch (e: Throwable) { problem = Archives.why(file.name, e); emptyList() }
        }
    }
    var path by remember { mutableStateOf("") }
    var picked by remember { mutableStateOf(setOf<String>()) }
    var search by remember { mutableStateOf<String?>(null) }
    var menu by remember { mutableStateOf(false) }
    var view by remember { mutableStateOf(prefs.custom("arc.view", "list")) }
    var sort by remember { mutableStateOf(prefs.custom("arc.sort", "name")) }
    var foldersFirst by remember { mutableStateOf(prefs.custom("arc.foldersFirst", "1") == "1") }
    var pendingTree by remember { mutableStateOf<Set<String>?>(null) }
    val tree = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) vm.extractToTree(file, pendingTree, uri)
        pendingTree = null
    }
    BackHandler {
        when {
            search != null -> search = null
            picked.isNotEmpty() -> picked = emptySet()
            path.isNotEmpty() -> path = path.substringBeforeLast('/', "")
            else -> onClose()
        }
    }
    val all = entries ?: emptyList()
    val clean = remember(all) { all.map { it.copy(name = it.name.replace('\\', '/').trimStart('/')) } }
    val nodes: List<Node> = remember(clean, path, search, sort, foldersFirst) {
        val q = search
        val list = if (!q.isNullOrBlank()) clean.filter { it.name.substringAfterLast('/').contains(q, true) }.map { Node(it.name.substringAfterLast('/'), it.name, false, it.size, 0) }
        else {
            val prefix = if (path.isEmpty()) "" else "$path/"
            val here = clean.filter { it.name.startsWith(prefix) }
            val dirs = here.map { it.name.removePrefix(prefix) }.filter { it.contains('/') }.groupBy { it.substringBefore('/') }
                .map { (d, items) -> Node(d, prefix + d, true, here.filter { it.name.startsWith("$prefix$d/") }.sumOf { it.size.coerceAtLeast(0) }, items.size) }
            val files = here.filter { !it.name.removePrefix(prefix).contains('/') }.map { Node(it.name.substringAfterLast('/'), it.name, false, it.size, 0) }
            dirs + files
        }
        val sorted = when (sort) {
            "size" -> list.sortedByDescending { it.size }
            "type" -> list.sortedWith(compareBy<Node> { it.name.substringAfterLast('.', "") }.thenBy { it.name.lowercase() })
            else -> list.sortedBy { it.name.lowercase() }
        }
        if (foldersFirst) sorted.sortedByDescending { it.folder } else sorted
    }
    fun filesUnder(n: Node): Set<String> = if (n.folder) clean.filter { it.name.startsWith(n.path + "/") }.map { it.name }.toSet() else setOf(n.path)
    val selectedFiles: Set<String> = picked
    val ext = file.name.substringAfterLast('.', "").uppercase()
    val total = clean.sumOf { it.size.coerceAtLeast(0) }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            // top bar
            Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.primaryContainer).padding(horizontal = 6.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { if (path.isNotEmpty()) path = path.substringBeforeLast('/', "") else onClose() }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
                if (search != null) {
                    OutlinedTextField(search ?: "", { search = it }, singleLine = true, placeholder = { Text("Search inside") }, modifier = Modifier.weight(1f))
                } else Column(Modifier.weight(1f)) {
                    Text(if (picked.isNotEmpty()) "${picked.size} selected" else file.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(if (path.isEmpty()) "/" else "/$path", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                IconButton(onClick = { search = if (search == null) "" else null }) { Icon(Icons.Rounded.Search, "Search") }
                IconButton(onClick = { view = if (view == "list") "grid" else "list"; prefs.saveCustom("arc.view", view) }) {
                    Icon(if (view == "list") Icons.Rounded.GridView else Icons.Rounded.ViewList, "Change view")
                }
                Box {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, "More") }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        listOf("name" to "Sort by name", "size" to "Sort by size", "type" to "Sort by type").forEach { (k, l) ->
                            DropdownMenuItem(text = { Text((if (sort == k) "✓ " else "") + l) }, onClick = { menu = false; sort = k; prefs.saveCustom("arc.sort", k) })
                        }
                        DropdownMenuItem(text = { Text((if (foldersFirst) "✓ " else "") + "Folders first") }, onClick = { menu = false; foldersFirst = !foldersFirst; prefs.saveCustom("arc.foldersFirst", if (foldersFirst) "1" else "0") })
                        DropdownMenuItem(text = { Text("Select files over 10 MiB") }, onClick = {
                            menu = false; picked = clean.filter { it.size > 10L * 1024 * 1024 }.map { it.name }.toSet()
                            if (picked.isEmpty()) vm.say("No files over 10 MiB")
                        })
                        DropdownMenuItem(text = { Text("Select everything") }, onClick = { menu = false; picked = clean.map { it.name }.toSet() })
                        DropdownMenuItem(text = { Text("Open with another app") }, onClick = { menu = false; vm.openExternally(ctx, file) })
                    }
                }
            }
            // info card
            Surface(shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                Row(
                    Modifier.background(Brush.linearGradient(listOf(mix(look.accent, Color.White, 0.75f), mix(look.accent2, Color.White, 0.8f)))).padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).background(Brush.linearGradient(listOf(Color(0xFFFF9A4D), Color(0xFFE8561A)))), contentAlignment = Alignment.Center) {
                        Text(ext.take(4), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text("${clean.size} files · ${sizeText(total)}", fontWeight = FontWeight.SemiBold, color = Color(0xFF1C2438))
                        val ratio = if (total > 0) (100 - file.size * 100 / total).coerceIn(0, 99) else 0
                        Text("Packed ${sizeText(file.size)} · saves $ratio%", fontSize = 12.sp, color = Color(0xFF3D4558))
                    }
                }
            }
            // breadcrumb chips
            if (path.isNotEmpty() && search == null) LazyRow(contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item { FilterChip(selected = false, onClick = { path = "" }, label = { Text("Root") }) }
                val parts = path.split('/')
                items(parts.size) { i -> FilterChip(selected = i == parts.lastIndex, onClick = { path = parts.take(i + 1).joinToString("/") }, label = { Text(parts[i]) }) }
            }
            when {
                entries == null -> Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                clean.isEmpty() -> Column(Modifier.weight(1f).fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Icon(Icons.Rounded.FolderZip, null, Modifier.size(64.dp), tint = Color(0xFFE8561A))
                    Text(problem.ifBlank { "This archive is empty." }, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 12.dp))
                    TextButton(onClick = { vm.openExternally(ctx, file) }) { Text("Open with another app") }
                }
                view == "grid" -> LazyVerticalGrid(GridCells.Adaptive(104.dp), Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(nodes.size) { i ->
                        val n = nodes[i]
                        val sel = filesUnder(n).let { it.isNotEmpty() && selectedFiles.containsAll(it) }
                        NodeTile(n, sel, Modifier.combinedClickable(
                            onClick = { if (picked.isNotEmpty()) picked = if (sel) picked - filesUnder(n) else picked + filesUnder(n) else if (n.folder) path = n.path else vm.openFromArchive(ctx, file, n.path) },
                            onLongClick = { picked = if (sel) picked - filesUnder(n) else picked + filesUnder(n) }
                        ))
                    }
                }
                else -> LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)) {
                    items(nodes, key = { it.path + it.folder }) { n ->
                        val sel = filesUnder(n).let { it.isNotEmpty() && selectedFiles.containsAll(it) }
                        val (icon, color, _) = if (n.folder) Triple(Icons.Rounded.Folder, Color(0xFFF2B705), "folder") else typeOf(n.name)
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                                .background(if (sel) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                                .combinedClickable(
                                    onClick = { if (picked.isNotEmpty()) picked = if (sel) picked - filesUnder(n) else picked + filesUnder(n) else if (n.folder) path = n.path else vm.openFromArchive(ctx, file, n.path) },
                                    onLongClick = { picked = if (sel) picked - filesUnder(n) else picked + filesUnder(n) }
                                ).padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(color.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                                Icon(icon, null, tint = color, modifier = Modifier.size(24.dp))
                            }
                            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                                Text(n.name, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = if (n.folder) FontWeight.SemiBold else FontWeight.Normal)
                                Text(if (n.folder) "${n.count} items · ${sizeText(n.size)}" else sizeText(n.size.coerceAtLeast(0)) + (if (search != null) " · " + n.path.substringBeforeLast('/', "/") else ""),
                                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            if (picked.isNotEmpty()) Icon(if (sel) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked, null, tint = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline)
                            else if (n.folder) Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            if (clean.isNotEmpty()) Surface(tonalElevation = 3.dp, shadowElevation = 8.dp) {
                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { vm.extractZip(file, picked.takeIf { it.isNotEmpty() }); onClose() }, modifier = Modifier.weight(1f).height(48.dp)) {
                            Icon(Icons.Rounded.Unarchive, null, Modifier.size(18.dp)); Text(if (picked.isEmpty()) "  Unpack all" else "  Unpack ${picked.size}")
                        }
                        OutlinedButton(onClick = { pendingTree = picked.takeIf { it.isNotEmpty() }; tree.launch(null) }, modifier = Modifier.weight(1f).height(48.dp)) {
                            Text("To phone folder…")
                        }
                    }
                    if (picked.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { picked = emptySet() }, modifier = Modifier.weight(1f)) { Text("Clear selection") }
                        OutlinedButton(onClick = { picked = clean.map { it.name }.toSet() }, modifier = Modifier.weight(1f)) { Text("Select all") }
                    }
                }
            }
        }
    }
}

@Composable
private fun NodeTile(n: Node, selected: Boolean, modifier: Modifier) {
    val (icon, color, _) = if (n.folder) Triple(Icons.Rounded.Folder, Color(0xFFF2B705), "folder") else typeOf(n.name)
    Column(
        modifier.clip(RoundedCornerShape(18.dp)).background(if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer).padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(Modifier.size(54.dp).clip(CircleShape).background(color.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) { Icon(icon, null, tint = color, modifier = Modifier.size(30.dp)) }
        Text(n.name, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
        Text(if (n.folder) "${n.count} items" else sizeText(n.size.coerceAtLeast(0)), fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
