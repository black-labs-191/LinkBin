package com.blacklabs.linkbin.backup

import android.content.Context
import android.os.Build
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * A full LinkBin backup: one zip holding EVERYTHING in the app.
 *
 *  - db/linkbin.db        all links, folders, tags, notes, rules, offline pages and the file list
 *  - files/files/...         every stored file (PDF, Excel, Word, photos, videos, music, APK backups)
 *  - files/wallpaper.jpg     your background photo
 *  - prefs.json              every setting: theme, bottom bar, app icon, tab looks, lock, where you were
 *  - linkbin-backup.json     what the backup is (date, phone, counts)
 *
 * Restoring is done in two steps so nothing is open while it is replaced: the zip is unpacked into
 * a staging folder, the app restarts, and [applyPending] moves everything into place before the
 * database is opened.
 */
object FullBackup {
    private const val DB_NAME = "linkbin.db"
    private const val OLD_DB = "datashelf.db"

    // Keep installed databases and their SQLite sidecars together. New installs
    // and every newly written archive use the current product name.
    fun databaseName(ctx: Context) = if (ctx.getDatabasePath(OLD_DB).exists()) OLD_DB else DB_NAME
    fun preferencesName(ctx: Context) =
        if (ctx.getSharedPreferences("datashelf_prefs", Context.MODE_PRIVATE).all.isNotEmpty())
            "datashelf_prefs" else "linkbin_prefs"
    private const val MANIFEST = "linkbin-backup.json"
    private const val STAGING = "restore_staging"
    private const val READY = "READY"

    /** Parts of the app's private folder that belong in a backup. */
    private val KEEP = listOf("files", "wallpaper.jpg", "vault-transfer.lbv")

    data class Info(val createdAt: Long, val links: Int, val folders: Int, val files: Int, val bytes: Long, val device: String)

    private fun staging(ctx: Context) = File(ctx.filesDir, STAGING)

    /** Bytes the next backup will hold (before compression). */
    fun estimateBytes(ctx: Context): Long {
        var total = ctx.getDatabasePath(databaseName(ctx)).length()
        KEEP.forEach { total += sizeOf(File(ctx.filesDir, it)) }
        return total
    }

    private fun sizeOf(f: File): Long = when {
        !f.exists() -> 0L
        f.isFile -> f.length()
        else -> f.listFiles()?.sumOf { sizeOf(it) } ?: 0L
    }

    // ------------------------------------------------------------------ writing

    /** Writes the whole app into [out] as a zip. [progress] gets short status lines. */
    fun write(ctx: Context, out: OutputStream, counts: Info, progress: (String) -> Unit = {}) {
        // make the database file complete on disk before copying it
        try {
            val app = ctx.applicationContext as com.blacklabs.linkbin.LinkBinApp
            app.db.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(FULL)").use { it.moveToFirst() }
        } catch (_: Exception) { }

        ZipOutputStream(BufferedOutputStream(out, 1 shl 16)).use { zip ->
            zip.setLevel(Deflater.BEST_SPEED)
            val manifest = JSONObject()
                .put("app", "LinkBin")
                .put("format", 1)
                .put("createdAt", counts.createdAt)
                .put("appVersion", appVersion(ctx))
                .put("device", Build.MANUFACTURER + " " + Build.MODEL)
                .put("android", Build.VERSION.RELEASE)
                .put("filesDir", ctx.filesDir.absolutePath)
                .put("links", counts.links)
                .put("folders", counts.folders)
                .put("files", counts.files)
                .put("bytes", counts.bytes)
            putText(zip, MANIFEST, manifest.toString(2))
            progress("Saving settings…")
            putText(zip, "prefs.json", prefsToJson(ctx).toString())

            progress("Saving links and folders…")
            val db = ctx.getDatabasePath(databaseName(ctx))
            if (db.exists()) putFile(zip, "db/$DB_NAME", db)
            val wal = File(db.path + "-wal")
            if (wal.exists() && wal.length() > 0) putFile(zip, "db/$DB_NAME-wal", wal)

            val all = ArrayList<Pair<String, File>>()
            KEEP.forEach { name -> collect(File(ctx.filesDir, name), "files/$name", all) }
            all.forEachIndexed { i, (path, f) ->
                if (i % 5 == 0 || i == all.size - 1) progress("Saving files ${i + 1} of ${all.size}…")
                putFile(zip, path, f)
            }
        }
    }

    private fun collect(f: File, path: String, out: MutableList<Pair<String, File>>) {
        if (!f.exists()) return
        if (f.isFile) out.add(path to f)
        else f.listFiles()?.forEach { collect(it, "$path/${it.name}", out) }
    }

    private fun putText(zip: ZipOutputStream, name: String, text: String) {
        zip.putNextEntry(ZipEntry(name)); zip.write(text.toByteArray(Charsets.UTF_8)); zip.closeEntry()
    }

    private fun putFile(zip: ZipOutputStream, name: String, f: File) {
        val e = ZipEntry(name); e.time = f.lastModified()
        zip.putNextEntry(e)
        BufferedInputStream(f.inputStream(), 1 shl 16).use { it.copyTo(zip, 1 shl 16) }
        zip.closeEntry()
    }

    private fun appVersion(ctx: Context): String =
        try { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: "" } catch (_: Exception) { "" }

    /** Every setting with its type, so it comes back exactly. */
    private fun prefsToJson(ctx: Context): JSONObject {
        val o = JSONObject()
        ctx.getSharedPreferences(preferencesName(ctx), Context.MODE_PRIVATE).all.forEach { (k, v) ->
            if (!RestorePolicy.portable(k)) return@forEach
            val e = JSONObject()
            when (v) {
                is String -> e.put("t", "s").put("v", v)
                is Boolean -> e.put("t", "b").put("v", v)
                is Int -> e.put("t", "i").put("v", v)
                is Long -> e.put("t", "l").put("v", v)
                is Float -> e.put("t", "f").put("v", v.toDouble())
                is Set<*> -> e.put("t", "ss").put("v", JSONArray(v.filterIsInstance<String>()))
                else -> return@forEach
            }
            o.put(k, e)
        }
        return o
    }

    // ------------------------------------------------------------------ reading

    /** True when the bytes look like a zip (a full backup) rather than an older JSON backup. */
    fun looksLikeZip(head: ByteArray): Boolean = head.size >= 2 && head[0] == 'P'.code.toByte() && head[1] == 'K'.code.toByte()

    /**
     * Unpacks a full backup into the staging folder and marks it ready. Throws if it is not a
     * LinkBin backup. Returns what the backup says about itself.
     */
    fun stage(
        ctx: Context, input: InputStream, progress: (String) -> Unit = {},
        onProgress: ((RestoreProgress) -> Unit)? = null, totalBytes: Long = 0L
    ): JSONObject {
        val dir = staging(ctx)
        dir.deleteRecursively(); dir.mkdirs()
        val root = dir.canonicalPath + File.separator
        var manifest: JSONObject? = null
        var count = 0
        // Count compressed bytes as the zip reader consumes them, against the
        // known size of the backup file when the caller could provide one.
        val reporter = RestoreProgressReporter(
            RestoreStage.RESTORING, totalBytes, onProgress, "Restoring your backup…"
        )
        val counted = CountingInputStream(BufferedInputStream(input, 1 shl 16), reporter)
        reporter.report(0L, force = true)
        try {
            ZipInputStream(counted).use { zip ->
                var e = zip.nextEntry
                while (e != null) {
                    val path = when (e.name) {
                        "db/$OLD_DB" -> "db/$DB_NAME"
                        "db/$OLD_DB-wal" -> "db/$DB_NAME-wal"
                        else -> e.name
                    }
                    require(path != READY && ".." !in path.split('/') && !path.startsWith("/")) { "Invalid backup path" }
                    if (path.startsWith("files/") && path != "files/") {
                        require(path.removePrefix("files/").substringBefore('/') in KEEP) { "Unexpected backup folder" }
                    }
                    val target = File(dir, path)
                    // never write outside the staging folder
                    if (!target.canonicalPath.startsWith(root)) throw SecurityException("Bad entry in backup")
                    if (e.isDirectory) target.mkdirs() else {
                        target.parentFile?.mkdirs()
                        if (e.name == MANIFEST) {
                            val text = zip.readBytes().toString(Charsets.UTF_8)
                            manifest = JSONObject(text)
                            target.writeText(text)
                        } else target.outputStream().use { zip.copyTo(it, 1 shl 16) }
                        count++
                        if (count % 5 == 0) progress("Unpacking $count…")
                        reporter.report(counted.count, "Restoring ${e.name.substringAfterLast('/')}…")
                    }
                    zip.closeEntry()
                    e = zip.nextEntry
                }
                // Consume the zip central directory too, so the byte count
                // reaches the real size of the backup file.
                val drain = ByteArray(1 shl 13)
                while (counted.read(drain) >= 0) { /* discard */ }
            }
            onProgress?.invoke(
                RestoreProgress(RestoreStage.VERIFYING, -1, counted.count, totalBytes.coerceAtLeast(0L),
                    "Checking the backup…")
            )
            val m = manifest
            if (m == null || m.optString("app") != "LinkBin" || !File(dir, "db/$DB_NAME").exists()) {
                throw IllegalArgumentException("This is not a LinkBin backup")
            }
            val database = File(dir, "db/$DB_NAME")
            android.database.sqlite.SQLiteDatabase.openDatabase(database.path, null,
                android.database.sqlite.SQLiteDatabase.OPEN_READWRITE).use { db ->
                require(db.version in 1..3) { "Unsupported LinkBin database version" }
                db.rawQuery("PRAGMA quick_check", null).use { require(it.moveToFirst() && it.getString(0) == "ok") { "Damaged backup database" } }
                db.rawQuery("SELECT COUNT(*) FROM sqlite_master WHERE type='table' AND name IN ('links','folders')", null)
                    .use { require(it.moveToFirst() && it.getInt(0) == 2) { "Missing LinkBin tables" } }
            }
            File(dir, READY).writeText(m.toString())
            onProgress?.invoke(
                RestoreProgress(RestoreStage.FINISHING, 100, counted.count,
                    totalBytes.coerceAtLeast(counted.count), "Finishing…")
            )
            return m
        } catch (t: Throwable) {
            dir.deleteRecursively()
            throw t
        }
    }

    fun hasPending(ctx: Context): Boolean = File(staging(ctx), READY).exists()

    fun cancelPending(ctx: Context) { staging(ctx).deleteRecursively() }

    /**
     * Called first thing when the app starts, before the database is opened. Moves a staged
     * backup into place. Returns true when a restore was applied.
     */
    fun applyPending(ctx: Context): Boolean {
        val dir = staging(ctx)
        val ready = File(dir, READY)
        if (!ready.exists()) return false
        val old = File(ctx.filesDir, "restore_old")
        val db = ctx.getDatabasePath(databaseName(ctx))
        val parts = listOf("", "-wal", "-shm", "-journal")
        return try {
            val manifest = JSONObject(ready.readText())
            val newDb = File(dir, "db/$DB_NAME")
            if (!newDb.exists()) throw IllegalStateException("The backup has no database")
            // 1. put today's data aside, so it can come back if anything goes wrong
            old.deleteRecursively(); old.mkdirs()
            parts.forEach { sfx -> val f = File(db.path + sfx); if (f.exists()) moveOrCopy(f, File(old, "db$sfx")) }
            KEEP.forEach { name -> val f = File(ctx.filesDir, name); if (f.exists()) moveOrCopy(f, File(old, "files/$name")) }
            try {
                // 2. the backup's database and files
                db.parentFile?.mkdirs()
                moveOrCopy(newDb, db)
                val wal = File(dir, "db/$DB_NAME-wal")
                if (wal.exists()) moveOrCopy(wal, File(db.path + "-wal"))
                KEEP.forEach { moveOrCopy(File(dir, "files/$it"), File(ctx.filesDir, it)) }
                // 3. the backup's settings, all at once
                val e = ctx.getSharedPreferences(preferencesName(ctx), Context.MODE_PRIVATE).edit().clear()
                val pf = File(dir, "prefs.json")
                if (pf.exists()) {
                    val o = JSONObject(pf.readText())
                    o.keys().forEach { k ->
                        if (!RestorePolicy.portable(k)) return@forEach
                        val v = o.optJSONObject(k) ?: return@forEach
                        when (v.optString("t")) {
                            "s" -> e.putString(k, v.optString("v"))
                            "b" -> e.putBoolean(k, v.optBoolean("v"))
                            "i" -> e.putInt(k, v.optInt("v"))
                            "l" -> e.putLong(k, v.optLong("v"))
                            "f" -> e.putFloat(k, v.optDouble("v").toFloat())
                            "ss" -> {
                                val a = v.optJSONArray("v") ?: JSONArray()
                                e.putStringSet(k, (0 until a.length()).map { a.optString(it) }.toSet())
                            }
                        }
                    }
                }
                val current = ctx.getSharedPreferences(preferencesName(ctx), Context.MODE_PRIVATE)
                e.putBoolean("onboarded", true)
                e.putString("c.theme.welcome", current.getString("c.theme.welcome", ""))
                e.putString("c.backup.resume", System.currentTimeMillis().toString())
                for (key in listOf("last_auto_backup", "last_drive_backup")) {
                    e.putLong(key, current.getLong(key, 0L))
                }
                val oldDir = manifest.optString("filesDir")
                if (oldDir.isNotBlank() && oldDir != ctx.filesDir.absolutePath) e.putString("c.restore.oldFilesDir", oldDir)
                e.putString("c.restore.done", manifest.optLong("createdAt").toString())
                if (!e.commit()) throw IllegalStateException("Could not save the settings")
            } catch (t: Throwable) {
                // put today's data back exactly as it was
                parts.forEach { File(db.path + it).delete() }
                KEEP.forEach { File(ctx.filesDir, it).deleteRecursively() }
                parts.forEach { sfx -> val f = File(old, "db$sfx"); if (f.exists()) moveOrCopy(f, File(db.path + sfx)) }
                KEEP.forEach { name -> val f = File(old, "files/$name"); if (f.exists()) moveOrCopy(f, File(ctx.filesDir, name)) }
                throw t
            }
            old.deleteRecursively()
            true
        } catch (t: Throwable) {
            ctx.getSharedPreferences(preferencesName(ctx), Context.MODE_PRIVATE).edit()
                .putString("c.restore.error", t.message ?: t.javaClass.simpleName).commit()
            false
        } finally {
            dir.deleteRecursively()
        }
    }

    /** Moves a file or folder (copies and deletes the original if a move is not possible). */
    private fun moveOrCopy(from: File, to: File) {
        if (!from.exists()) return
        to.parentFile?.mkdirs()
        if (from.renameTo(to)) return
        if (from.isDirectory) {
            to.mkdirs()
            from.listFiles()?.forEach { moveOrCopy(it, File(to, it.name)) }
            from.deleteRecursively()
        } else {
            from.inputStream().use { i -> to.outputStream().use { o -> i.copyTo(o, 1 shl 16) } }
            from.delete()
        }
    }

    /** Readable summary of a backup's own description. */
    fun describe(m: JSONObject): String =
        "${m.optInt("links")} links · ${m.optInt("folders")} folders · ${m.optInt("files")} files · " +
            com.blacklabs.linkbin.ui.common.sizeText(m.optLong("bytes")) + " · " + m.optString("device")
}
