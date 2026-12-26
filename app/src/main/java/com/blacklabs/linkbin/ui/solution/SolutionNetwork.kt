package com.blacklabs.linkbin.ui.solution

import android.Manifest
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.TrafficStats
import android.net.wifi.WifiManager
import android.os.Build
import android.text.format.Formatter
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.Socket
import java.net.URL

@Composable
internal fun NetworkToolScreen(tool: SolutionTool, onBack: () -> Unit) {
    when (tool.id) {
        "wifi_info" -> WifiInfoTool(tool, onBack)
        "ping" -> PingTool(tool, onBack)
        "ip_info" -> IpInfoTool(tool, onBack)
        "dns_lookup" -> DnsTool(tool, onBack)
        "port_checker" -> PortTool(tool, onBack)
        "data_usage" -> DataUsageTool(tool, onBack)
        else -> ToolScaffold(tool, onBack) { NoteText("Unavailable.") }
    }
}

private fun intToIp(v: Int): String =
    "${v and 0xFF}.${v shr 8 and 0xFF}.${v shr 16 and 0xFF}.${v shr 24 and 0xFF}"

@Composable
private fun WifiInfoTool(tool: SolutionTool, onBack: () -> Unit) {
    val ctx = LocalContext.current
    var refresh by remember { mutableIntStateOf(0) }
    ToolScaffold(tool, onBack) {
        PermissionGate(Manifest.permission.ACCESS_FINE_LOCATION,
            "Android only reveals the Wi-Fi name to apps with location permission. It's read on-device only.") {
            val rows = remember(refresh) {
                val wm = ctx.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
                val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
                val caps = cm.getNetworkCapabilities(cm.activeNetwork)
                val onWifi = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
                val onMobile = caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true
                @Suppress("DEPRECATION") val info = wm.connectionInfo
                @Suppress("DEPRECATION") val dhcp = wm.dhcpInfo
                val ssid = info?.ssid?.trim('"')?.takeIf { it.isNotBlank() && it != "<unknown ssid>" }
                val rssi = info?.rssi ?: -127
                val quality = when {
                    !onWifi -> "Not on Wi-Fi"
                    rssi >= -50 -> "Excellent"
                    rssi >= -60 -> "Good"
                    rssi >= -70 -> "Fair"
                    rssi >= -80 -> "Weak"
                    else -> "Very weak"
                }
                listOf(
                    "Connection" to when { onWifi -> "Wi-Fi"; onMobile -> "Mobile data"; else -> "Offline / other" },
                    "Wi-Fi name (SSID)" to (ssid ?: if (onWifi) "Hidden (permission?)" else "—"),
                    "Signal" to if (onWifi) "$rssi dBm · $quality" else "—",
                    "Link speed" to if (onWifi) "${info?.linkSpeed ?: 0} Mbps" else "—",
                    "Frequency" to if (onWifi && Build.VERSION.SDK_INT >= 21) "${info?.frequency ?: 0} MHz" else "—",
                    "Your IP on Wi-Fi" to if (onWifi && (info?.ipAddress ?: 0) != 0) intToIp(info!!.ipAddress) else "—",
                    "Gateway (router)" to if (onWifi && (dhcp?.gateway ?: 0) != 0) intToIp(dhcp!!.gateway) else "—",
                    "DNS 1" to if (onWifi && (dhcp?.dns1 ?: 0) != 0) intToIp(dhcp!!.dns1) else "—",
                    "DNS 2" to if (onWifi && (dhcp?.dns2 ?: 0) != 0) intToIp(dhcp!!.dns2) else "—",
                    "Wi-Fi radio" to if (wm.isWifiEnabled) "On" else "Off"
                )
            }
            ToolCard { rows.forEach { (k, v) -> InfoRow(k, v) } }
            BigButton("Refresh", Icons.Rounded.Refresh) { refresh++ }
            NoteText("Signal guide: −50 dBm excellent, −70 fair, below −80 expect dropouts. 5 GHz is faster but shorter range than 2.4 GHz.")
        }
    }
}

@Composable
private fun PingTool(tool: SolutionTool, onBack: () -> Unit) {
    var host by remember { mutableStateOf("8.8.8.8") }
    var results by remember { mutableStateOf<List<String>>(emptyList()) }
    var running by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    ToolScaffold(tool, onBack) {
        TextIn("Host or IP to ping", host, { host = it })
        ChipsRow(listOf("8.8.8.8", "1.1.1.1", "google.com", "youtube.com"), -1) {
            host = listOf("8.8.8.8", "1.1.1.1", "google.com", "youtube.com")[it]
        }
        BigButton(if (running) "Pinging…" else "Ping 5 times", Icons.Rounded.NetworkPing, enabled = !running) {
            running = true; results = emptyList()
            scope.launch {
                val times = mutableListOf<Long>()
                val lines = mutableListOf<String>()
                withContext(Dispatchers.IO) {
                    val addr = runCatching { InetAddress.getByName(host.trim()) }.getOrNull()
                    if (addr == null) {
                        lines.add("Could not resolve \"$host\" — check spelling or connection.")
                    } else {
                        lines.add("Pinging ${addr.hostAddress} …")
                        repeat(5) { i ->
                            val start = System.currentTimeMillis()
                            val ok = runCatching { addr.isReachable(3000) }.getOrDefault(false)
                            val ms = System.currentTimeMillis() - start
                            if (ok) { times.add(ms); lines.add("Reply ${i + 1}: ${ms} ms") }
                            else lines.add("Reply ${i + 1}: timed out")
                            withContext(Dispatchers.Main) { results = lines.toList() }
                        }
                        if (times.isNotEmpty()) {
                            lines.add("Average ${times.average().toInt()} ms · min ${times.min()} · max ${times.max()} · lost ${5 - times.size}/5")
                        }
                    }
                    Unit
                }
                results = lines
                running = false
            }
        }
        if (results.isNotEmpty()) {
            ToolCard { results.forEach { Text(it, fontWeight = FontWeight.Medium) } }
        }
        NoteText("Under 30 ms is great, 30–80 normal, over 150 laggy for games/calls. Some servers ignore ping even when they're up.")
    }
}

@Composable
private fun IpInfoTool(tool: SolutionTool, onBack: () -> Unit) {
    val ctx = LocalContext.current
    var publicIp by remember { mutableStateOf<String?>(null) }
    var fetching by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val local = remember {
        runCatching {
            NetworkInterface.getNetworkInterfaces().toList()
                .filter { it.isUp && !it.isLoopback }
                .flatMap { iface ->
                    iface.inetAddresses.toList()
                        .filter { it is Inet4Address }
                        .map { iface.displayName to it.hostAddress }
                }
        }.getOrDefault(emptyList())
    }
    ToolScaffold(tool, onBack) {
        ToolCard {
            Text("Local IP (on your network)", fontWeight = FontWeight.Bold)
            if (local.isEmpty()) NoteText("No network connection found.")
            local.forEach { (iface, ip) -> InfoRow(iface, ip ?: "—") }
        }
        ToolCard {
            Text("Public IP (as websites see you)", fontWeight = FontWeight.Bold)
            Text(publicIp ?: "Not fetched yet", fontSize = 22.sp,
                fontWeight = FontWeight.ExtraBold)
            Button(onClick = {
                fetching = true
                scope.launch {
                    publicIp = withContext(Dispatchers.IO) {
                        runCatching {
                            val conn = URL("https://api.ipify.org").openConnection() as HttpURLConnection
                            conn.connectTimeout = 8000; conn.readTimeout = 8000
                            conn.inputStream.bufferedReader().readText().trim()
                        }.getOrElse { "Could not fetch — are you online?" }
                    }
                    fetching = false
                }
            }, Modifier.fillMaxWidth(), enabled = !fetching) {
                Text(if (fetching) "Fetching…" else "Fetch public IP")
            }
            NoteText("Fetching asks api.ipify.org what your address looks like — that's the only online request in LinkSolution, and only when you tap.")
        }
        if (publicIp != null && publicIp!!.contains(".")) {
            OutlinedButton(onClick = { ctx.copyText("ip", publicIp!!) }, Modifier.fillMaxWidth()) {
                Text("Copy public IP")
            }
        }
    }
}

@Composable
private fun DnsTool(tool: SolutionTool, onBack: () -> Unit) {
    var host by remember { mutableStateOf("google.com") }
    var results by remember { mutableStateOf<List<String>>(emptyList()) }
    var running by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    ToolScaffold(tool, onBack) {
        TextIn("Hostname", host, { host = it })
        BigButton(if (running) "Looking up…" else "Look up DNS", Icons.Rounded.Dns, enabled = !running) {
            running = true
            scope.launch {
                results = withContext(Dispatchers.IO) {
                    val start = System.currentTimeMillis()
                    runCatching {
                        val addrs = InetAddress.getAllByName(host.trim().removePrefix("https://").removePrefix("http://").substringBefore("/"))
                        val ms = System.currentTimeMillis() - start
                        addrs.map { "${it.hostAddress}  (${if (it is Inet4Address) "IPv4" else "IPv6"})" } +
                            "Resolved in ${ms} ms via your network's DNS"
                    }.getOrElse { listOf("Lookup failed: ${it.message}") }
                }
                running = false
            }
        }
        if (results.isNotEmpty()) ToolCard { results.forEach { Text(it, fontWeight = FontWeight.Medium) } }
        NoteText("DNS turns names like google.com into IP addresses. Slow lookups make every website feel sluggish.")
    }
}

@Composable
private fun PortTool(tool: SolutionTool, onBack: () -> Unit) {
    var host by remember { mutableStateOf("") }
    var port by remember { mutableStateOf("443") }
    var result by remember { mutableStateOf<String?>(null) }
    var running by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    ToolScaffold(tool, onBack) {
        TextIn("Host or IP", host, { host = it })
        NumField("Port", port, { port = it })
        ChipsRow(listOf("80 web", "443 https", "22 ssh", "53 dns", "3389 rdp"), -1) {
            port = listOf("80", "443", "22", "53", "3389")[it]
        }
        BigButton(if (running) "Checking…" else "Check port", Icons.Rounded.SettingsEthernet,
            enabled = !running && host.isNotBlank()) {
            running = true; result = null
            scope.launch {
                result = withContext(Dispatchers.IO) {
                    val p = port.toIntOrNull()?.coerceIn(1, 65535)
                    if (p == null) "Enter a port between 1 and 65535"
                    else {
                        val start = System.currentTimeMillis()
                        runCatching {
                            Socket().use { s ->
                                s.connect(InetSocketAddress(host.trim(), p), 4000)
                            }
                            "OPEN ✓ — ${host.trim()}:$p accepted a connection in ${System.currentTimeMillis() - start} ms"
                        }.getOrElse { "CLOSED / unreachable — ${it.message ?: "no answer"}" }
                    }
                }
                running = false
            }
        }
        result?.let { ResultCard("Result", it) }
        NoteText("Only check hosts you own or have permission to test.")
    }
}

@Composable
private fun DataUsageTool(tool: SolutionTool, onBack: () -> Unit) {
    val ctx = LocalContext.current
    var refresh by remember { mutableIntStateOf(0) }
    val rows = remember(refresh) {
        fun fmtBytes(b: Long): String =
            if (b < 0) "Not reported" else Formatter.formatFileSize(ctx, b)
        listOf(
            "Total downloaded" to fmtBytes(TrafficStats.getTotalRxBytes()),
            "Total uploaded" to fmtBytes(TrafficStats.getTotalTxBytes()),
            "Mobile downloaded" to fmtBytes(TrafficStats.getMobileRxBytes()),
            "Mobile uploaded" to fmtBytes(TrafficStats.getMobileTxBytes()),
            "This app downloaded" to fmtBytes(TrafficStats.getUidRxBytes(android.os.Process.myUid())),
            "This app uploaded" to fmtBytes(TrafficStats.getUidTxBytes(android.os.Process.myUid()))
        )
    }
    ToolScaffold(tool, onBack) {
        ToolCard { rows.forEach { (k, v) -> InfoRow(k, v) } }
        BigButton("Refresh", Icons.Rounded.Refresh) { refresh++ }
        NoteText("Android counts these since the phone last restarted — they're not your monthly bill. For that, check Settings → Network → Data usage.")
    }
}
