package com.blacklabs.linkbin.cleaner

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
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
import kotlin.math.sin

/**
 * The classic full-screen cleaning screen shown while LinkBin hibernates apps or
 * clears caches: progress ring + percent, the current app (icon, name, done/total),
 * MB freed so far and a Cancel button. Plain, calm Android drawing so it works
 * from the accessibility helper on every Android version.
 */
class CleanerView(context: Context, private val onCancel: () -> Unit) : View(context) {
    var title = "Cleaning"
    var appName = ""
    var icon: Drawable? = null
    var done = 0
    var total = 0
    var mode = "Cleaning"
    var freedBytes = 0L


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
            invalidate()
        }
    }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); anim.start() }
    override fun onDetachedFromWindow() { anim.cancel(); super.onDetachedFromWindow() }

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
        }
        return true
    }
}
