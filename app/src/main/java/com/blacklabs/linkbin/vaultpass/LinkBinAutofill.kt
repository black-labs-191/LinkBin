package com.blacklabs.linkbin.vaultpass

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.app.assist.AssistStructure
import android.content.Context
import android.content.Intent
import android.graphics.Color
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
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.View
import android.view.autofill.AutofillId
import android.view.autofill.AutofillManager
import android.view.autofill.AutofillValue
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.RemoteViews
import android.widget.TextView
import androidx.annotation.RequiresApi
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.blacklabs.linkbin.notify.Inbox

/** What we found on a login screen. */
data class LoginFields(
    val user: AutofillId?, val pass: AutofillId?, val otp: AutofillId?,
    val pkg: String, val domain: String, val userValue: String, val passValue: String
)

@RequiresApi(26)
object AutofillParse {

    private data class Field(val id: AutofillId, val value: String, val index: Int, val kind: String, val score: Int)

    /**
     * Walks the assist structure and scores every text field as username / password /
     * one-time-code using autofill hints, HTML attributes, input type and field names,
     * then keeps the best of each. A plain text field right before the password field
     * is taken as the username when nothing is labelled (common in custom login UIs).
     */
    fun parse(s: AssistStructure): LoginFields {
        var domain = ""
        val fields = ArrayList<Field>()
        var index = 0
        fun visit(n: AssistStructure.ViewNode) {
            n.webDomain?.takeIf { it.isNotBlank() }?.let { if (domain.isBlank()) domain = it }
            val id = n.autofillId
            if (id != null && n.autofillType == View.AUTOFILL_TYPE_TEXT) {
                val hints = (n.autofillHints?.toList() ?: emptyList()).map { it.lowercase() }
                val hintText = hints.joinToString(" ")
                val attrs = n.htmlInfo?.attributes?.associate { it.first.lowercase() to it.second.lowercase() } ?: emptyMap()
                val words = listOfNotNull(n.idEntry, n.hint, attrs["name"], attrs["id"], attrs["placeholder"], attrs["autocomplete"])
                    .joinToString(" ").lowercase()
                val t = n.inputType
                val cls = t and InputType.TYPE_MASK_CLASS
                val v = t and InputType.TYPE_MASK_VARIATION
                val value = n.autofillValue?.takeIf { it.isText }?.textValue?.toString() ?: ""
                val notLogin = hints.any { it.startsWith("credit-card") || it.startsWith("postal") || it == "name" || it.startsWith("address") } ||
                    words.contains("search") || words.contains("promo") || words.contains("coupon")
                val isOtp = hintText.contains("one-time-code") || hintText.contains("sms-otp") ||
                    listOf("otp", "one-time", "onetime", "verification code", "2fa", "totp", "authenticator").any { words.contains(it) }
                val passScore = when {
                    notLogin || isOtp -> 0
                    hintText.contains("current-password") -> 100
                    hintText.contains("password") && !hintText.contains("new-password") -> 95
                    attrs["type"] == "password" -> 90
                    cls == InputType.TYPE_CLASS_TEXT && (v == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
                        v == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD || v == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD) -> 90
                    cls == InputType.TYPE_CLASS_NUMBER && v == InputType.TYPE_NUMBER_VARIATION_PASSWORD -> 90
                    hintText.contains("new-password") -> 70
                    listOf("password", "passwd", "pwd").any { words.contains(it) } -> 60
                    else -> 0
                } - if (listOf("confirm", "repeat", "again").any { words.contains(it) }) 35 else 0
                val userScore = when {
                    notLogin || isOtp || passScore > 0 -> 0
                    hintText.contains("username") -> 100
                    hintText.contains("email") -> 90
                    attrs["autocomplete"] == "username" || attrs["autocomplete"] == "email" -> 90
                    attrs["type"] == "email" -> 85
                    v == InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS || v == InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS -> 80
                    hintText.contains("phone") -> 70
                    listOf("username", "user_name", "userid", "user_id").any { words.contains(it) } -> 75
                    listOf("email", "e-mail", "mail").any { words.contains(it) } -> 70
                    listOf("login", "account", "identifier", "phone", "mobile").any { words.contains(it) } -> 60
                    words.contains("user") -> 55
                    else -> 0
                }
                val (kind, score) = when {
                    isOtp && !notLogin -> "otp" to 80
                    passScore > 0 -> "pass" to passScore
                    userScore > 0 -> "user" to userScore
                    else -> "text" to 0
                }
                fields.add(Field(id, value, index++, kind, score))
            }
            for (i in 0 until n.childCount) visit(n.getChildAt(i))
        }
        for (i in 0 until s.windowNodeCount) visit(s.getWindowNodeAt(i).rootViewNode)

        fun best(kind: String) = fields.filter { it.kind == kind }.maxWithOrNull(compareBy<Field> { it.score }.thenBy { -it.index })
        val pass = best("pass")
        var user = best("user")
        if (user == null && pass != null) {
            // Unlabelled username box sitting just above the password box.
            user = fields.filter { it.kind == "text" && it.index < pass.index }.maxByOrNull { it.index }
        }
        val otp = best("otp")
        return LoginFields(
            user?.id, pass?.id, otp?.id,
            s.activityComponent?.packageName ?: "",
            domain.lowercase().removePrefix("www."),
            user?.value ?: "", pass?.value ?: ""
        )
    }

    private val BROWSERS = setOf(
        "com.android.chrome", "org.mozilla.firefox", "org.mozilla.firefox_beta", "com.sec.android.app.sbrowser",
        "com.opera.browser", "com.opera.mini.native", "com.brave.browser", "com.microsoft.emmx",
        "com.duckduckgo.mobile.android", "com.vivaldi.browser", "org.chromium.chrome", "com.google.android.apps.chrome"
    )

    /** Vault entries that fit this screen, best match first. */
    fun matches(ctx: Context, f: LoginFields): List<PassItem> {
        if (f.domain.isBlank() && f.pkg.lowercase() in BROWSERS) return emptyList() // browser, but no site reported
        return PassVault.load(ctx)
            .filter { (f.pass != null && it.password.isNotBlank()) || (f.user != null && it.username.isNotBlank()) || (f.otp != null && it.totp.isNotBlank()) }
            .map { it to PassGroups.matchScore(it, f.domain, f.pkg) }
            .filter { it.second > 0 }
            .sortedWith(compareByDescending<Pair<PassItem, Int>> { it.second }
                .thenByDescending { it.first.favorite }.thenByDescending { it.first.updated })
            .map { it.first }
    }

    /** Two-line suggestion row: site/group name over the username. */
    fun row(ctx: Context, title: String, subtitle: String = ""): RemoteViews =
        if (subtitle.isBlank()) RemoteViews(ctx.packageName, android.R.layout.simple_list_item_1).apply {
            setTextViewText(android.R.id.text1, title)
        } else RemoteViews(ctx.packageName, android.R.layout.simple_list_item_2).apply {
            setTextViewText(android.R.id.text1, title)
            setTextViewText(android.R.id.text2, subtitle)
        }
}


/**
 * Fills saved logins into other apps and websites, and offers to save new ones.
 * Suggestions never contain the password itself: tapping one opens
 * [AutofillAuthActivity], which checks fingerprint/PIN before handing anything over.
 * Note some apps and sites block autofill or hide their fields from Android entirely;
 * for those, the picker dataset below still lets the user choose a login by hand
 * whenever Android asks us at all.
 */
@RequiresApi(26)
open class LinkBinAutofill : AutofillService() {

    @SuppressLint("NewApi")
    override fun onFillRequest(request: FillRequest, cancellationSignal: CancellationSignal, callback: FillCallback) {
        val s = request.fillContexts.lastOrNull()?.structure
        if (s == null) { callback.onSuccess(null); return }
        val f = AutofillParse.parse(s)
        if ((f.pass == null && f.user == null && f.otp == null) || f.pkg == packageName) { callback.onSuccess(null); return }
        val found = AutofillParse.matches(this, f)
        // A lone username box with no match is usually a search/profile field — stay quiet.
        if (found.isEmpty() && f.pass == null && f.otp == null) { callback.onSuccess(null); return }

        val limit = 6
        val b = FillResponse.Builder()
        var shown = 0
        fun addDataset(id: String, title: String, subtitle: String) {
            if (shown >= limit) return
            val intent = Intent(this, AutofillAuthActivity::class.java)
                .putExtra("id", id).putExtra("user", f.user).putExtra("pass", f.pass).putExtra("otp", f.otp)
                .putExtra("title", title).putExtra("site", f.domain.ifBlank { f.pkg })
            val flags = PendingIntent.FLAG_CANCEL_CURRENT or (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
            val code = if (id.isBlank()) 987654 else id.hashCode() and 0x3fffffff
            val pi = PendingIntent.getActivity(this, code, intent, flags)
            val d = Dataset.Builder(AutofillParse.row(this, title, subtitle))
            f.user?.let { d.setValue(it, null) }
            f.pass?.let { d.setValue(it, null) }
            f.otp?.let { d.setValue(it, null) }
            d.setAuthentication(pi.intentSender)
            b.addDataset(d.build()); shown++
        }
        found.take(limit).forEach { item ->
            val group = PassGroups.groupOf(item.copy(folder = "")).name
            val title = if (group.equals(item.title, true)) "🔑 $group" else "🔑 $group · ${item.title}"
            addDataset(item.id, title, item.username.ifBlank { item.host.ifBlank { PassGroups.appName(item.appPackage) } })
        }
        // Always offer the full vault by hand — matching can miss (renamed apps, odd sites).
        if (shown < limit) addDataset("", "🔑 LinkBin · choose a login", "${PassVault.load(this).count { it.password.isNotBlank() }} saved passwords")
        if (f.pass != null) {
            val type = SaveInfo.SAVE_DATA_TYPE_PASSWORD or (if (f.user != null) SaveInfo.SAVE_DATA_TYPE_USERNAME else 0)
            val ids = listOfNotNull(f.user, f.pass).toTypedArray()
            b.setSaveInfo(SaveInfo.Builder(type, ids).build())
            b.setClientState(Bundle().apply { putString("domain", f.domain); putString("pkg", f.pkg) })
        }
        try { callback.onSuccess(b.build()) } catch (e: Exception) { callback.onSuccess(null) }
    }

    override fun onSaveRequest(request: SaveRequest, callback: SaveCallback) {
        val s = request.fillContexts.lastOrNull()?.structure
        if (s == null) { callback.onSuccess(); return }
        val parsed = AutofillParse.parse(s)
        val state = request.clientState
        val domain = parsed.domain.ifBlank { state?.getString("domain") ?: "" }
        val pkg = parsed.pkg.ifBlank { state?.getString("pkg") ?: "" }
        val f = parsed.copy(domain = domain, pkg = pkg)
        if (f.passValue.isBlank() || f.pkg == packageName) { callback.onSuccess(); return }
        val items = PassVault.load(this)
        val reg = PassGroups.registrableDomain(f.domain)
        fun samePlace(p: PassItem) = (reg.isNotBlank() && PassGroups.registrableDomain(p.host) == reg) ||
            (reg.isBlank() && f.pkg.isNotBlank() && p.appPackage.equals(f.pkg, true))
        val old = items.firstOrNull { samePlace(it) && f.userValue.isNotBlank() && it.username.equals(f.userValue, true) }
            ?: if (f.userValue.isBlank()) items.filter { samePlace(it) }.singleOrNull() else null
        if (old != null && old.password == f.passValue) { callback.onSuccess(); return }
        val appLabel = try { packageManager.getApplicationLabel(packageManager.getApplicationInfo(f.pkg, 0)).toString() } catch (e: Exception) { "" }
        val label = when {
            f.domain.isNotBlank() -> PassGroups.groupOf(PassItem(id = "", title = f.domain, url = "https://" + f.domain)).name
            appLabel.isNotBlank() -> appLabel
            else -> PassGroups.appName(f.pkg).ifBlank { f.pkg }
        }
        val item = old?.copy(
            password = f.passValue,
            username = f.userValue.ifBlank { old.username },
            updated = System.currentTimeMillis()
        ) ?: PassItem(
            id = "p" + System.nanoTime(), title = label, username = f.userValue, password = f.passValue,
            url = if (f.domain.isNotBlank()) "https://${f.domain}" else "",
            app = if (f.domain.isBlank()) f.pkg else ""
        )
        PassVault.save(this, items.filter { it.id != item.id } + item)
        Inbox.add(this, "passwords", if (old != null) "Password updated" else "Password saved", "$label · ${f.userValue}", "page:PASSWORDS")
        callback.onSuccess()
    }
}

/**
 * Asks for fingerprint / screen lock, then hands the chosen login to the other app.
 * With no item id it first shows a searchable list of the whole vault (the
 * "choose a login" suggestion), so filling still works when matching missed.
 * If the phone has no screen lock at all there is nothing to check against, and
 * the login is handed over directly — the Passwords screen says so plainly.
 */
@RequiresApi(26)
class AutofillAuthActivity : FragmentActivity() {
    private var delivered = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val id = intent.getStringExtra("id") ?: ""
        @Suppress("DEPRECATION") val user = intent.getParcelableExtra<AutofillId>("user")
        @Suppress("DEPRECATION") val pass = intent.getParcelableExtra<AutofillId>("pass")
        @Suppress("DEPRECATION") val otp = intent.getParcelableExtra<AutofillId>("otp")
        val title = intent.getStringExtra("title") ?: "LinkBin"
        val site = intent.getStringExtra("site") ?: ""

        fun deliver(item: PassItem) {
            if (delivered) return; delivered = true
            val d = Dataset.Builder(AutofillParse.row(this, item.title, item.username))
            user?.let { d.setValue(it, AutofillValue.forText(item.username)) }
            pass?.let { d.setValue(it, AutofillValue.forText(item.password)) }
            otp?.let { if (item.totp.isNotBlank()) d.setValue(it, AutofillValue.forText(PassVault.code(item))) }
            setResult(RESULT_OK, Intent().putExtra(AutofillManager.EXTRA_AUTHENTICATION_RESULT, d.build()))
            finish()
        }
        fun cancel() { if (!delivered) { delivered = true; setResult(RESULT_CANCELED); finish() } }
        fun proceed() {
            if (id.isBlank()) showPicker(site) { deliver(it) } else {
                val item = PassVault.load(this).firstOrNull { it.id == id }
                if (item == null) cancel() else deliver(item)
            }
        }
        val auth = if (Build.VERSION.SDK_INT >= 30) BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL
            else BiometricManager.Authenticators.BIOMETRIC_WEAK
        if (BiometricManager.from(this).canAuthenticate(auth) != BiometricManager.BIOMETRIC_SUCCESS) { proceed(); return }
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Fill with LinkBin")
            .setSubtitle(if (id.isBlank()) "Unlock to choose a saved login" else "Unlock to fill $title")
            .setAllowedAuthenticators(auth)
            .apply { if (Build.VERSION.SDK_INT < 30) setNegativeButtonText("Cancel") }.build()
        BiometricPrompt(this, ContextCompat.getMainExecutor(this), object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = proceed()
            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) = cancel()
        }).authenticate(info)
    }

    /** Searchable list of every login, grouped names first. Plain framework views — no Compose here. */
    private fun showPicker(site: String, onPick: (PassItem) -> Unit) {
        val all = PassVault.load(this)
            .filter { it.password.isNotBlank() || it.username.isNotBlank() || it.totp.isNotBlank() }
            .sortedWith(compareByDescending<PassItem> { it.favorite }
                .thenBy { PassGroups.groupOf(it).name.lowercase() }.thenBy { it.title.lowercase() })
        val dp = resources.displayMetrics.density
        fun pad(v: Int) = (v * dp).toInt()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setBackgroundColor(Color.WHITE)
            setPadding(pad(20), pad(28), pad(20), pad(16))
        }
        root.addView(TextView(this).apply {
            text = "Fill with LinkBin"; textSize = 20f; setTextColor(Color.rgb(20, 20, 40))
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        })
        root.addView(TextView(this).apply {
            text = if (site.isNotBlank()) "Choose a login for $site" else "Choose a saved login"
            textSize = 13f; setTextColor(Color.DKGRAY); setPadding(0, pad(4), 0, pad(12))
        })
        val search = EditText(this).apply { hint = "Search site, app or username"; isSingleLine = true }
        root.addView(search)
        val list = ListView(this)
        root.addView(list, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        var shown: List<PassItem> = all
        fun refresh(query: String) {
            val q = query.trim().lowercase()
            shown = if (q.isBlank()) all else all.filter {
                it.title.lowercase().contains(q) || it.username.lowercase().contains(q) ||
                    it.host.contains(q) || PassGroups.groupOf(it).name.lowercase().contains(q)
            }
            val labels = shown.map { p ->
                val group = PassGroups.groupOf(p).name
                val head = if (group.equals(p.title, true)) group else "$group · ${p.title}"
                if (p.username.isBlank()) head else "$head\n${p.username}"
            }.ifEmpty { listOf(if (all.isEmpty()) "No saved passwords yet — add one in LinkBin → Passwords" else "Nothing matches that search") }
            list.adapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, labels)
        }
        refresh("")
        search.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) = refresh(s?.toString() ?: "")
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        })
        list.setOnItemClickListener { _, _, pos, _ -> shown.getOrNull(pos)?.let(onPick) }
        setContentView(root)
    }
}
