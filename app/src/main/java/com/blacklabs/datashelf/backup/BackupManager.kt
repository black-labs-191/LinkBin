package com.blacklabs.datashelf.backup

import android.content.Context
import com.blacklabs.datashelf.data.ImportExport
import com.blacklabs.datashelf.data.ImportResult
import com.blacklabs.datashelf.data.Repository
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** A backup kept on this phone. [full] = everything (zip); otherwise an older links-only JSON. */
data class LocalBackup(val file: File, val time: Long, val size: Long, val full: Boolean = file.extension == "zip")

/** A backup kept in Google Drive's hidden LinkBin folder. */
data class DriveBackup(val id: String, val name: String, val modified: String, val size: Long) {
    val full: Boolean get() = name.endsWith(".zip")
}

/** Kept for older callers. */
data class DriveInfo(val id: String, val modified: String)

object BackupManager {

    private const val LEGACY_DRIVE_NAME = "datashelf-backup.json"
    private const val PREFIX = "LinkBin-backup-"
    const val DRIVE_SCOPE = "https://www.googleapis.com/auth/drive.appdata"

    private fun dir(ctx: Context): File =
        File(ctx.getExternalFilesDir(null) ?: ctx.filesDir, "backups").apply { mkdirs() }

    fun newName(): String = PREFIX + SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.US).format(Date()) + ".zip"

    suspend fun counts(ctx: Context, repo: Repository): FullBackup.Info = FullBackup.Info(
        createdAt = System.currentTimeMillis(),
        links = repo.allLinks().size,
        folders = repo.allFolders().size,
        files = repo.allFiles().size,
        bytes = FullBackup.estimateBytes(ctx),
        device = android.os.Build.MODEL
    )

    // ---------- on this phone ----------

    /** Makes a full backup on the phone and keeps only the newest [keep]. */
    suspend fun createLocalFull(ctx: Context, repo: Repository, keep: Int, progress: (String) -> Unit = {}): File {
        val info = counts(ctx, repo)
        val d = dir(ctx)
        val tmp = File(d, "making.tmp")
        tmp.outputStream().use { FullBackup.write(ctx, it, info, progress) }
        val f = File(d, newName())
        if (!tmp.renameTo(f)) { tmp.copyTo(f, overwrite = true); tmp.delete() }
        prune(ctx, keep)
        return f
    }

    fun prune(ctx: Context, keep: Int) {
        val all = listLocal(ctx)
        all.filter { it.full }.drop(keep.coerceAtLeast(1)).forEach { it.file.delete() }
        all.filter { !it.full }.drop(keep.coerceAtLeast(1)).forEach { it.file.delete() }
    }

    fun listLocal(ctx: Context): List<LocalBackup> =
        dir(ctx).listFiles()?.filter { it.extension == "json" || it.extension == "zip" }
            ?.sortedByDescending { it.lastModified() }
            ?.map { LocalBackup(it, it.lastModified(), it.length()) } ?: emptyList()

    /** Older links-only JSON backup. */
    suspend fun restoreLocal(repo: Repository, file: File, replace: Boolean): ImportResult {
        val text = file.readText(Charsets.UTF_8)
        return if (replace) ImportExport.restoreAll(repo, text) else ImportExport.import(repo, text)
    }

    /** Kept for older callers: makes a full backup with the default count. */
    suspend fun createLocal(ctx: Context, repo: Repository): File = createLocalFull(ctx, repo, 5)

    // ---------- Google Drive (hidden app folder in the user's own Drive) ----------

    private fun open(url: String, token: String, method: String): HttpURLConnection {
        val c = URL(url).openConnection() as HttpURLConnection
        c.requestMethod = method
        c.connectTimeout = 30000
        c.readTimeout = 120000
        c.setRequestProperty("Authorization", "Bearer $token")
        return c
    }

    private fun readBody(c: HttpURLConnection): String {
        val code = c.responseCode
        val stream = if (code in 200..299) c.inputStream else c.errorStream
        val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
        if (code !in 200..299) throw Exception(driveError(code, text))
        return text
    }

    private fun driveError(code: Int, text: String): String = when (code) {
        401 -> "Google Drive sign-in expired. Try again."
        403 -> if (text.contains("storageQuota", true) || text.contains("quota", true)) "Your Google Drive is full" else "Google Drive refused access (check the Drive API is turned on). ${text.take(120)}"
        else -> "Google Drive error $code. ${text.take(140)}"
    }

    /** All LinkBin backups in Drive, newest first. */
    fun driveList(token: String): List<DriveBackup> {
        val q = URLEncoder.encode("name contains '$PREFIX' or name = '$LEGACY_DRIVE_NAME'", "UTF-8")
        val c = open(
            "https://www.googleapis.com/drive/v3/files?spaces=appDataFolder&q=$q&orderBy=modifiedTime%20desc&pageSize=100&fields=files(id,name,modifiedTime,size)",
            token, "GET"
        )
        val arr = JSONObject(readBody(c)).optJSONArray("files") ?: return emptyList()
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            DriveBackup(o.getString("id"), o.optString("name"), o.optString("modifiedTime"), o.optString("size").toLongOrNull() ?: 0L)
        }
    }

    fun driveDelete(token: String, id: String) {
        val c = open("https://www.googleapis.com/drive/v3/files/$id", token, "DELETE")
        val code = c.responseCode
        if (code !in 200..299 && code != 404) throw Exception(driveError(code, c.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()))
    }

    /** Makes a full backup, uploads it to Drive and keeps only the newest [keep] there. */
    suspend fun driveUploadFull(ctx: Context, repo: Repository, token: String, keep: Int, progress: (String) -> Unit = {}) {
        val info = counts(ctx, repo)
        val tmp = File(ctx.cacheDir, "drive-upload.zip")
        try {
            tmp.outputStream().use { FullBackup.write(ctx, it, info, progress) }
            val size = tmp.length()
            // 1. start a resumable upload
            val meta = JSONObject().put("name", newName()).put("parents", org.json.JSONArray().put("appDataFolder")).put("mimeType", "application/zip")
            val start = open("https://www.googleapis.com/upload/drive/v3/files?uploadType=resumable", token, "POST")
            start.doOutput = true
            start.setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            start.setRequestProperty("X-Upload-Content-Type", "application/zip")
            start.setRequestProperty("X-Upload-Content-Length", size.toString())
            start.outputStream.use { it.write(meta.toString().toByteArray(Charsets.UTF_8)) }
            val code = start.responseCode
            if (code !in 200..299) throw Exception(driveError(code, start.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()))
            val session = start.getHeaderField("Location") ?: throw Exception("Google Drive did not start the upload")
            // 2. send the file
            val put = open(session, token, "PUT")
            put.doOutput = true
            put.setFixedLengthStreamingMode(size)
            put.setRequestProperty("Content-Type", "application/zip")
            put.outputStream.use { out ->
                tmp.inputStream().use { inp ->
                    val buf = ByteArray(1 shl 16)
                    var sent = 0L
                    var last = -1
                    while (true) {
                        val n = inp.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        sent += n
                        val pct = if (size > 0) (sent * 100 / size).toInt() else 100
                        if (pct != last && pct % 2 == 0) { last = pct; progress("Uploading to Google Drive $pct%…") }
                    }
                }
            }
            readBody(put)
            // 3. keep only the newest backups
            driveList(token).filter { it.full }.drop(keep.coerceAtLeast(1)).forEach { runCatching { driveDelete(token, it.id) } }
        } finally {
            tmp.delete()
        }
    }

    /** Opens a Drive backup for reading (download stream). */
    fun driveOpen(token: String, id: String): InputStream {
        val c = open("https://www.googleapis.com/drive/v3/files/$id?alt=media", token, "GET")
        val code = c.responseCode
        if (code !in 200..299) throw Exception(driveError(code, c.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()))
        return c.inputStream
    }

    /** Older links-only Drive backup. */
    suspend fun driveRestoreLegacy(repo: Repository, token: String, id: String, replace: Boolean): ImportResult {
        val text = driveOpen(token, id).bufferedReader(Charsets.UTF_8).use { it.readText() }
        return if (replace) ImportExport.restoreAll(repo, text) else ImportExport.import(repo, text)
    }

    // ---------- automatic schedule ----------

    /** Choices for how often automatic backups run, in hours (0 = off). */
    val Schedules = listOf("0" to "Off", "6" to "Every 6 hours", "12" to "Every 12 hours", "24" to "Every day", "72" to "Every 3 days", "168" to "Every week", "720" to "Every month")

    fun everyLabel(hours: String): String = Schedules.firstOrNull { it.first == hours }?.second ?: "Every day"
}
