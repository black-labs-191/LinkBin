package com.blacklabs.datashelf.net

import android.annotation.SuppressLint
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.TrafficStats
import android.net.wifi.WifiManager
import android.os.Build
import android.telephony.TelephonyManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URL
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.abs

/** A place to test against. [down] gives a URL that serves at least the asked number of bytes (or a big file to read part of). */
data class SpeedServer(val id: String, val name: String, val place: String, val flag: String, val down: (Long) -> String, val up: String? = null, val ping: String)

data class SpeedResult(
    val time: Long, val server: String, val network: String, val pingMs: Double, val jitterMs: Double, val lossPct: Int,
    val downMbps: Double, val upMbps: Double, val usedBytes: Long
)

object SpeedTest {
    private const val CF_UP = "https://speed.cloudflare.com/__up"
    val servers = listOf(
        SpeedServer("cf", "Cloudflare", "Nearest city (auto)", "🌐", { "https://speed.cloudflare.com/__down?bytes=" + it.coerceAtMost(100_000_000) }, CF_UP, "https://speed.cloudflare.com/__down?bytes=0"),
        SpeedServer("hz-sin", "Hetzner", "Singapore", "🇸🇬", { "https://sin-speed.hetzner.com/1GB.bin" }, null, "https://sin-speed.hetzner.com/"),
        SpeedServer("hz-nbg", "Hetzner", "Nuremberg, Germany", "🇩🇪", { "https://nbg1-speed.hetzner.com/1GB.bin" }, null, "https://nbg1-speed.hetzner.com/"),
        SpeedServer("hz-fsn", "Hetzner", "Falkenstein, Germany", "🇩🇪", { "https://fsn1-speed.hetzner.com/1GB.bin" }, null, "https://fsn1-speed.hetzner.com/"),
        SpeedServer("hz-hel", "Hetzner", "Helsinki, Finland", "🇫🇮", { "https://hel1-speed.hetzner.com/1GB.bin" }, null, "https://hel1-speed.hetzner.com/"),
        SpeedServer("hz-ash", "Hetzner", "Ashburn, USA", "🇺🇸", { "https://ash-speed.hetzner.com/1GB.bin" }, null, "https://ash-speed.hetzner.com/"),
        SpeedServer("hz-hil", "Hetzner", "Hillsboro, USA", "🇺🇸", { "https://hil-speed.hetzner.com/1GB.bin" }, null, "https://hil-speed.hetzner.com/"),
        SpeedServer("ovh", "OVH", "Roubaix, France", "🇫🇷", { "https://proof.ovh.net/files/1Gb.dat" }, null, "https://proof.ovh.net/files/"),
        SpeedServer("lw-nl", "Leaseweb", "Amsterdam, Netherlands", "🇳🇱", { "https://mirror.nl.leaseweb.net/speedtest/1000mb.bin" }, null, "https://mirror.nl.leaseweb.net/speedtest/"),
        SpeedServer("lw-sg", "Leaseweb", "Singapore", "🇸🇬", { "https://mirror.sg.leaseweb.net/speedtest/1000mb.bin" }, null, "https://mirror.sg.leaseweb.net/speedtest/"),
        SpeedServer("lw-us", "Leaseweb", "Washington, USA", "🇺🇸", { "https://mirror.wdc1.us.leaseweb.net/speedtest/1000mb.bin" }, null, "https://mirror.wdc1.us.leaseweb.net/speedtest/"),
        SpeedServer("tele2", "Tele2", "Stockholm, Sweden", "🇸🇪", { "http://speedtest.tele2.net/1GB.zip" }, null, "http://speedtest.tele2.net/"),
        SpeedServer("tbb", "ThinkBroadband", "London, UK", "🇬🇧", { "http://ipv4.download.thinkbroadband.com/1GB.zip" }, null, "http://ipv4.download.thinkbroadband.com/")
    )

    fun custom(url: String) = SpeedServer("custom", "Your server", url.substringAfter("://").substringBefore('/'), "⭐", { url }, null, url)

    private fun open(url: String, method: String = "GET"): HttpURLConnection = (URL(url).openConnection() as HttpURLConnection).apply {
        requestMethod = method; connectTimeout = 8000; readTimeout = 10000; useCaches = false
        setRequestProperty("User-Agent", "LinkBin-SpeedTest/1.0"); setRequestProperty("Cache-Control", "no-cache")
    }

    /** Round-trip times to the server (ms); -1 for a lost try. */
    suspend fun ping(server: SpeedServer, count: Int): List<Double> = withContext(Dispatchers.IO) {
        (0..count).map {
            val t0 = System.nanoTime()
            try {
                val c = open(server.ping, if (server.id == "cf") "GET" else "HEAD")
                c.responseCode; c.inputStream.use { s -> s.read() }; c.disconnect()
                (System.nanoTime() - t0) / 1e6
            } catch (e: Exception) { -1.0 }
        }.drop(1)   // the first try also opens the connection
    }

    fun jitter(p: List<Double>): Double { val ok = p.filter { it >= 0 }; return if (ok.size < 2) 0.0 else ok.zipWithNext { a, b -> abs(a - b) }.average() }

    /**
     * Downloads with [streams] connections until [bytes] arrive or [seconds] pass.
     * [onTick] gets the live speed in Mbps and how far along we are (0–1).
     */
    suspend fun download(server: SpeedServer, bytes: Long, streams: Int, seconds: Int, tickMs: Long = 500, onTick: (Double, Float) -> Unit): Pair<Double, Long> = withContext(Dispatchers.IO) {
        val got = AtomicLong(0); val stop = AtomicBoolean(false); val start = System.nanoTime()
        coroutineScope {
            val jobs = (1..streams.coerceIn(1, 16)).map {
                async {
                    val buf = ByteArray(64 * 1024)
                    while (!stop.get() && isActive) {
                        var c: HttpURLConnection? = null; var s: InputStream? = null
                        try {
                            c = open(server.down(bytes / streams + 1)); s = c.inputStream
                            while (!stop.get() && isActive) {
                                val n = s.read(buf); if (n < 0) break
                                if (got.addAndGet(n.toLong()) >= bytes) stop.set(true)
                                if ((System.nanoTime() - start) / 1e9 > seconds) stop.set(true)
                            }
                        } catch (e: Exception) { if (got.get() == 0L && (System.nanoTime() - start) / 1e9 > 8) stop.set(true) }
                        finally { try { s?.close() } catch (_: Exception) { }; c?.disconnect() }
                    }
                }
            }
            val ticker = async { tick(start, tickMs, stop, got, bytes, seconds, onTick) }
            jobs.awaitAll(); stop.set(true); ticker.await()
        }
        val secs = (System.nanoTime() - start) / 1e9
        (if (secs > 0) got.get() * 8 / secs / 1e6 else 0.0) to got.get()
    }

    suspend fun upload(server: SpeedServer, bytes: Long, streams: Int, seconds: Int, tickMs: Long = 500, onTick: (Double, Float) -> Unit): Pair<Double, Long> = withContext(Dispatchers.IO) {
        val url = server.up ?: CF_UP
        val sent = AtomicLong(0); val stop = AtomicBoolean(false); val start = System.nanoTime()
        val chunk = ByteArray(64 * 1024).also { java.util.Random().nextBytes(it) }
        coroutineScope {
            val jobs = (1..streams.coerceIn(1, 8)).map {
                async {
                    while (!stop.get() && isActive) {
                        val part = (bytes / streams).coerceIn(256L * 1024, 25L * 1024 * 1024)
                        var c: HttpURLConnection? = null
                        try {
                            c = open(url, "POST"); c.doOutput = true; c.setFixedLengthStreamingMode(part)
                            c.setRequestProperty("Content-Type", "application/octet-stream")
                            c.outputStream.use { o ->
                                var left = part
                                while (left > 0 && !stop.get()) {
                                    val n = minOf(left, chunk.size.toLong()).toInt(); o.write(chunk, 0, n); left -= n
                                    if (sent.addAndGet(n.toLong()) >= bytes) stop.set(true)
                                    if ((System.nanoTime() - start) / 1e9 > seconds) stop.set(true)
                                }
                            }
                            c.responseCode
                        } catch (e: Exception) { if (sent.get() == 0L) stop.set(true) }
                        finally { c?.disconnect() }
                    }
                }
            }
            val ticker = async { tick(start, tickMs, stop, sent, bytes, seconds, onTick) }
            jobs.awaitAll(); stop.set(true); ticker.await()
        }
        val secs = (System.nanoTime() - start) / 1e9
        (if (secs > 0) sent.get() * 8 / secs / 1e6 else 0.0) to sent.get()
    }

    /**
     * Reports the speed every [tickMs], averaged over the last 2.5 seconds, so the number moves
     * smoothly instead of jumping with every packet.
     */
    private suspend fun tick(start: Long, tickMs: Long, stop: AtomicBoolean, count: AtomicLong, bytes: Long, seconds: Int, onTick: (Double, Float) -> Unit) {
        val hist = ArrayDeque<Pair<Long, Long>>()
        hist.addLast(start to 0L)
        while (!stop.get()) {
            kotlinx.coroutines.delay(tickMs.coerceIn(150L, 2000L))
            val now = System.nanoTime(); val b = count.get()
            hist.addLast(now to b)
            while (hist.size > 2 && now - hist.first().first > 2_500_000_000L) hist.removeFirst()
            val (t0, b0) = hist.first()
            val secs = ((now - t0) / 1e9).coerceAtLeast(0.2)
            val live = (b - b0) * 8 / secs / 1e6
            val prog = maxOf(b.toFloat() / bytes, ((now - start) / 1e9 / seconds).toFloat()).coerceIn(0f, 1f)
            withContext(Dispatchers.Main) { onTick(live, prog) }
        }
    }

    /** Public IP, country and the Cloudflare city that answered. */
    suspend fun whereAmI(): Map<String, String> = withContext(Dispatchers.IO) {
        try {
            val c = open("https://speed.cloudflare.com/cdn-cgi/trace")
            c.inputStream.bufferedReader().readLines().mapNotNull { l -> l.split('=', limit = 2).takeIf { it.size == 2 }?.let { it[0] to it[1] } }.toMap().also { c.disconnect() }
        } catch (e: Exception) { emptyMap() }
    }
}

/** Facts about the current connection, Wi-Fi and mobile signal. */
object NetInfo {
    data class Row(val label: String, val value: String)

    fun type(ctx: Context): String {
        val cm = ctx.getSystemService(ConnectivityManager::class.java) ?: return "Unknown"
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return "Offline"
        return when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "VPN"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Mobile data"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            else -> "Other"
        }
    }

    @SuppressLint("MissingPermission")
    fun mobileGen(ctx: Context): String {
        val tm = ctx.getSystemService(TelephonyManager::class.java) ?: return ""
        val t = try { if (Build.VERSION.SDK_INT >= 24) tm.dataNetworkType else @Suppress("DEPRECATION") tm.networkType } catch (e: SecurityException) { return "Allow phone access to see" }
        return when (t) {
            TelephonyManager.NETWORK_TYPE_NR -> "5G"
            TelephonyManager.NETWORK_TYPE_LTE -> "4G LTE"
            TelephonyManager.NETWORK_TYPE_HSPAP, TelephonyManager.NETWORK_TYPE_HSPA, TelephonyManager.NETWORK_TYPE_HSDPA, TelephonyManager.NETWORK_TYPE_HSUPA -> "3G+ (HSPA)"
            TelephonyManager.NETWORK_TYPE_UMTS, TelephonyManager.NETWORK_TYPE_EVDO_0, TelephonyManager.NETWORK_TYPE_EVDO_A, TelephonyManager.NETWORK_TYPE_TD_SCDMA -> "3G"
            TelephonyManager.NETWORK_TYPE_EDGE -> "2G (EDGE)"
            TelephonyManager.NETWORK_TYPE_GPRS -> "2G (GPRS)"
            TelephonyManager.NETWORK_TYPE_GSM, TelephonyManager.NETWORK_TYPE_CDMA -> "2G"
            TelephonyManager.NETWORK_TYPE_IWLAN -> "Wi-Fi calling"
            else -> "Unknown"
        }
    }

    /** dBm and 0–4 bars of the mobile signal (Android 9+). */
    fun mobileSignal(ctx: Context): Pair<Int?, Int?> {
        if (Build.VERSION.SDK_INT < 28) return null to null
        val tm = ctx.getSystemService(TelephonyManager::class.java) ?: return null to null
        val s = try { tm.signalStrength } catch (e: Exception) { null } ?: return null to null
        val dbm = if (Build.VERSION.SDK_INT >= 29) s.cellSignalStrengths.firstOrNull()?.dbm?.takeIf { it in -150..-20 } else null
        return dbm to s.level
    }

    @Suppress("DEPRECATION")
    fun wifi(ctx: Context): List<Row> {
        val wm = ctx.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager ?: return emptyList()
        if (!wm.isWifiEnabled) return listOf(Row("Wi-Fi", "Off"))
        val i = wm.connectionInfo ?: return emptyList()
        if (i.networkId == -1 && i.rssi <= -127) return listOf(Row("Wi-Fi", "On, not connected"))
        val ssid = i.ssid?.trim('"')?.takeIf { it.isNotBlank() && it != "<unknown ssid>" } ?: "Hidden (allow location to see)"
        val f = i.frequency
        val band = when { f >= 5925 -> "6 GHz"; f >= 4900 -> "5 GHz"; f > 0 -> "2.4 GHz"; else -> "" }
        val ch = channelOf(f)
        val rows = mutableListOf(
            Row("Name", ssid), Row("Signal", "${i.rssi} dBm · ${quality(i.rssi)}% · ${WifiManager.calculateSignalLevel(i.rssi, 5)}/4 bars"),
            Row("Link speed", "${i.linkSpeed} Mbps"), Row("Band / channel", "$band · channel $ch ($f MHz)")
        )
        if (Build.VERSION.SDK_INT >= 29) rows += Row("Send / receive", "${i.txLinkSpeedMbps} / ${i.rxLinkSpeedMbps} Mbps")
        if (Build.VERSION.SDK_INT >= 30) i.maxSupportedRxLinkSpeedMbps.takeIf { it > 0 }?.let { rows += Row("Best possible", "$it Mbps") }
        if (Build.VERSION.SDK_INT >= 30) rows += Row("Wi-Fi standard", when (i.wifiStandard) { 4 -> "Wi-Fi 4 (n)"; 5 -> "Wi-Fi 5 (ac)"; 6 -> "Wi-Fi 6 (ax)"; 8 -> "Wi-Fi 7 (be)"; 1 -> "Legacy (a/b/g)"; else -> "Unknown" })
        i.bssid?.takeIf { it != "02:00:00:00:00:00" }?.let { rows += Row("Router (BSSID)", it) }
        rows += Row("Phone IP", ip(i.ipAddress))
        return rows
    }

    fun quality(rssi: Int) = ((rssi + 100) * 2).coerceIn(0, 100)
    fun channelOf(f: Int) = when { f == 2484 -> 14; f in 2412..2472 -> (f - 2407) / 5; f in 4910..5895 -> (f - 5000) / 5; f >= 5955 -> (f - 5950) / 5; else -> 0 }
    private fun ip(v: Int) = "${v and 0xff}.${v shr 8 and 0xff}.${v shr 16 and 0xff}.${v shr 24 and 0xff}"

    fun connection(ctx: Context): List<Row> {
        val cm = ctx.getSystemService(ConnectivityManager::class.java) ?: return emptyList()
        val n = cm.activeNetwork ?: return listOf(Row("Status", "No internet connection"))
        val caps = cm.getNetworkCapabilities(n); val lp = cm.getLinkProperties(n)
        val rows = mutableListOf(Row("Connected by", type(ctx)))
        if (caps != null) {
            rows += Row("Internet works", if (caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)) "Yes" else "Not confirmed")
            rows += Row("Metered (counts data)", if (caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)) "No" else "Yes")
            if (Build.VERSION.SDK_INT >= 28) rows += Row("Roaming", if (caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_ROAMING)) "No" else "Yes")
            rows += Row("Phone's estimate", "↓ ${caps.linkDownstreamBandwidthKbps / 1000} Mbps · ↑ ${caps.linkUpstreamBandwidthKbps / 1000} Mbps")
            if (Build.VERSION.SDK_INT >= 29 && caps.signalStrength != Int.MIN_VALUE) rows += Row("Signal (system)", "${caps.signalStrength} dBm")
        }
        lp?.let { l ->
            l.interfaceName?.let { rows += Row("Interface", it) }
            val v4 = l.linkAddresses.map { it.address }.filterIsInstance<java.net.Inet4Address>().joinToString { it.hostAddress ?: "" }
            val v6 = l.linkAddresses.map { it.address }.filterIsInstance<java.net.Inet6Address>().filter { !it.isLinkLocalAddress }.joinToString { it.hostAddress ?: "" }
            if (v4.isNotBlank()) rows += Row("IPv4", v4)
            rows += Row("IPv6", v6.ifBlank { "Not available" })
            l.routes.firstOrNull { it.isDefaultRoute && it.gateway != null }?.gateway?.hostAddress?.let { rows += Row("Gateway", it) }
            if (l.dnsServers.isNotEmpty()) rows += Row("DNS servers", l.dnsServers.joinToString { it.hostAddress ?: "" })
            if (Build.VERSION.SDK_INT >= 28) rows += Row("Private DNS", if (l.isPrivateDnsActive) (l.privateDnsServerName ?: "Automatic") else "Off")
            if (Build.VERSION.SDK_INT >= 29) l.mtu.takeIf { it > 0 }?.let { rows += Row("MTU", "$it") }
        }
        return rows
    }

    @SuppressLint("MissingPermission")
    fun mobile(ctx: Context): List<Row> {
        val tm = ctx.getSystemService(TelephonyManager::class.java) ?: return emptyList()
        if (tm.simState != TelephonyManager.SIM_STATE_READY) return listOf(Row("SIM", "No SIM or not ready"))
        val rows = mutableListOf(Row("Operator", tm.networkOperatorName.ifBlank { "Unknown" }), Row("Network", mobileGen(ctx)))
        val (dbm, level) = mobileSignal(ctx)
        if (level != null) rows += Row("Signal", (dbm?.let { "$it dBm · " } ?: "") + "$level/4 bars · " + listOf("None", "Poor", "Fair", "Good", "Great").getOrElse(level) { "" })
        rows += Row("Country", tm.networkCountryIso.uppercase().ifBlank { "—" })
        rows += Row("Mobile data", try { if (Build.VERSION.SDK_INT >= 26 && tm.isDataEnabled) "On" else if (Build.VERSION.SDK_INT >= 26) "Off" else "—" } catch (e: Exception) { "—" })
        rows += Row("Roaming", if (tm.isNetworkRoaming) "Yes" else "No")
        return rows
    }

    data class Nearby(val ssid: String, val dbm: Int, val freq: Int, val secure: String)

    @Suppress("DEPRECATION")
    @SuppressLint("MissingPermission")
    fun scan(ctx: Context): List<Nearby> {
        val wm = ctx.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager ?: return emptyList()
        try { wm.startScan() } catch (_: Exception) { }
        return try {
            wm.scanResults.map { r ->
                val cap = r.capabilities ?: ""
                Nearby(r.SSID.ifBlank { "(hidden)" }, r.level, r.frequency, when { cap.contains("SAE") -> "WPA3"; cap.contains("WPA2") -> "WPA2"; cap.contains("WPA") -> "WPA"; cap.contains("WEP") -> "WEP"; else -> "Open" })
            }.sortedByDescending { it.dbm }
        } catch (e: Exception) { emptyList() }
    }

    /** Live bytes per second (down, up) across the whole phone. */
    fun totals(): Pair<Long, Long> = TrafficStats.getTotalRxBytes() to TrafficStats.getTotalTxBytes()
    fun mobileTotals(): Pair<Long, Long> = TrafficStats.getMobileRxBytes() to TrafficStats.getMobileTxBytes()

    /** ping via the system ping tool, or by timing a TCP connection when ICMP is blocked. */
    suspend fun ping(host: String, count: Int, onLine: (String) -> Unit): List<Double> = withContext(Dispatchers.IO) {
        val times = mutableListOf<Double>()
        try {
            val p = ProcessBuilder("ping", "-c", count.toString(), "-i", "0.4", "-W", "2", host).redirectErrorStream(true).start()
            p.inputStream.bufferedReader().forEachLine { l ->
                Regex("time=([0-9.]+)").find(l)?.groupValues?.get(1)?.toDoubleOrNull()?.let { times += it }
                if (l.isNotBlank()) android.os.Handler(android.os.Looper.getMainLooper()).post { onLine(l) }
            }
            p.waitFor()
        } catch (_: Exception) { }
        if (times.isEmpty()) {
            withContext(Dispatchers.Main) { onLine("System ping blocked — timing TCP connections to $host:443 instead") }
            repeat(count) {
                val t0 = System.nanoTime()
                val ms = try { Socket().use { s -> s.connect(InetSocketAddress(host, 443), 3000) }; (System.nanoTime() - t0) / 1e6 } catch (e: Exception) { -1.0 }
                if (ms >= 0) times += ms
                withContext(Dispatchers.Main) { onLine(if (ms >= 0) "Reply from $host: time=${"%.1f".format(ms)} ms" else "Request timed out") }
                kotlinx.coroutines.delay(400)
            }
        }
        times
    }

    suspend fun dns(host: String): List<String> = withContext(Dispatchers.IO) {
        try { InetAddress.getAllByName(host).map { (if (it is java.net.Inet6Address) "IPv6  " else "IPv4  ") + it.hostAddress } } catch (e: Exception) { listOf("Not found: ${e.message}") }
    }
}
