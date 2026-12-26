package com.blacklabs.linkbin.chat

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.RemoteInput
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Handles LinkSouls notification actions (Reply / Mark read).
 * Must be registered in AndroidManifest.xml:
 *   <receiver android:name=".chat.ChatReplyReceiver" android:exported="false" />
 * (Explicit intents from our own notifications reach it without an intent-filter.)
 */
class ChatReplyReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val chatId = intent.getStringExtra(ChatWorker.EXTRA_CHAT_ID) ?: return
        val notifId = intent.getIntExtra(ChatWorker.EXTRA_NOTIFICATION_ID, ChatWorker.notificationId(chatId))
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val sp = context.getSharedPreferences(
                    com.blacklabs.linkbin.backup.FullBackup.preferencesName(context), Context.MODE_PRIVATE
                )
                when (intent.action) {
                    ChatWorker.ACTION_REPLY -> {
                        val reply = RemoteInput.getResultsFromIntent(intent)
                            ?.getCharSequence(ChatWorker.KEY_REPLY)?.toString()?.trim().orEmpty()
                        if (reply.isNotBlank()) {
                            val me = ChatRepo.me()
                                ?: ChatRepo.localMe(sp.getString("c.profile.name", "").orEmpty())
                            if (me != null) {
                                val isLink = (reply.startsWith("http://") || reply.startsWith("https://")) && !reply.contains(' ')
                                ChatRepo.sendRich(chatId, me, if (isLink) "link" else "text", reply, if (isLink) reply else "")
                            }
                        }
                        sp.edit().putString("c.chat.localRead.$chatId", System.currentTimeMillis().toString()).apply()
                        if (sp.getString("c.chat.privacy.receiptsOff", "0") != "1") ChatRepo.markRead(chatId)
                    }
                    ChatWorker.ACTION_MARK_READ -> {
                        sp.edit().putString("c.chat.localRead.$chatId", System.currentTimeMillis().toString()).apply()
                        if (sp.getString("c.chat.privacy.receiptsOff", "0") != "1") ChatRepo.markRead(chatId)
                    }
                }
            } catch (_: Exception) {
            } finally {
                try { NotificationManagerCompat.from(context).cancel(notifId) } catch (_: Exception) { }
                pending.finish()
            }
        }
    }
}
