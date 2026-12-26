package com.blacklabs.linkbin.ui.account

import androidx.compose.foundation.clickable

import androidx.compose.foundation.border

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import com.blacklabs.linkbin.ui.common.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.blacklabs.linkbin.Page
import com.blacklabs.linkbin.VaultViewModel
import com.blacklabs.linkbin.auth.SocialProvider
import kotlinx.coroutines.launch

fun Context.findActivity(): Activity? {
    var c: Context? = this
    while (c is ContextWrapper) { if (c is Activity) return c; c = c.baseContext }
    return null
}

/** Shared header + scroll container for the Account / Backup / Theme pages. */
@Composable
fun PageScaffold(title: String, onBack: () -> Unit, content: @Composable () -> Unit) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
                Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 16.dp, vertical = 4.dp)) {
                content()
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

private data class SocialStyle(val bg: Color, val fg: Color, val glyph: String, val border: Boolean = false)

private fun styleOf(p: SocialProvider) = when (p) {
    SocialProvider.GOOGLE -> SocialStyle(Color.White, Color(0xFF4285F4), "", true)
    SocialProvider.FACEBOOK -> SocialStyle(Color(0xFF1877F2), Color.White, "f")
    SocialProvider.MICROSOFT -> SocialStyle(Color(0xFF2F2F2F), Color(0xFFF25022), "\u25A6")
    SocialProvider.GITHUB -> SocialStyle(Color(0xFF24292F), Color.White, "GH")
    SocialProvider.TWITTER -> SocialStyle(Color.Black, Color.White, "X")
    SocialProvider.YAHOO -> SocialStyle(Color(0xFF6001D2), Color.White, "Y!")
    SocialProvider.APPLE -> SocialStyle(Color.Black, Color.White, "A")
}

@Composable
private fun SocialButton(p: SocialProvider, modifier: Modifier, busy: Boolean, onClick: () -> Unit) {
    val st = styleOf(p)
    Surface(
        onClick = onClick, enabled = !busy, shape = RoundedCornerShape(16.dp), color = st.bg,
        border = if (st.border) BorderStroke(1.dp, Color(0xFFDADCE0)) else null, modifier = modifier.height(52.dp)
    ) {
        Row(Modifier.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            if (p == SocialProvider.GOOGLE) {
                val inks = listOf(0xFF2763D4, 0xFFCE3629, 0xFFB97500, 0xFF2763D4, 0xFF168445, 0xFFCE3629)
                Text(androidx.compose.ui.text.buildAnnotatedString {
                    "Google".forEachIndexed { i, c ->
                        append(c)
                        addStyle(androidx.compose.ui.text.SpanStyle(color = Color(inks[i])), i, i+1)
                    }
                }, fontFamily = androidx.compose.ui.text.font.FontFamily.SansSerif,
                    fontWeight = FontWeight.Bold, fontSize = 22.sp, letterSpacing = (-.7).sp)
            } else {
            Text(st.glyph, color = st.fg, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
            Text(p.label, color = if (st.bg == Color.White) Color(0xFF1F1F1F) else Color.White, modifier = Modifier.padding(start = 10.dp), fontWeight = FontWeight.Medium, maxLines = 1)
            }
        }
    }
}

@Composable
fun AuthScreen(vm: VaultViewModel, firstRun: Boolean) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val auth = vm.auth
    var signup by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var showPassword by remember { mutableStateOf(false) }
    // Inline confirmation: the snackbar host lives in the shell, which the
    // first-run login screen is shown outside of.
    var notice by remember { mutableStateOf<String?>(null) }

    fun finish() {
        vm.prefs.saveCustom("backup.setup", "waiting")
        vm.prefs.saveCustom("backup.resume", System.currentTimeMillis().toString())
        vm.tab = com.blacklabs.linkbin.Tab.HOME
        vm.driveBackups = emptyList()
        vm.driveLoaded = false
        vm.page = com.blacklabs.linkbin.Page.RESTORE
        vm.prefs.saveOnboarded(true)
    }
    fun run(block: suspend () -> Result<Unit>) {
        if (busy) return
        if (!auth.configured) { error = "Online sign-in isn't available right now — continue without an account below. Everything works offline."; return }
        busy = true; error = null; notice = null
        scope.launch {
            val r = block()
            busy = false
            if (r.isSuccess) finish() else error = r.exceptionOrNull()?.message ?: "Sign-in failed"
        }
    }
    // For actions that must stay on this screen (password reset): a success
    // here is not a sign-in, so it must never run finish()/restore setup.
    fun runStaying(onSuccess: () -> Unit, block: suspend () -> Result<Unit>) {
        if (busy) return
        if (!auth.configured) { error = "Online sign-in isn't available right now — continue without an account below. Everything works offline."; return }
        busy = true; error = null; notice = null
        scope.launch {
            val r = block()
            busy = false
            if (r.isSuccess) onSuccess() else error = r.exceptionOrNull()?.message ?: "Something went wrong. Please try again."
        }
    }
    fun submitEmail() {
        if (email.isBlank() || password.isBlank() || (signup && name.isBlank())) error = "Please fill in every field."
        else run { if (signup) auth.signUpEmail(name, email, password) else auth.signInEmail(email, password) }
    }
    fun social(p: SocialProvider) {
        val act = ctx.findActivity()
        if (act == null) { error = "Sign-in could not start. Please try again."; return }
        run { auth.signInWithProvider(act, p) }
    }

    val look = com.blacklabs.linkbin.ui.theme.LocalLook.current
    val cs = MaterialTheme.colorScheme
    val fieldColors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
        focusedContainerColor = if (look.dark) Color.White.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.85f),
        unfocusedContainerColor = if (look.dark) Color.White.copy(alpha = 0.04f) else Color.White.copy(alpha = 0.7f)
    )
    Box(Modifier.fillMaxSize()) {
        com.blacklabs.linkbin.ui.theme.ThemeBackground(look)
        Column(
            Modifier.fillMaxSize().navigationBarsPadding().verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // the LinkBin artwork from the opening screen
            val display = androidx.compose.ui.platform.LocalConfiguration.current
            val heroWidth = (display.screenHeightDp * .50f / display.screenWidthDp.coerceAtLeast(1)).coerceAtMost(1f)
            Box(Modifier.fillMaxWidth(heroWidth)) {
                LinkBinHero(Modifier.fillMaxWidth().clip(RoundedCornerShape(bottomStart = 36.dp, bottomEnd = 36.dp)))
                Box(
                    Modifier.matchParentSize().clip(RoundedCornerShape(bottomStart = 36.dp, bottomEnd = 36.dp))
                        .background(Brush.verticalGradient(0.7f to Color.Transparent, 1f to look.bg.first().copy(alpha = 0.55f)))
                )
            }
            Text("LinkBin", fontSize = 40.sp, fontWeight = FontWeight.ExtraBold, color = cs.onBackground, modifier = Modifier.padding(top = 10.dp))
            Text("BLACK LABS TECH", fontSize = 11.sp, letterSpacing = 2.sp, color = cs.onSurfaceVariant)
            Text(
                "Your links, files and tools — backed up and in sync.",
                fontSize = 14.sp, color = cs.onSurfaceVariant, textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 420.dp).padding(horizontal = 32.dp, vertical = 12.dp)
            )
            // A restore started before sign-in finished keeps showing its progress here.
            if (vm.backupBusy && vm.restoreProgress != null) {
                Box(Modifier.widthIn(max = 520.dp).fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                    RestoreProgressCard(vm.restoreProgress, vm.backupStatus)
                }
            }
            com.blacklabs.linkbin.ui.home.GlassCard(Modifier.widthIn(max = 520.dp).fillMaxWidth().padding(horizontal = 16.dp), corner = 28.dp, topLine = true) {
                Text(if (signup) "Create your account" else "Welcome to LinkBin", fontWeight = FontWeight.Bold, fontSize = 20.sp, color = cs.onSurface)
                Text(
                    if (signup) "One account for your backups and profile." else "Sign in to back up to Google Drive and show your profile.",
                    fontSize = 13.sp, color = cs.onSurfaceVariant, modifier = Modifier.padding(bottom = 12.dp)
                )
                SocialButton(SocialProvider.GOOGLE, Modifier.fillMaxWidth(), busy) { social(SocialProvider.GOOGLE) }
                Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f).height(1.dp).background(cs.outline.copy(alpha = 0.3f)))
                    Text("  or use email  ", color = cs.onSurfaceVariant, fontSize = 12.sp)
                    Box(Modifier.weight(1f).height(1.dp).background(cs.outline.copy(alpha = 0.3f)))
                }
                if (signup) {
                    OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true, shape = RoundedCornerShape(16.dp), colors = fieldColors,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next), modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                }
                OutlinedTextField(email, { email = it }, label = { Text("Email") }, singleLine = true, shape = RoundedCornerShape(16.dp), colors = fieldColors,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next), modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(password, { password = it }, label = { Text("Password") }, singleLine = true, shape = RoundedCornerShape(16.dp), colors = fieldColors,
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                if (showPassword) "Hide password" else "Show password"
                            )
                        }
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { submitEmail() }),
                    modifier = Modifier.fillMaxWidth())
                notice?.let { msg ->
                    Text(msg, color = cs.primary, style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
                }
                error?.let { raw ->
                    // Short and friendly only — never the raw diagnostic text.
                    // The fingerprint shortcut belongs to the Google
                    // certificate case alone, not to email/password errors.
                    val fingerprintCase = raw.contains("DEVELOPER_ERROR") ||
                        raw.contains("cancelled by the account chooser") ||
                        raw.contains("TYPE_USER_CANCELED") ||
                        raw.contains("SIGN_IN_CANCELLED") || raw.contains("SIGN_IN_CANCELED") ||
                        raw.contains("SIGN_IN_FAILED") ||
                        raw.contains("signing SHA-1 is not registered") ||
                        raw.contains("signing certificate")
                    val friendly = when {
                        fingerprintCase ->
                            "Google sign-in could not finish. The app fingerprint still needs " +
                                "adding in Firebase (one-time setup) — or continue without an account below."
                        raw.length > 140 -> "Sign-in could not finish. Please try again, or continue without an account."
                        else -> raw
                    }
                    Column(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(friendly, color = cs.error, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
                        if (fingerprintCase) {
                            TextButton(onClick = {
                                val cm = ctx.getSystemService(android.content.ClipboardManager::class.java)
                                cm?.setPrimaryClip(android.content.ClipData.newPlainText(
                                    "LinkBin SHA-1",
                                    auth.signingSha1()
                                        ?: "72:74:AC:45:22:F3:6A:B7:2A:C6:39:72:CB:17:F4:F9:7B:24:61:DE"))
                                notice = "Fingerprint copied"
                            }) { Text("Copy fingerprint", fontSize = 12.5.sp) }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Box(
                    Modifier.fillMaxWidth().height(54.dp).clip(RoundedCornerShape(18.dp))
                        .background(Brush.horizontalGradient(listOf(look.accent, look.accent2)))
                        .clickable(enabled = !busy) { submitEmail() },
                    contentAlignment = Alignment.Center
                ) {
                    if (busy) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp, color = Color.White)
                    else Text(if (signup) "Sign up" else "Log in", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = { signup = !signup; error = null; notice = null }, enabled = !busy) { Text(if (signup) "I have an account" else "Create an account") }
                    if (!signup) TextButton(onClick = {
                        if (email.isBlank()) error = "Type your email first, then tap Forgot password."
                        else runStaying(onSuccess = { notice = "Password reset email sent — check your inbox." }) { auth.resetPassword(email) }
                    }, enabled = !busy) { Text("Forgot password") }
                }
            }
            Spacer(Modifier.height(12.dp))
            OutlinedButton(
                onClick = { vm.prefs.saveCustom("backup.resume", System.currentTimeMillis().toString()); vm.prefs.saveOnboarded(true); vm.page = null },
                enabled = !busy,
                shape = RoundedCornerShape(18.dp), modifier = Modifier.widthIn(max = 520.dp).fillMaxWidth().padding(horizontal = 16.dp).height(50.dp)
            ) { Text(if (firstRun) "Continue without an account" else "Not now") }
            Text(
                "Your links and files always stay on this phone. An account only adds cloud backup.", style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp)
            )
            Text(
                "BLACK LABS TECH", fontSize = 11.sp, letterSpacing = 2.sp, color = cs.onSurface,
                modifier = Modifier.padding(bottom = 18.dp).clip(RoundedCornerShape(14.dp)).background(cs.onSurface.copy(alpha = 0.06f))
                    .border(1.dp, cs.outline.copy(alpha = 0.3f), RoundedCornerShape(14.dp)).padding(horizontal = 16.dp, vertical = 7.dp)
            )
        }
    }
}

internal fun providerLabel(id: String) = when (id) {
    "google.com" -> "Google"; "facebook.com" -> "Facebook"; "microsoft.com" -> "Microsoft"; "github.com" -> "GitHub"
    "twitter.com" -> "X"; "yahoo.com" -> "Yahoo"; "apple.com" -> "Apple"; else -> "email"
}
