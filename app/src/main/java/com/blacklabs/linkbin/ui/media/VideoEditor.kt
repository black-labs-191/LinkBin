package com.blacklabs.linkbin.ui.media

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.media.MediaRecorder
import android.net.Uri
import android.view.ViewGroup
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Presentation
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.blacklabs.linkbin.VaultViewModel
import com.blacklabs.linkbin.data.FileEntity
import com.blacklabs.linkbin.data.IconCatalog
import com.blacklabs.linkbin.media.FontChoices
import com.blacklabs.linkbin.media.VAudio
import com.blacklabs.linkbin.media.VClip
import com.blacklabs.linkbin.media.VKeyframe
import com.blacklabs.linkbin.media.VOverlay
import com.blacklabs.linkbin.media.VideoFilterNames
import com.blacklabs.linkbin.media.VideoFx
import com.blacklabs.linkbin.ui.common.AlertDialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToInt

private val OverlayColors = listOf(
    0xFFFFFFFF.toInt(), 0xFF000000.toInt(), 0xFFFFD600.toInt(), 0xFFE5484D.toInt(), 0xFF2E9E5B.toInt(),
    0xFF1E6BD6.toInt(), 0xFFF76B15.toInt(), 0xFF8259DC.toInt(), 0xFFD6336C.toInt(), 0xFF67F7DF.toInt()
)

/** Deep copy of the whole project, for undo/redo. */
private class VideoSnapshot(
    val clips: List<VClip>, val overlays: List<VOverlay>, val audios: List<VAudio>,
    val aspect: String, val fitMode: String, val bgColor: Int, val sel: Int, val selOverlay: Int
)

private fun fontFamilyFor(key: String): FontFamily = when (key) {
    "serif", "serif-bold" -> FontFamily.Serif
    "mono" -> FontFamily.Monospace
    "cursive" -> FontFamily.Cursive
    else -> FontFamily.SansSerif
}

/**
 * Timeline video editor: multi-clip trim/split/reorder, speed, filters and adjustments,
 * timed text and sticker overlays with keyframes, music and voiceover tracks, canvas shapes,
 * drafts, and export with resolution / frame-rate / quality choices.
 */
@OptIn(UnstableApi::class)
@Composable
fun VideoEditor(vm: VaultViewModel, files: List<FileEntity>, onClose: () -> Unit) {
    // The editor always opens light, whatever theme the rest of LinkBin wears.
    EditorLightTheme { VideoEditorContent(vm, files, onClose) }
}

@OptIn(UnstableApi::class)
@Composable
private fun VideoEditorContent(vm: VaultViewModel, files: List<FileEntity>, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val co = rememberCoroutineScope()
    val clips = remember { mutableStateListOf<VClip>() }
    val overlays = remember { mutableStateListOf<VOverlay>() }
    val audios = remember { mutableStateListOf<VAudio>() }
    var sel by remember { mutableIntStateOf(0) }
    var selOverlay by remember { mutableIntStateOf(-1) }
    var tab by remember { mutableStateOf("") }   // "" = tool root, else the open panel
    var aspect by remember { mutableStateOf("original") }
    var fitMode by remember { mutableStateOf("crop") }        // crop = fill frame, fit = letterbox
    var bgColor by remember { mutableIntStateOf(0xFF000000.toInt()) }
    var playing by remember { mutableStateOf(true) }
    var playAll by remember { mutableStateOf(true) }
    var playheadMs by remember { mutableLongStateOf(0L) }
    var zoom by remember { mutableFloatStateOf(42f) }         // dp per second on the timeline
    var exporting by remember { mutableStateOf(false) }
    var exportResult by remember { mutableStateOf<String?>(null) }
    var exportFailed by remember { mutableStateOf(false) }
    var exportCancelled by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var exportDialog by remember { mutableStateOf(false) }
    var draftsDialog by remember { mutableStateOf(false) }
    var confirmExit by remember { mutableStateOf(false) }
    var textDialogFor by remember { mutableIntStateOf(-2) }   // -2 closed, -1 new, else overlay index
    var iconQuery by remember { mutableStateOf("") }
    var resShort by remember { mutableIntStateOf(1080) }
    var fps by remember { mutableIntStateOf(0) }              // 0 = original
    var quality by remember { mutableStateOf("high") }
    var toGallery by remember { mutableStateOf(true) }
    var shareAfter by remember { mutableStateOf(false) }
    var recording by remember { mutableStateOf(false) }
    var recorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var recordFile by remember { mutableStateOf<File?>(null) }
    var transformerRef by remember { mutableStateOf<Transformer?>(null) }
    val player = remember { ExoPlayer.Builder(ctx).build() }
    // Live-preview sync state: where to land inside a clip once its media has
    // (re)loaded, how far a photo clip has played, and whether the player is
    // buffering. Seeks into another clip set pendingSeekMs before switching
    // sel, so the preview opens at the tapped moment instead of clip start.
    var pendingSeekMs by remember { mutableLongStateOf(-1L) }
    var imageElapsedMs by remember { mutableLongStateOf(0L) }
    var buffering by remember { mutableStateOf(false) }
    var loadedTrimKey by remember { mutableStateOf("") }
    val audioPlayers = remember { mutableStateListOf<ExoPlayer>() }
    val timelineScroll = rememberScrollState()
    var timelineViewportPx by remember { mutableIntStateOf(0) }

    val totalMs = clips.sumOf { it.outMs }
    val clip = clips.getOrNull(sel)
    val clipStartMs = clips.take(sel).sumOf { it.outMs }
    val overlay = overlays.getOrNull(selOverlay)

    // Music / voiceover tracks play in the preview too, not only in the
    // export: one small player per track, kept on the timeline clock.
    DisposableEffect(audios.map { it.path }) {
        val created = audios.map { a ->
            ExoPlayer.Builder(ctx).build().apply {
                setMediaItem(MediaItem.fromUri(Uri.fromFile(File(a.path))))
                prepare()
            }
        }
        audioPlayers.clear(); audioPlayers.addAll(created)
        onDispose {
            created.forEach { it.release() }
            audioPlayers.removeAll(created)
        }
    }
    fun syncAudioPreview() {
        audios.forEachIndexed { i, a ->
            val p = audioPlayers.getOrNull(i) ?: return@forEachIndexed
            val local = playheadMs - a.offsetMs
            val audibleLen = minOf(a.durationMs - a.trimStartMs, (totalMs - a.offsetMs).coerceAtLeast(0))
            if (exporting || a.mute || local < 0 || audibleLen <= 0 || (!a.loop && local >= audibleLen)) {
                if (p.isPlaying) p.pause()
                p.playWhenReady = false
                return@forEachIndexed
            }
            var target = a.trimStartMs + local
            if (a.loop && a.durationMs > a.trimStartMs)
                target = a.trimStartMs + local % (a.durationMs - a.trimStartMs)
            if (abs(p.currentPosition - target) > 450)
                p.seekTo(target.coerceIn(0, maxOf(0L, a.durationMs - 50)))
            var vol = a.volume.coerceIn(0f, 1f)
            if (a.fadeInMs > 0) vol *= (local.toFloat() / a.fadeInMs).coerceIn(0f, 1f)
            if (a.fadeOutMs > 0) vol *= ((audibleLen - local).toFloat() / a.fadeOutMs).coerceIn(0f, 1f)
            p.volume = vol
            p.playWhenReady = playing
        }
    }
    LaunchedEffect(
        playing, playheadMs, exporting, audioPlayers.size,
        audios.map { "${it.volume}|${it.mute}|${it.offsetMs}|${it.loop}|${it.fadeInMs}|${it.fadeOutMs}" }
    ) { syncAudioPreview() }

    // ---- undo/redo + dirty tracking -------------------------------------
    // Every project mutation (pill, slider, drag, picker, draft) changes
    // videoKey(); a debounced watcher turns each settled change into one
    // undo step, so no control can forget to record history.
    val undoStack = remember { mutableStateListOf<VideoSnapshot>() }
    val redoStack = remember { mutableStateListOf<VideoSnapshot>() }
    var committed by remember { mutableStateOf<VideoSnapshot?>(null) }
    var committedKey by remember { mutableStateOf<String?>(null) }
    var savedKey by remember { mutableStateOf<String?>(null) }

    fun copyOverlay(o: VOverlay): VOverlay = VOverlay(o.kind).also { c ->
        c.text = o.text; c.emoji = o.emoji; c.iconKey = o.iconKey; c.imagePath = o.imagePath
        c.x = o.x; c.y = o.y; c.scale = o.scale; c.rotation = o.rotation; c.opacity = o.opacity
        c.startMs = o.startMs; c.endMs = o.endMs; c.color = o.color; c.fontKey = o.fontKey
        c.textSize = o.textSize; c.strokeColor = o.strokeColor; c.strokeWidth = o.strokeWidth
        c.bgColor = o.bgColor; c.shadow = o.shadow
        c.keyframes.addAll(o.keyframes.map { VKeyframe(it.timeMs, it.x, it.y, it.scale, it.opacity) })
    }
    fun copyAudio(a: VAudio): VAudio = VAudio(a.path, a.name, a.durationMs, a.kind).also { c ->
        c.volume = a.volume; c.mute = a.mute; c.fadeInMs = a.fadeInMs; c.fadeOutMs = a.fadeOutMs
        c.offsetMs = a.offsetMs; c.trimStartMs = a.trimStartMs; c.loop = a.loop
    }
    fun snapshot() = VideoSnapshot(
        clips.map { it.duplicate() }, overlays.map { copyOverlay(it) }, audios.map { copyAudio(it) },
        aspect, fitMode, bgColor, sel, selOverlay
    )
    fun applySnapshot(snap: VideoSnapshot) {
        clips.clear(); clips.addAll(snap.clips.map { it.duplicate() })
        overlays.clear(); overlays.addAll(snap.overlays.map { copyOverlay(it) })
        audios.clear(); audios.addAll(snap.audios.map { copyAudio(it) })
        aspect = snap.aspect; fitMode = snap.fitMode; bgColor = snap.bgColor
        sel = snap.sel.coerceIn(0, maxOf(0, clips.size - 1))
        selOverlay = if (snap.selOverlay in overlays.indices) snap.selOverlay else -1
    }
    fun videoKey(): String = buildString {
        append(aspect).append('|').append(fitMode).append('|').append(bgColor)
        for (c in clips) append("|C").append(c.path).append(',').append(c.start).append(',').append(c.end)
            .append(',').append(c.speed).append(',').append(c.volume).append(',').append(c.mute)
            .append(',').append(c.fadeInMs).append(',').append(c.fadeOutMs).append(',').append(c.rotate)
            .append(',').append(c.filter).append(',').append(c.filterIntensity).append(',').append(c.brightness)
            .append(',').append(c.contrast).append(',').append(c.saturation).append(',').append(c.exposure)
            .append(',').append(c.temperature).append(',').append(c.vignette).append(',').append(c.fade)
            .append(',').append(c.transition).append(',').append(c.transitionMs)
        for (o in overlays) {
            append("|O").append(o.kind).append(',').append(o.text).append(',').append(o.emoji).append(',')
                .append(o.iconKey).append(',').append(o.imagePath).append(',').append(o.x).append(',').append(o.y)
                .append(',').append(o.scale).append(',').append(o.rotation).append(',').append(o.opacity)
                .append(',').append(o.startMs).append(',').append(o.endMs).append(',').append(o.color)
                .append(',').append(o.fontKey).append(',').append(o.textSize).append(',').append(o.strokeColor)
                .append(',').append(o.strokeWidth).append(',').append(o.bgColor).append(',').append(o.shadow)
            for (k in o.keyframes) append(';').append(k.timeMs).append(':').append(k.x).append(':')
                .append(k.y).append(':').append(k.scale).append(':').append(k.opacity)
        }
        for (a in audios) append("|A").append(a.path).append(',').append(a.kind).append(',').append(a.volume)
            .append(',').append(a.mute).append(',').append(a.fadeInMs).append(',').append(a.fadeOutMs)
            .append(',').append(a.offsetMs).append(',').append(a.trimStartMs).append(',').append(a.loop)
    }
    val dirty = savedKey != null && videoKey() != savedKey
    fun flushHistory() {
        val base = committed ?: return
        val key = videoKey()
        if (key != committedKey) {
            undoStack.add(base); if (undoStack.size > 40) undoStack.removeAt(0)
            redoStack.clear(); committed = snapshot(); committedKey = key
        }
    }
    fun undo() {
        flushHistory()
        val target = undoStack.removeLastOrNull() ?: return
        committed?.let { redoStack.add(it) }
        applySnapshot(target); committed = snapshot(); committedKey = videoKey()
    }
    fun redo() {
        val target = redoStack.removeLastOrNull() ?: return
        committed?.let { undoStack.add(it) }
        applySnapshot(target); committed = snapshot(); committedKey = videoKey()
    }
    LaunchedEffect(committedKey != null) {
        if (committedKey == null) return@LaunchedEffect
        snapshotFlow { videoKey() }.collectLatest { key ->
            if (key == committedKey) return@collectLatest
            delay(700)   // one undo step per settled edit, not per slider tick
            val base = committed ?: return@collectLatest
            if (videoKey() == committedKey) return@collectLatest
            undoStack.add(base); if (undoStack.size > 40) undoStack.removeAt(0)
            redoStack.clear(); committed = snapshot(); committedKey = videoKey()
        }
    }

    LaunchedEffect(Unit) {
        val loaded = withContext(Dispatchers.IO) {
            files.map { f ->
                val isImg = f.mime.startsWith("image") || f.kind == "image"
                VClip(f.path, f.name, if (isImg) 3000 else VideoFx.durationOf(f.path), isImg)
            }
        }
        clips.addAll(loaded)
        committed = snapshot(); committedKey = videoKey(); savedKey = committedKey
        withContext(Dispatchers.IO) { IconCatalog.load(ctx) }
    }
    DisposableEffect(Unit) {
        onDispose {
            player.release()
            try { recorder?.release() } catch (_: Exception) { }
            try { transformerRef?.cancel() } catch (_: Exception) { }
        }
    }
    // advance to the next clip when playing the whole timeline
    DisposableEffect(playAll, sel) {
        val l = object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                buffering = state == Player.STATE_BUFFERING
                if (state == Player.STATE_ENDED) {
                    if (playAll && sel < clips.size - 1) { pendingSeekMs = 0; imageElapsedMs = 0; sel++ }
                    else playing = false
                }
            }
            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                buffering = false; playing = false
                vm.say("This clip could not be previewed — trimming and export may still work")
            }
        }
        player.addListener(l)
        onDispose { player.removeListener(l) }
    }

    val addPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        co.launch {
            uris.forEach { u ->
                val f = vm.repo.importFile(ctx, u, null) ?: return@forEach
                val isImg = f.mime.startsWith("image") || f.kind == "image"
                val d = withContext(Dispatchers.IO) { if (isImg) 3000 else VideoFx.durationOf(f.path) }
                clips.add(VClip(f.path, f.name, d, isImg))
            }
        }
    }
    val musicPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        co.launch {
            uris.forEach { u ->
                val f = vm.repo.importFile(ctx, u, null) ?: return@forEach
                val d = withContext(Dispatchers.IO) { VideoFx.durationOf(f.path) }
                audios.add(VAudio(f.path, f.name, d, "music").apply { offsetMs = playheadMs })
                tab = "audio"
            }
        }
    }
    val stickerPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) co.launch {
            val f = vm.repo.importFile(ctx, uri, null) ?: return@launch
            val o = VOverlay("sticker").apply {
                imagePath = f.path; startMs = playheadMs; endMs = minOf(totalMs, playheadMs + 3000)
                if (endMs <= startMs) endMs = startMs + 3000
            }
            overlays.add(o); selOverlay = overlays.size - 1
        }
    }

    fun startRecording() {
        val out = File(ctx.cacheDir, "voiceover-" + System.currentTimeMillis() + ".m4a")
        try {
            @Suppress("DEPRECATION")
            val r = MediaRecorder()
            r.setAudioSource(MediaRecorder.AudioSource.MIC)
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            r.setAudioSamplingRate(44100)
            r.setOutputFile(out.absolutePath)
            playing = false; player.pause()
            r.prepare(); r.start()
            recorder = r; recordFile = out; recording = true
            vm.say("Recording voiceover — tap Stop when done")
        } catch (e: Exception) {
            vm.say("Could not start the microphone")
        }
    }
    fun stopRecording() {
        val r = recorder; val f = recordFile
        recording = false; recorder = null
        try { r?.stop() } catch (_: Exception) { }
        try { r?.release() } catch (_: Exception) { }
        if (f != null && f.exists() && f.length() > 0) {
            val d = VideoFx.durationOf(f.absolutePath)
            audios.add(VAudio(f.absolutePath, "Voiceover", d, "voice").apply { offsetMs = playheadMs })
            vm.say("Voiceover added at " + timeText(playheadMs))
        }
    }
    val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startRecording()
        else vm.say("Microphone permission was not granted, so voiceover cannot record")
    }

    // ---- live preview ----------------------------------------------------
    // The preview player always shows the selected clip at the playhead:
    // selecting a clip, tapping/dragging the ruler, trimming, splitting and
    // play-all all funnel through pendingSeekMs + this loader, so the frame
    // on the stage and the timeline playhead can never drift apart.
    fun loadPreviewClip(c: VClip) {
        loadedTrimKey = "$sel|${c.path}|${c.start}|${c.end}"
        player.setMediaItem(
            MediaItem.Builder().setUri(Uri.fromFile(File(c.path)))
                .setClippingConfiguration(MediaItem.ClippingConfiguration.Builder().setStartPositionMs(c.start).setEndPositionMs(c.end).build()).build()
        )
        player.prepare()
        val within = (if (pendingSeekMs >= 0) pendingSeekMs else 0L).coerceIn(0, c.outMs)
        pendingSeekMs = -1
        if (within > 0) player.seekTo((within * c.speed).toLong())
        playheadMs = clipStartMs + within
        player.playWhenReady = playing
    }
    LaunchedEffect(sel, clip?.path, clip?.isImage) {
        val c = clip ?: return@LaunchedEffect
        if (c.isImage) {
            player.pause(); buffering = false
            imageElapsedMs = (if (pendingSeekMs >= 0) pendingSeekMs else 0L).coerceIn(0, c.outMs)
            pendingSeekMs = -1
            playheadMs = clipStartMs + imageElapsedMs
            return@LaunchedEffect
        }
        loadPreviewClip(c)
    }
    // Trimming reloads the clipped window once the drag settles (not on every
    // slider tick), keeping the playhead where it was inside the clip.
    LaunchedEffect(clip?.start, clip?.end) {
        val c = clip ?: return@LaunchedEffect
        if (c.isImage) return@LaunchedEffect
        if ("$sel|${c.path}|${c.start}|${c.end}" == loadedTrimKey) return@LaunchedEffect
        delay(400)
        if (clips.getOrNull(sel) !== c) return@LaunchedEffect   // selection moved on meanwhile
        if ("$sel|${c.path}|${c.start}|${c.end}" == loadedTrimKey) return@LaunchedEffect
        if (pendingSeekMs < 0) pendingSeekMs = (playheadMs - clipStartMs).coerceIn(0, c.outMs)
        loadPreviewClip(c)
    }
    LaunchedEffect(clip?.filter, clip?.filterIntensity, clip?.brightness, clip?.contrast, clip?.saturation,
        clip?.exposure, clip?.temperature, clip?.fade, clip?.rotate) {
        val c = clip ?: return@LaunchedEffect
        try { player.setVideoEffects(VideoFx.clipEffects(c, forPreview = true)) } catch (_: Throwable) { }
    }
    LaunchedEffect(clip?.speed, clip?.volume, clip?.mute, playing) {
        val c = clip ?: return@LaunchedEffect
        player.setPlaybackSpeed(c.speed)
        player.volume = if (c.mute) 0f else c.volume.coerceIn(0f, 1f)
        if (!c.isImage) player.playWhenReady = playing
    }
    // Playhead clock: the player's own position drives video clips (so the
    // line on the timeline is the frame on the stage); a simple timer drives
    // photo clips, kept in state so pausing never jumps back to clip start.
    LaunchedEffect(sel, playing, playAll, clip?.isImage) {
        while (true) {
            val c = clips.getOrNull(sel)
            if (c != null) {
                if (c.isImage) {
                    if (playing) {
                        delay(100); imageElapsedMs += 100
                        if (imageElapsedMs >= c.outMs) {
                            if (playAll && sel < clips.size - 1) { pendingSeekMs = 0; imageElapsedMs = 0; sel++ }
                            else { playing = false; imageElapsedMs = c.outMs }
                        }
                    } else delay(150)
                    playheadMs = clips.take(sel).sumOf { it.outMs } +
                        imageElapsedMs.coerceIn(0, c.outMs)
                } else {
                    val within = (player.currentPosition / c.speed).toLong().coerceIn(0, c.outMs)
                    playheadMs = clips.take(sel).sumOf { it.outMs } + within
                    delay(100)
                }
            } else delay(200)
        }
    }
    // Keep the playhead in view: while playing the timeline slides under it
    // (CapCut-style, pinned about a third across); a paused seek scrolls
    // just enough to reveal the new position.
    val timelineDensity = LocalDensity.current
    LaunchedEffect(playheadMs, playing, zoom, timelineViewportPx) {
        if (timelineViewportPx <= 0 || totalMs <= 0) return@LaunchedEffect
        val playheadPx = with(timelineDensity) { (8f + playheadMs / 1000f * zoom).dp.toPx() }
        val start = timelineScroll.value.toFloat()
        if (playing) {
            val pin = start + timelineViewportPx * 0.35f
            if (playheadPx > pin) timelineScroll.scrollTo(
                (playheadPx - timelineViewportPx * 0.35f).toInt().coerceAtLeast(0)
            )
        } else if (playheadPx < start + 24f || playheadPx > start + timelineViewportPx - 48f) {
            timelineScroll.scrollTo(
                (playheadPx - timelineViewportPx * 0.35f).toInt().coerceAtLeast(0)
            )
        }
    }

    /** Seek the whole project: preview, playhead and audio tracks follow. */
    fun seekGlobal(ms: Long) {
        if (clips.isEmpty()) return
        val target = ms.coerceIn(0, totalMs)
        var acc = 0L
        clips.forEachIndexed { i, c ->
            if (target < acc + c.outMs || i == clips.size - 1) {
                val within = (target - acc).coerceIn(0, c.outMs)
                if (i == sel) {
                    if (c.isImage) imageElapsedMs = within
                    else player.seekTo((within * c.speed).toLong())
                } else {
                    // The loader applies this once the new clip's media is in.
                    pendingSeekMs = within
                    if (c.isImage) imageElapsedMs = within
                    sel = i
                }
                playheadMs = target
                return
            }
            acc += c.outMs
        }
    }
    fun togglePlay() {
        val c = clip ?: return
        if (playing) {
            playing = false
            player.pause()
        } else {
            when {
                totalMs > 0 && playheadMs >= totalMs - 50 -> seekGlobal(0)
                !c.isImage && player.playbackState == Player.STATE_ENDED -> seekGlobal(clipStartMs)
            }
            playing = true
            if (!c.isImage) player.play()
        }
    }

    fun outSize(): Pair<Int, Int> {
        val first = clips.firstOrNull()
        val (sw, sh) = if (first == null) 1920 to 1080
            else if (first.isImage) {
                val o = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                android.graphics.BitmapFactory.decodeFile(first.path, o); o.outWidth to o.outHeight
            } else VideoFx.videoSize(first.path)
        val srcAspect = if (sw > 0 && sh > 0) sw.toFloat() / sh else 16f / 9f
        val targetAspect = when (aspect) {
            "9:16" -> 9f / 16f; "16:9" -> 16f / 9f; "1:1" -> 1f; "4:5" -> 4f / 5f; else -> srcAspect
        }
        val srcShort = if (sw > 0 && sh > 0) minOf(sw, sh) else resShort
        val short = minOf(resShort, srcShort).coerceAtLeast(144)
        val w: Int; val h: Int
        if (targetAspect >= 1f) { h = short; w = (short * targetAspect).roundToInt() }
        else { w = short; h = (short / targetAspect).roundToInt() }
        return (w / 2 * 2).coerceAtLeast(2) to (h / 2 * 2).coerceAtLeast(2)
    }

    fun runExport(audioOnly: Boolean) {
        if (exporting) return
        if (clips.isEmpty()) { vm.say("Add a clip before exporting"); return }
        exportDialog = false
        exporting = true; progress = 0f; exportCancelled = false
        val exportKey = videoKey()
        val stamp = java.text.SimpleDateFormat("yyyy-MM-dd HH.mm.ss", java.util.Locale.US).format(java.util.Date())
        val out = File(ctx.cacheDir, if (audioOnly) "LinkBin audio $stamp.m4a" else "LinkBin video $stamp.mp4")
        val frameRate = if (fps > 0) fps else 30
        val videoSeq = EditedMediaItemSequence(clips.map { VideoFx.buildItem(it, frameRate, removeVideo = audioOnly) })
        val sequences = ArrayList<EditedMediaItemSequence>()
        sequences.add(videoSeq)
        if (!audioOnly) for (a in audios) {
            val items = VideoFx.audioItems(a, totalMs)
            if (items.isNotEmpty()) sequences.add(EditedMediaItemSequence(items))
        }
        val compBuilder = Composition.Builder(sequences)
        if (clips.any { it.mute || it.isImage } || audios.isNotEmpty()) compBuilder.experimentalSetForceAudioTrack(true)
        if (!audioOnly) {
            val (ow, oh) = outSize()
            val layout = if (fitMode == "fit") Presentation.LAYOUT_SCALE_TO_FIT else Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP
            val effects = ArrayList<androidx.media3.common.Effect>()
            effects.add(Presentation.createForWidthAndHeight(ow, oh, layout))
            VideoFx.compositionOverlays(ctx, clips, overlays, ow.toFloat() / oh)?.let { effects.add(it) }
            compBuilder.setEffects(Effects(emptyList(), effects))
        }
        val baseBitrate = when { resShort <= 480 -> 2_500_000; resShort <= 720 -> 5_000_000; resShort <= 1080 -> 10_000_000; else -> 35_000_000 }
        val bitrate = (baseBitrate * when (quality) { "low" -> 0.6f; "medium" -> 1f; else -> 1.6f }).toInt()
        val transformer = Transformer.Builder(ctx)
            .setVideoMimeType(MimeTypes.VIDEO_H264)
            .setAudioMimeType(MimeTypes.AUDIO_AAC)
            .setEncoderFactory(
                DefaultEncoderFactory.Builder(ctx)
                    .setRequestedVideoEncoderSettings(VideoEncoderSettings.Builder().setBitrate(bitrate).build())
                    .build()
            )
            .addListener(object : Transformer.Listener {
                override fun onCompleted(composition: Composition, result: ExportResult) {
                    exporting = false; transformerRef = null; progress = 1f
                    val mime = if (audioOnly) "audio/mp4" else "video/mp4"
                    var shareNote = ""
                    if (shareAfter && !audioOnly) {
                        try {
                            val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".fileprovider", out)
                            val send = Intent(Intent.ACTION_SEND).setType(mime)
                                .putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            ctx.startActivity(Intent.createChooser(send, "Share video"))
                        } catch (_: Exception) { shareNote = " Sharing could not be opened." }
                    }
                    vm.addToLibrary(out, out.name, mime, files.firstOrNull()?.folderId, move = false,
                        message = if (audioOnly) "Audio saved in LinkBin" else "Video saved in LinkBin")
                    savedKey = exportKey
                    co.launch {
                        var galleryNote = ""
                        if (toGallery && !audioOnly) {
                            val ok = withContext(Dispatchers.IO) { VideoFx.saveToGallery(ctx, out, mime) }
                            galleryNote = if (ok) " Also saved to your gallery." else " The gallery copy could not be saved."
                        }
                        exportFailed = false
                        exportResult = (if (audioOnly) "Audio saved as “${out.name}” in LinkBin."
                            else "Video saved as “${out.name}” in LinkBin.") + galleryNote + shareNote
                    }
                }
                override fun onError(composition: Composition, result: ExportResult, exportException: ExportException) {
                    exporting = false; transformerRef = null
                    if (exportCancelled) {
                        vm.say("Export cancelled")
                    } else {
                        exportFailed = true
                        exportResult = "The export could not be finished — " +
                            (exportException.message ?: "this video is not supported by the export engine") +
                            ". Your project is still here; try a lower resolution or quality."
                        vm.say("Export failed")
                    }
                }
            })
            .build()
        transformerRef = transformer
        player.pause(); playing = false
        transformer.start(compBuilder.build(), out.absolutePath)
        co.launch {
            val holder = ProgressHolder()
            while (exporting) {
                if (transformer.getProgress(holder) == Transformer.PROGRESS_STATE_AVAILABLE) progress = holder.progress / 100f
                delay(250)
            }
        }
    }

    fun saveDraftNamed(name: String) {
        val key = videoKey()
        val snap = snapshot()
        co.launch(Dispatchers.IO) {
            VideoFx.saveDraft(ctx, name, snap.clips, snap.overlays, snap.audios, snap.aspect)
            withContext(Dispatchers.Main) { savedKey = key; vm.say("Draft saved") }
        }
    }
    fun closeEditor() { if (!exporting) { if (dirty) confirmExit = true else onClose() } }

    // Back chain: selection -> open panel -> tool root -> confirm discard.
    com.blacklabs.linkbin.InnerBackHandler {
        when {
            exporting -> vm.say("Exporting — cancel it first if you want to leave")
            selOverlay >= 0 -> selOverlay = -1
            tab.isNotEmpty() -> tab = ""
            dirty -> confirmExit = true
            else -> onClose()
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(EditorLight.Bg).statusBarsPadding().navigationBarsPadding()) {
        val panelHeight = (maxHeight * 0.28f).coerceIn(150.dp, 290.dp)
        Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().background(EditorLight.Panel)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            EditorIconButton("✕", enabled = !exporting) { closeEditor() }
            EditorIconButton("↶", enabled = (undoStack.isNotEmpty() || videoKey() != committedKey) && !exporting) { undo() }
            EditorIconButton("↷", enabled = redoStack.isNotEmpty() && !exporting) { redo() }
            Column(Modifier.weight(1f)) {
                Text("Video editor", color = EditorLight.Ink, fontSize = 15.sp, fontWeight = FontWeight.Bold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    timeText(totalMs) + " · " + clips.size + (if (clips.size == 1) " clip" else " clips") +
                        if (dirty) " · unsaved" else "",
                    color = EditorLight.Muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
            Pill("Drafts", false, enabled = !exporting) { draftsDialog = true }
            Button(
                onClick = { exportDialog = true }, enabled = !exporting && clips.isNotEmpty(),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(if (exporting) "${(progress * 100).toInt()}%" else "Export", softWrap = false)
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(EditorLight.Hairline))
        if (exporting) Row(
            Modifier.fillMaxWidth().background(EditorLight.Panel).padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(Modifier.weight(1f)) {
                Text("Exporting… ${(progress * 100).toInt()}%", color = EditorLight.Ink,
                    fontSize = 12.sp, fontWeight = FontWeight.SemiBold, softWrap = false)
                LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
            }
            Pill("Cancel") {
                exportCancelled = true
                transformerRef?.cancel(); exporting = false; vm.say("Export cancelled")
            }
        }

        // ---- live preview stage -------------------------------------------
        // The player takes every dp the fixed bars below leave over, framed
        // at the canvas shape (source shape, or the chosen 9:16 / 16:9 / 1:1
        // / 4:5), so what plays here is what exports. Tap it to play/pause.
        val transitionP: Float = run {
            val c = clip
            if (c == null || sel == 0 || c.transition == "none" || c.transitionMs <= 0) 1f
            else ((playheadMs - clipStartMs).toFloat() / c.transitionMs).coerceIn(0f, 1f)
        }
        BoxWithConstraints(
            Modifier.weight(1f).fillMaxWidth().background(EditorLight.Stage)
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            val clipAspect by produceState(16f / 9f, clip?.path, clip?.isImage) {
                val c = clip
                value = withContext(Dispatchers.IO) {
                    try {
                        val (w, h) = when {
                            c == null -> 16 to 9
                            c.isImage -> {
                                val o = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                                android.graphics.BitmapFactory.decodeFile(c.path, o); o.outWidth to o.outHeight
                            }
                            else -> VideoFx.videoSize(c.path)
                        }
                        if (w > 0 && h > 0) w.toFloat() / h else 16f / 9f
                    } catch (e: Exception) { 16f / 9f }
                }
            }
            val sourceAspect = if (((clip?.rotate ?: 0) % 180) != 0) 1f / clipAspect else clipAspect
            val frameAspect = when (aspect) {
                "9:16" -> 9f / 16f; "16:9" -> 16f / 9f; "1:1" -> 1f; "4:5" -> 4f / 5f
                else -> sourceAspect
            }.coerceIn(0.4f, 2.6f)
            val frameW = minOf(maxWidth, maxHeight * frameAspect)
            val frameH = frameW / frameAspect
            Box(
                Modifier.size(frameW, frameH).align(Alignment.Center)
                    .shadow(10.dp, RoundedCornerShape(18.dp))
                    .clip(RoundedCornerShape(18.dp))
                    .background(if (fitMode == "fit") Color(bgColor) else Color.Black)
                    .border(1.dp, EditorLight.Hairline, RoundedCornerShape(18.dp))
                    .clickable { togglePlay() }
            ) {
            Box(
                Modifier.fillMaxSize().graphicsLayer {
                    val c = clip
                    when (c?.transition) {
                        "fade", "blur" -> alpha = 0.15f + 0.85f * transitionP
                        "slide" -> translationX = (1f - transitionP) * size.width * 0.6f
                        "zoom" -> { val s = 0.75f + 0.25f * transitionP; scaleX = s; scaleY = s }
                    }
                }
            ) {
                val c = clip
                if (c != null && c.isImage) {
                    val bmp by produceState<ImageBitmap?>(null, c.path) {
                        value = withContext(Dispatchers.IO) {
                            try {
                                val o = android.graphics.BitmapFactory.Options().apply { inSampleSize = 2 }
                                android.graphics.BitmapFactory.decodeFile(c.path, o)?.asImageBitmap()
                            } catch (e: Exception) { null }
                        }
                    }
                    bmp?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = if (fitMode == "fit") ContentScale.Fit else ContentScale.Crop) }
                } else {
                    AndroidView(
                        factory = { context ->
                            PlayerView(context).apply {
                                this.player = player; useController = false
                                layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                            }
                        },
                        update = { view ->
                            if (view.player !== player) view.player = player
                            // Fill-frame crops like the export; fit letterboxes
                            // onto the chosen canvas colour.
                            view.resizeMode = if (fitMode == "fit")
                                AspectRatioFrameLayout.RESIZE_MODE_FIT
                            else AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                            view.setShutterBackgroundColor(
                                if (fitMode == "fit") bgColor else android.graphics.Color.BLACK
                            )
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
                if ((clip?.vignette ?: 0f) > 0.01f) {
                    Box(Modifier.fillMaxSize().background(
                        Brush.radialGradient(listOf(Color.Transparent, Color.Black.copy(alpha = (clip!!.vignette * 0.85f).coerceIn(0f, 1f))))
                    ))
                }
            }
            // overlay layer (text / stickers), draggable + pinch when selected
            var previewSize by remember { mutableStateOf(IntSize.Zero) }
            BoxWithConstraints(Modifier.fillMaxSize().onSizeChanged { previewSize = it }) {
                val density = LocalDensity.current
                for ((index, o) in overlays.withIndex()) {
                    val active = playheadMs in o.startMs..o.endMs
                    if (!active && index != selOverlay) continue
                    val v = o.at(playheadMs)
                    val selected = index == selOverlay
                    val gesture = if (selected) Modifier.pointerInput(index) {
                        detectTransformGestures { _, pan, zoomChange, rotationChange ->
                            if (previewSize.width > 0) {
                                o.x = (o.x + pan.x / previewSize.width).coerceIn(0f, 1f)
                                o.y = (o.y + pan.y / previewSize.height).coerceIn(0f, 1f)
                            }
                            o.scale = (o.scale * zoomChange).coerceIn(0.1f, 6f)
                            o.rotation += rotationChange
                            // moving by hand replaces keyframed position at this moment
                            if (o.keyframes.isNotEmpty()) {
                                o.keyframes.removeAll { abs(it.timeMs - playheadMs) < 120 }
                                o.keyframes.add(VKeyframe(playheadMs, o.x, o.y, o.scale, o.opacity))
                            }
                        }
                    } else Modifier.clickable { selOverlay = index; tab = if (o.kind == "text") "text" else "sticker" }
                    Box(
                        Modifier.offset {
                            IntOffset((v[0] * previewSize.width).roundToInt(), (v[1] * previewSize.height).roundToInt())
                        }
                            .graphicsLayer {
                                translationX = -size.width / 2f; translationY = -size.height / 2f
                                rotationZ = o.rotation
                                alpha = if (active) v[3].coerceIn(0f, 1f) else 0.35f
                            }
                            .then(if (selected) Modifier.border(1.5.dp, Color(0xFF67F7DF), RoundedCornerShape(6.dp)) else Modifier)
                            .then(gesture)
                            .padding(4.dp)
                    ) {
                        if (o.kind == "text") {
                            Text(
                                o.text.ifBlank { "Text" },
                                color = Color(o.color),
                                fontSize = with(density) { (o.textSize * v[2] * (previewSize.width / 1080f).coerceAtLeast(0.2f)).toSp() },
                                fontFamily = fontFamilyFor(o.fontKey),
                                fontWeight = if (o.fontKey.contains("bold")) FontWeight.Bold else FontWeight.Normal,
                                modifier = Modifier.background(Color(o.bgColor), RoundedCornerShape(8.dp)).padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        } else {
                            val bmp by produceState<Bitmap?>(null, o.imagePath, o.iconKey, o.emoji) {
                                value = withContext(Dispatchers.IO) {
                                    val copy = VOverlay("sticker").apply {
                                        imagePath = o.imagePath; iconKey = o.iconKey; emoji = o.emoji
                                    }
                                    VideoFx.renderStickerBitmap(ctx, copy)
                                }
                            }
                            val widthDp = (420f * 0.34f * v[2]).coerceIn(24f, 600f)
                            bmp?.let { Image(it.asImageBitmap(), null, Modifier.width(widthDp.dp), contentScale = ContentScale.Fit) }
                                ?: Text(o.emoji.ifBlank { "★" }, fontSize = 40.sp)
                        }
                    }
                }
            }
            // stage badges (no pointer input of their own: taps reach the
            // frame's play/pause underneath)
            if (clip == null) {
                Column(
                    Modifier.align(Alignment.Center).padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(color = EditorLight.Accent)
                    Text("Loading your clips…", color = Color.White, fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold, softWrap = false)
                    Pill("+ Add clip") { addPicker.launch(arrayOf("video/*", "image/*")) }
                }
            } else {
                if (!playing) Box(
                    Modifier.align(Alignment.Center).size(64.dp).clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.92f))
                        .border(1.dp, EditorLight.Hairline, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text("▶", color = EditorLight.Ink, fontSize = 24.sp, softWrap = false)
                }
                if (buffering) Box(
                    Modifier.align(Alignment.TopEnd).padding(10.dp).size(34.dp).clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.92f)),
                    contentAlignment = Alignment.Center
                ) { CircularProgressIndicator(Modifier.size(18.dp), color = EditorLight.Accent, strokeWidth = 2.dp) }
                Text(
                    "Clip ${sel + 1}/${clips.size}" + (clip?.name?.let { " · $it" } ?: ""),
                    color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Medium,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.align(Alignment.TopStart).padding(10.dp)
                        .clip(RoundedCornerShape(10.dp)).background(Color.Black.copy(alpha = 0.45f))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
                Text(
                    timeText(playheadMs) + " / " + timeText(totalMs),
                    color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, softWrap = false,
                    modifier = Modifier.align(Alignment.BottomStart).padding(10.dp)
                        .clip(RoundedCornerShape(10.dp)).background(Color.Black.copy(alpha = 0.45f))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
                val filterLabel = clip?.filter?.takeIf { it != "none" }
                    ?.let { k -> VideoFilterNames.firstOrNull { it.first == k }?.second }
                if (filterLabel != null) Text(
                    filterLabel,
                    color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Medium, softWrap = false,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(10.dp)
                        .clip(RoundedCornerShape(10.dp)).background(Color.Black.copy(alpha = 0.45f))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
            }
        }
        // transport (scrolls sideways rather than clipping at large fonts)
        Row(
            Modifier.fillMaxWidth().background(EditorLight.Panel)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            EditorIconButton("⏮") { seekGlobal(0) }
            Text(
                if (playing) "⏸ Pause" else "▶ Play",
                Modifier.clip(RoundedCornerShape(14.dp)).background(EditorLight.Accent)
                    .clickable { togglePlay() }
                    .padding(horizontal = 16.dp, vertical = 9.dp),
                color = EditorLight.OnAccent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, softWrap = false
            )
            Text(
                timeText(playheadMs) + " / " + timeText(totalMs),
                color = EditorLight.Ink, fontSize = 12.sp, fontWeight = FontWeight.Medium, softWrap = false
            )
            Pill(if (playAll) "Play all ✓" else "Play all", playAll) { playAll = !playAll }
            Pill("−", false, enabled = zoom > 10f) { zoom = (zoom * 0.8f).coerceAtLeast(10f) }
            Pill("+", false, enabled = zoom < 160f) { zoom = (zoom * 1.25f).coerceAtMost(160f) }
            EditorIconButton("⏭") { seekGlobal(totalMs) }
        }

        // ---- timeline ----
        Row(
            Modifier.fillMaxWidth().background(EditorLight.Bg).padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Timeline", color = EditorLight.Ink, fontSize = 13.sp, fontWeight = FontWeight.Bold, softWrap = false)
            Spacer(Modifier.width(8.dp))
            Text("Drag the ruler to scrub · tap a clip to preview it", color = EditorLight.Muted, fontSize = 11.sp,
                modifier = Modifier.weight(1f))
        }
        val timelineWidthDp = (totalMs / 1000f * zoom).coerceAtLeast(120f)
        // The timeline gets an exact, bounded height. This matters: the
        // playhead line below uses fillMaxHeight, and inside an unbounded
        // column child that claims the whole screen and squeezes the
        // weight(1f) preview stage to nothing — the editor showed only the
        // timeline. Bounded here, the stage always keeps the leftover space.
        val timelineHeight = (96f +
            (if (overlays.isNotEmpty()) 34f else 0f) +
            (if (audios.isNotEmpty()) 32f else 0f) +
            20f * (LocalDensity.current.fontScale - 1f).coerceAtLeast(0f)).dp
        Box(
            Modifier.fillMaxWidth().height(timelineHeight).background(EditorLight.Bg)
                .onSizeChanged { timelineViewportPx = it.width }
                .horizontalScroll(timelineScroll)
        ) {
          Box(Modifier.width((timelineWidthDp + 76f).dp).fillMaxHeight()) {
            Column(Modifier.fillMaxSize().padding(start = 8.dp, end = 8.dp, top = 4.dp, bottom = 6.dp)) {
                // ruler: tap or drag to scrub the preview frame by frame
                Canvas(
                    Modifier.fillMaxWidth().height(18.dp)
                        .pointerInput(clips.size, zoom) {
                            detectTapGestures { o -> seekGlobal((o.x / zoom * 1000f / density).toLong()) }
                        }
                        .pointerInput(clips.size, zoom) {
                            detectHorizontalDragGestures(
                                onDragStart = { o -> seekGlobal((o.x / zoom * 1000f / density).toLong()) },
                                onHorizontalDrag = { change, _ ->
                                    change.consume()
                                    seekGlobal((change.position.x / zoom * 1000f / density).toLong())
                                }
                            )
                        }
                ) {
                    val pxPerSec = zoom * density
                    var sec = 0
                    while (sec * pxPerSec < size.width) {
                        val x = sec * pxPerSec
                        val tick = if (sec % 5 == 0) size.height - 2f else 8f
                        drawLine(Color(0xFFB9C2CC), Offset(x, size.height - tick), Offset(x, size.height), 1.5f)
                        sec++
                    }
                }
                // clips row
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    for ((i, c) in clips.withIndex()) {
                        val wDp = (c.outMs / 1000f * zoom).coerceAtLeast(44f)
                        val thumb by produceState<ImageBitmap?>(null, c.path) {
                            value = withContext(Dispatchers.IO) {
                                try {
                                    if (c.isImage) {
                                        val o = android.graphics.BitmapFactory.Options().apply { inSampleSize = 8 }
                                        android.graphics.BitmapFactory.decodeFile(c.path, o)?.asImageBitmap()
                                    } else {
                                        val r = android.media.MediaMetadataRetriever(); r.setDataSource(c.path)
                                        val b = r.getFrameAtTime(500_000); r.release(); b?.asImageBitmap()
                                    }
                                } catch (e: Exception) { null }
                            }
                        }
                        Column(
                            Modifier.width(wDp.dp).clip(RoundedCornerShape(10.dp))
                                .border(if (i == sel) 2.dp else 1.dp, if (i == sel) EditorLight.Accent else EditorLight.Hairline, RoundedCornerShape(10.dp))
                                .background(EditorLight.Panel).clickable { seekGlobal(clips.take(i).sumOf { it.outMs }) }
                        ) {
                            Box(Modifier.fillMaxWidth().height(44.dp)) {
                                thumb?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                                if (c.transition != "none" && i > 0) Text("◐", color = Color(0xFF67F7DF), fontSize = 12.sp, modifier = Modifier.padding(2.dp))
                            }
                            Text(
                                "${i + 1} · " + timeText(c.outMs) + if (c.speed != 1f) " · ${c.speed}x" else "",
                                color = EditorLight.Ink, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Box(
                        Modifier.size(64.dp, 62.dp).clip(RoundedCornerShape(10.dp)).background(EditorLight.Panel)
                            .border(1.dp, EditorLight.Hairline, RoundedCornerShape(10.dp))
                            .clickable { addPicker.launch(arrayOf("video/*", "image/*")) },
                        contentAlignment = Alignment.Center
                    ) { Text("+ Add", color = EditorLight.Accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, softWrap = false) }
                }
                // overlay + audio rows (only when they hold something)
                if (overlays.isNotEmpty()) Box(Modifier.fillMaxWidth().heightIn(min = 28.dp).padding(top = 4.dp)) {
                    for ((i, o) in overlays.withIndex()) {
                        val xDp = o.startMs / 1000f * zoom
                        val wDp = ((o.endMs - o.startMs) / 1000f * zoom).coerceAtLeast(30f)
                        Box(
                            Modifier.offset(x = xDp.dp).width(wDp.dp).heightIn(min = 22.dp).clip(RoundedCornerShape(6.dp))
                                .background(if (i == selOverlay) EditorLight.Accent else EditorLight.OverlayChip)
                                .clickable { selOverlay = i; tab = if (o.kind == "text") "text" else "sticker" }
                                .padding(horizontal = 6.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Text(
                                if (o.kind == "text") "T " + o.text.take(10) else "★ " + o.emoji,
                                color = if (i == selOverlay) EditorLight.OnAccent else EditorLight.Ink,
                                fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                if (audios.isNotEmpty()) Box(Modifier.fillMaxWidth().heightIn(min = 28.dp).padding(top = 2.dp)) {
                    for (a in audios) {
                        val xDp = a.offsetMs / 1000f * zoom
                        val lenMs = minOf(a.durationMs - a.trimStartMs, (totalMs - a.offsetMs).coerceAtLeast(0))
                        val wDp = (lenMs / 1000f * zoom).coerceAtLeast(30f)
                        Box(
                            Modifier.offset(x = xDp.dp).width(wDp.dp).heightIn(min = 22.dp).clip(RoundedCornerShape(6.dp))
                                .background(if (a.kind == "voice") EditorLight.VoiceChip else EditorLight.MusicChip)
                                .clickable { tab = "audio" }.padding(horizontal = 6.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Text((if (a.kind == "voice") "🎙 " else "♪ ") + a.name, color = EditorLight.Ink, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
            // playhead spanning the (bounded) tracks, with a grab handle
            Box(
                Modifier.offset(x = (8f + playheadMs / 1000f * zoom).dp).width(2.dp)
                    .fillMaxHeight().background(EditorLight.Playhead)
            )
            Box(
                Modifier.offset(x = (3f + playheadMs / 1000f * zoom).dp, y = 1.dp)
                    .size(12.dp).clip(CircleShape).background(EditorLight.Playhead)
                    .border(2.dp, Color.White, CircleShape)
            )
          }
        }

        // ---- tool panel (root strip, or the open tool) ----
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                .background(EditorLight.Panel)
                .then(if (tab.isEmpty()) Modifier else Modifier.height(panelHeight))
        ) {
            if (tab.isEmpty()) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            clip?.let { "Clip ${sel + 1} of ${clips.size} · ${it.name}" } ?: "Loading clips…",
                            color = EditorLight.Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                            maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            if (dirty) "Unsaved changes — save a draft or export" else "Pick a tool below to edit",
                            color = EditorLight.Muted, fontSize = 11.sp
                        )
                    }
                    Pill("+ Add clip") { addPicker.launch(arrayOf("video/*", "image/*")) }
                }
            } else {
                EditorPanelHeader(
                    when (tab) {
                        "edit" -> "Edit clip"; "speed" -> "Speed"; "adjust" -> "Filters & adjust"
                        "text" -> "Text"; "sticker" -> "Stickers & PiP"; "audio" -> "Audio"
                        else -> "Canvas"
                    }
                ) { selOverlay = -1; tab = "" }
                Box(Modifier.fillMaxWidth().height(1.dp).background(EditorLight.Hairline))
                Column(
                    Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())
                        .padding(vertical = 8.dp)
                ) {
            val c = clip
            when (tab) {
                "edit" -> if (c != null) {
                    if (c.isImage) {
                        Text("Photo on screen for " + timeText(c.outMs), color = EditorLight.Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 16.dp))
                        Slider(c.outMs.toFloat(), { c.end = c.start + it.toLong() }, valueRange = 500f..15000f, modifier = Modifier.padding(horizontal = 12.dp))
                    } else {
                        Text("Trim: ${timeText(c.start)} – ${timeText(c.end)}  (${timeText(c.end - c.start)})", color = EditorLight.Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 16.dp))
                        if (c.durationMs > 0) RangeSlider(
                            value = c.start.toFloat()..c.end.toFloat(),
                            onValueChange = { r -> if (r.endInclusive - r.start > 300f) { c.start = r.start.toLong(); c.end = r.endInclusive.toLong() } },
                            valueRange = 0f..c.durationMs.toFloat(), modifier = Modifier.padding(horizontal = 12.dp)
                        )
                    }
                    LazyRow(contentPadding = PaddingValues(horizontal = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item { Pill("Split at playhead") {
                            if (c.isImage) vm.say("Photos cannot be split — duplicate instead")
                            else {
                                val at = c.start + player.currentPosition
                                if (at - c.start < 300 || c.end - at < 300) vm.say("Leave at least 0.3 seconds on each side")
                                else {
                                    val second = c.duplicate().also { it.start = at; it.transition = "none" }
                                    c.end = at
                                    clips.add(sel + 1, second)
                                }
                            }
                        } }
                        item { Pill("Duplicate") { clips.add(sel + 1, c.duplicate()); sel++ } }
                        item { Pill("◀ Move", false, enabled = sel > 0) { val x = clips.removeAt(sel); clips.add(sel - 1, x); sel-- } }
                        item { Pill("Move ▶", false, enabled = sel < clips.size - 1) { val x = clips.removeAt(sel); clips.add(sel + 1, x); sel++ } }
                        item { Pill("⟳ Rotate ${c.rotate}°") { c.rotate = (c.rotate + 90) % 360 } }
                        item { Pill("Reset trim") { c.start = 0; c.end = if (c.isImage) 3000 else c.durationMs } }
                        item { Pill("Delete clip", false, enabled = clips.size > 1) { clips.removeAt(sel); sel = sel.coerceAtMost(clips.size - 1) } }
                    }
                    Text("Transition into this clip", color = EditorLight.Ink, fontSize = 13.sp, modifier = Modifier.padding(start = 16.dp, top = 10.dp))
                    LazyRow(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(listOf("none" to "None", "fade" to "Fade", "slide" to "Slide", "zoom" to "Zoom", "blur" to "Blur")) { (k, l) ->
                            Pill(l, c.transition == k) {
                                c.transition = k
                                if (k == "slide" || k == "zoom" || k == "blur")
                                    vm.say("Preview shows the motion; export uses a fade for this transition")
                            }
                        }
                    }
                    if (c.transition != "none") VSlider("Length", c.transitionMs.toFloat(), 150f..2000f) { c.transitionMs = it.toLong() }
                }
                "speed" -> if (c != null) {
                    if (c.isImage) {
                        Text("Photo on screen for " + timeText(c.outMs), color = EditorLight.Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 16.dp))
                        Slider(c.outMs.toFloat(), { c.end = c.start + it.toLong() }, valueRange = 500f..15000f, modifier = Modifier.padding(horizontal = 12.dp))
                        Text("Speed applies to video clips; a photo's length is its duration.",
                            color = EditorLight.Muted, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 16.dp))
                    } else {
                        Text("Speed ${c.speed}x", color = EditorLight.Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 16.dp))
                        Slider(c.speed, { c.speed = (it * 10).roundToInt() / 10f }, valueRange = 0.1f..10f, modifier = Modifier.padding(horizontal = 12.dp))
                        LazyRow(contentPadding = PaddingValues(horizontal = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(listOf(0.1f, 0.25f, 0.5f, 0.75f, 1f, 1.5f, 2f, 3f, 5f, 10f)) { s -> Pill("${s}x", c.speed == s) { c.speed = s } }
                            item { Pill("Apply to all videos") { clips.forEach { if (!it.isImage) it.speed = c.speed } } }
                        }
                    }
                }
                "adjust" -> if (c != null) {
                    LazyRow(contentPadding = PaddingValues(horizontal = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item { Pill("Match all clips") {
                            clips.forEach { o ->
                                o.filter = c.filter; o.filterIntensity = c.filterIntensity; o.brightness = c.brightness
                                o.contrast = c.contrast; o.saturation = c.saturation; o.exposure = c.exposure
                                o.temperature = c.temperature; o.vignette = c.vignette; o.fade = c.fade
                            }
                            vm.say("Applied the look to ${clips.size} clips")
                        } }
                        items(VideoFilterNames) { (k, l) -> Pill(l, c.filter == k) { c.filter = k } }
                    }
                    if (c.filter != "none") VSlider("Filter strength", c.filterIntensity, 0f..1f) { c.filterIntensity = it }
                    VSlider("Brightness", c.brightness, -0.8f..0.8f) { c.brightness = it }
                    VSlider("Contrast", c.contrast, -0.8f..0.8f) { c.contrast = it }
                    VSlider("Saturation", c.saturation, -1f..1f) { c.saturation = it }
                    VSlider("Exposure", c.exposure, -1f..1f) { c.exposure = it }
                    VSlider("Temperature", c.temperature, -1f..1f) { c.temperature = it }
                    VSlider("Vignette", c.vignette, 0f..1f) { c.vignette = it }
                    VSlider("Fade", c.fade, 0f..1f) { c.fade = it }
                    Text("Sharpness has no export effect in this engine, so it is not offered rather than faked.",
                        color = EditorLight.Muted, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
                }
                "text" -> {
                    LazyRow(contentPadding = PaddingValues(horizontal = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item { Pill("+ Add text") { textDialogFor = -1 } }
                        items(overlays.indices.filter { overlays[it].kind == "text" }) { i ->
                            Pill(overlays[i].text.take(12).ifBlank { "Text" }, i == selOverlay) { selOverlay = i }
                        }
                    }
                    val o = overlay?.takeIf { it.kind == "text" }
                    if (o != null) {
                        LazyRow(contentPadding = PaddingValues(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item { Pill("Edit words") { textDialogFor = selOverlay } }
                            items(FontChoices) { (k, l) -> Pill(l, o.fontKey == k) { o.fontKey = k } }
                        }
                        ColorRow(OverlayColors, o.color) { o.color = it }
                        VSlider("Size", o.textSize.toFloat(), 28f..180f) { o.textSize = it.toInt() }
                        OverlayControls(o, totalMs, playheadMs,
                            onDelete = { overlays.removeAt(selOverlay); selOverlay = -1 },
                            onDuplicate = {
                                val copy = copyOverlay(o).apply { y += 0.08f }
                                overlays.add(copy); selOverlay = overlays.size - 1
                            })
                        LazyRow(contentPadding = PaddingValues(horizontal = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item { Pill("Stroke: none", o.strokeWidth == 0f) { o.strokeWidth = 0f } }
                            item { Pill("Stroke: black", o.strokeColor == 0xFF000000.toInt() && o.strokeWidth > 0f) { o.strokeColor = 0xFF000000.toInt(); o.strokeWidth = 6f } }
                            item { Pill("Stroke: white", o.strokeColor == 0xFFFFFFFF.toInt() && o.strokeWidth > 0f) { o.strokeColor = 0xFFFFFFFF.toInt(); o.strokeWidth = 6f } }
                            item { Pill("Background", o.bgColor != 0) { o.bgColor = if (o.bgColor == 0) 0x66000000 else 0 } }
                            item { Pill("Shadow", o.shadow) { o.shadow = !o.shadow } }
                        }
                    } else Text("Add a title or caption, then drag it on the preview. Pinch to scale, twist to rotate.",
                        color = EditorLight.Muted, fontSize = 12.sp, modifier = Modifier.padding(16.dp))
                }
                "sticker" -> {
                    LazyRow(contentPadding = PaddingValues(horizontal = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item { Pill("+ Photo / PiP") { stickerPicker.launch(arrayOf("image/*")) } }
                        items(StickerEmojis) { e ->
                            Text(e, fontSize = 26.sp, modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(EditorLight.Card)
                                .clickable {
                                    val o = VOverlay("sticker").apply {
                                        emoji = e; startMs = playheadMs; endMs = playheadMs + 3000; y = 0.5f
                                    }
                                    overlays.add(o); selOverlay = overlays.size - 1
                                }.padding(6.dp))
                        }
                    }
                    Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(iconQuery, { iconQuery = it }, label = { Text("Search icon stickers") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    val icons = remember(iconQuery) {
                        if (iconQuery.isBlank()) emptyList() else IconCatalog.search(iconQuery).take(24)
                    }
                    if (iconQuery.isNotBlank() && icons.isEmpty()) Text(
                        "No icon stickers match “$iconQuery”",
                        color = EditorLight.Muted, fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                    )
                    if (icons.isNotEmpty()) LazyRow(contentPadding = PaddingValues(horizontal = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(icons) { entry ->
                            val bmp by produceState<Bitmap?>(null, entry.key) {
                                value = withContext(Dispatchers.IO) {
                                    try { ctx.assets.open("icons/${entry.key}.webp").use { android.graphics.BitmapFactory.decodeStream(it) } }
                                    catch (e: Exception) { null }
                                }
                            }
                            Box(
                                Modifier.size(52.dp).clip(RoundedCornerShape(10.dp)).background(EditorLight.Card).clickable {
                                    val o = VOverlay("sticker").apply {
                                        iconKey = entry.key; startMs = playheadMs; endMs = playheadMs + 3000; y = 0.5f
                                    }
                                    overlays.add(o); selOverlay = overlays.size - 1
                                }, contentAlignment = Alignment.Center
                            ) { bmp?.let { Image(it.asImageBitmap(), entry.name, Modifier.size(40.dp), contentScale = ContentScale.Fit) } }
                        }
                    }
                    val o = overlay?.takeIf { it.kind == "sticker" }
                    if (o != null) OverlayControls(o, totalMs, playheadMs,
                        onDelete = { overlays.removeAt(selOverlay); selOverlay = -1 },
                        onDuplicate = {
                            val copy = copyOverlay(o).apply { y += 0.08f }
                            overlays.add(copy); selOverlay = overlays.size - 1
                        })
                }
                "audio" -> {
                    LazyRow(contentPadding = PaddingValues(horizontal = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item { Pill("+ Music from device") { musicPicker.launch(arrayOf("audio/*")) } }
                        item {
                            Pill(if (recording) "■ Stop voiceover" else "🎙 Record voiceover", recording) {
                                if (recording) stopRecording()
                                else if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) startRecording()
                                else micPermission.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        }
                        item { Pill("Extract audio") { runExport(audioOnly = true) } }
                    }
                    if (c != null) {
                        Text("Clip sound", color = EditorLight.Ink, fontSize = 13.sp, modifier = Modifier.padding(start = 16.dp, top = 8.dp))
                        VSlider("Volume", c.volume, 0f..1.5f) { c.volume = it; if (it > 0f) c.mute = false }
                        LazyRow(contentPadding = PaddingValues(horizontal = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item { Pill(if (c.mute) "🔇 Muted" else "🔊 Sound on", c.mute) { c.mute = !c.mute } }
                            item { Pill("Fade in 1s", c.fadeInMs > 0) { c.fadeInMs = if (c.fadeInMs > 0) 0 else 1000 } }
                            item { Pill("Fade out 1s", c.fadeOutMs > 0) { c.fadeOutMs = if (c.fadeOutMs > 0) 0 else 1000 } }
                        }
                    }
                    for ((i, a) in audios.withIndex()) {
                        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)
                            .clip(RoundedCornerShape(14.dp)).background(EditorLight.Card).padding(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text((if (a.kind == "voice") "🎙 " else "♪ ") + a.name, color = EditorLight.Ink, fontSize = 13.sp,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                TextButton(onClick = { audios.removeAt(i) }) { Text("Delete") }
                            }
                            VSlider("Volume", a.volume, 0f..1.5f) { a.volume = it }
                            VSlider("Starts at (s)", a.offsetMs / 1000f, 0f..maxOf(1f, totalMs / 1000f)) { a.offsetMs = (it * 1000).toLong() }
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                item { Pill(if (a.mute) "Muted" else "On", a.mute) { a.mute = !a.mute } }
                                item { Pill("Loop", a.loop) { a.loop = !a.loop } }
                                item { Pill("Fade in", a.fadeInMs > 0) { a.fadeInMs = if (a.fadeInMs > 0) 0 else 1500 } }
                                item { Pill("Fade out", a.fadeOutMs > 0) { a.fadeOutMs = if (a.fadeOutMs > 0) 0 else 1500 } }
                            }
                        }
                    }
                    if (audios.isEmpty()) Text("Music and voiceover play under the whole timeline and are mixed into the export.",
                        color = EditorLight.Muted, fontSize = 12.sp, modifier = Modifier.padding(16.dp))
                }
                "canvas" -> {
                    Text("Shape of the final video", color = EditorLight.Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 16.dp))
                    LazyRow(contentPadding = PaddingValues(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(listOf("original" to "Original", "9:16" to "9:16 Reels/Shorts", "16:9" to "16:9 YouTube", "1:1" to "1:1 Square", "4:5" to "4:5 Post")) { (k, l) ->
                            Pill(l, aspect == k) { aspect = k }
                        }
                    }
                    LazyRow(contentPadding = PaddingValues(horizontal = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item { Pill("Fill frame (crop)", fitMode == "crop") { fitMode = "crop" } }
                        item { Pill("Fit whole picture", fitMode == "fit") { fitMode = "fit" } }
                    }
                    if (fitMode == "fit") {
                        Text("Background colour (preview; exported bars are black — the engine cannot colour them)",
                            color = EditorLight.Muted, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
                        ColorRow(OverlayColors, bgColor) { bgColor = it }
                    }
                    Text("Export size: " + outSize().let { "${it.first}×${it.second}" } + " · set resolution, frame rate and quality in Export.",
                        color = EditorLight.Muted, fontSize = 12.sp, modifier = Modifier.padding(16.dp))
                }
                }
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(EditorLight.Hairline))
        EditorToolRail(
            listOf(
                EditorTool("edit", "✂", "Edit"), EditorTool("speed", "⏩", "Speed"),
                EditorTool("adjust", "🎚", "Adjust"), EditorTool("text", "T", "Text"),
                EditorTool("sticker", "★", "Sticker"), EditorTool("audio", "♪", "Audio"),
                EditorTool("canvas", "▭", "Canvas")
            ),
            selected = tab
        ) { k -> tab = if (tab == k) "" else k }
        }
    }

    if (textDialogFor >= -1 && textDialogFor != -2) {
        val existing = overlays.getOrNull(textDialogFor)
        var t by remember(textDialogFor) { mutableStateOf(existing?.text ?: "") }
        AlertDialog(
            onDismissRequest = { textDialogFor = -2 },
            title = { Text(if (existing == null) "Add text" else "Edit text") },
            text = { OutlinedTextField(t, { t = it }, label = { Text("Title or caption") }) },
            confirmButton = {
                TextButton(enabled = t.isNotBlank(), onClick = {
                    if (t.isNotBlank()) {
                        if (existing != null) existing.text = t
                        else {
                            val o = VOverlay("text").apply {
                                text = t; startMs = playheadMs; endMs = playheadMs + 3000
                            }
                            overlays.add(o); selOverlay = overlays.size - 1
                        }
                    }
                    textDialogFor = -2
                }) { Text("Done") }
            },
            dismissButton = { TextButton(onClick = { textDialogFor = -2 }) { Text("Cancel") } }
        )
    }
    if (exportDialog) {
        AlertDialog(
            onDismissRequest = { exportDialog = false },
            title = { Text("Export video") },
            text = {
                Column() {
                    Text("Resolution (capped by your source)", fontWeight = FontWeight.SemiBold)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 6.dp)) {
                        items(listOf(480 to "480p", 720 to "720p", 1080 to "1080p", 2160 to "4K")) { (v, l) ->
                            Pill(l, resShort == v) { resShort = v }
                        }
                    }
                    Text("Output: " + outSize().let { "${it.first}×${it.second}" } + " · " + timeText(totalMs), fontSize = 12.sp)
                    Text("Frame rate", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 10.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 6.dp)) {
                        items(listOf(0 to "Original", 24 to "24", 30 to "30", 60 to "60")) { (v, l) ->
                            Pill(l, fps == v) { fps = v }
                        }
                    }
                    Text("Quality", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 10.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 6.dp)) {
                        items(listOf("low" to "Smaller file", "medium" to "Balanced", "high" to "Best")) { (k, l) ->
                            Pill(l, quality == k) { quality = k }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
                        Text("Also save to gallery", Modifier.weight(1f))
                        Switch(toGallery, { toGallery = it })
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Share when done", Modifier.weight(1f))
                        Switch(shareAfter, { shareAfter = it })
                    }
                    TextButton(onClick = { runExport(audioOnly = true) }) { Text("Extract audio only (.m4a)") }
                }
            },
            confirmButton = { Button(onClick = { runExport(audioOnly = false) }) { Text("Export") } },
            dismissButton = { TextButton(onClick = { exportDialog = false }) { Text("Cancel") } }
        )
    }
    if (draftsDialog) {
        var draftFiles by remember(draftsDialog) {
            mutableStateOf(
                VideoFx.draftDir(ctx).listFiles { f -> f.name.endsWith(".json") }
                    ?.sortedByDescending { it.lastModified() } ?: emptyList()
            )
        }
        var draftName by remember { mutableStateOf("Draft " + java.text.SimpleDateFormat("dd MMM HH.mm", java.util.Locale.US).format(java.util.Date())) }
        AlertDialog(
            onDismissRequest = { draftsDialog = false },
            title = { Text("Drafts") },
            text = {
                Column() {
                    OutlinedTextField(draftName, { draftName = it }, label = { Text("Draft name") }, singleLine = true)
                    Button(
                        onClick = {
                            saveDraftNamed(draftName.ifBlank { "Draft" }); draftsDialog = false
                        },
                        modifier = Modifier.padding(vertical = 8.dp)
                    ) {
                        Text("Save current project")
                    }
                    if (draftFiles.isEmpty()) Text("No saved drafts yet.", fontSize = 12.sp)
                    for (f in draftFiles) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(f.nameWithoutExtension, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            TextButton(onClick = {
                                co.launch {
                                    val d = withContext(Dispatchers.IO) { VideoFx.loadDraft(f) }
                                    if (d == null || d.clips.isEmpty()) vm.say("That draft could not be opened")
                                    else {
                                        committed?.let { undoStack.add(it); redoStack.clear() }
                                        clips.clear(); clips.addAll(d.clips)
                                        overlays.clear(); overlays.addAll(d.overlays)
                                        audios.clear(); audios.addAll(d.audios)
                                        aspect = d.aspect; sel = 0; selOverlay = -1; tab = ""
                                        committed = snapshot(); committedKey = videoKey(); savedKey = committedKey
                                        vm.say("Draft opened")
                                    }
                                    draftsDialog = false
                                }
                            }) { Text("Open") }
                            TextButton(onClick = {
                                if (f.delete()) {
                                    draftFiles = draftFiles.filter { it != f }
                                    vm.say("Draft deleted")
                                } else vm.say("That draft could not be deleted")
                            }) { Text("Delete") }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { draftsDialog = false }) { Text("Close") } }
        )
    }
    if (confirmExit) {
        AlertDialog(
            onDismissRequest = { confirmExit = false },
            title = { Text("Leave without saving?") },
            text = { Text("This project has unsaved changes. Save it as a draft to keep editing later, or discard them.") },
            confirmButton = {
                Column(horizontalAlignment = Alignment.End) {
                    TextButton(onClick = {
                        saveDraftNamed("Draft " + java.text.SimpleDateFormat("dd MMM HH.mm.ss", java.util.Locale.US).format(java.util.Date()))
                        confirmExit = false; onClose()
                    }) { Text("Save draft & leave") }
                    TextButton(onClick = { confirmExit = false; onClose() }) { Text("Discard & leave") }
                    TextButton(onClick = { confirmExit = false }) { Text("Keep editing") }
                }
            }
        )
    }
    exportResult?.let { result ->
        AlertDialog(
            onDismissRequest = { exportResult = null },
            title = { Text(if (exportFailed) "Export failed" else "Export saved ✓") },
            text = { Text(result) },
            confirmButton = {
                if (exportFailed) Button(onClick = { exportResult = null; exportDialog = true }) { Text("Try again") }
                else Button(onClick = { exportResult = null; if (dirty) confirmExit = true else onClose() }) { Text("Done") }
            },
            dismissButton = { TextButton(onClick = { exportResult = null }) { Text("Keep editing") } }
        )
    }
}

@Composable
private fun VSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    EditorSlider(label, value, range, onChange = onChange)
}

@Composable
private fun ColorRow(colors: List<Int>, selected: Int, onPick: (Int) -> Unit) {
    LazyRow(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(colors) { col ->
            Box(
                Modifier.size(30.dp).clip(RoundedCornerShape(15.dp)).background(Color(col))
                    .border(if (selected == col) 3.dp else 1.dp, if (selected == col) EditorLight.Accent else EditorLight.Hairline, RoundedCornerShape(15.dp))
                    .clickable { onPick(col) }
            )
        }
    }
}

/** Timing, opacity, transform and keyframe controls shared by text and sticker overlays. */
@Composable
private fun OverlayControls(o: VOverlay, totalMs: Long, playheadMs: Long, onDelete: () -> Unit, onDuplicate: () -> Unit) {
    Text(
        "On screen ${timeText(o.startMs)} – ${timeText(o.endMs)} · drag on the preview to move, pinch to scale",
        color = EditorLight.Ink, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
    )
    if (totalMs > 0) RangeSlider(
        value = o.startMs.toFloat()..o.endMs.toFloat().coerceAtLeast(o.startMs + 200f),
        onValueChange = { r -> o.startMs = r.start.toLong(); o.endMs = r.endInclusive.toLong() },
        valueRange = 0f..maxOf(totalMs, o.endMs).toFloat(),
        modifier = Modifier.padding(horizontal = 12.dp)
    )
    VSlider("Opacity", o.opacity, 0f..1f) { o.opacity = it }
    VSlider("Scale", o.scale, 0.2f..3f) { o.scale = it }
    VSlider("Rotate", o.rotation, -180f..180f) { o.rotation = it }
    LazyRow(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        item { Pill("＋ Keyframe here") {
            o.keyframes.removeAll { abs(it.timeMs - playheadMs) < 120 }
            o.keyframes.add(VKeyframe(playheadMs, o.x, o.y, o.scale, o.opacity))
        } }
        if (o.keyframes.isNotEmpty()) item { Pill("Clear ${o.keyframes.size} keyframes") { o.keyframes.clear() } }
        item { Pill("Duplicate") { onDuplicate() } }
        item { Pill("Delete") { onDelete() } }
    }
    if (o.keyframes.isNotEmpty()) {
        Text("Keyframes: " + o.keyframes.sortedBy { it.timeMs }.joinToString { timeText(it.timeMs) },
            color = EditorLight.Muted, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 16.dp))
    }
}
