package com.blacklabs.linkbin.ui.clone

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.blacklabs.linkbin.VaultViewModel
import com.blacklabs.linkbin.apps.AppActions
import com.blacklabs.linkbin.apps.AppInfo
import com.blacklabs.linkbin.apps.AppScanner
import com.blacklabs.linkbin.apps.InstallQueue
import com.blacklabs.linkbin.clone.CloneEngine
import com.blacklabs.linkbin.clone.CloneJob
import com.blacklabs.linkbin.clone.CloneRecord
import com.blacklabs.linkbin.clone.CloneStage
import com.blacklabs.linkbin.clone.MicroG
import com.blacklabs.linkbin.data.IconCatalog
import com.blacklabs.linkbin.ui.apps.AppIcon
import com.blacklabs.linkbin.ui.common.AlertDialog
import com.blacklabs.linkbin.ui.common.ConfirmDialog
import com.blacklabs.linkbin.ui.common.Icon
import com.blacklabs.linkbin.ui.common.IconPickerDialog
import com.blacklabs.linkbin.ui.common.OnResumeEffect
import com.blacklabs.linkbin.ui.common.rememberSystemSetting
import com.blacklabs.linkbin.ui.common.SingleInputDialog
import com.blacklabs.linkbin.ui.common.sizeText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val cloneDateFmt = SimpleDateFormat("dd MMM yyyy", Locale.US)

/** Apps people most often clone for a second login, shown first when installed. */
private val POPULAR_PACKAGES = listOf(
    "com.whatsapp", "com.whatsapp.w4b", "org.telegram.messenger",
    "com.instagram.android", "com.facebook.katana", "com.facebook.orca",
    "org.thoughtcrime.securesms", "com.snapchat.android", "com.zhiliaoapp.musically"
)

private const val GOOGLE_READY_KEY = "clone.googleReady"
private const val RESTORE_READY_KEY = "clone.restoreReady"

/**
 * Clone Space: a guided setup (services → Google sign-in → clone an app →
 * restore a backup) around real second copies of installed apps — own
 * package name, own data, own login. Steps only show "Done" for things
 * LinkBin can see, or that the user explicitly confirmed.
 */
@Composable
fun AppCloneScreen(vm: VaultViewModel, padding: PaddingValues) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    var apps by remember { mutableStateOf<List<AppInfo>>(emptyList()) }
    var reasons by remember { mutableStateOf<Map<String, String?>>(emptyMap()) }
    var micro by remember { mutableStateOf<MicroG.Status?>(null) }
    var accountVisible by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var refreshTick by remember { mutableStateOf(0) }
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("all") }
    var cloneTarget by remember { mutableStateOf<AppInfo?>(null) }
    var renameTarget by remember { mutableStateOf<CloneRecord?>(null) }
    var deleteTarget by remember { mutableStateOf<CloneRecord?>(null) }
    var infoTarget by remember { mutableStateOf<Pair<AppInfo, String>?>(null) }
    // null = follow the step's status (open while to-do, closed once done)
    var step1Open by remember { mutableStateOf<Boolean?>(null) }
    var step2Open by remember { mutableStateOf<Boolean?>(null) }
    var step4Open by remember { mutableStateOf<Boolean?>(null) }
    com.blacklabs.linkbin.InnerBackHandler(step1Open == true || step2Open == true || step4Open == true) {
        step1Open = false; step2Open = false; step4Open = false
    }

    // Reading the registry through prefs subscribes to its snapshot state,
    // so the list updates as soon as the engine saves a new clone.
    val registryJson = vm.prefs.custom(CloneEngine.REGISTRY_KEY, "")
    val clones = remember(registryJson) { CloneEngine.load(vm.prefs) }
    val cloneCounts = remember(clones) { clones.groupingBy { it.sourcePackage }.eachCount() }
    var resumeTick by remember { mutableIntStateOf(0) }
    val cloneInstalled = remember(clones, refreshTick, resumeTick) {
        clones.associate { it.id to (AppScanner.isInstalled(ctx, it.clonePackage) != null) }
    }
    val cloneStorage = remember(clones, refreshTick) { clones.sumOf { it.apkSize } }
    // Live, not remember(refreshTick): returning from Android's "Install
    // unknown apps" setting must clear the banner at once. This re-reads
    // canRequestPackageInstalls() on every ON_RESUME; the banner's Refresh
    // button calls refreshCanInstall() as a manual fallback.
    val (canInstall, refreshCanInstall) = rememberSystemSetting { InstallQueue.canInstall(ctx) }
    // Same stale-state trap for the setup steps: microG / Google sign-in /
    // a clone installed from Android's installer all change while LinkBin
    // is in the background, so re-check them on resume too.
    OnResumeEffect {
        resumeTick++
        scope.launch {
            val (status, account) = withContext(Dispatchers.IO) {
                MicroG.status(ctx) to (MicroG.visibleGoogleAccountCount(ctx) > 0)
            }
            micro = status
            accountVisible = account
        }
    }
    val jobs = CloneEngine.jobs

    val googleConfirmed = vm.prefs.custom(GOOGLE_READY_KEY, "") == "1"
    val restoreConfirmed = vm.prefs.custom(RESTORE_READY_KEY, "") == "1"

    LaunchedEffect(refreshTick) {
        loading = true
        val scanned = withContext(Dispatchers.IO) {
            IconCatalog.load(ctx)
            val list = AppScanner.list(ctx).sortedBy { it.label.lowercase() }
            val map = list.associate { it.pkg to CloneEngine.blockedReason(ctx, it) }
            ScanResult(list, map, MicroG.status(ctx), MicroG.visibleGoogleAccountCount(ctx) > 0)
        }
        apps = scanned.apps
        reasons = scanned.reasons
        micro = scanned.micro
        accountVisible = scanned.accountVisible
        loading = false
    }

    val shown = remember(apps, reasons, query, filter) {
        apps.filter { app ->
            val matchesFilter = when (filter) {
                "user" -> !app.system
                "system" -> app.system
                "cloneable" -> reasons[app.pkg] == null
                else -> true
            }
            val q = query.trim().lowercase()
            matchesFilter && (q.isEmpty() || app.label.lowercase().contains(q) ||
                app.pkg.lowercase().contains(q))
        }
    }
    val popular = remember(apps, query, filter) {
        if (query.isNotBlank() || filter != "all") emptyList()
        else POPULAR_PACKAGES.mapNotNull { pkg -> apps.firstOrNull { it.pkg == pkg } }
    }

    // ---- wizard status: only what LinkBin can see, or the user confirmed ----
    val step1Status = when {
        micro == null -> StepStatus.CHECKING
        micro!!.hasGoogleServices -> StepStatus.DONE
        else -> StepStatus.TODO
    }
    val step2Done = accountVisible || googleConfirmed
    val step2Status = when {
        micro == null -> StepStatus.CHECKING
        step2Done -> StepStatus.DONE
        else -> StepStatus.TODO
    }
    val step3Status = if (clones.isNotEmpty()) StepStatus.DONE else StepStatus.TODO
    val step4Status = if (restoreConfirmed) StepStatus.DONE else StepStatus.OPTIONAL
    val doneCount = listOf(step1Status, step2Status, step3Status, step4Status)
        .count { it == StepStatus.DONE }

    val whatsapp = apps.firstOrNull { it.pkg == "com.whatsapp" }
    val whatsappClone = clones.firstOrNull {
        it.sourcePackage == "com.whatsapp" || it.sourcePackage == "com.whatsapp.w4b"
    }

    // ---- item indices, so step chips / CTAs can scroll to their section ----
    var cursor = 1 // hero is 0
    if (!canInstall) cursor++
    val jobsIndex = cursor
    if (jobs.isNotEmpty()) cursor += 1 + jobs.size
    cursor++ // setup summary
    val step1Index = cursor++
    val step2Index = cursor++
    cursor++ // My clones header
    cursor += if (clones.isEmpty()) 1 else clones.size
    val step3Index = cursor
    fun scrollTo(index: Int) {
        scope.launch { listState.animateScrollToItem(index) }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().padding(top = padding.calculateTopPadding()),
        contentPadding = PaddingValues(
            start = 14.dp, end = 14.dp,
            bottom = padding.calculateBottomPadding() + 28.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "hero") {
            CloneHero(
                cloneCount = clones.size,
                storage = cloneStorage,
                servicesLabel = when {
                    micro == null -> "Checking Google services…"
                    micro!!.hasMicroGCore -> "Google sign-in via microG"
                    micro!!.hasGoogleCore -> "Google sign-in via Play services"
                    else -> "Google services not set up yet"
                },
                onRefresh = { refreshTick++; refreshCanInstall() }
            )
        }

        if (!canInstall) {
            item(key = "install-permission") {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.Warning, null,
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(24.dp)
                            )
                            Text(
                                "  LinkBin can't install apps yet",
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                        Text(
                            "Clones are built on the phone and installed through Android, " +
                                "which needs \"Install unknown apps\" allowed for LinkBin. " +
                                "Without it, clones can be built but not installed.",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(top = 12.dp)
                        ) {
                            Button(onClick = { InstallQueue.askPermission(ctx) }) {
                                Text("Open setting")
                            }
                            TextButton(onClick = { refreshCanInstall() }) {
                                Icon(
                                    Icons.Rounded.Refresh, null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text("  Refresh")
                            }
                        }
                        Text(
                            "Already allowed it? This banner clears by itself " +
                                "when you come back — or tap Refresh.",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            }
        }

        if (jobs.isNotEmpty()) {
            item(key = "jobs-header") { SectionTitle("Cloning now") }
            items(jobs, key = { "job-" + it.id }) { job ->
                JobCard(job) { CloneEngine.dismissJob(job) }
            }
        }

        item(key = "summary") {
            SetupSummary(
                statuses = listOf(step1Status, step2Status, step3Status, step4Status),
                doneCount = doneCount,
                onStepTap = { step ->
                    when (step) {
                        1 -> { step1Open = true; scrollTo(step1Index) }
                        2 -> { step2Open = true; scrollTo(step2Index) }
                        3 -> scrollTo(step3Index)
                        else -> {
                            step4Open = true
                            // Step 4 sits after the app list; scroll to the end.
                            scope.launch {
                                listState.animateScrollToItem(
                                    listState.layoutInfo.totalItemsCount - 2
                                )
                            }
                        }
                    }
                }
            )
        }

        item(key = "step1") {
            StepShell(
                number = 1,
                title = "Install microG services",
                subtitle = "So clones can use Google sign-in and Drive restore",
                status = step1Status,
                statusText = if (micro?.hasGoogleCore == true) "Already covered" else null,
                expanded = step1Open ?: (step1Status == StepStatus.TODO),
                onToggle = {
                    step1Open = !(step1Open ?: (step1Status == StepStatus.TODO))
                }
            ) {
                Step1Services(
                    status = micro,
                    onDownload = {
                        if (!MicroG.openDownloadPage(ctx)) {
                            vm.say("No browser found to open microg.org")
                        }
                    },
                    onAurora = {
                        val opened = if (micro?.hasAurora == true) {
                            MicroG.openAuroraApp(ctx)
                        } else {
                            MicroG.openAuroraPage(ctx)
                        }
                        if (!opened) vm.say("Could not open Aurora Store")
                    },
                    onAuroraFdroid = {
                        if (!MicroG.openAuroraFdroid(ctx)) {
                            vm.say("No browser found to open F-Droid")
                        }
                    },
                    onSettings = {
                        if (!MicroG.openMicroGSettings(ctx)) {
                            vm.say("microG core is not installed")
                        }
                    },
                    onRefresh = { refreshTick++; refreshCanInstall() }
                )
            }
        }

        item(key = "step2") {
            StepShell(
                number = 2,
                title = "Sign in to Google for your clones",
                subtitle = "The account clones use for Google login and backups",
                status = step2Status,
                expanded = step2Open ?: (step2Status == StepStatus.TODO),
                onToggle = {
                    step2Open = !(step2Open ?: (step2Status == StepStatus.TODO))
                }
            ) {
                Step2GoogleSignIn(
                    status = micro,
                    accountVisible = accountVisible,
                    confirmed = googleConfirmed,
                    onSignIn = {
                        if (!MicroG.openAddGoogleAccount(ctx)) {
                            if (micro?.hasMicroGCore == true &&
                                MicroG.openMicroGSettings(ctx)
                            ) {
                                vm.say("Sign in inside microG settings")
                            } else {
                                vm.say("Could not open the Google sign-in screen")
                            }
                        }
                    },
                    onSettings = {
                        if (!MicroG.openMicroGSettings(ctx)) {
                            vm.say("microG core is not installed")
                        }
                    },
                    onToggleConfirmed = {
                        vm.prefs.saveCustom(
                            GOOGLE_READY_KEY, if (googleConfirmed) "" else "1"
                        )
                    }
                )
            }
        }

        item(key = "my-clones-header") {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(start = 6.dp, top = 10.dp)
            ) {
                Text(
                    "My clones",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                if (clones.isNotEmpty()) {
                    Text(
                        "${clones.size} · ${sizeText(cloneStorage)}",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        if (clones.isEmpty()) {
            item(key = "my-clones-empty") {
                EmptyClones { scrollTo(step3Index) }
            }
        } else {
            items(clones, key = { "clone-" + it.id }) { record ->
                CloneRecordCard(
                    record = record,
                    installed = cloneInstalled[record.id] == true,
                    onOpen = {
                        if (!AppActions.launch(ctx, record.clonePackage)) {
                            vm.say("This clone has no screen to open")
                        }
                    },
                    onInstall = {
                        CloneEngine.installExisting(ctx, record) { _, message ->
                            vm.say(message)
                            refreshTick++
                        }
                    },
                    onRename = { renameTarget = record },
                    onDelete = { deleteTarget = record },
                    onUninstall = { AppActions.uninstall(ctx, record.clonePackage) }
                )
            }
        }

        item(key = "step3") {
            StepShell(
                number = 3,
                title = "Clone an app",
                subtitle = "Pick an app — split apps clone as a full set, with its own login",
                status = step3Status,
                statusText = if (clones.isNotEmpty()) "${clones.size} made" else null,
                expanded = true,
                onToggle = null
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    placeholder = { Text("Search apps, e.g. WhatsApp") },
                    leadingIcon = { Icon(Icons.Rounded.Search, null) },
                    trailingIcon = if (query.isNotEmpty()) {
                        {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Rounded.Close, "Clear search")
                            }
                        }
                    } else {
                        null
                    },
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(top = 10.dp)
                ) {
                    items(
                        listOf(
                            "all" to "All apps",
                            "cloneable" to "Can be cloned",
                            "user" to "My apps",
                            "system" to "System"
                        )
                    ) { (key, label) ->
                        val selected = filter == key
                        Surface(
                            onClick = { filter = key },
                            shape = RoundedCornerShape(50),
                            color = if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Text(
                                if (selected) "✓  $label" else label,
                                Modifier.padding(horizontal = 15.dp, vertical = 9.dp),
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 13.sp,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
                if (popular.isNotEmpty()) {
                    Text(
                        "Often cloned for a second login",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 14.dp, bottom = 8.dp)
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(popular, key = { "pop-" + it.pkg }) { app ->
                            val reason = reasons[app.pkg]
                            Surface(
                                onClick = {
                                    if (reason == null) cloneTarget = app
                                    else infoTarget = app to reason
                                },
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.padding(
                                        horizontal = 14.dp, vertical = 12.dp
                                    )
                                ) {
                                    AppIcon(app.pkg, null, 46.dp)
                                    Text(
                                        app.label,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(top = 6.dp)
                                    )
                                    Text(
                                        when {
                                            reason != null -> "Can't clone"
                                            app.hasSplits ->
                                                "Tap to clone · " +
                                                    (CloneEngine.splitBadge(app) ?: "split app")
                                            else -> "Tap to clone"
                                        },
                                        fontSize = 11.sp,
                                        color = if (reason == null) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.error
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (loading && apps.isEmpty()) {
            item(key = "apps-loading") {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth().padding(32.dp)
                ) {
                    CircularProgressIndicator()
                    Text(
                        "Looking at your installed apps…",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 12.dp)
                    )
                }
            }
        } else if (shown.isEmpty()) {
            item(key = "apps-empty") {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth().padding(28.dp)
                ) {
                    Icon(
                        Icons.Rounded.Search, null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(40.dp)
                    )
                    Text(
                        "No apps match \"$query\".",
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 10.dp)
                    )
                    TextButton(onClick = { query = ""; filter = "all" }) {
                        Text("Show all apps")
                    }
                }
            }
        } else {
            items(shown, key = { "app-" + it.pkg }) { app ->
                AppCloneRow(
                    app = app,
                    cloneCount = cloneCounts[app.pkg] ?: 0,
                    reason = reasons[app.pkg],
                    hint = CloneEngine.secondLoginHint(app.pkg),
                    onClone = { cloneTarget = app },
                    onWhy = { reason -> infoTarget = app to reason }
                )
            }
        }

        item(key = "step4") {
            StepShell(
                number = 4,
                title = "Restore your backup",
                subtitle = "WhatsApp chats, step by step — only if you need it",
                status = step4Status,
                expanded = step4Open ?: (whatsappClone != null && !restoreConfirmed),
                onToggle = {
                    step4Open = !(step4Open ?: (whatsappClone != null && !restoreConfirmed))
                }
            ) {
                WhatsAppRestoreGuide(
                    whatsapp = whatsapp,
                    whatsappReason = whatsapp?.let { reasons[it.pkg] },
                    whatsappClone = whatsappClone,
                    cloneInstalled = whatsappClone?.let {
                        cloneInstalled[it.id] == true
                    } == true,
                    restoredConfirmed = restoreConfirmed,
                    onCloneWhatsApp = { whatsapp?.let { cloneTarget = it } },
                    onFindWhatsApp = {
                        query = "WhatsApp"
                        filter = "all"
                        scrollTo(step3Index)
                    },
                    onOpenClone = {
                        whatsappClone?.let { record ->
                            if (!AppActions.launch(ctx, record.clonePackage)) {
                                vm.say("This clone has no screen to open")
                            }
                        }
                    },
                    onToggleRestored = {
                        vm.prefs.saveCustom(
                            RESTORE_READY_KEY, if (restoreConfirmed) "" else "1"
                        )
                    }
                )
            }
        }

        item(key = "honest-limits") { HonestLimitsCard() }
    }

    cloneTarget?.let { app ->
        CloneDialog(
            app = app,
            existingCount = cloneCounts[app.pkg] ?: 0,
            microStatus = micro,
            onDismiss = { cloneTarget = null },
            onCreate = { name, iconKey ->
                cloneTarget = null
                CloneEngine.startClone(ctx, vm.prefs, app, name, iconKey) { _, message ->
                    vm.say(message)
                    refreshTick++
                }
                vm.say("Building your clone of ${app.label}…")
                scrollTo(jobsIndex)
            }
        )
    }

    renameTarget?.let { record ->
        SingleInputDialog(
            title = "Rename clone",
            label = "Name in LinkBin",
            initial = record.name,
            confirm = "Save",
            onDismiss = { renameTarget = null },
            onConfirm = { name ->
                if (name.isNotBlank()) {
                    CloneEngine.rename(vm.prefs, record.id, name.trim())
                    vm.say("Renamed in LinkBin. The launcher name stays as built.")
                }
            }
        )
    }

    deleteTarget?.let { record ->
        ConfirmDialog(
            title = "Delete this clone record?",
            message = "This removes \"${record.name}\" from My clones and deletes its " +
                (when {
                    record.merged ->
                        "built merged APK (base + ${record.sourceSplitCount} splits " +
                            "in one file, ${sizeText(record.apkSize)}). "
                    record.isSplitClone ->
                        "built APK set (base + ${record.splitCount} splits, " +
                            "${sizeText(record.apkSize)}). "
                    else -> "built APK (${sizeText(record.apkSize)}). "
                }) +
                "The installed clone itself is not uninstalled, and its data " +
                "is not touched.",
            confirm = "Delete",
            onDismiss = { deleteTarget = null },
            onConfirm = {
                CloneEngine.removeRecord(vm.prefs, record.id)
                vm.say("Clone record deleted")
            }
        )
    }

    infoTarget?.let { (app, reason) ->
        AlertDialog(
            onDismissRequest = { infoTarget = null },
            title = { Text("Why ${app.label} can't be cloned") },
            text = {
                Text(
                    reason + (CloneEngine.splitDetail(app)?.let { detail ->
                        "\n\nInstalled as ${CloneEngine.splitBadge(app)}: $detail."
                    } ?: "")
                )
            },
            confirmButton = {
                TextButton(onClick = { infoTarget = null }) { Text("Got it") }
            }
        )
    }
}

private data class ScanResult(
    val apps: List<AppInfo>,
    val reasons: Map<String, String?>,
    val micro: MicroG.Status,
    val accountVisible: Boolean
)

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(start = 6.dp, top = 10.dp)
    )
}

// ---------- hero + setup summary ----------

@Composable
private fun CloneHero(
    cloneCount: Int,
    storage: Long,
    servicesLabel: String,
    onRefresh: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    Box(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(30.dp)).background(
            Brush.linearGradient(listOf(cs.primaryContainer, cs.secondaryContainer))
        )
    ) {
        // soft decorative circles
        Box(
            Modifier.size(190.dp).offset(x = 250.dp, y = (-70).dp)
                .clip(CircleShape).background(cs.primary.copy(alpha = 0.13f))
        )
        Box(
            Modifier.size(120.dp).offset(x = 300.dp, y = 60.dp)
                .clip(CircleShape).background(cs.secondary.copy(alpha = 0.16f))
        )
        Column(Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // two overlapping tiles: original + its clone
                Box(Modifier.size(width = 74.dp, height = 58.dp)) {
                    Box(
                        Modifier.size(52.dp).clip(RoundedCornerShape(16.dp))
                            .background(cs.surfaceContainerHigh),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.Layers, null,
                            tint = cs.onSurfaceVariant, modifier = Modifier.size(27.dp)
                        )
                    }
                    Box(
                        Modifier.size(52.dp).offset(x = 22.dp, y = 6.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Brush.linearGradient(listOf(cs.primary, cs.secondary))),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.ContentCopy, null,
                            tint = cs.onPrimary, modifier = Modifier.size(27.dp)
                        )
                    }
                }
                Column(Modifier.weight(1f).padding(start = 14.dp)) {
                    Text(
                        "Clone Space",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = cs.onPrimaryContainer
                    )
                    Text(
                        "A second copy of any app, with its own login, chats and " +
                            "data — right next to the original.",
                        fontSize = 14.sp,
                        color = cs.onPrimaryContainer
                    )
                }
                IconButton(onClick = onRefresh) {
                    Icon(Icons.Rounded.Refresh, "Refresh", tint = cs.onPrimaryContainer)
                }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(top = 16.dp)
            ) {
                HeroChip(
                    if (cloneCount == 0) "No clones yet"
                    else "$cloneCount clone${if (cloneCount == 1) "" else "s"}"
                )
                if (cloneCount > 0) {
                    HeroChip("${sizeText(storage)} of clone APKs")
                }
                HeroChip(servicesLabel)
            }
        }
    }
}

@Composable
private fun HeroChip(text: String) {
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f)
    ) {
        Text(
            text,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun SetupSummary(
    statuses: List<StepStatus>,
    doneCount: Int,
    onStepTap: (Int) -> Unit
) {
    val labels = listOf("Services", "Google sign-in", "Clone an app", "Restore")
    val fraction by animateFloatAsState(
        targetValue = doneCount / 4f,
        label = "clone-setup-progress"
    )
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Set up Clone Space",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    "$doneCount of 4 done",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            LinearProgressIndicator(
                progress = { fraction.coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
                    .height(8.dp).clip(RoundedCornerShape(50))
            )
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth().padding(top = 14.dp)
            ) {
                statuses.forEachIndexed { index, status ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.weight(1f).clip(RoundedCornerShape(16.dp))
                            .clickable { onStepTap(index + 1) }
                            .padding(vertical = 6.dp)
                    ) {
                        Box(
                            Modifier.size(34.dp).clip(CircleShape).background(
                                when (status) {
                                    StepStatus.DONE -> CloneGreen
                                    StepStatus.TODO -> MaterialTheme.colorScheme.primary
                                    else -> MaterialTheme.colorScheme.surfaceVariant
                                }
                            ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (status == StepStatus.DONE) {
                                Icon(
                                    Icons.Rounded.Check, "Done",
                                    tint = Color.White, modifier = Modifier.size(19.dp)
                                )
                            } else {
                                Text(
                                    "${index + 1}",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = if (status == StepStatus.TODO) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }
                        Text(
                            labels[index],
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 5.dp)
                        )
                    }
                }
            }
            Text(
                "Steps 1–3 are the setup. Step 4 is only for restoring a backup, " +
                    "like WhatsApp chats. Tap a step to jump to it.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
    }
}

// ---------- jobs and clones ----------

@Composable
private fun JobCard(job: CloneJob, onDismiss: () -> Unit) {
    val stageLabel = when (job.stage) {
        CloneStage.COPYING -> "Copying the app"
        CloneStage.PATCHING -> "Giving it a new identity"
        CloneStage.SIGNING -> "Signing the clone"
        CloneStage.INSTALLING -> "Installing — confirm on screen"
        CloneStage.DONE -> "Installed"
        CloneStage.QUEUED -> "Built — queued to install, not installed yet"
        CloneStage.FAILED -> "Failed"
    }
    val fraction by animateFloatAsState(
        targetValue = job.fraction.coerceIn(0f, 1f),
        label = "clone-job-progress"
    )
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = if (job.stage == CloneStage.FAILED) {
            MaterialTheme.colorScheme.errorContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                when (job.stage) {
                    CloneStage.DONE -> Icon(
                        Icons.Rounded.CheckCircle, null,
                        tint = CloneGreen, modifier = Modifier.size(26.dp)
                    )
                    CloneStage.FAILED -> Icon(
                        Icons.Rounded.ErrorOutline, null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(26.dp)
                    )
                    CloneStage.QUEUED -> Icon(
                        Icons.Rounded.InstallMobile, null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(26.dp)
                    )
                    else -> CircularProgressIndicator(
                        Modifier.size(24.dp), strokeWidth = 3.dp
                    )
                }
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text(
                        job.name,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "${job.sourceLabel} · ${job.sourcePackage} → " +
                            job.clonePackage,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        stageLabel +
                            (if (job.splitCount > 0) {
                                " · base + ${job.splitCount} splits → one merged APK"
                            } else {
                                ""
                            }) +
                            if (!job.finished) " · ${(fraction * 100).toInt()}%" else "",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (job.stage == CloneStage.FAILED) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.primary
                        }
                    )
                }
                if (job.finished) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, "Dismiss")
                    }
                }
            }
            if (!job.finished) {
                LinearProgressIndicator(
                    progress = { fraction },
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
                        .height(8.dp).clip(RoundedCornerShape(50))
                )
            }
            Text(
                job.message,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp)
            )
            if (job.details.isNotBlank() && job.details != job.message) {
                var showDetails by remember(job.id) { mutableStateOf(false) }
                TextButton(
                    onClick = { showDetails = !showDetails },
                    modifier = Modifier.padding(top = 2.dp)
                ) {
                    Text(if (showDetails) "Hide details" else "Details")
                }
                if (showDetails) {
                    Text(
                        job.details,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                    val clipboard = LocalClipboardManager.current
                    TextButton(
                        onClick = { clipboard.setText(AnnotatedString(job.details)) },
                        modifier = Modifier.padding(top = 2.dp)
                    ) {
                        Icon(
                            Icons.Rounded.ContentCopy, null,
                            modifier = Modifier.size(16.dp)
                        )
                        Text("  Copy exact result")
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyClones(onStart: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 28.dp)
        ) {
            Box(Modifier.size(width = 96.dp, height = 76.dp)) {
                Box(
                    Modifier.size(64.dp).clip(RoundedCornerShape(20.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.Layers, null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(32.dp)
                    )
                }
                Box(
                    Modifier.size(64.dp).offset(x = 32.dp, y = 12.dp)
                        .clip(RoundedCornerShape(20.dp)).background(
                            Brush.linearGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primary,
                                    MaterialTheme.colorScheme.secondary
                                )
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.ContentCopy, null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(32.dp)
                    )
                }
            }
            Text(
                "No clones yet",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 16.dp)
            )
            Text(
                "Clone WhatsApp for a second number, or any app for a second " +
                    "account. Split apps (WhatsApp, Facebook, Messenger…) are " +
                    "merged into one APK and cloned. You can make as many clones as you " +
                    "like — each one keeps its own login and data.",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp)
            )
            Button(onClick = onStart, modifier = Modifier.padding(top = 16.dp)) {
                Icon(Icons.Rounded.ContentCopy, null, Modifier.size(18.dp))
                Text("  Clone your first app")
            }
        }
    }
}

@Composable
private fun CloneRecordCard(
    record: CloneRecord,
    installed: Boolean,
    onOpen: () -> Unit,
    onInstall: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onUninstall: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (record.iconKey.isNotBlank()) {
                    Box(
                        Modifier.size(64.dp).clip(RoundedCornerShape(18.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        AsyncImage(
                            model = IconCatalog.assetUri(record.iconKey),
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size(50.dp)
                        )
                    }
                } else {
                    AppIcon(
                        if (installed) record.clonePackage else record.sourcePackage,
                        null, 64.dp
                    )
                }
                Column(Modifier.weight(1f).padding(start = 14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            record.name,
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Spacer(Modifier.width(8.dp))
                        StatusPill(
                            if (installed) StepStatus.DONE else StepStatus.OPTIONAL,
                            if (installed) "Installed" else "Not installed"
                        )
                    }
                    Text(
                        "Clone of ${record.sourceLabel}",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        record.clonePackage,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(top = 12.dp)
            ) {
                if (record.merged) {
                    CloneMetaChip(
                        Icons.Rounded.Layers,
                        "Merged · base + ${record.sourceSplitCount} splits in one APK"
                    )
                } else if (record.isSplitClone) {
                    CloneMetaChip(
                        Icons.Rounded.Layers,
                        "Base + ${record.splitCount} splits"
                    )
                }
                CloneMetaChip(Icons.Rounded.Storage, sizeText(record.apkSize))
                if (record.versionName.isNotBlank()) {
                    CloneMetaChip(null, "v${record.versionName}")
                }
                CloneMetaChip(
                    null,
                    "Made ${cloneDateFmt.format(Date(record.createdAt))}"
                )
            }
            if (record.mergeNote.isNotBlank()) {
                var showNote by remember(record.id) { mutableStateOf(false) }
                TextButton(
                    onClick = { showNote = !showNote },
                    modifier = Modifier.padding(top = 2.dp)
                ) {
                    Text(if (showNote) "Hide build details" else "Build details")
                }
                if (showNote) {
                    Text(
                        record.mergeNote,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }
            if (!record.labelApplied) {
                Text(
                    "On the launcher this clone keeps the original app name — " +
                        "Android would not let LinkBin rename it.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(top = 14.dp)
            ) {
                if (installed) {
                    Button(onClick = onOpen, modifier = Modifier.weight(1f)) {
                        Icon(
                            Icons.AutoMirrored.Rounded.OpenInNew, null,
                            Modifier.size(17.dp)
                        )
                        Text("  Open clone")
                    }
                } else {
                    Button(onClick = onInstall, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.InstallMobile, null, Modifier.size(17.dp))
                        Text("  Install clone")
                    }
                }
                FilledTonalButton(onClick = onRename) {
                    Icon(Icons.Rounded.Edit, null, Modifier.size(16.dp))
                    Text("  Rename")
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Rounded.Delete, "Delete clone record")
                }
            }
            if (installed) {
                TextButton(onClick = onUninstall) {
                    Text("Uninstall clone from phone")
                }
            }
        }
    }
}

@Composable
private fun CloneMetaChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector?,
    text: String
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        ) {
            if (icon != null) {
                Icon(
                    icon, null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(Modifier.width(4.dp))
            }
            Text(
                text,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

// ---------- Step 3 app list ----------

@Composable
private fun AppCloneRow(
    app: AppInfo,
    cloneCount: Int,
    reason: String?,
    hint: String?,
    onClone: () -> Unit,
    onWhy: (String) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth()
            .clickable(enabled = reason != null) { reason?.let(onWhy) }
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppIcon(app.pkg, null, 56.dp)
            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        app.label,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 16.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (cloneCount > 0) {
                        Spacer(Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = CloneGreen.copy(alpha = 0.16f)
                        ) {
                            Text(
                                "$cloneCount clone${if (cloneCount == 1) "" else "s"}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = CloneGreen,
                                modifier = Modifier.padding(
                                    horizontal = 8.dp, vertical = 3.dp
                                )
                            )
                        }
                    }
                    CloneEngine.splitBadge(app)?.let { badge ->
                        Spacer(Modifier.width(8.dp))
                        CloneMetaChip(Icons.Rounded.Layers, badge)
                    }
                }
                Text(
                    "${app.pkg} · ${sizeText(app.size)}" +
                        if (app.versionName.isNotBlank()) " · v${app.versionName}" else "",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (reason == null) {
                    CloneEngine.splitDetail(app)?.let { detail ->
                        Text(
                            detail,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 3.dp)
                        )
                    }
                }
                when {
                    reason != null -> Text(
                        "Can't be cloned — tap to see why",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(top = 3.dp)
                    )
                    hint != null -> Text(
                        hint,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 3.dp)
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            if (reason == null) {
                Button(onClick = onClone) {
                    Icon(Icons.Rounded.ContentCopy, null, Modifier.size(16.dp))
                    Text("  Clone")
                }
            } else {
                IconButton(onClick = { onWhy(reason) }) {
                    Icon(
                        Icons.Rounded.Info, "Why this app can't be cloned",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

/**
 * Compact clone confirmation: icon + name first, three short facts, and the full
 * honest warnings behind "Details". The old version stacked every warning as one
 * non-scrolling wall of text that was clipped above the buttons. Content scrolls
 * inside a screen-relative cap; Cancel / Create clone stay fixed below it, so
 * nothing is unreachable at large font scale or in a short window.
 */
@Composable
private fun CloneDialog(
    app: AppInfo,
    existingCount: Int,
    microStatus: MicroG.Status?,
    onDismiss: () -> Unit,
    onCreate: (String, String) -> Unit
) {
    var name by remember(app.pkg) {
        mutableStateOf(
            if (existingCount == 0) "${app.label} 2"
            else "${app.label} ${existingCount + 2}"
        )
    }
    var iconKey by remember(app.pkg) { mutableStateOf("") }
    var pickingIcon by remember { mutableStateOf(false) }
    var showDetails by remember(app.pkg) { mutableStateOf(false) }
    val cs = MaterialTheme.colorScheme
    val contentMaxHeight = minOf(520f, LocalConfiguration.current.screenHeightDp * 0.55f).dp
    val isWhatsApp = app.pkg == "com.whatsapp" || app.pkg == "com.whatsapp.w4b"

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Clone ${app.label}?") },
        text = {
            Column(
                Modifier.heightIn(max = contentMaxHeight)
                    .verticalScroll(rememberScrollState())
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (iconKey.isNotBlank()) {
                        Box(
                            Modifier.size(56.dp).clip(RoundedCornerShape(16.dp))
                                .background(cs.surfaceVariant),
                            contentAlignment = Alignment.Center
                        ) {
                            AsyncImage(
                                model = IconCatalog.assetUri(iconKey),
                                contentDescription = null,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.size(44.dp)
                            )
                        }
                    } else {
                        AppIcon(app.pkg, null, 56.dp)
                    }
                    Column(Modifier.weight(1f).padding(start = 14.dp)) {
                        Text(
                            app.label,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            app.pkg,
                            fontSize = 12.sp,
                            color = cs.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Row(
                    Modifier.padding(top = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    TextButton(onClick = { pickingIcon = true }) {
                        Text("Choose a different icon")
                    }
                    if (iconKey.isNotBlank()) {
                        TextButton(onClick = { iconKey = "" }) {
                            Text("Use original icon")
                        }
                    }
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Clone name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(14.dp))
                CloneBullet(
                    Icons.Rounded.CheckCircle, cs.primary,
                    if (app.hasSplits)
                        "New copy (base + ${app.splitPaths.size} splits) with empty " +
                            "data and its own login — your original is not touched."
                    else
                        "New copy with empty data and its own login — " +
                            "your original is not touched."
                )
                CloneBullet(
                    Icons.Rounded.Warning, cs.error,
                    if (isWhatsApp)
                        "Verify with a second number you can afford to lose — " +
                            "not your main number."
                    else
                        "Signed by LinkBin, not ${app.label}'s developer — " +
                            "some apps refuse clones."
                )
                CloneBullet(
                    Icons.Rounded.Info, cs.primary,
                    when {
                        microStatus == null -> "Checking Google services for the clone…"
                        microStatus.hasMicroGCore ->
                            "Google sign-in in the clone goes through microG."
                        microStatus.hasGoogleCore ->
                            "Google sign-in in the clone uses this phone's Play services."
                        microStatus.needsMicroG ->
                            "No Google services yet — sign-in won't work until Step 1."
                        else -> "Google sign-in in the clone may or may not work."
                    }
                )
                Row(
                    Modifier.fillMaxWidth().padding(top = 6.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { showDetails = !showDetails }
                        .padding(vertical = 10.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Details & honest limits",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = cs.primary,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        if (showDetails) Icons.Rounded.ExpandLess
                        else Icons.Rounded.ExpandMore,
                        contentDescription = if (showDetails) "Hide details" else "Show details",
                        tint = cs.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }
                AnimatedVisibility(
                    visible = showDetails,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    Column {
                        CloneEngine.compatibilityNote(app)?.let { note ->
                            Text(
                                note,
                                fontSize = 13.sp,
                                color = cs.onSurfaceVariant,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                        Text(
                            MicroG.cloneSignInNote(microStatus),
                            fontSize = 13.sp,
                            color = cs.onSurfaceVariant,
                            modifier = Modifier.padding(top = 10.dp)
                        )
                        Text(
                            "What happens:\n" +
                                "• A new app installs next to ${app.label}, with empty data " +
                                "and its own login. Your original is not touched.\n" +
                                "• Android asks you to confirm the install.\n" +
                                "• The name and icon you pick show in LinkBin; on the " +
                                "launcher the clone may keep the original name and icon.\n" +
                                "• The clone is signed by LinkBin, not by ${app.label}'s " +
                                "developer, so apps that check their signature may refuse " +
                                "to run as clones.",
                            fontSize = 13.sp,
                            color = cs.onSurfaceVariant,
                            modifier = Modifier.padding(top = 12.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { if (name.isNotBlank()) onCreate(name.trim(), iconKey) },
                enabled = name.isNotBlank()
            ) { Text("Create clone") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )

    if (pickingIcon) {
        IconPickerDialog(
            current = iconKey,
            currentColor = 0L,
            initialQuery = app.label,
            onDismiss = { pickingIcon = false }
        ) { key, _ -> iconKey = key }
    }
}

@Composable
private fun CloneBullet(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    text: String
) {
    Row(
        Modifier.fillMaxWidth().padding(bottom = 10.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(19.dp))
        Text(
            text,
            fontSize = 13.5.sp,
            lineHeight = 18.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f).padding(start = 10.dp)
        )
    }
}
