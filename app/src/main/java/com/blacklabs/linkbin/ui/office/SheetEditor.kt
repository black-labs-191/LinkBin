package com.blacklabs.linkbin.ui.office

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberScrollableState
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.blacklabs.linkbin.VaultViewModel
import com.blacklabs.linkbin.data.FileEntity
import com.blacklabs.linkbin.office.CellRef
import com.blacklabs.linkbin.office.CondRule
import com.blacklabs.linkbin.office.CellStyle
import com.blacklabs.linkbin.office.Csv
import com.blacklabs.linkbin.office.Fmt
import com.blacklabs.linkbin.office.Formula
import com.blacklabs.linkbin.office.OfficePdf
import com.blacklabs.linkbin.office.Sheet
import com.blacklabs.linkbin.office.Workbook
import com.blacklabs.linkbin.office.Xlsx
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

val PickColors = listOf(
    0xFF000000, 0xFF434343, 0xFF999999, 0xFFFFFFFF, 0xFFE5484D, 0xFFF76B15, 0xFFF2A60D, 0xFFFFE066,
    0xFF2E9E5B, 0xFF12857A, 0xFF1E6BD6, 0xFF5B6CFF, 0xFF8259DC, 0xFFD6336C, 0xFFFFD6D6, 0xFFFFE8C4,
    0xFFFFF6BF, 0xFFD3F2DC, 0xFFCDEFF0, 0xFFD6E4FF, 0xFFE6DCFF, 0xFFFFDCEB
)

private class SheetSel(val r: Int, val c: Int, val r2: Int, val c2: Int) {
    val top get() = minOf(r, r2); val bottom get() = maxOf(r, r2)
    val left get() = minOf(c, c2); val right get() = maxOf(c, c2)
    fun contains(rr: Int, cc: Int) = rr in top..bottom && cc in left..right
    val single get() = r == r2 && c == c2
}

/** Full spreadsheet editor for .xlsx and .csv: formulas, formatting, sheets, sorting, export. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SheetEditor(vm: VaultViewModel, file: FileEntity, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val co = rememberCoroutineScope()
    val cs = MaterialTheme.colorScheme
    val isCsv = file.name.endsWith(".csv", true) || file.name.endsWith(".tsv", true) || file.name.endsWith(".txt", true)
    var wb by remember { mutableStateOf<Workbook?>(null) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var ver by remember { mutableIntStateOf(0) }
    var sheetIdx by remember { mutableIntStateOf(0) }
    var sel by remember { mutableStateOf(SheetSel(0, 0, 0, 0)) }
    var edit by remember { mutableStateOf(TextFieldValue("")) }
    var dirty by remember { mutableStateOf(false) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var scrollX by remember { mutableFloatStateOf(0f) }
    var scrollY by remember { mutableFloatStateOf(0f) }
    var confirmExit by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var colorPick by remember { mutableStateOf<String?>(null) }
    var fmtMenu by remember { mutableStateOf(false) }
    var fxDialog by remember { mutableStateOf(false) }
    var findDialog by remember { mutableStateOf(false) }
    var renameSheet by remember { mutableStateOf<Int?>(null) }
    var renameFile by remember { mutableStateOf(false) }
    var ribbonTab by remember { mutableStateOf("Home") }
    var ribbonCollapsed by remember { mutableStateOf(false) }
    var gotoCell by remember { mutableStateOf(false) }
    val uiDensity = LocalDensity.current.density
    var chartType by remember { mutableStateOf<String?>(null) }
    var filterDialog by remember { mutableStateOf(false) }
    var condDialog by remember { mutableStateOf(false) }
    var draftOffer by remember { mutableStateOf<File?>(null) }
    var recentsDialog by remember { mutableStateOf(false) }
    var clipboard by remember { mutableStateOf<List<List<Pair<String, CellStyle>>>?>(null) }
    var name by remember { mutableStateOf(file.name) }
    val undo = remember { ArrayList<Pair<Int, Sheet>>() }
    val redo = remember { ArrayList<Pair<Int, Sheet>>() }
    val focus = remember { FocusRequester() }
    val measurer = rememberTextMeasurer(512)

    LaunchedEffect(file.id) {
        OfficeRecents.record(vm, file, "sheet")
        if (!isCsv) draftOffer = OfficeDrafts.recoverable(ctx, "sheet", file, "xlsx")
        try {
            wb = withContext(Dispatchers.IO) {
                val f = File(file.path)
                when {
                    isCsv -> Csv.read(f.readText())
                    file.name.endsWith(".xls", true) || file.name.endsWith(".ods", true) -> throw IllegalStateException("old")
                    f.length() == 0L -> Workbook.blank()
                    else -> Xlsx.read(f)
                }
            }
        } catch (e: Exception) {
            loadError = if (e.message == "old") "This is an old .xls / .ods file. LinkBin edits .xlsx and .csv. You can open it in another app." else "Could not read this spreadsheet."
        }
    }

    val book = wb
    if (book == null) {
        Box(Modifier.fillMaxSize().background(cs.background), contentAlignment = Alignment.Center) {
            if (loadError != null) Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
                Text(loadError!!, color = cs.onBackground)
                TextButton(onClick = { vm.openExternally(ctx, file) }) { Text("Open in another app") }
                TextButton(onClick = onClose) { Text("Close") }
            } else CircularProgressIndicator()
        }
        return
    }
    if (sheetIdx >= book.sheets.size) sheetIdx = 0
    val sheet = book.sheets[sheetIdx]
    val ev = remember(ver, sheetIdx, book) { Formula(book, sheet) }
    var statistics by remember { mutableStateOf("") }
    if (statistics.isNotEmpty()) com.blacklabs.linkbin.ui.common.AlertDialog(
        onDismissRequest = { statistics = "" },
        title = { Text("Selection summary") }, text = { Text(statistics) },
        confirmButton = { TextButton({ statistics = "" }) { Text("Done") } }
    )

    fun snapshot() {
        undo.add(sheetIdx to sheet.copy()); if (undo.size > 40) undo.removeAt(0); redo.clear()
    }
    fun changed() { dirty = true; ver++ }
    fun loadEdit() { val raw = sheet.raw(sel.r, sel.c); edit = TextFieldValue(raw, androidx.compose.ui.text.TextRange(raw.length)) }
    fun select(r: Int, c: Int, extend: Boolean = false) {
        sel = if (extend) SheetSel(sel.r, sel.c, r, c) else SheetSel(r, c, r, c)
        if (!extend) loadEdit()
    }
    fun commit(moveDown: Boolean) {
        if (edit.text != sheet.raw(sel.r, sel.c)) { snapshot(); sheet.set(sel.r, sel.c, edit.text); changed() }
        if (moveDown) select(sel.r + 1, sel.c)
    }
    fun styleSel(f: (CellStyle) -> CellStyle) {
        snapshot()
        for (r in sel.top..sel.bottom) for (c in sel.left..sel.right) sheet.setStyle(r, c, f(sheet.style(r, c)))
        changed()
    }
    fun all(p: (CellStyle) -> Boolean): Boolean {
        for (r in sel.top..sel.bottom) for (c in sel.left..sel.right) if (!p(sheet.style(r, c))) return false
        return true
    }
    fun save(then: (() -> Unit)? = null) {
        co.launch {
            val ok = withContext(Dispatchers.IO) {
                try {
                    val target = File(file.path)
                    val tmp = File(target.parentFile, target.name + ".tmp")
                    if (isCsv) tmp.writeText(Csv.write(book, sheet, if (file.name.endsWith(".tsv", true)) '\t' else ',')) else Xlsx.write(tmp, book)
                    if (!tmp.renameTo(target)) { tmp.copyTo(target, true); tmp.delete() }
                    true
                } catch (e: Exception) { false }
            }
            if (ok) { dirty = false; OfficeDrafts.clear(ctx, "sheet", file, "xlsx"); vm.fileChanged(file); vm.say("Saved") } else vm.say("Could not save")
            then?.invoke()
        }
    }
    fun saveCopy(asCsv: Boolean) {
        co.launch {
            val base = name.substringBeforeLast('.')
            val tmp = File(ctx.cacheDir, base + if (asCsv) ".csv" else ".xlsx")
            withContext(Dispatchers.IO) { if (asCsv) tmp.writeText(Csv.write(book, sheet)) else Xlsx.write(tmp, book) }
            vm.addToLibrary(tmp, tmp.name, if (asCsv) "text/csv" else "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", file.folderId, move = true, message = "Saved ${tmp.name} in LinkBin")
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


    fun copySel() {
        val rows = (sel.top..sel.bottom).map { r -> (sel.left..sel.right).map { c -> sheet.raw(r, c) to sheet.style(r, c) } }
        clipboard = rows
        val tsv = rows.joinToString("\n") { row -> row.joinToString("\t") { it.first } }
        val cm = ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        cm.setPrimaryClip(android.content.ClipData.newPlainText("cells", tsv))
        vm.say("Copied ${rows.size} × ${rows.firstOrNull()?.size ?: 0} cells")
    }
    fun pasteSel() {
        val cm = ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        val sysText = cm.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(ctx)?.toString()
        val internal = clipboard
        val internalTsv = internal?.joinToString("\n") { row -> row.joinToString("\t") { it.first } }
        snapshot()
        if (internal != null && sysText == internalTsv) {
            internal.forEachIndexed { dr, row ->
                row.forEachIndexed { dc, (raw, stl) ->
                    sheet.set(sel.top + dr, sel.left + dc, shiftFormula(raw, dr, dc))
                    sheet.setStyle(sel.top + dr, sel.left + dc, stl)
                }
            }
        } else if (!sysText.isNullOrEmpty()) {
            sysText.trimEnd('\n').split('\n').forEachIndexed { dr, line ->
                line.split('\t').forEachIndexed { dc, v -> sheet.set(sel.top + dr, sel.left + dc, v.trimEnd('\r')) }
            }
        } else {
            vm.say("Nothing to paste")
            return
        }
        changed(); loadEdit()
    }
    /** Fill down/right with pattern: numeric series continue, formulas shift, text repeats. */
    fun fillPattern(down: Boolean) {
        if (sel.single) { vm.say("Long-press another cell to select a range first"); return }
        snapshot()
        if (down) {
            for (c in sel.left..sel.right) {
                val src = (sel.top..sel.bottom).map { sheet.raw(it, c) }
                val nums = src.mapNotNull { it.toDoubleOrNull() }
                val step = if (src.size >= 2 && nums.size == src.size) nums[1] - nums[0] else null
                // source is the top row(s); fill the rest of the selection from the first cell / series
                val base = sheet.raw(sel.top, c)
                val baseNum = base.toDoubleOrNull()
                for (r in sel.top + 1..sel.bottom) {
                    val v = when {
                        step != null && baseNum != null && sel.bottom - sel.top >= 2 && r > sel.top + 1 -> Fmt.general(baseNum + step * (r - sel.top))
                        else -> shiftFormula(base, r - sel.top, 0)
                    }
                    if (!(step != null && r == sel.top + 1)) {
                        sheet.set(r, c, v)
                        sheet.setStyle(r, c, sheet.style(sel.top, c))
                    }
                }
            }
        } else {
            for (r in sel.top..sel.bottom) {
                val base = sheet.raw(r, sel.left)
                val baseNum = base.toDoubleOrNull()
                val second = if (sel.right > sel.left) sheet.raw(r, sel.left + 1).toDoubleOrNull() else null
                val step = if (baseNum != null && second != null && sel.right - sel.left >= 2) second - baseNum else null
                for (c in sel.left + 1..sel.right) {
                    if (step != null && c == sel.left + 1) continue
                    val v = if (step != null && baseNum != null) Fmt.general(baseNum + step * (c - sel.left)) else shiftFormula(base, 0, c - sel.left)
                    sheet.set(r, c, v)
                    sheet.setStyle(r, c, sheet.style(r, sel.left))
                }
            }
        }
        changed(); loadEdit()
    }
    fun mergeSel() {
        val existing = sheet.merges.firstOrNull { it[0] == sel.top && it[1] == sel.left && it[2] == sel.bottom && it[3] == sel.right }
        snapshot()
        if (existing != null) {
            sheet.merges.remove(existing)
            vm.say("Cells unmerged")
        } else if (!sel.single) {
            sheet.merges.removeAll { m -> m[0] <= sel.bottom && m[2] >= sel.top && m[1] <= sel.right && m[3] >= sel.left }
            sheet.merges.add(intArrayOf(sel.top, sel.left, sel.bottom, sel.right))
            vm.say("Cells merged")
        } else vm.say("Select a range to merge")
        changed()
    }

    LaunchedEffect(Unit) {
        while (true) {
            delay(8000)
            if (dirty && !isCsv) {
                withContext(Dispatchers.IO) {
                    try { Xlsx.write(OfficeDrafts.draftFile(ctx, "sheet", file, "xlsx"), book) } catch (_: Exception) { }
                }
            }
        }
    }

    fun exportPdfSheet() {
        co.launch {
            val out = File(ctx.cacheDir, name.substringBeforeLast('.') + ".pdf")
            withContext(Dispatchers.IO) { OfficePdf.sheetToPdf(book, sheet, out) }
            vm.addToLibrary(out, out.name, "application/pdf", file.folderId, move = true, message = "PDF saved in LinkBin")
        }
    }
    fun printSheet() {
        co.launch {
            val out = File(ctx.cacheDir, name.substringBeforeLast('.') + ".pdf")
            withContext(Dispatchers.IO) { OfficePdf.sheetToPdf(book, sheet, out) }
            printPdfFile(ctx, out, name)
        }
    }
    fun saveToPhone() {
        co.launch {
            if (dirty) withContext(Dispatchers.IO) { if (isCsv) File(file.path).writeText(Csv.write(book, sheet)) else Xlsx.write(File(file.path), book) }
            dirty = false
            exportTarget.value = File(file.path); saver.launch(name)
        }
    }
    fun selectionSummary() {
        if ((sel.bottom - sel.top + 1L) * (sel.right - sel.left + 1L) > 10000L) {
            vm.say("Select up to 10,000 cells")
        } else {
            val nums = ArrayList<Double>()
            for (r in sel.top..sel.bottom) for (c in sel.left..sel.right)
                (ev.value(r, c) as? Number)?.let { nums.add(it.toDouble()) }
            statistics = if (nums.isEmpty()) "No numeric values in the selection."
                else listOf("Numbers   ${nums.size}", "Sum   ${nums.sum()}", "Average   ${nums.average()}",
                    "Minimum   ${nums.minOrNull()}", "Maximum   ${nums.maxOrNull()}").joinToString("\n")
        }
    }
    /** Inserts =FN(range) over the numbers above (or to the left of) the cursor. */
    fun insertAggregate(fn: String) {
        var r0 = sel.r - 1
        while (r0 >= 0 && ev.value(r0, sel.c) is Double) r0--
        val f = if (r0 < sel.r - 1) "=$fn(${CellRef.name(r0 + 1, sel.c)}:${CellRef.name(sel.r - 1, sel.c)})" else {
            var c0 = sel.c - 1
            while (c0 >= 0 && ev.value(sel.r, c0) is Double) c0--
            if (c0 < sel.c - 1) "=$fn(${CellRef.name(sel.r, c0 + 1)}:${CellRef.name(sel.r, sel.c - 1)})" else "=$fn()"
        }
        edit = TextFieldValue(f, androidx.compose.ui.text.TextRange(f.length)); commit(false)
    }
    fun sortSel(ascending: Boolean) {
        snapshot()
        val r0 = if (sel.single) maxOf(sheet.freezeRows, 0) else sel.top
        val r1 = if (sel.single) sheet.usedRows() - 1 else sel.bottom
        if (r1 > r0) sheet.sortRows(r0, r1, sel.c, ascending, book); changed(); loadEdit()
    }
    fun clearSel() { snapshot(); for (r in sel.top..sel.bottom) for (c in sel.left..sel.right) sheet.set(r, c, ""); changed(); loadEdit() }
    fun cutSel() { copySel(); clearSel() }
    fun fitColumnsZoom(): Float {
        val columns = sheet.usedCols().coerceIn(1, 100)
        val width = (0 until columns).sumOf { (sheet.colWidths[it] ?: 96f).toDouble() }
        return ((ctx.resources.configuration.screenWidthDp / (46.0 + width)).toFloat()).coerceIn(.4f, 2f)
    }

    com.blacklabs.linkbin.InnerBackHandler { if (ribbonTab != "Home") ribbonTab = "Home" else if (dirty) confirmExit = true else onClose() }
    LaunchedEffect(Unit) { loadEdit() }

    val accent = OfficePalette.Excel
    val st = sheet.style(sel.r, sel.c)
    // selection totals for the status bar, like a desktop spreadsheet
    val selNums = remember(ver, sel, sheetIdx) {
        if ((sel.bottom - sel.top + 1L) * (sel.right - sel.left + 1L) > 10000L) emptyList()
        else buildList {
            for (r in sel.top..sel.bottom) for (c in sel.left..sel.right)
                (ev.value(r, c) as? Number)?.let { add(it.toDouble()) }
        }
    }

    Column(Modifier.fillMaxSize().background(Color.White).statusBarsPadding().navigationBarsPadding().imePadding()) {
        OfficeTitleBar(
            accent, Icons.Rounded.TableChart, name,
            (if (dirty) "Unsaved changes" else "Saved") + " · ${sheet.name} · " +
                "${sel.bottom - sel.top + 1} rows × ${sel.right - sel.left + 1} columns",
            onBack = { if (dirty) confirmExit = true else onClose() },
            onTitleClick = { renameFile = true }
        ) {
            IconButton(onClick = {
                val u = undo.removeLastOrNull()
                if (u != null) { redo.add(sheetIdx to sheet.copy()); book.sheets[u.first] = u.second; sheetIdx = u.first; changed(); loadEdit() }
            }, enabled = undo.isNotEmpty()) { Icon(Icons.AutoMirrored.Rounded.Undo, "Undo", tint = Color.White) }
            IconButton(onClick = {
                val u = redo.removeLastOrNull()
                if (u != null) { undo.add(sheetIdx to sheet.copy()); book.sheets[u.first] = u.second; sheetIdx = u.first; changed(); loadEdit() }
            }, enabled = redo.isNotEmpty()) { Icon(Icons.AutoMirrored.Rounded.Redo, "Redo", tint = Color.White) }
            IconButton(onClick = { commit(false); save() }) { Icon(Icons.Rounded.Save, "Save", tint = if (dirty) Color(0xFFFFE066) else Color.White) }
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, "More", tint = Color.White) }
                DropdownMenu(menu, { menu = false }) {
                    DropdownMenuItem(text = { Text("Save a copy as Excel (.xlsx)") }, onClick = { menu = false; saveCopy(false) })
                    DropdownMenuItem(text = { Text("Save a copy as CSV") }, onClick = { menu = false; saveCopy(true) })
                    DropdownMenuItem(text = { Text("Export as PDF") }, onClick = { menu = false; exportPdfSheet() })
                    DropdownMenuItem(text = { Text("Save to phone…") }, onClick = { menu = false; saveToPhone() })
                    DropdownMenuItem(text = { Text("Share") }, onClick = { menu = false; save { vm.shareFile(ctx, file) } })
                    DropdownMenuItem(text = { Text("Print") }, onClick = { menu = false; printSheet() })
                    DropdownMenuItem(text = { Text("Recent documents") }, onClick = { menu = false; recentsDialog = true })
                    DropdownMenuItem(text = { Text("Selection summary") }, onClick = { menu = false; selectionSummary() })
                    DropdownMenuItem(text = { Text("Find & replace") }, onClick = { menu = false; findDialog = true })
                    DropdownMenuItem(text = { Text(if (sheet.freezeRows > 0) "Unfreeze top row" else "Freeze top row") }, onClick = {
                        menu = false; sheet.freezeRows = if (sheet.freezeRows > 0) 0 else 1; changed()
                    })
                    DropdownMenuItem(text = { Text(if (sheet.freezeCols > 0) "Unfreeze first column" else "Freeze first column") }, onClick = {
                        menu = false; sheet.freezeCols = if (sheet.freezeCols > 0) 0 else 1; changed()
                    })
                    DropdownMenuItem(text = { Text("Open in another app") }, onClick = { menu = false; save { vm.openExternally(ctx, file) } })
                }
            }
        }

        Ribbon(listOf("File", "Home", "Insert", "Formulas", "Data", "View"), ribbonTab, { ribbonTab = it }, accent, ribbonCollapsed, { ribbonCollapsed = it }) {
            when (ribbonTab) {
                "File" -> {
                    RibbonGroup("Workbook") {
                        RibbonButton("Save", accent, icon = Icons.Rounded.Save) { commit(false); save() }
                        RibbonStack {
                            RibbonSmallButton("Save to phone", accent, icon = Icons.Rounded.FolderOpen) { saveToPhone() }
                            RibbonSmallButton("Share", accent, icon = Icons.Rounded.Share) { save { vm.shareFile(ctx, file) } }
                            RibbonSmallButton("Print", accent, glyph = "⎙") { printSheet() }
                        }
                    }
                    RibbonGroup("Export") {
                        RibbonButton("Export PDF", accent, icon = Icons.Rounded.PictureAsPdf) { exportPdfSheet() }
                        RibbonStack {
                            RibbonSmallButton("Copy as .xlsx", accent, glyph = "X") { saveCopy(false) }
                            RibbonSmallButton("Copy as CSV", accent, glyph = "Csv") { saveCopy(true) }
                            RibbonSmallButton("Recent", accent, icon = Icons.Rounded.History) { recentsDialog = true }
                        }
                    }
                    RibbonGroup("Open") {
                        RibbonButton("Other app", accent, icon = Icons.Rounded.FolderOpen) { save { vm.openExternally(ctx, file) } }
                    }
                }
                "Home" -> {
                    RibbonGroup("Clipboard") {
                        RibbonButton("Paste", accent, icon = Icons.Rounded.ContentPaste) { pasteSel() }
                        RibbonStack {
                            RibbonSmallButton("Cut", accent, icon = Icons.Rounded.ContentCut) { cutSel() }
                            RibbonSmallButton("Copy", accent, icon = Icons.Rounded.ContentCopy) { copySel() }
                        }
                    }
                    RibbonGroup("Font") {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(1.dp)) {
                                RibbonSmallButton("", accent, glyph = "B", bold = true, active = st.bold) { val on = !all { it.bold }; styleSel { it.copy(bold = on) } }
                                RibbonSmallButton("", accent, glyph = "I", italic = true, active = st.italic) { val on = !all { it.italic }; styleSel { it.copy(italic = on) } }
                                RibbonSmallButton("", accent, glyph = "U", underline = true, active = st.underline) { val on = !all { it.underline }; styleSel { it.copy(underline = on) } }
                                RibbonSmallButton("", accent, glyph = "S", strike = true, active = st.strike) { val on = !all { it.strike }; styleSel { it.copy(strike = on) } }
                                RibbonSmallButton("A+", accent, glyph = "A↑") { styleSel { it.copy(size = (it.size + 1f).coerceAtMost(36f)) } }
                                RibbonSmallButton("A−", accent, glyph = "A↓") { styleSel { it.copy(size = (it.size - 1f).coerceAtLeast(7f)) } }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(1.dp)) {
                                RibbonSmallButton("Text colour", accent, glyph = "A", glyphColor = st.color?.let { Color(it) } ?: Color(0xFFE5484D)) { colorPick = "text" }
                                RibbonSmallButton("Fill", accent, glyph = "▣", glyphColor = st.fill?.let { Color(it) } ?: Color(0xFFFFE066)) { colorPick = "fill" }
                                RibbonSmallButton("Border", accent, glyph = "▦", active = st.border) { val on = !all { it.border }; styleSel { it.copy(border = on) } }
                            }
                        }
                    }
                    RibbonGroup("Alignment") {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(1.dp)) {
                                RibbonSmallButton("", accent, glyph = "⇤", active = st.align == 1) { styleSel { it.copy(align = 1) } }
                                RibbonSmallButton("", accent, glyph = "≡", active = st.align == 2) { styleSel { it.copy(align = 2) } }
                                RibbonSmallButton("", accent, glyph = "⇥", active = st.align == 3) { styleSel { it.copy(align = 3) } }
                                RibbonSmallButton("Wrap", accent, glyph = "↵", active = st.wrap) { val on = !all { it.wrap }; styleSel { it.copy(wrap = on) } }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(1.dp)) {
                                RibbonSmallButton("Merge cells", accent, glyph = "▭") { mergeSel() }
                            }
                        }
                    }
                    RibbonGroup("Number") {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(1.dp)) {
                                Box {
                                    RibbonSmallButton("Format ▾", accent, glyph = "123") { fmtMenu = true }
                                    DropdownMenu(fmtMenu, { fmtMenu = false }) {
                                        listOf("general" to "General", "0" to "Number 0", "0.00" to "Number 0.00", "#,##0.00" to "Thousands 1,234.00", "0%" to "Percent 12%",
                                            "0.00%" to "Percent 12.34%", "currency" to "Rupees Rs", "usd" to "Dollars $", "date" to "Date", "datetime" to "Date & time", "text" to "Text").forEach { (k, l) ->
                                            DropdownMenuItem(text = { Text(l) }, onClick = { fmtMenu = false; styleSel { s -> s.copy(format = k) } })
                                        }
                                    }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(1.dp)) {
                                RibbonSmallButton("%", accent, glyph = "%", active = st.format == "0%") { styleSel { it.copy(format = "0%") } }
                                RibbonSmallButton("Rs", accent, glyph = "Rs", active = st.format == "currency") { styleSel { it.copy(format = "currency") } }
                                RibbonSmallButton(".00", accent, glyph = ".0", active = st.format == "0.00") { styleSel { it.copy(format = "0.00") } }
                                RibbonSmallButton("General", accent, glyph = "G", active = st.format == "general") { styleSel { it.copy(format = "general") } }
                            }
                        }
                    }
                    RibbonGroup("Cells") {
                        RibbonStack {
                            RibbonSmallButton("Clear", accent, glyph = "⌫") { clearSel() }
                            RibbonSmallButton("Clear format", accent, glyph = "A⌫") { styleSel { CellStyle.DEFAULT } }
                        }
                    }
                    RibbonGroup("Editing") {
                        RibbonButton("Find", accent, icon = Icons.Rounded.Search) { findDialog = true }
                        RibbonStack {
                            RibbonSmallButton("Summary", accent, glyph = "Σ") { selectionSummary() }
                            RibbonSmallButton("Fill ↓", accent, glyph = "↓") { fillPattern(true) }
                            RibbonSmallButton("Fill →", accent, glyph = "→") { fillPattern(false) }
                        }
                    }
                }
                "Insert" -> {
                    RibbonGroup("Rows & Columns") {
                        RibbonStack {
                            RibbonSmallButton("+ Row", accent, glyph = "↧") { snapshot(); sheet.insertRow(sel.top); changed(); loadEdit() }
                            RibbonSmallButton("− Row", accent, glyph = "↥") { snapshot(); for (k in sel.bottom downTo sel.top) sheet.deleteRow(k); changed(); loadEdit() }
                        }
                        RibbonStack {
                            RibbonSmallButton("+ Column", accent, glyph = "↦") { snapshot(); sheet.insertCol(sel.left); changed(); loadEdit() }
                            RibbonSmallButton("− Column", accent, glyph = "↤") { snapshot(); for (k in sel.right downTo sel.left) sheet.deleteCol(k); changed(); loadEdit() }
                        }
                    }
                    RibbonGroup("Charts") {
                        RibbonButton("Bar chart", accent, icon = Icons.Rounded.TableChart) { chartType = "bar" }
                        RibbonButton("Line chart", accent, icon = Icons.Rounded.Timeline) { chartType = "line" }
                        RibbonButton("Pie chart", accent, glyph = "◔") { chartType = "pie" }
                    }
                    RibbonGroup("Function") {
                        RibbonButton("Function", accent, glyph = "fx") { fxDialog = true }
                        RibbonButton("AutoSum", accent, glyph = "Σ") { insertAggregate("SUM") }
                    }
                }
                "Formulas" -> {
                    RibbonGroup("Function Library") {
                        RibbonButton("Insert function", accent, glyph = "fx") { fxDialog = true }
                        RibbonStack {
                            RibbonSmallButton("Sum", accent, glyph = "Σ") { insertAggregate("SUM") }
                            RibbonSmallButton("Average", accent, glyph = "x̄") { insertAggregate("AVERAGE") }
                            RibbonSmallButton("Count", accent, glyph = "#") { insertAggregate("COUNT") }
                        }
                        RibbonStack {
                            RibbonSmallButton("Max", accent, glyph = "↑") { insertAggregate("MAX") }
                            RibbonSmallButton("Min", accent, glyph = "↓") { insertAggregate("MIN") }
                        }
                    }
                    RibbonGroup("Calculation") {
                        RibbonButton("Summary", accent, glyph = "Σ=") { selectionSummary() }
                    }
                }
                "Data" -> {
                    RibbonGroup("Sort & Filter") {
                        RibbonButton("Sort A→Z", accent, icon = Icons.AutoMirrored.Rounded.Sort) { sortSel(true) }
                        RibbonStack {
                            RibbonSmallButton("Sort Z→A", accent, glyph = "Z↓") { sortSel(false) }
                            RibbonSmallButton("Filter", accent, icon = Icons.Rounded.Tune) { filterDialog = true }
                            RibbonSmallButton("Show all rows", accent, glyph = "☰") { sheet.hiddenRows.clear(); changed() }
                        }
                    }
                    RibbonGroup("Data Tools") {
                        RibbonStack {
                            RibbonSmallButton("Fill ↓", accent, glyph = "↓") { fillPattern(true) }
                            RibbonSmallButton("Fill →", accent, glyph = "→") { fillPattern(false) }
                            RibbonSmallButton("Find & replace", accent, icon = Icons.Rounded.Search) { findDialog = true }
                        }
                        RibbonStack {
                            RibbonSmallButton("Conditional", accent, glyph = "▦") { condDialog = true }
                            RibbonSmallButton("Clear conditional", accent, glyph = "∅") { snapshot(); sheet.condRules.clear(); changed() }
                        }
                    }
                }
                else -> { // View
                    RibbonGroup("Zoom") {
                        RibbonButton("Fit page", accent, icon = Icons.Rounded.Description) { zoom = fitColumnsZoom(); scrollX = 0f; scrollY = 0f }
                        RibbonStack {
                            RibbonSmallButton("Fit width", accent, glyph = "↔") { zoom = fitColumnsZoom(); scrollX = 0f }
                            RibbonSmallButton("100%", accent, glyph = "%") { zoom = 1f }
                        }
                        RibbonStack {
                            RibbonSmallButton("Zoom in", accent, icon = Icons.Rounded.ZoomIn) { zoom = (zoom * 1.25f).coerceAtMost(3f) }
                            RibbonSmallButton("Zoom out", accent, icon = Icons.Rounded.ZoomOut) { zoom = (zoom / 1.25f).coerceAtLeast(0.4f) }
                        }
                    }
                    RibbonGroup("Show") {
                        RibbonStack {
                            RibbonSmallButton(if (sheet.freezeRows > 0) "Unfreeze row" else "Freeze top row", accent, glyph = "▤", active = sheet.freezeRows > 0) { sheet.freezeRows = if (sheet.freezeRows > 0) 0 else 1; changed() }
                            RibbonSmallButton(if (sheet.freezeCols > 0) "Unfreeze column" else "Freeze first column", accent, glyph = "▥", active = sheet.freezeCols > 0) { sheet.freezeCols = if (sheet.freezeCols > 0) 0 else 1; changed() }
                            RibbonSmallButton("Top left", accent, glyph = "⌖") { scrollX = 0f; scrollY = 0f }
                        }
                        RibbonStack {
                            RibbonSmallButton("Width −", accent, glyph = "↔−") { val w = sheet.colWidths[sel.c] ?: 96f; sheet.colWidths[sel.c] = (w - 16f).coerceAtLeast(36f); changed() }
                            RibbonSmallButton("Width +", accent, glyph = "↔+") { val w = sheet.colWidths[sel.c] ?: 96f; sheet.colWidths[sel.c] = (w + 16f).coerceAtMost(480f); changed() }
                            RibbonSmallButton("Hide ribbon", accent, glyph = "⌃") { ribbonCollapsed = true }
                        }
                        RibbonStack {
                            RibbonSmallButton("Height +", accent, glyph = "↕+") { val h = sheet.rowHeights[sel.r] ?: 30f; sheet.rowHeights[sel.r] = (h + 8f).coerceAtMost(200f); changed() }
                            RibbonSmallButton("Height −", accent, glyph = "↕−") { val h = sheet.rowHeights[sel.r] ?: 30f; sheet.rowHeights[sel.r] = (h - 8f).coerceAtLeast(14f); changed() }
                            RibbonSmallButton("Hide row", accent, glyph = "∅") { sheet.hiddenRows.add(sel.r); changed() }
                        }
                    }
                }
            }
        }

        // Name Box + formula bar, desktop style
        Row(
            Modifier.fillMaxWidth().background(OfficePalette.Chrome)
                .padding(horizontal = 6.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier.width(82.dp).height(34.dp).background(Color.White)
                    .border(1.dp, OfficePalette.ChromeBorder)
                    .clickable { gotoCell = true }
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (sel.single) CellRef.name(sel.r, sel.c)
                        else CellRef.name(sel.top, sel.left) + ":" + CellRef.name(sel.bottom, sel.right),
                        fontSize = 13.sp, fontWeight = FontWeight.Medium, color = OfficePalette.Ink,
                        maxLines = 1, modifier = Modifier.weight(1f)
                    )
                    Text("▾", fontSize = 11.sp, color = OfficePalette.Muted)
                }
            }
            Text("  fx  ", fontStyle = FontStyle.Italic, color = OfficePalette.Muted, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Box(
                Modifier.weight(1f).heightIn(min = 34.dp).background(Color.White)
                    .border(1.dp, OfficePalette.ChromeBorder)
                    .padding(horizontal = 10.dp, vertical = 7.dp)
            ) {
                BasicTextField(
                    edit, { edit = it }, singleLine = true,
                    textStyle = TextStyle(color = OfficePalette.Ink, fontSize = 15.sp), cursorBrush = SolidColor(accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    keyboardActions = KeyboardActions(onNext = { commit(true) }, onDone = { commit(true) }),
                    modifier = Modifier.fillMaxWidth().focusRequester(focus)
                )
            }
            IconButton(onClick = { loadEdit() }, modifier = Modifier.size(36.dp)) { Icon(Icons.Rounded.Close, "Cancel", tint = OfficePalette.Muted) }
            IconButton(onClick = { commit(true) }, modifier = Modifier.size(36.dp)) { Icon(Icons.Rounded.Check, "Enter", tint = accent) }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(OfficePalette.ChromeBorder))

        // grid
        val density = LocalDensity.current
        val dark = false
        val gridBg = Color.White
        val gridLine = Color(0xFFD6D9DE)
        val headBg = Color(0xFFF2F3F5)
        val textCol = OfficePalette.Ink
        val accent = OfficePalette.Excel
        val rowH = with(density) { 30.dp.toPx() } * zoom
        val headW = with(density) { 46.dp.toPx() } * zoom
        val headH = with(density) { 26.dp.toPx() } * zoom
        val dpPx = density.density
        val colStarts = remember(ver, zoom, sheetIdx) {
            val a = FloatArray(sheet.cols + 1)
            for (c in 0 until sheet.cols) a[c + 1] = a[c] + (sheet.colWidths[c] ?: 96f) * dpPx * zoom
            a
        }
        val rowStarts = remember(ver, zoom, sheetIdx) {
            val a = FloatArray(sheet.rows + 1)
            for (r in 0 until sheet.rows) a[r + 1] = a[r] + if (r in sheet.hiddenRows) 0f else (sheet.rowHeights[r] ?: 30f) * dpPx * zoom
            a
        }
        var viewW by remember { mutableFloatStateOf(1f) }
        var viewH by remember { mutableFloatStateOf(1f) }
        val maxX = (colStarts.last() + headW - viewW + 40f).coerceAtLeast(0f)
        val maxY = (rowStarts.last() + headH - viewH + 40f).coerceAtLeast(0f)
        val vScroll = rememberScrollableState { d -> val t = (scrollY - d).coerceIn(0f, maxY); val used = scrollY - t; scrollY = t; if (scrollY > maxY - rowH * 10) { sheet.rows += 50 }; used }
        val hScroll = rememberScrollableState { d -> val t = (scrollX - d).coerceIn(0f, maxX); val used = scrollX - t; scrollX = t; if (scrollX > maxX - 300f) { sheet.cols += 5 }; used }

        val latestCols = androidx.compose.runtime.rememberUpdatedState(colStarts)
        fun colAt(x: Float): Int {
            val colStarts = latestCols.value
            val fw = colStarts[minOf(sheet.freezeCols, sheet.cols)]
            val gx = if (x - headW < fw) x - headW else x - headW + scrollX
            var lo = 0; var hi = sheet.cols - 1
            while (lo < hi) { val m = (lo + hi + 1) / 2; if (colStarts[m] <= gx) lo = m else hi = m - 1 }
            return lo
        }
        val latestRows = androidx.compose.runtime.rememberUpdatedState(rowStarts)
        fun rowAt(y: Float): Int {
            val rs = latestRows.value
            val fh = rs[minOf(sheet.freezeRows, sheet.rows)]
            val gy = if (y - headH < fh) y - headH else y - headH + scrollY
            var lo = 0; var hi = sheet.rows - 1
            while (lo < hi) { val m = (lo + hi + 1) / 2; if (rs[m] <= gy) lo = m else hi = m - 1 }
            return lo.coerceAtLeast(0)
        }
        fun setZoomAnchored(newZoom: Float, centroid: Offset? = null) {
            val z = newZoom.coerceIn(0.4f, 3f)
            if (centroid != null && zoom > 0f) {
                val ratio = z / zoom
                scrollX = ((scrollX + centroid.x - headW) * ratio - (centroid.x - headW)).coerceAtLeast(0f)
                scrollY = ((scrollY + centroid.y - headH) * ratio - (centroid.y - headH)).coerceAtLeast(0f)
            }
            zoom = z
        }

        Box(
            Modifier.weight(1f).fillMaxWidth()
                .pinchZoom { factor, centroid -> setZoomAnchored(zoom * factor, centroid) }
                .observeDoubleTap { p -> if (p.x < headW || p.y < headH) setZoomAnchored(toggledZoom(zoom, 1.8f), p) }
                .pointerInput(sel, zoom, scrollX, scrollY) {
                    // fill handle: drag the small square at the selection's bottom-right corner
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val cornerX = headW + colStarts[sel.right + 1] - scrollX
                        val cornerY = headH + rowStarts[sel.bottom + 1] - scrollY
                        if (kotlin.math.abs(down.position.x - cornerX) < 44f && kotlin.math.abs(down.position.y - cornerY) < 44f && down.position.x > headW && down.position.y > headH) {
                            var last = down.position
                            var dragged = false
                            do {
                                val ev = awaitPointerEvent()
                                val change = ev.changes.firstOrNull { it.id == down.id }
                                if (change != null && change.pressed) {
                                    last = change.position
                                    if (kotlin.math.abs(last.x - down.position.x) > 24f || kotlin.math.abs(last.y - down.position.y) > 24f) dragged = true
                                    if (dragged) change.consume()
                                }
                            } while (ev.changes.any { it.pressed })
                            if (dragged) {
                                val tr = rowAt(last.y); val tc = colAt(last.x)
                                val downFill = tr - sel.bottom >= tc - sel.right
                                sel = if (downFill) SheetSel(sel.top, sel.left, maxOf(tr, sel.bottom), sel.right)
                                      else SheetSel(sel.top, sel.left, sel.bottom, maxOf(tc, sel.right))
                                fillPattern(downFill)
                            }
                        }
                    }
                }
                .scrollable(vScroll, Orientation.Vertical)
                .scrollable(hScroll, Orientation.Horizontal)
                .pointerInput(sheet, zoom) {
                    detectTapGestures(
                        onTap = { p ->
                            if (edit.text != sheet.raw(sel.r, sel.c)) commit(false)
                            when {
                                p.x < headW && p.y < headH -> { sel = SheetSel(0, 0, sheet.usedRows().coerceAtLeast(1) - 1, sheet.usedCols().coerceAtLeast(1) - 1) }
                                p.y < headH -> { val c = colAt(p.x); sel = SheetSel(0, c, maxOf(sheet.usedRows() - 1, 0), c); loadEdit() }
                                p.x < headW -> { val r = rowAt(p.y); sel = SheetSel(r, 0, r, maxOf(sheet.usedCols() - 1, 0)); loadEdit() }
                                else -> select(rowAt(p.y), colAt(p.x))
                            }
                        },
                        onDoubleTap = { p -> if (p.x > headW && p.y > headH) { select(rowAt(p.y), colAt(p.x)); try { focus.requestFocus() } catch (_: Exception) { } } },
                        onLongPress = { p -> if (p.x > headW && p.y > headH) select(rowAt(p.y), colAt(p.x), extend = true) }
                    )
                }
        ) {
            Canvas(Modifier.fillMaxSize()) {
                viewW = size.width; viewH = size.height
                @Suppress("UNUSED_EXPRESSION") ver
                drawRect(gridBg)
                drawGrid(sheet, ev, measurer, colStarts, rowStarts, headW, headH, scrollX, scrollY, sel.let { listOf(it.top, it.left, it.bottom, it.right, it.r, it.c) },
                    textCol, gridLine, headBg, accent, zoom, dark)
            }
        }

        // sheet tabs, desktop style: active sheet is a white tab with a green rule
        Row(
            Modifier.fillMaxWidth().background(OfficePalette.Chrome).padding(start = 4.dp, end = 4.dp, top = 3.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            LazyRow(
                Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                items(book.sheets.size) { i ->
                    var tabMenu by remember { mutableStateOf(false) }
                    Box {
                        Column(
                            Modifier.width(IntrinsicSize.Max).combinedClickable(
                                onClick = { commit(false); sheetIdx = i; scrollX = 0f; scrollY = 0f; select(0, 0) },
                                onLongClick = { tabMenu = true }
                            )
                        ) {
                            Box(Modifier.fillMaxWidth().height(3.dp).background(if (i == sheetIdx) accent else Color.Transparent))
                            Box(
                                Modifier.background(if (i == sheetIdx) Color.White else Color.Transparent)
                                    .border(1.dp, if (i == sheetIdx) OfficePalette.ChromeBorder else Color.Transparent)
                                    .padding(horizontal = 16.dp, vertical = 7.dp)
                            ) {
                                Text(
                                    book.sheets[i].name, fontSize = 13.sp,
                                    fontWeight = if (i == sheetIdx) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (i == sheetIdx) accent else OfficePalette.Muted
                                )
                            }
                        }
                        DropdownMenu(tabMenu, { tabMenu = false }) {
                            DropdownMenuItem(text = { Text("Rename") }, onClick = { tabMenu = false; renameSheet = i })
                            DropdownMenuItem(text = { Text("Move left") }, onClick = {
                                tabMenu = false
                                if (i > 0) { val t = book.sheets.removeAt(i); book.sheets.add(i - 1, t); sheetIdx = i - 1; changed() }
                            })
                            DropdownMenuItem(text = { Text("Move right") }, onClick = {
                                tabMenu = false
                                if (i < book.sheets.size - 1) { val t = book.sheets.removeAt(i); book.sheets.add(i + 1, t); sheetIdx = i + 1; changed() }
                            })
                            DropdownMenuItem(text = { Text("Duplicate") }, onClick = {
                                tabMenu = false; val cp = book.sheets[i].copy(); cp.name = book.sheets[i].name + " (2)"; book.sheets.add(i + 1, cp); changed()
                            })
                            if (book.sheets.size > 1) DropdownMenuItem(text = { Text("Delete") }, onClick = {
                                tabMenu = false; book.sheets.removeAt(i); sheetIdx = 0; changed(); select(0, 0)
                            })
                        }
                    }
                }
            }
            IconButton(onClick = {
                if (isCsv) vm.say("CSV files hold one sheet. Save a copy as Excel to add sheets.") else {
                    book.sheets.add(Sheet("Sheet${book.sheets.size + 1}")); sheetIdx = book.sheets.size - 1; changed(); select(0, 0)
                }
            }, modifier = Modifier.size(36.dp)) { Icon(Icons.Rounded.Add, "Add sheet", tint = accent) }
        }

        OfficeStatusBar(
            accent, zoom, 0.4f, 3f, onZoom = { setZoomAnchored(it) },
            onFitPage = {
                val cols = sheet.usedCols().coerceIn(1, 100)
                val rows = sheet.usedRows().coerceIn(1, 500)
                val wDp = (0 until cols).sumOf { (sheet.colWidths[it] ?: 96f).toDouble() } + 46.0
                val hDp = rows * 30.0 + 26.0
                val vwDp = viewW / dpPx; val vhDp = viewH / dpPx
                setZoomAnchored(minOf((vwDp / wDp).toFloat(), (vhDp / hDp).toFloat()).coerceIn(0.2f, 2f))
                scrollX = 0f; scrollY = 0f
            },
            onFitWidth = { setZoomAnchored(fitColumnsZoom()); scrollX = 0f },
            onActualSize = { setZoomAnchored(1f) }
        ) {
            if (selNums.size > 1) {
                StatusText("Avg ${Fmt.general(selNums.average())} · Count ${selNums.size} · Sum ${Fmt.general(selNums.sum())}")
            } else {
                StatusText("Ready")
                if (!sel.single) StatusText("${sel.bottom - sel.top + 1}R × ${sel.right - sel.left + 1}C")
            }
        }
    }

    if (gotoCell) {
        var ref by remember { mutableStateOf(CellRef.name(sel.r, sel.c)) }
        AlertDialog(
            onDismissRequest = { gotoCell = false },
            title = { Text("Go to cell") },
            text = { OutlinedTextField(ref, { ref = it }, label = { Text("Cell, e.g. B12") }, singleLine = true) },
            confirmButton = {
                TextButton(onClick = {
                    val target = CellRef.parse(ref)
                    if (target != null) {
                        val (r, c) = target
                        if (r >= sheet.rows) sheet.rows = r + 50
                        if (c >= sheet.cols) sheet.cols = c + 5
                        commit(false)
                        select(r, c)
                        scrollX = ((0 until c).sumOf { (sheet.colWidths[it] ?: 96f).toDouble() } * uiDensity * zoom).toFloat()
                        scrollY = (r * 30f * uiDensity * zoom)
                    } else vm.say("Type a cell like B12")
                    gotoCell = false
                }) { Text("Go") }
            },
            dismissButton = { TextButton(onClick = { gotoCell = false }) { Text("Cancel") } }
        )
    }
    if (confirmExit) {
        AlertDialog(
            onDismissRequest = { confirmExit = false },
            title = { Text("Save changes?") },
            text = { Text("$name has changes that are not saved.") },
            confirmButton = { TextButton(onClick = { confirmExit = false; commit(false); save { onClose() } }) { Text("Save") } },
            dismissButton = {
                Row {
                    TextButton(onClick = { confirmExit = false; onClose() }) { Text("Discard") }
                    TextButton(onClick = { confirmExit = false }) { Text("Cancel") }
                }
            }
        )
    }
    colorPick?.let { which ->
        ColorDialog(if (which == "text") "Text colour" else "Fill colour", allowNone = true, onDismiss = { colorPick = null }) { col ->
            colorPick = null
            styleSel { if (which == "text") it.copy(color = col) else it.copy(fill = col) }
        }
    }
    if (fxDialog) {
        AlertDialog(
            onDismissRequest = { fxDialog = false },
            title = { Text("Insert function") },
            text = {
                LazyColumn(Modifier.heightIn(max = 380.dp)) {
                    items(Formula.FUNCTIONS) { fn ->
                        Text(fn, Modifier.fillMaxWidth().clickable {
                            fxDialog = false
                            val range = if (!sel.single) CellRef.name(sel.top, sel.left) + ":" + CellRef.name(sel.bottom, sel.right) else ""
                            val t = "=$fn($range)"
                            if (!sel.single) sel = SheetSel(sel.bottom + 1, sel.left, sel.bottom + 1, sel.left)
                            edit = TextFieldValue(t, androidx.compose.ui.text.TextRange(t.length - 1))
                            try { focus.requestFocus() } catch (_: Exception) { }
                        }.padding(vertical = 10.dp), fontWeight = FontWeight.Medium)
                    }
                }
            },
            confirmButton = { TextButton(onClick = { fxDialog = false }) { Text("Close") } }
        )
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
                    if (find.isNotEmpty()) {
                        snapshot(); var n = 0
                        sheet.cells.values.forEach { c -> if (c.raw.contains(find, true)) { c.raw = c.raw.replace(find, repl, true); n++ } }
                        changed(); loadEdit(); vm.say("Replaced in $n cell(s)")
                    }
                    findDialog = false
                }) { Text("Replace all") }
            },
            dismissButton = {
                TextButton(onClick = {
                    val hit = sheet.cells.entries.firstOrNull { it.value.raw.contains(find, true) }
                    if (hit != null) { select((hit.key shr 20).toInt(), (hit.key and 0xFFFFF).toInt()) } else vm.say("Not found")
                    findDialog = false
                }) { Text("Find") }
            }
        )
    }
    renameSheet?.let { i ->
        var t by remember { mutableStateOf(book.sheets[i].name) }
        AlertDialog(
            onDismissRequest = { renameSheet = null }, title = { Text("Rename sheet") },
            text = { OutlinedTextField(t, { t = it.take(31) }, singleLine = true) },
            confirmButton = { TextButton(onClick = { if (t.isNotBlank()) { book.sheets[i].name = t.trim(); changed() }; renameSheet = null }) { Text("Rename") } },
            dismissButton = { TextButton(onClick = { renameSheet = null }) { Text("Cancel") } }
        )
    }

    draftOffer?.let { draft ->
        AlertDialog(
            onDismissRequest = { draftOffer = null },
            title = { Text("Recover autosaved draft?") },
            text = { Text("LinkBin autosaved changes to $name that were never saved. Restore them?") },
            confirmButton = {
                TextButton(onClick = {
                    draftOffer = null
                    co.launch {
                        val restored = withContext(Dispatchers.IO) { try { Xlsx.read(draft) } catch (e: Exception) { null } }
                        if (restored != null) { wb = restored; sheetIdx = 0; dirty = true; ver++; loadEdit(); vm.say("Draft restored — save to keep it") }
                    }
                }) { Text("Restore") }
            },
            dismissButton = { TextButton(onClick = { draftOffer = null; OfficeDrafts.clear(ctx, "sheet", file, "xlsx") }) { Text("Discard") } }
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
    if (filterDialog) {
        var query by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { filterDialog = false },
            title = { Text("Filter column ${CellRef.colName(sel.c)}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Rows whose ${CellRef.colName(sel.c)} cell does not contain the text are hidden. The header row stays visible.")
                    OutlinedTextField(query, { query = it }, label = { Text("Contains") }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    snapshot()
                    sheet.hiddenRows.clear()
                    val used = sheet.usedRows()
                    for (r in 1 until used) {
                        val v = Fmt.show(ev.value(r, sel.c), "general")
                        if (!v.contains(query, true)) sheet.hiddenRows.add(r)
                    }
                    changed()
                    vm.say("${sheet.hiddenRows.size} row(s) hidden")
                    filterDialog = false
                }) { Text("Apply filter") }
            },
            dismissButton = {
                TextButton(onClick = { sheet.hiddenRows.clear(); changed(); filterDialog = false }) { Text("Clear filter") }
            }
        )
    }
    if (condDialog) {
        var threshold by remember { mutableStateOf("0") }
        AlertDialog(
            onDismissRequest = { condDialog = false },
            title = { Text("Conditional formatting") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Applies to ${CellRef.name(sel.top, sel.left)}:${CellRef.name(sel.bottom, sel.right)}")
                    OutlinedTextField(threshold, { threshold = it }, label = { Text("Highlight values greater than") }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    snapshot()
                    sheet.condRules.add(CondRule(sel.top, sel.left, sel.bottom, sel.right, "gt", threshold.toDoubleOrNull() ?: 0.0))
                    changed(); condDialog = false
                }) { Text("Greater-than rule") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        snapshot()
                        sheet.condRules.add(CondRule(sel.top, sel.left, sel.bottom, sel.right, "scale"))
                        changed(); condDialog = false
                    }) { Text("Colour scale") }
                    TextButton(onClick = { condDialog = false }) { Text("Cancel") }
                }
            }
        )
    }
    chartType?.let { type ->
        // numbers from the selection; first column/row of text becomes labels
        val data = ArrayList<Pair<String, Double>>()
        for (r in sel.top..sel.bottom) {
            var label: String? = null
            for (c in sel.left..sel.right) {
                val v = ev.value(r, c)
                if (v is Double) data.add((label ?: CellRef.name(r, c)) to v)
                else if (v != null && v.toString().isNotEmpty() && label == null) label = v.toString()
            }
        }
        AlertDialog(
            onDismissRequest = { chartType = null },
            title = { Text(when (type) { "bar" -> "Bar chart"; "line" -> "Line chart"; else -> "Pie chart" }) },
            text = {
                if (data.isEmpty()) Text("Select a range with numbers first, then insert a chart.")
                else ChartCanvas(type, data.take(60))
            },
            confirmButton = { TextButton(onClick = { chartType = null }) { Text("Done") } }
        )
    }

    if (renameFile) {
        var t by remember { mutableStateOf(name.substringBeforeLast('.')) }
        AlertDialog(
            onDismissRequest = { renameFile = false }, title = { Text("Rename file") },
            text = { OutlinedTextField(t, { t = it }, singleLine = true) },
            confirmButton = {
                TextButton(onClick = {
                    if (t.isNotBlank()) { name = t.trim() + "." + file.name.substringAfterLast('.', "xlsx"); vm.renameFile(file, name) }
                    renameFile = false
                }) { Text("Rename") }
            },
            dismissButton = { TextButton(onClick = { renameFile = false }) { Text("Cancel") } }
        )
    }
}


/** Bar / line / pie chart drawn from (label, value) pairs. */
@Composable
fun ChartCanvas(type: String, data: List<Pair<String, Double>>) {
    val cs = MaterialTheme.colorScheme
    val measurer = rememberTextMeasurer()
    val palette = listOf(
        Color(0xFF1E6BD6), Color(0xFFE5484D), Color(0xFF2E9E5B), Color(0xFFF2A60D),
        Color(0xFF8259DC), Color(0xFF12857A), Color(0xFFD6336C), Color(0xFF5B6CFF)
    )
    Column {
        Canvas(Modifier.fillMaxWidth().height(260.dp)) {
            val maxV = (data.maxOfOrNull { it.second } ?: 1.0).coerceAtLeast(0.0001)
            val minV = minOf(0.0, data.minOfOrNull { it.second } ?: 0.0)
            val range = (maxV - minV).coerceAtLeast(0.0001)
            val padB = 34f; val padT = 18f; val padL = 8f
            val plotH = size.height - padB - padT
            val plotW = size.width - padL * 2
            fun yOf(v: Double) = padT + ((maxV - v) / range * plotH).toFloat()
            // axis
            drawLine(cs.outline, Offset(padL, yOf(0.0)), Offset(size.width - padL, yOf(0.0)), 1.5f)
            val labelStyle = TextStyle(color = cs.onSurfaceVariant, fontSize = 10.sp)
            when (type) {
                "pie" -> {
                    val total = data.sumOf { kotlin.math.abs(it.second) }.coerceAtLeast(0.0001)
                    val d = minOf(plotW, plotH)
                    var start = -90f
                    data.forEachIndexed { i, (_, v) ->
                        val sweep = (kotlin.math.abs(v) / total * 360.0).toFloat()
                        drawArc(palette[i % palette.size], start, sweep, true,
                            Offset((size.width - d) / 2f, padT), Size(d, d))
                        start += sweep
                    }
                }
                "line" -> {
                    val stepX = if (data.size > 1) plotW / (data.size - 1) else plotW
                    var prev: Offset? = null
                    data.forEachIndexed { i, (label, v) ->
                        val p = Offset(padL + stepX * i, yOf(v))
                        prev?.let { drawLine(palette[0], it, p, 3f) }
                        drawCircle(palette[0], 5f, p)
                        val l = measurer.measure(label.take(8), labelStyle)
                        drawText(l, topLeft = Offset((p.x - l.size.width / 2f).coerceIn(0f, size.width - l.size.width), size.height - padB + 6f))
                        prev = p
                    }
                }
                else -> {
                    val slot = plotW / data.size
                    data.forEachIndexed { i, (label, v) ->
                        val x = padL + slot * i + slot * 0.15f
                        val w = slot * 0.7f
                        val top = yOf(maxOf(v, 0.0))
                        val bottom = yOf(minOf(v, 0.0))
                        drawRect(palette[i % palette.size], Offset(x, top), Size(w, (bottom - top).coerceAtLeast(2f)))
                        val l = measurer.measure(label.take(8), labelStyle)
                        drawText(l, topLeft = Offset((x + w / 2f - l.size.width / 2f).coerceIn(0f, size.width - l.size.width), size.height - padB + 6f))
                        val vl = measurer.measure(Fmt.general(v), labelStyle)
                        drawText(vl, topLeft = Offset((x + w / 2f - vl.size.width / 2f).coerceIn(0f, size.width - vl.size.width), (top - vl.size.height - 2f).coerceAtLeast(0f)))
                    }
                }
            }
        }
        if (type == "pie") {
            data.take(12).forEachIndexed { i, (label, v) ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 2.dp)) {
                    Box(Modifier.size(12.dp).background(palette[i % palette.size]))
                    Text("  $label — ${Fmt.general(v)}", fontSize = 13.sp)
                }
            }
        }
    }
}

/** Moves relative references in a formula by dr rows and dc columns (used by Fill down). */
fun shiftFormula(raw: String, dr: Int, dc: Int): String {
    if (!raw.startsWith("=")) return raw
    return Regex("(?<![A-Za-z_\"!])(\\$?)([A-Z]{1,3})(\\$?)(\\d+)(?![\\w(])").replace(raw) { m ->
        val colAbs = m.groupValues[1].isNotEmpty(); val rowAbs = m.groupValues[3].isNotEmpty()
        val ref = CellRef.parse(m.groupValues[2] + m.groupValues[4]) ?: return@replace m.value
        val r = if (rowAbs) ref.first else ref.first + dr
        val c = if (colAbs) ref.second else ref.second + dc
        if (r < 0 || c < 0) m.value else (if (colAbs) "$" else "") + CellRef.colName(c) + (if (rowAbs) "$" else "") + (r + 1)
    }
}

private fun DrawScope.drawGrid(
    sheet: Sheet, ev: Formula, tm: TextMeasurer, colStarts: FloatArray, rowStarts: FloatArray, headW: Float, headH: Float,
    sx: Float, sy: Float, s: List<Int>, textCol: Color, line: Color, headBg: Color, accent: Color, zoom: Float, dark: Boolean
) {
    val (top, left, bottom, right) = s
    val ar = s[4]; val ac = s[5]
    val fr = sheet.freezeRows
    val fc = minOf(sheet.freezeCols, sheet.cols)
    val fw = colStarts[fc]
    val fh = rowStarts[minOf(fr, sheet.rows)]
    val baseSize = 13f * zoom
    fun cx(c: Int) = if (c < fc) headW + colStarts[c] else headW + colStarts[c] - sx
    fun cy(r: Int) = if (r < fr) headH + rowStarts[r] else headH + rowStarts[r] - sy
    fun rh(r: Int) = rowStarts[r + 1] - rowStarts[r]
    var firstRow = fr
    while (firstRow < sheet.rows - 1 && rowStarts[firstRow + 1] < sy + fh) firstRow++
    var lastRow = firstRow
    while (lastRow < sheet.rows - 1 && rowStarts[lastRow] < sy + size.height) lastRow++
    // conditional formatting ranges
    val scaleRanges = sheet.condRules.filter { it.kind == "scale" }.map { rule ->
        var mn = Double.MAX_VALUE; var mx = -Double.MAX_VALUE
        for (r in rule.r0..rule.r1) for (c in rule.c0..rule.c1) {
            (ev.value(r, c) as? Double)?.let { mn = minOf(mn, it); mx = maxOf(mx, it) }
        }
        rule to (mn to mx)
    }
    var firstCol = fc
    while (firstCol < sheet.cols - 1 && colStarts[firstCol + 1] < sx + fw) firstCol++
    var lastCol = firstCol
    while (lastCol < sheet.cols - 1 && colStarts[lastCol] < sx + size.width) lastCol++

    fun cell(r: Int, c: Int) {
        if (rh(r) <= 0f) return
        val merge = sheet.mergeAt(r, c)
        if (merge != null && (merge[0] != r || merge[1] != c)) return
        val x = cx(c); val y = cy(r)
        val w = if (merge != null) colStarts[merge[3] + 1] - colStarts[c] else colStarts[c + 1] - colStarts[c]
        val rowH = if (merge != null) rowStarts[merge[2] + 1] - rowStarts[r] else rh(r)
        val st = sheet.style(r, c)
        if (st.fill != null) drawRect(Color(st.fill), Offset(x, y), Size(w, rowH))
        // conditional formatting
        val v0 = ev.value(r, c)
        if (v0 is Double) {
            for (rule in sheet.condRules) {
                if (!rule.contains(r, c)) continue
                if (rule.kind == "gt" && v0 > rule.value) drawRect(Color(rule.color), Offset(x, y), Size(w, rowH))
                if (rule.kind == "scale") {
                    val (mn, mx) = scaleRanges.firstOrNull { it.first == rule }?.second ?: (0.0 to 1.0)
                    val t = if (mx > mn) ((v0 - mn) / (mx - mn)).toFloat().coerceIn(0f, 1f) else 0.5f
                    val col = Color(
                        red = 0.97f - 0.58f * t,
                        green = 0.41f + 0.34f * t,
                        blue = 0.42f + 0.06f * t
                    )
                    drawRect(col.copy(alpha = 0.55f), Offset(x, y), Size(w, rowH))
                }
            }
        }
        if (r == ar && c == ac) { if (st.fill == null) drawRect(Color.White, Offset(x, y), Size(w, rowH)) }
        else if (r in top..bottom && c in left..right) drawRect(accent.copy(alpha = 0.10f), Offset(x, y), Size(w, rowH))
        drawRect(line, Offset(x, y), Size(w, rowH), style = Stroke(1f))
        if (st.border) drawRect(textCol.copy(alpha = 0.8f), Offset(x, y), Size(w, rowH), style = Stroke(1.5f))
        val v = ev.value(r, c) ?: return
        val txt = Fmt.show(v, st.format)
        if (txt.isEmpty()) return
        val color = st.color?.let { Color(it) }?.let { if (dark && it == Color.Black) textCol else it } ?: if (v is com.blacklabs.linkbin.office.FErr) Color(0xFFE5484D) else textCol
        val deco = when { st.underline && st.strike -> TextDecoration.combine(listOf(TextDecoration.Underline, TextDecoration.LineThrough)); st.underline -> TextDecoration.Underline; st.strike -> TextDecoration.LineThrough; else -> null }
        val style = TextStyle(
            color = color, fontSize = (baseSize * st.size / 11f).sp,
            fontWeight = if (st.bold) FontWeight.Bold else FontWeight.Normal,
            fontStyle = if (st.italic) FontStyle.Italic else FontStyle.Normal, textDecoration = deco
        )
        val layout = tm.measure(txt, style, maxLines = 1, softWrap = false)
        val align = if (st.align != 0) st.align else if (v is Double) 3 else if (v is Boolean) 2 else 1
        val pad = 5f * zoom * density
        val tx = when (align) { 2 -> x + (w - layout.size.width) / 2f; 3 -> x + w - pad - layout.size.width; else -> x + pad }
        val ty = y + (rowH - layout.size.height) / 2f
        clipRect(x, y, x + w, y + rowH) { drawText(layout, topLeft = Offset(tx, ty)) }
    }

    // scrolling body
    clipRect(headW + fw, headH + fh, size.width, size.height) {
        for (r in firstRow..lastRow) for (c in firstCol..lastCol) cell(r, c)
    }
    // frozen rows / columns / corner
    if (fr > 0) clipRect(headW + fw, headH, size.width, headH + fh) { for (r in 0 until fr) for (c in firstCol..lastCol) cell(r, c) }
    if (fc > 0) clipRect(headW, headH + fh, headW + fw, size.height) { for (r in firstRow..lastRow) for (c in 0 until fc) cell(r, c) }
    if (fr > 0 && fc > 0) clipRect(headW, headH, headW + fw, headH + fh) { for (r in 0 until fr) for (c in 0 until fc) cell(r, c) }

    // selection outline
    val selX = cx(left); val selY = cy(top)
    val selW = colStarts[right + 1] - colStarts[left]
    val selH = rowStarts[bottom + 1] - rowStarts[top]
    clipRect(headW, headH, size.width, size.height) {
        drawRect(accent, Offset(selX, selY), Size(selW, selH), style = Stroke(2.2f * density))
        drawRect(accent, Offset(cx(ac) + 1f, cy(ar) + 1f), Size(colStarts[ac + 1] - colStarts[ac] - 2f, rh(ar) - 2f), style = Stroke(1.2f * density))
        // fill handle: small accent square with a white edge at the corner
        drawRect(Color.White, Offset(selX + selW - 5f * density, selY + selH - 5f * density), Size(10f * density, 10f * density))
        drawRect(accent, Offset(selX + selW - 4f * density, selY + selH - 4f * density), Size(8f * density, 8f * density))
    }
    if (fr > 0) drawLine(accent.copy(alpha = 0.6f), Offset(headW, headH + fh), Offset(size.width, headH + fh), 2f)
    if (fc > 0) drawLine(accent.copy(alpha = 0.6f), Offset(headW + fw, headH), Offset(headW + fw, size.height), 2f)

    // headers
    val hs = TextStyle(color = textCol.copy(alpha = 0.75f), fontSize = (11f * zoom).sp)
    val hsSel = TextStyle(color = accent, fontSize = (11f * zoom).sp, fontWeight = FontWeight.Bold)
    drawRect(headBg, Offset(0f, 0f), Size(size.width, headH))
    clipRect(headW, 0f, size.width, headH) {
        val cols = (0 until fc) + (firstCol..lastCol)
        for (c in cols) {
            val x = cx(c); val w = colStarts[c + 1] - colStarts[c]
            if (c in left..right) {
                drawRect(accent.copy(alpha = 0.22f), Offset(x, 0f), Size(w, headH))
                drawRect(accent, Offset(x, headH - 2.5f * density), Size(w, 2.5f * density))
            }
            drawRect(line, Offset(x, 0f), Size(w, headH), style = Stroke(1f))
            val l = tm.measure(CellRef.colName(c), if (c in left..right) hsSel else hs)
            drawText(l, topLeft = Offset(x + (w - l.size.width) / 2f, (headH - l.size.height) / 2f))
        }
    }
    drawRect(headBg, Offset(0f, headH), Size(headW, size.height))
    clipRect(0f, headH, headW, size.height) {
        val rows = (0 until fr) + (firstRow..lastRow)
        for (r in rows) {
            if (rh(r) <= 0f) continue
            val y = cy(r)
            if (r in top..bottom) {
                drawRect(accent.copy(alpha = 0.22f), Offset(0f, y), Size(headW, rh(r)))
                drawRect(accent, Offset(headW - 2.5f * density, y), Size(2.5f * density, rh(r)))
            }
            drawRect(line, Offset(0f, y), Size(headW, rh(r)), style = Stroke(1f))
            val l = tm.measure((r + 1).toString(), if (r in top..bottom) hsSel else hs)
            drawText(l, topLeft = Offset((headW - l.size.width) / 2f, y + (rh(r) - l.size.height) / 2f))
        }
    }
    drawRect(headBg, Offset.Zero, Size(headW, headH))
    drawRect(line, Offset.Zero, Size(headW, headH), style = Stroke(1f))
}

@Composable
fun ToolChip(
    label: String, active: Boolean, bold: Boolean = false, italic: Boolean = false, underline: Boolean = false, strike: Boolean = false,
    color: Color? = null, onClick: () -> Unit
) {
    Box(
        Modifier.height(38.dp).clip(RoundedCornerShape(4.dp))
            .background(if (active) OfficePalette.Excel.copy(alpha = 0.16f) else Color.White)
            .border(1.dp, if (active) OfficePalette.Excel else OfficePalette.ChromeBorder, RoundedCornerShape(4.dp))
            .clickable(onClick = onClick).padding(horizontal = 11.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                label, fontSize = 14.sp,
                fontWeight = if (bold) FontWeight.ExtraBold else FontWeight.Medium,
                fontStyle = if (italic) FontStyle.Italic else FontStyle.Normal,
                textDecoration = when { underline -> TextDecoration.Underline; strike -> TextDecoration.LineThrough; else -> null },
                color = OfficePalette.Ink
            )
            if (color != null) Box(Modifier.width(18.dp).height(3.dp).background(color))
        }
    }
}

@Composable
fun ColorDialog(title: String, allowNone: Boolean, onDismiss: () -> Unit, onPick: (Long?) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                PickColors.chunked(6).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { c ->
                            Box(Modifier.size(34.dp).clip(CircleShape).background(Color(c)).border(1.dp, Color(0x33000000), CircleShape).clickable { onPick(c) })
                        }
                    }
                }
                if (allowNone) TextButton(onClick = { onPick(null) }) { Text("No colour / automatic") }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}
