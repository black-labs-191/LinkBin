package com.blacklabs.datashelf.ui.hub

import com.blacklabs.datashelf.ui.common.AlertDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import com.blacklabs.datashelf.ui.common.keyAt
import com.blacklabs.datashelf.ui.common.dragToSelect
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.SdStorage
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Share
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.Mosque
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.CallMerge
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material.icons.rounded.Widgets
import com.blacklabs.datashelf.ui.common.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.blacklabs.datashelf.Overlay
import com.blacklabs.datashelf.Page
import com.blacklabs.datashelf.Tab
import com.blacklabs.datashelf.VaultViewModel
import com.blacklabs.datashelf.ui.common.LinkSoulsLogo
import com.blacklabs.datashelf.data.FileEntity
import com.blacklabs.datashelf.ui.common.sizeText
import com.blacklabs.datashelf.ui.files.KindStyle
import com.blacklabs.datashelf.ui.home.GlassCard
import com.blacklabs.datashelf.ui.home.HomeActions
import com.blacklabs.datashelf.ui.home.SectionTitle
import com.blacklabs.datashelf.ui.theme.LocalLook
import com.blacklabs.datashelf.ui.theme.mix
import java.io.File

private class Tool(val title: String, val about: String, val icon: ImageVector, val color: Color, val target: String? = null, val onClick: () -> Unit)

@Composable
private fun ToolCard(t: Tool, onPin: (Tool) -> Unit) {
    GlassCard(Modifier.fillMaxWidth().combinedClickable(onClick = t.onClick, onLongClick = { if (t.target != null) onPin(t) }), corner = 22.dp) {
        if (t.target == "page:CHATS") LinkSoulsLogo(Modifier.size(54.dp, 46.dp))
        else Box(Modifier.size(46.dp).clip(RoundedCornerShape(14.dp)).background(Brush.linearGradient(listOf(mix(t.color, Color.White, 0.2f), t.color))), contentAlignment = Alignment.Center) {
            Icon(t.icon, null, tint = Color.White, modifier = Modifier.size(25.dp))
        }
        Text(t.title, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.padding(top = 10.dp), color = MaterialTheme.colorScheme.onSurface)
        Text(t.about, fontSize = 12.sp, lineHeight = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 3, overflow = TextOverflow.Ellipsis)
    }
}

/** Every built-in mini app in one place. */
@Composable
fun ToolsScreen(vm: VaultViewModel, padding: PaddingValues, actions: HomeActions) {
    val sections = listOf(
        "Office" to listOf(
            Tool("New Excel sheet", "Formulas, formatting, sheets, sort, CSV and PDF export", Icons.Rounded.TableChart, Color(0xFF2E9E5B), "action:newSheet") { vm.newOffice("sheet") },
            Tool("New Word document", "Headings, lists, fonts, colours, export to PDF", Icons.Rounded.Description, Color(0xFF2F6BD6), "action:newDoc") { vm.newOffice("doc") },
            Tool("Open a document", "Excel, Word, PDF or text from your phone", Icons.Rounded.FolderOpen, Color(0xFF475569), "action:openDocs") { actions.openDocs() },
            Tool("Images to PDF", "Pick photos, get one PDF", Icons.Rounded.PictureAsPdf, Color(0xFFE5484D), "action:imagesToPdf") { actions.imagesToPdf() },
            Tool("Merge PDFs", "Join several PDFs into one", Icons.Rounded.CallMerge, Color(0xFFD6336C), "action:mergePdfs") { actions.mergePdfs() }
        ),
        "Web & AI" to listOf(
            Tool("Apps & services", "Canva, Adobe, Figma, Google apps and more, in folders", Icons.Rounded.Apps, Color(0xFF00A8A8), "page:SERVICES") { vm.page = Page.SERVICES },
            Tool("Browser", "Mobile and desktop sites, downloads, uploads", Icons.Rounded.Public, Color(0xFF1E6BD6), "web:https://www.google.com") { vm.openWeb("https://www.google.com") },
            Tool("Gemini", "Google's AI chat, inside LinkBin", Icons.Rounded.AutoAwesome, Color(0xFF4F7CFF), "web:https://gemini.google.com") { vm.openService(com.blacklabs.datashelf.services.ServiceCatalog.all.first { it.name == "Gemini" }) },
            Tool("ChatGPT", "OpenAI's chat, inside LinkBin", Icons.Rounded.ChatBubble, Color(0xFF10A37F), "web:https://chatgpt.com") { vm.openWeb("https://chatgpt.com", title = "ChatGPT") },
            Tool("Claude", "Anthropic's AI, inside LinkBin", Icons.Rounded.Psychology, Color(0xFFD97757), "web:https://claude.ai") { vm.openWeb("https://claude.ai", title = "Claude") },
            Tool("YouTube", "Watch inside LinkBin", Icons.Rounded.SmartDisplay, Color(0xFFFF0000), "web:https://m.youtube.com") { vm.openService(com.blacklabs.datashelf.services.ServiceCatalog.all.first { it.name == "YouTube" }) },
            Tool("Islamic reels", "Short Islamic reminders from YouTube, Instagram, TikTok and Facebook", Icons.Rounded.Mosque, Color(0xFF1E7E6B), "page:SERVICES") { vm.page = Page.SERVICES; vm.say("Tap Add services → Islamic") },
            Tool("News", "Google News, BBC, Dawn, Al Jazeera", Icons.Rounded.Newspaper, Color(0xFFBB1919), "web:https://news.google.com") { vm.openWeb("https://news.google.com", title = "News") },
            Tool("Reddit", "Communities and discussions", Icons.Rounded.Forum, Color(0xFFFF4500), "web:https://www.reddit.com") { vm.openWeb("https://www.reddit.com", title = "Reddit") },
            Tool("Wikipedia", "The free encyclopedia", Icons.Rounded.MenuBook, Color(0xFF333333), "web:https://www.wikipedia.org") { vm.openWeb("https://www.wikipedia.org", title = "Wikipedia") }
        ),
        "Photos, videos & music" to listOf(
            Tool("Photo editor", "Crop, rotate, adjust, 16 filters, draw and text", Icons.Rounded.AutoFixHigh, Color(0xFFF2A60D), "action:editPhoto") { actions.editPhoto() },
            Tool("Video editor", "Trim, split, join, speed, filters, titles, Reels size", Icons.Rounded.Movie, Color(0xFFD6336C), "action:editVideo") { actions.editVideo() },
            Tool("Media library", "Your photos, videos and music in LinkBin", Icons.Rounded.PhotoLibrary, Color(0xFF8259DC), "tab:MEDIA") { vm.tab = Tab.MEDIA },
            Tool("Add media", "Import photos, videos or songs", Icons.Rounded.UploadFile, Color(0xFF12857A), "action:importMedia") { actions.importMedia() },
            Tool("Ringtones", "Open a song in Media, then ⋮ → Set as ringtone or notification", Icons.Rounded.MusicNote, Color(0xFF7B2FF7), "tab:MEDIA") { vm.tab = Tab.MEDIA }
        ),
        "Chat & phone care" to listOf(
            Tool("Chat", "Talk with other LinkBin users, send links, files and folders", Icons.Rounded.Forum, Color(0xFF0B7A75), "page:CHATS") { vm.page = Page.CHATS },
            Tool("Cleaner & hibernator", "Stop background apps and clear their cache, one tap", Icons.Rounded.CleaningServices, Color(0xFF2E9E5B), "page:CLEANER") { vm.page = Page.CLEANER },
            Tool("Hibernate my list", "Stops the apps in your saved list right away", Icons.Rounded.Bedtime, Color(0xFF3D5AFE), "action:hibernate") { vm.openTarget("action:hibernate") },
            Tool("Speed test & network", "Internet speed, servers, Wi-Fi & mobile signal, ping", Icons.Rounded.Speed, Color(0xFF00A8A8), "page:NETWORK") { vm.page = Page.NETWORK },
            Tool("File explorer", "Every file on your phone · Basic & Advanced", Icons.Rounded.SdStorage, Color(0xFF0BA5C4), "page:FILEMANAGER") { vm.page = Page.FILEMANAGER },
            Tool("Passwords & 2FA", "Locked password manager, authenticator codes, autofill", Icons.Rounded.Key, Color(0xFF6C47E0), "page:PASSWORDS") { vm.page = Page.PASSWORDS }
        ),
        "Apps" to listOf(
            Tool("App extractor", "Backup any installed app to APK / APKS", Icons.Rounded.Android, Color(0xFF5B6CFF), "tab:APPS") { vm.tab = Tab.APPS },
            Tool("Batch installer", "Install many APK, APKS, XAPK files in a row", Icons.Rounded.InstallMobile, Color(0xFF3DAA5C), "action:installApk") { actions.installApk() }
        ),
        "Links & data" to listOf(
            Tool("Chrome bookmarks", "Bring all your bookmarks into LinkBin", Icons.Rounded.Bookmarks, Color(0xFFF76B15), "page:CHROME") { actions.chromeImport() },
            Tool("Backup & restore", "Phone backups and Google Drive", Icons.Rounded.CloudSync, Color(0xFF3D5AFE), "page:BACKUP") { vm.page = Page.BACKUP },
            Tool("Files & bins", "Folders for everything, upload anything, zip and unzip", Icons.Rounded.Folder, Color(0xFF0B7A75), "tab:FILES") { vm.tab = Tab.FILES },
            Tool("Import / export", "JSON, CSV and HTML bookmarks", Icons.Rounded.SwapVert, Color(0xFF00ACC1), "tab:SETTINGS") { vm.tab = Tab.SETTINGS }
        ),
        "Make it yours" to listOf(
            Tool("Themes", "${com.blacklabs.datashelf.ui.theme.ThemeEngine.count} themes in ${com.blacklabs.datashelf.ui.theme.ThemeFamilies.size} types", Icons.Rounded.Palette, Color(0xFFE91E63), "page:THEME") { vm.page = Page.THEME },
            Tool("Bottom bar", "${com.blacklabs.datashelf.ui.nav.BarKit.presets.size} ready bars or build your own", Icons.Rounded.Widgets, Color(0xFF475569), "page:NAVBAR") { vm.page = Page.NAVBAR },
            Tool("Customizations", "Icon, fonts, popups, tabs and more", Icons.Rounded.Tune, Color(0xFF00897B), "page:CUSTOMS") { vm.page = Page.CUSTOMS },
            Tool("Lock LinkBin", "PIN and fingerprint", Icons.Rounded.Lock, Color(0xFF455A64), "tab:SETTINGS") { vm.tab = Tab.SETTINGS }
        )
    )
    LazyVerticalGrid(
        GridCells.Adaptive(160.dp), Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 10.dp, bottom = padding.calculateBottomPadding()),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column {
                com.blacklabs.datashelf.ui.common.TabTitle("Tools", Modifier.fillMaxWidth())
                Text("Everything LinkBin can do, built in. Hold any tool to put it on your home screen.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
            }
        }
        sections.forEach { (title, tools) ->
            item(span = { GridItemSpan(maxLineSpan) }) { SectionTitle(title) }
            items(tools) { ToolCard(it) { t -> vm.pinAsk = com.blacklabs.datashelf.PinAsk(t.target ?: "", t.title, (t.color.value shr 32).toLong()) } }
        }
    }
}

/** Excel, Word and PDF files in LinkBin with quick create buttons. */
@Composable
fun OfficeScreen(vm: VaultViewModel, padding: PaddingValues, actions: HomeActions) {
    val ctx = LocalContext.current
    val files by vm.files.collectAsStateWithLifecycle()
    var filter by rememberSaveable { mutableStateOf("all") }
    val docs = files.filter { it.kind in setOf("sheet", "doc", "pdf") }.filter {
        when (filter) { "sheet" -> it.kind == "sheet"; "doc" -> it.kind == "doc"; "pdf" -> it.kind == "pdf"; else -> true }
    }
    val look = LocalLook.current
    LazyVerticalGrid(
        GridCells.Fixed(1), Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 10.dp, bottom = padding.calculateBottomPadding()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Column {
                com.blacklabs.datashelf.ui.common.TabTitle("Office", Modifier.fillMaxWidth())
                Text("Excel, Word and PDF, right inside LinkBin", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BigAction("New Excel", Icons.Rounded.TableChart, Color(0xFF2E9E5B), Modifier.weight(1f)) { vm.newOffice("sheet", vm.filesFolder) }
                BigAction("New Word", Icons.Rounded.Description, Color(0xFF2F6BD6), Modifier.weight(1f)) { vm.newOffice("doc", vm.filesFolder) }
                BigAction("Images → PDF", Icons.Rounded.PictureAsPdf, Color(0xFFE5484D), Modifier.weight(1f)) { actions.imagesToPdf() }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BigAction("Open file", Icons.Rounded.FolderOpen, Color(0xFF475569), Modifier.weight(1f)) { actions.openDocs() }
                BigAction("Merge PDFs", Icons.Rounded.CallMerge, Color(0xFFD6336C), Modifier.weight(1f)) { actions.mergePdfs() }
                BigAction("Upload", Icons.Rounded.UploadFile, Color(0xFF12857A), Modifier.weight(1f)) { actions.upload() }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("all" to "All", "sheet" to "Sheets", "doc" to "Documents", "pdf" to "PDFs").forEach { (k, l) ->
                    Text(
                        l, Modifier.clip(RoundedCornerShape(18.dp)).background(if (filter == k) look.accent else MaterialTheme.colorScheme.surfaceContainer)
                            .clickable { filter = k }.padding(horizontal = 14.dp, vertical = 8.dp),
                        color = if (filter == k) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface, fontSize = 13.sp
                    )
                }
            }
        }
        if (docs.isEmpty()) item {
            GlassCard(Modifier.fillMaxWidth()) {
                Text("No documents yet", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                Text("Create a sheet or document above, or open one from your phone. Files you upload appear here too.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        items(docs, key = { it.id }) { f -> DocRow(f) { vm.openFile(ctx, f) } }
    }
}

@Composable
private fun BigAction(label: String, icon: ImageVector, color: Color, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.clip(RoundedCornerShape(20.dp)).background(color.copy(alpha = 0.12f)).border(1.dp, color.copy(alpha = 0.3f), RoundedCornerShape(20.dp))
            .clickable(onClick = onClick).padding(vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(Modifier.size(42.dp).clip(CircleShape).background(color), contentAlignment = Alignment.Center) { Icon(icon, null, tint = Color.White) }
        Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 6.dp), color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun DocRow(f: FileEntity, onClick: () -> Unit) {
    val ks = KindStyle.of(f.kind)
    GlassCard(Modifier.fillMaxWidth().clickable(onClick = onClick), corner = 18.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(ks.color), contentAlignment = Alignment.Center) { Icon(ks.icon, null, tint = Color.White) }
            Column(Modifier.padding(start = 12.dp).weight(1f)) {
                Text(f.name, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurface)
                Text(ks.label + " · " + sizeText(f.size) + " · " + java.text.DateFormat.getDateInstance().format(java.util.Date(f.createdAt)), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Photos, videos and music saved in LinkBin, as a gallery. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MediaScreen(vm: VaultViewModel, padding: PaddingValues, actions: HomeActions) {
    val ctx = LocalContext.current
    val files by vm.files.collectAsStateWithLifecycle()
    var filter by rememberSaveable { mutableStateOf("all") }
    var selected by remember { mutableStateOf(setOf<Long>()) }
    val media = files.filter { it.kind in setOf("image", "video", "audio") }.filter {
        when (filter) { "image" -> it.kind == "image"; "video" -> it.kind == "video"; "audio" -> it.kind == "audio"; else -> true }
    }
    val look = LocalLook.current
    Column(Modifier.fillMaxSize().padding(top = padding.calculateTopPadding())) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                com.blacklabs.datashelf.ui.common.TabTitle("Media", Modifier.fillMaxWidth())
                Text("${files.count { it.kind == "image" }} photos · ${files.count { it.kind == "video" }} videos · ${files.count { it.kind == "audio" }} songs", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text("+ Add", Modifier.clip(RoundedCornerShape(16.dp)).background(look.accent).clickable { actions.importMedia() }.padding(horizontal = 14.dp, vertical = 8.dp), color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.SemiBold)
        }
        Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("all" to "All", "image" to "Photos", "video" to "Videos", "audio" to "Music").forEach { (k, l) ->
                Text(
                    l, Modifier.clip(RoundedCornerShape(18.dp)).background(if (filter == k) look.accent else MaterialTheme.colorScheme.surfaceContainer)
                        .clickable { filter = k; selected = emptySet() }.padding(horizontal = 14.dp, vertical = 8.dp),
                    color = if (filter == k) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface, fontSize = 13.sp
                )
            }
        }
        val gridState = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
        val edge = com.blacklabs.datashelf.ui.common.rememberEdgeSpeed()
        val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
        val latestKeys = androidx.compose.runtime.rememberUpdatedState(media.map { it.id })
        val selector = remember { com.blacklabs.datashelf.ui.common.DragSelector({ latestKeys.value }, { selected }, { s -> selected = s.filterIsInstance<Long>().toSet() }) }
        com.blacklabs.datashelf.ui.common.EdgeScroll(edge.floatValue) { sp -> gridState.scrollBy(sp) }
        var askDelete by remember { mutableStateOf(false) }
        if (selected.isNotEmpty()) {
            androidx.activity.compose.BackHandler { selected = emptySet() }
            val sel = media.filter { it.id in selected }
            com.blacklabs.datashelf.ui.common.SelectionBar(
                count = selected.size, total = media.size,
                onClose = { selected = emptySet() }, onSelectAll = { selected = media.map { it.id }.toSet() }, onSelectNone = { selected = emptySet() },
                actions = {
                    IconButton(onClick = { vm.shareFiles(ctx, sel) }) { Icon(Icons.Rounded.Share, "Share") }
                    IconButton(onClick = { askDelete = true }) { Icon(Icons.Rounded.Delete, "Delete") }
                },
                menu = { close ->
                    if (sel.size > 1 && sel.all { it.kind == "video" }) DropdownMenuItem(text = { Text("Join videos") }, onClick = { close(); vm.overlay = Overlay.VideoEdit(sel.map { it.id }); selected = emptySet() })
                    if (sel.any { it.kind == "image" }) DropdownMenuItem(text = { Text("Make a PDF") }, onClick = { close(); vm.imagesFilesToPdf(sel.filter { it.kind == "image" }); selected = emptySet() })
                    DropdownMenuItem(text = { Text("Select all photos") }, onClick = { close(); selected = media.filter { it.kind == "image" }.map { it.id }.toSet() })
                    DropdownMenuItem(text = { Text("Select all videos") }, onClick = { close(); selected = media.filter { it.kind == "video" }.map { it.id }.toSet() })
                }
            )
        }
        if (askDelete) {
            com.blacklabs.datashelf.ui.common.AlertDialog(
                onDismissRequest = { askDelete = false },
                title = { Text("Delete ${selected.size} item(s)?") },
                text = { Text("They are removed from LinkBin and cannot be recovered without a backup.") },
                confirmButton = { androidx.compose.material3.TextButton(onClick = { askDelete = false; vm.deleteFiles(media.filter { it.id in selected }); selected = emptySet() }) { Text("Delete", color = MaterialTheme.colorScheme.error) } },
                dismissButton = { androidx.compose.material3.TextButton(onClick = { askDelete = false }) { Text("Cancel") } }
            )
        }
        if (media.isEmpty()) {
            Column(Modifier.fillMaxSize().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Icon(Icons.Rounded.PhotoLibrary, null, Modifier.size(56.dp), tint = look.accent)
                Text("No media yet", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 10.dp))
                Text("Tap + Add to bring photos, videos or music into LinkBin.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else LazyVerticalGrid(
            GridCells.Adaptive(108.dp),
            Modifier.fillMaxSize().dragToSelect(
                selector, { p -> gridState.keyAt(p) as? Long }, { edge.floatValue = it },
                { haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress) }
            ),
            state = gridState,
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = padding.calculateBottomPadding()),
            horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(media, key = { it.id }) { f ->
                val sel = f.id in selected
                Box(
                    Modifier.aspectRatio(1f).clip(RoundedCornerShape(14.dp)).background(KindStyle.of(f.kind).color.copy(alpha = 0.25f))
                        .border(if (sel) 3.dp else 0.dp, look.accent, RoundedCornerShape(14.dp))
                        .clickable { if (selected.isNotEmpty()) selected = if (sel) selected - f.id else selected + f.id else vm.openFile(ctx, f) }
                ) {
                    if (f.kind != "audio") AsyncImage(File(f.path), f.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    else Column(Modifier.fillMaxSize().padding(8.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Rounded.MusicNote, null, tint = KindStyle.of("audio").color, modifier = Modifier.size(34.dp))
                        Text(f.name, fontSize = 10.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurface)
                    }
                    if (f.kind == "video") Icon(Icons.Rounded.PlayCircle, null, tint = Color.White, modifier = Modifier.align(Alignment.Center).size(34.dp))
                    if (sel) Icon(Icons.Rounded.CheckCircle, null, tint = look.accent, modifier = Modifier.align(Alignment.TopEnd).padding(4.dp))
                }
            }
            item(span = { GridItemSpan(maxLineSpan) }) { Box(Modifier.height(8.dp)) }
        }
    }
}
