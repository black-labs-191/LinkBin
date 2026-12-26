package com.blacklabs.linkbin.ui.explorer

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
import androidx.compose.foundation.layout.height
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
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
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
    Row(
        modifier.horizontalScroll(rememberScrollState()),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(1.dp)
    ) {
        crumbs.forEachIndexed { i, (label, target) ->
            if (i > 0) Icon(Icons.Rounded.ChevronRight, null, Modifier.size(15.dp), tint = theme?.onHeader?.copy(alpha = 0.65f) ?: MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                label,
                Modifier.clip(RoundedCornerShape(9.dp))
                    .background(
                        when {
                            theme != null && i == crumbs.lastIndex -> theme.accent
                            theme != null -> theme.onHeader.copy(alpha = 0.14f)
                            i == crumbs.lastIndex -> MaterialTheme.colorScheme.primaryContainer
                            else -> MaterialTheme.colorScheme.surfaceContainer
                        }
                    )
                    .clickable { onJump(target) }
                    .padding(horizontal = 9.dp, vertical = 5.dp),
                fontSize = 13.sp,
                color = when {
                    theme != null && i == crumbs.lastIndex -> theme.onAccent
                    theme != null -> theme.onHeader
                    else -> MaterialTheme.colorScheme.onSurface
                },
                fontWeight = if (i == crumbs.lastIndex) FontWeight.Bold else FontWeight.Normal,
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
    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.inverseSurface, shadowElevation = 10.dp, modifier = modifier) {
        Row(Modifier.padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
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
    val folder = theme.folder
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

/** A real folder's art: the user's chosen pack icon wins, else the themed folder + glyph. */
@Composable
fun FxFolderArt(theme: FxTheme, prefs: Prefs, file: File, size: Dp, modifier: Modifier = Modifier) {
    if (FolderIconStore.get(prefs, file.path) != null) FxFolderIcon(prefs, file.path, size, modifier)
    else FxFolderShape(theme, size, fxFolderGlyph(file.name), modifier)
}

/** A file's art in the theme's icon style; photos always show their thumbnail. */
@Composable
fun FxFileArt(theme: FxTheme, file: File, size: Dp, modifier: Modifier = Modifier) {
    val (icon, color) = fxIconFor(file)
    val isPhoto = file.extension.lowercase() in setOf("jpg", "jpeg", "png", "gif", "webp", "bmp", "heic")
    val corner = RoundedCornerShape(theme.corner.coerceAtMost(size * 0.34f))
    Box(
        modifier.size(size).clip(corner).then(
            when {
                isPhoto -> Modifier
                theme.iconStyle == FxIconStyle.BADGE -> Modifier.background(color)
                theme.iconStyle == FxIconStyle.COLORED -> Modifier.background(color.copy(alpha = 0.15f))
                theme.iconStyle == FxIconStyle.MONO -> Modifier.background(theme.accent.copy(alpha = 0.15f))
                else -> Modifier
            }
        ),
        contentAlignment = Alignment.Center
    ) {
        if (isPhoto) AsyncImage(file, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else Icon(
            icon, null, Modifier.size(size * 0.56f),
            tint = when (theme.iconStyle) {
                FxIconStyle.BADGE -> Color.White
                FxIconStyle.COLORED -> color
                FxIconStyle.MONO -> theme.accent
                FxIconStyle.PLAIN -> theme.subText
            }
        )
    }
}

// ---------------------------------------------------------------------------------------------
// MT Manager chrome: per-pane header (path + folders/files/disk) and the bottom action toolbar.
// ---------------------------------------------------------------------------------------------

/**
 * One pane's header strip: full path, then "Folders: X  Files: Y  Disk: used/total".
 * In dual mode the active pane gets an accent underline and full-strength text; tapping
 * anywhere on the header focuses the pane.
 */
@Composable
fun FxPaneHeader(
    theme: FxTheme, path: String, folders: Int?, files: Int?, diskText: String?,
    active: Boolean, dual: Boolean, onFocus: () -> Unit
) {
    Column(
        Modifier.fillMaxWidth().background(theme.header)
            .clickable { onFocus() }
            .padding(horizontal = 12.dp, vertical = 7.dp)
    ) {
        Text(
            if (path.endsWith("/")) path else "$path/",
            color = theme.onHeader.copy(alpha = if (active || !dual) 1f else 0.55f),
            fontSize = if (dual) 14.sp else 16.sp, fontWeight = FontWeight.Bold,
            maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
        )
        Text(
            buildString {
                append("Folders: ${folders ?: "…"}   Files: ${files ?: "…"}")
                if (diskText != null) append("   Disk: $diskText")
                if (dual) append(if (active) "   ● active" else "   ○ tap to focus")
            },
            color = theme.onHeader.copy(alpha = if (active || !dual) 0.75f else 0.45f),
            fontSize = 11.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
        )
    }
    if (dual) Box(
        Modifier.fillMaxWidth().height(3.dp)
            .background(if (active) theme.accent else theme.header.copy(alpha = 0.35f))
    )
}

/**
 * MT Manager's bottom toolbar: back · forward · new (+) · swap panes · up · more.
 * [moreMenu] is rendered anchored to the More button.
 */
@Composable
fun FxBottomBar(
    theme: FxTheme, canBack: Boolean, canForward: Boolean, dual: Boolean,
    onBack: () -> Unit, onForward: () -> Unit, onAdd: () -> Unit,
    onSwap: () -> Unit, onUp: () -> Unit, onMore: () -> Unit,
    addMenu: @Composable () -> Unit = {},
    moreMenu: @Composable () -> Unit = {}
) {
    Surface(color = theme.surface, shadowElevation = 8.dp) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically
        ) {
            FxBarButton(theme, Icons.AutoMirrored.Rounded.ArrowBack, "Back", canBack, onBack)
            FxBarButton(theme, Icons.AutoMirrored.Rounded.ArrowForward, "Forward", canForward, onForward)
            Box {
                FxBarButton(theme, Icons.Rounded.Add, "New", true, onAdd)
                addMenu()
            }
            FxBarButton(theme, Icons.Rounded.SwapHoriz, if (dual) "Swap" else "Dual", true, onSwap)
            FxBarButton(theme, Icons.Rounded.ArrowUpward, "Up", true, onUp)
            Box {
                FxBarButton(theme, Icons.Rounded.MoreVert, "More", true, onMore)
                moreMenu()
            }
        }
    }
}

@Composable
private fun FxBarButton(theme: FxTheme, icon: ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    Column(
        Modifier.clip(RoundedCornerShape(12.dp))
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, label, Modifier.size(22.dp),
            tint = if (enabled) theme.text else theme.subText.copy(alpha = 0.35f))
        Text(label, fontSize = 10.sp, color = if (enabled) theme.subText else theme.subText.copy(alpha = 0.35f))
    }
}
