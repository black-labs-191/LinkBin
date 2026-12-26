package com.blacklabs.linkbin.explorer

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.MediaStore
import android.provider.Settings
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import java.io.File
import java.security.MessageDigest

/** A place to start browsing: internal storage, SD card, USB… */
data class Volume(val name: String, val path: String, val total: Long, val free: Long)

/** What paste does when the destination already has an item with the same name. */
enum class ConflictPolicy { SKIP, REPLACE, KEEP_BOTH }

/** Live progress of a copy/move: files and bytes done so far, and the file being worked on. */
data class TransferProgress(
    val doneFiles: Int, val totalFiles: Int,
    val doneBytes: Long, val totalBytes: Long,
    val current: String
)

/** Outcome of a paste: how many top-level items landed, were skipped, or failed. */
data class TransferResult(val done: Int, val skipped: Int, val failed: Int)

/** Everything the file explorer does with real files on the phone. Works from Android 7. */
object FileOps {
    /** Android 11+: "All files access"; Android 7–10: storage permission. */
    fun hasAccess(ctx: Context): Boolean = if (Build.VERSION.SDK_INT >= 30) Environment.isExternalStorageManager()
    else ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.WRITE_EXTERNAL_STORAGE) == android.content.pm.PackageManager.PERMISSION_GRANTED

    fun askAllFiles(ctx: Context) {
        if (Build.VERSION.SDK_INT >= 30) {
            try {
                ctx.startActivity(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:" + ctx.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (e: Exception) {
                try { ctx.startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) { }
            }
        }
    }

    fun volumes(ctx: Context): List<Volume> {
        val out = ArrayList<Volume>()
        val main = Environment.getExternalStorageDirectory()
        out.add(Volume("Internal storage", main.path, space(main).first, space(main).second))
        // SD cards and USB: from the app's own folders on each volume (…/Android/data/<pkg>/files)
        ctx.getExternalFilesDirs(null).drop(1).filterNotNull().forEach { f ->
            val root = f.path.substringBefore("/Android/data")
            if (root.isNotBlank() && out.none { it.path == root }) {
                val r = File(root)
                out.add(Volume("SD card / USB", root, space(r).first, space(r).second))
            }
        }
        return out
    }

    /** Well-known folders on internal storage that exist, for the roots row: label to path. */
    fun quickPlaces(): List<Pair<String, String>> {
        val root = Environment.getExternalStorageDirectory()
        return listOf(
            "Downloads" to "Download", "Camera" to "DCIM", "Pictures" to "Pictures",
            "Documents" to "Documents", "Music" to "Music", "Movies" to "Movies"
        ).map { (label, rel) -> label to File(root, rel).path }.filter { File(it.second).isDirectory }
    }

    private fun space(f: File): Pair<Long, Long> = try {
        val s = StatFs(f.path); s.blockCountLong * s.blockSizeLong to s.availableBlocksLong * s.blockSizeLong
    } catch (e: Exception) { 0L to 0L }

    fun list(dir: File, hidden: Boolean): List<File> = (dir.listFiles() ?: emptyArray()).filter { hidden || !it.name.startsWith(".") }

    fun sort(list: List<File>, by: String, foldersFirst: Boolean = true): List<File> {
        val s = when (by) {
            "size" -> list.sortedByDescending { if (it.isDirectory) 0 else it.length() }
            "date" -> list.sortedByDescending { it.lastModified() }
            "type" -> list.sortedWith(compareBy<File> { it.extension.lowercase() }.thenBy { it.name.lowercase() })
            else -> list.sortedBy { it.name.lowercase() }
        }
        return if (foldersFirst) s.sortedByDescending { it.isDirectory } else s
    }

    fun sizeOf(f: File): Long = if (f.isDirectory) (f.listFiles() ?: emptyArray()).sumOf { sizeOf(it) } else f.length()
    fun countIn(f: File): Int = f.listFiles()?.size ?: 0

    private fun freeName(dir: File, name: String): File {
        var t = File(dir, name); var k = 1
        while (t.exists()) {
            val base = name.substringBeforeLast('.'); val ext = if (name.contains('.') && !name.startsWith('.')) "." + name.substringAfterLast('.') else ""
            t = File(dir, "$base (${k++})$ext")
        }
        return t
    }

    fun copy(src: File, toDir: File): Boolean = try {
        val dest = freeName(toDir, src.name)
        if (src.isDirectory) src.copyRecursively(dest, overwrite = false) else { src.copyTo(dest); true }
    } catch (e: Exception) { false }

    fun move(src: File, toDir: File): Boolean {
        if (toDir.path.startsWith(src.path + "/") || toDir == src) return false
        val dest = freeName(toDir, src.name)
        if (src.renameTo(dest)) return true
        return copy(src, toDir) && src.deleteRecursively()
    }

    /** Names in [toDir] that pasting [sources] would clash with (same name, different item). */
    fun conflicts(sources: List<File>, toDir: File): List<String> =
        sources.filter { src ->
            val dest = File(toDir, src.name)
            dest.exists() && dest.canonicalPath != src.canonicalPath
        }.map { it.name }

    private class Counter(var files: Int = 0, var bytes: Long = 0L)

    private fun measure(f: File, c: Counter) {
        if (f.isDirectory) (f.listFiles() ?: emptyArray()).forEach { measure(it, c) }
        else { c.files++; c.bytes += f.length() }
    }

    /** Copies one file byte-wise so progress can be reported as it goes. */
    private fun copyFileProgress(src: File, dest: File, total: Counter, done: Counter, onProgress: (TransferProgress) -> Unit) {
        dest.parentFile?.mkdirs()
        src.inputStream().use { input ->
            dest.outputStream().use { output ->
                val buf = ByteArray(256 * 1024)
                while (true) {
                    val r = input.read(buf)
                    if (r < 0) break
                    output.write(buf, 0, r)
                    done.bytes += r
                    onProgress(TransferProgress(done.files, total.files, done.bytes, total.bytes, src.name))
                }
            }
        }
        dest.setLastModified(src.lastModified())
        done.files++
        onProgress(TransferProgress(done.files, total.files, done.bytes, total.bytes, src.name))
    }

    private fun copyTreeProgress(src: File, dest: File, total: Counter, done: Counter, onProgress: (TransferProgress) -> Unit) {
        if (src.isDirectory) {
            dest.mkdirs()
            (src.listFiles() ?: emptyArray()).forEach { child -> copyTreeProgress(child, File(dest, child.name), total, done, onProgress) }
            dest.setLastModified(src.lastModified())
        } else copyFileProgress(src, dest, total, done, onProgress)
    }

    /**
     * Copies [sources] into [toDir] honouring [policy] for name clashes, reporting
     * file/byte progress. Blocking: call from a background dispatcher.
     */
    fun copyWithProgress(
        sources: List<File>, toDir: File, policy: ConflictPolicy,
        onProgress: (TransferProgress) -> Unit = {}
    ): TransferResult {
        val total = Counter(); sources.forEach { measure(it, total) }
        val done = Counter()
        var ok = 0; var skipped = 0; var failed = 0
        onProgress(TransferProgress(0, total.files, 0, total.bytes, ""))
        for (src in sources) {
            try {
                if (!src.exists()) { failed++; continue }
                if (src.isDirectory && (toDir.canonicalPath == src.canonicalPath ||
                        toDir.canonicalPath.startsWith(src.canonicalPath + File.separator))) { failed++; continue }
                var dest = File(toDir, src.name)
                if (dest.exists()) {
                    if (dest.canonicalPath == src.canonicalPath) {
                        // Pasting onto itself: keep both makes a copy, anything else is a no-op.
                        if (policy != ConflictPolicy.KEEP_BOTH) { skipped++; continue }
                        dest = freeName(toDir, src.name)
                    } else when (policy) {
                        ConflictPolicy.SKIP -> { skipped++; continue }
                        ConflictPolicy.REPLACE -> if (!dest.deleteRecursively()) { failed++; continue }
                        ConflictPolicy.KEEP_BOTH -> dest = freeName(toDir, src.name)
                    }
                }
                copyTreeProgress(src, dest, total, done, onProgress)
                ok++
            } catch (e: Exception) { failed++ }
        }
        onProgress(TransferProgress(total.files, total.files, total.bytes, total.bytes, ""))
        return TransferResult(ok, skipped, failed)
    }

    /**
     * Moves [sources] into [toDir] honouring [policy]. A plain rename is used when the
     * destination is free (instant, same volume); otherwise it falls back to a
     * progress-reporting copy followed by deleting the source. Blocking.
     */
    fun moveWithProgress(
        sources: List<File>, toDir: File, policy: ConflictPolicy,
        onProgress: (TransferProgress) -> Unit = {}
    ): TransferResult {
        var ok = 0; var skipped = 0; var failed = 0
        val slow = ArrayList<File>()
        for (src in sources) {
            val dest = File(toDir, src.name)
            when {
                !src.exists() -> failed++
                src.isDirectory && (toDir.canonicalPath == src.canonicalPath ||
                    toDir.canonicalPath.startsWith(src.canonicalPath + File.separator)) -> failed++
                dest.exists() && dest.canonicalPath == src.canonicalPath -> skipped++
                !dest.exists() && src.renameTo(dest) -> ok++
                else -> slow.add(src)
            }
        }
        if (slow.isNotEmpty()) {
            val r = copyWithProgress(slow, toDir, policy, onProgress)
            // Only sources that really landed are removed; skipped ones stay put, and
            // if anything failed the sources are kept so nothing is lost.
            if (r.failed == 0) slow.forEach { src ->
                val dest = File(toDir, src.name)
                val landed = when (policy) {
                    ConflictPolicy.SKIP -> false
                    ConflictPolicy.REPLACE -> dest.exists()
                    ConflictPolicy.KEEP_BOTH -> true
                }
                if (landed && dest.canonicalPath != src.canonicalPath) src.deleteRecursively()
            }
            ok += r.done; skipped += r.skipped; failed += r.failed
        }
        return TransferResult(ok, skipped, failed)
    }

    /** Every file and folder inside [f], at any depth (for Properties). */
    fun countRecursive(f: File): Int =
        if (f.isDirectory) (f.listFiles() ?: emptyArray()).sumOf { 1 + countRecursive(it) } else 0

    fun delete(f: File): Boolean = f.deleteRecursively()

    fun rename(f: File, name: String): File? {
        val t = File(f.parentFile, name.replace('/', '_'))
        return if (!t.exists() && f.renameTo(t)) t else null
    }

    fun mkdir(dir: File, name: String): Boolean = File(dir, name.replace('/', '_')).mkdirs()
    fun newFile(dir: File, name: String): Boolean = try { File(dir, name.replace('/', '_')).createNewFile() } catch (e: Exception) { false }

    fun md5(f: File): String = try {
        val md = MessageDigest.getInstance("MD5")
        f.inputStream().use { i -> val b = ByteArray(64 * 1024); while (true) { val r = i.read(b); if (r < 0) break; md.update(b, 0, r) } }
        md.digest().joinToString("") { "%02x".format(it) }
    } catch (e: Exception) { "" }

    /** Packs files/folders into an archive next to them. */
    fun compress(items: List<File>, out: File, format: String) {
        val list = ArrayList<Pair<File, String>>()
        items.forEach { root ->
            if (root.isDirectory) root.walkTopDown().filter { it.isFile }.forEach { list.add(it to root.name + "/" + it.relativeTo(root).path) }
            else list.add(root to root.name)
        }
        require(list.isNotEmpty()) { "Select at least one file" }
        require(out.createNewFile()) { "This archive already exists. Choose a different name." }
        try { com.blacklabs.linkbin.archive.Archives.create(out, format, list) }
        catch (t: Throwable) { out.delete(); throw t }
    }

    /** Unpacks an archive into [toDir], keeping its folders. Returns the number of files. */
    fun extract(archive: File, toDir: File): Int {
        var n = 0
        com.blacklabs.linkbin.archive.Archives.forEach(archive, null) { raw, _, data ->
            val clean = raw.replace('\\', '/').trimStart('/')
            if (data != null && clean.isNotBlank() && clean.split('/').none { it == ".." }) {
                val dest = File(toDir, clean)
                require(dest.canonicalPath.startsWith(toDir.canonicalPath + File.separator)) { "Invalid destination" }
                dest.parentFile?.mkdirs()
                require(dest.createNewFile()) { "File already exists: ${dest.name}" }
                dest.outputStream().use { o -> data.copyTo(o) }
                n++
            }
        }
        return n
    }

    fun mimeOf(f: File): String = android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(f.extension.lowercase()) ?: "*/*"

    fun uriOf(ctx: Context, f: File): Uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".fileprovider", f)

    fun openWith(ctx: Context, f: File): Boolean = try {
        ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_VIEW).setDataAndType(uriOf(ctx, f), mimeOf(f))
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), "Open with").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true
    } catch (e: Exception) { false }

    fun share(ctx: Context, files: List<File>) {
        try {
            val uris = ArrayList(files.filter { it.isFile }.map { uriOf(ctx, it) })
            val i = if (uris.size == 1) Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, uris[0]).setType(mimeOf(files[0]))
            else Intent(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris).setType("*/*")
            ctx.startActivity(Intent.createChooser(i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), "Share").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Exception) { }
    }

    /** Files of one kind anywhere on the phone (from Android's media index). */
    fun byKind(ctx: Context, kind: String, limit: Int = 500): List<File> {
        val sel = when (kind) {
            "image" -> "${MediaStore.Files.FileColumns.MEDIA_TYPE}=${MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE}"
            "video" -> "${MediaStore.Files.FileColumns.MEDIA_TYPE}=${MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO}"
            "audio" -> "${MediaStore.Files.FileColumns.MEDIA_TYPE}=${MediaStore.Files.FileColumns.MEDIA_TYPE_AUDIO}"
            "doc" -> listOf("pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "csv", "odt", "rtf", "epub").joinToString(" OR ") { "${MediaStore.Files.FileColumns.DATA} LIKE '%.$it'" }
            "apk" -> listOf("apk", "apks", "xapk", "apkm").joinToString(" OR ") { "${MediaStore.Files.FileColumns.DATA} LIKE '%.$it'" }
            "archive" -> com.blacklabs.linkbin.archive.Archives.extensions.joinToString(" OR ") { "${MediaStore.Files.FileColumns.DATA} LIKE '%.$it'" }
            else -> return emptyList()
        }
        val out = ArrayList<File>()
        try {
            @Suppress("DEPRECATION")
            ctx.contentResolver.query(MediaStore.Files.getContentUri("external"), arrayOf(MediaStore.Files.FileColumns.DATA), sel, null,
                MediaStore.Files.FileColumns.DATE_MODIFIED + " DESC")?.use { c ->
                while (c.moveToNext() && out.size < limit) { c.getString(0)?.let { p -> File(p).takeIf { it.exists() }?.let { out.add(it) } } }
            }
        } catch (_: Exception) { }
        return out
    }

    /** Searches names inside [dir] (and below), up to [limit] hits. */
    fun search(dir: File, q: String, limit: Int = 300, hidden: Boolean = false): List<File> {
        val out = ArrayList<File>()
        try {
            dir.walkTopDown().maxDepth(12).onEnter { hidden || !it.name.startsWith(".") || it == dir }.forEach { f ->
                if (out.size >= limit) return out
                if (f != dir && f.name.contains(q, true)) out.add(f)
            }
        } catch (_: Exception) { }
        return out
    }
}
