package com.blacklabs.linkbin.clone

import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.android.apksig.ApkSigner
import com.android.apksig.ApkVerifier
import com.blacklabs.linkbin.apps.AppInfo
import com.blacklabs.linkbin.apps.AppScanner
import com.blacklabs.linkbin.apps.InstallQueue
import com.blacklabs.linkbin.apps.QState
import com.blacklabs.linkbin.apps.SplitKind
import com.blacklabs.linkbin.apps.classifySplit
import com.blacklabs.linkbin.apps.splitKindLabel
import com.blacklabs.linkbin.data.Prefs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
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
    /** Built base APK (the only APK for a single-APK clone). */
    val apkPath: String,
    val versionName: String,
    /** False when the launcher label could not be renamed (it is a string resource). */
    val labelApplied: Boolean,
    /** Built split APKs next to the base, in install order. Empty for single-APK clones. */
    val splitApkPaths: List<String> = emptyList(),
    /** Manifest split names matching [splitApkPaths] (config.arm64_v8a, feature names, ...). */
    val splitNames: List<String> = emptyList()
) {
    val apkFile: File get() = File(apkPath)
    /** Base first, then every split: the exact set that installs together. */
    val apkFiles: List<File> get() = listOf(apkFile) + splitApkPaths.map { File(it) }
    val splitCount: Int get() = splitApkPaths.size
    val isSplitClone: Boolean get() = splitApkPaths.isNotEmpty()
    val apkSize: Long
        get() = apkFiles.sumOf { try { it.length() } catch (_: Exception) { 0L } }
}

enum class CloneStage { COPYING, PATCHING, SIGNING, INSTALLING, DONE, QUEUED, FAILED }

/** Live progress of one clone job, shown in the Clone Space screen. */
class CloneJob(
    val id: String,
    val sourcePackage: String,
    val sourceLabel: String,
    val clonePackage: String,
    val name: String,
    /** Splits in the source app when the job started (0 = single APK). */
    val splitCount: Int = 0
) {
    var stage by mutableStateOf(CloneStage.COPYING)
    var message by mutableStateOf("Starting…")
    var fraction by mutableStateOf(0f)
    val finished: Boolean get() = stage == CloneStage.DONE ||
        stage == CloneStage.QUEUED || stage == CloneStage.FAILED
}

class CloneException(message: String) : Exception(message)

/**
 * The clone engine: keeps the registry of clones, repackages an installed
 * app under a fresh package name (see [AxmlPatch]), signs it with a key
 * generated and kept on this phone, and hands it to the normal install
 * queue. A clone is a real second copy of the app with its own data folder,
 * so it can hold a second login.
 *
 * Split apps (base APK + config/feature splits, the usual Play Store shape
 * for WhatsApp, Facebook, Messenger and most large apps) are cloned as a
 * whole set: the splits Android actually installed for this phone are read
 * from ApplicationInfo.splitSourceDirs, every part's manifest is renamed to
 * the clone package (split names, splitTypes/requiredSplitTypes and
 * isSplitRequired preserved), every part is re-signed with the same clone
 * key, and the set is installed atomically in one PackageInstaller session
 * through the install queue — all of it, or none of it.
 *
 * A clone is signed with LinkBin's clone key, not the original developer's
 * key, so apps that check their own signature (banking, some DRM, licence
 * and Play Integrity checks) may refuse to run or sign in as clones; that
 * is reported, never worked around. Nothing here bypasses signature,
 * login, licensing or integrity protections, and success is only reported
 * once Android confirms the install and the clone is actually present.
 */
object CloneEngine {

    const val REGISTRY_KEY = "clone.registry"
    private const val KEY_PASS_KEY = "clone.keypass"
    private const val KEY_ALIAS = "linkbin-clone"

    /** Sanity caps so a pathological app cannot fill the phone while cloning. */
    private val MAX_TOTAL_BYTES = CloneNames.MAX_TOTAL_BYTES

    val jobs = mutableStateListOf<CloneJob>()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val lock = Any()
    private val reserved = HashSet<String>()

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
                        labelApplied = o.optBoolean("labelApplied", true),
                        splitApkPaths = o.optJSONArray("splitApks").toStringList(),
                        splitNames = o.optJSONArray("splitNames").toStringList()
                    )
                )
            }
            out.sortedByDescending { it.createdAt }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun JSONArray?.toStringList(): List<String> {
        if (this == null) return emptyList()
        val out = ArrayList<String>(length())
        for (i in 0 until length()) optString(i).takeIf { it.isNotBlank() }?.let { out.add(it) }
        return out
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
                    .put("splitApks", JSONArray(r.splitApkPaths))
                    .put("splitNames", JSONArray(r.splitNames))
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

    /** Removes the record and every built clone APK (base + splits). Does not uninstall the clone. */
    fun removeRecord(prefs: Prefs, id: String) {
        val records = load(prefs)
        records.firstOrNull { it.id == id }?.let { rec ->
            rec.apkFiles.forEach { try { it.delete() } catch (_: Exception) { } }
            if (rec.isSplitClone) {
                val dir = rec.apkFile.parentFile
                if (dir != null && dir.name == rec.clonePackage) {
                    try { dir.delete() } catch (_: Exception) { }
                }
            }
        }
        save(prefs, records.filter { it.id != id })
    }

    fun dismissJob(job: CloneJob) {
        jobs.remove(job)
    }

    // ---------- eligibility and compatibility notes ----------

    /**
     * Why this app cannot be cloned, or null when it can. Checked before any
     * work starts so the screen can explain instead of failing halfway.
     * Being a split app is no longer a reason: the whole installed set
     * (base + the config/feature splits this phone uses) is cloned together.
     */
    fun blockedReason(ctx: Context, app: AppInfo): String? = CloneNames.blockedReason(
        ownPackage = ctx.packageName,
        pkg = app.pkg,
        system = app.system,
        apkPath = app.apkPath,
        enabled = app.enabled,
        splitCount = app.splitPaths.size,
        sizeBytes = app.size,
        hasLauncher = ctx.packageManager.getLaunchIntentForPackage(app.pkg) != null
    )

    fun isCloneable(ctx: Context, app: AppInfo): Boolean = blockedReason(ctx, app) == null

    /** Short badge for a split app, e.g. "Base + 6 splits". Null for single-APK apps. */
    fun splitBadge(app: AppInfo): String? =
        if (!app.hasSplits) null
        else "Base + ${app.splitPaths.size} split${if (app.splitPaths.size == 1) "" else "s"}"

    /**
     * What the installed splits are for, judged from their file names, e.g.
     * "Processor · arm64-v8a · Language · EN · Screen density · XXHDPI".
     * Null for single-APK apps.
     */
    fun splitDetail(app: AppInfo): String? {
        if (!app.hasSplits) return null
        val byKind = LinkedHashMap<SplitKind, MutableList<String?>>()
        for (path in app.splitPaths) {
            val (kind, qualifier) = classifySplit(path, null)
            byKind.getOrPut(kind) { ArrayList() }.add(qualifier)
        }
        val order = listOf(
            SplitKind.ABI, SplitKind.DENSITY, SplitKind.LANGUAGE,
            SplitKind.FEATURE, SplitKind.CONFIG, SplitKind.OTHER, SplitKind.BASE
        )
        return order.filter { it in byKind }.joinToString(" · ") { kind ->
            val qualifiers = byKind.getValue(kind).filterNotNull().distinct()
            when {
                kind == SplitKind.LANGUAGE && qualifiers.isNotEmpty() ->
                    "Language · " + qualifiers.joinToString(", ") { it.uppercase(Locale.US) }
                kind == SplitKind.FEATURE && qualifiers.isNotEmpty() ->
                    "Feature · " + qualifiers.joinToString(", ")
                else -> splitKindLabel(kind, qualifiers.firstOrNull())
            }
        }.ifBlank { null }
    }

    /**
     * Honest per-app note shown before cloning: how a split set is handled,
     * and known signature/login limits for this app. Null when there is
     * nothing specific to warn about. Installing is never presented as a
     * guarantee that the app will accept the clone.
     */
    fun compatibilityNote(app: AppInfo): String? {
        val notes = ArrayList<String>()
        if (CloneNames.isUpdatedSystemApp(app.system, app.apkPath)) {
            notes.add(
                "This app came preinstalled and was updated from the Play Store, " +
                    "so its current copy can be cloned. The clone will not get " +
                    "any system/signature permissions the original has, and " +
                    "features that rely on them may not work in the clone."
            )
        }
        if (app.hasSplits) {
            notes.add(
                "Split app: the base APK and its ${app.splitPaths.size} installed " +
                    "split(s)" + (splitDetail(app)?.let { " ($it)" } ?: "") +
                    " are copied, renamed and signed together, then installed as " +
                    "one set. Nothing is downloaded and the original is not touched. " +
                    "On-demand feature modules that were never downloaded are not " +
                    "included, and the clone cannot fetch them from the Play Store."
            )
        }
        when (app.pkg) {
            "com.whatsapp", "com.whatsapp.w4b" -> notes.add(
                "WhatsApp can treat a re-signed copy as a modified/unofficial app " +
                    "and may restrict the number, so verify the clone with a second " +
                    "number you can afford to lose — not your main number. A chat " +
                    "backup only restores to its own number and Google account."
            )
            "com.facebook.katana", "com.facebook.orca", "com.instagram.android" -> notes.add(
                "Meta apps can check the signing key (login key-hash, Play " +
                    "Integrity), so sign-in inside the clone may be refused even " +
                    "though it installs. LinkBin does not bypass those checks; if " +
                    "login is refused, use account switching in the original app."
            )
            else -> {
                val lower = app.pkg.lowercase(Locale.US)
                if (listOf("bank", "banking", "wallet", "paypal", "netflix", "spotify")
                        .any { it in lower }
                ) {
                    notes.add(
                        "Apps like this often check their signature or Play " +
                            "Integrity and may refuse to run or sign in as a clone. " +
                            "LinkBin does not bypass those checks."
                    )
                }
            }
        }
        return notes.joinToString("\n\n").ifBlank { null }
    }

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
     * message for the user. The record is saved as soon as the clone APK
     * set is built, even if the install is then cancelled, so it can be
     * installed later from My Clones.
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
        val job = CloneJob(
            UUID.randomUUID().toString(), app.pkg, app.label, clonePackage, name,
            splitCount = app.splitPaths.size
        )
        jobs.add(0, job)
        scope.launch {
            try {
                val record = withContext(Dispatchers.IO) {
                    buildCloneApks(appCtx, prefs, app, clonePackage, name, iconKey, job)
                }
                synchronized(lock) {
                    save(prefs, load(prefs).filter { it.clonePackage != record.clonePackage } + record)
                }
                job.stage = CloneStage.INSTALLING
                job.fraction = 0.95f
                job.message = if (record.isSplitClone) {
                    "Waiting for install confirmation for the base + " +
                        "${record.splitCount} splits (one install)…"
                } else {
                    "Waiting for install confirmation…"
                }
                val outcome = queueInstallSet(
                    appCtx, installFilesFor(record), record.clonePackage, job
                )
                job.stage = when {
                    outcome.installed -> CloneStage.DONE
                    outcome.queued -> CloneStage.QUEUED
                    else -> CloneStage.FAILED
                }
                job.fraction = 1f
                job.message = outcome.message
                onDone(outcome.ok, outcome.message)
            } catch (e: CloneException) {
                job.stage = CloneStage.FAILED
                job.message = e.message ?: "Cloning failed"
                onDone(false, job.message)
            } catch (e: Throwable) {
                // Includes OutOfMemoryError on very large apps: the job must
                // end with a reason instead of spinning forever.
                job.stage = CloneStage.FAILED
                job.message = "Cloning failed: ${e.message ?: e.javaClass.simpleName}"
                onDone(false, job.message)
            } finally {
                synchronized(lock) { reserved.remove(clonePackage) }
            }
        }
    }

    /** Installs (or reinstalls) a previously built clone set through the install queue. */
    fun installExisting(
        ctx: Context,
        record: CloneRecord,
        onDone: (Boolean, String) -> Unit
    ) {
        val appCtx = ctx.applicationContext
        val missing = record.apkFiles.filter { !it.exists() || it.length() == 0L }
        if (missing.isNotEmpty()) {
            onDone(
                false,
                if (record.isSplitClone) {
                    "Part of this clone's APK set is gone (${missing.joinToString(", ") { it.name }}), " +
                        "so the set cannot be installed completely. Delete this record " +
                        "and clone the app again."
                } else {
                    "The built clone APK is gone. Delete this record and clone the app again."
                }
            )
            return
        }
        if (record.splitNames.isNotEmpty() && record.splitNames.size != record.splitCount) {
            onDone(
                false,
                "This clone record is damaged (its split list does not match its " +
                    "files). Delete it and clone the app again."
            )
            return
        }
        val job = synchronized(lock) {
            if (jobs.any {
                    it.clonePackage == record.clonePackage && !it.finished
                }
            ) {
                null
            } else {
                CloneJob(
                    UUID.randomUUID().toString(), record.sourcePackage,
                    record.sourceLabel, record.clonePackage, record.name,
                    splitCount = record.splitCount
                ).also {
                    it.stage = CloneStage.INSTALLING
                    it.fraction = 0.95f
                    it.message = "Waiting for install confirmation…"
                    jobs.add(0, it)
                }
            }
        }
        if (job == null) {
            onDone(false, "This clone is already being installed. Watch its card above.")
            return
        }
        scope.launch {
            try {
                val outcome = queueInstallSet(
                    appCtx, installFilesFor(record), record.clonePackage, job
                )
                job.stage = when {
                    outcome.installed -> CloneStage.DONE
                    outcome.queued -> CloneStage.QUEUED
                    else -> CloneStage.FAILED
                }
                job.fraction = 1f
                job.message = outcome.message
                onDone(outcome.ok, outcome.message)
            } catch (e: Throwable) {
                job.stage = CloneStage.FAILED
                job.message = "Install failed: ${e.message ?: e.javaClass.simpleName}"
                onDone(false, job.message)
            }
        }
    }

    /**
     * Files + display names for the install queue. A split set is named
     * base.apk + split_*.apk so the queue groups it into one multi-APK
     * PackageInstaller session (atomic: Android installs the whole set or
     * none of it); a single clone keeps its friendly name.
     */
    private fun installFilesFor(record: CloneRecord): List<Pair<File, String>> {
        if (!record.isSplitClone) {
            val safeName = record.name.replace('/', '_').replace('\\', '_')
                .trim().ifBlank { record.clonePackage }
            return listOf(record.apkFile to "$safeName.apk")
        }
        val used = HashSet<String>()
        used.add("base.apk")
        val splits = record.splitApkPaths.mapIndexed { index, path ->
            val file = File(path)
            val display = when {
                file.name == "base.apk" -> displayNameForSplit(
                    record.splitNames.getOrNull(index) ?: "split$index", used
                )
                file.name.startsWith("split") || file.name.startsWith("config.") -> {
                    used.add(file.name)
                    file.name
                }
                else -> displayNameForSplit(
                    record.splitNames.getOrNull(index) ?: "split$index", used
                )
            }
            file to display
        }
        return listOf(record.apkFile to "base.apk") + splits
    }

    private data class InstallOutcome(
        val ok: Boolean,
        val installed: Boolean,
        val queued: Boolean,
        val message: String
    )

    /**
     * Hands a built APK set to the shared install queue and waits for
     * Android's confirmation. The queue writes every part into one
     * PackageInstaller session and commits it once, so a split clone is
     * installed atomically. Success is only reported when Android confirms
     * and the clone package is actually present afterwards; a clone that is
     * merely queued behind another install is reported as queued (never as
     * installed), and the wait follows the queue item so an install started
     * from the install sheet still reports its real result here.
     */
    private suspend fun queueInstallSet(
        ctx: Context,
        files: List<Pair<File, String>>,
        clonePackage: String,
        job: CloneJob? = null
    ): InstallOutcome {
        val setText = if (files.size > 1) {
            "base + ${files.size - 1} splits"
        } else {
            "clone APK"
        }
        fun failed(detail: String) = InstallOutcome(
            ok = false, installed = false, queued = false,
            message = "Install did not finish. $detail The whole clone set " +
                "($setText) is kept under My Clones; nothing was partially installed."
        )
        if (!InstallQueue.canInstall(ctx)) {
            return InstallOutcome(
                ok = false, installed = false, queued = false,
                message = "Clone built ($setText), but LinkBin is not allowed " +
                    "to install apps yet. Allow \"Install unknown apps\" for " +
                    "LinkBin, then install from My Clones."
            )
        }
        val before = InstallQueue.items.map { it.id }.toSet()
        InstallQueue.addFiles(files)
        val item = InstallQueue.items.firstOrNull { it.id !in before }
            ?: return failed("Could not add the clone to the install queue.")
        // All parts must be selected: this set is exactly what the phone
        // uses, so the queue's variant auto-selection must not drop any.
        // (Selection is finalised when the item is parsed; the display
        // names are chosen so auto-selection keeps every part — see
        // CloneNames.displayNameForSplit.)
        val deadline = System.currentTimeMillis() + 12 * 60_000L
        var announcedQueued = false
        while (true) {
            when (item.state) {
                QState.DONE -> {
                    return if (AppScanner.isInstalled(ctx, clonePackage) == null) {
                        failed(
                            "Android reported success but the clone is not on " +
                                "the phone, so it is not counted as installed. " +
                                "Try installing it again from My Clones."
                        )
                    } else {
                        InstallOutcome(
                            ok = true, installed = true, queued = false,
                            message = "Clone installed ($setText). Open it " +
                                "from My Clones or your launcher."
                        )
                    }
                }
                QState.FAILED -> {
                    val problem = item.problem
                    val detail = when {
                        problem != null ->
                            "${problem.title}: ${problem.detail} ${problem.fix}"
                        item.message.isNotBlank() -> item.message
                        else -> "Android did not give a reason."
                    }
                    return failed(detail)
                }
                else -> Unit
            }
            if (item !in InstallQueue.items) {
                return failed(
                    "The clone was removed from the install queue before " +
                        "Android installed it."
                )
            }
            if (System.currentTimeMillis() > deadline) {
                return InstallOutcome(
                    ok = false, installed = false, queued = true,
                    message = "Clone built ($setText) and still queued as one " +
                        "install. Open the install sheet and tap Install; " +
                        "it is not installed yet."
                )
            }
            if (!InstallQueue.running && item.state == QState.WAITING) {
                // Nobody else is installing: run it ourselves. If the sheet
                // starts it first, installOne returns at once and the loop
                // above follows the item to its real result instead of
                // reporting a false failure.
                InstallQueue.installOne(ctx, item)
                continue
            }
            if (InstallQueue.running && item.state == QState.WAITING && !announcedQueued) {
                announcedQueued = true
                job?.message = "Clone built ($setText) and queued behind the " +
                    "current install — it will report here when Android finishes."
            }
            delay(400)
        }
    }

    // ---------- building the clone set ----------

    /** The installed app as Android reports it right now, not as the list last saw it. */
    private class FreshApp(
        val label: String,
        val versionName: String,
        val versionCode: Long,
        val minSdk: Int,
        val system: Boolean,
        val enabled: Boolean,
        val base: File,
        val splits: List<File>,
        /** ApplicationInfo.splitNames aligned with [splits]; null before API 26. */
        val pmSplitNames: List<String>?
    ) {
        val size: Long get() = (listOf(base) + splits).sumOf {
            try { it.length() } catch (_: Exception) { 0L }
        }

        fun toAppInfo(pkg: String): AppInfo = AppInfo(
            pkg = pkg,
            label = label,
            versionName = versionName,
            versionCode = versionCode,
            system = system,
            apkPath = base.path,
            splitPaths = splits.map { it.path },
            size = size,
            firstInstall = 0L,
            lastUpdate = 0L,
            minSdk = minSdk,
            targetSdk = 0,
            enabled = enabled
        )
    }

    private fun freshInstalled(ctx: Context, pkg: String): FreshApp {
        val pm = ctx.packageManager
        val pi = try {
            @Suppress("DEPRECATION")
            if (Build.VERSION.SDK_INT >= 33) {
                pm.getPackageInfo(pkg, android.content.pm.PackageManager.PackageInfoFlags.of(0L))
            } else {
                pm.getPackageInfo(pkg, 0)
            }
        } catch (_: Exception) {
            throw CloneException(
                "This app is no longer installed, so there is nothing to clone. " +
                    "Refresh the list and pick an installed app."
            )
        }
        val ai: ApplicationInfo = pi.applicationInfo
            ?: throw CloneException("Android could not describe this app, so it was not cloned.")
        val sourceDir = ai.sourceDir
            ?: throw CloneException("Android did not report this app's APK location, so it was not cloned.")
        @Suppress("DEPRECATION")
        val versionCode = if (Build.VERSION.SDK_INT >= 28) {
            pi.longVersionCode
        } else {
            pi.versionCode.toLong()
        }
        return FreshApp(
            label = try { ai.loadLabel(pm).toString() } catch (_: Exception) { pkg },
            versionName = pi.versionName ?: "",
            versionCode = versionCode,
            minSdk = if (Build.VERSION.SDK_INT >= 24) ai.minSdkVersion else 0,
            system = (ai.flags and ApplicationInfo.FLAG_SYSTEM) != 0,
            enabled = ai.enabled,
            base = File(sourceDir),
            splits = ai.splitSourceDirs?.map { File(it) } ?: emptyList(),
            pmSplitNames = if (Build.VERSION.SDK_INT >= 26) {
                ai.splitNames?.toList()
            } else {
                null
            }
        )
    }

    /** One APK of the set being cloned: base (splitName null) or one split. */
    private class PartPlan(
        val source: File,
        val splitName: String?,
        val displayName: String,
        val info: AxmlPatch.Info,
        /** Original part's versionCode when Android could read it. */
        val versionCode: Long?
    ) {
        val label: String get() = splitName?.let { "split $it" } ?: "base APK"
    }

    private fun displayNameForSplit(splitName: String, used: MutableSet<String>): String =
        CloneNames.displayNameForSplit(splitName, used)

    /** Where a name the app itself defines (authority/permission) moves in the clone. */
    private fun renamedDefined(value: String, oldPackage: String, newPackage: String): String =
        CloneNames.renamedDefined(value, oldPackage, newPackage)

    private fun readManifestBytes(file: File, partLabel: String): ByteArray {
        val zip = try {
            ZipFile(file)
        } catch (e: Exception) {
            throw CloneException(
                "The $partLabel (${file.name}) could not be read as an APK " +
                    "(${e.message ?: "read error"}). The app may be updating; try again."
            )
        }
        zip.use {
            val entry = it.getEntry("AndroidManifest.xml")
                ?: throw CloneException("The $partLabel has no AndroidManifest.xml to patch.")
            if (entry.size > 64L * 1024 * 1024) {
                throw CloneException("The $partLabel has an implausibly large manifest, so it was not cloned.")
            }
            return it.getInputStream(entry).use { input -> input.readBytes() }
        }
    }

    /**
     * Copy + patch + sign + verify every part of the set. Runs on IO.
     * Throws [CloneException] with a clear reason and removes any partial
     * output, so a half-built set can never be installed later by mistake.
     */
    private fun buildCloneApks(
        ctx: Context,
        prefs: Prefs,
        app: AppInfo,
        clonePackage: String,
        name: String,
        iconKey: String,
        job: CloneJob
    ): CloneRecord {
        job.stage = CloneStage.PATCHING
        job.message = "Checking the installed app and its splits…"
        job.fraction = 0.02f

        // Re-read the installed set: the list may be stale (app updated,
        // splits added/removed) and cloning a stale set would not install.
        val fresh = freshInstalled(ctx, app.pkg)
        blockedReason(ctx, fresh.toAppInfo(app.pkg))?.let { throw CloneException(it) }
        if (clonePackage.length > 255) {
            throw CloneException("The clone package name would be too long to install safely.")
        }

        val splitFiles = fresh.splits.distinctBy { it.absolutePath }
        if (splitFiles.size != fresh.splits.size) {
            throw CloneException(
                "Android reported the same split twice for this app, so the set " +
                    "was not cloned. Refresh and try again."
            )
        }
        val sourceFiles = listOf(fresh.base) + splitFiles
        for (file in sourceFiles) {
            if (!file.exists() || file.length() == 0L) {
                throw CloneException(
                    "Part of this app (${file.name}) could not be read. The app " +
                        "may be updating or stored on unavailable storage; try again."
                )
            }
        }
        val totalSource = sourceFiles.sumOf { it.length() }
        if (totalSource > MAX_TOTAL_BYTES) {
            throw CloneException("This app is too large to clone on the phone (over 1.9 GB).")
        }
        // Peak use is roughly the unsigned copy plus the signed copy of the
        // whole set, then Android copies it again while installing.
        val usable = try { ctx.filesDir.usableSpace } catch (_: Exception) { 0L }
        val needed = totalSource * 2 + 64L * 1024 * 1024
        if (usable in 1 until needed) {
            throw CloneException(
                "Not enough free space to clone this app: it needs about " +
                    "${needed / (1024 * 1024)} MB free while building (base + " +
                    "splits, copied and signed) and only " +
                    "${usable / (1024 * 1024)} MB is free. Free up space, then clone again."
            )
        }

        // Inspect every manifest before writing anything: package, split
        // names, and every authority/permission the set defines, so renames
        // are consistent across splits (a provider defined in the base may
        // be referenced from a feature split and the other way round).
        fun inspectPart(file: File, partLabel: String): AxmlPatch.Info = try {
            AxmlPatch.inspect(readManifestBytes(file, partLabel))
        } catch (e: AxmlPatch.PatchException) {
            throw CloneException("The $partLabel could not be read: ${e.message}")
        }
        val baseInfo = inspectPart(fresh.base, "base APK")
        if (baseInfo.packageName != app.pkg) {
            throw CloneException(
                "The base APK belongs to ${baseInfo.packageName ?: "an unknown package"}, " +
                    "not ${app.pkg}. The app may have changed; refresh and try again."
            )
        }
        if (baseInfo.splitName != null) {
            throw CloneException(
                "The base APK declares itself as split \"${baseInfo.splitName}\", " +
                    "so this set cannot be cloned safely."
            )
        }
        val usedNames = HashSet<String>()
        usedNames.add("base.apk")
        val splitPlans = ArrayList<PartPlan>()
        val seenSplitNames = HashSet<String>()
        for (file in splitFiles) {
            val info = inspectPart(file, "split ${file.name}")
            if (info.packageName != app.pkg) {
                throw CloneException(
                    "Split ${file.name} belongs to ${info.packageName ?: "an unknown package"}, " +
                        "not ${app.pkg}, so the set does not belong together. " +
                        "The app may be updating; try again."
                )
            }
            val splitName = info.splitName ?: throw CloneException(
                "Split ${file.name} does not declare a split name in its manifest, " +
                    "so Android would treat it as a second base APK. It was not cloned."
            )
            if (!seenSplitNames.add(splitName)) {
                throw CloneException(
                    "Two installed splits both declare the name \"$splitName\", so " +
                        "the set cannot be installed as a clone. Nothing was copied."
                )
            }
            splitPlans.add(
                PartPlan(
                    file, splitName, displayNameForSplit(splitName, usedNames), info,
                    AppScanner.archiveInfo(ctx, file)?.versionCode
                )
            )
        }
        // Cross-check against Android's own split list when it lines up.
        val pmNames = fresh.pmSplitNames
        if (pmNames != null && pmNames.size == splitFiles.size &&
            pmNames.toSet() != seenSplitNames
        ) {
            throw CloneException(
                "Android's split list for this app does not match the splits on " +
                    "disk. The app is probably updating; wait for it to finish, " +
                    "then clone again."
            )
        }
        // Config splits first, then feature splits, each by name: a stable
        // order for progress, the registry and the install sheet.
        splitPlans.sortWith(
            compareBy(
                { if (it.splitName!!.startsWith("config.")) 0 else 1 },
                { it.splitName }
            )
        )
        val parts = listOf(
            PartPlan(fresh.base, null, "base.apk", baseInfo, fresh.versionCode)
        ) + splitPlans
        val isSplitSet = splitPlans.isNotEmpty()
        job.message = if (isSplitSet) {
            "Cloning base + ${splitPlans.size} splits as one set…"
        } else {
            "Cloning the app…"
        }

        // Every authority/permission the set defines moves, even when its
        // name is not under the old package; two definitions landing on the
        // same clone name would break the install, so refuse up front.
        val renames = LinkedHashMap<String, String>()
        for (part in parts) {
            for (defined in part.info.authorities + part.info.definedPermissions) {
                renames.putIfAbsent(defined, renamedDefined(defined, app.pkg, clonePackage))
            }
        }
        val renameTargets = renames.values.toList()
        if (renameTargets.distinct().size != renameTargets.size) {
            throw CloneException(
                "Two provider authorities or permissions in this app would end " +
                    "up with the same name in the clone, so it cannot be cloned safely."
            )
        }

        val apksDir = File(ctx.filesDir, "clone/apks").apply { mkdirs() }
        val signedDir = if (isSplitSet) File(apksDir, clonePackage) else apksDir
        val signedFiles: List<File> = if (isSplitSet) {
            // Clear any stale output for this clone package first.
            try { signedDir.deleteRecursively() } catch (_: Exception) { }
            signedDir.mkdirs()
            parts.map { File(signedDir, it.displayName) }
        } else {
            listOf(File(apksDir, "$clonePackage.apk"))
        }
        val unsignedFiles = parts.indices.map { index ->
            File(ctx.cacheDir, "clone-unsigned-$clonePackage-$index.apk")
        }

        try {
            val (privateKey, certificate) = loadOrCreateKey(ctx, prefs)
            var labelApplied = false
            var weightBefore = 0.0
            for ((index, part) in parts.withIndex()) {
                val partWeight = part.source.length().toDouble() / totalSource.toDouble()
                val partText = "Part ${index + 1} of ${parts.size} · ${part.label}"

                job.stage = CloneStage.PATCHING
                job.message = "$partText — rewriting package name to $clonePackage…"
                job.fraction = (0.05 + 0.60 * weightBefore).toFloat()
                val patched = try {
                    AxmlPatch.patch(
                        manifest = readManifestBytes(part.source, part.label),
                        oldPackage = app.pkg,
                        newPackage = clonePackage,
                        // Only the base carries the clone's launcher name.
                        newLabel = if (part.splitName == null) name else null,
                        extraValueRenames = renames,
                        expectedSplitName = part.splitName ?: ""
                    )
                } catch (e: AxmlPatch.PatchException) {
                    throw CloneException("The ${part.label} could not be patched: ${e.message}")
                }
                if (part.splitName == null) labelApplied = patched.labelApplied

                job.stage = CloneStage.COPYING
                rewriteApk(
                    source = part.source,
                    unsigned = unsignedFiles[index],
                    patchedManifest = patched.bytes,
                    partText = partText,
                    job = job,
                    progressStart = 0.05 + 0.60 * weightBefore,
                    progressSpan = 0.60 * partWeight
                )

                job.stage = CloneStage.SIGNING
                job.message = "$partText — signing with LinkBin's clone key…"
                job.fraction = (0.65 + 0.25 * weightBefore).toFloat()
                val signed = signedFiles[index]
                if (signed.exists()) signed.delete()
                try {
                    ApkSigner.Builder(
                        listOf(
                            ApkSigner.SignerConfig.Builder(
                                KEY_ALIAS, privateKey, listOf(certificate)
                            ).build()
                        )
                    )
                        .setInputApk(unsignedFiles[index])
                        .setOutputApk(signed)
                        // Sign EVERY part v1+v2+v3 with the same key. minSdk is
                        // pinned low on purpose: apksig skips v1 (JAR) signing
                        // when minSdk >= 24, but config-split manifests often
                        // declare no uses-sdk, so verification/install then
                        // expects a v1 signature and the split "did not
                        // verify" (empty error list). v1+v2+v3 at minSdk 21
                        // verifies on every part, base and splits alike.
                        .setV1SigningEnabled(true)
                        .setV2SigningEnabled(true)
                        .setV3SigningEnabled(true)
                        .setV4SigningEnabled(false)
                        .setMinSdkVersion(21)
                        .build()
                        .sign()
                } catch (e: Exception) {
                    throw CloneException(
                        "Signing the ${part.label} failed: " +
                            (e.message ?: e.javaClass.simpleName)
                    )
                } finally {
                    try { unsignedFiles[index].delete() } catch (_: Exception) { }
                }

                // Sanity check every part: the signature must verify, and
                // the manifest must read back as the clone package with its
                // split name intact. One bad part discards the whole set.
                // getPackageArchiveInfo is only a cross-check when it can
                // read the part at all — it returns null for some split
                // APKs (e.g. when the label resource lives in the base),
                // which used to discard perfectly good clone sets.
                job.message = "$partText — verifying…"
                job.fraction = (0.90 + 0.05 * (index + 1).toDouble() / parts.size).toFloat()
                val verifyResult = try {
                    ApkVerifier.Builder(signed).setMinCheckedPlatformVersion(21).build().verify()
                } catch (e: Exception) {
                    throw CloneException(
                        "The built ${part.label} could not be verified " +
                            "(${e.message ?: e.javaClass.simpleName}), so the " +
                            "whole clone set was discarded."
                    )
                }
                if (!verifyResult.isVerified) {
                    val issue = (verifyResult.errors + verifyResult.warnings)
                        .firstOrNull()?.toString() ?: "signature did not verify"
                    throw CloneException(
                        "The built ${part.label} did not verify: $issue. " +
                            "The whole clone set was discarded."
                    )
                }
                val signedInfo = try {
                    AxmlPatch.inspect(readManifestBytes(signed, part.label))
                } catch (e: Exception) {
                    throw CloneException(
                        "The built ${part.label} did not verify, so the clone was discarded."
                    )
                }
                val check = AppScanner.archiveInfo(ctx, signed)
                if ((check != null && check.pkg != clonePackage) ||
                    (check != null && part.versionCode != null &&
                        check.versionCode != part.versionCode) ||
                    signedInfo.packageName != clonePackage ||
                    signedInfo.splitName != part.splitName
                ) {
                    throw CloneException(
                        "The built ${part.label} did not verify as $clonePackage" +
                            (part.splitName?.let { " split \"$it\"" } ?: "") +
                            ", so the whole clone set was discarded."
                    )
                }
                weightBefore += partWeight
            }

            return CloneRecord(
                id = UUID.randomUUID().toString(),
                sourcePackage = app.pkg,
                sourceLabel = fresh.label,
                clonePackage = clonePackage,
                name = name,
                iconKey = iconKey,
                createdAt = System.currentTimeMillis(),
                apkPath = signedFiles.first().absolutePath,
                versionName = fresh.versionName,
                labelApplied = labelApplied,
                splitApkPaths = signedFiles.drop(1).map { it.absolutePath },
                splitNames = splitPlans.map { it.splitName!! }
            )
        } catch (e: Throwable) {
            // Never leave a partial set behind to be installed by mistake.
            signedFiles.forEach { try { it.delete() } catch (_: Exception) { } }
            if (isSplitSet) try { signedDir.delete() } catch (_: Exception) { }
            throw e
        } finally {
            unsignedFiles.forEach { try { it.delete() } catch (_: Exception) { } }
        }
    }

    /**
     * Rewrites one APK with its patched manifest, dropping the original
     * signature entries and Play stamp certificate. Stored entries keep
     * their alignment (see [alignmentFor]); everything else is deflated.
     */
    private fun rewriteApk(
        source: File,
        unsigned: File,
        patchedManifest: ByteArray,
        partText: String,
        job: CloneJob,
        progressStart: Double,
        progressSpan: Double
    ) {
        try {
            rewriteApkInner(source, unsigned, patchedManifest, partText, job, progressStart, progressSpan)
        } catch (e: CloneException) {
            throw e
        } catch (e: Throwable) {
            throw CloneException(
                "Copying the $partText failed: ${e.message ?: e.javaClass.simpleName}. " +
                    "The app may be updating or a file inside it uses a " +
                    "compression LinkBin cannot rewrite; nothing was installed."
            )
        }
    }

    private fun rewriteApkInner(
        source: File,
        unsigned: File,
        patchedManifest: ByteArray,
        partText: String,
        job: CloneJob,
        progressStart: Double,
        progressSpan: Double
    ) {
        ZipFile(source).use { zip ->
            val seen = HashSet<String>()
            val kept = zip.entries().toList().filter { entry ->
                !entry.isDirectory && !isSignatureEntry(entry.name) && seen.add(entry.name)
            }
            if (kept.none { it.name == "AndroidManifest.xml" }) {
                throw CloneException("This APK has no AndroidManifest.xml to patch.")
            }
            val totalBytes = kept.sumOf { maxOf(0L, it.size) }.coerceAtLeast(1L)
            var copied = 0L
            ZipWriter(unsigned).use { writer ->
                for (entry in kept) {
                    job.message = "$partText — copying ${entry.name.substringAfterLast('/')}"
                    job.fraction = (progressStart +
                        progressSpan * (copied.toDouble() / totalBytes.toDouble())).toFloat()
                    when {
                        entry.name == "AndroidManifest.xml" ->
                            writer.writeDeflated(
                                entry.name, ByteArrayInputStream(patchedManifest), entry.time
                            )
                        entry.method == ZipEntry.STORED ->
                            zip.getInputStream(entry).use { input ->
                                writer.writeStored(
                                    entry.name, input, entry.time, alignmentFor(entry.name)
                                )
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
    }

    private fun isSignatureEntry(name: String): Boolean {
        val upper = name.uppercase(Locale.US)
        if (upper == "META-INF/MANIFEST.MF" || upper == "META-INF/INDEX.LIST") return true
        if (name == "stamp-cert-sha256") return true
        if (!upper.startsWith("META-INF/")) return false
        // Only direct children of META-INF are signature files; nested
        // entries (META-INF/services/..., META-INF/versions/...) are app
        // content and must be kept.
        val leaf = upper.removePrefix("META-INF/")
        if (leaf.contains('/')) return false
        return leaf.endsWith(".SF") || leaf.endsWith(".RSA") ||
            leaf.endsWith(".DSA") || leaf.endsWith(".EC")
    }

    /**
     * Stored entries Android memory-maps: native libraries page-aligned
     * (16 KB alignment also satisfies 4 KB-page phones, for
     * extractNativeLibs=false splits on 16 KB-page devices), resources
     * 4-byte aligned.
     */
    private fun alignmentFor(name: String): Int = when {
        name.endsWith(".so", ignoreCase = true) -> 16384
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
