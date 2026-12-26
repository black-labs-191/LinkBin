package com.blacklabs.linkbin.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.blacklabs.linkbin.data.Prefs
import com.blacklabs.linkbin.ui.common.BubbleStyles
import com.blacklabs.linkbin.ui.common.CatalogFavButton
import com.blacklabs.linkbin.ui.common.CatalogPrefs
import com.blacklabs.linkbin.ui.common.CatalogTools
import com.blacklabs.linkbin.ui.common.SurfaceStyles2
import com.blacklabs.linkbin.ui.common.TileStyles
import com.blacklabs.linkbin.ui.common.ToolPill
import com.blacklabs.linkbin.ui.common.surface2
import com.blacklabs.linkbin.ui.home.HomePins
import com.blacklabs.linkbin.ui.home.tileLook
import com.blacklabs.linkbin.ui.theme.Cat
import com.blacklabs.linkbin.ui.theme.LocalLook
import com.blacklabs.linkbin.ui.theme.Studio
import com.blacklabs.linkbin.ui.theme.ThemeSpec
import com.blacklabs.linkbin.ui.theme.ornament

private fun rawStyle(prefs: Prefs, key: String) = when (key) {
    "tile.all" -> prefs.homeTileStyle
    "pin.style", "bubble.sent", "bubble.received" -> prefs.custom(key, "theme")
    else -> prefs.custom(key, "inherit")
}

/** Paints one saved tile/bubble style (old Studio art or the procedural set) on a preview. */
private fun Modifier.styleSurface(id: String, look: ThemeSpec, mine: Boolean = false, base: Color = look.accent): Modifier {
    if (SurfaceStyles2.parse(id) != null) {
        return surface2(id, look.accent, look.accent2, look.solid, look.dark, mine = mine, base = base)
    }
    val art = Studio.parse(id)
    val shape = art?.shape ?: RoundedCornerShape(18.dp)
    return clip(shape)
        .background(if (art != null) tileLook(look, Cat.LINKS, id).bg else androidx.compose.ui.graphics.SolidColor(base))
        .border(1.dp, look.accent.copy(alpha = 0.36f), shape)
        .ornament(art, look.accent)
}

@Composable
private fun BubblePair(id: String, look: ThemeSpec, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            Modifier.align(Alignment.Start)
                .styleSurface(id, look, mine = false, base = look.card)
                .padding(horizontal = 12.dp, vertical = 7.dp)
        ) {
            Text(
                "Hello from LinkSouls", fontSize = 13.sp,
                color = SurfaceStyles2.textColor(id, look.text, look.card) ?: look.text
            )
        }
        Box(
            Modifier.align(Alignment.End)
                .styleSurface(id, look, mine = true, base = look.accent)
                .padding(horizontal = 12.dp, vertical = 7.dp)
        ) {
            Text(
                "On my way ✓✓", fontSize = 13.sp,
                color = SurfaceStyles2.textColor(id, Color.White, look.accent) ?: Color.White
            )
        }
    }
}

/**
 * Tile, pinned-shortcut and LinkSouls bubble styles in one picker. Styles are saved to the
 * same keys the home tiles and LinkSouls already read (tile.all / tile.<name> / pin.style /
 * bubble.sent / bubble.received / bubble.message...), so applying one is instant.
 */
@Composable
fun TileBubblePicker(prefs: Prefs, initial: String = "tile.all", close: () -> Unit) {
    val groups = listOf("Tiles", "Pinned", "LinkSouls")
    val targets = listOf(
        listOf("tile.all" to "All tiles") + TileNames.map { "tile." + it.first to it.second.substringBefore(" (") },
        listOf("pin.style" to "All shortcuts") + HomePins.list(prefs).map { "pin.style." + it.target to it.label },
        listOf("bubble.sent" to "Sent", "bubble.received" to "Received") +
            if (initial.startsWith("bubble.message.")) listOf(initial to "This message") else emptyList()
    )
    var target by rememberSaveable { mutableStateOf(initial) }
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf("all") }
    val group = targets.indexOfFirst { list -> list.any { it.first == target } }.coerceAtLeast(0)
    val selected = rawStyle(prefs, target)
    val individual = target.startsWith("bubble.message.") || target.startsWith("pin.style.") ||
        (target.startsWith("tile.") && target != "tile.all")
    val kind = if (group == 2) "bubble" else "tile"
    val catalog = if (group == 2) BubbleStyles.list else TileStyles.list
    val favKey = prefs.custom("cat.fav.$kind", "")
    val recentKey = prefs.custom("cat.recent.$kind", "")
    val shown = remember(group, query, filter, favKey, recentKey) {
        CatalogPrefs.filter(prefs, kind, filter, query, catalog, { it.first }, { it.second })
    }
    fun save(value: String) {
        if (target == "tile.all") prefs.saveHomeTileStyle(value) else prefs.saveCustom(target, value)
        CatalogPrefs.pushRecent(prefs, kind, value)
    }
    val look = LocalLook.current
    Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.safeDrawingPadding().padding(horizontal = 16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Tile & bubble styles", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "${TileStyles.list.size} tile styles · ${BubbleStyles.list.size} LinkSouls bubble styles",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(onClick = close) { Text("Done") }
                }
                TabRow(selectedTabIndex = group) {
                    groups.forEachIndexed { i, label ->
                        Tab(group == i, { target = targets[i].first().first }, text = { Text(label) })
                    }
                }
                key(group) {
                    val row = rememberLazyListState(targets[group].indexOfFirst { it.first == target }.coerceAtLeast(0))
                    LazyRow(state = row, horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(vertical = 8.dp)) {
                        items(targets[group], key = { it.first }) { (id, label) ->
                            ToolPill(target == id, { target = id }, label = { Text(label) })
                        }
                    }
                }
                AutoChangeBar(prefs, when (group) { 1 -> "pinned"; 2 -> "bubbles"; else -> "tiles" })
                Spacer(Modifier.height(6.dp))
                val fallback = if (individual) "inherit" else "theme"
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        SurfaceStyles2.label(selected) ?: when (selected) {
                            "inherit" -> "Following default"
                            "theme" -> "Original style"
                            else -> selected.replaceFirstChar { it.uppercase() }
                        },
                        Modifier.weight(1f), fontWeight = FontWeight.SemiBold
                    )
                    TextButton(onClick = { save(fallback) }) { Text(if (individual) "Use default" else "Reset") }
                }
                // Live preview on real content for the category being styled.
                when (group) {
                    2 -> BubblePair(selected, look, Modifier.fillMaxWidth().padding(vertical = 6.dp))
                    1 -> Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("AppClone", "LinkFiles", "LinkSouls").forEach { label ->
                            Box(
                                Modifier.styleSurface(selected, look, base = look.accent)
                                    .padding(horizontal = 14.dp, vertical = 9.dp)
                            ) {
                                Text(
                                    label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                                    color = SurfaceStyles2.textColor(selected, look.text, look.accent) ?: look.text
                                )
                            }
                        }
                    }
                    else -> Box(
                        Modifier.fillMaxWidth().height(64.dp).styleSurface(selected, look, base = look.cat(Cat.LINKS)),
                        Alignment.CenterStart
                    ) {
                        Column(Modifier.padding(horizontal = 16.dp)) {
                            Text(
                                "Web Links", fontWeight = FontWeight.Bold,
                                color = SurfaceStyles2.textColor(selected, look.text, look.cat(Cat.LINKS)) ?: look.text
                            )
                            Text(
                                "124 saved · AppClone and LinkFiles tiles follow too", fontSize = 12.sp,
                                color = (SurfaceStyles2.textColor(selected, look.subText, look.cat(Cat.LINKS)) ?: look.subText)
                                    .copy(alpha = 0.85f)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                CatalogTools(query, { query = it }, filter, { filter = it },
                    onShuffle = { catalog.randomOrNull()?.let { save(it.first) } },
                    placeholder = if (group == 2) "Search bubble styles" else "Search tile styles")
                if (shown.isEmpty()) {
                    Text("No styles match. Clear the search to see the whole catalog.",
                        Modifier.padding(vertical = 16.dp), style = MaterialTheme.typography.bodyMedium)
                }
                LazyVerticalGrid(
                    GridCells.Adaptive(158.dp), Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(vertical = 10.dp)
                ) {
                    items(shown, key = { it.first }) { (id, name) ->
                        val active = selected == id
                        Box(
                            Modifier.clip(RoundedCornerShape(18.dp))
                                .border(
                                    if (active) 2.5.dp else 0.dp,
                                    if (active) MaterialTheme.colorScheme.primary else Color.Transparent,
                                    RoundedCornerShape(18.dp)
                                )
                                .clickable { save(id) }.padding(8.dp)
                        ) {
                            Column {
                                if (group == 2) {
                                    BubblePair(id, look, Modifier.fillMaxWidth().height(76.dp))
                                } else {
                                    Box(
                                        Modifier.fillMaxWidth().height(76.dp)
                                            .styleSurface(id, look, base = look.cat(Cat.LINKS)),
                                        Alignment.Center
                                    ) {
                                        Text(
                                            if (group == 1) "Shortcut" else "Web Links",
                                            fontSize = 14.sp, fontWeight = FontWeight.Medium,
                                            color = SurfaceStyles2.textColor(id, look.text, look.cat(Cat.LINKS)) ?: look.text
                                        )
                                    }
                                }
                                Text(
                                    (if (active) "✓ " else "") + name, fontSize = 13.sp,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                    modifier = Modifier.padding(top = 8.dp, end = 30.dp), maxLines = 2
                                )
                            }
                            CatalogFavButton(prefs, kind, id, Modifier.align(Alignment.TopEnd))
                        }
                    }
                }
                Spacer(Modifier.width(2.dp))
            }
        }
    }
}
