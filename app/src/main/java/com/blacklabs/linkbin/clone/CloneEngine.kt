package com.blacklabs.linkbin.clone

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.android.apksig.ApkSigner
import com.blacklabs.linkbin.apps.AppInfo
import com.blacklabs.linkbin.apps.AppScanner
import com.blacklabs.linkbin.apps.InstallQueue
import com.blacklabs.linkbin.data.Prefs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.io.RandomAccessFile
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.PrivateKey
import java.security.SecureRandom
import java.security.Signature
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import java.util.zip.CRC32
import java.util.zip.Deflater
import java.util.zip.DeflaterOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipFile

/** One clone LinkBin made (or tried to install) and remembers. */
data class CloneRecord(
    val id: String,
    val sourcePackage: String,
    val sourceLabel: String,
    val clonePackage: String,
    val name: String,
    val iconKey: String,
    val createdAt: Long,
    val apkPath: String,
    val versionName: String,
    /** False when the launcher label could not be renamed (it is a string resource). */
    val labelApplied: Boolean
) {
    val apkFile: File get() = File(apkPath)
    val apkSize: Long get() = try { apkFile.length() } catch (_: Exception) { 0L }
}

enum class CloneStage { COPYING, PATCHING, SIGNING, INSTALLING, DONE, FAILED }

/** Live progress of one clone job, shown in the Clone Space screen. */
class CloneJob(
    val id: String,
    val sourcePackage: String,
    val sourceLabel: String,
    val clonePackage: String,
    val name: String
) {
    var stage by mutableStateOf(CloneStage.COPYING)
    var message by mutableStateOf("Starting…")
    var fraction by mutableStateOf(0f)
    val finished: Boolean get() = stage == CloneStage.DONE || stage == CloneStage.FAILED
}

class CloneException(message: String) : Exception(message)

/**
 * The clone engine: keeps the registry of clones, repackages an installed
 * app's base APK under a fresh package name (see [AxmlPatch]), signs it with
 * a key generated and kept on this phone, and hands it to the normal install
 * queue. A clone is a real second copy of the app with its own data folder,
 * so it can hold a second login. It is signed with LinkBin's clone key, not
 * the original developer's key, so apps that check their own signature
 * (banking, some DRM and licence checks) may refuse to run as clones; that
 * is reported, never worked around.
 */
object CloneEngine {

    const val REGISTRY_KEY = "clone.registry"
    private const val KEY_PASS_KEY = "clone.keypass"
    private const val KEY_ALIAS = "linkbin-clone"

    val jobs = mutableStateListOf<CloneJob>()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val lock = Any()
    private val reserved = HashSet<String>()

    /** Google core apps whose signature Android and Google services check. Cloning them cannot work. */
    private val BLOCKED = setOf(
        "com.android.vending",                 // Play Store
        "com.google.android.gms",              // Play services / microG core slot
        "com.google.android.gsf",              // Google Services Framework
        "com.google.android.gm",               // Gmail
        "com.google.android.googlequicksearchbox",
        "com.google.android.partnersetup",
        "com.google.android.onetimeinitializer",
        "com.google.android.setupwizard",
        "com.google.android.webview",
        "com.android.chrome"
    )
    private val BLOCKED_PREFIXES = listOf("com.google.android.syncadapters.")

    // ---------- registry ----------

    fun load(prefs: Prefs): List<CloneRecord> {
        val raw = prefs.custom(REGISTRY_KEY, "")
        if (raw.isBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            val out = ArrayList<CloneRecord>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val clonePkg = o.optString("clone")
                if (clonePkg.isBlank()) continue
                out.add(
                    CloneRecord(
                        id = o.optString("id", clonePkg),
                        sourcePackage = o.optString("source"),
                        sourceLabel = o.optString("sourceLabel"),
                        clonePackage = clonePkg,
                        name = o.optString("name", clonePkg),
                        iconKey = o.optString("icon"),
                        createdAt = o.optLong("created"),
                        apkPath = o.optString("apk"),
                        versionName = o.optString("version"),
                        labelApplied = o.optBoolean("labelApplied", true)
                    )
                )
            }
            out.sortedByDescending { it.createdAt }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun save(prefs: Prefs, records: List<CloneRecord>) {
        val arr = JSONArray()
        for (r in records) {
            arr.put(
                JSONObject()
                    .put("id", r.id)
                    .put("source", r.sourcePackage)
                    .put("sourceLabel", r.sourceLabel)
                    .put("clone", r.clonePackage)
                    .put("name", r.name)
                    .put("icon", r.iconKey)
                    .put("created", r.createdAt)
                    .put("apk", r.apkPath)
                    .put("version", r.versionName)
                    .put("labelApplied", r.labelApplied)
            )
        }
        prefs.saveCustom(REGISTRY_KEY, arr.toString())
    }

    fun countFor(prefs: Prefs, sourcePackage: String): Int =
        load(prefs).count { it.sourcePackage == sourcePackage }

    /** Renames the LinkBin record. The installed clone keeps its launcher name. */
    fun rename(prefs: Prefs, id: String, name: String) {
        val records = load(prefs).map { if (it.id == id) it.copy(name = name) else it }
        save(prefs, records)
    }

    /** Removes the record and the built clone APK. Does not uninstall the clone. */
    fun removeRecord(prefs: Prefs, id: String) {
        val records = load(prefs)
        records.firstOrNull { it.id == id }?.let { rec ->
            try { rec.apkFile.delete() } catch (_: Exception) { }
        }
        save(prefs, records.filter { it.id != id })
    }

    fun dismissJob(job: CloneJob) {
        jobs.remove(job)
    }

    // ---------- eligibility ----------

    /**
     * Why this app cannot be cloned, or null when it can. Checked before any
     * work starts so the screen can explain instead of failing halfway.
     */
    fun blockedReason(ctx: Context, app: AppInfo): String? = when {
        app.pkg == ctx.packageName ->
            "LinkBin itself can't be cloned."
        app.pkg in BLOCKED || BLOCKED_PREFIXES.any { app.pkg.startsWith(it) } ->
            "This is a Google core app. Android and Google services check its signature, " +
                "so a re-signed copy would not sign in or update. Use the microG / Aurora route above instead."
        app.system ->
            "System apps can't be cloned. They rely on system permissions and signatures a copy would not have."
        app.hasSplits ->
            "This app is installed as a base APK plus ${app.splitPaths.size} split APK(s) (language, screen density, " +
                "processor). Cloning only the base would produce a broken app, so it is refused rather than faked."
        !app.enabled ->
            "This app is disabled. Enable it first, then clone it."
        ctx.packageManager.getLaunchIntentForPackage(app.pkg) == null ->
            "This app has no launcher screen to open, so a clone of it could not be used."
        else -> null
    }

    fun isCloneable(ctx: Context, app: AppInfo): Boolean = blockedReason(ctx, app) == null

    /** Hint shown for apps people usually want a second login in. Null for other apps. */
    fun secondLoginHint(pkg: String): String? = when (pkg) {
        "com.whatsapp", "com.whatsapp.w4b" ->
            "Second number: the clone keeps its own chats and login, separate from the original."
        "org.telegram.messenger", "org.thoughtcrime.securesms" ->
            "Second account: the clone signs in separately from the original."
        "com.instagram.android", "com.facebook.katana", "com.facebook.orca",
        "com.twitter.android", "com.snapchat.android", "com.zhiliaoapp.musically" ->
            "Second account: the clone keeps its own login and data."
        else -> null
    }

    /**
     * Next free clone package for a source app: source + ".clone" + n, the
     * first n that is not installed, not already a registered clone, and not
     * reserved by a job that is still building. Unlimited clones per app.
     */
    fun nextClonePackage(ctx: Context, prefs: Prefs, sourcePackage: String): String {
        val taken = HashSet<String>()
        load(prefs).forEach { taken.add(it.clonePackage) }
        synchronized(lock) { taken.addAll(reserved) }
        var n = 1
        while (true) {
            val candidate = "$sourcePackage.clone$n"
            if (candidate !in taken && AppScanner.isInstalled(ctx, candidate) == null) return candidate
            n++
        }
    }

    // ---------- making a clone ----------

    /**
     * Builds and installs a clone in the background (survives leaving the
     * screen). [onDone] is called on the main thread with success and a
     * message for the user. The record is saved as soon as the clone APK is
     * built, even if the install is then cancelled, so it can be installed
     * later from My Clones.
     */
    fun startClone(
        ctx: Context,
        prefs: Prefs,
        app: AppInfo,
        name: String,
        iconKey: String,
        onDone: (Boolean, String) -> Unit
    ) {
        val appCtx = ctx.applicationContext
        blockedReason(appCtx, app)?.let {
            onDone(false, it)
            return
        }
        val clonePackage = synchronized(lock) {
            val candidate = nextClonePackage(appCtx, prefs, app.pkg)
            reserved.add(candidate)
            candidate
        }
        val job = CloneJob(UUID.randomUUID().toString(), app.pkg, app.label, clonePackage, name)
        jobs.add(0, job)
        scope.launch {
            try {
                val record = withContext(Dispatchers.IO) {
                    buildCloneApk(appCtx, prefs, app, clonePackage, name, iconKey, job)
                }
                synchronized(lock) {
                    save(prefs, load(prefs).filter { it.clonePackage != record.clonePackage } + record)
                }
                job.stage = CloneStage.INSTALLING
                job.fraction = 0.95f
                job.message = "Waiting for install confirmation…"
                val (ok, message) = queueInstall(appCtx, record.apkFile, "${record.name}.apk")
                job.stage = if (ok) CloneStage.DONE else CloneStage.FAILED
                job.fraction = 1f
                job.message = message
                onDone(ok, message)
            } catch (e: CloneException) {
                job.stage = CloneStage.FAILED
                job.message = e.message ?: "Cloning failed"
                onDone(false, job.message)
            } catch (e: Exception) {
                job.stage = CloneStage.FAILED
                job.message = "Cloning failed: ${e.message ?: e.javaClass.simpleName}"
                onDone(false, job.message)
            } finally {
                synchronized(lock) { reserved.remove(clonePackage) }
            }
        }
    }

    /** Installs (or reinstalls) a previously built clone APK through the install queue. */
    fun installExisting(
        ctx: Context,
        record: CloneRecord,
        onDone: (Boolean, String) -> Unit
    ) {
        val appCtx = ctx.applicationContext
        if (!record.apkFile.exists()) {
            onDone(false, "The built clone APK is gone. Delete this record and clone the app again.")
            return
        }
        scope.launch {
            val (ok, message) = queueInstall(appCtx, record.apkFile, "${record.name}.apk")
            onDone(ok, message)
        }
    }

    /**
     * Hands a built APK to the shared install queue and waits for Android's
     * confirmation. Returns success plus a user-facing message. When another
     * install is already running the clone stays queued in the install sheet
     * and that is reported as queued, not as installed.
     */
    private suspend fun queueInstall(ctx: Context, file: File, displayName: String): Pair<Boolean, String> {
        if (!InstallQueue.canInstall(ctx)) {
            return false to "Clone built, but LinkBin is not allowed to install apps yet. " +
                "Allow it in the install sheet, then install from My Clones."
        }
        val before = InstallQueue.items.map { it.id }.toSet()
        InstallQueue.addFiles(listOf(file to displayName))
        val item = InstallQueue.items.firstOrNull { it.id !in before }
            ?: return false to "Could not add the clone to the install queue."
        if (InstallQueue.running) {
            return true to "Clone built and queued. Finish the current install, then tap Install in the install sheet."
        }
        val ok = InstallQueue.installOne(ctx, item)
        return if (ok) {
            true to "Clone installed. Open it from My Clones or your launcher."
        } else {
            false to "Install did not finish (${item.message}). The clone APK is kept under My Clones."
        }
    }

    /** Copy + patch + sign. Runs on IO. Throws [CloneException] with a clear reason. */
    private fun buildCloneApk(
        ctx: Context,
        prefs: Prefs,
        app: AppInfo,
        clonePackage: String,
        name: String,
        iconKey: String,
        job: CloneJob
    ): CloneRecord {
        val source = File(app.apkPath)
        if (!source.exists()) throw CloneException("The original app's APK could not be read.")
        if (source.length() > 1_900_000_000L) {
            throw CloneException("This app is too large to clone on the phone (over 1.9 GB).")
        }

        val unsigned = File(ctx.cacheDir, "clone-unsigned-$clonePackage.apk")
        val signedDir = File(ctx.filesDir, "clone/apks").apply { mkdirs() }
        val signed = File(signedDir, "$clonePackage.apk")
        try {
            var labelApplied = false
            ZipFile(source).use { zip ->
                val entries = zip.entries().toList()
                val manifestEntry = entries.firstOrNull { it.name == "AndroidManifest.xml" }
                    ?: throw CloneException("This APK has no AndroidManifest.xml to patch.")
                val kept = entries.filter { !it.isDirectory && !isSignatureEntry(it.name) }
                val totalBytes = kept.sumOf { maxOf(0L, it.size) }.coerceAtLeast(1L)

                job.stage = CloneStage.PATCHING
                job.message = "Rewriting package name to $clonePackage…"
                job.fraction = 0.05f
                val manifestBytes = zip.getInputStream(manifestEntry).use { it.readBytes() }
                val patched = try {
                    AxmlPatch.patch(manifestBytes, app.pkg, clonePackage, name)
                } catch (e: AxmlPatch.PatchException) {
                    throw CloneException(e.message ?: "Could not patch AndroidManifest.xml")
                }
                labelApplied = patched.labelApplied

                job.stage = CloneStage.COPYING
                var copied = 0L
                ZipWriter(unsigned).use { writer ->
                    for (entry in kept) {
                        job.message = "Copying ${entry.name.substringAfterLast('/')}"
                        job.fraction = 0.05f + 0.65f * (copied.toFloat() / totalBytes.toFloat())
                        when {
                            entry.name == "AndroidManifest.xml" ->
                                writer.writeDeflated(entry.name, ByteArrayInputStream(patched.bytes), entry.time)
                            entry.method == ZipEntry.STORED ->
                                zip.getInputStream(entry).use { input ->
                                    writer.writeStored(entry.name, input, entry.time, alignmentFor(entry.name))
                                }
                            else ->
                                zip.getInputStream(entry).use { input ->
                                    writer.writeDeflated(entry.name, input, entry.time)
                                }
                        }
                        copied += maxOf(0L, entry.size)
                    }
                }
            }

            job.stage = CloneStage.SIGNING
            job.message = "Signing with LinkBin's clone key…"
            job.fraction = 0.8f
            val (privateKey, certificate) = loadOrCreateKey(ctx, prefs)
            if (signed.exists()) signed.delete()
            try {
                ApkSigner.Builder(
                    listOf(
                        ApkSigner.SignerConfig.Builder(KEY_ALIAS, privateKey, listOf(certificate)).build()
                    )
                )
                    .setInputApk(unsigned)
                    .setOutputApk(signed)
                    .setV1SigningEnabled(true)
                    .setV2SigningEnabled(true)
                    .setV3SigningEnabled(false)
                    .setV4SigningEnabled(false)
                    .setMinSdkVersion(if (app.minSdk > 0) app.minSdk else 24)
                    .build()
                    .sign()
            } catch (e: Exception) {
                throw CloneException("Signing the clone failed: ${e.message ?: e.javaClass.simpleName}")
            }

            // Sanity check: Android must read the result back as the clone package.
            val check = AppScanner.archiveInfo(ctx, signed)
            if (check == null || check.pkg != clonePackage) {
                signed.delete()
                throw CloneException("The built clone did not verify as $clonePackage, so it was discarded.")
            }

            return CloneRecord(
                id = UUID.randomUUID().toString(),
                sourcePackage = app.pkg,
                sourceLabel = app.label,
                clonePackage = clonePackage,
                name = name,
                iconKey = iconKey,
                createdAt = System.currentTimeMillis(),
                apkPath = signed.absolutePath,
                versionName = app.versionName,
                labelApplied = labelApplied
            )
        } finally {
            try { unsigned.delete() } catch (_: Exception) { }
        }
    }

    private fun isSignatureEntry(name: String): Boolean {
        val upper = name.uppercase(Locale.US)
        if (upper == "META-INF/MANIFEST.MF" || upper == "META-INF/INDEX.LIST") return true
        if (name == "stamp-cert-sha256") return true
        if (!upper.startsWith("META-INF/")) return false
        val leaf = upper.substringAfterLast('/')
        if (leaf.contains('/')) return false
        return leaf.endsWith(".SF") || leaf.endsWith(".RSA") ||
            leaf.endsWith(".DSA") || leaf.endsWith(".EC")
    }

    /** Stored entries Android memory-maps: native libraries page-aligned, resources 4-byte aligned. */
    private fun alignmentFor(name: String): Int = when {
        name.endsWith(".so", ignoreCase = true) -> 4096
        else -> 4
    }

    // ---------- signing key ----------

    /**
     * The one clone signing key for this phone: an RSA key pair generated on
     * first use, kept in a PKCS12 file in LinkBin's private storage
     * (filesDir/clone/clone-signing.p12) with a random password stored in
     * preferences. Every clone is signed with it, so a rebuilt clone can
     * update an installed one. If the key file or its password is lost, a
     * fresh key is generated and older clones can no longer be updated in
     * place (they would need uninstalling first).
     */
    private fun loadOrCreateKey(ctx: Context, prefs: Prefs): Pair<PrivateKey, X509Certificate> {
        synchronized(lock) {
            val dir = File(ctx.filesDir, "clone").apply { mkdirs() }
            val file = File(dir, "clone-signing.p12")
            var password = prefs.custom(KEY_PASS_KEY, "")
            if (password.isBlank()) {
                val bytes = ByteArray(24)
                SecureRandom().nextBytes(bytes)
                password = bytes.joinToString("") { "%02x".format(it) }
                prefs.saveCustom(KEY_PASS_KEY, password)
            }
            if (file.exists()) {
                try {
                    val store = KeyStore.getInstance("PKCS12")
                    file.inputStream().use { store.load(it, password.toCharArray()) }
                    val key = store.getKey(KEY_ALIAS, password.toCharArray()) as? PrivateKey
                    val cert = store.getCertificate(KEY_ALIAS) as? X509Certificate
                    if (key != null && cert != null) return key to cert
                } catch (_: Exception) {
                    // unreadable key file: fall through and generate a fresh key
                }
            }
            val keyPair = KeyPairGenerator.getInstance("RSA").apply {
                initialize(2048, SecureRandom())
            }.generateKeyPair()
            val certificate = selfSignedCertificate(keyPair)
            val store = KeyStore.getInstance("PKCS12")
            store.load(null, password.toCharArray())
            store.setKeyEntry(KEY_ALIAS, keyPair.private, password.toCharArray(), arrayOf<java.security.cert.Certificate>(certificate))
            file.outputStream().use { store.store(it, password.toCharArray()) }
            return keyPair.private to certificate
        }
    }

    /**
     * Builds a self-signed X.509 certificate for the clone key. Android has
     * no public certificate-generation API, so the DER encoding is written
     * out directly: a v1 certificate (serial, SHA256withRSA, issuer =
     * subject, 30-year validity, public key) signed with the key itself.
     */
    private fun selfSignedCertificate(keyPair: KeyPair): X509Certificate {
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

    // ---------- zip writing with stored-entry alignment ----------

    /**
     * Minimal zip writer. java.util.zip cannot align stored entries, and
     * Android memory-maps stored native libraries, so local headers are
     * written here directly: an alignment padding extra field places stored
     * data on the requested boundary, and crc/sizes are patched into the
     * header after the data has streamed through.
     */
    private class ZipWriter(file: File) : AutoCloseable {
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
            if (central.size >= 0xFFFF) throw CloneException("This APK has too many files to clone.")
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
                throw CloneException("A file inside this APK is too large to clone.")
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
}
