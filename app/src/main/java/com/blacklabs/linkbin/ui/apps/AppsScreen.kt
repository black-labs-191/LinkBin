package com.blacklabs.linkbin.ui.apps

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CallSplit
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shop
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
import com.blacklabs.linkbin.apps.bundleParts
import com.blacklabs.linkbin.apps.sdkName
import com.blacklabs.linkbin.data.FileEntity
import com.blacklabs.linkbin.ui.common.AlertDialog
import com.blacklabs.linkbin.ui.common.Icon
import com.blacklabs.linkbin.ui.common.sizeText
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

/** Extra clearance so the last row always rests fully above the floating bottom bar. */
private val listBottomExtra = 36.dp

/**
 * App extractor / manager: installed, system and all apps with details, backup to APK or APKS
 * (single or many at once), launch, uninstall, Play Store, app info, plus the APK backups
 * saved in LinkBin with install / restore (one by one or all at once).
 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AppsScreen(vm: VaultViewModel, padding: PaddingValues, onInstallFromPhone: () -> Unit) {
    val ctx = LocalContext.current
    val co = rememberCoroutineScope()
    val prefs = vm.prefs
    val cs = MaterialTheme.colorScheme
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

    // Back, one level at a time: detail sheet -> selection -> search -> first tab -> shell.
    com.blacklabs.linkbin.InnerBackHandler(detail != null) { detail = null }
    com.blacklabs.linkbin.InnerBackHandler(detail == null && (selected.isNotEmpty() || selectedBackups.isNotEmpty())) {
        selected = emptySet(); selectedBackups = emptySet()
    }
    com.blacklabs.linkbin.InnerBackHandler(
        detail == null && selected.isEmpty() && selectedBackups.isEmpty() && searching
    ) { searching = false; query = "" }
    com.blacklabs.linkbin.InnerBackHandler(
        detail == null && selected.isEmpty() && selectedBackups.isEmpty() && !searching && tab != "installed"
    ) { tab = "installed" }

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

    val shown = remember(apps, tab, query, prefs.apkSort) {
        val q = query.trim().lowercase()
        val base = when (tab) {
            "system" -> apps.filter { it.system }
            "all" -> apps
            else -> apps.filter { !it.system }
        }.filter { q.isEmpty() || it.label.lowercase().contains(q) || it.pkg.lowercase().contains(q) }
        when (prefs.apkSort) {
            "size" -> base.sortedByDescending { it.size }
            "installed" -> base.sortedByDescending { it.firstInstall }
            "updated" -> base.sortedByDescending { it.lastUpdate }
            else -> base.sortedBy { it.label.lowercase() }
        }
    }
    val installedCount = apps.count { !it.system }
    val systemCount = apps.count { it.system }
    val sortLabel = when (prefs.apkSort) {
        "size" -> "by size"; "installed" -> "by install date"
        "updated" -> "by update date"; else -> "A–Z"
    }

    fun pickTab(k: String) { tab = k; selected = emptySet(); selectedBackups = emptySet() }

    Column(Modifier.fillMaxSize().padding(top = padding.calculateTopPadding())) {
        // ---- Premium header -------------------------------------------------
        Row(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 16.dp, top = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f).padding(end = 8.dp)) {
                com.blacklabs.linkbin.ui.common.TabTitle("Apps", Modifier.fillMaxWidth())
                Text(
                    when {
                        loading && apps.isEmpty() -> "Scanning your apps…"
                        tab == "backups" ->
                            "${backups.size} backups · ${sizeText(backups.sumOf { it.size })}"
                        else -> "${shown.size} apps · ${sizeText(shown.sumOf { it.size })} · $sortLabel"
                    },
                    fontSize = 12.5.sp, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
            HeaderAction(Icons.Rounded.Search, "Search", active = searching) {
                searching = !searching; if (!searching) query = ""
            }
            Spacer(Modifier.width(8.dp))
            Box {
                HeaderAction(Icons.AutoMirrored.Rounded.Sort, "Sort") { sortMenu = true }
                DropdownMenu(sortMenu, { sortMenu = false }) {
                    listOf("name" to "Name", "size" to "Size", "installed" to "Install date", "updated" to "Update date").forEach { (k, l) ->
                        DropdownMenuItem(
                            text = { Text((if (prefs.apkSort == k) "✓  " else "    ") + l) },
                            onClick = { prefs.saveApkSort(k); sortMenu = false }
                        )
                    }
                }
            }
            Spacer(Modifier.width(8.dp))
            HeaderAction(Icons.Rounded.Refresh, "Refresh") { co.launch { reload() } }
        }

        // ---- Stats card (each stat jumps to its tab) ------------------------
        Box(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 10.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(Brush.horizontalGradient(listOf(cs.primary, cs.tertiary)))
                .padding(vertical = 8.dp, horizontal = 8.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                StatCell("$installedCount", "Installed", tab == "installed", Modifier.weight(1f)) { pickTab("installed") }
                StatDivider()
                StatCell("$systemCount", "System", tab == "system", Modifier.weight(1f)) { pickTab("system") }
                StatDivider()
                StatCell("${backups.size}", "Backups", tab == "backups", Modifier.weight(1f)) { pickTab("backups") }
            }
        }

        if (searching) {
            OutlinedTextField(
                query, { query = it }, singleLine = true,
                placeholder = { Text("App name or package") },
                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                trailingIcon = if (query.isNotEmpty()) {
                    { IconButton(onClick = { query = "" }) { Icon(Icons.Rounded.Close, "Clear search") } }
                } else null,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 10.dp)
            )
        }

        // ---- Tabs: equal-width segmented control, never clipped -------------
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 10.dp)
                .clip(RoundedCornerShape(20.dp)).background(cs.surfaceContainer)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf(
                Triple("installed", "Installed", null as Int?),
                Triple("system", "System", null),
                Triple("all", "All", null),
                Triple("backups", "Backups", backups.size)
            ).forEach { (k, l, count) ->
                val sel = tab == k
                Row(
                    Modifier.weight(1f).clip(RoundedCornerShape(16.dp))
                        .background(if (sel) cs.primary else Color.Transparent)
                        .clickable { pickTab(k) }
                        .padding(vertical = 9.dp, horizontal = 2.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        l, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (sel) cs.onPrimary else cs.onSurfaceVariant
                    )
                    if (count != null) Text(
                        "$count", fontSize = 11.sp, maxLines = 1, fontWeight = FontWeight.SemiBold,
                        color = if (sel) cs.onPrimary else cs.onPrimaryContainer,
                        modifier = Modifier.padding(start = 5.dp)
                            .clip(RoundedCornerShape(50))
                            .background(if (sel) cs.onPrimary.copy(alpha = 0.22f) else cs.primaryContainer)
                            .padding(horizontal = 6.dp, vertical = 1.dp)
                    )
                }
            }
        }

        busy?.let { msg ->
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp)
                    .clip(RoundedCornerShape(16.dp)).background(cs.primaryContainer.copy(alpha = 0.55f))
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Text(msg, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
            }
            Spacer(Modifier.height(10.dp))
        }

        if (tab != "backups") {
            // ---- Install / Backup actions -----------------------------------
            if (selected.isEmpty()) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(onClick = onInstallFromPhone, modifier = Modifier.weight(1f).height(48.dp), shape = RoundedCornerShape(16.dp)) {
                        Icon(Icons.Rounded.InstallMobile, null, Modifier.size(19.dp))
                        Spacer(Modifier.width(7.dp))
                        Text("Install APKs", maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                    }
                    FilledTonalButton(
                        onClick = { selected = shown.filter { !it.system }.map { it.pkg }.toSet() },
                        modifier = Modifier.weight(1f).height(48.dp), shape = RoundedCornerShape(16.dp)
                    ) {
                        Icon(Icons.Rounded.TouchApp, null, Modifier.size(19.dp))
                        Spacer(Modifier.width(7.dp))
                        Text("Select to backup", maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                    }
                }
            } else {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                        .clip(RoundedCornerShape(16.dp)).background(cs.primaryContainer.copy(alpha = 0.6f))
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { selected = emptySet() }) { Icon(Icons.Rounded.Close, "Clear selection") }
                    Text("${selected.size} selected", Modifier.weight(1f), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    TextButton(onClick = { selected = shown.map { it.pkg }.toSet() }) { Text("All") }
                    FilledTonalButton(onClick = { backup(apps.filter { it.pkg in selected }) }) {
                        Icon(Icons.Rounded.Download, null, Modifier.size(18.dp)); Text(" Backup", maxLines = 1)
                    }
                    IconButton(onClick = {
                        apps.filter { it.pkg in selected && !it.system }
                            .forEach { AppActions.uninstall(ctx, it.pkg) }
                        selected = emptySet()
                    }) { Icon(Icons.Rounded.Delete, "Uninstall selected") }
                }
            }
            Spacer(Modifier.height(10.dp))
        }

        // ---- Lists -----------------------------------------------------------
        if (tab == "backups") {
            BackupsList(vm, backups, selectedBackups, padding, onSelect = { id ->
                selectedBackups = if (id in selectedBackups) selectedBackups - id else selectedBackups + id
            }, onClear = { selectedBackups = emptySet() }, onInstallFromPhone = onInstallFromPhone)
        } else if (loading && apps.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator()
                    Text("Scanning your apps…", Modifier.padding(top = 12.dp), color = cs.onSurfaceVariant, fontSize = 13.sp)
                }
            }
        } else if (shown.isEmpty()) {
            EmptyApps(
                if (query.isNotBlank()) "No apps match “${query.trim()}”"
                else "No apps in this view",
                if (query.isNotBlank()) "Try a different name or package."
                else "Try another tab."
            )
        } else {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 16.dp, end = 16.dp, top = 2.dp,
                    bottom = padding.calculateBottomPadding() + listBottomExtra
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(shown, key = { it.pkg }) { app ->
                    val sel = app.pkg in selected
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
                            .background(if (sel) cs.primaryContainer.copy(alpha = 0.65f) else cs.surfaceContainerLow)
                            .border(
                                1.dp,
                                if (sel) cs.primary.copy(alpha = 0.5f) else cs.outlineVariant.copy(alpha = 0.45f),
                                RoundedCornerShape(20.dp)
                            )
                            .combinedClickable(
                                onClick = {
                                    if (selected.isNotEmpty()) selected = if (sel) selected - app.pkg else selected + app.pkg
                                    else detail = app
                                },
                                onLongClick = { selected = if (sel) selected - app.pkg else selected + app.pkg }
                            )
                            .padding(horizontal = 12.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Fixed icon container: every real icon sits at the same size, centred.
                        Box(
                            Modifier.size(56.dp).clip(RoundedCornerShape(16.dp))
                                .background(cs.surfaceContainerHighest.copy(alpha = 0.55f)),
                            contentAlignment = Alignment.Center
                        ) { AppIcon(app.pkg, null, 46.dp) }
                        Column(Modifier.weight(1f).padding(start = 13.dp, end = 6.dp)) {
                            Text(
                                app.label, fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                                maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "${app.versionName} (${app.versionCode})",
                                fontSize = 12.5.sp, color = cs.onSurfaceVariant,
                                maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                Modifier.padding(top = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    "${sizeText(app.size)} • ${dateFmt.format(Date(app.lastUpdate))}",
                                    fontSize = 12.5.sp, color = cs.onSurfaceVariant, maxLines = 1
                                )
                                if (app.hasSplits) MiniBadge("Split", Icons.AutoMirrored.Rounded.CallSplit)
                                if (!app.enabled) MiniBadge("Disabled", null)
                                if (tab == "all" && app.system) MiniBadge("System", null)
                            }
                        }
                        if (sel) Icon(Icons.Rounded.CheckCircle, "Selected", Modifier.size(24.dp), tint = cs.primary)
                        else Icon(Icons.Rounded.ChevronRight, null, Modifier.size(20.dp), tint = cs.onSurfaceVariant.copy(alpha = 0.6f))
                    }
                }
            }
        }
    }

    detail?.let { app ->
        val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(onDismissRequest = { detail = null }, sheetState = sheet) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                    .padding(horizontal = 22.dp).padding(bottom = 28.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(68.dp).clip(RoundedCornerShape(20.dp))
                            .background(cs.surfaceContainerHighest.copy(alpha = 0.55f)),
                        contentAlignment = Alignment.Center
                    ) { AppIcon(app.pkg, null, 56.dp) }
                    Column(Modifier.weight(1f).padding(start = 16.dp)) {
                        Text(app.label, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(app.pkg, fontSize = 13.sp, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            "${sizeText(app.size)} • ${dateFmt.format(Date(app.lastUpdate))}",
                            fontSize = 13.sp, color = cs.onSurfaceVariant
                        )
                    }
                }
                HorizontalDivider(Modifier.padding(vertical = 16.dp))
                InfoRow("Type", if (app.system) "System" else "Installed")
                InfoRow("Version", "${app.versionName} (${app.versionCode})")
                InfoRow("Minimum", sdkName(app.minSdk))
                InfoRow("Target", sdkName(app.targetSdk))
                InfoRow("Installed", dateFmt.format(Date(app.firstInstall)))
                InfoRow("Updated", dateFmt.format(Date(app.lastUpdate)))
                InfoRow("APK files", if (app.hasSplits) "Base + ${app.splitPaths.size} split(s), saved as .apks" else "Single APK")
                if (!app.enabled) InfoRow("State", "Disabled")
                Spacer(Modifier.height(18.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SheetButton(Icons.Rounded.Download, "Backup", primary = true) { backup(listOf(app)); detail = null }
                    SheetButton(Icons.AutoMirrored.Rounded.OpenInNew, "Open") {
                        if (!AppActions.launch(ctx, app.pkg)) vm.say("This app has no screen to open")
                    }
                    SheetButton(Icons.Rounded.Info, "App info") { AppActions.appInfo(ctx, app.pkg) }
                    SheetButton(Icons.Rounded.Shop, "Play store") { AppActions.playStore(ctx, app.pkg) }
                    SheetButton(Icons.Rounded.Share, "Share") { share(app) }
                    if (!app.system) SheetButton(Icons.Rounded.Delete, "Uninstall", danger = true) {
                        AppActions.uninstall(ctx, app.pkg); detail = null
                    }
                }
            }
        }
    }
}

@Composable
private fun HeaderAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean = false,
    onClick: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    Box(
        Modifier.size(40.dp).clip(CircleShape)
            .background(if (active) cs.primary else cs.surfaceContainer)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, label, Modifier.size(21.dp), tint = if (active) cs.onPrimary else cs.onSurface)
    }
}

@Composable
private fun StatCell(value: String, label: String, active: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val onGrad = MaterialTheme.colorScheme.onPrimary
    Column(
        modifier.clip(RoundedCornerShape(16.dp))
            .background(if (active) onGrad.copy(alpha = 0.18f) else Color.Transparent)
            .clickable(onClick = onClick).padding(vertical = 6.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(value, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = onGrad, maxLines = 1)
        Text(
            label, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
            color = onGrad.copy(alpha = if (active) 1f else 0.85f)
        )
    }
}

@Composable
private fun StatDivider() {
    Box(
        Modifier.width(1.dp).height(30.dp)
            .background(MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.3f))
    )
}

@Composable
private fun MiniBadge(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector?) {
    val cs = MaterialTheme.colorScheme
    Row(
        Modifier.clip(RoundedCornerShape(8.dp)).background(cs.secondaryContainer)
            .padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) Icon(icon, null, Modifier.size(11.dp), tint = cs.onSecondaryContainer)
        Text(
            label, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold,
            color = cs.onSecondaryContainer, maxLines = 1,
            modifier = Modifier.padding(start = if (icon != null) 3.dp else 0.dp)
        )
    }
}

@Composable
private fun EmptyApps(title: String, sub: String) {
    val cs = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxSize().padding(horizontal = 36.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            Modifier.size(76.dp).clip(CircleShape).background(cs.primaryContainer.copy(alpha = 0.6f)),
            contentAlignment = Alignment.Center
        ) { Icon(Icons.Rounded.Apps, null, Modifier.size(36.dp), tint = cs.primary) }
        Text(title, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, modifier = Modifier.padding(top = 14.dp), textAlign = TextAlign.Center)
        Text(sub, color = cs.onSurfaceVariant, fontSize = 13.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
private fun InfoRow(k: String, v: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
        Text(k, Modifier.width(110.dp), fontSize = 15.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(v, fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun SheetButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    primary: Boolean = false,
    danger: Boolean = false,
    onClick: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val bg = when { primary -> cs.primary; danger -> cs.errorContainer; else -> cs.surfaceContainerHighest }
    val fg = when { primary -> cs.onPrimary; danger -> cs.onErrorContainer; else -> cs.onSurface }
    Surface(onClick = onClick, shape = RoundedCornerShape(26.dp), color = bg) {
        Row(Modifier.padding(horizontal = 18.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, Modifier.size(20.dp), tint = fg)
            Text(label, Modifier.padding(start = 8.dp), fontSize = 15.sp, color = fg, fontWeight = FontWeight.Medium, maxLines = 1)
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
    if (img != null) {
        Image(
            img, null,
            Modifier.size(size).clip(RoundedCornerShape(size / 4.5f)),
            contentScale = ContentScale.Fit
        )
    } else {
        Box(
            Modifier.size(size).clip(RoundedCornerShape(size / 4.5f)).background(Color(0xFF3DAA5C)),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.Android, null, tint = Color.White, modifier = Modifier.size(size * 0.6f))
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BackupsList(
    vm: VaultViewModel, backups: List<FileEntity>, selected: Set<Long>, padding: PaddingValues,
    onSelect: (Long) -> Unit, onClear: () -> Unit, onInstallFromPhone: () -> Unit
) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    var deleting by remember { mutableStateOf<FileEntity?>(null) }
    val exportTarget = remember { mutableStateOf<FileEntity?>(null) }
    val saver = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("*/*")
    ) { uri ->
        val f = exportTarget.value
        if (uri != null && f != null) vm.exportFileTo(f, uri)
        exportTarget.value = null
    }
    fun queue(list: List<FileEntity>) {
        InstallQueue.addFiles(list.map { File(it.path) to it.name })
        onClear()
    }
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (selected.isEmpty()) {
                Button(
                    onClick = { queue(backups) }, enabled = backups.isNotEmpty(),
                    modifier = Modifier.weight(1f).height(48.dp), shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(Icons.Rounded.InstallMobile, null, Modifier.size(19.dp))
                    Text("  Install / restore all", maxLines = 1, fontWeight = FontWeight.SemiBold)
                }
                FilledTonalButton(
                    onClick = onInstallFromPhone,
                    modifier = Modifier.weight(1f).height(48.dp), shape = RoundedCornerShape(16.dp)
                ) { Text("From phone…", maxLines = 1, fontWeight = FontWeight.SemiBold) }
            } else {
                Button(
                    onClick = { queue(backups.filter { it.id in selected }) },
                    modifier = Modifier.weight(1f).height(48.dp), shape = RoundedCornerShape(16.dp)
                ) { Text("Install ${selected.size} selected", maxLines = 1, fontWeight = FontWeight.SemiBold) }
                OutlinedButton(
                    onClick = onClear,
                    modifier = Modifier.height(48.dp), shape = RoundedCornerShape(16.dp)
                ) { Text("Clear", maxLines = 1) }
            }
        }
        Spacer(Modifier.height(8.dp))
        if (backups.isEmpty()) {
            Column(
                Modifier.fillMaxSize().padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    Modifier.size(76.dp).clip(CircleShape).background(cs.primaryContainer.copy(alpha = 0.6f)),
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Rounded.Save, null, Modifier.size(36.dp), tint = cs.primary) }
                Text("No APK backups yet", fontWeight = FontWeight.SemiBold, fontSize = 16.sp, modifier = Modifier.padding(top = 14.dp))
                Text(
                    "Open an app in the Installed tab and tap Backup, or long-press several apps to back them up together.",
                    color = cs.onSurfaceVariant, fontSize = 13.sp, textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        } else LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp, end = 16.dp, top = 2.dp,
                bottom = padding.calculateBottomPadding() + listBottomExtra
            ),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(backups, key = { it.id }) { f ->
                val isApk = f.name.endsWith(".apk", true)
                val info by produceState<AppInfo?>(null, f.path) {
                    value = if (isApk) withContext(Dispatchers.IO) { AppScanner.archiveInfo(ctx, File(f.path)) } else null
                }
                val parts by produceState(0, f.path) {
                    value = if (!isApk) withContext(Dispatchers.IO) { bundleParts(File(f.path)).size } else 1
                }
                val installed = info?.let { AppScanner.isInstalled(ctx, it.pkg) }
                var menu by remember { mutableStateOf(false) }
                val sel = f.id in selected
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
                        .background(if (sel) cs.primaryContainer.copy(alpha = 0.65f) else cs.surfaceContainerLow)
                        .border(
                            1.dp,
                            if (sel) cs.primary.copy(alpha = 0.5f) else cs.outlineVariant.copy(alpha = 0.45f),
                            RoundedCornerShape(20.dp)
                        )
                        .combinedClickable(
                            onClick = { if (selected.isNotEmpty()) onSelect(f.id) else menu = true },
                            onLongClick = { onSelect(f.id) }
                        )
                        .padding(horizontal = 12.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier.size(56.dp).clip(RoundedCornerShape(16.dp))
                            .background(cs.surfaceContainerHighest.copy(alpha = 0.55f)),
                        contentAlignment = Alignment.Center
                    ) { AppIcon(info?.pkg ?: f.name, if (isApk) f.path else null, 46.dp) }
                    Column(Modifier.weight(1f).padding(start = 13.dp, end = 6.dp)) {
                        Text(info?.label ?: f.name, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            (info?.let { "${it.versionName} (${it.versionCode}) · " }
                                ?: (if (!isApk) "Bundle · $parts APKs · " else "")) + sizeText(f.size),
                            fontSize = 12.5.sp, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                        if (info != null) Text(
                            when {
                                installed == null -> "Not installed"
                                installed < info!!.versionCode -> "Installed (older version)"
                                installed == info!!.versionCode -> "Installed (same version)"
                                else -> "Installed (newer version)"
                            },
                            fontSize = 12.sp, color = cs.primary, fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                    Box {
                        if (sel) Icon(Icons.Rounded.CheckCircle, "Selected", Modifier.size(24.dp), tint = cs.primary)
                        else Icon(Icons.Rounded.ChevronRight, null, Modifier.size(20.dp), tint = cs.onSurfaceVariant.copy(alpha = 0.6f))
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

/** Install queue window: shown from anywhere when APKs are waiting. The full installer
 *  (package detail, split selection, permissions, progress) lives in InstallerScreen.kt. */
@Composable
fun InstallQueueSheet() {
    InstallerSheet()
}
