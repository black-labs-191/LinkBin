package com.blacklabs.linkbin.chat

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.RemoteInput
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.blacklabs.linkbin.MainActivity
import com.blacklabs.linkbin.R
import com.blacklabs.linkbin.services.HomeShortcuts
import java.util.concurrent.TimeUnit

/**
 * Free-plan LinkSouls alerts: without a server, LinkBin checks for new messages about every
 * 15 minutes (Android decides the exact time) and shows a notification per chat, with
 * Reply and Mark-read actions.
 */
class ChatWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val me = ChatRepo.uid() ?: return Result.success()
        val sp = applicationContext.getSharedPreferences(
            com.blacklabs.linkbin.backup.FullBackup.preferencesName(applicationContext), Context.MODE_PRIVATE
        )
        if (sp.getString("c.chat.notify", "1") != "1") return Result.success()
        val muted = sp.getString("c.chat.muted", "").orEmpty().split(',').toSet()
        val blocked = sp.getString("c.chat.blocked", "").orEmpty().split(',').toSet()
        val last = sp.getLong("chat_notified_at", 0L)
        return try {
            val chats = ChatRepo.chatsOnce()
            val fresh = chats.filter { c ->
                val localRead = sp.getString("c.chat.localRead.${c.id}", "0")?.toLongOrNull() ?: 0L
                c.id !in muted &&
                    (c.group || c.channel || c.members.none { it in blocked && it != me }) &&
                    c.lastFrom.isNotBlank() && c.lastFrom != me &&
                    c.lastAt > last && c.lastAt > maxOf(c.read[me] ?: 0L, localRead)
            }.sortedByDescending { it.lastAt }
            if (fresh.isNotEmpty()) {
                val totalUnread = chats.count { it.unread(me) }
                fresh.take(5).forEach { c ->
                    val mentioned = me in c.lastMentions
                    notifyChat(
                        applicationContext, c.id, c.titleFor(me),
                        if (mentioned) "Mentioned you: ${c.lastText}" else c.lastText,
                        totalUnread
                    )
                    com.blacklabs.linkbin.notify.Inbox.add(
                        applicationContext, "chat", c.titleFor(me), c.lastText, "chat:" + c.id
                    )
                }
                sp.edit().putLong("chat_notified_at", fresh.maxOf { it.lastAt }).apply()
            }
            Result.success()
        } catch (e: Exception) { Result.retry() }
    }

    companion object {
        private const val CHANNEL = "chat"
        const val ACTION_REPLY = "com.blacklabs.linkbin.linksouls.REPLY"
        const val ACTION_MARK_READ = "com.blacklabs.linkbin.linksouls.MARK_READ"
        const val EXTRA_CHAT_ID = "chat_id"
        const val EXTRA_NOTIFICATION_ID = "notification_id"
        const val KEY_REPLY = "linksouls_reply"

        fun notificationId(chatId: String): Int = 7000 + (chatId.hashCode() and 0x3FF)

        fun schedule(ctx: Context) {
            try {
                val req = PeriodicWorkRequestBuilder<ChatWorker>(15, TimeUnit.MINUTES)
                    .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build()
                WorkManager.getInstance(ctx).enqueueUniquePeriodicWork("linkbin-chat", ExistingPeriodicWorkPolicy.UPDATE, req)
            } catch (_: Exception) { }
        }

        private fun ensureChannel(ctx: Context) {
            if (Build.VERSION.SDK_INT >= 26) {
                val sp = ctx.getSharedPreferences(
                    com.blacklabs.linkbin.backup.FullBackup.preferencesName(ctx), Context.MODE_PRIVATE
                )
                val popup = sp.getString("c.chat.notify.popup", "1") == "1"
                val channel = NotificationChannel(
                    CHANNEL, "LinkSouls messages",
                    if (popup) NotificationManager.IMPORTANCE_HIGH else NotificationManager.IMPORTANCE_DEFAULT
                )
                channel.description = "New LinkSouls messages"
                if (sp.getString("c.chat.notify.vibrate", "1") == "1") {
                    channel.enableVibration(true)
                    channel.vibrationPattern = longArrayOf(0, 180, 80, 180)
                } else channel.enableVibration(false)
                val tone = sp.getString("c.chat.notify.tone", "").orEmpty()
                if (tone.isNotBlank()) {
                    try { channel.setSound(Uri.parse(tone), null) } catch (_: Exception) { }
                }
                (ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)
                    .createNotificationChannel(channel)
            }
        }

        fun notifyChat(ctx: Context, chatId: String, title: String, text: String, unreadTotal: Int = 1) {
            val nm = NotificationManagerCompat.from(ctx)
            if (!nm.areNotificationsEnabled()) return
            ensureChannel(ctx)
            val sp = ctx.getSharedPreferences(
                com.blacklabs.linkbin.backup.FullBackup.preferencesName(ctx), Context.MODE_PRIVATE
            )
            val popup = sp.getString("c.chat.notify.popup", "1") == "1"
            val vibrate = sp.getString("c.chat.notify.vibrate", "1") == "1"
            val tone = sp.getString("c.chat.notify.tone", "").orEmpty()
            val notifId = notificationId(chatId)
            val open = PendingIntent.getActivity(
                ctx, notifId,
                Intent(ctx, MainActivity::class.java).setAction(HomeShortcuts.ACTION)
                    .putExtra(HomeShortcuts.EXTRA, "chat:$chatId")
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val replyIntent = PendingIntent.getBroadcast(
                ctx, notifId * 2,
                Intent(ctx, ChatReplyReceiver::class.java).setAction(ACTION_REPLY)
                    .putExtra(EXTRA_CHAT_ID, chatId).putExtra(EXTRA_NOTIFICATION_ID, notifId),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            )
            val markReadIntent = PendingIntent.getBroadcast(
                ctx, notifId * 2 + 1,
                Intent(ctx, ChatReplyReceiver::class.java).setAction(ACTION_MARK_READ)
                    .putExtra(EXTRA_CHAT_ID, chatId).putExtra(EXTRA_NOTIFICATION_ID, notifId),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val remoteInput = RemoteInput.Builder(KEY_REPLY).setLabel("Reply on LinkSouls").build()
            val builder = NotificationCompat.Builder(ctx, CHANNEL)
                // LinkBin chain-link silhouette in the status bar (Android tints it
                // monochrome); the full-colour LinkBin logo sits on the right.
                .setSmallIcon(R.drawable.ic_stat_link)
                .setColor(0xFF0B7A75.toInt())
                .setSubText("LinkSouls")
                .setLargeIcon(try { android.graphics.BitmapFactory.decodeResource(ctx.resources, R.drawable.linkbin_logo)?.let { source ->
                    val side = (minOf(source.width, source.height) * .90f).toInt().coerceAtLeast(1)
                    android.graphics.Bitmap.createBitmap(source, (source.width - side) / 2, (source.height - side) / 2, side, side)
                } } catch (e: Throwable) { null })
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().setBigContentTitle(title).bigText(text))
                .setAutoCancel(true)
                .setNumber(unreadTotal)
                .setPriority(if (popup) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
                .setCategory(NotificationCompat.CATEGORY_MESSAGE)
                .setContentIntent(open)
                .addAction(
                    NotificationCompat.Action.Builder(R.drawable.ic_stat_link, "Reply", replyIntent)
                        .addRemoteInput(remoteInput).build()
                )
                .addAction(R.drawable.ic_stat_link, "Mark read", markReadIntent)
            if (vibrate) builder.setVibrate(longArrayOf(0, 180, 80, 180))
            if (tone.isNotBlank()) try { builder.setSound(Uri.parse(tone)) } catch (_: Exception) { }
            try { nm.notify(notifId, builder.build()) } catch (_: SecurityException) { }
        }

        /** Kept for compatibility with older callers. */
        fun notify(ctx: Context, lines: List<Pair<String, String>>, chatId: String) {
            if (lines.isEmpty()) return
            notifyChat(ctx, chatId, lines[0].first, lines[0].second, lines.size)
        }
    }
}
