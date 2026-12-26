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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.blacklabs.linkbin.Page
import com.blacklabs.linkbin.SnackEvent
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
                Text("Continue with ", color = Color(0xFF1F1F1F), fontWeight = FontWeight.Medium, fontSize = 16.sp)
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
        if (!auth.configured) { error = "Online sign-in isn't available in this build — see the note above, or continue without an account. Everything works offline."; return }
        busy = true; error = null
        scope.launch {
            val r = block()
            busy = false
            if (r.isSuccess) finish() else error = r.exceptionOrNull()?.message ?: "Sign-in failed"
        }
    }
    fun continueOffline() {
        vm.prefs.saveCustom("backup.resume", System.currentTimeMillis().toString())
        vm.prefs.saveOnboarded(true)
        vm.page = null
    }
    fun social(p: SocialProvider) {
        val act = ctx.findActivity() ?: return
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
            val heroWidth = (display.screenHeightDp * .57f / display.screenWidthDp.coerceAtLeast(1)).coerceAtMost(1f)
            Box(Modifier.fillMaxWidth(heroWidth)) {
                LinkBinHero(Modifier.fillMaxWidth().clip(RoundedCornerShape(bottomStart = 36.dp, bottomEnd = 36.dp)))
                Box(
                    Modifier.matchParentSize().clip(RoundedCornerShape(bottomStart = 36.dp, bottomEnd = 36.dp))
                        .background(Brush.verticalGradient(0.7f to Color.Transparent, 1f to look.bg.first().copy(alpha = 0.55f)))
                )
            }
            Text("LinkBin", fontSize = 46.sp, fontWeight = FontWeight.ExtraBold, color = cs.onBackground, modifier = Modifier.padding(top = 6.dp))
            Text("BLACK LABS TECH", fontSize = 11.sp, letterSpacing = 2.sp, color = cs.onSurfaceVariant)
            val features = listOf(
                "Chat" to Icons.Rounded.Forum, "Web & AI" to Icons.Rounded.Public,
                "Office & PDFs" to Icons.Rounded.Description, "Media editors" to Icons.Rounded.Movie,
                "Phone care" to Icons.Rounded.CleaningServices, "Passwords & 2FA" to Icons.Rounded.Lock,
                "APKs & Apps" to Icons.Rounded.Android, "Themes" to Icons.Rounded.Palette,
                "Backup & Vault" to Icons.Rounded.CloudSync
            )
            androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 10.dp)) {
                val columns = when {
                    maxWidth.value / androidx.compose.ui.platform.LocalDensity.current.fontScale >= 445f -> 3
                    maxWidth.value / androidx.compose.ui.platform.LocalDensity.current.fontScale >= 270f -> 2
                    else -> 1
                }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    features.indices.chunked(columns).forEach { indices ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally)) {
                            indices.forEach { index ->
                                val (label, symbol) = features[index]
                                val tint = look.cat(com.blacklabs.linkbin.ui.theme.Cat.values()[index % 6])
                                val span = if (indices.size == 1 && columns == 2) .55f else 1f
                                val shape = RoundedCornerShape(18.dp, 18.dp, 18.dp, 7.dp)
                                Row(
                                    (if (span < 1f) Modifier.fillMaxWidth(span) else Modifier.weight(1f))
                                        .clip(shape).background(Brush.linearGradient(listOf(
                                            androidx.compose.ui.graphics.lerp(cs.surface, tint, .16f), cs.surface)))
                                        .border(1.dp, tint.copy(alpha = .23f), shape).padding(7.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(Modifier.size(30.dp).clip(RoundedCornerShape(11.dp))
                                        .background(if (index == 0) Color.White else tint), contentAlignment = Alignment.Center) {
                                        if (index == 0) com.blacklabs.linkbin.ui.common.ChatMark(Modifier.size(30.dp))
                                        else Icon(symbol, null, Modifier.size(18.dp), tint = Color.White)
                                    }
                                    Text(label, style = MaterialTheme.typography.labelLarge, fontSize = 13.sp, lineHeight = 16.sp,
                                        letterSpacing = 0.sp, color = cs.onSurface, modifier = Modifier.padding(start = 7.dp))
                                }
                            }
                        }
                    }
                }
            }
            // A restore started before sign-in finished keeps showing its progress here.
            if (vm.backupBusy && vm.restoreProgress != null) {
                Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                    RestoreProgressCard(vm.restoreProgress, vm.backupStatus)
                }
            }
            if (!auth.configured) {
                OfflineSignInCard(
                    accent = look.accent, accent2 = look.accent2,
                    onContinue = { continueOffline() }
                )
                Spacer(Modifier.height(12.dp))
            }
            com.blacklabs.linkbin.ui.home.GlassCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp), corner = 28.dp, topLine = true) {
                Text(if (signup) "Create your account" else "Welcome to LinkBin", fontWeight = FontWeight.Bold, fontSize = 20.sp, color = cs.onSurface)
                Text(
                    when {
                        !auth.configured -> "Sign-in needs the official build (see above). You can still look around — or continue without an account below."
                        signup -> "One account for your backups and profile."
                        else -> "Sign in to back up to Google Drive and show your profile."
                    },
                    fontSize = 13.sp, color = cs.onSurfaceVariant, modifier = Modifier.padding(bottom = 12.dp)
                )
                SocialButton(SocialProvider.GOOGLE, Modifier.fillMaxWidth(), busy) { social(SocialProvider.GOOGLE) }
                Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f).height(1.dp).background(cs.outline.copy(alpha = 0.3f)))
                    Text("  or use email  ", color = cs.onSurfaceVariant, fontSize = 12.sp)
                    Box(Modifier.weight(1f).height(1.dp).background(cs.outline.copy(alpha = 0.3f)))
                }
                if (signup) {
                    OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true, shape = RoundedCornerShape(16.dp), colors = fieldColors, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                }
                OutlinedTextField(email, { email = it }, label = { Text("Email") }, singleLine = true, shape = RoundedCornerShape(16.dp), colors = fieldColors,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(password, { password = it }, label = { Text("Password") }, singleLine = true, shape = RoundedCornerShape(16.dp), colors = fieldColors,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), modifier = Modifier.fillMaxWidth())
                error?.let { Text(it, color = cs.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp), textAlign = TextAlign.Center) }
                Spacer(Modifier.height(12.dp))
                Box(
                    Modifier.fillMaxWidth().height(54.dp).clip(RoundedCornerShape(18.dp))
                        .background(Brush.horizontalGradient(listOf(look.accent, look.accent2)))
                        .clickable(enabled = !busy) {
                            if (email.isBlank() || password.isBlank() || (signup && name.isBlank())) error = "Please fill in every field."
                            else run { if (signup) auth.signUpEmail(name, email, password) else auth.signInEmail(email, password) }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (busy) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp, color = Color.White)
                    else Text(if (signup) "Sign up" else "Log in", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = { signup = !signup; error = null }) { Text(if (signup) "I have an account" else "Create an account") }
                    if (!signup) TextButton(onClick = {
                        if (email.isBlank()) error = "Type your email first, then tap Forgot password."
                        else run { auth.resetPassword(email).also { if (it.isSuccess) vm.snack = SnackEvent("Password reset email sent") } }
                    }) { Text("Forgot password") }
                }
            }
            Spacer(Modifier.height(12.dp))
            Box(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(58.dp).clip(RoundedCornerShape(20.dp))
                    .background(Brush.horizontalGradient(listOf(look.accent, look.accent2)))
                    .clickable { continueOffline() },
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Home, null, Modifier.size(22.dp), tint = Color.White)
                    Text(
                        if (firstRun) "  Continue without an account" else "  Not now — continue offline",
                        color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp
                    )
                }
            }
            Text(
                "Works fully offline. Your links, files and themes stay on this phone.",
                style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant,
                textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)
            )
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

/**
 * Shown when this build has no online account service wired in (no Firebase config).
 * Explains plainly what is missing, how the official build fixes it, and that the app
 * is fully usable offline meanwhile — instead of a scary setup error.
 */
@Composable
private fun OfflineSignInCard(accent: Color, accent2: Color, onContinue: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(28.dp)
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp).clip(shape)
            .background(Brush.linearGradient(listOf(accent.copy(alpha = 0.16f), accent2.copy(alpha = 0.10f), cs.surface)))
            .border(1.5.dp, Brush.linearGradient(listOf(accent.copy(alpha = 0.65f), accent2.copy(alpha = 0.45f))), shape)
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(46.dp).clip(RoundedCornerShape(15.dp))
                    .background(Brush.linearGradient(listOf(accent, accent2))),
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Rounded.CloudOff, null, Modifier.size(26.dp), tint = Color.White) }
            Column(Modifier.padding(start = 12.dp)) {
                Text("Online sign-in isn't in this build", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = cs.onSurface)
                Text("Nothing is broken — here's the short story", fontSize = 12.5.sp, color = cs.onSurfaceVariant)
            }
        }
        Text(
            "This copy of LinkBin was built without the online account service, so Google and email " +
                "sign-in can't connect yet. Your phone, your links and your files are all fine.",
            fontSize = 13.5.sp, lineHeight = 19.sp, color = cs.onSurface
        )
        val steps = listOf(
            "Install the official LinkBin build — it includes online sign-in.",
            "Open LinkBin and sign in with Google or your email.",
            "Cloud backup, your profile and LinkSouls chat switch on automatically."
        )
        steps.forEachIndexed { i, step ->
            Row(verticalAlignment = Alignment.Top) {
                Box(
                    Modifier.size(24.dp).clip(CircleShape)
                        .background(Brush.linearGradient(listOf(accent, accent2))),
                    contentAlignment = Alignment.Center
                ) { Text("${i + 1}", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp) }
                Text(step, fontSize = 13.5.sp, lineHeight = 19.sp, color = cs.onSurface, modifier = Modifier.padding(start = 10.dp, top = 2.dp))
            }
        }
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                .background(cs.surface.copy(alpha = 0.75f)).padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.CheckCircle, null, Modifier.size(22.dp), tint = Color(0xFF2E9E5B))
            Text(
                "  Until then, everything else works fully offline — links, files, AppClone, " +
                    "office & media editors, themes and local backup.",
                fontSize = 13.sp, lineHeight = 18.sp, color = cs.onSurface
            )
        }
        Box(
            Modifier.fillMaxWidth().height(54.dp).clip(RoundedCornerShape(18.dp))
                .background(Brush.horizontalGradient(listOf(accent, accent2)))
                .clickable { onContinue() },
            contentAlignment = Alignment.Center
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Home, null, Modifier.size(21.dp), tint = Color.White)
                Text("  Continue without an account", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
        }
        Text(
            "No account needed to use LinkBin. You can sign in later in the official build.",
            fontSize = 12.sp, color = cs.onSurfaceVariant, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

internal fun providerLabel(id: String) = when (id) {
    "google.com" -> "Google"; "facebook.com" -> "Facebook"; "microsoft.com" -> "Microsoft"; "github.com" -> "GitHub"
    "twitter.com" -> "X"; "yahoo.com" -> "Yahoo"; "apple.com" -> "Apple"; else -> "email"
}
