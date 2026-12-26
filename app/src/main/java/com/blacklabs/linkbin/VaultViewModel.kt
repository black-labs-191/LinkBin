package com.blacklabs.linkbin

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.blacklabs.linkbin.data.FolderEntity
import com.blacklabs.linkbin.data.ImportExport
import com.blacklabs.linkbin.data.LinkEntity
import com.blacklabs.linkbin.data.RuleEntity
import com.blacklabs.linkbin.data.SaveResult
import com.blacklabs.linkbin.data.UrlUtils
import com.blacklabs.linkbin.data.parseTagInput
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class Tab { HOME, VAULT, CLONE, FILES, COLLECTIONS, TAGS, SETTINGS, APPS, TOOLS, OFFICE, MEDIA }
enum class Page { RESTORE, AUTH, ACCOUNT, BACKUP, THEME, ABOUT, NAVBAR, LOOKS, CHROME, CUSTOMIZE, CUSTOMS, ICONS, TABS, HOMEPAGE, FONTS, POPUPS, SERVICES, CLEANER, CHATS, INBOX, FILEMANAGER, PASSWORDS, HOMEEDIT, NETWORK, LINKSHARE, LINKSOLUTION, LINKKEYS, WALLPAPERS }
/** Things being moved or copied: folders, links and library files (by id). */
data class DragPayload(val folders: List<Long> = emptyList(), val links: List<Long> = emptyList(), val files: List<Long> = emptyList(), val label: String = "") {
    val count: Int get() = folders.size + links.size + files.size
}

/** Cut or copied items waiting for "Paste here". */
data class Clip(val items: DragPayload, val copy: Boolean)

/** A drop that asks "Move here or copy here?". */
data class DropAsk(val items: DragPayload, val target: Long?, val targetName: String)

/** A feature the user long-pressed to put on the home screen. */
data class PinAsk(val target: String, val label: String, val color: Long)

enum class StatusFilter { ALL, UNREAD, PINNED, FAVORITES, ARCHIVED }
enum class SortMode { NEWEST, OLDEST, MOST_OPENED, ALPHA }

const val UNSORTED = -1L

data class Query(
    val text: String = "",
    val status: StatusFilter = StatusFilter.ALL,
    val sort: SortMode = SortMode.NEWEST,
    val tag: String? = null,
    val folderId: Long? = null,
    val domain: String? = null
)

sealed interface Overlay {
    data class Editor(val id: Long?, val prefillUrl: String = "") : Overlay
    data class Reader(val id: Long) : Overlay
    /** A file opened inside LinkBin: sheet, document, PDF, photo, video, music or APK. */
    data class Viewer(val fileId: Long) : Overlay
    data class ImageEdit(val fileId: Long) : Overlay
    data class VideoEdit(val fileIds: List<Long>) : Overlay
}

fun tabKey(t: Tab): String = when (t) {
    Tab.HOME -> "home"; Tab.VAULT -> "clone"; Tab.CLONE -> "clone"; Tab.FILES -> "files"; Tab.COLLECTIONS -> "bins"; Tab.TAGS -> "tags"
    Tab.SETTINGS -> "settings"; Tab.APPS -> "apps"; Tab.TOOLS -> "tools"; Tab.OFFICE -> "office"; Tab.MEDIA -> "media"
}

fun tabFor(key: String): Tab = when (key) {
    "vault" -> Tab.CLONE; "clone" -> Tab.CLONE; "files" -> Tab.FILES; "bins" -> Tab.COLLECTIONS; "tags" -> Tab.TAGS; "settings" -> Tab.SETTINGS
    "apps" -> Tab.APPS; "tools" -> Tab.TOOLS; "office" -> Tab.OFFICE; "media" -> Tab.MEDIA
    else -> Tab.HOME
}

data class SnackEvent(val message: String, val undo: List<LinkEntity>? = null, val id: Long = System.nanoTime())

class VaultViewModel(application: Application) : AndroidViewModel(application) {

    private val shelf = application as LinkBinApp
    val repo = shelf.repo
    val prefs = shelf.prefs

    val query = MutableStateFlow(Query())

    val allLinks: StateFlow<List<LinkEntity>> =
        repo.observeLinks().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val folders: StateFlow<List<FolderEntity>> =
        repo.observeFolders().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val files: StateFlow<List<com.blacklabs.linkbin.data.FileEntity>> =
        repo.observeFiles().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val rules: StateFlow<List<RuleEntity>> =
        repo.observeRules().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val visible: StateFlow<List<LinkEntity>> =
        combine(allLinks, query, folders) { l, q, f -> filterAndSort(l, q, descendants(f, q.folderId)) }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val tagCounts: StateFlow<List<Pair<String, Int>>> =
        allLinks.map { list ->
            list.flatMap { it.tagList() }.groupingBy { it }.eachCount().toList()
                .sortedWith(compareByDescending<Pair<String, Int>> { it.second }.thenBy { it.first })
        }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val domainCounts: StateFlow<List<Pair<String, Int>>> =
        allLinks.map { list ->
            list.filter { it.domain.isNotBlank() }.groupingBy { it.domain }.eachCount().toList()
                .sortedWith(compareByDescending<Pair<String, Int>> { it.second }.thenBy { it.first })
        }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private var _tab by mutableStateOf(
        tabFor(if (prefs.custom("restore.done", "").isNotBlank()) "home" else prefs.startTab)
    )
    /** The open tab. It is remembered so a backup can bring you back to where you were. */
    var tab: Tab
        get() = _tab
        set(v) { _tab = v; prefs.saveCustom("state.tab", tabKey(v)) }
    var page by mutableStateOf<Page?>(null)
    /** Folder currently open in the Collections tab (null = top level). */
    var browseFolder by mutableStateOf<Long?>(null)
    val auth = shelf.auth
    var wallpaperSheet by mutableStateOf(false)

    /** LinkBin's own browser, when open. */
    var web by mutableStateOf<com.blacklabs.linkbin.ui.web.WebRequest?>(null)

    /** A Tools action asked for by a home-screen shortcut (run by the main screen). */
    var settingsTool by mutableStateOf<String?>(null)
    var pendingAction by mutableStateOf<String?>(null)

    /** The chat open in the Chat page (null = the list of chats). */
    var openChat by mutableStateOf<String?>(null)

    /** "Add to home screen" question for a long-pressed feature. */
    var pinAsk by mutableStateOf<PinAsk?>(null)

    fun openWeb(url: String, desktop: Boolean = false, title: String = "") {
        web = com.blacklabs.linkbin.ui.web.WebRequest(com.blacklabs.linkbin.ui.web.toUrl(url), desktop, title)
    }

    fun openService(s: com.blacklabs.linkbin.services.Service) {
        if (!com.blacklabs.linkbin.services.ServiceOpener.openOutside(getApplication<Application>(), s)) openWeb(s.url, s.desktop, s.name)
    }

    // ---------------------------------------------------------------------------------------
    // Chat: saving what friends send
    // ---------------------------------------------------------------------------------------

    /** Adds an entry to the notification center. */
    fun note(type: String, title: String, text: String = "", target: String = "") {
        try { com.blacklabs.linkbin.notify.Inbox.add(getApplication<Application>(), type, title, text, target) } catch (_: Exception) { }
    }

    /** Runs work for a screen and reports failures as a message. */
    fun launchSafe(block: suspend () -> Unit) {
        viewModelScope.launch { try { block() } catch (e: Exception) { say(e.message ?: "Something went wrong") } }
    }

    /** Saves links (title, url) into a bin, e.g. a folder someone shared in a chat. */
    fun saveLinks(items: List<Pair<String, String>>, folderName: String) {
        viewModelScope.launch {
            var n = 0
            items.forEach { (title, url) ->
                val r = repo.importLink(url, title, "", "", emptyList(), folderName, false, false, false, false, 0, System.currentTimeMillis())
                if (r !is com.blacklabs.linkbin.data.SaveResult.Invalid) n++
            }
            say("Saved $n link(s) to \"$folderName\"")
        }
    }

    /** Puts a file received in a chat into the "Chat downloads" bin and opens it. */
    fun saveChatFile(ctx: android.content.Context, file: java.io.File, name: String, mime: String, open: Boolean) {
        viewModelScope.launch {
            try {
                val folder = repo.findOrCreateFolder("Chat downloads")
                val e = repo.addLocalFile(ctx, file, name, mime, folder, move = false)
                if (open) openFile(ctx, e) else say("Saved to the bin \"Chat downloads\"")
                note("download", "Saved from chat", name, "tab:FILES")
            } catch (e: Exception) { say("Could not save the file") }
        }
    }

    // ---------------------------------------------------------------------------------------
    // Cut / copy / paste and drag-and-drop between folders
    // ---------------------------------------------------------------------------------------

    var clip by mutableStateOf<Clip?>(null)
    var dropAsk by mutableStateOf<DropAsk?>(null)

    fun cutOrCopy(items: DragPayload, copy: Boolean) {
        if (items.count == 0) return
        clip = Clip(items, copy)
        say("${items.count} item(s) ${if (copy) "copied" else "cut"} · open a folder and tap Paste")
    }

    fun paste(target: Long?) {
        val c = clip ?: return
        transfer(c.items, target, c.copy)
        if (!c.copy) clip = null
    }

    /** A drop on a folder (or [com.blacklabs.linkbin.ui.common.ROOT_TARGET] for the top level). */
    fun askDrop(items: DragPayload, targetId: Long) {
        val target = if (targetId == com.blacklabs.linkbin.ui.common.ROOT_TARGET) null else targetId
        val name = target?.let { id -> folders.value.firstOrNull { it.id == id }?.name } ?: "Top level"
        dropAsk = DropAsk(items, target, name)
    }

    /** Moves or copies folders (with everything inside), links and files into [target]. */
    fun transfer(items: DragPayload, target: Long?, copy: Boolean) {
        val all = folders.value
        val fs = all.filter { it.id in items.folders }
        if (!copy && fs.any { f -> target == f.id || (target != null && target in descendants(all, f.id)) }) {
            say("A folder cannot go inside itself"); return
        }
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            val fileList = files.value.filter { it.id in items.files }
            if (copy) {
                zipBusy = "Copying ${items.count} item(s)…"
                fs.forEach { repo.copyFolderDeep(ctx, it, target) }
                if (items.links.isNotEmpty()) repo.copyLinks(items.links, target)
                fileList.forEach { repo.copyFile(ctx, it, target) }
                zipBusy = null
            } else {
                fs.forEach { repo.moveFolder(it, target) }
                if (items.links.isNotEmpty()) repo.moveTo(items.links, target)
                fileList.forEach { repo.moveFile(it, target) }
            }
            say("${items.count} item(s) ${if (copy) "copied" else "moved"} to " + (target?.let { id -> all.firstOrNull { it.id == id }?.name } ?: "the top level"))
        }
    }

    // ---------------------------------------------------------------------------------------
    // Zip: unpack into bins, pack files into one zip
    // ---------------------------------------------------------------------------------------

    var zipBusy by mutableStateOf<String?>(null)

    /** Unpacks any archive (zip, 7z, rar, tar, gz…) into a new bin named after it (sub-folders become sub-bins). */
    fun extractZip(file: com.blacklabs.linkbin.data.FileEntity, only: Set<String>? = null) {
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            zipBusy = "Unpacking ${file.name}…"
            var count = 0
            val error: String? = try {
                val root = repo.addFolder(file.name.substringBeforeLast('.').removeSuffix(".tar"), file.folderId)
                val bins = HashMap<String, Long>().apply { put("", root) }
                val tmpDir = java.io.File(ctx.cacheDir, "unzip").apply { mkdirs() }
                val pending = ArrayList<Triple<java.io.File, String, String>>()   // temp file, name, folder path
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    com.blacklabs.linkbin.archive.Archives.forEach(java.io.File(file.path), only) { raw, _, data ->
                        val clean = raw.replace('\\', '/').trimStart('/')
                        val name = clean.substringAfterLast('/')
                        if (data != null && name.isNotBlank() && clean.split('/').none { it == ".." } && !clean.startsWith("__MACOSX")) {
                            val tmp = java.io.File(tmpDir, System.nanoTime().toString())
                            tmp.outputStream().use { o -> data.copyTo(o) }
                            pending.add(Triple(tmp, name, clean.substringBeforeLast('/', "")))
                            zipBusy = "Reading ${pending.size} files…"
                        }
                    }
                }
                suspend fun binFor(dir: String): Long {
                    if (dir.isBlank()) return root
                    bins[dir]?.let { return it }
                    val parent = binFor(dir.substringBeforeLast('/', ""))
                    val id = repo.addFolder(dir.substringAfterLast('/'), parent)
                    bins[dir] = id; return id
                }
                for ((tmp, name, dir) in pending) {
                    val mime = android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(name.substringAfterLast('.', "").lowercase()) ?: "application/octet-stream"
                    repo.addLocalFile(ctx, tmp, name, mime, binFor(dir), move = true)
                    count++
                    zipBusy = "Unpacked $count of ${pending.size}…"
                }
                null
            } catch (e: Throwable) { com.blacklabs.linkbin.archive.Archives.why(file.name, e) }
            zipBusy = null
            say(error ?: "Unpacked $count files into the bin \"${file.name.substringBeforeLast('.').removeSuffix(".tar")}\"")
            note("files", if (error == null) "Unpacked ${file.name}" else "Could not unpack ${file.name}", error ?: "$count files in a new bin", "tab:FILES")
        }
    }

    /** Unpacks an archive (or some of it) into a folder the user picked on the phone, keeping sub-folders. */
    fun extractToTree(file: com.blacklabs.linkbin.data.FileEntity, only: Set<String>?, tree: android.net.Uri) {
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            zipBusy = "Unpacking to your folder…"
            var n = 0
            val ok = try {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    val cr = ctx.contentResolver
                    val root = android.provider.DocumentsContract.buildDocumentUriUsingTree(tree, android.provider.DocumentsContract.getTreeDocumentId(tree))
                    val dirs = HashMap<String, android.net.Uri>().apply { put("", root) }
                    fun dirFor(path: String): android.net.Uri {
                        dirs[path]?.let { return it }
                        val parent = dirFor(path.substringBeforeLast('/', ""))
                        val made = android.provider.DocumentsContract.createDocument(cr, parent, android.provider.DocumentsContract.Document.MIME_TYPE_DIR, path.substringAfterLast('/')) ?: parent
                        dirs[path] = made; return made
                    }
                    com.blacklabs.linkbin.archive.Archives.forEach(java.io.File(file.path), only) { raw, _, data ->
                        val clean = raw.replace('\\', '/').trimStart('/')
                        val name = clean.substringAfterLast('/')
                        if (data != null && name.isNotBlank() && clean.split('/').none { it == ".." }) {
                            val mime = android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(name.substringAfterLast('.', "").lowercase()) ?: "application/octet-stream"
                            val doc = android.provider.DocumentsContract.createDocument(cr, dirFor(clean.substringBeforeLast('/', "")), mime, name)
                            if (doc != null) { cr.openOutputStream(doc)?.use { o -> data.copyTo(o) }; n++; zipBusy = "Unpacked $n…" }
                        }
                    }
                }
                true
            } catch (e: Throwable) { false }
            zipBusy = null
            say(if (ok) "Unpacked $n files to your folder" else "Could not unpack there")
            if (ok) note("files", "Unpacked ${file.name}", "$n files saved to your phone folder")
        }
    }

    /** Opens one file from inside an archive: unpacks it to a temporary place and opens it. */
    fun openFromArchive(ctx: android.content.Context, file: com.blacklabs.linkbin.data.FileEntity, entry: String) {
        viewModelScope.launch {
            val out = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                try {
                    var f: java.io.File? = null
                    com.blacklabs.linkbin.archive.Archives.forEach(java.io.File(file.path), setOf(entry)) { raw, _, data ->
                        if (data != null && f == null) {
                            val t = java.io.File(ctx.cacheDir, "peek/" + raw.substringAfterLast('/')).apply { parentFile?.mkdirs() }
                            t.outputStream().use { o -> data.copyTo(o) }; f = t
                        }
                    }
                    f
                } catch (e: Throwable) { null }
            }
            if (out == null) { say("Could not open this file"); return@launch }
            try {
                val uri = androidx.core.content.FileProvider.getUriForFile(ctx, ctx.packageName + ".fileprovider", out)
                val mime = android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(out.extension.lowercase()) ?: "*/*"
                ctx.startActivity(android.content.Intent.createChooser(android.content.Intent(android.content.Intent.ACTION_VIEW).setDataAndType(uri, mime)
                    .addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION), "Open with").addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (e: Exception) { say("No app can open this file") }
        }
    }

    /** Packs library files into one archive (zip, 7z or tar.gz) in the same bin. */
    fun compressFiles(list: List<com.blacklabs.linkbin.data.FileEntity>, name: String, folderId: Long?, format: String = "zip") {
        if (list.isEmpty()) return
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            zipBusy = "Packing ${list.size} files…"
            val ok = try {
                val base = name.ifBlank { "LinkBin files" }.removeSuffix(".zip").removeSuffix(".7z").removeSuffix(".tar.gz")
                require(com.blacklabs.linkbin.archive.Archives.makeFormats.any { it.first == format })
                val ext = ".$format"
                val mime = when (format) {
                    "7z" -> "application/x-7z-compressed"
                    "tar" -> "application/x-tar"
                    "tar.gz" -> "application/gzip"
                    "tar.bz2" -> "application/x-bzip2"
                    "tar.xz" -> "application/x-xz"
                    else -> "application/zip"
                }
                val used = HashSet<String>()
                val items = list.map { f ->
                    var n = f.name; var k = 1
                    while (!used.add(n)) { n = f.name.substringBeforeLast('.') + " (" + (k++) + ")" + (if (f.name.contains('.')) "." + f.name.substringAfterLast('.') else "") }
                    java.io.File(f.path) to n
                }
                repo.createFile(ctx, base + ext, mime, folderId) { out -> com.blacklabs.linkbin.archive.Archives.create(out, format, items) }
                true
            } catch (e: Throwable) { false }
            zipBusy = null
            say(if (ok) "Packed ${list.size} files" else "Could not make the archive")
            if (ok) note("files", "Archive ready", "${list.size} files packed as $format", "tab:FILES")
        }
    }

    /** Opens what a home-screen shortcut points at. */
    fun openTarget(target: String) {
        val kind = target.substringBefore(':')
        val v = target.substringAfter(':')
        try {
            when (kind) {
                "page" -> page = Page.valueOf(v)
                "tab" -> {
                    page = null
                    if (v == "VAULT") clearFilters()
                    tab = Tab.valueOf(v)
                }
                "kinds" -> { page = null; openKinds(*v.split(',').toTypedArray()) }
                "web" -> openWeb(v)
                "chat" -> { openChat = v; page = Page.CHATS }
                "fx" -> { prefs.saveCustom("fx.last", v); prefs.saveCustom("fx.mode", "advanced"); page = Page.FILEMANAGER }
                "file" -> viewModelScope.launch { fileById(v.toLongOrNull() ?: -1L)?.let { openFile(getApplication<Application>(), it) } ?: say("That file is gone") }
                "bin" -> { page = null; filesKinds = emptySet(); filesFolder = v.toLongOrNull(); tab = Tab.FILES }
                "link" -> viewModelScope.launch { repo.link(v.toLongOrNull() ?: -1L)?.let { openLink(getApplication<Application>(), it) } ?: say("That link is gone") }
                "service" -> com.blacklabs.linkbin.services.ServiceStore.byId(prefs, v)?.let { openService(it) }
                "service-catalog" -> com.blacklabs.linkbin.services.ServiceCatalog.all.firstOrNull { it.name == v }?.let { openService(it) }
                "action" -> when (v) {
                    "add" -> openEditor(null)
                    "hibernate" -> {
                        val ctx = getApplication<Application>()
                        val list = prefs.custom("cleaner.list", "").split(',').filter { it.isNotBlank() }
                        when {
                            list.isEmpty() -> { page = Page.CLEANER; say("Pick the apps to hibernate, then tap Save list") }
                            !com.blacklabs.linkbin.cleaner.AutoService.isEnabled(ctx) -> { page = Page.CLEANER; say("Turn on the LinkBin Cleaner helper first") }
                            else -> com.blacklabs.linkbin.cleaner.AutoService.start(ctx, com.blacklabs.linkbin.cleaner.AutoService.Mode.STOP, list.map { p ->
                                p to (try { ctx.packageManager.getApplicationLabel(ctx.packageManager.getApplicationInfo(p, 0)).toString() } catch (e: Exception) { p })
                            })
                        }
                    }
                    else -> pendingAction = v
                }
            }
        } catch (e: Exception) { say("That shortcut no longer works") }
    }
    /** Folder currently open in the Files screen (null = top level). */
    var filesFolder by mutableStateOf<Long?>(null)
    /** When not empty, Files shows every file of these kinds across all folders. */
    var filesKinds by mutableStateOf<Set<String>>(emptySet())
    var addMenu by mutableStateOf(false)
    /** Which tab the Customizations → Tabs editor is showing. */
    var customTab by mutableStateOf("home")
    var viewDialog by mutableStateOf<String?>(null)   // "links" or "folders"
    /** Folder a new link should land in (the folder currently being viewed, if any). */
    var newLinkFolder: Long? = null
    fun currentFolderOrNull(): Long? = query.value.folderId?.takeIf { it != UNSORTED }
    var backupBusy by mutableStateOf(false)
    var localBackups by mutableStateOf<List<com.blacklabs.linkbin.backup.LocalBackup>>(emptyList())
    var driveToken by mutableStateOf<String?>(null)
    var overlay by mutableStateOf<Overlay?>(null)
    var selected by mutableStateOf<Set<Long>>(emptySet())
    var snack by mutableStateOf<SnackEvent?>(null)
    var clipUrl by mutableStateOf<String?>(null)
    var confirmBatch by mutableStateOf<List<LinkEntity>?>(null)
    var importSummary by mutableStateOf<String?>(null)
    var locked by mutableStateOf(prefs.lockEnabled && prefs.pinHash.isNotEmpty())
        private set

    private var lastDismissedClip: String? = null
    private var backgroundedAt = 0L


    // ---------- query ----------

    /** The folder itself plus every folder nested inside it, at any depth. */
    private fun descendants(all: List<FolderEntity>, root: Long?): Set<Long> {
        if (root == null || root == UNSORTED) return emptySet()
        val out = mutableSetOf(root)
        var grew = true
        while (grew) {
            grew = false
            for (f in all) if (f.parentId in out && out.add(f.id)) grew = true
        }
        return out
    }

    private fun filterAndSort(all: List<LinkEntity>, q: Query, folderSet: Set<Long>): List<LinkEntity> {
        val text = q.text.trim().lowercase()
        var list = all.filter { l ->
            val statusOk = when (q.status) {
                StatusFilter.ALL -> !l.archived
                StatusFilter.UNREAD -> !l.archived && !l.read
                StatusFilter.PINNED -> l.pinned && !l.archived
                StatusFilter.FAVORITES -> l.favorite && !l.archived
                StatusFilter.ARCHIVED -> l.archived
            }
            statusOk &&
                (q.tag == null || q.tag in l.tagList()) &&
                (q.folderId == null || (if (q.folderId == UNSORTED) l.folderId == null else l.folderId in folderSet)) &&
                (q.domain == null || l.domain == q.domain) &&
                (text.isEmpty() ||
                    l.title.lowercase().contains(text) || l.url.lowercase().contains(text) ||
                    l.domain.contains(text) || l.notes.lowercase().contains(text) ||
                    l.tags.contains(text) || l.description.lowercase().contains(text))
        }
        val base: Comparator<LinkEntity> = when (q.sort) {
            SortMode.NEWEST -> compareByDescending<LinkEntity> { it.createdAt }
            SortMode.OLDEST -> compareBy<LinkEntity> { it.createdAt }
            SortMode.MOST_OPENED -> compareByDescending<LinkEntity> { it.openCount }.thenByDescending { it.createdAt }
            SortMode.ALPHA -> compareBy<LinkEntity> { it.displayTitle().lowercase() }
        }
        val cmp = if (q.status == StatusFilter.PINNED || q.status == StatusFilter.ARCHIVED) base
        else compareByDescending<LinkEntity> { it.pinned }.then(base)
        list = list.sortedWith(cmp)
        return list
    }

    fun setText(t: String) { query.value = query.value.copy(text = t) }
    fun setStatus(s: StatusFilter) { query.value = query.value.copy(status = s) }
    fun setSort(s: SortMode) { query.value = query.value.copy(sort = s) }
    fun filterTag(t: String?) { query.value = query.value.copy(tag = t); if (t != null) { tab = Tab.VAULT } }
    fun filterFolder(f: Long?) { query.value = query.value.copy(folderId = f); if (f != null) { tab = Tab.VAULT } }
    fun filterDomain(d: String?) { query.value = query.value.copy(domain = d); if (d != null) { tab = Tab.VAULT } }
    fun clearFilters() { query.value = query.value.copy(tag = null, folderId = null, domain = null, status = StatusFilter.ALL) }

    // ---------- selection ----------

    fun toggleSelect(id: Long) { selected = if (id in selected) selected - id else selected + id }
    fun clearSelection() { selected = emptySet() }
    fun selectAll() { selected = visible.value.map { it.id }.toSet() }

    fun selectedLinks(): List<LinkEntity> = allLinks.value.filter { it.id in selected }

    // ---------- opening ----------

    fun modeFor(link: LinkEntity): String {
        val rule = rules.value.firstOrNull { UrlUtils.hostMatches(link.domain, it.domain) && it.openMode != "default" }
        return rule?.openMode ?: prefs.defaultOpen
    }

    fun openLink(ctx: Context, link: LinkEntity) {
        val mode = modeFor(link)
        viewModelScope.launch { repo.markOpened(link.id) }
        if (mode == "reader") {
            overlay = Overlay.Reader(link.id)
        } else if (!Opener.open(ctx, link.url, mode)) {
            say("No app could open this link")
        }
    }

    fun requestBatchOpen(ctx: Context, links: List<LinkEntity>) {
        if (links.isEmpty()) return
        val cap = prefs.batchCap
        if (links.size > cap) {
            say("Select at most $cap links to open at once (change the limit in Settings)")
            return
        }
        if (links.size > 3) confirmBatch = links else runBatch(ctx, links)
    }

    fun runBatch(ctx: Context, links: List<LinkEntity>) {
        confirmBatch = null
        links.forEach { l ->
            val mode = if (modeFor(l) == "tab") "tab" else "external"
            Opener.open(ctx, l.url, mode)
            viewModelScope.launch { repo.markOpened(l.id) }
        }
    }

    fun copyLink(ctx: Context, link: LinkEntity) {
        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("link", link.url))
        // our own copy should not trigger the clipboard banner
        lastDismissedClip = UrlUtils.normalize(link.url)
        say("Link copied")
    }

    fun shareLinks(ctx: Context, links: List<LinkEntity>) {
        if (links.isEmpty()) return
        val body = links.joinToString("\n") { l -> if (l.title.isNotBlank()) "${l.title}\n${l.url}" else l.url }
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, body)
        }
        try {
            ctx.startActivity(Intent.createChooser(send, "Share").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) {
            say("Could not share")
        }
    }

    // ---------- actions ----------

    fun setPinned(ids: Collection<Long>, v: Boolean) { viewModelScope.launch { repo.setPinned(ids, v) } }
    fun setFavorite(ids: Collection<Long>, v: Boolean) { viewModelScope.launch { repo.setFavorite(ids, v) } }
    fun setRead(ids: Collection<Long>, v: Boolean) { viewModelScope.launch { repo.setRead(ids, v) } }

    fun setArchived(ids: Collection<Long>, v: Boolean) {
        viewModelScope.launch { repo.setArchived(ids, v) }
        say(if (v) "Archived" else "Restored from archive")
    }

    fun moveTo(ids: Collection<Long>, folderId: Long?) {
        viewModelScope.launch { repo.moveTo(ids, folderId) }
        say("Moved")
    }

    fun addTags(ids: Collection<Long>, raw: String) {
        val tags = parseTagInput(raw)
        if (tags.isEmpty()) return
        viewModelScope.launch { repo.addTags(ids, tags) }
        say("Tags added")
    }

    fun delete(ids: Collection<Long>) {
        viewModelScope.launch {
            val removed = repo.linksByIds(ids)
            repo.delete(ids)
            snack = SnackEvent(if (removed.size == 1) "Link deleted" else "${removed.size} links deleted", removed)
        }
        selected = selected - ids.toSet()
    }

    fun undoDelete(list: List<LinkEntity>) {
        viewModelScope.launch { repo.restore(list) }
    }

    fun refreshMetadata(id: Long) {
        viewModelScope.launch {
            val ok = repo.refreshMetadata(id)
            say(if (ok) "Details updated" else "Could not reach that page")
        }
    }

    fun fetchAllPending() {
        viewModelScope.launch {
            say("Fetching missing details…")
            val n = repo.fetchPending(200)
            say("Updated $n link(s)")
        }
    }

    fun setKeepOffline(id: Long, keep: Boolean) {
        viewModelScope.launch {
            if (keep) {
                repo.setKeepOffline(id, true)
                say("Offline copy saved")
            } else {
                repo.removeSnapshot(id)
                say("Offline copy removed")
            }
        }
    }

    // ---------- editor ----------

    fun openEditor(id: Long?, prefill: String = "") { overlay = Overlay.Editor(id, prefill) }
    fun closeOverlay() { overlay = null }

    fun saveEditor(
        id: Long?, url: String, title: String, notes: String, tagsRaw: String,
        folderId: Long?, pinned: Boolean, favorite: Boolean, keepOffline: Boolean
    ) {
        viewModelScope.launch {
            val tags = parseTagInput(tagsRaw)
            if (id == null) {
                when (val r = repo.saveUrl(url, title, notes, tags, folderId, pinned, favorite, keepOffline)) {
                    is SaveResult.Added -> { overlay = null; say("Saved") }
                    is SaveResult.Duplicate -> { overlay = Overlay.Editor(r.id); say("Already saved. Opened the existing link") }
                    SaveResult.Invalid -> say("That doesn't look like a valid link")
                }
            } else {
                val cur = repo.link(id)
                if (cur == null) { overlay = null; return@launch }
                val updated = cur.copy(
                    title = title.trim(), notes = notes, tags = com.blacklabs.linkbin.data.tagsToString(tags),
                    folderId = folderId, pinned = pinned, favorite = favorite, keepOffline = keepOffline
                )
                if (!repo.updateWithUrl(updated, url)) {
                    say("Invalid link, or it is already saved")
                    return@launch
                }
                if (keepOffline && !cur.hasSnapshot) repo.setKeepOffline(id, true)
                if (!keepOffline && cur.hasSnapshot) repo.removeSnapshot(id)
                overlay = null
                say("Saved")
            }
        }
    }

    // ---------- folders / tags / rules ----------

    fun addFolder(name: String, parentId: Long? = null, iconKey: String = "") {
        if (name.isBlank()) return
        val icon = iconKey.ifEmpty { com.blacklabs.linkbin.data.IconCatalog.suggest(name) }
        viewModelScope.launch { repo.addFolder(name, parentId, icon) }
    }

    fun renameFolder(f: FolderEntity, name: String) {
        if (name.isBlank()) return
        viewModelScope.launch { repo.renameFolder(f, name) }
    }

    fun setFolderIcon(f: FolderEntity, iconKey: String, color: Long = f.color) {
        viewModelScope.launch { repo.updateFolder(f.copy(iconKey = iconKey, color = color)) }
    }

    fun moveFolder(f: FolderEntity, newParent: Long?) {
        if (newParent == f.id || (newParent != null && newParent in descendants(folders.value, f.id))) {
            say("A folder cannot go inside itself"); return
        }
        viewModelScope.launch { repo.moveFolder(f, newParent) }
        say("Folder moved")
    }

    fun deleteFolder(f: FolderEntity) {
        if (query.value.folderId == f.id) filterFolder(null)
        if (browseFolder == f.id) browseFolder = f.parentId
        viewModelScope.launch { repo.deleteFolder(f) }
        say("Folder deleted. Its links and sub-folders moved up one level")
    }

    /** "Work / Design / Icons" style label for pickers. */
    fun folderPath(id: Long?): String {
        if (id == null) return "None"
        val all = folders.value.associateBy { it.id }
        val parts = ArrayList<String>()
        var cur = all[id]; var guard = 0
        while (cur != null && guard++ < 64) { parts.add(0, cur.name); cur = cur.parentId?.let { all[it] } }
        return parts.joinToString(" / ").ifEmpty { "None" }
    }

    fun renameTag(old: String, new: String) {
        if (query.value.tag == old) filterTag(null)
        viewModelScope.launch { repo.renameTag(old, new) }
    }

    fun addRule(domain: String, mode: String, tag: String, folderId: Long?) {
        val d = domain.trim().lowercase().removePrefix("https://").removePrefix("http://").removePrefix("www.").substringBefore('/')
        if (d.isEmpty()) { say("Enter a domain like example.com"); return }
        viewModelScope.launch { repo.addRule(RuleEntity(domain = d, openMode = mode, autoTag = tag.trim(), autoFolderId = folderId)) }
    }

    fun deleteRule(r: RuleEntity) { viewModelScope.launch { repo.deleteRule(r) } }

    // ---------- import / export ----------

    fun exportTo(uri: Uri, format: String, ids: Set<Long>?) {
        val app = getApplication<Application>()
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                try {
                    val text = when (format) {
                        "csv" -> ImportExport.exportCsv(repo, ids)
                        "html" -> ImportExport.exportHtml(repo, ids)
                        else -> ImportExport.exportJson(repo, ids)
                    }
                    val out = app.contentResolver.openOutputStream(uri)
                    if (out == null) false else { out.use { it.write(text.toByteArray(Charsets.UTF_8)) }; true }
                } catch (e: Exception) {
                    false
                }
            }
            say(if (ok) "Export saved" else "Export failed")
        }
    }

    fun importFrom(uri: Uri) {
        val app = getApplication<Application>()
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                try {
                    val ins = app.contentResolver.openInputStream(uri)
                    if (ins == null) null else {
                        val text = ins.use { String(it.readBytes(), Charsets.UTF_8) }
                        ImportExport.import(repo, text)
                    }
                } catch (e: Exception) {
                    null
                }
            }
            importSummary = if (result == null) "Could not read that file."
            else "Added ${result.added}\nDuplicates skipped ${result.duplicates}\nInvalid rows ${result.invalid}"
            if (result != null && result.added > 0 && prefs.autoFetch) repo.fetchPending(30)
        }
    }

    // ---------- clipboard banner ----------

    fun checkClipboard(ctx: Context) {
        if (!prefs.clipboardDetect || locked) return
        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = try { cm.primaryClip } catch (e: Exception) { null }
        val text = if (clip != null && clip.itemCount > 0) clip.getItemAt(0).coerceToText(ctx)?.toString() else null
        val url = UrlUtils.extractUrl(text)
        if (url == null) { clipUrl = null; return }
        val normalized = UrlUtils.normalize(url)
        if (normalized == null || normalized == lastDismissedClip) return
        viewModelScope.launch {
            clipUrl = if (repo.findByRaw(url) == null) url else null
        }
    }

    fun dismissClip() {
        clipUrl?.let { lastDismissedClip = UrlUtils.normalize(it) }
        clipUrl = null
    }

    fun saveClip() {
        val url = clipUrl ?: return
        viewModelScope.launch {
            when (repo.saveUrl(url)) {
                is SaveResult.Added -> say("Saved")
                is SaveResult.Duplicate -> say("Already saved")
                SaveResult.Invalid -> say("That doesn't look like a valid link")
            }
        }
        dismissClip()
    }

    // ---------- lock ----------

    fun unlockWithPin(pin: String): Boolean {
        val ok = prefs.checkPin(pin)
        if (ok) locked = false
        return ok
    }

    fun unlockBiometric() { locked = false }

    fun lockNow() { if (prefs.lockEnabled && prefs.pinHash.isNotEmpty()) locked = true }

    fun onBackgrounded() { backgroundedAt = System.currentTimeMillis() }

    fun onForegrounded() {
        autoBackupIfDue()
        if (prefs.lockEnabled && prefs.pinHash.isNotEmpty() && backgroundedAt > 0 &&
            System.currentTimeMillis() - backgroundedAt > 30_000
        ) locked = true
    }

    fun enableLock(on: Boolean) {
        if (on && prefs.pinHash.isEmpty()) { say("Set a PIN first"); return }
        prefs.saveLockEnabled(on)
        if (!on) locked = false
    }

    fun setPin(pin: String) {
        if (pin.length !in 4..8 || !pin.all { it.isDigit() }) { say("PIN must be 4 to 8 digits"); return }
        prefs.setPin(pin)
        say("PIN saved")
    }

    fun removePin() {
        prefs.clearPin()
        prefs.saveLockEnabled(false)
        prefs.saveBiometric(false)
        locked = false
    }

    // ---------- backup / restore (everything in the app) ----------

    var backupStatus by mutableStateOf("")
    /** Live restore progress for the restore screens; null when no restore is running. */
    var restoreProgress by mutableStateOf<com.blacklabs.linkbin.backup.RestoreProgress?>(null)
        private set
    private var lastRestoreEmitAt = 0L
    private var lastRestoreStage: com.blacklabs.linkbin.backup.RestoreStage? = null
    private var lastRestorePercent = Int.MIN_VALUE

    /** Throttled sink for restore callbacks arriving from IO threads. */
    fun updateRestoreProgress(p: com.blacklabs.linkbin.backup.RestoreProgress) {
        val now = System.currentTimeMillis()
        val stageChanged = p.stage != lastRestoreStage
        val percentMoved = p.percent >= 0 && kotlin.math.abs(p.percent - lastRestorePercent) >= 1
        if (!stageChanged && !percentMoved && now - lastRestoreEmitAt < 100) return
        lastRestoreEmitAt = now
        lastRestoreStage = p.stage
        lastRestorePercent = p.percent
        viewModelScope.launch(Dispatchers.Main) {
            restoreProgress = p
            if (p.message.isNotBlank()) backupStatus = p.message
        }
    }

    fun clearRestoreProgress() {
        lastRestoreStage = null
        lastRestorePercent = Int.MIN_VALUE
        restoreProgress = null
    }

    var driveBackups by mutableStateOf<List<com.blacklabs.linkbin.backup.DriveBackup>>(emptyList())
    var driveLoaded by mutableStateOf(false)

    private val BM = com.blacklabs.linkbin.backup.BackupManager
    private val FB = com.blacklabs.linkbin.backup.FullBackup

    fun keepLocal(): Int = prefs.custom("backup.keepLocal", "5").toIntOrNull() ?: 5
    fun keepDrive(): Int = prefs.custom("backup.keepDrive", "5").toIntOrNull() ?: 5

    fun refreshBackups() { localBackups = BM.listLocal(getApplication()) }

    private fun busy(job: suspend () -> Unit) {
        if (backupBusy) { say("Please wait, a backup is already running"); return }
        viewModelScope.launch {
            backupBusy = true
            clearRestoreProgress()
            try {
                job()
                if (FB.hasPending(getApplication<Application>())) return@launch
            } catch (e: Exception) { say(e.message ?: "Something went wrong") }
            backupStatus = ""
            clearRestoreProgress()
            backupBusy = false
        }
    }

    private fun status(s: String) { viewModelScope.launch(Dispatchers.Main) { backupStatus = s } }

    /** Full backup (everything) on this phone. */
    fun backupNow() = busy {
        withContext(Dispatchers.IO) { BM.createLocalFull(getApplication(), repo, keepLocal()) { status(it) } }
        prefs.saveLastAutoBackup(System.currentTimeMillis())
        refreshBackups(); say("Full backup saved on this phone")
        note("backup", "Backup saved on this phone", "Links, files, apps, themes and settings", "page:BACKUP")
    }

    /** Full backup written to a file the user picked (Downloads, SD card, Drive app…). */
    fun saveBackupTo(uri: Uri) = busy {
        val app = getApplication<Application>()
        withContext(Dispatchers.IO) {
            val info = BM.counts(app, repo)
            app.contentResolver.openOutputStream(uri)?.use { FB.write(app, it, info) { s -> status(s) } } ?: throw Exception("Could not write there")
        }
        say("Backup file saved")
        note("backup", "Backup file saved", "Saved where you picked", "page:BACKUP")
    }

    fun deleteLocalBackup(b: com.blacklabs.linkbin.backup.LocalBackup) {
        b.file.delete(); refreshBackups(); say("Backup deleted")
    }

    fun shareLocalBackup(ctx: android.content.Context, b: com.blacklabs.linkbin.backup.LocalBackup) {
        try {
            val uri = androidx.core.content.FileProvider.getUriForFile(ctx, ctx.packageName + ".fileprovider", b.file)
            val send = android.content.Intent(android.content.Intent.ACTION_SEND).setType(if (b.full) "application/zip" else "application/json")
                .putExtra(android.content.Intent.EXTRA_STREAM, uri).addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
            ctx.startActivity(android.content.Intent.createChooser(send, "Share backup").addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) { say("Could not share this backup") }
    }

    /** Unpacks a full backup, then restarts LinkBin so it comes back exactly as it was. */
    private suspend fun stageAndRestart(totalBytes: Long = 0L, open: () -> java.io.InputStream) {
        val app = getApplication<Application>()
        updateRestoreProgress(
            com.blacklabs.linkbin.backup.RestoreProgress(
                com.blacklabs.linkbin.backup.RestoreStage.RESTORING,
                if (totalBytes > 0) 0 else -1, 0L, totalBytes, "Restoring your backup…"
            )
        )
        withContext(Dispatchers.IO) {
            open().use {
                FB.stage(app, it, { s -> status(s) }, { p -> updateRestoreProgress(p) }, totalBytes)
            }
        }
        updateRestoreProgress(
            com.blacklabs.linkbin.backup.RestoreProgress(
                com.blacklabs.linkbin.backup.RestoreStage.FINISHING, 100, totalBytes, totalBytes,
                "Restarting LinkBin…"
            )
        )
        status("Restarting LinkBin…")
        restartApp()
    }

    private fun restartApp() {
        val app = getApplication<Application>()
        val parent = object : android.os.Binder() {
            override fun onTransact(code: Int, data: android.os.Parcel, reply: android.os.Parcel?, flags: Int): Boolean {
                if (code == FIRST_CALL_TRANSACTION && getCallingUid() == android.os.Process.myUid()) {
                    android.os.Process.killProcess(android.os.Process.myPid())
                    return true
                }
                return false
            }
        }
        try {
            app.startActivity(android.content.Intent(app, com.blacklabs.linkbin.backup.RestoreActivity::class.java)
                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtras(android.os.Bundle().apply { putBinder("parent", parent) }))
        } catch (e: Exception) {
            FB.cancelPending(app)
            throw e
        }
    }

    fun restoreLocal(b: com.blacklabs.linkbin.backup.LocalBackup, replace: Boolean) = busy {
        if (b.full) stageAndRestart(b.file.length()) { b.file.inputStream() }
        else {
            val r = withContext(Dispatchers.IO) {
                BM.restoreLocal(repo, b.file, replace) { p -> updateRestoreProgress(p) }
            }
            if (page == Page.RESTORE) page = null
            importSummary = "Restored.\nAdded ${r.added}\nDuplicates skipped ${r.duplicates}"
        }
    }

    fun restoreFromFile(uri: Uri, replace: Boolean) = busy {
        val app = getApplication<Application>()
        val (head, fileBytes) = withContext(Dispatchers.IO) {
            val h = app.contentResolver.openInputStream(uri)?.use { s -> ByteArray(2).also { s.read(it) } }
            val size = try {
                app.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.SIZE), null, null, null)?.use { c ->
                    if (c.moveToFirst() && !c.isNull(0)) c.getLong(0) else 0L
                } ?: 0L
            } catch (_: Exception) { 0L }
            h to size
        }
        if (head == null) throw Exception("Could not read that file")
        if (FB.looksLikeZip(head)) {
            require(replace) { "Full backups cannot be merged. Choose Restore to replace your library." }
            stageAndRestart(fileBytes) { app.contentResolver.openInputStream(uri) ?: throw Exception("Could not read that file") }
        } else {
            updateRestoreProgress(
                com.blacklabs.linkbin.backup.RestoreProgress(
                    com.blacklabs.linkbin.backup.RestoreStage.RESTORING, -1, 0L, 0L,
                    "Restoring links and folders…"
                )
            )
            val text = withContext(Dispatchers.IO) { app.contentResolver.openInputStream(uri)?.use { String(it.readBytes(), Charsets.UTF_8) } } ?: throw Exception("Could not read that file")
            val r = withContext(Dispatchers.IO) { if (replace) ImportExport.restoreAll(repo, text) else ImportExport.import(repo, text) }
            if (page == Page.RESTORE) page = null
            importSummary = "Restored.\nAdded ${r.added}\nDuplicates skipped ${r.duplicates}"
        }
    }

    fun driveRefresh(token: String) {
        val owner = auth.account?.uid ?: return
        viewModelScope.launch {
            try {
                val backups = withContext(Dispatchers.IO) { BM.driveList(token) }
                if (owner == auth.account?.uid) { driveBackups = backups; driveLoaded = true }
            }
            catch (e: Exception) { say(e.message ?: "Could not read Google Drive") }
        }
    }

    fun driveBackup(token: String) = busy {
        withContext(Dispatchers.IO) { BM.driveUploadFull(getApplication(), repo, token, keepDrive()) { status(it) } }
        prefs.saveLastDriveBackup(System.currentTimeMillis())
        prefs.saveCustom("backup.driveNote", "")
        driveBackups = withContext(Dispatchers.IO) { BM.driveList(token) }; driveLoaded = true
        say("Everything is backed up to Google Drive")
    }

    fun driveRestore(token: String, b: com.blacklabs.linkbin.backup.DriveBackup, replace: Boolean) = busy {
        if (b.full) {
            // Download first (real byte progress), then unpack the local copy.
            val app = getApplication<Application>()
            val tmp = java.io.File(app.cacheDir, "drive-restore.zip")
            try {
                status("Downloading from Google Drive…")
                withContext(Dispatchers.IO) {
                    BM.driveDownload(token, b, tmp) { p -> updateRestoreProgress(p) }
                }
                stageAndRestart(tmp.length()) { tmp.inputStream() }
            } finally {
                tmp.delete()
            }
        } else {
            val r = withContext(Dispatchers.IO) {
                BM.driveRestoreLegacy(repo, token, b.id, replace, { p -> updateRestoreProgress(p) }, b.size)
            }
            if (page == Page.RESTORE) page = null
            importSummary = "Restored from Drive.\nAdded ${r.added}\nDuplicates skipped ${r.duplicates}"
        }
    }

    fun driveDelete(token: String, b: com.blacklabs.linkbin.backup.DriveBackup) = busy {
        withContext(Dispatchers.IO) { BM.driveDelete(token, b.id) }
        driveBackups = driveBackups.filter { it.id != b.id }
        say("Drive backup deleted")
    }

    /** Removes every link, folder and file. Settings stay. */
    fun eraseEverything() = busy {
        withContext(Dispatchers.IO) { repo.eraseEverything() }
        clearSelection(); filesFolder = null; browseFolder = null
        say("LinkBin is empty now")
    }

    /** Automatic backups run in the background on their own schedule; this just makes sure the check is queued. */
    fun autoBackupIfDue() { com.blacklabs.linkbin.backup.BackupWorker.schedule(getApplication()) }

    // ---------- files ----------

    fun importFiles(uris: List<Uri>, folderId: Long?) {
        if (uris.isEmpty()) return
        val app = getApplication<Application>()
        viewModelScope.launch {
            var ok = 0
            uris.forEach { if (repo.importFile(app, it, folderId) != null) ok++ }
            say(if (ok == uris.size) "$ok file(s) added" else "$ok of ${uris.size} file(s) added")
        }
    }

    /** Opens a file inside LinkBin when there is a built-in viewer or editor for it, else in another app. */
    fun openFile(ctx: android.content.Context, f: com.blacklabs.linkbin.data.FileEntity) {
        if (!java.io.File(f.path).exists()) { say("That file is missing"); return }
        if (prefs.openInside && com.blacklabs.linkbin.ui.viewer.Viewers.supports(f)) overlay = Overlay.Viewer(f.id)
        else openExternally(ctx, f)
    }

    fun openExternally(ctx: android.content.Context, f: com.blacklabs.linkbin.data.FileEntity) {
        val file = java.io.File(f.path)
        if (!file.exists()) { say("That file is missing"); return }
        try {
            val uri = androidx.core.content.FileProvider.getUriForFile(ctx, ctx.packageName + ".fileprovider", file)
            val i = android.content.Intent(android.content.Intent.ACTION_VIEW)
                .setDataAndType(uri, f.mime.ifBlank { "*/*" })
                .addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            ctx.startActivity(android.content.Intent.createChooser(i, "Open with").addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) { say("No app on this phone can open this file") }
    }

    fun shareFile(ctx: android.content.Context, f: com.blacklabs.linkbin.data.FileEntity) {
        val file = java.io.File(f.path)
        if (!file.exists()) { say("That file is missing"); return }
        try {
            val uri = androidx.core.content.FileProvider.getUriForFile(ctx, ctx.packageName + ".fileprovider", file)
            val i = android.content.Intent(android.content.Intent.ACTION_SEND).setType(f.mime.ifBlank { "*/*" })
                .putExtra(android.content.Intent.EXTRA_STREAM, uri)
                .addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
            ctx.startActivity(android.content.Intent.createChooser(i, "Share ${f.name}").addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) { say("Could not share this file") }
    }

    // ---------- many at once (multi-select) ----------

    fun shareFiles(ctx: android.content.Context, list: List<com.blacklabs.linkbin.data.FileEntity>) {
        val uris = ArrayList<android.net.Uri>()
        list.forEach { f ->
            val file = java.io.File(f.path)
            if (file.exists()) try { uris.add(androidx.core.content.FileProvider.getUriForFile(ctx, ctx.packageName + ".fileprovider", file)) } catch (_: Exception) { }
        }
        if (uris.isEmpty()) { say("Nothing to share"); return }
        try {
            val i = if (uris.size == 1) android.content.Intent(android.content.Intent.ACTION_SEND).putExtra(android.content.Intent.EXTRA_STREAM, uris[0])
            else android.content.Intent(android.content.Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(android.content.Intent.EXTRA_STREAM, uris)
            val mimes = list.map { it.mime.ifBlank { "*/*" } }.distinct()
            i.setType(if (mimes.size == 1) mimes[0] else "*/*").addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
            ctx.startActivity(android.content.Intent.createChooser(i, "Share ${uris.size} file(s)").addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) { say("Could not share these files") }
    }

    fun deleteFiles(list: List<com.blacklabs.linkbin.data.FileEntity>) {
        viewModelScope.launch { list.forEach { repo.deleteFile(it) } }
        say("${list.size} file(s) deleted")
    }

    fun moveFiles(list: List<com.blacklabs.linkbin.data.FileEntity>, folderId: Long?) {
        viewModelScope.launch { list.forEach { repo.moveFile(it, folderId) } }
        say("${list.size} file(s) moved")
    }

    /** Copies files out of LinkBin into a folder the user picked on the phone. */
    fun exportFilesToTree(list: List<com.blacklabs.linkbin.data.FileEntity>, tree: android.net.Uri) {
        val app = getApplication<Application>()
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                var n = 0
                try {
                    val dir = android.provider.DocumentsContract.buildDocumentUriUsingTree(tree, android.provider.DocumentsContract.getTreeDocumentId(tree))
                    list.forEach { f ->
                        try {
                            val out = android.provider.DocumentsContract.createDocument(app.contentResolver, dir, f.mime.ifBlank { "application/octet-stream" }, f.name)
                            if (out != null) {
                                app.contentResolver.openOutputStream(out)?.use { o -> java.io.File(f.path).inputStream().use { it.copyTo(o) } }
                                n++
                            }
                        } catch (_: Exception) { }
                    }
                } catch (_: Exception) { }
                n
            }
            say("Saved $ok of ${list.size} file(s) to your phone")
        }
    }

    fun moveFolders(list: List<FolderEntity>, parent: Long?) {
        val bad = list.any { f -> parent == f.id || (parent != null && parent in descendants(folders.value, f.id)) }
        if (bad) { say("A folder cannot go inside itself"); return }
        viewModelScope.launch { list.forEach { repo.moveFolder(it, parent) } }
        say("${list.size} folder(s) moved")
    }

    /** [deep] = also delete every link, file and sub-folder inside; otherwise they move up a level. */
    fun deleteFolders(list: List<FolderEntity>, deep: Boolean) {
        val ids = list.map { it.id }.toSet()
        if (query.value.folderId in ids) filterFolder(null)
        if (browseFolder in ids) browseFolder = null
        if (filesFolder in ids) filesFolder = null
        viewModelScope.launch { list.forEach { if (deep) repo.deleteFolderDeep(it) else repo.deleteFolder(it) } }
        say(if (deep) "${list.size} folder(s) deleted with everything inside" else "${list.size} folder(s) deleted; what was inside moved up")
    }

    fun shareFolderLinks(ctx: Context, list: List<FolderEntity>) {
        val all = folders.value
        val ids = list.flatMap { descendants(all, it.id) + it.id }.toSet()
        val inside = allLinks.value.filter { it.folderId in ids }
        if (inside.isEmpty()) { say("These folders have no links"); return }
        shareLinks(ctx, inside)
    }

    fun renameFile(f: com.blacklabs.linkbin.data.FileEntity, name: String) {
        if (name.isBlank()) return
        viewModelScope.launch { repo.renameFile(f, name) }
    }
    fun moveFile(f: com.blacklabs.linkbin.data.FileEntity, folderId: Long?) { viewModelScope.launch { repo.moveFile(f, folderId) }; say("File moved") }
    fun deleteFile(f: com.blacklabs.linkbin.data.FileEntity) { viewModelScope.launch { repo.deleteFile(f) }; say("File deleted") }

    /** Home screen quick-save box. */
    fun quickSave(text: String) {
        val url = com.blacklabs.linkbin.data.UrlUtils.extractUrl(text)
        if (url == null) { say("That doesn't look like a link"); return }
        viewModelScope.launch {
            val r = repo.saveUrl(url, folderId = null)
            say(when (r) {
                is com.blacklabs.linkbin.data.SaveResult.Added -> "Link saved"
                is com.blacklabs.linkbin.data.SaveResult.Duplicate -> "Already saved"
                com.blacklabs.linkbin.data.SaveResult.Invalid -> "That doesn't look like a valid link"
            })
        }
    }

    // ---------- v0.1: tabs, office files, library helpers ----------

    fun barKey(): String = tabKey(tab)

    fun selectBar(key: String) {
        if (key == "backup") { page = Page.BACKUP; return }
        val t = tabFor(key)
        if (t == Tab.FILES && tab == Tab.FILES) { filesFolder = null; filesKinds = emptySet() }
        tab = t
    }

    fun openKinds(vararg k: String) { filesFolder = null; filesKinds = k.toSet(); tab = Tab.FILES }

    fun say(msg: String, @Suppress("UNUSED_PARAMETER") long: Boolean = false) { snack = SnackEvent(msg) }

    suspend fun fileById(id: Long): com.blacklabs.linkbin.data.FileEntity? = repo.file(id)

    /** New Excel sheet or Word document, created in the folder you are in and opened straight away. */
    fun newOffice(kind: String, folderId: Long? = null) {
        val app = getApplication<Application>()
        val stamp = java.text.SimpleDateFormat("yyyy-MM-dd HH.mm", java.util.Locale.US).format(java.util.Date())
        viewModelScope.launch {
            try {
                val f = when (kind) {
                    "sheet" -> repo.createFile(app, "Sheet $stamp.xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", folderId) {
                        com.blacklabs.linkbin.office.Xlsx.write(it, com.blacklabs.linkbin.office.Workbook.blank())
                    }
                    else -> repo.createFile(app, "Document $stamp.docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document", folderId) {
                        com.blacklabs.linkbin.office.Docx.write(it, com.blacklabs.linkbin.office.DocModel.blank())
                    }
                }
                overlay = Overlay.Viewer(f.id)
            } catch (e: Exception) { say("Could not create the file") }
        }
    }

    /** Puts a file from disk into the library (and optionally removes the original). */
    fun addToLibrary(src: java.io.File, name: String, mime: String, folderId: Long?, move: Boolean = false, open: Boolean = false, message: String? = null) {
        val app = getApplication<Application>()
        viewModelScope.launch {
            try {
                val f = repo.addLocalFile(app, src, name, mime, folderId, move)
                if (open) overlay = Overlay.Viewer(f.id)
                if (message != null) say(message)
            } catch (e: Exception) { say("Could not save the file") }
        }
    }

    suspend fun addToLibraryNow(src: java.io.File, name: String, mime: String, folderId: Long?, move: Boolean = false): com.blacklabs.linkbin.data.FileEntity =
        repo.addLocalFile(getApplication(), src, name, mime, folderId, move)

    fun fileChanged(f: com.blacklabs.linkbin.data.FileEntity) { viewModelScope.launch { repo.touchFile(f) } }

    /** Copies a library file out to any place on the phone (picked with the system file chooser). */
    fun exportFileTo(f: com.blacklabs.linkbin.data.FileEntity, uri: Uri) {
        val app = getApplication<Application>()
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                try {
                    app.contentResolver.openOutputStream(uri)?.use { out -> java.io.File(f.path).inputStream().use { it.copyTo(out) } } != null
                } catch (e: Exception) { false }
            }
            say(if (ok) "Saved to your phone" else "Could not save the file")
        }
    }

    /** Imports picked files and opens the first one (used by "Open from phone" in the editors). */
    fun importAndOpen(uris: List<Uri>, folderId: Long?) {
        if (uris.isEmpty()) return
        val app = getApplication<Application>()
        viewModelScope.launch {
            var first: com.blacklabs.linkbin.data.FileEntity? = null
            uris.forEach { u -> val f = repo.importFile(app, u, folderId); if (first == null) first = f }
            first?.let { overlay = Overlay.Viewer(it.id) } ?: say("Could not open that file")
        }
    }

    /** "Link" button and the paste box on Home: a link is saved, anything else opens the editor. */
    fun quickInput(text: String) {
        if (text.isBlank()) { openEditor(null); return }
        if (com.blacklabs.linkbin.data.UrlUtils.extractUrl(text) != null) quickSave(text)
        else { clearFilters(); setText(text.trim()); tab = Tab.VAULT }
    }

    // ---------- PDF helpers ----------

    private fun stampName(prefix: String) = prefix + " " + java.text.SimpleDateFormat("yyyy-MM-dd HH.mm", java.util.Locale.US).format(java.util.Date()) + ".pdf"

    /** Photos picked from the phone become one PDF in LinkBin. */
    fun imagesUrisToPdf(uris: List<Uri>, folderId: Long? = null) {
        if (uris.isEmpty()) return
        val app = getApplication<Application>()
        viewModelScope.launch {
            say("Making the PDF…")
            val out = java.io.File(app.cacheDir, stampName("Photos"))
            val ok = withContext(Dispatchers.IO) {
                try {
                    com.blacklabs.linkbin.office.OfficePdf.imagesToPdf(uris.asSequence().map { requireNotNull(com.blacklabs.linkbin.office.OfficePdf.loadUpright(app, it, 2000)) }, out); true
                } catch (e: Throwable) { false }
            }
            if (ok) { val f = repo.addLocalFile(app, out, out.name, "application/pdf", folderId, move = true); overlay = Overlay.Viewer(f.id) } else say("Could not make the PDF")
        }
    }

    fun imagesFilesToPdf(files: List<com.blacklabs.linkbin.data.FileEntity>) {
        if (files.isEmpty()) return
        val app = getApplication<Application>()
        viewModelScope.launch {
            say("Making the PDF…")
            val out = java.io.File(app.cacheDir, stampName("Photos"))
            val ok = withContext(Dispatchers.IO) {
                try {
                    com.blacklabs.linkbin.office.OfficePdf.imagesToPdf(files.asSequence().mapNotNull { com.blacklabs.linkbin.office.OfficePdf.loadUpright(java.io.File(it.path), 2000) }, out); true
                } catch (e: Throwable) { false }
            }
            if (ok) { val f = repo.addLocalFile(app, out, out.name, "application/pdf", files.first().folderId, move = true); overlay = Overlay.Viewer(f.id) } else say("Could not make the PDF")
        }
    }

    fun mergePdfUris(uris: List<Uri>) {
        if (uris.size < 2) { say("Pick two or more PDFs"); return }
        val app = getApplication<Application>()
        viewModelScope.launch {
            say("Merging…")
            val out = java.io.File(app.cacheDir, stampName("Merged"))
            val ok = withContext(Dispatchers.IO) {
                val parts = mutableListOf<java.io.File>()
                try {
                    for (uri in uris) {
                        val part = java.io.File.createTempFile("merge-", ".pdf", app.cacheDir)
                        parts.add(part)
                        requireNotNull(app.contentResolver.openInputStream(uri)).use { input ->
                            part.outputStream().use { input.copyTo(it) }
                        }
                        require(com.blacklabs.linkbin.office.OfficePdf.pageCount(part) > 0)
                    }
                    com.blacklabs.linkbin.office.OfficePdf.merge(parts, out)
                    true
                } catch (e: Exception) {
                    out.delete()
                    false
                } finally {
                    parts.forEach { it.delete() }
                }
            }
            if (ok) { val f = repo.addLocalFile(app, out, out.name, "application/pdf", null, move = true); overlay = Overlay.Viewer(f.id) } else say("Could not merge these PDFs")
        }
    }

    /** Imports picked photos / videos and opens the photo or video editor on them. */
    fun importAndEdit(uris: List<Uri>, video: Boolean) {
        if (uris.isEmpty()) return
        val app = getApplication<Application>()
        viewModelScope.launch {
            val ids = uris.mapNotNull { repo.importFile(app, it, null)?.id }
            if (ids.isEmpty()) { say("Could not open that file"); return@launch }
            overlay = if (video) Overlay.VideoEdit(ids) else Overlay.ImageEdit(ids.first())
        }
    }

    /** Chrome / browser bookmarks file (HTML export or Chrome's Bookmarks JSON). */
    fun importBookmarks(uri: Uri) {
        val app = getApplication<Application>()
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                try {
                    val text = app.contentResolver.openInputStream(uri)?.use { String(it.readBytes(), Charsets.UTF_8) }
                    if (text == null) null else com.blacklabs.linkbin.data.ImportExport.importBookmarks(repo, text)
                } catch (e: Exception) { null }
            }
            importSummary = if (result == null) "Could not read that bookmarks file."
            else "Bookmarks imported.\nAdded ${result.added}\nAlready saved ${result.duplicates}\nSkipped ${result.invalid}"
            if (result != null && result.added > 0 && prefs.autoFetch) repo.fetchPending(40)
        }
    }
}
