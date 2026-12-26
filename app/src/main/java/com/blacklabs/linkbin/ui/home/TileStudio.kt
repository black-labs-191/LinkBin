package com.blacklabs.linkbin.ui.home

import com.blacklabs.linkbin.ui.common.ToolPill
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.blacklabs.linkbin.PinAsk
import com.blacklabs.linkbin.VaultViewModel
import com.blacklabs.linkbin.data.Prefs
import com.blacklabs.linkbin.ui.common.AlertDialog
import com.blacklabs.linkbin.ui.settings.TileNames
import com.blacklabs.linkbin.ui.theme.*

internal val LocalTileHold = compositionLocalOf<(() -> Unit)?> { null }

private fun rawStyle(prefs: Prefs, key: String) = when (key) {
    "tile.all" -> prefs.homeTileStyle
    "pin.style", "bubble.sent", "bubble.received" -> prefs.custom(key, "theme")
    else -> prefs.custom(key, "inherit")
}

internal fun preferredStyle(prefs: Prefs, key: String): String {
    val value = rawStyle(prefs, key)
    if (value != "inherit") return value
    return if (key.startsWith("tile.")) prefs.homeTileStyle else prefs.custom("pin.style", "theme")
}

@Composable
fun StylePicker(prefs: Prefs, initial: String = "tile.all", close: () -> Unit) {
    val groups = listOf("Tiles", "Pinned", "Chat")
    val targets = listOf(
        listOf("tile.all" to "All tiles") + TileNames.map { "tile." + it.first to it.second.substringBefore(" (") },
        listOf("pin.style" to "All shortcuts") + HomePins.list(prefs).map { "pin.style." + it.target to it.label },
        listOf("bubble.sent" to "Sent", "bubble.received" to "Received") +
            if (initial.startsWith("bubble.message.")) listOf(initial to "This message") else emptyList()
    )
    var target by rememberSaveable { mutableStateOf(initial) }
    val group = targets.indexOfFirst { list -> list.any { it.first == target } }.coerceAtLeast(0)
    val selected = rawStyle(prefs, target)
    val individual = target.startsWith("bubble.message.") || target.startsWith("pin.style.") || (target.startsWith("tile.") && target != "tile.all")
    fun save(value: String) {
        if (target == "tile.all") prefs.saveHomeTileStyle(value) else prefs.saveCustom(target, value)
    }
    val look = LocalLook.current
    Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.safeDrawingPadding().padding(horizontal = 16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Tile & bubble styles", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                    TextButton(onClick = close) { Text("Done") }
                }
                TabRow(selectedTabIndex = group) {
                    groups.forEachIndexed { i, label ->
                        Tab(group == i, { target = targets[i].first().first }, text = { Text(label) })
                    }
                }
                key(group) {
                    val row = rememberLazyListState(targets[group].indexOfFirst { it.first == target }.coerceAtLeast(0))
                    LazyRow(state = row, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(targets[group]) { (id, label) ->
                            ToolPill(target == id, { target = id }, label = { Text(label) })
                        }
                    }
                }
                val fallback = if (individual) "inherit" else "theme"
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(Studio.choices.firstOrNull { it.first == selected }?.second ?: when (selected) {
                        "inherit" -> "Following default"
                        "theme" -> "Original style"
                        else -> selected.replaceFirstChar { it.uppercase() }
                    }, Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                    TextButton(onClick = { save(fallback) }) { Text(if (individual) "Use default" else "Reset") }
                }
                val sample = Studio.parse(selected)
                val shape = sample?.shape ?: MaterialTheme.shapes.medium
                Box(Modifier.fillMaxWidth().height(56.dp).clip(shape).background(tileLook(look, Cat.LINKS, selected).bg)
                    .ornament(sample, look.accent), Alignment.Center) {
                    Text(when (group) { 1 -> "Pinned shortcut"; 2 -> "Hello from Chat"; else -> "Web Links" }, fontWeight = FontWeight.Bold)
                }
                LazyVerticalGrid(GridCells.Adaptive(145.dp), Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(vertical = 10.dp)) {
                    items(Studio.choices, key = { it.first }) { (id, name) ->
                        val art = Studio.parse(id)!!
                        val active = selected == id
                        val ink = if (active) MaterialTheme.colorScheme.primary else look.text
                        val tile = tileLook(look, Cat.LINKS, id)
                        Box(Modifier.fillMaxWidth().height(86.dp).clip(art.shape).background(tile.bg)
                            .border(if (active) 3.dp else 1.dp, if (active) ink else look.accent.copy(.36f), art.shape)
                            .ornament(art, look.accent).clickable { save(id) }.padding(12.dp), Alignment.Center) {
                            Text((if (active) "✓ " else "") + name, color = ink, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
        }
    }
}

private val tileTargets = mapOf(
    "files" to "kinds:pdf,doc,sheet,image,video,audio", "docs" to "kinds:pdf,doc",
    "clone" to "tab:CLONE", "links" to "tab:CLONE", "sheets" to "tab:OFFICE", "media" to "tab:MEDIA",
    "apps" to "tab:APPS", "backup" to "page:BACKUP", "chat" to "page:CHATS",
    "services" to "page:SERVICES", "cleaner" to "page:CLEANER", "explorer" to "page:FILEMANAGER",
    "passwords" to "page:PASSWORDS", "bins" to "tab:COLLECTIONS", "browser" to "web:https://www.google.com",
    "speed" to "page:NETWORK"
)

private fun tilePin(key: String): HomePin {
    val target = tileTargets.getValue(key)
    val label = TileNames.first { it.first == key }.second.substringBefore(" (")
    return PinCatalog.firstOrNull { it.target == target }?.copy(label = label)
        ?: HomePin(target, label, if (key == "docs") "pdf" else "folder", 0xFFE5484D)
}

private fun appPins(prefs: Prefs) =
    prefs.custom("apps.tiles", "clone,passwords,speed,explorer,cleaner").split(',').filter { it in tileTargets }.distinct()

@Composable
internal fun TileActions(vm: VaultViewModel, key: String, close: () -> Unit) {
    val prefs = vm.prefs
    val pin = tilePin(key)
    val home = HomePins.list(prefs)
    val sections = prefs.homeSections.split(',').filter { it.isNotBlank() }
    val pinned = home.any { it.target == pin.target } && "pinned" in sections
    val apps = appPins(prefs)
    var editing by remember { mutableStateOf(false) }
    if (editing) {
        StylePicker(prefs, "tile.$key", close)
        return
    }
    // No verticalScroll here: the popup already caps and scrolls its text slot,
    // and a scrollable inside that scrollable is measured with infinite height
    // and crashes on open. Plain column; the popup does the scrolling.
    AlertDialog(onDismissRequest = close, title = { Text(pin.label) }, text = {
        Column {
            TextButton(onClick = {
                val rest = home.filterNot { it.target == pin.target }
                HomePins.save(prefs, if (pinned) rest else rest + pin)
                if ("pinned" !in sections) prefs.saveHomeSections((listOf("pinned") + sections).joinToString(","))
                close()
            }) { Text(if (pinned) "Unpin from LinkBin Home" else "Pin to LinkBin Home") }
            TextButton(onClick = {
                prefs.saveCustom("apps.tiles", (if (key in apps) apps - key else apps + key).joinToString(","))
                close()
            }) { Text(if (key in apps) "Remove from Apps page" else "Add shortcut to Apps page") }
            TextButton(onClick = {
                close()
                vm.pinAsk = PinAsk(pin.target, pin.label, pin.color)
            }) { Text("Add to phone home screen") }
            TextButton(onClick = { editing = true }) { Text("Style this tile") }
            val order = HomeTiles.keys(prefs)
            val at = order.indexOf(key)
            if (at >= 0) {
                fun move(to: Int) {
                    prefs.saveCustom("home.tiles", order.toMutableList().also { it.add(to, it.removeAt(at)) }.joinToString(","))
                    close()
                }
                if (at > 0) TextButton(onClick = { move(at - 1) }) { Text("Move tile earlier") }
                if (at < order.lastIndex) TextButton(onClick = { move(at + 1) }) { Text("Move tile later") }
            }
        }
    }, confirmButton = { TextButton(onClick = close) { Text("Close") } })
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppShortcuts(vm: VaultViewModel) {
    val pins = appPins(vm.prefs)
    var held by remember { mutableStateOf<String?>(null) }
    held?.let { TileActions(vm, it) { held = null } }
    if (pins.isEmpty()) return
    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(pins, key = { it }) { key ->
            val pin = tilePin(key)
            val art = Studio.parse(preferredStyle(vm.prefs, "tile.$key"))
            Row(Modifier.clip(art?.shape ?: RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceContainer)
                .ornament(art, Color(pin.color)).combinedClickable(onClick = { vm.openTarget(pin.target) },
                    onLongClick = { held = key }).padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.size(28.dp).clip(RoundedCornerShape(8.dp)).background(Color(pin.color)), Alignment.Center) {
                    PinIcon(pin, 16.dp)
                }
                Text(pin.label, fontSize = 13.sp)
            }
        }
    }
}
