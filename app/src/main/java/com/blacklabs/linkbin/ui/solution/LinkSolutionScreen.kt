package com.blacklabs.linkbin.ui.solution

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import com.blacklabs.linkbin.ui.common.AlertDialog
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File

/**
 * LinkSolution — 100+ offline utilities inside LinkBin Tools.
 *
 * Entry point for the coordinator:
 *   LinkSolutionScreen(onBack = { ... }, onOpenExistingTool = { key -> ... })
 *
 * [onOpenExistingTool] receives one of these stable keys for tools that already
 * exist elsewhere in LinkBin (the coordinator maps each key to its screen):
 *   "photo_editor", "video_editor", "word_editor", "excel_editor", "pdf_editor",
 *   "ppt_editor", "explorer", "speed_test", "passwords", "cleaner", "browser",
 *   "app_clone", "link_share"
 * Every other tool is implemented inside this package. Recents + shortcuts are
 * persisted to filesDir/linksolution_state.txt (no Prefs.kt changes needed).
 */

enum class SolutionCategory(val label: String, val icon: ImageVector) {
    ALL("All", Icons.Rounded.Apps),
    NETWORK("Network", Icons.Rounded.Wifi),
    BASIC("Basic", Icons.Rounded.Build),
    CAMERA("Camera", Icons.Rounded.PhotoCamera),
    HEALTH("Health", Icons.Rounded.HealthAndSafety),
    MEASURE("Measure", Icons.Rounded.Straighten),
    EDITORS("Editors", Icons.Rounded.Movie),
    AUDIO("Audio", Icons.Rounded.Headphones),
    EXTRAS("Extras", Icons.Rounded.Extension)
}

private fun categoryColors(cat: SolutionCategory): List<Color> = when (cat) {
    SolutionCategory.ALL -> listOf(Color(0xFF12857A), Color(0xFF0B4F4A))
    SolutionCategory.NETWORK -> listOf(Color(0xFF2196F3), Color(0xFF0D47A1))
    SolutionCategory.BASIC -> listOf(Color(0xFFFF8A3D), Color(0xFFD9561A))
    SolutionCategory.CAMERA -> listOf(Color(0xFFEC407A), Color(0xFFAD1457))
    SolutionCategory.HEALTH -> listOf(Color(0xFFE53935), Color(0xFF8E24AA))
    SolutionCategory.MEASURE -> listOf(Color(0xFF00ACC1), Color(0xFF006064))
    SolutionCategory.EDITORS -> listOf(Color(0xFF5C6BC0), Color(0xFF283593))
    SolutionCategory.AUDIO -> listOf(Color(0xFF00BFA5), Color(0xFF00695C))
    SolutionCategory.EXTRAS -> listOf(Color(0xFFAB47BC), Color(0xFF6A1B9A))
}

data class SolutionTool(
    val id: String,
    val name: String,
    val desc: String,
    val category: SolutionCategory,
    val icon: ImageVector,
    val colors: List<Color>,
    val existingKey: String? = null,
    val popular: Int = 0
)

private fun t(
    id: String, name: String, desc: String, cat: SolutionCategory, icon: ImageVector,
    c1: Long, c2: Long, existing: String? = null, pop: Int = 0
) = SolutionTool(id, name, desc, cat, icon, listOf(Color(c1), Color(c2)), existing, pop)

val SolutionTools: List<SolutionTool> = listOf(
    // ---- Network / Wi-Fi ----
    t("wifi_info", "Wi-Fi Info", "SSID, signal, link speed, gateway", SolutionCategory.NETWORK, Icons.Rounded.Wifi, 0xFF2196F3, 0xFF0D47A1, pop = 90),
    t("ping", "Ping Test", "Latency to any host", SolutionCategory.NETWORK, Icons.Rounded.NetworkPing, 0xFF00BCD4, 0xFF006064, pop = 70),
    t("ip_info", "IP Info", "Local + public IP address", SolutionCategory.NETWORK, Icons.Rounded.Public, 0xFF3F51B5, 0xFF1A237E, pop = 75),
    t("dns_lookup", "DNS Lookup", "Resolve a hostname to IPs", SolutionCategory.NETWORK, Icons.Rounded.Dns, 0xFF009688, 0xFF004D40),
    t("port_checker", "Port Checker", "Is a TCP port open?", SolutionCategory.NETWORK, Icons.Rounded.SettingsEthernet, 0xFF607D8B, 0xFF263238),
    t("data_usage", "Data Usage", "Bytes sent & received this boot", SolutionCategory.NETWORK, Icons.Rounded.DataUsage, 0xFFFF9800, 0xFFE65100),
    t("speed_test", "Speed Test", "LinkBin internet speed test", SolutionCategory.NETWORK, Icons.Rounded.Speed, 0xFFE91E63, 0xFF880E4F, existing = "speed_test", pop = 95),
    t("browser", "Browser", "LinkBin web browser", SolutionCategory.NETWORK, Icons.Rounded.Language, 0xFF4CAF50, 0xFF1B5E20, existing = "browser", pop = 85),
    t("link_share", "LinkShare", "Share files with nearby devices", SolutionCategory.NETWORK, Icons.Rounded.Share, 0xFF9C27B0, 0xFF4A148C, existing = "link_share", pop = 80),
    // ---- Basic ----
    t("flashlight", "Flashlight", "Camera torch + SOS blink", SolutionCategory.BASIC, Icons.Rounded.FlashlightOn, 0xFFFFC107, 0xFFFF6F00, pop = 98),
    t("qr_generator", "QR Generator", "Make QR codes for anything", SolutionCategory.BASIC, Icons.Rounded.QrCode2, 0xFF212121, 0xFF000000, pop = 92),
    t("qr_scanner", "QR Scanner", "Scan QR & barcodes", SolutionCategory.BASIC, Icons.Rounded.QrCodeScanner, 0xFF455A64, 0xFF102027, pop = 91),
    t("barcode_generator", "Barcode Maker", "Code 128 / EAN-13 barcodes", SolutionCategory.BASIC, Icons.Rounded.ViewWeek, 0xFF795548, 0xFF3E2723),
    t("stopwatch", "Stopwatch", "With lap times", SolutionCategory.BASIC, Icons.Rounded.Timer, 0xFF03A9F4, 0xFF01579B, pop = 88),
    t("timer", "Timer", "Countdown with alarm buzz", SolutionCategory.BASIC, Icons.Rounded.HourglassBottom, 0xFF673AB7, 0xFF311B92, pop = 84),
    t("scientific_calculator", "Calculator", "Scientific calculator", SolutionCategory.BASIC, Icons.Rounded.Calculate, 0xFF37474F, 0xFF000000, pop = 96),
    t("unit_converter", "Unit Converter", "Length, weight, temp & more", SolutionCategory.BASIC, Icons.Rounded.SwapHoriz, 0xFF00897B, 0xFF004D40, pop = 89),
    t("currency_converter", "Currency", "Converter with editable rates", SolutionCategory.BASIC, Icons.Rounded.AttachMoney, 0xFF43A047, 0xFF1B5E20, pop = 82),
    t("notes", "Notes", "Quick scratchpad, auto-saved", SolutionCategory.BASIC, Icons.Rounded.NoteAlt, 0xFFFFB300, 0xFFFF6F00, pop = 78),
    t("tally_counter", "Tally Counter", "Tap to count anything", SolutionCategory.BASIC, Icons.Rounded.AddCircle, 0xFF5E35B1, 0xFF311B92),
    t("checklist", "Checklist", "Simple to-do list", SolutionCategory.BASIC, Icons.Rounded.Checklist, 0xFF26A69A, 0xFF00695C),
    t("device_info", "Device Info", "Model, Android, RAM, CPU", SolutionCategory.BASIC, Icons.Rounded.PhoneAndroid, 0xFF546E7A, 0xFF263238, pop = 72),
    t("battery_info", "Battery Info", "Level, health, temperature", SolutionCategory.BASIC, Icons.Rounded.BatteryChargingFull, 0xFF7CB342, 0xFF33691E, pop = 76),
    t("screen_test", "Screen Test", "Dead-pixel & colour test", SolutionCategory.BASIC, Icons.Rounded.Smartphone, 0xFFEC407A, 0xFF880E4F),
    t("vibration_test", "Vibration Test", "Test the vibration motor", SolutionCategory.BASIC, Icons.Rounded.Vibration, 0xFF8E24AA, 0xFF4A148C),
    t("world_clock", "World Clock", "Time in cities worldwide", SolutionCategory.BASIC, Icons.Rounded.Schedule, 0xFF3949AB, 0xFF1A237E),
    t("explorer", "File Explorer", "LinkBin file manager", SolutionCategory.BASIC, Icons.Rounded.Folder, 0xFFFFA726, 0xFFE65100, existing = "explorer", pop = 94),
    t("passwords", "Passwords", "LinkBin password vault", SolutionCategory.BASIC, Icons.Rounded.Lock, 0xFF00838F, 0xFF004D40, existing = "passwords", pop = 86),
    t("cleaner", "Cleaner", "Free up storage space", SolutionCategory.BASIC, Icons.Rounded.CleaningServices, 0xFF29B6F6, 0xFF0277BD, existing = "cleaner", pop = 87),
    // ---- Camera ----
    t("ascii_cam", "ASCII Cam", "Turn photos into ASCII art", SolutionCategory.CAMERA, Icons.Rounded.Terminal, 0xFF263238, 0xFF000000, pop = 65),
    t("gps_cam", "GPS Cam", "Photo stamped with location", SolutionCategory.CAMERA, Icons.Rounded.GpsFixed, 0xFFD84315, 0xFFBF360C, pop = 68),
    t("magnifier", "Magnifier", "Zoom lens with torch", SolutionCategory.CAMERA, Icons.Rounded.ZoomIn, 0xFF6A1B9A, 0xFF38006B),
    t("mirror", "Mirror", "Front-camera mirror", SolutionCategory.CAMERA, Icons.Rounded.Face, 0xFFAD1457, 0xFF560027),
    t("photo_color_picker", "Colour Picker", "Pick colours from a photo", SolutionCategory.CAMERA, Icons.Rounded.Colorize, 0xFFEF6C00, 0xFFBF360C),
    t("document_scanner", "Doc Scanner", "Scan paper to clean image", SolutionCategory.CAMERA, Icons.Rounded.DocumentScanner, 0xFF1565C0, 0xFF0D47A1, pop = 74),
    t("image_compressor", "Image Compressor", "Shrink photos to share", SolutionCategory.CAMERA, Icons.Rounded.Compress, 0xFF2E7D32, 0xFF1B5E20),
    // ---- Health ----
    t("heart_rate", "Heart Rate", "Measure pulse with camera", SolutionCategory.HEALTH, Icons.Rounded.MonitorHeart, 0xFFE53935, 0xFFB71C1C, pop = 93),
    t("step_counter", "Step Counter", "Count your steps", SolutionCategory.HEALTH, Icons.Rounded.DirectionsWalk, 0xFF00897B, 0xFF004D40, pop = 81),
    t("bmi", "BMI Calculator", "Body mass index & category", SolutionCategory.HEALTH, Icons.Rounded.Scale, 0xFF5E35B1, 0xFF311B92, pop = 79),
    t("bmr_calories", "Calorie Calculator", "BMR & daily calorie needs", SolutionCategory.HEALTH, Icons.Rounded.LocalFireDepartment, 0xFFFF7043, 0xFFBF360C),
    t("water_intake", "Water Intake", "How much water you need", SolutionCategory.HEALTH, Icons.Rounded.WaterDrop, 0xFF29B6F6, 0xFF0277BD),
    t("sleep_calculator", "Sleep Calculator", "Best bed & wake times", SolutionCategory.HEALTH, Icons.Rounded.Bedtime, 0xFF3949AB, 0xFF1A237E),
    t("breathing", "Breathing", "Guided calm breathing", SolutionCategory.HEALTH, Icons.Rounded.SelfImprovement, 0xFF26C6DA, 0xFF006064),
    t("ideal_weight", "Ideal Weight", "Healthy weight range", SolutionCategory.HEALTH, Icons.Rounded.MonitorWeight, 0xFF66BB6A, 0xFF2E7D32),
    t("body_fat", "Body Fat %", "US Navy tape method", SolutionCategory.HEALTH, Icons.Rounded.AccessibilityNew, 0xFFAB47BC, 0xFF6A1B9A),
    // ---- Measure ----
    t("compass", "Compass", "Magnetic compass with heading", SolutionCategory.MEASURE, Icons.Rounded.Explore, 0xFFD32F2F, 0xFF7F0000, pop = 97),
    t("ruler", "Ruler", "On-screen cm / inch ruler", SolutionCategory.MEASURE, Icons.Rounded.Straighten, 0xFF8BC34A, 0xFF33691E, pop = 95),
    t("bubble_level", "Bubble Level", "Level shelves & frames", SolutionCategory.MEASURE, Icons.Rounded.Balance, 0xFF00ACC1, 0xFF006064, pop = 77),
    t("protractor", "Protractor", "Measure tilt angles", SolutionCategory.MEASURE, Icons.Rounded.Architecture, 0xFFFF8F00, 0xFFE65100),
    t("lux_meter", "Light Meter", "Ambient light in lux", SolutionCategory.MEASURE, Icons.Rounded.Lightbulb, 0xFFFDD835, 0xFFF57F17),
    t("metal_detector", "Metal Detector", "Magnetic field strength µT", SolutionCategory.MEASURE, Icons.Rounded.Radar, 0xFF78909C, 0xFF37474F),
    t("altitude", "Altitude", "Height from air pressure", SolutionCategory.MEASURE, Icons.Rounded.Terrain, 0xFF6D4C41, 0xFF3E2723),
    t("speedometer", "Speedometer", "GPS speed in km/h & mph", SolutionCategory.MEASURE, Icons.Rounded.Speed, 0xFF1E88E5, 0xFF0D47A1, pop = 83),
    t("gps_coordinates", "GPS Coordinates", "Latitude, longitude, accuracy", SolutionCategory.MEASURE, Icons.Rounded.MyLocation, 0xFF43A047, 0xFF1B5E20),
    t("area_volume", "Area & Volume", "Shapes, rooms, tanks", SolutionCategory.MEASURE, Icons.Rounded.SquareFoot, 0xFF7E57C2, 0xFF4527A0),
    // ---- Editors ----
    t("photo_editor", "Photo Editor", "Edit & enhance photos", SolutionCategory.EDITORS, Icons.Rounded.Image, 0xFFEC407A, 0xFFAD1457, existing = "photo_editor", pop = 90),
    t("video_editor", "Video Editor", "Trim & edit videos", SolutionCategory.EDITORS, Icons.Rounded.Videocam, 0xFF5C6BC0, 0xFF283593, existing = "video_editor", pop = 85),
    t("word_editor", "Word Editor", "DOCX documents", SolutionCategory.EDITORS, Icons.Rounded.Description, 0xFF1E88E5, 0xFF0D47A1, existing = "word_editor", pop = 80),
    t("excel_editor", "Excel Editor", "Spreadsheets", SolutionCategory.EDITORS, Icons.Rounded.TableChart, 0xFF43A047, 0xFF1B5E20, existing = "excel_editor", pop = 78),
    t("pdf_editor", "PDF Editor", "View & edit PDFs", SolutionCategory.EDITORS, Icons.Rounded.PictureAsPdf, 0xFFE53935, 0xFFB71C1C, existing = "pdf_editor", pop = 82),
    t("ppt_editor", "PPT Editor", "Presentations", SolutionCategory.EDITORS, Icons.Rounded.Slideshow, 0xFFFF7043, 0xFFBF360C, existing = "ppt_editor"),
    t("text_editor", "Text Editor", "Write & save .txt files", SolutionCategory.EDITORS, Icons.Rounded.TextFields, 0xFF546E7A, 0xFF263238),
    t("image_to_pdf", "Image to PDF", "Photos into one PDF", SolutionCategory.EDITORS, Icons.Rounded.Collections, 0xFF8E24AA, 0xFF4A148C, pop = 73),
    t("json_formatter", "JSON Formatter", "Format & validate JSON", SolutionCategory.EDITORS, Icons.Rounded.DataObject, 0xFF00897B, 0xFF004D40),
    // ---- Audio ----
    t("sound_generator", "Sound Generator", "Tones, waves & noise", SolutionCategory.AUDIO, Icons.Rounded.GraphicEq, 0xFF00BFA5, 0xFF00695C, pop = 94),
    t("metronome", "Metronome", "BPM beat keeper", SolutionCategory.AUDIO, Icons.Rounded.MusicNote, 0xFF3949AB, 0xFF1A237E, pop = 71),
    t("audio_recorder", "Voice Recorder", "Record & play back audio", SolutionCategory.AUDIO, Icons.Rounded.Mic, 0xFFE53935, 0xFFB71C1C, pop = 88),
    t("voice_changer", "Voice Changer", "Chipmunk, robot, deep & more", SolutionCategory.AUDIO, Icons.Rounded.RecordVoiceOver, 0xFFAB47BC, 0xFF6A1B9A, pop = 76),
    t("mic_test", "Mic Test", "Live microphone level meter", SolutionCategory.AUDIO, Icons.Rounded.MicNone, 0xFF26A69A, 0xFF00695C),
    t("speaker_test", "Speaker Test", "Left / right channel check", SolutionCategory.AUDIO, Icons.Rounded.VolumeUp, 0xFF5C6BC0, 0xFF283593),
    t("tuner", "Instrument Tuner", "Detect pitch from the mic", SolutionCategory.AUDIO, Icons.Rounded.Tune, 0xFF8D6E63, 0xFF4E342E),
    t("noise_meter", "Noise Meter", "Ambient sound level (approx dB)", SolutionCategory.AUDIO, Icons.Rounded.Hearing, 0xFFFFA726, 0xFFE65100),
    t("text_to_speech", "Text to Speech", "Phone reads your text aloud", SolutionCategory.AUDIO, Icons.Rounded.RecordVoiceOver, 0xFF29B6F6, 0xFF0277BD),
    t("hearing_test", "Hearing Test", "Which frequencies can you hear?", SolutionCategory.AUDIO, Icons.Rounded.HearingDisabled, 0xFF66BB6A, 0xFF2E7D32),
    // ---- Extras ----
    t("emi_calculator", "EMI Calculator", "Loan EMI, interest & total", SolutionCategory.EXTRAS, Icons.Rounded.AccountBalance, 0xFF00897B, 0xFF004D40, pop = 92),
    t("password_generator", "Password Generator", "Strong random passwords", SolutionCategory.EXTRAS, Icons.Rounded.Password, 0xFF37474F, 0xFF000000, pop = 84),
    t("random_number", "Random Number", "Pick numbers in any range", SolutionCategory.EXTRAS, Icons.Rounded.Casino, 0xFF7E57C2, 0xFF4527A0),
    t("coin_flip", "Coin Flip", "Heads or tails?", SolutionCategory.EXTRAS, Icons.Rounded.MonetizationOn, 0xFFFFCA28, 0xFFFF8F00),
    t("dice_roller", "Dice Roller", "Roll 1–6 dice", SolutionCategory.EXTRAS, Icons.Rounded.Casino, 0xFFE53935, 0xFFB71C1C),
    t("color_palette", "Colour Palette", "Harmonies & HEX codes", SolutionCategory.EXTRAS, Icons.Rounded.Palette, 0xFFEC407A, 0xFF6A1B9A),
    t("morse_code", "Morse Code", "Encode, decode, beep & flash", SolutionCategory.EXTRAS, Icons.Rounded.FlashOn, 0xFF455A64, 0xFF102027),
    t("hash_generator", "Hash Generator", "MD5, SHA-1, SHA-256", SolutionCategory.EXTRAS, Icons.Rounded.Tag, 0xFF546E7A, 0xFF263238),
    t("base64_tool", "Base64", "Encode & decode Base64", SolutionCategory.EXTRAS, Icons.Rounded.Code, 0xFF00838F, 0xFF004D40),
    t("age_calculator", "Age Calculator", "Exact age from birth date", SolutionCategory.EXTRAS, Icons.Rounded.Cake, 0xFFAB47BC, 0xFF6A1B9A),
    t("date_calculator", "Date Calculator", "Days between / add days", SolutionCategory.EXTRAS, Icons.Rounded.DateRange, 0xFF42A5F5, 0xFF1565C0),
    t("countdown_days", "Countdown", "Days left to your big day", SolutionCategory.EXTRAS, Icons.Rounded.Event, 0xFFFF7043, 0xFFBF360C),
    t("timezone_converter", "Time Zone Converter", "Convert times between zones", SolutionCategory.EXTRAS, Icons.Rounded.Public, 0xFF26C6DA, 0xFF006064),
    t("percentage_calculator", "Percentage", "% of, increase, difference", SolutionCategory.EXTRAS, Icons.Rounded.Percent, 0xFF9CCC65, 0xFF33691E),
    t("tip_discount", "Tip & Discount", "Split bills, sale prices", SolutionCategory.EXTRAS, Icons.Rounded.Receipt, 0xFFFFB74D, 0xFFE65100),
    t("fuel_calculator", "Fuel Calculator", "Mileage & trip fuel cost", SolutionCategory.EXTRAS, Icons.Rounded.LocalGasStation, 0xFFEF5350, 0xFFB71C1C),
    t("case_converter", "Case Converter", "UPPER, lower, Title & more", SolutionCategory.EXTRAS, Icons.Rounded.TextFormat, 0xFF5C6BC0, 0xFF283593),
    t("word_counter", "Word Counter", "Words, characters, sentences", SolutionCategory.EXTRAS, Icons.Rounded.Abc, 0xFF26A69A, 0xFF00695C),
    t("text_repeater", "Text Repeater", "Repeat text any times", SolutionCategory.EXTRAS, Icons.Rounded.Repeat, 0xFF8E24AA, 0xFF4A148C),
    t("number_to_words", "Number to Words", "123 → one hundred twenty-three", SolutionCategory.EXTRAS, Icons.Rounded.Numbers, 0xFF78909C, 0xFF37474F),
    t("app_clone", "AppClone", "Clone apps, second accounts", SolutionCategory.EXTRAS, Icons.Rounded.ContentCopy, 0xFF1E88E5, 0xFF4A148C, existing = "app_clone", pop = 89)
)

fun solutionTool(id: String): SolutionTool? = SolutionTools.firstOrNull { it.id == id }

// ---------- persistence (own file; Prefs.kt untouched) ----------
internal class SolutionStore(context: Context) {
    private val file = File(context.filesDir, "linksolution_state.txt")
    private val map = mutableMapOf<String, String>()
    init {
        runCatching {
            if (file.exists()) file.readLines().forEach { line ->
                val i = line.indexOf('='); if (i > 0) map[line.substring(0, i)] = line.substring(i + 1)
            }
        }
    }
    fun get(key: String, def: String = ""): String = map[key] ?: def
    fun put(key: String, value: String) {
        map[key] = value
        runCatching { file.writeText(map.entries.joinToString("\n") { "${it.key}=${it.value}" }) }
    }
    fun idList(key: String): List<String> = get(key).split(",").map { it.trim() }.filter { it.isNotEmpty() }
    fun putIdList(key: String, ids: List<String>) = put(key, ids.joinToString(","))
}

// ---------- small shared helpers ----------
internal fun Context.toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
internal fun Context.copyText(label: String, text: String) {
    (getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager)
        .setPrimaryClip(ClipData.newPlainText(label, text)); toast("Copied")
}
internal fun Context.shareText(text: String) {
    startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"; putExtra(Intent.EXTRA_TEXT, text)
    }, "Share"))
}
internal fun fmt(v: Double, dec: Int = 2): String =
    if (v.isNaN() || v.isInfinite()) "—" else String.format(java.util.Locale.US, "%,.${dec}f", v)
internal fun fmtTrim(v: Double): String {
    if (v.isNaN() || v.isInfinite()) return "—"
    val s = String.format(java.util.Locale.US, "%,.4f", v).trimEnd('0').trimEnd('.')
    return if (s == "-0") "0" else s
}

// ---------- shared tool UI ----------
@Composable
internal fun ToolScaffold(tool: SolutionTool, onBack: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    com.blacklabs.linkbin.InnerBackHandler { onBack() }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Box(
            Modifier.fillMaxWidth()
                .background(Brush.linearGradient(tool.colors))
                .padding(horizontal = 8.dp, vertical = 14.dp)
        ) {
            Canvas(Modifier.matchParentSize()) {
                drawCircle(Color.White.copy(alpha = 0.12f), radius = size.width * 0.26f,
                    center = Offset(size.width * 1.02f, -size.height * 0.35f))
                drawCircle(Color.White.copy(alpha = 0.08f), radius = size.width * 0.16f,
                    center = Offset(size.width * 0.88f, size.height * 1.15f))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
                Box(
                    Modifier.size(52.dp).clip(RoundedCornerShape(16.dp))
                        .background(Color.White.copy(alpha = 0.20f))
                        .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(tool.icon, contentDescription = tool.name, tint = Color.White, modifier = Modifier.size(28.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(tool.name, fontWeight = FontWeight.ExtraBold, fontSize = 21.sp, color = Color.White,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(tool.desc, color = Color.White.copy(alpha = 0.88f), fontSize = 13.sp,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Surface(shape = RoundedCornerShape(50), color = Color.White.copy(alpha = 0.20f)) {
                    Row(Modifier.padding(horizontal = 10.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(tool.category.icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                        Text("  ${tool.category.label}", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp), content = content
        )
    }
}

@Composable
internal fun ToolCard(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainer,
        shadowElevation = 3.dp,
        modifier = Modifier.fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f), RoundedCornerShape(24.dp))
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    }
}

@Composable
internal fun ResultCard(label: String, value: String, sub: String? = null) {
    Box(
        Modifier.fillMaxWidth().shadow(8.dp, RoundedCornerShape(24.dp))
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(listOf(
                MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.secondary)))
    ) {
        Canvas(Modifier.matchParentSize()) {
            drawCircle(Color.White.copy(alpha = 0.12f), radius = size.width * 0.24f,
                center = Offset(size.width * 1.0f, -size.height * 0.2f))
        }
        Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label.uppercase(), fontSize = 11.sp, fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.4.sp, color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.82f))
            Text(value, fontSize = 32.sp, fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onPrimary, textAlign = TextAlign.Center)
            if (sub != null) Text(sub, fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.88f), textAlign = TextAlign.Center)
        }
    }
}

@Composable
internal fun NumField(label: String, value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    OutlinedTextField(
        value = value, onValueChange = { if (it.length <= 18) onChange(it.filter { c -> c.isDigit() || c == '.' || c == '-' }) },
        label = { Text(label) }, singleLine = true, modifier = modifier.fillMaxWidth(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        shape = RoundedCornerShape(16.dp)
    )
}

@Composable
internal fun TextIn(label: String, value: String, onChange: (String) -> Unit, singleLine: Boolean = true, minLines: Int = 1) {
    OutlinedTextField(
        value = value, onValueChange = onChange, label = { Text(label) },
        singleLine = singleLine, minLines = minLines, modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp)
    )
}

@Composable
internal fun ChipsRow(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEachIndexed { i, o ->
            FilterChip(selected = i == selected, onClick = { onSelect(i) }, label = { Text(o) })
        }
    }
}

@Composable
internal fun SliderRow(label: String, value: Float, range: ClosedFloatingPointRange<Float>, display: String, onChange: (Float) -> Unit) {
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, fontWeight = FontWeight.SemiBold); Text(display, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
        }
        Slider(value = value, onValueChange = onChange, valueRange = range)
    }
}

@Composable
internal fun BigButton(text: String, icon: ImageVector? = null, enabled: Boolean = true, onClick: () -> Unit) {
    Button(onClick = onClick, enabled = enabled, modifier = Modifier.fillMaxWidth().height(56.dp).shadow(6.dp, RoundedCornerShape(18.dp)), shape = RoundedCornerShape(18.dp)) {
        if (icon != null) { Icon(icon, contentDescription = null); Spacer(Modifier.width(8.dp)) }
        Text(text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
internal fun NoteText(text: String) {
    Text(text, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
internal fun InfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(value, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.End, modifier = Modifier.weight(1.4f))
    }
}

/** 3D-look logo tile: gradient body, gloss highlight, soft shadow, white icon. No letters. */
@Composable
internal fun ToolTileIcon(tool: SolutionTool, size: androidx.compose.ui.unit.Dp = 62.dp) {
    Box(Modifier.size(size)) {
        // offset base layer gives the tile physical depth
        Box(
            Modifier.fillMaxSize().offset(y = size * 0.055f)
                .clip(RoundedCornerShape(size * 0.30f))
                .background(Brush.linearGradient(listOf(tool.colors.last(), Color.Black.copy(alpha = 0.55f))))
        )
        Box(
            Modifier.fillMaxSize()
                .shadow(8.dp, RoundedCornerShape(size * 0.30f), clip = false)
                .clip(RoundedCornerShape(size * 0.30f))
                .background(Brush.linearGradient(tool.colors))
                .border(1.dp, Color.White.copy(alpha = 0.40f), RoundedCornerShape(size * 0.30f)),
            contentAlignment = Alignment.Center
        ) {
            Canvas(Modifier.fillMaxSize()) {
                drawOval(
                    brush = Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.50f), Color.Transparent)),
                    topLeft = Offset(-this.size.width * 0.15f, -this.size.height * 0.55f),
                    size = androidx.compose.ui.geometry.Size(this.size.width * 1.3f, this.size.height * 0.95f)
                )
                drawOval(
                    brush = Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.24f))),
                    topLeft = Offset(-this.size.width * 0.15f, this.size.height * 0.55f),
                    size = androidx.compose.ui.geometry.Size(this.size.width * 1.3f, this.size.height * 0.8f)
                )
                drawCircle(Color.White.copy(alpha = 0.55f), radius = this.size.width * 0.045f,
                    center = Offset(this.size.width * 0.80f, this.size.height * 0.16f))
            }
            Icon(tool.icon, contentDescription = tool.name, tint = Color.White, modifier = Modifier.size(size * 0.52f))
        }
    }
}

@Composable
internal fun ToolGridCell(tool: SolutionTool, onClick: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.65f))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f), RoundedCornerShape(20.dp))
            .clickable { onClick() }.padding(vertical = 12.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        ToolTileIcon(tool, 60.dp)
        Spacer(Modifier.height(8.dp))
        Text(tool.name, fontSize = 12.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
            maxLines = 2, lineHeight = 14.sp, overflow = TextOverflow.Ellipsis)
    }
}

/** Section heading with gradient accent bar + optional trailing action. */
@Composable
private fun SolutionSection(title: String, subtitle: String? = null, trailing: @Composable () -> Unit = {}) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(width = 4.dp, height = 24.dp).clip(RoundedCornerShape(50))
                .background(Brush.verticalGradient(listOf(Color(0xFF12857A), Color(0xFFFF8A3D))))
        )
        Column(Modifier.weight(1f).padding(start = 10.dp)) {
            Text(title, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp)
            if (subtitle != null) Text(subtitle, fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        trailing()
    }
}

// ---------- entry point ----------
@Composable
fun LinkSolutionScreen(onBack: () -> Unit, onOpenExistingTool: (String) -> Unit) {
    val ctx = LocalContext.current
    val store = remember { SolutionStore(ctx) }
    var openId by remember { mutableStateOf<String?>(null) }
    var recents by remember {
        mutableStateOf(store.idList("recent").mapNotNull { solutionTool(it) })
    }
    fun open(tool: SolutionTool) {
        val ids = (listOf(tool.id) + recents.map { it.id }).distinct().take(8)
        recents = ids.mapNotNull { solutionTool(it) }
        store.putIdList("recent", ids)
        if (tool.existingKey != null) onOpenExistingTool(tool.existingKey) else openId = tool.id
    }
    var homeQuery by remember { mutableStateOf("") }
    var homeCategory by remember { mutableStateOf(SolutionCategory.NETWORK) }
    val current = openId?.let { solutionTool(it) }
    if (current != null) {
        SolutionToolHost(current, onBack = { openId = null })
    } else {
        com.blacklabs.linkbin.InnerBackHandler(homeQuery.isNotBlank()) { homeQuery = "" }
        SolutionHome(store, recents, onBack, ::open, homeQuery, { homeQuery = it }, homeCategory, { homeCategory = it })
    }
}

@Composable
private fun SolutionHome(
    store: SolutionStore, recents: List<SolutionTool>,
    onBack: () -> Unit, open: (SolutionTool) -> Unit,
    query: String, setQuery: (String) -> Unit,
    category: SolutionCategory, setCategory: (SolutionCategory) -> Unit
) {
    var sortAz by remember { mutableStateOf(false) }
    var commonOpen by remember { mutableStateOf(false) }
    var editShortcuts by remember { mutableStateOf(false) }
    var shortcuts by remember {
        mutableStateOf(
            store.idList("shortcuts").mapNotNull { solutionTool(it) }
                .ifEmpty { listOfNotNull(solutionTool("heart_rate"), solutionTool("passwords"), solutionTool("compass")) }
        )
    }
    val results = if (query.isBlank()) emptyList() else SolutionTools.filter {
        it.name.contains(query, true) || it.desc.contains(query, true) || it.category.label.contains(query, true)
    }
    val catTools = SolutionTools.filter { category == SolutionCategory.ALL || it.category == category }
        .let { if (sortAz) it.sortedBy { t -> t.name } else it.sortedByDescending { t -> t.popular } }
    val common = SolutionTools.sortedByDescending { it.popular }.take(12)
    val recommended = listOfNotNull(
        solutionTool("compass"), solutionTool("ruler"),
        solutionTool("sound_generator"), solutionTool("heart_rate")
    )
    val continueTools = recents.ifEmpty {
        listOfNotNull(solutionTool("emi_calculator"), solutionTool("compass"), solutionTool("flashlight"))
    }

    LazyColumn(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            Column(Modifier.padding(start = 18.dp, end = 18.dp, top = 12.dp)) {
                Box(
                    Modifier.fillMaxWidth().shadow(12.dp, RoundedCornerShape(30.dp))
                        .clip(RoundedCornerShape(30.dp))
                        .background(Brush.linearGradient(listOf(
                            Color(0xFF0B4F4A), Color(0xFF12857A), Color(0xFF0B7A75))))
                        .padding(20.dp)
                ) {
                    Canvas(Modifier.matchParentSize()) {
                        drawCircle(Color.White.copy(alpha = 0.10f), radius = size.width * 0.30f,
                            center = Offset(size.width * 1.03f, -size.height * 0.30f))
                        drawCircle(Color(0xFFFF8A3D).copy(alpha = 0.22f), radius = size.width * 0.17f,
                            center = Offset(size.width * 0.93f, size.height * 1.12f))
                        drawCircle(Color.White.copy(alpha = 0.40f), radius = 4f,
                            center = Offset(size.width * 0.84f, size.height * 0.24f))
                        drawCircle(Color(0xFFFFC857).copy(alpha = 0.65f), radius = 5f,
                            center = Offset(size.width * 0.90f, size.height * 0.44f))
                    }
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = onBack) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
                            }
                            Box(
                                Modifier.size(64.dp).clip(RoundedCornerShape(20.dp))
                                    .background(Color.White)
                                    .border(1.dp, Color.White.copy(alpha = 0.5f), RoundedCornerShape(20.dp)),
                                contentAlignment = Alignment.Center
                            ) { LinkSolutionLogo(46.dp) }
                            Spacer(Modifier.width(13.dp))
                            Column(Modifier.weight(1f)) {
                                Row {
                                    Text("Link", fontSize = 29.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFFFFC857))
                                    Text("Solution", fontSize = 29.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                                }
                                Text("Everyday tools, beautifully simple.",
                                    color = Color.White.copy(alpha = 0.88f), fontSize = 13.sp)
                            }
                        }
                        Spacer(Modifier.height(15.dp))
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                Icons.Rounded.Apps to "${SolutionTools.size} tools",
                                Icons.Rounded.Category to "${SolutionCategory.values().size - 1} categories",
                                Icons.Rounded.Lock to "Private · offline",
                            ).forEach { (icon, label) ->
                                Row(
                                    Modifier.clip(RoundedCornerShape(50))
                                        .background(Color.White.copy(alpha = 0.16f))
                                        .border(1.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(50))
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                                    Text("  $label", color = Color.White, fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold, maxLines = 1)
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                OutlinedTextField(
                    value = query, onValueChange = { setQuery(it) },
                    placeholder = { Text("Search ${SolutionTools.size} tools — try \"compass\" or \"qr\"") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) IconButton(onClick = { setQuery("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear")
                        }
                    },
                    singleLine = true, shape = RoundedCornerShape(28.dp),
                    modifier = Modifier.fillMaxWidth().shadow(4.dp, RoundedCornerShape(28.dp)),
                    colors = OutlinedTextFieldDefaults.colors(
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                        unfocusedBorderColor = Color.Transparent
                    )
                )
            }
        }
        if (query.isNotBlank()) {
            item {
                Column(Modifier.padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SolutionSection(
                        if (results.isEmpty()) "No tools match \"$query\"" else "${results.size} result(s)",
                        if (results.isEmpty()) "Try a shorter word, like \"calc\" or \"wifi\"" else "Tap a tool to open it"
                    )
                    results.forEach { tool ->
                        Surface(
                            shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surfaceContainer,
                            shadowElevation = 2.dp,
                            modifier = Modifier.fillMaxWidth()
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f), RoundedCornerShape(22.dp))
                                .clip(RoundedCornerShape(22.dp))
                                .clickable { open(tool) }
                        ) {
                            Row(Modifier.padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
                                ToolTileIcon(tool, 52.dp)
                                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                                    Text(tool.name, fontWeight = FontWeight.ExtraBold, fontSize = 15.5.sp,
                                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(tool.desc, fontSize = 12.5.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Surface(shape = RoundedCornerShape(50),
                                    color = categoryColors(tool.category).first().copy(alpha = 0.14f)) {
                                    Text(tool.category.label, Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        fontSize = 11.sp, fontWeight = FontWeight.Bold,
                                        color = categoryColors(tool.category).first())
                                }
                            }
                        }
                    }
                }
            }
        } else {
            item {
                Column {
                    Box(Modifier.padding(horizontal = 18.dp)) {
                        SolutionSection("Continue where you left off", "Your most recent tools, one tap away")
                    }
                    Spacer(Modifier.height(10.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 18.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(continueTools) { tool ->
                            Box(
                                Modifier.width(302.dp).shadow(9.dp, RoundedCornerShape(28.dp))
                                    .clip(RoundedCornerShape(28.dp))
                                    .background(Brush.linearGradient(tool.colors))
                                    .clickable { open(tool) }
                            ) {
                                Canvas(Modifier.matchParentSize()) {
                                    drawCircle(Color.White.copy(alpha = 0.13f), radius = size.width * 0.30f,
                                        center = Offset(size.width * 1.02f, -size.height * 0.25f))
                                    drawCircle(Color.White.copy(alpha = 0.08f), radius = size.width * 0.18f,
                                        center = Offset(size.width * 0.90f, size.height * 1.12f))
                                }
                                Column(Modifier.padding(20.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f)) {
                                            Text(tool.name, fontWeight = FontWeight.ExtraBold, fontSize = 21.sp,
                                                color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(tool.desc, color = Color.White.copy(alpha = 0.88f),
                                                fontSize = 13.sp, lineHeight = 17.sp, maxLines = 2)
                                        }
                                        Box(
                                            Modifier.size(62.dp).clip(RoundedCornerShape(19.dp))
                                                .background(Color.White.copy(alpha = 0.20f))
                                                .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(19.dp)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(tool.icon, contentDescription = tool.name, tint = Color.White,
                                                modifier = Modifier.size(32.dp))
                                        }
                                    }
                                    Spacer(Modifier.height(16.dp))
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                        Surface(shape = RoundedCornerShape(50), color = Color.White.copy(alpha = 0.20f)) {
                                            Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically) {
                                                Icon(tool.category.icon, contentDescription = null,
                                                    tint = Color.White, modifier = Modifier.size(15.dp))
                                                Text("  ${tool.category.label}", color = Color.White,
                                                    fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                            }
                                        }
                                        Spacer(Modifier.weight(1f))
                                        Surface(shape = RoundedCornerShape(50), color = Color.White) {
                                            Row(Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
                                                verticalAlignment = Alignment.CenterVertically) {
                                                Text("Open", fontWeight = FontWeight.ExtraBold, fontSize = 12.5.sp,
                                                    color = tool.colors.last())
                                                Icon(Icons.Rounded.ArrowForward, contentDescription = null,
                                                    tint = tool.colors.last(), modifier = Modifier.size(15.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.Center) {
                        continueTools.take(6).forEachIndexed { i, _ ->
                            Box(Modifier.padding(horizontal = 3.dp).size(7.dp).clip(CircleShape)
                                .background(if (i == 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)))
                        }
                    }
                }
            }
            item {
                Column(Modifier.padding(horizontal = 18.dp)) {
                    SolutionSection("Shortcuts", "Your pinned favourites") {
                        Surface(shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.clip(RoundedCornerShape(50)).clickable { editShortcuts = true }) {
                            Row(Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Edit, contentDescription = "Edit shortcuts",
                                    modifier = Modifier.size(15.dp),
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer)
                                Text("  Edit", fontSize = 12.sp, fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer)
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Surface(shape = RoundedCornerShape(26.dp), color = MaterialTheme.colorScheme.surfaceContainer,
                        shadowElevation = 3.dp, modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f), RoundedCornerShape(26.dp))) {
                        Row(Modifier.padding(vertical = 14.dp, horizontal = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            shortcuts.take(3).forEach { tool ->
                                Box(Modifier.weight(1f)) { ToolGridCell(tool) { open(tool) } }
                            }
                            repeat(3 - shortcuts.take(3).size) { Spacer(Modifier.weight(1f)) }
                            Column(Modifier.weight(1f).clip(RoundedCornerShape(18.dp))
                                .clickable { editShortcuts = true }.padding(vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(Modifier.size(60.dp).shadow(6.dp, RoundedCornerShape(18.dp))
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(Brush.linearGradient(listOf(Color(0xFF12857A), Color(0xFFFF8A3D)))),
                                    contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.Add, contentDescription = "Add shortcut",
                                        tint = Color.White, modifier = Modifier.size(30.dp))
                                }
                                Spacer(Modifier.height(6.dp))
                                Text("Add", fontSize = 12.sp, fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                    if (shortcuts.size > 3) {
                        Spacer(Modifier.height(10.dp))
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            shortcuts.drop(3).forEach { tool -> Box(Modifier.width(86.dp)) { ToolGridCell(tool) { open(tool) } } }
                        }
                    }
                }
            }
            item {
                Column(Modifier.padding(horizontal = 18.dp)) {
                    SolutionSection("Categories", "${catTools.size} tools in ${category.label}") {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { sortAz = false }) {
                            Icon(Icons.Rounded.LocalFireDepartment, contentDescription = "Popular first",
                                tint = if (!sortAz) Color(0xFFFF6D00) else MaterialTheme.colorScheme.outline)
                        }
                        IconButton(onClick = { sortAz = true }) {
                            Icon(Icons.Rounded.SortByAlpha, contentDescription = "A to Z",
                                tint = if (sortAz) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline)
                        }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surfaceContainer,
                        shadowElevation = 3.dp, modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f), RoundedCornerShape(28.dp))) {
                        Row(Modifier.height(540.dp)) {
                            Column(
                                Modifier.width(86.dp).fillMaxHeight()
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                                    .verticalScroll(rememberScrollState()).padding(vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                SolutionCategory.values().forEach { cat ->
                                    val sel = cat == category
                                    Column(
                                        Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 3.dp)
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(if (sel) MaterialTheme.colorScheme.surfaceContainer else Color.Transparent)
                                            .clickable { setCategory(cat) }.padding(vertical = 9.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Box(
                                            Modifier.size(46.dp).shadow(if (sel) 7.dp else 2.dp, RoundedCornerShape(15.dp))
                                                .clip(RoundedCornerShape(15.dp))
                                                .background(Brush.linearGradient(
                                                    if (sel) categoryColors(cat)
                                                    else listOf(MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.colorScheme.surfaceVariant)
                                                )),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(cat.icon, contentDescription = cat.label,
                                                tint = if (sel) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(25.dp))
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text(cat.label, fontSize = 11.sp, textAlign = TextAlign.Center,
                                            fontWeight = if (sel) FontWeight.ExtraBold else FontWeight.Medium)
                                        Text(
                                            "${SolutionTools.count { it.category == cat || cat == SolutionCategory.ALL }}",
                                            fontSize = 9.5.sp, textAlign = TextAlign.Center,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(3),
                                modifier = Modifier.weight(1f).fillMaxHeight(),
                                contentPadding = PaddingValues(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(catTools, key = { it.id }) { tool -> ToolGridCell(tool) { open(tool) } }
                            }
                        }
                    }
                }
            }
            item {
                Column(Modifier.padding(horizontal = 18.dp)) {
                    Surface(shape = RoundedCornerShape(26.dp), color = MaterialTheme.colorScheme.surfaceContainer,
                        shadowElevation = 3.dp, modifier = Modifier.fillMaxWidth()) {
                        Column {
                            Row(Modifier.fillMaxWidth().clickable { commonOpen = !commonOpen }.padding(18.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(46.dp).shadow(5.dp, RoundedCornerShape(15.dp))
                                    .clip(RoundedCornerShape(15.dp))
                                    .background(Brush.linearGradient(listOf(Color(0xFFFF8A3D), Color(0xFFD9561A)))),
                                    contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.LocalFireDepartment, contentDescription = null,
                                        tint = Color.White, modifier = Modifier.size(24.dp))
                                }
                                Spacer(Modifier.width(14.dp))
                                Column(Modifier.weight(1f)) {
                                    Text("Common tools", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
                                    Text("The ${common.size} most-used tools", fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Icon(if (commonOpen) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = "Expand")
                            }
                            if (commonOpen) {
                                common.chunked(4).forEach { row ->
                                    Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        row.forEach { tool -> Box(Modifier.weight(1f)) { ToolGridCell(tool) { open(tool) } } }
                                        repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                                    }
                                }
                                Spacer(Modifier.height(12.dp))
                            }
                        }
                    }
                }
            }
            item {
                Column(Modifier.padding(horizontal = 18.dp)) {
                    Surface(shape = RoundedCornerShape(26.dp), color = MaterialTheme.colorScheme.surfaceContainer,
                        shadowElevation = 3.dp, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(18.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(46.dp).shadow(5.dp, RoundedCornerShape(15.dp))
                                    .clip(RoundedCornerShape(15.dp))
                                    .background(Brush.linearGradient(listOf(Color(0xFF1E88E5), Color(0xFF8259DC)))),
                                    contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.Star, contentDescription = null,
                                        tint = Color.White, modifier = Modifier.size(24.dp))
                                }
                                Spacer(Modifier.width(14.dp))
                                Column {
                                    Text("Recommended", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
                                    Text("Hand-picked for every phone", fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                recommended.forEach { tool -> Box(Modifier.weight(1f)) { ToolGridCell(tool) { open(tool) } } }
                            }
                        }
                    }
                }
            }
        }
    }
    if (editShortcuts) {
        ShortcutEditor(shortcuts.map { it.id }.toSet(), onDismiss = { editShortcuts = false }) { ids ->
            shortcuts = ids.mapNotNull { solutionTool(it) }
            store.putIdList("shortcuts", ids)
            editShortcuts = false
        }
    }
}

@Composable
private fun ShortcutEditor(current: Set<String>, onDismiss: () -> Unit, onSave: (List<String>) -> Unit) {
    var picked by remember { mutableStateOf(current.toMutableList()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Shortcuts (${picked.size}/8)") },
        text = {
            LazyColumn(Modifier.heightIn(max = 420.dp)) {
                items(SolutionTools.sortedBy { it.name }, key = { it.id }) { tool ->
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                        .background(if (tool.id in picked) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f) else Color.Transparent)
                        .clickable {
                            picked = picked.toMutableList().apply {
                                if (contains(tool.id)) remove(tool.id) else if (size < 8) add(tool.id)
                            }
                        }.padding(horizontal = 8.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                        ToolTileIcon(tool, 38.dp)
                        Spacer(Modifier.width(12.dp))
                        Text(tool.name, Modifier.weight(1f))
                        Checkbox(checked = tool.id in picked, onCheckedChange = null)
                    }
                }
            }
        },
        confirmButton = { Button(onClick = { onSave(picked) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

/** LinkSolution mark: two interlocking chain links with a spark. No letters. */
@Composable
internal fun LinkSolutionLogo(size: androidx.compose.ui.unit.Dp) {
    Canvas(Modifier.size(size)) {
        val w = this.size.width; val h = this.size.height
        val stroke = w * 0.13f
        drawRoundRect(
            brush = Brush.linearGradient(listOf(Color(0xFF12857A), Color(0xFF0B4F4A))),
            topLeft = Offset(w * 0.06f, h * 0.30f),
            size = androidx.compose.ui.geometry.Size(w * 0.58f, h * 0.40f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(h * 0.20f),
            style = androidx.compose.ui.graphics.drawscope.Stroke(stroke)
        )
        drawRoundRect(
            brush = Brush.linearGradient(listOf(Color(0xFFFF8A3D), Color(0xFFD9561A))),
            topLeft = Offset(w * 0.38f, h * 0.30f),
            size = androidx.compose.ui.geometry.Size(w * 0.58f, h * 0.40f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(h * 0.20f),
            style = androidx.compose.ui.graphics.drawscope.Stroke(stroke)
        )
        drawCircle(Color(0xFFE0A100), radius = w * 0.075f, center = Offset(w * 0.82f, h * 0.16f))
    }
}

// ---------- dispatcher to individual tool screens ----------
@Composable
private fun SolutionToolHost(tool: SolutionTool, onBack: () -> Unit) {
    when (tool.id) {
        "wifi_info", "ping", "ip_info", "dns_lookup", "port_checker", "data_usage" ->
            NetworkToolScreen(tool, onBack)
        "flashlight", "qr_generator", "qr_scanner", "barcode_generator", "stopwatch", "timer",
        "notes", "tally_counter", "checklist", "device_info", "battery_info", "screen_test",
        "vibration_test", "world_clock" -> BasicToolScreen(tool, onBack)
        "scientific_calculator", "unit_converter", "currency_converter", "emi_calculator",
        "percentage_calculator", "tip_discount", "fuel_calculator", "age_calculator",
        "date_calculator", "countdown_days", "timezone_converter", "bmi", "bmr_calories",
        "water_intake", "sleep_calculator", "ideal_weight", "body_fat", "area_volume" ->
            CalcToolScreen(tool, onBack)
        "compass", "ruler", "bubble_level", "protractor", "lux_meter", "metal_detector",
        "altitude", "speedometer", "gps_coordinates", "step_counter", "breathing" ->
            SensorToolScreen(tool, onBack)
        "ascii_cam", "gps_cam", "magnifier", "mirror", "photo_color_picker",
        "document_scanner", "image_compressor", "heart_rate", "image_to_pdf" ->
            CameraToolScreen(tool, onBack)
        "sound_generator", "metronome", "audio_recorder", "voice_changer", "mic_test",
        "speaker_test", "tuner", "noise_meter", "text_to_speech", "hearing_test" ->
            AudioToolScreen(tool, onBack)
        "text_editor", "json_formatter", "password_generator", "random_number", "coin_flip",
        "dice_roller", "color_palette", "morse_code", "hash_generator", "base64_tool",
        "case_converter", "word_counter", "text_repeater", "number_to_words" ->
            TextToolScreen(tool, onBack)
        else -> ToolScaffold(tool, onBack) { NoteText("This tool opens from its LinkBin home.") }
    }
}
