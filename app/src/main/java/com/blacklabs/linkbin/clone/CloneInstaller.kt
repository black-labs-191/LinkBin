package com.blacklabs.linkbin.clone

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageInstaller
import android.os.Build
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.UUID

/**
 * Installs one built clone (merged single APK, split set, or single-APK
 * clone) in its own PackageInstaller session and reports Android's result
 * EXACTLY: numeric EXTRA_STATUS, the verbatim EXTRA_STATUS_MESSAGE and
 * EXTRA_PACKAGE_NAME. The shared install queue maps failures to friendly
 * text and discards the raw code/message, which left on-device split-clone
 * failures undiagnosable; clone installs therefore do not go through it.
 *
 * The session result is delivered to a dynamically registered,
 * not-exported receiver through a package-scoped action unique to this
 * install (the PendingIntent is created by LinkBin, so Android delivers
 * it back to LinkBin). STATUS_PENDING_USER_ACTION launches Android's
 * confirmation window and keeps waiting; the wait is generous because a
 * person has to tap Install. If the process dies while waiting, the clone
 * record is already saved and the clone can be installed from My Clones.
 *
 * Clone installs are serialised with a mutex so two clone confirmations
 * never stack; a clone install can still overlap an unrelated install
 * from the install queue, which Android itself serialises.
 */
internal object CloneInstaller {

    /** Android's verbatim answer for one install session. */
    data class Result(
        /** PackageInstaller EXTRA_STATUS, or null when the session itself failed. */
        val status: Int?,
        /** Verbatim EXTRA_STATUS_MESSAGE (or the session exception), never truncated. */
        val rawMessage: String?,
        /** EXTRA_PACKAGE_NAME Android reported, when present. */
        val packageName: String?
    ) {
        val succeeded: Boolean get() = status == InstallResultText.STATUS_SUCCESS
        fun exactText(): String = InstallResultText.exact(status, rawMessage, packageName)
    }

    private val installMutex = Mutex()

    /**
     * Writes [files] (display name to file) into one session and commits
     * it once, so a split set still installs atomically. [onWaiting] is
     * called when Android's confirmation window is shown.
     */
    suspend fun install(
        ctx: Context,
        files: List<Pair<String, File>>,
        clonePackage: String,
        onWaiting: () -> Unit = {}
    ): Result = installMutex.withLock {
        val appCtx = ctx.applicationContext
        val action = "app.blacklabs.linkbin.CLONE_INSTALL." + UUID.randomUUID().toString()
        val done = CompletableDeferred<Result>()
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                val status = intent.getIntExtra(
                    PackageInstaller.EXTRA_STATUS, InstallResultText.STATUS_FAILURE
                )
                if (status == InstallResultText.STATUS_PENDING_USER_ACTION) {
                    @Suppress("DEPRECATION")
                    val confirm: Intent? = if (Build.VERSION.SDK_INT >= 33) {
                        intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                    } else {
                        intent.getParcelableExtra(Intent.EXTRA_INTENT)
                    }
                    if (confirm == null) {
                        done.complete(
                            Result(
                                InstallResultText.STATUS_FAILURE,
                                "Android asked for user confirmation " +
                                    "(STATUS_PENDING_USER_ACTION) but sent no " +
                                    "confirmation window.",
                                clonePackage
                            )
                        )
                    } else {
                        onWaiting()
                        try {
                            appCtx.startActivity(
                                confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        } catch (e: Exception) {
                            done.complete(
                                Result(
                                    null,
                                    "Could not open Android's install confirmation: " +
                                        "${e.javaClass.simpleName}: ${e.message}",
                                    clonePackage
                                )
                            )
                        }
                    }
                    return
                }
                done.complete(
                    Result(
                        status = status,
                        rawMessage = intent.getStringExtra(
                            PackageInstaller.EXTRA_STATUS_MESSAGE
                        ),
                        packageName = intent.getStringExtra(
                            PackageInstaller.EXTRA_PACKAGE_NAME
                        ) ?: clonePackage
                    )
                )
            }
        }
        val filter = IntentFilter(action)
        if (Build.VERSION.SDK_INT >= 33) {
            appCtx.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            appCtx.registerReceiver(receiver, filter)
        }
        var sessionId = -1
        try {
            val writeError = withContext(Dispatchers.IO) {
                try {
                    val installer = appCtx.packageManager.packageInstaller
                    val params = PackageInstaller.SessionParams(
                        PackageInstaller.SessionParams.MODE_FULL_INSTALL
                    )
                    if (Build.VERSION.SDK_INT >= 26) {
                        params.setAppPackageName(clonePackage)
                    }
                    val total = files.sumOf { it.second.length() }
                    if (total > 0) params.setSize(total)
                    if (Build.VERSION.SDK_INT >= 31) {
                        // Updates of clones LinkBin installed may skip the
                        // prompt; a first install still asks, as it should.
                        params.setRequireUserAction(
                            PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED
                        )
                    }
                    sessionId = installer.createSession(params)
                    val session = installer.openSession(sessionId)
                    try {
                        // Session entry names are partN.apk; the display
                        // names only matter for reporting.
                        for ((index, pair) in files.withIndex()) {
                            val file = pair.second
                            session.openWrite(
                                "part$index.apk", 0, file.length()
                            ).use { output ->
                                file.inputStream().use { input ->
                                    input.copyTo(output, 256 * 1024)
                                }
                                session.fsync(output)
                            }
                        }
                        val intent = Intent(action).setPackage(appCtx.packageName)
                        val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                            if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0
                        val pending = PendingIntent.getBroadcast(
                            appCtx, sessionId, intent, flags
                        )
                        session.commit(pending.intentSender)
                    } catch (e: Exception) {
                        try { session.abandon() } catch (_: Exception) { }
                        throw e
                    } finally {
                        try { session.close() } catch (_: Exception) { }
                    }
                    null
                } catch (e: Exception) {
                    e
                }
            }
            if (writeError != null) {
                return@withLock Result(
                    status = null,
                    rawMessage = "Install session failed before Android answered: " +
                        "${writeError.javaClass.simpleName}: ${writeError.message}",
                    packageName = clonePackage
                )
            }
            // Generous: the person has to read and tap the system dialog.
            withTimeoutOrNull(12 * 60_000L) { done.await() } ?: run {
                if (sessionId >= 0) {
                    try {
                        appCtx.packageManager.packageInstaller.abandonSession(sessionId)
                    } catch (_: Exception) { }
                }
                Result(
                    status = null,
                    rawMessage = "Android's installer did not report back within " +
                        "12 minutes, so the session was abandoned. If a system " +
                        "install window is still open, finish or cancel it, then " +
                        "install the clone from My Clones.",
                    packageName = clonePackage
                )
            }
        } finally {
            try { appCtx.unregisterReceiver(receiver) } catch (_: Exception) { }
        }
    }
}
