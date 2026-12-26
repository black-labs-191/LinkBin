package com.blacklabs.linkbin.ui.settings

import com.blacklabs.linkbin.ui.common.ToolPill
import androidx.compose.foundation.horizontalScroll
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.material.icons.rounded.Add
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.AddToHomeScreen
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.FontDownload
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Tab
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.Widgets
import com.blacklabs.linkbin.ui.common.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import com.blacklabs.linkbin.ui.common.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.blacklabs.linkbin.Page
import com.blacklabs.linkbin.VaultViewModel
import com.blacklabs.linkbin.data.Prefs
import com.blacklabs.linkbin.ui.common.TabLooks
import com.blacklabs.linkbin.ui.common.TabTitle
import com.blacklabs.linkbin.ui.common.saveTabValue
import com.blacklabs.linkbin.ui.common.tabValue
import com.blacklabs.linkbin.ui.nav.AllBarTabs
import com.blacklabs.linkbin.ui.nav.BarConfig
import com.blacklabs.linkbin.ui.nav.BarKit
import com.blacklabs.linkbin.ui.nav.BarOption
import com.blacklabs.linkbin.ui.nav.BarPreview
import com.blacklabs.linkbin.ui.nav.BasketView
import com.blacklabs.linkbin.ui.nav.barConfig
import com.blacklabs.linkbin.ui.nav.barPaint
import com.blacklabs.linkbin.ui.nav.barTabsFrom
import com.blacklabs.linkbin.ui.nav.saveBar
import com.blacklabs.linkbin.ui.nav.saveSavedBars
import com.blacklabs.linkbin.ui.nav.savedBars
import com.blacklabs.linkbin.ui.theme.Cat
import com.blacklabs.linkbin.ui.theme.LocalLook
import com.blacklabs.linkbin.ui.theme.Palettes
import com.blacklabs.linkbin.ui.theme.ThemeBackground
import com.blacklabs.linkbin.ui.theme.ornament
import com.blacklabs.linkbin.ui.theme.ThemeEngine

// ---------------------------------------------------------------------------------------------
// Settings → Customizations: one place for every look option
// ---------------------------------------------------------------------------------------------

@Composable
fun CustomizationsScreen(vm: VaultViewModel) {
    val prefs = vm.prefs
    var resetAsk by remember { mutableStateOf(false) }
    var rotate by remember { mutableStateOf(false) }
    if (rotate) RotationDialog(prefs) { rotate = false }
    var iconPacks by remember { mutableStateOf(false) }
    var showStyles by remember { mutableStateOf(false) }
    var showShortcuts by remember { mutableStateOf(false) }
    if (showStyles) TileBubblePicker(prefs) { showStyles = false }
    if (iconPacks) com.blacklabs.linkbin.ui.common.PackPicker(prefs) { iconPacks = false }
    var settingsAsk by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    if (settingsAsk) {
        val st = prefs.custom("settings.style", "cards")
        val ic = prefs.custom("settings.icons", "squares")
        SettingsPage("Settings page style", "Changes save immediately", onBack = { settingsAsk = false }, preview = {
            androidx.compose.runtime.CompositionLocalProvider(LocalSettingsStyle provides (st to ic)) {
                SettingsCard {
                    SettingRow(Icons.Rounded.Palette, Color(0xFFE91E63), "Themes", "Pick a look") {}
                    if (st == "tiles") SettingRow(Icons.Rounded.Widgets, Color(0xFF475569), "Bottom bar", "Design your own") {}
                }
            }
        }) {
            Group("Icons") { Choices(SettingsLook.icons, ic) { prefs.saveCustom("settings.icons", it) } }
            Group("Rows") { Choices(SettingsLook.styles, st) { prefs.saveCustom("settings.style", it) } }
            Group("Tool pills throughout LinkBin") {
                Choices(listOf("theme" to "Theme") + com.blacklabs.linkbin.ui.theme.Studio.silhouettes.mapIndexed { i, label ->
                    "art$i-${i % 10}" to label
                }, prefs.custom("tool.pills", "theme")) { prefs.saveCustom("tool.pills", it) }
            }
            Button({ settingsAsk = false }, Modifier.fillMaxWidth()) { Text("Done") }
        }
        return
    }
    if (showShortcuts) {
        val ctx2 = androidx.compose.ui.platform.LocalContext.current
        val five = listOf(
            Triple("tab:CLONE", "AppClone", 0xFF7B2FF7L),
            Triple("page:PASSWORDS", "Passwords", 0xFF6C47E0L),
            Triple("page:NETWORK", "Speed test", 0xFF00A8A8L),
            Triple("page:FILEMANAGER", "File explorer", 0xFF0BA5C4L),
            Triple("page:CLEANER", "Cleaner", 0xFF2E9E5BL)
        )
        AlertDialog(
            onDismissRequest = { showShortcuts = false },
            title = { Text("Add shortcuts to your home screen") },
            text = { Column {
                Text("Your launcher will ask you to confirm each one.")
                five.forEach { (target, label, color) ->
                    TextButton(onClick = {
                        val ok = com.blacklabs.linkbin.services.HomeShortcuts.pin(ctx2, target, label, color)
                        vm.say(if (ok) "$label shortcut sent to your home screen" else "Your launcher does not allow shortcuts")
                    }) { Text("Add $label") }
                }
            } },
            confirmButton = { TextButton(onClick = {
                five.forEach { (target, label, color) -> com.blacklabs.linkbin.services.HomeShortcuts.pin(ctx2, target, label, color) }
                showShortcuts = false
            }) { Text("Add all") } },
            dismissButton = { TextButton(onClick = { showShortcuts = false }) { Text("Later") } }
        )
    }
    SettingsPage("Customizations", "Make every part of LinkBin your own", onBack = { vm.page = null }, preview = {         Box(Modifier.fillMaxWidth().height(118.dp).clip(RoundedCornerShape(22.dp))) {
            ThemeBackground(LocalLook.current)
            BarPreview(prefs.barConfig(), barTabsFrom(prefs.navTabs), Modifier.fillMaxSize().padding(bottom = 8.dp))
        }
 }) {
        fun pin(target: String, label: String) { vm.pinAsk = com.blacklabs.linkbin.PinAsk(target, label, 0xFF12857A) }
        Group("Colours & style") {
            HubRow(Icons.Rounded.Autorenew, "Auto styles", "Schedule bars, icons, tiles, popups, LinkSouls bubbles and each tab separately") { rotate = true }
            HubRow(Icons.Rounded.Apps, "Icon packs", "${com.blacklabs.linkbin.ui.common.packNames.size} app-wide styles · preview or restore the original icons") { iconPacks = true }
            HubRow(Icons.Rounded.Widgets, "Tile & bubble styles", "${com.blacklabs.linkbin.ui.common.TileStyles.list.size} tile designs · ${com.blacklabs.linkbin.ui.common.BubbleStyles.list.size} LinkSouls bubble designs") { showStyles = true }
            HubRow(Icons.Rounded.Palette, "Themes", "${com.blacklabs.linkbin.ui.common.ThemeCatalog2.allFamilies.size} styles · ${com.blacklabs.linkbin.ui.common.ThemeCatalog2.palettes.size} colours per style", { pin("page:THEME", "Themes") }) { vm.page = Page.THEME }
            HubRow(Icons.Rounded.Autorenew, "Auto theme change", com.blacklabs.linkbin.ui.theme.ThemeAuto.label(prefs), { pin("page:THEME", "Themes") }) { vm.page = Page.THEME }
            HubRow(Icons.Rounded.Wallpaper, "Background", "Theme art, colours, gradients or your own photo") { vm.page = null; vm.wallpaperSheet = true }
            HubRow(Icons.Rounded.FontDownload, "Fonts", "${com.blacklabs.linkbin.ui.theme.AppFonts.list.size} fonts for the whole app, or your own .ttf", { pin("page:FONTS", "Fonts") }) { vm.page = Page.FONTS }
            HubRow(Icons.Rounded.ChatBubbleOutline, "Popups", "${com.blacklabs.linkbin.ui.common.PopupStyles.list.size} styles for every question and message box", { pin("page:POPUPS", "Popups") }) { vm.page = Page.POPUPS }
        }
        Group("Navigation") {
            HubRow(Icons.Rounded.Widgets, "Bottom bar studio", "${BarKit.presets.size} ready bars, or build your own: shape, basket, pill, icons, colours", { pin("page:NAVBAR", "Bottom bar") }) { vm.page = Page.NAVBAR }
            HubRow(Icons.Rounded.Tab, "Every tab", "Own title, header style, background, accent and cards for each tab", { pin("page:TABS", "Tab looks") }) { vm.page = Page.TABS }
            HubRow(Icons.Rounded.Home, "Home page", "Sections, order, tiles and header", { pin("page:HOMEPAGE", "Home page") }) { vm.page = Page.HOMEPAGE }
        }
        Group("Icon & home screen") {
            HubRow(Icons.Rounded.Apps, "App icon", "${com.blacklabs.linkbin.ui.settings.AppIcons.shapes.size} shapes × ${com.blacklabs.linkbin.ui.settings.AppIcons.colors.size} colours for the LinkBin icon", { pin("page:ICONS", "App icon") }) { vm.page = Page.ICONS }
            HubRow(Icons.Rounded.AddToHomeScreen, "Add shortcuts", "AppClone, Passwords, Speed test, File explorer and Cleaner on your home screen") { showShortcuts = true }
            HubRow(Icons.Rounded.Dashboard, "Widgets", "Add the LinkBin widgets from your home screen's widget list") { vm.say("Long-press your home screen → Widgets → LinkBin") }
        }
        Group("Settings page") {
            HubRow(Icons.Rounded.ViewAgenda, "Settings page style", "${SettingsLook.styles.size} styles: cards, pills, tiles, grouped list… and ${SettingsLook.icons.size} icon styles") { settingsAsk = true }
        }
        Group("Lists & text") {
            HubRow(Icons.Rounded.ViewAgenda, "Links & folders", "Card layout, roundness, icons and folder colours", { pin("page:LOOKS", "Links look") }) { vm.page = Page.LOOKS }
            HubRow(Icons.Rounded.TextFields, "Text size, motion & opening", "Text size, corners, animations and the opening screen", { pin("page:CUSTOMIZE", "Text & motion") }) { vm.page = Page.CUSTOMIZE }
        }
        Group("Apps & services") {
            HubRow(Icons.Rounded.Language, "Apps & services", "Canva, Adobe, Gemini, YouTube… in folders, opened in their app or inside LinkBin", { pin("page:SERVICES", "Services") }) { vm.page = Page.SERVICES }
        }
        Group("Start over") {
            HubRow(Icons.Rounded.RestartAlt, "Reset all customizations", "Restore default bars, tabs, fonts, icons, tiles, bubbles and popups") { resetAsk = true }
        }
    }
    if (resetAsk) {
        AlertDialog(
            onDismissRequest = { resetAsk = false },
            title = { Text("Reset customizations?") },
            text = { Text("Restore the original bars, tabs, fonts, icons, tiles, bubbles and popups? Your theme, shortcuts, links and files will stay in place.") },
            confirmButton = { TextButton(onClick = {
                listOf("bar.", "tab.", "font.", "popup.", "tile.", "pin.style", "bubble.", "glyph.", "settings.", "tool.pills", "cat.").forEach(prefs::clearCustom)
                prefs.saveHomeTileStyle("theme")
                resetAsk = false
                vm.say("Customizations reset")
            }) { Text("Reset") } },
            dismissButton = { TextButton(onClick = { resetAsk = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun HubRow(icon: ImageVector, title: String, sub: String, onLongClick: (() -> Unit)? = null, onClick: () -> Unit) {
    val look = LocalLook.current
    val category = when (icon) {
        Icons.Rounded.Palette, Icons.Rounded.Wallpaper, Icons.Rounded.Home -> Cat.MEDIA
        Icons.Rounded.Widgets, Icons.Rounded.Dashboard, Icons.Rounded.ChatBubbleOutline -> Cat.DOCS
        Icons.Rounded.Apps, Icons.Rounded.Tab -> Cat.APPS
        Icons.Rounded.FontDownload, Icons.Rounded.TextFields -> Cat.SHEETS
        Icons.Rounded.ViewAgenda, Icons.Rounded.AddToHomeScreen -> Cat.BACKUP
        else -> Cat.LINKS
    }
    val tint = look.cat(category)
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).combinedClickable(onClick = onClick, onLongClick = onLongClick).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(42.dp).clip(RoundedCornerShape(13.dp)).background(Brush.linearGradient(listOf(com.blacklabs.linkbin.ui.theme.mix(tint, Color.White, .13f), tint))),
            contentAlignment = Alignment.Center
        ) { Icon(icon, null, tint = Color.White, modifier = Modifier.size(22.dp)) }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(sub, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

// ---------------------------------------------------------------------------------------------
// Bottom bar studio
// ---------------------------------------------------------------------------------------------

@Composable
fun BarStudioScreen(vm: VaultViewModel) {
    val prefs = vm.prefs
    var cfg by remember(prefs.barConfig()) { mutableStateOf(prefs.barConfig()) }
    var section by remember { mutableStateOf(0) }
    var previewTab by remember { mutableStateOf("home") }
    var naming by remember { mutableStateOf(false) }
    var saved by remember { mutableStateOf(prefs.savedBars()) }
    val tabs = barTabsFrom(prefs.navTabs)
    fun use(c: BarConfig) { cfg = c; prefs.saveBar(c) }
    val back = { vm.page = Page.CUSTOMS }
    BackHandler { back() }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            PageHeader("Bottom bar studio", "${BarKit.presets.size} ready bars", onBack = back) {
                TextButton(onClick = { use(BarConfig()); vm.say("Huge split bar applied") }) { Text("Reset bar") }
            }
            Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(136.dp).clip(RoundedCornerShape(24.dp))) {
                ThemeBackground(LocalLook.current)
                com.blacklabs.linkbin.ui.nav.LinkBinBottomBar(
                    cfg, tabs, previewTab, 0.dp, { previewTab = it }, { }, Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp)
                )
                Text(
                    "Live preview · tap the tabs", fontSize = 11.sp, color = Color.White,
                    modifier = Modifier.align(Alignment.TopStart).padding(10.dp).clip(RoundedCornerShape(10.dp)).background(Color.Black.copy(alpha = 0.35f)).padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Ready bars", "Build your own", "Tabs").forEachIndexed { i, l ->
                    ToolPill(selected = section == i, onClick = { section = i }, label = { Text(l) })
                }
            }
            when (section) {
                0 -> LazyColumn(
                    Modifier.weight(1f),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (saved.isNotEmpty()) {
                        item { Text("MY BARS", fontSize = 12.sp, letterSpacing = 1.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        items(saved, key = { "my" + it.first }) { (name, c) ->
                            PresetCard(name, c, c == cfg, tabs, onDelete = {
                                saved = saved.filter { it.first != name }; prefs.saveSavedBars(saved)
                            }) { use(c) }
                        }
                        item { Text("READY BARS", fontSize = 12.sp, letterSpacing = 1.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                    items(BarKit.presets, key = { "p" + it.first }) { (name, c) -> PresetCard(name, c, c == cfg, tabs, null) { use(c) } }
                }
                1 -> Column(
                    Modifier.weight(1f).verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Group("Bar shape") { OptionChips(BarKit.shapes, cfg.shape) { use(cfg.copy(shape = it)) } }
                    Group("Basket") {
                        val paint = barPaint(cfg.color)
                        BarKit.baskets.chunked(4).forEach { row ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                row.forEach { b ->
                                    Column(
                                        Modifier.weight(1f).clip(RoundedCornerShape(16.dp))
                                            .background(if (cfg.basket == b.key) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface)
                                            .clickable { use(cfg.copy(basket = b.key)) }.padding(top = 16.dp, bottom = 6.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Box(Modifier.height(48.dp), contentAlignment = Alignment.Center) { BasketView(b.key, 46.dp, paint, { use(cfg.copy(basket = b.key)) }) }
                                        Text(b.label, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                        Text("Basket size", fontWeight = FontWeight.Medium)
                        OptionChips(BarKit.sizes, cfg.size) { use(cfg.copy(size = it)) }
                    }
                    Group("Selected tab (pill)") { OptionChips(BarKit.pills, cfg.pill) { use(cfg.copy(pill = it)) } }
                    Group("Icons") {
                        Text("Icon set", fontWeight = FontWeight.Medium)
                        OptionChips(BarKit.iconSets, cfg.icons) { use(cfg.copy(icons = it)) }
                        Text("Icon size", fontWeight = FontWeight.Medium)
                        OptionChips(BarKit.iconSizes, cfg.iconSize) { use(cfg.copy(iconSize = it)) }
                        Text("Icon frames", fontWeight = FontWeight.Medium)
                        OptionChips(BarKit.frames, cfg.frame) { use(cfg.copy(frame = it)) }
                        Text("Tab names", fontWeight = FontWeight.Medium)
                        OptionChips(BarKit.labelModes, cfg.labels) { use(cfg.copy(labels = it)) }
                    }
                    Group("Bar colour") { OptionChips(BarKit.colors, cfg.color) { use(cfg.copy(color = it)) } }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(onClick = { naming = true }, modifier = Modifier.weight(1f).height(50.dp)) { Text("Save as my bar") }
                        OutlinedButton(onClick = {
                            val p = BarKit.presets.random().second
                            use(p.copy(basket = BarKit.baskets.random().key, pill = BarKit.pills.random().key, frame = BarKit.frames.random().key, color = BarKit.colors.random().key))
                        }, modifier = Modifier.weight(1f).height(50.dp)) { Text("Surprise me") }
                    }
                    Spacer(Modifier.height(24.dp))
                }
                else -> Column(
                    Modifier.weight(1f).verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) { TabsPicker(vm) }
            }
        }
    }

    if (naming) {
        var name by remember { mutableStateOf("My bar ${saved.size + 1}") }
        AlertDialog(
            onDismissRequest = { naming = false },
            title = { Text("Name this bar") },
            text = { OutlinedTextField(name, { name = it.take(30) }, singleLine = true, label = { Text("Name") }) },
            confirmButton = {
                TextButton(onClick = {
                    val n = name.trim().ifEmpty { "My bar" }
                    saved = saved.filter { it.first != n } + (n to cfg)
                    prefs.saveSavedBars(saved); naming = false; section = 0
                    vm.say("Saved \"$n\"")
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { naming = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun PresetCard(name: String, cfg: BarConfig, active: Boolean, tabs: List<com.blacklabs.linkbin.ui.nav.BarTab>, onDelete: (() -> Unit)?, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
            .background(if (active) cs.primaryContainer.copy(alpha = 0.7f) else cs.surfaceContainer)
            .then(if (active) Modifier.border(2.dp, cs.primary, RoundedCornerShape(22.dp)) else Modifier)
            .clickable(onClick = onClick).padding(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(name, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f).padding(start = 4.dp))
            if (active) Icon(Icons.Rounded.Check, "In use", tint = cs.primary, modifier = Modifier.size(20.dp))
            if (onDelete != null) IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) { Icon(Icons.Rounded.Delete, "Delete", modifier = Modifier.size(18.dp)) }
        }
        Box(Modifier.fillMaxWidth().padding(top = 6.dp).height(104.dp).clip(RoundedCornerShape(16.dp))) {
            ThemeBackground(LocalLook.current)
            BarPreview(cfg, tabs, Modifier.fillMaxSize().padding(bottom = 6.dp))
            Box(Modifier.fillMaxSize().clickable(onClick = onClick))
        }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun OptionChips(options: List<BarOption>, value: String, onPick: (String) -> Unit) {
    // Large catalogs (icon packs) stay smooth: show a first page plus the current choice.
    var expanded by remember(options.size, options.firstOrNull()?.key) { mutableStateOf(false) }
    val shown = if (expanded || options.size <= 48) options
    else options.take(47) + options.filter { it.key == value && it !in options.take(47) }
    androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        shown.forEach { o ->
            ToolPill(selected = value == o.key, onClick = { onPick(o.key) },
                label = { Text(o.label) }, shape = RoundedCornerShape(50))
        }
        if (options.size > 48) {
            ToolPill(selected = false, onClick = { expanded = !expanded },
                label = { Text(if (expanded) "Show fewer" else "Show all ${options.size}") },
                shape = RoundedCornerShape(50))
        }
    }
}

@Composable
private fun TabsPicker(vm: VaultViewModel) {
    val prefs = vm.prefs
    var tabs by remember { mutableStateOf(barTabsFrom(prefs.navTabs).map { it.key }) }
    fun saveTabs(t: List<String>) { tabs = t; prefs.saveNavTabs(t.joinToString(",")) }
    Group("Tabs (2 to 6, split left and right of the basket)") {
        AllBarTabs.forEach { t ->
            val on = t.key in tabs
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Checkbox(on, { v ->
                    if (v && tabs.size < 6) saveTabs(tabs + t.key)
                    else if (!v && tabs.size > 2) saveTabs(tabs - t.key)
                    else vm.say(if (v) "Up to 6 tabs" else "Keep at least 2 tabs")
                })
                Icon(t.icon, null, Modifier.size(20.dp))
                Text(t.label, Modifier.weight(1f).padding(start = 10.dp))
                if (on) {
                    val i = tabs.indexOf(t.key)
                    IconButton(onClick = { if (i > 0) saveTabs(tabs.toMutableList().also { l -> l.add(i - 1, l.removeAt(i)) }) }, enabled = i > 0) { Icon(Icons.Rounded.ArrowUpward, "Move left") }
                    IconButton(onClick = { if (i < tabs.size - 1) saveTabs(tabs.toMutableList().also { l -> l.add(i + 1, l.removeAt(i)) }) }, enabled = i < tabs.size - 1) { Icon(Icons.Rounded.ArrowDownward, "Move right") }
                }
            }
        }
        TextButton(onClick = { saveTabs(listOf("home", "clone", "files", "apps", "tools", "settings")) }) { Text("Reset to Home · AppClone · LinkFiles | Apps · Tools · Settings") }
    }
}

// ---------------------------------------------------------------------------------------------
// Every tab: own title, header, background, accent, cards and corners
// ---------------------------------------------------------------------------------------------

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun TabsCustomScreen(vm: VaultViewModel) {
    val prefs = vm.prefs
    val tab = vm.customTab
    val tabName = TabLooks.tabs.firstOrNull { it.first == tab }?.second ?: "Home"
    SettingsPage("Customize each tab", "Pick a tab, then change how it looks", onBack = { vm.page = Page.CUSTOMS }, preview = { TabPreview(prefs, tab, tabName) }) {
        androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            TabLooks.tabs.forEach { (k, l) ->
                val changed = isCustomised(prefs, k)
                ToolPill(selected = tab == k, onClick = { vm.customTab = k }, label = { Text(if (changed) "$l •" else l) })
            }
        }
        Group("Title") {
            var title by remember(tab) { mutableStateOf(prefs.tabValue(tab, "title", "")) }
            var sub by remember(tab) { mutableStateOf(prefs.tabValue(tab, "subtitle", "")) }
            OutlinedTextField(title, { title = it.take(28); prefs.saveTabValue(tab, "title", title) }, singleLine = true, label = { Text("Custom name (empty = $tabName)") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(sub, { sub = it.take(48); prefs.saveTabValue(tab, "subtitle", sub) }, singleLine = true, label = { Text("Line under the name (optional)") }, modifier = Modifier.fillMaxWidth())
            if (tab == "vault") Text("The Links tab keeps its search header; pick its style below under \"Links header\".", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Group("Header style") {
            Choices(TabLooks.headers, prefs.tabValue(tab, "header", "default")) { prefs.saveTabValue(tab, "header", it) }
            if (tab == "vault") {
                Text("Links header", fontWeight = FontWeight.Medium)
                Choices(com.blacklabs.linkbin.ui.vault.HeaderStyles, prefs.headerStyle) { prefs.saveHeaderStyle(it) }
            }
        }
        Group("Background") { Choices(TabLooks.backgrounds, prefs.tabValue(tab, "bg")) { prefs.saveTabValue(tab, "bg", it) } }
        Group("Accent colour") {
            androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val cur = prefs.tabValue(tab, "accent")
                Box(
                    Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surface)
                        .border(if (cur == "theme") 3.dp else 1.dp, if (cur == "theme") MaterialTheme.colorScheme.primary else Color.Black.copy(alpha = 0.15f), CircleShape)
                        .clickable { prefs.saveTabValue(tab, "accent", "theme") },
                    contentAlignment = Alignment.Center
                ) { Text("Aa", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                Palettes.forEach { p ->
                    Box(
                        Modifier.size(40.dp).clip(CircleShape).background(Brush.linearGradient(listOf(Color(p.accent), Color(p.accent2))))
                            .border(if (cur == p.key) 3.dp else 0.dp, if (cur == p.key) MaterialTheme.colorScheme.onSurface else Color.Transparent, CircleShape)
                            .clickable { prefs.saveTabValue(tab, "accent", p.key) }
                    )
                }
            }
        }
        Group("Cards and corners") {
            Text("Card style", fontWeight = FontWeight.Medium)
            Choices(TabLooks.cards, prefs.tabValue(tab, "card")) { prefs.saveTabValue(tab, "card", it) }
            Text("Corners", fontWeight = FontWeight.Medium)
            Choices(TabLooks.corners, prefs.tabValue(tab, "corners")) { prefs.saveTabValue(tab, "corners", it) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick = { prefs.clearCustom("tab.$tab."); vm.say("$tabName is back to normal") }, modifier = Modifier.weight(1f)) {
                Icon(Icons.Rounded.Close, null, Modifier.size(18.dp)); Text("  Reset $tabName")
            }
            Button(onClick = {
                val props = listOf("header", "bg", "accent", "card", "corners")
                TabLooks.tabs.forEach { (k, _) -> if (k != tab) props.forEach { p -> prefs.saveTabValue(k, p, prefs.tabValue(tab, p, if (p == "header") "default" else "theme")) } }
                vm.say("Copied this look to every tab (names stay)")
            }, modifier = Modifier.weight(1f)) { Text("Use on all tabs") }
        }
    }
}

private fun isCustomised(prefs: Prefs, tab: String): Boolean =
    listOf("header", "bg", "accent", "card", "corners").any { p -> prefs.tabValue(tab, p, if (p == "header") "default" else "theme") != (if (p == "header") "default" else "theme") } ||
        prefs.tabValue(tab, "title", "").isNotBlank()

@Composable
private fun TabPreview(prefs: Prefs, tab: String, tabName: String) {
    Box(Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(22.dp)).border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f), RoundedCornerShape(22.dp))) {
        ThemeBackground(LocalLook.current)
        com.blacklabs.linkbin.ui.common.TabFrame(prefs, tab) {
            Column(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                TabTitle(tabName, Modifier.fillMaxWidth())
                Surface(
                    shape = com.blacklabs.linkbin.ui.common.itemShape(), color = com.blacklabs.linkbin.ui.common.itemContainer(false),
                    border = com.blacklabs.linkbin.ui.common.itemBorder(), modifier = Modifier.fillMaxWidth()
                ) {
                    Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(28.dp).clip(RoundedCornerShape(8.dp)).background(LocalLook.current.accent))
                        Column(Modifier.padding(start = 10.dp)) {
                            Text("Sample item", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                            Text("How cards look on $tabName", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Home page: sections, order, tiles
// ---------------------------------------------------------------------------------------------

private val HomeSectionNames = listOf(
    "greeting" to "Greeting & date", "pinned" to "Pinned shortcuts", "chips" to "Category chips", "quick" to "Quick Create & Import",
    "tiles" to "Category tiles", "services" to "Apps & services strip", "favorites" to "Favourite links", "tools" to "Tools strip", "recent" to "Recently added"
)

internal val TileNames = listOf(
    "files" to "LinkFiles (folders, links, PDF, Word, Excel, photos, videos — one wide tile)", "speed" to "Speed test", "clone" to "AppClone", "docs" to "PDFs & Docs", "sheets" to "Excel & Word", "media" to "Photos & Videos", "apps" to "APKs & Apps",
    "backup" to "Backup & Restore", "chat" to "LinkSouls", "services" to "Apps & services", "cleaner" to "Cleaner", "explorer" to "File explorer",
    "passwords" to "Passwords", "bins" to "Bins", "browser" to "Browser"
)

/** Home page editor: live preview on top, then sections, pinned shortcuts, tiles, greeting and header. */
@Composable
fun HomePageScreen(vm: VaultViewModel) {
    val prefs = vm.prefs
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val on = prefs.homeSections.split(',').map { it.trim() }.filter { it.isNotEmpty() }
    val order = on + HomeSectionNames.map { it.first }.filter { it !in on }
    fun save(list: List<String>) = prefs.saveHomeSections(list.joinToString(","))
    var showStyles by remember { mutableStateOf(false) }
    if (showStyles) TileBubblePicker(prefs) { showStyles = false }
    var pinAdd by remember { mutableStateOf(false) }
    var big by remember { mutableStateOf(false) }
    val dummy = remember { com.blacklabs.linkbin.ui.home.HomeActions({}, {}, {}, {}, {}, {}) }
    BackHandler { vm.page = Page.CUSTOMS }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            PageHeader("Home page", "Changes show live in the preview", onBack = { vm.page = Page.CUSTOMS }) {
                TextButton(onClick = { big = !big }) { Text(if (big) "Smaller" else "Bigger") }
            }
            // live preview: the real Home, shrunk
            // A whole phone screen, shrunk to fit. Drag up/down on it to scroll the preview.
            var scrollDp by remember { mutableStateOf(0f) }
            androidx.compose.foundation.layout.BoxWithConstraints(
                Modifier.fillMaxWidth().height(if (big) 600.dp else 400.dp).padding(horizontal = 16.dp, vertical = 4.dp)
            ) {
                val phoneW = 400.dp; val phoneH = 860.dp
                val scale = minOf(maxWidth / phoneW, maxHeight / phoneH)
                val dens = androidx.compose.ui.platform.LocalDensity.current.density
                Box(
                    Modifier.align(Alignment.Center).size(phoneW * scale, phoneH * scale)
                        .clip(RoundedCornerShape(30.dp * scale + 6.dp))
                        .border(3.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f), RoundedCornerShape(30.dp * scale + 6.dp))
                ) {
                    Box(
                        Modifier.wrapContentSize(Alignment.TopCenter, unbounded = true)
                            .requiredSize(phoneW, phoneH + scrollDp.dp)
                            .graphicsLayer {
                                scaleX = scale; scaleY = scale
                                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0f)
                                translationY = -scrollDp * dens * scale
                            }
                    ) {
                        ThemeBackground(LocalLook.current)
                        com.blacklabs.linkbin.ui.home.HomeScreen(vm, PaddingValues(top = 8.dp, bottom = 24.dp), dummy)
                    }
                    // takes every touch: drags scroll the preview, taps do nothing
                    Box(
                        Modifier.matchParentSize().pointerInput(scale) {
                            detectVerticalDragGestures { change, dy ->
                                change.consume()
                                scrollDp = (scrollDp - dy / dens / scale).coerceIn(0f, 2600f)
                            }
                        }.clickable(interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null) {}
                    )
                }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                Text("Drag the preview to scroll", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (scrollDp > 0f) TextButton(onClick = { scrollDp = 0f }) { Text("Back to top") }
            }
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 16.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Group("Sections (top to bottom)") {
                    order.forEach { key ->
                        val name = HomeSectionNames.firstOrNull { it.first == key }?.second ?: key
                        val shown = key in on
                        val i = on.indexOf(key)
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(shown, { v -> save(if (v) on + key else on - key) })
                            Text(name, Modifier.weight(1f), color = if (shown) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
                            if (shown) {
                                IconButton(onClick = { if (i > 0) save(on.toMutableList().also { l -> l.add(i - 1, l.removeAt(i)) }) }, enabled = i > 0) { Icon(Icons.Rounded.ArrowUpward, "Move up") }
                                IconButton(onClick = { if (i < on.size - 1) save(on.toMutableList().also { l -> l.add(i + 1, l.removeAt(i)) }) }, enabled = i < on.size - 1) { Icon(Icons.Rounded.ArrowDownward, "Move down") }
                            }
                        }
                    }
                }
                Group("Pinned shortcuts") {
                    val pins = com.blacklabs.linkbin.ui.home.HomePins.list(prefs)
                    if ("pinned" !in on) TextButton(onClick = { save(listOf("pinned") + on) }) { Text("Show pinned shortcuts on Home") }
                    pins.forEachIndexed { i, p ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(Color(p.color)), contentAlignment = Alignment.Center) {
                                com.blacklabs.linkbin.ui.home.PinIcon(p, 20.dp)
                            }
                            Text(p.label, Modifier.weight(1f).padding(horizontal = 10.dp), maxLines = 1)
                            IconButton(onClick = { if (i > 0) com.blacklabs.linkbin.ui.home.HomePins.save(prefs, pins.toMutableList().also { l -> l.add(i - 1, l.removeAt(i)) }) }, enabled = i > 0) { Icon(Icons.Rounded.ArrowUpward, "Up") }
                            IconButton(onClick = { com.blacklabs.linkbin.ui.home.HomePins.save(prefs, pins.filterIndexed { j, _ -> j != i }) }) { Icon(Icons.Rounded.Close, "Remove") }
                        }
                    }
                    Button(onClick = { pinAdd = true }, modifier = Modifier.fillMaxWidth()) { Text("Pin something") }
                    Text("Per row", fontWeight = FontWeight.Medium)
                    Choices(listOf("3" to "3", "4" to "4", "5" to "5"), prefs.custom("home.pinCols", "4")) { prefs.saveCustom("home.pinCols", it) }
                    Text("Shape", fontWeight = FontWeight.Medium)
                    Choices(listOf("squircle" to "Rounded", "circle" to "Circle", "square" to "Square", "card" to "Cards"), prefs.custom("home.pinStyle", "squircle")) { prefs.saveCustom("home.pinStyle", it) }
                    Toggle("Show names", null, prefs.custom("home.pinLabels", "1") == "1") { prefs.saveCustom("home.pinLabels", if (it) "1" else "0") }
                    Toggle("Own colour for each", "Off = theme colours", prefs.custom("home.pinColors", "1") == "1") { prefs.saveCustom("home.pinColors", if (it) "1" else "0") }
                }
                Group("Category tiles") {
                    val tiles = com.blacklabs.linkbin.ui.home.HomeTiles.keys(prefs)
                    val tileOrder = tiles + TileNames.map { it.first }.filter { it !in tiles }
                    fun saveTiles(l: List<String>) = prefs.saveCustom("home.tiles", l.joinToString(","))
                    tileOrder.forEach { k ->
                        val shown = k in tiles
                        val i = tiles.indexOf(k)
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(shown, { v -> saveTiles(if (v) tiles + k else tiles - k) })
                            Text(TileNames.firstOrNull { it.first == k }?.second ?: k, Modifier.weight(1f))
                            if (shown) {
                                IconButton(onClick = { if (i > 0) saveTiles(tiles.toMutableList().also { l -> l.add(i - 1, l.removeAt(i)) }) }, enabled = i > 0) { Icon(Icons.Rounded.ArrowUpward, "Up") }
                                IconButton(onClick = { if (i < tiles.size - 1) saveTiles(tiles.toMutableList().also { l -> l.add(i + 1, l.removeAt(i)) }) }, enabled = i < tiles.size - 1) { Icon(Icons.Rounded.ArrowDownward, "Down") }
                            }
                        }
                    }
                    Text("Tiles per row", fontWeight = FontWeight.Medium)
                    Choices(listOf("1" to "1", "2" to "2", "3" to "3"), prefs.custom("home.tileCols", "2")) { prefs.saveCustom("home.tileCols", it) }
                    Text("Tile height", fontWeight = FontWeight.Medium)
                    Choices(listOf("s" to "Short", "m" to "Normal", "l" to "Tall"), prefs.custom("home.tileSize", "m")) { prefs.saveCustom("home.tileSize", it) }
                    Text("Tile style", fontWeight = FontWeight.Medium)
                    TextButton(onClick = { showStyles = true }) { Text("Choose from ${com.blacklabs.linkbin.ui.common.TileStyles.list.size} designs or style each tile") }
                    Choices(listOf("theme" to "Theme", "glass" to "Pastel glass", "vivid" to "Vivid", "solid" to "Solid", "outline" to "Outline"), prefs.homeTileStyle) { prefs.saveHomeTileStyle(it) }
                    Text("Recent items: ${prefs.recentCount}", fontWeight = FontWeight.Medium)
                    androidx.compose.material3.Slider(prefs.recentCount.toFloat(), { prefs.saveRecentCount(it.toInt()) }, valueRange = 1f..15f)
                }
                Group("Greeting") {
                    var greet by remember { mutableStateOf(prefs.custom("home.greetText", "")) }
                    OutlinedTextField(greet, { greet = it; prefs.saveCustom("home.greetText", it) }, singleLine = true, label = { Text("Own message (empty = Good morning, name)") }, modifier = Modifier.fillMaxWidth())
                    if ("greeting" !in on) TextButton(onClick = { save(listOf("greeting") + on) }) { Text("Show the greeting on Home") }
                }
                Group("Home header") {
                    Text("Header style", fontWeight = FontWeight.Medium)
                    Choices(listOf("default" to "LinkBin logo") + TabLooks.headers.drop(1), prefs.tabValue("home", "header", "default")) { prefs.saveTabValue("home", "header", it) }
                    TextButton(onClick = { vm.page = null; vm.wallpaperSheet = true }) { Text("Change the background") }
                    TextButton(onClick = { vm.customTab = "home"; vm.page = Page.TABS }) { Text("Accent, cards and corners for Home") }
                    TextButton(onClick = {
                        prefs.saveHomeSections(com.blacklabs.linkbin.data.Prefs.HOME_DEFAULT); prefs.clearCustom("home.")
                        vm.say("Home is back to normal")
                    }) { Text("Reset Home to normal") }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
    if (pinAdd) PinPickerDialog(vm) { pinAdd = false }
}

/** Choose something to pin on Home: features, attached services, bins or favourite links. */
@Composable
private fun PinPickerDialog(vm: VaultViewModel, onClose: () -> Unit) {
    val prefs = vm.prefs
    val folders by vm.folders.collectAsStateWithLifecycle()
    val links by vm.allLinks.collectAsStateWithLifecycle()
    var tab by remember { mutableStateOf(0) }
    val have = com.blacklabs.linkbin.ui.home.HomePins.list(prefs)
    fun add(p: com.blacklabs.linkbin.ui.home.HomePin) {
        com.blacklabs.linkbin.ui.home.HomePins.save(prefs, com.blacklabs.linkbin.ui.home.HomePins.list(prefs) + p); vm.say("Pinned ${p.label}")
    }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Pin on Home") },
        text = {
            Column {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Features", "Services", "Bins", "Links").forEachIndexed { i, l -> ToolPill(selected = tab == i, onClick = { tab = i }, label = { Text(l) }) }
                }
                LazyColumn(Modifier.height(360.dp)) {
                    val rows: List<com.blacklabs.linkbin.ui.home.HomePin> = when (tab) {
                        0 -> com.blacklabs.linkbin.ui.home.PinCatalog
                        1 -> com.blacklabs.linkbin.services.ServiceStore.list(prefs).map { com.blacklabs.linkbin.ui.home.HomePin("service:" + it.id, it.name, "apps", it.color) }
                        2 -> folders.map { com.blacklabs.linkbin.ui.home.HomePin("bin:" + it.id, it.name, "bins", 0xFFF2B705) }
                        else -> links.filter { it.favorite || it.pinned }.ifEmpty { links.take(50) }.map { com.blacklabs.linkbin.ui.home.HomePin("link:" + it.id, it.title.ifBlank { it.domain }, "link", 0xFF14A196) }
                    }
                    items(rows, key = { it.target }) { p ->
                        val added = have.any { it.target == p.target }
                        Row(Modifier.fillMaxWidth().clickable(enabled = !added) { add(p) }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(Color(p.color)), contentAlignment = Alignment.Center) {
                                com.blacklabs.linkbin.ui.home.PinIcon(p, 20.dp)
                            }
                            Text(p.label, Modifier.weight(1f).padding(horizontal = 10.dp), maxLines = 1)
                            Icon(if (added) Icons.Rounded.Check else Icons.Rounded.Add, null, tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Done") } }
    )
}

// ---------------------------------------------------------------------------------------------
// Fonts
// ---------------------------------------------------------------------------------------------

@Composable
fun FontsScreen(vm: VaultViewModel) {
    val prefs = vm.prefs
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val current = prefs.custom("font.family", "serif")
    val ttf = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val ok = try {
                val out = com.blacklabs.linkbin.ui.theme.AppFonts.customFile(ctx)
                out.parentFile?.mkdirs()
                ctx.contentResolver.openInputStream(uri)?.use { i -> out.outputStream().use { o -> i.copyTo(o) } }
                android.graphics.Typeface.createFromFile(out) != null
            } catch (e: Exception) { false }
            if (ok) {
                prefs.saveCustom("font.family", "custom")
                prefs.saveCustom("font.version", System.currentTimeMillis().toString())
                vm.say("Your font is on")
            } else vm.say("That file is not a font LinkBin can read")
        }
    }
    SettingsPage("Fonts", "One font for the whole app", onBack = { vm.page = Page.CUSTOMS }, preview = { Text("LinkBin · Aa Bb 123", style = MaterialTheme.typography.headlineMedium) }) {
        Group("Text size") {
            OptionChipsRaw(listOf("0.85" to "Small", "0.92" to "Compact", "1.0" to "Normal", "1.1" to "Large", "1.2" to "Larger", "1.3" to "Huge"),
                listOf("0.85", "0.92", "1.0", "1.1", "1.2", "1.3").minByOrNull { kotlin.math.abs(it.toFloat() - prefs.fontScale) } ?: "1.0") { prefs.saveFontScale(it.toFloat()) }
        }
        Group("Font") {
            com.blacklabs.linkbin.ui.theme.AppFonts.list.forEach { (k, label) ->
                val fam = remember(k, prefs.custom("font.version", "0")) { com.blacklabs.linkbin.ui.theme.AppFonts.family(ctx, k) }
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                        .background(if (current == k) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                        .clickable {
                            if (k == "custom" && !com.blacklabs.linkbin.ui.theme.AppFonts.customFile(ctx).exists()) ttf.launch(arrayOf("font/*", "application/x-font-ttf", "application/octet-stream", "*/*"))
                            else { prefs.saveCustom("font.family", k); vm.say("Font: $label") }
                        }
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(label, fontFamily = fam, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                        Text("Save links, files and apps · 0123", fontFamily = fam, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (current == k) Icon(Icons.Rounded.Check, null, tint = MaterialTheme.colorScheme.primary)
                }
            }
            OutlinedButton(onClick = { ttf.launch(arrayOf("font/*", "application/x-font-ttf", "application/octet-stream", "*/*")) }, modifier = Modifier.fillMaxWidth()) { Text("Pick a .ttf or .otf font file") }
        }
    }
}

@Composable
private fun OptionChipsRaw(options: List<Pair<String, String>>, value: String, onPick: (String) -> Unit) {
    options.chunked(3).forEach { row ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            row.forEach { (k, l) -> ToolPill(selected = value == k, onClick = { onPick(k) }, label = { Text(l) }, modifier = Modifier.weight(1f)) }
            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Popups
// ---------------------------------------------------------------------------------------------

@Composable
fun PopupsScreen(vm: VaultViewModel) {
    val prefs = vm.prefs
    var tryIt by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("all") }
    val current = prefs.custom("popup.style", "classic")
    val styles = com.blacklabs.linkbin.ui.common.PopupStyles.list
    val favKey = prefs.custom("cat.fav.popup", "")
    val recentKey = prefs.custom("cat.recent.popup", "")
    val shown = remember(query, filter, favKey, recentKey) {
        com.blacklabs.linkbin.ui.common.CatalogPrefs.filter(
            prefs, "popup", filter, query, styles, { it.first }, { it.second }
        )
    }
    fun apply(id: String) {
        prefs.saveCustom("popup.style", id)
        com.blacklabs.linkbin.ui.common.CatalogPrefs.pushRecent(prefs, "popup", id)
    }
    BackHandler { vm.page = Page.CUSTOMS }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 16.dp)) {
            PageHeader("Popups", "How questions and message boxes look", onBack = { vm.page = Page.CUSTOMS })
            // Live preview of the style now in use, everywhere a popup appears.
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                com.blacklabs.linkbin.ui.common.PopupPreview(current, Modifier.fillMaxWidth(.78f))
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${styles.size} styles · ${com.blacklabs.linkbin.ui.common.PopupStyles.label(current) ?: current}",
                    Modifier.weight(1f), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(onClick = { tryIt = true }) { Text("Try current popup") }
            }
            com.blacklabs.linkbin.ui.common.CatalogTools(query, { query = it }, filter, { filter = it },
                onShuffle = { styles.randomOrNull()?.let { apply(it.first) } },
                placeholder = "Search popup styles, e.g. glass, sheet, neon")
            if (shown.isEmpty()) {
                Text("No popup styles match. Clear the search to see the whole catalog.",
                    Modifier.padding(vertical = 16.dp), style = MaterialTheme.typography.bodyMedium)
            }
            androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
                androidx.compose.foundation.lazy.grid.GridCells.Adaptive(158.dp), Modifier.weight(1f),
                contentPadding = PaddingValues(vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                gridItems(shown, key = { it.first }) { (k, l) ->
                    Box(
                        Modifier.clip(RoundedCornerShape(18.dp))
                            .border(if (current == k) 2.dp else 0.dp,
                                if (current == k) MaterialTheme.colorScheme.primary else Color.Transparent,
                                RoundedCornerShape(18.dp))
                            .clickable { apply(k) }.padding(10.dp)
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            androidx.compose.runtime.CompositionLocalProvider(
                                com.blacklabs.linkbin.ui.theme.LocalPopupStyle provides k
                            ) {
                                com.blacklabs.linkbin.ui.common.PopupPreview(k, Modifier.fillMaxWidth())
                            }
                            Text(l, fontSize = 13.sp,
                                fontWeight = if (current == k) FontWeight.Bold else FontWeight.Normal,
                                modifier = Modifier.padding(top = 8.dp, end = 30.dp))
                        }
                        com.blacklabs.linkbin.ui.common.CatalogFavButton(
                            prefs, "popup", k, Modifier.align(Alignment.TopEnd)
                        )
                    }
                }
            }
            Button(onClick = { tryIt = true }, modifier = Modifier.fillMaxWidth().height(50.dp)) { Text("Try it") }
            Spacer(Modifier.height(10.dp))
        }
    }
    if (tryIt) {
        AlertDialog(
            onDismissRequest = { tryIt = false },
            title = { Text("This is your popup") },
            text = { Text("Every question, warning and message in LinkBin now looks like this — installer, AppClone and cleaner included.") },
            confirmButton = { TextButton(onClick = { tryIt = false }) { Text("Looks good") } },
            dismissButton = { TextButton(onClick = { tryIt = false; vm.page = Page.POPUPS }) { Text("Change") } }
        )
    }
}
