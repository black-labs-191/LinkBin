package com.blacklabs.linkbin.apps

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.content.pm.PermissionInfo
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.content.ContentValues
import com.blacklabs.linkbin.LinkBinApp
import com.blacklabs.linkbin.clone.CloneEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File
import java.io.InputStream
import java.security.MessageDigest
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.util.zip.ZipFile

/** Where an install currently is; shown as stage text + progress in the installer sheet. */
enum class InstallStage { PREPARING, WRITING, CONFIRM, INSTALLING, DONE, FAILED }

fun InstallStage.label(): String = when (this) {
    InstallStage.PREPARING -> "Preparing…"
    InstallStage.WRITING -> "Writing splits…"
    InstallStage.CONFIRM -> "Waiting for confirmation…"
    InstallStage.INSTALLING -> "Installing…"
    InstallStage.DONE -> "Installed"
    InstallStage.FAILED -> "Failed"
}

/** A problem (or warning) with a plain-language reason and what to do about it. */
data class InstallProblem(
    val title: String,
    val detail: String,
    val fix: String,
    /** True when installing cannot succeed until this is resolved. */
    val blocking: Boolean = true
)

/** One APK inside a bundle (or the single APK itself). */
data class SplitPart(
    /** Stable id used for the manual selection: the zip entry name, or part:<index>:<name>. */
    val id: String,
    val entryName: String,
    val displayName: String,
    val size: Long,
    val kind: SplitKind,
    val qualifier: String?,
    val autoSelected: Boolean,
    val packageName: String?,
    val splitName: String?,
    val certSha256: String?,
    val parseError: String?
) {
    val isBase get() = kind == SplitKind.BASE
}

/** An expansion (.obb) file carried by an XAPK bundle. */
data class ObbPart(val entryName: String, val displayName: String, val size: Long)

data class PermInfo(
    val name: String,
    val label: String,
    val dangerous: Boolean,
    val protection: String
)

enum class VersionRelation { NEW, UPGRADE, DOWNGRADE, SAME, UNKNOWN }

/** Everything the installer sheet shows about one queued file. Parsed once, on IO. */
data class InstallerInfo(
    val sourceName: String,
    val isBundle: Boolean,
    val packageName: String?,
    val label: String?,
    val versionName: String?,
    val versionCode: Long,
    val minSdk: Int,
    val targetSdk: Int,
    /** Size of the file/bundle as given. */
    val totalSize: Long,
    val installedVersionName: String?,
    val installedVersionCode: Long?,
    val relation: VersionRelation,
    val permissions: List<PermInfo>,
    val certSha256: String?,
    val signerName: String?,
    /** True when an installed copy exists but was signed with a different key. */
    val signerDiffersFromInstalled: Boolean,
    val parts: List<SplitPart>,
    val obbs: List<ObbPart>,
    /** Problems found while parsing, before any manual split changes. */
    val problems: List<InstallProblem>,
    val warnings: List<String>,
    /** APK file the icon can be read from (the file itself, or the extracted base split). */
    val iconApkPath: String?,
    val activities: Int,
    val services: Int,
    val receivers: Int,
    val providers: Int,
    /** Temp folder holding materialised copies; deleted when the queue item is discarded. */
    val tempDir: File?,
    /** Materialised copy of a content-uri source (null for real files and grouped parts). */
    val materialized: File?
) {
    val basePart: SplitPart? get() = parts.firstOrNull { it.isBase } ?: parts.firstOrNull()
    fun selectedSize(selected: Set<String>): Long = parts.filter { it.id in selected }.sumOf { it.size }
}

/**
 * Parsing, validation and side jobs (OBB copy, bundle extraction, clone hand-off, error
 * mapping) for the installer. The actual PackageInstaller session lives in [InstallQueue].
 */
object Installer {

    val BUNDLE_EXTENSIONS = setOf("apks", "xapk", "apkm", "zip")
    val INSTALLABLE_EXTENSIONS = setOf("apk", "apks", "xapk", "apkm")

    fun isBundleName(name: String): Boolean =
        name.substringAfterLast('.', "").lowercase() in BUNDLE_EXTENSIONS

    fun isInstallableName(name: String): Boolean =
        name.substringAfterLast('.', "").lowercase() in INSTALLABLE_EXTENSIONS

    /** True when a .zip actually carries APKs (a split bundle in disguise). Reads entry names only. */
    fun zipContainsApks(open: () -> InputStream?): Boolean { return try {
        val input = open() ?: return false
        java.util.zip.ZipInputStream(input.buffered()).use { zip ->
            var scanned = 0
            var entry = zip.nextEntry
            while (entry != null && scanned < 4000) {
                if (!entry.isDirectory && entry.name.endsWith(".apk", true)) return true
                scanned++
                entry = zip.nextEntry
            }
            false
        }
    } catch (_: Exception) { false }
    }

    // ------------------------------------------------------------------ parsing

    /**
     * Parses one queued item: single APK, bundle (.apks/.xapk/.apkm/.zip) or a group of loose
     * APKs. Bundle splits are extracted to a temp folder so each can be checked with
     * getPackageArchiveInfo (package, split name, signing certificate). Blocking; call on IO.
     */
    fun parse(ctx: Context, item: QItem): InstallerInfo {
        val pm = ctx.packageManager
        val tempDir = File(ctx.cacheDir, "installer/${item.id}").apply { mkdirs() }
        item.tempDir = tempDir
        val problems = ArrayList<InstallProblem>()
        val warnings = ArrayList<String>()
        var materialized: File? = null

        // Resolve the source into either a list of loose APK files or one bundle file.
        val loose: List<Pair<String, File>> // entry name -> apk file on disk
        val bundleFile: File?
        when {
            item.parts.isNotEmpty() -> {
                bundleFile = null
                loose = item.parts.mapIndexed { index, part ->
                    val f = materialize(ctx, part, tempDir, "part-$index.apk")
                    part.name to f
                }
            }
            isBundleName(item.name) -> {
                bundleFile = item.file ?: materialize(ctx, item, tempDir, "bundle.zip").also { materialized = it }
                loose = emptyList()
            }
            else -> {
                bundleFile = null
                val f = item.file ?: materialize(ctx, item, tempDir, "app.apk").also { materialized = it }
                loose = listOf(item.name to f)
            }
        }

        val parts = ArrayList<SplitPart>()
        val obbs = ArrayList<ObbPart>()
        var baseInfo: PackageInfo? = null
        var baseApkPath: String? = null
        var totalSize = 0L

        if (bundleFile != null) {
            totalSize = bundleFile.length()
            val zip = try {
                ZipFile(bundleFile)
            } catch (e: Exception) {
                problems.add(parseProblem(item.name, e))
                null
            }
            if (zip != null) zip.use { z ->
                val entries = z.entries().asSequence().filterNot { it.isDirectory }.toList()
                entries.filter { it.name.endsWith(".obb", true) }
                    .forEach { obbs.add(ObbPart(it.name, it.name.substringAfterLast('/'), it.size.coerceAtLeast(0))) }
                val apkNames = entries.map { it.name }.filter { it.endsWith(".apk", true) }
                val inSplits = apkNames.filter { it.startsWith("splits/") }
                val candidates = if (inSplits.isNotEmpty()) inSplits else apkNames
                if (apkNames.size > candidates.size) {
                    warnings.add("${apkNames.size - candidates.size} APK(s) outside the splits folder are ignored, matching how this bundle was packed.")
                }
                if (candidates.isEmpty()) {
                    problems.add(
                        InstallProblem(
                            "No APK files inside",
                            "${item.name} does not contain any .apk files, so there is nothing to install.",
                            "Check this is really an app bundle (.apks/.xapk/.apkm), not a plain zip of other files."
                        )
                    )
                }
                if (candidates.distinct().size != candidates.size) {
                    problems.add(
                        InstallProblem(
                            "Duplicate APK entries",
                            "This bundle lists the same APK entry more than once, which Android rejects.",
                            "Download the bundle again from the source; this copy is packed incorrectly."
                        )
                    )
                }
                val (auto, autoError) = autoSelectParts(
                    candidates, Build.SUPPORTED_ABIS.toList(), ctx.resources.displayMetrics.densityDpi
                )
                if (autoError != null && candidates.isNotEmpty()) {
                    problems.add(
                        InstallProblem(
                            "No matching processor split",
                            "This bundle has no native-code split for this phone (${Build.SUPPORTED_ABIS.joinToString(", ")}). " +
                                "Installing without it would give an app that crashes or will not open.",
                            "Get the bundle variant for this phone's processor, or a universal APK."
                        )
                    )
                }
                candidates.forEachIndexed { index, entryName ->
                    val entry = z.getEntry(entryName)
                    val out = File(tempDir, "split-$index.apk")
                    try {
                        z.getInputStream(entry).use { input -> out.outputStream().use { input.copyTo(it) } }
                    } catch (e: Exception) {
                        problems.add(
                            InstallProblem(
                                "Could not unpack a split",
                                "${entryName.substringAfterLast('/')} could not be read from the bundle (${e.message ?: "read error"}).",
                                "The bundle may be damaged or still downloading. Download it again."
                            )
                        )
                    }
                    val parsed = parseApk(pm, out)
                    if (parsed != null && isBaseCandidate(entryName, parsed)) {
                        if (baseInfo == null) { baseInfo = parsed; baseApkPath = out.path }
                    }
                    parts.add(partOf(entryName, entryName, entry.size.coerceAtLeast(out.length()), entryName in auto, parsed))
                }
            }
        } else {
            totalSize = loose.sumOf { it.second.length() }
            val (auto, autoError) = if (loose.size > 1) {
                autoSelectParts(loose.map { it.first }, Build.SUPPORTED_ABIS.toList(), ctx.resources.displayMetrics.densityDpi)
            } else loose.map { it.first } to null
            if (autoError != null) {
                problems.add(
                    InstallProblem(
                        "No matching processor split",
                        "None of these APKs matches this phone's processor (${Build.SUPPORTED_ABIS.joinToString(", ")}).",
                        "Add the split for this phone's processor, or use a universal APK."
                    )
                )
            }
            loose.forEachIndexed { index, (name, file) ->
                val parsed = parseApk(pm, file)
                if (parsed != null && (loose.size == 1 || isBaseCandidate(name, parsed)) && baseInfo == null) {
                    baseInfo = parsed; baseApkPath = file.path
                }
                val id = if (loose.size == 1) name else "part:$index:$name"
                val part = partOf(id, name, file.length(), name in auto, parsed)
                parts.add(if (loose.size == 1) part.copy(kind = SplitKind.BASE, qualifier = null) else part)
            }
        }

        // If no split announced itself as the base, fall back to the largest parsed APK so the
        // sheet can still show the app; validation below flags the missing base properly.
        if (baseInfo == null) {
            val biggest = parts.filter { it.packageName != null }.maxByOrNull { it.size }
            if (biggest != null) {
                val idx = parts.indexOf(biggest)
                val file = File(tempDir, "split-$idx.apk").takeIf { it.exists() }
                    ?: loose.getOrNull(idx)?.second
                if (file != null) {
                    baseInfo = parseApk(pm, file)
                    baseApkPath = file.path
                }
            }
        }

        val pkg = baseInfo?.packageName ?: parts.firstNotNullOfOrNull { it.packageName }
        val ai = baseInfo?.applicationInfo
        if (ai != null && baseApkPath != null) {
            ai.sourceDir = baseApkPath
            ai.publicSourceDir = baseApkPath
        }
        val label = try {
            ai?.loadLabel(pm)?.toString()?.takeIf { it.isNotBlank() }
        } catch (_: Exception) { null }
        @Suppress("DEPRECATION")
        val versionCode = baseInfo?.let {
            if (Build.VERSION.SDK_INT >= 28) it.longVersionCode else it.versionCode.toLong()
        } ?: 0L
        val minSdk = if (ai != null && Build.VERSION.SDK_INT >= 24) ai.minSdkVersion else 0
        val targetSdk = ai?.targetSdkVersion ?: 0

        if (parts.isNotEmpty() && parts.none { it.isBase } && parts.size > 1) {
            problems.add(
                InstallProblem(
                    "Base APK missing",
                    "This bundle has split APKs but no base APK. Splits alone cannot be installed.",
                    "Get the complete bundle; the base (often base.apk) must be included."
                )
            )
        }
        if (baseInfo == null && parts.isNotEmpty()) {
            problems.add(
                InstallProblem(
                    "Could not read this app",
                    "Android could not parse ${item.name}. The file may be damaged, incomplete, or not really an APK.",
                    "Download it again and make sure the download finished before installing."
                )
            )
        }
        if (minSdk > Build.VERSION.SDK_INT) {
            problems.add(
                InstallProblem(
                    "Needs a newer Android",
                    "This app needs ${sdkName(minSdk)} or newer; this phone runs ${sdkName(Build.VERSION.SDK_INT)}.",
                    "Look for an older version of the app that supports this phone."
                )
            )
        }

        // Installed copy, for the upgrade/downgrade badge and signer comparison.
        var installedName: String? = null
        var installedCode: Long? = null
        var installedCert: String? = null
        if (pkg != null) {
            val installed = packageInfo(pm, pkg)
            if (installed != null) {
                installedName = installed.versionName
                @Suppress("DEPRECATION")
                installedCode = if (Build.VERSION.SDK_INT >= 28) installed.longVersionCode
                else installed.versionCode.toLong()
                installedCert = certDigest(installed)
            }
        }
        val relation = when {
            pkg == null || baseInfo == null -> VersionRelation.UNKNOWN
            installedCode == null -> VersionRelation.NEW
            versionCode > installedCode -> VersionRelation.UPGRADE
            versionCode < installedCode -> VersionRelation.DOWNGRADE
            else -> VersionRelation.SAME
        }
        if (relation == VersionRelation.DOWNGRADE) {
            warnings.add(
                "Downgrade: version ${baseInfo?.versionName ?: versionCode} is older than the installed " +
                    "${installedName ?: installedCode}. Android usually blocks downgrades; uninstall the app first if you really want the older version (its data is removed)."
            )
        }

        val cert = baseInfo?.let { certDigest(it) } ?: parts.firstNotNullOfOrNull { it.certSha256 }
        val signerDiffers = cert != null && installedCert != null && cert != installedCert
        if (signerDiffers) {
            warnings.add(
                "Signature mismatch: the installed copy was signed with a different key, so Android will refuse this as an update. " +
                    "Uninstall the installed copy first (its data is removed), then install this one."
            )
        }

        return InstallerInfo(
            sourceName = item.name,
            isBundle = bundleFile != null || parts.size > 1,
            packageName = pkg,
            label = label,
            versionName = baseInfo?.versionName,
            versionCode = versionCode,
            minSdk = minSdk,
            targetSdk = targetSdk,
            totalSize = totalSize,
            installedVersionName = installedName,
            installedVersionCode = installedCode,
            relation = relation,
            permissions = permissionsOf(pm, baseInfo),
            certSha256 = cert,
            signerName = baseInfo?.let { signerName(it) },
            signerDiffersFromInstalled = signerDiffers,
            parts = parts.sortedWith(compareBy({ if (it.isBase) 0 else 1 }, { it.kind.ordinal }, { it.displayName.lowercase() })),
            obbs = obbs,
            problems = problems,
            warnings = warnings,
            iconApkPath = baseApkPath,
            activities = baseInfo?.activities?.size ?: 0,
            services = baseInfo?.services?.size ?: 0,
            receivers = baseInfo?.receivers?.size ?: 0,
            providers = baseInfo?.providers?.size ?: 0,
            tempDir = tempDir,
            materialized = materialized
        )
    }

    private fun parseProblem(name: String, e: Exception) = InstallProblem(
        "Could not open this bundle",
        "$name is not a readable zip bundle (${e.message ?: e.javaClass.simpleName}). It may be damaged or still downloading.",
        "Download it again and make sure the download finished."
    )

    private fun materialize(ctx: Context, item: QItem, dir: File, fallbackName: String): File {
        item.file?.let { return it }
        val out = File(dir, fallbackName)
        val input = item.uri?.let { ctx.contentResolver.openInputStream(it) }
            ?: throw IllegalStateException("Cannot open ${item.name}")
        input.use { i -> out.outputStream().use { o -> i.copyTo(o) } }
        return out
    }

    /** Manifest split name (API 26+); null for a base APK or on older Android. */
    private fun splitNameOf(pi: PackageInfo): String? =
        if (Build.VERSION.SDK_INT >= 26) pi.applicationInfo?.splitNames?.firstOrNull() else null

    private fun isBaseCandidate(entryName: String, pi: PackageInfo): Boolean {
        val splitName = splitNameOf(pi)
        if (!splitName.isNullOrBlank()) return false
        val file = entryName.substringAfterLast('/').lowercase()
        return !file.contains("config") && !file.startsWith("split_")
    }

    private fun partOf(id: String, entryName: String, size: Long, auto: Boolean, pi: PackageInfo?): SplitPart {
        val splitName = pi?.let { splitNameOf(it) }
        val (kind, qualifier) = classifySplit(entryName, if (pi == null) null else splitName ?: "")
        return SplitPart(
            id = id,
            entryName = entryName,
            displayName = entryName.substringAfterLast('/'),
            size = size,
            kind = kind,
            qualifier = qualifier,
            autoSelected = auto,
            packageName = pi?.packageName,
            splitName = splitName,
            certSha256 = pi?.let { certDigest(it) },
            parseError = if (pi == null) "Android could not parse this APK" else null
        )
    }

    private fun archiveFlags(): Int {
        var flags = PackageManager.GET_PERMISSIONS or PackageManager.GET_ACTIVITIES or
            PackageManager.GET_SERVICES or PackageManager.GET_RECEIVERS or PackageManager.GET_PROVIDERS
        flags = flags or if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES
        else @Suppress("DEPRECATION") PackageManager.GET_SIGNATURES
        return flags
    }

    @Suppress("DEPRECATION")
    private fun parseApk(pm: PackageManager, file: File): PackageInfo? = try {
        if (!file.exists() || file.length() == 0L) null
        else if (Build.VERSION.SDK_INT >= 33) {
            pm.getPackageArchiveInfo(file.path, PackageManager.PackageInfoFlags.of(archiveFlags().toLong()))
        } else pm.getPackageArchiveInfo(file.path, archiveFlags())
    } catch (_: Exception) { null }

    @Suppress("DEPRECATION")
    private fun packageInfo(pm: PackageManager, pkg: String): PackageInfo? = try {
        val flags = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES
        else PackageManager.GET_SIGNATURES
        if (Build.VERSION.SDK_INT >= 33) pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(flags.toLong()))
        else pm.getPackageInfo(pkg, flags)
    } catch (_: Exception) { null }

    /** SHA-256 of the first signing certificate, colon-separated hex. */
    fun certDigest(pi: PackageInfo): String? {
        val bytes = signerCertBytes(pi).firstOrNull() ?: return null
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString(":") { "%02X".format(it) }
    }

    @Suppress("DEPRECATION")
    private fun signerCertBytes(pi: PackageInfo): List<ByteArray> = try {
        if (Build.VERSION.SDK_INT >= 28) {
            pi.signingInfo?.apkContentsSigners?.map { it.toByteArray() } ?: emptyList()
        } else {
            pi.signatures?.map { it.toByteArray() } ?: emptyList()
        }
    } catch (_: Exception) { emptyList() }

    /** Certificate subject (CN if present, else the full subject) of the first signer. */
    fun signerName(pi: PackageInfo): String? {
        val bytes = signerCertBytes(pi).firstOrNull() ?: return null
        return try {
            val cert = CertificateFactory.getInstance("X.509")
                .generateCertificate(bytes.inputStream()) as X509Certificate
            val subject = cert.subjectX500Principal.name
            Regex("CN=([^,]+)").find(subject)?.groupValues?.get(1)?.trim() ?: subject
        } catch (_: Exception) { null }
    }

    private fun permissionsOf(pm: PackageManager, pi: PackageInfo?): List<PermInfo> {
        val names = pi?.requestedPermissions?.toList().orEmpty().distinct()
        return names.map { name ->
            var label = name.substringAfterLast('.').replace('_', ' ').lowercase()
                .replaceFirstChar { it.uppercase() }
            var dangerous = false
            var protection = "normal"
            try {
                @Suppress("DEPRECATION") val info = pm.getPermissionInfo(name, 0)
                try {
                    info.loadLabel(pm).toString().takeIf { it.isNotBlank() && it != name }?.let { label = it }
                } catch (_: Exception) { }
                @Suppress("DEPRECATION")
                val level = if (Build.VERSION.SDK_INT >= 28) info.protection else info.protectionLevel
                dangerous = (level and PermissionInfo.PROTECTION_MASK_BASE) == PermissionInfo.PROTECTION_DANGEROUS
                protection = when (level and PermissionInfo.PROTECTION_MASK_BASE) {
                    PermissionInfo.PROTECTION_DANGEROUS -> "dangerous"
                    PermissionInfo.PROTECTION_SIGNATURE -> "signature"
                    PermissionInfo.PROTECTION_SIGNATURE_OR_SYSTEM -> "signature/system"
                    else -> "normal"
                }
            } catch (_: Exception) {
                // A permission this phone does not know (custom or from a newer Android).
                protection = "unknown"
            }
            PermInfo(name, label, dangerous, protection)
        }.sortedWith(compareByDescending<PermInfo> { it.dangerous }.thenBy { it.label.lowercase() })
    }

    // ------------------------------------------------------------------ validation

    /**
     * Problems with the current manual selection, on top of the parse-time ones. Recomputed
     * whenever a checkbox changes and again right before installing.
     */
    fun validateSelection(info: InstallerInfo, selected: Set<String>): List<InstallProblem> {
        val out = ArrayList<InstallProblem>()
        val chosen = info.parts.filter { it.id in selected }
        if (chosen.isEmpty()) {
            out.add(
                InstallProblem(
                    "Nothing selected",
                    "No APKs are selected, so there is nothing to install.",
                    "Tick the base APK (and the splits this phone needs)."
                )
            )
            return out
        }
        if (info.parts.size > 1 && chosen.none { it.isBase }) {
            out.add(
                InstallProblem(
                    "Base APK not selected",
                    "Splits cannot be installed without the base APK.",
                    "Tick the base APK as well."
                )
            )
        }
        val pkgs = chosen.mapNotNull { it.packageName }.distinct()
        if (pkgs.size > 1) {
            out.add(
                InstallProblem(
                    "Splits from different apps",
                    "The selected APKs belong to different packages (${pkgs.joinToString(", ")}). Android installs one app at a time.",
                    "Select only the base and splits of one app; install the others separately."
                )
            )
        }
        val certs = chosen.mapNotNull { it.certSha256 }.distinct()
        if (certs.size > 1) {
            out.add(
                InstallProblem(
                    "Signature mismatch between splits",
                    "The selected splits were signed with different keys. Android requires every split of an app to share one signer.",
                    "Use splits from the same bundle/source and version; do not mix downloads."
                )
            )
        }
        val unparsed = chosen.filter { it.parseError != null }
        if (unparsed.isNotEmpty()) {
            out.add(
                InstallProblem(
                    "Unreadable split selected",
                    "${unparsed.joinToString(", ") { it.displayName }} could not be parsed by Android.",
                    "Untick it if it is optional, or download the bundle again."
                )
            )
        }
        val abiParts = info.parts.filter { it.kind == SplitKind.ABI }
        if (abiParts.isNotEmpty()) {
            val supported = Build.SUPPORTED_ABIS.map { it.replace('-', '_') }.toSet()
            val chosenAbi = chosen.filter { it.kind == SplitKind.ABI }
            if (chosenAbi.none { it.qualifier in supported }) {
                out.add(
                    InstallProblem(
                        "Missing processor split",
                        if (chosenAbi.isEmpty()) {
                            "This app ships native code per processor and no processor split is selected. It would likely crash on open."
                        } else {
                            "The selected processor split (${chosenAbi.joinToString(", ") { it.qualifier ?: "?" }}) does not match this phone (${Build.SUPPORTED_ABIS.joinToString(", ")})."
                        },
                        "Tick the ${Build.SUPPORTED_ABIS.firstOrNull() ?: "matching"} split."
                    )
                )
            }
        }
        return out
    }

    // ------------------------------------------------------------------ error mapping

    /** Turns a PackageInstaller status (plus its raw message) into a human problem + fix. */
    fun errorFor(status: Int, rawMessage: String?, info: InstallerInfo?): InstallProblem {
        val raw = rawMessage.orEmpty()
        val code = Regex("INSTALL_[A-Z_]+|INSTALL_PARSE_FAILED_[A-Z_]+").find(raw)?.value
        fun has(vararg needles: String) = needles.any { raw.contains(it, true) }
        return when {
            code == "INSTALL_FAILED_VERSION_DOWNGRADE" || has("downgrade") -> InstallProblem(
                "Downgrade blocked",
                "This version is older than the one already installed, and Android does not allow downgrading in place.",
                "Uninstall the app first (its data is removed), then install this version."
            )
            code == "INSTALL_FAILED_UPDATE_INCOMPATIBLE" || has("signatures do not match", "signature mismatch", "incompatible") &&
                status == PackageInstaller.STATUS_FAILURE_CONFLICT -> InstallProblem(
                "Signature mismatch",
                "The installed copy was signed with a different key than this file, so Android refuses it as an update.",
                "Uninstall the installed copy first (its data is removed), then install this one. Or get the update from the same source as the original."
            )
            code == "INSTALL_FAILED_MISSING_SPLIT" || has("missing split", "missing required split") -> InstallProblem(
                "Missing split",
                "Android needs a split that was not included in this install.",
                "Install the complete bundle and keep the auto-selected splits ticked."
            )
            code == "INSTALL_FAILED_NO_MATCHING_ABIS" || has("no matching abis", "native libraries") -> InstallProblem(
                "Wrong processor type",
                "This app's native code does not match this phone's processor (${Build.SUPPORTED_ABIS.joinToString(", ")}).",
                "Get the variant for this phone's processor, or a universal APK."
            )
            code?.startsWith("INSTALL_PARSE_FAILED") == true || has("parse error", "failed to parse") -> InstallProblem(
                "Could not parse the package",
                "Android could not read this file as an app package. It may be damaged or incomplete.",
                "Download it again and make sure the download finished before installing."
            )
            code == "INSTALL_FAILED_INSUFFICIENT_STORAGE" || status == PackageInstaller.STATUS_FAILURE_STORAGE -> InstallProblem(
                "Not enough storage",
                "There is not enough free space to install this app.",
                "Free up space (the app needs roughly its download size again while installing), then retry."
            )
            code == "INSTALL_FAILED_CONFLICTING_PROVIDER" || has("conflicting provider") -> InstallProblem(
                "Conflicts with an installed app",
                "Another installed app already provides the same content provider authority.",
                "Uninstall the conflicting app (often a clone or a different build of the same app), then retry."
            )
            code == "INSTALL_FAILED_DUPLICATE_PACKAGE" || has("duplicate") -> InstallProblem(
                "Duplicate package",
                "Android already has a package with this name from a different source.",
                "Uninstall the existing copy first, then install this one."
            )
            code == "INSTALL_FAILED_OLDER_SDK" || has("older sdk", "requires newer") -> InstallProblem(
                "Needs a newer Android",
                "This app requires a newer Android version than this phone runs (${sdkName(Build.VERSION.SDK_INT)}).",
                "Look for an older version of the app that supports this phone."
            )
            code == "INSTALL_FAILED_TEST_ONLY" || has("test only") -> InstallProblem(
                "Test-only build",
                "This APK was built as test-only and Android will not install it normally.",
                "Get a release build of the app instead."
            )
            status == PackageInstaller.STATUS_FAILURE_ABORTED -> InstallProblem(
                "Cancelled",
                "The install was cancelled before it finished.",
                "Tap Install again when you are ready, and confirm in the Android window."
            )
            status == PackageInstaller.STATUS_FAILURE_BLOCKED -> InstallProblem(
                "Blocked by the phone",
                "Android or a device policy blocked this install.",
                "Check Settings for install restrictions (parental controls or a security app), then retry."
            )
            status == PackageInstaller.STATUS_FAILURE_INCOMPATIBLE -> InstallProblem(
                "Not compatible with this phone",
                "Android says this app is not compatible with this device" +
                    (info?.minSdk?.takeIf { it > 0 }?.let { " (it needs ${sdkName(it)}+)" } ?: "") + ".",
                "Get a build made for this phone/Android version."
            )
            status == PackageInstaller.STATUS_FAILURE_CONFLICT -> InstallProblem(
                "Conflicts with an installed app",
                "This file conflicts with an app already on the phone, most often because it was signed with a different key.",
                "Uninstall the existing copy first (its data is removed), then install this one."
            )
            status == PackageInstaller.STATUS_FAILURE_INVALID -> InstallProblem(
                "Invalid package",
                "Android rejected the package as invalid. The base APK and splits may not match each other" +
                    (if (raw.isNotBlank()) " (${raw.take(140)})" else "") + ".",
                "Use the base and splits from the same bundle and version, keeping the auto-selected splits ticked."
            )
            else -> InstallProblem(
                "Install failed",
                if (raw.isNotBlank()) raw.take(220) else "Android did not give a reason (status $status).",
                "Retry once; if it keeps failing, download the file again from the original source."
            )
        }
    }

    // ------------------------------------------------------------------ OBB

    /**
     * Copies the bundle's .obb expansion files to Android/obb/<package>/. Returns a message
     * for the user; never throws. Direct file access is used (all-files access makes it work);
     * when scoped storage blocks it, the message says exactly that.
     */
    fun copyObbs(
        ctx: Context,
        item: QItem,
        info: InstallerInfo,
        onProgress: (Float, String) -> Unit
    ): String {
        val pkg = info.packageName ?: return "Expansion files were not copied: the package name is unknown."
        if (info.obbs.isEmpty()) return ""
        val bundle = item.file ?: info.materialized
            ?: return "Expansion files were not copied: the bundle could not be reopened."
        @Suppress("DEPRECATION")
        val destDir = File(Environment.getExternalStorageDirectory(), "Android/obb/$pkg")
        val total = info.obbs.sumOf { it.size }.coerceAtLeast(1L)
        var doneBytes = 0L
        return try {
            if (!destDir.exists() && !destDir.mkdirs()) {
                return "Installed, but the expansion (OBB) files could not be copied: Android blocked writing to Android/obb/$pkg. " +
                    "Grant LinkBin \"All files access\" in Settings, then extract the bundle and copy the .obb files there manually."
            }
            ZipFile(bundle).use { zip ->
                for (obb in info.obbs) {
                    val entry = zip.getEntry(obb.entryName) ?: continue
                    val dest = File(destDir, obb.displayName)
                    val tmp = File(destDir, obb.displayName + ".part")
                    zip.getInputStream(entry).use { input ->
                        tmp.outputStream().use { output ->
                            val buffer = ByteArray(256 * 1024)
                            while (true) {
                                val read = input.read(buffer)
                                if (read < 0) break
                                output.write(buffer, 0, read)
                                doneBytes += read
                                onProgress(
                                    (doneBytes.toFloat() / total).coerceIn(0f, 1f),
                                    "Copying expansion file ${obb.displayName}…"
                                )
                            }
                        }
                    }
                    if (dest.exists()) dest.delete()
                    if (!tmp.renameTo(dest)) {
                        tmp.copyTo(dest, overwrite = true); tmp.delete()
                    }
                }
            }
            "Expansion (OBB) files copied to Android/obb/$pkg."
        } catch (e: Exception) {
            "Installed, but the expansion (OBB) files could not be copied (${e.message ?: "write blocked"}). " +
                "Android restricts Android/obb on newer versions; grant LinkBin \"All files access\", or extract the bundle and copy the .obb files to Android/obb/$pkg manually."
        }
    }

    // ------------------------------------------------------------------ extract / share

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** Extracts a bundle file in the background (menu actions); [onDone] runs on the main thread. */
    fun extractFileAsync(ctx: Context, file: File, onDone: (String) -> Unit) {
        val appCtx = ctx.applicationContext
        scope.launch {
            val message = try {
                extractBundle(appCtx, file, file.name) { _, _ -> }
            } catch (e: Exception) {
                "Could not extract ${file.name}: ${e.message ?: "unknown error"}"
            }
            launch(Dispatchers.Main) { onDone(message) }
        }
    }

    /**
     * Extracts a bundle into Download/LinkBin/Extracted/<name>/. On Android 10+ each file goes
     * through MediaStore Downloads with that relative path; older versions write directly.
     * Returns a user-facing message with the destination.
     */
    fun extractBundle(
        ctx: Context,
        bundle: File,
        displayName: String,
        onProgress: (Float, String) -> Unit
    ): String {
        val folder = displayName.substringBeforeLast('.').replace(Regex("[^A-Za-z0-9._ -]"), "_")
            .trim().ifBlank { "Extracted" }
        val relative = Environment.DIRECTORY_DOWNLOADS + "/LinkBin/Extracted/" + folder
        var count = 0
        ZipFile(bundle).use { zip ->
            val entries = zip.entries().asSequence().filterNot { it.isDirectory }.toList()
            val total = entries.sumOf { it.size.coerceAtLeast(0) }.coerceAtLeast(1L)
            var doneBytes = 0L
            for (entry in entries) {
                val clean = entry.name.replace('\\', '/').trimStart('/')
                if (clean.isBlank() || clean.split('/').any { it == ".." }) continue
                onProgress((doneBytes.toFloat() / total).coerceIn(0f, 1f), "Extracting ${clean.substringAfterLast('/')}…")
                val subDir = clean.substringBeforeLast('/', "")
                val fileName = clean.substringAfterLast('/')
                zip.getInputStream(entry).use { input ->
                    if (Build.VERSION.SDK_INT >= 29) {
                        val cr = ctx.contentResolver
                        val values = ContentValues().apply {
                            put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                            put(MediaStore.MediaColumns.MIME_TYPE, mimeFor(fileName))
                            put(
                                MediaStore.MediaColumns.RELATIVE_PATH,
                                if (subDir.isBlank()) relative else "$relative/$subDir"
                            )
                            put(MediaStore.MediaColumns.IS_PENDING, 1)
                        }
                        val uri = cr.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                            ?: throw IllegalStateException("Android refused to create $fileName in Downloads")
                        cr.openOutputStream(uri)?.use { output ->
                            doneBytes += copyCounting(input, output)
                        } ?: throw IllegalStateException("Could not write $fileName")
                        values.clear()
                        values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                        cr.update(uri, values, null, null)
                    } else {
                        @Suppress("DEPRECATION")
                        val destDir = File(
                            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                            "LinkBin/Extracted/$folder" + if (subDir.isBlank()) "" else "/$subDir"
                        ).apply { mkdirs() }
                        val dest = File(destDir, fileName)
                        dest.outputStream().use { output -> doneBytes += copyCounting(input, output) }
                    }
                }
                count++
            }
        }
        onProgress(1f, "Extracted $count file(s)")
        return "Extracted $count file(s) to Download/LinkBin/Extracted/$folder"
    }

    private fun copyCounting(input: InputStream, output: java.io.OutputStream): Long {
        val buffer = ByteArray(256 * 1024)
        var total = 0L
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            output.write(buffer, 0, read)
            total += read
        }
        return total
    }

    private fun mimeFor(name: String): String = when {
        name.endsWith(".apk", true) -> APK_MIME
        name.endsWith(".obb", true) -> "application/octet-stream"
        name.endsWith(".json", true) -> "application/json"
        name.endsWith(".txt", true) -> "text/plain"
        else -> "application/octet-stream"
    }

    /** Shares the queued file (real file via FileProvider, content uri as-is; groups share all parts). */
    fun share(ctx: Context, item: QItem) {
        val mime = if (item.name.endsWith(".apk", true)) APK_MIME else "application/octet-stream"
        if (item.parts.isNotEmpty()) {
            val uris = ArrayList<Uri>()
            for (part in item.parts) {
                val f = part.file
                when {
                    f != null && f.exists() -> try {
                        uris.add(androidx.core.content.FileProvider.getUriForFile(ctx, ctx.packageName + ".fileprovider", f))
                    } catch (_: Exception) { }
                    part.uri != null -> uris.add(part.uri)
                }
            }
            if (uris.isEmpty()) return
            val send = if (uris.size == 1) {
                Intent(Intent.ACTION_SEND).setType(APK_MIME).putExtra(Intent.EXTRA_STREAM, uris[0])
            } else {
                Intent(Intent.ACTION_SEND_MULTIPLE).setType(APK_MIME)
                    .putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
            }
            send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            ctx.startActivity(Intent.createChooser(send, "Share ${item.name}").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return
        }
        val file = item.file
        if (file != null && file.exists()) {
            AppActions.shareFile(ctx, file, mime)
            return
        }
        val uri = item.uri ?: return
        val send = Intent(Intent.ACTION_SEND).setType(mime)
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        ctx.startActivity(Intent.createChooser(send, "Share ${item.name}").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    // ------------------------------------------------------------------ clone hand-off

    /** The installed app as an [AppInfo], for CloneEngine. Null when not installed. */
    fun installedApp(ctx: Context, pkg: String): AppInfo? {
        val pm = ctx.packageManager
        val pi = packageInfo(pm, pkg) ?: return null
        val ai: ApplicationInfo = pi.applicationInfo ?: return null
        val src = ai.sourceDir ?: return null
        val splits = ai.splitSourceDirs?.toList() ?: emptyList()
        @Suppress("DEPRECATION")
        val code = if (Build.VERSION.SDK_INT >= 28) pi.longVersionCode else pi.versionCode.toLong()
        return AppInfo(
            pkg = pi.packageName,
            label = try { ai.loadLabel(pm).toString() } catch (_: Exception) { pi.packageName },
            versionName = pi.versionName ?: "",
            versionCode = code,
            system = (ai.flags and ApplicationInfo.FLAG_SYSTEM) != 0,
            apkPath = src,
            splitPaths = splits,
            size = (listOf(src) + splits).sumOf { p -> try { File(p).length() } catch (_: Exception) { 0L } },
            firstInstall = pi.firstInstallTime,
            lastUpdate = pi.lastUpdateTime,
            minSdk = if (Build.VERSION.SDK_INT >= 24) ai.minSdkVersion else 0,
            targetSdk = ai.targetSdkVersion,
            enabled = ai.enabled
        )
    }

    sealed interface CloneHandoff {
        /** CloneEngine accepted the job; [message] is for the user. */
        data class Started(val message: String) : CloneHandoff
        /** The app must be installed first; the queue item is flagged so cloning follows install. */
        data class InstallFirst(val message: String) : CloneHandoff
        /** Cloning this app is not possible; [message] explains why. */
        data class Blocked(val message: String) : CloneHandoff
    }

    /**
     * Hands off to CloneEngine. CloneEngine clones an *installed* single-APK app (it has no
     * file/bundle entry point), so: installed + cloneable starts now; not installed flags the
     * queue item so the clone is built right after a successful install; installed but not
     * cloneable reports CloneEngine's own reason.
     */
    fun installAsClone(ctx: Context, item: QItem, info: InstallerInfo, onDone: (Boolean, String) -> Unit): CloneHandoff {
        val pkg = info.packageName
            ?: return CloneHandoff.Blocked("Could not read this app's package name, so it cannot be cloned.")
        val installed = installedApp(ctx, pkg)
        if (installed == null) {
            item.cloneRequested = true
            return CloneHandoff.InstallFirst(
                "CloneEngine clones an installed app, and ${info.label ?: pkg} is not installed yet. " +
                    "It will install first, then the clone is built automatically."
            )
        }
        CloneEngine.blockedReason(ctx, installed)?.let { return CloneHandoff.Blocked(it) }
        startClone(ctx, installed, onDone)
        return CloneHandoff.Started("Building a clone of ${installed.label}…")
    }

    /** Starts CloneEngine for an installed app. [onDone] is called on the main thread. */
    fun startClone(ctx: Context, app: AppInfo, onDone: (Boolean, String) -> Unit) {
        val prefs = (ctx.applicationContext as? LinkBinApp)?.prefs
        if (prefs == null) {
            onDone(false, "Clone settings are unavailable right now.")
            return
        }
        val existing = CloneEngine.countFor(prefs, app.pkg)
        val name = if (existing == 0) "${app.label} 2" else "${app.label} ${existing + 2}"
        CloneEngine.startClone(ctx, prefs, app, name, "", onDone)
    }
}
