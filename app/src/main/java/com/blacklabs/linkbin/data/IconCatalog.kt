package com.blacklabs.linkbin.data

import android.content.Context

data class IconEntry(val key: String, val name: String, val searchable: String)

/** The bundled icon pack (the webp files in assets/icons) plus a searchable name index. */
object IconCatalog {
    @Volatile private var entries: List<IconEntry> = emptyList()
    @Volatile private var byKey: Map<String, IconEntry> = emptyMap()

    fun load(ctx: Context) {
        if (entries.isNotEmpty()) return
        val list = ArrayList<IconEntry>(4500)
        try {
            ctx.assets.open("icon_index.txt").bufferedReader(Charsets.UTF_8).useLines { lines ->
                lines.forEach { line ->
                    val t = line.split('\t')
                    if (t.size >= 2 && t[0].isNotBlank()) {
                        list.add(IconEntry(t[0], t[1], (t[1] + " " + t[0].replace('_', ' ')).lowercase()))
                    }
                }
            }
        } catch (_: Exception) { }
        val sorted = list.sortedBy { it.name.lowercase() }
        byKey = sorted.associateBy { it.key }
        entries = sorted
    }

    fun all(): List<IconEntry> = entries

    /**
     * Material icon names for LinkBin's own features, drawn by the app-wide icon packs
     * (every pack family/pen covers these, with a stock-path fallback for anything else).
     */
    val featureGlyphKeys: Map<String, String> = mapOf(
        "AppClone" to "ContentCopy", "LinkFiles" to "FolderZip", "LinkSouls" to "Forum",
        "Installer" to "InstallMobile", "Cleaner" to "CleaningServices", "Editor" to "Edit",
        "Office" to "Description", "Shortcut" to "Shortcut", "Home" to "Home",
        "Links" to "Link", "Folders" to "Folder", "Settings" to "Settings", "Search" to "Search"
    )

    // Feature names people search for, mapped to words the bundled index understands.
    private val aliases = mapOf(
        "appclone" to listOf("clone", "copy", "duplicate", "apps"),
        "clone" to listOf("copy", "duplicate", "apps"),
        "linkfiles" to listOf("folder", "file", "files"),
        "linksouls" to listOf("chat", "message", "messenger", "whatsapp"),
        "souls" to listOf("chat", "message"),
        "installer" to listOf("install", "download", "apk"),
        "cleaner" to listOf("clean", "delete", "junk"),
        "editor" to listOf("edit", "photo", "video"),
        "office" to listOf("doc", "word", "excel", "pdf", "sheet"),
        "shortcut" to listOf("pin", "star", "bookmark")
    )

    fun search(q: String): List<IconEntry> {
        val raw = q.trim().lowercase().split(' ').filter { it.isNotEmpty() }
        val words = raw.flatMap { aliases[it] ?: listOf(it) }.distinct()
        if (words.isEmpty()) return entries
        val hits = entries.filter { e -> raw.all { w -> (aliases[w] ?: listOf(w)).any { it in e.searchable } } }
        // exact / prefix matches first
        return hits.sortedBy { e ->
            val n = e.name.lowercase()
            when {
                n == q.trim().lowercase() -> 0
                n.startsWith(words[0]) -> 1
                else -> 2
            }
        }
    }

    /** Best guess icon for a folder name ("Google" -> the Google icon). Empty when nothing matches. */
    fun suggest(name: String): String {
        val n = name.trim().lowercase()
        if (n.length < 2 || entries.isEmpty()) return ""
        aliases[n.replace(" ", "")]?.let { words ->
            words.forEach { w -> entries.firstOrNull { it.name.lowercase() == w }?.let { return it.key } }
        }
        byKey.values.firstOrNull { it.name.lowercase() == n }?.let { return it.key }
        return entries.firstOrNull { it.name.lowercase().startsWith(n) }?.key ?: ""
    }

    fun assetUri(key: String) = "file:///android_asset/icons/$key.webp"
}
