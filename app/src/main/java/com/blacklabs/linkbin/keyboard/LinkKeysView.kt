package com.blacklabs.linkbin.keyboard

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

interface LkListener {
    fun onLkKey(key: LkKey)
    fun onSuggestion(word: String)
    fun onGlide(path: String)
    fun onPasteClip(text: String)
    fun onClipPin(text: String)
    fun onClipDelete(text: String)
    fun onEmoji(emoji: String)
    fun onKaomoji(text: String)
}

enum class LkPanel { NONE, EMOJI, CLIP, GIF }

/**
 * The keyboard surface: classic Android View + Canvas for reliability inside an IME window.
 * The service (or the settings preview) sets state fields and calls [refresh]; user actions
 * come back through [LkListener].
 */
class LinkKeysView(ctx: Context, private val listener: LkListener) : View(ctx) {

    var prefs: LinkKeysPrefs = LinkKeysPrefs(ctx)
    var theme: LinkKeysTheme = LinkKeysThemes.byIndex(0)
    var lang: String = "en"
    var mode: String = "abc"            // abc | sym | sym2
    var shifted: Boolean = false
    var capsLock: Boolean = false
    var suggestions: List<String> = emptyList()
    var statusText: String = ""
    var panel: LkPanel = LkPanel.NONE
    var emojiCategory: Int = 0
    var emojiPage: Int = 0
    var gifPage: Int = 0
    var clips: List<LinkKeysPrefs.ClipItem> = emptyList()
    var incognitoOn: Boolean = false
    var enterLabel: String = "⏎"
    var previewMode: Boolean = false

    private data class Hit(val rect: RectF, val key: LkKey?, val kind: String, val payload: String = "")
    private val hits = mutableListOf<Hit>()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val handler = Handler(Looper.getMainLooper())

    private var pressed: Hit? = null
    private var popupKey: LkKey? = null
    private var popupRect: RectF? = null
    private var alternates: List<String> = emptyList()
    private var altIndex: Int = -1
    private var altRects: List<RectF> = emptyList()
    private var longPressFired = false
    private var downX = 0f; private var downY = 0f; private var lastX = 0f
    private var glidePath = StringBuilder()
    private var gliding = false
    private val glideTrail = Path()
    private var spaceSwiping = false
    private var deleteSwiping = false
    private var bgBitmap: Bitmap? = null
    private var bgBitmapUri: String = ""

    private val longPressRunnable = Runnable {
        val hit = pressed ?: return@Runnable
        val key = hit.key ?: return@Runnable
        when {
            key.action == "delete" -> { longPressFired = true; repeatDelete() }
            key.alternates.isNotEmpty() -> {
                longPressFired = true
                alternates = key.alternates.split(' ').filter { it.isNotEmpty() }
                altIndex = 0
                invalidate()
            }
            key.action == "space" -> { longPressFired = true; listener.onLkKey(LkKey("🌐", "lang")) }
            key.action == "char:," || key.action == "char:." -> {
                longPressFired = true
                alternates = key.alternates.split(' ').filter { it.isNotEmpty() }
                altIndex = 0; invalidate()
            }
        }
    }
    private val deleteRepeat = object : Runnable {
        override fun run() {
            listener.onLkKey(LkKey("⌫", "delete"))
            handler.postDelayed(this, 55)
        }
    }
    private fun repeatDelete() { handler.removeCallbacks(deleteRepeat); handler.post(deleteRepeat) }

    fun refresh() { requestLayout(); invalidate() }
    private fun dp(v: Float): Float = v * resources.displayMetrics.density

    private fun keyHeight(): Float = dp(52f) * prefs.keyHeightPct / 100f
    private fun barHeight(): Float = dp(44f)

    private fun rows(): List<List<LkKey>> {
        val out = mutableListOf<List<LkKey>>()
        if (prefs.numberRow && mode == "abc") out += LinkKeysLayouts.numberRow()
        if (prefs.symbolRow && mode == "abc") out += LinkKeysLayouts.quickSymbolRow()
        if (prefs.arrowRow) out += LinkKeysLayouts.arrowRow()
        out += when (mode) {
            "sym" -> LinkKeysLayouts.symbolRows(1)
            "sym2" -> LinkKeysLayouts.symbolRows(2)
            else -> if (shifted || capsLock) LinkKeysLayouts.shiftedRows(lang) ?: LinkKeysLayouts.letterRows(lang)
                    else LinkKeysLayouts.letterRows(lang)
        }
        out += LinkKeysLayouts.bottomRow(lang, if (mode == "abc") "abc" else "sym", prefs.enabledLangs().size > 1, enterLabel)
        return out
    }

    private fun barsCount(): Int {
        var n = 0
        if (prefs.showToolbar) n++
        if (prefs.showSuggestionBar && prefs.suggestions) n++
        if (prefs.emojiRow) n++
        return n
    }

    override fun onMeasure(widthSpec: Int, heightSpec: Int) {
        val w = MeasureSpec.getSize(widthSpec)
        val body = if (panel != LkPanel.NONE) keyHeight() * 4.6f else rows().size * keyHeight()
        val h = (barsCount() * barHeight() + body + dp(6f) * prefs.bottomPaddingPct / 100f).toInt()
        setMeasuredDimension(w, h)
    }

    private fun typeface(): Typeface = when (prefs.fontStyle) {
        "serif" -> Typeface.SERIF
        "mono" -> Typeface.MONOSPACE
        "condensed" -> Typeface.create("sans-serif-condensed", Typeface.NORMAL)
        "rounded" -> Typeface.create("sans-serif-medium", Typeface.NORMAL)
        else -> Typeface.DEFAULT
    }

    private fun lighten(c: Int, f: Float): Int {
        fun ch(v: Int) = max(0, min(255, (v + (255 - v) * f).toInt()))
        return Color.rgb(ch(Color.red(c)), ch(Color.green(c)), ch(Color.blue(c)))
    }

    override fun onDraw(canvas: Canvas) {
        hits.clear()
        drawBackground(canvas)
        val fullW = width.toFloat()
        val contentW = if (prefs.oneHanded == "off") fullW else fullW * 0.82f
        val x0 = if (prefs.oneHanded == "right") fullW - contentW else 0f
        var y = 0f

        val bars = mutableListOf<String>()
        if (prefs.toolbarOnTop) { if (prefs.showToolbar) bars += "toolbar"; if (prefs.showSuggestionBar && prefs.suggestions) bars += "sugg" }
        else { if (prefs.showSuggestionBar && prefs.suggestions) bars += "sugg"; if (prefs.showToolbar) bars += "toolbar" }
        if (prefs.emojiRow) bars += "emojirow"
        for (bar in bars) {
            when (bar) {
                "toolbar" -> drawToolbar(canvas, x0, y, contentW)
                "sugg" -> drawSuggestions(canvas, x0, y, contentW)
                "emojirow" -> drawEmojiRow(canvas, x0, y, contentW)
            }
            y += barHeight()
        }

        if (prefs.oneHanded != "off") {
            val ex = if (prefs.oneHanded == "right") 0f else contentW
            val r = RectF(ex, y, ex + (fullW - contentW), height.toFloat())
            hits += Hit(r, LkKey("⤢", "onehand"), "key")
            textPaint.color = theme.subText; textPaint.textSize = dp(20f); textPaint.typeface = Typeface.DEFAULT
            canvas.drawText(if (prefs.oneHanded == "right") "›" else "‹", r.centerX(), r.centerY() + dp(7f), textPaint)
        }

        when (panel) {
            LkPanel.NONE -> drawKeys(canvas, x0, y, contentW)
            LkPanel.EMOJI -> drawEmojiPanel(canvas, x0, y, contentW)
            LkPanel.CLIP -> drawClipPanel(canvas, x0, y, contentW)
            LkPanel.GIF -> drawGifPanel(canvas, x0, y, contentW)
        }

        if (gliding) {
            paint.style = Paint.Style.STROKE; paint.strokeWidth = dp(5f)
            paint.color = theme.accent; paint.alpha = 170; paint.strokeCap = Paint.Cap.ROUND
            canvas.drawPath(glideTrail, paint); paint.alpha = 255; paint.style = Paint.Style.FILL
        }
        drawPopup(canvas)
    }

    private fun drawBackground(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        if (theme.bgImageUri.isNotEmpty()) {
            if (bgBitmapUri != theme.bgImageUri) {
                bgBitmapUri = theme.bgImageUri
                bgBitmap = try {
                    context.contentResolver.openInputStream(Uri.parse(theme.bgImageUri))?.use {
                        val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
                        BitmapFactory.decodeStream(it, null, opts)
                    }
                } catch (e: Exception) { null }
            }
            val bmp = bgBitmap
            if (bmp != null) {
                val scale = max(w / bmp.width, h / bmp.height)
                val dw = bmp.width * scale; val dh = bmp.height * scale
                canvas.drawBitmap(bmp, null, RectF((w - dw) / 2, (h - dh) / 2, (w + dw) / 2, (h + dh) / 2), paint)
                paint.color = theme.bg; paint.alpha = 90
                canvas.drawRect(0f, 0f, w, h, paint); paint.alpha = 255
                return
            }
        }
        // Photo-like 3-stop gradient in the theme's own direction (bgAngle), so two
        // themes sharing stops still read as different backdrops.
        val rad = Math.toRadians(theme.bgAngle.toDouble())
        val dx = kotlin.math.cos(rad).toFloat(); val dy = kotlin.math.sin(rad).toFloat()
        val span = (kotlin.math.abs(dx) * w + kotlin.math.abs(dy) * h) / 2f
        paint.shader = LinearGradient(
            w / 2 - dx * span, h / 2 - dy * span, w / 2 + dx * span, h / 2 + dy * span,
            intArrayOf(theme.bg, theme.bgMid, theme.bg2),
            floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP
        )
        paint.color = theme.bg
        canvas.drawRect(0f, 0f, w, h, paint)
        paint.shader = null
        val layer = canvas.saveLayerAlpha(0f, 0f, w, h, (theme.decorAlpha.coerceIn(0.2f, 1f) * 255).toInt())
        drawSceneDecor(canvas, w, h)
        drawOverlay(canvas, w, h)
        canvas.restoreToCount(layer)
        // Gentle scrim at the bottom so translucent keys stay readable over busy scenes.
        if (theme.scene != "minimal" && theme.keyAlpha < 0.95f) {
            paint.shader = LinearGradient(0f, h * 0.45f, 0f, h,
                Color.TRANSPARENT, if (theme.dark) 0x38000000 else 0x24FFFFFF, Shader.TileMode.CLAMP)
            canvas.drawRect(0f, h * 0.45f, w, h, paint)
            paint.shader = null
        }
    }

    /**
     * Procedural photo-style background scenes, drawn behind the keys. Deterministic
     * (seeded from the theme) so the keyboard always matches its gallery card.
     * Everything is kept soft/low-alpha; keys sit on top with their own opacity.
     */
    private fun drawSceneDecor(canvas: Canvas, w: Float, h: Float) {
        val rnd = Random(theme.seed)
        paint.style = Paint.Style.FILL
        when (theme.scene) {
            "sunset" -> {
                // Sun disc + glow, layered mountain ridges.
                val sx = w * 0.72f; val sy = h * 0.34f
                paint.shader = RadialGradient(sx, sy, w * 0.42f,
                    intArrayOf(0x66FFD9A0, 0x00FFD9A0), floatArrayOf(0f, 1f), Shader.TileMode.CLAMP)
                canvas.drawCircle(sx, sy, w * 0.42f, paint); paint.shader = null
                paint.color = 0xFFFFE3B3.toInt(); paint.alpha = 235
                canvas.drawCircle(sx, sy, dp(30f), paint)
                for (layer in 0..1) {
                    paint.color = if (layer == 0) theme.bg else theme.bg2
                    paint.alpha = if (layer == 0) 120 else 190
                    val base = h * (0.62f + layer * 0.16f)
                    val path = Path().apply {
                        moveTo(0f, h); lineTo(0f, base)
                        var x = 0f
                        while (x < w) { x += w * (0.14f + rnd.nextFloat() * 0.12f); lineTo(min(x, w), base - h * rnd.nextFloat() * 0.16f) }
                        lineTo(w, h); close()
                    }
                    canvas.drawPath(path, paint)
                }
                paint.alpha = 255
            }
            "ocean" -> {
                paint.color = 0xFFFFF3D6.toInt(); paint.alpha = 200
                canvas.drawCircle(w * 0.82f, h * 0.20f, dp(20f), paint)
                paint.style = Paint.Style.STROKE; paint.strokeCap = Paint.Cap.ROUND
                for (row in 0 until 6) {
                    paint.color = Color.WHITE; paint.alpha = 36 + row * 14
                    paint.strokeWidth = dp(2.4f)
                    val y = h * (0.38f + row * 0.11f)
                    val path = Path()
                    var x = -dp(20f)
                    path.moveTo(x, y)
                    while (x < w + dp(20f)) {
                        path.quadTo(x + dp(22f), y - dp(9f), x + dp(44f), y)
                        x += dp(44f)
                    }
                    canvas.drawPath(path, paint)
                }
                paint.style = Paint.Style.FILL; paint.alpha = 255
            }
            "forest" -> {
                paint.color = 0xFFFFF8E1.toInt(); paint.alpha = 170
                canvas.drawCircle(w * 0.16f, h * 0.18f, dp(17f), paint)
                for (layer in 0..1) {
                    paint.color = if (layer == 0) theme.bg2 else theme.bg
                    paint.alpha = if (layer == 0) 130 else 205
                    val base = h * (0.98f - layer * 0.10f)
                    var x = -dp(14f)
                    while (x < w + dp(14f)) {
                        val tw = dp(30f + rnd.nextFloat() * 26f)
                        val th = h * (0.30f + rnd.nextFloat() * 0.30f) * (1f - layer * 0.25f)
                        val path = Path().apply {
                            moveTo(x, base); lineTo(x + tw / 2, base - th); lineTo(x + tw, base); close()
                        }
                        canvas.drawPath(path, paint)
                        x += tw * 0.72f
                    }
                }
                paint.alpha = 255
            }
            "city" -> {
                // Moon + stars, building silhouettes with lit windows.
                paint.color = 0xFFFFF7DB.toInt(); paint.alpha = 225
                canvas.drawCircle(w * 0.85f, h * 0.16f, dp(15f), paint)
                paint.color = theme.bg; paint.alpha = 255
                canvas.drawCircle(w * 0.85f + dp(8f), h * 0.16f - dp(4f), dp(13f), paint)
                paint.color = Color.WHITE
                repeat(46) { paint.alpha = 60 + rnd.nextInt(150); canvas.drawCircle(rnd.nextFloat() * w, rnd.nextFloat() * h * 0.5f, dp(1.1f), paint) }
                var x = 0f
                while (x < w) {
                    val bw = dp(30f + rnd.nextFloat() * 44f)
                    val bh = h * (0.30f + rnd.nextFloat() * 0.42f)
                    paint.color = theme.bg; paint.alpha = 215
                    canvas.drawRect(x, h - bh, x + bw, h, paint)
                    paint.color = 0xFFFFD98A.toInt()
                    var wy = h - bh + dp(8f)
                    while (wy < h - dp(8f)) {
                        var wx = x + dp(5f)
                        while (wx < x + bw - dp(6f)) {
                            if (rnd.nextFloat() < 0.45f) { paint.alpha = 90 + rnd.nextInt(140); canvas.drawRect(wx, wy, wx + dp(4f), wy + dp(5.5f), paint) }
                            wx += dp(9f)
                        }
                        wy += dp(12f)
                    }
                    x += bw + dp(3f)
                }
                paint.alpha = 255
            }
            "flowers" -> {
                repeat(26) {
                    val cx = rnd.nextFloat() * w; val cy = rnd.nextFloat() * h
                    val r = dp(7f + rnd.nextFloat() * 15f)
                    paint.color = if (rnd.nextBoolean()) theme.accent else Color.WHITE
                    paint.alpha = 42 + rnd.nextInt(70)
                    for (petal in 0 until 5) {
                        val a = petal * (Math.PI * 2 / 5) + rnd.nextFloat()
                        canvas.drawCircle(cx + (kotlin.math.cos(a) * r * 0.72f).toFloat(),
                            cy + (kotlin.math.sin(a) * r * 0.72f).toFloat(), r * 0.58f, paint)
                    }
                    paint.color = 0xFFFFE08A.toInt(); paint.alpha = 120
                    canvas.drawCircle(cx, cy, r * 0.34f, paint)
                }
                paint.alpha = 255
            }
            "hearts" -> {
                // Scattered soft hearts in accent / pink / white, a few big and faint.
                val cols = intArrayOf(theme.accent, 0xFFF472B6.toInt(), Color.WHITE)
                repeat(26) {
                    val cx = rnd.nextFloat() * w; val cy = rnd.nextFloat() * h
                    val s = dp(6f + rnd.nextFloat() * 20f)
                    paint.color = cols[rnd.nextInt(cols.size)]
                    paint.alpha = 40 + rnd.nextInt(110)
                    canvas.drawPath(heartPath(cx, cy, s), paint)
                }
                paint.alpha = 255
            }
            "sports" -> {
                // Pitch mowing stripes, centre circle and halfway line.
                val stripeW = w / 8f
                for (i in 0 until 8 step 2) {
                    paint.color = Color.WHITE; paint.alpha = 16
                    canvas.drawRect(i * stripeW, 0f, (i + 1) * stripeW, h, paint)
                }
                paint.style = Paint.Style.STROKE; paint.color = Color.WHITE; paint.alpha = 95
                paint.strokeWidth = dp(2.2f)
                canvas.drawLine(w / 2, 0f, w / 2, h, paint)
                canvas.drawCircle(w / 2, h / 2, h * 0.30f, paint)
                canvas.drawRect(dp(6f), h * 0.24f, w * 0.16f, h * 0.76f, paint)
                canvas.drawRect(w - w * 0.16f, h * 0.24f, w - dp(6f), h * 0.76f, paint)
                paint.style = Paint.Style.FILL; paint.alpha = 255
                canvas.drawCircle(w / 2, h / 2, dp(3.5f), paint)
            }
            "festive" -> {
                // Pine tree with baubles, string lights, falling snow.
                val cx = w * 0.86f; val base = h * 0.96f
                paint.color = theme.bg; paint.alpha = 200
                for (tier in 0 until 3) {
                    val tw = dp(74f - tier * 18f); val ty = base - tier * h * 0.20f
                    val path = Path().apply {
                        moveTo(cx - tw / 2, ty); lineTo(cx, ty - h * 0.30f); lineTo(cx + tw / 2, ty); close()
                    }
                    canvas.drawPath(path, paint)
                }
                val baubles = intArrayOf(0xFFEF4444.toInt().toInt(), 0xFFF5C451.toInt().toInt(), 0xFF38BDF8.toInt().toInt(), 0xFFF472B6.toInt().toInt())
                repeat(22) {
                    paint.color = baubles[rnd.nextInt(baubles.size)]; paint.alpha = 200
                    canvas.drawCircle(cx + (rnd.nextFloat() - 0.5f) * dp(58f), base - rnd.nextFloat() * h * 0.62f, dp(2.6f), paint)
                }
                paint.style = Paint.Style.STROKE; paint.strokeWidth = dp(1.4f)
                for (row in 0 until 2) {
                    val y0 = h * (0.10f + row * 0.16f)
                    val path = Path().apply {
                        moveTo(0f, y0)
                        quadTo(w * 0.25f, y0 + h * 0.10f, w * 0.5f, y0)
                        quadTo(w * 0.75f, y0 + h * 0.10f, w, y0)
                    }
                    paint.color = Color.WHITE; paint.alpha = 70
                    canvas.drawPath(path, paint)
                    for (i in 0..14) {
                        val t = i / 14f
                        val lx = t * w
                        val ly = y0 + h * 0.10f * (1f - kotlin.math.abs(t * 2f % 1f * 2f - 1f)) * 0.5f + dp(5f)
                        paint.style = Paint.Style.FILL
                        paint.color = baubles[i % baubles.size]; paint.alpha = 220
                        canvas.drawCircle(lx, ly, dp(2.8f), paint)
                        paint.style = Paint.Style.STROKE
                    }
                }
                paint.style = Paint.Style.FILL; paint.color = Color.WHITE
                repeat(60) { paint.alpha = 50 + rnd.nextInt(140); canvas.drawCircle(rnd.nextFloat() * w, rnd.nextFloat() * h, dp(1.4f), paint) }
                paint.alpha = 255
            }
            "neon" -> {
                // Perspective grid + glowing orbs.
                paint.style = Paint.Style.STROKE; paint.strokeWidth = dp(1.6f)
                paint.color = theme.accent
                for (i in 0..10) {
                    paint.alpha = 34 + i * 7
                    val y = h * 0.55f + (h * 0.45f) * (i * i) / 100f
                    canvas.drawLine(0f, y, w, y, paint)
                }
                for (i in -6..6) {
                    paint.alpha = 52
                    canvas.drawLine(w / 2 + i * dp(16f), h * 0.55f, w / 2 + i * w * 0.16f, h, paint)
                }
                paint.style = Paint.Style.FILL
                repeat(5) {
                    val cx = rnd.nextFloat() * w; val cy = rnd.nextFloat() * h * 0.5f; val r = dp(26f + rnd.nextFloat() * 44f)
                    paint.shader = RadialGradient(cx, cy, r,
                        intArrayOf((theme.accent and 0x00FFFFFF) or 0x55000000, (theme.accent and 0x00FFFFFF)),
                        floatArrayOf(0f, 1f), Shader.TileMode.CLAMP)
                    canvas.drawCircle(cx, cy, r, paint)
                }
                paint.shader = null; paint.alpha = 255
            }
            "photo" -> {
                // Soft bokeh circles, like an out-of-focus photograph.
                repeat(30) {
                    val cx = rnd.nextFloat() * w; val cy = rnd.nextFloat() * h
                    val r = dp(12f + rnd.nextFloat() * 42f)
                    val col = if (rnd.nextBoolean()) theme.accent else Color.WHITE
                    paint.shader = RadialGradient(cx, cy, r,
                        intArrayOf((col and 0x00FFFFFF) or 0x4D000000, (col and 0x00FFFFFF)),
                        floatArrayOf(0f, 1f), Shader.TileMode.CLAMP)
                    canvas.drawCircle(cx, cy, r, paint)
                }
                paint.shader = null; paint.alpha = 255
            }
            "space" -> {
                paint.color = Color.WHITE
                repeat(90) { paint.alpha = 40 + rnd.nextInt(190); canvas.drawCircle(rnd.nextFloat() * w, rnd.nextFloat() * h, dp(0.8f + rnd.nextFloat() * 1.3f), paint) }
                val px = w * 0.82f; val py = h * 0.26f
                paint.shader = RadialGradient(px - dp(10f), py - dp(10f), dp(44f),
                    intArrayOf(theme.accent, theme.bg), floatArrayOf(0f, 1f), Shader.TileMode.CLAMP)
                paint.alpha = 235
                canvas.drawCircle(px, py, dp(30f), paint); paint.shader = null
                paint.style = Paint.Style.STROKE; paint.color = theme.accent; paint.alpha = 130
                paint.strokeWidth = dp(3f)
                canvas.drawOval(RectF(px - dp(52f), py - dp(13f), px + dp(52f), py + dp(13f)), paint)
                paint.style = Paint.Style.FILL; paint.alpha = 255
            }
            "gradient" -> {
                // Diagonal light sheen bands over the 3-stop blend.
                paint.color = Color.WHITE
                for (i in 0 until 3) {
                    paint.alpha = 20 - i * 5
                    val x0 = w * (0.18f + i * 0.30f)
                    val path = Path().apply {
                        moveTo(x0, h); lineTo(x0 + w * 0.34f, 0f); lineTo(x0 + w * 0.52f, 0f); lineTo(x0 + w * 0.18f, h); close()
                    }
                    canvas.drawPath(path, paint)
                }
                paint.alpha = 255
            }
            "dots" -> {
                paint.color = theme.accent; paint.alpha = 46
                val step = dp(26f); var yy = step / 2
                while (yy < h) { var xx = step / 2; while (xx < w) { canvas.drawCircle(xx, yy, dp(2.2f), paint); xx += step }; yy += step }
                paint.alpha = 255
            }
            "stripes" -> {
                paint.color = theme.accent; paint.alpha = 30; paint.strokeWidth = dp(10f)
                paint.style = Paint.Style.STROKE
                var xx = -h
                while (xx < w) { canvas.drawLine(xx, h, xx + h, 0f, paint); xx += dp(42f) }
                paint.style = Paint.Style.FILL; paint.alpha = 255
            }
            "marble" -> {
                // Soft stone veins wandering across the surface.
                paint.style = Paint.Style.STROKE; paint.strokeCap = Paint.Cap.ROUND
                for (vein in 0 until 7) {
                    paint.color = if (vein % 3 == 0) theme.accent else theme.subText
                    paint.alpha = 34 + rnd.nextInt(46)
                    paint.strokeWidth = dp(1f + rnd.nextFloat() * 2.2f)
                    val path = Path(); var x = -dp(10f); var y = rnd.nextFloat() * h
                    path.moveTo(x, y)
                    while (x < w + dp(10f)) { x += dp(34f + rnd.nextFloat() * 40f); y += (rnd.nextFloat() - 0.5f) * dp(46f); path.quadTo(x - dp(20f), y + (rnd.nextFloat() - 0.5f) * dp(30f), x, y) }
                    canvas.drawPath(path, paint)
                }
                paint.style = Paint.Style.FILL; paint.alpha = 255
            }
            "wood" -> {
                // Concentric grain arcs from an off-centre knot.
                paint.style = Paint.Style.STROKE
                val kx = w * (0.25f + rnd.nextFloat() * 0.5f); val ky = h * 0.5f
                for (ring in 1..16) {
                    paint.color = if (ring % 2 == 0) theme.bg else theme.accent
                    paint.alpha = 26 + (ring % 4) * 12
                    paint.strokeWidth = dp(3.5f)
                    canvas.drawOval(RectF(kx - ring * dp(22f), ky - ring * dp(13f), kx + ring * dp(22f), ky + ring * dp(13f)), paint)
                }
                paint.style = Paint.Style.FILL; paint.alpha = 255
            }
            "clouds" -> {
                paint.color = Color.WHITE
                repeat(14) {
                    val cx = rnd.nextFloat() * w; val cy = rnd.nextFloat() * h
                    paint.alpha = 40 + rnd.nextInt(70)
                    repeat(4) { canvas.drawCircle(cx + (rnd.nextFloat() - 0.5f) * dp(56f), cy + (rnd.nextFloat() - 0.5f) * dp(16f), dp(15f + rnd.nextFloat() * 20f), paint) }
                }
                paint.alpha = 255
            }
            "rainbow" -> {
                val cols = intArrayOf(0xFFEF4444.toInt(), 0xFFF97316.toInt(), 0xFFFACC15.toInt(), 0xFF22C55E.toInt(), 0xFF38BDF8.toInt(), 0xFFA78BFA.toInt())
                paint.style = Paint.Style.STROKE; paint.strokeWidth = dp(13f)
                cols.forEachIndexed { i, c ->
                    paint.color = c; paint.alpha = 120
                    val r = w * 0.62f - i * dp(14f)
                    canvas.drawArc(RectF(w / 2 - r, h * 0.92f - r, w / 2 + r, h * 0.92f + r), 180f, 180f, false, paint)
                }
                paint.style = Paint.Style.FILL; paint.alpha = 255
            }
            "autumn" -> {
                val cols = intArrayOf(theme.accent, 0xFFD97706.toInt(), 0xFFB45309.toInt(), 0xFFF59E0B.toInt())
                repeat(34) {
                    val cx = rnd.nextFloat() * w; val cy = rnd.nextFloat() * h; val ls = dp(7f + rnd.nextFloat() * 13f)
                    paint.color = cols[rnd.nextInt(cols.size)]; paint.alpha = 60 + rnd.nextInt(110)
                    canvas.save(); canvas.rotate(rnd.nextFloat() * 360f, cx, cy)
                    val leaf = Path().apply {
                        moveTo(cx, cy - ls); quadTo(cx + ls * 0.7f, cy, cx, cy + ls); quadTo(cx - ls * 0.7f, cy, cx, cy - ls); close()
                    }
                    canvas.drawPath(leaf, paint); canvas.restore()
                }
                paint.alpha = 255
            }
            "snow" -> {
                paint.color = Color.WHITE; paint.style = Paint.Style.STROKE; paint.strokeCap = Paint.Cap.ROUND
                repeat(40) {
                    val cx = rnd.nextFloat() * w; val cy = rnd.nextFloat() * h; val fs = dp(3f + rnd.nextFloat() * 6f)
                    paint.alpha = 70 + rnd.nextInt(150); paint.strokeWidth = dp(1.4f)
                    for (arm in 0 until 3) {
                        val a = Math.toRadians(arm * 60.0)
                        canvas.drawLine(cx - (kotlin.math.cos(a) * fs).toFloat(), cy - (kotlin.math.sin(a) * fs).toFloat(),
                            cx + (kotlin.math.cos(a) * fs).toFloat(), cy + (kotlin.math.sin(a) * fs).toFloat(), paint)
                    }
                }
                paint.style = Paint.Style.FILL; paint.alpha = 255
            }
            "grid" -> {
                paint.color = theme.accent; paint.alpha = 30; paint.strokeWidth = dp(1.2f)
                paint.style = Paint.Style.STROKE
                var gx = 0f; while (gx < w) { canvas.drawLine(gx, 0f, gx, h, paint); gx += dp(18f) }
                var gy = 0f; while (gy < h) { canvas.drawLine(0f, gy, w, gy, paint); gy += dp(18f) }
                paint.style = Paint.Style.FILL; paint.alpha = 255
            }
            else -> Unit // minimal: clean gradient only
        }
        paint.alpha = 255; paint.style = Paint.Style.FILL; paint.shader = null
    }


    /**
     * Pattern overlay — its own axis, independent of the scene, so a forest theme can be
     * dotted, ringed, starred... This is what stops backdrop variants collapsing into
     * each other. Seeded offset keeps it stable per theme.
     */
    private fun drawOverlay(canvas: Canvas, w: Float, h: Float) {
        if (theme.overlay == "none") return
        val rnd = Random(theme.seed * 7 + 13)
        val ox = rnd.nextFloat() * dp(20f); val oy = rnd.nextFloat() * dp(20f)
        paint.style = Paint.Style.FILL
        when (theme.overlay) {
            "dots" -> {
                paint.color = theme.accent; paint.alpha = 52
                var yy = oy; while (yy < h) { var xx = ox; while (xx < w) { canvas.drawCircle(xx, yy, dp(2.4f), paint); xx += dp(27f) }; yy += dp(27f) }
            }
            "stripes" -> {
                paint.color = theme.accent; paint.alpha = 34; paint.strokeWidth = dp(11f); paint.style = Paint.Style.STROKE
                var xx = -h + ox; while (xx < w) { canvas.drawLine(xx, h, xx + h, 0f, paint); xx += dp(44f) }
                paint.style = Paint.Style.FILL
            }
            "rings" -> {
                paint.color = theme.accent; paint.style = Paint.Style.STROKE; paint.strokeWidth = dp(1.6f)
                repeat(9) {
                    paint.alpha = 36 + rnd.nextInt(50)
                    canvas.drawCircle(rnd.nextFloat() * w, rnd.nextFloat() * h, dp(14f + rnd.nextFloat() * 44f), paint)
                }
                paint.style = Paint.Style.FILL
            }
            "grid" -> {
                paint.color = theme.text; paint.alpha = 26; paint.strokeWidth = dp(1.1f); paint.style = Paint.Style.STROKE
                var gx = ox; while (gx < w) { canvas.drawLine(gx, 0f, gx, h, paint); gx += dp(21f) }
                var gy = oy; while (gy < h) { canvas.drawLine(0f, gy, w, gy, paint); gy += dp(21f) }
                paint.style = Paint.Style.FILL
            }
            "waves" -> {
                paint.color = theme.accent; paint.style = Paint.Style.STROKE; paint.strokeCap = Paint.Cap.ROUND; paint.strokeWidth = dp(2f)
                for (row in 0 until 7) {
                    paint.alpha = 30 + row * 8
                    val y = h * (0.10f + row * 0.14f); val path = Path(); var x = -dp(20f)
                    path.moveTo(x, y)
                    while (x < w + dp(20f)) { path.quadTo(x + dp(24f), y - dp(10f), x + dp(48f), y); x += dp(48f) }
                    canvas.drawPath(path, paint)
                }
                paint.style = Paint.Style.FILL
            }
            "stars" -> {
                paint.color = Color.WHITE
                repeat(80) { paint.alpha = 40 + rnd.nextInt(170); canvas.drawCircle(rnd.nextFloat() * w, rnd.nextFloat() * h, dp(0.9f + rnd.nextFloat() * 1.5f), paint) }
            }
            "sparkle" -> {
                paint.color = theme.accent
                repeat(26) {
                    val cx = rnd.nextFloat() * w; val cy = rnd.nextFloat() * h; val ss = dp(4f + rnd.nextFloat() * 8f)
                    paint.alpha = 60 + rnd.nextInt(130)
                    val star = Path().apply {
                        moveTo(cx, cy - ss); quadTo(cx, cy, cx + ss, cy); quadTo(cx, cy, cx, cy + ss)
                        quadTo(cx, cy, cx - ss, cy); quadTo(cx, cy, cx, cy - ss); close()
                    }
                    canvas.drawPath(star, paint)
                }
            }
        }
        paint.alpha = 255; paint.style = Paint.Style.FILL; paint.shader = null
    }

    /** Heart outline centred on (cx, cy), roughly [s] wide and tall. */
    private fun heartPath(cx: Float, cy: Float, s: Float): Path = Path().apply {
        moveTo(cx, cy + s * 0.38f)
        cubicTo(cx - s * 0.62f, cy - s * 0.05f, cx - s * 0.34f, cy - s * 0.52f, cx, cy - s * 0.18f)
        cubicTo(cx + s * 0.34f, cy - s * 0.52f, cx + s * 0.62f, cy - s * 0.05f, cx, cy + s * 0.38f)
        close()
    }

    private fun drawBarPill(canvas: Canvas, x0: Float, y: Float, w: Float) {
        paint.color = theme.key
        paint.alpha = (theme.keyAlpha * 150f).toInt().coerceIn(50, 190)
        canvas.drawRoundRect(RectF(x0 + dp(6f), y + dp(4f), x0 + w - dp(6f), y + barHeight() - dp(4f)), dp(16f), dp(16f), paint)
        paint.alpha = 255
        if (theme.borderWidth > 0f) {
            paint.style = Paint.Style.STROKE; paint.strokeWidth = dp(0.8f)
            paint.color = if (theme.borderColor != 0) theme.borderColor else theme.subText; paint.alpha = 70
            canvas.drawRoundRect(RectF(x0 + dp(6f), y + dp(4f), x0 + w - dp(6f), y + barHeight() - dp(4f)), dp(16f), dp(16f), paint)
            paint.style = Paint.Style.FILL; paint.alpha = 255
        }
    }

    private fun drawToolbar(canvas: Canvas, x0: Float, y: Float, w: Float) {
        drawBarPill(canvas, x0, y, w)
        val items = listOf(
            LkKey("📋", "clip"), LkKey("😀", "emoji"), LkKey("GIF", "gif"), LkKey("🎤", "voice"),
            LkKey("文A", "translate"), LkKey("🔑", "vault"),
            LkKey(if (incognitoOn) "🕶" else "👁", "incognito"),
            LkKey("⚙", "settings"), LkKey("⌄", "hide")
        )
        val iw = w / items.size
        items.forEachIndexed { i, key ->
            val r = RectF(x0 + i * iw, y, x0 + (i + 1) * iw, y + barHeight())
            hits += Hit(r, key, "key")
            val active = (key.action == "incognito" && incognitoOn) ||
                (key.action == "clip" && panel == LkPanel.CLIP) ||
                (key.action == "emoji" && panel == LkPanel.EMOJI) ||
                (key.action == "gif" && panel == LkPanel.GIF)
            if (active) {
                paint.color = theme.accent; paint.alpha = 60
                canvas.drawRoundRect(RectF(r.left + dp(4f), r.top + dp(5f), r.right - dp(4f), r.bottom - dp(5f)), dp(12f), dp(12f), paint)
                paint.alpha = 255
            }
            textPaint.color = if (active) theme.accent else theme.text
            textPaint.textSize = if (key.label == "GIF" || key.label == "文A") dp(13f) else dp(19f)
            textPaint.typeface = Typeface.DEFAULT_BOLD
            canvas.drawText(key.label, r.centerX(), r.centerY() + dp(6.5f), textPaint)
        }
    }

    private fun drawSuggestions(canvas: Canvas, x0: Float, y: Float, w: Float) {
        drawBarPill(canvas, x0, y, w)
        if (suggestions.isEmpty()) {
            textPaint.color = theme.subText; textPaint.textSize = dp(13f); textPaint.typeface = Typeface.DEFAULT
            val label = when {
                incognitoOn -> "🕶 Incognito — nothing is learned or saved"
                statusText.isNotEmpty() -> statusText
                else -> "LinkKeys · ${LinkKeysLayouts.langName(lang)}"
            }
            canvas.drawText(label, x0 + w / 2, y + barHeight() / 2 + dp(4.5f), textPaint)
            return
        }
        val iw = w / 3f
        suggestions.take(3).forEachIndexed { i, word ->
            val r = RectF(x0 + i * iw, y, x0 + (i + 1) * iw, y + barHeight())
            hits += Hit(r, null, "suggestion", word)
            textPaint.color = if (i == 0) theme.accent else theme.text
            textPaint.textSize = dp(17f); textPaint.typeface = if (i == 0) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            canvas.drawText(word, r.centerX(), r.centerY() + dp(6f), textPaint)
            if (i > 0) {
                paint.color = theme.subText; paint.alpha = 70; paint.strokeWidth = dp(1f)
                canvas.drawLine(r.left, y + dp(10f), r.left, y + barHeight() - dp(10f), paint); paint.alpha = 255
            }
        }
    }

    private fun drawEmojiRow(canvas: Canvas, x0: Float, y: Float, w: Float) {
        val recents = prefs.emojiRecents().take(8)
        val items = if (recents.isEmpty()) listOf("😀", "😂", "❤️", "👍", "🙏", "🔥", "🎉", "😍") else recents
        val iw = w / items.size
        items.forEachIndexed { i, e ->
            val r = RectF(x0 + i * iw, y, x0 + (i + 1) * iw, y + barHeight())
            hits += Hit(r, null, "emoji", e)
            textPaint.textSize = dp(21f); textPaint.typeface = Typeface.DEFAULT
            canvas.drawText(e, r.centerX(), r.centerY() + dp(7.5f), textPaint)
        }
    }

    private fun cornerRadius(keyW: Float, keyH: Float): Float {
        val base = when (theme.shape) {
            "pill" -> min(keyW, keyH) / 2f
            "square" -> dp(2f)
            "circle" -> min(keyW, keyH) / 2f
            else -> dp(9f)
        }
        return base * theme.radiusScale * prefs.cornerPct / 100f
    }

    private fun drawKeys(canvas: Canvas, x0: Float, y0: Float, w: Float) {
        val kh = keyHeight()
        val gap = dp(3f) * prefs.keySpacingPct / 100f
        rows().forEachIndexed { ri, row ->
            val totalWeight = row.sumOf { it.weight.toDouble() }.toFloat()
            // Center short rows (e.g. asdf row) like real keyboards.
            val rowW = if (row.size in 8..9 && totalWeight < 10f) w * totalWeight / 10f else w
            var x = x0 + (w - rowW) / 2f
            val y = y0 + ri * kh
            for (key in row) {
                val kw = rowW * key.weight / totalWeight
                val r = RectF(x + gap / 2, y + gap / 2, x + kw - gap / 2, y + kh - gap / 2)
                hits += Hit(RectF(x, y, x + kw, y + kh), key, "key")
                val isSpecial = !key.action.startsWith("char:") && key.action != "space"
                val isPressed = pressed?.key == key && pressed?.rect?.left == x
                paint.color = when {
                    key.action == "enter" -> theme.accent
                    key.action == "shift" && (shifted || capsLock) -> theme.accent
                    isSpecial -> theme.specialKey
                    else -> theme.key
                }
                if (isPressed) paint.color = lighten(paint.color, 0.22f)
                val radius = cornerRadius(r.width(), r.height())
                val circleKey = theme.shape == "circle" && key.action.startsWith("char:") && key.label.length == 1
                val fillColor = paint.color
                // Pressed keys sit down into the board: slight inset, like a real keycap.
                val kr = if (isPressed) RectF(r.left + dp(1.2f), r.top + dp(1.6f), r.right - dp(1.2f), r.bottom - dp(0.6f)) else r
                // Drop shadow (theme strength); neon keys glow in the accent instead.
                if (theme.shadow > 0.02f) {
                    paint.color = if (theme.keyStyle == "neon") theme.accent else Color.BLACK
                    paint.alpha = (theme.shadow * if (theme.keyStyle == "neon") 120f else 90f).toInt().coerceIn(0, 170)
                    val off = dp(1.6f)
                    if (circleKey) canvas.drawCircle(kr.centerX(), kr.centerY() + off, min(kr.width(), kr.height()) / 2f, paint)
                    else canvas.drawRoundRect(RectF(kr.left, kr.top + off, kr.right, kr.bottom + off), radius, radius, paint)
                }
                // Key fill by style: matte flat, gradient/gloss/glass blend keyTop→fill,
                // outline keys are mostly transparent so the backdrop shows through.
                val baseAlpha = if (key.action == "enter") 242 else (theme.keyAlpha * 255f).toInt().coerceIn(60, 255)
                paint.alpha = when (theme.keyStyle) {
                    "outline" -> (baseAlpha * 0.38f).toInt()
                    "glass" -> (baseAlpha * 0.78f).toInt()
                    else -> baseAlpha
                }
                if (theme.keyStyle in setOf("gradient", "gloss", "glass") && key.action != "enter") {
                    paint.shader = LinearGradient(kr.left, kr.top, kr.left, kr.bottom,
                        lighten(fillColor, 0.20f), fillColor, Shader.TileMode.CLAMP)
                }
                paint.color = fillColor
                if (circleKey) {
                    canvas.drawCircle(kr.centerX(), kr.centerY(), min(kr.width(), kr.height()) / 2f, paint)
                } else {
                    canvas.drawRoundRect(kr, radius, radius, paint)
                }
                paint.shader = null; paint.alpha = 255
                // Glass/gloss top highlight: a soft sheen along the upper edge.
                if ((theme.keyStyle == "glass" || theme.keyStyle == "gloss") && !circleKey) {
                    paint.color = Color.WHITE; paint.alpha = if (theme.keyStyle == "gloss") 64 else 42
                    canvas.drawRoundRect(RectF(kr.left + dp(3f), kr.top + dp(2f), kr.right - dp(3f), kr.top + kr.height() * 0.38f), radius, radius, paint)
                    paint.alpha = 255
                }
                // Outline: theme border (neon/outline styles are defined by it), or the
                // user's key-borders setting.
                if (prefs.keyBorders || theme.borderWidth > 0f) {
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = dp(max(theme.borderWidth, if (prefs.keyBorders) 1f else 0f))
                    paint.color = if (theme.borderColor != 0) theme.borderColor else theme.subText
                    paint.alpha = when (theme.keyStyle) { "neon" -> 225; "outline" -> 205; else -> if (theme.borderColor != 0) 150 else 90 }
                    if (circleKey) canvas.drawCircle(kr.centerX(), kr.centerY(), min(kr.width(), kr.height()) / 2f - paint.strokeWidth / 2, paint)
                    else canvas.drawRoundRect(kr, radius, radius, paint)
                    paint.style = Paint.Style.FILL; paint.alpha = 255
                }
                val label = displayLabel(key)
                textPaint.color = if (key.action == "enter" || (key.action == "shift" && (shifted || capsLock))) Color.WHITE else theme.text
                textPaint.typeface = typeface()
                textPaint.textSize = when {
                    key.action == "space" -> dp(14f)
                    label.length > 2 -> dp(14f)
                    label.length == 2 -> dp(16f)
                    else -> dp(20f)
                }
                canvas.drawText(label, r.centerX(), r.centerY() + textPaint.textSize * 0.36f, textPaint)
                if (key.hint.isNotEmpty()) {
                    textPaint.color = theme.subText; textPaint.textSize = dp(10f); textPaint.typeface = Typeface.DEFAULT
                    canvas.drawText(key.hint, r.right - dp(9f), r.top + dp(13f), textPaint)
                }
                if (key.action == "shift" && capsLock) {
                    paint.color = Color.WHITE
                    canvas.drawCircle(r.centerX(), r.bottom - dp(7f), dp(2.4f), paint)
                }
                x += kw
            }
        }
    }

    fun displayLabel(key: LkKey): String {
        if (key.action.startsWith("char:") && lang == "en" && (shifted || capsLock)) return key.label.uppercase()
        return key.label
    }

    private fun panelHeader(canvas: Canvas, x0: Float, y: Float, w: Float, title: String) {
        val back = RectF(x0, y, x0 + dp(56f), y + barHeight())
        hits += Hit(back, LkKey("ABC", "panelclose"), "key")
        textPaint.color = theme.accent; textPaint.textSize = dp(15f); textPaint.typeface = Typeface.DEFAULT_BOLD
        canvas.drawText("ABC", back.centerX(), back.centerY() + dp(5f), textPaint)
        textPaint.color = theme.text; textPaint.textSize = dp(15f)
        canvas.drawText(title, x0 + w / 2, y + barHeight() / 2 + dp(5f), textPaint)
        val del = RectF(x0 + w - dp(56f), y, x0 + w, y + barHeight())
        hits += Hit(del, LkKey("⌫", "delete"), "key")
        textPaint.textSize = dp(19f)
        canvas.drawText("⌫", del.centerX(), del.centerY() + dp(6.5f), textPaint)
    }

    private fun drawEmojiPanel(canvas: Canvas, x0: Float, y0: Float, w: Float) {
        panelHeader(canvas, x0, y0, w, "Emoji")
        val catY = y0 + barHeight()
        val cats = listOf("🕘") + LinkKeysLayouts.EMOJI_CATEGORIES.map { it.first }
        val cw = w / cats.size
        cats.forEachIndexed { i, c ->
            val r = RectF(x0 + i * cw, catY, x0 + (i + 1) * cw, catY + dp(40f))
            hits += Hit(r, null, "emojicat", i.toString())
            if (i == emojiCategory) {
                paint.color = theme.accent; paint.alpha = 55
                canvas.drawRoundRect(RectF(r.left + dp(3f), r.top + dp(3f), r.right - dp(3f), r.bottom - dp(3f)), dp(10f), dp(10f), paint)
                paint.alpha = 255
            }
            textPaint.textSize = dp(19f); textPaint.typeface = Typeface.DEFAULT
            canvas.drawText(c, r.centerX(), r.centerY() + dp(6.5f), textPaint)
        }
        val items = if (emojiCategory == 0) prefs.emojiRecents().ifEmpty { listOf("😀", "😂", "❤️", "👍", "🙏", "🔥", "🎉", "😍") }
                    else LinkKeysLayouts.EMOJI_CATEGORIES[emojiCategory - 1].second.split(' ')
        val cols = 8
        val cellW = w / cols; val cellH = dp(46f)
        val startY = catY + dp(42f)
        val maxRows = ((height - startY) / cellH).toInt().coerceAtLeast(1)
        val perPage = cols * maxRows
        val pages = max(1, (items.size + perPage - 1) / perPage)
        if (emojiPage >= pages) emojiPage = 0
        if (pages > 1) {
            textPaint.color = theme.subText; textPaint.textSize = dp(12f); textPaint.typeface = Typeface.DEFAULT
            canvas.drawText("Page ${emojiPage + 1}/$pages · tap the category again for more", x0 + w / 2, height - dp(6f), textPaint)
        }
        items.drop(emojiPage * perPage).take(perPage).forEachIndexed { i, e ->
            val cx = x0 + (i % cols) * cellW; val cy = startY + (i / cols) * cellH
            val r = RectF(cx, cy, cx + cellW, cy + cellH)
            hits += Hit(r, null, "emoji", e)
            textPaint.textSize = dp(24f)
            canvas.drawText(e, r.centerX(), r.centerY() + dp(8.5f), textPaint)
        }
    }

    private fun drawClipPanel(canvas: Canvas, x0: Float, y0: Float, w: Float) {
        panelHeader(canvas, x0, y0, w, "Clipboard")
        var y = y0 + barHeight() + dp(4f)
        if (clips.isEmpty()) {
            textPaint.color = theme.subText; textPaint.textSize = dp(14f); textPaint.typeface = Typeface.DEFAULT
            canvas.drawText("Nothing copied yet. Copy text anywhere and it will appear here.", x0 + w / 2, y + dp(30f), textPaint)
            return
        }
        val rowH = dp(52f)
        for (item in clips) {
            if (y + rowH > height) break
            val r = RectF(x0 + dp(8f), y, x0 + w - dp(8f), y + rowH - dp(6f))
            paint.color = theme.key
            canvas.drawRoundRect(r, dp(12f), dp(12f), paint)
            hits += Hit(RectF(r.left, r.top, r.right - dp(96f), r.bottom), null, "clip", item.text)
            textPaint.color = theme.text; textPaint.textSize = dp(14f); textPaint.typeface = Typeface.DEFAULT
            textPaint.textAlign = Paint.Align.LEFT
            val oneLine = item.text.replace('\n', ' ')
            val shown = if (oneLine.length > 42) oneLine.take(42) + "…" else oneLine
            canvas.drawText((if (item.pinned) "📌 " else "") + shown, r.left + dp(14f), r.centerY() + dp(5f), textPaint)
            textPaint.textAlign = Paint.Align.CENTER
            val pinR = RectF(r.right - dp(96f), r.top, r.right - dp(48f), r.bottom)
            val delR = RectF(r.right - dp(48f), r.top, r.right, r.bottom)
            hits += Hit(pinR, null, "clippin", item.text)
            hits += Hit(delR, null, "clipdel", item.text)
            textPaint.textSize = dp(17f)
            canvas.drawText(if (item.pinned) "📍" else "📌", pinR.centerX(), pinR.centerY() + dp(6f), textPaint)
            canvas.drawText("🗑", delR.centerX(), delR.centerY() + dp(6f), textPaint)
            y += rowH
        }
    }

    private fun drawGifPanel(canvas: Canvas, x0: Float, y0: Float, w: Float) {
        panelHeader(canvas, x0, y0, w, "Stickers & text art")
        textPaint.color = theme.subText; textPaint.textSize = dp(12.5f); textPaint.typeface = Typeface.DEFAULT
        canvas.drawText("GIF search needs an online GIF service key, which LinkBin doesn't bundle —", x0 + w / 2, y0 + barHeight() + dp(16f), textPaint)
        canvas.drawText("so here are offline kaomoji stickers instead. Tap one to insert it.", x0 + w / 2, y0 + barHeight() + dp(33f), textPaint)
        val cols = 3
        val cellW = w / cols; val cellH = dp(48f)
        val startY = y0 + barHeight() + dp(44f)
        val maxRows = ((height - startY) / cellH).toInt().coerceAtLeast(1)
        val perPage = cols * maxRows
        val pages = max(1, (LinkKeysLayouts.KAOMOJI.size + perPage - 1) / perPage)
        if (gifPage >= pages) gifPage = 0
        if (pages > 1) {
            textPaint.color = theme.accent; textPaint.textSize = dp(12.5f); textPaint.typeface = Typeface.DEFAULT_BOLD
            val more = RectF(x0 + w / 2 - dp(70f), height - dp(26f), x0 + w / 2 + dp(70f), height.toFloat())
            hits += Hit(more, null, "gifpage")
            canvas.drawText("More stickers ${gifPage + 1}/$pages ›", more.centerX(), more.centerY() + dp(4f), textPaint)
        }
        LinkKeysLayouts.KAOMOJI.drop(gifPage * perPage).take(perPage).forEachIndexed { i, k ->
            val cx = x0 + (i % cols) * cellW; val cy = startY + (i / cols) * cellH
            val r = RectF(cx + dp(4f), cy + dp(3f), cx + cellW - dp(4f), cy + cellH - dp(3f))
            paint.color = theme.key
            canvas.drawRoundRect(r, dp(12f), dp(12f), paint)
            hits += Hit(r, null, "kaomoji", k)
            textPaint.color = theme.text; textPaint.textSize = dp(15f)
            canvas.drawText(k, r.centerX(), r.centerY() + dp(5.5f), textPaint)
        }
    }

    private fun drawPopup(canvas: Canvas) {
        val hit = pressed ?: return
        val key = hit.key ?: return
        if (alternates.isNotEmpty()) {
            val cell = dp(46f)
            val totalW = cell * alternates.size
            var sx = (hit.rect.centerX() - totalW / 2).coerceIn(dp(4f), max(dp(4f), width - totalW - dp(4f)))
            val top = hit.rect.top - dp(58f)
            altRects = alternates.map { RectF(sx, top, sx + cell, top + dp(52f)).also { sx += cell } }
            paint.color = theme.key
            canvas.drawRoundRect(RectF(altRects.first().left, top, altRects.last().right, top + dp(52f)), dp(12f), dp(12f), paint)
            alternates.forEachIndexed { i, a ->
                if (i == altIndex) {
                    paint.color = theme.accent
                    canvas.drawRoundRect(altRects[i], dp(12f), dp(12f), paint)
                }
                textPaint.color = if (i == altIndex) Color.WHITE else theme.text
                textPaint.textSize = dp(21f); textPaint.typeface = typeface()
                canvas.drawText(if (shifted || capsLock) a.uppercase() else a, altRects[i].centerX(), altRects[i].centerY() + dp(7.5f), textPaint)
            }
            return
        }
        if (!prefs.keyPopup || prefs.popupStyle == "none" || previewMode) return
        if (!key.action.startsWith("char:") || key.label.length != 1) return
        val r = hit.rect
        val pw = r.width() * 1.25f; val ph = dp(58f)
        val left = (r.centerX() - pw / 2).coerceIn(dp(2f), max(dp(2f), width - pw - dp(2f)))
        val top = max(dp(2f), r.top - ph - dp(4f))
        popupRect = RectF(left, top, left + pw, top + ph)
        paint.color = Color.BLACK; paint.alpha = 70
        canvas.drawRoundRect(RectF(left, top + dp(3f), left + pw, top + ph + dp(3f)), dp(14f), dp(14f), paint)
        paint.alpha = 255
        paint.color = if (prefs.popupStyle == "flat") theme.specialKey else theme.accent
        canvas.drawRoundRect(popupRect!!, dp(14f), dp(14f), paint)
        val tail = Path().apply {
            moveTo(r.centerX() - dp(7f), top + ph - dp(1f)); lineTo(r.centerX() + dp(7f), top + ph - dp(1f))
            lineTo(r.centerX(), top + ph + dp(8f)); close()
        }
        canvas.drawPath(tail, paint)
        textPaint.color = Color.WHITE; textPaint.textSize = dp(30f); textPaint.typeface = typeface()
        canvas.drawText(displayLabel(key), popupRect!!.centerX(), popupRect!!.centerY() + dp(11f), textPaint)
    }

    private fun hitAt(x: Float, y: Float): Hit? = hits.lastOrNull { it.rect.contains(x, y) }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x; downY = event.y; lastX = event.x
                longPressFired = false; gliding = false; spaceSwiping = false; deleteSwiping = false
                glidePath = StringBuilder(); glideTrail.reset()
                pressed = hitAt(event.x, event.y)
                val key = pressed?.key
                if (key != null && key.action.startsWith("char:") && key.label.length == 1 && key.label[0].isLetter() && mode == "abc" && lang == "en") {
                    glidePath.append(key.label.lowercase())
                    glideTrail.moveTo(event.x, event.y)
                }
                if (key != null) handler.postDelayed(longPressRunnable, 380)
                invalidate()
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = event.x - downX
                if (alternates.isNotEmpty()) {
                    val idx = altRects.indexOfFirst { event.x >= it.left && event.x < it.right }
                    if (idx >= 0 && idx != altIndex) { altIndex = idx; invalidate() }
                    return true
                }
                val key = pressed?.key
                if (key?.action == "space" && prefs.spaceCursor && abs(dx) > dp(14f)) {
                    spaceSwiping = true
                    val step = dp(16f)
                    while (event.x - lastX > step) { listener.onLkKey(LkKey("▶", "right")); lastX += step }
                    while (lastX - event.x > step) { listener.onLkKey(LkKey("◀", "left")); lastX -= step }
                    return true
                }
                if (key?.action == "delete" && prefs.swipeDeleteWord && dx < -dp(40f) && !deleteSwiping) {
                    deleteSwiping = true
                    handler.removeCallbacks(longPressRunnable)
                    listener.onLkKey(LkKey("⌫", "deleteword"))
                    return true
                }
                if (prefs.glide && glidePath.isNotEmpty() && panel == LkPanel.NONE) {
                    val over = hitAt(event.x, event.y)?.key
                    if (over != null && over.action.startsWith("char:") && over.label.length == 1 && over.label[0].isLetter()) {
                        val c = over.label.lowercase()
                        if (glidePath.lastOrNull()?.toString() != c) {
                            glidePath.append(c)
                            if (glidePath.length >= 3) {
                                if (!gliding) { gliding = true; handler.removeCallbacks(longPressRunnable) }
                                glideTrail.lineTo(event.x, event.y)
                                invalidate()
                            }
                        }
                    }
                }
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                handler.removeCallbacks(longPressRunnable)
                handler.removeCallbacks(deleteRepeat)
                val hit = pressed
                pressed = null
                if (event.actionMasked == MotionEvent.ACTION_CANCEL) {
                    alternates = emptyList(); gliding = false; invalidate(); return true
                }
                when {
                    alternates.isNotEmpty() -> {
                        val chosen = alternates.getOrNull(altIndex)
                        alternates = emptyList(); altIndex = -1
                        if (chosen != null) listener.onLkKey(LkKey(chosen, "char:$chosen"))
                    }
                    gliding && glidePath.length >= 3 -> listener.onGlide(glidePath.toString())
                    longPressFired || spaceSwiping || deleteSwiping -> Unit
                    hit != null -> when (hit.kind) {
                        "key" -> hit.key?.let { listener.onLkKey(it) }
                        "suggestion" -> listener.onSuggestion(hit.payload)
                        "emoji" -> listener.onEmoji(hit.payload)
                        "emojicat" -> {
                            val cat = hit.payload.toIntOrNull() ?: 0
                            if (cat == emojiCategory) emojiPage++ else { emojiCategory = cat; emojiPage = 0 }
                            invalidate()
                        }
                        "gifpage" -> { gifPage++; invalidate() }
                        "clip" -> listener.onPasteClip(hit.payload)
                        "clippin" -> listener.onClipPin(hit.payload)
                        "clipdel" -> listener.onClipDelete(hit.payload)
                        "kaomoji" -> listener.onKaomoji(hit.payload)
                    }
                }
                gliding = false
                invalidate()
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun onDetachedFromWindow() {
        handler.removeCallbacksAndMessages(null)
        super.onDetachedFromWindow()
    }
}
