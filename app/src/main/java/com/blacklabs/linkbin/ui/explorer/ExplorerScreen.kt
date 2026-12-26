package com.blacklabs.linkbin.ui.explorer

import com.blacklabs.linkbin.ui.common.ToolPill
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
import androidx.compose.foundation.horizontalScroll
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
import com.blacklabs.linkbin.explorer.ConflictPolicy
import com.blacklabs.linkbin.explorer.FileOps
import com.blacklabs.linkbin.explorer.TransferProgress
import com.blacklabs.linkbin.ui.common.AlertDialog
import com.blacklabs.linkbin.ui.common.IconPickerDialog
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
private fun isArchive(f: File) = com.blacklabs.linkbin.archive.Archives.supported(f.name)
private fun isInstallable(f: File) = f.isFile && com.blacklabs.linkbin.apps.Installer.isInstallableName(f.name)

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
    var view by remember { mutableStateOf(prefs.custom("fx.view", if (prefs.custom("fx.grid", "") == "1") "grid" else "list")) }
    var foldersFirst by remember { mutableStateOf(prefs.custom("fx.foldersFirst", "1") == "1") }
    var selected by remember { mutableStateOf(setOf<String>()) }
    var clip by remember { mutableStateOf<Pair<List<File>, Boolean>?>(null) }   // files, isCut
    var pasteProgress by remember { mutableStateOf<TransferProgress?>(null) }
    var pasting by remember { mutableStateOf(false) }
    var pasteCut by remember { mutableStateOf(false) }
    var conflictNames by remember { mutableStateOf<List<String>?>(null) }
    var iconForFolder by remember { mutableStateOf<File?>(null) }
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
    /** Pastes the clipboard into the open folder, asking about name clashes first when there are any. */
    fun paste(policy: ConflictPolicy?) {
        val (list, cut) = clip ?: return
        val dir = path?.let { File(it) } ?: return
        if (cut && isInsideAny(dir, list.filter { it.isDirectory })) { vm.say("A folder cannot be moved into itself"); return }
        if (policy == null) {
            val clashes = FileOps.conflicts(list, dir)
            if (clashes.isNotEmpty()) { conflictNames = clashes; return }
        }
        conflictNames = null
        clip = null
        pasting = true; pasteCut = cut; pasteProgress = null
        scope.launch {
            val result = try {
                withContext(Dispatchers.IO) {
                    val onProgress: (TransferProgress) -> Unit = { p -> pasteProgress = p }
                    if (cut) FileOps.moveWithProgress(list, dir, policy ?: ConflictPolicy.KEEP_BOTH, onProgress)
                    else FileOps.copyWithProgress(list, dir, policy ?: ConflictPolicy.KEEP_BOTH, onProgress)
                }
            } catch (e: Exception) { vm.say(e.message ?: "Paste failed"); null }
            pasting = false; pasteProgress = null; refresh++
            if (result != null) vm.say(buildString {
                append("${result.done} item(s) ${if (cut) "moved" else "copied"}")
                if (result.skipped > 0) append(" · ${result.skipped} skipped")
                if (result.failed > 0) append(" · ${result.failed} failed")
            })
        }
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
      Box(Modifier.fillMaxSize()) {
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
                else FileList(list, selected, if (view == "compact") "compact" else if (view == "grid" || k == "image" || k == "video") "grid" else "list", prefs, showParent = true, onTap = { f ->
                    if (selected.isNotEmpty()) selected = if (f.path in selected) selected - f.path else selected + f.path
                    else if (isInstallable(f)) com.blacklabs.linkbin.apps.InstallQueue.addFiles(listOf(f to f.name))
                    else if (isArchive(f)) archive = f else if (!FileOps.openWith(ctx, f)) vm.say("No app can open this file")
                }, onLong = { f -> selected = selected + f.path }, modifier = Modifier.weight(1f))
                if (selected.isNotEmpty()) ActionBar(ctx, vm, selected, onClear = { selected = emptySet() }, onCopy = { clip = selected.map { File(it) } to false; selected = emptySet(); vm.say("Copied · open a folder and Paste") },
                    onCut = { clip = selected.map { File(it) } to true; selected = emptySet(); vm.say("Cut · open a folder and Paste") }, onDelete = { ask = "delete" },
                    onSelectAll = { selected = (files ?: emptyList()).map { it.path }.toSet() }, onMore = { ask = it })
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
                if (searchQ != null) OutlinedTextField(searchQ ?: "", { searchQ = it }, singleLine = true, placeholder = { Text("Search in ${dir.name.ifBlank { "storage" }} and below") },
                    trailingIcon = { if (!searchQ.isNullOrEmpty()) IconButton(onClick = { searchQ = "" }) { Icon(Icons.Rounded.Close, "Clear search") } },
                    modifier = Modifier.weight(1f))
                else BreadcrumbBar(
                    dir.path,
                    remember { FileOps.volumes(ctx).map { (if (it.path == root) "Internal" else it.name) to it.path } },
                    Modifier.weight(1f)
                ) { go(it) }
                IconButton(onClick = { searchQ = if (searchQ == null) "" else null }) { Icon(Icons.Rounded.Search, "Search") }
                Box {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, "More") }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text("New folder") }, leadingIcon = { Icon(Icons.Rounded.CreateNewFolder, null) }, onClick = { menu = false; ask = "newfolder" })
                        DropdownMenuItem(text = { Text("New file") }, leadingIcon = { Icon(Icons.Rounded.NoteAdd, null) }, onClick = { menu = false; ask = "newfile" })
                        ViewModes.forEach { (k, l) ->
                            DropdownMenuItem(text = { Text((if (view == k) "✓ " else "") + "$l view") },
                                onClick = { menu = false; view = k; prefs.saveCustom("fx.view", k) })
                        }
                        SortModes.forEach { (k, l) ->
                            DropdownMenuItem(text = { Text((if (sort == k) "✓ " else "") + "Sort by ${l.lowercase()}") }, onClick = { menu = false; sort = k; prefs.saveCustom("fx.sort", k) })
                        }
                        DropdownMenuItem(text = { Text((if (foldersFirst) "✓ " else "") + "Folders first") },
                            onClick = { menu = false; foldersFirst = !foldersFirst; prefs.saveCustom("fx.foldersFirst", if (foldersFirst) "1" else "") })
                        DropdownMenuItem(text = { Text((if (hidden) "✓ " else "") + "Show hidden files") }, onClick = { menu = false; hidden = !hidden; prefs.saveCustom("fx.hidden", if (hidden) "1" else "") })
                        if (dir.isDirectory) DropdownMenuItem(text = { Text("Folder icon…") }, leadingIcon = { Icon(Icons.Rounded.Folder, null) },
                            onClick = { menu = false; iconForFolder = dir })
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
            // storage roots: internal, SD/USB volumes and the well-known folders
            val places = remember {
                FileOps.volumes(ctx).map { (if (it.path == root) "Internal" else it.name) to it.path } + FileOps.quickPlaces()
            }
            LazyRow(contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(places) { (label, target) ->
                    ToolPill(selected = dir.path == target, onClick = { go(target) }, label = { Text(label) },
                        leadingIcon = { Icon(if (target == root) Icons.Rounded.SdStorage else Icons.Rounded.Folder, null, Modifier.size(15.dp)) })
                }
            }
            ViewOptionsRow(view, sort,
                onView = { view = it; prefs.saveCustom("fx.view", it) },
                onSort = { sort = it; prefs.saveCustom("fx.sort", it) }) {
                ToolPill(selected = foldersFirst, onClick = { foldersFirst = !foldersFirst; prefs.saveCustom("fx.foldersFirst", if (foldersFirst) "1" else "") },
                    label = { Text("Folders first") })
                ToolPill(selected = hidden, onClick = { hidden = !hidden; prefs.saveCustom("fx.hidden", if (hidden) "1" else "") },
                    label = { Text("Hidden") })
            }
            val q = searchQ
            val files by produceState<List<File>?>(null, dir.path, refresh, hidden, sort, foldersFirst, q) {
                value = withContext(Dispatchers.IO) {
                    if (!q.isNullOrBlank()) FileOps.sort(FileOps.search(dir, q, hidden = hidden), sort, foldersFirst)
                    else FileOps.sort(FileOps.list(dir, hidden), sort, foldersFirst)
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
                    item { ToolPill(filter == label, { filter = label; selected = emptySet() },
                        label = { Text(if (label == "Large") "100 MiB+" else label) }) }
                }
            }
            val visible = list
            if (!q.isNullOrBlank() && visible != null) Text(
                "${visible.size} result(s) in ${dir.name.ifBlank { "storage" }} and below",
                Modifier.padding(horizontal = 16.dp, vertical = 2.dp), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (visible == null) Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            else if (visible.isEmpty()) Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Rounded.FolderOpen, null, Modifier.size(64.dp), tint = MaterialTheme.colorScheme.outline)
                    Text(if (filter != "All") "No matches · Try All" else if (q.isNullOrBlank()) "This folder is empty" else "Nothing found", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            else FileList(visible, selected, view, prefs, showParent = !q.isNullOrBlank(), onTap = { f ->
                when {
                    selected.isNotEmpty() -> selected = if (f.path in selected) selected - f.path else selected + f.path
                    f.isDirectory -> go(f.path)
                    isInstallable(f) -> com.blacklabs.linkbin.apps.InstallQueue.addFiles(listOf(f to f.name))
                    isArchive(f) -> archive = f
                    else -> if (!FileOps.openWith(ctx, f)) vm.say("No app can open this file")
                }
            }, onLong = { f -> selected = selected + f.path }, modifier = Modifier.weight(1f))
            if (selected.isNotEmpty()) ActionBar(ctx, vm, selected, onClear = { selected = emptySet() },
                onCopy = { clip = selected.map { File(it) } to false; selected = emptySet() }, onCut = { clip = selected.map { File(it) } to true; selected = emptySet() },
                onDelete = { ask = "delete" }, onSelectAll = { selected = (visible ?: emptyList()).map { it.path }.toSet() }, onMore = { ask = it })
        }
        // Floating paste bar: stays while browsing anywhere until pasted or cancelled.
        clip?.let { (list, cut) ->
            FxPasteBar(
                count = list.size, cut = cut,
                destination = path?.let { if (it == root) "Internal" else File(it).name.ifBlank { "Internal" } },
                modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding()
                    .padding(start = 12.dp, end = 12.dp, bottom = if (selected.isNotEmpty()) 84.dp else 14.dp)
                    .fillMaxWidth(),
                onCancel = { clip = null },
                onPaste = { paste(null) }
            )
        }
      }
    }

    // ---------------- dialogs
    val here = path?.let { File(it) }
    val sel = selected.map { File(it) }
    conflictNames?.let { names ->
        ConflictDialog(names, clip?.second == true, onDismiss = { conflictNames = null }) { policy -> paste(policy) }
    }
    if (pasting) TransferProgressDialog(if (pasteCut) "Moving…" else "Copying…", pasteProgress)
    iconForFolder?.let { folder ->
        val chosen = FolderIconStore.get(prefs, folder.path)
        IconPickerDialog(
            current = chosen?.first ?: "", currentColor = chosen?.second ?: 0L,
            initialQuery = folder.name, onDismiss = { iconForFolder = null }
        ) { key, color ->
            FolderIconStore.save(prefs, folder.path, key, color)
            vm.say(if (key.isBlank()) "Default folder icon" else "Folder icon set")
        }
    }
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
                        if (ask == "zip") Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 8.dp).horizontalScroll(rememberScrollState())) {
                            com.blacklabs.linkbin.archive.Archives.makeFormats.forEach { (f, _) ->
                                ToolPill(selected = fmt == f, onClick = { fmt = f },
                                    label = { Text(when (f) { "zip" -> "ZIP"; "7z" -> "7z"; "tar" -> "TAR"; "tar.gz" -> "TAR.GZ"; else -> f.uppercase() }) })
                            }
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
                                FileOps.compress(sel, File(target, name.replace('/', '_').removeSuffix(".$fmt") + ".$fmt"), fmt)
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
            val deepCount by produceState(-1, f) { value = withContext(Dispatchers.IO) { f?.let { FileOps.countRecursive(it) } ?: 0 } }
            val md5 by produceState("", f) { value = withContext(Dispatchers.IO) { if (f != null && f.isFile && f.length() < 300L * 1024 * 1024) FileOps.md5(f) else "" } }
            AlertDialog(
                onDismissRequest = { ask = null },
                title = { Text(f?.name ?: "Properties") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (f != null) {
                            Text("Type: " + if (f.isDirectory) "Folder" else FileOps.mimeOf(f), fontSize = 13.sp)
                            Text("Path: ${f.path}", fontSize = 13.sp)
                            Text("Size: " + if (size < 0) "counting…" else sizeText(size) + if (f.isDirectory) " (everything inside)" else "", fontSize = 13.sp)
                            if (f.isDirectory) Text(
                                "Items: ${FileOps.countIn(f)} here" + if (deepCount >= 0) " · $deepCount in total" else " · counting total…",
                                fontSize = 13.sp
                            )
                            Text("Modified: " + DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(f.lastModified())), fontSize = 13.sp)
                            Text(
                                "Permissions: " + (if (f.canRead()) "read " else "") + (if (f.canWrite()) "write " else "") +
                                    (if (f.canExecute()) "execute" else "") + if (f.isHidden) " · hidden" else "",
                                fontSize = 13.sp
                            )
                            if (md5.isNotBlank()) Text("MD5: $md5", fontSize = 12.sp)
                        }
                    }
                },
                confirmButton = { TextButton(onClick = { ask = null }) { Text("Close") } }
            )
        }
        "unzip", "unzipFolder" -> { ask = null; val a = sel.firstOrNull(); if (a != null) run("Unpacking…") { val base = a.nameWithoutExtension.removeSuffix(".tar").trim('.').ifBlank { "Archive" }
            var out = File(a.parentFile, base)
            var suffix = 1
            while (out.exists()) out = File(a.parentFile, "$base (${suffix++})")
            require(out.mkdir()) { "Cannot create folder" }
            val n = FileOps.extract(a, out)
            withContext(Dispatchers.Main) { vm.say("Unpacked $n file(s) into ${out.name}") } } }
        "unzipHere" -> { ask = null; val a = sel.firstOrNull(); if (a != null) run("Unpacking…") {
            val n = FileOps.extract(a, a.parentFile ?: File(root))
            withContext(Dispatchers.Main) { vm.say("Unpacked $n file(s) here") } } }
        "foldericon" -> { ask = null; iconForFolder = sel.firstOrNull { it.isDirectory } }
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
            val fraction = if (v.total > 0) (1f - v.free.toFloat() / v.total).coerceIn(0f, 1f) else 0f
            Surface(onClick = { onOpen(v.path) }, shape = RoundedCornerShape(24.dp),
                color = Color(0xFF121C36), modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Box(Modifier.size(78.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(progress = { fraction }, Modifier.fillMaxSize(), strokeWidth = 7.dp,
                            color = Color(0xFF69ECD9), trackColor = Color(0xFF36425D))
                        Text("${(fraction*100).toInt()}%", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                    Column(Modifier.weight(1f)) {
                        Text(v.name, color = Color(0xFF90E8E1), fontSize = 13.sp)
                        Text("${sizeText(v.free)} free", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        Text("${sizeText(v.total)} total", color = Color(0xFFBDD0E1), fontSize = 12.sp)
                    }
                    Icon(Icons.Rounded.ChevronRight, "Browse", tint = Color.White)
                }
            }
        }
        Text("Jump to a folder", fontWeight = FontWeight.Bold)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Download" to "Downloads", "DCIM" to "Camera", "Pictures" to "Pictures",
                "Documents" to "Documents", "Music" to "Music", "Movies" to "Movies",
                "Android/media/com.whatsapp/WhatsApp/Media" to "WhatsApp").filter { File(root, it.first).isDirectory }
                .forEach { (path, label) ->
                    Surface(onClick = { onOpen("$root/$path") }, color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(16.dp)) {
                        Text(label, Modifier.padding(horizontal = 16.dp, vertical = 12.dp))
                    }
                }
        }
        Text("Browse by type", fontWeight = FontWeight.Bold)
        val cats = listOf(
            Triple("image", "Images", Icons.Rounded.Image to Color(0xFFF2A60D)), Triple("video", "Videos", Icons.Rounded.VideoFile to Color(0xFFD6336C)),
            Triple("audio", "Audio", Icons.Rounded.AudioFile to Color(0xFF8259DC)), Triple("doc", "Documents", Icons.Rounded.Description to Color(0xFF2F6BD6)),
            Triple("apk", "APKs", Icons.Rounded.Android to Color(0xFF3DAA5C)), Triple("archive", "Archives", Icons.Rounded.FolderZip to Color(0xFFE8561A))
        )
        Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface) {
            Column {
                cats.forEach { (key, label, art) ->
                    Row(Modifier.fillMaxWidth().clickable { onKind(key) }.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Box(Modifier.size(40.dp).clip(RoundedCornerShape(14.dp)).background(art.second.copy(alpha=.14f)), contentAlignment = Alignment.Center) {
                            Icon(art.first, null, tint = art.second)
                        }
                        Text(label, Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                        Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        if (bookmarks.isNotEmpty()) {
            Text("Bookmarks", fontWeight = FontWeight.Bold)
            bookmarks.forEach { b ->
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceContainer).clickable { onOpen(b) }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    FxFolderIcon(vm.prefs, b, 36.dp)
                    Text("  " + File(b).name, Modifier.weight(1f), maxLines = 1)
                    Icon(Icons.Rounded.Bookmark, null, tint = look.accent)
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun FileList(
    list: List<File>, selected: Set<String>, view: String, prefs: com.blacklabs.linkbin.data.Prefs,
    showParent: Boolean, onTap: (File) -> Unit, onLong: (File) -> Unit, modifier: Modifier
) {
    if (view == "grid") LazyVerticalGrid(GridCells.Adaptive(100.dp), modifier.fillMaxWidth(), contentPadding = PaddingValues(10.dp),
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
                    when {
                        isImage(f) || f.extension.lowercase() in setOf("mp4", "mkv", "mov", "webm") ->
                            AsyncImage(f, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        f.isDirectory -> FxFolderIcon(prefs, f.path, 52.dp)
                        else -> Icon(ic, null, tint = col, modifier = Modifier.size(36.dp))
                    }
                    if (selected.isNotEmpty()) Icon(
                        if (sel) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked, null,
                        tint = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                        modifier = Modifier.align(Alignment.TopEnd).size(20.dp)
                    )
                }
                Text(f.name, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp))
                if (showParent) Text(f.parent ?: "", fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    } else LazyColumn(modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)) {
        items(list, key = { it.path }) { f ->
            val sel = f.path in selected
            val (ic, col) = iconFor(f)
            val compact = view == "compact"
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(if (compact) 10.dp else 14.dp))
                    .background(if (sel) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                    .combinedClickable(onClick = { onTap(f) }, onLongClick = { onLong(f) })
                    .padding(horizontal = 8.dp, vertical = if (compact) 3.dp else 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (f.isDirectory) FxFolderIcon(prefs, f.path, if (compact) 30.dp else 44.dp)
                else Box(Modifier.size(if (compact) 30.dp else 44.dp).clip(RoundedCornerShape(12.dp)).background(col.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
                    if (isImage(f)) AsyncImage(f, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    else Icon(ic, null, tint = col, modifier = Modifier.size(if (compact) 18.dp else 24.dp))
                }
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(f.name, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        fontWeight = if (f.isDirectory) FontWeight.SemiBold else FontWeight.Normal,
                        fontSize = if (compact) 13.sp else 15.sp)
                    if (!compact) Text(
                        (if (f.isDirectory) "${FileOps.countIn(f)} items" else sizeText(f.length())) + " · " +
                            DateFormat.getDateInstance(DateFormat.SHORT).format(Date(f.lastModified())) +
                            if (showParent) " · " + (f.parent ?: "") else "",
                        fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
                if (compact) Text(
                    if (f.isDirectory) "${FileOps.countIn(f)}" else sizeText(f.length()),
                    fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (selected.isNotEmpty()) Icon(if (sel) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked, null,
                    tint = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                    modifier = Modifier.padding(start = 8.dp))
            }
        }
    }
}

@Composable
private fun ActionBar(ctx: android.content.Context, vm: VaultViewModel, selected: Set<String>, onClear: () -> Unit, onCopy: () -> Unit, onCut: () -> Unit, onDelete: () -> Unit, onSelectAll: () -> Unit, onMore: (String) -> Unit) {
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
                    DropdownMenuItem(text = { Text("Select all") }, onClick = { more = false; onSelectAll() })
                    if (sel.size == 1) DropdownMenuItem(text = { Text("Rename") }, onClick = { more = false; onMore("rename") })
                    if (sel.size == 1 && sel[0].isDirectory) DropdownMenuItem(text = { Text("Folder icon…") }, onClick = { more = false; onMore("foldericon") })
                    if (sel.isNotEmpty() && sel.all { isInstallable(it) }) {
                        DropdownMenuItem(text = { Text(if (sel.size == 1) "Install" else "Install ${sel.size} apps") }, onClick = {
                            more = false; com.blacklabs.linkbin.apps.InstallQueue.addFiles(sel.map { it to it.name })
                        })
                    }
                    if (sel.size == 1 && isInstallable(sel[0])) {
                        DropdownMenuItem(text = { Text("Install as clone") }, onClick = {
                            more = false; com.blacklabs.linkbin.apps.InstallQueue.addFiles(listOf(sel[0] to sel[0].name), clone = true)
                        })
                        if (com.blacklabs.linkbin.apps.Installer.isBundleName(sel[0].name)) {
                            DropdownMenuItem(text = { Text("Extract bundle") }, onClick = {
                                more = false
                                com.blacklabs.linkbin.apps.Installer.extractFileAsync(ctx, sel[0]) { vm.say(it) }
                            })
                        }
                    }
                    DropdownMenuItem(text = { Text("Compress…") }, onClick = { more = false; onMore("zip") })
                    if (sel.size == 1 && isArchive(sel[0])) {
                        DropdownMenuItem(text = { Text("Extract here") }, onClick = { more = false; onMore("unzipHere") })
                        DropdownMenuItem(text = { Text("Extract to folder") }, onClick = { more = false; onMore("unzipFolder") })
                    }
                    DropdownMenuItem(text = { Text("Add to LinkBin") }, onClick = { more = false; onMore("tolinkbin") })
                    if (sel.size == 1) DropdownMenuItem(text = { Text("Properties") }, onClick = { more = false; onMore("info") })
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
