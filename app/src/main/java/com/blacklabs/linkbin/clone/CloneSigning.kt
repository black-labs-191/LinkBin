package com.blacklabs.linkbin.clone

import com.android.apksig.ApkSigner
import com.android.apksig.ApkVerifier
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.KeyPair
import java.security.PrivateKey
import java.security.SecureRandom
import java.security.Signature
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Signing for clone APKs: one self-signed key per phone (generated and kept
 * by CloneEngine), every clone part — merged single APK, base and splits —
 * signed v1+v2+v3 with that same key via apksig, then verified with apksig
 * before anything is handed to Android.
 *
 * minSdk is pinned to 21 on purpose: apksig skips v1 (JAR) signing when
 * minSdk >= 24, but config-split manifests often declare no uses-sdk, so
 * verification/install then expects a v1 signature and the split "did not
 * verify". v1+v2+v3 at minSdk 21 verifies on every part, merged or split.
 *
 * Pure JVM + apksig (no Android types) so merge+sign+verify can be unit
 * tested with synthetic split sets.
 */
internal object CloneSigning {

    const val MIN_SDK = 21

    /** Signs [unsigned] into [signed] (overwritten) with v1+v2+v3, same key. */
    fun sign(
        unsigned: File,
        signed: File,
        alias: String,
        privateKey: PrivateKey,
        certificate: X509Certificate
    ) {
        if (signed.exists()) signed.delete()
        ApkSigner.Builder(
            listOf(
                ApkSigner.SignerConfig.Builder(alias, privateKey, listOf(certificate)).build()
            )
        )
            .setInputApk(unsigned)
            .setOutputApk(signed)
            .setV1SigningEnabled(true)
            .setV2SigningEnabled(true)
            .setV3SigningEnabled(true)
            .setV4SigningEnabled(false)
            // Keep stored entries stored and page-aligned through signing:
            // without this apksig may rewrite the zip and destroy the
            // 16 KB alignment native libraries need when the manifest
            // says extractNativeLibs=false (merged WhatsApp install
            // failed with "Failed to extract native libraries, res=-2").
            .setAlignmentPreserved(true)
            .setLibraryPageAlignmentBytes(16384)
            .setMinSdkVersion(MIN_SDK)
            .build()
            .sign()
    }

    data class Verification(
        val verified: Boolean,
        val v1: Boolean,
        val v2: Boolean,
        val v3: Boolean,
        /** First apksig error/warning, verbatim; null when clean. */
        val firstIssue: String?
    )

    /** Verifies [apk] with apksig at the same minSdk it was signed with. */
    fun verify(apk: File): Verification {
        val result = ApkVerifier.Builder(apk)
            .setMinCheckedPlatformVersion(MIN_SDK)
            .build()
            .verify()
        return Verification(
            verified = result.isVerified,
            v1 = result.isVerifiedUsingV1Scheme,
            v2 = result.isVerifiedUsingV2Scheme,
            v3 = result.isVerifiedUsingV3Scheme,
            firstIssue = (result.errors + result.warnings).firstOrNull()?.toString()
        )
    }

    /**
     * Post-sign layout check: every native library must be STORED with its
     * data 16 KB-aligned and resources.arsc STORED 4-byte-aligned, or
     * Android refuses the install (extractNativeLibs=false) or the clone
     * cannot load native code on open. Returns human-readable problems;
     * empty means the layout is installable. Pure JVM zip parsing.
     */
    fun layoutProblems(apk: File): List<String> {
        val problems = ArrayList<String>()
        val bytes = apk.readBytes()
        fun u16(o: Int) = (bytes[o].toInt() and 0xFF) or ((bytes[o + 1].toInt() and 0xFF) shl 8)
        fun u32(o: Int): Long =
            (bytes[o].toLong() and 0xFF) or ((bytes[o + 1].toLong() and 0xFF) shl 8) or
                ((bytes[o + 2].toLong() and 0xFF) shl 16) or
                ((bytes[o + 3].toLong() and 0xFF) shl 24)
        // Central directory is authoritative for method/name/local offset
        // (local headers may carry zero sizes with a data descriptor).
        var eocd = -1
        var i = bytes.size - 22
        while (i >= 0 && i >= bytes.size - 22 - 65536) {
            if (u32(i) == 0x06054b50L) { eocd = i; break }
            i--
        }
        if (eocd < 0) return listOf("not a zip/APK (no central directory)")
        var offset = u32(eocd + 16).toInt()
        val count = u16(eocd + 10)
        repeat(count) {
            if (offset + 46 > bytes.size || u32(offset) != 0x02014b50L) return@repeat
            val method = u16(offset + 10)
            val nameLen = u16(offset + 28)
            val extraLen = u16(offset + 30)
            val commentLen = u16(offset + 32)
            val localOffset = u32(offset + 42).toInt()
            val name = String(bytes, offset + 46, nameLen, Charsets.UTF_8)
            val isLib = name.startsWith("lib/") && name.endsWith(".so", ignoreCase = true)
            if (isLib || name == "resources.arsc") {
                val align = if (isLib) 16384 else 4
                if (method != 0) {
                    problems.add("$name is compressed (method $method), must be stored")
                } else if (localOffset + 30 <= bytes.size &&
                    u32(localOffset) == 0x04034b50L
                ) {
                    val dataStart = localOffset + 30 +
                        u16(localOffset + 26) + u16(localOffset + 28)
                    if (dataStart % align != 0) {
                        problems.add(
                            "$name data at $dataStart is not $align-byte aligned"
                        )
                    }
                }
            }
            offset += 46 + nameLen + extraLen + commentLen
        }
        return problems
    }

    /**
     * Builds a self-signed X.509 certificate for the clone key. Android has
     * no public certificate-generation API, so the DER encoding is written
     * out directly: a v1 certificate (serial, SHA256withRSA, issuer =
     * subject, 30-year validity, public key) signed with the key itself.
     */
    fun selfSignedCertificate(keyPair: KeyPair): X509Certificate {
        val random = SecureRandom()
        val serial = ByteArray(8)
        do {
            random.nextBytes(serial)
            serial[0] = (serial[0].toInt() and 0x7F).toByte()
        } while (serial[0].toInt() == 0)

        val sha256WithRsa = derSequence(
            der(0x06, byteArrayOf(0x2A, 0x86.toByte(), 0x48, 0x86.toByte(), 0xF7.toByte(), 0x0D, 0x01, 0x01, 0x0B)),
            der(0x05, ByteArray(0))
        )
        fun rdn(oidLast: Byte, value: String): ByteArray = der(
            0x31,
            derSequence(
                der(0x06, byteArrayOf(0x55, 0x04, oidLast)),
                der(0x0C, value.toByteArray(Charsets.UTF_8))
            )
        )
        val name = derSequence(rdn(0x03, "LinkBin Clone Signing"), rdn(0x0A, "LinkBin"))
        val now = System.currentTimeMillis()
        val validity = derSequence(
            der(0x18, generalizedTime(Date(now - 86_400_000L))),
            der(0x18, generalizedTime(Date(now + 30L * 365L * 86_400_000L)))
        )
        val tbs = derSequence(
            der(0x02, serial),
            sha256WithRsa,
            name,
            validity,
            name,
            keyPair.public.encoded
        )
        val signer = Signature.getInstance("SHA256withRSA")
        signer.initSign(keyPair.private)
        signer.update(tbs)
        val signature = signer.sign()
        val certDer = derSequence(
            tbs,
            sha256WithRsa,
            der(0x03, byteArrayOf(0) + signature)
        )
        return CertificateFactory.getInstance("X.509")
            .generateCertificate(ByteArrayInputStream(certDer)) as X509Certificate
    }

    private fun generalizedTime(date: Date): ByteArray {
        val format = SimpleDateFormat("yyyyMMddHHmmss'Z'", Locale.US)
        format.timeZone = TimeZone.getTimeZone("UTC")
        return format.format(date).toByteArray(Charsets.US_ASCII)
    }

    private fun der(tag: Int, content: ByteArray): ByteArray {
        val out = ByteArrayOutputStream(content.size + 8)
        out.write(tag)
        val len = content.size
        when {
            len < 0x80 -> out.write(len)
            len < 0x100 -> { out.write(0x81); out.write(len) }
            len < 0x10000 -> { out.write(0x82); out.write(len ushr 8); out.write(len) }
            else -> { out.write(0x83); out.write(len ushr 16); out.write(len ushr 8); out.write(len) }
        }
        out.write(content)
        return out.toByteArray()
    }

    private fun derSequence(vararg parts: ByteArray): ByteArray {
        val content = ByteArrayOutputStream()
        for (part in parts) content.write(part)
        return der(0x30, content.toByteArray())
    }
}
