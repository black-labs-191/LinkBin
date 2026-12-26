package com.blacklabs.linkbin.clone

import java.io.ByteArrayInputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.io.RandomAccessFile
import java.util.Calendar
import java.util.Locale
import java.util.zip.CRC32
import java.util.zip.Deflater
import java.util.zip.DeflaterOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipFile

/**
 * Merges a split app (base APK + config/feature splits) into ONE unsigned
 * APK, which CloneEngine then renames (the patched base manifest is passed
 * in), signs v1+v2+v3 with the clone key and installs as a single package.
 *
 * Why merge at all: installing a re-signed split set through
 * PackageInstaller still fails on device for some apps (WhatsApp base + 4
 * splits) even with every part signed v1+v2+v3 by the same key. A single
 * merged APK removes the whole class of split-set install failures
 * (missing/mismatched split, split signature and requiredSplitTypes
 * checks): Android sees one ordinary APK. CloneEngine keeps the multi-split
 * set as the fallback when merging or installing the merged APK fails.
 *
 * Merge policy (the pragmatic approach APK editors use):
 *  - AndroidManifest.xml: only the base's, already patched by AxmlPatch
 *    with split attributes stripped (split, splitTypes,
 *    requiredSplitTypes, isSplitRequired, uses-split, the vending splits
 *    meta-data). Split manifests are dropped.
 *  - classes*.dex from the base and every split, renumbered sequentially
 *    (classes.dex, classes2.dex, ...) in base-then-split order, so code
 *    that lived in a feature/config split is present in the merged app.
 *  - lib/<abi>/ .so files, assets/, res/ and everything else: union of all
 *    parts, first part wins on a name conflict (base first, then splits
 *    in the given order); conflicts are counted and reported, never
 *    silently overwritten. META-INF/services/ files are merged line by
 *    line instead of conflicting, as service registrations from different
 *    splits must all survive.
 *  - resources.arsc: the BASE table only. Compiled resource tables from
 *    splits cannot be merged without aapt2 (resource ids are assigned per
 *    split), so split tables are dropped and counted. This is the main
 *    honest limit of merging: res/ files copied from a split whose ids
 *    only exist in that split's table will not resolve, so a
 *    resource-split-heavy app (density/language splits carrying real
 *    layouts/strings) may show missing resources or crash on screens that
 *    use them. Density/language config splits usually only carry
 *    alternative values of ids the base table already defines, which is
 *    why merging works for many apps — but it is not guaranteed, and the
 *    report says when split tables were dropped.
 *  - Signature entries (META-INF .SF/.RSA files etc., MANIFEST.MF, the Play
 *    stamp certificate) are dropped from every part; the merged APK is
 *    re-signed as a whole. Apps that check their own signature may still
 *    refuse to run or sign in as a clone — merging does not change that.
 *  - Stored entries stay stored with alignment (native libraries 16 KB,
 *    resources.arsc and other stored entries 4 bytes); .so files and
 *    resources.arsc are forced stored+aligned even if a part deflated
 *    them, because Android memory-maps them when extractNativeLibs=false.
 *
 * Pure JVM (no Android types) so the merge can be unit tested with
 * synthetic split sets.
 */
internal object SplitMerger {

    class MergeException(message: String) : Exception(message)

    /** What a merge did, for the job message, the clone record and tests. */
    data class Report(
        /** Dex files in the merged APK (base + splits, renumbered). */
        val dexFiles: Int,
        val entriesWritten: Int,
        val nativeLibs: Int,
        /** Split resources.arsc tables dropped (base table kept). See class doc. */
        val splitResourceTablesDropped: Int,
        val splitManifestsDropped: Int,
        val signatureEntriesDropped: Int,
        /** META-INF/services/ files merged from more than one part. */
        val servicesMerged: Int,
        /** Entry names skipped because an earlier part already provided them. */
        val conflictsSkipped: List<String>
    ) {
        /** True when split resource tables were dropped: merged resources may be incomplete. */
        val hasResourceLimit: Boolean get() = splitResourceTablesDropped > 0

        fun summary(splitCount: Int): String {
            val parts = ArrayList<String>()
            parts.add(
                "Merged base + $splitCount split${if (splitCount == 1) "" else "s"} " +
                    "into one APK ($dexFiles dex, $entriesWritten files" +
                    (if (nativeLibs > 0) ", $nativeLibs native libraries" else "") + ")."
            )
            if (hasResourceLimit) {
                parts.add(
                    "$splitResourceTablesDropped split resource table(s) could not be " +
                        "merged (only the base table is kept), so resources that only " +
                        "existed in a split may be missing in the clone."
                )
            }
            if (conflictsSkipped.isNotEmpty()) {
                parts.add(
                    "${conflictsSkipped.size} duplicate file(s) from splits were " +
                        "skipped (the base copy was kept)."
                )
            }
            return parts.joinToString(" ")
        }
    }

    private val DEX_NAME = Regex("classes(\\d*)\\.dex")

    private class Planned(
        val source: File,
        val entryName: String,
        val targetName: String,
        val stored: Boolean,
        val timeMillis: Long,
        val size: Long,
        /** Merged content for META-INF/services/ files; null = stream from [source]. */
        val inlineBytes: ByteArray? = null
    )

    /**
     * Writes the merged unsigned APK to [out] (overwritten). [patchedManifest]
     * is the base manifest after AxmlPatch with split attributes stripped.
     * Throws [MergeException] with a plain reason; [out] may be partial then
     * and must be discarded by the caller.
     */
    fun merge(
        base: File,
        splits: List<File>,
        patchedManifest: ByteArray,
        out: File,
        onProgress: (entryName: String, fraction: Float) -> Unit = { _, _ -> }
    ): Report {
        if (splits.isEmpty()) throw MergeException("No splits to merge")
        val parts = listOf(base) + splits

        // ---- plan: decide every output entry before writing anything ----
        val planned = ArrayList<Planned>()
        val plannedNames = HashSet<String>()
        val conflicts = ArrayList<String>()
        var splitArscDropped = 0
        var splitManifestsDropped = 0
        var signatureDropped = 0
        var dexCount = 0
        // META-INF/services/* contents per target name, merged across parts.
        val services = LinkedHashMap<String, LinkedHashSet<String>>()
        val servicesTime = HashMap<String, Long>()

        planned.add(
            Planned(
                base, "AndroidManifest.xml", "AndroidManifest.xml",
                stored = false, timeMillis = 0L,
                size = patchedManifest.size.toLong(), inlineBytes = patchedManifest
            )
        )
        plannedNames.add("AndroidManifest.xml")

        for ((partIndex, part) in parts.withIndex()) {
            val zip = try {
                ZipFile(part)
            } catch (e: Exception) {
                throw MergeException(
                    "Part ${partIndex + 1} (${part.name}) could not be read as an APK " +
                        "(${e.message ?: "read error"})"
                )
            }
            zip.use {
                // Dex first within the part, in dex-number order, so renumbering
                // keeps the part's own class order; other entries in zip order.
                val entries = it.entries().toList().filter { e -> !e.isDirectory }
                val dexEntries = entries
                    .filter { e -> DEX_NAME.matches(e.name) }
                    .sortedBy { e -> dexIndex(e.name) }
                val otherEntries = entries.filter { e -> !DEX_NAME.matches(e.name) }
                for (entry in dexEntries + otherEntries) {
                    val name = entry.name
                    when {
                        isApkSignatureEntry(name) -> signatureDropped++
                        name == "AndroidManifest.xml" -> {
                            // Base manifest is already planned (patched); a split's
                            // manifest must not survive into a single APK.
                            if (partIndex > 0) splitManifestsDropped++
                        }
                        name == "resources.arsc" && partIndex > 0 -> splitArscDropped++
                        DEX_NAME.matches(name) -> {
                            dexCount++
                            val target = if (dexCount == 1) {
                                "classes.dex"
                            } else {
                                "classes$dexCount.dex"
                            }
                            planned.add(
                                Planned(
                                    part, name, target,
                                    stored = entry.method == ZipEntry.STORED,
                                    timeMillis = entry.time,
                                    size = maxOf(0L, entry.size)
                                )
                            )
                            plannedNames.add(target)
                        }
                        name.startsWith("META-INF/services/") &&
                            !name.endsWith("/") -> {
                            val lines = readSmallEntry(it, entry)
                                ?.toString(Charsets.UTF_8)
                                ?.lines()
                                ?.map { line -> line.substringBefore('#').trim() }
                                ?.filter { line -> line.isNotEmpty() }
                            if (lines == null) {
                                // Unreadable/oversized service file: treat as a
                                // normal entry (first part wins).
                                if (!plannedNames.add(name)) {
                                    conflicts.add(name)
                                } else {
                                    planned.add(plannedFrom(part, entry, name))
                                }
                            } else {
                                services.getOrPut(name) { LinkedHashSet() }.addAll(lines)
                                servicesTime.putIfAbsent(name, entry.time)
                            }
                        }
                        !plannedNames.add(name) -> conflicts.add(name)
                        else -> planned.add(plannedFrom(part, entry, name))
                    }
                }
            }
        }
        if (dexCount == 0) {
            throw MergeException(
                "No classes.dex found in the base or its splits, so there is " +
                    "no code to merge"
            )
        }
        var servicesMerged = 0
        for ((name, lines) in services) {
            if (!plannedNames.add(name)) {
                conflicts.add(name)
                continue
            }
            val bytes = (lines.joinToString("\n") + "\n").toByteArray(Charsets.UTF_8)
            planned.add(
                Planned(
                    base, name, name, stored = false,
                    timeMillis = servicesTime[name] ?: 0L,
                    size = bytes.size.toLong(), inlineBytes = bytes
                )
            )
            servicesMerged++
        }

        // ---- write ----
        val totalBytes = planned.sumOf { it.size }.coerceAtLeast(1L)
        var written = 0L
        var nativeLibs = 0
        try {
            CloneZipWriter(out).use { writer ->
                // Group by source file so each part zip is opened once; the
                // manifest and merged services are inline.
                val openZips = HashMap<File, ZipFile>()
                try {
                    for (item in planned) {
                        onProgress(
                            item.targetName,
                            (written.toDouble() / totalBytes.toDouble()).toFloat()
                        )
                        val forceStored = item.targetName.endsWith(".so", true) ||
                            item.targetName == "resources.arsc"
                        if (item.targetName.endsWith(".so", true)) nativeLibs++
                        val input: InputStream = if (item.inlineBytes != null) {
                            ByteArrayInputStream(item.inlineBytes)
                        } else {
                            val zip = openZips.getOrPut(item.source) { ZipFile(item.source) }
                            val entry = zip.getEntry(item.entryName)
                                ?: throw MergeException(
                                    "${item.entryName} vanished from ${item.source.name} " +
                                        "while merging"
                                )
                            zip.getInputStream(entry)
                        }
                        input.use { stream ->
                            if (item.stored || forceStored) {
                                writer.writeStored(
                                    item.targetName, stream, item.timeMillis,
                                    storedAlignmentFor(item.targetName)
                                )
                            } else {
                                writer.writeDeflated(item.targetName, stream, item.timeMillis)
                            }
                        }
                        written += item.size
                    }
                } finally {
                    openZips.values.forEach { try { it.close() } catch (_: Exception) { } }
                }
            }
        } catch (e: MergeException) {
            throw e
        } catch (e: Throwable) {
            throw MergeException(
                "Merging the splits failed: ${e.message ?: e.javaClass.simpleName}"
            )
        }
        onProgress("", 1f)
        return Report(
            dexFiles = dexCount,
            entriesWritten = planned.size,
            nativeLibs = nativeLibs,
            splitResourceTablesDropped = splitArscDropped,
            splitManifestsDropped = splitManifestsDropped,
            signatureEntriesDropped = signatureDropped,
            servicesMerged = servicesMerged,
            conflictsSkipped = conflicts
        )
    }

    private fun plannedFrom(part: File, entry: ZipEntry, target: String) = Planned(
        source = part,
        entryName = entry.name,
        targetName = target,
        stored = entry.method == ZipEntry.STORED,
        timeMillis = entry.time,
        size = maxOf(0L, entry.size)
    )

    private fun dexIndex(name: String): Int =
        DEX_NAME.matchEntire(name)?.groupValues?.get(1)?.toIntOrNull() ?: 1

    /** Reads a small entry fully; null when it is implausibly large for its kind. */
    private fun readSmallEntry(zip: ZipFile, entry: ZipEntry): ByteArray? {
        if (entry.size > 1024 * 1024) return null
        return try {
            zip.getInputStream(entry).use { it.readBytes() }
        } catch (_: Exception) {
            null
        }
    }
}

/** True for JAR/APK signature entries and the Play stamp certificate. */
internal fun isApkSignatureEntry(name: String): Boolean {
    val upper = name.uppercase(Locale.US)
    if (upper == "META-INF/MANIFEST.MF" || upper == "META-INF/INDEX.LIST") return true
    if (name == "stamp-cert-sha256") return true
    if (!upper.startsWith("META-INF/")) return false
    // Only direct children of META-INF are signature files; nested entries
    // (META-INF/services/..., META-INF/versions/...) are app content.
    val leaf = upper.removePrefix("META-INF/")
    if (leaf.contains('/')) return false
    return leaf.endsWith(".SF") || leaf.endsWith(".RSA") ||
        leaf.endsWith(".DSA") || leaf.endsWith(".EC")
}

/**
 * Stored entries Android memory-maps: native libraries page-aligned (16 KB
 * alignment also satisfies 4 KB-page phones, for extractNativeLibs=false
 * on 16 KB-page devices), resources 4-byte aligned.
 */
internal fun storedAlignmentFor(name: String): Int = when {
    name.endsWith(".so", ignoreCase = true) -> 16384
    else -> 4
}

/**
 * Minimal zip writer for APKs. java.util.zip cannot align stored entries,
 * and Android memory-maps stored native libraries, so local headers are
 * written here directly: an alignment padding extra field places stored
 * data on the requested boundary, and crc/sizes are patched into the
 * header after the data has streamed through.
 */
internal class CloneZipWriter(file: File) : AutoCloseable {
    private val raf = RandomAccessFile(file, "rw").apply { setLength(0) }
    private val central = ArrayList<CentralEntry>()
    private var broken = false

    private class CentralEntry(
        val name: ByteArray,
        val method: Int,
        val dosTime: Int,
        val dosDate: Int,
        val crc: Long,
        val compressedSize: Long,
        val size: Long,
        val localOffset: Long
    )

    fun writeStored(name: String, input: InputStream, timeMillis: Long, alignment: Int) {
        writeEntry(name, ZipEntry.STORED, timeMillis, alignment) { out, crc ->
            copyCounting(input, out, crc)
        }
    }

    fun writeDeflated(name: String, input: InputStream, timeMillis: Long) {
        writeEntry(name, ZipEntry.DEFLATED, timeMillis, 1) { out, crc ->
            val deflater = Deflater(3, true)
            try {
                val deflating = DeflaterOutputStream(out, deflater, 64 * 1024)
                val written = copyCounting(input, deflating, crc)
                deflating.finish()
                written
            } finally {
                deflater.end()
            }
        }
    }

    private fun copyCounting(input: InputStream, out: OutputStream, crc: CRC32): Long {
        val buffer = ByteArray(64 * 1024)
        var total = 0L
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            crc.update(buffer, 0, read)
            out.write(buffer, 0, read)
            total += read
        }
        return total
    }

    private fun writeEntry(
        name: String,
        method: Int,
        timeMillis: Long,
        alignment: Int,
        body: (OutputStream, CRC32) -> Long
    ) {
        if (central.size >= 0xFFFF) {
            throw IllegalStateException("This APK has too many files to clone.")
        }
        val nameBytes = name.toByteArray(Charsets.UTF_8)
        val (dosTime, dosDate) = dosDateTime(timeMillis)
        val localOffset = raf.filePointer
        var extra = ByteArray(0)
        if (method == ZipEntry.STORED && alignment > 1) {
            val base = localOffset + 30 + nameBytes.size
            var extraLen = ((alignment - (base % alignment)) % alignment).toInt()
            if (extraLen in 1..3) extraLen += alignment
            if (extraLen >= 4) {
                extra = ByteArray(extraLen)
                // alignment padding extra field (id 0xD935, as zipalign writes)
                extra[0] = 0x35; extra[1] = 0xD9.toByte()
                extra[2] = ((extraLen - 4) and 0xFF).toByte()
                extra[3] = (((extraLen - 4) ushr 8) and 0xFF).toByte()
            }
        }
        writeIntLE(0x04034b50)
        writeShortLE(if (method == ZipEntry.DEFLATED) 20 else 10)
        writeShortLE(0x0800) // UTF-8 entry names
        writeShortLE(method)
        writeShortLE(dosTime)
        writeShortLE(dosDate)
        writeIntLE(0) // crc, patched below
        writeIntLE(0) // compressed size, patched below
        writeIntLE(0) // size, patched below
        writeShortLE(nameBytes.size)
        writeShortLE(extra.size)
        raf.write(nameBytes)
        raf.write(extra)

        val dataStart = raf.filePointer
        val crc = CRC32()
        val counting = CountingStream(raf)
        val size = try {
            body(counting, crc)
        } catch (e: Exception) {
            broken = true
            throw e
        }
        val compressedSize = raf.filePointer - dataStart
        if (size >= 0xFFFFFFFFL || compressedSize >= 0xFFFFFFFFL) {
            throw IllegalStateException("A file inside this APK is too large to clone.")
        }
        val end = raf.filePointer
        raf.seek(localOffset + 14)
        writeIntLE(crc.value.toInt())
        writeIntLE(compressedSize.toInt())
        writeIntLE(size.toInt())
        raf.seek(end)

        central.add(
            CentralEntry(
                nameBytes, method, dosTime, dosDate,
                crc.value, compressedSize, size, localOffset
            )
        )
    }

    override fun close() {
        if (broken) {
            raf.close()
            return
        }
        val centralStart = raf.filePointer
        for (entry in central) {
            writeIntLE(0x02014b50)
            writeShortLE((3 shl 8) or 20) // made by: unix, version 2.0
            writeShortLE(if (entry.method == ZipEntry.DEFLATED) 20 else 10)
            writeShortLE(0x0800)
            writeShortLE(entry.method)
            writeShortLE(entry.dosTime)
            writeShortLE(entry.dosDate)
            writeIntLE(entry.crc.toInt())
            writeIntLE(entry.compressedSize.toInt())
            writeIntLE(entry.size.toInt())
            writeShortLE(entry.name.size)
            writeShortLE(0) // extra
            writeShortLE(0) // comment
            writeShortLE(0) // disk
            writeShortLE(0) // internal attributes
            writeIntLE(0x81A4 shl 16) // external attributes: regular file 0644
            writeIntLE(entry.localOffset.toInt())
            raf.write(entry.name)
        }
        val centralSize = raf.filePointer - centralStart
        writeIntLE(0x06054b50)
        writeShortLE(0)
        writeShortLE(0)
        writeShortLE(central.size)
        writeShortLE(central.size)
        writeIntLE(centralSize.toInt())
        writeIntLE(centralStart.toInt())
        writeShortLE(0)
        raf.close()
    }

    private fun writeShortLE(v: Int) {
        raf.write(v and 0xFF)
        raf.write((v ushr 8) and 0xFF)
    }

    private fun writeIntLE(v: Int) {
        raf.write(v and 0xFF)
        raf.write((v ushr 8) and 0xFF)
        raf.write((v ushr 16) and 0xFF)
        raf.write((v ushr 24) and 0xFF)
    }

    private fun dosDateTime(timeMillis: Long): Pair<Int, Int> {
        val cal = Calendar.getInstance()
        if (timeMillis > 0) cal.timeInMillis = timeMillis
        val year = cal.get(Calendar.YEAR).coerceIn(1980, 2107)
        val dosDate = ((year - 1980) shl 9) or
            ((cal.get(Calendar.MONTH) + 1) shl 5) or
            cal.get(Calendar.DAY_OF_MONTH)
        val dosTime = (cal.get(Calendar.HOUR_OF_DAY) shl 11) or
            (cal.get(Calendar.MINUTE) shl 5) or
            (cal.get(Calendar.SECOND) / 2)
        return dosTime to dosDate
    }

    private class CountingStream(private val raf: RandomAccessFile) : OutputStream() {
        override fun write(b: Int) {
            raf.write(b)
        }

        override fun write(b: ByteArray, off: Int, len: Int) {
            raf.write(b, off, len)
        }
    }
}
