package com.blacklabs.linkbin.share

import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.provider.Settings
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.Inet4Address
import java.net.NetworkInterface
import java.util.Locale

/**
 * LinkShare shared models + small helpers.
 *
 * Wire protocol (all modes ride the same engine; only discovery/transport setup differs):
 *  - One control TCP connection carries newline-delimited JSON messages.
 *  - Push: sender -> {"t":"hello", name, model, code?, files:[{name,size,mime}], total, sid}
 *          receiver -> {"t":"accept", have:[base64 segment bitmaps]} | {"t":"decline", reason}
 *  - Pull (receiver initiates, e.g. sender hosts the Wi-Fi Direct group / hotspot):
 *          receiver -> {"t":"pull", name, model, code?}
 *          sender   -> {"t":"manifest", sid, files, total} | {"t":"decline", reason}
 *          receiver -> {"t":"accept", have:[...]} | {"t":"decline", reason}
 *  - Data: up to [LinkShare.MAX_PARALLEL] extra TCP connections, sender -> receiver.
 *    Each carries repeated segments: one JSON header line
 *    {"t":"data", sid, file, off, len} followed by exactly len raw bytes.
 *    Receiver writes at the offset, marks the segment bitmap, replies "OK\n".
 *  - Sender -> {"t":"done"} on the control connection when every segment is acked;
 *    receiver verifies sizes, renames .part files to final names, replies {"t":"complete"}.
 *  - Either side cancelling closes its sockets; .part files + bitmaps stay on the
 *    receiver, so a retry resumes instead of restarting (real resume, not a label).
 */
object LinkShare {
    /** TCP port for the LinkShare control + data connections. */
    const val PORT = 47821

    /** TCP port for the browser-share HTTP server. */
    const val HTTP_PORT = 47822

    /** NSD/mDNS service type for same-Wi-Fi discovery. */
    const val SERVICE_TYPE = "_linkshare._tcp."

    /** Files are striped into segments of this size across parallel connections. */
    const val SEGMENT_BYTES = 8L * 1024 * 1024

    /** Socket read/write buffer. Large buffers are the cheapest speed there is. */
    const val BUFFER_BYTES = 512 * 1024

    /** Parallel data connections cap. 4 saturates Wi-Fi without thrashing it. */
    const val MAX_PARALLEL = 4

    /** How long an incoming-transfer prompt waits before auto-declining. */
    const val ACCEPT_TIMEOUT_MS = 60_000L

    fun deviceName(ctx: Context): String {
        val fromSettings = try {
            Settings.Global.getString(ctx.contentResolver, Settings.Global.DEVICE_NAME)
        } catch (_: Throwable) { null }
        return fromSettings?.takeIf { it.isNotBlank() }
            ?: listOf(Build.MANUFACTURER, Build.MODEL).filter { !it.isNullOrBlank() }
                .joinToString(" ").ifBlank { "Android phone" }
    }

    fun modelName(): String =
        listOf(Build.MANUFACTURER, Build.MODEL).filter { !it.isNullOrBlank() }
            .joinToString(" ").ifBlank { "Android" }

    /** Best-effort LAN IPv4 (Wi-Fi first, then hotspot/AP interfaces, then anything). */
    fun localIpv4(): String? {
        val candidates = mutableListOf<Pair<Int, String>>()
        try {
            val ifaces = NetworkInterface.getNetworkInterfaces() ?: return null
            for (iface in ifaces) {
                if (!iface.isUp || iface.isLoopback) continue
                val name = iface.name.lowercase(Locale.US)
                val rank = when {
                    name.startsWith("wlan") -> 0
                    name.startsWith("ap") || name.contains("softap") || name.startsWith("swlan") -> 1
                    name.startsWith("p2p") -> 2
                    name.startsWith("eth") -> 3
                    else -> 4
                }
                for (addr in iface.inetAddresses) {
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        candidates += rank to (addr.hostAddress ?: continue)
                    }
                }
            }
        } catch (_: Throwable) { }
        return candidates.minByOrNull { it.first }?.second
    }

    /** All non-loopback IPv4s, for hotspot screens where the AP address is ambiguous. */
    fun allIpv4(): List<String> {
        val out = mutableListOf<String>()
        try {
            val ifaces = NetworkInterface.getNetworkInterfaces() ?: return out
            for (iface in ifaces) {
                if (!iface.isUp || iface.isLoopback) continue
                for (addr in iface.inetAddresses) {
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        addr.hostAddress?.let { out += it }
                    }
                }
            }
        } catch (_: Throwable) { }
        return out.distinct()
    }

    fun fmtBytes(bytes: Long): String {
        if (bytes < 1024) return "$bytes B"
        val units = arrayOf("KB", "MB", "GB", "TB")
        var v = bytes / 1024.0
        var i = 0
        while (v >= 1024 && i < units.lastIndex) { v /= 1024; i++ }
        return if (v >= 100) String.format(Locale.US, "%.0f %s", v, units[i])
        else String.format(Locale.US, "%.1f %s", v, units[i])
    }

    fun fmtSpeed(bytesPerSec: Double): String = when {
        bytesPerSec <= 0 -> "—"
        bytesPerSec < 1024 * 1024 -> String.format(Locale.US, "%.0f KB/s", bytesPerSec / 1024)
        else -> String.format(Locale.US, "%.1f MB/s", bytesPerSec / (1024 * 1024))
    }

    fun fmtEta(seconds: Long): String = when {
        seconds < 0 -> "—"
        seconds < 60 -> "${seconds}s left"
        seconds < 3600 -> "${seconds / 60}m ${seconds % 60}s left"
        else -> "${seconds / 3600}h ${(seconds % 3600) / 60}m left"
    }

    fun mimeForName(name: String): String {
        val ext = name.substringAfterLast('.', "").lowercase(Locale.US)
        return android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
            ?: "application/octet-stream"
    }

    /** Strip path separators and control chars from a peer-supplied file name. */
    fun safeFileName(raw: String): String {
        val cleaned = raw.replace('\\', '/').substringAfterLast('/')
            .filter { it.code >= 32 && it != ':' && it != '*' && it != '?' && it != '"' && it != '<' && it != '>' && it != '|' }
            .trim().trim('.')
        return cleaned.ifBlank { "received-file" }.take(180)
    }
}

/** One file queued to send. Backed by a content Uri or a plain file path (APKs). */
data class ShareItem(
    val id: String,
    val name: String,
    val size: Long,
    val mime: String,
    val uri: Uri? = null,
    val path: String? = null,
    /** e.g. package name for apps, shown as a subtitle. */
    val detail: String? = null,
) {
    fun toJson(): JSONObject = JSONObject()
        .put("name", name).put("size", size).put("mime", mime)

    companion object {
        fun fromJson(o: JSONObject, index: Int): ShareItem = ShareItem(
            id = "remote-$index",
            name = LinkShare.safeFileName(o.optString("name", "file-$index")),
            size = o.optLong("size", 0L).coerceAtLeast(0L),
            mime = o.optString("mime", "application/octet-stream"),
        )

        /** Resolve a picked content Uri into a queue item (name/size/mime). */
        fun fromUri(ctx: Context, uri: Uri): ShareItem? {
            var name: String? = null
            var size = -1L
            try {
                ctx.contentResolver.query(uri, null, null, null, null)?.use { c ->
                    if (c.moveToFirst()) {
                        val ni = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val si = c.getColumnIndex(OpenableColumns.SIZE)
                        if (ni >= 0) name = c.getString(ni)
                        if (si >= 0 && !c.isNull(si)) size = c.getLong(si)
                    }
                }
            } catch (_: Throwable) { }
            if (size < 0) {
                // Some providers don't report SIZE; the descriptor length usually does.
                try {
                    ctx.contentResolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                        if (afd.length >= 0) size = afd.length
                    }
                } catch (_: Throwable) { }
            }
            val mime = try { ctx.contentResolver.getType(uri) } catch (_: Throwable) { null }
            val finalName = LinkShare.safeFileName(name ?: uri.lastPathSegment ?: "file")
            return ShareItem(
                id = uri.toString(),
                name = finalName,
                size = size.coerceAtLeast(0L),
                mime = mime ?: LinkShare.mimeForName(finalName),
                uri = uri,
            )
        }

        fun fromFile(file: File, displayName: String = file.name, detail: String? = null): ShareItem =
            ShareItem(
                id = file.absolutePath,
                name = LinkShare.safeFileName(displayName),
                size = file.length(),
                mime = LinkShare.mimeForName(displayName),
                path = file.absolutePath,
                detail = detail,
            )
    }
}

/** A LinkBin peer found on the LAN (NSD) or via Wi-Fi Direct. */
data class SharePeer(
    val name: String,
    val host: String?,
    val port: Int = LinkShare.PORT,
    val model: String? = null,
    /** Wi-Fi Direct device address, when the peer came from P2P discovery. */
    val p2pAddress: String? = null,
    val source: Source = Source.LAN,
) {
    enum class Source { LAN, WIFI_DIRECT }
}

enum class TransferDirection { SEND, RECEIVE }

enum class TransferStatus { WAITING, CONNECTING, ACTIVE, PAUSED, DONE, FAILED, CANCELLED, DECLINED }

data class FileProgress(
    val name: String,
    val size: Long,
    val done: Long,
    val mime: String = "application/octet-stream",
) {
    val fraction: Float get() = if (size <= 0) 1f else (done.toFloat() / size).coerceIn(0f, 1f)
}

/** Live snapshot of the current transfer, republished at most every 200 ms. */
data class TransferState(
    val direction: TransferDirection,
    val peerName: String,
    val status: TransferStatus,
    val files: List<FileProgress>,
    val totalBytes: Long,
    val doneBytes: Long,
    val speedBps: Double = 0.0,
    val etaSeconds: Long = -1,
    val message: String? = null,
    val modeLabel: String = "",
) {
    val fraction: Float
        get() = if (totalBytes <= 0) 0f else (doneBytes.toFloat() / totalBytes).coerceIn(0f, 1f)
}

/** An incoming transfer waiting for the user to accept or decline. */
data class IncomingRequest(
    val id: String,
    val peerName: String,
    val peerModel: String?,
    val files: List<ShareItem>,
    val totalBytes: Long,
    /** True when the sender presented this device's pairing code (auto-accept). */
    val codeVerified: Boolean,
)

/** One persisted history row. */
data class HistoryEntry(
    val id: String,
    val atMillis: Long,
    val direction: TransferDirection,
    val peerName: String,
    val fileCount: Int,
    val totalBytes: Long,
    val status: String,
    val firstFileName: String,
    val savedDir: String? = null,
)

/**
 * Transfer history, persisted as JSON in app-private storage.
 * Deliberately not Room: no schema change, survives independently.
 */
object ShareHistory {
    private const val MAX_ENTRIES = 200

    private fun file(ctx: Context): File = File(ctx.filesDir, "linkshare_history.json")

    @Synchronized
    fun load(ctx: Context): List<HistoryEntry> = try {
        val f = file(ctx)
        if (!f.exists()) emptyList()
        else {
            val arr = JSONArray(f.readText())
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                HistoryEntry(
                    id = o.optString("id"),
                    atMillis = o.optLong("at"),
                    direction = if (o.optString("dir") == "SEND") TransferDirection.SEND else TransferDirection.RECEIVE,
                    peerName = o.optString("peer"),
                    fileCount = o.optInt("count"),
                    totalBytes = o.optLong("bytes"),
                    status = o.optString("status"),
                    firstFileName = o.optString("first"),
                    savedDir = o.optString("dirPath").takeIf { it.isNotBlank() },
                )
            }.sortedByDescending { it.atMillis }
        }
    } catch (_: Throwable) { emptyList() }

    @Synchronized
    fun add(ctx: Context, entry: HistoryEntry) {
        try {
            val current = load(ctx).toMutableList()
            current.add(0, entry)
            val trimmed = current.take(MAX_ENTRIES)
            val arr = JSONArray()
            for (e in trimmed) {
                arr.put(JSONObject()
                    .put("id", e.id).put("at", e.atMillis)
                    .put("dir", e.direction.name).put("peer", e.peerName)
                    .put("count", e.fileCount).put("bytes", e.totalBytes)
                    .put("status", e.status).put("first", e.firstFileName)
                    .put("dirPath", e.savedDir ?: ""))
            }
            file(ctx).writeText(arr.toString())
        } catch (_: Throwable) { }
    }

    @Synchronized
    fun clear(ctx: Context) {
        try { file(ctx).delete() } catch (_: Throwable) { }
    }
}
