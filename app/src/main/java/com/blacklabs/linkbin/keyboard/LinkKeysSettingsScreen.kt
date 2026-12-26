package com.blacklabs.linkbin.keyboard

import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.CheckCircle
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.delay
import kotlin.random.Random

private enum class LkPage { HOME, LANGUAGES, TYPING, KEYPRESS, APPEARANCE, THEMES, CUSTOM_THEME, LAYOUT, ROWS, CLIPBOARD, PRIVACY, LICENSES }

private data class LkEntry(val title: String, val subtitle: String, val page: LkPage, val icon: ImageVector, val tint: Color, val keywords: String)

private fun lkEntries(): List<LkEntry> = listOf(
    LkEntry("Languages & layouts", "English, Urdu, Arabic, Hindi", LkPage.LANGUAGES, Icons.Rounded.Language, Color(0xFF2E7D32), "language urdu arabic hindi english layout globe"),
    LkEntry("Typing", "Autocorrect, suggestions, glide", LkPage.TYPING, Icons.Rounded.Keyboard, Color(0xFF1565C0), "autocorrect suggestion glide swipe capitalize dictionary learn"),
    LkEntry("Key press", "Haptics, sounds, key popup", LkPage.KEYPRESS, Icons.Rounded.TouchApp, Color(0xFF6A1B9A), "haptic vibration sound click popup press"),
    LkEntry("Appearance", "1,728 themes and how keys look", LkPage.APPEARANCE, Icons.Rounded.Palette, Color(0xFFC2185B), "theme color dark light font border custom background photo"),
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
    var page by remember { mutableStateOf(LkPage.HOME) }
    var version by remember { mutableIntStateOf(0) }
    val bump: () -> Unit = { version++ }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { if (page == LkPage.HOME) onBack() else page = LkPage.HOME }) {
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
        if (page != LkPage.HOME) {
            LivePreview(prefs, version)
        }
        Box(Modifier.fillMaxSize()) {
            when (page) {
                LkPage.HOME -> HomePage(ctx, prefs, open = { page = it })
                LkPage.LANGUAGES -> LanguagesPage(prefs, bump)
                LkPage.TYPING -> TypingPage(prefs, bump)
                LkPage.KEYPRESS -> KeyPressPage(prefs, bump)
                LkPage.APPEARANCE -> AppearancePage(prefs, bump, openThemes = { page = LkPage.THEMES }, openCustom = { page = LkPage.CUSTOM_THEME })
                LkPage.THEMES -> ThemesPage(prefs, bump)
                LkPage.CUSTOM_THEME -> CustomThemePage(ctx, prefs, bump)
                LkPage.LAYOUT -> LayoutPage(prefs, bump)
                LkPage.ROWS -> RowsPage(prefs, bump)
                LkPage.CLIPBOARD -> ClipboardPage(prefs, bump)
                LkPage.PRIVACY -> PrivacyPage(prefs, bump, openLicenses = { page = LkPage.LICENSES })
                LkPage.LICENSES -> LicensesPage()
            }
        }
    }
}

/** The real keyboard view in preview mode — typing here demos into the line above it. */
@Composable
private fun LivePreview(prefs: LinkKeysPrefs, version: Int) {
    var demo by remember { mutableStateOf("") }
    var shifted by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Box(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant).padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Text(if (demo.isEmpty()) "Try typing here — this is your real keyboard" else demo, fontSize = 15.sp)
        }
        Spacer(Modifier.height(8.dp))
        AndroidView(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)),
            factory = { c ->
                LinkKeysView(c, object : LkListener {
                    override fun onLkKey(key: LkKey) {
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
                view.theme = LinkKeysThemes.active(view.context, prefs)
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
private fun HomePage(ctx: Context, prefs: LinkKeysPrefs, open: (LkPage) -> Unit) {
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { while (true) { delay(1500); tick++ } }
    val enabled = remember(tick) { isEnabled(ctx) }
    val active = remember(tick) { isActive(ctx) }
    var query by remember { mutableStateOf("") }
    val entries = lkEntries().filter {
        query.isBlank() || it.title.contains(query, true) || it.keywords.contains(query, true)
    }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Column(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier.size(84.dp).clip(RoundedCornerShape(24.dp)).background(Color(0xFF101828)),
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Rounded.Keyboard, contentDescription = null, tint = Color(0xFF7C5CFF), modifier = Modifier.size(44.dp)) }
                Spacer(Modifier.height(12.dp))
                Text("LinkKeys", fontSize = 34.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Rounded.CheckCircle, contentDescription = null,
                        tint = if (active) Color(0xFF2E7D32) else MaterialTheme.colorScheme.outline,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        when {
                            active -> "Your active keyboard"
                            enabled -> "Enabled — now select LinkKeys as your keyboard"
                            else -> "Not set up yet — two quick steps below"
                        },
                        fontSize = 15.sp
                    )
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
        item { Text("Typing", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary) }
        items(entries.take(3)) { e -> EntryCard(e) { open(e.page) } }
        item { Text("Keyboard", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary) }
        items(entries.drop(3)) { e -> EntryCard(e) { open(e.page) } }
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
        Modifier.fillMaxWidth().clickable { onClick() },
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
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(4.dp), content = content)
}

@Composable
private fun ToggleRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 16.sp)
            if (subtitle.isNotEmpty()) Text(subtitle, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun SliderRow(title: String, subtitle: String, value: Int, range: IntRange, unit: String, onChange: (Int) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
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
            valueRange = range.first.toFloat()..range.last.toFloat()
        )
    }
}

@Composable
private fun ChoiceRow(title: String, subtitle: String, options: List<Pair<String, String>>, selected: String, onPick: (String) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Text(title, fontSize = 16.sp)
        if (subtitle.isNotEmpty()) Text(subtitle, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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

@Composable
private fun KeyPressPage(prefs: LinkKeysPrefs, bump: () -> Unit) {
    SettingsList {
        item { ToggleRow("Vibration", "A small buzz on every key press", prefs.haptics) { prefs.haptics = it; bump() } }
        item { SliderRow("Vibration strength", "", prefs.hapticStrength, 0..60, " ms") { prefs.hapticStrength = it; bump() } }
        item { ToggleRow("Key sounds", "Play a sound on every key press", prefs.keySound) { prefs.keySound = it; bump() } }
        item {
            ChoiceRow(
                "Sound pack", "", listOf("click" to "Click", "pop" to "Pop", "type" to "Typewriter", "soft" to "Soft"),
                prefs.soundPack
            ) { prefs.soundPack = it; prefs.keySound = true; bump() }
        }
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
    val theme = LinkKeysThemes.active(ctx, prefs)
    SettingsList {
        item {
            Card(Modifier.fillMaxWidth().clickable { openThemes() }, shape = RoundedCornerShape(22.dp)) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    ThemeMini(theme, Modifier.width(110.dp).aspectRatio(1.5f))
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Themes", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                        Text("${LinkKeysThemes.count} themes · now: ${theme.name}", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
            ChoiceRow(
                "Theme changes", "When should the theme change by itself?",
                listOf("manual" to "Manual", "daily" to "Daily", "follow" to "Follow app", "random" to "Surprise me"),
                prefs.themeMode
            ) { prefs.themeMode = it; bump() }
        }
        item {
            Card(Modifier.fillMaxWidth().clickable { openCustom() }, shape = RoundedCornerShape(22.dp)) {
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

/** Tiny drawn keyboard used as a theme preview. */
@Composable
private fun ThemeMini(theme: LinkKeysTheme, modifier: Modifier = Modifier) {
    Canvas(modifier.clip(RoundedCornerShape(10.dp))) {
        drawRect(Color(theme.bg))
        if (theme.bg2 != theme.bg) drawRect(Color(theme.bg2), topLeft = Offset(0f, size.height * 0.55f), size = Size(size.width, size.height * 0.45f))
        val rows = 4; val cols = 10
        val gap = size.width * 0.012f
        val kw = (size.width - gap * (cols + 1)) / cols
        val kh = (size.height - gap * (rows + 1)) / rows
        val radius = when (theme.shape) {
            "pill", "circle" -> CornerRadius(kh / 2, kh / 2)
            "square" -> CornerRadius(2f, 2f)
            else -> CornerRadius(kh * 0.28f, kh * 0.28f)
        }
        for (r in 0 until rows) for (c in 0 until cols) {
            val isAccent = r == rows - 1 && c == cols - 1
            val isSpecial = r == rows - 1 && (c < 2 || c > cols - 3) && !isAccent
            drawRoundRect(
                color = Color(if (isAccent) theme.accent else if (isSpecial) theme.specialKey else theme.key),
                topLeft = Offset(gap + c * (kw + gap), gap + r * (kh + gap)),
                size = Size(kw, kh),
                cornerRadius = radius
            )
        }
    }
}

@Composable
private fun ThemesPage(prefs: LinkKeysPrefs, bump: () -> Unit) {
    var query by remember { mutableStateOf("") }
    var favsOnly by remember { mutableStateOf(false) }
    val favs = prefs.themeFavs()
    val recents = prefs.themeRecents()
    val shown = remember(query, favsOnly, favs) {
        val base = if (favsOnly) favs.map { LinkKeysThemes.byId(it, prefs) }
                   else LinkKeysThemes.search(query, limit = 360)
        if (query.isBlank() && !favsOnly) {
            val recentThemes = recents.map { LinkKeysThemes.byId(it, prefs) }
            (recentThemes + base).distinctBy { it.id }
        } else base
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = query, onValueChange = { query = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text("Search ${LinkKeysThemes.count} themes") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true, shape = RoundedCornerShape(16.dp)
            )
            IconButton(onClick = { favsOnly = !favsOnly }) {
                Icon(Icons.Rounded.Star, contentDescription = "Favorites", tint = if (favsOnly) Color(0xFFF9A825) else MaterialTheme.colorScheme.outline)
            }
            IconButton(onClick = {
                prefs.themeMode = "manual"
                prefs.themeId = "t${Random.nextInt(LinkKeysThemes.count)}"
                prefs.pushThemeRecent(prefs.themeId)
                bump()
            }) { Icon(Icons.Rounded.Shuffle, contentDescription = "Shuffle") }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            when {
                favsOnly && shown.isEmpty() -> "No favorites yet — long-press a theme's star to save it here."
                query.isBlank() -> "Showing recent themes first, then the catalog. Search to explore all ${LinkKeysThemes.count}."
                else -> "${shown.size} themes match."
            },
            fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(shown, key = { it.id }) { theme ->
                val selected = prefs.themeMode == "manual" && prefs.themeId == theme.id
                Column {
                    Box(
                        Modifier.fillMaxWidth().aspectRatio(1.35f)
                            .clip(RoundedCornerShape(12.dp))
                            .border(if (selected) 3.dp else 1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                            .clickable {
                                prefs.themeMode = "manual"
                                prefs.themeId = theme.id
                                prefs.pushThemeRecent(theme.id)
                                bump()
                            }
                    ) {
                        ThemeMini(theme, Modifier.fillMaxSize())
                        IconButton(
                            onClick = { prefs.toggleThemeFav(theme.id); bump() },
                            modifier = Modifier.align(Alignment.TopEnd).size(30.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Star, contentDescription = "Favorite",
                                tint = if (theme.id in favs) Color(0xFFF9A825) else Color.White.copy(alpha = 0.75f),
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                    Text(theme.name, fontSize = 11.sp, maxLines = 2, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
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
            Card(Modifier.fillMaxWidth().clickable { openLicenses() }, shape = RoundedCornerShape(20.dp)) {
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
