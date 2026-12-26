package com.blacklabs.linkbin.ui.chat

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.QrCode
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import com.blacklabs.linkbin.Page
import com.blacklabs.linkbin.VaultViewModel
import com.blacklabs.linkbin.chat.Chat
import com.blacklabs.linkbin.chat.ChatRepo
import com.blacklabs.linkbin.chat.ChatUser
import com.blacklabs.linkbin.chat.SoulStatus
import com.blacklabs.linkbin.ui.common.AlertDialog
import com.blacklabs.linkbin.ui.common.ChatMark
import com.blacklabs.linkbin.ui.common.Icon
import com.blacklabs.linkbin.ui.common.ToolPill
import com.blacklabs.linkbin.ui.settings.PageHeader
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val SoulFilters = listOf("All", "Unread", "Groups", "Direct", "Channels")

/** LinkSouls: the list of conversations, and one conversation when [VaultViewModel.openChat] is set. */
@Composable
fun ChatsScreen(vm: VaultViewModel) {
    val ctx = LocalContext.current
    val prefs = vm.prefs
    val scope = rememberCoroutineScope()
    val uid = ChatRepo.uid()
    val ready = ChatRepo.db() != null
    var me by remember { mutableStateOf(if (ready) ChatRepo.localMe(prefs.custom("profile.name", "")) else null) }
    var filter by remember { mutableStateOf("All") }
    var query by remember { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }
    var showArchived by remember { mutableStateOf(false) }
    var chats by remember { mutableStateOf<List<Chat>?>(null) }
    var statuses by remember { mutableStateOf<List<SoulStatus>>(emptyList()) }
    var error by remember { mutableStateOf("") }
    var setup by remember { mutableStateOf<String?>(null) }
    var profile by remember { mutableStateOf(false) }
    var refreshTick by remember { mutableStateOf(0) }
    var unreadCounts by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }

    LaunchedEffect(uid) {
        if (uid != null && ready) {
            me = ChatRepo.localMe(prefs.custom("profile.name", ""))
            setup = ChatRepo.check()
            if (setup == null) {
                try {
                    ChatRepo.ensureProfile(prefs.custom("profile.name", ""), prefs.custom("profile.photo", ""))
                    ChatRepo.me()?.let { fresh -> me = fresh }
                } catch (_: Exception) { }
            }
        }
    }
    // Presence heartbeat while LinkSouls is open.
    DisposableEffect(uid, ready) {
        onDispose {
            if (uid != null && ready) scope.launch {
                ChatRepo.setPresence(false, prefs.custom("chat.privacy.hideLastSeen", "0") == "1")
            }
        }
    }
    LaunchedEffect(uid, ready) {
        if (uid != null && ready) {
            while (true) {
                ChatRepo.setPresence(true, prefs.custom("chat.privacy.hideLastSeen", "0") == "1")
                delay(45_000)
            }
        }
    }
    DisposableEffect(uid, ready) {
        val reg = if (uid != null && ready) ChatRepo.listenChats({ list ->
            val blocked = SoulLocal.all(prefs, SoulLocal.BLOCKED)
            chats = list.filter { c -> c.group || c.channel || c.members.none { it in blocked && it != uid } }
            error = ""
            // Mark everything as delivered (drives the sender's double tick).
            list.filter { it.lastFrom != uid && it.lastAt > (it.delivered[uid] ?: 0L) }
                .forEach { c -> scope.launch { ChatRepo.markDelivered(c.id) } }
        }, { error = it }) else null
        val statusReg = if (uid != null && ready) ChatRepo.listenStatus { statuses = it } else null
        onDispose { reg?.remove(); statusReg?.remove() }
    }
    LaunchedEffect(chats, uid) {
        val list = chats ?: return@LaunchedEffect
        val meId = uid ?: return@LaunchedEffect
        val counts = mutableMapOf<String, Int>()
        list.filter { SoulLocal.unread(prefs, it, meId) }.take(30).forEach { c ->
            val since = maxOf(c.read[meId] ?: 0L, SoulLocal.localRead(prefs, c.id))
            counts[c.id] = maxOf(1, ChatRepo.unreadCount(c.id, meId, since))
        }
        unreadCounts = counts
    }

    val open = vm.openChat
    val openChat = chats?.firstOrNull { it.id == open }
    if (open != null && me != null) {
        ChatRoom(vm, open, openChat, me!!, chats.orEmpty()) { vm.openChat = null }
        return
    }
    if (profile && me != null) {
        LinkSoulsProfile(vm, me!!, chats.orEmpty()) { profile = false }
        return
    }
    val shellBack = com.blacklabs.linkbin.ui.nav.LocalShellBack.current
    com.blacklabs.linkbin.InnerBackHandler(searching || query.isNotEmpty() || showArchived || filter != "All") {
        when {
            searching || query.isNotEmpty() -> { searching = false; query = "" }
            showArchived -> showArchived = false
            else -> filter = "All"
        }
    }

    var newChat by remember { mutableStateOf(false) }
    var newGroup by remember { mutableStateOf(false) }
    var newChannel by remember { mutableStateOf(false) }
    var joinCode by remember { mutableStateOf(false) }
    var fabMenu by remember { mutableStateOf(false) }
    var qrAsk by remember { mutableStateOf(false) }
    var statusAsk by remember { mutableStateOf(false) }
    var viewStatus by remember { mutableStateOf<SoulStatus?>(null) }
    var onboarded by remember { mutableStateOf(prefs.custom("linksouls.onboarded", "0") == "1") }
    val totalUnread = chats.orEmpty().count { uid != null && SoulLocal.unread(prefs, it, uid) }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().statusBarsPadding()) {
                PageHeader(
                    "LinkSouls",
                    if (totalUnread > 0) "$totalUnread unread · chat by Soul ID, no phone number needed"
                    else "Chat with other LinkBin users by Soul ID. No phone number needed.",
                    onBack = { shellBack?.invoke() }
                ) {
                    ChatMark(Modifier.size(64.dp), "LinkSouls")
                    IconButton(onClick = { searching = !searching; if (!searching) query = "" }) {
                        Icon(Icons.Rounded.Search, "Search chats")
                    }
                    Box {
                        IconButton(onClick = { fabMenu = true }) { Icon(Icons.Rounded.MoreVert, "LinkSouls menu") }
                        DropdownMenu(expanded = fabMenu, onDismissRequest = { fabMenu = false }) {
                            DropdownMenuItem(text = { Text("Profile & settings") },
                                leadingIcon = { Icon(Icons.Rounded.Person, null) },
                                onClick = { fabMenu = false; profile = true })
                            DropdownMenuItem(text = { Text("New group") },
                                leadingIcon = { Icon(Icons.Rounded.GroupAdd, null) },
                                onClick = { fabMenu = false; newGroup = true })
                            DropdownMenuItem(text = { Text("New channel") },
                                leadingIcon = { Icon(Icons.Rounded.Campaign, null) },
                                onClick = { fabMenu = false; newChannel = true })
                            DropdownMenuItem(text = { Text("Join with invite code") },
                                leadingIcon = { Icon(Icons.Rounded.Link, null) },
                                onClick = { fabMenu = false; joinCode = true })
                            DropdownMenuItem(text = { Text("Archived chats") },
                                leadingIcon = { Icon(Icons.Rounded.Archive, null) },
                                onClick = { fabMenu = false; showArchived = !showArchived })
                            DropdownMenuItem(text = { Text("Copy Firestore rules (setup)") }, onClick = {
                                fabMenu = false
                                copyText(ctx, "rules", ChatRepo.RULES)
                                vm.say("Firestore rules copied — paste in Firebase console → Firestore Database → Rules → Publish")
                            })
                        }
                    }
                }
                when {
                    !ready -> SoulSetupCard(
                        title = "LinkSouls is almost ready",
                        body = "LinkSouls chat and your Soul ID live online, and this copy of LinkBin was built " +
                            "without the online service — so chat can't connect yet. Nothing is wrong with your " +
                            "phone, and the rest of LinkBin works fully offline.",
                        steps = listOf(
                            "Install the official LinkBin build — it includes the online service.",
                            "Sign in once with Google or your email.",
                            "Your Soul ID appears here, and friends can find you by it — no phone number needed."
                        ),
                        primaryLabel = "Back to LinkBin",
                        onPrimary = { vm.page = null }
                    )
                    uid == null -> SoulSetupCard(
                        title = "Sign in to LinkSouls",
                        body = "People find you by your Soul ID, @username or email, so you sign in once to claim " +
                            "yours. No phone number needed, and everything else in LinkBin keeps working offline.",
                        steps = listOf(
                            "Sign in with Google or your email.",
                            "Pick your @username — your Soul ID is created for you.",
                            "Share your Soul ID or QR so friends can start a chat."
                        ),
                        primaryLabel = "Sign in",
                        onPrimary = { vm.page = Page.AUTH }
                    )
                    else -> {
                        if (!onboarded) {
                            Surface(
                                shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)
                            ) {
                                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("Welcome to LinkSouls", fontWeight = FontWeight.Bold, fontSize = 17.sp, color = MaterialTheme.colorScheme.onPrimaryContainer)
                                    Text(
                                        "LinkSouls — chat with other LinkBin users by Soul ID. No phone number needed.\n" +
                                            "• Your Soul ID below is your address — share it or its QR.\n" +
                                            "• Add people by Soul ID or @username, make groups and channels.\n" +
                                            "• Send links from LinkBin, files, photos and voice notes.\n" +
                                            "Your old chats, groups and code keep working — only the name is new.",
                                        fontSize = 13.sp, color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    Button(onClick = {
                                        onboarded = true
                                        prefs.saveCustom("linksouls.onboarded", "1")
                                    }) { Text("Got it") }
                                }
                            }
                        }
                        me?.let { m ->
                            SoulIdCard(m.code, m.username,
                                onCopy = { vm.say("Soul ID copied") },
                                onShare = { shareText(ctx, "Chat with me on LinkSouls! Open LinkBin → LinkSouls → New chat and enter my Soul ID ${m.code}" + if (m.username.isNotBlank()) " (or find @${m.username})" else "") },
                                onQr = { qrAsk = true })
                        }
                        setup?.let { problem ->
                            Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.errorContainer, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
                                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("LinkSouls setup needed", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onErrorContainer)
                                    Text(problem, fontSize = 13.sp, color = MaterialTheme.colorScheme.onErrorContainer)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(onClick = {
                                            copyText(ctx, "rules", ChatRepo.RULES); vm.say("Rules copied")
                                        }) { Text("Copy rules") }
                                        TextButton(onClick = { if (!com.blacklabs.linkbin.ui.web.WebAddons.openChromeTab(ctx, ChatRepo.consoleUrl())) vm.openWeb(ChatRepo.consoleUrl()) }) { Text("Open Firebase") }
                                        TextButton(onClick = { vm.launchSafe { setup = ChatRepo.check(); if (setup == null) vm.say("LinkSouls is ready") } }) { Text("Check again") }
                                    }
                                }
                            }
                        }
                        if (error.isNotBlank()) {
                            val rules = error.contains("PERMISSION", true) || error.contains("permission", true)
                            SoulNotice(
                                if (rules) "Firestore rules needed" else "LinkSouls could not load",
                                if (rules) "In Firebase console → Firestore Database → Rules, paste the LinkSouls rules (LinkSouls ⋮ → Copy Firestore rules) and Publish." else error
                            )
                        }
                        if (searching) {
                            OutlinedTextField(query, { query = it }, singleLine = true,
                                placeholder = { Text("Search chats, groups, channels") },
                                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                                trailingIcon = {
                                    IconButton(onClick = { query = ""; searching = false }) { Icon(Icons.Rounded.Close, "Close search") }
                                },
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp))
                        }
                        StatusRow(vm, me, chats.orEmpty(), statuses,
                            onAddStatus = { statusAsk = true },
                            onView = { viewStatus = it })
                        Row(
                            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("$totalUnread unread", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, modifier = Modifier.padding(end = 4.dp))
                            SoulFilters.forEach { f ->
                                ToolPill(selected = filter == f && !showArchived, onClick = { filter = f; showArchived = false }, label = { Text(f) })
                            }
                            val archivedCount = chats.orEmpty().count { SoulLocal.contains(prefs, SoulLocal.ARCHIVED, it.id) }
                            if (archivedCount > 0) ToolPill(selected = showArchived, onClick = { showArchived = !showArchived },
                                label = { Text("Archived ($archivedCount)") })
                        }
                        val now = System.currentTimeMillis()
                        val list = chats?.filter { chat ->
                            val archived = SoulLocal.contains(prefs, SoulLocal.ARCHIVED, chat.id)
                            val matchesQuery = query.isBlank() || chat.titleFor(uid).contains(query, true) || chat.lastText.contains(query, true)
                            matchesQuery && if (showArchived) archived else !archived && when (filter) {
                                "Unread" -> SoulLocal.unread(prefs, chat, uid)
                                "Groups" -> chat.group
                                "Direct" -> !chat.group && !chat.channel
                                "Channels" -> chat.channel
                                else -> true
                            }
                        }?.sortedWith(compareByDescending<Chat> { SoulLocal.contains(prefs, SoulLocal.PINNED, it.id) }.thenByDescending { it.lastAt })
                        when {
                            list == null && error.isBlank() -> Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                            list != null && list.isEmpty() && (filter != "All" || query.isNotBlank() || showArchived) ->
                                SoulNotice("No matches", if (showArchived) "No archived chats." else "Try another search or filter.")
                            list.isNullOrEmpty() -> SoulNotice(
                                "No chats yet",
                                "Tap New chat and type a friend's Soul ID or @username. Or share your Soul ID above so they can find you."
                            )
                            else -> LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 110.dp)) {
                                items(list, key = { it.id + refreshTick }) { c ->
                                    ChatRow(vm, c, uid, unreadCounts[c.id] ?: 0, now,
                                        onOpen = { vm.openChat = c.id },
                                        onChanged = { refreshTick++ })
                                }
                            }
                        }
                    }
                }
            }
            if (uid != null && ready && me != null) Column(
                Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(20.dp),
                horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ExtendedFloatingActionButton(onClick = { newChannel = true }, icon = { Icon(Icons.Rounded.Campaign, null) }, text = { Text("Channel") })
                ExtendedFloatingActionButton(onClick = { newGroup = true }, icon = { Icon(Icons.Rounded.GroupAdd, null) }, text = { Text("Group") })
                ExtendedFloatingActionButton(onClick = { newChat = true }, icon = { Icon(Icons.Rounded.PersonAdd, null) }, text = { Text("New chat") })
            }
        }
    }

    if (newChat) FindPeopleDialog(vm, group = false, onClose = { newChat = false }) { people, _ ->
        val m = me ?: return@FindPeopleDialog
        val other = people.firstOrNull() ?: return@FindPeopleDialog
        if (other.uid in SoulLocal.all(prefs, SoulLocal.BLOCKED)) { vm.say("${other.name} is blocked — unblock in Profile → Privacy"); return@FindPeopleDialog }
        val disappear = prefs.custom("chat.disappearDefault", "0").toLongOrNull() ?: 0L
        vm.launchSafe { vm.openChat = ChatRepo.openDirect(m, other, disappear) }
    }
    if (newGroup) FindPeopleDialog(vm, group = true, onClose = { newGroup = false }) { people, title ->
        val m = me ?: return@FindPeopleDialog
        val disappear = prefs.custom("chat.disappearDefault", "0").toLongOrNull() ?: 0L
        vm.launchSafe { vm.openChat = ChatRepo.createGroup(m, title, people, disappear) }
    }
    if (newChannel) NewChannelDialog(onClose = { newChannel = false }) { title, desc ->
        val m = me ?: return@NewChannelDialog
        vm.launchSafe {
            val id = ChatRepo.createChannel(m, title, desc)
            vm.openChat = id
            vm.say("Channel made — open channel info to share its invite code")
        }
    }
    if (joinCode) JoinCodeDialog(vm, onClose = { joinCode = false }) { code ->
        val m = me ?: return@JoinCodeDialog
        vm.launchSafe {
            val id = ChatRepo.joinByCode(code, m)
            if (id != null) { vm.openChat = id; vm.say("Joined") }
            else vm.say("That invite code didn't work — check it and try again")
        }
    }
    if (qrAsk && me != null) AlertDialog(
        onDismissRequest = { qrAsk = false },
        title = { Text("Your Soul ID") },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                QrImage("linksouls:${me!!.code}")
                Text(me!!.code, fontWeight = FontWeight.Bold, fontSize = 22.sp, letterSpacing = 3.sp, modifier = Modifier.padding(top = 10.dp))
                if (me!!.username.isNotBlank()) Text("@${me!!.username}", color = MaterialTheme.colorScheme.primary)
                Text("Scan or type this Soul ID in LinkBin → LinkSouls → New chat.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = {
            TextButton(onClick = { shareText(ctx, "Chat with me on LinkSouls! My Soul ID is ${me!!.code}") }) { Text("Share invite") }
        },
        dismissButton = { TextButton(onClick = { qrAsk = false }) { Text("Close") } }
    )
    if (statusAsk && me != null) {
        var statusText by remember { mutableStateOf(prefs.custom("chat.status.local", "")) }
        AlertDialog(
            onDismissRequest = { statusAsk = false },
            title = { Text("My status") },
            text = {
                Column {
                    OutlinedTextField(statusText, { statusText = it.take(200) }, label = { Text("What's happening?") }, modifier = Modifier.fillMaxWidth())
                    Text("Shown to people you chat with for 24 hours.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    statusAsk = false
                    val m = me!!
                    scope.launch {
                        val ok = ChatRepo.postStatus(m, statusText.trim())
                        if (ok) { prefs.saveCustom("chat.status.local", ""); vm.say("Status posted for 24 hours") }
                        else {
                            prefs.saveCustom("chat.status.local", statusText.trim())
                            vm.say("Saved on this phone only — publish the latest Firestore rules to share status")
                        }
                    }
                }, enabled = statusText.isNotBlank()) { Text("Post status") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        statusAsk = false
                        prefs.saveCustom("chat.status.local", "")
                        scope.launch { ChatRepo.deleteStatus(); vm.say("Status deleted") }
                    }) { Text("Delete") }
                    TextButton(onClick = { statusAsk = false }) { Text("Cancel") }
                }
            }
        )
    }
    viewStatus?.let { s ->
        AlertDialog(
            onDismissRequest = { viewStatus = null },
            title = { Text(s.name.ifBlank { "Status" }) },
            text = {
                Column {
                    Text(s.text, fontSize = 17.sp)
                    Text(chatTime(s.at) + " " + clockTime(s.at), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = { TextButton(onClick = { viewStatus = null }) { Text("Close") } }
        )
    }
}

@Composable
private fun StatusRow(
    vm: VaultViewModel, me: ChatUser?, chats: List<Chat>, statuses: List<SoulStatus>,
    onAddStatus: () -> Unit, onView: (SoulStatus) -> Unit
) {
    val contactIds = remember(chats) { chats.flatMap { it.members }.toSet() }
    val mine = statuses.firstOrNull { it.uid == me?.uid }
    val others = statuses.filter { it.uid != me?.uid && it.uid in contactIds }
    val localStatus = vm.prefs.custom("chat.status.local", "")
    if (me == null) return
    LazyRow(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(64.dp).clickable { onAddStatus() }) {
                Box(contentAlignment = Alignment.BottomEnd) {
                    Box(
                        Modifier.size(56.dp).clip(CircleShape)
                            .background(if (mine != null) MaterialTheme.colorScheme.primary else Color.Transparent)
                            .padding(3.dp)
                    ) { Avatar(me.name, me.photo, 50) }
                    Box(
                        Modifier.size(20.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center
                    ) { Icon(Icons.Rounded.Add, "Add status", Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onPrimary) }
                }
                Text(if (mine != null || localStatus.isNotBlank()) "My status" else "Add status",
                    fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        items(others, key = { it.uid }) { s ->
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(64.dp).clickable { onView(s) }) {
                Box(
                    Modifier.size(56.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary).padding(3.dp)
                ) { Avatar(s.name, s.photo, 50) }
                Text(s.name, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun ChatRow(vm: VaultViewModel, c: Chat, uid: String, unreadCount: Int, now: Long, onOpen: () -> Unit, onChanged: () -> Unit) {
    val prefs = vm.prefs
    val scope = rememberCoroutineScope()
    var menu by remember { mutableStateOf(false) }
    val unread = SoulLocal.unread(prefs, c, uid)
    val pinned = SoulLocal.contains(prefs, SoulLocal.PINNED, c.id)
    val archived = SoulLocal.contains(prefs, SoulLocal.ARCHIVED, c.id)
    val muted = SoulLocal.contains(prefs, SoulLocal.MUTED, c.id)
    val typing = c.typing.filter { it.key != uid && it.value > now }.keys.mapNotNull { c.names[it] }
    Box {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp).clip(RoundedCornerShape(20.dp))
                .background(if (unread) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer)
                .combinedClickable(onClick = onOpen, onLongClick = { menu = true })
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Avatar(c.titleFor(uid), c.photoFor(uid), 52)
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(c.titleFor(uid), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    if (c.channel) Text("  📣", fontSize = 12.sp)
                    if (pinned) Icon(Icons.Rounded.PushPin, "Pinned", Modifier.padding(start = 4.dp).size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (muted) Icon(Icons.Rounded.NotificationsOff, "Muted", Modifier.padding(start = 4.dp).size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (c.lastFrom == uid && typing.isEmpty()) Ticks(c, uid, c.lastAt, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        when {
                            typing.isNotEmpty() -> if (c.group) "${typing.joinToString(", ")} typing…" else "typing…"
                            c.lastText.isBlank() -> if (c.channel) "${c.members.size} subscribers" else "Say hello"
                            else -> c.lastText
                        },
                        fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        color = if (typing.isNotEmpty()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = if (unread) FontWeight.Bold else FontWeight.Normal,
                        modifier = Modifier.padding(start = if (c.lastFrom == uid && typing.isEmpty()) 4.dp else 0.dp)
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                if (c.lastAt > 0) Text(chatTime(c.lastAt), fontSize = 11.sp,
                    color = if (unread) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = if (unread) FontWeight.Bold else FontWeight.Normal)
                if (unread) Box(
                    Modifier.padding(top = 4.dp).clip(CircleShape)
                        .background(if (muted) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary)
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Text(if (unreadCount > 99) "99+" else maxOf(1, unreadCount).toString(),
                        color = MaterialTheme.colorScheme.onPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            DropdownMenuItem(text = { Text(if (pinned) "Unpin chat" else "Pin chat") },
                leadingIcon = { Icon(Icons.Rounded.PushPin, null) },
                onClick = { menu = false; SoulLocal.toggle(prefs, SoulLocal.PINNED, c.id); onChanged() })
            DropdownMenuItem(text = { Text(if (archived) "Unarchive" else "Archive") },
                leadingIcon = { Icon(if (archived) Icons.Rounded.Unarchive else Icons.Rounded.Archive, null) },
                onClick = { menu = false; SoulLocal.toggle(prefs, SoulLocal.ARCHIVED, c.id); onChanged() })
            DropdownMenuItem(text = { Text(if (muted) "Unmute" else "Mute") },
                leadingIcon = { Icon(Icons.Rounded.NotificationsOff, null) },
                onClick = { menu = false; SoulLocal.toggle(prefs, SoulLocal.MUTED, c.id); onChanged() })
            if (unread) DropdownMenuItem(text = { Text("Mark as read") },
                leadingIcon = { Icon(Icons.Rounded.DoneAll, null) },
                onClick = {
                    menu = false
                    SoulLocal.markLocalRead(prefs, c.id)
                    if (prefs.custom("chat.privacy.receiptsOff", "0") != "1") scope.launch { ChatRepo.markRead(c.id) }
                    onChanged()
                })
            if (!c.group && !c.channel) DropdownMenuItem(text = { Text("Block") },
                leadingIcon = { Icon(Icons.Rounded.Block, null) },
                onClick = {
                    menu = false
                    val other = c.otherUid(uid)
                    SoulLocal.add(prefs, SoulLocal.BLOCKED, other)
                    SoulLocal.setBlockedName(prefs, other, c.titleFor(uid))
                    vm.say("Blocked"); onChanged()
                })
            if (c.group) DropdownMenuItem(text = { Text("Leave group") }, onClick = {
                menu = false; scope.launch { ChatRepo.leave(c.id) }
            })
            if (c.channel && c.createdBy != uid) DropdownMenuItem(text = { Text("Unfollow channel") }, onClick = {
                menu = false; scope.launch { ChatRepo.leave(c.id) }
            })
        }
    }
}

/** Find people by Soul ID, @username or email (one for a chat, several for a group). */
@Composable
fun FindPeopleDialog(vm: VaultViewModel, group: Boolean, onClose: () -> Unit, onDone: (List<ChatUser>, String) -> Unit) {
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
                Text(
                    if (group) "Add people by Soul ID or @username." else "Type their Soul ID or @username. No phone number needed.",
                    fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (group) OutlinedTextField(title, { title = it }, singleLine = true, label = { Text("Group name") }, modifier = Modifier.fillMaxWidth())
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(query, { query = it }, singleLine = true, label = { Text("Soul ID, @username or email") }, modifier = Modifier.weight(1f))
                    TextButton(onClick = {
                        busy = true; note = ""
                        scope.launch {
                            val u = try { ChatRepo.find(query) } catch (e: Exception) { null }
                            busy = false
                            when {
                                u == null -> note = "Nobody found. They need to open LinkSouls once after signing in."
                                u.uid == ChatRepo.uid() -> note = "That's you"
                                group && u.groupAdd == "nobody" -> note = "${u.name} doesn't allow being added to groups"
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
                        Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                            Text(u.name, maxLines = 1)
                            Text("Soul ID ${u.code}" + if (u.username.isNotBlank()) " · @${u.username}" else "",
                                fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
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

@Composable
private fun NewChannelDialog(onClose: () -> Unit, onDone: (String, String) -> Unit) {
    var title by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("New channel") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Only you (and admins you add) post. Subscribers read and react.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(title, { title = it }, singleLine = true, label = { Text("Channel name") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(desc, { desc = it }, label = { Text("Description") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            TextButton(onClick = { onDone(title.trim(), desc.trim()); onClose() }, enabled = title.isNotBlank()) { Text("Make channel") }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("Cancel") } }
    )
}

@Composable
private fun JoinCodeDialog(vm: VaultViewModel, onClose: () -> Unit, onJoin: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    var code by remember { mutableStateOf("") }
    var preview by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Join with invite code") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Enter a group or channel invite code someone shared with you.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(code, {
                    code = it.uppercase()
                    preview = ""
                    if (it.trim().length >= 6) scope.launch {
                        preview = ChatRepo.inviteTitle(it)?.let { t -> "Joining: $t" } ?: ""
                    }
                }, singleLine = true, label = { Text("Invite code") }, modifier = Modifier.fillMaxWidth())
                if (preview.isNotBlank()) Text(preview, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
        },
        confirmButton = {
            TextButton(onClick = { onJoin(code); onClose() }, enabled = code.isNotBlank()) { Text("Join") }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("Cancel") } }
    )
}


/**
 * Friendly LinkSouls setup / sign-in card: big mark, plain explanation, clear steps
 * and one obvious way forward — never a dead end or a raw setup error.
 */
@Composable
private fun SoulSetupCard(
    title: String,
    body: String,
    steps: List<String>,
    primaryLabel: String,
    onPrimary: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val teal = Color(0xFF00A99A)
    val coral = Color(0xFFFF5C7A)
    val shape = RoundedCornerShape(28.dp)
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp).clip(shape)
            .background(Brush.linearGradient(listOf(teal.copy(alpha = 0.16f), coral.copy(alpha = 0.12f), cs.surface)))
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ChatMark(Modifier.size(104.dp), "LinkSouls")
        Text(title, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp, color = cs.onSurface, textAlign = TextAlign.Center)
        Text(body, fontSize = 14.sp, lineHeight = 20.sp, color = cs.onSurfaceVariant, textAlign = TextAlign.Center)
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            steps.forEachIndexed { i, step ->
                Row(verticalAlignment = Alignment.Top) {
                    Box(
                        Modifier.size(26.dp).clip(CircleShape)
                            .background(Brush.linearGradient(listOf(teal, coral))),
                        contentAlignment = Alignment.Center
                    ) { Text("${i + 1}", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp) }
                    Text(
                        step, fontSize = 14.sp, lineHeight = 20.sp, color = cs.onSurface,
                        modifier = Modifier.padding(start = 11.dp, top = 2.dp)
                    )
                }
            }
        }
        Spacer(Modifier.height(2.dp))
        Box(
            Modifier.fillMaxWidth().height(54.dp).clip(RoundedCornerShape(18.dp))
                .background(Brush.horizontalGradient(listOf(teal, coral)))
                .clickable { onPrimary() },
            contentAlignment = Alignment.Center
        ) { Text(primaryLabel, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp) }
        Text(
            "Links, files, AppClone and themes keep working offline meanwhile.",
            fontSize = 12.sp, color = cs.onSurfaceVariant, textAlign = TextAlign.Center
        )
    }
}
