package com.blacklabs.datashelf.ui.souls

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.FilterChip
import com.blacklabs.datashelf.ui.common.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.blacklabs.datashelf.VaultViewModel
import com.blacklabs.datashelf.chat.ChatRepo
import com.blacklabs.datashelf.souls.Soul
import com.blacklabs.datashelf.souls.SoulsLocal
import com.blacklabs.datashelf.souls.SoulsRepo
import com.blacklabs.datashelf.ui.theme.Palettes
import com.blacklabs.datashelf.ui.theme.ThemeEngine
import com.blacklabs.datashelf.ui.theme.ThemeFamilies
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
private fun Title(t: String) = Text(t, Modifier.padding(start = 18.dp, top = 18.dp, bottom = 6.dp), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, fontSize = 13.sp)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Chips(options: List<Pair<String, String>>, value: String, onPick: (String) -> Unit) {
    FlowRow(Modifier.padding(horizontal = 14.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEach { (k, l) -> FilterChip(value == k, { onPick(k) }, label = { Text(l) }) }
    }
}

private fun dirSize(f: File): Long = if (f.isDirectory) f.listFiles()?.sumOf { dirSize(it) } ?: 0L else f.length()

/** LinkSouls settings: look, chats, privacy, alerts, storage and setup. */
@Composable
fun SoulsSettings(vm: VaultViewModel,back:(()->Unit)?=null) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val local = remember(vm) { SoulsLocal(vm.prefs) }
    var bump by remember { mutableIntStateOf(0) }
    fun changed() { bump++ }
    val me = SoulsState.me
    var family by remember(local.theme) { mutableStateOf(local.theme.takeIf { it != "app" && it != "iris" }?.substringBefore('_') ?: "") }
    var wallAsk by remember { mutableStateOf(false) }
    val cache by produceState(0L, bump) { value = withContext(Dispatchers.IO) { listOf("souls", "souls-out", "souls-voice").sumOf { dirSize(File(ctx.cacheDir, it)) } } }
    val wallPhoto = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { u ->
        if (u != null) scope.launch {
            val out = File(ctx.filesDir, "souls_wall_all.jpg")
            val ok = withContext(Dispatchers.IO) { try { ctx.contentResolver.openInputStream(u)?.use { i -> out.outputStream().use { i.copyTo(it) } }; true } catch (e: Exception) { false } }
            if (ok) { local.setWallpaper(null, "photo:" + out.path + "?" + System.currentTimeMillis()); wallAsk = false; changed() }
        }
    }
    Column(Modifier.fillMaxSize()) {
        SoulsTopBar("Customize", "LinkSouls", onBack = { if(back==null) SoulsNav.pop() else back() })
        var section by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("Layouts") }
        LazyRow(contentPadding=PaddingValues(horizontal=12.dp),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
            items(listOf("Layouts","Home","Themes","Bars","Icons","Chats","Privacy","Alerts","Storage","Setup")) { name ->
                FilterChip(section==name,{section=name},label={Text(name)})
            }
        }
        val scroll = androidx.compose.runtime.key(section) { rememberScrollState() }
        Column(Modifier.fillMaxSize().verticalScroll(scroll).navigationBarsPadding().padding(bottom = 40.dp)) {
            when(section) {
                "Layouts" -> SuitePicker(local)
                "Home" -> InboxControls(local)
                "Bars" -> {
                    Title("LinkSouls bars")
                    ShellControls(local)
                }
                "Themes" -> {
                    Title("LinkSouls themes")
                    LookGallery(local) { id -> family = id.substringBefore('_'); local.theme = id }
                    Title("Theme family and colour")
                    Text("Use any LinkBin theme just for LinkSouls.", Modifier.padding(horizontal = 18.dp), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    LazyRow(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item { FilterChip(local.theme == "iris", { local.theme = "iris"; family = ""; changed() }, label = { Text("Iris Light") }) }
                        item { FilterChip(local.theme == "app", { local.theme = "app"; family = ""; changed() }, label = { Text("Same as LinkBin") }) }
                        items(ThemeFamilies) { f ->
                            FilterChip(family == f.key, {
                                family = f.key
                                val pal = local.theme.takeIf { it != "app" }?.substringAfter('_') ?: "teal"
                                local.theme = f.key + "_" + (Palettes.firstOrNull { it.key == pal }?.key ?: "teal"); changed()
                            }, label = { Text(f.label) })
                        }
                    }
                    if (family.isNotBlank()) LazyRow(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(Palettes) { p ->
                            val id = family + "_" + p.key
                            val spec = remember(id) { ThemeEngine.byId(id) }
                            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { local.theme = id; changed() }) {
                                Box(
                                    Modifier.size(width = 58.dp, height = 74.dp).clip(RoundedCornerShape(14.dp)).background(Brush.linearGradient(if (spec.bg.size > 1) spec.bg else spec.bg + spec.accent))
                                        .border(if (local.theme == id) 3.dp else 1.dp, if (local.theme == id) MaterialTheme.colorScheme.primary else Color.Black.copy(alpha = 0.1f), RoundedCornerShape(14.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Box(Modifier.size(width = 30.dp, height = 10.dp).clip(RoundedCornerShape(5.dp)).background(spec.card))
                                        Box(Modifier.size(width = 30.dp, height = 10.dp).clip(RoundedCornerShape(5.dp)).background(spec.accent))
                                    }
                                    if (local.theme == id) Icon(Icons.Rounded.Check, null, Modifier.align(Alignment.TopEnd).padding(4.dp).size(16.dp), tint = spec.accent)
                                }
                                Text(p.name, fontSize = 11.sp)
                            }
                        }
                    }

                    Title("Outgoing messages")
                    InkPicker(local)
                }
                "Icons" -> {
                    SoulsCard { IconEditor(local) }
                    Title("LinkBin bottom bar")
                    SoulsCard { BarGallery(vm) }
                }
                "Chats" -> {
                    Title("Chat home")
                    SoulsCard {
                        Chips(listOf("comfy" to "Two lines", "compact" to "Compact", "cards" to "Cards"),local.listStyle) { local.listStyle=it }
                    }

                    Title("Chats")
                    SoulsCard {
                        InfoRow(Icons.Rounded.Wallpaper, "Chat wallpaper", "For all chats (each chat can have its own from its ⋮ menu)") { wallAsk = true }
                        Text("Message bubbles", Modifier.padding(start = 16.dp, top = 6.dp), fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        Chips(listOf("tail" to "With tail", "round" to "Round", "square" to "Square", "pill" to "Pill"), local.bubble) { local.bubble = it; changed() }
                        Text("Text size", Modifier.padding(start = 16.dp, top = 6.dp), fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        Chips(listOf("s" to "Small", "m" to "Normal", "l" to "Large", "xl" to "Huge"), local.textSize) { local.textSize = it; changed() }
                        OutlinedTextField(local.replies, { local.replies=it.take(2000) }, label={Text("Quick replies · one per line")},
                            modifier=Modifier.fillMaxWidth().padding(horizontal=14.dp,vertical=6.dp), maxLines=6)
                        SwitchRow("Enter key sends", null, local.enterSends) { local.enterSends = it; changed() }
                        SwitchRow("Swipe right to reply", null, local.swipeReply) { local.swipeReply = it; changed() }
                        SwitchRow("Load photos automatically", "Off saves data: tap a photo to load it", local.autoPhotos) { local.autoPhotos = it; changed() }
                        var quick by remember { mutableStateOf(local.quick.joinToString(" ")) }
                        OutlinedTextField(
                            quick, { quick = it; local.quick = it.split(' ').filter { e -> e.isNotBlank() }.take(7) },
                            label = { Text("Quick reactions (first one is double-tap)") }, singleLine = true, modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                }
                "Privacy" -> {
                    Title("Privacy and security")
                    SoulsCard {
                        if (me != null) SwitchRow("Hide my last seen", "Others see \"last seen recently\"", me.hideSeen) { v ->
                            vm.launchSafe { SoulsRepo.saveProfile(me.name, me.bio, v); SoulsRepo.user(me.uid, fresh = true)?.let { SoulsState.me = it } }
                        }
                        SwitchRow("Read receipts", "Turn off and people won't see the blue ticks from you", local.receipts) { local.receipts = it; changed() }
                        SwitchRow("Show when I'm typing", null, local.typing) { local.typing = it; changed() }
                        SwitchRow("Lock LinkSouls", "Ask for fingerprint, face or screen lock to open", local.lockAll) { v ->
                            unlock(ctx, if (v) "Turn on LinkSouls lock" else "Turn off LinkSouls lock") { local.lockAll = v; SoulsState.unlocked = true; changed() }
                        }
                        val blocked = local.blocked().filter { it.isNotBlank() }
                        InfoRow(Icons.Rounded.Block, "Blocked people", if (blocked.isEmpty()) "No one" else "${blocked.size} blocked · tap a name to unblock")
                        blocked.forEach { id ->
                            val s by produceState<Soul?>(null, id) { value = SoulsRepo.user(id) }
                            InfoRow(null, s?.name ?: "…", "Tap to unblock") { local.toggleBlock(id); changed() }
                        }
                    }
                }
                "Alerts" -> {
                    Title("Notifications")
                    SoulsCard {
                        SwitchRow("New message alerts", "Instantly while LinkBin is open, about every 15 minutes otherwise (free plan)", local.notify) { local.notify = it; changed() }
                        SwitchRow("Show message text", "Turn off to show just \"New message\"", local.preview) { local.preview = it; changed() }
                    }
                }
                "Storage" -> {
                    Title("Data and storage")
                    SoulsCard {
                        InfoRow(Icons.Rounded.CleaningServices, "Clear LinkSouls cache", "${sizeText(cache)} of downloaded photos, videos and files · they download again when opened") {
                            listOf("souls", "souls-out", "souls-voice").forEach { File(ctx.cacheDir, it).deleteRecursively() }; changed(); vm.say("Cache cleared")
                        }
                        Text("Free plan: each file can be up to 10 MB. Photos are shrunk before sending.", Modifier.padding(horizontal = 16.dp, vertical = 6.dp), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                "Setup" -> {
                    Title("Setup (for the app owner)")
                    SoulsCard {
                        InfoRow(Icons.Rounded.CloudDone, "Check connection", SoulsState.setup ?: if (SoulsState.checked) "Connected" else "Checking…") {
                            vm.launchSafe { SoulsState.setup = ChatRepo.check(); vm.say(SoulsState.setup ?: "LinkSouls is connected and ready") }
                        }
                        InfoRow(Icons.Rounded.ContentCopy, "Copy database rules", "Paste in Firebase → Firestore Database → Rules → Publish") { copyText(ctx, SoulsRepo.RULES); vm.say("Rules copied") }
                        InfoRow(Icons.Rounded.OpenInNew, "Open Firebase console", null) {
                            if (!com.blacklabs.datashelf.ui.web.WebAddons.openChromeTab(ctx, ChatRepo.consoleUrl())) vm.openWeb(ChatRepo.consoleUrl())
                        }
                    }

                    Column(Modifier.fillMaxWidth().padding(top = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("LinkSouls", Modifier.padding(top = 8.dp), fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
                        Text("Chats, groups, channels and stories inside LinkBin.\nVoice and video calls are coming in a later update.", textAlign = TextAlign.Center, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
    if (wallAsk) WallpaperDialog(vm.prefs.custom("souls.wall", if(local.mint) "mint leaves" else "doodle").substringBefore('?'), onPhoto = { wallPhoto.launch("image/*") }, onClose = { wallAsk = false }) { k -> local.setWallpaper(null, k); changed() }
}
