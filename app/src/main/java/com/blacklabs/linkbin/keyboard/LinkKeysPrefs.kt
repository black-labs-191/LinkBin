package com.blacklabs.linkbin.keyboard

import android.content.Context
import android.content.SharedPreferences
import android.util.Base64

/**
 * LinkKeys settings + learned data, stored in its own SharedPreferences file ("linkkeys")
 * so it never collides with the rest of LinkBin. The IME service re-reads this on every
 * start-input and also listens for changes, so edits in settings apply live.
 */
class LinkKeysPrefs(ctx: Context) {
    private val sp: SharedPreferences = ctx.applicationContext.getSharedPreferences("linkkeys", Context.MODE_PRIVATE)

    fun register(l: SharedPreferences.OnSharedPreferenceChangeListener) = sp.registerOnSharedPreferenceChangeListener(l)
    fun unregister(l: SharedPreferences.OnSharedPreferenceChangeListener) = sp.unregisterOnSharedPreferenceChangeListener(l)

    // Languages
    var langEn: Boolean get() = sp.getBoolean("lang_en", true); set(v) = put("lang_en", v)
    var langUr: Boolean get() = sp.getBoolean("lang_ur", true); set(v) = put("lang_ur", v)
    var langAr: Boolean get() = sp.getBoolean("lang_ar", false); set(v) = put("lang_ar", v)
    var langHi: Boolean get() = sp.getBoolean("lang_hi", false); set(v) = put("lang_hi", v)
    var currentLang: String get() = sp.getString("cur_lang", "en") ?: "en"; set(v) = put("cur_lang", v)

    fun enabledLangs(): List<String> = buildList {
        if (langEn) add("en"); if (langUr) add("ur"); if (langAr) add("ar"); if (langHi) add("hi")
        if (isEmpty()) add("en")
    }

    // Typing
    var suggestions: Boolean get() = sp.getBoolean("sugg", true); set(v) = put("sugg", v)
    var autocorrect: Boolean get() = sp.getBoolean("autocorrect", true); set(v) = put("autocorrect", v)
    var autoCapitalize: Boolean get() = sp.getBoolean("autocap", true); set(v) = put("autocap", v)
    var doubleSpacePeriod: Boolean get() = sp.getBoolean("dbl_space", true); set(v) = put("dbl_space", v)
    var glide: Boolean get() = sp.getBoolean("glide", true); set(v) = put("glide", v)
    var learnWords: Boolean get() = sp.getBoolean("learn", true); set(v) = put("learn", v)
    var spaceCursor: Boolean get() = sp.getBoolean("space_cursor", true); set(v) = put("space_cursor", v)
    var swipeDeleteWord: Boolean get() = sp.getBoolean("swipe_del", true); set(v) = put("swipe_del", v)

    // Key press
    var haptics: Boolean get() = sp.getBoolean("haptics", true); set(v) = put("haptics", v)
    var hapticStrength: Int get() = sp.getInt("haptic_ms", 18); set(v) = put("haptic_ms", v) // 0..60 ms
    var keySound: Boolean get() = sp.getBoolean("sound", false); set(v) = put("sound", v)
    var soundPack: String get() = sp.getString("sound_pack", "click") ?: "click"; set(v) = put("sound_pack", v) // click|pop|type|soft
    var soundVolume: Int get() = sp.getInt("sound_vol", 60); set(v) = put("sound_vol", v.coerceIn(0, 100)) // 0..100 %
    var keyPopup: Boolean get() = sp.getBoolean("popup", true); set(v) = put("popup", v)
    var popupStyle: String get() = sp.getString("popup_style", "bubble") ?: "bubble"; set(v) = put("popup_style", v) // bubble|flat|none

    // Appearance / theme
    var themeId: String get() = sp.getString("theme_id", "t0") ?: "t0"; set(v) = put("theme_id", v)
    var themeMode: String get() = sp.getString("theme_mode", "manual") ?: "manual"; set(v) = put("theme_mode", v) // manual|daily|follow|random
    var customBg: Int get() = sp.getInt("c_bg", 0xFF101828.toInt()); set(v) = put("c_bg", v)
    var customKey: Int get() = sp.getInt("c_key", 0xFF1F2A44.toInt()); set(v) = put("c_key", v)
    var customText: Int get() = sp.getInt("c_text", 0xFFFFFFFF.toInt()); set(v) = put("c_text", v)
    var customAccent: Int get() = sp.getInt("c_accent", 0xFF7C5CFF.toInt()); set(v) = put("c_accent", v)
    var customBgImage: String get() = sp.getString("c_bg_img", "") ?: ""; set(v) = put("c_bg_img", v)
    var customScene: String get() = sp.getString("c_scene", "gradient") ?: "gradient"; set(v) = put("c_scene", v) // minimal|gradient|sunset|ocean|forest|city|flowers|hearts|sports|festive|neon|photo|space
    var customShape: String get() = sp.getString("c_shape", "rounded") ?: "rounded"; set(v) = put("c_shape", v) // rounded|pill|square|circle
    var customKeyAlpha: Int get() = sp.getInt("c_key_alpha", 85); set(v) = put("c_key_alpha", v.coerceIn(35, 100)) // 35..100 %
    var customKeyBorder: Boolean get() = sp.getBoolean("c_key_border", true); set(v) = put("c_key_border", v)
    var customKeyStyle: String get() = sp.getString("c_key_style", "glass") ?: "glass"; set(v) = put("c_key_style", v) // matte|glass|gradient|outline|neon|gloss
    var customOverlay: String get() = sp.getString("c_overlay", "sparkle") ?: "sparkle"; set(v) = put("c_overlay", v) // none|dots|stripes|rings|grid|waves|stars|sparkle
    var keyBorders: Boolean get() = sp.getBoolean("borders", false); set(v) = put("borders", v)
    var fontStyle: String get() = sp.getString("font", "default") ?: "default"; set(v) = put("font", v) // default|serif|mono|condensed|rounded

    // Layout & size (percent-ish ints for simple sliders)
    var keyHeightPct: Int get() = sp.getInt("key_h", 100); set(v) = put("key_h", v)      // 70..140
    var keySpacingPct: Int get() = sp.getInt("key_sp", 100); set(v) = put("key_sp", v)   // 0..200
    var cornerPct: Int get() = sp.getInt("corner", 100); set(v) = put("corner", v)       // 0..200
    var bottomPaddingPct: Int get() = sp.getInt("bot_pad", 100); set(v) = put("bot_pad", v)
    var oneHanded: String get() = sp.getString("one_hand", "off") ?: "off"; set(v) = put("one_hand", v) // off|left|right
    var numberRow: Boolean get() = sp.getBoolean("num_row", false); set(v) = put("num_row", v)
    var symbolRow: Boolean get() = sp.getBoolean("sym_row", false); set(v) = put("sym_row", v)
    var arrowRow: Boolean get() = sp.getBoolean("arrow_row", false); set(v) = put("arrow_row", v)

    // Rows & bars
    var showToolbar: Boolean get() = sp.getBoolean("toolbar", true); set(v) = put("toolbar", v)
    var showSuggestionBar: Boolean get() = sp.getBoolean("sugg_bar", true); set(v) = put("sugg_bar", v)
    var toolbarOnTop: Boolean get() = sp.getBoolean("toolbar_top", true); set(v) = put("toolbar_top", v)
    var emojiRow: Boolean get() = sp.getBoolean("emoji_row", false); set(v) = put("emoji_row", v)

    // Clipboard / privacy
    var clipboardHistory: Boolean get() = sp.getBoolean("clip_hist", true); set(v) = put("clip_hist", v)
    var clipboardLimit: Int get() = sp.getInt("clip_limit", 30); set(v) = put("clip_limit", v)
    var incognito: Boolean get() = sp.getBoolean("incognito", false); set(v) = put("incognito", v)

    // ---- learned words (word -> count), emoji recents, clipboard, theme favs/recents ----
    fun learnedWords(): MutableMap<String, Int> {
        val raw = sp.getString("learned", "") ?: ""
        val out = mutableMapOf<String, Int>()
        if (raw.isNotEmpty()) raw.split('\n').forEach { line ->
            val p = line.split('\t'); if (p.size == 2) out[p[0]] = p[1].toIntOrNull() ?: 1
        }
        return out
    }
    fun learn(word: String) {
        if (!learnWords || incognito) return
        val w = word.lowercase().trim()
        if (w.length < 2 || w.any { !it.isLetter() && it != '\'' }) return
        val m = learnedWords(); m[w] = (m[w] ?: 0) + 1
        val trimmed = m.entries.sortedByDescending { it.value }.take(800)
        put("learned", trimmed.joinToString("\n") { "${it.key}\t${it.value}" })
    }
    fun clearLearned() = put("learned", "")

    fun emojiRecents(): List<String> = (sp.getString("emoji_recent", "") ?: "").split(' ').filter { it.isNotEmpty() }
    fun pushEmoji(e: String) {
        val list = (listOf(e) + emojiRecents().filter { it != e }).take(40)
        put("emoji_recent", list.joinToString(" "))
    }

    data class ClipItem(val text: String, val pinned: Boolean, val time: Long)
    fun clips(): List<ClipItem> {
        val raw = sp.getString("clips", "") ?: ""
        if (raw.isEmpty()) return emptyList()
        return raw.split('\n').mapNotNull { line ->
            val p = line.split('\t'); if (p.size < 3) null
            else try { ClipItem(String(Base64.decode(p[2], Base64.NO_WRAP)), p[0] == "1", p[1].toLong()) } catch (e: Exception) { null }
        }
    }
    fun saveClips(items: List<ClipItem>) {
        val kept = items.sortedWith(compareByDescending<ClipItem> { it.pinned }.thenByDescending { it.time })
            .take(clipboardLimit.coerceIn(5, 100))
        put("clips", kept.joinToString("\n") {
            "${if (it.pinned) 1 else 0}\t${it.time}\t${Base64.encodeToString(it.text.toByteArray(), Base64.NO_WRAP)}"
        })
    }
    fun addClip(text: String) {
        if (!clipboardHistory || incognito) return
        val t = text.trim(); if (t.isEmpty() || t.length > 4000) return
        val cur = clips()
        if (cur.firstOrNull { !it.pinned }?.text == t) return
        val pinnedSame = cur.firstOrNull { it.text == t }
        saveClips(listOf(ClipItem(t, pinnedSame?.pinned ?: false, System.currentTimeMillis())) + cur.filter { it.text != t })
    }
    fun clearClips(keepPinned: Boolean = true) = saveClips(if (keepPinned) clips().filter { it.pinned } else emptyList())

    fun themeFavs(): Set<String> = sp.getStringSet("theme_favs", emptySet()) ?: emptySet()
    fun toggleThemeFav(id: String) {
        val s = themeFavs().toMutableSet(); if (!s.add(id)) s.remove(id)
        sp.edit().putStringSet("theme_favs", s).apply()
    }
    fun themeRecents(): List<String> = (sp.getString("theme_recents", "") ?: "").split(',').filter { it.isNotEmpty() }
    fun pushThemeRecent(id: String) = put("theme_recents", (listOf(id) + themeRecents().filter { it != id }).take(20).joinToString(","))

    private fun put(k: String, v: Boolean) = sp.edit().putBoolean(k, v).apply()
    private fun put(k: String, v: Int) = sp.edit().putInt(k, v).apply()
    private fun put(k: String, v: String) = sp.edit().putString(k, v).apply()
}
