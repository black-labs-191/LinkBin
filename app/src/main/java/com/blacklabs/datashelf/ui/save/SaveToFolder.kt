package com.blacklabs.datashelf.ui.save

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material3.Button
import com.blacklabs.datashelf.ui.common.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.blacklabs.datashelf.DataShelfApp
import com.blacklabs.datashelf.QuickSaver
import com.blacklabs.datashelf.data.FolderEntity
import com.blacklabs.datashelf.data.SaveResult
import com.blacklabs.datashelf.data.UrlUtils
import com.blacklabs.datashelf.ui.common.FolderIcon
import com.blacklabs.datashelf.ui.common.SingleInputDialog
import com.blacklabs.datashelf.ui.theme.AppTheme
import com.blacklabs.datashelf.ui.theme.Wallpapers
import com.blacklabs.datashelf.ui.theme.accentColor
import kotlinx.coroutines.launch

/**
 * Bottom sheet shown after Share or the quick-save notification.
 * Works like Google Drive's "Save to": walk into folders, make a new one, then Save here.
 */
@Composable
fun SaveToFolderHost(app: DataShelfApp, rawText: String, subject: String, onClose: () -> Unit) {
    val prefs = app.prefs
    com.blacklabs.datashelf.ui.theme.LinkBinTheme(prefs) {
        Box(
            Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onClose() }
        ) {
            Surface(
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().imePadding()
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { },
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                color = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurface
            ) {
                SaveContent(app, rawText, subject, onClose)
            }
        }
    }
}

@Composable
private fun SaveContent(app: DataShelfApp, rawText: String, subject: String, onClose: () -> Unit) {
    val prefs = app.prefs
    val scope = rememberCoroutineScope()
    val folders by app.repo.observeFolders().collectAsState(initial = emptyList())
    var url by remember { mutableStateOf(UrlUtils.extractUrl(rawText) ?: "") }
    var title by remember { mutableStateOf(subject.takeIf { it.isNotBlank() && UrlUtils.extractUrl(it) == null } ?: "") }
    var current by remember { mutableStateOf(prefs.lastSaveFolder.takeIf { it >= 0 }) }
    var creating by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }

    // If the remembered folder was deleted, fall back to the top level
    LaunchedEffect(folders) { if (current != null && folders.none { it.id == current } && folders.isNotEmpty()) current = null }

    val byId = folders.associateBy { it.id }
    val path = ArrayList<FolderEntity>()
    run {
        var c = current?.let { byId[it] }
        var guard = 0
        while (c != null && guard++ < 64) { path.add(0, c); c = c.parentId?.let { byId[it] } }
    }
    val children = folders.filter { it.parentId == current }.sortedBy { it.name.lowercase() }
    val targetName = path.lastOrNull()?.name ?: "LinkBin"

    Column(Modifier.navigationBarsPadding().padding(horizontal = 20.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Save to LinkBin", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            IconButton(onClick = onClose) { Icon(Icons.Rounded.Close, "Close") }
        }
        OutlinedTextField(
            value = url, onValueChange = { url = it }, label = { Text("Link") }, singleLine = true,
            isError = url.isNotBlank() && UrlUtils.clean(url) == null,
            shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()
        )
        if (url.isBlank()) Text("No link found. Paste or type one above.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        OutlinedTextField(
            value = title, onValueChange = { title = it }, label = { Text("Title (optional)") }, singleLine = true,
            shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()
        )

        // Breadcrumb: LinkBin > Work > Design
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.clickable { current = null }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Home, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                Text(" LinkBin", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            }
            path.forEach { f ->
                Icon(Icons.Rounded.ChevronRight, null, Modifier.size(18.dp))
                Text(f.name, Modifier.clickable { current = f.id }.padding(vertical = 4.dp), style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth().heightIn(max = 240.dp)) {
            if (children.isEmpty()) {
                Box(Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                    Text(if (current == null) "No folders yet. Create one, or save here." else "No folders inside. Save here, or create one.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                LazyColumn {
                    items(children, key = { it.id }) { f ->
                        Row(Modifier.fillMaxWidth().clickable { current = f.id }.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            FolderIcon(f.iconKey, f.color, 38.dp)
                            Text(f.name, Modifier.weight(1f).padding(horizontal = 12.dp), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyLarge)
                            Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick = { creating = true }, shape = RoundedCornerShape(16.dp), modifier = Modifier.weight(1f).heightIn(min = 50.dp)) {
                Icon(Icons.Rounded.CreateNewFolder, null, Modifier.size(18.dp)); Text("  New folder")
            }
            Button(
                onClick = {
                    if (busy) return@Button
                    busy = true
                    prefs.saveLastSaveFolder(current)
                    val target = current
                    app.appScope.launch {
                        val r = app.repo.saveUrl(url, title = title.ifBlank { null }, folderId = target)
                        val msg = when (r) {
                            is SaveResult.Added -> "Saved to $targetName"
                            is SaveResult.Duplicate -> "Already saved"
                            SaveResult.Invalid -> "That doesn't look like a valid link"
                        }
                        QuickSaver.toast(app, msg)
                    }
                    onClose()
                },
                enabled = url.isNotBlank() && !busy,
                shape = RoundedCornerShape(16.dp), modifier = Modifier.weight(1.4f).heightIn(min = 50.dp)
            ) { Text("Save to $targetName", maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
    }

    if (creating) {
        SingleInputDialog("New folder in $targetName", "Name", "", "Create", { creating = false }) { name ->
            scope.launch {
                val id = app.repo.addFolder(name, current)
                current = id
            }
        }
    }
}
