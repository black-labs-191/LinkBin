package com.blacklabs.linkbin.ui.account

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.blacklabs.linkbin.R
import com.blacklabs.linkbin.SnackEvent
import com.blacklabs.linkbin.VaultViewModel
import com.blacklabs.linkbin.auth.SocialProvider
import com.blacklabs.linkbin.ui.common.Icon
import com.blacklabs.linkbin.ui.splash.BadgeOrange
import com.blacklabs.linkbin.ui.splash.BlackLabsPill
import com.blacklabs.linkbin.ui.splash.CreamDeep
import com.blacklabs.linkbin.ui.splash.FeaturePillRows
import com.blacklabs.linkbin.ui.splash.HERO_H
import com.blacklabs.linkbin.ui.splash.InkNavy
import com.blacklabs.linkbin.ui.splash.MutedInk
import com.blacklabs.linkbin.ui.splash.PaperWhite
import com.blacklabs.linkbin.ui.splash.SCENE_W
import com.blacklabs.linkbin.ui.splash.TealBright
import com.blacklabs.linkbin.ui.splash.TealLink
import com.blacklabs.linkbin.ui.splash.WarmBorder
import com.blacklabs.linkbin.ui.splash.drawHeroArt
import com.blacklabs.linkbin.ui.splash.inScene
import kotlinx.coroutines.launch
import kotlin.math.sin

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
        border = if (st.border) BorderStroke(1.2.dp, Color(0xFFDADCE0)) else null, modifier = modifier.height(54.dp),
        shadowElevation = 3.dp
    ) {
        Row(Modifier.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            if (p == SocialProvider.GOOGLE) {
                Text("Continue with ", color = Color(0xFF1F1F1F), fontWeight = FontWeight.Medium, fontSize = 16.sp)
                val inks = listOf(0xFF2763D4, 0xFFCE3629, 0xFFB97500, 0xFF2763D4, 0xFF168445, 0xFFCE3629)
                Text(androidx.compose.ui.text.buildAnnotatedString {
                    "Google".forEachIndexed { i, c ->
                        append(c)
                        addStyle(androidx.compose.ui.text.SpanStyle(color = Color(inks[i])), i, i + 1)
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

/**
 * Login in the first screen's clean cream design: the basket artwork
 * floating in its halo, LinkBin wordmark, the same feature pills, a white
 * card for Google / email sign-in, guest + continue-offline, and the
 * BLACK LABS TECH pill along the bottom.
 */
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
    var t by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        val start = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            t = ((now - start) / 1_000_000_000f) % 3600f
        }
    }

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
        if (!auth.configured) {
            error = "Online sign-in isn't available right now — continue as guest below. Everything works offline."
            return
        }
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
        val act = ctx.findActivity()
        if (act == null) {
            error = "Sign-in could not start (no activity). " + auth.diagnosticLine()
            return
        }
        run { auth.signInWithProvider(act, p) }
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = Color(0xFFFFFBF2),
        unfocusedContainerColor = Color(0xFFFFF6E8),
        focusedBorderColor = TealBright,
        unfocusedBorderColor = WarmBorder,
        focusedTextColor = InkNavy,
        unfocusedTextColor = InkNavy,
        focusedLabelColor = TealLink,
        unfocusedLabelColor = MutedInk,
        cursorColor = TealBright
    )

    BoxWithConstraints(
        Modifier.fillMaxSize().background(
            Brush.verticalGradient(listOf(Color(0xFFFFFBF2), PaperWhite, CreamDeep))
        )
    ) {
        val u = minOf(maxWidth.value, 560f) / SCENE_W
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // basket artwork floating in its halo, as on the first screen
            Box(
                Modifier.fillMaxWidth().height(252.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    inScene(SCENE_W, HERO_H, cover = true) {
                        drawHeroArt(t, gather = 1f)
                    }
                }
                Image(
                    painterResource(R.drawable.linkbin_logo),
                    contentDescription = "LinkBin",
                    modifier = Modifier.size(172.dp)
                        .offset(y = (sin(t * 1.35f) * 5f).dp)
                )
            }

            Text(
                "LinkBin", color = InkNavy, fontSize = 48.sp, fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-1).sp, modifier = Modifier.offset(y = (-10).dp)
            )
            Text(
                "BLACK LABS TECH", color = InkNavy.copy(alpha = 0.85f), fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold, letterSpacing = 4.sp,
                modifier = Modifier.offset(y = (-8).dp)
            )
            FeaturePillRows(
                u,
                Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp)
            )

            // A restore started before sign-in finished keeps showing its progress here.
            if (vm.backupBusy && vm.restoreProgress != null) {
                Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                    RestoreProgressCard(vm.restoreProgress, vm.backupStatus)
                }
            }

            // sign-in card
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)
                    .shadow(12.dp, RoundedCornerShape(30.dp), clip = false)
                    .clip(RoundedCornerShape(30.dp))
                    .background(Color.White.copy(alpha = 0.97f))
                    .border(1.dp, WarmBorder, RoundedCornerShape(30.dp))
                    .padding(22.dp)
            ) {
                Text(
                    if (signup) "Create your account" else "Welcome to LinkBin",
                    color = InkNavy, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp
                )
                Text(
                    if (signup) "One account for your backups, profile and Soul ID."
                    else "Sign in to back up to Google Drive and show your profile.",
                    color = MutedInk, fontSize = 13.5.sp, lineHeight = 19.sp,
                    modifier = Modifier.padding(top = 4.dp, bottom = 16.dp)
                )

                if (!auth.configured) {
                    // Graceful fallback only when no Firebase config is present.
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                            .background(Color(0xFFFFF4E5))
                            .border(1.dp, Color(0xFFF2C48D), RoundedCornerShape(18.dp))
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.CloudOff, null, Modifier.size(26.dp), tint = Color(0xFFE85D26))
                        Text(
                            "  Online sign-in isn't available right now. Continue as guest — " +
                                "links, files, AppClone, editors and themes all work fully offline.",
                            color = InkNavy, fontSize = 13.sp, lineHeight = 18.sp
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                }

                SocialButton(SocialProvider.GOOGLE, Modifier.fillMaxWidth(), busy) { social(SocialProvider.GOOGLE) }

                Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f).height(1.dp).background(WarmBorder))
                    Text("  or use email  ", color = MutedInk, fontSize = 12.sp)
                    Box(Modifier.weight(1f).height(1.dp).background(WarmBorder))
                }
                if (signup) {
                    OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true,
                        shape = RoundedCornerShape(16.dp), colors = fieldColors, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(10.dp))
                }
                OutlinedTextField(email, { email = it }, label = { Text("Email") }, singleLine = true,
                    shape = RoundedCornerShape(16.dp), colors = fieldColors,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(password, { password = it }, label = { Text("Password") }, singleLine = true,
                    shape = RoundedCornerShape(16.dp), colors = fieldColors,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), modifier = Modifier.fillMaxWidth())
                error?.let { raw ->
                    var showDetails by remember { mutableStateOf(false) }
                    val friendly = when {
                        raw.contains("DEVELOPER_ERROR") || raw.contains("cancelled by the account chooser") ||
                            raw.contains("TYPE_USER_CANCELED") ->
                            "Google sign-in could not finish. The app fingerprint still needs " +
                                "adding in Firebase (one-time setup) — or continue as guest below."
                        raw.length > 140 -> "Sign-in could not finish. Please try again, or continue as guest."
                        else -> raw
                    }
                    Column(
                        Modifier.fillMaxWidth().padding(top = 12.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xFFFFF1F1))
                            .border(1.dp, Color(0xFFF3C2C2), RoundedCornerShape(16.dp))
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(friendly, color = Color(0xFFB3261E), fontSize = 13.sp,
                            lineHeight = 18.sp, textAlign = TextAlign.Center)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = {
                                val cm = ctx.getSystemService(android.content.ClipboardManager::class.java)
                                cm?.setPrimaryClip(android.content.ClipData.newPlainText(
                                    "LinkBin SHA-1",
                                    "72:74:AC:45:22:F3:6A:B7:2A:C6:39:72:CB:17:F4:F9:7B:24:61:DE"))
                                vm.snack = SnackEvent("Fingerprint copied")
                            }) { Text("Copy fingerprint", color = TealLink, fontSize = 12.5.sp) }
                            TextButton(onClick = { showDetails = !showDetails }) {
                                Text(if (showDetails) "Hide details" else "Details",
                                    color = MutedInk, fontSize = 12.5.sp)
                            }
                        }
                        if (showDetails) Text(
                            raw + "\n" + auth.diagnosticLine(),
                            color = MutedInk, fontSize = 10.5.sp, lineHeight = 14.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                Box(
                    Modifier.fillMaxWidth().height(56.dp)
                        .shadow(8.dp, RoundedCornerShape(18.dp), clip = false)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Brush.horizontalGradient(listOf(TealBright, TealLink)))
                        .clickable(enabled = !busy) {
                            if (email.isBlank() || password.isBlank() || (signup && name.isBlank()))
                                error = "Please fill in every field."
                            else run {
                                if (signup) auth.signUpEmail(name, email, password)
                                else auth.signInEmail(email, password)
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (busy) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp, color = Color.White)
                    else Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Lock, null, Modifier.size(20.dp), tint = Color.White)
                        Text(
                            if (signup) "  Sign up" else "  Log in", color = Color.White,
                            fontWeight = FontWeight.Bold, fontSize = 17.sp
                        )
                    }
                }
                Row(
                    Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TextButton(onClick = { signup = !signup; error = null }) {
                        Text(if (signup) "I have an account" else "Create an account", color = TealLink)
                    }
                    if (!signup) TextButton(onClick = {
                        if (email.isBlank()) error = "Type your email first, then tap Forgot password."
                        else run {
                            auth.resetPassword(email).also {
                                if (it.isSuccess) vm.snack = SnackEvent("Password reset email sent")
                            }
                        }
                    }) { Text("Forgot password", color = TealLink) }
                }
            }

            // guest / offline — no account needed, everything stays on the phone
            Box(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(60.dp)
                    .shadow(10.dp, RoundedCornerShape(20.dp), clip = false)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Brush.horizontalGradient(listOf(BadgeOrange, Color(0xFFF04E00))))
                    .clickable { continueOffline() },
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(34.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.22f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Person, null, Modifier.size(21.dp), tint = Color.White)
                    }
                    Text(
                        if (firstRun) "  Continue as guest" else "  Not now — continue as guest",
                        color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp
                    )
                }
            }
            TextButton(onClick = { continueOffline() }, modifier = Modifier.padding(top = 4.dp)) {
                Icon(Icons.Rounded.Home, null, Modifier.size(18.dp), tint = TealLink)
                Text("  Continue offline without an account", color = TealLink, fontWeight = FontWeight.SemiBold)
            }
            Text(
                "Works fully offline. Your links, files and themes stay on this phone — " +
                    "an account only adds cloud backup and your Soul ID.",
                color = MutedInk, fontSize = 12.5.sp, lineHeight = 18.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 28.dp, vertical = 6.dp)
            )

            Spacer(Modifier.height(14.dp))
            BlackLabsPill(0.46f)
            Spacer(Modifier.height(22.dp))
        }
    }
}

internal fun providerLabel(id: String) = when (id) {
    "google.com" -> "Google"; "facebook.com" -> "Facebook"; "microsoft.com" -> "Microsoft"; "github.com" -> "GitHub"
    "twitter.com" -> "X"; "yahoo.com" -> "Yahoo"; "apple.com" -> "Apple"; else -> "email"
}
