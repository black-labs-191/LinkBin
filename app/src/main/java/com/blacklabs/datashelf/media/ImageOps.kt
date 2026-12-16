package com.blacklabs.datashelf.media

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/** Everything the photo editor can change. Values are -1..1 unless noted. */
data class ImageEdit(
    val rotate90: Int = 0,          // 0, 90, 180, 270
    val flipH: Boolean = false,
    val flipV: Boolean = false,
    val straighten: Float = 0f,     // degrees, -45..45
    val crop: RectF = RectF(0f, 0f, 1f, 1f),   // fraction of the rotated picture
    val brightness: Float = 0f,
    val contrast: Float = 0f,
    val saturation: Float = 0f,
    val warmth: Float = 0f,
    val tint: Float = 0f,
    val highlights: Float = 0f,
    val shadows: Float = 0f,
    val vignette: Float = 0f,       // 0..1
    val filter: String = "none"
)

data class FilterPreset(val key: String, val label: String)

val FilterPresets = listOf(
    FilterPreset("none", "Original"), FilterPreset("vivid", "Vivid"), FilterPreset("warm", "Warm"), FilterPreset("cool", "Cool"),
    FilterPreset("bw", "B&W"), FilterPreset("noir", "Noir"), FilterPreset("sepia", "Sepia"), FilterPreset("vintage", "Vintage"),
    FilterPreset("fade", "Fade"), FilterPreset("drama", "Drama"), FilterPreset("pop", "Pop"), FilterPreset("golden", "Golden"),
    FilterPreset("teal", "Teal & Orange"), FilterPreset("pastel", "Pastel"), FilterPreset("night", "Night"), FilterPreset("invert", "Invert")
)

object ImageOps {
    private fun scaleM(r: Float, g: Float, b: Float, off: Float = 0f) = ColorMatrix(floatArrayOf(
        r, 0f, 0f, 0f, off, 0f, g, 0f, 0f, off, 0f, 0f, b, 0f, off, 0f, 0f, 0f, 1f, 0f
    ))

    fun filterMatrix(key: String): ColorMatrix = when (key) {
        "vivid" -> ColorMatrix().apply { setSaturation(1.45f); postConcat(contrastM(0.12f)) }
        "warm" -> scaleM(1.10f, 1.02f, 0.88f, 6f)
        "cool" -> scaleM(0.90f, 1.0f, 1.12f, 4f)
        "bw" -> ColorMatrix().apply { setSaturation(0f) }
        "noir" -> ColorMatrix().apply { setSaturation(0f); postConcat(contrastM(0.35f)) }
        "sepia" -> ColorMatrix(floatArrayOf(
            0.393f, 0.769f, 0.189f, 0f, 0f, 0.349f, 0.686f, 0.168f, 0f, 0f, 0.272f, 0.534f, 0.131f, 0f, 0f, 0f, 0f, 0f, 1f, 0f
        ))
        "vintage" -> ColorMatrix().apply { setSaturation(0.7f); postConcat(scaleM(1.05f, 0.97f, 0.82f, 18f)); postConcat(contrastM(-0.1f)) }
        "fade" -> ColorMatrix().apply { setSaturation(0.8f); postConcat(contrastM(-0.25f)); postConcat(scaleM(1f, 1f, 1f, 14f)) }
        "drama" -> ColorMatrix().apply { setSaturation(0.85f); postConcat(contrastM(0.4f)) }
        "pop" -> ColorMatrix().apply { setSaturation(1.8f); postConcat(contrastM(0.2f)) }
        "golden" -> scaleM(1.12f, 1.04f, 0.78f, 10f)
        "teal" -> ColorMatrix(floatArrayOf(1.1f, 0f, 0f, 0f, 8f, 0f, 1.02f, 0.05f, 0f, 0f, 0f, 0.08f, 1.12f, 0f, -6f, 0f, 0f, 0f, 1f, 0f))
        "pastel" -> ColorMatrix().apply { setSaturation(0.65f); postConcat(contrastM(-0.2f)); postConcat(scaleM(1f, 1f, 1f, 22f)) }
        "night" -> scaleM(0.75f, 0.85f, 1.15f, -10f)
        "invert" -> ColorMatrix(floatArrayOf(-1f, 0f, 0f, 0f, 255f, 0f, -1f, 0f, 0f, 255f, 0f, 0f, -1f, 0f, 255f, 0f, 0f, 0f, 1f, 0f))
        else -> ColorMatrix()
    }

    private fun contrastM(c: Float): ColorMatrix {
        val s = 1f + c
        val t = (1f - s) * 127.5f
        return scaleM(s, s, s, t)
    }

    fun colorMatrix(e: ImageEdit): ColorMatrix {
        val m = ColorMatrix()
        m.postConcat(filterMatrix(e.filter))
        if (e.brightness != 0f) m.postConcat(scaleM(1f, 1f, 1f, e.brightness * 90f))
        if (e.contrast != 0f) m.postConcat(contrastM(e.contrast * 0.8f))
        if (e.saturation != 0f) m.postConcat(ColorMatrix().apply { setSaturation(1f + e.saturation) })
        if (e.warmth != 0f) m.postConcat(scaleM(1f + 0.12f * e.warmth, 1f, 1f - 0.12f * e.warmth, 0f))
        if (e.tint != 0f) m.postConcat(scaleM(1f, 1f + 0.1f * e.tint, 1f, 0f))
        if (e.highlights != 0f) m.postConcat(scaleM(1f + 0.18f * e.highlights, 1f + 0.18f * e.highlights, 1f + 0.18f * e.highlights, -20f * e.highlights))
        if (e.shadows != 0f) m.postConcat(scaleM(1f - 0.15f * e.shadows, 1f - 0.15f * e.shadows, 1f - 0.15f * e.shadows, 38f * e.shadows))
        return m
    }

    /** Applies rotation and flips (no colour). */
    fun geometry(src: Bitmap, e: ImageEdit): Bitmap {
        if (e.rotate90 == 0 && !e.flipH && !e.flipV && e.straighten == 0f) return src
        val m = Matrix()
        if (e.rotate90 != 0) m.postRotate(e.rotate90.toFloat())
        if (e.flipH || e.flipV) m.postScale(if (e.flipH) -1f else 1f, if (e.flipV) -1f else 1f)
        var out = Bitmap.createBitmap(src, 0, 0, src.width, src.height, m, true)
        if (e.straighten != 0f) {
            // rotate a little and zoom so no empty corners show
            val a = Math.toRadians(abs(e.straighten).toDouble())
            val w = out.width.toFloat(); val h = out.height.toFloat()
            val scale = (max(
                (w * cos(a) + h * sin(a)) / w,
                (w * sin(a) + h * cos(a)) / h
            )).toFloat()
            val r = Bitmap.createBitmap(out.width, out.height, Bitmap.Config.ARGB_8888)
            val c = Canvas(r)
            c.translate(w / 2f, h / 2f)
            c.rotate(e.straighten)
            c.scale(scale, scale)
            c.translate(-w / 2f, -h / 2f)
            c.drawBitmap(out, 0f, 0f, Paint(Paint.FILTER_BITMAP_FLAG))
            if (out !== src) out.recycle()
            out = r
        }
        return out
    }

    fun crop(src: Bitmap, r: RectF): Bitmap {
        if (r.left <= 0.001f && r.top <= 0.001f && r.right >= 0.999f && r.bottom >= 0.999f) return src
        val x = (r.left * src.width).toInt().coerceIn(0, src.width - 1)
        val y = (r.top * src.height).toInt().coerceIn(0, src.height - 1)
        val w = ((r.right - r.left) * src.width).toInt().coerceIn(1, src.width - x)
        val h = ((r.bottom - r.top) * src.height).toInt().coerceIn(1, src.height - y)
        return Bitmap.createBitmap(src, x, y, w, h)
    }

    fun color(src: Bitmap, e: ImageEdit): Bitmap {
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val p = Paint(Paint.FILTER_BITMAP_FLAG).apply { colorFilter = ColorMatrixColorFilter(colorMatrix(e)) }
        c.drawBitmap(src, 0f, 0f, p)
        if (e.vignette > 0f) {
            val cx = out.width / 2f; val cy = out.height / 2f
            val rad = max(cx, cy) * 1.25f
            val vp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(cx, cy, rad, intArrayOf(0x00000000, 0x00000000, ((e.vignette * 220).toInt() shl 24)), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
            }
            c.drawRect(0f, 0f, out.width.toFloat(), out.height.toFloat(), vp)
        }
        return out
    }

    /** Whole pipeline: geometry → crop → colour. */
    fun apply(src: Bitmap, e: ImageEdit): Bitmap {
        val g = geometry(src, e)
        val cr = crop(g, e.crop)
        val col = color(cr, e)
        if (cr !== g && cr !== src) cr.recycle()
        if (g !== src && g !== cr) g.recycle()
        return col
    }

    fun scaled(src: Bitmap, maxSide: Int): Bitmap {
        val s = maxSide.toFloat() / max(src.width, src.height)
        if (s >= 1f) return src
        return Bitmap.createScaledBitmap(src, (src.width * s).toInt().coerceAtLeast(1), (src.height * s).toInt().coerceAtLeast(1), true)
    }
}
