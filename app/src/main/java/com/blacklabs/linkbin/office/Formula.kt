package com.blacklabs.linkbin.office

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.round
import kotlin.math.sqrt

/** Spreadsheet error values shown in cells (#DIV/0!, #REF!, ...). */
data class FErr(val code: String) { override fun toString() = code }

/** A rectangular block of values (from A1:B5). */
class FRange(val values: List<List<Any?>>) {
    fun flat(): List<Any?> = values.flatten()
}

/**
 * Formula engine: + - * / ^ & comparisons, cell references (A1, $A$1, Sheet2!A1), ranges and
 * 60+ functions (SUM, AVERAGE, IF, VLOOKUP, SUMIF, COUNTIF, ROUND, TEXT, LEFT, TODAY, ...).
 */
class Formula(private val wb: Workbook, private val sheet: Sheet) {
    private val cache = HashMap<String, Any?>()
    private val visiting = HashSet<String>()

    /** Displayed value of a cell: Double, String, Boolean, FErr or null for empty. */
    fun value(r: Int, c: Int, sh: Sheet = sheet): Any? {
        val raw = sh.raw(r, c)
        if (raw.isEmpty()) return null
        if (!raw.startsWith("=") || raw.length == 1) {
            if (sh.style(r, c).format == "text") return raw
            val t = raw.trim()
            t.toDoubleOrNull()?.let { return it }
            if (t.endsWith("%")) t.dropLast(1).trim().toDoubleOrNull()?.let { return it / 100.0 }
            if (t.equals("TRUE", true)) return true
            if (t.equals("FALSE", true)) return false
            return raw.removePrefix("'")
        }
        val key = sh.name + "!" + r + ":" + c
        cache[key]?.let { return it }
        if (!visiting.add(key)) return FErr("#CIRC!")
        val v = try {
            val p = Parser(raw.substring(1), sh)
            val res = p.expr()
            p.end()
            when (res) {
                is FRange -> res.values.firstOrNull()?.firstOrNull()
                else -> res
            }
        } catch (e: FormulaError) { FErr(e.code) } catch (e: Exception) { FErr("#ERROR!") }
        visiting.remove(key)
        cache[key] = v
        return v
    }

    private class FormulaError(val code: String) : Exception(code)

    private inner class Parser(val s: String, val sh: Sheet) {
        var i = 0

        fun ws() { while (i < s.length && s[i] == ' ') i++ }
        fun end() { ws(); if (i < s.length) throw FormulaError("#ERROR!") }
        fun peek(): Char? { ws(); return if (i < s.length) s[i] else null }
        fun eat(str: String): Boolean {
            ws()
            if (s.regionMatches(i, str, 0, str.length, ignoreCase = true)) { i += str.length; return true }
            return false
        }

        fun expr(): Any? = comparison()

        fun comparison(): Any? {
            var a = concat()
            while (true) {
                val op = when {
                    eat("<>") -> "<>"; eat("<=") -> "<="; eat(">=") -> ">="
                    eat("=") -> "="; eat("<") -> "<"; eat(">") -> ">"
                    else -> return a
                }
                val b = concat()
                a = compare(scalar(a), scalar(b), op)
            }
        }

        fun concat(): Any? {
            var a = additive()
            while (eat("&")) { val b = additive(); a = text(scalar(a)) + text(scalar(b)) }
            return a
        }

        fun additive(): Any? {
            var a = term()
            while (true) {
                val p = peek()
                if (p == '+') { i++; val b = term(); a = num(scalar(a)) + num(scalar(b)) }
                else if (p == '-') { i++; val b = term(); a = num(scalar(a)) - num(scalar(b)) }
                else return a
            }
        }

        fun term(): Any? {
            var a = power()
            while (true) {
                val p = peek()
                if (p == '*') { i++; val b = power(); a = num(scalar(a)) * num(scalar(b)) }
                else if (p == '/') {
                    i++; val b = power(); val d = num(scalar(b))
                    if (d == 0.0) throw FormulaError("#DIV/0!")
                    a = num(scalar(a)) / d
                } else return a
            }
        }

        fun power(): Any? {
            var a = unary()
            while (peek() == '^') { i++; val b = unary(); a = num(scalar(a)).pow(num(scalar(b))) }
            return a
        }

        fun unary(): Any? {
            val p = peek()
            if (p == '-') { i++; return -num(scalar(unary())) }
            if (p == '+') { i++; return unary() }
            var v = primary()
            if (peek() == '%') { i++; v = num(scalar(v)) / 100.0 }
            return v
        }

        fun primary(): Any? {
            ws()
            if (i >= s.length) throw FormulaError("#ERROR!")
            val ch = s[i]
            if (ch == '(') { i++; val v = expr(); if (!eat(")")) throw FormulaError("#ERROR!"); return v }
            if (ch == '"') {
                i++
                val sb = StringBuilder()
                while (i < s.length) {
                    if (s[i] == '"') { if (i + 1 < s.length && s[i + 1] == '"') { sb.append('"'); i += 2; continue }; break }
                    sb.append(s[i]); i++
                }
                i++
                return sb.toString()
            }
            if (ch.isDigit() || ch == '.') {
                val st = i
                while (i < s.length && (s[i].isDigit() || s[i] == '.')) i++
                if (i < s.length && (s[i] == 'e' || s[i] == 'E')) { i++; if (i < s.length && (s[i] == '+' || s[i] == '-')) i++; while (i < s.length && s[i].isDigit()) i++ }
                return s.substring(st, i).toDoubleOrNull() ?: throw FormulaError("#ERROR!")
            }
            // identifier: function, TRUE/FALSE, cell ref, range, sheet!ref
            val st = i
            if (ch == '\'') {
                val close = s.indexOf('\'', i + 1)
                if (close < 0) throw FormulaError("#REF!")
                val sheetName = s.substring(i + 1, close)
                i = close + 1
                if (!eat("!")) throw FormulaError("#REF!")
                return reference(wb.sheet(sheetName) ?: throw FormulaError("#REF!"))
            }
            while (i < s.length && (s[i].isLetterOrDigit() || s[i] == '$' || s[i] == '_' || s[i] == '.')) i++
            val word = s.substring(st, i)
            if (word.isEmpty()) throw FormulaError("#ERROR!")
            if (i < s.length && s[i] == '!') {
                i++
                return reference(wb.sheet(word) ?: throw FormulaError("#REF!"))
            }
            if (peek() == '(') {
                i++
                val args = ArrayList<Any?>()
                if (peek() != ')') {
                    do { args.add(if (peek() == ',' || peek() == ')') null else expr()) } while (eat(",") || eat(";"))
                }
                if (!eat(")")) throw FormulaError("#ERROR!")
                return call(word.uppercase(), args)
            }
            if (word.equals("TRUE", true)) return true
            if (word.equals("FALSE", true)) return false
            i = st
            return reference(sh)
        }

        fun reference(target: Sheet): Any? {
            ws()
            val st = i
            while (i < s.length && (s[i].isLetterOrDigit() || s[i] == '$')) i++
            val a = CellRef.parse(s.substring(st, i)) ?: throw FormulaError("#NAME?")
            if (i < s.length && s[i] == ':') {
                i++
                val st2 = i
                while (i < s.length && (s[i].isLetterOrDigit() || s[i] == '$')) i++
                val b = CellRef.parse(s.substring(st2, i)) ?: throw FormulaError("#REF!")
                val r0 = minOf(a.first, b.first); val r1 = maxOf(a.first, b.first)
                val c0 = minOf(a.second, b.second); val c1 = maxOf(a.second, b.second)
                val maxR = minOf(r1, maxOf(target.usedRows() - 1, r0))
                val rows = (r0..maxR).map { r -> (c0..c1).map { c -> value(r, c, target) } }
                return FRange(rows)
            }
            return value(a.first, a.second, target)
        }
    }

    // ---------- helpers ----------

    private fun scalar(v: Any?): Any? = if (v is FRange) v.values.firstOrNull()?.firstOrNull() else v

    private fun num(v: Any?): Double = when (v) {
        null -> 0.0
        is Double -> v
        is Boolean -> if (v) 1.0 else 0.0
        is FErr -> throw FormulaError(v.code)
        is String -> v.trim().ifEmpty { "0" }.toDoubleOrNull() ?: throw FormulaError("#VALUE!")
        else -> throw FormulaError("#VALUE!")
    }

    private fun text(v: Any?): String = when (v) {
        null -> ""
        is Double -> Fmt.general(v)
        is Boolean -> if (v) "TRUE" else "FALSE"
        is FErr -> throw FormulaError(v.code)
        else -> v.toString()
    }

    private fun bool(v: Any?): Boolean = when (v) {
        null -> false
        is Boolean -> v
        is Double -> v != 0.0
        is String -> v.equals("TRUE", true) || (v.toDoubleOrNull()?.let { it != 0.0 } ?: false)
        is FErr -> throw FormulaError(v.code)
        else -> false
    }

    private fun compare(a: Any?, b: Any?, op: String): Boolean {
        val c: Int = if ((a is Double || a == null) && (b is Double || b == null)) num(a).compareTo(num(b))
        else if (a is Boolean && b is Boolean) a.compareTo(b)
        else text(a).lowercase().compareTo(text(b).lowercase())
        return when (op) { "=" -> c == 0; "<>" -> c != 0; "<" -> c < 0; ">" -> c > 0; "<=" -> c <= 0; else -> c >= 0 }
    }

    /** All numbers from the arguments, ranges flattened; text and blanks in ranges are skipped. */
    private fun numbers(args: List<Any?>): List<Double> {
        val out = ArrayList<Double>()
        for (a in args) when (a) {
            is FRange -> a.flat().forEach { v -> if (v is Double) out.add(v) else if (v is FErr) throw FormulaError(v.code) }
            null -> {}
            else -> out.add(num(a))
        }
        return out
    }

    private fun flatAll(args: List<Any?>): List<Any?> = args.flatMap { if (it is FRange) it.flat() else listOf(it) }

    /** Criteria like ">5", "<>apple", "=10" or a plain value, used by SUMIF / COUNTIF. */
    private fun matches(v: Any?, crit: Any?): Boolean {
        if (crit is Double) return v is Double && v == crit || (v is String && v.toDoubleOrNull() == crit)
        val cs = text(crit)
        val ops = listOf(">=", "<=", "<>", ">", "<", "=")
        val op = ops.firstOrNull { cs.startsWith(it) }
        val rest = if (op != null) cs.substring(op.length) else cs
        val rn = rest.toDoubleOrNull()
        if (op == null) {
            if (rn != null) return v is Double && v == rn
            if (rest.contains('*') || rest.contains('?')) {
                val rx = Regex("^" + Regex.escape(rest).replace("\\*", "\\E.*\\Q").replace("\\?", "\\E.\\Q") + "$", RegexOption.IGNORE_CASE)
                return rx.matches(text(v))
            }
            return text(v).equals(rest, true)
        }
        return if (rn != null && v is Double) compare(v, rn, op) else compare(text(v), rest, op)
    }

    private fun range(a: Any?): FRange = a as? FRange ?: FRange(listOf(listOf(a)))

    private fun call(name: String, a: List<Any?>): Any? {
        fun arg(i: Int) = a.getOrNull(i)
        fun n(i: Int) = num(scalar(arg(i)))
        fun t(i: Int) = text(scalar(arg(i)))
        return when (name) {
            "SUM" -> numbers(a).sum()
            "AVERAGE", "AVG" -> numbers(a).let { if (it.isEmpty()) throw FormulaError("#DIV/0!") else it.average() }
            "MIN" -> numbers(a).minOrNull() ?: 0.0
            "MAX" -> numbers(a).maxOrNull() ?: 0.0
            "COUNT" -> flatAll(a).count { it is Double }.toDouble()
            "COUNTA" -> flatAll(a).count { it != null && it != "" }.toDouble()
            "COUNTBLANK" -> flatAll(a).count { it == null || it == "" }.toDouble()
            "PRODUCT" -> numbers(a).fold(1.0) { x, y -> x * y }
            "MEDIAN" -> numbers(a).sorted().let { l -> if (l.isEmpty()) throw FormulaError("#NUM!") else if (l.size % 2 == 1) l[l.size / 2] else (l[l.size / 2 - 1] + l[l.size / 2]) / 2 }
            "STDEV", "STDEV.S" -> numbers(a).let { l -> if (l.size < 2) throw FormulaError("#DIV/0!"); val m = l.average(); sqrt(l.sumOf { (it - m) * (it - m) } / (l.size - 1)) }
            "VAR", "VAR.S" -> numbers(a).let { l -> if (l.size < 2) throw FormulaError("#DIV/0!"); val m = l.average(); l.sumOf { (it - m) * (it - m) } / (l.size - 1) }
            "LARGE" -> numbers(listOf(arg(0))).sortedDescending().getOrNull(n(1).toInt() - 1) ?: throw FormulaError("#NUM!")
            "SMALL" -> numbers(listOf(arg(0))).sorted().getOrNull(n(1).toInt() - 1) ?: throw FormulaError("#NUM!")
            "ABS" -> abs(n(0))
            "SQRT" -> n(0).let { if (it < 0) throw FormulaError("#NUM!") else sqrt(it) }
            "POWER" -> n(0).pow(n(1))
            "EXP" -> kotlin.math.exp(n(0))
            "LN" -> kotlin.math.ln(n(0))
            "LOG10" -> kotlin.math.log10(n(0))
            "LOG" -> if (a.size > 1) kotlin.math.ln(n(0)) / kotlin.math.ln(n(1)) else kotlin.math.log10(n(0))
            "MOD" -> n(1).let { d -> if (d == 0.0) throw FormulaError("#DIV/0!"); val x = n(0); x - d * floor(x / d) }
            "INT" -> floor(n(0))
            "ROUND" -> { val p = 10.0.pow(if (a.size > 1) n(1) else 0.0); round(n(0) * p) / p }
            "ROUNDUP" -> { val p = 10.0.pow(if (a.size > 1) n(1) else 0.0); val x = n(0); (if (x >= 0) ceil(x * p) else floor(x * p)) / p }
            "ROUNDDOWN", "TRUNC" -> { val p = 10.0.pow(if (a.size > 1) n(1) else 0.0); val x = n(0); (if (x >= 0) floor(x * p) else ceil(x * p)) / p }
            "CEILING" -> { val s = if (a.size > 1) n(1) else 1.0; if (s == 0.0) 0.0 else ceil(n(0) / s) * s }
            "FLOOR" -> { val s = if (a.size > 1) n(1) else 1.0; if (s == 0.0) 0.0 else floor(n(0) / s) * s }
            "PI" -> Math.PI
            "RAND" -> Math.random()
            "RANDBETWEEN" -> floor(Math.random() * (n(1) - n(0) + 1) + n(0))
            "SIGN" -> kotlin.math.sign(n(0))
            "IF" -> if (bool(scalar(arg(0)))) scalar(arg(1)) ?: 0.0 else if (a.size > 2) scalar(arg(2)) else false
            "IFS" -> { var r: Any? = FErr("#N/A"); var k = 0; while (k + 1 < a.size) { if (bool(scalar(a[k]))) { r = scalar(a[k + 1]); break }; k += 2 }; r }
            "IFERROR" -> try { val v = scalar(arg(0)); if (v is FErr) scalar(arg(1)) else v } catch (e: FormulaError) { scalar(arg(1)) }
            "ISBLANK" -> scalar(arg(0)).let { it == null || it == "" }
            "ISNUMBER" -> scalar(arg(0)) is Double
            "ISTEXT" -> scalar(arg(0)) is String
            "ISERROR" -> try { scalar(arg(0)) is FErr } catch (e: FormulaError) { true }
            "AND" -> flatAll(a).all { bool(it) }
            "OR" -> flatAll(a).any { bool(it) }
            "NOT" -> !bool(scalar(arg(0)))
            "XOR" -> flatAll(a).count { bool(it) } % 2 == 1
            "CONCAT", "CONCATENATE" -> flatAll(a).joinToString("") { text(it) }
            "TEXTJOIN" -> { val sep = t(0); val skip = bool(scalar(arg(1))); flatAll(a.drop(2)).filter { !skip || (it != null && it != "") }.joinToString(sep) { text(it) } }
            "LEN" -> t(0).length.toDouble()
            "UPPER" -> t(0).uppercase()
            "LOWER" -> t(0).lowercase()
            "PROPER" -> t(0).split(" ").joinToString(" ") { w -> w.lowercase().replaceFirstChar { it.uppercase() } }
            "TRIM" -> t(0).trim().replace(Regex("\\s+"), " ")
            "LEFT" -> t(0).take(if (a.size > 1) n(1).toInt() else 1)
            "RIGHT" -> t(0).takeLast(if (a.size > 1) n(1).toInt() else 1)
            "MID" -> t(0).let { s -> val st = (n(1).toInt() - 1).coerceAtLeast(0); if (st >= s.length) "" else s.substring(st, minOf(s.length, st + n(2).toInt())) }
            "FIND", "SEARCH" -> {
                val idx = t(1).indexOf(t(0), if (a.size > 2) n(2).toInt() - 1 else 0, ignoreCase = name == "SEARCH")
                if (idx < 0) throw FormulaError("#VALUE!") else (idx + 1).toDouble()
            }
            "SUBSTITUTE" -> t(0).replace(t(1), t(2))
            "REPLACE" -> t(0).let { s -> val st = (n(1).toInt() - 1).coerceIn(0, s.length); s.substring(0, st) + t(3) + s.substring(minOf(s.length, st + n(2).toInt())) }
            "REPT" -> t(0).repeat(n(1).toInt().coerceIn(0, 1000))
            "VALUE" -> t(0).replace(",", "").toDoubleOrNull() ?: throw FormulaError("#VALUE!")
            "TEXT" -> {
                val v = scalar(arg(0)); val f = t(1)
                if (v is Double) when {
                    f.contains("%") -> Fmt.number(v, if (f.contains(".")) "0.00%" else "0%")
                    f.contains("y", true) || f.contains("d", true) -> Fmt.serialToDate(v)
                    f.contains(",") -> Fmt.number(v, if (f.contains(".")) "#,##0.00" else "#,##0")
                    f.contains(".") -> String.format(java.util.Locale.US, "%." + f.substringAfter('.').length + "f", v)
                    else -> Fmt.general(v)
                } else text(v)
            }
            "TODAY" -> Fmt.todaySerial()
            "NOW" -> Fmt.nowSerial()
            "YEAR", "MONTH", "DAY" -> {
                val c = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"))
                c.clear(); c.set(1899, 11, 30); c.add(java.util.Calendar.DAY_OF_MONTH, n(0).toInt())
                when (name) { "YEAR" -> c.get(java.util.Calendar.YEAR); "MONTH" -> c.get(java.util.Calendar.MONTH) + 1; else -> c.get(java.util.Calendar.DAY_OF_MONTH) }.toDouble()
            }
            "DATE" -> {
                val c = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"))
                c.clear(); c.set(n(0).toInt(), n(1).toInt() - 1, n(2).toInt())
                val base = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply { clear(); set(1899, 11, 30) }
                ((c.timeInMillis - base.timeInMillis) / 86_400_000L).toDouble()
            }
            "DAYS" -> n(0) - n(1)
            "SUMIF" -> {
                val crit = range(arg(0)).values; val sum = if (a.size > 2) range(arg(2)).values else crit
                var tot = 0.0
                crit.forEachIndexed { r, row -> row.forEachIndexed { c, v -> if (matches(v, scalar(arg(1)))) (sum.getOrNull(r)?.getOrNull(c) as? Double)?.let { tot += it } } }
                tot
            }
            "COUNTIF" -> range(arg(0)).flat().count { matches(it, scalar(arg(1))) }.toDouble()
            "AVERAGEIF" -> {
                val crit = range(arg(0)).values; val src = if (a.size > 2) range(arg(2)).values else crit
                val l = ArrayList<Double>()
                crit.forEachIndexed { r, row -> row.forEachIndexed { c, v -> if (matches(v, scalar(arg(1)))) (src.getOrNull(r)?.getOrNull(c) as? Double)?.let { l.add(it) } } }
                if (l.isEmpty()) throw FormulaError("#DIV/0!") else l.average()
            }
            "SUMIFS", "COUNTIFS" -> {
                val start = if (name == "SUMIFS") 1 else 0
                val base = range(arg(start)).values
                var tot = 0.0; var cnt = 0
                base.forEachIndexed { r, row ->
                    row.indices.forEach { c ->
                        var ok = true
                        var k = start
                        while (k + 1 < a.size) { val rv = range(a[k]).values.getOrNull(r)?.getOrNull(c); if (!matches(rv, scalar(a[k + 1]))) { ok = false; break }; k += 2 }
                        if (ok) { cnt++; if (name == "SUMIFS") (range(arg(0)).values.getOrNull(r)?.getOrNull(c) as? Double)?.let { tot += it } }
                    }
                }
                if (name == "SUMIFS") tot else cnt.toDouble()
            }
            "VLOOKUP" -> {
                val key = scalar(arg(0)); val tbl = range(arg(1)).values; val col = n(2).toInt() - 1
                val exact = a.size > 3 && !bool(scalar(arg(3)))
                var found: List<Any?>? = null
                if (exact || key !is Double) found = tbl.firstOrNull { row -> compare(row.firstOrNull(), key, "=") }
                else for (row in tbl) { val v = row.firstOrNull(); if (v is Double && v <= key) found = row else if (v is Double && v > key) break }
                found?.getOrNull(col) ?: throw FormulaError("#N/A")
            }
            "HLOOKUP" -> {
                val key = scalar(arg(0)); val tbl = range(arg(1)).values; val row = n(2).toInt() - 1
                val idx = tbl.firstOrNull()?.indexOfFirst { compare(it, key, "=") } ?: -1
                if (idx < 0) throw FormulaError("#N/A") else tbl.getOrNull(row)?.getOrNull(idx)
            }
            "INDEX" -> range(arg(0)).values.getOrNull(n(1).toInt() - 1)?.getOrNull(if (a.size > 2) n(2).toInt() - 1 else 0) ?: throw FormulaError("#REF!")
            "MATCH" -> {
                val l = range(arg(1)).flat()
                val idx = l.indexOfFirst { compare(it, scalar(arg(0)), "=") }
                if (idx < 0) throw FormulaError("#N/A") else (idx + 1).toDouble()
            }
            "XLOOKUP" -> {
                val l = range(arg(1)).flat(); val r = range(arg(2)).flat()
                val idx = l.indexOfFirst { compare(it, scalar(arg(0)), "=") }
                if (idx < 0) { if (a.size > 3) scalar(arg(3)) else throw FormulaError("#N/A") } else r.getOrNull(idx)
            }
            "CHOOSE" -> scalar(arg(n(0).toInt()))
            "ROWS" -> range(arg(0)).values.size.toDouble()
            "COLUMNS" -> (range(arg(0)).values.firstOrNull()?.size ?: 0).toDouble()
            "PMT" -> { val rate = n(0); val nper = n(1); val pv = n(2); if (rate == 0.0) -pv / nper else -(rate * pv) / (1 - (1 + rate).pow(-nper)) }
            "FV" -> { val rate = n(0); val nper = n(1); val pmt = n(2); val pv = if (a.size > 3) n(3) else 0.0; if (rate == 0.0) -(pv + pmt * nper) else -(pv * (1 + rate).pow(nper) + pmt * ((1 + rate).pow(nper) - 1) / rate) }
            "NA" -> FErr("#N/A")
            else -> throw FormulaError("#NAME?")
        }
    }

    companion object {
        val FUNCTIONS = listOf(
            "SUM", "AVERAGE", "MIN", "MAX", "COUNT", "COUNTA", "COUNTBLANK", "PRODUCT", "MEDIAN", "STDEV", "VAR", "LARGE", "SMALL",
            "ROUND", "ROUNDUP", "ROUNDDOWN", "INT", "MOD", "ABS", "SQRT", "POWER", "EXP", "LN", "LOG", "CEILING", "FLOOR", "PI", "RAND", "RANDBETWEEN",
            "IF", "IFS", "IFERROR", "AND", "OR", "NOT", "ISBLANK", "ISNUMBER", "ISTEXT",
            "SUMIF", "SUMIFS", "COUNTIF", "COUNTIFS", "AVERAGEIF", "VLOOKUP", "HLOOKUP", "XLOOKUP", "INDEX", "MATCH", "CHOOSE",
            "CONCAT", "CONCATENATE", "TEXTJOIN", "LEN", "UPPER", "LOWER", "PROPER", "TRIM", "LEFT", "RIGHT", "MID", "FIND", "SEARCH", "SUBSTITUTE", "REPLACE", "REPT", "TEXT", "VALUE",
            "TODAY", "NOW", "DATE", "YEAR", "MONTH", "DAY", "DAYS", "PMT", "FV"
        )
    }
}
