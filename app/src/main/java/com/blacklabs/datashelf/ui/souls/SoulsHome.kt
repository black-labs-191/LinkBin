package com.blacklabs.datashelf.ui.souls

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MarkChatRead
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import com.blacklabs.datashelf.ui.common.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.blacklabs.datashelf.Page
import com.blacklabs.datashelf.VaultViewModel
import com.blacklabs.datashelf.chat.ChatRepo
import com.blacklabs.datashelf.souls.Soul
import com.blacklabs.datashelf.souls.SoulChat
import com.blacklabs.datashelf.souls.SoulsLocal
import com.blacklabs.datashelf.souls.SoulsRepo

/** LinkSouls screens opened above the app (a chat, a profile, settings…), or the chat list when opened from a shortcut. */
@Composable
fun SoulsPage(vm: VaultViewModel) {
    val ctx = LocalContext.current
    val local = remember(vm) { SoulsLocal(vm.prefs) }
    var active by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("Chats") }
    val startedEmpty = remember { SoulsNav.stack.isEmpty() }
    val stack = SoulsNav.stack
    LaunchedEffect(stack.isEmpty()) { if (stack.isEmpty() && !startedEmpty) vm.page = null }
    BackHandler { if (!SoulsNav.pop()) vm.page = null }
    SoulsTheme(vm, background = true) {
        Surface(Modifier.fillMaxSize(), color = if (vm.prefs.custom("souls.theme", "suite3") == "app") MaterialTheme.colorScheme.background else Color.Transparent) {
            if (local.lockAll && !SoulsState.unlocked) {
                LockedView { unlock(ctx, "Unlock LinkSouls") { SoulsState.unlocked = true } }
                return@Surface
            }
            AnimatedContent(stack.lastOrNull(), transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) }, label = "souls") { r ->
                when (r) {
                    null -> SoulsShell(vm,active,{ active=it }) { vm.page=null }
                    is SRoute.Room -> {
                        var access by remember(r.id, SoulsState.uid) { mutableStateOf(false) }
                        if (local.isLocked(r.id) && !access) LockedView {
                            unlock(ctx,"Open locked chat") { access = true }
                        } else SoulsRoom(vm, r.id)
                    }
                    is SRoute.User -> UserProfile(vm, r.uid)
                    is SRoute.Info -> RoomInfo(vm, r.chatId)
                    is SRoute.NewRoom -> NewRoom(vm, r.channel)
                    SRoute.MyProfile -> MyProfile(vm)
                    SRoute.Settings -> SoulsSettings(vm)
                    SRoute.Archived -> SoulsHome(vm, null, archived = true)
                    SRoute.Contacts -> NewMessage(vm)
                }
            }
        }
    }
}

/** LinkSouls as a bottom-bar tab. */
@Composable
fun SoulsTab(vm: VaultViewModel, padding: PaddingValues) {
    val ctx = LocalContext.current
    val local = remember(vm) { SoulsLocal(vm.prefs) }
    SoulsTheme(vm, background = true) {
        if (local.lockAll && !SoulsState.unlocked) Box(Modifier.padding(padding)) { LockedView { unlock(ctx, "Unlock LinkSouls") { SoulsState.unlocked = true } } }
        else {
            var active by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("Chats") }
            SoulsShell(vm,active,{active=it}) {vm.tab=com.blacklabs.datashelf.Tab.HOME}
        }
    }
}

@Composable
fun LockedView(onUnlock: () -> Unit) {
    LaunchedEffect(Unit) { onUnlock() }
    Column(Modifier.fillMaxSize().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(Icons.Rounded.Lock, null, Modifier.size(56.dp), tint = MaterialTheme.colorScheme.primary)
        Text("LinkSouls is locked", fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp))
        Button(onClick = onUnlock, modifier = Modifier.padding(top = 16.dp)) { Text("Unlock") }
    }
}

@Composable
fun SoulsTopBar(title: String, subtitle: String? = null, onBack: (() -> Unit)?, actions: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().statusBarsPadding().heightIn(min = 60.dp).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        if (onBack != null) IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") } else Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f).padding(horizontal = 4.dp)) {
            Text(title, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!subtitle.isNullOrBlank()) Text(subtitle, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
        actions()
    }
}

@Composable
fun Notice(title: String, text: String, content: @Composable () -> Unit = {}) {
    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f), modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, fontWeight = FontWeight.Bold)
            Text(text, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            content()
        }
    }
}

/** Shows why LinkSouls can't load yet (no Firebase, not signed in, rules). Returns true when everything is fine. */
@Composable
fun SetupNotices(vm: VaultViewModel): Boolean {
    val ctx = LocalContext.current
    when {
        SoulsRepo.db() == null -> { Notice("LinkSouls needs Firebase", "This build has no Firebase set up, so chats can't connect."); return false }
        SoulsState.uid == null -> {
            Notice("Sign in to start chatting", "Sign in to get your Soul ID. Friends can use it to find you and start a chat without your phone number.") {
                Button(onClick = { vm.page = Page.AUTH }) { Text("Sign in") }
            }
            return false
        }
    }
    val problem = SoulsState.setup
    val err = SoulsState.error
    if (problem != null || err.contains("PERMISSION", true)) {
        Notice(
            "Finish LinkSouls setup",
            problem ?: "The database rules are old. Tap Copy rules, open Firebase → Firestore Database → Rules, paste over everything and tap Publish."
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { copyText(ctx, SoulsRepo.RULES); vm.say("Rules copied") }) { Text("Copy rules") }
                TextButton(onClick = { if (!com.blacklabs.datashelf.ui.web.WebAddons.openChromeTab(ctx, ChatRepo.consoleUrl())) vm.openWeb(ChatRepo.consoleUrl()) }) { Text("Open Firebase") }
            }
            TextButton(onClick = { vm.launchSafe { SoulsState.setup = ChatRepo.check(); if (SoulsState.setup == null) { SoulsState.error = ""; vm.say("LinkSouls is ready") } } }) { Text("Check again") }
        }
        return problem == null
    } else if (err.isNotBlank()) Notice("Chats could not load", err)
    return true
}

/** The LinkSouls chat list: stories, filters, pinned and archived chats. [padding] is set when shown as a bottom-bar tab. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SoulsHome(vm: VaultViewModel, padding: PaddingValues?, archived: Boolean = false,
    exit:(()->Unit)?=null, customize:()->Unit={vm.soulsOpen(SRoute.Settings)}) {
    val ctx = LocalContext.current
    val local = remember(vm) { SoulsLocal(vm.prefs) }
    val me = SoulsState.me
    val uid = SoulsState.uid ?: ""
    var search by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var filter by remember(uid) { mutableStateOf("all") }
    var editFolders by remember(uid) { mutableStateOf(false) }
    val folders = local.folders(uid)
    if (editFolders) FolderEditor(local,uid) { editFolders=false }
    val mint=local.mint && !archived
    val chips=inboxFilters(local,folders)
    val rail=!archived && local.bar("layout")!="Top"
    val sort=local.bar("sort")
    LaunchedEffect(chips) { if(chips.none { it.first==filter }) filter="all" }
    fun pick(key:String) {
        if(key=="new") vm.soulsOpen(SRoute.Contacts) else filter=key
    }
    var menu by remember { mutableStateOf(false) }
    var join by remember { mutableStateOf(false) }
    if (search) BackHandler { search = false; query = "" }

    val all = SoulsState.chats
    val pins = local.pinned()
    val arch = local.archived()
    val blocked = local.blocked()
    val shown = all.orEmpty()
        .filter { c -> !(c.isDirect && c.other(uid) in blocked) && (if (archived) c.id in arch else c.id !in arch) }
        .filter { c ->
            when (filter) {
                "saved" -> c.isSaved
                "favorites" -> local.favorite(c.id)
                "drafts" -> !local.isLocked(c.id) && local.draft(c.id).isNotBlank()
                "pinned" -> local.isPinned(c.id)
                "muted" -> local.isMuted(c.id)
                "unread" -> c.unread(uid) > 0
                "personal" -> c.isDirect || c.isSaved
                "groups" -> c.isGroup
                "channels" -> c.isChannel
                else -> !filter.startsWith("list:") || c.id in local.folderChats(uid,filter.removePrefix("list:"))
            }
        }
        .filter { c -> query.isBlank() || c.titleFor(uid).contains(query, true) || local.nick(c.other(uid)).contains(query, true) || (!local.isLocked(c.id) && c.lastText.contains(query, true)) }
        .sortedWith(compareBy<SoulChat> { val i = pins.indexOf(it.id); if (i < 0) Int.MAX_VALUE else i }
            .thenBy { if(sort=="Unread" && it.unread(uid)==0) 1 else 0 }
            .thenBy { if(sort=="Name") local.nick(it.other(uid)).ifBlank { it.titleFor(uid) }.lowercase() else "" }
            .thenByDescending { it.lastAt })
    val archivedCount = all.orEmpty().count { it.id in arch }
    val archivedUnread = all.orEmpty().filter { it.id in arch }.sumOf { it.unread(uid) }

    var selection by remember(uid,filter,query) { mutableStateOf(emptySet<String>()) }
    val selectedChats=shown.filter { it.id in selection }
    val selecting=selectedChats.isNotEmpty()
    LaunchedEffect(selectedChats.map { it.id }) { selection=selectedChats.map {it.id}.toSet() }
    Box(Modifier.fillMaxSize()) {
        if(!archived) InboxBackground(local)
        Column(Modifier.fillMaxSize().then(if (padding != null) Modifier.padding(top = padding.calculateTopPadding()) else Modifier)) {
            if(selecting) Box(if(padding==null) Modifier.statusBarsPadding() else Modifier) {
                SelectionBar(vm,local,selectedChats,shown) {selection=it}
            } else if (search) {
                val focus = remember { FocusRequester() }
                LaunchedEffect(Unit) { focus.requestFocus() }
                Row(Modifier.fillMaxWidth().then(if (padding == null) Modifier.statusBarsPadding() else Modifier).padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { search = false; query = "" }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Close search") }
                    TextField(
                        query, { query = it }, Modifier.weight(1f).focusRequester(focus), singleLine = true, placeholder = { Text("Search chats, messages or Soul ID") },
                        shape = RoundedCornerShape(24.dp),
                        colors = TextFieldDefaults.colors(focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent)
                    )
                }
            } else Row(
                Modifier.fillMaxWidth().then(if (padding == null) Modifier.statusBarsPadding() else Modifier).background(barSurface(local,"header")).heightIn(min = 60.dp).padding(start = 2.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (exit!=null && !mint) IconButton(onClick=exit,modifier=Modifier.size(40.dp)) { Icon(Icons.AutoMirrored.Rounded.ArrowBack,"Back to LinkBin") }
                if (padding == null) IconButton(onClick = { if (!SoulsNav.pop()) vm.page = null }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
                com.blacklabs.datashelf.ui.nav.SoulMark(
                    Modifier.padding(start = if(mint) 12.dp else 0.dp, end = 6.dp).size(if(mint) 65.dp else 46.dp).clickable { customize() },
                    label = "LinkSouls themes and settings")
                if(mint) {
                    if(!local.enabled("search")) IconButton(onClick={search=true},modifier=Modifier.weight(1f)) { Icon(Icons.Rounded.Search,"Search") }
                    else Row(Modifier.weight(1f).padding(horizontal=5.dp).clip(CircleShape).background(Color.White)
                        .clickable { search=true }.padding(horizontal=12.dp,vertical=11.dp),
                        verticalAlignment=Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Search,"Search chats",Modifier.size(20.dp))
                        Text("Search chats",Modifier.padding(start=7.dp),maxLines=1,overflow=TextOverflow.Ellipsis,fontSize=15.sp)
                    }
                    IconButton(onClick={vm.soulsOpen(SRoute.Contacts)},modifier=Modifier.size(44.dp).clip(CircleShape).background(Color.White)) {
                        Icon(Icons.Rounded.Edit,"New message",tint=MaterialTheme.colorScheme.primary)
                    }
                } else Column(Modifier.weight(1f)) {
                    Text(if (archived) "Archived chats" else "LinkSouls", maxLines=1, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                    val status = when {
                        SoulsState.uid == null -> "Not signed in"
                        all == null -> "Connecting…"
                        else -> me?.let { "My Soul ID · " + prettyId(it.code) } ?: ""
                    }
                    val sub = when(local.bar("title")) {
                        "Hidden" -> ""
                        "Name" -> me?.name ?: status
                        "Unread" -> "${all.orEmpty().count { it.unread(uid)>0 && it.id !in arch }} unread chats"
                        else -> status
                    }
                    if(sub.isNotEmpty()) Text(sub, modifier=if (me != null && local.bar("title") == "Soul ID") Modifier.clickable { vm.soulsOpen(SRoute.MyProfile) } else Modifier, maxLines=1,overflow=TextOverflow.Ellipsis,fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (!mint && rail) IconButton(onClick={vm.soulsOpen(SRoute.Contacts)}) { Icon(Icons.Rounded.Edit,"New message") }
                if (!mint && (archived || (!rail && !local.theme.startsWith("suite")) || !local.enabled("search"))) IconButton(onClick = { search = true }) { Icon(Icons.Rounded.Search, "Search") }
                if (me != null && local.enabled("avatar") && !archived) Box(Modifier.padding(horizontal = 4.dp).clip(CircleShape).clickable { vm.soulsOpen(SRoute.MyProfile) }) { SoulAvatar(me.name, me.photo, me.avatar, 34.dp) }
                Box {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, "Menu") }
                    DropdownMenu(menu, { menu = false }) {
                        if(mint && exit!=null) DropdownMenuItem({Text("Back to LinkBin")},{menu=false; exit()})
                        DropdownMenuItem({ Text("Chat folders") }, { menu=false; editFolders=true })
                        DropdownMenuItem({ Text("New group") }, { menu = false; vm.soulsOpen(SRoute.NewRoom(false)) }, leadingIcon = { Icon(Icons.Rounded.Groups, null) })
                        DropdownMenuItem({ Text("New channel") }, { menu = false; vm.soulsOpen(SRoute.NewRoom(true)) }, leadingIcon = { Icon(Icons.Rounded.Campaign, null) })
                        DropdownMenuItem({ Text("Join with invite code") }, { menu = false; join = true }, leadingIcon = { Icon(Icons.Rounded.QrCode2, null) })
                        DropdownMenuItem({ Text("Contacts") }, { menu = false; vm.soulsOpen(SRoute.Contacts) }, leadingIcon = { Icon(Icons.Rounded.Contacts, null) })
                        DropdownMenuItem({ Text("Saved Messages") }, {
                            menu = false
                            me?.let { m -> vm.launchSafe { val id = SoulsRepo.savedChat(m); vm.soulsOpen(SRoute.Room(id)) } }
                        }, leadingIcon = { Icon(Icons.Rounded.Bookmark, null) })
                        DropdownMenuItem({ Text("My profile & Soul ID") }, { menu = false; vm.soulsOpen(SRoute.MyProfile) }, leadingIcon = { Icon(Icons.Rounded.QrCode2, null) })
                        DropdownMenuItem({ Text("Read all") }, {
                            menu = false; all.orEmpty().filter { it.unread(uid) > 0 }.forEach { c -> vm.launchSafe { SoulsRepo.markRead(c, local.receipts) } }
                        }, leadingIcon = { Icon(Icons.Rounded.DoneAll, null) })
                        DropdownMenuItem({ Text("Settings") }, { menu = false; customize() }, leadingIcon = { Icon(Icons.Rounded.Settings, null) })
                    }
                }
            }

            if(mint && !search && !selecting) {
                var filtersOpen by remember { mutableStateOf(false) }
                Box(Modifier.padding(start=17.dp,bottom=8.dp)) {
                    Row(Modifier.clickable { filtersOpen=true },verticalAlignment=Alignment.CenterVertically) {
                        Text(if(filter=="all") "Chats" else chips.find { it.first==filter }?.second.orEmpty(),
                            Modifier.weight(1f,fill=false),fontSize=32.sp,lineHeight=38.sp,fontWeight=FontWeight.ExtraBold,
                            maxLines=1,overflow=TextOverflow.Ellipsis,color=Color(0xFF084744))
                        Icon(Icons.Rounded.KeyboardArrowDown,"Filter chats",Modifier.size(24.dp),Color(0xFF00796F))
                    }
                    DropdownMenu(filtersOpen,{filtersOpen=false}) {
                        chips.forEach { (k,label) ->
                            DropdownMenuItem({Text(label)},{filtersOpen=false;pick(k)})
                        }
                    }
                }
            }
            if (!archived && !search && !selecting && local.enabled("actions")) {
                if (SoulsState.uid != null) SoulsShortcuts(vm,customize) { join = true }
                else TextButton(onClick = { customize() }) { Text("Themes and settings") }
            }
            val ok = SetupNotices(vm)
            if (ok && SoulsState.uid != null) {
                Row(Modifier.fillMaxSize()) {
                    if(!selecting && rail && local.bar("layout")=="Left") InboxRail(local,chips,filter,::pick)
                    val state=androidx.compose.foundation.lazy.rememberLazyListState()
                    LaunchedEffect(filter,sort,query) { state.scrollToItem(0) }
                    LazyColumn(Modifier.weight(1f).fillMaxHeight(), state=state,
                        contentPadding=PaddingValues(bottom=(padding?.calculateBottomPadding() ?: 0.dp) + if(rail || mint) 12.dp else 90.dp)) {
                    if(!mint && (rail || local.theme.startsWith("suite")) && !archived && !search && !selecting && local.enabled("search")) item {
                        Row(Modifier.fillMaxWidth().padding(horizontal=8.dp,vertical=5.dp)
                            .clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceVariant)
                            .clickable { search=true }.padding(12.dp),verticalAlignment=Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Search,null,Modifier.size(18.dp))
                            Text("Search chats or Soul ID",Modifier.padding(start=8.dp),fontSize=14.sp)
                        }
                    }
                    if(rail) item {
                        Row(Modifier.fillMaxWidth().padding(horizontal=10.dp),verticalAlignment=Alignment.CenterVertically) {
                            Text(if(filter=="all") "All chats" else chips.find {it.first==filter}?.second.orEmpty(),
                                Modifier.weight(1f),fontWeight=FontWeight.Bold,maxLines=1,overflow=TextOverflow.Ellipsis)
                            TextButton(onClick={local.change("sort",when(sort) {"Newest"->"Unread"; "Unread"->"Name"; else->"Newest"})}) { Text(sort) }
                        }
                    }
                    if (!archived && !search && !selecting && local.enabled("stories")) item { StoriesRow(vm) }
                    if (!archived && !rail && !selecting && !(mint && local.bar("filters")=="Menu")) item {
                        LazyRow(contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(vertical = 4.dp)) {
                            items(chips) { (k, l) ->
                                val n = when (k) { "unread" -> all.orEmpty().count { it.id !in arch && it.unread(uid) > 0 }; else -> 0 }
                                val label = if (n > 0) "$l  $n" else l
                                when(local.bar("filters")) {
                                    "Tabs" -> TextButton(onClick={ pick(k) }) {
                                        Text(label,fontWeight=if(filter==k) FontWeight.Bold else FontWeight.Normal,
                                            color=if(filter==k) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    else -> FilterChip(filter==k,{pick(k)},label={Text(label)},
                                        shape=if(local.bar("filters")=="Squares") RoundedCornerShape(8.dp) else RoundedCornerShape(50))
                                }
                            }
                        }
                    }
                    if (!selecting && !archived && archivedCount > 0 && filter == "all" && query.isBlank()) item {
                        Row(Modifier.fillMaxWidth().clickable { vm.soulsOpen(SRoute.Archived) }.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(52.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer), contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Archive, null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                            }
                            Text("Archived chats", Modifier.weight(1f).padding(horizontal = 12.dp), fontWeight = FontWeight.SemiBold)
                            Badge(if (archivedUnread > 0) archivedUnread else archivedCount, muted = archivedUnread == 0)
                        }
                    }
                    when {
                        all == null -> item { Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
                        shown.isEmpty() -> item {
                            if (query.isNotBlank()) FindByIdRow(vm, query)
                            else if (archived) Notice("Nothing archived", "Hold a chat and tap Archive to tidy your list.")
                            else if (filter=="saved" && me!=null) Notice("Saved Messages","Keep notes and files here.") {
                                TextButton(onClick={vm.launchSafe { vm.soulsOpen(SRoute.Room(SoulsRepo.savedChat(me))) }}) {Text("Open saved messages")}
                            }
                            else if (filter != "all") Notice("No matching chats", when(filter) {
                                "favorites" -> "Hold a chat and choose Add to favorites."
                                "drafts" -> "Unsent messages appear here."
                                else -> if(filter.startsWith("list:")) "Hold a chat in All and choose Chat folders." else "Choose All to return to your conversations."
                            })
                            else WelcomeCard(vm)
                        }
                        else -> {
                            items(shown, key = { it.id }) { c ->
                                ChatRow(vm,c,local,c.id in selection,selecting,c.id==shown.first().id,c.id==shown.last().id) {
                                    selection=if(c.id in selection) selection-c.id else selection+c.id
                                }
                            }
                            if (!selecting && query.isNotBlank()) item { FindByIdRow(vm, query) }
                        }
                    }
                    }
                    if(!selecting && rail && local.bar("layout")=="Right") InboxRail(local,chips,filter,::pick)
                }
            }
        }
        if (SoulsState.uid != null && me != null && !archived && !rail && !selecting && !mint) FloatingActionButton(
            onClick = { vm.soulsOpen(SRoute.Contacts) },
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 18.dp, bottom = (padding?.calculateBottomPadding() ?: 0.dp) + 18.dp).then(if (padding == null) Modifier.navigationBarsPadding() else Modifier),
            shape = RoundedCornerShape(20.dp)
        ) { Icon(Icons.Rounded.Edit, "New message") }
    }
    if (join) JoinDialog(vm) { join = false }
}

@Composable
fun Badge(n: Int, muted: Boolean = false) {
    Box(
        Modifier.heightIn(min = 22.dp).widthIn(min = 22.dp).clip(RoundedCornerShape(50))
            .background(if (muted) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.primary).padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center
    ) { Text(if (n > 999) "999+" else n.toString(), color = if (muted) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
}

@Composable
private fun WelcomeCard(vm: VaultViewModel) {
    val ctx = LocalContext.current
    val me = SoulsState.me ?: return
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.fillMaxWidth().padding(14.dp)) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SoulsLogo(150.dp, Modifier.align(Alignment.CenterHorizontally))
            Text(me.name.trim().substringBefore(" ").take(24).takeIf { it.isNotEmpty() }?.let { "Welcome, $it" } ?: "Welcome to LinkSouls", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = MaterialTheme.colorScheme.onPrimaryContainer)
            Text(
                "Your Soul ID is ${prettyId(me.code)}. Share it with a friend so they can message you without needing your phone number.",
                fontSize = 13.sp, color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(modifier = Modifier.fillMaxWidth(), onClick = { vm.soulsOpen(SRoute.Contacts) }) { Text("Start a chat") }
                OutlinedButton(modifier = Modifier.fillMaxWidth(), onClick = { shareText(ctx, inviteText(me)) }) { Text("Share Soul ID") }
            }
        }
    }
}

/** "Find K7Q-2MPA" under search results. */
@Composable
private fun FindByIdRow(vm: VaultViewModel, query: String) {
    var busy by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().clickable(enabled = !busy) {
            busy = true
            vm.launchSafe {
                val s = SoulsRepo.find(query)
                busy = false
                if (s == null) vm.say("No one found with that Soul ID, @username or email") else vm.soulsOpen(SRoute.User(s.uid))
            }
        }.padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Rounded.Search, null, tint = MaterialTheme.colorScheme.primary)
        Text("Find \"$query\" as a Soul ID, @username or email", Modifier.weight(1f).padding(start = 12.dp), color = MaterialTheme.colorScheme.primary)
        if (busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ChatRow(vm: VaultViewModel, c: SoulChat, local: SoulsLocal, picked:Boolean=false,
            selecting:Boolean=false, first:Boolean=true, last:Boolean=true, toggle:(()->Unit)?=null) {
    val ctx = LocalContext.current
    val uid = SoulsState.uid ?: ""
    var menu by remember { mutableStateOf(false) }
    var editFolders by remember(uid,c.id) { mutableStateOf(false) }
    if(editFolders) FolderEditor(local,uid,c.id) { editFolders=false }
    val other by produceState<Soul?>(null, c.id) { if (c.isDirect) value = SoulsRepo.user(c.other(uid)) }
    val unread = c.unread(uid)
    val muted = local.isMuted(c.id)
    val locked = local.isLocked(c.id)
    val nick = if (c.isDirect) local.nick(c.other(uid)) else ""
    val sheet=local.mint && local.listStyle=="comfy"
    val compact = local.listStyle == "compact"
    val narrow=local.bar("layout")!="Top"
    val radius=when(local.bar("radius")) {"Square"->4; "Round"->30; else->15}
    val portrait=local.bar("portrait")
    val typing = c.typingNames(uid)
    val top=if(first) 21.dp else 0.dp
    val bottom=if(last) 21.dp else 0.dp
    Box(if(sheet) Modifier.padding(horizontal=10.dp).clip(RoundedCornerShape(top,top,bottom,bottom)).background(Color.White) else Modifier) {
        if(sheet && !first) Box(Modifier.padding(start=77.dp,end=12.dp).fillMaxWidth().height(1.dp).background(Color(0xFFE5EEEC)))
        Row(
            Modifier.fillMaxWidth()
                .then(if (local.listStyle=="cards") Modifier.padding(horizontal=7.dp,vertical=3.dp).clip(RoundedCornerShape(radius.dp)).background(MaterialTheme.colorScheme.surface) else Modifier)
                .background(if (local.isPinned(c.id)) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f) else Color.Transparent)
                .background(if(picked) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                .semantics { selected=picked }
                .combinedClickable(onLongClick = { if(toggle!=null) toggle() else menu=true }) {
                    if(selecting) toggle?.invoke() else vm.soulsOpen(SRoute.Room(c.id))
                }
                .padding(horizontal = if(narrow) 8.dp else 14.dp, vertical = if (compact) 6.dp else 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if(picked) Icon(Icons.Rounded.Done,"Selected",Modifier.size(37.dp).clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary).padding(6.dp),tint=MaterialTheme.colorScheme.onPrimary)
            else if(portrait!="Hidden") SoulAvatar(
                nick.ifBlank { c.titleFor(uid) }, if (c.isDirect) other?.photo ?: c.photoFor(uid) else "", if (c.isDirect) other?.avatar else c.avatar,
                if(narrow) 37.dp else if (compact) 44.dp else if(sheet) 52.dp else 54.dp, online = local.enabled("online") && c.isDirect && other?.online == true, kind = c.type,
                corners=when(portrait) {"Circle"->50; "Square"->6; else->32}
            )
            Column(Modifier.weight(1f).padding(horizontal = if(narrow) 7.dp else 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(nick.ifBlank { c.titleFor(uid) }, fontWeight = if(sheet) FontWeight.Bold else FontWeight.SemiBold, fontSize = if(narrow) 14.sp else if(sheet) 17.sp else 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    if (muted) Icon(Icons.Rounded.VolumeOff, "Muted", Modifier.padding(start = 4.dp).size(14.dp), tint = MaterialTheme.colorScheme.outline)
                    if (local.favorite(c.id)) Text(" ★", color = Color(0xFFE89715))
                    if (locked) Icon(Icons.Rounded.Lock, "Locked", Modifier.padding(start = 4.dp).size(14.dp), tint = MaterialTheme.colorScheme.outline)
                }
                val preview = when {
                    typing.isNotEmpty() -> if (c.isDirect) "typing…" else typing.joinToString() + " typing…"
                    locked -> "🔒 Locked chat"
                    local.draft(c.id).isNotBlank() -> "Draft · " + local.draft(c.id).take(90)
                    c.lastText.isBlank() -> if (c.isSaved) "Your notes, links and files" else "Say hi 👋"
                    c.lastFrom == uid && !c.isSaved -> "You: " + c.lastText
                    !c.isDirect && !c.isSaved && c.lastFrom.isNotBlank() -> (c.names[c.lastFrom]?.substringBefore(' ') ?: "").let { if (it.isBlank()) c.lastText else "$it: ${c.lastText}" }
                    else -> c.lastText
                }
                if (local.enabled("previewText") && (!compact || typing.isNotEmpty())) Text(
                    preview, fontSize = if(narrow) 12.sp else 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    color = if (typing.isNotEmpty()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = if (unread > 0) FontWeight.SemiBold else FontWeight.Normal
                )
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (c.lastFrom == uid && !c.isSaved && c.lastAt > 0) {
                        val seen = c.seenByAny(uid, c.lastAt)
                        Icon(if (seen) Icons.Rounded.DoneAll else Icons.Rounded.Done, null, Modifier.size(16.dp), tint = if (seen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline)
                    }
                    if(local.enabled("time")) Text(chatTime(c.lastAt), fontSize = if(narrow) 10.sp else 12.sp, color = if (unread > 0 && !muted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 3.dp))
                }
                when {
                    unread > 0 -> Badge(unread, muted)
                    local.isPinned(c.id) -> Icon(Icons.Rounded.PushPin, "Pinned", Modifier.size(16.dp), tint = MaterialTheme.colorScheme.outline)
                    else -> Spacer(Modifier.height(16.dp))
                }
            }
        }
        DropdownMenu(menu, { menu = false }) {
            DropdownMenuItem({ Text("Chat folders") }, { menu=false; editFolders=true })
            DropdownMenuItem({ Text(if(local.favorite(c.id)) "Remove from favorites" else "Add to favorites") }, { menu=false; local.flipFavorite(c.id) })
            DropdownMenuItem({ Text(if (local.isPinned(c.id)) "Unpin" else "Pin") }, { menu = false; local.togglePin(c.id) }, leadingIcon = { Icon(Icons.Rounded.PushPin, null) })
            if (unread > 0) DropdownMenuItem({ Text("Mark as read") }, { menu = false; vm.launchSafe { SoulsRepo.markRead(c, local.receipts) } }, leadingIcon = { Icon(Icons.Rounded.MarkChatRead, null) })
            DropdownMenuItem({ Text(if (muted) "Unmute" else "Mute") }, { menu = false; local.toggleMute(c.id) }, leadingIcon = { Icon(if (muted) Icons.Rounded.VolumeUp else Icons.Rounded.NotificationsOff, null) })
            DropdownMenuItem({ Text(if (local.isArchived(c.id)) "Unarchive" else "Archive") }, { menu = false; local.toggleArchive(c.id) }, leadingIcon = { Icon(Icons.Rounded.Archive, null) })
            DropdownMenuItem({ Text(if (locked) "Remove lock" else "Lock with fingerprint") }, {
                menu = false; unlock(ctx, if (locked) "Remove chat lock" else "Lock this chat") { local.toggleLock(c.id) }
            }, leadingIcon = { Icon(if (locked) Icons.Rounded.LockOpen else Icons.Rounded.Lock, null) })
            if (!c.isSaved) DropdownMenuItem({ Text(if (c.isDirect) "Delete chat" else "Leave") }, {
                menu = false
                if (c.isDirect) { local.clear(c.id); if (!local.isArchived(c.id)) local.toggleArchive(c.id); vm.say("Chat cleared and archived") }
                else SoulsState.me?.let { m -> vm.launchSafe { SoulsRepo.leave(c, m); vm.say("You left ${c.titleFor(uid)}") } }
            }, leadingIcon = { Icon(Icons.Rounded.DeleteOutline, null) })
        }
    }
}

@Composable
fun JoinDialog(vm: VaultViewModel, onClose: () -> Unit) {
    var code by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Join a group or channel") },
        text = {
            Column {
                Text("Type the invite code someone shared with you.", fontSize = 13.sp)
                androidx.compose.material3.OutlinedTextField(code, { code = it.uppercase() }, singleLine = true, placeholder = { Text("e.g. 7HQK2M4P") }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
            }
        },
        confirmButton = {
            TextButton(enabled = code.length >= 6 && !busy, onClick = {
                val m = SoulsState.me ?: return@TextButton
                busy = true
                vm.launchSafe {
                    try { val id = SoulsRepo.join(m, code); onClose(); vm.soulsOpen(SRoute.Room(id)) } finally { busy = false }
                }
            }) { Text(if (busy) "Joining…" else "Join") }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("Cancel") } }
    )
}

/** New message: search by Soul ID / @username / email, contacts, and new group / channel. */
@Composable
fun NewMessage(vm: VaultViewModel, back:(()->Unit)?=null) {
    fun go(r:SRoute) { if(back==null) SoulsNav.replace(r) else vm.soulsOpen(r) }
    val local = remember(vm) { SoulsLocal(vm.prefs) }
    val uid = SoulsState.uid ?: ""
    var query by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var join by remember { mutableStateOf(false) }
    var found by remember { mutableStateOf<Soul?>(null) }
    val people = remember(SoulsState.chats,uid,local.contacts()) {
        (SoulsState.chats.orEmpty().filter { it.isDirect }.map { it.other(uid) } + local.contacts()).distinct().filter { it != uid }
    }
    val scan = rememberLauncherForActivityResult(ScanContract()) { r ->
        val t = r.contents ?: return@rememberLauncherForActivityResult
        when {
            t.startsWith("linksouls-join:") -> SoulsState.me?.let { m -> vm.launchSafe { val id = SoulsRepo.join(m, t.removePrefix("linksouls-join:")); go(SRoute.Room(id)) } }
            else -> vm.launchSafe {
                val s = SoulsRepo.find(t.removePrefix("linksouls:"))
                if (s == null) vm.say("That QR code isn't a Soul ID") else go(SRoute.User(s.uid))
            }
        }
    }
    Column(Modifier.fillMaxSize()) {
        SoulsTopBar(if(back==null) "New message" else "People", "${people.size} people", onBack = { if(back==null) SoulsNav.pop() else back() })
        TextField(
            query, { query = it; found = null }, Modifier.fillMaxWidth().padding(horizontal = 12.dp), singleLine = true,
            placeholder = { Text("Soul ID, @username or email") }, leadingIcon = { Icon(Icons.Rounded.Search, null) },
            trailingIcon = { if (query.isNotBlank()) IconButton(onClick = { query = ""; found = null }) { Icon(Icons.Rounded.Close, "Clear") } },
            shape = RoundedCornerShape(24.dp), colors = TextFieldDefaults.colors(focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent)
        )
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 40.dp)) {
            if (query.isNotBlank()) item {
                Row(Modifier.fillMaxWidth().clickable(enabled = !busy) {
                    val requested = query
                    busy = true
                    vm.launchSafe {
                        try {
                            val result = SoulsRepo.find(requested)
                            if(query==requested) {
                                found = result
                                if (result == null) vm.say("No one found — check the Soul ID")
                            }
                        } finally { busy=false }
                    }
                }.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Search, null, tint = MaterialTheme.colorScheme.primary)
                    Text("Search \"$query\"", Modifier.weight(1f).padding(start = 14.dp), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                    if (busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                }
                found?.let { s -> PersonRow(s, local, sub = if (s.username.isNotBlank()) "@" + s.username else "Soul ID " + prettyId(s.code)) { vm.soulsOpen(SRoute.User(s.uid)) } }
            } else {
                item { ActionRow(Icons.Rounded.Groups, "New group") { go(SRoute.NewRoom(false)) } }
                item { ActionRow(Icons.Rounded.Campaign, "New channel") { go(SRoute.NewRoom(true)) } }
                item { ActionRow(Icons.Rounded.QrCodeScanner, "Scan a Soul ID or invite QR code") { scan.launch(ScanOptions().setDesiredBarcodeFormats(ScanOptions.QR_CODE).setPrompt("Scan a LinkSouls QR code").setBeepEnabled(false).setOrientationLocked(false)) } }
                item { ActionRow(Icons.Rounded.QrCode2, "Join with invite code") { join = true } }
                item { ActionRow(Icons.Rounded.Bookmark, "Saved Messages") { SoulsState.me?.let { m -> vm.launchSafe { go(SRoute.Room(SoulsRepo.savedChat(m))) } } } }
                item { Text("People", Modifier.padding(start = 16.dp, top = 14.dp, bottom = 4.dp), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp) }
                if (people.isEmpty()) item { Text("Enter a friend's Soul ID or scan their QR code.", Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant) }
                items(people, key = { it }) { id ->
                    val s by produceState<Soul?>(null, id) { value = SoulsRepo.user(id) }
                    s?.let { p -> PersonRow(p, local, sub = lastSeen(p)) { openChatWith(vm, p, replace = back==null) } }
                }
            }
        }
    }
    if (join) JoinDialog(vm) { join = false }
}

fun openChatWith(vm: VaultViewModel, s: Soul, replace: Boolean = false) {
    val m = SoulsState.me ?: return
    vm.launchSafe {
        val id = SoulsRepo.openDirect(m, s)
        if (replace) SoulsNav.replace(SRoute.Room(id)) else vm.soulsOpen(SRoute.Room(id))
    }
}

@Composable
fun ActionRow(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(42.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
        }
        Text(label, Modifier.padding(start = 16.dp), fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
fun PersonRow(s: Soul, local: SoulsLocal, sub: String, trailing: @Composable () -> Unit = {}, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        SoulAvatar(s.name, s.photo, s.avatar, 46.dp, online = s.online)
        Column(Modifier.weight(1f).padding(start = 14.dp)) {
            Text(local.nick(s.uid).ifBlank { s.name }, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(sub, fontSize = 13.sp, color = if (s.online) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
        trailing()
    }
}

/** Little "+" helper used by story and photo buttons. */
@Composable
fun PlusDot(modifier: Modifier = Modifier) {
    Box(modifier.size(20.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surface).padding(2.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary), contentAlignment = Alignment.Center) {
        Icon(Icons.Rounded.Add, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(14.dp))
    }
}
