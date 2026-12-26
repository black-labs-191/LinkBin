package com.blacklabs.linkbin.ui.explorer

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.os.Build
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.File
import java.util.zip.ZipFile

/**
 * Real app icons for app files shown in the explorer.
 *
 * A plain .apk (including an installed app's base.apk under /data/app) is read with
 * PackageManager.getPackageArchiveInfo + ApplicationInfo.loadIcon, exactly the icon the
 * launcher would show. Split bundles (.apks/.xapk/.apkm, and .zip bundles) carry no single
 * manifest, so their base/master APK entry is unpacked once into the cache folder and read
 * the same way. Folders that are an installed app's data/media/obb folder (named by package)
 * resolve through getApplicationIcon instead.
 *
 * Results (and misses) are cached by path + size + mtime, so scrolling a folder full of APKs
 * parses each archive once; replacing a file at the same path re-reads it. Every failure
 * returns null and the caller falls back to the generic themed file art.
 */
object ApkIcons {

    // Byte-bounded (KiB): a 192px icon is ~144 KiB, so this holds ~110
    // icons without letting a folder of APKs grow the heap without limit.
    private val cache = object : LruCache<String, ImageBitmap>(16 * 1024) {
        override fun sizeOf(key: String, value: ImageBitmap): Int =
            maxOf(1, value.width * value.height * 4 / 1024)
    }
    private val misses = LruCache<String, Boolean>(256)

    private val bundleExtensions = setOf("apks", "xapk", "apkm", "aab")
    // A plain .zip only counts as an app bundle when it carries a root
    // base/master APK; other zips keep their archive artwork.
    private val strictBundleExtensions = setOf("zip", "aab")
    private val packageName = Regex("[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z][a-zA-Z0-9_]*)+")

    /** True for files that should try to show the app's own icon. */
    fun isAppFile(file: File): Boolean =
        file.isFile && file.extension.lowercase() in bundleExtensions + "apk" + "zip"

    /**
     * The package an explorer folder belongs to, when it is an installed app's own folder
     * (Android/data/<pkg>, Android/media/<pkg>, Android/obb/<pkg>); null for plain folders.
     */
    fun packageOfFolder(file: File): String? {
        if (!file.isDirectory || !packageName.matches(file.name)) return null
        val parent = file.parentFile ?: return null
        val grand = parent.parentFile ?: return null
        val inAppArea = parent.name in setOf("data", "media", "obb") && grand.name == "Android"
        return if (inAppArea) file.name else null
    }

    private fun keyFor(file: File): String = "${file.path}|${file.length()}|${file.lastModified()}"

    /** Already-loaded icon for [file], without touching disk; null when not cached yet. */
    fun cached(file: File): ImageBitmap? = cache.get(keyFor(file))

    fun cachedPackage(pkg: String): ImageBitmap? = cache.get("pkg:$pkg")

    /** Blocking load; call off the UI thread. Null means "use the generic icon". */
    fun load(ctx: Context, file: File): ImageBitmap? {
        val key = keyFor(file)
        cache.get(key)?.let { return it }
        if (misses.get(key) == true) return null
        val icon = try {
            val apk = when (file.extension.lowercase()) {
                "apk" -> file
                in bundleExtensions, "zip" -> unpackBaseApk(ctx, file, key)
                else -> null
            }
            apk?.let { archiveIcon(ctx, it) }
        } catch (_: Exception) {
            null
        }
        if (icon != null) cache.put(key, icon) else misses.put(key, true)
        return icon
    }

    /** Blocking load of an installed app's launcher icon; call off the UI thread. */
    fun loadPackage(ctx: Context, pkg: String): ImageBitmap? {
        val key = "pkg:$pkg"
        cache.get(key)?.let { return it }
        if (misses.get(key) == true) return null
        val icon = try {
            render(ctx.packageManager.getApplicationIcon(pkg))
        } catch (_: Exception) {
            null
        }
        if (icon != null) cache.put(key, icon) else misses.put(key, true)
        return icon
    }

    private fun archiveIcon(ctx: Context, apk: File): ImageBitmap? {
        val pm = ctx.packageManager
        @Suppress("DEPRECATION")
        val info = (if (Build.VERSION.SDK_INT >= 33) {
            pm.getPackageArchiveInfo(apk.path, PackageManager.PackageInfoFlags.of(0L))
        } else {
            pm.getPackageArchiveInfo(apk.path, 0)
        }) ?: return null
        val app = info.applicationInfo ?: return null
        // Without these, loadIcon cannot find the archive's own resources.
        app.sourceDir = apk.path
        app.publicSourceDir = apk.path
        return render(app.loadIcon(pm))
    }

    /**
     * Unpacks the base APK out of a split bundle into the cache folder (once per file
     * version) so its manifest and icon can be read. Oversized entries are skipped.
     */
    private fun unpackBaseApk(ctx: Context, bundle: File, key: String): File? {
        val dir = File(ctx.cacheDir, "fx-apk-icons").apply { mkdirs() }
        val out = File(dir, key.hashCode().toUInt().toString(16) + ".apk")
        if (out.isFile && out.length() > 0L) return out
        ZipFile(bundle).use { zip ->
            val entries = zip.entries().toList().filter {
                !it.isDirectory && it.name.endsWith(".apk", ignoreCase = true)
            }
            val strict = bundle.extension.lowercase() in strictBundleExtensions
            val entry = entries.firstOrNull {
                val name = it.name.substringAfterLast('/').lowercase()
                name in setOf("base.apk", "master.apk") &&
                    (!strict || '/' !in it.name.trim('/'))
            } ?: if (strict) null else entries.maxByOrNull { it.size }
            if (entry == null || entry.size > 160L * 1024 * 1024) return null
            val tmp = File(dir, out.name + ".part")
            zip.getInputStream(entry).use { input ->
                tmp.outputStream().use { output -> input.copyTo(output) }
            }
            if (!tmp.renameTo(out)) {
                tmp.copyTo(out, overwrite = true)
                tmp.delete()
            }
        }
        return out.takeIf { it.isFile && it.length() > 0L }
    }

    /**
     * Renders an app icon the way the launcher shows it. An adaptive icon's
     * drawable is the full 108dp canvas; drawing it whole (the old code)
     * shrank the artwork to the centre ~66% with the background bleeding to
     * the edges, so APKs looked tiny next to folders. Adaptive icons are
     * therefore rendered large and centre-cropped to the 72dp mask region,
     * then clipped to an extra-round rect; legacy icons already fill their
     * bounds and are only clipped.
     */
    /** Shared with the associated-app icons in [FxArtwork] so both match the launcher look. */
    internal fun render(drawable: Drawable): ImageBitmap {
        val size = 192
        val adaptive = drawable is android.graphics.drawable.AdaptiveIconDrawable
        val canvasSize = if (adaptive) size * 3 / 2 else size
        val full = Bitmap.createBitmap(canvasSize, canvasSize, Bitmap.Config.ARGB_8888)
        drawable.setBounds(0, 0, canvasSize, canvasSize)
        drawable.draw(Canvas(full))
        val cropped = if (adaptive) {
            val inset = (canvasSize - size) / 2
            Bitmap.createBitmap(full, inset, inset, size, size)
        } else full
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val path = android.graphics.Path().apply {
            addRoundRect(
                android.graphics.RectF(0f, 0f, size.toFloat(), size.toFloat()),
                size * 0.22f, size * 0.22f, android.graphics.Path.Direction.CW
            )
        }
        canvas.clipPath(path)
        canvas.drawBitmap(cropped, 0f, 0f, android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG))
        return out.asImageBitmap()
    }
}
