package com.blacklabs.linkbin.ui.settings

import com.blacklabs.linkbin.ui.common.CatalogFavButton
import com.blacklabs.linkbin.ui.common.CatalogPrefs
import com.blacklabs.linkbin.ui.common.CatalogTools
import com.blacklabs.linkbin.ui.common.ThemeCatalog2
import com.blacklabs.linkbin.ui.common.ToolPill
import androidx.compose.material.icons.rounded.Bookmarks

import com.blacklabs.linkbin.ui.common.AlertDialog
import androidx.compose.ui.graphics.Brush
import com.blacklabs.linkbin.ui.theme.ThemePalettes
import com.blacklabs.linkbin.ui.theme.ThemeAuto
import com.blacklabs.linkbin.ui.theme.ThemeGroups
import com.blacklabs.linkbin.ui.theme.ThemeFamilies
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material3.Tab
import androidx.compose.material3.ScrollableTabRow
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import com.blacklabs.linkbin.ui.common.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.blacklabs.linkbin.VaultViewModel
import com.blacklabs.linkbin.data.Prefs
import com.blacklabs.linkbin.ui.common.ItemLook
import com.blacklabs.linkbin.ui.common.LocalItemLook
import com.blacklabs.linkbin.ui.common.itemLookFrom
import com.blacklabs.linkbin.ui.home.CategoryTile
import com.blacklabs.linkbin.ui.home.ChipData
import com.blacklabs.linkbin.ui.home.HomeChips
import com.blacklabs.linkbin.ui.home.HomeSearchBox
import com.blacklabs.linkbin.ui.home.HomeTopBar
import com.blacklabs.linkbin.ui.home.QuickAction
import com.blacklabs.linkbin.ui.home.QuickCreateCard
import com.blacklabs.linkbin.ui.nav.AllBarTabs
import com.blacklabs.linkbin.ui.nav.LinkBinBottomBar
import com.blacklabs.linkbin.ui.nav.barConfig
import com.blacklabs.linkbin.ui.nav.barTabsFrom
import com.blacklabs.linkbin.ui.theme.Cat
import com.blacklabs.linkbin.ui.theme.LocalLook
import com.blacklabs.linkbin.ui.theme.ThemeBackground
import com.blacklabs.linkbin.ui.theme.ThemeEngine
import com.blacklabs.linkbin.ui.theme.ThemeProvider
import com.blacklabs.linkbin.ui.theme.ThemeSpec

/** Header row for the full-screen settings pages that scroll with their own lists. */
@Composable
fun PageHeader(title: String, subtitle: String? = null, onBack: () -> Unit, trailing: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp).clip(RoundedCornerShape(22.dp)).background(androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(MaterialTheme.colorScheme.primaryContainer.copy(alpha = .6f), MaterialTheme.colorScheme.surfaceContainer))).padding(vertical = 6.dp, horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            if (subtitle != null) Text(subtitle, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        trailing()
    }
}

/** A phone-sized copy of the LinkBin home screen drawn in any theme, used for previews. */
@Composable
fun HomeMock(prefs: Prefs) {
    val look = LocalLook.current
    Box(Modifier.requiredSize(380.dp, 800.dp)) {
        ThemeBackground(look)
        Column(Modifier.fillMaxSize().padding(start = 16.dp, end = 16.dp, top = 34.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            HomeTopBar(null, badge = true, onBell = {}, onProfile = {})
            HomeSearchBox("", {}, {}, {}, {})
            HomeChips(listOf(ChipData("All (248)", null) {}, ChipData("Web Links (124)", look.cat(Cat.LINKS)) {}, ChipData("PDFs & Docs (42)", look.cat(Cat.DOCS)) {}, ChipData("Excel (18)", look.cat(Cat.SHEETS)) {}), 0)
            QuickCreateCard("", {}, {}, {}, listOf(
                QuickAction("Link", look.cat(Cat.LINKS)) {}, QuickAction("New Excel", look.cat(Cat.SHEETS)) {},
                QuickAction("New Doc", look.cat(Cat.DOCS)) {}, QuickAction("Upload", look.cat(Cat.MEDIA)) {}
            ))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CategoryTile(Cat.LINKS, "Web Links", "124 saved · Import Chrome", "Active", Modifier.weight(1f), prefs.homeTileStyle, onClick = {})
                CategoryTile(Cat.DOCS, "PDFs & Docs", "42 docs · PDF reader & editor", null, Modifier.weight(1f), prefs.homeTileStyle, onClick = {})
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CategoryTile(Cat.SHEETS, "Excel & Word", "18 sheets · Full editor", null, Modifier.weight(1f), prefs.homeTileStyle, onClick = {})
                CategoryTile(Cat.MEDIA, "Photos & Videos", "56 items · Editor", null, Modifier.weight(1f), prefs.homeTileStyle, onClick = {})
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CategoryTile(Cat.APPS, "APKs & Apps", "26 saved · Batch install", null, Modifier.weight(1f), prefs.homeTileStyle, onClick = {})
                CategoryTile(Cat.BACKUP, "Backup & Restore", "12 backups · Drive", null, Modifier.weight(1f), prefs.homeTileStyle, onClick = {})
            }
        }
        LinkBinBottomBar(prefs.barConfig(), barTabsFrom(prefs.navTabs), "home", 8.dp, {}, {}, Modifier.align(Alignment.BottomCenter))
    }
}

/** Scaled-down live preview of the home screen in a theme. */
@Composable
fun ThemeThumb(spec: ThemeSpec, prefs: Prefs, width: Dp, selected: Boolean, onClick: () -> Unit) {
    val height = width * (800f / 380f)
    val scale = width.value / 380f
    Box(
        Modifier.size(width, height).clip(RoundedCornerShape(18.dp))
            .border(if (selected) 3.dp else 1.dp, if (selected) MaterialTheme.colorScheme.primary else Color(0x22000000), RoundedCornerShape(18.dp))
    ) {
        ThemeProvider(spec, prefs.corners) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Box(Modifier.graphicsLayer { scaleX = scale; scaleY = scale }) { HomeMock(prefs) }
            }
        }
        // catch taps so nothing inside the preview reacts
        Box(Modifier.fillMaxSize().clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick))
        if (selected) Icon(Icons.Rounded.CheckCircle, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).background(Color.White, CircleShape))
    }
}

/** Browse designs first, then compare the selected design in every colour. */
@Composable
fun ThemeGalleryScreen(vm: VaultViewModel) {
    val prefs = vm.prefs
    val current = ThemeCatalog2.resolve(prefs.themeId)
    var tone by rememberSaveable { mutableStateOf(if (current.dark) "dark" else "light") }
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf("all") }
    var family by rememberSaveable { mutableStateOf<String?>(null) }
    var preview by remember { mutableStateOf<ThemeSpec?>(null) }
    var autoAsk by remember { mutableStateOf(false) }
    val favKey = prefs.custom("cat.fav.theme", "")
    val recentKey = prefs.custom("cat.recent.theme", "")
    val designs = remember(tone, query, filter, favKey, recentKey) {
        val dark = tone == "dark"
        val q = query.trim()
        val classic = com.blacklabs.linkbin.ui.theme.styleGallery(dark, query)
        val added = ThemeCatalog2.families.filter { f ->
            f.dark == dark && (q.isEmpty() || f.label.contains(q, true) || f.about.contains(q, true) || f.group.contains(q, true))
        }
        // New families first so the expansion is discoverable; search/favourites span both.
        CatalogPrefs.filter(prefs, "theme", filter, "", added + classic, { it.key }, { it.design?.label ?: it.label })
    }
    val shown = remember(family) { family?.let { ThemeCatalog2.ofFamily(it) }.orEmpty() }
    val grid = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
    androidx.compose.runtime.LaunchedEffect(query, tone, filter) { grid.scrollToItem(0) }
    fun apply(spec: ThemeSpec) {
        prefs.saveThemeId(spec.id); prefs.saveAccent("theme"); prefs.saveWallpaperPreset("theme")
        prefs.saveCustom("theme.auto.last", System.currentTimeMillis().toString())
        CatalogPrefs.pushRecent(prefs, "theme", spec.family)
        vm.say("Theme applied: " + spec.name)
    }
    fun shuffle() {
        val spec = ThemeCatalog2.resolve(ThemeCatalog2.shuffleId(tone == "dark", prefs.themeId))
        apply(spec)
    }
    val shellBack = com.blacklabs.linkbin.ui.nav.LocalShellBack.current
    fun goBack() {
        when {
            preview != null -> preview = null
            family != null -> family = null
            query.isNotBlank() || filter != "all" -> { query = ""; filter = "all" }
            else -> shellBack?.invoke()
        }
    }
    com.blacklabs.linkbin.InnerBackHandler { goBack() }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            PageHeader(family?.let { ThemeCatalog2.familyLabel(it) } ?: "Themes",
                if (family == null) "${designs.size} styles · ${ThemeCatalog2.palettes.size} colours each · ${ThemeCatalog2.count} themes"
                else "Choose a colour to preview", onBack = { goBack() }) {
                TextButton(onClick = { autoAsk = true }) { Text("Auto") }
            }
            if (family == null) {
                Column(Modifier.padding(horizontal = 12.dp)) {
                    CatalogTools(query, { query = it }, filter, { filter = it },
                        onShuffle = { shuffle() }, placeholder = "Find style, e.g. neon, royal, AMOLED")
                    AutoChangeBar(prefs, "theme", Modifier.padding(top = 8.dp))
                    Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("light" to "Light", "dark" to "Dark").forEach { (id, label) ->
                            ToolPill(tone == id, { tone = id }, label = { Text(label) })
                        }
                        Text(current.name, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, maxLines = 1)
                        TextButton({ vm.wallpaperSheet = true }) { Text("Wallpaper") }
                    }
                    // Live LinkSouls preview in the theme now in use.
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("LinkSouls", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Box(Modifier.clip(RoundedCornerShape(16.dp, 16.dp, 16.dp, 4.dp)).background(current.card)
                            .border(1.dp, current.cardBorder, RoundedCornerShape(16.dp, 16.dp, 16.dp, 4.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp)) {
                            Text("Hello!", fontSize = 12.sp, color = current.text)
                        }
                        Box(Modifier.clip(RoundedCornerShape(16.dp, 16.dp, 4.dp, 16.dp))
                            .background(Brush.linearGradient(listOf(current.accent, current.accent2)))
                            .padding(horizontal = 10.dp, vertical = 6.dp)) {
                            Text("Looks great", fontSize = 12.sp, color = Color.White)
                        }
                    }
                }
            }
            LazyVerticalGrid(
                GridCells.Adaptive(148.dp), Modifier.weight(1f),
                state = if (family == null) grid else androidx.compose.foundation.lazy.grid.rememberLazyGridState(),
                contentPadding = PaddingValues(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (family == null) {
                    if (designs.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {
                        TextButton({ query = ""; filter = "all" }) { Text("No matching style · Clear search") }
                    }
                    items(designs, key = { it.key }) { f ->
                        val example = remember(f.key, current.palette.key) {
                            ThemeCatalog2.resolve(f.key, current.palette.key)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box {
                                ThemeThumb(example, prefs, 146.dp, current.family == f.key) { family = f.key }
                                CatalogFavButton(prefs, "theme", f.key, Modifier.align(Alignment.TopStart).padding(6.dp))
                            }
                            Text(f.design?.label ?: f.label, fontWeight = FontWeight.Bold, fontSize = 13.sp,
                                modifier = Modifier.padding(top = 6.dp).clickable { family = f.key })
                            Text(f.about, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                        }
                    }
                } else {
                    items(shown, key = { it.id }) { spec ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box {
                                ThemeThumb(spec, prefs, 146.dp, spec.id == prefs.themeId) { preview = spec }
                                CatalogFavButton(prefs, "theme", spec.family, Modifier.align(Alignment.TopStart).padding(6.dp))
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
                                Box(Modifier.size(12.dp).clip(CircleShape).background(Brush.linearGradient(listOf(spec.accent, spec.accent2))))
                                Text("  " + spec.palette.name, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
    }
    if (autoAsk) {
        var every by remember { mutableStateOf(prefs.custom("theme.auto.every", "0")) }
        var scope by remember { mutableStateOf(prefs.custom("theme.auto.scope", "family")) }
        var order by remember { mutableStateOf(prefs.custom("theme.auto.order", "random")) }
        var source by remember { mutableStateOf(prefs.custom("theme.auto.source", "all")) }
        AlertDialog(
            onDismissRequest = { autoAsk = false },
            title = { Text("Change theme by itself") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("How often", fontWeight = FontWeight.SemiBold)
                    ThemeAuto.intervals.forEach { (k, l) -> RadioRow(l, every == k) { every = k } }
                    Text("Pick from", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp))
                    ThemeAuto.scopes.forEach { (k, l) -> RadioRow(l, scope == k) { scope = k } }
                    Text("Source", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp))
                    RadioRow("All styles (scope above)", source != "fav") { source = "all" }
                    RadioRow("Favourites only (${ThemeAuto.favouriteFamilies(prefs).size} starred)", source == "fav") { source = "fav" }
                    Text("Order", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp))
                    ThemeAuto.orders.forEach { (k, l) -> RadioRow(l, order == k) { order = k } }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    prefs.saveCustom("theme.auto.every", every); prefs.saveCustom("theme.auto.scope", scope); prefs.saveCustom("theme.auto.order", order); prefs.saveCustom("theme.auto.source", source)
                    prefs.saveCustom("theme.auto.last", System.currentTimeMillis().toString())
                    autoAsk = false
                    vm.say(if (every == "0") "Theme stays as it is" else "Theme will change: " + ThemeAuto.label(prefs))
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { autoAsk = false }) { Text("Cancel") } }
        )
    }
    preview?.let { spec ->
        val idx = shown.indexOf(spec)
        Dialog(onDismissRequest = { preview = null }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Surface(Modifier.fillMaxSize(), color = Color(0xEE0E1014)) {
                Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(spec.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                            Text(if (spec.dark) "Dark theme" else "Light theme", color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp)
                        }
                        CatalogFavButton(prefs, "theme", spec.family)
                    }
                    // The preview phone shows the real bottom bar (AppClone, LinkFiles, ...);
                    // these bubbles show how LinkSouls will look in the same theme.
                    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("LinkSouls", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Box(Modifier.clip(RoundedCornerShape(16.dp, 16.dp, 16.dp, 4.dp)).background(spec.card)
                            .border(1.dp, spec.cardBorder, RoundedCornerShape(16.dp, 16.dp, 16.dp, 4.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp)) {
                            Text("Hello from LinkSouls", fontSize = 12.sp, color = spec.text)
                        }
                        Box(Modifier.clip(RoundedCornerShape(16.dp, 16.dp, 4.dp, 16.dp))
                            .background(Brush.linearGradient(listOf(spec.accent, spec.accent2)))
                            .padding(horizontal = 10.dp, vertical = 6.dp)) {
                            Text("On my way", fontSize = 12.sp, color = Color.White)
                        }
                    }
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            val w = minOf(maxWidth, maxHeight * (380f / 800f))
                            ThemeThumb(spec, prefs, w, false) {}
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(onClick = { if (idx > 0) preview = shown[idx - 1] }, enabled = idx > 0) { Text("◀", color = Color.White) }
                        OutlinedButton(onClick = { preview = null }) { Text("Close", color = Color.White) }
                        Button(onClick = { apply(spec); preview = null }) {
                            Icon(Icons.Rounded.Check, null, Modifier.size(18.dp)); Text(" Apply")
                        }
                        OutlinedButton(onClick = { if (idx < shown.size - 1) preview = shown[idx + 1] }, enabled = idx >= 0 && idx < shown.size - 1) { Text("▶", color = Color.White) }
                    }
                }
            }
        }
    }
}

@Composable
internal fun RadioRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable(onClick = onClick).padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        RadioButton(selected = selected, onClick = onClick)
        Text(label, fontSize = 14.sp)
    }
}

@Composable
internal fun SettingsPage(title: String, subtitle: String?, onBack: () -> Unit, preview: (@Composable () -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    com.blacklabs.linkbin.InnerBackHandler { onBack() }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            PageHeader(title, subtitle, onBack)
            if (preview != null) {
                val limit = (androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp * .24f).dp
                Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp)
                    .heightIn(max = limit), contentAlignment = Alignment.Center) { preview() }
            }
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 16.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                content()
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
internal fun Group(title: String, content: @Composable ColumnScope.() -> Unit) {
    Text(title.uppercase(), fontSize = 12.sp, letterSpacing = 1.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 6.dp, top = 6.dp))
    Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
internal fun Choices(options: List<Pair<String, String>>, value: String, onPick: (String) -> Unit) {
    androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (k, l) -> ToolPill(selected = value == k, onClick = { onPick(k) }, label = { Text(l) }) }
    }
}

@Composable
internal fun Toggle(label: String, sub: String?, value: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onChange(!value) }, verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, fontWeight = FontWeight.Medium)
            if (sub != null) Text(sub, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(value, onChange)
    }
}

/** How links, folders and the home page look. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun LooksScreen(vm: VaultViewModel) {
    val shellBack = com.blacklabs.linkbin.ui.nav.LocalShellBack.current
    val prefs = vm.prefs
    SettingsPage("Links & folders look", null, onBack = { shellBack?.invoke() }, preview = { CompositionSample(itemLookFrom(prefs)) }) {
        Group("Link cards") {
            Text("Layout", fontWeight = FontWeight.Medium)
            Choices(com.blacklabs.linkbin.ui.common.LinkViews, prefs.linkView) { prefs.saveLinkView(it) }
            Text("Card style", fontWeight = FontWeight.Medium)
            Choices(listOf("theme" to "Theme", "glass" to "Glass", "solid" to "Solid", "outline" to "Outline", "tinted" to "Tinted"), prefs.linkCardStyle) { prefs.saveLinkCardStyle(it) }
            Text("Corner roundness: ${prefs.linkCorner} dp", fontWeight = FontWeight.Medium)
            Slider(prefs.linkCorner.toFloat(), { prefs.saveLinkCorner(it.toInt()) }, valueRange = 4f..32f)
            Text("Site icon shape", fontWeight = FontWeight.Medium)
            Choices(listOf("rounded" to "Rounded", "circle" to "Circle", "square" to "Square"), prefs.faviconShape) { prefs.saveFaviconShape(it) }
            Toggle("Show pictures", null, prefs.showThumbs) { prefs.saveShowThumbs(it) }
            Toggle("Show descriptions", null, prefs.showDesc) { prefs.saveShowDesc(it) }
            Toggle("Show tags and folder", null, prefs.showTags) { prefs.saveShowTags(it) }

        }
        Group("Folders") {
            Text("Layout", fontWeight = FontWeight.Medium)
            Choices(com.blacklabs.linkbin.ui.common.FolderViews, prefs.folderView) { prefs.saveFolderView(it) }
            Text("Icon colours", fontWeight = FontWeight.Medium)
            Choices(listOf("colorful" to "Colourful", "mono" to "One colour", "outline" to "Outline"), prefs.folderStyle) { prefs.saveFolderStyle(it) }
            Text("Icon size: ${prefs.folderIconSize}", fontWeight = FontWeight.Medium)
            Slider(prefs.folderIconSize.toFloat(), { prefs.saveFolderIconSize(it.toInt()) }, valueRange = 28f..60f)
        }
        Group("Home page") {
            Text("Tile style", fontWeight = FontWeight.Medium)
            Choices(listOf("theme" to "Theme", "glass" to "Pastel glass", "vivid" to "Vivid", "solid" to "Solid", "outline" to "Outline"), prefs.homeTileStyle) { prefs.saveHomeTileStyle(it) }
            Text("Sections", fontWeight = FontWeight.Medium)
            val secs = prefs.homeSections.split(',').filter { it.isNotBlank() }
            listOf("chips" to "Category chips", "quick" to "Quick Create & Import", "tiles" to "Six category tiles", "tools" to "Tools strip", "recent" to "Recently added").forEach { (k, l) ->
                Toggle(l, null, k in secs) { on -> prefs.saveHomeSections((if (on) secs + k else secs - k).joinToString(",")) }
            }
            Text("Recent items: ${prefs.recentCount}", fontWeight = FontWeight.Medium)
            Slider(prefs.recentCount.toFloat(), { prefs.saveRecentCount(it.toInt()) }, valueRange = 1f..15f)
            Text("Home header style (Links tab)", fontWeight = FontWeight.Medium)
            Choices(com.blacklabs.linkbin.ui.vault.HeaderStyles, prefs.headerStyle) { prefs.saveHeaderStyle(it) }
        }
    }
}

@Composable
private fun CompositionSample(look: ItemLook) {
    androidx.compose.runtime.CompositionLocalProvider(LocalItemLook provides look) {
        Surface(
            shape = com.blacklabs.linkbin.ui.common.itemShape(), color = com.blacklabs.linkbin.ui.common.itemContainer(false),
            border = com.blacklabs.linkbin.ui.common.itemBorder(), modifier = Modifier.fillMaxWidth()
        ) {
            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                com.blacklabs.linkbin.ui.common.Favicon("", "linkbin.app", 36.dp)
                Column(Modifier.padding(start = 12.dp)) {
                    Text("Sample link card", fontWeight = FontWeight.SemiBold)
                    Text("linkbin.app", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.weight(1f))
                com.blacklabs.linkbin.ui.common.FolderIcon("", 0L, 40.dp)
            }
        }
    }
}

/** Splash, text size, start tab and other behaviour. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun CustomizeScreen(vm: VaultViewModel) {
    val shellBack = com.blacklabs.linkbin.ui.nav.LocalShellBack.current
    val prefs = vm.prefs
    var previewOpening by remember { mutableStateOf(false) }
    if (previewOpening) {
        com.blacklabs.linkbin.InnerBackHandler { previewOpening = false }
        com.blacklabs.linkbin.ui.splash.SplashScreen(prefs.splashSeconds.takeIf { it > 0 }?.toFloat() ?: 4f,
            prefs.splashTapSkip) { previewOpening = false }
        return
    }
    SettingsPage("Text, motion & opening", null, onBack = { shellBack?.invoke() }, preview = { Text("LinkBin · ${prefs.splashSeconds}s opening", style = MaterialTheme.typography.headlineSmall) }) {
        Group("Opening animation") {
            Text("Length: ${if (prefs.splashSeconds == 0) "off" else "${prefs.splashSeconds} seconds"}", fontWeight = FontWeight.Medium)
            Choices(listOf("0" to "Off") + (2..10).map { it.toString() to "$it s" }, prefs.splashSeconds.toString()) { prefs.saveSplashSeconds(it.toInt()) }
            TextButton(onClick = { previewOpening = true }) { Text("Preview opening animation") }
            Toggle("Tap to skip", "A tap on the opening screen goes straight in", prefs.splashTapSkip) { prefs.saveSplashTapSkip(it) }
        }
        Group("Text and motion") {
            Text("Text size: ${(prefs.fontScale * 100).toInt()}%", fontWeight = FontWeight.Medium)
            Slider(prefs.fontScale, { prefs.saveFontScale((it * 20).toInt() / 20f) }, valueRange = 0.85f..1.3f)
            Choices(listOf("sharp" to "Sharp corners", "round" to "Rounded", "soft" to "Extra soft"), prefs.corners) { prefs.saveCorners(it) }
            Toggle("Animations", "Smooth screen and tab transitions", prefs.animations) { prefs.saveAnimations(it) }
        }
        Group("Behaviour") {
            Text("Open LinkBin on", fontWeight = FontWeight.Medium)
            Choices(AllBarTabs.filter { it.key != "backup" }.map { it.key to it.label }, prefs.startTab) { prefs.saveStartTab(it) }
            Toggle("Open files inside LinkBin", "Use the built-in Excel, Word, PDF, photo, video and music apps", prefs.openInside) { prefs.saveOpenInside(it) }
            Toggle("Ask before deleting", null, prefs.confirmDelete) { prefs.saveConfirmDelete(it) }
        }
        Group("APK backups") {
            Toggle("Keep in LinkBin", "APK Backups bin, shown under APKs & Apps", prefs.apkToLibrary) { prefs.saveApkToLibrary(it) }
            Toggle("Also save to Download/LinkBin", "Stays on your phone even if LinkBin is removed", prefs.apkToDownloads) { prefs.saveApkToDownloads(it) }
        }
    }
}

/** How to bring Chrome bookmarks in, with a picker for the exported file. */
@Composable
fun ChromeImportScreen(vm: VaultViewModel) {
    val shellBack = com.blacklabs.linkbin.ui.nav.LocalShellBack.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) { vm.importBookmarks(uri); vm.page = null } }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    SettingsPage("Import Chrome bookmarks", null, onBack = { shellBack?.invoke() }) {
        var source by rememberSaveable { mutableStateOf("Phone") }
        com.blacklabs.linkbin.ui.common.FeatureBanner(Icons.Rounded.Bookmarks, "Bring your bookmarks", "Folders stay together · Duplicates are skipped")
        Choices(listOf("Phone" to "Phone", "Computer" to "Computer", "Share" to "One page"), source) { source = it }
        if (source != "Share") Group("Pick your bookmarks file") {
            Text("LinkBin reads Chrome's bookmarks file and keeps every folder, under a \"Chrome bookmarks\" bin. Links you already saved are skipped.", fontSize = 14.sp)
            Button(onClick = { picker.launch(arrayOf("text/html", "application/json", "application/octet-stream", "text/plain", "*/*")) }, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text("Choose bookmarks file") }
        }
        if (source == "Computer") Group("Export from Chrome") {
            Text("1. Open Chrome on your computer.\n2. Press Ctrl + Shift + O (Bookmark manager).\n3. Tap ⋮ (top right) → Export bookmarks.\n4. Send the .html file to your phone (Drive, WhatsApp, cable), then tap Choose bookmarks file.", fontSize = 14.sp, lineHeight = 21.sp)
        }
        if (source == "Phone") Group("Export with Google Takeout") {
            Text("Chrome on Android cannot export bookmarks itself, but Google can: open takeout.google.com, choose only Chrome, export, open the zip and pick Bookmarks.html (or the \"Bookmarks\" file).", fontSize = 14.sp, lineHeight = 21.sp)
            OutlinedButton(onClick = {
                try { ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://takeout.google.com/settings/takeout/custom/chrome")).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) { }
            }, modifier = Modifier.fillMaxWidth()) { Text("Open Google Takeout") }
        }
        if (source == "Share") Group("Save single pages from Chrome") {
            Text("In Chrome tap ⋮ → Share → LinkBin, then pick the bin. The quick-save notification also catches links you copy.", fontSize = 14.sp, lineHeight = 21.sp)
        }
    }
}
