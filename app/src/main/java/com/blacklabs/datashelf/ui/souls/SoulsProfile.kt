package com.blacklabs.datashelf.ui.souls

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PersonRemove
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.blacklabs.datashelf.R
import com.blacklabs.datashelf.VaultViewModel
import com.blacklabs.datashelf.souls.Soul
import com.blacklabs.datashelf.souls.SoulChat
import com.blacklabs.datashelf.souls.SoulMsg
import com.blacklabs.datashelf.souls.SoulsLocal
import com.blacklabs.datashelf.souls.SoulsRepo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** The LinkSouls logo in a soft round tile. */
@Composable
fun SoulsLogo(size: androidx.compose.ui.unit.Dp, modifier: Modifier = Modifier, small: Boolean = size < 72.dp) {
    Image(
        painterResource(if (small) com.blacklabs.datashelf.R.drawable.linksouls_icon else com.blacklabs.datashelf.R.drawable.linksouls_logo), "LinkSouls",
        modifier.size(size).clip(if (small) CircleShape else RoundedCornerShape(size / 5)), contentScale = ContentScale.Crop
    )
}

@Composable
private fun SectionTitle(t: String) = Text(t, Modifier.padding(start = 18.dp, top = 18.dp, bottom = 6.dp), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, fontSize = 13.sp)

@Composable
fun SoulsCard(content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f), modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)) {
        Column(Modifier.padding(vertical = 6.dp)) { content() }
    }
}

@Composable
fun InfoRow(icon: ImageVector?, title: String, sub: String? = null, color: Color = MaterialTheme.colorScheme.onSurface, onLong: (() -> Unit)? = null, trailing: @Composable () -> Unit = {}, onClick: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) Icon(icon, null, tint = if (color == MaterialTheme.colorScheme.onSurface) MaterialTheme.colorScheme.primary else color, modifier = Modifier.padding(end = 16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = color, fontSize = 15.sp)
            if (!sub.isNullOrBlank()) Text(sub, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        trailing()
    }
}

@Composable
fun SwitchRow(title: String, sub: String?, value: Boolean, onChange: (Boolean) -> Unit) {
    InfoRow(null, title, sub, trailing = { Switch(value, onChange) }) { onChange(!value) }
}

/** The Soul ID card: like a phone number, but private and free. */
@Composable
fun SoulIdCard(vm: VaultViewModel, me: Soul) {
    val ctx = LocalContext.current
    var qr by remember { mutableStateOf(false) }
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)) {
        Column(Modifier.padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            SoulsLogo(72.dp, Modifier.padding(bottom = 8.dp))
            Text("YOUR SOUL ID", fontSize = 12.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f))
            Text(prettyId(me.code), fontSize = 34.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 4.sp, color = MaterialTheme.colorScheme.onPrimaryContainer)
            if (me.username.isNotBlank()) Text("@" + me.username, color = MaterialTheme.colorScheme.onPrimaryContainer, fontWeight = FontWeight.SemiBold)
            Text(
                "Friends can find you with your Soul ID or QR code. You can keep your phone number to yourself.",
                fontSize = 12.sp, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f), modifier = Modifier.padding(top = 6.dp)
            )
            if (qr) {
                val bmp = remember(me.code) { qrBitmap("linksouls:" + me.code, 600)?.asImageBitmap() }
                bmp?.let { Image(it, "QR code", Modifier.padding(top = 12.dp).size(200.dp).clip(RoundedCornerShape(16.dp)).background(Color.White).padding(8.dp)) }
                Text("Friends can scan this with LinkSouls → New message → Scan", fontSize = 11.sp, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f))
            }
            Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(onClick = { copyText(ctx, prettyId(me.code)); vm.say("Soul ID copied") }) { Icon(Icons.Rounded.ContentCopy, null, Modifier.size(18.dp)); Text(" Copy") }
                TextButton(onClick = { shareText(ctx, inviteText(me)) }) { Icon(Icons.Rounded.Share, null, Modifier.size(18.dp)); Text(" Share") }
                TextButton(onClick = { qr = !qr }) { Icon(Icons.Rounded.QrCode2, null, Modifier.size(18.dp)); Text(if (qr) " Hide" else " QR") }
            }
        }
    }
}

/** Your profile: photo, name, bio, @username and Soul ID. */
@Composable
fun MyProfile(vm: VaultViewModel,back:(()->Unit)?=null) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val me = SoulsState.me
    if (me == null) { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }; return }
    var name by remember { mutableStateOf(me.name) }
    var bio by remember { mutableStateOf(me.bio) }
    var user by remember { mutableStateOf(me.username) }
    var userErr by remember { mutableStateOf<String?>(null) }
    var hideSeen by remember { mutableStateOf(me.hideSeen) }
    var busy by remember { mutableStateOf(false) }
    suspend fun refresh() { SoulsRepo.user(me.uid, fresh = true)?.let { SoulsState.me = it } }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { u ->
        if (u != null) scope.launch {
            val bytes = withContext(Dispatchers.IO) { copyIn(ctx, u)?.first?.let { avatarBytes(it) } }
            if (bytes == null) vm.say("Can't use that photo") else vm.launchSafe { SoulsRepo.setAvatar(bytes); refresh(); vm.say("Photo updated") }
        }
    }
    Column(Modifier.fillMaxSize()) {
        SoulsTopBar("My profile", null, onBack = { if(back==null) SoulsNav.pop() else back() }) {
            IconButton(onClick = { vm.soulsOpen(SRoute.Settings) }) { Icon(Icons.Rounded.Settings, "Settings") }
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 30.dp)) {
            Box(Modifier.fillMaxWidth().padding(top = 8.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.clickable { pick.launch("image/*") }) {
                    SoulAvatar(me.name, me.photo, me.avatar, 120.dp)
                    Box(Modifier.align(Alignment.BottomEnd).size(38.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.PhotoCamera, "Change photo", tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(20.dp))
                    }
                }
            }
            if (me.avatar != null) TextButton(onClick = { vm.launchSafe { SoulsRepo.setAvatar(null); refresh() } }, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("Remove photo") }
            Text(me.name, Modifier.fillMaxWidth().padding(top = 6.dp), textAlign = TextAlign.Center, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text("online", Modifier.fillMaxWidth(), textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.primary, fontSize = 13.sp)
            SoulIdCard(vm, me)
            SectionTitle("Profile")
            SoulsCard {
                Column(Modifier.padding(horizontal = 14.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(name, { name = it.take(40) }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(bio, { bio = it.take(140) }, label = { Text("Bio") }, placeholder = { Text("A few words about you") }, maxLines = 3, modifier = Modifier.fillMaxWidth(), supportingText = { Text("${bio.length}/140") })
                    Button(enabled = !busy && (name != me.name || bio != me.bio), onClick = {
                        busy = true
                        vm.launchSafe {
                            try { SoulsRepo.saveProfile(name, bio, hideSeen); vm.prefs.saveCustom("profile.name", name.trim()); refresh(); vm.say("Saved") } finally { busy = false }
                        }
                    }) { Text("Save") }
                }
            }
            SectionTitle("Username")
            SoulsCard {
                Column(Modifier.padding(horizontal = 14.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        user, { user = it.lowercase().removePrefix("@").filter { c -> c.isLetterOrDigit() || c == '_' }.take(32); userErr = null },
                        label = { Text("@username") }, prefix = { Text("@") }, singleLine = true, isError = userErr != null,
                        supportingText = { Text(userErr ?: "Optional. People can find you by @${user.ifBlank { "name" }} instead of your Soul ID.") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(enabled = !busy && user != me.username, onClick = {
                        busy = true
                        vm.launchSafe { try { userErr = SoulsRepo.setUsername(user); if (userErr == null) { refresh(); vm.say("Username saved") } } finally { busy = false } }
                    }) { Text(if (user.isBlank()) "Remove username" else "Save username") }
                }
            }
            SectionTitle("Privacy")
            SoulsCard {
                SwitchRow("Hide my last seen", "Others will see \"last seen recently\"", hideSeen) { v ->
                    hideSeen = v; vm.launchSafe { SoulsRepo.saveProfile(me.name, me.bio, v); refresh() }
                }
                InfoRow(null, "Signed in as", me.email.ifBlank { "Google account" })
            }
        }
    }
}

/** Someone else's profile. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UserProfile(vm: VaultViewModel, uid: String) {
    val ctx = LocalContext.current
    val local = remember(vm) { SoulsLocal(vm.prefs) }
    val my = SoulsState.uid ?: ""
    var s by remember(uid) { mutableStateOf<Soul?>(null) }
    DisposableEffect(uid) { val r = SoulsRepo.listenUser(uid) { s = it }; onDispose { r?.remove() } }
    var nickAsk by remember { mutableStateOf(false) }
    val direct = SoulsState.chats.orEmpty().firstOrNull { it.isDirect && uid in it.members }
    val p = s
    Column(Modifier.fillMaxSize()) {
        SoulsTopBar("Profile", null, onBack = { SoulsNav.pop() })
        if (p == null) { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }; return@Column }
        val nick = local.nick(uid)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 30.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            SoulAvatar(p.name, p.photo, p.avatar, 116.dp, online = p.online)
            Text(nick.ifBlank { p.name }, Modifier.padding(top = 10.dp), fontSize = 22.sp, fontWeight = FontWeight.Bold)
            if (nick.isNotBlank()) Text(p.name, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
            Text(lastSeen(p), color = if (p.online) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
            Row(Modifier.padding(vertical = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BigAction(Icons.AutoMirrored.Rounded.Chat, "Message") { openChatWith(vm, p) }
                if (direct != null) BigAction(if (local.isMuted(direct.id)) Icons.Rounded.VolumeUp else Icons.Rounded.NotificationsOff, if (local.isMuted(direct.id)) "Unmute" else "Mute") { local.toggleMute(direct.id) }
                BigAction(if (uid in local.contacts()) Icons.Rounded.PersonRemove else Icons.Rounded.PersonAdd, if (uid in local.contacts()) "Remove" else "Add") {
                    if (uid in local.contacts()) local.removeContact(uid) else { local.addContact(uid); vm.say("Added to contacts") }
                }
                BigAction(Icons.Rounded.Share, "Share") { shareText(ctx, "${p.name} is on LinkSouls — Soul ID ${prettyId(p.code)}" + if (p.username.isNotBlank()) " (@${p.username})" else "") }
            }
            SoulsCard {
                InfoRow(null, prettyId(p.code), "Soul ID · tap to copy") { copyText(ctx, prettyId(p.code)); vm.say("Soul ID copied") }
                if (p.username.isNotBlank()) InfoRow(null, "@" + p.username, "Username") { copyText(ctx, "@" + p.username); vm.say("Copied") }
                if (p.bio.isNotBlank()) InfoRow(null, p.bio, "Bio")
                InfoRow(Icons.Rounded.Edit, if (nick.isBlank()) "Save with your own name" else "Change saved name", "Only you see it") { nickAsk = true }
                InfoRow(Icons.Rounded.Block, if (local.isBlocked(uid)) "Unblock" else "Block", color = MaterialTheme.colorScheme.error) {
                    local.toggleBlock(uid); vm.say(if (local.isBlocked(uid)) "Blocked" else "Unblocked")
                }
            }
            val common = SoulsState.chats.orEmpty().filter { it.isGroup && uid in it.members && my in it.members }
            if (common.isNotEmpty()) {
                SectionTitle("${common.size} group${if (common.size == 1) "" else "s"} in common")
                SoulsCard { common.forEach { c -> InfoRow(null, c.titleFor(my), "${c.members.size} members") { SoulsNav.push(SRoute.Room(c.id)) } } }
            }
            if (direct != null) SharedMedia(vm, direct)
        }
    }
    if (nickAsk) {
        var v by remember { mutableStateOf(local.nick(uid)) }
        AlertDialog(
            onDismissRequest = { nickAsk = false },
            title = { Text("Saved name") },
            text = { OutlinedTextField(v, { v = it.take(40) }, singleLine = true, placeholder = { Text(p?.name ?: "") }) },
            confirmButton = { TextButton(onClick = { local.setNick(uid, v); if (v.isNotBlank()) local.addContact(uid); nickAsk = false }) { Text("Save") } },
            dismissButton = { TextButton(onClick = { nickAsk = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun BigAction(icon: ImageVector, label: String, onClick: () -> Unit) {
    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f), modifier = Modifier.size(width = 76.dp, height = 64.dp).clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
            Text(label, fontSize = 11.sp, color = MaterialTheme.colorScheme.primary, maxLines = 1)
        }
    }
}

/** Photos, videos, files and links sent in a chat. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SharedMedia(vm: VaultViewModel, chat: SoulChat) {
    val ctx = LocalContext.current
    var msgs by remember(chat.id) { mutableStateOf<List<SoulMsg>>(emptyList()) }
    DisposableEffect(chat.id) { val r = SoulsRepo.listenMessages(chat.id, 300, { msgs = it }, { }); onDispose { r?.remove() } }
    var viewer by remember { mutableStateOf<Pair<SoulMsg, File>?>(null) }
    val media = msgs.filter { !it.deleted && (it.kind == "image" || it.kind == "video") }.asReversed()
    val files = msgs.filter { !it.deleted && (it.kind == "file" || it.kind == "audio") }.asReversed()
    val links = msgs.filter { !it.deleted && (it.kind == "link" || firstUrl(it.text) != null) }.asReversed()
    if (media.isEmpty() && files.isEmpty() && links.isEmpty()) return
    SectionTitle("Shared · ${media.size} media · ${files.size} files · ${links.size} links")
    if (media.isNotEmpty()) FlowRow(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        media.take(24).forEach { m ->
            val t = bytesImage(m.thumb)
            Box(Modifier.size(84.dp).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surfaceVariant).clickable {
                vm.launchSafe { SoulsRepo.file(ctx, chat.id, m)?.let { viewer = m to it } }
            }, contentAlignment = Alignment.Center) {
                if (t != null) Image(t, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                if (m.kind == "video") Text("▶", color = Color.White, fontSize = 22.sp)
            }
        }
    }
    if (files.isNotEmpty()) SoulsCard {
        files.take(10).forEach { m ->
            InfoRow(null, m.fileName, sizeText(m.fileSize) + " · " + chatTime(m.at)) {
                vm.launchSafe { val f = SoulsRepo.namedCopy(ctx, chat.id, m); if (f == null || !com.blacklabs.datashelf.explorer.FileOps.openWith(ctx, f)) vm.say("Can't open") }
            }
        }
    }
    if (links.isNotEmpty()) SoulsCard {
        links.take(10).forEach { m ->
            val u = if (m.kind == "link") m.url else firstUrl(m.text) ?: ""
            InfoRow(null, if (m.kind == "link") m.text.ifBlank { u } else u, chatTime(m.at)) { vm.openWeb(u) }
        }
    }
    viewer?.let { (m, f) -> MediaViewer(vm, m, f, onClose = { viewer = null }) { viewer = null } }
}

/** Pick people: your contacts and chats, plus search by Soul ID / @username. */
@Composable
fun PeoplePicker(vm: VaultViewModel, local: SoulsLocal, picked: List<Soul>, exclude: Set<String>, onChange: (List<Soul>) -> Unit) {
    val my = SoulsState.uid ?: ""
    var q by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val ids = remember(SoulsState.chats) { (SoulsState.chats.orEmpty().filter { it.isDirect }.map { it.other(my) } + local.contacts()).distinct().filter { it != my && it !in exclude } }
    Column {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 12.dp)) {
            OutlinedTextField(q, { q = it }, singleLine = true, placeholder = { Text("Add by Soul ID or @username") }, modifier = Modifier.weight(1f))
            IconButton(enabled = q.isNotBlank() && !busy, onClick = {
                busy = true
                vm.launchSafe {
                    val s = SoulsRepo.find(q); busy = false
                    when {
                        s == null -> vm.say("No one found")
                        s.uid == my || s.uid in exclude -> vm.say("Already in")
                        else -> { onChange((picked + s).distinctBy { it.uid }); q = "" }
                    }
                }
            }) { if (busy) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp) else Icon(Icons.Rounded.Search, "Find") }
        }
        val extra = picked.filter { it.uid !in ids }
        extra.forEach { s -> PersonRow(s, local, "Soul ID " + prettyId(s.code), trailing = { Checkbox(true, { onChange(picked - s) }) }) { onChange(picked - s) } }
        ids.forEach { id ->
            val s by produceState<Soul?>(null, id) { value = SoulsRepo.user(id) }
            s?.let { p ->
                val on = picked.any { it.uid == p.uid }
                PersonRow(p, local, lastSeen(p), trailing = { Checkbox(on, { onChange(if (on) picked.filter { it.uid != p.uid } else picked + p) }) }) {
                    onChange(if (on) picked.filter { it.uid != p.uid } else picked + p)
                }
            }
        }
        if (ids.isEmpty() && extra.isEmpty()) Text("Find people by their Soul ID above.", Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** New group or channel. */
@Composable
fun NewRoom(vm: VaultViewModel, channel: Boolean) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val local = remember(vm) { SoulsLocal(vm.prefs) }
    var title by remember { mutableStateOf("") }
    var about by remember { mutableStateOf("") }
    var people by remember { mutableStateOf(listOf<Soul>()) }
    var avatar by remember { mutableStateOf<ByteArray?>(null) }
    var busy by remember { mutableStateOf(false) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { u ->
        if (u != null) scope.launch { avatar = withContext(Dispatchers.IO) { copyIn(ctx, u)?.first?.let { avatarBytes(it) } } }
    }
    Column(Modifier.fillMaxSize()) {
        SoulsTopBar(if (channel) "New channel" else "New group", if (channel) "Broadcast to many people" else "${people.size} people picked", onBack = { SoulsNav.pop() })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.clickable { pick.launch("image/*") }) {
                    if (avatar != null) SoulAvatar(title.ifBlank { "G" }, bytes = avatar, size = 68.dp)
                    else Box(Modifier.size(68.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.PhotoCamera, "Photo", tint = MaterialTheme.colorScheme.onPrimary)
                    }
                }
                OutlinedTextField(title, { title = it.take(60) }, label = { Text(if (channel) "Channel name" else "Group name") }, singleLine = true, modifier = Modifier.weight(1f).padding(start = 14.dp))
            }
            OutlinedTextField(about, { about = it.take(200) }, label = { Text("Description (optional)") }, maxLines = 3, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp))
            Text(
                if (channel) "Only admins can post. Anyone with the invite code can join and read." else "Everyone in the group can send messages. You can share an invite code later.",
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(16.dp)
            )
            SectionTitle(if (channel) "Add subscribers (optional)" else "Add members")
            PeoplePicker(vm, local, people, emptySet()) { people = it }
        }
        Button(
            enabled = title.isNotBlank() && !busy && (channel || people.isNotEmpty()),
            onClick = {
                val me = SoulsState.me ?: return@Button
                busy = true
                vm.launchSafe { try { val id = SoulsRepo.createRoom(me, title, about, people, channel, avatar); SoulsNav.replace(SRoute.Room(id)) } finally { busy = false } }
            },
            modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp).height(52.dp)
        ) { Text(if (busy) "Creating…" else if (channel) "Create channel" else "Create group") }
    }
}

/** Group or channel info: members, admins, invite code, shared media. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RoomInfo(vm: VaultViewModel, chatId: String) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val local = remember(vm) { SoulsLocal(vm.prefs) }
    val my = SoulsState.uid ?: ""
    var chat by remember(chatId) { mutableStateOf(SoulsState.chat(chatId)) }
    DisposableEffect(chatId) { val r = SoulsRepo.listenChat(chatId) { chat = it }; onDispose { r?.remove() } }
    var edit by remember { mutableStateOf(false) }
    var add by remember { mutableStateOf(false) }
    var qr by remember { mutableStateOf(false) }
    val c = chat
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { u ->
        if (u != null && c != null) scope.launch {
            val b = withContext(Dispatchers.IO) { copyIn(ctx, u)?.first?.let { avatarBytes(it) } }
            if (b != null) vm.launchSafe { SoulsRepo.editRoom(chatId, c.title, c.about, b, false) }
        }
    }
    Column(Modifier.fillMaxSize()) {
        SoulsTopBar(if (c?.isChannel == true) "Channel info" else "Group info", null, onBack = { SoulsNav.pop() }) {
            if (c?.isAdmin(my) == true) IconButton(onClick = { edit = true }) { Icon(Icons.Rounded.Edit, "Edit") }
        }
        if (c == null) { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }; return@Column }
        val admin = c.isAdmin(my)
        LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 40.dp)) {
            item {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.clickable(enabled = admin) { pick.launch("image/*") }) { ChatAvatar(c, my, 104.dp) }
                    Text(c.titleFor(my), Modifier.padding(top = 10.dp), fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Text(if (c.isChannel) "${c.members.size} subscribers" else "${c.members.size} members", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (c.about.isNotBlank()) Text(c.about, Modifier.padding(16.dp), textAlign = TextAlign.Center)
                }
            }
            item {
                SoulsCard {
                    InfoRow(if (local.isMuted(chatId)) Icons.Rounded.VolumeUp else Icons.Rounded.NotificationsOff, if (local.isMuted(chatId)) "Unmute" else "Mute") { local.toggleMute(chatId) }
                    if (c.invite.isNotBlank()) {
                        InfoRow(Icons.Rounded.QrCode2, "Invite code: ${c.invite}", if (c.joinable) "Anyone with this code can join · tap to share" else "Joining by code is off") {
                            shareText(ctx, "Join \"${c.titleFor(my)}\" on LinkSouls (in the LinkBin app): menu → Join with invite code → ${c.invite}")
                        }
                        Row(Modifier.padding(horizontal = 8.dp)) {
                            TextButton(onClick = { copyText(ctx, c.invite); vm.say("Invite code copied") }) { Text("Copy") }
                            TextButton(onClick = { qr = !qr }) { Text(if (qr) "Hide QR" else "QR code") }
                            if (admin) TextButton(onClick = { SoulsState.me?.let { m -> vm.launchSafe { SoulsRepo.newInvite(c, m); vm.say("New code made — the old one stops working") } } }) {
                                Icon(Icons.Rounded.Refresh, null, Modifier.size(16.dp)); Text(" New code")
                            }
                        }
                        if (qr) remember(c.invite) { qrBitmap("linksouls-join:" + c.invite, 500)?.asImageBitmap() }?.let {
                            Image(it, "QR", Modifier.align(Alignment.CenterHorizontally).size(190.dp).clip(RoundedCornerShape(14.dp)).background(Color.White).padding(8.dp))
                        }
                        if (admin) SwitchRow("Join with invite code", "Turn off to stop new people joining", c.joinable) { v -> vm.launchSafe { SoulsRepo.setJoinable(chatId, v) } }
                    }
                }
            }
            item {
                Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 8.dp, top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(if (c.isChannel) "Subscribers" else "Members", Modifier.weight(1f), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    if (admin || c.isGroup) TextButton(onClick = { add = true }) { Icon(Icons.Rounded.PersonAdd, null, Modifier.size(18.dp)); Text(" Add") }
                }
            }
            items(c.members.sortedBy { if (it == c.owner) 0 else if (it in c.admins) 1 else 2 }, key = { it }) { id ->
                val s by produceState<Soul?>(null, id) { value = SoulsRepo.user(id) }
                var menu by remember { mutableStateOf(false) }
                val role = when { id == c.owner -> "owner"; id in c.admins -> "admin"; else -> "" }
                Box {
                    Row(
                        Modifier.fillMaxWidth().combinedClickable(onLongClick = { if (admin && id != my && id != c.owner) menu = true }) {
                            if (id == my) SoulsNav.push(SRoute.MyProfile) else SoulsNav.push(SRoute.User(id))
                        }.padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val name = s?.name ?: c.names[id] ?: "…"
                        SoulAvatar(name, s?.photo ?: c.photos[id] ?: "", s?.avatar, 44.dp, online = s?.online == true)
                        Column(Modifier.weight(1f).padding(start = 12.dp)) {
                            Text(if (id == my) "$name (you)" else local.nick(id).ifBlank { name }, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(lastSeen(s), fontSize = 12.sp, color = if (s?.online == true) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (role.isNotBlank()) Text(role, color = MaterialTheme.colorScheme.primary, fontSize = 12.sp)
                    }
                    DropdownMenu(menu, { menu = false }) {
                        DropdownMenuItem({ Text(if (id in c.admins) "Remove admin" else "Make admin") }, { menu = false; vm.launchSafe { SoulsRepo.setAdmin(chatId, id, id !in c.admins) } },
                            leadingIcon = { Icon(Icons.Rounded.AdminPanelSettings, null) })
                        DropdownMenuItem({ Text("Remove", color = MaterialTheme.colorScheme.error) }, { menu = false; vm.launchSafe { SoulsRepo.removeMember(chatId, id) } },
                            leadingIcon = { Icon(Icons.Rounded.PersonRemove, null) })
                    }
                }
            }
            item { SharedMedia(vm, c) }
            item {
                SoulsCard {
                    InfoRow(Icons.Rounded.Logout, if (c.isChannel) "Leave channel" else "Leave group", color = MaterialTheme.colorScheme.error) {
                        SoulsState.me?.let { m -> vm.launchSafe { SoulsRepo.leave(c, m); SoulsNav.stack = emptyList() } }
                    }
                }
            }
        }
    }
    if (edit && c != null) {
        var t by remember { mutableStateOf(c.title) }
        var a by remember { mutableStateOf(c.about) }
        AlertDialog(
            onDismissRequest = { edit = false },
            title = { Text("Edit") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(t, { t = it.take(60) }, label = { Text("Name") }, singleLine = true)
                    OutlinedTextField(a, { a = it.take(200) }, label = { Text("Description") }, maxLines = 4)
                    TextButton(onClick = { pick.launch("image/*") }) { Text("Change photo") }
                    if (c.avatar != null) TextButton(onClick = { vm.launchSafe { SoulsRepo.editRoom(chatId, c.title, c.about, null, true) } }) { Text("Remove photo") }
                }
            },
            confirmButton = { TextButton(enabled = t.isNotBlank(), onClick = { edit = false; vm.launchSafe { SoulsRepo.editRoom(chatId, t, a, null, false) } }) { Text("Save") } },
            dismissButton = { TextButton(onClick = { edit = false }) { Text("Cancel") } }
        )
    }
    if (add && c != null) {
        var people by remember { mutableStateOf(listOf<Soul>()) }
        AlertDialog(
            onDismissRequest = { add = false },
            title = { Text("Add people") },
            text = { Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState())) { PeoplePicker(vm, local, people, c.members.toSet()) { people = it } } },
            confirmButton = {
                TextButton(enabled = people.isNotEmpty(), onClick = {
                    add = false; SoulsState.me?.let { m -> vm.launchSafe { SoulsRepo.addMembers(chatId, people, m); vm.say("Added ${people.size}") } }
                }) { Text("Add ${people.size}") }
            },
            dismissButton = { TextButton(onClick = { add = false }) { Text("Cancel") } }
        )
    }
}
