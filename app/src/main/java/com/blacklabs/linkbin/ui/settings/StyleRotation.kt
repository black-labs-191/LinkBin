package com.blacklabs.linkbin.ui.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.blacklabs.linkbin.data.Prefs
import com.blacklabs.linkbin.ui.common.PopupStyles
import com.blacklabs.linkbin.ui.common.TabLooks
import com.blacklabs.linkbin.ui.common.packNames
import com.blacklabs.linkbin.ui.common.surface2
import com.blacklabs.linkbin.ui.nav.*
import com.blacklabs.linkbin.ui.theme.*

internal fun rotationDue(interval: String, last: Long, now: Long, opening: Boolean): Boolean {
    if (interval == "open") return opening
    val minutes = interval.toLongOrNull() ?: return false
    return minutes in 1L..10080L && (now < last || now - last >= minutes * 60_000L)
}

private class Rotation(
    val id: String, val title: String, val options: List<String>,
    val current: Prefs.() -> String = { custom(id, "") },
    val apply: Prefs.(String) -> Unit = { saveCustom(id, it) }
) {
    val interval = "rotate.$id.interval"
    val stamp = "rotate.$id.last"
    fun change(prefs: Prefs, now: Long) {
        val index = options.indexOf(current(prefs))
        val next = when {
            prefs.custom("rotate.order", "random") == "next" -> (index + 1) % options.size
            index < 0 -> options.indices.random()
            else -> (index + (1 until options.size).random()) % options.size
        }
        apply(prefs, options[next])
        prefs.saveCustom(stamp, now.toString())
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
            { barConfig().encode() }, { BarConfig.decode(it)?.let { bar -> saveBar(bar) } }),
        Rotation("glyph.pack", "Icon pack", packNames.indices.map { it.toString() }),
        Rotation("tile", "Home tiles", tileArt, { homeTileStyle }, { saveHomeTileStyle(it) }),
        Rotation("pin.style", "Pinned shortcuts", tileArt),
        Rotation("bubble.sent", "LinkSouls sent messages", bubbleArt),
        Rotation("bubble.received", "LinkSouls received messages", bubbleArt),
        Rotation("popup.style", "Popups", PopupStyles.list.map { it.first }),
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
                                                ?: if (active.id.startsWith("tool.") || selected.isBlank()) spec.name else selected,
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
                TextButton({ rotations.filter { prefs.custom(it.interval, "0") != "0" }.forEach { prefs.saveCustom(it.interval, "0") } }) {
                    Text("Stop all style schedules")
                }
            }
        }
    }
}
