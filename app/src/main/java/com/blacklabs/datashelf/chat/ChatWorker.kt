package com.blacklabs.datashelf.chat
import com.blacklabs.datashelf.ui.souls.soulLogo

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
import com.blacklabs.datashelf.MainActivity
import com.blacklabs.datashelf.R
import com.blacklabs.datashelf.services.HomeShortcuts
import java.util.concurrent.TimeUnit

/**
 * Free-plan chat alerts: without a server, LinkBin checks for new messages about every 15 minutes
 * (Android decides the exact time) and shows a notification.
 */
class ChatWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val me = ChatRepo.uid() ?: return Result.success()
        val sp = applicationContext.getSharedPreferences("datashelf_prefs", Context.MODE_PRIVATE)
        if (sp.getString("c.chat.notify", "1") != "1") return Result.success()
        val last = sp.getLong("chat_notified_at", 0L)
        return try {
            val muted = (sp.getString("c.souls.muted", "") ?: "").split(',').toSet()
            val blocked = (sp.getString("c.chat.blocked", "") ?: "").split(',').toSet()
            val fresh = ChatRepo.chatsOnce().filter { c ->
                c.unread(me) && c.lastAt > last && c.id !in muted && (c.group || c.members.none { it != me && it in blocked })
            }
            if (fresh.isNotEmpty()) {
                notify(applicationContext, fresh.map { it.titleFor(me) to it.lastText }, fresh.first().id)
                fresh.forEach { com.blacklabs.datashelf.notify.Inbox.add(applicationContext, "chat", it.titleFor(me), it.lastText, "chat:" + it.id) }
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
                WorkManager.getInstance(ctx).enqueueUniquePeriodicWork("linkbin-chat", ExistingPeriodicWorkPolicy.KEEP, req)
            } catch (_: Exception) { }
        }

        fun notify(ctx: Context, lines: List<Pair<String, String>>, chatId: String) {
            val nm = NotificationManagerCompat.from(ctx)
            if (!nm.areNotificationsEnabled()) return
            if (Build.VERSION.SDK_INT >= 26) {
                (ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)
                    .createNotificationChannel(NotificationChannel(CHANNEL, "LinkSouls messages", NotificationManager.IMPORTANCE_HIGH))
            }
            val open = PendingIntent.getActivity(
                ctx, 77, Intent(ctx, MainActivity::class.java).setAction(HomeShortcuts.ACTION).putExtra(HomeShortcuts.EXTRA, "chat:$chatId")
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val style = NotificationCompat.InboxStyle()
            lines.take(6).forEach { (who, text) -> style.addLine("$who: $text") }
            val n = NotificationCompat.Builder(ctx, CHANNEL)
                .setSmallIcon(R.drawable.ic_stat_basket)
                .setColor(0xFF12857A.toInt())
                .setLargeIcon(try { android.graphics.BitmapFactory.decodeResource(ctx.resources, (ctx.applicationContext as com.blacklabs.datashelf.DataShelfApp).prefs.soulLogo(false)) } catch (e: Throwable) { null })
                .setContentTitle(if (lines.size == 1) lines[0].first else "LinkSouls · ${lines.size} chats")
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
