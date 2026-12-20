package com.blacklabs.linkbin.ui.apps

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CallSplit
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shop
import androidx.compose.material.icons.rounded.TouchApp
import com.blacklabs.linkbin.ui.common.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import com.blacklabs.linkbin.ui.common.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.blacklabs.linkbin.VaultViewModel
import com.blacklabs.linkbin.apps.AppActions
import com.blacklabs.linkbin.apps.AppIcons
import com.blacklabs.linkbin.apps.AppInfo
import com.blacklabs.linkbin.apps.AppScanner
import com.blacklabs.linkbin.apps.ApkBackup
import com.blacklabs.linkbin.apps.InstallQueue
import com.blacklabs.linkbin.apps.QItem
import com.blacklabs.linkbin.apps.QState
import com.blacklabs.linkbin.apps.bundleParts
import com.blacklabs.linkbin.apps.sdkName
import com.blacklabs.linkbin.data.FileEntity
import com.blacklabs.linkbin.ui.common.sizeText
import com.blacklabs.linkbin.ui.theme.LocalLook
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val dateFmt = SimpleDateFormat("dd MMM, yy", Locale.US)

/** Kept outside the screen so the list survives switching tabs. */
private object AppListCache {
    var apps: List<AppInfo> = emptyList()
}

/**
 * App extractor / manager: installed, system and all apps with details, backup to APK or APKS
 * (single or many at once), launch, uninstall, Play Store, app info, plus the APK backups
 * saved in LinkBin with install / restore (one by one or all at once).
 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun AppsScreen(vm: VaultViewModel, padding: PaddingValues, onInstallFromPhone: () -> Unit) {
    val ctx = LocalContext.current
    val co = rememberCoroutineScope()
    val prefs = vm.prefs
    var apps by remember { mutableStateOf(AppListCache.apps) }
    var loading by remember { mutableStateOf(AppListCache.apps.isEmpty()) }
    var tab by remember { mutableStateOf("installed") }
    var query by remember { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }
    var sortMenu by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf(setOf<String>()) }
    var detail by remember { mutableStateOf<AppInfo?>(null) }
    var busy by remember { mutableStateOf<String?>(null) }
    var progress by remember { mutableStateOf(0f) }
    val files by vm.files.collectAsStateWithLifecycle()
    val backups = files.filter { it.kind == "apk" }
    var selectedBackups by remember { mutableStateOf(setOf<Long>()) }

    suspend fun reload() {
        loading = true
        val list = AppScanner.list(ctx)
        AppListCache.apps = list
        apps = list
        loading = false
    }
    LaunchedEffect(Unit) { reload() }

    /** Backs up apps: into LinkBin (APK Backups bin) and/or Download/LinkBin/APK Backups. */
    fun backup(list: List<AppInfo>) {
        if (list.isEmpty()) return
        co.launch {
            var ok = 0
            val folder = withContext(Dispatchers.IO) { vm.repo.findOrCreateFolder("APK Backups") }
            list.forEachIndexed { i, app ->
                busy = "Backing up ${app.label} (${i + 1}/${list.size})"
                progress = i / list.size.toFloat()
                try {
                    val out = ApkBackup.extract(ctx, app)
                    val mime = ApkBackup.mimeFor(out.name)
                    var saved = false
                    if (prefs.apkToDownloads) saved = withContext(Dispatchers.IO) { ApkBackup.saveToDownloads(ctx, out, out.name, mime) }
                    if (prefs.apkToLibrary || !saved) { vm.addToLibraryNow(out, out.name, mime, folder, move = true); saved = true }
                    else out.delete()
                    if (saved) ok++
                } catch (e: Exception) { }
            }
            busy = null
            selected = emptySet()
            val where = buildList { if (prefs.apkToLibrary) add("LinkBin › APK Backups"); if (prefs.apkToDownloads) add("Download/LinkBin/APK Backups") }.joinToString(" and ")
            vm.say("Backed up $ok of ${list.size} app(s) to $where")
        }
    }

    fun share(app: AppInfo) {
        co.launch {
            busy = "Preparing ${app.label}…"
            try {
                val out = ApkBackup.extract(ctx, app)
                AppActions.shareFile(ctx, out, ApkBackup.mimeFor(out.name))
            } catch (e: Exception) { vm.say("Could not share this app") }
            busy = null
        }
    }

    var subset by remember { mutableStateOf("All sizes") }
    val shown = remember(apps, tab, query, prefs.apkSort, subset) {
        val q = query.trim().lowercase()
        val base = when (tab) {
            "system" -> apps.filter { it.system }
            "all" -> apps
            else -> apps.filter { !it.system }
        }.filter { when (subset) {
            "Split apps" -> it.hasSplits
            "100 MiB+" -> it.size >= 100L * 1024 * 1024
            "Disabled" -> !it.enabled
            else -> true
        } }.filter { q.isEmpty() || it.label.lowercase().contains(q) || it.pkg.lowercase().contains(q) }
        when (prefs.apkSort) {
            "size" -> base.sortedByDescending { it.size }
            "installed" -> base.sortedByDescending { it.firstInstall }
            "updated" -> base.sortedByDescending { it.lastUpdate }
            else -> base.sortedBy { it.label.lowercase() }
        }
    }

    Column(Modifier.fillMaxSize().padding(top = padding.calculateTopPadding())) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                com.blacklabs.linkbin.ui.common.TabTitle("Apps", Modifier.fillMaxWidth())
                Text(
                    "${apps.count { !it.system }} installed · ${apps.count { it.system }} system · ${backups.size} backups",
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = { searching = !searching; if (!searching) query = "" }) { Icon(Icons.Rounded.Search, "Search") }
            Box {
                IconButton(onClick = { sortMenu = true }) { Icon(Icons.AutoMirrored.Rounded.Sort, "Sort") }
                DropdownMenu(sortMenu, { sortMenu = false }) {
                    listOf("name" to "Name", "size" to "Size", "installed" to "Install date", "updated" to "Update date").forEach { (k, l) ->
                        DropdownMenuItem(text = { Text((if (prefs.apkSort == k) "✓  " else "    ") + l) }, onClick = { prefs.saveApkSort(k); sortMenu = false })
                    }
                }
            }
            IconButton(onClick = { co.launch { reload() } }) { Icon(Icons.Rounded.Refresh, "Refresh") }
        }
        if (searching) {
            OutlinedTextField(
                query, { query = it }, singleLine = true, placeholder = { Text("App name or package") },
                leadingIcon = { Icon(Icons.Rounded.Search, null) }, shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
            )
        }
        com.blacklabs.linkbin.ui.home.AppShortcuts(vm)
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(listOf("installed" to "Installed", "system" to "System", "all" to "All", "backups" to "Backups (${backups.size})")) { (k, l) ->
                val sel = tab == k
                Surface(
                    onClick = { tab = k; selected = emptySet(); selectedBackups = emptySet() },
                    shape = RoundedCornerShape(22.dp),
                    color = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer
                ) {
                    Text(if (sel) "✓  $l" else l, Modifier.padding(horizontal = 15.dp, vertical = 10.dp), fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (sel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface)
                }
            }
        }

        busy?.let { msg ->
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                Text(msg, fontSize = 13.sp)
                LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
            }
        }

        if (tab != "backups") com.blacklabs.linkbin.ui.common.ToolControls("${shown.size} · ${sizeText(shown.sumOf { it.size })}",
            listOf("All sizes", "Split apps", "100 MiB+", "Disabled"), subset) { subset = it; selected = emptySet() }
        if (tab == "backups") {
            BackupsList(vm, backups, selectedBackups, padding, onSelect = { id ->
                selectedBackups = if (id in selectedBackups) selectedBackups - id else selectedBackups + id
            }, onClear = { selectedBackups = emptySet() }, onInstallFromPhone = onInstallFromPhone)
        } else if (loading && apps.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        } else {
            if (selected.isNotEmpty()) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { selected = emptySet() }) { Icon(Icons.Rounded.Close, "Clear") }
                    Text("${selected.size} selected", Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                    TextButton(onClick = { selected = shown.map { it.pkg }.toSet() }) { Text("All") }
                    FilledTonalButton(onClick = { backup(apps.filter { it.pkg in selected }) }) { Icon(Icons.Rounded.Download, null, Modifier.size(18.dp)); Text(" Backup") }
                    IconButton(onClick = {
                        val list = apps.filter { it.pkg in selected && !it.system }
                        list.forEach { AppActions.uninstall(ctx, it.pkg) }
                        selected = emptySet()
                    }) { Icon(Icons.Rounded.Delete, "Uninstall") }
                }
            }
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = padding.calculateBottomPadding())
            ) {
                item {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onInstallFromPhone, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.InstallMobile, null, Modifier.size(18.dp)); Text(" Install APKs", maxLines = 1)
                        }
                        OutlinedButton(onClick = { selected = shown.filter { !it.system }.map { it.pkg }.toSet() }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.TouchApp, null, Modifier.size(18.dp)); Text(" Select to backup", maxLines = 1)
                        }
                    }
                }
                items(shown, key = { it.pkg }) { app ->
                    val sel = app.pkg in selected
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                            .background(if (sel) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f) else Color.Transparent)
                            .combinedClickable(
                                onClick = { if (selected.isNotEmpty()) selected = if (sel) selected - app.pkg else selected + app.pkg else detail = app },
                                onLongClick = { selected = if (sel) selected - app.pkg else selected + app.pkg }
                            )
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AppIcon(app.pkg, null, 52.dp)
                        Column(Modifier.weight(1f).padding(start = 14.dp)) {
                            Text(app.label, fontSize = 17.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${app.versionName}(${app.versionCode})", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("${sizeText(app.size)} • ${dateFmt.format(Date(app.lastUpdate))}", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (app.hasSplits) Icon(Icons.AutoMirrored.Rounded.CallSplit, "Split APK", Modifier.padding(start = 6.dp).size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        if (sel) Icon(Icons.Rounded.CheckCircle, null, tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }

    detail?.let { app ->
        val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(onDismissRequest = { detail = null }, sheetState = sheet) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 22.dp).padding(bottom = 28.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppIcon(app.pkg, null, 60.dp)
                    Column(Modifier.padding(start = 16.dp)) {
                        Text(app.label, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                        Text(app.pkg, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("${sizeText(app.size)} • ${dateFmt.format(Date(app.lastUpdate))}", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                HorizontalDivider(Modifier.padding(vertical = 16.dp))
                InfoRow("Type", if (app.system) "System" else "Installed")
                InfoRow("Version", "${app.versionName}(${app.versionCode})")
                InfoRow("Minimum", sdkName(app.minSdk))
                InfoRow("Target", sdkName(app.targetSdk))
                InfoRow("Installed", dateFmt.format(Date(app.firstInstall)))
                InfoRow("Updated", dateFmt.format(Date(app.lastUpdate)))
                InfoRow("APK files", if (app.hasSplits) "Base + ${app.splitPaths.size} split(s), saved as .apks" else "Single APK")
                Spacer(Modifier.height(18.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SheetButton(Icons.Rounded.Download, "Backup") { backup(listOf(app)); detail = null }
                    SheetButton(Icons.AutoMirrored.Rounded.OpenInNew, "Launch") { if (!AppActions.launch(ctx, app.pkg)) vm.say("This app has no screen to open") }
                    if (!app.system) SheetButton(Icons.Rounded.Delete, "Uninstall") { AppActions.uninstall(ctx, app.pkg); detail = null }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SheetButton(Icons.Rounded.Shop, "Play store") { AppActions.playStore(ctx, app.pkg) }
                    SheetButton(Icons.Rounded.Info, "App info") { AppActions.appInfo(ctx, app.pkg) }
                    SheetButton(Icons.Rounded.Share, "Share") { share(app) }
                }
            }
        }
    }
}

@Composable
private fun InfoRow(k: String, v: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
        Text(k, Modifier.width(110.dp), fontSize = 16.sp, fontWeight = FontWeight.Medium)
        Text(v, fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun SheetButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = RoundedCornerShape(26.dp), color = MaterialTheme.colorScheme.surfaceContainerHighest) {
        Row(Modifier.padding(horizontal = 18.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, Modifier.size(20.dp))
            Text(label, Modifier.padding(start = 8.dp), fontSize = 15.sp)
        }
    }
}

@Composable
fun AppIcon(pkg: String, apkPath: String?, size: Dp) {
    val ctx = LocalContext.current
    val icon by produceState<ImageBitmap?>(AppIcons.cached(apkPath ?: pkg), pkg, apkPath) {
        if (value == null) value = AppIcons.load(ctx, pkg, apkPath)
    }
    val img = icon
    if (img != null) Image(img, null, Modifier.size(size))
    else Box(Modifier.size(size).clip(RoundedCornerShape(size / 4)).background(Color(0xFF3DAA5C)), contentAlignment = Alignment.Center) {
        Icon(Icons.Rounded.Android, null, tint = Color.White, modifier = Modifier.size(size * 0.6f))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BackupsList(
    vm: VaultViewModel, backups: List<FileEntity>, selected: Set<Long>, padding: PaddingValues,
    onSelect: (Long) -> Unit, onClear: () -> Unit, onInstallFromPhone: () -> Unit
) {
    val ctx = LocalContext.current
    var deleting by remember { mutableStateOf<FileEntity?>(null) }
    val exportTarget = remember { mutableStateOf<FileEntity?>(null) }
    val saver = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.CreateDocument("*/*")) { uri ->
        val f = exportTarget.value
        if (uri != null && f != null) vm.exportFileTo(f, uri)
        exportTarget.value = null
    }
    fun queue(list: List<FileEntity>) {
        InstallQueue.addFiles(list.map { File(it.path) to it.name })
        onClear()
    }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (selected.isEmpty()) {
                Button(onClick = { queue(backups) }, enabled = backups.isNotEmpty(), modifier = Modifier.weight(1f)) { Text("Install / restore all", maxLines = 1) }
                OutlinedButton(onClick = onInstallFromPhone, modifier = Modifier.weight(1f)) { Text("From phone…", maxLines = 1) }
            } else {
                Button(onClick = { queue(backups.filter { it.id in selected }) }, modifier = Modifier.weight(1f)) { Text("Install ${selected.size} selected", maxLines = 1) }
                OutlinedButton(onClick = onClear) { Text("Clear") }
            }
        }
        if (backups.isEmpty()) {
            Column(Modifier.fillMaxSize().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Icon(Icons.Rounded.Save, null, Modifier.size(52.dp), tint = MaterialTheme.colorScheme.primary)
                Text("No APK backups yet", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 10.dp))
                Text("Open an app in the Installed tab and tap Backup, or long-press several apps to back them up together.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
        } else LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = padding.calculateBottomPadding())) {
            items(backups, key = { it.id }) { f ->
                val isApk = f.name.endsWith(".apk", true)
                val info by produceState<AppInfo?>(null, f.path) { value = if (isApk) withContext(Dispatchers.IO) { AppScanner.archiveInfo(ctx, File(f.path)) } else null }
                val parts by produceState(0, f.path) { value = if (!isApk) withContext(Dispatchers.IO) { bundleParts(File(f.path)).size } else 1 }
                val installed = info?.let { AppScanner.isInstalled(ctx, it.pkg) }
                var menu by remember { mutableStateOf(false) }
                val sel = f.id in selected
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                        .background(if (sel) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f) else Color.Transparent)
                        .combinedClickable(onClick = { if (selected.isNotEmpty()) onSelect(f.id) else menu = true }, onLongClick = { onSelect(f.id) })
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AppIcon(info?.pkg ?: f.name, if (isApk) f.path else null, 48.dp)
                    Column(Modifier.weight(1f).padding(start = 14.dp)) {
                        Text(info?.label ?: f.name, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            (info?.let { "${it.versionName}(${it.versionCode}) · " } ?: (if (!isApk) "Bundle · $parts APKs · " else "")) + sizeText(f.size),
                            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1
                        )
                        if (info != null) Text(
                            when {
                                installed == null -> "Not installed"
                                installed < info!!.versionCode -> "Installed (older version)"
                                installed == info!!.versionCode -> "Installed (same version)"
                                else -> "Installed (newer version)"
                            }, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Box {
                        if (sel) Icon(Icons.Rounded.CheckCircle, null, tint = MaterialTheme.colorScheme.primary)
                        DropdownMenu(menu, { menu = false }) {
                            DropdownMenuItem(text = { Text("Install / restore") }, onClick = { menu = false; queue(listOf(f)) })
                            DropdownMenuItem(text = { Text("Share") }, onClick = { menu = false; vm.shareFile(ctx, f) })
                            DropdownMenuItem(text = { Text("Save to phone…") }, onClick = { menu = false; exportTarget.value = f; saver.launch(f.name) })
                            DropdownMenuItem(text = { Text("Delete") }, onClick = { menu = false; deleting = f })
                        }
                    }
                }
            }
        }
    }
    deleting?.let { f ->
        AlertDialog(
            onDismissRequest = { deleting = null }, title = { Text("Delete backup?") }, text = { Text(f.name) },
            confirmButton = { TextButton(onClick = { vm.deleteFile(f); deleting = null }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancel") } }
        )
    }
}

/** Install queue window: shown from anywhere when APKs are waiting. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InstallQueueSheet() {
    if (!InstallQueue.visible) return
    val ctx = LocalContext.current
    val co = rememberCoroutineScope()
    val look = LocalLook.current
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var allowed by remember { mutableStateOf(InstallQueue.canInstall(ctx)) }
    androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
        allowed = InstallQueue.canInstall(ctx)
    }
    val queue = InstallQueue.items
    val busy = InstallQueue.running
    val loose = queue.filter { it.parts.isEmpty() && it.name.endsWith(".apk", true) && it.state != QState.DONE }
    val complete = queue.count { it.state == QState.DONE }
    ModalBottomSheet(onDismissRequest = { if (!busy) InstallQueue.visible = false }, sheetState = sheet) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            com.blacklabs.linkbin.ui.common.FeatureBanner(Icons.Rounded.InstallMobile,
                "Install apps", "$complete of ${queue.size} installed · Confirm each app in Android")
            if (loose.size > 1 && !busy) {
                Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                    Column(Modifier.fillMaxWidth().padding(14.dp)) {
                        Text("Parts of one app?", fontWeight = FontWeight.Bold)
                        Text("Combine only a base APK and splits from the same app version.", fontSize = 13.sp)
                        TextButton(onClick = { InstallQueue.combine(loose) }) { Text("Combine ${loose.size} APKs") }
                    }
                }
            }
            if (!allowed) {
                Surface(shape = RoundedCornerShape(16.dp), color = look.accent.copy(alpha = 0.12f), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp)) {
                        Text("Allow LinkBin to install apps", fontWeight = FontWeight.SemiBold)
                        Text("One-time permission. Turn on \"Allow from this source\", then come back.", fontSize = 13.sp)
                        TextButton(onClick = { InstallQueue.askPermission(ctx) }) { Text("Open setting") }
                        TextButton(onClick = { allowed = InstallQueue.canInstall(ctx) }) { Text("I allowed it") }
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
            var queueFilter by remember { mutableStateOf("All") }
            if (queue.size > 1) com.blacklabs.linkbin.ui.common.ToolControls("${queue.count { it.state == QState.FAILED }} failed",
                listOf("All", "Pending", "Failed"), queueFilter) { queueFilter = it }
            queue.toList().filter { busy || queue.size <= 1 || when (queueFilter) {
                "Pending" -> it.state != QState.DONE
                "Failed" -> it.state == QState.FAILED
                else -> true
            } }.forEach { item ->
                Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
                    Column(Modifier.fillMaxWidth().padding(12.dp)) {
                        QueueRow(item, allowed && !busy) { co.launch { InstallQueue.installOne(ctx, item) } }
                        if (item.state == QState.CONFIRM) item.confirmation?.let { confirm ->
                            TextButton(onClick = {
                                try { ctx.startActivity(confirm) } catch (_: Exception) {
                                    item.message = "Could not open the Android installer"
                                    item.state = QState.FAILED
                                    item.result?.complete(false)
                                }
                            }) { Text("Open Android installer") }
                        }
                        if (item.parts.isNotEmpty()) Text(item.parts.joinToString(" · ") { it.name }, fontSize = 12.sp)
                        if (!busy) Row {
                            if (item.parts.isNotEmpty()) TextButton(onClick = { InstallQueue.separate(item) }) { Text("Separate") }
                            TextButton(onClick = {
                                queue.remove(item)
                                if (queue.isEmpty()) InstallQueue.visible = false
                            }) { Text("Remove") }
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = { co.launch { InstallQueue.installAll(ctx) } },
                    enabled = allowed && !InstallQueue.running && InstallQueue.items.any { it.state == QState.WAITING || it.state == QState.FAILED },
                    modifier = Modifier.weight(1f)
                ) { Text(if (InstallQueue.running) "Installing…" else "Install all (${queue.size})") }
                if (complete > 0 && !busy) TextButton(onClick = { InstallQueue.clearFinished(); if (InstallQueue.items.isEmpty()) InstallQueue.visible = false }) { Text("Clear done") }
                OutlinedButton(onClick = { InstallQueue.items.clear(); InstallQueue.visible = false }, enabled = !InstallQueue.running) { Text("Close") }
            }
        }
    }
}

@Composable
private fun QueueRow(item: QItem, enabled: Boolean, onInstall: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        val (icon, tint) = when (item.state) {
            QState.DONE -> Icons.Rounded.CheckCircle to Color(0xFF2E9E5B)
            QState.FAILED -> Icons.Rounded.Error to Color(0xFFE5484D)
            QState.WAITING -> Icons.Rounded.InstallMobile to MaterialTheme.colorScheme.primary
            else -> Icons.Rounded.HourglassTop to Color(0xFFF2A60D)
        }
        Box(Modifier.size(40.dp).clip(CircleShape).background(tint.copy(alpha = 0.14f)).border(1.dp, tint.copy(alpha = 0.3f), CircleShape), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(22.dp))
        }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(item.name, maxLines = 3, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
            Text(item.message.ifEmpty { if (item.parts.isNotEmpty() || item.name.endsWith(".apks", true)) "Split package · one installation" else "Ready" }, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 5)
        }
        if (item.state == QState.WAITING || item.state == QState.FAILED) {
            TextButton(onClick = onInstall, enabled = enabled) { Text(if (item.state == QState.FAILED) "Retry" else "Install") }
        }
    }
}
