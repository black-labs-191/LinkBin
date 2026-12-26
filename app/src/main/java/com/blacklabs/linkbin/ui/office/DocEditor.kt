package com.blacklabs.linkbin.ui.office

import android.graphics.Typeface
import android.text.Editable
import android.text.InputType
import android.text.Layout
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.TextWatcher
import android.text.style.AbsoluteSizeSpan
import android.text.style.AlignmentSpan
import android.text.style.BackgroundColorSpan
import android.text.style.BulletSpan
import android.text.style.ForegroundColorSpan
import android.text.style.StrikethroughSpan
import android.text.style.StyleSpan
import android.text.style.TypefaceSpan
import android.text.style.UnderlineSpan
import android.view.Gravity
import android.widget.EditText
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Save
import com.blacklabs.linkbin.ui.common.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import com.blacklabs.linkbin.ui.common.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.blacklabs.linkbin.VaultViewModel
import com.blacklabs.linkbin.data.FileEntity
import com.blacklabs.linkbin.office.DocModel
import com.blacklabs.linkbin.office.DocSpans
import com.blacklabs.linkbin.office.Docx
import com.blacklabs.linkbin.office.HeadingSpan
import com.blacklabs.linkbin.office.NumberSpan
import com.blacklabs.linkbin.office.AlignSpan
import com.blacklabs.linkbin.office.BoxSpan
import com.blacklabs.linkbin.office.LineSpacingSpan
import com.blacklabs.linkbin.office.OfficePdf
import com.blacklabs.linkbin.office.PageBreakSpan
import com.blacklabs.linkbin.office.Rtf
import com.blacklabs.linkbin.office.TableSpan
import android.graphics.BitmapFactory
import android.graphics.drawable.BitmapDrawable
import android.text.style.ImageSpan
import android.text.style.QuoteSpan
import android.text.style.URLSpan
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File

private class Snap(val text: CharSequence, val selStart: Int, val selEnd: Int)

/** Word-style editor for .docx (and plain .txt / .md): fonts, colours, headings, lists, alignment, PDF export. */
@Composable
fun DocEditor(vm: VaultViewModel, file: FileEntity, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val co = rememberCoroutineScope()
    val cs = MaterialTheme.colorScheme
    val density = LocalDensity.current.density
    val isDocx = file.name.endsWith(".docx", true)
    val isPlain = file.name.endsWith(".txt", true) || file.name.endsWith(".md", true) || file.name.endsWith(".log", true) || file.name.endsWith(".csv", true) || file.name.endsWith(".json", true) || file.name.endsWith(".xml", true) || file.name.endsWith(".html", true)
    var content by remember { mutableStateOf<CharSequence?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var editText by remember { mutableStateOf<EditText?>(null) }
    var dirty by remember { mutableStateOf(false) }
    var words by remember { mutableIntStateOf(0) }
    var menu by remember { mutableStateOf(false) }
    var sizeMenu by remember { mutableStateOf(false) }
    var styleMenu by remember { mutableStateOf(false) }
    var colorPick by remember { mutableStateOf<String?>(null) }
    var findDialog by remember { mutableStateOf(false) }
    var confirmExit by remember { mutableStateOf(false) }
    var zoom by remember { mutableStateOf(1f) }
    var ribbonTab by remember { mutableStateOf("Home") }
    var pageW by remember { mutableIntStateOf(11906) }
    var pageH by remember { mutableIntStateOf(16838) }
    var marginTwips by remember { mutableIntStateOf(1440) }
    var draftOffer by remember { mutableStateOf<File?>(null) }
    var recentsDialog by remember { mutableStateOf(false) }
    var tableDialog by remember { mutableStateOf(false) }
    var linkDialog by remember { mutableStateOf(false) }
    val isRtf = file.name.endsWith(".rtf", true)
    val undo = remember { ArrayList<Snap>() }
    val redo = remember { ArrayList<Snap>() }
    var lastSnap by remember { mutableStateOf(0L) }
    var restoring by remember { mutableStateOf(false) }

    LaunchedEffect(file.id) {
        OfficeRecents.record(vm, file, "doc")
        draftOffer = OfficeDrafts.recoverable(ctx, "doc", file, if (isDocx) "docx" else "txt")
        try {
            content = withContext(Dispatchers.IO) {
                val f = File(file.path)
                when {
                    isDocx && f.length() > 0 -> {
                        val m = Docx.read(f)
                        pageW = m.pageW; pageH = m.pageH; marginTwips = m.margin
                        DocSpans.toSpannable(m, density)
                    }
                    isDocx -> SpannableStringBuilder("")
                    isRtf -> DocSpans.toSpannable(Rtf.read(f.readText()), density)
                    isPlain || file.mime.startsWith("text/") -> SpannableStringBuilder(f.readText())
                    else -> throw IllegalStateException("format")
                }
            }
        } catch (e: Exception) {
            error = if (e.message == "format") "LinkBin edits .docx, .rtf, .txt and .md files. Old .doc / .odt files can be opened in another app." else "Could not read this document."
        }
    }

    // autosave draft every few seconds while there are unsaved changes
    LaunchedEffect(Unit) {
        while (true) {
            delay(8000)
            val et = editText
            if (dirty && et != null) {
                val snapshot = SpannableStringBuilder(et.text)
                withContext(Dispatchers.IO) {
                    try {
                        val d = OfficeDrafts.draftFile(ctx, "doc", file, if (isDocx) "docx" else "txt")
                        if (isDocx) Docx.write(d, DocSpans.fromSpanned(snapshot).also { it.pageW = pageW; it.pageH = pageH; it.margin = marginTwips })
                        else d.writeText(snapshot.toString())
                    } catch (_: Exception) { }
                }
            }
        }
    }

    val et0 = editText
    fun pushUndo(force: Boolean = false) {
        val et = editText ?: return
        val now = System.currentTimeMillis()
        if (!force && now - lastSnap < 900) return
        lastSnap = now
        undo.add(Snap(SpannableStringBuilder(et.text), et.selectionStart, et.selectionEnd)); if (undo.size > 60) undo.removeAt(0)
        redo.clear()
    }
    fun restore(s: Snap) {
        val et = editText ?: return
        restoring = true
        et.setText(SpannableStringBuilder(s.text), android.widget.TextView.BufferType.EDITABLE)
        et.setSelection(s.selStart.coerceIn(0, et.length()), s.selEnd.coerceIn(0, et.length()))
        restoring = false
        dirty = true
    }

    fun sel(): Pair<Int, Int> { val et = editText!!; return minOf(et.selectionStart, et.selectionEnd).coerceAtLeast(0) to maxOf(et.selectionStart, et.selectionEnd).coerceAtLeast(0) }

    /** Turns a character style on or off over the selection (or for what you type next). */
    fun charStyle(match: (Any) -> Boolean, make: () -> Any, force: Boolean? = null) {
        val et = editText ?: return
        pushUndo(true)
        val t = et.text
        val (s, e) = sel()
        val spans = t.getSpans(s, maxOf(e, s), Any::class.java).filter(match)
        val coveredAll = if (e > s) (s until e).all { i -> spans.any { t.getSpanStart(it) <= i && t.getSpanEnd(it) > i } } else spans.any { t.getSpanStart(it) <= s && t.getSpanEnd(it) >= s && t.getSpanEnd(it) > t.getSpanStart(it) || t.getSpanStart(it) == s && t.getSpanEnd(it) == s }
        val on = force ?: !coveredAll
        // cut existing matching spans out of the range
        for (sp in spans) {
            val a = t.getSpanStart(sp); val b = t.getSpanEnd(sp)
            t.removeSpan(sp)
            if (a < s) t.setSpan(make(), a, s, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            if (b > e) t.setSpan(make(), e, b, Spanned.SPAN_EXCLUSIVE_INCLUSIVE)
        }
        if (on) t.setSpan(make(), s, e, if (e > s) Spanned.SPAN_EXCLUSIVE_INCLUSIVE else Spanned.SPAN_INCLUSIVE_INCLUSIVE)
        dirty = true
    }
    fun replaceSpan(cls: Class<*>, make: (() -> Any)?) {
        val et = editText ?: return
        pushUndo(true)
        val t = et.text
        val (s, e) = sel()
        for (sp in t.getSpans(s, maxOf(e, s), cls)) {
            val a = t.getSpanStart(sp); val b = t.getSpanEnd(sp)
            if (b < s || a > e) continue
            t.removeSpan(sp)
            if (sp is AbsoluteSizeSpan) { if (a < s) t.setSpan(AbsoluteSizeSpan(sp.size, sp.dip), a, s, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE); if (b > e) t.setSpan(AbsoluteSizeSpan(sp.size, sp.dip), e, b, Spanned.SPAN_EXCLUSIVE_INCLUSIVE) }
            if (sp is ForegroundColorSpan) { if (a < s) t.setSpan(ForegroundColorSpan(sp.foregroundColor), a, s, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE); if (b > e) t.setSpan(ForegroundColorSpan(sp.foregroundColor), e, b, Spanned.SPAN_EXCLUSIVE_INCLUSIVE) }
            if (sp is BackgroundColorSpan) { if (a < s) t.setSpan(BackgroundColorSpan(sp.backgroundColor), a, s, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE); if (b > e) t.setSpan(BackgroundColorSpan(sp.backgroundColor), e, b, Spanned.SPAN_EXCLUSIVE_INCLUSIVE) }
            if (sp is TypefaceSpan) { if (a < s) t.setSpan(TypefaceSpan(sp.family), a, s, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE); if (b > e) t.setSpan(TypefaceSpan(sp.family), e, b, Spanned.SPAN_EXCLUSIVE_INCLUSIVE) }
        }
        if (make != null) t.setSpan(make(), s, e, if (e > s) Spanned.SPAN_EXCLUSIVE_INCLUSIVE else Spanned.SPAN_INCLUSIVE_INCLUSIVE)
        dirty = true
    }
    /** Paragraph formatting (alignment, heading, list) for every paragraph in the selection. */
    fun paragraph(kind: String, value: Int) {
        val et = editText ?: return
        pushUndo(true)
        val t = et.text
        val (s, e) = sel()
        val str = t.toString()
        if (str.isEmpty() || (s == str.length && (s == 0 || str[s - 1] == '\n'))) { t.append(" "); et.setSelection(t.length - 1) }
        val str2 = t.toString()
        val pStart = if (s == 0) 0 else str2.lastIndexOf('\n', s - 1) + 1
        var pos = pStart
        var number = 0
        while (true) {
            val nl = str2.indexOf('\n', pos)
            val pEnd = if (nl < 0) str2.length else nl + 1
            if (pEnd <= pos) break
            when (kind) {
                "align" -> {
                    t.getSpans(pos, pEnd, AlignmentSpan::class.java).forEach { t.removeSpan(it) }
                    t.getSpans(pos, pEnd, AlignSpan::class.java).forEach { t.removeSpan(it) }
                    if (value != 0) {
                        t.setSpan(AlignmentSpan.Standard(when (value) { 1 -> Layout.Alignment.ALIGN_CENTER; 2 -> Layout.Alignment.ALIGN_OPPOSITE; else -> Layout.Alignment.ALIGN_NORMAL }), pos, pEnd, Spanned.SPAN_PARAGRAPH)
                        t.setSpan(AlignSpan(value), pos, pEnd, Spanned.SPAN_PARAGRAPH)
                    }
                }
                "table" -> {
                    t.getSpans(pos, pEnd, TableSpan::class.java).forEach { t.removeSpan(it) }
                    if (value == 1) t.setSpan(TableSpan(), pos, pEnd, Spanned.SPAN_PARAGRAPH)
                }
                "box" -> {
                    t.getSpans(pos, pEnd, BoxSpan::class.java).forEach { t.removeSpan(it) }
                    if (value == 1) t.setSpan(BoxSpan(), pos, pEnd, Spanned.SPAN_PARAGRAPH)
                }
                "spacing" -> {
                    t.getSpans(pos, pEnd, LineSpacingSpan::class.java).forEach { t.removeSpan(it) }
                    if (value != 100) t.setSpan(LineSpacingSpan(value / 100f), pos, pEnd, Spanned.SPAN_PARAGRAPH)
                    et.setLineSpacing(0f, value / 100f)
                }
                "heading" -> {
                    t.getSpans(pos, pEnd, HeadingSpan::class.java).forEach { t.removeSpan(it) }
                    t.getSpans(pos, pEnd, StyleSpan::class.java).filter { (t.getSpanFlags(it) and Spanned.SPAN_PARAGRAPH) == Spanned.SPAN_PARAGRAPH }.forEach { t.removeSpan(it) }
                    if (value != 0) {
                        t.setSpan(HeadingSpan(value), pos, pEnd, Spanned.SPAN_PARAGRAPH)
                        t.setSpan(StyleSpan(Typeface.BOLD), pos, pEnd, Spanned.SPAN_PARAGRAPH)
                    }
                }
                "list" -> {
                    t.getSpans(pos, pEnd, BulletSpan::class.java).forEach { t.removeSpan(it) }
                    t.getSpans(pos, pEnd, NumberSpan::class.java).forEach { t.removeSpan(it) }
                    if (value == 1) t.setSpan(BulletSpan((14 * density).toInt()), pos, pEnd, Spanned.SPAN_PARAGRAPH)
                    if (value == 2) { number++; t.setSpan(NumberSpan(number), pos, pEnd, Spanned.SPAN_PARAGRAPH) }
                }
            }
            if (nl < 0) break
            pos = pEnd
            if (pos > e || pos >= str2.length) break
        }
        dirty = true
        et.invalidate()
    }

    fun model(): DocModel? = editText?.let { DocSpans.fromSpanned(it.text).also { m -> m.pageW = pageW; m.pageH = pageH; m.margin = marginTwips } }

    fun save(then: (() -> Unit)? = null) {
        val et = editText ?: return
        val snapshot = SpannableStringBuilder(et.text)
        co.launch {
            val ok = withContext(Dispatchers.IO) {
                try {
                    val target = File(file.path)
                    val tmp = File(target.parentFile, target.name + ".tmp")
                    if (isDocx) Docx.write(tmp, DocSpans.fromSpanned(snapshot).also { it.pageW = pageW; it.pageH = pageH; it.margin = marginTwips }) else if (isRtf) tmp.writeText(Rtf.write(DocSpans.fromSpanned(snapshot))) else tmp.writeText(snapshot.toString())
                    if (!tmp.renameTo(target)) { tmp.copyTo(target, true); tmp.delete() }
                    true
                } catch (e: Exception) { false }
            }
            if (ok) { dirty = false; OfficeDrafts.clear(ctx, "doc", file, if (isDocx) "docx" else "txt"); vm.fileChanged(file); vm.say("Saved") } else vm.say("Could not save")
            then?.invoke()
        }
    }

    val exportTarget = remember { mutableStateOf<File?>(null) }
    val saver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { uri ->
        val f = exportTarget.value
        if (uri != null && f != null) co.launch {
            withContext(Dispatchers.IO) { try { ctx.contentResolver.openOutputStream(uri)?.use { o -> f.inputStream().use { it.copyTo(o) } } } catch (_: Exception) { } }
            vm.say("Saved to your phone")
        }
    }

    fun applyZoom(z: Float) {
        zoom = z.coerceIn(0.4f, 3f)
        editText?.textSize = 16f * zoom
    }
    fun insertAtCursor(text: String) {
        val et = editText ?: return
        pushUndo(true)
        val at = et.selectionStart.coerceAtLeast(0)
        et.text.insert(at, text)
        et.setSelection(at + text.length)
        dirty = true
    }
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        co.launch {
            val path = withContext(Dispatchers.IO) {
                try {
                    val dir = File(ctx.filesDir, "doc-images").apply { mkdirs() }
                    val out = File(dir, "img-${System.currentTimeMillis()}.jpg")
                    val bmp = OfficePdf.loadUpright(ctx, uri, 1600) ?: return@withContext null
                    out.outputStream().use { bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 90, it) }
                    out.path
                } catch (e: Exception) { null }
            }
            val et = editText
            if (path != null && et != null) {
                pushUndo(true)
                val at = et.selectionStart.coerceAtLeast(0)
                et.text.insert(at, "\n\uFFFC\n")
                val bmp = BitmapFactory.decodeFile(path)
                if (bmp != null) {
                    val w = minOf(bmp.width, (320 * density).toInt())
                    val h = if (bmp.width > 0) w * bmp.height / bmp.width else w
                    val d = BitmapDrawable(ctx.resources, bmp)
                    d.setBounds(0, 0, w, h)
                    et.text.setSpan(ImageSpan(d, path), at + 1, at + 2, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
                et.setSelection(at + 3)
                dirty = true
            } else vm.say("Could not add that picture")
        }
    }
    fun insertTable(rows: Int, cols: Int) {
        val et = editText ?: return
        pushUndo(true)
        val at = et.selectionStart.coerceAtLeast(0)
        val header = (1..cols).joinToString("\t") { "Column $it" }
        val body = (1 until rows).joinToString("\n") { (1..cols).joinToString("\t") { "" } }
        val text = "\n" + header + if (rows > 1) "\n" + body else ""
        et.text.insert(at, text + "\n")
        var pos = at + 1
        repeat(rows) {
            val nl = et.text.indexOf('\n', pos)
            val end = if (nl < 0) et.text.length else nl + 1
            et.text.setSpan(TableSpan(), pos, end, Spanned.SPAN_PARAGRAPH)
            pos = end
        }
        et.setSelection(at + 1)
        dirty = true
    }
    fun tableRowOp(addRow: Boolean, addCol: Boolean, delete: Boolean) {
        val et = editText ?: return
        val t = et.text
        val (selStart, _) = sel()
        val lineStart = if (selStart == 0) 0 else t.lastIndexOf('\n', selStart - 1) + 1
        var lineEnd = t.indexOf('\n', lineStart)
        if (lineEnd < 0) lineEnd = t.length
        if (t.getSpans(lineStart, lineEnd + 1, TableSpan::class.java).isEmpty()) { vm.say("Put the cursor in a table row first"); return }
        pushUndo(true)
        val line = t.substring(lineStart, lineEnd)
        val cols = line.count { it == '\t' } + 1
        when {
            addRow -> {
                val newLine = "\n" + (1..cols).joinToString("\t") { "" }
                t.insert(lineEnd, newLine)
                t.setSpan(TableSpan(), lineEnd + 1, lineEnd + newLine.length + 1, Spanned.SPAN_PARAGRAPH)
            }
            addCol -> {
                var pos = lineStart
                while (true) {
                    var end = t.indexOf('\n', pos); if (end < 0) end = t.length
                    if (t.getSpans(pos, end + 1, TableSpan::class.java).isEmpty()) break
                    t.insert(end, "\t")
                    val nl = t.indexOf('\n', pos)
                    if (nl < 0) break
                    pos = nl + 1
                    if (pos >= t.length) break
                }
            }
            delete && addCol -> {}
            delete -> {
                // delete current row (or last column when line has tabs and cursor in last cell handled by row delete)
                val delEnd = if (lineEnd < t.length) lineEnd + 1 else lineEnd
                t.delete(lineStart, delEnd)
            }
        }
        dirty = true
    }
    fun deleteTableCol() {
        val et = editText ?: return
        val t = et.text
        val (selStart, _) = sel()
        val lineStart0 = if (selStart == 0) 0 else t.lastIndexOf('\n', selStart - 1) + 1
        val colIdx = t.substring(lineStart0, selStart).count { it == '\t' }
        // walk to first table row
        var pos = lineStart0
        while (pos > 0) {
            val prevEnd = pos - 1
            val prevStart = if (prevEnd == 0) 0 else t.lastIndexOf('\n', prevEnd - 1) + 1
            if (t.getSpans(prevStart, pos, TableSpan::class.java).isEmpty()) break
            pos = prevStart
        }
        pushUndo(true)
        while (pos < t.length) {
            var end = t.indexOf('\n', pos); if (end < 0) end = t.length
            if (t.getSpans(pos, end + 1, TableSpan::class.java).isEmpty()) break
            val cells = t.substring(pos, end).split('\t')
            if (cells.size > 1 && colIdx < cells.size) {
                val newLine = cells.filterIndexed { i, _ -> i != colIdx }.joinToString("\t")
                t.replace(pos, end, newLine)
                end = pos + newLine.length
            }
            if (end >= t.length) break
            pos = end + 1
        }
        dirty = true
    }

    BackHandler { if (dirty) confirmExit = true else onClose() }

    Column(Modifier.fillMaxSize().background(cs.background).statusBarsPadding().navigationBarsPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().background(androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(cs.primaryContainer, cs.surface))).padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { if (dirty) confirmExit = true else onClose() }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
            Column(Modifier.weight(1f)) {
                Text(file.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text((if (dirty) "Edited · autosaved draft · " else "") + "$words words · ~${maxOf(1, (words + 449) / 450)} page(s) · ${if (pageW > pageH) "Landscape" else "Portrait"}", fontSize = 11.sp, color = cs.onSurfaceVariant)
            }
            IconButton(onClick = { undo.removeLastOrNull()?.let { s -> editText?.let { redo.add(Snap(SpannableStringBuilder(it.text), it.selectionStart, it.selectionEnd)) }; restore(s) } }, enabled = et0 != null) { Icon(Icons.AutoMirrored.Rounded.Undo, "Undo") }
            IconButton(onClick = { redo.removeLastOrNull()?.let { s -> editText?.let { undo.add(Snap(SpannableStringBuilder(it.text), it.selectionStart, it.selectionEnd)) }; restore(s) } }, enabled = et0 != null) { Icon(Icons.AutoMirrored.Rounded.Redo, "Redo") }
            IconButton(onClick = { save() }) { Icon(Icons.Rounded.Save, "Save", tint = if (dirty) cs.primary else cs.onSurface) }
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, "More") }
                DropdownMenu(menu, { menu = false }) {
                    DropdownMenuItem(text = { Text("Export as PDF") }, onClick = {
                        menu = false
                        val et = editText ?: return@DropdownMenuItem
                        val txt = SpannableStringBuilder(et.text)
                        co.launch {
                            val out = File(ctx.cacheDir, file.name.substringBeforeLast('.') + ".pdf")
                            withContext(Dispatchers.IO) { OfficePdf.textToPdf(txt, out, pageW = pageW / 20, pageH = pageH / 20, marginPt = marginTwips / 20) }
                            vm.addToLibrary(out, out.name, "application/pdf", file.folderId, move = true, message = "PDF saved in LinkBin")
                        }
                    })
                    if (isDocx) DropdownMenuItem(text = { Text("Save a copy as text (.txt)") }, onClick = {
                        menu = false
                        val t = editText?.text?.toString() ?: ""
                        co.launch {
                            val out = File(ctx.cacheDir, file.name.substringBeforeLast('.') + ".txt")
                            withContext(Dispatchers.IO) { out.writeText(t) }
                            vm.addToLibrary(out, out.name, "text/plain", file.folderId, move = true, message = "Saved ${out.name}")
                        }
                    })
                    if (!isDocx) DropdownMenuItem(text = { Text("Save a copy as Word (.docx)") }, onClick = {
                        menu = false
                        val m = model() ?: return@DropdownMenuItem
                        co.launch {
                            val out = File(ctx.cacheDir, file.name.substringBeforeLast('.') + ".docx")
                            withContext(Dispatchers.IO) { Docx.write(out, m) }
                            vm.addToLibrary(out, out.name, "application/vnd.openxmlformats-officedocument.wordprocessingml.document", file.folderId, move = true, message = "Saved ${out.name}")
                        }
                    })
                    DropdownMenuItem(text = { Text("Save to phone…") }, onClick = { menu = false; save { exportTarget.value = File(file.path); saver.launch(file.name) } })
                    DropdownMenuItem(text = { Text("Share") }, onClick = { menu = false; save { vm.shareFile(ctx, file) } })
                    DropdownMenuItem(text = { Text("Print") }, onClick = {
                        menu = false
                        val et = editText ?: return@DropdownMenuItem
                        val txt = SpannableStringBuilder(et.text)
                        co.launch {
                            val out = File(ctx.cacheDir, file.name.substringBeforeLast('.') + ".pdf")
                            withContext(Dispatchers.IO) { OfficePdf.textToPdf(txt, out, pageW = pageW / 20, pageH = pageH / 20, marginPt = marginTwips / 20) }
                            printPdfFile(ctx, out, file.name)
                        }
                    })
                    DropdownMenuItem(text = { Text("Recent documents") }, onClick = { menu = false; recentsDialog = true })
                    listOf("UPPERCASE", "lowercase", "Title Case").forEach { action ->
                        DropdownMenuItem(text = { Text(action) }, onClick = {
                            menu = false
                            val et = editText ?: return@DropdownMenuItem
                            val (start, end) = sel()
                            if (start == end) vm.say("Select text first")
                            else {
                                val source = et.text.substring(start, end)
                                val result = when (action) {
                                    "UPPERCASE" -> source.uppercase()
                                    "lowercase" -> source.lowercase()
                                    else -> Regex("[\\p{L}]+").replace(source) { it.value.lowercase().replaceFirstChar { ch -> ch.titlecase() } }
                                }
                                et.text.replace(start, end, result)
                                et.setSelection(start, start + result.length)
                            }
                        })
                    }
                    DropdownMenuItem(text = { Text("Find & replace") }, onClick = { menu = false; findDialog = true })
                    DropdownMenuItem(text = { Text("Insert date and time") }, onClick = {
                        menu = false
                        editText?.let { et -> pushUndo(true); et.text.insert(et.selectionStart.coerceAtLeast(0), java.text.DateFormat.getDateTimeInstance().format(java.util.Date())) }
                    })
                    DropdownMenuItem(text = { Text("Bigger text on screen") }, onClick = { applyZoom(zoom * 1.15f) })
                    DropdownMenuItem(text = { Text("Smaller text on screen") }, onClick = { applyZoom(zoom / 1.15f) })
                    DropdownMenuItem(text = { Text("Open in another app") }, onClick = { menu = false; save { vm.openExternally(ctx, file) } })
                }
            }
        }

        if (isDocx || isRtf) {
            Ribbon(listOf("Home", "Insert", "Layout", "Review"), ribbonTab, { ribbonTab = it }) {
                when (ribbonTab) {
                    "Home" -> {
                        ToolChip("Title", false, bold = true) { paragraph("heading", 9) }
                        ToolChip("Heading 1", false, bold = true) { paragraph("heading", 1) }
                        ToolChip("Heading 2", false, bold = true) { paragraph("heading", 2) }
                        ToolChip("Normal", false) { paragraph("heading", 0) }
                        ToolChip("B", false, bold = true) { charStyle({ it is StyleSpan && (it.style == Typeface.BOLD || it.style == Typeface.BOLD_ITALIC) }, { StyleSpan(Typeface.BOLD) }) }
                        ToolChip("I", false, italic = true) { charStyle({ it is StyleSpan && (it.style == Typeface.ITALIC || it.style == Typeface.BOLD_ITALIC) }, { StyleSpan(Typeface.ITALIC) }) }
                        ToolChip("U", false, underline = true) { charStyle({ it is UnderlineSpan }, { UnderlineSpan() }) }
                        ToolChip("S", false, strike = true) { charStyle({ it is StrikethroughSpan }, { StrikethroughSpan() }) }
                        Box {
                            ToolChip("Font ▾", false) { styleMenu = true }
                            DropdownMenu(styleMenu, { styleMenu = false }) {
                                listOf("sans-serif" to "Sans (Calibri-like)", "serif" to "Serif (Times-like)", "monospace" to "Mono (Courier-like)").forEach { (fam, l) ->
                                    DropdownMenuItem(text = { Text(l) }, onClick = { styleMenu = false; replaceSpan(TypefaceSpan::class.java) { TypefaceSpan(fam) } })
                                }
                            }
                        }
                        Box {
                            ToolChip("Size ▾", false) { sizeMenu = true }
                            DropdownMenu(sizeMenu, { sizeMenu = false }) {
                                listOf(8, 9, 10, 11, 12, 14, 16, 18, 20, 24, 28, 32, 36, 48).forEach { pt ->
                                    DropdownMenuItem(text = { Text("$pt pt") }, onClick = { sizeMenu = false; replaceSpan(AbsoluteSizeSpan::class.java) { AbsoluteSizeSpan((pt * 1.33f).toInt(), true) } })
                                }
                                DropdownMenuItem(text = { Text("Default size") }, onClick = { sizeMenu = false; replaceSpan(AbsoluteSizeSpan::class.java, null) })
                            }
                        }
                        ToolChip("A colour", false, color = Color(0xFFE5484D)) { colorPick = "text" }
                        ToolChip("Highlight", false, color = Color(0xFFFFE066)) { colorPick = "hl" }
                        ToolChip("⇤ Left", false) { paragraph("align", 0) }
                        ToolChip("≡ Centre", false) { paragraph("align", 1) }
                        ToolChip("⇥ Right", false) { paragraph("align", 2) }
                        ToolChip("☰ Justify", false) { paragraph("align", 3) }
                        ToolChip("• Bullets", false) { paragraph("list", 1) }
                        ToolChip("1. Numbering", false) { paragraph("list", 2) }
                        ToolChip("No list", false) { paragraph("list", 0) }
                        ToolChip("Spacing 1.0", false) { paragraph("spacing", 100) }
                        ToolChip("Spacing 1.5", false) { paragraph("spacing", 150) }
                        ToolChip("Spacing 2.0", false) { paragraph("spacing", 200) }
                        ToolChip("Clear format", false) {
                            val et = editText ?: return@ToolChip
                            pushUndo(true)
                            val (s2, e2) = sel()
                            listOf(StyleSpan::class.java, UnderlineSpan::class.java, StrikethroughSpan::class.java, AbsoluteSizeSpan::class.java, ForegroundColorSpan::class.java, BackgroundColorSpan::class.java, TypefaceSpan::class.java).forEach { cls ->
                                et.text.getSpans(s2, e2, cls).forEach { sp -> if ((et.text.getSpanFlags(sp) and Spanned.SPAN_PARAGRAPH) != Spanned.SPAN_PARAGRAPH) et.text.removeSpan(sp) }
                            }
                            dirty = true
                        }
                    }
                    "Insert" -> {
                        ToolChip("Picture", false) { imagePicker.launch("image/*") }
                        ToolChip("Table", false) { tableDialog = true }
                        ToolChip("+ Row", false) { tableRowOp(true, false, false) }
                        ToolChip("− Row", false) { tableRowOp(false, false, true) }
                        ToolChip("+ Column", false) { tableRowOp(false, true, false) }
                        ToolChip("− Column", false) { deleteTableCol() }
                        ToolChip("Cell shade", false, color = Color(0xFFDCE6F1)) { colorPick = "hl" }
                        ToolChip("Hyperlink", false) { linkDialog = true }
                        ToolChip("Page break", false) {
                            val et = editText ?: return@ToolChip
                            pushUndo(true)
                            val at = et.selectionStart.coerceAtLeast(0)
                            et.text.insert(at, "\n\u000C\n")
                            et.text.setSpan(PageBreakSpan(), at + 1, at + 3, Spanned.SPAN_PARAGRAPH)
                            et.setSelection(at + 3)
                            dirty = true
                        }
                        ToolChip("Text box", false) { paragraph("box", 1) }
                        ToolChip("No box", false) { paragraph("box", 0) }
                        ToolChip("Date & time", false) { insertAtCursor(java.text.DateFormat.getDateTimeInstance().format(java.util.Date())) }
                        ToolChip("— Divider", false) { insertAtCursor("\n————————————————\n") }
                    }
                    "Layout" -> {
                        ToolChip("A4", pageW == 11906 || pageH == 11906) { val land = pageW > pageH; pageW = if (land) 16838 else 11906; pageH = if (land) 11906 else 16838; dirty = true }
                        ToolChip("Letter", pageW == 12240 || pageH == 12240) { val land = pageW > pageH; pageW = if (land) 15840 else 12240; pageH = if (land) 12240 else 15840; dirty = true }
                        ToolChip("Portrait", pageH >= pageW) { if (pageW > pageH) { val t = pageW; pageW = pageH; pageH = t }; dirty = true }
                        ToolChip("Landscape", pageW > pageH) { if (pageH > pageW) { val t = pageW; pageW = pageH; pageH = t }; dirty = true }
                        ToolChip("Narrow margins", marginTwips == 720) { marginTwips = 720; dirty = true }
                        ToolChip("Normal margins", marginTwips == 1440) { marginTwips = 1440; dirty = true }
                        ToolChip("Wide margins", marginTwips == 2160) { marginTwips = 2160; dirty = true }
                    }
                    else -> {
                        ToolChip("$words words", false) { vm.say("$words words · ~${maxOf(1, (words + 449) / 450)} page(s) · ${(words + 199) / 200} min read") }
                        ToolChip("Find & replace", false) { findDialog = true }
                        ToolChip("UPPERCASE", false) {
                            val et = editText ?: return@ToolChip
                            val (a, b2) = sel()
                            if (a == b2) vm.say("Select text first") else { pushUndo(true); et.text.replace(a, b2, et.text.substring(a, b2).uppercase()); et.setSelection(a, b2); dirty = true }
                        }
                        ToolChip("lowercase", false) {
                            val et = editText ?: return@ToolChip
                            val (a, b2) = sel()
                            if (a == b2) vm.say("Select text first") else { pushUndo(true); et.text.replace(a, b2, et.text.substring(a, b2).lowercase()); et.setSelection(a, b2); dirty = true }
                        }
                    }
                }
            }
        }

        val c = content
        Box(Modifier.weight(1f).fillMaxWidth().background(if (isDocx || isRtf) Color(0xFFE9ECF1) else cs.background)
            .pinchZoom { factor, _ -> applyZoom(zoom * factor) }
            .observeDoubleTap { applyZoom(toggledZoom(zoom, 1.8f)) }) {
            when {
                error != null -> Column(Modifier.align(Alignment.Center).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(error!!, color = cs.onBackground)
                    TextButton(onClick = { vm.openExternally(ctx, file) }) { Text("Open in another app") }
                }
                c == null -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                else -> Surface(
                    shape = RoundedCornerShape(if (isDocx || isRtf) 6.dp else 0.dp), color = Color.White, shadowElevation = if (isDocx || isRtf) 3.dp else 0.dp,
                    modifier = Modifier.fillMaxSize().padding(if (isDocx || isRtf) 10.dp else 0.dp)
                ) {
                    AndroidView(
                        factory = { cx ->
                            EditText(cx).apply {
                                background = null
                                gravity = Gravity.TOP or Gravity.START
                                setTextColor(android.graphics.Color.rgb(27, 31, 39))
                                setHintTextColor(android.graphics.Color.GRAY)
                                hint = "Start typing…"
                                textSize = 16f
                                val p = ((marginTwips / 1440f * 72f) * density / 2.5f).toInt().coerceIn(12, 72)
                                setPadding(p, p, p, p)
                                inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
                                isSingleLine = false
                                setHorizontallyScrolling(false)
                                isVerticalScrollBarEnabled = true
                                if (!isDocx && !isRtf) typeface = Typeface.MONOSPACE
                                setText(c, android.widget.TextView.BufferType.EDITABLE)
                                words = c.toString().split(Regex("\\s+")).count { it.isNotBlank() }
                                addTextChangedListener(object : TextWatcher {
                                    override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) { if (!restoring) pushUndo() }
                                    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                                    override fun afterTextChanged(s: Editable?) {
                                        if (!restoring) dirty = true
                                        words = s?.toString()?.split(Regex("\\s+"))?.count { it.isNotBlank() } ?: 0
                                    }
                                })
                                editText = this
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
        ZoomBar(zoom, 0.4f, 3f, onZoom = { applyZoom(it) },
            onFitPage = { applyZoom(0.75f) }, onFitWidth = { applyZoom(1f) }, onActualSize = { applyZoom(1f) })
    }

    draftOffer?.let { draft ->
        AlertDialog(
            onDismissRequest = { draftOffer = null },
            title = { Text("Recover autosaved draft?") },
            text = { Text("LinkBin autosaved changes to ${file.name} that were never saved. Restore them?") },
            confirmButton = {
                TextButton(onClick = {
                    draftOffer = null
                    co.launch {
                        val restored = withContext(Dispatchers.IO) {
                            try { if (isDocx) DocSpans.toSpannable(Docx.read(draft), density) else SpannableStringBuilder(draft.readText()) } catch (e: Exception) { null }
                        }
                        val et = editText
                        if (restored != null && et != null) {
                            et.setText(restored, android.widget.TextView.BufferType.EDITABLE)
                            dirty = true
                            vm.say("Draft restored — save to keep it")
                        }
                    }
                }) { Text("Restore") }
            },
            dismissButton = { TextButton(onClick = { draftOffer = null; OfficeDrafts.clear(ctx, "doc", file, if (isDocx) "docx" else "txt") }) { Text("Discard") } }
        )
    }
    if (recentsDialog) {
        AlertDialog(
            onDismissRequest = { recentsDialog = false },
            title = { Text("Recent documents") },
            text = {
                Column {
                    val recents = OfficeRecents.list(vm)
                    if (recents.isEmpty()) Text("Nothing yet.")
                    recents.forEach { (n, _, k) -> Text("• $n  ($k)", Modifier.padding(vertical = 4.dp)) }
                }
            },
            confirmButton = { TextButton(onClick = { recentsDialog = false }) { Text("Close") } }
        )
    }
    if (tableDialog) {
        var rowsT by remember { mutableStateOf("3") }
        var colsT by remember { mutableStateOf("3") }
        AlertDialog(
            onDismissRequest = { tableDialog = false },
            title = { Text("Insert table") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Cells are separated by Tab. Use + Row / + Column in the Insert tab to grow it, and Cell shade to colour a cell.")
                    OutlinedTextField(rowsT, { rowsT = it.filter { c -> c.isDigit() } }, label = { Text("Rows") }, singleLine = true)
                    OutlinedTextField(colsT, { colsT = it.filter { c -> c.isDigit() } }, label = { Text("Columns") }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    insertTable((rowsT.toIntOrNull() ?: 3).coerceIn(1, 50), (colsT.toIntOrNull() ?: 3).coerceIn(1, 12))
                    tableDialog = false
                }) { Text("Insert") }
            },
            dismissButton = { TextButton(onClick = { tableDialog = false }) { Text("Cancel") } }
        )
    }
    if (linkDialog) {
        var url by remember { mutableStateOf("https://") }
        AlertDialog(
            onDismissRequest = { linkDialog = false },
            title = { Text("Hyperlink") },
            text = { OutlinedTextField(url, { url = it }, label = { Text("Web address") }, singleLine = true) },
            confirmButton = {
                TextButton(onClick = {
                    val et = editText
                    if (et != null && url.isNotBlank()) {
                        pushUndo(true)
                        var (a, b2) = sel()
                        if (a == b2) { et.text.insert(a, url); b2 = a + url.length }
                        et.text.setSpan(URLSpan(url), a, b2, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                        et.text.setSpan(ForegroundColorSpan(0xFF0563C1.toInt()), a, b2, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                        et.text.setSpan(UnderlineSpan(), a, b2, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                        dirty = true
                    }
                    linkDialog = false
                }) { Text("Add link") }
            },
            dismissButton = { TextButton(onClick = { linkDialog = false }) { Text("Cancel") } }
        )
    }
    colorPick?.let { which ->
        ColorDialog(if (which == "text") "Text colour" else "Highlight", allowNone = true, onDismiss = { colorPick = null }) { col ->
            colorPick = null
            if (which == "text") replaceSpan(ForegroundColorSpan::class.java, col?.let { v -> { ForegroundColorSpan(v.toInt()) } })
            else replaceSpan(BackgroundColorSpan::class.java, col?.let { v -> { BackgroundColorSpan(v.toInt()) } })
        }
    }
    if (findDialog) {
        var find by remember { mutableStateOf("") }
        var repl by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { findDialog = false },
            title = { Text("Find & replace") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(find, { find = it }, label = { Text("Find") }, singleLine = true)
                    OutlinedTextField(repl, { repl = it }, label = { Text("Replace with") }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val et = editText
                    if (et != null && find.isNotEmpty()) {
                        pushUndo(true)
                        var n = 0
                        var idx = et.text.toString().indexOf(find, 0, true)
                        while (idx >= 0) { et.text.replace(idx, idx + find.length, repl); n++; idx = et.text.toString().indexOf(find, idx + repl.length, true) }
                        vm.say("Replaced $n time(s)")
                    }
                    findDialog = false
                }) { Text("Replace all") }
            },
            dismissButton = {
                TextButton(onClick = {
                    val et = editText
                    if (et != null) {
                        val from = et.selectionEnd.coerceAtLeast(0)
                        var idx = et.text.toString().indexOf(find, from, true)
                        if (idx < 0) idx = et.text.toString().indexOf(find, 0, true)
                        if (idx >= 0) { et.requestFocus(); et.setSelection(idx, idx + find.length) } else vm.say("Not found")
                    }
                    findDialog = false
                }) { Text("Find next") }
            }
        )
    }
    if (confirmExit) {
        AlertDialog(
            onDismissRequest = { confirmExit = false },
            title = { Text("Save changes?") },
            text = { Text("${file.name} has changes that are not saved.") },
            confirmButton = { TextButton(onClick = { confirmExit = false; save { onClose() } }) { Text("Save") } },
            dismissButton = {
                Row {
                    TextButton(onClick = { confirmExit = false; onClose() }) { Text("Discard") }
                    TextButton(onClick = { confirmExit = false }) { Text("Cancel") }
                }
            }
        )
    }
}
