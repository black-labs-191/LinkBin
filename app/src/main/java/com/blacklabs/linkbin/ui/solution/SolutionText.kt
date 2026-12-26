package com.blacklabs.linkbin.ui.solution

import android.graphics.Color as AndroidColor
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.random.Random

@Composable
internal fun TextToolScreen(tool: SolutionTool, onBack: () -> Unit) {
    when (tool.id) {
        "text_editor" -> TextEditorTool(tool, onBack)
        "json_formatter" -> JsonTool(tool, onBack)
        "password_generator" -> PasswordGenTool(tool, onBack)
        "random_number" -> RandomTool(tool, onBack)
        "coin_flip" -> CoinTool(tool, onBack)
        "dice_roller" -> DiceTool(tool, onBack)
        "color_palette" -> PaletteTool(tool, onBack)
        "morse_code" -> MorseTool(tool, onBack)
        "hash_generator" -> HashTool(tool, onBack)
        "base64_tool" -> Base64Tool(tool, onBack)
        "case_converter" -> CaseTool(tool, onBack)
        "word_counter" -> WordCounterTool(tool, onBack)
        "text_repeater" -> RepeaterTool(tool, onBack)
        "number_to_words" -> NumberWordsTool(tool, onBack)
        else -> ToolScaffold(tool, onBack) { NoteText("Unavailable.") }
    }
}

@Composable
private fun OutputCard(text: String, mono: Boolean = false) {
    val ctx = LocalContext.current
    ToolCard {
        Text(text, fontFamily = if (mono) FontFamily.Monospace else FontFamily.Default,
            fontSize = 16.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onClick = { ctx.copyText("text", text) }, Modifier.weight(1f)) { Text("Copy") }
            OutlinedButton(onClick = { ctx.shareText(text) }, Modifier.weight(1f)) { Text("Share") }
        }
    }
}

// ---------------- Text editor ----------------
@Composable
private fun TextEditorTool(tool: SolutionTool, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val store = remember { SolutionStore(ctx) }
    var text by remember { mutableStateOf(store.get("text_editor_draft").replace("\\n", "\n")) }
    var fileName by remember { mutableStateOf("notes.txt") }
    val save = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri != null) {
            val ok = runCatching {
                ctx.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray()) }
            }.isSuccess
            ctx.toast(if (ok) "Saved $fileName" else "Could not save")
        }
    }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.readText()
            }.getOrNull()?.let { loaded ->
                text = loaded
                store.put("text_editor_draft", loaded.replace("\n", "\\n"))
                ctx.toast("File loaded")
            }
        }
    }
    ToolScaffold(tool, onBack) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onClick = { open.launch(arrayOf("text/*")) }, Modifier.weight(1f)) {
                Icon(Icons.Rounded.FolderOpen, contentDescription = null); Spacer(Modifier.width(6.dp)); Text("Open")
            }
            OutlinedButton(onClick = { text = ""; store.put("text_editor_draft", "") }, Modifier.weight(1f)) {
                Text("New / clear")
            }
        }
        OutlinedTextField(
            value = text,
            onValueChange = { text = it; store.put("text_editor_draft", it.replace("\n", "\\n")) },
            placeholder = { Text("Write here… your draft auto-saves on this phone.") },
            modifier = Modifier.fillMaxWidth().height(360.dp), shape = RoundedCornerShape(20.dp)
        )
        TextIn("File name", fileName, { fileName = it })
        BigButton("Save as .txt file", Icons.Rounded.Save) {
            save.launch(fileName.ifBlank { "notes.txt" }.let { if (it.endsWith(".txt")) it else "$it.txt" })
        }
        NoteText("${text.length} characters · ${if (text.isBlank()) 0 else text.trim().split(Regex("\\s+")).size} words · ${text.count { it == '\n' } + 1} lines")
    }
}

// ---------------- JSON ----------------
@Composable
private fun JsonTool(tool: SolutionTool, onBack: () -> Unit) {
    var input by remember { mutableStateOf("{\"name\":\"LinkBin\",\"tools\":100,\"offline\":true}") }
    var output by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    ToolScaffold(tool, onBack) {
        TextIn("Paste JSON", input, { input = it }, singleLine = false, minLines = 5)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onClick = {
                val trimmed = input.trim()
                runCatching {
                    if (trimmed.startsWith("[")) JSONArray(trimmed).toString(2)
                    else JSONObject(trimmed).toString(2)
                }.onSuccess { output = it; error = null }
                    .onFailure { output = null; error = "Invalid JSON: ${it.message}" }
            }, Modifier.weight(1f)) { Text("Format & validate") }
            OutlinedButton(onClick = {
                val trimmed = input.trim()
                runCatching {
                    if (trimmed.startsWith("[")) JSONArray(trimmed).toString()
                    else JSONObject(trimmed).toString()
                }.onSuccess { output = it; error = null }
                    .onFailure { output = null; error = "Invalid JSON: ${it.message}" }
            }, Modifier.weight(1f)) { Text("Minify") }
        }
        error?.let { NoteText(it) }
        output?.let { OutputCard(it, mono = true) }
    }
}

// ---------------- Password generator ----------------
@Composable
private fun PasswordGenTool(tool: SolutionTool, onBack: () -> Unit) {
    val ctx = LocalContext.current
    var length by remember { mutableIntStateOf(16) }
    var upper by remember { mutableStateOf(true) }
    var digits by remember { mutableStateOf(true) }
    var symbols by remember { mutableStateOf(true) }
    var password by remember { mutableStateOf("") }
    fun generate() {
        var pool = "abcdefghjkmnpqrstuvwxyz"
        if (upper) pool += "ABCDEFGHJKMNPQRSTUVWXYZ"
        if (digits) pool += "23456789"
        if (symbols) pool += "!@#$%^&*()-_=+"
        val random = SecureRandom()
        password = buildString { repeat(length) { append(pool[random.nextInt(pool.length)]) } }
    }
    LaunchedEffect(Unit) { generate() }
    ToolScaffold(tool, onBack) {
        ToolCard {
            Text(password, fontFamily = FontFamily.Monospace, fontSize = 22.sp,
                fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth())
            val bits = length * (ln(poolSize(upper, digits, symbols).toDouble()) / ln(2.0))
            Text("Strength: ${when {
                bits < 50 -> "Weak"; bits < 80 -> "Good"; bits < 110 -> "Strong"; else -> "Excellent"
            }} (≈${bits.roundToInt()} bits of entropy)",
                textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        SliderRow("Length", length.toFloat(), 6f..40f, "$length") { length = it.roundToInt() }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Switch(checked = upper, onCheckedChange = { upper = it }); Spacer(Modifier.width(10.dp)); Text("Uppercase A–Z")
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Switch(checked = digits, onCheckedChange = { digits = it }); Spacer(Modifier.width(10.dp)); Text("Numbers 0–9")
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Switch(checked = symbols, onCheckedChange = { symbols = it }); Spacer(Modifier.width(10.dp)); Text("Symbols !@#$")
        }
        BigButton("Generate new password", Icons.Rounded.Refresh) { generate() }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onClick = { ctx.copyText("password", password) }, Modifier.weight(1f)) { Text("Copy") }
        }
        NoteText("Generated with a cryptographic random source, entirely on your phone. Store it in LinkBin Passwords, not in a screenshot.")
    }
}

private fun poolSize(upper: Boolean, digits: Boolean, symbols: Boolean): Int =
    23 + (if (upper) 23 else 0) + (if (digits) 8 else 0) + (if (symbols) 14 else 0)
private fun ln(v: Double) = kotlin.math.ln(v)

// ---------------- Random / coin / dice ----------------
@Composable
private fun RandomTool(tool: SolutionTool, onBack: () -> Unit) {
    var min by remember { mutableStateOf("1") }
    var max by remember { mutableStateOf("100") }
    var count by remember { mutableIntStateOf(1) }
    var result by remember { mutableStateOf<List<Int>>(emptyList()) }
    ToolScaffold(tool, onBack) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.weight(1f)) { NumField("Minimum", min, { min = it }) }
            Box(Modifier.weight(1f)) { NumField("Maximum", max, { max = it }) }
        }
        SliderRow("How many numbers", count.toFloat(), 1f..20f, "$count") { count = it.roundToInt() }
        BigButton("Generate", Icons.Rounded.Casino) {
            val lo = min.toIntOrNull() ?: 1
            val hi = max.toIntOrNull() ?: 100
            val range = if (lo <= hi) lo..hi else hi..lo
            result = List(count) { Random.nextInt(range.first, range.last + 1) }
        }
        if (result.isNotEmpty()) {
            ResultCard("Your number${if (count > 1) "s" else ""}", result.joinToString("  ·  "))
        }
    }
}

@Composable
private fun CoinTool(tool: SolutionTool, onBack: () -> Unit) {
    val ctx = LocalContext.current
    var result by remember { mutableStateOf<String?>(null) }
    var flipping by remember { mutableStateOf(false) }
    var heads by remember { mutableIntStateOf(0) }
    var tails by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    ToolScaffold(tool, onBack) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Box(Modifier.size(200.dp).clip(CircleShape)
                .background(Color(0xFFFFC107))
                .clickable(enabled = !flipping) {
                    flipping = true
                    scope.launch {
                        repeat(8) { result = if (it % 2 == 0) "HEADS" else "TAILS"; delay(90) }
                        val headsWin = Random.nextBoolean()
                        result = if (headsWin) "HEADS" else "TAILS"
                        if (headsWin) heads++ else tails++
                        vibrate(ctx, longArrayOf(0, 60))
                        flipping = false
                    }
                }, contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Rounded.MonetizationOn, contentDescription = null,
                        modifier = Modifier.size(56.dp), tint = Color(0xFF8D6E00))
                    Text(result ?: "Tap to flip", fontSize = 24.sp, fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF5D4037))
                }
            }
        }
        ToolCard {
            InfoRow("Heads", "$heads")
            InfoRow("Tails", "$tails")
            if (heads + tails > 0) InfoRow("Heads share", "${heads * 100 / (heads + tails)}%")
        }
        OutlinedButton(onClick = { heads = 0; tails = 0; result = null }, Modifier.fillMaxWidth()) {
            Text("Reset score")
        }
    }
}

@Composable
private fun DiceTool(tool: SolutionTool, onBack: () -> Unit) {
    val ctx = LocalContext.current
    var dice by remember { mutableIntStateOf(2) }
    var sides by remember { mutableIntStateOf(6) }
    var rolls by remember { mutableStateOf(listOf(3, 5)) }
    var rolling by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    ToolScaffold(tool, onBack) {
        SliderRow("Number of dice", dice.toFloat(), 1f..6f, "$dice") { dice = it.roundToInt() }
        Text("Sides per die", fontWeight = FontWeight.Bold)
        ChipsRow(listOf("d4", "d6", "d8", "d10", "d12", "d20"), listOf(4, 6, 8, 10, 12, 20).indexOf(sides)) {
            sides = listOf(4, 6, 8, 10, 12, 20)[it]
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            rolls.take(dice).forEach { value ->
                Box(Modifier.padding(6.dp).size(78.dp).clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer),
                    contentAlignment = Alignment.Center) {
                    if (sides == 6) {
                        Canvas(Modifier.size(58.dp)) {
                            val positions = mapOf(
                                1 to listOf(0.5f to 0.5f),
                                2 to listOf(0.28f to 0.28f, 0.72f to 0.72f),
                                3 to listOf(0.25f to 0.25f, 0.5f to 0.5f, 0.75f to 0.75f),
                                4 to listOf(0.28f to 0.28f, 0.72f to 0.28f, 0.28f to 0.72f, 0.72f to 0.72f),
                                5 to listOf(0.25f to 0.25f, 0.75f to 0.25f, 0.5f to 0.5f, 0.25f to 0.75f, 0.75f to 0.75f),
                                6 to listOf(0.28f to 0.22f, 0.72f to 0.22f, 0.28f to 0.5f, 0.72f to 0.5f, 0.28f to 0.78f, 0.72f to 0.78f)
                            )
                            positions[value]?.forEach { (x, y) ->
                                drawCircle(Color(0xFF102027), size.minDimension * 0.09f,
                                    Offset(size.width * x, size.height * y))
                            }
                        }
                    } else {
                        Text("$value", fontSize = 32.sp, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }
        if (rolls.isNotEmpty()) {
            Text("Total: ${rolls.take(dice).sum()}", fontSize = 24.sp, fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        }
        BigButton(if (rolling) "Rolling…" else "Roll dice", Icons.Rounded.Casino, enabled = !rolling) {
            rolling = true
            scope.launch {
                repeat(7) {
                    rolls = List(dice) { Random.nextInt(1, sides + 1) }
                    delay(80)
                }
                vibrate(ctx, longArrayOf(0, 50))
                rolling = false
            }
        }
    }
}

// ---------------- Colour palette ----------------
@Composable
private fun PaletteTool(tool: SolutionTool, onBack: () -> Unit) {
    val ctx = LocalContext.current
    var hue by remember { mutableFloatStateOf(174f) }
    var sat by remember { mutableFloatStateOf(0.85f) }
    var light by remember { mutableFloatStateOf(0.42f) }
    fun hsl(h: Float, s: Float, l: Float): Int =
        AndroidColor.HSVToColor(floatArrayOf((h + 360) % 360, s.coerceIn(0f, 1f), l.coerceIn(0f, 1f)))
    val base = hsl(hue, sat, light)
    val harmonies = listOf(
        "Base" to base,
        "Complementary" to hsl(hue + 180, sat, light),
        "Analogous +" to hsl(hue + 30, sat, light),
        "Analogous −" to hsl(hue - 30, sat, light),
        "Triadic +" to hsl(hue + 120, sat, light),
        "Triadic −" to hsl(hue - 120, sat, light),
        "Lighter" to hsl(hue, sat, (light + 0.25f).coerceAtMost(0.95f)),
        "Darker" to hsl(hue, sat, (light - 0.25f).coerceAtLeast(0.08f))
    )
    ToolScaffold(tool, onBack) {
        Box(Modifier.fillMaxWidth().height(110.dp).clip(RoundedCornerShape(22.dp)).background(Color(base)),
            contentAlignment = Alignment.Center) {
            Text(String.format(Locale.US, "#%06X", base and 0xFFFFFF),
                color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 26.sp)
        }
        SliderRow("Hue", hue, 0f..360f, "${hue.roundToInt()}°") { hue = it }
        Canvas(Modifier.fillMaxWidth().height(26.dp).clip(RoundedCornerShape(13.dp))) {
            val steps = 60
            for (i in 0 until steps) {
                drawRect(Color(hsl(i * 360f / steps, 0.9f, 0.55f)),
                    topLeft = Offset(size.width * i / steps, 0f),
                    size = androidx.compose.ui.geometry.Size(size.width / steps + 1, size.height))
            }
        }
        SliderRow("Saturation", sat, 0f..1f, "${(sat * 100).roundToInt()}%") { sat = it }
        SliderRow("Brightness", light, 0.05f..0.95f, "${(light * 100).roundToInt()}%") { light = it }
        Text("Harmonies — tap to copy HEX", fontWeight = FontWeight.Bold, fontSize = 17.sp)
        harmonies.chunked(4).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { (name, color) ->
                    val hex = String.format(Locale.US, "#%06X", color and 0xFFFFFF)
                    Column(Modifier.weight(1f).clickable { ctx.copyText("colour", hex) },
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.fillMaxWidth().height(58.dp).clip(RoundedCornerShape(14.dp))
                            .background(Color(color)))
                        Text(name, fontSize = 11.sp, textAlign = TextAlign.Center)
                        Text(hex, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        BigButton("Random palette", Icons.Rounded.Casino) {
            hue = Random.nextFloat() * 360; sat = 0.55f + Random.nextFloat() * 0.45f
            light = 0.3f + Random.nextFloat() * 0.35f
        }
    }
}

// ---------------- Morse ----------------
private val MorseMap = mapOf(
    'A' to ".-", 'B' to "-...", 'C' to "-.-.", 'D' to "-..", 'E' to ".", 'F' to "..-.",
    'G' to "--.", 'H' to "....", 'I' to "..", 'J' to ".---", 'K' to "-.-", 'L' to ".-..",
    'M' to "--", 'N' to "-.", 'O' to "---", 'P' to ".--.", 'Q' to "--.-", 'R' to ".-.",
    'S' to "...", 'T' to "-", 'U' to "..-", 'V' to "...-", 'W' to ".--", 'X' to "-..-",
    'Y' to "-.--", 'Z' to "--..",
    '1' to ".----", '2' to "..---", '3' to "...--", '4' to "....-", '5' to ".....",
    '6' to "-....", '7' to "--...", '8' to "---..", '9' to "----.", '0' to "-----",
    '.' to ".-.-.-", ',' to "--..--", '?' to "..--..", '!' to "-.-.--"
)

@Composable
private fun MorseTool(tool: SolutionTool, onBack: () -> Unit) {
    val ctx = LocalContext.current
    var mode by remember { mutableIntStateOf(0) }
    var input by remember { mutableStateOf("SOS") }
    var playing by remember { mutableStateOf(false) }
    val player = remember { TonePlayer().apply { freq = 700.0; volume = 0.8f } }
    DisposableEffect(Unit) { onDispose { player.stop() } }
    val scope = rememberCoroutineScope()
    val encoded = remember(input) {
        input.uppercase().map { c ->
            when { c == ' ' -> "/"; MorseMap.containsKey(c) -> MorseMap[c] ?: ""; else -> "" }
        }.filter { it.isNotEmpty() }.joinToString(" ")
    }
    val decoded = remember(input) {
        val reverse = MorseMap.entries.associate { it.value to it.key }
        input.trim().split(Regex("\\s+")).joinToString("") { token ->
            when { token == "/" -> " "; reverse.containsKey(token) -> reverse[token].toString(); else -> "?" }
        }
    }
    ToolScaffold(tool, onBack) {
        ChipsRow(listOf("Text → Morse", "Morse → Text"), mode) { mode = it }
        TextIn(if (mode == 0) "Your text" else "Morse (dots, dashes, / between words)",
            input, { input = it }, singleLine = false, minLines = 3)
        OutputCard(if (mode == 0) encoded.ifBlank { "…" } else decoded.ifBlank { "…" }, mono = mode == 0)
        if (mode == 0 && encoded.isNotBlank()) {
            BigButton(if (playing) "Playing…" else "Play as beeps + vibration", Icons.Rounded.VolumeUp,
                enabled = !playing) {
                playing = true
                scope.launch {
                    for (c in encoded) {
                        when (c) {
                            '.' -> { player.start(); vibrate(ctx, longArrayOf(0, 120)); delay(150); player.stop(); delay(120) }
                            '-' -> { player.start(); vibrate(ctx, longArrayOf(0, 380)); delay(420); player.stop(); delay(120) }
                            ' ' -> delay(250)
                            '/' -> delay(450)
                        }
                    }
                    playing = false
                }
            }
        }
        NoteText("SOS = ··· −−− ··· — the universal distress signal. Letters are separated by spaces, words by /.")
    }
}

// ---------------- Hash / Base64 ----------------
@Composable
private fun HashTool(tool: SolutionTool, onBack: () -> Unit) {
    var input by remember { mutableStateOf("") }
    ToolScaffold(tool, onBack) {
        TextIn("Text to hash", input, { input = it }, singleLine = false, minLines = 3)
        if (input.isNotEmpty()) {
            listOf("MD5", "SHA-1", "SHA-256", "SHA-512").forEach { algo ->
                val hash = remember(input, algo) {
                    MessageDigest.getInstance(algo).digest(input.toByteArray())
                        .joinToString("") { "%02x".format(it) }
                }
                Text(algo, fontWeight = FontWeight.Bold)
                OutputCard(hash, mono = true)
            }
        }
        NoteText("Hashes are one-way fingerprints — the same text always gives the same hash, but you can't reverse it. MD5/SHA-1 are fine for checksums, not for passwords.")
    }
}

@Composable
private fun Base64Tool(tool: SolutionTool, onBack: () -> Unit) {
    var mode by remember { mutableIntStateOf(0) }
    var input by remember { mutableStateOf("") }
    val output = remember(input, mode) {
        if (input.isEmpty()) "" else runCatching {
            if (mode == 0) Base64.encodeToString(input.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
            else String(Base64.decode(input.trim(), Base64.DEFAULT), Charsets.UTF_8)
        }.getOrElse { "⚠ Not valid Base64" }
    }
    ToolScaffold(tool, onBack) {
        ChipsRow(listOf("Encode → Base64", "Decode Base64 →"), mode) { mode = it }
        TextIn(if (mode == 0) "Plain text" else "Base64 text", input, { input = it },
            singleLine = false, minLines = 4)
        if (output.isNotEmpty()) OutputCard(output, mono = true)
        NoteText("Base64 turns any data into safe A–Z a–z 0–9 + / characters for sending through text-only systems. It is encoding, not encryption.")
    }
}

// ---------------- Case / word counter / repeater / number words ----------------
@Composable
private fun CaseTool(tool: SolutionTool, onBack: () -> Unit) {
    var input by remember { mutableStateOf("") }
    ToolScaffold(tool, onBack) {
        TextIn("Your text", input, { input = it }, singleLine = false, minLines = 3)
        if (input.isNotBlank()) {
            val variants = listOf(
                "UPPERCASE" to input.uppercase(),
                "lowercase" to input.lowercase(),
                "Title Case" to input.lowercase().split(Regex("(?<=\\s)|(?=\\s)"))
                    .joinToString("") { it.replaceFirstChar { c -> c.uppercase() } },
                "Sentence case" to input.lowercase().replaceFirstChar { it.uppercase() },
                "aLtErNaTiNg" to input.mapIndexed { i, c -> if (i % 2 == 0) c.lowercaseChar() else c.uppercaseChar() }.joinToString(""),
                "snake_case" to input.trim().lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_'),
                "kebab-case" to input.trim().lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-'),
                "camelCase" to input.trim().lowercase().split(Regex("[^a-z0-9]+")).filter { it.isNotEmpty() }
                    .mapIndexed { i, w -> if (i == 0) w else w.replaceFirstChar { it.uppercase() } }.joinToString("")
            )
            variants.forEach { (name, value) ->
                Text(name, fontWeight = FontWeight.Bold)
                OutputCard(value)
            }
        }
    }
}

@Composable
private fun WordCounterTool(tool: SolutionTool, onBack: () -> Unit) {
    var input by remember { mutableStateOf("") }
    ToolScaffold(tool, onBack) {
        TextIn("Paste or type your text", input, { input = it }, singleLine = false, minLines = 6)
        val words = if (input.isBlank()) 0 else input.trim().split(Regex("\\s+")).size
        val sentences = input.count { it in ".!?" }
        val paragraphs = if (input.isBlank()) 0 else input.split(Regex("\\n\\s*\\n")).count { it.isNotBlank() }
        ToolCard {
            InfoRow("Words", "$words")
            InfoRow("Characters (with spaces)", "${input.length}")
            InfoRow("Characters (no spaces)", "${input.count { !it.isWhitespace() }}")
            InfoRow("Sentences", "$sentences")
            InfoRow("Paragraphs", "$paragraphs")
            InfoRow("Lines", "${if (input.isEmpty()) 0 else input.count { it == '\n' } + 1}")
            InfoRow("Reading time", if (words == 0) "—" else "${maxOf(1, (words / 200.0).roundToInt())} min")
            InfoRow("Speaking time", if (words == 0) "—" else "${maxOf(1, (words / 130.0).roundToInt())} min")
        }
    }
}

@Composable
private fun RepeaterTool(tool: SolutionTool, onBack: () -> Unit) {
    var input by remember { mutableStateOf("") }
    var times by remember { mutableIntStateOf(10) }
    var separator by remember { mutableIntStateOf(0) }
    val output = remember(input, times, separator) {
        if (input.isEmpty()) "" else {
            val sep = listOf(" ", "\n", "", ", ")[separator]
            List(times) { input }.joinToString(sep).take(20000)
        }
    }
    ToolScaffold(tool, onBack) {
        TextIn("Text to repeat", input, { input = it }, singleLine = false, minLines = 2)
        SliderRow("Repeat times", times.toFloat(), 2f..500f, "$times") { times = it.roundToInt() }
        Text("Separator", fontWeight = FontWeight.Bold)
        ChipsRow(listOf("Space", "New line", "None", "Comma"), separator) { separator = it }
        if (output.isNotEmpty()) {
            NoteText("${output.length} characters total")
            OutputCard(output.take(2000) + if (output.length > 2000) "\n… (full text is copied/shared)" else "")
        }
    }
}

@Composable
private fun NumberWordsTool(tool: SolutionTool, onBack: () -> Unit) {
    var input by remember { mutableStateOf("") }
    val words = remember(input) {
        input.replace(",", "").trim().toLongOrNull()?.let { numberToWords(it) }
    }
    ToolScaffold(tool, onBack) {
        NumField("Number (up to 999 trillion)", input, { input = it })
        if (words != null) OutputCard(words)
        else if (input.isNotBlank()) NoteText("Enter a whole number.")
        NoteText("Handy for cheques, forms and invoices: 1250 → \"one thousand two hundred fifty\".")
    }
}

private fun numberToWords(n: Long): String {
    if (n == 0L) return "zero"
    if (n < 0) return "minus " + numberToWords(-n)
    val ones = listOf("", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine",
        "ten", "eleven", "twelve", "thirteen", "fourteen", "fifteen", "sixteen", "seventeen", "eighteen", "nineteen")
    val tens = listOf("", "", "twenty", "thirty", "forty", "fifty", "sixty", "seventy", "eighty", "ninety")
    fun under1000(v: Int): String {
        val parts = mutableListOf<String>()
        if (v >= 100) { parts.add(ones[v / 100] + " hundred") }
        val rest = v % 100
        if (rest in 1..19) parts.add(ones[rest])
        else if (rest >= 20) parts.add(tens[rest / 10] + if (rest % 10 > 0) "-" + ones[rest % 10] else "")
        return parts.joinToString(" ")
    }
    val scales = listOf(1_000_000_000_000L to "trillion", 1_000_000_000L to "billion",
        1_000_000L to "million", 1_000L to "thousand")
    val parts = mutableListOf<String>()
    var remaining = n
    for ((value, name) in scales) {
        if (remaining >= value) {
            parts.add(under1000((remaining / value).toInt()) + " " + name)
            remaining %= value
        }
    }
    if (remaining > 0) parts.add(under1000(remaining.toInt()))
    return parts.joinToString(" ")
}
