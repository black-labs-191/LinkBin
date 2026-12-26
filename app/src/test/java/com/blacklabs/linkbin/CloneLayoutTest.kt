package com.blacklabs.linkbin

import com.blacklabs.linkbin.clone.CloneSigning
import com.blacklabs.linkbin.clone.CloneZipWriter
import java.io.ByteArrayInputStream
import java.io.File
import java.security.KeyPairGenerator
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/**
 * Native-library layout regression tests: a clone APK whose .so entries are
 * stored + 16 KB aligned (and resources.arsc stored + 4-byte aligned) must
 * keep that layout through apksig signing, or Android rejects the install
 * with "Failed to extract native libraries, res=-2" when the manifest says
 * extractNativeLibs=false, and the clone cannot load native code on open.
 */
class CloneLayoutTest {

    @get:Rule val tmp = TemporaryFolder()

    @Test fun signedApkKeepsNativeLibAlignment() {
        val unsigned = File(tmp.root, "unsigned.apk")
        CloneZipWriter(unsigned).use { writer ->
            writer.writeDeflated(
                "AndroidManifest.xml",
                ByteArrayInputStream(ByteArray(64) { 1 }), 0L
            )
            writer.writeStored(
                "resources.arsc",
                ByteArrayInputStream(ByteArray(4096) { 2 }), 0L, 4
            )
            writer.writeStored(
                "lib/arm64-v8a/libwhatsapp.so",
                ByteArrayInputStream(ByteArray(200_000) { 3 }), 0L, 16384
            )
            writer.writeStored(
                "lib/arm64-v8a/libsmall.so",
                ByteArrayInputStream(ByteArray(1234) { 4 }), 0L, 16384
            )
        }
        assertTrue(
            "unsigned layout: ${CloneSigning.layoutProblems(unsigned)}",
            CloneSigning.layoutProblems(unsigned).isEmpty()
        )
        val keyPair = KeyPairGenerator.getInstance("RSA")
            .apply { initialize(2048) }.generateKeyPair()
        val cert = CloneSigning.selfSignedCertificate(keyPair)
        val signed = File(tmp.root, "signed.apk")
        CloneSigning.sign(unsigned, signed, "test", keyPair.private, cert)
        assertTrue(CloneSigning.verify(signed).verified)
        assertTrue(
            "signed layout: ${CloneSigning.layoutProblems(signed)}",
            CloneSigning.layoutProblems(signed).isEmpty()
        )
    }

    @Test fun compressedNativeLibIsFlagged() {
        val apk = File(tmp.root, "bad.apk")
        ZipOutputStream(apk.outputStream()).use { zip ->
            zip.putNextEntry(ZipEntry("lib/arm64-v8a/libx.so"))
            zip.write(ByteArray(5000) { 7 })
            zip.closeEntry()
            zip.putNextEntry(ZipEntry("resources.arsc"))
            zip.write(ByteArray(5000) { 8 })
            zip.closeEntry()
        }
        val problems = CloneSigning.layoutProblems(apk)
        assertTrue(problems.any { it.contains("libx.so") })
        assertTrue(problems.any { it.contains("resources.arsc") })
    }
}
