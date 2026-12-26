package com.blacklabs.linkbin.ui.settings

import com.blacklabs.linkbin.ui.common.ToolPill
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import com.blacklabs.linkbin.ui.theme.ornament
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.blacklabs.linkbin.InnerBackHandler
import com.blacklabs.linkbin.Page
import com.blacklabs.linkbin.R
import com.blacklabs.linkbin.ui.common.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import com.blacklabs.linkbin.ui.common.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.blacklabs.linkbin.QuickSaveNotification
import com.blacklabs.linkbin.VaultViewModel
import com.blacklabs.linkbin.ui.common.ChoiceDialog
import com.blacklabs.linkbin.ui.common.SectionHeader
import com.blacklabs.linkbin.ui.common.rememberExporter

/** Splits a search query or a row's keywords into plain words ("quick-save" -> quick, save). */
private val SettingsSearchSplit = Regex("[^\\p{L}\\p{N}]+")
private fun settingsSearchWords(text: String): List<String> =
    text.lowercase().split(SettingsSearchSplit).filter { it.isNotEmpty() }

private fun modeLabel(m: String) = when (m) {
    "tab" -> "In-app browser tab"
    "reader" -> "Built-in reader / preview"
    "default" -> "Use default"
    else -> "External browser"
}

@Composable
fun SettingsScreen(vm: VaultViewModel, padding: PaddingValues) {
    val ctx = LocalContext.current
    val prefs = vm.prefs
    val export = rememberExporter(vm)
    var themeDialog by remember { mutableStateOf(false) }
    var shareHelp by remember { mutableStateOf(false) }
    var headerDialog by remember { mutableStateOf(false) }
    var shortcutHelp by remember { mutableStateOf(false) }
    var shortcutsOpen by remember { mutableStateOf(false) }
    var openDialog by remember { mutableStateOf(false) }
    var rulesDialog by remember { mutableStateOf(false) }
    var capDialog by remember { mutableStateOf(false) }
    var pinDialog by remember { mutableStateOf(false) }
    var exportAll by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var searchFocused by remember { mutableStateOf(false) }
    val version = remember(ctx) { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName.orEmpty() }

    // Search matches a row's title, subtitle and the extra words listed for it.
    // Every meaningful word typed must match (so "app icon" and "icon app" both
    // work, and filler like "a"/"the"/"it" in "import a file" is ignored). A typed
    // word matches a keyword it starts ("back" finds Backup) or that keyword's
    // plural ("icons" finds App icon) — but not just any longer word, so
    // "facebook" does not match Fingerprint and "PIN" finds only the PIN rows.
    val queryTokens = remember(query) {
        val all = settingsSearchWords(query)
        all.filter { it.length > 1 && it !in setOf("the", "and", "for", "with", "you", "it") }
            .ifEmpty { all }
    }
    fun show(vararg words: String): Boolean {
        if (queryTokens.isEmpty()) return true
        val hay = words.flatMap { settingsSearchWords(it) }
        return queryTokens.all { token ->
            hay.any { word -> word.startsWith(token) || token == word + "s" || token == word + "es" }
        }
    }
    InnerBackHandler(enabled = query.isNotBlank()) { query = "" }

    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.importFrom(uri)
    }
    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            prefs.saveQuickNotification(true)
            QuickSaveNotification.show(ctx)
        }
    }
    val biometricAvailable = remember {
        BiometricManager.from(ctx).canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) == BiometricManager.BIOMETRIC_SUCCESS
    }

    // Live notification permission, re-read on ON_RESUME: if notifications
    // were allowed/blocked in Android Settings, the switch below must not
    // keep showing the old state.
    val (notifAllowed, refreshNotifAllowed) =
        com.blacklabs.linkbin.ui.common.rememberSystemSetting {
            androidx.core.app.NotificationManagerCompat.from(ctx).areNotificationsEnabled()
        }
    val quickOn = prefs.quickNotification && notifAllowed
    fun toggleQuick(on: Boolean) {
        if (on) {
            when {
                Build.VERSION.SDK_INT >= 33 &&
                    ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED ->
                    notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                !androidx.core.app.NotificationManagerCompat.from(ctx).areNotificationsEnabled() ->
                    try {
                        ctx.startActivity(
                            android.content.Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, ctx.packageName)
                        )
                    } catch (_: Exception) { }
                else -> { prefs.saveQuickNotification(true); QuickSaveNotification.show(ctx) }
            }
        } else { prefs.saveQuickNotification(false); QuickSaveNotification.hide(ctx) }
        refreshNotifAllowed()
    }
    val acct = vm.auth.account

    // Each section list covers every keyword of the rows under it (plus the section's
    // own title/subtitle words), so search can never match a row yet hide its section.
    val showAccount = show("account", "data", "sign in", "log in", "google", "facebook", "profile", "email",
        "guest", "linksouls", "sync", "chat", "backup", "backups", "restore", "drive", "phone", "file",
        "library", "moving", "export", "import", "transfer", "json", "csv", "html", "links", "anywhere",
        "duplicates", "skipped", "chrome", "bookmarks", "folder", "folders", "every")
    val showLook = show("make", "yours", "customizations", "theme", "themes", "look", "appearance", "fonts",
        "bottom bar", "home page", "icons", "tabs", "popups", "every", "app icon", "icon", "launcher",
        "shape", "colour", "color", "home screen", "home header", "header", "logo", "name", "search",
        "top", "screen")
    val showOpening = show("opening", "links", "open", "browser", "reader", "default", "way", "tap",
        "external", "tab", "preview", "built-in", "domain", "rules", "website", "per", "auto-tag",
        "auto-folder", "bin", "batch", "limit", "many", "once", "where", "takes")
    val showDetails = show("details", "offline", "fetch", "title", "titles", "description", "icon", "icons",
        "filled", "quietly", "background", "saving", "reader copy", "download", "read", "reading", "saved",
        "pages", "connection", "internet", "without", "no", "missing", "now", "links", "imported")
    val showQuick = show("quick", "save", "shortcuts", "shortcut", "home screen", "tools", "choose", "live",
        "clipboard", "copied", "link", "banner", "offer", "gentle", "notification", "quick-save", "shade",
        "button", "android", "blocked", "allow", "share", "sheet", "any app", "pick", "bin", "test",
        "anywhere", "tile", "quick settings", "one-tap", "saving", "one", "tap")
    val showSecurity = show("security", "lock", "vault", "pin", "keep", "yours", "ask", "opens", "returns",
        "bin", "code", "set", "change", "digits", "remove", "off", "turns", "also", "fingerprint", "face",
        "biometric", "unlock", "faster", "available", "device")
    val showAbout = show("about", "version", "features", "feature", "black labs", "what's new", "every",
        "guide", "story", "full", "tech", "linkbin", "made", "care")
    val nothingFound = !showAccount && !showLook && !showOpening && !showDetails && !showQuick && !showSecurity && !showAbout

    androidx.compose.runtime.CompositionLocalProvider(LocalSettingsStyle provides (prefs.custom("settings.style", "cards") to prefs.custom("settings.icons", "squares"))) {
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 8.dp, bottom = padding.calculateBottomPadding() + 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            // Compact premium header: gear chip + title, a short subtitle that always
            // wraps in full, then a filled search pill. Nothing here has a fixed
            // height or a one-line cap, so large font scales grow instead of clipping.
            val cs = MaterialTheme.colorScheme
            val keyboard = LocalSoftwareKeyboardController.current
            Column(Modifier.fillMaxWidth().padding(top = 2.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(42.dp).clip(RoundedCornerShape(14.dp))
                            .background(Brush.linearGradient(listOf(cs.primary, cs.tertiary))),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Settings, null, tint = Color.White, modifier = Modifier.size(23.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    com.blacklabs.linkbin.ui.common.TabTitle(
                        "Settings", Modifier.weight(1f), MaterialTheme.typography.headlineSmall
                    )
                }
                Text(
                    "Your account, look & rules — everything LinkBin in one place.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth().padding(top = 7.dp)
                )
                Spacer(Modifier.height(12.dp))
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = cs.surfaceContainerLowest,
                    shadowElevation = if (searchFocused) 6.dp else 2.dp,
                    border = BorderStroke(
                        if (searchFocused) 1.5.dp else 1.dp,
                        if (searchFocused) cs.primary else cs.outline.copy(alpha = 0.28f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 56.dp)
                            .padding(start = 8.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier.size(38.dp).clip(CircleShape).background(cs.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Search, null, tint = cs.onPrimaryContainer, modifier = Modifier.size(21.dp))
                        }
                        Box(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                            // Short placeholder, free to wrap: it is never ellipsised,
                            // however large the font scale gets.
                            if (query.isEmpty()) Text(
                                "Search settings",
                                style = MaterialTheme.typography.bodyLarge,
                                color = cs.onSurfaceVariant
                            )
                            BasicTextField(
                                value = query,
                                onValueChange = { query = it },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyLarge.copy(color = cs.onSurface),
                                cursorBrush = SolidColor(cs.primary),
                                keyboardOptions = KeyboardOptions(
                                    capitalization = KeyboardCapitalization.None,
                                    keyboardType = KeyboardType.Text,
                                    imeAction = ImeAction.Search
                                ),
                                keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
                                modifier = Modifier.fillMaxWidth()
                                    .onFocusChanged { searchFocused = it.isFocused }
                                    .semantics { contentDescription = "Search settings" }
                            )
                        }
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Box(
                                    Modifier.size(30.dp).clip(CircleShape).background(cs.surfaceContainerHigh),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.Close, "Clear search", tint = cs.onSurfaceVariant, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
                if (query.isBlank()) {
                    // One-tap starting points (the examples the old placeholder tried
                    // to squeeze in). Scrolls sideways instead of squeezing at
                    // large font scales.
                    Row(
                        Modifier.fillMaxWidth().padding(top = 10.dp).horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Try", style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold, color = cs.onSurfaceVariant
                        )
                        listOf("Backup", "PIN", "Shortcuts", "Theme", "Icon").forEach { term ->
                            Surface(
                                onClick = { query = term },
                                shape = RoundedCornerShape(50),
                                color = cs.surfaceContainerLow,
                                border = BorderStroke(1.dp, cs.outline.copy(alpha = 0.22f))
                            ) {
                                Text(
                                    term, style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold, color = cs.onSurface,
                                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }
                } else if (!nothingFound) {
                    Text(
                        "Showing settings that match “${query.trim()}”.",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp, start = 4.dp)
                    )
                }
            }
        }
        if (query.isBlank()) item {
            ProfileCard(
                name = acct?.name ?: "Guest",
                sub = acct?.email?.ifBlank { null }
                    ?: "You're browsing as a guest. Sign in to sync, back up to Drive and chat on LinkSouls.",
                photo = acct?.photo.orEmpty(),
                guest = acct == null,
                onClick = { vm.page = if (acct == null) Page.AUTH else Page.ACCOUNT }
            )
        }
        if (nothingFound) item {
            Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Rounded.SearchOff, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(34.dp))
                    Text("No settings match “${query.trim()}”", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 10.dp))
                    Text("Try a shorter word, like “icon”, “lock” or “backup”.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp))
                    TextButton(onClick = { query = "" }) { Text("Show all settings") }
                }
            }
        }

        if (showAccount) {
            item { SectionLabel("Account & data", "Sign-in, backups and moving your library") }
            item {
                SettingsCard {
                    if (show("account", "data", "sign in", "log in", "google", "facebook", "profile", "email", "guest", "linksouls", "sync", "chat")) SettingRow(Icons.Rounded.Person, Color(0xFF7C4DFF), "Account", if (acct == null) "Log in with Google, Facebook and more" else acct.email.ifBlank { acct.name }) { vm.page = if (acct == null) Page.AUTH else Page.ACCOUNT }
                    if (show("backup", "restore", "drive", "google", "phone", "file", "library", "moving")) SettingRow(Icons.Rounded.CloudSync, Color(0xFF3D5AFE), "Backup & restore", "On this phone, as a file, or in your Google Drive") { vm.page = Page.BACKUP }
                    if (show("export", "import", "transfer", "json", "csv", "html", "links", "anywhere")) SettingRow(Icons.Rounded.SwapVert, Color(0xFF00ACC1), "Export & import", "Take your links anywhere — JSON, CSV or HTML") { exportAll = true }
                    if (show("import", "file", "json", "csv", "html", "duplicates", "skipped")) SettingRow(Icons.Rounded.FileDownload, Color(0xFF26A69A), "Import a file", "JSON, CSV or HTML. Duplicates are skipped") { importer.launch(arrayOf("*/*")) }
                    if (show("chrome", "bookmarks", "import", "folder", "folders", "every")) SettingRow(Icons.Rounded.Bookmarks, Color(0xFFF76B15), "Import Chrome bookmarks", "Every Chrome folder comes with it") { vm.page = Page.CHROME }
                }
            }
        }

        if (showLook) {
            item { SectionLabel("Make it yours", "Themes, icons and the shape of every screen") }
            item {
                SettingsCard {
                    if (show("customizations", "theme", "look", "appearance", "fonts", "bottom bar", "home page", "make", "yours", "icons", "tabs", "popups", "every")) SettingRow(Icons.Rounded.AutoAwesome, Color(0xFFE8631C), "Customizations",
                        "Themes, bottom bar, home page, every tab, fonts, popups and more") { vm.page = Page.CUSTOMS }
                    if (show("app icon", "icon", "launcher", "shape", "colour", "color", "home screen")) SettingRow(Icons.Rounded.Apps, Color(0xFFAD4275), "App icon",
                        "Shape and colour of the LinkBin icon on your home screen") { vm.page = Page.ICONS }
                    if (show("home header", "header", "logo", "name", "search", "top")) SettingRow(Icons.Rounded.ViewAgenda, Color(0xFF4869CB), "Home header",
                        "How the logo, name and search sit at the top") { headerDialog = true }
                }
            }
        }

        if (showOpening) {
            item { SectionLabel("Opening links", "Where a tap takes you") }
            item {
                SettingsCard {
                    if (show("open", "browser", "reader", "default", "opening", "links", "way", "tap", "external", "tab", "preview", "built-in", "where", "takes")) SettingRow(Icons.Rounded.OpenInBrowser, Color(0xFF1E88E5), "Default way to open", modeLabel(prefs.defaultOpen)) { openDialog = true }
                    if (show("domain", "rules", "auto-tag", "auto-folder", "website", "per", "bin")) SettingRow(Icons.Rounded.Rule, Color(0xFFFB8C00), "Domain rules", "Per website: how it opens, an auto-tag and an auto-bin") { rulesDialog = true }
                    if (show("batch", "limit", "many", "open", "links", "once")) SettingRow(Icons.Rounded.Layers, Color(0xFF8E24AA), "Batch open limit", "Open up to ${prefs.batchCap} links at once") { capDialog = true }
                }
            }
        }

        if (showDetails) {
            item { SectionLabel("Details & offline", "Titles, icons and reading without internet") }
            item {
                SettingsCard {
                    if (show("fetch", "title", "titles", "description", "icon", "icons", "details", "filled", "quietly", "background", "saving")) SettingRow(Icons.Rounded.AutoAwesome, Color(0xFFFFB300), "Fetch title, description & icon", "Filled in quietly in the background after saving",
                        trailing = { Switch(checked = prefs.autoFetch, onCheckedChange = { prefs.saveAutoFetch(it) }) }) { prefs.saveAutoFetch(!prefs.autoFetch) }
                    if (show("offline", "reader copy", "download", "details", "read", "reading", "saved", "pages", "connection", "internet", "without", "no")) SettingRow(Icons.Rounded.OfflinePin, Color(0xFF43A047), "Offline reader copy by default", "Read saved pages with no connection at all",
                        trailing = { Switch(checked = prefs.offlineDefault, onCheckedChange = { prefs.saveOfflineDefault(it) }) }) { prefs.saveOfflineDefault(!prefs.offlineDefault) }
                    if (show("fetch", "missing", "details", "now", "links", "saved", "imported", "offline")) SettingRow(Icons.Rounded.Sync, Color(0xFF039BE5), "Fetch missing details now", "For links saved offline or imported") { vm.fetchAllPending() }
                }
            }
        }

        if (showQuick) {
            item { SectionLabel("Quick save & shortcuts", "Save in one tap, from anywhere") }
            item {
                SettingsCard {
                    if (show("shortcuts", "shortcut", "quick", "save", "home screen", "tools", "choose", "live")) SettingRow(Icons.Rounded.PushPin, Color(0xFF0B7A75), "Shortcuts",
                        "Choose which LinkBin tools live on your home screen") { shortcutsOpen = true }
                    if (show("clipboard", "copied", "link", "banner", "offer", "save", "gentle")) SettingRow(Icons.Rounded.ContentPaste, Color(0xFFEF5350), "Offer to save a copied link", "A gentle banner when a link is on your clipboard",
                        trailing = { Switch(checked = prefs.clipboardDetect, onCheckedChange = { prefs.saveClipboardDetect(it) }) }) { prefs.saveClipboardDetect(!prefs.clipboardDetect) }
                    if (show("notification", "quick-save", "shade", "save", "copied", "link", "button", "android", "blocked", "allow")) SettingRow(Icons.Rounded.Notifications, Color(0xFFFF7043), "Quick-save notification",
                        if (prefs.quickNotification && !notifAllowed) "Notifications are blocked for LinkBin in Android Settings — tap to allow them"
                        else "A “Save copied link” button in your shade",
                        trailing = { Switch(checked = quickOn, onCheckedChange = { on -> toggleQuick(on) }) }) { toggleQuick(!quickOn) }
                    if (show("share", "sheet", "any app", "pick", "bin", "test", "anywhere")) SettingRow(Icons.Rounded.Share, Color(0xFF29B6F6), "Share sheet", "Share from any app, then pick a bin. Tap to test") { shareHelp = true }
                    if (show("shortcut", "tile", "quick settings", "save link", "one-tap", "saving", "home screen")) SettingRow(Icons.Rounded.Shortcut, Color(0xFF66BB6A), "Save-link shortcut & tile", "One-tap saving from your home screen or quick settings") { shortcutHelp = true }
                }
            }
        }

        if (showSecurity) {
            item { SectionLabel("Security", "Keep your bin yours") }
            item {
                SettingsCard {
                    if (show("lock", "vault", "pin", "security", "keep", "bin", "yours", "ask", "opens", "returns")) SettingRow(Icons.Rounded.Lock, Color(0xFF455A64), "Lock LinkBin", "Ask for your PIN when the app opens or returns after 30 s",
                        trailing = { Switch(checked = prefs.lockEnabled, onCheckedChange = { vm.enableLock(it) }) }) { vm.enableLock(!prefs.lockEnabled) }
                    if (show("pin", "code", "set", "change", "digits")) SettingRow(Icons.Rounded.Pin, Color(0xFF5C6BC0), if (prefs.pinHash.isEmpty()) "Set PIN" else "Change PIN", "4 to 8 digits") { pinDialog = true }
                    if (prefs.pinHash.isNotEmpty() && show("remove", "pin", "off", "turns", "lock", "also")) {
                        SettingRow(Icons.Rounded.LockOpen, Color(0xFFD32F2F), "Remove PIN", "Also turns the lock off") { vm.removePin() }
                    }
                    if (show("fingerprint", "face", "biometric", "unlock", "faster", "available", "device")) SettingRow(Icons.Rounded.Fingerprint, Color(0xFF00897B), "Fingerprint or face", if (biometricAvailable) "Faster unlock — your PIN stays as backup" else "Not available on this device",
                        trailing = { Switch(checked = prefs.biometric && biometricAvailable, onCheckedChange = { on ->
                            if (biometricAvailable && prefs.pinHash.isNotEmpty()) prefs.saveBiometric(on) else vm.snack = com.blacklabs.linkbin.SnackEvent("Set a PIN first")
                        }) }) {
                        if (biometricAvailable && prefs.pinHash.isNotEmpty()) prefs.saveBiometric(!prefs.biometric) else vm.snack = com.blacklabs.linkbin.SnackEvent("Set a PIN first")
                    }
                }
            }
        }

        if (showAbout) {
            item { SectionLabel("About", "The story and the full feature guide") }
            item {
                SettingsCard {
                    SettingRow(Icons.Rounded.Info, Color(0xFF0B7A75), "About LinkBin", "What's new · Every feature · Black Labs Tech") { vm.page = Page.ABOUT }
                }
            }
        }

        if (query.isBlank()) item {
            Column(
                Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Image(painterResource(R.drawable.linkbin_logo), "LinkBin logo", Modifier.size(64.dp))
                Text("LinkBin $version", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp))
                Text("Black Labs Tech · Made with care", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }

    // The same selectable sheet offered on first open, now reachable any time.
    if (shortcutsOpen) {
        com.blacklabs.linkbin.services.ShortcutSheet(
            savedSelection = prefs.custom("shortcuts.selected", ""),
            onPersist = { prefs.saveCustom("shortcuts.selected", it) },
            onMessage = { vm.say(it) },
            onDismiss = { shortcutsOpen = false }
        )
    }
    if (headerDialog) {
        AlertDialog(
            onDismissRequest = { headerDialog = false },
            title = { Text("Home header") },
            text = {
                Column {
                    com.blacklabs.linkbin.ui.vault.HeaderStyles.forEach { (key, label) ->
                        Row(Modifier.fillMaxWidth().clickable { prefs.saveHeaderStyle(key) }, verticalAlignment = Alignment.CenterVertically) {
                            androidx.compose.material3.RadioButton(selected = prefs.headerStyle == key, onClick = { prefs.saveHeaderStyle(key) })
                            Text(label)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { headerDialog = false }) { Text("Done") } }
        )
    }
    if (shareHelp) {
        AlertDialog(
            onDismissRequest = { shareHelp = false },
            title = { Text("Save from any app") },
            text = { Text("1. In any app (browser, Facebook, YouTube…) tap Share.\n2. Choose LinkBin.\n3. Pick the folder, like in Google Drive, then tap Save.\n\nTap Try it to open the Share menu with a test link.") },
            confirmButton = {
                TextButton(onClick = {
                    shareHelp = false
                    val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                        type = "text/plain"; putExtra(android.content.Intent.EXTRA_TEXT, "https://example.com")
                    }
                    ctx.startActivity(android.content.Intent.createChooser(send, "Share a test link").addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
                }) { Text("Try it") }
            },
            dismissButton = { TextButton(onClick = { shareHelp = false }) { Text("Close") } }
        )
    }
    if (shortcutHelp) {
        AlertDialog(
            onDismissRequest = { shortcutHelp = false },
            title = { Text("Save-link shortcut & tile") },
            text = { Text("Home screen shortcut: adds a Save link button. Copy a link anywhere, tap it, choose the folder.\n\nQuick-settings tile: swipe down twice, tap the pencil (edit), then drag Save link into your tiles.\n\nYou can also long-press the LinkBin icon for Save link.\n\nFor tool shortcuts (Cleaner, Explorer, Passwords…), use Settings → Shortcuts.") },
            confirmButton = {
                TextButton(onClick = {
                    shortcutHelp = false
                    val ok = androidx.core.content.pm.ShortcutManagerCompat.isRequestPinShortcutSupported(ctx)
                    if (ok) {
                        val info = androidx.core.content.pm.ShortcutInfoCompat.Builder(ctx, "pin_save_link")
                            .setShortLabel("Save link")
                            .setIcon(androidx.core.graphics.drawable.IconCompat.createWithResource(ctx, com.blacklabs.linkbin.R.drawable.ic_shortcut_save))
                            .setIntent(android.content.Intent(ctx, com.blacklabs.linkbin.QuickSaveActivity::class.java).setAction(android.content.Intent.ACTION_VIEW))
                            .build()
                        androidx.core.content.pm.ShortcutManagerCompat.requestPinShortcut(ctx, info, null)
                    } else vm.snack = com.blacklabs.linkbin.SnackEvent("Your launcher does not support pinned shortcuts")
                }) { Text("Add shortcut") }
            },
            dismissButton = { TextButton(onClick = { shortcutHelp = false }) { Text("Close") } }
        )
    }
    if (themeDialog) {
        ChoiceDialog("Theme", listOf("system" to "Follow system", "light" to "Light", "dark" to "Dark", "amoled" to "AMOLED black"), { themeDialog = false }) { prefs.saveThemeMode(it) }
    }
    if (openDialog) {
        ChoiceDialog("Default way to open", listOf("external" to modeLabel("external"), "tab" to modeLabel("tab"), "reader" to modeLabel("reader")), { openDialog = false }) { prefs.saveDefaultOpen(it) }
    }
    if (vm.settingsTool == "security") {
        AlertDialog(onDismissRequest = { vm.settingsTool = null },
            title = { Text("Lock LinkBin") },
            text = {
                Column {
                    Text(if (prefs.lockEnabled) "Protected on return after 30 seconds" else "App lock is off")
                    SettingRow(Icons.Rounded.Pin, Color(0xFF5C6BC0), if (prefs.pinHash.isEmpty()) "Set PIN" else "Change PIN", "4 to 8 digits") { pinDialog = true }
                    if (prefs.pinHash.isNotEmpty()) {
                        Toggle("App lock", "Require PIN on return", prefs.lockEnabled) { vm.enableLock(it) }
                        if (biometricAvailable) Toggle("Fingerprint or face", "PIN remains available", prefs.biometric) { prefs.saveBiometric(it) }
                        if (prefs.lockEnabled) TextButton({ vm.settingsTool = null; vm.lockNow() }) { Text("Lock now") }
                    }
                }
            }, confirmButton = { TextButton({ vm.settingsTool = null }) { Text("Done") } })
    }
    if (exportAll || vm.settingsTool == "transfer") {
        ChoiceDialog("Transfer links", listOf("import" to "Import a file · skip duplicates", "chrome" to "Import Chrome folders",
            "json" to "Export JSON", "csv" to "Export CSV", "html" to "Export HTML bookmarks"),
            { exportAll = false; vm.settingsTool = null }) {
            when (it) {
                "import" -> importer.launch(arrayOf("*/*"))
                "chrome" -> vm.page = Page.CHROME
                else -> export(it, null)
            }
        }
    }
    if (capDialog) {
        var v by remember { mutableStateOf(prefs.batchCap.toFloat()) }
        AlertDialog(
            onDismissRequest = { capDialog = false },
            title = { Text("Batch open limit: ${v.toInt()}") },
            text = { Slider(value = v, onValueChange = { v = it }, valueRange = 3f..50f) },
            confirmButton = { TextButton(onClick = { prefs.saveBatchCap(v.toInt()); capDialog = false }) { Text("Save") } },
            dismissButton = { TextButton(onClick = { capDialog = false }) { Text("Cancel") } }
        )
    }
    if (pinDialog) {
        var pin by remember { mutableStateOf("") }
        var confirm by remember { mutableStateOf("") }
        AlertDialog(onDismissRequest = { pinDialog = false }, title = { Text("Choose a PIN") }, text = {
            Column {
                listOf("PIN · 4 to 8 digits", "Repeat PIN").forEachIndexed { index, label ->
                    OutlinedTextField(if (index == 0) pin else confirm, { input ->
                        val digits = input.filter { it in '0'..'9' }.take(8)
                        if (index == 0) pin = digits else confirm = digits
                    }, singleLine = true, label = { Text(label) },
                    visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.NumberPassword))
                }
                if (confirm.isNotEmpty() && pin != confirm) Text("PINs do not match", color = MaterialTheme.colorScheme.error)
            }
        }, confirmButton = { TextButton({ vm.setPin(pin); pinDialog = false }, enabled = pin.length >= 4 && pin == confirm) { Text("Save") } },
            dismissButton = { TextButton({ pinDialog = false }) { Text("Cancel") } })
    }
    if (rulesDialog) RulesDialog(vm) { rulesDialog = false }
    }
}

@Composable
private fun SectionLabel(text: String, hint: String = "") {
    Column(Modifier.padding(start = 8.dp, top = 12.dp, bottom = 2.dp)) {
        Text(text.uppercase(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
        if (hint.isNotEmpty()) Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** How the Settings page draws its rows (Customizations → Settings page style). */
object SettingsLook {
    val styles = listOf(
        "cards" to "Cards", "pills" to "Pills", "grouped" to "Grouped list", "tiles" to "Tiles (2 per row)",
        "compact" to "Compact", "glass" to "Glass", "outline" to "Outline", "plain" to "Plain list"
    ) + com.blacklabs.linkbin.ui.theme.Studio.silhouettes.mapIndexed { i, name -> "art$i-${i % 10}" to name }
    val icons = listOf("squares" to "Colour squares", "circles" to "Colour circles", "soft" to "Soft tint", "plain" to "Plain icons")
}

val LocalSettingsStyle = androidx.compose.runtime.staticCompositionLocalOf { "cards" to "squares" }

@Composable
internal fun SettingsCard(content: @Composable () -> Unit) {
    when (LocalSettingsStyle.current.first) {
        "grouped", "plain" -> Surface(
            shape = RoundedCornerShape(24.dp),
            color = if (LocalSettingsStyle.current.first == "plain") Color.Transparent else MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth()
        ) { Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) { content() } }
        "tiles" -> androidx.compose.foundation.layout.FlowRow(
            Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp), maxItemsInEachRow = 2
        ) { content() }
        else -> Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(if (LocalSettingsStyle.current.first == "compact") 4.dp else 8.dp)) { content() }
    }
}

@Composable
private fun SettingIcon(icon: ImageVector, color: Color, size: Int) {
    when (LocalSettingsStyle.current.second) {
        "circles" -> Box(Modifier.size(size.dp).clip(CircleShape).background(Brush.linearGradient(listOf(color, color.copy(alpha = 0.72f).compositeOver(Color.White)))), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = Color.White, modifier = Modifier.size((size * 0.55f).dp))
        }
        "soft" -> Box(Modifier.size(size.dp).clip(RoundedCornerShape((size / 3).dp)).background(color.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = color, modifier = Modifier.size((size * 0.55f).dp))
        }
        "plain" -> Box(Modifier.size(size.dp), contentAlignment = Alignment.Center) { Icon(icon, null, tint = color, modifier = Modifier.size((size * 0.6f).dp)) }
        else -> Box(Modifier.size(size.dp).clip(RoundedCornerShape((size / 3.1f).dp)).background(Brush.linearGradient(listOf(color, color.copy(alpha = 0.72f).compositeOver(Color.White)))), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = Color.White, modifier = Modifier.size((size * 0.55f).dp))
        }
    }
}

@Composable
fun SettingRow(
    icon: ImageVector,
    color: Color,
    title: String,
    subtitle: String,
    trailing: (@Composable () -> Unit)? = null,
    onClick: () -> Unit
) {
    val style = LocalSettingsStyle.current.first
    val cs = MaterialTheme.colorScheme
    when (style) {
        "tiles" -> Surface(
            onClick = onClick, shape = RoundedCornerShape(22.dp), color = cs.surfaceContainer,
            border = BorderStroke(1.dp, cs.outline.copy(alpha = 0.10f)), modifier = Modifier.fillMaxWidth(0.485f).heightIn(min = 128.dp)
        ) {
            Column(Modifier.padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SettingIcon(icon, color, 42)
                    Spacer(Modifier.weight(1f))
                    trailing?.invoke()
                }
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 10.dp), maxLines = 2)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        "grouped", "plain" -> Column {
            Row(
                Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SettingIcon(icon, color, 38)
                Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                    Text(title, style = MaterialTheme.typography.titleMedium)
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                if (trailing != null) trailing() else Icon(Icons.Rounded.ChevronRight, null, tint = cs.onSurfaceVariant)
            }
            androidx.compose.material3.HorizontalDivider(Modifier.padding(start = 66.dp), color = cs.outline.copy(alpha = 0.12f))
        }
        else -> {
            val art = com.blacklabs.linkbin.ui.theme.Studio.parse(style)
            val shape = art?.shape ?: when (style) { "pills" -> RoundedCornerShape(50); "compact" -> RoundedCornerShape(16.dp); else -> MaterialTheme.shapes.extraLarge }
            Surface(
                onClick = onClick,
                shape = shape,
                color = when (style) {
                    "glass" -> if (com.blacklabs.linkbin.ui.theme.LocalLook.current.dark) Color.White.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.55f)
                    "outline" -> Color.Transparent
                    else -> cs.surfaceContainer
                },
                border = when (style) {
                    "outline" -> BorderStroke(1.5.dp, color.copy(alpha = 0.6f))
                    "glass" -> BorderStroke(1.dp, Color.White.copy(alpha = 0.7f))
                    else -> BorderStroke(1.dp, cs.outline.copy(alpha = 0.10f))
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    Modifier.fillMaxWidth().ornament(art, color).padding(horizontal = 14.dp, vertical = if (style == "compact") 6.dp else 11.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SettingIcon(icon, color, if (style == "compact") 32 else 44)
                    Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                        Text(title, style = if (style == "compact") MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium)
                        if (style != "compact") Text(subtitle, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                    }
                    if (trailing != null) trailing() else Icon(Icons.Rounded.ChevronRight, null, tint = cs.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun ProfileCard(name: String, sub: String, photo: String, guest: Boolean, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Surface(
        onClick = onClick, shape = RoundedCornerShape(28.dp), modifier = Modifier.fillMaxWidth(),
        color = Color.Transparent, border = BorderStroke(1.dp, cs.outline.copy(alpha = 0.12f))
    ) {
        Row(
            Modifier.background(Brush.linearGradient(listOf(cs.primaryContainer, cs.secondaryContainer.copy(alpha = 0.65f))))
                .padding(18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (guest) {
                Image(painterResource(R.drawable.linkbin_logo), "LinkBin logo", Modifier.size(68.dp))
            } else {
                Box(Modifier.size(68.dp).clip(CircleShape).background(cs.primary), contentAlignment = Alignment.Center) {
                    if (photo.isNotBlank()) AsyncImage(photo, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    else Text(name.take(1).uppercase(), color = cs.onPrimary, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                }
            }
            Column(Modifier.weight(1f).padding(horizontal = 16.dp)) {
                Text(
                    if (guest) "Welcome, Guest" else name,
                    style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, color = cs.onPrimaryContainer
                )
                Text(sub, style = MaterialTheme.typography.bodyMedium, maxLines = 3, overflow = TextOverflow.Ellipsis, color = cs.onPrimaryContainer.copy(alpha = 0.82f))
                Spacer(Modifier.height(8.dp))
                Surface(shape = RoundedCornerShape(50), color = cs.primary) {
                    Text(
                        if (guest) "Sign in" else "Manage account",
                        style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = cs.onPrimary,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            }
            Icon(Icons.Rounded.ChevronRight, null, tint = cs.onPrimaryContainer.copy(alpha = 0.7f))
        }
    }
}

@Composable
private fun RulesDialog(vm: VaultViewModel, onDismiss: () -> Unit) {
    val rules by vm.rules.collectAsStateWithLifecycle()
    val folders by vm.folders.collectAsStateWithLifecycle()
    var domain by remember { mutableStateOf("") }
    var mode by remember { mutableStateOf("default") }
    var tag by remember { mutableStateOf("") }
    var folderId by remember { mutableStateOf<Long?>(null) }
    var folderMenu by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Domain rules") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (rules.isEmpty()) Text("No rules yet.")
                rules.forEach { r ->
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(r.domain)
                            val folderName = folders.firstOrNull { it.id == r.autoFolderId }?.name
                            Text(
                                listOfNotNull(
                                    modeLabel(r.openMode),
                                    r.autoTag.takeIf { it.isNotBlank() }?.let { "tag: $it" },
                                    folderName?.let { "folder: $it" }
                                ).joinToString("  ·  "),
                                style = androidx.compose.material3.MaterialTheme.typography.bodySmall
                            )
                        }
                        IconButton(onClick = { vm.deleteRule(r) }) { Icon(Icons.Rounded.Delete, "Delete rule") }
                    }
                }
                Text("Add a rule", style = androidx.compose.material3.MaterialTheme.typography.labelLarge)
                OutlinedTextField(value = domain, onValueChange = { domain = it }, label = { Text("Domain, e.g. youtube.com") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("default" to "Default", "external" to "Browser", "tab" to "Tab", "reader" to "Reader").forEach { (k, l) ->
                        ToolPill(selected = mode == k, onClick = { mode = k }, label = { Text(l) })
                    }
                }
                OutlinedTextField(value = tag, onValueChange = { tag = it }, label = { Text("Auto-tag (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedButton(onClick = { folderMenu = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("Auto-folder: " + vm.folderPath(folderId))
                }
                if (folderMenu) com.blacklabs.linkbin.ui.common.FolderPickerDialog("Auto-folder", folders, onDismiss = { folderMenu = false }) { folderId = it }
                TextButton(onClick = {
                    vm.addRule(domain, mode, tag, folderId)
                    domain = ""; tag = ""; mode = "default"; folderId = null
                }) { Text("Add rule") }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } }
    )
}
