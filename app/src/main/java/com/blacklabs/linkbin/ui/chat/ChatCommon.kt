package com.blacklabs.linkbin.ui.chat

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.blacklabs.linkbin.VaultViewModel
import com.blacklabs.linkbin.chat.Chat
import com.blacklabs.linkbin.data.Prefs
import com.blacklabs.linkbin.ui.common.Icon
import com.blacklabs.linkbin.ui.common.ToolPill
import com.blacklabs.linkbin.ui.theme.LocalLook
import java.text.DateFormat
import java.util.Calendar
import java.util.Date

/** LinkSouls looks: background and bubble colours (also used as wallpapers). */
data class ChatTheme(val key: String, val label: String, val bg: List<Color>, val mine: Color, val theirs: Color, val mineText: Color, val theirsText: Color)

val ChatThemes = listOf(
    ChatTheme("app", "LinkBin", listOf(Color(0xFFF2F6F5), Color(0xFFF7F3EC)), Color(0xFF12857A), Color.White, Color.White, Color(0xFF1C2438)),
    ChatTheme("green", "Classic green", listOf(Color(0xFFECE5DD), Color(0xFFECE5DD)), Color(0xFFDCF8C6), Color.White, Color(0xFF111B21), Color(0xFF111B21)),
    ChatTheme("blue", "Messenger blue", listOf(Color.White, Color.White), Color(0xFF0A7CFF), Color(0xFFF0F0F0), Color.White, Color(0xFF050505)),
    ChatTheme("night", "Night", listOf(Color(0xFF0B141A), Color(0xFF111B21)), Color(0xFF005C4B), Color(0xFF202C33), Color(0xFFE9EDEF), Color(0xFFE9EDEF)),
    ChatTheme("sunset", "Sunset", listOf(Color(0xFFFFE5D0), Color(0xFFFFD1DC)), Color(0xFFE8561A), Color.White, Color.White, Color(0xFF2B1D16)),
    ChatTheme("ocean", "Ocean", listOf(Color(0xFFD7F0FF), Color(0xFFE6FFFA)), Color(0xFF1E6BD6), Color.White, Color.White, Color(0xFF0E2338)),
    ChatTheme("candy", "Candy", listOf(Color(0xFFFFE1EE), Color(0xFFE6E0FF)), Color(0xFFD6336C), Color.White, Color.White, Color(0xFF3A1A2A)),
    ChatTheme("forest", "Forest", listOf(Color(0xFF16301F), Color(0xFF1B3A2A)), Color(0xFF8BE3A8), Color(0xFF244634), Color(0xFF0F2419), Color(0xFFEAF5EE)),
    ChatTheme("amoled", "Black", listOf(Color.Black, Color.Black), Color(0xFF2B2B2B), Color(0xFF151515), Color.White, Color(0xFFDDDDDD)),
    ChatTheme("purple", "Purple", listOf(Color(0xFF2A1748), Color(0xFF11052C)), Color(0xFF9B6BFF), Color(0xFF3A2366), Color.White, Color(0xFFEDE7FF)),
    ChatTheme("paper", "Paper", listOf(Color(0xFFF6F1E7), Color(0xFFF2ECDF)), Color(0xFF8C6239), Color(0xFFFFFDF8), Color.White, Color(0xFF2B2722)),
    ChatTheme("mono", "Minimal", listOf(Color(0xFFF4F5F7), Color(0xFFF4F5F7)), Color(0xFF111827), Color.White, Color.White, Color(0xFF111827))
)

fun themeOf(vm: VaultViewModel, chatId: String): ChatTheme {
    val k = vm.prefs.custom("chat.theme.$chatId", vm.prefs.custom("chat.theme", "app"))
    return ChatThemes.firstOrNull { it.key == k } ?: ChatThemes[0]
}

@Composable
fun ThemeChips(value: String, onPick: (String) -> Unit) {
    androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        ChatThemes.forEach { t ->
            ToolPill(selected = value == t.key, onClick = { onPick(t.key) }, label = { Text(t.label) }, leadingIcon = {
                Box(Modifier.size(14.dp).clip(CircleShape).background(t.mine))
            })
        }
    }
}

/** Decodes a "b64:…" photo (uploaded profile/group photos live in Firestore as small JPEGs). */
fun b64Bitmap(photo: String): Bitmap? {
    if (!photo.startsWith("b64:")) return null
    return try {
        val bytes = Base64.decode(photo.drop(4), Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    } catch (_: Throwable) { null }
}

@Composable
fun Avatar(name: String, photo: String, size: Int = 46) {
    val look = LocalLook.current
    val bmp = remember(photo) { b64Bitmap(photo) }
    Box(
        Modifier.size(size.dp).clip(CircleShape).background(Brush.linearGradient(listOf(look.accent, look.accent2))),
        contentAlignment = Alignment.Center
    ) {
        Text(name.trim().take(1).uppercase().ifBlank { "?" }, color = Color.White, fontWeight = FontWeight.Bold, fontSize = (size / 2.4).sp)
        when {
            bmp != null -> Image(bmp.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            photo.isNotBlank() -> AsyncImage(photo, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
    }
}

fun chatTime(t: Long): String {
    if (t <= 0) return ""
    val now = Calendar.getInstance()
    val then = Calendar.getInstance().apply { timeInMillis = t }
    val sameDay = now.get(Calendar.YEAR) == then.get(Calendar.YEAR) && now.get(Calendar.DAY_OF_YEAR) == then.get(Calendar.DAY_OF_YEAR)
    val yesterday = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
    val isYesterday = yesterday.get(Calendar.YEAR) == then.get(Calendar.YEAR) && yesterday.get(Calendar.DAY_OF_YEAR) == then.get(Calendar.DAY_OF_YEAR)
    return when {
        sameDay -> DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(t))
        isYesterday -> "Yesterday"
        System.currentTimeMillis() - t < 7 * 24 * 3600_000L -> DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(t)).substringBefore(',')
        else -> DateFormat.getDateInstance(DateFormat.SHORT).format(Date(t))
    }
}

fun clockTime(t: Long): String = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(t))

fun dayLabel(t: Long): String {
    val now = Calendar.getInstance()
    val then = Calendar.getInstance().apply { timeInMillis = t }
    val sameDay = now.get(Calendar.YEAR) == then.get(Calendar.YEAR) && now.get(Calendar.DAY_OF_YEAR) == then.get(Calendar.DAY_OF_YEAR)
    val yesterday = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
    val isYesterday = yesterday.get(Calendar.YEAR) == then.get(Calendar.YEAR) && yesterday.get(Calendar.DAY_OF_YEAR) == then.get(Calendar.DAY_OF_YEAR)
    return when {
        sameDay -> "Today"
        isYesterday -> "Yesterday"
        else -> DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(t))
    }
}

fun sameDay(a: Long, b: Long): Boolean {
    val ca = Calendar.getInstance().apply { timeInMillis = a }
    val cb = Calendar.getInstance().apply { timeInMillis = b }
    return ca.get(Calendar.YEAR) == cb.get(Calendar.YEAR) && ca.get(Calendar.DAY_OF_YEAR) == cb.get(Calendar.DAY_OF_YEAR)
}

/** Sent (one tick) → delivered (two grey) → read (two blue), from the chat's delivered/read maps. */
@Composable
fun Ticks(chat: Chat?, me: String, at: Long, uploading: Boolean = false, tint: Color = Color.Gray) {
    if (uploading) {
        Icon(Icons.Rounded.Schedule, "Sending", tint = tint, modifier = Modifier.padding(start = 3.dp).size(13.dp))
        return
    }
    val others = chat?.members?.filter { it != me }.orEmpty()
    val read = others.isNotEmpty() && others.all { (chat?.read?.get(it) ?: 0L) >= at }
    val delivered = others.isNotEmpty() && others.all { (chat?.delivered?.get(it) ?: 0L) >= at }
    Icon(
        if (read || delivered) Icons.Rounded.DoneAll else Icons.Rounded.Done,
        when { read -> "Read"; delivered -> "Delivered"; else -> "Sent" },
        tint = if (read) Color(0xFF34B7F1) else tint,
        modifier = Modifier.padding(start = 3.dp).size(14.dp)
    )
}

@Composable
fun SoulNotice(title: String, text: String) {
    Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, fontWeight = FontWeight.Bold, fontSize = 17.sp, textAlign = TextAlign.Center)
        Text(text, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
    }
}

fun copyText(ctx: Context, label: String, text: String) {
    (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText(label, text))
}

fun shareText(ctx: Context, text: String, chooser: String = "Share") {
    try {
        ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), chooser))
    } catch (_: Exception) { }
}

/** QR bitmap for a Soul ID / invite (ZXing core ships with the scanner library). */
fun qrBitmap(content: String, px: Int = 640): Bitmap? = try {
    val matrix = com.google.zxing.MultiFormatWriter().encode(content, com.google.zxing.BarcodeFormat.QR_CODE, px, px)
    val bmp = Bitmap.createBitmap(px, px, Bitmap.Config.RGB_565)
    for (x in 0 until px) for (y in 0 until px) {
        bmp.setPixel(x, y, if (matrix[x, y]) android.graphics.Color.BLACK else android.graphics.Color.WHITE)
    }
    bmp
} catch (_: Throwable) { null }

@Composable
fun QrImage(content: String, size: Int = 220) {
    val bmp = remember(content) { qrBitmap(content) }
    Surface(shape = RoundedCornerShape(16.dp), color = Color.White) {
        if (bmp != null) Image(bmp.asImageBitmap(), "QR code", Modifier.size(size.dp).padding(12.dp))
        else Box(Modifier.size(size.dp), contentAlignment = Alignment.Center) { Text("QR unavailable") }
    }
}

val SoulEmojis = listOf(
    "😀", "😁", "😂", "🤣", "😊", "😍", "😘", "😎", "🤔", "😴", "😢", "😭", "😡", "🥳", "😇", "🙏",
    "👍", "👎", "👏", "🙌", "🤝", "✌️", "🤞", "👌", "💪", "🔥", "❤️", "💙", "💚", "💛", "🧡", "💜",
    "🎉", "🎂", "🌙", "⭐", "☀️", "🌧️", "🍕", "☕", "⚽", "🎮", "🎵", "📚", "💡", "✅", "❌", "⏰"
)

val SoulStickers = listOf(
    "🥰", "🤩", "😜", "🤪", "🥺", "😤", "🤯", "🥶", "🥵", "🤠", "👻", "🤖",
    "🐱", "🐶", "🦁", "🐼", "🦋", "🌸", "🍓", "🍩", "🚀", "🏆", "💎", "🎁"
)

val ReactionEmojis = listOf("❤️", "😂", "😮", "😢", "🙏", "👍", "🔥", "🎉")

/** Per-phone LinkSouls state (pinned / archived / muted / starred / blocked) kept in prefs. */
object SoulLocal {
    private fun set(prefs: Prefs, key: String): MutableSet<String> =
        prefs.custom(key, "").split(',').filter { it.isNotBlank() }.toMutableSet()

    private fun save(prefs: Prefs, key: String, values: Set<String>) = prefs.saveCustom(key, values.joinToString(","))

    fun contains(prefs: Prefs, key: String, id: String): Boolean = id in set(prefs, key)

    fun toggle(prefs: Prefs, key: String, id: String): Boolean {
        val s = set(prefs, key)
        val on = if (id in s) { s.remove(id); false } else { s.add(id); true }
        save(prefs, key, s)
        return on
    }

    fun add(prefs: Prefs, key: String, id: String) { val s = set(prefs, key); s.add(id); save(prefs, key, s) }
    fun remove(prefs: Prefs, key: String, id: String) { val s = set(prefs, key); s.remove(id); save(prefs, key, s) }
    fun all(prefs: Prefs, key: String): Set<String> = set(prefs, key)

    const val PINNED = "chat.pinned"
    const val ARCHIVED = "chat.archived"
    const val MUTED = "chat.muted"
    const val STARRED = "chat.starred"
    const val BLOCKED = "chat.blocked"
    const val DELETED_LOCAL = "chat.deletedLocal"

    fun blockedNames(prefs: Prefs): Map<String, String> =
        prefs.custom("chat.blockedNames", "").split('|').mapNotNull {
            val p = it.split('=', limit = 2); if (p.size == 2) p[0] to p[1] else null
        }.toMap()

    fun setBlockedName(prefs: Prefs, uid: String, name: String) {
        val m = blockedNames(prefs).toMutableMap()
        if (name.isBlank()) m.remove(uid) else m[uid] = name.replace('|', ' ').replace('=', ' ')
        prefs.saveCustom("chat.blockedNames", m.entries.joinToString("|") { "${it.key}=${it.value}" })
    }

    /** Local read marker, used when read receipts are off so my own unread still clears. */
    fun localRead(prefs: Prefs, chatId: String): Long = prefs.custom("chat.localRead.$chatId", "0").toLongOrNull() ?: 0L
    fun markLocalRead(prefs: Prefs, chatId: String) =
        prefs.saveCustom("chat.localRead.$chatId", System.currentTimeMillis().toString())

    fun unread(prefs: Prefs, chat: Chat, me: String): Boolean =
        chat.lastFrom.isNotBlank() && chat.lastFrom != me &&
            chat.lastAt > maxOf(chat.read[me] ?: 0L, localRead(prefs, chat.id))
}

@Composable
fun SoulIdCard(code: String, username: String, onCopy: () -> Unit, onShare: () -> Unit, onQr: () -> Unit) {
    val ctx = LocalContext.current
    Surface(
        shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)
    ) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Your Soul ID", fontSize = 12.sp, color = MaterialTheme.colorScheme.onPrimaryContainer)
                Text(code, fontSize = 24.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp, color = MaterialTheme.colorScheme.onPrimaryContainer)
                if (username.isNotBlank()) Text("@$username", fontSize = 13.sp, color = MaterialTheme.colorScheme.onPrimaryContainer)
            }
            androidx.compose.material3.TextButton(onClick = onQr) { Text("QR") }
            androidx.compose.material3.TextButton(onClick = { copyText(ctx, "Soul ID", code); onCopy() }) { Text("Copy") }
            androidx.compose.material3.TextButton(onClick = onShare) { Text("Share") }
        }
    }
}
