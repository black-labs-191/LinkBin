package com.blacklabs.linkbin

import com.blacklabs.linkbin.auth.AuthErrors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthErrorsTest {

    private val pkg = "app.blacklabs.linkbin"

    @Test fun developerErrorNamesCodeAndSha() {
        val msg = AuthErrors.googleMessage(
            statusCode = 10,
            credentialType = "android.credentials.GetCredentialException.TYPE_UNKNOWN",
            rawMessage = "10: ",
            packageName = pkg,
            actualSha1 = AuthErrors.EXPECTED_SHA1
        )
        assertTrue(msg.contains("DEVELOPER_ERROR (10)"))
        assertTrue(msg.contains(pkg))
        assertTrue(msg.contains(AuthErrors.EXPECTED_SHA1))
        assertFalse(msg.startsWith("Sign-in cancelled"))
    }

    @Test fun cancellationAfterPickingAccountHintsAtDeveloperError() {
        val msg = AuthErrors.googleMessage(
            statusCode = 12501,
            credentialType = null,
            rawMessage = null,
            packageName = pkg,
            actualSha1 = AuthErrors.EXPECTED_SHA1
        )
        assertTrue(msg.contains("12501"))
        assertTrue(msg.contains("DEVELOPER_ERROR"))
        assertTrue(msg.contains(AuthErrors.EXPECTED_SHA1))
    }

    @Test fun bareCredentialCancellationIsNotPlainCancelled() {
        val msg = AuthErrors.googleMessage(
            statusCode = null,
            credentialType = "android.credentials.GetCredentialException.TYPE_USER_CANCELED",
            rawMessage = "activity is cancelled by the user.",
            packageName = pkg,
            actualSha1 = AuthErrors.EXPECTED_SHA1
        )
        assertTrue(msg.contains("TYPE_USER_CANCELED"))
        assertTrue(msg.contains("DEVELOPER_ERROR"))
        assertTrue(msg.contains("activity is cancelled by the user."))
    }

    @Test fun networkAndSignInFailedCodes() {
        assertTrue(
            AuthErrors.googleMessage(7, null, null, pkg, null)
                .contains("NETWORK_ERROR (7)")
        )
        assertTrue(
            AuthErrors.googleMessage(12500, null, null, pkg, null)
                .contains("SIGN_IN_FAILED (12500)")
        )
        assertEquals("DEVELOPER_ERROR", AuthErrors.googleStatusName(10))
        assertEquals("SIGN_IN_CANCELLED", AuthErrors.googleStatusName(12501))
    }

    @Test fun firebaseCodesStayVisible() {
        assertEquals(
            "Wrong email or password. [ERROR_INVALID_LOGIN_CREDENTIALS]",
            AuthErrors.firebaseMessage("ERROR_INVALID_LOGIN_CREDENTIALS", "raw")
        )
        assertTrue(
            AuthErrors.firebaseMessage("ERROR_OPERATION_NOT_ALLOWED", "raw")
                .contains("not enabled")
        )
        assertEquals(
            "Something odd [ERROR_CUSTOM]",
            AuthErrors.firebaseMessage("ERROR_CUSTOM", "Something odd")
        )
    }

    @Test fun statusCodeParsing() {
        assertEquals(10, AuthErrors.statusCodeFromMessage("10: "))
        assertEquals(12501, AuthErrors.statusCodeFromMessage("ApiException: 12501"))
        assertEquals(7, AuthErrors.statusCodeFromMessage("statusCode=7 network"))
        assertEquals(10, AuthErrors.statusCodeFromMessage("DEVELOPER_ERROR"))
        assertNull(AuthErrors.statusCodeFromMessage("activity is cancelled by the user."))
        assertNull(AuthErrors.statusCodeFromMessage(null))
    }
}
