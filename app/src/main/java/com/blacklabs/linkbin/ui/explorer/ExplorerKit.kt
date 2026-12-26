package com.blacklabs.linkbin.ui.explorer

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.*
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.ViewCompact
import androidx.compose.material.icons.rounded.ViewList
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.IconButton
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.blacklabs.linkbin.data.Prefs
import com.blacklabs.linkbin.explorer.ConflictPolicy
import com.blacklabs.linkbin.explorer.TransferProgress
import com.blacklabs.linkbin.ui.common.AlertDialog
import com.blacklabs.linkbin.ui.common.FolderIcon
import com.blacklabs.linkbin.ui.common.Icon
import com.blacklabs.linkbin.ui.common.ToolPill
import com.blacklabs.linkbin.ui.common.sizeText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.blacklabs.linkbin.ui.theme.mix
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// ---------------------------------------------------------------------------------------------
// Custom icons for real folders on the phone, keyed by absolute path.
// Stored in one prefs value ("fx.folderIcons"), one line per folder: path<TAB>iconKey<TAB>color.
// ---------------------------------------------------------------------------------------------

object FolderIconStore {
    private const val KEY = "fx.folderIcons"

    fun all(prefs: Prefs): Map<String, Pair<String, Long>> =
        prefs.custom(KEY, "").split('\n').mapNotNull { line ->
            val parts = line.split('\t')
            if (parts.size < 2 || parts[0].isBlank()) null
            else parts[0] to (parts[1] to (parts.getOrNull(2)?.toLongOrNull() ?: 0L))
        }.toMap()

    /** The chosen icon key + tint for [path], or null when the folder uses the default look. */
    fun get(prefs: Prefs, path: String): Pair<String, Long>? = all(prefs)[path]

    fun save(prefs: Prefs, path: String, iconKey: String, color: Long) {
        val map = all(prefs).toMutableMap()
        if (iconKey.isBlank() && color == 0L) map.remove(path) else map[path] = iconKey to color
        prefs.saveCustom(KEY, map.entries.joinToString("\n") { (p, v) -> "$p\t${v.first}\t${v.second}" })
    }
}

/** A real folder's picture: its chosen pack icon when one is set, else the default folder. */
@Composable
fun FxFolderIcon(prefs: Prefs, path: String, size: Dp, modifier: Modifier = Modifier) {
    val chosen = FolderIconStore.get(prefs, path)
    FolderIcon(chosen?.first ?: "", chosen?.second ?: 0L, size, modifier)
}

// ---------------------------------------------------------------------------------------------
// Breadcrumb path bar: Internal › Download › … — tap any crumb to jump there.
// [roots] are the storage roots (label to path); the longest matching root starts the trail,
// so SD-card paths breadcrumb from the card, not from internal storage.
// ---------------------------------------------------------------------------------------------

@Composable
fun BreadcrumbBar(path: String, roots: List<Pair<String, String>>, modifier: Modifier = Modifier, theme: FxTheme? = null, onJump: (String) -> Unit) {
    val root = roots.filter { path == it.second || path.startsWith(it.second + "/") }
        .maxByOrNull { it.second.length }
    val crumbs: List<Pair<String, String>> = if (root != null) {
        val rel = path.removePrefix(root.second).trim('/')
        val parts = if (rel.isEmpty()) emptyList() else rel.split('/')
        listOf(root.first to root.second) + parts.indices.map { i ->
            parts[i] to (root.second + "/" + parts.take(i + 1).joinToString("/"))
        }
    } else {
        // Outside every known root (e.g. /storage/… typed by a bookmark): crumb the whole path.
        val parts = path.trim('/').split('/').filter { it.isNotBlank() }
        parts.indices.map { i -> parts[i] to ("/" + parts.take(i + 1).joinToString("/")) }
    }
    val ink = theme?.onHeader ?: MaterialTheme.colorScheme.onSurface
    // Always land scrolled to the current folder (the last crumb), however deep
    // the trail; long crumb names ellipsize instead of pushing it off-screen.
    val scroll = rememberScrollState()
    LaunchedEffect(path) { scroll.scrollTo(scroll.maxValue) }
    Row(
        modifier.horizontalScroll(scroll),
        verticalAlignment = Alignment.CenterVertically
    ) {
        crumbs.forEachIndexed { i, (label, target) ->
            val last = i == crumbs.lastIndex
            if (i > 0) Icon(Icons.Rounded.ChevronRight, null, Modifier.size(13.dp), tint = ink.copy(alpha = 0.45f))
            Text(
                label,
                Modifier.widthIn(max = 150.dp).clip(RoundedCornerShape(8.dp))
                    .background(
                        when {
                            theme != null && last -> theme.accent
                            last -> MaterialTheme.colorScheme.primaryContainer
                            else -> Color.Transparent
                        }
                    )
                    .clickable { onJump(target) }
                    .padding(horizontal = 7.dp, vertical = 4.dp),
                fontSize = 12.5.sp,
                overflow = TextOverflow.Ellipsis,
                color = when {
                    theme != null && last -> theme.onAccent
                    last -> MaterialTheme.colorScheme.onPrimaryContainer
                    else -> ink.copy(alpha = 0.88f)
                },
                fontWeight = if (last) FontWeight.ExtraBold else FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}

// ---------------------------------------------------------------------------------------------
// View options shared by the explorer and LinkFiles: list / grid / compact + sort order.
// ---------------------------------------------------------------------------------------------

val ViewModes = listOf("list" to "List", "grid" to "Grid", "compact" to "Compact")
val SortModes = listOf("name" to "Name", "date" to "Date", "size" to "Size", "type" to "Type")

@Composable
fun ViewOptionsRow(
    view: String,
    sort: String,
    onView: (String) -> Unit,
    onSort: (String) -> Unit,
    modifier: Modifier = Modifier,
    extra: (@Composable () -> Unit)? = null
) {
    var sortMenu by remember { mutableStateOf(false) }
    Row(
        modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        ViewModes.forEach { (key, label) ->
            ToolPill(selected = view == key, onClick = { onView(key) }, label = { Text(label) },
                leadingIcon = {
                    Icon(
                        when (key) { "grid" -> Icons.Rounded.GridView; "compact" -> Icons.Rounded.ViewCompact; else -> Icons.Rounded.ViewList },
                        null, Modifier.size(16.dp)
                    )
                })
        }
        androidx.compose.foundation.layout.Box {
            ToolPill(selected = false, onClick = { sortMenu = true },
                label = { Text("Sort: " + (SortModes.firstOrNull { it.first == sort }?.second ?: "Name")) })
            DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                SortModes.forEach { (key, label) ->
                    DropdownMenuItem(
                        text = { Text(label) },
                        leadingIcon = { if (sort == key) Icon(Icons.Rounded.Check, null, Modifier.size(18.dp)) },
                        onClick = { sortMenu = false; onSort(key) }
                    )
                }
            }
        }
        extra?.invoke()
    }
}

// ---------------------------------------------------------------------------------------------
// Floating paste bar: stays up while browsing until the user pastes or cancels.
// ---------------------------------------------------------------------------------------------

@Composable
fun FxPasteBar(
    count: Int,
    cut: Boolean,
    destination: String?,
    modifier: Modifier = Modifier,
    onCancel: () -> Unit,
    onPaste: () -> Unit
) {
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.inverseSurface, shadowElevation = 14.dp, modifier = modifier) {
        Row(Modifier.background(Brush.linearGradient(listOf(MaterialTheme.colorScheme.inverseSurface, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)))).padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                if (cut) Icons.Rounded.ContentCut else Icons.Rounded.ContentCopy, null,
                tint = MaterialTheme.colorScheme.inverseOnSurface, modifier = Modifier.size(18.dp)
            )
            Text(
                "  $count ${if (cut) "to move" else "to copy"}" +
                    if (destination != null) " · into $destination" else " · open a folder to paste",
                color = MaterialTheme.colorScheme.inverseOnSurface, fontSize = 13.sp, maxLines = 1,
                overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onCancel) { Text("Cancel", color = MaterialTheme.colorScheme.inverseOnSurface.copy(alpha = 0.7f)) }
            TextButton(onClick = onPaste, enabled = destination != null) {
                Text("Paste here", color = MaterialTheme.colorScheme.inversePrimary, fontWeight = FontWeight.Bold)
            }
        }
    }
}

/** Asked once per paste when names clash: skip, replace, or keep both. */
@Composable
fun ConflictDialog(names: List<String>, cut: Boolean, onDismiss: () -> Unit, onPick: (ConflictPolicy) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (names.size == 1) "\"${names[0]}\" already exists here" else "${names.size} items already exist here") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    names.take(6).joinToString("\n") { "• $it" } + if (names.size > 6) "\n• …and ${names.size - 6} more" else "",
                    fontSize = 13.sp
                )
                Text("What should happen to ${if (names.size == 1) "it" else "them"} while ${if (cut) "moving" else "copying"}?", fontSize = 13.sp)
            }
        },
        confirmButton = {
            Row {
                TextButton(onClick = { onPick(ConflictPolicy.SKIP) }) { Text("Skip") }
                TextButton(onClick = { onPick(ConflictPolicy.KEEP_BOTH) }) { Text("Keep both") }
                TextButton(onClick = { onPick(ConflictPolicy.REPLACE) }) { Text("Replace", color = MaterialTheme.colorScheme.error) }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel paste") } }
    )
}

/** Blocking progress while a paste runs: bytes, files and the current name. */
@Composable
fun TransferProgressDialog(label: String, progress: TransferProgress?) {
    AlertDialog(
        onDismissRequest = {},
        title = { Text(label) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val p = progress
                if (p == null || p.totalBytes <= 0L) LinearProgressIndicator(Modifier.fillMaxWidth())
                else LinearProgressIndicator(
                    progress = { (p.doneBytes.toFloat() / p.totalBytes).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth()
                )
                if (p != null) {
                    Text(
                        "${sizeText(p.doneBytes)} of ${sizeText(p.totalBytes)} · ${p.doneFiles}/${p.totalFiles} file(s)",
                        fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (p.current.isNotBlank()) Text(p.current, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        },
        confirmButton = {}
    )
}

/** True when [file] sits inside (or is) one of [dirs] — used to guard paste targets. */
fun isInsideAny(file: File, dirs: List<File>): Boolean {
    val p = try { file.canonicalPath } catch (e: Exception) { file.path }
    return dirs.any { d ->
        val dp = try { d.canonicalPath } catch (e: Exception) { d.path }
        p == dp || p.startsWith(dp + File.separator)
    }
}

// ---------------------------------------------------------------------------------------------
// Themed file art (MT Manager / ZArchiver class): coloured folders with type glyphs and
// badge-style file icons, all driven by the active FxTheme.
// ---------------------------------------------------------------------------------------------

private val fxDateFmt = SimpleDateFormat("yy-MM-dd HH:mm", Locale.US)

/** MT-style row date, e.g. "26-12-24 00:38". */
fun fxDate(ms: Long): String = fxDateFmt.format(Date(ms))

/** Icon + colour for a file by type (shared by rows, grid and previews). */
fun fxIconFor(f: File): Pair<ImageVector, Color> {
    if (f.isDirectory) return Icons.Rounded.Folder to Color(0xFFF2B705)
    return when (f.extension.lowercase()) {
        "jpg", "jpeg", "png", "gif", "webp", "bmp", "heic", "heif", "avif", "svg", "ico", "tiff", "tif" ->
            Icons.Rounded.Image to Color(0xFFF2A60D)
        "mp4", "mkv", "avi", "mov", "webm", "3gp", "3gpp", "ts", "m4v", "mpg", "mpeg", "wmv", "flv" ->
            Icons.Rounded.VideoFile to Color(0xFFD6336C)
        "mp3", "wav", "m4a", "aac", "ogg", "flac", "opus", "amr", "wma", "aiff", "mid", "midi" ->
            Icons.Rounded.AudioFile to Color(0xFF8259DC)
        "pdf" -> Icons.Rounded.PictureAsPdf to Color(0xFFE5484D)
        "doc", "docx", "odt", "rtf", "pages" -> Icons.Rounded.Description to Color(0xFF2F6BD6)
        "txt", "md", "markdown", "log", "ini", "cfg", "conf", "rule", "rules", "text" ->
            Icons.Rounded.Article to Color(0xFF5B7C99)
        "xls", "xlsx", "xlsm", "csv", "tsv", "ods", "numbers" -> Icons.Rounded.TableChart to Color(0xFF1E9E57)
        "ppt", "pptx", "odp" -> Icons.Rounded.Slideshow to Color(0xFFE8561A)
        "apk", "apks", "xapk", "apkm", "aab" -> Icons.Rounded.Android to Color(0xFF3DAA5C)
        "zip", "rar", "7z", "tar", "gz", "tgz", "bz2", "xz", "zst", "cab", "iso", "img", "dmg" ->
            Icons.Rounded.FolderZip to Color(0xFFD97706)
        "json", "json5", "jsonc" -> Icons.Rounded.DataObject to Color(0xFF0F766E)
        "xml", "html", "htm", "css", "scss", "less" -> Icons.Rounded.Code to Color(0xFFC2410C)
        "kt", "kts", "java", "js", "mjs", "tsx", "jsx", "py", "rb", "go", "rs", "php",
        "c", "h", "cpp", "hpp", "cs", "swift", "dart", "lua", "pl", "r" ->
            Icons.Rounded.Code to Color(0xFF6D28D9)
        "sh", "bash", "zsh", "bat", "cmd", "ps1" -> Icons.Rounded.Terminal to Color(0xFF334155)
        "gradle", "properties", "yaml", "yml", "toml", "env", "gitignore" ->
            Icons.Rounded.Settings to Color(0xFF475569)
        "epub", "mobi", "azw", "azw3", "fb2", "cbz", "cbr" -> Icons.Rounded.MenuBook to Color(0xFF0E7490)
        "ttf", "otf", "woff", "woff2", "eot" -> Icons.Rounded.FontDownload to Color(0xFF9333EA)
        "psd", "ai", "sketch", "fig", "xd", "xcf", "blend", "obj", "stl", "fbx", "glb", "gltf" ->
            Icons.Rounded.Brush to Color(0xFFDB2777)
        "db", "sqlite", "sqlite3", "sql", "mdb" -> Icons.Rounded.Storage to Color(0xFF0369A1)
        "keystore", "jks", "pem", "crt", "cer", "p12", "key" -> Icons.Rounded.VpnKey to Color(0xFFB45309)
        "srt", "vtt", "ass", "sub" -> Icons.Rounded.Notes to Color(0xFF0891B2)
        "torrent" -> Icons.Rounded.Download to Color(0xFF16A34A)
        "ics" -> Icons.Rounded.Schedule to Color(0xFF2563EB)
        "vcf" -> Icons.Rounded.AccountCircle to Color(0xFF0D9488)
        "exe", "msi", "dll", "deb", "rpm", "bin", "dat" -> Icons.Rounded.Extension to Color(0xFF64748B)
        else -> Icons.Rounded.InsertDriveFile to Color(0xFF64748B)
    }
}

/** The little glyph stamped on well-known folders, ZArchiver style; null for plain folders. */
fun fxFolderGlyph(name: String): ImageVector? = when (name.lowercase()) {
    "download", "downloads" -> Icons.Rounded.Download
    "dcim", "camera" -> Icons.Rounded.CameraAlt
    "pictures", "screenshots" -> Icons.Rounded.Image
    "music", "ringtones", "alarms" -> Icons.Rounded.MusicNote
    "movies", "video", "videos" -> Icons.Rounded.Movie
    "documents", "docs" -> Icons.Rounded.Work
    "android" -> Icons.Rounded.Android
    "notifications" -> Icons.Rounded.Notifications
    "podcasts", "audiobooks" -> Icons.Rounded.Headphones
    "backups", "backup" -> Icons.Rounded.Backup
    else -> null
}

/** A folder drawn in the theme's folder style: classic tabbed folder, tile, outline, gradient… */
@Composable
fun FxFolderShape(theme: FxTheme, size: Dp, glyph: ImageVector? = null, modifier: Modifier = Modifier) {
    // Classic amber folder like a traditional file manager, in every theme.
    val folder = Color(0xFFF5A623)
    val mark = glyph ?: Icons.Rounded.Folder
    when (theme.folderStyle) {
        FxFolderStyle.CLASSIC, FxFolderStyle.GRADIENT -> Box(modifier.size(size)) {
            // tab
            Box(
                Modifier.align(Alignment.TopStart).width(size * 0.48f).height(size * 0.30f)
                    .clip(RoundedCornerShape(topStart = size * 0.10f, topEnd = size * 0.10f))
                    .background(mix(folder, Color.Black, 0.16f))
            )
            // body
            Box(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(size * 0.80f)
                    .clip(RoundedCornerShape(size * 0.10f))
                    .then(
                        if (theme.folderStyle == FxFolderStyle.GRADIENT)
                            Modifier.background(Brush.linearGradient(listOf(mix(folder, Color.White, 0.38f), folder)))
                        else Modifier.background(folder)
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (glyph != null) Icon(glyph, null, Modifier.size(size * 0.44f), tint = Color.White.copy(alpha = 0.92f))
                // gloss highlight along the top edge of the folder body
                Box(Modifier.align(Alignment.TopCenter).fillMaxWidth().height(size * 0.16f)
                    .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.28f), Color.Transparent))))
            }
        }
        FxFolderStyle.ROUNDED, FxFolderStyle.SQUARE -> {
            val corner = if (theme.folderStyle == FxFolderStyle.ROUNDED) size * 0.30f else size * 0.08f
            Box(
                modifier.size(size).clip(RoundedCornerShape(corner)).background(folder),
                contentAlignment = Alignment.Center
            ) { Icon(mark, null, Modifier.size(size * 0.56f), tint = Color.White) }
        }
        FxFolderStyle.TILE -> Box(
            modifier.size(size).clip(RoundedCornerShape(size * 0.30f)).background(folder.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) { Icon(mark, null, Modifier.size(size * 0.58f), tint = folder) }
        FxFolderStyle.OUTLINE -> Box(
            modifier.size(size).clip(RoundedCornerShape(size * 0.26f))
                .border(1.5.dp, folder, RoundedCornerShape(size * 0.26f)),
            contentAlignment = Alignment.Center
        ) { Icon(mark, null, Modifier.size(size * 0.56f), tint = folder) }
    }
}

/**
 * The one fixed icon container every explorer art type lives in: exactly
 * [size] square, clipped to a rounded rect, artwork padded inside it.
 * Folders, document pages, photo thumbnails and real APK launcher icons
 * all share it, so nothing renders bigger than its row/grid cell, spills
 * outside its borders, or looks a different visual size from its neighbours.
 */
@Composable
private fun FxIconContainer(size: Dp, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier.size(size).clip(RoundedCornerShape(size * 0.20f)),
        contentAlignment = Alignment.Center
    ) { content() }
}

/** A real folder's art: the user's chosen pack icon wins, else the themed folder + glyph.
 *  An installed app's own data/media/obb folder shows that app's launcher icon instead. */
@Composable
fun FxFolderArt(theme: FxTheme, prefs: Prefs, file: File, size: Dp, modifier: Modifier = Modifier) {
    FxIconContainer(size, modifier) {
        if (FolderIconStore.get(prefs, file.path) != null) {
            // Pack icons can be scaled up by the item-look setting; the
            // container clip keeps them inside the fixed box regardless.
            FxFolderIcon(prefs, file.path, size * 0.94f)
            return@FxIconContainer
        }
        val pkg = remember(file.path) { ApkIcons.packageOfFolder(file) }
        if (pkg != null) {
            val ctx = LocalContext.current
            val icon by produceState(ApkIcons.cachedPackage(pkg), pkg) {
                if (value == null) value = withContext(Dispatchers.IO) { ApkIcons.loadPackage(ctx, pkg) }
            }
            val loaded = icon
            if (loaded != null) {
                Image(
                    loaded, file.name,
                    Modifier.size(size * 0.92f).clip(RoundedCornerShape(size * 0.18f)),
                    contentScale = ContentScale.Fit
                )
                return@FxIconContainer
            }
        }
        FxFolderShape(theme, size * 0.94f, fxFolderGlyph(file.name))
    }
}

/**
 * A file's art, genuine first, drawn last — always inside the same fixed
 * [size] container so rows and grid cells line up whatever the type:
 *
 *  1. APK / split bundle: the app's own launcher icon ([ApkIcons]);
 *  2. photo / video / audio cover / PDF first page: a real thumbnail of
 *     the file itself ([FxArtwork.loadPreview]);
 *  3. anything else: the real icon of the app Android opens the type with
 *     ([FxArtwork.loadAssociated]), with a small extension pill so the
 *     type still reads at a glance;
 *  4. while those load, or when Android has no handler: the layered drawn
 *     type artwork ([FxTypeArt]).
 *
 * Bitmaps come from byte-bounded LRU caches and decode on IO, so scrolling
 * never decodes on the main thread and a seen file is instant.
 */
@Composable
fun FxFileArt(theme: FxTheme, file: File, size: Dp, modifier: Modifier = Modifier) {
    val ext = file.extension.lowercase()
    val ctx = LocalContext.current
    if (ApkIcons.isAppFile(file)) {
        val appIcon by produceState(
            ApkIcons.cached(file), file.path, file.length(), file.lastModified()
        ) {
            if (value == null) value = withContext(Dispatchers.IO) { ApkIcons.load(ctx, file) }
        }
        val loaded = appIcon
        if (loaded != null) {
            // ApkIcons already cropped the adaptive icon to its launcher
            // mask, so the artwork is full-size here, not shrunk in canvas.
            FxIconContainer(size, modifier) {
                Box(Modifier.size(size * 0.92f)) {
                    Image(
                        loaded, file.name,
                        Modifier.fillMaxSize().clip(RoundedCornerShape(size * 0.18f)),
                        contentScale = ContentScale.Fit
                    )
                    // Bundles get a pill so .apks/.xapk/.zip-of-apk does not
                    // read as a plain installable .apk.
                    if (ext != "apk") FxExtPill(ext, size, Modifier.align(Alignment.BottomEnd))
                }
            }
            return
        }
        if (ext == "apk" || ext in setOf("apks", "xapk", "apkm", "aab")) {
            FxTypeArt(file, size, modifier)
            return
        }
        // A plain .zip that turned out not to be an app bundle falls
        // through to the associated-app / archive artwork below.
    }
    val preview = FxArtwork.previewOf(file)
    if (preview != FxArtwork.Preview.NONE) {
        val thumb by produceState(
            FxArtwork.cached(file), file.path, file.length(), file.lastModified()
        ) {
            if (value == null) value = withContext(Dispatchers.IO) { FxArtwork.loadPreview(file) }
        }
        val loaded = thumb
        if (loaded != null) {
            FxIconContainer(size, modifier) {
                Box(
                    Modifier.size(size * 0.92f)
                        .shadow(2.dp, RoundedCornerShape(size * 0.16f))
                        .clip(RoundedCornerShape(size * 0.16f))
                        .background(Color.White)
                        .border(0.7.dp, Color(0xFFD8DEE6), RoundedCornerShape(size * 0.16f))
                ) {
                    Image(
                        loaded, file.name, Modifier.fillMaxSize(),
                        // PDF pages keep their aspect on white; photos,
                        // frames and covers fill the square.
                        contentScale = if (preview == FxArtwork.Preview.PDF) ContentScale.Fit
                            else ContentScale.Crop
                    )
                    when (preview) {
                        FxArtwork.Preview.VIDEO -> Box(
                            Modifier.align(Alignment.BottomEnd).padding(size * 0.045f)
                                .size(size * 0.30f).clip(RoundedCornerShape(50))
                                .background(Color.Black.copy(alpha = 0.55f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.PlayArrow, null,
                                Modifier.size(size * 0.20f), tint = Color.White
                            )
                        }
                        FxArtwork.Preview.AUDIO ->
                            FxExtPill(ext, size, Modifier.align(Alignment.BottomEnd))
                        FxArtwork.Preview.PDF ->
                            FxExtPill(ext, size, Modifier.align(Alignment.BottomEnd))
                        else -> Unit
                    }
                }
            }
            return
        }
        FxTypeArt(file, size, modifier)
        return
    }
    val associated by produceState(FxArtwork.cachedAssociated(ext), ext) {
        if (value == null) value = withContext(Dispatchers.IO) { FxArtwork.loadAssociated(ctx, ext) }
    }
    val handlerIcon = associated
    if (handlerIcon != null) {
        FxIconContainer(size, modifier) {
            Box(Modifier.size(size * 0.92f)) {
                Image(
                    handlerIcon, file.name,
                    Modifier.fillMaxSize().clip(RoundedCornerShape(size * 0.18f)),
                    contentScale = ContentScale.Fit
                )
                FxExtPill(ext, size, Modifier.align(Alignment.BottomEnd))
            }
        }
        return
    }
    FxTypeArt(file, size, modifier)
}

/** Tiny extension pill stamped on real icons/thumbnails, inside the slot. */
@Composable
private fun FxExtPill(ext: String, size: Dp, modifier: Modifier = Modifier) {
    val label = when (ext) {
        "" -> "FILE"
        "jpeg" -> "JPG"
        else -> ext.uppercase().take(4)
    }
    val density = LocalDensity.current
    val labelSize = with(density) { (size * if (label.length >= 4) 0.135f else 0.150f).toSp() }
    val (_, color) = fxIconFor(File("x.$ext"))
    Box(
        modifier.padding(size * 0.02f)
            .clip(RoundedCornerShape(size * 0.09f))
            .background(
                Brush.horizontalGradient(listOf(color, mix(color, Color.Black, 0.25f)))
            )
            .border(0.7.dp, Color.White.copy(alpha = 0.85f), RoundedCornerShape(size * 0.09f))
            .padding(horizontal = size * 0.055f, vertical = size * 0.018f)
    ) {
        Text(
            label, color = Color.White, fontWeight = FontWeight.ExtraBold,
            fontSize = labelSize, lineHeight = labelSize, maxLines = 1, softWrap = false
        )
    }
}

/**
 * Drawn type artwork when no genuine icon/thumbnail exists: a layered
 * document — soft shadow, tinted back sheet, gradient front page with a
 * folded corner and coloured spine, a type motif (zipper, spreadsheet
 * grid, waveform, film strip, code brackets, ruled lines…), the type
 * glyph in a halo, and a glossy label band naming the extension.
 * Everything is drawn proportionally inside the fixed container, so it
 * is contained and identically sized at row, compact and grid sizes.
 */
@Composable
private fun FxTypeArt(file: File, size: Dp, modifier: Modifier = Modifier) {
    val (icon, color) = fxIconFor(file)
    val ext = file.extension.lowercase()
    val label = when (ext) {
        "" -> "FILE"
        "jpeg" -> "JPG"
        else -> ext.uppercase().take(4)
    }
    val density = LocalDensity.current
    // Label size derived in dp (converted through density) so a large
    // system font scale can never clip the band.
    val labelSize = with(density) { (size * if (label.length >= 4) 0.150f else 0.170f).toSp() }
    val bracket = when (ext) {
        "json", "json5", "jsonc" -> "{ }"
        "xml", "html", "htm", "css", "scss", "less" -> "</>"
        else -> null
    }
    val motifOnly = bracket != null || ext in setOf(
        "zip", "rar", "7z", "tar", "gz", "tgz", "bz2", "xz", "zst", "cab", "iso", "img", "dmg"
    )
    FxIconContainer(size, modifier) {
        Box(Modifier.size(size)) {
            Canvas(Modifier.fillMaxSize()) {
                val s = this.size.minDimension
                val pageW = s * 0.68f
                val pageH = s * 0.90f
                val x = (s - pageW) / 2f
                val y = s * 0.05f
                val r = s * 0.07f
                val fold = s * 0.20f
                val bandH = s * 0.27f
                val bandTop = y + pageH - bandH
                val dark = mix(color, Color.Black, 0.22f)
                val pale = mix(color, Color.White, 0.86f)

                // Soft shadow: a few expanding translucent layers.
                for (i in 3 downTo 1) {
                    drawRoundRect(
                        Color.Black.copy(alpha = 0.05f * i),
                        topLeft = Offset(x - s * 0.012f * i, y + s * 0.022f * i),
                        size = Size(pageW + s * 0.024f * i, pageH),
                        cornerRadius = CornerRadius(r, r)
                    )
                }
                // Back sheet, tinted and tilted behind the front page.
                rotate(degrees = -6f, pivot = Offset(s / 2f, s / 2f)) {
                    drawRoundRect(
                        Brush.verticalGradient(
                            listOf(mix(color, Color.White, 0.45f), mix(color, Color.White, 0.18f))
                        ),
                        topLeft = Offset(x + s * 0.045f, y + s * 0.012f),
                        size = Size(pageW, pageH),
                        cornerRadius = CornerRadius(r, r)
                    )
                }
                // Front page with the top-right corner cut for the fold.
                val page = Path().apply {
                    moveTo(x + r, y)
                    lineTo(x + pageW - fold, y)
                    lineTo(x + pageW, y + fold)
                    lineTo(x + pageW, y + pageH - r)
                    quadraticBezierTo(x + pageW, y + pageH, x + pageW - r, y + pageH)
                    lineTo(x + r, y + pageH)
                    quadraticBezierTo(x, y + pageH, x, y + pageH - r)
                    lineTo(x, y + r)
                    quadraticBezierTo(x, y, x + r, y)
                    close()
                }
                drawPath(
                    page,
                    Brush.verticalGradient(listOf(Color.White, pale))
                )
                // Coloured spine down the left edge, clipped to the page.
                val spine = Path().apply {
                    moveTo(x, y + r)
                    quadraticBezierTo(x, y, x + r, y)
                    lineTo(x + s * 0.055f, y)
                    lineTo(x + s * 0.055f, y + pageH)
                    lineTo(x + r, y + pageH)
                    quadraticBezierTo(x, y + pageH, x, y + pageH - r)
                    close()
                }
                drawPath(spine, Brush.verticalGradient(listOf(color, dark)))
                // Diagonal gloss.
                val gloss = Path().apply {
                    moveTo(x + pageW * 0.18f, y)
                    lineTo(x + pageW * 0.52f, y)
                    lineTo(x + pageW * 0.20f, bandTop)
                    lineTo(x + s * 0.055f, bandTop)
                    close()
                }
                drawPath(gloss, Color.White.copy(alpha = 0.20f))
                // Folded corner flap + crease.
                val flap = Path().apply {
                    moveTo(x + pageW - fold, y)
                    lineTo(x + pageW, y + fold)
                    lineTo(x + pageW - fold, y + fold)
                    close()
                }
                drawPath(
                    flap,
                    Brush.linearGradient(
                        listOf(mix(color, Color.White, 0.55f), mix(color, Color.White, 0.25f)),
                        start = Offset(x + pageW - fold, y),
                        end = Offset(x + pageW, y + fold)
                    )
                )
                drawLine(
                    mix(color, Color.Black, 0.10f).copy(alpha = 0.35f),
                    Offset(x + pageW - fold, y), Offset(x + pageW, y + fold),
                    strokeWidth = s * 0.012f
                )
                // Halo behind the glyph / motif.
                if (!motifOnly) drawCircle(
                    mix(color, Color.White, 0.78f),
                    radius = s * 0.205f,
                    center = Offset(s / 2f + s * 0.02f, y + pageH * 0.34f)
                )

                // ---- type motif between glyph and label band ----
                val ink = color.copy(alpha = 0.42f)
                val mx = x + pageW * 0.22f
                val mw = pageW * 0.62f
                val my = bandTop - s * 0.155f
                when (ext) {
                    "xls", "xlsx", "xlsm", "csv", "tsv", "ods", "numbers" -> {
                        // Spreadsheet grid with a filled header row.
                        val gh = s * 0.13f
                        drawRect(color.copy(alpha = 0.55f), Offset(mx, my), Size(mw, gh / 3f))
                        for (i in 0..3) drawLine(
                            ink, Offset(mx + mw * i / 3f, my), Offset(mx + mw * i / 3f, my + gh),
                            strokeWidth = s * 0.010f
                        )
                        for (i in 0..3) drawLine(
                            ink, Offset(mx, my + gh * i / 3f), Offset(mx + mw, my + gh * i / 3f),
                            strokeWidth = s * 0.010f
                        )
                    }
                    "ppt", "pptx", "odp" -> {
                        // Rising chart bars on a baseline.
                        val heights = listOf(0.05f, 0.09f, 0.13f)
                        heights.forEachIndexed { i, h ->
                            drawRoundRect(
                                color.copy(alpha = 0.45f + i * 0.18f),
                                topLeft = Offset(mx + mw * (0.08f + i * 0.32f), my + s * 0.13f - s * h),
                                size = Size(mw * 0.20f, s * h),
                                cornerRadius = CornerRadius(s * 0.012f, s * 0.012f)
                            )
                        }
                        drawLine(ink, Offset(mx, my + s * 0.13f), Offset(mx + mw, my + s * 0.13f),
                            strokeWidth = s * 0.012f)
                    }
                    "zip", "rar", "7z", "tar", "gz", "tgz", "bz2", "xz", "zst", "cab",
                    "iso", "img", "dmg" -> {
                        // Archive zipper: teeth down the page + pull tab.
                        val zx = s / 2f + s * 0.02f
                        var zy = y + s * 0.06f
                        while (zy < bandTop - s * 0.05f) {
                            drawRoundRect(
                                dark.copy(alpha = 0.75f),
                                topLeft = Offset(zx - s * 0.055f, zy),
                                size = Size(s * 0.045f, s * 0.028f),
                                cornerRadius = CornerRadius(s * 0.008f, s * 0.008f)
                            )
                            drawRoundRect(
                                dark.copy(alpha = 0.75f),
                                topLeft = Offset(zx + s * 0.010f, zy + s * 0.020f),
                                size = Size(s * 0.045f, s * 0.028f),
                                cornerRadius = CornerRadius(s * 0.008f, s * 0.008f)
                            )
                            zy += s * 0.052f
                        }
                        drawRoundRect(
                            Brush.verticalGradient(listOf(color, dark)),
                            topLeft = Offset(zx - s * 0.045f, bandTop - s * 0.16f),
                            size = Size(s * 0.09f, s * 0.13f),
                            cornerRadius = CornerRadius(s * 0.03f, s * 0.03f)
                        )
                        drawCircle(
                            Color.White.copy(alpha = 0.9f), radius = s * 0.020f,
                            center = Offset(zx, bandTop - s * 0.115f)
                        )
                    }
                    "mp3", "wav", "m4a", "aac", "ogg", "flac", "opus", "amr", "wma",
                    "aiff", "mid", "midi" -> {
                        // Waveform bars.
                        val bars = listOf(0.04f, 0.09f, 0.13f, 0.07f, 0.11f, 0.05f, 0.08f)
                        bars.forEachIndexed { i, h ->
                            drawRoundRect(
                                color.copy(alpha = 0.55f),
                                topLeft = Offset(
                                    mx + mw * i / bars.size + s * 0.008f,
                                    my + s * 0.065f - s * h / 2f
                                ),
                                size = Size(s * 0.026f, s * h),
                                cornerRadius = CornerRadius(s * 0.013f, s * 0.013f)
                            )
                        }
                    }
                    "mp4", "mkv", "avi", "mov", "webm", "3gp", "3gpp", "ts", "m4v",
                    "mpg", "mpeg", "wmv", "flv" -> {
                        // Film-strip sprocket holes either side of the glyph.
                        for (i in 0..2) {
                            val hy = y + pageH * (0.16f + i * 0.17f)
                            drawRoundRect(
                                ink, Offset(x + pageW * 0.13f, hy),
                                Size(s * 0.035f, s * 0.05f),
                                CornerRadius(s * 0.01f, s * 0.01f)
                            )
                            drawRoundRect(
                                ink, Offset(x + pageW * 0.82f, hy),
                                Size(s * 0.035f, s * 0.05f),
                                CornerRadius(s * 0.01f, s * 0.01f)
                            )
                        }
                    }
                    "jpg", "jpeg", "png", "gif", "webp", "bmp", "heic", "heif", "avif",
                    "svg", "ico", "tiff", "tif" -> {
                        // Sun + hills under the glyph.
                        drawCircle(
                            Color(0xFFF2B705).copy(alpha = 0.85f), radius = s * 0.035f,
                            center = Offset(mx + mw * 0.78f, my + s * 0.01f)
                        )
                        val hills = Path().apply {
                            moveTo(mx, my + s * 0.13f)
                            lineTo(mx + mw * 0.34f, my + s * 0.03f)
                            lineTo(mx + mw * 0.58f, my + s * 0.09f)
                            lineTo(mx + mw * 0.78f, my + s * 0.045f)
                            lineTo(mx + mw, my + s * 0.13f)
                            close()
                        }
                        drawPath(hills, color.copy(alpha = 0.45f))
                    }
                    else -> {
                        // Ruled text lines for documents/code/generic.
                        val widths = listOf(1f, 0.82f, 0.92f, 0.55f)
                        widths.forEachIndexed { i, w ->
                            drawRoundRect(
                                ink,
                                topLeft = Offset(mx, my - s * 0.01f + i * s * 0.045f),
                                size = Size(mw * w, s * 0.020f),
                                cornerRadius = CornerRadius(s * 0.01f, s * 0.01f)
                            )
                        }
                    }
                }

                // Label band with rounded bottom corners + gloss line.
                val band = Path().apply {
                    moveTo(x, bandTop)
                    lineTo(x + pageW, bandTop)
                    lineTo(x + pageW, y + pageH - r)
                    quadraticBezierTo(x + pageW, y + pageH, x + pageW - r, y + pageH)
                    lineTo(x + r, y + pageH)
                    quadraticBezierTo(x, y + pageH, x, y + pageH - r)
                    close()
                }
                drawPath(band, Brush.horizontalGradient(listOf(color, dark)))
                drawLine(
                    Color.White.copy(alpha = 0.35f),
                    Offset(x + s * 0.02f, bandTop + s * 0.012f),
                    Offset(x + pageW - s * 0.02f, bandTop + s * 0.012f),
                    strokeWidth = s * 0.010f
                )
                // Page outline last so every layer stays crisp.
                drawPath(
                    page, mix(color, Color.Black, 0.18f).copy(alpha = 0.45f),
                    style = Stroke(width = s * 0.012f)
                )
            }
            if (bracket != null) {
                val bracketSize = with(density) { (size * 0.30f).toSp() }
                Text(
                    bracket, color = mix(color, Color.Black, 0.12f),
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = bracketSize, lineHeight = bracketSize,
                    maxLines = 1, softWrap = false,
                    modifier = Modifier.align(Alignment.Center)
                        .offset(x = size * 0.02f, y = -size * 0.155f)
                )
            } else if (!motifOnly) {
                Icon(
                    icon, null,
                    Modifier.align(Alignment.Center)
                        .offset(x = size * 0.02f, y = -size * 0.16f)
                        .size(size * 0.34f),
                    tint = mix(color, Color.Black, 0.10f)
                )
            }
            Box(
                Modifier.align(Alignment.BottomCenter)
                    .offset(y = -size * 0.05f)
                    .width(size * 0.68f).height(size * 0.27f),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    label, color = Color.White, fontWeight = FontWeight.ExtraBold,
                    fontSize = labelSize, lineHeight = labelSize,
                    maxLines = 1, softWrap = false
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Explorer chrome. One surface language for the whole screen, all from the active FxTheme:
// the header colour carries the top bar, the path pill and the bottom toolbar; the accent
// marks the current crumb, chip and action; the list sits on the theme background. No app
// Material colours leak in, so all 256 themes restyle every bar together.
// ---------------------------------------------------------------------------------------------

/** The header surface shared by the top bar, path bar and bottom toolbar. */
fun fxChromeBrush(theme: FxTheme): Brush =
    Brush.horizontalGradient(listOf(theme.header, mix(theme.header, theme.accent, 0.28f)))

/**
 * Slim top bar for the surfaces without a path (Basic home, library kinds, the
 * access gate): back, title + subtitle on ONE ellipsized line, explorer themes,
 * Basic/Advanced. Inside a folder the screen merges title/breadcrumb/places/
 * search/overflow into a single chrome bar instead (see ExplorerScreen).
 */
@Composable
fun FxTopBar(
    theme: FxTheme, title: String, subtitle: String, mode: String,
    onBack: () -> Unit, onMode: (String) -> Unit, onThemes: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth().padding(start = 2.dp, end = 8.dp, top = 3.dp, bottom = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack, modifier = Modifier.size(34.dp)) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", Modifier.size(20.dp), tint = theme.onHeader)
        }
        Text(
            buildAnnotatedString {
                append(title)
                if (subtitle.isNotBlank()) withStyle(
                    SpanStyle(fontSize = 11.sp, fontWeight = FontWeight.Normal,
                        color = theme.onHeader.copy(alpha = 0.72f))
                ) { append("  ·  $subtitle") }
            },
            fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, color = theme.onHeader,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(end = 4.dp)
        )
        IconButton(onClick = onThemes, modifier = Modifier.size(34.dp)) {
            Icon(Icons.Rounded.Palette, "Explorer themes", Modifier.size(19.dp), tint = theme.onHeader)
        }
        FxModeToggle(theme, mode, onChrome = true, onMode = onMode)
    }
}

/**
 * Basic/Advanced segmented toggle. [onChrome] for the dark header surface;
 * otherwise it sits on the list background in the slim toolbar row (folder view,
 * where the header bar is given over to the breadcrumb).
 */
@Composable
fun FxModeToggle(theme: FxTheme, mode: String, onChrome: Boolean, onMode: (String) -> Unit) {
    Row(
        Modifier.clip(RoundedCornerShape(50))
            .background(if (onChrome) theme.onHeader.copy(alpha = 0.14f) else theme.surface)
            .then(
                if (onChrome) Modifier
                else Modifier.border(1.dp, theme.subText.copy(alpha = 0.28f), RoundedCornerShape(50))
            )
            .padding(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        listOf("basic" to "Basic", "advanced" to "Advanced").forEach { (key, label) ->
            Text(
                label,
                Modifier.clip(RoundedCornerShape(50))
                    .background(if (mode == key) theme.accent else Color.Transparent)
                    .clickable { onMode(key) }
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                color = when {
                    mode == key -> theme.onAccent
                    onChrome -> theme.onHeader.copy(alpha = 0.85f)
                    else -> theme.text
                },
                fontSize = 11.5.sp,
                fontWeight = if (mode == key) FontWeight.ExtraBold else FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}

/** One 34dp icon button on the chrome header surface (up / places / search). */
@Composable
fun FxChromeButton(
    theme: FxTheme, icon: ImageVector, description: String,
    active: Boolean = false, onClick: () -> Unit
) {
    Box(
        Modifier.size(34.dp).clip(RoundedCornerShape(11.dp))
            .background(if (active) theme.accent else theme.onHeader.copy(alpha = 0.12f))
            .clickable(onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, null, Modifier.size(18.dp),
            tint = if (active) theme.onAccent else theme.onHeader)
    }
}

/** One chip in the single toolbar row (places, tabs, view, sort, filters). */
@Composable
fun FxChip(
    theme: FxTheme, selected: Boolean, label: String,
    icon: ImageVector? = null, onClick: () -> Unit
) {
    Row(
        // heightIn, not height: at large font scales the chip grows with its
        // label instead of clipping it.
        Modifier.heightIn(min = 30.dp).clip(RoundedCornerShape(50))
            .background(if (selected) theme.accent else theme.surface)
            .border(
                1.dp,
                if (selected) theme.accent else theme.subText.copy(alpha = 0.28f),
                RoundedCornerShape(50)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (icon != null) Icon(icon, null, Modifier.size(14.dp),
            tint = if (selected) theme.onAccent else theme.accent)
        Text(label, fontSize = 12.sp, maxLines = 1,
            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
            color = if (selected) theme.onAccent else theme.text)
    }
}

/** Hairline between chip groups in the toolbar row. */
@Composable
fun FxChipDivider(theme: FxTheme) {
    Box(Modifier.width(1.dp).height(16.dp).background(theme.subText.copy(alpha = 0.30f)))
}

/**
 * One dual pane's single-line header on the shared chrome surface: folder name
 * + full path on one ellipsized line (the name survives, the path tail gives
 * way), folder/file counts as icon+number, and a dot marking the active pane
 * (full-strength ink + accent underline; the inactive pane is dimmed). Tapping
 * focuses the pane. Disk usage rides in the accessibility description and the
 * Basic-home storage card, not this line.
 */
@Composable
fun FxPaneHeader(
    theme: FxTheme, path: String, folders: Int?, files: Int?, diskText: String?,
    active: Boolean, dual: Boolean, onFocus: () -> Unit
) {
    val ink = theme.onHeader.copy(alpha = if (active || !dual) 1f else 0.55f)
    val name = when {
        path == "/storage/emulated/0" -> "Internal"
        path == "/" -> "Root"
        else -> File(path).name.ifBlank { "Internal" }
    }
    Row(
        Modifier.fillMaxWidth().background(fxChromeBrush(theme))
            .clickable { onFocus() }
            .semantics {
                contentDescription = buildString {
                    append("$name, $path, ${folders ?: 0} folders, ${files ?: 0} files")
                    if (diskText != null) append(", disk $diskText")
                    if (dual) append(if (active) ", active pane" else ", tap to focus this pane")
                }
            }
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(Icons.Rounded.FolderOpen, null, Modifier.size(15.dp), tint = ink)
        Text(
            buildAnnotatedString {
                append(name)
                withStyle(
                    SpanStyle(fontSize = 10.sp, fontWeight = FontWeight.Normal,
                        color = ink.copy(alpha = 0.68f))
                ) { append("  $path") }
            },
            color = ink, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Icon(Icons.Rounded.Folder, null, Modifier.size(12.dp), tint = ink.copy(alpha = 0.80f))
        Text("${folders ?: "…"}", color = ink.copy(alpha = 0.85f), fontSize = 10.5.sp, maxLines = 1)
        Icon(Icons.Rounded.InsertDriveFile, null, Modifier.size(12.dp), tint = ink.copy(alpha = 0.80f))
        Text("${files ?: "…"}", color = ink.copy(alpha = 0.85f), fontSize = 10.5.sp, maxLines = 1)
        if (dual) Box(
            Modifier.size(width = 20.dp, height = 16.dp).clip(RoundedCornerShape(50))
                .background(if (active) theme.accent else theme.onHeader.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Box(
                Modifier.size(6.dp).clip(RoundedCornerShape(50))
                    .background(if (active) theme.onAccent else ink)
            )
        }
    }
    if (dual) Box(
        Modifier.fillMaxWidth().height(2.5.dp)
            .background(if (active) theme.accent else theme.header.copy(alpha = 0.35f))
    )
}

/**
 * Bottom toolbar on the same chrome surface as the header: back · forward · new ·
 * dual/swap · up · more. Fixed height with equal-width buttons, so every label is
 * always fully visible; the caller insets it above the system navigation bar.
 */
@Composable
fun FxBottomBar(
    theme: FxTheme, canBack: Boolean, canForward: Boolean, dual: Boolean,
    onBack: () -> Unit, onForward: () -> Unit, onAdd: () -> Unit,
    onSwap: () -> Unit, onUp: () -> Unit, onMore: () -> Unit,
    addMenu: @Composable () -> Unit = {},
    moreMenu: @Composable () -> Unit = {}
) {
    Column(Modifier.fillMaxWidth().background(fxChromeBrush(theme))) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(theme.onHeader.copy(alpha = 0.16f)))
        Row(
            Modifier.fillMaxWidth().height(66.dp).padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FxBarButton(theme, Icons.AutoMirrored.Rounded.ArrowBack, "Back", canBack, Modifier.weight(1f), onBack)
            FxBarButton(theme, Icons.AutoMirrored.Rounded.ArrowForward, "Forward", canForward, Modifier.weight(1f), onForward)
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Column(
                    Modifier.clip(RoundedCornerShape(16.dp)).clickable(onClick = onAdd)
                        .padding(horizontal = 6.dp, vertical = 3.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        Modifier.size(38.dp).shadow(6.dp, RoundedCornerShape(13.dp))
                            .clip(RoundedCornerShape(13.dp))
                            .background(Brush.linearGradient(listOf(theme.accent, mix(theme.accent, theme.header, 0.35f)))),
                        contentAlignment = Alignment.Center
                    ) { Icon(Icons.Rounded.Add, "New", Modifier.size(23.dp), tint = theme.onAccent) }
                    Text("New", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = theme.onHeader,
                        maxLines = 1, modifier = Modifier.padding(top = 2.dp))
                }
                addMenu()
            }
            FxBarButton(theme, Icons.Rounded.SwapHoriz, if (dual) "Swap" else "Dual", true, Modifier.weight(1f), onSwap)
            FxBarButton(theme, Icons.Rounded.ArrowUpward, "Up", true, Modifier.weight(1f), onUp)
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                FxBarButton(theme, Icons.Rounded.MoreVert, "More", true, Modifier.fillMaxWidth(), onMore)
                moreMenu()
            }
        }
    }
}

@Composable
private fun FxBarButton(
    theme: FxTheme, icon: ImageVector, label: String, enabled: Boolean,
    modifier: Modifier, onClick: () -> Unit
) {
    val ink = theme.onHeader.copy(alpha = if (enabled) 1f else 0.38f)
    Column(
        modifier.clip(RoundedCornerShape(14.dp))
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, label, Modifier.size(22.dp), tint = ink)
        Text(label, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold,
            color = ink.copy(alpha = if (enabled) 0.82f else 0.38f),
            maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 2.dp))
    }
}
// ---------------------------------------------------------------------------------------------
// MT Manager chrome: per-pane header (path + folders/files/disk) and the bottom action toolbar.
// ---------------------------------------------------------------------------------------------
