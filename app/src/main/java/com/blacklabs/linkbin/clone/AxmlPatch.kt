package com.blacklabs.linkbin.clone

import java.io.ByteArrayOutputStream

/**
 * Patches a binary AndroidManifest.xml (AXML) so the same APK can install
 * side by side under a different package name.
 *
 * How it works: the file is a header chunk followed by a string pool chunk,
 * an optional resource map, then namespace / element chunks. Attribute values
 * that are strings point into the pool by index. Instead of editing pool
 * entries in place (an entry can be shared by unrelated attributes, and a
 * longer replacement would not fit), new values are appended to the pool,
 * the pool is rebuilt from scratch (UTF-8 and UTF-16 pools both handled,
 * style spans preserved), and only the attributes that must change are
 * repointed at the new entries. Everything else is copied byte for byte.
 *
 * Attributes rewritten:
 *  - manifest/@package                     -> the clone package (required)
 *  - manifest/@sharedUserId (+ label)      -> removed; a clone has its own
 *                                             uid and a different signature,
 *                                             so keeping it would fail install
 *  - application/@label                    -> the clone name, but only when the
 *                                             label is a literal string. A
 *                                             resource reference (@string/...)
 *                                             is left alone and reported.
 *  - provider/@authorities                 -> each authority equal to, or
 *                                             under, the old package moves
 *                                             under the clone package
 *  - permission definitions and uses       -> names under the old package
 *    (permission, permission-tree/group,
 *     uses-permission[-sdk-23/-m]/@name,
 *     @permission/@readPermission/
 *     @writePermission on components)
 *  - @targetPackage, @taskAffinity,
 *    @process (absolute forms)            -> moved under the clone package
 *
 * Class names (activity/@name, application/@name, ...) are deliberately NOT
 * touched: the dex code still lives under the original class names.
 */
object AxmlPatch {

    class PatchException(message: String) : Exception(message)

    data class Result(
        val bytes: ByteArray,
        /** True when application/@label was a literal string and now shows the clone name. */
        val labelApplied: Boolean,
        /** How many provider authorities were moved under the clone package. */
        val authoritiesPatched: Int,
        /** True when a sharedUserId attribute was dropped. */
        val sharedUserIdRemoved: Boolean
    )

    private const val CHUNK_STRING_POOL = 0x0001
    private const val CHUNK_START_ELEMENT = 0x0102
    private const val TYPE_STRING = 0x03
    private const val POOL_UTF8_FLAG = 0x100

    private class Chunk(val offset: Int, val type: Int, val headerSize: Int, val size: Int)

    private class Pool(
        val strings: List<String>,
        val utf8: Boolean,
        val styleOffsets: List<Int>,
        val styleBytes: ByteArray
    )

    fun patch(manifest: ByteArray, oldPackage: String, newPackage: String, newLabel: String?): Result {
        if (manifest.size < 8 || u16(manifest, 0) != 0x0003) {
            throw PatchException("AndroidManifest.xml is not in binary XML format")
        }
        val chunks = ArrayList<Chunk>()
        var off = 8
        while (off + 8 <= manifest.size) {
            val type = u16(manifest, off)
            val headerSize = u16(manifest, off + 2)
            val size = u32(manifest, off + 4)
            if (size < 8 || off + size > manifest.size) {
                throw PatchException("AndroidManifest.xml has a damaged chunk table")
            }
            chunks.add(Chunk(off, type, headerSize, size))
            off += size
        }
        val poolChunk = chunks.firstOrNull { it.type == CHUNK_STRING_POOL }
            ?: throw PatchException("AndroidManifest.xml has no string pool")
        val pool = decodePool(manifest, poolChunk)
        val strings = pool.strings

        fun str(index: Int): String? = if (index in strings.indices) strings[index] else null

        // chunk offset -> list of (attribute index, new value); null value = drop the attribute
        val attrPatches = HashMap<Int, MutableList<Pair<Int, String?>>>()
        var packageDone = false
        var labelApplied = false
        var authoritiesPatched = 0
        var sharedUserIdRemoved = false

        fun moved(value: String): String? = when {
            value == oldPackage -> newPackage
            value.startsWith("$oldPackage.") -> newPackage + value.substring(oldPackage.length)
            else -> null
        }

        for (chunk in chunks) {
            if (chunk.type != CHUNK_START_ELEMENT) continue
            val element = str(i32(manifest, chunk.offset + 20)) ?: continue
            val attributeStart = u16(manifest, chunk.offset + 24)
            val attributeSize = u16(manifest, chunk.offset + 26)
            val attributeCount = u16(manifest, chunk.offset + 28)
            if (attributeSize < 20) continue
            val base = chunk.offset + 16 + attributeStart
            for (i in 0 until attributeCount) {
                val a = base + i * attributeSize
                if (a + 20 > chunk.offset + chunk.size) break
                val name = str(i32(manifest, a + 4)) ?: continue
                val raw = i32(manifest, a + 8)
                val dataType = manifest[a + 15].toInt() and 0xFF
                val data = u32(manifest, a + 16)
                // String value: the raw value when present, else a typed string.
                // Resource references and other typed values give null here.
                val value = when {
                    raw >= 0 -> str(raw)
                    dataType == TYPE_STRING -> str(data)
                    else -> null
                } ?: continue

                var replacement: String? = null
                var drop = false
                when {
                    element == "manifest" && name == "package" && value == oldPackage -> {
                        replacement = newPackage
                        packageDone = true
                    }
                    element == "manifest" && (name == "sharedUserId" || name == "sharedUserLabel") -> {
                        drop = true
                        if (name == "sharedUserId") sharedUserIdRemoved = true
                    }
                    element == "application" && name == "label" && !newLabel.isNullOrBlank() -> {
                        replacement = newLabel
                        labelApplied = true
                    }
                    name == "authorities" -> {
                        val parts = value.split(';')
                        val out = parts.map { p -> moved(p) ?: p }
                        if (out != parts) {
                            replacement = out.joinToString(";")
                            authoritiesPatched += parts.count { moved(it) != null }
                        }
                    }
                    name == "permission" || name == "readPermission" || name == "writePermission" ->
                        replacement = moved(value)?.takeIf { value != oldPackage }
                    name == "name" && element in PERMISSION_ELEMENTS ->
                        replacement = moved(value)?.takeIf { value != oldPackage }
                    name == "targetPackage" && value == oldPackage -> replacement = newPackage
                    name == "taskAffinity" -> replacement = moved(value)
                    name == "process" -> replacement = when {
                        value == oldPackage -> newPackage
                        value.startsWith("$oldPackage:") -> newPackage + value.substring(oldPackage.length)
                        value.startsWith("$oldPackage.") -> newPackage + value.substring(oldPackage.length)
                        else -> null
                    }
                }
                if (drop) {
                    attrPatches.getOrPut(chunk.offset) { ArrayList() }.add(i to null)
                } else if (replacement != null && replacement != value) {
                    attrPatches.getOrPut(chunk.offset) { ArrayList() }.add(i to replacement)
                }
            }
        }
        if (!packageDone) {
            throw PatchException("Could not find the package name inside AndroidManifest.xml")
        }

        // Append every new value to the pool first so attribute indices are known.
        val newStrings = ArrayList(strings)
        fun intern(s: String): Int {
            val existing = newStrings.indexOf(s)
            if (existing >= 0) return existing
            newStrings.add(s)
            return newStrings.size - 1
        }
        for ((_, list) in attrPatches) for ((_, v) in list) if (v != null) intern(v)

        val out = ByteArrayOutputStream(manifest.size + 1024)
        out.write(ByteArray(8)) // file header, filled in at the end
        for (chunk in chunks) {
            if (chunk.type == CHUNK_STRING_POOL) {
                out.write(encodePool(newStrings, pool.utf8, pool.styleOffsets, pool.styleBytes))
                continue
            }
            var bytes = manifest.copyOfRange(chunk.offset, chunk.offset + chunk.size)
            val list = attrPatches[chunk.offset]
            if (list != null) {
                val attributeStart = u16(manifest, chunk.offset + 24)
                val attributeSize = u16(manifest, chunk.offset + 26)
                val attributeCount = u16(manifest, chunk.offset + 28)
                val base = 16 + attributeStart
                for ((index, v) in list) {
                    if (v == null) continue
                    val a = base + index * attributeSize
                    val ni = newStrings.indexOf(v)
                    putI32(bytes, a + 8, ni)          // raw value
                    bytes[a + 15] = TYPE_STRING.toByte() // typed value: string
                    putI32(bytes, a + 16, ni)         // typed value: pool index
                }
                val drops = list.filter { it.second == null }.map { it.first }.toSet()
                if (drops.isNotEmpty()) {
                    val kept = ByteArrayOutputStream(bytes.size)
                    kept.write(bytes, 0, base)
                    for (i in 0 until attributeCount) {
                        if (i in drops) continue
                        kept.write(bytes, base + i * attributeSize, attributeSize)
                    }
                    val tailStart = base + attributeCount * attributeSize
                    if (tailStart < bytes.size) kept.write(bytes, tailStart, bytes.size - tailStart)
                    bytes = kept.toByteArray()
                    putU16(bytes, 28, attributeCount - drops.size)
                    putI32(bytes, 4, bytes.size)
                }
            }
            out.write(bytes)
        }
        val result = out.toByteArray()
        putU16(result, 0, 0x0003)
        putU16(result, 2, 8)
        putI32(result, 4, result.size)
        return Result(result, labelApplied, authoritiesPatched, sharedUserIdRemoved)
    }

    private val PERMISSION_ELEMENTS = setOf(
        "permission", "permission-tree", "permission-group",
        "uses-permission", "uses-permission-sdk-23", "uses-permission-sdk-m"
    )

    // ---------- string pool ----------

    private fun decodePool(b: ByteArray, chunk: Chunk): Pool {
        val off = chunk.offset
        if (chunk.size < 28) throw PatchException("AndroidManifest.xml string pool is damaged")
        val stringCount = u32(b, off + 8)
        val styleCount = u32(b, off + 12)
        val flags = u32(b, off + 16)
        val stringsStart = u32(b, off + 20)
        val stylesStart = u32(b, off + 24)
        val utf8 = flags and POOL_UTF8_FLAG != 0
        if (stringCount < 0 || stringCount > 1_000_000) {
            throw PatchException("AndroidManifest.xml string pool is damaged")
        }
        val offsetsBase = off + maxOf(28, chunk.headerSize)
        val strings = ArrayList<String>(stringCount)
        for (i in 0 until stringCount) {
            val rel = u32(b, offsetsBase + 4 * i)
            var p = off + stringsStart + rel
            if (p < off || p >= off + chunk.size) {
                throw PatchException("AndroidManifest.xml string pool is damaged")
            }
            if (utf8) {
                val charLen = readLen8(b, p); p = charLen.second
                val byteLen = readLen8(b, p); p = byteLen.second
                val len = byteLen.first
                if (len < 0 || p + len > off + chunk.size) {
                    throw PatchException("AndroidManifest.xml string pool is damaged")
                }
                strings.add(String(b, p, len, Charsets.UTF_8))
            } else {
                var len = u16(b, p); p += 2
                if (len and 0x8000 != 0) {
                    len = ((len and 0x7FFF) shl 16) or u16(b, p); p += 2
                }
                if (p + len * 2 > off + chunk.size) {
                    throw PatchException("AndroidManifest.xml string pool is damaged")
                }
                strings.add(String(b, p, len * 2, Charsets.UTF_16LE))
            }
        }
        val styleOffsets = ArrayList<Int>()
        for (i in 0 until styleCount) styleOffsets.add(u32(b, offsetsBase + 4 * stringCount + 4 * i))
        val styleBytes = if (styleCount > 0 && stylesStart in 1 until chunk.size) {
            b.copyOfRange(off + stylesStart, off + chunk.size)
        } else ByteArray(0)
        return Pool(strings, utf8, styleOffsets, styleBytes)
    }

    private fun encodePool(
        strings: List<String>,
        utf8: Boolean,
        styleOffsets: List<Int>,
        styleBytes: ByteArray
    ): ByteArray {
        val data = ByteArrayOutputStream()
        val offsets = IntArray(strings.size)
        for ((index, s) in strings.withIndex()) {
            offsets[index] = data.size()
            if (utf8) {
                val bytes = s.toByteArray(Charsets.UTF_8)
                writeLen8(data, s.length)
                writeLen8(data, bytes.size)
                data.write(bytes)
                data.write(0)
            } else {
                if (s.length < 0x8000) {
                    writeU16(data, s.length)
                } else {
                    writeU16(data, 0x8000 or (s.length ushr 16))
                    writeU16(data, s.length and 0xFFFF)
                }
                data.write(s.toByteArray(Charsets.UTF_16LE))
                data.write(0); data.write(0)
            }
        }
        val stringsStart = 28 + 4 * (strings.size + styleOffsets.size)
        while ((stringsStart + data.size()) % 4 != 0) data.write(0)
        val stylesStart = if (styleOffsets.isNotEmpty()) stringsStart + data.size() else 0
        var size = stringsStart + data.size() + if (styleOffsets.isNotEmpty()) styleBytes.size else 0
        while (size % 4 != 0) size++

        val out = ByteArrayOutputStream(size)
        writeU16(out, CHUNK_STRING_POOL)
        writeU16(out, 28)
        writeI32(out, size)
        writeI32(out, strings.size)
        writeI32(out, styleOffsets.size)
        writeI32(out, if (utf8) POOL_UTF8_FLAG else 0)
        writeI32(out, stringsStart)
        writeI32(out, stylesStart)
        for (o in offsets) writeI32(out, o)
        for (o in styleOffsets) writeI32(out, o)
        out.write(data.toByteArray())
        if (styleOffsets.isNotEmpty()) out.write(styleBytes)
        while (out.size() < size) out.write(0)
        return out.toByteArray()
    }

    /** UTF-8 pool length: one byte under 0x80, otherwise two with the high bit set. */
    private fun readLen8(b: ByteArray, p: Int): Pair<Int, Int> {
        val first = b[p].toInt() and 0xFF
        return if (first and 0x80 != 0) {
            (((first and 0x7F) shl 8) or (b[p + 1].toInt() and 0xFF)) to p + 2
        } else {
            first to p + 1
        }
    }

    private fun writeLen8(out: ByteArrayOutputStream, len: Int) {
        if (len < 0x80) {
            out.write(len)
        } else {
            out.write(0x80 or (len ushr 8))
            out.write(len and 0xFF)
        }
    }

    // ---------- little-endian helpers ----------

    private fun u16(b: ByteArray, off: Int): Int =
        (b[off].toInt() and 0xFF) or ((b[off + 1].toInt() and 0xFF) shl 8)

    private fun u32(b: ByteArray, off: Int): Int =
        (b[off].toInt() and 0xFF) or
            ((b[off + 1].toInt() and 0xFF) shl 8) or
            ((b[off + 2].toInt() and 0xFF) shl 16) or
            ((b[off + 3].toInt() and 0xFF) shl 24)

    private fun i32(b: ByteArray, off: Int): Int = u32(b, off)

    private fun putU16(b: ByteArray, off: Int, v: Int) {
        b[off] = (v and 0xFF).toByte()
        b[off + 1] = ((v ushr 8) and 0xFF).toByte()
    }

    private fun putI32(b: ByteArray, off: Int, v: Int) {
        b[off] = (v and 0xFF).toByte()
        b[off + 1] = ((v ushr 8) and 0xFF).toByte()
        b[off + 2] = ((v ushr 16) and 0xFF).toByte()
        b[off + 3] = ((v ushr 24) and 0xFF).toByte()
    }

    private fun writeU16(out: ByteArrayOutputStream, v: Int) {
        out.write(v and 0xFF)
        out.write((v ushr 8) and 0xFF)
    }

    private fun writeI32(out: ByteArrayOutputStream, v: Int) {
        out.write(v and 0xFF)
        out.write((v ushr 8) and 0xFF)
        out.write((v ushr 16) and 0xFF)
        out.write((v ushr 24) and 0xFF)
    }
}
