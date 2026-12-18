package com.blacklabs.datashelf.ui.souls

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import com.blacklabs.datashelf.ui.common.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.blacklabs.datashelf.VaultViewModel
import com.blacklabs.datashelf.souls.SoulsLocal
import com.blacklabs.datashelf.souls.SoulsRepo
import com.blacklabs.datashelf.souls.Story
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val StoryColors = listOf(0xFF12857A, 0xFF6C47E0, 0xFFE8631C, 0xFF1E6BD6, 0xFFD81B60, 0xFF2E7D32, 0xFF263238, 0xFFF9A825)

/** People whose stories you see: your chats, groups and contacts. */
private fun storyPeople(local: SoulsLocal): Set<String> {
    val my = SoulsState.uid ?: return emptySet()
    return (SoulsState.chats.orEmpty().filter { !it.isChannel }.flatMap { it.members } + local.contacts() + my).toSet() - local.blocked()
}

/** The stories strip at the top of the chat list (24-hour stories, like WhatsApp Status and Instagram). */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun StoriesRow(vm: VaultViewModel) {
    val local = remember(vm) { SoulsLocal(vm.prefs) }
    val my = SoulsState.uid ?: return
    val me = SoulsState.me ?: return
    val people = storyPeople(local)
    val now = System.currentTimeMillis()
    val all = SoulsState.stories.filter { it.uid in people && now - it.at < 24 * 3600_000L }
    val byUser = all.groupBy { it.uid }
    val mine = byUser[my].orEmpty()
    val others = byUser.filterKeys { it != my }.entries.sortedWith(compareBy<Map.Entry<String, List<Story>>> { e -> e.value.all { my in it.views } }.thenByDescending { e -> e.value.maxOf { it.at } })
    var compose by remember { mutableStateOf(false) }
    var viewing by remember { mutableStateOf<String?>(null) }
    LazyRow(contentPadding = PaddingValues(horizontal = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(vertical = 6.dp)) {
        item {
            StoryBubble(me.name, me.photo, me.avatar, if (mine.isEmpty()) null else MaterialTheme.colorScheme.outline, "My story", plus = true,
                onLong = { compose = true }) { if (mine.isEmpty()) compose = true else viewing = my }
        }
        items(others, key = { it.key }) { (uid, list) ->
            val unseen = list.any { my !in it.views }
            val first = list.first()
            StoryBubble(local.nick(uid).ifBlank { first.name }, first.photo, null, if (unseen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                local.nick(uid).ifBlank { first.name }.substringBefore(' ')) { viewing = uid }
        }
    }
    if (compose) StoryComposer(vm, onClose = { compose = false })
    viewing?.let { uid ->
        val order = listOf(my) + others.map { it.key }
        StoryViewer(vm, byUser, order, uid, onAdd = { viewing = null; compose = true }) { viewing = null }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun StoryBubble(name: String, photo: String, bytes: ByteArray?, ring: Color?, label: String, plus: Boolean = false, onLong: (() -> Unit)? = null, onClick: () -> Unit) {
    Column(
        Modifier.width(70.dp).clip(RoundedCornerShape(14.dp)).combinedClickable(onLongClick = onLong, onClick = onClick).padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box {
            if (ring != null) Box(Modifier.size(62.dp).clip(CircleShape).background(Brush.sweepGradient(listOf(ring, ring.copy(alpha = 0.6f), MaterialTheme.colorScheme.tertiary, ring))).padding(3.dp)) {
                Box(Modifier.fillMaxSize().clip(CircleShape).background(MaterialTheme.colorScheme.surface).padding(2.dp)) { SoulAvatar(name, photo, bytes, 52.dp) }
            } else Box(Modifier.size(62.dp).padding(3.dp)) { SoulAvatar(name, photo, bytes, 56.dp) }
            if (plus) PlusDot(Modifier.align(Alignment.BottomEnd))
        }
        Text(label, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 3.dp))
    }
}

/** Write a text story or post a photo. Stories disappear after 24 hours. */
@Composable
fun StoryComposer(vm: VaultViewModel, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var text by remember { mutableStateOf("") }
    var bg by remember { mutableLongStateOf(StoryColors[0]) }
    var img by remember { mutableStateOf<ByteArray?>(null) }
    var busy by remember { mutableStateOf(false) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { u ->
        if (u != null) scope.launch {
            img = withContext(Dispatchers.IO) {
                copyIn(ctx, u)?.first?.let { f ->
                    var q = 78; var bytes: ByteArray?
                    val bmp = SoulsRepo.loadScaled(f, 1280) ?: return@let null
                    do {
                        bytes = java.io.ByteArrayOutputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, q, it); it.toByteArray() }
                        q -= 12
                    } while (bytes!!.size > 700 * 1024 && q > 20)
                    bytes
                }
            }
            if (img == null) vm.say("Can't use that photo")
        }
    }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(Color(bg))) {
            val pic = bytesImage(img)
            if (pic != null) Image(pic, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
            TextField(
                text, { text = it.take(300) }, Modifier.align(if (pic != null) Alignment.BottomCenter else Alignment.Center).fillMaxWidth().padding(24.dp).then(if (pic != null) Modifier.padding(bottom = 80.dp) else Modifier),
                placeholder = { Text(if (pic != null) "Add a caption…" else "Type a story", color = Color.White.copy(alpha = 0.6f), fontSize = if (pic != null) 16.sp else 26.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) },
                textStyle = MaterialTheme.typography.headlineSmall.copy(color = Color.White, textAlign = TextAlign.Center, fontSize = if (pic != null) 16.sp else 26.sp),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = if (pic != null) Color.Black.copy(alpha = 0.4f) else Color.Transparent, unfocusedContainerColor = if (pic != null) Color.Black.copy(alpha = 0.4f) else Color.Transparent,
                    focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent, cursorColor = Color.White
                )
            )
            Row(Modifier.fillMaxWidth().statusBarsPadding().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) { Icon(Icons.Rounded.Close, "Close", tint = Color.White) }
                Text("New story · 24 hours", color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                IconButton(onClick = { pick.launch("image/*") }) { Icon(Icons.Rounded.PhotoLibrary, "Photo", tint = Color.White) }
            }
            Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                if (pic == null) Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StoryColors.forEach { c ->
                        Box(Modifier.size(28.dp).clip(CircleShape).background(Color.White).padding(if (c == bg) 3.dp else 1.dp).clip(CircleShape).background(Color(c)).clickable { bg = c })
                    }
                } else Box(Modifier.weight(1f))
                Button(enabled = !busy && (text.isNotBlank() || img != null), onClick = {
                    val me = SoulsState.me ?: return@Button
                    busy = true
                    vm.launchSafe {
                        try { SoulsRepo.postStory(me, if (img != null) "photo" else "text", text.trim(), bg, img); vm.say("Story posted"); onClose() } finally { busy = false }
                    }
                }) { Icon(Icons.AutoMirrored.Rounded.Send, null, Modifier.size(18.dp)); Text(if (busy) " Posting…" else " Post") }
            }
        }
    }
}

@Composable
private fun StoryViewer(vm: VaultViewModel, byUser: Map<String, List<Story>>, order: List<String>, start: String, onAdd: () -> Unit, onClose: () -> Unit) {
    val local = remember(vm) { SoulsLocal(vm.prefs) }
    val my = SoulsState.uid ?: ""
    val people = order.filter { byUser[it].orEmpty().isNotEmpty() }
    var who by remember { mutableIntStateOf(people.indexOf(start).coerceAtLeast(0)) }
    var idx by remember { mutableIntStateOf(0) }
    var progress by remember { mutableFloatStateOf(0f) }
    var paused by remember { mutableStateOf(false) }
    var reply by remember { mutableStateOf("") }
    val uid = people.getOrNull(who)
    val list = byUser[uid].orEmpty().sortedBy { it.at }
    val s = list.getOrNull(idx)
    fun next() { if (idx < list.size - 1) idx++ else if (who < people.size - 1) { who++; idx = 0 } else onClose() }
    fun prev() { if (idx > 0) idx-- else if (who > 0) { who--; idx = 0 } }
    LaunchedEffect(s?.id) {
        if (s == null) { onClose(); return@LaunchedEffect }
        SoulsRepo.viewStory(s)
        progress = 0f
        while (progress < 1f) { delay(50); if (!paused && reply.isBlank()) progress += 50f / 5500f }
        next()
    }
    if (s == null) return
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(if (s.kind == "photo") Color.Black else Color(s.bg)).pointerInput(s.id) {
            detectTapGestures(
                onPress = { paused = true; tryAwaitRelease(); paused = false },
                onTap = { o -> if (o.x < size.width / 3f) prev() else next() }
            )
        }) {
            val pic = bytesImage(s.img)
            if (pic != null) Image(pic, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
            if (s.text.isNotBlank()) Text(
                s.text, Modifier.align(if (pic != null) Alignment.BottomCenter else Alignment.Center).fillMaxWidth()
                    .then(if (pic != null) Modifier.background(Color.Black.copy(alpha = 0.45f)).padding(bottom = 90.dp) else Modifier).padding(24.dp),
                color = Color.White, fontSize = if (pic != null) 16.sp else 28.sp, fontWeight = if (pic != null) FontWeight.Normal else FontWeight.Bold, textAlign = TextAlign.Center
            )
            Column(Modifier.fillMaxWidth().statusBarsPadding().padding(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    list.forEachIndexed { i, _ ->
                        LinearProgressIndicator(
                            progress = { if (i < idx) 1f else if (i == idx) progress else 0f }, modifier = Modifier.weight(1f).height(3.dp).clip(RoundedCornerShape(2.dp)),
                            color = Color.White, trackColor = Color.White.copy(alpha = 0.35f)
                        )
                    }
                }
                Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    SoulAvatar(s.name, s.photo, if (s.uid == my) SoulsState.me?.avatar else null, 38.dp)
                    Column(Modifier.weight(1f).padding(start = 10.dp)) {
                        Text(if (s.uid == my) "My story" else local.nick(s.uid).ifBlank { s.name }, color = Color.White, fontWeight = FontWeight.Bold)
                        Text(chatTime(s.at), color = Color.White.copy(alpha = 0.75f), fontSize = 12.sp)
                    }
                    if (s.uid == my) IconButton(onClick = { vm.launchSafe { SoulsRepo.deleteStory(s); vm.say("Story deleted") }; next() }) { Icon(Icons.Rounded.DeleteOutline, "Delete", tint = Color.White) }
                    IconButton(onClick = onClose) { Icon(Icons.Rounded.Close, "Close", tint = Color.White) }
                }
            }
            Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                if (s.uid == my) {
                    Icon(Icons.Rounded.Visibility, null, tint = Color.White)
                    Text("  ${s.views.size} view${if (s.views.size == 1) "" else "s"}", color = Color.White, modifier = Modifier.weight(1f))
                    Button(onClick = onAdd) { Text("Add story") }
                } else {
                    TextField(
                        reply, { reply = it }, Modifier.weight(1f), singleLine = true, placeholder = { Text("Reply…", color = Color.White.copy(alpha = 0.7f)) }, shape = RoundedCornerShape(24.dp),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.White.copy(alpha = 0.18f), unfocusedContainerColor = Color.White.copy(alpha = 0.18f),
                            focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent, focusedTextColor = Color.White, unfocusedTextColor = Color.White
                        )
                    )
                    IconButton(enabled = reply.isNotBlank(), onClick = {
                        val me = SoulsState.me ?: return@IconButton
                        val t = reply.trim(); reply = ""
                        vm.launchSafe {
                            val other = SoulsRepo.user(s.uid) ?: return@launchSafe
                            val chatId = SoulsRepo.openDirect(me, other)
                            SoulsRepo.send(chatId, me, "text", t, mapOf("replyId" to "story", "replyName" to "Story", "replyText" to s.text.ifBlank { "📷 Photo story" }.take(80)))
                            vm.say("Reply sent")
                        }
                    }) { Icon(Icons.AutoMirrored.Rounded.Send, "Send", tint = Color.White) }
                }
            }
        }
    }
}
