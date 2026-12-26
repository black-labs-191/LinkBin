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
                paint.color = theme.bg; paint.alpha = 120
                canvas.drawRect(0f, 0f, w, h, paint); paint.alpha = 255
                return
            }
        }
        when (theme.pattern) {
            "vgrad" -> paint.shader = LinearGradient(0f, 0f, 0f, h, theme.bg, theme.bg2, Shader.TileMode.CLAMP)
            "dgrad" -> paint.shader = LinearGradient(0f, 0f, w, h, theme.bg, theme.bg2, Shader.TileMode.CLAMP)
            "glow" -> paint.shader = RadialGradient(w / 2, h * 0.35f, max(w, h) * 0.75f, theme.bg2, theme.bg, Shader.TileMode.CLAMP)
            else -> paint.shader = null
        }
        paint.color = theme.bg
        canvas.drawRect(0f, 0f, w, h, paint)
        paint.shader = null
        when (theme.pattern) {
            "dots" -> {
                paint.color = theme.accent; paint.alpha = 46
                val step = dp(26f); var yy = step / 2
                while (yy < h) { var xx = step / 2; while (xx < w) { canvas.drawCircle(xx, yy, dp(2.2f), paint); xx += step }; yy += step }
                paint.alpha = 255
            }
            "stripes" -> {
                paint.color = theme.accent; paint.alpha = 30; paint.strokeWidth = dp(10f)
                var xx = -h
                while (xx < w) { canvas.drawLine(xx, h, xx + h, 0f, paint); xx += dp(42f) }
                paint.alpha = 255
            }
        }
    }

    private fun drawToolbar(canvas: Canvas, x0: Float, y: Float, w: Float) {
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
        return base * prefs.cornerPct / 100f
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
                if (theme.shape == "circle" && key.action.startsWith("char:") && key.label.length == 1) {
                    val rad = min(r.width(), r.height()) / 2f
                    canvas.drawCircle(r.centerX(), r.centerY(), rad, paint)
                } else {
                    canvas.drawRoundRect(r, radius, radius, paint)
                }
                if (prefs.keyBorders) {
                    paint.style = Paint.Style.STROKE; paint.strokeWidth = dp(1f); paint.color = theme.subText; paint.alpha = 90
                    canvas.drawRoundRect(r, radius, radius, paint)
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
        paint.color = if (prefs.popupStyle == "flat") theme.specialKey else theme.accent
        canvas.drawRoundRect(popupRect!!, dp(14f), dp(14f), paint)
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
