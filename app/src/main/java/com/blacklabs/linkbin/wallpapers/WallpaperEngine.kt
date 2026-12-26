package com.blacklabs.linkbin.wallpapers

import android.app.WallpaperManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.media.MediaScannerConnection
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

/**
 * One wallpaper, wherever it came from: an online feed, the procedural
 * generator, the user's downloads, or their own photo.
 *
 * This tool sets the ANDROID launcher home/lock wallpaper. It is separate
 * from ui/theme/Wallpapers.kt, which is LinkBin's own in-app background —
 * hence the distinct names (WallpaperItem / WallpaperEngine / WallpaperPrefs)
 * so the two never clash.
 */
data class WallpaperItem(
    val id: String,
    val title: String,
    val thumbUrl: String,
    val fullUrl: String,
    /** Wallhaven · Picsum · Generated · Downloads · Your photo */
    val source: String,
    val author: String = "",
    val pageUrl: String = "",
    val width: Int = 0,
    val height: Int = 0,
    /** Set for procedurally generated wallpapers (rendered on-device). */
    val generatedSeed: Long? = null,
    /** Absolute path when a local copy exists (downloads / own photo copy). */
    val localPath: String? = null
) {
    val resolutionLabel: String
        get() = if (width > 0 && height > 0) "$width×$height" else ""
}

/** A browse category. [query]/[sorting]/[extra] map onto the Wallhaven API. */
data class WallpaperCategory(
    val key: String,
    val label: String,
    val query: String = "",
    val sorting: String = "favorites",
    val extra: String = "",
    val portrait: Boolean = true,
    val color: Long = 0xFF6C47E0
)

data class FeedPage(
    val items: List<WallpaperItem>,
    /** Always true in practice: when a source runs out, endless seeds take over. */
    val hasMore: Boolean = true,
    /** Honest note when a fallback source served this page ("" = normal). */
    val note: String = "",
    /** Wallhaven random seed, echoed back so paging stays consistent. */
    val seed: String? = null
)

/**
 * Unlimited wallpapers with no API key and no account — family-safe only:
 *
 *  - Wallhaven (wallhaven.cc/api/v1/search) — the main category/search
 *    source, locked to purity=100 (SFW only) AND categories=100 (the
 *    "general" category only, which excludes anime and people), with
 *    exclusion tags on every query and a client-side check that drops any
 *    result Wallhaven does not label general + SFW. Search terms for
 *    people/anime/adult content are filtered out before searching.
 *  - Picsum (picsum.photos) — only behind its own explicit "Endless
 *    photos" category, never in the default feed or as a silent fallback.
 *  - Generated — procedural gradient/pattern art rendered on-device
 *    ([WallpaperArt]), so the tool is never empty offline and is the
 *    fallback whenever the online source is unavailable.
 *
 * Sources that cannot guarantee SFW results are not used. Online sources
 * need internet; generated, favourites (cached), downloads and your own
 * photos work fully offline.
 */
object WallpaperEngine {

    // Family-safe categories only: no anime, no people. The first seven
    // are the default set shown first (Nature is the opening feed).
    val categories: List<WallpaperCategory> = listOf(
        WallpaperCategory("nature", "Nature", query = "nature landscape", color = 0xFF2E9E5B),
        WallpaperCategory("abstract", "Abstract", query = "abstract", color = 0xFF7B2FF7),
        WallpaperCategory("amoled", "AMOLED / Dark", query = "dark", extra = "colors=000000", color = 0xFF22262E),
        WallpaperCategory("space", "Space", query = "space galaxy", color = 0xFF3D5AFE),
        WallpaperCategory("architecture", "Architecture", query = "architecture building", color = 0xFF8D6E63),
        WallpaperCategory("minimal", "Minimal", query = "minimalist", color = 0xFF475569),
        // Portrait Islamic results are very few, so this one keeps every
        // orientation and the crop step fits it to the screen.
        WallpaperCategory("islamic", "Islamic", query = "mosque", portrait = false, color = 0xFF1E7E6B),
        WallpaperCategory("mountains", "Mountains", query = "mountain landscape", color = 0xFF5B7C99),
        WallpaperCategory("ocean", "Ocean", query = "ocean sea", color = 0xFF0077B6),
        WallpaperCategory("forest", "Forest", query = "forest trees", color = 0xFF176B45),
        WallpaperCategory("sunset", "Sunset", query = "sunset sky", color = 0xFFFF8A3D),
        WallpaperCategory("night", "Night", query = "night sky stars", color = 0xFF283593),
        WallpaperCategory("city", "City", query = "city skyline", color = 0xFF1E6BD6),
        WallpaperCategory("gradient", "Gradient", query = "gradient", color = 0xFF8259DC),
        WallpaperCategory("neon", "Neon", query = "neon", color = 0xFFE75CFF),
        WallpaperCategory("flowers", "Flowers", query = "flower", color = 0xFFEC407A),
        WallpaperCategory("animals", "Animals", query = "animal wildlife", color = 0xFFF2A60D),
        WallpaperCategory("cars", "Cars", query = "car", color = 0xFFE5484D),
        WallpaperCategory("picsum", "Endless photos", color = 0xFF0B7A75),
        WallpaperCategory("generated", "Generated · offline", color = 0xFF6C47E0)
    )

    /** Unknown/removed keys (e.g. an old saved "anime"/"trending") fall back to Nature. */
    fun category(key: String): WallpaperCategory =
        categories.firstOrNull { it.key == key } ?: categories[0]

    fun isOnline(ctx: Context): Boolean = try {
        val cm = ctx.getSystemService(ConnectivityManager::class.java)
        val caps = cm?.getNetworkCapabilities(cm.activeNetwork)
        caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
    } catch (_: Exception) {
        false
    }

    // ------------------------------------------------------------------ feed

    /** Search words that are never searched: people, anime and adult terms. */
    private val blockedSearchWords = setOf(
        "anime", "manga", "hentai", "ecchi", "waifu", "cosplay", "girl", "girls",
        "woman", "women", "female", "man", "men", "boy", "boys", "male", "people",
        "person", "portrait", "model", "sexy", "nude", "naked", "nsfw", "bikini",
        "lingerie", "kiss", "couple", "adult", "erotic"
    )

    /** Returns the family-safe remainder of [query] and whether anything was removed. */
    fun sanitizeSearch(query: String): Pair<String, Boolean> {
        val words = query.lowercase().split(Regex("[^a-z0-9]+")).filter { it.isNotBlank() }
        val kept = words.filter { it !in blockedSearchWords }
        return kept.joinToString(" ") to (kept.size != words.size)
    }

    /**
     * One page of wallpapers. [query] (search) wins over [category] and is
     * filtered to family-safe terms first. The only online category/search
     * source is Wallhaven locked to SFW + general (no anime, no people);
     * when it is unavailable the feed falls back to generated art rather
     * than an unfiltered photo source, so a page is (almost) never empty
     * and never shows people or anime by default.
     */
    suspend fun fetchPage(
        category: WallpaperCategory,
        query: String,
        page: Int,
        seed: String? = null
    ): FeedPage = withContext(Dispatchers.IO) {
        val (q, filtered) = sanitizeSearch(query)
        when {
            query.isNotBlank() && q.isEmpty() -> {
                // The whole search was filtered out: show the safe Nature
                // feed and say why, instead of searching for it.
                val nature = runCatching {
                    wallhavenPage("nature landscape", "favorites", "", true, page, seed, "Nature")
                }.getOrNull()
                val base = if (nature != null && nature.items.isNotEmpty()) nature else generatedPage(page)
                base.copy(
                    note = "That search is filtered out — LinkBin wallpapers are family-safe " +
                        "(no people, no anime). Showing Nature instead; try space, abstract or islamic."
                )
            }
            q.isEmpty() && category.key == "generated" -> generatedPage(page)
            q.isEmpty() && category.key == "picsum" -> picsumPage(page)
            else -> {
                val label = if (q.isNotEmpty()) q else category.label
                val wallhaven = runCatching {
                    wallhavenPage(
                        query = if (q.isNotEmpty()) q else category.query,
                        sorting = if (q.isNotEmpty()) "favorites" else category.sorting,
                        extra = if (q.isNotEmpty()) "" else category.extra,
                        portrait = q.isNotEmpty() || category.portrait,
                        page = page,
                        seed = seed,
                        label = label
                    )
                }.getOrNull()
                if (wallhaven != null && wallhaven.items.isNotEmpty()) {
                    return@withContext if (filtered && page == 1) wallhaven.copy(
                        note = "Search filtered to family-safe results — no people, no anime."
                    ) else wallhaven
                }

                // Last resort: generated art, labelled honestly. (No
                // unfiltered photo fallback: it could show people.)
                generatedPage(page).copy(
                    note = "“$label” is unavailable right now — showing generated art instead. " +
                        "Online wallpapers need internet; Generated works offline."
                )
            }
        }
    }

    private fun wallhavenPage(
        query: String, sorting: String, extra: String,
        portrait: Boolean, page: Int, seed: String?, label: String
    ): FeedPage {
        // purity=100 = SFW only; categories=100 = general only (the
        // anime and people categories are excluded at the source).
        val params = StringBuilder("https://wallhaven.cc/api/v1/search?purity=100&categories=100")
        val safeQuery = (query.trim() + " -anime -people -girl -woman").trim()
        params.append("&q=").append(enc(safeQuery))
        params.append("&sorting=").append(sorting)
        if (portrait) params.append("&ratios=portrait")
        if (extra.isNotBlank()) params.append('&').append(extra)
        if (sorting == "random" && !seed.isNullOrBlank()) params.append("&seed=").append(enc(seed))
        params.append("&page=").append(page)
        val root = JSONObject(httpGetText(params.toString()))
        val data = root.optJSONArray("data") ?: return FeedPage(emptyList())
        val items = buildList {
            for (idx in 0 until data.length()) {
                val o = data.optJSONObject(idx) ?: continue
                // Belt and braces: drop anything Wallhaven does not label
                // general + SFW, even though the request already asks so.
                val purity = o.optString("purity")
                if (purity.isNotBlank() && purity != "sfw") continue
                val resultCategory = o.optString("category")
                if (resultCategory.isNotBlank() && resultCategory != "general") continue
                val path = o.optString("path")
                if (path.isBlank()) continue
                val id = o.optString("id")
                val w = o.optInt("dimension_x")
                val h = o.optInt("dimension_y")
                add(
                    WallpaperItem(
                        id = "wh-$id",
                        title = label.replaceFirstChar { it.uppercase() } +
                            if (w > 0 && h > 0) " · $w×$h" else "",
                        thumbUrl = o.optJSONObject("thumbs")?.optString("large") ?: path,
                        fullUrl = path,
                        source = "Wallhaven",
                        pageUrl = o.optString("url"),
                        width = w, height = h
                    )
                )
            }
        }
        val metaSeed = root.optJSONObject("meta")?.optString("seed")?.ifBlank { null }
        return FeedPage(items, hasMore = true, seed = metaSeed ?: seed)
    }

    /** Picsum catalogue pages first (real authors), then unlimited seeds. */
    private fun picsumPage(page: Int): FeedPage {
        if (page in 1..34) {
            val root = org.json.JSONArray(
                httpGetText("https://picsum.photos/v2/list?page=$page&limit=30")
            )
            if (root.length() > 0) {
                val items = buildList {
                    for (idx in 0 until root.length()) {
                        val o = root.optJSONObject(idx) ?: continue
                        val id = o.optString("id")
                        if (id.isBlank()) continue
                        add(
                            WallpaperItem(
                                id = "picsum-$id",
                                title = "Photo by " + o.optString("author").ifBlank { "Picsum" },
                                thumbUrl = "https://picsum.photos/id/$id/540/960",
                                fullUrl = "https://picsum.photos/id/$id/1080/1920",
                                source = "Picsum",
                                author = o.optString("author"),
                                pageUrl = o.optString("url"),
                                width = 1080, height = 1920
                            )
                        )
                    }
                }
                if (items.isNotEmpty()) return FeedPage(items, hasMore = true)
            }
        }
        return picsumSeedPage(page, base = 0)
    }

    /** Truly endless: every seed is a different 1080×1920 photo. */
    private fun picsumSeedPage(page: Int, base: Int): FeedPage {
        val start = base * 100_000 + (page - 1) * 30
        val items = (0 until 30).map { i ->
            val n = start + i + 1
            WallpaperItem(
                id = "picsum-seed-$n",
                title = "Endless photo $n",
                thumbUrl = "https://picsum.photos/seed/linkbin$n/540/960",
                fullUrl = "https://picsum.photos/seed/linkbin$n/1080/1920",
                source = "Picsum",
                width = 1080, height = 1920
            )
        }
        return FeedPage(items, hasMore = true)
    }

    /** Endless procedural art, rendered on-device — the offline feed. */
    fun generatedPage(page: Int): FeedPage {
        val start = (page - 1) * 30
        val items = (0 until 30).map { i ->
            val seed = (start + i + 1).toLong()
            WallpaperItem(
                id = "gen-$seed",
                title = WallpaperArt.titleFor(seed),
                thumbUrl = "", fullUrl = "",
                source = "Generated",
                width = 1080, height = 1920,
                generatedSeed = seed
            )
        }
        return FeedPage(items, hasMore = true)
    }

    fun randomGenerated(): WallpaperItem {
        val seed = Random.nextLong(1, Long.MAX_VALUE / 2)
        return WallpaperItem(
            id = "gen-$seed", title = WallpaperArt.titleFor(seed),
            thumbUrl = "", fullUrl = "", source = "Generated",
            width = 1080, height = 1920, generatedSeed = seed
        )
    }

    // ------------------------------------------------------------------ http

    private fun enc(v: String): String = URLEncoder.encode(v, "UTF-8")

    private fun open(url: String): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 30_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "LinkBin Wallpapers (Android)")
            setRequestProperty("Accept", "application/json,image/*,*/*")
        }

    private fun httpGetText(url: String): String {
        val conn = open(url)
        try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() } ?: ""
            if (code !in 200..299) throw IllegalStateException("HTTP $code")
            return text
        } finally {
            conn.disconnect()
        }
    }

    private fun httpGetBytes(url: String): ByteArray {
        val conn = open(url)
        try {
            if (conn.responseCode !in 200..299) throw IllegalStateException("HTTP ${conn.responseCode}")
            return conn.inputStream.use { it.readBytes() }
        } finally {
            conn.disconnect()
        }
    }

    // ---------------------------------------------------------------- bitmaps

    /** Decodes [bytes] sampled so neither side exceeds [maxDim]. */
    fun decodeSampled(bytes: ByteArray, maxDim: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (bounds.outWidth / sample > maxDim || bounds.outHeight / sample > maxDim) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
    }

    /** Full-size bitmap for [item]: generated render, local copy, or download. */
    suspend fun loadBitmap(ctx: Context, item: WallpaperItem, maxDim: Int = 2560): Bitmap? =
        withContext(Dispatchers.IO) {
            item.generatedSeed?.let { seed ->
                val w = min(1080, maxDim)
                return@withContext WallpaperArt.render(seed, w, w * 16 / 9)
            }
            item.localPath?.let { path ->
                val f = File(path)
                if (f.exists()) decodeSampled(f.readBytes(), maxDim)?.let { return@withContext it }
            }
            if (item.fullUrl.isNotBlank()) {
                runCatching { decodeSampled(httpGetBytes(item.fullUrl), maxDim) }.getOrNull()
                    ?.let { return@withContext it }
            }
            if (item.thumbUrl.isNotBlank() && item.thumbUrl != item.fullUrl) {
                runCatching { decodeSampled(httpGetBytes(item.thumbUrl), maxDim) }.getOrNull()
                    ?.let { return@withContext it }
            }
            null
        }

    /** Bitmap for a user-picked photo (photo picker Uri). */
    suspend fun loadUriBitmap(ctx: Context, uri: Uri, maxDim: Int = 2560): Bitmap? =
        withContext(Dispatchers.IO) {
            runCatching {
                val bytes = ctx.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: return@runCatching null
                decodeSampled(bytes, maxDim)
            }.getOrNull()
        }

    /**
     * Renders [src] fitted to [targetW]×[targetH] with the user's crop:
     * [zoom] ≥ 1, [panX]/[panY] in -1..1 across the overflow, then [blur]
     * 0..1 and [dim] 0..0.85 baked in, so what the preview shows is exactly
     * what gets set.
     */
    fun renderAdjusted(
        src: Bitmap, targetW: Int, targetH: Int,
        zoom: Float = 1f, panX: Float = 0f, panY: Float = 0f,
        blur: Float = 0f, dim: Float = 0f
    ): Bitmap {
        val out = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val baseScale = max(targetW.toFloat() / src.width, targetH.toFloat() / src.height)
        val scale = baseScale * zoom.coerceIn(1f, 4f)
        val drawnW = src.width * scale
        val drawnH = src.height * scale
        val overflowX = max(0f, drawnW - targetW)
        val overflowY = max(0f, drawnH - targetH)
        val left = -overflowX / 2f + panX.coerceIn(-1f, 1f) * overflowX / 2f
        val top = -overflowY / 2f + panY.coerceIn(-1f, 1f) * overflowY / 2f
        val matrix = Matrix().apply {
            postScale(scale, scale)
            postTranslate(left, top)
        }
        canvas.drawBitmap(src, matrix, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        var result = out
        if (blur > 0.01f) result = blurBitmap(result, blur)
        if (dim > 0.01f) {
            val c = Canvas(result)
            c.drawColor((dim.coerceIn(0f, 0.85f) * 255).toInt() shl 24)
        }
        return result
    }

    /** Smooth blur without RenderEffect (works from API 24): shrink, grow back. */
    fun blurBitmap(src: Bitmap, amount: Float): Bitmap {
        var current = src
        repeat(2) {
            val factor = (1f - amount.coerceIn(0f, 1f) * 0.94f).coerceAtLeast(0.03f)
            val smallW = max(8, (current.width * factor).toInt())
            val smallH = max(8, (current.height * factor).toInt())
            val small = Bitmap.createScaledBitmap(current, smallW, smallH, true)
            val grown = Bitmap.createScaledBitmap(small, src.width, src.height, true)
            if (small !== grown) small.recycle()
            if (current !== src && current !== grown) current.recycle()
            current = grown
        }
        return current
    }

    // ----------------------------------------------------------------- apply

    /** Best wallpaper size for this phone, capped so rendering stays light. */
    fun desiredSize(ctx: Context): Pair<Int, Int> {
        val wm = WallpaperManager.getInstance(ctx)
        var w = wm.desiredMinimumWidth
        var h = wm.desiredMinimumHeight
        if (w <= 0 || h <= 0) {
            val dm = ctx.resources.displayMetrics
            w = dm.widthPixels
            h = dm.heightPixels
        }
        // Some launchers ask for a wide scrolling canvas; keep the phone's
        // own aspect but never render beyond 1440×2560.
        val scale = min(1f, min(1440f / w, 2560f / h))
        return max(540, (w * scale).toInt()) to max(960, (h * scale).toInt())
    }

    /**
     * Sets [bitmap] as the Android wallpaper. [target] is home | lock | both
     * (FLAG_SYSTEM / FLAG_LOCK, both available since API 24 = minSdk).
     * Returns a user-ready message.
     */
    fun applyWallpaper(ctx: Context, bitmap: Bitmap, target: String): Result<String> {
        return try {
            val wm = WallpaperManager.getInstance(ctx)
            if (!wm.isWallpaperSupported) {
                return Result.failure(IllegalStateException("This phone does not support wallpapers."))
            }
            if (!wm.isSetWallpaperAllowed) {
                return Result.failure(
                    IllegalStateException("Wallpaper changes are blocked on this phone (work profile or admin policy).")
                )
            }
            val flags = when (target) {
                "home" -> WallpaperManager.FLAG_SYSTEM
                "lock" -> WallpaperManager.FLAG_LOCK
                else -> WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK
            }
            wm.setBitmap(bitmap, null as Rect?, true, flags)
            Result.success(
                when (target) {
                    "home" -> "Home screen wallpaper set"
                    "lock" -> "Lock screen wallpaper set"
                    else -> "Home + lock wallpaper set"
                }
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ------------------------------------------------------- gallery / files

    /** Downloads live inside the backed-up files folder (see WallpaperPrefs). */
    fun downloadsDir(ctx: Context): File =
        File(ctx.filesDir, "files/wallpapers").apply { mkdirs() }

    private fun safeName(item: WallpaperItem): String =
        item.id.replace(Regex("[^A-Za-z0-9._-]"), "_") + ".jpg"

    /** Keeps a local copy for the Downloads tab and offline auto-change. */
    fun cacheDownload(ctx: Context, item: WallpaperItem, bitmap: Bitmap): WallpaperItem {
        val file = File(downloadsDir(ctx), safeName(item))
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 92, it) }
        return item.copy(localPath = file.absolutePath)
    }

    fun listDownloads(ctx: Context): List<WallpaperItem> {
        val files = downloadsDir(ctx).listFiles { f -> f.isFile && f.name.endsWith(".jpg") }
            ?: return emptyList()
        return files.sortedByDescending { it.lastModified() }.map { f ->
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(f.absolutePath, bounds)
            WallpaperItem(
                id = "file-" + f.name.removeSuffix(".jpg"),
                title = f.name.removeSuffix(".jpg").replace('_', ' ').replace('-', ' '),
                thumbUrl = "", fullUrl = "",
                source = "Downloads",
                width = bounds.outWidth, height = bounds.outHeight,
                localPath = f.absolutePath
            )
        }
    }

    fun deleteDownload(item: WallpaperItem): Boolean =
        item.localPath?.let { runCatching { File(it).delete() }.getOrDefault(false) } ?: false

    /** Saves [bitmap] to Pictures/LinkBin Wallpapers in the gallery. */
    fun saveToGallery(ctx: Context, item: WallpaperItem, bitmap: Bitmap): Result<String> {
        return try {
            val name = "LinkBin-" + safeName(item)
            if (Build.VERSION.SDK_INT >= 29) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, name)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                    put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/LinkBin Wallpapers")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val uri = ctx.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: return Result.failure(IllegalStateException("Gallery refused the image."))
                ctx.contentResolver.openOutputStream(uri)?.use {
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 95, it)
                } ?: return Result.failure(IllegalStateException("Could not write to the gallery."))
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                ctx.contentResolver.update(uri, values, null, null)
            } else {
                @Suppress("DEPRECATION")
                val dir = File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
                    "LinkBin Wallpapers"
                ).apply { mkdirs() }
                val file = File(dir, name)
                file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 95, it) }
                MediaScannerConnection.scanFile(ctx, arrayOf(file.absolutePath), arrayOf("image/jpeg"), null)
            }
            Result.success("Saved to Pictures/LinkBin Wallpapers")
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /** Shares the wallpaper image through the system share sheet. */
    fun shareBitmap(ctx: Context, item: WallpaperItem, bitmap: Bitmap) {
        val dir = File(ctx.cacheDir, "wallpapers").apply { mkdirs() }
        val file = File(dir, safeName(item))
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 92, it) }
        val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/jpeg"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, item.title + " · via LinkBin Wallpapers")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        ctx.startActivity(Intent.createChooser(intent, "Share wallpaper").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        })
    }

    // ------------------------------------------------------------- auto pick

    /**
     * Chooses the next auto-change wallpaper from the configured source.
     * Always returns something: empty favourites/downloads fall back to
     * generated art, and category picks walk the feed page by page.
     */
    suspend fun pickAutoItem(ctx: Context, prefs: WallpaperPrefs): WallpaperItem {
        val avoid = prefs.autoLastId
        fun fresh(list: List<WallpaperItem>): WallpaperItem? =
            list.filter { it.id != avoid }.randomOrNull() ?: list.randomOrNull()

        return when (prefs.autoSource) {
            "favorites" -> fresh(prefs.favorites()) ?: randomGenerated()
            "downloads" -> fresh(listDownloads(ctx)) ?: fresh(prefs.favorites()) ?: randomGenerated()
            "generated" -> randomGenerated()
            else -> {
                val cat = category(prefs.autoCategory)
                val page = prefs.autoPage
                val feed = runCatching { fetchPage(cat, prefs.autoQuery, page) }.getOrNull()
                // Walk forward through the feed; wrap after a while so the
                // best pages come round again instead of drifting forever.
                prefs.autoPage = if (page >= 25) 1 else page + 1
                feed?.items?.let { fresh(it) } ?: randomGenerated()
            }
        }
    }
}
