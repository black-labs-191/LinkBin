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
import com.blacklabs.linkbin.office.OfficePdf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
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
    val undo = remember { ArrayList<Snap>() }
    val redo = remember { ArrayList<Snap>() }
    var lastSnap by remember { mutableStateOf(0L) }
    var restoring by remember { mutableStateOf(false) }

    LaunchedEffect(file.id) {
        try {
            content = withContext(Dispatchers.IO) {
                val f = File(file.path)
                when {
                    isDocx && f.length() > 0 -> DocSpans.toSpannable(Docx.read(f), density)
                    isDocx -> SpannableStringBuilder("")
                    isPlain || file.mime.startsWith("text/") -> SpannableStringBuilder(f.readText())
                    else -> throw IllegalStateException("format")
                }
            }
        } catch (e: Exception) {
            error = if (e.message == "format") "LinkBin edits .docx, .txt and .md files. Old .doc / .odt / .rtf files can be opened in another app." else "Could not read this document."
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
                    if (value != 0) t.setSpan(AlignmentSpan.Standard(when (value) { 1 -> Layout.Alignment.ALIGN_CENTER; 2 -> Layout.Alignment.ALIGN_OPPOSITE; else -> Layout.Alignment.ALIGN_NORMAL }), pos, pEnd, Spanned.SPAN_PARAGRAPH)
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

    fun model(): DocModel? = editText?.let { DocSpans.fromSpanned(it.text) }

    fun save(then: (() -> Unit)? = null) {
        val et = editText ?: return
        val snapshot = SpannableStringBuilder(et.text)
        co.launch {
            val ok = withContext(Dispatchers.IO) {
                try {
                    val target = File(file.path)
                    val tmp = File(target.parentFile, target.name + ".tmp")
                    if (isDocx) Docx.write(tmp, DocSpans.fromSpanned(snapshot)) else tmp.writeText(snapshot.toString())
                    if (!tmp.renameTo(target)) { tmp.copyTo(target, true); tmp.delete() }
                    true
                } catch (e: Exception) { false }
            }
            if (ok) { dirty = false; vm.fileChanged(file); vm.say("Saved") } else vm.say("Could not save")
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

    BackHandler { if (dirty) confirmExit = true else onClose() }

    Column(Modifier.fillMaxSize().background(cs.background).statusBarsPadding().navigationBarsPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().background(androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(cs.primaryContainer, cs.surface))).padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { if (dirty) confirmExit = true else onClose() }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
            Column(Modifier.weight(1f)) {
                Text(file.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text((if (dirty) "Edited · not saved · " else "") + "$words words · ${(words + 199) / 200} min read", fontSize = 11.sp, color = cs.onSurfaceVariant)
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
                            withContext(Dispatchers.IO) { OfficePdf.textToPdf(txt, out) }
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
                    DropdownMenuItem(text = { Text("Bigger text on screen") }, onClick = { zoom = (zoom + 0.15f).coerceAtMost(2f); editText?.textSize = 16f * zoom })
                    DropdownMenuItem(text = { Text("Smaller text on screen") }, onClick = { zoom = (zoom - 0.15f).coerceAtLeast(0.7f); editText?.textSize = 16f * zoom })
                    DropdownMenuItem(text = { Text("Open in another app") }, onClick = { menu = false; save { vm.openExternally(ctx, file) } })
                }
            }
        }

        if (isDocx) {
            var focus by remember { mutableStateOf(false) }
            com.blacklabs.linkbin.ui.common.ToolControls("Writing", listOf(if (focus) "Show format" else "Focus", "100%", "125%", "150%"), "${(zoom * 100).toInt()}%") {
                if (it.endsWith("%")) zoom = it.dropLast(1).toFloat() / 100f else focus = !focus
            }
            if (!focus) LazyRow(Modifier.fillMaxWidth().background(cs.surfaceContainer), contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                item { ToolChip("B", false, bold = true) { charStyle({ it is StyleSpan && it.style == Typeface.BOLD && true }, { StyleSpan(Typeface.BOLD) }) } }
                item { ToolChip("I", false, italic = true) { charStyle({ it is StyleSpan && it.style == Typeface.ITALIC }, { StyleSpan(Typeface.ITALIC) }) } }
                item { ToolChip("U", false, underline = true) { charStyle({ it is UnderlineSpan }, { UnderlineSpan() }) } }
                item { ToolChip("S", false, strike = true) { charStyle({ it is StrikethroughSpan }, { StrikethroughSpan() }) } }
                item {
                    Box {
                        ToolChip("Size ▾", false) { sizeMenu = true }
                        DropdownMenu(sizeMenu, { sizeMenu = false }) {
                            listOf(8, 9, 10, 11, 12, 14, 16, 18, 20, 24, 28, 32, 36, 48).forEach { pt ->
                                DropdownMenuItem(text = { Text("$pt pt") }, onClick = { sizeMenu = false; replaceSpan(AbsoluteSizeSpan::class.java) { AbsoluteSizeSpan((pt * 1.33f).toInt(), true) } })
                            }
                            DropdownMenuItem(text = { Text("Default size") }, onClick = { sizeMenu = false; replaceSpan(AbsoluteSizeSpan::class.java, null) })
                        }
                    }
                }
                item {
                    Box {
                        ToolChip("Style ▾", false) { styleMenu = true }
                        DropdownMenu(styleMenu, { styleMenu = false }) {
                            listOf(0 to "Normal text", 9 to "Title", 1 to "Heading 1", 2 to "Heading 2", 3 to "Heading 3").forEach { (v, l) ->
                                DropdownMenuItem(text = { Text(l) }, onClick = { styleMenu = false; paragraph("heading", v) })
                            }
                            listOf("sans-serif" to "Font: Sans", "serif" to "Font: Serif (Times)", "monospace" to "Font: Mono (Courier)").forEach { (fam, l) ->
                                DropdownMenuItem(text = { Text(l) }, onClick = { styleMenu = false; replaceSpan(TypefaceSpan::class.java) { TypefaceSpan(fam) } })
                            }
                        }
                    }
                }
                item { ToolChip("A colour", false, color = Color(0xFFE5484D)) { colorPick = "text" } }
                item { ToolChip("Highlight", false, color = Color(0xFFFFE066)) { colorPick = "hl" } }
                item { ToolChip("⇤", false) { paragraph("align", 0) } }
                item { ToolChip("≡", false) { paragraph("align", 1) } }
                item { ToolChip("⇥", false) { paragraph("align", 2) } }
                item { ToolChip("• List", false) { paragraph("list", 1) } }
                item { ToolChip("1. List", false) { paragraph("list", 2) } }
                item { ToolChip("No list", false) { paragraph("list", 0) } }
                item { ToolChip("Clear format", false) {
                    val et = editText ?: return@ToolChip
                    pushUndo(true)
                    val (s, e) = sel()
                    listOf(StyleSpan::class.java, UnderlineSpan::class.java, StrikethroughSpan::class.java, AbsoluteSizeSpan::class.java, ForegroundColorSpan::class.java, BackgroundColorSpan::class.java, TypefaceSpan::class.java).forEach { cls ->
                        et.text.getSpans(s, e, cls).forEach { sp -> if ((et.text.getSpanFlags(sp) and Spanned.SPAN_PARAGRAPH) != Spanned.SPAN_PARAGRAPH) et.text.removeSpan(sp) }
                    }
                    dirty = true
                } }
            }
        }

        val c = content
        Box(Modifier.weight(1f).fillMaxWidth().background(if (isDocx) Color(0xFFE9ECF1) else cs.background)) {
            when {
                error != null -> Column(Modifier.align(Alignment.Center).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(error!!, color = cs.onBackground)
                    TextButton(onClick = { vm.openExternally(ctx, file) }) { Text("Open in another app") }
                }
                c == null -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                else -> Surface(
                    shape = RoundedCornerShape(if (isDocx) 6.dp else 0.dp), color = Color.White, shadowElevation = if (isDocx) 3.dp else 0.dp,
                    modifier = Modifier.fillMaxSize().padding(if (isDocx) 10.dp else 0.dp)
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
                                val p = (18 * density).toInt()
                                setPadding(p, p, p, p)
                                inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
                                isSingleLine = false
                                setHorizontallyScrolling(false)
                                isVerticalScrollBarEnabled = true
                                if (!isDocx) typeface = Typeface.MONOSPACE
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
