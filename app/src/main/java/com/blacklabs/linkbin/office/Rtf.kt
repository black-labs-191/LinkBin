package com.blacklabs.linkbin.office

/**
 * Basic Rich Text (.rtf) reading and writing: paragraphs, bold, italic,
 * underline, strike, font size. Colour tables, images and embedded objects
 * are skipped on read.
 */
object Rtf {

    fun read(text: String): DocModel {
        val paras = ArrayList<Para>()
        var runs = ArrayList<Run>()
        val buf = StringBuilder()
        var bold = false; var italic = false; var under = false; var strike = false
        var size: Float? = null
        var align = 0
        var skipDepth = -1
        var depth = 0
        val stack = ArrayList<BooleanArray>()

        fun flush() {
            if (buf.isNotEmpty()) {
                runs.add(Run(buf.toString(), bold, italic, under, strike, size))
                buf.setLength(0)
            }
        }
        fun endPara() {
            flush()
            paras.add(Para(runs.toList().ifEmpty { listOf(Run("")) }, align))
            runs = ArrayList()
        }

        var i = 0
        while (i < text.length) {
            val ch = text[i]
            when {
                ch == '{' -> {
                    depth++
                    stack.add(booleanArrayOf(bold, italic, under, strike))
                    i++
                }
                ch == '}' -> {
                    if (skipDepth == depth) skipDepth = -1
                    depth--
                    val st = stack.removeLastOrNull()
                    if (st != null) { bold = st[0]; italic = st[1]; under = st[2]; strike = st[3] }
                    i++
                }
                ch == '\\' && i + 1 < text.length -> {
                    val n = text[i + 1]
                    when {
                        n == '\'' && i + 3 < text.length -> {
                            val v = text.substring(i + 2, i + 4).toIntOrNull(16)
                            if (v != null && skipDepth < 0) buf.append(v.toChar())
                            i += 4
                        }
                        n == '*' -> { if (skipDepth < 0) skipDepth = depth; i += 2 }
                        n == '\\' || n == '{' || n == '}' -> { if (skipDepth < 0) buf.append(n); i += 2 }
                        n == '~' -> { if (skipDepth < 0) buf.append(' '); i += 2 }
                        n.isLetter() -> {
                            var k = i + 1
                            while (k < text.length && text[k].isLetter()) k++
                            val word = text.substring(i + 1, k)
                            var arg: Int? = null
                            var m = k
                            if (m < text.length && (text[m] == '-' || text[m].isDigit())) {
                                val start = m
                                if (text[m] == '-') m++
                                while (m < text.length && text[m].isDigit()) m++
                                arg = text.substring(start, m).toIntOrNull()
                            }
                            if (m < text.length && text[m] == ' ') m++
                            if (skipDepth < 0) {
                                when (word) {
                                    "par", "sect" -> endPara()
                                    "line" -> buf.append('\n')
                                    "tab" -> buf.append('\t')
                                    "b" -> { flush(); bold = arg != 0 }
                                    "i" -> { flush(); italic = arg != 0 }
                                    "ul" -> { flush(); under = true }
                                    "ulnone" -> { flush(); under = false }
                                    "strike" -> { flush(); strike = arg != 0 }
                                    "fs" -> { flush(); size = arg?.div(2f) }
                                    "ql" -> align = 0
                                    "qc" -> align = 1
                                    "qr" -> align = 2
                                    "qj" -> align = 3
                                    "pard" -> { align = 0 }
                                    "plain" -> { flush(); bold = false; italic = false; under = false; strike = false; size = null }
                                    "u" -> if (arg != null) buf.append((if (arg < 0) arg + 65536 else arg).toChar())
                                    "fonttbl", "colortbl", "stylesheet", "info", "pict", "object", "header", "footer" -> skipDepth = depth
                                }
                            }
                            i = m
                            if (word == "u" && i < text.length && text[i] == '?') i++
                        }
                        else -> i += 2
                    }
                }
                ch == '\r' || ch == '\n' -> i++
                else -> { if (skipDepth < 0) buf.append(ch); i++ }
            }
        }
        flush()
        if (runs.isNotEmpty() || paras.isEmpty()) paras.add(Para(runs.toList().ifEmpty { listOf(Run("")) }, align))
        return DocModel(paras)
    }

    fun write(doc: DocModel): String {
        val sb = StringBuilder()
        sb.append("{\\rtf1\\ansi\\deff0{\\fonttbl{\\f0 Calibri;}}\\fs22\n")
        for (p in doc.paras) {
            sb.append("\\pard")
            sb.append(when (p.align) { 1 -> "\\qc"; 2 -> "\\qr"; 3 -> "\\qj"; else -> "\\ql" })
            sb.append(' ')
            for (r in p.runs) {
                if (r.text.isEmpty()) continue
                sb.append('{')
                if (r.bold) sb.append("\\b")
                if (r.italic) sb.append("\\i")
                if (r.underline) sb.append("\\ul")
                if (r.strike) sb.append("\\strike")
                if (r.size != null) sb.append("\\fs${(r.size * 2).toInt()}")
                sb.append(' ')
                for (c in r.text) when {
                    c == '\\' || c == '{' || c == '}' -> sb.append('\\').append(c)
                    c == '\t' -> sb.append("\\tab ")
                    c.code in 32..126 -> sb.append(c)
                    c.code < 256 -> sb.append("\\'").append("%02x".format(c.code))
                    else -> sb.append("\\u").append(if (c.code > 32767) c.code - 65536 else c.code).append('?')
                }
                sb.append('}')
            }
            sb.append("\\par\n")
        }
        sb.append('}')
        return sb.toString()
    }
}
