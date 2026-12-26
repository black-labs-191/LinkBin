package com.blacklabs.linkbin.ui.office

import android.content.Context
import android.print.PrintAttributes
import android.print.PrintManager
import com.blacklabs.linkbin.VaultViewModel
import com.blacklabs.linkbin.data.FileEntity
import java.io.File
import java.security.MessageDigest

/** Recent office documents, kept in prefs as name|path|kind|time lines (newest first). */
object OfficeRecents {
    private const val KEY = "office.recents"

    fun record(vm: VaultViewModel, file: FileEntity, kind: String) {
        val line = listOf(file.name.replace('|', ' '), file.path, kind, System.currentTimeMillis().toString()).joinToString("|")
        val old = vm.prefs.custom(KEY, "").lines().filter { it.isNotBlank() && it.split('|').getOrNull(1) != file.path }
        vm.prefs.saveCustom(KEY, (listOf(line) + old).take(20).joinToString("\n"))
    }

    fun list(vm: VaultViewModel): List<Triple<String, String, String>> =
        vm.prefs.custom(KEY, "").lines().filter { it.isNotBlank() }.mapNotNull {
            val p = it.split('|')
            if (p.size >= 3) Triple(p[0], p[1], p[2]) else null
        }
}

/** Autosave drafts and annotation sidecars live in app storage, keyed by file id + path hash. */
object OfficeDrafts {
    fun hash(path: String): String =
        MessageDigest.getInstance("SHA-256").digest(path.toByteArray()).take(10).joinToString("") { "%02x".format(it) }

    fun draftFile(ctx: Context, kind: String, file: FileEntity, ext: String): File {
        val dir = File(ctx.filesDir, "office-drafts").apply { mkdirs() }
        return File(dir, "$kind-${file.id}-${hash(file.path)}.$ext")
    }

    /** A draft worth offering back: it exists and is newer than the document itself. */
    fun recoverable(ctx: Context, kind: String, file: FileEntity, ext: String): File? {
        val d = draftFile(ctx, kind, file, ext)
        val src = File(file.path)
        return if (d.exists() && d.length() > 0 && d.lastModified() > src.lastModified() + 1000) d else null
    }

    fun clear(ctx: Context, kind: String, file: FileEntity, ext: String) {
        try { draftFile(ctx, kind, file, ext).delete() } catch (_: Exception) { }
    }

    fun annotationDir(ctx: Context, file: FileEntity): File =
        File(ctx.filesDir, "pdf-annotations/${hash(file.path)}-${File(file.path).length()}").apply { mkdirs() }
}

/** Sends a ready-made PDF file to Android print (printer or "Save as PDF"). */
fun printPdfFile(ctx: Context, pdf: File, jobName: String) {
    val pm = ctx.getSystemService(Context.PRINT_SERVICE) as PrintManager
    pm.print(jobName, FilePrintAdapter(pdf, jobName), PrintAttributes.Builder().build())
}
