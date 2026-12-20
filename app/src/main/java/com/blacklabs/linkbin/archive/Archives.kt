package com.blacklabs.linkbin.archive

import org.apache.commons.compress.archivers.ArchiveInputStream
import org.apache.commons.compress.archivers.ArchiveStreamFactory
import org.apache.commons.compress.archivers.sevenz.SevenZFile
import org.apache.commons.compress.archivers.sevenz.SevenZOutputFile
import org.apache.commons.compress.archivers.tar.TarArchiveEntry
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.archivers.tar.TarArchiveOutputStream
import org.apache.commons.compress.compressors.CompressorStreamFactory
import org.apache.commons.compress.compressors.gzip.GzipCompressorOutputStream
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import java.io.RandomAccessFile

/**
 * Opens and makes archives: ZIP (and APK/JAR), 7z, RAR (RAR 4 format), TAR, TAR.GZ/TGZ, TAR.BZ2,
 * TAR.XZ, GZ, BZ2, XZ, LZMA, AR, ARJ, CPIO and more. Works on Android 7+ (no java.nio.file).
 */
object Archives {
    data class Entry(val name: String, val size: Long)

    val makeFormats = listOf("zip" to "ZIP (works everywhere)", "7z" to "7z (smallest)", "tar.gz" to "TAR.GZ",
        "tar" to "TAR", "tar.bz2" to "TAR.BZ2", "tar.xz" to "TAR.XZ")
    val extensions = setOf("zip", "rar", "7z", "tar", "gz", "tgz", "bz2", "tbz", "tbz2", "xz",
        "txz", "lzma", "jar", "z", "lz4", "cpio", "ar", "arj", "war", "ear", "cbz", "cbr", "cb7", "odt", "epub")
    fun supported(name: String) = name.substringAfterLast('.', "").lowercase() in extensions

    private fun ext(name: String) = name.lowercase()

    fun isRar(name: String) = ext(name).let { it.endsWith(".rar") || it.endsWith(".cbr") }
    fun is7z(name: String) = ext(name).let { it.endsWith(".7z") || it.endsWith(".cb7") }
    fun isZip(name: String) = ext(name).let { n -> listOf(".zip", ".cbz", ".war", ".ear", ".epub", ".odt", ".jar", ".apk", ".xapk", ".apks", ".apkm").any { n.endsWith(it) } }

    /** Lists what is inside. Throws if the archive cannot be read (damaged, locked, or RAR5). */
    fun list(file: File): List<Entry> {
        val out = ArrayList<Entry>()
        forEach(file, null, readData = false) { name, size, _ -> out.add(Entry(name, size)) }
        return out
    }

    /**
     * Walks the entries (files only). With [readData] the callback gets a stream of the entry's bytes
     * (valid only inside the callback). [only] limits to some names.
     */
    fun forEach(file: File, only: Set<String>?, readData: Boolean = true, block: (name: String, size: Long, data: InputStream?) -> Unit) {
        val name = file.name
        when {
            isRar(name) -> com.github.junrar.Archive(FileInputStream(file)).use { rar ->
                if (rar.isEncrypted) throw IllegalStateException("password")
                while (true) {
                    val h = rar.nextFileHeader() ?: break
                    if (h.isDirectory) continue
                    val n = h.fileName.replace('\\', '/')
                    if (only != null && n !in only) continue
                    if (readData) {
                        val tmp = File.createTempFile("rar", null)
                        try {
                            tmp.outputStream().use { rar.extractFile(h, it) }
                            tmp.inputStream().use { block(n, h.fullUnpackSize, it) }
                        } finally { tmp.delete() }
                    } else block(n, h.fullUnpackSize, null)
                }
            }
            is7z(name) -> RandomAccessFile(file, "r").use { raf ->
                SevenZFile(raf.channel).use { z ->
                    var e = z.nextEntry
                    while (e != null) {
                        if (!e.isDirectory && (only == null || e.name in only)) {
                            if (readData) block(e.name, e.size, SevenZEntryStream(z, e.size)) else block(e.name, e.size, null)
                        }
                        e = z.nextEntry
                    }
                }
            }
            isZip(name) -> RandomAccessFile(file, "r").use { raf ->
                org.apache.commons.compress.archivers.zip.ZipFile(raf.channel).use { z ->
                    for (e in z.entries.toList()) {
                        if (e.isDirectory || (only != null && e.name !in only)) continue
                        if (readData) z.getInputStream(e).use { block(e.name, e.size, it) } else block(e.name, e.size, null)
                    }
                }
            }
            else -> BufferedInputStream(FileInputStream(file)).use { raw ->
                // maybe compressed (gz, bz2, xz, lzma …), then maybe a tar inside
                val inner: InputStream = try {
                    val kind = CompressorStreamFactory.detect(raw)
                    BufferedInputStream(CompressorStreamFactory().createCompressorInputStream(kind, raw))
                } catch (e: Exception) { raw }
                val archive: ArchiveInputStream? = try {
                    inner.mark(1024)
                    val kind = ArchiveStreamFactory.detect(inner)
                    inner.reset()
                    ArchiveStreamFactory().createArchiveInputStream(kind, inner)
                } catch (e: Exception) { try { inner.reset() } catch (_: Exception) { }; null }
                if (archive != null) {
                    var e = archive.nextEntry
                    while (e != null) {
                        if (!e.isDirectory && (only == null || e.name in only)) block(e.name, e.size, if (readData) NoClose(archive) else null)
                        e = archive.nextEntry
                    }
                } else if (inner !== raw) {
                    // a single compressed file, e.g. notes.txt.gz
                    val single = name.substringBeforeLast('.').ifBlank { "file" }
                    if (only == null || single in only) block(single, -1, if (readData) inner else null)
                } else throw IllegalArgumentException("unknown archive")
            }
        }
    }

    /** Makes an archive at [out] from (file, name inside) pairs. */
    fun create(out: File, format: String, items: List<Pair<File, String>>) {
        when (format) {
            "7z" -> RandomAccessFile(out, "rw").use { raf ->
                raf.setLength(0)
                SevenZOutputFile(raf.channel).use { z ->
                    items.forEach { (f, n) ->
                        z.putArchiveEntry(z.createArchiveEntry(f, n))
                        f.inputStream().use { i -> val b = ByteArray(64 * 1024); while (true) { val r = i.read(b); if (r < 0) break; z.write(b, 0, r) } }
                        z.closeArchiveEntry()
                    }
                }
            }
            "tar", "tar.gz", "tar.xz", "tar.bz2" -> out.outputStream().buffered().use { destination ->
                val stream = when (format) {
                    "tar.gz" -> GzipCompressorOutputStream(destination)
                    "tar.xz" -> org.apache.commons.compress.compressors.xz.XZCompressorOutputStream(destination, 2)
                    "tar.bz2" -> org.apache.commons.compress.compressors.bzip2.BZip2CompressorOutputStream(destination)
                    else -> destination
                }
                TarArchiveOutputStream(stream).use { t ->
                    t.setLongFileMode(TarArchiveOutputStream.LONGFILE_POSIX)
                    items.forEach { (f, n) ->
                        t.putArchiveEntry(TarArchiveEntry(f, n))
                        f.inputStream().use { it.copyTo(t) }
                        t.closeArchiveEntry()
                    }
                }
            }
            else -> java.util.zip.ZipOutputStream(out.outputStream().buffered()).use { z ->
                items.forEach { (f, n) ->
                    z.putNextEntry(java.util.zip.ZipEntry(n))
                    f.inputStream().use { it.copyTo(z) }
                    z.closeEntry()
                }
            }
        }
    }

    /** A friendly reason when an archive cannot be opened. */
    fun why(name: String, e: Throwable): String {
        val m = (e.message ?: "") + " " + e.javaClass.simpleName
        return when {
            m.contains("password", true) || m.contains("encrypt", true) -> "This archive is locked with a password."
            isRar(name) && (m.contains("V5", true) || m.contains("Rar5", true) || m.contains("Unsupported", true)) ->
                "This RAR uses the newer RAR5 format, which LinkBin can't unpack yet. Open it with another app (e.g. RAR by RARLAB)."
            else -> "This archive is damaged or in a format LinkBin can't read."
        }
    }

    private class NoClose(private val s: InputStream) : InputStream() {
        override fun read(): Int = s.read()
        override fun read(b: ByteArray, off: Int, len: Int): Int = s.read(b, off, len)
        override fun close() {}
    }

    private class SevenZEntryStream(private val z: SevenZFile, private val size: Long) : InputStream() {
        private var left = if (size < 0) Long.MAX_VALUE else size
        override fun read(): Int { if (left <= 0) return -1; val r = z.read(); if (r >= 0) left--; return r }
        override fun read(b: ByteArray, off: Int, len: Int): Int {
            if (left <= 0) return -1
            val r = z.read(b, off, minOf(len.toLong(), left).toInt())
            if (r > 0) left -= r
            return r
        }
    }
}
