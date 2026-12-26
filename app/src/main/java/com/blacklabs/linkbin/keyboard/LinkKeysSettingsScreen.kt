package com.blacklabs.linkbin.keyboard

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewModule
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private enum class LkPage { HOME, LANGUAGES, TYPING, KEYPRESS, APPEARANCE, THEMES, CUSTOM_THEME, LAYOUT, ROWS, CLIPBOARD, PRIVACY, LICENSES }

private data class LkEntry(val title: String, val subtitle: String, val page: LkPage, val icon: ImageVector, val tint: Color, val keywords: String)

private fun lkEntries(): List<LkEntry> = listOf(
    LkEntry("Languages & layouts", "English, Urdu, Arabic, Hindi", LkPage.LANGUAGES, Icons.Rounded.Language, Color(0xFF2E7D32), "language urdu arabic hindi english layout globe"),
    LkEntry("Typing", "Autocorrect, suggestions, glide", LkPage.TYPING, Icons.Rounded.Keyboard, Color(0xFF1565C0), "autocorrect suggestion glide swipe capitalize dictionary learn"),
    LkEntry("Key press", "Haptics, sounds, key popup", LkPage.KEYPRESS, Icons.Rounded.TouchApp, Color(0xFF6A1B9A), "haptic vibration sound click popup press"),
    LkEntry("Appearance", "Thousands of themes and how keys look", LkPage.APPEARANCE, Icons.Rounded.Palette, Color(0xFFC2185B), "theme color dark light font border custom background photo"),
    LkEntry("Layout & size", "Key size, rows, one-handed", LkPage.LAYOUT, Icons.Rounded.Tune, Color(0xFF3949AB), "size height spacing corner one handed number row resize"),
    LkEntry("Rows & bars", "Toolbar, suggestion bar, emoji row", LkPage.ROWS, Icons.Rounded.ViewModule, Color(0xFF00838F), "toolbar suggestion emoji row bar order"),
    LkEntry("Clipboard", "History, pins, clear", LkPage.CLIPBOARD, Icons.Rounded.ContentPaste, Color(0xFFEF6C00), "clipboard copy paste history pin"),
    LkEntry("Privacy", "Incognito, learned words, licenses", LkPage.PRIVACY, Icons.Rounded.Lock, Color(0xFF455A64), "privacy incognito password learn data license about")
)

private fun isEnabled(ctx: Context): Boolean {
    val imm = ctx.getSystemService(InputMethodManager::class.java) ?: return false
    return imm.enabledInputMethodList.any { it.packageName == ctx.packageName }
}
private fun isActive(ctx: Context): Boolean =
    Settings.Secure.getString(ctx.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
        ?.startsWith(ctx.packageName) == true

/**
 * LinkKeys settings home + sub-screens, in the style of the reference screenshot:
 * big title, live status, grouped rounded cards, and a LIVE keyboard preview pinned at the
 * top of every sub-screen so every change is visible instantly. Coordinator wires navigation
 * to this single entry point.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LinkKeysSettingsScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val prefs = remember { LinkKeysPrefs(ctx) }
    var pageStack by remember { mutableStateOf(listOf(LkPage.HOME)) }
    val page = pageStack.last()
    fun openPage(p: LkPage) { pageStack = com.blacklabs.linkbin.ui.nav.innerStackAfterOpen(pageStack, p) }
    fun backPage() { pageStack = com.blacklabs.linkbin.ui.nav.innerStackAfterBack(pageStack) }
    var version by remember { mutableIntStateOf(0) }
    var tryTheme by remember { mutableStateOf<LinkKeysTheme?>(null) }
    com.blacklabs.linkbin.InnerBackHandler(tryTheme != null || pageStack.size > 1) {
        if (tryTheme != null) tryTheme = null else backPage()
    }
    val bump: () -> Unit = { version++ }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { if (pageStack.size > 1) backPage() else onBack() }) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
            Text(
                when (page) {
                    LkPage.HOME -> "LinkKeys"
                    LkPage.THEMES -> "Themes"
                    LkPage.CUSTOM_THEME -> "My theme"
                    LkPage.LICENSES -> "Open-source licenses"
                    else -> lkEntries().firstOrNull { it.page == page }?.title ?: "LinkKeys"
                },
                fontSize = 20.sp, fontWeight = FontWeight.Bold
            )
        }
        // Live preview is pinned above every page (home included) and never scrolls away:
        // every slider, toggle and theme tap is visible on the real keyboard instantly.
        LivePreview(
            prefs, version, tryTheme,
            onApplyTry = {
                tryTheme?.let { t ->
                    prefs.themeMode = "manual"; prefs.themeId = t.id; prefs.pushThemeRecent(t.id)
                }
                tryTheme = null; version++
            },
            onDoneTry = { tryTheme = null },
            onShuffle = {
                prefs.themeMode = "manual"
                prefs.themeId = "t${Random.nextInt(LinkKeysThemes.count)}"
                prefs.pushThemeRecent(prefs.themeId); tryTheme = null; version++
            },
            onOpenThemes = { openPage(LkPage.THEMES) }
        )
        Box(Modifier.fillMaxSize()) {
            when (page) {
                LkPage.HOME -> HomePage(ctx, prefs, open = { openPage(it) }, openThemes = { openPage(LkPage.THEMES) })
                LkPage.LANGUAGES -> LanguagesPage(prefs, bump)
                LkPage.TYPING -> TypingPage(prefs, bump)
                LkPage.KEYPRESS -> KeyPressPage(prefs, bump)
                LkPage.APPEARANCE -> AppearancePage(prefs, bump, openThemes = { openPage(LkPage.THEMES) }, openCustom = { openPage(LkPage.CUSTOM_THEME) })
                LkPage.THEMES -> ThemesPage(
                    prefs, bump,
                    onTry = { tryTheme = it },
                    onApplied = { tryTheme = null },
                    openCustom = { openPage(LkPage.CUSTOM_THEME) }
                )
                LkPage.CUSTOM_THEME -> CustomThemePage(ctx, prefs, bump)
                LkPage.LAYOUT -> LayoutPage(prefs, bump)
                LkPage.ROWS -> RowsPage(prefs, bump)
                LkPage.CLIPBOARD -> ClipboardPage(prefs, bump)
                LkPage.PRIVACY -> PrivacyPage(prefs, bump, openLicenses = { openPage(LkPage.LICENSES) })
                LkPage.LICENSES -> LicensesPage()
            }
        }
    }
}

/** The real keyboard view in preview mode — typing here demos into the line above it. */
@Composable
private fun LivePreview(
    prefs: LinkKeysPrefs, version: Int, tryTheme: LinkKeysTheme? = null,
    onApplyTry: () -> Unit = {}, onDoneTry: () -> Unit = {},
    onShuffle: () -> Unit = {}, onOpenThemes: () -> Unit = {}
) {
    val ctx = LocalContext.current
    var demo by remember { mutableStateOf("") }
    var shifted by remember { mutableStateOf(false) }
    val shownTheme = tryTheme ?: LinkKeysThemes.active(ctx, prefs)
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(shownTheme.name, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                Text(
                    "${shownTheme.category} · ${LinkKeysThemes.styleLabel(shownTheme)} · ${shownTheme.shape.replaceFirstChar { it.uppercase() }} keys",
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1
                )
            }
            IconButton(onClick = onShuffle) { Icon(Icons.Rounded.Shuffle, contentDescription = "Random theme") }
            TextButton(onClick = onOpenThemes) { Text("Themes") }
        }
        Spacer(Modifier.height(4.dp))
        Box(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant).padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (demo.isEmpty()) "Try typing here — this is your real keyboard" else demo,
                    fontSize = 15.sp, modifier = Modifier.weight(1f)
                )
                if (demo.isNotEmpty()) TextButton(onClick = { demo = "" }) { Text("Clear") }
            }
        }
        if (tryTheme != null) {
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Trying: ${tryTheme.name}", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Button(onClick = onApplyTry) { Text("Apply") }
                Spacer(Modifier.width(8.dp))
                OutlinedButton(onClick = onDoneTry) { Text("Done") }
            }
        }
        Spacer(Modifier.height(8.dp))
        AndroidView(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp)),
            factory = { c ->
                LinkKeysView(c, object : LkListener {
                    override fun onLkKey(key: LkKey) {
                        previewFeedback(ctx, prefs)
                        when {
                            key.action.startsWith("char:") -> {
                                var t = key.action.removePrefix("char:")
                                if (shifted && t.length == 1) { t = t.uppercase(); shifted = false }
                                demo += t
                            }
                            key.action == "space" -> demo += " "
                            key.action == "delete" -> demo = demo.dropLast(1)
                            key.action == "deleteword" -> demo = demo.trimEnd().substringBeforeLast(' ', "")
                            key.action == "enter" -> demo += "\n"
                            key.action == "shift" -> shifted = !shifted
                        }
                    }
                    override fun onSuggestion(word: String) {
                        demo = demo.substringBeforeLast(' ', "") + (if (demo.contains(' ')) " " else "") + word + " "
                    }
                    override fun onGlide(path: String) {
                        val m = LinkKeysDictionary.glideMatch(path, prefs.learnedWords())
                        if (m != null) demo += "$m "
                    }
                    override fun onPasteClip(text: String) { demo += text }
                    override fun onClipPin(text: String) {}
                    override fun onClipDelete(text: String) {}
                    override fun onEmoji(emoji: String) { demo += emoji }
                    override fun onKaomoji(text: String) { demo += text }
                }).apply { previewMode = true }
            },
            update = { view ->
                view.prefs = prefs
                view.theme = tryTheme ?: LinkKeysThemes.active(view.context, prefs)
                view.lang = prefs.currentLang
                view.shifted = shifted
                view.incognitoOn = prefs.incognito
                view.clips = prefs.clips()
                val last = demo.substringAfterLast(' ').substringAfterLast('\n')
                view.suggestions = if (prefs.suggestions && last.isNotEmpty() && last.all { it.isLetter() })
                    LinkKeysDictionary.suggestions(last, prefs.learnedWords()) else emptyList()
                view.refresh()
            }
        )
        Spacer(Modifier.height(10.dp))
    }
    // version is read so any settings change recomposes (and re-updates) the preview.
    @Suppress("UNUSED_EXPRESSION") version
}

@Composable
private fun HomePage(ctx: Context, prefs: LinkKeysPrefs, open: (LkPage) -> Unit, openThemes: () -> Unit = {}) {
    var tick by remember { mutableIntStateOf(0) }
    // Returning from Android's keyboard settings updates the setup card at
    // once; the slow poll below only covers picking LinkKeys in the input
    // method picker, which happens without leaving this screen.
    com.blacklabs.linkbin.ui.common.OnResumeEffect { tick++ }
    LaunchedEffect(Unit) { while (true) { delay(1500); tick++ } }
    val enabled = remember(tick) { isEnabled(ctx) }
    val active = remember(tick) { isActive(ctx) }
    var query by remember { mutableStateOf("") }
    val searching = query.isNotBlank()
    val entries = lkEntries().filter {
        !searching || it.title.contains(query, true) || it.subtitle.contains(query, true) ||
            it.keywords.contains(query, true)
    }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Card(
                Modifier.fillMaxWidth().padding(top = 4.dp),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            ) {
                Column(Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(52.dp).clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.surface),
                            contentAlignment = Alignment.Center
                        ) { Icon(Icons.Rounded.Keyboard, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(29.dp)) }
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text("LinkKeys", fontSize = 24.sp, fontWeight = FontWeight.Bold)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Rounded.CheckCircle, contentDescription = null,
                                    tint = if (active) Color(0xFF2E7D32) else MaterialTheme.colorScheme.outline,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    when {
                                        active -> "Your active keyboard"
                                        enabled -> "Enabled — now select LinkKeys"
                                        else -> "Not set up yet — two quick steps below"
                                    },
                                    fontSize = 13.5.sp
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(onClick = openThemes, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.Palette, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(6.dp)); Text("${LinkKeysThemes.count} themes")
                        }
                        OutlinedButton(onClick = { open(LkPage.KEYPRESS) }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.TouchApp, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(6.dp)); Text("Feel & sound")
                        }
                    }
                }
            }
        }
        if (!active) item {
            Card(
                Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            ) {
                Column(Modifier.padding(18.dp)) {
                    Text("Set up LinkKeys", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "1. Tap “Enable LinkKeys” and switch it on in Android settings.\n" +
                        "2. Come back and tap “Select LinkKeys”, then choose it.\n" +
                        "Android asks for this once for every keyboard — LinkKeys types only on this phone and sends nothing anywhere.",
                        fontSize = 14.sp
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(onClick = {
                            ctx.startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        }, enabled = !enabled) { Text(if (enabled) "✓ Enabled" else "1 · Enable LinkKeys") }
                        OutlinedButton(onClick = {
                            ctx.getSystemService(InputMethodManager::class.java)?.showInputMethodPicker()
                        }, enabled = enabled) { Text("2 · Select LinkKeys") }
                    }
                }
            }
        }
        item {
            OutlinedTextField(
                value = query, onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Search settings") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true, shape = RoundedCornerShape(18.dp)
            )
        }
        if (searching) {
            if (entries.isEmpty()) item {
                Text(
                    "No settings match “$query”. Try “theme”, “vibration” or “language”.",
                    fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            }
            items(entries) { e -> EntryCard(e) { open(e.page) } }
        } else {
            item { Text("Typing", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary) }
            items(entries.take(3)) { e -> EntryCard(e) { open(e.page) } }
            item { Text("Keyboard", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary) }
            items(entries.drop(3)) { e -> EntryCard(e) { open(e.page) } }
        }
        item {
            Text(
                "LinkKeys works fully offline: suggestions, autocorrect, glide typing, clipboard and themes never leave this phone. " +
                "Password fields automatically turn off suggestions and learning.",
                fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 12.dp)
            )
        }
    }
}

@Composable
private fun EntryCard(e: LkEntry, onClick: () -> Unit) {
    Card(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).clickable { onClick() },
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(52.dp).clip(RoundedCornerShape(16.dp)).background(e.tint.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) { Icon(e.icon, contentDescription = null, tint = e.tint, modifier = Modifier.size(27.dp)) }
            Spacer(Modifier.width(14.dp))
            Column {
                Text(e.title, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                Text(e.subtitle, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

// ---------- shared controls ----------
@Composable
private fun SettingsList(content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit) {
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
}

@Composable
private fun ToggleRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
            .clickable { onChange(!checked) }.padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 16.sp)
            if (subtitle.isNotEmpty()) Text(subtitle, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun SliderRow(
    title: String, subtitle: String, value: Int, range: IntRange, unit: String,
    onFinished: (() -> Unit)? = null, onChange: (Int) -> Unit
) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Row {
            Column(Modifier.weight(1f)) {
                Text(title, fontSize = 16.sp)
                if (subtitle.isNotEmpty()) Text(subtitle, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text("$value$unit", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        }
        Slider(
            value = value.toFloat(),
            onValueChange = { onChange(it.toInt()) },
            valueRange = range.first.toFloat()..range.last.toFloat(),
            onValueChangeFinished = onFinished
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChoiceRow(title: String, subtitle: String, options: List<Pair<String, String>>, selected: String, onPick: (String) -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Text(title, fontSize = 16.sp)
        if (subtitle.isNotEmpty()) Text(subtitle, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for ((value, label) in options) {
                val sel = value == selected
                Box(
                    Modifier.clip(RoundedCornerShape(14.dp))
                        .background(if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                        .clickable { onPick(value) }
                        .padding(horizontal = 14.dp, vertical = 9.dp)
                ) {
                    Text(label, fontSize = 14.sp, color = if (sel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface)
                }
            }
        }
    }
}

@Composable
private fun GroupLabel(text: String) {
    Text(
        text, fontSize = 15.sp, fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 16.dp, bottom = 2.dp)
    )
}

@Composable
private fun Note(text: String) {
    Text(text, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 10.dp))
}

// ---------- sub-pages ----------
@Composable
private fun LanguagesPage(prefs: LinkKeysPrefs, bump: () -> Unit) {
    SettingsList {
        item { Note("Turn on the languages you type in. Tap the 🌐 key (or long-press the spacebar) on the keyboard to switch. Urdu and Arabic type right-to-left.") }
        item { ToggleRow("English", "QWERTY with suggestions, autocorrect and glide", prefs.langEn) { prefs.langEn = it; bump() } }
        item { ToggleRow("اردو  ·  Urdu", "Urdu script layout; shift shows diacritics", prefs.langUr) { prefs.langUr = it; bump() } }
        item { ToggleRow("العربية  ·  Arabic", "Arabic script layout; shift shows diacritics", prefs.langAr) { prefs.langAr = it; bump() } }
        item { ToggleRow("हिन्दी  ·  Hindi", "Devanagari layout; shift shows extra letters", prefs.langHi) { prefs.langHi = it; bump() } }
        item {
            ChoiceRow(
                "Start with", "The language LinkKeys opens in",
                prefs.enabledLangs().map { it to LinkKeysLayouts.langName(it) },
                prefs.currentLang
            ) { prefs.currentLang = it; bump() }
        }
        item { Note("Honest limit: suggestions, autocorrect and glide currently work in English. Urdu, Arabic and Hindi layouts type every character, but don't predict yet.") }
    }
}

@Composable
private fun TypingPage(prefs: LinkKeysPrefs, bump: () -> Unit) {
    SettingsList {
        item { ToggleRow("Suggestions", "Word suggestions above the keys (English)", prefs.suggestions) { prefs.suggestions = it; bump() } }
        item { ToggleRow("Autocorrect", "Fix common typos when you press space", prefs.autocorrect) { prefs.autocorrect = it; bump() } }
        item { ToggleRow("Auto-capitalize", "Capital letter at the start of sentences", prefs.autoCapitalize) { prefs.autoCapitalize = it; bump() } }
        item { ToggleRow("Double-space for period", "Tap space twice to end a sentence", prefs.doubleSpacePeriod) { prefs.doubleSpacePeriod = it; bump() } }
        item { ToggleRow("Glide typing", "Slide your finger across letters to write a word", prefs.glide) { prefs.glide = it; bump() } }
        item { ToggleRow("Learn my words", "Remember words you use, on this phone only", prefs.learnWords) { prefs.learnWords = it; bump() } }
        item { ToggleRow("Spacebar cursor", "Slide on the spacebar to move the cursor", prefs.spaceCursor) { prefs.spaceCursor = it; bump() } }
        item { ToggleRow("Swipe delete for word", "Swipe left from ⌫ to delete a whole word", prefs.swipeDeleteWord) { prefs.swipeDeleteWord = it; bump() } }
        item { Note("Glide typing here is a basic offline matcher: it follows the letters your finger crosses and picks the closest dictionary word. It works best for common words and won't match every slide — tapping still works as always. Long-press any letter for accents like é, ü, ñ.") }
    }
}

// ---------- live key-press feedback (vibration + sound previews) ----------

/**
 * Buzz once at exactly the strength the slider shows: duration follows the ms value and,
 * on phones with amplitude control, the amplitude scales with it too, so dragging the
 * slider genuinely feels weaker/stronger instead of just longer/shorter.
 */
private fun previewVibration(ctx: Context, strengthMs: Int) {
    if (strengthMs <= 0) return
    try {
        val vib: Vibrator? = if (Build.VERSION.SDK_INT >= 31)
            ctx.getSystemService(VibratorManager::class.java)?.defaultVibrator
        else @Suppress("DEPRECATION") ctx.getSystemService(Vibrator::class.java)
        if (vib == null || !vib.hasVibrator()) return
        val ms = strengthMs.toLong().coerceIn(5, 80)
        if (Build.VERSION.SDK_INT >= 26) {
            val amplitude = if (vib.hasAmplitudeControl())
                (40f + 215f * (strengthMs.coerceIn(0, 60) / 60f)).toInt().coerceIn(1, 255)
            else VibrationEffect.DEFAULT_AMPLITUDE
            vib.vibrate(VibrationEffect.createOneShot(ms, amplitude))
        } else {
            @Suppress("DEPRECATION") vib.vibrate(ms)
        }
    } catch (e: Exception) { /* no vibrator / permission quirk: preview just stays silent */ }
}

/** Play one key sound from [pack] at [volumePct] (0..100), like the real keyboard does. */
private fun previewKeySound(ctx: Context, pack: String, volumePct: Int, action: String = "standard") {
    val vol = volumePct.coerceIn(0, 100)
    if (vol <= 0) return
    try {
        if (pack == "click") {
            val audio = ctx.getSystemService(AudioManager::class.java) ?: return
            audio.playSoundEffect(
                when (action) {
                    "delete" -> AudioManager.FX_KEYPRESS_DELETE
                    "space" -> AudioManager.FX_KEYPRESS_SPACEBAR
                    "enter" -> AudioManager.FX_KEYPRESS_RETURN
                    else -> AudioManager.FX_KEYPRESS_STANDARD
                }, vol / 100f
            )
        } else {
            val tones = ToneGenerator(AudioManager.STREAM_MUSIC, vol)
            val tone = when (pack) {
                "pop" -> ToneGenerator.TONE_PROP_BEEP
                "type" -> ToneGenerator.TONE_DTMF_5
                else -> ToneGenerator.TONE_PROP_ACK // soft
            }
            tones.startTone(tone, 55)
            Handler(Looper.getMainLooper()).postDelayed({ try { tones.release() } catch (e: Exception) {} }, 250)
        }
    } catch (e: Exception) { /* audio route busy: skip preview */ }
}

/** The same feedback the IME gives, used by the settings live-preview keyboard. */
private fun previewFeedback(ctx: Context, prefs: LinkKeysPrefs) {
    if (prefs.haptics) previewVibration(ctx, prefs.hapticStrength)
    if (prefs.keySound) previewKeySound(ctx, prefs.soundPack, prefs.soundVolume)
}

@Composable
private fun KeyPressPage(prefs: LinkKeysPrefs, bump: () -> Unit) {
    val ctx = LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var lastBuzz by remember { mutableIntStateOf(-1) }
    var lastSoundAt by remember { mutableStateOf(0L) }
    fun soundPreview(force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (force || now - lastSoundAt > 90) {
            lastSoundAt = now
            previewKeySound(ctx, prefs.soundPack, prefs.soundVolume)
        }
    }
    SettingsList {
        item { Note("Drag the sliders and feel/hear the change right away — the preview uses the exact strength and volume you pick. Typing in the keyboard above previews too.") }
        item { GroupLabel("Vibration") }
        item { ToggleRow("Vibration", "A small buzz on every key press", prefs.haptics) {
            prefs.haptics = it
            if (it) previewVibration(ctx, prefs.hapticStrength)
            bump()
        } }
        item { SliderRow("Vibration strength", "Feel it as you drag", prefs.hapticStrength, 0..60, " ms",
            onFinished = { if (prefs.hapticStrength > 0) previewVibration(ctx, prefs.hapticStrength) }) { v ->
            prefs.hapticStrength = v
            if (v > 0) {
                prefs.haptics = true
                if (v != lastBuzz) { lastBuzz = v; previewVibration(ctx, v) }
            }
            bump()
        } }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(vertical = 6.dp)) {
                OutlinedButton(onClick = {
                    scope.launch {
                        repeat(3) { previewVibration(ctx, prefs.hapticStrength.coerceAtLeast(8)); delay(190) }
                    }
                }) { Text("Test vibration") }
                OutlinedButton(onClick = {
                    scope.launch {
                        for (a in listOf("standard", "standard", "space", "delete", "enter")) {
                            previewKeySound(ctx, prefs.soundPack, prefs.soundVolume, a); delay(240)
                        }
                    }
                }) { Text("Test sound") }
            }
        }
        item { GroupLabel("Sound") }
        item { ToggleRow("Key sounds", "Play a sound on every key press", prefs.keySound) {
            prefs.keySound = it
            if (it) soundPreview(force = true)
            bump()
        } }
        item { SliderRow("Sound volume", "Hear it as you drag", prefs.soundVolume, 0..100, "%",
            onFinished = { if (prefs.soundVolume > 0) soundPreview(force = true) }) { v ->
            prefs.soundVolume = v
            if (v > 0) { prefs.keySound = true; soundPreview() }
            bump()
        } }
        item {
            ChoiceRow(
                "Sound pack", "Tap one to hear it", listOf("click" to "Click", "pop" to "Pop", "type" to "Typewriter", "soft" to "Soft"),
                prefs.soundPack
            ) { prefs.soundPack = it; prefs.keySound = true; previewKeySound(ctx, it, prefs.soundVolume); bump() }
        }
        item { GroupLabel("Key popup") }
        item { ToggleRow("Key popup", "Show a big preview of the key you pressed", prefs.keyPopup) { prefs.keyPopup = it; bump() } }
        item {
            ChoiceRow(
                "Popup style", "", listOf("bubble" to "Bubble", "flat" to "Flat", "none" to "Off"),
                prefs.popupStyle
            ) { prefs.popupStyle = it; bump() }
        }
    }
}

@Composable
private fun AppearancePage(prefs: LinkKeysPrefs, bump: () -> Unit, openThemes: () -> Unit, openCustom: () -> Unit) {
    val ctx = LocalContext.current
    val appPrefs = remember { com.blacklabs.linkbin.data.Prefs(ctx) }
    val theme = LinkKeysThemes.active(ctx, prefs)
    SettingsList {
        item {
            Card(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).clickable { openThemes() }, shape = RoundedCornerShape(22.dp)) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    ThemeMini(theme, Modifier.width(110.dp).aspectRatio(1.5f))
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Themes", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                        Text("${LinkKeysThemes.count} themes, all visually distinct · now: ${theme.name}", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = {
                        prefs.themeMode = "manual"
                        prefs.themeId = "t${Random.nextInt(LinkKeysThemes.count)}"
                        prefs.pushThemeRecent(prefs.themeId)
                        bump()
                    }) { Icon(Icons.Rounded.Shuffle, contentDescription = "Random theme") }
                }
            }
        }
        item {
            com.blacklabs.linkbin.ui.settings.AutoChangeBar(
                appPrefs, "linkkeys", onApplied = bump, onChanged = bump
            )
        }
        item {
            ChoiceRow(
                "Theme mode", "Manual keeps your pick (auto-change above still rotates it); Follow app matches light/dark.",
                listOf("manual" to "Manual", "follow" to "Follow app"),
                prefs.themeMode
            ) { prefs.themeMode = it; bump() }
        }
        item {
            Card(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).clickable { openCustom() }, shape = RoundedCornerShape(22.dp)) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("Make my own theme", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                        Text("Your colors, or a photo from your gallery", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        item { GroupLabel("Keys") }
        item {
            ChoiceRow(
                "Key font", "", listOf("default" to "Default", "serif" to "Serif", "mono" to "Mono", "condensed" to "Narrow", "rounded" to "Rounded"),
                prefs.fontStyle
            ) { prefs.fontStyle = it; bump() }
        }
        item { ToggleRow("Key borders", "Draw an outline around every key", prefs.keyBorders) { prefs.keyBorders = it; bump() } }
        item { SliderRow("Corner roundness", "", prefs.cornerPct, 0..200, "%") { prefs.cornerPct = it; bump() } }
    }
}

/**
 * Real mini keyboard preview of a theme: the same 3-stop scene background, key opacity,
 * border, shadow, shape and label colour the actual keyboard renders — letters included,
 * so a gallery card looks like the keyboard you get when you apply it.
 */
@Composable
private fun ThemeMini(theme: LinkKeysTheme, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    // Custom photo background: decode once (sampled) so the card matches the keyboard.
    val photo = remember(theme.bgImageUri) {
        if (theme.bgImageUri.isEmpty()) null else try {
            ctx.contentResolver.openInputStream(Uri.parse(theme.bgImageUri))?.use {
                BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = 4 })
            }?.asImageBitmap()
        } catch (e: Exception) { null }
    }
    Canvas(modifier.clip(RoundedCornerShape(10.dp))) {
        val w = size.width; val h = size.height
        val rad = Math.toRadians(theme.bgAngle.toDouble())
        val dx = cos(rad).toFloat(); val dy = sin(rad).toFloat()
        val span = (kotlin.math.abs(dx) * w + kotlin.math.abs(dy) * h) / 2f
        drawRect(
            brush = Brush.linearGradient(
                listOf(Color(theme.bg), Color(theme.bgMid), Color(theme.bg2)),
                start = Offset(w / 2 - dx * span, h / 2 - dy * span),
                end = Offset(w / 2 + dx * span, h / 2 + dy * span)
            )
        )
        if (photo != null) {
            val scale = maxOf(w / photo.width, h / photo.height)
            val dw = (photo.width * scale).toInt(); val dh = (photo.height * scale).toInt()
            drawImage(photo, dstOffset = IntOffset(((w - dw) / 2).toInt(), ((h - dh) / 2).toInt()), dstSize = IntSize(dw, dh))
            drawRect(Color(theme.bg).copy(alpha = 0.35f))
        } else { drawMiniScene(theme, w, h); drawMiniOverlay(theme, w, h) }
        val pad = w * 0.018f
        val gap = w * 0.012f
        val textPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = android.graphics.Paint.Align.CENTER
            typeface = android.graphics.Typeface.DEFAULT
        }
        // Suggestion strip, like the real keyboard's bar: three words, best one highlighted.
        val stripH = h * 0.15f
        drawRect(Color(theme.key).copy(alpha = 0.28f * theme.keyAlpha + 0.10f), topLeft = Offset(0f, 0f), size = Size(w, stripH))
        val words = listOf("the", "LinkKeys", "and")
        words.forEachIndexed { i, word ->
            val cx = w * (i + 0.5f) / 3f
            textPaint.textSize = stripH * 0.52f
            textPaint.typeface = if (i == 1) android.graphics.Typeface.DEFAULT_BOLD else android.graphics.Typeface.DEFAULT
            textPaint.color = if (i == 1) theme.accent else theme.text
            drawContext.canvas.nativeCanvas.drawText(word, cx, stripH * 0.70f, textPaint)
            if (i > 0) drawLine(
                Color(theme.subText).copy(alpha = 0.35f),
                Offset(w * i / 3f, stripH * 0.22f), Offset(w * i / 3f, stripH * 0.78f),
                strokeWidth = (w * 0.002f).coerceAtLeast(0.7f)
            )
        }
        // Keys: three letter rows + bottom row, mirroring the real layout.
        val rows: List<List<Triple<String, Float, Int>>> = listOf(
            "qwertyuiop".map { Triple(it.toString(), 1f, 0) },
            "asdfghjkl".map { Triple(it.toString(), 1f, 0) },
            listOf(Triple("⇧", 1.5f, 1)) + "zxcvbnm".map { Triple(it.toString(), 1f, 0) } + listOf(Triple("⌫", 1.5f, 1)),
            listOf(Triple("?123", 1.6f, 1), Triple(",", 1f, 1), Triple("LinkKeys", 4.2f, 0), Triple(".", 1f, 1), Triple("⏎", 1.6f, 2))
        )
        val keysTop = stripH + pad * 0.6f
        val rowH = (h - keysTop - pad - gap * (rows.size - 1)) / rows.size
        rows.forEachIndexed { ri, row ->
            val totalW = row.sumOf { it.second.toDouble() }.toFloat()
            val availW = w - pad * 2 - gap * (row.size - 1)
            var x = pad + (if (ri == 1) availW * 0.025f else 0f)
            val y = keysTop + ri * (rowH + gap)
            for ((label, weight, kind) in row) {
                val kw = availW * weight / totalW
                val baseR = when (theme.shape) {
                    "pill", "circle" -> rowH / 2
                    "square" -> rowH * 0.10f
                    else -> rowH * 0.26f
                } * theme.radiusScale
                val radius = CornerRadius(minOf(baseR, rowH / 2), minOf(baseR, rowH / 2))
                val circleKey = theme.shape == "circle" && label.length == 1 && kind == 0
                val fill = when (kind) { 2 -> theme.accent; 1 -> theme.specialKey; else -> theme.key }
                val styleAlpha = when (theme.keyStyle) { "outline" -> 0.38f; "glass" -> 0.78f; else -> 1f }
                val fillColor = Color(fill).copy(alpha = if (kind == 2) 0.95f else theme.keyAlpha * styleAlpha)
                val fillBrush = if (theme.keyStyle in setOf("gradient", "gloss", "glass") && kind != 2)
                    Brush.verticalGradient(listOf(Color(theme.keyTop).copy(alpha = fillColor.alpha), fillColor)) else null
                if (theme.shadow > 0.02f) {
                    val sc = (if (theme.keyStyle == "neon") Color(theme.accent) else Color.Black).copy(alpha = theme.shadow * 0.35f)
                    if (circleKey) drawCircle(sc, radius = rowH / 2, center = Offset(x + kw / 2, y + rowH / 2 + rowH * 0.045f))
                    else drawRoundRect(sc, topLeft = Offset(x, y + rowH * 0.045f), size = Size(kw, rowH), cornerRadius = radius)
                }
                if (circleKey) {
                    if (fillBrush != null) drawCircle(brush = fillBrush, radius = rowH / 2, center = Offset(x + kw / 2, y + rowH / 2))
                    else drawCircle(fillColor, radius = rowH / 2, center = Offset(x + kw / 2, y + rowH / 2))
                } else if (fillBrush != null) {
                    drawRoundRect(brush = fillBrush, topLeft = Offset(x, y), size = Size(kw, rowH), cornerRadius = radius)
                } else drawRoundRect(fillColor, topLeft = Offset(x, y), size = Size(kw, rowH), cornerRadius = radius)
                if ((theme.keyStyle == "glass" || theme.keyStyle == "gloss") && !circleKey) {
                    drawRoundRect(Color.White.copy(alpha = if (theme.keyStyle == "gloss") 0.25f else 0.16f),
                        topLeft = Offset(x + kw * 0.06f, y + rowH * 0.06f), size = Size(kw * 0.88f, rowH * 0.34f), cornerRadius = radius)
                }
                if (theme.borderWidth > 0f) {
                    val bc = Color(if (theme.borderColor != 0) theme.borderColor else theme.subText)
                        .copy(alpha = when (theme.keyStyle) { "neon" -> 0.9f; "outline" -> 0.85f; else -> 0.55f })
                    val bw = (theme.borderWidth * w / 360f).coerceAtLeast(0.7f)
                    if (circleKey) drawCircle(bc, radius = rowH / 2 - bw / 2, center = Offset(x + kw / 2, y + rowH / 2), style = Stroke(width = bw))
                    else drawRoundRect(bc, topLeft = Offset(x, y), size = Size(kw, rowH), cornerRadius = radius, style = Stroke(width = bw))
                }
                textPaint.textSize = rowH * if (label.length > 2) 0.34f else 0.46f
                textPaint.typeface = android.graphics.Typeface.DEFAULT
                textPaint.color = if (kind == 2) android.graphics.Color.WHITE else theme.text
                drawContext.canvas.nativeCanvas.drawText(label, x + kw / 2, y + rowH * 0.68f, textPaint)
                x += kw + gap
            }
        }
    }
}

/** Simplified mirror of LinkKeysView's procedural scenes for gallery cards. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawMiniScene(theme: LinkKeysTheme, w: Float, h: Float) {
    val rnd = Random(theme.seed)
    when (theme.scene) {
        "sunset" -> {
            drawCircle(Color(0xFFFFE3B3).copy(alpha = 0.9f), radius = h * 0.17f, center = Offset(w * 0.72f, h * 0.34f))
            for (layer in 0..1) {
                val base = h * (0.62f + layer * 0.16f)
                val path = Path().apply {
                    moveTo(0f, h); lineTo(0f, base)
                    var x = 0f
                    while (x < w) { x += w * (0.14f + rnd.nextFloat() * 0.12f); lineTo(minOf(x, w), base - h * rnd.nextFloat() * 0.16f) }
                    lineTo(w, h); close()
                }
                drawPath(path, Color(if (layer == 0) theme.bg else theme.bg2).copy(alpha = if (layer == 0) 0.47f else 0.75f))
            }
        }
        "ocean" -> {
            drawCircle(Color(0xFFFFF3D6).copy(alpha = 0.8f), radius = h * 0.11f, center = Offset(w * 0.82f, h * 0.20f))
            for (row in 0 until 5) {
                val y = h * (0.42f + row * 0.12f)
                val path = Path().apply {
                    var x = -w * 0.05f
                    moveTo(x, y)
                    while (x < w * 1.05f) { quadraticBezierTo(x + w * 0.06f, y - h * 0.05f, x + w * 0.12f, y); x += w * 0.12f }
                }
                drawPath(path, Color.White.copy(alpha = 0.14f + row * 0.05f), style = Stroke(width = h * 0.014f))
            }
        }
        "forest" -> {
            drawCircle(Color(0xFFFFF8E1).copy(alpha = 0.7f), radius = h * 0.10f, center = Offset(w * 0.16f, h * 0.18f))
            for (layer in 0..1) {
                val base = h * (0.98f - layer * 0.10f)
                var x = -w * 0.04f
                while (x < w * 1.04f) {
                    val tw = w * (0.09f + rnd.nextFloat() * 0.07f)
                    val th = h * (0.30f + rnd.nextFloat() * 0.30f) * (1f - layer * 0.25f)
                    val path = Path().apply { moveTo(x, base); lineTo(x + tw / 2, base - th); lineTo(x + tw, base); close() }
                    drawPath(path, Color(if (layer == 0) theme.bg2 else theme.bg).copy(alpha = if (layer == 0) 0.5f else 0.8f))
                    x += tw * 0.72f
                }
            }
        }
        "city" -> {
            drawCircle(Color(0xFFFFF7DB).copy(alpha = 0.9f), radius = h * 0.09f, center = Offset(w * 0.85f, h * 0.16f))
            repeat(30) { drawCircle(Color.White.copy(alpha = 0.25f + rnd.nextFloat() * 0.5f), radius = h * 0.008f, center = Offset(rnd.nextFloat() * w, rnd.nextFloat() * h * 0.5f)) }
            var x = 0f
            while (x < w) {
                val bw = w * (0.09f + rnd.nextFloat() * 0.12f)
                val bh = h * (0.30f + rnd.nextFloat() * 0.42f)
                drawRect(Color(theme.bg).copy(alpha = 0.85f), topLeft = Offset(x, h - bh), size = Size(bw, bh))
                var wy = h - bh + h * 0.05f
                while (wy < h - h * 0.05f) {
                    var wx = x + w * 0.014f
                    while (wx < x + bw - w * 0.016f) {
                        if (rnd.nextFloat() < 0.45f) drawRect(Color(0xFFFFD98A).copy(alpha = 0.35f + rnd.nextFloat() * 0.55f), topLeft = Offset(wx, wy), size = Size(w * 0.011f, h * 0.032f))
                        wx += w * 0.025f
                    }
                    wy += h * 0.07f
                }
                x += bw + w * 0.008f
            }
        }
        "flowers" -> repeat(20) {
            val cx = rnd.nextFloat() * w; val cy = rnd.nextFloat() * h
            val r = h * (0.04f + rnd.nextFloat() * 0.08f)
            val col = if (rnd.nextBoolean()) Color(theme.accent) else Color.White
            for (petal in 0 until 5) {
                val a = petal * (Math.PI * 2 / 5) + rnd.nextFloat()
                drawCircle(col.copy(alpha = 0.22f + rnd.nextFloat() * 0.25f), radius = r * 0.58f,
                    center = Offset(cx + (cos(a) * r * 0.72f).toFloat(), cy + (sin(a) * r * 0.72f).toFloat()))
            }
            drawCircle(Color(0xFFFFE08A).copy(alpha = 0.5f), radius = r * 0.34f, center = Offset(cx, cy))
        }
        "hearts" -> {
            val cols = listOf(Color(theme.accent), Color(0xFFF472B6), Color.White)
            repeat(24) {
                val cx = rnd.nextFloat() * w; val cy = rnd.nextFloat() * h
                val hs = h * (0.05f + rnd.nextFloat() * 0.16f)
                val path = Path().apply {
                    moveTo(cx, cy + hs * 0.38f)
                    cubicTo(cx - hs * 0.62f, cy - hs * 0.05f, cx - hs * 0.34f, cy - hs * 0.52f, cx, cy - hs * 0.18f)
                    cubicTo(cx + hs * 0.34f, cy - hs * 0.52f, cx + hs * 0.62f, cy - hs * 0.05f, cx, cy + hs * 0.38f)
                    close()
                }
                drawPath(path, cols[rnd.nextInt(cols.size)].copy(alpha = 0.18f + rnd.nextFloat() * 0.4f))
            }
        }
        "sports" -> {
            val stripeW = w / 8f
            for (i in 0 until 8 step 2) drawRect(Color.White.copy(alpha = 0.06f), topLeft = Offset(i * stripeW, 0f), size = Size(stripeW, h))
            drawLine(Color.White.copy(alpha = 0.4f), Offset(w / 2, 0f), Offset(w / 2, h), strokeWidth = h * 0.012f)
            drawCircle(Color.White.copy(alpha = 0.4f), radius = h * 0.30f, center = Offset(w / 2, h / 2), style = Stroke(width = h * 0.012f))
            drawRect(Color.White.copy(alpha = 0.4f), topLeft = Offset(w * 0.02f, h * 0.24f), size = Size(w * 0.14f, h * 0.52f), style = Stroke(width = h * 0.012f))
            drawRect(Color.White.copy(alpha = 0.4f), topLeft = Offset(w * 0.84f, h * 0.24f), size = Size(w * 0.14f, h * 0.52f), style = Stroke(width = h * 0.012f))
        }
        "festive" -> {
            val cx = w * 0.86f; val base = h * 0.96f
            for (tier in 0 until 3) {
                val tw = w * (0.22f - tier * 0.05f); val ty = base - tier * h * 0.20f
                val path = Path().apply { moveTo(cx - tw / 2, ty); lineTo(cx, ty - h * 0.30f); lineTo(cx + tw / 2, ty); close() }
                drawPath(path, Color(theme.bg).copy(alpha = 0.8f))
            }
            val baubles = listOf(Color(0xFFEF4444), Color(0xFFF5C451), Color(0xFF38BDF8), Color(0xFFF472B6))
            repeat(18) {
                drawCircle(baubles[rnd.nextInt(baubles.size)].copy(alpha = 0.85f), radius = h * 0.016f,
                    center = Offset(cx + (rnd.nextFloat() - 0.5f) * w * 0.17f, base - rnd.nextFloat() * h * 0.62f))
            }
            for (row in 0 until 2) {
                val y0 = h * (0.10f + row * 0.16f)
                for (i in 0..14) {
                    val t = i / 14f
                    val ly = y0 + h * 0.05f * (1f - kotlin.math.abs(t * 2f % 1f * 2f - 1f)) + h * 0.03f
                    drawCircle(baubles[i % baubles.size].copy(alpha = 0.9f), radius = h * 0.017f, center = Offset(t * w, ly))
                }
            }
            repeat(40) { drawCircle(Color.White.copy(alpha = 0.2f + rnd.nextFloat() * 0.5f), radius = h * 0.009f, center = Offset(rnd.nextFloat() * w, rnd.nextFloat() * h)) }
        }
        "neon" -> {
            for (i in 0..8) {
                val y = h * 0.55f + (h * 0.45f) * (i * i) / 64f
                drawLine(Color(theme.accent).copy(alpha = 0.13f + i * 0.03f), Offset(0f, y), Offset(w, y), strokeWidth = h * 0.009f)
            }
            for (i in -6..6) {
                drawLine(Color(theme.accent).copy(alpha = 0.2f), Offset(w / 2 + i * w * 0.045f, h * 0.55f), Offset(w / 2 + i * w * 0.16f, h), strokeWidth = h * 0.009f)
            }
            repeat(4) {
                val c = Offset(rnd.nextFloat() * w, rnd.nextFloat() * h * 0.5f)
                drawCircle(brush = Brush.radialGradient(listOf(Color(theme.accent).copy(alpha = 0.33f), Color.Transparent), center = c, radius = h * 0.3f), radius = h * 0.3f, center = c)
            }
        }
        "photo" -> repeat(22) {
            val c = Offset(rnd.nextFloat() * w, rnd.nextFloat() * h)
            val r = h * (0.07f + rnd.nextFloat() * 0.24f)
            val col = if (rnd.nextBoolean()) Color(theme.accent) else Color.White
            drawCircle(brush = Brush.radialGradient(listOf(col.copy(alpha = 0.30f), Color.Transparent), center = c, radius = r), radius = r, center = c)
        }
        "space" -> {
            repeat(60) { drawCircle(Color.White.copy(alpha = 0.2f + rnd.nextFloat() * 0.7f), radius = h * (0.005f + rnd.nextFloat() * 0.008f), center = Offset(rnd.nextFloat() * w, rnd.nextFloat() * h)) }
            val c = Offset(w * 0.82f, h * 0.26f)
            drawCircle(brush = Brush.radialGradient(listOf(Color(theme.accent), Color(theme.bg)), center = Offset(c.x - h * 0.06f, c.y - h * 0.06f), radius = h * 0.26f), radius = h * 0.18f, center = c)
            drawOval(Color(theme.accent).copy(alpha = 0.55f), topLeft = Offset(c.x - h * 0.31f, c.y - h * 0.08f), size = Size(h * 0.62f, h * 0.16f), style = Stroke(width = h * 0.018f))
        }
        "gradient" -> for (i in 0 until 3) {
            val x0 = w * (0.18f + i * 0.30f)
            val path = Path().apply {
                moveTo(x0, h); lineTo(x0 + w * 0.34f, 0f); lineTo(x0 + w * 0.52f, 0f); lineTo(x0 + w * 0.18f, h); close()
            }
            drawPath(path, Color.White.copy(alpha = 0.08f - i * 0.02f))
        }
        "dots" -> {
            val step = h * 0.16f; var yy = step / 2
            while (yy < h) { var xx = step / 2; while (xx < w) { drawCircle(Color(theme.accent).copy(alpha = 0.18f), radius = h * 0.014f, center = Offset(xx, yy)); xx += step }; yy += step }
        }
        "stripes" -> {
            var xx = -h
            while (xx < w) { drawLine(Color(theme.accent).copy(alpha = 0.12f), Offset(xx, h), Offset(xx + h, 0f), strokeWidth = h * 0.06f); xx += h * 0.26f }
        }
        "marble" -> {
            for (vein in 0 until 6) {
                val path = Path(); var x = -w * 0.03f; var y = rnd.nextFloat() * h
                path.moveTo(x, y)
                while (x < w * 1.03f) { x += w * (0.10f + rnd.nextFloat() * 0.12f); y += (rnd.nextFloat() - 0.5f) * h * 0.22f; path.quadraticBezierTo(x - w * 0.05f, y, x, y) }
                drawPath(path, (if (vein % 3 == 0) Color(theme.accent) else Color(theme.subText)).copy(alpha = 0.16f + rnd.nextFloat() * 0.2f),
                    style = Stroke(width = h * (0.006f + rnd.nextFloat() * 0.012f)))
            }
        }
        "wood" -> {
            val kx = w * (0.25f + rnd.nextFloat() * 0.5f); val ky = h * 0.5f
            for (ring in 1..12) {
                drawOval((if (ring % 2 == 0) Color(theme.bg) else Color(theme.accent)).copy(alpha = 0.14f + (ring % 4) * 0.05f),
                    topLeft = Offset(kx - ring * w * 0.055f, ky - ring * h * 0.11f),
                    size = Size(ring * w * 0.11f, ring * h * 0.22f), style = Stroke(width = h * 0.02f))
            }
        }
        "clouds" -> repeat(12) {
            val cx = rnd.nextFloat() * w; val cy = rnd.nextFloat() * h
            repeat(4) { drawCircle(Color.White.copy(alpha = 0.16f + rnd.nextFloat() * 0.28f),
                radius = h * (0.07f + rnd.nextFloat() * 0.10f),
                center = Offset(cx + (rnd.nextFloat() - 0.5f) * w * 0.16f, cy + (rnd.nextFloat() - 0.5f) * h * 0.10f)) }
        }
        "rainbow" -> {
            val cols = listOf(Color(0xFFEF4444), Color(0xFFF97316), Color(0xFFFACC15), Color(0xFF22C55E), Color(0xFF38BDF8), Color(0xFFA78BFA))
            cols.forEachIndexed { i, c ->
                val r = w * 0.62f - i * h * 0.07f
                drawArc(c.copy(alpha = 0.5f), startAngle = 180f, sweepAngle = 180f, useCenter = false,
                    topLeft = Offset(w / 2 - r, h * 0.92f - r), size = Size(r * 2, r * 2), style = Stroke(width = h * 0.065f))
            }
        }
        "autumn" -> {
            val cols = listOf(Color(theme.accent), Color(0xFFD97706), Color(0xFFB45309), Color(0xFFF59E0B))
            repeat(26) {
                val cx = rnd.nextFloat() * w; val cy = rnd.nextFloat() * h; val ls = h * (0.035f + rnd.nextFloat() * 0.07f)
                val leaf = Path().apply {
                    moveTo(cx, cy - ls); quadraticBezierTo(cx + ls * 0.7f, cy, cx, cy + ls)
                    quadraticBezierTo(cx - ls * 0.7f, cy, cx, cy - ls); close()
                }
                drawPath(leaf, cols[rnd.nextInt(cols.size)].copy(alpha = 0.25f + rnd.nextFloat() * 0.45f))
            }
        }
        "snow" -> repeat(34) {
            val cx = rnd.nextFloat() * w; val cy = rnd.nextFloat() * h; val fs = h * (0.018f + rnd.nextFloat() * 0.03f)
            val a = Color.White.copy(alpha = 0.3f + rnd.nextFloat() * 0.6f)
            for (arm in 0 until 3) {
                val ang = Math.toRadians(arm * 60.0)
                drawLine(a, Offset(cx - (cos(ang) * fs).toFloat(), cy - (sin(ang) * fs).toFloat()),
                    Offset(cx + (cos(ang) * fs).toFloat(), cy + (sin(ang) * fs).toFloat()), strokeWidth = h * 0.008f)
            }
        }
        "grid" -> {
            var gx = 0f; while (gx < w) { drawLine(Color(theme.accent).copy(alpha = 0.14f), Offset(gx, 0f), Offset(gx, h), strokeWidth = h * 0.006f); gx += w * 0.055f }
            var gy = 0f; while (gy < h) { drawLine(Color(theme.accent).copy(alpha = 0.14f), Offset(0f, gy), Offset(w, gy), strokeWidth = h * 0.006f); gy += h * 0.11f }
        }
        else -> Unit
    }
}

/** Simplified mirror of LinkKeysView's pattern overlay for gallery cards. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawMiniOverlay(theme: LinkKeysTheme, w: Float, h: Float) {
    if (theme.overlay == "none") return
    val rnd = Random(theme.seed * 7 + 13)
    val ox = rnd.nextFloat() * w * 0.06f; val oy = rnd.nextFloat() * h * 0.08f
    val a = theme.decorAlpha
    when (theme.overlay) {
        "dots" -> {
            var yy = oy; while (yy < h) { var xx = ox; while (xx < w) { drawCircle(Color(theme.accent).copy(alpha = 0.22f * a), radius = h * 0.013f, center = Offset(xx, yy)); xx += w * 0.075f }; yy += h * 0.15f }
        }
        "stripes" -> {
            var xx = -h + ox
            while (xx < w) { drawLine(Color(theme.accent).copy(alpha = 0.15f * a), Offset(xx, h), Offset(xx + h, 0f), strokeWidth = h * 0.06f); xx += h * 0.26f }
        }
        "rings" -> repeat(8) {
            drawCircle(Color(theme.accent).copy(alpha = (0.14f + rnd.nextFloat() * 0.2f) * a),
                radius = h * (0.07f + rnd.nextFloat() * 0.22f),
                center = Offset(rnd.nextFloat() * w, rnd.nextFloat() * h), style = Stroke(width = h * 0.009f))
        }
        "grid" -> {
            var gx = ox; while (gx < w) { drawLine(Color(theme.text).copy(alpha = 0.11f * a), Offset(gx, 0f), Offset(gx, h), strokeWidth = h * 0.006f); gx += w * 0.06f }
            var gy = oy; while (gy < h) { drawLine(Color(theme.text).copy(alpha = 0.11f * a), Offset(0f, gy), Offset(w, gy), strokeWidth = h * 0.006f); gy += h * 0.12f }
        }
        "waves" -> for (row in 0 until 6) {
            val y = h * (0.12f + row * 0.16f)
            val path = Path(); var x = -w * 0.05f; path.moveTo(x, y)
            while (x < w * 1.05f) { path.quadraticBezierTo(x + w * 0.06f, y - h * 0.05f, x + w * 0.12f, y); x += w * 0.12f }
            drawPath(path, Color(theme.accent).copy(alpha = (0.12f + row * 0.03f) * a), style = Stroke(width = h * 0.011f))
        }
        "stars" -> repeat(60) {
            drawCircle(Color.White.copy(alpha = (0.15f + rnd.nextFloat() * 0.65f) * a),
                radius = h * (0.005f + rnd.nextFloat() * 0.008f), center = Offset(rnd.nextFloat() * w, rnd.nextFloat() * h))
        }
        "sparkle" -> repeat(20) {
            val cx = rnd.nextFloat() * w; val cy = rnd.nextFloat() * h; val ss = h * (0.02f + rnd.nextFloat() * 0.045f)
            val star = Path().apply {
                moveTo(cx, cy - ss); quadraticBezierTo(cx, cy, cx + ss, cy); quadraticBezierTo(cx, cy, cx, cy + ss)
                quadraticBezierTo(cx, cy, cx - ss, cy); quadraticBezierTo(cx, cy, cx, cy - ss); close()
            }
            drawPath(star, Color(theme.accent).copy(alpha = (0.25f + rnd.nextFloat() * 0.5f) * a))
        }
    }
}

@Composable
private fun ThemeCard(
    theme: LinkKeysTheme, selected: Boolean, fav: Boolean,
    onApply: () -> Unit, onTry: () -> Unit, onFav: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
    ) {
        Column(Modifier.padding(8.dp)) {
            Box(
                Modifier.fillMaxWidth().aspectRatio(1.55f).clip(RoundedCornerShape(12.dp))
                    .border(
                        if (selected) 3.dp else 1.dp,
                        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        RoundedCornerShape(12.dp)
                    )
                    .clickable { onApply() }
            ) {
                ThemeMini(theme, Modifier.fillMaxSize())
                IconButton(
                    onClick = onFav,
                    modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).size(30.dp)
                        .clip(CircleShape).background(Color.Black.copy(alpha = 0.32f))
                ) {
                    Icon(
                        Icons.Rounded.Star, contentDescription = "Favorite",
                        tint = if (fav) Color(0xFFFFC107) else Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(17.dp)
                    )
                }
                if (selected) {
                    Box(
                        Modifier.align(Alignment.TopStart).padding(6.dp).size(22.dp)
                            .clip(CircleShape).background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center
                    ) { Icon(Icons.Rounded.Check, contentDescription = "Applied", tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(14.dp)) }
                }
            }
            Spacer(Modifier.height(7.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Radio: filled when this is the applied theme.
                Box(
                    Modifier.size(20.dp).clip(CircleShape)
                        .border(2.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, CircleShape)
                        .clickable { onApply() },
                    contentAlignment = Alignment.Center
                ) {
                    if (selected) Box(Modifier.size(11.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
                }
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(theme.name.substringBefore(" ·"), fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    Text(
                        theme.category + " · " + LinkKeysThemes.styleLabel(theme),
                        fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onTry, modifier = Modifier.height(36.dp)) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(3.dp))
                    Text("Try now", fontSize = 13.sp)
                }
                Spacer(Modifier.weight(1f))
                if (selected) Text("Applied ✓", fontSize = 12.5.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                else TextButton(onClick = onApply, modifier = Modifier.height(36.dp)) { Text("Apply", fontSize = 13.sp) }
            }
        }
    }
}

/** Two-column rows of theme cards inside the gallery list. */
private fun androidx.compose.foundation.lazy.LazyListScope.themeRows(
    themes: List<LinkKeysTheme>, prefs: LinkKeysPrefs, favs: Set<String>,
    apply: (LinkKeysTheme) -> Unit, onTry: (LinkKeysTheme) -> Unit, onFav: (LinkKeysTheme) -> Unit
) {
    items(themes.chunked(2), key = { row -> row.joinToString("+") { it.id } }) { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(vertical = 5.dp)) {
            for (theme in row) {
                ThemeCard(
                    theme = theme,
                    selected = prefs.themeMode == "manual" && prefs.themeId == theme.id,
                    fav = theme.id in favs,
                    onApply = { apply(theme) },
                    onTry = { onTry(theme) },
                    onFav = { onFav(theme) },
                    modifier = Modifier.weight(1f)
                )
            }
            if (row.size == 1) Spacer(Modifier.weight(1f))
        }
    }
}

@Composable
private fun ThemesPage(
    prefs: LinkKeysPrefs, bump: () -> Unit,
    onTry: (LinkKeysTheme) -> Unit, onApplied: () -> Unit, openCustom: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var category by remember { mutableStateOf<String?>(null) } // null = All (sectioned gallery)
    var showCount by remember { mutableIntStateOf(60) }
    var favOnly by remember { mutableStateOf(false) }
    var styleFilter by remember { mutableStateOf<String?>(null) } // keyStyle filter
    fun filtered(list: List<LinkKeysTheme>): List<LinkKeysTheme> = list.filter {
        (!favOnly || it.id in prefs.themeFavs()) && (styleFilter == null || it.keyStyle == styleFilter)
    }
    val favs = prefs.themeFavs()
    val featured = remember { LinkKeysThemes.featured(6) }
    val catCounts = remember { LinkKeysThemes.CATEGORIES.associateWith { LinkKeysThemes.categoryCount(it) } }
    val yours = remember(favs, prefs.themeRecents()) {
        (listOf(LinkKeysThemes.byId("custom", prefs)) +
            prefs.themeRecents().map { LinkKeysThemes.byId(it, prefs) } +
            favs.map { LinkKeysThemes.byId(it, prefs) }).distinctBy { it.id }
    }
    val ctx = LocalContext.current
    val appPrefs = remember { com.blacklabs.linkbin.data.Prefs(ctx) }
    val apply: (LinkKeysTheme) -> Unit = { t ->
        prefs.themeMode = "manual"; prefs.themeId = t.id; prefs.pushThemeRecent(t.id)
        onApplied(); bump()
    }
    val onFav: (LinkKeysTheme) -> Unit = { t -> prefs.toggleThemeFav(t.id); bump() }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = query, onValueChange = { query = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text("Search ${LinkKeysThemes.count} themes") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true, shape = RoundedCornerShape(16.dp)
            )
            IconButton(onClick = {
                apply(LinkKeysThemes.byIndex(Random.nextInt(LinkKeysThemes.count)))
            }) { Icon(Icons.Rounded.Shuffle, contentDescription = "Shuffle") }
        }
        Spacer(Modifier.height(8.dp))
        com.blacklabs.linkbin.ui.settings.AutoChangeBar(
            appPrefs, "linkkeys",
            onApplied = { onApplied(); bump() }, onChanged = bump
        )
        Spacer(Modifier.height(8.dp))
        // Category chips, SwiftKey-gallery style.
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            for (chip in listOf<String?>(null) + LinkKeysThemes.CATEGORIES) {
                val sel = category == chip && query.isBlank()
                Box(
                    Modifier.clip(RoundedCornerShape(20.dp))
                        .background(if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                        .clickable { category = chip; query = ""; showCount = 60 }
                        .padding(horizontal = 16.dp, vertical = 9.dp)
                ) {
                    Text(
                        if (chip == null) "All · ${LinkKeysThemes.count}" else "$chip · ${catCounts[chip] ?: 0}", fontSize = 14.sp,
                        fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (sel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val favSel = favOnly
            Box(
                Modifier.clip(RoundedCornerShape(20.dp))
                    .background(if (favSel) Color(0xFFF9A825) else MaterialTheme.colorScheme.surfaceVariant)
                    .clickable { favOnly = !favOnly; showCount = 60 }
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Star, contentDescription = null, modifier = Modifier.size(15.dp),
                        tint = if (favSel) Color.White else MaterialTheme.colorScheme.onSurface)
                    Spacer(Modifier.width(5.dp))
                    Text("Favourites", fontSize = 13.5.sp, color = if (favSel) Color.White else MaterialTheme.colorScheme.onSurface)
                }
            }
            for (style in listOf<String?>(null, "glass", "gradient", "outline", "neon", "gloss", "matte")) {
                val sel = styleFilter == style
                Box(
                    Modifier.clip(RoundedCornerShape(20.dp))
                        .background(if (sel) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.surfaceVariant)
                        .clickable { styleFilter = style; showCount = 60 }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text(
                        if (style == null) "All key styles" else style.replaceFirstChar { it.uppercase() } + " keys",
                        fontSize = 13.5.sp,
                        color = if (sel) MaterialTheme.colorScheme.onSecondary else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        LazyColumn(Modifier.fillMaxSize()) {
            when {
                query.isNotBlank() -> {
                    val results = filtered(LinkKeysThemes.search(query, limit = 600)).take(240)
                    item {
                        Text(
                            "${results.size} themes match “$query” — tap a card to apply, or Try now to preview it on the keyboard above.",
                            fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 6.dp)
                        )
                    }
                    themeRows(results, prefs, favs, apply, onTry, onFav)
                }
                category != null -> {
                    val cat = category!!
                    if (cat == "Yours") {
                        item { SectionHeader("Yours", "${yours.size} themes · your creation, recents and favourites") }
                        item {
                            Card(
                                Modifier.fillMaxWidth().padding(vertical = 5.dp).clip(RoundedCornerShape(18.dp)).clickable { openCustom() },
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                            ) {
                                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.Add, contentDescription = null)
                                    Spacer(Modifier.width(10.dp))
                                    Column {
                                        Text("Create your own theme", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                                        Text("Your colours, scene, key shape and opacity — or a photo", fontSize = 13.sp)
                                    }
                                }
                            }
                        }
                        themeRows(filtered(yours), prefs, favs, apply, onTry, onFav)
                    } else {
                        val total = catCounts[cat] ?: 0
                        val shown = if (favOnly || styleFilter != null)
                            filtered(LinkKeysThemes.byCategory(cat, limit = total)).take(showCount)
                        else LinkKeysThemes.byCategory(cat, limit = showCount)
                        item { SectionHeader(cat, "$total themes · every one visually distinct · no downloads") }
                        themeRows(shown, prefs, favs, apply, onTry, onFav)
                        if (shown.size < total) item {
                            Box(Modifier.fillMaxWidth().padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                                OutlinedButton(onClick = { showCount += 60 }) {
                                    Text("Show more (${total - shown.size} left)")
                                }
                            }
                        }
                    }
                }
                else -> {
                    // Featured banner.
                    val hero = featured.first()
                    item {
                        Card(Modifier.fillMaxWidth().padding(vertical = 5.dp), shape = RoundedCornerShape(22.dp)) {
                            Column {
                                Box(Modifier.fillMaxWidth().aspectRatio(2.05f).clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)).clickable { apply(hero) }) {
                                    ThemeMini(hero, Modifier.fillMaxSize())
                                    Box(
                                        Modifier.align(Alignment.TopStart).padding(12.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(Color.Black.copy(alpha = 0.45f))
                                            .padding(horizontal = 10.dp, vertical = 5.dp)
                                    ) { Text("★ Featured", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold) }
                                }
                                Row(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(hero.name.substringBefore(" ·"), fontSize = 17.sp, fontWeight = FontWeight.Bold)
                                        Text("${hero.category} · theme of the day", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    OutlinedButton(onClick = { onTry(hero) }) {
                                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp)); Text("Try now")
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    if (prefs.themeMode == "manual" && prefs.themeId == hero.id)
                                        Text("Applied ✓", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                                    else Button(onClick = { apply(hero) }) { Text("Apply") }
                                }
                            }
                        }
                    }
                    item { SectionHeader("Yours", "Your creation, recents and favourites") }
                    themeRows(yours.take(4), prefs, favs, apply, onTry, onFav)
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(vertical = 5.dp)) {
                            OutlinedButton(onClick = { category = "Yours"; showCount = 60 }, modifier = Modifier.weight(1f)) { Text("See all of Yours") }
                            OutlinedButton(onClick = openCustom, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp)); Text("Create your own")
                            }
                        }
                    }
                    item { SectionHeader("Featured", "Hand-picked photo themes") }
                    themeRows(featured.drop(1).take(4), prefs, favs, apply, onTry, onFav)
                    for (cat in LinkKeysThemes.CATEGORIES.drop(1)) {
                        item {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 10.dp)) {
                                Column(Modifier.weight(1f)) {
                                    Text(cat, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                                    Text("${catCounts[cat] ?: 0} themes", fontSize = 12.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                TextButton(onClick = { category = cat; showCount = 60 }) { Text("See all") }
                            }
                        }
                        themeRows(LinkKeysThemes.byCategory(cat, limit = 4), prefs, favs, apply, onTry, onFav)
                    }
                    item {
                        Text(
                            "Every theme lives on this phone — nothing to download. Auto-change (daily, hourly, every open, shuffle) is at the top of this page and in Appearance.",
                            fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 14.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String, subtitle: String) {
    Column(Modifier.padding(top = 10.dp, bottom = 2.dp)) {
        Text(title, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Text(subtitle, fontSize = 12.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun CustomThemePage(ctx: Context, prefs: LinkKeysPrefs, bump: () -> Unit) {
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            try {
                ctx.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (e: Exception) { /* some providers don't grant persistable access */ }
            prefs.customBgImage = uri.toString()
            prefs.themeMode = "manual"; prefs.themeId = "custom"
            bump()
        }
    }
    val swatches = listOf(
        0xFF101828, 0xFF000000, 0xFF1F2A44, 0xFF062A3A, 0xFF0C2418, 0xFF2B1024, 0xFF2A0E1C,
        0xFFF7F7F5, 0xFFFFFFFF, 0xFFDCEEFF, 0xFFDFF7EC, 0xFFFFE9DC, 0xFFECE7FF,
        0xFF7C5CFF, 0xFF22C3E6, 0xFF34D399, 0xFFFF7A59, 0xFFFF5C9E, 0xFFF5C451, 0xFF2563EB, 0xFFEF4444
    ).map { it.toInt() }
    fun applyCustom() { prefs.themeMode = "manual"; prefs.themeId = "custom"; bump() }
    SettingsList {
        item { Note("Pick your colors — the preview above updates instantly. Your theme is saved on this phone.") }
        item { ColorPickerRow("Background", swatches, prefs.customBg) { prefs.customBg = it; applyCustom() } }
        item { ColorPickerRow("Keys", swatches, prefs.customKey) { prefs.customKey = it; applyCustom() } }
        item { ColorPickerRow("Key letters", swatches, prefs.customText) { prefs.customText = it; applyCustom() } }
        item { ColorPickerRow("Accent (Enter, highlights)", swatches, prefs.customAccent) { prefs.customAccent = it; applyCustom() } }
        item {
            ChoiceRow(
                "Background scene", "A photo-style scene painted behind your keys",
                listOf(
                    "minimal" to "Minimal", "gradient" to "Gradient", "sunset" to "Sunset", "ocean" to "Ocean",
                    "forest" to "Forest", "city" to "City night", "flowers" to "Flowers", "sports" to "Sports",
                    "festive" to "Festive", "hearts" to "Hearts", "neon" to "Neon", "photo" to "Bokeh photo", "space" to "Space",
                    "marble" to "Marble", "wood" to "Wood", "clouds" to "Clouds", "rainbow" to "Rainbow",
                    "autumn" to "Autumn", "snow" to "Snow"
                ),
                prefs.customScene
            ) { prefs.customScene = it; applyCustom() }
        }
        item {
            ChoiceRow(
                "Key shape", "",
                listOf("rounded" to "Rounded", "pill" to "Pill", "square" to "Square", "circle" to "Round"),
                prefs.customShape
            ) { prefs.customShape = it; applyCustom() }
        }
        item {
            ChoiceRow(
                "Key style", "How your keys are finished",
                listOf("matte" to "Matte", "glass" to "Glass", "gradient" to "Gradient", "outline" to "Outline", "neon" to "Neon", "gloss" to "Gloss"),
                prefs.customKeyStyle
            ) { prefs.customKeyStyle = it; applyCustom() }
        }
        item {
            ChoiceRow(
                "Pattern overlay", "A pattern floating over the background",
                listOf("none" to "None", "dots" to "Dots", "stripes" to "Stripes", "rings" to "Rings", "grid" to "Grid", "waves" to "Waves", "stars" to "Stars", "sparkle" to "Sparkle"),
                prefs.customOverlay
            ) { prefs.customOverlay = it; applyCustom() }
        }
        item { SliderRow("Key opacity", "Lower lets the scene or photo show through the keys", prefs.customKeyAlpha, 35..100, "%") { prefs.customKeyAlpha = it; applyCustom() } }
        item { ToggleRow("Key outline", "Draw a fine border around every key", prefs.customKeyBorder) { prefs.customKeyBorder = it; applyCustom() } }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(vertical = 10.dp)) {
                Button(onClick = { gallery.launch("image/*") }) { Text("Photo background") }
                if (prefs.customBgImage.isNotEmpty()) {
                    OutlinedButton(onClick = { prefs.customBgImage = ""; applyCustom() }) { Text("Remove photo") }
                }
            }
        }
        item { Note("A photo background gets a soft dark overlay so letters stay readable.") }
    }
}

@Composable
private fun ColorPickerRow(title: String, swatches: List<Int>, selected: Int, onPick: (Int) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Text(title, fontSize = 16.sp)
        Spacer(Modifier.height(8.dp))
        LazyVerticalGrid(
            columns = GridCells.Fixed(7),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.height(((swatches.size + 6) / 7 * 44).dp)
        ) {
            items(swatches) { c ->
                Box(
                    Modifier.size(38.dp).clip(CircleShape).background(Color(c))
                        .border(if (c == selected) 3.dp else 1.dp, if (c == selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, CircleShape)
                        .clickable { onPick(c) }
                )
            }
        }
    }
}

@Composable
private fun LayoutPage(prefs: LinkKeysPrefs, bump: () -> Unit) {
    SettingsList {
        item { GroupLabel("Size") }
        item { SliderRow("Key height", "Taller keys are easier to tap", prefs.keyHeightPct, 70..140, "%") { prefs.keyHeightPct = it; bump() } }
        item { SliderRow("Space between keys", "", prefs.keySpacingPct, 0..200, "%") { prefs.keySpacingPct = it; bump() } }
        item { SliderRow("Bottom padding", "Lift the keyboard off the screen edge", prefs.bottomPaddingPct, 0..300, "%") { prefs.bottomPaddingPct = it; bump() } }
        item {
            ChoiceRow(
                "One-handed mode", "Shrink the keyboard to one side",
                listOf("off" to "Off", "left" to "Left", "right" to "Right"),
                prefs.oneHanded
            ) { prefs.oneHanded = it; bump() }
        }
        item { GroupLabel("Extra rows") }
        item { ToggleRow("Number row", "Always show 1–0 above the letters", prefs.numberRow) { prefs.numberRow = it; bump() } }
        item { ToggleRow("Symbol row", "Quick symbols above the letters", prefs.symbolRow) { prefs.symbolRow = it; bump() } }
        item { ToggleRow("Arrow keys row", "Cursor arrows above the letters", prefs.arrowRow) { prefs.arrowRow = it; bump() } }
    }
}

@Composable
private fun RowsPage(prefs: LinkKeysPrefs, bump: () -> Unit) {
    SettingsList {
        item { ToggleRow("Toolbar", "Clipboard, emoji, voice, translate, vault and more", prefs.showToolbar) { prefs.showToolbar = it; bump() } }
        item { ToggleRow("Suggestion bar", "Word suggestions while you type", prefs.showSuggestionBar) { prefs.showSuggestionBar = it; bump() } }
        item { ToggleRow("Toolbar on top", "Off puts suggestions above the toolbar", prefs.toolbarOnTop) { prefs.toolbarOnTop = it; bump() } }
        item { ToggleRow("Emoji row", "Your recent emoji, always one tap away", prefs.emojiRow) { prefs.emojiRow = it; bump() } }
        item { Note("Toolbar guide: 📋 clipboard · 😀 emoji · GIF stickers · 🎤 voice typing · 文A translate · 🔑 fill from your LinkBin vault (unlocks first) · 👁 incognito · ⚙ settings · ⌄ hide keyboard.") }
    }
}

@Composable
private fun ClipboardPage(prefs: LinkKeysPrefs, bump: () -> Unit) {
    val clips = prefs.clips()
    SettingsList {
        item { ToggleRow("Clipboard history", "Remember things you copy, on this phone only", prefs.clipboardHistory) { prefs.clipboardHistory = it; bump() } }
        item { SliderRow("Keep at most", "Older items are removed automatically", prefs.clipboardLimit, 5..100, " items") { prefs.clipboardLimit = it; bump() } }
        item { Note("Open the 📋 panel on the keyboard to paste, pin (📌) or delete items. Pinned items are never auto-removed. Nothing is copied while incognito is on or in password fields.") }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(vertical = 8.dp)) {
                OutlinedButton(onClick = { prefs.clearClips(keepPinned = true); bump() }) { Text("Clear (keep pinned)") }
                OutlinedButton(onClick = { prefs.clearClips(keepPinned = false); bump() }) { Text("Clear all") }
            }
        }
        item { Text("${clips.size} items saved · ${clips.count { it.pinned }} pinned", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

@Composable
private fun PrivacyPage(prefs: LinkKeysPrefs, bump: () -> Unit, openLicenses: () -> Unit) {
    val learned = prefs.learnedWords().size
    SettingsList {
        item { ToggleRow("Incognito mode", "No learning, no clipboard history, no suggestions", prefs.incognito) { prefs.incognito = it; bump() } }
        item { Note("Password and one-time-code fields turn all of that off automatically, even with incognito off. LinkKeys has no account, no ads and no analytics, and typing never leaves this phone.") }
        item {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                Column(Modifier.weight(1f)) {
                    Text("Learned words", fontSize = 16.sp)
                    Text("$learned words remembered on this phone", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                OutlinedButton(onClick = { prefs.clearLearned(); bump() }) { Text("Forget all") }
            }
        }
        item {
            Card(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).clickable { openLicenses() }, shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.padding(16.dp)) {
                    Text("Open-source licenses", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Text("Credits and legal notices", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item { Note("Voice typing uses Android's speech recognizer, which may process audio through your phone's voice service. Translate opens Google Translate in your browser with the selected text — only when you tap it.") }
    }
}

@Composable
private fun LicensesPage() {
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Text(
                "LinkKeys was written for LinkBin. Its feature set and settings layout were inspired by the " +
                "open-source WM Keyboard project (github.com/wasi-master/WMKeyboard). No WM Keyboard code, " +
                "artwork, name or branding is included; the notice below is kept as its license requires for " +
                "anyone reusing that project, and as a thank-you.",
                fontSize = 14.sp
            )
        }
        item {
            Text("WM Keyboard — MIT License", fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text(
                "Copyright (c) 2026 Wasi Master\n\n" +
                "Permission is hereby granted, free of charge, to any person obtaining a copy of this software " +
                "and associated documentation files (the \"Software\"), to deal in the Software without restriction, " +
                "including without limitation the rights to use, copy, modify, merge, publish, distribute, " +
                "sublicense, and/or sell copies of the Software, and to permit persons to whom the Software is " +
                "furnished to do so, subject to the following conditions:\n\n" +
                "The above copyright notice and this permission notice shall be included in all copies or " +
                "substantial portions of the Software.\n\n" +
                "THE SOFTWARE IS PROVIDED \"AS IS\", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR IMPLIED, INCLUDING BUT " +
                "NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND " +
                "NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, " +
                "DAMAGES OR OTHER LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, " +
                "OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.",
                fontSize = 13.sp, fontFamily = FontFamily.Monospace
            )
        }
        item {
            Text(
                "Emoji are rendered by your phone's emoji font. The English word list is a small frequency list " +
                "bundled with LinkKeys; your learned words never leave this phone.",
                fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 20.dp)
            )
        }
    }
}
