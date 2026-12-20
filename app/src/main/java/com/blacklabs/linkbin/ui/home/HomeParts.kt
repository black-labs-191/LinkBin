package com.blacklabs.linkbin.ui.home

import com.blacklabs.linkbin.ui.theme.Studio
import com.blacklabs.linkbin.ui.theme.ornament

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddLink
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PermMedia
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import coil.compose.AsyncImage
import androidx.compose.ui.layout.ContentScale
import com.blacklabs.linkbin.ui.common.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import com.blacklabs.linkbin.ui.common.softShadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.blacklabs.linkbin.auth.Account
import com.blacklabs.linkbin.ui.common.LogoTitle
import com.blacklabs.linkbin.ui.common.ProfileAvatar
import com.blacklabs.linkbin.ui.theme.Cat
import com.blacklabs.linkbin.ui.theme.LocalLook
import com.blacklabs.linkbin.ui.theme.LookStyle
import com.blacklabs.linkbin.ui.theme.ThemeSpec
import com.blacklabs.linkbin.ui.theme.mix
import com.blacklabs.linkbin.ui.theme.onColor

fun catIcon(c: Cat): ImageVector = when (c) {
    Cat.LINKS -> Icons.Rounded.Link
    Cat.DOCS -> Icons.Rounded.PictureAsPdf
    Cat.SHEETS -> Icons.Rounded.TableChart
    Cat.MEDIA -> Icons.Rounded.PermMedia
    Cat.APPS -> Icons.Rounded.Android
    Cat.BACKUP -> Icons.Rounded.CloudSync
}

/** How one category tile is painted in the current theme. */
class TileLook(
    val bg: Brush, val border: BorderStroke?, val text: Color, val sub: Color,
    val badge: Brush, val badgeIcon: Color, val shadow: Dp, val glow: Color?
)

private fun tileArt(s: ThemeSpec, key: String) = if (key == "theme") s.design?.art else Studio.parse(key)

fun tileLook(s: ThemeSpec, cat: Cat, override: String = "theme"): TileLook {
    val c = s.cat(cat)
    val w = Color.White
    val style = when (override) {
        "glass" -> LookStyle.GLASS; "vivid" -> LookStyle.VIVID; "solid" -> LookStyle.CLAY; "outline" -> LookStyle.PAPER
        else -> s.style
    }
    val ink = s.text
    val badgeGrad = Brush.linearGradient(listOf(mix(c, w, 0.18f), c))
    tileArt(s, override)?.let { art ->
        val first = mix(s.solid, c, .08f + .035f * (art.finish % 4))
        val last = mix(s.solid, s.accent2, .055f)
        val fill = when (art.finish % 3) {
            0 -> Brush.horizontalGradient(listOf(first, last))
            1 -> Brush.verticalGradient(listOf(last, first))
            else -> Brush.linearGradient(listOf(first, s.solid, last))
        }
        return TileLook(fill, BorderStroke(1.dp, c.copy(alpha = .4f)), ink, s.subText,
            badgeGrad, w, if (art.form % 2 == 0) 5.dp else 0.dp, if (s.glow) c else null)
    }
    return when (style) {
        LookStyle.GLASS, LookStyle.SUNSET -> TileLook(
            Brush.linearGradient(listOf(mix(c, w, if (style == LookStyle.SUNSET) 0.70f else 0.84f).copy(alpha = 0.95f), mix(c, w, if (style == LookStyle.SUNSET) 0.60f else 0.76f).copy(alpha = 0.9f))),
            BorderStroke(1.dp, Brush.verticalGradient(listOf(w.copy(alpha = 0.95f), w.copy(alpha = 0.35f)))),
            if (s.dark) w else ink, if (s.dark) w.copy(alpha = 0.75f) else mix(ink, w, 0.35f), badgeGrad, w, 3.dp, null
        )
        LookStyle.VIVID -> {
            val top = mix(c, w, 0.12f)
            val on = onColor(top)
            TileLook(
                Brush.linearGradient(listOf(mix(c, w, 0.22f), c)), null, on, on.copy(alpha = 0.82f),
                SolidColor(w.copy(alpha = 0.28f)), on, 6.dp, null
            )
        }
        LookStyle.CLAY -> TileLook(SolidColor(if (s.dark) s.card else w), BorderStroke(1.dp, mix(c, w, 0.82f)), ink, s.subText, badgeGrad, w, 6.dp, null)
        LookStyle.PAPER -> TileLook(SolidColor(s.card), BorderStroke(1.5.dp, c.copy(alpha = 0.5f)), ink, s.subText, SolidColor(c.copy(alpha = 0.14f)), c, 0.dp, null)
        LookStyle.MONO -> TileLook(SolidColor(s.card), BorderStroke(1.dp, s.cardBorder), ink, s.subText, SolidColor(s.accent.copy(alpha = 0.12f)), s.accent, 1.dp, null)
        LookStyle.NEON -> TileLook(
            Brush.linearGradient(listOf(mix(c, Color(0xFF0B1020), 0.80f).copy(alpha = 0.92f), mix(c, Color(0xFF0B1020), 0.9f).copy(alpha = 0.92f))),
            BorderStroke(1.5.dp, Brush.linearGradient(listOf(c, c.copy(alpha = 0.35f)))), s.text, s.subText, badgeGrad, w, 10.dp, c
        )
        LookStyle.FROST -> TileLook(
            Brush.linearGradient(listOf(c.copy(alpha = 0.26f), c.copy(alpha = 0.10f))), BorderStroke(1.dp, w.copy(alpha = 0.16f)),
            s.text, s.subText, badgeGrad, w, 0.dp, null
        )
        LookStyle.AURORA -> TileLook(
            Brush.linearGradient(listOf(c.copy(alpha = 0.40f), c.copy(alpha = 0.12f))), BorderStroke(1.dp, w.copy(alpha = 0.2f)),
            s.text, s.subText, badgeGrad, w, 4.dp, c
        )
        LookStyle.AMOLED -> TileLook(SolidColor(Color(0xFF0B0B0D)), BorderStroke(1.dp, c.copy(alpha = 0.6f)), s.text, s.subText, badgeGrad, w, 0.dp, c)
        LookStyle.GRAPHITE -> TileLook(SolidColor(s.card), BorderStroke(1.dp, s.cardBorder), s.text, s.subText, SolidColor(c.copy(alpha = 0.2f)), c, 0.dp, null)
    }
}

/** Panel used for the quick-create card, search results and lists, painted for the theme. */
@Composable
fun GlassCard(modifier: Modifier = Modifier, corner: Dp = 24.dp, topLine: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    val s = LocalLook.current
    val shape = s.design?.art?.shape ?: RoundedCornerShape(corner)
    val border = when (s.style) {
        LookStyle.NEON -> BorderStroke(1.5.dp, Brush.linearGradient(listOf(s.accent, s.accent2)))
        else -> BorderStroke(1.dp, s.cardBorder)
    }
    Box(
        modifier
            .then(if (s.style == LookStyle.NEON) Modifier.softShadow(shape, 14.dp, s.accent, 0.35f) else if (s.style == LookStyle.CLAY || s.style == LookStyle.GLASS) Modifier.softShadow(shape, 8.dp) else Modifier)
            .clip(shape).background(s.card).border(border, shape).ornament(s.design?.art, s.accent)
    ) {
        Column(Modifier.padding(16.dp), content = content)
    }
}

@Composable
fun RoundIcon(icon: ImageVector, desc: String, badge: Boolean = false, onClick: () -> Unit) {
    val s = LocalLook.current
    Box(
        Modifier.size(42.dp).softShadow(CircleShape, if (s.dark) 0.dp else 5.dp).clip(CircleShape)
            .background(if (s.dark) Color.White.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.85f))
            .border(1.dp, if (s.dark) s.cardBorder else Color.White, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, desc, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(22.dp))
        if (badge) Box(Modifier.align(Alignment.TopEnd).padding(9.dp).size(8.dp).clip(CircleShape).background(Color(0xFFFF6B2C)))
    }
}

@Composable
fun HomeTopBar(
    account: Account?, badge: Boolean, onSearch: () -> Unit, onBell: () -> Unit, onProfile: () -> Unit,
    customTitle: Boolean = false
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (customTitle) com.blacklabs.linkbin.ui.common.TabTitle("LinkBin", Modifier.weight(1f).padding(end = 8.dp))
        else {
            val compact = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp < 365
            LogoTitle(Modifier.weight(1f), logo = if (compact) 44.dp else 54.dp, titleSize = if (compact) 20 else 24)
        }
        RoundIcon(Icons.Rounded.Search, "Search", onClick = onSearch)
        Spacer(Modifier.width(8.dp))
        RoundIcon(Icons.Rounded.Notifications, "Notifications", badge = badge, onClick = onBell)
        Spacer(Modifier.width(8.dp))
        ProfileAvatar(account, 42.dp, onClick = onProfile)
    }
}

@Composable
fun HomeSearchBox(
    text: String, onText: (String) -> Unit, onSubmit: () -> Unit, onMic: () -> Unit, onFilter: () -> Unit,
    hint: String = "Search files, links, APKs, docs…", modifier: Modifier = Modifier
) {
    val s = LocalLook.current
    val cs = MaterialTheme.colorScheme
    Row(
        modifier.fillMaxWidth().height(54.dp)
            .softShadow(RoundedCornerShape(28.dp), if (s.dark) 0.dp else 6.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(if (s.dark) Color.White.copy(alpha = 0.07f) else Color.White.copy(alpha = 0.9f))
            .border(1.dp, if (s.style == LookStyle.NEON) s.accent.copy(alpha = 0.5f) else s.cardBorder, RoundedCornerShape(28.dp))
            .padding(start = 16.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Rounded.Search, null, tint = cs.onSurfaceVariant, modifier = Modifier.size(22.dp))
        Box(Modifier.weight(1f).padding(horizontal = 10.dp)) {
            if (text.isEmpty()) Text(hint, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 15.sp)
            BasicTextField(
                value = text, onValueChange = onText, singleLine = true,
                textStyle = TextStyle(color = cs.onSurface, fontSize = 15.sp),
                cursorBrush = SolidColor(cs.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (text.isNotEmpty()) {
            Icon(Icons.Rounded.Close, "Clear", tint = cs.onSurfaceVariant, modifier = Modifier.clip(CircleShape).clickable { onText("") }.padding(8.dp).size(20.dp))
        }
        Icon(Icons.Rounded.Mic, "Voice search", tint = cs.onSurfaceVariant, modifier = Modifier.clip(CircleShape).clickable(onClick = onMic).padding(8.dp).size(22.dp))
        Box(Modifier.width(1.dp).height(24.dp).background(cs.outline.copy(alpha = 0.3f)))
        Icon(Icons.Rounded.Tune, "Filter", tint = cs.onSurfaceVariant, modifier = Modifier.clip(CircleShape).clickable(onClick = onFilter).padding(8.dp).size(22.dp))
    }
}

class ChipData(val label: String, val color: Color?, val onClick: () -> Unit)

@Composable
fun HomeChips(chips: List<ChipData>, selected: Int) {
    val s = LocalLook.current
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(chips.size) { i ->
            val c = chips[i]
            val sel = i == selected
            val tint = c.color ?: s.accent
            Box(
                Modifier.clip(RoundedCornerShape(20.dp))
                    .background(if (sel) tint else if (s.dark) tint.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.85f))
                    .border(1.dp, if (sel) tint else tint.copy(alpha = if (s.dark) 0.55f else 0.35f), RoundedCornerShape(20.dp))
                    .clickable(onClick = c.onClick)
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Text(c.label, fontSize = 13.sp, fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Medium, color = if (sel) onColor(tint) else MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

class QuickAction(val label: String, val color: Color, val onClick: () -> Unit)

@Composable
fun QuickCreateCard(
    text: String, onText: (String) -> Unit, onSubmit: () -> Unit, onAttach: () -> Unit, actions: List<QuickAction>
) {
    val s = LocalLook.current
    val cs = MaterialTheme.colorScheme
    val vivid = s.style == LookStyle.VIVID || s.style == LookStyle.SUNSET
    GlassCard(Modifier.fillMaxWidth(), topLine = !vivid) {
        Text("Quick Create & Import", fontWeight = FontWeight.Bold, fontSize = 17.sp, color = cs.onSurface)
        Spacer(Modifier.height(10.dp))
        Row(
            Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(14.dp))
                .background(if (s.dark) Color.White.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.75f))
                .border(1.dp, cs.outline.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                .padding(start = 14.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.weight(1f)) {
                if (text.isEmpty()) Text("Paste link, import bookmarks, or drop files…", color = cs.onSurfaceVariant, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                BasicTextField(
                    value = text, onValueChange = onText, singleLine = true,
                    textStyle = TextStyle(color = cs.onSurface, fontSize = 14.sp), cursorBrush = SolidColor(cs.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { onSubmit() }),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Icon(
                if (text.isEmpty()) Icons.Rounded.AttachFile else Icons.Rounded.Add,
                if (text.isEmpty()) "Attach files" else "Save",
                tint = cs.onSurfaceVariant,
                modifier = Modifier.clip(CircleShape).clickable { if (text.isEmpty()) onAttach() else onSubmit() }.padding(8.dp).size(22.dp)
            )
        }
        Spacer(Modifier.height(12.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(actions) { a ->
                Row(
                    Modifier.clip(RoundedCornerShape(22.dp))
                        .background(if (vivid) a.color else a.color.copy(alpha = if (s.dark) 0.18f else 0.10f))
                        .border(1.dp, a.color.copy(alpha = if (vivid) 0f else 0.35f), RoundedCornerShape(22.dp))
                        .clickable(onClick = a.onClick)
                        .padding(start = 8.dp, end = 14.dp, top = 7.dp, bottom = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier.size(20.dp).clip(CircleShape).border(1.5.dp, if (vivid) Color.White else a.color, CircleShape),
                        contentAlignment = Alignment.Center
                    ) { Icon(if (a.label == "Link") Icons.Rounded.AddLink else Icons.Rounded.Add, null, tint = if (vivid) Color.White else a.color, modifier = Modifier.size(14.dp)) }
                    Text(a.label, Modifier.padding(start = 6.dp), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = if (vivid) Color.White else cs.onSurface)
                }
            }
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun CategoryTile(
    cat: Cat, title: String, line: String, badge: String?, modifier: Modifier = Modifier, tileStyle: String = "theme",
    onClick: () -> Unit, icon: androidx.compose.ui.graphics.vector.ImageVector? = null, height: androidx.compose.ui.unit.Dp = 126.dp,
    artwork: (@Composable () -> Unit)? = null,
    extra: (@Composable BoxScope.(TileLook) -> Unit)? = null
) {
    val s = LocalLook.current
    val look = tileLook(s, cat, tileStyle)
    val art = tileArt(s, tileStyle)
    val shape = art?.shape ?: RoundedCornerShape(24.dp)
    Box(
        modifier.height(height)
            .then(if (look.glow != null) Modifier.softShadow(shape, look.shadow + 4.dp, look.glow, 0.3f) else if (look.shadow > 0.dp) Modifier.softShadow(shape, look.shadow + 4.dp) else Modifier)
            .clip(shape).background(look.bg)
            .then(if (look.border != null) Modifier.border(look.border, shape) else Modifier)
            .ornament(art, s.cat(cat))
            .combinedClickable(onClick = onClick, onLongClick = LocalTileHold.current)
            .padding(14.dp)
    ) {
        val composition = (art?.form ?: 0) % 4
        val edge = if (composition == 1 && extra == null) Alignment.TopEnd else Alignment.TopStart
        val iconShape = when (composition) {
            1 -> androidx.compose.foundation.shape.CircleShape
            2 -> androidx.compose.foundation.shape.CutCornerShape(9.dp)
            3 -> RoundedCornerShape(18.dp, 5.dp, 18.dp, 5.dp)
            else -> RoundedCornerShape(13.dp)
        }
        if (artwork != null) Box(Modifier.align(edge)) { artwork() }
        else Box(Modifier.align(edge).size(42.dp).clip(iconShape).background(look.badge), contentAlignment = Alignment.Center) {
            Icon(icon ?: catIcon(cat), null, tint = look.badgeIcon, modifier = Modifier.size(23.dp))
        }
        if (badge != null) {
            Text(
                badge, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = look.text,
                modifier = Modifier.align(if (edge == Alignment.TopEnd) Alignment.TopStart else Alignment.TopEnd).clip(RoundedCornerShape(10.dp))
                    .background(look.text.copy(alpha = 0.08f)).border(1.dp, look.text.copy(alpha = 0.12f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            )
        }
        extra?.invoke(this, look)
        Column(Modifier.align(if (composition == 3) Alignment.BottomCenter else Alignment.BottomStart),
            horizontalAlignment = if (composition == 3) Alignment.CenterHorizontally else Alignment.Start) {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = look.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(line, fontSize = 11.5.sp, lineHeight = 14.sp, color = look.sub, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Little spreadsheet drawing used on the Excel tile. */
@Composable
fun MiniGrid(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val rows = 3; val cols = 5
        val cw = size.width / cols; val rh = size.height / rows
        drawRect(Color.White.copy(alpha = 0.45f))
        for (r in 0..rows) drawLine(color.copy(alpha = 0.35f), Offset(0f, r * rh), Offset(size.width, r * rh), 1f)
        for (c in 0..cols) drawLine(color.copy(alpha = 0.35f), Offset(c * cw, 0f), Offset(c * cw, size.height), 1f)
        drawRect(color.copy(alpha = 0.25f), size = androidx.compose.ui.geometry.Size(size.width, rh))
    }
}

class ToolItem(val label: String, val icon: ImageVector, val color: Color, val onClick: () -> Unit)

@Composable
fun ToolsStrip(tools: List<ToolItem>) {
    val cs = MaterialTheme.colorScheme
    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        items(tools) { t ->
            Column(
                Modifier.width(74.dp).clip(RoundedCornerShape(18.dp)).clickable(onClick = t.onClick).padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    Modifier.size(50.dp).clip(RoundedCornerShape(16.dp)).background(Brush.linearGradient(listOf(mix(t.color, Color.White, 0.2f), t.color))),
                    contentAlignment = Alignment.Center
                ) { Icon(t.icon, null, tint = Color.White, modifier = Modifier.size(26.dp)) }
                Text(t.label, fontSize = 11.sp, lineHeight = 13.sp, color = cs.onSurface, maxLines = 2, textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(top = 5.dp))
            }
        }
    }
}

@Composable
fun SectionTitle(text: String, action: String? = null, onAction: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, fontWeight = FontWeight.Bold, fontSize = 17.sp, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.weight(1f))
        if (action != null && onAction != null) {
            Text(action, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp,
                modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable(onClick = onAction).padding(horizontal = 8.dp, vertical = 4.dp))
        }
    }
}

/** One wide home tile that holds PDFs, Word, Excel, photos, videos and music, so the home page has room for more features. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun AllFilesTile(
    total: Int, counts: List<Int>, recent: List<java.io.File>, modifier: Modifier = Modifier, tileStyle: String = "theme",
    onOpenAll: () -> Unit, onOpen: (Int) -> Unit
) {
    val s = LocalLook.current
    val look = tileLook(s, Cat.DOCS, tileStyle)
    val art = tileArt(s, tileStyle)
    val shape = art?.shape ?: RoundedCornerShape(24.dp)
    val chips = listOf(
        Triple("PDF", Icons.Rounded.PictureAsPdf, Color(0xFFE5484D)), Triple("Word", Icons.Rounded.Description, Color(0xFF2F6BD6)),
        Triple("Excel", Icons.Rounded.TableChart, Color(0xFF2E9E5B)), Triple("Photos", Icons.Rounded.Image, Color(0xFFF2A60D)),
        Triple("Videos", Icons.Rounded.Movie, Color(0xFFD6336C)), Triple("Music", Icons.Rounded.MusicNote, Color(0xFF8259DC))
    )
    Column(
        modifier.fillMaxWidth()
            .then(if (look.glow != null) Modifier.softShadow(shape, look.shadow + 4.dp, look.glow, 0.3f) else if (look.shadow > 0.dp) Modifier.softShadow(shape, look.shadow + 4.dp) else Modifier)
            .clip(shape).background(look.bg)
            .then(if (look.border != null) Modifier.border(look.border, shape) else Modifier)
            .ornament(art, s.cat(Cat.DOCS))
            .combinedClickable(onClick = onOpenAll, onLongClick = LocalTileHold.current)
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(42.dp).clip(RoundedCornerShape(13.dp)).background(look.badge), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.FolderCopy, null, tint = look.badgeIcon, modifier = Modifier.size(23.dp))
            }
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text("My files", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = look.text)
                Text("$total items · PDF reader, Office, photo & video editors", fontSize = 11.5.sp, color = look.sub, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Row(horizontalArrangement = Arrangement.spacedBy((-8).dp)) {
                recent.take(3).forEach { f ->
                    AsyncImage(f, null, contentScale = ContentScale.Crop, modifier = Modifier.size(28.dp).clip(RoundedCornerShape(8.dp)).border(1.5.dp, Color.White, RoundedCornerShape(8.dp)))
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            chips.forEachIndexed { i, (label, icon, color) ->
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).clickable { onOpen(i) }.padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(Brush.linearGradient(listOf(mix(color, Color.White, 0.2f), color))), contentAlignment = Alignment.Center) {
                        Icon(icon, null, tint = Color.White, modifier = Modifier.size(21.dp))
                    }
                    Text(label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = look.text, modifier = Modifier.padding(top = 3.dp), maxLines = 1)
                    Text("${counts.getOrElse(i) { 0 }}", fontSize = 10.sp, color = look.sub)
                }
            }
        }
    }
}
