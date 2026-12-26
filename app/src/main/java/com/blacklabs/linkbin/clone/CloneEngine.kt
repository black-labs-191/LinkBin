package com.blacklabs.linkbin.clone

import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.blacklabs.linkbin.apps.AppInfo
import com.blacklabs.linkbin.apps.AppScanner
import com.blacklabs.linkbin.apps.InstallQueue
import com.blacklabs.linkbin.apps.SplitKind
import com.blacklabs.linkbin.apps.classifySplit
import com.blacklabs.linkbin.apps.splitKindLabel
import com.blacklabs.linkbin.data.Prefs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.File
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.PrivateKey
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.Locale
import java.util.UUID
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
    /**
     * Manifest split names of the source app (config.arm64_v8a, feature
     * names, ...). For a multi-split clone they match [splitApkPaths]; for
     * a merged clone they record which splits were merged into the one APK.
     */
    val splitNames: List<String> = emptyList(),
    /**
     * True when base + splits were merged into the single APK at [apkPath]
     * (the primary split-clone path; see SplitMerger). [splitApkPaths] is
     * empty then, because there is only one file to install.
     */
    val merged: Boolean = false,
    /** Merge/fallback report shown in My Clones (limits included). */
    val mergeNote: String = ""
) {
    val apkFile: File get() = File(apkPath)
    /** Base first, then every split: the exact set that installs together. */
    val apkFiles: List<File> get() = listOf(apkFile) + splitApkPaths.map { File(it) }
    val splitCount: Int get() = splitApkPaths.size
    /** Splits the source app had, whether merged into one APK or kept as a set. */
    val sourceSplitCount: Int get() = splitNames.size
    /** True for a clone kept as a base + splits set (the fallback path). */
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
    /** Full exact result for the Details expander; [message] stays short. */
    var details by mutableStateOf("")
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
 * for WhatsApp, Facebook, Messenger and most large apps): the splits
 * Android actually installed for this phone are read from
 * ApplicationInfo.splitSourceDirs and MERGED into one APK as the primary
 * path (see SplitMerger: dex renumbering, lib/assets/res union, base
 * resources.arsc kept, split attributes stripped from the base manifest),
 * renamed to the clone package and signed v1+v2+v3 with the clone key.
 * Installing a re-signed split set still failed on device for some apps
 * (WhatsApp base + 4 splits) even with every part signed the same way, so
 * a single merged APK — which Android treats as one ordinary package — is
 * tried first. If merging fails, or Android rejects the merged APK for a
 * reason a split set could survive, the fallback is the whole set: every
 * part's manifest renamed (split names, splitTypes/requiredSplitTypes and
 * isSplitRequired preserved), every part re-signed with the same key, and
 * the set installed atomically in one PackageInstaller session.
 *
 * Clone installs run their own PackageInstaller session (CloneInstaller)
 * so Android's exact status code and status message are surfaced in the
 * job message instead of a paraphrase.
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
                        splitNames = o.optJSONArray("splitNames").toStringList(),
                        merged = o.optBoolean("merged", false),
                        mergeNote = o.optString("mergeNote")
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
                    .put("merged", r.merged)
                    .put("mergeNote", r.mergeNote)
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
                    " are merged into one APK (code, native libraries and assets " +
                    "combined), renamed and signed, then installed as a single " +
                    "app. If Android rejects the merged APK, LinkBin retries " +
                    "with the base + splits set instead, and shows Android's " +
                    "exact result either way. Nothing is downloaded and the " +
                    "original is not touched. Honest limit: only the base " +
                    "resource table can be kept when merging, so an app whose " +
                    "splits carry their own layouts/strings may miss resources " +
                    "in the merged clone. On-demand feature modules that were " +
                    "never downloaded are not included, and the clone cannot " +
                    "fetch them from the Play Store."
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
     * message for the user. The record is saved as soon as the clone is
     * built, even if the install is then cancelled, so it can be installed
     * later from My Clones.
     *
     * Split apps: merged single APK first; if merging fails, or Android
     * rejects the merged APK for a reason a split set could survive (not
     * user cancellation, policy block or storage), the base + splits set
     * is built and installed instead. Both Android results are reported
     * verbatim when that happens.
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
                val prepared = withContext(Dispatchers.IO) {
                    prepareClone(appCtx, app, clonePackage, job)
                }
                var record: CloneRecord
                if (prepared.splitPlans.isNotEmpty()) {
                    record = try {
                        withContext(Dispatchers.IO) {
                            buildMergedClone(
                                appCtx, prefs, app, prepared, clonePackage,
                                name, iconKey, job
                            )
                        }
                    } catch (e: CloneException) {
                        // Merging itself failed: fall back to the split set.
                        job.message = "Merging the splits into one APK failed " +
                            "(${e.message}). Building the base + " +
                            "${prepared.splitPlans.size} splits set instead…"
                        withContext(Dispatchers.IO) {
                            buildPartSetClone(
                                appCtx, prefs, app, prepared, clonePackage,
                                name, iconKey, job,
                                mergeNote = "Merging into one APK failed " +
                                    "(${e.message}); built as a base + splits set instead."
                            )
                        }
                    }
                } else {
                    record = withContext(Dispatchers.IO) {
                        buildPartSetClone(
                            appCtx, prefs, app, prepared, clonePackage,
                            name, iconKey, job
                        )
                    }
                }
                fun saveRecord(rec: CloneRecord) = synchronized(lock) {
                    save(prefs, load(prefs).filter { it.clonePackage != rec.clonePackage } + rec)
                }
                saveRecord(record)
                job.stage = CloneStage.INSTALLING
                job.fraction = 0.95f
                job.message = waitingMessage(record)
                var outcome = installCloneRecord(appCtx, record, job)
                if (!outcome.installed && record.merged &&
                    // Only when Android/session actually answered: a local
                    // refusal (install permission) would fail the same way.
                    (outcome.status != null || outcome.rawMessage != null) &&
                    InstallResultText.splitSetFallbackWorthTrying(outcome.status)
                ) {
                    // Android rejected the merged APK: try the split set.
                    // Both exact Android results end up in the final message.
                    val mergedOutcome = outcome
                    job.stage = CloneStage.PATCHING
                    job.fraction = 0.5f
                    job.message = mergedOutcome.message +
                        "\n\nTrying the base + ${record.sourceSplitCount} splits " +
                        "set instead…"
                    outcome = try {
                        val splitRecord = withContext(Dispatchers.IO) {
                            buildPartSetClone(
                                appCtx, prefs, app, prepared, clonePackage,
                                name, iconKey, job,
                                mergeNote = "The merged APK was rejected by Android " +
                                    "(${InstallResultText.exact(mergedOutcome.status, mergedOutcome.rawMessage)}); " +
                                    "built as a base + splits set instead."
                            )
                        }
                        try { record.apkFile.delete() } catch (_: Exception) { }
                        record = splitRecord
                        saveRecord(record)
                        job.stage = CloneStage.INSTALLING
                        job.fraction = 0.95f
                        job.message = waitingMessage(record)
                        val splitOutcome = installCloneRecord(appCtx, record, job)
                        splitOutcome.copy(
                            message = "Merged APK first: ${mergedOutcome.message}" +
                                "\n\nBase + splits set: ${splitOutcome.message}"
                        )
                    } catch (e: CloneException) {
                        mergedOutcome.copy(
                            message = mergedOutcome.message +
                                "\n\nThe base + splits fallback could not be " +
                                "built: ${e.message}"
                        )
                    }
                }
                job.stage = if (outcome.installed) CloneStage.DONE else CloneStage.FAILED
                job.fraction = 1f
                job.details = outcome.message
                job.message = if (outcome.installed) {
                    "Clone installed. Open it to sign in with the second " +
                        "account. Note: apps that check their signature " +
                        "(WhatsApp included) may still refuse to open or " +
                        "log in as a re-signed clone — that is the app's " +
                        "own protection, not an install failure."
                } else {
                    "Clone could not be installed. Your original app was " +
                        "not changed. Tap Details for Android's exact result."
                }
                onDone(outcome.ok, job.message)
            } catch (e: CloneException) {
                job.stage = CloneStage.FAILED
                job.details = e.message ?: "Cloning failed"
                job.message = "Cloning failed. Your original app was not " +
                    "changed. Tap Details for the exact reason."
                onDone(false, job.message)
            } catch (e: Throwable) {
                // Includes OutOfMemoryError on very large apps: the job must
                // end with a reason instead of spinning forever.
                job.stage = CloneStage.FAILED
                job.details = "Cloning failed: ${e.message ?: e.javaClass.simpleName}"
                job.message = "Cloning failed. Your original app was not " +
                    "changed. Tap Details for the exact reason."
                onDone(false, job.message)
            } finally {
                synchronized(lock) { reserved.remove(clonePackage) }
            }
        }
    }

    /** Installs (or reinstalls) a previously built clone (merged APK or split set). */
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
        if (!record.merged && record.splitNames.isNotEmpty() &&
            record.splitNames.size != record.splitCount
        ) {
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
                    splitCount = record.sourceSplitCount
                ).also {
                    it.stage = CloneStage.INSTALLING
                    it.fraction = 0.95f
                    it.message = waitingMessage(record)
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
                val outcome = installCloneRecord(appCtx, record, job)
                job.stage = if (outcome.installed) CloneStage.DONE else CloneStage.FAILED
                job.fraction = 1f
                job.details = outcome.message
                job.message = if (outcome.installed) {
                    "Clone installed. Open it to sign in with the second " +
                        "account. Note: apps that check their signature " +
                        "(WhatsApp included) may still refuse to open or " +
                        "log in as a re-signed clone — that is the app's " +
                        "own protection, not an install failure."
                } else {
                    "Clone could not be installed. Your original app was " +
                        "not changed. Tap Details for Android's exact result."
                }
                onDone(outcome.ok, job.message)
            } catch (e: Throwable) {
                job.stage = CloneStage.FAILED
                job.message = "Install failed: ${e.message ?: e.javaClass.simpleName}"
                onDone(false, job.message)
            }
        }
    }

    /** "Waiting for install confirmation…" text for what is being installed. */
    private fun waitingMessage(record: CloneRecord): String = when {
        record.merged ->
            "Waiting for install confirmation for the merged APK " +
                "(base + ${record.sourceSplitCount} splits in one file)…"
        record.isSplitClone ->
            "Waiting for install confirmation for the base + " +
                "${record.splitCount} splits (one install)…"
        else -> "Waiting for install confirmation…"
    }

    /**
     * Files + display names for the install session. A split set is named
     * base.apk + split_*.apk (atomic: Android installs the whole set or
     * none of it); a merged or single clone keeps its friendly name.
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
        val message: String,
        /** Exact PackageInstaller status, when Android answered. */
        val status: Int? = null,
        /** Verbatim EXTRA_STATUS_MESSAGE, when Android sent one. */
        val rawMessage: String? = null
    )

    /**
     * Installs a built clone in CloneInstaller's own PackageInstaller
     * session (all parts in one session, so a split set is atomic) and
     * reports Android's exact status code and status message. Success is
     * only reported when Android confirms AND the clone package is
     * actually present afterwards.
     */
    private suspend fun installCloneRecord(
        ctx: Context,
        record: CloneRecord,
        job: CloneJob? = null
    ): InstallOutcome {
        val setText = when {
            record.merged ->
                "one merged APK (base + ${record.sourceSplitCount} splits merged)"
            record.isSplitClone -> "base + ${record.splitCount} splits"
            else -> "clone APK"
        }
        if (!InstallQueue.canInstall(ctx)) {
            return InstallOutcome(
                ok = false, installed = false,
                message = "Clone built ($setText), but LinkBin is not allowed " +
                    "to install apps yet. Allow \"Install unknown apps\" for " +
                    "LinkBin, then install from My Clones."
            )
        }
        val result = CloneInstaller.install(
            ctx,
            installFilesFor(record).map { (file, display) -> display to file },
            record.clonePackage
        ) {
            job?.message = "Tap Install in the Android window to install " +
                "the clone ($setText)…"
        }
        val exact = result.exactText()
        return when {
            result.succeeded && AppScanner.isInstalled(ctx, record.clonePackage) != null ->
                InstallOutcome(
                    ok = true, installed = true,
                    message = "Clone installed ($setText). $exact. " +
                        "Open it from My Clones or your launcher." +
                        if (record.mergeNote.isNotBlank()) {
                            "\n\n${record.mergeNote}"
                        } else {
                            ""
                        },
                    status = result.status, rawMessage = result.rawMessage
                )
            result.succeeded -> InstallOutcome(
                ok = false, installed = false,
                message = "Android reported success ($exact) but the clone is " +
                    "not on the phone, so it is not counted as installed. " +
                    "Try installing it again from My Clones.",
                status = result.status, rawMessage = result.rawMessage
            )
            else -> {
                val hint = InstallResultText.hint(result.status, result.rawMessage)
                InstallOutcome(
                    ok = false, installed = false,
                    message = "Install did not finish. $exact." +
                        (hint?.let { " $it" } ?: "") +
                        " The clone ($setText) is kept under My Clones; " +
                        "nothing was partially installed.",
                    status = result.status, rawMessage = result.rawMessage
                )
            }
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

    /** Everything both build paths need, validated before anything is written. */
    private class PreparedClone(
        val fresh: FreshApp,
        val splitPlans: List<PartPlan>,
        /** Base first, then splits in stable order. */
        val parts: List<PartPlan>,
        /** Authority/permission renames, consistent across the whole set. */
        val renames: Map<String, String>,
        val totalSource: Long
    )

    /**
     * Re-reads the installed app, validates the whole split set and works
     * out the renames. Runs on IO; writes nothing.
     */
    private fun prepareClone(
        ctx: Context,
        app: AppInfo,
        clonePackage: String,
        job: CloneJob
    ): PreparedClone {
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
        job.message = if (splitPlans.isNotEmpty()) {
            "Merging base + ${splitPlans.size} splits into one APK…"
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
        return PreparedClone(fresh, splitPlans, parts, renames, totalSource)
    }

    /**
     * Primary split path: merge base + splits into ONE APK (SplitMerger),
     * with the base manifest renamed and its split attributes stripped,
     * then sign v1+v2+v3 and verify. Throws [CloneException] and removes
     * partial output on failure so startClone can fall back to the set.
     */
    private fun buildMergedClone(
        ctx: Context,
        prefs: Prefs,
        app: AppInfo,
        prepared: PreparedClone,
        clonePackage: String,
        name: String,
        iconKey: String,
        job: CloneJob
    ): CloneRecord {
        val fresh = prepared.fresh
        val splitCount = prepared.splitPlans.size
        val apksDir = File(ctx.filesDir, "clone/apks").apply { mkdirs() }
        val signed = File(apksDir, "$clonePackage.apk")
        val unsigned = File(ctx.cacheDir, "clone-unsigned-$clonePackage-merged.apk")
        try {
            job.stage = CloneStage.PATCHING
            job.message = "Merging base + $splitCount splits — rewriting " +
                "package name to $clonePackage and removing split markers…"
            job.fraction = 0.05f
            val patched = try {
                AxmlPatch.patch(
                    manifest = readManifestBytes(fresh.base, "base APK"),
                    oldPackage = app.pkg,
                    newPackage = clonePackage,
                    newLabel = name,
                    extraValueRenames = prepared.renames,
                    expectedSplitName = "",
                    stripSplits = true
                )
            } catch (e: AxmlPatch.PatchException) {
                throw CloneException("The base APK could not be patched: ${e.message}")
            }
            job.stage = CloneStage.COPYING
            val report = try {
                SplitMerger.merge(
                    base = fresh.base,
                    splits = prepared.splitPlans.map { it.source },
                    patchedManifest = patched.bytes,
                    out = unsigned
                ) { entryName, fraction ->
                    job.message = "Merging base + $splitCount splits into one " +
                        "APK — ${entryName.substringAfterLast('/')}"
                    job.fraction = (0.05 + 0.60 * fraction).toFloat()
                }
            } catch (e: SplitMerger.MergeException) {
                throw CloneException(e.message ?: "Merging the splits failed")
            }
            val (privateKey, certificate) = loadOrCreateKey(ctx, prefs)
            job.stage = CloneStage.SIGNING
            job.message = "Merged APK — signing (v1+v2+v3) and verifying…"
            job.fraction = 0.7f
            signAndVerify(
                ctx, unsigned, signed, privateKey, certificate,
                partLabel = "merged APK", clonePackage = clonePackage,
                expectedSplitName = null, expectedVersionCode = fresh.versionCode
            )
            job.fraction = 0.92f
            return CloneRecord(
                id = UUID.randomUUID().toString(),
                sourcePackage = app.pkg,
                sourceLabel = fresh.label,
                clonePackage = clonePackage,
                name = name,
                iconKey = iconKey,
                createdAt = System.currentTimeMillis(),
                apkPath = signed.absolutePath,
                versionName = fresh.versionName,
                labelApplied = patched.labelApplied,
                splitApkPaths = emptyList(),
                splitNames = prepared.splitPlans.map { it.splitName!! },
                merged = true,
                mergeNote = report.summary(splitCount) +
                    " Apps that check their own signature may still refuse " +
                    "to sign in as a clone."
            )
        } catch (e: Throwable) {
            // Never leave a partial merged APK behind to install by mistake.
            try { signed.delete() } catch (_: Exception) { }
            throw e
        } finally {
            try { unsigned.delete() } catch (_: Exception) { }
        }
    }

    /**
     * Signs [unsigned] into [signed] v1+v2+v3 with the clone key and
     * verifies it: apksig must verify, and the manifest must read back as
     * [clonePackage] with [expectedSplitName] (null = no split, i.e. a
     * base or merged APK). getPackageArchiveInfo is only a cross-check
     * when it can read the part at all — it returns null for some split
     * APKs (e.g. when the label resource lives in the base), which used to
     * discard perfectly good clone sets.
     */
    private fun signAndVerify(
        ctx: Context,
        unsigned: File,
        signed: File,
        privateKey: PrivateKey,
        certificate: X509Certificate,
        partLabel: String,
        clonePackage: String,
        expectedSplitName: String?,
        expectedVersionCode: Long?
    ) {
        try {
            CloneSigning.sign(unsigned, signed, KEY_ALIAS, privateKey, certificate)
        } catch (e: Exception) {
            throw CloneException(
                "Signing the $partLabel failed: ${e.message ?: e.javaClass.simpleName}"
            )
        }
        val verification = try {
            CloneSigning.verify(signed)
        } catch (e: Exception) {
            throw CloneException(
                "The built $partLabel could not be verified " +
                    "(${e.message ?: e.javaClass.simpleName}), so it was discarded."
            )
        }
        if (!verification.verified) {
            throw CloneException(
                "The built $partLabel did not verify: " +
                    (verification.firstIssue ?: "signature did not verify") +
                    ". It was discarded."
            )
        }
        val layoutProblems = CloneSigning.layoutProblems(signed)
        if (layoutProblems.isNotEmpty()) {
            throw CloneException(
                "The built $partLabel has a native-library layout Android " +
                    "would reject (${layoutProblems.first()}), so it was discarded."
            )
        }
        val signedInfo = try {
            AxmlPatch.inspect(readManifestBytes(signed, partLabel))
        } catch (e: Exception) {
            throw CloneException(
                "The built $partLabel did not verify, so the clone was discarded."
            )
        }
        val check = AppScanner.archiveInfo(ctx, signed)
        if ((check != null && check.pkg != clonePackage) ||
            (check != null && expectedVersionCode != null &&
                check.versionCode != expectedVersionCode) ||
            signedInfo.packageName != clonePackage ||
            signedInfo.splitName != expectedSplitName
        ) {
            throw CloneException(
                "The built $partLabel did not verify as $clonePackage" +
                    (expectedSplitName?.let { " split \"$it\"" } ?: "") +
                    ", so it was discarded."
            )
        }
    }

    /**
     * Fallback / single-APK path: copy + patch + sign + verify every part
     * (base + splits as a set, or the one APK). Runs on IO. Throws
     * [CloneException] with a clear reason and removes any partial output,
     * so a half-built set can never be installed later by mistake.
     */
    private fun buildPartSetClone(
        ctx: Context,
        prefs: Prefs,
        app: AppInfo,
        prepared: PreparedClone,
        clonePackage: String,
        name: String,
        iconKey: String,
        job: CloneJob,
        mergeNote: String = ""
    ): CloneRecord {
        val fresh = prepared.fresh
        val splitPlans = prepared.splitPlans
        val parts = prepared.parts
        val renames = prepared.renames
        val totalSource = prepared.totalSource
        val isSplitSet = splitPlans.isNotEmpty()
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
                job.message = "$partText — signing with LinkBin's clone key (v1+v2+v3)…"
                job.fraction = (0.65 + 0.25 * weightBefore).toFloat()
                try {
                    // Every part signed v1+v2+v3 with the same key and
                    // verified; one bad part discards the whole set.
                    signAndVerify(
                        ctx, unsignedFiles[index], signedFiles[index],
                        privateKey, certificate,
                        partLabel = part.label, clonePackage = clonePackage,
                        expectedSplitName = part.splitName,
                        expectedVersionCode = part.versionCode
                    )
                } finally {
                    try { unsignedFiles[index].delete() } catch (_: Exception) { }
                }
                job.message = "$partText — verified"
                job.fraction = (0.90 + 0.05 * (index + 1).toDouble() / parts.size).toFloat()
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
                splitNames = splitPlans.map { it.splitName!! },
                merged = false,
                mergeNote = mergeNote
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
     * their alignment (see storedAlignmentFor); everything else is deflated.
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
                !entry.isDirectory && !isApkSignatureEntry(entry.name) && seen.add(entry.name)
            }
            if (kept.none { it.name == "AndroidManifest.xml" }) {
                throw CloneException("This APK has no AndroidManifest.xml to patch.")
            }
            val totalBytes = kept.sumOf { maxOf(0L, it.size) }.coerceAtLeast(1L)
            var copied = 0L
            CloneZipWriter(unsigned).use { writer ->
                for (entry in kept) {
                    job.message = "$partText — copying ${entry.name.substringAfterLast('/')}"
                    job.fraction = (progressStart +
                        progressSpan * (copied.toDouble() / totalBytes.toDouble())).toFloat()
                    when {
                        entry.name == "AndroidManifest.xml" ->
                            writer.writeDeflated(
                                entry.name, ByteArrayInputStream(patchedManifest), entry.time
                            )
                        // Native libraries and resources.arsc are always
                        // stored + aligned, even if the source split
                        // deflated them: with extractNativeLibs=false
                        // Android memory-maps them in place, and a
                        // compressed/misaligned .so installs but crashes
                        // the clone on open (or fails extraction, res=-2).
                        entry.method == ZipEntry.STORED ||
                            entry.name == "resources.arsc" ||
                            (entry.name.startsWith("lib/") &&
                                entry.name.endsWith(".so", ignoreCase = true)) ->
                            zip.getInputStream(entry).use { input ->
                                writer.writeStored(
                                    entry.name, input, entry.time, storedAlignmentFor(entry.name)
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
            val certificate = CloneSigning.selfSignedCertificate(keyPair)
            val store = KeyStore.getInstance("PKCS12")
            store.load(null, password.toCharArray())
            store.setKeyEntry(KEY_ALIAS, keyPair.private, password.toCharArray(), arrayOf<java.security.cert.Certificate>(certificate))
            file.outputStream().use { store.store(it, password.toCharArray()) }
            return keyPair.private to certificate
        }
    }

}
