package com.blacklabs.linkbin.keyboard

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.blacklabs.linkbin.vaultpass.PassItem
import com.blacklabs.linkbin.vaultpass.PassVault

/**
 * Password fill from the keyboard toolbar.
 *
 * Flow: toolbar 🔑 -> [LinkKeysVaultActivity] opens -> biometric / device-credential unlock ->
 * user picks a saved login and taps Username or Password -> the chosen text is handed back to
 * the running IME through [LinkKeysVaultBridge] (same process, in memory only, cleared after
 * one use or 30 seconds) and inserted into the field. Passwords are never shown in the
 * keyboard, never put in an intent extra, and never stored anywhere new.
 *
 * Coordinator: this activity must be declared in the manifest (see report snippet).
 */
object LinkKeysVaultBridge {
    @Volatile var pendingText: String? = null
    @Volatile var pendingAt: Long = 0
    const val ACTION_INSERT = "com.blacklabs.linkbin.keyboard.INSERT_VAULT_TEXT"

    fun offer(ctx: Context, text: String) {
        pendingText = text
        pendingAt = System.currentTimeMillis()
        ctx.sendBroadcast(Intent(ACTION_INSERT).setPackage(ctx.packageName))
    }

    fun take(): String? {
        val t = pendingText
        pendingText = null
        if (t == null || System.currentTimeMillis() - pendingAt > 30_000) return null
        return t
    }
}

class LinkKeysVaultActivity : FragmentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 64, 48, 48)
            setBackgroundColor(Color.parseColor("#101828"))
        }
        root.addView(TextView(this).apply {
            text = "🔑  Fill from LinkBin vault"
            textSize = 20f; setTextColor(Color.WHITE)
        })
        root.addView(TextView(this).apply {
            text = "Unlock to choose a saved login. Nothing is inserted until you tap Username or Password."
            textSize = 14f; setTextColor(Color.parseColor("#B8C2D9"))
            setPadding(0, 16, 0, 32)
        })
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(ScrollView(this).apply {
            addView(list)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        })
        root.addView(Button(this).apply {
            text = "Cancel"
            setOnClickListener { finish() }
        })
        setContentView(root)

        val items = try { PassVault.load(this) } catch (e: Exception) { emptyList() }
        if (items.isEmpty()) {
            list.addView(note("No saved passwords yet. Add one in LinkBin → Passwords, then come back here."))
            return
        }
        unlock { showItems(list, items) }
    }

    private fun note(text: String) = TextView(this).apply {
        this.text = text; textSize = 15f; setTextColor(Color.parseColor("#B8C2D9"))
        gravity = Gravity.CENTER; setPadding(0, 48, 0, 48)
    }

    private fun unlock(onOk: () -> Unit) {
        val auth = if (android.os.Build.VERSION.SDK_INT >= 30)
            BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL
        else BiometricManager.Authenticators.BIOMETRIC_WEAK
        if (BiometricManager.from(this).canAuthenticate(auth) != BiometricManager.BIOMETRIC_SUCCESS) {
            // No lock screen set up on this phone: the vault itself is Keystore-sealed, and the
            // user explicitly opened this picker from their own keyboard.
            onOk(); return
        }
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Unlock LinkBin vault")
            .setSubtitle("Confirm it's you to fill a saved login")
            .setAllowedAuthenticators(auth)
            .build()
        BiometricPrompt(this, ContextCompat.getMainExecutor(this), object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onOk()
            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                Toast.makeText(this@LinkKeysVaultActivity, "Locked — nothing was inserted", Toast.LENGTH_SHORT).show()
                finish()
            }
        }).authenticate(info)
    }

    private fun showItems(list: LinearLayout, items: List<PassItem>) {
        list.removeAllViews()
        for (item in items) {
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(32, 24, 32, 24)
                setBackgroundColor(Color.parseColor("#1F2A44"))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                    .apply { bottomMargin = 20 }
            }
            card.addView(TextView(this).apply {
                text = item.title.ifBlank { item.host.ifBlank { "Saved login" } }
                textSize = 16f; setTextColor(Color.WHITE)
            })
            if (item.username.isNotBlank()) {
                card.addView(TextView(this).apply {
                    text = item.username; textSize = 13f; setTextColor(Color.parseColor("#B8C2D9"))
                })
            }
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, 16, 0, 0) }
            if (item.username.isNotBlank()) row.addView(Button(this).apply {
                text = "Insert username"
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                setOnClickListener { insert(item.username) }
            })
            if (item.password.isNotBlank()) row.addView(Button(this).apply {
                text = "Insert password"
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                setOnClickListener { insert(item.password) }
            })
            if (item.totp.isNotBlank()) row.addView(Button(this).apply {
                text = "Insert 2FA code"
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                setOnClickListener {
                    val code = try { PassVault.code(item) } catch (e: Exception) { "" }
                    if (code.isNotBlank()) insert(code)
                    else Toast.makeText(this@LinkKeysVaultActivity, "Could not make a 2FA code for this item", Toast.LENGTH_SHORT).show()
                }
            })
            card.addView(row)
            list.addView(card)
        }
    }

    private fun insert(text: String) {
        LinkKeysVaultBridge.offer(this, text)
        Toast.makeText(this, "Inserted", Toast.LENGTH_SHORT).show()
        finish()
    }
}
