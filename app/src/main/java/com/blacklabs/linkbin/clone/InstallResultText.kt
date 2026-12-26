package com.blacklabs.linkbin.clone

/**
 * Exact PackageInstaller result reporting for clone installs.
 *
 * The shared install queue maps a failure to a friendly title/detail/fix
 * and drops Android's raw status code and status message, which made
 * on-device clone failures (WhatsApp split set) impossible to diagnose
 * from what the user saw. Clone installs therefore run their own
 * PackageInstaller session (see CloneInstaller) and surface the result
 * verbatim: the numeric EXTRA_STATUS, its STATUS_* name, and the exact
 * EXTRA_STATUS_MESSAGE Android sent (which usually carries the
 * INSTALL_FAILED_* code), plus a short plain-language hint. Nothing is
 * truncated or paraphrased in the exact block.
 *
 * Pure JVM: status values are the PackageInstaller constants (verified
 * against android.jar), kept as literals so this can be unit tested.
 */
internal object InstallResultText {

    // android.content.pm.PackageInstaller status constants.
    const val STATUS_SUCCESS = 0
    const val STATUS_FAILURE = 1
    const val STATUS_FAILURE_BLOCKED = 2
    const val STATUS_FAILURE_ABORTED = 3
    const val STATUS_FAILURE_INVALID = 4
    const val STATUS_FAILURE_CONFLICT = 5
    const val STATUS_FAILURE_STORAGE = 6
    const val STATUS_FAILURE_INCOMPATIBLE = 7
    const val STATUS_FAILURE_TIMEOUT = 8
    const val STATUS_PENDING_USER_ACTION = -1

    fun statusName(status: Int): String = when (status) {
        STATUS_SUCCESS -> "STATUS_SUCCESS"
        STATUS_FAILURE -> "STATUS_FAILURE"
        STATUS_FAILURE_BLOCKED -> "STATUS_FAILURE_BLOCKED"
        STATUS_FAILURE_ABORTED -> "STATUS_FAILURE_ABORTED"
        STATUS_FAILURE_INVALID -> "STATUS_FAILURE_INVALID"
        STATUS_FAILURE_CONFLICT -> "STATUS_FAILURE_CONFLICT"
        STATUS_FAILURE_STORAGE -> "STATUS_FAILURE_STORAGE"
        STATUS_FAILURE_INCOMPATIBLE -> "STATUS_FAILURE_INCOMPATIBLE"
        STATUS_FAILURE_TIMEOUT -> "STATUS_FAILURE_TIMEOUT"
        STATUS_PENDING_USER_ACTION -> "STATUS_PENDING_USER_ACTION"
        else -> "STATUS_UNKNOWN"
    }

    /** The INSTALL_FAILED_* / INSTALL_PARSE_FAILED_* code inside Android's message, if any. */
    fun installCode(rawMessage: String?): String? =
        rawMessage?.let {
            Regex("INSTALL_[A-Z0-9_]+").find(it)?.value
        }

    /**
     * Verbatim result block, e.g.:
     * "Android result: status 4 (STATUS_FAILURE_INVALID) · message:
     * INSTALL_FAILED_MISSING_SPLIT: Missing split for ...".
     * A missing message is stated, never invented.
     */
    fun exact(status: Int?, rawMessage: String?, packageName: String? = null): String {
        val statusPart = if (status == null) {
            "Android result: no status (the install session itself failed)"
        } else {
            "Android result: status $status (${statusName(status)})"
        }
        val messagePart = if (rawMessage.isNullOrBlank()) {
            "message: (Android sent no status message)"
        } else {
            "message: $rawMessage"
        }
        val packagePart = if (packageName.isNullOrBlank()) {
            ""
        } else {
            " · package: $packageName"
        }
        return "$statusPart · $messagePart$packagePart"
    }

    /** Short plain-language hint for a status/code; null when nothing useful to add. */
    fun hint(status: Int?, rawMessage: String?): String? {
        val code = installCode(rawMessage)
        return when {
            code == "INSTALL_FAILED_MISSING_SPLIT" ->
                "Android still expects a split this install did not include."
            code == "INSTALL_FAILED_CONFLICTING_PROVIDER" ->
                "Another installed app already owns a provider authority this " +
                    "clone declares; uninstalling that app (often an older clone) " +
                    "frees it."
            code == "INSTALL_FAILED_UPDATE_INCOMPATIBLE" ||
                code == "INSTALL_FAILED_VERSION_DOWNGRADE" ->
                "An installed copy with this package name was signed with a " +
                    "different key or is newer; uninstall it first (its data " +
                    "is removed), then install the clone."
            code == "INSTALL_FAILED_NO_MATCHING_ABIS" ->
                "The native libraries in this clone do not match this phone's " +
                    "processor."
            code?.startsWith("INSTALL_PARSE_FAILED") == true ->
                "Android could not parse the built APK; the merge may have " +
                    "produced something this Android version rejects."
            status == STATUS_FAILURE_ABORTED ->
                "The install was cancelled before it finished."
            status == STATUS_FAILURE_BLOCKED ->
                "Android or a device policy blocked the install; check " +
                    "Settings for install restrictions."
            status == STATUS_FAILURE_STORAGE ->
                "There is not enough free space to install the clone."
            status == STATUS_FAILURE_CONFLICT ->
                "The clone conflicts with an app already on the phone, most " +
                    "often a different signing key for the same package name."
            status == STATUS_FAILURE_INCOMPATIBLE ->
                "Android says this clone is not compatible with this device."
            status == STATUS_FAILURE_INVALID ->
                "Android rejected the package as invalid."
            else -> null
        }
    }

    /**
     * Whether retrying as the multi-split set could plausibly succeed after
     * a merged-APK install failed with this result. User cancellation,
     * policy blocks and storage failures would fail the same way, so no
     * second confirmation prompt is shown for those.
     */
    fun splitSetFallbackWorthTrying(status: Int?): Boolean = when (status) {
        null -> true // session-level failure: the set path may still work
        STATUS_SUCCESS, STATUS_PENDING_USER_ACTION -> false
        STATUS_FAILURE_ABORTED, STATUS_FAILURE_BLOCKED, STATUS_FAILURE_STORAGE -> false
        else -> true
    }
}
