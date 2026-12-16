package com.blacklabs.datashelf.auth

import android.app.Activity
import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.OAuthProvider
import com.google.firebase.auth.UserProfileChangeRequest
import kotlinx.coroutines.tasks.await

data class Account(val uid: String, val name: String, val email: String, val photo: String, val provider: String)

enum class SocialProvider(val label: String, val firebaseId: String) {
    GOOGLE("Google", "google.com"),
    FACEBOOK("Facebook", "facebook.com"),
    MICROSOFT("Microsoft", "microsoft.com"),
    GITHUB("GitHub", "github.com"),
    TWITTER("X (Twitter)", "twitter.com"),
    YAHOO("Yahoo", "yahoo.com"),
    APPLE("Apple", "apple.com")
}

/**
 * Wraps Firebase Auth. Everything is guarded so the app still builds and runs
 * (as a local-only app) when app/google-services.json has not been added yet.
 */
class AuthManager(private val app: Application) {

    var account by mutableStateOf<Account?>(null)
        private set

    val configured: Boolean
        get() = try { FirebaseApp.getApps(app).isNotEmpty() } catch (_: Throwable) { false }

    init {
        if (configured) {
            try {
                val auth = FirebaseAuth.getInstance()
                account = auth.currentUser?.toAccount()
                auth.addAuthStateListener { account = it.currentUser?.toAccount() }
            } catch (_: Throwable) { }
        }
    }

    private fun FirebaseUser.toAccount() = Account(
        uid = uid,
        name = displayName?.takeIf { it.isNotBlank() } ?: (email?.substringBefore('@') ?: "LinkBin user"),
        email = email.orEmpty(),
        photo = photoUrl?.toString().orEmpty(),
        provider = providerData.firstOrNull { it.providerId != "firebase" }?.providerId ?: "password"
    )

    private fun auth() = FirebaseAuth.getInstance()

    private fun fail(e: Throwable): Result<Unit> =
        Result.failure(Exception(friendly(e)))

    private fun friendly(e: Throwable): String {
        val m = e.message.orEmpty()
        return when {
            m.contains("password is invalid", true) || m.contains("INVALID_LOGIN", true) || m.contains("credential is incorrect", true) -> "Wrong email or password."
            m.contains("no user record", true) -> "No account with that email. Try Sign up."
            m.contains("already in use", true) -> "That email already has an account. Try Log in."
            m.contains("badly formatted", true) -> "That email address is not valid."
            m.contains("at least 6", true) || m.contains("weak", true) -> "Password must be at least 6 characters."
            m.contains("network", true) -> "No internet connection."
            m.contains("cancel", true) -> "Sign-in cancelled."
            m.isBlank() -> "Sign-in failed."
            else -> m
        }
    }

    suspend fun signInEmail(email: String, password: String): Result<Unit> = try {
        auth().signInWithEmailAndPassword(email.trim(), password).await(); Result.success(Unit)
    } catch (e: Throwable) { fail(e) }

    suspend fun signUpEmail(name: String, email: String, password: String): Result<Unit> = try {
        val r = auth().createUserWithEmailAndPassword(email.trim(), password).await()
        r.user?.updateProfile(UserProfileChangeRequest.Builder().setDisplayName(name.trim()).build())?.await()
        account = auth().currentUser?.toAccount()
        Result.success(Unit)
    } catch (e: Throwable) { fail(e) }

    suspend fun resetPassword(email: String): Result<Unit> = try {
        auth().sendPasswordResetEmail(email.trim()).await(); Result.success(Unit)
    } catch (e: Throwable) { fail(e) }

    suspend fun signInWithGoogle(activity: Activity): Result<Unit> = try {
        val id = app.resources.getIdentifier("default_web_client_id", "string", app.packageName)
        if (id == 0) throw IllegalStateException("Google sign-in is not configured yet (google-services.json).")
        val option = GetSignInWithGoogleOption.Builder(app.getString(id)).build()
        val req = GetCredentialRequest.Builder().addCredentialOption(option).build()
        val cred = CredentialManager.create(activity).getCredential(activity, req).credential
        if (cred is CustomCredential && cred.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
            val g = GoogleIdTokenCredential.createFrom(cred.data)
            auth().signInWithCredential(GoogleAuthProvider.getCredential(g.idToken, null)).await()
            Result.success(Unit)
        } else Result.failure(Exception("Unexpected Google credential."))
    } catch (e: Throwable) { fail(e) }

    /** Facebook, Microsoft, GitHub, X, Yahoo, Apple through Firebase's web sign-in flow. */
    suspend fun signInWithProvider(activity: Activity, p: SocialProvider): Result<Unit> {
        if (p == SocialProvider.GOOGLE) return signInWithGoogle(activity)
        return try {
            val provider = OAuthProvider.newBuilder(p.firebaseId).build()
            val pending = auth().pendingAuthResult
            if (pending != null) pending.await() else auth().startActivityForSignInWithProvider(activity, provider).await()
            Result.success(Unit)
        } catch (e: Throwable) { fail(e) }
    }

    fun signOut() { try { auth().signOut() } catch (_: Throwable) { }; account = null }
}
