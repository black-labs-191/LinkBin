package com.blacklabs.linkbin.notify

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.runtime.mutableIntStateOf
import androidx.core.app.NotificationCompat
import com.blacklabs.linkbin.R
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

/**
 * LinkBin's notification face: the standard Android template, as LinkBin
 * notifications originally looked — the chain-link small icon on the left
 * (and in the status bar), title/text in the middle, the colourful LinkBin
 * logo as the large icon on the right, system header and action buttons.
 *
 * No custom RemoteViews layout: a swapped logo-left / link-right custom
 * view only added a second link mark next to the system small icon and
 * read as clutter in the shade, so every LinkBin notification (quick save,
 * LinkSouls messages, LinkShare transfers) goes through [apply] and gets
 * exactly one link icon plus the logo.
 */
object LinkBinNotificationLayout {

    /** Notification accent: deep indigo, picked to sit with the logo's orange. */
    const val ACCENT = 0xFF4F46E5.toInt()

    /** Older name for [ACCENT], kept so existing callers keep compiling. */
    const val TEAL = ACCENT

    @Volatile private var cachedLogo: Bitmap? = null

    /**
     * The launcher icon as the large icon on the right: the same cream
     * extra-round tile and 66%-of-the-icon artwork as the app icon, so the
     * notification face matches the drawer/recents/App-info icon instead of
     * a centre-cropped logo floating on transparency.
     */
    fun logoBitmap(ctx: Context): Bitmap? {
        cachedLogo?.let { return it }
        return try {
            val source = BitmapFactory.decodeResource(ctx.resources, R.drawable.linkbin_logo) ?: return null
            val size = 192
            val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val canvas = android.graphics.Canvas(out)
            val tile = android.graphics.RectF(size * 0.03f, size * 0.03f, size * 0.97f, size * 0.97f)
            val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                shader = android.graphics.LinearGradient(
                    0f, tile.top, 0f, tile.bottom,
                    0xFFFFF1DC.toInt(), 0xFFF6DFC0.toInt(), android.graphics.Shader.TileMode.CLAMP
                )
            }
            canvas.drawRoundRect(tile, tile.width() * 0.30f, tile.height() * 0.30f, paint)
            // Bitmap box 72% of the icon => artwork itself ~66%, as in the launcher icon.
            val box = size * 0.72f
            val left = (size - box) / 2f
            canvas.drawBitmap(
                source, null,
                android.graphics.RectF(left, left, left + box, left + box),
                android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG or android.graphics.Paint.FILTER_BITMAP_FLAG)
            )
            cachedLogo = out
            out
        } catch (_: Throwable) { null }
    }

    /**
     * Gives [builder] the standard LinkBin notification face: chain-link
     * small icon, indigo accent, title/text with a big-text expanded view,
     * and the colourful logo as the large icon on the right. The caller's
     * content intent, category, priority and actions are untouched.
     *
     * [progress] is null for no bar, -1 for indeterminate, 0–100 otherwise;
     * it is applied here as the builder's own progress bar.
     * [clearSubText] drops a sub-text that would only repeat the app name
     * the system header already shows.
     *
     * Always returns true: the standard layout needs no fallback, and
     * callers that used the old custom-layout result to decide whether to
     * add their own progress bar must not add a second one.
     */
    fun apply(
        builder: NotificationCompat.Builder, ctx: Context,
        title: String, text: String, bigText: String = text,
        progress: Int? = null, clearSubText: Boolean = false
    ): Boolean {
        builder
            .setSmallIcon(R.drawable.ic_stat_link)
            .setColor(ACCENT)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .setBigContentTitle(title)
                    .bigText(bigText)
            )
            .setLargeIcon(logoBitmap(ctx))
        if (progress != null) {
            if (progress in 0..100) builder.setProgress(100, progress, false)
            else builder.setProgress(0, 0, true)
        }
        if (clearSubText) builder.setSubText(null)
        return true
    }
}
