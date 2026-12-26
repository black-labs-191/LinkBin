package com.blacklabs.linkbin.ui.explorer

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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
import coil.compose.AsyncImage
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
    Row(
        modifier.horizontalScroll(rememberScrollState()),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(1.dp)
    ) {
        crumbs.forEachIndexed { i, (label, target) ->
            val last = i == crumbs.lastIndex
            if (i > 0) Icon(Icons.Rounded.ChevronRight, null, Modifier.size(14.dp), tint = ink.copy(alpha = 0.45f))
            Text(
                label,
                Modifier.clip(RoundedCornerShape(9.dp))
                    .background(
                        when {
                            theme != null && last -> theme.accent
                            last -> MaterialTheme.colorScheme.primaryContainer
                            else -> Color.Transparent
                        }
                    )
                    .clickable { onJump(target) }
                    .padding(horizontal = 8.dp, vertical = 5.dp),
                fontSize = 13.sp,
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
        "jpg", "jpeg", "png", "gif", "webp", "bmp", "heic" -> Icons.Rounded.Image to Color(0xFFF2A60D)
        "mp4", "mkv", "avi", "mov", "webm", "3gp" -> Icons.Rounded.VideoFile to Color(0xFFD6336C)
        "mp3", "wav", "m4a", "aac", "ogg", "flac", "opus" -> Icons.Rounded.AudioFile to Color(0xFF8259DC)
        "pdf" -> Icons.Rounded.PictureAsPdf to Color(0xFFE5484D)
        "doc", "docx", "txt", "md", "rtf", "odt" -> Icons.Rounded.Description to Color(0xFF2F6BD6)
        "xls", "xlsx", "csv", "ods" -> Icons.Rounded.TableChart to Color(0xFF2E9E5B)
        "ppt", "pptx" -> Icons.Rounded.Slideshow to Color(0xFFE8561A)
        "apk", "apks", "xapk", "apkm" -> Icons.Rounded.Android to Color(0xFF3DAA5C)
        "zip", "rar", "7z", "tar", "gz", "bz2", "xz" -> Icons.Rounded.FolderZip to Color(0xFFE8561A)
        "kt", "java", "xml", "json", "js", "html", "css", "py", "sh", "c", "cpp" -> Icons.Rounded.Code to Color(0xFF475569)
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

/** A real folder's art: the user's chosen pack icon wins, else the themed folder + glyph.
 *  An installed app's own data/media/obb folder shows that app's launcher icon instead. */
@Composable
fun FxFolderArt(theme: FxTheme, prefs: Prefs, file: File, size: Dp, modifier: Modifier = Modifier) {
    if (FolderIconStore.get(prefs, file.path) != null) {
        FxFolderIcon(prefs, file.path, size, modifier)
        return
    }
    val pkg = remember(file.path) { ApkIcons.packageOfFolder(file) }
    if (pkg != null) {
        val ctx = LocalContext.current
        val icon by produceState(ApkIcons.cachedPackage(pkg), pkg) {
            if (value == null) value = withContext(Dispatchers.IO) { ApkIcons.loadPackage(ctx, pkg) }
        }
        val loaded = icon
        if (loaded != null) {
            Image(loaded, file.name, modifier.size(size), contentScale = ContentScale.Fit)
            return
        }
    }
    FxFolderShape(theme, size, fxFolderGlyph(file.name), modifier)
}

/**
 * A file's art in the theme's icon style. Photos show their thumbnail; APK and split-bundle
 * files show the app's own launcher icon (see [ApkIcons]), falling back to the generic
 * Android badge while it loads or when the archive cannot be read.
 */
@Composable
fun FxFileArt(theme: FxTheme, file: File, size: Dp, modifier: Modifier = Modifier) {
    val (icon, color) = fxIconFor(file)
    val ext = file.extension.lowercase()
    val isPhoto = ext in setOf("jpg", "jpeg", "png", "gif", "webp", "bmp", "heic")
    if (ApkIcons.isAppFile(file)) {
        val ctx = LocalContext.current
        val appIcon by produceState(ApkIcons.cached(file), file.path, file.length(), file.lastModified()) {
            if (value == null) value = withContext(Dispatchers.IO) { ApkIcons.load(ctx, file) }
        }
        val loaded = appIcon
        if (loaded != null) {
            Image(loaded, file.name, modifier.size(size), contentScale = ContentScale.Fit)
            return
        }
    }
    if (isPhoto) {
        Box(modifier.size(size).clip(RoundedCornerShape(size * 0.16f))) {
            AsyncImage(file, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
        return
    }
    // Document-style icon like a classic file manager: white page, folded
    // corner, the type glyph, and a coloured label band naming the type
    // (PDF red, ZIP archive, DOC blue, XLS green, PPT orange, JSON teal...).
    val label = when (ext) {
        "" -> "FILE"
        "jpeg" -> "JPG"
        else -> ext.uppercase().take(4)
    }
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Box(
            Modifier.width(size * 0.78f).height(size * 0.96f)
                .clip(RoundedCornerShape(size * 0.10f))
                .background(Color.White)
                .border(1.dp, Color(0xFFD8DEE6), RoundedCornerShape(size * 0.10f))
        ) {
            // folded top-right corner
            Box(
                Modifier.align(Alignment.TopEnd).size(size * 0.26f)
                    .background(mix(color, Color.White, 0.55f))
            )
            Icon(
                icon, null,
                Modifier.align(Alignment.Center).offset(y = (-size * 0.14f)).size(size * 0.42f),
                tint = color
            )
            Box(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                    .height(size * 0.30f)
                    .background(Brush.horizontalGradient(listOf(color, mix(color, Color.Black, 0.22f)))),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    label, color = Color.White, fontWeight = FontWeight.ExtraBold,
                    fontSize = (size.value * 0.20f).sp, maxLines = 1, softWrap = false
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
 * Compact top bar: back, where you are, explorer themes, Basic/Advanced.
 * Merged with the path bar below it into a single header block by the screen.
 */
@Composable
fun FxTopBar(
    theme: FxTheme, title: String, subtitle: String, mode: String,
    onBack: () -> Unit, onMode: (String) -> Unit, onThemes: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth().padding(start = 2.dp, end = 10.dp, top = 4.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack, modifier = Modifier.size(38.dp)) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", Modifier.size(21.dp), tint = theme.onHeader)
        }
        Column(Modifier.weight(1f).padding(end = 4.dp)) {
            Text(title, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = theme.onHeader,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, fontSize = 11.sp, color = theme.onHeader.copy(alpha = 0.72f),
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        IconButton(onClick = onThemes, modifier = Modifier.size(38.dp)) {
            Icon(Icons.Rounded.Palette, "Explorer themes", Modifier.size(20.dp), tint = theme.onHeader)
        }
        Row(
            Modifier.clip(RoundedCornerShape(50)).background(theme.onHeader.copy(alpha = 0.14f)).padding(3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf("basic" to "Basic", "advanced" to "Advanced").forEach { (key, label) ->
                Text(
                    label,
                    Modifier.clip(RoundedCornerShape(50))
                        .background(if (mode == key) theme.accent else Color.Transparent)
                        .clickable { onMode(key) }
                        .padding(horizontal = 9.dp, vertical = 5.dp),
                    color = if (mode == key) theme.onAccent else theme.onHeader.copy(alpha = 0.85f),
                    fontSize = 12.sp,
                    fontWeight = if (mode == key) FontWeight.ExtraBold else FontWeight.SemiBold,
                    maxLines = 1
                )
            }
        }
    }
}

/** One chip in the single toolbar row (places, tabs, view, sort, filters). */
@Composable
fun FxChip(
    theme: FxTheme, selected: Boolean, label: String,
    icon: ImageVector? = null, onClick: () -> Unit
) {
    Row(
        Modifier.height(34.dp).clip(RoundedCornerShape(50))
            .background(if (selected) theme.accent else theme.surface)
            .border(
                1.dp,
                if (selected) theme.accent else theme.subText.copy(alpha = 0.28f),
                RoundedCornerShape(50)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (icon != null) Icon(icon, null, Modifier.size(15.dp),
            tint = if (selected) theme.onAccent else theme.accent)
        Text(label, fontSize = 12.5.sp, maxLines = 1,
            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
            color = if (selected) theme.onAccent else theme.text)
    }
}

/** Hairline between chip groups in the toolbar row. */
@Composable
fun FxChipDivider(theme: FxTheme) {
    Box(Modifier.width(1.dp).height(20.dp).background(theme.subText.copy(alpha = 0.30f)))
}

/**
 * One dual pane's slim header: folder name, full path and counts on the shared chrome
 * surface. The active pane is full strength with an accent underline; tapping focuses it.
 */
@Composable
fun FxPaneHeader(
    theme: FxTheme, path: String, folders: Int?, files: Int?, diskText: String?,
    active: Boolean, dual: Boolean, onFocus: () -> Unit
) {
    val ink = theme.onHeader.copy(alpha = if (active || !dual) 1f else 0.55f)
    Column(
        Modifier.fillMaxWidth().background(fxChromeBrush(theme))
            .clickable { onFocus() }
            .padding(horizontal = 10.dp, vertical = 7.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.FolderOpen, null, Modifier.size(17.dp), tint = ink)
            Text(
                " " + (File(path).name.ifBlank { "Internal" }),
                color = ink, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold,
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f)
            )
            if (dual) Row(
                Modifier.clip(RoundedCornerShape(50))
                    .background(if (active) theme.accent else theme.onHeader.copy(alpha = 0.14f))
                    .padding(horizontal = 7.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.size(6.dp).clip(RoundedCornerShape(50))
                    .background(if (active) theme.onAccent else ink))
                Text(if (active) "  Active" else "  Tap", fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (active) theme.onAccent else ink)
            }
        }
        Text(
            buildString {
                append(if (path.endsWith("/")) path else "$path/")
                append("  ·  ${folders ?: "…"} folders · ${files ?: "…"} files")
                if (diskText != null) append(" · $diskText")
            },
            color = ink.copy(alpha = 0.72f), fontSize = 10.5.sp,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 2.dp)
        )
    }
    if (dual) Box(
        Modifier.fillMaxWidth().height(3.dp)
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
