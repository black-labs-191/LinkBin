package com.blacklabs.linkbin.share

import android.content.Context
import android.media.MediaScannerConnection
import android.net.Network
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.os.Environment
import android.util.Base64
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.OutputStream
import java.io.RandomAccessFile
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.ceil
import kotlin.math.min

/**
 * LinkShare transfer engine. One engine instance per LinkShare screen session.
 *
 * Speed design (measured, never faked):
 *  - Files are striped into 8 MB segments spread over up to 4 parallel TCP
 *    connections, so one huge file uses the whole link, not one stream.
 *  - 512 KB socket buffers, 1 MB kernel send/receive buffers, TCP_NODELAY.
 *  - Positional FileChannel reads on the sender, RandomAccessFile writes on the
 *    receiver — no temp copies, no per-chunk allocations (one buffer per socket).
 *  - Progress/speed state is republished at most every 200 ms; speed is an
 *    exponential moving average of real acked/written bytes.
 *  - Pause stops reading/writing on the live sockets (TCP back-pressure does the
 *    rest); resume continues the same connections. Cancel closes sockets but the
 *    receiver keeps .part files + segment bitmaps, so retry truly resumes.
 *
 * Honest limits: transfers run while LinkBin stays open (a foreground service
 * class ships in this package and is used automatically once the manifest
 * declares it). Real speed is bounded by the Wi-Fi link itself.
 */
class LinkShareEngine(private val appContext: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** This device's 4-digit pairing code for the session. Senders who present
     *  it (via QR or typed) are auto-accepted; everyone else gets a prompt. */
    val myCode: String = (1000 + (Math.random() * 9000).toInt()).toString()

    private val _transfer = MutableStateFlow<TransferState?>(null)
    val transfer: StateFlow<TransferState?> = _transfer

    private val _incoming = MutableStateFlow<IncomingRequest?>(null)
    /** Incoming push (or pull manifest) waiting for accept/decline. */
    val incoming: StateFlow<IncomingRequest?> = _incoming

    private val _pullRequest = MutableStateFlow<IncomingRequest?>(null)
    /** Someone asked to pull the files we queued for hotspot/Direct hosting. */
    val pullRequest: StateFlow<IncomingRequest?> = _pullRequest

    private val _peers = MutableStateFlow<List<SharePeer>>(emptyList())
    val peers: StateFlow<List<SharePeer>> = _peers

    private val _serverRunning = MutableStateFlow(false)
    val serverRunning: StateFlow<Boolean> = _serverRunning

    private val _advertising = MutableStateFlow(false)
    val advertising: StateFlow<Boolean> = _advertising

    private val _discovering = MutableStateFlow(false)
    val discovering: StateFlow<Boolean> = _discovering

    /** Optional observer (foreground-service notification) for transfer updates. */
    @Volatile var eventListener: ((TransferState) -> Unit)? = null

    // ---- session bookkeeping -------------------------------------------------

    /** Every socket currently open for LinkShare; cancel closes them all. */
    private val liveSockets: MutableSet<Socket> = ConcurrentHashMap.newKeySet()

    private inner class Control {
        @Volatile var paused = false
        @Volatile var cancelled = false
        val sockets: MutableSet<Socket> get() = liveSockets
        fun closeAll() { liveSockets.forEach { try { it.close() } catch (_: Throwable) { } } }
    }

    private class Counters(val files: List<ShareItem>) {
        val perFile: Array<AtomicLong> = Array(files.size) { AtomicLong(0) }
        val total: Long = files.sumOf { it.size }
        fun done(): Long = perFile.sumOf { it.get() }.coerceAtMost(total)
    }

    private class IncomingSession(
        val sid: String,
        val peerName: String,
        val files: List<ShareItem>,
        val dir: File,
        val counters: Counters,
        val control: Control,
    ) {
        val partFiles: List<File> = files.map { File(dir, it.name + ".part") }
        val bitmaps: Array<ByteArray> = Array(files.size) { ByteArray(bitmapSize(segCount(files[it].size))) }
        val rafs: Array<RandomAccessFile?> = arrayOfNulls(files.size)
        @Volatile var finalized = false
    }

    @Volatile private var serverSocket: ServerSocket? = null
    @Volatile private var activeControl: Control? = null
    @Volatile private var counters: Counters? = null
    @Volatile private var transferMeta: TransferState? = null
    private var tickerJob: Job? = null

    private val sessions = ConcurrentHashMap<String, IncomingSession>()
    private val pendingDecisions = ConcurrentHashMap<String, CompletableDeferred<Boolean>>()

    /** Files queued for a peer to pull (we host hotspot / Wi-Fi Direct group). */
    @Volatile private var pendingOutgoing: List<ShareItem>? = null
    @Volatile private var pendingOutgoingCode: String? = null

    private data class LastSend(
        val host: String, val port: Int, val items: List<ShareItem>,
        val code: String?, val peerName: String, val modeLabel: String,
    )
    @Volatile private var lastSend: LastSend? = null

    // ---- inbox ---------------------------------------------------------------

    @Volatile private var cachedInbox: File? = null

    /**
     * Downloads/LinkShare when writable (LinkBin holds broad storage access),
     * otherwise the app-specific Downloads folder. The UI shows the real path.
     */
    fun inboxDir(): File {
        cachedInbox?.let { return it }
        val candidates = listOfNotNull(
            try {
                File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "LinkShare")
            } catch (_: Throwable) { null },
            appContext.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)?.let { File(it, "LinkShare") },
            File(appContext.filesDir, "LinkShare"),
        )
        for (dir in candidates) {
            try {
                if (!dir.exists()) dir.mkdirs()
                val probe = File(dir, ".linkshare-probe")
                probe.writeText("ok"); probe.delete()
                cachedInbox = dir
                return dir
            } catch (_: Throwable) { }
        }
        val fallback = File(appContext.filesDir, "LinkShare").apply { mkdirs() }
        cachedInbox = fallback
        return fallback
    }

    fun inboxLabel(): String {
        val dir = inboxDir()
        val public = try {
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        } catch (_: Throwable) { null }
        return if (public != null && dir.absolutePath.startsWith(public.absolutePath)) {
            "Downloads/LinkShare"
        } else dir.absolutePath
    }

    // ---- server --------------------------------------------------------------

    fun startServer() {
        if (serverSocket != null) return
        scope.launch {
            try {
                val ss = ServerSocket()
                ss.reuseAddress = true
                ss.bind(InetSocketAddress(LinkShare.PORT))
                serverSocket = ss
                _serverRunning.value = true
                while (!ss.isClosed) {
                    val socket = try { ss.accept() } catch (_: Throwable) { break }
                    scope.launch { handleConnection(socket) }
                }
            } catch (_: Throwable) {
                _serverRunning.value = false
            }
        }
    }

    fun stopServer() {
        try { serverSocket?.close() } catch (_: Throwable) { }
        serverSocket = null
        _serverRunning.value = false
        stopAdvertise()
        stopDiscover()
    }

    private fun tune(socket: Socket) {
        try { socket.tcpNoDelay = true } catch (_: Throwable) { }
        try { socket.sendBufferSize = 1024 * 1024 } catch (_: Throwable) { }
        try { socket.receiveBufferSize = 1024 * 1024 } catch (_: Throwable) { }
        try { socket.keepAlive = true } catch (_: Throwable) { }
    }

    /** Read one \n-terminated line from a buffered stream (headers/control only). */
    private fun readLine(input: BufferedInputStream, maxBytes: Int = 256 * 1024): String? {
        val sb = StringBuilder()
        var count = 0
        while (count < maxBytes) {
            val b = input.read()
            if (b < 0) return if (sb.isEmpty()) null else sb.toString()
            if (b == '\n'.code) return sb.toString().trimEnd('\r')
            sb.append(b.toChar())
            count++
        }
        return sb.toString()
    }

    private fun writeLine(out: OutputStream, line: String) {
        out.write((line + "\n").toByteArray(Charsets.UTF_8))
        out.flush()
    }

    private suspend fun handleConnection(socket: Socket) {
        tune(socket)
        val control = activeControl ?: Control().also { activeControl = it }
        control.sockets += socket
        try {
            val input = BufferedInputStream(socket.getInputStream(), LinkShare.BUFFER_BYTES)
            val out = BufferedOutputStream(socket.getOutputStream(), 64 * 1024)
            val first = readLine(input) ?: return
            val msg = try { JSONObject(first) } catch (_: Throwable) { return }
            when (msg.optString("t")) {
                "hello" -> handleHello(socket, input, out, msg)
                "pull" -> handlePull(socket, input, out, msg)
                "data" -> handleData(socket, input, out, msg)
                else -> { /* unknown: drop */ }
            }
        } catch (_: Throwable) {
            // Peer vanished or we cancelled; session state is handled by owners.
        } finally {
            control.sockets -= socket
            try { socket.close() } catch (_: Throwable) { }
        }
    }

    // ---- receiving (push) ----------------------------------------------------

    private suspend fun handleHello(socket: Socket, input: BufferedInputStream, out: OutputStream, msg: JSONObject) {
        val peerName = msg.optString("name", "Nearby device")
        val peerModel = msg.optString("model").takeIf { it.isNotBlank() }
        val sid = msg.optString("sid").ifBlank { UUID.randomUUID().toString() }
        val filesArr = msg.optJSONArray("files") ?: JSONArray()
        val files = (0 until filesArr.length()).mapNotNull { i ->
            filesArr.optJSONObject(i)?.let { ShareItem.fromJson(it, i) }
        }
        if (files.isEmpty()) {
            writeLine(out, JSONObject().put("t", "decline").put("reason", "No files offered").toString())
            return
        }
        val codeVerified = msg.optString("code") == myCode
        val accepted = if (codeVerified) true else askUser(
            IncomingRequest(sid, peerName, peerModel, files, files.sumOf { it.size }, codeVerified = false),
            _incoming,
        )
        if (!accepted) {
            writeLine(out, JSONObject().put("t", "decline").put("reason", "Declined on receiver").toString())
            recordHistory(TransferDirection.RECEIVE, peerName, files, "Declined")
            return
        }
        val session = registerSession(sid, peerName, files)
        writeLine(out, acceptMessage(session).toString())
        beginTransferUi(TransferDirection.RECEIVE, peerName, files, session.counters, session.control, "Receiving")
        awaitControlDone(input, out, session, peerName, files)
    }

    /** Wait for the sender's done/cancel on the control connection, then finalize. */
    private suspend fun awaitControlDone(
        input: BufferedInputStream, out: OutputStream,
        session: IncomingSession, peerName: String, files: List<ShareItem>,
    ) {
        var completed = false
        try {
            while (true) {
                val line = readLine(input) ?: break
                val m = try { JSONObject(line) } catch (_: Throwable) { continue }
                when (m.optString("t")) {
                    "done" -> {
                        val ok = finalizeSession(session)
                        writeLine(
                            out,
                            JSONObject().put("t", if (ok) "complete" else "error")
                                .put("reason", if (ok) "" else "Size check failed — retry to resume")
                                .toString(),
                        )
                        completed = ok
                        if (ok) {
                            finishTransferUi(TransferStatus.DONE, "Saved to ${inboxLabel()}")
                            recordHistory(TransferDirection.RECEIVE, peerName, files, "Received", inboxDir().absolutePath)
                        } else {
                            finishTransferUi(TransferStatus.FAILED, "Some files are incomplete. Ask the sender to retry — it will resume.")
                            recordHistory(TransferDirection.RECEIVE, peerName, files, "Incomplete")
                        }
                        break
                    }
                    "cancel" -> break
                }
            }
        } catch (_: Throwable) { }
        if (!completed && !session.finalized) {
            val cancelled = session.control.cancelled
            if (_transfer.value?.status == TransferStatus.ACTIVE || _transfer.value?.status == TransferStatus.PAUSED) {
                finishTransferUi(
                    if (cancelled) TransferStatus.CANCELLED else TransferStatus.FAILED,
                    if (cancelled) "Cancelled. Partial files are kept for resume."
                    else "Connection lost. Partial files are kept — retry resumes where it stopped.",
                )
                recordHistory(TransferDirection.RECEIVE, peerName, files, if (cancelled) "Cancelled" else "Interrupted")
            }
        }
        closeSession(session)
    }

    private fun registerSession(sid: String, peerName: String, files: List<ShareItem>): IncomingSession {
        val dir = inboxDir()
        val control = Control().also { activeControl = it }
        val counters = Counters(files)
        val session = IncomingSession(sid, peerName, files, dir, counters, control)
        // Resume: reload segment bitmaps for .part files from an earlier attempt.
        files.forEachIndexed { i, f ->
            val meta = File(dir, f.name + ".part.meta")
            val part = session.partFiles[i]
            try {
                if (part.exists() && meta.exists()) {
                    val o = JSONObject(meta.readText())
                    if (o.optLong("size") == f.size) {
                        val saved = Base64.decode(o.optString("bits"), Base64.NO_WRAP)
                        saved.copyInto(session.bitmaps[i], 0, 0, min(saved.size, session.bitmaps[i].size))
                        var have = 0L
                        for (seg in 0 until segCount(f.size)) {
                            if (bitGet(session.bitmaps[i], seg)) have += segLength(f.size, seg)
                        }
                        counters.perFile[i].set(have.coerceAtMost(f.size))
                    }
                }
            } catch (_: Throwable) { }
            try {
                val raf = RandomAccessFile(part, "rw")
                if (raf.length() < f.size) raf.setLength(f.size)
                session.rafs[i] = raf
            } catch (_: Throwable) { }
        }
        sessions[sid] = session
        return session
    }

    private fun acceptMessage(session: IncomingSession): JSONObject {
        val have = JSONArray()
        session.bitmaps.forEach { have.put(Base64.encodeToString(it, Base64.NO_WRAP)) }
        return JSONObject().put("t", "accept").put("have", have)
            .put("parallel", LinkShare.MAX_PARALLEL)
    }

    private fun finalizeSession(session: IncomingSession): Boolean {
        var allOk = true
        session.files.forEachIndexed { i, f ->
            try { session.rafs[i]?.close() } catch (_: Throwable) { }
            session.rafs[i] = null
            val part = session.partFiles[i]
            val written = session.counters.perFile[i].get()
            if (written < f.size || !part.exists() || part.length() < f.size) {
                allOk = false
                return@forEachIndexed
            }
            var target = File(session.dir, f.name)
            if (target.exists()) {
                val base = f.name.substringBeforeLast('.', f.name)
                val ext = f.name.substringAfterLast('.', "")
                var n = 1
                while (target.exists()) {
                    target = File(session.dir, if (ext.isEmpty()) "$base ($n)" else "$base ($n).$ext")
                    n++
                }
            }
            val renamed = try { part.renameTo(target) } catch (_: Throwable) { false }
            if (!renamed) {
                // Same-volume rename should work; fall back to copy+delete.
                try {
                    part.inputStream().use { input -> target.outputStream().use { input.copyTo(it, LinkShare.BUFFER_BYTES) } }
                    part.delete()
                } catch (_: Throwable) { allOk = false }
            }
            try { File(session.dir, f.name + ".part.meta").delete() } catch (_: Throwable) { }
            try {
                MediaScannerConnection.scanFile(appContext, arrayOf(target.absolutePath), arrayOf(f.mime), null)
            } catch (_: Throwable) { }
            session.counters.perFile[i].set(f.size)
        }
        session.finalized = allOk
        return allOk
    }

    private fun closeSession(session: IncomingSession) {
        sessions.remove(session.sid)
        session.rafs.forEach { try { it?.close() } catch (_: Throwable) { } }
    }

    /** One data connection: repeated segment header + raw bytes, ack per segment. */
    private suspend fun handleData(socket: Socket, input: BufferedInputStream, out: OutputStream, first: JSONObject) {
        var header: JSONObject? = first
        val buffer = ByteArray(LinkShare.BUFFER_BYTES)
        while (header != null) {
            val h = header
            val session = sessions[h.optString("sid")] ?: return
            val fileIdx = h.optInt("file", -1)
            val segIdx = h.optInt("seg", 0)
            val offset = h.optLong("off", 0L)
            val length = h.optLong("len", 0L)
            if (fileIdx !in session.files.indices || length < 0) return
            val raf = session.rafs[fileIdx] ?: return
            var remaining = length
            var pos = offset
            while (remaining > 0) {
                if (session.control.cancelled) return
                while (session.control.paused && !session.control.cancelled) delay(80)
                val toRead = min(remaining, buffer.size.toLong()).toInt()
                val read = input.read(buffer, 0, toRead)
                if (read < 0) return // sender vanished mid-segment; bitmap not marked
                synchronized(raf) {
                    raf.seek(pos)
                    raf.write(buffer, 0, read)
                }
                pos += read
                remaining -= read
                session.counters.perFile[fileIdx].addAndGet(read.toLong())
            }
            // Segment fully on disk: mark bitmap + persist for resume.
            synchronized(session.bitmaps[fileIdx]) {
                bitSet(session.bitmaps[fileIdx], segIdx)
                persistBitmap(session, fileIdx)
            }
            writeLine(out, "OK")
            val next = readLine(input) ?: return
            header = try { JSONObject(next) } catch (_: Throwable) { null }
            if (header?.optString("t") != "data") return
        }
    }

    private fun persistBitmap(session: IncomingSession, fileIdx: Int) {
        try {
            val f = session.files[fileIdx]
            val meta = File(session.dir, f.name + ".part.meta")
            meta.writeText(
                JSONObject().put("size", f.size)
                    .put("bits", Base64.encodeToString(session.bitmaps[fileIdx], Base64.NO_WRAP))
                    .toString(),
            )
        } catch (_: Throwable) { }
    }

    // ---- sending (push) ------------------------------------------------------

    /**
     * Send [items] to a LinkBin peer at [host]:[port]. Works identically over
     * same-Wi-Fi LAN, Wi-Fi Direct and hotspot — only how we learned the
     * address differs. [network] binds sockets to a joined hotspot network.
     */
    fun sendTo(
        host: String, port: Int = LinkShare.PORT, items: List<ShareItem>,
        code: String?, peerName: String, modeLabel: String, network: Network? = null,
    ) {
        if (items.isEmpty()) return
        lastSend = LastSend(host, port, items, code, peerName, modeLabel)
        scope.launch {
            val control = Control().also { activeControl = it }
            val counters = Counters(items)
            beginTransferUi(TransferDirection.SEND, peerName, items, counters, control, modeLabel)
            publishStatus(TransferStatus.CONNECTING, "Connecting to $peerName…")
            try {
                val socket = connect(host, port, network)
                control.sockets += socket
                val input = BufferedInputStream(socket.getInputStream(), 64 * 1024)
                val out = BufferedOutputStream(socket.getOutputStream(), 64 * 1024)
                val sid = UUID.randomUUID().toString()
                val hello = JSONObject()
                    .put("t", "hello").put("sid", sid)
                    .put("name", LinkShare.deviceName(appContext))
                    .put("model", LinkShare.modelName())
                    .put("code", code ?: "")
                    .put("files", JSONArray().also { arr -> items.forEach { arr.put(it.toJson()) } })
                    .put("total", items.sumOf { it.size })
                writeLine(out, hello.toString())
                publishStatus(TransferStatus.WAITING, "Waiting for $peerName to accept…")
                socket.soTimeout = (LinkShare.ACCEPT_TIMEOUT_MS + 15_000).toInt()
                val replyLine = readLine(input) ?: throw IllegalStateException("No reply from receiver")
                val reply = JSONObject(replyLine)
                if (reply.optString("t") != "accept") {
                    finishTransferUi(TransferStatus.DECLINED, reply.optString("reason", "Declined by receiver"))
                    recordHistory(TransferDirection.SEND, peerName, items, "Declined")
                    return@launch
                }
                socket.soTimeout = 0
                val have = parseHave(reply, items)
                publishStatus(TransferStatus.ACTIVE, null)
                sendSegments(host, port, sid, items, have, counters, control, network)
                if (control.cancelled) throw CancelledException()
                writeLine(out, JSONObject().put("t", "done").toString())
                socket.soTimeout = 30_000
                val finalLine = readLine(input)
                val finalMsg = finalLine?.let { try { JSONObject(it) } catch (_: Throwable) { null } }
                if (finalMsg?.optString("t") == "complete") {
                    items.forEachIndexed { i, f -> counters.perFile[i].set(f.size) }
                    finishTransferUi(TransferStatus.DONE, "Delivered to $peerName")
                    recordHistory(TransferDirection.SEND, peerName, items, "Sent")
                } else {
                    finishTransferUi(
                        TransferStatus.FAILED,
                        finalMsg?.optString("reason")?.takeIf { it.isNotBlank() }
                            ?: "Receiver did not confirm. Retry resumes from where it stopped.",
                    )
                    recordHistory(TransferDirection.SEND, peerName, items, "Incomplete")
                }
            } catch (_: CancelledException) {
                finishTransferUi(TransferStatus.CANCELLED, "Cancelled. Retry resumes from where it stopped.")
                recordHistory(TransferDirection.SEND, peerName, items, "Cancelled")
            } catch (e: Throwable) {
                if (control.cancelled) {
                    finishTransferUi(TransferStatus.CANCELLED, "Cancelled. Retry resumes from where it stopped.")
                    recordHistory(TransferDirection.SEND, peerName, items, "Cancelled")
                } else {
                    finishTransferUi(
                        TransferStatus.FAILED,
                        "Could not reach $peerName (${e.message ?: "connection failed"}). " +
                            "Check both phones are on the same network and LinkShare is open on the receiver.",
                    )
                    recordHistory(TransferDirection.SEND, peerName, items, "Failed")
                }
            } finally {
                control.closeAll()
            }
        }
    }

    private class CancelledException : Exception()

    private fun connect(host: String, port: Int, network: Network?): Socket {
        val socket = Socket()
        tune(socket)
        if (network != null) {
            try { network.bindSocket(socket) } catch (_: Throwable) { }
        }
        socket.connect(InetSocketAddress(host, port), 12_000)
        return socket
    }

    private fun parseHave(reply: JSONObject, items: List<ShareItem>): List<ByteArray> {
        val arr = reply.optJSONArray("have")
        return items.mapIndexed { i, f ->
            val bits = ByteArray(bitmapSize(segCount(f.size)))
            try {
                val encoded = arr?.optString(i) ?: ""
                if (encoded.isNotBlank()) {
                    val saved = Base64.decode(encoded, Base64.NO_WRAP)
                    saved.copyInto(bits, 0, 0, min(saved.size, bits.size))
                }
            } catch (_: Throwable) { }
            bits
        }
    }

    /**
     * The data plane: stripe missing segments over parallel connections.
     * Each connection pulls the next segment from a shared cursor, so fast
     * connections naturally take more work.
     */
    private suspend fun sendSegments(
        host: String, port: Int, sid: String, items: List<ShareItem>,
        have: List<ByteArray>, counters: Counters, control: Control, network: Network?,
    ) {
        data class Segment(val file: Int, val seg: Int, val offset: Long, val length: Long)
        val queue = mutableListOf<Segment>()
        items.forEachIndexed { i, f ->
            var already = 0L
            for (seg in 0 until segCount(f.size)) {
                val len = segLength(f.size, seg)
                if (bitGet(have[i], seg)) already += len
                else queue += Segment(i, seg, seg * LinkShare.SEGMENT_BYTES, len)
            }
            counters.perFile[i].set(already.coerceAtMost(f.size))
        }
        if (queue.isEmpty()) return
        val cursor = AtomicInteger(0)
        val connections = min(LinkShare.MAX_PARALLEL, queue.size)
        coroutineScope {
            (0 until connections).map {
                async(Dispatchers.IO) {
                    val socket = connect(host, port, network)
                    control.sockets += socket
                    try {
                        val input = BufferedInputStream(socket.getInputStream(), 16 * 1024)
                        val out = BufferedOutputStream(socket.getOutputStream(), LinkShare.BUFFER_BYTES)
                        val channels = HashMap<Int, FileChannel?>()
                        val pfds = mutableListOf<android.os.ParcelFileDescriptor>()
                        val buffer = ByteBuffer.allocate(LinkShare.BUFFER_BYTES)
                        try {
                            while (true) {
                                if (control.cancelled) throw CancelledException()
                                val idx = cursor.getAndIncrement()
                                if (idx >= queue.size) break
                                val seg = queue[idx]
                                val item = items[seg.file]
                                val header = JSONObject()
                                    .put("t", "data").put("sid", sid)
                                    .put("file", seg.file).put("seg", seg.seg)
                                    .put("off", seg.offset).put("len", seg.length)
                                writeLine(out, header.toString())
                                val channel = channels.getOrPut(seg.file) {
                                    openChannel(item, pfds)
                                }
                                var pos = seg.offset
                                var remaining = seg.length
                                while (remaining > 0) {
                                    if (control.cancelled) throw CancelledException()
                                    while (control.paused && !control.cancelled) delay(80)
                                    val want = min(remaining, buffer.capacity().toLong()).toInt()
                                    buffer.clear()
                                    buffer.limit(want)
                                    val read = if (channel != null) {
                                        channel.read(buffer, pos)
                                    } else {
                                        readViaStream(item, pos, buffer)
                                    }
                                    if (read < 0) throw IllegalStateException("Could not read ${item.name}")
                                    out.write(buffer.array(), 0, read)
                                    pos += read
                                    remaining -= read
                                    counters.perFile[seg.file].addAndGet(read.toLong())
                                }
                                out.flush()
                                val ack = readLine(input) ?: throw IllegalStateException("Receiver closed the connection")
                                if (ack != "OK") throw IllegalStateException("Receiver rejected a segment")
                            }
                        } finally {
                            pfds.forEach { try { it.close() } catch (_: Throwable) { } }
                        }
                    } finally {
                        control.sockets -= socket
                        try { socket.close() } catch (_: Throwable) { }
                    }
                }
            }.awaitAll()
        }
    }

    private fun openChannel(item: ShareItem, pfds: MutableList<android.os.ParcelFileDescriptor>): FileChannel? {
        return try {
            when {
                item.path != null -> RandomAccessFile(item.path, "r").channel
                item.uri != null -> {
                    val pfd = appContext.contentResolver.openFileDescriptor(item.uri, "r") ?: return null
                    pfds += pfd
                    FileInputStream(pfd.fileDescriptor).channel
                }
                else -> null
            }
        } catch (_: Throwable) { null }
    }

    /** Fallback for providers without seekable descriptors: open + skip + read. */
    private fun readViaStream(item: ShareItem, pos: Long, buffer: ByteBuffer): Int {
        val stream = when {
            item.path != null -> FileInputStream(item.path)
            item.uri != null -> appContext.contentResolver.openInputStream(item.uri)
            else -> null
        } ?: return -1
        stream.use { s ->
            var skipped = 0L
            while (skipped < pos) {
                val n = s.skip(pos - skipped)
                if (n <= 0) {
                    if (s.read() < 0) return -1
                    skipped++
                } else skipped += n
            }
            return s.read(buffer.array(), 0, buffer.limit())
        }
    }

    // ---- pull (receiver initiates; sender hosts group/hotspot) ---------------

    /** Queue files for a peer to pull after joining our hotspot/Direct group. */
    fun prepareOutgoing(items: List<ShareItem>, code: String?) {
        pendingOutgoing = items
        pendingOutgoingCode = code
    }

    fun clearOutgoing() {
        pendingOutgoing = null
        pendingOutgoingCode = null
    }

    fun hasOutgoing(): Boolean = !pendingOutgoing.isNullOrEmpty()

    /** Server side: a receiver connected and asked for our queued files. */
    private suspend fun handlePull(socket: Socket, input: BufferedInputStream, out: OutputStream, msg: JSONObject) {
        val peerName = msg.optString("name", "Nearby device")
        val peerModel = msg.optString("model").takeIf { it.isNotBlank() }
        val items = pendingOutgoing
        if (items.isNullOrEmpty()) {
            writeLine(out, JSONObject().put("t", "decline")
                .put("reason", "Nothing queued to send on this phone").toString())
            return
        }
        val codeVerified = pendingOutgoingCode != null && msg.optString("code") == pendingOutgoingCode
        val approved = if (codeVerified) true else askUser(
            IncomingRequest(
                UUID.randomUUID().toString(), peerName, peerModel,
                items, items.sumOf { it.size }, codeVerified = false,
            ),
            _pullRequest,
        )
        if (!approved) {
            writeLine(out, JSONObject().put("t", "decline").put("reason", "Declined on sender").toString())
            return
        }
        val sid = UUID.randomUUID().toString()
        writeLine(out, JSONObject()
            .put("t", "manifest").put("sid", sid)
            .put("name", LinkShare.deviceName(appContext))
            .put("files", JSONArray().also { arr -> items.forEach { arr.put(it.toJson()) } })
            .put("total", items.sumOf { it.size }).toString())
        socket.soTimeout = (LinkShare.ACCEPT_TIMEOUT_MS + 15_000).toInt()
        val replyLine = readLine(input) ?: return
        val reply = try { JSONObject(replyLine) } catch (_: Throwable) { return }
        if (reply.optString("t") != "accept") return
        socket.soTimeout = 0
        val receiverHost = socket.inetAddress?.hostAddress ?: return
        val control = Control().also { activeControl = it }
        val counters = Counters(items)
        beginTransferUi(TransferDirection.SEND, peerName, items, counters, control, "Sending")
        publishStatus(TransferStatus.ACTIVE, null)
        try {
            val have = parseHave(reply, items)
            sendSegments(receiverHost, LinkShare.PORT, sid, items, have, counters, control, null)
            if (control.cancelled) throw CancelledException()
            writeLine(out, JSONObject().put("t", "done").toString())
            socket.soTimeout = 30_000
            val finalLine = readLine(input)
            val finalMsg = finalLine?.let { try { JSONObject(it) } catch (_: Throwable) { null } }
            if (finalMsg?.optString("t") == "complete") {
                items.forEachIndexed { i, f -> counters.perFile[i].set(f.size) }
                finishTransferUi(TransferStatus.DONE, "Delivered to $peerName")
                recordHistory(TransferDirection.SEND, peerName, items, "Sent")
            } else {
                finishTransferUi(TransferStatus.FAILED, "Receiver did not confirm. Retry resumes.")
                recordHistory(TransferDirection.SEND, peerName, items, "Incomplete")
            }
        } catch (_: CancelledException) {
            finishTransferUi(TransferStatus.CANCELLED, "Cancelled. Retry resumes from where it stopped.")
            recordHistory(TransferDirection.SEND, peerName, items, "Cancelled")
        } catch (e: Throwable) {
            finishTransferUi(TransferStatus.FAILED, "Transfer interrupted (${e.message ?: "connection lost"}). Retry resumes.")
            recordHistory(TransferDirection.SEND, peerName, items, "Failed")
        }
    }

    /**
     * Receiver side of pull: connect to a sender that hosts the network
     * (its hotspot / Wi-Fi Direct group), ask for its queued files, then
     * receive on our own server port.
     */
    fun pullFrom(host: String, port: Int = LinkShare.PORT, code: String?, peerName: String, modeLabel: String, network: Network? = null) {
        scope.launch {
            val control = Control().also { activeControl = it }
            try {
                publishSimple(TransferDirection.RECEIVE, peerName, TransferStatus.CONNECTING, "Connecting to $peerName…", modeLabel)
                val socket = connect(host, port, network)
                control.sockets += socket
                val input = BufferedInputStream(socket.getInputStream(), 64 * 1024)
                val out = BufferedOutputStream(socket.getOutputStream(), 64 * 1024)
                writeLine(out, JSONObject()
                    .put("t", "pull")
                    .put("name", LinkShare.deviceName(appContext))
                    .put("model", LinkShare.modelName())
                    .put("code", code ?: "").toString())
                socket.soTimeout = (LinkShare.ACCEPT_TIMEOUT_MS + 15_000).toInt()
                val line = readLine(input) ?: throw IllegalStateException("No reply from sender")
                val msg = JSONObject(line)
                if (msg.optString("t") != "manifest") {
                    finishTransferUi(TransferStatus.DECLINED, msg.optString("reason", "Sender declined"))
                    return@launch
                }
                socket.soTimeout = 0
                val senderName = msg.optString("name", peerName)
                val sid = msg.optString("sid").ifBlank { UUID.randomUUID().toString() }
                val filesArr = msg.optJSONArray("files") ?: JSONArray()
                val files = (0 until filesArr.length()).mapNotNull { i ->
                    filesArr.optJSONObject(i)?.let { ShareItem.fromJson(it, i) }
                }
                if (files.isEmpty()) {
                    writeLine(out, JSONObject().put("t", "decline").put("reason", "No files").toString())
                    finishTransferUi(TransferStatus.FAILED, "Sender offered no files.")
                    return@launch
                }
                // Presenting a code (scanned/typed) counts as consent on this side too.
                val accepted = if (!code.isNullOrBlank()) true else askUser(
                    IncomingRequest(sid, senderName, null, files, files.sumOf { it.size }, codeVerified = false),
                    _incoming,
                )
                if (!accepted) {
                    writeLine(out, JSONObject().put("t", "decline").put("reason", "Declined on receiver").toString())
                    finishTransferUi(TransferStatus.DECLINED, "You declined the transfer.")
                    recordHistory(TransferDirection.RECEIVE, senderName, files, "Declined")
                    return@launch
                }
                val session = registerSession(sid, senderName, files)
                writeLine(out, acceptMessage(session).toString())
                beginTransferUi(TransferDirection.RECEIVE, senderName, files, session.counters, session.control, modeLabel)
                awaitControlDone(input, out, session, senderName, files)
            } catch (e: Throwable) {
                if (control.cancelled) {
                    finishTransferUi(TransferStatus.CANCELLED, "Cancelled. Partial files are kept for resume.")
                } else {
                    finishTransferUi(
                        TransferStatus.FAILED,
                        "Could not reach $peerName (${e.message ?: "connection failed"}). " +
                            "Make sure you joined their hotspot/group and LinkShare is open there.",
                    )
                }
            } finally {
                control.closeAll()
            }
        }
    }

    // ---- user decisions, pause/resume/cancel/retry ---------------------------

    private suspend fun askUser(request: IncomingRequest, flow: MutableStateFlow<IncomingRequest?>): Boolean {
        val deferred = CompletableDeferred<Boolean>()
        pendingDecisions[request.id] = deferred
        flow.value = request
        val result = withTimeoutOrNull(LinkShare.ACCEPT_TIMEOUT_MS) { deferred.await() } ?: false
        pendingDecisions.remove(request.id)
        if (flow.value?.id == request.id) flow.value = null
        return result
    }

    fun decideIncoming(id: String, accept: Boolean) {
        pendingDecisions[id]?.complete(accept)
    }

    fun decidePull(id: String, accept: Boolean) {
        pendingDecisions[id]?.complete(accept)
    }

    fun pause() {
        activeControl?.paused = true
        publishStatus(TransferStatus.PAUSED, "Paused — connection held open")
    }

    fun resume() {
        activeControl?.paused = false
        publishStatus(TransferStatus.ACTIVE, null)
    }

    fun cancel() {
        val control = activeControl ?: return
        control.cancelled = true
        control.paused = false
        control.closeAll()
    }

    fun retryLast(): Boolean {
        val last = lastSend ?: return false
        sendTo(last.host, last.port, last.items, last.code, last.peerName, last.modeLabel)
        return true
    }

    fun dismissTransfer() {
        if (_transfer.value?.status !in listOf(TransferStatus.ACTIVE, TransferStatus.PAUSED, TransferStatus.CONNECTING, TransferStatus.WAITING)) {
            _transfer.value = null
            transferMeta = null
        }
    }

    fun isBusy(): Boolean = _transfer.value?.status in
        listOf(TransferStatus.ACTIVE, TransferStatus.PAUSED, TransferStatus.CONNECTING, TransferStatus.WAITING)

    fun shutdown() {
        cancel()
        stopServer()
        tickerJob?.cancel()
    }

    // ---- transfer UI state publishing ----------------------------------------

    private fun beginTransferUi(
        direction: TransferDirection, peerName: String, files: List<ShareItem>,
        counters: Counters, control: Control, modeLabel: String,
    ) {
        this.counters = counters
        control.paused = false
        control.cancelled = false
        activeControl = control
        transferMeta = TransferState(
            direction = direction, peerName = peerName, status = TransferStatus.ACTIVE,
            files = files.map { FileProgress(it.name, it.size, 0, it.mime) },
            totalBytes = counters.total, doneBytes = counters.done(), modeLabel = modeLabel,
        )
        publish(transferMeta!!)
        startTicker()
    }

    private fun publishSimple(
        direction: TransferDirection, peerName: String,
        status: TransferStatus, message: String, modeLabel: String,
    ) {
        transferMeta = TransferState(
            direction = direction, peerName = peerName, status = status,
            files = emptyList(), totalBytes = 0, doneBytes = 0,
            message = message, modeLabel = modeLabel,
        )
        publish(transferMeta!!)
    }

    private fun publishStatus(status: TransferStatus, message: String?) {
        val meta = transferMeta ?: return
        transferMeta = meta.copy(status = status, message = message)
        publish(snapshot())
    }

    private fun finishTransferUi(status: TransferStatus, message: String) {
        tickerJob?.cancel()
        val meta = transferMeta
        if (meta != null) {
            transferMeta = meta.copy(status = status, message = message, speedBps = 0.0, etaSeconds = -1)
            publish(snapshot(finalStatus = status, finalMessage = message))
        }
    }

    private fun snapshot(finalStatus: TransferStatus? = null, finalMessage: String? = null): TransferState {
        val meta = transferMeta!!
        val c = counters
        val files = if (c != null && c.files.isNotEmpty()) {
            c.files.mapIndexed { i, f ->
                FileProgress(f.name, f.size, c.perFile[i].get().coerceAtMost(f.size), f.mime)
            }
        } else meta.files
        return meta.copy(
            status = finalStatus ?: meta.status,
            message = finalMessage ?: meta.message,
            files = files,
            totalBytes = c?.total ?: meta.totalBytes,
            doneBytes = c?.done() ?: meta.doneBytes,
        )
    }

    private fun publish(state: TransferState) {
        _transfer.value = state
        try { eventListener?.invoke(state) } catch (_: Throwable) { }
    }

    /** 200 ms ticker: measured speed (EMA) + ETA, throttled UI updates. */
    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = scope.launch {
            var lastDone = counters?.done() ?: 0L
            var lastAt = System.currentTimeMillis()
            var ema = 0.0
            while (true) {
                delay(200)
                val meta = transferMeta ?: break
                if (meta.status in listOf(TransferStatus.DONE, TransferStatus.FAILED, TransferStatus.CANCELLED, TransferStatus.DECLINED)) break
                val now = System.currentTimeMillis()
                val done = counters?.done() ?: 0L
                val dt = (now - lastAt) / 1000.0
                if (dt > 0) {
                    val instant = (done - lastDone) / dt
                    ema = if (ema == 0.0) instant else ema * 0.7 + instant * 0.3
                    lastDone = done
                    lastAt = now
                }
                val remaining = (counters?.total ?: 0L) - done
                val eta = if (ema > 1024 && remaining > 0) (remaining / ema).toLong() else -1L
                val paused = activeControl?.paused == true
                transferMeta = meta.copy(
                    status = if (paused) TransferStatus.PAUSED
                    else if (meta.status == TransferStatus.PAUSED) TransferStatus.ACTIVE
                    else meta.status,
                    speedBps = if (paused) 0.0 else ema,
                    etaSeconds = if (paused) -1 else eta,
                )
                publish(snapshot())
            }
        }
    }

    private fun recordHistory(
        direction: TransferDirection, peerName: String, files: List<ShareItem>,
        status: String, savedDir: String? = null,
    ) {
        ShareHistory.add(
            appContext,
            HistoryEntry(
                id = UUID.randomUUID().toString(),
                atMillis = System.currentTimeMillis(),
                direction = direction,
                peerName = peerName,
                fileCount = files.size,
                totalBytes = files.sumOf { it.size },
                status = status,
                firstFileName = files.firstOrNull()?.name ?: "",
                savedDir = savedDir,
            ),
        )
    }

    // ---- NSD discovery (same Wi-Fi) ------------------------------------------

    private var nsdManager: NsdManager? = null
    private var registrationListener: NsdManager.RegistrationListener? = null
    private var discoveryListener: NsdManager.DiscoveryListener? = null
    private var multicastLock: WifiManager.MulticastLock? = null
    private val resolveQueue = ArrayDeque<NsdServiceInfo>()
    @Volatile private var resolving = false
    private val foundPeers = ConcurrentHashMap<String, SharePeer>()

    fun advertise() {
        if (_advertising.value) return
        try {
            val nsd = appContext.getSystemService(Context.NSD_SERVICE) as NsdManager
            nsdManager = nsd
            val info = NsdServiceInfo().apply {
                serviceName = LinkShare.deviceName(appContext)
                serviceType = LinkShare.SERVICE_TYPE
                port = LinkShare.PORT
                setAttribute("v", "1")
                setAttribute("model", LinkShare.modelName())
            }
            val listener = object : NsdManager.RegistrationListener {
                override fun onServiceRegistered(serviceInfo: NsdServiceInfo) { _advertising.value = true }
                override fun onRegistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) { _advertising.value = false }
                override fun onServiceUnregistered(serviceInfo: NsdServiceInfo) { _advertising.value = false }
                override fun onUnregistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) { _advertising.value = false }
            }
            registrationListener = listener
            nsd.registerService(info, NsdManager.PROTOCOL_DNS_SD, listener)
        } catch (_: Throwable) { _advertising.value = false }
    }

    fun stopAdvertise() {
        try { registrationListener?.let { nsdManager?.unregisterService(it) } } catch (_: Throwable) { }
        registrationListener = null
        _advertising.value = false
    }

    fun discover() {
        if (_discovering.value) return
        try {
            val nsd = appContext.getSystemService(Context.NSD_SERVICE) as NsdManager
            nsdManager = nsd
            // Multicast lock keeps mDNS flowing on many OEM Wi-Fi stacks.
            // Needs CHANGE_WIFI_MULTICAST_STATE; degrade quietly without it.
            try {
                val wifi = appContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
                multicastLock = wifi.createMulticastLock("linkshare").apply {
                    setReferenceCounted(false)
                    acquire()
                }
            } catch (_: Throwable) { multicastLock = null }
            val listener = object : NsdManager.DiscoveryListener {
                override fun onDiscoveryStarted(serviceType: String) { _discovering.value = true }
                override fun onDiscoveryStopped(serviceType: String) { _discovering.value = false }
                override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) { _discovering.value = false }
                override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) { _discovering.value = false }
                override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                    if (serviceInfo.serviceName == LinkShare.deviceName(appContext)) return
                    synchronized(resolveQueue) { resolveQueue.addLast(serviceInfo) }
                    pumpResolveQueue()
                }
                override fun onServiceLost(serviceInfo: NsdServiceInfo) {
                    foundPeers.remove(serviceInfo.serviceName)
                    publishPeers()
                }
            }
            discoveryListener = listener
            nsd.discoverServices(LinkShare.SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener)
        } catch (_: Throwable) { _discovering.value = false }
    }

    /** NSD allows only one resolve at a time; queue them. */
    @Suppress("DEPRECATION")
    private fun pumpResolveQueue() {
        val next: NsdServiceInfo
        synchronized(resolveQueue) {
            if (resolving) return
            next = resolveQueue.removeFirstOrNull() ?: return
            resolving = true
        }
        val nsd = nsdManager
        if (nsd == null) { resolving = false; return }
        try {
            nsd.resolveService(next, object : NsdManager.ResolveListener {
                override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                    resolving = false
                    pumpResolveQueue()
                }
                override fun onServiceResolved(serviceInfo: NsdServiceInfo) {
                    resolving = false
                    val host = serviceInfo.host?.hostAddress
                    if (host != null && host != LinkShare.localIpv4()) {
                        val model = try {
                            serviceInfo.attributes["model"]?.let { String(it, Charsets.UTF_8) }
                        } catch (_: Throwable) { null }
                        foundPeers[serviceInfo.serviceName] = SharePeer(
                            name = serviceInfo.serviceName,
                            host = host,
                            port = serviceInfo.port.takeIf { it > 0 } ?: LinkShare.PORT,
                            model = model,
                            source = SharePeer.Source.LAN,
                        )
                        publishPeers()
                    }
                    pumpResolveQueue()
                }
            })
        } catch (_: Throwable) {
            resolving = false
            pumpResolveQueue()
        }
    }

    private fun publishPeers() {
        _peers.value = foundPeers.values.sortedBy { it.name.lowercase() }
    }

    fun stopDiscover() {
        try { discoveryListener?.let { nsdManager?.stopServiceDiscovery(it) } } catch (_: Throwable) { }
        discoveryListener = null
        _discovering.value = false
        try { multicastLock?.release() } catch (_: Throwable) { }
        multicastLock = null
        foundPeers.clear()
        publishPeers()
    }

    companion object {
        fun segCount(size: Long): Int =
            if (size <= 0) 1 else ceil(size.toDouble() / LinkShare.SEGMENT_BYTES).toInt()

        fun segLength(size: Long, seg: Int): Long {
            if (size <= 0) return 0
            val offset = seg * LinkShare.SEGMENT_BYTES
            return min(LinkShare.SEGMENT_BYTES, size - offset).coerceAtLeast(0)
        }

        fun bitmapSize(segments: Int): Int = (segments + 7) / 8

        fun bitGet(bits: ByteArray, index: Int): Boolean {
            val byte = index / 8
            if (byte >= bits.size) return false
            return (bits[byte].toInt() shr (index % 8)) and 1 == 1
        }

        fun bitSet(bits: ByteArray, index: Int) {
            val byte = index / 8
            if (byte >= bits.size) return
            bits[byte] = (bits[byte].toInt() or (1 shl (index % 8))).toByte()
        }
    }
}
