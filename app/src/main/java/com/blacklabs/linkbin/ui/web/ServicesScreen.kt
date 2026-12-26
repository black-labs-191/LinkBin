package com.blacklabs.linkbin.ui.web

import com.blacklabs.linkbin.ui.common.ToolPill
import com.blacklabs.linkbin.ui.hub.ToolCard
import com.blacklabs.linkbin.ui.hub.ToolEmpty
import com.blacklabs.linkbin.ui.hub.ToolGradientButton
import com.blacklabs.linkbin.ui.hub.ToolHero
import com.blacklabs.linkbin.ui.hub.ToolIconTile
import com.blacklabs.linkbin.ui.hub.ToolSearch
import com.blacklabs.linkbin.ui.hub.ToolSection
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.SortByAlpha
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ExtendedFloatingActionButton
import com.blacklabs.linkbin.ui.common.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.blacklabs.linkbin.VaultViewModel
import com.blacklabs.linkbin.services.HomeShortcuts
import com.blacklabs.linkbin.services.Service
import com.blacklabs.linkbin.services.ServiceCatalog
import com.blacklabs.linkbin.services.ServiceOpener
import com.blacklabs.linkbin.services.ServiceStore
import com.blacklabs.linkbin.ui.common.AlertDialog
import com.blacklabs.linkbin.ui.settings.PageHeader
import com.blacklabs.linkbin.ui.settings.RadioRow
import com.blacklabs.linkbin.ui.theme.LocalLook
import kotlinx.coroutines.launch

/** Apps & services: famous websites and apps attached to LinkBin, sorted into folders. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ServicesScreen(vm: VaultViewModel) {
    val prefs = vm.prefs
    val ctx = LocalContext.current
    val look = LocalLook.current
    var items by remember { mutableStateOf(ServiceStore.list(prefs)) }
    var folders by remember { mutableStateOf(ServiceStore.folders(prefs)) }
    var folder by remember { mutableStateOf("*") }
    var catalog by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Service?>(null) }
    var newFolder by remember { mutableStateOf(false) }
    var folderMenu by remember { mutableStateOf<String?>(null) }
    fun reload() { items = ServiceStore.list(prefs); folders = ServiceStore.folders(prefs) }
    var search by remember { mutableStateOf("") }
    var order by remember { mutableStateOf(prefs.custom("services.order", "My order")) }
    val shown = items.filter { (folder == "*" || it.folder == folder) &&
        (it.name + " " + it.folder + " " + it.url).contains(search.trim(), true) }
        .let { if (order == "A–Z") it.sortedBy { s -> s.name.lowercase() } else it }
    BackHandler { if (folder != "*") folder = "*" else vm.page = null }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().statusBarsPadding()) {
                PageHeader("Apps & services", "${items.size} attached · tap to open, hold for options", onBack = { vm.page = null }) {
                    TextButton(onClick = { vm.openWeb("https://www.google.com") }) { Text("Browser") }
                }
                Box(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                    ToolHero(Icons.Rounded.Apps, "${items.size} apps & services",
                        "${folders.size} folders · tap to open, hold for options", Color(0xFF00A8A8))
                }
                ToolSearch(search, { search = it }, "Find a service, folder or site",
                    Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                    TextButton({ order = if (order == "My order") "A–Z" else "My order"; prefs.saveCustom("services.order", order) }) {
                        Icon(Icons.Rounded.SortByAlpha, null, Modifier.size(16.dp)); Text(" " + order, fontWeight = FontWeight.Bold)
                    }
                }
                LazyRow(contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item { ToolPill(selected = folder == "*", onClick = { folder = "*" }, label = { Text("All") }) }
                    items(folders, key = { it }) { f ->
                        val sel = folder == f
                        Row(
                            Modifier.height(36.dp).clip(RoundedCornerShape(50))
                                .background(if (sel) Brush.horizontalGradient(listOf(Color(0xFF00A8A8), Color(0xFF0B7A75))) else Brush.horizontalGradient(listOf(MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.colorScheme.surfaceContainer)))
                                .border(1.dp, if (sel) Color.Transparent else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(50))
                                .combinedClickable(onClick = { folder = f }, onLongClick = { folderMenu = f })
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Folder, null, Modifier.size(16.dp), tint = if (sel) Color.White else MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(" $f", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = if (sel) Color.White else MaterialTheme.colorScheme.onSurface)
                        }
                    }
                    item { ToolPill(selected = false, onClick = { newFolder = true }, label = { Text("New folder") }, leadingIcon = { Icon(Icons.Rounded.CreateNewFolder, null, Modifier.size(16.dp)) }) }
                }
                if (shown.isEmpty()) {
                    Box(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                        ToolEmpty(
                            Icons.Rounded.Language,
                            if (items.isEmpty()) "Attach your favourite apps" else "This folder is empty",
                            if (items.isEmpty()) "Canva, Adobe, Gemini, YouTube and more — they open in their own app when installed, or right here inside LinkBin."
                            else "Hold a service and pick \"Move to folder\", or add new ones below.",
                            Color(0xFF00A8A8)
                        ) {
                            Box(Modifier.padding(top = 10.dp)) {
                                ToolGradientButton("Add services", Icons.Rounded.Add, Color(0xFF00A8A8), Color(0xFF0B7A75)) { catalog = true }
                            }
                        }
                    }
                }
                LazyVerticalGrid(
                    GridCells.Adaptive(92.dp), Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 110.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(shown, key = { it.id }) { s ->
                        ServiceTile(s, Modifier.combinedClickable(onClick = { vm.openService(s) }, onLongClick = { editing = s }))
                    }
                }
            }
            ExtendedFloatingActionButton(
                onClick = { catalog = true },
                icon = { Icon(Icons.Rounded.Add, null) }, text = { Text("Add services") },
                containerColor = Color(0xFF00A8A8), contentColor = Color.White,
                modifier = Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(20.dp)
            )
        }
    }

    if (catalog) CatalogDialog(vm, items, if (folder == "*") "" else folder, onClose = { catalog = false; reload() })

    editing?.let { s ->
        val scope = rememberCoroutineScope()
        var open by remember(s.id) { mutableStateOf(s.open) }
        var desktop by remember(s.id) { mutableStateOf(s.desktop) }
        var moveTo by remember(s.id) { mutableStateOf(s.folder) }
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text(s.name) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text("Open with", fontWeight = FontWeight.SemiBold)
                    val hasApp = ServiceOpener.installed(ctx, s.pkg)
                    RadioRow(if (hasApp) "Its app (installed)" else "Its app (not installed, opens inside LinkBin)", open == "app") { open = "app" }
                    RadioRow("Inside LinkBin", open == "inside") { open = "inside" }
                    RadioRow("Chrome tab inside LinkBin (Google sign-in works)", open == "tab") { open = "tab" }
                    RadioRow("Phone browser", open == "browser") { open = "browser" }
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                        Text("Desktop site inside LinkBin", Modifier.weight(1f))
                        Switch(checked = desktop, onCheckedChange = { desktop = it })
                    }
                    Text("Folder", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp))
                    RadioRow("No folder", moveTo == "") { moveTo = "" }
                    folders.forEach { f -> RadioRow(f, moveTo == f) { moveTo = f } }
                    Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = {
                            scope.launch {
                                val icon = loadIcon(ctx, s.iconUrl)
                                val ok = HomeShortcuts.pin(ctx, "service:" + s.id, s.name, s.color, icon)
                                vm.say(if (ok) "Shortcut sent to your home screen" else "Your launcher does not allow shortcuts")
                            }
                        }) { Text("Add to home screen") }
                        TextButton(onClick = { ServiceStore.remove(prefs, s.id); reload(); editing = null }) { Text("Remove", color = MaterialTheme.colorScheme.error) }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { ServiceStore.update(prefs, s.copy(open = open, desktop = desktop, folder = moveTo)); reload(); editing = null }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editing = null }) { Text("Cancel") } }
        )
    }

    if (newFolder) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { newFolder = false },
            title = { Text("New folder") },
            text = { OutlinedTextField(name, { name = it }, singleLine = true, label = { Text("Name, e.g. Design or AI") }) },
            confirmButton = {
                TextButton(onClick = {
                    if (name.isNotBlank()) { ServiceStore.saveFolders(prefs, folders + name.trim()); reload(); folder = name.trim() }
                    newFolder = false
                }) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { newFolder = false }) { Text("Cancel") } }
        )
    }

    folderMenu?.let { f ->
        var name by remember(f) { mutableStateOf(f) }
        AlertDialog(
            onDismissRequest = { folderMenu = null },
            title = { Text("Folder") },
            text = {
                Column {
                    OutlinedTextField(name, { name = it }, singleLine = true, label = { Text("Name") })
                    TextButton(onClick = {
                        val ok = HomeShortcuts.pin(ctx, "page:SERVICES", f, 0xFF12857A, null)
                        vm.say(if (ok) "Shortcut sent to your home screen" else "Your launcher does not allow shortcuts")
                    }) { Text("Add Apps & services to home screen") }
                    TextButton(onClick = {
                        ServiceStore.saveFolders(prefs, folders - f)
                        ServiceStore.save(prefs, ServiceStore.list(prefs).map { if (it.folder == f) it.copy(folder = "") else it })
                        reload(); folder = "*"; folderMenu = null
                    }) { Text("Delete folder (services stay)", color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val n = name.trim()
                    if (n.isNotBlank() && n != f) {
                        ServiceStore.saveFolders(prefs, folders.map { if (it == f) n else it })
                        ServiceStore.save(prefs, ServiceStore.list(prefs).map { if (it.folder == f) it.copy(folder = n) else it })
                        reload(); if (folder == f) folder = n
                    }
                    folderMenu = null
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { folderMenu = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun ServiceTile(s: Service, modifier: Modifier) {
    val color = Color(s.color)
    Column(
        modifier.clip(RoundedCornerShape(22.dp))
            .background(Brush.linearGradient(listOf(color.copy(alpha = 0.13f), MaterialTheme.colorScheme.surfaceContainer)))
            .border(1.dp, color.copy(alpha = 0.28f), RoundedCornerShape(22.dp))
            .padding(horizontal = 6.dp, vertical = 13.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier.size(58.dp).clip(RoundedCornerShape(19.dp)).background(Color.White)
                .border(1.dp, color.copy(alpha = 0.35f), RoundedCornerShape(19.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text(s.name.take(1), color = color, fontWeight = FontWeight.ExtraBold, fontSize = 23.sp)
            AsyncImage(s.iconUrl, s.name, Modifier.size(37.dp))
        }
        Text(s.name, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp))
        Text(s.host, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
            overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
        if (s.folder.isNotBlank()) Box(
            Modifier.padding(top = 6.dp).clip(RoundedCornerShape(50)).background(color.copy(alpha = 0.14f))
                .padding(horizontal = 8.dp, vertical = 2.dp)
        ) { Text(s.folder, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = color, maxLines = 1) }
    }
}

private suspend fun loadIcon(ctx: android.content.Context, url: String): android.graphics.Bitmap? = try {
    val r = coil.ImageLoader(ctx).execute(coil.request.ImageRequest.Builder(ctx).data(url).allowHardware(false).build())
    (r.drawable as? android.graphics.drawable.BitmapDrawable)?.bitmap
} catch (e: Exception) { null }

@Composable
private fun CatalogDialog(vm: VaultViewModel, have: List<Service>, folder: String, onClose: () -> Unit) {
    val prefs = vm.prefs
    var query by remember { mutableStateOf("") }
    var added by remember { mutableStateOf(have.map { it.url }.toSet()) }
    var custom by remember { mutableStateOf(false) }
    BackHandler { onClose() }
    run {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                PageHeader("Add services", "Tap to attach" + if (folder.isNotBlank()) " to $folder" else "", onBack = onClose) {
                    TextButton(onClick = { custom = true }) { Text("Your own") }
                }
                Box(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                    ToolHero(Icons.Rounded.Apps, "Add services",
                        "Tap to attach" + if (folder.isNotBlank()) " to $folder" else " — they open inside LinkBin or in their own app",
                        Color(0xFF00A8A8))
                }
                ToolSearch(query, { query = it }, "Search Canva, Gemini, YouTube…",
                    Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ServiceCatalog.groups.forEach { g ->
                        val list = g.items.filter { query.isBlank() || it.name.contains(query, true) || it.host.contains(query, true) }
                        if (list.isNotEmpty()) {
                            item(key = "h" + g.title) { ToolSection(g.title, "${list.size} services") }
                            items(list, key = { g.title + it.id }) { s ->
                                val on = s.url in added
                                Row(
                                    Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
                                        .background(if (on) Color(0xFF2E9E5B).copy(alpha = 0.10f) else MaterialTheme.colorScheme.surfaceContainer)
                                        .border(1.dp, if (on) Color(0xFF2E9E5B).copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(20.dp))
                                        .clickable {
                                            if (!on) { ServiceStore.add(prefs, s, folder); added = added + s.url; vm.say(s.name + " attached") }
                                        }.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        Modifier.size(46.dp).clip(RoundedCornerShape(15.dp)).background(Color.White)
                                            .border(1.dp, Color(s.color).copy(alpha = 0.3f), RoundedCornerShape(15.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(s.name.take(1), color = Color(s.color), fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
                                        AsyncImage(s.iconUrl, null, Modifier.size(29.dp))
                                    }
                                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                                        Text(s.name, fontWeight = FontWeight.Bold, maxLines = 1)
                                        Text(s.host, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                    }
                                    Box(
                                        Modifier.clip(RoundedCornerShape(50))
                                            .background(if (on) Color(0xFF2E9E5B).copy(alpha = 0.15f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.13f))
                                            .padding(horizontal = 10.dp, vertical = 5.dp)
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(if (on) Icons.Rounded.CheckCircle else Icons.Rounded.Add, null,
                                                tint = if (on) Color(0xFF2E9E5B) else MaterialTheme.colorScheme.primary, modifier = Modifier.size(15.dp))
                                            Text(if (on) " Added" else " Add", fontSize = 11.5.sp, fontWeight = FontWeight.Bold,
                                                color = if (on) Color(0xFF2E9E5B) else MaterialTheme.colorScheme.primary)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    if (custom) {
        var name by remember { mutableStateOf("") }
        var url by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { custom = false },
            title = { Text("Attach any website") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(name, { name = it }, singleLine = true, label = { Text("Name") })
                    OutlinedTextField(url, { url = it }, singleLine = true, label = { Text("Address, e.g. example.com") })
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (url.isNotBlank()) {
                        val u = toUrl(url)
                        ServiceStore.add(prefs, Service("web-" + System.currentTimeMillis(), name.ifBlank { Service("", "", u).host }, u, open = "inside"), folder)
                        added = added + u
                        vm.say("Attached")
                    }
                    custom = false
                }) { Text("Attach") }
            },
            dismissButton = { TextButton(onClick = { custom = false }) { Text("Cancel") } }
        )
    }
}
