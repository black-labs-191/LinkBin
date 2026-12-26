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
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.SdStorage
import com.blacklabs.linkbin.ui.common.Icon
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.shadow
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

/**
 * Phone care is always a light cream surface (matching the cleaning screen),
 * even when the rest of LinkBin uses a dark look.
 */
private val CleanerLightScheme = lightColorScheme(
    primary = Color(0xFF0B7A75), onPrimary = Color.White,
    primaryContainer = Color(0xFFDFF3E7), onPrimaryContainer = Color(0xFF0A3F39),
    secondary = Color(0xFF2E9E5B), onSecondary = Color.White,
    secondaryContainer = Color(0xFFDFF3E7), onSecondaryContainer = Color(0xFF14532D),
    tertiary = Color(0xFFD9561A), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFE4D3), onTertiaryContainer = Color(0xFF6B2A0B),
    background = Color(0xFFFBF7ED), onBackground = Color(0xFF1B2436),
    surface = Color(0xFFFBF7ED), onSurface = Color(0xFF1B2436),
    surfaceVariant = Color(0xFFF1EBDC), onSurfaceVariant = Color(0xFF55607A),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFFFFDF8),
    surfaceContainer = Color.White, surfaceContainerHigh = Color(0xFFFAF5E9),
    surfaceContainerHighest = Color(0xFFF3EDE0),
    outline = Color(0xFFB9AE97), outlineVariant = Color(0xFFE7DFCE)
)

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

    val parentTypography = MaterialTheme.typography
    val parentShapes = MaterialTheme.shapes
    MaterialTheme(colorScheme = CleanerLightScheme, typography = parentTypography, shapes = parentShapes) {
    Box(
        Modifier.fillMaxSize().background(
            Brush.verticalGradient(listOf(Color(0xFFFFFBF1), Color(0xFFFAF6EC), Color(0xFFEFF6F0)))
        )
    ) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            PageHeader("Phone care", "Manage background activity and storage", onBack = { vm.page = null })
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp)
                    .shadow(3.dp, RoundedCornerShape(50)).clip(RoundedCornerShape(50))
                    .background(Color.White)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(50)).padding(5.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                listOf(0 to ("Hibernate" to Icons.Rounded.Bedtime), 1 to ("Clean cache" to Icons.Rounded.CleaningServices)).forEach { (i, pair) ->
                    val on = tab == i
                    Row(
                        Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(50))
                            .background(if (on) Brush.horizontalGradient(listOf(Color(0xFF2E9E5B), Color(0xFF0B7A75))) else Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent)))
                            .clickable { tab = i },
                        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(pair.second, null, tint = if (on) Color.White else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(19.dp))
                        Text("  " + pair.first, fontWeight = FontWeight.Bold, fontSize = 14.sp,
                            color = if (on) Color.White else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            var explain by remember { mutableStateOf(false) }
            var confirmRun by remember { mutableStateOf(false) }
            if (confirmRun) {
                val chosen = (apps ?: emptyList()).filter { it.first.pkg in picked }
                val totalCache = chosen.sumOf { it.second.coerceAtLeast(0) }
                com.blacklabs.linkbin.ui.common.AlertDialog(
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
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)) {
                item {
                    // ---- phone-care dashboard: storage ring + junk categories ----
                    val allApps = apps.orEmpty()
                    val totalCache = allApps.sumOf { it.second.coerceAtLeast(0) }
                    val pickedCache = allApps.filter { it.first.pkg in picked }.sumOf { it.second.coerceAtLeast(0) }
                    val bigCache = allApps.count { it.second >= 10L * 1024 * 1024 }
                    Column(
                        Modifier.fillMaxWidth().shadow(6.dp, RoundedCornerShape(30.dp)).clip(RoundedCornerShape(30.dp))
                            .background(Brush.linearGradient(listOf(Color.White, Color(0xFFF2FAF3), Color(0xFFFFF6E8))))
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(30.dp))
                            .padding(18.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ToolRing(
                                fraction = if (totalCache > 0) pickedCache.toFloat() / totalCache else 0f,
                                color = Color(0xFF0B7A75),
                                value = if (usage) sizeText(pickedCache) else "${picked.size}",
                                label = if (usage) "selected cache" else "apps selected",
                                size = 124.dp, dark = false
                            )
                            Column(Modifier.weight(1f).padding(start = 16.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                Text(if (tab == 0) "Hibernate apps" else "Clean app cache", color = Color(0xFF1B2436), fontSize = 19.sp, fontWeight = FontWeight.ExtraBold)
                                Text(
                                    when {
                                        apps == null -> "Scanning your apps…"
                                        usage -> sizeText(totalCache) + " of cache across ${allApps.size} apps"
                                        else -> "${allApps.size} apps can be " + if (tab == 0) "put to sleep" else "cleaned"
                                    },
                                    color = Color(0xFF55607A), fontSize = 12.5.sp, lineHeight = 16.sp
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Box(Modifier.clip(RoundedCornerShape(50)).background(Color(0xFFDFF3E7)).padding(horizontal = 9.dp, vertical = 4.dp)) {
                                        Text("${picked.size} selected", color = Color(0xFF0A5C46), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                    Box(Modifier.clip(RoundedCornerShape(50)).background(if (enabled) Color(0xFFDFF3E7) else Color(0xFFFFEFD2)).padding(horizontal = 9.dp, vertical = 4.dp)) {
                                        Text(if (enabled) "Helper on" else "Helper off", color = if (enabled) Color(0xFF0A5C46) else Color(0xFF92580A), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                                Text("Apps are never uninstalled and no app data is erased.",
                                    color = Color(0xFF0B7A75), fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(Modifier.weight(1f).clickable { tab = 1; if (usage) scope = "10 MiB+" }) {
                            ToolStat(Icons.Rounded.DeleteSweep, "Big caches", if (usage) "$bigCache" else "—", "apps 10 MiB+", Color(0xFFF76B15), Modifier.fillMaxWidth())
                        }
                        Box(Modifier.weight(1f).clickable { tab = 0; scope = "All" }) {
                            ToolStat(Icons.Rounded.Bedtime, "Background", "${allApps.size}", "apps", Color(0xFF3D5AFE), Modifier.fillMaxWidth())
                        }
                        Box(Modifier.weight(1f).clickable { scope = "Selected" }) {
                            ToolStat(Icons.Rounded.CheckCircle, "Your list", "${picked.size}", "saved apps", Color(0xFF2E9E5B), Modifier.fillMaxWidth())
                        }
                    }
                    ToolSection(if (tab == 0) "Choose apps to hibernate" else "Choose apps to clean",
                        "Tap an app to select it — nothing happens until you confirm")
                }
                item {
                    if (!enabled) Column(
                        Modifier.fillMaxWidth().padding(vertical = 6.dp).clip(RoundedCornerShape(24.dp))
                            .background(Brush.linearGradient(listOf(Color(0xFFF2A60D).copy(alpha = 0.20f), MaterialTheme.colorScheme.surfaceContainer)))
                            .border(1.dp, Color(0xFFF2A60D).copy(alpha = 0.45f), RoundedCornerShape(24.dp)).padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                ToolIconTile(Icons.Rounded.Info, Color(0xFFF2A60D), 38.dp)
                                Column(Modifier.weight(1f).padding(start = 10.dp)) {
                                    Text("Cleaner helper is off", fontWeight = FontWeight.ExtraBold)
                                    Text("One-time setup lets LinkBin tap the buttons for you.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            TextButton({ explain = !explain }) {
                                Text(if (explain) "Hide setup instructions" else "Show setup", fontWeight = FontWeight.Bold)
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
                        ToolCard(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                ToolIconTile(Icons.Rounded.CheckCircle, Color(0xFF2E9E5B), 34.dp)
                                Text("  Last run", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                            }
                            AutoService.lastResults.forEach {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.CheckCircle, null, tint = Color(0xFF2E9E5B), modifier = Modifier.size(15.dp))
                                    Text("  $it", fontSize = 13.sp)
                                }
                            }
                        }
                    }
                    ToolSearch(search, { search = it }, "Find app or package", Modifier.padding(top = 4.dp))
                }
                if (list == null) item {
                    Column(Modifier.fillMaxWidth().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator()
                        Text("Scanning your apps…", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else if (list.isEmpty()) item {
                    ToolEmpty(Icons.Rounded.CleaningServices, "No matching apps",
                        "Try another search, or pick a different filter above.", Color(0xFF2E9E5B), Modifier.padding(top = 8.dp))
                }
                items(list.orEmpty(), key = { it.first.pkg }) { (app, cache) ->
                    val icon by produceState<ImageBitmap?>(AppIcons.cached(app.pkg), app.pkg) { if (value == null) value = AppIcons.load(ctx, app.pkg) }
                    val on = app.pkg in picked
                    val cacheColor = when {
                        cache >= 100L * 1024 * 1024 -> Color(0xFFE5484D)
                        cache >= 10L * 1024 * 1024 -> Color(0xFFF76B15)
                        else -> Color(0xFF2E9E5B)
                    }
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 4.dp).shadow(2.dp, RoundedCornerShape(20.dp)).clip(RoundedCornerShape(20.dp))
                            .background(if (on) Color(0xFFE7F6EC) else Color.White)
                            .border(1.dp, if (on) Color(0xFF2E9E5B).copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(20.dp))
                            .clickable { picked = if (on) picked - app.pkg else picked + app.pkg }
                            .padding(horizontal = 10.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier.size(26.dp).clip(CircleShape)
                                .background(if (on) Color(0xFF2E9E5B) else MaterialTheme.colorScheme.surfaceContainerHigh)
                                .border(1.5.dp, if (on) Color(0xFF2E9E5B) else MaterialTheme.colorScheme.outline, CircleShape)
                                .clickable { picked = if (on) picked - app.pkg else picked + app.pkg },
                            contentAlignment = Alignment.Center
                        ) {
                            if (on) Icon(Icons.Rounded.CheckCircle, "Selected", tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                        Box(Modifier.padding(start = 10.dp).size(44.dp).clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh), contentAlignment = Alignment.Center) {
                            Text(app.label.take(1).uppercase(), fontWeight = FontWeight.ExtraBold, color = toolColorFor(app.label))
                            icon?.let { Image(it, null, Modifier.fillMaxSize()) }
                        }
                        Column(Modifier.weight(1f).padding(horizontal = 11.dp)) {
                            Text(app.label, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Bold, fontSize = 14.5.sp)
                            Text(app.pkg, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (cache >= 0) Box(Modifier.clip(RoundedCornerShape(50)).background(cacheColor.copy(alpha = 0.14f)).padding(horizontal = 9.dp, vertical = 4.dp)) {
                            Text(sizeText(cache), fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = cacheColor)
                        }
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth().background(Color.White)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = { prefs.saveCustom("cleaner.list", picked.joinToString(",")); vm.say("Saved as your list") },
                    modifier = Modifier.weight(1f).height(54.dp), shape = RoundedCornerShape(18.dp)
                ) { Icon(Icons.Rounded.Save, null, modifier = Modifier.size(18.dp)); Text("  Save list", fontWeight = FontWeight.Bold) }
                Box(Modifier.weight(1.4f)) {
                    ToolGradientButton(
                        text = if (tab == 0) "Hibernate ${picked.size} apps" else "Clean ${picked.size} apps",
                        icon = if (tab == 0) Icons.Rounded.Bedtime else Icons.Rounded.CleaningServices,
                        color = Color(0xFF2E9E5B), color2 = Color(0xFF0B7A75),
                        enabled = picked.isNotEmpty()
                    ) { confirmRun = true }
                }
            }
        }
    }
    }
}
