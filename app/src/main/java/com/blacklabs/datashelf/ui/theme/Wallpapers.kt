package com.blacklabs.datashelf.ui.theme

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.blacklabs.datashelf.data.Prefs
import java.io.File

data class WallpaperPreset(val key: String, val label: String, val colors: List<Long>, val dark: Boolean)

data class ThemePack(val label: String, val wallpaper: String, val accent: Long)

object Wallpapers {
    val presets = listOf(
        // LinkBin brand looks (cream + teal + orange, from the opening artwork)
        WallpaperPreset("linkbin", "LinkBin", listOf(0xFFD9F1EC, 0xFFF1F4F0, 0xFFF8F3EA), false),
        WallpaperPreset("linkbin_dark", "LinkBin Night", listOf(0xFF0B1624, 0xFF14303A), true),
        // light backgrounds (dark text)
        WallpaperPreset("mint", "Mint", listOf(0xFFEEF8F6), false),
        WallpaperPreset("paper", "Paper", listOf(0xFFF6F1E7), false),
        WallpaperPreset("rose", "Rose quartz", listOf(0xFFFFF1F5, 0xFFFFDDE8), false),
        WallpaperPreset("sand", "Desert sand", listOf(0xFFFBF3E4, 0xFFF1DDB5), false),
        WallpaperPreset("lavender", "Lavender mist", listOf(0xFFF3EEFF, 0xFFE0D3FF), false),
        WallpaperPreset("sky", "Sky light", listOf(0xFFEAF4FF, 0xFFCDE5FF), false),
        WallpaperPreset("sage", "Soft sage", listOf(0xFFEDF5EC, 0xFFD3E7D0), false),
        // dark backgrounds (light text); both gradient ends are dark enough for white text
        WallpaperPreset("ocean", "Ocean", listOf(0xFF0A2A52, 0xFF1B64A8), true),
        WallpaperPreset("sunset", "Ember", listOf(0xFF3D1508, 0xFFB8470F), true),
        WallpaperPreset("aurora", "Aurora", listOf(0xFF0B2A3A, 0xFF4B35A8), true),
        WallpaperPreset("forest", "Forest", listOf(0xFF06241A, 0xFF176B45), true),
        WallpaperPreset("midnight", "Midnight", listOf(0xFF0C1B2E, 0xFF15324F), true),
        WallpaperPreset("royal", "Royal purple", listOf(0xFF1A0B3B, 0xFF5B2DBA), true),
        WallpaperPreset("crimson", "Crimson night", listOf(0xFF2B0610, 0xFF9B1B30), true),
        WallpaperPreset("teal", "Teal glow", listOf(0xFF04282A, 0xFF0F7C7A), true),
        WallpaperPreset("graphite", "Graphite", listOf(0xFF15171C, 0xFF2D323B), true),
        WallpaperPreset("neon", "Neon city", listOf(0xFF0A0F2C, 0xFF6B21A8), true),
        WallpaperPreset("amoled", "AMOLED", listOf(0xFF000000), true)
    )

    /** Ready-made looks: a wallpaper plus a matching accent colour. */
    val packs = listOf(
        ThemePack("LinkBin", "linkbin", 0xFF12857A),
        ThemePack("LinkBin Night", "linkbin_dark", 0xFF3FC4B2),
        ThemePack("Fresh Mint", "mint", 0xFF0B7A75),
        ThemePack("Sky Light", "sky", 0xFF1E6BD6),
        ThemePack("Soft Sage", "sage", 0xFF2B9348),
        ThemePack("Rose Quartz", "rose", 0xFFD6336C),
        ThemePack("Desert Sand", "sand", 0xFFB7791F),
        ThemePack("Lavender Mist", "lavender", 0xFF6C47E0),
        ThemePack("Paper Ink", "paper", 0xFF3A4A5C),
        ThemePack("Ocean Glass", "ocean", 0xFF2E9BFF),
        ThemePack("Ember Night", "sunset", 0xFFFF8A3D),
        ThemePack("Aurora", "aurora", 0xFF8B6BFF),
        ThemePack("Deep Forest", "forest", 0xFF3DD68C),
        ThemePack("Midnight Neon", "midnight", 0xFF2EC4B6),
        ThemePack("Royal Purple", "royal", 0xFFB48CFF),
        ThemePack("Crimson Night", "crimson", 0xFFFF6B7F),
        ThemePack("Teal Glow", "teal", 0xFF4FE3D0),
        ThemePack("Graphite Pro", "graphite", 0xFF7EE3B5),
        ThemePack("Neon City", "neon", 0xFFE75CFF),
        ThemePack("AMOLED Black", "amoled", 0xFF38BDF8)
    )

    fun brush(p: WallpaperPreset): Brush =
        if (p.colors.size == 1) SolidColor(Color(p.colors[0])) else Brush.linearGradient(p.colors.map { Color(it) })

    /** True when the wallpaper is dark, so the whole UI switches to light text. */
    fun isDark(prefs: Prefs): Boolean = when (prefs.wallpaper) {
        "theme", "linkbin" -> ThemeEngine.byId(prefs.themeId).dark
        "color" -> prefs.wallpaperLum < 0.5f
        "photo" -> prefs.wallpaperLum * (1f - prefs.wallpaperDim) < 0.5f
        else -> presets.firstOrNull { it.key == prefs.wallpaper }?.dark ?: false
    }

    fun isAmoled(prefs: Prefs) = prefs.wallpaper == "amoled"

    /** The LinkBin brand looks use a hand-tuned teal / orange / navy palette. */
    fun isBrand(prefs: Prefs) = prefs.wallpaper == "linkbin_dark"

    fun luminance(argb: Long): Float {
        val r = ((argb shr 16) and 0xFF) / 255f
        val g = ((argb shr 8) and 0xFF) / 255f
        val b = (argb and 0xFF) / 255f
        return 0.299f * r + 0.587f * g + 0.114f * b
    }

    private fun file(ctx: Context) = File(ctx.filesDir, "wallpaper.jpg")

    /** Copies a gallery picture into the app (scaled down) and measures how bright it is. */
    fun importPhoto(ctx: Context, uri: Uri): Float? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (bounds.outWidth / sample > 1600 || bounds.outHeight / sample > 2400) sample *= 2
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            val bmp = ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) } ?: return null
            file(ctx).outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 88, it) }
            val small = Bitmap.createScaledBitmap(bmp, 16, 16, true)
            var sum = 0f
            for (x in 0 until 16) for (y in 0 until 16) {
                val c = small.getPixel(x, y)
                sum += luminance(0xFF000000L or (c.toLong() and 0xFFFFFF))
            }
            sum / 256f
        } catch (e: Exception) { null }
    }

    @Composable
    fun Background(prefs: Prefs) {
        val ctx = LocalContext.current
        Box(Modifier.fillMaxSize()) {
            when (prefs.wallpaper) {
                "theme", "linkbin" -> ThemeBackground(LocalLook.current)
                "color" -> Box(Modifier.fillMaxSize().background(Color(prefs.wallpaperColor)))
                "photo" -> {
                    val f = file(ctx)
                    if (f.exists()) {
                        AsyncImage(
                            model = ImageRequest.Builder(ctx).data(f).memoryCacheKey("wp${prefs.wallpaperVersion}").build(),
                            contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()
                        )
                        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = prefs.wallpaperDim)))
                    } else ThemeBackground(LocalLook.current)
                }
                else -> {
                    val p = presets.firstOrNull { it.key == prefs.wallpaper } ?: presets[0]
                    Box(Modifier.fillMaxSize().background(brush(p)))
                }
            }
        }
    }
}


/** Theme page background: soft gradient with glowing colour blobs (stars on dark looks). */
@Composable
fun ThemeBackground(spec: ThemeSpec, modifier: Modifier = Modifier.fillMaxSize()) {
    androidx.compose.foundation.Canvas(modifier) {
        drawRect(Brush.linearGradient(spec.bg, start = androidx.compose.ui.geometry.Offset.Zero, end = androidx.compose.ui.geometry.Offset(size.width, size.height)))
        spec.design?.let { drawPattern(spec, it); return@Canvas }
        val w = size.width; val h = size.height
        val blobA = if (spec.dark) 0.22f else 0.30f
        drawCircle(
            Brush.radialGradient(listOf(spec.accent.copy(alpha = blobA), Color.Transparent), androidx.compose.ui.geometry.Offset(w * 0.1f, h * 0.08f), w * 0.75f),
            w * 0.75f, androidx.compose.ui.geometry.Offset(w * 0.1f, h * 0.08f)
        )
        drawCircle(
            Brush.radialGradient(listOf(spec.accent2.copy(alpha = blobA * 0.8f), Color.Transparent), androidx.compose.ui.geometry.Offset(w * 0.95f, h * 0.55f), w * 0.7f),
            w * 0.7f, androidx.compose.ui.geometry.Offset(w * 0.95f, h * 0.55f)
        )
        if (spec.style != LookStyle.MONO && spec.style != LookStyle.GRAPHITE && spec.style != LookStyle.AMOLED) {
            drawCircle(
                Brush.radialGradient(listOf(spec.cat(Cat.MEDIA).copy(alpha = blobA * 0.55f), Color.Transparent), androidx.compose.ui.geometry.Offset(w * 0.2f, h * 0.95f), w * 0.6f),
                w * 0.6f, androidx.compose.ui.geometry.Offset(w * 0.2f, h * 0.95f)
            )
        }
        if (spec.dark && spec.glow) {
            for (i in 0 until 60) {
                val x = ((i * 0.6180339f) % 1f) * w
                val y = ((i * 0.381966f + 0.05f) % 1f) * h
                drawCircle(Color.White.copy(alpha = 0.10f + (i % 4) * 0.06f), (0.6f + (i % 3) * 0.5f) * density, androidx.compose.ui.geometry.Offset(x, y))
            }
        }
    }
}
