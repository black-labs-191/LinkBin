package com.blacklabs.datashelf.cleaner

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
import com.blacklabs.datashelf.R
import kotlin.math.cos
import kotlin.math.sin

/**
 * The full-screen loading screen shown while LinkBin hibernates apps or clears caches:
 * animated gradient, a glowing progress ring with the current app's icon, floating bubbles,
 * the count, the app name and a Cancel button. Plain Android drawing so it works from the
 * accessibility helper on every Android version.
 */
class CleanerView(context: Context, private val onCancel: () -> Unit) : View(context) {
    var title = "Cleaning"
    var appName = ""
    var icon: Drawable? = null
    var done = 0
    var total = 0
    var mode = "Cleaning"

    private var t = 0f
    private var shown = 0f
    private val logo: Bitmap? = try { BitmapFactory.decodeResource(resources, R.drawable.ic_widget_logo) } catch (e: Throwable) { null }
    private val dp = resources.displayMetrics.density
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; color = Color.WHITE }
    private val cancelBox = RectF()
    private val anim = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 4000; repeatCount = ValueAnimator.INFINITE; interpolator = LinearInterpolator()
        addUpdateListener { t = it.animatedValue as Float; val target = if (total == 0) 0f else done.toFloat() / total; shown += (target - shown) * 0.12f; invalidate() }
    }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); anim.start() }
    override fun onDetachedFromWindow() { anim.cancel(); super.onDetachedFromWindow() }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        val cx = w / 2f; val cy = h * 0.42f
        val a = (t * Math.PI * 2).toFloat()
        // moving gradient background
        p.shader = LinearGradient(0f, 0f, w * (0.6f + 0.4f * cos(a)), h,
            intArrayOf(Color.parseColor("#0B3B37"), Color.parseColor("#12857A"), Color.parseColor("#1E2A4A")), null, Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w, h, p)
        // floating bubbles
        for (i in 0 until 14) {
            val k = i * 0.618f
            val bx = (w * ((k * 7.3f) % 1f)) + 20 * dp * sin(a + i)
            val by = h - ((t + k) % 1f) * (h + 80 * dp)
            val r = (6 + (i % 5) * 5) * dp
            p.shader = RadialGradient(bx, by, r, Color.argb(90, 255, 255, 255), Color.argb(0, 255, 255, 255), Shader.TileMode.CLAMP)
            c.drawCircle(bx, by, r, p)
        }
        p.shader = null
        // logo + brand
        logo?.let { c.drawBitmap(it, null, RectF(cx - 28 * dp, 56 * dp, cx + 28 * dp, 112 * dp), p) }
        text.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); text.textSize = 24 * dp
        c.drawText("LinkBin", cx, 140 * dp, text)
        text.typeface = Typeface.DEFAULT; text.textSize = 14 * dp; text.color = Color.argb(200, 255, 255, 255)
        c.drawText(if (mode == "Hibernating") "Putting apps to sleep" else "Clearing app caches", cx, 162 * dp, text)
        text.color = Color.WHITE
        // ring
        val rad = 96 * dp
        val glow = 0.5f + 0.5f * sin(a * 2)
        p.style = Paint.Style.FILL
        p.shader = RadialGradient(cx, cy, rad * 1.6f, Color.argb((70 + 50 * glow).toInt(), 61, 216, 196), Color.argb(0, 61, 216, 196), Shader.TileMode.CLAMP)
        c.drawCircle(cx, cy, rad * 1.6f, p)
        p.shader = null
        p.style = Paint.Style.STROKE; p.strokeWidth = 12 * dp; p.strokeCap = Paint.Cap.ROUND
        p.color = Color.argb(50, 255, 255, 255)
        val box = RectF(cx - rad, cy - rad, cx + rad, cy + rad)
        c.drawArc(box, 0f, 360f, false, p)
        p.shader = SweepGradient(cx, cy, intArrayOf(Color.parseColor("#3DD8C4"), Color.parseColor("#FFB25E"), Color.parseColor("#3DD8C4")), null)
        c.save(); c.rotate(-90f, cx, cy)
        c.drawArc(box, 0f, 360f * shown.coerceIn(0.02f, 1f), false, p)
        c.restore()
        p.shader = null
        // spinning dots around the ring
        p.style = Paint.Style.FILL
        for (i in 0 until 3) {
            val ang = a * 2 + i * 2.094f
            p.color = Color.argb(220 - i * 50, 255, 255, 255)
            c.drawCircle(cx + (rad + 22 * dp) * cos(ang), cy + (rad + 22 * dp) * sin(ang), (5 - i) * dp, p)
        }
        // app icon in the middle, gently bouncing
        val iconR = 40 * dp
        val bounce = 4 * dp * sin(a * 4)
        p.color = Color.WHITE
        c.drawCircle(cx, cy + bounce, iconR + 6 * dp, p)
        icon?.let { d -> d.setBounds((cx - iconR).toInt(), (cy - iconR + bounce).toInt(), (cx + iconR).toInt(), (cy + iconR + bounce).toInt()); d.draw(c) }
        // texts
        text.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); text.textSize = 30 * dp
        c.drawText("${(shown * 100).toInt()}%", cx, cy + rad + 64 * dp, text)
        text.typeface = Typeface.DEFAULT; text.textSize = 16 * dp
        c.drawText("$mode ${minOf(done + 1, total)} of $total", cx, cy + rad + 92 * dp, text)
        text.textSize = 15 * dp; text.color = Color.argb(210, 255, 255, 255)
        c.drawText(appName.take(32), cx, cy + rad + 116 * dp, text)
        text.color = Color.WHITE
        // cancel pill
        val bw = 150 * dp; val bh = 48 * dp; val by = h - 120 * dp
        cancelBox.set(cx - bw / 2, by, cx + bw / 2, by + bh)
        p.color = Color.argb(60, 255, 255, 255)
        c.drawRoundRect(cancelBox, bh / 2, bh / 2, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = 1.5f * dp; p.color = Color.argb(140, 255, 255, 255)
        c.drawRoundRect(cancelBox, bh / 2, bh / 2, p)
        p.style = Paint.Style.FILL
        text.textSize = 16 * dp; text.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        c.drawText("Cancel", cx, by + bh / 2 + 6 * dp, text)
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (e.action == MotionEvent.ACTION_UP && cancelBox.contains(e.x, e.y)) onCancel()
        return true
    }
}
