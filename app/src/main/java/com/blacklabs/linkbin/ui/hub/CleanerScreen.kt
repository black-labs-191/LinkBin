package com.blacklabs.linkbin.ui.hub

import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Process
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.blacklabs.linkbin.VaultViewModel
import com.blacklabs.linkbin.apps.AppIcons
import com.blacklabs.linkbin.apps.AppInfo
import com.blacklabs.linkbin.apps.AppScanner
import com.blacklabs.linkbin.cleaner.AutoService
import com.blacklabs.linkbin.ui.common.sizeText
import com.blacklabs.linkbin.ui.settings.PageHeader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Cache sizes need "Usage access" (Android 8+). */
private fun hasUsageAccess(ctx: Context): Boolean = try {
    val ops = ctx.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
    @Suppress("DEPRECATION")
    ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName) == AppOpsManager.MODE_ALLOWED
} catch (e: Exception) { false }

private fun cacheOf(ctx: Context, pkg: String): Long = try {
    if (Build.VERSION.SDK_INT >= 26) {
        val ssm = ctx.getSystemService(Context.STORAGE_STATS_SERVICE) as android.app.usage.StorageStatsManager
        ssm.queryStatsForPackage(android.os.storage.StorageManager.UUID_DEFAULT, pkg, android.os.Process.myUserHandle()).cacheBytes
    } else -1L
} catch (e: Exception) { -1L }

/** Cleaner & hibernator: force-stop apps and clear app caches, one by one, behind a loading screen. */
@Composable
fun CleanerScreen(vm: VaultViewModel) {
    val ctx = LocalContext.current
    val prefs = vm.prefs
    var tab by remember { mutableIntStateOf(0) }
    var refresh by remember { mutableIntStateOf(0) }
    var enabled by remember { mutableStateOf(AutoService.isEnabled(ctx)) }
    var usage by remember { mutableStateOf(hasUsageAccess(ctx)) }
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(owner) {
        owner.lifecycle.currentStateFlow.collect { st ->
            if (st == androidx.lifecycle.Lifecycle.State.RESUMED) { enabled = AutoService.isEnabled(ctx); usage = hasUsageAccess(ctx); refresh++ }
        }
    }
    val apps by produceState<List<Pair<AppInfo, Long>>?>(null, refresh, usage) {
        value = withContext(Dispatchers.IO) {
            AppScanner.list(ctx).filter { !it.system && it.pkg != ctx.packageName && it.enabled }
                .map { it to (if (usage) cacheOf(ctx, it.pkg) else -1L) }
                .sortedWith(compareByDescending<Pair<AppInfo, Long>> { it.second }.thenBy { it.first.label.lowercase() })
        }
    }
    val saved = prefs.custom("cleaner.list", "").split(',').filter { it.isNotBlank() }.toSet()
    var picked by remember { mutableStateOf(saved) }
    var search by remember { mutableStateOf("") }
    var scope by remember { mutableStateOf("All") }
    val list = remember(apps, search, scope, picked) { apps?.filter { (app, bytes) ->
        (app.label.contains(search.trim(), true) || app.pkg.contains(search.trim(), true)) &&
            when (scope) { "Selected" -> app.pkg in picked; "10 MiB+" -> bytes >= 10L * 1024 * 1024; else -> true }
    } }
    BackHandler { vm.page = null }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            PageHeader("Phone care", "Manage background activity and storage", onBack = { vm.page = null })
            TabRow(selectedTabIndex = tab) {
                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Hibernate") })
                Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Clean cache") })
            }
            var explain by remember { mutableStateOf(false) }
            var confirmRun by remember { mutableStateOf(false) }
            if (confirmRun) {
                val chosen = (apps ?: emptyList()).filter { it.first.pkg in picked }
                val totalCache = chosen.sumOf { it.second.coerceAtLeast(0) }
                androidx.compose.material3.AlertDialog(
                    onDismissRequest = { confirmRun = false },
                    title = { Text(if (tab == 0) "Hibernate ${chosen.size} apps?" else "Clean cache of ${chosen.size} apps?") },
                    text = {
                        Column {
                            Text(
                                if (tab == 0) "LinkBin will open each app's info page and tap Force stop. Apps stay installed; they just stop running until you open them again."
                                else "LinkBin will open each app's Storage page and tap Clear cache" +
                                    (if (usage) " (about " + sizeText(totalCache) + " in total)" else "") +
                                    ". Nothing is uninstalled and no app data is erased. If an app's page doesn't show a Clear cache button, that app is skipped."
                            )
                            chosen.take(8).forEach { Text("• " + it.first.label, fontSize = 13.sp) }
                            if (chosen.size > 8) Text("• and ${chosen.size - 8} more", fontSize = 13.sp)
                        }
                    },
                    confirmButton = {
                        Button(onClick = {
                            confirmRun = false
                            prefs.saveCustom("cleaner.list", picked.joinToString(","))
                            val list = chosen.map { it.first.pkg to it.first.label }
                            if (!AutoService.isEnabled(ctx) || !AutoService.start(ctx, if (tab == 0) AutoService.Mode.STOP else AutoService.Mode.CACHE, list)) {
                                vm.say("Turn on the LinkBin Cleaner helper first"); AutoService.openSettings(ctx)
                            }
                        }) { Text(if (tab == 0) "Hibernate" else "Clean cache") }
                    },
                    dismissButton = { TextButton(onClick = { confirmRun = false }) { Text("Cancel") } }
                )
            }
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(horizontal = 12.dp)) {
                item {
                    if (!enabled) Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                        Column(Modifier.padding(horizontal = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            TextButton({ explain = !explain }) {
                                Text(if (explain) "Hide setup instructions" else "Cleaner helper is off · Show setup", fontWeight = FontWeight.Bold)
                            }
                            if (explain) {
                                Text(
                                    "Android only lets an app stop other apps or clear their cache through Accessibility. LinkBin then opens each app's page and taps the buttons for you, behind a loading screen. " +
                                        "On Android 13+: if the switch is greyed out, open Settings → Apps → LinkBin → ⋮ → \"Allow restricted settings\" first.",
                                    fontSize = 13.sp
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = { AutoService.openSettings(ctx) }) { Text("Open Accessibility") }
                                    OutlinedButton(onClick = {
                                        try { ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:" + ctx.packageName))) } catch (_: Exception) { }
                                    }) { Text("LinkBin app info") }
                                }
                            }
                        }
                    }
                    if (tab == 1 && !usage && Build.VERSION.SDK_INT >= 26) TextButton(onClick = {
                        try { ctx.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) } catch (_: Exception) { }
                    }, modifier = Modifier.padding(horizontal = 8.dp)) { Text("Allow Usage access to see each app's cache size") }
                    val cache = apps.orEmpty().filter { it.first.pkg in picked }.sumOf { it.second.coerceAtLeast(0) }
                    com.blacklabs.linkbin.ui.common.ToolControls("${picked.size} selected" + if (usage) " · " + sizeText(cache) else "",
                        listOf("All", "Selected") + if (usage) listOf("10 MiB+") else emptyList(), scope) { scope = it }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { picked = picked + list.orEmpty().map { it.first.pkg } }) { Text("All shown") }
                        TextButton(onClick = { picked = emptySet() }) { Text("None") }
                        TextButton(onClick = {
                            val own = java.io.File(ctx.cacheDir.path)
                            val before = own.walkBottomUp().filter { it.isFile }.sumOf { it.length() }
                            own.listFiles()?.forEach { it.deleteRecursively() }
                            vm.say("LinkBin's own cache cleared: " + sizeText(before))
                        }) { Text("Clean LinkBin") }
                    }
                    if (AutoService.lastResults.isNotEmpty()) {
                        Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text("Last run", fontWeight = FontWeight.Bold)
                                AutoService.lastResults.forEach { Text(it, fontSize = 13.sp) }
                            }
                        }
                    }
                    androidx.compose.material3.OutlinedTextField(search, { search = it }, Modifier.fillMaxWidth(), singleLine = true,
                        label = { Text("Find app or package") }, trailingIcon = { if (search.isNotEmpty()) TextButton({ search = "" }) { Text("Clear") } })
                }
                if (list == null) item {
                    Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                } else if (list.isEmpty()) item {
                    Text("No matching apps", Modifier.padding(16.dp))
                }
                items(list.orEmpty(), key = { it.first.pkg }) { (app, cache) ->
                    val icon by produceState<ImageBitmap?>(AppIcons.cached(app.pkg), app.pkg) { if (value == null) value = AppIcons.load(ctx, app.pkg) }
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(RoundedCornerShape(14.dp)).background(if (app.pkg in picked) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface).clickable { picked = if (app.pkg in picked) picked - app.pkg else picked + app.pkg }.padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(checked = app.pkg in picked, onCheckedChange = { picked = if (it) picked + app.pkg else picked - app.pkg })
                        Box(Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surfaceContainer)) {
                            icon?.let { Image(it, null, Modifier.fillMaxSize()) }
                        }
                        Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                            Text(app.label, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
                            Text(if (cache >= 0) "Cache " + sizeText(cache) else app.pkg, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = { prefs.saveCustom("cleaner.list", picked.joinToString(",")); vm.say("Saved as your list") }, modifier = Modifier.weight(1f)) { Text("Save list") }
                Button(
                    onClick = { confirmRun = true },
                    enabled = picked.isNotEmpty(), modifier = Modifier.weight(1.4f).height(50.dp)
                ) { Text(if (tab == 0) "Hibernate ${picked.size}" else "Clean ${picked.size}") }
            }
        }
    }
}
