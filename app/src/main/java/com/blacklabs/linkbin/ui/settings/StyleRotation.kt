package com.blacklabs.linkbin.ui.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.blacklabs.linkbin.data.Prefs
import com.blacklabs.linkbin.keyboard.LinkKeysPrefs
import com.blacklabs.linkbin.keyboard.LinkKeysThemes
import com.blacklabs.linkbin.ui.common.CatalogPrefs
import com.blacklabs.linkbin.ui.common.PopupStyles
import com.blacklabs.linkbin.ui.common.TabLooks
import com.blacklabs.linkbin.ui.common.ToolPill
import com.blacklabs.linkbin.ui.common.packNames
import com.blacklabs.linkbin.ui.common.surface2
import com.blacklabs.linkbin.ui.explorer.ExplorerThemes
import com.blacklabs.linkbin.ui.nav.*
import com.blacklabs.linkbin.ui.theme.*

internal fun rotationDue(interval: String, last: Long, now: Long, opening: Boolean): Boolean {
    if (interval == "open") return opening
    val minutes = interval.toLongOrNull() ?: return false
    return minutes in 1L..10080L && (now < last || now - last >= minutes * 60_000L)
}

/**
 * One rotatable style. Persisted in Prefs custom keys:
 *  rotate.<id>.interval  "0" off · "open" every app open · minutes (60 hourly, 1440 daily)
 *  rotate.<id>.source    "all" whole catalog · "fav" only favourites
 *  rotate.<id>.last      last change (ms)
 * [favKind] is the CatalogPrefs kind whose stars form the favourites pool;
 * [favPool] overrides it for catalogs with their own favourites store.
 */
private class Rotation(
    val id: String, val title: String, val options: List<String>,
    val current: Prefs.() -> String = { custom(id, "") },
    val apply: Prefs.(String) -> Unit = { saveCustom(id, it) },
    val favKind: String? = null,
    val favPool: ((Prefs) -> List<String>)? = null
) {
    val interval = "rotate.$id.interval"
    val stamp = "rotate.$id.last"
    val sourceKey = "rotate.$id.source"

    fun favourites(prefs: Prefs): List<String> =
        favPool?.invoke(prefs)
            ?: favKind?.let { kind -> CatalogPrefs.favourites(prefs, kind).filter { it in options } }
            ?: emptyList()

    fun pool(prefs: Prefs): List<String> =
        if (prefs.custom(sourceKey, "all") == "fav") favourites(prefs) else options

    /** Applies a different style from the pool. False = pool cannot change anything. */
    fun change(prefs: Prefs, now: Long): Boolean {
        val pool = pool(prefs)
        if (pool.isEmpty()) return false
        val cur = current(prefs)
        if (pool.size == 1 && pool[0] == cur) {
            prefs.saveCustom(stamp, now.toString())
            return false
        }
        val index = pool.indexOf(cur)
        val next = when {
            prefs.custom("rotate.order", "random") == "next" -> (index + 1) % pool.size
            index < 0 -> pool.indices.random()
            else -> (index + (1 until pool.size).random()) % pool.size
        }
        apply(prefs, pool[next])
        prefs.saveCustom(stamp, now.toString())
        return current(prefs) != cur
    }
}

/** Every launcher-icon border shape x colour (borderless shapes have one combo). */
private val appIconCombos: List<String> by lazy {
    AppIcons.shapes.flatMap { (shape, _) ->
        if (shape == "none" || shape == "nonelight") listOf("$shape:cream")
        else AppIcons.colors.map { (color, _) -> "$shape:$color" }
    }
}

private val rotations by lazy {
    val art = Studio.choices.map { it.first }
    val tileArt = com.blacklabs.linkbin.ui.common.TileStyles.list.map { it.first }
    val bubbleArt = com.blacklabs.linkbin.ui.common.BubbleStyles.list.map { it.first }
    val themes = object : AbstractList<String>() {
        override val size = ThemeEngine.count
        override fun get(index: Int) = ThemeFamilies[index / ThemePalettes.size].key + "_" + ThemePalettes[index % ThemePalettes.size].key
    }
    listOf(
        Rotation("bar", "Bottom bar", BarKit.presets.map { it.second.encode() },
            { barConfig().encode() }, { BarConfig.decode(it)?.let { bar -> saveBar(bar) } },
            favPool = { prefs -> prefs.savedBars().map { it.second.encode() }.distinct() }),
        Rotation("glyph.pack", "Icon pack", packNames.indices.map { it.toString() },
            { custom("glyph.pack", "203") }, { saveCustom("glyph.pack", it) }, favKind = "icon"),
        Rotation("tile", "Home tiles", tileArt, { homeTileStyle }, { saveHomeTileStyle(it) }, favKind = "tile"),
        Rotation("pin.style", "Pinned shortcuts", tileArt, favKind = "tile"),
        Rotation("bubble.sent", "LinkSouls sent messages", bubbleArt, favKind = "bubble"),
        Rotation("bubble.received", "LinkSouls received messages", bubbleArt, favKind = "bubble"),
        Rotation("popup.style", "Popups", PopupStyles.list.map { it.first },
            { custom("popup.style", "classic") }, { saveCustom("popup.style", it) }, favKind = "popup"),
        Rotation("fx.theme", "Explorer themes", ExplorerThemes.all.map { it.id },
            { custom("fx.theme", "mt-graphite-0") },
            { saveCustom("fx.theme", it); saveCustom("fx.themeMode", "manual") },
            favPool = { prefs ->
                val ids = ExplorerThemes.all.map { it.id }.toSet()
                prefs.custom("fx.themeFavs", "").split(',').filter { it in ids }
            }),
        Rotation("linkkeys.theme", "LinkKeys themes", (0 until LinkKeysThemes.count).map { "t$it" },
            { LinkKeysPrefs(appContext).themeId },
            {
                val lk = LinkKeysPrefs(appContext)
                lk.themeMode = "manual"; lk.themeId = it; lk.pushThemeRecent(it)
            },
            favPool = { prefs ->
                LinkKeysPrefs(prefs.appContext).themeFavs()
                    .filter { it.removePrefix("t").toIntOrNull() in 0 until LinkKeysThemes.count }
            }),
        Rotation("app.icon", "App icon border & shape", appIconCombos,
            {
                val shape = custom("app.icon.shape", "soft")
                shape + ":" + if (shape == "none" || shape == "nonelight") "cream" else custom("app.icon.color", "cream")
            },
            {
                val shape = it.substringBefore(':'); val color = it.substringAfter(':', "cream")
                if (AppIcons.apply(appContext, shape, color)) {
                    saveCustom("app.icon.shape", shape); saveCustom("app.icon.color", color)
                    CatalogPrefs.pushRecent(this, "appicon", it)
                }
            },
            favPool = { prefs ->
                CatalogPrefs.favourites(prefs, "appicon").map { combo ->
                    val shape = combo.substringBefore(':')
                    if (shape == "none" || shape == "nonelight") "$shape:cream" else combo
                }.filter { it in appIconCombos }.distinct()
            }),
        Rotation("font.family", "Fonts", AppFonts.list.map { it.first }.filterNot { it == "custom" }),
        Rotation("wall", "Wallpaper", Wallpapers.presets.map { it.key }, { wallpaper }, { saveWallpaperPreset(it) }),
        Rotation("links", "Link cards", TabLooks.cards.map { it.first }, { linkCardStyle }, { saveLinkCardStyle(it) }),
        Rotation("folders", "Folder icons", listOf("colorful", "mono", "outline"), { folderStyle }, { saveFolderStyle(it) }),
        Rotation("tool.pills", "Tool pills", art),
        Rotation("settings.style", "Settings layout", SettingsLook.styles.map { it.first }),
        Rotation("settings.icons", "Settings icons", SettingsLook.icons.map { it.first }),
        Rotation("tools.layout", "Tools layout", listOf("Grid", "List"), { custom("tools.layout", "Grid") })
    ) + toolScreens.map { (id, title) -> Rotation("tool.$id", "$title · theme", themes) } + TabLooks.tabs.flatMap { (id, label) ->
        listOf(
            Rotation("tab.$id.header", "$label · heading", TabLooks.headers.map { it.first }),
            Rotation("tab.$id.bg", "$label · background", TabLooks.backgrounds.map { it.first }),
            Rotation("tab.$id.accent", "$label · accent", TabLooks.accents.map { it.first }),
            Rotation("tab.$id.card", "$label · cards", TabLooks.cards.map { it.first }),
            Rotation("tab.$id.corners", "$label · corners", TabLooks.corners.map { it.first })
        )
    }
}

internal fun rotateStyles(prefs: Prefs, opening: Boolean) {
    if (!prefs.hasStyleSchedules()) return
    val now = System.currentTimeMillis()
    for (item in rotations) {
        val last = prefs.custom(item.stamp, "0").toLongOrNull() ?: 0L
        if (rotationDue(prefs.custom(item.interval, "0"), last, now, opening)) item.change(prefs, now)
    }
}


// ---------------------------------------------------------------------------------------------
// Auto-change inside every customization category.
//
// Each category screen shows an [AutoChangeBar]: Off / Daily / Hourly / Every app
// open + Shuffle now, picking from All or Favourites. Settings persist in Prefs
// (rotate.<id>.interval/source/last; themes keep theme.auto.*) and are applied by
// [rotateStyles] + ThemeAuto, which MainActivity already calls on open and every
// 30 s while LinkBin is on screen. LinkKeys also checks on keyboard open
// (LinkKeysThemes.onKeyboardOpen from the IME service).
// ---------------------------------------------------------------------------------------------

internal class AutoCategory(
    val id: String, val title: String, val rotationIds: List<String>,
    val hint: String? = null,
    val onEnable: (Prefs) -> Unit = {}
)

internal val autoCategories = listOf(
    AutoCategory("theme", "Themes", emptyList()),
    AutoCategory("icons", "Icons", listOf("glyph.pack")),
    AutoCategory("tiles", "Tiles", listOf("tile"),
        "Changes the style for all tiles; a style you set on one tile still wins for that tile."),
    AutoCategory("pinned", "Pinned shortcuts", listOf("pin.style")),
    AutoCategory("bubbles", "Bubbles", listOf("bubble.sent", "bubble.received"),
        "Sent and received bubbles each get their own new style."),
    AutoCategory("popups", "Popups", listOf("popup.style")),
    AutoCategory("explorer", "Explorer themes", listOf("fx.theme"),
        "Follow-app mode stays until you pick an interval or shuffle here.",
        onEnable = { it.saveCustom("fx.themeMode", "manual") }),
    AutoCategory("linkkeys", "LinkKeys themes", listOf("linkkeys.theme"),
        "Follow-app mode stays until you pick an interval or shuffle here. Changes also apply when the keyboard opens.",
        onEnable = { LinkKeysPrefs(it.appContext).themeMode = "manual" }),
    AutoCategory("bar", "Bottom bar", listOf("bar"),
        "Favourites are the bars you saved with \"Save as my bar\"."),
    AutoCategory("appicon", "App icon", listOf("app.icon"),
        "Changes the border shape and colour together. Your launcher may take a few seconds to show the new icon.")
)

internal fun autoCategory(id: String): AutoCategory = autoCategories.first { it.id == id }

private fun rotationsOf(cat: AutoCategory): List<Rotation> =
    cat.rotationIds.mapNotNull { id -> rotations.firstOrNull { it.id == id } }

internal fun autoInterval(prefs: Prefs, cat: AutoCategory): String =
    if (cat.id == "theme") prefs.custom("theme.auto.every", "0")
    else rotationsOf(cat).firstOrNull()?.let { prefs.custom(it.interval, "0") } ?: "0"

internal fun autoSource(prefs: Prefs, cat: AutoCategory): String =
    if (cat.id == "theme") prefs.custom("theme.auto.source", "all")
    else rotationsOf(cat).firstOrNull()?.let { prefs.custom(it.sourceKey, "all") } ?: "all"

internal fun autoFavCount(prefs: Prefs, cat: AutoCategory): Int =
    if (cat.id == "theme") ThemeAuto.favouriteFamilies(prefs).size
    else rotationsOf(cat).firstOrNull()?.favourites(prefs)?.size ?: 0

internal fun autoIntervalLabel(interval: String): String = when (interval) {
    "0" -> "Off"
    "60" -> "Hourly"
    "1440" -> "Daily"
    "open" -> "Every app open"
    else -> ThemeAuto.intervals.firstOrNull { it.first == interval }?.second ?: "On"
}

/** One-line current auto status, shown on the category screen. */
internal fun autoStatus(prefs: Prefs, cat: AutoCategory): String {
    val interval = autoInterval(prefs, cat)
    if (interval == "0") return "Auto-change off"
    val source = if (autoSource(prefs, cat) == "fav") "Favourites (${autoFavCount(prefs, cat)})" else "All styles"
    return "Auto: ${autoIntervalLabel(interval)} · from $source"
}

internal fun setAuto(prefs: Prefs, cat: AutoCategory, interval: String, source: String) {
    if (cat.id == "theme") {
        if (prefs.custom("theme.auto.every", "0") != interval) {
            prefs.saveCustom("theme.auto.last", System.currentTimeMillis().toString())
        }
        prefs.saveCustom("theme.auto.every", interval)
        prefs.saveCustom("theme.auto.source", source)
        return
    }
    for (item in rotationsOf(cat)) {
        if (prefs.custom(item.interval, "0") != interval) {
            prefs.saveCustom(item.stamp, System.currentTimeMillis().toString())
        }
        prefs.saveCustom(item.interval, interval)
        prefs.saveCustom(item.sourceKey, source)
    }
    if (interval != "0") cat.onEnable(prefs)
}

/** Shuffle now: apply a different style from the chosen source immediately. */
internal fun shuffleAuto(prefs: Prefs, cat: AutoCategory): Boolean {
    if (cat.id == "theme") return ThemeAuto.switchNow(prefs)
    val now = System.currentTimeMillis()
    var changed = false
    for (item in rotationsOf(cat)) if (item.change(prefs, now)) changed = true
    return changed
}

/**
 * Older explorer/LinkKeys daily/random modes become the matching auto-change
 * interval the first time the category screen is opened, so the bar always
 * shows the truth. Until then the legacy mode keeps working untouched.
 */
private fun migrateLegacyAuto(prefs: Prefs, cat: AutoCategory) {
    if (autoInterval(prefs, cat) != "0") return
    val legacy = when (cat.id) {
        "explorer" -> prefs.custom("fx.themeMode", "manual")
        "linkkeys" -> LinkKeysPrefs(prefs.appContext).themeMode
        else -> return
    }
    val interval = when (legacy) { "daily" -> "1440"; "random" -> "open"; else -> return }
    setAuto(prefs, cat, interval, "all")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AutoChangeBar(
    prefs: Prefs, categoryId: String,
    modifier: Modifier = Modifier,
    /** Shuffle actually changed the applied style (sync local screen state). */
    onApplied: () -> Unit = {},
    /** Interval/source changed (sync local screen state). */
    onChanged: () -> Unit = {}
) {
    val cat = autoCategory(categoryId)
    LaunchedEffect(categoryId) { migrateLegacyAuto(prefs, cat) }
    val interval = autoInterval(prefs, cat)
    val source = autoSource(prefs, cat)
    val favs = autoFavCount(prefs, cat)
    Surface(
        modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Autorenew, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
                Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                    Text("Auto-change · ${cat.title}", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                    Text(autoStatus(prefs, cat), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                TextButton(onClick = { if (shuffleAuto(prefs, cat)) onApplied() }) { Text("Shuffle now") }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("0" to "Off", "1440" to "Daily", "60" to "Hourly", "open" to "Every app open").forEach { (key, label) ->
                    ToolPill(selected = interval == key, onClick = { setAuto(prefs, cat, key, source); onChanged() },
                        label = { Text(label) })
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Pick from", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                ToolPill(selected = source != "fav", onClick = { setAuto(prefs, cat, interval, "all"); onChanged() },
                    label = { Text("All") })
                ToolPill(selected = source == "fav", onClick = { setAuto(prefs, cat, interval, "fav"); onChanged() },
                    label = { Text("Favourites ($favs)") })
            }
            val note = when {
                source == "fav" && favs == 0 ->
                    "No favourites yet — star some styles first, or auto-change has nothing to pick."
                source == "fav" && favs == 1 ->
                    "Only one favourite, so there is nothing to rotate to yet."
                else -> cat.hint
            }
            if (note != null) Text(note, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
internal fun RotationDialog(prefs: Prefs, close: () -> Unit) {
    Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize().safeDrawingPadding().padding(10.dp), shape = MaterialTheme.shapes.large) {
            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Auto styles", Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
                    TextButton(onClick = close) { Text("Done") }
                }
                var active by remember { mutableStateOf(rotations.first()) }
                val selected = active.current(prefs)
                val spec = if (active.id.startsWith("tool.") && active.id != "tool.pills" && selected.isNotEmpty()) com.blacklabs.linkbin.ui.common.ThemeCatalog2.resolve(selected) else currentSpec(prefs)
                if (androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp > 540) {
                    ThemeProvider(spec, prefs.corners) {
                        Box(Modifier.fillMaxWidth().height(104.dp), contentAlignment = Alignment.Center) {
                            ThemeBackground(spec)
                            when (active.id) {
                                "bar", "glyph.pack" -> BarPreview(prefs.barConfig(), barTabsFrom(prefs.navTabs), Modifier.fillMaxSize())
                                "popup.style" -> com.blacklabs.linkbin.ui.common.PopupPreview(selected, Modifier.fillMaxWidth(.84f))
                                else -> {
                                    val art = Studio.parse(selected) ?: spec.design?.art
                                    val surfaceShape = com.blacklabs.linkbin.ui.common.SurfaceStyles2.shape(selected)
                                        ?: art?.shape ?: MaterialTheme.shapes.large
                                    Surface(
                                        Modifier.then(
                                            if (com.blacklabs.linkbin.ui.common.SurfaceStyles2.parse(selected) != null)
                                                Modifier.surface2(
                                                    selected, spec.accent, spec.accent2, spec.solid, spec.dark
                                                )
                                            else Modifier.ornament(art, spec.accent)
                                        ),
                                        shape = surfaceShape
                                    ) {
                                        Column(Modifier.padding(12.dp)) {
                                            Text(active.title, style = MaterialTheme.typography.titleMedium)
                                            Text(com.blacklabs.linkbin.ui.common.SurfaceStyles2.label(selected)
                                                ?: when {
                                                    active.id.startsWith("tool.") || selected.isBlank() -> spec.name
                                                    active.id == "fx.theme" -> ExplorerThemes.byId(selected).name
                                                    active.id == "linkkeys.theme" ->
                                                        LinkKeysThemes.byId(selected, LinkKeysPrefs(prefs.appContext)).name
                                                    active.id == "app.icon" -> {
                                                        val shape = AppIcons.shapes.firstOrNull { it.first == selected.substringBefore(':') }?.second
                                                        val color = AppIcons.colors.firstOrNull { it.first == selected.substringAfter(':', "") }?.second
                                                        listOfNotNull(shape, color).joinToString(" · ").ifEmpty { selected }
                                                    }
                                                    else -> selected
                                                },
                                                maxLines = 1, style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                Choices(ThemeAuto.orders, prefs.custom("rotate.order", "random")) { prefs.saveCustom("rotate.order", it) }
                var filter by remember { mutableStateOf("") }
                OutlinedTextField(filter, { filter = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Find a style or tab") })
                LazyColumn(Modifier.weight(1f)) {
                    items(rotations.filter { it.title.contains(filter.trim(), true) }, key = { it.id }) { item ->
                        val interval = prefs.custom(item.interval, "0")
                        var expanded by remember { mutableStateOf(false) }
                        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(item.title, style = MaterialTheme.typography.titleSmall)
                                if (item.id.startsWith("tool.") && item.id != "tool.pills") {
                                    val key = item.current(prefs)
                                    Text(if (key.isEmpty()) "Follows app" else com.blacklabs.linkbin.ui.common.ThemeCatalog2.resolve(key).name, style = MaterialTheme.typography.bodySmall)
                                    Row {
                                        TextButton({ prefs.saveCustom(item.id, currentSpec(prefs).id) }) { Text("Pin current theme") }
                                        if (key.isNotEmpty()) TextButton({
                                            prefs.saveCustom(item.interval, "0")
                                            prefs.saveCustom(item.id, "")
                                        }) { Text("Reset") }
                                    }
                                }
                                if (item.favKind != null || item.favPool != null) {
                                    val source = prefs.custom(item.sourceKey, "all")
                                    val favs = item.favourites(prefs).size
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        ToolPill(selected = source != "fav",
                                            onClick = { prefs.saveCustom(item.sourceKey, "all") },
                                            label = { Text("All") })
                                        ToolPill(selected = source == "fav",
                                            onClick = { prefs.saveCustom(item.sourceKey, "fav") },
                                            label = { Text("Favourites ($favs)") })
                                    }
                                    if (source == "fav" && favs == 0) Text(
                                        "No favourites yet — star some first.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                                Box {
                                    OutlinedButton({ active = item; expanded = true }) {
                                        Text(ThemeAuto.intervals.firstOrNull { it.first == interval }?.second ?: "Off")
                                    }
                                    DropdownMenu(expanded, { expanded = false }) {
                                        ThemeAuto.intervals.forEach { (key, label) ->
                                            DropdownMenuItem(text = { Text(label) }, onClick = {
                                                prefs.saveCustom(item.stamp, System.currentTimeMillis().toString())
                                                prefs.saveCustom(item.interval, key)
                                                expanded = false
                                            })
                                        }
                                    }
                                }
                            }
                            TextButton({ active = item; item.change(prefs, System.currentTimeMillis()) }) { Text("Change now") }
                        }
                        HorizontalDivider()
                    }
                }
                TextButton({
                    rotations.filter { prefs.custom(it.interval, "0") != "0" }.forEach { prefs.saveCustom(it.interval, "0") }
                    prefs.saveCustom("theme.auto.every", "0")
                }) {
                    Text("Stop all style schedules")
                }
            }
        }
    }
}
