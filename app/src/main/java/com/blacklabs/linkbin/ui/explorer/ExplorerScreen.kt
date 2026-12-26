package com.blacklabs.linkbin.ui.explorer

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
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
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.TextUnit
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
    var filter by remember { mutableStateOf("All") }
    var sortMenu by remember { mutableStateOf(false) }
    var placesMenu by remember { mutableStateOf(false) }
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
        setSel(emptySet()); searchQ = null; kind = null; filter = "All"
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
    /** Basic/Advanced switch, shared by the top bar (home/kinds) and the slim toolbar (folders). */
    fun setMode(k: String) {
        mode = k; prefs.saveCustom("fx.mode", k)
        if (k == "advanced" && path == null) go(tabs.getOrNull(tabIndex) ?: root)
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
    // One level per Back: selection, search, category, filter, up one folder,
    // basic-mode home; at the explorer root the handler disables itself and the
    // shell pops to the previous page (or the tab) instead of dropping the chain.
    val shellBack = com.blacklabs.linkbin.ui.nav.LocalShellBack.current
    fun explorerBack(): Boolean = when (
        com.blacklabs.linkbin.ui.nav.explorerBackAction(
            selectionActive = curSel().isNotEmpty(), searchOpen = searchQ != null,
            kindOpen = kind != null, filterActive = filter != "All",
            path = curPath(), root = root, basicMode = mode == "basic", dualPane = dual
        )
    ) {
        com.blacklabs.linkbin.ui.nav.ExplorerBackAction.CLEAR_SELECTION -> { setSel(emptySet()); true }
        com.blacklabs.linkbin.ui.nav.ExplorerBackAction.CLOSE_SEARCH -> { searchQ = null; true }
        com.blacklabs.linkbin.ui.nav.ExplorerBackAction.CLEAR_KIND -> { kind = null; true }
        com.blacklabs.linkbin.ui.nav.ExplorerBackAction.CLEAR_FILTER -> { filter = "All"; true }
        com.blacklabs.linkbin.ui.nav.ExplorerBackAction.UP_FOLDER -> { go(File(curPath()!!).parent); true }
        com.blacklabs.linkbin.ui.nav.ExplorerBackAction.TO_BASIC_HOME -> { go(null); true }
        com.blacklabs.linkbin.ui.nav.ExplorerBackAction.DELEGATE -> false
    }
    com.blacklabs.linkbin.InnerBackHandler(
        enabled = curSel().isNotEmpty() || searchQ != null || kind != null || filter != "All" ||
            (curPath() != null && curPath() != root) || (curPath() == root && mode == "basic" && !dual)
    ) { explorerBack() }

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

    // Storage roots + well-known folders, shared by the breadcrumb and the toolbar row.
    val roots = remember { volumes.map { (if (it.path == root) "Internal" else it.name) to it.path } }
    val places = remember { roots + FileOps.quickPlaces() }
    // Folder/file counts for the header subtitle (active pane).
    val headerCounts by produceState<Pair<Int, Int>?>(null, curPath(), refresh, hidden) {
        val here = curPath()
        value = null
        value = if (here == null) null else withContext(Dispatchers.IO) {
            val items = FileOps.list(File(here), hidden)
            items.count { it.isDirectory } to items.count { it.isFile }
        }
    }
    val dir = File(curPath() ?: root)
    // Shared overflow menu (header ⋮ and bottom-bar More show the same items).
    val menuItems: @Composable () -> Unit = {
        DropdownMenuItem(text = { Text("Back") }, leadingIcon = { Icon(Icons.AutoMirrored.Rounded.ArrowBack, null) },
            onClick = { menu = false; bottomMenu = false; navBack() })
        DropdownMenuItem(text = { Text("Forward") }, leadingIcon = { Icon(Icons.AutoMirrored.Rounded.ArrowForward, null) },
            onClick = { menu = false; bottomMenu = false; navForward() })
        DropdownMenuItem(text = { Text("Up one folder") }, leadingIcon = { Icon(Icons.Rounded.ArrowUpward, null) },
            onClick = { menu = false; bottomMenu = false; goUp() })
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

    Surface(Modifier.fillMaxSize(), color = theme.bg) {
      Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            // ONE slim chrome bar. Inside a folder it carries everything the old
            // title row + breadcrumb row + places row did: back, up, the
            // breadcrumb (last crumb = folder title) or search field, places
            // menu, search toggle and overflow. Basic/Advanced and the counts
            // move to the slim toolbar under it; themes stay in the overflow
            // and FAB menus. Without a path (Basic home, kinds, access gate)
            // the same bar shows title + subtitle, themes and the mode toggle.
            Column(Modifier.fillMaxWidth().background(fxChromeBrush(theme))) {
                if (access && curPath() != null && kind == null) {
                    Row(
                        Modifier.fillMaxWidth().padding(start = 2.dp, end = 4.dp, top = 3.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        IconButton(
                            onClick = { if (!explorerBack()) shellBack?.invoke() },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back",
                                Modifier.size(20.dp), tint = theme.onHeader)
                        }
                        FxChromeButton(theme, Icons.Rounded.ArrowUpward, "Up one folder") { goUp() }
                        Box(
                            Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                                .background(theme.onHeader.copy(alpha = 0.12f))
                                .border(1.dp, theme.onHeader.copy(alpha = 0.14f), RoundedCornerShape(12.dp))
                        ) {
                            if (searchQ != null) TextField(
                                value = searchQ ?: "",
                                onValueChange = { searchQ = it },
                                singleLine = true,
                                placeholder = {
                                    Text("Search in ${dir.name.ifBlank { "storage" }} and below",
                                        color = theme.onHeader.copy(alpha = 0.60f), fontSize = 13.sp,
                                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                                },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Search, null, Modifier.size(17.dp),
                                        tint = theme.onHeader.copy(alpha = 0.75f))
                                },
                                trailingIcon = {
                                    if (!searchQ.isNullOrEmpty()) IconButton(onClick = { searchQ = "" }) {
                                        Icon(Icons.Rounded.Close, "Clear search", Modifier.size(17.dp),
                                            tint = theme.onHeader.copy(alpha = 0.75f))
                                    }
                                },
                                textStyle = androidx.compose.ui.text.TextStyle(color = theme.onHeader, fontSize = 13.5.sp),
                                colors = TextFieldDefaults.colors(
                                    focusedContainerColor = Color.Transparent,
                                    unfocusedContainerColor = Color.Transparent,
                                    focusedIndicatorColor = Color.Transparent,
                                    unfocusedIndicatorColor = Color.Transparent,
                                    cursorColor = theme.accent
                                ),
                                // Fixed height scaled by font scale (a bare
                                // heightIn would let M3's 56dp minimum win);
                                // grows at large fonts instead of clipping.
                                modifier = Modifier.fillMaxWidth()
                                    .height((34 * LocalDensity.current.fontScale.coerceIn(1f, 1.6f)).dp)
                            ) else BreadcrumbBar(
                                dir.path, roots,
                                Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 3.dp),
                                theme = theme
                            ) { go(it) }
                        }
                        Box {
                            FxChromeButton(theme, Icons.Rounded.Place, "Places") { placesMenu = true }
                            DropdownMenu(expanded = placesMenu, onDismissRequest = { placesMenu = false }) {
                                places.forEach { (label, target) ->
                                    DropdownMenuItem(
                                        text = { Text(label) },
                                        leadingIcon = {
                                            Icon(
                                                if (target == root) Icons.Rounded.SdStorage else Icons.Rounded.Folder,
                                                null, Modifier.size(18.dp)
                                            )
                                        },
                                        trailingIcon = {
                                            if (dir.path == target) Icon(Icons.Rounded.Check, null, Modifier.size(18.dp))
                                        },
                                        onClick = { placesMenu = false; go(target) }
                                    )
                                }
                            }
                        }
                        FxChromeButton(theme, Icons.Rounded.Search, "Search here",
                            active = searchQ != null) {
                            searchQ = if (searchQ == null) "" else null
                        }
                        Box {
                            IconButton(onClick = { menu = true }, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.Rounded.MoreVert, "More", Modifier.size(20.dp), tint = theme.onHeader)
                            }
                            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) { menuItems() }
                        }
                    }
                } else FxTopBar(
                    theme = theme,
                    title = when {
                        kind != null -> kindLabel(kind!!)
                        curPath() == null -> "File explorer"
                        curPath() == root -> "Internal storage"
                        else -> File(curPath()!!).name.ifBlank { "Storage" }
                    },
                    subtitle = when {
                        kind != null -> "Library · ${theme.name}"
                        curPath() == null ->
                            if (mode == "basic") "Storage, folders & library · ${theme.name}"
                            else "Tabs & file operations · ${theme.name}"
                        else -> buildString {
                            if (dual) append("Dual pane · ")
                            val counts = headerCounts
                            if (counts != null) append("${counts.first} folders · ${counts.second} files")
                            else append(theme.name)
                            diskText(curPath()!!)?.let { append(" · Disk $it") }
                        }
                    },
                    mode = mode,
                    onBack = { if (!explorerBack()) shellBack?.invoke() },
                    onMode = { setMode(it) },
                    onThemes = { showThemes = true }
                )
            }
            if (!access) {
                Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(30.dp))
                        .background(Brush.linearGradient(listOf(theme.header, mix(theme.header, theme.accent, 0.55f), theme.accent)))
                        .padding(horizontal = 24.dp, vertical = 30.dp), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(Modifier.size(84.dp).clip(RoundedCornerShape(26.dp))
                                .background(Color.White.copy(alpha = 0.18f))
                                .border(1.dp, Color.White.copy(alpha = 0.30f), RoundedCornerShape(26.dp)),
                                contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.SdStorage, null, Modifier.size(44.dp), tint = theme.onHeader)
                            }
                            Text("Allow access to all files", fontWeight = FontWeight.ExtraBold, fontSize = 21.sp,
                                color = theme.onHeader, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 16.dp))
                            Text("LinkBin needs this to show every file and folder on your phone, like any file manager.",
                                textAlign = TextAlign.Center, color = theme.onHeader.copy(alpha = 0.85f),
                                fontSize = 13.5.sp, lineHeight = 19.sp, modifier = Modifier.padding(top = 6.dp))
                            Button(onClick = {
                                if (android.os.Build.VERSION.SDK_INT >= 30) FileOps.askAllFiles(ctx)
                                else legacyAsk.launch(arrayOf(android.Manifest.permission.READ_EXTERNAL_STORAGE, android.Manifest.permission.WRITE_EXTERNAL_STORAGE))
                            }, modifier = Modifier.padding(top = 18.dp).fillMaxWidth().height(52.dp),
                                shape = RoundedCornerShape(50)) { Text("Allow access", fontWeight = FontWeight.ExtraBold) }
                        }
                    }
                }
                return@Column
            }
            busy?.let { b -> Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) { LinearProgressIndicator(Modifier.weight(1f)); Text("  $b", fontSize = 12.sp, color = theme.text) } }

            // ---------------- Basic home
            if (path == null && kind == null) {
                BasicHome(vm, theme, bookmarks, onOpen = { go(it) }, onKind = { kind = it },
                    onFile = { f -> tapFile(f, false) }, onDual = { setDual(true) }, onThemes = { showThemes = true })
                return@Column
            }
            // ---------------- Basic: one kind of file (images, videos…)
            kind?.let { k ->
                val files by produceState<List<File>?>(null, k, refresh) { value = withContext(Dispatchers.IO) { FileOps.byKind(ctx, k) } }
                Row(verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(start = 4.dp, end = 12.dp, top = 2.dp, bottom = 2.dp)) {
                    IconButton(onClick = { kind = null }, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", Modifier.size(20.dp), tint = theme.text)
                    }
                    val kindArt = FxKinds.firstOrNull { it.key == k }
                    if (kindArt != null) Box(Modifier.size(32.dp).clip(RoundedCornerShape(11.dp))
                        .background(Brush.linearGradient(listOf(kindArt.color, mix(kindArt.color, Color.Black, 0.30f)))),
                        contentAlignment = Alignment.Center) {
                        Icon(kindArt.icon, null, tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                    Text(
                        (files?.let { "${it.size} files on this phone" } ?: "Counting files…") +
                            "  ·  Long-press to select · tap to open",
                        fontWeight = FontWeight.Bold, fontSize = 12.5.sp, color = theme.text,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(start = 9.dp)
                    )
                }
                val list = files
                if (list == null) Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = theme.accent) }
                else FileList(theme, list, curSel(), if (view == "compact") "compact" else if (view == "grid" || k == "image" || k == "video") "grid" else "list", prefs, showParent = true, onTap = { f -> tapFile(f, false) }, onLong = { f -> activeB = false; setSel(curSel() + f.path) }, modifier = Modifier.weight(1f), fabClearance = false)
                if (curSel().isNotEmpty()) ActionBar(theme, ctx, vm, curSel(), onClear = { setSel(emptySet()) }, onCopy = { clip = curSel().map { File(it) } to false; setSel(emptySet()); vm.say("Copied · open a folder and Paste") },
                    onCut = { clip = curSel().map { File(it) } to true; setSel(emptySet()); vm.say("Cut · open a folder and Paste") }, onDelete = { ask = "delete" },
                    onSelectAll = { setSel((files ?: emptyList()).map { it.path }.toSet()) }, onMore = { ask = it })
                return@Column
            }

            // One slim toolbar row on the list background: Basic/Advanced (moved
            // down from the old title row), folder counts + disk (single pane;
            // dual panes carry counts in their own headers), Advanced tabs,
            // dual/swap, view, sort and filters — one scrollable strip of chips.
            // Places live in the chrome bar's places menu, not a chips row.
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                FxModeToggle(theme, mode, onChrome = false) { setMode(it) }
                if (!dual) {
                    val counts = headerCounts
                    Text(
                        buildString {
                            if (counts != null) append("${counts.first} folders · ${counts.second} files")
                            else append(theme.name)
                            diskText(dir.path)?.let { append(" · Disk $it") }
                        },
                        fontSize = 11.sp, color = theme.subText, maxLines = 1,
                        modifier = Modifier.padding(horizontal = 2.dp)
                    )
                }
                FxChipDivider(theme)
                if (mode == "advanced" && !dual) {
                    tabs.forEachIndexed { i, tabPath ->
                        Row(
                            Modifier.heightIn(min = 30.dp).clip(RoundedCornerShape(50))
                                .background(if (i == tabIndex) theme.accent else theme.surface)
                                .border(1.dp, if (i == tabIndex) theme.accent else theme.subText.copy(alpha = 0.28f), RoundedCornerShape(50))
                                .clickable { tabIndex = i; activeB = false; go(tabs[i]) }
                                .padding(start = 9.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Folder, null, Modifier.size(14.dp),
                                tint = if (i == tabIndex) theme.onAccent else theme.accent)
                            Text(" " + (if (tabPath == root) "Internal" else File(tabPath).name),
                                fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = 110.dp),
                                fontWeight = if (i == tabIndex) FontWeight.ExtraBold else FontWeight.SemiBold,
                                color = if (i == tabIndex) theme.onAccent else theme.text)
                            if (tabs.size > 1) Box(
                                Modifier.size(24.dp).clip(RoundedCornerShape(50)).clickable {
                                    tabs.removeAt(i); tabIndex = tabIndex.coerceAtMost(tabs.lastIndex)
                                    activeB = false; applyPath(tabs[tabIndex])
                                },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Close, "Close tab", Modifier.size(13.dp),
                                    tint = if (i == tabIndex) theme.onAccent else theme.subText)
                            } else Spacer(Modifier.width(6.dp))
                        }
                    }
                    FxChip(theme, false, "Tab", Icons.Rounded.Add) {
                        tabs.add(root); tabIndex = tabs.lastIndex; activeB = false; applyPath(root)
                    }
                    FxChipDivider(theme)
                }
                FxChip(theme, dual, "Dual pane", Icons.Rounded.ViewColumn) { setDual(!dual) }
                if (dual) FxChip(theme, false, "Swap", Icons.Rounded.SwapHoriz) { swapPanes() }
                FxChipDivider(theme)
                ViewModes.forEach { (key, label) ->
                    FxChip(theme, view == key, label, when (key) {
                        "grid" -> Icons.Rounded.GridView
                        "compact" -> Icons.Rounded.ViewCompact
                        else -> Icons.Rounded.ViewList
                    }) { view = key; prefs.saveCustom("fx.view", key) }
                }
                Box {
                    FxChip(theme, false, "Sort: " + (SortModes.firstOrNull { it.first == sort }?.second ?: "Name"),
                        Icons.Rounded.SwapVert) { sortMenu = true }
                    DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                        SortModes.forEach { (key, label) ->
                            DropdownMenuItem(
                                text = { Text(label) },
                                leadingIcon = { if (sort == key) Icon(Icons.Rounded.Check, null, Modifier.size(18.dp)) },
                                onClick = { sortMenu = false; sort = key; prefs.saveCustom("fx.sort", key) }
                            )
                        }
                    }
                }
                FxChip(theme, foldersFirst, "Folders first") {
                    foldersFirst = !foldersFirst
                    prefs.saveCustom("fx.foldersFirst", if (foldersFirst) "1" else "")
                }
                FxChip(theme, hidden, "Hidden") {
                    hidden = !hidden; prefs.saveCustom("fx.hidden", if (hidden) "1" else "")
                }
                if (!dual) {
                    FxChipDivider(theme)
                    listOf("All", "Folders", "This week", "Large", "Archives").forEach { label ->
                        FxChip(theme, filter == label, if (label == "Large") "100 MiB+" else label) {
                            filter = label; setSel(emptySet())
                        }
                    }
                }
            }

            if (dual) {
                // ---------------- Dual pane: two independent panes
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
                // ---------------- Single pane: dense list under the merged header + toolbar
                val q = searchQ
                val files by produceState<List<File>?>(null, dir.path, refresh, hidden, sort, foldersFirst, q) {
                    value = withContext(Dispatchers.IO) {
                        if (!q.isNullOrBlank()) FileOps.sort(FileOps.search(dir, q, hidden = hidden), sort, foldersFirst)
                        else FileOps.sort(FileOps.list(dir, hidden), sort, foldersFirst)
                    }
                }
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
        }
        // New-action FAB (no bottom bar; Up/Places/Search/More live in the
        // chrome bar, Back/Forward/Up/New/Dual also in the overflow). Lists
        // carry 88dp of bottom content padding so it never covers last rows.
        if (access && curPath() != null && kind == null) Box(
            Modifier.align(Alignment.BottomEnd).navigationBarsPadding()
                .padding(end = 16.dp, bottom = 16.dp + (if (curSel().isNotEmpty()) 62.dp else 0.dp))
        ) {
            Box(
                Modifier.size(52.dp).shadow(10.dp, RoundedCornerShape(16.dp), clip = false)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Brush.linearGradient(listOf(theme.accent, mix(theme.accent, theme.header, 0.35f))))
                    .clickable { addMenu = true },
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Rounded.Add, "New", Modifier.size(26.dp), tint = theme.onAccent) }
            DropdownMenu(expanded = addMenu, onDismissRequest = { addMenu = false }) {
                DropdownMenuItem(text = { Text("New folder") }, leadingIcon = { Icon(Icons.Rounded.CreateNewFolder, null) },
                    onClick = { addMenu = false; ask = "newfolder" })
                DropdownMenuItem(text = { Text("New file") }, leadingIcon = { Icon(Icons.Rounded.NoteAdd, null) },
                    onClick = { addMenu = false; ask = "newfile" })
                DropdownMenuItem(text = { Text(if (dual) "Swap panes" else "Open dual pane") },
                    leadingIcon = { Icon(Icons.Rounded.ViewColumn, null) },
                    onClick = { addMenu = false; if (dual) swapPanes() else setDual(true) })
                DropdownMenuItem(text = { Text("Explorer themes…") }, leadingIcon = { Icon(Icons.Rounded.Palette, null) },
                    onClick = { addMenu = false; showThemes = true })
            }
        }
        // Floating paste bar: stays while browsing anywhere until pasted or cancelled.
        clip?.let { (list, cut) ->
            FxPasteBar(
                count = list.size, cut = cut,
                destination = curPath()?.let { if (it == root) "Internal" else File(it).name.ifBlank { "Internal" } },
                modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding()
                    .padding(start = 12.dp, end = 12.dp, bottom = 80.dp + (if (curSel().isNotEmpty()) 62.dp else 0.dp) + (if (dual && curSel().isNotEmpty()) 48.dp else 0.dp))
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
                                FxChip(theme, fmt == f,
                                    when (f) { "zip" -> "ZIP"; "7z" -> "7z"; "tar" -> "TAR"; "tar.gz" -> "TAR.GZ"; else -> f.uppercase() }) { fmt = f }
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
            modifier = Modifier.weight(1f), dense = dual)
    }
}

/** One-tap MT transfer: copy/move the active pane's selection into the other pane. */
@Composable
private fun CrossPaneBar(theme: FxTheme, count: Int, toRight: Boolean, onCopy: () -> Unit, onMove: () -> Unit) {
    Surface(color = mix(theme.bg, theme.accent, if (theme.dark) 0.34f else 0.18f), shadowElevation = 8.dp) {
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

// ---------------------------------------------------------------------------------------------
// Basic home: premium storage dashboard. Hero storage card (animated ring + category
// breakdown), dual-pane / themes entry cards, quick-access folder tiles, browse-by-type
// grid with live counts + sizes, recent files and bookmarked folders. Every colour comes
// from the active FxTheme, so all 256 explorer themes restyle this screen too.
// ---------------------------------------------------------------------------------------------

private data class FxKindStat(val count: Int, val bytes: Long)
private data class FxHomeData(val stats: Map<String, FxKindStat>, val recents: List<File>, val loaded: Boolean)
private data class FxQuick(val label: String, val path: String, val icon: ImageVector, val color: Color)
private data class FxKind(val key: String, val label: String, val icon: ImageVector, val color: Color)

private val FxKinds = listOf(
    FxKind("image", "Images", Icons.Rounded.Image, Color(0xFFF2A60D)),
    FxKind("video", "Videos", Icons.Rounded.VideoFile, Color(0xFFD6336C)),
    FxKind("audio", "Audio", Icons.Rounded.AudioFile, Color(0xFF8259DC)),
    FxKind("doc", "Documents", Icons.Rounded.Description, Color(0xFF2F6BD6)),
    FxKind("apk", "APKs", Icons.Rounded.Android, Color(0xFF3DAA5C)),
    FxKind("archive", "Archives", Icons.Rounded.FolderZip, Color(0xFFE8561A))
)

@Composable
private fun FxHomeSection(theme: FxTheme, eyebrow: String, title: String, action: String? = null, onAction: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
        Column(Modifier.weight(1f)) {
            Text(eyebrow.uppercase(), fontSize = 10.sp, fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.6.sp, color = theme.accent)
            Text(title, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = theme.text)
        }
        if (action != null && onAction != null) {
            Row(
                Modifier.clip(RoundedCornerShape(50))
                    .background(mix(theme.bg, theme.accent, if (theme.dark) 0.28f else 0.14f))
                    .clickable { onAction() }.padding(horizontal = 11.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(action, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = theme.text)
                Icon(Icons.Rounded.ChevronRight, null, Modifier.size(15.dp), tint = theme.accent)
            }
        }
    }
}

/** Animated storage ring with a gradient sweep and a soft track. */
@Composable
private fun FxStorageRing(theme: FxTheme, fraction: Float, modifier: Modifier = Modifier) {
    val animated by animateFloatAsState(fraction.coerceIn(0f, 1f), tween(900), label = "storageRing")
    val onHero = theme.onHeader
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = size.minDimension * 0.115f
            val inset = stroke / 2 + 2f
            val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
            drawArc(onHero.copy(alpha = 0.20f), -90f, 360f, false,
                topLeft = Offset(inset, inset), size = arcSize,
                style = Stroke(stroke, cap = StrokeCap.Round))
            if (animated > 0.004f) drawArc(
                brush = Brush.sweepGradient(listOf(theme.accent, Color(0xFFFFC857), theme.accent)),
                startAngle = -90f, sweepAngle = 360f * animated, useCenter = false,
                topLeft = Offset(inset, inset), size = arcSize,
                style = Stroke(stroke, cap = StrokeCap.Round))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("${(fraction * 100).toInt()}%", fontSize = 30.sp, fontWeight = FontWeight.ExtraBold, color = onHero)
            Text("used", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = onHero.copy(alpha = 0.72f))
        }
    }
}

@Composable
private fun BasicHome(
    vm: VaultViewModel, theme: FxTheme, bookmarks: List<String>,
    onOpen: (String) -> Unit, onKind: (String) -> Unit,
    onFile: (File) -> Unit, onDual: () -> Unit, onThemes: () -> Unit
) {
    val ctx = LocalContext.current
    val vols = remember { FileOps.volumes(ctx) }
    val root = android.os.Environment.getExternalStorageDirectory().path
    val mainVol = vols.firstOrNull()
    val used = if (mainVol != null) (mainVol.total - mainVol.free).coerceAtLeast(0L) else 0L
    val fraction = if (mainVol != null && mainVol.total > 0) used.toFloat() / mainVol.total else 0f

    // Live per-kind counts/sizes + recent files from Android's media index (off the UI thread).
    val home by produceState(FxHomeData(emptyMap(), emptyList(), false)) {
        value = withContext(Dispatchers.IO) {
            val stats = LinkedHashMap<String, FxKindStat>()
            val recentPool = ArrayList<File>()
            FxKinds.forEach { kind ->
                val files = FileOps.byKind(ctx, kind.key)
                stats[kind.key] = FxKindStat(files.size, files.sumOf { it.length() })
                if (kind.key in setOf("image", "video", "audio", "doc")) recentPool.addAll(files.take(40))
            }
            val recents = recentPool.distinctBy { it.path }
                .sortedByDescending { it.lastModified() }.take(10)
            FxHomeData(stats, recents, true)
        }
    }

    val quick = remember(root) {
        listOf(
            FxQuick("Downloads", "$root/Download", Icons.Rounded.Download, Color(0xFF2F6BD6)),
            FxQuick("Camera", "$root/DCIM", Icons.Rounded.CameraAlt, Color(0xFFD6336C)),
            FxQuick("Pictures", "$root/Pictures", Icons.Rounded.Image, Color(0xFFF2A60D)),
            FxQuick("Documents", "$root/Documents", Icons.Rounded.Description, Color(0xFF0B7A75)),
            FxQuick("Music", "$root/Music", Icons.Rounded.MusicNote, Color(0xFF8259DC)),
            FxQuick("Movies", "$root/Movies", Icons.Rounded.Movie, Color(0xFFE5484D)),
            FxQuick("WhatsApp", "$root/Android/media/com.whatsapp/WhatsApp/Media", Icons.Rounded.Forum, Color(0xFF25A35A)),
            FxQuick("Internal", root, Icons.Rounded.SdStorage, Color(0xFF475569))
        ).filter { File(it.path).isDirectory }
    }
    val quickCounts by produceState<Map<String, Int>>(emptyMap(), quick) {
        value = withContext(Dispatchers.IO) { quick.associate { it.path to FileOps.countIn(File(it.path)) } }
    }

    // Category breakdown of the used space; whatever the index cannot see is "Other & system".
    val segments = remember(home, used) {
        val known = FxKinds.map { kind ->
            Triple(kind.label, kind.color, home.stats[kind.key]?.bytes ?: 0L)
        }.filter { it.third > 0L }
        val other = (used - known.sumOf { it.third }).coerceAtLeast(0L)
        if (other > 0L) known + Triple("Other & system", Color(0xFF94A3B8), other) else known
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // ---------- Hero storage card ----------
        if (mainVol != null) {
            val onHero = theme.onHeader
            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(30.dp))
                    .background(Brush.linearGradient(listOf(theme.header, mix(theme.header, theme.accent, 0.55f), theme.accent)))
                    .clickable { onOpen(mainVol.path) }
            ) {
                Canvas(Modifier.matchParentSize()) {
                    drawCircle(Color.White.copy(alpha = 0.10f), radius = size.width * 0.34f,
                        center = Offset(size.width * 1.02f, -size.height * 0.18f))
                    drawCircle(Color.White.copy(alpha = 0.07f), radius = size.width * 0.22f,
                        center = Offset(size.width * 0.94f, size.height * 1.08f))
                    drawCircle(Color(0xFFFFC857).copy(alpha = 0.20f), radius = 5f,
                        center = Offset(size.width * 0.82f, size.height * 0.20f))
                    drawCircle(Color.White.copy(alpha = 0.35f), radius = 3.5f,
                        center = Offset(size.width * 0.90f, size.height * 0.38f))
                }
                Column(Modifier.padding(20.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(40.dp).clip(RoundedCornerShape(13.dp))
                                .background(Color.White.copy(alpha = 0.18f))
                                .border(1.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(13.dp)),
                            contentAlignment = Alignment.Center
                        ) { Icon(Icons.Rounded.SdStorage, null, Modifier.size(22.dp), tint = onHero) }
                        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                            Text(mainVol.name.uppercase(), fontSize = 10.sp, fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.6.sp, color = onHero.copy(alpha = 0.72f))
                            Text("${sizeText(mainVol.free)} free", fontSize = 21.sp,
                                fontWeight = FontWeight.ExtraBold, color = onHero, maxLines = 1)
                        }
                        Icon(Icons.Rounded.ChevronRight, "Browse storage", tint = onHero.copy(alpha = 0.85f))
                    }
                    Spacer(Modifier.height(16.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        FxStorageRing(theme, fraction, Modifier.size(118.dp))
                        Spacer(Modifier.width(18.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                            listOf(
                                "Used" to sizeText(used),
                                "Total" to sizeText(mainVol.total),
                                "Free" to sizeText(mainVol.free)
                            ).forEach { (label, value) ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(label, fontSize = 12.sp, color = onHero.copy(alpha = 0.72f),
                                        modifier = Modifier.weight(1f))
                                    Text(value, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = onHero)
                                }
                            }
                            if (fraction >= 0.90f) Row(
                                Modifier.clip(RoundedCornerShape(50))
                                    .background(Color(0xFFFFC857).copy(alpha = 0.22f))
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.WarningAmber, null, Modifier.size(14.dp), tint = Color(0xFFFFC857))
                                Text("  Almost full", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = onHero)
                            }
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    // Breakdown bar
                    Row(
                        Modifier.fillMaxWidth().height(11.dp).clip(RoundedCornerShape(50))
                            .background(Color.White.copy(alpha = 0.20f))
                    ) {
                        if (segments.isEmpty() || used <= 0L) {
                            Box(Modifier.fillMaxHeight().fillMaxWidth(fraction.coerceIn(0.02f, 1f))
                                .background(theme.accent))
                        } else segments.forEach { (_, color, bytes) ->
                            val w = (bytes.toFloat() / used).coerceAtLeast(0.012f)
                            Box(Modifier.fillMaxHeight().weight(w).background(color))
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    if (!home.loaded) Text("Counting your files…", fontSize = 12.sp, color = onHero.copy(alpha = 0.75f))
                    else segments.chunked(3).forEach { row ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                            row.forEach { (label, color, bytes) ->
                                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.size(8.dp).clip(RoundedCornerShape(3.dp)).background(color))
                                    Text(" $label ${sizeText(bytes)}", fontSize = 10.5.sp,
                                        color = onHero.copy(alpha = 0.88f), maxLines = 1,
                                        overflow = TextOverflow.Ellipsis)
                                }
                            }
                            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            Modifier.weight(1f).clip(RoundedCornerShape(50)).background(Color.White)
                                .clickable { onOpen(mainVol.path) }
                                .padding(vertical = 12.dp),
                            horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.FolderOpen, null, Modifier.size(18.dp), tint = theme.header)
                            Text("  Browse storage", fontWeight = FontWeight.ExtraBold, fontSize = 13.5.sp, color = theme.header)
                        }
                        Row(
                            Modifier.weight(1f).clip(RoundedCornerShape(50))
                                .background(Color.White.copy(alpha = 0.18f))
                                .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(50))
                                .clickable { onDual() }
                                .padding(vertical = 12.dp),
                            horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.ViewColumn, null, Modifier.size(18.dp), tint = onHero)
                            Text("  Dual pane", fontWeight = FontWeight.ExtraBold, fontSize = 13.5.sp, color = onHero)
                        }
                    }
                }
            }
        }

        // Extra volumes (SD card / USB) as compact premium rows.
        vols.drop(1).forEach { v ->
            val f = if (v.total > 0) ((v.total - v.free).toFloat() / v.total).coerceIn(0f, 1f) else 0f
            Surface(onClick = { onOpen(v.path) }, shape = RoundedCornerShape(22.dp), color = theme.surface,
                shadowElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(46.dp).clip(RoundedCornerShape(15.dp))
                        .background(Brush.linearGradient(listOf(Color(0xFF0B7A75), Color(0xFF0B4F8A)))),
                        contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.SdCard, null, tint = Color.White, modifier = Modifier.size(24.dp))
                    }
                    Column(Modifier.weight(1f).padding(horizontal = 13.dp)) {
                        Text(v.name, fontWeight = FontWeight.Bold, color = theme.text)
                        Text("${sizeText(v.free)} free of ${sizeText(v.total)}", fontSize = 12.sp, color = theme.subText)
                        Spacer(Modifier.height(6.dp))
                        Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50))
                            .background(theme.subText.copy(alpha = 0.20f))) {
                            Box(Modifier.fillMaxHeight().fillMaxWidth(f.coerceAtLeast(0.02f))
                                .clip(RoundedCornerShape(50)).background(theme.accent))
                        }
                    }
                    Text("${(f * 100).toInt()}%", fontWeight = FontWeight.ExtraBold, color = theme.accent)
                    Icon(Icons.Rounded.ChevronRight, null, tint = theme.subText)
                }
            }
        }

        // ---------- Resume + power entries ----------
        val last = vm.prefs.custom("fx.last", root)
        if (last != root && File(last).isDirectory) {
            Surface(onClick = { onOpen(last) }, shape = RoundedCornerShape(22.dp),
                color = mix(theme.bg, theme.accent, if (theme.dark) 0.30f else 0.15f),
                modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(theme.accent),
                        contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.History, null, tint = theme.onAccent, modifier = Modifier.size(23.dp))
                    }
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text("RESUME BROWSING", fontSize = 10.sp, fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.4.sp, color = theme.subText)
                        Text(File(last).name.ifBlank { "Storage" }, fontWeight = FontWeight.ExtraBold,
                            fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = theme.text)
                        Text(last, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = theme.subText)
                    }
                    Icon(Icons.Rounded.ArrowForward, null, tint = theme.accent)
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Surface(onClick = onDual, shape = RoundedCornerShape(22.dp), color = theme.surface,
                shadowElevation = 2.dp, modifier = Modifier.weight(1f)) {
                Column(Modifier.padding(16.dp)) {
                    Box(Modifier.size(44.dp).clip(RoundedCornerShape(14.dp))
                        .background(Brush.linearGradient(listOf(theme.accent, mix(theme.accent, theme.header, 0.45f)))),
                        contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.ViewColumn, null, tint = theme.onAccent, modifier = Modifier.size(24.dp))
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("Dual pane", fontWeight = FontWeight.ExtraBold, fontSize = 15.5.sp, color = theme.text)
                    Text("Two folders side by side · one-tap copy & move", fontSize = 11.5.sp,
                        lineHeight = 15.sp, color = theme.subText)
                }
            }
            Surface(onClick = onThemes, shape = RoundedCornerShape(22.dp), color = theme.surface,
                shadowElevation = 2.dp, modifier = Modifier.weight(1f)) {
                Column(Modifier.padding(16.dp)) {
                    Box(Modifier.size(44.dp).clip(RoundedCornerShape(14.dp))
                        .background(Brush.linearGradient(listOf(Color(0xFFD6336C), Color(0xFF8259DC)))),
                        contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Palette, null, tint = Color.White, modifier = Modifier.size(24.dp))
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("Explorer themes", fontWeight = FontWeight.ExtraBold, fontSize = 15.5.sp, color = theme.text)
                    Text("256 looks · now: ${theme.name}", fontSize = 11.5.sp, lineHeight = 15.sp,
                        color = theme.subText, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        // ---------- Quick access ----------
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            FxHomeSection(theme, "Quick access", "Jump to a folder", "Internal", { onOpen(root) })
            quick.chunked(4).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { place ->
                        Surface(onClick = { onOpen(place.path) }, shape = RoundedCornerShape(20.dp),
                            color = theme.surface, shadowElevation = 1.dp, modifier = Modifier.weight(1f)) {
                            Column(Modifier.padding(vertical = 14.dp, horizontal = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(Modifier.size(48.dp).clip(RoundedCornerShape(16.dp))
                                    .background(Brush.linearGradient(listOf(place.color, mix(place.color, Color.Black, 0.28f)))),
                                    contentAlignment = Alignment.Center) {
                                    Icon(place.icon, null, tint = Color.White, modifier = Modifier.size(25.dp))
                                }
                                Spacer(Modifier.height(8.dp))
                                Text(place.label, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                                    color = theme.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(quickCounts[place.path]?.let { "$it items" } ?: "…",
                                    fontSize = 10.5.sp, color = theme.subText, maxLines = 1)
                            }
                        }
                    }
                    repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }

        // ---------- Browse by type ----------
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            FxHomeSection(theme, "Library", "Browse by type")
            FxKinds.chunked(2).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { kind ->
                        val stat = home.stats[kind.key]
                        Surface(onClick = { onKind(kind.key) }, shape = RoundedCornerShape(22.dp),
                            color = theme.surface, shadowElevation = 1.dp, modifier = Modifier.weight(1f)) {
                            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(50.dp).clip(RoundedCornerShape(16.dp))
                                    .background(Brush.linearGradient(listOf(kind.color, mix(kind.color, Color.Black, 0.30f)))),
                                    contentAlignment = Alignment.Center) {
                                    Icon(kind.icon, null, tint = Color.White, modifier = Modifier.size(26.dp))
                                }
                                Column(Modifier.weight(1f).padding(start = 11.dp)) {
                                    Text(kind.label, fontWeight = FontWeight.ExtraBold, fontSize = 14.5.sp,
                                        color = theme.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        when {
                                            !home.loaded -> "Counting…"
                                            stat == null -> "—"
                                            else -> "${if (stat.count >= 500) "500+" else stat.count} files · ${sizeText(stat.bytes)}"
                                        },
                                        fontSize = 11.sp, color = theme.subText, maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Icon(Icons.Rounded.ChevronRight, null, Modifier.size(18.dp), tint = theme.subText)
                            }
                        }
                    }
                    repeat(2 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }

        // ---------- Recent files ----------
        if (home.recents.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                FxHomeSection(theme, "Just touched", "Recent files")
                Row(Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    home.recents.forEach { file ->
                        Surface(onClick = { onFile(file) }, shape = RoundedCornerShape(20.dp),
                            color = theme.surface, shadowElevation = 1.dp, modifier = Modifier.width(138.dp)) {
                            Column(Modifier.padding(13.dp)) {
                                FxFileArt(theme, file, 54.dp)
                                Spacer(Modifier.height(9.dp))
                                Text(file.name, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                                    color = theme.text, maxLines = 2, lineHeight = 15.sp,
                                    overflow = TextOverflow.Ellipsis)
                                Text("${sizeText(file.length())} · ${fxDate(file.lastModified()).substringBefore(' ')}",
                                    fontSize = 10.5.sp, color = theme.subText, maxLines = 1,
                                    overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }

        // ---------- Bookmarks / favourites ----------
        if (bookmarks.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FxHomeSection(theme, "Favourites", "Bookmarked folders")
                bookmarks.forEach { b ->
                    Surface(onClick = { onOpen(b) }, shape = RoundedCornerShape(20.dp),
                        color = theme.surface, shadowElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            FxFolderArt(theme, vm.prefs, File(b), 42.dp)
                            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                                Text(File(b).name.ifBlank { "Storage" }, fontWeight = FontWeight.Bold,
                                    color = theme.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(b, fontSize = 11.sp, color = theme.subText, maxLines = 1,
                                    overflow = TextOverflow.Ellipsis)
                            }
                            Icon(Icons.Rounded.Star, null, Modifier.size(19.dp), tint = Color(0xFFF2B705))
                            Icon(Icons.Rounded.ChevronRight, null, tint = theme.subText)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
    }
}

/**
 * Dense MT/ZArchiver rows (or grid): themed folder/file art, name, then date + size/item-count.
 * Long-press starts multi-select with checkboxes; [onUp] adds the ".." parent row.
 * [dense] is the dual-pane half-width layout: smaller row icons, tighter padding
 * and names allowed two lines so they stay fully readable in half a screen.
 * [fabClearance] pads the scroll content's bottom so the New FAB never covers
 * the last rows.
 */
@Composable
private fun FileList(
    theme: FxTheme, list: List<File>, selected: Set<String>, view: String, prefs: com.blacklabs.linkbin.data.Prefs,
    showParent: Boolean, onTap: (File) -> Unit, onLong: (File) -> Unit, modifier: Modifier,
    onUp: (() -> Unit)? = null, dense: Boolean = false, fabClearance: Boolean = true
) {
    val bottomPad = if (fabClearance) 88.dp else 10.dp
    if (view == "grid") LazyVerticalGrid(GridCells.Adaptive(100.dp), modifier.fillMaxWidth(),
        contentPadding = PaddingValues(start = 10.dp, end = 10.dp, top = 10.dp, bottom = bottomPad),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(list.size, key = { list[it].path }) { i ->
            val f = list[i]
            val sel = f.path in selected
            Column(
                Modifier.clip(RoundedCornerShape(theme.corner.coerceAtLeast(16.dp)))
                    .background(theme.rowColor(i, sel).let { if (it == Color.Transparent) theme.surface else it })
                    .then(when {
                        sel -> Modifier.border(2.dp, theme.accent, RoundedCornerShape(theme.corner.coerceAtLeast(16.dp)))
                        theme.rowStyle == FxRowStyle.OUTLINED -> Modifier.border(1.dp, theme.subText.copy(alpha = 0.4f), RoundedCornerShape(theme.corner.coerceAtLeast(16.dp)))
                        else -> Modifier
                    })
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
    } else LazyColumn(modifier.fillMaxWidth(),
        contentPadding = PaddingValues(start = 6.dp, end = 6.dp, top = 4.dp, bottom = bottomPad)) {
        if (onUp != null) item(key = "..parent") {
            val compact = view == "compact"
            val iconSize = when {
                compact -> 30.dp
                dense -> minOf(theme.density.icon, 34.dp)
                else -> theme.density.icon
            }
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(theme.corner))
                    .clickable { onUp() }
                    .padding(
                        horizontal = if (dense) 6.dp else 8.dp,
                        vertical = when {
                            compact -> 3.dp
                            dense -> minOf(theme.density.rowPad, 4.dp)
                            else -> theme.density.rowPad
                        }
                    ),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.size(iconSize), contentAlignment = Alignment.Center) {
                    FxFolderShape(theme, iconSize * 0.94f, Icons.Rounded.ArrowUpward)
                }
                Column(Modifier.weight(1f).padding(start = if (dense) 8.dp else 10.dp, end = 2.dp)) {
                    Text("..", fontWeight = FontWeight.SemiBold, color = theme.text, maxLines = 1,
                        fontSize = if (compact) 13.sp else if (dense) 13.5.sp else theme.density.nameSp.sp)
                    if (!compact) Text("Parent folder", maxLines = 1, overflow = TextOverflow.Ellipsis,
                        fontSize = if (dense) 10.5.sp else 11.sp, color = theme.subText)
                }
            }
        }
        itemsIndexed(list, key = { _, f -> f.path }) { index, f ->
            val sel = f.path in selected
            val compact = view == "compact"
            val iconSize = when {
                compact -> 30.dp
                dense -> minOf(theme.density.icon, 34.dp)
                else -> theme.density.icon
            }
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(theme.corner))
                    .background(theme.rowColor(index, sel))
                    .then(when {
                        sel -> Modifier.border(1.5.dp, theme.accent, RoundedCornerShape(theme.corner))
                        theme.rowStyle == FxRowStyle.OUTLINED -> Modifier.border(1.dp, theme.subText.copy(alpha = 0.4f), RoundedCornerShape(theme.corner))
                        else -> Modifier
                    })
                    .combinedClickable(onClick = { onTap(f) }, onLongClick = { onLong(f) })
                    .padding(
                        horizontal = if (dense) 6.dp else 8.dp,
                        vertical = when {
                            compact -> 3.dp
                            dense -> minOf(theme.density.rowPad, 4.dp)
                            else -> theme.density.rowPad
                        }
                    ),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Fixed icon slot: folder/file/APK art all render inside
                // this exact box (see FxIconContainer), never outside it.
                Box(Modifier.size(iconSize), contentAlignment = Alignment.Center) {
                    if (f.isDirectory) FxFolderArt(theme, prefs, f, iconSize)
                    else FxFileArt(theme, f, iconSize)
                }
                Column(Modifier.weight(1f).padding(start = if (dense) 8.dp else 10.dp, end = 2.dp)) {
                    // Dual pane: two name lines so long names stay readable in
                    // half a screen instead of ellipsizing after a few letters.
                    Text(f.name, maxLines = if (dense) 2 else 1, overflow = TextOverflow.Ellipsis,
                        fontWeight = if (f.isDirectory) FontWeight.SemiBold else FontWeight.Normal,
                        fontSize = if (compact) 13.sp else if (dense) 13.5.sp else theme.density.nameSp.sp,
                        lineHeight = if (dense) 16.sp else TextUnit.Unspecified,
                        color = theme.text)
                    if (!compact) Text(
                        fxDate(f.lastModified()) + (if (dense) " · " else "   ") +
                            (if (f.isDirectory) FileOps.countIn(f).let { if (it == 0) "Empty" else "$it item${if (it == 1) "" else "s"}" } else sizeText(f.length())) +
                            if (showParent) (if (dense) " · " else "   ") + (f.parent ?: "") else "",
                        fontSize = if (dense) 10.5.sp else 11.sp, color = theme.subText,
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
                if (compact) Text(
                    if (f.isDirectory) "${FileOps.countIn(f)}" else sizeText(f.length()),
                    fontSize = 11.sp, color = theme.subText, maxLines = 1
                )
                if (selected.isNotEmpty()) Icon(if (sel) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked, null,
                    tint = if (sel) theme.accent else theme.subText,
                    modifier = Modifier.padding(start = 6.dp).size(if (dense) 20.dp else 22.dp))
            }
            if (theme.rowStyle == FxRowStyle.FLAT || theme.rowStyle == FxRowStyle.STRIPED)
                Box(Modifier.fillMaxWidth().padding(start = iconSize + if (dense) 14.dp else 18.dp).height(0.7.dp)
                    .background(theme.subText.copy(alpha = 0.16f)))
            else Spacer(Modifier.height(5.dp))
        }
    }
}

@Composable
private fun ActionBar(theme: FxTheme, ctx: android.content.Context, vm: VaultViewModel, selected: Set<String>, onClear: () -> Unit, onCopy: () -> Unit, onCut: () -> Unit, onDelete: () -> Unit, onSelectAll: () -> Unit, onMore: (String) -> Unit) {
    var more by remember { mutableStateOf(false) }
    val sel = selected.map { File(it) }
    Surface(color = theme.surface, shadowElevation = 10.dp) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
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
