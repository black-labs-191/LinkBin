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
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin

/**
 * The calm, light full-screen screen shown while LinkBin hibernates apps or
 * clears caches: a premium cream surface, one white card holding the progress
 * ring with the current app's icon, percent, app name, amount freed so far
 * and a Cancel pill. No games, bubbles or decoration competing with the job.
 * Plain Android drawing so it works from the accessibility helper on every
 * Android version. Presentation only — the cleaning logic lives in
 * [AutoService] and is untouched by this view.
 */
class CleanerView(context: Context, private val onCancel: () -> Unit) : View(context) {
    var title = "Cleaning"
    var appName = ""
    var icon: Drawable? = null
    var done = 0
    var total = 0
    var mode = "Cleaning"
    var freedBytes = 0L

    // Light premium palette (LinkBin cream + teal/green, ink text).
    private val ink = Color.parseColor("#1B2436")
    private val muted = Color.parseColor("#667085")
    private val hairline = Color.parseColor("#E7DFCE")
    private val teal = Color.parseColor("#0B7A75")
    private val green = Color.parseColor("#2E9E5B")
    private val mint = Color.parseColor("#DFF3E7")

    private var t = 0f
    private var shown = 0f                 // eased progress 0..1
    private var shownFreed = 0f            // eased freed-bytes counter
    private var lastFrameNs = 0L
    private var cancelPressed = false
    private val logo: Bitmap? = try { BitmapFactory.decodeResource(resources, R.drawable.ic_widget_logo) } catch (e: Throwable) { null }
    private val dp = resources.displayMetrics.density
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; color = ink }
    private val cancelBox = RectF()
    private val anim = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 6000; repeatCount = ValueAnimator.INFINITE; interpolator = LinearInterpolator()
        addUpdateListener {
            t = it.animatedValue as Float
            // Frame-rate independent easing so the ring glides, never jumps,
            // however fast apps are processed.
            val now = System.nanoTime()
            val dtMs = if (lastFrameNs == 0L) 16f else ((now - lastFrameNs) / 1_000_000f).coerceIn(1f, 100f)
            lastFrameNs = now
            val target = if (total == 0) 0f else (done.toFloat() / total).coerceIn(0f, 1f)
            shown += (target - shown) * (1f - exp(-dtMs / 240f))
            if (kotlin.math.abs(target - shown) < 0.0015f) shown = target
            shownFreed += (freedBytes - shownFreed) * (1f - exp(-dtMs / 380f))
            if (kotlin.math.abs(freedBytes - shownFreed) < 1024f) shownFreed = freedBytes.toFloat()
            invalidate()
        }
    }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); lastFrameNs = 0L; anim.start() }
    override fun onDetachedFromWindow() { anim.cancel(); super.onDetachedFromWindow() }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        val cx = w / 2f
        val hibernating = mode == "Hibernating"
        val finished = total > 0 && done >= total

        // ---- cream background with two barely-there colour glows ----
        p.shader = LinearGradient(
            0f, 0f, 0f, h,
            intArrayOf(Color.parseColor("#FFFBF1"), Color.parseColor("#FAF6EC"), Color.parseColor("#EFF6F0")),
            null, Shader.TileMode.CLAMP
        )
        c.drawRect(0f, 0f, w, h, p)
        val drift = sin(t * Math.PI * 2).toFloat() * 10 * dp
        glow(c, w * 0.08f + drift, h * 0.06f, w * 0.62f, Color.argb(46, 18, 133, 122))
        glow(c, w * 0.96f - drift, h * 0.92f, w * 0.58f, Color.argb(40, 242, 166, 13))
        p.shader = null

        // ---- header: logo, wordmark, what is happening ----
        val logoTop = h * 0.055f
        logo?.let { bmp ->
            val s = 52 * dp
            card(c, RectF(cx - s / 2, logoTop, cx + s / 2, logoTop + s), 16 * dp, Color.WHITE)
            val inset = 6 * dp
            c.drawBitmap(bmp, null, RectF(cx - s / 2 + inset, logoTop + inset, cx + s / 2 - inset, logoTop + s - inset), p)
        }
        text.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); text.textSize = 21 * dp; text.color = ink
        c.drawText("LinkBin", cx, logoTop + 82 * dp, text)
        text.typeface = Typeface.DEFAULT; text.textSize = 14 * dp; text.color = muted
        c.drawText(
            when {
                finished -> "Finishing up…"
                hibernating -> "Putting apps to sleep"
                else -> "Clearing app caches"
            },
            cx, logoTop + 104 * dp, text
        )

        // ---- centre white card: ring, percent, current app, freed ----
        val cardW = min(w - 40 * dp, 380 * dp)
        val cardTop = logoTop + 126 * dp
        // Never let the card crowd out the reassurance line + Cancel pill.
        val cardH = min(min(h * 0.52f, 430 * dp), h - cardTop - 160 * dp).coerceAtLeast(220 * dp)
        val scale = (cardH / (360 * dp)).coerceIn(0.7f, 1f)
        val cardBox = RectF(cx - cardW / 2, cardTop, cx + cardW / 2, cardTop + cardH)
        card(c, cardBox, 36 * dp, Color.WHITE)

        val ringCy = cardTop + cardH * 0.28f
        val rad = min(84 * dp, cardH * 0.23f)
        p.style = Paint.Style.STROKE; p.strokeWidth = 12 * dp; p.strokeCap = Paint.Cap.ROUND
        p.color = Color.parseColor("#E6EFE9")
        val ringBox = RectF(cx - rad, ringCy - rad, cx + rad, ringCy + rad)
        c.drawArc(ringBox, 0f, 360f, false, p)
        if (shown > 0.003f) {
            p.shader = SweepGradient(
                cx, ringCy,
                intArrayOf(teal, green, Color.parseColor("#57C98B"), teal), null
            )
            c.save(); c.rotate(-90f, cx, ringCy)
            c.drawArc(ringBox, 0f, 360f * shown.coerceIn(0f, 1f), false, p)
            c.restore(); p.shader = null
        } else {
            // Nothing processed yet: one slow, quiet arc so the screen
            // clearly reads as "working", not stuck.
            p.color = teal
            c.drawArc(ringBox, t * 360f - 90f, 64f, false, p)
        }
        p.style = Paint.Style.FILL

        // current app icon, seated in a soft disc inside the ring
        val iconR = rad * 0.46f
        p.color = Color.parseColor("#F4F8F4")
        c.drawCircle(cx, ringCy, iconR + 9 * dp, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = 1.2f * dp; p.color = hairline
        c.drawCircle(cx, ringCy, iconR + 9 * dp, p)
        p.style = Paint.Style.FILL
        val d = icon
        if (d != null) {
            d.setBounds((cx - iconR).toInt(), (ringCy - iconR).toInt(), (cx + iconR).toInt(), (ringCy + iconR).toInt())
            d.draw(c)
        } else {
            text.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            text.textSize = iconR * 0.95f; text.color = teal
            c.drawText(appName.trim().take(1).uppercase().ifBlank { "L" }, cx, ringCy + iconR * 0.34f, text)
        }

        // percent
        val pctY = cardTop + cardH * 0.64f
        text.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); text.textSize = 40 * dp * scale; text.color = ink
        c.drawText("${(shown * 100).toInt().coerceIn(0, 100)}%", cx, pctY, text)

        // current app: "Cleaning 3 of 12" over the app's name
        text.typeface = Typeface.DEFAULT; text.textSize = 13.5f * dp; text.color = muted
        val step = if (total == 0) "Getting ready…" else "$mode ${min(done + 1, total)} of $total"
        c.drawText(step, cx, pctY + 24 * dp * scale, text)
        text.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); text.textSize = 17 * dp; text.color = ink
        c.drawText(ellipsize(appName.ifBlank { "…" }, cardW - 56 * dp), cx, pctY + 48 * dp * scale, text)

        // freed-so-far pill (hibernate mode reports apps asleep instead)
        val pillText = if (hibernating) {
            if (done == 1) "1 app asleep so far" else "$done apps asleep so far"
        } else {
            "Freed so far · " + sizeText(shownFreed.toLong())
        }
        text.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); text.textSize = 14 * dp
        val pillW = text.measureText(pillText) + 36 * dp
        val pillH = 36 * dp * scale
        val pillY = pctY + 58 * dp * scale
        p.color = mint
        c.drawRoundRect(RectF(cx - pillW / 2, pillY, cx + pillW / 2, pillY + pillH), pillH / 2, pillH / 2, p)
        text.color = Color.parseColor("#0A5C46")
        c.drawText(pillText, cx, pillY + pillH / 2 + 5 * dp, text)

        // slim linear progress along the card's foot
        val barInset = 28 * dp
        val barY = cardBox.bottom - 20 * dp
        p.color = Color.parseColor("#E9EFE7")
        c.drawRoundRect(RectF(cardBox.left + barInset, barY, cardBox.right - barInset, barY + 6 * dp), 3 * dp, 3 * dp, p)
        if (shown > 0.003f) {
            p.shader = LinearGradient(
                cardBox.left + barInset, 0f, cardBox.right - barInset, 0f,
                teal, green, Shader.TileMode.CLAMP
            )
            c.drawRoundRect(
                RectF(cardBox.left + barInset, barY, cardBox.left + barInset + (cardW - barInset * 2) * shown.coerceIn(0f, 1f), barY + 6 * dp),
                3 * dp, 3 * dp, p
            )
            p.shader = null
        }

        // ---- reassurance + cancel ----
        text.typeface = Typeface.DEFAULT; text.textSize = 12.5f * dp; text.color = muted
        c.drawText(
            if (hibernating) "Apps stay installed — they just stop running."
            else "Only cache is cleared. Nothing is uninstalled, no data is erased.",
            cx, cardBox.bottom + 34 * dp, text
        )

        val bw = min(w - 80 * dp, 220 * dp); val bh = 56 * dp
        val by = h - bh - maxOf(40 * dp, h * 0.055f)
        cancelBox.set(cx - bw / 2, by, cx + bw / 2, by + bh)
        card(c, cancelBox, bh / 2, if (cancelPressed) Color.parseColor("#F1EAD9") else Color.WHITE)
        text.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); text.textSize = 16 * dp
        text.color = Color.parseColor("#C2410C")
        c.drawText("Cancel", cx, by + bh / 2 + 6 * dp, text)
        text.color = ink
    }

    /** Soft radial colour wash. */
    private fun glow(c: Canvas, x: Float, y: Float, radius: Float, color: Int) {
        p.shader = RadialGradient(x, y, radius, color, Color.TRANSPARENT, Shader.TileMode.CLAMP)
        c.drawCircle(x, y, radius, p)
        p.shader = null
    }

    /** White rounded surface with a soft drop shadow and hairline edge. */
    private fun card(c: Canvas, box: RectF, radius: Float, fill: Int) {
        p.style = Paint.Style.FILL
        p.color = Color.argb(22, 27, 36, 54)
        c.drawRoundRect(RectF(box.left, box.top + 5 * dp, box.right, box.bottom + 7 * dp), radius, radius, p)
        p.color = fill
        c.drawRoundRect(box, radius, radius, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = 1f * dp; p.color = hairline
        c.drawRoundRect(box, radius, radius, p)
        p.style = Paint.Style.FILL
    }

    private fun ellipsize(s: String, maxWidth: Float): String {
        if (text.measureText(s) <= maxWidth) return s
        var end = s.length
        while (end > 1 && text.measureText(s.substring(0, end) + "…") > maxWidth) end--
        return s.substring(0, end).trimEnd() + "…"
    }

    private fun sizeText(b: Long): String = when {
        b >= 1_000_000_000L -> String.format("%.1f GB", b / 1e9)
        b >= 1_000_000L -> String.format("%.1f MB", b / 1e6)
        b >= 1_000L -> String.format("%.0f KB", b / 1e3)
        else -> "$b B"
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.action) {
            MotionEvent.ACTION_DOWN -> {
                cancelPressed = cancelBox.contains(e.x, e.y)
                if (cancelPressed) invalidate()
            }
            MotionEvent.ACTION_UP -> {
                val hit = cancelPressed && cancelBox.contains(e.x, e.y)
                cancelPressed = false
                invalidate()
                if (hit) onCancel()
            }
            MotionEvent.ACTION_CANCEL -> { cancelPressed = false; invalidate() }
        }
        return true
    }
}
