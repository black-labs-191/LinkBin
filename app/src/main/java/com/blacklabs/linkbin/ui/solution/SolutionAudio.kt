package com.blacklabs.linkbin.ui.solution

import android.Manifest
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.speech.tts.TextToSpeech
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import kotlin.math.*

@Composable
internal fun AudioToolScreen(tool: SolutionTool, onBack: () -> Unit) {
    when (tool.id) {
        "sound_generator" -> SoundGenTool(tool, onBack)
        "metronome" -> MetronomeTool(tool, onBack)
        "audio_recorder" -> RecorderTool(tool, onBack)
        "voice_changer" -> VoiceChangerTool(tool, onBack)
        "mic_test" -> MicTestTool(tool, onBack)
        "speaker_test" -> SpeakerTestTool(tool, onBack)
        "tuner" -> TunerTool(tool, onBack)
        "noise_meter" -> NoiseMeterTool(tool, onBack)
        "text_to_speech" -> TtsTool(tool, onBack)
        "hearing_test" -> HearingTool(tool, onBack)
        else -> ToolScaffold(tool, onBack) { NoteText("Unavailable.") }
    }
}

// ---------- tone engine ----------
internal class TonePlayer {
    @Volatile var running = false
    private var thread: Thread? = null
    var freq = 440.0
    var wave = 0 // 0 sine, 1 square, 2 triangle, 3 sawtooth, 4 noise
    var volume = 0.7f
    var pan = 0f // -1 left, +1 right

    fun start() {
        if (running) return
        running = true
        thread = Thread {
            val rate = 44100
            val minBuf = AudioTrack.getMinBufferSize(rate, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_16BIT)
            val track = AudioTrack.Builder()
                .setAudioAttributes(AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                .setAudioFormat(AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(rate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build())
                .setBufferSizeInBytes(max(minBuf, 8192))
                .build()
            track.play()
            val buffer = ShortArray(2048)
            var phase = 0.0
            val random = java.util.Random()
            var pink = 0.0
            while (running) {
                val step = 2 * PI * freq / rate
                var i = 0
                while (i < buffer.size) {
                    val sample = when (wave) {
                        1 -> if (sin(phase) >= 0) 0.8 else -0.8
                        2 -> 2 / PI * asin(sin(phase))
                        3 -> 2 * (phase / (2 * PI) - floor(0.5 + phase / (2 * PI)))
                        4 -> { pink = 0.98 * pink + 0.02 * (random.nextDouble() * 2 - 1); pink * 3.5 }
                        else -> sin(phase)
                    }
                    val amp = (sample * volume * 32767).toInt().coerceIn(-32767, 32767)
                    val leftGain = if (pan > 0) 1 - pan else 1f
                    val rightGain = if (pan < 0) 1 + pan else 1f
                    buffer[i] = (amp * leftGain).toInt().toShort()
                    buffer[i + 1] = (amp * rightGain).toInt().toShort()
                    phase += step
                    if (phase > 2 * PI * 1000) phase %= (2 * PI)
                    i += 2
                }
                track.write(buffer, 0, buffer.size)
            }
            runCatching { track.stop(); track.release() }
        }.apply { start() }
    }

    fun stop() { running = false; thread = null }
}

@Composable
private fun SoundGenTool(tool: SolutionTool, onBack: () -> Unit) {
    val player = remember { TonePlayer() }
    var playing by remember { mutableStateOf(false) }
    var freq by remember { mutableFloatStateOf(440f) }
    var wave by remember { mutableIntStateOf(0) }
    var volume by remember { mutableFloatStateOf(0.7f) }
    DisposableEffect(Unit) { onDispose { player.stop() } }
    LaunchedEffect(freq, wave, volume) {
        player.freq = freq.toDouble(); player.wave = wave; player.volume = volume
    }
    ToolScaffold(tool, onBack) {
        ResultCard("Frequency", if (wave == 4) "Noise" else "${freq.roundToInt()} Hz",
            when {
                wave == 4 -> "Pink noise — great for sleep & focus"
                freq < 60 -> "Deep bass — feel it more than hear it"
                freq < 250 -> "Bass range"
                freq < 2000 -> "Midrange — where voices live"
                freq < 8000 -> "Treble range"
                else -> "Very high — young ears only"
            })
        SliderRow("Frequency", ln(freq), ln(20f)..ln(20000f), "${freq.roundToInt()} Hz") { freq = exp(it) }
        ChipsRow(listOf("20", "100", "440", "1k", "5k", "10k", "15k", "20k"), -1) { i ->
            freq = listOf(20f, 100f, 440f, 1000f, 5000f, 10000f, 15000f, 20000f)[i]
        }
        Text("Waveform", fontWeight = FontWeight.Bold)
        ChipsRow(listOf("Sine", "Square", "Triangle", "Sawtooth", "Pink noise"), wave) { wave = it }
        SliderRow("Volume", volume, 0f..1f, "${(volume * 100).roundToInt()}%") { volume = it }
        BigButton(if (playing) "Stop sound" else "Play sound",
            if (playing) Icons.Rounded.Stop else Icons.Rounded.PlayArrow) {
            playing = !playing
            if (playing) player.start() else player.stop()
        }
        NoteText("Useful for testing speakers/headphones, finding rattles, sleep sounds, or annoying mosquitoes (results vary). Keep volume sensible at high frequencies.")
    }
}

// ---------------- Metronome ----------------
@Composable
private fun MetronomeTool(tool: SolutionTool, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val player = remember { TonePlayer().apply { freq = 1200.0; volume = 0.9f } }
    var bpm by remember { mutableIntStateOf(100) }
    var running by remember { mutableStateOf(false) }
    var beat by remember { mutableIntStateOf(0) }
    var beatsPerBar by remember { mutableIntStateOf(4) }
    DisposableEffect(Unit) { onDispose { player.stop() } }
    LaunchedEffect(running, bpm, beatsPerBar) {
        if (!running) return@LaunchedEffect
        var count = 0
        while (running) {
            beat = count % beatsPerBar
            player.freq = if (beat == 0) 1600.0 else 1000.0
            player.start()
            delay(70)
            player.stop()
            vibrate(ctx, longArrayOf(0, if (beat == 0) 70 else 35))
            count++
            delay((60000L / bpm - 70).coerceAtLeast(50))
        }
    }
    ToolScaffold(tool, onBack) {
        Text("$bpm BPM", fontSize = 52.sp, fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        Text(when {
            bpm < 60 -> "Largo — very slow"; bpm < 76 -> "Adagio — slow"
            bpm < 108 -> "Andante — walking pace"; bpm < 120 -> "Moderato"
            bpm < 156 -> "Allegro — fast & bright"; bpm < 176 -> "Vivace"
            else -> "Presto — very fast"
        }, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            repeat(beatsPerBar) { i ->
                Box(Modifier.padding(6.dp).size(if (i == 0) 30.dp else 24.dp).clip(CircleShape)
                    .background(if (running && beat == i) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.surfaceVariant))
            }
        }
        SliderRow("Tempo", bpm.toFloat(), 30f..240f, "$bpm") { bpm = it.roundToInt() }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick = { bpm = (bpm - 5).coerceAtLeast(30) }, Modifier.weight(1f)) { Text("−5") }
            OutlinedButton(onClick = { bpm = (bpm - 1).coerceAtLeast(30) }, Modifier.weight(1f)) { Text("−1") }
            OutlinedButton(onClick = { bpm = (bpm + 1).coerceAtMost(240) }, Modifier.weight(1f)) { Text("+1") }
            OutlinedButton(onClick = { bpm = (bpm + 5).coerceAtMost(240) }, Modifier.weight(1f)) { Text("+5") }
        }
        Text("Beats per bar", fontWeight = FontWeight.Bold)
        ChipsRow(listOf("2", "3", "4", "6"), listOf(2, 3, 4, 6).indexOf(beatsPerBar)) {
            beatsPerBar = listOf(2, 3, 4, 6)[it]
        }
        BigButton(if (running) "Stop" else "Start metronome",
            if (running) Icons.Rounded.Stop else Icons.Rounded.PlayArrow) { running = !running }
    }
}

// ---------------- Recorder / Voice changer ----------------
internal class VoiceRecorder(private val ctx: Context) {
    private var recorder: MediaRecorder? = null
    var file: File? = null
    var recording = false
    fun start(name: String): Boolean = runCatching {
        val dir = File(ctx.filesDir, "linksolution_audio").apply { mkdirs() }
        val out = File(dir, name)
        file = out
        val rec = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(ctx)
        else @Suppress("DEPRECATION") MediaRecorder()
        rec.setAudioSource(MediaRecorder.AudioSource.MIC)
        rec.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
        rec.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
        rec.setAudioEncodingBitRate(128000)
        rec.setAudioSamplingRate(44100)
        rec.setOutputFile(out.absolutePath)
        rec.prepare(); rec.start()
        recorder = rec; recording = true
        true
    }.getOrDefault(false)

    fun stop(): File? {
        runCatching { recorder?.stop() }
        runCatching { recorder?.release() }
        recorder = null; recording = false
        return file
    }
}

@Composable
private fun RecorderTool(tool: SolutionTool, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val recorder = remember { VoiceRecorder(ctx) }
    var recording by remember { mutableStateOf(false) }
    var seconds by remember { mutableIntStateOf(0) }
    var recordings by remember { mutableStateOf(listRecordings(ctx)) }
    var playingFile by remember { mutableStateOf<String?>(null) }
    val player = remember { MediaPlayer() }
    DisposableEffect(Unit) { onDispose { recorder.stop(); runCatching { player.release() } } }
    LaunchedEffect(recording) {
        if (recording) { seconds = 0; while (recording) { delay(1000); if (recording) seconds++ } }
    }
    ToolScaffold(tool, onBack) {
        PermissionGate(Manifest.permission.RECORD_AUDIO, "Recording needs microphone permission.") {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Box(Modifier.size(150.dp).clip(CircleShape)
                    .background(if (recording) Color(0xFFE53935) else MaterialTheme.colorScheme.primary)
                    .clickable {
                        if (recording) {
                            recorder.stop(); recording = false
                            recordings = listRecordings(ctx)
                        } else {
                            val name = "rec-${System.currentTimeMillis()}.m4a"
                            if (recorder.start(name)) recording = true
                            else ctx.toast("Could not start recording")
                        }
                    }, contentAlignment = Alignment.Center) {
                    Icon(if (recording) Icons.Rounded.Stop else Icons.Rounded.Mic,
                        contentDescription = "Record", tint = Color.White, modifier = Modifier.size(64.dp))
                }
            }
            Text(if (recording) "Recording… ${seconds / 60}:${String.format(Locale.US, "%02d", seconds % 60)} — tap to stop"
            else "Tap the mic to record", textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
                fontWeight = FontWeight.Bold)
            if (recordings.isNotEmpty()) Text("Your recordings", fontWeight = FontWeight.Bold, fontSize = 17.sp)
            recordings.forEach { file ->
                ToolCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(file.name, fontWeight = FontWeight.SemiBold)
                            Text("${fmt(file.length() / 1024.0, 0)} KB",
                                color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                        }
                        IconButton(onClick = {
                            if (playingFile == file.absolutePath) {
                                runCatching { player.stop() }; playingFile = null
                            } else {
                                runCatching {
                                    player.reset(); player.setDataSource(file.absolutePath)
                                    player.setOnCompletionListener { playingFile = null }
                                    player.prepare(); player.start(); playingFile = file.absolutePath
                                }
                            }
                        }) {
                            Icon(if (playingFile == file.absolutePath) Icons.Rounded.Stop
                            else Icons.Rounded.PlayArrow, contentDescription = "Play")
                        }
                        IconButton(onClick = {
                            file.delete(); recordings = listRecordings(ctx)
                        }) { Icon(Icons.Rounded.Delete, contentDescription = "Delete") }
                    }
                }
            }
        }
    }
}

internal fun listRecordings(ctx: Context): List<File> {
    val dir = File(ctx.filesDir, "linksolution_audio")
    return dir.listFiles()?.filter { it.extension == "m4a" }?.sortedByDescending { it.lastModified() } ?: emptyList()
}

@Composable
private fun VoiceChangerTool(tool: SolutionTool, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val recorder = remember { VoiceRecorder(ctx) }
    var recording by remember { mutableStateOf(false) }
    var recorded by remember { mutableStateOf<File?>(null) }
    var effect by remember { mutableIntStateOf(0) }
    val player = remember { MediaPlayer() }
    DisposableEffect(Unit) { onDispose { recorder.stop(); runCatching { player.release() } } }
    // name, pitch, speed
    val effects = listOf(
        Triple("Normal", 1f, 1f), Triple("Chipmunk", 1.9f, 1.15f),
        Triple("Deep voice", 0.55f, 0.9f), Triple("Giant", 0.4f, 0.75f),
        Triple("Robot-ish", 0.8f, 0.85f), Triple("Fast talker", 1.2f, 1.6f),
        Triple("Slow-mo", 0.7f, 0.55f), Triple("Child", 1.5f, 1.05f)
    )
    ToolScaffold(tool, onBack) {
        PermissionGate(Manifest.permission.RECORD_AUDIO, "Voice changer needs microphone permission.") {
            BigButton(if (recording) "Stop recording" else "Record your voice",
                if (recording) Icons.Rounded.Stop else Icons.Rounded.Mic) {
                if (recording) {
                    recorded = recorder.stop(); recording = false
                } else {
                    if (recorder.start("voice-${System.currentTimeMillis()}.m4a")) recording = true
                    else ctx.toast("Could not start recording")
                }
            }
            Text("Pick an effect", fontWeight = FontWeight.Bold)
            ChipsRow(effects.map { it.first }, effect) { effect = it }
            BigButton("Play with ${effects[effect].first} effect", Icons.Rounded.PlayArrow,
                enabled = recorded != null && !recording) {
                val file = recorded ?: return@BigButton
                runCatching {
                    player.reset(); player.setDataSource(file.absolutePath); player.prepare()
                    val (_, pitch, speed) = effects[effect]
                    player.playbackParams = player.playbackParams.setPitch(pitch).setSpeed(speed)
                    player.start()
                }.onFailure { ctx.toast("Playback failed") }
            }
            NoteText("Effects change pitch and speed of your recording in real time. Record a short sentence, then try each effect. Your recording stays on this phone (find it in Voice Recorder).")
        }
    }
}

// ---------------- Mic level / noise / tuner (shared mic capture) ----------------
@Composable
internal fun rememberMicSamples(
    enabled: Boolean, bufferSize: Int = 4096, onSamples: (ShortArray, Int) -> Unit
) {
    LaunchedEffect(enabled) {
        if (!enabled) return@LaunchedEffect
        withContext(Dispatchers.IO) {
            val rate = 44100
            val minBuf = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
            val record = runCatching {
                AudioRecord(
                    MediaRecorder.AudioSource.MIC, rate, AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT, max(minBuf, bufferSize * 2)
                )
            }.getOrNull() ?: return@withContext
            if (record.state != AudioRecord.STATE_INITIALIZED) { record.release(); return@withContext }
            val buffer = ShortArray(bufferSize)
            record.startRecording()
            try {
                while (isActive) {
                    val read = record.read(buffer, 0, buffer.size)
                    if (read > 0) onSamples(buffer.copyOf(read), rate)
                }
            } finally {
                runCatching { record.stop() }; record.release()
            }
        }
    }
}

internal fun rmsLevel(samples: ShortArray): Double {
    if (samples.isEmpty()) return 0.0
    var sum = 0.0
    for (s in samples) sum += s.toDouble() * s
    return sqrt(sum / samples.size) / 32768.0
}

@Composable
private fun MicTestTool(tool: SolutionTool, onBack: () -> Unit) {
    var level by remember { mutableFloatStateOf(0f) }
    var peak by remember { mutableFloatStateOf(0f) }
    var running by remember { mutableStateOf(true) }
    ToolScaffold(tool, onBack) {
        PermissionGate(Manifest.permission.RECORD_AUDIO, "Mic test needs microphone permission.") {
            rememberMicSamples(running) { samples, _ ->
                val l = rmsLevel(samples).toFloat()
                level = l
                if (l > peak) peak = l
            }
            ResultCard("Microphone level", "${(level * 100).roundToInt()}%",
                if (level < 0.01f) "Very quiet — say something!" else "Mic is picking up sound ✓")
            ToolCard {
                Canvas(Modifier.fillMaxWidth().height(54.dp)) {
                    val segments = 24
                    val lit = (level * segments * 2.2f).toInt().coerceIn(0, segments)
                    val segW = size.width / segments
                    for (i in 0 until segments) {
                        val color = when {
                            i < segments * 0.6 -> Color(0xFF43A047)
                            i < segments * 0.85 -> Color(0xFFFFB300)
                            else -> Color(0xFFE53935)
                        }
                        drawRoundRect(
                            if (i < lit) color else color.copy(alpha = 0.18f),
                            topLeft = Offset(i * segW + 2, 0f),
                            size = androidx.compose.ui.geometry.Size(segW - 4, size.height),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(6f)
                        )
                    }
                }
                InfoRow("Peak this session", "${(peak * 100).roundToInt()}%")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = { running = !running }, Modifier.weight(1f)) {
                    Text(if (running) "Pause" else "Resume")
                }
                OutlinedButton(onClick = { peak = 0f }, Modifier.weight(1f)) { Text("Reset peak") }
            }
            NoteText("Speak, clap or blow gently. If the bar never moves, check the mic isn't blocked by a case or dirt.")
        }
    }
}

@Composable
private fun NoiseMeterTool(tool: SolutionTool, onBack: () -> Unit) {
    var db by remember { mutableFloatStateOf(0f) }
    var maxDb by remember { mutableFloatStateOf(0f) }
    var running by remember { mutableStateOf(true) }
    ToolScaffold(tool, onBack) {
        PermissionGate(Manifest.permission.RECORD_AUDIO, "Noise meter needs microphone permission.") {
            rememberMicSamples(running) { samples, _ ->
                val rms = rmsLevel(samples)
                // rough calibration: full-scale ≈ 100 dB SPL on typical phones
                val value = if (rms > 0.0001) (20 * log10(rms) + 100).toFloat().coerceIn(20f, 120f) else 20f
                db = db * 0.6f + value * 0.4f
                if (db > maxDb) maxDb = db
            }
            ResultCard("Sound level (approx.)", "${db.roundToInt()} dB",
                when {
                    db < 40 -> "Quiet — like a library"
                    db < 60 -> "Normal conversation level"
                    db < 75 -> "Busy street / vacuum cleaner"
                    db < 90 -> "Loud — long exposure can harm hearing"
                    else -> "Very loud — protect your ears!"
                })
            ToolCard {
                LinearProgressIndicator(
                    progress = { (db / 120f).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(16.dp).clip(RoundedCornerShape(8.dp)),
                    color = when { db < 60 -> Color(0xFF43A047); db < 85 -> Color(0xFFFFB300); else -> Color(0xFFE53935) }
                )
                InfoRow("Loudest this session", "${maxDb.roundToInt()} dB")
                InfoRow("Whisper", "≈ 30 dB"); InfoRow("Conversation", "≈ 60 dB")
                InfoRow("Traffic", "≈ 85 dB"); InfoRow("Concert", "≈ 110 dB")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = { running = !running }, Modifier.weight(1f)) {
                    Text(if (running) "Pause" else "Resume")
                }
                OutlinedButton(onClick = { maxDb = 0f }, Modifier.weight(1f)) { Text("Reset max") }
            }
            NoteText("Phone mics aren't calibrated sound meters, so treat this as a close estimate (±5 dB), not a safety measurement.")
        }
    }
}

@Composable
private fun TunerTool(tool: SolutionTool, onBack: () -> Unit) {
    var freq by remember { mutableFloatStateOf(0f) }
    var running by remember { mutableStateOf(true) }
    ToolScaffold(tool, onBack) {
        PermissionGate(Manifest.permission.RECORD_AUDIO, "The tuner listens through the microphone.") {
            rememberMicSamples(running, 8192) { samples, rate ->
                val f = detectPitch(samples, rate)
                if (f != null) freq = f
            }
            val note = if (freq > 0) nearestNote(freq.toDouble()) else null
            ResultCard(
                if (note != null) "Nearest note" else "Play a note…",
                note?.first ?: "—",
                if (note != null) "${fmt(freq.toDouble(), 1)} Hz · ${if (note.second >= 0) "+" else ""}${note.second.roundToInt()} cents"
                else "Guitar, piano, voice — one clear note at a time"
            )
            if (note != null) {
                ToolCard {
                    Canvas(Modifier.fillMaxWidth().height(70.dp)) {
                        val c = center
                        drawLine(Color.Gray, Offset(0f, c.y), Offset(size.width, c.y), 3f)
                        drawLine(Color(0xFF43A047), Offset(c.x, 0f), Offset(c.x, size.height), 4f)
                        val x = c.x + (note.second / 50.0).toFloat().coerceIn(-1f, 1f) * size.width * 0.48f
                        drawCircle(
                            if (abs(note.second) < 6) Color(0xFF43A047) else Color(0xFFFF8A3D),
                            16f, Offset(x, c.y)
                        )
                    }
                    Text(
                        when {
                            abs(note.second) < 6 -> "In tune ✓"
                            note.second < 0 -> "Flat — tune up ↑"
                            else -> "Sharp — tune down ↓"
                        },
                        textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
                        fontWeight = FontWeight.Bold, fontSize = 17.sp
                    )
                }
            }
            Button(onClick = { running = !running }, Modifier.fillMaxWidth()) {
                Text(if (running) "Pause listening" else "Resume listening")
            }
            NoteText("Standard tuning A4 = 440 Hz. Works best in a quiet room, close to the instrument.")
        }
    }
}

private fun detectPitch(samples: ShortArray, rate: Int): Float? {
    if (rmsLevel(samples) < 0.02) return null
    val n = samples.size
    val minPeriod = rate / 1000   // up to 1000 Hz
    val maxPeriod = rate / 50     // down to 50 Hz
    var bestPeriod = -1
    var bestCorr = 0.0
    // normalised autocorrelation
    var energy = 0.0
    for (s in samples) energy += s.toDouble() * s
    if (energy == 0.0) return null
    for (period in minPeriod..maxPeriod) {
        var corr = 0.0
        val limit = n - period
        var i = 0
        while (i < limit) {
            corr += samples[i].toDouble() * samples[i + period]
            i += 2
        }
        val norm = corr / energy * 2
        if (norm > bestCorr) { bestCorr = norm; bestPeriod = period }
    }
    if (bestPeriod <= 0 || bestCorr < 0.55) return null
    return rate.toFloat() / bestPeriod
}

private fun nearestNote(freq: Double): Pair<String, Double> {
    val names = listOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")
    val midi = 69 + 12 * log2(freq / 440.0)
    val rounded = midi.roundToInt()
    val cents = (midi - rounded) * 100
    val name = names[((rounded % 12) + 12) % 12] + (rounded / 12 - 1)
    return name to cents
}

// ---------------- Speaker test ----------------
@Composable
private fun SpeakerTestTool(tool: SolutionTool, onBack: () -> Unit) {
    val player = remember { TonePlayer().apply { freq = 660.0; volume = 0.8f } }
    var playing by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    DisposableEffect(Unit) { onDispose { player.stop() } }
    fun play(label: String, pan: Float, freq: Double = 660.0) {
        scope.launch {
            player.stop(); delay(60)
            player.pan = pan; player.freq = freq; player.wave = 0
            playing = label; player.start()
            delay(1800)
            player.stop(); if (playing == label) playing = null
        }
    }
    ToolScaffold(tool, onBack) {
        NoteText("Best with headphones or earbuds. Each test plays for about 2 seconds.")
        BigButton("Left channel only", Icons.Rounded.VolumeUp) { play("L", -1f) }
        BigButton("Right channel only", Icons.Rounded.VolumeUp) { play("R", 1f) }
        BigButton("Both channels (centre)", Icons.Rounded.SurroundSound) { play("C", 0f) }
        BigButton("Bass sweep tone (60 Hz)", Icons.Rounded.GraphicEq) { play("B", 0f, 60.0) }
        BigButton("Treble tone (8 kHz)", Icons.Rounded.GraphicEq) { play("T", 0f, 8000.0) }
        if (playing != null) {
            Text("Playing: ${when (playing) { "L" -> "LEFT ear"; "R" -> "RIGHT ear"; "C" -> "both ears"; "B" -> "deep bass"; else -> "high treble" }}",
                textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(), fontWeight = FontWeight.Bold)
        }
        NoteText("If one side is silent, check the earbud, cable, Bluetooth balance settings, and clean any lint from the speaker grille.")
    }
}

// ---------------- Text to speech ----------------
@Composable
private fun TtsTool(tool: SolutionTool, onBack: () -> Unit) {
    val ctx = LocalContext.current
    var text by remember { mutableStateOf("Hello! LinkSolution can read anything out loud.") }
    var speed by remember { mutableFloatStateOf(1f) }
    var pitch by remember { mutableFloatStateOf(1f) }
    var ready by remember { mutableStateOf(false) }
    val tts = remember {
        var engine: TextToSpeech? = null
        engine = TextToSpeech(ctx) { status ->
            if (status == TextToSpeech.SUCCESS) {
                engine?.language = Locale.getDefault()
                ready = true
            }
        }
        engine
    }
    DisposableEffect(Unit) { onDispose { tts?.stop(); tts?.shutdown() } }
    ToolScaffold(tool, onBack) {
        TextIn("Text to speak", text, { text = it }, singleLine = false, minLines = 4)
        SliderRow("Speed", speed, 0.5f..2f, "${fmt(speed.toDouble(), 1)}×") { speed = it }
        SliderRow("Pitch", pitch, 0.5f..2f, "${fmt(pitch.toDouble(), 1)}×") { pitch = it }
        BigButton(if (ready) "Speak" else "Loading voice…", Icons.Rounded.RecordVoiceOver, enabled = ready) {
            tts?.setSpeechRate(speed); tts?.setPitch(pitch)
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "linksolution")
        }
        OutlinedButton(onClick = { tts?.stop() }, Modifier.fillMaxWidth()) { Text("Stop") }
        NoteText("Uses your phone's built-in voice. If it sounds robotic or a language is missing, download voices in Android Settings → Accessibility → Text-to-speech.")
    }
}

// ---------------- Hearing test ----------------
@Composable
private fun HearingTool(tool: SolutionTool, onBack: () -> Unit) {
    val player = remember { TonePlayer().apply { volume = 0.55f } }
    val freqs = listOf(250, 500, 1000, 2000, 4000, 6000, 8000, 10000, 12000, 14000, 16000, 18000)
    var step by remember { mutableIntStateOf(-1) }
    var heard by remember { mutableStateOf(listOf<Boolean>()) }
    var playing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    DisposableEffect(Unit) { onDispose { player.stop() } }
    fun playTone(f: Int) {
        scope.launch {
            playing = true
            player.freq = f.toDouble(); player.wave = 0; player.start()
            delay(1600); player.stop(); playing = false
        }
    }
    ToolScaffold(tool, onBack) {
        if (step < 0) {
            NoteText("Put on headphones in a quiet room, set volume to about 50%, then press Start. You'll hear tones from low to very high — tap whether you heard each one.")
            BigButton("Start hearing test", Icons.Rounded.Hearing) {
                heard = emptyList(); step = 0; playTone(freqs[0])
            }
        } else if (step < freqs.size) {
            ResultCard("Tone ${step + 1} of ${freqs.size}", "${freqs[step]} Hz",
                if (playing) "Playing…" else "Did you hear it?")
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = {
                    heard = heard + true; step++
                    if (step < freqs.size) playTone(freqs[step])
                }, Modifier.weight(1f).height(56.dp), shape = RoundedCornerShape(18.dp)) {
                    Text("I heard it", fontWeight = FontWeight.Bold)
                }
                OutlinedButton(onClick = {
                    heard = heard + false; step++
                    if (step < freqs.size) playTone(freqs[step])
                }, Modifier.weight(1f).height(56.dp), shape = RoundedCornerShape(18.dp)) {
                    Text("Not heard")
                }
            }
            OutlinedButton(onClick = { playTone(freqs[step]) }, Modifier.fillMaxWidth()) {
                Text("Play again")
            }
        } else {
            val highest = freqs.zip(heard).lastOrNull { it.second }?.first
            ResultCard("Your result",
                if (highest != null) "Up to $highest Hz" else "No tones heard",
                when {
                    highest == null -> "Check volume/headphones and retry"
                    highest >= 16000 -> "Excellent high-frequency hearing"
                    highest >= 12000 -> "Good — typical for adults"
                    highest >= 8000 -> "Mild high-frequency loss is common with age"
                    else -> "Consider a professional hearing check"
                })
            ToolCard {
                freqs.zip(heard).forEach { (f, h) ->
                    InfoRow("$f Hz", if (h) "Heard ✓" else "Not heard")
                }
            }
            BigButton("Test again", Icons.Rounded.Refresh) {
                heard = emptyList(); step = 0; playTone(freqs[0])
            }
            NoteText("A fun screening, not a medical test. Headphone quality and volume affect results a lot.")
        }
    }
}
