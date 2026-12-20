package com.blacklabs.linkbin.ui.media

import android.graphics.Color as AColor
import android.net.Uri
import android.text.SpannableString
import android.text.Spanned
import android.text.style.AbsoluteSizeSpan
import android.text.style.BackgroundColorSpan
import android.text.style.ForegroundColorSpan
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import com.blacklabs.linkbin.ui.common.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.SonicAudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Brightness
import androidx.media3.effect.Contrast
import androidx.media3.effect.HslAdjustment
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.OverlaySettings
import androidx.media3.effect.Presentation
import androidx.media3.effect.RgbFilter
import androidx.media3.effect.ScaleAndRotateTransformation
import androidx.media3.effect.SpeedChangeEffect
import androidx.media3.effect.TextOverlay
import androidx.media3.effect.TextureOverlay
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.media3.ui.PlayerView
import com.blacklabs.linkbin.VaultViewModel
import com.blacklabs.linkbin.data.FileEntity
import com.google.common.collect.ImmutableList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** One clip on the timeline with its own edits. */
class Clip(val path: String, val name: String, val durationMs: Long) {
    var start by mutableStateOf(0L)
    var end by mutableStateOf(durationMs)
    var speed by mutableFloatStateOf(1f)
    var mute by mutableStateOf(false)
    var rotate by mutableIntStateOf(0)
    var filter by mutableStateOf("none")
    var brightness by mutableFloatStateOf(0f)
    var contrast by mutableFloatStateOf(0f)
    var saturation by mutableFloatStateOf(0f)
    var text by mutableStateOf("")
    var textPos by mutableStateOf("bottom")
    var textColor by mutableIntStateOf(AColor.WHITE)
    var textSize by mutableIntStateOf(64)

    fun duplicate() = Clip(path, name, durationMs).also {
        it.start = start; it.end = end; it.speed = speed; it.mute = mute
        it.rotate = rotate; it.filter = filter; it.brightness = brightness
        it.contrast = contrast; it.saturation = saturation; it.text = text
        it.textPos = textPos; it.textColor = textColor; it.textSize = textSize
    }
}

private val VideoFilters = listOf("none" to "Original", "bw" to "B&W", "invert" to "Invert", "warm" to "Warm", "cool" to "Cool", "vivid" to "Vivid", "fade" to "Fade")

@OptIn(UnstableApi::class)
private fun videoEffects(c: Clip, forPreview: Boolean): List<Effect> {
    val list = ArrayList<Effect>()
    if (!forPreview && c.speed != 1f) list.add(SpeedChangeEffect(c.speed))
    if (c.rotate != 0) list.add(ScaleAndRotateTransformation.Builder().setRotationDegrees(c.rotate.toFloat()).build())
    when (c.filter) {
        "bw" -> list.add(RgbFilter.createGrayscaleFilter())
        "invert" -> list.add(RgbFilter.createInvertedFilter())
        "warm" -> list.add(HslAdjustment.Builder().adjustHue(-8f).adjustSaturation(12f).build())
        "cool" -> list.add(HslAdjustment.Builder().adjustHue(10f).adjustSaturation(-6f).build())
        "vivid" -> list.add(HslAdjustment.Builder().adjustSaturation(35f).build())
        "fade" -> { list.add(HslAdjustment.Builder().adjustSaturation(-30f).adjustLightness(6f).build()); list.add(Contrast(-0.2f)) }
    }
    if (c.brightness != 0f) list.add(Brightness(c.brightness))
    if (c.contrast != 0f) list.add(Contrast(c.contrast))
    if (c.saturation != 0f) list.add(HslAdjustment.Builder().adjustSaturation(c.saturation * 100f).build())
    if (c.text.isNotBlank()) {
        val s = SpannableString(c.text)
        s.setSpan(ForegroundColorSpan(c.textColor), 0, s.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        s.setSpan(AbsoluteSizeSpan(c.textSize), 0, s.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        s.setSpan(BackgroundColorSpan(0x66000000), 0, s.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        val y = when (c.textPos) { "top" -> 0.75f; "center" -> 0f; else -> -0.75f }
        val settings = OverlaySettings.Builder().setBackgroundFrameAnchor(0f, y).build()
        val overlay: TextureOverlay = TextOverlay.createStaticTextOverlay(s, settings)
        list.add(OverlayEffect(ImmutableList.of(overlay)))
    }
    return list
}

@OptIn(UnstableApi::class)
private fun buildItem(c: Clip): EditedMediaItem {
    val item = MediaItem.Builder().setUri(Uri.fromFile(File(c.path)))
        .setClippingConfiguration(MediaItem.ClippingConfiguration.Builder().setStartPositionMs(c.start).setEndPositionMs(c.end).build())
        .build()
    val audio = ArrayList<AudioProcessor>()
    if (c.speed != 1f && !c.mute) audio.add(SonicAudioProcessor().apply { setSpeed(c.speed); setPitch(c.speed) })
    return EditedMediaItem.Builder(item)
        .setRemoveAudio(c.mute)
        .setEffects(Effects(audio, videoEffects(c, forPreview = false)))
        .build()
}

/**
 * Video editor: several clips joined in order, each with trim, speed, mute, rotate, filters,
 * brightness / contrast / saturation and a text title. Exports a new MP4 into LinkBin.
 */
@OptIn(UnstableApi::class)
@Composable
fun VideoEditor(vm: VaultViewModel, files: List<FileEntity>, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val clips = remember { mutableStateListOf<Clip>() }
    var sel by remember { mutableIntStateOf(0) }
    var tab by remember { mutableStateOf("trim") }
    var exporting by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var aspect by remember { mutableStateOf("original") }
    var textDialog by remember { mutableStateOf(false) }
    var confirmExit by remember { mutableStateOf(false) }
    val player = remember { ExoPlayer.Builder(ctx).build() }
    val co = androidx.compose.runtime.rememberCoroutineScope()

    fun durationOf(path: String): Long = try {
        val r = android.media.MediaMetadataRetriever(); r.setDataSource(path)
        val d = r.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        r.release(); d
    } catch (e: Exception) { 0L }

    LaunchedEffect(Unit) {
        val loaded = withContext(Dispatchers.IO) { files.map { Clip(it.path, it.name, durationOf(it.path)) } }
        clips.addAll(loaded)
    }
    DisposableEffect(Unit) { onDispose { player.release() } }

    val addPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        co.launch {
            uris.forEach { u ->
                val f = vm.repo.importFile(ctx, u, null) ?: return@forEach
                val d = withContext(Dispatchers.IO) { durationOf(f.path) }
                clips.add(Clip(f.path, f.name, d))
            }
        }
    }

    val clip = clips.getOrNull(sel)
    // preview the selected clip with its trim, speed and effects
    LaunchedEffect(clip, clip?.start, clip?.end, clip?.speed, clip?.mute, clip?.rotate, clip?.filter, clip?.brightness, clip?.contrast, clip?.saturation, clip?.text, clip?.textPos, clip?.textColor, clip?.textSize) {
        val c = clip ?: return@LaunchedEffect
        delay(150)
        try { player.setVideoEffects(videoEffects(c, forPreview = true)) } catch (_: Throwable) { }
        player.setMediaItem(
            MediaItem.Builder().setUri(Uri.fromFile(File(c.path)))
                .setClippingConfiguration(MediaItem.ClippingConfiguration.Builder().setStartPositionMs(c.start).setEndPositionMs(c.end).build()).build()
        )
        player.setPlaybackSpeed(c.speed)
        player.volume = if (c.mute) 0f else 1f
        player.prepare(); player.playWhenReady = true
    }

    fun export() {
        if (clips.isEmpty()) return
        exporting = true; progress = 0f
        val out = File(ctx.cacheDir, "LinkBin video " + java.text.SimpleDateFormat("yyyy-MM-dd HH.mm.ss", java.util.Locale.US).format(java.util.Date()) + ".mp4")
        val seq = EditedMediaItemSequence(clips.map { buildItem(it) })
        val compBuilder = Composition.Builder(listOf(seq))
        if (clips.any { it.mute } && clips.any { !it.mute }) compBuilder.experimentalSetForceAudioTrack(true)
        val presentation: Effect? = when (aspect) {
            "9:16" -> Presentation.createForAspectRatio(9f / 16f, Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP)
            "16:9" -> Presentation.createForAspectRatio(16f / 9f, Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP)
            "1:1" -> Presentation.createForAspectRatio(1f, Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP)
            "4:5" -> Presentation.createForAspectRatio(4f / 5f, Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP)
            else -> if (clips.size > 1) Presentation.createForHeight(1080) else null
        }
        if (presentation != null) compBuilder.setEffects(Effects(emptyList(), listOf(presentation)))
        val transformer = Transformer.Builder(ctx)
            .setVideoMimeType(MimeTypes.VIDEO_H264)
            .setAudioMimeType(MimeTypes.AUDIO_AAC)
            .addListener(object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                    exporting = false
                    vm.addToLibrary(out, out.name, "video/mp4", files.firstOrNull()?.folderId, move = true, message = "Video saved in LinkBin")
                    onClose()
                }
                override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) {
                    exporting = false
                    vm.say("Export failed: " + (exportException.message ?: "unsupported video"))
                }
            })
            .build()
        player.pause()
        transformer.start(compBuilder.build(), out.absolutePath)
        co.launch {
            val holder = ProgressHolder()
            while (exporting) {
                if (transformer.getProgress(holder) == Transformer.PROGRESS_STATE_AVAILABLE) progress = holder.progress / 100f
                delay(250)
            }
        }
    }

    BackHandler { if (!exporting) confirmExit = true }

    Column(Modifier.fillMaxSize().background(Color(0xFF0E1013)).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().background(androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(Color(0xFF39245F), Color(0xFF101622)))).padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { confirmExit = true }, enabled = !exporting) { Text("Close", color = Color.White) }
            Text("Timeline · " + timeText(clips.sumOf { ((it.end - it.start) / it.speed).toLong() }), Modifier.weight(1f), color = Color.White, fontWeight = FontWeight.SemiBold)
            Button(onClick = { export() }, enabled = !exporting && clips.isNotEmpty()) { Text(if (exporting) "${(progress * 100).toInt()}%" else "Export") }
        }
        if (exporting) LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
        Box(Modifier.weight(1f).fillMaxWidth().background(Color.Black)) {
            AndroidView(factory = { c -> PlayerView(c).apply { this.player = player; layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT) } }, modifier = Modifier.fillMaxSize())
        }
        // timeline of clips
        LazyRow(Modifier.fillMaxWidth().background(Color(0xFF16191E)), contentPadding = PaddingValues(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(clips.size) { i ->
                val c = clips[i]
                val thumb by produceState<ImageBitmap?>(null, c.path) {
                    value = withContext(Dispatchers.IO) {
                        try { val r = android.media.MediaMetadataRetriever(); r.setDataSource(c.path); val b = r.getFrameAtTime(1_000_000); r.release(); b?.asImageBitmap() } catch (e: Exception) { null }
                    }
                }
                Column(
                    Modifier.width((72 + (c.end - c.start) / c.speed / 120).coerceIn(76f, 220f).dp).clip(RoundedCornerShape(10.dp)).border(if (i == sel) 2.dp else 0.dp, Color(0xFF67F7DF), RoundedCornerShape(10.dp))
                        .clickable { sel = i }.background(Color(0xFF22262D))
                ) {
                    Box(Modifier.fillMaxWidth().height(56.dp)) { thumb?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) } }
                    Text("${i + 1}. " + timeText(((c.end - c.start) / c.speed).toLong()), color = Color.White, fontSize = 11.sp, modifier = Modifier.padding(4.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            item {
                Box(
                    Modifier.size(96.dp, 78.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFF22262D)).clickable { addPicker.launch(arrayOf("video/*")) },
                    contentAlignment = Alignment.Center
                ) { Text("+ Add clip", color = Color.White, fontSize = 12.sp) }
            }
        }
        // tools for the selected clip
        Column(Modifier.fillMaxWidth().background(Color(0xFF16171B)).padding(vertical = 8.dp)) {
            val c = clip
            if (c != null) when (tab) {
                "trim" -> {
                    Text("Trim: ${timeText(c.start)} – ${timeText(c.end)}  (${timeText(c.end - c.start)})", color = Color.White, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 16.dp))
                    if (c.durationMs > 0) RangeSlider(
                        value = c.start.toFloat()..c.end.toFloat(),
                        onValueChange = { r -> if (r.endInclusive - r.start > 300f) { c.start = r.start.toLong(); c.end = r.endInclusive.toLong() } },
                        valueRange = 0f..c.durationMs.toFloat(), modifier = Modifier.padding(horizontal = 12.dp)
                    )
                    LazyRow(contentPadding = PaddingValues(horizontal = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item { Pill("Split here") {
                            // Media3 reports position relative to the start of the trimmed item.
                            val at = c.start + player.currentPosition
                            if (at - c.start < 300 || c.end - at < 300) vm.say("Leave at least 0.3 seconds on each side")
                            else {
                                val second = c.duplicate().also { it.start = at }
                                c.end = at
                                clips.add(sel + 1, second)
                            }
                        } }
                        item { Pill("Duplicate") { clips.add(sel + 1, c.duplicate()); sel++ } }
                        item { Pill("Reset trim") { c.start = 0; c.end = c.durationMs } }
                        item { Pill("◀ Move") { if (sel > 0) { val x = clips.removeAt(sel); clips.add(sel - 1, x); sel-- } } }
                        item { Pill("Move ▶") { if (sel < clips.size - 1) { val x = clips.removeAt(sel); clips.add(sel + 1, x); sel++ } } }
                        item { Pill("Delete") { if (clips.size > 1) { clips.removeAt(sel); sel = sel.coerceAtMost(clips.size - 1) } } }
                    }
                }
                "speed" -> {
                    Text("Speed ${c.speed}x", color = Color.White, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 16.dp))
                    LazyRow(contentPadding = PaddingValues(horizontal = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item { Pill("Apply speed to all") { clips.forEach { it.speed = c.speed } } }
                        items(listOf(0.25f, 0.5f, 0.75f, 1f, 1.5f, 2f, 3f, 4f)) { s -> Pill("${s}x", c.speed == s) { c.speed = s } }
                    }
                    Row(Modifier.padding(horizontal = 10.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Pill(if (c.mute) "🔇 Muted" else "🔊 Sound on", c.mute) { c.mute = !c.mute }
                        Pill("⟳ Rotate ${c.rotate}°") { c.rotate = (c.rotate + 90) % 360 }
                    }
                }
                "filters" -> {
                    LazyRow(contentPadding = PaddingValues(horizontal = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item { Pill("Match all clips") {
                            clips.forEach { clip ->
                                clip.filter = c.filter; clip.brightness = c.brightness
                                clip.contrast = c.contrast; clip.saturation = c.saturation
                            }
                            vm.say("Applied the look to ${clips.size} clips")
                        } }
                        items(VideoFilters) { (k, l) -> Pill(l, c.filter == k) { c.filter = k } }
                    }
                    SliderRow("Brightness", c.brightness) { c.brightness = it }
                    SliderRow("Contrast", c.contrast) { c.contrast = it }
                    SliderRow("Saturation", c.saturation) { c.saturation = it }
                }
                "text" -> {
                    Row(Modifier.padding(horizontal = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Pill(if (c.text.isBlank()) "+ Add title" else "Edit \"${c.text.take(14)}\"") { textDialog = true }
                        listOf("top" to "Top", "center" to "Middle", "bottom" to "Bottom").forEach { (k, l) -> Pill(l, c.textPos == k) { c.textPos = k } }
                    }
                    LazyRow(contentPadding = PaddingValues(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(listOf(AColor.WHITE, AColor.BLACK, 0xFFFFD600.toInt(), 0xFFE5484D.toInt(), 0xFF2E9E5B.toInt(), 0xFF1E6BD6.toInt(), 0xFFF76B15.toInt())) { col ->
                            Box(Modifier.size(30.dp).clip(RoundedCornerShape(15.dp)).background(Color(col)).border(if (c.textColor == col) 3.dp else 1.dp, cs.primary, RoundedCornerShape(15.dp)).clickable { c.textColor = col })
                        }
                        items(listOf(40, 64, 96, 128)) { sz -> Pill("${sz}px", c.textSize == sz) { c.textSize = sz } }
                    }
                }
                "canvas" -> {
                    Text("Shape of the final video", color = Color.White, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 16.dp))
                    LazyRow(contentPadding = PaddingValues(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(listOf("original" to "Original", "9:16" to "9:16 Reels/Shorts", "16:9" to "16:9 YouTube", "1:1" to "1:1 Square", "4:5" to "4:5 Post")) { (k, l) -> Pill(l, aspect == k) { aspect = k } }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                listOf("trim" to "Trim & split", "speed" to "Speed & sound", "filters" to "Filters", "text" to "Text", "canvas" to "Canvas").forEach { (k, l) ->
                    Text(
                        l, Modifier.clip(RoundedCornerShape(14.dp)).background(if (tab == k) cs.primary else Color.Transparent).clickable { tab = k }.padding(horizontal = 9.dp, vertical = 8.dp),
                        color = if (tab == k) cs.onPrimary else Color.White, fontSize = 12.sp
                    )
                }
            }
        }
    }

    if (textDialog && clip != null) {
        var t by remember { mutableStateOf(clip.text) }
        AlertDialog(
            onDismissRequest = { textDialog = false }, title = { Text("Title on this clip") },
            text = { OutlinedTextField(t, { t = it }, label = { Text("Text") }) },
            confirmButton = { TextButton(onClick = { clip.text = t; textDialog = false }) { Text("Done") } },
            dismissButton = { TextButton(onClick = { clip.text = ""; textDialog = false }) { Text("Remove") } }
        )
    }
    if (confirmExit) {
        AlertDialog(
            onDismissRequest = { confirmExit = false }, title = { Text("Leave the editor?") },
            text = { Text("Edits that were not exported will be lost.") },
            confirmButton = { TextButton(onClick = { confirmExit = false; onClose() }) { Text("Leave") } },
            dismissButton = { TextButton(onClick = { confirmExit = false }) { Text("Stay") } }
        )
    }
}

@Composable
private fun SliderRow(label: String, value: Float, onChange: (Float) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Color.White, fontSize = 12.sp, modifier = Modifier.width(80.dp))
        Slider(value, { onChange(if (kotlin.math.abs(it) < 0.03f) 0f else it) }, valueRange = -0.8f..0.8f, modifier = Modifier.weight(1f))
    }
}
