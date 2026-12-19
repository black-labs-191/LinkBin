package com.blacklabs.datashelf.ui.souls

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.CircularProgressIndicator
import com.blacklabs.datashelf.ui.common.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.blacklabs.datashelf.VaultViewModel
import com.blacklabs.datashelf.souls.SoulChat
import com.blacklabs.datashelf.souls.SoulMsg
import com.blacklabs.datashelf.souls.SoulPlayer
import com.blacklabs.datashelf.souls.SoulsLocal
import com.blacklabs.datashelf.souls.SoulsRepo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

private val URL = Regex("""(https?://[^\s]+|www\.[^\s]+)""", RegexOption.IGNORE_CASE)

fun firstUrl(text: String): String? = URL.find(text)?.value?.trimEnd('.', ',', ')', '!', '?')?.let { if (it.startsWith("www.", true)) "https://$it" else it }

/** Only emoji (1–3): shown big, like a sticker. */
fun isJumbo(text: String): Boolean {
    val t = text.trim()
    if (t.isEmpty() || t.length > 16 || t.any { it.isLetterOrDigit() || it.isWhitespace() }) return false
    var count = 0
    var i = 0
    while (i < t.length) {
        val cp = t.codePointAt(i)
        if (cp >= 0x1F000 || cp in 0x2600..0x27BF || cp in 0x2190..0x21FF || cp in 0x2B00..0x2BFF) count++
        else if (cp != 0x200D && cp != 0xFE0F && cp !in 0x1F3FB..0x1F3FF) return false
        i += Character.charCount(cp)
    }
    return count in 1..3
}

fun bubbleShape(style: String, mine: Boolean, last: Boolean): Shape {
    val big = when (style) { "square" -> 8.dp; "pill" -> 24.dp; else -> 18.dp }
    val small = if (style == "tail" && last) 4.dp else big
    return if (mine) RoundedCornerShape(big, big, small, big) else RoundedCornerShape(big, big, big, small)
}

fun textSizeFor(k: String) = when (k) { "s" -> 14.sp; "l" -> 18.sp; "xl" -> 20.sp; else -> 16.sp }

private data class Attachment(val file: File? = null, val loading: Boolean = false, val failed: Boolean = false)

@Composable
private fun rememberAttachment(chatId: String, m: SoulMsg, load: Boolean, attempt: Int): Attachment {
    val ctx = LocalContext.current
    var state by remember(chatId, m.id, m.uploading, m.deleted, m.parts, m.fileSize, load, attempt) {
        mutableStateOf(Attachment(loading = load && !m.uploading && !m.deleted && m.hasFile))
    }
    LaunchedEffect(chatId, m.id, m.uploading, m.deleted, m.parts, m.fileSize, load, attempt) {
        if (m.hasFile && !m.uploading && !m.deleted) {
            val file = if (load) SoulsRepo.file(ctx, chatId, m) else SoulsRepo.cached(ctx, chatId, m)
            state = Attachment(file, failed = load && file == null)
        }
    }
    return state
}

@Composable
private fun decoded(f: File?, max: Int): ImageBitmap? {
    val b by produceState<ImageBitmap?>(null, f?.path) {
        value = f?.let { file -> withContext(Dispatchers.IO) { SoulsRepo.loadScaled(file, max)?.asImageBitmap() } }
    }
    return b
}

/** One message: bubble, reply quote, reactions; swipe right to reply, hold for options, double-tap for ❤️. */
@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun MessageBubble(
    vm: VaultViewModel, chat: SoulChat?, chatId: String, m: SoulMsg, mine: Boolean, local: SoulsLocal,
    firstInRun: Boolean, lastInRun: Boolean, selected: Boolean, highlight: Boolean,
    onTap: () -> Unit, onLong: () -> Unit, onDouble: () -> Unit, onReply: () -> Unit, onQuote: (String) -> Unit,
    onOpenMedia: (SoulMsg, File) -> Unit, onUser: (String) -> Unit, menu: @Composable () -> Unit
) {
    val uid = SoulsState.uid ?: ""
    val ctx = LocalContext.current
    val density = LocalDensity.current
    if (m.kind == "system") {
        Box(Modifier.fillMaxWidth().padding(vertical = 6.dp), contentAlignment = Alignment.Center) {
            Surface(shape = RoundedCornerShape(50), color = Color.Black.copy(alpha = 0.28f)) {
                Text(m.text, Modifier.padding(horizontal = 12.dp, vertical = 4.dp), color = Color.White, fontSize = 12.sp)
            }
        }
        return
    }
    val group = chat != null && (chat.isGroup)
    val channel = chat?.isChannel == true
    val showName = (group && !mine && firstInRun) || (channel && firstInRun)
    val jumbo = m.kind == "text" && !m.deleted && isJumbo(m.text) && m.text.codePointCount(0,m.text.length)<=3
    val media = !m.deleted && (m.kind == "image" || m.kind == "video")
    val accent = messageInk(local,chatId)
    val bubbleColor = when {
        jumbo -> if(mine) accent else MaterialTheme.colorScheme.surface
        mine -> accent
        else -> MaterialTheme.colorScheme.surface
    }
    val fg = when {
        mine -> if (accent.luminance() > 0.179f) Color.Black else Color.White
        else -> MaterialTheme.colorScheme.onSurface
    }
    val sub = fg.copy(alpha = if(local.mint) 0.88f else 0.65f)
    val shape = bubbleShape(local.bubble, mine, lastInRun)
    var dx by remember { mutableFloatStateOf(0f) }
    val limit = with(density) { 80.dp.toPx() }
    val drag = rememberDraggableState { d -> if (local.swipeReply) dx = (dx + d).coerceIn(0f, limit) }

    Row(
        Modifier.fillMaxWidth()
            .background(if (selected) accent.copy(alpha = 0.18f) else if (highlight) accent.copy(alpha = 0.10f) else Color.Transparent)
            .padding(start = 8.dp, end = 8.dp, top = if (firstInRun) 5.dp else 1.dp, bottom = 1.dp),
        horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Bottom
    ) {
        if (selected) Icon(Icons.Rounded.CheckCircle, null, Modifier.padding(end = 6.dp).size(20.dp).align(Alignment.CenterVertically), tint = accent)
        if (group && !mine) {
            if (lastInRun) Box(Modifier.padding(end = 6.dp).clickable { onUser(m.from) }) { SoulAvatar(m.fromName, chat?.photos?.get(m.from) ?: "", null, 32.dp) }
            else Spacer(Modifier.width(38.dp))
        }
        Box(Modifier.offset { IntOffset(dx.roundToInt(), 0) }) {
            if (dx > 8f) Icon(
                Icons.AutoMirrored.Rounded.Reply, null,
                Modifier.align(Alignment.CenterStart).offset { IntOffset(-dx.roundToInt() + 4, 0) }.size(26.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.2f)).padding(4.dp),
                tint = Color.White
            )
            Column(horizontalAlignment = if (mine) Alignment.End else Alignment.Start) {
                Column(
                    Modifier.widthIn(min = 76.dp, max = (androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp * .80f).dp.coerceAtMost(420.dp)).clip(shape).background(bubbleColor)
                        .draggable(drag, Orientation.Horizontal, onDragStopped = { if (dx >= limit * 0.8f) onReply(); dx = 0f })
                        .combinedClickable(onLongClick = onLong, onDoubleClick = onDouble, onClick = onTap)
                        .padding(horizontal=if(media && m.text.isBlank()) 8.dp else if(local.bubble=="pill") 19.dp else 14.dp,vertical=10.dp)
                ) {
                    if (showName) Text(
                        if (channel) chat?.titleFor(uid) ?: m.fromName else m.fromName, color = if (mine) sub else avatarColor(m.fromName),
                        fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.padding(bottom = 2.dp).clickable { if (!channel) onUser(m.from) }
                    )
                    if (m.fwd.isNotBlank()) Text("Forwarded from ${m.fwd}", color = if (mine) sub else accent, fontSize = 12.sp, fontStyle = FontStyle.Italic, modifier = Modifier.padding(bottom = 3.dp))
                    if (m.replyId.isNotBlank() && !m.deleted) Row(
                        Modifier.padding(bottom = 5.dp).clip(RoundedCornerShape(8.dp)).background(fg.copy(alpha = 0.10f)).clickable { onQuote(m.replyId) }.heightIn(min = 38.dp)
                    ) {
                        Box(Modifier.width(3.dp).height(42.dp).background(if (mine) fg else avatarColor(m.replyName)))
                        Column(Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
                            Text(m.replyName, color = if (mine) fg else avatarColor(m.replyName), fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1)
                            Text(m.replyText, color = sub, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    BubbleBody(vm, chatId, m, mine, local, fg, sub, jumbo, onOpenMedia, onUser)
                    Row(Modifier.align(Alignment.End).padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (!m.deleted && m.id in local.stars(chatId)) Text("★ ",color=fg,fontSize=12.sp)
                        if (m.edited > 0 && !m.deleted) Text("edited ", color = sub, fontSize = 11.sp)
                        Text(clock(m.at), color = sub, fontSize = if(local.mint) 12.sp else 11.sp)
                        if (mine && chat != null && !chat.isSaved && !chat.isChannel) {
                            val seen = local.receipts && chat.seenByAny(uid, m.at)
                            Icon(
                                when { m.uploading -> Icons.Rounded.Schedule; seen -> Icons.Rounded.DoneAll; else -> Icons.Rounded.Done },
                                null, Modifier.padding(start = 3.dp).size(15.dp),
                                tint = if (seen) (if (mine && accent.luminance() < 0.55f) Color(0xFF9FE3FF) else Color(0xFF1E88E5)) else sub
                            )
                        }
                    }
                }
                if (m.reactions.isNotEmpty() && !m.deleted) FlowRow(
                    Modifier.padding(top = 2.dp).widthIn(max = 300.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    m.reactions.values.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.forEach { (emoji, n) ->
                        val mineR = m.reactions[uid] == emoji
                        Surface(
                            shape = RoundedCornerShape(50), color = if (mineR) accent.copy(alpha = 0.25f) else MaterialTheme.colorScheme.surface,
                            modifier = Modifier.border(1.dp, if (mineR) accent else Color.Transparent, RoundedCornerShape(50))
                                .clickable { vm.launchSafe { SoulsRepo.react(chatId, m, emoji) } }
                        ) { Text(if (n > 1) "$emoji $n" else emoji, Modifier.padding(horizontal = 8.dp, vertical = 2.dp), fontSize = 13.sp) }
                    }
                }
            }
            menu()
        }
    }
}

@Composable
private fun BubbleBody(
    vm: VaultViewModel, chatId: String, m: SoulMsg, mine: Boolean, local: SoulsLocal, fg: Color, sub: Color, jumbo: Boolean,
    onOpenMedia: (SoulMsg, File) -> Unit, onUser: (String) -> Unit
) {
    val ctx = LocalContext.current
    val size = textSizeFor(local.textSize)
    if (m.deleted) { Text("🚫 This message was deleted", color = sub, fontStyle = FontStyle.Italic, fontSize = 14.sp,lineHeight=21.sp,modifier=Modifier.padding(end=3.dp)); return }
    when (m.kind) {
        "image", "video" -> MediaThumb(chatId, m, local, onOpenMedia)
        "voice", "audio" -> VoiceBar(chatId, m, if(local.mint && !mine) Color(0xFF00796F) else fg, sub)
        "file" -> FileCard(vm, chatId, m, fg, sub)
        "folder" -> {
            val lines = m.text.lines()
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Folder, null, tint = fg)
                Text(lines.firstOrNull() ?: "Folder", color = fg, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 6.dp))
            }
            lines.drop(1).take(8).forEach { l -> Text("• " + l.substringBefore(" | "), color = fg, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            if (lines.size > 9) Text("+${lines.size - 9} more", color = sub, fontSize = 12.sp)
            Text("Save all to LinkBin", color = fg, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp).clip(RoundedCornerShape(8.dp)).background(fg.copy(alpha = 0.12f)).clickable {
                val items = lines.drop(1).mapNotNull { l -> l.split(" | ").takeIf { it.size >= 2 }?.let { it[0] to it[1] } }
                vm.saveLinks(items, lines.firstOrNull() ?: "Shared folder")
            }.padding(horizontal = 10.dp, vertical = 6.dp))
        }
        "link" -> LinkCard(vm, m.text.ifBlank { m.url }, m.url, fg, sub)
        "location" -> Column(Modifier.clickable { openMap(ctx, m.lat, m.lng) }) {
            Box(Modifier.width(240.dp).height(120.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFFDDEFE3)), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.LocationOn, null, Modifier.size(44.dp), tint = Color(0xFFE53935))
            }
            Text(m.text.ifBlank { "📍 Location" }, color = fg, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 4.dp))
            Text("%.5f, %.5f · tap to open map".format(m.lat, m.lng), color = sub, fontSize = 12.sp)
        }
        "contact" -> Row(Modifier.clickable { if (m.url.isNotBlank()) onUser(m.url) }, verticalAlignment = Alignment.CenterVertically) {
            SoulAvatar(m.text, "", null, 44.dp)
            Column(Modifier.padding(start = 10.dp)) {
                Text(m.text, color = fg, fontWeight = FontWeight.Bold)
                Text("Soul ID " + prettyId(m.fileName) + " · tap to message", color = sub, fontSize = 12.sp)
            }
        }
        "poll" -> PollBody(vm, chatId, m, fg, sub)
        "sticker" -> Text(m.text, fontSize = 64.sp)
        else -> {
            if (jumbo) Text(m.text, color=fg,fontSize=36.sp,lineHeight=50.sp,softWrap=true)
            else Text(m.text, color = fg, modifier=Modifier.padding(vertical=2.dp),softWrap=true,overflow=TextOverflow.Clip,fontSize = size, lineHeight = size * 1.45f)
            firstUrl(m.text)?.let { u -> LinkCard(vm, null, u, fg, sub) }
        }
    }
    if ((m.kind == "image" || m.kind == "video" || m.kind == "file" || m.kind == "audio") && m.text.isNotBlank())
        Text(m.text, color = fg, fontSize = size, modifier = Modifier.padding(start = 6.dp, end = 6.dp, top = 6.dp))
}

fun openMap(ctx: Context, lat: Double, lng: Double) {
    try { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("geo:$lat,$lng?q=$lat,$lng")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    catch (e: Exception) { try { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://maps.google.com/?q=$lat,$lng")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) { } }
}

@Composable
private fun LinkCard(vm: VaultViewModel, title: String?, url: String, fg: Color, sub: Color) {
    val host = try { Uri.parse(url).host?.removePrefix("www.") ?: url } catch (e: Exception) { url }
    Row(
        Modifier.padding(top = 6.dp).widthIn(max = 280.dp).clip(RoundedCornerShape(10.dp)).background(fg.copy(alpha = 0.10f)).clickable { vm.openWeb(url) }.padding(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(34.dp).clip(RoundedCornerShape(8.dp)).background(fg.copy(alpha = 0.15f)), contentAlignment = Alignment.Center) {
            coil.compose.AsyncImage("https://www.google.com/s2/favicons?sz=64&domain=$host", null, Modifier.size(20.dp))
            Icon(Icons.Rounded.Link, null, tint = fg.copy(alpha = 0.3f), modifier = Modifier.size(14.dp))
        }
        Column(Modifier.padding(start = 8.dp)) {
            Text(title ?: host, color = fg, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(if (title != null) host else url, color = sub, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun MediaThumb(chatId: String, m: SoulMsg, local: SoulsLocal, onOpen: (SoulMsg, File) -> Unit) {
    var attempt by remember(chatId, m.id) { mutableIntStateOf(0) }
    val transfer = rememberAttachment(chatId, m, attempt > 0 || (m.kind == "image" && local.autoPhotos), attempt)
    val f = transfer.file
    val full = if (m.kind == "image") decoded(f, 1080) else null
    val thumb = bytesImage(m.thumb)
    val ratio = if (m.w > 0 && m.h > 0) (m.w.toFloat() / m.h).coerceIn(0.5f, 2.2f) else 1.3f
    Box(
        Modifier.width(260.dp).aspectRatio(ratio).heightIn(max = 340.dp).clip(RoundedCornerShape(14.dp)).background(Color.Black.copy(alpha = 0.25f))
            .clickable(enabled = !m.uploading && !transfer.loading) { if (f != null) onOpen(m, f) else attempt++ },
        contentAlignment = Alignment.Center
    ) {
        val img = full ?: thumb
        if (img != null) Image(img, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        when {
            m.uploading -> CircularProgressIndicator(Modifier.size(36.dp), color = Color.White, strokeWidth = 3.dp)
            transfer.loading -> CircularProgressIndicator(Modifier.size(36.dp), color = Color.White, strokeWidth = 3.dp)
            f == null -> Surface(shape = RoundedCornerShape(50), color = Color.Black.copy(alpha = 0.5f)) {
                Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Download, null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Text(if (transfer.failed) " Retry" else " " + sizeText(m.fileSize), color = Color.White, fontSize = 12.sp)
                }
            }
            m.kind == "video" -> Box(Modifier.size(52.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.5f)), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.PlayArrow, "Play", tint = Color.White, modifier = Modifier.size(34.dp))
            }
        }
        if (m.kind == "video" && m.dur > 0) Surface(Modifier.align(Alignment.TopStart).padding(6.dp), shape = RoundedCornerShape(6.dp), color = Color.Black.copy(alpha = 0.5f)) {
            Text(dur(m.dur), Modifier.padding(horizontal = 6.dp, vertical = 2.dp), color = Color.White, fontSize = 11.sp)
        }
    }
}

@Composable
private fun VoiceBar(chatId: String, m: SoulMsg, fg: Color, sub: Color) {
    var want by remember(chatId, m.id) { mutableStateOf(false) }
    var attempt by remember(chatId, m.id) { mutableIntStateOf(0) }
    val transfer = rememberAttachment(chatId, m, attempt > 0 || m.kind == "voice", attempt)
    val f = transfer.file
    val playing = SoulPlayer.playing == m.id
    var pos by remember { mutableIntStateOf(0) }
    LaunchedEffect(playing) { while (playing) { SoulPlayer.tick(); pos = SoulPlayer.position(); delay(200) } }
    LaunchedEffect(want, f) { if (want && f != null && SoulPlayer.playing != m.id) { want = false; SoulPlayer.toggle(m.id, f) } }
    Row(Modifier.widthIn(min = 200.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(44.dp).clip(CircleShape).background(fg.copy(alpha = 0.16f)).clickable(enabled = !m.uploading) {
                if (f != null) SoulPlayer.toggle(m.id, f)
                else {
                    want = true
                    if (!transfer.loading) attempt++
                }
            },
            contentAlignment = Alignment.Center
        ) {
            when {
                m.uploading || (want && transfer.loading) -> CircularProgressIndicator(Modifier.size(22.dp), color = fg, strokeWidth = 2.dp)
                transfer.failed -> Icon(Icons.Rounded.Download, "Retry download", tint = fg)
                else -> Icon(if (playing) Icons.Rounded.Pause else if (m.kind == "audio") Icons.Rounded.Audiotrack else Icons.Rounded.PlayArrow, null, tint = fg)
            }
        }
        Column(Modifier.padding(start = 10.dp).width(150.dp)) {
            if (m.kind == "audio") Text(m.fileName, color = fg, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            else Waves(m.id, if (playing) SoulPlayer.progress else 0f, fg)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (transfer.failed) "Tap to retry" else if (playing) dur(pos) else if (m.dur > 0) dur(m.dur) else sizeText(m.fileSize), color = sub, fontSize = 11.sp)
                if (playing) Text(
                    "  ${SoulPlayer.speed.toString().removeSuffix(".0")}×", color = fg, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable { SoulPlayer.cycleSpeed() }
                )
            }
        }
    }
}

/** Voice-note bars (made from the message id, so they always look the same). */
@Composable
private fun Waves(seed: String, progress: Float, color: Color) {
    val bars = remember(seed) { val r = java.util.Random(seed.hashCode().toLong()); List(28) { 0.25f + r.nextFloat() * 0.75f } }
    Row(Modifier.height(26.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        bars.forEachIndexed { i, h ->
            Box(Modifier.width(3.dp).fillMaxHeight(h).clip(RoundedCornerShape(2.dp)).background(if (i / 28f <= progress && progress > 0f) color else color.copy(alpha = 0.4f)))
        }
    }
}

@Composable
private fun FileCard(vm: VaultViewModel, chatId: String, m: SoulMsg, fg: Color, sub: Color) {
    val ctx = LocalContext.current
    var busy by remember { mutableStateOf(false) }
    Row(
        Modifier.widthIn(min = 200.dp).clickable(enabled = !m.uploading && !busy) {
            busy = true
            vm.launchSafe {
                val f = SoulsRepo.namedCopy(ctx, chatId, m)
                busy = false
                if (f == null || !com.blacklabs.datashelf.explorer.FileOps.openWith(ctx, f)) vm.say("Can't open this file")
            }
        },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(46.dp).clip(RoundedCornerShape(12.dp)).background(fg.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
            if (busy || m.uploading) CircularProgressIndicator(Modifier.size(22.dp), color = fg, strokeWidth = 2.dp)
            else Icon(Icons.Rounded.InsertDriveFile, null, tint = fg)
        }
        Column(Modifier.padding(start = 10.dp)) {
            Text(m.fileName, color = fg, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis, fontSize = 14.sp)
            Text(if (m.uploading) "Sending…" else sizeText(m.fileSize) + " · " + m.fileName.substringAfterLast('.', "file").uppercase(), color = sub, fontSize = 12.sp)
        }
    }
}

@Composable
private fun PollBody(vm: VaultViewModel, chatId: String, m: SoulMsg, fg: Color, sub: Color) {
    val uid = SoulsState.uid ?: ""
    val total = m.votes.size
    val mine = m.votes[uid]?.toInt()
    Column(Modifier.widthIn(min = 230.dp)) {
        Text(m.text, color = fg, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Text(if (total == 0) "Poll · no votes yet" else "Poll · $total vote${if (total == 1) "" else "s"}", color = sub, fontSize = 12.sp, modifier = Modifier.padding(bottom = 6.dp))
        m.options.forEachIndexed { i, o ->
            val n = m.votes.values.count { it.toInt() == i }
            val p = if (total > 0) n / total.toFloat() else 0f
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable { vm.launchSafe { SoulsRepo.vote(chatId, m, i) } }.padding(vertical = 5.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(if (mine == i) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked, null, tint = fg, modifier = Modifier.size(18.dp))
                    Text(o, color = fg, modifier = Modifier.weight(1f).padding(start = 6.dp), fontSize = 14.sp)
                    if (mine != null) Text("${(p * 100).roundToInt()}%", color = fg, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
                if (mine != null) LinearProgressIndicator(
                    progress = { p }, modifier = Modifier.fillMaxWidth().padding(top = 4.dp, start = 24.dp).height(5.dp).clip(RoundedCornerShape(3.dp)),
                    color = fg, trackColor = fg.copy(alpha = 0.18f)
                )
            }
        }
    }
}

/** Date chip between days. */
@Composable
fun DayChip(t: Long) {
    Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
        Surface(shape = RoundedCornerShape(50), color = Color.Black.copy(alpha = 0.30f)) {
            Text(dayLabel(t), Modifier.padding(horizontal = 12.dp, vertical = 4.dp), color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
        }
    }
}

/** The picture behind messages. */
@Composable
fun ChatWallpaper(key: String, modifier: Modifier = Modifier.fillMaxSize()) {
    val look = com.blacklabs.datashelf.ui.theme.LocalLook.current
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.4f
    when {
        key == "mint leaves" -> MintLeaves(modifier)
        key == "theme" -> com.blacklabs.datashelf.ui.theme.ThemeBackground(look, modifier)
        key.startsWith("photo:") -> {
            val p = key.removePrefix("photo:")
            val img = remember(p) { try { BitmapFactory.decodeFile(p)?.asImageBitmap() } catch (e: Throwable) { null } }
            if (img != null) Image(img, null, modifier, contentScale = ContentScale.Crop) else Box(modifier.background(MaterialTheme.colorScheme.background))
        }
        key == "plain" -> Box(modifier.background(MaterialTheme.colorScheme.background))
        else -> {
            val base = WallColors[key] ?: (if (dark) Color(0xFF0E1621) else Color(0xFFDCE8D6))
            val ink = if (base.luminance() < 0.4f) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.07f)
            val tint = MaterialTheme.colorScheme.primary
            androidx.compose.foundation.Canvas(modifier) {
                drawRect(androidx.compose.ui.graphics.Brush.linearGradient(listOf(base, androidx.compose.ui.graphics.lerp(base, tint, 0.12f))))
                val step = 64.dp.toPx()
                var row = 0
                var y = 0f
                while (y < size.height + step) {
                    var x = if (row % 2 == 0) 0f else step / 2
                    while (x < size.width + step) {
                        when ((row * 7 + (x / step).toInt() * 3) % 4) {
                            0 -> drawCircle(ink, 6.dp.toPx(), androidx.compose.ui.geometry.Offset(x, y), style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx()))
                            1 -> drawRoundRect(ink, androidx.compose.ui.geometry.Offset(x - 6.dp.toPx(), y - 6.dp.toPx()), androidx.compose.ui.geometry.Size(12.dp.toPx(), 12.dp.toPx()), androidx.compose.ui.geometry.CornerRadius(3.dp.toPx()), style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx()))
                            2 -> drawLine(ink, androidx.compose.ui.geometry.Offset(x - 7.dp.toPx(), y + 5.dp.toPx()), androidx.compose.ui.geometry.Offset(x + 7.dp.toPx(), y - 5.dp.toPx()), 2.dp.toPx())
                            else -> drawCircle(ink, 2.5.dp.toPx(), androidx.compose.ui.geometry.Offset(x, y))
                        }
                        x += step
                    }
                    y += step * 0.8f; row++
                }
            }
        }
    }
}

val WallColors = mapOf(
    "doodle" to Color(0xFFDCE8D6), "sky" to Color(0xFFD6E9F8), "mint" to Color(0xFFD5F2E6), "peach" to Color(0xFFFBE3D3),
    "lavender" to Color(0xFFE6DFF8), "sand" to Color(0xFFF1E7D2), "rose" to Color(0xFFF8DDE6), "night" to Color(0xFF0E1621),
    "ocean" to Color(0xFF0B2A3C), "forest" to Color(0xFF13261C), "plum" to Color(0xFF261530), "amoled" to Color(0xFF000000)
)
