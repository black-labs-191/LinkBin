package com.blacklabs.datashelf.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "links", indices = [Index(value = ["normalizedUrl"], unique = true)])
data class LinkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val url: String,
    val normalizedUrl: String,
    val title: String = "",
    val description: String = "",
    val domain: String = "",
    val faviconUrl: String = "",
    val imageUrl: String = "",
    val notes: String = "",
    /** Tags stored as "|tag1|tag2|" so a tag can be matched exactly. */
    val tags: String = "",
    val folderId: Long? = null,
    val pinned: Boolean = false,
    val favorite: Boolean = false,
    val archived: Boolean = false,
    val read: Boolean = false,
    val openCount: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val lastOpenedAt: Long = 0L,
    val keepOffline: Boolean = false,
    val hasSnapshot: Boolean = false,
    /** 0 = pending, 1 = done, 2 = failed */
    val metaStatus: Int = 0
) {
    fun tagList(): List<String> = tags.split('|').filter { it.isNotBlank() }
    fun displayTitle(): String = title.ifBlank { url }
}

@Entity(tableName = "folders")
data class FolderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAt: Long = System.currentTimeMillis(),
    /** null = top level. Folders can nest without limit. */
    val parentId: Long? = null,
    /** File stem of an icon in assets/icons, or "" for the default folder icon. */
    val iconKey: String = "",
    /** ARGB tint for the default icon / tile, 0 = automatic. */
    val color: Long = 0L
)

@Entity(tableName = "rules")
data class RuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val domain: String,
    /** external | tab | reader | default */
    val openMode: String = "default",
    val autoTag: String = "",
    val autoFolderId: Long? = null
)

@Entity(tableName = "snapshots")
data class SnapshotEntity(
    @PrimaryKey val linkId: Long,
    val text: String,
    val savedAt: Long = System.currentTimeMillis()
)

fun tagsToString(list: List<String>): String {
    val clean = list.map { normalizeTag(it) }.filter { it.isNotEmpty() }.distinct()
    return if (clean.isEmpty()) "" else "|" + clean.joinToString("|") + "|"
}

fun normalizeTag(raw: String): String =
    raw.trim().lowercase().replace("|", "").replace(",", "").replace(";", "").removePrefix("#").trim()

fun parseTagInput(raw: String): List<String> =
    raw.split(',', ';', '\n').map { normalizeTag(it) }.filter { it.isNotEmpty() }.distinct()


/** A file the user uploaded into LinkBin (stored privately inside the app). */
@Entity(tableName = "files")
data class FileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val path: String,
    val mime: String,
    val size: Long,
    /** pdf, doc, sheet, image, video, audio, apk, archive or other */
    val kind: String,
    val folderId: Long? = null,
    val createdAt: Long = System.currentTimeMillis()
)
