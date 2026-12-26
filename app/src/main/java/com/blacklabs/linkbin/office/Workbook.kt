package com.blacklabs.linkbin.office

import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.io.File
import java.io.InputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import kotlin.math.floor

/** Look of one cell. Colours are ARGB, null = default. align: 0 auto, 1 left, 2 centre, 3 right. */
data class CellStyle(
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false,
    val strike: Boolean = false,
    val color: Long? = null,
    val fill: Long? = null,
    val align: Int = 0,
    /** general, 0.00, #,##0.00, 0%, 0.00%, currency, date, text */
    val format: String = "general",
    val size: Float = 11f,
    val wrap: Boolean = false,
    val border: Boolean = false
) {
    val isDefault get() = this == DEFAULT
    companion object { val DEFAULT = CellStyle() }
}

class Cell(var raw: String = "", var style: CellStyle = CellStyle.DEFAULT)

/** Conditional formatting rule over a range. kind: "gt" (greater than value) or "scale" (colour scale). */
data class CondRule(val r0: Int, val c0: Int, val r1: Int, val c1: Int, val kind: String, val value: Double = 0.0, val color: Long = 0xFFFFC7CE) {
    fun contains(r: Int, c: Int) = r in r0..r1 && c in c0..c1
}

class Sheet(var name: String) {
    val cells = HashMap<Long, Cell>()
    var rows = 200
    var cols = 30
    val colWidths = HashMap<Int, Float>()   // in dp
    val rowHeights = HashMap<Int, Float>()  // in dp
    val hiddenRows = HashSet<Int>()
    /** Merged ranges as [r0, c0, r1, c1]. */
    val merges = ArrayList<IntArray>()
    val condRules = ArrayList<CondRule>()
    var freezeRows = 0
    var freezeCols = 0

    fun mergeAt(r: Int, c: Int): IntArray? = merges.firstOrNull { r in it[0]..it[2] && c in it[1]..it[3] }

    fun key(r: Int, c: Int): Long = (r.toLong() shl 20) or c.toLong()
    fun get(r: Int, c: Int): Cell? = cells[key(r, c)]
    fun raw(r: Int, c: Int): String = cells[key(r, c)]?.raw ?: ""
    fun style(r: Int, c: Int): CellStyle = cells[key(r, c)]?.style ?: CellStyle.DEFAULT

    fun set(r: Int, c: Int, raw: String) {
        val k = key(r, c)
        val cell = cells[k]
        if (cell == null) { if (raw.isNotEmpty()) cells[k] = Cell(raw) } else {
            cell.raw = raw
            if (raw.isEmpty() && cell.style.isDefault) cells.remove(k)
        }
        if (raw.isNotEmpty()) { if (r >= rows - 5) rows = r + 50; if (c >= cols - 2) cols = c + 10 }
    }

    fun setStyle(r: Int, c: Int, st: CellStyle) {
        val k = key(r, c)
        val cell = cells.getOrPut(k) { Cell() }
        cell.style = st
        if (cell.raw.isEmpty() && st.isDefault) cells.remove(k)
    }

    fun usedRows(): Int = (cells.keys.maxOfOrNull { (it shr 20).toInt() } ?: -1) + 1
    fun usedCols(): Int = (cells.keys.maxOfOrNull { (it and 0xFFFFF).toInt() } ?: -1) + 1

    fun copy(): Sheet {
        val s = Sheet(name)
        cells.forEach { (k, v) -> s.cells[k] = Cell(v.raw, v.style) }
        s.rows = rows; s.cols = cols; s.colWidths.putAll(colWidths); s.rowHeights.putAll(rowHeights)
        s.hiddenRows.addAll(hiddenRows); merges.forEach { s.merges.add(it.copyOf()) }; s.condRules.addAll(condRules)
        s.freezeRows = freezeRows; s.freezeCols = freezeCols
        return s
    }

    /** Inserts an empty row at r (everything below moves down). */
    fun insertRow(r: Int) = shift(rowAt = r, rowDelta = 1)
    fun deleteRow(r: Int) = shift(rowAt = r, rowDelta = -1)
    fun insertCol(c: Int) = shift(colAt = c, colDelta = 1)
    fun deleteCol(c: Int) = shift(colAt = c, colDelta = -1)

    private fun shift(rowAt: Int = -1, rowDelta: Int = 0, colAt: Int = -1, colDelta: Int = 0) {
        val moved = HashMap<Long, Cell>()
        for ((k, v) in cells) {
            var r = (k shr 20).toInt()
            var c = (k and 0xFFFFF).toInt()
            if (rowDelta != 0) {
                if (rowDelta < 0 && r == rowAt) continue
                if (r >= rowAt) r += if (rowDelta > 0) 1 else -1
            }
            if (colDelta != 0) {
                if (colDelta < 0 && c == colAt) continue
                if (c >= colAt) c += if (colDelta > 0) 1 else -1
            }
            if (r >= 0 && c >= 0) moved[key(r, c)] = v
        }
        cells.clear(); cells.putAll(moved)
        if (rowDelta != 0) {
            val h = HashMap<Int, Float>(); val hid = HashSet<Int>()
            rowHeights.forEach { (r, v) -> val nr = if (r >= rowAt) r + rowDelta else r; if (nr >= 0 && !(rowDelta < 0 && r == rowAt)) h[nr] = v }
            hiddenRows.forEach { r -> val nr = if (r >= rowAt) r + rowDelta else r; if (nr >= 0 && !(rowDelta < 0 && r == rowAt)) hid.add(nr) }
            rowHeights.clear(); rowHeights.putAll(h); hiddenRows.clear(); hiddenRows.addAll(hid)
            merges.removeAll { m -> if (m[0] >= rowAt) { m[0] += rowDelta; m[2] += rowDelta }; m[2] < m[0] || m[0] < 0 }
        }
        if (colDelta != 0) {
            merges.removeAll { m -> if (m[1] >= colAt) { m[1] += colDelta; m[3] += colDelta }; m[3] < m[1] || m[1] < 0 }
        }
        if (rowDelta > 0) rows++
        if (colDelta > 0) cols++
    }

    /** Sorts rows [r0, r1] by column c (header row excluded by the caller). */
    fun sortRows(r0: Int, r1: Int, c: Int, ascending: Boolean, wb: Workbook) {
        val maxC = maxOf(usedCols(), c + 1)
        val rowsData = (r0..r1).map { r -> (0 until maxC).map { cc -> get(r, cc)?.let { Cell(it.raw, it.style) } } }
        val ev = Formula(wb, this)
        val keyed = rowsData.mapIndexed { i, row -> Triple(i, row, ev.value(r0 + i, c)) }
        val cmp = Comparator<Triple<Int, List<Cell?>, Any?>> { a, b ->
            val x = a.third; val y = b.third
            when {
                x is Double && y is Double -> x.compareTo(y)
                x == null || x == "" -> 1
                y == null || y == "" -> -1
                else -> x.toString().lowercase().compareTo(y.toString().lowercase())
            }
        }
        val sorted = if (ascending) keyed.sortedWith(cmp) else keyed.sortedWith(cmp.reversed())
        for ((i, t) in sorted.withIndex()) {
            val r = r0 + i
            for (cc in 0 until maxC) {
                val cell = t.second[cc]
                if (cell == null) cells.remove(key(r, cc)) else cells[key(r, cc)] = cell
            }
        }
    }
}

class Workbook(val sheets: MutableList<Sheet>) {
    fun sheet(name: String): Sheet? = sheets.firstOrNull { it.name.equals(name, true) }
    companion object {
        fun blank(): Workbook = Workbook(mutableListOf(Sheet("Sheet1")))
    }
}

object CellRef {
    fun colName(c: Int): String {
        var n = c + 1
        val sb = StringBuilder()
        while (n > 0) { val m = (n - 1) % 26; sb.insert(0, ('A' + m)); n = (n - 1) / 26 }
        return sb.toString()
    }

    fun name(r: Int, c: Int) = colName(c) + (r + 1)

    /** "B12" -> (11, 1); also accepts $B$12. */
    fun parse(ref: String): Pair<Int, Int>? {
        val m = Regex("^\\$?([A-Za-z]{1,3})\\$?(\\d{1,7})$").find(ref.trim()) ?: return null
        val letters = m.groupValues[1].uppercase()
        var c = 0
        for (ch in letters) c = c * 26 + (ch - 'A' + 1)
        val r = m.groupValues[2].toInt()
        if (r < 1) return null
        return (r - 1) to (c - 1)
    }
}

/** Number formats used by the sheet editor. */
object Fmt {
    fun show(v: Any?, format: String): String = when (v) {
        null -> ""
        is Double -> number(v, format)
        is Boolean -> if (v) "TRUE" else "FALSE"
        else -> v.toString()
    }

    fun number(d: Double, format: String): String {
        if (d.isNaN()) return "#NUM!"
        if (d.isInfinite()) return "#DIV/0!"
        return when (format) {
            "0" -> String.format(java.util.Locale.US, "%.0f", d)
            "0.00" -> String.format(java.util.Locale.US, "%.2f", d)
            "#,##0" -> String.format(java.util.Locale.US, "%,.0f", d)
            "#,##0.00" -> String.format(java.util.Locale.US, "%,.2f", d)
            "0%" -> String.format(java.util.Locale.US, "%.0f%%", d * 100)
            "0.00%" -> String.format(java.util.Locale.US, "%.2f%%", d * 100)
            "currency" -> String.format(java.util.Locale.US, "%,.2f", d).let { if (d < 0) "-Rs " + it.removePrefix("-") else "Rs $it" }
            "usd" -> String.format(java.util.Locale.US, "%,.2f", d).let { if (d < 0) "-$" + it.removePrefix("-") else "$$it" }
            "date" -> serialToDate(d)
            "datetime" -> serialToDate(d) + " " + serialToTime(d)
            else -> general(d)
        }
    }

    fun general(d: Double): String {
        if (d == floor(d) && kotlin.math.abs(d) < 1e15) return d.toLong().toString()
        val s = String.format(java.util.Locale.US, "%.10f", d).trimEnd('0').trimEnd('.')
        return if (s.length > 14) String.format(java.util.Locale.US, "%.6g", d) else s
    }

    private val epoch = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply { clear(); set(1899, 11, 30) }.timeInMillis

    fun serialToDate(d: Double): String {
        val ms = epoch + (d * 86_400_000L).toLong()
        val f = java.text.SimpleDateFormat("dd-MMM-yyyy", java.util.Locale.US); f.timeZone = java.util.TimeZone.getTimeZone("UTC")
        return f.format(java.util.Date(ms))
    }

    fun serialToTime(d: Double): String {
        val ms = epoch + (d * 86_400_000L).toLong()
        val f = java.text.SimpleDateFormat("HH:mm", java.util.Locale.US); f.timeZone = java.util.TimeZone.getTimeZone("UTC")
        return f.format(java.util.Date(ms))
    }

    fun todaySerial(): Double {
        val now = System.currentTimeMillis() + java.util.TimeZone.getDefault().getOffset(System.currentTimeMillis())
        return floor((now - epoch) / 86_400_000.0)
    }

    fun nowSerial(): Double {
        val now = System.currentTimeMillis() + java.util.TimeZone.getDefault().getOffset(System.currentTimeMillis())
        return (now - epoch) / 86_400_000.0
    }
}

/** CSV / TSV reading and writing. */
object Csv {
    fun read(text: String, sep: Char = guess(text)): Workbook {
        val sh = Sheet("Sheet1")
        var r = 0; var c = 0
        val cur = StringBuilder()
        var quoted = false
        var i = 0
        fun push() { sh.set(r, c, cur.toString()); cur.setLength(0); c++ }
        while (i < text.length) {
            val ch = text[i]
            if (quoted) {
                if (ch == '"') {
                    if (i + 1 < text.length && text[i + 1] == '"') { cur.append('"'); i++ } else quoted = false
                } else cur.append(ch)
            } else when (ch) {
                '"' -> quoted = true
                sep -> push()
                '\r' -> {}
                '\n' -> { push(); r++; c = 0 }
                else -> cur.append(ch)
            }
            i++
        }
        if (cur.isNotEmpty() || c > 0) push()
        return Workbook(mutableListOf(sh))
    }

    fun guess(text: String): Char {
        val first = text.lineSequence().firstOrNull() ?: ""
        return listOf(',', ';', '\t', '|').maxByOrNull { ch -> first.count { it == ch } } ?: ','
    }

    fun write(wb: Workbook, sheet: Sheet, sep: Char = ','): String {
        val ev = Formula(wb, sheet)
        val sb = StringBuilder()
        for (r in 0 until sheet.usedRows()) {
            val line = (0 until sheet.usedCols()).joinToString(sep.toString()) { c ->
                val v = Fmt.show(ev.value(r, c), "general")
                if (v.contains(sep) || v.contains('"') || v.contains('\n')) "\"" + v.replace("\"", "\"\"") + "\"" else v
            }
            sb.append(line).append("\r\n")
        }
        return sb.toString()
    }
}

/** Minimal but real Office Open XML (.xlsx) reader / writer: values, formulas, fonts, fills, alignment, widths. */
object Xlsx {
    private fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

    fun write(file: File, wb: Workbook) {
        val styles = ArrayList<CellStyle>()
        styles.add(CellStyle.DEFAULT)
        fun styleIndex(st: CellStyle): Int {
            val i = styles.indexOf(st)
            if (i >= 0) return i
            styles.add(st); return styles.size - 1
        }
        val sheetXml = wb.sheets.map { sh -> sheetXml(wb, sh, ::styleIndex) }
        ZipOutputStream(file.outputStream().buffered()).use { z ->
            fun put(name: String, text: String) { z.putNextEntry(ZipEntry(name)); z.write(text.toByteArray(Charsets.UTF_8)); z.closeEntry() }
            put("[Content_Types].xml", buildString {
                append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">""")
                append("""<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/>""")
                append("""<Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>""")
                append("""<Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>""")
                wb.sheets.indices.forEach { append("""<Override PartName="/xl/worksheets/sheet${it + 1}.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>""") }
                append("</Types>")
            })
            put("_rels/.rels", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/></Relationships>""")
            put("xl/workbook.xml", buildString {
                append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?><workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><sheets>""")
                wb.sheets.forEachIndexed { i, s -> append("""<sheet name="${esc(s.name)}" sheetId="${i + 1}" r:id="rId${i + 1}"/>""") }
                append("</sheets><calcPr calcId=\"191029\" fullCalcOnLoad=\"1\"/></workbook>")
            })
            put("xl/_rels/workbook.xml.rels", buildString {
                append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
                wb.sheets.indices.forEach { append("""<Relationship Id="rId${it + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet${it + 1}.xml"/>""") }
                append("""<Relationship Id="rId${wb.sheets.size + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>""")
                append("</Relationships>")
            })
            sheetXml.forEachIndexed { i, x -> put("xl/worksheets/sheet${i + 1}.xml", x) }
            put("xl/styles.xml", stylesXml(styles))
        }
    }

    private fun numFmtId(f: String): Int = when (f) {
        "0" -> 1; "0.00" -> 2; "#,##0" -> 3; "#,##0.00" -> 4; "0%" -> 9; "0.00%" -> 10; "date" -> 15; "datetime" -> 22; "text" -> 49
        "currency" -> 164; "usd" -> 165
        else -> 0
    }

    private fun hex(c: Long) = String.format("%08X", c and 0xFFFFFFFFL)

    private fun stylesXml(styles: List<CellStyle>): String {
        val fonts = ArrayList<String>()
        val fills = arrayListOf("""<fill><patternFill patternType="none"/></fill>""", """<fill><patternFill patternType="gray125"/></fill>""")
        val xfs = StringBuilder()
        for (st in styles) {
            val font = buildString {
                append("<font>")
                if (st.bold) append("<b/>"); if (st.italic) append("<i/>"); if (st.strike) append("<strike/>"); if (st.underline) append("<u/>")
                append("""<sz val="${st.size}"/>""")
                if (st.color != null) append("""<color rgb="${hex(st.color)}"/>""") else append("""<color theme="1"/>""")
                append("""<name val="Calibri"/><family val="2"/></font>""")
            }
            var fi = fonts.indexOf(font); if (fi < 0) { fonts.add(font); fi = fonts.size - 1 }
            var fl = 0
            if (st.fill != null) {
                val fill = """<fill><patternFill patternType="solid"><fgColor rgb="${hex(st.fill)}"/><bgColor indexed="64"/></patternFill></fill>"""
                fl = fills.indexOf(fill); if (fl < 0) { fills.add(fill); fl = fills.size - 1 }
            }
            val al = when (st.align) { 1 -> "left"; 2 -> "center"; 3 -> "right"; else -> null }
            val nf = numFmtId(st.format)
            xfs.append("""<xf numFmtId="$nf" fontId="$fi" fillId="$fl" borderId="${if (st.border) 1 else 0}" xfId="0" applyNumberFormat="1" applyFont="1" applyFill="1" applyBorder="1"""")
            if (al != null || st.wrap) {
                xfs.append(""" applyAlignment="1"><alignment""")
                if (al != null) xfs.append(""" horizontal="$al"""")
                if (st.wrap) xfs.append(""" wrapText="1"""")
                xfs.append("/></xf>")
            } else xfs.append("/>")
        }
        return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""" +
            """<numFmts count="2"><numFmt numFmtId="164" formatCode="&quot;Rs&quot;\ #,##0.00"/><numFmt numFmtId="165" formatCode="\$#,##0.00"/></numFmts>""" +
            """<fonts count="${fonts.size}">${fonts.joinToString("")}</fonts>""" +
            """<fills count="${fills.size}">${fills.joinToString("")}</fills>""" +
            """<borders count="2"><border><left/><right/><top/><bottom/><diagonal/></border><border><left style="thin"><color auto="1"/></left><right style="thin"><color auto="1"/></right><top style="thin"><color auto="1"/></top><bottom style="thin"><color auto="1"/></bottom><diagonal/></border></borders>""" +
            """<cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>""" +
            """<cellXfs count="${styles.size}">$xfs</cellXfs>""" +
            """<cellStyles count="1"><cellStyle name="Normal" xfId="0" builtinId="0"/></cellStyles></styleSheet>"""
    }

    private fun sheetXml(wb: Workbook, sh: Sheet, styleIndex: (CellStyle) -> Int): String {
        val ev = Formula(wb, sh)
        val sb = StringBuilder()
        sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?><worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">""")
        if (sh.freezeRows > 0 || sh.freezeCols > 0) {
            val tl = CellRef.name(sh.freezeRows, sh.freezeCols)
            sb.append("""<sheetViews><sheetView workbookViewId="0"><pane xSplit="${sh.freezeCols}" ySplit="${sh.freezeRows}" topLeftCell="$tl" activePane="bottomRight" state="frozen"/></sheetView></sheetViews>""")
        }
        if (sh.colWidths.isNotEmpty()) {
            sb.append("<cols>")
            sh.colWidths.toSortedMap().forEach { (c, w) -> sb.append("""<col min="${c + 1}" max="${c + 1}" width="${"%.2f".format(java.util.Locale.US, w / 7f)}" customWidth="1"/>""") }
            sb.append("</cols>")
        }
        sb.append("<sheetData>")
        val byRow = sh.cells.keys.groupBy { (it shr 20).toInt() }.toSortedMap()
        for ((r, keys) in byRow) {
            sb.append("""<row r="${r + 1}">""")
            for (k in keys.sortedBy { it and 0xFFFFF }) {
                val c = (k and 0xFFFFF).toInt()
                val cell = sh.cells[k] ?: continue
                val ref = CellRef.name(r, c)
                val s = styleIndex(cell.style)
                val sAttr = if (s > 0) """ s="$s"""" else ""
                val raw = cell.raw
                when {
                    raw.isEmpty() -> sb.append("""<c r="$ref"$sAttr/>""")
                    raw.startsWith("=") && raw.length > 1 -> {
                        val v = ev.value(r, c)
                        when (v) {
                            is Double -> sb.append("""<c r="$ref"$sAttr><f>${esc(raw.substring(1))}</f><v>${if (v.isNaN() || v.isInfinite()) 0 else v}</v></c>""")
                            is Boolean -> sb.append("""<c r="$ref"$sAttr t="b"><f>${esc(raw.substring(1))}</f><v>${if (v) 1 else 0}</v></c>""")
                            else -> sb.append("""<c r="$ref"$sAttr t="str"><f>${esc(raw.substring(1))}</f><v>${esc(v?.toString() ?: "")}</v></c>""")
                        }
                    }
                    cell.style.format != "text" && raw.toDoubleOrNull() != null -> sb.append("""<c r="$ref"$sAttr><v>${raw.trim()}</v></c>""")
                    raw.equals("TRUE", true) || raw.equals("FALSE", true) -> sb.append("""<c r="$ref"$sAttr t="b"><v>${if (raw.equals("TRUE", true)) 1 else 0}</v></c>""")
                    else -> sb.append("""<c r="$ref"$sAttr t="inlineStr"><is><t xml:space="preserve">${esc(raw.removePrefix("'"))}</t></is></c>""")
                }
            }
            sb.append("</row>")
        }
        sb.append("</sheetData>")
        if (sh.merges.isNotEmpty()) {
            sb.append("<mergeCells count=\"${sh.merges.size}\">")
            for (m in sh.merges) sb.append("<mergeCell ref=\"${CellRef.name(m[0], m[1])}:${CellRef.name(m[2], m[3])}\"/>")
            sb.append("</mergeCells>")
        }
        for (rule in sh.condRules) {
            val ref = "${CellRef.name(rule.r0, rule.c0)}:${CellRef.name(rule.r1, rule.c1)}"
            if (rule.kind == "scale") {
                sb.append("<conditionalFormatting sqref=\"$ref\"><cfRule type=\"colorScale\" priority=\"1\"><colorScale><cfvo type=\"min\"/><cfvo type=\"max\"/><color rgb=\"FFF8696B\"/><color rgb=\"FF63BE7B\"/></colorScale></cfRule></conditionalFormatting>")
            } else {
                sb.append("<conditionalFormatting sqref=\"$ref\"><cfRule type=\"cellIs\" operator=\"greaterThan\" priority=\"1\" dxfId=\"0\"><formula>${rule.value}</formula></cfRule></conditionalFormatting>")
            }
        }
        sb.append("</worksheet>")
        return sb.toString()
    }

    // ---------- reading ----------

    private fun parser(input: InputStream): XmlPullParser = Xml.newPullParser().apply {
        setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        setInput(input, "UTF-8")
    }

    fun read(file: File): Workbook {
        ZipFile(file).use { zip ->
            fun entry(name: String): ZipEntry? = zip.getEntry(name) ?: zip.getEntry(name.removePrefix("/"))
            // shared strings
            val shared = ArrayList<String>()
            entry("xl/sharedStrings.xml")?.let { e ->
                val p = parser(zip.getInputStream(e))
                val cur = StringBuilder(); var inSi = false; var inT = false; var inRph = false
                while (p.next() != XmlPullParser.END_DOCUMENT) {
                    when (p.eventType) {
                        XmlPullParser.START_TAG -> when (p.name) {
                            "si" -> { inSi = true; cur.setLength(0) }
                            "t" -> inT = true
                            "rPh" -> inRph = true
                        }
                        XmlPullParser.TEXT -> if (inSi && inT && !inRph) cur.append(p.text)
                        XmlPullParser.END_TAG -> when (p.name) {
                            "si" -> { shared.add(cur.toString()); inSi = false }
                            "t" -> inT = false
                            "rPh" -> inRph = false
                        }
                    }
                }
            }
            val styles = readStyles(zip)
            // workbook: sheet names and targets
            val rels = HashMap<String, String>()
            entry("xl/_rels/workbook.xml.rels")?.let { e ->
                val p = parser(zip.getInputStream(e))
                while (p.next() != XmlPullParser.END_DOCUMENT) {
                    if (p.eventType == XmlPullParser.START_TAG && p.name == "Relationship") {
                        val id = p.getAttributeValue(null, "Id") ?: continue
                        val t = p.getAttributeValue(null, "Target") ?: continue
                        rels[id] = if (t.startsWith("/")) t.removePrefix("/") else "xl/" + t
                    }
                }
            }
            val sheetDefs = ArrayList<Pair<String, String>>()
            entry("xl/workbook.xml")?.let { e ->
                val p = parser(zip.getInputStream(e))
                while (p.next() != XmlPullParser.END_DOCUMENT) {
                    if (p.eventType == XmlPullParser.START_TAG && p.name == "sheet") {
                        val name = p.getAttributeValue(null, "name") ?: "Sheet${sheetDefs.size + 1}"
                        val rid = p.getAttributeValue(null, "r:id") ?: ""
                        sheetDefs.add(name to (rels[rid] ?: "xl/worksheets/sheet${sheetDefs.size + 1}.xml"))
                    }
                }
            }
            if (sheetDefs.isEmpty()) sheetDefs.add("Sheet1" to "xl/worksheets/sheet1.xml")
            val wb = Workbook(mutableListOf())
            for ((name, path) in sheetDefs) {
                val sh = Sheet(name)
                entry(path)?.let { readSheet(zip.getInputStream(it), sh, shared, styles) }
                wb.sheets.add(sh)
            }
            return wb
        }
    }

    private fun readStyles(zip: ZipFile): List<CellStyle> {
        val e = zip.getEntry("xl/styles.xml") ?: return emptyList()
        val p = parser(zip.getInputStream(e))
        data class F(var b: Boolean = false, var i: Boolean = false, var u: Boolean = false, var s: Boolean = false, var color: Long? = null, var size: Float = 11f)
        val fonts = ArrayList<F>()
        val fills = ArrayList<Long?>()
        val customFmt = HashMap<Int, String>()
        val out = ArrayList<CellStyle>()
        var section = ""
        var font: F? = null
        var fill: Long? = null
        var inFill = false
        var xf: IntArray? = null
        var xfAlign = 0
        var xfWrap = false
        while (p.next() != XmlPullParser.END_DOCUMENT) {
            if (p.eventType == XmlPullParser.START_TAG) {
                when (p.name) {
                    "fonts", "fills", "cellXfs", "cellStyleXfs", "numFmts", "borders" -> section = p.name
                    "numFmt" -> {
                        val id = p.getAttributeValue(null, "numFmtId")?.toIntOrNull()
                        val code = p.getAttributeValue(null, "formatCode") ?: ""
                        if (id != null) customFmt[id] = code
                    }
                    "font" -> if (section == "fonts") font = F()
                    "b" -> font?.b = p.getAttributeValue(null, "val") != "0"
                    "i" -> font?.i = p.getAttributeValue(null, "val") != "0"
                    "u" -> font?.u = p.getAttributeValue(null, "val") != "none"
                    "strike" -> font?.s = p.getAttributeValue(null, "val") != "0"
                    "sz" -> font?.size = p.getAttributeValue(null, "val")?.toFloatOrNull() ?: 11f
                    "color" -> {
                        val rgb = p.getAttributeValue(null, "rgb")
                        if (font != null && rgb != null) font!!.color = rgb.toLongOrNull(16)?.let { if (rgb.length == 6) it or 0xFF000000 else it }
                    }
                    "fill" -> if (section == "fills") { inFill = true; fill = null }
                    "fgColor" -> if (inFill) {
                        val rgb = p.getAttributeValue(null, "rgb")
                        fill = rgb?.toLongOrNull(16)?.let { if (rgb.length == 6) it or 0xFF000000 else it }
                    }
                    "xf" -> if (section == "cellXfs") {
                        xf = intArrayOf(
                            p.getAttributeValue(null, "numFmtId")?.toIntOrNull() ?: 0,
                            p.getAttributeValue(null, "fontId")?.toIntOrNull() ?: 0,
                            p.getAttributeValue(null, "fillId")?.toIntOrNull() ?: 0,
                            p.getAttributeValue(null, "borderId")?.toIntOrNull() ?: 0
                        )
                        xfAlign = 0; xfWrap = false
                    }
                    "alignment" -> if (xf != null) {
                        xfAlign = when (p.getAttributeValue(null, "horizontal")) { "left" -> 1; "center", "centerContinuous" -> 2; "right" -> 3; else -> 0 }
                        xfWrap = p.getAttributeValue(null, "wrapText") == "1"
                    }
                }
            } else if (p.eventType == XmlPullParser.END_TAG) {
                when (p.name) {
                    "font" -> font?.let { if (section == "fonts") fonts.add(it); font = null }
                    "fill" -> if (inFill) { fills.add(fill); inFill = false }
                    "xf" -> xf?.let { a ->
                        val f = fonts.getOrNull(a[1]) ?: F()
                        val code = customFmt[a[0]] ?: ""
                        val fmt = when (a[0]) {
                            1 -> "0"; 2 -> "0.00"; 3 -> "#,##0"; 4 -> "#,##0.00"; 9 -> "0%"; 10 -> "0.00%"
                            in 14..17 -> "date"; 22 -> "datetime"; 49 -> "text"
                            else -> when {
                                code.contains("Rs") -> "currency"
                                code.contains("$") -> "usd"
                                code.contains("d") && code.contains("m") && code.contains("y") -> "date"
                                code.contains("%") -> "0.00%"
                                code.contains("0.00") -> "#,##0.00"
                                else -> "general"
                            }
                        }
                        out.add(CellStyle(f.b, f.i, f.u, f.s, f.color?.takeIf { it != 0xFF000000L }, fills.getOrNull(a[2]), xfAlign, fmt, f.size, xfWrap, a[3] > 0))
                        xf = null
                    }
                }
            }
        }
        return out
    }

    private fun readSheet(input: InputStream, sh: Sheet, shared: List<String>, styles: List<CellStyle>) {
        val p = parser(input)
        var ref = ""; var type = ""; var styleIdx = 0
        var cfRef: String? = null; var cfOp: String? = null; var cfFormula = StringBuilder(); var inCfFormula = false
        val value = StringBuilder(); val formula = StringBuilder()
        var inV = false; var inF = false; var inT = false; var sharedF: String? = null
        while (p.next() != XmlPullParser.END_DOCUMENT) {
            when (p.eventType) {
                XmlPullParser.START_TAG -> when (p.name) {
                    "c" -> {
                        ref = p.getAttributeValue(null, "r") ?: ""
                        type = p.getAttributeValue(null, "t") ?: ""
                        styleIdx = p.getAttributeValue(null, "s")?.toIntOrNull() ?: 0
                        value.setLength(0); formula.setLength(0); sharedF = null
                    }
                    "v" -> inV = true
                    "f" -> { inF = true; sharedF = p.getAttributeValue(null, "t") }
                    "t" -> inT = true
                    "col" -> {
                        val min = p.getAttributeValue(null, "min")?.toIntOrNull()
                        val max = p.getAttributeValue(null, "max")?.toIntOrNull()
                        val w = p.getAttributeValue(null, "width")?.toFloatOrNull()
                        if (min != null && max != null && w != null && max - min < 60) for (c in min..max) sh.colWidths[c - 1] = (w * 7f).coerceIn(30f, 600f)
                    }
                    "row" -> {
                        val r = (p.getAttributeValue(null, "r")?.toIntOrNull() ?: 0) - 1
                        if (r >= 0) {
                            p.getAttributeValue(null, "ht")?.toFloatOrNull()?.let { sh.rowHeights[r] = (it / 0.75f).coerceIn(10f, 400f) }
                            if (p.getAttributeValue(null, "hidden") == "1") sh.hiddenRows.add(r)
                        }
                    }
                    "mergeCell" -> {
                        val parts = (p.getAttributeValue(null, "ref") ?: "").split(":")
                        if (parts.size == 2) {
                            val a = CellRef.parse(parts[0]); val b = CellRef.parse(parts[1])
                            if (a != null && b != null) sh.merges.add(intArrayOf(a.first, a.second, b.first, b.second))
                        }
                    }
                    "conditionalFormatting" -> cfRef = p.getAttributeValue(null, "sqref")
                    "cfRule" -> { cfOp = p.getAttributeValue(null, "operator") ?: p.getAttributeValue(null, "type"); cfFormula = StringBuilder() }
                    "formula" -> if (cfRef != null) inCfFormula = true
                    "pane" -> {
                        if (p.getAttributeValue(null, "state") == "frozen") {
                            sh.freezeRows = p.getAttributeValue(null, "ySplit")?.toDoubleOrNull()?.toInt() ?: 0
                            sh.freezeCols = p.getAttributeValue(null, "xSplit")?.toDoubleOrNull()?.toInt() ?: 0
                        }
                    }
                }
                XmlPullParser.TEXT -> {
                    if (inCfFormula) cfFormula.append(p.text)
                    if (inV) value.append(p.text)
                    if (inF) formula.append(p.text)
                    if (inT) value.append(p.text)
                }
                XmlPullParser.END_TAG -> when (p.name) {
                    "v" -> inV = false
                    "f" -> inF = false
                    "formula" -> inCfFormula = false
                    "cfRule" -> {
                        val parts = (cfRef ?: "").split(" ").firstOrNull()?.split(":") ?: emptyList()
                        if (parts.size == 2) {
                            val a = CellRef.parse(parts[0]); val b = CellRef.parse(parts[1])
                            if (a != null && b != null) {
                                if (cfOp == "colorScale") sh.condRules.add(CondRule(a.first, a.second, b.first, b.second, "scale"))
                                else if (cfOp == "greaterThan") sh.condRules.add(CondRule(a.first, a.second, b.first, b.second, "gt", cfFormula.toString().toDoubleOrNull() ?: 0.0))
                            }
                        }
                        cfOp = null
                    }
                    "conditionalFormatting" -> cfRef = null
                    "t" -> inT = false
                    "c" -> {
                        val rc = CellRef.parse(ref)
                        if (rc != null) {
                            val (r, c) = rc
                            val raw = when {
                                formula.isNotEmpty() -> "=" + formula.toString()
                                type == "s" -> shared.getOrNull(value.toString().trim().toIntOrNull() ?: -1) ?: ""
                                type == "b" -> if (value.toString().trim() == "1") "TRUE" else "FALSE"
                                else -> value.toString()
                            }
                            val st = styles.getOrNull(styleIdx) ?: CellStyle.DEFAULT
                            if (raw.isNotEmpty()) sh.set(r, c, raw)
                            if (!st.isDefault) sh.setStyle(r, c, st)
                        }
                    }
                }
            }
        }
    }
}
