package com.blacklabs.linkbin.cleaner

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.view.MotionEvent
import android.view.View
import android.view.animation.LinearInterpolator
import com.blacklabs.linkbin.R
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/**
 * The classic full-screen cleaning screen shown while LinkBin hibernates apps or
 * clears caches: progress ring + percent, the current app (icon, name, done/total),
 * MB freed so far, a Cancel button, and the tap-the-junk mini game so waiting is
 * not boring. Plain Android drawing so it works from the accessibility helper on
 * every Android version; the game is purely visual and never touches the job.
 */
class CleanerView(context: Context, private val onCancel: () -> Unit) : View(context) {
    var title = "Cleaning"
    var appName = ""
    var icon: Drawable? = null
    var done = 0
    var total = 0
    var mode = "Cleaning"
    var freedBytes = 0L
    var score = 0
        private set

    private class Bubble(var x: Float, var y: Float, val r: Float, val speed: Float, val hue: Int, var pop: Float = -1f)
    private val bubbles = mutableListOf<Bubble>()
    private var combo = 0
    private var bestCombo = 0
    private var spawnIn = 0f
    private var lastFrame = 0L

    private var t = 0f
    private var shown = 0f
    private val logo: Bitmap? = try { BitmapFactory.decodeResource(resources, R.drawable.ic_widget_logo) } catch (e: Throwable) { null }
    private val dp = resources.displayMetrics.density
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; color = Color.WHITE }
    private val cancelBox = RectF()
    private val anim = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 4000; repeatCount = ValueAnimator.INFINITE; interpolator = LinearInterpolator()
        addUpdateListener {
            t = it.animatedValue as Float
            val target = if (total == 0) 0f else done.toFloat() / total
            shown += (target - shown) * 0.12f
            stepGame()
            invalidate()
        }
    }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); lastFrame = System.nanoTime(); anim.start() }
    override fun onDetachedFromWindow() { anim.cancel(); super.onDetachedFromWindow() }

    private fun stepGame() {
        val now = System.nanoTime()
        val dt = ((now - lastFrame) / 1e9f).coerceIn(0f, 0.05f)
        lastFrame = now
        if (width == 0 || height == 0) return
        spawnIn -= dt
        if (spawnIn <= 0f && bubbles.size < 7) {
            spawnIn = 0.55f + Random.nextFloat() * 0.5f
            val r = (26 + Random.nextInt(16)) * dp
            bubbles += Bubble(
                x = r + Random.nextFloat() * (width - 2 * r),
                y = height * 0.60f,
                r = r,
                speed = (70 + Random.nextInt(70)) * dp,
                hue = Random.nextInt(360)
            )
        }
        val basketY = height - 190 * dp
        val it = bubbles.iterator()
        while (it.hasNext()) {
            val b = it.next()
            if (b.pop >= 0f) {
                b.pop += dt * 3.2f
                if (b.pop >= 1f) it.remove()
            } else {
                b.y += b.speed * dt
                b.x += sin(t * 6.28f + b.hue) * 18 * dp * dt
                if (b.y - b.r > basketY + 30 * dp) { it.remove(); combo = 0 }
            }
        }
    }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        val cx = w / 2f; val cy = h * 0.30f
        val a = (t * Math.PI * 2).toFloat()
        p.shader = LinearGradient(0f, 0f, w * (0.6f + 0.4f * cos(a)), h,
            intArrayOf(Color.parseColor("#0B3B37"), Color.parseColor("#12857A"), Color.parseColor("#1E2A4A")), null, Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w, h, p)
        p.shader = null
        logo?.let { c.drawBitmap(it, null, RectF(cx - 24 * dp, 40 * dp, cx + 24 * dp, 88 * dp), p) }
        text.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); text.textSize = 22 * dp
        c.drawText("LinkBin", cx, 112 * dp, text)
        text.typeface = Typeface.DEFAULT; text.textSize = 13 * dp; text.color = Color.argb(200, 255, 255, 255)
        c.drawText(if (mode == "Hibernating") "Putting apps to sleep" else "Clearing app caches", cx, 132 * dp, text)
        text.color = Color.WHITE
        // progress ring with current app icon
        val rad = 74 * dp
        p.style = Paint.Style.STROKE; p.strokeWidth = 11 * dp; p.strokeCap = Paint.Cap.ROUND
        p.color = Color.argb(50, 255, 255, 255)
        val box = RectF(cx - rad, cy - rad, cx + rad, cy + rad)
        c.drawArc(box, 0f, 360f, false, p)
        p.shader = SweepGradient(cx, cy, intArrayOf(Color.parseColor("#3DD8C4"), Color.parseColor("#FFB25E"), Color.parseColor("#3DD8C4")), null)
        c.save(); c.rotate(-90f, cx, cy)
        c.drawArc(box, 0f, 360f * shown.coerceIn(0.02f, 1f), false, p)
        c.restore()
        p.shader = null; p.style = Paint.Style.FILL
        val iconR = 32 * dp
        p.color = Color.WHITE
        c.drawCircle(cx, cy, iconR + 5 * dp, p)
        icon?.let { d -> d.setBounds((cx - iconR).toInt(), (cy - iconR).toInt(), (cx + iconR).toInt(), (cy + iconR).toInt()); d.draw(c) }
        // percent + counts + freed
        text.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); text.textSize = 28 * dp
        c.drawText("${(shown * 100).toInt()}%", cx, cy + rad + 44 * dp, text)
        text.typeface = Typeface.DEFAULT; text.textSize = 15 * dp
        c.drawText("$mode ${minOf(done + 1, total)} of $total · ${appName.take(26)}", cx, cy + rad + 68 * dp, text)
        if (mode != "Hibernating") {
            // Always shown while cleaning, even before anything is freed.
            text.textSize = 14 * dp; text.color = Color.argb(220, 255, 255, 255)
            c.drawText("Freed so far: " + sizeText(freedBytes), cx, cy + rad + 90 * dp, text)
            text.color = Color.WHITE
        }
        // progress bar
        val barY = cy + rad + 104 * dp
        p.color = Color.argb(60, 255, 255, 255)
        c.drawRoundRect(RectF(36 * dp, barY, w - 36 * dp, barY + 8 * dp), 4 * dp, 4 * dp, p)
        p.color = Color.parseColor("#3DD8C4")
        c.drawRoundRect(RectF(36 * dp, barY, 36 * dp + (w - 72 * dp) * shown.coerceIn(0f, 1f), barY + 8 * dp), 4 * dp, 4 * dp, p)
        // game: tap the falling junk bubbles before they pass the basket
        text.textSize = 14 * dp; text.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        c.drawText("Tap the junk bubbles!  Score $score" + if (combo > 1) "  ·  Combo ×$combo" else "", cx, barY + 34 * dp, text)
        val basketY = h - 190 * dp
        for (b in bubbles) {
            val scale = if (b.pop >= 0f) 1f + b.pop * 0.9f else 1f
            val alpha = if (b.pop >= 0f) (255 * (1f - b.pop)).toInt().coerceIn(0, 255) else 235
            val col = Color.HSVToColor(alpha, floatArrayOf(b.hue.toFloat(), 0.55f, 0.95f))
            p.shader = RadialGradient(b.x - b.r * 0.3f, b.y - b.r * 0.3f, b.r * scale,
                Color.argb(alpha, 255, 255, 255), col, Shader.TileMode.CLAMP)
            c.drawCircle(b.x, b.y, b.r * scale, p)
            p.shader = null
            text.textSize = b.r * 0.62f; text.color = Color.argb(alpha, 40, 40, 60)
            c.drawText("junk", b.x, b.y + b.r * 0.22f, text)
            text.color = Color.WHITE
        }
        // basket
        p.color = Color.parseColor("#FFB25E")
        val bw2 = 74 * dp
        val basket = android.graphics.Path().apply {
            moveTo(cx - bw2, basketY); lineTo(cx + bw2, basketY)
            lineTo(cx + bw2 * 0.72f, basketY + 52 * dp); lineTo(cx - bw2 * 0.72f, basketY + 52 * dp); close()
        }
        c.drawPath(basket, p)
        p.color = Color.parseColor("#E8561A")
        c.drawRoundRect(RectF(cx - bw2 - 6 * dp, basketY - 10 * dp, cx + bw2 + 6 * dp, basketY + 4 * dp), 7 * dp, 7 * dp, p)
        logo?.let { c.drawBitmap(it, null, RectF(cx - 18 * dp, basketY + 8 * dp, cx + 18 * dp, basketY + 44 * dp), p) }
        // cancel pill
        val bw = 150 * dp; val bh = 48 * dp; val by = h - 104 * dp
        cancelBox.set(cx - bw / 2, by, cx + bw / 2, by + bh)
        p.color = Color.argb(60, 255, 255, 255)
        c.drawRoundRect(cancelBox, bh / 2, bh / 2, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = 1.5f * dp; p.color = Color.argb(140, 255, 255, 255)
        c.drawRoundRect(cancelBox, bh / 2, bh / 2, p)
        p.style = Paint.Style.FILL
        text.textSize = 16 * dp
        c.drawText("Cancel", cx, by + bh / 2 + 6 * dp, text)
    }

    private fun sizeText(b: Long): String = when {
        b >= 1_000_000_000L -> String.format("%.1f GB", b / 1e9)
        b >= 1_000_000L -> String.format("%.1f MB", b / 1e6)
        b >= 1_000L -> String.format("%.0f KB", b / 1e3)
        else -> "$b B"
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (e.action == MotionEvent.ACTION_DOWN) {
            if (cancelBox.contains(e.x, e.y)) { onCancel(); return true }
            val hit = bubbles.filter { it.pop < 0f }.minByOrNull { hypot(it.x - e.x, it.y - e.y) }
            if (hit != null && hypot(hit.x - e.x, hit.y - e.y) <= hit.r * 1.35f) {
                hit.pop = 0f
                combo++
                if (combo > bestCombo) bestCombo = combo
                score += 10 + (combo - 1) * 2
                invalidate()
            }
        }
        return true
    }
}
