package com.blacklabs.linkbin.clone

/**
 * Pure naming / eligibility logic for clones, kept free of Android types so
 * it can be unit tested. CloneEngine delegates here.
 */
internal object CloneNames {

    const val MAX_TOTAL_BYTES = 1_900_000_000L
    const val MAX_SPLITS = 128

    /** Google core apps whose signature Android and Google services check. */
    val BLOCKED = setOf(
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
    val BLOCKED_PREFIXES = listOf("com.google.android.syncadapters.")

    /**
     * File/display name for a split, e.g. config.arm64_v8a ->
     * split_config.arm64_v8a.apk, myfeature -> split_myfeature.apk,
     * myfeature.config.en -> split_myfeature_config.en.apk. The split_
     * prefix is what makes the install queue group the set into one
     * session, and writing ".config." as "_config." keeps every installed
     * split selected (the queue's auto-selection would otherwise keep only
     * the closest density variant of a feature — but this set is already
     * exactly what this phone uses, so all of it must install).
     */
    fun displayNameForSplit(splitName: String, used: MutableSet<String>): String {
        val cleaned = splitName.replace(".config.", "_config.")
            .replace('-', '_')
            .replace(Regex("[^A-Za-z0-9._+]"), "_")
            .trim('.')
            .ifBlank { "split" }
        var candidate = "split_$cleaned.apk"
        var n = 2
        while (!used.add(candidate)) {
            candidate = "split_${cleaned}_$n.apk"
            n++
        }
        return candidate
    }

    /** Where a name the app itself defines (authority/permission) moves in the clone. */
    fun renamedDefined(value: String, oldPackage: String, newPackage: String): String =
        when {
            value == oldPackage -> newPackage
            value.startsWith("$oldPackage.") ->
                newPackage + value.substring(oldPackage.length)
            else -> "$newPackage.$value"
        }

    /**
     * True when a "system" app is really an updated preinstalled app whose
     * current copy lives in /data/app (the usual shape for a preinstalled
     * WhatsApp/Facebook that Play has updated). That copy is a normal APK
     * set and can be cloned like a user app; only apps still running from
     * the read-only system partitions are refused.
     */
    fun isUpdatedSystemApp(system: Boolean, apkPath: String): Boolean =
        system && (apkPath.startsWith("/data/app/") || apkPath.startsWith("/data/app-private/"))

    /**
     * Why this app cannot be cloned, or null when it can. [hasLauncher] is
     * resolved by the caller (it needs PackageManager).
     */
    fun blockedReason(
        ownPackage: String,
        pkg: String,
        system: Boolean,
        apkPath: String,
        enabled: Boolean,
        splitCount: Int,
        sizeBytes: Long,
        hasLauncher: Boolean
    ): String? = when {
        pkg == ownPackage ->
            "LinkBin itself can't be cloned — a copy would fight the original over " +
                "your vault and settings. Use LinkBin's own profiles instead."
        pkg in BLOCKED || BLOCKED_PREFIXES.any { pkg.startsWith(it) } ->
            "This is a Google core app. Android and Google services check its signature, " +
                "so a re-signed copy would not sign in or update. LinkBin does not fake " +
                "Google software: use the microG / Aurora route in Step 1, or the " +
                "account switching inside the app itself."
        system && !isUpdatedSystemApp(system, apkPath) ->
            "System apps can't be cloned. They rely on system permissions and " +
                "signatures a copy would not have" +
                (if (splitCount > 0) " (split apps in general are supported now — " +
                    "being part of the system is the blocker here)" else "") +
                ". Alternatives: account switching inside the app, or your phone " +
                "maker's dual-app / secure-folder feature if it offers one. " +
                "Uninstalling updates of a preinstalled app does not turn it into " +
                "a normal app."
        !enabled ->
            "This app is disabled. Enable it first (Settings → Apps), then clone it."
        splitCount > MAX_SPLITS ->
            "This app is installed as a base APK plus $splitCount splits, " +
                "more pieces than LinkBin will clone safely. Nothing was copied."
        sizeBytes > MAX_TOTAL_BYTES ->
            "This app is too large to clone on the phone (over 1.9 GB including " +
                "its splits). Freeing space will not change that limit."
        pkg.length > 220 ->
            "This app's package name is too long to give a clone its own name safely."
        !hasLauncher ->
            "This app has no launcher screen to open, so a clone of it could not " +
                "be used. If it is a companion/plugin for another app, clone the " +
                "main app instead."
        else -> null
    }
}
