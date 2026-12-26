package com.blacklabs.linkbin.office

import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

/** A run of text with one look. size is in points, colours are ARGB ints. */
data class Run(
    val text: String,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false,
    val strike: Boolean = false,
    val size: Float? = null,
    val color: Int? = null,
    val highlight: Int? = null,
    val font: String? = null,
    /** Hyperlink target, when this run is a link. */
    val link: String? = null,
    /** Local file path of an inline picture; text is then empty. */
    val image: String? = null
)

/** align: 0 left, 1 centre, 2 right, 3 justify. heading: 0 normal, 1..3 headings, 9 title. list: 0 none, 1 bullet, 2 numbered. */
data class Para(
    val runs: List<Run>, val align: Int = 0, val heading: Int = 0, val list: Int = 0,
    /** True when this paragraph is one table row; cells are tab-separated in the text. */
    val table: Boolean = false,
    /** Bordered text box / shape paragraph. */
    val box: Boolean = false,
    val pageBreak: Boolean = false,
    /** Line spacing multiple, 1.0 = single. */
    val lineSpacing: Float = 1f
) {
    val text get() = runs.joinToString("") { it.text }
}

class DocModel(val paras: MutableList<Para>) {
    /** Page size and margin in twips (1440 = 1 inch). A4 portrait by default. */
    var pageW = 11906
    var pageH = 16838
    var margin = 1440
    fun plainText() = paras.joinToString("\n") { it.text }
    companion object {
        fun blank() = DocModel(mutableListOf(Para(listOf(Run("")))))
        fun fromText(t: String) = DocModel(t.split("\n").map { Para(listOf(Run(it))) }.toMutableList())
    }
}

/** Word (.docx) reader and writer: paragraphs, headings, lists, alignment, bold/italic/underline/strike, size, colour, highlight. */
object Docx {
    private fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
    private fun hex(c: Int) = String.format("%06X", c and 0xFFFFFF)

    private val highlightNames = mapOf(
        "yellow" to 0xFFFFFF00.toInt(), "green" to 0xFF00FF00.toInt(), "cyan" to 0xFF00FFFF.toInt(), "magenta" to 0xFFFF00FF.toInt(),
        "blue" to 0xFF0000FF.toInt(), "red" to 0xFFFF0000.toInt(), "darkBlue" to 0xFF000080.toInt(), "darkCyan" to 0xFF008080.toInt(),
        "darkGreen" to 0xFF008000.toInt(), "darkMagenta" to 0xFF800080.toInt(), "darkRed" to 0xFF800000.toInt(), "darkYellow" to 0xFF808000.toInt(),
        "darkGray" to 0xFF808080.toInt(), "lightGray" to 0xFFC0C0C0.toInt(), "black" to 0xFF000000.toInt(), "white" to 0xFFFFFFFF.toInt()
    )

    fun write(file: File, doc: DocModel) {
        // relationships for hyperlinks and pictures
        val rels = ArrayList<Triple<String, String, String>>() // id, type, target
        val media = ArrayList<Pair<String, File>>() // zip path, source file
        var relN = 10
        fun linkRel(url: String): String {
            rels.firstOrNull { it.third == url }?.let { return it.first }
            val id = "rId${relN++}"
            rels.add(Triple(id, "http://schemas.openxmlformats.org/officeDocument/2006/relationships/hyperlink", url))
            return id
        }
        fun imageRel(path: String): Pair<String, String>? {
            val f = File(path)
            if (!f.exists()) return null
            val ext = f.extension.lowercase().ifEmpty { "png" }.let { if (it == "jpg") "jpeg" else it }
            val name = "media/image${media.size + 1}.$ext"
            media.add(name to f)
            val id = "rId${relN++}"
            rels.add(Triple(id, "http://schemas.openxmlformats.org/officeDocument/2006/relationships/image", name))
            return id to ext
        }

        fun runXml(r: Run): String {
            val sb = StringBuilder()
            if (r.image != null) {
                val rel = imageRel(r.image) ?: return ""
                val (w, h) = imageSize(r.image)
                val cx = (w * 9525L).coerceAtMost(5486400L)
                val cy = if (w > 0) cx * h / w else cx
                sb.append("<w:r><w:drawing><wp:inline xmlns:wp=\"http://schemas.openxmlformats.org/drawingml/2006/wordprocessingDrawing\">")
                sb.append("<wp:extent cx=\"$cx\" cy=\"$cy\"/><wp:docPr id=\"${relN}\" name=\"Picture\"/>")
                sb.append("<a:graphic xmlns:a=\"http://schemas.openxmlformats.org/drawingml/2006/main\"><a:graphicData uri=\"http://schemas.openxmlformats.org/drawingml/2006/picture\">")
                sb.append("<pic:pic xmlns:pic=\"http://schemas.openxmlformats.org/drawingml/2006/picture\"><pic:nvPicPr><pic:cNvPr id=\"0\" name=\"Picture\"/><pic:cNvPicPr/></pic:nvPicPr>")
                sb.append("<pic:blipFill><a:blip r:embed=\"${rel.first}\"/><a:stretch><a:fillRect/></a:stretch></pic:blipFill>")
                sb.append("<pic:spPr><a:xfrm><a:ext cx=\"$cx\" cy=\"$cy\"/></a:xfrm><a:prstGeom prst=\"rect\"/></pic:spPr></pic:pic>")
                sb.append("</a:graphicData></a:graphic></wp:inline></w:drawing></w:r>")
                return sb.toString()
            }
            if (r.text.isEmpty()) return ""
            val rpr = StringBuilder()
            if (r.font != null) rpr.append("<w:rFonts w:ascii=\"${esc(r.font)}\" w:hAnsi=\"${esc(r.font)}\"/>")
            if (r.bold) rpr.append("<w:b/>")
            if (r.italic) rpr.append("<w:i/>")
            if (r.strike) rpr.append("<w:strike/>")
            if (r.color != null) rpr.append("<w:color w:val=\"${hex(r.color)}\"/>")
            else if (r.link != null) rpr.append("<w:color w:val=\"0563C1\"/>")
            if (r.size != null) rpr.append("<w:sz w:val=\"${(r.size * 2).toInt()}\"/>")
            if (r.highlight != null) rpr.append("<w:shd w:val=\"clear\" w:color=\"auto\" w:fill=\"${hex(r.highlight)}\"/>")
            if (r.underline || r.link != null) rpr.append("<w:u w:val=\"single\"/>")
            sb.append("<w:r>")
            if (rpr.isNotEmpty()) sb.append("<w:rPr>").append(rpr).append("</w:rPr>")
            val parts = r.text.split('\t')
            parts.forEachIndexed { i, part ->
                if (i > 0) sb.append("<w:tab/>")
                if (part.isNotEmpty()) sb.append("<w:t xml:space=\"preserve\">").append(esc(part)).append("</w:t>")
            }
            sb.append("</w:r>")
            return if (r.link != null) "<w:hyperlink r:id=\"${linkRel(r.link)}\" w:history=\"1\">$sb</w:hyperlink>" else sb.toString()
        }

        fun paraXml(p: Para): String {
            val sb = StringBuilder("<w:p>")
            val ppr = StringBuilder()
            when (p.heading) { 1 -> ppr.append("<w:pStyle w:val=\"Heading1\"/>"); 2 -> ppr.append("<w:pStyle w:val=\"Heading2\"/>"); 3 -> ppr.append("<w:pStyle w:val=\"Heading3\"/>"); 9 -> ppr.append("<w:pStyle w:val=\"Title\"/>") }
            if (p.box) ppr.append("<w:pBdr><w:top w:val=\"single\" w:sz=\"8\" w:space=\"6\" w:color=\"808080\"/><w:left w:val=\"single\" w:sz=\"8\" w:space=\"8\" w:color=\"808080\"/><w:bottom w:val=\"single\" w:sz=\"8\" w:space=\"6\" w:color=\"808080\"/><w:right w:val=\"single\" w:sz=\"8\" w:space=\"8\" w:color=\"808080\"/></w:pBdr><w:shd w:val=\"clear\" w:color=\"auto\" w:fill=\"F2F4F8\"/>")
            if (p.list != 0) ppr.append("<w:numPr><w:ilvl w:val=\"0\"/><w:numId w:val=\"${if (p.list == 1) 1 else 2}\"/></w:numPr>")
            if (p.lineSpacing != 1f) ppr.append("<w:spacing w:line=\"${(p.lineSpacing * 240).toInt()}\" w:lineRule=\"auto\"/>")
            when (p.align) { 1 -> ppr.append("<w:jc w:val=\"center\"/>"); 2 -> ppr.append("<w:jc w:val=\"right\"/>"); 3 -> ppr.append("<w:jc w:val=\"both\"/>") }
            if (ppr.isNotEmpty()) sb.append("<w:pPr>").append(ppr).append("</w:pPr>")
            if (p.pageBreak) sb.append("<w:r><w:br w:type=\"page\"/></w:r>")
            for (r in p.runs) sb.append(runXml(r))
            sb.append("</w:p>")
            return sb.toString()
        }

        fun tableXml(rows: List<Para>): String {
            val sb = StringBuilder()
            val cols = rows.maxOfOrNull { it.text.count { c -> c == '\t' } + 1 } ?: 1
            sb.append("<w:tbl><w:tblPr><w:tblW w:w=\"0\" w:type=\"auto\"/><w:tblBorders>")
            for (edge in listOf("top", "left", "bottom", "right", "insideH", "insideV"))
                sb.append("<w:$edge w:val=\"single\" w:sz=\"6\" w:space=\"0\" w:color=\"B0B7C3\"/>")
            sb.append("</w:tblBorders></w:tblPr><w:tblGrid>")
            repeat(cols) { sb.append("<w:gridCol w:w=\"${9000 / cols}\"/>") }
            sb.append("</w:tblGrid>")
            rows.forEachIndexed { ri, row ->
                sb.append("<w:tr>")
                val cells = splitCells(row)
                for (ci in 0 until cols) {
                    val cellRuns = cells.getOrElse(ci) { emptyList() }
                    val shade = cellRuns.firstNotNullOfOrNull { it.highlight } ?: if (ri == 0) 0xFFDCE6F1.toInt() else null
                    sb.append("<w:tc><w:tcPr><w:tcW w:w=\"${9000 / cols}\" w:type=\"dxa\"/>")
                    if (shade != null) sb.append("<w:shd w:val=\"clear\" w:color=\"auto\" w:fill=\"${hex(shade)}\"/>")
                    sb.append("</w:tcPr><w:p>")
                    for (r in cellRuns) sb.append(runXml(r.copy(highlight = null)))
                    sb.append("</w:p></w:tc>")
                }
                sb.append("</w:tr>")
            }
            sb.append("</w:tbl>")
            return sb.toString()
        }

        val body = StringBuilder()
        var i = 0
        while (i < doc.paras.size) {
            val p = doc.paras[i]
            if (p.table) {
                val rows = ArrayList<Para>()
                while (i < doc.paras.size && doc.paras[i].table) { rows.add(doc.paras[i]); i++ }
                body.append(tableXml(rows))
                body.append("<w:p/>")
            } else {
                body.append(paraXml(p))
                i++
            }
        }
        val orient = if (doc.pageW > doc.pageH) " w:orient=\"landscape\"" else ""
        val document = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><w:body>$body<w:sectPr><w:pgSz w:w="${doc.pageW}" w:h="${doc.pageH}"$orient/><w:pgMar w:top="${doc.margin}" w:right="${doc.margin}" w:bottom="${doc.margin}" w:left="${doc.margin}" w:header="708" w:footer="708" w:gutter="0"/></w:sectPr></w:body></w:document>"""
        ZipOutputStream(file.outputStream().buffered()).use { z ->
            fun put(n: String, t: String) { z.putNextEntry(ZipEntry(n)); z.write(t.toByteArray(Charsets.UTF_8)); z.closeEntry() }
            val imgTypes = media.map { it.first.substringAfterLast('.') }.distinct()
                .joinToString("") { """<Default Extension="$it" ContentType="image/$it"/>""" }
            put("[Content_Types].xml", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/>$imgTypes<Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/><Override PartName="/word/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.styles+xml"/><Override PartName="/word/numbering.xml" ContentType="application/vnd.openxmlformats-officedocument.numbering+xml"/></Types>""")
            put("_rels/.rels", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/></Relationships>""")
            val relXml = StringBuilder("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/><Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/numbering" Target="numbering.xml"/>""")
            for ((id, type, target) in rels) {
                val mode = if (type.endsWith("hyperlink")) """ TargetMode="External"""" else ""
                relXml.append("""<Relationship Id="$id" Type="$type" Target="${esc(target)}"$mode/>""")
            }
            relXml.append("</Relationships>")
            put("word/_rels/document.xml.rels", relXml.toString())
            put("word/document.xml", document)
            put("word/styles.xml", STYLES)
            put("word/numbering.xml", NUMBERING)
            for ((name, src) in media) {
                z.putNextEntry(ZipEntry("word/$name"))
                src.inputStream().use { it.copyTo(z) }
                z.closeEntry()
            }
        }
    }

    /** Splits a table-row paragraph's runs into cells at tab characters. */
    private fun splitCells(p: Para): List<List<Run>> {
        val cells = ArrayList<MutableList<Run>>()
        var cur = ArrayList<Run>()
        cells.add(cur)
        for (r in p.runs) {
            val parts = r.text.split('\t')
            parts.forEachIndexed { idx, part ->
                if (idx > 0) { cur = ArrayList(); cells.add(cur) }
                if (part.isNotEmpty() || r.image != null) cur.add(r.copy(text = part))
            }
        }
        return cells
    }

    private fun imageSize(path: String): Pair<Int, Int> {
        val o = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        android.graphics.BitmapFactory.decodeFile(path, o)
        return (if (o.outWidth > 0) o.outWidth else 480) to (if (o.outHeight > 0) o.outHeight else 360)
    }

    private const val STYLES = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><w:styles xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"><w:docDefaults><w:rPrDefault><w:rPr><w:rFonts w:ascii="Calibri" w:hAnsi="Calibri" w:eastAsia="Calibri" w:cs="Calibri"/><w:sz w:val="22"/><w:szCs w:val="22"/><w:lang w:val="en-US"/></w:rPr></w:rPrDefault><w:pPrDefault><w:pPr><w:spacing w:after="160" w:line="259" w:lineRule="auto"/></w:pPr></w:pPrDefault></w:docDefaults><w:style w:type="paragraph" w:default="1" w:styleId="Normal"><w:name w:val="Normal"/><w:qFormat/></w:style><w:style w:type="paragraph" w:styleId="Title"><w:name w:val="Title"/><w:basedOn w:val="Normal"/><w:qFormat/><w:rPr><w:b/><w:sz w:val="56"/></w:rPr></w:style><w:style w:type="paragraph" w:styleId="Heading1"><w:name w:val="heading 1"/><w:basedOn w:val="Normal"/><w:next w:val="Normal"/><w:qFormat/><w:pPr><w:keepNext/><w:spacing w:before="240" w:after="80"/><w:outlineLvl w:val="0"/></w:pPr><w:rPr><w:b/><w:color w:val="1F3864"/><w:sz w:val="36"/></w:rPr></w:style><w:style w:type="paragraph" w:styleId="Heading2"><w:name w:val="heading 2"/><w:basedOn w:val="Normal"/><w:next w:val="Normal"/><w:qFormat/><w:pPr><w:keepNext/><w:spacing w:before="200" w:after="60"/><w:outlineLvl w:val="1"/></w:pPr><w:rPr><w:b/><w:color w:val="2F5496"/><w:sz w:val="30"/></w:rPr></w:style><w:style w:type="paragraph" w:styleId="Heading3"><w:name w:val="heading 3"/><w:basedOn w:val="Normal"/><w:next w:val="Normal"/><w:qFormat/><w:pPr><w:keepNext/><w:spacing w:before="160" w:after="40"/><w:outlineLvl w:val="2"/></w:pPr><w:rPr><w:b/><w:color w:val="1F3763"/><w:sz w:val="26"/></w:rPr></w:style></w:styles>"""

    private const val NUMBERING = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><w:numbering xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"><w:abstractNum w:abstractNumId="0"><w:multiLevelType w:val="hybridMultilevel"/><w:lvl w:ilvl="0"><w:start w:val="1"/><w:numFmt w:val="bullet"/><w:lvlText w:val="•"/><w:lvlJc w:val="left"/><w:pPr><w:ind w:left="720" w:hanging="360"/></w:pPr></w:lvl></w:abstractNum><w:abstractNum w:abstractNumId="1"><w:multiLevelType w:val="hybridMultilevel"/><w:lvl w:ilvl="0"><w:start w:val="1"/><w:numFmt w:val="decimal"/><w:lvlText w:val="%1."/><w:lvlJc w:val="left"/><w:pPr><w:ind w:left="720" w:hanging="360"/></w:pPr></w:lvl></w:abstractNum><w:num w:numId="1"><w:abstractNumId w:val="0"/></w:num><w:num w:numId="2"><w:abstractNumId w:val="1"/></w:num></w:numbering>"""

    fun read(file: File): DocModel {
        ZipFile(file).use { zip ->
            // relationships: hyperlinks and pictures
            val relTargets = HashMap<String, String>()
            zip.getEntry("word/_rels/document.xml.rels")?.let { e ->
                val p = parser(zip.getInputStream(e))
                while (p.next() != XmlPullParser.END_DOCUMENT) {
                    if (p.eventType == XmlPullParser.START_TAG && p.name == "Relationship") {
                        val id = p.getAttributeValue(null, "Id") ?: continue
                        val t = p.getAttributeValue(null, "Target") ?: continue
                        relTargets[id] = t
                    }
                }
            }
            fun imagePath(rid: String): String? {
                val target = relTargets[rid] ?: return null
                val entryName = when {
                    target.startsWith("/") -> target.removePrefix("/")
                    target.startsWith("word/") -> target
                    else -> "word/" + target.removePrefix("./")
                }
                val entry = zip.getEntry(entryName) ?: return null
                val dir = File(file.parentFile, ".docx-media-${file.name.hashCode() and 0xFFFFFF}").apply { mkdirs() }
                val out = File(dir, entryName.substringAfterLast('/'))
                if (!out.exists() || out.length() == 0L) {
                    zip.getInputStream(entry).use { inp -> out.outputStream().use { inp.copyTo(it) } }
                }
                return out.path
            }
            // which numIds are numbered (decimal) rather than bullets
            val decimalNums = HashSet<String>()
            zip.getEntry("word/numbering.xml")?.let { e ->
                val p = parser(zip.getInputStream(e))
                val absFmt = HashMap<String, String>()
                var curAbs: String? = null
                var curNum: String? = null
                val numToAbs = HashMap<String, String>()
                while (p.next() != XmlPullParser.END_DOCUMENT) {
                    if (p.eventType != XmlPullParser.START_TAG) continue
                    when (p.name) {
                        "w:abstractNum" -> curAbs = p.getAttributeValue(null, "w:abstractNumId")
                        "w:numFmt" -> if (curAbs != null && !absFmt.containsKey(curAbs)) absFmt[curAbs!!] = p.getAttributeValue(null, "w:val") ?: "bullet"
                        "w:num" -> curNum = p.getAttributeValue(null, "w:numId")
                        "w:abstractNumId" -> if (curNum != null) numToAbs[curNum!!] = p.getAttributeValue(null, "w:val") ?: ""
                    }
                }
                numToAbs.forEach { (n, a) -> if (absFmt[a] != null && absFmt[a] != "bullet") decimalNums.add(n) }
            }
            val e = zip.getEntry("word/document.xml") ?: return DocModel.blank()
            val p = parser(zip.getInputStream(e))
            val paras = ArrayList<Para>()
            var pageW = 11906; var pageH = 16838; var margin = 1440
            var runs = ArrayList<Run>()
            var align = 0; var heading = 0; var list = 0
            var box = false; var pageBreak = false; var lineSpacing = 1f
            var inP = false; var inR = false; var inRPr = false; var inT = false; var inPPr = false
            var depthTbl = 0
            var rowRuns: ArrayList<Run>? = null
            var cellShade: Int? = null
            var link: String? = null
            var b = false; var i = false; var u = false; var s = false; var size: Float? = null; var color: Int? = null; var hl: Int? = null; var font: String? = null
            val text = StringBuilder()
            fun flushRun() { if (text.isNotEmpty()) { runs.add(Run(text.toString(), b, i, u, s, size, color, hl ?: cellShade, font, link)); text.setLength(0) } }
            while (p.next() != XmlPullParser.END_DOCUMENT) {
                when (p.eventType) {
                    XmlPullParser.START_TAG -> when (p.name) {
                        "w:tbl" -> depthTbl++
                        "w:tr" -> if (depthTbl > 0) rowRuns = ArrayList()
                        "w:tc" -> cellShade = null
                        "w:shd" -> {
                            val fill = p.getAttributeValue(null, "w:fill")?.takeIf { it != "auto" }?.toLongOrNull(16)?.let { (it or 0xFF000000).toInt() }
                            if (inRPr) hl = fill else if (depthTbl > 0) cellShade = fill
                        }
                        "w:p" -> { inP = true; runs = ArrayList(); align = 0; heading = 0; list = 0; box = false; pageBreak = false; lineSpacing = 1f }
                        "w:pPr" -> inPPr = true
                        "w:pBdr" -> if (inPPr && depthTbl == 0) box = true
                        "w:spacing" -> if (inPPr) p.getAttributeValue(null, "w:line")?.toFloatOrNull()?.let { lineSpacing = (it / 240f).coerceIn(0.5f, 4f) }
                        "w:pStyle" -> {
                            val v = p.getAttributeValue(null, "w:val") ?: ""
                            heading = when {
                                v.equals("Title", true) -> 9
                                v.startsWith("Heading", true) -> v.filter { it.isDigit() }.toIntOrNull()?.coerceIn(1, 3) ?: 1
                                else -> 0
                            }
                        }
                        "w:jc" -> align = when (p.getAttributeValue(null, "w:val")) { "center" -> 1; "right", "end" -> 2; "both", "distribute" -> 3; else -> 0 }
                        "w:numId" -> { val id = p.getAttributeValue(null, "w:val") ?: "0"; list = if (id == "0") 0 else if (id in decimalNums) 2 else 1 }
                        "w:hyperlink" -> link = p.getAttributeValue(null, "r:id")?.let { relTargets[it] }
                        "a:blip" -> {
                            val rid = p.getAttributeValue(null, "r:embed") ?: p.getAttributeValue(null, "r:link")
                            val path = rid?.let { imagePath(it) }
                            if (path != null) { flushRun(); runs.add(Run("", image = path)) }
                        }
                        "w:pgSz" -> {
                            pageW = p.getAttributeValue(null, "w:w")?.toIntOrNull() ?: pageW
                            pageH = p.getAttributeValue(null, "w:h")?.toIntOrNull() ?: pageH
                        }
                        "w:pgMar" -> margin = p.getAttributeValue(null, "w:left")?.toIntOrNull() ?: margin
                        "w:r" -> { inR = true; b = false; i = false; u = false; s = false; size = null; color = null; hl = null; font = null }
                        "w:rPr" -> inRPr = true
                        "w:b" -> if (inRPr) b = p.getAttributeValue(null, "w:val").let { it == null || it == "1" || it == "true" }
                        "w:i" -> if (inRPr) i = p.getAttributeValue(null, "w:val").let { it == null || it == "1" || it == "true" }
                        "w:u" -> if (inRPr) u = p.getAttributeValue(null, "w:val").let { it != "none" }
                        "w:strike" -> if (inRPr) s = p.getAttributeValue(null, "w:val").let { it == null || it == "1" || it == "true" }
                        "w:sz" -> if (inRPr) size = p.getAttributeValue(null, "w:val")?.toFloatOrNull()?.div(2f)
                        "w:color" -> if (inRPr) color = p.getAttributeValue(null, "w:val")?.takeIf { it != "auto" }?.toLongOrNull(16)?.let { (it or 0xFF000000).toInt() }
                        "w:highlight" -> if (inRPr) hl = highlightNames[p.getAttributeValue(null, "w:val") ?: ""]
                        "w:rFonts" -> if (inRPr) font = p.getAttributeValue(null, "w:ascii")
                        "w:t" -> inT = true
                        "w:tab" -> if (inR) text.append('\t')
                        "w:br" -> if (inR) {
                            if (p.getAttributeValue(null, "w:type") == "page") pageBreak = true else text.append(' ')
                        }
                        "w:cr" -> if (inR) text.append(' ')
                        "w:lastRenderedPageBreak" -> {}
                    }
                    XmlPullParser.TEXT -> if (inT) text.append(p.text)
                    XmlPullParser.END_TAG -> when (p.name) {
                        "w:t" -> inT = false
                        "w:rPr" -> inRPr = false
                        "w:pPr" -> inPPr = false
                        "w:hyperlink" -> { flushRun(); link = null }
                        "w:r" -> { flushRun(); inR = false }
                        "w:p" -> {
                            flushRun()
                            if (depthTbl > 0) {
                                val rr = rowRuns
                                if (rr != null) {
                                    if (rr.isNotEmpty()) rr.add(Run("\t"))
                                    rr.addAll(runs)
                                }
                            } else {
                                paras.add(Para(runs.toList(), align, heading, list, box = box, pageBreak = pageBreak, lineSpacing = lineSpacing))
                            }
                            inP = false
                        }
                        "w:tr" -> if (depthTbl > 0) {
                            val rr = rowRuns
                            if (rr != null) paras.add(Para(rr.toList().ifEmpty { listOf(Run("")) }, table = true))
                            rowRuns = null
                        }
                        "w:tbl" -> depthTbl--
                    }
                }
            }
            if (paras.isEmpty()) paras.add(Para(listOf(Run(""))))
            val doc = DocModel(paras)
            doc.pageW = pageW; doc.pageH = pageH; doc.margin = margin
            return doc
        }
    }

    private fun parser(input: java.io.InputStream): XmlPullParser = Xml.newPullParser().apply {
        setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        setInput(input, "UTF-8")
    }
}
