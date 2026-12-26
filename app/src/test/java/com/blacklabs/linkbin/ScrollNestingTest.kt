package com.blacklabs.linkbin

import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/**
 * Guards against the home-tile long-press crash: the shared popup
 * (ui/common/Popups.kt) already caps and vertically scrolls its text slot,
 * so a verticalScroll / LazyColumn / LazyVerticalGrid placed in that slot
 * without its own height bound is measured with infinite max height and
 * throws IllegalStateException the moment the dialog opens.
 *
 * Fix for a flagged site: drop the inner verticalScroll (the popup scrolls),
 * or bound the scrollable with heightIn(max = ...) / height(...).
 *
 * All known sites were fixed in 1.0.2 (home tiles plus chat, passwords,
 * editors, browser, services and settings dialogs); the allowlist is empty
 * and any new unbounded scrollable in a dialog text slot fails this test.
 */
class ScrollNestingTest {

    private val knownUnbounded = emptyMap<String, Int>()

    @Test fun dialogTextSlotsHaveNoUnboundedVerticalScrollable() {
        val root = sourceRoot()
        assumeTrue("source tree not found from ${System.getProperty("user.dir")}", root != null)
        val found = sortedMapOf<String, Int>()
        root!!.walkTopDown().filter { it.isFile && it.extension == "kt" }.forEach { file ->
            val count = unboundedInDialogText(strip(file.readText()))
            if (count > 0) found[file.relativeTo(root).path.replace(File.separatorChar, '/')] = count
        }
        assertEquals(
            "Unbounded vertical scrollable in an AlertDialog text slot crashes on open " +
                "(popup already scrolls). Drop the inner verticalScroll or add heightIn(max = ...). " +
                "If you fixed an allowlisted site, update knownUnbounded.",
            knownUnbounded.toSortedMap(), found
        )
    }

    private fun sourceRoot(): File? {
        var dir: File? = File(System.getProperty("user.dir")).absoluteFile
        while (dir != null) {
            for (candidate in listOf(File(dir, "app/src/main/java"), File(dir, "src/main/java"))) {
                if (candidate.isDirectory) return candidate
            }
            dir = dir.parentFile
        }
        return null
    }

    private val scrollable = Regex("""\b(verticalScroll|LazyColumn|LazyVerticalGrid|LazyVerticalStaggeredGrid)\s*\(""")
    private val bound = Regex("""\b(heightIn|height)\s*\(""")

    private fun unboundedInDialogText(s: String): Int {
        var violations = 0
        for (dialog in Regex("""\bAlertDialog\s*\(""").findAll(s)) {
            if (s.substring(maxOf(0, dialog.range.first - 10), dialog.range.first + 12).contains("fun AlertDialog")) continue
            val callEnd = match(s, dialog.range.last, '(', ')')
            val body = s.substring(dialog.range.last + 1, callEnd)
            val textSlot = Regex("""\btext\s*=\s*\{""").find(body) ?: continue
            val slotStart = dialog.range.last + 1 + textSlot.range.last
            val slot = s.substring(slotStart, match(s, slotStart, '{', '}'))
            for (hit in scrollable.findAll(slot)) {
                val before = slot.substring(maxOf(0, hit.range.first - 300), hit.range.first)
                val after = slot.substring(hit.range.first, minOf(slot.length, hit.range.first + 120))
                if (!bound.containsMatchIn(before) && !bound.containsMatchIn(after)) violations++
            }
        }
        return violations
    }

    /** Index of the closer matching the opener at [start]. */
    private fun match(s: String, start: Int, open: Char, close: Char): Int {
        var depth = 0
        for (i in start until s.length) {
            if (s[i] == open) depth++
            else if (s[i] == close && --depth == 0) return i
        }
        return s.length - 1
    }

    /** Blanks out strings and comments, preserving offsets and newlines. */
    private fun strip(s: String): String {
        val out = s.toCharArray()
        var i = 0
        fun blank(from: Int, to: Int) {
            for (k in from until minOf(to, s.length)) if (out[k] != '\n') out[k] = ' '
        }
        while (i < s.length) {
            when {
                s.startsWith("//", i) -> {
                    val end = s.indexOf('\n', i).let { if (it < 0) s.length else it }
                    blank(i, end); i = end
                }
                s.startsWith("/*", i) -> {
                    val end = s.indexOf("*/", i).let { if (it < 0) s.length else it + 2 }
                    blank(i, end); i = end
                }
                s.startsWith("\"\"\"", i) -> {
                    val end = s.indexOf("\"\"\"", i + 3).let { if (it < 0) s.length else it + 3 }
                    blank(i, end); i = end
                }
                s[i] == '"' || s[i] == '\'' -> {
                    val quote = s[i]
                    var j = i + 1
                    while (j < s.length && s[j] != quote && s[j] != '\n') {
                        if (s[j] == '\\') j++
                        j++
                    }
                    blank(i, minOf(s.length, j + 1)); i = j + 1
                }
                else -> i++
            }
        }
        return String(out)
    }
}
