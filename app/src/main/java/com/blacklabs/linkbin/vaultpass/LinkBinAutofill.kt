package com.blacklabs.linkbin.vaultpass

import android.app.PendingIntent
import android.app.assist.AssistStructure
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.service.autofill.AutofillService
import android.service.autofill.Dataset
import android.service.autofill.FillCallback
import android.service.autofill.FillRequest
import android.service.autofill.FillResponse
import android.service.autofill.SaveCallback
import android.service.autofill.SaveInfo
import android.service.autofill.SaveRequest
import android.text.InputType
import android.view.View
import android.view.autofill.AutofillId
import android.view.autofill.AutofillManager
import android.view.autofill.AutofillValue
import android.widget.RemoteViews
import androidx.annotation.RequiresApi
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.blacklabs.linkbin.notify.Inbox

/** What we found on a login screen. */
data class LoginFields(val user: AutofillId?, val pass: AutofillId?, val pkg: String, val domain: String, val userValue: String, val passValue: String)

@RequiresApi(26)
object AutofillParse {
    fun parse(s: AssistStructure): LoginFields {
        var user: AutofillId? = null; var pass: AutofillId? = null
        var domain = ""; var uv = ""; var pv = ""
        var lastText: AutofillId? = null; var lastValue = ""
        fun visit(n: AssistStructure.ViewNode) {
            n.webDomain?.let { if (it.isNotBlank()) domain = it }
            val id = n.autofillId
            if (id != null && n.autofillType == View.AUTOFILL_TYPE_TEXT) {
                val hints = (n.autofillHints?.joinToString(" ") ?: "").lowercase()
                val attrs = n.htmlInfo?.attributes?.joinToString(" ") { a -> "${a.first}=${a.second}" } ?: ""
                val words = listOfNotNull(n.idEntry, n.hint, attrs).joinToString(" ").lowercase()
                val t = n.inputType
                val cls = t and InputType.TYPE_MASK_CLASS
                val v = t and InputType.TYPE_MASK_VARIATION
                val isPass = hints.contains("password") || words.contains("type=password") || words.contains("password") || words.contains("passwd") ||
                    (cls == InputType.TYPE_CLASS_TEXT && (v == InputType.TYPE_TEXT_VARIATION_PASSWORD || v == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD || v == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD)) ||
                    (cls == InputType.TYPE_CLASS_NUMBER && v == InputType.TYPE_NUMBER_VARIATION_PASSWORD)
                val isUser = !isPass && (hints.contains("username") || hints.contains("email") || hints.contains("phone") ||
                    v == InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS || v == InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS ||
                    listOf("user", "email", "login", "account", "phone", "mail", "identifier").any { words.contains(it) })
                val value = n.autofillValue?.takeIf { it.isText }?.textValue?.toString() ?: ""
                when {
                    isPass && pass == null -> { pass = id; pv = value; if (user == null && lastText != null) { user = lastText; uv = lastValue } }
                    isUser && user == null -> { user = id; uv = value }
                    !isPass -> { lastText = id; lastValue = value }
                }
            }
            for (i in 0 until n.childCount) visit(n.getChildAt(i))
        }
        for (i in 0 until s.windowNodeCount) visit(s.getWindowNodeAt(i).rootViewNode)
        return LoginFields(user, pass, s.activityComponent?.packageName ?: "", domain.removePrefix("www."), uv, pv)
    }

    fun matches(ctx: Context, f: LoginFields): List<PassItem> {
        val dom = f.domain.lowercase()
        val skip = setOf("com", "android", "app", "apps", "mobile", "google", "org", "net", "www", "lite", "free")
        val parts = f.pkg.lowercase().split('.').filter { it.length > 3 && it !in skip }
        return PassVault.load(ctx).filter { it.password.isNotBlank() || it.username.isNotBlank() }.filter { p ->
            val h = p.host.lowercase()
            (p.app.isNotBlank() && p.app.equals(f.pkg, true)) ||
                (dom.isNotBlank() && h.isNotBlank() && (dom == h || dom.endsWith(".$h") || h.endsWith(".$dom"))) ||
                (dom.isBlank() && h.isNotBlank() && parts.any { h.startsWith("$it.") || h.contains(".$it.") })
        }
    }

    fun row(ctx: Context, text: String) = RemoteViews(ctx.packageName, android.R.layout.simple_list_item_1).apply { setTextViewText(android.R.id.text1, text) }
}

/** Fills saved logins into other apps and websites, and offers to save new ones. */
@RequiresApi(26)
open class LinkBinAutofill : AutofillService() {
    override fun onFillRequest(request: FillRequest, cancellationSignal: CancellationSignal, callback: FillCallback) {
        val s = request.fillContexts.lastOrNull()?.structure
        if (s == null) { callback.onSuccess(null); return }
        val f = AutofillParse.parse(s)
        if ((f.pass == null && f.user == null) || f.pkg == packageName) { callback.onSuccess(null); return }
        val b = FillResponse.Builder()
        var any = false
        AutofillParse.matches(this, f).take(6).forEach { item ->
            val intent = Intent(this, AutofillAuthActivity::class.java).putExtra("id", item.id).putExtra("user", f.user).putExtra("pass", f.pass)
            val flags = PendingIntent.FLAG_CANCEL_CURRENT or (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
            val pi = PendingIntent.getActivity(this, item.id.hashCode(), intent, flags)
            val d = Dataset.Builder(AutofillParse.row(this, "🔑 LinkBin · ${item.title}" + if (item.username.isNotBlank()) " · ${item.username}" else ""))
            f.user?.let { d.setValue(it, null) }
            f.pass?.let { d.setValue(it, null) }
            d.setAuthentication(pi.intentSender)
            b.addDataset(d.build()); any = true
        }
        val ids = listOfNotNull(f.user, f.pass).toTypedArray()
        if (f.pass != null) {
            val type = SaveInfo.SAVE_DATA_TYPE_PASSWORD or (if (f.user != null) SaveInfo.SAVE_DATA_TYPE_USERNAME else 0)
            b.setSaveInfo(SaveInfo.Builder(type, ids).build())
        } else if (!any) { callback.onSuccess(null); return }
        try { callback.onSuccess(b.build()) } catch (e: Exception) { callback.onSuccess(null) }
    }

    override fun onSaveRequest(request: SaveRequest, callback: SaveCallback) {
        val s = request.fillContexts.lastOrNull()?.structure
        if (s == null) { callback.onSuccess(); return }
        val f = AutofillParse.parse(s)
        if (f.passValue.isBlank()) { callback.onSuccess(); return }
        val items = PassVault.load(this)
        val label = if (f.domain.isNotBlank()) f.domain else try { packageManager.getApplicationLabel(packageManager.getApplicationInfo(f.pkg, 0)).toString() } catch (e: Exception) { f.pkg }
        val old = items.firstOrNull { it.username == f.userValue && ((f.domain.isNotBlank() && it.host == f.domain) || (f.domain.isBlank() && it.app == f.pkg)) }
        val item = old?.copy(password = f.passValue, updated = System.currentTimeMillis()) ?: PassItem(
            id = "p" + System.nanoTime(), title = label, username = f.userValue, password = f.passValue,
            url = if (f.domain.isNotBlank()) "https://${f.domain}" else "", app = if (f.domain.isBlank()) f.pkg else "", folder = "Saved by autofill"
        )
        PassVault.save(this, items.filter { it.id != item.id } + item)
        Inbox.add(this, "passwords", if (old != null) "Password updated" else "Password saved", "$label · ${f.userValue}", "page:PASSWORDS")
        callback.onSuccess()
    }
}

/** Asks for fingerprint / screen lock, then hands the chosen login to the other app. */
@RequiresApi(26)
class AutofillAuthActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val id = intent.getStringExtra("id")
        @Suppress("DEPRECATION") val user = intent.getParcelableExtra<AutofillId>("user")
        @Suppress("DEPRECATION") val pass = intent.getParcelableExtra<AutofillId>("pass")
        if (id == null) { finish(); return }
        fun deliver() {
            val item = PassVault.load(this).firstOrNull { it.id == id }
            if (item == null) { setResult(RESULT_CANCELED); finish(); return }
            val d = Dataset.Builder(AutofillParse.row(this, item.title))
            user?.let { d.setValue(it, AutofillValue.forText(item.username)) }
            pass?.let { d.setValue(it, AutofillValue.forText(item.password)) }
            setResult(RESULT_OK, Intent().putExtra(AutofillManager.EXTRA_AUTHENTICATION_RESULT, d.build()))
            finish()
        }
        val auth = if (Build.VERSION.SDK_INT >= 30) BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL else BiometricManager.Authenticators.BIOMETRIC_WEAK
        if (BiometricManager.from(this).canAuthenticate(auth) != BiometricManager.BIOMETRIC_SUCCESS) { deliver(); return }
        val info = BiometricPrompt.PromptInfo.Builder().setTitle("Fill with LinkBin").setSubtitle("Unlock to use your saved password").setAllowedAuthenticators(auth)
            .apply { if (Build.VERSION.SDK_INT < 30) setNegativeButtonText("Cancel") }.build()
        BiometricPrompt(this, ContextCompat.getMainExecutor(this), object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = deliver()
            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) { setResult(RESULT_CANCELED); finish() }
        }).authenticate(info)
    }
}
