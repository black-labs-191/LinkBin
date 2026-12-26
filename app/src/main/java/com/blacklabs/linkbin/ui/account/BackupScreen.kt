package com.blacklabs.linkbin.ui.account

import com.blacklabs.linkbin.ui.common.ToolPill
import androidx.compose.foundation.layout.Spacer
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Save
import com.blacklabs.linkbin.ui.common.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import com.blacklabs.linkbin.ui.common.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.blacklabs.linkbin.Page
import com.blacklabs.linkbin.SnackEvent
import com.blacklabs.linkbin.VaultViewModel
import com.blacklabs.linkbin.backup.BackupManager
import com.blacklabs.linkbin.backup.DriveBackup
import com.blacklabs.linkbin.R
import com.blacklabs.linkbin.backup.FullBackup
import com.blacklabs.linkbin.backup.LocalBackup
import com.blacklabs.linkbin.backup.RestoreProgress
import com.blacklabs.linkbin.backup.RestoreStage
import com.blacklabs.linkbin.ui.common.sizeText
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@Composable
private fun BackupCard(title: String, content: @Composable () -> Unit) {
    Text(title.uppercase(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 6.dp, top = 14.dp, bottom = 6.dp))
    Surface(
        shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.10f)), modifier = Modifier.fillMaxWidth()
    ) { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { content() } }
}

private fun whenText(t: Long): String = if (t <= 0) "never" else DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(t))

private fun driveTime(iso: String): Long = try {
    val f = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
    f.parse(iso.take(19))?.time ?: 0L
} catch (_: Exception) { 0L }

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun ScheduleChips(value: String, onPick: (String) -> Unit) {
    androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        BackupManager.Schedules.forEach { (k, l) -> ToolPill(selected = value == k, onClick = { onPick(k) }, label = { Text(l) }) }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun KeepChips(value: String, onPick: (String) -> Unit) {
    androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("1", "2", "3", "5", "7", "10").forEach { k -> ToolPill(selected = value == k, onClick = { onPick(k) }, label = { Text(k) }) }
    }
}

/** Animated restore progress: stage, real percent and bytes when a total is known. */
@Composable
internal fun RestoreProgressCard(progress: RestoreProgress?, status: String) {
    val stage = progress?.stage
    val title = when (stage) {
        RestoreStage.DOWNLOADING -> "Downloading your backup"
        RestoreStage.VERIFYING -> "Checking your backup"
        RestoreStage.RESTORING -> "Restoring LinkBin"
        RestoreStage.FINISHING -> "Finishing up"
        null -> "Restoring LinkBin"
    }
    val step = when (stage) {
        RestoreStage.DOWNLOADING -> 1
        RestoreStage.RESTORING -> 2
        RestoreStage.VERIFYING -> 3
        RestoreStage.FINISHING -> 4
        null -> 0
    }
    val percent = progress?.percent ?: -1
    val animated by animateFloatAsState(
        targetValue = if (percent >= 0) percent / 100f else 0f,
        animationSpec = tween(350), label = "restoreProgress"
    )
    val pulse = androidx.compose.animation.core.rememberInfiniteTransition(label = "restorePulse")
    val markAlpha by pulse.animateFloat(
        initialValue = 0.55f, targetValue = 1f,
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(
            tween(900), androidx.compose.animation.core.RepeatMode.Reverse
        ), label = "restoreMarkAlpha"
    )
    Surface(
        shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.10f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(
                    painterResource(R.drawable.ic_linkbin_mark), null,
                    Modifier.size(34.dp),
                    alpha = if (percent < 0) markAlpha else 1f
                )
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(title, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    Text(
                        progress?.message?.ifBlank { null } ?: status.ifBlank { "Working…" },
                        fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2
                    )
                }
                if (percent >= 0) {
                    Text("$percent%", fontWeight = FontWeight.ExtraBold, fontSize = 22.sp,
                        color = MaterialTheme.colorScheme.primary)
                }
            }
            if (percent >= 0) {
                LinearProgressIndicator(
                    progress = { animated },
                    modifier = Modifier.fillMaxWidth().height(9.dp).clip(RoundedCornerShape(5.dp))
                )
            } else {
                LinearProgressIndicator(
                    Modifier.fillMaxWidth().height(9.dp).clip(RoundedCornerShape(5.dp))
                )
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                val done = progress?.bytesDone ?: 0L
                val total = progress?.bytesTotal ?: 0L
                Text(
                    when {
                        total > 0 -> "${sizeText(done)} of ${sizeText(total)}"
                        done > 0 -> sizeText(done)
                        percent >= 100 -> "Done"
                        else -> "Please keep LinkBin open"
                    },
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                if (step > 0) {
                    Text("Step $step of 4", fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

/** Backup and restore of EVERYTHING: links, folders, files, apps, themes and all settings. */
@Composable
fun BackupScreen(vm: VaultViewModel, welcome: Boolean = false) {
    val shellBack = com.blacklabs.linkbin.ui.nav.LocalShellBack.current
    val ctx = LocalContext.current
    val prefs = vm.prefs
    var askLocal by remember { mutableStateOf<LocalBackup?>(null) }
    var askDrive by remember { mutableStateOf<DriveBackup?>(null) }
    var askUri by remember { mutableStateOf<Uri?>(null) }
    var eraseAsk by remember { mutableStateOf(false) }
    var pendingToken by remember { mutableStateOf<((String) -> Unit)?>(null) }

    LaunchedEffect(Unit) { vm.refreshBackups() }

    val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) vm.saveBackupTo(uri)
    }
    val openLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) askUri = uri }
    val authLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { r ->
        try {
            val res = Identity.getAuthorizationClient(ctx).getAuthorizationResultFromIntent(r.data)
            val t = res.accessToken
            if (t != null) pendingToken?.invoke(t) else vm.snack = SnackEvent("Google Drive access was not granted")
        } catch (e: Exception) { vm.snack = SnackEvent("Google Drive access was cancelled") }
        pendingToken = null
    }
    fun withDriveToken(ask: Boolean, action: (String) -> Unit) {
        if (vm.auth.account == null) {
            if (ask) vm.snack = SnackEvent("Sign in with Google from Account to use Drive")
            return
        }
        val req = AuthorizationRequest.builder().setRequestedScopes(listOf(Scope(BackupManager.DRIVE_SCOPE))).build()
        Identity.getAuthorizationClient(ctx).authorize(req)
            .addOnSuccessListener { res ->
                val pi = res.pendingIntent
                if (res.hasResolution() && pi != null) {
                    if (ask) {
                        pendingToken = action
                        authLauncher.launch(IntentSenderRequest.Builder(pi.intentSender).build())
                    }
                } else res.accessToken?.let(action) ?: run { if (ask) vm.snack = SnackEvent("Could not get Google Drive access") }
            }
            .addOnFailureListener { if (ask) vm.snack = SnackEvent("Google Drive is not available: ${it.message ?: "check setup"}") }
    }
    LaunchedEffect(vm.auth.account) { if (vm.auth.account != null && !vm.driveLoaded) withDriveToken(false) { vm.driveRefresh(it) } }

    if (welcome) PageScaffold("Restore a backup?", onBack = { shellBack?.invoke() }) {
        val latest = recentBackups(vm.localBackups, vm.driveBackups)
        com.blacklabs.linkbin.ui.common.FeatureBanner(Icons.Rounded.Restore, "Welcome to LinkBin",
            "Choose from your five most recent backups. You can also restore later from Settings.")
        Spacer(Modifier.height(12.dp))
        if (vm.backupBusy) RestoreProgressCard(vm.restoreProgress, vm.backupStatus)
        else {
            if (latest.isEmpty()) Text(if (vm.driveLoaded) "No backups found." else "No backups on this phone. Check Google Drive or choose a backup file.")
            latest.forEach { item ->
                Surface(onClick = { askLocal = item.local; askDrive = item.drive },
                    shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(if (item.drive != null) Icons.Rounded.Cloud else Icons.Rounded.Restore, null, tint = MaterialTheme.colorScheme.primary)
                        Column(Modifier.weight(1f)) {
                            Text("Restore · " + whenText(item.time), fontWeight = FontWeight.Bold)
                            Text(listOf(if (item.local != null) "Phone" else "Drive",
                                if (item.local?.full ?: item.drive!!.full) "Full backup" else "Links",
                                sizeText(item.local?.size ?: item.drive!!.size)).joinToString(" · "), fontSize = 13.sp)
                        }
                    }
                }
            }
            OutlinedButton({ withDriveToken(true) { vm.driveRefresh(it) } }, Modifier.fillMaxWidth()) {
                Text(if (vm.driveLoaded) "Refresh Google Drive" else "Check Google Drive")
            }
            TextButton({ openLauncher.launch(arrayOf("application/zip", "application/json", "application/octet-stream")) }, Modifier.fillMaxWidth()) { Text("Choose a backup file") }
            Button({ vm.page = null }, Modifier.fillMaxWidth()) { Text("Skip for now") }
        }
    } else PageScaffold("Backup and restore", onBack = { shellBack?.invoke() }) {
        var order by remember { mutableStateOf("Newest") }
        val latest = vm.localBackups.maxOfOrNull { it.time }
        com.blacklabs.linkbin.ui.common.FeatureBanner(Icons.Rounded.Backup, "${vm.localBackups.size} local backups",
            (latest?.let { "Latest · " + whenText(it) } ?: "No backup on this phone") + " · " + sizeText(vm.localBackups.sumOf { it.size }))
        Spacer(Modifier.height(10.dp))
        // what is inside
        Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Backup, null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                    Text("  What a full backup includes", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                }
                Text(
                    "Links, folders, tags, notes and offline pages · all files (PDF, Excel, Word, photos, videos, music) · APK backups of your apps · " +
                        "themes, bottom bar, app icon, tab looks and wallpaper · every setting, your lock and the tab you were on. " +
                        "A restore brings LinkBin back exactly as it was, then restarts it.",
                    fontSize = 13.sp, color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Text("Current size: about ${sizeText(FullBackup.estimateBytes(ctx))}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onPrimaryContainer)
            }
        }

        if (vm.backupBusy) {
            Box(Modifier.fillMaxWidth().padding(top = 12.dp)) {
                if (vm.restoreProgress != null) {
                    RestoreProgressCard(vm.restoreProgress, vm.backupStatus)
                } else {
                    Column(Modifier.fillMaxWidth()) {
                        Text(vm.backupStatus.ifBlank { "Working…" }, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 6.dp))
                        Text("Keep LinkBin open until this finishes.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        // ---------------- phone
        BackupCard("On this phone") {
            Text("Automatic backup", fontWeight = FontWeight.Medium)
            ScheduleChips(prefs.custom("backup.localEvery", if (prefs.autoBackup) "24" else "0")) { prefs.saveCustom("backup.localEvery", it); prefs.saveAutoBackup(it != "0"); vm.autoBackupIfDue() }
            Text("Keep the newest", fontWeight = FontWeight.Medium)
            KeepChips(prefs.custom("backup.keepLocal", "5")) { prefs.saveCustom("backup.keepLocal", it) }
            Text("Last backup: ${whenText(prefs.lastAutoBackup)}", fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
            Button(onClick = { vm.backupNow() }, enabled = !vm.backupBusy, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().height(50.dp)) {
                Icon(Icons.Rounded.Backup, null); Text("  Back up everything now")
            }
            if (vm.localBackups.isEmpty()) Text("No backups on this phone yet.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            else Text("Tap a backup to restore it:", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (vm.localBackups.isNotEmpty()) {
                com.blacklabs.linkbin.ui.common.ToolControls("History", listOf("Newest", "Largest", "Full only"), order) { order = it }
                val history = when (order) {
                    "Largest" -> vm.localBackups.sortedByDescending { it.size }
                    "Full only" -> vm.localBackups.filter { it.full }.sortedByDescending { it.time }
                    else -> vm.localBackups.sortedByDescending { it.time }
                }
                if (history.isEmpty()) Text("No full backups yet.")
                history.forEach { b -> LocalRow(vm, b) { askLocal = b } }
            }
            Text(
                "Phone backups live in LinkBin's own folder and are removed if LinkBin is uninstalled. Keep a copy in Google Drive or save a backup file too.",
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // ---------------- file
        BackupCard("Backup file") {
            Text("Save one file with everything, to Downloads, an SD card or any app, and open it on any phone to get LinkBin back.", fontSize = 13.sp)
            OutlinedButton(onClick = { saveLauncher.launch(BackupManager.newName()) }, enabled = !vm.backupBusy, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().height(50.dp)) {
                Icon(Icons.Rounded.Save, null); Text("  Save a backup file…")
            }
            OutlinedButton(onClick = { openLauncher.launch(arrayOf("application/zip", "application/json", "application/octet-stream", "*/*")) }, enabled = !vm.backupBusy, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().height(50.dp)) {
                Icon(Icons.Rounded.FolderOpen, null); Text("  Restore from a backup file…")
            }
        }

        // ---------------- Google Drive
        BackupCard("Google Drive") {
            val acct = vm.auth.account
            Text(
                if (acct == null) "Log in with Google to keep backups online, in a hidden LinkBin folder in your own Drive. They follow you to a new phone."
                else "Signed in as ${acct.email.ifBlank { acct.name }}. Backups are kept in a hidden LinkBin folder in your own Drive.",
                fontSize = 13.sp
            )
            if (acct == null) {
                Button(onClick = { vm.page = Page.AUTH }, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().height(50.dp)) { Text("Log in with Google") }
            } else {
                Text("Automatic backup to Drive", fontWeight = FontWeight.Medium)
                ScheduleChips(prefs.custom("backup.driveEvery", "0")) { v ->
                    prefs.saveCustom("backup.driveEvery", v)
                    if (v != "0") withDriveToken(true) { vm.autoBackupIfDue() }
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Only on Wi-Fi", fontWeight = FontWeight.Medium)
                        Text("Big backups can use a lot of mobile data", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(prefs.custom("backup.driveWifiOnly", "1") == "1", { prefs.saveCustom("backup.driveWifiOnly", if (it) "1" else "0") })
                }
                Text("Keep the newest in Drive", fontWeight = FontWeight.Medium)
                KeepChips(prefs.custom("backup.keepDrive", "5")) { prefs.saveCustom("backup.keepDrive", it) }
                Text("Last Drive backup: ${whenText(prefs.lastDriveBackup)}", fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                val note = prefs.custom("backup.driveNote", "")
                if (note.isNotBlank()) Text(note, fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
                Button(onClick = { withDriveToken(true) { vm.driveBackup(it) } }, enabled = !vm.backupBusy, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().height(50.dp)) {
                    Icon(Icons.Rounded.CloudUpload, null); Text("  Back up everything to Drive")
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(if (vm.driveLoaded) "Backups in Drive (${vm.driveBackups.size}) — tap one to restore:" else "Backups in Drive", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                    IconButton(onClick = { withDriveToken(true) { vm.driveRefresh(it) } }) { Icon(Icons.Rounded.Refresh, "Refresh Drive list") }
                }
                if (vm.driveLoaded && vm.driveBackups.isEmpty()) Text("No backups in Drive yet.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                vm.driveBackups.forEach { b -> DriveRow(b, onDelete = { withDriveToken(true) { t -> vm.driveDelete(t, b) } }) { askDrive = b } }
            }
        }

        // ---------------- start over
        BackupCard("Start over") {
            Text("Delete every link, folder and file in LinkBin. Your settings and look stay. Make a backup first.", fontSize = 13.sp)
            OutlinedButton(onClick = { eraseAsk = true }, enabled = !vm.backupBusy, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().height(50.dp)) {
                Icon(Icons.Rounded.DeleteForever, null, tint = MaterialTheme.colorScheme.error); Text("  Erase everything", color = MaterialTheme.colorScheme.error)
            }
        }
    }

    // ---------------- dialogs
    val fullText = "LinkBin will replace your current library and settings with this backup, then reopen. You’ll stay signed in. This does not create a new backup."
    askLocal?.let { b ->
        val summary by androidx.compose.runtime.produceState(if (b.full) "Checking backup…" else "", b) {
            if (b.full) value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching {
                    java.util.zip.ZipFile(b.file).use { zip ->
                        val entry = requireNotNull(zip.getEntry("linkbin-backup.json"))
                        require(entry.size in 1L..65536L)
                        val header = org.json.JSONObject(zip.getInputStream(entry).bufferedReader().use { it.readText() })
                        val links = header.optInt("links")
                        val files = header.optInt("files")
                        val bins = header.optInt("folders")
                        if (links == 0 && files == 0 && bins == 0) "This backup has no links, files or bins. Restoring it will empty your library."
                        else "$links links · $files files · $bins bins"
                    }
                }.getOrDefault("Unable to preview this backup.")
            }
        }
        if (summary != "Checking backup…") RestoreDialog(b.full, listOf(whenText(b.time), summary, fullText).filter { it.isNotBlank() }.joinToString("\n\n"), onCancel = { askLocal = null }) { replace -> askLocal = null; vm.restoreLocal(b, replace) }
    }
    askDrive?.let { b ->
        RestoreDialog(b.full, "Google Drive · ${whenText(driveTime(b.modified))}\n\n$fullText", onCancel = { askDrive = null }) { replace -> askDrive = null; withDriveToken(true) { t -> vm.driveRestore(t, b, replace) } }
    }
    askUri?.let { u ->
        val full by androidx.compose.runtime.produceState<Boolean?>(null, u) {
            value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching {
                    requireNotNull(ctx.contentResolver.openInputStream(u)).buffered().use {
                        it.read() == 80 && it.read() == 75
                    }
                }.getOrNull()
            }
            if (value == null) { askUri = null; vm.snack = SnackEvent("Cannot read this backup file") }
        }
        full?.let { isFull ->
            RestoreDialog(isFull, fullText, onCancel = { askUri = null }) { replace ->
                askUri = null
                vm.restoreFromFile(u, replace)
            }
        }
    }
    if (eraseAsk) {
        var typed by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { eraseAsk = false },
            title = { Text("Erase everything?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("All links, folders and files will be deleted from LinkBin. This cannot be undone without a backup. Type ERASE to confirm.")
                    OutlinedTextField(typed, { typed = it }, singleLine = true, label = { Text("Type ERASE") })
                }
            },
            confirmButton = { TextButton(onClick = { eraseAsk = false; vm.eraseEverything() }, enabled = typed.trim().equals("ERASE", true)) { Text("Erase", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { eraseAsk = false }) { Text("Cancel") } }
        )
    }
}

/** Only links-only backups can be merged. */
@Composable
private fun RestoreDialog(full: Boolean, fullText: String, onCancel: () -> Unit, onRestore: (replace: Boolean) -> Unit) {
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text("Restore this backup?") },
        text = {
            Text(
                when (full) {
                    true -> fullText
                    false -> "This is an older backup with links and folders only. Merge adds what is missing; Replace clears links and folders first."
                }
            )
        },
        confirmButton = { TextButton(onClick = { onRestore(true) }) { Text(if (!full) "Replace" else "Restore") } },
        dismissButton = {
            Row {
                if (!full) TextButton(onClick = { onRestore(false) }) { Text("Merge") }
                TextButton(onClick = onCancel) { Text("Cancel") }
            }
        }
    )
}

@Composable
private fun LocalRow(vm: VaultViewModel, b: LocalBackup, onClick: () -> Unit) {
    val ctx = LocalContext.current
    var menu by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surface).clickable(onClick = onClick)
            .padding(start = 12.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Rounded.Restore, null, tint = MaterialTheme.colorScheme.primary)
        Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
            Text(whenText(b.time), fontWeight = FontWeight.Medium, fontSize = 14.sp)
            Text((if (b.full) "Everything" else "Links only (older)") + " · " + sizeText(b.size), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Box {
            IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, "Backup options") }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text("Restore") }, onClick = { menu = false; onClick() })
                DropdownMenuItem(text = { Text("Share / send") }, onClick = { menu = false; vm.shareLocalBackup(ctx, b) })
                DropdownMenuItem(text = { Text("Delete") }, onClick = { menu = false; vm.deleteLocalBackup(b) })
            }
        }
    }
}

@Composable
private fun DriveRow(b: DriveBackup, onDelete: () -> Unit, onClick: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surface).clickable(onClick = onClick)
            .padding(start = 12.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Rounded.CloudDownload, null, tint = MaterialTheme.colorScheme.primary)
        Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
            Text(whenText(driveTime(b.modified)), fontWeight = FontWeight.Medium, fontSize = 14.sp)
            Text((if (b.full) "Everything" else "Links only (older)") + " · " + sizeText(b.size), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Box {
            IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, "Backup options", Modifier.size(22.dp)) }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text("Restore") }, onClick = { menu = false; onClick() })
                DropdownMenuItem(text = { Text("Delete from Drive") }, onClick = { menu = false; onDelete() })
            }
        }
    }
}

internal data class RecentBackup(val time: Long, val local: LocalBackup? = null, val drive: DriveBackup? = null)

internal fun recentBackups(local: List<LocalBackup>, drive: List<DriveBackup>): List<RecentBackup> =
    (local.map { RecentBackup(it.time, local = it) } +
        drive.map { RecentBackup(driveTime(it.modified), drive = it) }).sortedByDescending { it.time }.take(5)
