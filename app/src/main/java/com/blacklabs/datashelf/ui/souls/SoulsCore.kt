package com.blacklabs.datashelf.ui.souls

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Groups
import com.blacklabs.datashelf.ui.common.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import coil.compose.AsyncImage
import com.blacklabs.datashelf.VaultViewModel
import com.blacklabs.datashelf.chat.ChatRepo
import com.blacklabs.datashelf.chat.ChatWorker
import com.blacklabs.datashelf.souls.Soul
import com.blacklabs.datashelf.souls.SoulChat
import com.blacklabs.datashelf.souls.SoulsLocal
import com.blacklabs.datashelf.souls.SoulsRepo
import com.blacklabs.datashelf.souls.Story
import com.blacklabs.datashelf.ui.theme.ThemeBackground
import com.blacklabs.datashelf.ui.theme.ThemeEngine
import com.blacklabs.datashelf.ui.theme.ThemeProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.zxing.BarcodeFormat
import com.journeyapps.barcodescanner.BarcodeEncoder
import kotlinx.coroutines.delay
import java.io.File
import java.text.DateFormat
import java.util.Calendar
import java.util.Date

/** Screens inside LinkSouls. */
sealed interface SRoute {
    data class Room(val id: String) : SRoute
    data class User(val uid: String) : SRoute
    data class Info(val chatId: String) : SRoute
    data class NewRoom(val channel: Boolean) : SRoute
    data object MyProfile : SRoute
    data object Settings : SRoute
    data object Archived : SRoute
    data object Contacts : SRoute
}

object SoulsNav {
    var stack by mutableStateOf(listOf<SRoute>())
    fun push(r: SRoute) { stack = stack + r }
    fun replace(r: SRoute) { stack = stack.dropLast(1) + r }
    fun pop(): Boolean { if (stack.isEmpty()) return false; stack = stack.dropLast(1); return true }
}

/** Live LinkSouls data, shared by the tab, the chat screens and the alerts. */
object SoulsState {
    var uid by mutableStateOf<String?>(null)
    var me by mutableStateOf<Soul?>(null)
    var chats by mutableStateOf<List<SoulChat>?>(null)
    var error by mutableStateOf("")
    var setup by mutableStateOf<String?>(null)
    var checked by mutableStateOf(false)
    var stories by mutableStateOf<List<Story>>(emptyList())
    var unlocked by mutableStateOf(false)
    var openRoom: String? = null
    fun chat(id: String) = chats?.firstOrNull { it.id == id }
}

/** Opens a LinkSouls screen above everything (chat, profile…). */
fun VaultViewModel.soulsOpen(r: SRoute) {
    SoulsNav.push(r)
    page = com.blacklabs.datashelf.Page.CHATS
}

/** Keeps LinkSouls connected while LinkBin is open: chat list, stories, "online" and new-message alerts. */
@Composable
fun SoulsBackground(vm: VaultViewModel) {
    val ctx = LocalContext.current
    val ready = remember { SoulsRepo.db() != null }
    val local = remember(vm) { SoulsLocal(vm.prefs) }
    DisposableEffect(Unit) {
        val auth = try { FirebaseAuth.getInstance() } catch (e: Throwable) { null }
        val l = FirebaseAuth.AuthStateListener { a -> SoulsState.uid = a.currentUser?.uid }
        SoulsState.uid = auth?.currentUser?.uid
        auth?.addAuthStateListener(l)
        onDispose { auth?.removeAuthStateListener(l) }
    }
    val uid = SoulsState.uid
    LaunchedEffect(uid, ready) {
        SoulsState.me = null; SoulsState.chats = null; SoulsState.checked = false
        if (uid == null || !ready) return@LaunchedEffect
        ChatRepo.localMe(vm.prefs.custom("profile.name", ""))?.let { u -> SoulsState.me = Soul(u.uid, u.name, photo = u.photo, code = u.code, email = u.email) }
        SoulsState.setup = try { ChatRepo.check() } catch (e: Exception) { e.message }
        SoulsState.checked = true
        if (SoulsState.setup == null) try { SoulsRepo.ensureMe(vm.prefs.custom("profile.name", ""), "")?.let { SoulsState.me = it } } catch (_: Exception) { }
        while (true) { delay(60_000); SoulsRepo.ping() }
    }
    DisposableEffect(uid, ready) {
        val seen = HashMap<String, Long>()
        var first = true
        val reg = if (uid != null && ready) SoulsRepo.listenChats({ list ->
            if (!first && local.notify) {
                val fresh = list.filter { c ->
                    c.lastAt > (seen[c.id] ?: 0L) && c.lastFrom.isNotBlank() && c.lastFrom != uid && SoulsState.openRoom != c.id &&
                        !local.isMuted(c.id) && !(c.isDirect && local.isBlocked(c.other(uid)))
                }
                if (fresh.isNotEmpty()) {
                    val lines = fresh.map { c ->
                        val who = if (c.isDirect) local.nick(c.other(uid)).ifBlank { c.titleFor(uid) } else c.titleFor(uid)
                        who to if (local.preview && !local.isLocked(c.id)) c.lastText else "New message"
                    }
                    ChatWorker.notify(ctx, lines, fresh.first().id)
                    ctx.getSharedPreferences("datashelf_prefs", Context.MODE_PRIVATE).edit().putLong("chat_notified_at", fresh.maxOf { it.lastAt }).apply()
                }
            }
            list.forEach { seen[it.id] = it.lastAt }
            first = false
            SoulsState.chats = list; SoulsState.error = ""
        }, { SoulsState.error = it }) else null
        val sreg = if (uid != null && ready) try { SoulsRepo.listenStories { SoulsState.stories = it } } catch (e: Exception) { null } else null
        onDispose { reg?.remove(); sreg?.remove() }
    }
    LaunchedEffect(vm.openChat) {
        val id = vm.openChat ?: return@LaunchedEffect
        vm.openChat = null
        if (SoulsNav.stack.lastOrNull() != SRoute.Room(id)) SoulsNav.push(SRoute.Room(id))
        vm.page = com.blacklabs.datashelf.Page.CHATS
    }
}

/** LinkSouls in its own LinkBin theme (Settings → Appearance), or LinkBin's own. */
@Composable
fun SoulsTheme(vm: VaultViewModel, background: Boolean, content: @Composable () -> Unit) {
    val id = vm.prefs.custom("souls.theme", "suite3")
    if (id == "app") { content(); return }
    val spec = remember(id) {
        val suite=id.removePrefix("suite").toIntOrNull()?.let { suites.getOrNull(it) }
        if(suite!=null) ThemeEngine.default.copy(id=id,name=suite.title,dark=false,glow=false,
            bg=listOf(suite.paper,suite.paper),accent=suite.color,accent2=suite.color,
            card=Color.White,cardBorder=suite.color.copy(alpha=.14f),solid=Color.White,
            text=if(id=="suite3") Color(0xFF101C1B) else Color(0xFF132638),subText=if(id=="suite3") Color(0xFF304643) else Color(0xFF4A596A))
        else if (id == "iris") ThemeEngine.default.copy(
            id = id, name = "Iris", dark = false, glow = false,
            bg = listOf(Color(0xFFFFFAFF), Color(0xFFFFF4EC)),
            accent = Color(0xFF7920A6), accent2 = Color(0xFFBB225D),
            card = Color.White, cardBorder = Color(0xFFF1DDF1), solid = Color.White,
            text = Color(0xFF162D34), subText = Color(0xFF546871)
        ) else ThemeEngine.byId(id)
    }
    ThemeProvider(spec, vm.prefs.corners, vm.prefs.fontScale) {
        Box(Modifier.fillMaxSize()) {
            if (background && (id == "iris" || id.startsWith("suite"))) Box(Modifier.fillMaxSize().background(spec.bg.first())) else if (background) ThemeBackground(spec)
            content()
        }
    }
}

private val AvatarColors = listOf(
    0xFFE17076, 0xFFFAA774, 0xFFA695E7, 0xFF7BC862, 0xFF6EC9CB, 0xFF65AADD, 0xFFEE7AAE, 0xFF4DB6AC, 0xFFFF8A65, 0xFF9575CD
)

fun avatarColor(key: String): Color = Color(AvatarColors[(key.hashCode() and 0x7fffffff) % AvatarColors.size])

fun initials(name: String): String {
    val parts = name.trim().split(' ').filter { it.isNotBlank() }
    return when {
        parts.isEmpty() -> "?"
        parts.size == 1 -> parts[0].take(1).uppercase()
        else -> (parts[0].take(1) + parts[1].take(1)).uppercase()
    }
}

@Composable
fun bytesImage(bytes: ByteArray?): androidx.compose.ui.graphics.ImageBitmap? = remember(bytes?.size, bytes?.firstOrNull(), bytes?.lastOrNull()) {
    bytes?.let { b -> try { BitmapFactory.decodeByteArray(b, 0, b.size)?.asImageBitmap() } catch (e: Throwable) { null } }
}

/** A round picture: the photo, or coloured initials (like Telegram). */
@Composable
fun SoulAvatar(
    name: String, photo: String = "", bytes: ByteArray? = null, size: Dp = 50.dp, online: Boolean = false,
    kind: String = "direct", ring: Color? = null, corners: Int = 50
) {
    val img = bytesImage(bytes)
    Box(Modifier.size(size)) {
        Box(
            Modifier.fillMaxSize().then(if (ring != null) Modifier.border(2.dp, ring, CircleShape).padding(3.dp) else Modifier).clip(androidx.compose.foundation.shape.RoundedCornerShape(corners))
                .background(
                    if (kind == "saved") Brush.linearGradient(listOf(Color(0xFF4FAEF0), Color(0xFF2B7FD6)))
                    else Brush.linearGradient(listOf(avatarColor(name), avatarColor(name + "x").copy(alpha = 0.85f)))
                ),
            contentAlignment = Alignment.Center
        ) {
            when (kind) {
                "saved" -> Icon(Icons.Rounded.Bookmark, null, tint = Color.White, modifier = Modifier.size(size * 0.5f))
                else -> Text(initials(name), color = Color.White, fontWeight = FontWeight.Bold, fontSize = (size.value / 2.6f).sp)
            }
            if (img != null) Image(img, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            else if (photo.isNotBlank() && kind != "saved") AsyncImage(photo, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
        if (online) Box(
            Modifier.align(Alignment.BottomEnd).size(size * 0.28f).clip(CircleShape).background(MaterialTheme.colorScheme.surface).padding(2.dp)
                .clip(CircleShape).background(Color(0xFF2ECC71))
        )
        if (kind == "group" || kind == "channel") Box(
            Modifier.align(Alignment.BottomEnd).size(size * 0.34f).clip(CircleShape).background(MaterialTheme.colorScheme.primary),
            contentAlignment = Alignment.Center
        ) { Icon(if (kind == "channel") Icons.Rounded.Campaign else Icons.Rounded.Groups, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(size * 0.22f)) }
    }
}

@Composable
fun ChatAvatar(c: SoulChat, me: String, size: Dp = 52.dp, online: Boolean = false) {
    SoulAvatar(c.titleFor(me), c.photoFor(me), c.avatar, size, online, c.type)
}

// ------------------------------------------------------------------------------------- text helpers

/** A Soul ID shown like a phone number: K7Q-2MPA. */
fun prettyId(code: String): String = if (code.length > 4) code.take(3) + "-" + code.drop(3) else code

fun clock(t: Long): String = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(t))

private fun sameDay(a: Long, b: Long): Boolean {
    val x = Calendar.getInstance().apply { timeInMillis = a }; val y = Calendar.getInstance().apply { timeInMillis = b }
    return x.get(Calendar.YEAR) == y.get(Calendar.YEAR) && x.get(Calendar.DAY_OF_YEAR) == y.get(Calendar.DAY_OF_YEAR)
}

fun chatTime(t: Long): String {
    if (t <= 0) return ""
    val now = System.currentTimeMillis()
    return when {
        sameDay(t, now) -> clock(t)
        now - t < 6 * 86_400_000L -> android.text.format.DateFormat.format("EEE", t).toString()
        else -> DateFormat.getDateInstance(DateFormat.SHORT).format(Date(t))
    }
}

fun dayLabel(t: Long): String {
    val now = System.currentTimeMillis()
    return when {
        sameDay(t, now) -> "Today"
        sameDay(t, now - 86_400_000L) -> "Yesterday"
        else -> DateFormat.getDateInstance(DateFormat.LONG).format(Date(t))
    }
}

fun isSameDay(a: Long, b: Long) = sameDay(a, b)

fun lastSeen(s: Soul?): String {
    if (s == null) return ""
    if (s.hideSeen) return "last seen recently"
    if (s.online) return "online"
    if (s.seen <= 0) return "last seen a long time ago"
    val ago = System.currentTimeMillis() - s.seen
    return when {
        ago < 60_000 -> "last seen just now"
        ago < 3_600_000 -> "last seen ${ago / 60_000} min ago"
        sameDay(s.seen, System.currentTimeMillis()) -> "last seen today at ${clock(s.seen)}"
        sameDay(s.seen, System.currentTimeMillis() - 86_400_000L) -> "last seen yesterday at ${clock(s.seen)}"
        else -> "last seen " + DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(s.seen))
    }
}

fun dur(sec: Int): String = "%d:%02d".format(sec / 60, sec % 60)

fun sizeText(b: Long): String = when {
    b >= 1024 * 1024 -> "%.1f MB".format(b / 1048576.0)
    b >= 1024 -> "${b / 1024} KB"
    else -> "$b B"
}

fun copyText(ctx: Context, text: String) {
    (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("LinkSouls", text))
}

fun shareText(ctx: Context, text: String) {
    try { ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), "Share").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) { }
}

fun inviteText(me: Soul) = "Message me on LinkSouls in LinkBin. Search for my Soul ID ${prettyId(me.code)}" +
    (if (me.username.isNotBlank()) " or @${me.username}" else "") + ".\nGet LinkBin: https://github.com/black-labs-191/LinkBin/releases/latest"

fun qrBitmap(text: String, px: Int = 640): Bitmap? = try { BarcodeEncoder().encodeBitmap(text, BarcodeFormat.QR_CODE, px, px) } catch (e: Throwable) { null }

/** Copies something picked with the system picker into the cache: file, name, mime. */
fun copyIn(ctx: Context, uri: Uri): Triple<File, String, String>? = try {
    var name = "file"
    ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c -> if (c.moveToFirst()) name = c.getString(0) ?: name }
    val mime = ctx.contentResolver.getType(uri) ?: "application/octet-stream"
    val f = File(ctx.cacheDir, "souls-out/" + System.nanoTime()).apply { parentFile?.mkdirs() }
    ctx.contentResolver.openInputStream(uri)?.use { i -> f.outputStream().use { i.copyTo(it) } }
    Triple(f, name, mime)
} catch (e: Exception) { null }

fun kindFor(mime: String, name: String): String = when {
    mime.startsWith("image/") -> "image"
    mime.startsWith("video/") -> "video"
    mime.startsWith("audio/") -> "audio"
    name.endsWith(".jpg", true) || name.endsWith(".png", true) || name.endsWith(".webp", true) -> "image"
    name.endsWith(".mp4", true) || name.endsWith(".mkv", true) -> "video"
    else -> "file"
}

/** Square, small profile photo as JPEG (kept in Firestore, so under ~60 KB). */
fun avatarBytes(f: File): ByteArray? = try {
    val src = SoulsRepo.loadScaled(f, 640) ?: throw IllegalStateException()
    val s = minOf(src.width, src.height)
    val sq = Bitmap.createBitmap(src, (src.width - s) / 2, (src.height - s) / 2, s, s)
    val out = Bitmap.createScaledBitmap(sq, 256, 256, true)
    java.io.ByteArrayOutputStream().use { out.compress(Bitmap.CompressFormat.JPEG, 80, it); it.toByteArray() }
} catch (e: Throwable) { null }

/** Fingerprint, face or screen lock. Only authentication success opens protected content. */
fun unlock(ctx: Context, title: String, ok: () -> Unit) {
    fun unavailable() {
        android.widget.Toast.makeText(ctx, "Device authentication unavailable. Check your screen lock and try again.", android.widget.Toast.LENGTH_LONG).show()
    }
    val act = ctx as? FragmentActivity
    val auth = BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL
    if (act == null || BiometricManager.from(ctx).canAuthenticate(auth) != BiometricManager.BIOMETRIC_SUCCESS) { unavailable(); return }
    try {
        BiometricPrompt(act, ContextCompat.getMainExecutor(ctx), object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) { ok() }
        }).authenticate(BiometricPrompt.PromptInfo.Builder().setTitle(title).setSubtitle("LinkSouls").setAllowedAuthenticators(auth).build())
    } catch (e: Exception) { unavailable() }
}
