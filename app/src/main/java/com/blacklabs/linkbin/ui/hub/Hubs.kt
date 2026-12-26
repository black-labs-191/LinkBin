package com.blacklabs.linkbin.ui.hub

import com.blacklabs.linkbin.ui.common.ToolPill
import com.blacklabs.linkbin.ui.common.AlertDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Handyman
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Search
import com.blacklabs.linkbin.ui.common.FeatureBanner
import androidx.compose.material3.IconButton
import com.blacklabs.linkbin.ui.common.keyAt
import com.blacklabs.linkbin.ui.common.dragToSelect
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.SdStorage
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Share
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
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
import com.blacklabs.linkbin.ui.common.Icon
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.blacklabs.linkbin.Overlay
import com.blacklabs.linkbin.R
import com.blacklabs.linkbin.Page
import com.blacklabs.linkbin.Tab
import com.blacklabs.linkbin.VaultViewModel
import com.blacklabs.linkbin.ui.common.ChatMark
import com.blacklabs.linkbin.data.FileEntity
import com.blacklabs.linkbin.ui.common.sizeText
import com.blacklabs.linkbin.ui.files.KindStyle
import com.blacklabs.linkbin.ui.home.GlassCard
import com.blacklabs.linkbin.ui.home.HomeActions
import com.blacklabs.linkbin.ui.home.SectionTitle
import com.blacklabs.linkbin.ui.theme.LocalLook
import com.blacklabs.linkbin.ui.theme.mix
import java.io.File

private class Tool(val title: String, val about: String, val icon: ImageVector, val color: Color, val target: String? = null, val onClick: () -> Unit)

@Composable
private fun ToolCard(t: Tool, favorite: Boolean, toggle: () -> Unit, onPin: (Tool) -> Unit) {
    GlassCard(Modifier.fillMaxWidth().combinedClickable(onClick = t.onClick, onLongClick = { if (t.target != null) onPin(t) }), corner = 24.dp) {
        Box(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp))
            .background(Brush.horizontalGradient(listOf(mix(t.color, Color.White, 0.35f), t.color, Color.Transparent))))
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            if (t.target == "page:CHATS") ChatMark(Modifier.size(58.dp, 50.dp))
            else if (t.target == "page:WALLPAPERS") Image(
                painterResource(R.drawable.ic_wallpapers), "Wallpapers logo",
                Modifier.size(52.dp).clip(RoundedCornerShape(17.dp))
            )
            else ToolIconTile(t.icon, t.color, 52.dp)
            Box(
                Modifier.size(36.dp).clip(CircleShape)
                    .background(if (favorite) Color(0xFFF2B705).copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceContainerHigh)
                    .clickable(onClick = toggle),
                contentAlignment = Alignment.Center
            ) {
                Icon(if (favorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                    if (favorite) "Remove ${t.title} from favorites" else "Favorite ${t.title}",
                    tint = if (favorite) Color(0xFFF2B705) else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp))
            }
        }
        Text(t.title, fontWeight = FontWeight.ExtraBold, fontSize = 15.5.sp, modifier = Modifier.padding(top = 11.dp), color = MaterialTheme.colorScheme.onSurface, maxLines = 2)
        Text(t.about, fontSize = 12.sp, lineHeight = 15.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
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
            Tool("Gemini", "Google's AI chat, inside LinkBin", Icons.Rounded.AutoAwesome, Color(0xFF4F7CFF), "web:https://gemini.google.com") { vm.openService(com.blacklabs.linkbin.services.ServiceCatalog.all.first { it.name == "Gemini" }) },
            Tool("ChatGPT", "OpenAI's chat, inside LinkBin", Icons.Rounded.ChatBubble, Color(0xFF10A37F), "web:https://chatgpt.com") { vm.openWeb("https://chatgpt.com", title = "ChatGPT") },
            Tool("Claude", "Anthropic's AI, inside LinkBin", Icons.Rounded.Psychology, Color(0xFFD97757), "web:https://claude.ai") { vm.openWeb("https://claude.ai", title = "Claude") },
            Tool("YouTube", "Watch inside LinkBin", Icons.Rounded.SmartDisplay, Color(0xFFFF0000), "web:https://m.youtube.com") { vm.openService(com.blacklabs.linkbin.services.ServiceCatalog.all.first { it.name == "YouTube" }) },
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
        "Sharing & utilities" to listOf(
            Tool("LinkShare", "Zapya-class fast sharing — Wi-Fi Direct, hotspot, browser link", Icons.Rounded.Bolt, Color(0xFF0B7A75), "page:LINKSHARE") { vm.page = Page.LINKSHARE },
            Tool("LinkKeys keyboard", "Full keyboard — 1000+ themes, languages, emoji, clipboard, vault fill", Icons.Rounded.Keyboard, Color(0xFF3949AB), "page:LINKKEYS") { vm.page = Page.LINKKEYS },
            Tool("Wallpapers", "Unlimited home & lock wallpapers · auto-change", Icons.Rounded.Wallpaper, Color(0xFF6C47E0), "page:WALLPAPERS") { vm.page = Page.WALLPAPERS },
            Tool("LinkSolution", "95 utilities — compass, ruler, QR, converters, health, measure and more", Icons.Rounded.Handyman, Color(0xFFF2762E), "page:LINKSOLUTION") { vm.page = Page.LINKSOLUTION }
        ),
        "LinkSouls & phone care" to listOf(
            Tool("LinkSouls", "Chat with other LinkBin users by Soul ID — links, files, groups and channels", Icons.Rounded.Forum, Color(0xFF0B7A75), "page:CHATS") { vm.page = Page.CHATS },
            Tool("Cleaner & hibernator", "Stop background apps and clear their cache, one tap", Icons.Rounded.CleaningServices, Color(0xFF2E9E5B), "page:CLEANER") { vm.page = Page.CLEANER },
            Tool("Hibernate my list", "Stops the apps in your saved list right away", Icons.Rounded.Bedtime, Color(0xFF3D5AFE), "action:hibernate") { vm.openTarget("action:hibernate") },
            Tool("Speed test & network", "Internet speed, servers, Wi-Fi & mobile signal, ping", Icons.Rounded.Speed, Color(0xFF00A8A8), "page:NETWORK") { vm.page = Page.NETWORK },
            Tool("File explorer", "Every file on your phone · Basic & Advanced", Icons.Rounded.SdStorage, Color(0xFF0BA5C4), "page:FILEMANAGER") { vm.page = Page.FILEMANAGER },
            Tool("Passwords & 2FA", "Locked password manager, authenticator codes, autofill", Icons.Rounded.Key, Color(0xFF6C47E0), "page:PASSWORDS") { vm.page = Page.PASSWORDS }
        ),
        "Apps" to listOf(
            Tool("AppClone", "Clone apps with microG Google sign-in, unlimited copies", Icons.Rounded.ContentCopy, Color(0xFF7B2FF7), "tab:CLONE") { vm.tab = Tab.CLONE },
            Tool("App extractor", "Backup any installed app to APK / APKS", Icons.Rounded.Android, Color(0xFF5B6CFF), "tab:APPS") { vm.tab = Tab.APPS },
            Tool("Batch installer", "Install many APK, APKS, XAPK files in a row", Icons.Rounded.InstallMobile, Color(0xFF3DAA5C), "action:installApk") { actions.installApk() }
        ),
        "Links & data" to listOf(
            Tool("Chrome bookmarks", "Bring all your bookmarks into LinkBin", Icons.Rounded.Bookmarks, Color(0xFFF76B15), "page:CHROME") { actions.chromeImport() },
            Tool("Backup & restore", "Phone backups and Google Drive", Icons.Rounded.CloudSync, Color(0xFF3D5AFE), "page:BACKUP") { vm.page = Page.BACKUP },
            Tool("Files & bins", "Folders for everything, upload anything, zip and unzip", Icons.Rounded.Folder, Color(0xFF0B7A75), "tab:FILES") { vm.tab = Tab.FILES },
            Tool("Import / export", "JSON, CSV and HTML bookmarks", Icons.Rounded.SwapVert, Color(0xFF00ACC1), "action:transfer") { vm.pendingAction = "transfer" }
        ),
        "Make it yours" to listOf(
            Tool("Themes", "Browse styles · 20 colours per style", Icons.Rounded.Palette, Color(0xFFE91E63), "page:THEME") { vm.page = Page.THEME },
            Tool("Bottom bar", "${com.blacklabs.linkbin.ui.nav.BarKit.presets.size} ready bars or build your own", Icons.Rounded.Widgets, Color(0xFF475569), "page:NAVBAR") { vm.page = Page.NAVBAR },
            Tool("Customizations", "Icon, fonts, popups, tabs and more", Icons.Rounded.Tune, Color(0xFF00897B), "page:CUSTOMS") { vm.page = Page.CUSTOMS },
            Tool("Lock LinkBin", "PIN and fingerprint", Icons.Rounded.Lock, Color(0xFF455A64), "action:security") { vm.pendingAction = "security" }
        )
    )
    var query by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf("All") }
    com.blacklabs.linkbin.InnerBackHandler(query.isNotEmpty() || category != "All") { query = ""; category = "All" }
    val prefs = vm.prefs
    val favorites = prefs.custom("tools.stars", "").split('|').filter(String::isNotBlank).toSet()
    val layout = prefs.custom("tools.layout", "Grid")
    val visible = sections.mapNotNull { (name, tools) ->
        val matches = tools.filter { tool ->
            (category == "All" || category == name || category == "Favorites" && tool.title in favorites) &&
                "${tool.title} ${tool.about} $name".contains(query.trim(), ignoreCase = true)
        }
        if (matches.isEmpty()) null else name to matches
    }
    val count = visible.sumOf { it.second.size }
    LazyVerticalGrid(
        if (layout == "List") GridCells.Fixed(1) else GridCells.Adaptive(154.dp), Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 10.dp, bottom = padding.calculateBottomPadding()),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                com.blacklabs.linkbin.ui.common.TabTitle("Tools", Modifier.fillMaxWidth())
                ToolHero(Icons.Rounded.Widgets, "$count tools", "${favorites.size} favorites · Hold a tool to create a shortcut", Color(0xFF0B7A75))
                ToolSearch(query, { query = it }, "Search tools and features") {
                    TextButton({ prefs.saveCustom("tools.layout", if (layout == "Grid") "List" else "Grid") }) {
                        Text(if (layout == "Grid") "List" else "Grid")
                    }
                }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    (listOf("All", "Favorites") + sections.map { it.first }).forEach { name ->
                        ToolPill(category == name, { category = name }, label = { Text(name) })
                    }
                }
                if (count == 0) ToolEmpty(
                    Icons.Rounded.Search, "No tools here yet",
                    if (category == "Favorites" && favorites.isEmpty()) "Star a tool and it will live here for quick access." else "Try another search or category.",
                    Color(0xFF0B7A75)
                ) { TextButton({ query = ""; category = "All" }) { Text("Show all tools") } }
            }
        }
        visible.forEach { (title, tools) ->
            item(span = { GridItemSpan(maxLineSpan) }) { ToolSection(title, "${tools.size} tools") }
            items(tools, key = { it.title }) { tool ->
                val starred = tool.title in favorites
                ToolCard(tool, starred, {
                    prefs.saveCustom("tools.stars", (if (starred) favorites - tool.title else favorites + tool.title).joinToString("|"))
                }) { t -> vm.pinAsk = com.blacklabs.linkbin.PinAsk(t.target ?: "", t.title, (t.color.value shr 32).toLong()) }
            }
        }
    }
}

@Composable
private fun LibraryOrder(value: String, change: (String) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("Newest", "Largest", "Name", "Oldest").forEach { option ->
            ToolPill(value == option, { change(option) }, label = { Text(option) })
        }
    }
}

private fun List<FileEntity>.ordered(order: String) = when (order) {
    "Name" -> sortedBy { it.name.lowercase() }
    "Largest" -> sortedByDescending { it.size }
    "Oldest" -> sortedBy { it.createdAt }
    else -> sortedByDescending { it.createdAt }
}

/** Excel, Word and PDF files in LinkBin with quick create buttons. */
@Composable
fun OfficeScreen(vm: VaultViewModel, padding: PaddingValues, actions: HomeActions) {
    val ctx = LocalContext.current
    val files by vm.files.collectAsStateWithLifecycle()
    var filter by rememberSaveable { mutableStateOf("all") }
    var fileQuery by rememberSaveable { mutableStateOf("") }
    com.blacklabs.linkbin.InnerBackHandler(filter != "all" || fileQuery.isNotEmpty()) { filter = "all"; fileQuery = "" }
    val order = vm.prefs.custom("office.sort", "Newest")
    val docs = remember(files, filter, order, fileQuery) {
        files.filter { it.name.contains(fileQuery.trim(), true) && it.kind in setOf("sheet", "doc", "pdf") && (filter == "all" || it.kind == filter) }.ordered(order)
    }
    val look = LocalLook.current
    LazyVerticalGrid(
        GridCells.Fixed(1), Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 10.dp, bottom = padding.calculateBottomPadding()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Column {
                com.blacklabs.linkbin.ui.common.TabTitle("Office", Modifier.fillMaxWidth())
                ToolHero(Icons.Rounded.Description, "${docs.size} documents", sizeText(docs.sumOf { it.size }) + " · Excel, Word and PDF", Color(0xFF3858B4))
                ToolSearch(fileQuery, { fileQuery = it }, "Find a document", Modifier.padding(top = 10.dp))
                LibraryOrder(order) { vm.prefs.saveCustom("office.sort", it) }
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
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
            ToolEmpty(Icons.Rounded.Description, "No documents yet",
                "Create a sheet or document above, or open one from your phone. Files you upload appear here too.", Color(0xFF3858B4))
        }
        items(docs, key = { it.id }) { f -> DocRow(f) { vm.openFile(ctx, f) } }
    }
}

@Composable
private fun BigAction(label: String, icon: ImageVector, color: Color, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.clip(RoundedCornerShape(22.dp))
            .background(Brush.linearGradient(listOf(color.copy(alpha = 0.20f), MaterialTheme.colorScheme.surfaceContainer)))
            .border(1.dp, color.copy(alpha = 0.35f), RoundedCornerShape(22.dp))
            .clickable(onClick = onClick).padding(vertical = 14.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        ToolIconTile(icon, color, 46.dp)
        Text(label, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 7.dp), color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
    }
}

@Composable
private fun DocRow(f: FileEntity, onClick: () -> Unit) {
    val ks = KindStyle.of(f.kind)
    ToolCard(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ToolIconTile(ks.icon, ks.color, 46.dp)
            Column(Modifier.padding(start = 12.dp).weight(1f)) {
                Text(f.name, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurface)
                Text(ks.label + " · " + sizeText(f.size) + " · " + java.text.DateFormat.getDateInstance().format(java.util.Date(f.createdAt)), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Box(Modifier.clip(RoundedCornerShape(50)).background(ks.color.copy(alpha = 0.14f)).padding(horizontal = 9.dp, vertical = 3.dp)) {
                Text(ks.label, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = ks.color)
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
    var fileQuery by rememberSaveable { mutableStateOf("") }
    com.blacklabs.linkbin.InnerBackHandler(selected.isNotEmpty()) { selected = emptySet() }
    com.blacklabs.linkbin.InnerBackHandler(selected.isEmpty() && (filter != "all" || fileQuery.isNotEmpty())) { filter = "all"; fileQuery = "" }
    val order = vm.prefs.custom("media.sort", "Newest")
    val media = remember(files, filter, order, fileQuery) {
        files.filter { it.name.contains(fileQuery.trim(), true) && it.kind in setOf("image", "video", "audio") && (filter == "all" || it.kind == filter) }.ordered(order)
    }
    val look = LocalLook.current
    Column(Modifier.fillMaxSize().padding(top = padding.calculateTopPadding())) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                com.blacklabs.linkbin.ui.common.TabTitle("Media", Modifier.fillMaxWidth())
                Text("${files.count { it.kind == "image" }} photos · ${files.count { it.kind == "video" }} videos · ${files.count { it.kind == "audio" }} songs", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text("+ Add", Modifier.clip(RoundedCornerShape(16.dp)).background(look.accent).clickable { actions.importMedia() }.padding(horizontal = 14.dp, vertical = 8.dp), color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.SemiBold)
        }
        Row(Modifier.padding(horizontal = 16.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("all" to "All", "image" to "Photos", "video" to "Videos", "audio" to "Music").forEach { (k, l) ->
                Text(
                    l, Modifier.clip(RoundedCornerShape(18.dp)).background(if (filter == k) look.accent else MaterialTheme.colorScheme.surfaceContainer)
                        .clickable { filter = k; selected = emptySet() }.padding(horizontal = 14.dp, vertical = 8.dp),
                    color = if (filter == k) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface, fontSize = 13.sp
                )
            }
        }
        Column(Modifier.padding(horizontal = 16.dp)) {
            ToolSearch(fileQuery, { fileQuery = it }, "Find photos, videos or music")
            LibraryOrder(order) { vm.prefs.saveCustom("media.sort", it) }
        }
        val gridState = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
        val edge = com.blacklabs.linkbin.ui.common.rememberEdgeSpeed()
        val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
        val latestKeys = androidx.compose.runtime.rememberUpdatedState(media.map { it.id })
        val selector = remember { com.blacklabs.linkbin.ui.common.DragSelector({ latestKeys.value }, { selected }, { s -> selected = s.filterIsInstance<Long>().toSet() }) }
        com.blacklabs.linkbin.ui.common.EdgeScroll(edge.floatValue) { sp -> gridState.scrollBy(sp) }
        var askDelete by remember { mutableStateOf(false) }
        if (selected.isNotEmpty()) {
            com.blacklabs.linkbin.InnerBackHandler { selected = emptySet() }
            val sel = media.filter { it.id in selected }
            com.blacklabs.linkbin.ui.common.SelectionBar(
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
            com.blacklabs.linkbin.ui.common.AlertDialog(
                onDismissRequest = { askDelete = false },
                title = { Text("Delete ${selected.size} item(s)?") },
                text = { Text("They are removed from LinkBin and cannot be recovered without a backup.") },
                confirmButton = { androidx.compose.material3.TextButton(onClick = { askDelete = false; vm.deleteFiles(media.filter { it.id in selected }); selected = emptySet() }) { Text("Delete", color = MaterialTheme.colorScheme.error) } },
                dismissButton = { androidx.compose.material3.TextButton(onClick = { askDelete = false }) { Text("Cancel") } }
            )
        }
        if (media.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
                ToolEmpty(Icons.Rounded.PhotoLibrary, "No media yet",
                    "Tap + Add to bring photos, videos or music into LinkBin.", look.accent)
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
                    Modifier.aspectRatio(1f).clip(RoundedCornerShape(18.dp)).background(KindStyle.of(f.kind).color.copy(alpha = 0.25f))
                        .border(if (sel) 3.dp else 0.dp, look.accent, RoundedCornerShape(18.dp))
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
