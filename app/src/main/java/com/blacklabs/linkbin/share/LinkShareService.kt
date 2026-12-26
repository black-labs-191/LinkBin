package com.blacklabs.linkbin.share

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.blacklabs.linkbin.R

/**
 * Foreground service that keeps LinkShare transfers alive with a progress
 * notification when the user leaves the screen.
 *
 * Integration: the coordinator declares this service in the manifest
 * (android:foregroundServiceType="dataSync") plus FOREGROUND_SERVICE and
 * FOREGROUND_SERVICE_DATA_SYNC permissions. Until then, [LinkShareServiceControl]
 * detects the missing declaration and quietly does nothing — transfers still
 * work while LinkBin is open, and the UI says so honestly.
 */
class LinkShareService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val title = intent?.getStringExtra(EXTRA_TITLE) ?: "LinkShare"
        val text = intent?.getStringExtra(EXTRA_TEXT) ?: "Transferring…"
        val progress = intent?.getIntExtra(EXTRA_PROGRESS, -1) ?: -1
        val notification = buildNotification(title, text, progress)
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        } catch (_: Throwable) {
            try { startForeground(NOTIFICATION_ID, notification) } catch (_: Throwable) { }
        }
        if (intent?.action == ACTION_STOP) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun buildNotification(title: String, text: String, progress: Int): Notification {
        val manager = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26 && manager != null &&
            manager.getNotificationChannel(CHANNEL_ID) == null
        ) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "LinkShare transfers", NotificationManager.IMPORTANCE_LOW)
                    .apply { description = "Progress for LinkShare file transfers" },
            )
        }
        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            // Link silhouette in the status bar, like every LinkBin notification;
            // in the shade the colourful logo sits left, the link mark right.
            .setSmallIcon(R.drawable.ic_stat_link)
            .setColor(com.blacklabs.linkbin.notify.LinkBinNotificationLayout.TEAL)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
        // Swapped face with the transfer bar inside the custom layout. Only
        // when that falls back to the standard layout does the builder's own
        // progress bar get set, so the bar never appears twice.
        val custom = com.blacklabs.linkbin.notify.LinkBinNotificationLayout.apply(
            builder, this, title, text,
            progress = if (progress in 0..100) progress else -1
        )
        if (!custom) {
            if (progress in 0..100) builder.setProgress(100, progress, false)
            else builder.setProgress(0, 0, true)
        }
        return builder.build()
    }

    companion object {
        const val CHANNEL_ID = "linkshare_transfers"
        const val NOTIFICATION_ID = 47821
        const val ACTION_STOP = "com.blacklabs.linkbin.linkshare.STOP"
        const val EXTRA_TITLE = "title"
        const val EXTRA_TEXT = "text"
        const val EXTRA_PROGRESS = "progress"
    }
}

/** Safe start/update/stop for [LinkShareService]; no-ops until manifest-wired. */
object LinkShareServiceControl {

    @Volatile private var lastUpdateAt = 0L

    fun isDeclared(ctx: Context): Boolean = try {
        ctx.packageManager.getServiceInfo(
            ComponentName(ctx, LinkShareService::class.java), 0,
        )
        true
    } catch (_: PackageManager.NameNotFoundException) {
        false
    } catch (_: Throwable) {
        false
    }

    /** Reflect a transfer state into the foreground notification (throttled). */
    fun onTransferState(ctx: Context, state: TransferState) {
        if (!isDeclared(ctx)) return
        val active = state.status in listOf(
            TransferStatus.CONNECTING, TransferStatus.WAITING,
            TransferStatus.ACTIVE, TransferStatus.PAUSED,
        )
        if (!active) {
            stop(ctx)
            return
        }
        val now = System.currentTimeMillis()
        if (now - lastUpdateAt < 1000) return
        lastUpdateAt = now
        val verb = if (state.direction == TransferDirection.SEND) "Sending to" else "Receiving from"
        val title = "LinkShare — $verb ${state.peerName}"
        val text = buildString {
            append("${LinkShare.fmtBytes(state.doneBytes)} of ${LinkShare.fmtBytes(state.totalBytes)}")
            if (state.speedBps > 0) append(" · ${LinkShare.fmtSpeed(state.speedBps)}")
            if (state.status == TransferStatus.PAUSED) append(" · Paused")
        }
        val intent = Intent(ctx, LinkShareService::class.java)
            .putExtra(LinkShareService.EXTRA_TITLE, title)
            .putExtra(LinkShareService.EXTRA_TEXT, text)
            .putExtra(LinkShareService.EXTRA_PROGRESS, (state.fraction * 100).toInt())
        try {
            ContextCompat.startForegroundService(ctx, intent)
        } catch (_: Throwable) {
            // Background-start restrictions: the in-app UI still shows progress.
        }
    }

    fun stop(ctx: Context) {
        if (!isDeclared(ctx)) return
        try {
            ctx.startService(
                Intent(ctx, LinkShareService::class.java).setAction(LinkShareService.ACTION_STOP),
            )
        } catch (_: Throwable) {
            try { ctx.stopService(Intent(ctx, LinkShareService::class.java)) } catch (_: Throwable) { }
        }
    }
}
