package com.blacklabs.datashelf.apps

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.provider.Settings
import android.util.LruCache
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.io.InputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** One installed app, everything the Apps screen shows about it. */
data class AppInfo(
    val pkg: String,
    val label: String,
    val versionName: String,
    val versionCode: Long,
    val system: Boolean,
    val apkPath: String,
    val splitPaths: List<String>,
    val size: Long,
    val firstInstall: Long,
    val lastUpdate: Long,
    val minSdk: Int,
    val targetSdk: Int,
    val enabled: Boolean
) {
    val hasSplits get() = splitPaths.isNotEmpty()
}

const val APK_MIME = "application/vnd.android.package-archive"

fun sdkName(api: Int): String = when (api) {
    21 -> "Android 5.0 (Lollipop, API 21)"; 22 -> "Android 5.1 (Lollipop, API 22)"; 23 -> "Android 6.0 (Marshmallow, API 23)"
    24 -> "Android 7.0 (Nougat, API 24)"; 25 -> "Android 7.1 (Nougat, API 25)"; 26 -> "Android 8.0 (Oreo, API 26)"
    27 -> "Android 8.1 (Oreo, API 27)"; 28 -> "Android 9 (Pie, API 28)"; 29 -> "Android 10 (Q, API 29)"
    30 -> "Android 11 (R, API 30)"; 31 -> "Android 12 (S, API 31)"; 32 -> "Android 12L (API 32)"
    33 -> "Android 13 (Tiramisu, API 33)"; 34 -> "Android 14 (U, API 34)"; 35 -> "Android 15.0 (V, API 35)"
    36 -> "Android 16 (Baklava, API 36)"
    else -> if (api <= 0) "Unknown" else "API $api"
}

object AppScanner {
    @Suppress("DEPRECATION")
    private fun packages(pm: PackageManager): List<PackageInfo> =
        if (Build.VERSION.SDK_INT >= 33) pm.getInstalledPackages(PackageManager.PackageInfoFlags.of(0L))
        else pm.getInstalledPackages(0)

    suspend fun list(ctx: Context): List<AppInfo> = withContext(Dispatchers.IO) {
        val pm = ctx.packageManager
        val out = ArrayList<AppInfo>()
        for (pi in packages(pm)) {
            val ai: ApplicationInfo = pi.applicationInfo ?: continue
            val src = ai.sourceDir ?: continue
            val splits = ai.splitSourceDirs?.toList() ?: emptyList()
            val size = (listOf(src) + splits).sumOf { p -> try { File(p).length() } catch (_: Exception) { 0L } }
            @Suppress("DEPRECATION")
            val code = if (Build.VERSION.SDK_INT >= 28) pi.longVersionCode else pi.versionCode.toLong()
            out.add(
                AppInfo(
                    pkg = pi.packageName,
                    label = try { ai.loadLabel(pm).toString() } catch (_: Exception) { pi.packageName },
                    versionName = pi.versionName ?: "",
                    versionCode = code,
                    system = (ai.flags and ApplicationInfo.FLAG_SYSTEM) != 0,
                    apkPath = src,
                    splitPaths = splits,
                    size = size,
                    firstInstall = pi.firstInstallTime,
                    lastUpdate = pi.lastUpdateTime,
                    minSdk = if (Build.VERSION.SDK_INT >= 24) ai.minSdkVersion else 0,
                    targetSdk = ai.targetSdkVersion,
                    enabled = ai.enabled
                )
            )
        }
        out
    }

    /** Reads name, version and SDK levels out of an APK file that is not installed. */
    fun archiveInfo(ctx: Context, apk: File): AppInfo? {
        return try {
            val pm = ctx.packageManager
            @Suppress("DEPRECATION")
            val pi = (if (Build.VERSION.SDK_INT >= 33) pm.getPackageArchiveInfo(apk.path, PackageManager.PackageInfoFlags.of(0L))
            else pm.getPackageArchiveInfo(apk.path, 0)) ?: return null
            val ai = pi.applicationInfo ?: return null
            ai.sourceDir = apk.path
            ai.publicSourceDir = apk.path
            @Suppress("DEPRECATION")
            val code = if (Build.VERSION.SDK_INT >= 28) pi.longVersionCode else pi.versionCode.toLong()
            AppInfo(
                pi.packageName, ai.loadLabel(pm).toString(), pi.versionName ?: "", code, false, apk.path, emptyList(), apk.length(),
                0L, apk.lastModified(), if (Build.VERSION.SDK_INT >= 24) ai.minSdkVersion else 0, ai.targetSdkVersion, true
            )
        } catch (e: Exception) { null }
    }

    fun isInstalled(ctx: Context, pkg: String): Long? = try {
        @Suppress("DEPRECATION")
        val pi = if (Build.VERSION.SDK_INT >= 33) ctx.packageManager.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0L)) else ctx.packageManager.getPackageInfo(pkg, 0)
        @Suppress("DEPRECATION")
        if (Build.VERSION.SDK_INT >= 28) pi.longVersionCode else pi.versionCode.toLong()
    } catch (e: Exception) { null }
}

/** Small cache of app icons as Compose bitmaps. */
object AppIcons {
    private val cache = LruCache<String, ImageBitmap>(400)

    fun cached(key: String): ImageBitmap? = cache.get(key)

    suspend fun load(ctx: Context, pkg: String, apkPath: String? = null): ImageBitmap? = withContext(Dispatchers.IO) {
        val key = apkPath ?: pkg
        cache.get(key)?.let { return@withContext it }
        try {
            val pm = ctx.packageManager
            val d = if (apkPath != null) {
                @Suppress("DEPRECATION")
                val pi = pm.getPackageArchiveInfo(apkPath, 0) ?: return@withContext null
                val ai = pi.applicationInfo ?: return@withContext null
                ai.sourceDir = apkPath; ai.publicSourceDir = apkPath
                ai.loadIcon(pm)
            } else pm.getApplicationIcon(pkg)
            val size = 144
            val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val c = Canvas(bmp)
            d.setBounds(0, 0, size, size)
            d.draw(c)
            val img = bmp.asImageBitmap()
            cache.put(key, img)
            img
        } catch (e: Exception) { null }
    }
}

object AppActions {
    fun launch(ctx: Context, pkg: String): Boolean {
        val i = ctx.packageManager.getLaunchIntentForPackage(pkg) ?: return false
        ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return true
    }

    fun uninstall(ctx: Context, pkg: String) {
        @Suppress("DEPRECATION")
        val i = Intent(Intent.ACTION_UNINSTALL_PACKAGE, Uri.parse("package:$pkg")).putExtra(Intent.EXTRA_RETURN_RESULT, false)
        ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun appInfo(ctx: Context, pkg: String) {
        ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$pkg")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun playStore(ctx: Context, pkg: String) {
        try {
            ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$pkg")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) {
            ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$pkg")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    fun shareFile(ctx: Context, f: File, mime: String) {
        val uri = androidx.core.content.FileProvider.getUriForFile(ctx, ctx.packageName + ".fileprovider", f)
        val send = Intent(Intent.ACTION_SEND).setType(mime).putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        ctx.startActivity(Intent.createChooser(send, "Share ${f.name}").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

/** Extracting installed apps to APK (or .apks for split apps). */
object ApkBackup {
    fun fileName(app: AppInfo): String {
        val base = (app.label + "_" + app.versionName).replace(Regex("[^A-Za-z0-9._ -]"), "_").replace(' ', '_').take(80)
        return base + if (app.hasSplits) ".apks" else ".apk"
    }

    fun mimeFor(name: String) = if (name.endsWith(".apk", true)) APK_MIME else "application/octet-stream"

    /** Writes the backup into the app cache and returns it. */
    suspend fun extract(ctx: Context, app: AppInfo): File = withContext(Dispatchers.IO) {
        val dir = File(ctx.cacheDir, "apk_out").apply { mkdirs() }
        val out = File(dir, fileName(app))
        if (!app.hasSplits) {
            File(app.apkPath).inputStream().use { i -> out.outputStream().use { o -> i.copyTo(o) } }
        } else {
            ZipOutputStream(out.outputStream().buffered()).use { zip ->
                (listOf(app.apkPath) + app.splitPaths).forEachIndexed { idx, p ->
                    val name = if (idx == 0) "base.apk" else File(p).name
                    zip.putNextEntry(ZipEntry(name))
                    File(p).inputStream().use { it.copyTo(zip) }
                    zip.closeEntry()
                }
            }
        }
        out
    }

    /** Copies a file into Download/LinkBin/<sub>, where it stays even if LinkBin is removed. */
    fun saveToDownloads(ctx: Context, src: File, name: String, mime: String, sub: String = "APK Backups"): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= 29) {
                val cr = ctx.contentResolver
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                    put(MediaStore.MediaColumns.MIME_TYPE, mime)
                    put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/LinkBin/" + sub)
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
                val uri = cr.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return false
                cr.openOutputStream(uri)?.use { o -> src.inputStream().use { it.copyTo(o) } } ?: return false
                values.clear()
                values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                cr.update(uri, values, null, null)
                true
            } else {
                @Suppress("DEPRECATION")
                val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "LinkBin/$sub").apply { mkdirs() }
                src.copyTo(File(dir, name), overwrite = true)
                true
            }
        } catch (e: Exception) { false }
    }
}

enum class QState { WAITING, WRITING, CONFIRM, DONE, FAILED }

/** One APK (or bundle) waiting to be installed. */
class QItem(val id: Int, val name: String, val uri: Uri?, val file: File?, val parts: List<QItem> = emptyList()) {
    var state by mutableStateOf(QState.WAITING)
    var message by mutableStateOf("")
    var confirmation by mutableStateOf<Intent?>(null)
    internal var result: CompletableDeferred<Boolean>? = null
}

/**
 * Installs APK, APKS, XAPK and APKM files through Android's PackageInstaller, one after another.
 * Android asks you to confirm each install (only root or Shizuku could skip that); "Install all"
 * lines the confirmations up so you just tap Install on each. Updates of apps LinkBin installed
 * itself go through without asking on Android 12 and newer.
 */
object InstallQueue {
    const val ACTION = "app.blacklabs.linkbin.INSTALL_STATUS"
    val items = mutableStateListOf<QItem>()
    var visible by mutableStateOf(false)
    var running by mutableStateOf(false)
        private set
    private var nextId = 1

    fun canInstall(ctx: Context) = Build.VERSION.SDK_INT < 26 || ctx.packageManager.canRequestPackageInstalls()

    fun askPermission(ctx: Context) {
        if (Build.VERSION.SDK_INT >= 26) {
            ctx.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + ctx.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    fun addUris(ctx: Context, uris: List<Uri>) {
        val picked = uris.map { u ->
            var name = u.lastPathSegment ?: "app.apk"
            try {
                ctx.contentResolver.query(u, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                    if (c.moveToFirst()) c.getString(0)?.let { name = it }
                }
            } catch (_: Exception) { }
            QItem(nextId++, name, u, null)
        }
        enqueue(picked)
    }

    fun addFiles(files: List<Pair<File, String>>) {
        enqueue(files.map { (f, name) -> QItem(nextId++, name, null, f) })
    }

    private fun enqueue(picked: List<QItem>) {
        val base = picked.singleOrNull { it.name.equals("base.apk", true) }
        if (base != null && picked.size > 1 && picked.all {
            it === base || (it.name.endsWith(".apk", true) && (it.name.startsWith("split") || it.name.startsWith("config.")))
        }) items.add(group(picked)) else items.addAll(picked)
        if (picked.isNotEmpty()) visible = true
    }

    private fun group(parts: List<QItem>) = QItem(nextId++, "Split app · ${parts.size} APKs", null, null, parts)

    fun combine(parts: List<QItem>) {
        if (running || parts.size < 2) return
        items.removeAll(parts.toSet())
        items.add(group(parts))
    }

    fun separate(item: QItem) {
        if (!running && items.remove(item)) items.addAll(item.parts)
    }

    fun clearFinished() { items.removeAll { it.state == QState.DONE } }

    /** Installs every waiting item, one confirmation after the other. */
    suspend fun installAll(ctx: Context) {
        if (running) return
        running = true
        try {
            for (it in items.toList()) {
                if (it.state == QState.WAITING || it.state == QState.FAILED) performInstall(ctx, it)
            }
        } finally { running = false }
    }

    suspend fun installOne(ctx: Context, item: QItem): Boolean {
        if (running) return false
        running = true
        return try { performInstall(ctx, item) } finally { running = false }
    }

    private suspend fun performInstall(ctx: Context, item: QItem): Boolean {
        item.confirmation = null
        item.state = QState.WRITING
        item.message = "Preparing…"
        val done = CompletableDeferred<Boolean>()
        item.result = done
        val ok = withContext(Dispatchers.IO) {
            try {
                writeSession(ctx, item)
                true
            } catch (e: Exception) {
                item.state = QState.FAILED
                item.message = e.message ?: "Could not read this file"
                false
            }
        }
        if (!ok) return false
        if (done.isCompleted) return done.await()
        item.state = QState.CONFIRM
        item.message = "Waiting for you to tap Install…"
        // generous wait: the person has to look at the system dialog
        return withTimeoutOrNull(10 * 60_000L) { done.await() } ?: run {
            if (item.state != QState.DONE) { item.state = QState.FAILED; item.message = "No answer from the installer" }
            false
        }
    }

    private fun open(ctx: Context, item: QItem): InputStream =
        item.file?.inputStream() ?: ctx.contentResolver.openInputStream(item.uri!!) ?: throw IllegalStateException("Cannot open the file")

    private fun isBundle(name: String) = name.endsWith(".apks", true) || name.endsWith(".xapk", true) || name.endsWith(".apkm", true) || name.endsWith(".zip", true)

    private fun writeSession(ctx: Context, item: QItem) {
        val installer = ctx.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
        if (Build.VERSION.SDK_INT >= 31) params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        val sid = installer.createSession(params)
        val session = installer.openSession(sid)
        try {
            val supported = Build.SUPPORTED_ABIS.toList()
            val density = ctx.resources.displayMetrics.densityDpi
            var index = 0
            fun write(input: InputStream, size: Long = -1) {
                input.use { source ->
                    session.openWrite("part${index++}.apk", 0, size).use { output ->
                        source.copyTo(output)
                        session.fsync(output)
                    }
                }
            }
            when {
                item.parts.isNotEmpty() -> {
                    val selected = selectParts(item.parts.map { it.name }, supported, density)
                    selected.forEach { name -> write(open(ctx, item.parts.single { it.name == name })) }
                }
                isBundle(item.name) -> {
                    val tmp = if (item.file == null) File.createTempFile("bundle", ".zip", ctx.cacheDir) else null
                    try {
                        if (tmp != null) open(ctx, item).use { input -> tmp.outputStream().use { input.copyTo(it) } }
                        ZipFile(tmp ?: requireNotNull(item.file)).use { zip ->
                            val names = zip.entries().asSequence().filterNot { it.isDirectory }.map { it.name }.toList()
                            val selected = selectParts(names, supported, density)
                            for (name in selected) {
                                val entry = zip.getEntry(name)
                                write(zip.getInputStream(entry), entry.size)
                            }
                        }
                    } finally { tmp?.delete() }
                }
                else -> write(open(ctx, item))
            }
            val intent = Intent(ctx, InstallReceiver::class.java).setAction(ACTION).putExtra("qid", item.id).setPackage(ctx.packageName)
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
            val pending = PendingIntent.getBroadcast(ctx, sid, intent, flags)
            session.commit(pending.intentSender)
        } catch (e: Exception) {
            session.abandon()
            throw e
        } finally {
            session.close()
        }
    }

    internal fun onStatus(ctx: Context, id: Int, status: Int, msg: String?, confirm: Intent?) {
        val item = items.firstOrNull { it.id == id } ?: return
        item.confirmation = null
        when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                item.state = QState.CONFIRM
                item.message = "Tap Install in the system window"
                item.confirmation = confirm
                if (confirm == null) {
                    item.state = QState.FAILED
                    item.message = "Android did not provide a confirmation window"
                    item.result?.complete(false)
                } else {
                    try { ctx.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) { }
                }
            }
            PackageInstaller.STATUS_SUCCESS -> {
                item.state = QState.DONE; item.message = "Installed"; item.result?.complete(true)
            }
            else -> {
                item.state = QState.FAILED
                item.message = when (status) {
                    PackageInstaller.STATUS_FAILURE_ABORTED -> "Cancelled"
                    PackageInstaller.STATUS_FAILURE_BLOCKED -> "Blocked by the phone"
                    PackageInstaller.STATUS_FAILURE_CONFLICT -> "Conflicts with an installed app (different signature?)"
                    PackageInstaller.STATUS_FAILURE_INCOMPATIBLE -> "Not compatible with this phone"
                    PackageInstaller.STATUS_FAILURE_INVALID -> msg?.take(180) ?: "Check that the base APK and all required splits match"
                    PackageInstaller.STATUS_FAILURE_STORAGE -> "Not enough storage"
                    else -> msg ?: "Install failed"
                }
                item.result?.complete(false)
            }
        }
    }
}

class InstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getIntExtra("qid", -1)
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        val msg = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
        @Suppress("DEPRECATION")
        val confirm: Intent? = if (Build.VERSION.SDK_INT >= 33) intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
        else intent.getParcelableExtra(Intent.EXTRA_INTENT)
        InstallQueue.onStatus(context.applicationContext, id, status, msg, confirm)
    }
}

/** Lists the .apk files inside a bundle without installing (for the info card). */
fun bundleParts(file: File): List<String> = try {
    ZipInputStream(file.inputStream().buffered()).use { z ->
        val out = ArrayList<String>()
        var e = z.nextEntry
        while (e != null) { if (e.name.endsWith(".apk", true)) out.add(File(e.name).name); e = z.nextEntry }
        out
    }
} catch (e: Exception) { emptyList() }
