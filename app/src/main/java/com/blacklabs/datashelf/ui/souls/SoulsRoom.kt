package com.blacklabs.datashelf.ui.souls

import android.Manifest
import android.content.Context
import android.location.LocationManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Shortcut
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import com.blacklabs.datashelf.ui.common.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.blacklabs.datashelf.VaultViewModel
import com.blacklabs.datashelf.souls.Soul
import com.blacklabs.datashelf.souls.SoulChat
import com.blacklabs.datashelf.souls.SoulMsg
import com.blacklabs.datashelf.souls.SoulPlayer
import com.blacklabs.datashelf.souls.SoulsLocal
import com.blacklabs.datashelf.souls.SoulsRepo
import com.blacklabs.datashelf.souls.VoiceRecorder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** One conversation, Telegram-style. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SoulsRoom(vm: VaultViewModel, chatId: String) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    val local = remember(vm) { SoulsLocal(vm.prefs) }
    val me = SoulsState.me
    if (me == null) { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }; return }
    val uid = me.uid

    var chat by remember(chatId) { mutableStateOf(SoulsState.chat(chatId)) }
    var msgs by remember(chatId) { mutableStateOf<List<SoulMsg>?>(null) }
    var limit by remember(chatId) { mutableLongStateOf(80L) }
    var err by remember { mutableStateOf("") }
    DisposableEffect(chatId) {
        SoulsState.openRoom = chatId
        val r = SoulsRepo.listenChat(chatId) { chat = it }
        onDispose { r?.remove(); if (SoulsState.openRoom == chatId) SoulsState.openRoom = null; SoulPlayer.stop() }
    }
    DisposableEffect(chatId, limit) {
        val r = SoulsRepo.listenMessages(chatId, limit, { msgs = it; err = "" }, { err = it })
        onDispose { r?.remove() }
    }
    val c = chat
    val peerId = c?.takeIf { it.isDirect }?.other(uid)
    var peer by remember(peerId) { mutableStateOf<Soul?>(null) }
    DisposableEffect(peerId) {
        val r = peerId?.let { id -> SoulsRepo.listenUser(id) { s -> peer = s } }
        onDispose { r?.remove() }
    }
    LaunchedEffect(c?.count, c?.lastAt) {
        if (c != null && (c.unread(uid) > 0 || (c.lastFrom.isNotBlank() && c.lastFrom != uid && (c.read[uid] ?: 0L) < c.lastAt))) SoulsRepo.markRead(c, local.receipts)
    }

    // ---------------------------------------------------------------- state
    var text by remember(chatId) { mutableStateOf(TextFieldValue(local.draft(chatId))) }
    val latestText by rememberUpdatedState(text.text)
    DisposableEffect(chatId) { onDispose { local.setDraft(chatId, latestText) } }
    var replyTo by remember { mutableStateOf<SoulMsg?>(null) }
    var editing by remember { mutableStateOf<SoulMsg?>(null) }
    var selected by remember { mutableStateOf(setOf<String>()) }
    var menuFor by remember { mutableStateOf<String?>(null) }
    var emoji by remember { mutableStateOf(false) }
    var attach by remember { mutableStateOf(false) }
    var category by remember(chatId) { mutableStateOf("All") }
    var inkOpen by remember { mutableStateOf(false) }
    var repliesOpen by remember { mutableStateOf(false) }
    var searching by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var topMenu by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf<List<Triple<File, String, String>>?>(null) }
    var linkPick by remember { mutableStateOf(false) }
    var libPick by remember { mutableStateOf(false) }
    var contactPick by remember { mutableStateOf(false) }
    var pollPick by remember { mutableStateOf(false) }
    var wallPick by remember { mutableStateOf(false) }
    var forward by remember { mutableStateOf<List<SoulMsg>?>(null) }
    var deleteAsk by remember { mutableStateOf<List<SoulMsg>?>(null) }
    var clearAsk by remember { mutableStateOf(false) }
    var viewer by remember { mutableStateOf<Pair<SoulMsg, File>?>(null) }
    var sending by remember { mutableStateOf<String?>(null) }
    var highlight by remember { mutableStateOf<String?>(null) }
    var wall by remember(chatId) { mutableStateOf(local.wallpaper(chatId)) }
    val rec = remember { VoiceRecorder(ctx) }
    var recording by remember { mutableStateOf(false) }
    var recSecs by remember { mutableIntStateOf(0) }
    var lastTyping by remember { mutableLongStateOf(0L) }

    BackHandler {
        when {
            selected.isNotEmpty() -> selected = emptySet()
            emoji -> emoji = false
            searching -> { searching = false; query = ""; category = "All" }
            recording -> { recording = false; rec.stop(false) }
            else -> SoulsNav.pop()
        }
    }

    // ---------------------------------------------------------------- sending
    fun sendText() {
        val t = text.text.trim()
        if (t.isEmpty()) return
        val ed = editing
        text = TextFieldValue("")
        local.setDraft(chatId, "")
        if (ed != null) { editing = null; vm.launchSafe { SoulsRepo.edit(chatId, ed, t) }; return }
        val r = replyTo
        replyTo = null
        vm.launchSafe { SoulsRepo.send(chatId, me, "text", t, reply = r) }
    }

    fun sendFiles(items: List<Triple<File, String, String>>, caption: String) {
        val r = replyTo
        replyTo = null
        vm.launchSafe {
            try {
                items.forEachIndexed { i, (f, name, mime) ->
                    val kind = kindFor(mime, name)
                    sending = "Sending ${i + 1} of ${items.size}…"
                    val e = SoulsRepo.sendFile(ctx, chatId, me, f, name, mime, kind, if (i == 0) caption else "", reply = if (i == 0) r else null) { p ->
                        sending = "Sending ${i + 1} of ${items.size} · ${(p * 100).toInt()}%"
                    }
                    if (e != null) vm.say("$name: $e")
                }
            } finally {
                sending = null
            }
        }
    }

    fun sendLocation() {
        val lm = ctx.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val best = lm.getProviders(true).mapNotNull { p -> try { lm.getLastKnownLocation(p) } catch (e: SecurityException) { null } }.maxByOrNull { it.time }
        if (best == null) { vm.say("Couldn't find your location — turn on location (GPS) and try again"); return }
        vm.launchSafe {
            SoulsRepo.send(chatId, me, "location", "📍 My location", mapOf("lat" to best.latitude, "lng" to best.longitude, "url" to "https://maps.google.com/?q=${best.latitude},${best.longitude}"))
        }
    }

    fun forwardTo(list: List<SoulMsg>, targets: List<SoulChat>) {
        vm.launchSafe {
            sending = "Forwarding…"
            try {
                targets.forEach { t ->
                    for (m in list.sortedBy { it.at }) {
                        val from = m.fwd.ifBlank { m.fromName }
                        if (m.hasFile) {
                            val f = SoulsRepo.file(ctx, chatId, m) ?: error("Forwarding stopped. Could not download ${m.fileName}")
                            SoulsRepo.sendFile(ctx, t.id, me, f, m.fileName, m.mime, m.kind, m.text, dur = m.dur, fwd = from)
                                ?.let { error("Forwarding stopped. $it") }
                        } else {
                            val extra = mutableMapOf<String, Any>()
                            if (m.url.isNotBlank()) extra["url"] = m.url
                            if (m.fileName.isNotBlank()) extra["fileName"] = m.fileName
                            if (m.options.isNotEmpty()) extra["options"] = m.options
                            if (m.kind == "location") { extra["lat"] = m.lat; extra["lng"] = m.lng }
                            SoulsRepo.send(t.id, me, m.kind, m.text, extra, fwd = from)
                        }
                    }
                }
            } finally {
                sending = null
            }
            vm.say(if (targets.size == 1) "Forwarded to ${targets[0].titleFor(uid)}" else "Forwarded to ${targets.size} chats")
        }
    }

    fun saveToLinkBin(m: SoulMsg) {
        when {
            m.kind == "link" -> vm.saveLinks(listOf(m.text.ifBlank { m.url } to m.url), "From LinkSouls")
            m.kind == "folder" -> {
                val lines = m.text.lines()
                vm.saveLinks(lines.drop(1).mapNotNull { l -> l.split(" | ").takeIf { it.size >= 2 }?.let { it[0] to it[1] } }, lines.firstOrNull() ?: "Shared folder")
            }
            m.hasFile -> vm.launchSafe {
                val f = SoulsRepo.namedCopy(ctx, chatId, m)
                if (f == null) vm.say("Could not download") else vm.saveChatFile(ctx, f, f.name, m.mime.ifBlank { "*/*" }, false)
            }
            firstUrl(m.text) != null -> vm.saveLinks(listOf(m.text.take(80) to firstUrl(m.text)!!), "From LinkSouls")
            else -> { copyText(ctx, m.text); vm.say("Copied") }
        }
    }

    // ---------------------------------------------------------------- pickers
    val pickGallery = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        if (uris.isNotEmpty()) scope.launch { pending = withContext(Dispatchers.IO) { uris.take(10).mapNotNull { copyIn(ctx, it) } } }
    }
    val pickFiles = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        if (uris.isNotEmpty()) scope.launch { pending = withContext(Dispatchers.IO) { uris.take(10).mapNotNull { copyIn(ctx, it) } } }
    }
    val camFile = remember { File(ctx.cacheDir, "souls-out/camera.jpg") }
    val takePhoto = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        if (ok && camFile.exists()) {
            val copy = File(ctx.cacheDir, "souls-out/photo_${System.currentTimeMillis()}.jpg")
            camFile.copyTo(copy, overwrite = true)
            pending = listOf(Triple(copy, copy.name, "image/jpeg"))
        }
    }
    fun launchCamera() {
        try { camFile.parentFile?.mkdirs(); takePhoto.launch(com.blacklabs.datashelf.explorer.FileOps.uriOf(ctx, camFile)) } catch (e: Exception) { vm.say("Camera not available") }
    }
    val camPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> if (ok) launchCamera() else vm.say("Camera permission is needed") }
    fun startRec() { if (rec.start()) { recording = true; SoulPlayer.stop() } else vm.say("Can't use the microphone") }
    val micPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> if (ok) startRec() else vm.say("Microphone permission is needed for voice messages") }
    val locPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r -> if (r.values.any { it }) sendLocation() else vm.say("Location permission is needed") }
    val wallPhoto = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { u ->
        if (u != null) scope.launch {
            val out = File(ctx.filesDir, "souls_wall_${chatId.hashCode()}.jpg")
            val ok = withContext(Dispatchers.IO) { try { ctx.contentResolver.openInputStream(u)?.use { i -> out.outputStream().use { i.copyTo(it) } }; true } catch (e: Exception) { false } }
            if (ok) { wall = "photo:" + out.path + "?" + System.currentTimeMillis(); local.setWallpaper(chatId, wall); wallPick = false }
        }
    }
    LaunchedEffect(recording) { while (recording) { rec.sample(); recSecs = ((System.currentTimeMillis() - rec.startedAt) / 1000).toInt(); delay(120) } }
    fun stopRec(send: Boolean) {
        recording = false
        val r = rec.stop(send) ?: return
        val rp = replyTo
        replyTo = null
        vm.launchSafe {
            sending = "Sending voice message…"
            SoulsRepo.sendFile(ctx, chatId, me, r.first, "voice_${System.currentTimeMillis()}.m4a", "audio/mp4", "voice", dur = r.second, reply = rp)?.let { vm.say(it) }
            sending = null
        }
    }

    // ---------------------------------------------------------------- list
    val hidden = local.hidden(chatId)
    val cleared = local.clearedAt(chatId)
    val all = msgs.orEmpty().filter { it.id !in hidden && it.at > cleared }
    val starred = local.stars(chatId)
    val visible = if (!searching) all else all.filter { m ->
        !m.deleted && (query.isBlank() || m.text.contains(query,true) || m.fileName.contains(query,true) ||
            m.fromName.contains(query,true) || m.url.contains(query,true)) && when(category) {
            "Starred" -> m.id in starred
            "Photos" -> m.kind=="image"
            "Videos" -> m.kind=="video"
            "Files" -> m.kind=="file"
            "Links" -> m.kind=="link" || firstUrl(m.text)!=null
            "Voice" -> m.kind=="voice"
            "Music" -> m.kind=="audio"
            "Polls" -> m.kind=="poll"
            "Mine" -> m.from==uid
            else -> true
        }
    }
    val rev = visible.asReversed()
    val listState = rememberLazyListState()
    val nearTop by remember { derivedStateOf { val i = listState.layoutInfo; i.totalItemsCount > 0 && (i.visibleItemsInfo.lastOrNull()?.index ?: 0) >= i.totalItemsCount - 3 } }
    LaunchedEffect(nearTop, msgs?.size, searching) { if (!searching && nearTop && (msgs?.size ?: 0) >= limit) limit += 80 }
    val newest = rev.firstOrNull()
    LaunchedEffect(newest?.id) { if (newest != null && (listState.firstVisibleItemIndex <= 2 || newest.from == uid)) listState.animateScrollToItem(0) }
    val showDown by remember { derivedStateOf { listState.firstVisibleItemIndex > 3 } }
    fun jumpTo(id: String) {
        val i = rev.indexOfFirst { it.id == id }
        if (i < 0) { vm.say("That message isn't loaded — scroll up to find it"); return }
        scope.launch { listState.animateScrollToItem(i); highlight = id; delay(1500); highlight = null }
    }
    val title = when {
        c == null -> "Chat"
        c.isDirect -> local.nick(c.other(uid)).ifBlank { peer?.name ?: c.titleFor(uid) }
        else -> c.titleFor(uid)
    }
    val typing = c?.typingNames(uid).orEmpty()
    val subtitle = when {
        c == null -> ""
        typing.isNotEmpty() -> if (c.isDirect) "typing…" else typing.joinToString() + if (typing.size == 1) " is typing…" else " are typing…"
        c.isSaved -> "Notes, links and files for yourself"
        c.isDirect -> lastSeen(peer)
        c.isChannel -> "${c.members.size} subscriber${if (c.members.size == 1) "" else "s"}"
        else -> "${c.members.size} members"
    }
    val blocked = c?.isDirect == true && local.isBlocked(c.other(uid))
    val muted = local.isMuted(chatId)

    Box(Modifier.fillMaxSize()) {
        ChatWallpaper(wall.substringBefore('?'))
        Column(Modifier.fillMaxSize().imePadding()) {
            // ------------------------------------------------ top bar
            Surface(color = if(local.mint && local.bar("toolbar")=="Clear") Color(0xFFF0FCF8) else barSurface(local,"toolbar"), shadowElevation = if(local.mint) 0.dp else 2.dp) {
                Row(Modifier.fillMaxWidth().statusBarsPadding().height(62.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    when {
                        selected.isNotEmpty() -> {
                            val sel = all.filter { it.id in selected }
                            IconButton(onClick = { selected = emptySet() }) { Icon(Icons.Rounded.Close, "Cancel") }
                            Text("${selected.size}", Modifier.weight(1f), fontSize = 20.sp, fontWeight = FontWeight.Bold)
                            if (sel.size == 1 && c?.canPost(uid) == true) IconButton(onClick = { replyTo = sel[0]; selected = emptySet() }) { Icon(Icons.AutoMirrored.Rounded.Reply, "Reply") }
                            IconButton(onClick = {
                                copyText(ctx, sel.sortedBy { it.at }.joinToString("\n") { if (sel.size > 1) "[${clock(it.at)}] ${it.fromName}: ${it.preview()}" else it.text.ifBlank { it.preview() } })
                                vm.say("Copied"); selected = emptySet()
                            }) { Icon(Icons.Rounded.ContentCopy, "Copy") }
                            IconButton(onClick = { forward = sel; selected = emptySet() }) { Icon(Icons.Rounded.Shortcut, "Forward") }
                            IconButton(onClick = { deleteAsk = sel }) { Icon(Icons.Rounded.DeleteOutline, "Delete") }
                        }
                        searching -> {
                            IconButton(onClick = { searching = false; query = ""; category = "All" }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Close search") }
                            TextField(
                                query, { query = it }, Modifier.weight(1f), singleLine = true, placeholder = { Text("Search in this chat") },
                                colors = TextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent, focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent)
                            )
                            if (query.isNotBlank()) Text("${visible.size}", Modifier.padding(end = 12.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        else -> {
                            IconButton(onClick = { SoulsNav.pop() }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
                            Row(
                                Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).clickable {
                                    if (c != null) when {
                                        c.isDirect -> SoulsNav.push(SRoute.User(c.other(uid)))
                                        c.isSaved -> Unit
                                        else -> SoulsNav.push(SRoute.Info(chatId))
                                    }
                                }.padding(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (c != null) SoulAvatar(title, if (c.isDirect) peer?.photo ?: c.photoFor(uid) else "", if (c.isDirect) peer?.avatar else c.avatar, if(local.mint) 50.dp else 42.dp, online = peer?.online == true, kind = c.type)
                                Column(Modifier.padding(start = 10.dp)) {
                                    Text(title, fontWeight = FontWeight.Bold, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    if (subtitle.isNotBlank()) Text(
                                        subtitle, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                        color = if (typing.isNotEmpty() || subtitle == "online") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            IconButton(onClick = { searching = true }, modifier=if(local.mint) Modifier.size(42.dp).clip(CircleShape).background(Color.White) else Modifier) { Icon(Icons.Rounded.Search, "Search") }
                            Box {
                                IconButton(onClick = { topMenu = true },modifier=if(local.mint) Modifier.padding(horizontal=6.dp).size(42.dp).clip(CircleShape).background(Color.White) else Modifier) { Icon(Icons.Rounded.MoreVert, "More") }
                                DropdownMenu(topMenu, { topMenu = false }) {
                                    if (c != null && !c.isSaved) DropdownMenuItem(
                                        { Text(if (c.isDirect) "View profile" else "Info") },
                                        { topMenu = false; SoulsNav.push(if (c.isDirect) SRoute.User(c.other(uid)) else SRoute.Info(chatId)) },
                                        leadingIcon = { Icon(Icons.Rounded.Info, null) }
                                    )
                                    DropdownMenuItem({ Text(if (muted) "Unmute" else "Mute") }, { topMenu = false; local.toggleMute(chatId); vm.say(if (muted) "Notifications on" else "Muted") },
                                        leadingIcon = { Icon(if (muted) Icons.Rounded.VolumeUp else Icons.Rounded.NotificationsOff, null) })
                                    DropdownMenuItem({ Text("Starred messages") }, { topMenu=false; category="Starred"; searching=true })
                                    DropdownMenuItem({ Text("Chat colours") }, { topMenu=false; inkOpen=true })
                                    if (c?.canPost(uid)==true && !blocked) DropdownMenuItem({ Text("Quick replies") }, { topMenu=false; repliesOpen=true })
                                    DropdownMenuItem({ Text("Wallpaper") }, { topMenu = false; wallPick = true }, leadingIcon = { Icon(Icons.Rounded.Wallpaper, null) })
                                    DropdownMenuItem({ Text("Select messages") }, { topMenu = false; all.lastOrNull()?.let { selected = setOf(it.id) } }, leadingIcon = { Icon(Icons.Rounded.SelectAll, null) })
                                    DropdownMenuItem({ Text(if (local.isLocked(chatId)) "Remove chat lock" else "Lock chat") }, {
                                        topMenu = false; unlock(ctx, "Chat lock") { local.toggleLock(chatId) }
                                    }, leadingIcon = { Icon(if (local.isLocked(chatId)) Icons.Rounded.LockOpen else Icons.Rounded.Lock, null) })
                                    DropdownMenuItem({ Text("Clear history") }, { topMenu = false; clearAsk = true }, leadingIcon = { Icon(Icons.Rounded.DeleteSweep, null) })
                                    if (c?.isDirect == true) DropdownMenuItem({ Text(if (blocked) "Unblock" else "Block") }, {
                                        topMenu = false; local.toggleBlock(c.other(uid)); vm.say(if (blocked) "Unblocked" else "Blocked — you won't get their messages")
                                    }, leadingIcon = { Icon(Icons.Rounded.Block, null) })
                                    if (c != null && (c.isGroup || c.isChannel)) DropdownMenuItem({ Text("Leave") }, {
                                        topMenu = false; vm.launchSafe { SoulsRepo.leave(c, me); SoulsNav.pop() }
                                    }, leadingIcon = { Icon(Icons.Rounded.Logout, null) })
                                }
                            }
                        }
                    }
                }
            }
            c?.pinned?.let { p ->
                Surface(color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)) {
                    Row(Modifier.fillMaxWidth().clickable { jumpTo(p.id) }.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.width(3.dp).height(32.dp).background(MaterialTheme.colorScheme.primary))
                        Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                            Text("Pinned message", color = MaterialTheme.colorScheme.primary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Text(p.text, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (c.isAdmin(uid)) IconButton(onClick = { vm.launchSafe { SoulsRepo.pin(chatId, null) } }) { Icon(Icons.Rounded.Close, "Unpin", Modifier.size(18.dp)) }
                    }
                }
            }
            if (searching) Surface {
                Column {
                    RoomFilters(category) { category=it }
                    if ((msgs?.size ?: 0) >= limit) TextButton(onClick={ limit+=80L }) { Text("Search older messages") }
                }
            }
            sending?.let { s ->
                Surface(color = MaterialTheme.colorScheme.primaryContainer) {
                    Column(Modifier.fillMaxWidth()) {
                        Text(s, Modifier.padding(horizontal = 14.dp, vertical = 4.dp), fontSize = 12.sp, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        LinearProgressIndicator(Modifier.fillMaxWidth().height(2.dp))
                    }
                }
            }

            // ------------------------------------------------ messages
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when {
                    err.isNotBlank() -> Notice("Messages could not load", if (err.contains("PERMISSION", true)) "Update the LinkSouls rules: Settings → Setup → Copy rules, then publish them in Firebase." else err)
                    msgs == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                    rev.isEmpty() -> Box(Modifier.fillMaxSize().padding(30.dp), contentAlignment = Alignment.Center) {
                        Surface(shape = RoundedCornerShape(24.dp), color = Color.Black.copy(alpha = 0.3f)) {
                            Column(Modifier.padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(if (query.isNotBlank()) "🔍" else if (c?.isSaved == true) "🔖" else "👋", fontSize = 44.sp)
                                Text(
                                    when {
                                        searching -> "No matches in loaded messages"
                                        c?.isSaved == true -> "Send yourself notes, links and files — they sync to every phone you sign in on."
                                        else -> "No messages here yet. Say hi!"
                                    },
                                    color = Color.White, fontSize = 14.sp, modifier = Modifier.padding(top = 8.dp)
                                )
                                if (query.isBlank() && c?.isSaved != true && c?.canPost(uid) == true) Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("👋", "Hi!", "Assalam o Alaikum").forEach { g ->
                                        Surface(shape = RoundedCornerShape(50), color = Color.White.copy(alpha = 0.2f), modifier = Modifier.clickable { vm.launchSafe { SoulsRepo.send(chatId, me, "text", g) } }) {
                                            Text(g, Modifier.padding(horizontal = 12.dp, vertical = 6.dp), color = Color.White)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    else -> LazyColumn(Modifier.fillMaxSize(), state = listState, reverseLayout = true, contentPadding = PaddingValues(vertical = 8.dp)) {
                        itemsIndexed(rev, key = { _, m -> m.id }) { i, m ->
                            val older = rev.getOrNull(i + 1)
                            val newer = if (i > 0) rev[i - 1] else null
                            val first = older == null || older.from != m.from || older.kind == "system" || m.at - older.at > 300_000 || !isSameDay(older.at, m.at)
                            val last = newer == null || newer.from != m.from || newer.kind == "system" || newer.at - m.at > 300_000 || !isSameDay(newer.at, m.at)
                            val mine = m.from == uid && c?.isChannel != true
                            Column {
                                if (older == null || !isSameDay(older.at, m.at)) DayChip(m.at)
                                MessageBubble(
                                    vm, c, chatId, m, mine, local, first, last, m.id in selected, highlight == m.id,
                                    onTap = { if (selected.isNotEmpty()) selected = if (m.id in selected) selected - m.id else selected + m.id },
                                    onLong = { if (selected.isNotEmpty()) selected = selected + m.id else if (m.kind != "system") menuFor = m.id },
                                    onDouble = { if (!m.deleted && m.kind != "system") vm.launchSafe { SoulsRepo.react(chatId, m, local.quick.firstOrNull() ?: "❤️") } },
                                    onReply = { if (c?.canPost(uid) == true && !m.deleted) replyTo = m },
                                    onQuote = { jumpTo(it) },
                                    onOpenMedia = { mm, f -> viewer = mm to f },
                                    onUser = { u -> if (u != uid) SoulsNav.push(SRoute.User(u)) else SoulsNav.push(SRoute.MyProfile) }
                                ) {
                                    DropdownMenu(menuFor == m.id, { menuFor = null }) {
                                        if (!m.deleted) Row(Modifier.padding(horizontal = 8.dp)) {
                                            local.quick.take(7).forEach { e ->
                                                Text(e, fontSize = 24.sp, modifier = Modifier.clip(CircleShape)
                                                    .background(if (m.reactions[uid] == e) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f) else Color.Transparent)
                                                    .clickable { menuFor = null; vm.launchSafe { SoulsRepo.react(chatId, m, e) } }.padding(5.dp))
                                            }
                                        }
                                        if (!m.deleted) HorizontalDivider()
                                        if (!m.deleted) DropdownMenuItem({ Text(if (m.id in starred) "Remove star" else "Star message") },
                                            { menuFor=null; local.flipStar(chatId,m.id) })
                                        if (c?.canPost(uid) == true && !m.deleted) DropdownMenuItem({ Text("Reply") }, { menuFor = null; replyTo = m }, leadingIcon = { Icon(Icons.AutoMirrored.Rounded.Reply, null) })
                                        if (m.text.isNotBlank() && !m.deleted) DropdownMenuItem({ Text("Copy") }, { menuFor = null; copyText(ctx, m.text); vm.say("Copied") }, leadingIcon = { Icon(Icons.Rounded.ContentCopy, null) })
                                        if (!m.deleted) DropdownMenuItem({ Text("Forward") }, { menuFor = null; forward = listOf(m) }, leadingIcon = { Icon(Icons.Rounded.Shortcut, null) })
                                        if (m.from == uid && m.kind == "text" && !m.deleted && System.currentTimeMillis() - m.at < 48 * 3600_000L) DropdownMenuItem({ Text("Edit") }, {
                                            menuFor = null; editing = m; replyTo = null; text = TextFieldValue(m.text, TextRange(m.text.length))
                                        }, leadingIcon = { Icon(Icons.Rounded.Edit, null) })
                                        if (c != null && c.isAdmin(uid) && !m.deleted) DropdownMenuItem({ Text(if (c.pinned?.id == m.id) "Unpin" else "Pin") }, {
                                            menuFor = null; vm.launchSafe { SoulsRepo.pin(chatId, if (c.pinned?.id == m.id) null else m) }
                                        }, leadingIcon = { Icon(Icons.Rounded.PushPin, null) })
                                        if (!m.deleted && (m.hasFile || m.kind == "link" || m.kind == "folder" || firstUrl(m.text) != null)) DropdownMenuItem({ Text("Save to LinkBin") }, {
                                            menuFor = null; saveToLinkBin(m)
                                        }, leadingIcon = { Icon(Icons.Rounded.BookmarkAdd, null) })
                                        DropdownMenuItem({ Text("Select") }, { menuFor = null; selected = setOf(m.id) }, leadingIcon = { Icon(Icons.Rounded.SelectAll, null) })
                                        DropdownMenuItem({ Text("Delete") }, { menuFor = null; deleteAsk = listOf(m) }, leadingIcon = { Icon(Icons.Rounded.DeleteOutline, null, tint = MaterialTheme.colorScheme.error) })
                                        if (!m.deleted && m.from == uid && c != null && !c.isSaved && !c.isChannel) Text(
                                            if (c.seenBy(uid, m.at)) "✓✓ Seen" else if (c.seenByAny(uid, m.at)) "✓✓ Seen by some" else "✓ Sent",
                                            Modifier.padding(horizontal = 16.dp, vertical = 6.dp), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                if (showDown) SmallFloatingActionButton(
                    onClick = { scope.launch { listState.animateScrollToItem(0) } },
                    modifier = Modifier.align(Alignment.BottomEnd).padding(14.dp), shape = CircleShape, containerColor = MaterialTheme.colorScheme.surface
                ) { Icon(Icons.Rounded.KeyboardArrowDown, "Newest") }
            }

            // ------------------------------------------------ input
            Surface(color = if(local.mint) Color(0xFFF0FCF8) else MaterialTheme.colorScheme.surface.copy(alpha = 0.97f)) {
                Column(Modifier.fillMaxWidth().navigationBarsPadding()) {
                    val quote = editing ?: replyTo
                    AnimatedVisibility(quote != null) {
                        quote?.let { q ->
                            Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(if (editing != null) Icons.Rounded.Edit else Icons.AutoMirrored.Rounded.Reply, null, tint = MaterialTheme.colorScheme.primary)
                                Box(Modifier.padding(start = 10.dp).width(2.dp).height(34.dp).background(MaterialTheme.colorScheme.primary))
                                Column(Modifier.weight(1f).padding(start = 8.dp).clickable { jumpTo(q.id) }) {
                                    Text(if (editing != null) "Edit message" else "Reply to ${q.fromName}", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                    Text(q.preview(), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                IconButton(onClick = { if (editing != null) { editing = null; text = TextFieldValue("") } else replyTo = null }) { Icon(Icons.Rounded.Close, "Cancel") }
                            }
                        }
                    }
                    if (local.bar("compose")=="Quick" && c?.canPost(uid)==true && !recording && !blocked && editing==null) {
                        ComposeTools({repliesOpen=true},{
                            if(androidx.core.content.ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA)==android.content.pm.PackageManager.PERMISSION_GRANTED) launchCamera()
                            else camPerm.launch(Manifest.permission.CAMERA)
                        },{pickGallery.launch("image/*")},{pickFiles.launch("*/*")},{pollPick=true})
                    }
                    when {
                        c == null -> Spacer(Modifier.height(56.dp))
                        blocked -> TextButton(onClick = { local.toggleBlock(c.other(uid)) }, modifier = Modifier.fillMaxWidth().height(56.dp)) { Text("Unblock to send messages") }
                        !c.canPost(uid) -> TextButton(onClick = { local.toggleMute(chatId) }, modifier = Modifier.fillMaxWidth().height(56.dp)) { Text(if (muted) "Unmute" else "Mute") }
                        recording -> Row(Modifier.fillMaxWidth().height(60.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { stopRec(false) }) { Icon(Icons.Rounded.DeleteOutline, "Cancel", tint = MaterialTheme.colorScheme.error) }
                            Box(Modifier.size((10 + rec.level * 10).dp).clip(CircleShape).background(Color(0xFFE53935)))
                            Text("  " + dur(recSecs), fontWeight = FontWeight.SemiBold)
                            Text("  Recording…", Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                            Box(
                                Modifier.size(48.dp).clip(local.sendShape()).background(MaterialTheme.colorScheme.primary).clickable { stopRec(true) },
                                contentAlignment = Alignment.Center
                            ) { Icon(Icons.AutoMirrored.Rounded.Send, "Send voice", tint = MaterialTheme.colorScheme.onPrimary) }
                        }
                        else -> Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp), verticalAlignment = Alignment.Bottom) {
                            if(local.mint) IconButton(onClick = { attach=true }) { Icon(Icons.Rounded.AttachFile,"Attach",tint=MaterialTheme.colorScheme.primary) }
                            else IconButton(onClick = { if (emoji) emoji = false else { keyboard?.hide(); emoji = true } }) {
                                Icon(if (emoji) Icons.Rounded.Keyboard else Icons.Rounded.EmojiEmotions, "Emoji")
                            }
                            TextField(
                                text, { v ->
                                    text = v
                                    if (v.text.isNotBlank() && local.typing && System.currentTimeMillis() - lastTyping > 4_000) {
                                        lastTyping = System.currentTimeMillis(); scope.launch { SoulsRepo.typing(chatId) }
                                    }
                                },
                                Modifier.weight(1f).heightIn(min = 48.dp), placeholder = { Text(if (c.isChannel) "Broadcast" else if(local.mint) "Type a message…" else "Message", maxLines=1,overflow=TextOverflow.Ellipsis) }, maxLines = 6,
                                trailingIcon=if(local.mint) { {
                                    IconButton(onClick={if(emoji) emoji=false else {keyboard?.hide(); emoji=true}}) {
                                        Icon(if(emoji) Icons.Rounded.Keyboard else Icons.Rounded.EmojiEmotions,"Emoji",tint=MaterialTheme.colorScheme.primary)
                                    }
                                } } else null,
                                shape = RoundedCornerShape(when(local.bar("input")) {"Soft" -> 14.dp; "Square" -> 4.dp; else -> 24.dp}),
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = if (local.enterSends) ImeAction.Send else ImeAction.Default),
                                keyboardActions = KeyboardActions(onSend = { sendText() }),
                                colors = TextFieldDefaults.colors(focusedContainerColor=if(local.mint) Color.White else MaterialTheme.colorScheme.primary.copy(alpha=.09f),unfocusedContainerColor=if(local.mint) Color.White else MaterialTheme.colorScheme.primary.copy(alpha=.06f),focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent)
                            )
                            if (text.text.isBlank()) {
                                if(!local.mint) IconButton(onClick = { attach = true }) { Icon(Icons.Rounded.AttachFile, "Attach") }
                                Box(
                                    Modifier.padding(start = 2.dp, end = 4.dp).size(48.dp).clip(local.sendShape()).background(MaterialTheme.colorScheme.primary).clickable {
                                        if (androidx.core.content.ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED) startRec()
                                        else micPerm.launch(Manifest.permission.RECORD_AUDIO)
                                    },
                                    contentAlignment = Alignment.Center
                                ) { Icon(Icons.Rounded.Mic, "Voice message", tint = MaterialTheme.colorScheme.onPrimary) }
                            } else Box(
                                Modifier.padding(start = 6.dp, end = 4.dp).size(48.dp).clip(local.sendShape()).background(MaterialTheme.colorScheme.primary).clickable { sendText() },
                                contentAlignment = Alignment.Center
                            ) { Icon(if (editing != null) Icons.Rounded.Edit else Icons.AutoMirrored.Rounded.Send, "Send", tint = MaterialTheme.colorScheme.onPrimary) }
                        }
                    }
                    if (emoji && c?.canPost(uid) == true && !recording) EmojiPanel(local) { e ->
                        val t = text.text; val s = text.selection.start.coerceIn(0, t.length); val en = text.selection.end.coerceIn(0, t.length)
                        val nt = t.substring(0, s) + e + t.substring(en)
                        text = TextFieldValue(nt, TextRange(s + e.length))
                    }
                }
            }
        }
    }

    // ---------------------------------------------------------------- dialogs
    if (inkOpen) AlertDialog(onDismissRequest={inkOpen=false}, title={Text("This conversation")},
        text={ Column { StylePreview(local,chatId); InkPicker(local,chatId) } },
        confirmButton={TextButton(onClick={inkOpen=false}) { Text("Done") }})
    if (repliesOpen) AlertDialog(onDismissRequest={repliesOpen=false},title={Text("Insert a reply")},
        text={
            LazyColumn(Modifier.heightIn(max=320.dp)) {
                item { Text("Edit your replies in Themes & settings. Tap to insert, then review before sending.",fontSize=13.sp) }
                local.replies.lines().filter { it.isNotBlank() }.forEach { line ->
                    item {
                        TextButton(onClick={
                            val t = text.text + (if(text.text.isBlank()) "" else " ") + line
                            text=TextFieldValue(t,TextRange(t.length)); repliesOpen=false
                        }) { Text(line) }
                    }
                }
            }
        },confirmButton={TextButton(onClick={repliesOpen=false}) { Text("Close") }})
    if (attach) AttachSheet(onClose = { attach = false }) { k ->
        when (k) {
            "gallery" -> pickGallery.launch("image/*")
            "video" -> pickGallery.launch("video/*")
            "file" -> pickFiles.launch("*/*")
            "audio" -> pickFiles.launch("audio/*")
            "camera" -> if (androidx.core.content.ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA) == android.content.pm.PackageManager.PERMISSION_GRANTED) launchCamera() else camPerm.launch(Manifest.permission.CAMERA)
            "links" -> linkPick = true
            "library" -> libPick = true
            "location" -> locPerm.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
            "contact" -> contactPick = true
            "poll" -> pollPick = true
        }
    }
    pending?.let { items -> MediaSendDialog(items, onClose = { pending = null }) { cap -> pending = null; sendFiles(items, cap) } }
    if (linkPick) LinkPickerDialog(vm, onClose = { linkPick = false }) { picked, folder ->
        vm.launchSafe {
            if (folder != null) SoulsRepo.send(chatId, me, "folder", folder + "\n" + picked.joinToString("\n") { (t, u) -> "$t | $u" })
            else picked.forEach { (t, u) -> SoulsRepo.send(chatId, me, "link", t, mapOf("url" to u)) }
        }
    }
    if (libPick) LibraryPickerDialog(vm, onClose = { libPick = false }) { items -> if (items.isNotEmpty()) pending = items }
    if (contactPick) ContactPickerDialog(local, onClose = { contactPick = false }) { s ->
        vm.launchSafe { SoulsRepo.send(chatId, me, "contact", s.name, mapOf("url" to s.uid, "fileName" to s.code)) }
    }
    if (pollPick) PollDialog(onClose = { pollPick = false }) { q, opts -> vm.launchSafe { SoulsRepo.send(chatId, me, "poll", q, mapOf("options" to opts)) } }
    if (wallPick) WallpaperDialog(wall.substringBefore('?'), onPhoto = { wallPhoto.launch("image/*") }, onClose = { wallPick = false }) { k -> wall = k; local.setWallpaper(chatId, k) }
    forward?.let { list -> ForwardDialog("Forward ${list.size} message${if (list.size == 1) "" else "s"}", local, onClose = { forward = null }) { targets -> forwardTo(list, targets) } }
    viewer?.let { (m, f) -> MediaViewer(vm, m, f, onClose = { viewer = null }) { viewer = null; forward = listOf(m) } }
    deleteAsk?.let { list ->
        val canAll = c != null && !c.isSaved && list.all { it.from == uid && !it.deleted }
        AlertDialog(
            onDismissRequest = { deleteAsk = null },
            title = { Text(if (list.size == 1) "Delete message?" else "Delete ${list.size} messages?") },
            text = { Text(if (canAll) "Delete for everyone removes it from every phone in this chat." else "It will be removed from this phone.") },
            confirmButton = {
                Column(horizontalAlignment = Alignment.End) {
                    if (canAll) TextButton(onClick = {
                        deleteAsk = null; selected = emptySet()
                        vm.launchSafe { list.forEach { SoulsRepo.deleteForAll(chatId, it) }; c?.pinned?.let { p -> if (list.any { it.id == p.id }) SoulsRepo.pin(chatId, null) } }
                    }) { Text("Delete for everyone", color = MaterialTheme.colorScheme.error) }
                    TextButton(onClick = { local.hide(chatId, list.map { it.id }); deleteAsk = null; selected = emptySet() }) { Text(if (c?.isSaved == true) "Delete" else "Delete for me") }
                }
            },
            dismissButton = { TextButton(onClick = { deleteAsk = null }) { Text("Cancel") } }
        )
    }
    if (clearAsk) AlertDialog(
        onDismissRequest = { clearAsk = false },
        title = { Text("Clear history?") },
        text = { Text("Messages in this chat will be removed from this phone. Others still keep their copy.") },
        confirmButton = { TextButton(onClick = { local.clear(chatId); clearAsk = false }) { Text("Clear", color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onClick = { clearAsk = false }) { Text("Cancel") } }
    )
}
