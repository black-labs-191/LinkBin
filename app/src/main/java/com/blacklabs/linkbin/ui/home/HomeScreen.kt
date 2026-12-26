package com.blacklabs.linkbin.ui.home

import androidx.compose.foundation.layout.Spacer
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.FolderSpecial
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.SdStorage
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Apps
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.Description
import com.blacklabs.linkbin.ui.common.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import com.blacklabs.linkbin.ui.common.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.blacklabs.linkbin.Page
import com.blacklabs.linkbin.StatusFilter
import com.blacklabs.linkbin.Tab
import com.blacklabs.linkbin.VaultViewModel
import com.blacklabs.linkbin.ui.common.ChatMark
import com.blacklabs.linkbin.data.FileEntity
import com.blacklabs.linkbin.data.LinkEntity
import com.blacklabs.linkbin.ui.common.Favicon
import com.blacklabs.linkbin.ui.common.LogoTitle
import com.blacklabs.linkbin.ui.common.ProfileAvatar
import com.blacklabs.linkbin.ui.common.sizeText
import com.blacklabs.linkbin.ui.files.KindStyle
import com.blacklabs.linkbin.ui.theme.Cat
import com.blacklabs.linkbin.ui.theme.LocalLook
import java.io.File

/** Actions on Home that need a system picker; MainActivity owns the pickers. */
class HomeActions(
    val upload: () -> Unit,
    val installApk: () -> Unit,
    val chromeImport: () -> Unit,
    val imagesToPdf: () -> Unit,
    val editPhoto: () -> Unit,
    val editVideo: () -> Unit,
    /** Pick office files or PDFs from the phone and open them in LinkBin. */
    val openDocs: () -> Unit = {},
    val mergePdfs: () -> Unit = {},
    /** Pick photos, videos or music from the phone into LinkBin. */
    val importMedia: () -> Unit = {},
    val newFolder: () -> Unit = {}
)

private sealed interface Recent {
    val time: Long
    data class L(val link: LinkEntity) : Recent { override val time get() = link.createdAt }
    data class F(val file: FileEntity) : Recent { override val time get() = file.createdAt }
}

/** Dashboard in the LinkBin look: search, quick create, one tile for each kind of thing, tools and recents. */
@Composable
fun HomeScreen(vm: VaultViewModel, padding: PaddingValues, actions: HomeActions) {
    val ctx = LocalContext.current
    val look = LocalLook.current
    val prefs = vm.prefs
    val screen = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp
    val fontScale = androidx.compose.ui.platform.LocalDensity.current.fontScale
    var heldTile by remember { mutableStateOf<String?>(null) }
    heldTile?.let { TileActions(vm, it) { heldTile = null } }
    val links by vm.allLinks.collectAsStateWithLifecycle()
    val files by vm.files.collectAsStateWithLifecycle()
    val folders by vm.folders.collectAsStateWithLifecycle()
    var search by rememberSaveable { mutableStateOf("") }
    var scope by rememberSaveable { mutableStateOf("all") }
    com.blacklabs.linkbin.InnerBackHandler(search.isNotEmpty() || scope != "all") { search = ""; scope = "all" }
    var quick by rememberSaveable { mutableStateOf("") }
    var filterMenu by remember { mutableStateOf(false) }
    var bell by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    androidx.compose.runtime.LaunchedEffect(Unit) { vm.refreshBackups() }
    val active = links.filter { !it.archived }
    fun n(vararg k: String) = files.count { it.kind in k }
    val sections = prefs.homeSections.split(',').map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    val head = com.blacklabs.linkbin.ui.common.LocalTabHead.current
    val dayStart = System.currentTimeMillis() - 24L * 3600_000

    val voice = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val said = r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (!said.isNullOrBlank()) search = said
    }
    fun startVoice() {
        try {
            voice.launch(
                Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    .putExtra(RecognizerIntent.EXTRA_PROMPT, "Search LinkBin")
            )
        } catch (e: Exception) { vm.say("Voice search is not available on this phone") }
    }

    val q = search.trim().lowercase()
    val linkHits = if (q.isEmpty() || scope !in setOf("all", "links")) emptyList() else active.filter {
        it.title.lowercase().contains(q) || it.url.lowercase().contains(q) || it.notes.lowercase().contains(q) || it.tags.contains(q)
    }.take(6)
    val fileKinds = when (scope) { "apks" -> setOf("apk"); "docs" -> setOf("pdf", "doc", "sheet"); "media" -> setOf("image", "video", "audio"); else -> null }
    val fileHits = if (q.isEmpty() || scope == "links") emptyList() else files.filter {
        it.name.lowercase().contains(q) && (fileKinds == null || it.kind in fileKinds)
    }.take(8)

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 10.dp, bottom = padding.calculateBottomPadding()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            // Header without a search icon: the search bar directly below is
            // the one search entry point (typing filters inline, submit opens
            // matching links). The old header icon only scrolled to that bar,
            // and this header is not sticky, so it was only ever visible when
            // the bar already was.
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (!(head.header == "default" && head.title.isBlank() && head.subtitle.isBlank())) {
                    com.blacklabs.linkbin.ui.common.TabTitle("LinkBin", Modifier.weight(1f).padding(end = 8.dp))
                } else {
                    val compact = screen < 365
                    LogoTitle(Modifier.weight(1f), logo = if (compact) 44.dp else 54.dp, titleSize = if (compact) 20 else 24)
                }
                RoundIcon(
                    Icons.Rounded.Notifications, "Notifications",
                    badge = vm.clipUrl != null || com.blacklabs.linkbin.notify.Inbox.version.intValue >= 0 && com.blacklabs.linkbin.notify.Inbox.unread(ctx) > 0
                ) { vm.page = Page.INBOX }
                Spacer(Modifier.width(8.dp))
                ProfileAvatar(vm.auth.account, 42.dp) {
                    vm.page = if (vm.auth.account == null) Page.AUTH else Page.ACCOUNT
                }
            }
        }
        item {
            Box {
                HomeSearchBox(
                    search, { search = it },
                    onSubmit = { if (scope == "links" || scope == "all") { vm.clearFilters(); vm.setText(search); if (fileHits.isEmpty()) vm.tab = Tab.VAULT } },
                    onMic = { startVoice() }, onFilter = { filterMenu = true },
                    hint = when (scope) { "links" -> "Search your links…"; "apks" -> "Search APKs…"; "docs" -> "Search documents…"; "media" -> "Search photos & videos…"; else -> "Search files, links, APKs, docs…" }
                )
                DropdownMenu(expanded = filterMenu, onDismissRequest = { filterMenu = false }, modifier = Modifier.align(Alignment.TopEnd)) {
                    listOf("all" to "Everything", "links" to "Links only", "docs" to "Documents & sheets", "media" to "Photos, videos & music", "apks" to "APKs").forEach { (k, l) ->
                        DropdownMenuItem(text = { Text((if (scope == k) "✓  " else "    ") + l) }, onClick = { scope = k; filterMenu = false })
                    }
                }
            }
        }
        if (q.isNotEmpty()) {
            item {
                GlassCard(Modifier.fillMaxWidth(), corner = 20.dp) {
                    Text(
                        if (linkHits.isEmpty() && fileHits.isEmpty()) "Nothing found for \"$search\"" else "Results",
                        fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface
                    )
                    linkHits.forEach { l -> LinkRow(l) { vm.openLink(ctx, l) } }
                    fileHits.forEach { f -> FileRow(f) { vm.openFile(ctx, f) } }
                    if (linkHits.isNotEmpty()) {
                        TextButton(onClick = { vm.clearFilters(); vm.setText(search); vm.tab = Tab.VAULT }) { Text("See all matching links") }
                    }
                }
            }
        }
        for (sec in sections) when (sec) {
        "chips" -> item {
            HomeChips(
                listOf(
                    ChipData("All (${active.size + files.size})", null) { vm.filesKinds = emptySet(); vm.filesFolder = null; vm.tab = Tab.FILES },
                    ChipData("Web Links (${active.size})", look.cat(Cat.LINKS)) { vm.clearFilters(); vm.tab = Tab.VAULT },
                    ChipData("PDFs & Docs (${n("pdf", "doc")})", look.cat(Cat.DOCS)) { vm.openKinds("pdf", "doc") },
                    ChipData("Excel & Word (${n("sheet") + files.count { it.kind == "doc" && it.name.endsWith(".docx", true) }})", look.cat(Cat.SHEETS)) { vm.tab = Tab.OFFICE },
                    ChipData("Media (${n("image", "video", "audio")})", look.cat(Cat.MEDIA)) { vm.tab = Tab.MEDIA },
                    ChipData("APKs (${n("apk")})", look.cat(Cat.APPS)) { vm.tab = Tab.APPS },
                    ChipData("Bins (${folders.size})", null) { vm.tab = Tab.COLLECTIONS },
                    ChipData("Favorites (${active.count { it.favorite }})", null) { vm.clearFilters(); vm.setStatus(StatusFilter.FAVORITES); vm.tab = Tab.VAULT },
                    ChipData("Tags", null) { vm.tab = Tab.TAGS }
                ), selected = 0
            )
        }
        "quick" -> item {
            QuickCreateCard(
                quick, { quick = it },
                onSubmit = { vm.quickInput(quick); quick = "" },
                onAttach = actions.upload,
                actions = listOf(
                    QuickAction("Link", look.cat(Cat.LINKS)) { if (quick.isNotBlank()) { vm.quickInput(quick); quick = "" } else vm.openEditor(null) },
                    QuickAction("New Excel", look.cat(Cat.SHEETS)) { vm.newOffice("sheet") },
                    QuickAction("New Doc", look.cat(Cat.DOCS)) { vm.newOffice("doc") },
                    QuickAction("Upload File", look.cat(Cat.MEDIA)) { actions.upload() },
                    QuickAction("Install APK", look.cat(Cat.APPS)) { actions.installApk() },
                    QuickAction("Chrome Bookmarks", look.cat(Cat.BACKUP)) { actions.chromeImport() },
                    QuickAction("Images → PDF", look.cat(Cat.DOCS)) { actions.imagesToPdf() }
                )
            )
        }
        "tiles" -> {
            val recentImages = files.filter { it.kind == "image" }.take(4)
            val recentFav = active.sortedByDescending { it.createdAt }.take(3)
            val apkCount = n("apk")
            val backups = vm.localBackups.size
            val tileKeys = HomeTiles.keys(prefs)
            val tileCols = (prefs.custom("home.tileCols", if (screen >= 670) "3" else "2").toIntOrNull() ?: 2).coerceIn(1, ((screen - 24) / (144 * fontScale.coerceAtLeast(1f))).toInt().coerceIn(1, 3))
            val tileH = (when (prefs.custom("home.tileSize", "m")) { "s" -> 96.dp; "l" -> 156.dp; else -> 126.dp }) * fontScale.coerceAtLeast(1f)
            @Composable
            fun Tile(key: String, m: Modifier) {
                val ts = preferredStyle(prefs, "tile.$key")
                androidx.compose.runtime.CompositionLocalProvider(LocalTileHold provides { heldTile = key }) {
                    when (key) {
                        "links" -> CategoryTile(Cat.LINKS, "Web Links", "${active.size} saved · Import Chrome bookmarks",
                            badge = active.count { it.createdAt > dayStart }.takeIf { it > 0 }?.let { "+$it today" } ?: "Active",
                            modifier = m, tileStyle = ts, onClick = { vm.clearFilters(); vm.tab = Tab.VAULT }, height = tileH) {
                            Row(Modifier.align(Alignment.CenterEnd).offset(y = (-6).dp)) {
                                recentFav.forEachIndexed { i, l ->
                                    Box(Modifier.offset(x = (-8 * i).dp).clip(CircleShape).background(Color.White).padding(2.dp)) { Favicon(l.faviconUrl, l.domain, 20.dp) }
                                }
                            }
                        }
                        "docs" -> CategoryTile(Cat.DOCS, "PDFs & Docs", "${n("pdf", "doc")} docs · Built-in PDF reader & editor", null, m, ts, onClick = { vm.openKinds("pdf", "doc") }, height = tileH)
                        "sheets" -> CategoryTile(Cat.SHEETS, "Excel & Word", "${n("sheet")} sheets · Full Excel editor & creation", null, m, ts, onClick = { vm.tab = Tab.OFFICE }, height = tileH) {
                            MiniGrid(look.cat(Cat.SHEETS), Modifier.align(Alignment.TopEnd).padding(top = 4.dp).size(64.dp, 30.dp).clip(RoundedCornerShape(5.dp)))
                        }
                        "media" -> CategoryTile(Cat.MEDIA, "Photos & Videos", "${n("image", "video", "audio")} items · Photo & video editor", null, m, ts, onClick = { vm.tab = Tab.MEDIA }, height = tileH) {
                            Row(Modifier.align(Alignment.TopEnd), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                recentImages.take(3).forEach { f ->
                                    AsyncImage(File(f.path), null, contentScale = ContentScale.Crop, modifier = Modifier.size(24.dp).clip(RoundedCornerShape(6.dp)).border(1.dp, Color.White, RoundedCornerShape(6.dp)))
                                }
                            }
                        }
                        "apps" -> CategoryTile(Cat.APPS, "APKs & Apps", "$apkCount saved · Extract, backup & batch install", null, m, ts, onClick = { vm.tab = Tab.APPS }, height = tileH)
                        "backup" -> CategoryTile(Cat.BACKUP, "Backup & Restore", "$backups backups · Phone & Google Drive", null, m, ts, onClick = { vm.page = Page.BACKUP }, height = tileH)
                        "chat" -> CategoryTile(Cat.LINKS, "LinkSouls", "Chat by Soul ID, no phone number", null, m, ts, onClick = { vm.page = Page.CHATS }, height = tileH,
                            artwork = { ChatMark(Modifier.size(56.dp, if (tileH < 110.dp) 34.dp else 50.dp)) })
                        "services" -> CategoryTile(Cat.APPS, "Apps & services", "Canva, Gemini, YouTube…", null, m, ts, onClick = { vm.page = Page.SERVICES }, icon = Icons.Rounded.Apps, height = tileH)
                        "cleaner" -> CategoryTile(Cat.SHEETS, "Cleaner", "Hibernate apps, clear cache", null, m, ts, onClick = { vm.page = Page.CLEANER }, icon = Icons.Rounded.CleaningServices, height = tileH)
                        "explorer" -> CategoryTile(Cat.MEDIA, "File explorer", "Every file on your phone", null, m, ts, onClick = { vm.page = Page.FILEMANAGER }, icon = Icons.Rounded.SdStorage, height = tileH)
                        "passwords" -> CategoryTile(Cat.BACKUP, "Passwords", "Passwords & 2FA codes", null, m, ts, onClick = { vm.page = Page.PASSWORDS }, icon = Icons.Rounded.Key, height = tileH)
                        "bins" -> CategoryTile(Cat.SHEETS, "Bins", "${folders.size} folders", null, m, ts, onClick = { vm.tab = Tab.COLLECTIONS }, icon = Icons.Rounded.FolderSpecial, height = tileH)
                        "browser" -> CategoryTile(Cat.LINKS, "Browser", "Mobile & desktop sites", null, m, ts, onClick = { vm.openWeb("https://www.google.com") }, icon = Icons.Rounded.Public, height = tileH)
                        "clone", "links" -> CategoryTile(Cat.APPS, "AppClone", "Clone apps · microG Google sign-in", null, m, ts, onClick = { vm.tab = Tab.CLONE }, icon = Icons.Rounded.ContentCopy, height = tileH)
                        "speed" -> CategoryTile(Cat.APPS, "Speed test", "Internet speed, Wi-Fi & mobile signal", null, m, ts, onClick = { vm.page = Page.NETWORK }, icon = Icons.Rounded.Speed, height = tileH)
                        "files" -> AllFilesTile(
                            total = n("pdf", "doc", "sheet", "image", "video", "audio"),
                            counts = listOf(n("pdf"), n("doc"), n("sheet"), n("image"), n("video"), n("audio")),
                            recent = recentImages.map { File(it.path) }, modifier = m, tileStyle = ts,
                            onOpenAll = { vm.openKinds("pdf", "doc", "sheet", "image", "video", "audio") },
                            onOpen = { i ->
                                when (i) {
                                    0 -> vm.openKinds("pdf"); 1 -> vm.openKinds("doc"); 2 -> vm.openKinds("sheet")
                                    3 -> vm.openKinds("image"); 4 -> vm.openKinds("video"); else -> vm.openKinds("audio")
                                }
                            }
                        )
                    }
                }
            }
            // "My files" always takes a whole row; the rest fill rows of tileCols
            val rows = mutableListOf<List<String>>(); var cur = mutableListOf<String>()
            tileKeys.forEach { k ->
                if (k in HomeTiles.wide) { if (cur.isNotEmpty()) { rows += cur; cur = mutableListOf() }; rows += listOf(k) }
                else { cur += k; if (cur.size == tileCols) { rows += cur; cur = mutableListOf() } }
            }
            if (cur.isNotEmpty()) rows += cur
            rows.forEachIndexed { ri, row ->
                if (row.size == 1 && row[0] in HomeTiles.wide) { item(key = "tilerow$ri") { Tile(row[0], Modifier.fillMaxWidth()) }; return@forEachIndexed }
                item(key = "tilerow$ri") {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        row.forEach { k -> Tile(k, Modifier.weight(1f)) }
                        repeat(tileCols - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
        "pinned" -> item { PinnedSection(vm) { vm.page = Page.HOMEPAGE } }
        "greeting" -> item { GreetingSection(vm) }
        "services" -> item { ServicesStrip(vm) }
        "favorites" -> item { FavoritesStrip(vm) }
        "tools" -> {
            item { SectionTitle("Tools", "All tools") { vm.tab = Tab.TOOLS } }
            item {
                ToolsStrip(
                    listOf(
                        ToolItem("Excel editor", Icons.Rounded.TableChart, Color(0xFF2E9E5B)) { vm.newOffice("sheet") },
                        ToolItem("Word editor", Icons.Rounded.Description, Color(0xFF2F6BD6)) { vm.newOffice("doc") },
                        ToolItem("Photo editor", Icons.Rounded.AutoFixHigh, Color(0xFFF2A60D)) { actions.editPhoto() },
                        ToolItem("Video editor", Icons.Rounded.Movie, Color(0xFFD6336C)) { actions.editVideo() },
                        ToolItem("Images to PDF", Icons.Rounded.PictureAsPdf, Color(0xFFE5484D)) { actions.imagesToPdf() },
                        ToolItem("App extractor", Icons.Rounded.Android, Color(0xFF5B6CFF)) { vm.tab = Tab.APPS },
                        ToolItem("Batch install", Icons.Rounded.InstallMobile, Color(0xFF3DAA5C)) { actions.installApk() },
                        ToolItem("Chrome import", Icons.Rounded.Bookmarks, Color(0xFFF76B15)) { actions.chromeImport() },
                        ToolItem("Music", Icons.Rounded.MusicNote, Color(0xFF8259DC)) { vm.tab = Tab.MEDIA },
                        ToolItem("Themes", Icons.Rounded.Palette, Color(0xFF12857A)) { vm.page = Page.THEME },
                        ToolItem("Bottom bar", Icons.Rounded.Brush, Color(0xFF475569)) { vm.page = Page.NAVBAR }
                    )
                )
            }
        }
        "recent" -> {
            val recent: List<Recent> = (active.map { Recent.L(it) } + files.map { Recent.F(it) })
                .sortedByDescending { it.time }.take(prefs.recentCount.coerceIn(1, 20))
            if (recent.isNotEmpty()) {
                item { SectionTitle("Recently added", "Files") { vm.filesKinds = emptySet(); vm.filesFolder = null; vm.tab = Tab.FILES } }
                items(recent, key = { r -> when (r) { is Recent.L -> "l" + r.link.id; is Recent.F -> "f" + r.file.id } }) { r ->
                    GlassCard(Modifier.fillMaxWidth(), corner = 18.dp) {
                        when (r) {
                            is Recent.L -> LinkRow(r.link, padded = false) { vm.openLink(ctx, r.link) }
                            is Recent.F -> FileRow(r.file, padded = false) { vm.openFile(ctx, r.file) }
                        }
                    }
                }
            } else {
                item {
                    GlassCard(Modifier.fillMaxWidth()) {
                        Text("Your bin is empty", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                        Text(
                            "Paste a link above, tap the basket + below, or share a link from any app to LinkBin. You can also import your Chrome bookmarks.",
                            fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            }
        }
        }
        item {
            val bytes = files.sumOf { it.size }
            Text(
                "${files.size} files · ${sizeText(bytes)} · ${folders.size} bins · ${active.size} links",
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth().padding(top = 2.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }
    }

    if (bell) {
        AlertDialog(
            onDismissRequest = { bell = false },
            title = { Text("Notifications") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val clip = vm.clipUrl
                    if (clip != null) {
                        Text("A copied link is ready to save:\n$clip", fontSize = 14.sp)
                        TextButton(onClick = { vm.saveClip(); bell = false }) { Text("Save copied link") }
                    }
                    val last = prefs.lastAutoBackup
                    Text(
                        if (last > 0) "Last backup on this phone: " + java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT).format(java.util.Date(last))
                        else "No backup yet. Open Backup & Restore to make one.", fontSize = 14.sp
                    )
                    val pending = links.count { it.metaStatus == 0 }
                    if (pending > 0) Text("$pending link(s) are still waiting for their title and icon.", fontSize = 14.sp)
                    Text("Tip: long-press empty space to change the background. Settings → Bottom bar lets you pick a different bar.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = { TextButton(onClick = { bell = false }) { Text("Close") } }
        )
    }
}

@Composable
private fun LinkRow(l: LinkEntity, padded: Boolean = true, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(vertical = if (padded) 8.dp else 0.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Favicon(l.faviconUrl, l.domain, 34.dp)
        Column(Modifier.padding(start = 12.dp).weight(1f)) {
            Text(l.displayTitle(), maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface)
            Text(l.domain.ifBlank { l.url }, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun FileRow(f: FileEntity, padded: Boolean = true, onClick: () -> Unit) {
    val ks = KindStyle.of(f.kind)
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(vertical = if (padded) 8.dp else 0.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (f.kind == "image") {
            AsyncImage(File(f.path), null, contentScale = ContentScale.Crop, modifier = Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)))
        } else {
            Box(Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(ks.color), contentAlignment = Alignment.Center) {
                Icon(ks.icon, null, tint = Color.White, modifier = Modifier.size(20.dp))
            }
        }
        Column(Modifier.padding(start = 12.dp).weight(1f)) {
            Text(f.name, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface)
            Text(ks.label + " · " + sizeText(f.size), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
    }
}
