package com.blacklabs.linkbin.ui.vaultpass

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.autofill.AutofillManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Password
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import coil.compose.AsyncImage
import com.blacklabs.linkbin.VaultViewModel
import com.blacklabs.linkbin.ui.common.AlertDialog
import com.blacklabs.linkbin.ui.common.Icon
import com.blacklabs.linkbin.ui.common.ToolPill
import com.blacklabs.linkbin.ui.hub.ToolEmpty
import com.blacklabs.linkbin.ui.hub.ToolGradientButton
import com.blacklabs.linkbin.ui.hub.ToolHero
import com.blacklabs.linkbin.ui.hub.ToolIconTile
import com.blacklabs.linkbin.ui.hub.ToolNavy
import com.blacklabs.linkbin.ui.hub.ToolRing
import com.blacklabs.linkbin.ui.hub.ToolSearch
import com.blacklabs.linkbin.ui.hub.ToolSection
import com.blacklabs.linkbin.ui.hub.ToolStat
import com.blacklabs.linkbin.ui.hub.ToolStrength
import com.blacklabs.linkbin.ui.hub.toolColorFor
import com.blacklabs.linkbin.ui.settings.PageHeader
import com.blacklabs.linkbin.ui.theme.LocalLook
import com.blacklabs.linkbin.vaultpass.PassField
import com.blacklabs.linkbin.vaultpass.PassGroups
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

/**
 * Passwords & 2FA: a locked vault where logins group themselves by site/app
 * (all Facebook passwords under Facebook, Google under Google…), with custom
 * folders on top, a generator, security check, import/export and autofill.
 * Grouping is derived at display time — see PassGroups — so imports made
 * before grouping existed tidy themselves up with no re-import.
 */
@Composable
fun PasswordsScreen(vm: VaultViewModel) {
    val ctx = LocalContext.current
    val look = LocalLook.current
    var unlocked by remember { mutableStateOf(false) }
    var items by remember { mutableStateOf<List<PassItem>>(emptyList()) }
    var rememberedFolders by remember { mutableStateOf<List<String>>(emptyList()) }
    fun reload() { items = PassVault.load(ctx); rememberedFolders = PassVault.loadFolders(ctx) }
    fun save(list: List<PassItem>) { PassVault.save(ctx, list); items = list }
    fun saveFolders(list: List<String>) { rememberedFolders = list; PassVault.saveFolders(ctx, list) }
    val shellBack = com.blacklabs.linkbin.ui.nav.LocalShellBack.current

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
            Column(Modifier.fillMaxSize().statusBarsPadding().padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(32.dp))
                        .background(Brush.linearGradient(listOf(ToolNavy, Color(0xFF2A1B5E), Color(0xFF6C47E0))))
                        .padding(horizontal = 24.dp, vertical = 30.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Box(Modifier.size(104.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.10f))
                            .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape))
                        Box(Modifier.size(76.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Lock, null, tint = Color.White, modifier = Modifier.size(38.dp))
                        }
                    }
                    Text("Your vault is locked", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                    Text("Verify your identity to view passwords and 2FA codes. Everything stays encrypted on this phone.",
                        color = Color(0xFFD9D2F5), fontSize = 13.sp, lineHeight = 18.sp, textAlign = TextAlign.Center)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Fingerprint", "PIN", "Encrypted").forEach {
                            Box(Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.13f)).padding(horizontal = 10.dp, vertical = 4.dp)) {
                                Text(it, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                Box(Modifier.padding(top = 18.dp)) {
                    ToolGradientButton("Unlock vault", Icons.Rounded.LockOpen, Color(0xFF6C47E0), Color(0xFF3D5AFE)) { unlock() }
                }
                TextButton(onClick = { shellBack?.invoke() }, modifier = Modifier.padding(top = 6.dp)) { Text("Back") }
            }
        }
        return
    }

    var tab by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }
    var openKey by remember { mutableStateOf<String?>(null) }
    var editing by remember { mutableStateOf<PassItem?>(null) }
    var showing by remember { mutableStateOf<PassItem?>(null) }
    var menu by remember { mutableStateOf(false) }
    var ask by remember { mutableStateOf<String?>(null) }
    var selected by remember { mutableStateOf<Set<String>>(emptySet()) }
    var moveFor by remember { mutableStateOf<List<String>?>(null) }
    var folderEdit by remember { mutableStateOf<String?>(null) } // "" = create, otherwise the folder being renamed
    var folderDelete by remember { mutableStateOf<String?>(null) }
    var importSummary by remember { mutableStateOf<String?>(null) }
    // Autofill status: null = not checked yet; ours null = Android won't tell us which service (8–10).
    var autofillAnyOn by remember { mutableStateOf<Boolean?>(null) }
    var autofillOurs by remember { mutableStateOf<Boolean?>(null) }
    fun refreshAutofill() {
        if (Build.VERSION.SDK_INT < 26) { autofillAnyOn = false; autofillOurs = false; return }
        val am = ctx.getSystemService(AutofillManager::class.java)
        autofillAnyOn = am?.hasEnabledAutofillServices() ?: false
        autofillOurs = if (Build.VERSION.SDK_INT >= 30) am?.autofillServiceComponentName?.packageName == ctx.packageName else null
    }
    LaunchedEffect(Unit) { refreshAutofill() }
    DisposableEffect(Unit) {
        val act = ctx.activity()
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) refreshAutofill() }
        act?.lifecycle?.addObserver(observer)
        onDispose { act?.lifecycle?.removeObserver(observer) }
    }
    fun openAutofillSettings() {
        if (Build.VERSION.SDK_INT >= 26) try {
            ctx.startActivity(Intent(Settings.ACTION_REQUEST_SET_AUTOFILL_SERVICE, Uri.parse("package:" + ctx.packageName)))
        } catch (e: Exception) { vm.say("Open Settings → Passwords → Autofill service and pick LinkBin") }
        else vm.say("Autofill needs Android 8 or newer")
    }
    com.blacklabs.linkbin.InnerBackHandler(
        enabled = com.blacklabs.linkbin.ui.nav.passwordsBackAction(
            selectionActive = selected.isNotEmpty(), searchActive = query.isNotBlank(),
            folderOpen = tab == 0 && openKey != null, onFirstTab = tab == 0
        ) != com.blacklabs.linkbin.ui.nav.PasswordsBackAction.DELEGATE
    ) {
        when (com.blacklabs.linkbin.ui.nav.passwordsBackAction(
            selectionActive = selected.isNotEmpty(), searchActive = query.isNotBlank(),
            folderOpen = tab == 0 && openKey != null, onFirstTab = tab == 0
        )) {
            com.blacklabs.linkbin.ui.nav.PasswordsBackAction.CLEAR_SELECTION -> selected = emptySet()
            com.blacklabs.linkbin.ui.nav.PasswordsBackAction.CLEAR_SEARCH -> query = ""
            com.blacklabs.linkbin.ui.nav.PasswordsBackAction.CLOSE_FOLDER -> openKey = null
            com.blacklabs.linkbin.ui.nav.PasswordsBackAction.TO_FIRST_TAB -> tab = 0
            com.blacklabs.linkbin.ui.nav.PasswordsBackAction.DELEGATE -> Unit
        }
    }

    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val text = try { ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.readText() ?: "" } catch (e: Exception) { "" }
            val got = PassVault.importCsv(text)
            val known = items.map { (it.url.ifBlank { it.appPackage }) + "|" + it.username.lowercase() }.toSet()
            val fresh = got.filter { (it.url.ifBlank { it.appPackage }) + "|" + it.username.lowercase() !in known }
            save(items + fresh)
            val importedFolders = PassGroups.folderNames(fresh)
            if (importedFolders.isNotEmpty()) saveFolders((rememberedFolders + importedFolders).distinctBy { it.lowercase() })
            val grouped = PassGroups.groups(fresh)
            val top = grouped.take(8).joinToString("\n") { "•  ${it.id.name} — ${it.count}" }
            importSummary = when {
                got.isEmpty() -> "No passwords found in that file. Make sure it is the .csv exported from Google Passwords, Chrome, Samsung Pass, Bitwarden, 1Password, LastPass or Firefox."
                fresh.isEmpty() -> "Nothing new: all ${got.size} passwords in that file are already in your vault."
                else -> "Imported ${fresh.size} passwords" +
                    (if (got.size > fresh.size) " (${got.size - fresh.size} were already here)" else "") +
                    ", grouped into ${grouped.size} ${if (grouped.size == 1) "tile" else "tiles"}:\n\n$top" +
                    (if (grouped.size > 8) "\n•  …and ${grouped.size - 8} more" else "") +
                    "\n\nDelete the .csv file now — it is not encrypted."
            }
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

    val logins = items.filter { it.password.isNotBlank() || it.username.isNotBlank() || it.totp.isBlank() }
    val codes = items.filter { it.totp.isNotBlank() }
    val folderNames = PassGroups.folderNames(items, rememberedFolders)
    val groups = remember(items, rememberedFolders) { PassGroups.groups(logins, rememberedFolders) }
    val warnings = remember(items) { PassGroups.warnings(items) }
    val weakIds = warnings.first; val reusedIds = warnings.second
    val openGroup = groups.firstOrNull { it.id.key == openKey }
    val favorites = logins.filter { it.favorite }
        .sortedWith(compareBy<PassItem> { PassGroups.groupOf(it).name.lowercase() }.thenBy { it.title.lowercase() })

    fun applyFolder(ids: List<String>, folder: String) {
        save(items.map { if (it.id in ids) it.copy(folder = folder, updated = System.currentTimeMillis()) else it })
        if (folder.isNotBlank() && folderNames.none { it.equals(folder, true) }) saveFolders(rememberedFolders + folder)
        selected = emptySet(); moveFor = null
        vm.say(if (folder.isBlank()) "Moved back to automatic groups" else "Moved to \"$folder\"")
    }
    fun newLogin(): PassItem {
        val g = openGroup?.id
        return PassItem(
            id = "p" + System.nanoTime(),
            title = if (g != null && !g.customFolder && g.key != "misc") g.name else "",
            url = g?.domain ?: "", app = g?.app ?: "",
            folder = if (g?.customFolder == true) g.name else ""
        )
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                PageHeader("My vault", "Encrypted on this phone", onBack = { shellBack?.invoke() }) {
                    Box {
                        IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, "More") }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(text = { Text("Import (Google, Chrome, Samsung, Bitwarden… CSV)") }, leadingIcon = { Icon(Icons.Rounded.FileDownload, null) }, onClick = { menu = false; ask = "importhelp" })
                            DropdownMenuItem(text = { Text("Export CSV") }, leadingIcon = { Icon(Icons.Rounded.FileUpload, null) }, onClick = { menu = false; ask = "export" })
                            DropdownMenuItem(text = { Text("New folder") }, leadingIcon = { Icon(Icons.Rounded.CreateNewFolder, null) }, onClick = { menu = false; folderEdit = "" })
                            DropdownMenuItem(text = { Text("Use LinkBin to fill passwords") }, leadingIcon = { Icon(Icons.Rounded.Password, null) }, onClick = { menu = false; openAutofillSettings() })
                            DropdownMenuItem(text = { Text(if (PassVault.hasTransferPassword(ctx)) "Change backup password" else "Backup password (new phone)") }, leadingIcon = { Icon(Icons.Rounded.CloudSync, null) }, onClick = { menu = false; ask = "transfer" })
                            DropdownMenuItem(text = { Text("Restore from vault file") }, leadingIcon = { Icon(Icons.Rounded.Restore, null) }, onClick = { menu = false; transferPick.launch(arrayOf("*/*")) })
                            if (PassVault.transferBytes(ctx) != null) DropdownMenuItem(text = { Text("Open vault from last restore") }, leadingIcon = { Icon(Icons.Rounded.LockOpen, null) }, onClick = { menu = false; transferBytes = PassVault.transferBytes(ctx); ask = "restore" })
                            DropdownMenuItem(text = { Text("Lock now") }, leadingIcon = { Icon(Icons.Rounded.Lock, null) }, onClick = { menu = false; unlocked = false; items = emptyList(); selected = emptySet(); openKey = null })
                        }
                    }
                }
                Box(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                    ToolHero(
                        when (tab) { 1 -> Icons.Rounded.QrCodeScanner; 2 -> Icons.Rounded.Shield; else -> Icons.Rounded.Lock },
                        when (tab) { 1 -> "Authenticator"; 2 -> "Security check"; else -> "Password vault" },
                        "${logins.size} logins   ·   ${groups.count { !it.id.customFolder && it.count > 0 }} sites & apps   ·   ${codes.size} codes",
                        when (tab) { 1 -> Color(0xFF5840AA); 2 -> Color(0xFF18559B); else -> Color(0xFF6C47E0) }
                    )
                }
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp).clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.surfaceContainer).padding(5.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    listOf(0 to ("Passwords" to Icons.Rounded.Key), 1 to ("2FA codes" to Icons.Rounded.QrCodeScanner), 2 to ("Security" to Icons.Rounded.Shield)).forEach { (i, pair) ->
                        val on = tab == i
                        Row(
                            Modifier.weight(1f).height(42.dp).clip(RoundedCornerShape(50))
                                .background(if (on) Brush.horizontalGradient(listOf(Color(0xFF6C47E0), Color(0xFF3D5AFE))) else Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent)))
                                .clickable { tab = i },
                            horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(pair.second, null, tint = if (on) Color.White else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(17.dp))
                            Text(" " + pair.first, fontWeight = FontWeight.Bold, fontSize = 12.5.sp, maxLines = 1,
                                color = if (on) Color.White else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                when (tab) {
                    0 -> {
                        val q = query.trim().lowercase()
                        val results = if (q.isBlank()) emptyList() else logins.filter { p ->
                            p.title.lowercase().contains(q) || p.username.lowercase().contains(q) ||
                                p.host.contains(q) || p.appPackage.lowercase().contains(q) ||
                                PassGroups.groupOf(p).name.lowercase().contains(q) ||
                                p.notes.lowercase().contains(q) ||
                                p.custom.any { it.label.lowercase().contains(q) || it.value.lowercase().contains(q) }
                        }.sortedWith(compareByDescending<PassItem> { it.favorite }
                            .thenBy { PassGroups.groupOf(it).name.lowercase() }.thenBy { it.title.lowercase() })
                        LazyColumn(
                            Modifier.weight(1f),
                            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 110.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            item {
                                AutofillCard(
                                    sdkOk = Build.VERSION.SDK_INT >= 26,
                                    anyOn = autofillAnyOn, ours = autofillOurs,
                                    noScreenLock = BiometricManager.from(ctx).canAuthenticate(
                                        if (Build.VERSION.SDK_INT >= 30) BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL
                                        else BiometricManager.Authenticators.BIOMETRIC_WEAK
                                    ) != BiometricManager.BIOMETRIC_SUCCESS,
                                    onEnable = { openAutofillSettings() }
                                )
                            }
                            item {
                                ToolSearch(query, { query = it }, "Search passwords, usernames or sites",
                                    Modifier.padding(horizontal = 4.dp, vertical = 2.dp))
                            }
                            when {
                                q.isNotBlank() -> {
                                    item { ToolSection("Results", "${results.size} found across all folders and sites", Modifier.padding(horizontal = 4.dp)) }
                                    if (results.isEmpty()) item {
                                        ToolEmpty(Icons.Rounded.Key, "Nothing found", "Try a site name like \"facebook\", a username, or part of a web address.", Color(0xFF6C47E0))
                                    }
                                    items(results, key = { it.id }) { p ->
                                        EntryRow(p, PassGroups.groupOf(p).name, p.id in weakIds, p.id in reusedIds,
                                            p.id in selected, selected.isNotEmpty(),
                                            onOpen = { showing = p },
                                            onCopyUser = { copySecret(ctx, "username", p.username); vm.say("Username copied") },
                                            onCopyPass = { copySecret(ctx, "password", p.password); vm.say("Password copied (cleared in 30 s)") },
                                            onToggleFav = { save(items.map { if (it.id == p.id) it.copy(favorite = !it.favorite) else it }) },
                                            onMove = { moveFor = listOf(p.id) },
                                            onEdit = { editing = p },
                                            onDelete = { save(items.filter { it.id != p.id }); vm.say("Deleted") },
                                            onToggleSelect = { selected = if (p.id in selected) selected - p.id else selected + p.id })
                                    }
                                }
                                openGroup != null -> {
                                    item {
                                        GroupHeader(openGroup,
                                            onBack = { openKey = null },
                                            onAdd = { editing = newLogin() },
                                            onRename = { folderEdit = openGroup.id.name },
                                            onDeleteFolder = { folderDelete = openGroup.id.name })
                                    }
                                    if (openGroup.items.isEmpty()) item {
                                        ToolEmpty(Icons.Rounded.FolderOpen, "This folder is empty",
                                            "Long-press any password and choose \"Move to folder\", or tap Add password to put a new one here.",
                                            Color(0xFF6C47E0))
                                    }
                                    items(openGroup.items, key = { it.id }) { p ->
                                        EntryRow(p, null, p.id in weakIds, p.id in reusedIds,
                                            p.id in selected, selected.isNotEmpty(),
                                            onOpen = { showing = p },
                                            onCopyUser = { copySecret(ctx, "username", p.username); vm.say("Username copied") },
                                            onCopyPass = { copySecret(ctx, "password", p.password); vm.say("Password copied (cleared in 30 s)") },
                                            onToggleFav = { save(items.map { if (it.id == p.id) it.copy(favorite = !it.favorite) else it }) },
                                            onMove = { moveFor = listOf(p.id) },
                                            onEdit = { editing = p },
                                            onDelete = { save(items.filter { it.id != p.id }); vm.say("Deleted") },
                                            onToggleSelect = { selected = if (p.id in selected) selected - p.id else selected + p.id })
                                    }
                                }
                                else -> {
                                    if (logins.isEmpty() && folderNames.isEmpty()) item {
                                        ToolEmpty(Icons.Rounded.Key, "No passwords yet",
                                            "Tap Add password below, or import them from Google Passwords (⋮ → Import). They will group themselves by site and app.",
                                            Color(0xFF6C47E0))
                                    }
                                    if (favorites.isNotEmpty()) {
                                        item { ToolSection("★ Favourites", null, Modifier.padding(horizontal = 4.dp)) }
                                        items(favorites, key = { "fav" + it.id }) { p ->
                                            EntryRow(p, PassGroups.groupOf(p).name, p.id in weakIds, p.id in reusedIds,
                                                p.id in selected, selected.isNotEmpty(),
                                                onOpen = { showing = p },
                                                onCopyUser = { copySecret(ctx, "username", p.username); vm.say("Username copied") },
                                                onCopyPass = { copySecret(ctx, "password", p.password); vm.say("Password copied (cleared in 30 s)") },
                                                onToggleFav = { save(items.map { if (it.id == p.id) it.copy(favorite = !it.favorite) else it }) },
                                                onMove = { moveFor = listOf(p.id) },
                                                onEdit = { editing = p },
                                                onDelete = { save(items.filter { it.id != p.id }); vm.say("Deleted") },
                                                onToggleSelect = { selected = if (p.id in selected) selected - p.id else selected + p.id })
                                        }
                                    }
                                    item {
                                        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Box(Modifier.weight(1f)) { ToolSection("Your folders", "Folders you made — they win over automatic grouping") }
                                            TextButton(onClick = { folderEdit = "" }) {
                                                Icon(Icons.Rounded.CreateNewFolder, null, Modifier.size(18.dp))
                                                Text("  New", fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                    val folderGroups = groups.filter { it.id.customFolder }
                                    if (folderGroups.isEmpty()) item {
                                        Row(
                                            Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
                                                .background(MaterialTheme.colorScheme.surfaceContainer)
                                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(22.dp))
                                                .clickable { folderEdit = "" }.padding(14.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            ToolIconTile(Icons.Rounded.CreateNewFolder, Color(0xFF6C47E0), 42.dp)
                                            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                                                Text("Make your own folders", fontWeight = FontWeight.ExtraBold, fontSize = 14.5.sp)
                                                Text("Like \"Banking\" or \"Work\". Long-press passwords to move them in.", fontSize = 12.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                            Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                    items(folderGroups.chunked(2), key = { it.first().id.key }) { row ->
                                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            row.forEach { g ->
                                                Box(Modifier.weight(1f)) {
                                                    GroupTile(g, g.items.count { it.id in weakIds || it.id in reusedIds },
                                                        onOpen = { openKey = g.id.key },
                                                        onRename = { folderEdit = g.id.name },
                                                        onDeleteFolder = { folderDelete = g.id.name })
                                                }
                                            }
                                            if (row.size == 1) Box(Modifier.weight(1f))
                                        }
                                    }
                                    val siteGroups = groups.filter { !it.id.customFolder }
                                    if (siteGroups.isNotEmpty()) {
                                        item { ToolSection("Sites & apps", "Grouped automatically — tap a tile to see its logins", Modifier.padding(horizontal = 4.dp)) }
                                        items(siteGroups.chunked(2), key = { it.first().id.key }) { row ->
                                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                                row.forEach { g ->
                                                    Box(Modifier.weight(1f)) {
                                                        GroupTile(g, g.items.count { it.id in weakIds || it.id in reusedIds },
                                                            onOpen = { openKey = g.id.key }, onRename = null, onDeleteFolder = null)
                                                    }
                                                }
                                                if (row.size == 1) Box(Modifier.weight(1f))
                                            }
                                        }
                                    }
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
            if (selected.isNotEmpty() && tab == 0) {
                Row(
                    Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(start = 16.dp, end = 16.dp, bottom = 92.dp)
                        .fillMaxWidth().clip(RoundedCornerShape(24.dp))
                        .background(Brush.horizontalGradient(listOf(Color(0xFF6C47E0), Color(0xFF3D5AFE))))
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("${selected.size} selected", color = Color.White, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
                    TextButton(onClick = { moveFor = selected.toList() }) {
                        Icon(Icons.Rounded.Folder, null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Text("  Move to folder", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                    TextButton(onClick = { selected = emptySet() }) { Text("Clear", color = Color.White) }
                }
            }
            if (tab != 2) ExtendedFloatingActionButton(
                onClick = { if (tab == 1) ask = "addcode" else editing = newLogin() },
                icon = { Icon(Icons.Rounded.Add, null) }, text = { Text(if (tab == 1) "Add 2FA" else "Add password") },
                containerColor = Color(0xFF6C47E0), contentColor = Color.White,
                modifier = Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(20.dp)
            )
        }
    }

    // ---------------- dialogs

    showing?.let { p ->
        var reveal by remember(p.id) { mutableStateOf(false) }
        val group = PassGroups.groupOf(p)
        AlertDialog(
            onDismissRequest = { showing = null },
            title = { Text(p.title) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SiteTile(group.name, group.domain.ifBlank { p.host }, p.appPackage, 40.dp, group.customFolder)
                        Column(Modifier.weight(1f).padding(start = 10.dp)) {
                            Text(group.name, fontWeight = FontWeight.ExtraBold, fontSize = 14.5.sp)
                            Text(if (group.customFolder) "Your folder" else "Grouped automatically",
                                fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = {
                            save(items.map { if (it.id == p.id) it.copy(favorite = !it.favorite) else it })
                            showing = p.copy(favorite = !p.favorite)
                        }) {
                            Icon(if (p.favorite) Icons.Rounded.Star else Icons.Rounded.StarBorder, "Favourite",
                                tint = if (p.favorite) Color(0xFFF2B705) else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    if (p.id in weakIds || p.id in reusedIds) Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                            .background(Color(0xFFE5484D).copy(alpha = 0.12f)).padding(11.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Warning, null, tint = Color(0xFFE5484D), modifier = Modifier.size(19.dp))
                        Text(
                            when {
                                p.id in weakIds && p.id in reusedIds -> "  This password is weak and used on another account too."
                                p.id in weakIds -> "  This password is weak — consider a longer one."
                                else -> "  This password is also used on another account."
                            },
                            fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold
                        )
                    }
                    if (p.username.isNotBlank()) SecretRow("Username", p.username, true) { copySecret(ctx, "username", p.username); vm.say("Copied") }
                    if (p.password.isNotBlank()) SecretRow("Password", if (reveal) p.password else "••••••••••", true) { copySecret(ctx, "password", p.password); vm.say("Copied (cleared in 30 s)") }
                    if (p.password.isNotBlank()) Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { reveal = !reveal }) { Text(if (reveal) "Hide" else "Show password") }
                        StrengthBar(PassVault.strength(p.password), Modifier.weight(1f))
                    }
                    p.custom.forEach { f ->
                        SecretRow(f.label.ifBlank { "Extra field" }, if (f.secret && !reveal) "••••••••" else f.value, true) {
                            copySecret(ctx, f.label.ifBlank { "field" }, f.value); vm.say("Copied")
                        }
                    }
                    if (p.totp.isNotBlank()) LiveCode(p) { copySecret(ctx, "code", PassVault.code(p)); vm.say("Code copied") }
                    if (p.url.isNotBlank() && !p.url.startsWith("androidapp://", true)) SecretRow("Website", p.url, false) { vm.page = null; vm.openWeb(p.url) }
                    if (p.appPackage.isNotBlank()) Text("App: ${PassGroups.appName(p.appPackage)} (${p.appPackage})", fontSize = 12.sp)
                    if (p.notes.isNotBlank()) { Text("Notes", fontWeight = FontWeight.SemiBold); Text(p.notes, fontSize = 14.sp) }
                    TextButton(onClick = { moveFor = listOf(p.id); showing = null }) {
                        Icon(Icons.Rounded.Folder, null, Modifier.size(18.dp)); Text("  Move to folder…", fontWeight = FontWeight.Bold)
                    }
                    Text("Changed " + java.text.DateFormat.getDateInstance().format(java.util.Date(p.updated)), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = { TextButton(onClick = { editing = p; showing = null }) { Text("Edit") } },
            dismissButton = {
                TextButton(onClick = { save(items.filter { it.id != p.id }); showing = null; vm.say("Deleted") }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            }
        )
    }
    editing?.let { e -> EditDialog(e, folderNames, items, onClose = { editing = null }) { item ->
        val clean = item.copy(folder = PassGroups.customFolderOf(item))
        save(items.filter { it.id != clean.id } + clean.copy(updated = System.currentTimeMillis()))
        if (clean.folder.isNotBlank() && folderNames.none { it.equals(clean.folder, true) }) saveFolders(rememberedFolders + clean.folder)
        editing = null; vm.say("Saved")
    } }
    moveFor?.let { ids ->
        AlertDialog(
            onDismissRequest = { moveFor = null },
            title = { Text(if (ids.size == 1) "Move login" else "Move ${ids.size} logins") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    MoveOption(Icons.Rounded.AutoAwesome, "Automatic group", "By site or app — Facebook, Google…") { applyFolder(ids, "") }
                    folderNames.forEach { name ->
                        val count = items.count { PassGroups.customFolderOf(it).equals(name, true) }
                        MoveOption(Icons.Rounded.Folder, name, if (count == 1) "1 login" else "$count logins") { applyFolder(ids, name) }
                    }
                    MoveOption(Icons.Rounded.CreateNewFolder, "New folder…", "Make a folder and move straight into it") { folderEdit = "" }
                }
            },
            confirmButton = { },
            dismissButton = { TextButton(onClick = { moveFor = null }) { Text("Cancel") } }
        )
    }
    folderEdit?.let { old ->
        var name by remember(old) { mutableStateOf(old) }
        val clean = name.trim()
        val problem = when {
            clean.isBlank() -> null
            PassGroups.isLegacyFolder(clean) -> "\"$clean\" is a name LinkBin uses itself — pick another."
            folderNames.any { it.equals(clean, true) && !it.equals(old, true) } -> "You already have a folder called \"$clean\"."
            else -> null
        }
        AlertDialog(
            onDismissRequest = { folderEdit = null },
            title = { Text(if (old.isBlank()) "New folder" else "Rename folder") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(name, { name = it }, singleLine = true, label = { Text("Folder name") },
                        placeholder = { Text("e.g. Banking, Work, Family") })
                    if (problem != null) Text(problem, fontSize = 12.5.sp, color = MaterialTheme.colorScheme.error)
                    else Text("Passwords in this folder stay here instead of grouping by site. Nothing is moved or deleted by renaming.",
                        fontSize = 12.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = {
                TextButton(enabled = clean.isNotBlank() && problem == null, onClick = {
                    if (old.isBlank()) {
                        if (folderNames.none { it.equals(clean, true) }) saveFolders(rememberedFolders + clean)
                        val pending = moveFor
                        folderEdit = null
                        if (pending != null) applyFolder(pending, clean) else vm.say("Folder \"$clean\" created")
                    } else {
                        save(items.map { if (PassGroups.customFolderOf(it).equals(old, true)) it.copy(folder = clean) else it })
                        saveFolders(rememberedFolders.map { if (it.equals(old, true)) clean else it }
                            .let { if (it.any { n -> n.equals(clean, true) }) it else it + clean })
                        if (openKey == "folder:" + old.lowercase()) openKey = "folder:" + clean.lowercase()
                        folderEdit = null; vm.say("Folder renamed")
                    }
                }) { Text(if (old.isBlank()) "Create" else "Rename") }
            },
            dismissButton = { TextButton(onClick = { folderEdit = null }) { Text("Cancel") } }
        )
    }
    folderDelete?.let { name ->
        val count = items.count { PassGroups.customFolderOf(it).equals(name, true) }
        AlertDialog(
            onDismissRequest = { folderDelete = null },
            title = { Text("Delete folder \"$name\"?") },
            text = {
                Text(if (count == 0) "The folder is empty, so nothing else changes."
                    else "Its $count ${if (count == 1) "login is" else "logins are"} not deleted — they go back to grouping by site and app.")
            },
            confirmButton = {
                TextButton(onClick = {
                    save(items.map { if (PassGroups.customFolderOf(it).equals(name, true)) it.copy(folder = "") else it })
                    saveFolders(rememberedFolders.filterNot { it.equals(name, true) })
                    if (openKey == "folder:" + name.lowercase()) openKey = null
                    folderDelete = null; vm.say("Folder deleted")
                }) { Text("Delete folder", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { folderDelete = null }) { Text("Keep") } }
        )
    }
    importSummary?.let { summary ->
        AlertDialog(
            onDismissRequest = { importSummary = null },
            title = { Text("Import finished") },
            text = { Text(summary) },
            confirmButton = { TextButton(onClick = { importSummary = null }) { Text("Done") } }
        )
    }
    when (ask) {
        "importhelp" -> AlertDialog(
            onDismissRequest = { ask = null },
            title = { Text("Import passwords") },
            text = { Text("Google Passwords: open passwords.google.com (or Chrome → Settings → Password Manager) → Settings → Export passwords. Then pick that .csv file here. Chrome, Samsung Pass, Bitwarden, 1Password, LastPass and Firefox CSV files work too.\n\nImported passwords group themselves by site and app — all your Facebook logins under Facebook, Google under Google. Delete the .csv after importing; it is not encrypted.") },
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
                        else {
                            save((items + got).distinctBy { it.id })
                            val restored = PassGroups.folderNames(got)
                            if (restored.isNotEmpty()) saveFolders((rememberedFolders + restored).distinctBy { it.lowercase() })
                            ask = null; vm.say("Restored ${got.size} items")
                        }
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

// ---------------- pieces

/**
 * Guided autofill setup. Shows the real system status (never a fake "on"):
 * Android 11+ tells us exactly which service is chosen; Android 8–10 only
 * says whether one is on, and the card says that honestly.
 */
@Composable
private fun AutofillCard(sdkOk: Boolean, anyOn: Boolean?, ours: Boolean?, noScreenLock: Boolean, onEnable: () -> Unit) {
    if (ours == true) {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
                .background(Color(0xFF2E9E5B).copy(alpha = 0.13f))
                .border(1.dp, Color(0xFF2E9E5B).copy(alpha = 0.4f), RoundedCornerShape(22.dp))
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.CheckCircle, null, tint = Color(0xFF2E9E5B), modifier = Modifier.size(22.dp))
            Column(Modifier.weight(1f).padding(start = 10.dp)) {
                Text("Autofill is on", fontWeight = FontWeight.ExtraBold, fontSize = 14.5.sp)
                Text("LinkBin fills your logins in apps and browsers, after fingerprint or PIN.",
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            TextButton(onClick = onEnable) { Text("Manage", fontWeight = FontWeight.Bold) }
        }
        return
    }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp))
            .background(Brush.linearGradient(listOf(ToolNavy, Color(0xFF2A1B5E), Color(0xFF6C47E0))))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ToolIconTile(Icons.Rounded.Password, Color(0xFF8B7CFF), 44.dp)
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text(
                    when {
                        !sdkOk -> "Autofill needs Android 8 or newer"
                        anyOn == true && ours == false -> "Another app is filling your passwords"
                        anyOn == true -> "An autofill service is on"
                        else -> "Fill passwords everywhere"
                    },
                    color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 16.5.sp
                )
                Text(
                    when {
                        !sdkOk -> "This phone's Android is too old for autofill. You can still copy passwords from here."
                        anyOn == true && ours == false -> "Switch to LinkBin so your vault fills logins in apps and browsers."
                        anyOn == true -> "Android 8–10 doesn't say which one. If LinkBin doesn't offer logins, pick it below."
                        else -> "Turn LinkBin on as your autofill service — one tap, then pick LinkBin."
                    },
                    color = Color(0xFFD9D2F5), fontSize = 12.5.sp, lineHeight = 17.sp
                )
            }
        }
        if (sdkOk) {
            Text("1. Tap the button   2. Choose \"LinkBin passwords\"   3. Open any app or site and tap a login box",
                color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, lineHeight = 17.sp)
            Box(Modifier.padding(top = 2.dp)) {
                ToolGradientButton("Turn on LinkBin autofill", Icons.Rounded.Password, Color(0xFF3D5AFE), Color(0xFF00A8A8)) { onEnable() }
            }
            Text("Honest limits: a few apps and sites block autofill or hide their login boxes from Android — no password app can fill those. When Android does ask LinkBin, you can always pick a login by hand from \"choose a login\".",
                color = Color(0xFFCFC6F2), fontSize = 11.5.sp, lineHeight = 16.sp)
            if (noScreenLock) Text("No screen lock is set on this phone, so autofill can't ask for a fingerprint or PIN first. Setting one protects your vault.",
                color = Color(0xFFFFD9A8), fontSize = 11.5.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

/**
 * Site/app tile: the real favicon when there is a domain, the installed app's
 * icon for app logins, a folder glyph for custom folders, and only then a
 * coloured initial tile.
 */
@Composable
private fun SiteTile(name: String, domain: String, app: String, size: Dp = 52.dp, customFolder: Boolean = false) {
    val ctx = LocalContext.current
    val color = toolColorFor(name.ifBlank { "?" })
    Box(
        Modifier.size(size).clip(RoundedCornerShape(size * 0.32f))
            .background(
                if (domain.isNotBlank() && !customFolder) Brush.linearGradient(listOf(Color.White, Color(0xFFF1F0FA)))
                else Brush.linearGradient(listOf(color.copy(alpha = 0.75f), color))
            )
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f), RoundedCornerShape(size * 0.32f)),
        contentAlignment = Alignment.Center
    ) {
        when {
            customFolder -> Icon(Icons.Rounded.Folder, null, tint = Color.White, modifier = Modifier.size(size * 0.52f))
            domain.isNotBlank() -> {
                var failed by remember(domain) { mutableStateOf(false) }
                if (failed) Text(name.trim().take(1).uppercase().ifBlank { "?" }, color = color,
                    fontWeight = FontWeight.ExtraBold, fontSize = (size.value * 0.42f).sp)
                else AsyncImage(
                    "https://www.google.com/s2/favicons?sz=128&domain=" + domain, null,
                    Modifier.size(size * 0.62f), onError = { failed = true }
                )
            }
            app.isNotBlank() -> {
                val bmp = remember(app) {
                    try {
                        val d = ctx.packageManager.getApplicationIcon(app)
                        val b = Bitmap.createBitmap(120, 120, Bitmap.Config.ARGB_8888)
                        val c = Canvas(b); d.setBounds(0, 0, 120, 120); d.draw(c); b
                    } catch (e: Exception) { null }
                }
                if (bmp != null) Image(bmp.asImageBitmap(), null, Modifier.size(size * 0.74f))
                else Icon(Icons.Rounded.Apps, null, tint = Color.White, modifier = Modifier.size(size * 0.5f))
            }
            else -> Text(name.trim().take(1).uppercase().ifBlank { "?" }, color = Color.White,
                fontWeight = FontWeight.ExtraBold, fontSize = (size.value * 0.42f).sp)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GroupTile(
    group: PassGroups.PassGroup, warnCount: Int,
    onOpen: () -> Unit, onRename: (() -> Unit)?, onDeleteFolder: (() -> Unit)?
) {
    var menu by remember { mutableStateOf(false) }
    Box {
        Column(
            Modifier.fillMaxWidth().height(126.dp).clip(RoundedCornerShape(24.dp))
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(24.dp))
                .combinedClickable(onClick = onOpen, onLongClick = { if (onRename != null) menu = true })
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Box {
                SiteTile(group.id.name, group.id.domain, group.id.app, 50.dp, group.id.customFolder)
                Box(
                    Modifier.align(Alignment.TopEnd).clip(RoundedCornerShape(50))
                        .background(Color(0xFF6C47E0)).padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text("${group.count}", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                }
                if (warnCount > 0) Box(
                    Modifier.align(Alignment.BottomEnd).size(15.dp).clip(CircleShape)
                        .background(Color(0xFFF2A60D)).border(2.dp, MaterialTheme.colorScheme.surfaceContainer, CircleShape),
                    contentAlignment = Alignment.Center
                ) { Text("!", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold) }
            }
            Text(group.id.name, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                when {
                    group.id.customFolder -> if (group.count == 1) "Your folder · 1 login" else "Your folder · ${group.count} logins"
                    group.id.domain.isNotBlank() -> group.id.domain
                    group.id.app.isNotBlank() -> "App · " + PassGroups.appName(group.id.app)
                    group.id.key == "misc" -> "No site or app saved"
                    else -> if (group.count == 1) "1 login" else "${group.count} logins"
                } + if (warnCount > 0) " · $warnCount to fix" else "",
                fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
        if (onRename != null) DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            DropdownMenuItem(text = { Text("Open folder") }, leadingIcon = { Icon(Icons.Rounded.FolderOpen, null) },
                onClick = { menu = false; onOpen() })
            DropdownMenuItem(text = { Text("Rename folder") }, leadingIcon = { Icon(Icons.Rounded.Edit, null) },
                onClick = { menu = false; onRename() })
            DropdownMenuItem(text = { Text("Delete folder") }, leadingIcon = { Icon(Icons.Rounded.Delete, null) },
                onClick = { menu = false; onDeleteFolder?.invoke() })
        }
    }
}

@Composable
private fun GroupHeader(
    group: PassGroups.PassGroup,
    onBack: () -> Unit, onAdd: () -> Unit, onRename: () -> Unit, onDeleteFolder: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp))
            .background(Brush.linearGradient(listOf(ToolNavy, Color(0xFF2A1B5E), Color(0xFF6C47E0))))
            .padding(horizontal = 12.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) { Icon(Icons.Rounded.ArrowBack, "Back to all passwords", tint = Color.White) }
        SiteTile(group.id.name, group.id.domain, group.id.app, 52.dp, group.id.customFolder)
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(group.id.name, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 19.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                (if (group.count == 1) "1 login" else "${group.count} logins") + " · " +
                    when {
                        group.id.customFolder -> "your folder"
                        group.id.domain.isNotBlank() -> group.id.domain
                        group.id.app.isNotBlank() -> PassGroups.appName(group.id.app)
                        else -> "grouped automatically"
                    },
                color = Color(0xFFD9D2F5), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
        if (group.id.customFolder) {
            IconButton(onClick = onRename) { Icon(Icons.Rounded.Edit, "Rename folder", tint = Color.White) }
            IconButton(onClick = onDeleteFolder) { Icon(Icons.Rounded.Delete, "Delete folder", tint = Color.White) }
        }
        Box(
            Modifier.size(42.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.16f)).clickable(onClick = onAdd),
            contentAlignment = Alignment.Center
        ) { Icon(Icons.Rounded.Add, "Add a login here", tint = Color.White) }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun EntryRow(
    p: PassItem, groupName: String?, weak: Boolean, reused: Boolean,
    selected: Boolean, selectionMode: Boolean,
    onOpen: () -> Unit, onCopyUser: () -> Unit, onCopyPass: () -> Unit,
    onToggleFav: () -> Unit, onMove: () -> Unit, onEdit: () -> Unit,
    onDelete: () -> Unit, onToggleSelect: () -> Unit
) {
    var menu by remember(p.id) { mutableStateOf(false) }
    val auto = PassGroups.groupOf(p.copy(folder = ""))
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
            .background(if (selected) Color(0xFF6C47E0).copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceContainer)
            .border(1.dp, if (selected) Color(0xFF6C47E0) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(22.dp))
            .combinedClickable(onClick = { if (selectionMode) onToggleSelect() else onOpen() }, onLongClick = onToggleSelect)
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (selectionMode) Box(
            Modifier.size(48.dp).clip(CircleShape)
                .background(if (selected) Color(0xFF6C47E0) else MaterialTheme.colorScheme.surfaceContainerHigh)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (selected) Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(24.dp))
            else Text(p.title.trim().take(1).uppercase().ifBlank { "?" }, fontWeight = FontWeight.ExtraBold)
        } else SiteTile(auto.name, auto.domain.ifBlank { p.host }, p.appPackage, 48.dp)
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(p.title, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, maxLines = 1,
                    overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                if (p.favorite) Icon(Icons.Rounded.Star, null, tint = Color(0xFFF2B705), modifier = Modifier.size(16.dp).padding(start = 2.dp))
            }
            Text(
                listOfNotNull(groupName, p.username.ifBlank { p.host.ifBlank { PassGroups.appName(p.appPackage) } }.ifBlank { null })
                    .joinToString(" · "),
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            if (p.password.isNotBlank()) Row(
                Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically
            ) {
                val lvl = PassVault.strength(p.password)
                val c = when (lvl) { 0, 1 -> Color(0xFFE5484D); 2 -> Color(0xFFF2A60D); 3 -> Color(0xFF2E9E5B); else -> Color(0xFF12857A) }
                repeat(5) { i ->
                    Box(Modifier.size(width = 16.dp, height = 5.dp).clip(RoundedCornerShape(3.dp))
                        .background(if (i <= lvl) c else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)))
                }
                Text(" " + when (lvl) { 0, 1 -> "Weak"; 2 -> "OK"; 3 -> "Strong"; else -> "Very strong" },
                    fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = c)
                if (reused) Text(" · reused", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFFF76B15))
            }
        }
        if (!selectionMode) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.size(36.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .clickable(onClick = onCopyUser), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Person, "Copy username", modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                }
                Box(Modifier.size(36.dp).clip(CircleShape).background(Color(0xFF6C47E0).copy(alpha = 0.14f))
                    .clickable(onClick = onCopyPass), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Key, "Copy password", modifier = Modifier.size(18.dp), tint = Color(0xFF6C47E0))
                }
            }
            Box {
                IconButton(onClick = { menu = true }, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Rounded.MoreVert, "More for ${p.title}", modifier = Modifier.size(20.dp))
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text("Open") }, leadingIcon = { Icon(Icons.Rounded.Key, null) },
                        onClick = { menu = false; onOpen() })
                    DropdownMenuItem(text = { Text("Edit") }, leadingIcon = { Icon(Icons.Rounded.Edit, null) },
                        onClick = { menu = false; onEdit() })
                    DropdownMenuItem(text = { Text("Move to folder…") }, leadingIcon = { Icon(Icons.Rounded.Folder, null) },
                        onClick = { menu = false; onMove() })
                    DropdownMenuItem(text = { Text(if (p.favorite) "Remove from favourites" else "Add to favourites") },
                        leadingIcon = { Icon(if (p.favorite) Icons.Rounded.Star else Icons.Rounded.StarBorder, null) },
                        onClick = { menu = false; onToggleFav() })
                    DropdownMenuItem(text = { Text("Select") }, leadingIcon = { Icon(Icons.Rounded.CheckCircle, null) },
                        onClick = { menu = false; onToggleSelect() })
                    DropdownMenuItem(text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                        leadingIcon = { Icon(Icons.Rounded.Delete, null) },
                        onClick = { menu = false; onDelete() })
                }
            }
        }
    }
}

@Composable
private fun MoveOption(icon: ImageVector, title: String, detail: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ToolIconTile(icon, Color(0xFF6C47E0), 38.dp)
        Column(Modifier.weight(1f).padding(start = 11.dp)) {
            Text(title, fontWeight = FontWeight.ExtraBold, fontSize = 14.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (detail.isNotBlank()) Text(detail, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SecretRow(label: String, value: String, copy: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(17.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f), RoundedCornerShape(17.dp))
            .clickable(onClick = onClick).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(label.uppercase(), fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
            Text(value, fontFamily = FontFamily.Monospace, fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Box(Modifier.size(34.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.13f)), contentAlignment = Alignment.Center) {
            Icon(if (copy) Icons.Rounded.ContentCopy else Icons.Rounded.OpenInNew, null, Modifier.size(17.dp), tint = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun StrengthBar(level: Int, modifier: Modifier) {
    ToolStrength(level, modifier)
}

@Composable
private fun LiveCode(p: PassItem, onCopy: () -> Unit) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(p.id) { while (true) { now = System.currentTimeMillis(); delay(500) } }
    val left = p.period - ((now / 1000) % p.period)
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
            .background(Brush.linearGradient(listOf(ToolNavy, Color(0xFF5840AA))))
            .clickable(onClick = onCopy).padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(PassVault.code(p, now).chunked(3).joinToString(" "), fontFamily = FontFamily.Monospace,
                fontSize = 27.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
            Text("Tap to copy · new code in ${left}s", fontSize = 11.sp, color = Color(0xFFD9D2F5))
        }
        Box(contentAlignment = Alignment.Center) {
            CircularProgressIndicator(progress = { left / p.period.toFloat() }, modifier = Modifier.size(40.dp),
                color = if (left <= 5) Color(0xFFFF8A80) else Color(0xFF5EEAD4), trackColor = Color.White.copy(alpha = 0.18f))
            Text("$left", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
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
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1.3f)) {
                    ToolGradientButton("Scan QR code", Icons.Rounded.QrCodeScanner, Color(0xFF5840AA), Color(0xFF3D5AFE)) { onScan() }
                }
                OutlinedButton(onClick = onAdd, modifier = Modifier.weight(1f).height(54.dp), shape = RoundedCornerShape(18.dp)) {
                    Icon(Icons.Rounded.Keyboard, null, modifier = Modifier.size(18.dp)); Text("  Enter key", fontWeight = FontWeight.Bold)
                }
            }
        }
        if (codes.isEmpty()) item {
            ToolEmpty(Icons.Rounded.QrCodeScanner, "No 2FA codes yet",
                "When a site shows a QR code for an authenticator app, scan it here and your codes live safely in the vault.", Color(0xFF5840AA))
        }
        if (codes.isNotEmpty()) item {
            ToolSearch(find, { find = it }, "Search codes · ${matches.size} accounts")
        }
        items(matches, key = { it.id }) { p ->
            val auto = PassGroups.groupOf(p.copy(folder = ""))
            Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(24.dp)).clickable { onOpen(p) }) {
                Column(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(Color(0xFF5840AA).copy(alpha = 0.14f), MaterialTheme.colorScheme.surfaceContainer))).padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SiteTile(auto.name, auto.domain.ifBlank { p.host }, p.appPackage, 44.dp)
                        Column(Modifier.weight(1f).padding(start = 11.dp)) {
                            Text(p.title, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (p.username.isNotBlank()) Text(p.username, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                        }
                        Box(Modifier.clip(RoundedCornerShape(50)).background(Color(0xFF5840AA).copy(alpha = 0.13f)).padding(horizontal = 9.dp, vertical = 4.dp)) {
                            Text("2FA", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF5840AA))
                        }
                    }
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
    val scoreColor = if (score > 70) Color(0xFF2E9E5B) else if (score > 40) Color(0xFFF2A60D) else Color(0xFFE5484D)
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(30.dp))
                    .background(Brush.linearGradient(listOf(ToolNavy, Color(0xFF123A6B), Color(0xFF18559B))))
                    .padding(18.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ToolRing(score / 100f, scoreColor, "$score", "health score", size = 118.dp, dark = true)
                    Column(Modifier.weight(1f).padding(start = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Password health", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 19.sp)
                        Text(
                            when {
                                withPass.isEmpty() -> "Add passwords and LinkBin will keep an eye on them here."
                                score > 70 -> "Looking good. A few small fixes and your vault is in great shape."
                                score > 40 -> "Some passwords need attention — start with the weak ones below."
                                else -> "Several passwords are weak or reused. Fix them below to stay safe."
                            },
                            color = Color(0xFFCFE2F5), fontSize = 12.5.sp, lineHeight = 17.sp
                        )
                        Box(Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.13f)).padding(horizontal = 10.dp, vertical = 4.dp)) {
                            Text("${withPass.size} passwords checked", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ToolStat(Icons.Rounded.Warning, "Weak", "${weak.size}", "passwords", Color(0xFFE5484D), Modifier.weight(1f))
                ToolStat(Icons.Rounded.ContentCopy, "Reused", "${reused.size}", "passwords", Color(0xFFF76B15), Modifier.weight(1f))
                ToolStat(Icons.Rounded.History, "Old", "${old.size}", "over a year", Color(0xFF8259DC), Modifier.weight(1f))
            }
            if (weak.isEmpty() && reused.isEmpty() && old.isEmpty() && withPass.isNotEmpty()) {
                ToolEmpty(Icons.Rounded.Verified, "All clear", "No weak, reused or old passwords. Nice work!", Color(0xFF2E9E5B), Modifier.padding(top = 10.dp))
            }
        }
        listOf(
            Triple("Weak passwords", "Easy to guess — make them longer", weak),
            Triple("Used more than once", "One leak could open several accounts", reused),
            Triple("Not changed for a year", "Worth refreshing when you get a moment", old)
        ).forEach { (title, detail, list) ->
            if (list.isNotEmpty()) {
                item { ToolSection(title, detail) }
                items(list.distinctBy { it.id }, key = { title + it.id }) { p ->
                    val auto = PassGroups.groupOf(p.copy(folder = ""))
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.surfaceContainer)
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(20.dp))
                            .clickable { onOpen(p) }.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SiteTile(auto.name, auto.domain.ifBlank { p.host }, p.appPackage, 42.dp)
                        Column(Modifier.weight(1f).padding(horizontal = 11.dp)) {
                            Text(p.title, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(listOf(auto.name, p.username).filter { it.isNotBlank() }.distinct().joinToString(" · "),
                                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                            StrengthBar(PassVault.strength(p.password), Modifier.fillMaxWidth().padding(top = 5.dp))
                        }
                        Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun EditDialog(start: PassItem, folders: List<String>, others: List<PassItem>, onClose: () -> Unit, onSave: (PassItem) -> Unit) {
    var p by remember(start.id) { mutableStateOf(start.copy(folder = PassGroups.customFolderOf(start))) }
    var fields by remember(start.id) { mutableStateOf(start.custom) }
    var show by remember { mutableStateOf(false) }
    var gen by remember { mutableStateOf(false) }
    var len by remember { mutableStateOf(16f) }
    var sym by remember { mutableStateOf(true) }
    var upper by remember { mutableStateOf(true) }
    var digits by remember { mutableStateOf(true) }
    val reusedElsewhere = p.password.isNotBlank() && others.any { it.id != p.id && it.password == p.password }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(if (start.title.isBlank()) "New password" else "Edit") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val auto = PassGroups.groupOf(p.copy(folder = ""))
                    SiteTile(auto.name.ifBlank { p.title }, auto.domain.ifBlank { p.host }, p.appPackage, 44.dp)
                    Column(Modifier.weight(1f).padding(start = 11.dp)) {
                        Text(if (p.folder.isNotBlank()) "In folder \"${p.folder}\"" else "Groups under ${auto.name}",
                            fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("Worked out from the website, app or name below", fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { p = p.copy(favorite = !p.favorite) }) {
                        Icon(if (p.favorite) Icons.Rounded.Star else Icons.Rounded.StarBorder, "Favourite",
                            tint = if (p.favorite) Color(0xFFF2B705) else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                OutlinedTextField(p.title, { p = p.copy(title = it) }, singleLine = true, label = { Text("Name") },
                    placeholder = { Text("e.g. Facebook") })
                OutlinedTextField(p.url, { p = p.copy(url = it) }, singleLine = true, label = { Text("Website") },
                    placeholder = { Text("e.g. facebook.com") },
                    leadingIcon = { Icon(Icons.Rounded.Language, null, Modifier.size(19.dp)) })
                OutlinedTextField(p.username, { p = p.copy(username = it) }, singleLine = true, label = { Text("Username or email") })
                OutlinedTextField(p.password, { p = p.copy(password = it) }, singleLine = true, label = { Text("Password") },
                    visualTransformation = if (show) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = { IconButton(onClick = { show = !show }) { Icon(if (show) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, null) } })
                if (p.password.isNotBlank()) StrengthBar(PassVault.strength(p.password), Modifier.fillMaxWidth())
                if (p.password.isNotBlank() && PassVault.strength(p.password) <= 1) Text(
                    "Weak password — longer is stronger. The generator below makes a good one.",
                    fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFE5484D))
                if (reusedElsewhere) Text(
                    "This exact password is already used on another account in your vault.",
                    fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFF76B15))
                TextButton(onClick = { gen = !gen }) {
                    Icon(Icons.Rounded.AutoAwesome, null, modifier = Modifier.size(17.dp))
                    Text(if (gen) "  Hide generator" else "  Generate a strong password", fontWeight = FontWeight.Bold)
                }
                if (gen) Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
                        .background(Brush.linearGradient(listOf(Color(0xFF6C47E0).copy(alpha = 0.13f), MaterialTheme.colorScheme.surfaceContainer)))
                        .border(1.dp, Color(0xFF6C47E0).copy(alpha = 0.35f), RoundedCornerShape(22.dp)).padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ToolIconTile(Icons.Rounded.AutoAwesome, Color(0xFF6C47E0), 34.dp)
                        Column(Modifier.weight(1f).padding(start = 10.dp)) {
                            Text("Password generator", fontWeight = FontWeight.ExtraBold, fontSize = 14.5.sp)
                            Text("Made on this phone with a secure random generator", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Box(Modifier.clip(RoundedCornerShape(50)).background(Color(0xFF6C47E0).copy(alpha = 0.14f)).padding(horizontal = 10.dp, vertical = 4.dp)) {
                            Text("${len.toInt()} chars", fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF6C47E0))
                        }
                    }
                    Text("Length", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 6.dp))
                    Slider(len, { len = it }, valueRange = 8f..40f)
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Text("8", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                        Text("40", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    @Composable
                    fun GenToggle(label: String, on: Boolean, set: (Boolean) -> Unit) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(label, Modifier.weight(1f), fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
                            Switch(on, set)
                        }
                    }
                    GenToggle("Capital letters (ABC)", upper) { upper = it }
                    GenToggle("Numbers (123)", digits) { digits = it }
                    GenToggle("Symbols (!@#)", sym) { sym = it }
                    Box(Modifier.padding(top = 8.dp)) {
                        ToolGradientButton("Make one", Icons.Rounded.Refresh, Color(0xFF6C47E0), Color(0xFF3D5AFE)) {
                            p = p.copy(password = PassVault.generate(len.toInt(), upper, digits, sym)); show = true
                        }
                    }
                    if (p.password.isNotBlank()) StrengthBar(PassVault.strength(p.password), Modifier.fillMaxWidth().padding(top = 6.dp))
                }
                Text("Folder", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 4.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        ToolPill(selected = p.folder.isBlank(), onClick = { p = p.copy(folder = "") },
                            label = { Text("Automatic group") },
                            leadingIcon = { Icon(Icons.Rounded.AutoAwesome, null, Modifier.size(16.dp)) })
                    }
                    items(folders) { f ->
                        ToolPill(selected = p.folder.equals(f, true), onClick = { p = p.copy(folder = f) },
                            label = { Text(f) }, leadingIcon = { Icon(Icons.Rounded.Folder, null, Modifier.size(16.dp)) })
                    }
                }
                OutlinedTextField(p.folder, { p = p.copy(folder = it) }, singleLine = true,
                    label = { Text("…or type a new folder name") })
                OutlinedTextField(p.app, { p = p.copy(app = it) }, singleLine = true,
                    label = { Text("Android app (optional, for autofill)") },
                    placeholder = { Text("e.g. com.instagram.android") },
                    leadingIcon = { Icon(Icons.Rounded.Apps, null, Modifier.size(19.dp)) })
                OutlinedTextField(p.totp, { p = p.copy(totp = it) }, singleLine = true, label = { Text("2FA setup key (optional)") })
                OutlinedTextField(p.notes, { p = p.copy(notes = it) }, label = { Text("Notes") }, minLines = 2, maxLines = 6)
                Text("Extra fields", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 4.dp))
                Text("Anything else worth keeping with this login — a PIN, recovery email, security answer…",
                    fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                fields.forEachIndexed { i, f ->
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(f.label, { v -> fields = fields.mapIndexed { j, old -> if (j == i) old.copy(label = v) else old } },
                                singleLine = true, label = { Text("Label") }, modifier = Modifier.weight(1f))
                            IconButton(onClick = { fields = fields.mapIndexed { j, old -> if (j == i) old.copy(secret = !old.secret) else old } }) {
                                Icon(if (f.secret) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                                    if (f.secret) "Secret field" else "Make secret", modifier = Modifier.size(19.dp),
                                    tint = if (f.secret) Color(0xFF6C47E0) else MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = { fields = fields.filterIndexed { j, _ -> j != i } }) {
                                Icon(Icons.Rounded.Delete, "Remove field", modifier = Modifier.size(19.dp),
                                    tint = MaterialTheme.colorScheme.error)
                            }
                        }
                        OutlinedTextField(f.value, { v -> fields = fields.mapIndexed { j, old -> if (j == i) old.copy(value = v) else old } },
                            singleLine = true, label = { Text("Value") },
                            visualTransformation = if (f.secret && !show) PasswordVisualTransformation() else VisualTransformation.None,
                            modifier = Modifier.fillMaxWidth())
                    }
                }
                TextButton(onClick = { fields = fields + PassField() }) {
                    Icon(Icons.Rounded.Add, null, Modifier.size(18.dp)); Text("  Add a field", fontWeight = FontWeight.Bold)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(p.copy(
                        title = p.title.ifBlank { PassGroups.groupOf(p.copy(folder = "")).name },
                        custom = fields.filter { it.label.isNotBlank() || it.value.isNotBlank() }
                    ))
                },
                enabled = p.title.isNotBlank() || p.url.isNotBlank() || p.app.isNotBlank()
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("Cancel") } }
    )
}
