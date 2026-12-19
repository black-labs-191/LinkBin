package com.blacklabs.datashelf.souls

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.blacklabs.datashelf.data.Prefs
import java.io.File

/** Things LinkSouls keeps only on this phone: pinned, archived, muted and locked chats, drafts, look and privacy. */
class SoulsLocal(val prefs: Prefs) {
    private fun list(k: String): List<String> = prefs.custom(k, "").split(',').filter { it.isNotBlank() }
    private fun save(k: String, v: List<String>) = prefs.saveCustom(k, v.distinct().joinToString(","))
    private fun toggle(k: String, id: String): Boolean {
        val l = list(k); val on = id !in l
        save(k, if (on) l + id else l - id); return on
    }

    fun folders(uid:String) = prefs.custom("souls.lists.$uid","Work,Family").split(',').filter { it.isNotBlank() }
    fun folderChats(uid:String, name:String) = list("souls.members.$uid.$name")
    fun toggleFolder(uid:String,name:String,id:String) = toggle("souls.members.$uid.$name",id)
    fun createFolder(uid:String,name:String) = save("souls.lists.$uid", folders(uid)+name)
    fun removeFolder(uid:String,name:String) {
        save("souls.lists.$uid", folders(uid)-name)
        save("souls.members.$uid.$name", emptyList())
    }
    fun favorite(id: String) = id in list("souls.favorites")
    fun flipFavorite(id: String) = toggle("souls.favorites",id)
    fun stars(chatId: String) = list("souls.stars.$chatId").toSet()
    fun flipStar(chatId: String, id: String) = toggle("souls.stars.$chatId",id)
    var replies: String
        get() = prefs.custom("souls.replies","On my way!\nI'll call you later.\nThanks!\nCan you send the details?")
        set(v) = prefs.saveCustom("souls.replies",v)
    fun enabled(k:String) = prefs.custom("souls.show.$k",if(k in setOf("actions","stories","avatar")) "0" else "1") == "1"
    fun show(k:String, on:Boolean) = prefs.saveCustom("souls.show.$k",if(on) "1" else "0")

    fun pinned() = list("souls.pinned")
    fun isPinned(id: String) = id in pinned()
    fun togglePin(id: String) = toggle("souls.pinned", id)

    fun archived() = list("souls.archived").toSet()
    fun isArchived(id: String) = id in archived()
    fun toggleArchive(id: String) = toggle("souls.archived", id)

    fun muted() = list("souls.muted").toSet()
    fun isMuted(id: String) = id in muted()
    fun toggleMute(id: String) = toggle("souls.muted", id)

    fun locked() = list("souls.locked").toSet()
    fun isLocked(id: String) = id in locked()
    fun toggleLock(id: String) = toggle("souls.locked", id)

    fun blocked() = list("chat.blocked").toSet()
    fun isBlocked(uid: String) = uid in blocked()
    fun toggleBlock(uid: String) = toggle("chat.blocked", uid)

    fun contacts() = list("souls.contacts")
    fun addContact(uid: String) { if (uid !in contacts()) save("souls.contacts", contacts() + uid) }
    fun removeContact(uid: String) = save("souls.contacts", contacts() - uid)

    /** Your own name for someone, like a saved contact name. */
    fun nick(uid: String) = prefs.custom("souls.nick.$uid", "")
    fun setNick(uid: String, v: String) = prefs.saveCustom("souls.nick.$uid", v.trim())

    fun hidden(chatId: String) = list("souls.hidden.$chatId").toSet()
    fun hide(chatId: String, ids: Collection<String>) = save("souls.hidden.$chatId", list("souls.hidden.$chatId") + ids)
    fun clearedAt(chatId: String) = prefs.custom("souls.cleared.$chatId", "0").toLongOrNull() ?: 0L
    fun clear(chatId: String) = prefs.saveCustom("souls.cleared.$chatId", System.currentTimeMillis().toString())

    fun draft(chatId: String) = prefs.custom("souls.draft.$chatId", "")
    fun setDraft(chatId: String, v: String) = prefs.saveCustom("souls.draft.$chatId", v)

    /** "app" = follow LinkBin's theme, or any LinkBin theme id. */
    var theme: String
        get() = prefs.custom("souls.theme", "suite3")
        set(v) = prefs.saveCustom("souls.theme", v)
    fun wallpaper(chatId: String) = prefs.custom("souls.wall.$chatId", prefs.custom("souls.wall", if(theme=="suite3") "mint leaves" else "doodle"))
    fun setWallpaper(chatId: String?, v: String) = if (chatId == null) prefs.saveCustom("souls.wall", v) else prefs.saveCustom("souls.wall.$chatId", v)
    var bubble: String
        get() = prefs.custom("chat.bubble", "tail")
        set(v) = prefs.saveCustom("chat.bubble", v)
    var textSize: String
        get() = prefs.custom("chat.text", "m")
        set(v) = prefs.saveCustom("chat.text", v)
    var enterSends: Boolean
        get() = prefs.custom("chat.enter", "") == "1"
        set(v) = prefs.saveCustom("chat.enter", if (v) "1" else "0")
    var receipts: Boolean
        get() = prefs.custom("souls.receipts", "1") == "1"
        set(v) = prefs.saveCustom("souls.receipts", if (v) "1" else "0")
    var typing: Boolean
        get() = prefs.custom("souls.typing", "1") == "1"
        set(v) = prefs.saveCustom("souls.typing", if (v) "1" else "0")
    var notify: Boolean
        get() = prefs.custom("chat.notify", "1") == "1"
        set(v) = prefs.saveCustom("chat.notify", if (v) "1" else "0")
    var preview: Boolean
        get() = prefs.custom("souls.preview", "1") == "1"
        set(v) = prefs.saveCustom("souls.preview", if (v) "1" else "0")
    var autoPhotos: Boolean
        get() = prefs.custom("souls.autophotos", "1") == "1"
        set(v) = prefs.saveCustom("souls.autophotos", if (v) "1" else "0")
    var lockAll: Boolean
        get() = prefs.custom("souls.lockall", "0") == "1"
        set(v) = prefs.saveCustom("souls.lockall", if (v) "1" else "0")
    var swipeReply: Boolean
        get() = prefs.custom("souls.swipe", "1") == "1"
        set(v) = prefs.saveCustom("souls.swipe", if (v) "1" else "0")
    var listStyle: String
        get() = prefs.custom("souls.list", if(theme=="suite3") "comfy" else "cards")
        set(v) = prefs.saveCustom("souls.list", v)
    var quick: List<String>
        get() = prefs.custom("souls.quick", "❤️,👍,😂,😮,😢,🙏,🔥").split(',').filter { it.isNotBlank() }
        set(v) = prefs.saveCustom("souls.quick", v.joinToString(","))
    var recentEmoji: List<String>
        get() = prefs.custom("souls.recentemoji", "").split(',').filter { it.isNotBlank() }
        set(v) = prefs.saveCustom("souls.recentemoji", v.take(24).joinToString(","))
    fun usedEmoji(e: String) { recentEmoji = listOf(e) + (recentEmoji - e) }
}

/** Records voice messages (AAC in .m4a). */
class VoiceRecorder(private val ctx: Context) {
    private var rec: MediaRecorder? = null
    var file: File? = null; private set
    var startedAt = 0L; private set
    var level by mutableFloatStateOf(0f)

    fun start(): Boolean = try {
        val f = File(ctx.cacheDir, "souls-voice/${System.currentTimeMillis()}.m4a").apply { parentFile?.mkdirs() }
        @Suppress("DEPRECATION")
        val r = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(ctx) else MediaRecorder()
        r.setAudioSource(MediaRecorder.AudioSource.MIC)
        r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
        r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
        r.setAudioEncodingBitRate(48_000)
        r.setAudioSamplingRate(44_100)
        r.setOutputFile(f.path)
        r.prepare(); r.start()
        rec = r; file = f; startedAt = System.currentTimeMillis(); true
    } catch (e: Exception) { rec?.release(); rec = null; false }

    fun sample() { level = try { ((rec?.maxAmplitude ?: 0) / 12000f).coerceIn(0f, 1f) } catch (e: Exception) { 0f } }

    /** Stops and returns the file and its length in seconds, or null when cancelled or too short. */
    fun stop(keep: Boolean): Pair<File, Int>? {
        val r = rec ?: return null
        rec = null
        val secs = ((System.currentTimeMillis() - startedAt) / 1000).toInt()
        try { r.stop() } catch (_: Exception) { }
        r.release()
        val f = file
        return if (keep && f != null && f.length() > 0 && System.currentTimeMillis() - startedAt > 700) f to secs.coerceAtLeast(1) else { f?.delete(); null }
    }
}

/** Plays one voice or audio message at a time. */
object SoulPlayer {
    private var mp: MediaPlayer? = null
    var playing by mutableStateOf<String?>(null)
    var progress by mutableFloatStateOf(0f)
    var speed by mutableFloatStateOf(1f)

    fun toggle(id: String, f: File) {
        if (playing == id) { stop(); return }
        stop()
        try {
            val p = MediaPlayer()
            p.setDataSource(f.path)
            p.prepare()
            if (Build.VERSION.SDK_INT >= 23) try { p.playbackParams = p.playbackParams.setSpeed(speed) } catch (_: Exception) { }
            p.setOnCompletionListener { stop() }
            p.start()
            mp = p; playing = id; progress = 0f
        } catch (e: Exception) { stop() }
    }

    fun cycleSpeed() {
        speed = when (speed) { 1f -> 1.5f; 1.5f -> 2f; else -> 1f }
        val p = mp ?: return
        if (Build.VERSION.SDK_INT >= 23) try { p.playbackParams = p.playbackParams.setSpeed(speed) } catch (_: Exception) { }
    }

    fun tick() {
        val p = mp ?: return
        progress = try { if (p.duration > 0) p.currentPosition / p.duration.toFloat() else 0f } catch (e: Exception) { 0f }
    }

    fun position(): Int = try { (mp?.currentPosition ?: 0) / 1000 } catch (e: Exception) { 0 }

    fun stop() {
        try { mp?.stop() } catch (_: Exception) { }
        mp?.release(); mp = null; playing = null; progress = 0f
    }
}
