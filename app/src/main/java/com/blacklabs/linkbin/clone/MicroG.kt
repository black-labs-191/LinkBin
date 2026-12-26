package com.blacklabs.linkbin.clone

import android.accounts.AccountManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import java.io.ByteArrayInputStream
import java.security.MessageDigest
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate

/**
 * Detection and entry points for microG, the open-source reimplementation of
 * Google Play services, plus the Aurora Store front end.
 *
 * Nothing here pretends to be Google software: microG core installs under the
 * same package name as Play services (com.google.android.gms) and its
 * companion under the Play Store name (com.android.vending), so the two are
 * told apart from Google's builds by the app label and the signing
 * certificate subject, both of which say "microG" on microG builds and
 * "Google" on Google builds. Links go to the projects' own pages.
 */
object MicroG {

    const val CORE_PACKAGE = "com.google.android.gms"
    const val COMPANION_PACKAGE = "com.android.vending"
    const val AURORA_PACKAGE = "com.aurora.store"

    const val DOWNLOAD_URL = "https://microg.org/download.html"
    const val AURORA_URL = "https://auroraoss.com/"
    const val AURORA_FDROID_URL = "https://f-droid.org/packages/com.aurora.store/"

    /** What is actually sitting in a Google package slot on this phone. */
    enum class Kind { MISSING, MICROG, GOOGLE, UNKNOWN }

    data class Component(
        val pkg: String,
        val kind: Kind,
        val label: String,
        val versionName: String,
        /** Short SHA-256 fingerprint of the signing certificate, for display. */
        val signerFingerprint: String
    ) {
        val present: Boolean get() = kind != Kind.MISSING
        val isMicroG: Boolean get() = kind == Kind.MICROG
    }

    data class Status(
        val core: Component,
        val companion: Component,
        val aurora: Component
    ) {
        val hasMicroGCore: Boolean get() = core.isMicroG
        val hasGoogleCore: Boolean get() = core.kind == Kind.GOOGLE
        val hasCompanion: Boolean get() = companion.isMicroG
        val hasAurora: Boolean get() = aurora.present

        /**
         * True when cloned apps have something that can answer Google
         * sign-in / Drive restore requests: microG core, or Google's own
         * Play services that already came with the phone. On a normal
         * (stock) phone Play services is built in and microG cannot be
         * installed over it, so clones simply use Google's services and
         * the Google account(s) already on the phone.
         */
        val hasGoogleServices: Boolean get() = hasMicroGCore || hasGoogleCore

        /** True when there is no Google-services provider at all and microG is worth installing. */
        val needsMicroG: Boolean get() = core.kind == Kind.MISSING
    }

    /**
     * Best-effort count of Google accounts Android lets LinkBin see.
     * Android hides accounts from ordinary apps, so this is normally 0 even
     * when the user is signed in; a positive number is real evidence of a
     * signed-in account, but 0 proves nothing and must never be shown as
     * "not signed in". No account names are read or returned.
     */
    fun visibleGoogleAccountCount(ctx: Context): Int = try {
        AccountManager.get(ctx).getAccountsByType("com.google").size
    } catch (_: Exception) {
        0
    }

    fun status(ctx: Context): Status = Status(
        core = inspect(ctx, CORE_PACKAGE),
        companion = inspect(ctx, COMPANION_PACKAGE),
        aurora = inspect(ctx, AURORA_PACKAGE)
    )

    /**
     * One honest line for the clone dialog: which Google-services provider a
     * clone (single or split set — the set makes no difference here) will
     * talk to for Google sign-in / Drive restore, and the limit that comes
     * with it. A clone has a new package name and LinkBin's signing key, so
     * Google API keys or Firebase projects restricted to the original
     * package + certificate may refuse the clone; that is the app
     * developer's check and is never worked around.
     */
    fun cloneSignInNote(status: Status?): String = when {
        status == null ->
            "Checking Google services for the clone's sign-in…"
        status.hasMicroGCore ->
            "Google sign-in inside the clone goes through microG. Sign in " +
                "there first (Step 2) with the account that holds your backups."
        status.hasGoogleCore ->
            "Google sign-in inside the clone uses this phone's Play services " +
                "and Google account, exactly like the original app. A backup " +
                "only restores with the account (and, for WhatsApp, the number) " +
                "it was saved under."
        status.needsMicroG ->
            "No Google services are installed yet, so Google sign-in and " +
                "Drive restore inside the clone will not work until Step 1 " +
                "(microG) is done. The clone itself can still be made now."
        else ->
            "Something unrecognised is in the Play services slot, so Google " +
                "sign-in inside the clone may or may not work."
    } + " Google API keys restricted to the original app's package and " +
        "signature may refuse the clone."

    private fun inspect(ctx: Context, pkg: String): Component {
        val pm = ctx.packageManager
        val info = try {
            @Suppress("DEPRECATION")
            if (Build.VERSION.SDK_INT >= 28) {
                pm.getPackageInfo(pkg, PackageManager.GET_SIGNING_CERTIFICATES)
            } else {
                pm.getPackageInfo(pkg, PackageManager.GET_SIGNATURES)
            }
        } catch (_: Exception) {
            return Component(pkg, Kind.MISSING, "", "", "")
        }
        val ai = info.applicationInfo
        val label = try {
            ai?.loadLabel(pm)?.toString() ?: ""
        } catch (_: Exception) {
            ""
        }
        val cert = signingCertificate(info)
        val subject = cert?.subjectX500Principal?.name ?: ""
        val fingerprint = cert?.let {
            val digest = MessageDigest.getInstance("SHA-256").digest(it.encoded)
            digest.take(6).joinToString(":") { b -> "%02X".format(b) } + ":…"
        } ?: ""
        val kind = when {
            pkg == AURORA_PACKAGE -> Kind.UNKNOWN // present; not a Google slot
            label.contains("microG", ignoreCase = true) ||
                subject.contains("microG", ignoreCase = true) -> Kind.MICROG
            label.contains("Google", ignoreCase = true) ||
                subject.contains("Google", ignoreCase = true) -> Kind.GOOGLE
            else -> Kind.UNKNOWN
        }
        return Component(pkg, kind, label, info.versionName ?: "", fingerprint)
    }

    private fun signingCertificate(info: android.content.pm.PackageInfo): X509Certificate? {
        val bytes: ByteArray = try {
            if (Build.VERSION.SDK_INT >= 28) {
                info.signingInfo?.apkContentsSigners?.firstOrNull()?.toByteArray() ?: return null
            } else {
                @Suppress("DEPRECATION")
                info.signatures?.firstOrNull()?.toByteArray() ?: return null
            }
        } catch (_: Exception) {
            return null
        }
        return try {
            CertificateFactory.getInstance("X.509")
                .generateCertificate(ByteArrayInputStream(bytes)) as? X509Certificate
        } catch (_: Exception) {
            null
        }
    }

    // ---------- opening things ----------

    private fun openUrl(ctx: Context, url: String): Boolean = try {
        ctx.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        true
    } catch (_: Exception) {
        false
    }

    fun openDownloadPage(ctx: Context): Boolean = openUrl(ctx, DOWNLOAD_URL)

    fun openAuroraPage(ctx: Context): Boolean = openUrl(ctx, AURORA_URL)

    fun openAuroraFdroid(ctx: Context): Boolean = openUrl(ctx, AURORA_FDROID_URL)

    /** Opens the Aurora Store app itself when it is installed. */
    fun openAuroraApp(ctx: Context): Boolean {
        val intent = ctx.packageManager.getLaunchIntentForPackage(AURORA_PACKAGE) ?: return false
        return try {
            ctx.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Opens microG's own settings screen, where the Google account sign-in
     * lives. Tries the known settings activities first, then the app's
     * launcher entry, then Android's app-info page. Returns false when
     * microG core is not installed at all.
     */
    fun openMicroGSettings(ctx: Context): Boolean {
        if (!status(ctx).hasMicroGCore) return false
        val candidates = listOf(
            "org.microg.gms.ui.SettingsActivity",
            "org.microg.gms.ui.MainSettingsActivity",
            "org.microg.gms.ui.AdvancedSettingsActivity"
        )
        for (cls in candidates) {
            try {
                ctx.startActivity(
                    Intent().setComponent(ComponentName(CORE_PACKAGE, cls))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
                return true
            } catch (_: Exception) {
                // try the next known entry point
            }
        }
        ctx.packageManager.getLaunchIntentForPackage(CORE_PACKAGE)?.let { intent ->
            try {
                ctx.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                return true
            } catch (_: Exception) {
            }
        }
        return try {
            ctx.startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$CORE_PACKAGE"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            true
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Goes to Android's "add account" flow filtered to Google accounts. With
     * microG core installed and its account support enabled, the Google
     * account added there is served by microG, and clones that talk to Play
     * services can sign in with it. Returns false when no add-account screen
     * could be opened.
     */
    fun openAddGoogleAccount(ctx: Context): Boolean {
        val attempts = listOf(
            Intent("android.settings.ADD_ACCOUNT_SETTINGS")
                .putExtra(Settings.EXTRA_ACCOUNT_TYPES, arrayOf("com.google")),
            Intent(Settings.ACTION_SYNC_SETTINGS)
        )
        for (intent in attempts) {
            try {
                ctx.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                return true
            } catch (_: Exception) {
                // try the next screen
            }
        }
        return false
    }
}
