package com.blacklabs.datashelf.office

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
    val font: String? = null
)

/** align: 0 left, 1 centre, 2 right, 3 justify. heading: 0 normal, 1..3 headings, 9 title. list: 0 none, 1 bullet, 2 numbered. */
data class Para(val runs: List<Run>, val align: Int = 0, val heading: Int = 0, val list: Int = 0) {
    val text get() = runs.joinToString("") { it.text }
}

class DocModel(val paras: MutableList<Para>) {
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
        val body = StringBuilder()
        for (p in doc.paras) {
            body.append("<w:p>")
            val ppr = StringBuilder()
            when (p.heading) { 1 -> ppr.append("<w:pStyle w:val=\"Heading1\"/>"); 2 -> ppr.append("<w:pStyle w:val=\"Heading2\"/>"); 3 -> ppr.append("<w:pStyle w:val=\"Heading3\"/>"); 9 -> ppr.append("<w:pStyle w:val=\"Title\"/>") }
            if (p.list != 0) ppr.append("<w:numPr><w:ilvl w:val=\"0\"/><w:numId w:val=\"${if (p.list == 1) 1 else 2}\"/></w:numPr>")
            when (p.align) { 1 -> ppr.append("<w:jc w:val=\"center\"/>"); 2 -> ppr.append("<w:jc w:val=\"right\"/>"); 3 -> ppr.append("<w:jc w:val=\"both\"/>") }
            if (ppr.isNotEmpty()) body.append("<w:pPr>").append(ppr).append("</w:pPr>")
            for (r in p.runs) {
                if (r.text.isEmpty()) continue
                body.append("<w:r>")
                val rpr = StringBuilder()
                if (r.font != null) rpr.append("<w:rFonts w:ascii=\"${esc(r.font)}\" w:hAnsi=\"${esc(r.font)}\"/>")
                if (r.bold) rpr.append("<w:b/>")
                if (r.italic) rpr.append("<w:i/>")
                if (r.strike) rpr.append("<w:strike/>")
                if (r.color != null) rpr.append("<w:color w:val=\"${hex(r.color)}\"/>")
                if (r.size != null) rpr.append("<w:sz w:val=\"${(r.size * 2).toInt()}\"/>")
                if (r.highlight != null) rpr.append("<w:shd w:val=\"clear\" w:color=\"auto\" w:fill=\"${hex(r.highlight)}\"/>")
                if (r.underline) rpr.append("<w:u w:val=\"single\"/>")
                if (rpr.isNotEmpty()) body.append("<w:rPr>").append(rpr).append("</w:rPr>")
                val parts = r.text.split('\t')
                parts.forEachIndexed { i, part ->
                    if (i > 0) body.append("<w:tab/>")
                    if (part.isNotEmpty()) body.append("<w:t xml:space=\"preserve\">").append(esc(part)).append("</w:t>")
                }
                body.append("</w:r>")
            }
            body.append("</w:p>")
        }
        val document = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><w:body>$body<w:sectPr><w:pgSz w:w="11906" w:h="16838"/><w:pgMar w:top="1440" w:right="1440" w:bottom="1440" w:left="1440" w:header="708" w:footer="708" w:gutter="0"/></w:sectPr></w:body></w:document>"""
        ZipOutputStream(file.outputStream().buffered()).use { z ->
            fun put(n: String, t: String) { z.putNextEntry(ZipEntry(n)); z.write(t.toByteArray(Charsets.UTF_8)); z.closeEntry() }
            put("[Content_Types].xml", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/><Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/><Override PartName="/word/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.styles+xml"/><Override PartName="/word/numbering.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.numbering+xml"/></Types>""")
            put("_rels/.rels", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/></Relationships>""")
            put("word/_rels/document.xml.rels", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/><Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/numbering" Target="numbering.xml"/></Relationships>""")
            put("word/document.xml", document)
            put("word/styles.xml", STYLES)
            put("word/numbering.xml", NUMBERING)
        }
    }

    private const val STYLES = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><w:styles xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"><w:docDefaults><w:rPrDefault><w:rPr><w:rFonts w:ascii="Calibri" w:hAnsi="Calibri" w:eastAsia="Calibri" w:cs="Calibri"/><w:sz w:val="22"/><w:szCs w:val="22"/><w:lang w:val="en-US"/></w:rPr></w:rPrDefault><w:pPrDefault><w:pPr><w:spacing w:after="160" w:line="259" w:lineRule="auto"/></w:pPr></w:pPrDefault></w:docDefaults><w:style w:type="paragraph" w:default="1" w:styleId="Normal"><w:name w:val="Normal"/><w:qFormat/></w:style><w:style w:type="paragraph" w:styleId="Title"><w:name w:val="Title"/><w:basedOn w:val="Normal"/><w:qFormat/><w:rPr><w:b/><w:sz w:val="56"/></w:rPr></w:style><w:style w:type="paragraph" w:styleId="Heading1"><w:name w:val="heading 1"/><w:basedOn w:val="Normal"/><w:next w:val="Normal"/><w:qFormat/><w:pPr><w:keepNext/><w:spacing w:before="240" w:after="80"/><w:outlineLvl w:val="0"/></w:pPr><w:rPr><w:b/><w:color w:val="1F3864"/><w:sz w:val="36"/></w:rPr></w:style><w:style w:type="paragraph" w:styleId="Heading2"><w:name w:val="heading 2"/><w:basedOn w:val="Normal"/><w:next w:val="Normal"/><w:qFormat/><w:pPr><w:keepNext/><w:spacing w:before="200" w:after="60"/><w:outlineLvl w:val="1"/></w:pPr><w:rPr><w:b/><w:color w:val="2F5496"/><w:sz w:val="30"/></w:rPr></w:style><w:style w:type="paragraph" w:styleId="Heading3"><w:name w:val="heading 3"/><w:basedOn w:val="Normal"/><w:next w:val="Normal"/><w:qFormat/><w:pPr><w:keepNext/><w:spacing w:before="160" w:after="40"/><w:outlineLvl w:val="2"/></w:pPr><w:rPr><w:b/><w:color w:val="1F3763"/><w:sz w:val="26"/></w:rPr></w:style></w:styles>"""

    private const val NUMBERING = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><w:numbering xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"><w:abstractNum w:abstractNumId="0"><w:multiLevelType w:val="hybridMultilevel"/><w:lvl w:ilvl="0"><w:start w:val="1"/><w:numFmt w:val="bullet"/><w:lvlText w:val="•"/><w:lvlJc w:val="left"/><w:pPr><w:ind w:left="720" w:hanging="360"/></w:pPr></w:lvl></w:abstractNum><w:abstractNum w:abstractNumId="1"><w:multiLevelType w:val="hybridMultilevel"/><w:lvl w:ilvl="0"><w:start w:val="1"/><w:numFmt w:val="decimal"/><w:lvlText w:val="%1."/><w:lvlJc w:val="left"/><w:pPr><w:ind w:left="720" w:hanging="360"/></w:pPr></w:lvl></w:abstractNum><w:num w:numId="1"><w:abstractNumId w:val="0"/></w:num><w:num w:numId="2"><w:abstractNumId w:val="1"/></w:num></w:numbering>"""

    fun read(file: File): DocModel {
        ZipFile(file).use { zip ->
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
            var runs = ArrayList<Run>()
            var align = 0; var heading = 0; var list = 0
            var inP = false; var inR = false; var inRPr = false; var inT = false; var depthTbl = 0
            var b = false; var i = false; var u = false; var s = false; var size: Float? = null; var color: Int? = null; var hl: Int? = null; var font: String? = null
            val text = StringBuilder()
            fun flushRun() { if (text.isNotEmpty()) { runs.add(Run(text.toString(), b, i, u, s, size, color, hl, font)); text.setLength(0) } }
            while (p.next() != XmlPullParser.END_DOCUMENT) {
                when (p.eventType) {
                    XmlPullParser.START_TAG -> when (p.name) {
                        "w:tbl" -> depthTbl++
                        "w:p" -> { inP = true; runs = ArrayList(); align = 0; heading = 0; list = 0 }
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
                        "w:r" -> { inR = true; b = false; i = false; u = false; s = false; size = null; color = null; hl = null; font = null }
                        "w:rPr" -> inRPr = true
                        "w:b" -> if (inRPr) b = p.getAttributeValue(null, "w:val").let { it == null || it == "1" || it == "true" }
                        "w:i" -> if (inRPr) i = p.getAttributeValue(null, "w:val").let { it == null || it == "1" || it == "true" }
                        "w:u" -> if (inRPr) u = p.getAttributeValue(null, "w:val").let { it != "none" }
                        "w:strike" -> if (inRPr) s = p.getAttributeValue(null, "w:val").let { it == null || it == "1" || it == "true" }
                        "w:sz" -> if (inRPr) size = p.getAttributeValue(null, "w:val")?.toFloatOrNull()?.div(2f)
                        "w:color" -> if (inRPr) color = p.getAttributeValue(null, "w:val")?.takeIf { it != "auto" }?.toLongOrNull(16)?.let { (it or 0xFF000000).toInt() }
                        "w:highlight" -> if (inRPr) hl = highlightNames[p.getAttributeValue(null, "w:val") ?: ""]
                        "w:shd" -> if (inRPr) hl = p.getAttributeValue(null, "w:fill")?.takeIf { it != "auto" }?.toLongOrNull(16)?.let { (it or 0xFF000000).toInt() }
                        "w:rFonts" -> if (inRPr) font = p.getAttributeValue(null, "w:ascii")
                        "w:t" -> inT = true
                        "w:tab" -> if (inR) text.append('\t')
                        "w:br", "w:cr" -> if (inR) text.append(' ')
                    }
                    XmlPullParser.TEXT -> if (inT) text.append(p.text)
                    XmlPullParser.END_TAG -> when (p.name) {
                        "w:t" -> inT = false
                        "w:rPr" -> inRPr = false
                        "w:r" -> { flushRun(); inR = false }
                        "w:tc" -> if (depthTbl > 0) runs.add(Run("\t"))
                        "w:p" -> { flushRun(); paras.add(Para(runs.toList(), align, heading, list)); inP = false }
                        "w:tbl" -> depthTbl--
                    }
                }
            }
            if (paras.isEmpty()) paras.add(Para(listOf(Run(""))))
            return DocModel(paras)
        }
    }

    private fun parser(input: java.io.InputStream): XmlPullParser = Xml.newPullParser().apply {
        setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        setInput(input, "UTF-8")
    }
}
