package com.blacklabs.linkbin.ui.hub

import com.blacklabs.linkbin.ui.common.ToolPill
import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Button
import com.blacklabs.linkbin.ui.common.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.blacklabs.linkbin.VaultViewModel
import com.blacklabs.linkbin.net.NetInfo
import com.blacklabs.linkbin.net.SpeedResult
import com.blacklabs.linkbin.net.SpeedServer
import com.blacklabs.linkbin.net.SpeedTest
import com.blacklabs.linkbin.ui.settings.PageHeader
import com.blacklabs.linkbin.ui.theme.LocalLook
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.cos
import kotlin.math.sin

private val Scale = listOf(0f, 1f, 5f, 10f, 20f, 30f, 50f, 75f, 100f, 250f, 500f, 1000f)
private fun gaugeFrac(mbps: Float): Float {
    if (mbps <= 0f) return 0f
    for (i in 1 until Scale.size) if (mbps <= Scale[i]) return ((i - 1) + (mbps - Scale[i - 1]) / (Scale[i] - Scale[i - 1])) / (Scale.size - 1)
    return 1f
}

private fun fmt(mbps: Double, unit: String): Pair<String, String> = when (unit) {
    "MB/s" -> "%.2f".format(mbps / 8) to "MB/s"
    "Kbps" -> "%.0f".format(mbps * 1000) to "Kbps"
    else -> (if (mbps >= 100) "%.0f".format(mbps) else "%.1f".format(mbps)) to "Mbps"
}

private fun mb(b: Long) = if (b >= 1_000_000_000) "%.2f GB".format(b / 1e9) else "%.1f MB".format(b / 1e6)

/** Speed test with Default, Custom and Compare modes, plus network info, live signal and network tools. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NetworkScreen(vm: VaultViewModel) {
    val ctx = LocalContext.current
    val prefs = vm.prefs
    var tab by remember { mutableIntStateOf(0) }
    val shellBack = com.blacklabs.linkbin.ui.nav.LocalShellBack.current
    com.blacklabs.linkbin.InnerBackHandler(tab != 0) { tab = 0 }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            PageHeader("Network lab", NetInfo.type(ctx) + (if (NetInfo.type(ctx) == "Mobile data") " · " + NetInfo.mobileGen(ctx) else ""), onBack = { if (tab != 0) tab = 0 else shellBack?.invoke() })
            ScrollableTabRow(selectedTabIndex = tab, edgePadding = 12.dp) {
                listOf("Speed test", "Network", "Signal", "Tools", "History").forEachIndexed { i, t -> Tab(selected = tab == i, onClick = { tab = i }, text = { Text(t) }) }
            }
            when (tab) {
                0 -> SpeedTab(vm)
                1 -> InfoTab(vm)
                2 -> SignalTab(vm)
                3 -> ToolsTab(vm)
                else -> HistoryTab(vm)
            }
        }
    }
}

// ---------------------------------------------------------------- speed test

private object NetHistory {
    fun load(vm: VaultViewModel): List<SpeedResult> = try {
        val a = JSONArray(vm.prefs.custom("net.history", "[]"))
        (0 until a.length()).map { a.getJSONObject(it) }.map {
            SpeedResult(it.optLong("t"), it.optString("s"), it.optString("n"), it.optDouble("p"), it.optDouble("j"), it.optInt("l"), it.optDouble("d"), it.optDouble("u").takeIf { value -> value.isFinite() }, it.optLong("b"))
        }
    } catch (e: Exception) { emptyList() }

    fun add(vm: VaultViewModel, r: SpeedResult) {
        val a = JSONArray()
        (listOf(r) + load(vm)).take(50).forEach {
            a.put(JSONObject().put("t", it.time).put("s", it.server).put("n", it.network).put("p", it.pingMs).put("j", it.jitterMs).put("l", it.lossPct).put("d", it.downMbps).put("u", it.upMbps).put("b", it.usedBytes))
        }
        vm.prefs.saveCustom("net.history", a.toString())
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SpeedTab(vm: VaultViewModel) {
    val ctx = LocalContext.current
    val prefs = vm.prefs
    val look = LocalLook.current
    val scope = rememberCoroutineScope()
    var mode by remember { mutableStateOf(prefs.custom("net.mode", "default")) }
    val unit = prefs.custom("net.unit", "Mbps")
    // custom settings
    var serverId by remember { mutableStateOf(prefs.custom("net.server", "auto")) }
    var customUrl by remember { mutableStateOf(prefs.custom("net.url", "")) }
    var downMb by remember { mutableIntStateOf(prefs.custom("net.down", "50").toIntOrNull() ?: 50) }
    var upMb by remember { mutableIntStateOf(prefs.custom("net.up", "10").toIntOrNull() ?: 10) }
    var streams by remember { mutableFloatStateOf(prefs.custom("net.streams", "4").toFloatOrNull() ?: 4f) }
    var secs by remember { mutableFloatStateOf(prefs.custom("net.secs", "12").toFloatOrNull() ?: 12f) }
    var pings by remember { mutableFloatStateOf(prefs.custom("net.pings", "10").toFloatOrNull() ?: 10f) }
    var doUp by remember { mutableStateOf(prefs.custom("net.doUp", "1") == "1") }
    var tickMs by remember { mutableStateOf(prefs.custom("net.tick", "700").toLongOrNull() ?: 700L) }
    var compareIds by remember { mutableStateOf(prefs.custom("net.compare", "cf,hz-sin,lw-sg,hz-nbg,ovh,hz-ash").split(',').toSet()) }
    fun saveSettings() {
        prefs.saveCustom("net.server", serverId); prefs.saveCustom("net.url", customUrl); prefs.saveCustom("net.down", "$downMb"); prefs.saveCustom("net.up", "$upMb")
        prefs.saveCustom("net.streams", "${streams.toInt()}"); prefs.saveCustom("net.secs", "${secs.toInt()}"); prefs.saveCustom("net.pings", "${pings.toInt()}")
        prefs.saveCustom("net.doUp", if (doUp) "1" else "0"); prefs.saveCustom("net.tick", "$tickMs"); prefs.saveCustom("net.compare", compareIds.joinToString(","))
    }
    // run state
    var phase by remember { mutableStateOf("") }          // "", ping, down, up, done, compare
    var live by remember { mutableFloatStateOf(0f) }
    var progress by remember { mutableFloatStateOf(0f) }
    var server by remember { mutableStateOf<SpeedServer?>(null) }
    var ping by remember { mutableStateOf<Double?>(null) }
    var jitter by remember { mutableStateOf<Double?>(null) }
    var loss by remember { mutableStateOf<Int?>(null) }
    var down by remember { mutableStateOf<Double?>(null) }
    var up by remember { mutableStateOf<Double?>(null) }
    var used by remember { mutableStateOf(0L) }
    val samples = remember { mutableStateListOf<Float>() }
    val upSamples = remember { mutableStateListOf<Float>() }
    val pingTable = remember { mutableStateListOf<Pair<SpeedServer, Double>>() }
    val compare = remember { mutableStateListOf<Triple<SpeedServer, Double, Double>>() }   // server, ping, down
    var job by remember { mutableStateOf<Job?>(null) }
    var busy by remember { mutableStateOf(false) }
    var where by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    LaunchedEffect(Unit) { where = SpeedTest.whereAmI() }
    val running = busy

    fun start() {
        saveSettings()
        busy = true
        job = scope.launch {
            server = null; ping = null; jitter = null; loss = null; down = null; up = null; used = 0; samples.clear(); upSamples.clear(); pingTable.clear(); compare.clear(); live = 0f; progress = 0f
            if (mode == "compare") {
                phase = "compare"
                val list = SpeedTest.servers.filter { it.id in compareIds }
                list.forEachIndexed { i, s ->
                    server = s
                    val p = SpeedTest.ping(s, 4); val ok = p.filter { it >= 0 }
                    val (d, b) = SpeedTest.download(s, 15_000_000, 3, 6, tickMs) { v, pr -> live = v.toFloat(); progress = (i + pr) / list.size }
                    used += b
                    compare.add(Triple(s, if (ok.isEmpty()) -1.0 else ok.average(), d))
                }
                phase = "done"; live = 0f; return@launch
            }
            // 1) pick server and ping
            phase = "ping"
            val pickAuto = mode == "quick" || mode == "default" || serverId == "auto"
            val s: SpeedServer = if (mode == "custom" && serverId == "url" && customUrl.isNotBlank()) SpeedTest.custom(customUrl)
            else if (!pickAuto) SpeedTest.servers.firstOrNull { it.id == serverId } ?: SpeedTest.servers[0]
            else {
                val cands = SpeedTest.servers.filter { it.id in setOf("cf", "hz-sin", "lw-sg", "hz-nbg", "ovh", "lw-nl") }
                cands.forEach { c -> val p = SpeedTest.ping(c, 2).filter { it >= 0 }; pingTable.add(c to (if (p.isEmpty()) 9999.0 else p.min())) }
                pingTable.sortBy { it.second }
                pingTable.first().first
            }
            server = s
            val n = if (mode == "custom") pings.toInt() else 10
            val p = SpeedTest.ping(s, n)
            val ok = p.filter { it >= 0 }
            ping = if (ok.isEmpty()) null else ok.sorted().take((ok.size * 0.8).toInt().coerceAtLeast(1)).average()
            jitter = SpeedTest.jitter(p); loss = if (p.isEmpty()) 0 else (p.count { it < 0 } * 100 / p.size)
            if (ok.isEmpty()) { phase = "done"; vm.say("This server didn't answer. Try another one."); return@launch }
            // 2) download
            phase = "down"; progress = 0f
            val dBytes = when (mode) { "quick" -> 5_000_000L; "custom" -> downMb * 1_000_000L; else -> 40_000_000L }
            val (d, db) = SpeedTest.download(s, dBytes, when (mode) { "quick" -> 1; "custom" -> streams.toInt(); else -> 4 }, if (mode == "custom") secs.toInt() else 12, tickMs) { v, pr -> live = v.toFloat(); progress = pr; samples.add(v.toFloat()) }
            down = d; used += db
            // 3) upload
            if (mode == "default" || (mode == "custom" && doUp)) {
                phase = "up"; progress = 0f; live = 0f
                val uBytes = if (mode == "custom") upMb * 1_000_000L else 15_000_000L
                val (u, ub) = SpeedTest.upload(s, uBytes, if (mode == "custom") streams.toInt().coerceAtMost(4) else 3, if (mode == "custom") secs.toInt() else 10, tickMs) { v, pr -> live = v.toFloat(); progress = pr; upSamples.add(v.toFloat()) }
                up = u; used += ub
            }
            phase = "done"; live = 0f
            val net = NetInfo.type(ctx) + if (NetInfo.type(ctx) == "Mobile data") " " + NetInfo.mobileGen(ctx) else ""
            NetHistory.add(vm, SpeedResult(System.currentTimeMillis(), s.name + " · " + s.place, net, ping ?: 0.0, jitter ?: 0.0, loss ?: 0, down ?: 0.0, up, used))
            com.blacklabs.linkbin.notify.Inbox.add(ctx, "network", "Speed test: ↓ ${fmt(down ?: 0.0, unit).first}${up?.let { " ↑ " + fmt(it, unit).first }.orEmpty()} ${fmt(0.0, unit).second}", "${s.name} · ping ${"%.0f".format(ping ?: 0.0)} ms · $net", "page:NETWORK")
        }.also { j -> j.invokeOnCompletion { busy = false } }
    }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("default" to "Full test", "quick" to "Data saver", "custom" to "Custom", "compare" to "Compare servers").forEach { (k, l) ->
                    ToolPill(selected = mode == k, onClick = { if (!running) { mode = k; prefs.saveCustom("net.mode", k) } }, label = { Text(l) })
                }
            }
        }
        item {
            Text(
                when (mode) {
                    "quick" -> "5 MB download target · One connection · No upload"
                    "default" -> "Automatic server · 40 MB down · 15 MB up"
                    "custom" -> "Your server, data size, connections and time. Settings are below."
                    else -> "Tests every server you tick below and ranks them by speed."
                }, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        // gauge: the number sits in the middle, the pointer rides on the ring, so nothing overlaps
        item {
            val shownTarget = when (phase) { "down", "up", "compare" -> live; "done" -> (down ?: 0.0).toFloat(); else -> 0f }
            val shown by animateFloatAsState(shownTarget, tween(tickMs.toInt().coerceIn(300, 1200)), label = "num")
            val col = if (phase == "up") Color(0xFFFFBA73) else Color(0xFF56E5CE)
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(32.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF142F52), Color(0xFF081426), Color(0xFF0B3B42))))
                .drawBehindDecor()
                .padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(34.dp).clip(RoundedCornerShape(11.dp)).background(col.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Speed, null, tint = col, modifier = Modifier.size(19.dp))
                    }
                    Column(Modifier.weight(1f).padding(start = 10.dp)) {
                        Text(server?.name ?: "Speed test", color = Color.White, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                        Text(server?.place ?: "Best server picked for you", color = Color(0xFFB7D6EC), fontSize = 11.5.sp, maxLines = 1)
                    }
                    Box(Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.10f)).padding(horizontal = 10.dp, vertical = 5.dp)) {
                        Text(mb(used) + " used", color = col, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                    }
                }
                val compactGauge = androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp < 700
                Box(Modifier.widthIn(max = if (compactGauge) 234.dp else 320.dp).fillMaxWidth().aspectRatio(1f), contentAlignment = Alignment.Center) {
                    Gauge(if (phase == "down" || phase == "up" || phase == "compare") live else if (phase == "done") (down ?: 0.0).toFloat() else 0f, col, Color(0xFF88A6FF), tickMs, Modifier.fillMaxSize())
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        val (num, u) = fmt(shown.toDouble(), unit)
                        Text(
                            if (phase == "ping") "…" else num, fontSize = if (compactGauge || num.length > 5) 32.sp else 50.sp, fontWeight = FontWeight.ExtraBold,
                            color = Color.White, style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum"), maxLines = 1
                        )
                        Text(u, color = Color(0xFFB7D6EC), fontSize = 15.sp)
                        Row(
                            Modifier.padding(top = 8.dp).clip(RoundedCornerShape(12.dp)).background(col.copy(alpha = 0.14f)).padding(horizontal = 12.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (running) Box(Modifier.size(8.dp).clip(CircleShape).background(col))
                            Text(
                                when (phase) { "ping" -> " Pinging…"; "down" -> " ↓ Download"; "up" -> " ↑ Upload"; "compare" -> " Comparing…"; "done" -> "✓ Test done"; else -> "Ready" },
                                fontWeight = FontWeight.Bold, color = col, fontSize = 13.sp, maxLines = 1
                            )
                        }
                    }
                }
                if (phase == "done" && (down ?: 0.0) > 0) {
                    val seconds = kotlin.math.ceil(8000.0 / down!!).toLong()
                    Text("1 GB at this speed · ${seconds / 60}m ${seconds % 60}s", color = Color.White,
                        modifier = Modifier.padding(bottom = 10.dp), fontSize = 14.sp)
                }
                GoButton(phase == "done", running, Modifier.padding(top = 4.dp)) {
                    if (running) { job?.cancel(); phase = "done"; live = 0f } else start()
                }
            }
        }
        if (running) item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(when (phase) { "ping" -> "Finding the fastest server…"; "down" -> "Measuring download…"; "up" -> "Measuring upload…"; else -> "Comparing servers…" },
                        Modifier.weight(1f), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text("${(progress * 100).toInt()}%", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
                }
                LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)))
            }
        }
        // results
        if (mode != "compare") item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp), maxItemsInEachRow = 3) {
                Stat("Ping", ping?.let { "%.0f".format(it) } ?: "—", "ms", Icons.Rounded.NetworkPing, Color(0xFF0BA5C4), Modifier.weight(1f))
                Stat("Jitter", jitter?.let { "%.1f".format(it) } ?: "—", "ms", Icons.Rounded.Timeline, Color(0xFF8259DC), Modifier.weight(1f))
                Stat("Loss", loss?.let { "$it" } ?: "—", "%", Icons.Rounded.SignalCellularConnectedNoInternet4Bar, Color(0xFFE5484D), Modifier.weight(1f))
                Stat("Download", down?.let { fmt(it, unit).first } ?: "—", fmt(0.0, unit).second, Icons.Rounded.Download, look.accent, Modifier.weight(1f))
                Stat("Upload", up?.let { fmt(it, unit).first } ?: "—", fmt(0.0, unit).second, Icons.Rounded.Upload, look.accent2, Modifier.weight(1f))
                Stat("Data used", if (used > 0) mb(used).substringBefore(' ') else "—", if (used >= 1_000_000_000) "GB" else "MB", Icons.Rounded.DataUsage, Color(0xFFF2A60D), Modifier.weight(1f))
            }
        }
        if (samples.size > 2) item { SpeedGraph(samples, upSamples, look.accent, look.accent2) }
        if (down != null && phase == "done") item { Verdict(down ?: 0.0, ping ?: 0.0) }
        server?.let { s ->
            item {
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(MaterialTheme.colorScheme.surfaceContainer).border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f), RoundedCornerShape(22.dp)).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(46.dp).clip(RoundedCornerShape(15.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh), contentAlignment = Alignment.Center) { Text(s.flag, fontSize = 23.sp) }
                    Column(Modifier.weight(1f).padding(start = 10.dp)) {
                        Text(s.name, fontWeight = FontWeight.SemiBold); Text(s.place + if (s.id == "cf" && where["colo"] != null) " (${where["colo"]})" else "", fontSize = 12.sp)
                    }
                    where["ip"]?.let { Text("Your IP\n$it", fontSize = 11.sp, textAlign = TextAlign.End) }
                }
            }
        }
        if (pingTable.isNotEmpty() && mode == "default") item {
            ToolCard(Modifier.fillMaxWidth()) {
                Text("Servers checked", fontWeight = FontWeight.ExtraBold)
                pingTable.forEach { (s, p) -> Row { Text("${s.flag} ${s.name} · ${s.place}", Modifier.weight(1f), fontSize = 13.sp); Text(if (p >= 9999) "no answer" else "%.0f ms".format(p), fontSize = 13.sp) } }
            }
        }
        if (compare.isNotEmpty()) {
            item { Text("Results (fastest first)", fontWeight = FontWeight.Bold) }
            val best = compare.maxOf { it.third }.coerceAtLeast(0.1)
            items(compare.sortedByDescending { it.third }, key = { it.first.id }) { (s, p, d) ->
                ToolCard(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(42.dp).clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh), contentAlignment = Alignment.Center) { Text(s.flag, fontSize = 21.sp) }
                        Column(Modifier.weight(1f).padding(start = 8.dp)) { Text(s.name, fontWeight = FontWeight.SemiBold); Text(s.place, fontSize = 12.sp) }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(fmt(d, unit).let { "${it.first} ${it.second}" }, fontWeight = FontWeight.Bold)
                            Text(if (p < 0) "no ping" else "ping %.0f ms".format(p), fontSize = 12.sp)
                        }
                    }
                    LinearProgressIndicator(progress = { (d / best).toFloat() }, modifier = Modifier.fillMaxWidth().padding(top = 6.dp).height(6.dp).clip(RoundedCornerShape(3.dp)))
                }
            }
        }
        // settings
        if (mode == "custom" || mode == "compare") item {
            ToolCard(Modifier.fillMaxWidth()) {
                Text(if (mode == "custom") "Server" else "Servers to compare", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                if (mode == "custom") Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ToolPill(selected = serverId == "auto", onClick = { serverId = "auto" }, label = { Text("Best (auto)") })
                    ToolPill(selected = serverId == "url", onClick = { serverId = "url" }, label = { Text("My own URL") })
                }
                SpeedTest.servers.forEach { s ->
                    val on = if (mode == "custom") serverId == s.id else s.id in compareIds
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(if (on) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                        .clickable { if (mode == "custom") serverId = s.id else compareIds = if (on) compareIds - s.id else compareIds + s.id }.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(s.flag); Text("  ${s.name} · ${s.place}", Modifier.weight(1f), fontSize = 14.sp)
                        if (on) Icon(Icons.Rounded.CheckCircle, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    }
                }
                if (mode == "custom") {
                    if (serverId == "url") OutlinedTextField(customUrl, { customUrl = it }, singleLine = true, label = { Text("Link to a big file (https://…)") }, modifier = Modifier.fillMaxWidth())
                    Text("Download size: $downMb MB", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) { listOf(5, 10, 25, 50, 100, 250, 500, 1000).forEach { v -> ToolPill(selected = downMb == v, onClick = { downMb = v }, label = { Text(if (v >= 1000) "1 GB" else "$v MB") }) } }
                    Row(verticalAlignment = Alignment.CenterVertically) { Text("Test upload too", Modifier.weight(1f), fontWeight = FontWeight.SemiBold); Switch(doUp, { doUp = it }) }
                    if (doUp) {
                        Text("Upload size: $upMb MB (sent to Cloudflare)", fontSize = 13.sp)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) { listOf(1, 5, 10, 25, 50, 100).forEach { v -> ToolPill(selected = upMb == v, onClick = { upMb = v }, label = { Text("$v MB") }) } }
                    }
                    Text("Connections at once: ${streams.toInt()}", fontSize = 13.sp); Slider(streams, { streams = it }, valueRange = 1f..8f, steps = 6)
                    Text("Stop each part after: ${secs.toInt()} s", fontSize = 13.sp); Slider(secs, { secs = it }, valueRange = 5f..60f)
                    Text("Ping tries: ${pings.toInt()}", fontSize = 13.sp); Slider(pings, { pings = it }, valueRange = 3f..30f)
                    Text("How often the number updates", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(300L to "Fast · 0.3 s", 700L to "Smooth · 0.7 s", 1000L to "Calm · 1 s", 2000L to "Slow · 2 s").forEach { (v, l) ->
                            ToolPill(selected = tickMs == v, onClick = { tickMs = v; prefs.saveCustom("net.tick", "$v") }, label = { Text(l) })
                        }
                    }
                }
                Text("Show speed in", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { listOf("Mbps", "MB/s", "Kbps").forEach { u -> ToolPill(selected = unit == u, onClick = { prefs.saveCustom("net.unit", u) }, label = { Text(u) }) } }
                Text("A test uses real data. On mobile data, 1 GB tests cost 1 GB of your package.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        item { Spacer(Modifier.height(40.dp)) }
    }
}

@Composable
private fun GoButton(again: Boolean, running: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val pulse = if (running) {
        val t = rememberInfiniteTransition(label = "pulse")
        val a by t.animateFloat(0.75f, 1f, infiniteRepeatable(tween(650), RepeatMode.Reverse), label = "a")
        a
    } else 1f
    Row(
        modifier.fillMaxWidth().height(56.dp).scale(pulse).clip(RoundedCornerShape(19.dp))
            .background(
                if (running) Brush.horizontalGradient(listOf(Color(0xFFE5484D), Color(0xFFF76B15)))
                else Brush.horizontalGradient(listOf(Color(0xFF2BD9B4), Color(0xFF56B8F5)))
            )
            .clickable(onClick = onClick),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(if (running) Icons.Rounded.Stop else if (again) Icons.Rounded.Refresh else Icons.Rounded.PlayArrow, null,
            tint = Color.White, modifier = Modifier.size(23.dp))
        Text(if (running) "  Stop test" else if (again) "  Test again" else "  Start speed test",
            color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
    }
}

/** Soft decorative rings/glow behind the gauge hero. */
private fun Modifier.drawBehindDecor(): Modifier = this.then(
    Modifier.drawBehind {
        repeat(4) { i ->
            drawCircle(Color.White.copy(alpha = 0.05f), (40 + i * 30).dp.toPx(),
                Offset(size.width, 0f), style = Stroke(2.dp.toPx()))
        }
        drawCircle(Color(0xFF2BD9B4).copy(alpha = 0.13f), 90.dp.toPx(), Offset(size.width * 0.08f, size.height * 1.05f))
        drawCircle(Color(0xFF56B8F5).copy(alpha = 0.11f), 70.dp.toPx(), Offset(size.width * 0.95f, size.height * 0.9f))
    }
)

@Composable
private fun Gauge(mbps: Float, color: Color, color2: Color, tickMs: Long, modifier: Modifier) {
    val frac by animateFloatAsState(gaugeFrac(mbps), tween(tickMs.toInt().coerceIn(300, 1200)), label = "g")
    val track = Color(0xFF264259)
    val labels = Color(0xFFBFDDEE).toArgb()
    val tickCol = Color(0xFF678EA9)
    Canvas(modifier) {
        val stroke = size.minDimension * 0.07f
        val d = size.minDimension - stroke * 2
        val tl = Offset((size.width - d) / 2, (size.height - d) / 2)
        val c = Offset(size.width / 2, size.height / 2); val r = d / 2
        drawArc(track, 135f, 270f, false, tl, Size(d, d), style = Stroke(stroke, cap = StrokeCap.Round))
        if (frac > 0.002f) drawArc(color.copy(alpha = 0.22f), 135f, 270f * frac, false, tl, Size(d, d), style = Stroke(stroke * 1.9f, cap = StrokeCap.Round))
        // minor ticks between the labelled stops
        repeat(55) { i ->
            val a = Math.toRadians(135.0 + 270.0 * i / 54)
            val ca = cos(a).toFloat(); val sa = sin(a).toFloat()
            drawLine(tickCol.copy(alpha = 0.35f),
                Offset(c.x + (r + stroke * 0.85f) * ca, c.y + (r + stroke * 0.85f) * sa),
                Offset(c.x + (r + stroke * 1.15f) * ca, c.y + (r + stroke * 1.15f) * sa), stroke * 0.07f, cap = StrokeCap.Round)
        }
        if (frac > 0.002f) drawArc(
            Brush.sweepGradient(0f to color2, 0.125f to color2, 0.375f to color, 1f to color2, center = c),
            135f, 270f * frac, false, tl, Size(d, d), style = Stroke(stroke, cap = StrokeCap.Round)
        )
        // scale: small ticks and numbers just inside the ring
        val paint = android.graphics.Paint().apply { this.color = labels; textSize = stroke * 0.52f; textAlign = android.graphics.Paint.Align.CENTER; isAntiAlias = true }
        Scale.forEachIndexed { i, v ->
            val a = Math.toRadians(135.0 + 270.0 * i / (Scale.size - 1))
            val ca = cos(a).toFloat(); val sa = sin(a).toFloat()
            drawLine(tickCol, Offset(c.x + (r - stroke * 0.95f) * ca, c.y + (r - stroke * 0.95f) * sa), Offset(c.x + (r - stroke * 1.35f) * ca, c.y + (r - stroke * 1.35f) * sa), stroke * 0.12f, cap = StrokeCap.Round)
            val rr = r - stroke * 2.05f
            drawContext.canvas.nativeCanvas.drawText(if (v >= 1000) "1G" else v.toInt().toString(), c.x + rr * ca, c.y + rr * sa + paint.textSize / 3, paint)
        }
        // pointer: a knob on the ring and a short arrow just inside it (never reaches the number)
        val a = Math.toRadians(135.0 + 270.0 * frac)
        val ca = cos(a).toFloat(); val sa = sin(a).toFloat()
        val knob = Offset(c.x + r * ca, c.y + r * sa)
        drawCircle(Color.White, stroke * 0.62f, knob)
        drawCircle(color, stroke * 0.42f, knob)
        val tip = Offset(c.x + (r - stroke * 0.85f) * ca, c.y + (r - stroke * 0.85f) * sa)
        val base = r - stroke * 2.9f
        val side = Math.toRadians(135.0 + 270.0 * frac + 90)
        val w = stroke * 0.22f
        val bx = c.x + base * ca; val by = c.y + base * sa
        val path = Path().apply {
            moveTo(tip.x, tip.y)
            lineTo(bx + (w * cos(side)).toFloat(), by + (w * sin(side)).toFloat())
            lineTo(bx - (w * cos(side)).toFloat(), by - (w * sin(side)).toFloat()); close()
        }
        if (frac > 0.002f) drawPath(path, color.copy(alpha = 0.85f))
    }
}

@Composable
private fun Stat(label: String, value: String, unit: String, icon: androidx.compose.ui.graphics.vector.ImageVector, color: Color, modifier: Modifier) {
    ToolStat(icon, label, value, unit, color, modifier)
}

@Composable
private fun SpeedGraph(down: List<Float>, up: List<Float>, c1: Color, c2: Color) {
    val grid = MaterialTheme.colorScheme.outlineVariant
    ToolCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ToolIconTile(Icons.Rounded.Timeline, c1, 34.dp)
            Column(Modifier.weight(1f).padding(start = 10.dp)) {
                Text("Live throughput", fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                Text("Peak ↓ ${"%.1f".format(down.maxOrNull() ?: 0f)} Mbps" + if (up.isNotEmpty()) " · ↑ ${"%.1f".format(up.maxOrNull() ?: 0f)} Mbps" else "",
                    fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Box(Modifier.clip(RoundedCornerShape(50)).background(c1.copy(alpha = 0.14f)).padding(horizontal = 9.dp, vertical = 4.dp)) {
                Text("● LIVE", color = c1, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
            }
        }
        Canvas(Modifier.fillMaxWidth().height(110.dp).padding(top = 6.dp)) {
            val max = ((down + up).maxOrNull() ?: 1f).coerceAtLeast(1f)
            repeat(4) { i -> val y = size.height * i / 3; drawLine(grid, Offset(0f, y), Offset(size.width, y), 1f) }
            listOf(down to c1, up to c2).forEach { (list, col) ->
                if (list.size > 1) {
                    val p = Path(); val fill = Path()
                    list.forEachIndexed { i, v ->
                        val x = size.width * i / (list.size - 1); val y = size.height - size.height * (v / max)
                        if (i == 0) { p.moveTo(x, y); fill.moveTo(x, size.height); fill.lineTo(x, y) } else { p.lineTo(x, y); fill.lineTo(x, y) }
                    }
                    fill.lineTo(size.width, size.height); fill.close()
                    drawPath(fill, Brush.verticalGradient(listOf(col.copy(alpha = 0.35f), Color.Transparent)))
                    drawPath(p, col, style = Stroke(4f, cap = StrokeCap.Round))
                    val peakI = list.indices.maxByOrNull { list[it] } ?: 0
                    val px = size.width * peakI / (list.size - 1); val py = size.height - size.height * (list[peakI] / max)
                    drawCircle(Color.White, 9f, Offset(px, py)); drawCircle(col, 6f, Offset(px, py))
                    val lastY = size.height - size.height * (list.last() / max)
                    drawCircle(col.copy(alpha = 0.35f), 11f, Offset(size.width, lastY)); drawCircle(col, 5f, Offset(size.width, lastY))
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
            Box(Modifier.clip(RoundedCornerShape(50)).background(c1.copy(alpha = 0.13f)).padding(horizontal = 10.dp, vertical = 4.dp)) {
                Text("↓ Download", color = c1, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
            if (up.isNotEmpty()) Box(Modifier.clip(RoundedCornerShape(50)).background(c2.copy(alpha = 0.13f)).padding(horizontal = 10.dp, vertical = 4.dp)) {
                Text("↑ Upload", color = c2, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Verdict(down: Double, ping: Double) {
    val good = listOf(
        "Web & WhatsApp" to (down >= 1), "HD video (720p)" to (down >= 5), "Full HD (1080p)" to (down >= 10), "4K video" to (down >= 25),
        "Video calls" to (down >= 3 && ping < 150), "Online games" to (ping < 60 && down >= 5), "Big downloads" to (down >= 50)
    )
    ToolCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ToolIconTile(Icons.Rounded.Verified, Color(0xFF2E9E5B), 34.dp)
            Text("  Good enough for", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 12.dp)) {
            good.forEach { (t, ok) ->
                val c = if (ok) Color(0xFF2E9E5B) else Color(0xFFE5484D)
                Row(
                    Modifier.clip(RoundedCornerShape(50)).background(c.copy(alpha = 0.12f)).padding(horizontal = 11.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(if (ok) Icons.Rounded.CheckCircle else Icons.Rounded.Cancel, null, tint = c, modifier = Modifier.size(15.dp))
                    Text("  $t", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

// ---------------------------------------------------------------- info

@Composable
private fun InfoCard(title: String, icon: androidx.compose.ui.graphics.vector.ImageVector, color: Color, rows: List<NetInfo.Row>, action: (@Composable () -> Unit)? = null) {
    ToolCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ToolIconTile(icon, color, 38.dp)
            Text("  $title", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, modifier = Modifier.weight(1f))
        }
        rows.forEachIndexed { i, r ->
            Row(
                Modifier.fillMaxWidth().padding(top = 7.dp).clip(RoundedCornerShape(13.dp))
                    .background(if (i % 2 == 0) MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.55f) else Color.Transparent)
                    .padding(horizontal = 10.dp, vertical = 7.dp)
            ) {
                Text(r.label, Modifier.width(128.dp), fontSize = 12.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(r.value, Modifier.weight(1f), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        action?.invoke()
    }
}

private fun granted(ctx: Context, p: String) = ContextCompat.checkSelfPermission(ctx, p) == PackageManager.PERMISSION_GRANTED

@Composable
private fun InfoTab(vm: VaultViewModel) {
    val ctx = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { tick++ }
    var where by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    LaunchedEffect(tick) { where = SpeedTest.whereAmI() }
    // Granted in Android Settings instead of the dialog? Re-read on resume
    // so the "needs location / phone access" prompts don't go stale.
    val (loc, _) = com.blacklabs.linkbin.ui.common.rememberSystemSetting {
        granted(ctx, Manifest.permission.ACCESS_FINE_LOCATION)
    }
    val (phone, _) = com.blacklabs.linkbin.ui.common.rememberSystemSetting {
        granted(ctx, Manifest.permission.READ_PHONE_STATE)
    }
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { key(tick) { InfoCard("Connection", Icons.Rounded.Hub, Color(0xFF12857A), NetInfo.connection(ctx)) } }
        item {
            InfoCard("On the internet", Icons.Rounded.Public, Color(0xFF3D5AFE), listOfNotNull(
                where["ip"]?.let { NetInfo.Row("Public IP", it) }, where["loc"]?.let { NetInfo.Row("Country", it) },
                where["colo"]?.let { NetInfo.Row("Nearest Cloudflare", it) }, where["http"]?.let { NetInfo.Row("Protocol", it) },
                where["tls"]?.let { NetInfo.Row("Encryption", it) }, where["warp"]?.let { NetInfo.Row("Cloudflare WARP", it) }
            ).ifEmpty { listOf(NetInfo.Row("Status", "Checking…")) })
        }
        item {
            key(tick) {
                InfoCard("Wi-Fi", Icons.Rounded.Wifi, Color(0xFF0BA5C4), NetInfo.wifi(ctx)) {
                    if (!loc) TextButton(onClick = { ask.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)) }) { Text("Show Wi-Fi name (needs location)") }
                }
            }
        }
        item {
            key(tick) {
                InfoCard("Mobile data", Icons.Rounded.SignalCellularAlt, Color(0xFFE8561A), NetInfo.mobile(ctx)) {
                    if (!phone) TextButton(onClick = { ask.launch(arrayOf(Manifest.permission.READ_PHONE_STATE)) }) { Text("Show 4G / 5G type (needs phone access)") }
                }
            }
        }
        item { TextButton(onClick = { tick++ }) { Icon(Icons.Rounded.Refresh, null); Text("  Refresh") } }
    }
}

@Composable
private fun key(k: Any, content: @Composable () -> Unit) = androidx.compose.runtime.key(k) { content() }

// ---------------------------------------------------------------- live signal

@Composable
private fun SignalTab(vm: VaultViewModel) {
    val ctx = LocalContext.current
    val look = LocalLook.current
    val wifiHist = remember { mutableStateListOf<Float>() }
    val cellHist = remember { mutableStateListOf<Float>() }
    var wifiNow by remember { mutableStateOf<Int?>(null) }
    var cellNow by remember { mutableStateOf<Pair<Int?, Int?>>(null to null) }
    var nearby by remember { mutableStateOf<List<NetInfo.Nearby>>(emptyList()) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { nearby = NetInfo.scan(ctx) }
    LaunchedEffect(Unit) {
        while (true) {
            @Suppress("DEPRECATION")
            val wm = ctx.applicationContext.getSystemService(Context.WIFI_SERVICE) as? android.net.wifi.WifiManager
            @Suppress("DEPRECATION")
            val rssi = if (wm != null && wm.isWifiEnabled && wm.connectionInfo != null && wm.connectionInfo.networkId != -1) wm.connectionInfo.rssi.takeIf { it > -127 } else null
            wifiNow = rssi; if (rssi != null) { wifiHist.add(rssi.toFloat()); if (wifiHist.size > 60) wifiHist.removeAt(0) }
            cellNow = NetInfo.mobileSignal(ctx); cellNow.first?.let { cellHist.add(it.toFloat()); if (cellHist.size > 60) cellHist.removeAt(0) }
            delay(1000)
        }
    }
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { SignalMeter("Wi-Fi signal", Icons.Rounded.Wifi, wifiNow, wifiNow?.let { NetInfo.quality(it) }, wifiHist, Color(0xFF0BA5C4), "Not connected to Wi-Fi") }
        item {
            val (dbm, level) = cellNow
            SignalMeter("Mobile signal", Icons.Rounded.SignalCellularAlt, dbm, level?.let { it * 25 } ?: dbm?.let { ((it + 120) * 100 / 70).coerceIn(0, 100) }, cellHist, Color(0xFFE8561A),
                if (Build.VERSION.SDK_INT < 28) "Needs Android 9 or newer" else "No mobile signal")
        }
        item {
            ToolCard(Modifier.fillMaxWidth()) {
                Text("What the numbers mean", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                Text("Wi-Fi: −30 to −55 dBm excellent · −55 to −67 good · −67 to −75 fair · below −80 poor.\nMobile: above −85 dBm excellent · −85 to −100 good · −100 to −110 fair · below −110 poor.\nWalk around while watching the graph to find the best spot.", fontSize = 12.sp)
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Nearby Wi-Fi (${nearby.size})", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Button(onClick = {
                    if (granted(ctx, Manifest.permission.ACCESS_FINE_LOCATION)) nearby = NetInfo.scan(ctx)
                    else ask.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                }) { Icon(Icons.Rounded.WifiFind, null); Text(" Scan") }
            }
        }
        if (nearby.isNotEmpty()) {
            item {
                val ch24 = nearby.filter { it.freq < 3000 }.groupingBy { NetInfo.channelOf(it.freq) }.eachCount()
                val best = listOf(1, 6, 11).minByOrNull { ch24[it] ?: 0 } ?: 1
                Text("Least crowded 2.4 GHz channel: $best · 5 GHz is usually faster and less crowded.", fontSize = 12.sp, color = look.accent)
            }
            items(nearby.take(40)) { w ->
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(MaterialTheme.colorScheme.surfaceContainer).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        when { w.dbm > -55 -> Icons.Rounded.SignalWifi4Bar; w.dbm > -67 -> Icons.Rounded.NetworkWifi3Bar; w.dbm > -75 -> Icons.Rounded.NetworkWifi2Bar; else -> Icons.Rounded.NetworkWifi1Bar },
                        null, tint = Color(0xFF0BA5C4)
                    )
                    Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                        Text(w.ssid, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        Text("${if (w.freq >= 4900) "5 GHz" else "2.4 GHz"} · ch ${NetInfo.channelOf(w.freq)} · ${w.secure}", fontSize = 12.sp)
                    }
                    Text("${w.dbm} dBm", fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
private fun SignalMeter(title: String, icon: androidx.compose.ui.graphics.vector.ImageVector, dbm: Int?, pct: Int?, hist: List<Float>, color: Color, empty: String) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
        .background(Brush.linearGradient(listOf(color.copy(alpha = 0.16f), MaterialTheme.colorScheme.surfaceContainer)))
        .border(1.dp, color.copy(alpha = 0.30f), RoundedCornerShape(24.dp)).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ToolIconTile(icon, color, 38.dp)
            Text("  $title", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, modifier = Modifier.weight(1f))
            if (pct != null) Box(Modifier.clip(RoundedCornerShape(50)).background(color.copy(alpha = 0.15f)).padding(horizontal = 10.dp, vertical = 4.dp)) {
                Text(when { pct >= 75 -> "Excellent"; pct >= 50 -> "Good"; pct >= 25 -> "Fair"; else -> "Poor" }, color = color, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
        }
        if (dbm == null && pct == null) Text(empty, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
        else {
            Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.padding(top = 6.dp)) {
                Text(dbm?.toString() ?: "—", fontSize = 36.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                Text(" dBm", modifier = Modifier.padding(bottom = 6.dp))
                Spacer(Modifier.weight(1f))
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    (1..5).forEach { i -> Box(Modifier.width(8.dp).height((8 * i).dp).clip(RoundedCornerShape(2.dp)).background(if ((pct ?: 0) >= i * 20 - 10) color else color.copy(alpha = 0.2f))) }
                }
            }
            if (hist.size > 1) Canvas(Modifier.fillMaxWidth().height(70.dp).padding(top = 8.dp)) {
                val lo = (hist.minOrNull() ?: -100f) - 5; val hi = (hist.maxOrNull() ?: -40f) + 5
                val p = Path(); val fill = Path()
                hist.forEachIndexed { i, v ->
                    val x = size.width * i / 59f; val y = size.height - size.height * (v - lo) / (hi - lo)
                    if (i == 0) { p.moveTo(x, y); fill.moveTo(x, size.height); fill.lineTo(x, y) } else { p.lineTo(x, y); fill.lineTo(x, y) }
                }
                fill.lineTo(size.width * (hist.size - 1) / 59f, size.height); fill.close()
                drawPath(fill, Brush.verticalGradient(listOf(color.copy(alpha = 0.32f), Color.Transparent)))
                drawPath(p, color, style = Stroke(4f, cap = StrokeCap.Round))
            }
        }
    }
}

// ---------------------------------------------------------------- tools

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ToolsTab(vm: VaultViewModel) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val look = LocalLook.current
    var rx by remember { mutableStateOf(0L) }; var tx by remember { mutableStateOf(0L) }
    var sessRx by remember { mutableStateOf(0L) }; var sessTx by remember { mutableStateOf(0L) }
    LaunchedEffect(Unit) {
        var (lr, lt) = NetInfo.totals()
        while (true) {
            delay(1000)
            val (r, t) = NetInfo.totals()
            rx = (r - lr).coerceAtLeast(0); tx = (t - lt).coerceAtLeast(0); sessRx += rx; sessTx += tx; lr = r; lt = t
        }
    }
    var host by remember { mutableStateOf("google.com") }
    val out = remember { mutableStateListOf<String>() }
    var running by remember { mutableStateOf(false) }
    fun open(i: Intent) = try { ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true } catch (e: Exception) { false }
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Brush.linearGradient(listOf(look.accent, look.accent2))).padding(16.dp)) {
                Text("Live speed right now (whole phone)", color = Color.White, fontWeight = FontWeight.SemiBold)
                Row(Modifier.padding(top = 6.dp)) {
                    Column(Modifier.weight(1f)) { Text("↓ " + speedText(rx), color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold); Text("Down · ${mb(sessRx)} since open", color = Color.White.copy(alpha = 0.85f), fontSize = 11.sp) }
                    Column(Modifier.weight(1f)) { Text("↑ " + speedText(tx), color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold); Text("Up · ${mb(sessTx)} since open", color = Color.White.copy(alpha = 0.85f), fontSize = 11.sp) }
                }
                val (mr, mt) = NetInfo.mobileTotals()
                if (mr > 0) Text("Mobile data since phone restart: ↓ ${mb(mr)} · ↑ ${mb(mt)}", color = Color.White, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
            }
        }
        item {
            ToolCard(Modifier.fillMaxWidth()) {
                Text("Ping & DNS", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                OutlinedTextField(host, { host = it.trim() }, singleLine = true, label = { Text("Website or IP") }, modifier = Modifier.fillMaxWidth())
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) { listOf("google.com", "1.1.1.1", "8.8.8.8", "youtube.com", "facebook.com").forEach { h -> ToolPill(selected = host == h, onClick = { host = h }, label = { Text(h) }) } }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(enabled = !running, onClick = {
                        out.clear(); running = true
                        scope.launch {
                            val t = NetInfo.ping(host, 10) { out.add(it) }
                            if (t.isNotEmpty()) out.add("min %.1f · avg %.1f · max %.1f ms · jitter %.1f".format(t.min(), t.average(), t.max(), SpeedTest.jitter(t)))
                            running = false
                        }
                    }) { Text("Ping") }
                    Button(enabled = !running, onClick = { out.clear(); scope.launch { out.addAll(NetInfo.dns(host)) } }) { Text("DNS lookup") }
                }
                out.takeLast(14).forEach { Text(it, fontFamily = FontFamily.Monospace, fontSize = 11.sp) }
            }
        }
        item {
            ToolCard(Modifier.fillMaxWidth()) {
                Text("Network modes & settings", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                ModeRow(Icons.Rounded.SettingsInputAntenna, "Force 4G / 5G / 3G only", "Opens the phone's hidden 'Phone info' menu where many phones let you pick the network type") {
                    val ok = open(Intent().setComponent(ComponentName("com.android.phone", "com.android.phone.settings.RadioInfo"))) ||
                        open(Intent().setComponent(ComponentName("com.android.settings", "com.android.settings.RadioInfo"))) ||
                        open(Intent().setComponent(ComponentName("com.android.settings", "com.android.settings.Settings\$RadioInfoActivity")))
                    if (!ok) vm.say("Your phone hides this menu. Try dialing *#*#4636#*#*")
                }
                ModeRow(Icons.Rounded.SignalCellularAlt, "Preferred network type", "Mobile network settings: 5G/4G/3G, roaming, APN") {
                    if (!open(Intent(Settings.ACTION_NETWORK_OPERATOR_SETTINGS)) && !open(Intent(Settings.ACTION_DATA_ROAMING_SETTINGS))) open(Intent(Settings.ACTION_WIRELESS_SETTINGS))
                }
                ModeRow(Icons.Rounded.Wifi, "Wi-Fi", "Networks, saved passwords, Wi-Fi calling") { open(Intent(Settings.ACTION_WIFI_SETTINGS)) }
                if (Build.VERSION.SDK_INT >= 29) ModeRow(Icons.Rounded.Tune, "Quick internet panel", "Switch Wi-Fi and mobile data without leaving") { open(Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)) }
                ModeRow(Icons.Rounded.DataUsage, "Data usage & data saver", "Limits, warnings and which apps use data") {
                    if (!open(Intent(Settings.ACTION_DATA_USAGE_SETTINGS))) open(Intent(Settings.ACTION_WIRELESS_SETTINGS))
                }
                ModeRow(Icons.Rounded.WifiTethering, "Hotspot & tethering", "Share your internet") {
                    if (!open(Intent().setComponent(ComponentName("com.android.settings", "com.android.settings.TetherSettings")))) open(Intent(Settings.ACTION_WIRELESS_SETTINGS))
                }
                ModeRow(Icons.Rounded.AirplanemodeActive, "Airplane mode", "Turn it on and off to refresh a weak signal") { open(Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS)) }
                ModeRow(Icons.Rounded.VpnKey, "VPN", "Add or turn on a VPN") { open(Intent(Settings.ACTION_VPN_SETTINGS)) }
                ModeRow(Icons.Rounded.Dns, "Private DNS (faster, safer lookups)", "Set dns.google or one.one.one.one under Network → Private DNS") { open(Intent(Settings.ACTION_WIRELESS_SETTINGS)) }
            }
        }
        item { Spacer(Modifier.height(30.dp)) }
    }
}

private fun speedText(bytesPerSec: Long): String = when {
    bytesPerSec >= 1_000_000 -> "%.1f MB/s".format(bytesPerSec / 1e6)
    bytesPerSec >= 1000 -> "%.0f KB/s".format(bytesPerSec / 1e3)
    else -> "$bytesPerSec B/s"
}

@Composable
private fun ModeRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, sub: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick).padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
        ToolIconTile(icon, MaterialTheme.colorScheme.primary, 40.dp)
        Column(Modifier.weight(1f).padding(start = 12.dp)) { Text(title, fontWeight = FontWeight.Medium); Text(sub, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        Icon(Icons.Rounded.ChevronRight, null)
    }
}

// ---------------------------------------------------------------- history

@Composable
private fun HistoryTab(vm: VaultViewModel) {
    var list by remember { mutableStateOf(NetHistory.load(vm)) }
    val unit = vm.prefs.custom("net.unit", "Mbps")
    val df = remember { java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT) }
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (list.isEmpty()) item {
            ToolEmpty(Icons.Rounded.Speed, "No tests yet", "Run a speed test and your results will be saved here.", Color(0xFF0BA5C4))
        }
        else {
            item {
                val peak = list.maxByOrNull { it.downMbps }!!
                val best = fmt(peak.downMbps, unit)
                com.blacklabs.linkbin.ui.common.FeatureBanner(Icons.Rounded.Speed, "Best download · ${best.first} ${best.second}", "${peak.network} · ${df.format(java.util.Date(peak.time))} · ${list.size} tests")
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Average ↓ ${fmt(list.map { it.downMbps }.average(), unit).let { "${it.first} ${it.second}" }} · ↑ ${list.mapNotNull { it.upMbps }.average().takeIf { it.isFinite() }?.let { fmt(it, unit).first } ?: "—"}", Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                    TextButton(onClick = { vm.prefs.saveCustom("net.history", "[]"); list = emptyList() }) { Text("Clear") }
                }
            }
            items(list, key = { it.time }) { r ->
                ToolCard(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ToolIconTile(Icons.Rounded.Speed, Color(0xFF0BA5C4), 38.dp)
                        Column(Modifier.weight(1f).padding(start = 10.dp)) {
                            Text(df.format(java.util.Date(r.time)), fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                            Text(r.server, fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                        }
                        Box(Modifier.clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.13f)).padding(horizontal = 9.dp, vertical = 4.dp)) {
                            Text(r.network, fontSize = 11.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                    Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ToolStat(Icons.Rounded.Download, "Download", fmt(r.downMbps, unit).first, fmt(r.downMbps, unit).second, Color(0xFF0BA5C4), Modifier.weight(1f))
                        ToolStat(Icons.Rounded.Upload, "Upload", r.upMbps?.let { fmt(it, unit).first } ?: "—", fmt(0.0, unit).second, Color(0xFFF2A60D), Modifier.weight(1f))
                        ToolStat(Icons.Rounded.NetworkPing, "Ping", "%.0f".format(r.pingMs), "ms", Color(0xFF8259DC), Modifier.weight(1f))
                    }
                    Text("Jitter ${"%.1f".format(r.jitterMs)} ms · loss ${r.lossPct}% · ${mb(r.usedBytes)} used",
                        fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 9.dp))
                }
            }
        }
    }
}
