package com.blacklabs.linkbin

import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.heightIn
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.UploadFile
import com.blacklabs.linkbin.ui.common.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import com.blacklabs.linkbin.ui.common.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.blacklabs.linkbin.apps.InstallQueue
import com.blacklabs.linkbin.ui.account.AboutScreen
import com.blacklabs.linkbin.ui.account.AccountScreen
import com.blacklabs.linkbin.ui.account.AuthScreen
import com.blacklabs.linkbin.ui.account.BackupScreen
import com.blacklabs.linkbin.ui.account.WallpaperSheet
import com.blacklabs.linkbin.ui.apps.AppsScreen
import com.blacklabs.linkbin.ui.apps.InstallQueueSheet
import com.blacklabs.linkbin.ui.collections.CollectionsScreen
import com.blacklabs.linkbin.ui.common.LocalItemLook
import com.blacklabs.linkbin.ui.common.ViewOptionsDialog
import com.blacklabs.linkbin.ui.common.itemLookFrom
import com.blacklabs.linkbin.ui.files.FilesScreen
import com.blacklabs.linkbin.ui.home.HomeActions
import com.blacklabs.linkbin.ui.home.HomeScreen
import com.blacklabs.linkbin.ui.hub.MediaScreen
import com.blacklabs.linkbin.ui.hub.OfficeScreen
import com.blacklabs.linkbin.ui.hub.ToolsScreen
import com.blacklabs.linkbin.ui.lock.LockScreen
import com.blacklabs.linkbin.ui.media.ImageEditor
import com.blacklabs.linkbin.ui.media.VideoEditor
import com.blacklabs.linkbin.ui.nav.CloseDecision
import com.blacklabs.linkbin.ui.nav.LinkBinBottomBar
import com.blacklabs.linkbin.ui.nav.LocalBackScope
import com.blacklabs.linkbin.ui.nav.LocalShellBack
import com.blacklabs.linkbin.ui.nav.ShellBackAction
import com.blacklabs.linkbin.ui.nav.backTarget
import com.blacklabs.linkbin.ui.nav.interceptClose
import com.blacklabs.linkbin.ui.nav.shellBackAction
import com.blacklabs.linkbin.ui.nav.stackAfterNavigate
import com.blacklabs.linkbin.ui.nav.barConfig
import com.blacklabs.linkbin.ui.nav.barSpace
import com.blacklabs.linkbin.ui.common.TabFrame
import com.blacklabs.linkbin.ui.settings.ToolTheme
import com.blacklabs.linkbin.ui.nav.barTabsFrom
import com.blacklabs.linkbin.ui.reader.ReaderScreen
import com.blacklabs.linkbin.ui.settings.ChromeImportScreen
import com.blacklabs.linkbin.ui.settings.CustomizeScreen
import com.blacklabs.linkbin.ui.settings.LooksScreen
import com.blacklabs.linkbin.ui.settings.SettingsScreen
import com.blacklabs.linkbin.ui.settings.ThemeGalleryScreen
import com.blacklabs.linkbin.ui.splash.SplashScreen
import com.blacklabs.linkbin.ui.tags.TagsScreen
import com.blacklabs.linkbin.ui.theme.LinkBinTheme
import com.blacklabs.linkbin.ui.theme.LocalLook
import com.blacklabs.linkbin.ui.theme.Wallpapers
import com.blacklabs.linkbin.ui.theme.mix
import com.blacklabs.linkbin.ui.vault.EditorScreen
import com.blacklabs.linkbin.ui.vault.VaultScreen
import com.blacklabs.linkbin.ui.viewer.FileViewer

class MainActivity : FragmentActivity() {

    private val vm: VaultViewModel by viewModels()

    private var opening = false

    internal fun setOpening(active: Boolean) {
        opening = active
        val bars = androidx.core.view.WindowCompat.getInsetsController(window, window.decorView)
        if (active) {
            bars.systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            bars.hide(androidx.core.view.WindowInsetsCompat.Type.systemBars())
        } else {
            bars.systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_DEFAULT
            bars.show(androidx.core.view.WindowInsetsCompat.Type.systemBars())
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null && showOpening(vm.prefs)) setOpening(true)
        if (savedInstanceState == null) handle(intent)
        setContent { Root(vm, this) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handle(intent)
    }

    private fun isApk(name: String?, mime: String?) =
        mime == "application/vnd.android.package-archive" ||
            listOf(".apk", ".apks", ".xapk", ".apkm").any { name?.endsWith(it, true) == true }

    /** The real file name behind a content uri (its path segment is often an opaque id). */
    private fun displayName(uri: Uri): String? = try {
        contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    } catch (_: Exception) { null }

    /** Files opened with or shared to LinkBin from other apps. */
    private fun handle(intent: Intent?) {
        if (intent == null) return
        if (intent.getBooleanExtra("linkkeys_settings", false)) {
            intent.removeExtra("linkkeys_settings")
            vm.openTarget("page:LINKKEYS")
        }
        intent.getStringExtra("cleaner_result")?.let {
            if (it.isNotBlank()) { vm.say(it); com.blacklabs.linkbin.notify.Inbox.add(this, "cleaner", it, "Finished just now", "page:CLEANER") }
            intent.removeExtra("cleaner_result")
        }
        when (intent.action) {
            "com.blacklabs.datashelf.ADD", "com.blacklabs.linkbin.ADD" -> vm.openEditor(null)
            "com.blacklabs.linkbin.OPEN_CLONE" -> vm.openTarget("tab:CLONE")
            "com.blacklabs.linkbin.OPEN_PASSWORDS" -> vm.openTarget("page:PASSWORDS")
            "com.blacklabs.linkbin.OPEN_SPEED" -> vm.openTarget("page:NETWORK")
            "com.blacklabs.linkbin.OPEN_EXPLORER" -> vm.openTarget("page:FILEMANAGER")
            "com.blacklabs.linkbin.OPEN_CLEANER" -> vm.openTarget("page:CLEANER")
            "com.blacklabs.linkbin.OPEN_LINKSHARE" -> vm.openTarget("page:LINKSHARE")
            "com.blacklabs.linkbin.OPEN_LINKSOLUTION" -> vm.openTarget("page:LINKSOLUTION")
            "com.blacklabs.linkbin.OPEN_KEYBOARD" -> vm.openTarget("page:LINKKEYS")
            "com.blacklabs.datashelf.OPEN", com.blacklabs.linkbin.services.HomeShortcuts.ACTION -> intent.getStringExtra(com.blacklabs.linkbin.services.HomeShortcuts.EXTRA)?.let { vm.openTarget(it) }
            Intent.ACTION_VIEW -> {
                val uri = intent.data ?: return
                if (uri.scheme == "http" || uri.scheme == "https") { vm.openEditor(null, uri.toString()); return }
                val name = displayName(uri) ?: uri.lastPathSegment
                when {
                    isApk(name, intent.type) -> InstallQueue.addUris(this, listOf(uri))
                    name?.endsWith(".zip", true) == true ||
                        intent.type == "application/zip" || intent.type == "application/x-zip-compressed" -> {
                        // A .zip may be a split bundle in disguise: peek at its entries, and
                        // only route it to the installer when it actually carries APKs.
                        kotlin.concurrent.thread {
                            val bundle = com.blacklabs.linkbin.apps.Installer.zipContainsApks {
                                try { contentResolver.openInputStream(uri) } catch (_: Exception) { null }
                            }
                            runOnUiThread {
                                if (bundle) InstallQueue.addUris(this, listOf(uri))
                                else vm.importAndOpen(listOf(uri), null)
                            }
                        }
                    }
                    else -> vm.importAndOpen(listOf(uri), null)
                }
            }
            Intent.ACTION_SEND -> {
                @Suppress("DEPRECATION")
                val uri: Uri? = if (Build.VERSION.SDK_INT >= 33) intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java) else intent.getParcelableExtra(Intent.EXTRA_STREAM)
                if (uri != null) vm.importFiles(listOf(uri), null)
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                @Suppress("DEPRECATION")
                val uris: List<Uri>? = if (Build.VERSION.SDK_INT >= 33) intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java) else intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM)
                if (!uris.isNullOrEmpty()) vm.importFiles(uris, null)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        vm.onForegrounded()
    }

    override fun onStop() {
        super.onStop()
        vm.onBackgrounded()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && opening) setOpening(true)
        if (hasFocus) vm.checkClipboard(this)
    }
}

/** The opening screen plays once, on the first-ever launch (5 seconds). After that — and for
 *  anyone upgrading with setup already done — LinkBin opens straight to the main UI. */
private fun showOpening(prefs: com.blacklabs.linkbin.data.Prefs): Boolean =
    !prefs.onboarded && prefs.custom("opening.shown", "") != "1" &&
        prefs.custom("restore.done", "").isBlank()

@Composable
private fun Root(vm: VaultViewModel, activity: MainActivity) {
    val prefs = vm.prefs
    var showSplash by rememberSaveable { mutableStateOf(showOpening(prefs)) }
    if (showSplash) {
        DisposableEffect(activity) {
            activity.setOpening(true)
            onDispose { activity.setOpening(false) }
        }
        // Compose the library only after playback so its first layout cannot block the clock.
        SplashScreen(5f, prefs.splashTapSkip) { prefs.saveCustom("opening.shown", "1"); showSplash = false }
        return
    }
    var showTour by rememberSaveable { mutableStateOf(com.blacklabs.linkbin.ui.splash.shouldShowTour(prefs)) }
    if (showTour) {
        com.blacklabs.linkbin.ui.splash.TourScreen(prefs) { showTour = false }
        return
    }
    val ctx = LocalContext.current
    val restoring = vm.page == Page.RESTORE || prefs.custom("restore.done", "").isNotBlank() ||
        prefs.custom("restore.error", "").isNotBlank()
    // Android 7–9 only: saving into Downloads, Ringtones and other shared folders needs storage permission once
    val storageLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { prefs.saveCustom("perm.storage.asked", "1") }
    LaunchedEffect(prefs.onboarded, showSplash, restoring) {
        if (!showSplash && prefs.onboarded && !restoring && Build.VERSION.SDK_INT < 29 && prefs.custom("perm.storage.asked", "") != "1" &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED
        ) storageLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
    }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        prefs.saveNotifAsked(true)
        if (granted || Build.VERSION.SDK_INT < 33) { prefs.saveQuickNotification(true); QuickSaveNotification.show(ctx) }
    }
    // First open after install: ask for notification permission and switch the quick-save notification on.
    LaunchedEffect(showSplash, prefs.onboarded, restoring) {
        if (!showSplash && prefs.onboarded && !restoring && !prefs.notifAsked) {
            val needs = Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            if (needs) notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            else { prefs.saveNotifAsked(true); prefs.saveQuickNotification(true); QuickSaveNotification.show(ctx) }
        }
    }
    LinkBinTheme(prefs) {
        val dark = LocalLook.current.dark
        DisposableEffect(dark) {
            val transparent = android.graphics.Color.TRANSPARENT
            val style = if (dark) SystemBarStyle.dark(transparent) else SystemBarStyle.light(transparent, transparent)
            activity.enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            onDispose { }
        }
        CompositionLocalProvider(
            LocalContentColor provides MaterialTheme.colorScheme.onBackground,
            LocalItemLook provides itemLookFrom(prefs)
        ) {
            Box(Modifier.fillMaxSize()) {
                Wallpapers.Background(prefs)
                when {
                    vm.locked -> LockScreen(vm)
                    !prefs.onboarded -> AuthScreen(vm, firstRun = true)
                    else -> Shell(vm)
                }
                LaunchedEffect(vm.page, prefs.onboarded) {
                    if (prefs.onboarded && vm.page == null && prefs.custom("backup.setup", "") == "waiting") {
                        prefs.saveCustom("backup.setup", "done")
                    }
                }
                if (prefs.onboarded && vm.auth.account != null && !vm.locked && vm.tab == Tab.HOME &&
                    vm.page == null && vm.web == null && prefs.custom("restore.done", "").isEmpty() &&
                    prefs.custom("restore.error", "").isEmpty() && prefs.custom("theme.welcome", "") == "") {
                    fun choose(interval: String) {
                        prefs.saveCustom("theme.auto.every", interval)
                        prefs.saveCustom("theme.auto.scope", "all")
                        prefs.saveCustom("theme.auto.last", System.currentTimeMillis().toString())
                        prefs.saveCustom("theme.welcome", "done")
                    }
                    AlertDialog(
                        onDismissRequest = { choose("0") },
                        title = { Text("A fresh look every day?") },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    for (tone in listOf(0xFF087F76, 0xFF4869CB, 0xFFAD4275, 0xFFDC691D)) {
                                        androidx.compose.material3.Surface(Modifier.weight(1f).size(42.dp),
                                            shape = MaterialTheme.shapes.medium, color = androidx.compose.ui.graphics.Color(tone)) {}
                                    }
                                }
                                Text("Let LinkBin pick a new theme each day, or stay with this one. You can change the schedule in Customizations at any time.")
                            }
                        },
                        confirmButton = { androidx.compose.material3.Button({ choose("1440") }) { Text("Try daily themes") } },
                        dismissButton = { TextButton({ choose("0") }) { Text("Keep this look") } }
                    )
                }
                CrashReport()
                if (!vm.locked) RestoreDone(vm)
            }
        }
    }
}

/** After a full restore: what came back, and an offer to reinstall the apps from their APK backups. */
@Composable
private fun RestoreDone(vm: VaultViewModel) {
    val prefs = vm.prefs
    val folders by vm.folders.collectAsStateWithLifecycle()
    val done = prefs.custom("restore.done", "")
    val error = prefs.custom("restore.error", "")
    val files by vm.files.collectAsStateWithLifecycle()
    val links by vm.allLinks.collectAsStateWithLifecycle()
    if (error.isNotBlank()) {
        AlertDialog(
            onDismissRequest = { prefs.saveCustom("restore.error", "") },
            title = { Text("Restore did not finish") },
            text = { Text("LinkBin could not put the backup in place: $error\n\nYour data was not changed. Try the restore again.") },
            confirmButton = { TextButton(onClick = { prefs.saveCustom("restore.error", "") }) { Text("OK") } }
        )
        return
    }
    if (done.isBlank()) return
    val apks = files.filter { it.kind == "apk" }
    val stamp = done.toLongOrNull()?.let { java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT).format(java.util.Date(it)) } ?: ""
    AlertDialog(
        onDismissRequest = { prefs.saveCustom("restore.done", "") },
        title = { Text("Backup restored") },
        text = {
            Text(
                "Restored the backup from $stamp:\n${links.size} links · ${folders.size} bins · ${files.size} files · ${apks.size} APK backups\n" +
                    "Your next automatic backup will wait for the scheduled interval." +
                    (if (apks.isNotEmpty()) "\n\nWant to reinstall your apps from the APK backups now?" else "")
            )
        },
        confirmButton = {
            if (apks.isNotEmpty()) TextButton(onClick = {
                prefs.saveCustom("restore.done", "")
                com.blacklabs.linkbin.apps.InstallQueue.addFiles(apks.map { java.io.File(it.path) to it.name })
            }) { Text("Reinstall ${apks.size} apps") }
            else TextButton(onClick = { prefs.saveCustom("restore.done", "") }) { Text("Great") }
        },
        dismissButton = { if (apks.isNotEmpty()) TextButton(onClick = { prefs.saveCustom("restore.done", "") }) { Text("Not now") } }
    )
}

/** Shows the error from the last time LinkBin closed by itself, so it can be copied and sent. */
@Composable
private fun CrashReport() {
    val ctx = LocalContext.current
    val file = remember { java.io.File(ctx.filesDir, CRASH_FILE) }
    var report by remember { mutableStateOf(try { if (file.exists()) file.readText() else "" } catch (_: Throwable) { "" }) }
    if (report.isBlank()) return
    fun close() { try { file.delete() } catch (_: Throwable) { }; report = "" }
    AlertDialog(
        onDismissRequest = { close() },
        title = { Text("LinkBin closed unexpectedly") },
        text = {
            androidx.compose.foundation.layout.Column {
                Text("Copy this report and send it so the problem can be fixed.", style = MaterialTheme.typography.bodyMedium)
                androidx.compose.foundation.layout.Box(
                    Modifier.padding(top = 10.dp).heightIn(max = 300.dp)
                        .verticalScroll(androidx.compose.foundation.rememberScrollState())
                ) {
                    Text(report, fontSize = 11.sp, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace, lineHeight = 14.sp)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val cm = ctx.getSystemService(android.content.ClipboardManager::class.java)
                cm?.setPrimaryClip(android.content.ClipData.newPlainText("LinkBin crash report", report))
                android.widget.Toast.makeText(ctx, "Report copied", android.widget.Toast.LENGTH_SHORT).show()
                close()
            }) { Text("Copy report") }
        },
        dismissButton = {
            TextButton(onClick = {
                val send = android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain")
                    .putExtra(android.content.Intent.EXTRA_TEXT, report)
                try { ctx.startActivity(android.content.Intent.createChooser(send, "Send crash report")) } catch (_: Throwable) { }
                close()
            }) { Text("Share") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Shell(vm: VaultViewModel) {
    val ctx = LocalContext.current
    val prefs = vm.prefs
    val snackbar = remember { SnackbarHostState() }
    val files by vm.files.collectAsStateWithLifecycle()
    var naming by remember { mutableStateOf<Long?>(null) }
    var namingOpen by remember { mutableStateOf(false) }

    fun currentFolder(): Long? = when (vm.tab) {
        Tab.FILES -> vm.filesFolder
        Tab.VAULT -> vm.currentFolderOrNull()
        Tab.COLLECTIONS -> vm.browseFolder
        else -> null
    }

    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris -> vm.importFiles(uris, currentFolder()) }
    val apkPick = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris -> if (uris.isNotEmpty()) InstallQueue.addUris(ctx, uris) }
    var pdfFiles by rememberSaveable { mutableStateOf(arrayListOf<Uri>()) }
    var merging by rememberSaveable { mutableStateOf(false) }
    fun queuePdf(uris: List<Uri>, merge: Boolean) {
        if (uris.isEmpty()) return
        pdfFiles = ArrayList(((if (merging == merge) pdfFiles else emptyList()) + uris).distinct())
        merging = merge
    }
    val imagesPdf = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { queuePdf(it, false) }
    val photoPick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) vm.importAndEdit(listOf(uri), video = false) }
    val videoPick = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris -> vm.importAndEdit(uris, video = true) }
    val docsPick = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris -> vm.importAndOpen(uris, currentFolder()) }
    val mergePick = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { queuePdf(it, true) }
    val mediaPick = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris -> vm.importFiles(uris, currentFolder()) }

    val actions = remember {
        HomeActions(
            upload = { pick.launch(arrayOf("*/*")) },
            installApk = { apkPick.launch(arrayOf("application/vnd.android.package-archive", "application/octet-stream", "application/zip", "*/*")) },
            chromeImport = { vm.page = Page.CHROME },
            imagesToPdf = { imagesPdf.launch(arrayOf("image/*")) },
            editPhoto = { photoPick.launch(arrayOf("image/*")) },
            editVideo = { videoPick.launch(arrayOf("video/*")) },
            openDocs = {
                docsPick.launch(arrayOf(
                    "application/pdf", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                    "application/vnd.openxmlformats-officedocument.wordprocessingml.document", "text/csv", "text/plain", "text/*", "application/msword", "application/vnd.ms-excel"
                ))
            },
            mergePdfs = { mergePick.launch(arrayOf("application/pdf")) },
            importMedia = { mediaPick.launch(arrayOf("image/*", "video/*", "audio/*")) },
            newFolder = { namingOpen = true }
        )
    }

    if (pdfFiles.isNotEmpty()) com.blacklabs.linkbin.ui.office.PdfAssembly(pdfFiles, merging,
        change = { pdfFiles = ArrayList(it) },
        add = { if (merging) actions.mergePdfs() else actions.imagesToPdf() },
        create = {
            if (merging) vm.mergePdfUris(pdfFiles) else vm.imagesUrisToPdf(pdfFiles, currentFolder())
            pdfFiles = arrayListOf()
        })

    // Tools actions asked for by a home-screen shortcut
    LaunchedEffect(vm.pendingAction) {
        when (vm.pendingAction) {
            "transfer", "security" -> { vm.settingsTool = vm.pendingAction; vm.page = null; vm.tab = Tab.SETTINGS }
            "upload" -> actions.upload(); "installApk" -> actions.installApk(); "imagesToPdf" -> actions.imagesToPdf()
            "editPhoto" -> actions.editPhoto(); "editVideo" -> actions.editVideo(); "openDocs" -> actions.openDocs()
            "mergePdfs" -> actions.mergePdfs(); "importMedia" -> actions.importMedia(); "chromeImport" -> actions.chromeImport()
            "newSheet" -> vm.newOffice("sheet"); "newDoc" -> vm.newOffice("doc")
        }
        vm.pendingAction = null
    }

    // automatic theme change while LinkBin is open
    LaunchedEffect(Unit) {
        com.blacklabs.linkbin.ui.theme.ThemeAuto.onOpen(prefs)
        com.blacklabs.linkbin.ui.settings.rotateStyles(prefs, opening = true)
        while (true) {
            kotlinx.coroutines.delay(30_000)
            com.blacklabs.linkbin.ui.theme.ThemeAuto.tick(prefs)
            com.blacklabs.linkbin.ui.settings.rotateStyles(prefs, opening = false)
        }
    }

    LaunchedEffect(vm.snack?.id) {
        val e = vm.snack
        if (e != null) {
            val r = snackbar.showSnackbar(e.message, actionLabel = if (e.undo != null) "Undo" else null, duration = SnackbarDuration.Short)
            if (r == SnackbarResult.ActionPerformed && e.undo != null) vm.undoDelete(e.undo)
        }
    }

    // Page history: tools open other tools by replacing vm.page (LinkSolution -> Explorer,
    // Customizations -> App icon, Settings -> Backup...). Remember the chain so Back returns
    // to the previous page instead of dropping straight to the tab underneath (usually Home).
    // Navigating to the page below the top (an on-screen back arrow) pops the chain;
    // closing to null clears it.
    val pageStack = remember { mutableStateListOf<Page>() }
    // One Back level at a tool root: previous page in the chain, or close to the tab.
    // Header arrows and onBack callbacks use this instead of nulling vm.page, which
    // used to drop the whole chain straight to the tab underneath (usually Home).
    val shellPageBack: () -> Unit = { vm.page = backTarget(pageStack) }
    var lastTab by remember { mutableStateOf(vm.tab) }
    var lastForward by remember { mutableStateOf(vm.overlay != null || vm.web != null || vm.wallpaperSheet) }
    LaunchedEffect(vm.page, vm.tab, vm.overlay, vm.web, vm.wallpaperSheet) {
        val pg = vm.page
        val forward = vm.overlay != null || vm.web != null || vm.wallpaperSheet
        if (pg == null) {
            // Safety net for screens that still close with vm.page = null (e.g. the
            // cleaner): from deeper than one page that is a Back step, so restore the
            // previous page instead of dropping the chain. A null that arrived with a
            // tab switch or a newly opened overlay/web view is forward navigation.
            when (val d = interceptClose(pageStack.toList(), vm.tab != lastTab, forward && !lastForward)) {
                is CloseDecision.Restore -> {
                    pageStack.removeAt(pageStack.lastIndex)
                    vm.page = d.page
                }
                CloseDecision.Allow -> pageStack.clear()
            }
        } else {
            val next = stackAfterNavigate(pageStack.toList(), pg)
            if (next != pageStack.toList()) { pageStack.clear(); pageStack.addAll(next) }
        }
        lastTab = vm.tab
        lastForward = forward
    }

    // Back unwinds the visible stack top-first: overlay, then page (to the previous page in
    // the chain), then tab-local state (selection, search, folder depth), and only at a tab
    // root does it fall back to Home; at Home root this handler is disabled and Back exits.
    // The visible tool's inner pages register InnerBackHandler (below); composed after this
    // handler, theirs runs first, so inner pages pop before the tool itself closes. Layers
    // underneath (tab under a page, page under an overlay, an exiting AnimatedContent
    // screen) are gated off through LocalBackScope so their handlers cannot steal Back.
    val shellQuery by vm.query.collectAsStateWithLifecycle()
    val shellAction = shellBackAction(
        overlayOpen = vm.overlay != null,
        pageOpen = vm.page != null,
        selectionActive = vm.selected.isNotEmpty(),
        tabIsHome = vm.tab == Tab.HOME,
        collectionsFolderOpen = vm.tab == Tab.COLLECTIONS && vm.browseFolder != null,
        vaultSearchActive = vm.tab == Tab.VAULT && shellQuery.text.isNotBlank(),
        vaultFolderOpen = vm.tab == Tab.VAULT && shellQuery.folderId != null,
        filesKindsActive = vm.tab == Tab.FILES && vm.filesKinds.isNotEmpty(),
        filesFolderOpen = vm.tab == Tab.FILES && vm.filesFolder != null
    )
    BackHandler(enabled = shellAction != ShellBackAction.EXIT) {
        when (shellAction) {
            ShellBackAction.CLOSE_OVERLAY -> vm.closeOverlay()
            ShellBackAction.POP_PAGE -> shellPageBack()
            ShellBackAction.CLEAR_SELECTION -> vm.clearSelection()
            ShellBackAction.COLLECTIONS_UP ->
                vm.browseFolder = vm.folders.value.firstOrNull { it.id == vm.browseFolder }?.parentId
            ShellBackAction.VAULT_CLEAR_SEARCH -> vm.setText("")
            ShellBackAction.VAULT_UP ->
                vm.filterFolder(vm.currentFolderOrNull()?.let { id -> vm.folders.value.firstOrNull { it.id == id }?.parentId })
            ShellBackAction.FILES_CLEAR_KINDS -> vm.filesKinds = emptySet()
            ShellBackAction.FILES_UP ->
                vm.filesFolder = vm.folders.value.firstOrNull { it.id == vm.filesFolder }?.parentId
            ShellBackAction.GO_HOME -> vm.tab = Tab.HOME
            ShellBackAction.EXIT -> Unit
        }
    }

    val density = LocalDensity.current
    val topInset = with(density) { WindowInsets.statusBars.getTop(this).toDp() }
    val bottomInset = with(density) { WindowInsets.navigationBars.getBottom(this).toDp() }
    val barCfg = prefs.barConfig()
    val contentPadding = PaddingValues(top = topInset, bottom = barSpace(barCfg) + bottomInset + 12.dp)
    val anim = prefs.animations

    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier.fillMaxSize().pointerInput(vm.tab) {
                detectTapGestures(onLongPress = {
                    if (vm.tab == Tab.HOME || vm.tab == Tab.VAULT || vm.tab == Tab.COLLECTIONS) vm.wallpaperSheet = true
                })
            }
        ) {
            AnimatedContent(
                targetState = vm.tab,
                transitionSpec = {
                    if (!anim) EnterTransition.None togetherWith ExitTransition.None
                    else (fadeIn(tween(240, delayMillis = 60)) + slideInVertically(tween(300, easing = FastOutSlowInEasing)) { it / 28 }) togetherWith fadeOut(tween(120))
                },
                label = "tabs"
            ) { tab ->
                CompositionLocalProvider(
                    LocalBackScope provides (tab == vm.tab && vm.page == null && vm.overlay == null && vm.web == null),
                    LocalShellBack provides shellPageBack
                ) {
                TabFrame(prefs, tabKey(tab)) {
                when (tab) {
                    Tab.HOME -> HomeScreen(vm, contentPadding, actions)
                    Tab.FILES -> FilesScreen(vm, contentPadding, actions.upload)
                    Tab.VAULT -> VaultScreen(vm, contentPadding)
                    Tab.CLONE -> com.blacklabs.linkbin.ui.clone.AppCloneScreen(vm, contentPadding)
                    Tab.COLLECTIONS -> CollectionsScreen(vm, contentPadding)
                    Tab.TAGS -> TagsScreen(vm, contentPadding)
                    Tab.SETTINGS -> SettingsScreen(vm, contentPadding)
                    Tab.APPS -> AppsScreen(vm, contentPadding, actions.installApk)
                    Tab.TOOLS -> ToolsScreen(vm, contentPadding, actions)
                    Tab.OFFICE -> OfficeScreen(vm, contentPadding, actions)
                    Tab.MEDIA -> MediaScreen(vm, contentPadding, actions)
                }
                }
                }
            }
        }

        if (vm.overlay == null && vm.page == null && vm.selected.isEmpty()) {
            LinkBinBottomBar(
                cfg = barCfg,
                tabs = barTabsFrom(prefs.navTabs),
                selected = vm.barKey(),
                bottomInset = bottomInset,
                onSelect = { vm.selectBar(it) },
                onAdd = { vm.addMenu = true },
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
        SnackbarHost(
            snackbar,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = (if (vm.overlay == null && vm.page == null) barSpace(barCfg) + 10.dp else 8.dp) + bottomInset)
        )

        AnimatedContent(
            targetState = vm.overlay,
            transitionSpec = {
                if (!anim) EnterTransition.None togetherWith ExitTransition.None
                else (slideInVertically(tween(320, easing = FastOutSlowInEasing)) { it / 10 } + fadeIn(tween(260))) togetherWith
                    (slideOutVertically(tween(240)) { it / 12 } + fadeOut(tween(200)))
            },
            label = "overlay"
        ) { o ->
            CompositionLocalProvider(
                LocalBackScope provides (o != null && o == vm.overlay && vm.web == null),
                LocalShellBack provides shellPageBack
            ) {
            val screen = when (o) {
                is Overlay.Editor -> "Editor"
                is Overlay.Reader -> "Reader"
                is Overlay.Viewer -> "Viewer"
                is Overlay.ImageEdit -> "ImageEdit"
                is Overlay.VideoEdit -> "VideoEdit"
                null -> null
            }
            ToolTheme(prefs, screen) {
            when (o) {
                is Overlay.Editor -> EditorScreen(vm, o.id, o.prefillUrl)
                is Overlay.Reader -> ReaderScreen(vm, o.id)
                is Overlay.Viewer -> FileViewer(vm, o.fileId) { vm.closeOverlay() }
                is Overlay.ImageEdit -> {
                    val f = files.firstOrNull { it.id == o.fileId }
                    if (f != null) ImageEditor(vm, f) { vm.closeOverlay() } else Spacer(Modifier.size(0.dp))
                }
                is Overlay.VideoEdit -> {
                    val list = o.fileIds.mapNotNull { id -> files.firstOrNull { it.id == id } }
                    if (list.isNotEmpty()) VideoEditor(vm, list) { vm.closeOverlay() } else Spacer(Modifier.size(0.dp))
                }
                null -> Spacer(Modifier.size(0.dp))
            }
            }
            }
        }
        AnimatedContent(
            targetState = vm.page,
            transitionSpec = {
                if (!anim) EnterTransition.None togetherWith ExitTransition.None
                else (slideInHorizontally(tween(320, easing = FastOutSlowInEasing)) { it / 6 } + fadeIn(tween(260))) togetherWith
                    (slideOutHorizontally(tween(240)) { it / 8 } + fadeOut(tween(200)))
            },
            label = "pages"
        ) { pg ->
            CompositionLocalProvider(
                LocalBackScope provides (pg != null && pg == vm.page && vm.overlay == null && vm.web == null),
                LocalShellBack provides shellPageBack
            ) {
            ToolTheme(prefs, pg?.name) {
            when (pg) {
                Page.AUTH -> AuthScreen(vm, firstRun = false)
                Page.ACCOUNT -> AccountScreen(vm)
                Page.RESTORE -> BackupScreen(vm, welcome = true)
                Page.BACKUP -> BackupScreen(vm)
                Page.THEME -> ThemeGalleryScreen(vm)
                Page.ABOUT -> AboutScreen(vm)
                Page.NAVBAR -> com.blacklabs.linkbin.ui.settings.BarStudioScreen(vm)
                Page.CUSTOMS -> com.blacklabs.linkbin.ui.settings.CustomizationsScreen(vm)
                Page.ICONS -> com.blacklabs.linkbin.ui.settings.AppIconScreen(vm)
                Page.TABS -> com.blacklabs.linkbin.ui.settings.TabsCustomScreen(vm)
                Page.HOMEPAGE -> com.blacklabs.linkbin.ui.settings.HomePageScreen(vm)
                Page.LOOKS -> LooksScreen(vm)
                Page.CUSTOMIZE -> CustomizeScreen(vm)
                Page.CHROME -> ChromeImportScreen(vm)
                Page.FONTS -> com.blacklabs.linkbin.ui.settings.FontsScreen(vm)
                Page.POPUPS -> com.blacklabs.linkbin.ui.settings.PopupsScreen(vm)
                Page.SERVICES -> com.blacklabs.linkbin.ui.web.ServicesScreen(vm)
                Page.CLEANER -> com.blacklabs.linkbin.ui.hub.CleanerScreen(vm)
                Page.CHATS -> com.blacklabs.linkbin.ui.chat.ChatsScreen(vm)
                Page.INBOX -> com.blacklabs.linkbin.ui.home.InboxScreen(vm)
                Page.FILEMANAGER -> com.blacklabs.linkbin.ui.explorer.ExplorerScreen(vm)
                Page.PASSWORDS -> com.blacklabs.linkbin.ui.vaultpass.PasswordsScreen(vm)
                Page.HOMEEDIT -> com.blacklabs.linkbin.ui.settings.HomePageScreen(vm)
                Page.NETWORK -> com.blacklabs.linkbin.ui.hub.NetworkScreen(vm)
                Page.LINKSHARE -> com.blacklabs.linkbin.ui.share.LinkShareScreen(onBack = shellPageBack)
                Page.LINKKEYS -> com.blacklabs.linkbin.keyboard.LinkKeysSettingsScreen(onBack = shellPageBack)
                Page.WALLPAPERS -> com.blacklabs.linkbin.wallpapers.WallpapersScreen(onBack = shellPageBack)
                Page.LINKSOLUTION -> com.blacklabs.linkbin.ui.solution.LinkSolutionScreen(
                    onBack = shellPageBack,
                    onOpenExistingTool = { key ->
                        when (key) {
                            "photo_editor" -> actions.editPhoto()
                            "video_editor" -> actions.editVideo()
                            "word_editor" -> vm.newOffice("doc")
                            "excel_editor" -> vm.newOffice("sheet")
                            "pdf_editor", "ppt_editor" -> actions.openDocs()
                            "explorer" -> vm.page = Page.FILEMANAGER
                            "speed_test" -> vm.page = Page.NETWORK
                            "passwords" -> vm.page = Page.PASSWORDS
                            "cleaner" -> vm.page = Page.CLEANER
                            "browser" -> vm.openWeb("https://www.google.com")
                            "app_clone" -> { vm.page = null; vm.tab = Tab.CLONE }
                            "link_share" -> vm.page = Page.LINKSHARE
                            else -> vm.say("That tool is not available yet")
                        }
                    }
                )
                null -> Spacer(Modifier.size(0.dp))
            }
            }
            }
        }
        vm.web?.let { req ->
            CompositionLocalProvider(LocalBackScope provides true, LocalShellBack provides shellPageBack) {
                ToolTheme(prefs, "Web") { com.blacklabs.linkbin.ui.web.WebScreen(vm, req) { vm.web = null } }
            }
        }
        vm.zipBusy?.let { msg ->
            androidx.compose.material3.Surface(
                Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(12.dp),
                shape = androidx.compose.foundation.shape.RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.inverseSurface, shadowElevation = 6.dp
            ) {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.material3.CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.inverseOnSurface)
                    Text("  $msg", color = MaterialTheme.colorScheme.inverseOnSurface, fontSize = 13.sp)
                }
            }
        }
    }

    if (vm.wallpaperSheet) WallpaperSheet(vm) { vm.wallpaperSheet = false }
    vm.dropAsk?.let { d ->
        AlertDialog(
            onDismissRequest = { vm.dropAsk = null },
            title = { Text("Drop into \"${d.targetName}\"") },
            text = { Text("${d.items.count} item(s): ${d.items.label}") },
            confirmButton = { TextButton(onClick = { vm.dropAsk = null; vm.transfer(d.items, d.target, copy = false) }) { Text("Move here") } },
            dismissButton = {
                Row {
                    TextButton(onClick = { vm.dropAsk = null }) { Text("Cancel") }
                    TextButton(onClick = { vm.dropAsk = null; vm.transfer(d.items, d.target, copy = true) }) { Text("Copy here") }
                }
            }
        )
    }
    // First run: offer home-screen shortcuts (everyday seven pre-picked, user can choose any tools).
    var shortcutDismissed by remember { mutableStateOf(prefs.custom("shortcuts.offered", "") == "1") }
    val shortcutOffer = prefs.onboarded && !shortcutDismissed
    if (shortcutOffer && vm.page == null && vm.overlay == null) {
        com.blacklabs.linkbin.services.ShortcutSheet(
            savedSelection = prefs.custom("shortcuts.selected", ""),
            onPersist = { prefs.saveCustom("shortcuts.selected", it) },
            onMessage = { vm.say(it) },
            onDismiss = { prefs.saveCustom("shortcuts.offered", "1"); shortcutDismissed = true }
        )
    }
    vm.pinAsk?.let { p ->
        AlertDialog(
            onDismissRequest = { vm.pinAsk = null },
            title = { Text("Add to home screen?") },
            text = { Text("Put \"${p.label}\" on your phone's home screen. Tapping it opens it straight away in LinkBin.") },
            confirmButton = {
                TextButton(onClick = {
                    val ok = com.blacklabs.linkbin.services.HomeShortcuts.pin(ctx, p.target, p.label, p.color)
                    vm.pinAsk = null
                    vm.say(if (ok) "Shortcut sent to your home screen" else "Your launcher does not allow shortcuts")
                }) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { vm.pinAsk = null }) { Text("Cancel") } }
        )
    }
    if (vm.addMenu) AddSheet(vm, actions) { folder -> naming = folder; namingOpen = true }
    if (namingOpen) {
        val target = naming ?: currentFolder()
        com.blacklabs.linkbin.ui.common.SingleInputDialog(
            if (target != null) "New bin in ${vm.folderPath(target)}" else "New bin", "Name", "", "Create",
            { namingOpen = false; naming = null }
        ) { vm.addFolder(it, target) }
    }
    vm.viewDialog?.let { which -> ViewOptionsDialog(vm.prefs, forFolders = which == "folders") { vm.viewDialog = null } }
    InstallQueueSheet()

    vm.importSummary?.let { summary ->
        AlertDialog(
            onDismissRequest = { vm.importSummary = null },
            title = { Text("Done") },
            text = { Text(summary) },
            confirmButton = { TextButton(onClick = { vm.importSummary = null }) { Text("OK") } }
        )
    }
}

/**
 * Back handling for a tool's own inner navigation (wizard steps, sub-pages, search,
 * selection). Register one of these inside the tool screen, enabled only while an inner
 * page is showing:
 *
 *     InnerBackHandler(enabled = page != LkPage.HOME) { page = LkPage.HOME }
 *
 * Because tool screens compose after the shell's BackHandler, this runs first: Back pops
 * the inner page, and only once no inner handler is enabled does the shell close the tool
 * (returning to the previous page in its chain, or the tab underneath). Without one, Back
 * inside a tool falls straight through to the shell and the whole tool closes.
 */
@Composable
fun InnerBackHandler(enabled: Boolean = true, onBack: () -> Unit) {
    // Gated by LocalBackScope: only the top-most visible layer may consume Back.
    // Without this, a tab screen composed under an open page (or the exiting screen
    // of an AnimatedContent transition) keeps its handler registered after the
    // shell's and steals Back from the screen actually on display.
    BackHandler(enabled = enabled && LocalBackScope.current, onBack = onBack)
}

private class AddItem(val label: String, val icon: ImageVector, val color: Color, val onClick: () -> Unit)

/** The basket "+": everything you can add, placed in the bin you are looking at. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddSheet(vm: VaultViewModel, actions: HomeActions, onNewFolder: (Long?) -> Unit) {
    val target = when (vm.tab) {
        Tab.FILES -> vm.filesFolder
        Tab.VAULT -> vm.currentFolderOrNull()
        Tab.COLLECTIONS -> vm.browseFolder
        else -> null
    }
    val where = target?.let { "Adding into " + vm.folderPath(it) } ?: "Add to LinkBin"
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val look = LocalLook.current
    fun close() { vm.addMenu = false }
    val items = listOf(
        AddItem("New link", Icons.Rounded.Link, look.cat(com.blacklabs.linkbin.ui.theme.Cat.LINKS)) { close(); vm.newLinkFolder = target; vm.openEditor(null) },
        AddItem("Upload files", Icons.Rounded.UploadFile, look.cat(com.blacklabs.linkbin.ui.theme.Cat.MEDIA)) { close(); actions.upload() },
        AddItem("New bin", Icons.Rounded.CreateNewFolder, look.accent) { close(); onNewFolder(target) },
        AddItem("New Excel", Icons.Rounded.TableChart, look.cat(com.blacklabs.linkbin.ui.theme.Cat.SHEETS)) { close(); vm.newOffice("sheet", target) },
        AddItem("New Word", Icons.Rounded.Description, Color(0xFF2F6BD6)) { close(); vm.newOffice("doc", target) },
        AddItem("Images → PDF", Icons.Rounded.PictureAsPdf, look.cat(com.blacklabs.linkbin.ui.theme.Cat.DOCS)) { close(); actions.imagesToPdf() },
        AddItem("Install APKs", Icons.Rounded.Android, look.cat(com.blacklabs.linkbin.ui.theme.Cat.APPS)) { close(); actions.installApk() },
        AddItem("Chrome bookmarks", Icons.Rounded.Bookmarks, look.cat(com.blacklabs.linkbin.ui.theme.Cat.BACKUP)) { close(); actions.chromeImport() },
        AddItem("Edit a photo", Icons.Rounded.AutoFixHigh, Color(0xFFF2A60D)) { close(); actions.editPhoto() },
        AddItem("Edit videos", Icons.Rounded.Movie, Color(0xFFD6336C)) { close(); actions.editVideo() }
    )
    ModalBottomSheet(onDismissRequest = { close() }, sheetState = sheet) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 28.dp)) {
            Text(where, fontWeight = FontWeight.Bold, fontSize = 18.sp, modifier = Modifier.padding(start = 4.dp, bottom = 12.dp))
            LazyVerticalGrid(GridCells.Fixed(4), Modifier.weight(1f, fill = false), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(items) { a ->
                    Column(
                        Modifier.clip(RoundedCornerShape(18.dp)).clickable(onClick = a.onClick).padding(vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            Modifier.size(54.dp).clip(RoundedCornerShape(17.dp)).background(Brush.linearGradient(listOf(mix(a.color, Color.White, 0.2f), a.color))),
                            contentAlignment = Alignment.Center
                        ) { Icon(a.icon, null, tint = Color.White, modifier = Modifier.size(27.dp)) }
                        Text(a.label, fontSize = 11.5.sp, textAlign = TextAlign.Center, maxLines = 2, modifier = Modifier.padding(top = 6.dp))
                    }
                }
            }
        }
    }
}
