package com.blacklabs.linkbin.office

import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.Inflater

/**
 * Best-effort PDF text extraction without a library: inflates content streams
 * and reads the text-showing operators (Tj, TJ, ', "). Works for PDFs whose
 * fonts use plain encodings; PDFs with subsetted fonts and custom encodings
 * (no usable ToUnicode map applied here) may extract as gibberish or nothing,
 * which callers should report honestly. Streams are taken in file order, one
 * text block per content stream, which matches page order in most simple PDFs.
 */
object PdfText {

    /** Extracted text per content stream (roughly per page). Empty when nothing readable. */
    fun extractPages(file: File, maxBytes: Long = 80L * 1024 * 1024): List<String> {
        if (file.length() > maxBytes) return emptyList()
        val data = try { file.readBytes() } catch (e: Exception) { return emptyList() }
        val pages = ArrayList<String>()
        var i = 0
        while (true) {
            val s = indexOf(data, STREAM, i) ?: break
            var start = s + STREAM.size
            if (start < data.size && data[start] == '\r'.code.toByte()) start++
            if (start < data.size && data[start] == '\n'.code.toByte()) start++
            val e = indexOf(data, ENDSTREAM, start) ?: break
            var end = e
            while (end > start && (data[end - 1] == '\n'.code.toByte() || data[end - 1] == '\r'.code.toByte())) end--
            val raw = data.copyOfRange(start, end)
            val content = inflate(raw) ?: raw
            val text = textFromContent(content)
            if (text.isNotBlank()) pages.add(text)
            i = e + ENDSTREAM.size
            if (pages.size > 2000) break
        }
        return pages
    }

    fun extract(file: File): String = extractPages(file).joinToString("\n\n")

    /** Page indexes (0-based, approximate) whose extracted text contains [query]. */
    fun search(file: File, query: String): List<Int> {
        if (query.isBlank()) return emptyList()
        return extractPages(file).mapIndexedNotNull { i, t -> if (t.contains(query, true)) i else null }
    }

    private val STREAM = "stream".toByteArray(Charsets.US_ASCII)
    private val ENDSTREAM = "endstream".toByteArray(Charsets.US_ASCII)

    private fun indexOf(data: ByteArray, needle: ByteArray, from: Int): Int? {
        outer@ for (i in from..data.size - needle.size) {
            // avoid matching the "stream" inside "endstream"
            if (needle === STREAM && i >= 3 && data[i - 3] == 'e'.code.toByte() && data[i - 2] == 'n'.code.toByte() && data[i - 1] == 'd'.code.toByte()) continue
            for (j in needle.indices) if (data[i + j] != needle[j]) continue@outer
            return i
        }
        return null
    }

    private fun inflate(raw: ByteArray): ByteArray? {
        for (nowrap in listOf(false, true)) {
            try {
                val inf = Inflater(nowrap)
                inf.setInput(raw)
                val out = ByteArrayOutputStream()
                val buf = ByteArray(8192)
                var guard = 0
                while (!inf.finished() && guard++ < 4000) {
                    val n = inf.inflate(buf)
                    if (n == 0) break
                    out.write(buf, 0, n)
                    if (out.size() > 16 * 1024 * 1024) break
                }
                inf.end()
                if (out.size() > 0) return out.toByteArray()
            } catch (e: Exception) { /* try next */ }
        }
        return null
    }

    private fun textFromContent(content: ByteArray): String {
        val s = String(content, Charsets.ISO_8859_1)
        if (!s.contains("BT")) return ""
        val out = StringBuilder()
        var i = 0
        var lastString: String? = null
        while (i < s.length) {
            val ch = s[i]
            when {
                ch == '(' -> {
                    val (str, next) = literal(s, i)
                    lastString = str
                    i = next
                }
                ch == '<' && i + 1 < s.length && s[i + 1] != '<' -> {
                    val close = s.indexOf('>', i)
                    if (close < 0) break
                    lastString = hexString(s.substring(i + 1, close))
                    i = close + 1
                }
                ch == '[' -> {
                    // TJ array: gather strings, big negative kern = word gap
                    val close = s.indexOf(']', i)
                    if (close < 0) break
                    val arr = s.substring(i + 1, close)
                    val sb = StringBuilder()
                    var j = 0
                    while (j < arr.length) {
                        when {
                            arr[j] == '(' -> { val (str, next) = literal(arr, j); sb.append(str); j = next }
                            arr[j] == '<' && j + 1 < arr.length && arr[j + 1] != '<' -> {
                                val c2 = arr.indexOf('>', j)
                                if (c2 < 0) break
                                sb.append(hexString(arr.substring(j + 1, c2))); j = c2 + 1
                            }
                            arr[j] == '-' || arr[j].isDigit() -> {
                                var k = j
                                while (k < arr.length && (arr[k].isDigit() || arr[k] == '-' || arr[k] == '.')) k++
                                val kern = arr.substring(j, k).toDoubleOrNull() ?: 0.0
                                if (kern < -180) sb.append(' ')
                                j = k
                            }
                            else -> j++
                        }
                    }
                    lastString = sb.toString()
                    i = close + 1
                }
                ch.isLetter() || ch == '\'' || ch == '"' -> {
                    var k = i
                    while (k < s.length && (s[k].isLetter() || s[k] == '*' || s[k] == '\'' || s[k] == '"')) k++
                    when (s.substring(i, k)) {
                        "Tj", "TJ", "'", "\"" -> lastString?.let { out.append(it); if (s.substring(i, k) != "TJ") out.append(' ') }
                        "Td", "TD", "T*" -> out.append('\n')
                        "ET" -> out.append('\n')
                    }
                    if (k == i) k++
                    i = k
                }
                else -> i++
            }
        }
        return out.toString().replace(Regex("[ \\t]+"), " ").replace(Regex("\\n{3,}"), "\n\n").trim()
    }

    private fun literal(s: String, start: Int): Pair<String, Int> {
        val sb = StringBuilder()
        var depth = 1
        var i = start + 1
        while (i < s.length && depth > 0) {
            val ch = s[i]
            when {
                ch == '\\' && i + 1 < s.length -> {
                    val n = s[i + 1]
                    when {
                        n == 'n' -> { sb.append('\n'); i += 2 }
                        n == 'r' || n == 't' -> { sb.append(' '); i += 2 }
                        n == '(' || n == ')' || n == '\\' -> { sb.append(n); i += 2 }
                        n in '0'..'7' -> {
                            var k = i + 1
                            var v = 0
                            var count = 0
                            while (k < s.length && count < 3 && s[k] in '0'..'7') { v = v * 8 + (s[k] - '0'); k++; count++ }
                            sb.append(v.toChar()); i = k
                        }
                        else -> { sb.append(n); i += 2 }
                    }
                }
                ch == '(' -> { depth++; sb.append(ch); i++ }
                ch == ')' -> { depth--; if (depth > 0) sb.append(ch); i++ }
                else -> { sb.append(ch); i++ }
            }
        }
        return decodeBytes(sb.toString()) to i
    }

    private fun hexString(hex: String): String {
        val clean = hex.filter { !it.isWhitespace() }
        val sb = StringBuilder()
        var i = 0
        while (i + 1 < clean.length) {
            val v = clean.substring(i, i + 2).toIntOrNull(16) ?: break
            sb.append(v.toChar())
            i += 2
        }
        return decodeBytes(sb.toString())
    }

    /** UTF-16BE when a BOM or a run of zero high-bytes says so, else Latin-1-ish. */
    private fun decodeBytes(s: String): String {
        if (s.length >= 2 && s[0].code == 0xFE && s[1].code == 0xFF) {
            val sb = StringBuilder()
            var i = 2
            while (i + 1 < s.length) { sb.append(((s[i].code shl 8) or s[i + 1].code).toChar()); i += 2 }
            return sb.toString()
        }
        if (s.length >= 4) {
            var zeros = 0
            var pairs = 0
            var i = 0
            while (i + 1 < s.length) { if (s[i].code == 0) zeros++; pairs++; i += 2 }
            if (pairs > 0 && zeros > pairs / 2) {
                val sb = StringBuilder()
                i = 0
                while (i + 1 < s.length) { sb.append(((s[i].code shl 8) or s[i + 1].code).toChar()); i += 2 }
                return sb.toString()
            }
        }
        return s
    }
}
