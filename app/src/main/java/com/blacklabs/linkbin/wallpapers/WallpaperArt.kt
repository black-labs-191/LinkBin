package com.blacklabs.linkbin.wallpapers

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Procedural wallpapers, rendered on-device with Canvas: endless gradient,
 * pattern and silhouette art from a seed. This is the offline feed — no
 * internet, no storage, every seed a different wallpaper — and the fallback
 * that keeps auto-change working with no connection at all.
 *
 * 16 styles × 24 palettes, each seed also varying positions, counts and
 * angles, so the generated collection is effectively unlimited.
 */
object WallpaperArt {

    private class Palette(val name: String, val colors: IntArray)

    private val palettes = listOf(
        Palette("Ocean", intArrayOf(0xFF062A4D.toInt(), 0xFF0B6FA4.toInt(), 0xFF35C4E8.toInt(), 0xFFB8F1FF.toInt())),
        Palette("Sunset", intArrayOf(0xFF2B0A3D.toInt(), 0xFF8E2A5C.toInt(), 0xFFF2762E.toInt(), 0xFFFFC857.toInt())),
        Palette("Forest", intArrayOf(0xFF041F16.toInt(), 0xFF0B4F36.toInt(), 0xFF1E9E6A.toInt(), 0xFFB9F0CE.toInt())),
        Palette("Royal", intArrayOf(0xFF160A33.toInt(), 0xFF3D1A8E.toInt(), 0xFF7B2FF7.toInt(), 0xFFD6B8FF.toInt())),
        Palette("Ember", intArrayOf(0xFF1A0505.toInt(), 0xFF6E1423.toInt(), 0xFFE5484D.toInt(), 0xFFFFB199.toInt())),
        Palette("Teal glow", intArrayOf(0xFF02282B.toInt(), 0xFF065A60.toInt(), 0xFF0BA5A0.toInt(), 0xFF9FF5E8.toInt())),
        Palette("Rose", intArrayOf(0xFF330A1E.toInt(), 0xFF8E1E4F.toInt(), 0xFFF06292.toInt(), 0xFFFFD1E3.toInt())),
        Palette("Midnight", intArrayOf(0xFF050914.toInt(), 0xFF0E1E3A.toInt(), 0xFF1E4A7A.toInt(), 0xFF9CC8F5.toInt())),
        Palette("Desert", intArrayOf(0xFF2E1A08.toInt(), 0xFF8A5A1E.toInt(), 0xFFE8A33D.toInt(), 0xFFFFE3B3.toInt())),
        Palette("Aurora", intArrayOf(0xFF04121F.toInt(), 0xFF0B3D4A.toInt(), 0xFF1ED6A5.toInt(), 0xFFB8FFE9.toInt())),
        Palette("Neon", intArrayOf(0xFF0A0618.toInt(), 0xFF2A0A4A.toInt(), 0xFFE75CFF.toInt(), 0xFF35F1E8.toInt())),
        Palette("Graphite", intArrayOf(0xFF0B0D10.toInt(), 0xFF1E242C.toInt(), 0xFF3A4656.toInt(), 0xFFC9D6E3.toInt())),
        Palette("Peach", intArrayOf(0xFF3D1408.toInt(), 0xFFB84A2B.toInt(), 0xFFFF9E6B.toInt(), 0xFFFFE8D6.toInt())),
        Palette("Lavender", intArrayOf(0xFF1E1033.toInt(), 0xFF4A2A8E.toInt(), 0xFF9B7BFF.toInt(), 0xFFE6DEFF.toInt())),
        Palette("Mint", intArrayOf(0xFF06231C.toInt(), 0xFF0B6B54.toInt(), 0xFF2ED3A6.toInt(), 0xFFD2FFF0.toInt())),
        Palette("Crimson", intArrayOf(0xFF20040C.toInt(), 0xFF6E0F2A.toInt(), 0xFFD6336C.toInt(), 0xFFFFB8CC.toInt())),
        Palette("Sky", intArrayOf(0xFF0A2A52.toInt(), 0xFF1E6BD6.toInt(), 0xFF5CB8FF.toInt(), 0xFFD6F0FF.toInt())),
        Palette("Gold", intArrayOf(0xFF1F1602.toInt(), 0xFF6B4E0B.toInt(), 0xFFD9A62E.toInt(), 0xFFFFEFB8.toInt())),
        Palette("Plum", intArrayOf(0xFF1F0A2E.toInt(), 0xFF571C6E.toInt(), 0xFFAD4AD6.toInt(), 0xFFF0D6FF.toInt())),
        Palette("Slate teal", intArrayOf(0xFF0A1F26.toInt(), 0xFF14424F.toInt(), 0xFF2E8A9E.toInt(), 0xFFC2EEF5.toInt())),
        Palette("Berry", intArrayOf(0xFF26082B.toInt(), 0xFF6E1E6E.toInt(), 0xFFC44AD6.toInt(), 0xFFFFD6F5.toInt())),
        Palette("Moss", intArrayOf(0xFF14240A.toInt(), 0xFF3D5C1E.toInt(), 0xFF7AB84A.toInt(), 0xFFE8F5C8.toInt())),
        Palette("Ice", intArrayOf(0xFF0A1A2E.toInt(), 0xFF1E4A6E.toInt(), 0xFF6BB8D6.toInt(), 0xFFE8F8FF.toInt())),
        Palette("AMOLED", intArrayOf(0xFF000000.toInt(), 0xFF0A0A12.toInt(), 0xFF1E2A4A.toInt(), 0xFF5C8AFF.toInt()))
    )

    private val styles = listOf(
        "Aurora ribbons", "Gradient glow", "Mountain layers", "Ocean waves",
        "Neon horizon", "Starfield", "Crystal geometry", "Orbit rings",
        "Diagonal flow", "Bubbles", "Minimal horizon", "Geometric lattice",
        "Petal arcs", "Halftone drift", "Dune lines", "Prism shards"
    )

    fun titleFor(seed: Long): String {
        val style = styles[(seed.modPos(styles.size.toLong())).toInt()]
        val palette = palettes[((seed / styles.size).modPos(palettes.size.toLong())).toInt()]
        return "$style · ${palette.name}"
    }

    private fun paletteFor(seed: Long): Palette =
        palettes[((seed / styles.size).modPos(palettes.size.toLong())).toInt()]

    private fun Long.modPos(n: Long): Long = ((this % n) + n) % n

    /** Renders seed [seed] at [w]×[h]. Same seed, same wallpaper, forever. */
    fun render(seed: Long, w: Int, h: Int): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val rnd = Random(seed * 2654435761L + 97L)
        val pal = paletteFor(seed)
        val style = (seed.modPos(styles.size.toLong())).toInt()
        background(canvas, w, h, pal, rnd)
        when (style) {
            0 -> aurora(canvas, w, h, pal, rnd)
            1 -> blobs(canvas, w, h, pal, rnd)
            2 -> mountains(canvas, w, h, pal, rnd)
            3 -> waves(canvas, w, h, pal, rnd)
            4 -> neonHorizon(canvas, w, h, pal, rnd)
            5 -> starfield(canvas, w, h, pal, rnd)
            6 -> triangles(canvas, w, h, pal, rnd)
            7 -> rings(canvas, w, h, pal, rnd)
            8 -> diagonals(canvas, w, h, pal, rnd)
            9 -> bubbles(canvas, w, h, pal, rnd)
            10 -> minimal(canvas, w, h, pal, rnd)
            11 -> lattice(canvas, w, h, pal, rnd)
            12 -> petals(canvas, w, h, pal, rnd)
            13 -> halftone(canvas, w, h, pal, rnd)
            14 -> dunes(canvas, w, h, pal, rnd)
            else -> shards(canvas, w, h, pal, rnd)
        }
        vignette(canvas, w, h)
        return bmp
    }

    // ------------------------------------------------------------- helpers

    private fun paint(color: Int, alpha: Int = 255): Paint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; this.alpha = alpha }

    private fun withAlpha(color: Int, alpha: Int): Int =
        Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color))

    private fun mix(a: Int, b: Int, t: Float): Int = Color.rgb(
        (Color.red(a) + (Color.red(b) - Color.red(a)) * t).toInt(),
        (Color.green(a) + (Color.green(b) - Color.green(a)) * t).toInt(),
        (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t).toInt()
    )

    private fun background(c: Canvas, w: Int, h: Int, pal: Palette, rnd: Random) {
        val p = Paint().apply {
            shader = LinearGradient(
                0f, 0f, w * rnd.nextFloat(), h.toFloat(),
                intArrayOf(pal.colors[0], mix(pal.colors[0], pal.colors[1], 0.75f), pal.colors[1]),
                floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP
            )
        }
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
    }

    private fun vignette(c: Canvas, w: Int, h: Int) {
        val p = Paint().apply {
            shader = RadialGradient(
                w / 2f, h / 2f, maxOf(w, h) * 0.75f,
                intArrayOf(Color.TRANSPARENT, withAlpha(Color.BLACK, 70)),
                floatArrayOf(0.55f, 1f), Shader.TileMode.CLAMP
            )
        }
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
    }

    private fun glow(c: Canvas, x: Float, y: Float, r: Float, color: Int, alpha: Int) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                x, y, r,
                intArrayOf(withAlpha(color, alpha), withAlpha(color, 0)),
                null, Shader.TileMode.CLAMP
            )
        }
        c.drawCircle(x, y, r, p)
    }

    private fun stars(c: Canvas, w: Int, h: Int, rnd: Random, count: Int, maxY: Float = 1f) {
        repeat(count) {
            val x = rnd.nextFloat() * w
            val y = rnd.nextFloat() * h * maxY
            val r = 0.8f + rnd.nextFloat() * (w * 0.0035f)
            c.drawCircle(x, y, r, paint(Color.WHITE, 60 + rnd.nextInt(180)))
        }
    }

    // -------------------------------------------------------------- styles

    private fun aurora(c: Canvas, w: Int, h: Int, pal: Palette, rnd: Random) {
        stars(c, w, h, rnd, 140, 0.7f)
        for (band in 0 until 4) {
            val baseY = h * (0.16f + band * 0.13f)
            val amp = h * (0.05f + rnd.nextFloat() * 0.06f)
            val phase = rnd.nextFloat() * 6.28f
            val path = Path().apply {
                moveTo(-w * 0.1f, baseY)
                var x = -w * 0.1f
                while (x <= w * 1.1f) {
                    val t = x / w
                    lineTo(x, baseY + sin(t * 4.2f + phase) * amp + t * h * 0.10f)
                    x += w * 0.04f
                }
                lineTo(w * 1.1f, baseY + h * 0.30f)
                lineTo(-w * 0.1f, baseY + h * 0.30f)
                close()
            }
            val color = pal.colors[2 + (band % 2)]
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, baseY - amp, 0f, baseY + h * 0.30f,
                    intArrayOf(withAlpha(color, 150), withAlpha(color, 0)),
                    null, Shader.TileMode.CLAMP
                )
            }
            c.drawPath(path, p)
        }
        mountains(c, w, h, pal, rnd, layers = 2, baseAt = 0.78f)
    }

    private fun blobs(c: Canvas, w: Int, h: Int, pal: Palette, rnd: Random) {
        repeat(7) { i ->
            val x = rnd.nextFloat() * w
            val y = rnd.nextFloat() * h
            val r = w * (0.35f + rnd.nextFloat() * 0.55f)
            glow(c, x, y, r, pal.colors[1 + (i % 3)], 120)
        }
        repeat(3) {
            val x = rnd.nextFloat() * w
            val y = rnd.nextFloat() * h
            c.drawCircle(x, y, w * (0.05f + rnd.nextFloat() * 0.10f), paint(pal.colors[3], 36))
        }
    }

    private fun mountains(
        c: Canvas, w: Int, h: Int, pal: Palette, rnd: Random,
        layers: Int = 4, baseAt: Float = 0.42f
    ) {
        if (layers >= 4) {
            val sunX = w * (0.25f + rnd.nextFloat() * 0.5f)
            val sunY = h * (0.20f + rnd.nextFloat() * 0.12f)
            glow(c, sunX, sunY, w * 0.42f, pal.colors[3], 170)
            c.drawCircle(sunX, sunY, w * 0.11f, paint(pal.colors[3], 235))
            stars(c, w, h, rnd, 70, 0.4f)
        }
        for (layer in 0 until layers) {
            val t = if (layers == 1) 1f else layer / (layers - 1f)
            val baseY = h * (baseAt + t * (1f - baseAt) * 0.85f)
            val peak = h * (0.16f - t * 0.06f)
            val color = mix(pal.colors[1], pal.colors[0], 0.25f + t * 0.75f)
            val path = Path().apply {
                moveTo(0f, h.toFloat())
                lineTo(0f, baseY)
                var x = 0f
                while (x < w) {
                    val step = w * (0.10f + rnd.nextFloat() * 0.16f)
                    lineTo(x + step / 2f, baseY - peak * (0.4f + rnd.nextFloat() * 0.9f))
                    lineTo(x + step, baseY - peak * rnd.nextFloat() * 0.3f)
                    x += step
                }
                lineTo(w.toFloat(), h.toFloat())
                close()
            }
            c.drawPath(path, paint(color, 235))
        }
    }

    private fun waves(c: Canvas, w: Int, h: Int, pal: Palette, rnd: Random) {
        val sunX = w * (0.3f + rnd.nextFloat() * 0.4f)
        glow(c, sunX, h * 0.24f, w * 0.5f, pal.colors[3], 150)
        c.drawCircle(sunX, h * 0.24f, w * 0.13f, paint(pal.colors[3], 230))
        for (layer in 0 until 6) {
            val t = layer / 5f
            val baseY = h * (0.40f + t * 0.55f)
            val amp = h * (0.025f + rnd.nextFloat() * 0.03f)
            val phase = rnd.nextFloat() * 6.28f
            val path = Path().apply {
                moveTo(0f, h.toFloat())
                lineTo(0f, baseY)
                var x = 0f
                while (x <= w) {
                    lineTo(x, baseY + sin(x / w * 6.28f * (1.2f + t) + phase) * amp)
                    x += w * 0.03f
                }
                lineTo(w.toFloat(), h.toFloat())
                close()
            }
            c.drawPath(path, paint(mix(pal.colors[2], pal.colors[0], t * 0.85f), 200))
        }
    }

    private fun neonHorizon(c: Canvas, w: Int, h: Int, pal: Palette, rnd: Random) {
        stars(c, w, h, rnd, 160, 0.55f)
        val cx = w / 2f
        val horizon = h * 0.58f
        val sunR = w * 0.30f
        val sunPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, horizon - sunR, 0f, horizon,
                intArrayOf(pal.colors[3], pal.colors[2]), null, Shader.TileMode.CLAMP
            )
        }
        glow(c, cx, horizon - sunR * 0.4f, sunR * 1.9f, pal.colors[2], 130)
        c.save()
        c.clipRect(0f, 0f, w.toFloat(), horizon)
        c.drawCircle(cx, horizon - sunR * 0.25f, sunR, sunPaint)
        // retro slats across the sun
        val slat = paint(pal.colors[0])
        var sy = horizon - sunR * 0.55f
        var gap = h * 0.006f
        while (sy < horizon) {
            c.drawRect(cx - sunR, sy, cx + sunR, sy + gap, slat)
            sy += gap + h * 0.022f
            gap *= 1.45f
        }
        c.restore()
        // perspective grid floor
        val line = paint(pal.colors[2], 190).apply {
            style = Paint.Style.STROKE
            strokeWidth = maxOf(1.5f, w * 0.0035f)
        }
        for (i in -8..8) {
            c.drawLine(cx + i * w * 0.045f, horizon, cx + i * w * 0.42f, h.toFloat(), line)
        }
        var y = horizon
        var step = h * 0.012f
        while (y < h) {
            c.drawLine(0f, y, w.toFloat(), y, line)
            y += step
            step *= 1.55f
        }
        c.drawLine(0f, horizon, w.toFloat(), horizon, paint(pal.colors[3], 230).apply {
            style = Paint.Style.STROKE; strokeWidth = maxOf(2f, w * 0.005f)
        })
    }

    private fun starfield(c: Canvas, w: Int, h: Int, pal: Palette, rnd: Random) {
        repeat(6) { i ->
            glow(
                c, rnd.nextFloat() * w, rnd.nextFloat() * h,
                w * (0.4f + rnd.nextFloat() * 0.5f), pal.colors[1 + (i % 3)], 90
            )
        }
        stars(c, w, h, rnd, 420)
        // a few bright stars with cross sparkle
        repeat(14) {
            val x = rnd.nextFloat() * w
            val y = rnd.nextFloat() * h
            val r = w * (0.012f + rnd.nextFloat() * 0.02f)
            glow(c, x, y, r * 3f, Color.WHITE, 120)
            val p = paint(Color.WHITE, 220).apply {
                style = Paint.Style.STROKE; strokeWidth = maxOf(1f, w * 0.002f)
            }
            c.drawLine(x - r * 2, y, x + r * 2, y, p)
            c.drawLine(x, y - r * 2, x, y + r * 2, p)
            c.drawCircle(x, y, r * 0.35f, paint(Color.WHITE, 255))
        }
        val moonX = w * (0.68f + rnd.nextFloat() * 0.18f)
        val moonY = h * (0.12f + rnd.nextFloat() * 0.1f)
        glow(c, moonX, moonY, w * 0.3f, pal.colors[3], 120)
        c.drawCircle(moonX, moonY, w * 0.075f, paint(pal.colors[3], 245))
        c.drawCircle(moonX - w * 0.035f, moonY - w * 0.02f, w * 0.065f, paint(pal.colors[0], 255))
    }

    private fun triangles(c: Canvas, w: Int, h: Int, pal: Palette, rnd: Random) {
        val cols = 6
        val rows = 11
        val cw = w / cols.toFloat()
        val ch = h / rows.toFloat()
        for (row in 0 until rows) {
            for (col in 0 until cols) {
                val x = col * cw
                val y = row * ch
                val t = (row + col) / (rows + cols).toFloat()
                val base = mix(pal.colors[1], pal.colors[2], t)
                val jitter = (rnd.nextFloat() - 0.5f) * 0.35f
                val c1 = mix(base, pal.colors[0], (0.15f + jitter).coerceIn(0f, 0.8f))
                val c2 = mix(base, pal.colors[3], (0.10f - jitter).coerceIn(0f, 0.8f))
                val flip = rnd.nextBoolean()
                val p1 = Path().apply {
                    if (flip) {
                        moveTo(x, y); lineTo(x + cw, y); lineTo(x, y + ch)
                    } else {
                        moveTo(x, y); lineTo(x + cw, y + ch); lineTo(x, y + ch)
                    }
                    close()
                }
                val p2 = Path().apply {
                    if (flip) {
                        moveTo(x + cw, y); lineTo(x + cw, y + ch); lineTo(x, y + ch)
                    } else {
                        moveTo(x, y); lineTo(x + cw, y); lineTo(x + cw, y + ch)
                    }
                    close()
                }
                c.drawPath(p1, paint(c1, 235))
                c.drawPath(p2, paint(c2, 235))
            }
        }
    }

    private fun rings(c: Canvas, w: Int, h: Int, pal: Palette, rnd: Random) {
        val cx = w * (0.3f + rnd.nextFloat() * 0.4f)
        val cy = h * (0.32f + rnd.nextFloat() * 0.2f)
        glow(c, cx, cy, w * 0.8f, pal.colors[2], 80)
        for (i in 9 downTo 1) {
            val r = w * 0.09f * i
            val p = paint(mix(pal.colors[2], pal.colors[3], i / 9f), 60 + i * 16).apply {
                style = Paint.Style.STROKE
                strokeWidth = w * (0.012f + (i % 3) * 0.008f)
            }
            val start = rnd.nextFloat() * 360f
            c.drawArc(cx - r, cy - r, cx + r, cy + r, start, 200f + rnd.nextFloat() * 150f, false, p)
        }
        c.drawCircle(cx, cy, w * 0.055f, paint(pal.colors[3], 255))
        // small satellite dots on the rings
        repeat(10) {
            val angle = rnd.nextFloat() * 6.28f
            val r = w * 0.09f * (1 + rnd.nextInt(9))
            c.drawCircle(
                cx + cos(angle) * r, cy + sin(angle) * r,
                w * 0.012f, paint(pal.colors[3], 220)
            )
        }
        stars(c, w, h, rnd, 60)
    }

    private fun diagonals(c: Canvas, w: Int, h: Int, pal: Palette, rnd: Random) {
        val bandW = w * (0.16f + rnd.nextFloat() * 0.1f)
        var x = -h * 0.6f
        var i = 0
        while (x < w + h * 0.6f) {
            val path = Path().apply {
                moveTo(x, h.toFloat())
                lineTo(x + bandW, h.toFloat())
                lineTo(x + bandW + h * 0.55f, 0f)
                lineTo(x + h * 0.55f, 0f)
                close()
            }
            val t = ((x + h * 0.6f) / (w + h * 1.2f)).coerceIn(0f, 1f)
            c.drawPath(path, paint(mix(pal.colors[1], pal.colors[2], t), if (i % 2 == 0) 215 else 130))
            x += bandW * 1.15f
            i++
        }
        val cx = w * (0.62f + rnd.nextFloat() * 0.2f)
        val cy = h * (0.24f + rnd.nextFloat() * 0.14f)
        glow(c, cx, cy, w * 0.45f, pal.colors[3], 140)
        c.drawCircle(cx, cy, w * 0.16f, paint(pal.colors[3], 240))
        c.drawCircle(cx, cy, w * 0.16f, paint(Color.WHITE, 40))
    }

    private fun bubbles(c: Canvas, w: Int, h: Int, pal: Palette, rnd: Random) {
        repeat(46) {
            val x = rnd.nextFloat() * w
            val y = rnd.nextFloat() * h
            val r = w * (0.02f + rnd.nextFloat() * 0.13f)
            val color = pal.colors[1 + rnd.nextInt(3)]
            c.drawCircle(x, y, r, paint(color, 42))
            c.drawCircle(x, y, r, paint(color, 120).apply {
                style = Paint.Style.STROKE; strokeWidth = maxOf(1f, w * 0.0025f)
            })
            c.drawCircle(x - r * 0.35f, y - r * 0.35f, r * 0.22f, paint(Color.WHITE, 130))
        }
        glow(c, w * 0.5f, h * 0.9f, w * 0.9f, pal.colors[2], 70)
    }

    private fun minimal(c: Canvas, w: Int, h: Int, pal: Palette, rnd: Random) {
        val cx = w * (0.35f + rnd.nextFloat() * 0.3f)
        val cy = h * (0.34f + rnd.nextFloat() * 0.12f)
        val r = w * (0.30f + rnd.nextFloat() * 0.10f)
        glow(c, cx, cy, r * 2.1f, pal.colors[2], 110)
        c.drawCircle(cx, cy, r, paint(pal.colors[2], 255))
        c.drawCircle(cx + r * 0.55f, cy - r * 0.55f, r * 0.42f, paint(pal.colors[3], 235))
        // horizon bands
        var y = h * 0.72f
        var band = 0
        while (y < h) {
            val bh = h * (0.035f + band * 0.014f)
            c.drawRect(0f, y, w.toFloat(), y + bh, paint(mix(pal.colors[1], pal.colors[0], band * 0.22f), 235))
            y += bh + h * 0.018f
            band++
        }
        stars(c, w, h, rnd, 40, 0.3f)
    }

    /** Eight-point star lattice — a nod to Islamic geometric pattern work. */
    private fun lattice(c: Canvas, w: Int, h: Int, pal: Palette, rnd: Random) {
        glow(c, w / 2f, h * 0.42f, w * 0.95f, pal.colors[2], 70)
        val cell = w / 4.5f
        val line = paint(pal.colors[2], 150).apply {
            style = Paint.Style.STROKE
            strokeWidth = maxOf(1.2f, w * 0.003f)
        }
        val accent = paint(pal.colors[3], 200).apply {
            style = Paint.Style.STROKE
            strokeWidth = maxOf(1.2f, w * 0.003f)
        }
        var row = 0
        var y = -cell / 2f
        while (y < h + cell) {
            var x = if (row % 2 == 0) -cell / 2f else 0f
            while (x < w + cell) {
                star8(c, x + cell / 2f, y + cell / 2f, cell * 0.46f, if ((row + (x / cell).toInt()) % 3 == 0) accent else line)
                c.drawCircle(x + cell / 2f, y + cell / 2f, cell * 0.07f, paint(pal.colors[3], 170))
                x += cell
            }
            y += cell * 0.86f
            row++
        }
        // central medallion
        val cx = w / 2f
        val cy = h * 0.42f
        glow(c, cx, cy, w * 0.42f, pal.colors[3], 90)
        star8(c, cx, cy, w * 0.30f, paint(pal.colors[3], 235).apply {
            style = Paint.Style.STROKE; strokeWidth = maxOf(2f, w * 0.006f)
        })
        star8(c, cx, cy, w * 0.20f, paint(pal.colors[2], 235).apply {
            style = Paint.Style.STROKE; strokeWidth = maxOf(2f, w * 0.005f)
        })
        c.drawCircle(cx, cy, w * 0.045f, paint(pal.colors[3], 255))
    }

    private fun star8(c: Canvas, cx: Float, cy: Float, r: Float, p: Paint) {
        for (rot in floatArrayOf(0f, 45f)) {
            val path = Path()
            for (i in 0 until 4) {
                val a = (rot + i * 90f) * PI.toFloat() / 180f
                val x = cx + cos(a) * r
                val y = cy + sin(a) * r
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
            c.drawPath(path, p)
        }
    }

    private fun petals(c: Canvas, w: Int, h: Int, pal: Palette, rnd: Random) {
        val cx = w * (0.5f + (rnd.nextFloat() - 0.5f) * 0.2f)
        val cy = h * 0.40f
        glow(c, cx, cy, w * 0.9f, pal.colors[2], 80)
        for (ring in 3 downTo 1) {
            val petals = 6 + ring * 2
            val dist = w * 0.13f * ring
            val pr = w * (0.10f + ring * 0.035f)
            for (i in 0 until petals) {
                val a = i / petals.toFloat() * 6.283f + ring * 0.35f
                val x = cx + cos(a) * dist
                val y = cy + sin(a) * dist
                c.drawCircle(x, y, pr, paint(mix(pal.colors[2], pal.colors[3], ring / 4f), 78))
            }
        }
        c.drawCircle(cx, cy, w * 0.075f, paint(pal.colors[3], 255))
        stars(c, w, h, rnd, 50)
    }

    private fun halftone(c: Canvas, w: Int, h: Int, pal: Palette, rnd: Random) {
        glow(c, w * 0.78f, h * 0.2f, w * 0.8f, pal.colors[2], 90)
        val cols = 16
        val rows = 30
        val cw = w / cols.toFloat()
        val ch = h / rows.toFloat()
        val phase = rnd.nextFloat() * 6.28f
        for (row in 0 until rows) {
            for (col in 0 until cols) {
                val x = (col + 0.5f) * cw
                val y = (row + 0.5f) * ch
                val wave = 0.5f + 0.5f * sin(col * 0.55f + row * 0.32f + phase)
                val r = cw * 0.42f * wave
                if (r < 0.8f) continue
                val t = row / rows.toFloat()
                c.drawCircle(x, y, r, paint(mix(pal.colors[2], pal.colors[3], t), 70 + (wave * 150).toInt()))
            }
        }
    }

    private fun dunes(c: Canvas, w: Int, h: Int, pal: Palette, rnd: Random) {
        val sunX = w * (0.28f + rnd.nextFloat() * 0.44f)
        glow(c, sunX, h * 0.26f, w * 0.55f, pal.colors[3], 160)
        c.drawCircle(sunX, h * 0.26f, w * 0.12f, paint(pal.colors[3], 240))
        stars(c, w, h, rnd, 60, 0.35f)
        for (layer in 0 until 5) {
            val t = layer / 4f
            val baseY = h * (0.46f + t * 0.48f)
            val amp = h * (0.05f + rnd.nextFloat() * 0.05f)
            val phase = rnd.nextFloat() * 6.28f
            val path = Path().apply {
                moveTo(0f, h.toFloat())
                lineTo(0f, baseY)
                var x = 0f
                while (x <= w) {
                    val tt = x / w
                    lineTo(x, baseY + sin(tt * 3.4f + phase) * amp - tt * h * 0.04f)
                    x += w * 0.025f
                }
                lineTo(w.toFloat(), h.toFloat())
                close()
            }
            c.drawPath(path, paint(mix(pal.colors[2], pal.colors[0], 0.15f + t * 0.8f), 240))
            // lit crest line
            val crest = Path().apply {
                var x = 0f
                while (x <= w) {
                    val tt = x / w
                    val yy = baseY + sin(tt * 3.4f + phase) * amp - tt * h * 0.04f
                    if (x == 0f) moveTo(x, yy) else lineTo(x, yy)
                    x += w * 0.025f
                }
            }
            c.drawPath(crest, paint(pal.colors[3], 90).apply {
                style = Paint.Style.STROKE; strokeWidth = maxOf(1.2f, w * 0.003f)
            })
        }
    }

    private fun shards(c: Canvas, w: Int, h: Int, pal: Palette, rnd: Random) {
        glow(c, w / 2f, h * 0.42f, w * 0.85f, pal.colors[2], 80)
        repeat(34) {
            val cx = rnd.nextFloat() * w
            val cy = rnd.nextFloat() * h
            val r = w * (0.06f + rnd.nextFloat() * 0.22f)
            val sides = 3 + rnd.nextInt(3)
            val rot = rnd.nextFloat() * 6.28f
            val path = Path()
            for (i in 0 until sides) {
                val a = rot + i / sides.toFloat() * 6.283f
                val rr = r * (0.55f + rnd.nextFloat() * 0.7f)
                val x = cx + cos(a) * rr
                val y = cy + sin(a) * rr
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
            val color = pal.colors[1 + rnd.nextInt(3)]
            c.drawPath(path, paint(color, 52 + rnd.nextInt(90)))
            c.drawPath(path, paint(color, 150).apply {
                style = Paint.Style.STROKE; strokeWidth = maxOf(1f, w * 0.0022f)
            })
        }
        stars(c, w, h, rnd, 70)
    }
}
