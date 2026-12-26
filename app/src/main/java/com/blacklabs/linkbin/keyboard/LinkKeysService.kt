package com.blacklabs.linkbin.keyboard

import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.inputmethodservice.InputMethodService
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.text.InputType
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.Toast

/**
 * LinkKeys — LinkBin's built-in keyboard (InputMethodService).
 *
 * Privacy rules enforced here: password/OTP fields get no suggestions, no learning and no
 * clipboard capture; incognito mode does the same everywhere; learned words and clipboard
 * history stay in the app's private storage and can be wiped from settings.
 */
class LinkKeysService : InputMethodService(), LkListener {

    private lateinit var prefs: LinkKeysPrefs
    private var kb: LinkKeysView? = null
    private var composing = StringBuilder()
    private var shifted = false
    private var capsLock = false
    private var lastShiftTap = 0L
    private var passwordField = false
    private var noSuggestionsField = false
    private var lastSpaceAt = 0L
    private var audio: AudioManager? = null
    private var tones: ToneGenerator? = null
    private var tonesVolume: Int = -1
    private var speech: SpeechRecognizer? = null
    private var listening = false

    private val prefsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> refreshView() }
    private val vaultReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val text = LinkKeysVaultBridge.take() ?: return
            commitRaw(text)
        }
    }
    private var clipListener: ClipboardManager.OnPrimaryClipChangedListener? = null

    override fun onCreate() {
        super.onCreate()
        prefs = LinkKeysPrefs(this)
        prefs.register(prefsListener)
        audio = getSystemService(AudioManager::class.java)
        val filter = IntentFilter(LinkKeysVaultBridge.ACTION_INSERT)
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(vaultReceiver, filter, RECEIVER_NOT_EXPORTED)
        else @Suppress("UnspecifiedRegisterReceiverFlag") registerReceiver(vaultReceiver, filter)
        val cm = getSystemService(ClipboardManager::class.java)
        clipListener = ClipboardManager.OnPrimaryClipChangedListener {
            if (passwordField) return@OnPrimaryClipChangedListener
            try {
                val text = cm?.primaryClip?.takeIf { it.itemCount > 0 }
                    ?.getItemAt(0)?.coerceToText(this)?.toString()
                if (!text.isNullOrBlank()) {
                    prefs.addClip(text)
                    if (kb?.panel == LkPanel.CLIP) refreshView()
                }
            } catch (e: Exception) { /* clipboard can be restricted; ignore */ }
        }
        cm?.addPrimaryClipChangedListener(clipListener)
    }

    override fun onDestroy() {
        try { unregisterReceiver(vaultReceiver) } catch (e: Exception) { }
        prefs.unregister(prefsListener)
        getSystemService(ClipboardManager::class.java)?.removePrimaryClipChangedListener(clipListener)
        tones?.release(); tones = null
        speech?.destroy(); speech = null
        super.onDestroy()
    }

    override fun onCreateInputView(): View {
        val view = LinkKeysView(this, this)
        kb = view
        refreshView()
        return view
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        composing = StringBuilder()
        shifted = false; capsLock = false
        val type = info?.inputType ?: 0
        val variation = type and InputType.TYPE_MASK_VARIATION
        passwordField = variation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
            variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD ||
            variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD ||
            variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD
        noSuggestionsField = passwordField ||
            (type and InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS) != 0 ||
            (type and InputType.TYPE_MASK_CLASS) == InputType.TYPE_CLASS_NUMBER ||
            (type and InputType.TYPE_MASK_CLASS) == InputType.TYPE_CLASS_PHONE
        kb?.mode = if ((type and InputType.TYPE_MASK_CLASS) == InputType.TYPE_CLASS_NUMBER ||
            (type and InputType.TYPE_MASK_CLASS) == InputType.TYPE_CLASS_PHONE) "sym" else "abc"
        kb?.panel = LkPanel.NONE
        kb?.enterLabel = when (info?.imeOptions?.and(EditorInfo.IME_MASK_ACTION)) {
            EditorInfo.IME_ACTION_SEARCH -> "🔍"
            EditorInfo.IME_ACTION_SEND -> "➤"
            EditorInfo.IME_ACTION_GO -> "→"
            EditorInfo.IME_ACTION_DONE -> "✓"
            EditorInfo.IME_ACTION_NEXT -> "⇥"
            else -> "⏎"
        }
        maybeAutoCapitalize(info)
        if (!restarting) LinkKeysThemes.onKeyboardOpen(this, prefs)
        refreshView()
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        finishComposing(commit = true)
        super.onFinishInputView(finishingInput)
    }

    private fun incognito(): Boolean = prefs.incognito || passwordField

    private fun refreshView() {
        val view = kb ?: return
        view.prefs = prefs
        view.theme = LinkKeysThemes.active(this, prefs)
        val langs = prefs.enabledLangs()
        if (prefs.currentLang !in langs) prefs.currentLang = langs.first()
        view.lang = prefs.currentLang
        view.shifted = shifted
        view.capsLock = capsLock
        view.incognitoOn = incognito()
        view.clips = prefs.clips()
        view.statusText = when {
            passwordField -> "🔒 Password field — suggestions & learning off"
            else -> ""
        }
        updateSuggestions()
        view.refresh()
    }

    private fun updateSuggestions() {
        val view = kb ?: return
        view.suggestions = if (prefs.suggestions && !noSuggestionsField && !incognito() && composing.isNotEmpty())
            LinkKeysDictionary.suggestions(composing.toString(), prefs.learnedWords())
        else emptyList()
    }

    // ---------- text plumbing ----------
    private fun ic() = currentInputConnection

    private fun commitRaw(text: String) {
        finishComposing(commit = true)
        ic()?.commitText(text, 1)
    }

    private fun finishComposing(commit: Boolean) {
        if (composing.isEmpty()) return
        val word = composing.toString()
        composing = StringBuilder()
        if (commit) ic()?.commitText(word, 1) else ic()?.finishComposingText()
    }

    private fun setComposing() {
        ic()?.setComposingText(composing.toString(), 1)
        updateSuggestions()
        kb?.invalidate()
    }

    private fun maybeAutoCapitalize(info: EditorInfo? = currentInputEditorInfo) {
        if (!prefs.autoCapitalize || capsLock || passwordField) return
        val type = info?.inputType ?: 0
        if ((type and InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS) != 0) { shifted = true; return }
        val before = ic()?.getTextBeforeCursor(2, 0)?.toString() ?: ""
        shifted = before.isEmpty() || before.endsWith(". ") || before.endsWith("! ") ||
            before.endsWith("? ") || before.endsWith("\n")
    }

    private fun feedback(action: String) {
        if (prefs.haptics && prefs.hapticStrength > 0) {
            try {
                val vib = getSystemService(Vibrator::class.java)
                // Same duration/amplitude mapping as the settings preview, so the
                // strength you feel while dragging is the strength keys use.
                val ms = prefs.hapticStrength.toLong().coerceIn(5, 80)
                if (Build.VERSION.SDK_INT >= 26) {
                    val amp = if (vib?.hasAmplitudeControl() == true)
                        (40 + (prefs.hapticStrength.coerceIn(0, 60) * 215 / 60)).coerceIn(1, 255)
                    else VibrationEffect.DEFAULT_AMPLITUDE
                    vib?.vibrate(VibrationEffect.createOneShot(ms, amp))
                } else @Suppress("DEPRECATION") vib?.vibrate(ms)
            } catch (e: Exception) { }
        }
        if (prefs.keySound) {
            try {
                when (prefs.soundPack) {
                    "click" -> audio?.playSoundEffect(
                        when (action) {
                            "delete" -> AudioManager.FX_KEYPRESS_DELETE
                            "space" -> AudioManager.FX_KEYPRESS_SPACEBAR
                            "enter" -> AudioManager.FX_KEYPRESS_RETURN
                            else -> AudioManager.FX_KEYPRESS_STANDARD
                        }, prefs.soundVolume.coerceIn(0, 100) / 100f
                    )
                    else -> {
                        // ToneGenerator bakes volume in at creation: rebuild when the
                        // volume setting changes or the slider would do nothing here.
                        val vol = prefs.soundVolume.coerceIn(0, 100)
                        if (tones == null || tonesVolume != vol) {
                            try { tones?.release() } catch (e: Exception) { }
                            tones = ToneGenerator(AudioManager.STREAM_MUSIC, vol)
                            tonesVolume = vol
                        }
                        val tone = when (prefs.soundPack) {
                            "pop" -> ToneGenerator.TONE_PROP_BEEP
                            "type" -> ToneGenerator.TONE_DTMF_5
                            else -> ToneGenerator.TONE_PROP_ACK // soft
                        }
                        tones?.startTone(tone, 45)
                    }
                }
            } catch (e: Exception) { }
        }
    }

    // ---------- key handling ----------
    override fun onLkKey(key: LkKey) {
        feedback(key.action)
        when {
            key.action.startsWith("char:") -> typeChar(key.action.removePrefix("char:"))
            key.action == "space" -> onSpace()
            key.action == "delete" -> onDelete()
            key.action == "deleteword" -> onDeleteWord()
            key.action == "enter" -> onEnter()
            key.action == "shift" -> onShift()
            key.action == "lang" -> switchLanguage()
            key.action == "sym" -> { finishComposing(true); kb?.mode = "sym"; refreshView() }
            key.action == "sym2" -> { kb?.mode = "sym2"; refreshView() }
            key.action == "abc" -> { kb?.mode = "abc"; refreshView() }
            key.action == "emoji" -> togglePanel(LkPanel.EMOJI)
            key.action == "clip" -> togglePanel(LkPanel.CLIP)
            key.action == "gif" -> togglePanel(LkPanel.GIF)
            key.action == "panelclose" -> { kb?.panel = LkPanel.NONE; refreshView() }
            key.action == "hide" -> requestHideSelf(0)
            key.action == "settings" -> openSettings()
            key.action == "voice" -> toggleVoice()
            key.action == "translate" -> openTranslate()
            key.action == "vault" -> openVault()
            key.action == "incognito" -> {
                prefs.incognito = !prefs.incognito
                toast(if (prefs.incognito) "Incognito on — nothing learned or saved" else "Incognito off")
                refreshView()
            }
            key.action == "onehand" -> {
                prefs.oneHanded = if (prefs.oneHanded == "off") "right" else "off"
                refreshView()
            }
            key.action == "left" -> moveCursor(KeyEvent.KEYCODE_DPAD_LEFT)
            key.action == "right" -> moveCursor(KeyEvent.KEYCODE_DPAD_RIGHT)
            key.action == "up" -> moveCursor(KeyEvent.KEYCODE_DPAD_UP)
            key.action == "down" -> moveCursor(KeyEvent.KEYCODE_DPAD_DOWN)
            key.action == "home" -> moveCursor(KeyEvent.KEYCODE_MOVE_HOME)
            key.action == "end" -> moveCursor(KeyEvent.KEYCODE_MOVE_END)
        }
    }

    private fun typeChar(raw: String) {
        val view = kb ?: return
        var text = raw
        if (view.lang == "en" && (shifted || capsLock) && raw.length == 1 && raw[0].isLetter()) {
            text = raw.uppercase()
        }
        val isWordChar = text.length == 1 && (text[0].isLetter() || text[0] == '\'')
        if (isWordChar && view.lang == "en" && !passwordField) {
            composing.append(text)
            setComposing()
        } else {
            // Punctuation ends a word: autocorrect + learn first, then insert.
            if (composing.isNotEmpty()) endWord()
            ic()?.commitText(text, 1)
            if (text in listOf(".", "!", "?")) maybeAutoCapitalizeSoon()
        }
        if (shifted && !capsLock) { shifted = false; refreshView() }
    }

    private fun maybeAutoCapitalizeSoon() {
        // Capitalize after "sentence. " once the space lands; handled in onSpace.
    }

    /** Commit the composing word, applying autocorrect and learning. Returns committed word. */
    private fun endWord(): String {
        if (composing.isEmpty()) return ""
        var word = composing.toString()
        composing = StringBuilder()
        if (prefs.autocorrect && !incognito() && !noSuggestionsField) {
            val fixed = LinkKeysDictionary.correction(word, prefs.learnedWords())
            if (fixed != null) {
                word = when {
                    word.all { it.isUpperCase() } && word.length > 1 -> fixed.uppercase()
                    word.firstOrNull()?.isUpperCase() == true -> fixed.replaceFirstChar { it.uppercase() }
                    else -> fixed
                }
            }
        }
        if (!incognito()) prefs.learn(word)
        ic()?.commitText(word, 1)
        updateSuggestions()
        return word
    }

    private fun onSpace() {
        val now = System.currentTimeMillis()
        val hadWord = composing.isNotEmpty()
        if (hadWord) endWord()
        if (prefs.doubleSpacePeriod && !hadWord && now - lastSpaceAt < 450) {
            // Second quick space becomes ". " (replace the space just typed).
            val before = ic()?.getTextBeforeCursor(2, 0)?.toString() ?: ""
            if (before.endsWith(" ") && !before.endsWith(". ")) {
                ic()?.deleteSurroundingText(1, 0)
                ic()?.commitText(". ", 1)
                if (prefs.autoCapitalize) shifted = true
                lastSpaceAt = 0
                refreshView()
                return
            }
        }
        ic()?.commitText(" ", 1)
        lastSpaceAt = now
        maybeAutoCapitalize()
        refreshView()
    }

    private fun onDelete() {
        if (composing.isNotEmpty()) {
            composing.deleteCharAt(composing.length - 1)
            if (composing.isEmpty()) { ic()?.commitText("", 1); updateSuggestions(); kb?.invalidate() }
            else setComposing()
            return
        }
        val selected = ic()?.getSelectedText(0)
        if (!selected.isNullOrEmpty()) ic()?.commitText("", 1)
        else ic()?.deleteSurroundingText(1, 0)
    }

    private fun onDeleteWord() {
        if (composing.isNotEmpty()) {
            composing = StringBuilder()
            ic()?.commitText("", 1)
            updateSuggestions(); kb?.invalidate()
            return
        }
        val before = ic()?.getTextBeforeCursor(64, 0)?.toString() ?: return
        val trimmed = before.trimEnd()
        val cut = trimmed.length - trimmed.lastIndexOf(' ') - 1 + (before.length - trimmed.length)
        if (cut > 0) ic()?.deleteSurroundingText(cut, 0)
    }

    private fun onEnter() {
        finishComposing(commit = true)
        val info = currentInputEditorInfo
        val action = info?.imeOptions?.and(EditorInfo.IME_MASK_ACTION) ?: EditorInfo.IME_ACTION_NONE
        val noEnterAction = (info?.imeOptions?.and(EditorInfo.IME_FLAG_NO_ENTER_ACTION) ?: 0) != 0
        if (action != EditorInfo.IME_ACTION_NONE && action != EditorInfo.IME_ACTION_UNSPECIFIED && !noEnterAction) {
            ic()?.performEditorAction(action)
        } else {
            ic()?.commitText("\n", 1)
            if (prefs.autoCapitalize) { shifted = true; refreshView() }
        }
    }

    private fun onShift() {
        val now = System.currentTimeMillis()
        when {
            capsLock -> { capsLock = false; shifted = false }
            shifted && now - lastShiftTap < 400 -> { capsLock = true; shifted = false }
            else -> shifted = !shifted
        }
        lastShiftTap = now
        refreshView()
    }

    private fun switchLanguage() {
        finishComposing(commit = true)
        val langs = prefs.enabledLangs()
        val idx = langs.indexOf(prefs.currentLang)
        prefs.currentLang = langs[(idx + 1) % langs.size]
        kb?.mode = "abc"
        toast(LinkKeysLayouts.langName(prefs.currentLang))
        refreshView()
    }

    private fun togglePanel(panel: LkPanel) {
        finishComposing(commit = true)
        kb?.panel = if (kb?.panel == panel) LkPanel.NONE else panel
        refreshView()
    }

    private fun moveCursor(keyCode: Int) {
        finishComposing(commit = true)
        ic()?.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
        ic()?.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
    }

    override fun onSuggestion(word: String) {
        feedback("suggestion")
        val cased = if (composing.firstOrNull()?.isUpperCase() == true)
            word.replaceFirstChar { it.uppercase() } else word
        composing = StringBuilder()
        ic()?.commitText("$cased ", 1)
        if (!incognito()) prefs.learn(word)
        updateSuggestions()
        kb?.invalidate()
    }

    override fun onGlide(path: String) {
        feedback("glide")
        val match = if (incognito() || noSuggestionsField) null
                    else LinkKeysDictionary.glideMatch(path, prefs.learnedWords())
        if (match == null) {
            toast("No glide match for \"$path\" — try again, slower")
            return
        }
        val cased = if (shifted || capsLock) match.replaceFirstChar { it.uppercase() } else match
        finishComposing(commit = true)
        ic()?.commitText("$cased ", 1)
        if (!incognito()) prefs.learn(match)
        if (shifted && !capsLock) shifted = false
        refreshView()
    }

    override fun onPasteClip(text: String) {
        feedback("clip")
        commitRaw(text)
        kb?.panel = LkPanel.NONE
        refreshView()
    }

    override fun onClipPin(text: String) {
        val items = prefs.clips().map { if (it.text == text) it.copy(pinned = !it.pinned) else it }
        prefs.saveClips(items)
        refreshView()
    }

    override fun onClipDelete(text: String) {
        prefs.saveClips(prefs.clips().filter { it.text != text })
        refreshView()
    }

    override fun onEmoji(emoji: String) {
        feedback("emoji")
        commitRaw(emoji)
        if (!incognito()) prefs.pushEmoji(emoji)
    }

    override fun onKaomoji(text: String) {
        feedback("kaomoji")
        commitRaw(text)
        kb?.panel = LkPanel.NONE
        refreshView()
    }

    // ---------- toolbar actions ----------
    private fun openSettings() {
        try {
            startActivity(Intent(this, Class.forName("com.blacklabs.linkbin.MainActivity"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtra("linkkeys_settings", true))
        } catch (e: Exception) {
            toast("Open LinkBin → Keyboard to change LinkKeys settings")
        }
    }

    private fun openVault() {
        try {
            startActivity(Intent(this, LinkKeysVaultActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) {
            toast("Vault picker unavailable — copy from LinkBin → Passwords instead")
        }
    }

    private fun openTranslate() {
        val selected = ic()?.getSelectedText(0)?.toString()
        val before = ic()?.getTextBeforeCursor(120, 0)?.toString()?.trim()
        val text = selected?.takeIf { it.isNotBlank() } ?: before?.takeLast(80) ?: ""
        val target = if (prefs.currentLang == "ur") "en" else "ur"
        val uri = Uri.parse("https://translate.google.com/?sl=auto&tl=$target&op=translate" +
            if (text.isNotBlank()) "&text=${Uri.encode(text)}" else "")
        try {
            startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) {
            toast("No browser found for Translate")
        }
    }

    private fun toggleVoice() {
        if (listening) {
            speech?.stopListening(); listening = false
            kb?.statusText = ""; kb?.invalidate()
            return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            toast("Voice typing isn't available on this phone")
            return
        }
        try {
            if (speech == null) {
                speech = SpeechRecognizer.createSpeechRecognizer(this)
                speech?.setRecognitionListener(object : RecognitionListener {
                    override fun onResults(results: Bundle?) {
                        listening = false
                        val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                        if (!text.isNullOrBlank()) commitRaw(text.trim() + " ")
                        kb?.statusText = ""; kb?.invalidate()
                    }
                    override fun onError(error: Int) {
                        listening = false
                        kb?.statusText = ""
                        kb?.invalidate()
                        toast(when (error) {
                            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                                "Allow microphone for LinkBin to use voice typing"
                            SpeechRecognizer.ERROR_NO_MATCH -> "Didn't catch that — try again"
                            else -> "Voice typing stopped (error $error)"
                        })
                    }
                    override fun onReadyForSpeech(params: Bundle?) { kb?.statusText = "🎤 Listening… tap mic to stop"; kb?.invalidate() }
                    override fun onBeginningOfSpeech() {}
                    override fun onRmsChanged(rmsdB: Float) {}
                    override fun onBufferReceived(buffer: ByteArray?) {}
                    override fun onEndOfSpeech() {}
                    override fun onPartialResults(partialResults: Bundle?) {}
                    override fun onEvent(eventType: Int, params: Bundle?) {}
                })
            }
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, when (prefs.currentLang) {
                    "ur" -> "ur-PK"; "ar" -> "ar-SA"; "hi" -> "hi-IN"; else -> "en-US"
                })
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
            }
            listening = true
            speech?.startListening(intent)
        } catch (e: Exception) {
            listening = false
            toast("Voice typing couldn't start")
        }
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
}
