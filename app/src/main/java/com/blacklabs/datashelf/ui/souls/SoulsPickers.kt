package com.blacklabs.datashelf.ui.souls

import android.view.ViewGroup
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.blacklabs.datashelf.VaultViewModel
import com.blacklabs.datashelf.souls.Soul
import com.blacklabs.datashelf.souls.SoulChat
import com.blacklabs.datashelf.souls.SoulMsg
import com.blacklabs.datashelf.souls.SoulsLocal
import com.blacklabs.datashelf.souls.SoulsRepo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

val EmojiSets: List<Pair<String, List<String>>> = listOf(
    "😀" to "😀 😃 😄 😁 😆 😅 🤣 😂 🙂 🙃 😉 😊 😇 🥰 😍 🤩 😘 😗 😚 😙 😋 😛 😜 🤪 😝 🤑 🤗 🤭 🤫 🤔 🤐 🤨 😐 😑 😶 😏 😒 🙄 😬 😌 😔 😪 🤤 😴 😷 🤒 🤕 🤢 🤮 🥵 🥶 🥴 😵 🤯 🤠 🥳 😎 🤓 🧐 😕 😟 🙁 😮 😯 😲 😳 🥺 😦 😧 😨 😰 😥 😢 😭 😱 😖 😣 😞 😓 😩 😫 🥱 😤 😡 😠 🤬 😈 👿 💀 💩 🤡 👻 👽 🤖 😺 😸 😹 😻 😼 😽 🙀 😿 😾".split(' '),
    "👋" to "👋 🤚 🖐 ✋ 🖖 👌 🤌 🤏 ✌️ 🤞 🤟 🤘 🤙 👈 👉 👆 👇 ☝️ 👍 👎 ✊ 👊 🤛 🤜 👏 🙌 👐 🤲 🤝 🙏 ✍️ 💅 💪 🦾 🧠 👀 👁 👄 💋 🫶 👶 🧒 👦 👧 🧑 👨 👩 🧔 👴 👵 🙋 🙇 🤦 🤷 💁 🙅 🙆 💃 🕺 👯 🧘 🏃 🚶".split(' '),
    "❤️" to "❤️ 🧡 💛 💚 💙 💜 🖤 🤍 🤎 💔 ❣️ 💕 💞 💓 💗 💖 💘 💝 💟 ☮️ ✝️ ☪️ 🕉 ☯️ ✨ ⭐ 🌟 💫 🔥 💥 💯 ✅ ❌ ❓ ❗ 💤 💬 💭 🎉 🎊 🎈 🎁 🏆 🥇 🎯".split(' '),
    "🐶" to "🐶 🐱 🐭 🐹 🐰 🦊 🐻 🐼 🐨 🐯 🦁 🐮 🐷 🐸 🐵 🙈 🙉 🙊 🐔 🐧 🐦 🦆 🦅 🦉 🐺 🐴 🦄 🐝 🦋 🐌 🐞 🐢 🐍 🦖 🐙 🐬 🐳 🦈 🐊 🐘 🦒 🌸 🌹 🌻 🌼 🌷 🌱 🌲 🌴 🌵 🍀 🍁 🌈 ☀️ 🌙 ⭐ ⛅ 🌧 ❄️ 🌊".split(' '),
    "🍕" to "🍏 🍎 🍐 🍊 🍋 🍌 🍉 🍇 🍓 🍒 🍑 🥭 🍍 🥥 🥝 🍅 🥑 🍆 🥔 🥕 🌽 🌶 🥒 🍞 🥐 🧀 🥚 🍳 🥞 🥓 🍗 🍖 🌭 🍔 🍟 🍕 🥪 🌮 🌯 🥗 🍝 🍜 🍲 🍛 🍣 🍱 🥟 🍤 🍚 🍰 🎂 🧁 🍫 🍬 🍭 🍩 🍪 ☕ 🍵 🥤 🧃 🧋".split(' '),
    "⚽" to "⚽ 🏀 🏈 ⚾ 🎾 🏐 🏉 🎱 🏓 🏸 🏏 🥊 🎮 🕹 🎲 ♟ 🎯 🎳 🎸 🎹 🎺 🎻 🥁 🎤 🎧 🎬 🎨 🚗 🚕 🚌 🏎 🚓 🚑 🚒 🚲 🛵 🏍 ✈️ 🚀 🛸 🚢 ⛵ 🏠 🏡 🏢 🏰 🗼 🗽 🕌 ⛪ 🕋 🏝 🏔 🌋".split(' '),
    "💡" to "⌚ 📱 💻 ⌨️ 🖥 🖨 🖱 💾 💿 📷 📸 📹 🎥 📞 ☎️ 📺 📻 🧭 ⏰ ⌛ 💡 🔦 🕯 💸 💵 💰 💳 💎 ⚖️ 🔧 🔨 🛠 ⚙️ 🔒 🔓 🔑 🗝 📦 📫 📝 📌 📍 📎 🖊 ✏️ 📚 📖 🔖 🏷 🗂 📁 📅 📈 📉 📊 🗑".split(' ')
)

/** Emoji keyboard with recent emoji. */
@Composable
fun EmojiPanel(local: SoulsLocal, onPick: (String) -> Unit) {
    var tab by remember { mutableIntStateOf(if (local.recentEmoji.isEmpty()) 1 else 0) }
    val tabs = listOf("🕘" to local.recentEmoji) + EmojiSets
    Column(Modifier.fillMaxWidth().height(280.dp).background(MaterialTheme.colorScheme.surface)) {
        LazyRow(contentPadding = PaddingValues(horizontal = 8.dp)) {
            items(tabs.size) { i ->
                Box(
                    Modifier.padding(4.dp).size(40.dp).clip(RoundedCornerShape(12.dp))
                        .background(if (tab == i) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f) else Color.Transparent).clickable { tab = i },
                    contentAlignment = Alignment.Center
                ) { Text(tabs[i].first, fontSize = 20.sp) }
            }
        }
        val list = tabs[tab].second
        if (list.isEmpty()) Text("Emoji you use will show here", Modifier.padding(20.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        LazyVerticalGrid(GridCells.Adaptive(44.dp), Modifier.fillMaxSize(), contentPadding = PaddingValues(6.dp)) {
            items(list) { e ->
                Box(Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)).clickable { local.usedEmoji(e); onPick(e) }, contentAlignment = Alignment.Center) {
                    Text(e, fontSize = 26.sp)
                }
            }
        }
    }
}

data class AttachItem(val key: String, val label: String, val icon: ImageVector, val color: Color)

val AttachItems = listOf(
    AttachItem("gallery", "Gallery", Icons.Rounded.PhotoLibrary, Color(0xFF7E57C2)),
    AttachItem("camera", "Camera", Icons.Rounded.PhotoCamera, Color(0xFFEC407A)),
    AttachItem("video", "Video", Icons.Rounded.Videocam, Color(0xFFEF5350)),
    AttachItem("file", "File", Icons.Rounded.InsertDriveFile, Color(0xFF42A5F5)),
    AttachItem("audio", "Music", Icons.Rounded.Audiotrack, Color(0xFFFF7043)),
    AttachItem("links", "LinkBin links", Icons.Rounded.Link, Color(0xFF26A69A)),
    AttachItem("library", "LinkBin files", Icons.Rounded.Folder, Color(0xFF8D6E63)),
    AttachItem("location", "Location", Icons.Rounded.LocationOn, Color(0xFF66BB6A)),
    AttachItem("contact", "Contact", Icons.Rounded.Person, Color(0xFF29B6F6)),
    AttachItem("poll", "Poll", Icons.Rounded.BarChart, Color(0xFFFFA726))
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AttachSheet(onPick: (String) -> Unit, onClose: () -> Unit) {
    Dialog(onDismissRequest = onClose) {
        Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.padding(18.dp)) {
                Text("Send", fontWeight = FontWeight.Bold, fontSize = 18.sp, modifier = Modifier.padding(bottom = 10.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    AttachItems.forEach { a ->
                        Column(Modifier.size(width = 72.dp, height = 84.dp).clip(RoundedCornerShape(14.dp)).clickable { onClose(); onPick(a.key) }, horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(Modifier.size(52.dp).clip(CircleShape).background(a.color), contentAlignment = Alignment.Center) { Icon(a.icon, null, tint = Color.White) }
                            Text(a.label, fontSize = 11.sp, maxLines = 2, modifier = Modifier.padding(top = 4.dp), lineHeight = 13.sp)
                        }
                    }
                }
                Text("Free plan: files up to 10 MB each", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 12.dp))
            }
        }
    }
}

/** Picked photos/videos/files before sending, with a caption. */
@Composable
fun MediaSendDialog(items: List<Triple<File, String, String>>, onClose: () -> Unit, onSend: (String) -> Unit) {
    var caption by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(if (items.size == 1) "Send 1 item" else "Send ${items.size} items") },
        text = {
            Column {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(items) { (f, name, mime) ->
                        val img by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, f.path) {
                            value = if (mime.startsWith("image/")) withContext(Dispatchers.IO) { SoulsRepo.loadScaled(f, 300)?.asImageBitmap() } else null
                        }
                        Box(Modifier.size(110.dp).clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
                            val i = img
                            if (i != null) Image(i, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                            else Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(6.dp)) {
                                Icon(if (mime.startsWith("video/")) Icons.Rounded.Videocam else Icons.Rounded.InsertDriveFile, null)
                                Text(name, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text(sizeText(f.length()), fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
                val big = items.filter { !it.third.startsWith("image/") && it.first.length() > SoulsRepo.MAX_FILE }
                if (big.isNotEmpty()) Text("${big.size} file(s) are over 10 MB and will be skipped.", color = MaterialTheme.colorScheme.error, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
                OutlinedTextField(caption, { caption = it }, placeholder = { Text("Add a caption…") }, modifier = Modifier.fillMaxWidth().padding(top = 10.dp), maxLines = 4)
            }
        },
        confirmButton = { TextButton(onClick = { onSend(caption.trim()) }) { Text("Send") } },
        dismissButton = { TextButton(onClick = onClose) { Text("Cancel") } }
    )
}

/** Choose chats to forward or share to. */
@Composable
fun ForwardDialog(title: String, local: SoulsLocal, onClose: () -> Unit, onPick: (List<SoulChat>) -> Unit) {
    val uid = SoulsState.uid ?: ""
    var picked by remember { mutableStateOf(setOf<String>()) }
    var q by remember { mutableStateOf("") }
    val chats = SoulsState.chats.orEmpty().filter { (it.canPost(uid)) && (q.isBlank() || it.titleFor(uid).contains(q, true)) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(title) },
        text = {
            Column {
                OutlinedTextField(q, { q = it }, singleLine = true, placeholder = { Text("Search") }, modifier = Modifier.fillMaxWidth())
                LazyColumn(Modifier.heightIn(max = 380.dp).padding(top = 6.dp)) {
                    items(chats, key = { it.id }) { c ->
                        Row(Modifier.fillMaxWidth().clickable { picked = if (c.id in picked) picked - c.id else picked + c.id }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            ChatAvatar(c, uid, 40.dp)
                            Text(local.nick(c.other(uid)).takeIf { c.isDirect && it.isNotBlank() } ?: c.titleFor(uid), Modifier.weight(1f).padding(horizontal = 10.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Checkbox(c.id in picked, { picked = if (it) picked + c.id else picked - c.id })
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = picked.isNotEmpty(), onClick = { onPick(SoulsState.chats.orEmpty().filter { it.id in picked }); onClose() }) { Text("Send to ${picked.size}") }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("Cancel") } }
    )
}

/** Pick saved links (one by one, or a whole folder). */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LinkPickerDialog(vm: VaultViewModel, onClose: () -> Unit, onSend: (List<Pair<String, String>>, String?) -> Unit) {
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
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(vertical = 6.dp)) {
                    item { FilterChip(folder == null, { folder = null }, label = { Text("All") }) }
                    items(folders, key = { it.id }) { f -> FilterChip(folder == f.id, { folder = f.id; picked = links.filter { it.folderId == f.id }.map { it.id }.toSet() }, label = { Text(f.name) }) }
                }
                LazyColumn(Modifier.heightIn(max = 340.dp)) {
                    items(shown, key = { it.id }) { l ->
                        Row(Modifier.fillMaxWidth().clickable { picked = if (l.id in picked) picked - l.id else picked + l.id }, verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(l.id in picked, { picked = if (it) picked + l.id else picked - l.id })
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
                if (folder != null) TextButton(onClick = { onSend(chosen, folders.firstOrNull { it.id == folder }?.name ?: "Folder"); onClose() }, enabled = chosen.isNotEmpty()) { Text("As folder") }
                TextButton(onClick = { onSend(chosen, null); onClose() }, enabled = chosen.isNotEmpty()) { Text("Send ${chosen.size}") }
            }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("Cancel") } }
    )
}

/** Pick files kept in LinkBin's library. */
@Composable
fun LibraryPickerDialog(vm: VaultViewModel, onClose: () -> Unit, onSend: (List<Triple<File, String, String>>) -> Unit) {
    val files by vm.files.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf("") }
    var picked by remember { mutableStateOf(setOf<Long>()) }
    val shown = files.filter { query.isBlank() || it.name.contains(query, true) }.take(300)
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Send LinkBin files") },
        text = {
            Column {
                OutlinedTextField(query, { query = it }, singleLine = true, placeholder = { Text("Search files") }, modifier = Modifier.fillMaxWidth())
                LazyColumn(Modifier.heightIn(max = 380.dp).padding(top = 6.dp)) {
                    items(shown, key = { it.id }) { f ->
                        Row(Modifier.fillMaxWidth().clickable { picked = if (f.id in picked) picked - f.id else picked + f.id }, verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(f.id in picked, { picked = if (it) picked + f.id else picked - f.id })
                            Column(Modifier.weight(1f)) {
                                Text(f.name, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 14.sp)
                                Text(sizeText(f.size) + if (f.size > SoulsRepo.MAX_FILE && f.kind != "image") " · too big" else "", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = picked.isNotEmpty(), onClick = {
                onSend(files.filter { it.id in picked }.mapNotNull { f -> File(f.path).takeIf { it.exists() }?.let { Triple(it, f.name, f.mime) } }); onClose()
            }) { Text("Send ${picked.size}") }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("Cancel") } }
    )
}

/** Share someone's contact card. */
@Composable
fun ContactPickerDialog(local: SoulsLocal, onClose: () -> Unit, onPick: (Soul) -> Unit) {
    val uid = SoulsState.uid ?: ""
    val ids = remember { (SoulsState.chats.orEmpty().filter { it.isDirect }.map { it.other(uid) } + local.contacts() + uid).distinct() }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Share a contact") },
        text = {
            LazyColumn(Modifier.heightIn(max = 420.dp)) {
                items(ids, key = { it }) { id ->
                    val s by produceState<Soul?>(null, id) { value = SoulsRepo.user(id) }
                    s?.let { p -> PersonRow(p, local, sub = if (p.uid == uid) "You" else "Soul ID " + prettyId(p.code)) { onPick(p); onClose() } }
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Cancel") } }
    )
}

@Composable
fun PollDialog(onClose: () -> Unit, onSend: (String, List<String>) -> Unit) {
    var q by remember { mutableStateOf("") }
    var opts by remember { mutableStateOf(listOf("", "")) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("New poll") },
        text = {
            LazyColumn(Modifier.heightIn(max = 420.dp)) {
                item { OutlinedTextField(q, { q = it }, label = { Text("Question") }, modifier = Modifier.fillMaxWidth()) }
                items(opts.size) { i ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(opts[i], { v -> opts = opts.toMutableList().also { it[i] = v } }, singleLine = true, label = { Text("Option ${i + 1}") }, modifier = Modifier.weight(1f).padding(top = 6.dp))
                        if (opts.size > 2) IconButton(onClick = { opts = opts.filterIndexed { j, _ -> j != i } }) { Icon(Icons.Rounded.Close, "Remove") }
                    }
                }
                if (opts.size < 10) item { TextButton(onClick = { opts = opts + "" }) { Text("+ Add option") } }
            }
        },
        confirmButton = {
            val clean = opts.map { it.trim() }.filter { it.isNotEmpty() }
            TextButton(enabled = q.isNotBlank() && clean.size >= 2, onClick = { onSend(q.trim(), clean); onClose() }) { Text("Send poll") }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("Cancel") } }
    )
}

/** Full-screen photo (pinch to zoom) or video. */
@Composable
fun MediaViewer(vm: VaultViewModel, m: SoulMsg, f: File, onClose: () -> Unit, onForward: () -> Unit) {
    val ctx = LocalContext.current
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            if (m.kind == "video") {
                val player = remember { ExoPlayer.Builder(ctx).build().apply { setMediaItem(MediaItem.fromUri(android.net.Uri.fromFile(f))); prepare(); playWhenReady = true } }
                DisposableEffect(Unit) { onDispose { player.release() } }
                AndroidView({ c -> PlayerView(c).apply { this.player = player; layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT) } }, Modifier.fillMaxSize())
            } else {
                var scale by remember { mutableFloatStateOf(1f) }
                var ox by remember { mutableFloatStateOf(0f) }
                var oy by remember { mutableFloatStateOf(0f) }
                val img by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, f.path) { value = withContext(Dispatchers.IO) { SoulsRepo.loadScaled(f, 2400)?.asImageBitmap() } }
                img?.let { i ->
                    Image(i, null, Modifier.fillMaxSize().pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            scale = (scale * zoom).coerceIn(1f, 6f)
                            if (scale > 1f) { ox += pan.x; oy += pan.y } else { ox = 0f; oy = 0f }
                        }
                    }.graphicsLayer(scaleX = scale, scaleY = scale, translationX = ox, translationY = oy), contentScale = ContentScale.Fit)
                }
            }
            Row(Modifier.fillMaxWidth().statusBarsPadding().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) { Icon(Icons.Rounded.Close, "Close", tint = Color.White) }
                Column(Modifier.weight(1f)) {
                    Text(m.fromName, color = Color.White, fontWeight = FontWeight.Bold)
                    Text(dayLabel(m.at) + ", " + clock(m.at), color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp)
                }
                IconButton(onClick = onForward) { Icon(Icons.Rounded.Share, "Forward", tint = Color.White) }
                TextButton(onClick = {
                    val name = m.fileName.ifBlank { m.id + if (m.kind == "video") ".mp4" else ".jpg" }
                    val out = File(ctx.cacheDir, "souls/open/$name").apply { parentFile?.mkdirs() }
                    try { f.copyTo(out, overwrite = true); vm.saveChatFile(ctx, out, name, m.mime, false) } catch (e: Exception) { vm.say("Could not save") }
                }) { Text("Save", color = Color.White) }
            }
            if (m.text.isNotBlank()) Text(
                m.text, Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Color.Black.copy(alpha = 0.5f)).navigationBarsPadding().padding(16.dp),
                color = Color.White
            )
        }
    }
}

/** Wallpaper choices (plus your own photo). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WallpaperDialog(current: String, onPhoto: () -> Unit, onClose: () -> Unit, onPick: (String) -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Chat wallpaper") },
        text = {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                (listOf("theme", "plain") + WallColors.keys).forEach { k ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { onPick(k) }) {
                        Box(
                            Modifier.size(width = 64.dp, height = 96.dp).clip(RoundedCornerShape(12.dp))
                                .then(if (current == k) Modifier.background(MaterialTheme.colorScheme.primary).padding(3.dp).clip(RoundedCornerShape(10.dp)) else Modifier)
                        ) { ChatWallpaper(k) }
                        Text(k.replaceFirstChar { it.uppercase() }, fontSize = 11.sp)
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { onPhoto() }) {
                    Box(Modifier.size(width = 64.dp, height = 96.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.PhotoLibrary, null)
                    }
                    Text("My photo", fontSize = 11.sp)
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Done") } }
    )
}
