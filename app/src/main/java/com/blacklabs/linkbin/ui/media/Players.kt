package com.blacklabs.linkbin.ui.media

import androidx.compose.material.icons.rounded.NotificationsActive
import kotlinx.coroutines.launch
import androidx.compose.material3.TextButton
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import com.blacklabs.linkbin.ui.common.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.blacklabs.linkbin.VaultViewModel
import com.blacklabs.linkbin.data.FileEntity
import com.blacklabs.linkbin.ui.theme.LocalLook
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File

fun timeText(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    return if (s >= 3600) String.format(java.util.Locale.US, "%d:%02d:%02d", s / 3600, (s / 60) % 60, s % 60) else String.format(java.util.Locale.US, "%d:%02d", s / 60, s % 60)
}

/** Video player (ExoPlayer) with speed control, plus a button into the video editor. */
@OptIn(UnstableApi::class)
@Composable
fun VideoPlayerScreen(vm: VaultViewModel, file: FileEntity, playlist: List<FileEntity>, onEdit: () -> Unit, onClose: () -> Unit) {
    val ctx = LocalContext.current
    var menu by remember { mutableStateOf(false) }
    var speed by remember { mutableFloatStateOf(1f) }
    var index by remember { mutableIntStateOf(playlist.indexOfFirst { it.id == file.id }.coerceAtLeast(0)) }
    val list = if (playlist.isEmpty()) listOf(file) else playlist
    val player = remember {
        ExoPlayer.Builder(ctx).build().apply {
            setMediaItems(list.map { MediaItem.fromUri(Uri.fromFile(File(it.path))) }, index, 0L)
            prepare(); playWhenReady = true
        }
    }
    DisposableEffect(Unit) {
        val l = object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) { index = player.currentMediaItemIndex }
        }
        player.addListener(l)
        onDispose { player.removeListener(l); player.release() }
    }
    com.blacklabs.linkbin.InnerBackHandler { onClose() }
    val current = list.getOrNull(index) ?: file
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            factory = { c -> PlayerView(c).apply { this.player = player; layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT); setShowNextButton(list.size > 1); setShowPreviousButton(list.size > 1) } },
            modifier = Modifier.fillMaxSize()
        )
        Row(
            Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Color(0xAA000000), Color.Transparent))).statusBarsPadding().padding(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = Color.White) }
            Text("${index + 1}/${list.size}  ·  ${current.name}", Modifier.weight(1f), color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
            IconButton(onClick = { player.pause(); onEdit() }) { Icon(Icons.Rounded.Edit, "Edit video", tint = Color.White) }
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, "More", tint = Color.White) }
                DropdownMenu(menu, { menu = false }) {
                    listOf(0.25f, 0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f, 3f).forEach { s ->
                        DropdownMenuItem(text = { Text((if (speed == s) "✓ " else "   ") + "Speed ${s}x") }, onClick = { speed = s; player.setPlaybackSpeed(s); menu = false })
                    }
                    DropdownMenuItem(text = { Text("Replay last 10 seconds") }, onClick = { menu = false; player.seekTo((player.currentPosition - 10000).coerceAtLeast(0)) })
                    DropdownMenuItem(text = { Text("Share") }, onClick = { menu = false; vm.shareFile(ctx, current) })
                    DropdownMenuItem(text = { Text("Open in another app") }, onClick = { menu = false; vm.openExternally(ctx, current) })
                }
            }
        }
        if (speed != 1f) Row(Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(top = 56.dp, end = 12.dp).clip(RoundedCornerShape(10.dp)).background(Color(0x88000000)).padding(horizontal = 8.dp, vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Speed, null, tint = Color.White, modifier = Modifier.size(14.dp)); Text(" ${speed}x", color = Color.White, fontSize = 12.sp)
        }
    }
}

/** Music player for audio files in LinkBin, with a queue of the other tracks. */
@Composable
fun AudioPlayerScreen(vm: VaultViewModel, file: FileEntity, playlist: List<FileEntity>, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val look = LocalLook.current
    val cs = MaterialTheme.colorScheme
    val list = if (playlist.isEmpty()) listOf(file) else playlist
    var index by remember { mutableIntStateOf(list.indexOfFirst { it.id == file.id }.coerceAtLeast(0)) }
    var playing by remember { mutableStateOf(true) }
    var pos by remember { mutableLongStateOf(0L) }
    var dur by remember { mutableLongStateOf(0L) }
    var repeat by remember { mutableIntStateOf(Player.REPEAT_MODE_OFF) }
    var seeking by remember { mutableStateOf<Float?>(null) }
    val player = remember {
        ExoPlayer.Builder(ctx).build().apply {
            setMediaItems(list.map { MediaItem.fromUri(Uri.fromFile(File(it.path))) }, index, 0L)
            prepare(); playWhenReady = true
        }
    }
    DisposableEffect(Unit) {
        val l = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) { playing = isPlaying }
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) { index = player.currentMediaItemIndex }
        }
        player.addListener(l)
        onDispose { player.removeListener(l); player.release() }
    }
    LaunchedEffect(Unit) {
        while (true) { pos = player.currentPosition; dur = player.duration.coerceAtLeast(0L); delay(300) }
    }
    com.blacklabs.linkbin.InnerBackHandler { onClose() }
    val current = list.getOrNull(index) ?: file
    var toneAsk by remember { mutableStateOf(false) }
    if (toneAsk) RingtoneDialog(vm, current) { toneAsk = false }
    val art by produceState<ImageBitmap?>(null, current.path) {
        value = withContext(Dispatchers.IO) {
            try {
                val r = MediaMetadataRetriever(); r.setDataSource(current.path)
                val bytes = r.embeddedPicture; r.release()
                bytes?.let { android.graphics.BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap() }
            } catch (e: Exception) { null }
        }
    }
    val meta by produceState(current.name to "", current.path) {
        value = withContext(Dispatchers.IO) {
            try {
                val r = MediaMetadataRetriever(); r.setDataSource(current.path)
                val t = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE); val a = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                r.release(); (t ?: current.name.substringBeforeLast('.')) to (a ?: "")
            } catch (e: Exception) { current.name to "" }
        }
    }
    Column(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(look.accent.copy(alpha = 0.55f), cs.background))).statusBarsPadding().navigationBarsPadding().padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
            Text("Now playing", Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
            Text("${index + 1} / ${list.size}", fontSize = 12.sp)
            IconButton(onClick = { toneAsk = true }) { Icon(Icons.Rounded.NotificationsActive, "Set as ringtone") }
        }
        Spacer(Modifier.height(24.dp))
        Box(Modifier.fillMaxWidth(0.82f).aspectRatio(1f).clip(RoundedCornerShape(28.dp)).background(Brush.linearGradient(listOf(look.accent, look.accent2))), contentAlignment = Alignment.Center) {
            val a = art
            if (a != null) Image(a, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            else Icon(Icons.Rounded.MusicNote, null, tint = Color.White, modifier = Modifier.size(120.dp))
        }
        Spacer(Modifier.height(24.dp))
        var rate by remember { mutableStateOf("1×") }
        com.blacklabs.linkbin.ui.common.ToolControls("Playback", listOf("0.75×", "1×", "1.25×", "1.5×", "2×"), rate) {
            rate = it; player.setPlaybackSpeed(it.dropLast(1).toFloat())
        }
        Text(meta.first, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (meta.second.isNotEmpty()) Text(meta.second, color = cs.onSurfaceVariant)
        Spacer(Modifier.height(18.dp))
        Slider(
            value = seeking ?: (if (dur > 0) pos.toFloat() / dur else 0f),
            onValueChange = { seeking = it },
            onValueChangeFinished = { seeking?.let { player.seekTo((it * dur).toLong()) }; seeking = null },
            modifier = Modifier.fillMaxWidth()
        )
        Row(Modifier.fillMaxWidth()) {
            Text(timeText(pos), fontSize = 12.sp); Spacer(Modifier.weight(1f)); Text(timeText(dur), fontSize = 12.sp)
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = {
                repeat = when (repeat) { Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL; Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE; else -> Player.REPEAT_MODE_OFF }
                player.repeatMode = repeat
            }) { Icon(if (repeat == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat, "Repeat", tint = if (repeat == Player.REPEAT_MODE_OFF) cs.onSurfaceVariant else cs.primary) }
            IconButton(onClick = { player.seekToPreviousMediaItem() }) { Icon(Icons.Rounded.SkipPrevious, "Previous", Modifier.size(36.dp)) }
            Box(
                Modifier.size(72.dp).clip(CircleShape).background(cs.primary).clickable { if (player.isPlaying) player.pause() else player.play() },
                contentAlignment = Alignment.Center
            ) { Icon(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Play / pause", tint = cs.onPrimary, modifier = Modifier.size(40.dp)) }
            IconButton(onClick = { player.seekToNextMediaItem() }) { Icon(Icons.Rounded.SkipNext, "Next", Modifier.size(36.dp)) }
            IconButton(onClick = { vm.shareFile(ctx, current) }) { Text("⤴", fontSize = 20.sp) }
        }
    }
}


/** "Set as…": ringtone, notification or alarm for the phone, or a sound for WhatsApp and other apps. */
@Composable
private fun RingtoneDialog(vm: VaultViewModel, file: FileEntity, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val storage = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> if (!ok) vm.say("LinkBin needs storage permission to save sounds on this Android version") }
    val installed = remember { com.blacklabs.linkbin.media.Ringtones.apps.filter { com.blacklabs.linkbin.services.ServiceOpener.installed(ctx, it.first) } }
    fun run(kind: com.blacklabs.linkbin.media.Ringtones.Kind, makeDefault: Boolean, app: String? = null) {
        val T = com.blacklabs.linkbin.media.Ringtones
        if (T.needsStoragePermission() && androidx.core.content.ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.WRITE_EXTERNAL_STORAGE) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            storage.launch(android.Manifest.permission.WRITE_EXTERNAL_STORAGE); return
        }
        if (makeDefault && !T.canSetDefault(ctx)) { vm.say("Allow \"Modify system settings\" for LinkBin, then tap again"); T.askSettingsPermission(ctx); return }
        scope.launch {
            val uri = withContext(Dispatchers.IO) { T.publish(ctx, File(file.path), file.name.substringBeforeLast('.'), kind) }
            when {
                uri == null -> vm.say("Could not save this sound")
                makeDefault -> vm.say(if (T.setDefault(ctx, uri, kind)) "${kind.label} changed" else "This phone did not allow the change")
                app != null -> { vm.say("Saved. Pick \"${file.name.substringBeforeLast('.')}\" in the app's sound list"); T.openAppSoundSettings(ctx, app) }
                else -> vm.say("Saved to the phone's ${kind.label.lowercase()} list")
            }
            onClose()
        }
    }
    com.blacklabs.linkbin.ui.common.AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Set as…") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                TextButton(onClick = { run(com.blacklabs.linkbin.media.Ringtones.Kind.RINGTONE, true) }) { Text("Phone ringtone") }
                TextButton(onClick = { run(com.blacklabs.linkbin.media.Ringtones.Kind.NOTIFICATION, true) }) { Text("Phone notification sound") }
                TextButton(onClick = { run(com.blacklabs.linkbin.media.Ringtones.Kind.ALARM, true) }) { Text("Alarm sound") }
                TextButton(onClick = { run(com.blacklabs.linkbin.media.Ringtones.Kind.NOTIFICATION, false) }) { Text("Only add to the sound lists") }
                if (installed.isNotEmpty()) {
                    Text("Sound for one app", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp, start = 12.dp))
                    installed.forEach { (pkg, label) ->
                        TextButton(onClick = { run(com.blacklabs.linkbin.media.Ringtones.Kind.NOTIFICATION, false, pkg) }) { Text(label) }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Close") } }
    )
}
