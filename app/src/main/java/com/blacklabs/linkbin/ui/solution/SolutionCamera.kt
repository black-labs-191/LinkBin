package com.blacklabs.linkbin.ui.solution

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas as AndroidCanvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.ImageFormat
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.SurfaceTexture
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.media.ImageReader
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.provider.MediaStore
import android.view.Surface
import android.view.TextureView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

@Composable
internal fun CameraToolScreen(tool: SolutionTool, onBack: () -> Unit) {
    when (tool.id) {
        "ascii_cam" -> AsciiCamTool(tool, onBack)
        "gps_cam" -> GpsCamTool(tool, onBack)
        "magnifier" -> MagnifierTool(tool, onBack)
        "mirror" -> MirrorTool(tool, onBack)
        "photo_color_picker" -> PhotoColorTool(tool, onBack)
        "document_scanner" -> DocScannerTool(tool, onBack)
        "image_compressor" -> CompressorTool(tool, onBack)
        "heart_rate" -> HeartRateTool(tool, onBack)
        "image_to_pdf" -> ImageToPdfTool(tool, onBack)
        else -> ToolScaffold(tool, onBack) { NoteText("Unavailable.") }
    }
}

internal fun saveBitmapToGallery(ctx: Context, bmp: Bitmap, namePrefix: String, jpeg: Boolean = false) {
    runCatching {
        val name = "$namePrefix-${SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())}"
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, name + if (jpeg) ".jpg" else ".png")
            put(MediaStore.Images.Media.MIME_TYPE, if (jpeg) "image/jpeg" else "image/png")
            if (Build.VERSION.SDK_INT >= 29) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/LinkSolution")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }
        val uri = ctx.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: error("no uri")
        ctx.contentResolver.openOutputStream(uri)?.use { out ->
            bmp.compress(if (jpeg) Bitmap.CompressFormat.JPEG else Bitmap.CompressFormat.PNG, 92, out)
        }
        if (Build.VERSION.SDK_INT >= 29) {
            values.clear(); values.put(MediaStore.Images.Media.IS_PENDING, 0)
            ctx.contentResolver.update(uri, values, null, null)
        }
        ctx.toast("Saved to Pictures/LinkSolution")
    }.onFailure { ctx.toast("Could not save: ${it.message}") }
}

internal fun loadBitmap(ctx: Context, uri: Uri, maxDim: Int = 1600): Bitmap? = runCatching {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    var sample = 1
    while (max(bounds.outWidth, bounds.outHeight) / sample > maxDim) sample *= 2
    val opts = BitmapFactory.Options().apply { inSampleSize = sample }
    ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
}.getOrNull()

// ---------- Camera2 preview (no CameraX in this project) ----------
internal class CamController(
    private val ctx: Context,
    private val front: Boolean,
    var onFrameMean: ((Float) -> Unit)? = null
) {
    private var thread: HandlerThread? = null
    private var handler: Handler? = null
    private var device: CameraDevice? = null
    private var session: CameraCaptureSession? = null
    private var reader: ImageReader? = null
    private var previewSurface: Surface? = null
    private var sensorRect: Rect? = null
    var torch: Boolean = false
    var zoom: Float = 1f

    fun start(textureView: TextureView) {
        thread = HandlerThread("linksolution-cam").apply { start() }
        handler = Handler(thread!!.looper)
        if (textureView.isAvailable) open(textureView)
        else textureView.surfaceTextureListener = object : TextureView.SurfaceTextureListener {
            override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) = open(textureView)
            override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) {}
            override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean { stop(); return true }
            override fun onSurfaceTextureUpdated(st: SurfaceTexture) {}
        }
    }

    private fun open(textureView: TextureView) {
        val cm = ctx.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val wantFacing = if (front) CameraCharacteristics.LENS_FACING_FRONT
        else CameraCharacteristics.LENS_FACING_BACK
        val id = runCatching {
            cm.cameraIdList.firstOrNull {
                cm.getCameraCharacteristics(it).get(CameraCharacteristics.LENS_FACING) == wantFacing
            } ?: cm.cameraIdList.firstOrNull()
        }.getOrNull() ?: return
        val chars = cm.getCameraCharacteristics(id)
        sensorRect = chars.get(CameraCharacteristics.SENSOR_INFO_ACTIVE_ARRAY_SIZE)
        textureView.surfaceTexture?.setDefaultBufferSize(1280, 960)
        previewSurface = Surface(textureView.surfaceTexture)
        if (onFrameMean != null) {
            reader = ImageReader.newInstance(320, 240, ImageFormat.YUV_420_888, 2)
            reader?.setOnImageAvailableListener({ r ->
                val img = r.acquireLatestImage() ?: return@setOnImageAvailableListener
                runCatching {
                    val plane = img.planes[0]
                    val buf = plane.buffer
                    val rowStride = plane.rowStride
                    var sum = 0L; var count = 0
                    val y0 = img.height / 3; val y1 = img.height * 2 / 3
                    val x0 = img.width / 3; val x1 = img.width * 2 / 3
                    var y = y0
                    while (y < y1) {
                        var x = x0
                        while (x < x1) {
                            sum += buf.get(y * rowStride + x).toInt() and 0xFF; count++; x += 4
                        }
                        y += 4
                    }
                    if (count > 0) onFrameMean?.invoke(sum.toFloat() / count)
                }
                img.close()
            }, handler)
        }
        runCatching {
            cm.openCamera(id, object : CameraDevice.StateCallback() {
                override fun onOpened(cam: CameraDevice) { device = cam; createSession() }
                override fun onDisconnected(cam: CameraDevice) { cam.close() }
                override fun onError(cam: CameraDevice, error: Int) { cam.close() }
            }, handler)
        }
    }

    private fun createSession() {
        val cam = device ?: return
        val surfaces = mutableListOf<Surface>()
        previewSurface?.let { surfaces.add(it) }
        reader?.surface?.let { surfaces.add(it) }
        runCatching {
            @Suppress("DEPRECATION")
            cam.createCaptureSession(surfaces, object : CameraCaptureSession.StateCallback() {
                override fun onConfigured(s: CameraCaptureSession) { session = s; applySettings() }
                override fun onConfigureFailed(s: CameraCaptureSession) {}
            }, handler)
        }
    }

    fun applySettings() {
        val cam = device ?: return
        val s = session ?: return
        runCatching {
            val req = cam.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW)
            previewSurface?.let { req.addTarget(it) }
            reader?.surface?.let { req.addTarget(it) }
            req.set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE)
            req.set(CaptureRequest.FLASH_MODE,
                if (torch) CaptureRequest.FLASH_MODE_TORCH else CaptureRequest.FLASH_MODE_OFF)
            val rect = sensorRect
            if (rect != null && zoom > 1f) {
                val w = (rect.width() / zoom).toInt(); val h = (rect.height() / zoom).toInt()
                val left = rect.centerX() - w / 2; val top = rect.centerY() - h / 2
                req.set(CaptureRequest.SCALER_CROP_REGION, Rect(left, top, left + w, top + h))
            }
            s.setRepeatingRequest(req.build(), null, handler)
        }
    }

    fun stop() {
        runCatching { session?.close() }; session = null
        runCatching { device?.close() }; device = null
        runCatching { reader?.close() }; reader = null
        runCatching { previewSurface?.release() }; previewSurface = null
        thread?.quitSafely(); thread = null
    }
}

@Composable
internal fun CameraPreview(
    front: Boolean, torch: Boolean = false, zoom: Float = 1f,
    onFrameMean: ((Float) -> Unit)? = null, modifier: Modifier = Modifier
) {
    val ctx = LocalContext.current
    val controller = remember(front) { CamController(ctx, front, onFrameMean) }
    DisposableEffect(controller) { onDispose { controller.stop() } }
    LaunchedEffect(torch, zoom) {
        controller.torch = torch; controller.zoom = zoom; controller.applySettings()
    }
    SideEffect { controller.onFrameMean = onFrameMean }
    AndroidView(
        factory = { c -> TextureView(c).also { controller.start(it) } },
        modifier = modifier
    )
}

// ---------------- Magnifier / Mirror ----------------
@Composable
private fun MagnifierTool(tool: SolutionTool, onBack: () -> Unit) {
    var zoom by remember { mutableFloatStateOf(2f) }
    var torch by remember { mutableStateOf(false) }
    ToolScaffold(tool, onBack) {
        PermissionGate(Manifest.permission.CAMERA, "The magnifier uses the camera as a zoom lens.") {
            Box(Modifier.fillMaxWidth().height(440.dp).clip(RoundedCornerShape(24.dp))
                .background(Color.Black)) {
                CameraPreview(front = false, torch = torch, zoom = zoom, modifier = Modifier.fillMaxSize())
            }
            SliderRow("Zoom", zoom, 1f..8f, "${fmt(zoom.toDouble(), 1)}×") { zoom = it }
            BigButton(if (torch) "Torch off" else "Torch on", Icons.Rounded.FlashlightOn) { torch = !torch }
            NoteText("Great for reading small print, labels and splinters. Zoom is digital, so very high zoom gets grainy.")
        }
    }
}

@Composable
private fun MirrorTool(tool: SolutionTool, onBack: () -> Unit) {
    var bright by remember { mutableStateOf(false) }
    ToolScaffold(tool, onBack) {
        PermissionGate(Manifest.permission.CAMERA, "The mirror uses the front camera. Nothing is recorded.") {
            Box(Modifier.fillMaxWidth().height(520.dp).clip(RoundedCornerShape(28.dp))
                .background(if (bright) Color.White else Color.Black)
                .padding(if (bright) 14.dp else 0.dp)) {
                CameraPreview(front = true, modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(20.dp)))
            }
            BigButton(if (bright) "Ring light off" else "Ring light on", Icons.Rounded.BrightnessHigh) {
                bright = !bright
            }
            NoteText("The ring light turns the screen edge white to light your face in the dark.")
        }
    }
}

// ---------------- Heart rate (camera PPG) ----------------
@Composable
private fun HeartRateTool(tool: SolutionTool, onBack: () -> Unit) {
    var measuring by remember { mutableStateOf(false) }
    var secondsLeft by remember { mutableIntStateOf(30) }
    var result by remember { mutableStateOf<Int?>(null) }
    var waveform by remember { mutableStateOf(listOf<Float>()) }
    val samples = remember { mutableStateListOf<Pair<Long, Float>>() }
    ToolScaffold(tool, onBack) {
        PermissionGate(Manifest.permission.CAMERA,
            "Heart rate uses the camera + flash to see blood-flow changes in your fingertip.") {
            if (measuring || result == null) {
                Box(Modifier.fillMaxWidth().height(230.dp).clip(RoundedCornerShape(24.dp))
                    .background(Color.Black)) {
                    CameraPreview(front = false, torch = measuring, modifier = Modifier.fillMaxSize(),
                        onFrameMean = { mean ->
                            if (measuring) {
                                samples.add(System.currentTimeMillis() to mean)
                                waveform = (waveform + mean).takeLast(120)
                            }
                        })
                }
            }
            ToolCard {
                Canvas(Modifier.fillMaxWidth().height(90.dp)) {
                    if (waveform.size > 2) {
                        val minV = waveform.min(); val maxV = waveform.max()
                        val range = max(1f, maxV - minV)
                        var prev: Offset? = null
                        waveform.forEachIndexed { i, v ->
                            val p = Offset(
                                size.width * i / (waveform.size - 1),
                                size.height - (v - minV) / range * size.height * 0.9f - size.height * 0.05f
                            )
                            prev?.let { drawLine(Color(0xFFE53935), it, p, 3.5f) }
                            prev = p
                        }
                    }
                }
                Text(
                    when {
                        measuring -> "Measuring… $secondsLeft s — keep your finger still"
                        result != null -> "Done"
                        else -> "Cover the camera lens AND flash completely with your fingertip, then press Start."
                    },
                    textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()
                )
            }
            if (result != null && !measuring) {
                ResultCard("Heart rate", "$result BPM",
                    when {
                        result!! < 60 -> "Below typical resting range (athletes often are)"
                        result!! <= 100 -> "Typical resting range"
                        else -> "Above typical resting range"
                    })
            }
            BigButton(if (measuring) "Stop" else "Start measuring", Icons.Rounded.MonitorHeart) {
                if (measuring) { measuring = false }
                else {
                    samples.clear(); waveform = emptyList(); result = null
                    secondsLeft = 30; measuring = true
                }
            }
            NoteText("How it works: the flash lights your fingertip and the camera watches tiny brightness changes as blood pulses. It's an estimate for general wellness — not a medical device. Cold fingers, movement or a loose cover give wrong readings.")
        }
    }
    LaunchedEffect(measuring) {
        if (!measuring) return@LaunchedEffect
        while (measuring && secondsLeft > 0) {
            kotlinx.coroutines.delay(1000)
            if (measuring) secondsLeft--
        }
        if (measuring) {
            measuring = false
            result = estimateBpm(samples.toList())
        }
    }
}

private fun estimateBpm(samples: List<Pair<Long, Float>>): Int? {
    if (samples.size < 100) return null
    val durationSec = (samples.last().first - samples.first().first) / 1000.0
    if (durationSec < 10) return null
    // smooth with a small moving average
    val values = samples.map { it.second }
    val smoothed = values.indices.map { i ->
        val from = max(0, i - 2); val to = min(values.size - 1, i + 2)
        values.subList(from, to + 1).average().toFloat()
    }
    val mean = smoothed.average()
    val std = sqrt(smoothed.map { (it - mean) * (it - mean) }.average())
    if (std < 0.15) return null // no signal: finger probably not covering lens
    val threshold = mean + std * 0.45
    var peaks = 0
    var lastPeakTime = 0L
    for (i in 1 until smoothed.size - 1) {
        val t = samples[i].first
        if (smoothed[i] > threshold && smoothed[i] >= smoothed[i - 1] && smoothed[i] >= smoothed[i + 1]
            && t - lastPeakTime >= 330) {
            peaks++; lastPeakTime = t
        }
    }
    if (peaks < 5) return null
    val bpm = (peaks / durationSec * 60).roundToInt()
    return if (bpm in 35..220) bpm else null
}

// ---------------- ASCII cam ----------------
@Composable
private fun AsciiCamTool(tool: SolutionTool, onBack: () -> Unit) {
    val ctx = LocalContext.current
    var bmp by remember { mutableStateOf<Bitmap?>(null) }
    var width by remember { mutableIntStateOf(72) }
    var invert by remember { mutableStateOf(false) }
    val takePhoto = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { bmp = it }
    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) bmp = loadBitmap(ctx, uri, 800)
    }
    val ascii = remember(bmp, width, invert) {
        bmp?.let { toAscii(it, width, invert) } ?: ""
    }
    ToolScaffold(tool, onBack) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onClick = { takePhoto.launch(null) }, Modifier.weight(1f).height(52.dp),
                shape = RoundedCornerShape(16.dp)) {
                Icon(Icons.Rounded.PhotoCamera, contentDescription = null); Spacer(Modifier.width(6.dp)); Text("Take photo")
            }
            OutlinedButton(onClick = { pickPhoto.launch("image/*") }, Modifier.weight(1f).height(52.dp),
                shape = RoundedCornerShape(16.dp)) { Text("Pick photo") }
        }
        if (bmp != null) {
            SliderRow("Detail (characters wide)", width.toFloat(), 32f..110f, "$width") { width = it.roundToInt() }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Switch(checked = invert, onCheckedChange = { invert = it })
                Spacer(Modifier.width(10.dp)); Text("Invert (for dark backgrounds)")
            }
            ToolCard {
                Text(ascii, fontFamily = FontFamily.Monospace, fontSize = 6.sp, lineHeight = 7.sp,
                    color = MaterialTheme.colorScheme.onSurface)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = { ctx.copyText("ascii", ascii) }, Modifier.weight(1f)) { Text("Copy") }
                Button(onClick = { ctx.shareText(ascii) }, Modifier.weight(1f)) { Text("Share") }
            }
        } else NoteText("Turn any photo into text art made of characters. Take a selfie or pick a picture to start.")
    }
}

private fun toAscii(src: Bitmap, cols: Int, invert: Boolean): String {
    val ramp = "@%#*+=-:. "
    val rows = max(1, (cols * src.height.toFloat() / src.width * 0.52f).roundToInt())
    val small = Bitmap.createScaledBitmap(src, cols, rows, true)
    val sb = StringBuilder()
    for (y in 0 until rows) {
        for (x in 0 until cols) {
            val p = small.getPixel(x, y)
            val lum = (0.299 * android.graphics.Color.red(p) +
                0.587 * android.graphics.Color.green(p) +
                0.114 * android.graphics.Color.blue(p)) / 255.0
            val idx = ((if (invert) lum else 1 - lum) * (ramp.length - 1)).roundToInt()
                .coerceIn(0, ramp.length - 1)
            sb.append(ramp[idx])
        }
        sb.append('\n')
    }
    return sb.toString()
}

// ---------------- GPS cam ----------------
@Composable
private fun GpsCamTool(tool: SolutionTool, onBack: () -> Unit) {
    val ctx = LocalContext.current
    var stamped by remember { mutableStateOf<Bitmap?>(null) }
    var raw by remember { mutableStateOf<Bitmap?>(null) }
    val takePhoto = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { raw = it }
    ToolScaffold(tool, onBack) {
        PermissionGate(Manifest.permission.ACCESS_FINE_LOCATION,
            "GPS Cam stamps your coordinates onto the photo, so it needs location permission.") {
            val loc by rememberLocation()
            if (stamped != null) {
                Image(stamped!!.asImageBitmap(), contentDescription = "GPS stamped photo",
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)), contentScale = ContentScale.FillWidth)
            }
            BigButton("Take GPS photo", Icons.Rounded.PhotoCamera) { takePhoto.launch(null) }
            NoteText(
                if (loc == null) "Waiting for GPS fix… the stamp will say so if there's no fix yet."
                else "Current fix: ${fmt(loc!!.latitude, 5)}, ${fmt(loc!!.longitude, 5)} (±${fmt(loc!!.accuracy.toDouble(), 0)} m)"
            )
            LaunchedEffect(raw) {
                val photo = raw ?: return@LaunchedEffect
                stamped = stampPhoto(photo, loc?.latitude, loc?.longitude, loc?.altitude)
                raw = null
            }
            if (stamped != null) {
                BigButton("Save stamped photo", Icons.Rounded.Save) {
                    saveBitmapToGallery(ctx, stamped!!, "LinkSolution-GPS", jpeg = true)
                }
            }
        }
    }
}

private fun stampPhoto(src: Bitmap, lat: Double?, lon: Double?, alt: Double?): Bitmap {
    val out = src.copy(Bitmap.Config.ARGB_8888, true)
    val canvas = AndroidCanvas(out)
    val barH = (out.height * 0.16f).coerceAtLeast(64f)
    val bg = Paint().apply { color = android.graphics.Color.argb(190, 8, 20, 38) }
    canvas.drawRect(0f, out.height - barH, out.width.toFloat(), out.height.toFloat(), bg)
    val text = Paint().apply {
        color = android.graphics.Color.WHITE; isAntiAlias = true
        textSize = barH * 0.30f; typeface = android.graphics.Typeface.DEFAULT_BOLD
    }
    val small = Paint(text).apply { textSize = barH * 0.24f; typeface = android.graphics.Typeface.DEFAULT }
    val line1 = if (lat != null && lon != null)
        "Lat ${String.format(Locale.US, "%.6f", lat)}   Lon ${String.format(Locale.US, "%.6f", lon)}" +
            (alt?.let { "   Alt ${it.roundToInt()} m" } ?: "")
    else "Location unavailable"
    val line2 = SimpleDateFormat("EEE, d MMM yyyy · h:mm a", Locale.getDefault()).format(Date()) +
        "  ·  LinkSolution GPS Cam"
    canvas.drawText(line1, 24f, out.height - barH + barH * 0.42f, text)
    canvas.drawText(line2, 24f, out.height - barH * 0.18f, small)
    return out
}

// ---------------- Photo colour picker ----------------
@Composable
private fun PhotoColorTool(tool: SolutionTool, onBack: () -> Unit) {
    val ctx = LocalContext.current
    var bmp by remember { mutableStateOf<Bitmap?>(null) }
    var picked by remember { mutableStateOf<Int?>(null) }
    var displaySize by remember { mutableStateOf(IntSize.Zero) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) { bmp = loadBitmap(ctx, uri, 1200); picked = null }
    }
    val take = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { bmp = it; picked = null }
    ToolScaffold(tool, onBack) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onClick = { pick.launch("image/*") }, Modifier.weight(1f).height(52.dp),
                shape = RoundedCornerShape(16.dp)) { Text("Pick photo") }
            OutlinedButton(onClick = { take.launch(null) }, Modifier.weight(1f).height(52.dp),
                shape = RoundedCornerShape(16.dp)) { Text("Take photo") }
        }
        val image = bmp
        if (image != null) {
            NoteText("Tap anywhere on the photo to pick that colour.")
            Image(
                image.asImageBitmap(), contentDescription = "Photo",
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
                    .onSizeChanged { displaySize = it }
                    .pointerInput(image) {
                        detectTapGestures { offset ->
                            if (displaySize.width > 0 && displaySize.height > 0) {
                                val x = (offset.x / displaySize.width * image.width).toInt()
                                    .coerceIn(0, image.width - 1)
                                val y = (offset.y / displaySize.height * image.height).toInt()
                                    .coerceIn(0, image.height - 1)
                                picked = image.getPixel(x, y)
                            }
                        }
                    },
                contentScale = ContentScale.FillWidth
            )
            picked?.let { p ->
                val hex = String.format(Locale.US, "#%06X", p and 0xFFFFFF)
                ToolCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(64.dp).clip(RoundedCornerShape(16.dp)).background(Color(p)))
                        Spacer(Modifier.width(16.dp))
                        Column {
                            Text(hex, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
                            Text("RGB ${android.graphics.Color.red(p)}, ${android.graphics.Color.green(p)}, ${android.graphics.Color.blue(p)}",
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Button(onClick = { ctx.copyText("colour", hex) }, Modifier.fillMaxWidth()) {
                        Text("Copy $hex")
                    }
                }
            }
            // dominant colours by simple quantised sampling
            val palette = remember(image) { dominantColors(image) }
            if (palette.isNotEmpty()) {
                Text("Main colours in this photo", fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    palette.forEach { p ->
                        val hex = String.format(Locale.US, "#%06X", p and 0xFFFFFF)
                        Column(horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.weight(1f).clickable { picked = p }) {
                            Box(Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(12.dp))
                                .background(Color(p)))
                            Text(hex, fontSize = 10.sp)
                        }
                    }
                }
            }
        } else NoteText("Pick a photo, then tap it to read exact HEX / RGB colour codes — handy for matching paint, clothes or designs.")
    }
}

private fun dominantColors(src: Bitmap): List<Int> {
    val small = Bitmap.createScaledBitmap(src, 48, 48, true)
    val counts = mutableMapOf<Int, Int>()
    for (y in 0 until 48) for (x in 0 until 48) {
        val p = small.getPixel(x, y)
        val q = android.graphics.Color.rgb(
            android.graphics.Color.red(p) / 32 * 32 + 16,
            android.graphics.Color.green(p) / 32 * 32 + 16,
            android.graphics.Color.blue(p) / 32 * 32 + 16
        )
        counts[q] = (counts[q] ?: 0) + 1
    }
    return counts.entries.sortedByDescending { it.value }.take(6).map { it.key }
}

// ---------------- Document scanner ----------------
@Composable
private fun DocScannerTool(tool: SolutionTool, onBack: () -> Unit) {
    val ctx = LocalContext.current
    var original by remember { mutableStateOf<Bitmap?>(null) }
    var mode by remember { mutableIntStateOf(0) } // 0 colour enhance, 1 greyscale, 2 B&W
    val take = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { original = it }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) original = loadBitmap(ctx, uri, 2000)
    }
    val processed = remember(original, mode) { original?.let { enhanceDocument(it, mode) } }
    ToolScaffold(tool, onBack) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onClick = { take.launch(null) }, Modifier.weight(1f).height(52.dp),
                shape = RoundedCornerShape(16.dp)) {
                Icon(Icons.Rounded.PhotoCamera, contentDescription = null); Spacer(Modifier.width(6.dp)); Text("Scan page")
            }
            OutlinedButton(onClick = { pick.launch("image/*") }, Modifier.weight(1f).height(52.dp),
                shape = RoundedCornerShape(16.dp)) { Text("Pick photo") }
        }
        if (processed != null) {
            ChipsRow(listOf("Colour", "Greyscale", "Black & white"), mode) { mode = it }
            Image(processed.asImageBitmap(), contentDescription = "Scanned document",
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)), contentScale = ContentScale.FillWidth)
            BigButton("Save scan", Icons.Rounded.Save) {
                saveBitmapToGallery(ctx, processed, "LinkSolution-Scan", jpeg = true)
            }
            NoteText("Tip: fill the frame with the page, keep the phone parallel to the paper, and avoid shadows for the cleanest scan.")
        } else NoteText("Photograph a document and LinkSolution cleans it up — whiter paper, darker text — ready to save or share.")
    }
}

private fun enhanceDocument(src: Bitmap, mode: Int): Bitmap {
    val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(out)
    val matrix = ColorMatrix()
    when (mode) {
        0 -> { // contrast + slight saturation/brightness
            matrix.set(floatArrayOf(
                1.25f, 0f, 0f, 0f, -28f,
                0f, 1.25f, 0f, 0f, -28f,
                0f, 0f, 1.25f, 0f, -28f,
                0f, 0f, 0f, 1f, 0f
            ))
        }
        1, 2 -> {
            val sat = ColorMatrix(); sat.setSaturation(0f)
            val contrast = ColorMatrix(floatArrayOf(
                1.45f, 0f, 0f, 0f, -58f,
                0f, 1.45f, 0f, 0f, -58f,
                0f, 0f, 1.45f, 0f, -58f,
                0f, 0f, 0f, 1f, 0f
            ))
            matrix.setConcat(contrast, sat)
        }
    }
    val paint = Paint().apply { colorFilter = ColorMatrixColorFilter(matrix) }
    canvas.drawBitmap(src, 0f, 0f, paint)
    if (mode == 2) {
        // hard threshold to pure black & white
        val w = out.width; val h = out.height
        val pixels = IntArray(w * h)
        out.getPixels(pixels, 0, w, 0, 0, w, h)
        for (i in pixels.indices) {
            val lum = android.graphics.Color.red(pixels[i])
            pixels[i] = if (lum > 165) android.graphics.Color.WHITE else android.graphics.Color.BLACK
        }
        out.setPixels(pixels, 0, w, 0, 0, w, h)
    }
    return out
}

// ---------------- Image compressor ----------------
@Composable
private fun CompressorTool(tool: SolutionTool, onBack: () -> Unit) {
    val ctx = LocalContext.current
    var bmp by remember { mutableStateOf<Bitmap?>(null) }
    var originalBytes by remember { mutableLongStateOf(0L) }
    var quality by remember { mutableIntStateOf(70) }
    var maxDim by remember { mutableIntStateOf(1600) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            originalBytes = runCatching {
                ctx.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: 0L
            }.getOrDefault(0L)
            bmp = loadBitmap(ctx, uri, 4000)
        }
    }
    val compressed = remember(bmp, quality, maxDim) {
        bmp?.let { src ->
            val scale = min(1f, maxDim.toFloat() / max(src.width, src.height))
            val resized = if (scale < 1f) Bitmap.createScaledBitmap(
                src, (src.width * scale).roundToInt(), (src.height * scale).roundToInt(), true) else src
            val baos = ByteArrayOutputStream()
            resized.compress(Bitmap.CompressFormat.JPEG, quality, baos)
            resized to baos.size()
        }
    }
    ToolScaffold(tool, onBack) {
        BigButton("Pick a photo", Icons.Rounded.Image) { pick.launch("image/*") }
        if (bmp != null && compressed != null) {
            Image(bmp!!.asImageBitmap(), contentDescription = "Photo",
                Modifier.fillMaxWidth().height(240.dp).clip(RoundedCornerShape(20.dp)),
                contentScale = ContentScale.Crop)
            SliderRow("JPEG quality", quality.toFloat(), 20f..95f, "$quality") { quality = it.roundToInt() }
            Text("Max dimension", fontWeight = FontWeight.Bold)
            ChipsRow(listOf("800 px", "1200 px", "1600 px", "2400 px", "Original"),
                listOf(800, 1200, 1600, 2400, 100000).indexOf(maxDim)) {
                maxDim = listOf(800, 1200, 1600, 2400, 100000)[it]
            }
            ToolCard {
                InfoRow("Original", if (originalBytes > 0) "${fmt(originalBytes / 1024.0, 0)} KB · ${bmp!!.width}×${bmp!!.height}" else "${bmp!!.width}×${bmp!!.height}")
                InfoRow("Compressed", "${fmt(compressed.second / 1024.0, 0)} KB · ${compressed.first.width}×${compressed.first.height}")
                if (originalBytes > 0) InfoRow("You save",
                    "${fmt((1 - compressed.second.toDouble() / originalBytes) * 100, 0)}%")
            }
            BigButton("Save compressed photo", Icons.Rounded.Save) {
                saveBitmapToGallery(ctx, compressed.first, "LinkSolution-Compressed", jpeg = true)
            }
        } else NoteText("Shrink big photos before sharing or uploading — smaller files, same picture.")
    }
}

// ---------------- Image to PDF ----------------
@Composable
private fun ImageToPdfTool(tool: SolutionTool, onBack: () -> Unit) {
    val ctx = LocalContext.current
    var uris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    val pick = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(30)
    ) { picked -> if (picked.isNotEmpty()) uris = picked }
    val save = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            val ok = runCatching { writeImagesPdf(ctx, uris, uri) }.isSuccess
            ctx.toast(if (ok) "PDF saved with ${uris.size} page(s)" else "Could not create PDF")
        }
    }
    ToolScaffold(tool, onBack) {
        BigButton("Pick images", Icons.Rounded.Collections) {
            pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }
        if (uris.isNotEmpty()) {
            ResultCard("Selected", "${uris.size} image(s)", "Each image becomes one PDF page, in order")
            BigButton("Create PDF", Icons.Rounded.PictureAsPdf) { save.launch("LinkSolution.pdf") }
            OutlinedButton(onClick = { uris = emptyList() }, Modifier.fillMaxWidth()) { Text("Clear selection") }
        } else NoteText("Turn photos of documents, receipts or notes into a single PDF you can share anywhere.")
    }
}

private fun writeImagesPdf(ctx: Context, uris: List<Uri>, out: Uri) {
    val doc = android.graphics.pdf.PdfDocument()
    val pageW = 595; val pageH = 842 // A4 at 72dpi
    uris.forEachIndexed { index, uri ->
        val bmp = loadBitmap(ctx, uri, 1600) ?: return@forEachIndexed
        val page = doc.startPage(
            android.graphics.pdf.PdfDocument.PageInfo.Builder(pageW, pageH, index + 1).create()
        )
        val scale = min(pageW.toFloat() / bmp.width, pageH.toFloat() / bmp.height)
        val w = bmp.width * scale; val h = bmp.height * scale
        val dest = android.graphics.RectF((pageW - w) / 2, (pageH - h) / 2, (pageW + w) / 2, (pageH + h) / 2)
        page.canvas.drawBitmap(bmp, null, dest, Paint(Paint.FILTER_BITMAP_FLAG))
        doc.finishPage(page)
    }
    ctx.contentResolver.openOutputStream(out)?.use { doc.writeTo(it) }
    doc.close()
}
