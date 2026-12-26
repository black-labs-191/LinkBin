package com.blacklabs.linkbin.wallpapers

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

/**
 * Wallpapers settings, favourites and auto-change state.
 *
 * Everything lives in LinkBin's main preferences file (the same file
 * [com.blacklabs.linkbin.backup.FullBackup] already puts into a full backup
 * as prefs.json), under "wallpapers." keys. Downloaded wallpaper files are kept under filesDir/files/wallpapers,
 * which FullBackup already includes recursively, so a normal LinkBin
 * backup/restore carries settings, favourites and downloads with it and no
 * extra backup hook is needed.
 */
class WallpaperPrefs(ctx: Context) {
    private val sp: SharedPreferences = ctx.applicationContext.getSharedPreferences(
        com.blacklabs.linkbin.backup.FullBackup.preferencesName(ctx), Context.MODE_PRIVATE
    )

    private fun b(k: String, d: Boolean) = sp.getBoolean("wallpapers.$k", d)
    private fun put(k: String, v: Boolean) = sp.edit().putBoolean("wallpapers.$k", v).apply()
    private fun i(k: String, d: Int) = sp.getInt("wallpapers.$k", d)
    private fun put(k: String, v: Int) = sp.edit().putInt("wallpapers.$k", v).apply()
    private fun l(k: String, d: Long) = sp.getLong("wallpapers.$k", d)
    private fun put(k: String, v: Long) = sp.edit().putLong("wallpapers.$k", v).apply()
    private fun f(k: String, d: Float) = sp.getFloat("wallpapers.$k", d)
    private fun put(k: String, v: Float) = sp.edit().putFloat("wallpapers.$k", v).apply()
    private fun s(k: String, d: String) = sp.getString("wallpapers.$k", d) ?: d
    private fun put(k: String, v: String) = sp.edit().putString("wallpapers.$k", v).apply()

    // ---- browse state ----
    /** Last opened category key (see WallpaperEngine.categories). Removed
     *  categories from older builds (trending/anime/…) open on Nature. */
    var lastCategory: String
        get() = WallpaperEngine.category(s("lastCategory", "nature")).key
        set(v) = put("lastCategory", v)
    /** Grid columns: 2 (big) or 3 (compact). */
    var gridColumns: Int get() = i("gridColumns", 3).coerceIn(2, 3); set(v) = put("gridColumns", v.coerceIn(2, 3))
    /** Last blur/dim the user applied with, reused as the preview defaults. */
    var applyBlur: Float get() = f("applyBlur", 0f).coerceIn(0f, 1f); set(v) = put("applyBlur", v.coerceIn(0f, 1f))
    var applyDim: Float get() = f("applyDim", 0f).coerceIn(0f, 0.85f); set(v) = put("applyDim", v.coerceIn(0f, 0.85f))

    // ---- auto change ----
    var autoEnabled: Boolean get() = b("auto.enabled", false); set(v) = put("auto.enabled", v)
    /** Minutes between changes. WorkManager's periodic floor is 15. */
    var autoIntervalMinutes: Int
        get() = i("auto.intervalMinutes", 60).coerceAtLeast(15)
        set(v) = put("auto.intervalMinutes", v.coerceAtLeast(15))
    /** category | favorites | downloads | generated */
    var autoSource: String get() = s("auto.source", "category"); set(v) = put("auto.source", v)
    /** Category key used when [autoSource] is "category" (removed keys → Nature). */
    var autoCategory: String
        get() = WallpaperEngine.category(s("auto.category", "nature")).key
        set(v) = put("auto.category", v)
    /** Free-text search used instead of the category when not blank. */
    var autoQuery: String get() = s("auto.query", ""); set(v) = put("auto.query", v)
    /** home | lock | both */
    var autoTarget: String get() = s("auto.target", "both"); set(v) = put("auto.target", v)
    var autoWifiOnly: Boolean get() = b("auto.wifiOnly", false); set(v) = put("auto.wifiOnly", v)
    var autoChargingOnly: Boolean get() = b("auto.chargingOnly", false); set(v) = put("auto.chargingOnly", v)
    var autoBlur: Float get() = f("auto.blur", 0f).coerceIn(0f, 1f); set(v) = put("auto.blur", v.coerceIn(0f, 1f))
    var autoDim: Float get() = f("auto.dim", 0.12f).coerceIn(0f, 0.85f); set(v) = put("auto.dim", v.coerceIn(0f, 0.85f))
    /** When auto change last actually set a wallpaper (epoch ms, 0 = never). */
    var autoLastChanged: Long get() = l("auto.lastChanged", 0L); set(v) = put("auto.lastChanged", v)
    /** Title/source line of the last auto-applied wallpaper. */
    var autoLastTitle: String get() = s("auto.lastTitle", ""); set(v) = put("auto.lastTitle", v)
    /** Id of the last auto-applied wallpaper, so the next pick differs. */
    var autoLastId: String get() = s("auto.lastId", ""); set(v) = put("auto.lastId", v)
    /** When the current schedule was (re)armed; next change is estimated from it. */
    var autoArmedAt: Long get() = l("auto.armedAt", 0L); set(v) = put("auto.armedAt", v)
    /** Last auto-change problem, shown honestly in the Auto tab ("" = none). */
    var autoLastError: String get() = s("auto.lastError", ""); set(v) = put("auto.lastError", v)
    /** Rotating page cursor so category auto-change walks the feed, not page 1 forever. */
    var autoPage: Int get() = i("auto.page", 1).coerceAtLeast(1); set(v) = put("auto.page", v.coerceAtLeast(1))

    /** Estimated next auto change (epoch ms), or 0 when auto change is off.
     *  WorkManager runs periodic work inexactly (battery/doze), so the UI
     *  labels this "around". */
    fun autoNextChange(): Long {
        if (!autoEnabled) return 0L
        val base = maxOf(autoArmedAt, autoLastChanged)
        if (base <= 0L) return 0L
        val step = autoIntervalMinutes * 60_000L
        var next = base + step
        val now = System.currentTimeMillis()
        while (next <= now) next += step
        return next
    }

    // ---- favourites + history (JSON arrays of WallpaperItem) ----
    fun favorites(): List<WallpaperItem> = decodeList(s("favorites", ""))
    fun isFavorite(id: String): Boolean = favorites().any { it.id == id }

    /** Adds or removes [item]; returns true when it is now a favourite. */
    fun toggleFavorite(item: WallpaperItem): Boolean {
        val list = favorites().toMutableList()
        val existing = list.indexOfFirst { it.id == item.id }
        return if (existing >= 0) {
            list.removeAt(existing)
            put("favorites", encodeList(list))
            false
        } else {
            list.add(0, item)
            put("favorites", encodeList(list.take(500)))
            true
        }
    }

    /** Replaces a favourite in place (e.g. once its local copy is cached). */
    fun updateFavorite(item: WallpaperItem) {
        val list = favorites().map { if (it.id == item.id) item else it }
        put("favorites", encodeList(list))
    }

    fun history(): List<WallpaperItem> = decodeList(s("history", ""))

    fun recordApplied(item: WallpaperItem) {
        val list = history().filter { it.id != item.id }.toMutableList()
        list.add(0, item)
        put("history", encodeList(list.take(30)))
    }

    companion object {
        fun encodeItem(item: WallpaperItem): JSONObject = JSONObject()
            .put("id", item.id)
            .put("title", item.title)
            .put("thumb", item.thumbUrl)
            .put("full", item.fullUrl)
            .put("source", item.source)
            .put("author", item.author)
            .put("page", item.pageUrl)
            .put("w", item.width)
            .put("h", item.height)
            .put("seed", item.generatedSeed ?: JSONObject.NULL)
            .put("file", item.localPath ?: JSONObject.NULL)

        fun decodeItem(o: JSONObject): WallpaperItem? {
            val id = o.optString("id")
            if (id.isBlank()) return null
            return WallpaperItem(
                id = id,
                title = o.optString("title", "Wallpaper"),
                thumbUrl = o.optString("thumb"),
                fullUrl = o.optString("full"),
                source = o.optString("source", "LinkBin"),
                author = o.optString("author"),
                pageUrl = o.optString("page"),
                width = o.optInt("w"),
                height = o.optInt("h"),
                generatedSeed = if (o.isNull("seed")) null else o.optLong("seed"),
                localPath = if (o.isNull("file")) null else o.optString("file").ifBlank { null }
            )
        }

        fun encodeList(items: List<WallpaperItem>): String {
            val arr = JSONArray()
            items.forEach { arr.put(encodeItem(it)) }
            return arr.toString()
        }

        fun decodeList(raw: String): List<WallpaperItem> {
            if (raw.isBlank()) return emptyList()
            return try {
                val arr = JSONArray(raw)
                buildList {
                    for (idx in 0 until arr.length()) {
                        arr.optJSONObject(idx)?.let { decodeItem(it)?.let(::add) }
                    }
                }
            } catch (_: Exception) {
                emptyList()
            }
        }
    }
}
