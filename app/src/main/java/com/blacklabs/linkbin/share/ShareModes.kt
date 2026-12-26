package com.blacklabs.linkbin.share

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiManager
import android.net.wifi.WifiNetworkSpecifier
import android.net.wifi.p2p.WifiP2pConfig
import android.net.wifi.p2p.WifiP2pDevice
import android.net.wifi.p2p.WifiP2pManager
import android.net.wifi.p2p.WifiP2pManager.ActionListener
import android.net.wifi.p2p.WifiP2pManager.Channel
import android.net.wifi.p2p.WifiP2pManager.ConnectionInfoListener
import android.net.wifi.p2p.WifiP2pManager.GroupInfoListener
import android.net.wifi.p2p.WifiP2pManager.PeerListListener
import android.net.wifi.WpsInfo
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import java.io.OutputStream
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

// ---------------------------------------------------------------------------
// QR payloads
// ---------------------------------------------------------------------------

/** LinkShare QR payloads: connect (push/pull target) and standard Wi-Fi join. */
object ShareQr {
    fun connectPayload(ip: String, port: Int, code: String, name: String, pull: Boolean): String {
        val enc = java.net.URLEncoder.encode(name, "UTF-8")
        return "linkshare://connect?ip=$ip&port=$port&code=$code&name=$enc&pull=${if (pull) 1 else 0}"
    }

    data class ConnectInfo(val ip: String, val port: Int, val code: String?, val name: String?, val pull: Boolean)

    fun parseConnect(raw: String): ConnectInfo? {
        val text = raw.trim()
        if (!text.startsWith("linkshare://")) return null
        val query = text.substringAfter('?', "")
        val params = query.split('&').mapNotNull {
            val parts = it.split('=', limit = 2)
            if (parts.size == 2) parts[0] to URLDecoder.decode(parts[1], "UTF-8") else null
        }.toMap()
        val ip = params["ip"] ?: return null
        return ConnectInfo(
            ip = ip,
            port = params["port"]?.toIntOrNull() ?: LinkShare.PORT,
            code = params["code"]?.takeIf { it.isNotBlank() },
            name = params["name"],
            pull = params["pull"] == "1",
        )
    }

    /** Standard Wi-Fi QR (any phone camera understands it). */
    fun wifiPayload(ssid: String, password: String): String {
        fun esc(s: String) = s.replace("\\", "\\\\").replace(";", "\\;").replace(",", "\\,").replace(":", "\\:")
        return "WIFI:T:WPA;S:${esc(ssid)};P:${esc(password)};;"
    }

    data class WifiInfo(val ssid: String, val password: String)

    fun parseWifi(raw: String): WifiInfo? {
        val text = raw.trim()
        if (!text.startsWith("WIFI:", ignoreCase = true)) return null
        var ssid: String? = null
        var pass = ""
        // Split on unescaped semicolons.
        val fields = mutableListOf<String>()
        val current = StringBuilder()
        var i = 5
        while (i < text.length) {
            val c = text[i]
            if (c == '\\' && i + 1 < text.length) {
                current.append(text[i + 1]); i += 2
            } else if (c == ';') {
                fields += current.toString(); current.clear(); i++
            } else {
                current.append(c); i++
            }
        }
        if (current.isNotEmpty()) fields += current.toString()
        for (field in fields) {
            when {
                field.startsWith("S:") -> ssid = field.substring(2)
                field.startsWith("P:") -> pass = field.substring(2)
            }
        }
        return ssid?.takeIf { it.isNotBlank() }?.let { WifiInfo(it, pass) }
    }
}

// ---------------------------------------------------------------------------
// Wi-Fi Direct
// ---------------------------------------------------------------------------

data class P2pConnection(
    val groupFormed: Boolean = false,
    val isGroupOwner: Boolean = false,
    val ownerIp: String? = null,
    val groupName: String? = null,
    val groupPassphrase: String? = null,
)

/**
 * Wi-Fi Direct discovery + group management. The transfer itself always rides
 * the LinkShareEngine TCP protocol: the group owner is reachable at
 * [P2pConnection.ownerIp] (usually 192.168.49.1); the non-owner's address is
 * learned from the control socket, which is why pull mode exists.
 */
class WifiDirectController(private val appContext: Context) {

    private val manager: WifiP2pManager? =
        appContext.getSystemService(Context.WIFI_P2P_SERVICE) as? WifiP2pManager
    private var channel: Channel? = null
    private var receiver: BroadcastReceiver? = null

    private val _peers = MutableStateFlow<List<SharePeer>>(emptyList())
    val peers: StateFlow<List<SharePeer>> = _peers

    private val _connection = MutableStateFlow(P2pConnection())
    val connection: StateFlow<P2pConnection> = _connection

    private val _status = MutableStateFlow<String?>(null)
    val status: StateFlow<String?> = _status

    private val _searching = MutableStateFlow(false)
    val searching: StateFlow<Boolean> = _searching

    fun isSupported(): Boolean = manager != null

    fun start() {
        val mgr = manager ?: run { _status.value = "Wi-Fi Direct is not available on this phone."; return }
        if (channel == null) {
            channel = mgr.initialize(appContext, Looper.getMainLooper(), null)
        }
        if (receiver == null) {
            val filter = IntentFilter().apply {
                addAction(WifiP2pManager.WIFI_P2P_STATE_CHANGED_ACTION)
                addAction(WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION)
                addAction(WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION)
                addAction(WifiP2pManager.WIFI_P2P_THIS_DEVICE_CHANGED_ACTION)
            }
            val r = object : BroadcastReceiver() {
                override fun onReceive(context: Context, intent: Intent) {
                    when (intent.action) {
                        WifiP2pManager.WIFI_P2P_STATE_CHANGED_ACTION -> {
                            val state = intent.getIntExtra(WifiP2pManager.EXTRA_WIFI_STATE, -1)
                            if (state != WifiP2pManager.WIFI_P2P_STATE_ENABLED) {
                                _status.value = "Wi-Fi is off. Turn Wi-Fi on for Wi-Fi Direct."
                            }
                        }
                        WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION -> requestPeers()
                        WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION -> requestConnectionInfo()
                    }
                }
            }
            receiver = r
            try {
                if (Build.VERSION.SDK_INT >= 33) {
                    appContext.registerReceiver(r, filter, Context.RECEIVER_NOT_EXPORTED)
                } else {
                    @Suppress("UnspecifiedRegisterReceiverFlag")
                    appContext.registerReceiver(r, filter)
                }
            } catch (_: Throwable) { }
        }
        discover()
        requestConnectionInfo()
    }

    fun discover() {
        val mgr = manager ?: return
        val ch = channel ?: return
        _searching.value = true
        try {
            mgr.discoverPeers(ch, object : ActionListener {
                override fun onSuccess() { _status.value = "Searching for nearby LinkShare phones…" }
                override fun onFailure(reason: Int) {
                    _searching.value = false
                    _status.value = when (reason) {
                        WifiP2pManager.P2P_UNSUPPORTED -> "Wi-Fi Direct is not supported on this phone."
                        WifiP2pManager.BUSY -> "Wi-Fi Direct is busy — try again in a moment."
                        else -> "Could not start Wi-Fi Direct search (error $reason). Check the Nearby devices permission."
                    }
                }
            })
        } catch (_: SecurityException) {
            _searching.value = false
            _status.value = "Permission missing: allow Nearby Wi-Fi devices (or Location on older Android) for Wi-Fi Direct."
        } catch (_: Throwable) {
            _searching.value = false
        }
    }

    private fun requestPeers() {
        val mgr = manager ?: return
        val ch = channel ?: return
        try {
            mgr.requestPeers(ch, PeerListListener { peerList ->
                _peers.value = peerList.deviceList.map { device: WifiP2pDevice ->
                    SharePeer(
                        name = device.deviceName?.takeIf { it.isNotBlank() } ?: "Wi-Fi Direct device",
                        host = null,
                        p2pAddress = device.deviceAddress,
                        source = SharePeer.Source.WIFI_DIRECT,
                    )
                }.sortedBy { it.name.lowercase() }
            })
        } catch (_: SecurityException) {
            _status.value = "Permission missing for Wi-Fi Direct peer list."
        } catch (_: Throwable) { }
    }

    fun requestConnectionInfo() {
        val mgr = manager ?: return
        val ch = channel ?: return
        try {
            mgr.requestConnectionInfo(ch, ConnectionInfoListener { info ->
                val ownerIp = info.groupOwnerAddress?.hostAddress
                _connection.value = _connection.value.copy(
                    groupFormed = info.groupFormed,
                    isGroupOwner = info.isGroupOwner,
                    ownerIp = ownerIp,
                )
                if (info.groupFormed) requestGroupInfo()
            })
        } catch (_: Throwable) { }
    }

    private fun requestGroupInfo() {
        val mgr = manager ?: return
        val ch = channel ?: return
        try {
            mgr.requestGroupInfo(ch, GroupInfoListener { group ->
                if (group != null) {
                    _connection.value = _connection.value.copy(
                        groupName = group.networkName,
                        groupPassphrase = try { group.passphrase } catch (_: Throwable) { null },
                    )
                }
            })
        } catch (_: SecurityException) {
            // Passphrase needs location/nearby permission on some versions; name still shows via connection info path.
        } catch (_: Throwable) { }
    }

    /** Ask to connect to a discovered peer (they confirm on their phone). */
    fun connect(peer: SharePeer) {
        val mgr = manager ?: return
        val ch = channel ?: return
        val address = peer.p2pAddress ?: return
        val config = WifiP2pConfig().apply {
            deviceAddress = address
            wps.setup = WpsInfo.PBC
            // Prefer the receiver as group owner: sender asks with low intent.
            groupOwnerIntent = 0
        }
        try {
            mgr.connect(ch, config, object : ActionListener {
                override fun onSuccess() { _status.value = "Connecting to ${peer.name} — accept the invite on their phone." }
                override fun onFailure(reason: Int) {
                    _status.value = "Could not connect to ${peer.name} (error $reason). Make sure LinkShare is open there in Receive mode."
                }
            })
        } catch (_: SecurityException) {
            _status.value = "Permission missing: allow Nearby Wi-Fi devices (or Location on older Android)."
        } catch (_: Throwable) { }
    }

    /** Create a group we own (receiver-hosts flow; we get the owner IP). */
    fun createGroup() {
        val mgr = manager ?: return
        val ch = channel ?: return
        try {
            mgr.createGroup(ch, object : ActionListener {
                override fun onSuccess() {
                    _status.value = "Wi-Fi Direct group created. The sender can now join it."
                    requestConnectionInfo()
                }
                override fun onFailure(reason: Int) {
                    _status.value = when (reason) {
                        WifiP2pManager.BUSY -> "A group may already exist — leave it first, then retry."
                        else -> "Could not create a Wi-Fi Direct group (error $reason). Check permissions and that Wi-Fi is on."
                    }
                    requestConnectionInfo()
                }
            })
        } catch (_: SecurityException) {
            _status.value = "Permission missing: allow Nearby Wi-Fi devices (or Location on older Android)."
        } catch (_: Throwable) { }
    }

    fun removeGroup() {
        val mgr = manager ?: return
        val ch = channel ?: return
        try {
            mgr.removeGroup(ch, object : ActionListener {
                override fun onSuccess() { _connection.value = P2pConnection(); _status.value = "Left the Wi-Fi Direct group." }
                override fun onFailure(reason: Int) { requestConnectionInfo() }
            })
        } catch (_: Throwable) { }
    }

    fun stop() {
        val mgr = manager
        val ch = channel
        if (mgr != null && ch != null) {
            try { mgr.stopPeerDiscovery(ch, null) } catch (_: Throwable) { }
        }
        _searching.value = false
        receiver?.let { try { appContext.unregisterReceiver(it) } catch (_: Throwable) { } }
        receiver = null
    }
}

// ---------------------------------------------------------------------------
// Hotspot host + join
// ---------------------------------------------------------------------------

data class HotspotInfo(val ssid: String, val password: String, val ips: List<String>)

/**
 * Local-only hotspot hosting (Android 8+). Honest limits, surfaced in the UI:
 * some carriers/OEMs block it, it has no internet, and only one hotspot can
 * run at a time. When it fails we guide the user to system tethering settings
 * and the same QR/IP flow works with a manually enabled hotspot.
 */
class HotspotHost(private val appContext: Context) {

    private var reservation: WifiManager.LocalOnlyHotspotReservation? = null

    private val _info = MutableStateFlow<HotspotInfo?>(null)
    val info: StateFlow<HotspotInfo?> = _info

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    private val _starting = MutableStateFlow(false)
    val starting: StateFlow<Boolean> = _starting

    fun start() {
        if (_info.value != null || _starting.value) return
        if (Build.VERSION.SDK_INT < 26) {
            _error.value = "This Android version can't start a hotspot from an app. Enable your phone hotspot in Settings, then use the IP + code below."
            return
        }
        val wifi = appContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        if (wifi == null) {
            _error.value = "Wi-Fi service unavailable on this phone."
            return
        }
        _starting.value = true
        _error.value = null
        try {
            wifi.startLocalOnlyHotspot(object : WifiManager.LocalOnlyHotspotCallback() {
                override fun onStarted(res: WifiManager.LocalOnlyHotspotReservation) {
                    reservation = res
                    _starting.value = false
                    val (ssid, pass) = extractCredentials(res)
                    _info.value = HotspotInfo(
                        ssid = ssid ?: "LinkShare hotspot",
                        password = pass ?: "",
                        ips = LinkShare.allIpv4(),
                    )
                }

                override fun onStopped() {
                    reservation = null
                    _info.value = null
                    _starting.value = false
                }

                override fun onFailed(reason: Int) {
                    _starting.value = false
                    _error.value = when (reason) {
                        WifiManager.LocalOnlyHotspotCallback.ERROR_TETHERING_DISALLOWED ->
                            "Your carrier or phone settings block app hotspots. Enable your phone hotspot manually in Settings, then share the IP + code below."
                        WifiManager.LocalOnlyHotspotCallback.ERROR_INCOMPATIBLE_MODE ->
                            "Another hotspot or Wi-Fi mode is already running. Turn it off, or use it as-is with the IP + code below."
                        else ->
                            "Hotspot could not start (error $reason). Enable your phone hotspot manually in Settings, then share the IP + code below."
                    }
                }
            }, Handler(Looper.getMainLooper()))
        } catch (_: SecurityException) {
            _starting.value = false
            _error.value = "Permission missing: allow Nearby Wi-Fi devices (or Location on older Android) to start a hotspot."
        } catch (e: Throwable) {
            _starting.value = false
            _error.value = "Hotspot could not start (${e.message ?: "unknown error"}). Enable it manually in Settings instead."
        }
    }

    @Suppress("DEPRECATION")
    private fun extractCredentials(res: WifiManager.LocalOnlyHotspotReservation): Pair<String?, String?> {
        return try {
            if (Build.VERSION.SDK_INT >= 30) {
                val config = res.softApConfiguration
                val ssid = if (Build.VERSION.SDK_INT >= 33) {
                    try { config?.wifiSsid?.toString()?.trim('"') } catch (_: Throwable) { config?.ssid }
                } else config?.ssid
                ssid to config?.passphrase
            } else {
                val config = res.wifiConfiguration
                config?.SSID?.trim('"') to config?.preSharedKey?.trim('"')
            }
        } catch (_: Throwable) { null to null }
    }

    fun stop() {
        try { reservation?.close() } catch (_: Throwable) { }
        reservation = null
        _info.value = null
        _starting.value = false
    }

    companion object {
        fun openTetheringSettings(ctx: Context) {
            val intents = listOf(
                Intent("android.settings.TETHER_SETTINGS"),
                Intent(Settings.ACTION_WIFI_SETTINGS),
                Intent(Settings.ACTION_SETTINGS),
            )
            for (intent in intents) {
                try {
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    ctx.startActivity(intent)
                    return
                } catch (_: Throwable) { }
            }
        }
    }
}

/**
 * Join a peer's hotspot via WifiNetworkSpecifier (Android 10+): the system
 * shows its own approval dialog — Android does not allow silent joins.
 * The returned [Network] is used to bind transfer sockets.
 */
class HotspotJoiner(private val appContext: Context) {

    private var callback: ConnectivityManager.NetworkCallback? = null

    private val _joined = MutableStateFlow<Network?>(null)
    val joined: StateFlow<Network?> = _joined

    private val _status = MutableStateFlow<String?>(null)
    val status: StateFlow<String?> = _status

    fun join(ssid: String, password: String, onResult: (Network?) -> Unit) {
        if (Build.VERSION.SDK_INT < 29) {
            _status.value = "Join the hotspot \"$ssid\" in Wi-Fi Settings, then come back and tap Connect."
            onResult(null)
            return
        }
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        if (cm == null) { onResult(null); return }
        release()
        val specifier = WifiNetworkSpecifier.Builder()
            .setSsid(ssid)
            .apply { if (password.isNotBlank()) setWpa2Passphrase(password) }
            .build()
        val request = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .removeCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .setNetworkSpecifier(specifier)
            .build()
        val cb = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                _joined.value = network
                _status.value = "Joined \"$ssid\"."
                onResult(network)
            }
            override fun onUnavailable() {
                _status.value = "Could not join \"$ssid\". Check the password, or join it in Wi-Fi Settings."
                onResult(null)
            }
            override fun onLost(network: Network) {
                if (_joined.value == network) _joined.value = null
            }
        }
        callback = cb
        _status.value = "Asking Android to join \"$ssid\" — approve the system dialog."
        try {
            cm.requestNetwork(request, cb, 60_000)
        } catch (e: Throwable) {
            _status.value = "Join request failed (${e.message ?: "unknown"}). Join \"$ssid\" in Wi-Fi Settings instead."
            onResult(null)
        }
    }

    fun release() {
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        callback?.let { try { cm?.unregisterNetworkCallback(it) } catch (_: Throwable) { } }
        callback = null
        _joined.value = null
    }
}

// ---------------------------------------------------------------------------
// Installed apps (send APKs)
// ---------------------------------------------------------------------------

data class InstalledApp(
    val label: String,
    val packageName: String,
    val sizeBytes: Long,
    val baseApkPath: String,
    val splitApkPaths: List<String>,
    val updatedSystem: Boolean,
)

object InstalledApps {
    fun list(ctx: Context): List<InstalledApp> {
        val pm = ctx.packageManager
        val apps = try { pm.getInstalledApplications(0) } catch (_: Throwable) { emptyList() }
        return apps.mapNotNull { info: ApplicationInfo ->
            val isSystem = (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            val isUpdatedSystem = (info.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
            if (isSystem && !isUpdatedSystem) return@mapNotNull null
            if (info.packageName == ctx.packageName) return@mapNotNull null
            val base = info.sourceDir ?: return@mapNotNull null
            val splits = info.splitSourceDirs?.toList() ?: emptyList()
            var size = 0L
            try { size += File(base).length() } catch (_: Throwable) { }
            splits.forEach { try { size += File(it).length() } catch (_: Throwable) { } }
            InstalledApp(
                label = try { pm.getApplicationLabel(info).toString() } catch (_: Throwable) { info.packageName },
                packageName = info.packageName,
                sizeBytes = size,
                baseApkPath = base,
                splitApkPaths = splits,
                updatedSystem = isUpdatedSystem,
            )
        }.sortedBy { it.label.lowercase() }
    }

    /** Queue items for an app: base APK plus any split APKs, clearly named. */
    fun toShareItems(app: InstalledApp): List<ShareItem> {
        val safeLabel = app.label.replace(Regex("[^A-Za-z0-9 _.-]"), "").trim().ifBlank { app.packageName }
        val items = mutableListOf(
            ShareItem.fromFile(File(app.baseApkPath), "$safeLabel.apk", detail = app.packageName),
        )
        app.splitApkPaths.forEachIndexed { i, path ->
            val splitName = File(path).name.removeSuffix(".apk")
            items += ShareItem.fromFile(
                File(path), "$safeLabel-$splitName.apk",
                detail = "${app.packageName} (split ${i + 1}/${app.splitApkPaths.size})",
            )
        }
        return items
    }
}

// ---------------------------------------------------------------------------
// Browser share: raw-socket HTTP server (no new dependencies)
// ---------------------------------------------------------------------------

/**
 * Serves queued files to any device with a browser on the same network, and
 * accepts uploads back. Honest limit shown in UI: while this is on, anyone on
 * the network who has the address can download — turn it off when done.
 */
class BrowserShareServer(
    private val appContext: Context,
    private val inboxDir: () -> File,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile private var serverSocket: ServerSocket? = null
    @Volatile private var items: List<ShareItem> = emptyList()

    private val _running = MutableStateFlow(false)
    val running: StateFlow<Boolean> = _running

    private val _url = MutableStateFlow<String?>(null)
    val url: StateFlow<String?> = _url

    private val _uploads = MutableStateFlow<List<String>>(emptyList())
    val uploads: StateFlow<List<String>> = _uploads

    private val _downloads = MutableStateFlow(0)
    val downloads: StateFlow<Int> = _downloads

    fun start(shareItems: List<ShareItem>) {
        items = shareItems
        if (serverSocket != null) { refreshUrl(); return }
        scope.launch {
            try {
                val ss = ServerSocket(LinkShare.HTTP_PORT)
                ss.reuseAddress = true
                serverSocket = ss
                _running.value = true
                refreshUrl()
                while (!ss.isClosed) {
                    val socket = try { ss.accept() } catch (_: Throwable) { break }
                    scope.launch { handle(socket) }
                }
            } catch (_: Throwable) {
                _running.value = false
                _url.value = null
            }
        }
    }

    fun updateItems(shareItems: List<ShareItem>) { items = shareItems }

    fun stop() {
        try { serverSocket?.close() } catch (_: Throwable) { }
        serverSocket = null
        _running.value = false
        _url.value = null
    }

    private fun refreshUrl() {
        val ip = LinkShare.localIpv4()
        _url.value = ip?.let { "http://$it:${LinkShare.HTTP_PORT}" }
    }

    private fun handle(socket: Socket) {
        try {
            socket.soTimeout = 120_000
            val input = BufferedInputStream(socket.getInputStream(), 64 * 1024)
            val out = BufferedOutputStream(socket.getOutputStream(), LinkShare.BUFFER_BYTES)
            val requestLine = readAsciiLine(input) ?: return
            val parts = requestLine.split(' ')
            if (parts.size < 2) return
            val method = parts[0].uppercase()
            val path = parts[1].substringBefore('?')
            val headers = HashMap<String, String>()
            while (true) {
                val line = readAsciiLine(input) ?: break
                if (line.isEmpty()) break
                val idx = line.indexOf(':')
                if (idx > 0) headers[line.substring(0, idx).trim().lowercase()] = line.substring(idx + 1).trim()
            }
            when {
                method == "GET" && (path == "/" || path == "/index.html") -> serveIndex(out)
                method == "GET" && path.startsWith("/file/") -> {
                    val index = path.removePrefix("/file/").toIntOrNull()
                    val item = index?.let { items.getOrNull(it) }
                    if (item == null) serve404(out) else serveFile(out, item, headers["range"])
                }
                method == "GET" && path == "/all.zip" -> serveZip(out)
                method == "POST" && path == "/upload" -> handleUpload(input, out, headers)
                else -> serve404(out)
            }
            out.flush()
        } catch (_: Throwable) {
            // Browser went away mid-download; nothing to fix.
        } finally {
            try { socket.close() } catch (_: Throwable) { }
        }
    }

    private fun readAsciiLine(input: InputStream): String? {
        val sb = StringBuilder()
        var prev = -1
        while (sb.length < 16 * 1024) {
            val b = input.read()
            if (b < 0) return if (sb.isEmpty()) null else sb.toString()
            if (b == '\n'.code) return sb.toString().trimEnd('\r')
            sb.append(b.toChar())
            prev = b
        }
        return sb.toString()
    }

    private fun writeHeaders(out: OutputStream, status: String, headers: List<Pair<String, String>>) {
        val sb = StringBuilder("HTTP/1.1 $status\r\n")
        headers.forEach { (k, v) -> sb.append("$k: $v\r\n") }
        sb.append("Connection: close\r\n\r\n")
        out.write(sb.toString().toByteArray(Charsets.UTF_8))
    }

    private fun htmlEscape(s: String): String = s
        .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
        .replace("\"", "&quot;")

    private fun serveIndex(out: OutputStream) {
        val device = htmlEscape(LinkShare.deviceName(appContext))
        val rows = items.mapIndexed { i, item ->
            """<a class="file" href="/file/$i"><span class="name">${htmlEscape(item.name)}</span><span class="size">${LinkShare.fmtBytes(item.size)}</span></a>"""
        }.joinToString("\n")
        val emptyNote = if (items.isEmpty()) "<p class=\"note\">No files queued yet. Add files in LinkShare, then refresh.</p>" else ""
        val zipLink = if (items.size > 1) """<a class="zip" href="/all.zip">Download all as ZIP (${LinkShare.fmtBytes(items.sumOf { it.size })})</a>""" else ""
        val html = """<!DOCTYPE html>
<html lang="en"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>LinkShare — $device</title>
<style>
body{font-family:system-ui,-apple-system,sans-serif;background:#0b1624;color:#eaf0f7;margin:0;padding:24px}
.card{max-width:640px;margin:0 auto}
h1{font-size:28px;margin:8px 0 4px}.sub{color:#9fb4c8;margin:0 0 20px}
.file{display:flex;justify-content:space-between;gap:16px;background:#14243a;color:#eaf0f7;
text-decoration:none;padding:16px;border-radius:14px;margin:10px 0}
.name{word-break:break-all}.size{color:#3fc4b2;white-space:nowrap;font-weight:600}
.zip{display:block;text-align:center;background:#009e8c;color:#fff;text-decoration:none;
padding:16px;border-radius:14px;margin:16px 0;font-weight:700}
.upload{background:#14243a;padding:16px;border-radius:14px;margin-top:24px}
button{background:#ffc857;border:0;padding:12px 20px;border-radius:10px;font-weight:700;cursor:pointer}
.note{color:#9fb4c8}.bolt{color:#ffc857}
</style></head><body><div class="card">
<h1>LinkShare <span class="bolt">&#9889;</span></h1>
<p class="sub">Files from $device — tap to download. Keep LinkShare open on the phone while downloading.</p>
$emptyNote
$rows
$zipLink
<div class="upload">
<h3>Send files to $device</h3>
<form method="post" action="/upload" enctype="multipart/form-data">
<input type="file" name="files" multiple>
<button type="submit">Upload</button>
</form>
<p class="note">Uploads land in Downloads/LinkShare on the phone.</p>
</div>
</div></body></html>"""
        val bytes = html.toByteArray(Charsets.UTF_8)
        writeHeaders(out, "200 OK", listOf(
            "Content-Type" to "text/html; charset=utf-8",
            "Content-Length" to bytes.size.toString(),
            "Cache-Control" to "no-store",
        ))
        out.write(bytes)
    }

    private fun openItemStream(item: ShareItem): InputStream? = try {
        when {
            item.path != null -> FileInputStream(item.path)
            item.uri != null -> appContext.contentResolver.openInputStream(item.uri)
            else -> null
        }
    } catch (_: Throwable) { null }

    private fun serveFile(out: OutputStream, item: ShareItem, rangeHeader: String?) {
        val stream = openItemStream(item)
        if (stream == null) { serve404(out); return }
        _downloads.value += 1
        var start = 0L
        var end = item.size - 1
        var partial = false
        if (rangeHeader != null && rangeHeader.startsWith("bytes=") && item.size > 0) {
            val spec = rangeHeader.removePrefix("bytes=").substringBefore(',')
            val bounds = spec.split('-', limit = 2)
            val from = bounds.getOrNull(0)?.toLongOrNull()
            val to = bounds.getOrNull(1)?.toLongOrNull()
            if (from != null) {
                start = from.coerceIn(0, item.size - 1)
                end = (to ?: (item.size - 1)).coerceIn(start, item.size - 1)
                partial = true
            }
        }
        val length = if (item.size == 0L) 0 else end - start + 1
        val headers = mutableListOf(
            "Content-Type" to item.mime,
            "Content-Length" to length.toString(),
            "Accept-Ranges" to "bytes",
            "Content-Disposition" to "attachment; filename=\"${item.name.replace("\"", "")}\"",
        )
        if (partial) headers += "Content-Range" to "bytes $start-$end/${item.size}"
        writeHeaders(out, if (partial) "206 Partial Content" else "200 OK", headers)
        stream.use { s ->
            var skipped = 0L
            while (skipped < start) {
                val n = s.skip(start - skipped)
                if (n <= 0) { if (s.read() < 0) return; skipped++ } else skipped += n
            }
            val buffer = ByteArray(LinkShare.BUFFER_BYTES)
            var remaining = length
            while (remaining > 0) {
                val read = s.read(buffer, 0, minOf(remaining, buffer.size.toLong()).toInt())
                if (read < 0) break
                out.write(buffer, 0, read)
                remaining -= read
            }
        }
    }

    private fun serveZip(out: OutputStream) {
        _downloads.value += 1
        writeHeaders(out, "200 OK", listOf(
            "Content-Type" to "application/zip",
            "Content-Disposition" to "attachment; filename=\"LinkShare.zip\"",
        ))
        val zip = ZipOutputStream(out)
        zip.setLevel(0) // stored blocks: full speed, files are usually already compressed
        val buffer = ByteArray(LinkShare.BUFFER_BYTES)
        val usedNames = HashSet<String>()
        for (item in items) {
            var entryName = item.name
            var n = 1
            while (!usedNames.add(entryName)) {
                val base = item.name.substringBeforeLast('.', item.name)
                val ext = item.name.substringAfterLast('.', "")
                entryName = if (ext.isEmpty()) "$base ($n)" else "$base ($n).$ext"
                n++
            }
            val stream = openItemStream(item) ?: continue
            zip.putNextEntry(ZipEntry(entryName))
            stream.use { s ->
                while (true) {
                    val read = s.read(buffer)
                    if (read < 0) break
                    zip.write(buffer, 0, read)
                }
            }
            zip.closeEntry()
        }
        zip.finish()
        zip.flush()
    }

    private fun serve404(out: OutputStream) {
        val bytes = "Not found".toByteArray(Charsets.UTF_8)
        writeHeaders(out, "404 Not Found", listOf(
            "Content-Type" to "text/plain",
            "Content-Length" to bytes.size.toString(),
        ))
        out.write(bytes)
    }

    // -- multipart upload -----------------------------------------------------

    private fun handleUpload(input: BufferedInputStream, out: OutputStream, headers: Map<String, String>) {
        val contentType = headers["content-type"] ?: ""
        val boundary = contentType.substringAfter("boundary=", "").trim().trim('"')
        if (boundary.isBlank()) { serve404(out); return }
        val reader = MultipartReader(input)
        val saved = mutableListOf<String>()
        // Skip preamble up to the first boundary line.
        var line = reader.readLine()
        while (line != null && line != "--$boundary") line = reader.readLine()
        while (true) {
            // Part headers.
            var disposition = ""
            while (true) {
                val headerLine = reader.readLine() ?: break
                if (headerLine.isEmpty()) break
                if (headerLine.lowercase().startsWith("content-disposition:")) disposition = headerLine
            }
            val filename = Regex("filename=\"([^\"]*)\"").find(disposition)?.groupValues?.get(1)
            val delimiter = "\r\n--$boundary".toByteArray(Charsets.UTF_8)
            if (!filename.isNullOrBlank()) {
                val safe = LinkShare.safeFileName(filename)
                var target = File(inboxDir(), safe)
                if (target.exists()) {
                    val base = safe.substringBeforeLast('.', safe)
                    val ext = safe.substringAfterLast('.', "")
                    var n = 1
                    while (target.exists()) {
                        target = File(inboxDir(), if (ext.isEmpty()) "$base ($n)" else "$base ($n).$ext")
                        n++
                    }
                }
                BufferedOutputStream(target.outputStream(), LinkShare.BUFFER_BYTES).use { fileOut ->
                    reader.copyUntil(delimiter, fileOut)
                }
                saved += target.name
                try {
                    android.media.MediaScannerConnection.scanFile(
                        appContext, arrayOf(target.absolutePath),
                        arrayOf(LinkShare.mimeForName(target.name)), null,
                    )
                } catch (_: Throwable) { }
            } else {
                reader.copyUntil(delimiter, null)
            }
            // After the delimiter: "--" ends the body, CRLF starts the next part.
            val tail = reader.readLine() ?: break
            if (tail.startsWith("--")) break
        }
        if (saved.isNotEmpty()) {
            _uploads.value = saved + _uploads.value
            ShareHistory.add(
                appContext,
                HistoryEntry(
                    id = java.util.UUID.randomUUID().toString(),
                    atMillis = System.currentTimeMillis(),
                    direction = TransferDirection.RECEIVE,
                    peerName = "Browser upload",
                    fileCount = saved.size,
                    totalBytes = saved.sumOf { try { File(inboxDir(), it).length() } catch (_: Throwable) { 0L } },
                    status = "Received",
                    firstFileName = saved.first(),
                    savedDir = inboxDir().absolutePath,
                ),
            )
        }
        val html = """<!DOCTYPE html><html><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>LinkShare</title></head>
<body style="font-family:system-ui;background:#0b1624;color:#eaf0f7;padding:24px;text-align:center">
<h2>Uploaded ${saved.size} file(s) &#9889;</h2>
<p>${saved.joinToString("<br>") { htmlEscape(it) }}</p>
<p><a href="/" style="color:#3fc4b2">Back to LinkShare</a></p>
</body></html>"""
        val bytes = html.toByteArray(Charsets.UTF_8)
        writeHeaders(out, "200 OK", listOf(
            "Content-Type" to "text/html; charset=utf-8",
            "Content-Length" to bytes.size.toString(),
        ))
        out.write(bytes)
    }

    /**
     * Minimal streaming multipart reader: line reads for headers, and a
     * rolling-buffer scan for the part delimiter so big uploads never sit
     * in memory.
     */
    private class MultipartReader(private val input: InputStream) {
        private var buffer = ByteArray(128 * 1024)
        private var pos = 0
        private var len = 0
        private var eof = false

        private fun fill(): Boolean {
            if (eof) return false
            if (pos > 0) {
                System.arraycopy(buffer, pos, buffer, 0, len - pos)
                len -= pos
                pos = 0
            }
            if (len == buffer.size) {
                buffer = buffer.copyOf(buffer.size * 2)
            }
            val read = input.read(buffer, len, buffer.size - len)
            if (read < 0) { eof = true; return len > 0 }
            len += read
            return true
        }

        fun readLine(): String? {
            val sb = StringBuilder()
            while (true) {
                if (pos >= len) {
                    if (!fill()) return if (sb.isEmpty()) null else sb.toString()
                    if (pos >= len) return if (sb.isEmpty()) null else sb.toString()
                }
                val b = buffer[pos++].toInt() and 0xFF
                if (b == '\n'.code) return sb.toString().trimEnd('\r')
                sb.append(b.toChar())
                if (sb.length > 32 * 1024) return sb.toString()
            }
        }

        /** Copy bytes to [out] (or discard) until [delimiter]; consumes it. */
        fun copyUntil(delimiter: ByteArray, out: OutputStream?) {
            while (true) {
                val available = len - pos
                if (available <= 0) {
                    if (!fill()) return
                    continue
                }
                val found = indexOf(delimiter, pos, len)
                if (found >= 0) {
                    if (found > pos) out?.write(buffer, pos, found - pos)
                    pos = found + delimiter.size
                    return
                }
                // No full match: flush everything except a possible partial
                // delimiter at the tail, then refill.
                val keep = delimiter.size - 1
                val flushable = available - keep
                if (flushable > 0) {
                    out?.write(buffer, pos, flushable)
                    pos += flushable
                }
                if (!fill()) {
                    // EOF without delimiter: flush the rest and stop.
                    if (len > pos) out?.write(buffer, pos, len - pos)
                    pos = len
                    return
                }
            }
        }

        private fun indexOf(needle: ByteArray, from: Int, to: Int): Int {
            val last = to - needle.size
            var i = from
            while (i <= last) {
                if (buffer[i] == needle[0]) {
                    var j = 1
                    while (j < needle.size && buffer[i + j] == needle[j]) j++
                    if (j == needle.size) return i
                }
                i++
            }
            return -1
        }
    }
}
