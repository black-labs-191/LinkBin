package com.blacklabs.linkbin.ui.chat

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Forward
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.blacklabs.linkbin.VaultViewModel
import com.blacklabs.linkbin.chat.Chat
import com.blacklabs.linkbin.chat.ChatRepo
import com.blacklabs.linkbin.chat.ChatUser
import com.blacklabs.linkbin.chat.Message
import com.blacklabs.linkbin.data.MetadataFetcher
import com.blacklabs.linkbin.data.PageMeta
import com.blacklabs.linkbin.ui.common.AlertDialog
import com.blacklabs.linkbin.ui.common.Icon
import com.blacklabs.linkbin.ui.common.ToolPill
import com.blacklabs.linkbin.ui.common.sizeText
import com.blacklabs.linkbin.ui.theme.Studio
import com.blacklabs.linkbin.ui.theme.ornament
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

private fun copyIn(ctx: Context, uri: Uri): Triple<File, String, String>? = try {
    var name = "file"
    ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c -> if (c.moveToFirst()) name = c.getString(0) ?: name }
    val mime = ctx.contentResolver.getType(uri) ?: "application/octet-stream"
    val f = File(ctx.cacheDir, "chat-out/" + System.nanoTime()).apply { parentFile?.mkdirs() }
    ctx.contentResolver.openInputStream(uri)?.use { i -> f.outputStream().use { i.copyTo(it) } }
    Triple(f, name, mime)
} catch (e: Exception) { null }

fun canAutoDownload(ctx: Context, vm: VaultViewModel): Boolean {
    val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
    val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
    val wifi = caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) || caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    return if (wifi) vm.prefs.custom("chat.autoWifi", "1") == "1" else vm.prefs.custom("chat.autoMobile", "0") == "1"
}

private fun saveToGallery(ctx: Context, file: File, name: String, mime: String) {
    if (Build.VERSION.SDK_INT < 29) return
    try {
        val collection = if (mime.startsWith("video/")) MediaStore.Video.Media.EXTERNAL_CONTENT_URI else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        val values = android.content.ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, mime)
            put(MediaStore.MediaColumns.RELATIVE_PATH, "Pictures/LinkSouls")
        }
        val uri = ctx.contentResolver.insert(collection, values) ?: return
        ctx.contentResolver.openOutputStream(uri)?.use { out -> file.inputStream().use { it.copyTo(out) } }
    } catch (_: Exception) { }
}

/** One LinkSouls conversation (direct, group or channel). */
@Composable
fun ChatRoom(vm: VaultViewModel, chatId: String, chat: Chat?, me: ChatUser, allChats: List<Chat>, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = vm.prefs
    var messages by remember { mutableStateOf<List<Message>>(emptyList()) }
    var text by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf<Float?>(null) }
    var menu by remember { mutableStateOf(false) }
    var themeAsk by remember { mutableStateOf(false) }
    var pickLinks by remember { mutableStateOf(false) }
    var attachSheet by remember { mutableStateOf(false) }
    var emojiPanel by remember { mutableStateOf(false) }
    var action by remember { mutableStateOf<Message?>(null) }
    var replyTo by remember { mutableStateOf<Message?>(null) }
    var editing by remember { mutableStateOf<Message?>(null) }
    var forwardMsgs by remember { mutableStateOf<List<Message>>(emptyList()) }
    var selected by remember { mutableStateOf<Set<String>>(emptySet()) }
    var info by remember { mutableStateOf(false) }
    var callsSoon by remember { mutableStateOf(false) }
    var searchMode by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var themeKey by remember { mutableStateOf(themeOf(vm, chatId).key) }
    var otherUser by remember { mutableStateOf<ChatUser?>(null) }
    var lastTypingSent by remember { mutableLongStateOf(0L) }
    var tickNow by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val theme = ChatThemes.firstOrNull { it.key == themeKey } ?: ChatThemes[0]
    val list = rememberLazyListState()
    val receiptsOff = prefs.custom("chat.privacy.receiptsOff", "0") == "1"
    val muted = SoulLocal.contains(prefs, SoulLocal.MUTED, chatId)
    var mutedState by remember { mutableStateOf(muted) }

    DisposableEffect(chatId) {
        val reg = ChatRepo.listenMessages(chatId, { all ->
            val cleared = prefs.custom("chat.clear.$chatId", "0").toLongOrNull() ?: 0L
            val deletedLocal = SoulLocal.all(prefs, SoulLocal.DELETED_LOCAL)
            val now = System.currentTimeMillis()
            messages = all.filter {
                it.at > cleared && me.uid !in it.deletedFor && "$chatId:${it.id}" !in deletedLocal &&
                    (it.disappearAt == 0L || it.disappearAt > now)
            }
            // Best-effort cleanup of my own expired disappearing messages.
            all.filter { it.from == me.uid && it.disappearAt in 1 until now && !it.deleted }
                .forEach { m -> scope.launch { ChatRepo.deleteMessage(chatId, m) } }
        }, { vm.say("LinkSouls: $it") })
        onDispose { reg?.remove() }
    }
    DisposableEffect(chat?.otherUid(me.uid)) {
        val other = chat?.takeIf { !it.group && !it.channel }?.otherUid(me.uid).orEmpty()
        val reg = if (other.isNotBlank()) ChatRepo.listenUser(other) { otherUser = it } else null
        onDispose { reg?.remove() }
    }
    LaunchedEffect(chatId) {
        ChatRepo.markDelivered(chatId)
        while (true) { delay(5_000); tickNow = System.currentTimeMillis() }
    }
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            if (!searchMode) list.scrollToItem(messages.size - 1)
            SoulLocal.markLocalRead(prefs, chatId)
            if (!receiptsOff) ChatRepo.markRead(chatId)
            if (chat?.channel == true) messages.takeLast(5).forEach { if (it.from != me.uid) ChatRepo.countView(chatId, it) }
        }
    }
    com.blacklabs.linkbin.InnerBackHandler {
        when {
            selected.isNotEmpty() -> selected = emptySet()
            searchMode -> { searchMode = false; searchQuery = "" }
            emojiPanel -> emojiPanel = false
            editing != null -> editing = null
            replyTo != null -> replyTo = null
            else -> onBack()
        }
    }

    fun sendText() {
        val t = text.trim()
        if (t.isEmpty()) return
        text = ""
        val edit = editing; editing = null
        if (edit != null) {
            scope.launch { ChatRepo.editMessage(chatId, edit, t) }
            return
        }
        val reply = replyTo; replyTo = null
        val isLink = (t.startsWith("http://") || t.startsWith("https://")) && !t.contains(' ')
        val mentions = chat?.let { c ->
            c.members.filter { uid -> uid != me.uid && (c.names[uid]?.let { n -> n.isNotBlank() && t.contains("@$n") } == true) }
        } ?: emptyList()
        scope.launch {
            try {
                ChatRepo.sendRich(chatId, me, if (isLink) "link" else "text", t, if (isLink) t else "",
                    reply = reply, mentions = mentions, disappearSecs = chat?.disappearSecs ?: 0L)
            } catch (e: Exception) { vm.say("Not sent: ${e.message}") }
        }
    }

    fun sendFiles(uris: List<Uri>) {
        if (uris.isEmpty()) return
        val reply = replyTo; replyTo = null
        scope.launch {
            for (u in uris) {
                val (file, name, mime) = withContext(Dispatchers.IO) { copyIn(ctx, u) } ?: continue
                if (file.length() > ChatRepo.MAX_FILE && !mime.startsWith("image/")) { vm.say("$name is bigger than 15 MB — share big files as a link"); file.delete(); continue }
                sending = 0f
                val ok = try {
                    ChatRepo.sendFileRich(chatId, me, file, name, mime, reply = reply, disappearSecs = chat?.disappearSecs ?: 0L) { sending = it }
                } catch (e: Exception) { false }
                sending = null
                file.delete()
                if (!ok) vm.say("Could not send $name")
            }
        }
    }

    val attachDocs = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { sendFiles(it) }
    val attachMedia = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(10)) { sendFiles(it) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { bmp: Bitmap? ->
        if (bmp != null) scope.launch {
            val f = withContext(Dispatchers.IO) {
                val file = File(ctx.cacheDir, "chat-out/cam-${System.currentTimeMillis()}.jpg").apply { parentFile?.mkdirs() }
                FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.JPEG, 88, it) }
                file
            }
            sending = 0f
            val ok = try { ChatRepo.sendFileRich(chatId, me, f, f.name, "image/jpeg", disappearSecs = chat?.disappearSecs ?: 0L) { sending = it } } catch (e: Exception) { false }
            sending = null; f.delete()
            if (!ok) vm.say("Photo not sent")
        }
    }

    // Voice recording
    var recorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var recordFile by remember { mutableStateOf<File?>(null) }
    var recordStart by remember { mutableLongStateOf(0L) }
    var recordSecs by remember { mutableIntStateOf(0) }
    var amplitudes by remember { mutableStateOf<List<Int>>(emptyList()) }
    fun stopRecorder(send: Boolean) {
        val r = recorder ?: return
        val f = recordFile
        val secs = recordSecs
        val amps = amplitudes
        recorder = null; recordFile = null; recordSecs = 0; amplitudes = emptyList()
        try { r.stop() } catch (_: Exception) { }
        try { r.release() } catch (_: Exception) { }
        if (send && f != null && f.length() > 0 && secs >= 1) {
            val wave = amps.chunked(maxOf(1, amps.size / 28)).map { chunk -> (chunk.maxOrNull() ?: 0).coerceIn(2, 100) }
                .joinToString(",")
            scope.launch {
                sending = 0f
                val ok = try {
                    ChatRepo.sendFileRich(chatId, me, f, "voice-${System.currentTimeMillis()}.m4a", "audio/mp4",
                        kindOverride = "voice", durationMs = secs * 1000L, waveform = wave,
                        disappearSecs = chat?.disappearSecs ?: 0L) { sending = it }
                } catch (e: Exception) { false }
                sending = null; f.delete()
                if (!ok) vm.say("Voice message not sent")
            }
        } else f?.delete()
    }
    fun startRecorder() {
        try {
            val f = File(ctx.cacheDir, "chat-out/voice-${System.currentTimeMillis()}.m4a").apply { parentFile?.mkdirs() }
            @Suppress("DEPRECATION")
            val r = MediaRecorder().apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(64_000)
                setAudioSamplingRate(44_100)
                setOutputFile(f.path)
                prepare(); start()
            }
            recorder = r; recordFile = f; recordStart = System.currentTimeMillis(); recordSecs = 0; amplitudes = emptyList()
        } catch (e: Exception) { vm.say("Could not start recording") }
    }
    val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startRecorder() else vm.say("Microphone permission is needed for voice messages")
    }
    LaunchedEffect(recorder) {
        while (recorder != null) {
            delay(120)
            recordSecs = ((System.currentTimeMillis() - recordStart) / 1000).toInt()
            val amp = try { recorder?.maxAmplitude ?: 0 } catch (_: Exception) { 0 }
            amplitudes = amplitudes + (amp * 100 / 32767).coerceIn(2, 100)
            if (recordSecs >= 300) stopRecorder(true)
        }
    }
    DisposableEffect(Unit) { onDispose { try { recorder?.release() } catch (_: Exception) { } } }

    val title = chat?.titleFor(me.uid) ?: "LinkSouls"
    val typingNames = chat?.typing?.filter { it.key != me.uid && it.value > tickNow }
        ?.keys?.mapNotNull { chat.names[it] }.orEmpty()
    val subtitle = when {
        typingNames.isNotEmpty() -> if (chat?.group == true) "${typingNames.joinToString(", ")} typing…" else "typing…"
        chat == null -> ""
        chat.channel -> "${chat.members.size} subscribers"
        chat.group -> "${chat.members.size} members"
        otherUser?.online == true && otherUser?.hideLastSeen != true -> "online"
        otherUser != null && otherUser!!.lastSeenAt > 0 && !otherUser!!.hideLastSeen -> "last seen ${chatTime(otherUser!!.lastSeenAt)} ${clockTime(otherUser!!.lastSeenAt)}"
        else -> "LinkSouls"
    }
    val shown = if (searchMode && searchQuery.isNotBlank())
        messages.filter { it.text.contains(searchQuery, true) || it.fileName.contains(searchQuery, true) } else messages
    val canPost = chat?.canPost(me.uid) ?: true

    Column(Modifier.fillMaxSize().background(Brush.verticalGradient(theme.bg)).statusBarsPadding().navigationBarsPadding().imePadding()) {
        Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 2.dp) {
            if (selected.isNotEmpty()) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { selected = emptySet() }) { Icon(Icons.Rounded.Close, "Close selection") }
                    Text("${selected.size} selected", fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    IconButton(onClick = {
                        val sel = messages.filter { it.id in selected }
                        copyText(ctx, "messages", sel.joinToString("\n") { it.text.ifBlank { it.fileName } })
                        vm.say("Copied"); selected = emptySet()
                    }) { Icon(Icons.Rounded.ContentCopy, "Copy") }
                    IconButton(onClick = { forwardMsgs = messages.filter { it.id in selected }; selected = emptySet() }) {
                        Icon(Icons.AutoMirrored.Rounded.Forward, "Forward")
                    }
                    IconButton(onClick = {
                        messages.filter { it.id in selected }.forEach { m ->
                            SoulLocal.add(prefs, SoulLocal.DELETED_LOCAL, "$chatId:${m.id}")
                            scope.launch { ChatRepo.deleteForMe(chatId, m) }
                        }
                        messages = messages.filter { it.id !in selected }
                        selected = emptySet(); vm.say("Deleted for you")
                    }) { Icon(Icons.Rounded.Delete, "Delete for me") }
                }
            } else if (searchMode) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { searchMode = false; searchQuery = "" }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
                    OutlinedTextField(searchQuery, { searchQuery = it }, singleLine = true, placeholder = { Text("Search in this chat") },
                        modifier = Modifier.weight(1f))
                    Text("${shown.size}", Modifier.padding(horizontal = 10.dp), fontSize = 13.sp)
                }
            } else {
                Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
                    Row(Modifier.weight(1f).clickable { info = true }, verticalAlignment = Alignment.CenterVertically) {
                        Avatar(title, chat?.photoFor(me.uid) ?: "", 40)
                        Column(Modifier.padding(horizontal = 10.dp)) {
                            Text(title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(subtitle, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                color = if (typingNames.isNotEmpty()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    if (mutedState) Icon(Icons.Rounded.NotificationsOff, "Muted", Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (chat != null && !chat.channel) {
                        IconButton(onClick = { callsSoon = true }) { Icon(Icons.Rounded.Videocam, "Video call") }
                        IconButton(onClick = { callsSoon = true }) { Icon(Icons.Rounded.Call, "Voice call") }
                    }
                    IconButton(onClick = { searchMode = true }) { Icon(Icons.Rounded.Search, "Search in chat") }
                    Box {
                        IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, "More") }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(text = { Text(if (chat?.channel == true) "Channel info" else if (chat?.group == true) "Group info" else "Profile") },
                                leadingIcon = { Icon(Icons.Rounded.Info, null) }, onClick = { menu = false; info = true })
                            DropdownMenuItem(text = { Text(if (mutedState) "Unmute notifications" else "Mute notifications") },
                                leadingIcon = { Icon(Icons.Rounded.NotificationsOff, null) }, onClick = {
                                    menu = false
                                    mutedState = SoulLocal.toggle(prefs, SoulLocal.MUTED, chatId)
                                    vm.say(if (mutedState) "Muted" else "Unmuted")
                                })
                            DropdownMenuItem(text = { Text("Chat theme / wallpaper") }, onClick = { menu = false; themeAsk = true })
                            DropdownMenuItem(text = { Text("Share links from LinkBin") },
                                leadingIcon = { Icon(Icons.Rounded.Bookmarks, null) }, onClick = { menu = false; pickLinks = true })
                            DropdownMenuItem(text = { Text("Clear chat on this phone") }, onClick = {
                                menu = false; prefs.saveCustom("chat.clear.$chatId", System.currentTimeMillis().toString()); messages = emptyList()
                            })
                            if (chat != null && !chat.group && !chat.channel) DropdownMenuItem(text = { Text("Block") },
                                leadingIcon = { Icon(Icons.Rounded.Block, null) }, onClick = {
                                    menu = false
                                    val other = chat.otherUid(me.uid)
                                    SoulLocal.add(prefs, SoulLocal.BLOCKED, other)
                                    SoulLocal.setBlockedName(prefs, other, title)
                                    vm.say("Blocked. You won't see this chat."); onBack()
                                })
                            if (chat?.group == true) DropdownMenuItem(text = { Text("Leave group") }, onClick = {
                                menu = false; scope.launch { ChatRepo.leave(chatId); onBack() }
                            })
                            if (chat?.channel == true && chat.createdBy != me.uid) DropdownMenuItem(text = { Text("Unfollow channel") }, onClick = {
                                menu = false; scope.launch { ChatRepo.leave(chatId); onBack() }
                            })
                        }
                    }
                }
            }
        }
        chat?.pinnedMsgId?.takeIf { it.isNotBlank() }?.let {
            Surface(color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(horizontal = 14.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.PushPin, null, Modifier.size(15.dp), tint = MaterialTheme.colorScheme.primary)
                    Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                        Text("Pinned message", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        Text(chat.pinnedText, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (chat.isAdmin(me.uid) || !chat.group) IconButton(onClick = { scope.launch { ChatRepo.pinMessage(chatId, null) } }) {
                        Icon(Icons.Rounded.Close, "Unpin", Modifier.size(17.dp))
                    }
                }
            }
        }
        if ((chat?.disappearSecs ?: 0L) > 0) {
            Text("⏳ Disappearing messages on (${disappearLabel(chat!!.disappearSecs)})",
                fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 3.dp))
        }
        sending?.let { LinearProgressIndicator(progress = { it }, modifier = Modifier.fillMaxWidth()) }
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = list, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            items(shown.size, key = { shown[it].id }) { i ->
                val m = shown[i]
                Column {
                    if (i == 0 || !sameDay(shown[i - 1].at, m.at)) {
                        Box(Modifier.fillMaxWidth().padding(vertical = 6.dp), contentAlignment = Alignment.Center) {
                            Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.surfaceContainer) {
                                Text(dayLabel(m.at), fontSize = 11.sp, modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
                            }
                        }
                    }
                    Bubble(vm, chatId, m, m.from == me.uid, chat, me, theme,
                        selected = m.id in selected,
                        onTap = { if (selected.isNotEmpty()) selected = if (m.id in selected) selected - m.id else selected + m.id },
                        onLong = { if (selected.isEmpty()) action = m else selected = selected + m.id })
                }
            }
        }

        if (!canPost) {
            Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
                Text(
                    if (chat?.channel == true) "Only channel admins can post here. You can react to posts."
                    else "Only admins can send messages in this group right now.",
                    fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp)
                )
            }
        } else {
            (replyTo ?: editing)?.let { target ->
                Surface(color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(horizontal = 14.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(if (editing != null) "Edit message" else "Reply to ${target.fromName}",
                                fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            Text(target.text.ifBlank { target.fileName }, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        IconButton(onClick = { replyTo = null; if (editing != null) { editing = null; text = "" } }) {
                            Icon(Icons.Rounded.Close, "Cancel", Modifier.size(18.dp))
                        }
                    }
                }
            }
            // @mention suggestions
            val mentionQuery = text.substringAfterLast('@', "").takeIf { text.contains('@') && !it.contains(' ') && it.length <= 20 }
            if (chat?.group == true && mentionQuery != null && editing == null) {
                val candidates = chat.members.filter { it != me.uid }
                    .filter { (chat.names[it] ?: "").contains(mentionQuery, true) }.take(6)
                if (candidates.isNotEmpty()) LazyRow(
                    Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(candidates.size) { i ->
                        val uid = candidates[i]
                        ToolPill(selected = false, onClick = {
                            text = text.substringBeforeLast('@') + "@" + (chat.names[uid] ?: "") + " "
                        }, label = { Text("@" + (chat.names[uid] ?: "")) })
                    }
                }
            }
            if (emojiPanel) EmojiStickerPanel(
                onEmoji = { text += it },
                onSticker = { sticker ->
                    emojiPanel = false
                    scope.launch {
                        try { ChatRepo.sendRich(chatId, me, "sticker", sticker, disappearSecs = chat?.disappearSecs ?: 0L) }
                        catch (_: Exception) { vm.say("Not sent") }
                    }
                }
            )
            if (recorder != null) {
                Surface(color = MaterialTheme.colorScheme.errorContainer, modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(10.dp).clip(CircleShape).background(MaterialTheme.colorScheme.error))
                        Text("  Recording ${recordSecs / 60}:${String.format("%02d", recordSecs % 60)}", Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                        TextButton(onClick = { stopRecorder(false) }) { Text("Cancel") }
                        Button(onClick = { stopRecorder(true) }) { Text("Send") }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(6.dp), verticalAlignment = Alignment.Bottom) {
                IconButton(onClick = { emojiPanel = !emojiPanel }) { Icon(Icons.Rounded.EmojiEmotions, "Emoji and stickers") }
                IconButton(onClick = { attachSheet = true }) { Icon(Icons.Rounded.AttachFile, "Attach") }
                val enterSends = prefs.custom("chat.enter", "") == "1"
                TextField(
                    text, { v ->
                        if (enterSends && v.endsWith("\n") && v.trim().isNotEmpty()) { text = v; sendText() }
                        else {
                            text = v
                            val now = System.currentTimeMillis()
                            if (v.isNotBlank() && now - lastTypingSent > 3_000) {
                                lastTypingSent = now
                                scope.launch { ChatRepo.setTyping(chatId) }
                            }
                        }
                    }, placeholder = { Text("Message") }, maxLines = 5,
                    colors = TextFieldDefaults.colors(focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).clip(RoundedCornerShape(24.dp))
                )
                if (text.isBlank() && editing == null) {
                    IconButton(onClick = {
                        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) startRecorder()
                        else micPermission.launch(Manifest.permission.RECORD_AUDIO)
                    }) { Icon(Icons.Rounded.Mic, "Voice message", tint = MaterialTheme.colorScheme.primary) }
                } else {
                    IconButton(onClick = { sendText() }) { Icon(Icons.AutoMirrored.Rounded.Send, "Send", tint = MaterialTheme.colorScheme.primary) }
                }
            }
        }
    }

    if (callsSoon) AlertDialog(
        onDismissRequest = { callsSoon = false },
        title = { Text("Calls coming soon") },
        text = { Text("Voice and video calls are not in LinkSouls yet. Messages, voice notes, photos and files work today — calls will arrive in a future LinkBin update.") },
        confirmButton = { TextButton(onClick = { callsSoon = false }) { Text("OK") } }
    )
    if (themeAsk) AlertDialog(
        onDismissRequest = { themeAsk = false },
        title = { Text("Theme / wallpaper for this chat") },
        text = { ThemeChips(themeKey) { themeKey = it; prefs.saveCustom("chat.theme.$chatId", it) } },
        confirmButton = { TextButton(onClick = { themeAsk = false }) { Text("Done") } }
    )
    if (attachSheet) AlertDialog(
        onDismissRequest = { attachSheet = false },
        title = { Text("Attach") },
        text = {
            Column {
                TextButton(onClick = {
                    attachSheet = false
                    attachMedia.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                }) { Icon(Icons.Rounded.PhotoLibrary, null); Text("  Photo or video from gallery") }
                TextButton(onClick = { attachSheet = false; camera.launch(null) }) {
                    Icon(Icons.Rounded.CameraAlt, null); Text("  Camera")
                }
                TextButton(onClick = { attachSheet = false; attachDocs.launch(arrayOf("*/*")) }) {
                    Icon(Icons.Rounded.Description, null); Text("  Document or file")
                }
                TextButton(onClick = { attachSheet = false; pickLinks = true }) {
                    Icon(Icons.Rounded.Bookmarks, null); Text("  Link from LinkBin")
                }
            }
        },
        confirmButton = { TextButton(onClick = { attachSheet = false }) { Text("Cancel") } }
    )
    if (pickLinks) LinkPicker(vm, onClose = { pickLinks = false }) { picked, asFolder ->
        scope.launch {
            try {
                if (asFolder != null) ChatRepo.sendRich(chatId, me, "folder", asFolder + "\n" + picked.joinToString("\n") { (t, u) -> "$t | $u" },
                    disappearSecs = chat?.disappearSecs ?: 0L)
                else picked.forEach { (t, u) -> ChatRepo.sendRich(chatId, me, "link", t, u, disappearSecs = chat?.disappearSecs ?: 0L) }
            } catch (e: Exception) { vm.say("Not sent") }
        }
    }
    if (forwardMsgs.isNotEmpty()) ForwardDialog(vm, allChats, me, onClose = { forwardMsgs = emptyList() }) { target ->
        val msgs = forwardMsgs; forwardMsgs = emptyList()
        scope.launch {
            for (m in msgs) forwardOne(ctx, vm, chatId, target, me, m)
            vm.say("Forwarded to ${target.titleFor(me.uid)}")
        }
    }
    if (info && chat != null) RoomInfoDialog(
        vm, chat, me, otherUser, messages, allChats,
        onClose = { info = false },
        onSearch = { info = false; searchMode = true },
        onClear = { prefs.saveCustom("chat.clear.$chatId", System.currentTimeMillis().toString()); messages = emptyList() },
        onLeft = { info = false; onBack() }
    )
    var styleMessage by remember { mutableStateOf<String?>(null) }
    styleMessage?.let { key -> com.blacklabs.linkbin.ui.home.StylePicker(prefs, key) { styleMessage = null } }
    action?.let { m ->
        MessageActions(vm, chatId, chat, me, m,
            onClose = { action = null },
            onReply = { replyTo = m; action = null },
            onEdit = { editing = m; text = m.text; action = null },
            onForward = { forwardMsgs = listOf(m); action = null },
            onSelect = { selected = setOf(m.id); action = null },
            onStyle = { styleMessage = "bubble.message.$chatId.${m.id}"; action = null },
            onDeletedForMe = { messages = messages.filter { it.id != m.id }; action = null })
    }
}

fun disappearLabel(secs: Long): String = when {
    secs <= 0 -> "Off"
    secs < 3600 -> "${secs / 60} minutes"
    secs < 24 * 3600 -> "${secs / 3600} hours"
    else -> "${secs / (24 * 3600)} days"
}

private suspend fun forwardOne(ctx: Context, vm: VaultViewModel, fromChat: String, target: Chat, me: ChatUser, m: Message) {
    try {
        when {
            m.parts > 0 -> {
                val f = ChatRepo.download(ctx, fromChat, m)
                if (f != null) ChatRepo.sendFileRich(target.id, me, f, m.fileName, m.mime,
                    kindOverride = if (m.kind == "voice") "voice" else "", caption = m.text,
                    durationMs = m.durationMs, waveform = m.waveform, forwarded = true)
            }
            m.kind == "link" -> ChatRepo.sendRich(target.id, me, "link", m.text, m.url, forwarded = true)
            else -> ChatRepo.sendRich(target.id, me, m.kind, m.text, m.url, forwarded = true)
        }
    } catch (_: Exception) { vm.say("Forward failed") }
}

@Composable
private fun ForwardDialog(vm: VaultViewModel, chats: List<Chat>, me: ChatUser, onClose: () -> Unit, onPick: (Chat) -> Unit) {
    var query by remember { mutableStateOf("") }
    val shown = chats.filter { query.isBlank() || it.titleFor(me.uid).contains(query, true) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Forward to…") },
        text = {
            Column {
                OutlinedTextField(query, { query = it }, singleLine = true, placeholder = { Text("Search chats") }, modifier = Modifier.fillMaxWidth())
                LazyColumn(Modifier.heightIn(max = 380.dp)) {
                    items(shown, key = { it.id }) { c ->
                        Row(Modifier.fillMaxWidth().clickable { onPick(c) }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Avatar(c.titleFor(me.uid), c.photoFor(me.uid), 38)
                            Text("  " + c.titleFor(me.uid), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Cancel") } }
    )
}

@Composable
private fun EmojiStickerPanel(onEmoji: (String) -> Unit, onSticker: (String) -> Unit) {
    var tab by remember { mutableStateOf("Emoji") }
    Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("Emoji", "Stickers").forEach { t ->
                    ToolPill(selected = tab == t, onClick = { tab = t }, label = { Text(t) })
                }
            }
            LazyVerticalGrid(GridCells.Fixed(8), Modifier.fillMaxWidth().height(190.dp).padding(top = 6.dp)) {
                items(if (tab == "Emoji") SoulEmojis else SoulStickers) { e ->
                    Box(
                        Modifier.size(44.dp).clip(RoundedCornerShape(10.dp))
                            .clickable { if (tab == "Emoji") onEmoji(e) else onSticker(e) },
                        contentAlignment = Alignment.Center
                    ) { Text(e, fontSize = if (tab == "Emoji") 24.sp else 32.sp) }
                }
            }
        }
    }
}

@Composable
private fun MessageActions(
    vm: VaultViewModel, chatId: String, chat: Chat?, me: ChatUser, m: Message,
    onClose: () -> Unit, onReply: () -> Unit, onEdit: () -> Unit, onForward: () -> Unit,
    onSelect: () -> Unit, onStyle: () -> Unit, onDeletedForMe: () -> Unit
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = vm.prefs
    var starred by remember { mutableStateOf(SoulLocal.contains(prefs, SoulLocal.STARRED, "$chatId:${m.id}")) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(m.fromName.ifBlank { "Message" }) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (!m.deleted) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    ReactionEmojis.forEach { e ->
                        val mine = m.reactions[me.uid] == e
                        Box(
                            Modifier.size(42.dp).clip(CircleShape)
                                .background(if (mine) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                                .clickable { scope.launch { ChatRepo.react(chatId, m, if (mine) null else e) }; onClose() },
                            contentAlignment = Alignment.Center
                        ) { Text(e, fontSize = 22.sp) }
                    }
                }
                if (chat?.canPost(me.uid) != false && !m.deleted) TextButton(onClick = onReply) {
                    Icon(Icons.AutoMirrored.Rounded.Reply, null); Text("  Reply")
                }
                if (!m.deleted) TextButton(onClick = onForward) {
                    Icon(Icons.AutoMirrored.Rounded.Forward, null); Text("  Forward")
                }
                if (m.text.isNotBlank()) TextButton(onClick = {
                    copyText(ctx, "message", m.text); onClose(); vm.say("Copied")
                }) { Icon(Icons.Rounded.ContentCopy, null); Text("  Copy text") }
                if (m.from == me.uid && !m.deleted && (m.kind == "text" || m.kind == "link")) TextButton(onClick = onEdit) {
                    Icon(Icons.Rounded.Edit, null); Text("  Edit")
                }
                if (!m.deleted) TextButton(onClick = {
                    scope.launch { ChatRepo.pinMessage(chatId, if (chat?.pinnedMsgId == m.id) null else m) }; onClose()
                }) { Icon(Icons.Rounded.PushPin, null); Text(if (chat?.pinnedMsgId == m.id) "  Unpin message" else "  Pin message") }
                TextButton(onClick = {
                    starred = SoulLocal.toggle(prefs, SoulLocal.STARRED, "$chatId:${m.id}")
                    vm.say(if (starred) "Starred" else "Unstarred"); onClose()
                }) {
                    Icon(if (starred) Icons.Rounded.Star else Icons.Rounded.StarBorder, null)
                    Text(if (starred) "  Unstar" else "  Star")
                }
                TextButton(onClick = onSelect) { Icon(Icons.Rounded.CheckBox, null); Text("  Select") }
                if (m.id.isNotBlank()) TextButton(onClick = onStyle) { Text("Style this bubble") }
                if (m.url.isNotBlank()) TextButton(onClick = { onClose(); vm.openEditor(null, m.url) }) { Text("Save link to LinkBin") }
                if (m.kind == "folder") TextButton(onClick = {
                    onClose()
                    val lines = m.text.lines()
                    vm.saveLinks(lines.drop(1).mapNotNull { l -> l.split(" | ").takeIf { it.size == 2 }?.let { it[0] to it[1] } },
                        lines.firstOrNull()?.ifBlank { "From LinkSouls" } ?: "From LinkSouls")
                }) { Text("Save all links as a bin") }
                if (m.parts > 0 && !m.deleted) TextButton(onClick = {
                    onClose()
                    scope.launch {
                        ChatRepo.download(ctx, chatId, m)?.let { vm.saveChatFile(ctx, it, m.fileName, m.mime, open = false) }
                            ?: vm.say("Download failed — tap the file to retry")
                    }
                }) { Icon(Icons.Rounded.Download, null); Text("  Save file to LinkBin") }
                TextButton(onClick = {
                    SoulLocal.add(prefs, SoulLocal.DELETED_LOCAL, "$chatId:${m.id}")
                    scope.launch { ChatRepo.deleteForMe(chatId, m) }
                    onDeletedForMe()
                }) { Icon(Icons.Rounded.Delete, null); Text("  Delete for me") }
                if ((m.from == me.uid || (chat != null && chat.group && chat.isAdmin(me.uid))) && !m.deleted) TextButton(onClick = {
                    onClose(); scope.launch { ChatRepo.deleteMessage(chatId, m) }
                }) { Text("Delete for everyone", color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Close") } }
    )
}

@Composable
private fun Bubble(
    vm: VaultViewModel, chatId: String, m: Message, mine: Boolean, chat: Chat?, me: ChatUser,
    theme: ChatTheme, selected: Boolean, onTap: () -> Unit, onLong: () -> Unit
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val bg = if (mine) theme.mine else theme.theirs
    val fg = if (mine) theme.mineText else theme.theirsText
    val bubbleStyle = vm.prefs.custom("chat.bubble", "round")
    val size = when (vm.prefs.custom("chat.text", "m")) { "s" -> 13.sp; "l" -> 18.sp; else -> 15.sp }
    val ticksOn = vm.prefs.custom("chat.ticks", "1") == "1" && vm.prefs.custom("chat.privacy.receiptsOff", "0") != "1"
    val starred = SoulLocal.contains(vm.prefs, SoulLocal.STARRED, "$chatId:${m.id}")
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
    var downloadProgress by remember(m.id) { mutableStateOf<Float?>(null) }
    var downloadFailed by remember(m.id) { mutableStateOf(false) }

    fun openAttachment() {
        if (m.parts <= 0 || m.uploading) return
        scope.launch {
            downloadFailed = false
            downloadProgress = 0f
            val f = ChatRepo.download(ctx, chatId, m) { downloadProgress = it }
            downloadProgress = null
            if (f != null) {
                if (vm.prefs.custom("chat.saveGallery", "0") == "1" && (m.mime.startsWith("image/") || m.mime.startsWith("video/")))
                    withContext(Dispatchers.IO) { saveToGallery(ctx, f, m.fileName, m.mime) }
                vm.saveChatFile(ctx, f, m.fileName, m.mime, open = true)
            } else { downloadFailed = true; vm.say("Download failed — tap to retry") }
        }
    }

    Row(
        Modifier.fillMaxWidth()
            .background(if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else Color.Transparent, RoundedCornerShape(12.dp)),
        horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (selected) Checkbox(checked = true, onCheckedChange = { onTap() })
        Column(
            Modifier.widthIn(max = 300.dp)
                .clip(shape)
                .background(bg).ornament(art, fg)
                .combinedClickable(onClick = {
                    when {
                        selected -> onTap()
                        m.deleted -> Unit
                        m.url.isNotBlank() -> vm.openWeb(m.url)
                        m.parts > 0 && m.kind != "voice" -> openAttachment()
                        m.kind == "text" -> {
                            val url = Regex("https?://\\S+").find(m.text)?.value
                            if (url != null) vm.openWeb(url)
                        }
                    }
                }, onLongClick = onLong)
                .padding(horizontal = if (art == null) 12.dp else 18.dp, vertical = 8.dp)
        ) {
            if ((chat?.group == true || chat?.channel == true) && !mine) Text(m.fromName, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = fg.copy(alpha = 0.75f))
            if (m.forwarded && !m.deleted) Text("Forwarded", fontSize = 10.sp, fontStyle = FontStyle.Italic, color = fg.copy(alpha = 0.65f))
            if (m.replyToId.isNotBlank() && !m.deleted) {
                Surface(shape = RoundedCornerShape(8.dp), color = fg.copy(alpha = 0.10f), modifier = Modifier.padding(vertical = 3.dp)) {
                    Column(Modifier.padding(horizontal = 8.dp, vertical = 5.dp)) {
                        Text(m.replyFrom, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = fg.copy(alpha = 0.8f))
                        Text(m.replyText, fontSize = 12.sp, color = fg.copy(alpha = 0.85f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            when {
                m.deleted -> Text("🚫 This message was deleted", color = fg.copy(alpha = 0.6f), fontSize = 13.sp, fontStyle = FontStyle.Italic)
                m.kind == "sticker" -> Text(m.text, fontSize = 64.sp)
                m.kind == "voice" -> VoiceBubble(vm, chatId, m, fg)
                m.kind == "image" || m.kind == "video" -> {
                    val auto = remember(m.id) { canAutoDownload(ctx, vm) }
                    var file by remember(m.id) { mutableStateOf(ChatRepo.cachedFile(ctx, m)) }
                    var attempt by remember(m.id) { mutableIntStateOf(0) }
                    LaunchedEffect(m.id, m.uploading, attempt) {
                        if (!m.uploading && file == null && (auto || attempt > 0)) {
                            downloadProgress = 0f
                            file = ChatRepo.download(ctx, chatId, m) { downloadProgress = it }
                            downloadProgress = null
                            if (file == null) downloadFailed = true
                        }
                    }
                    Box(Modifier.size(220.dp).clip(RoundedCornerShape(12.dp)).background(Color.Black.copy(alpha = 0.08f)), contentAlignment = Alignment.Center) {
                        val f = file
                        when {
                            f != null && m.kind == "image" -> AsyncImage(f, m.fileName, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                            f != null -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Rounded.PlayArrow, "Play video", Modifier.size(44.dp), tint = fg)
                                Text(m.fileName, color = fg, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(sizeText(m.fileSize), color = fg.copy(alpha = 0.7f), fontSize = 11.sp)
                            }
                            downloadProgress != null -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(progress = { downloadProgress ?: 0f }, modifier = Modifier.size(34.dp))
                                Text("${((downloadProgress ?: 0f) * 100).toInt()}%", color = fg, fontSize = 11.sp)
                            }
                            downloadFailed -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Rounded.Refresh, "Retry", Modifier.size(30.dp), tint = fg)
                                Text("Tap to retry", color = fg, fontSize = 12.sp)
                                Box(Modifier.fillMaxSize().clickable { downloadFailed = false; attempt++ })
                            }
                            m.uploading -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(Modifier.size(28.dp))
                                Text("Sending…", color = fg, fontSize = 12.sp)
                            }
                            else -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Rounded.Download, "Download", Modifier.size(30.dp), tint = fg)
                                Text("Tap to download · ${sizeText(m.fileSize)}", color = fg, fontSize = 12.sp)
                                Box(Modifier.fillMaxSize().clickable { attempt++ })
                            }
                        }
                    }
                    if (m.text.isNotBlank()) Text(m.text, color = fg, fontSize = size, modifier = Modifier.padding(top = 4.dp))
                }
                m.kind == "file" -> Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Description, null, tint = fg)
                    Column(Modifier.padding(start = 8.dp)) {
                        Text(m.fileName, color = fg, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(
                            when {
                                m.uploading -> "Sending…"
                                downloadProgress != null -> "Downloading ${((downloadProgress ?: 0f) * 100).toInt()}%"
                                downloadFailed -> "Download failed · tap to retry"
                                else -> sizeText(m.fileSize) + " · tap to open"
                            },
                            color = fg.copy(alpha = 0.7f), fontSize = 11.sp
                        )
                        downloadProgress?.let { LinearProgressIndicator(progress = { it }, modifier = Modifier.width(160.dp).padding(top = 3.dp)) }
                    }
                }
                m.kind == "folder" -> {
                    val lines = m.text.lines()
                    Text("📁 " + (lines.firstOrNull() ?: "Folder"), color = fg, fontWeight = FontWeight.Bold)
                    lines.drop(1).take(8).forEach { l -> Text("• " + l.substringBefore(" | "), color = fg, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    if (lines.size > 9) Text("+${lines.size - 9} more · hold to save all", color = fg.copy(alpha = 0.7f), fontSize = 11.sp)
                }
                m.kind == "link" -> {
                    LinkPreview(vm, m.url.ifBlank { m.text }, fg)
                    Text(m.text.ifBlank { m.url }, color = fg, fontWeight = FontWeight.Medium)
                    if (m.url != m.text) Text(m.url, color = fg.copy(alpha = 0.75f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                else -> {
                    MentionText(m.text, chat, fg, size)
                    Regex("https?://\\S+").find(m.text)?.value?.let { LinkPreview(vm, it, fg) }
                }
            }
            if (m.reactions.isNotEmpty() && !m.deleted) {
                val grouped = m.reactions.values.groupingBy { it }.eachCount()
                Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    grouped.forEach { (emoji, count) ->
                        Surface(shape = RoundedCornerShape(50), color = fg.copy(alpha = 0.12f)) {
                            Text(if (count > 1) "$emoji $count" else emoji, fontSize = 12.sp,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp))
                        }
                    }
                }
            }
            Row(Modifier.align(Alignment.End).padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                if (starred) Icon(Icons.Rounded.Star, "Starred", Modifier.size(12.dp), tint = fg.copy(alpha = 0.7f))
                if (chat?.channel == true && m.views > 0) {
                    Icon(Icons.Rounded.Visibility, "Views", Modifier.padding(start = 4.dp).size(13.dp), tint = fg.copy(alpha = 0.6f))
                    Text(" ${m.views}", color = fg.copy(alpha = 0.6f), fontSize = 10.sp)
                }
                if (m.editedAt > 0 && !m.deleted) Text(" edited", color = fg.copy(alpha = 0.6f), fontSize = 10.sp, fontStyle = FontStyle.Italic)
                Text(" " + clockTime(m.at), color = fg.copy(alpha = 0.6f), fontSize = 10.sp)
                if (mine && ticksOn) Ticks(chat, me.uid, m.at, m.uploading, fg.copy(alpha = 0.6f))
            }
        }
    }
}

@Composable
private fun MentionText(text: String, chat: Chat?, fg: Color, size: androidx.compose.ui.unit.TextUnit) {
    val names = chat?.names?.values?.filter { it.isNotBlank() }.orEmpty()
    val annotated = remember(text, names) {
        buildAnnotatedString {
            var i = 0
            while (i < text.length) {
                val hit = names.firstOrNull { n -> text.startsWith("@$n", i) }
                if (hit != null) {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = fg)) { append("@$hit") }
                    i += hit.length + 1
                } else { append(text[i]); i++ }
            }
        }
    }
    Text(annotated, color = fg, fontSize = size)
}

private val previewCache = mutableMapOf<String, PageMeta?>()

@Composable
private fun LinkPreview(vm: VaultViewModel, url: String, fg: Color) {
    if (!url.startsWith("http")) return
    val meta by produceState<PageMeta?>(previewCache[url], url) {
        if (url !in previewCache) {
            val fetched = try { MetadataFetcher.fetch(url, false) } catch (_: Exception) { null }
            previewCache[url] = fetched
            value = fetched
        }
    }
    val m = meta ?: return
    if (m.title.isNullOrBlank() && m.description.isNullOrBlank() && m.image.isNullOrBlank()) return
    Surface(shape = RoundedCornerShape(10.dp), color = fg.copy(alpha = 0.08f), modifier = Modifier.padding(bottom = 5.dp)) {
        Row(Modifier.clickable { vm.openWeb(url) }.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (!m.image.isNullOrBlank()) AsyncImage(m.image, null, Modifier.size(52.dp).clip(RoundedCornerShape(8.dp)), contentScale = ContentScale.Crop)
            Column(Modifier.padding(start = if (m.image.isNullOrBlank()) 0.dp else 8.dp).widthIn(max = 210.dp)) {
                if (!m.title.isNullOrBlank()) Text(m.title, color = fg, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (!m.description.isNullOrBlank()) Text(m.description, color = fg.copy(alpha = 0.75f), fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun VoiceBubble(vm: VaultViewModel, chatId: String, m: Message, fg: Color) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var player by remember(m.id) { mutableStateOf<MediaPlayer?>(null) }
    var playing by remember(m.id) { mutableStateOf(false) }
    var progress by remember(m.id) { mutableFloatStateOf(0f) }
    var speed by remember(m.id) { mutableFloatStateOf(1f) }
    var loading by remember(m.id) { mutableStateOf(false) }
    DisposableEffect(m.id) { onDispose { try { player?.release() } catch (_: Exception) { } } }
    LaunchedEffect(playing) {
        while (playing) {
            delay(150)
            val p = player ?: break
            try {
                if (p.duration > 0) progress = p.currentPosition.toFloat() / p.duration
                if (!p.isPlaying) { playing = false; progress = 0f }
            } catch (_: Exception) { playing = false }
        }
    }
    val bars = remember(m.id, m.waveform) {
        val parsed = m.waveform.split(',').mapNotNull { it.trim().toIntOrNull() }
        if (parsed.size >= 8) parsed else (0 until 28).map { 18 + ((m.id.hashCode() shr (it % 16)) and 31) * 2 }
    }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.widthIn(min = 210.dp)) {
        Box(
            Modifier.size(42.dp).clip(CircleShape).background(fg.copy(alpha = 0.16f)).clickable {
                val p = player
                if (p != null) {
                    try {
                        if (playing) { p.pause(); playing = false } else { p.start(); playing = true }
                    } catch (_: Exception) { }
                } else if (!loading) {
                    loading = true
                    scope.launch {
                        val f = ChatRepo.download(ctx, chatId, m)
                        loading = false
                        if (f == null) { vm.say("Voice message download failed — tap to retry"); return@launch }
                        try {
                            val mp = MediaPlayer().apply {
                                setDataSource(f.path)
                                if (Build.VERSION.SDK_INT >= 23) playbackParams = playbackParams.setSpeed(speed)
                                setOnCompletionListener { playing = false; progress = 0f }
                                prepare(); start()
                            }
                            player = mp; playing = true
                        } catch (_: Exception) { vm.say("Could not play voice message") }
                    }
                }
            },
            contentAlignment = Alignment.Center
        ) {
            if (loading) CircularProgressIndicator(Modifier.size(20.dp), color = fg)
            else Icon(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (playing) "Pause" else "Play", tint = fg)
        }
        Column(Modifier.padding(start = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                bars.take(28).forEachIndexed { i, amp ->
                    val done = progress > 0f && i.toFloat() / bars.size <= progress
                    Box(
                        Modifier.width(3.dp).height((5 + amp.coerceIn(2, 100) * 22 / 100).dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(if (done) fg else fg.copy(alpha = 0.35f))
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                val secs = (m.durationMs / 1000).toInt()
                Text("${secs / 60}:${String.format("%02d", secs % 60)}", color = fg.copy(alpha = 0.75f), fontSize = 11.sp)
                TextButton(onClick = {
                    speed = when (speed) { 1f -> 1.5f; 1.5f -> 2f; else -> 1f }
                    if (Build.VERSION.SDK_INT >= 23) try { player?.playbackParams = player!!.playbackParams.setSpeed(speed) } catch (_: Exception) { }
                }, contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)) {
                    Text("${speed}×", color = fg, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun RoomInfoDialog(
    vm: VaultViewModel, chat: Chat, me: ChatUser, otherUser: ChatUser?, messages: List<Message>,
    allChats: List<Chat>, onClose: () -> Unit, onSearch: () -> Unit, onClear: () -> Unit, onLeft: () -> Unit
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = vm.prefs
    val isAdmin = chat.isAdmin(me.uid)
    val canEditInfo = if (chat.group || chat.channel) (chat.editInfoPolicy == "all" || isAdmin) else false
    var title by remember(chat.id) { mutableStateOf(chat.title) }
    var desc by remember(chat.id) { mutableStateOf(chat.description) }
    var invite by remember(chat.id) { mutableStateOf(chat.inviteCode) }
    var addCode by remember { mutableStateOf("") }
    var addNote by remember { mutableStateOf("") }
    var reportAsk by remember { mutableStateOf(false) }
    var tab by remember { mutableStateOf("Media") }
    var muted by remember { mutableStateOf(SoulLocal.contains(prefs, SoulLocal.MUTED, chat.id)) }
    val photoPick = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch {
            val b64 = withContext(Dispatchers.IO) { copyIn(ctx, uri)?.let { (f, _, _) -> ChatRepo.photoB64(f).also { f.delete() } } }
            if (b64 != null) { ChatRepo.updateRoomInfo(chat.id, null, null, b64); vm.say("Photo updated") }
            else vm.say("Could not use that photo")
        }
    }
    val heading = when { chat.channel -> "Channel info"; chat.group -> "Group info"; else -> "Profile" }
    val displayName = chat.titleFor(me.uid)
    val storage = messages.sumOf { it.fileSize }

    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(heading) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Avatar(displayName, chat.photoFor(me.uid), 84)
                    Text(displayName, fontWeight = FontWeight.Bold, fontSize = 19.sp, modifier = Modifier.padding(top = 8.dp))
                    when {
                        chat.channel -> Text("${chat.members.size} subscribers", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        chat.group -> Text("${chat.members.size} members", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        otherUser != null -> {
                            if (otherUser.username.isNotBlank()) Text("@${otherUser.username}", fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
                            Text("Soul ID ${otherUser.code}", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (otherUser.about.isNotBlank() && !otherUser.hideAbout)
                                Text(otherUser.about, fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp))
                            if (otherUser.statusEmoji.isNotBlank()) Text(otherUser.statusEmoji, fontSize = 18.sp)
                        }
                    }
                    if ((chat.group || chat.channel) && chat.description.isNotBlank())
                        Text(chat.description, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ToolPill(selected = muted, onClick = {
                        muted = SoulLocal.toggle(prefs, SoulLocal.MUTED, chat.id)
                        vm.say(if (muted) "Muted" else "Unmuted")
                    }, label = { Text(if (muted) "Muted" else "Mute") })
                    ToolPill(selected = false, onClick = onSearch, label = { Text("Search") })
                    ToolPill(selected = false, onClick = { onClear(); vm.say("Chat cleared on this phone") }, label = { Text("Clear chat") })
                }
                Text("Storage in this chat: about ${sizeText(storage)} of attachments", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)

                if (!chat.group && !chat.channel) {
                    val shared = allChats.filter { (it.group || it.channel) && chat.otherUid(me.uid) in it.members }
                    if (shared.isNotEmpty()) {
                        Text("Groups & channels in common", fontWeight = FontWeight.SemiBold)
                        shared.forEach { c -> Text("• ${c.titleFor(me.uid)}", fontSize = 13.sp) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Media", "Links", "Docs").forEach { t ->
                            ToolPill(selected = tab == t, onClick = { tab = t }, label = { Text(t) })
                        }
                    }
                    val items = when (tab) {
                        "Media" -> messages.filter { it.kind == "image" || it.kind == "video" || it.kind == "voice" }
                        "Links" -> messages.filter { it.kind == "link" || it.url.isNotBlank() }
                        else -> messages.filter { it.kind == "file" || it.kind == "folder" }
                    }.takeLast(30).reversed()
                    if (items.isEmpty()) Text("Nothing here yet", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    items.forEach { m ->
                        Text(
                            when (tab) {
                                "Links" -> "🔗 " + m.text.ifBlank { m.url }
                                "Media" -> (if (m.kind == "voice") "🎤 Voice message" else "📷 " + m.fileName) + " · ${sizeText(m.fileSize)}"
                                else -> "📎 " + m.fileName.ifBlank { m.text.lineSequence().firstOrNull().orEmpty() }
                            },
                            fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.clickable { if (m.url.isNotBlank()) vm.openWeb(m.url) }.padding(vertical = 3.dp)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { reportAsk = true }) { Text("Report") }
                        TextButton(onClick = {
                            val other = chat.otherUid(me.uid)
                            SoulLocal.add(prefs, SoulLocal.BLOCKED, other)
                            SoulLocal.setBlockedName(prefs, other, displayName)
                            vm.say("Blocked"); onLeft()
                        }) { Text("Block", color = MaterialTheme.colorScheme.error) }
                    }
                }

                if (chat.group || chat.channel) {
                    if (canEditInfo) {
                        OutlinedTextField(title, { title = it }, singleLine = true, label = { Text(if (chat.channel) "Channel name" else "Group name") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(desc, { desc = it }, label = { Text("Description") }, modifier = Modifier.fillMaxWidth())
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = { photoPick.launch("image/*") }) { Text("Change photo") }
                            if (chat.photo.isNotBlank()) TextButton(onClick = {
                                scope.launch { ChatRepo.updateRoomInfo(chat.id, null, null, ""); vm.say("Photo removed") }
                            }) { Text("Remove photo") }
                            Button(onClick = {
                                scope.launch { ChatRepo.updateRoomInfo(chat.id, title.trim(), desc.trim(), null); vm.say("Saved") }
                            }) { Text("Save") }
                        }
                    }
                    Text(if (chat.channel) "Subscribers" else "Members", fontWeight = FontWeight.SemiBold)
                    chat.members.forEach { uid ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Avatar(chat.names[uid] ?: "?", chat.photos[uid] ?: "", 34)
                            Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                                Text((chat.names[uid] ?: "LinkBin user") + if (uid == me.uid) " (you)" else "", fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (uid in chat.admins || uid == chat.createdBy)
                                    Text("admin", fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
                            }
                            if (isAdmin && uid != me.uid) {
                                TextButton(onClick = { scope.launch { ChatRepo.setAdmin(chat.id, uid, uid !in chat.admins) } }) {
                                    Text(if (uid in chat.admins) "Remove admin" else "Make admin", fontSize = 12.sp)
                                }
                                TextButton(onClick = { scope.launch { ChatRepo.removeMember(chat.id, uid) } }) {
                                    Text("Remove", fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                    if (!chat.channel && (isAdmin || chat.editInfoPolicy == "all")) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(addCode, { addCode = it }, singleLine = true, label = { Text("Add by Soul ID or @username") }, modifier = Modifier.weight(1f))
                            TextButton(onClick = {
                                scope.launch {
                                    val u = try { ChatRepo.find(addCode) } catch (_: Exception) { null }
                                    when {
                                        u == null -> addNote = "Nobody found with that Soul ID"
                                        u.uid in chat.members -> addNote = "Already in this group"
                                        u.groupAdd == "nobody" -> addNote = "${u.name} doesn't allow being added to groups"
                                        else -> { ChatRepo.addMembers(chat.id, listOf(u)); addCode = ""; addNote = "Added ${u.name}" }
                                    }
                                }
                            }, enabled = addCode.isNotBlank()) { Text("Add") }
                        }
                        if (addNote.isNotBlank()) Text(addNote, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text("Invite link code", fontWeight = FontWeight.SemiBold)
                    if (invite.isBlank()) {
                        TextButton(onClick = {
                            scope.launch {
                                val code = ChatRepo.makeInvite(chat)
                                if (code != null) invite = code else vm.say("Could not make an invite code — publish the latest Firestore rules")
                            }
                        }) { Icon(Icons.Rounded.GroupAdd, null); Text("  Create invite code") }
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(invite, fontWeight = FontWeight.Bold, letterSpacing = 2.sp, modifier = Modifier.weight(1f))
                            TextButton(onClick = { copyText(ctx, "invite", invite); vm.say("Invite code copied") }) { Text("Copy") }
                            TextButton(onClick = {
                                shareText(ctx, "Join \"${chat.title}\" on LinkSouls! Open LinkBin → LinkSouls → Join with code, and enter $invite")
                            }) { Icon(Icons.Rounded.Share, null); Text(" Share") }
                        }
                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { QrImage("linksouls:join:$invite", 170) }
                    }
                    if (isAdmin) {
                        Text("Who can send messages", fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            ToolPill(selected = chat.sendPolicy == "all", enabled = !chat.channel,
                                onClick = { scope.launch { ChatRepo.updateRoomSettings(chat.id, "all", null, null) } }, label = { Text("Everyone") })
                            ToolPill(selected = chat.sendPolicy == "admins",
                                onClick = { scope.launch { ChatRepo.updateRoomSettings(chat.id, "admins", null, null) } }, label = { Text("Admins only") })
                        }
                        if (chat.channel) Text("Channels are always admins-only for posting.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("Who can edit group info", fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            ToolPill(selected = chat.editInfoPolicy == "all",
                                onClick = { scope.launch { ChatRepo.updateRoomSettings(chat.id, null, "all", null) } }, label = { Text("Everyone") })
                            ToolPill(selected = chat.editInfoPolicy == "admins",
                                onClick = { scope.launch { ChatRepo.updateRoomSettings(chat.id, null, "admins", null) } }, label = { Text("Admins only") })
                        }
                    }
                }

                Text("Disappearing messages", fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0L to "Off", 3600L to "1 hour", 24 * 3600L to "24 hours", 7 * 24 * 3600L to "7 days").forEach { (secs, label) ->
                        ToolPill(selected = chat.disappearSecs == secs, onClick = {
                            scope.launch { ChatRepo.updateRoomSettings(chat.id, null, null, secs); vm.say("Disappearing: $label") }
                        }, label = { Text(label) })
                    }
                }
                Text("New messages vanish after the timer. Enforced by LinkSouls on each phone.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)

                if (chat.group) TextButton(onClick = { scope.launch { ChatRepo.leave(chat.id); onLeft() } }) {
                    Text("Leave group", color = MaterialTheme.colorScheme.error)
                }
                if (chat.channel && chat.createdBy != me.uid) TextButton(onClick = { scope.launch { ChatRepo.leave(chat.id); onLeft() } }) {
                    Text("Unfollow channel", color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Done") } }
    )
    if (reportAsk) {
        var reason by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { reportAsk = false },
            title = { Text("Report $displayName") },
            text = {
                Column {
                    Text("Reports go to the LinkBin project owner with this chat's id. The person is not told.", fontSize = 13.sp)
                    OutlinedTextField(reason, { reason = it }, label = { Text("What happened?") }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    reportAsk = false
                    scope.launch {
                        val ok = ChatRepo.report(chat.otherUid(me.uid), chat.id, reason)
                        vm.say(if (ok) "Report sent" else "Report could not be sent — publish the latest Firestore rules")
                    }
                }) { Text("Send report") }
            },
            dismissButton = { TextButton(onClick = { reportAsk = false }) { Text("Cancel") } }
        )
    }
}

/** Pick links from LinkBin to send (one by one, or together as a folder). */
@Composable
fun LinkPicker(vm: VaultViewModel, onClose: () -> Unit, onSend: (List<Pair<String, String>>, String?) -> Unit) {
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
                    item { ToolPill(selected = folder == null, onClick = { folder = null }, label = { Text("All") }) }
                    items(folders.size) { i ->
                        val f = folders[i]
                        ToolPill(selected = folder == f.id, onClick = {
                            folder = f.id; picked = links.filter { it.folderId == f.id }.map { it.id }.toSet()
                        }, label = { Text(f.name) })
                    }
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
