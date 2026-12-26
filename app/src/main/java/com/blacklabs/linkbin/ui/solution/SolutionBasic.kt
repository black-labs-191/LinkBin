package com.blacklabs.linkbin.ui.solution

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.zxing.BarcodeFormat
import com.google.zxing.MultiFormatWriter
import com.google.zxing.common.BitMatrix
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@Composable
internal fun BasicToolScreen(tool: SolutionTool, onBack: () -> Unit) {
    when (tool.id) {
        "flashlight" -> FlashlightTool(tool, onBack)
        "qr_generator" -> QrGeneratorTool(tool, onBack)
        "qr_scanner" -> QrScannerTool(tool, onBack)
        "barcode_generator" -> BarcodeTool(tool, onBack)
        "stopwatch" -> StopwatchTool(tool, onBack)
        "timer" -> TimerTool(tool, onBack)
        "notes" -> NotesTool(tool, onBack)
        "tally_counter" -> TallyTool(tool, onBack)
        "checklist" -> ChecklistTool(tool, onBack)
        "device_info" -> DeviceInfoTool(tool, onBack)
        "battery_info" -> BatteryInfoTool(tool, onBack)
        "screen_test" -> ScreenTestTool(tool, onBack)
        "vibration_test" -> VibrationTool(tool, onBack)
        "world_clock" -> WorldClockTool(tool, onBack)
        else -> ToolScaffold(tool, onBack) { NoteText("Unavailable.") }
    }
}

// ---------------- Flashlight ----------------
@Composable
private fun FlashlightTool(tool: SolutionTool, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val cm = remember { ctx.getSystemService(Context.CAMERA_SERVICE) as CameraManager }
    val camId = remember {
        runCatching {
            cm.cameraIdList.firstOrNull {
                cm.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        }.getOrNull()
    }
    var on by remember { mutableStateOf(false) }
    var sos by remember { mutableStateOf(false) }
    var screenLight by remember { mutableStateOf(false) }
    fun setTorch(v: Boolean) {
        if (camId == null) { ctx.toast("No camera flash on this device"); return }
        runCatching { cm.setTorchMode(camId, v); on = v }
            .onFailure { ctx.toast("Torch is busy (camera in use?)") }
    }
    DisposableEffect(Unit) { onDispose { if (camId != null) runCatching { cm.setTorchMode(camId, false) } } }
    LaunchedEffect(sos) {
        if (!sos || camId == null) return@LaunchedEffect
        val pattern = listOf(200, 200, 200, 200, 200, 600, 600, 200, 600, 200, 600, 600, 200, 200, 200, 200, 200, 1200)
        while (sos) {
            var state = true
            for (d in pattern) {
                if (!sos) break
                runCatching { cm.setTorchMode(camId, state) }; on = state
                delay(d.toLong()); state = !state
            }
        }
        runCatching { cm.setTorchMode(camId, false) }; on = false
    }
    if (screenLight) {
        com.blacklabs.linkbin.InnerBackHandler { screenLight = false }
        Box(Modifier.fillMaxSize().background(Color.White).clickable { screenLight = false },
            contentAlignment = Alignment.Center) {
            Text("Tap anywhere to turn off", color = Color.Gray)
        }
        return
    }
    ToolScaffold(tool, onBack) {
        if (camId == null) NoteText("This device has no camera flash, so only the screen light below will work.")
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Box(
                Modifier.size(190.dp).clip(CircleShape)
                    .background(if (on) Color(0xFFFFC107) else MaterialTheme.colorScheme.surfaceVariant)
                    .clickable { sos = false; setTorch(!on) },
                contentAlignment = Alignment.Center
            ) {
                Icon(if (on) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff,
                    contentDescription = "Toggle flashlight", modifier = Modifier.size(84.dp),
                    tint = if (on) Color.White else MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Text(if (on) "Flashlight is ON" else "Tap the lamp to turn on", textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(), fontWeight = FontWeight.Bold, fontSize = 17.sp)
        BigButton(if (sos) "Stop SOS" else "SOS blink signal", Icons.Rounded.Sos) { sos = !sos }
        OutlinedButton(onClick = { screenLight = true }, modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(18.dp)) {
            Icon(Icons.Rounded.BrightnessHigh, contentDescription = null); Spacer(Modifier.width(8.dp))
            Text("Screen light (full white)")
        }
    }
}

// ---------------- QR / barcode ----------------
internal fun encodeBitmap(text: String, format: BarcodeFormat, w: Int, h: Int): Bitmap? = runCatching {
    val matrix: BitMatrix = MultiFormatWriter().encode(text, format, w, h)
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.RGB_565)
    for (x in 0 until w) for (y in 0 until h) {
        bmp.setPixel(x, y, if (matrix[x, y]) android.graphics.Color.BLACK else android.graphics.Color.WHITE)
    }
    bmp
}.getOrNull()

@Composable
private fun QrGeneratorTool(tool: SolutionTool, onBack: () -> Unit) {
    val ctx = LocalContext.current
    var kind by remember { mutableIntStateOf(0) }
    var text by remember { mutableStateOf("") }
    var ssid by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    val payload = when (kind) {
        1 -> if (text.isBlank()) "" else if (text.startsWith("http")) text else "https://$text"
        2 -> if (ssid.isBlank()) "" else "WIFI:T:WPA;S:$ssid;P:$pass;;"
        3 -> if (text.isBlank()) "" else "tel:$text"
        4 -> if (text.isBlank()) "" else "mailto:$text"
        else -> text
    }
    val bmp = remember(payload) { if (payload.isBlank()) null else encodeBitmap(payload, BarcodeFormat.QR_CODE, 640, 640) }
    ToolScaffold(tool, onBack) {
        ChipsRow(listOf("Text", "Link", "Wi-Fi", "Phone", "Email"), kind) { kind = it }
        if (kind == 2) {
            TextIn("Wi-Fi name (SSID)", ssid, { ssid = it })
            TextIn("Wi-Fi password", pass, { pass = it })
        } else {
            TextIn(when (kind) { 1 -> "Website address"; 3 -> "Phone number"; 4 -> "Email address"; else -> "Text to encode" },
                text, { text = it }, singleLine = kind != 0, minLines = if (kind == 0) 3 else 1)
        }
        ToolCard {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                if (bmp != null) {
                    Image(bmp.asImageBitmap(), contentDescription = "QR code",
                        Modifier.size(260.dp).clip(RoundedCornerShape(16.dp)))
                } else {
                    Text("Type something above and your QR code appears here.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
                        modifier = Modifier.padding(28.dp))
                }
            }
        }
        if (bmp != null) {
            BigButton("Save QR image", Icons.Rounded.Save) { saveBitmapToGallery(ctx, bmp, "LinkSolution-QR") }
            OutlinedButton(onClick = { ctx.shareText(payload) }, modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(18.dp)) { Text("Share the text instead") }
        }
    }
}

@Composable
private fun QrScannerTool(tool: SolutionTool, onBack: () -> Unit) {
    val ctx = LocalContext.current
    var result by remember { mutableStateOf<String?>(null) }
    val scan = rememberLauncherForActivityResult(ScanContract()) { r -> if (r.contents != null) result = r.contents }
    ToolScaffold(tool, onBack) {
        BigButton("Scan QR / barcode", Icons.Rounded.QrCodeScanner) {
            scan.launch(ScanOptions().setPrompt("Point at a QR code or barcode")
                .setBeepEnabled(false).setOrientationLocked(false))
        }
        if (result != null) {
            ResultCard("Scanned content", result!!)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = { ctx.copyText("scan", result!!) }, Modifier.weight(1f)) { Text("Copy") }
                Button(onClick = { ctx.shareText(result!!) }, Modifier.weight(1f)) { Text("Share") }
                if (result!!.startsWith("http")) {
                    Button(onClick = {
                        runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(result))) }
                    }, Modifier.weight(1f)) { Text("Open") }
                }
            }
        } else NoteText("Works for QR codes, EAN/UPC barcodes, Code 128 and more. Nothing leaves your phone.")
    }
}

@Composable
private fun BarcodeTool(tool: SolutionTool, onBack: () -> Unit) {
    val ctx = LocalContext.current
    var kind by remember { mutableIntStateOf(0) }
    var text by remember { mutableStateOf("") }
    val format = if (kind == 0) BarcodeFormat.CODE_128 else BarcodeFormat.EAN_13
    val valid = if (kind == 0) text.isNotBlank() else text.length == 12 && text.all { it.isDigit() }
    val bmp = remember(text, kind) { if (valid) encodeBitmap(text, format, 900, 320) else null }
    ToolScaffold(tool, onBack) {
        ChipsRow(listOf("Code 128 (any text)", "EAN-13 (12 digits)"), kind) { kind = it }
        TextIn(if (kind == 0) "Text / product code" else "12 digits (check digit added for you)", text, { text = it })
        if (kind == 1 && text.isNotEmpty() && !valid) NoteText("EAN-13 needs exactly 12 digits.")
        ToolCard {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                if (bmp != null) Image(bmp.asImageBitmap(), contentDescription = "Barcode",
                    Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(12.dp)))
                else Text("Your barcode will appear here.", color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(24.dp))
            }
        }
        if (bmp != null) BigButton("Save barcode image", Icons.Rounded.Save) {
            saveBitmapToGallery(ctx, bmp, "LinkSolution-Barcode")
        }
    }
}

// ---------------- Stopwatch / Timer ----------------
private fun clockText(ms: Long): String {
    val cs = (ms / 10) % 100; val s = (ms / 1000) % 60; val m = (ms / 60000) % 60; val h = ms / 3600000
    return if (h > 0) String.format(Locale.US, "%d:%02d:%02d.%02d", h, m, s, cs)
    else String.format(Locale.US, "%02d:%02d.%02d", m, s, cs)
}

@Composable
private fun StopwatchTool(tool: SolutionTool, onBack: () -> Unit) {
    var running by remember { mutableStateOf(false) }
    var elapsed by remember { mutableLongStateOf(0L) }
    var startedAt by remember { mutableLongStateOf(0L) }
    var laps by remember { mutableStateOf(listOf<Long>()) }
    LaunchedEffect(running) {
        while (running) { elapsed = System.currentTimeMillis() - startedAt; delay(31) }
    }
    ToolScaffold(tool, onBack) {
        ToolCard {
            Text(clockText(elapsed), fontSize = 52.sp, fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onClick = {
                if (running) { running = false } else { startedAt = System.currentTimeMillis() - elapsed; running = true }
            }, Modifier.weight(1f).height(54.dp), shape = RoundedCornerShape(18.dp)) {
                Text(if (running) "Pause" else if (elapsed > 0) "Resume" else "Start", fontWeight = FontWeight.Bold)
            }
            OutlinedButton(onClick = { if (elapsed > 0) laps = laps + elapsed },
                Modifier.weight(1f).height(54.dp), shape = RoundedCornerShape(18.dp)) { Text("Lap") }
            OutlinedButton(onClick = { running = false; elapsed = 0; laps = emptyList() },
                Modifier.weight(1f).height(54.dp), shape = RoundedCornerShape(18.dp)) { Text("Reset") }
        }
        laps.forEachIndexed { i, lap ->
            val prev = if (i == 0) 0L else laps[i - 1]
            ToolCard { InfoRow("Lap ${i + 1}", "${clockText(lap)}   (+${clockText(lap - prev)})") }
        }
    }
}

@Composable
private fun TimerTool(tool: SolutionTool, onBack: () -> Unit) {
    val ctx = LocalContext.current
    var minutes by remember { mutableStateOf("5") }
    var seconds by remember { mutableStateOf("0") }
    var remaining by remember { mutableLongStateOf(0L) }
    var running by remember { mutableStateOf(false) }
    var endAt by remember { mutableLongStateOf(0L) }
    LaunchedEffect(running) {
        while (running) {
            remaining = (endAt - System.currentTimeMillis()).coerceAtLeast(0)
            if (remaining == 0L) {
                running = false
                vibrate(ctx, longArrayOf(0, 500, 200, 500, 200, 800))
                ctx.toast("Time's up!")
            }
            delay(100)
        }
    }
    ToolScaffold(tool, onBack) {
        ToolCard {
            Text(clockText(remaining), fontSize = 52.sp, fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.weight(1f)) { NumField("Minutes", minutes, { minutes = it }) }
            Box(Modifier.weight(1f)) { NumField("Seconds", seconds, { seconds = it }) }
        }
        ChipsRow(listOf("1 min", "5 min", "10 min", "15 min", "30 min", "1 hour"), -1) { i ->
            minutes = listOf("1", "5", "10", "15", "30", "60")[i]; seconds = "0"
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onClick = {
                if (running) running = false
                else {
                    val total = ((minutes.toLongOrNull() ?: 0) * 60 + (seconds.toLongOrNull() ?: 0)) * 1000
                    val use = if (remaining > 0 && total == remaining) remaining else total
                    if (use > 0) { endAt = System.currentTimeMillis() + use; remaining = use; running = true }
                }
            }, Modifier.weight(1f).height(54.dp), shape = RoundedCornerShape(18.dp)) {
                Text(if (running) "Pause" else "Start", fontWeight = FontWeight.Bold)
            }
            OutlinedButton(onClick = { running = false; remaining = 0 },
                Modifier.weight(1f).height(54.dp), shape = RoundedCornerShape(18.dp)) { Text("Reset") }
        }
        NoteText("Keep LinkBin open for the buzz at the end — the timer pauses if the app is closed.")
    }
}

internal fun vibrate(ctx: Context, pattern: LongArray) {
    runCatching {
        val v: Vibrator = if (Build.VERSION.SDK_INT >= 31) {
            (ctx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
        } else {
            @Suppress("DEPRECATION") ctx.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
        if (v.hasVibrator()) v.vibrate(VibrationEffect.createWaveform(pattern, -1))
    }
}

// ---------------- Notes / Tally / Checklist ----------------
@Composable
private fun NotesTool(tool: SolutionTool, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val store = remember { SolutionStore(ctx) }
    var text by remember { mutableStateOf(store.get("scratch_note").replace("\\n", "\n")) }
    ToolScaffold(tool, onBack) {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it; store.put("scratch_note", it.replace("\n", "\\n")) },
            placeholder = { Text("Type anything… it saves itself on this phone.") },
            modifier = Modifier.fillMaxWidth().height(380.dp), shape = RoundedCornerShape(20.dp)
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onClick = { ctx.copyText("note", text) }, Modifier.weight(1f)) { Text("Copy") }
            Button(onClick = { ctx.shareText(text) }, Modifier.weight(1f)) { Text("Share") }
            OutlinedButton(onClick = { text = ""; store.put("scratch_note", "") }, Modifier.weight(1f)) { Text("Clear") }
        }
        NoteText("${text.length} characters · ${if (text.isBlank()) 0 else text.trim().split(Regex("\\s+")).size} words")
    }
}

@Composable
private fun TallyTool(tool: SolutionTool, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val store = remember { SolutionStore(ctx) }
    var count by remember { mutableIntStateOf(store.get("tally", "0").toIntOrNull() ?: 0) }
    var step by remember { mutableIntStateOf(1) }
    fun set(v: Int) { count = v; store.put("tally", v.toString()) }
    ToolScaffold(tool, onBack) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Box(Modifier.size(220.dp).clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary)
                .clickable { set(count + step); vibrate(ctx, longArrayOf(0, 30)) },
                contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("$count", fontSize = 64.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                    Text("tap to count", color = Color.White.copy(alpha = 0.85f))
                }
            }
        }
        ChipsRow(listOf("+1", "+2", "+5", "+10"), listOf(1, 2, 5, 10).indexOf(step)) { step = listOf(1, 2, 5, 10)[it] }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick = { set((count - step).coerceAtLeast(0)) }, Modifier.weight(1f).height(52.dp),
                shape = RoundedCornerShape(18.dp)) { Text("− $step") }
            OutlinedButton(onClick = { set(0) }, Modifier.weight(1f).height(52.dp),
                shape = RoundedCornerShape(18.dp)) { Text("Reset") }
        }
        NoteText("Your count is remembered even if you close LinkBin.")
    }
}

@Composable
private fun ChecklistTool(tool: SolutionTool, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val store = remember { SolutionStore(ctx) }
    var items by remember {
        mutableStateOf(store.get("checklist").split("\n").filter { it.isNotBlank() }
            .map { it.startsWith("1|") to it.drop(2) })
    }
    var input by remember { mutableStateOf("") }
    fun save(list: List<Pair<Boolean, String>>) {
        items = list
        store.put("checklist", list.joinToString("\n") { "${if (it.first) 1 else 0}|${it.second}" })
    }
    ToolScaffold(tool, onBack) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.weight(1f)) { TextIn("Add an item", input, { input = it }) }
            Button(onClick = { if (input.isNotBlank()) { save(items + (false to input.trim())); input = "" } }) { Text("Add") }
        }
        if (items.isEmpty()) NoteText("Nothing here yet — add your first item above.")
        items.forEachIndexed { i, (done, label) ->
            ToolCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = done, onCheckedChange = { save(items.mapIndexed { j, p -> if (j == i) it to p.second else p }) })
                    Text(label, Modifier.weight(1f),
                        color = if (done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface)
                    IconButton(onClick = { save(items.filterIndexed { j, _ -> j != i }) }) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Delete")
                    }
                }
            }
        }
        if (items.any { it.first }) {
            OutlinedButton(onClick = { save(items.filter { !it.first }) }, Modifier.fillMaxWidth()) {
                Text("Clear finished items")
            }
        }
    }
}

// ---------------- Device / Battery ----------------
private fun gb(bytes: Long): String = fmt(bytes / 1_073_741_824.0) + " GB"

@Composable
private fun DeviceInfoTool(tool: SolutionTool, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val rows = remember {
        val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mem = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
        val stat = StatFs(Environment.getDataDirectory().path)
        val dm = ctx.resources.displayMetrics
        listOf(
            "Brand" to Build.BRAND.replaceFirstChar { it.uppercase() },
            "Model" to Build.MODEL,
            "Device" to Build.DEVICE,
            "Android" to "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
            "Build" to Build.DISPLAY,
            "CPU cores" to "${Runtime.getRuntime().availableProcessors()}",
            "CPU ABI" to Build.SUPPORTED_ABIS.joinToString(", "),
            "RAM total" to gb(mem.totalMem),
            "RAM free" to gb(mem.availMem),
            "Storage total" to gb(stat.totalBytes),
            "Storage free" to gb(stat.availableBytes),
            "Screen" to "${dm.widthPixels} × ${dm.heightPixels} px",
            "Density" to "${dm.densityDpi} dpi",
            "Language" to Locale.getDefault().displayLanguage,
            "Time zone" to TimeZone.getDefault().id
        )
    }
    ToolScaffold(tool, onBack) {
        ToolCard { rows.forEach { (k, v) -> InfoRow(k, v) } }
        BigButton("Copy device info", Icons.Rounded.ContentCopy) {
            ctx.copyText("device", rows.joinToString("\n") { "${it.first}: ${it.second}" })
        }
    }
}

@Composable
private fun BatteryInfoTool(tool: SolutionTool, onBack: () -> Unit) {
    val ctx = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { while (true) { delay(3000); tick++ } }
    val info = remember(tick) {
        val i = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = i?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = i?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val status = i?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val health = i?.getIntExtra(BatteryManager.EXTRA_HEALTH, -1) ?: -1
        val temp = (i?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10f
        val volt = (i?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0) / 1000f
        val tech = i?.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY) ?: "—"
        val plugged = i?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
        Triple(level * 100 / scale.coerceAtLeast(1), status, listOf(
            "Status" to when (status) {
                BatteryManager.BATTERY_STATUS_CHARGING -> "Charging"
                BatteryManager.BATTERY_STATUS_FULL -> "Full"
                BatteryManager.BATTERY_STATUS_DISCHARGING -> "Discharging"
                BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "Not charging"
                else -> "Unknown"
            },
            "Health" to when (health) {
                BatteryManager.BATTERY_HEALTH_GOOD -> "Good"
                BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Overheating"
                BatteryManager.BATTERY_HEALTH_DEAD -> "Dead"
                BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Over voltage"
                BatteryManager.BATTERY_HEALTH_COLD -> "Cold"
                else -> "Unknown"
            },
            "Temperature" to "${fmt(temp.toDouble(), 1)} °C",
            "Voltage" to "${fmt(volt.toDouble(), 2)} V",
            "Technology" to tech,
            "Plugged into" to when (plugged) {
                BatteryManager.BATTERY_PLUGGED_AC -> "Wall charger"
                BatteryManager.BATTERY_PLUGGED_USB -> "USB"
                BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Wireless"
                else -> "Not plugged in"
            }
        ))
    }
    ToolScaffold(tool, onBack) {
        ToolCard {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Box(contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        progress = { info.first / 100f }, modifier = Modifier.size(170.dp),
                        strokeWidth = 14.dp, color = if (info.first <= 20) Color(0xFFE53935) else Color(0xFF43A047),
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("${info.first}%", fontSize = 42.sp, fontWeight = FontWeight.ExtraBold)
                        if (info.second == BatteryManager.BATTERY_STATUS_CHARGING)
                            Icon(Icons.Rounded.Bolt, contentDescription = "Charging", tint = Color(0xFFFFB300))
                    }
                }
            }
        }
        ToolCard { info.third.forEach { (k, v) -> InfoRow(k, v) } }
        NoteText("Updates every few seconds. Android doesn't expose exact battery wear (cycle count) to apps, so health is the system's own verdict.")
    }
}

// ---------------- Screen / Vibration / World clock ----------------
@Composable
private fun ScreenTestTool(tool: SolutionTool, onBack: () -> Unit) {
    var test by remember { mutableIntStateOf(-1) }
    val colors = listOf(
        "White" to Color.White, "Black" to Color.Black, "Red" to Color.Red,
        "Green" to Color.Green, "Blue" to Color.Blue, "Grey" to Color.Gray
    )
    if (test >= 0) {
        com.blacklabs.linkbin.InnerBackHandler { test = -1 }
        Box(Modifier.fillMaxSize().background(colors[test].second).clickable {
            test = if (test + 1 < colors.size) test + 1 else -1
        }, contentAlignment = Alignment.BottomCenter) {
            Text("${colors[test].first} — tap for next, look for dead pixels or tint",
                color = if (test == 0) Color.Gray else Color.White.copy(alpha = 0.8f),
                modifier = Modifier.padding(24.dp), textAlign = TextAlign.Center)
        }
        return
    }
    var touchPoints by remember { mutableStateOf(listOf<Offset>()) }
    ToolScaffold(tool, onBack) {
        NoteText("Full-screen solid colours reveal dead pixels, burn-in and backlight bleed. Tap to step through them.")
        BigButton("Start colour test", Icons.Rounded.Palette) { test = 0 }
        ToolCard {
            Text("Touch test — draw on the pad", fontWeight = FontWeight.Bold)
            Canvas(Modifier.fillMaxWidth().height(300.dp).clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF102027))
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { touchPoints = touchPoints + it },
                        onDrag = { change, _ -> touchPoints = (touchPoints + change.position).takeLast(600) }
                    )
                }
                ) {
                touchPoints.forEach { if (it.x >= 0) drawCircle(Color(0xFF3FC4B2), radius = 13f, center = it) }
            }
            NoteText("Drag to draw — gaps or dead spots mean touch problems.")
            OutlinedButton(onClick = { touchPoints = emptyList() }, Modifier.fillMaxWidth()) { Text("Clear pad") }
        }
    }
}


@Composable
private fun VibrationTool(tool: SolutionTool, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val has = remember {
        runCatching {
            val v: Vibrator = if (Build.VERSION.SDK_INT >= 31)
                (ctx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
            else @Suppress("DEPRECATION") ctx.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            v.hasVibrator()
        }.getOrDefault(false)
    }
    ToolScaffold(tool, onBack) {
        if (!has) NoteText("No vibration motor was reported by this device.")
        BigButton("Short buzz", Icons.Rounded.Vibration) { vibrate(ctx, longArrayOf(0, 200)) }
        BigButton("Long buzz", Icons.Rounded.Vibration) { vibrate(ctx, longArrayOf(0, 1000)) }
        BigButton("Pulse pattern", Icons.Rounded.GraphicEq) {
            vibrate(ctx, longArrayOf(0, 150, 100, 150, 100, 150, 100, 600))
        }
        BigButton("Heartbeat", Icons.Rounded.Favorite) {
            vibrate(ctx, longArrayOf(0, 120, 120, 220, 500, 120, 120, 220))
        }
        NoteText("If nothing happens, check that vibration is enabled in Android Settings → Sound & vibration, and that Do Not Disturb is off.")
    }
}

@Composable
private fun WorldClockTool(tool: SolutionTool, onBack: () -> Unit) {
    var tick by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { tick = System.currentTimeMillis(); delay(1000) } }
    val cities = listOf(
        "Karachi" to "Asia/Karachi", "Dubai" to "Asia/Dubai", "London" to "Europe/London",
        "New York" to "America/New_York", "Los Angeles" to "America/Los_Angeles",
        "Toronto" to "America/Toronto", "Paris" to "Europe/Paris", "Istanbul" to "Europe/Istanbul",
        "Riyadh" to "Asia/Riyadh", "Delhi" to "Asia/Kolkata", "Singapore" to "Asia/Singapore",
        "Tokyo" to "Asia/Tokyo", "Sydney" to "Australia/Sydney", "Auckland" to "Pacific/Auckland"
    )
    ToolScaffold(tool, onBack) {
        ToolCard {
            Text("Your time", fontWeight = FontWeight.Bold)
            Text(SimpleDateFormat("EEE, d MMM yyyy · h:mm:ss a", Locale.getDefault()).format(Date(tick)),
                fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
            Text(TimeZone.getDefault().id, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        cities.forEach { (city, zone) ->
            val fmt = SimpleDateFormat("h:mm a · EEE d MMM", Locale.getDefault())
            fmt.timeZone = TimeZone.getTimeZone(zone)
            ToolCard { InfoRow(city, fmt.format(Date(tick))) }
        }
    }
}
