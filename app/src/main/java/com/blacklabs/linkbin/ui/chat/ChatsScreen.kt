package com.blacklabs.linkbin.ui.chat

import com.blacklabs.linkbin.ui.theme.Studio
import com.blacklabs.linkbin.ui.theme.ornament

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import com.blacklabs.linkbin.ui.common.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.blacklabs.linkbin.Page
import com.blacklabs.linkbin.VaultViewModel
import com.blacklabs.linkbin.ui.common.LinkSoulsLogo
import com.blacklabs.linkbin.chat.Chat
import com.blacklabs.linkbin.chat.ChatRepo
import com.blacklabs.linkbin.chat.ChatUser
import com.blacklabs.linkbin.chat.Message
import com.blacklabs.linkbin.ui.common.AlertDialog
import com.blacklabs.linkbin.ui.common.sizeText
import com.blacklabs.linkbin.ui.settings.PageHeader
import com.blacklabs.linkbin.ui.theme.LocalLook
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.DateFormat
import java.util.Date

/** Chat looks: background and bubble colours. */
data class ChatTheme(val key: String, val label: String, val bg: List<Color>, val mine: Color, val theirs: Color, val mineText: Color, val theirsText: Color)

val ChatThemes = listOf(
    ChatTheme("app", "LinkBin", listOf(Color(0xFFF2F6F5), Color(0xFFF7F3EC)), Color(0xFF12857A), Color.White, Color.White, Color(0xFF1C2438)),
    ChatTheme("green", "Classic green", listOf(Color(0xFFECE5DD), Color(0xFFECE5DD)), Color(0xFFDCF8C6), Color.White, Color(0xFF111B21), Color(0xFF111B21)),
    ChatTheme("blue", "Messenger blue", listOf(Color.White, Color.White), Color(0xFF0A7CFF), Color(0xFFF0F0F0), Color.White, Color(0xFF050505)),
    ChatTheme("night", "Night", listOf(Color(0xFF0B141A), Color(0xFF111B21)), Color(0xFF005C4B), Color(0xFF202C33), Color(0xFFE9EDEF), Color(0xFFE9EDEF)),
    ChatTheme("sunset", "Sunset", listOf(Color(0xFFFFE5D0), Color(0xFFFFD1DC)), Color(0xFFE8561A), Color.White, Color.White, Color(0xFF2B1D16)),
    ChatTheme("ocean", "Ocean", listOf(Color(0xFFD7F0FF), Color(0xFFE6FFFA)), Color(0xFF1E6BD6), Color.White, Color.White, Color(0xFF0E2338)),
    ChatTheme("candy", "Candy", listOf(Color(0xFFFFE1EE), Color(0xFFE6E0FF)), Color(0xFFD6336C), Color.White, Color.White, Color(0xFF3A1A2A)),
    ChatTheme("forest", "Forest", listOf(Color(0xFF16301F), Color(0xFF1B3A2A)), Color(0xFF8BE3A8), Color(0xFF244634), Color(0xFF0F2419), Color(0xFFEAF5EE)),
    ChatTheme("amoled", "Black", listOf(Color.Black, Color.Black), Color(0xFF2B2B2B), Color(0xFF151515), Color.White, Color(0xFFDDDDDD)),
    ChatTheme("purple", "Purple", listOf(Color(0xFF2A1748), Color(0xFF11052C)), Color(0xFF9B6BFF), Color(0xFF3A2366), Color.White, Color(0xFFEDE7FF)),
    ChatTheme("paper", "Paper", listOf(Color(0xFFF6F1E7), Color(0xFFF2ECDF)), Color(0xFF8C6239), Color(0xFFFFFDF8), Color.White, Color(0xFF2B2722)),
    ChatTheme("mono", "Minimal", listOf(Color(0xFFF4F5F7), Color(0xFFF4F5F7)), Color(0xFF111827), Color.White, Color.White, Color(0xFF111827))
)

private fun themeOf(vm: VaultViewModel, chatId: String): ChatTheme {
    val k = vm.prefs.custom("chat.theme.$chatId", vm.prefs.custom("chat.theme", "app"))
    return ChatThemes.firstOrNull { it.key == k } ?: ChatThemes[0]
}

@Composable
private fun Avatar(name: String, photo: String, size: Int = 46) {
    val look = LocalLook.current
    Box(Modifier.size(size.dp).clip(CircleShape).background(Brush.linearGradient(listOf(look.accent, look.accent2))), contentAlignment = Alignment.Center) {
        Text(name.take(1).uppercase(), color = Color.White, fontWeight = FontWeight.Bold, fontSize = (size / 2.4).sp)
        if (photo.isNotBlank()) AsyncImage(photo, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
}

private fun time(t: Long): String = if (System.currentTimeMillis() - t < 20 * 3600_000L)
    DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(t)) else DateFormat.getDateInstance(DateFormat.SHORT).format(Date(t))

/** Chat: the list of conversations, and one conversation when [VaultViewModel.openChat] is set. */
@Composable
fun ChatsScreen(vm: VaultViewModel) {
    val ctx = LocalContext.current
    val prefs = vm.prefs
    val uid = ChatRepo.uid()
    val ready = ChatRepo.db() != null
    var me by remember { mutableStateOf(if (ready) ChatRepo.localMe(prefs.custom("profile.name", "")) else null) }
    var inboxFilter by remember { mutableStateOf("All") }
    var chats by remember { mutableStateOf<List<Chat>?>(null) }
    var error by remember { mutableStateOf("") }
    var setup by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(uid) {
        if (uid != null && ready) {
            me = ChatRepo.localMe(prefs.custom("profile.name", ""))
            setup = ChatRepo.check()
            if (setup == null) try { ChatRepo.ensureProfile(prefs.custom("profile.name", ""), "") } catch (_: Exception) { }
        }
    }
    DisposableEffect(uid, ready) {
        val reg = if (uid != null && ready) ChatRepo.listenChats({ list ->
            val blocked = prefs.custom("chat.blocked", "").split(',').toSet()
            chats = list.filter { c -> c.group || c.members.none { it in blocked && it != uid } }; error = ""
        }, { error = it }) else null
        onDispose { reg?.remove() }
    }
    val open = vm.openChat
    val openChat = chats?.firstOrNull { it.id == open }
    if (open != null && me != null) {
        ChatRoom(vm, open, openChat, me!!) { vm.openChat = null }
        return
    }
    BackHandler { vm.page = null }
    var newChat by remember { mutableStateOf(false) }
    var newGroup by remember { mutableStateOf(false) }
    var settings by remember { mutableStateOf(false) }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().statusBarsPadding()) {
                PageHeader("LinkSouls", "Messages and groups", onBack = { vm.page = null }) {
                    LinkSoulsLogo(Modifier.size(68.dp, 60.dp), "LinkSouls")
                    IconButton(onClick = { settings = true }) { Icon(Icons.Rounded.MoreVert, "Chat settings") }
                }
                when {
                    !ready -> Notice("Chat needs Firebase", "Firebase is not set up in this build. Add google-services.json and turn on Firestore Database in the Firebase console.")
                    uid == null -> {
                        Notice("Sign in to chat", "People find you by your email or your LinkBin code, so you need to sign in once.")
                        Button(onClick = { vm.page = Page.AUTH }, modifier = Modifier.padding(horizontal = 16.dp)) { Text("Sign in") }
                    }
                    else -> {
                        me?.let { m ->
                            Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
                                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text("Your LinkBin code", fontSize = 12.sp, color = MaterialTheme.colorScheme.onPrimaryContainer)
                                        Text(m.code, fontSize = 22.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp, color = MaterialTheme.colorScheme.onPrimaryContainer)
                                    }
                                    IconButton(onClick = {
                                        (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("code", m.code)); vm.say("Code copied")
                                    }) { Icon(Icons.Rounded.ContentCopy, "Copy") }
                                    IconButton(onClick = {
                                        ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain")
                                            .putExtra(Intent.EXTRA_TEXT, "Chat with me on LinkBin! My code is ${m.code}" + if (m.email.isNotBlank()) " (or find ${m.email})" else ""), "Share"))
                                    }) { Icon(Icons.Rounded.Share, "Share") }
                                }
                            }
                        }
                        setup?.let { problem ->
                            Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.errorContainer, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
                                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("Chat setup needed", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onErrorContainer)
                                    Text(problem, fontSize = 13.sp, color = MaterialTheme.colorScheme.onErrorContainer)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(onClick = {
                                            (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("rules", ChatRepo.RULES)); vm.say("Rules copied")
                                        }) { Text("Copy rules") }
                                        TextButton(onClick = { if (!com.blacklabs.linkbin.ui.web.WebAddons.openChromeTab(ctx, ChatRepo.consoleUrl())) vm.openWeb(ChatRepo.consoleUrl()) }) { Text("Open Firebase") }
                                        TextButton(onClick = { vm.launchSafe { setup = ChatRepo.check(); if (setup == null) vm.say("Chat is ready") } }) { Text("Check again") }
                                    }
                                }
                            }
                        }
                        if (error.isNotBlank()) {
                            val rules = error.contains("PERMISSION", true) || error.contains("permission", true)
                            Notice(
                                if (rules) "Firestore rules needed" else "Chat could not load",
                                if (rules) "In Firebase console → Firestore Database → Rules, paste the LinkBin rules (Chat ⋮ → Copy Firestore rules) and Publish." else error
                            )
                        }
                        com.blacklabs.linkbin.ui.common.ToolControls("${chats.orEmpty().count { it.unread(uid) }} unread", listOf("All", "Unread", "Groups", "Direct"), inboxFilter) { inboxFilter = it }
                        val list = chats?.filter { chat -> when (inboxFilter) {
                            "Unread" -> chat.unread(uid)
                            "Groups" -> chat.group
                            "Direct" -> !chat.group
                            else -> true
                        } }
                        when {
                            list == null && error.isBlank() -> Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                            list != null && list.isEmpty() && inboxFilter != "All" -> Notice("No matches", "Choose All to see every conversation.")
                            list.isNullOrEmpty() -> Notice("No chats yet", "Tap New chat and type a friend's LinkBin code or email.")
                            else -> LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 110.dp)) {
                                items(list, key = { it.id }) { c ->
                                    Row(
                                        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp).clip(RoundedCornerShape(20.dp)).background(if (c.unread(uid)) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer).clickable { vm.openChat = c.id }.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Avatar(c.titleFor(uid), c.photoFor(uid))
                                        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                                            Text(c.titleFor(uid), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(c.lastText, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                fontWeight = if (c.unread(uid)) FontWeight.Bold else FontWeight.Normal)
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            if (c.lastAt > 0) Text(time(c.lastAt), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            if (c.unread(uid)) Box(Modifier.padding(top = 4.dp).size(10.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (uid != null && ready && me != null) Column(Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(20.dp), horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ExtendedFloatingActionButton(onClick = { newGroup = true }, icon = { Icon(Icons.Rounded.GroupAdd, null) }, text = { Text("Group") })
                ExtendedFloatingActionButton(onClick = { newChat = true }, icon = { Icon(Icons.Rounded.PersonAdd, null) }, text = { Text("New chat") })
            }
        }
    }

    if (newChat) FindPeopleDialog(vm, group = false, onClose = { newChat = false }) { people, _ ->
        val m = me ?: return@FindPeopleDialog
        val other = people.firstOrNull() ?: return@FindPeopleDialog
        vm.launchSafe { vm.openChat = ChatRepo.openDirect(m, other) }
    }
    if (newGroup) FindPeopleDialog(vm, group = true, onClose = { newGroup = false }) { people, title ->
        val m = me ?: return@FindPeopleDialog
        vm.launchSafe { vm.openChat = ChatRepo.createGroup(m, title, people) }
    }
    if (settings) {
        var notify by remember { mutableStateOf(prefs.custom("chat.notify", "1") == "1") }
        var theme by remember { mutableStateOf(prefs.custom("chat.theme", "app")) }
        var name by remember { mutableStateOf(prefs.custom("profile.name", me?.name ?: "")) }
        var bubble by remember { mutableStateOf(prefs.custom("chat.bubble", "round")) }
        var textSize by remember { mutableStateOf(prefs.custom("chat.text", "m")) }
        var enterSend by remember { mutableStateOf(prefs.custom("chat.enter", "") == "1") }
        var ticks by remember { mutableStateOf(prefs.custom("chat.ticks", "1") == "1") }
        AlertDialog(
            onDismissRequest = { settings = false },
            title = { Text("Chat settings") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("New message alerts (checked about every 15 min)", Modifier.weight(1f), fontSize = 14.sp)
                        Switch(checked = notify, onCheckedChange = { notify = it; prefs.saveCustom("chat.notify", if (it) "1" else "0") })
                    }
                    Text("Your name in chats", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(name, { name = it }, singleLine = true, modifier = Modifier.weight(1f))
                        TextButton(onClick = {
                            prefs.saveCustom("profile.name", name.trim()); me = ChatRepo.localMe(name.trim())
                            vm.launchSafe { ChatRepo.ensureProfile(name.trim(), ""); vm.say("Name saved") }
                        }) { Text("Save") }
                    }
                    Text("Default chat theme", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp))
                    ThemeChips(theme) { theme = it; prefs.saveCustom("chat.theme", it) }
                    Text("Bubbles", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp))
                    androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("round" to "Round", "tail" to "With tail", "square" to "Square", "pill" to "Pill").forEach { (k, l) ->
                            FilterChip(selected = bubble == k, onClick = { bubble = k; prefs.saveCustom("chat.bubble", k) }, label = { Text(l) })
                        }
                    }
                    Text("Text size", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("s" to "Small", "m" to "Normal", "l" to "Large").forEach { (k, l) ->
                            FilterChip(selected = textSize == k, onClick = { textSize = k; prefs.saveCustom("chat.text", k) }, label = { Text(l) })
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Enter key sends", Modifier.weight(1f), fontSize = 14.sp)
                        Switch(checked = enterSend, onCheckedChange = { enterSend = it; prefs.saveCustom("chat.enter", if (it) "1" else "0") })
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Show seen ticks", Modifier.weight(1f), fontSize = 14.sp)
                        Switch(checked = ticks, onCheckedChange = { ticks = it; prefs.saveCustom("chat.ticks", if (it) "1" else "0") })
                    }
                    val blocked = prefs.custom("chat.blocked", "").split(',').filter { it.isNotBlank() }
                    if (blocked.isNotEmpty()) TextButton(onClick = { prefs.saveCustom("chat.blocked", ""); vm.say("Unblocked ${blocked.size} people") }) { Text("Unblock everyone (${blocked.size})") }
                    TextButton(onClick = { vm.launchSafe { setup = ChatRepo.check(); vm.say(setup ?: "Chat is connected and ready") } }) { Text("Check chat setup") }
                    TextButton(onClick = {
                        (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("rules", ChatRepo.RULES))
                        vm.say("Firestore rules copied — paste them in Firebase console → Firestore Database → Rules")
                    }) { Text("Copy Firestore rules (for setup)") }
                }
            },
            confirmButton = { TextButton(onClick = { settings = false }) { Text("Done") } }
        )
    }
}

@Composable
private fun Notice(title: String, text: String) {
    Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, fontWeight = FontWeight.Bold, fontSize = 17.sp, textAlign = TextAlign.Center)
        Text(text, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
    }
}

@Composable
private fun ThemeChips(value: String, onPick: (String) -> Unit) {
    androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        ChatThemes.forEach { t ->
            FilterChip(selected = value == t.key, onClick = { onPick(t.key) }, label = { Text(t.label) }, leadingIcon = {
                Box(Modifier.size(14.dp).clip(CircleShape).background(t.mine))
            })
        }
    }
}

/** Find people by LinkBin code or email (one for a chat, several for a group). */
@Composable
private fun FindPeopleDialog(vm: VaultViewModel, group: Boolean, onClose: () -> Unit, onDone: (List<ChatUser>, String) -> Unit) {
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    var found by remember { mutableStateOf(listOf<ChatUser>()) }
    var busy by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(if (group) "New group" else "New chat") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (group) OutlinedTextField(title, { title = it }, singleLine = true, label = { Text("Group name") })
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(query, { query = it }, singleLine = true, label = { Text("LinkBin code or email") }, modifier = Modifier.weight(1f))
                    TextButton(onClick = {
                        busy = true; note = ""
                        scope.launch {
                            val u = try { ChatRepo.find(query) } catch (e: Exception) { null }
                            busy = false
                            when {
                                u == null -> note = "Nobody found. They need to open LinkBin Chat once after signing in."
                                u.uid == ChatRepo.uid() -> note = "That's you"
                                else -> { found = if (group) (found + u).distinctBy { it.uid } else listOf(u); query = "" }
                            }
                        }
                    }, enabled = query.isNotBlank() && !busy) { Text("Find") }
                }
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                if (note.isNotBlank()) Text(note, fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
                found.forEach { u ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Avatar(u.name, u.photo, 34)
                        Text("  " + u.name, Modifier.weight(1f), maxLines = 1)
                        if (group) TextButton(onClick = { found = found - u }) { Text("Remove") }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onDone(found, title); onClose() }, enabled = found.isNotEmpty()) { Text(if (group) "Make group" else "Start chat") }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("Cancel") } }
    )
}

/** One conversation. */
@Composable
private fun ChatRoom(vm: VaultViewModel, chatId: String, chat: Chat?, me: ChatUser, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var messages by remember { mutableStateOf<List<Message>>(emptyList()) }
    var text by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf<Float?>(null) }
    var menu by remember { mutableStateOf(false) }
    var themeAsk by remember { mutableStateOf(false) }
    var pickLinks by remember { mutableStateOf(false) }
    var action by remember { mutableStateOf<Message?>(null) }
    var themeKey by remember { mutableStateOf(themeOf(vm, chatId).key) }
    val theme = ChatThemes.firstOrNull { it.key == themeKey } ?: ChatThemes[0]
    val list = rememberLazyListState()
    DisposableEffect(chatId) {
        val reg = ChatRepo.listenMessages(chatId, { list ->
            val cleared = vm.prefs.custom("chat.clear.$chatId", "0").toLongOrNull() ?: 0L
            messages = list.filter { it.at > cleared }
        }, { vm.say("Chat: $it") })
        onDispose { reg?.remove() }
    }
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) { list.scrollToItem(messages.size - 1); ChatRepo.markRead(chatId) }
    }
    BackHandler { onBack() }
    val attach = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            for (u in uris) {
                val (file, name, mime) = withContext(Dispatchers.IO) { copyIn(ctx, u) } ?: continue
                if (file.length() > ChatRepo.MAX_FILE && !mime.startsWith("image/")) { vm.say("$name is bigger than 15 MB — share big files as a link"); continue }
                sending = 0f
                val ok = try { ChatRepo.sendFile(chatId, me, file, name, mime) { sending = it } } catch (e: Exception) { false }
                sending = null
                file.delete()
                if (!ok) vm.say("Could not send $name")
            }
        }
    }
    val title = chat?.titleFor(me.uid) ?: "Chat"

    Column(Modifier.fillMaxSize().background(Brush.verticalGradient(theme.bg)).statusBarsPadding().navigationBarsPadding().imePadding()) {
        Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 2.dp) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
                Avatar(title, chat?.photoFor(me.uid) ?: "", 38)
                Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                    Text(title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (chat?.group == true) Text(chat.names.values.joinToString(", "), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Box {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, "More") }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text("Chat theme") }, onClick = { menu = false; themeAsk = true })
                        DropdownMenuItem(text = { Text("Share links from LinkBin") }, onClick = { menu = false; pickLinks = true })
                        DropdownMenuItem(text = { Text("Clear chat on this phone") }, onClick = {
                            menu = false; vm.prefs.saveCustom("chat.clear.$chatId", System.currentTimeMillis().toString()); messages = emptyList()
                        })
                        if (chat?.group == true) DropdownMenuItem(text = { Text("Members (${chat.members.size})") }, onClick = { menu = false; vm.say(chat.names.values.joinToString(", ")) })
                        if (chat != null && !chat.group) DropdownMenuItem(text = { Text("Block") }, onClick = {
                            menu = false
                            val other = chat.members.firstOrNull { it != me.uid } ?: ""
                            vm.prefs.saveCustom("chat.blocked", (vm.prefs.custom("chat.blocked", "").split(',').filter { it.isNotBlank() } + other).joinToString(","))
                            vm.say("Blocked. You won't see this chat."); onBack()
                        })
                        if (chat?.group == true) DropdownMenuItem(text = { Text("Leave group") }, onClick = { menu = false; scope.launch { ChatRepo.leave(chatId); onBack() } })
                    }
                }
            }
        }
        sending?.let { LinearProgressIndicator(progress = { it }, modifier = Modifier.fillMaxWidth()) }
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = list, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            items(messages, key = { it.id }) { m ->
                Bubble(vm, chatId, m, m.from == me.uid, chat, me.uid, theme) { action = m }
            }
        }
        Row(Modifier.fillMaxWidth().padding(6.dp), verticalAlignment = Alignment.Bottom) {
            IconButton(onClick = { attach.launch(arrayOf("*/*")) }) { Icon(Icons.Rounded.AttachFile, "Attach") }
            IconButton(onClick = { pickLinks = true }) { Icon(Icons.Rounded.Bookmarks, "Share links from LinkBin") }
            val enterSends = vm.prefs.custom("chat.enter", "") == "1"
            TextField(
                text, { v ->
                    if (enterSends && v.endsWith("\n") && v.trim().isNotEmpty()) {
                        val t = v.trim(); text = ""
                        val isLink = (t.startsWith("http://") || t.startsWith("https://")) && !t.contains(' ')
                        scope.launch { try { ChatRepo.send(chatId, me, if (isLink) "link" else "text", t, if (isLink) t else "") } catch (e: Exception) { vm.say("Not sent") } }
                    } else text = v
                }, placeholder = { Text("Message") }, maxLines = 5,
                colors = TextFieldDefaults.colors(focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).clip(RoundedCornerShape(24.dp))
            )
            IconButton(onClick = {
                val t = text.trim()
                if (t.isNotEmpty()) {
                    text = ""
                    val isLink = (t.startsWith("http://") || t.startsWith("https://")) && !t.contains(' ')
                    scope.launch { try { ChatRepo.send(chatId, me, if (isLink) "link" else "text", t, if (isLink) t else "") } catch (e: Exception) { vm.say("Not sent: ${e.message}") } }
                }
            }) { Icon(Icons.AutoMirrored.Rounded.Send, "Send", tint = MaterialTheme.colorScheme.primary) }
        }
    }

    if (themeAsk) {
        AlertDialog(
            onDismissRequest = { themeAsk = false },
            title = { Text("Theme for this chat") },
            text = { ThemeChips(themeKey) { themeKey = it; vm.prefs.saveCustom("chat.theme.$chatId", it) } },
            confirmButton = { TextButton(onClick = { themeAsk = false }) { Text("Done") } }
        )
    }
    if (pickLinks) LinkPicker(vm, onClose = { pickLinks = false }) { picked, asFolder ->
        scope.launch {
            try {
                if (asFolder != null) {
                    ChatRepo.send(chatId, me, "folder", asFolder + "\n" + picked.joinToString("\n") { (t, u) -> "$t | $u" })
                } else picked.forEach { (t, u) -> ChatRepo.send(chatId, me, "link", t, u) }
            } catch (e: Exception) { vm.say("Not sent") }
        }
    }
    var styleMessage by remember { mutableStateOf<String?>(null) }
    styleMessage?.let { key ->
        com.blacklabs.linkbin.ui.home.StylePicker(vm.prefs, key) { styleMessage = null }
    }
    action?.let { m ->
        AlertDialog(
            onDismissRequest = { action = null },
            title = { Text(m.fromName.ifBlank { "Message" }) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    if (m.id.isNotBlank()) TextButton(onClick = {
                        action = null
                        styleMessage = "bubble.message.$chatId.${m.id}"
                    }) { Text("Style this bubble") }
                    if (m.text.isNotBlank()) TextButton(onClick = {
                        (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("message", m.text)); action = null; vm.say("Copied")
                    }) { Text("Copy text") }
                    if (m.url.isNotBlank()) TextButton(onClick = { action = null; vm.openEditor(null, m.url) }) { Text("Save link to LinkBin") }
                    if (m.kind == "folder") TextButton(onClick = {
                        action = null
                        val lines = m.text.lines()
                        vm.saveLinks(lines.drop(1).mapNotNull { l -> l.split(" | ").takeIf { it.size == 2 }?.let { it[0] to it[1] } }, lines.firstOrNull()?.ifBlank { "From chat" } ?: "From chat")
                    }) { Text("Save all links as a bin") }
                    if (m.parts > 0) TextButton(onClick = {
                        action = null
                        scope.launch { ChatRepo.download(ctx, chatId, m)?.let { vm.saveChatFile(ctx, it, m.fileName, m.mime, open = false) } ?: vm.say("Download failed") }
                    }) { Text("Save file to LinkBin") }
                    if (m.from == me.uid && !m.deleted) TextButton(onClick = { action = null; scope.launch { ChatRepo.deleteMessage(chatId, m) } }) {
                        Text("Delete for everyone", color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = { TextButton(onClick = { action = null }) { Text("Close") } }
        )
    }
}

private fun copyIn(ctx: Context, uri: Uri): Triple<File, String, String>? = try {
    var name = "file"
    ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c -> if (c.moveToFirst()) name = c.getString(0) ?: name }
    val mime = ctx.contentResolver.getType(uri) ?: "application/octet-stream"
    val f = File(ctx.cacheDir, "chat-out/" + System.nanoTime()).apply { parentFile?.mkdirs() }
    ctx.contentResolver.openInputStream(uri)?.use { i -> f.outputStream().use { i.copyTo(it) } }
    Triple(f, name, mime)
} catch (e: Exception) { null }

@Composable
private fun Bubble(vm: VaultViewModel, chatId: String, m: Message, mine: Boolean, chat: Chat?, me: String, theme: ChatTheme, onLong: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val bg = if (mine) theme.mine else theme.theirs
    val fg = if (mine) theme.mineText else theme.theirsText
    val bubbleStyle = vm.prefs.custom("chat.bubble", "round")
    val size = when (vm.prefs.custom("chat.text", "m")) { "s" -> 13.sp; "l" -> 18.sp; else -> 15.sp }
    val ticksOn = vm.prefs.custom("chat.ticks", "1") == "1"
    val specific = vm.prefs.custom("bubble.message.$chatId.${m.id}", "inherit")
    val art = Studio.parse(if (specific == "inherit") {
        vm.prefs.custom(if (mine) "bubble.sent" else "bubble.received", "theme")
    } else specific)
    val shape = art?.shape ?: when (bubbleStyle) {
        "square" -> RoundedCornerShape(6.dp)
        "pill" -> RoundedCornerShape(24.dp)
        "tail" -> RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = if (mine) 18.dp else 2.dp, bottomEnd = if (mine) 2.dp else 18.dp)
        else -> RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = if (mine) 18.dp else 6.dp, bottomEnd = if (mine) 6.dp else 18.dp)
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
        Column(
            Modifier.widthIn(max = 300.dp)
                .clip(shape)
                .background(bg).ornament(art, fg)
                .combinedClickable(onClick = {
                    when {
                        m.url.isNotBlank() -> vm.openWeb(m.url)
                        m.parts > 0 && !m.uploading -> scope.launch {
                            val f = ChatRepo.download(ctx, chatId, m)
                            if (f != null) vm.saveChatFile(ctx, f, m.fileName, m.mime, open = true) else vm.say("Download failed")
                        }
                    }
                }, onLongClick = onLong)
                .padding(horizontal = if (art == null) 12.dp else 18.dp, vertical = 8.dp)
        ) {
            if (chat?.group == true && !mine) Text(m.fromName, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = fg.copy(alpha = 0.75f))
            when {
                m.deleted -> Text("This message was deleted", color = fg.copy(alpha = 0.6f), fontSize = 13.sp)
                m.kind == "image" -> {
                    val file by produceState<File?>(null, m.id, m.uploading) { if (!m.uploading) value = ChatRepo.download(ctx, chatId, m) }
                    Box(Modifier.size(220.dp).clip(RoundedCornerShape(12.dp)).background(Color.Black.copy(alpha = 0.08f)), contentAlignment = Alignment.Center) {
                        val f = file
                        if (f != null) AsyncImage(f, m.fileName, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) else CircularProgressIndicator(Modifier.size(24.dp))
                    }
                }
                m.kind == "file" -> Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Description, null, tint = fg)
                    Column(Modifier.padding(start = 8.dp)) {
                        Text(m.fileName, color = fg, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(if (m.uploading) "Sending…" else sizeText(m.fileSize) + " · tap to open", color = fg.copy(alpha = 0.7f), fontSize = 11.sp)
                    }
                }
                m.kind == "folder" -> {
                    val lines = m.text.lines()
                    Text("📁 " + (lines.firstOrNull() ?: "Folder"), color = fg, fontWeight = FontWeight.Bold)
                    lines.drop(1).take(8).forEach { l -> Text("• " + l.substringBefore(" | "), color = fg, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    if (lines.size > 9) Text("+${lines.size - 9} more · hold to save all", color = fg.copy(alpha = 0.7f), fontSize = 11.sp)
                }
                m.kind == "link" -> {
                    Text(m.text.ifBlank { m.url }, color = fg, fontWeight = FontWeight.Medium)
                    if (m.url != m.text) Text(m.url, color = fg.copy(alpha = 0.75f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                else -> Text(m.text, color = fg, fontSize = size)
            }
            Row(Modifier.align(Alignment.End), verticalAlignment = Alignment.CenterVertically) {
                Text(time(m.at), color = fg.copy(alpha = 0.6f), fontSize = 10.sp)
                if (mine && ticksOn) {
                    val seen = chat != null && chat.members.filter { it != me }.any { (chat.read[it] ?: 0L) >= m.at }
                    Icon(if (seen) Icons.Rounded.DoneAll else Icons.Rounded.Done, if (seen) "Seen" else "Sent", tint = if (seen) Color(0xFF34B7F1) else fg.copy(alpha = 0.6f), modifier = Modifier.padding(start = 3.dp).size(14.dp))
                }
            }
        }
    }
}

/** Pick links from LinkBin to send (one by one, or together as a folder). */
@Composable
private fun LinkPicker(vm: VaultViewModel, onClose: () -> Unit, onSend: (List<Pair<String, String>>, String?) -> Unit) {
    val links by vm.allLinks.collectAsStateWithLifecycle()
    val folders by vm.folders.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf("") }
    var folder by remember { mutableStateOf<Long?>(null) }
    var picked by remember { mutableStateOf(setOf<Long>()) }
    val shown = links.filter { (folder == null || it.folderId == folder) && (query.isBlank() || it.title.contains(query, true) || it.url.contains(query, true)) }.take(300)
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Share from LinkBin") },
        text = {
            Column {
                OutlinedTextField(query, { query = it }, singleLine = true, placeholder = { Text("Search links") }, modifier = Modifier.fillMaxWidth())
                androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(vertical = 6.dp)) {
                    item { FilterChip(selected = folder == null, onClick = { folder = null }, label = { Text("All") }) }
                    items(folders.size) { i -> val f = folders[i]; FilterChip(selected = folder == f.id, onClick = { folder = f.id; picked = links.filter { it.folderId == f.id }.map { it.id }.toSet() }, label = { Text(f.name) }) }
                }
                LazyColumn(Modifier.heightIn(max = 340.dp)) {
                    items(shown, key = { it.id }) { l ->
                        Row(Modifier.fillMaxWidth().clickable { picked = if (l.id in picked) picked - l.id else picked + l.id }, verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = l.id in picked, onCheckedChange = { picked = if (it) picked + l.id else picked - l.id })
                            Column(Modifier.weight(1f)) {
                                Text(l.title.ifBlank { l.url }, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 14.sp)
                                Text(l.domain, maxLines = 1, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Row {
                val chosen = links.filter { it.id in picked }.map { it.title.ifBlank { it.url } to it.url }
                if (folder != null) TextButton(onClick = { onSend(chosen, folders.firstOrNull { it.id == folder }?.name ?: "Folder"); onClose() }, enabled = chosen.isNotEmpty()) { Text("Send as folder") }
                TextButton(onClick = { onSend(chosen, null); onClose() }, enabled = chosen.isNotEmpty()) { Text("Send ${chosen.size}") }
            }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("Cancel") } }
    )
}
