package com.blacklabs.linkbin.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.FilterChip
import com.blacklabs.linkbin.ui.common.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.blacklabs.linkbin.VaultViewModel
import com.blacklabs.linkbin.ui.common.LinkSoulsLogo
import com.blacklabs.linkbin.notify.Inbox
import com.blacklabs.linkbin.notify.InboxItem
import com.blacklabs.linkbin.ui.settings.PageHeader
import com.blacklabs.linkbin.ui.theme.LocalLook

private data class Kind(val icon: ImageVector, val a: Color, val b: Color, val label: String)

private fun kindOf(type: String): Kind = when (type) {
    "chat" -> Kind(Icons.Rounded.Forum, Color(0xFF3DD8C4), Color(0xFF12857A), "Chat")
    "backup" -> Kind(Icons.Rounded.CloudDone, Color(0xFF7C9CFF), Color(0xFF3D5AFE), "Backup")
    "restore" -> Kind(Icons.Rounded.Restore, Color(0xFFB197FC), Color(0xFF6C47E0), "Restore")
    "cleaner" -> Kind(Icons.Rounded.Bedtime, Color(0xFF6BD68B), Color(0xFF2E9E5B), "Cleaner")
    "files" -> Kind(Icons.Rounded.FolderZip, Color(0xFFFFB25E), Color(0xFFE8561A), "Files")
    "download" -> Kind(Icons.Rounded.Download, Color(0xFF5CE1E6), Color(0xFF0BA5C4), "Downloads")
    "theme" -> Kind(Icons.Rounded.Palette, Color(0xFFFF8CC6), Color(0xFFD6336C), "Themes")
    "link" -> Kind(Icons.Rounded.Link, Color(0xFF74C0FC), Color(0xFF1E6BD6), "Links")
    "security" -> Kind(Icons.Rounded.Shield, Color(0xFFFF8A80), Color(0xFFC92A2A), "Security")
    "tip" -> Kind(Icons.Rounded.Lightbulb, Color(0xFFFFE38F), Color(0xFFF2B705), "Tips")
    else -> Kind(Icons.Rounded.AutoAwesome, Color(0xFF9AA5B1), Color(0xFF475569), "LinkBin")
}

private fun ago(t: Long): String {
    val d = (System.currentTimeMillis() - t) / 60000
    return when {
        d < 1 -> "now"; d < 60 -> "${d}m"; d < 1440 -> "${d / 60}h"; d < 10080 -> "${d / 1440}d"
        else -> java.text.DateFormat.getDateInstance(java.text.DateFormat.SHORT).format(java.util.Date(t))
    }
}

/** LinkBin's notification center: colourful cards, filters, mark read, clear. */
@Composable
fun InboxScreen(vm: VaultViewModel) {
    val ctx = LocalContext.current
    val look = LocalLook.current
    val v = Inbox.version.intValue
    val items = remember(v) { Inbox.all(ctx) }
    var filter by remember { mutableStateOf("all") }
    LaunchedEffect(Unit) { Inbox.seedTips(ctx) }
    BackHandler { vm.page = null }
    val types = listOf("all" to "All") + items.map { it.type }.distinct().map { it to kindOf(it).label }
    var unreadOnly by remember { mutableStateOf(false) }
    val shown = items.filter { (!unreadOnly || !it.read) && (filter == "all" || it.type == filter) }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            PageHeader("Notifications", "${items.count { !it.read }} new · ${items.size} in total", onBack = { vm.page = null }) {
                IconButton(onClick = { Inbox.markAllRead(ctx) }) { Icon(Icons.Rounded.DoneAll, "Mark all as read") }
            }
            vm.clipUrl?.let { clip ->
                Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Link, null, tint = MaterialTheme.colorScheme.primary)
                        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                            Text("A copied link is ready", fontWeight = FontWeight.SemiBold)
                            Text(clip, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        TextButton(onClick = { vm.saveClip() }) { Text("Save") }
                    }
                }
            }
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { FilterChip(unreadOnly, { unreadOnly = !unreadOnly }, label = { Text("Unread only") }) }
                items(types) { (k, l) -> FilterChip(selected = filter == k, onClick = { filter = k }, label = { Text(l) }) }
            }
            if (shown.isEmpty()) Column(Modifier.fillMaxWidth().padding(40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(96.dp).clip(CircleShape).background(Brush.linearGradient(listOf(look.accent, look.accent2))), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.NotificationsNone, null, tint = Color.White, modifier = Modifier.size(48.dp))
                }
                Text("You're all caught up", fontWeight = FontWeight.Bold, fontSize = 18.sp, modifier = Modifier.padding(top = 16.dp))
                Text("Backups, chats, cleaning, downloads and tips show up here.", textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
            }
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(shown, key = { it.id }) { n -> InboxCard(vm, n) }
                if (items.isNotEmpty()) item {
                    TextButton(onClick = { Inbox.clear(ctx) }, modifier = Modifier.fillMaxWidth()) { Text("Clear all notifications") }
                }
            }
        }
    }
}

@Composable
private fun InboxCard(vm: VaultViewModel, n: InboxItem) {
    val ctx = LocalContext.current
    val k = kindOf(n.type)
    val cs = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = if (n.read) cs.surfaceContainer else k.b.copy(alpha = 0.10f).compositeOverSafe(cs.surfaceContainer),
        modifier = Modifier.fillMaxWidth().animateContentSize()
            .border(if (n.read) 0.dp else 1.dp, if (n.read) Color.Transparent else k.b.copy(alpha = 0.35f), RoundedCornerShape(22.dp))
            .clip(RoundedCornerShape(22.dp))
            .combinedClickable(
                onClick = { Inbox.markRead(ctx, n.id); if (n.target.isNotBlank()) { vm.page = null; vm.openTarget(n.target) } },
                onLongClick = { Inbox.delete(ctx, n.id) }
            )
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.Top) {
            if (n.type == "chat") LinkSoulsLogo(Modifier.size(46.dp))
            else Box(Modifier.size(46.dp).clip(RoundedCornerShape(15.dp)).background(Brush.linearGradient(listOf(k.a, k.b))), contentAlignment = Alignment.Center) {
                Icon(k.icon, null, tint = Color.White, modifier = Modifier.size(24.dp))
            }
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(k.label.uppercase(), fontSize = 11.sp, letterSpacing = 1.sp, color = k.b, fontWeight = FontWeight.Bold)
                    Text("  ·  " + ago(n.time), fontSize = 11.sp, color = cs.onSurfaceVariant)
                    if (!n.read) Box(Modifier.padding(start = 6.dp).size(8.dp).clip(CircleShape).background(k.b))
                }
                Text(n.title, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, modifier = Modifier.padding(top = 2.dp))
                if (n.text.isNotBlank()) Text(n.text, fontSize = 13.sp, color = cs.onSurfaceVariant, maxLines = 4, overflow = TextOverflow.Ellipsis)
            }
            IconButton(onClick = { Inbox.delete(ctx, n.id) }, modifier = Modifier.size(28.dp)) { Icon(Icons.Rounded.Close, "Remove", Modifier.size(16.dp), tint = cs.onSurfaceVariant) }
        }
    }
}

private fun Color.compositeOverSafe(bg: Color): Color = androidx.compose.ui.graphics.Color(androidx.core.graphics.ColorUtils.compositeColors(
    android.graphics.Color.argb((alpha * 255).toInt(), (red * 255).toInt(), (green * 255).toInt(), (blue * 255).toInt()),
    android.graphics.Color.argb(255, (bg.red * 255).toInt(), (bg.green * 255).toInt(), (bg.blue * 255).toInt())
))
