package com.blacklabs.linkbin.media

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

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
    val warmth: Float = 0f,         // temperature
    val tint: Float = 0f,
    val highlights: Float = 0f,
    val shadows: Float = 0f,
    val vignette: Float = 0f,       // 0..1
    val filter: String = "none",
    val filterIntensity: Float = 1f, // 0..1 blend of the filter matrix toward identity
    val exposure: Float = 0f,       // multiplicative gain, -1..1
    val fade: Float = 0f,           // 0..1 lifted blacks / washed look
    val sharpness: Float = 0f,      // 0..1 unsharp convolution
    val blur: Float = 0f,           // 0..1 box blur (downsampled)
    val grain: Float = 0f,          // 0..1 film grain
    val resizeMaxSide: Int = 0,     // 0 = original size, else cap the long side
    val frameWidth: Float = 0f,     // border thickness as fraction of the short side, 0..0.2
    val frameColor: Int = 0xFFFFFFFF.toInt(),
    val bgPad: Float = 0f,          // padded canvas around the picture, fraction of short side
    val bgColor: Int = 0xFF000000.toInt(),
    val bgBlur: Boolean = false     // pad with a blurred, stretched copy instead of a flat colour
)

data class FilterPreset(val key: String, val label: String)

val FilterPresets = listOf(
    FilterPreset("none", "Original"), FilterPreset("vivid", "Vivid"), FilterPreset("warm", "Warm"), FilterPreset("cool", "Cool"),
    FilterPreset("bw", "B&W"), FilterPreset("noir", "Noir"), FilterPreset("sepia", "Sepia"), FilterPreset("vintage", "Vintage"),
    FilterPreset("fade", "Fade"), FilterPreset("drama", "Drama"), FilterPreset("pop", "Pop"), FilterPreset("golden", "Golden"),
    FilterPreset("teal", "Teal & Orange"), FilterPreset("pastel", "Pastel"), FilterPreset("night", "Night"), FilterPreset("invert", "Invert"),
    FilterPreset("chrome", "Chrome"), FilterPreset("mono", "Mono"), FilterPreset("rose", "Rose"), FilterPreset("forest", "Forest"),
    FilterPreset("sunset", "Sunset"), FilterPreset("ice", "Ice"), FilterPreset("film", "Film"), FilterPreset("matte", "Matte")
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
        "chrome" -> ColorMatrix().apply { setSaturation(1.25f); postConcat(contrastM(0.28f)); postConcat(scaleM(0.98f, 1.0f, 1.06f, -6f)) }
        "mono" -> ColorMatrix().apply { setSaturation(0f); postConcat(scaleM(1.02f, 1.0f, 0.96f, 4f)) }
        "rose" -> scaleM(1.12f, 0.94f, 1.02f, 10f)
        "forest" -> ColorMatrix().apply { setSaturation(1.15f); postConcat(scaleM(0.92f, 1.08f, 0.94f, -4f)) }
        "sunset" -> scaleM(1.16f, 0.98f, 0.80f, 8f)
        "ice" -> ColorMatrix().apply { setSaturation(0.85f); postConcat(scaleM(0.90f, 1.02f, 1.18f, 12f)) }
        "film" -> ColorMatrix().apply { setSaturation(0.82f); postConcat(contrastM(0.08f)); postConcat(scaleM(1.04f, 1.0f, 0.90f, 10f)) }
        "matte" -> ColorMatrix().apply { setSaturation(0.9f); postConcat(contrastM(-0.18f)); postConcat(scaleM(1f, 1f, 1f, 20f)) }
        else -> ColorMatrix()
    }

    private fun contrastM(c: Float): ColorMatrix {
        val s = 1f + c
        val t = (1f - s) * 127.5f
        return scaleM(s, s, s, t)
    }

    /** Filter matrix blended toward identity by [intensity] (0 = no filter, 1 = full). */
    fun blendedFilter(key: String, intensity: Float): ColorMatrix {
        val f = filterMatrix(key).array
        val k = intensity.coerceIn(0f, 1f)
        if (k >= 0.999f) return ColorMatrix(f)
        val out = FloatArray(20)
        for (i in 0 until 20) {
            val ident = if (i % 6 == 0) 1f else 0f   // diagonal of a 4x5 matrix: 0,6,12,18
            out[i] = ident + (f[i] - ident) * k
        }
        return ColorMatrix(out)
    }

    fun colorMatrix(e: ImageEdit): ColorMatrix {
        val m = ColorMatrix()
        m.postConcat(blendedFilter(e.filter, e.filterIntensity))
        if (e.exposure != 0f) { val g = Math.pow(2.0, e.exposure.toDouble()).toFloat(); m.postConcat(scaleM(g, g, g, 0f)) }
        if (e.brightness != 0f) m.postConcat(scaleM(1f, 1f, 1f, e.brightness * 90f))
        if (e.contrast != 0f) m.postConcat(contrastM(e.contrast * 0.8f))
        if (e.saturation != 0f) m.postConcat(ColorMatrix().apply { setSaturation(1f + e.saturation) })
        if (e.warmth != 0f) m.postConcat(scaleM(1f + 0.12f * e.warmth, 1f, 1f - 0.12f * e.warmth, 0f))
        if (e.tint != 0f) m.postConcat(scaleM(1f - 0.05f * e.tint, 1f + 0.1f * e.tint, 1f - 0.05f * e.tint, 0f))
        if (e.highlights != 0f) m.postConcat(scaleM(1f + 0.18f * e.highlights, 1f + 0.18f * e.highlights, 1f + 0.18f * e.highlights, -20f * e.highlights))
        if (e.shadows != 0f) m.postConcat(scaleM(1f - 0.15f * e.shadows, 1f - 0.15f * e.shadows, 1f - 0.15f * e.shadows, 38f * e.shadows))
        if (e.fade > 0f) m.postConcat(scaleM(1f - 0.25f * e.fade, 1f - 0.25f * e.fade, 1f - 0.25f * e.fade, 42f * e.fade))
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
        var out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val p = Paint(Paint.FILTER_BITMAP_FLAG).apply { colorFilter = ColorMatrixColorFilter(colorMatrix(e)) }
        c.drawBitmap(src, 0f, 0f, p)
        if (e.blur > 0f) { val b = boxBlur(out, e.blur); if (b !== out) { out.recycle(); out = b } }
        if (e.sharpness > 0f) { val s = sharpen(out, e.sharpness); if (s !== out) { out.recycle(); out = s } }
        if (e.grain > 0f) addGrain(out, e.grain)
        if (e.vignette > 0f) {
            val cc = Canvas(out)
            val cx = out.width / 2f; val cy = out.height / 2f
            val rad = max(cx, cy) * 1.25f
            val vp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(cx, cy, rad, intArrayOf(0x00000000, 0x00000000, ((e.vignette * 220).toInt() shl 24)), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
            }
            cc.drawRect(0f, 0f, out.width.toFloat(), out.height.toFloat(), vp)
        }
        return out
    }

    /** Cheap blur: shrink hard, then scale back up with filtering. [amount] 0..1. */
    fun boxBlur(src: Bitmap, amount: Float): Bitmap {
        val f = (1f - amount.coerceIn(0f, 1f) * 0.94f).coerceAtLeast(0.02f)
        val w = max(1, (src.width * f).toInt()); val h = max(1, (src.height * f).toInt())
        if (w == src.width && h == src.height) return src
        val small = Bitmap.createScaledBitmap(src, w, h, true)
        val out = Bitmap.createScaledBitmap(small, src.width, src.height, true)
        if (small !== src && small !== out) small.recycle()
        return out
    }

    /** 3x3 sharpen convolution. [amount] 0..1. Works on a copy; safe for large bitmaps row by row. */
    fun sharpen(src: Bitmap, amount: Float): Bitmap {
        val w = src.width; val h = src.height
        if (w < 3 || h < 3) return src
        val k = amount.coerceIn(0f, 1f) * 1.2f
        val px = IntArray(w * h); src.getPixels(px, 0, w, 0, 0, w, h)
        val outPx = px.copyOf()
        for (y in 1 until h - 1) {
            var i = y * w + 1
            for (x in 1 until w - 1) {
                val c = px[i]
                var r = ((c shr 16) and 0xFF) * (1f + 4f * k)
                var g = ((c shr 8) and 0xFF) * (1f + 4f * k)
                var b = (c and 0xFF) * (1f + 4f * k)
                for (n in intArrayOf(px[i - 1], px[i + 1], px[i - w], px[i + w])) {
                    r -= ((n shr 16) and 0xFF) * k; g -= ((n shr 8) and 0xFF) * k; b -= (n and 0xFF) * k
                }
                outPx[i] = (c and 0xFF000000.toInt()) or
                    (r.toInt().coerceIn(0, 255) shl 16) or (g.toInt().coerceIn(0, 255) shl 8) or b.toInt().coerceIn(0, 255)
                i++
            }
        }
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(outPx, 0, w, 0, 0, w, h)
        return out
    }

    /** Adds monochrome film grain in place. [amount] 0..1. */
    fun addGrain(bmp: Bitmap, amount: Float) {
        val w = bmp.width; val h = bmp.height
        val px = IntArray(w * h); bmp.getPixels(px, 0, w, 0, 0, w, h)
        val rnd = Random(1234567)
        val amp = amount.coerceIn(0f, 1f) * 46f
        for (i in px.indices) {
            val n = ((rnd.nextFloat() - 0.5f) * 2f * amp).toInt()
            if (n == 0) continue
            val c = px[i]
            val r = (((c shr 16) and 0xFF) + n).coerceIn(0, 255)
            val g = (((c shr 8) and 0xFF) + n).coerceIn(0, 255)
            val b = ((c and 0xFF) + n).coerceIn(0, 255)
            px[i] = (c and 0xFF000000.toInt()) or (r shl 16) or (g shl 8) or b
        }
        bmp.setPixels(px, 0, w, 0, 0, w, h)
    }

    /** Pixelated copy (mosaic). [blocks] = number of blocks across the width. */
    fun pixelate(src: Bitmap, blocks: Int): Bitmap {
        val bw = blocks.coerceIn(4, 400)
        val bh = max(1, (bw.toFloat() * src.height / src.width).toInt())
        val small = Bitmap.createScaledBitmap(src, bw, bh, true)
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        c.drawBitmap(small, Rect(0, 0, bw, bh), Rect(0, 0, src.width, src.height), Paint())  // no filtering = hard blocks
        if (small !== src) small.recycle()
        return out
    }

    /** Border / frame around the picture plus optional padded background canvas. */
    fun frameAndPad(src: Bitmap, e: ImageEdit): Bitmap {
        val short = min(src.width, src.height).toFloat()
        val pad = (e.bgPad.coerceIn(0f, 0.6f) * short).toInt()
        val frame = (e.frameWidth.coerceIn(0f, 0.2f) * short).toInt()
        if (pad == 0 && frame == 0) return src
        val w = src.width + (pad + frame) * 2; val h = src.height + (pad + frame) * 2
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        if (pad > 0 && e.bgBlur) {
            val blurred = boxBlur(scaled(src, 240), 0.9f)
            c.drawBitmap(blurred, Rect(0, 0, blurred.width, blurred.height), Rect(0, 0, w, h), Paint(Paint.FILTER_BITMAP_FLAG))
            c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), Paint().apply { color = 0x33000000 })
            if (blurred !== src) blurred.recycle()
        } else {
            c.drawColor(if (pad > 0) e.bgColor else e.frameColor)
        }
        if (frame > 0) {
            val fp = Paint().apply { color = e.frameColor }
            c.drawRect(pad.toFloat(), pad.toFloat(), (w - pad).toFloat(), (h - pad).toFloat(), fp)
        }
        c.drawBitmap(src, (pad + frame).toFloat(), (pad + frame).toFloat(), Paint(Paint.FILTER_BITMAP_FLAG))
        return out
    }

    /** Whole pipeline: geometry → crop → colour → frame/pad → resize cap. */
    fun apply(src: Bitmap, e: ImageEdit): Bitmap {
        val g = geometry(src, e)
        val cr = crop(g, e.crop)
        val col = color(cr, e)
        if (cr !== g && cr !== src) cr.recycle()
        if (g !== src && g !== cr) g.recycle()
        val framed = frameAndPad(col, e)
        if (framed !== col) col.recycle()
        if (e.resizeMaxSide > 0 && max(framed.width, framed.height) > e.resizeMaxSide) {
            val s = scaled(framed, e.resizeMaxSide)
            if (s !== framed) framed.recycle()
            return s
        }
        return framed
    }

    fun scaled(src: Bitmap, maxSide: Int): Bitmap {
        val s = maxSide.toFloat() / max(src.width, src.height)
        if (s >= 1f) return src
        return Bitmap.createScaledBitmap(src, (src.width * s).toInt().coerceAtLeast(1), (src.height * s).toInt().coerceAtLeast(1), true)
    }
}
