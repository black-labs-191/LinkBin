package com.blacklabs.linkbin.ui.explorer

import com.blacklabs.linkbin.ui.common.ToolPill
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LocalLifecycleOwner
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

private fun isArchive(f: File) = com.blacklabs.linkbin.archive.Archives.supported(f.name)
private fun isInstallable(f: File) = f.isFile && com.blacklabs.linkbin.apps.Installer.isInstallableName(f.name)

/**
 * A full file explorer for every file on the phone: Basic and Advanced modes, an MT Manager-style
 * dual-pane mode (two independent panes, one-tap copy/move across), dense ZArchiver/MT rows and
 * 256 switchable explorer themes (manual, follow app, daily rotate or random on open).
 *
 * Extra persistence, all through the existing generic Prefs custom keys:
 * fx.dual, fx.paneB, fx.theme, fx.themeMode, fx.themeFavs.
 */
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
    var path by remember { mutableStateOf<String?>(if (mode == "advanced") tabs[0] else null) }   // null = Basic home; pane A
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
    var pendingTransfer by remember { mutableStateOf<Triple<List<File>, Boolean, File>?>(null) }
    var iconForFolder by remember { mutableStateOf<File?>(null) }
    var busy by remember { mutableStateOf<String?>(null) }
    var menu by remember { mutableStateOf(false) }
    var bottomMenu by remember { mutableStateOf(false) }
    var addMenu by remember { mutableStateOf(false) }
    var searchQ by remember { mutableStateOf<String?>(null) }
    var ask by remember { mutableStateOf<String?>(null) }   // newfolder · newfile · rename · zip · delete · info
    var archive by remember { mutableStateOf<File?>(null) }
    val bookmarks = prefs.custom("fx.bookmarks", "").split('\n').filter { it.isNotBlank() }

    // ---- explorer theme (256 looks; manual / follow app / daily / random) ----
    var themeMode by remember { mutableStateOf(prefs.custom("fx.themeMode", "manual")) }
    var themeId by remember { mutableStateOf(prefs.custom("fx.theme", "mt-graphite-0")) }
    var randomSeed by remember { mutableIntStateOf((System.nanoTime() % 100_000).toInt()) }
    var showThemes by remember { mutableStateOf(false) }
    val look = LocalLook.current
    val today = System.currentTimeMillis() / 86_400_000L
    val theme = remember(themeMode, themeId, look, randomSeed, today) {
        ExplorerThemes.resolve(themeMode, themeId, look, randomSeed)
    }

    // ---- dual pane: pane A is the classic path/selected above, pane B mirrors it ----
    var dual by remember { mutableStateOf(prefs.custom("fx.dual", "") == "1") }
    var pathB by remember { mutableStateOf(prefs.custom("fx.paneB", root)) }
    var selectedB by remember { mutableStateOf(setOf<String>()) }
    var activeB by remember { mutableStateOf(false) }
    val histA = remember { mutableStateListOf<String>() }
    val fwdA = remember { mutableStateListOf<String>() }
    val histB = remember { mutableStateListOf<String>() }
    val fwdB = remember { mutableStateListOf<String>() }
    fun curPath(): String? = if (activeB) pathB else path
    fun curSel(): Set<String> = if (activeB) selectedB else selected
    fun setSel(v: Set<String>) { if (activeB) selectedB = v else selected = v }
    fun hist() = if (activeB) histB else histA
    fun fwd() = if (activeB) fwdB else fwdA

    /** Applies [p] to the active pane without touching its history stacks. */
    fun applyPath(p: String) {
        if (activeB) { pathB = p; prefs.saveCustom("fx.paneB", p) }
        else {
            path = p
            if (tabs.isEmpty()) tabs.add(p) else tabs[tabIndex.coerceIn(0, tabs.lastIndex)] = p
            prefs.saveCustom("fx.last", p)
        }
        setSel(emptySet()); searchQ = null; kind = null
    }
    fun go(p: String?) {
        if (p == null) { path = null; activeB = false; selected = emptySet(); searchQ = null; kind = null; return }
        val cur = curPath()
        if (cur != null && cur != p) { hist().add(cur); fwd().clear() }
        applyPath(p)
    }
    fun navBack() {
        val h = hist(); if (h.isEmpty()) return
        val target = h.removeAt(h.lastIndex)
        curPath()?.let { fwd().add(it) }
        applyPath(target)
    }
    fun navForward() {
        val f = fwd(); if (f.isEmpty()) return
        val target = f.removeAt(f.lastIndex)
        curPath()?.let { hist().add(it) }
        applyPath(target)
    }
    fun goUp() {
        val cur = curPath() ?: return
        if (cur == root && mode == "basic" && !dual) go(null)
        else File(cur).parent?.let { go(it) }
    }
    fun setDual(on: Boolean) {
        dual = on; prefs.saveCustom("fx.dual", if (on) "1" else "")
        if (on) {
            if (path == null) { path = tabs.getOrNull(tabIndex) ?: root }
            if (!File(pathB).isDirectory) pathB = root
            kind = null
        } else activeB = false
    }
    fun swapPanes() {
        val p = path ?: root
        path = pathB; pathB = p
        val s = selected; selected = selectedB; selectedB = s
        val h = histA.toList(); histA.clear(); histA.addAll(histB); histB.clear(); histB.addAll(h)
        val f = fwdA.toList(); fwdA.clear(); fwdA.addAll(fwdB); fwdB.clear(); fwdB.addAll(f)
        prefs.saveCustom("fx.last", path ?: root); prefs.saveCustom("fx.paneB", pathB)
        if (tabs.isNotEmpty()) tabs[tabIndex.coerceIn(0, tabs.lastIndex)] = path ?: root
        searchQ = null
    }
    fun run(label: String, block: suspend () -> Unit) {
        scope.launch { busy = label; try { withContext(Dispatchers.IO) { block() } } catch (e: Exception) { vm.say(e.message ?: "Failed") }; busy = null; setSel(emptySet()); refresh++ }
    }
    /** Copies/moves [list] into [dir] with progress, asking about name clashes first. */
    fun startTransfer(list: List<File>, cut: Boolean, dir: File, policy: ConflictPolicy?) {
        if (list.isEmpty()) return
        if (cut && isInsideAny(dir, list.filter { it.isDirectory })) { vm.say("A folder cannot be moved into itself"); return }
        if (policy == null) {
            val clashes = FileOps.conflicts(list, dir)
            if (clashes.isNotEmpty()) { pendingTransfer = Triple(list, cut, dir); conflictNames = clashes; return }
        }
        conflictNames = null; pendingTransfer = null
        if (clip?.first == list) clip = null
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
    /** Pastes the clipboard into the active pane's folder. */
    fun paste(policy: ConflictPolicy?) {
        val (list, cut) = clip ?: return
        val dir = curPath()?.let { File(it) } ?: return
        startTransfer(list, cut, dir, policy)
    }
    /** MT Manager one-tap: copy/move the active pane's selection into the other pane. */
    fun crossPane(cut: Boolean) {
        val list = curSel().map { File(it) }
        if (list.isEmpty()) return
        val dir = File(if (activeB) path ?: root else pathB)
        setSel(emptySet())
        startTransfer(list, cut, dir, null)
    }
    /** Tapping a row in pane [inB]: focus that pane, then select / enter / install / open. */
    fun tapFile(f: File, inB: Boolean) {
        activeB = inB
        when {
            curSel().isNotEmpty() -> setSel(if (f.path in curSel()) curSel() - f.path else curSel() + f.path)
            f.isDirectory -> go(f.path)
            isInstallable(f) -> com.blacklabs.linkbin.apps.InstallQueue.addFiles(listOf(f to f.name))
            isArchive(f) -> archive = f
            else -> if (!FileOps.openWith(ctx, f)) vm.say("No app can open this file")
        }
    }
    BackHandler {
        when {
            curSel().isNotEmpty() -> setSel(emptySet())
            searchQ != null -> searchQ = null
            kind != null -> kind = null
            curPath() != null && curPath() != root -> go(File(curPath()!!).parent)
            curPath() == root && mode == "basic" && !dual -> go(null)
            else -> vm.page = null
        }
    }

    archive?.let { a ->
        val fe = FileEntity(id = -1, name = a.name, path = a.path, mime = FileOps.mimeOf(a), size = a.length(), kind = "archive")
        com.blacklabs.linkbin.ui.viewer.ArchiveView(vm, fe) { archive = null; refresh++ }
        return
    }

    val volumes = remember { FileOps.volumes(ctx) }
    fun diskText(forPath: String): String? {
        val v = volumes.filter { forPath == it.path || forPath.startsWith(it.path + "/") }
            .maxByOrNull { it.path.length } ?: volumes.firstOrNull() ?: return null
        if (v.total <= 0) return null
        return "${sizeText(v.total - v.free)}/${sizeText(v.total)}"
    }

    Surface(Modifier.fillMaxSize(), color = theme.bg) {
      Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            PageHeader("File explorer", if (dual) "Dual pane · ${theme.name}" else if (mode == "basic") "Storage & categories" else "Tabs & file operations", onBack = { vm.page = null }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { showThemes = true }, modifier = Modifier.size(38.dp)) { Icon(Icons.Rounded.Palette, "Explorer themes", Modifier.size(21.dp)) }
                    IconButton(onClick = { setDual(!dual) }, modifier = Modifier.size(38.dp)) {
                        Icon(Icons.Rounded.ViewColumn, if (dual) "Single pane" else "Dual pane", Modifier.size(21.dp),
                            tint = if (dual) theme.accent else MaterialTheme.colorScheme.onSurface)
                    }
                    Row(Modifier.clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh)) {
                        listOf("basic" to "Basic", "advanced" to "Advanced").forEach { (k, l) ->
                            Text(l, Modifier.clip(RoundedCornerShape(20.dp)).background(if (mode == k) MaterialTheme.colorScheme.primary else Color.Transparent)
                                .clickable { mode = k; prefs.saveCustom("fx.mode", k); if (k == "advanced" && path == null) go(tabs.getOrNull(tabIndex) ?: root) }
                                .padding(horizontal = 9.dp, vertical = 6.dp), color = if (mode == k) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface, fontSize = 13.sp)
                        }
                    }
                }
            }
            if (!access) {
                Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Rounded.SdStorage, null, Modifier.size(64.dp), tint = theme.accent)
                    Text("Allow access to all files", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = theme.text, modifier = Modifier.padding(top = 12.dp))
                    Text("LinkBin needs this to show every file and folder on your phone, like any file manager.", textAlign = TextAlign.Center, color = theme.subText)
                    Button(onClick = {
                        if (android.os.Build.VERSION.SDK_INT >= 30) FileOps.askAllFiles(ctx)
                        else legacyAsk.launch(arrayOf(android.Manifest.permission.READ_EXTERNAL_STORAGE, android.Manifest.permission.WRITE_EXTERNAL_STORAGE))
                    }, modifier = Modifier.padding(top = 16.dp)) { Text("Allow") }
                }
                return@Column
            }
            busy?.let { b -> Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) { LinearProgressIndicator(Modifier.weight(1f)); Text("  $b", fontSize = 12.sp, color = theme.text) } }

            // ---------------- Basic home
            if (path == null && kind == null) {
                BasicHome(vm, theme, bookmarks, onOpen = { go(it) }, onKind = { kind = it })
                return@Column
            }
            // ---------------- Basic: one kind of file (images, videos…)
            kind?.let { k ->
                val files by produceState<List<File>?>(null, k, refresh) { value = withContext(Dispatchers.IO) { FileOps.byKind(ctx, k) } }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 8.dp)) {
                    IconButton(onClick = { kind = null }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = theme.text) }
                    Text(kindLabel(k) + (files?.let { " · ${it.size}" } ?: ""), fontWeight = FontWeight.Bold, fontSize = 18.sp, color = theme.text)
                }
                val list = files
                if (list == null) Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = theme.accent) }
                else FileList(theme, list, curSel(), if (view == "compact") "compact" else if (view == "grid" || k == "image" || k == "video") "grid" else "list", prefs, showParent = true, onTap = { f -> tapFile(f, false) }, onLong = { f -> activeB = false; setSel(curSel() + f.path) }, modifier = Modifier.weight(1f))
                if (curSel().isNotEmpty()) ActionBar(theme, ctx, vm, curSel(), onClear = { setSel(emptySet()) }, onCopy = { clip = curSel().map { File(it) } to false; setSel(emptySet()); vm.say("Copied · open a folder and Paste") },
                    onCut = { clip = curSel().map { File(it) } to true; setSel(emptySet()); vm.say("Cut · open a folder and Paste") }, onDelete = { ask = "delete" },
                    onSelectAll = { setSel((files ?: emptyList()).map { it.path }.toSet()) }, onMore = { ask = it })
                return@Column
            }

            val dir = File(curPath() ?: root)
            // Shared overflow menu (header ⋮ and bottom-bar More show the same items).
            val menuItems: @Composable () -> Unit = {
                DropdownMenuItem(text = { Text("New folder") }, leadingIcon = { Icon(Icons.Rounded.CreateNewFolder, null) }, onClick = { menu = false; bottomMenu = false; ask = "newfolder" })
                DropdownMenuItem(text = { Text("New file") }, leadingIcon = { Icon(Icons.Rounded.NoteAdd, null) }, onClick = { menu = false; bottomMenu = false; ask = "newfile" })
                DropdownMenuItem(text = { Text("Search here") }, leadingIcon = { Icon(Icons.Rounded.Search, null) },
                    onClick = { menu = false; bottomMenu = false; searchQ = if (searchQ == null) "" else null })
                DropdownMenuItem(text = { Text((if (dual) "✓ " else "") + "Dual pane") }, leadingIcon = { Icon(Icons.Rounded.ViewColumn, null) },
                    onClick = { menu = false; bottomMenu = false; setDual(!dual) })
                if (dual) DropdownMenuItem(text = { Text("Swap panes") }, leadingIcon = { Icon(Icons.Rounded.SwapHoriz, null) },
                    onClick = { menu = false; bottomMenu = false; swapPanes() })
                DropdownMenuItem(text = { Text("Explorer themes…") }, leadingIcon = { Icon(Icons.Rounded.Palette, null) },
                    onClick = { menu = false; bottomMenu = false; showThemes = true })
                ViewModes.forEach { (k, l) ->
                    DropdownMenuItem(text = { Text((if (view == k) "✓ " else "") + "$l view") },
                        onClick = { menu = false; bottomMenu = false; view = k; prefs.saveCustom("fx.view", k) })
                }
                SortModes.forEach { (k, l) ->
                    DropdownMenuItem(text = { Text((if (sort == k) "✓ " else "") + "Sort by ${l.lowercase()}") }, onClick = { menu = false; bottomMenu = false; sort = k; prefs.saveCustom("fx.sort", k) })
                }
                DropdownMenuItem(text = { Text((if (foldersFirst) "✓ " else "") + "Folders first") },
                    onClick = { menu = false; bottomMenu = false; foldersFirst = !foldersFirst; prefs.saveCustom("fx.foldersFirst", if (foldersFirst) "1" else "") })
                DropdownMenuItem(text = { Text((if (hidden) "✓ " else "") + "Show hidden files") }, onClick = { menu = false; bottomMenu = false; hidden = !hidden; prefs.saveCustom("fx.hidden", if (hidden) "1" else "") })
                if (dir.isDirectory) DropdownMenuItem(text = { Text("Folder icon…") }, leadingIcon = { Icon(Icons.Rounded.Folder, null) },
                    onClick = { menu = false; bottomMenu = false; iconForFolder = dir })
                DropdownMenuItem(text = { Text(if (dir.path in bookmarks) "Remove bookmark" else "Bookmark this folder") }, leadingIcon = { Icon(Icons.Rounded.Bookmark, null) }, onClick = {
                    menu = false; bottomMenu = false
                    prefs.saveCustom("fx.bookmarks", (if (dir.path in bookmarks) bookmarks - dir.path else bookmarks + dir.path).joinToString("\n"))
                })
                DropdownMenuItem(text = { Text("Add folder to home screen") }, leadingIcon = { Icon(Icons.Rounded.AddToHomeScreen, null) }, onClick = {
                    menu = false; bottomMenu = false; vm.pinAsk = com.blacklabs.linkbin.PinAsk("fx:" + dir.path, dir.name.ifBlank { "Storage" }, 0xFFF2B705)
                })
                DropdownMenuItem(text = { Text("Select all") }, onClick = {
                    menu = false; bottomMenu = false; setSel(FileOps.list(dir, hidden).map { it.path }.toSet())
                })
            }
            // tabs (Advanced, single pane)
            if (mode == "advanced" && !dual) LazyRow(contentPadding = PaddingValues(horizontal = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(tabs.size) { i ->
                    val p = tabs[i]
                    Row(
                        Modifier.clip(RoundedCornerShape(14.dp)).background(if (i == tabIndex) mix(theme.bg, theme.accent, 0.25f) else theme.surface)
                            .clickable { tabIndex = i; activeB = false; go(tabs[i]) }.padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FxFolderShape(theme, 18.dp)
                        Text(" " + (if (p == root) "Internal" else File(p).name).take(14), fontSize = 13.sp, color = theme.text)
                        if (tabs.size > 1) IconButton(onClick = { tabs.removeAt(i); tabIndex = tabIndex.coerceAtMost(tabs.lastIndex); activeB = false; applyPath(tabs[tabIndex]) }, modifier = Modifier.size(24.dp)) {
                            Icon(Icons.Rounded.Close, "Close tab", Modifier.size(14.dp), tint = theme.subText)
                        } else Spacer(Modifier.width(8.dp))
                    }
                }
                item {
                    IconButton(onClick = { tabs.add(root); tabIndex = tabs.lastIndex; activeB = false; applyPath(root) }) { Icon(Icons.Rounded.Add, "New tab", tint = theme.text) }
                }
            }
            // storage roots: internal, SD/USB volumes and the well-known folders
            val places = remember {
                FileOps.volumes(ctx).map { (if (it.path == root) "Internal" else it.name) to it.path } + FileOps.quickPlaces()
            }
            LazyRow(contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(places) { (label, target) ->
                    ToolPill(selected = dir.path == target, onClick = { go(target) }, label = { Text(label) },
                        leadingIcon = { Icon(if (target == root) Icons.Rounded.SdStorage else Icons.Rounded.Folder, null, Modifier.size(15.dp)) })
                }
            }

            if (dual) {
                // ---------------- Dual pane (MT Manager): two independent panes
                if (searchQ != null) Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(searchQ ?: "", { searchQ = it }, singleLine = true,
                        placeholder = { Text("Search in ${dir.name.ifBlank { "storage" }} and below") },
                        trailingIcon = { IconButton(onClick = { searchQ = null }) { Icon(Icons.Rounded.Close, "Close search") } },
                        modifier = Modifier.weight(1f))
                }
                Row(Modifier.weight(1f).fillMaxWidth()) {
                    PaneView(theme, path ?: root, selected, active = !activeB, dual = true,
                        view = if (view == "compact") "compact" else "list", prefs = prefs,
                        hidden = hidden, sort = sort, foldersFirst = foldersFirst, refresh = refresh,
                        query = if (!activeB) searchQ else null, diskText = diskText(path ?: root),
                        modifier = Modifier.weight(1f),
                        onFocus = { activeB = false },
                        onTap = { f -> tapFile(f, false) },
                        onLong = { f -> activeB = false; setSel(curSel() + f.path) },
                        onUp = { activeB = false; goUp() })
                    Box(Modifier.width(1.5.dp).fillMaxSize().background(theme.subText.copy(alpha = 0.35f)))
                    PaneView(theme, pathB, selectedB, active = activeB, dual = true,
                        view = if (view == "compact") "compact" else "list", prefs = prefs,
                        hidden = hidden, sort = sort, foldersFirst = foldersFirst, refresh = refresh,
                        query = if (activeB) searchQ else null, diskText = diskText(pathB),
                        modifier = Modifier.weight(1f),
                        onFocus = { activeB = true },
                        onTap = { f -> tapFile(f, true) },
                        onLong = { f -> activeB = true; setSel(curSel() + f.path) },
                        onUp = { activeB = true; goUp() })
                }
                if (curSel().isNotEmpty()) CrossPaneBar(theme, count = curSel().size, toRight = !activeB,
                    onCopy = { crossPane(cut = false) }, onMove = { crossPane(cut = true) })
            } else {
                // ---------------- Single pane: MT header + breadcrumb + dense list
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
                Column(Modifier.fillMaxWidth().background(theme.header)) {
                    FxPaneHeader(theme, dir.path,
                        folders = files?.count { it.isDirectory }, files = files?.count { it.isFile },
                        diskText = diskText(dir.path), active = true, dual = false, onFocus = {})
                    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { goUp() }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Up", tint = theme.onHeader) }
                        if (searchQ != null) OutlinedTextField(searchQ ?: "", { searchQ = it }, singleLine = true, placeholder = { Text("Search in ${dir.name.ifBlank { "storage" }} and below") },
                            trailingIcon = { if (!searchQ.isNullOrEmpty()) IconButton(onClick = { searchQ = "" }) { Icon(Icons.Rounded.Close, "Clear search") } },
                            modifier = Modifier.weight(1f))
                        else BreadcrumbBar(
                            dir.path,
                            remember { FileOps.volumes(ctx).map { (if (it.path == root) "Internal" else it.name) to it.path } },
                            Modifier.weight(1f), theme = theme
                        ) { go(it) }
                        IconButton(onClick = { searchQ = if (searchQ == null) "" else null }) { Icon(Icons.Rounded.Search, "Search", tint = theme.onHeader) }
                        Box {
                            IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, "More", tint = theme.onHeader) }
                            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) { menuItems() }
                        }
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
                LazyRow(Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("All", "Folders", "This week", "Large", "Archives").forEach { label ->
                        item { ToolPill(filter == label, { filter = label; setSel(emptySet()) },
                            label = { Text(if (label == "Large") "100 MiB+" else label) }) }
                    }
                }
                val visible = list
                if (!q.isNullOrBlank() && visible != null) Text(
                    "${visible.size} result(s) in ${dir.name.ifBlank { "storage" }} and below",
                    Modifier.padding(horizontal = 16.dp, vertical = 2.dp), fontSize = 12.sp, color = theme.subText
                )
                if (visible == null) Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = theme.accent) }
                else if (visible.isEmpty()) Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Rounded.FolderOpen, null, Modifier.size(64.dp), tint = theme.subText)
                        Text(if (filter != "All") "No matches · Try All" else if (q.isNullOrBlank()) "This folder is empty" else "Nothing found", color = theme.subText)
                    }
                }
                else FileList(theme, visible, curSel(), view, prefs, showParent = !q.isNullOrBlank(),
                    onTap = { f -> tapFile(f, false) }, onLong = { f -> activeB = false; setSel(curSel() + f.path) },
                    onUp = if (q.isNullOrBlank() && dir.parent != null) ({ goUp() }) else null,
                    modifier = Modifier.weight(1f))
            }
            if (curSel().isNotEmpty()) ActionBar(theme, ctx, vm, curSel(), onClear = { setSel(emptySet()) },
                onCopy = { clip = curSel().map { File(it) } to false; setSel(emptySet()) }, onCut = { clip = curSel().map { File(it) } to true; setSel(emptySet()) },
                onDelete = { ask = "delete" },
                onSelectAll = { setSel(FileOps.list(dir, hidden).map { it.path }.toSet()) }, onMore = { ask = it })
            // MT Manager bottom toolbar: back · forward · new · swap/dual · up · more
            FxBottomBar(theme,
                canBack = hist().isNotEmpty(), canForward = fwd().isNotEmpty(), dual = dual,
                onBack = { navBack() }, onForward = { navForward() },
                onAdd = { addMenu = true },
                onSwap = { if (dual) swapPanes() else setDual(true) },
                onUp = { goUp() },
                onMore = { bottomMenu = true },
                moreMenu = {
                    DropdownMenu(expanded = bottomMenu, onDismissRequest = { bottomMenu = false }) { menuItems() }
                },
                addMenu = {
                DropdownMenu(expanded = addMenu, onDismissRequest = { addMenu = false }) {
                    DropdownMenuItem(text = { Text("New folder") }, leadingIcon = { Icon(Icons.Rounded.CreateNewFolder, null) },
                        onClick = { addMenu = false; ask = "newfolder" })
                    DropdownMenuItem(text = { Text("New file") }, leadingIcon = { Icon(Icons.Rounded.NoteAdd, null) },
                        onClick = { addMenu = false; ask = "newfile" })
                    if (!dual) DropdownMenuItem(text = { Text("Open dual pane") }, leadingIcon = { Icon(Icons.Rounded.ViewColumn, null) },
                        onClick = { addMenu = false; setDual(true) })
                    DropdownMenuItem(text = { Text("Explorer themes…") }, leadingIcon = { Icon(Icons.Rounded.Palette, null) },
                        onClick = { addMenu = false; showThemes = true })
                }
                }
            )
        }
        // Floating paste bar: stays while browsing anywhere until pasted or cancelled.
        clip?.let { (list, cut) ->
            FxPasteBar(
                count = list.size, cut = cut,
                destination = curPath()?.let { if (it == root) "Internal" else File(it).name.ifBlank { "Internal" } },
                modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding()
                    .padding(start = 12.dp, end = 12.dp, bottom = 76.dp + (if (curSel().isNotEmpty()) 62.dp else 0.dp) + (if (dual && curSel().isNotEmpty()) 48.dp else 0.dp))
                    .fillMaxWidth(),
                onCancel = { clip = null },
                onPaste = { paste(null) }
            )
        }
      }
    }

    if (showThemes) ExplorerThemeSheet(
        prefs = prefs, current = theme, mode = themeMode,
        onMode = { m ->
            themeMode = m; prefs.saveCustom("fx.themeMode", m)
            if (m == "random") randomSeed = (System.nanoTime() % 100_000).toInt()
        },
        onPick = { t ->
            themeId = t.id; prefs.saveCustom("fx.theme", t.id)
            themeMode = "manual"; prefs.saveCustom("fx.themeMode", "manual")
        },
        onDismiss = { showThemes = false }
    )

    // ---------------- dialogs
    val here = curPath()?.let { File(it) }
    val sel = curSel().map { File(it) }
    conflictNames?.let { names ->
        ConflictDialog(names, pendingTransfer?.second ?: (clip?.second == true),
            onDismiss = { conflictNames = null; pendingTransfer = null }) { policy ->
            val pending = pendingTransfer
            if (pending != null) startTransfer(pending.first, pending.second, pending.third, policy)
            else paste(policy)
        }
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
        "tolinkbin" -> { ask = null; vm.importFiles(sel.filter { it.isFile }.map { android.net.Uri.fromFile(it) }, null); setSel(emptySet()) }
    }
}

private fun kindLabel(k: String) = when (k) { "image" -> "Images"; "video" -> "Videos"; "audio" -> "Music & audio"; "doc" -> "Documents"; "apk" -> "APKs"; "archive" -> "Archives"; else -> k }

/**
 * One dual-pane half: its own MT header (path, counts, disk, active marker) and dense list.
 * Tapping anywhere focuses the pane; the inactive pane is dimmed in its header.
 */
@Composable
private fun PaneView(
    theme: FxTheme, panePath: String, sel: Set<String>, active: Boolean, dual: Boolean,
    view: String, prefs: com.blacklabs.linkbin.data.Prefs, hidden: Boolean, sort: String,
    foldersFirst: Boolean, refresh: Int, query: String?, diskText: String?,
    modifier: Modifier, onFocus: () -> Unit, onTap: (File) -> Unit, onLong: (File) -> Unit, onUp: () -> Unit
) {
    val dir = File(panePath)
    val files by produceState<List<File>?>(null, panePath, refresh, hidden, sort, foldersFirst, query) {
        value = withContext(Dispatchers.IO) {
            if (!query.isNullOrBlank()) FileOps.sort(FileOps.search(dir, query, hidden = hidden), sort, foldersFirst)
            else FileOps.sort(FileOps.list(dir, hidden), sort, foldersFirst)
        }
    }
    Column(
        modifier.background(theme.bg)
            .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) { onFocus() }
    ) {
        FxPaneHeader(theme, panePath,
            folders = files?.count { it.isDirectory }, files = files?.count { it.isFile },
            diskText = diskText, active = active, dual = dual, onFocus = onFocus)
        val visible = files
        if (visible == null) Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = theme.accent, modifier = Modifier.size(28.dp))
        } else if (visible.isEmpty()) Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Rounded.FolderOpen, null, Modifier.size(44.dp), tint = theme.subText)
                Text(if (query.isNullOrBlank()) "Empty" else "Nothing found", color = theme.subText, fontSize = 13.sp)
            }
        } else FileList(theme, visible, sel, view, prefs, showParent = !query.isNullOrBlank(),
            onTap = onTap, onLong = onLong,
            onUp = if (query.isNullOrBlank() && dir.parent != null) onUp else null,
            modifier = Modifier.weight(1f))
    }
}

/** One-tap MT transfer: copy/move the active pane's selection into the other pane. */
@Composable
private fun CrossPaneBar(theme: FxTheme, count: Int, toRight: Boolean, onCopy: () -> Unit, onMove: () -> Unit) {
    Surface(color = mix(theme.bg, theme.accent, if (theme.dark) 0.30f else 0.16f), shadowElevation = 6.dp) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(if (toRight) Icons.Rounded.ArrowForward else Icons.Rounded.ArrowBack, null,
                Modifier.size(18.dp), tint = theme.accent)
            Text("$count selected → other pane", color = theme.text, fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f), maxLines = 1)
            TextButton(onClick = onCopy) {
                Icon(Icons.Rounded.FolderCopy, null, Modifier.size(17.dp), tint = theme.accent)
                Text(" Copy", color = theme.accent, fontWeight = FontWeight.Bold)
            }
            TextButton(onClick = onMove) {
                Icon(Icons.Rounded.DriveFileMove, null, Modifier.size(17.dp), tint = theme.accent)
                Text(" Move", color = theme.accent, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun BasicHome(vm: VaultViewModel, theme: FxTheme, bookmarks: List<String>, onOpen: (String) -> Unit, onKind: (String) -> Unit) {
    val ctx = LocalContext.current
    val vols = remember { FileOps.volumes(ctx) }
    val root = android.os.Environment.getExternalStorageDirectory().path
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val last = vm.prefs.custom("fx.last", root)
        if (last != root && File(last).isDirectory) {
            Surface(onClick = { onOpen(last) }, shape = RoundedCornerShape(18.dp), color = mix(theme.bg, theme.accent, 0.18f)) {
                Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.History, null, tint = theme.text)
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text("Resume browsing", fontSize = 12.sp, color = theme.subText)
                        Text(File(last).name, fontWeight = FontWeight.Bold, maxLines = 1, color = theme.text)
                    }
                    Icon(Icons.Rounded.ChevronRight, null, tint = theme.subText)
                }
            }
        }
        vols.forEach { v ->
            val fraction = if (v.total > 0) (1f - v.free.toFloat() / v.total).coerceIn(0f, 1f) else 0f
            Surface(onClick = { onOpen(v.path) }, shape = RoundedCornerShape(24.dp),
                color = theme.header, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Box(Modifier.size(78.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(progress = { fraction }, Modifier.fillMaxSize(), strokeWidth = 7.dp,
                            color = theme.accent, trackColor = theme.onHeader.copy(alpha = 0.25f))
                        Text("${(fraction*100).toInt()}%", color = theme.onHeader, fontWeight = FontWeight.Bold)
                    }
                    Column(Modifier.weight(1f)) {
                        Text(v.name, color = theme.onHeader.copy(alpha = 0.75f), fontSize = 13.sp)
                        Text("${sizeText(v.free)} free", color = theme.onHeader, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        Text("Disk: ${sizeText(v.total - v.free)}/${sizeText(v.total)}", color = theme.onHeader.copy(alpha = 0.75f), fontSize = 12.sp)
                    }
                    Icon(Icons.Rounded.ChevronRight, "Browse", tint = theme.onHeader)
                }
            }
        }
        Text("Jump to a folder", fontWeight = FontWeight.Bold, color = theme.text)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Download" to "Downloads", "DCIM" to "Camera", "Pictures" to "Pictures",
                "Documents" to "Documents", "Music" to "Music", "Movies" to "Movies",
                "Android/media/com.whatsapp/WhatsApp/Media" to "WhatsApp").filter { File(root, it.first).isDirectory }
                .forEach { (path, label) ->
                    Surface(onClick = { onOpen("$root/$path") }, color = mix(theme.bg, theme.accent, 0.16f), shape = RoundedCornerShape(16.dp)) {
                        Text(label, Modifier.padding(horizontal = 16.dp, vertical = 12.dp), color = theme.text)
                    }
                }
        }
        Text("Browse by type", fontWeight = FontWeight.Bold, color = theme.text)
        val cats = listOf(
            Triple("image", "Images", Icons.Rounded.Image to Color(0xFFF2A60D)), Triple("video", "Videos", Icons.Rounded.VideoFile to Color(0xFFD6336C)),
            Triple("audio", "Audio", Icons.Rounded.AudioFile to Color(0xFF8259DC)), Triple("doc", "Documents", Icons.Rounded.Description to Color(0xFF2F6BD6)),
            Triple("apk", "APKs", Icons.Rounded.Android to Color(0xFF3DAA5C)), Triple("archive", "Archives", Icons.Rounded.FolderZip to Color(0xFFE8561A))
        )
        Surface(shape = RoundedCornerShape(24.dp), color = theme.surface) {
            Column {
                cats.forEach { (key, label, art) ->
                    Row(Modifier.fillMaxWidth().clickable { onKind(key) }.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Box(Modifier.size(40.dp).clip(RoundedCornerShape(14.dp)).background(art.second.copy(alpha=.14f)), contentAlignment = Alignment.Center) {
                            Icon(art.first, null, tint = art.second)
                        }
                        Text(label, Modifier.weight(1f), fontWeight = FontWeight.SemiBold, color = theme.text)
                        Icon(Icons.Rounded.ChevronRight, null, tint = theme.subText)
                    }
                }
            }
        }
        if (bookmarks.isNotEmpty()) {
            Text("Bookmarks", fontWeight = FontWeight.Bold, color = theme.text)
            bookmarks.forEach { b ->
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(theme.surface).clickable { onOpen(b) }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    FxFolderArt(theme, vm.prefs, File(b), 36.dp)
                    Text("  " + File(b).name, Modifier.weight(1f), maxLines = 1, color = theme.text)
                    Icon(Icons.Rounded.Bookmark, null, tint = theme.accent)
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

/**
 * Dense MT/ZArchiver rows (or grid): themed folder/file art, name, then date + size/item-count.
 * Long-press starts multi-select with checkboxes; [onUp] adds the ".." parent row.
 */
@Composable
private fun FileList(
    theme: FxTheme, list: List<File>, selected: Set<String>, view: String, prefs: com.blacklabs.linkbin.data.Prefs,
    showParent: Boolean, onTap: (File) -> Unit, onLong: (File) -> Unit, modifier: Modifier,
    onUp: (() -> Unit)? = null
) {
    if (view == "grid") LazyVerticalGrid(GridCells.Adaptive(100.dp), modifier.fillMaxWidth(), contentPadding = PaddingValues(10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(list.size) { i ->
            val f = list[i]
            val sel = f.path in selected
            Column(
                Modifier.clip(RoundedCornerShape(theme.corner))
                    .background(theme.rowColor(i, sel).let { if (it == Color.Transparent) theme.surface else it })
                    .then(if (theme.rowStyle == FxRowStyle.OUTLINED) Modifier.border(1.dp, theme.subText.copy(alpha = 0.4f), RoundedCornerShape(theme.corner)) else Modifier)
                    .combinedClickable(onClick = { onTap(f) }, onLongClick = { onLong(f) }).padding(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(Modifier.size(76.dp), contentAlignment = Alignment.Center) {
                    if (f.isDirectory) FxFolderArt(theme, prefs, f, 56.dp)
                    else FxFileArt(theme, f, 56.dp)
                    if (selected.isNotEmpty()) Icon(
                        if (sel) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked, null,
                        tint = if (sel) theme.accent else theme.subText,
                        modifier = Modifier.align(Alignment.TopEnd).size(20.dp)
                    )
                }
                Text(f.name, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, color = theme.text, modifier = Modifier.padding(top = 4.dp))
                Text(fxDate(f.lastModified()) + " · " + if (f.isDirectory) "${FileOps.countIn(f)} items" else sizeText(f.length()),
                    fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, color = theme.subText)
                if (showParent) Text(f.parent ?: "", fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center, color = theme.subText)
            }
        }
    } else LazyColumn(modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)) {
        if (onUp != null) item(key = "..parent") {
            val compact = view == "compact"
            val iconSize = if (compact) 30.dp else theme.density.icon
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(theme.corner))
                    .clickable { onUp() }
                    .padding(horizontal = 8.dp, vertical = if (compact) 3.dp else theme.density.rowPad),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FxFolderShape(theme, iconSize, Icons.Rounded.ArrowUpward)
                Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                    Text("..", fontWeight = FontWeight.SemiBold, color = theme.text,
                        fontSize = if (compact) 13.sp else theme.density.nameSp.sp)
                    if (!compact) Text("Parent folder", fontSize = 11.sp, color = theme.subText)
                }
            }
        }
        itemsIndexed(list, key = { _, f -> f.path }) { index, f ->
            val sel = f.path in selected
            val compact = view == "compact"
            val iconSize = if (compact) 30.dp else theme.density.icon
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(theme.corner))
                    .background(theme.rowColor(index, sel))
                    .then(if (theme.rowStyle == FxRowStyle.OUTLINED) Modifier.border(1.dp, theme.subText.copy(alpha = 0.4f), RoundedCornerShape(theme.corner)) else Modifier)
                    .combinedClickable(onClick = { onTap(f) }, onLongClick = { onLong(f) })
                    .padding(horizontal = 8.dp, vertical = if (compact) 3.dp else theme.density.rowPad),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (f.isDirectory) FxFolderArt(theme, prefs, f, iconSize)
                else FxFileArt(theme, f, iconSize)
                Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                    Text(f.name, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        fontWeight = if (f.isDirectory) FontWeight.SemiBold else FontWeight.Normal,
                        fontSize = if (compact) 13.sp else theme.density.nameSp.sp, color = theme.text)
                    if (!compact) Text(
                        fxDate(f.lastModified()) + "   " +
                            (if (f.isDirectory) FileOps.countIn(f).let { if (it == 0) "Empty" else "$it item${if (it == 1) "" else "s"}" } else sizeText(f.length())) +
                            if (showParent) "   " + (f.parent ?: "") else "",
                        fontSize = 11.sp, color = theme.subText, maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
                if (compact) Text(
                    if (f.isDirectory) "${FileOps.countIn(f)}" else sizeText(f.length()),
                    fontSize = 11.sp, color = theme.subText
                )
                if (selected.isNotEmpty()) Icon(if (sel) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked, null,
                    tint = if (sel) theme.accent else theme.subText,
                    modifier = Modifier.padding(start = 8.dp).size(22.dp))
            }
            if (theme.rowStyle == FxRowStyle.FLAT || theme.rowStyle == FxRowStyle.STRIPED)
                Box(Modifier.fillMaxWidth().padding(start = iconSize + 18.dp).height(0.7.dp)
                    .background(theme.subText.copy(alpha = 0.16f)))
            else Spacer(Modifier.height(5.dp))
        }
    }
}

@Composable
private fun ActionBar(theme: FxTheme, ctx: android.content.Context, vm: VaultViewModel, selected: Set<String>, onClear: () -> Unit, onCopy: () -> Unit, onCut: () -> Unit, onDelete: () -> Unit, onSelectAll: () -> Unit, onMore: (String) -> Unit) {
    var more by remember { mutableStateOf(false) }
    val sel = selected.map { File(it) }
    Surface(color = theme.surface, shadowElevation = 8.dp) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            Bar(theme, Icons.Rounded.Close, "${selected.size}") { onClear() }
            Bar(theme, Icons.Rounded.ContentCopy, "Copy") { onCopy() }
            Bar(theme, Icons.Rounded.ContentCut, "Cut") { onCut() }
            Bar(theme, Icons.Rounded.Share, "Share") { FileOps.share(ctx, sel) }
            Bar(theme, Icons.Rounded.Delete, "Delete") { onDelete() }
            Box {
                Bar(theme, Icons.Rounded.MoreVert, "More") { more = true }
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
private fun Bar(theme: FxTheme, icon: ImageVector, label: String, onClick: () -> Unit) {
    Column(Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, label, tint = theme.text)
        Text(label, fontSize = 11.sp, color = theme.subText)
    }
}
