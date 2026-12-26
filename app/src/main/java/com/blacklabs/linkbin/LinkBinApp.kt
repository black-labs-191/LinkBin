package com.blacklabs.linkbin

import android.app.Application
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.blacklabs.linkbin.auth.AuthManager
import com.blacklabs.linkbin.data.AppDb
import com.blacklabs.linkbin.data.IconCatalog
import com.blacklabs.linkbin.data.Prefs
import com.blacklabs.linkbin.data.Repository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

const val CRASH_FILE = "last_crash.txt"

class LinkBinApp : Application(), coil.ImageLoaderFactory {

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var prefs: Prefs
        private set
    lateinit var repo: Repository
        private set
    lateinit var auth: AuthManager
        private set
    lateinit var db: AppDb
        private set

    /** Coil can also show video thumbnails (Media tab, home tiles). */
    override fun newImageLoader(): coil.ImageLoader =
        coil.ImageLoader.Builder(this)
            .components { add(coil.decode.VideoFrameDecoder.Factory()) }
            .crossfade(true)
            .build()

    override fun onCreate() {
        super.onCreate()
        val process = if (android.os.Build.VERSION.SDK_INT >= 28) Application.getProcessName()
            else java.io.File("/proc/self/cmdline").inputStream().use { stream ->
                stream.readBytes().toString(Charsets.UTF_8).substringBefore(0.toChar())
            }
        if (process.endsWith(":restore")) return
        // If LinkBin ever closes by itself, keep the error so it can be shown (and copied) on the next start.
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            try {
                val version = try { packageManager.getPackageInfo(packageName, 0).versionName } catch (_: Throwable) { "?" }
                val text = "LinkBin " + version + " · Android " + android.os.Build.VERSION.RELEASE +
                    " · " + android.os.Build.MANUFACTURER + " " + android.os.Build.MODEL + "\n\n" + android.util.Log.getStackTraceString(error)
                java.io.File(filesDir, CRASH_FILE).writeText(text)
            } catch (_: Throwable) { }
            previous?.uncaughtException(thread, error)
        }
        // A full backup chosen for restore is moved into place before anything opens it.
        val restored = try { com.blacklabs.linkbin.backup.FullBackup.applyPending(this) } catch (_: Throwable) { false }
        prefs = Prefs(this)
        val migration1to2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE folders ADD COLUMN parentId INTEGER")
                db.execSQL("ALTER TABLE folders ADD COLUMN iconKey TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE folders ADD COLUMN color INTEGER NOT NULL DEFAULT 0")
            }
        }
        val migration2to3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS files (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, path TEXT NOT NULL, mime TEXT NOT NULL, size INTEGER NOT NULL, kind TEXT NOT NULL, folderId INTEGER, createdAt INTEGER NOT NULL)")
            }
        }
        db = Room.databaseBuilder(this, AppDb::class.java, com.blacklabs.linkbin.backup.FullBackup.databaseName(this))
            .addMigrations(migration1to2, migration2to3)
            .build()
        repo = Repository(db, prefs, appScope)
        // files restored from another phone keep working: point them at this phone's folder
        val oldDir = prefs.custom("restore.oldFilesDir", "")
        if (oldDir.isNotBlank()) appScope.launch {
            try { repo.fixFilePaths(oldDir, filesDir.absolutePath) } catch (_: Exception) { }
            prefs.saveCustom("restore.oldFilesDir", "")
        }
        if (restored) {
            try {
                com.blacklabs.linkbin.ui.settings.AppIcons.apply(this, prefs.custom("app.icon.shape", "soft"), prefs.custom("app.icon.color", "cream"))
            } catch (_: Throwable) { }
        }
        com.blacklabs.linkbin.backup.BackupWorker.schedule(this)
        com.blacklabs.linkbin.chat.ChatWorker.schedule(this)
        try { com.blacklabs.linkbin.wallpapers.WallpaperWorker.schedule(this) } catch (_: Throwable) { }
        auth = AuthManager(this)
        appScope.launch { IconCatalog.load(this@LinkBinApp) }
        if (prefs.autoFetch) appScope.launch { repo.fetchPending(30) }
        if (prefs.quickNotification) QuickSaveNotification.show(this)
    }
}
