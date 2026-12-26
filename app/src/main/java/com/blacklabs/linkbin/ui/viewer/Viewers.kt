package com.blacklabs.linkbin.ui.viewer

import androidx.compose.material.icons.rounded.InstallMobile

import androidx.compose.foundation.clickable
import androidx.compose.material3.Surface
import androidx.compose.foundation.layout.PaddingValues
import android.app.WallpaperManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Share
import com.blacklabs.linkbin.ui.common.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import com.blacklabs.linkbin.ui.common.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.blacklabs.linkbin.Overlay
import com.blacklabs.linkbin.VaultViewModel
import com.blacklabs.linkbin.apps.AppInfo
import com.blacklabs.linkbin.apps.AppScanner
import com.blacklabs.linkbin.apps.InstallQueue
import com.blacklabs.linkbin.apps.bundleParts
import com.blacklabs.linkbin.apps.sdkName
import com.blacklabs.linkbin.data.FileEntity
import com.blacklabs.linkbin.office.OfficePdf
import com.blacklabs.linkbin.ui.apps.AppIcon
import com.blacklabs.linkbin.ui.common.sizeText
import com.blacklabs.linkbin.ui.media.AudioPlayerScreen
import com.blacklabs.linkbin.ui.media.VideoPlayerScreen
import com.blacklabs.linkbin.ui.office.DocEditor
import com.blacklabs.linkbin.ui.office.PdfViewer
import com.blacklabs.linkbin.ui.office.SheetEditor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Which files LinkBin opens with its own mini apps. */
object Viewers {
    private val docExt = setOf("docx", "txt", "md", "log", "json", "xml", "html", "htm")
    private val sheetExt = setOf("xlsx", "csv", "tsv")

    fun supports(f: FileEntity): Boolean {
        val ext = f.name.substringAfterLast('.', "").lowercase()
        return when (f.kind) {
            "pdf", "image", "video", "audio", "apk", "archive" -> true
            "sheet" -> ext in sheetExt
            "doc" -> ext in docExt
            else -> ext in docExt || ext in sheetExt
        }
    }
}

/** Opens a library file in the right built-in viewer or editor. */
@Composable
fun FileViewer(vm: VaultViewModel, fileId: Long, onClose: () -> Unit) {
    val files by vm.files.collectAsStateWithLifecycle()
    val f = files.firstOrNull { it.id == fileId }
    val loaded by produceState<FileEntity?>(f, fileId) { if (value == null) value = vm.fileById(fileId) }
    val file = f ?: loaded
    if (file == null) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    val ext = file.name.substringAfterLast('.', "").lowercase()
    when {
        file.kind == "pdf" -> PdfViewer(vm, file, onClose)
        file.kind == "sheet" || ext in setOf("xlsx", "csv", "tsv") -> SheetEditor(vm, file, onClose)
        file.kind == "doc" || ext in setOf("docx", "txt", "md") -> DocEditor(vm, file, onClose)
        file.kind == "image" -> ImageViewer(vm, file, files.filter { it.kind == "image" && it.folderId == file.folderId }, onClose)
        file.kind == "video" -> VideoPlayerScreen(vm, file, files.filter { it.kind == "video" && it.folderId == file.folderId }, onEdit = { vm.overlay = Overlay.VideoEdit(listOf(file.id)) }, onClose = onClose)
        file.kind == "audio" -> AudioPlayerScreen(vm, file, files.filter { it.kind == "audio" }, onClose)
        file.kind == "apk" -> ApkFileView(vm, file, onClose)
        file.kind == "archive" || com.blacklabs.linkbin.archive.Archives.supported(file.name) -> ArchiveView(vm, file, onClose)
        else -> DocEditor(vm, file, onClose)
    }
}

/** Swipe through photos with pinch-zoom; edit, share, set as wallpaper, make a PDF. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ImageViewer(vm: VaultViewModel, file: FileEntity, siblings: List<FileEntity>, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val co = rememberCoroutineScope()
    val list = if (siblings.any { it.id == file.id }) siblings else listOf(file)
    val pager = rememberPagerState(initialPage = list.indexOfFirst { it.id == file.id }.coerceAtLeast(0)) { list.size }
    var chrome by remember { mutableStateOf(true) }
    var menu by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<FileEntity?>(null) }
    var info by remember { mutableStateOf(false) }
    val exportTarget = remember { mutableStateOf<FileEntity?>(null) }
    val saver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/*")) { uri ->
        val f = exportTarget.value
        if (uri != null && f != null) vm.exportFileTo(f, uri)
    }
    com.blacklabs.linkbin.InnerBackHandler { onClose() }
    val current = list.getOrNull(pager.currentPage) ?: file
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        HorizontalPager(pager, Modifier.fillMaxSize(), key = { list[it].id }) { page ->
            var scale by remember { mutableFloatStateOf(1f) }
            var offset by remember { mutableStateOf(Offset.Zero) }
            AsyncImage(
                File(list[page].path), list[page].name, contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
                    .pointerInput(Unit) { detectTapGestures(onTap = { chrome = !chrome }, onDoubleTap = { scale = if (scale > 1f) 1f else 2.5f; offset = Offset.Zero }) }
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            do {
                                val ev = awaitPointerEvent()
                                if (ev.changes.count { it.pressed } >= 2) {
                                    scale = (scale * ev.calculateZoom()).coerceIn(1f, 6f)
                                    offset = if (scale > 1f) offset + ev.calculatePan() else Offset.Zero
                                    ev.changes.forEach { it.consume() }
                                } else if (scale > 1f) {
                                    offset += ev.calculatePan()
                                    ev.changes.forEach { it.consume() }
                                }
                            } while (ev.changes.any { it.pressed })
                        }
                    }
                    .graphicsLayer { scaleX = scale; scaleY = scale; translationX = offset.x; translationY = offset.y }
            )
        }
        if (chrome) {
            Row(
                Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Color(0xAA000000), Color.Transparent))).statusBarsPadding().padding(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = Color.White) }
                Column(Modifier.weight(1f)) {
                    Text(current.name, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${pager.currentPage + 1} of ${list.size} · ${sizeText(current.size)}", color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp)
                }
                Box {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, "More", tint = Color.White) }
                    DropdownMenu(menu, { menu = false }) {
                        DropdownMenuItem(text = { Text("Set as wallpaper") }, onClick = {
                            menu = false
                            co.launch {
                                val ok = withContext(Dispatchers.IO) {
                                    try { File(current.path).inputStream().use { WallpaperManager.getInstance(ctx).setStream(it) }; true } catch (e: Exception) { false }
                                }
                                vm.say(if (ok) "Wallpaper set" else "Could not set the wallpaper")
                            }
                        })
                        DropdownMenuItem(text = { Text("Make a PDF of this photo") }, onClick = {
                            menu = false
                            co.launch {
                                val out = File(ctx.cacheDir, current.name.substringBeforeLast('.') + ".pdf")
                                val ok = withContext(Dispatchers.IO) {
                                    try { val b = OfficePdf.loadUpright(File(current.path)); if (b == null) false else { OfficePdf.imagesToPdf(sequenceOf(b), out); true } } catch (e: Exception) { false }
                                }
                                if (ok) vm.addToLibrary(out, out.name, "application/pdf", current.folderId, move = true, message = "PDF saved in LinkBin") else vm.say("Could not make the PDF")
                            }
                        })
                        DropdownMenuItem(text = { Text("Save to phone…") }, onClick = { menu = false; exportTarget.value = current; saver.launch(current.name) })
                        DropdownMenuItem(text = { Text("Copy file name") }, onClick = {
                            menu = false
                            (ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager)
                                .setPrimaryClip(android.content.ClipData.newPlainText("File name", current.name))
                            vm.say("File name copied")
                        })
                        DropdownMenuItem(text = { Text("Details") }, onClick = { menu = false; info = true })
                        DropdownMenuItem(text = { Text("Open in another app") }, onClick = { menu = false; vm.openExternally(ctx, current) })
                    }
                }
            }
            Row(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xAA000000)))).navigationBarsPadding().padding(12.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                BottomAction(Icons.Rounded.Share, "Share") { vm.shareFile(ctx, current) }
                BottomAction(Icons.Rounded.Edit, "Edit") { vm.overlay = Overlay.ImageEdit(current.id) }
                BottomAction(Icons.Rounded.Delete, "Delete") { deleting = current }
            }
        }
    }
    deleting?.let { f ->
        AlertDialog(
            onDismissRequest = { deleting = null }, title = { Text("Delete this photo?") }, text = { Text(f.name) },
            confirmButton = { TextButton(onClick = { vm.deleteFile(f); deleting = null; if (list.size <= 1) onClose() }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancel") } }
        )
    }
    if (info) {
        val dims by produceState("…", current.path) {
            value = withContext(Dispatchers.IO) {
                val o = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                android.graphics.BitmapFactory.decodeFile(current.path, o); "${o.outWidth} × ${o.outHeight}"
            }
        }
        AlertDialog(
            onDismissRequest = { info = false }, title = { Text("Details") },
            text = { Text("${current.name}\n$dims pixels\n${sizeText(current.size)}\nAdded " + java.text.DateFormat.getDateTimeInstance().format(java.util.Date(current.createdAt))) },
            confirmButton = { TextButton(onClick = { info = false }) { Text("OK") } }
        )
    }
}

@Composable
private fun BottomAction(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clip(RoundedCornerShape(14.dp)).padding(4.dp)) {
        IconButton(onClick = onClick) { Icon(icon, label, tint = Color.White) }
        Text(label, color = Color.White, fontSize = 12.sp)
    }
}

/** Details of an APK / APKS file in the library with Install. */
@Composable
fun ApkFileView(vm: VaultViewModel, file: FileEntity, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val isApk = file.name.endsWith(".apk", true)
    val info by produceState<AppInfo?>(null, file.path) { value = if (isApk) withContext(Dispatchers.IO) { AppScanner.archiveInfo(ctx, File(file.path)) } else null }
    val parts by produceState<List<String>>(emptyList(), file.path) { value = if (isApk) listOf("base.apk") else withContext(Dispatchers.IO) { bundleParts(File(file.path)) } }
    com.blacklabs.linkbin.InnerBackHandler { onClose() }
    Column(Modifier.fillMaxSize().background(cs.background).statusBarsPadding().navigationBarsPadding().padding(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
            Text("App file", fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
        }
        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            AppIcon(info?.pkg ?: file.name, if (isApk) file.path else null, 64.dp)
            Column(Modifier.padding(start = 16.dp)) {
                Text(info?.label ?: file.name, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text(info?.pkg ?: "App bundle (${parts.size} APK parts)", color = cs.onSurfaceVariant, fontSize = 13.sp)
            }
        }
        Spacer(Modifier.height(16.dp))
        val i = info
        if (i != null) {
            Text("Version: ${i.versionName} (${i.versionCode})")
            Text("Minimum: ${sdkName(i.minSdk)}")
            Text("Target: ${sdkName(i.targetSdk)}")
            val inst = AppScanner.isInstalled(ctx, i.pkg)
            Text(
                when { inst == null -> "Not installed on this phone"; inst < i.versionCode -> "Update available (installed $inst)"; inst == i.versionCode -> "Same version is installed"; else -> "A newer version is installed ($inst)" },
                color = cs.primary
            )
        }
        com.blacklabs.linkbin.ui.common.FeatureBanner(androidx.compose.material.icons.Icons.Rounded.InstallMobile,
            if (isApk) "Single APK" else "Split package", sizeText(file.size) + " · " + when {
                i == null -> "Android checks compatibility at installation"
                i.minSdk > android.os.Build.VERSION.SDK_INT -> "Requires a newer Android version"
                else -> "Meets minimum Android version"
            })
        if (!isApk && parts.isNotEmpty()) Text("Parts: " + parts.joinToString(", "), fontSize = 12.sp, color = cs.onSurfaceVariant)
        Spacer(Modifier.height(24.dp))
        Button(onClick = { InstallQueue.addFiles(listOf(File(file.path) to file.name)) }, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text("Install / restore") }
        Spacer(Modifier.height(10.dp))
        OutlinedButton(onClick = { vm.shareFile(ctx, file) }, modifier = Modifier.fillMaxWidth()) { Text("Share") }
        Spacer(Modifier.height(10.dp))
        Box(Modifier.size(1.dp))
    }
}
