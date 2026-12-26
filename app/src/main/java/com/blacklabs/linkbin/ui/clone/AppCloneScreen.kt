package com.blacklabs.linkbin.ui.clone

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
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
import com.blacklabs.linkbin.ui.common.SingleInputDialog
import com.blacklabs.linkbin.ui.common.sizeText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val cloneDateFmt = SimpleDateFormat("dd MMM yyyy", Locale.US)

/**
 * Clone Space: make real second copies of installed apps (own package name,
 * own data, own login) and the microG center that gives those clones Google
 * services and account sign-in where the phone allows it.
 */
@Composable
fun AppCloneScreen(vm: VaultViewModel, padding: PaddingValues) {
    val ctx = LocalContext.current
    var apps by remember { mutableStateOf<List<AppInfo>>(emptyList()) }
    var reasons by remember { mutableStateOf<Map<String, String?>>(emptyMap()) }
    var micro by remember { mutableStateOf<MicroG.Status?>(null) }
    var loading by remember { mutableStateOf(true) }
    var refreshTick by remember { mutableStateOf(0) }
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("all") }
    var cloneTarget by remember { mutableStateOf<AppInfo?>(null) }
    var renameTarget by remember { mutableStateOf<CloneRecord?>(null) }
    var deleteTarget by remember { mutableStateOf<CloneRecord?>(null) }
    var infoTarget by remember { mutableStateOf<Pair<AppInfo, String>?>(null) }

    // Reading the registry through prefs subscribes to its snapshot state,
    // so the list updates as soon as the engine saves a new clone.
    val registryJson = vm.prefs.custom(CloneEngine.REGISTRY_KEY, "")
    val clones = remember(registryJson) { CloneEngine.load(vm.prefs) }
    val cloneCounts = remember(clones) { clones.groupingBy { it.sourcePackage }.eachCount() }
    val cloneInstalled = remember(clones, refreshTick) {
        clones.associate { it.id to (AppScanner.isInstalled(ctx, it.clonePackage) != null) }
    }
    val cloneStorage = remember(clones, refreshTick) { clones.sumOf { it.apkSize } }
    val canInstall = remember(refreshTick) { InstallQueue.canInstall(ctx) }
    val jobs = CloneEngine.jobs

    LaunchedEffect(refreshTick) {
        loading = true
        val (list, reasonMap, status) = withContext(Dispatchers.IO) {
            IconCatalog.load(ctx)
            val scanned = AppScanner.list(ctx).sortedBy { it.label.lowercase() }
            val map = scanned.associate { it.pkg to CloneEngine.blockedReason(ctx, it) }
            Triple(scanned, map, MicroG.status(ctx))
        }
        apps = list
        reasons = reasonMap
        micro = status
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
            matchesFilter && (q.isEmpty() || app.label.lowercase().contains(q) || app.pkg.lowercase().contains(q))
        }
    }

    LazyColumn(
        Modifier.fillMaxSize().padding(top = padding.calculateTopPadding()),
        contentPadding = PaddingValues(
            start = 12.dp, end = 12.dp,
            bottom = padding.calculateBottomPadding() + 24.dp
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item { CloneHeader(clones.size, cloneStorage) { refreshTick++ } }

        if (!canInstall) {
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text(
                            "LinkBin can't install apps yet",
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Text(
                            "Clones are built on the phone and installed through Android, which needs " +
                                "\"Install unknown apps\" allowed for LinkBin.",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                        Button(
                            onClick = { InstallQueue.askPermission(ctx) },
                            modifier = Modifier.padding(top = 10.dp)
                        ) { Text("Open setting") }
                    }
                }
            }
        }

        item {
            MicroGCard(
                status = micro,
                onDownload = { if (!MicroG.openDownloadPage(ctx)) vm.say("No browser found to open microg.org") },
                onAurora = {
                    val opened = if (micro?.hasAurora == true) MicroG.openAuroraApp(ctx) else MicroG.openAuroraPage(ctx)
                    if (!opened) vm.say("Could not open Aurora Store")
                },
                onAuroraFdroid = { if (!MicroG.openAuroraFdroid(ctx)) vm.say("No browser found to open F-Droid") },
                onSettings = { if (!MicroG.openMicroGSettings(ctx)) vm.say("microG core is not installed") },
                onAddAccount = {
                    if (!MicroG.openAddGoogleAccount(ctx)) {
                        vm.say("Open microG settings and sign in there")
                    }
                }
            )
        }

        if (jobs.isNotEmpty()) {
            item { SectionTitle("Clone jobs") }
            items(jobs, key = { it.id }) { job ->
                JobCard(job) { CloneEngine.dismissJob(job) }
            }
        }

        item { SectionTitle("My clones (${clones.size})") }
        if (clones.isEmpty()) {
            item {
                Text(
                    "No clones yet. Pick an app below and tap Clone — each clone gets its own " +
                        "package name, data and login, and you can make as many as you like.",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 6.dp)
                )
            }
        } else {
            items(clones, key = { it.id }) { record ->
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

        item { SectionTitle("Installed apps") }
        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                placeholder = { Text("App name or package") },
                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)
            )
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(
                    listOf(
                        "all" to "All",
                        "user" to "User",
                        "system" to "System",
                        "cloneable" to "Cloneable"
                    )
                ) { (key, label) ->
                    val selected = filter == key
                    Surface(
                        onClick = { filter = key },
                        shape = RoundedCornerShape(22.dp),
                        color = if (selected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.surfaceContainer
                    ) {
                        Text(
                            if (selected) "✓  $label" else label,
                            Modifier.padding(horizontal = 15.dp, vertical = 10.dp),
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (selected) MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        if (loading && apps.isEmpty()) {
            item {
                Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
        } else if (shown.isEmpty()) {
            item {
                Text(
                    "No apps match.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp)
                )
            }
        } else {
            items(shown, key = { it.pkg }) { app ->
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

        item { CloneNotesCard() }
    }

    cloneTarget?.let { app ->
        CloneDialog(
            app = app,
            existingCount = cloneCounts[app.pkg] ?: 0,
            onDismiss = { cloneTarget = null },
            onCreate = { name, iconKey ->
                cloneTarget = null
                CloneEngine.startClone(ctx, vm.prefs, app, name, iconKey) { _, message ->
                    vm.say(message)
                    refreshTick++
                }
                vm.say("Building clone of ${app.label}…")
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
            title = "Delete clone record?",
            message = "This removes \"${record.name}\" from My Clones and deletes its built APK " +
                "(${sizeText(record.apkSize)}). The installed clone itself is not uninstalled.",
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
            text = { Text(reason) },
            confirmButton = {
                TextButton(onClick = { infoTarget = null }) { Text("OK") }
            }
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = 6.dp, top = 8.dp)
    )
}

@Composable
private fun CloneHeader(cloneCount: Int, storage: Long, onRefresh: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(52.dp).clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Rounded.ContentCopy, null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(28.dp)
                )
            }
            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                Text(
                    "Clone Space",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Text(
                    "Real second copies of your apps, each with its own login and data.",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(top = 6.dp)
                ) {
                    Icon(
                        Icons.Rounded.Storage, null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        "  $cloneCount clone(s) · ${sizeText(storage)} of built APKs",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
            IconButton(onClick = onRefresh) {
                Icon(
                    Icons.Rounded.Refresh, "Refresh",
                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
    }
}

// ---------- microG center ----------

@Composable
private fun MicroGCard(
    status: MicroG.Status?,
    onDownload: () -> Unit,
    onAurora: () -> Unit,
    onAuroraFdroid: () -> Unit,
    onSettings: () -> Unit,
    onAddAccount: () -> Unit
) {
    var showInfo by remember { mutableStateOf(false) }
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.AccountCircle, null, tint = MaterialTheme.colorScheme.primary)
                Text(
                    "Google services for clones (microG)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(start = 10.dp)
                )
            }
            Spacer(Modifier.height(10.dp))
            if (status == null) {
                Text("Checking what's installed…", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                StatusRow(
                    title = "microG core",
                    detail = when (status.core.kind) {
                        MicroG.Kind.MICROG ->
                            "Installed · ${status.core.label} ${status.core.versionName}".trim()
                        MicroG.Kind.GOOGLE ->
                            "Google Play services is installed instead (${status.core.versionName}). " +
                                "Clones use it like any app, signed with LinkBin's key."
                        MicroG.Kind.MISSING ->
                            "Not installed. Apps that need Play services may not sign in inside clones."
                        MicroG.Kind.UNKNOWN ->
                            "Something is in the Play services slot (${status.core.label} ${status.core.versionName}) " +
                                "but it does not identify as microG or Google."
                    },
                    good = status.hasMicroGCore,
                    present = status.core.present
                )
                StatusRow(
                    title = "Store companion",
                    detail = when (status.companion.kind) {
                        MicroG.Kind.MICROG ->
                            "microG Companion installed · ${status.companion.label} ${status.companion.versionName}".trim()
                        MicroG.Kind.GOOGLE ->
                            "Google Play Store is installed. It only installs apps under their original package names."
                        MicroG.Kind.MISSING ->
                            "No Play Store or microG Companion found."
                        MicroG.Kind.UNKNOWN ->
                            "Present (${status.companion.label} ${status.companion.versionName}), build not recognised."
                    },
                    good = status.hasCompanion,
                    present = status.companion.present
                )
                StatusRow(
                    title = "Aurora Store",
                    detail = if (status.hasAurora) {
                        "Installed · ${status.aurora.label} ${status.aurora.versionName}".trim()
                    } else {
                        "Not installed. Aurora downloads apps from Google's servers with your Google account or anonymously."
                    },
                    good = status.hasAurora,
                    present = status.hasAurora
                )
            }

            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = onDownload, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.Download, null, Modifier.size(17.dp))
                    Text(" Get microG", maxLines = 1)
                }
                OutlinedButton(onClick = onAurora, modifier = Modifier.weight(1f)) {
                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, Modifier.size(17.dp))
                    Text(
                        if (status?.hasAurora == true) " Open Aurora" else " Aurora Store",
                        maxLines = 1
                    )
                }
            }
            if (status?.hasAurora != true) {
                TextButton(onClick = onAuroraFdroid) {
                    Text("Get Aurora Store from F-Droid")
                }
            }
            if (status?.hasMicroGCore == true) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(onClick = onAddAccount, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.AccountCircle, null, Modifier.size(17.dp))
                        Text(" Add Google account", maxLines = 1)
                    }
                    OutlinedButton(onClick = onSettings, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.Settings, null, Modifier.size(17.dp))
                        Text(" microG settings", maxLines = 1)
                    }
                }
                Text(
                    "Sign in once in microG, then clones that use Play services can pick that account. " +
                        "Each clone still keeps its own app data and login session.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }

            TextButton(onClick = { showInfo = !showInfo }) {
                Icon(Icons.Rounded.Info, null, Modifier.size(16.dp))
                Text(if (showInfo) " Hide how this works" else " How this works, honestly")
            }
            if (showInfo) {
                Text(
                    "microG is a free, open-source reimplementation of Google Play services. " +
                        "With microG core installed, apps inside clones can use Google sign-in, maps, " +
                        "push messaging and other Play services APIs through microG instead of Google's code.\n\n" +
                        "Limits, plainly: on a normal phone without system support for signature spoofing, " +
                        "microG cannot fully replace Play services that is already built into the system, " +
                        "and no ordinary app like LinkBin can grant that support. Some Google apps check " +
                        "signatures and will refuse to work in clones or with microG.\n\n" +
                        "The Play Store itself is Google's closed app, so LinkBin does not clone or fake it. " +
                        "Installs and updates route through the microG Companion or Aurora Store, " +
                        "which talk to Google's servers under your account. Downloads always come from " +
                        "the projects' official pages linked above.",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun StatusRow(title: String, detail: String, good: Boolean, present: Boolean) {
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.Top) {
        Box(
            Modifier.padding(top = 5.dp).size(10.dp).clip(CircleShape)
                .background(
                    when {
                        good -> Color(0xFF2B9348)
                        present -> Color(0xFFE8A13A)
                        else -> MaterialTheme.colorScheme.outline
                    }
                )
        )
        Column(Modifier.padding(start = 12.dp)) {
            Text(title, fontWeight = FontWeight.Medium, fontSize = 14.sp)
            Text(detail, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

// ---------- jobs and clones ----------

@Composable
private fun JobCard(job: CloneJob, onDismiss: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                when (job.stage) {
                    CloneStage.DONE -> Icon(
                        Icons.Rounded.CheckCircle, null,
                        tint = Color(0xFF2B9348), modifier = Modifier.size(20.dp)
                    )
                    CloneStage.FAILED -> Icon(
                        Icons.Rounded.ErrorOutline, null,
                        tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(20.dp)
                    )
                    else -> CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                }
                Text(
                    " ${job.name}",
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    when (job.stage) {
                        CloneStage.COPYING -> "Copying"
                        CloneStage.PATCHING -> "Patching"
                        CloneStage.SIGNING -> "Signing"
                        CloneStage.INSTALLING -> "Installing"
                        CloneStage.DONE -> "Done"
                        CloneStage.FAILED -> "Failed"
                    },
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
                if (job.finished) {
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.Close, "Dismiss", Modifier.size(17.dp))
                    }
                }
            }
            Text(
                job.clonePackage,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!job.finished) {
                LinearProgressIndicator(
                    progress = { job.fraction.coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                )
            }
            Text(
                job.message,
                fontSize = 12.sp,
                color = if (job.stage == CloneStage.FAILED) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp)
            )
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
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (record.iconKey.isNotBlank()) {
                    Box(
                        Modifier.size(52.dp).clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        AsyncImage(
                            model = IconCatalog.assetUri(record.iconKey),
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size(40.dp)
                        )
                    }
                } else {
                    AppIcon(if (installed) record.clonePackage else record.sourcePackage, null, 52.dp)
                }
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            record.name,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 16.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Spacer(Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (installed) Color(0xFF2B9348).copy(alpha = 0.16f)
                            else MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                if (installed) "Installed" else "Not installed",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (installed) Color(0xFF2B9348)
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Text(
                        "${record.sourceLabel} · ${record.clonePackage}",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "Made ${cloneDateFmt.format(Date(record.createdAt))} · APK ${sizeText(record.apkSize)}" +
                            if (record.versionName.isNotBlank()) " · v${record.versionName}" else "",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!record.labelApplied) {
                        Text(
                            "Launcher keeps the original app name (its label is a string resource).",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(top = 10.dp)
            ) {
                if (installed) {
                    FilledTonalButton(onClick = onOpen, modifier = Modifier.weight(1f)) {
                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, Modifier.size(16.dp))
                        Text(" Open", maxLines = 1)
                    }
                } else {
                    FilledTonalButton(onClick = onInstall, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.InstallMobile, null, Modifier.size(16.dp))
                        Text(" Install", maxLines = 1)
                    }
                }
                OutlinedButton(onClick = onRename, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.Edit, null, Modifier.size(16.dp))
                    Text(" Rename", maxLines = 1)
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Rounded.Delete, "Delete record")
                }
                if (installed) {
                    TextButton(onClick = onUninstall) { Text("Uninstall") }
                }
            }
        }
    }
}

// ---------- app list ----------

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
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth()
            .clickable(enabled = reason != null) { reason?.let(onWhy) }
    ) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            AppIcon(app.pkg, null, 48.dp)
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        app.label,
                        fontWeight = FontWeight.Medium,
                        fontSize = 16.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (cloneCount > 0) {
                        Spacer(Modifier.width(8.dp))
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary
                        ) {
                            Text(
                                "$cloneCount",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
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
                when {
                    reason != null -> Text(
                        reason,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.error,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                    hint != null -> Text(
                        hint,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            if (reason == null) {
                FilledTonalButton(onClick = onClone) {
                    Icon(Icons.Rounded.ContentCopy, null, Modifier.size(16.dp))
                    Text(" Clone")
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

@Composable
private fun CloneDialog(
    app: AppInfo,
    existingCount: Int,
    onDismiss: () -> Unit,
    onCreate: (String, String) -> Unit
) {
    var name by remember(app.pkg) {
        mutableStateOf(if (existingCount == 0) "${app.label} 2" else "${app.label} ${existingCount + 2}")
    }
    var iconKey by remember(app.pkg) { mutableStateOf("") }
    var pickingIcon by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Clone ${app.label}") },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Clone name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(top = 12.dp)
                ) {
                    if (iconKey.isNotBlank()) {
                        Box(
                            Modifier.size(44.dp).clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                            contentAlignment = Alignment.Center
                        ) {
                            AsyncImage(
                                model = IconCatalog.assetUri(iconKey),
                                contentDescription = null,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                    } else {
                        AppIcon(app.pkg, null, 44.dp)
                    }
                    TextButton(onClick = { pickingIcon = true }) { Text("Choose icon") }
                    if (iconKey.isNotBlank()) {
                        TextButton(onClick = { iconKey = "" }) { Text("Original") }
                    }
                }
                Text(
                    "The clone installs as ${app.pkg}.clone${existingCount + 1} (or the next free number) " +
                        "with its own data and login. It is signed with LinkBin's clone key, not the " +
                        "developer's, so apps that check their own signature may refuse to run.\n\n" +
                        "The chosen icon and name show in LinkBin. On the launcher the clone keeps the " +
                        "original icon, and the original name too when the app's label is a string resource.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 10.dp)
                )
            }
        },
        confirmButton = {
            TextButton(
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
private fun CloneNotesCard() {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp)) {
            Text("Good to know", fontWeight = FontWeight.SemiBold)
            Text(
                "• Clones are separate installs: separate data, accounts and notifications. " +
                    "Deleting the original does not delete a clone.\n" +
                    "• Split APKs, system apps and Google core apps are refused with the reason shown, " +
                    "never half-cloned.\n" +
                    "• A clone does not update from the Play Store under its clone package name. " +
                    "To update, clone the updated original again or reinstall from My Clones.\n" +
                    "• Banking, DRM and licence-checked apps may detect the different signature and refuse. " +
                    "LinkBin does not bypass those checks.\n" +
                    "• Second logins work where the app itself allows them (for example a second WhatsApp " +
                    "number in the clone). Verification still happens with the service, as normal.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp)
            )
        }
    }
}
