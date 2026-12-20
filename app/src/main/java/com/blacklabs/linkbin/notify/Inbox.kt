package com.blacklabs.linkbin.notify

import android.content.Context
import androidx.compose.runtime.mutableIntStateOf
import org.json.JSONArray
import org.json.JSONObject

/** One entry in LinkBin's notification center. */
data class InboxItem(
    val id: Long,
    /** chat · backup · restore · cleaner · files · download · theme · link · tip · security */
    val type: String,
    val title: String,
    val text: String,
    val time: Long,
    val read: Boolean,
    /** where tapping it goes (same targets as home-screen shortcuts), "" for nowhere */
    val target: String
)

/**
 * LinkBin's notification center. Kept in its own small file so background work (backups, chat
 * checks) can add entries too. [version] changes on every edit so screens refresh by themselves.
 */
object Inbox {
    private const val FILE = "linkbin_inbox"
    private const val KEY = "items"
    private const val MAX = 150
    val version = mutableIntStateOf(0)

    private fun sp(ctx: Context) = ctx.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    @Synchronized
    fun all(ctx: Context): List<InboxItem> = try {
        val a = JSONArray(sp(ctx).getString(KEY, "[]"))
        (0 until a.length()).map { a.getJSONObject(it) }.map {
            InboxItem(it.optLong("id"), it.optString("type"), it.optString("title"), it.optString("text"), it.optLong("time"), it.optBoolean("read"), it.optString("target"))
        }.sortedByDescending { it.time }.let { entries ->
            // Keep only the latest status for each recurring automatic job.
            val seen = mutableSetOf<String>()
            entries.filter { it.type != "backup" || it.title !in setOf("Automatic backup done", "Backed up to Google Drive") || seen.add(it.title) }
        }
    } catch (e: Exception) { emptyList() }

    @Synchronized
    private fun save(ctx: Context, list: List<InboxItem>) {
        val a = JSONArray()
        list.sortedByDescending { it.time }.take(MAX).forEach {
            a.put(JSONObject().put("id", it.id).put("type", it.type).put("title", it.title).put("text", it.text).put("time", it.time).put("read", it.read).put("target", it.target))
        }
        sp(ctx).edit().putString(KEY, a.toString()).apply()
        try { version.intValue++ } catch (_: Throwable) { }
    }

    fun add(ctx: Context, type: String, title: String, text: String, target: String = "") {
        val now = System.currentTimeMillis()
        save(ctx, listOf(InboxItem(now + (Math.random() * 1000).toLong(), type, title, text, now, false, target)) + all(ctx))
    }

    fun unread(ctx: Context): Int = all(ctx).count { !it.read }
    fun markRead(ctx: Context, id: Long) = save(ctx, all(ctx).map { if (it.id == id) it.copy(read = true) else it })
    fun markAllRead(ctx: Context) = save(ctx, all(ctx).map { it.copy(read = true) })
    fun delete(ctx: Context, id: Long) = save(ctx, all(ctx).filter { it.id != id })
    fun clear(ctx: Context) = save(ctx, emptyList())

    /** Friendly tips shown once each, the first days after install. */
    val tips = listOf(
        "Hold any tool, service or customization to put it on your home screen." to "page:CUSTOMS",
        "Long-press empty space on Home to change the background." to "",
        "Add the LinkBin widgets from your home screen's widget list." to "",
        "Let your theme change by itself: Themes → Change theme by itself." to "page:THEME",
        "Chat with friends: share your LinkBin code from the Chat page." to "page:CHATS",
        "Back up everything to Google Drive and choose how often it runs." to "page:BACKUP"
    )

    fun seedTips(ctx: Context) {
        val s = sp(ctx)
        val shown = s.getInt("tips_shown", 0)
        if (shown >= tips.size) return
        val last = s.getLong("tip_time", 0L)
        if (System.currentTimeMillis() - last < 20 * 3600_000L) return
        val (text, target) = tips[shown]
        add(ctx, "tip", "Tip", text, target)
        s.edit().putInt("tips_shown", shown + 1).putLong("tip_time", System.currentTimeMillis()).apply()
    }
}
