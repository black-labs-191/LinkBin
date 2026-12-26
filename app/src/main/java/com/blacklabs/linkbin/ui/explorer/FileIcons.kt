package com.blacklabs.linkbin.ui.explorer

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.pdf.PdfRenderer
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.ParcelFileDescriptor
import android.util.LruCache
import android.webkit.MimeTypeMap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.exifinterface.media.ExifInterface
import java.io.File
import kotlin.math.max
import kotlin.math.min

/**
 * Genuine per-file artwork for the explorer, ZArchiver style:
 *
 *  - photos decode a sampled, EXIF-corrected thumbnail of the file itself;
 *  - videos grab a real frame (scaled by the retriever, never a full-res
 *    decode); audio uses its embedded cover art when it has one;
 *  - PDFs render their first page;
 *  - every other type asks Android which app opens it (MimeTypeMap +
 *    ACTION_VIEW resolution) and shows that app's real icon.
 *
 * APK / split-bundle icons live in [ApkIcons]. Anything that cannot be read
 * returns null and the caller draws the layered type artwork instead.
 *
 * All decoding is blocking and must run off the UI thread. Results and
 * misses are cached in a byte-bounded LRU keyed by path + size + mtime, so
 * fast scrolling reuses bitmaps and never re-decodes a file it has seen;
 * replacing a file at the same path invalidates its entry. Associated-app
 * icons are cached per extension, so a folder of 500 documents resolves
 * the handler once. Striped locks stop duplicate work when several rows
 * for the same file compose at once.
 */
object FxArtwork {

    /** Edge of every cached bitmap; covers the largest row/grid slot at 3x. */
    private const val EDGE = 192

    private val cache = object : LruCache<String, ImageBitmap>(24 * 1024) { // KiB
        override fun sizeOf(key: String, value: ImageBitmap): Int =
            max(1, value.width * value.height * 4 / 1024)
    }
    private val misses = LruCache<String, Boolean>(512)
    private val locks = Array(16) { Any() }

    private val imageExts = setOf(
        "jpg", "jpeg", "png", "gif", "webp", "bmp", "heic", "heif", "avif"
    )
    private val videoExts = setOf(
        "mp4", "mkv", "avi", "mov", "webm", "3gp", "3gpp", "ts", "m4v", "mpg", "mpeg", "wmv", "flv"
    )
    private val audioExts = setOf(
        "mp3", "wav", "m4a", "aac", "ogg", "flac", "opus", "amr", "wma", "aiff", "mid", "midi"
    )

    enum class Preview { IMAGE, VIDEO, AUDIO, PDF, NONE }

    fun previewOf(file: File): Preview = when (file.extension.lowercase()) {
        in imageExts -> Preview.IMAGE
        in videoExts -> Preview.VIDEO
        in audioExts -> Preview.AUDIO
        "pdf" -> Preview.PDF
        else -> Preview.NONE
    }

    private fun keyFor(file: File): String =
        "f:${file.path}|${file.length()}|${file.lastModified()}"

    private fun lockFor(key: String): Any = locks[(key.hashCode() and Int.MAX_VALUE) % locks.size]

    /** Already-loaded preview for [file], without touching disk. */
    fun cached(file: File): ImageBitmap? = cache.get(keyFor(file))

    /** Already-resolved associated-app icon for [ext], without querying Android. */
    fun cachedAssociated(ext: String): ImageBitmap? = cache.get("app:${ext.lowercase()}")

    /** Blocking preview load; call off the UI thread. Null = draw type artwork. */
    fun loadPreview(file: File): ImageBitmap? {
        val key = keyFor(file)
        cache.get(key)?.let { return it }
        if (misses.get(key) == true) return null
        synchronized(lockFor(key)) {
            cache.get(key)?.let { return it }
            if (misses.get(key) == true) return null
            val bmp = try {
                when (previewOf(file)) {
                    Preview.IMAGE -> imageThumb(file)
                    Preview.VIDEO -> videoThumb(file)
                    Preview.AUDIO -> audioArt(file)
                    Preview.PDF -> pdfThumb(file)
                    Preview.NONE -> null
                }
            } catch (_: Exception) {
                null
            } catch (_: OutOfMemoryError) {
                null
            }
            val image = bmp?.asImageBitmap()
            if (image != null) cache.put(key, image) else misses.put(key, true)
            return image
        }
    }

    /**
     * The real icon of the app Android would open this type with, or null
     * when nothing (visible) handles it, the handler is LinkBin itself, or
     * only the system chooser answers. Blocking; call off the UI thread.
     */
    fun loadAssociated(ctx: Context, ext: String): ImageBitmap? {
        val clean = ext.lowercase()
        if (clean.isBlank()) return null
        val key = "app:$clean"
        cache.get(key)?.let { return it }
        if (misses.get(key) == true) return null
        synchronized(lockFor(key)) {
            cache.get(key)?.let { return it }
            if (misses.get(key) == true) return null
            val icon = try {
                associatedIcon(ctx, clean)
            } catch (_: Exception) {
                null
            }
            if (icon != null) cache.put(key, icon) else misses.put(key, true)
            return icon
        }
    }

    private fun associatedIcon(ctx: Context, ext: String): ImageBitmap? {
        val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
            ?: extraMimes[ext]
            ?: return null
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(Uri.parse("content://linkbin.preview/file.$ext"), mime)
            .addCategory(Intent.CATEGORY_DEFAULT)
        val pm = ctx.packageManager
        @Suppress("DEPRECATION")
        val handlers = if (Build.VERSION.SDK_INT >= 33) {
            pm.queryIntentActivities(
                intent,
                android.content.pm.PackageManager.ResolveInfoFlags.of(
                    android.content.pm.PackageManager.MATCH_DEFAULT_ONLY.toLong()
                )
            )
        } else {
            pm.queryIntentActivities(intent, android.content.pm.PackageManager.MATCH_DEFAULT_ONLY)
        }
        val handler = handlers.firstOrNull { info ->
            val pkg = info.activityInfo?.packageName ?: return@firstOrNull false
            pkg != ctx.packageName && pkg != "android" &&
                !info.activityInfo.name.contains("Resolver", ignoreCase = true)
        } ?: return null
        return ApkIcons.render(handler.loadIcon(pm))
    }

    /** Types MimeTypeMap commonly misses but installed apps do handle. */
    private val extraMimes = mapOf(
        "md" to "text/markdown", "markdown" to "text/markdown",
        "7z" to "application/x-7z-compressed", "rar" to "application/x-rar-compressed",
        "tar" to "application/x-tar", "gz" to "application/gzip",
        "xz" to "application/x-xz", "bz2" to "application/x-bzip2",
        "epub" to "application/epub+zip", "mobi" to "application/x-mobipocket-ebook",
        "azw3" to "application/vnd.amazon.ebook",
        "json" to "application/json", "xml" to "text/xml",
        "kt" to "text/x-kotlin", "java" to "text/x-java-source",
        "py" to "text/x-python", "js" to "text/javascript", "ts" to "text/typescript",
        "sh" to "application/x-sh", "sql" to "application/sql",
        "csv" to "text/csv", "ics" to "text/calendar", "vcf" to "text/x-vcard",
        "torrent" to "application/x-bittorrent",
        "iso" to "application/x-iso9660-image",
        "ttf" to "font/ttf", "otf" to "font/otf", "woff" to "font/woff", "woff2" to "font/woff2",
        "srt" to "application/x-subrip", "vtt" to "text/vtt",
        "psd" to "image/vnd.adobe.photoshop", "ai" to "application/pdf",
        "svg" to "image/svg+xml", "db" to "application/x-sqlite3",
        "sqlite" to "application/x-sqlite3"
    )

    // -----------------------------------------------------------------------------------------
    // Thumbnail decoders. Each returns a bitmap no larger than ~EDGE on its
    // long side (PDF pages keep their aspect); the UI centre-crops to the slot.
    // -----------------------------------------------------------------------------------------

    private fun imageThumb(file: File): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        var bmp = BitmapFactory.decodeFile(file.path, opts) ?: return null
        bmp = applyExif(file, bmp)
        return squareCrop(bmp)
    }

    private fun applyExif(file: File, bmp: Bitmap): Bitmap {
        val exif = try {
            ExifInterface(file.path)
        } catch (_: Exception) {
            return bmp
        }
        val matrix = Matrix()
        when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> { matrix.postRotate(90f); matrix.postScale(-1f, 1f) }
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_TRANSVERSE -> { matrix.postRotate(270f); matrix.postScale(-1f, 1f) }
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            else -> return bmp
        }
        return try {
            Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, matrix, true)
        } catch (_: Exception) {
            bmp
        }
    }

    private fun videoThumb(file: File): Bitmap? {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(file.path)
            val durationMs = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            // A frame a little way in beats a black/fade-in first frame.
            val candidates = listOf(
                min(1_000L, durationMs / 10),
                0L,
                durationMs / 2
            ).distinct()
            val srcW = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.toIntOrNull() ?: EDGE
            val srcH = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull() ?: EDGE
            val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                ?.toIntOrNull() ?: 0
            val (frameW, frameH) = if (rotation == 90 || rotation == 270) srcH to srcW else srcW to srcH
            // Ask the retriever for a frame already near slot size (aspect
            // kept, covering EDGE) instead of decoding a full-res frame.
            val scale = EDGE.toFloat() / max(1, min(frameW, frameH))
            val wantW = max(1, (frameW * scale).toInt()).coerceAtMost(EDGE * 2)
            val wantH = max(1, (frameH * scale).toInt()).coerceAtMost(EDGE * 2)
            for (atMs in candidates) {
                val frame = try {
                    if (Build.VERSION.SDK_INT >= 27) {
                        retriever.getScaledFrameAtTime(
                            atMs * 1000, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, wantW, wantH
                        )
                    } else {
                        retriever.getFrameAtTime(
                            atMs * 1000, MediaMetadataRetriever.OPTION_CLOSEST_SYNC
                        )
                    }
                } catch (_: Exception) {
                    null
                }
                if (frame != null) return squareCrop(frame)
            }
            return null
        } finally {
            if (Build.VERSION.SDK_INT >= 29) try {
                retriever.release()
            } catch (_: Exception) {
            }
        }
    }

    private fun audioArt(file: File): Bitmap? {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(file.path)
            val art = retriever.embeddedPicture ?: return null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(art, 0, art.size, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight)
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val bmp = BitmapFactory.decodeByteArray(art, 0, art.size, opts) ?: return null
            return squareCrop(bmp)
        } finally {
            if (Build.VERSION.SDK_INT >= 29) try {
                retriever.release()
            } catch (_: Exception) {
            }
        }
    }

    private fun pdfThumb(file: File): Bitmap? {
        val fd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
        try {
            val renderer = PdfRenderer(fd)
            try {
                if (renderer.pageCount == 0) return null
                val page = renderer.openPage(0)
                try {
                    if (page.width <= 0 || page.height <= 0) return null
                    val scale = EDGE.toFloat() / max(page.width, page.height)
                    val w = max(1, (page.width * scale).toInt())
                    val h = max(1, (page.height * scale).toInt())
                    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                    val canvas = Canvas(bmp)
                    canvas.drawColor(android.graphics.Color.WHITE)
                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    return bmp
                } finally {
                    page.close()
                }
            } finally {
                renderer.close()
            }
        } finally {
            try {
                fd.close()
            } catch (_: Exception) {
            }
        }
    }

    /** Power-of-two sample so the smaller side still covers [EDGE] when possible. */
    private fun sampleSize(width: Int, height: Int): Int {
        var sample = 1
        while (width / (sample * 2) >= EDGE && height / (sample * 2) >= EDGE) sample *= 2
        // Very wide/tall images: also cap the long side so one panorama
        // cannot allocate tens of megabytes for a 192px slot.
        while (max(width, height) / sample > EDGE * 4) sample *= 2
        return sample
    }

    /** Centre-crop to a square and scale to exactly [EDGE], recycling nothing the caller owns. */
    private fun squareCrop(src: Bitmap): Bitmap {
        val side = min(src.width, src.height)
        if (side <= 0) return src
        val x = (src.width - side) / 2
        val y = (src.height - side) / 2
        val cropped = if (x == 0 && y == 0 && side == src.width && side == src.height) src
            else Bitmap.createBitmap(src, x, y, side, side)
        if (cropped.width == EDGE) return cropped
        val scaled = Bitmap.createBitmap(EDGE, EDGE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(scaled)
        canvas.drawBitmap(
            cropped, null,
            android.graphics.Rect(0, 0, EDGE, EDGE),
            Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
        )
        return scaled
    }
}
