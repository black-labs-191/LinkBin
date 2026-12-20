package com.blacklabs.linkbin.ui.vaultpass

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import com.blacklabs.linkbin.ui.common.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import coil.compose.AsyncImage
import com.blacklabs.linkbin.VaultViewModel
import com.blacklabs.linkbin.ui.common.AlertDialog
import com.blacklabs.linkbin.ui.settings.PageHeader
import com.blacklabs.linkbin.ui.theme.LocalLook
import com.blacklabs.linkbin.vaultpass.PassItem
import com.blacklabs.linkbin.vaultpass.PassVault
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import kotlinx.coroutines.delay

private fun Context.activity(): FragmentActivity? { var c: Context? = this; while (c is ContextWrapper) { if (c is FragmentActivity) return c; c = c.baseContext }; return null }

/** Copies a secret and wipes the clipboard again after 30 seconds. */
fun copySecret(ctx: Context, label: String, value: String) {
    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    val clip = ClipData.newPlainText(label, value)
    if (Build.VERSION.SDK_INT >= 24) clip.description.extras = android.os.PersistableBundle().apply { putBoolean("android.content.extra.IS_SENSITIVE", true) }
    cm.setPrimaryClip(clip)
    Handler(Looper.getMainLooper()).postDelayed({
        try { if (cm.primaryClip?.getItemAt(0)?.text?.toString() == value) cm.setPrimaryClip(ClipData.newPlainText("", "")) } catch (_: Exception) { }
    }, 30_000)
}

/** Passwords & 2FA: a locked vault with folders, notes, a generator, security check, import/export and autofill. */
@Composable
fun PasswordsScreen(vm: VaultViewModel) {
    val ctx = LocalContext.current
    val look = LocalLook.current
    var unlocked by remember { mutableStateOf(false) }
    var items by remember { mutableStateOf<List<PassItem>>(emptyList()) }
    fun reload() { items = PassVault.load(ctx) }
    fun save(list: List<PassItem>) { PassVault.save(ctx, list); items = list }
    BackHandler { vm.page = null }

    fun unlock() {
        val act = ctx.activity()
        val auth = if (Build.VERSION.SDK_INT >= 30) BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL else BiometricManager.Authenticators.BIOMETRIC_WEAK
        val can = BiometricManager.from(ctx).canAuthenticate(auth) == BiometricManager.BIOMETRIC_SUCCESS
        if (act == null || !can) { unlocked = true; reload(); vm.say("Tip: set a screen lock or fingerprint to protect your passwords"); return }
        val info = BiometricPrompt.PromptInfo.Builder().setTitle("Unlock passwords").setSubtitle("LinkBin vault").setAllowedAuthenticators(auth)
            .apply { if (Build.VERSION.SDK_INT < 30) setNegativeButtonText("Cancel") }.build()
        BiometricPrompt(act, androidx.core.content.ContextCompat.getMainExecutor(ctx), object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) { unlocked = true; reload() }
        }).authenticate(info)
    }
    LaunchedEffect(Unit) { unlock() }

    if (!unlocked) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize().statusBarsPadding().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                com.blacklabs.linkbin.ui.common.FeatureBanner(Icons.Rounded.Lock, "Your vault is locked",
                    "Verify your identity to view passwords and 2FA codes")
                Button(onClick = { unlock() }, modifier = Modifier.fillMaxWidth().padding(top = 16.dp)) {
                    Icon(Icons.Rounded.LockOpen, null)
                    Text("  Unlock vault")
                }
                TextButton(onClick = { vm.page = null }) { Text("Back") }
            }
        }
        return
    }

    var tab by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }
    var folder by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf<PassItem?>(null) }
    var showing by remember { mutableStateOf<PassItem?>(null) }
    var menu by remember { mutableStateOf(false) }
    var ask by remember { mutableStateOf<String?>(null) }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val text = try { ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.readText() ?: "" } catch (e: Exception) { "" }
            val got = PassVault.importCsv(text)
            val known = items.map { it.url + "|" + it.username }.toSet()
            val fresh = got.filter { (it.url + "|" + it.username) !in known }
            save(items + fresh); vm.say("Imported ${fresh.size} passwords" + if (got.size > fresh.size) " (${got.size - fresh.size} already here)" else "")
        }
    }
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) try { ctx.contentResolver.openOutputStream(uri)?.use { it.write(PassVault.exportCsv(items).toByteArray()) }; vm.say("Exported — keep that file safe, it is not encrypted") } catch (e: Exception) { vm.say("Export failed") }
    }
    var transferBytes by remember { mutableStateOf<ByteArray?>(null) }
    val transferPick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) { transferBytes = try { ctx.contentResolver.openInputStream(uri)?.readBytes() } catch (e: Exception) { null }; ask = "restore" }
    }
    val scan = rememberLauncherForActivityResult(ScanContract()) { r ->
        val t = r.contents ?: return@rememberLauncherForActivityResult
        val item = PassVault.fromOtpUri(t)
        if (item != null) { save(items + item); vm.say("2FA code added: ${item.title}") } else vm.say("That QR code is not a 2FA code")
    }
    val folders = items.map { it.folder }.filter { it.isNotBlank() }.distinct().sorted()
    val logins = items.filter { it.password.isNotBlank() || it.username.isNotBlank() || it.totp.isBlank() }
    val codes = items.filter { it.totp.isNotBlank() }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                PageHeader("My vault", "Encrypted on this phone", onBack = { vm.page = null }) {
                    Box {
                        IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, "More") }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(text = { Text("Import (Google, Chrome, Samsung, Bitwarden… CSV)") }, leadingIcon = { Icon(Icons.Rounded.FileDownload, null) }, onClick = { menu = false; ask = "importhelp" })
                            DropdownMenuItem(text = { Text("Export CSV") }, leadingIcon = { Icon(Icons.Rounded.FileUpload, null) }, onClick = { menu = false; ask = "export" })
                            DropdownMenuItem(text = { Text("Use LinkBin to fill passwords") }, leadingIcon = { Icon(Icons.Rounded.Password, null) }, onClick = {
                                menu = false
                                if (Build.VERSION.SDK_INT >= 26) try { ctx.startActivity(Intent(Settings.ACTION_REQUEST_SET_AUTOFILL_SERVICE, Uri.parse("package:" + ctx.packageName))) } catch (e: Exception) { vm.say("Open Settings → Passwords → Autofill service") }
                                else vm.say("Autofill needs Android 8 or newer")
                            })
                            DropdownMenuItem(text = { Text(if (PassVault.hasTransferPassword(ctx)) "Change backup password" else "Backup password (new phone)") }, leadingIcon = { Icon(Icons.Rounded.CloudSync, null) }, onClick = { menu = false; ask = "transfer" })
                            DropdownMenuItem(text = { Text("Restore from vault file") }, leadingIcon = { Icon(Icons.Rounded.Restore, null) }, onClick = { menu = false; transferPick.launch(arrayOf("*/*")) })
                            if (PassVault.transferBytes(ctx) != null) DropdownMenuItem(text = { Text("Open vault from last restore") }, leadingIcon = { Icon(Icons.Rounded.LockOpen, null) }, onClick = { menu = false; transferBytes = PassVault.transferBytes(ctx); ask = "restore" })
                            DropdownMenuItem(text = { Text("Lock now") }, leadingIcon = { Icon(Icons.Rounded.Lock, null) }, onClick = { menu = false; unlocked = false; items = emptyList() })
                        }
                    }
                }
                Box(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                    com.blacklabs.linkbin.ui.common.FeatureBanner(
                        if (tab == 1) Icons.Rounded.QrCodeScanner else Icons.Rounded.Lock,
                        when (tab) { 1 -> "Authenticator"; 2 -> "Security check"; else -> "Password vault" },
                        "${logins.size} logins   ·   ${codes.size} codes   ·   ${logins.count { it.favorite }} favourites",
                        when (tab) { 1 -> Color(0xFF5840AA); 2 -> Color(0xFF18559B); else -> Color(0xFF066C71) })
                }
                TabRow(selectedTabIndex = tab) {
                    Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Passwords") })
                    Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("2FA codes") })
                    Tab(selected = tab == 2, onClick = { tab = 2 }, text = { Text("Security") })
                }
                when (tab) {
                    0 -> {
                        OutlinedTextField(query, { query = it }, singleLine = true, placeholder = { Text("Search passwords") }, leadingIcon = { Icon(Icons.Rounded.Search, null) },
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), shape = RoundedCornerShape(24.dp))
                        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item { FilterChip(selected = folder.isEmpty(), onClick = { folder = "" }, label = { Text("All") }) }
                            item { FilterChip(selected = folder == "★", onClick = { folder = "★" }, label = { Text("★ Favourites") }) }
                            items(folders) { f -> FilterChip(selected = folder == f, onClick = { folder = f }, label = { Text(f) }, leadingIcon = { Icon(Icons.Rounded.Folder, null, Modifier.size(16.dp)) }) }
                        }
                        val shown = logins.filter { (folder.isEmpty() || (folder == "★" && it.favorite) || it.folder == folder) && (query.isBlank() || it.title.contains(query, true) || it.username.contains(query, true) || it.url.contains(query, true)) }
                            .sortedWith(compareByDescending<PassItem> { it.favorite }.thenBy { it.title.lowercase() })
                        if (shown.isEmpty()) Text(if (items.isEmpty()) "No passwords yet. Tap Add, or import them from Google Passwords (⋮ → Import)." else "Nothing found",
                            Modifier.fillMaxWidth().padding(32.dp), textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 100.dp)) {
                            items(shown, key = { it.id }) { p ->
                                Row(Modifier.fillMaxWidth().padding(vertical = 5.dp).clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.surfaceContainer).clickable { showing = p }.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(Color.White), contentAlignment = Alignment.Center) {
                                        Text(p.title.take(1).uppercase(), fontWeight = FontWeight.Bold, color = look.accent)
                                        if (p.host.isNotBlank()) AsyncImage("https://www.google.com/s2/favicons?sz=64&domain=" + p.host, null, Modifier.size(26.dp))
                                    }
                                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                                        Text(p.title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(p.username.ifBlank { p.host }, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                    }
                                    if (p.favorite) Icon(Icons.Rounded.Star, null, tint = Color(0xFFF2B705), modifier = Modifier.size(18.dp))
                                    IconButton(onClick = { copySecret(ctx, "username", p.username); vm.say("Username copied") }) { Icon(Icons.Rounded.Person, "Copy username") }
                                    IconButton(onClick = { copySecret(ctx, "password", p.password); vm.say("Password copied (cleared in 30 s)") }) { Icon(Icons.Rounded.Key, "Copy password") }
                                }
                            }
                        }
                    }
                    1 -> CodesTab(vm, codes, onScan = {
                        scan.launch(ScanOptions().setDesiredBarcodeFormats(ScanOptions.QR_CODE).setPrompt("Scan the 2FA QR code").setBeepEnabled(false).setOrientationLocked(false))
                    }, onAdd = { ask = "addcode" }, onOpen = { showing = it })
                    else -> SecurityTab(items) { showing = it }
                }
            }
            if (tab != 2) ExtendedFloatingActionButton(
                onClick = { if (tab == 1) ask = "addcode" else editing = PassItem(id = "p" + System.nanoTime(), title = "", folder = folder.takeIf { it != "★" } ?: "") },
                icon = { Icon(Icons.Rounded.Add, null) }, text = { Text(if (tab == 1) "Add 2FA" else "Add password") },
                modifier = Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(20.dp)
            )
        }
    }

    showing?.let { p ->
        var reveal by remember(p.id) { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { showing = null },
            title = { Text(p.title) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (p.username.isNotBlank()) SecretRow("Username", p.username, true) { copySecret(ctx, "username", p.username); vm.say("Copied") }
                    if (p.password.isNotBlank()) SecretRow("Password", if (reveal) p.password else "••••••••••", true) { copySecret(ctx, "password", p.password); vm.say("Copied (cleared in 30 s)") }
                    if (p.password.isNotBlank()) Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { reveal = !reveal }) { Text(if (reveal) "Hide" else "Show password") }
                        StrengthBar(PassVault.strength(p.password), Modifier.weight(1f))
                    }
                    if (p.totp.isNotBlank()) LiveCode(p) { copySecret(ctx, "code", PassVault.code(p)); vm.say("Code copied") }
                    if (p.url.isNotBlank()) SecretRow("Website", p.url, false) { vm.page = null; vm.openWeb(p.url) }
                    if (p.app.isNotBlank()) Text("App: ${p.app}", fontSize = 12.sp)
                    if (p.folder.isNotBlank()) Text("Folder: ${p.folder}", fontSize = 12.sp)
                    if (p.notes.isNotBlank()) { Text("Notes", fontWeight = FontWeight.SemiBold); Text(p.notes, fontSize = 14.sp) }
                    Text("Changed " + java.text.DateFormat.getDateInstance().format(java.util.Date(p.updated)), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = { TextButton(onClick = { editing = p; showing = null }) { Text("Edit") } },
            dismissButton = {
                Row {
                    TextButton(onClick = { save(items.map { if (it.id == p.id) it.copy(favorite = !it.favorite) else it }); showing = null }) { Text(if (p.favorite) "Unstar" else "Star") }
                    TextButton(onClick = { save(items.filter { it.id != p.id }); showing = null; vm.say("Deleted") }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
                }
            }
        )
    }
    editing?.let { e -> EditDialog(e, folders, onClose = { editing = null }) { item ->
        save(items.filter { it.id != item.id } + item.copy(updated = System.currentTimeMillis())); editing = null; vm.say("Saved")
    } }
    when (ask) {
        "importhelp" -> AlertDialog(
            onDismissRequest = { ask = null },
            title = { Text("Import passwords") },
            text = { Text("Google Passwords: open passwords.google.com (or Chrome → Settings → Password Manager) → Settings → Export passwords. Then pick that .csv file here. Chrome, Samsung Pass, Bitwarden, 1Password, LastPass and Firefox CSV files work too.\n\nDelete the .csv after importing — it is not encrypted.") },
            confirmButton = { TextButton(onClick = { ask = null; importer.launch(arrayOf("text/*", "text/csv", "*/*")) }) { Text("Pick CSV file") } },
            dismissButton = { TextButton(onClick = { ask = null; vm.page = null; vm.openWeb("https://passwords.google.com") }) { Text("Open Google Passwords") } }
        )
        "export" -> AlertDialog(
            onDismissRequest = { ask = null },
            title = { Text("Export passwords?") },
            text = { Text("The CSV file is NOT encrypted. Anyone who gets it can read every password. Use it only to move to another app, then delete it.") },
            confirmButton = { TextButton(onClick = { ask = null; exporter.launch("LinkBin-passwords.csv") }) { Text("Export") } },
            dismissButton = { TextButton(onClick = { ask = null }) { Text("Cancel") } }
        )
        "transfer" -> {
            var pw by remember { mutableStateOf("") }
            AlertDialog(
                onDismissRequest = { ask = null },
                title = { Text("Backup password") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Your vault is locked to this phone. With a backup password, LinkBin also keeps a copy locked with this password inside every backup (phone, file and Google Drive), so you can open it on a new phone. LinkBin can't recover it if you forget it.", fontSize = 13.sp)
                        OutlinedTextField(pw, { pw = it }, singleLine = true, label = { Text("Backup password (8+ characters)") }, visualTransformation = PasswordVisualTransformation())
                    }
                },
                confirmButton = { TextButton(onClick = { PassVault.setTransferPassword(ctx, pw); ask = null; vm.say("Backup password set") }, enabled = pw.length >= 8) { Text("Save") } },
                dismissButton = { TextButton(onClick = { ask = null }) { Text("Cancel") } }
            )
        }
        "restore" -> {
            var pw by remember { mutableStateOf("") }
            AlertDialog(
                onDismissRequest = { ask = null },
                title = { Text("Open vault backup") },
                text = { OutlinedTextField(pw, { pw = it }, singleLine = true, label = { Text("Backup password") }, visualTransformation = PasswordVisualTransformation()) },
                confirmButton = {
                    TextButton(onClick = {
                        val got = transferBytes?.let { PassVault.openTransfer(it, pw) }
                        if (got == null) vm.say("Wrong password or not a LinkBin vault file")
                        else { save((items + got).distinctBy { it.id }); ask = null; vm.say("Restored ${got.size} items") }
                    }) { Text("Open") }
                },
                dismissButton = { TextButton(onClick = { ask = null }) { Text("Cancel") } }
            )
        }
        "addcode" -> {
            var name by remember { mutableStateOf("") }
            var secret by remember { mutableStateOf("") }
            AlertDialog(
                onDismissRequest = { ask = null },
                title = { Text("Add a 2FA code") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { ask = null; scan.launch(ScanOptions().setDesiredBarcodeFormats(ScanOptions.QR_CODE).setPrompt("Scan the 2FA QR code").setBeepEnabled(false)) }, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Rounded.QrCodeScanner, null); Text("  Scan QR code")
                        }
                        Text("…or type the setup key", fontSize = 12.sp)
                        OutlinedTextField(name, { name = it }, singleLine = true, label = { Text("Account (e.g. Google · me@gmail.com)") })
                        OutlinedTextField(secret, { secret = it }, singleLine = true, label = { Text("Setup key or otpauth:// link") })
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        val item = if (secret.trim().startsWith("otpauth")) PassVault.fromOtpUri(secret) else PassItem(id = "t" + System.nanoTime(), title = name.ifBlank { "Account" }, totp = secret.trim(), folder = "2FA")
                        if (item == null || item.totp.isBlank()) vm.say("That key is not valid") else { save(items + item); ask = null; vm.say("Added") }
                    }, enabled = secret.isNotBlank()) { Text("Add") }
                },
                dismissButton = { TextButton(onClick = { ask = null }) { Text("Cancel") } }
            )
        }
    }
}

@Composable
private fun SecretRow(label: String, value: String, copy: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh).clickable(onClick = onClick).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, fontFamily = FontFamily.Monospace, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Icon(if (copy) Icons.Rounded.ContentCopy else Icons.Rounded.OpenInNew, null, Modifier.size(18.dp))
    }
}

@Composable
private fun StrengthBar(level: Int, modifier: Modifier) {
    val (label, color) = when (level) { 0, 1 -> "Weak" to Color(0xFFE5484D); 2 -> "OK" to Color(0xFFF2A60D); 3 -> "Strong" to Color(0xFF2E9E5B); else -> "Very strong" to Color(0xFF12857A) }
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        LinearProgressIndicator(progress = { (level + 1) / 5f }, modifier = Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(3.dp)), color = color)
        Text("  $label", fontSize = 12.sp, color = color)
    }
}

@Composable
private fun LiveCode(p: PassItem, onCopy: () -> Unit) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(p.id) { while (true) { now = System.currentTimeMillis(); delay(500) } }
    val left = p.period - ((now / 1000) % p.period)
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.primaryContainer).clickable(onClick = onCopy).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(PassVault.code(p, now).chunked(3).joinToString(" "), fontFamily = FontFamily.Monospace, fontSize = 26.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        Box(contentAlignment = Alignment.Center) {
            CircularProgressIndicator(progress = { left / p.period.toFloat() }, modifier = Modifier.size(36.dp), color = if (left <= 5) Color(0xFFE5484D) else MaterialTheme.colorScheme.primary)
            Text("$left", fontSize = 12.sp)
        }
    }
}

@Composable
private fun CodesTab(vm: VaultViewModel, codes: List<PassItem>, onScan: () -> Unit, onAdd: () -> Unit, onOpen: (PassItem) -> Unit) {
    val ctx = LocalContext.current
    var find by remember { mutableStateOf("") }
    val matches = codes.filter { it.title.contains(find.trim(), true) || it.username.contains(find.trim(), true) }
    LazyColumn(contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 100.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = onScan, modifier = Modifier.weight(1f)) { Icon(Icons.Rounded.QrCodeScanner, null); Text("  Scan QR") }
                TextButton(onClick = onAdd, modifier = Modifier.weight(1f)) { Text("Enter key") }
            }
        }
        if (codes.isEmpty()) item { Text("No 2FA codes yet. When a site shows a QR code for an authenticator app, scan it here.", Modifier.fillMaxWidth().padding(24.dp), textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        if (codes.isNotEmpty()) item {
            androidx.compose.material3.OutlinedTextField(find, { find = it }, Modifier.fillMaxWidth(),
                label = { Text("Search codes · ${matches.size} accounts") }, singleLine = true, shape = RoundedCornerShape(20.dp))
        }
        items(matches, key = { it.id }) { p ->
            Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth().clickable { onOpen(p) }) {
                Column(Modifier.fillMaxWidth().background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.surface))).padding(18.dp)) {
                    Text(p.title, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    if (p.username.isNotBlank()) Text(p.username, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Tap the code to copy", fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                    Box(Modifier.padding(top = 6.dp)) { LiveCode(p) { copySecret(ctx, "code", PassVault.code(p)); vm.say("Code copied") } }
                }
            }
        }
    }
}

@Composable
private fun SecurityTab(items: List<PassItem>, onOpen: (PassItem) -> Unit) {
    val withPass = items.filter { it.password.isNotBlank() }
    val weak = withPass.filter { PassVault.strength(it.password) <= 1 }
    val reused = withPass.groupBy { it.password }.filter { it.value.size > 1 }.values.flatten()
    val old = withPass.filter { System.currentTimeMillis() - it.updated > 365L * 24 * 3600_000 }
    val score = if (withPass.isEmpty()) 100 else (100 - (weak.size + reused.size) * 100 / (withPass.size * 2)).coerceIn(0, 100)
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(progress = { score / 100f }, modifier = Modifier.size(72.dp), strokeWidth = 7.dp, color = if (score > 70) Color(0xFF2E9E5B) else if (score > 40) Color(0xFFF2A60D) else Color(0xFFE5484D))
                        Text("$score", fontWeight = FontWeight.Bold, fontSize = 20.sp)
                    }
                    Column(Modifier.padding(start = 16.dp)) {
                        Text("Password health", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        Text("${weak.size} weak · ${reused.size} reused · ${old.size} older than a year", fontSize = 13.sp)
                    }
                }
            }
        }
        listOf("Weak passwords" to weak, "Used more than once" to reused, "Not changed for a year" to old).forEach { (title, list) ->
            if (list.isNotEmpty()) {
                item { Text(title, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp)) }
                items(list.distinctBy { it.id }, key = { title + it.id }) { p ->
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceContainer).clickable { onOpen(p) }.padding(12.dp)) {
                        Text(p.title, Modifier.weight(1f), maxLines = 1); Text(p.username, fontSize = 12.sp, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun EditDialog(start: PassItem, folders: List<String>, onClose: () -> Unit, onSave: (PassItem) -> Unit) {
    var p by remember { mutableStateOf(start) }
    var show by remember { mutableStateOf(false) }
    var gen by remember { mutableStateOf(false) }
    var len by remember { mutableStateOf(16f) }
    var sym by remember { mutableStateOf(true) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(if (start.title.isBlank()) "New password" else "Edit") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(p.title, { p = p.copy(title = it) }, singleLine = true, label = { Text("Name") })
                OutlinedTextField(p.url, { p = p.copy(url = it) }, singleLine = true, label = { Text("Website") })
                OutlinedTextField(p.username, { p = p.copy(username = it) }, singleLine = true, label = { Text("Username or email") })
                OutlinedTextField(p.password, { p = p.copy(password = it) }, singleLine = true, label = { Text("Password") },
                    visualTransformation = if (show) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = { IconButton(onClick = { show = !show }) { Icon(if (show) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, null) } })
                if (p.password.isNotBlank()) StrengthBar(PassVault.strength(p.password), Modifier.fillMaxWidth())
                TextButton(onClick = { gen = !gen }) { Text(if (gen) "Hide generator" else "Generate a strong password") }
                if (gen) {
                    Text("Length ${len.toInt()}", fontSize = 13.sp)
                    Slider(len, { len = it }, valueRange = 8f..40f)
                    Row(verticalAlignment = Alignment.CenterVertically) { Text("Symbols", Modifier.weight(1f)); Switch(sym, { sym = it }) }
                    Button(onClick = { p = p.copy(password = PassVault.generate(len.toInt(), true, true, sym)); show = true }) { Text("Make one") }
                }
                OutlinedTextField(p.folder, { p = p.copy(folder = it) }, singleLine = true, label = { Text("Folder") })
                if (folders.isNotEmpty()) LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) { items(folders) { f -> FilterChip(selected = p.folder == f, onClick = { p = p.copy(folder = f) }, label = { Text(f) }) } }
                OutlinedTextField(p.app, { p = p.copy(app = it) }, singleLine = true, label = { Text("Android app (optional, e.g. com.instagram.android)") })
                OutlinedTextField(p.totp, { p = p.copy(totp = it) }, singleLine = true, label = { Text("2FA setup key (optional)") })
                OutlinedTextField(p.notes, { p = p.copy(notes = it) }, label = { Text("Notes") }, minLines = 2, maxLines = 6)
            }
        },
        confirmButton = { TextButton(onClick = { onSave(p.copy(title = p.title.ifBlank { p.host.ifBlank { "Login" } })) }, enabled = p.title.isNotBlank() || p.url.isNotBlank()) { Text("Save") } },
        dismissButton = { TextButton(onClick = onClose) { Text("Cancel") } }
    )
}
