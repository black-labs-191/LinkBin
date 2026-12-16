package com.blacklabs.datashelf.data

import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ImportResult(val added: Int, val duplicates: Int, val invalid: Int)

object ImportExport {

    // ---------------- export ----------------

    private fun folderPath(f: FolderEntity, all: Map<Long, FolderEntity>): String {
        val parts = ArrayList<String>()
        var cur: FolderEntity? = f
        var guard = 0
        while (cur != null && guard++ < 64) { parts.add(0, cur.name); cur = cur.parentId?.let { all[it] } }
        return parts.joinToString("/")
    }

    suspend fun exportJson(repo: Repository, ids: Set<Long>?): String {
        val folders = repo.allFolders().associateBy { it.id }
        val all = repo.allLinks().filter { ids == null || it.id in ids }
        val root = JSONObject()
        root.put("app", "datashelf")
        root.put("version", 2)
        root.put("exportedAt", System.currentTimeMillis())
        val arr = JSONArray()
        for (l in all) {
            val o = JSONObject()
            o.put("url", l.url)
            o.put("title", l.title)
            o.put("description", l.description)
            o.put("notes", l.notes)
            o.put("tags", JSONArray(l.tagList()))
            o.put("folder", l.folderId?.let { id -> folders[id]?.let { folderPath(it, folders) } } ?: JSONObject.NULL)
            o.put("pinned", l.pinned)
            o.put("favorite", l.favorite)
            o.put("archived", l.archived)
            o.put("read", l.read)
            o.put("openCount", l.openCount)
            o.put("createdAt", l.createdAt)
            o.put("keepOffline", l.keepOffline)
            o.put("image", l.imageUrl)
            o.put("favicon", l.faviconUrl)
            arr.put(o)
        }
        root.put("links", arr)
        if (ids == null) {
            val rules = JSONArray()
            for (r in repo.allRules()) {
                rules.put(
                    JSONObject()
                        .put("domain", r.domain)
                        .put("openMode", r.openMode)
                        .put("autoTag", r.autoTag)
                        .put("autoFolder", r.autoFolderId?.let { id -> folders[id]?.let { folderPath(it, folders) } } ?: JSONObject.NULL)
                )
            }
            root.put("rules", rules)
            val fl = JSONArray()
            folders.values.forEach {
                fl.put(JSONObject().put("path", folderPath(it, folders)).put("icon", it.iconKey).put("color", it.color))
            }
            root.put("folders", fl)
        }
        return root.toString(2)
    }

    private fun csvEscape(s: String): String =
        if (s.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) "\"" + s.replace("\"", "\"\"") + "\"" else s

    suspend fun exportCsv(repo: Repository, ids: Set<Long>?): String {
        val folders = repo.allFolders().associateBy { it.id }
        val sb = StringBuilder()
        sb.append("url,title,description,notes,tags,folder,pinned,favorite,archived,read,openCount,createdAt\n")
        for (l in repo.allLinks().filter { ids == null || it.id in ids }) {
            sb.append(
                listOf(
                    l.url, l.title, l.description, l.notes, l.tagList().joinToString(";"),
                    l.folderId?.let { folders[it]?.name } ?: "",
                    l.pinned.toString(), l.favorite.toString(), l.archived.toString(), l.read.toString(),
                    l.openCount.toString(), l.createdAt.toString()
                ).joinToString(",") { csvEscape(it) }
            ).append('\n')
        }
        return sb.toString()
    }

    private fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

    suspend fun exportHtml(repo: Repository, ids: Set<Long>?): String {
        val folders = repo.allFolders()
        val all = repo.allLinks().filter { ids == null || it.id in ids }
        val sb = StringBuilder()
        sb.append("<!DOCTYPE NETSCAPE-Bookmark-file-1>\n")
        sb.append("<META HTTP-EQUIV=\"Content-Type\" CONTENT=\"text/html; charset=UTF-8\">\n")
        sb.append("<TITLE>Bookmarks</TITLE>\n<H1>Bookmarks</H1>\n<DL><p>\n")
        fun item(l: LinkEntity, indent: String) {
            sb.append(indent).append("<DT><A HREF=\"").append(esc(l.url)).append("\" ADD_DATE=\"")
                .append(l.createdAt / 1000).append("\"")
            if (l.tagList().isNotEmpty()) sb.append(" TAGS=\"").append(esc(l.tagList().joinToString(","))).append("\"")
            sb.append(">").append(esc(l.displayTitle())).append("</A>\n")
            if (l.description.isNotBlank()) sb.append(indent).append("<DD>").append(esc(l.description)).append("\n")
        }
        for (f in folders) {
            val inFolder = all.filter { it.folderId == f.id }
            if (inFolder.isEmpty()) continue
            sb.append("    <DT><H3>").append(esc(f.name)).append("</H3>\n    <DL><p>\n")
            inFolder.forEach { item(it, "        ") }
            sb.append("    </DL><p>\n")
        }
        val folderIds = folders.map { it.id }.toSet()
        all.filter { it.folderId == null || it.folderId !in folderIds }.forEach { item(it, "    ") }
        sb.append("</DL><p>\n")
        return sb.toString()
    }

    // ---------------- import ----------------

    suspend fun import(repo: Repository, text: String): ImportResult {
        val t = text.trim().removePrefix("\uFEFF")
        return when {
            t.startsWith("{") || t.startsWith("[") -> importJson(repo, t)
            t.contains("<dt>", ignoreCase = true) || t.contains("netscape-bookmark", ignoreCase = true) -> importHtml(repo, t)
            else -> importCsv(repo, t)
        }
    }

    private class Counter {
        var added = 0
        var dup = 0
        var bad = 0
        fun take(r: SaveResult) {
            when (r) {
                is SaveResult.Added -> added++
                is SaveResult.Duplicate -> dup++
                SaveResult.Invalid -> bad++
            }
        }
        fun result() = ImportResult(added, dup, bad)
    }

    /** Replaces everything with the contents of a JSON backup. */
    suspend fun restoreAll(repo: Repository, text: String): ImportResult {
        repo.clearAll()
        return import(repo, text)
    }

    private suspend fun importJson(repo: Repository, text: String): ImportResult {
        val c = Counter()
        val arr: JSONArray
        var rules: JSONArray? = null
        if (text.startsWith("[")) {
            arr = JSONArray(text)
        } else {
            val root = JSONObject(text)
            arr = root.optJSONArray("links") ?: JSONArray()
            rules = root.optJSONArray("rules")
            root.optJSONArray("folders")?.let { fa ->
                for (i in 0 until fa.length()) {
                    val o = fa.optJSONObject(i)
                    val path = o?.optString("path") ?: fa.optString(i)
                    if (path.isNullOrBlank()) continue
                    val id = repo.findOrCreateFolder(path)
                    if (o != null) {
                        val f = repo.allFolders().firstOrNull { it.id == id }
                        if (f != null) repo.updateFolder(f.copy(iconKey = o.optString("icon", f.iconKey), color = o.optLong("color", f.color)))
                    }
                }
            }
        }
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val tags = mutableListOf<String>()
            o.optJSONArray("tags")?.let { ta -> for (k in 0 until ta.length()) tags.add(ta.optString(k)) }
            c.take(
                repo.importLink(
                    url = o.optString("url", o.optString("href", "")),
                    title = o.optString("title", ""),
                    description = o.optString("description", ""),
                    notes = o.optString("notes", ""),
                    tags = tags,
                    folderName = if (o.isNull("folder")) null else o.optString("folder", ""),
                    pinned = o.optBoolean("pinned", false),
                    favorite = o.optBoolean("favorite", false),
                    archived = o.optBoolean("archived", false),
                    read = o.optBoolean("read", false),
                    openCount = o.optInt("openCount", 0),
                    createdAt = o.optLong("createdAt", 0L),
                    keepOffline = o.optBoolean("keepOffline", false),
                    imageUrl = o.optString("image", ""),
                    faviconUrl = o.optString("favicon", "")
                )
            )
        }
        if (rules != null) {
            val existing = repo.allRules().map { it.domain.lowercase() }.toSet()
            for (i in 0 until rules.length()) {
                val r = rules.optJSONObject(i) ?: continue
                val domain = r.optString("domain", "").trim()
                if (domain.isEmpty() || domain.lowercase() in existing) continue
                val folder = if (r.isNull("autoFolder")) null else repo.findOrCreateFolder(r.optString("autoFolder"))
                repo.addRule(RuleEntity(domain = domain, openMode = r.optString("openMode", "default"), autoTag = r.optString("autoTag", ""), autoFolderId = folder))
            }
        }
        return c.result()
    }

    private fun parseCsv(text: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        val cell = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < text.length) {
            val ch = text[i]
            if (inQuotes) {
                if (ch == '"') {
                    if (i + 1 < text.length && text[i + 1] == '"') { cell.append('"'); i++ } else inQuotes = false
                } else cell.append(ch)
            } else {
                when (ch) {
                    '"' -> inQuotes = true
                    ',' -> { row.add(cell.toString()); cell.setLength(0) }
                    '\r' -> { /* skip */ }
                    '\n' -> { row.add(cell.toString()); cell.setLength(0); rows.add(row); row = mutableListOf() }
                    else -> cell.append(ch)
                }
            }
            i++
        }
        if (cell.isNotEmpty() || row.isNotEmpty()) { row.add(cell.toString()); rows.add(row) }
        return rows.filter { r -> r.any { it.isNotBlank() } }
    }

    private suspend fun importCsv(repo: Repository, text: String): ImportResult {
        val c = Counter()
        val rows = parseCsv(text)
        if (rows.isEmpty()) return c.result()
        val header = rows[0].map { it.trim().lowercase() }
        val hasHeader = header.contains("url") || header.contains("href") || header.contains("link")
        val idx = { name: String -> header.indexOf(name) }
        val urlCol = listOf("url", "href", "link").map { idx(it) }.firstOrNull { it >= 0 } ?: 0
        val dataRows = if (hasHeader) rows.drop(1) else rows
        fun cell(r: List<String>, name: String, fallback: Int = -1): String {
            val i = if (hasHeader) idx(name) else fallback
            return if (i in r.indices) r[i].trim() else ""
        }
        for (r in dataRows) {
            val url = r.getOrElse(urlCol) { "" }.trim()
            c.take(
                repo.importLink(
                    url = url,
                    title = cell(r, "title", 1),
                    description = cell(r, "description", 2),
                    notes = cell(r, "notes", 3),
                    tags = cell(r, "tags", 4).split(';', ',').map { it.trim() },
                    folderName = cell(r, "folder", 5).ifEmpty { null },
                    pinned = cell(r, "pinned").equals("true", true),
                    favorite = cell(r, "favorite").equals("true", true),
                    archived = cell(r, "archived").equals("true", true),
                    read = cell(r, "read").equals("true", true),
                    openCount = cell(r, "openCount").toIntOrNull() ?: 0,
                    createdAt = cell(r, "createdAt").toLongOrNull() ?: 0L
                )
            )
        }
        return c.result()
    }

    private suspend fun importHtml(repo: Repository, text: String): ImportResult {
        val c = Counter()
        val token = Regex(
            "<h3[^>]*>(.*?)</h3>|<a\\s([^>]*)>(.*?)</a>|<dl[^>]*>|</dl>",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
        )
        val stack = ArrayDeque<String?>()
        var pending: String? = null
        for (m in token.findAll(text)) {
            val whole = m.value.lowercase()
            when {
                whole.startsWith("<h3") -> pending = MetadataFetcher.decodeEntities(m.groupValues[1].replace(Regex("<[^>]+>"), "").trim())
                whole.startsWith("<dl") -> { stack.addLast(pending); pending = null }
                whole.startsWith("</dl") -> if (stack.isNotEmpty()) stack.removeLast()
                whole.startsWith("<a") -> {
                    val attrs = m.groupValues[2]
                    fun a(name: String): String? =
                        Regex("""\b$name\s*=\s*"([^"]*)"""", RegexOption.IGNORE_CASE).find(attrs)?.groupValues?.get(1)
                    val href = a("href")?.let { MetadataFetcher.decodeEntities(it) } ?: continue
                    val title = MetadataFetcher.decodeEntities(m.groupValues[3].replace(Regex("<[^>]+>"), "").trim())
                    val tags = (a("tags") ?: "").split(',').map { it.trim() }
                    val added = (a("add_date")?.toLongOrNull() ?: 0L) * 1000
                    val folder = stack.lastOrNull { it != null }
                    c.take(
                        repo.importLink(
                            url = href, title = title, description = "", notes = "", tags = tags,
                            folderName = folder, pinned = false, favorite = false, archived = false,
                            read = false, openCount = 0, createdAt = added
                        )
                    )
                }
            }
        }
        return c.result()
    }

    fun stamp(): String = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date())

    /**
     * Chrome / Edge / Brave bookmarks: the HTML export (Bookmark manager → Export) or the
     * "Bookmarks" JSON file from Google Takeout / a Chrome profile. Folders keep their full path
     * under a "Chrome bookmarks" bin.
     */
    suspend fun importBookmarks(repo: Repository, text: String): ImportResult {
        val t = text.trim().removePrefix("\uFEFF")
        if (t.startsWith("{") && t.contains("\"roots\"")) return importChromeJson(repo, t)
        if (t.contains("<dt>", true) || t.contains("netscape-bookmark", true)) return importHtmlPaths(repo, t)
        return import(repo, t)
    }

    private suspend fun importChromeJson(repo: Repository, text: String): ImportResult {
        val c = Counter()
        val roots = org.json.JSONObject(text).optJSONObject("roots") ?: return c.result()
        suspend fun walk(node: org.json.JSONObject, path: String) {
            when (node.optString("type")) {
                "url" -> {
                    // Chrome stores microseconds since 1601-01-01
                    val micros = node.optString("date_added").toLongOrNull() ?: 0L
                    val ms = if (micros > 0) micros / 1000 - 11_644_473_600_000L else 0L
                    c.take(repo.importLink(node.optString("url"), node.optString("name"), "", "", emptyList(), path, false, false, false, false, 0, ms))
                }
                "folder" -> {
                    val kids = node.optJSONArray("children") ?: return
                    val name = node.optString("name").replace('/', '-')
                    val next = if (path.isEmpty()) name else "$path/$name"
                    for (i in 0 until kids.length()) kids.optJSONObject(i)?.let { walk(it, next) }
                }
            }
        }
        for (key in listOf("bookmark_bar", "other", "synced")) {
            val r = roots.optJSONObject(key) ?: continue
            val label = when (key) { "bookmark_bar" -> "Bookmarks bar"; "other" -> "Other bookmarks"; else -> "Mobile bookmarks" }
            val kids = r.optJSONArray("children") ?: continue
            for (i in 0 until kids.length()) kids.optJSONObject(i)?.let { walk(it, "Chrome bookmarks/$label") }
        }
        return c.result()
    }

    /** Netscape bookmark HTML with the full folder path kept. */
    private suspend fun importHtmlPaths(repo: Repository, text: String): ImportResult {
        val c = Counter()
        val token = Regex(
            "<h3[^>]*>(.*?)</h3>|<a\\s([^>]*)>(.*?)</a>|<dl[^>]*>|</dl>",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
        )
        val stack = ArrayList<String>()
        var pending: String? = null
        for (m in token.findAll(text)) {
            val whole = m.value.lowercase()
            when {
                whole.startsWith("<h3") -> pending = MetadataFetcher.decodeEntities(m.groupValues[1].replace(Regex("<[^>]+>"), "").trim()).replace('/', '-')
                whole.startsWith("<dl") -> { stack.add(pending ?: ""); pending = null }
                whole.startsWith("</dl") -> if (stack.isNotEmpty()) stack.removeAt(stack.size - 1)
                whole.startsWith("<a") -> {
                    val attrs = m.groupValues[2]
                    val href = Regex("\\bhref\\s*=\\s*\"([^\"]*)\"", RegexOption.IGNORE_CASE).find(attrs)?.groupValues?.get(1)?.let { MetadataFetcher.decodeEntities(it) } ?: continue
                    val title = MetadataFetcher.decodeEntities(m.groupValues[3].replace(Regex("<[^>]+>"), "").trim())
                    val added = (Regex("\\badd_date\\s*=\\s*\"(\\d+)\"", RegexOption.IGNORE_CASE).find(attrs)?.groupValues?.get(1)?.toLongOrNull() ?: 0L) * 1000
                    val path = (listOf("Chrome bookmarks") + stack.filter { it.isNotEmpty() }).joinToString("/")
                    c.take(repo.importLink(href, title, "", "", emptyList(), path, false, false, false, false, 0, added))
                }
            }
        }
        return c.result()
    }
}
