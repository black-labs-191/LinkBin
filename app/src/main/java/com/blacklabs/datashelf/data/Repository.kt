package com.blacklabs.datashelf.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

sealed interface SaveResult {
    data class Added(val id: Long) : SaveResult
    data class Duplicate(val id: Long) : SaveResult
    object Invalid : SaveResult
}

class Repository(
    private val db: AppDb,
    private val prefs: Prefs,
    private val scope: CoroutineScope
) {
    private val links = db.links()
    private val folders = db.folders()
    private val rules = db.rules()
    private val snapshots = db.snapshots()
    private val files = db.files()

    fun observeLinks(): Flow<List<LinkEntity>> = links.observeAll()
    fun observeLink(id: Long): Flow<LinkEntity?> = links.observe(id)
    fun observeFolders(): Flow<List<FolderEntity>> = folders.observeAll()
    fun observeFiles(): Flow<List<FileEntity>> = files.observeAll()
    fun observeRules(): Flow<List<RuleEntity>> = rules.observeAll()

    suspend fun allLinks(): List<LinkEntity> = links.getAll()
    suspend fun linksByIds(ids: Collection<Long>): List<LinkEntity> =
        if (ids.isEmpty()) emptyList() else links.getMany(ids.toList())
    suspend fun link(id: Long): LinkEntity? = links.get(id)
    suspend fun findByRaw(raw: String): LinkEntity? {
        val n = UrlUtils.normalize(raw) ?: return null
        return links.findByUrl(n)
    }
    suspend fun allFolders(): List<FolderEntity> = folders.getAll()
    suspend fun allRules(): List<RuleEntity> = rules.getAll()
    suspend fun snapshotText(id: Long): String? = snapshots.get(id)?.text

    // ---------- saving ----------

    suspend fun saveUrl(
        raw: String,
        title: String? = null,
        notes: String = "",
        tags: List<String> = emptyList(),
        folderId: Long? = null,
        pinned: Boolean = false,
        favorite: Boolean = false,
        keepOffline: Boolean? = null
    ): SaveResult {
        val cleaned = UrlUtils.clean(raw) ?: return SaveResult.Invalid
        val normalized = UrlUtils.normalize(raw) ?: return SaveResult.Invalid
        links.findByUrl(normalized)?.let { return SaveResult.Duplicate(it.id) }

        val domain = UrlUtils.domainOf(cleaned)
        val ruleTags = mutableListOf<String>()
        var folder = folderId
        for (r in rules.getAll()) {
            if (UrlUtils.hostMatches(domain, r.domain)) {
                if (r.autoTag.isNotBlank()) ruleTags.addAll(parseTagInput(r.autoTag))
                if (folder == null && r.autoFolderId != null) folder = r.autoFolderId
            }
        }
        val offline = keepOffline ?: prefs.offlineDefault
        val entity = LinkEntity(
            url = cleaned,
            normalizedUrl = normalized,
            title = title?.trim().orEmpty(),
            domain = domain,
            notes = notes,
            tags = tagsToString(tags + ruleTags),
            folderId = folder,
            pinned = pinned,
            favorite = favorite,
            keepOffline = offline,
            metaStatus = if (prefs.autoFetch) 0 else 1
        )
        val id = links.insert(entity)
        if (id == -1L) {
            val existing = links.findByUrl(normalized)
            return if (existing != null) SaveResult.Duplicate(existing.id) else SaveResult.Invalid
        }
        if (prefs.autoFetch) scope.launch { refreshMetadata(id) }
        return SaveResult.Added(id)
    }

    /** Used by import. Never hits the network. */
    suspend fun importLink(
        url: String,
        title: String,
        description: String,
        notes: String,
        tags: List<String>,
        folderName: String?,
        pinned: Boolean,
        favorite: Boolean,
        archived: Boolean,
        read: Boolean,
        openCount: Int,
        createdAt: Long,
        keepOffline: Boolean = false,
        imageUrl: String = "",
        faviconUrl: String = ""
    ): SaveResult {
        val cleaned = UrlUtils.clean(url) ?: return SaveResult.Invalid
        val normalized = UrlUtils.normalize(url) ?: return SaveResult.Invalid
        links.findByUrl(normalized)?.let { return SaveResult.Duplicate(it.id) }
        val folderId = folderName?.trim()?.takeIf { it.isNotEmpty() }?.let { findOrCreateFolder(it) }
        val entity = LinkEntity(
            url = cleaned,
            normalizedUrl = normalized,
            title = title,
            description = description,
            domain = UrlUtils.domainOf(cleaned),
            faviconUrl = faviconUrl,
            imageUrl = imageUrl,
            notes = notes,
            tags = tagsToString(tags),
            folderId = folderId,
            pinned = pinned,
            favorite = favorite,
            archived = archived,
            read = read,
            openCount = openCount,
            createdAt = if (createdAt > 0) createdAt else System.currentTimeMillis(),
            keepOffline = keepOffline,
            metaStatus = if (title.isNotBlank()) 1 else 0
        )
        val id = links.insert(entity)
        return if (id == -1L) SaveResult.Duplicate(0) else SaveResult.Added(id)
    }

    /** Accepts a plain name or a path such as "Work/Design/Icons"; creates any missing level. */
    suspend fun findOrCreateFolder(path: String): Long {
        var parent: Long? = null
        var last = 0L
        for (seg in path.split('/').map { it.trim() }.filter { it.isNotEmpty() }) {
            val existing = folders.getAll().firstOrNull { it.parentId == parent && it.name.equals(seg, ignoreCase = true) }
            last = existing?.id ?: folders.insert(FolderEntity(name = seg, parentId = parent, iconKey = IconCatalog.suggest(seg)))
            parent = last
        }
        return last
    }

    suspend fun update(link: LinkEntity) {
        val normalized = UrlUtils.normalize(link.url)
        val fixed = if (normalized != null) {
            link.copy(normalizedUrl = normalized, domain = UrlUtils.domainOf(link.url))
        } else link
        links.update(fixed)
    }

    /** Edits url too; returns false when the new URL is invalid or already saved. */
    suspend fun updateWithUrl(link: LinkEntity, newUrl: String): Boolean {
        val cleaned = UrlUtils.clean(newUrl) ?: return false
        val normalized = UrlUtils.normalize(newUrl) ?: return false
        val clash = links.findByUrl(normalized)
        if (clash != null && clash.id != link.id) return false
        val changed = normalized != link.normalizedUrl
        links.update(
            link.copy(
                url = cleaned, normalizedUrl = normalized, domain = UrlUtils.domainOf(cleaned),
                metaStatus = if (changed && prefs.autoFetch) 0 else link.metaStatus
            )
        )
        if (changed && prefs.autoFetch) scope.launch { refreshMetadata(link.id) }
        return true
    }

    suspend fun restore(list: List<LinkEntity>) {
        list.forEach { links.upsert(it) }
    }

    suspend fun delete(ids: Collection<Long>) {
        if (ids.isEmpty()) return
        val l = ids.toList()
        snapshots.delete(l)
        links.delete(l)
    }

    private suspend fun mutate(ids: Collection<Long>, block: (LinkEntity) -> LinkEntity) {
        val items = linksByIds(ids)
        if (items.isNotEmpty()) links.updateAll(items.map(block))
    }

    suspend fun setPinned(ids: Collection<Long>, v: Boolean) = mutate(ids) { it.copy(pinned = v) }
    suspend fun setFavorite(ids: Collection<Long>, v: Boolean) = mutate(ids) { it.copy(favorite = v) }
    suspend fun setArchived(ids: Collection<Long>, v: Boolean) = mutate(ids) { it.copy(archived = v) }
    suspend fun setRead(ids: Collection<Long>, v: Boolean) = mutate(ids) { it.copy(read = v) }
    suspend fun moveTo(ids: Collection<Long>, folderId: Long?) = mutate(ids) { it.copy(folderId = folderId) }
    suspend fun addTags(ids: Collection<Long>, tags: List<String>) =
        mutate(ids) { it.copy(tags = tagsToString(it.tagList() + tags)) }

    suspend fun markOpened(id: Long) {
        val l = links.get(id) ?: return
        links.update(l.copy(openCount = l.openCount + 1, lastOpenedAt = System.currentTimeMillis(), read = true))
    }

    suspend fun renameTag(old: String, new: String) {
        val o = normalizeTag(old)
        val n = normalizeTag(new)
        val affected = links.getAll().filter { o in it.tagList() }
        links.updateAll(affected.map { l ->
            val replaced = l.tagList().map { if (it == o) n else it }.filter { it.isNotEmpty() }
            l.copy(tags = tagsToString(replaced))
        })
    }

    // ---------- folders / rules ----------

    suspend fun addFolder(name: String, parentId: Long? = null, iconKey: String = ""): Long =
        folders.insert(FolderEntity(name = name.trim().replace('/', '-'), parentId = parentId, iconKey = iconKey.ifEmpty { IconCatalog.suggest(name.trim()) }))
    suspend fun renameFolder(folder: FolderEntity, name: String) = folders.update(folder.copy(name = name.trim().replace('/', '-')))
    suspend fun updateFolder(folder: FolderEntity) = folders.update(folder)
    /** Links and sub-folders move up one level, nothing is lost. */
    suspend fun deleteFolder(folder: FolderEntity) {
        folders.moveLinks(folder.id, folder.parentId)
        files.moveAll(folder.id, folder.parentId)
        folders.reparent(folder.id, folder.parentId)
        folders.delete(folder)
    }
    suspend fun moveFolder(folder: FolderEntity, newParent: Long?) = folders.update(folder.copy(parentId = newParent))

    suspend fun allFiles(): List<FileEntity> = files.getAll()

    /** After a restore from another phone, point stored files at this phone's app folder. */
    suspend fun fixFilePaths(oldRoot: String, newRoot: String) {
        files.getAll().forEach { f ->
            if (f.path.startsWith(oldRoot)) files.update(f.copy(path = newRoot + f.path.removePrefix(oldRoot)))
        }
    }

    /** Deletes a folder with everything inside it: sub-folders, links and files. */
    suspend fun deleteFolderDeep(folder: FolderEntity) {
        val all = folders.getAll()
        val ids = mutableSetOf(folder.id)
        var grew = true
        while (grew) { grew = false; for (f in all) if (f.parentId in ids && ids.add(f.id)) grew = true }
        delete(links.getAll().filter { it.folderId in ids }.map { it.id })
        files.getAll().filter { it.folderId in ids }.forEach { deleteFile(it) }
        all.filter { it.id in ids }.sortedByDescending { depthOf(it, all) }.forEach { folders.delete(it) }
    }

    /** Copies links into a folder. A copy is the same address saved a second time, so it gets its own entry. */
    suspend fun copyLinks(ids: Collection<Long>, folderId: Long?): Int {
        var n = 0
        linksByIds(ids).forEach { l ->
            val key = l.normalizedUrl.substringBefore("#lbcopy=") + "#lbcopy=" + System.nanoTime()
            if (links.insert(l.copy(id = 0, folderId = folderId, normalizedUrl = key, createdAt = System.currentTimeMillis())) > 0) n++
        }
        return n
    }

    /** Copies a file of the library (a real second copy on disk). */
    suspend fun copyFile(ctx: Context, f: FileEntity, folderId: Long?): FileEntity? =
        try { addLocalFile(ctx, File(f.path), f.name, f.mime, folderId, move = false) } catch (e: Exception) { null }

    /** Copies a folder with all its sub-folders, links and files into [parent]. Returns the new folder's id. */
    suspend fun copyFolderDeep(ctx: Context, folder: FolderEntity, parent: Long?): Long {
        val all = folders.getAll()
        val allLinks = links.getAll()
        val allFiles = files.getAll()
        suspend fun copy(f: FolderEntity, p: Long?, top: Boolean): Long {
            val name = if (top && p == f.parentId) f.name + " (copy)" else f.name
            val nid = folders.insert(f.copy(id = 0, parentId = p, name = name, createdAt = System.currentTimeMillis()))
            copyLinks(allLinks.filter { it.folderId == f.id }.map { it.id }, nid)
            allFiles.filter { it.folderId == f.id }.forEach { copyFile(ctx, it, nid) }
            all.filter { it.parentId == f.id }.forEach { copy(it, nid, false) }
            return nid
        }
        return copy(folder, parent, true)
    }

    private fun depthOf(f: FolderEntity, all: List<FolderEntity>): Int {
        var d = 0
        var p = f.parentId
        while (p != null && d < 64) { d++; p = all.firstOrNull { it.id == p }?.parentId }
        return d
    }

    /** Removes every link, folder, rule and file from LinkBin (settings stay). */
    suspend fun eraseEverything() {
        clearAll()
        files.getAll().forEach { deleteFile(it) }
    }

    /** Wipes folders/links/rules before a full restore. */
    suspend fun clearAll() {
        delete(links.getAll().map { it.id })
        folders.getAll().forEach { folders.delete(it) }
        rules.getAll().forEach { rules.delete(it) }
    }

    suspend fun addRule(rule: RuleEntity) { rules.insert(rule) }
    suspend fun deleteRule(rule: RuleEntity) = rules.delete(rule)

    // ---------- metadata & offline ----------

    suspend fun refreshMetadata(id: Long, forceSnapshot: Boolean = false): Boolean {
        val l = links.get(id) ?: return false
        val wantText = l.keepOffline || forceSnapshot
        val meta = MetadataFetcher.fetch(l.url, wantText)
        val current = links.get(id) ?: return false
        if (meta == null) {
            links.update(current.copy(metaStatus = 2))
            return false
        }
        links.update(
            current.copy(
                title = if (current.title.isBlank()) meta.title.orEmpty() else current.title,
                description = if (meta.description != null) meta.description else current.description,
                imageUrl = meta.image ?: current.imageUrl,
                faviconUrl = meta.favicon ?: current.faviconUrl,
                metaStatus = 1,
                hasSnapshot = current.hasSnapshot || !meta.text.isNullOrBlank()
            )
        )
        if (!meta.text.isNullOrBlank()) snapshots.upsert(SnapshotEntity(id, meta.text))
        return true
    }

    suspend fun setKeepOffline(id: Long, keep: Boolean) {
        val l = links.get(id) ?: return
        links.update(l.copy(keepOffline = keep))
        if (keep && !l.hasSnapshot) refreshMetadata(id, forceSnapshot = true)
    }

    suspend fun removeSnapshot(id: Long) {
        snapshots.delete(listOf(id))
        val l = links.get(id) ?: return
        links.update(l.copy(hasSnapshot = false, keepOffline = false))
    }

    /** Fetches details for links saved while offline / imported without titles. */
    suspend fun fetchPending(limit: Int = 30): Int {
        var done = 0
        for (l in links.pending(limit)) {
            if (refreshMetadata(l.id)) done++
        }
        return done
    }

    // ---------- files ----------

    fun kindOf(name: String, mime: String): String {
        val ext = name.substringAfterLast('.', "").lowercase()
        return when {
            ext == "pdf" || mime == "application/pdf" -> "pdf"
            ext in setOf("doc", "docx", "odt", "txt", "rtf", "md", "ppt", "pptx", "odp") -> "doc"
            ext in setOf("xls", "xlsx", "csv", "ods", "tsv") -> "sheet"
            ext in setOf("jpg", "jpeg", "png", "gif", "webp", "bmp", "heic", "svg") || mime.startsWith("image/") -> "image"
            ext in setOf("mp4", "mkv", "avi", "mov", "3gp", "webm") || mime.startsWith("video/") -> "video"
            ext in setOf("mp3", "wav", "m4a", "aac", "ogg", "flac") || mime.startsWith("audio/") -> "audio"
            ext in setOf("apk", "xapk", "apks", "apkm") -> "apk"
            ext in setOf("zip", "rar", "7z", "tar", "gz", "tgz", "bz2", "tbz2", "xz", "txz", "lzma", "cab", "jar", "z", "lz4", "cpio", "ar", "arj") -> "archive"
            else -> "other"
        }
    }

    /** Copies a picked file into LinkBin's private storage and records it. */
    suspend fun importFile(ctx: Context, uri: Uri, folderId: Long?): FileEntity? = withContext(Dispatchers.IO) {
        val cr = ctx.contentResolver
        var name = "file"
        cr.query(uri, null, null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val ni = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (ni >= 0) name = c.getString(ni) ?: name
            }
        }
        val mime = cr.getType(uri) ?: "application/octet-stream"
        val dir = File(ctx.filesDir, "files").apply { mkdirs() }
        val dest = File(dir, System.currentTimeMillis().toString() + "_" + name.replace('/', '_'))
        val ok = try {
            cr.openInputStream(uri)?.use { input -> dest.outputStream().use { out -> input.copyTo(out) } } != null
        } catch (e: Exception) { false }
        if (!ok) { dest.delete(); return@withContext null }
        val e = FileEntity(name = name, path = dest.absolutePath, mime = mime, size = dest.length(), kind = kindOf(name, mime), folderId = folderId)
        e.copy(id = files.insert(e))
    }

    suspend fun file(id: Long): FileEntity? = files.get(id)

    /** Adds a file that already exists on disk (an APK backup, an edited photo, a new sheet) to the library. */
    suspend fun addLocalFile(ctx: Context, src: File, name: String, mime: String, folderId: Long?, move: Boolean = false): FileEntity =
        withContext(Dispatchers.IO) {
            val dir = File(ctx.filesDir, "files").apply { mkdirs() }
            val dest = File(dir, System.currentTimeMillis().toString() + "_" + name.replace('/', '_'))
            if (move) {
                if (!src.renameTo(dest)) { src.copyTo(dest, true); src.delete() }
            } else src.copyTo(dest, true)
            val e = FileEntity(name = name, path = dest.absolutePath, mime = mime, size = dest.length(), kind = kindOf(name, mime), folderId = folderId)
            e.copy(id = files.insert(e))
        }

    /** Creates a new file in the library, letting `write` fill it. */
    suspend fun createFile(ctx: Context, name: String, mime: String, folderId: Long?, write: (File) -> Unit): FileEntity =
        withContext(Dispatchers.IO) {
            val dir = File(ctx.filesDir, "files").apply { mkdirs() }
            val dest = File(dir, System.currentTimeMillis().toString() + "_" + name.replace('/', '_'))
            write(dest)
            val e = FileEntity(name = name, path = dest.absolutePath, mime = mime, size = dest.length(), kind = kindOf(name, mime), folderId = folderId)
            e.copy(id = files.insert(e))
        }

    /** Call after a file was changed on disk so its size and date are fresh. */
    suspend fun touchFile(f: FileEntity): FileEntity {
        val n = f.copy(size = File(f.path).length())
        files.update(n)
        return n
    }

    suspend fun renameFile(f: FileEntity, name: String) = files.update(f.copy(name = name.trim().replace('/', '-')))
    suspend fun moveFile(f: FileEntity, folderId: Long?) = files.update(f.copy(folderId = folderId))
    suspend fun deleteFile(f: FileEntity) {
        withContext(Dispatchers.IO) { try { File(f.path).delete() } catch (_: Exception) { } }
        files.delete(f)
    }
}
