package com.blacklabs.linkbin.auth

/**
 * Pure error mapping for sign-in failures, kept free of Android types so it
 * can be unit tested. The rule that matters: never relabel a failure as
 * "cancelled" unless the platform actually reported a cancellation code,
 * and always keep the real code in the message the user sees. Credential
 * Manager is known to surface a Google DEVELOPER_ERROR (the signing
 * certificate is not registered for the package) as a cancellation, which
 * is why a bare cancellation after picking an account carries the
 * registration hint instead of a plain "cancelled".
 */
internal object AuthErrors {

    /** SHA-1 of the key this build is expected to be signed with. */
    const val EXPECTED_SHA1 = "72:74:AC:45:22:F3:6A:B7:2A:C6:39:72:CB:17:F4:F9:7B:24:61:DE"

    /** Google Sign-In / Play services status codes worth naming. */
    fun googleStatusName(code: Int): String = when (code) {
        0 -> "SUCCESS"
        1 -> "RESULT_CANCELED"
        2 -> "SERVICE_VERSION_UPDATE_REQUIRED"
        3 -> "SERVICE_DISABLED"
        4 -> "SIGN_IN_REQUIRED"
        5 -> "INVALID_ACCOUNT"
        6 -> "RESOLUTION_REQUIRED"
        7 -> "NETWORK_ERROR"
        8 -> "INTERNAL_ERROR"
        10 -> "DEVELOPER_ERROR"
        13 -> "ERROR"
        14 -> "INTERRUPTED"
        15 -> "TIMEOUT"
        16 -> "CANCELED"
        17 -> "API_NOT_CONNECTED"
        18 -> "DEAD_OBJECT"
        20 -> "REMOTE_EXCEPTION"
        21 -> "CONNECTION_SUSPENDED_DURING_CALL"
        22 -> "RECONNECTION_TIMED_OUT_DURING_UPDATE"
        12500 -> "SIGN_IN_FAILED"
        12501 -> "SIGN_IN_CANCELLED"
        12502 -> "SIGN_IN_CURRENTLY_IN_PROGRESS"
        else -> "STATUS_$code"
    }

    /**
     * Message for a Google sign-in failure. [statusCode] is the Play
     * services ApiException code when one could be recovered from the
     * exception chain; [credentialType] is the Credential Manager exception
     * type when that is all the platform gave us; [rawMessage] is the
     * platform's own message, kept verbatim at the end.
     */
    fun googleMessage(
        statusCode: Int?,
        credentialType: String?,
        rawMessage: String?,
        packageName: String,
        actualSha1: String?
    ): String {
        val raw = rawMessage?.trim()?.takeIf { it.isNotEmpty() }
        val shaLine = "Package $packageName, signing SHA-1 " +
            (actualSha1 ?: "unknown") +
            (if (actualSha1 != null && !actualSha1.equals(EXPECTED_SHA1, true)) {
                " (this build was expected to be signed with $EXPECTED_SHA1)"
            } else {
                ""
            }) + "."
        fun withRaw(base: String): String =
            if (raw == null || base.contains(raw)) base else "$base Platform said: $raw"
        return when (statusCode) {
            10 -> withRaw(
                "Google sign-in failed: DEVELOPER_ERROR (10). Google does not " +
                    "recognise this build's signing certificate for $packageName. " +
                    "Register the SHA-1 below in Firebase Console (Project settings " +
                    "→ Your apps → Android app → Add fingerprint), enable Google " +
                    "under Authentication → Sign-in method, then download a fresh " +
                    "google-services.json and rebuild. $shaLine"
            )
            12501, 1, 16 -> withRaw(
                "Google sign-in was cancelled (code $statusCode " +
                    "${googleStatusName(statusCode)}). If you did pick an account " +
                    "and it still says cancelled, Google is usually hiding a " +
                    "DEVELOPER_ERROR (10): the signing SHA-1 is not registered " +
                    "for this package in Firebase Console. $shaLine"
            )
            7 -> withRaw(
                "Google sign-in failed: NETWORK_ERROR (7). Check the internet " +
                    "connection and try again."
            )
            12500 -> withRaw(
                "Google sign-in failed: SIGN_IN_FAILED (12500). This is often " +
                    "the same unregistered-certificate problem as DEVELOPER_ERROR " +
                    "(10), or Google sign-in is not enabled in Firebase Console " +
                    "(Authentication → Sign-in method → Google). $shaLine"
            )
            12502 -> withRaw(
                "Google sign-in is already in progress (12502). Wait for the " +
                    "account chooser to finish, then try again."
            )
            4 -> withRaw(
                "Google sign-in failed: SIGN_IN_REQUIRED (4). No Google account " +
                    "is signed in on this phone, or Play services needs you to " +
                    "sign in again in Android Settings."
            )
            2, 3, 17 -> withRaw(
                "Google sign-in failed: ${googleStatusName(statusCode)} " +
                    "($statusCode). Update or enable Google Play services, then " +
                    "try again."
            )
            null -> when {
                credentialType?.contains("CANCEL", true) == true -> withRaw(
                    "Google sign-in was cancelled by the account chooser " +
                        "($credentialType, no status code reported). If you did " +
                        "pick an account, this is usually a hidden DEVELOPER_ERROR " +
                        "(10): the signing SHA-1 is not registered for this " +
                        "package in Firebase Console. $shaLine"
                )
                credentialType?.contains("NO_CREDENTIAL", true) == true ||
                    credentialType?.contains("NoCredential", true) == true -> withRaw(
                    "No Google account was available to sign in with " +
                        "($credentialType). Add a Google account in Android " +
                        "Settings, then try again."
                )
                credentialType != null -> withRaw(
                    "Google sign-in failed ($credentialType). $shaLine"
                )
                else -> withRaw("Google sign-in failed. $shaLine")
            }
            else -> withRaw(
                "Google sign-in failed: ${googleStatusName(statusCode)} " +
                    "($statusCode). $shaLine"
            )
        }
    }

    /** Message for a Firebase Auth failure, keeping its error code visible. */
    fun firebaseMessage(errorCode: String?, rawMessage: String?): String {
        val raw = rawMessage?.trim()?.takeIf { it.isNotEmpty() }
        val friendly = when (errorCode) {
            "ERROR_INVALID_EMAIL" -> "That email address is not valid."
            "ERROR_WRONG_PASSWORD", "ERROR_INVALID_CREDENTIAL",
            "ERROR_INVALID_LOGIN_CREDENTIALS" -> "Wrong email or password."
            "ERROR_USER_NOT_FOUND" -> "No account with that email. Try Sign up."
            "ERROR_EMAIL_ALREADY_IN_USE" ->
                "That email already has an account. Try Log in."
            "ERROR_WEAK_PASSWORD" -> "Password must be at least 6 characters."
            "ERROR_USER_DISABLED" ->
                "This account has been disabled. Contact the developer."
            "ERROR_TOO_MANY_REQUESTS" ->
                "Too many attempts. Wait a few minutes, then try again."
            "ERROR_NETWORK_REQUEST_FAILED" -> "No internet connection."
            "ERROR_OPERATION_NOT_ALLOWED" ->
                "This sign-in method is not enabled for LinkBin yet " +
                    "(Firebase Console → Authentication → Sign-in method)."
            "ERROR_ACCOUNT_EXISTS_WITH_DIFFERENT_CREDENTIAL" ->
                "An account already exists with this email using a different " +
                    "sign-in method. Log in with that method first."
            "ERROR_CREDENTIAL_ALREADY_IN_USE" ->
                "That credential is already linked to another account."
            "ERROR_REQUIRES_RECENT_LOGIN" ->
                "For security, log in again before doing that."
            "ERROR_INVALID_CUSTOM_TOKEN", "ERROR_CUSTOM_TOKEN_MISMATCH" ->
                "The sign-in token was rejected by the server."
            else -> null
        }
        return when {
            friendly != null && errorCode != null -> "$friendly [$errorCode]"
            friendly != null -> friendly
            errorCode != null && raw != null -> "$raw [$errorCode]"
            errorCode != null -> "Sign-in failed. [$errorCode]"
            raw != null -> raw
            else -> "Sign-in failed."
        }
    }

    /** Pulls a Play services status code out of a platform message, if present. */
    fun statusCodeFromMessage(message: String?): Int? {
        if (message.isNullOrBlank()) return null
        // Shapes seen in the wild: "10: ...", "[10]", "statusCode=10",
        // "ApiException: 10", "DEVELOPER_ERROR" with no number.
        Regex("""(?i)(?:status_?code|apiexception|error)\D{0,3}(\d{1,5})\b""")
            .find(message)?.groupValues?.get(1)?.toIntOrNull()?.let { return it }
        Regex("""^\s*\[?(\d{1,5})\]?\s*[:\-]""")
            .find(message)?.groupValues?.get(1)?.toIntOrNull()?.let { return it }
        return when {
            message.contains("DEVELOPER_ERROR", true) -> 10
            message.contains("SIGN_IN_CANCELLED", true) ||
                message.contains("SIGN_IN_CANCELED", true) -> 12501
            message.contains("SIGN_IN_FAILED", true) -> 12500
            message.contains("NETWORK_ERROR", true) -> 7
            else -> null
        }
    }
}
