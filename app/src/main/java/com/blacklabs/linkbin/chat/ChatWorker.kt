package com.blacklabs.linkbin.chat

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.Constraints
import com.blacklabs.linkbin.MainActivity
import com.blacklabs.linkbin.R
import com.blacklabs.linkbin.services.HomeShortcuts
import java.util.concurrent.TimeUnit

/**
 * Free-plan chat alerts: without a server, LinkBin checks for new messages about every 15 minutes
 * (Android decides the exact time) and shows a notification.
 */
class ChatWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val me = ChatRepo.uid() ?: return Result.success()
        val sp = applicationContext.getSharedPreferences(com.blacklabs.linkbin.backup.FullBackup.preferencesName(applicationContext), Context.MODE_PRIVATE)
        if (sp.getString("c.chat.notify", "1") != "1") return Result.success()
        val last = sp.getLong("chat_notified_at", 0L)
        return try {
            val fresh = ChatRepo.chatsOnce().filter { it.unread(me) && it.lastAt > last }
            if (fresh.isNotEmpty()) {
                notify(applicationContext, fresh.map { it.titleFor(me) to it.lastText }, fresh.first().id)
                fresh.forEach { com.blacklabs.linkbin.notify.Inbox.add(applicationContext, "chat", it.titleFor(me), it.lastText, "chat:" + it.id) }
                sp.edit().putLong("chat_notified_at", fresh.maxOf { it.lastAt }).apply()
            }
            Result.success()
        } catch (e: Exception) { Result.retry() }
    }

    companion object {
        private const val CHANNEL = "chat"

        fun schedule(ctx: Context) {
            try {
                val req = PeriodicWorkRequestBuilder<ChatWorker>(15, TimeUnit.MINUTES)
                    .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build()
                WorkManager.getInstance(ctx).enqueueUniquePeriodicWork("linkbin-chat", ExistingPeriodicWorkPolicy.UPDATE, req)
            } catch (_: Exception) { }
        }

        fun notify(ctx: Context, lines: List<Pair<String, String>>, chatId: String) {
            val nm = NotificationManagerCompat.from(ctx)
            if (!nm.areNotificationsEnabled()) return
            if (Build.VERSION.SDK_INT >= 26) {
                (ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)
                    .createNotificationChannel(NotificationChannel(CHANNEL, "Chat messages", NotificationManager.IMPORTANCE_HIGH))
            }
            val open = PendingIntent.getActivity(
                ctx, 77, Intent(ctx, MainActivity::class.java).setAction(HomeShortcuts.ACTION).putExtra(HomeShortcuts.EXTRA, "chat:$chatId")
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val style = NotificationCompat.InboxStyle()
            lines.take(6).forEach { (who, text) -> style.addLine("$who: $text") }
            val n = NotificationCompat.Builder(ctx, CHANNEL)
                .setSmallIcon(R.drawable.linksouls_logo)
                .setColor(0xFF12857A.toInt())
                .setLargeIcon(try { android.graphics.BitmapFactory.decodeResource(ctx.resources, R.drawable.linksouls_logo) } catch (e: Throwable) { null })
                .setContentTitle(if (lines.size == 1) lines[0].first else "${lines.size} chats have new messages")
                .setContentText(lines[0].second)
                .setStyle(style)
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setContentIntent(open)
                .build()
            try { nm.notify(7001, n) } catch (_: SecurityException) { }
        }
    }
}
