package com.blacklabs.linkbin

import com.blacklabs.linkbin.clone.AxmlPatch
import com.blacklabs.linkbin.clone.CloneSigning
import com.blacklabs.linkbin.clone.InstallResultText
import com.blacklabs.linkbin.clone.SplitMerger
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.KeyPairGenerator
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/**
 * Synthetic split-set tests for the merge-splits clone path: a minimal
 * base + config splits (dex/lib/assets/res/resources.arsc/manifest-ish
 * entries) is merged into one APK, the base manifest is renamed with its
 * split attributes stripped, and the result is signed v1+v2+v3 with one
 * key and verified with apksig. No Android runtime needed.
 */

/** Minimal binary AndroidManifest.xml builder (string/resource/boolean attrs). */
private class MergeAxmlBuilder {
    data class Attr(
        val name: String,
        val value: String? = null,
        val resource: Boolean = false,
        val boolean: Boolean? = null
    )

    data class Node(val name: String, val attrs: List<Attr>, val children: List<Node>)

    private val strings = ArrayList<String>()
    private fun intern(s: String): Int {
        val i = strings.indexOf(s)
        if (i >= 0) return i
        strings.add(s)
        return strings.size - 1
    }

    private fun collect(node: Node) {
        intern(node.name)
        for (a in node.attrs) {
            intern(a.name)
            a.value?.let { intern(it) }
        }
        node.children.forEach { collect(it) }
    }

    private fun u16(out: ByteArrayOutputStream, v: Int) {
        out.write(v and 0xFF); out.write((v ushr 8) and 0xFF)
    }

    private fun i32(out: ByteArrayOutputStream, v: Int) {
        out.write(v and 0xFF); out.write((v ushr 8) and 0xFF)
        out.write((v ushr 16) and 0xFF); out.write((v ushr 24) and 0xFF)
    }

    private fun len8(out: ByteArrayOutputStream, len: Int) {
        if (len < 0x80) out.write(len)
        else {
            out.write(0x80 or (len ushr 8)); out.write(len and 0xFF)
        }
    }

    private fun pool(): ByteArray {
        val data = ByteArrayOutputStream()
        val offsets = IntArray(strings.size)
        for ((index, s) in strings.withIndex()) {
            offsets[index] = data.size()
            val bytes = s.toByteArray(Charsets.UTF_8)
            len8(data, s.length); len8(data, bytes.size)
            data.write(bytes); data.write(0)
        }
        val stringsStart = 28 + 4 * strings.size
        while ((stringsStart + data.size()) % 4 != 0) data.write(0)
        val size = stringsStart + data.size()
        val out = ByteArrayOutputStream()
        u16(out, 0x0001); u16(out, 28); i32(out, size)
        i32(out, strings.size); i32(out, 0); i32(out, 0x100)
        i32(out, stringsStart); i32(out, 0)
        for (o in offsets) i32(out, o)
        out.write(data.toByteArray())
        return out.toByteArray()
    }

    private fun element(out: ByteArrayOutputStream, node: Node) {
        val size = 36 + 20 * node.attrs.size
        u16(out, 0x0102); u16(out, 16); i32(out, size)
        i32(out, 0); i32(out, -1) // line, comment
        i32(out, -1); i32(out, intern(node.name)) // ns, name
        u16(out, 20); u16(out, 20); u16(out, node.attrs.size)
        u16(out, 0xFFFF); u16(out, 0xFFFF); u16(out, 0xFFFF)
        for (a in node.attrs) {
            i32(out, -1); i32(out, intern(a.name))
            when {
                a.resource -> {
                    i32(out, -1)
                    u16(out, 8); out.write(0); out.write(0x01) // TYPE_REFERENCE
                    i32(out, 0x7F010001)
                }
                a.boolean != null -> {
                    i32(out, -1)
                    u16(out, 8); out.write(0); out.write(0x12) // TYPE_BOOLEAN
                    i32(out, if (a.boolean) -1 else 0)
                }
                else -> {
                    val idx = intern(a.value ?: "")
                    i32(out, idx)
                    u16(out, 8); out.write(0); out.write(0x03) // TYPE_STRING
                    i32(out, idx)
                }
            }
        }
        node.children.forEach { element(out, it) }
        u16(out, 0x0103); u16(out, 16); i32(out, 24)
        i32(out, 0); i32(out, -1)
        i32(out, -1); i32(out, intern(node.name))
    }

    fun build(root: Node): ByteArray {
        collect(root)
        val body = ByteArrayOutputStream()
        body.write(pool())
        element(body, root)
        val out = ByteArrayOutputStream()
        u16(out, 0x0003); u16(out, 8); i32(out, body.size() + 8)
        out.write(body.toByteArray())
        return out.toByteArray()
    }
}

private fun mAttr(name: String, value: String) = MergeAxmlBuilder.Attr(name, value)
private fun mBool(name: String, value: Boolean) =
    MergeAxmlBuilder.Attr(name, boolean = value)
private fun mNode(
    name: String,
    attrs: List<MergeAxmlBuilder.Attr> = emptyList(),
    children: List<MergeAxmlBuilder.Node> = emptyList()
) = MergeAxmlBuilder.Node(name, attrs, children)

private fun baseManifest(): ByteArray = MergeAxmlBuilder().build(
    mNode(
        "manifest",
        listOf(
            mAttr("package", "com.example.app"),
            mAttr("splitTypes", "config.arm64_v8a,config.en"),
            mAttr("requiredSplitTypes", "config.arm64_v8a")
        ),
        listOf(
            mNode(
                "uses-split",
                listOf(mAttr("name", "config.en"), mBool("required", true))
            ),
            mNode(
                "application",
                listOf(
                    mAttr("name", ".App"),
                    mAttr("label", "Original"),
                    mBool("isSplitRequired", true)
                ),
                listOf(
                    mNode(
                        "activity",
                        listOf(mAttr("name", ".MainActivity")),
                        listOf(
                            mNode(
                                "intent-filter", emptyList(),
                                listOf(
                                    mNode(
                                        "action",
                                        listOf(mAttr("name", "android.intent.action.MAIN"))
                                    ),
                                    mNode(
                                        "category",
                                        listOf(
                                            mAttr(
                                                "name",
                                                "android.intent.category.LAUNCHER"
                                            )
                                        )
                                    )
                                )
                            )
                        )
                    ),
                    mNode(
                        "provider",
                        listOf(
                            mAttr("name", "androidx.core.content.FileProvider"),
                            mAttr("authorities", "com.example.app.fileprovider")
                        )
                    ),
                    mNode(
                        "meta-data",
                        listOf(
                            mAttr("name", "com.android.vending.splits"),
                            mAttr("value", "split-list")
                        )
                    )
                )
            )
        )
    )
)

private fun splitManifest(split: String): ByteArray = MergeAxmlBuilder().build(
    mNode(
        "manifest",
        listOf(mAttr("package", "com.example.app"), mAttr("split", split)),
        listOf(
            mNode(
                "application",
                listOf(mBool("isSplitRequired", true))
            )
        )
    )
)

/** One synthetic APK part: (entry name, content, stored?) triples. */
private fun writePart(file: File, entries: List<Triple<String, ByteArray, Boolean>>) {
    ZipOutputStream(file.outputStream()).use { zip ->
        for ((name, bytes, stored) in entries) {
            val entry = ZipEntry(name)
            if (stored) {
                entry.method = ZipEntry.STORED
                entry.size = bytes.size.toLong()
                entry.crc = CRC32().apply { update(bytes) }.value
            }
            zip.putNextEntry(entry)
            zip.write(bytes)
            zip.closeEntry()
        }
    }
}

private fun bytes(text: String) = text.toByteArray(Charsets.UTF_8)
private fun entry(name: String, text: String, stored: Boolean = false) =
    Triple(name, bytes(text), stored)

private fun zipContents(file: File): Map<String, ByteArray> =
    ZipFile(file).use { zip ->
        zip.entries().toList()
            .filter { !it.isDirectory }
            .associate { it.name to zip.getInputStream(it).use { input -> input.readBytes() } }
    }

/** Local-header data offsets + methods, for stored-alignment assertions. */
private fun localHeaders(file: File): Map<String, Pair<Int, Int>> {
    val data = file.readBytes()
    fun u16(off: Int) = (data[off].toInt() and 0xFF) or ((data[off + 1].toInt() and 0xFF) shl 8)
    fun u32(off: Int) = (data[off].toInt() and 0xFF) or
        ((data[off + 1].toInt() and 0xFF) shl 8) or
        ((data[off + 2].toInt() and 0xFF) shl 16) or
        ((data[off + 3].toInt() and 0xFF) shl 24)
    val out = LinkedHashMap<String, Pair<Int, Int>>()
    var off = 0
    while (off + 30 <= data.size && u32(off) == 0x04034b50) {
        val method = u16(off + 8)
        val compressedSize = u32(off + 18)
        val nameLen = u16(off + 26)
        val extraLen = u16(off + 28)
        val name = String(data, off + 30, nameLen, Charsets.UTF_8)
        val dataOffset = off + 30 + nameLen + extraLen
        out[name] = method to dataOffset
        off = dataOffset + compressedSize
    }
    return out
}

class SplitMergeTest {

    @get:Rule val tmp = TemporaryFolder()

    private fun syntheticParts(): Triple<File, File, File> {
        val base = tmp.newFile("base.apk")
        writePart(
            base,
            listOf(
                Triple("AndroidManifest.xml", baseManifest(), false),
                entry("classes.dex", "DEX-BASE-1"),
                entry("classes2.dex", "DEX-BASE-2"),
                entry("resources.arsc", "ARSC-BASE", stored = true),
                entry("res/layout/main.xml", "LAYOUT-BASE"),
                entry("assets/base.txt", "base asset"),
                entry("lib/arm64-v8a/libbase.so", "ELF-BASE", stored = true),
                entry("META-INF/MANIFEST.MF", "Manifest-Version: 1.0\n"),
                entry("META-INF/CERT.SF", "sig"),
                entry("META-INF/CERT.RSA", "cert"),
                entry("stamp-cert-sha256", "stamp"),
                entry(
                    "META-INF/services/com.example.Plugin",
                    "com.example.BasePlugin\n"
                )
            )
        )
        val abiSplit = tmp.newFile("split_config.arm64_v8a.apk")
        writePart(
            abiSplit,
            listOf(
                Triple("AndroidManifest.xml", splitManifest("config.arm64_v8a"), false),
                entry("classes.dex", "DEX-SPLIT-ABI"),
                // Deflated in the split: merge must force stored+aligned.
                entry("lib/arm64-v8a/libsplit.so", "ELF-SPLIT"),
                entry("resources.arsc", "ARSC-SPLIT-ABI", stored = true),
                entry("assets/split.txt", "split asset"),
                entry("res/layout/main.xml", "LAYOUT-SPLIT"),
                entry("META-INF/CERT.SF", "sig"),
                entry(
                    "META-INF/services/com.example.Plugin",
                    "com.example.SplitPlugin\ncom.example.BasePlugin\n"
                )
            )
        )
        val langSplit = tmp.newFile("split_config.en.apk")
        writePart(
            langSplit,
            listOf(
                Triple("AndroidManifest.xml", splitManifest("config.en"), false),
                entry("classes.dex", "DEX-SPLIT-EN"),
                entry("resources.arsc", "ARSC-SPLIT-EN", stored = true),
                entry("assets/lang.txt", "en"),
                entry("res/values-en/strings.xml", "<resources/>")
            )
        )
        return Triple(base, abiSplit, langSplit)
    }

    @Test fun mergeStripSignAndVerify() {
        val (base, abiSplit, langSplit) = syntheticParts()

        // Rename + strip split markers from the base manifest.
        val patched = AxmlPatch.patch(
            manifest = baseManifest(),
            oldPackage = "com.example.app",
            newPackage = "com.example.app.clone1",
            newLabel = "App 2",
            expectedSplitName = "",
            stripSplits = true
        )
        assertNull(patched.splitName)
        assertTrue(patched.labelApplied)
        assertTrue("manifest/@splitTypes" in patched.strippedSplitAttrs)
        assertTrue("manifest/@requiredSplitTypes" in patched.strippedSplitAttrs)
        assertTrue("application/@isSplitRequired" in patched.strippedSplitAttrs)
        assertTrue("<uses-split>" in patched.strippedSplitAttrs)
        assertTrue(
            "meta-data com.android.vending.splits" in patched.strippedSplitAttrs
        )
        val info = AxmlPatch.inspect(patched.bytes)
        assertEquals("com.example.app.clone1", info.packageName)
        assertNull(info.splitName)
        assertNull(info.splitTypes)
        assertNull(info.requiredSplitTypes)
        assertNull(info.isSplitRequired)
        assertEquals(
            setOf("com.example.app.clone1.fileprovider"), info.authorities
        )
        assertFalse("com.android.vending.splits" in info.metaDataNames)

        // Merge base + 2 splits into one unsigned APK.
        val unsigned = File(tmp.root, "merged-unsigned.apk")
        val report = SplitMerger.merge(
            base, listOf(abiSplit, langSplit), patched.bytes, unsigned
        )
        assertEquals(4, report.dexFiles)
        assertEquals(2, report.nativeLibs)
        assertEquals(2, report.splitResourceTablesDropped)
        assertEquals(2, report.splitManifestsDropped)
        assertTrue(report.hasResourceLimit)
        assertTrue("res/layout/main.xml" in report.conflictsSkipped)
        assertTrue(report.summary(2).contains("Merged base + 2 splits"))

        val contents = zipContents(unsigned)
        // Dex renumbered base-then-splits, in order.
        assertEquals("DEX-BASE-1", String(contents.getValue("classes.dex")))
        assertEquals("DEX-BASE-2", String(contents.getValue("classes2.dex")))
        assertEquals("DEX-SPLIT-ABI", String(contents.getValue("classes3.dex")))
        assertEquals("DEX-SPLIT-EN", String(contents.getValue("classes4.dex")))
        // Base resource table kept; split tables dropped (honest limit).
        assertEquals("ARSC-BASE", String(contents.getValue("resources.arsc")))
        // Union of lib/assets/res; base wins conflicts.
        assertEquals("ELF-BASE", String(contents.getValue("lib/arm64-v8a/libbase.so")))
        assertEquals("ELF-SPLIT", String(contents.getValue("lib/arm64-v8a/libsplit.so")))
        assertEquals("base asset", String(contents.getValue("assets/base.txt")))
        assertEquals("split asset", String(contents.getValue("assets/split.txt")))
        assertEquals("en", String(contents.getValue("assets/lang.txt")))
        assertEquals("LAYOUT-BASE", String(contents.getValue("res/layout/main.xml")))
        assertTrue("res/values-en/strings.xml" in contents)
        // No original signature/stamp entries survive.
        assertFalse(contents.keys.any { it.endsWith(".SF") || it.endsWith(".RSA") })
        assertFalse("META-INF/MANIFEST.MF" in contents)
        assertFalse("stamp-cert-sha256" in contents)
        // Service registrations merged, duplicates removed.
        val services = String(contents.getValue("META-INF/services/com.example.Plugin"))
        assertEquals(
            listOf("com.example.BasePlugin", "com.example.SplitPlugin"),
            services.lines().filter { it.isNotBlank() }
        )
        // Merged manifest is the patched base manifest.
        val mergedInfo = AxmlPatch.inspect(contents.getValue("AndroidManifest.xml"))
        assertEquals("com.example.app.clone1", mergedInfo.packageName)
        assertNull(mergedInfo.splitName)
        assertNull(mergedInfo.requiredSplitTypes)

        // Stored + aligned where Android memory-maps.
        val headers = localHeaders(unsigned)
        val (soMethod, soOffset) = headers.getValue("lib/arm64-v8a/libsplit.so")
        assertEquals(ZipEntry.STORED, soMethod)
        assertEquals(0, soOffset % 16384)
        val (arscMethod, arscOffset) = headers.getValue("resources.arsc")
        assertEquals(ZipEntry.STORED, arscMethod)
        assertEquals(0, arscOffset % 4)

        // Sign v1+v2+v3 with one key; apksig must verify all three.
        val keyPair = KeyPairGenerator.getInstance("RSA").apply {
            initialize(2048)
        }.generateKeyPair()
        val certificate = CloneSigning.selfSignedCertificate(keyPair)
        val signed = File(tmp.root, "merged-signed.apk")
        CloneSigning.sign(unsigned, signed, "linkbin-clone", keyPair.private, certificate)
        val verification = CloneSigning.verify(signed)
        assertTrue(
            "apksig verify failed: ${verification.firstIssue}",
            verification.verified
        )
        assertTrue("v1 scheme", verification.v1)
        assertTrue("v2 scheme", verification.v2)
        assertTrue("v3 scheme", verification.v3)
        // v1 signature files present in the signed APK.
        assertTrue(
            zipContents(signed).keys.any { it.endsWith(".SF") }
        )
    }

    @Test fun mergeRefusesEmptySplitListAndNoDex() {
        val (base, abiSplit, _) = syntheticParts()
        try {
            SplitMerger.merge(
                base, emptyList(), baseManifest(), File(tmp.root, "x.apk")
            )
            fail("expected MergeException for no splits")
        } catch (expected: SplitMerger.MergeException) {
            assertTrue(expected.message!!.contains("No splits"))
        }
        val noDexBase = tmp.newFile("nodex-base.apk")
        writePart(
            noDexBase,
            listOf(Triple("AndroidManifest.xml", baseManifest(), false))
        )
        val noDexSplit = tmp.newFile("nodex-split.apk")
        writePart(
            noDexSplit,
            listOf(
                Triple("AndroidManifest.xml", splitManifest("config.en"), false),
                entry("assets/lang.txt", "en")
            )
        )
        try {
            SplitMerger.merge(
                noDexBase, listOf(noDexSplit), baseManifest(),
                File(tmp.root, "y.apk")
            )
            fail("expected MergeException for no dex")
        } catch (expected: SplitMerger.MergeException) {
            assertTrue(expected.message!!.contains("classes.dex"))
        }
        assertTrue(abiSplit.exists())
    }

    @Test fun exactInstallResultText() {
        val raw = "INSTALL_FAILED_MISSING_SPLIT: Missing split for " +
            "com.example.app.clone1: config.arm64_v8a"
        val exact = InstallResultText.exact(4, raw, "com.example.app.clone1")
        // Status code, name, verbatim message and package all present.
        assertTrue(exact.contains("status 4 (STATUS_FAILURE_INVALID)"))
        assertTrue(exact.contains(raw))
        assertTrue(exact.contains("package: com.example.app.clone1"))
        assertEquals(
            "INSTALL_FAILED_MISSING_SPLIT", InstallResultText.installCode(raw)
        )
        assertTrue(
            InstallResultText.hint(4, raw)!!.contains("expects a split")
        )
        // Missing message is stated, never invented.
        assertTrue(
            InstallResultText.exact(1, null).contains("no status message")
        )
        assertEquals("STATUS_UNKNOWN", InstallResultText.statusName(99))
        // Fallback policy: cancellation/block/storage would fail the same
        // way as a set; invalid/conflict/session failure may not.
        assertFalse(InstallResultText.splitSetFallbackWorthTrying(3)) // aborted
        assertFalse(InstallResultText.splitSetFallbackWorthTrying(2)) // blocked
        assertFalse(InstallResultText.splitSetFallbackWorthTrying(6)) // storage
        assertFalse(InstallResultText.splitSetFallbackWorthTrying(0)) // success
        assertTrue(InstallResultText.splitSetFallbackWorthTrying(4)) // invalid
        assertTrue(InstallResultText.splitSetFallbackWorthTrying(5)) // conflict
        assertTrue(InstallResultText.splitSetFallbackWorthTrying(null))
    }
}
