package com.blacklabs.linkbin.ui.share

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiTethering
import com.blacklabs.linkbin.ui.common.AlertDialog
import com.blacklabs.linkbin.ui.common.OnResumeEffect
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.blacklabs.linkbin.share.BrowserShareServer
import com.blacklabs.linkbin.share.HistoryEntry
import com.blacklabs.linkbin.share.HotspotHost
import com.blacklabs.linkbin.share.HotspotJoiner
import com.blacklabs.linkbin.share.InstalledApp
import com.blacklabs.linkbin.share.InstalledApps
import com.blacklabs.linkbin.share.LinkShare
import com.blacklabs.linkbin.share.LinkShareEngine
import com.blacklabs.linkbin.share.LinkShareServiceControl
import com.blacklabs.linkbin.share.ShareHistory
import com.blacklabs.linkbin.share.ShareItem
import com.blacklabs.linkbin.share.SharePeer
import com.blacklabs.linkbin.share.ShareQr
import com.blacklabs.linkbin.share.TransferDirection
import com.blacklabs.linkbin.share.TransferState
import com.blacklabs.linkbin.share.TransferStatus
import com.blacklabs.linkbin.share.WifiDirectController
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * LinkShare — Zapya-class sharing inside LinkBin.
 *
 * Coordinator integration:
 *  - Entry: `LinkShareScreen(onBack = { ... })`
 *  - Shortcut intent action: `com.blacklabs.linkbin.OPEN_LINKSHARE`
 *    (icon `@drawable/ic_linkshare`, target MainActivity, like OPEN_CLONE).
 *  - Manifest additions needed: NEARBY_WIFI_DEVICES (API 33+, neverForLocation),
 *    CHANGE_WIFI_MULTICAST_STATE (NSD reliability), and optionally the
 *    LinkShareService foreground service (dataSync) + FOREGROUND_SERVICE /
 *    FOREGROUND_SERVICE_DATA_SYNC. Everything degrades gracefully until then.
 */
class LinkShareController(appContext: Context) {
    val engine = LinkShareEngine(appContext)
    val wifiDirect = WifiDirectController(appContext)
    val hotspotHost = HotspotHost(appContext)
    val hotspotJoiner = HotspotJoiner(appContext)
    val browser = BrowserShareServer(appContext) { engine.inboxDir() }
    val queue: SnapshotStateList<ShareItem> = mutableStateListOf()

    init {
        engine.eventListener = { state -> LinkShareServiceControl.onTransferState(appContext, state) }
    }

    fun shutdownIdle() {
        if (engine.isBusy()) return
        engine.stopAdvertise()
        engine.stopDiscover()
        engine.stopServer()
        engine.clearOutgoing()
        wifiDirect.stop()
        hotspotHost.stop()
        hotspotJoiner.release()
        browser.stop()
    }
}

/** Process-wide session so a running transfer survives leaving the screen. */
object LinkShareSession {
    @Volatile var controller: LinkShareController? = null
}

private enum class ShareTab { SEND, RECEIVE, HISTORY }
private enum class ShareMode { LAN, DIRECT, HOTSPOT, BROWSER }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LinkShareScreen(onBack: () -> Unit = {}) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val controller = remember {
        LinkShareSession.controller ?: LinkShareController(ctx.applicationContext).also {
            LinkShareSession.controller = it
        }
    }
    val engine = controller.engine

    var tab by remember { mutableStateOf(ShareTab.SEND) }
    var mode by remember { mutableStateOf(ShareMode.LAN) }
    var notice by remember { mutableStateOf<String?>(null) }
    var showApps by remember { mutableStateOf(false) }
    com.blacklabs.linkbin.InnerBackHandler(showApps || tab != ShareTab.SEND) {
        if (showApps) showApps = false else tab = ShareTab.SEND
    }
    var permissionTick by remember { mutableStateOf(0) }
    // Re-check on return from Android Settings too, not only after the in-app
    // permission request, or the permission note stays stale after allowing it there.
    OnResumeEffect { permissionTick++ }

    val transfer by engine.transfer.collectAsState()
    val incoming by engine.incoming.collectAsState()
    val pullRequest by engine.pullRequest.collectAsState()
    val peers by engine.peers.collectAsState()
    val advertising by engine.advertising.collectAsState()
    val p2pPeers by controller.wifiDirect.peers.collectAsState()
    val p2pConnection by controller.wifiDirect.connection.collectAsState()
    val p2pStatus by controller.wifiDirect.status.collectAsState()
    val hotspotInfo by controller.hotspotHost.info.collectAsState()
    val hotspotError by controller.hotspotHost.error.collectAsState()
    val hotspotStarting by controller.hotspotHost.starting.collectAsState()
    val joinedNetwork by controller.hotspotJoiner.joined.collectAsState()
    val joinStatus by controller.hotspotJoiner.status.collectAsState()
    val browserRunning by controller.browser.running.collectAsState()
    val browserUrl by controller.browser.url.collectAsState()
    val browserUploads by controller.browser.uploads.collectAsState()
    val browserDownloads by controller.browser.downloads.collectAsState()

    val queue = controller.queue
    val queueBytes = queue.sumOf { it.size }

    // Manual-entry fields.
    var manualIp by remember { mutableStateOf("") }
    var manualCode by remember { mutableStateOf("") }
    var joinSsid by remember { mutableStateOf("") }
    var joinPassword by remember { mutableStateOf("") }

    fun addUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        scope.launch {
            val items = withContext(Dispatchers.IO) {
                uris.mapNotNull { ShareItem.fromUri(ctx, it) }
            }
            val existing = queue.map { it.id }.toSet()
            queue.addAll(items.filter { it.id !in existing })
            if (items.isEmpty()) notice = "Those files could not be read."
        }
    }

    val visualPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(100),
    ) { uris -> addUris(uris) }

    val documentPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris -> addUris(uris) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { permissionTick++ }

    fun hasPermission(permission: String): Boolean =
        ContextCompat.checkSelfPermission(ctx, permission) == PackageManager.PERMISSION_GRANTED

    val nearbyPermission = if (Build.VERSION.SDK_INT >= 33) {
        Manifest.permission.NEARBY_WIFI_DEVICES
    } else {
        Manifest.permission.ACCESS_FINE_LOCATION
    }
    // permissionTick in the key refreshes this after a permission request.
    val nearbyGranted = remember(permissionTick, nearbyPermission) { hasPermission(nearbyPermission) }

    fun handleScanned(raw: String) {
        val connect = ShareQr.parseConnect(raw)
        val wifi = ShareQr.parseWifi(raw)
        when {
            connect != null && connect.pull -> {
                engine.pullFrom(
                    connect.ip, connect.port, connect.code,
                    connect.name ?: "LinkShare phone", "QR code", joinedNetwork,
                )
            }
            connect != null -> {
                if (queue.isEmpty()) {
                    manualIp = connect.ip
                    manualCode = connect.code ?: ""
                    tab = ShareTab.SEND
                    notice = "Receiver found (${connect.name ?: connect.ip}). Pick files, then tap Connect & send."
                } else {
                    engine.sendTo(
                        connect.ip, connect.port, queue.toList(), connect.code,
                        connect.name ?: "LinkShare phone", "QR code", joinedNetwork,
                    )
                }
            }
            wifi != null -> {
                joinSsid = wifi.ssid
                joinPassword = wifi.password
                mode = ShareMode.HOTSPOT
                controller.hotspotJoiner.join(wifi.ssid, wifi.password) { network ->
                    notice = if (network != null) {
                        "Joined \"${wifi.ssid}\". Now scan their LinkShare QR or enter their IP + code."
                    } else {
                        "Join \"${wifi.ssid}\" in Wi-Fi Settings if the system dialog was declined, then enter their IP + code."
                    }
                }
            }
            raw.trim().matches(Regex("""\d{1,3}(\.\d{1,3}){3}(:\d+)?""")) -> {
                manualIp = raw.trim().substringBefore(':')
                notice = "Address filled in. Add the receiver's code (optional) and tap Connect & send."
            }
            else -> notice = "That QR code is not a LinkShare or Wi-Fi code."
        }
    }

    val scanLauncher = rememberLauncherForActivityResult(ScanContract()) { result ->
        result.contents?.let { handleScanned(it) }
    }

    fun launchScan() {
        if (!hasPermission(Manifest.permission.CAMERA)) {
            permissionLauncher.launch(arrayOf(Manifest.permission.CAMERA))
            notice = "Camera permission is needed to scan QR codes. Allow it, then tap Scan again."
            return
        }
        scanLauncher.launch(
            ScanOptions().setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                .setPrompt("Scan a LinkShare or Wi-Fi QR code")
                .setBeepEnabled(false).setOrientationLocked(false),
        )
    }

    // Engine lifecycle per tab/mode.
    LaunchedEffect(Unit) { engine.startServer() }
    LaunchedEffect(tab, mode) {
        when {
            mode == ShareMode.LAN && tab == ShareTab.RECEIVE -> {
                engine.advertise(); engine.discover()
            }
            mode == ShareMode.LAN && tab == ShareTab.SEND -> {
                engine.discover(); engine.stopAdvertise()
            }
            mode == ShareMode.DIRECT -> controller.wifiDirect.start()
        }
        if (mode != ShareMode.DIRECT) controller.wifiDirect.stop()
    }
    LaunchedEffect(queue.toList()) { controller.browser.updateItems(queue.toList()) }
    // When we host (hotspot/Direct) with queued files, arm pull mode.
    LaunchedEffect(hotspotInfo, p2pConnection.isGroupOwner, queue.toList(), tab) {
        val hosting = hotspotInfo != null || p2pConnection.isGroupOwner
        if (hosting && tab == ShareTab.SEND && queue.isNotEmpty()) {
            engine.prepareOutgoing(queue.toList(), engine.myCode)
        }
    }
    DisposableEffect(Unit) {
        onDispose { controller.shutdownIdle() }
    }

    val activeTransfer = transfer?.takeIf {
        it.status in listOf(
            TransferStatus.CONNECTING, TransferStatus.WAITING,
            TransferStatus.ACTIVE, TransferStatus.PAUSED,
        )
    }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            // Top bar
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { if (tab != ShareTab.SEND) tab = ShareTab.SEND else onBack() }) {
                    Icon(Icons.Rounded.ArrowBack, contentDescription = "Back")
                }
                LinkShareLogo(42)
                Spacer(Modifier.width(11.dp))
                Column(Modifier.weight(1f)) {
                    Text("LinkShare", fontSize = 21.sp, fontWeight = FontWeight.ExtraBold)
                    Text(
                        "Fast phone-to-phone sharing",
                        fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (tab == ShareTab.HISTORY) LinkShareColors.Teal
                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    modifier = Modifier.clip(RoundedCornerShape(50)).clickable { tab = ShareTab.HISTORY },
                ) {
                    Row(
                        Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Rounded.History, contentDescription = "History",
                            modifier = Modifier.size(16.dp),
                            tint = if (tab == ShareTab.HISTORY) Color.White
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            "  History", fontSize = 12.5.sp, fontWeight = FontWeight.Bold,
                            color = if (tab == ShareTab.HISTORY) Color.White
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (activeTransfer != null) {
                TransferPanel(
                    state = activeTransfer,
                    onPause = { engine.pause() },
                    onResume = { engine.resume() },
                    onCancel = { engine.cancel() },
                )
            } else {
                LazyColumn(
                    Modifier.fillMaxSize().padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    item {
                        LinkShareHero(
                            title = "LinkShare",
                            subtitle = "No internet, no cables — full Wi-Fi speed between phones.",
                        )
                    }
                    // Result of the last transfer.
                    transfer?.let { done ->
                        item {
                            ResultCard(
                                state = done,
                                onDismiss = { engine.dismissTransfer() },
                                onRetry = {
                                    if (!engine.retryLast()) {
                                        notice = "Nothing to retry — pick the files and send again."
                                    }
                                },
                            )
                        }
                    }
                    notice?.let { text ->
                        item {
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                ),
                            ) {
                                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text, Modifier.weight(1f), fontSize = 13.sp,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                    IconButton(onClick = { notice = null }) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Dismiss")
                                    }
                                }
                            }
                        }
                    }
                    // Send / Receive / History segmented control.
                    item {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            shadowElevation = 2.dp,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(Modifier.padding(5.dp)) {
                                SegmentButton("Send", Icons.Rounded.Send, tab == ShareTab.SEND, Modifier.weight(1f)) { tab = ShareTab.SEND }
                                SegmentButton("Receive", Icons.Rounded.Download, tab == ShareTab.RECEIVE, Modifier.weight(1f)) { tab = ShareTab.RECEIVE }
                                SegmentButton("History", Icons.Rounded.History, tab == ShareTab.HISTORY, Modifier.weight(1f)) { tab = ShareTab.HISTORY }
                            }
                        }
                    }

                    when (tab) {
                        ShareTab.SEND -> {
                            item { ShareStepHeader(1, "Pick what to send", "Photos, music, documents, apps — anything") }
                            item {
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    CategoryCard("Photos &\nvideos", Icons.Rounded.PhotoLibrary, LinkShareColors.Coral, Modifier.weight(1f)) {
                                        visualPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo),
                                        )
                                    }
                                    CategoryCard("Music", Icons.Rounded.MusicNote, Color(0xFFFF8A00), Modifier.weight(1f)) {
                                        documentPicker.launch(arrayOf("audio/*"))
                                    }
                                    CategoryCard("Documents", Icons.Rounded.Description, LinkShareColors.Sky, Modifier.weight(1f)) {
                                        documentPicker.launch(
                                            arrayOf(
                                                "application/pdf", "text/*",
                                                "application/msword",
                                                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                                "application/vnd.ms-excel",
                                                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                                "application/vnd.ms-powerpoint",
                                                "application/vnd.openxmlformats-officedocument.presentationml.presentation",
                                                "application/zip",
                                            ),
                                        )
                                    }
                                    CategoryCard("Apps", Icons.Rounded.Apps, Color(0xFF3DDC84), Modifier.weight(1f)) {
                                        showApps = true
                                    }
                                }
                            }
                            item {
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    shadowElevation = 1.dp,
                                    modifier = Modifier.fillMaxWidth()
                                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(20.dp))
                                        .clip(RoundedCornerShape(20.dp))
                                        .clickable { documentPicker.launch(arrayOf("*/*")) },
                                ) {
                                    Row(Modifier.padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            Modifier.size(44.dp).clip(RoundedCornerShape(14.dp))
                                                .background(Brush.linearGradient(listOf(Color(0xFFF2B705), Color(0xFFE8561A)))),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(Icons.Rounded.FolderOpen, contentDescription = null,
                                                tint = Color.White, modifier = Modifier.size(23.dp))
                                        }
                                        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                                            Text("Browse all files", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                                            Text("Pick anything from storage — zips, APKs, folders of files",
                                                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        Icon(Icons.Rounded.Send, contentDescription = null,
                                            tint = LinkShareColors.Teal, modifier = Modifier.size(19.dp))
                                    }
                                }
                            }
                            if (queue.isNotEmpty()) {
                                item {
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = LinkShareColors.Teal.copy(alpha = 0.12f),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Row(
                                            Modifier.padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Icon(Icons.Rounded.Inbox, contentDescription = null,
                                                tint = LinkShareColors.Teal, modifier = Modifier.size(19.dp))
                                            Text(
                                                "  ${queue.size} file(s) ready · ${LinkShare.fmtBytes(queueBytes)}",
                                                fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f),
                                            )
                                            TextButton(onClick = { queue.clear() }) { Text("Clear") }
                                        }
                                    }
                                }
                                items(queue.toList(), key = { it.id }) { item ->
                                    QueueRow(item) { queue.remove(item) }
                                }
                            } else {
                                item {
                                    NoteCard("Tip: apps are sent as installable APKs (split APKs included and labelled). Nothing leaves this phone until you pick a receiver below.")
                                }
                            }

                            item { ShareStepHeader(2, "Choose how to connect", "Same Wi-Fi is easiest · Direct & hotspot need no router") }
                            item { ModePicker(mode) { mode = it } }

                            when (mode) {
                                ShareMode.LAN -> {
                                    item {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                                            RadarView(peers.map { it.name }, Modifier.size(190.dp))
                                            Text(
                                                if (peers.isEmpty()) "Looking for LinkShare phones on this Wi-Fi…"
                                                else "${peers.size} device(s) nearby",
                                                fontSize = 13.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            Text(
                                                "Receiver: open LinkShare → Receive on the same Wi-Fi.",
                                                fontSize = 12.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    items(peers, key = { it.name + (it.host ?: "") }) { peer ->
                                        PeerRow(
                                            name = peer.name,
                                            subtitle = listOfNotNull(peer.model, peer.host).joinToString(" · "),
                                            actionLabel = "Send",
                                        ) {
                                            if (queue.isEmpty()) {
                                                notice = "Pick files first, then tap the receiver."
                                            } else if (peer.host != null) {
                                                engine.sendTo(peer.host, peer.port, queue.toList(), null, peer.name, "Same Wi-Fi")
                                            }
                                        }
                                    }
                                    item { ManualConnectCard(manualIp, { manualIp = it }, manualCode, { manualCode = it }, onScan = { launchScan() }) {
                                        if (queue.isEmpty()) notice = "Pick files first."
                                        else if (manualIp.isBlank()) notice = "Enter the receiver's IP address (shown on their Receive screen) or scan their QR."
                                        else engine.sendTo(manualIp.trim(), LinkShare.PORT, queue.toList(), manualCode.trim().takeIf { it.isNotBlank() }, manualIp.trim(), "Same Wi-Fi", joinedNetwork)
                                    } }
                                }
                                ShareMode.DIRECT -> {
                                    item {
                                        DirectCard(
                                            nearbyGranted = nearbyGranted,
                                            onRequestPermission = { permissionLauncher.launch(arrayOf(nearbyPermission)) },
                                            status = p2pStatus,
                                            connection = p2pConnection,
                                            isSender = true,
                                            queueEmpty = queue.isEmpty(),
                                            onCreateGroup = { controller.wifiDirect.createGroup() },
                                            onRemoveGroup = { controller.wifiDirect.removeGroup() },
                                            onRefresh = { controller.wifiDirect.discover() },
                                            onSendToOwner = {
                                                val ip = p2pConnection.ownerIp
                                                if (queue.isEmpty()) notice = "Pick files first."
                                                else if (ip != null) engine.sendTo(ip, LinkShare.PORT, queue.toList(), null, "Wi-Fi Direct peer", "Wi-Fi Direct")
                                            },
                                        )
                                    }
                                    items(p2pPeers, key = { it.p2pAddress ?: it.name }) { peer ->
                                        PeerRow(peer.name, "Wi-Fi Direct · tap to connect", "Connect") {
                                            controller.wifiDirect.connect(peer)
                                        }
                                    }
                                }
                                ShareMode.HOTSPOT -> {
                                    item {
                                        HotspotSendCard(
                                            info = hotspotInfo,
                                            error = hotspotError,
                                            starting = hotspotStarting,
                                            myCode = engine.myCode,
                                            queueEmpty = queue.isEmpty(),
                                            joinSsid = joinSsid, onJoinSsid = { joinSsid = it },
                                            joinPassword = joinPassword, onJoinPassword = { joinPassword = it },
                                            joined = joinedNetwork != null,
                                            joinStatus = joinStatus,
                                            manualIp = manualIp, onManualIp = { manualIp = it },
                                            manualCode = manualCode, onManualCode = { manualCode = it },
                                            onStartHost = {
                                                if (!nearbyGranted) permissionLauncher.launch(arrayOf(nearbyPermission))
                                                controller.hotspotHost.start()
                                            },
                                            onStopHost = { controller.hotspotHost.stop(); engine.clearOutgoing() },
                                            onOpenSettings = { HotspotHost.openTetheringSettings(ctx) },
                                            onJoin = {
                                                if (joinSsid.isBlank()) notice = "Enter the hotspot name, or scan its QR."
                                                else controller.hotspotJoiner.join(joinSsid.trim(), joinPassword) { network ->
                                                    notice = if (network != null) "Joined. Enter the receiver's IP + code below."
                                                    else "If the system dialog was declined, join in Wi-Fi Settings, then enter IP + code."
                                                }
                                            },
                                            onScan = { launchScan() },
                                            onConnectSend = {
                                                if (queue.isEmpty()) notice = "Pick files first."
                                                else if (manualIp.isBlank()) notice = "Enter the receiver's IP (shown on their screen, often 192.168.43.1)."
                                                else engine.sendTo(manualIp.trim(), LinkShare.PORT, queue.toList(), manualCode.trim().takeIf { it.isNotBlank() }, manualIp.trim(), "Hotspot", joinedNetwork)
                                            },
                                        )
                                    }
                                }
                                ShareMode.BROWSER -> {
                                    item {
                                        BrowserCard(
                                            running = browserRunning,
                                            url = browserUrl,
                                            queueEmpty = queue.isEmpty(),
                                            downloads = browserDownloads,
                                            uploads = browserUploads,
                                            onToggle = { on ->
                                                if (on) controller.browser.start(queue.toList())
                                                else controller.browser.stop()
                                            },
                                        )
                                    }
                                }
                            }
                        }

                        ShareTab.RECEIVE -> {
                            item { ShareStepHeader(1, "You are discoverable as", "Senders nearby can find this phone") }
                            item {
                                Card(
                                    shape = RoundedCornerShape(28.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                                    modifier = Modifier.border(
                                        1.5.dp,
                                        Brush.linearGradient(listOf(LinkShareColors.Coral, LinkShareColors.Amber, LinkShareColors.Teal)),
                                        RoundedCornerShape(28.dp),
                                    ),
                                ) {
                                    Column(
                                        Modifier.fillMaxWidth().padding(20.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                    ) {
                                        RadarView(peers.map { it.name }, Modifier.size(186.dp), active = advertising || mode != ShareMode.LAN)
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            LinkShare.deviceName(ctx),
                                            fontSize = 21.sp, fontWeight = FontWeight.ExtraBold,
                                        )
                                        Spacer(Modifier.height(8.dp))
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                                        ) {
                                            Icon(Icons.Rounded.Lock, contentDescription = null,
                                                tint = LinkShareColors.Teal, modifier = Modifier.size(16.dp))
                                            Text("Pairing code", fontSize = 12.sp, fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            engine.myCode.forEach { digit ->
                                                Box(
                                                    Modifier.size(width = 30.dp, height = 38.dp)
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .background(LinkShareColors.SendGradient),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    Text("$digit", color = Color.White, fontSize = 18.sp,
                                                        fontWeight = FontWeight.ExtraBold)
                                                }
                                            }
                                        }
                                        val ip = LinkShare.localIpv4()
                                        Text(
                                            if (ip != null) "IP $ip · saves to ${engine.inboxLabel()}"
                                            else "No Wi-Fi address yet · saves to ${engine.inboxLabel()}",
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = TextAlign.Center,
                                        )
                                        if (ip != null) {
                                            Spacer(Modifier.height(14.dp))
                                            QrCard(
                                                ShareQr.connectPayload(ip, LinkShare.PORT, engine.myCode, LinkShare.deviceName(ctx), pull = false),
                                                "Sender scans this to connect instantly (code included = auto-accept)",
                                            )
                                        }
                                    }
                                }
                            }
                            item { ShareStepHeader(2, "Connection mode", "Pick how the sender reaches you") }
                            item { ModePicker(mode) { mode = it } }
                            when (mode) {
                                ShareMode.LAN -> {
                                    item {
                                        NoteCard(
                                            if (advertising) "Visible on this Wi-Fi as “${LinkShare.deviceName(ctx)}”. Senders without your code will trigger an accept prompt here — nothing is received silently."
                                            else "Starting discovery… make sure Wi-Fi is on and both phones share the same network. Guest networks and some routers block phone-to-phone traffic; if the sender can't see you, use Hotspot mode.",
                                        )
                                    }
                                    if (peers.isNotEmpty()) {
                                        item { SectionTitle("Nearby LinkShare phones") }
                                        items(peers, key = { it.name + (it.host ?: "") }) { peer ->
                                            PeerRow(peer.name, listOfNotNull(peer.model, peer.host).joinToString(" · "), "Nearby") { }
                                        }
                                    }
                                }
                                ShareMode.DIRECT -> {
                                    item {
                                        DirectCard(
                                            nearbyGranted = nearbyGranted,
                                            onRequestPermission = { permissionLauncher.launch(arrayOf(nearbyPermission)) },
                                            status = p2pStatus,
                                            connection = p2pConnection,
                                            isSender = false,
                                            queueEmpty = false,
                                            onCreateGroup = { controller.wifiDirect.createGroup() },
                                            onRemoveGroup = { controller.wifiDirect.removeGroup() },
                                            onRefresh = { controller.wifiDirect.discover() },
                                            onSendToOwner = {
                                                val ip = p2pConnection.ownerIp
                                                if (ip != null) {
                                                    engine.pullFrom(ip, LinkShare.PORT, null, "Wi-Fi Direct peer", "Wi-Fi Direct")
                                                }
                                            },
                                        )
                                    }
                                    items(p2pPeers, key = { it.p2pAddress ?: it.name }) { peer ->
                                        PeerRow(peer.name, "Wi-Fi Direct · tap to connect", "Connect") {
                                            controller.wifiDirect.connect(peer)
                                        }
                                    }
                                }
                                ShareMode.HOTSPOT -> {
                                    item {
                                        HotspotReceiveCard(
                                            info = hotspotInfo,
                                            error = hotspotError,
                                            starting = hotspotStarting,
                                            myCode = engine.myCode,
                                            deviceName = LinkShare.deviceName(ctx),
                                            joinSsid = joinSsid, onJoinSsid = { joinSsid = it },
                                            joinPassword = joinPassword, onJoinPassword = { joinPassword = it },
                                            joined = joinedNetwork != null,
                                            joinStatus = joinStatus,
                                            manualIp = manualIp, onManualIp = { manualIp = it },
                                            manualCode = manualCode, onManualCode = { manualCode = it },
                                            onStartHost = {
                                                if (!nearbyGranted) permissionLauncher.launch(arrayOf(nearbyPermission))
                                                controller.hotspotHost.start()
                                            },
                                            onStopHost = { controller.hotspotHost.stop() },
                                            onOpenSettings = { HotspotHost.openTetheringSettings(ctx) },
                                            onJoin = {
                                                if (joinSsid.isBlank()) notice = "Enter the sender's hotspot name, or scan its QR."
                                                else controller.hotspotJoiner.join(joinSsid.trim(), joinPassword) { network ->
                                                    notice = if (network != null) "Joined. Enter the sender's IP + code, or scan their LinkShare QR."
                                                    else "If the system dialog was declined, join in Wi-Fi Settings, then enter IP + code."
                                                }
                                            },
                                            onScan = { launchScan() },
                                            onPull = {
                                                if (manualIp.isBlank()) notice = "Enter the sender's IP (shown on their screen, often 192.168.43.1)."
                                                else engine.pullFrom(manualIp.trim(), LinkShare.PORT, manualCode.trim().takeIf { it.isNotBlank() }, manualIp.trim(), "Hotspot", joinedNetwork)
                                            },
                                        )
                                    }
                                }
                                ShareMode.BROWSER -> {
                                    item {
                                        BrowserCard(
                                            running = browserRunning,
                                            url = browserUrl,
                                            queueEmpty = queue.isEmpty(),
                                            downloads = browserDownloads,
                                            uploads = browserUploads,
                                            receiveMode = true,
                                            onToggle = { on ->
                                                if (on) controller.browser.start(queue.toList())
                                                else controller.browser.stop()
                                            },
                                        )
                                    }
                                }
                            }
                            item {
                                NoteCard("Keep LinkBin open during transfers. If a transfer is interrupted, partial files are kept and retry resumes instead of restarting.")
                            }
                        }

                        ShareTab.HISTORY -> {
                            item { HistorySection(engine, transfer?.status) }
                        }
                    }
                    item { Spacer(Modifier.height(28.dp)) }
                }
            }
        }

        // Incoming transfer prompt.
        incoming?.let { request ->
            IncomingDialog(
                title = "${request.peerName} wants to send you files",
                subtitle = listOfNotNull(request.peerModel, "${request.files.size} file(s) · ${LinkShare.fmtBytes(request.totalBytes)}")
                    .joinToString(" · "),
                files = request.files,
                acceptLabel = "Accept",
                onAccept = { engine.decideIncoming(request.id, true) },
                onDecline = { engine.decideIncoming(request.id, false) },
            )
        }
        // Pull request prompt (we host; they ask for our queued files).
        pullRequest?.let { request ->
            IncomingDialog(
                title = "${request.peerName} wants to receive your files",
                subtitle = "${request.files.size} file(s) · ${LinkShare.fmtBytes(request.totalBytes)}",
                files = request.files,
                acceptLabel = "Send",
                onAccept = { engine.decidePull(request.id, true) },
                onDecline = { engine.decidePull(request.id, false) },
            )
        }

        if (showApps) {
            AppsSheet(
                onDismiss = { showApps = false },
                onAdd = { apps ->
                    val existing = queue.map { it.id }.toSet()
                    val items = apps.flatMap { InstalledApps.toShareItems(it) }
                        .filter { it.id !in existing }
                    queue.addAll(items)
                    showApps = false
                    notice = "Added ${apps.size} app(s) to the queue."
                },
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Screen pieces
// ---------------------------------------------------------------------------

@Composable
private fun SegmentButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier
            .shadow(if (selected) 6.dp else 0.dp, RoundedCornerShape(50))
            .clip(RoundedCornerShape(50))
            .then(
                if (selected) Modifier.background(
                    Brush.linearGradient(listOf(LinkShareColors.Teal, Color(0xFF0077B6)))
                ) else Modifier
            )
            .clickable { onClick() }
            .padding(vertical = 11.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                icon, contentDescription = null, modifier = Modifier.size(17.dp),
                tint = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.width(6.dp))
            Text(
                label, fontSize = 13.5.sp, fontWeight = FontWeight.ExtraBold,
                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun CategoryCard(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Card(
        modifier
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f), RoundedCornerShape(22.dp))
            .clip(RoundedCornerShape(22.dp))
            .clickable { onClick() },
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(vertical = 16.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                Modifier.size(52.dp).shadow(6.dp, RoundedCornerShape(17.dp))
                    .clip(RoundedCornerShape(17.dp))
                    .background(Brush.linearGradient(listOf(tint, tint.copy(alpha = 0.68f)))),
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.fillMaxSize().background(
                    Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.32f), Color.Transparent, Color.Black.copy(alpha = 0.14f)))
                ))
                Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(27.dp))
            }
            Spacer(Modifier.height(9.dp))
            Text(label, fontSize = 12.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, lineHeight = 15.sp)
        }
    }
}

@Composable
private fun QueueRow(item: ShareItem, onRemove: () -> Unit) {
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        modifier = Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f), RoundedCornerShape(20.dp)),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            FileTypeBadge(item.mime, item.name, size = 48)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(item.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    listOfNotNull(LinkShare.fmtBytes(item.size), item.detail).joinToString(" · "),
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = onRemove) {
                Icon(Icons.Rounded.Close, contentDescription = "Remove ${item.name}")
            }
        }
    }
}

@Composable
private fun ModePicker(mode: ShareMode, onMode: (ShareMode) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ShareModeCard(
                "Same Wi-Fi", "Both phones on one network — fastest to start",
                Icons.Rounded.Wifi, LinkShareColors.Teal, mode == ShareMode.LAN, Modifier.weight(1f),
            ) { onMode(ShareMode.LAN) }
            ShareModeCard(
                "Wi-Fi Direct", "Phone-to-phone, no router or internet",
                Icons.Rounded.Bolt, Color(0xFFFF8A00), mode == ShareMode.DIRECT, Modifier.weight(1f),
            ) { onMode(ShareMode.DIRECT) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ShareModeCard(
                "Hotspot", "One phone hosts, the other joins its Wi-Fi",
                Icons.Rounded.WifiTethering, LinkShareColors.Violet, mode == ShareMode.HOTSPOT, Modifier.weight(1f),
            ) { onMode(ShareMode.HOTSPOT) }
            ShareModeCard(
                "Browser", "iPhone, laptop or any device with a browser",
                Icons.Rounded.Language, Color(0xFF2F6BD6), mode == ShareMode.BROWSER, Modifier.weight(1f),
            ) { onMode(ShareMode.BROWSER) }
        }
    }
}

@Composable
private fun ManualConnectCard(
    ip: String, onIp: (String) -> Unit,
    code: String, onCode: (String) -> Unit,
    onScan: () -> Unit,
    onConnect: () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        Column(Modifier.padding(16.dp)) {
            ShareCardHeader(Icons.Rounded.QrCodeScanner, "Connect by QR or address", "Instant pairing with the receiver", LinkShareColors.Teal)
            Spacer(Modifier.height(4.dp))
            Text(
                "Scan the receiver's QR for instant connect, or type their IP and pairing code.",
                fontSize = 12.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))
            Button(onClick = onScan, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.QrCodeScanner, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Scan QR code")
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = ip, onValueChange = onIp, label = { Text("Receiver IP") },
                    placeholder = { Text("192.168.1.5") }, singleLine = true,
                    modifier = Modifier.weight(1.4f),
                )
                OutlinedTextField(
                    value = code, onValueChange = { onCode(it.filter { c -> c.isDigit() }.take(4)) },
                    label = { Text("Code") }, placeholder = { Text("1234") }, singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(10.dp))
            OutlinedButton(onClick = onConnect, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.Send, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Connect & send")
            }
        }
    }
}

@Composable
private fun PermissionNote(granted: Boolean, onRequest: () -> Unit) {
    if (granted) return
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(
                "Permission needed",
                fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onErrorContainer,
            )
            Text(
                if (Build.VERSION.SDK_INT >= 33) {
                    "Wi-Fi Direct and hotspot need the Nearby Wi-Fi devices permission. LinkShare uses it only to find and connect to the other phone."
                } else {
                    "Wi-Fi Direct and hotspot need Location permission on this Android version (a system rule for Wi-Fi scanning). LinkShare never tracks your location."
                },
                fontSize = 12.5.sp, color = MaterialTheme.colorScheme.onErrorContainer,
            )
            Spacer(Modifier.height(8.dp))
            Button(onClick = onRequest) { Text("Allow permission") }
        }
    }
}

@Composable
private fun DirectCard(
    nearbyGranted: Boolean,
    onRequestPermission: () -> Unit,
    status: String?,
    connection: com.blacklabs.linkbin.share.P2pConnection,
    isSender: Boolean,
    queueEmpty: Boolean,
    onCreateGroup: () -> Unit,
    onRemoveGroup: () -> Unit,
    onRefresh: () -> Unit,
    onSendToOwner: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        PermissionNote(nearbyGranted, onRequestPermission)
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        ) {
            Column(Modifier.padding(16.dp)) {
                ShareCardHeader(Icons.Rounded.Bolt, "Wi-Fi Direct — no router needed", "Direct phone-to-phone link", Color(0xFFFF8A00))
                Spacer(Modifier.height(4.dp))
                Text(
                    if (isSender) {
                        "Best when there's no shared Wi-Fi. Tap the receiver below to connect (they accept the invite), or create a group here and let them join + tap Receive."
                    } else {
                        "Best when there's no shared Wi-Fi. Create a group here and the sender joins it, or tap the sender below to connect to their group."
                    },
                    fontSize = 12.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                status?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it, fontSize = 12.5.sp, color = MaterialTheme.colorScheme.primary)
                }
                if (connection.groupFormed) {
                    Spacer(Modifier.height(12.dp))
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(Modifier.padding(14.dp)) {
                            Text(
                                if (connection.isGroupOwner) "Group active — you are the owner"
                                else "Connected to Wi-Fi Direct group",
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            connection.groupName?.let {
                                Text("Network: $it", fontSize = 12.5.sp, color = MaterialTheme.colorScheme.onPrimaryContainer)
                            }
                            connection.groupPassphrase?.let {
                                Text("Password: $it", fontSize = 12.5.sp, color = MaterialTheme.colorScheme.onPrimaryContainer)
                            }
                            connection.ownerIp?.let {
                                Text("Owner IP: $it", fontSize = 12.5.sp, color = MaterialTheme.colorScheme.onPrimaryContainer)
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                when {
                                    connection.isGroupOwner && isSender ->
                                        "Your files are armed. The receiver joins this group and taps “Receive from group owner”."
                                    connection.isGroupOwner && !isSender ->
                                        "Waiting for the sender to join and send. Incoming files will ask for your approval (or auto-accept with your code)."
                                    !connection.isGroupOwner && isSender ->
                                        if (queueEmpty) "Pick files above, then send to the group owner."
                                        else "Ready — send your queued files to the group owner."
                                    else -> "Ready — pull the sender's queued files."
                                },
                                fontSize = 12.5.sp, color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    if (!connection.isGroupOwner) {
                        Button(onClick = onSendToOwner, modifier = Modifier.fillMaxWidth()) {
                            Icon(
                                if (isSender) Icons.Rounded.Send else Icons.Rounded.Download,
                                contentDescription = null,
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(if (isSender) "Send to group owner" else "Receive from group owner")
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                    OutlinedButton(onClick = onRemoveGroup, modifier = Modifier.fillMaxWidth()) {
                        Text("Leave group")
                    }
                } else {
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(onClick = onCreateGroup, modifier = Modifier.weight(1f)) {
                            Text("Create group")
                        }
                        OutlinedButton(onClick = onRefresh, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Search again")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HotspotCredentials(
    info: com.blacklabs.linkbin.share.HotspotInfo,
    myCode: String,
    deviceName: String,
    pull: Boolean,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        Text("Hotspot: ${info.ssid}", fontWeight = FontWeight.Bold)
        if (info.password.isNotBlank()) Text("Password: ${info.password}", fontSize = 13.sp)
        Text(
            "Your IP: ${info.ips.firstOrNull() ?: "—"} · Code: $myCode",
            fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            QrCard(ShareQr.wifiPayload(info.ssid, info.password), "1 · Join this Wi-Fi", size = 150)
            val ip = info.ips.firstOrNull()
            if (ip != null) {
                QrCard(
                    ShareQr.connectPayload(ip, LinkShare.PORT, myCode, deviceName, pull),
                    "2 · Then scan in LinkShare",
                    size = 150,
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "No internet on this hotspot while it runs — that's normal. Speed depends on the Wi-Fi link between the phones.",
            fontSize = 12.sp, textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun JoinHotspotFields(
    ssid: String, onSsid: (String) -> Unit,
    password: String, onPassword: (String) -> Unit,
    joined: Boolean,
    joinStatus: String?,
    onJoin: () -> Unit,
    onScan: () -> Unit,
) {
    ShareCardHeader(Icons.Rounded.Router, "Join their hotspot", "Connect to the other phone\u2019s Wi-Fi", LinkShareColors.Violet)
    Spacer(Modifier.height(4.dp))
    Text(
        "Scan their Wi-Fi QR, or type the hotspot name and password. Android shows its own approval dialog — apps can't join silently.",
        fontSize = 12.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(Modifier.height(10.dp))
    OutlinedButton(onClick = onScan, modifier = Modifier.fillMaxWidth()) {
        Icon(Icons.Rounded.QrCodeScanner, contentDescription = null)
        Spacer(Modifier.width(8.dp))
        Text("Scan Wi-Fi / LinkShare QR")
    }
    Spacer(Modifier.height(10.dp))
    OutlinedTextField(
        value = ssid, onValueChange = onSsid, label = { Text("Hotspot name (SSID)") },
        singleLine = true, modifier = Modifier.fillMaxWidth(),
    )
    Spacer(Modifier.height(8.dp))
    OutlinedTextField(
        value = password, onValueChange = onPassword, label = { Text("Hotspot password") },
        singleLine = true, modifier = Modifier.fillMaxWidth(),
    )
    Spacer(Modifier.height(10.dp))
    Button(onClick = onJoin, modifier = Modifier.fillMaxWidth()) {
        Text(if (joined) "Joined — join again" else "Join hotspot")
    }
    joinStatus?.let {
        Spacer(Modifier.height(6.dp))
        Text(it, fontSize = 12.5.sp, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun HotspotSendCard(
    info: com.blacklabs.linkbin.share.HotspotInfo?,
    error: String?,
    starting: Boolean,
    myCode: String,
    queueEmpty: Boolean,
    joinSsid: String, onJoinSsid: (String) -> Unit,
    joinPassword: String, onJoinPassword: (String) -> Unit,
    joined: Boolean,
    joinStatus: String?,
    manualIp: String, onManualIp: (String) -> Unit,
    manualCode: String, onManualCode: (String) -> Unit,
    onStartHost: () -> Unit,
    onStopHost: () -> Unit,
    onOpenSettings: () -> Unit,
    onJoin: () -> Unit,
    onScan: () -> Unit,
    onConnectSend: () -> Unit,
) {
    val ctx = LocalContext.current
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text("Option A — receiver hosts, you join", fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            JoinHotspotFields(joinSsid, onJoinSsid, joinPassword, onJoinPassword, joined, joinStatus, onJoin, onScan)
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = manualIp, onValueChange = onManualIp, label = { Text("Receiver IP") },
                    placeholder = { Text("192.168.43.1") }, singleLine = true,
                    modifier = Modifier.weight(1.4f),
                )
                OutlinedTextField(
                    value = manualCode, onValueChange = { onManualCode(it.filter { c -> c.isDigit() }.take(4)) },
                    label = { Text("Code") }, singleLine = true, modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(10.dp))
            Button(onClick = onConnectSend, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.Send, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Connect & send")
            }
            Spacer(Modifier.height(20.dp))
            Text("Option B — you host, receiver joins", fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(
                if (queueEmpty) "Pick files first — they are armed for the receiver to pull after joining."
                else "Your queued files are armed. The receiver joins your hotspot, then scans the second QR (or taps Receive and enters your IP + code).",
                fontSize = 12.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))
            when {
                info != null -> {
                    HotspotCredentials(info, myCode, LinkShare.deviceName(ctx), pull = true)
                    Spacer(Modifier.height(12.dp))
                    OutlinedButton(onClick = onStopHost, modifier = Modifier.fillMaxWidth()) {
                        Text("Stop hotspot")
                    }
                }
                starting -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(20.dp))
                        Spacer(Modifier.width(10.dp))
                        Text("Starting hotspot…")
                    }
                }
                else -> {
                    Button(onClick = onStartHost, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Rounded.WifiTethering, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Start my hotspot")
                    }
                }
            }
            error?.let {
                Spacer(Modifier.height(10.dp))
                Text(it, fontSize = 12.5.sp, color = MaterialTheme.colorScheme.error)
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = onOpenSettings, modifier = Modifier.fillMaxWidth()) {
                    Text("Open hotspot settings")
                }
                Text(
                    "With a manually enabled hotspot, your IP is usually 192.168.43.1 and your code is $myCode — the receiver can enter those after joining.",
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun HotspotReceiveCard(
    info: com.blacklabs.linkbin.share.HotspotInfo?,
    error: String?,
    starting: Boolean,
    myCode: String,
    deviceName: String,
    joinSsid: String, onJoinSsid: (String) -> Unit,
    joinPassword: String, onJoinPassword: (String) -> Unit,
    joined: Boolean,
    joinStatus: String?,
    manualIp: String, onManualIp: (String) -> Unit,
    manualCode: String, onManualCode: (String) -> Unit,
    onStartHost: () -> Unit,
    onStopHost: () -> Unit,
    onOpenSettings: () -> Unit,
    onJoin: () -> Unit,
    onScan: () -> Unit,
    onPull: () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text("Option A — you host, sender joins (recommended)", fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(
                "The sender joins your hotspot, then scans the second QR or enters your IP + code and sends.",
                fontSize = 12.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))
            when {
                info != null -> {
                    HotspotCredentials(info, myCode, deviceName, pull = false)
                    Spacer(Modifier.height(12.dp))
                    OutlinedButton(onClick = onStopHost, modifier = Modifier.fillMaxWidth()) {
                        Text("Stop hotspot")
                    }
                }
                starting -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(20.dp))
                        Spacer(Modifier.width(10.dp))
                        Text("Starting hotspot…")
                    }
                }
                else -> {
                    Button(onClick = onStartHost, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Rounded.WifiTethering, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Start my hotspot")
                    }
                }
            }
            error?.let {
                Spacer(Modifier.height(10.dp))
                Text(it, fontSize = 12.5.sp, color = MaterialTheme.colorScheme.error)
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = onOpenSettings, modifier = Modifier.fillMaxWidth()) {
                    Text("Open hotspot settings")
                }
                Text(
                    "With a manually enabled hotspot, your IP is usually 192.168.43.1 and your code is $myCode — share those with the sender after they join.",
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(20.dp))
            Text("Option B — sender hosts, you join", fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            JoinHotspotFields(joinSsid, onJoinSsid, joinPassword, onJoinPassword, joined, joinStatus, onJoin, onScan)
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = manualIp, onValueChange = onManualIp, label = { Text("Sender IP") },
                    placeholder = { Text("192.168.43.1") }, singleLine = true,
                    modifier = Modifier.weight(1.4f),
                )
                OutlinedTextField(
                    value = manualCode, onValueChange = { onManualCode(it.filter { c -> c.isDigit() }.take(4)) },
                    label = { Text("Code") }, singleLine = true, modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(10.dp))
            Button(onClick = onPull, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.Download, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Connect & receive")
            }
        }
    }
}

@Composable
private fun BrowserCard(
    running: Boolean,
    url: String?,
    queueEmpty: Boolean,
    downloads: Int,
    uploads: List<String>,
    receiveMode: Boolean = false,
    onToggle: (Boolean) -> Unit,
) {
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    ShareCardHeader(Icons.Rounded.Language, "Browser share", "Any device, no app needed", Color(0xFF2F6BD6))
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "For iPhones, laptops, and any device without LinkBin. They open the address in a browser — no app, no account.",
                        fontSize = 12.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = running, onCheckedChange = onToggle)
            }
            if (running) {
                Spacer(Modifier.height(14.dp))
                if (url != null) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                        QrCard(url, "Scan with any phone camera, or type the address", size = 180)
                        Spacer(Modifier.height(6.dp))
                        Text(url, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    }
                } else {
                    Text(
                        "Server is on, but no Wi-Fi address was found. Connect to Wi-Fi or start a hotspot, then reopen this tab.",
                        fontSize = 12.5.sp, color = MaterialTheme.colorScheme.error,
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    when {
                        receiveMode && queueEmpty -> "The page offers an upload form — files they send land in Downloads/LinkShare."
                        queueEmpty -> "No files queued yet: the page will show an upload form. Queue files above and they appear for download."
                        else -> "Queued files are downloadable individually or as one ZIP. The page also accepts uploads back to this phone."
                    },
                    fontSize = 12.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (downloads > 0) {
                    Text("Downloads started: $downloads", fontSize = 12.5.sp, color = MaterialTheme.colorScheme.primary)
                }
                if (uploads.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Text("Received via browser:", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    uploads.take(8).forEach { name ->
                        Text("• $name", fontSize = 12.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Spacer(Modifier.height(10.dp))
                NoteCard("While browser share is on, anyone on this network who has the address can download the queued files. Turn it off when you're done.")
            }
        }
    }
}

@Composable
private fun TransferPanel(
    state: TransferState,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onCancel: () -> Unit,
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            if (state.direction == TransferDirection.SEND) "Sending to ${state.peerName}"
            else "Receiving from ${state.peerName}",
            fontSize = 21.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center,
        )
        if (state.modeLabel.isNotBlank()) {
            Text(
                state.modeLabel, fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(18.dp))
        Box(
            Modifier.shadow(8.dp, CircleShape).clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .border(1.dp, LinkShareColors.Teal.copy(alpha = 0.30f), CircleShape)
                .padding(14.dp),
            contentAlignment = Alignment.Center,
        ) {
        SpeedRing(
            fraction = state.fraction,
            speedBps = state.speedBps,
            etaSeconds = state.etaSeconds,
            paused = state.status == TransferStatus.PAUSED,
            modifier = Modifier.size(228.dp),
        )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            "${LinkShare.fmtBytes(state.doneBytes)} of ${LinkShare.fmtBytes(state.totalBytes)}",
            fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
        )
        state.message?.let {
            Spacer(Modifier.height(4.dp))
            Text(it, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        }
        Spacer(Modifier.height(18.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (state.status == TransferStatus.PAUSED) {
                Button(onClick = onResume) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Resume")
                }
            } else if (state.status == TransferStatus.ACTIVE) {
                Button(onClick = onPause) {
                    Icon(Icons.Rounded.Pause, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Pause")
                }
            }
            OutlinedButton(onClick = onCancel) {
                Icon(Icons.Rounded.Close, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Cancel")
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "Pause holds the connection open. Cancel keeps partial files — retry resumes.",
            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
        )
        if (state.files.isNotEmpty()) {
            Spacer(Modifier.height(18.dp))
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                state.files.forEach { file ->
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                    ) {
                        Column(Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                FileTypeBadge(file.mime, file.name, size = 38)
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(file.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        "${LinkShare.fmtBytes(file.done)} / ${LinkShare.fmtBytes(file.size)}",
                                        fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (file.fraction >= 1f) {
                                    Icon(
                                        Icons.Rounded.CheckCircle, contentDescription = "Done",
                                        tint = LinkShareColors.Teal,
                                    )
                                } else {
                                    Text("${(file.fraction * 100).toInt()}%", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            LinearProgressIndicator(
                                progress = { file.fraction },
                                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50)),
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun ResultCard(state: TransferState, onDismiss: () -> Unit, onRetry: () -> Unit) {
    val success = state.status == TransferStatus.DONE
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (success) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.errorContainer,
        ),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(48.dp).clip(RoundedCornerShape(15.dp))
                        .background(
                            if (success) LinkShareColors.SendGradient
                            else Brush.linearGradient(listOf(MaterialTheme.colorScheme.error, MaterialTheme.colorScheme.error.copy(alpha = 0.7f)))
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        if (success) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                        contentDescription = null, tint = Color.White, modifier = Modifier.size(26.dp),
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        when (state.status) {
                            TransferStatus.DONE -> if (state.direction == TransferDirection.SEND) "Sent successfully" else "Received successfully"
                            TransferStatus.DECLINED -> "Transfer declined"
                            TransferStatus.CANCELLED -> "Transfer cancelled"
                            else -> "Transfer interrupted"
                        },
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        "${state.files.size} file(s) · ${LinkShare.fmtBytes(state.totalBytes)} · ${state.peerName}",
                        fontSize = 12.5.sp,
                    )
                }
            }
            state.message?.let {
                Spacer(Modifier.height(8.dp))
                Text(it, fontSize = 13.sp)
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!success && state.direction == TransferDirection.SEND) {
                    Button(onClick = onRetry) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Retry (resumes)")
                    }
                }
                OutlinedButton(onClick = onDismiss) { Text("Dismiss") }
            }
        }
    }
}

@Composable
private fun IncomingDialog(
    title: String,
    subtitle: String,
    files: List<ShareItem>,
    acceptLabel: String,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDecline,
        icon = { LinkShareLogo(44) },
        title = { Text(title) },
        text = {
            Column {
                Text(subtitle, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(10.dp))
                Column(
                    Modifier.height(220.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    files.forEach { file ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            FileTypeBadge(file.mime, file.name, size = 36)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(file.name, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(LinkShare.fmtBytes(file.size), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "Only accept from people you know. Files save to Downloads/LinkShare.",
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = { Button(onClick = onAccept) { Text(acceptLabel) } },
        dismissButton = { TextButton(onClick = onDecline) { Text("Decline") } },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppsSheet(onDismiss: () -> Unit, onAdd: (List<InstalledApp>) -> Unit) {
    val ctx = LocalContext.current
    var apps by remember { mutableStateOf<List<InstalledApp>?>(null) }
    var query by remember { mutableStateOf("") }
    val selected = remember { mutableStateListOf<String>() }
    LaunchedEffect(Unit) {
        apps = withContext(Dispatchers.IO) { InstalledApps.list(ctx) }
    }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).navigationBarsPadding()) {
            Text("Send apps", fontSize = 19.sp, fontWeight = FontWeight.Bold)
            Text(
                "Sent as installable APKs. Split APKs are included and labelled — the receiver installs the base APK first, then splits if asked.",
                fontSize = 12.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = query, onValueChange = { query = it },
                label = { Text("Search apps") }, singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(10.dp))
            val list = apps
            if (list == null) {
                Row(
                    Modifier.fillMaxWidth().padding(24.dp),
                    horizontalArrangement = Arrangement.Center,
                ) { CircularProgressIndicator() }
            } else {
                val filtered = list.filter {
                    query.isBlank() || it.label.contains(query, ignoreCase = true) ||
                        it.packageName.contains(query, ignoreCase = true)
                }
                LazyColumn(Modifier.heightIn(max = 380.dp)) {
                    items(filtered, key = { it.packageName }) { app ->
                        val checked = app.packageName in selected
                        Row(
                            Modifier.fillMaxWidth().clickable {
                                if (checked) selected.remove(app.packageName) else selected.add(app.packageName)
                            }.padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            FileTypeBadge("application/vnd.android.package-archive", app.label + ".apk", size = 42)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(app.label, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "${LinkShare.fmtBytes(app.sizeBytes)}" +
                                        if (app.splitApkPaths.isNotEmpty()) " · ${app.splitApkPaths.size + 1} APK parts" else "",
                                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Checkbox(
                                checked = checked,
                                onCheckedChange = {
                                    if (it) selected.add(app.packageName) else selected.remove(app.packageName)
                                },
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = {
                    val chosen = apps?.filter { it.packageName in selected } ?: emptyList()
                    onAdd(chosen)
                },
                enabled = selected.isNotEmpty(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Add ${selected.size} app(s) to queue")
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun HistorySection(engine: LinkShareEngine, refreshKey: TransferStatus?) {
    val ctx = LocalContext.current
    var entries by remember { mutableStateOf<List<HistoryEntry>>(emptyList()) }
    var receivedFiles by remember { mutableStateOf<List<File>>(emptyList()) }
    var tick by remember { mutableStateOf(0) }
    LaunchedEffect(refreshKey, tick) {
        val (loadedEntries, loadedFiles) = withContext(Dispatchers.IO) {
            val history = ShareHistory.load(ctx)
            val files = engine.inboxDir().listFiles()
                ?.filter { it.isFile && !it.name.endsWith(".part") && !it.name.endsWith(".meta") && !it.name.startsWith(".") }
                ?.sortedByDescending { it.lastModified() }
                ?: emptyList()
            history to files
        }
        entries = loadedEntries
        receivedFiles = loadedFiles
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionTitle("Received files · ${engine.inboxLabel()}")
        if (receivedFiles.isEmpty()) {
            NoteCard("Nothing received yet. Files you receive land in ${engine.inboxLabel()} and show up here to open or share.")
        } else {
            receivedFiles.take(30).forEach { file ->
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                ) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        FileTypeBadge(LinkShare.mimeForName(file.name), file.name)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(file.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                LinkShare.fmtBytes(file.length()),
                                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = { openReceivedFile(ctx, file, share = false) }) {
                            Icon(Icons.Rounded.Smartphone, contentDescription = "Open ${file.name}")
                        }
                        IconButton(onClick = { openReceivedFile(ctx, file, share = true) }) {
                            Icon(Icons.Rounded.Share, contentDescription = "Share ${file.name}")
                        }
                    }
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            SectionTitle("Transfer history", Modifier.weight(1f))
            if (entries.isNotEmpty()) {
                TextButton(onClick = {
                    ShareHistory.clear(ctx)
                    tick++
                }) { Text("Clear") }
            }
        }
        if (entries.isEmpty()) {
            NoteCard("No transfers yet. Sent and received files will be listed here.")
        } else {
            entries.take(50).forEach { entry ->
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                ) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(42.dp).clip(CircleShape)
                                .background(
                                    if (entry.direction == TransferDirection.SEND) {
                                        LinkShareColors.Teal.copy(alpha = 0.16f)
                                    } else {
                                        LinkShareColors.Coral.copy(alpha = 0.16f)
                                    },
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                if (entry.direction == TransferDirection.SEND) Icons.Rounded.Send else Icons.Rounded.Download,
                                contentDescription = null,
                                tint = if (entry.direction == TransferDirection.SEND) LinkShareColors.Teal else LinkShareColors.Coral,
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                entry.firstFileName.ifBlank { "${entry.fileCount} file(s)" } +
                                    if (entry.fileCount > 1) " +${entry.fileCount - 1} more" else "",
                                fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                "${entry.status} · ${entry.peerName} · ${LinkShare.fmtBytes(entry.totalBytes)}",
                                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                java.text.DateFormat.getDateTimeInstance(
                                    java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT,
                                ).format(java.util.Date(entry.atMillis)),
                                fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun openReceivedFile(ctx: Context, file: File, share: Boolean) {
    try {
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", file)
        val mime = LinkShare.mimeForName(file.name)
        val intent = if (share) {
            Intent(Intent.ACTION_SEND).setType(mime).putExtra(Intent.EXTRA_STREAM, uri)
        } else {
            Intent(Intent.ACTION_VIEW).setDataAndType(uri, mime)
        }
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        ctx.startActivity(Intent.createChooser(intent, if (share) "Share file" else "Open file"))
    } catch (_: Throwable) {
        // No app can open it; the file is still in Downloads/LinkShare.
    }
}
