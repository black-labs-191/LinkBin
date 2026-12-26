package com.blacklabs.linkbin.office

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.exifinterface.media.ExifInterface
import java.io.File

/** A4 at 72 dpi, the page size PdfDocument works in. */
private const val PW = 595
private const val PH = 842

/** Creating PDFs: from sheets, documents and images, merging and rebuilding PDFs. */
object OfficePdf {

    fun sheetToPdf(wb: Workbook, sheet: Sheet, out: File) {
        val doc = PdfDocument()
        val ev = Formula(wb, sheet)
        val rows = sheet.usedRows().coerceAtLeast(1)
        val cols = sheet.usedCols().coerceAtLeast(1)
        val margin = 28f
        val widths = (0 until cols).map { ((sheet.colWidths[it] ?: 96f) * 0.62f).coerceIn(30f, 260f) }
        val totalW = widths.sum()
        val landscape = totalW > PW - 2 * margin
        val pw = if (landscape) PH else PW
        val ph = if (landscape) PW else PH
        val scale = minOf(1f, (pw - 2 * margin) / totalW)
        val rowH = 18f * scale.coerceAtLeast(0.6f)
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 9f * scale.coerceAtLeast(0.6f) }
        val line = Paint().apply { color = Color.rgb(205, 210, 218); strokeWidth = 0.5f; style = Paint.Style.STROKE }
        val fill = Paint()
        val perPage = ((ph - 2 * margin) / rowH).toInt().coerceAtLeast(1)
        var r = 0
        var pageNo = 1
        while (r < rows) {
            val page = doc.startPage(PdfDocument.PageInfo.Builder(pw, ph, pageNo++).create())
            val c = page.canvas
            var y = margin
            val end = minOf(rows, r + perPage)
            for (rr in r until end) {
                var x = margin
                for (cc in 0 until cols) {
                    val w = widths[cc] * scale
                    val st = sheet.style(rr, cc)
                    if (st.fill != null) { fill.color = st.fill.toInt(); c.drawRect(x, y, x + w, y + rowH, fill) }
                    c.drawRect(x, y, x + w, y + rowH, line)
                    val v = ev.value(rr, cc)
                    val txt = Fmt.show(v, st.format)
                    if (txt.isNotEmpty()) {
                        paint.color = st.color?.toInt() ?: Color.rgb(27, 31, 39)
                        paint.typeface = Typeface.create(Typeface.DEFAULT, when { st.bold && st.italic -> Typeface.BOLD_ITALIC; st.bold -> Typeface.BOLD; st.italic -> Typeface.ITALIC; else -> Typeface.NORMAL })
                        val tw = paint.measureText(txt)
                        val align = if (st.align != 0) st.align else if (v is Double) 3 else 1
                        val tx = when (align) { 2 -> x + (w - tw) / 2; 3 -> x + w - 3 - tw; else -> x + 3 }
                        c.save(); c.clipRect(x, y, x + w, y + rowH)
                        c.drawText(txt, tx, y + rowH * 0.7f, paint)
                        c.restore()
                    }
                    x += w
                }
                y += rowH
            }
            doc.finishPage(page)
            r = end
        }
        out.outputStream().use { doc.writeTo(it) }
        doc.close()
    }

    /** Lays styled text (a Word document) out on A4 pages. */
    fun textToPdf(text: CharSequence, out: File, fontSize: Float = 11f, pageW: Int = PW, pageH: Int = PH, marginPt: Int = 56) {
        val doc = PdfDocument()
        val margin = marginPt.coerceIn(18, 144)
        val width = pageW - 2 * margin
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = fontSize; color = Color.BLACK }
        @Suppress("DEPRECATION")
        val layout = if (android.os.Build.VERSION.SDK_INT >= 23)
            StaticLayout.Builder.obtain(text, 0, text.length, paint, width).setAlignment(Layout.Alignment.ALIGN_NORMAL).setLineSpacing(2f, 1.1f).build()
        else StaticLayout(text, paint, width, Layout.Alignment.ALIGN_NORMAL, 1.1f, 2f, false)
        val contentH = pageH - 2 * margin
        var top = 0
        var pageNo = 1
        while (top < layout.height || pageNo == 1) {
            // do not cut a line in half: end the page at the last full line
            val lastLine = layout.getLineForVertical(top + contentH)
            var bottom = layout.getLineBottom(lastLine)
            if (bottom > top + contentH && lastLine > 0) bottom = layout.getLineTop(lastLine)
            if (bottom <= top) bottom = top + contentH
            val page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNo++).create())
            val c = page.canvas
            c.save()
            c.drawColor(Color.WHITE)
            // footer page number
            val fp = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 9f; color = Color.GRAY; textAlign = Paint.Align.CENTER }
            c.drawText((pageNo - 1).toString(), pageW / 2f, (pageH - margin / 2).toFloat(), fp)
            c.translate(margin.toFloat(), (margin - top).toFloat())
            c.clipRect(0, top, width, bottom)
            layout.draw(c)
            c.restore()
            doc.finishPage(page)
            top = bottom
            if (pageNo > 2000) break
        }
        out.outputStream().use { doc.writeTo(it) }
        doc.close()
    }

    /** Decodes a picture at a sensible size and turns it upright using its EXIF data. */
    fun loadUpright(ctx: Context, uri: Uri, maxSide: Int = 2000): Bitmap? {
        val cr = ctx.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (bounds.outWidth / sample > maxSide || bounds.outHeight / sample > maxSide) sample *= 2
        val bmp = cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }) } ?: return null
        val rot = try { cr.openInputStream(uri)?.use { ExifInterface(it).rotationDegrees } ?: 0 } catch (e: Exception) { 0 }
        if (rot == 0) return bmp
        val m = Matrix().apply { postRotate(rot.toFloat()) }
        return Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
    }

    fun loadUpright(file: File, maxSide: Int = 2000): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        var sample = 1
        while (bounds.outWidth / sample > maxSide || bounds.outHeight / sample > maxSide) sample *= 2
        val bmp = BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return null
        val rot = try { ExifInterface(file.path).rotationDegrees } catch (e: Exception) { 0 }
        if (rot == 0) return bmp
        val m = Matrix().apply { postRotate(rot.toFloat()) }
        return Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
    }

    /** One picture per A4 page, fitted with a margin. */
    fun imagesToPdf(bitmaps: Sequence<Bitmap>, out: File, margin: Int = 18) {
        val doc = PdfDocument()
        try {
            var n = 1
            for (b in bitmaps) {
                val land = b.width > b.height
                val pw = if (land) PH else PW
                val ph = if (land) PW else PH
                val page = doc.startPage(PdfDocument.PageInfo.Builder(pw, ph, n++).create())
                val s = minOf((pw - 2f * margin) / b.width, (ph - 2f * margin) / b.height)
                val w = b.width * s; val h = b.height * s
                val dst = RectF((pw - w) / 2f, (ph - h) / 2f, (pw + w) / 2f, (ph + h) / 2f)
                page.canvas.drawColor(Color.WHITE)
                page.canvas.drawBitmap(b, null, dst, Paint(Paint.FILTER_BITMAP_FLAG))
                doc.finishPage(page)
                b.recycle()
            }
            out.outputStream().use { doc.writeTo(it) }
        } finally { doc.close() }
    }

    /** Renders one page of a PDF to a bitmap of the given width. */
    fun renderPage(renderer: PdfRenderer, index: Int, width: Int): Bitmap =
        renderer.openPage(index).use { p ->
            val h = (width.toFloat() * p.height / p.width).toInt().coerceAtLeast(1)
            val bmp = Bitmap.createBitmap(width, h, Bitmap.Config.ARGB_8888)
            bmp.eraseColor(Color.WHITE)
            p.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            bmp
        }

    /** Page order / rotation / drawings, used to rebuild an edited PDF. */
    class PageOp(val src: File, val index: Int, val rotation: Int = 0, val overlay: Bitmap? = null)

    /**
     * Writes a new PDF from page operations. Pages are drawn as high quality images, so text
     * stays readable but is no longer selectable.
     */
    fun rebuild(ops: List<PageOp>, out: File, renderWidth: Int = 1654) {
        val doc = PdfDocument()
        val renderers = HashMap<String, Pair<ParcelFileDescriptor, PdfRenderer>>()
        try {
            ops.forEachIndexed { i, op ->
                val r = renderers.getOrPut(op.src.path) {
                    val fd = ParcelFileDescriptor.open(op.src, ParcelFileDescriptor.MODE_READ_ONLY)
                    fd to PdfRenderer(fd)
                }.second
                var bmp = renderPage(r, op.index, renderWidth)
                if (op.overlay != null) {
                    val c = Canvas(bmp)
                    c.drawBitmap(op.overlay, null, RectF(0f, 0f, bmp.width.toFloat(), bmp.height.toFloat()), Paint(Paint.FILTER_BITMAP_FLAG))
                }
                if (op.rotation % 360 != 0) {
                    val m = Matrix().apply { postRotate(op.rotation.toFloat()) }
                    val rot = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
                    bmp.recycle(); bmp = rot
                }
                val pw: Int; val ph: Int
                if (bmp.width > bmp.height) { pw = PH; ph = PW } else { pw = PW; ph = PH }
                val page = doc.startPage(PdfDocument.PageInfo.Builder(pw, ph, i + 1).create())
                page.canvas.drawBitmap(bmp, null, RectF(0f, 0f, pw.toFloat(), ph.toFloat()), Paint(Paint.FILTER_BITMAP_FLAG))
                doc.finishPage(page)
                bmp.recycle()
            }
            out.outputStream().use { doc.writeTo(it) }
        } finally {
            doc.close()
            renderers.values.forEach { (fd, r) -> try { r.close() } catch (_: Exception) { }; try { fd.close() } catch (_: Exception) { } }
        }
    }

    fun pageCount(f: File): Int = try {
        ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY).use { fd -> PdfRenderer(fd).use { it.pageCount } }
    } catch (e: Exception) { 0 }

    /** Joins several PDFs into one. */
    fun merge(files: List<File>, out: File) {
        val ops = ArrayList<PageOp>()
        files.forEach { f -> repeat(pageCount(f)) { ops.add(PageOp(f, it)) } }
        rebuild(ops, out)
    }
}
