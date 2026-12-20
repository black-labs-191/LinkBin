package com.blacklabs.linkbin.ui.explorer

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import com.blacklabs.linkbin.ui.common.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import com.blacklabs.linkbin.VaultViewModel
import com.blacklabs.linkbin.data.FileEntity
import com.blacklabs.linkbin.explorer.FileOps
import com.blacklabs.linkbin.ui.common.AlertDialog
import com.blacklabs.linkbin.ui.common.sizeText
import com.blacklabs.linkbin.ui.settings.PageHeader
import com.blacklabs.linkbin.ui.theme.LocalLook
import com.blacklabs.linkbin.ui.theme.mix
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.DateFormat
import java.util.Date

private fun iconFor(f: File): Pair<ImageVector, Color> {
    if (f.isDirectory) return Icons.Rounded.Folder to Color(0xFFF2B705)
    return when (f.extension.lowercase()) {
        "jpg", "jpeg", "png", "gif", "webp", "bmp", "heic" -> Icons.Rounded.Image to Color(0xFFF2A60D)
        "mp4", "mkv", "avi", "mov", "webm", "3gp" -> Icons.Rounded.VideoFile to Color(0xFFD6336C)
        "mp3", "wav", "m4a", "aac", "ogg", "flac", "opus" -> Icons.Rounded.AudioFile to Color(0xFF8259DC)
        "pdf" -> Icons.Rounded.PictureAsPdf to Color(0xFFE5484D)
        "doc", "docx", "txt", "md", "rtf", "odt" -> Icons.Rounded.Description to Color(0xFF2F6BD6)
        "xls", "xlsx", "csv", "ods" -> Icons.Rounded.TableChart to Color(0xFF2E9E5B)
        "ppt", "pptx" -> Icons.Rounded.Slideshow to Color(0xFFE8561A)
        "apk", "apks", "xapk", "apkm" -> Icons.Rounded.Android to Color(0xFF3DAA5C)
        "zip", "rar", "7z", "tar", "gz", "bz2", "xz" -> Icons.Rounded.FolderZip to Color(0xFFE8561A)
        "kt", "java", "xml", "json", "js", "html", "css", "py", "sh", "c", "cpp" -> Icons.Rounded.Code to Color(0xFF475569)
        else -> Icons.Rounded.InsertDriveFile to Color(0xFF64748B)
    }
}

private fun isImage(f: File) = f.extension.lowercase() in setOf("jpg", "jpeg", "png", "gif", "webp", "bmp", "heic")
private fun isArchive(f: File) = f.extension.lowercase() in setOf("zip", "rar", "7z", "tar", "gz", "bz2", "xz", "tgz")

/** A full file explorer for every file on the phone, with a simple Basic mode and an Advanced (MT Manager-style) mode. */
@Composable
fun ExplorerScreen(vm: VaultViewModel) {
    val ctx = LocalContext.current
    val prefs = vm.prefs
    val scope = rememberCoroutineScope()
    var access by remember { mutableStateOf(FileOps.hasAccess(ctx)) }
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(owner) {
        owner.lifecycle.currentStateFlow.collect { if (it == androidx.lifecycle.Lifecycle.State.RESUMED) access = FileOps.hasAccess(ctx) }
    }
    val legacyAsk = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { access = FileOps.hasAccess(ctx) }
    var mode by remember { mutableStateOf(prefs.custom("fx.mode", "basic")) }
    val root = remember { android.os.Environment.getExternalStorageDirectory().path }
    val tabs = remember { mutableStateListOf(prefs.custom("fx.last", root)) }
    var tabIndex by remember { mutableIntStateOf(0) }
    var path by remember { mutableStateOf<String?>(if (mode == "advanced") tabs[0] else null) }   // null = Basic home
    var kind by remember { mutableStateOf<String?>(null) }
    var refresh by remember { mutableIntStateOf(0) }
    var hidden by remember { mutableStateOf(prefs.custom("fx.hidden", "") == "1") }
    var sort by remember { mutableStateOf(prefs.custom("fx.sort", "name")) }
    var grid by remember { mutableStateOf(prefs.custom("fx.grid", "") == "1") }
    var selected by remember { mutableStateOf(setOf<String>()) }
    var clip by remember { mutableStateOf<Pair<List<File>, Boolean>?>(null) }   // files, isCut
    var busy by remember { mutableStateOf<String?>(null) }
    var menu by remember { mutableStateOf(false) }
    var searchQ by remember { mutableStateOf<String?>(null) }
    var ask by remember { mutableStateOf<String?>(null) }   // newfolder · newfile · rename · zip · delete · info
    var archive by remember { mutableStateOf<File?>(null) }
    val bookmarks = prefs.custom("fx.bookmarks", "").split('\n').filter { it.isNotBlank() }

    fun go(p: String?) { path = p; selected = emptySet(); searchQ = null; kind = null; if (p != null) { if (tabs.isEmpty()) tabs.add(p) else tabs[tabIndex.coerceIn(0, tabs.lastIndex)] = p; prefs.saveCustom("fx.last", p) } }
    fun run(label: String, block: suspend () -> Unit) {
        scope.launch { busy = label; try { withContext(Dispatchers.IO) { block() } } catch (e: Exception) { vm.say(e.message ?: "Failed") }; busy = null; selected = emptySet(); refresh++ }
    }
    BackHandler {
        when {
            selected.isNotEmpty() -> selected = emptySet()
            searchQ != null -> searchQ = null
            kind != null -> kind = null
            path != null && path != root && path!!.substringBeforeLast('/').length >= 1 && mode == "advanced" -> go(File(path!!).parent)
            path != null && mode == "basic" -> { if (path == root) go(null) else go(File(path!!).parent) }
            else -> vm.page = null
        }
    }

    archive?.let { a ->
        val fe = FileEntity(id = -1, name = a.name, path = a.path, mime = FileOps.mimeOf(a), size = a.length(), kind = "archive")
        com.blacklabs.linkbin.ui.viewer.ArchiveView(vm, fe) { archive = null; refresh++ }
        return
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            PageHeader("File explorer", if (mode == "basic") "Storage & categories" else "Tabs & file operations", onBack = { vm.page = null }) {
                Row(Modifier.clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh)) {
                    listOf("basic" to "Basic", "advanced" to "Advanced").forEach { (k, l) ->
                        Text(l, Modifier.clip(RoundedCornerShape(20.dp)).background(if (mode == k) MaterialTheme.colorScheme.primary else Color.Transparent)
                            .clickable { mode = k; prefs.saveCustom("fx.mode", k); if (k == "advanced" && path == null) go(tabs.getOrNull(tabIndex) ?: root) }
                            .padding(horizontal = 12.dp, vertical = 6.dp), color = if (mode == k) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface, fontSize = 13.sp)
                    }
                }
            }
            if (!access) {
                Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Rounded.SdStorage, null, Modifier.size(64.dp), tint = MaterialTheme.colorScheme.primary)
                    Text("Allow access to all files", fontWeight = FontWeight.Bold, fontSize = 18.sp, modifier = Modifier.padding(top = 12.dp))
                    Text("LinkBin needs this to show every file and folder on your phone, like any file manager.", textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Button(onClick = {
                        if (android.os.Build.VERSION.SDK_INT >= 30) FileOps.askAllFiles(ctx)
                        else legacyAsk.launch(arrayOf(android.Manifest.permission.READ_EXTERNAL_STORAGE, android.Manifest.permission.WRITE_EXTERNAL_STORAGE))
                    }, modifier = Modifier.padding(top = 16.dp)) { Text("Allow") }
                }
                return@Column
            }
            busy?.let { b -> Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) { LinearProgressIndicator(Modifier.weight(1f)); Text("  $b", fontSize = 12.sp) } }

            // ---------------- Basic home
            if (path == null && kind == null) {
                BasicHome(vm, bookmarks, onOpen = { go(it) }, onKind = { kind = it })
                return@Column
            }
            // ---------------- Basic: one kind of file (images, videos…)
            kind?.let { k ->
                val files by produceState<List<File>?>(null, k, refresh) { value = withContext(Dispatchers.IO) { FileOps.byKind(ctx, k) } }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 8.dp)) {
                    IconButton(onClick = { kind = null }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
                    Text(kindLabel(k) + (files?.let { " · ${it.size}" } ?: ""), fontWeight = FontWeight.Bold, fontSize = 18.sp)
                }
                val list = files
                if (list == null) Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                else FileList(list, selected, grid || k == "image" || k == "video", onTap = { f ->
                    if (selected.isNotEmpty()) selected = if (f.path in selected) selected - f.path else selected + f.path
                    else if (isArchive(f)) archive = f else if (!FileOps.openWith(ctx, f)) vm.say("No app can open this file")
                }, onLong = { f -> selected = selected + f.path }, modifier = Modifier.weight(1f))
                if (selected.isNotEmpty()) ActionBar(ctx, vm, selected, onClear = { selected = emptySet() }, onCopy = { clip = selected.map { File(it) } to false; selected = emptySet(); vm.say("Copied · open a folder and Paste") },
                    onCut = { clip = selected.map { File(it) } to true; selected = emptySet(); vm.say("Cut · open a folder and Paste") }, onDelete = { ask = "delete" }, onMore = { ask = it })
                return@Column
            }

            val dir = File(path!!)
            // tabs (Advanced)
            if (mode == "advanced") LazyRow(contentPadding = PaddingValues(horizontal = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(tabs.size) { i ->
                    val p = tabs[i]
                    Row(
                        Modifier.clip(RoundedCornerShape(14.dp)).background(if (i == tabIndex) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer)
                            .clickable { tabIndex = i; path = tabs[i]; selected = emptySet() }.padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Folder, null, Modifier.size(16.dp), tint = Color(0xFFF2B705))
                        Text(" " + (if (p == root) "Internal" else File(p).name).take(14), fontSize = 13.sp)
                        if (tabs.size > 1) IconButton(onClick = { tabs.removeAt(i); tabIndex = tabIndex.coerceAtMost(tabs.lastIndex); path = tabs[tabIndex] }, modifier = Modifier.size(24.dp)) {
                            Icon(Icons.Rounded.Close, "Close tab", Modifier.size(14.dp))
                        } else Spacer(Modifier.width(8.dp))
                    }
                }
                item {
                    IconButton(onClick = { tabs.add(root); tabIndex = tabs.lastIndex; path = root }) { Icon(Icons.Rounded.Add, "New tab") }
                }
            }
            // path bar
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { if (path == root) { if (mode == "basic") go(null) } else go(dir.parent) }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Up") }
                if (searchQ != null) OutlinedTextField(searchQ ?: "", { searchQ = it }, singleLine = true, placeholder = { Text("Search in ${dir.name.ifBlank { "storage" }}") }, modifier = Modifier.weight(1f))
                else LazyRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                    val rel = dir.path.removePrefix(root).trim('/')
                    val parts = if (rel.isEmpty()) emptyList() else rel.split('/')
                    item { Text("Internal", Modifier.clip(RoundedCornerShape(8.dp)).clickable { go(root) }.padding(6.dp), fontSize = 13.sp, color = MaterialTheme.colorScheme.primary) }
                    items(parts.size) { i ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.ChevronRight, null, Modifier.size(14.dp))
                            Text(parts[i], Modifier.clip(RoundedCornerShape(8.dp)).clickable { go(root + "/" + parts.take(i + 1).joinToString("/")) }.padding(6.dp), fontSize = 13.sp,
                                fontWeight = if (i == parts.lastIndex) FontWeight.Bold else FontWeight.Normal)
                        }
                    }
                }
                IconButton(onClick = { searchQ = if (searchQ == null) "" else null }) { Icon(Icons.Rounded.Search, "Search") }
                Box {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, "More") }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text("New folder") }, leadingIcon = { Icon(Icons.Rounded.CreateNewFolder, null) }, onClick = { menu = false; ask = "newfolder" })
                        DropdownMenuItem(text = { Text("New file") }, leadingIcon = { Icon(Icons.Rounded.NoteAdd, null) }, onClick = { menu = false; ask = "newfile" })
                        DropdownMenuItem(text = { Text(if (grid) "List view" else "Grid view") }, leadingIcon = { Icon(if (grid) Icons.Rounded.ViewList else Icons.Rounded.GridView, null) },
                            onClick = { menu = false; grid = !grid; prefs.saveCustom("fx.grid", if (grid) "1" else "") })
                        listOf("name" to "Sort by name", "size" to "Sort by size", "date" to "Sort by date", "type" to "Sort by type").forEach { (k, l) ->
                            DropdownMenuItem(text = { Text((if (sort == k) "✓ " else "") + l) }, onClick = { menu = false; sort = k; prefs.saveCustom("fx.sort", k) })
                        }
                        if (mode == "advanced") DropdownMenuItem(text = { Text((if (hidden) "✓ " else "") + "Show hidden files") }, onClick = { menu = false; hidden = !hidden; prefs.saveCustom("fx.hidden", if (hidden) "1" else "") })
                        DropdownMenuItem(text = { Text(if (dir.path in bookmarks) "Remove bookmark" else "Bookmark this folder") }, leadingIcon = { Icon(Icons.Rounded.Bookmark, null) }, onClick = {
                            menu = false
                            prefs.saveCustom("fx.bookmarks", (if (dir.path in bookmarks) bookmarks - dir.path else bookmarks + dir.path).joinToString("\n"))
                        })
                        DropdownMenuItem(text = { Text("Add folder to home screen") }, leadingIcon = { Icon(Icons.Rounded.AddToHomeScreen, null) }, onClick = {
                            menu = false; vm.pinAsk = com.blacklabs.linkbin.PinAsk("fx:" + dir.path, dir.name.ifBlank { "Storage" }, 0xFFF2B705)
                        })
                        DropdownMenuItem(text = { Text("Select all") }, onClick = { menu = false; selected = FileOps.list(dir, hidden).map { it.path }.toSet() })
                    }
                }
            }
            val q = searchQ
            val files by produceState<List<File>?>(null, dir.path, refresh, hidden, sort, q) {
                value = withContext(Dispatchers.IO) { if (!q.isNullOrBlank()) FileOps.search(dir, q) else FileOps.sort(FileOps.list(dir, hidden), sort) }
            }
            clip?.let { (list, cut) ->
                Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.inverseSurface, modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)) {
                    Row(Modifier.padding(start = 14.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("${list.size} ${if (cut) "to move" else "to copy"}", Modifier.weight(1f), color = MaterialTheme.colorScheme.inverseOnSurface, fontSize = 13.sp)
                        TextButton(onClick = { clip = null }) { Text("Cancel", color = MaterialTheme.colorScheme.inverseOnSurface) }
                        TextButton(onClick = {
                            val (l, c) = clip!!; clip = null
                            run(if (c) "Moving…" else "Copying…") {
                                var bad = 0
                                l.forEach { f -> if (!(if (c) FileOps.move(f, dir) else FileOps.copy(f, dir))) bad++ }
                                withContext(Dispatchers.Main) { vm.say(if (bad == 0) "Done" else "$bad item(s) could not be ${if (c) "moved" else "copied"}") }
                            }
                        }) { Text("Paste here", color = MaterialTheme.colorScheme.inversePrimary, fontWeight = FontWeight.Bold) }
                    }
                }
            }
            var filter by remember(dir.path, q) { mutableStateOf("All") }
            val list by produceState<List<File>?>(null, files, filter) {
                val source = files
                value = if (source == null || filter == "All") source else withContext(Dispatchers.IO) {
                    val cutoff = System.currentTimeMillis() - 7L * 86_400_000
                    source.filter { file -> when (filter) {
                        "Folders" -> file.isDirectory
                        "Large" -> file.isFile && file.length() >= 100L * 1024 * 1024
                        "This week" -> file.lastModified() >= cutoff
                        "Archives" -> isArchive(file)
                        else -> true
                    } }
                }
            }
            LazyRow(Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("All", "Folders", "This week", "Large", "Archives").forEach { label ->
                    item { FilterChip(filter == label, { filter = label; selected = emptySet() },
                        label = { Text(if (label == "Large") "100 MiB+" else label) }) }
                }
            }
            val visible = list
            if (visible == null) Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            else if (visible.isEmpty()) Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Rounded.FolderOpen, null, Modifier.size(64.dp), tint = MaterialTheme.colorScheme.outline)
                    Text(if (filter != "All") "No matches · Try All" else if (q.isNullOrBlank()) "This folder is empty" else "Nothing found", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            else FileList(visible, selected, grid, onTap = { f ->
                when {
                    selected.isNotEmpty() -> selected = if (f.path in selected) selected - f.path else selected + f.path
                    f.isDirectory -> go(f.path)
                    isArchive(f) -> archive = f
                    f.extension.lowercase() in setOf("apk", "apks", "xapk", "apkm") -> com.blacklabs.linkbin.apps.InstallQueue.addFiles(listOf(f to f.name))
                    else -> if (!FileOps.openWith(ctx, f)) vm.say("No app can open this file")
                }
            }, onLong = { f -> selected = selected + f.path }, modifier = Modifier.weight(1f))
            if (selected.isNotEmpty()) ActionBar(ctx, vm, selected, onClear = { selected = emptySet() },
                onCopy = { clip = selected.map { File(it) } to false; selected = emptySet() }, onCut = { clip = selected.map { File(it) } to true; selected = emptySet() },
                onDelete = { ask = "delete" }, onMore = { ask = it })
        }
    }

    // ---------------- dialogs
    val here = path?.let { File(it) }
    val sel = selected.map { File(it) }
    when (ask) {
        "newfolder", "newfile", "rename", "zip" -> {
            var name by remember(ask) { mutableStateOf(if (ask == "rename") sel.firstOrNull()?.name ?: "" else if (ask == "zip") (sel.firstOrNull()?.nameWithoutExtension ?: "archive") else "") }
            var fmt by remember(ask) { mutableStateOf("zip") }
            AlertDialog(
                onDismissRequest = { ask = null },
                title = { Text(when (ask) { "newfolder" -> "New folder"; "newfile" -> "New file"; "rename" -> "Rename"; else -> "Compress ${sel.size} item(s)" }) },
                text = {
                    Column {
                        OutlinedTextField(name, { name = it }, singleLine = true, label = { Text("Name") })
                        if (ask == "zip") Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 8.dp)) {
                            listOf("zip", "7z", "tar.gz").forEach { f -> FilterChip(selected = fmt == f, onClick = { fmt = f }, label = { Text(f.uppercase()) }) }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        val a = ask; ask = null
                        when (a) {
                            "newfolder" -> run("Creating…") { if (here != null) FileOps.mkdir(here, name) }
                            "newfile" -> run("Creating…") { if (here != null) FileOps.newFile(here, name) }
                            "rename" -> run("Renaming…") { sel.firstOrNull()?.let { FileOps.rename(it, name) } }
                            "zip" -> run("Packing…") {
                                val target = here ?: sel.first().parentFile
                                FileOps.compress(sel, File(target, name + if (fmt == "tar.gz") ".tar.gz" else ".$fmt"), fmt)
                            }
                        }
                    }, enabled = name.isNotBlank()) { Text("OK") }
                },
                dismissButton = { TextButton(onClick = { ask = null }) { Text("Cancel") } }
            )
        }
        "delete" -> AlertDialog(
            onDismissRequest = { ask = null },
            title = { Text("Delete ${sel.size} item(s)?") },
            text = { Text("They are removed from your phone for good, including everything inside folders.") },
            confirmButton = { TextButton(onClick = { ask = null; run("Deleting…") { sel.forEach { FileOps.delete(it) } } }) { Text("Delete", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { ask = null }) { Text("Cancel") } }
        )
        "info" -> {
            val f = sel.firstOrNull()
            val size by produceState(-1L, f) { value = withContext(Dispatchers.IO) { f?.let { FileOps.sizeOf(it) } ?: 0L } }
            val md5 by produceState("", f) { value = withContext(Dispatchers.IO) { if (f != null && f.isFile && f.length() < 300L * 1024 * 1024) FileOps.md5(f) else "" } }
            AlertDialog(
                onDismissRequest = { ask = null },
                title = { Text(f?.name ?: "Details") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (f != null) {
                            Text("Where: ${f.parent}", fontSize = 13.sp)
                            Text("Size: " + if (size < 0) "counting…" else sizeText(size), fontSize = 13.sp)
                            if (f.isDirectory) Text("Items: ${FileOps.countIn(f)}", fontSize = 13.sp)
                            Text("Changed: " + DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(f.lastModified())), fontSize = 13.sp)
                            Text("Can read: ${f.canRead()} · can write: ${f.canWrite()} · hidden: ${f.isHidden}", fontSize = 13.sp)
                            if (md5.isNotBlank()) Text("MD5: $md5", fontSize = 12.sp)
                        }
                    }
                },
                confirmButton = { TextButton(onClick = { ask = null }) { Text("Close") } }
            )
        }
        "unzip" -> { ask = null; val a = sel.firstOrNull(); if (a != null) run("Unpacking…") { val out = File(a.parentFile, a.name.substringBefore('.')); out.mkdirs(); FileOps.extract(a, out) } }
        "tolinkbin" -> { ask = null; vm.importFiles(sel.filter { it.isFile }.map { android.net.Uri.fromFile(it) }, null); selected = emptySet() }
    }
}

private fun kindLabel(k: String) = when (k) { "image" -> "Images"; "video" -> "Videos"; "audio" -> "Music & audio"; "doc" -> "Documents"; "apk" -> "APKs"; "archive" -> "Archives"; else -> k }

@Composable
private fun BasicHome(vm: VaultViewModel, bookmarks: List<String>, onOpen: (String) -> Unit, onKind: (String) -> Unit) {
    val ctx = LocalContext.current
    val look = LocalLook.current
    val vols = remember { FileOps.volumes(ctx) }
    val root = android.os.Environment.getExternalStorageDirectory().path
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val last = vm.prefs.custom("fx.last", root)
        if (last != root && File(last).isDirectory) {
            Surface(onClick = { onOpen(last) }, shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.History, null)
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text("Resume browsing", fontSize = 12.sp)
                        Text(File(last).name, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                    Icon(Icons.Rounded.ChevronRight, null)
                }
            }
        }
        vols.forEach { v ->
            val used = (v.total - v.free).coerceAtLeast(0)
            Surface(shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth().clickable { onOpen(v.path) }) {
                Column(Modifier.background(Brush.linearGradient(listOf(Color(0xFF152344), Color(0xFF174F67), Color(0xFF007769)))).padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(if (v.name.startsWith("Internal")) Icons.Rounded.PhoneAndroid else Icons.Rounded.SdCard, null, tint = Color.White)
                        Text("  " + v.name, color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Text(sizeText(used) + " / " + sizeText(v.total), color = Color.White, fontSize = 12.sp)
                    }
                    LinearProgressIndicator(progress = { if (v.total > 0) used.toFloat() / v.total else 0f }, modifier = Modifier.fillMaxWidth().padding(top = 10.dp).height(8.dp).clip(RoundedCornerShape(4.dp)),
                        color = Color.White, trackColor = Color.White.copy(alpha = 0.3f))
                    Text(if (v.total > 0) "${(100.0 * used / v.total).toInt()}% used" else "Storage",
                        fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Color.White, modifier = Modifier.padding(top = 8.dp))
                    Text("${sizeText(v.free)} free", color = Color.White.copy(alpha = 0.9f), fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
                }
            }
        }
        Text("Categories", fontWeight = FontWeight.Bold)
        val cats = listOf(
            Triple("image", "Images", Icons.Rounded.Image to Color(0xFFF2A60D)), Triple("video", "Videos", Icons.Rounded.VideoFile to Color(0xFFD6336C)),
            Triple("audio", "Audio", Icons.Rounded.AudioFile to Color(0xFF8259DC)), Triple("doc", "Documents", Icons.Rounded.Description to Color(0xFF2F6BD6)),
            Triple("apk", "APKs", Icons.Rounded.Android to Color(0xFF3DAA5C)), Triple("archive", "Archives", Icons.Rounded.FolderZip to Color(0xFFE8561A))
        )
        cats.chunked(if (androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp > 620) 6 else 2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { (k, l, ic) ->
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(20.dp)).background(Brush.linearGradient(listOf(ic.second.copy(alpha = .18f), MaterialTheme.colorScheme.surface))).clickable { onKind(k) }.padding(vertical = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(Modifier.size(44.dp).clip(CircleShape).background(ic.second), contentAlignment = Alignment.Center) { Icon(ic.first, null, tint = Color.White) }
                        Text(l, fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 6.dp))
                    }
                }
            }
        }
        Text("Quick folders", fontWeight = FontWeight.Bold)
        val quick = listOf("Download" to Icons.Rounded.Download, "DCIM" to Icons.Rounded.PhotoCamera, "Pictures" to Icons.Rounded.Image, "Documents" to Icons.Rounded.Description,
            "Music" to Icons.Rounded.MusicNote, "Movies" to Icons.Rounded.Movie, "Android/media/com.whatsapp/WhatsApp/Media" to Icons.Rounded.Chat)
        quick.filter { File(root, it.first).exists() }.forEach { (p, ic) ->
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceContainer).clickable { onOpen("$root/$p") }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(ic, null, tint = look.accent)
                Text("  " + (if (p.contains("whatsapp")) "WhatsApp media" else p), Modifier.weight(1f))
                Text("${FileOps.countIn(File(root, p))} items", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (bookmarks.isNotEmpty()) {
            Text("Bookmarks", fontWeight = FontWeight.Bold)
            bookmarks.forEach { b ->
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceContainer).clickable { onOpen(b) }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Bookmark, null, tint = look.accent)
                    Text("  " + File(b).name, Modifier.weight(1f), maxLines = 1)
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun FileList(list: List<File>, selected: Set<String>, grid: Boolean, onTap: (File) -> Unit, onLong: (File) -> Unit, modifier: Modifier) {
    if (grid) LazyVerticalGrid(GridCells.Adaptive(100.dp), modifier.fillMaxWidth(), contentPadding = PaddingValues(10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(list.size) { i ->
            val f = list[i]
            val sel = f.path in selected
            val (ic, col) = iconFor(f)
            Column(
                Modifier.clip(RoundedCornerShape(16.dp)).background(if (sel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer)
                    .combinedClickable(onClick = { onTap(f) }, onLongClick = { onLong(f) }).padding(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(Modifier.size(76.dp).clip(RoundedCornerShape(12.dp)).background(col.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
                    if (isImage(f) || f.extension.lowercase() in setOf("mp4", "mkv", "mov", "webm")) AsyncImage(f, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    else Icon(ic, null, tint = col, modifier = Modifier.size(36.dp))
                }
                Text(f.name, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp))
            }
        }
    } else LazyColumn(modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)) {
        items(list, key = { it.path }) { f ->
            val sel = f.path in selected
            val (ic, col) = iconFor(f)
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(if (sel) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                    .combinedClickable(onClick = { onTap(f) }, onLongClick = { onLong(f) }).padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(col.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
                    if (isImage(f)) AsyncImage(f, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) else Icon(ic, null, tint = col, modifier = Modifier.size(24.dp))
                }
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(f.name, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = if (f.isDirectory) FontWeight.SemiBold else FontWeight.Normal)
                    Text(
                        (if (f.isDirectory) "${FileOps.countIn(f)} items" else sizeText(f.length())) + " · " + DateFormat.getDateInstance(DateFormat.SHORT).format(Date(f.lastModified())),
                        fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (selected.isNotEmpty()) Icon(if (sel) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked, null, tint = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline)
            }
        }
    }
}

@Composable
private fun ActionBar(ctx: android.content.Context, vm: VaultViewModel, selected: Set<String>, onClear: () -> Unit, onCopy: () -> Unit, onCut: () -> Unit, onDelete: () -> Unit, onMore: (String) -> Unit) {
    var more by remember { mutableStateOf(false) }
    val sel = selected.map { File(it) }
    Surface(tonalElevation = 3.dp, shadowElevation = 8.dp) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            Bar(Icons.Rounded.Close, "${selected.size}") { onClear() }
            Bar(Icons.Rounded.ContentCopy, "Copy") { onCopy() }
            Bar(Icons.Rounded.ContentCut, "Cut") { onCut() }
            Bar(Icons.Rounded.Share, "Share") { FileOps.share(ctx, sel) }
            Bar(Icons.Rounded.Delete, "Delete") { onDelete() }
            Box {
                Bar(Icons.Rounded.MoreVert, "More") { more = true }
                DropdownMenu(expanded = more, onDismissRequest = { more = false }) {
                    if (sel.size == 1) DropdownMenuItem(text = { Text("Rename") }, onClick = { more = false; onMore("rename") })
                    DropdownMenuItem(text = { Text("Compress") }, onClick = { more = false; onMore("zip") })
                    if (sel.size == 1 && isArchive(sel[0])) DropdownMenuItem(text = { Text("Unpack here") }, onClick = { more = false; onMore("unzip") })
                    DropdownMenuItem(text = { Text("Add to LinkBin") }, onClick = { more = false; onMore("tolinkbin") })
                    if (sel.size == 1) DropdownMenuItem(text = { Text("Details") }, onClick = { more = false; onMore("info") })
                    if (sel.size == 1 && sel[0].isFile) DropdownMenuItem(text = { Text("Open with…") }, onClick = { more = false; if (!FileOps.openWith(ctx, sel[0])) vm.say("No app can open this file") })
                }
            }
        }
    }
}

@Composable
private fun Bar(icon: ImageVector, label: String, onClick: () -> Unit) {
    Column(Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, label)
        Text(label, fontSize = 11.sp)
    }
}
