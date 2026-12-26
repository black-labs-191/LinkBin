package com.blacklabs.linkbin.ui.solution

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay
import kotlin.math.*

@Composable
internal fun SensorToolScreen(tool: SolutionTool, onBack: () -> Unit) {
    when (tool.id) {
        "compass" -> CompassTool(tool, onBack)
        "ruler" -> RulerTool(tool, onBack)
        "bubble_level" -> BubbleLevelTool(tool, onBack)
        "protractor" -> ProtractorTool(tool, onBack)
        "lux_meter" -> LuxTool(tool, onBack)
        "metal_detector" -> MetalTool(tool, onBack)
        "altitude" -> AltitudeTool(tool, onBack)
        "speedometer" -> SpeedometerTool(tool, onBack)
        "gps_coordinates" -> GpsTool(tool, onBack)
        "step_counter" -> StepTool(tool, onBack)
        "breathing" -> BreathingTool(tool, onBack)
        else -> ToolScaffold(tool, onBack) { NoteText("Unavailable.") }
    }
}

// ---------- shared sensor / permission helpers ----------
@Composable
internal fun rememberSensorValues(type: Int): State<FloatArray?> {
    val ctx = LocalContext.current
    val state = remember { mutableStateOf<FloatArray?>(null) }
    DisposableEffect(type) {
        val sm = ctx.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val sensor = sm.getDefaultSensor(type)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) { state.value = e.values.clone() }
            override fun onAccuracyChanged(s: Sensor?, a: Int) {}
        }
        if (sensor != null) sm.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        onDispose { sm.unregisterListener(listener) }
    }
    return state
}

internal fun hasSensor(ctx: Context, type: Int): Boolean =
    (ctx.getSystemService(Context.SENSOR_SERVICE) as SensorManager).getDefaultSensor(type) != null

@Composable
internal fun rememberPermission(permission: String): Pair<Boolean, () -> Unit> {
    val ctx = LocalContext.current
    var granted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(ctx, permission) == PackageManager.PERMISSION_GRANTED)
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    // Allowed from Android Settings while LinkBin was backgrounded: pick it
    // up on resume instead of keeping the "Permission needed" gate up.
    com.blacklabs.linkbin.ui.common.OnResumeEffect {
        granted = ContextCompat.checkSelfPermission(ctx, permission) == PackageManager.PERMISSION_GRANTED
    }
    return granted to { launcher.launch(permission) }
}

@Composable
internal fun PermissionGate(
    permission: String, why: String, content: @Composable () -> Unit
) {
    val (granted, request) = rememberPermission(permission)
    LaunchedEffect(Unit) { if (!granted) request() }
    if (granted) content() else ToolCard {
        Text("Permission needed", fontWeight = FontWeight.Bold, fontSize = 17.sp)
        NoteText(why)
        BigButton("Allow permission", Icons.Rounded.LockOpen) { request() }
    }
}

@Composable
internal fun rememberLocation(): State<Location?> {
    val ctx = LocalContext.current
    val state = remember { mutableStateOf<Location?>(null) }
    DisposableEffect(Unit) {
        val lm = ctx.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val listener = object : LocationListener {
            override fun onLocationChanged(loc: Location) { state.value = loc }
            @Deprecated("deprecated") override fun onStatusChanged(p: String?, s: Int, e: Bundle?) {}
            override fun onProviderEnabled(p: String) {}
            override fun onProviderDisabled(p: String) {}
        }
        runCatching {
            listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER).forEach { p ->
                if (lm.isProviderEnabled(p)) {
                    lm.getLastKnownLocation(p)?.let { if (state.value == null) state.value = it }
                    lm.requestLocationUpdates(p, 1000L, 0f, listener)
                }
            }
        }
        onDispose { runCatching { lm.removeUpdates(listener) } }
    }
    return state
}

// ---------------- Compass ----------------
@Composable
private fun CompassTool(tool: SolutionTool, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val accel = rememberSensorValues(Sensor.TYPE_ACCELEROMETER)
    val magnet = rememberSensorValues(Sensor.TYPE_MAGNETIC_FIELD)
    var azimuth by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(accel.value, magnet.value) {
        val a = accel.value; val m = magnet.value
        if (a != null && m != null) {
            val r = FloatArray(9); val o = FloatArray(3)
            if (SensorManager.getRotationMatrix(r, null, a, m)) {
                SensorManager.getOrientation(r, o)
                var deg = Math.toDegrees(o[0].toDouble()).toFloat()
                if (deg < 0) deg += 360f
                // smooth, handling the 359->0 wrap
                var diff = deg - azimuth
                if (diff > 180) diff -= 360; if (diff < -180) diff += 360
                azimuth = (azimuth + diff * 0.25f + 360f) % 360f
            }
        }
    }
    val dirs = listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
    val dir = dirs[((azimuth + 22.5f) / 45f).toInt() % 8]
    ToolScaffold(tool, onBack) {
        if (!hasSensor(ctx, Sensor.TYPE_MAGNETIC_FIELD)) {
            NoteText("This phone has no magnetometer, so a real compass isn't possible on it.")
            return@ToolScaffold
        }
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(300.dp)) {
                val c = center; val radius = size.minDimension / 2
                drawCircle(Color(0xFF102027), radius)
                drawCircle(Color(0xFF12857A), radius, style = Stroke(4f))
                rotate(-azimuth, c) {
                    for (deg in 0 until 360 step 15) {
                        val rad = Math.toRadians(deg.toDouble())
                        val major = deg % 90 == 0
                        val inner = radius * if (major) 0.78f else 0.88f
                        drawLine(
                            if (deg == 0) Color(0xFFE53935) else Color.White.copy(alpha = 0.75f),
                            Offset(c.x + inner * sin(rad).toFloat(), c.y - inner * cos(rad).toFloat()),
                            Offset(c.x + radius * 0.95f * sin(rad).toFloat(), c.y - radius * 0.95f * cos(rad).toFloat()),
                            strokeWidth = if (major) 5f else 2.5f, cap = StrokeCap.Round
                        )
                    }
                    // north needle
                    drawLine(Color(0xFFE53935), c, Offset(c.x, c.y - radius * 0.72f), 9f, StrokeCap.Round)
                    drawLine(Color.White.copy(alpha = 0.85f), c, Offset(c.x, c.y + radius * 0.72f), 9f, StrokeCap.Round)
                }
                drawCircle(Color(0xFFE0A100), 13f, c)
                // fixed top marker
                drawLine(Color(0xFFE0A100), Offset(c.x, c.y - radius), Offset(c.x, c.y - radius * 0.9f), 8f, StrokeCap.Round)
            }
        }
        Text("${azimuth.roundToInt()}° $dir", fontSize = 40.sp, fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        NoteText("Hold the phone flat, away from metal and magnets. Wave it in a figure-8 to calibrate. Magnetic north can differ from true north by a few degrees depending on where you live.")
    }
}

// ---------------- Ruler ----------------
@Composable
private fun RulerTool(tool: SolutionTool, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val store = remember { SolutionStore(ctx) }
    var unit by remember { mutableIntStateOf(0) } // 0 cm, 1 inch
    var calib by remember { mutableFloatStateOf(store.get("ruler_calib", "1.0").toFloatOrNull() ?: 1f) }
    val density = LocalDensity.current
    val dm = ctx.resources.displayMetrics
    // physical px per cm from xdpi, corrected by user calibration
    val pxPerCm = dm.xdpi / 2.54f * calib
    ToolScaffold(tool, onBack) {
        ChipsRow(listOf("Centimetres", "Inches"), unit) { unit = it }
        ToolCard {
            Canvas(Modifier.fillMaxWidth().height(430.dp)) {
                val stepMm = if (unit == 0) 1f else 25.4f / 16f
                val totalSteps = (size.height / (pxPerCm / 10f * stepMm)).toInt()
                for (i in 0..totalSteps) {
                    val y = i * (pxPerCm / 10f * stepMm)
                    val major = if (unit == 0) i % 10 == 0 else i % 16 == 0
                    val mid = if (unit == 0) i % 5 == 0 else i % 8 == 0
                    val len = when { major -> size.width * 0.42f; mid -> size.width * 0.28f; else -> size.width * 0.17f }
                    drawLine(if (major) Color(0xFF12857A) else Color.Gray,
                        Offset(0f, y), Offset(len, y), strokeWidth = if (major) 3.5f else 2f)
                    drawLine(if (major) Color(0xFFD9561A) else Color.Gray,
                        Offset(size.width, y), Offset(size.width - len, y), strokeWidth = if (major) 3.5f else 2f)
                }
            }
            NoteText(if (unit == 0) "Long teal marks are whole centimetres; small marks are millimetres."
            else "Long marks are whole inches; small marks are 1/16 inch.")
        }
        ToolCard {
            Text("Calibration", fontWeight = FontWeight.Bold)
            NoteText("Phone screens report their size approximately. Hold a real ruler or bank card (85.6 mm wide) against the marks and adjust until they match.")
            SliderRow("Scale", calib, 0.8f..1.25f, "${(calib * 100).roundToInt()}%") {
                calib = it; store.put("ruler_calib", it.toString())
            }
            NoteText("Screen: ${dm.widthPixels}×${dm.heightPixels}px · reported ${dm.xdpi.roundToInt()} dpi horizontal.")
        }
    }
}

// ---------------- Bubble level / Protractor ----------------
@Composable
private fun BubbleLevelTool(tool: SolutionTool, onBack: () -> Unit) {
    val accel = rememberSensorValues(Sensor.TYPE_ACCELEROMETER)
    val v = accel.value
    val x = v?.get(0) ?: 0f; val y = v?.get(1) ?: 0f; val z = v?.get(2) ?: 9.81f
    val roll = Math.toDegrees(atan2(x.toDouble(), z.toDouble()))
    val pitch = Math.toDegrees(atan2(y.toDouble(), z.toDouble()))
    val level = abs(roll) < 1.0 && abs(pitch) < 1.0
    ToolScaffold(tool, onBack) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(290.dp)) {
                val c = center; val radius = size.minDimension / 2
                drawCircle(if (level) Color(0xFF2E7D32) else Color(0xFF102027), radius)
                drawCircle(Color.White.copy(alpha = 0.35f), radius * 0.32f, c, style = Stroke(3f))
                drawCircle(Color.White.copy(alpha = 0.2f), radius * 0.62f, c, style = Stroke(2f))
                drawLine(Color.White.copy(alpha = 0.25f), Offset(c.x - radius, c.y), Offset(c.x + radius, c.y), 2f)
                drawLine(Color.White.copy(alpha = 0.25f), Offset(c.x, c.y - radius), Offset(c.x, c.y + radius), 2f)
                val bx = c.x + (x / 9.81f).coerceIn(-1f, 1f) * radius * 0.78f
                val by = c.y - (y / 9.81f).coerceIn(-1f, 1f) * radius * 0.78f
                drawCircle(Color(0xFFFFC107), radius * 0.17f, Offset(bx, by))
                drawCircle(Color.White.copy(alpha = 0.65f), radius * 0.06f, Offset(bx - radius * 0.05f, by - radius * 0.05f))
            }
        }
        Text(if (level) "LEVEL ✓" else "Not level", fontSize = 30.sp, fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
            color = if (level) Color(0xFF2E7D32) else MaterialTheme.colorScheme.onBackground)
        ToolCard {
            InfoRow("Side-to-side tilt", "${fmt(roll, 1)}°")
            InfoRow("Front-to-back tilt", "${fmt(pitch, 1)}°")
        }
        NoteText("Lay the phone flat on the surface. Centre the bubble in the inner ring. Phone cases with bumps will throw it off.")
    }
}

@Composable
private fun ProtractorTool(tool: SolutionTool, onBack: () -> Unit) {
    val accel = rememberSensorValues(Sensor.TYPE_ACCELEROMETER)
    val v = accel.value
    val x = v?.get(0) ?: 0f; val y = v?.get(1) ?: 0f
    val angle = Math.toDegrees(atan2(x.toDouble(), y.toDouble())).absoluteValue
    var frozen by remember { mutableStateOf<Double?>(null) }
    ToolScaffold(tool, onBack) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(290.dp)) {
                val c = center; val radius = size.minDimension / 2
                drawArc(Color(0xFF102027), 180f, 180f, true, Offset(c.x - radius, c.y - radius),
                    androidx.compose.ui.geometry.Size(radius * 2, radius * 2))
                for (deg in 0..180 step 10) {
                    val rad = Math.toRadians(deg.toDouble())
                    val major = deg % 30 == 0
                    val inner = radius * if (major) 0.8f else 0.9f
                    drawLine(Color.White.copy(alpha = 0.8f),
                        Offset(c.x - inner * cos(rad).toFloat(), c.y - inner * sin(rad).toFloat()),
                        Offset(c.x - radius * 0.97f * cos(rad).toFloat(), c.y - radius * 0.97f * sin(rad).toFloat()),
                        if (major) 4f else 2f)
                }
                val rad = Math.toRadians(angle)
                drawLine(Color(0xFFFF8A3D), c,
                    Offset(c.x - radius * 0.88f * cos(rad).toFloat(), c.y - radius * 0.88f * sin(rad).toFloat()),
                    7f, StrokeCap.Round)
                drawCircle(Color(0xFFE0A100), 12f, c)
            }
        }
        Text("${fmt(frozen ?: angle, 1)}°", fontSize = 44.sp, fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        BigButton(if (frozen == null) "Freeze reading" else "Unfreeze", Icons.Rounded.AcUnit) {
            frozen = if (frozen == null) angle else null
        }
        NoteText("Stand the phone on its long edge against the slope or ramp you want to measure. 0° is upright, 90° is flat on its side.")
    }
}

// ---------------- Lux / Metal / Altitude ----------------
@Composable
private fun LuxTool(tool: SolutionTool, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val light = rememberSensorValues(Sensor.TYPE_LIGHT)
    val lux = light.value?.get(0) ?: 0f
    val desc = when {
        lux < 1 -> "Near darkness"; lux < 10 -> "Very dim (night light)"
        lux < 50 -> "Dim room"; lux < 200 -> "Living room light"
        lux < 500 -> "Bright office"; lux < 1000 -> "Overcast daylight"
        lux < 10000 -> "Daylight, shaded"; lux < 30000 -> "Bright daylight"
        else -> "Direct sunlight"
    }
    ToolScaffold(tool, onBack) {
        if (!hasSensor(ctx, Sensor.TYPE_LIGHT)) {
            NoteText("This phone has no ambient light sensor, so lux can't be measured.")
            return@ToolScaffold
        }
        ResultCard("Ambient light", "${fmt(lux.toDouble(), 0)} lux", desc)
        ToolCard {
            LinearProgressIndicator(
                progress = { (log10(lux + 1.0) / 5.0).toFloat().coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(14.dp).clip(RoundedCornerShape(8.dp))
            )
            InfoRow("Moonlight", "≈ 0.1 lux"); InfoRow("Living room", "≈ 50 lux")
            InfoRow("Office", "≈ 400 lux"); InfoRow("Overcast day", "≈ 1,000 lux")
            InfoRow("Direct sun", "≈ 100,000 lux")
        }
        NoteText("Uses the same sensor that auto-adjusts screen brightness — usually near the earpiece. It's a good guide, not a lab instrument.")
    }
}

@Composable
private fun MetalTool(tool: SolutionTool, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val magnet = rememberSensorValues(Sensor.TYPE_MAGNETIC_FIELD)
    val v = magnet.value
    val total = if (v != null) sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]).toDouble() else 0.0
    var baseline by remember { mutableStateOf<Double?>(null) }
    val delta = baseline?.let { total - it }
    LaunchedEffect(total) {
        if (delta != null && abs(delta) > 25) vibrate(ctx, longArrayOf(0, 60))
    }
    ToolScaffold(tool, onBack) {
        if (!hasSensor(ctx, Sensor.TYPE_MAGNETIC_FIELD)) {
            NoteText("This phone has no magnetometer, so metal detection isn't possible.")
            return@ToolScaffold
        }
        ResultCard("Magnetic field", "${fmt(total, 1)} µT",
            when {
                delta == null -> "Earth's normal field is about 25–65 µT"
                abs(delta) < 8 -> "Nothing unusual nearby"
                abs(delta) < 25 -> "Something magnetic is close…"
                else -> "Strong magnetic object nearby!"
            })
        ToolCard {
            if (v != null) {
                InfoRow("X axis", "${fmt(v[0].toDouble(), 1)} µT")
                InfoRow("Y axis", "${fmt(v[1].toDouble(), 1)} µT")
                InfoRow("Z axis", "${fmt(v[2].toDouble(), 1)} µT")
            }
            if (delta != null) InfoRow("Change from baseline", "${if (delta >= 0) "+" else ""}${fmt(delta, 1)} µT")
        }
        BigButton(if (baseline == null) "Set baseline here" else "Reset baseline", Icons.Rounded.Radar) {
            baseline = if (baseline == null) total else null
        }
        NoteText("Sweep the phone slowly over walls or ground. Steel, iron and magnets disturb the field and make the reading jump (and the phone buzz). It can't find non-magnetic metals like copper or gold, and range is only a few centimetres.")
    }
}

@Composable
private fun AltitudeTool(tool: SolutionTool, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val pressure = rememberSensorValues(Sensor.TYPE_PRESSURE)
    val hpa = pressure.value?.get(0)
    var seaLevel by remember { mutableStateOf("1013.25") }
    ToolScaffold(tool, onBack) {
        if (!hasSensor(ctx, Sensor.TYPE_PRESSURE)) {
            NoteText("This phone has no barometer, so pressure-based altitude isn't available. GPS Coordinates shows GPS altitude instead.")
            return@ToolScaffold
        }
        if (hpa != null) {
            val p0 = seaLevel.toDoubleOrNull() ?: 1013.25
            val alt = SensorManager.getAltitude(p0.toFloat(), hpa)
            ResultCard("Altitude", "${fmt(alt.toDouble(), 0)} m",
                "${fmt(alt * 3.28084, 0)} ft · air pressure ${fmt(hpa.toDouble(), 1)} hPa")
        }
        NumField("Sea-level pressure today (hPa)", seaLevel, { seaLevel = it })
        NoteText("Weather changes air pressure, so altitude drifts. Enter today's sea-level pressure from a weather app for a much better reading. Great for seeing floor-to-floor changes (about 0.12 hPa per metre).")
    }
}

// ---------------- GPS: speedometer + coordinates ----------------
@Composable
private fun SpeedometerTool(tool: SolutionTool, onBack: () -> Unit) {
    ToolScaffold(tool, onBack) {
        PermissionGate(Manifest.permission.ACCESS_FINE_LOCATION,
            "GPS speed needs location permission. Your position is only used on this phone.") {
            val loc by rememberLocation()
            var unit by remember { mutableIntStateOf(0) }
            var maxSpeed by remember { mutableFloatStateOf(0f) }
            val kmh = (loc?.speed ?: 0f) * 3.6f
            LaunchedEffect(kmh) { if (kmh > maxSpeed) maxSpeed = kmh }
            ChipsRow(listOf("km/h", "mph"), unit) { unit = it }
            val shown = if (unit == 0) kmh else kmh * 0.621371f
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Canvas(Modifier.size(290.dp)) {
                    val c = center; val radius = size.minDimension / 2
                    drawArc(Color(0xFF102027), 135f, 270f, true,
                        Offset(c.x - radius, c.y - radius),
                        androidx.compose.ui.geometry.Size(radius * 2, radius * 2))
                    val frac = (shown / 160f).coerceIn(0f, 1f)
                    drawArc(Color(0xFF12857A), 135f, 270f * frac, false,
                        Offset(c.x - radius * 0.88f, c.y - radius * 0.88f),
                        androidx.compose.ui.geometry.Size(radius * 1.76f, radius * 1.76f),
                        style = Stroke(20f, cap = StrokeCap.Round))
                    val ang = Math.toRadians(135.0 + 270.0 * frac)
                    drawLine(Color(0xFFFF8A3D), c,
                        Offset(c.x + radius * 0.72f * cos(ang).toFloat(), c.y + radius * 0.72f * sin(ang).toFloat()),
                        8f, StrokeCap.Round)
                    drawCircle(Color.White, 12f, c)
                }
            }
            Text("${shown.roundToInt()} ${if (unit == 0) "km/h" else "mph"}",
                fontSize = 44.sp, fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            ToolCard {
                InfoRow("Top speed this session",
                    "${fmt((if (unit == 0) maxSpeed else maxSpeed * 0.621371f).toDouble(), 0)} ${if (unit == 0) "km/h" else "mph"}")
                InfoRow("GPS accuracy", loc?.let { "±${fmt(it.accuracy.toDouble(), 0)} m" } ?: "waiting for GPS…")
            }
            OutlinedButton(onClick = { maxSpeed = 0f }, Modifier.fillMaxWidth()) { Text("Reset top speed") }
            NoteText("Works best outdoors with a clear sky view. Don't use while driving — let a passenger hold the phone.")
        }
    }
}

@Composable
private fun GpsTool(tool: SolutionTool, onBack: () -> Unit) {
    val ctx = LocalContext.current
    ToolScaffold(tool, onBack) {
        PermissionGate(Manifest.permission.ACCESS_FINE_LOCATION,
            "Showing your coordinates needs location permission. Nothing is sent anywhere.") {
            val loc by rememberLocation()
            val l = loc
            if (l == null) {
                ToolCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(26.dp)); Spacer(Modifier.width(14.dp))
                        Text("Waiting for a GPS fix… go near a window or outside.")
                    }
                }
            } else {
                ResultCard("You are at", "${fmt(l.latitude, 6)}, ${fmt(l.longitude, 6)}",
                    "accuracy ±${fmt(l.accuracy.toDouble(), 0)} m")
                ToolCard {
                    InfoRow("Latitude", fmt(l.latitude, 6))
                    InfoRow("Longitude", fmt(l.longitude, 6))
                    if (l.hasAltitude()) InfoRow("GPS altitude", "${fmt(l.altitude, 0)} m")
                    if (l.hasBearing()) InfoRow("Heading", "${fmt(l.bearing.toDouble(), 0)}°")
                    if (l.hasSpeed()) InfoRow("Speed", "${fmt(l.speed * 3.6, 1)} km/h")
                    InfoRow("Source", l.provider ?: "—")
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(onClick = { ctx.copyText("coords", "${l.latitude}, ${l.longitude}") },
                        Modifier.weight(1f)) { Text("Copy") }
                    Button(onClick = { ctx.shareText("My location: https://maps.google.com/?q=${l.latitude},${l.longitude}") },
                        Modifier.weight(1f)) { Text("Share") }
                }
            }
        }
    }
}

// ---------------- Steps ----------------
@Composable
private fun StepTool(tool: SolutionTool, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val store = remember { SolutionStore(ctx) }
    val today = remember {
        java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())
    }
    var base by remember { mutableStateOf<Float?>(null) }
    var session by remember { mutableIntStateOf(0) }
    val savedToday = remember { store.get("steps_$today", "0").toIntOrNull() ?: 0 }
    val needsPerm = Build.VERSION.SDK_INT >= 29
    ToolScaffold(tool, onBack) {
        if (!hasSensor(ctx, Sensor.TYPE_STEP_COUNTER)) {
            NoteText("This phone has no step-counter sensor, so steps can't be counted reliably.")
            return@ToolScaffold
        }
        val content: @Composable () -> Unit = {
            val steps = rememberSensorValues(Sensor.TYPE_STEP_COUNTER)
            LaunchedEffect(steps.value) {
                val total = steps.value?.get(0) ?: return@LaunchedEffect
                if (base == null) base = total
                session = (total - (base ?: total)).toInt().coerceAtLeast(0)
                store.put("steps_$today", (savedToday + session).toString())
            }
            val todayTotal = savedToday + session
            ResultCard("Steps today", fmt(todayTotal.toDouble(), 0),
                "≈ ${fmt(todayTotal * 0.000762, 2)} km · ≈ ${fmt(todayTotal * 0.04, 0)} kcal")
            ToolCard {
                LinearProgressIndicator(
                    progress = { (todayTotal / 10000f).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(14.dp).clip(RoundedCornerShape(8.dp))
                )
                InfoRow("Daily goal", "10,000 steps")
                InfoRow("Progress", "${(todayTotal * 100 / 10000).coerceAtMost(100)}%")
                InfoRow("This session", "$session steps")
            }
            NoteText("Keep the phone in your pocket. Counting happens while this screen is open and is added to today's saved total.")
        }
        if (needsPerm) {
            PermissionGate(Manifest.permission.ACTIVITY_RECOGNITION,
                "Counting steps needs the physical-activity permission on this Android version.") { content() }
        } else content()
    }
}

// ---------------- Breathing ----------------
@Composable
private fun BreathingTool(tool: SolutionTool, onBack: () -> Unit) {
    val ctx = LocalContext.current
    var running by remember { mutableStateOf(false) }
    var phase by remember { mutableStateOf("Ready") }
    var scaleTarget by remember { mutableFloatStateOf(0.55f) }
    var cycles by remember { mutableIntStateOf(0) }
    var pattern by remember { mutableIntStateOf(0) } // 0 = 4-4-4-4 box, 1 = 4-7-8
    val scale by animateFloatAsState(scaleTarget, tween(1000), label = "breath")
    LaunchedEffect(running, pattern) {
        if (!running) { phase = "Ready"; scaleTarget = 0.55f; return@LaunchedEffect }
        val phases = if (pattern == 0)
            listOf(Triple("Breathe in", 4, 1f), Triple("Hold", 4, 1f), Triple("Breathe out", 4, 0.55f), Triple("Hold", 4, 0.55f))
        else
            listOf(Triple("Breathe in", 4, 1f), Triple("Hold", 7, 1f), Triple("Breathe out slowly", 8, 0.55f))
        while (running) {
            for ((name, secs, target) in phases) {
                if (!running) break
                phase = name
                // animate over the phase duration in 1s steps toward target
                val start = scaleTarget
                for (s in 1..secs) {
                    if (!running) break
                    scaleTarget = start + (target - start) * s / secs
                    delay(1000)
                }
                vibrate(ctx, longArrayOf(0, 40))
            }
            if (running) cycles++
        }
    }
    ToolScaffold(tool, onBack) {
        ChipsRow(listOf("Box breathing 4·4·4·4", "Relaxing 4·7·8"), pattern) { pattern = it; running = false }
        Box(Modifier.fillMaxWidth().height(320.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.size((260 * scale).dp).clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)),
                contentAlignment = Alignment.Center) {
                Text(phase, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 19.sp,
                    textAlign = TextAlign.Center, modifier = Modifier.padding(18.dp))
            }
        }
        if (cycles > 0) Text("Completed cycles: $cycles", textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(), fontWeight = FontWeight.SemiBold)
        BigButton(if (running) "Stop" else "Start breathing",
            if (running) Icons.Rounded.Stop else Icons.Rounded.PlayArrow) { running = !running }
        NoteText("Follow the circle: grow = breathe in, shrink = breathe out. A gentle buzz marks each phase change. Stop if you feel dizzy.")
    }
}
