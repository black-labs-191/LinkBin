package com.blacklabs.linkbin.wallpapers

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit

/**
 * Auto-change: periodically picks the next wallpaper from the configured
 * source (a category/search feed, favourites, downloads, or generated art)
 * and sets it as the home and/or lock wallpaper — also when LinkBin is
 * closed, via WorkManager.
 *
 * Honest limits: Android periodic work runs at most every 15 minutes and
 * inexactly (battery saver / doze can delay it), so intervals below 15
 * minutes are raised to 15 and the "next change" time is an estimate.
 * Online sources need internet at change time; generated, favourites with
 * a local copy and downloads work offline. If a pick cannot be downloaded,
 * generated art is used instead so the wallpaper still changes.
 */
class WallpaperWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {

    override suspend fun doWork(): Result {
        val prefs = WallpaperPrefs(applicationContext)
        if (!prefs.autoEnabled) return Result.success()
        return try {
            changeOnce(applicationContext, prefs)
            Result.success()
        } catch (e: Exception) {
            prefs.autoLastError = e.message ?: "Auto change failed"
            // A couple of retries for a flaky connection, then wait for the
            // next scheduled run instead of spinning.
            if (runAttemptCount < 2) Result.retry() else Result.success()
        }
    }

    companion object {
        private const val PERIODIC = "linkbin-wallpaper-auto"
        private const val ONE_TIME = "linkbin-wallpaper-now"

        /** Picks, renders and applies one wallpaper; records status in prefs. */
        suspend fun changeOnce(ctx: Context, prefs: WallpaperPrefs): WallpaperItem {
            var item = WallpaperEngine.pickAutoItem(ctx, prefs)
            var bitmap = WallpaperEngine.loadBitmap(ctx, item)
            if (bitmap == null) {
                // Offline or the source failed: generated art always works.
                item = WallpaperEngine.randomGenerated()
                bitmap = WallpaperEngine.loadBitmap(ctx, item)
                    ?: throw IllegalStateException("Could not render a wallpaper")
            }
            val (w, h) = WallpaperEngine.desiredSize(ctx)
            val rendered = WallpaperEngine.renderAdjusted(
                bitmap, w, h, blur = prefs.autoBlur, dim = prefs.autoDim
            )
            val applied = WallpaperEngine.applyWallpaper(ctx, rendered, prefs.autoTarget)
            if (rendered !== bitmap) rendered.recycle()
            bitmap.recycle()
            applied.getOrThrow()
            prefs.autoLastChanged = System.currentTimeMillis()
            prefs.autoLastTitle = item.title + " · " + item.source
            prefs.autoLastId = item.id
            prefs.autoLastError = ""
            prefs.recordApplied(item)
            return item
        }

        /**
         * (Re)arms the periodic schedule from the current prefs, or cancels
         * it when auto-change is off. Safe to call after every settings
         * change and on app start.
         */
        fun schedule(ctx: Context) {
            try {
                val prefs = WallpaperPrefs(ctx)
                val wm = WorkManager.getInstance(ctx)
                if (!prefs.autoEnabled) {
                    wm.cancelUniqueWork(PERIODIC)
                    return
                }
                val needsNetwork = prefs.autoSource == "category" ||
                    (prefs.autoSource == "favorites" && prefs.favorites().any { it.localPath == null && it.generatedSeed == null })
                val constraints = Constraints.Builder()
                    .setRequiredNetworkType(
                        when {
                            prefs.autoWifiOnly && needsNetwork -> NetworkType.UNMETERED
                            needsNetwork -> NetworkType.CONNECTED
                            else -> NetworkType.NOT_REQUIRED
                        }
                    )
                    .setRequiresCharging(prefs.autoChargingOnly)
                    .build()
                val request = PeriodicWorkRequestBuilder<WallpaperWorker>(
                    prefs.autoIntervalMinutes.toLong(), TimeUnit.MINUTES
                )
                    .setInitialDelay(prefs.autoIntervalMinutes.toLong(), TimeUnit.MINUTES)
                    .setConstraints(constraints)
                    .build()
                wm.enqueueUniquePeriodicWork(PERIODIC, ExistingPeriodicWorkPolicy.UPDATE, request)
                prefs.autoArmedAt = System.currentTimeMillis()
            } catch (_: Exception) {
                // WorkManager unavailable (rare): manual apply still works.
            }
        }

        fun cancel(ctx: Context) {
            try {
                WorkManager.getInstance(ctx).cancelUniqueWork(PERIODIC)
            } catch (_: Exception) {
            }
        }

        /** "Change now": one immediate run through the same path. */
        fun changeNow(ctx: Context) {
            try {
                val request = OneTimeWorkRequestBuilder<WallpaperWorker>().build()
                WorkManager.getInstance(ctx)
                    .enqueueUniqueWork(ONE_TIME, ExistingWorkPolicy.REPLACE, request)
            } catch (_: Exception) {
            }
        }
    }
}
