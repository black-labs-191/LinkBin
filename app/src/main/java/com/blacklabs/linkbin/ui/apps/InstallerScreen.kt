package com.blacklabs.linkbin.ui.apps

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CallSplit
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.blacklabs.linkbin.apps.AppActions
import com.blacklabs.linkbin.apps.InstallProblem
import com.blacklabs.linkbin.apps.InstallQueue
import com.blacklabs.linkbin.apps.InstallStage
import com.blacklabs.linkbin.apps.Installer
import com.blacklabs.linkbin.apps.InstallerInfo
import com.blacklabs.linkbin.apps.QItem
import com.blacklabs.linkbin.apps.QState
import com.blacklabs.linkbin.apps.SplitKind
import com.blacklabs.linkbin.apps.VersionRelation
import com.blacklabs.linkbin.apps.label
import com.blacklabs.linkbin.apps.sdkName
import com.blacklabs.linkbin.apps.splitKindLabel
import com.blacklabs.linkbin.ui.common.AlertDialog
import com.blacklabs.linkbin.ui.common.FeatureBanner
import com.blacklabs.linkbin.ui.common.Icon
import com.blacklabs.linkbin.ui.common.sizeText
import com.blacklabs.linkbin.ui.theme.LocalLook
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The installer sheet: queue on top when several files are waiting, then the full detail for
 * the focused app — identity, version relation, splits with manual selection, permissions,
 * signature, problems with fixes, progress, and the install/clone/extract/share options.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InstallerSheet() {
    if (!InstallQueue.visible) return
    val ctx = LocalContext.current
    val co = rememberCoroutineScope()
    val look = LocalLook.current
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var allowed by remember { mutableStateOf(InstallQueue.canInstall(ctx)) }
    androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
        allowed = InstallQueue.canInstall(ctx)
    }
    val queue = InstallQueue.items
    val busy = InstallQueue.running
    var focusedId by remember { mutableStateOf<Int?>(null) }
    val focused = queue.firstOrNull { it.id == focusedId } ?: queue.firstOrNull()
    val loose = queue.filter { it.parts.isEmpty() && it.name.endsWith(".apk", true) && it.state != QState.DONE }
    val complete = queue.count { it.state == QState.DONE && !it.finishing }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) {
            InstallQueue.addUris(ctx, uris)
            focusedId = InstallQueue.items.lastOrNull()?.id
        }
    }

    ModalBottomSheet(onDismissRequest = { if (!busy) InstallQueue.visible = false }, sheetState = sheet) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FeatureBanner(
                Icons.Rounded.InstallMobile, "Install apps",
                if (queue.size <= 1) "Review the app, then confirm in Android"
                else "$complete of ${queue.size} installed · Confirm each app in Android"
            )
            if (!allowed) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = look.accent.copy(alpha = 0.12f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(14.dp)) {
                        Text("Allow LinkBin to install apps", fontWeight = FontWeight.SemiBold)
                        Text(
                            "One-time permission. Turn on \"Allow from this source\", then come back.",
                            fontSize = 13.sp
                        )
                        Row {
                            TextButton(onClick = { InstallQueue.askPermission(ctx) }) { Text("Open setting") }
                            TextButton(onClick = { allowed = InstallQueue.canInstall(ctx) }) { Text("I allowed it") }
                        }
                    }
                }
            }
            if (loose.size > 1 && !busy) {
                Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                    Column(Modifier.fillMaxWidth().padding(14.dp)) {
                        Text("Parts of one app?", fontWeight = FontWeight.Bold)
                        Text("Combine only a base APK and splits from the same app version.", fontSize = 13.sp)
                        TextButton(onClick = { InstallQueue.combine(loose) }) { Text("Combine ${loose.size} APKs") }
                    }
                }
            }
            if (queue.size > 1) {
                queue.toList().forEach { item ->
                    QueueRow(
                        item = item,
                        focused = item === focused,
                        enabled = !busy,
                        onFocus = { focusedId = item.id },
                        onRemove = { InstallQueue.discard(item) },
                        onSeparate = { InstallQueue.separate(item) }
                    )
                }
            }
            if (focused != null) {
                InstallerDetail(
                    item = focused,
                    allowed = allowed,
                    busy = busy,
                    onInstall = { co.launch { InstallQueue.installOne(ctx, focused) } },
                    onInstallAnother = {
                        picker.launch(arrayOf("application/vnd.android.package-archive", "application/octet-stream", "application/zip", "*/*"))
                    },
                    onDone = { InstallQueue.clearAll() }
                )
            }
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (queue.size > 1) {
                    Button(
                        onClick = { co.launch { InstallQueue.installAll(ctx) } },
                        enabled = allowed && !busy && queue.any { it.state == QState.WAITING || it.state == QState.FAILED },
                        modifier = Modifier.weight(1f)
                    ) { Text(if (busy) "Installing…" else "Install all (${queue.size})") }
                }
                if (complete > 0 && !busy) {
                    TextButton(onClick = { InstallQueue.clearFinished() }) { Text("Clear done") }
                }
                OutlinedButton(
                    onClick = { InstallQueue.clearAll() },
                    enabled = !busy,
                    modifier = if (queue.size > 1) Modifier else Modifier.weight(1f)
                ) { Text("Close") }
            }
        }
    }
}

@Composable
private fun QueueRow(
    item: QItem,
    focused: Boolean,
    enabled: Boolean,
    onFocus: () -> Unit,
    onRemove: () -> Unit,
    onSeparate: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (focused) MaterialTheme.colorScheme.primaryContainer
        else MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).clickable { onFocus() }
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            StateIcon(item)
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(
                    item.info?.label ?: item.name,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium
                )
                Text(
                    item.message.ifEmpty { item.stage.label() },
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2
                )
            }
            if (enabled && item.parts.isNotEmpty()) TextButton(onClick = onSeparate) { Text("Separate") }
            if (enabled) IconButton(onClick = onRemove) { Icon(Icons.Rounded.Close, "Remove from queue") }
        }
    }
}

@Composable
private fun StateIcon(item: QItem) {
    val (icon, tint) = when {
        item.state == QState.DONE && !item.finishing -> Icons.Rounded.CheckCircle to Color(0xFF2E9E5B)
        item.state == QState.FAILED -> Icons.Rounded.Error to Color(0xFFE5484D)
        item.state == QState.WAITING -> Icons.Rounded.InstallMobile to MaterialTheme.colorScheme.primary
        else -> Icons.Rounded.HourglassTop to Color(0xFFF2A60D)
    }
    Box(
        Modifier.size(40.dp).clip(CircleShape).background(tint.copy(alpha = 0.14f))
            .border(1.dp, tint.copy(alpha = 0.3f), CircleShape),
        contentAlignment = Alignment.Center
    ) { Icon(icon, null, tint = tint, modifier = Modifier.size(22.dp)) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InstallerDetail(
    item: QItem,
    allowed: Boolean,
    busy: Boolean,
    onInstall: () -> Unit,
    onInstallAnother: () -> Unit,
    onDone: () -> Unit
) {
    val ctx = LocalContext.current
    val co = rememberCoroutineScope()
    var notice by remember(item.id) { mutableStateOf("") }
    var showPermissions by remember(item.id) { mutableStateOf(false) }
    var showManifest by remember(item.id) { mutableStateOf(false) }
    var extractProgress by remember(item.id) { mutableStateOf<Float?>(null) }
    var cloneAttempted by remember(item.id) { mutableStateOf(false) }

    LaunchedEffect(item.id) { InstallQueue.ensureParsed(ctx, item) }
    val info = item.info

    fun runClone() {
        val current = item.info ?: return
        when (val handoff = Installer.installAsClone(ctx, item, current) { _, message -> notice = message }) {
            is Installer.CloneHandoff.Started -> notice = handoff.message
            is Installer.CloneHandoff.Blocked -> notice = handoff.message
            is Installer.CloneHandoff.InstallFirst -> {
                notice = handoff.message
                if (allowed && !busy) onInstall()
            }
        }
    }

    // "Install as clone" chosen from a file menu: start as soon as the package is parsed.
    LaunchedEffect(item.id, info != null, allowed) {
        if (item.cloneRequested && info != null && allowed && !cloneAttempted &&
            (item.state == QState.WAITING || item.state == QState.FAILED)
        ) {
            cloneAttempted = true
            runClone()
        }
    }

    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (info == null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(28.dp))
                    Column(Modifier.padding(start = 14.dp)) {
                        Text(item.name, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(
                            item.problem?.detail ?: "Reading package…",
                            fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                item.problem?.let { ProblemCard(it) }
                return@Column
            }

            // ---- identity
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppIcon(info.packageName ?: item.name, info.iconApkPath, 64.dp)
                Column(Modifier.weight(1f).padding(start = 14.dp)) {
                    Text(
                        info.label ?: item.name, fontSize = 19.sp, fontWeight = FontWeight.SemiBold,
                        maxLines = 2, overflow = TextOverflow.Ellipsis
                    )
                    info.packageName?.let {
                        Text(it, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Row(
                        Modifier.padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RelationBadge(info)
                        if (info.isBundle) Badge(
                            "${info.parts.size} APKs", MaterialTheme.colorScheme.secondaryContainer,
                            MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        if (info.obbs.isNotEmpty()) Badge(
                            "OBB × ${info.obbs.size}", MaterialTheme.colorScheme.tertiaryContainer,
                            MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }
                }
            }

            val selected = item.effectiveSelection()
            val selectionProblems = remember(info, selected) { Installer.validateSelection(info, selected) }
            val problems = remember(info, selectionProblems) {
                val merged = ArrayList<InstallProblem>()
                for (p in info.problems) {
                    if (p.title == "No matching processor split" &&
                        selectionProblems.none { it.title == "Missing processor split" }
                    ) continue
                    if (merged.none { it.title == p.title }) merged.add(p)
                }
                for (p in selectionProblems) if (merged.none { it.title == p.title }) merged.add(p)
                merged
            }
            val blocking = problems.filter { it.blocking }

            // ---- facts
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                FactRow(
                    "Version",
                    (info.versionName?.takeIf { it.isNotBlank() } ?: "?") + " (${info.versionCode})" +
                        (info.installedVersionCode?.let {
                            " · installed ${info.installedVersionName ?: ""} ($it)"
                        } ?: " · not installed")
                )
                FactRow(
                    "Size",
                    if (info.parts.size > 1) {
                        "${sizeText(info.selectedSize(selected))} selected of ${sizeText(info.totalSize)} bundle"
                    } else sizeText(info.totalSize)
                )
                if (info.minSdk > 0) FactRow("Needs", sdkName(info.minSdk) + " or newer")
                if (info.targetSdk > 0) FactRow("Targets", sdkName(info.targetSdk))
                info.signerName?.let { FactRow("Signed by", it) }
                info.certSha256?.let {
                    FactRow("Certificate", it.take(23) + "…")
                }
            }

            // ---- problems and warnings
            problems.forEach { ProblemCard(it) }
            if (item.state == QState.FAILED) item.problem?.let { if (problems.none { p -> p.title == it.title }) ProblemCard(it) }
            info.warnings.forEach { warning ->
                Surface(shape = RoundedCornerShape(14.dp), color = Color(0xFFF2A60D).copy(alpha = 0.13f)) {
                    Row(Modifier.fillMaxWidth().padding(12.dp)) {
                        Icon(Icons.Rounded.Warning, null, tint = Color(0xFFB97A06), modifier = Modifier.size(20.dp))
                        Text(warning, Modifier.padding(start = 10.dp), fontSize = 13.sp)
                    }
                }
            }
            if (notice.isNotBlank()) {
                Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                    Text(notice, Modifier.fillMaxWidth().padding(12.dp), fontSize = 13.sp)
                }
            }
            if (item.obbMessage.isNotBlank()) {
                Text(item.obbMessage, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            // ---- splits
            if (info.parts.size > 1) {
                HorizontalDivider()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.AutoMirrored.Rounded.CallSplit, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
                    Text(
                        "  Splits · ${selected.size} of ${info.parts.size} selected",
                        fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f)
                    )
                    if (item.selectedParts != null && !busy) {
                        TextButton(onClick = {
                            item.selectedParts = info.parts.filter { it.autoSelected }.map { it.id }.toSet()
                        }) { Text("Auto") }
                    }
                }
                info.parts.forEach { part ->
                    val checked = part.id in selected
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                            .background(if (checked) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f) else Color.Transparent)
                            .clickable(enabled = !busy && !part.isBase) {
                                item.selectedParts = if (checked) selected - part.id else selected + part.id
                            }
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = if (part.isBase) null else { on ->
                                item.selectedParts = if (on) selected + part.id else selected - part.id
                            },
                            enabled = !busy && !part.isBase
                        )
                        Column(Modifier.weight(1f)) {
                            Text(part.displayName, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                splitKindLabel(part.kind, part.qualifier) +
                                    (if (part.autoSelected) " · auto-selected for this phone" else "") +
                                    (part.parseError?.let { " · $it" } ?: ""),
                                fontSize = 11.sp,
                                color = if (part.parseError != null) MaterialTheme.colorScheme.error
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2
                            )
                        }
                        Text(sizeText(part.size), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (info.obbs.isNotEmpty()) {
                    Text(
                        "Expansion files: " + info.obbs.joinToString(", ") { "${it.displayName} (${sizeText(it.size)})" } +
                            " — copied to Android/obb/${info.packageName ?: "<package>"} after installing.",
                        fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // ---- permissions
            if (info.permissions.isNotEmpty()) {
                HorizontalDivider()
                val dangerous = info.permissions.count { it.dangerous }
                Row(
                    Modifier.fillMaxWidth().clickable { showPermissions = !showPermissions }.padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Shield, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
                    Text(
                        "  Permissions · ${info.permissions.size}" +
                            if (dangerous > 0) " · $dangerous sensitive" else "",
                        fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f)
                    )
                    Icon(if (showPermissions) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null)
                }
                if (showPermissions) {
                    info.permissions.forEach { perm ->
                        Row(Modifier.fillMaxWidth().padding(start = 4.dp, top = 2.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (perm.dangerous) {
                                Icon(Icons.Rounded.Warning, "Sensitive permission", tint = Color(0xFFB97A06), modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                            }
                            Column(Modifier.weight(1f)) {
                                Text(
                                    perm.label, fontSize = 13.sp,
                                    fontWeight = if (perm.dangerous) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (perm.dangerous) Color(0xFFB97A06) else MaterialTheme.colorScheme.onSurface
                                )
                                Text(perm.name, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Text(perm.protection, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            // ---- progress / state
            val inFlight = item.state == QState.WRITING || item.state == QState.CONFIRM || item.finishing
            if (inFlight && item.state != QState.DONE || item.finishing) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(item.stage.label(), fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        if (item.progress >= 0f) Text("${(item.progress * 100).toInt()}%", fontSize = 13.sp)
                    }
                    if (item.progress >= 0f) {
                        LinearProgressIndicator(progress = { item.progress }, modifier = Modifier.fillMaxWidth())
                    } else {
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                    }
                    if (item.message.isNotBlank()) {
                        Text(item.message, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (item.state == QState.CONFIRM) item.confirmation?.let { confirm ->
                        TextButton(onClick = {
                            try { ctx.startActivity(confirm) } catch (_: Exception) {
                                item.message = "Could not open the Android installer"
                                item.state = QState.FAILED
                                item.stage = InstallStage.FAILED
                                item.result?.complete(false)
                            }
                        }) { Text("Open Android installer") }
                    }
                }
            }
            extractProgress?.let { fraction ->
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Extracting bundle…", fontWeight = FontWeight.SemiBold)
                    LinearProgressIndicator(progress = { fraction }, modifier = Modifier.fillMaxWidth())
                }
            }

            // ---- options
            if (item.file != null && (item.state == QState.WAITING || item.state == QState.FAILED)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Delete file after install", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        Text(item.file?.name ?: "", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Switch(checked = item.deleteAfterInstall, onCheckedChange = { item.deleteAfterInstall = it }, enabled = !busy)
                }
            }
            if (item.cloneRequested && item.state != QState.DONE) {
                Text(
                    "A clone will be built automatically after this installs.",
                    fontSize = 13.sp, color = MaterialTheme.colorScheme.primary
                )
            }

            when {
                item.state == QState.DONE && !item.finishing -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.CheckCircle, null, tint = Color(0xFF2E9E5B), modifier = Modifier.size(26.dp))
                        Text(
                            "  " + item.message.ifBlank { "Installed" },
                            fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f)
                        )
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        val openPkg = info.packageName
                        if (openPkg != null) {
                            Button(onClick = {
                                if (!AppActions.launch(ctx, openPkg)) {
                                    notice = "This app has no screen to open."
                                }
                            }) {
                                Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, Modifier.size(18.dp))
                                Text("  Open")
                            }
                        }
                        OutlinedButton(onClick = onInstallAnother) {
                            Icon(Icons.Rounded.Add, null, Modifier.size(18.dp)); Text("  Install another")
                        }
                        OutlinedButton(onClick = onDone) { Text("Done") }
                    }
                }
                else -> {
                    Button(
                        onClick = onInstall,
                        enabled = allowed && !busy && blocking.isEmpty() &&
                            (item.state == QState.WAITING || item.state == QState.FAILED),
                        modifier = Modifier.fillMaxWidth().height(50.dp)
                    ) {
                        Icon(
                            if (item.state == QState.FAILED) Icons.Rounded.Refresh else Icons.Rounded.InstallMobile,
                            null, Modifier.size(20.dp)
                        )
                        Text(
                            when {
                                busy -> "  Installing…"
                                item.state == QState.FAILED -> "  Retry install"
                                info.relation == VersionRelation.UPGRADE -> "  Update"
                                info.relation == VersionRelation.SAME -> "  Reinstall"
                                else -> "  Install"
                            },
                            fontSize = 16.sp
                        )
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { cloneAttempted = true; runClone() }, enabled = !busy) {
                            Icon(Icons.Rounded.ContentCopy, null, Modifier.size(18.dp)); Text("  Install as clone")
                        }
                        if (Installer.isBundleName(item.name)) {
                            OutlinedButton(
                                onClick = {
                                    val source = item.file ?: info.materialized
                                    if (source == null) {
                                        notice = "The bundle could not be reopened for extraction."
                                    } else {
                                        extractProgress = 0f
                                        co.launch {
                                            notice = try {
                                                withContext(Dispatchers.IO) {
                                                    Installer.extractBundle(ctx, source, item.name) { fraction, _ ->
                                                        extractProgress = fraction
                                                    }
                                                }
                                            } catch (e: Exception) {
                                                "Could not extract: ${e.message ?: "unknown error"}"
                                            }
                                            extractProgress = null
                                        }
                                    }
                                },
                                enabled = !busy && extractProgress == null
                            ) {
                                Icon(Icons.Rounded.FolderZip, null, Modifier.size(18.dp)); Text("  Extract bundle")
                            }
                        }
                        OutlinedButton(onClick = { showManifest = true }) {
                            Icon(Icons.Rounded.Description, null, Modifier.size(18.dp)); Text("  Manifest info")
                        }
                        OutlinedButton(onClick = { Installer.share(ctx, item) }) {
                            Icon(Icons.Rounded.Share, null, Modifier.size(18.dp)); Text("  Share file")
                        }
                    }
                }
            }
        }
    }

    if (showManifest && info != null) {
        ManifestDialog(info, item, onDismiss = { showManifest = false })
    }
}

@Composable
private fun RelationBadge(info: InstallerInfo) {
    val (text, bg, fg) = when (info.relation) {
        VersionRelation.NEW -> Triple("New install", Color(0xFF2E9E5B).copy(alpha = 0.16f), Color(0xFF1E7A44))
        VersionRelation.UPGRADE -> Triple("Upgrade", Color(0xFF2F6BD6).copy(alpha = 0.16f), Color(0xFF2F6BD6))
        VersionRelation.DOWNGRADE -> Triple("Downgrade", Color(0xFFF2A60D).copy(alpha = 0.20f), Color(0xFFB97A06))
        VersionRelation.SAME -> Triple("Same version", Color(0xFF8259DC).copy(alpha = 0.16f), Color(0xFF6A45C0))
        VersionRelation.UNKNOWN -> Triple("Unknown", Color.Gray.copy(alpha = 0.16f), Color.Gray)
    }
    Badge(text, bg, fg)
}

@Composable
private fun Badge(text: String, bg: Color, fg: Color) {
    Surface(shape = RoundedCornerShape(50), color = bg) {
        Text(text, Modifier.padding(horizontal = 9.dp, vertical = 3.dp), fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = fg)
    }
}

@Composable
private fun FactRow(key: String, value: String) {
    Row(Modifier.fillMaxWidth()) {
        Text(key, Modifier.width(96.dp), fontSize = 13.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontSize = 13.sp, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun ProblemCard(problem: InstallProblem) {
    val tint = if (problem.blocking) Color(0xFFE5484D) else Color(0xFFF2A60D)
    Surface(shape = RoundedCornerShape(14.dp), color = tint.copy(alpha = 0.12f)) {
        Row(Modifier.fillMaxWidth().padding(12.dp)) {
            Icon(
                if (problem.blocking) Icons.Rounded.Error else Icons.Rounded.Warning,
                null, tint = tint, modifier = Modifier.size(20.dp)
            )
            Column(Modifier.padding(start = 10.dp)) {
                Text(problem.title, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Text(problem.detail, fontSize = 13.sp)
                Text("Fix: " + problem.fix, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun ManifestDialog(info: InstallerInfo, item: QItem, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(info.label ?: item.name) },
        text = {
            Column(
                Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                FactRow("Package", info.packageName ?: "Unknown")
                FactRow("Version", "${info.versionName ?: "?"} (${info.versionCode})")
                info.installedVersionCode?.let {
                    FactRow("Installed", "${info.installedVersionName ?: ""} ($it)")
                }
                FactRow("File", item.name)
                FactRow("Size", sizeText(info.totalSize))
                if (info.minSdk > 0) FactRow("Minimum", sdkName(info.minSdk))
                if (info.targetSdk > 0) FactRow("Target", sdkName(info.targetSdk))
                FactRow(
                    "Components",
                    "${info.activities} activities · ${info.services} services · " +
                        "${info.receivers} receivers · ${info.providers} providers"
                )
                if (info.parts.size > 1) {
                    FactRow(
                        "Splits",
                        info.parts.joinToString("\n") {
                            "${it.displayName} — ${splitKindLabel(it.kind, it.qualifier)} (${sizeText(it.size)})"
                        }
                    )
                }
                if (info.obbs.isNotEmpty()) {
                    FactRow("Expansion", info.obbs.joinToString("\n") { "${it.displayName} (${sizeText(it.size)})" })
                }
                info.signerName?.let { FactRow("Signed by", it) }
                info.certSha256?.let {
                    Row(Modifier.fillMaxWidth()) {
                        Icon(Icons.Rounded.Fingerprint, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                        Text("  SHA-256 certificate", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    }
                    Text(it, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                }
                if (info.permissions.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Info, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                        Text("  Permissions (${info.permissions.size})", fontWeight = FontWeight.Medium, fontSize = 13.sp)
                    }
                    info.permissions.forEach { perm ->
                        Text(
                            (if (perm.dangerous) "⚠ " else "") + perm.name + " · " + perm.protection,
                            fontSize = 11.sp,
                            color = if (perm.dangerous) Color(0xFFB97A06) else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}
