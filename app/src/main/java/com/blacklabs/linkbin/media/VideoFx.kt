package com.blacklabs.linkbin.media

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.annotation.OptIn
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.media3.common.C
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.audio.SonicAudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.Brightness
import androidx.media3.effect.Contrast
import androidx.media3.effect.HslAdjustment
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.OverlaySettings
import androidx.media3.effect.RgbAdjustment
import androidx.media3.effect.RgbFilter
import androidx.media3.effect.ScaleAndRotateTransformation
import androidx.media3.effect.SpeedChangeEffect
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import com.google.common.collect.ImmutableList
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.max

/** One clip (video or photo) on the timeline with its own edits. Times are source milliseconds. */
class VClip(val path: String, val name: String, val durationMs: Long, val isImage: Boolean = false) {
    var start by mutableStateOf(0L)
    var end by mutableStateOf(if (isImage) 3000L else durationMs)
    var speed by mutableFloatStateOf(1f)
    var volume by mutableFloatStateOf(1f)
    var mute by mutableStateOf(false)
    var fadeInMs by mutableStateOf(0L)
    var fadeOutMs by mutableStateOf(0L)
    var rotate by mutableIntStateOf(0)
    var filter by mutableStateOf("none")
    var filterIntensity by mutableFloatStateOf(1f)
    var brightness by mutableFloatStateOf(0f)
    var contrast by mutableFloatStateOf(0f)
    var saturation by mutableFloatStateOf(0f)
    var exposure by mutableFloatStateOf(0f)
    var temperature by mutableFloatStateOf(0f)
    var vignette by mutableFloatStateOf(0f)
    var fade by mutableFloatStateOf(0f)
    /** Transition entering this clip: none, fade, slide, zoom, blur. */
    var transition by mutableStateOf("none")
    var transitionMs by mutableStateOf(500L)

    val outMs: Long get() = if (isImage) (end - start).coerceAtLeast(100) else ((end - start) / speed).toLong().coerceAtLeast(100)

    fun duplicate() = VClip(path, name, durationMs, isImage).also { it.copyFrom(this) }

    fun copyFrom(o: VClip) {
        start = o.start; end = o.end; speed = o.speed; volume = o.volume; mute = o.mute
        fadeInMs = o.fadeInMs; fadeOutMs = o.fadeOutMs; rotate = o.rotate; filter = o.filter
        filterIntensity = o.filterIntensity; brightness = o.brightness; contrast = o.contrast
        saturation = o.saturation; exposure = o.exposure; temperature = o.temperature
        vignette = o.vignette; fade = o.fade; transition = o.transition; transitionMs = o.transitionMs
    }
}

class VKeyframe(var timeMs: Long, var x: Float, var y: Float, var scale: Float, var opacity: Float)

/** A text or sticker overlay on the timeline. Position is the centre, as 0..1 fractions. */
class VOverlay(val kind: String) {   // text, sticker (emoji/icon/image)
    var text by mutableStateOf("")
    var emoji by mutableStateOf("")
    var iconKey by mutableStateOf("")
    var imagePath by mutableStateOf("")
    var x by mutableFloatStateOf(0.5f)
    var y by mutableFloatStateOf(0.8f)
    var scale by mutableFloatStateOf(1f)
    var rotation by mutableFloatStateOf(0f)
    var opacity by mutableFloatStateOf(1f)
    var startMs by mutableStateOf(0L)
    var endMs by mutableStateOf(3000L)
    var color by mutableIntStateOf(0xFFFFFFFF.toInt())
    var fontKey by mutableStateOf("sans-bold")
    var textSize by mutableIntStateOf(72)          // px on a 1080-wide reference canvas
    var strokeColor by mutableIntStateOf(0)
    var strokeWidth by mutableFloatStateOf(0f)
    var bgColor by mutableIntStateOf(0x66000000)
    var shadow by mutableStateOf(true)
    val keyframes: SnapshotStateList<VKeyframe> = mutableStateListOf()

    /** Interpolated (x, y, scale, opacity) at a timeline time, honouring keyframes. */
    fun at(timeMs: Long): FloatArray {
        if (keyframes.isEmpty()) return floatArrayOf(x, y, scale, opacity)
        val ks = keyframes.sortedBy { it.timeMs }
        if (timeMs <= ks.first().timeMs) return ks.first().let { floatArrayOf(it.x, it.y, it.scale, it.opacity) }
        if (timeMs >= ks.last().timeMs) return ks.last().let { floatArrayOf(it.x, it.y, it.scale, it.opacity) }
        for (i in 0 until ks.size - 1) {
            val a = ks[i]; val b = ks[i + 1]
            if (timeMs in a.timeMs..b.timeMs) {
                val t = if (b.timeMs == a.timeMs) 0f else (timeMs - a.timeMs).toFloat() / (b.timeMs - a.timeMs)
                return floatArrayOf(
                    a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t,
                    a.scale + (b.scale - a.scale) * t, a.opacity + (b.opacity - a.opacity) * t
                )
            }
        }
        return floatArrayOf(x, y, scale, opacity)
    }
}

/** A music or voiceover track under the timeline. */
class VAudio(val path: String, val name: String, val durationMs: Long, val kind: String) {  // music, voice
    var volume by mutableFloatStateOf(if (kind == "music") 0.7f else 1f)
    var mute by mutableStateOf(false)
    var fadeInMs by mutableStateOf(0L)
    var fadeOutMs by mutableStateOf(0L)
    var offsetMs by mutableStateOf(0L)     // where it starts on the timeline
    var trimStartMs by mutableStateOf(0L)
    var loop by mutableStateOf(false)
}

val VideoFilterNames = listOf(
    "none" to "Original", "bw" to "B&W", "invert" to "Invert", "warm" to "Warm", "cool" to "Cool",
    "vivid" to "Vivid", "fade" to "Fade", "noir" to "Noir", "golden" to "Golden", "pastel" to "Pastel", "night" to "Night"
)

fun typefaceFor(key: String): Typeface = when (key) {
    "sans-bold" -> Typeface.create("sans-serif", Typeface.BOLD)
    "sans-light" -> Typeface.create("sans-serif-light", Typeface.NORMAL)
    "condensed" -> Typeface.create("sans-serif-condensed", Typeface.BOLD)
    "serif" -> Typeface.create("serif", Typeface.NORMAL)
    "serif-bold" -> Typeface.create("serif", Typeface.BOLD)
    "mono" -> Typeface.create("monospace", Typeface.NORMAL)
    "cursive" -> Typeface.create("cursive", Typeface.NORMAL)
    else -> Typeface.create("sans-serif", Typeface.NORMAL)
}

val FontChoices = listOf(
    "sans" to "Sans", "sans-bold" to "Bold", "sans-light" to "Light", "condensed" to "Condensed",
    "serif" to "Serif", "serif-bold" to "Serif Bold", "mono" to "Mono", "cursive" to "Cursive"
)

object VideoFx {

    fun durationOf(path: String): Long = try {
        val r = MediaMetadataRetriever(); r.setDataSource(path)
        val d = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        r.release(); d
    } catch (e: Exception) { 0L }

    fun videoSize(path: String): Pair<Int, Int> = try {
        val r = MediaMetadataRetriever(); r.setDataSource(path)
        val w = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
        val h = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
        val rot = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
        r.release(); if (rot == 90 || rot == 270) h to w else w to h
    } catch (e: Exception) { 0 to 0 }

    /** Per-clip video effects. Preview omits the speed effect (player speed handles it). */
    @OptIn(UnstableApi::class)
    fun clipEffects(c: VClip, forPreview: Boolean): List<Effect> {
        val list = ArrayList<Effect>()
        if (!forPreview && !c.isImage && c.speed != 1f) list.add(SpeedChangeEffect(c.speed))
        if (c.rotate != 0) list.add(ScaleAndRotateTransformation.Builder().setRotationDegrees(c.rotate.toFloat()).build())
        val k = c.filterIntensity.coerceIn(0f, 1f)
        when (c.filter) {
            // Grayscale/invert are all-or-nothing in Media3; intensity applies to the parametric looks.
            "bw" -> if (k > 0.02f) list.add(RgbFilter.createGrayscaleFilter())
            "invert" -> if (k > 0.02f) list.add(RgbFilter.createInvertedFilter())
            "warm" -> list.add(HslAdjustment.Builder().adjustHue(-8f * k).adjustSaturation(12f * k).build())
            "cool" -> list.add(HslAdjustment.Builder().adjustHue(10f * k).adjustSaturation(-6f * k).build())
            "vivid" -> list.add(HslAdjustment.Builder().adjustSaturation(35f * k).build())
            "fade" -> { list.add(HslAdjustment.Builder().adjustSaturation(-30f * k).adjustLightness(6f * k).build()); list.add(Contrast(-0.2f * k)) }
            "noir" -> { list.add(RgbFilter.createGrayscaleFilter()); list.add(Contrast(0.35f * k)) }
            "golden" -> list.add(RgbAdjustment.Builder().setRedScale(1f + 0.12f * k).setBlueScale(1f - 0.20f * k).build())
            "pastel" -> { list.add(HslAdjustment.Builder().adjustSaturation(-35f * k).adjustLightness(8f * k).build()); list.add(Contrast(-0.15f * k)) }
            "night" -> list.add(RgbAdjustment.Builder().setRedScale(1f - 0.25f * k).setGreenScale(1f - 0.15f * k).setBlueScale(1f + 0.15f * k).build())
        }
        if (c.brightness != 0f) list.add(Brightness(c.brightness.coerceIn(-1f, 1f)))
        if (c.contrast != 0f) list.add(Contrast(c.contrast.coerceIn(-1f, 1f)))
        if (c.saturation != 0f) list.add(HslAdjustment.Builder().adjustSaturation(c.saturation * 100f).build())
        if (c.exposure != 0f || c.temperature != 0f || c.fade > 0f) {
            val gain = Math.pow(2.0, c.exposure.toDouble()).toFloat() * (1f - 0.2f * c.fade)
            list.add(
                RgbAdjustment.Builder()
                    .setRedScale(gain * (1f + 0.12f * c.temperature))
                    .setGreenScale(gain)
                    .setBlueScale(gain * (1f - 0.12f * c.temperature))
                    .build()
            )
            if (c.fade > 0f) list.add(Brightness(0.12f * c.fade))
        }
        return list
    }

    @OptIn(UnstableApi::class)
    fun buildItem(c: VClip, frameRate: Int, removeVideo: Boolean = false): EditedMediaItem {
        val item = MediaItem.Builder().setUri(Uri.fromFile(File(c.path)))
            .apply {
                if (!c.isImage) setClippingConfiguration(
                    MediaItem.ClippingConfiguration.Builder().setStartPositionMs(c.start).setEndPositionMs(c.end).build()
                )
            }.build()
        val audio = ArrayList<AudioProcessor>()
        if (!c.isImage && !c.mute) {
            if (c.speed != 1f) audio.add(SonicAudioProcessor().apply { setSpeed(c.speed); setPitch(c.speed) })
            if (c.volume != 1f || c.fadeInMs > 0 || c.fadeOutMs > 0)
                audio.add(GainAudioProcessor(c.volume, c.fadeInMs, c.fadeOutMs, c.outMs))
        }
        return EditedMediaItem.Builder(item)
            .setRemoveAudio(c.mute || c.isImage)
            .setRemoveVideo(removeVideo)
            .apply {
                if (c.isImage) { setDurationUs(c.outMs * 1000); setFrameRate(frameRate) }
                else if (frameRate > 0) setFrameRate(frameRate)
            }
            .setEffects(Effects(audio, clipEffects(c, forPreview = false)))
            .build()
    }

    /** Items for a music/voice track, trimmed (and optionally looped) to fill its timeline window. */
    @OptIn(UnstableApi::class)
    fun audioItems(a: VAudio, totalMs: Long): List<EditedMediaItem> {
        if (a.mute || a.durationMs <= 0) return emptyList()
        val window = (totalMs - a.offsetMs).coerceAtLeast(0)
        if (window <= 0) return emptyList()
        val out = ArrayList<EditedMediaItem>()
        // A silent lead-in keeps the track at its timeline offset inside its sequence.
        if (a.offsetMs > 0) {
            val silence = MediaItem.Builder().setUri(Uri.fromFile(File(a.path)))
                .setClippingConfiguration(MediaItem.ClippingConfiguration.Builder().setStartPositionMs(0).setEndPositionMs(minOf(a.offsetMs, a.durationMs)).build()).build()
            out.add(EditedMediaItem.Builder(silence).setRemoveVideo(true)
                .setEffects(Effects(listOf(GainAudioProcessor(0f, 0, 0, a.offsetMs)), emptyList())).build())
            if (a.offsetMs > a.durationMs) return out   // offset past the file: nothing audible to add
        }
        var remaining = window
        var first = true
        while (remaining > 0) {
            val from = if (first) a.trimStartMs else 0L
            val avail = (a.durationMs - from).coerceAtLeast(0)
            if (avail <= 0) break
            val take = minOf(avail, remaining)
            val item = MediaItem.Builder().setUri(Uri.fromFile(File(a.path)))
                .setClippingConfiguration(MediaItem.ClippingConfiguration.Builder().setStartPositionMs(from).setEndPositionMs(from + take).build()).build()
            val fadeIn = if (first) a.fadeInMs else 0L
            val fadeOut = if (!a.loop || take >= remaining) a.fadeOutMs else 0L
            out.add(EditedMediaItem.Builder(item).setRemoveVideo(true)
                .setEffects(Effects(listOf(GainAudioProcessor(a.volume, fadeIn, fadeOut, take)), emptyList())).build())
            remaining -= take; first = false
            if (!a.loop) break
        }
        return out
    }

    /** Renders styled text (font, stroke, background, shadow, rotation) to a bitmap for overlaying. */
    fun renderTextBitmap(o: VOverlay): Bitmap {
        val lines = o.text.ifBlank { " " }.split('\n')
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = typefaceFor(o.fontKey); textSize = o.textSize.toFloat(); color = o.color
            if (o.shadow) setShadowLayer(6f, 2f, 3f, 0xAA000000.toInt())
        }
        val pad = (o.textSize * 0.35f).toInt().coerceAtLeast(12)
        val w = (lines.maxOf { paint.measureText(it) }).toInt() + pad * 2
        val lineH = (o.textSize * 1.25f).toInt()
        val h = lineH * lines.size + pad
        val base = Bitmap.createBitmap(max(2, w), max(2, h), Bitmap.Config.ARGB_8888)
        val c = Canvas(base)
        if (o.bgColor != 0) {
            val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = o.bgColor }
            c.drawRoundRect(0f, 0f, w.toFloat(), h.toFloat(), 18f, 18f, bg)
        }
        lines.forEachIndexed { i, line ->
            val x = (w - paint.measureText(line)) / 2f
            val y = pad / 2f + o.textSize * 0.9f + i * lineH
            if (o.strokeWidth > 0f && o.strokeColor != 0) {
                val sp = Paint(paint).apply {
                    style = Paint.Style.STROKE; strokeWidth = o.strokeWidth; color = o.strokeColor; clearShadowLayer()
                }
                c.drawText(line, x, y, sp)
            }
            c.drawText(line, x, y, paint)
        }
        return rotateBitmap(base, o.rotation)
    }

    fun rotateBitmap(src: Bitmap, degrees: Float): Bitmap {
        if (abs(degrees % 360f) < 0.01f) return src
        val m = android.graphics.Matrix().apply { postRotate(degrees) }
        val out = Bitmap.createBitmap(src, 0, 0, src.width, src.height, m, true)
        if (out !== src) src.recycle()
        return out
    }

    /** Bitmap for a sticker overlay: picked image, bundled icon, or emoji. Null when unavailable. */
    fun renderStickerBitmap(ctx: Context, o: VOverlay): Bitmap? {
        val raw: Bitmap? = when {
            o.imagePath.isNotEmpty() -> try {
                val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
                BitmapFactory.decodeFile(o.imagePath, opts)
            } catch (e: Exception) { null }
            o.iconKey.isNotEmpty() -> try {
                ctx.assets.open("icons/${o.iconKey}.webp").use { BitmapFactory.decodeStream(it) }
            } catch (e: Exception) { null }
            o.emoji.isNotEmpty() -> {
                val size = 384
                val b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = size * 0.78f; textAlign = Paint.Align.CENTER }
                Canvas(b).drawText(o.emoji, size / 2f, size * 0.82f, p)
                b
            }
            else -> null
        }
        if (raw == null) return null
        val scaled = ImageOps.scaled(raw, 640)
        if (scaled !== raw) raw.recycle()
        return rotateBitmap(scaled, o.rotation)
    }

    fun vignetteBitmap(amount: Float): Bitmap {
        val size = 512
        val b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(size / 2f, size / 2f, size * 0.72f,
                intArrayOf(0x00000000, 0x00000000, ((amount.coerceIn(0f, 1f) * 235).toInt() shl 24)),
                floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
        }
        Canvas(b).drawRect(0f, 0f, size.toFloat(), size.toFloat(), p)
        return b
    }

    fun solidBitmap(color: Int): Bitmap {
        val b = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
        Canvas(b).drawColor(color)
        return b
    }

    /**
     * Composition-level overlay effect: text/stickers with timing + keyframes, per-clip vignette,
     * and fade transitions (slide/zoom/blur transitions export as a fade; preview shows the motion).
     * [outAspect] is output width/height, used to size overlays in frame fractions.
     */
    @OptIn(UnstableApi::class)
    fun compositionOverlays(
        ctx: Context, clips: List<VClip>, overlays: List<VOverlay>, outAspect: Float
    ): OverlayEffect? {
        val list = ArrayList<TimedBitmapOverlay>()
        val starts = LongArray(clips.size)
        var acc = 0L
        clips.forEachIndexed { i, c -> starts[i] = acc; acc += c.outMs }
        // text + stickers
        for (o in overlays) {
            val bmp = if (o.kind == "text") renderTextBitmap(o) else renderStickerBitmap(ctx, o) ?: continue
            val baseWidthFraction = if (o.kind == "text") bmp.width / 1080f else 0.38f
            list.add(TimedBitmapOverlay(bmp, o.startMs * 1000, o.endMs * 1000) { timeUs ->
                val v = o.at(timeUs / 1000)
                val wf = (baseWidthFraction * v[2]).coerceIn(0.02f, 2f)
                val hf = wf * (bmp.height.toFloat() / bmp.width) * outAspect
                OverlaySettings.Builder()
                    .setBackgroundFrameAnchor(v[0] * 2f - 1f, 1f - v[1] * 2f)
                    .setOverlayFrameAnchor(0f, 0f)
                    .setScale(wf, hf)
                    .setAlphaScale(v[3].coerceIn(0f, 1f))
                    .build()
            })
        }
        // vignette windows
        clips.forEachIndexed { i, c ->
            if (c.vignette > 0.01f) {
                val bmp = vignetteBitmap(c.vignette)
                list.add(TimedBitmapOverlay(bmp, starts[i] * 1000, (starts[i] + c.outMs) * 1000) {
                    OverlaySettings.Builder().setBackgroundFrameAnchor(0f, 0f).setOverlayFrameAnchor(0f, 0f)
                        .setScale(1f, 1f).setAlphaScale(1f).build()
                })
            }
        }
        // transitions: black fade at each boundary that asks for one
        val black = solidBitmap(0xFF000000.toInt())
        clips.forEachIndexed { i, c ->
            if (i == 0 || c.transition == "none") return@forEachIndexed
            val boundary = starts[i]
            val half = (c.transitionMs / 2).coerceAtLeast(50)
            list.add(TimedBitmapOverlay(black, (boundary - half) * 1000, (boundary + half) * 1000) { timeUs ->
                val t = timeUs / 1000
                val alpha = if (t <= boundary) 1f - (boundary - t).toFloat() / half else 1f - (t - boundary).toFloat() / half
                OverlaySettings.Builder().setBackgroundFrameAnchor(0f, 0f).setOverlayFrameAnchor(0f, 0f)
                    .setScale(1f, 1f).setAlphaScale(alpha.coerceIn(0f, 1f)).build()
            })
        }
        if (list.isEmpty()) return null
        return OverlayEffect(ImmutableList.copyOf(list))
    }

    /** Copies an exported file into the device gallery (Movies/LinkBin or Pictures/LinkBin). */
    fun saveToGallery(ctx: Context, file: File, mime: String): Boolean { return try {
        val isVideo = mime.startsWith("video")
        if (Build.VERSION.SDK_INT >= 29) {
            val collection = if (isVideo) MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                else MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, file.name)
                put(MediaStore.MediaColumns.MIME_TYPE, mime)
                put(MediaStore.MediaColumns.RELATIVE_PATH, (if (isVideo) Environment.DIRECTORY_MOVIES else Environment.DIRECTORY_PICTURES) + "/LinkBin")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val uri = ctx.contentResolver.insert(collection, values) ?: return false
            ctx.contentResolver.openOutputStream(uri)?.use { out -> file.inputStream().use { it.copyTo(out) } }
            values.clear(); values.put(MediaStore.MediaColumns.IS_PENDING, 0)
            ctx.contentResolver.update(uri, values, null, null)
            true
        } else {
            @Suppress("DEPRECATION")
            val dir = File(Environment.getExternalStoragePublicDirectory(if (isVideo) Environment.DIRECTORY_MOVIES else Environment.DIRECTORY_PICTURES), "LinkBin")
            dir.mkdirs()
            val dest = File(dir, file.name)
            file.copyTo(dest, overwrite = true)
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DATA, dest.absolutePath)
                put(MediaStore.MediaColumns.DISPLAY_NAME, dest.name)
                put(MediaStore.MediaColumns.MIME_TYPE, mime)
            }
            ctx.contentResolver.insert(if (isVideo) MediaStore.Video.Media.EXTERNAL_CONTENT_URI else MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            true
        }
    } catch (e: Exception) { false }
    }

    // ---- drafts (project JSON in filesDir/video_drafts) ----

    fun draftDir(ctx: Context): File = File(ctx.filesDir, "video_drafts").apply { mkdirs() }

    fun saveDraft(ctx: Context, name: String, clips: List<VClip>, overlays: List<VOverlay>, audios: List<VAudio>, aspect: String): File {
        val root = JSONObject()
        root.put("name", name); root.put("aspect", aspect); root.put("savedAt", System.currentTimeMillis())
        root.put("clips", JSONArray().apply {
            clips.forEach { c -> put(JSONObject().apply {
                put("path", c.path); put("name", c.name); put("durationMs", c.durationMs); put("isImage", c.isImage)
                put("start", c.start); put("end", c.end); put("speed", c.speed.toDouble()); put("volume", c.volume.toDouble())
                put("mute", c.mute); put("fadeInMs", c.fadeInMs); put("fadeOutMs", c.fadeOutMs); put("rotate", c.rotate)
                put("filter", c.filter); put("filterIntensity", c.filterIntensity.toDouble())
                put("brightness", c.brightness.toDouble()); put("contrast", c.contrast.toDouble())
                put("saturation", c.saturation.toDouble()); put("exposure", c.exposure.toDouble())
                put("temperature", c.temperature.toDouble()); put("vignette", c.vignette.toDouble()); put("fade", c.fade.toDouble())
                put("transition", c.transition); put("transitionMs", c.transitionMs)
            }) }
        })
        root.put("overlays", JSONArray().apply {
            overlays.forEach { o -> put(JSONObject().apply {
                put("kind", o.kind); put("text", o.text); put("emoji", o.emoji); put("iconKey", o.iconKey); put("imagePath", o.imagePath)
                put("x", o.x.toDouble()); put("y", o.y.toDouble()); put("scale", o.scale.toDouble()); put("rotation", o.rotation.toDouble())
                put("opacity", o.opacity.toDouble()); put("startMs", o.startMs); put("endMs", o.endMs); put("color", o.color)
                put("fontKey", o.fontKey); put("textSize", o.textSize); put("strokeColor", o.strokeColor)
                put("strokeWidth", o.strokeWidth.toDouble()); put("bgColor", o.bgColor); put("shadow", o.shadow)
                put("keyframes", JSONArray().apply { o.keyframes.forEach { k -> put(JSONObject().apply {
                    put("t", k.timeMs); put("x", k.x.toDouble()); put("y", k.y.toDouble()); put("s", k.scale.toDouble()); put("o", k.opacity.toDouble())
                }) } })
            }) }
        })
        root.put("audios", JSONArray().apply {
            audios.forEach { a -> put(JSONObject().apply {
                put("path", a.path); put("name", a.name); put("durationMs", a.durationMs); put("kind", a.kind)
                put("volume", a.volume.toDouble()); put("mute", a.mute); put("fadeInMs", a.fadeInMs); put("fadeOutMs", a.fadeOutMs)
                put("offsetMs", a.offsetMs); put("trimStartMs", a.trimStartMs); put("loop", a.loop)
            }) }
        })
        val f = File(draftDir(ctx), name.replace(Regex("[^A-Za-z0-9 _-]"), "_") + ".json")
        f.writeText(root.toString())
        return f
    }

    data class Draft(val name: String, val aspect: String, val clips: List<VClip>, val overlays: List<VOverlay>, val audios: List<VAudio>)

    fun loadDraft(file: File): Draft? = try {
        val root = JSONObject(file.readText())
        val clips = ArrayList<VClip>()
        val ca = root.optJSONArray("clips") ?: JSONArray()
        for (i in 0 until ca.length()) {
            val j = ca.getJSONObject(i)
            val c = VClip(j.optString("path"), j.optString("name"), j.optLong("durationMs"), j.optBoolean("isImage"))
            c.start = j.optLong("start"); c.end = j.optLong("end"); c.speed = j.optDouble("speed", 1.0).toFloat()
            c.volume = j.optDouble("volume", 1.0).toFloat(); c.mute = j.optBoolean("mute")
            c.fadeInMs = j.optLong("fadeInMs"); c.fadeOutMs = j.optLong("fadeOutMs"); c.rotate = j.optInt("rotate")
            c.filter = j.optString("filter", "none"); c.filterIntensity = j.optDouble("filterIntensity", 1.0).toFloat()
            c.brightness = j.optDouble("brightness").toFloat(); c.contrast = j.optDouble("contrast").toFloat()
            c.saturation = j.optDouble("saturation").toFloat(); c.exposure = j.optDouble("exposure").toFloat()
            c.temperature = j.optDouble("temperature").toFloat(); c.vignette = j.optDouble("vignette").toFloat()
            c.fade = j.optDouble("fade").toFloat(); c.transition = j.optString("transition", "none")
            c.transitionMs = j.optLong("transitionMs", 500)
            if (File(c.path).exists()) clips.add(c)
        }
        val overlays = ArrayList<VOverlay>()
        val oa = root.optJSONArray("overlays") ?: JSONArray()
        for (i in 0 until oa.length()) {
            val j = oa.getJSONObject(i)
            val o = VOverlay(j.optString("kind", "text"))
            o.text = j.optString("text"); o.emoji = j.optString("emoji"); o.iconKey = j.optString("iconKey"); o.imagePath = j.optString("imagePath")
            o.x = j.optDouble("x", 0.5).toFloat(); o.y = j.optDouble("y", 0.8).toFloat()
            o.scale = j.optDouble("scale", 1.0).toFloat(); o.rotation = j.optDouble("rotation").toFloat()
            o.opacity = j.optDouble("opacity", 1.0).toFloat(); o.startMs = j.optLong("startMs"); o.endMs = j.optLong("endMs", 3000)
            o.color = j.optInt("color", 0xFFFFFFFF.toInt()); o.fontKey = j.optString("fontKey", "sans-bold")
            o.textSize = j.optInt("textSize", 72); o.strokeColor = j.optInt("strokeColor")
            o.strokeWidth = j.optDouble("strokeWidth").toFloat(); o.bgColor = j.optInt("bgColor", 0x66000000)
            o.shadow = j.optBoolean("shadow", true)
            val ka = j.optJSONArray("keyframes") ?: JSONArray()
            for (n in 0 until ka.length()) {
                val kj = ka.getJSONObject(n)
                o.keyframes.add(VKeyframe(kj.optLong("t"), kj.optDouble("x", 0.5).toFloat(), kj.optDouble("y", 0.8).toFloat(),
                    kj.optDouble("s", 1.0).toFloat(), kj.optDouble("o", 1.0).toFloat()))
            }
            overlays.add(o)
        }
        val audios = ArrayList<VAudio>()
        val aa = root.optJSONArray("audios") ?: JSONArray()
        for (i in 0 until aa.length()) {
            val j = aa.getJSONObject(i)
            val a = VAudio(j.optString("path"), j.optString("name"), j.optLong("durationMs"), j.optString("kind", "music"))
            a.volume = j.optDouble("volume", 0.7).toFloat(); a.mute = j.optBoolean("mute")
            a.fadeInMs = j.optLong("fadeInMs"); a.fadeOutMs = j.optLong("fadeOutMs")
            a.offsetMs = j.optLong("offsetMs"); a.trimStartMs = j.optLong("trimStartMs"); a.loop = j.optBoolean("loop")
            if (File(a.path).exists()) audios.add(a)
        }
        Draft(root.optString("name", file.nameWithoutExtension), root.optString("aspect", "original"), clips, overlays, audios)
    } catch (e: Exception) { null }
}

/** Bitmap overlay visible only inside a time window, with settings computed per frame (keyframes, fades). */
@OptIn(UnstableApi::class)
class TimedBitmapOverlay(
    private val bitmap: Bitmap,
    private val startUs: Long,
    private val endUs: Long,
    private val settingsAt: (Long) -> OverlaySettings
) : BitmapOverlay() {
    override fun getBitmap(presentationTimeUs: Long): Bitmap =
        if (presentationTimeUs in startUs..endUs) bitmap else TRANSPARENT

    override fun getOverlaySettings(presentationTimeUs: Long): OverlaySettings =
        if (presentationTimeUs in startUs..endUs) settingsAt(presentationTimeUs)
        else OverlaySettings.Builder().setAlphaScale(0f).build()

    companion object {
        private val TRANSPARENT: Bitmap = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888)
    }
}

/** Volume + fade in/out for one audio item, applied to 16-bit PCM in the export pipeline. */
@OptIn(UnstableApi::class)
class GainAudioProcessor(
    private val volume: Float,
    private val fadeInMs: Long,
    private val fadeOutMs: Long,
    private val totalMs: Long
) : BaseAudioProcessor() {
    private var sampleRate = 0
    private var channels = 0
    private var framesDone = 0L

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        sampleRate = inputAudioFormat.sampleRate
        channels = inputAudioFormat.channelCount
        return if (inputAudioFormat.encoding == C.ENCODING_PCM_16BIT) inputAudioFormat else AudioProcessor.AudioFormat.NOT_SET
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        val out = replaceOutputBuffer(remaining)
        out.order(ByteOrder.nativeOrder())
        inputBuffer.order(ByteOrder.nativeOrder())
        val frameBytes = 2 * max(1, channels)
        var offset = 0
        while (offset + 1 < remaining) {
            val frame = framesDone + offset / frameBytes
            val timeMs = if (sampleRate > 0) frame * 1000 / sampleRate else 0L
            var gain = volume
            if (fadeInMs > 0 && timeMs < fadeInMs) gain *= timeMs.toFloat() / fadeInMs
            if (fadeOutMs > 0 && totalMs > 0 && timeMs > totalMs - fadeOutMs)
                gain *= ((totalMs - timeMs).toFloat() / fadeOutMs).coerceIn(0f, 1f)
            val sample = inputBuffer.getShort(inputBuffer.position() + offset)
            out.putShort((sample * gain).toInt().coerceIn(-32768, 32767).toShort())
            offset += 2
        }
        framesDone += remaining / frameBytes
        inputBuffer.position(inputBuffer.position() + remaining)
        // BaseAudioProcessor flips the output buffer after onQueueInput returns.
    }

    override fun onFlush() { framesDone = 0 }
    override fun onReset() { framesDone = 0; sampleRate = 0; channels = 0 }
}
