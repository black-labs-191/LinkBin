package com.blacklabs.linkbin.ui.save

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import com.blacklabs.linkbin.ui.common.Icon
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.blacklabs.linkbin.LinkBinApp
import com.blacklabs.linkbin.R
import com.blacklabs.linkbin.data.FolderEntity
import com.blacklabs.linkbin.data.MetadataFetcher
import com.blacklabs.linkbin.data.SaveResult
import com.blacklabs.linkbin.data.UrlUtils
import com.blacklabs.linkbin.ui.common.FolderIcon
import com.blacklabs.linkbin.ui.common.flattenFolders
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Bottom sheet shown after Share, the quick-save notification, tile or shortcut.
 * Detects a copied link, suggests a title, and lets the user pick a folder
 * (recent / pinned chips, or the searchable folder list) and save in one tap.
 */
@Composable
fun SaveToFolderHost(app: LinkBinApp, rawText: String, subject: String, onClose: () -> Unit) {
    val prefs = app.prefs
    com.blacklabs.linkbin.ui.theme.LinkBinTheme(prefs) {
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

private fun clipboardText(ctx: Context): String = try {
    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    val clip = cm.primaryClip
    if (clip != null && clip.itemCount > 0) clip.getItemAt(0).coerceToText(ctx)?.toString().orEmpty() else ""
} catch (_: Exception) { "" }

/** Folder ids pinned on Home (targets look like "bin:12"). Folders have no pinned flag of their own. */
private fun pinnedFolderIds(rawPins: String): List<Long> = try {
    val a = org.json.JSONArray(rawPins)
    (0 until a.length()).mapNotNull { i ->
        a.optJSONObject(i)?.optString("target")?.takeIf { it.startsWith("bin:") }
            ?.removePrefix("bin:")?.toLongOrNull()
    }
} catch (_: Exception) { emptyList() }

@Composable
private fun SaveContent(app: LinkBinApp, rawText: String, subject: String, onClose: () -> Unit) {
    val prefs = app.prefs
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val folders by app.repo.observeFolders().collectAsState(initial = emptyList())

    var url by remember { mutableStateOf(UrlUtils.extractUrl(rawText) ?: "") }
    var fromClipboard by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf(subject.takeIf { it.isNotBlank() && UrlUtils.extractUrl(it) == null } ?: "") }
    var autoTitle by remember { mutableStateOf("") }
    var fetchingTitle by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf(prefs.lastSaveFolder.takeIf { it >= 0 }) }
    var query by remember { mutableStateOf("") }
    var creating by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var savedMsg by remember { mutableStateOf<String?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val recentIds = remember {
        prefs.custom("save.recent", "").split(',').mapNotNull { it.trim().toLongOrNull() }
    }
    val pinnedIds = remember { pinnedFolderIds(prefs.custom("home.pins", "")) }

    // Clipboard auto-detect: a share with no link in it may still have one copied.
    LaunchedEffect(Unit) {
        if (url.isBlank()) {
            UrlUtils.extractUrl(clipboardText(ctx))?.let { url = it; fromClipboard = true }
        }
    }
    // If the remembered folder was deleted, fall back to the top level.
    LaunchedEffect(folders) {
        if (selected != null && folders.isNotEmpty() && folders.none { it.id == selected }) selected = null
    }

    val cleaned = UrlUtils.clean(url)
    val urlError = url.isNotBlank() && cleaned == null

    // Fill the title in from the page, without ever blocking the save.
    LaunchedEffect(cleaned) {
        if (cleaned == null || !prefs.autoFetch) return@LaunchedEffect
        if (title.isNotBlank() && title != autoTitle) return@LaunchedEffect
        delay(700)
        fetchingTitle = true
        try {
            val fetched = MetadataFetcher.fetch(cleaned, false)?.title?.trim().orEmpty()
            if (fetched.isNotBlank() && (title.isBlank() || title == autoTitle)) {
                title = fetched
                autoTitle = fetched
            }
        } finally {
            fetchingTitle = false
        }
    }

    val byId = folders.associateBy { it.id }
    fun pathOf(f: FolderEntity): String {
        val parts = ArrayList<String>()
        var c: FolderEntity? = f
        var guard = 0
        while (c != null && guard++ < 64) { parts.add(0, c.name); c = c.parentId?.let { byId[it] } }
        return parts.joinToString(" / ")
    }
    val targetName = selected?.let { byId[it]?.name } ?: "LinkBin"
    val quickFolders: List<Pair<FolderEntity, Boolean>> =
        (pinnedIds.map { it to true } + recentIds.map { it to false })
            .distinctBy { it.first }
            .mapNotNull { (id, pinned) -> byId[id]?.let { it to pinned } }
    val q = query.trim().lowercase()
    val rows = flattenFolders(folders).filter {
        q.isEmpty() || it.folder.name.lowercase().contains(q) || pathOf(it.folder).lowercase().contains(q)
    }

    fun paste() {
        val text = clipboardText(ctx)
        val found = UrlUtils.extractUrl(text)
        when {
            found != null -> { url = found; fromClipboard = true; errorMsg = null }
            text.isNotBlank() -> { url = text.trim(); fromClipboard = false; errorMsg = null }
            else -> errorMsg = "Nothing on the clipboard to paste"
        }
    }

    fun save() {
        val target = cleaned ?: return
        if (busy) return
        busy = true
        errorMsg = null
        val folderId = selected
        val name = targetName
        scope.launch {
            when (app.repo.saveUrl(target, title = title.ifBlank { null }, folderId = folderId)) {
                is SaveResult.Added -> {
                    prefs.saveLastSaveFolder(folderId)
                    if (folderId != null) {
                        val recent = (listOf(folderId) + recentIds.filter { it != folderId }).take(6)
                        prefs.saveCustom("save.recent", recent.joinToString(","))
                    }
                    savedMsg = "Saved to $name"
                    delay(800)
                    onClose()
                }
                is SaveResult.Duplicate -> { busy = false; errorMsg = "Already saved in LinkBin" }
                SaveResult.Invalid -> { busy = false; errorMsg = "That doesn't look like a valid link" }
            }
        }
    }

    Column(
        Modifier.navigationBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            Modifier.align(Alignment.CenterHorizontally).size(width = 42.dp, height = 4.dp)
                .clip(RoundedCornerShape(2.dp)).background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f))
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(
                painterResource(R.drawable.linkbin_logo), "LinkBin",
                Modifier.size(44.dp).clip(RoundedCornerShape(13.dp))
            )
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text("Save to LinkBin", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(
                    cleaned?.let { UrlUtils.domainOf(it) }?.ifBlank { null } ?: "Copy a link, choose a folder, save",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onClose) { Icon(Icons.Rounded.Close, "Close") }
        }

        if (savedMsg != null) {
            Column(
                Modifier.fillMaxWidth().padding(vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Rounded.CheckCircle, null, Modifier.size(56.dp), tint = MaterialTheme.colorScheme.primary)
                Text(savedMsg!!, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            return@Column
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it; fromClipboard = false; errorMsg = null },
                    label = { Text("Link") },
                    placeholder = { Text("Paste or type a link") },
                    leadingIcon = { Icon(Icons.Rounded.Link, null) },
                    singleLine = true,
                    isError = urlError,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    when {
                        urlError -> "That doesn't look like a valid link"
                        url.isBlank() -> "No link found yet — paste one"
                        fromClipboard -> "Found on your clipboard"
                        else -> UrlUtils.domainOf(url)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (urlError) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 12.dp, top = 4.dp)
                )
            }
            OutlinedButton(
                onClick = { paste() },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.height(56.dp).padding(top = 4.dp)
            ) {
                Icon(Icons.Rounded.ContentPaste, null, Modifier.size(18.dp))
                Text("  Paste")
            }
        }

        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("Title (optional)") },
            placeholder = { Text(if (fetchingTitle) "Fetching title…" else "Filled in automatically") },
            trailingIcon = {
                if (fetchingTitle) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        )

        if (quickFolders.isNotEmpty()) {
            Text(
                "QUICK FOLDERS", style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    QuickChip("LinkBin", selected == null, Icons.Rounded.Home) { selected = null }
                }
                items(quickFolders, key = { it.first.id }) { (folder, pinned) ->
                    QuickChip(
                        folder.name, selected == folder.id,
                        if (pinned) Icons.Rounded.Star else Icons.Rounded.History
                    ) { selected = folder.id }
                }
            }
        }

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search folders") },
            leadingIcon = { Icon(Icons.Rounded.Search, null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) { Icon(Icons.Rounded.Close, "Clear search") }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(28.dp),
            modifier = Modifier.fillMaxWidth()
        )

        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth().heightIn(max = 216.dp)
        ) {
            LazyColumn {
                item {
                    FolderRowUi(
                        name = "LinkBin", subtitle = "Top level", indent = 0,
                        isSelected = selected == null,
                        icon = { FolderIcon("", 0L, 38.dp) }
                    ) { selected = null }
                }
                if (rows.isEmpty()) {
                    item {
                        Box(Modifier.fillMaxWidth().padding(18.dp), contentAlignment = Alignment.Center) {
                            Text(
                                if (folders.isEmpty()) "No folders yet. Create one below, or save to LinkBin."
                                else "No folders match \"$query\"",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
                items(rows, key = { it.folder.id }) { row ->
                    val f = row.folder
                    val parentPath = f.parentId?.let { byId[it] }?.let { pathOf(it) }
                    FolderRowUi(
                        name = f.name,
                        subtitle = parentPath ?: "Top level",
                        indent = if (q.isEmpty()) (row.depth * 16).coerceAtMost(64) else 0,
                        isSelected = selected == f.id,
                        icon = { FolderIcon(f.iconKey, f.color, 38.dp) }
                    ) { selected = f.id }
                }
            }
        }

        if (creating) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text("New folder in $targetName") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        val name = newName.trim()
                        if (name.isEmpty()) return@Button
                        scope.launch {
                            selected = app.repo.addFolder(name, selected)
                            creating = false
                            newName = ""
                            query = ""
                        }
                    },
                    enabled = newName.isNotBlank(),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.height(52.dp)
                ) { Text("Create") }
                IconButton(onClick = { creating = false; newName = "" }) {
                    Icon(Icons.Rounded.Close, "Cancel new folder")
                }
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(
                    onClick = { creating = true },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.heightIn(min = 46.dp)
                ) {
                    Icon(Icons.Rounded.CreateNewFolder, null, Modifier.size(18.dp))
                    Text("  New folder")
                }
                Text(
                    "Saving to $targetName",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(start = 12.dp)
                )
            }
        }

        errorMsg?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }

        Button(
            onClick = { save() },
            enabled = cleaned != null && !busy,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth().height(58.dp)
        ) {
            if (busy) {
                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                Text("  Saving…", style = MaterialTheme.typography.titleMedium)
            } else {
                Icon(Icons.Rounded.Check, null, Modifier.size(20.dp))
                Text(
                    "  Save to $targetName",
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun QuickChip(
    label: String,
    isSelected: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
        contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
    ) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (isSelected) Icon(Icons.Rounded.Check, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun FolderRowUi(
    name: String,
    subtitle: String,
    indent: Int,
    isSelected: Boolean,
    icon: @Composable () -> Unit,
    onClick: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .background(if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(start = (12 + indent).dp, end = 12.dp, top = 7.dp, bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        icon()
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(
                name, maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
            )
            Text(
                subtitle, maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (isSelected) {
            Icon(Icons.Rounded.CheckCircle, "Selected", tint = MaterialTheme.colorScheme.primary)
        }
    }
}
