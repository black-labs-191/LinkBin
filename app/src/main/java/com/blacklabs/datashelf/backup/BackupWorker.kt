package com.blacklabs.datashelf.backup

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.blacklabs.datashelf.DataShelfApp
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import com.google.android.gms.tasks.Tasks
import java.util.concurrent.TimeUnit

/**
 * Runs the automatic backups in the background (also when LinkBin is closed):
 * to the phone and to Google Drive, each on its own schedule from Settings.
 */
class BackupWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as DataShelfApp
        if (FullBackup.hasPending(app)) return Result.success()
        val prefs = app.prefs
        val now = System.currentTimeMillis()

        // on this phone
        val localHours = prefs.custom("backup.localEvery", if (prefs.autoBackup) "24" else "0").toLongOrNull() ?: 24L
        if (localHours > 0 && now - prefs.lastAutoBackup >= localHours * 3_600_000L - 60_000L) {
            try {
                BackupManager.createLocalFull(app, app.repo, prefs.custom("backup.keepLocal", "5").toIntOrNull() ?: 5)
                prefs.saveLastAutoBackup(System.currentTimeMillis())
                com.blacklabs.datashelf.notify.Inbox.add(app, "backup", "Automatic backup done", "Saved on this phone", "page:BACKUP")
            } catch (_: Exception) { }
        }

        // Google Drive
        val driveHours = prefs.custom("backup.driveEvery", "0").toLongOrNull() ?: 0L
        if (driveHours > 0 && app.auth.account != null && now - prefs.lastDriveBackup >= driveHours * 3_600_000L - 60_000L) {
            val wifiOnly = prefs.custom("backup.driveWifiOnly", "1") == "1"
            if (networkOk(app, wifiOnly)) {
                val token = silentDriveToken(app)
                if (token == null) {
                    prefs.saveCustom("backup.driveNote", "Open Backup and tap Back up to Drive once to allow automatic Drive backups.")
                } else {
                    try {
                        BackupManager.driveUploadFull(app, app.repo, token, prefs.custom("backup.keepDrive", "5").toIntOrNull() ?: 5)
                        prefs.saveLastDriveBackup(System.currentTimeMillis())
                        prefs.saveCustom("backup.driveNote", "")
                        com.blacklabs.datashelf.notify.Inbox.add(app, "backup", "Backed up to Google Drive", "Automatic backup finished", "page:BACKUP")
                    } catch (e: Exception) {
                        prefs.saveCustom("backup.driveNote", e.message ?: "Automatic Drive backup failed")
                    }
                }
            }
        }
        return Result.success()
    }

    companion object {
        private const val PERIODIC = "linkbin-auto-backup"
        private const val NOW = "linkbin-backup-check"

        /** Starts the hourly check (safe to call on every app start). */
        fun schedule(ctx: Context) {
            try {
                val wm = WorkManager.getInstance(ctx)
                val req = PeriodicWorkRequestBuilder<BackupWorker>(1, TimeUnit.HOURS)
                    .setConstraints(Constraints.Builder().setRequiresBatteryNotLow(true).build())
                    .build()
                wm.enqueueUniquePeriodicWork(PERIODIC, ExistingPeriodicWorkPolicy.KEEP, req)
                wm.enqueueUniqueWork(NOW, ExistingWorkPolicy.KEEP, OneTimeWorkRequestBuilder<BackupWorker>().build())
            } catch (_: Exception) { }
        }

        fun networkOk(ctx: Context, wifiOnly: Boolean): Boolean {
            val cm = ctx.getSystemService(ConnectivityManager::class.java) ?: return false
            val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
            if (!caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) return false
            return !wifiOnly || caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) || caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
        }

        /** A Drive token without showing anything; null if the user must allow access first. */
        fun silentDriveToken(ctx: Context): String? = try {
            val req = AuthorizationRequest.builder().setRequestedScopes(listOf(Scope(BackupManager.DRIVE_SCOPE))).build()
            val res = Tasks.await(Identity.getAuthorizationClient(ctx).authorize(req), 30, TimeUnit.SECONDS)
            if (res.hasResolution()) null else res.accessToken
        } catch (_: Exception) { null }
    }
}
