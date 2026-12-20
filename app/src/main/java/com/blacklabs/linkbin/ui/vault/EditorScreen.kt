package com.blacklabs.linkbin.ui.vault

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.rounded.AddLink
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Label
import androidx.compose.material.icons.rounded.Notes
import androidx.compose.material.icons.rounded.Title
import androidx.compose.material3.Button
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import com.blacklabs.linkbin.ui.common.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.blacklabs.linkbin.VaultViewModel
import com.blacklabs.linkbin.data.LinkEntity
import com.blacklabs.linkbin.data.UrlUtils

@Composable
fun EditorScreen(vm: VaultViewModel, id: Long?, prefill: String) {
    val state by produceState(Pair(id == null, null as LinkEntity?), id) {
        value = if (id == null) Pair(true, null) else Pair(true, vm.repo.link(id))
    }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
            if (!state.first) {
                CircularProgressIndicator(Modifier.align(Alignment.Center))
            } else if (id != null && state.second == null) {
                Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("This link no longer exists.")
                    TextButton(onClick = { vm.closeOverlay() }) { Text("Close") }
                }
            } else {
                EditorForm(vm, id, state.second, prefill)
            }
        }
    }
}

@Composable
private fun EditorForm(vm: VaultViewModel, id: Long?, link: LinkEntity?, prefill: String) {
    val ctx = LocalContext.current
    val folders by vm.folders.collectAsStateWithLifecycle()
    val tagCounts by vm.tagCounts.collectAsStateWithLifecycle()

    var url by remember { mutableStateOf(link?.url ?: prefill) }
    var title by remember { mutableStateOf(link?.title ?: "") }
    var notes by remember { mutableStateOf(link?.notes ?: "") }
    var tags by remember { mutableStateOf(link?.tagList()?.joinToString(", ") ?: "") }
    var folderId by remember { mutableStateOf(link?.folderId ?: if (id == null) vm.newLinkFolder else null) }
    var pinned by remember { mutableStateOf(link?.pinned ?: false) }
    var favorite by remember { mutableStateOf(link?.favorite ?: false) }
    var offline by remember { mutableStateOf(link?.keepOffline ?: vm.prefs.offlineDefault) }
    var folderMenu by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { vm.closeOverlay() }) { Icon(Icons.Rounded.Close, "Close") }
            Text(if (id == null) "Add link" else "Edit link", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            Button(enabled = url.isNotBlank(), onClick = { vm.saveEditor(id, url, title, notes, tags, folderId, pinned, favorite, offline) }) { Text("Save") }
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val host = android.net.Uri.parse(if ("://" in url) url else "https://$url").host
            com.blacklabs.linkbin.ui.common.FeatureBanner(Icons.Rounded.AddLink,
                host?.takeIf { it.isNotBlank() }?.take(36) ?: "Save a web page",
                if (url.isBlank()) "Paste a link to get started" else "Folder · " + vm.folderPath(folderId))
            val cleaned = remember(url) { com.blacklabs.linkbin.ui.common.cleanWebLink(url) }
            if (cleaned != url) {
                Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                    TextButton({ url = cleaned }, Modifier.fillMaxWidth()) { Text("Remove tracking parameters") }
                }
            }
            Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        shape = RoundedCornerShape(16.dp), leadingIcon = { Icon(Icons.Rounded.AddLink, null) },
                        value = url, onValueChange = { url = it },
                        label = { Text("URL") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                        trailingIcon = {
                            IconButton(onClick = {
                                val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                val clip = cm.primaryClip
                                val text = if (clip != null && clip.itemCount > 0) clip.getItemAt(0).coerceToText(ctx)?.toString() else null
                                UrlUtils.extractUrl(text)?.let { url = it }
                            }) { Icon(Icons.Rounded.ContentPaste, "Paste") }
                        }
                    )
                    OutlinedTextField(
                        shape = RoundedCornerShape(16.dp), leadingIcon = { Icon(Icons.Rounded.Title, null) },
                        value = title, onValueChange = { title = it },
                        label = { Text("Title (optional)") }, modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        shape = RoundedCornerShape(16.dp), leadingIcon = { Icon(Icons.Rounded.Notes, null) },
                        value = notes, onValueChange = { notes = it },
                        label = { Text("Notes") }, minLines = 2, maxLines = 6, modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        shape = RoundedCornerShape(16.dp), leadingIcon = { Icon(Icons.Rounded.Label, null) },
                        value = tags, onValueChange = { tags = it },
                        label = { Text("Tags · comma separated") }, modifier = Modifier.fillMaxWidth()
                    )
                    if (tagCounts.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(tagCounts.take(15)) { (t, _) ->
                                AssistChip(onClick = {
                                    val current = com.blacklabs.linkbin.data.parseTagInput(tags)
                                    if (t !in current) tags = (current + t).joinToString(", ")
                                }, label = { Text("#$t") })
                            }
                        }
                    }
                }
            }
            OutlinedButton(onClick = { folderMenu = true }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.Folder, null)
                Text("  " + vm.folderPath(folderId))
            }
            if (folderMenu) {
                com.blacklabs.linkbin.ui.common.FolderPickerDialog(
                    title = "Save in folder", folders = folders, onNew = { n -> vm.addFolder(n) },
                    onDismiss = { folderMenu = false }, onPick = { folderId = it }
                )
            }
            Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                    SwitchRow("Pinned", pinned) { pinned = it }
                    SwitchRow("Favorite", favorite) { favorite = it }
                    SwitchRow("Keep offline reader copy", offline) { offline = it }
                }
            }
        }
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
