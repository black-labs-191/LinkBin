package com.blacklabs.linkbin.office

import android.graphics.Typeface
import android.text.Layout
import android.text.Spannable
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.AbsoluteSizeSpan
import android.text.style.AlignmentSpan
import android.text.style.BackgroundColorSpan
import android.text.style.BulletSpan
import android.text.style.ForegroundColorSpan
import android.text.style.LeadingMarginSpan
import android.text.style.RelativeSizeSpan
import android.text.style.StrikethroughSpan
import android.text.style.StyleSpan
import android.text.style.TypefaceSpan
import android.text.style.UnderlineSpan
import android.text.style.ImageSpan
import android.text.style.QuoteSpan
import android.text.style.URLSpan
import android.graphics.drawable.BitmapDrawable
import android.graphics.BitmapFactory

/** Marks a heading paragraph (1..3, 9 = title) so it survives editing and saves back to Word. */
class HeadingSpan(val level: Int) : RelativeSizeSpan(when (level) { 9 -> 2.0f; 1 -> 1.6f; 2 -> 1.35f; else -> 1.18f })

/** Numbered list paragraph. */
class NumberSpan(val number: Int) : LeadingMarginSpan {
    override fun getLeadingMargin(first: Boolean) = 56
    override fun drawLeadingMargin(
        c: android.graphics.Canvas, p: android.graphics.Paint, x: Int, dir: Int, top: Int, baseline: Int, bottom: Int,
        text: CharSequence, start: Int, end: Int, first: Boolean, layout: Layout?
    ) {
        if (first && (text as? Spanned)?.getSpanStart(this) == start) c.drawText("$number.", (x + dir * 8).toFloat(), baseline.toFloat(), p)
    }
}

/** Marks a table-row paragraph; cells are tab-separated. */
class TableSpan : LeadingMarginSpan {
    override fun getLeadingMargin(first: Boolean) = 18
    override fun drawLeadingMargin(c: android.graphics.Canvas, p: android.graphics.Paint, x: Int, dir: Int, top: Int, baseline: Int, bottom: Int, text: CharSequence, start: Int, end: Int, first: Boolean, layout: Layout?) {
        val old = p.color
        p.color = 0xFF9AA7BD.toInt()
        c.drawRect((x + dir * 2).toFloat(), top.toFloat(), (x + dir * 6).toFloat(), bottom.toFloat(), p)
        p.color = old
    }
}

/** Bordered text box paragraph. */
class BoxSpan : QuoteSpan()

/** Page break paragraph. */
class PageBreakSpan

class AlignSpan(val align: Int)

/** Line spacing multiple for a paragraph (kept for round-trip; drawn approximately). */
class LineSpacingSpan(val multiple: Float)

/** Converts between the Word model and the styled text the editor works on. */
object DocSpans {
    private const val EXCL = Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
    private const val INCL = Spanned.SPAN_EXCLUSIVE_INCLUSIVE

    fun toSpannable(doc: DocModel, density: Float): SpannableStringBuilder {
        val sb = SpannableStringBuilder()
        var number = 0
        doc.paras.forEachIndexed { idx, p ->
            val pStart = sb.length
            if (p.pageBreak && p.text.isEmpty()) sb.append('\u000C')
            for (r in p.runs) {
                val s = sb.length
                if (r.image != null) {
                    sb.append('\uFFFC')
                    val bmp = try { BitmapFactory.decodeFile(r.image) } catch (e: Exception) { null }
                    if (bmp != null) {
                        val w = minOf(bmp.width, (320 * density).toInt())
                        val h = if (bmp.width > 0) w * bmp.height / bmp.width else w
                        val d = BitmapDrawable(android.content.res.Resources.getSystem(), bmp)
                        d.setBounds(0, 0, w, h)
                        sb.setSpan(ImageSpan(d, r.image), s, sb.length, EXCL)
                    }
                    continue
                }
                sb.append(r.text)
                val e = sb.length
                if (e == s) continue
                if (r.bold && r.italic) sb.setSpan(StyleSpan(Typeface.BOLD_ITALIC), s, e, INCL)
                else if (r.bold) sb.setSpan(StyleSpan(Typeface.BOLD), s, e, INCL)
                else if (r.italic) sb.setSpan(StyleSpan(Typeface.ITALIC), s, e, INCL)
                if (r.underline) sb.setSpan(UnderlineSpan(), s, e, INCL)
                if (r.strike) sb.setSpan(StrikethroughSpan(), s, e, INCL)
                if (r.size != null && p.heading == 0) sb.setSpan(AbsoluteSizeSpan((r.size * 1.33f).toInt(), true), s, e, INCL)
                if (r.color != null) sb.setSpan(ForegroundColorSpan(r.color), s, e, INCL)
                if (r.highlight != null) sb.setSpan(BackgroundColorSpan(r.highlight), s, e, INCL)
                if (r.link != null) {
                    sb.setSpan(URLSpan(r.link), s, e, EXCL)
                    sb.setSpan(ForegroundColorSpan(0xFF0563C1.toInt()), s, e, EXCL)
                    sb.setSpan(UnderlineSpan(), s, e, EXCL)
                }
                if (r.font != null) {
                    val fam = when { r.font.contains("Courier", true) || r.font.contains("Mono", true) -> "monospace"; r.font.contains("Times", true) || r.font.contains("Georgia", true) || r.font.contains("Serif", true) && !r.font.contains("Sans", true) -> "serif"; else -> null }
                    if (fam != null) sb.setSpan(TypefaceSpan(fam), s, e, INCL)
                }
            }
            val pEnd = sb.length
            if (idx < doc.paras.size - 1) sb.append('\n')
            val pe = maxOf(pEnd, pStart)
            val paraEnd = if (idx < doc.paras.size - 1) pe + 1 else pe
            if (paraEnd > pStart) {
                if (p.align != 0) { sb.setSpan(AlignmentSpan.Standard(alignOf(p.align)), pStart, paraEnd, Spanned.SPAN_PARAGRAPH); sb.setSpan(AlignSpan(p.align), pStart, paraEnd, Spanned.SPAN_PARAGRAPH) }
                if (p.heading != 0) {
                    sb.setSpan(HeadingSpan(p.heading), pStart, paraEnd, Spanned.SPAN_PARAGRAPH)
                    sb.setSpan(StyleSpan(Typeface.BOLD), pStart, paraEnd, Spanned.SPAN_PARAGRAPH)
                }
                if (p.table) sb.setSpan(TableSpan(), pStart, paraEnd, Spanned.SPAN_PARAGRAPH)
                if (p.box) sb.setSpan(BoxSpan(), pStart, paraEnd, Spanned.SPAN_PARAGRAPH)
                if (p.pageBreak) sb.setSpan(PageBreakSpan(), pStart, paraEnd, Spanned.SPAN_PARAGRAPH)
                if (p.lineSpacing != 1f) sb.setSpan(LineSpacingSpan(p.lineSpacing), pStart, paraEnd, Spanned.SPAN_PARAGRAPH)
                if (p.list == 1) { sb.setSpan(BulletSpan((14 * density).toInt()), pStart, paraEnd, Spanned.SPAN_PARAGRAPH); number = 0 }
                else if (p.list == 2) { number++; sb.setSpan(NumberSpan(number), pStart, paraEnd, Spanned.SPAN_PARAGRAPH) }
                else number = 0
            }
        }
        return sb
    }

    private fun alignOf(a: Int): Layout.Alignment = when (a) { 1 -> Layout.Alignment.ALIGN_CENTER; 2 -> Layout.Alignment.ALIGN_OPPOSITE; else -> Layout.Alignment.ALIGN_NORMAL }

    fun fromSpanned(text: Spanned): DocModel {
        val paras = ArrayList<Para>()
        var start = 0
        val s = text.toString()
        while (start <= s.length) {
            var end = s.indexOf('\n', start)
            if (end < 0) end = s.length
            paras.add(para(text, start, end))
            start = end + 1
            if (end == s.length) break
        }
        if (paras.isEmpty()) paras.add(Para(listOf(Run(""))))
        return DocModel(paras)
    }

    private fun para(t: Spanned, start: Int, end: Int): Para {
        val probeEnd = if (end > start) end else minOf(end + 1, t.length)
        val align = t.getSpans(start, probeEnd, AlignSpan::class.java).firstOrNull()?.align ?: t.getSpans(start, probeEnd, AlignmentSpan::class.java).lastOrNull()?.alignment.let {
            when (it) { Layout.Alignment.ALIGN_CENTER -> 1; Layout.Alignment.ALIGN_OPPOSITE -> 2; else -> 0 }
        }
        val heading = t.getSpans(start, probeEnd, HeadingSpan::class.java).firstOrNull()?.level ?: 0
        val list = when {
            t.getSpans(start, probeEnd, BulletSpan::class.java).isNotEmpty() -> 1
            t.getSpans(start, probeEnd, NumberSpan::class.java).isNotEmpty() -> 2
            else -> 0
        }
        val table = t.getSpans(start, probeEnd, TableSpan::class.java).isNotEmpty()
        val box = t.getSpans(start, probeEnd, BoxSpan::class.java).isNotEmpty()
        val pageBreak = t.getSpans(start, probeEnd, PageBreakSpan::class.java).isNotEmpty()
        val lineSpacing = t.getSpans(start, probeEnd, LineSpacingSpan::class.java).firstOrNull()?.multiple ?: 1f
        val runs = ArrayList<Run>()
        var i = start
        while (i < end) {
            var next = t.nextSpanTransition(i, end, Any::class.java)
            if (next <= i) next = end
            val bold = heading == 0 && t.getSpans(i, next, StyleSpan::class.java).any { covers(t, it, i, next) && (it.style == Typeface.BOLD || it.style == Typeface.BOLD_ITALIC) }
            val italic = t.getSpans(i, next, StyleSpan::class.java).any { covers(t, it, i, next) && (it.style == Typeface.ITALIC || it.style == Typeface.BOLD_ITALIC) }
            val under = t.getSpans(i, next, UnderlineSpan::class.java).any { covers(t, it, i, next) }
            val strike = t.getSpans(i, next, StrikethroughSpan::class.java).any { covers(t, it, i, next) }
            val size = t.getSpans(i, next, AbsoluteSizeSpan::class.java).lastOrNull { covers(t, it, i, next) }?.let { (if (it.dip) it.size else it.size / 2) / 1.33f }
            val color = t.getSpans(i, next, ForegroundColorSpan::class.java).lastOrNull { covers(t, it, i, next) }?.foregroundColor
            val hl = t.getSpans(i, next, BackgroundColorSpan::class.java).lastOrNull { covers(t, it, i, next) }?.backgroundColor
            val font = t.getSpans(i, next, TypefaceSpan::class.java).lastOrNull { covers(t, it, i, next) }?.family?.let {
                when (it) { "monospace" -> "Courier New"; "serif" -> "Times New Roman"; else -> null }
            }
            val img = t.getSpans(i, next, ImageSpan::class.java).firstOrNull { covers(t, it, i, next) }
            val link = t.getSpans(i, next, URLSpan::class.java).firstOrNull { covers(t, it, i, next) }?.url
            if (img?.source != null) runs.add(Run("", image = img.source))
            else runs.add(Run(t.subSequence(i, next).toString().replace("\u000C", ""), bold, italic, under, strike, size, color, hl, font, link))
            i = next
        }
        if (runs.isEmpty()) runs.add(Run(""))
        return Para(mergeRuns(runs), align, heading, list, table, box, pageBreak, lineSpacing)
    }

    private fun covers(t: Spanned, span: Any, s: Int, e: Int) = t.getSpanStart(span) <= s && t.getSpanEnd(span) >= e

    private fun mergeRuns(r: List<Run>): List<Run> {
        val out = ArrayList<Run>()
        for (x in r) {
            val last = out.lastOrNull()
            if (last != null && last.copy(text = "") == x.copy(text = "")) out[out.size - 1] = last.copy(text = last.text + x.text) else out.add(x)
        }
        return out
    }

    /** Plain text files (.txt, .md) keep no formatting. */
    fun plain(text: CharSequence) = text.toString()
}
