package com.blacklabs.linkbin.ui.home

import com.blacklabs.linkbin.ui.theme.Studio
import com.blacklabs.linkbin.ui.theme.ornament

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import com.blacklabs.linkbin.ui.common.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.blacklabs.linkbin.VaultViewModel
import com.blacklabs.linkbin.ui.common.ChatMark
import com.blacklabs.linkbin.data.Prefs
import com.blacklabs.linkbin.ui.common.softShadow
import com.blacklabs.linkbin.ui.theme.LocalLook
import com.blacklabs.linkbin.ui.theme.mix
import com.blacklabs.linkbin.ui.common.Favicon
import org.json.JSONArray
import org.json.JSONObject

/** Something pinned on Home: a feature, a service, a bin or a link. */
data class HomePin(val target: String, val label: String, val icon: String, val color: Long)

/** Features that can be pinned (icon key → vector in [pinIcon]). */
val PinCatalog = listOf(
    HomePin("tab:CLONE", "AppClone", "clone", 0xFF7B2FF7), HomePin("tab:FILES", "LinkFiles", "folder", 0xFF0B7A75),
    HomePin("tab:COLLECTIONS", "Bins", "bins", 0xFFF2B705), HomePin("tab:MEDIA", "Media", "photo", 0xFFF2A60D),
    HomePin("tab:APPS", "Apps", "android", 0xFF5B6CFF), HomePin("tab:OFFICE", "Office", "table", 0xFF2E9E5B),
    HomePin("tab:TOOLS", "Tools", "tools", 0xFF475569), HomePin("tab:TAGS", "Tags", "tag", 0xFF8E24AA),
    HomePin("action:add", "Add link", "add", 0xFFE8561A), HomePin("action:upload", "Upload", "upload", 0xFF12857A),
    HomePin("action:newSheet", "New Excel", "table", 0xFF2E9E5B), HomePin("action:newDoc", "New Word", "doc", 0xFF2F6BD6),
    HomePin("action:editPhoto", "Photo editor", "magic", 0xFFF2A60D), HomePin("action:editVideo", "Video editor", "movie", 0xFFD6336C),
    HomePin("action:imagesToPdf", "Images → PDF", "pdf", 0xFFE5484D), HomePin("action:installApk", "Install APKs", "install", 0xFF3DAA5C),
    HomePin("page:CHATS", "LinkSouls", "chat", 0xFF0B7A75), HomePin("page:SERVICES", "Services", "apps", 0xFF00A8A8),
    HomePin("web:https://www.google.com", "Browser", "web", 0xFF1E6BD6), HomePin("page:CLEANER", "Cleaner", "clean", 0xFF2E9E5B),
    HomePin("action:hibernate", "Hibernate", "sleep", 0xFF3D5AFE), HomePin("page:FILEMANAGER", "File explorer", "storage", 0xFF0BA5C4),
    HomePin("page:PASSWORDS", "Passwords", "key", 0xFF6C47E0), HomePin("page:NETWORK", "Speed test", "speed", 0xFF00A8A8), HomePin("page:BACKUP", "Backup", "cloud", 0xFF3D5AFE),
    HomePin("page:THEME", "Themes", "palette", 0xFFE91E63), HomePin("page:CUSTOMS", "Customize", "brush", 0xFFE8631C),
    HomePin("page:INBOX", "Notifications", "bell", 0xFFF2B705), HomePin("tab:SETTINGS", "Settings", "settings", 0xFF64748B)
)

@Composable
fun PinIcon(pin: HomePin, size: Dp) {
    when (pin.target) {
        "page:CHATS" -> ChatMark(Modifier.size(size * 1.65f))
        else -> Icon(pinIcon(pin.icon), null, tint = Color.White, modifier = Modifier.size(size))
    }
}

private fun pinIcon(key: String): ImageVector = when (key) {
    "clone" -> Icons.Rounded.ContentCopy; "link" -> Icons.Rounded.Link; "folder" -> Icons.Rounded.Folder; "bins" -> Icons.Rounded.FolderSpecial; "photo" -> Icons.Rounded.PhotoLibrary
    "android" -> Icons.Rounded.Android; "table" -> Icons.Rounded.TableChart; "tools" -> Icons.Rounded.Widgets; "tag" -> Icons.Rounded.Sell
    "add" -> Icons.Rounded.AddLink; "upload" -> Icons.Rounded.UploadFile; "doc" -> Icons.Rounded.Description; "magic" -> Icons.Rounded.AutoFixHigh
    "movie" -> Icons.Rounded.Movie; "pdf" -> Icons.Rounded.PictureAsPdf; "install" -> Icons.Rounded.InstallMobile
    "apps" -> Icons.Rounded.Apps; "web" -> Icons.Rounded.Public; "clean" -> Icons.Rounded.CleaningServices; "sleep" -> Icons.Rounded.Bedtime
    "storage" -> Icons.Rounded.SdStorage; "key" -> Icons.Rounded.Key; "cloud" -> Icons.Rounded.CloudSync; "palette" -> Icons.Rounded.Palette
    "brush" -> Icons.Rounded.Brush; "speed" -> Icons.Rounded.Speed; "bell" -> Icons.Rounded.Notifications; "settings" -> Icons.Rounded.Settings; "star" -> Icons.Rounded.Star
    else -> Icons.Rounded.PushPin
}

/** Category tiles on the home page. "My files" holds PDF, Word, Excel, photos, videos and music in one tile. */
object HomeTiles {
    const val DEFAULT = "files,clone,speed,passwords,explorer,cleaner,chat"
    val wide = setOf("files")
    private val oldDefault = "links,docs,sheets,media,apps,backup"
    fun keys(prefs: Prefs): List<String> {
        val raw = prefs.custom("home.tiles", DEFAULT).let { if (it == oldDefault) DEFAULT else it }
        return raw.split(',').filter { it.isNotBlank() }
    }
}

object HomePins {
    val defaults = listOf("tab:CLONE", "page:PASSWORDS", "page:NETWORK", "page:FILEMANAGER", "page:CLEANER", "action:add", "page:CHATS", "page:SERVICES")

    fun list(prefs: Prefs): List<HomePin> {
        val raw = prefs.custom("home.pins", "")
        if (raw.isBlank()) return defaults.mapNotNull { k -> PinCatalog.firstOrNull { it.target == k } }
        return try {
            val a = JSONArray(raw)
            (0 until a.length()).map { a.getJSONObject(it) }.map { HomePin(it.optString("target"), it.optString("label"), it.optString("icon"), it.optLong("color", 0xFF12857A)) }
        } catch (e: Exception) { emptyList() }
    }

    fun save(prefs: Prefs, list: List<HomePin>) {
        val a = JSONArray()
        list.forEach { a.put(JSONObject().put("target", it.target).put("label", it.label).put("icon", it.icon).put("color", it.color)) }
        prefs.saveCustom("home.pins", a.toString())
    }
}

@Composable
private fun pinShape(style: String): Shape = when (style) {
    "circle" -> CircleShape; "square" -> RoundedCornerShape(10.dp); "card" -> RoundedCornerShape(20.dp); else -> RoundedCornerShape(18.dp)
}

/** The pinned shortcuts grid on Home. */
@Composable
fun PinnedSection(vm: VaultViewModel, onEdit: () -> Unit) {
    val prefs = vm.prefs
    val look = LocalLook.current
    val pins = HomePins.list(prefs)
    val available = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp - 32
    val cols = (prefs.custom("home.pinCols", "4").toIntOrNull() ?: 4).coerceIn(1, (available / 68).coerceAtLeast(1))
    val style = prefs.custom("home.pinStyle", "squircle")
    val labels = prefs.custom("home.pinLabels", "1") == "1"
    val colorful = prefs.custom("home.pinColors", "1") == "1"
    Column(Modifier.fillMaxWidth()) {
        SectionTitle("Pinned", "Edit") { onEdit() }
        if (pins.isEmpty()) Text("Nothing pinned. Tap Edit to pin features, services, bins or links.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        pins.chunked(cols).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { p ->
                    val c = Color(p.color)
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).clickable { vm.openTarget(p.target) }
                            .then(if (style == "card") Modifier.background(MaterialTheme.colorScheme.surfaceContainer).padding(vertical = 10.dp) else Modifier.padding(vertical = 4.dp)),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        if (p.target == "page:CHATS") {
                            val art = Studio.parse(preferredStyle(prefs, "pin.style." + p.target))
                            val shape = art?.shape ?: pinShape(style)
                            Box(Modifier.size(if (cols >= 5) 48.dp else 56.dp)
                                .softShadow(shape, 5.dp, Color(0xFF7D3486), .22f).clip(shape)
                                .background(Color.White).ornament(art, Color(0xFF8B2582)).padding(2.dp), contentAlignment = Alignment.Center) {
                                ChatMark(Modifier.size(42.dp))
                            }
                        } else {
                            val art = Studio.parse(preferredStyle(prefs, "pin.style." + p.target))
                            val shape = art?.shape ?: pinShape(style)
                            Box(
                                Modifier.size(if (cols >= 5) 48.dp else 56.dp).softShadow(shape, 5.dp, c, 0.25f).clip(shape)
                                    .background(if (colorful) Brush.linearGradient(listOf(mix(c, Color.White, 0.18f), c)) else Brush.linearGradient(listOf(look.accent, look.accent2)))
                                    .ornament(art, Color.White),
                                contentAlignment = Alignment.Center
                            ) {
                                if (p.target.startsWith("service:")) {
                                    val sv = com.blacklabs.linkbin.services.ServiceStore.byId(prefs, p.target.removePrefix("service:"))
                                    if (sv != null) Box(Modifier.size(34.dp).clip(CircleShape).background(Color.White), contentAlignment = Alignment.Center) { AsyncImage(sv.iconUrl, null, Modifier.size(24.dp)) }
                                    else PinIcon(p, 26.dp)
                                } else PinIcon(p, 26.dp)
                            }
                        }
                        if (labels) Text(p.label, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 5.dp))
                    }
                }
                repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** "Good morning, name" with the date. */
@Composable
fun GreetingSection(vm: VaultViewModel) {
    val prefs = vm.prefs
    val look = LocalLook.current
    val h = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
    val hello = when (h) { in 5..11 -> "Good morning"; in 12..16 -> "Good afternoon"; in 17..20 -> "Good evening"; else -> "Good night" }
    val name = prefs.custom("profile.name", "").ifBlank { vm.auth.account?.name?.substringBefore(' ') ?: "" }
    val custom = prefs.custom("home.greetText", "")
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(listOf(mix(look.accent, Color.White, if (look.dark) 0.1f else 0.7f), mix(look.accent2, Color.White, if (look.dark) 0.15f else 0.78f))))
            .padding(18.dp)
    ) {
        Text(custom.ifBlank { hello + if (name.isNotBlank()) ", $name" else "" }, fontWeight = FontWeight.Bold, fontSize = 22.sp, color = if (look.dark) Color.White else Color(0xFF1C2438))
        Text(java.text.DateFormat.getDateInstance(java.text.DateFormat.FULL).format(java.util.Date()), fontSize = 13.sp, color = if (look.dark) Color.White.copy(alpha = 0.8f) else Color(0xFF3D4558))
    }
}

/** Attached services as a scrolling strip. */
@Composable
fun ServicesStrip(vm: VaultViewModel) {
    val list = com.blacklabs.linkbin.services.ServiceStore.list(vm.prefs)
    Column(Modifier.fillMaxWidth()) {
        SectionTitle("Apps & services", "All") { vm.page = com.blacklabs.linkbin.Page.SERVICES }
        if (list.isEmpty()) Text("Attach Canva, Gemini, YouTube and more in Apps & services.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(list, key = { it.id }) { s ->
                Column(Modifier.clip(RoundedCornerShape(14.dp)).clickable { vm.openService(s) }.padding(4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(54.dp).clip(RoundedCornerShape(16.dp)).background(Color.White).border(1.dp, Color(s.color).copy(alpha = 0.3f), RoundedCornerShape(16.dp)), contentAlignment = Alignment.Center) {
                        AsyncImage(s.iconUrl, s.name, Modifier.size(32.dp))
                    }
                    Text(s.name, fontSize = 11.sp, maxLines = 1, modifier = Modifier.padding(top = 4.dp).size(width = 64.dp, height = 16.dp), textAlign = TextAlign.Center)
                }
            }
        }
    }
}

/** Favourite links as a scrolling strip. */
@Composable
fun FavoritesStrip(vm: VaultViewModel) {
    val ctx = LocalContext.current
    val links by vm.allLinks.collectAsStateWithLifecycle()
    val favs = links.filter { it.favorite && !it.archived }.take(20)
    Column(Modifier.fillMaxWidth()) {
        SectionTitle("Favourites", "All") { vm.clearFilters(); vm.setStatus(com.blacklabs.linkbin.StatusFilter.FAVORITES); vm.tab = com.blacklabs.linkbin.Tab.VAULT }
        if (favs.isEmpty()) Text("Star links to see them here.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(favs, key = { it.id }) { l ->
                Column(Modifier.size(width = 120.dp, height = 84.dp).clip(RoundedCornerShape(18.dp)).background(MaterialTheme.colorScheme.surfaceContainer).clickable { vm.openLink(ctx, l) }.padding(10.dp)) {
                    Favicon(l.faviconUrl, l.domain, 22.dp)
                    Text(l.title.ifBlank { l.domain }, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
    }
}
