package com.blacklabs.linkbin.ui.explorer

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.blacklabs.linkbin.data.Prefs
import com.blacklabs.linkbin.ui.common.Icon
import com.blacklabs.linkbin.ui.common.ToolPill
import com.blacklabs.linkbin.ui.theme.ThemeSpec
import com.blacklabs.linkbin.ui.theme.mix

// ---------------------------------------------------------------------------------------------
// Explorer themes: a procedural catalog of 256 looks (32 curated palettes x 8 style variants),
// in the spirit of MT Manager / ZArchiver skins. A theme drives the header bar, page background,
// row style, folder art, file-icon style, accent and row density of the whole explorer.
//
// Persistence (existing generic Prefs custom keys, no Prefs.kt change needed):
//   fx.theme      chosen theme id (manual mode)
//   fx.themeMode  manual | follow | daily | random
//   fx.themeFavs  comma-separated favourite theme ids
// ---------------------------------------------------------------------------------------------

enum class FxFolderStyle { CLASSIC, ROUNDED, SQUARE, TILE, OUTLINE, GRADIENT }
enum class FxRowStyle { FLAT, CARD, STRIPED, OUTLINED }
enum class FxIconStyle { BADGE, COLORED, MONO, PLAIN }
enum class FxDensity(val rowPad: Dp, val icon: Dp, val nameSp: Int) {
    COMPACT(3.dp, 32.dp, 13), COZY(7.dp, 42.dp, 14), ROOMY(11.dp, 50.dp, 15)
}

data class FxTheme(
    val id: String,
    val name: String,
    val family: String,
    val dark: Boolean,
    val header: Color,
    val bg: Color,
    val surface: Color,
    val text: Color,
    val subText: Color,
    val accent: Color,
    val folder: Color,
    val folderStyle: FxFolderStyle,
    val rowStyle: FxRowStyle,
    val iconStyle: FxIconStyle,
    val density: FxDensity,
    val corner: Dp
) {
    val onHeader: Color get() = if (luminance(header) > 0.45f) Color(0xFF171C26) else Color.White
    val onAccent: Color get() = if (luminance(accent) > 0.45f) Color(0xFF171C26) else Color.White
    /** Row fill for [index]; STRIPED alternates, FLAT stays on the page background. */
    fun rowColor(index: Int, selected: Boolean): Color = when {
        selected -> mix(bg, accent, if (dark) 0.38f else 0.20f)
        rowStyle == FxRowStyle.CARD || rowStyle == FxRowStyle.OUTLINED -> surface
        rowStyle == FxRowStyle.STRIPED && index % 2 == 1 -> mix(bg, text, if (dark) 0.07f else 0.045f)
        else -> Color.Transparent
    }
}

private fun luminance(c: Color): Float = 0.299f * c.red + 0.587f * c.green + 0.114f * c.blue

private data class FxPalette(
    val name: String, val dark: Boolean, val header: Long, val bg: Long, val surface: Long,
    val text: Long, val sub: Long, val accent: Long, val folder: Long
)

private fun p(
    name: String, dark: Boolean, header: Long, bg: Long, surface: Long,
    text: Long, sub: Long, accent: Long, folder: Long
) = FxPalette(name, dark, header, bg, surface, text, sub, accent, folder)

private val FxPalettes = listOf(
    // The two references: MT Manager's graphite header + black folder tiles, ZArchiver's
    // lavender header + orange glyph folders.
    p("MT Graphite", false, 0xFF2B2B2B, 0xFFFFFFFF, 0xFFF4F4F5, 0xFF1B1B1B, 0xFF6E6E73, 0xFF1E88E5, 0xFF2E2E2E),
    p("ZArchiver Orange", false, 0xFFDCD4F7, 0xFFFFFFFF, 0xFFF7F5FF, 0xFF201A33, 0xFF6E6785, 0xFF1565F5, 0xFFF59E0B),
    p("Ocean", false, 0xFF0B5FA5, 0xFFF2F8FD, 0xFFFFFFFF, 0xFF102A43, 0xFF5B7A94, 0xFF0B7FD4, 0xFFF2B705),
    p("Midnight", true, 0xFF0D1526, 0xFF111A2E, 0xFF1A2742, 0xFFE8EEF9, 0xFF93A5C4, 0xFF4DA3FF, 0xFFF2B705),
    p("AMOLED Black", true, 0xFF000000, 0xFF000000, 0xFF141414, 0xFFF2F2F2, 0xFF9A9A9A, 0xFF69ECD9, 0xFFF2B705),
    p("Forest", false, 0xFF1E5B3A, 0xFFF3F8F2, 0xFFFFFFFF, 0xFF17301F, 0xFF5F7A63, 0xFF2E9E5B, 0xFFF0A202),
    p("Emerald Night", true, 0xFF06231A, 0xFF0A2E22, 0xFF123B2C, 0xFFE2F5EC, 0xFF8FBFA9, 0xFF2FE6A8, 0xFFF2C14E),
    p("Sunset", false, 0xFFE8561A, 0xFFFFF6EF, 0xFFFFFFFF, 0xFF3A1E0E, 0xFF8A6A55, 0xFFF0761A, 0xFFF59E0B),
    p("Grape", false, 0xFF5B2EA6, 0xFFF7F3FF, 0xFFFFFFFF, 0xFF2A1750, 0xFF72639B, 0xFF7C4DFF, 0xFFF2B705),
    p("Plum Night", true, 0xFF2A1030, 0xFF351640, 0xFF452052, 0xFFF6E9FA, 0xFFBE9CC9, 0xFFD6339E, 0xFFF2B705),
    p("Rose", false, 0xFFC2185B, 0xFFFFF3F7, 0xFFFFFFFF, 0xFF3D1224, 0xFF8A5A6E, 0xFFD6336C, 0xFFF59E0B),
    p("Cherry Dark", true, 0xFF330A14, 0xFF420E1B, 0xFF551627, 0xFFFBE9EE, 0xFFC99AA7, 0xFFFF4D6D, 0xFFF2B705),
    p("Teal Glass", false, 0xFF0B7A75, 0xFFEEF8F6, 0xFFFFFFFF, 0xFF0E2E2C, 0xFF55736F, 0xFF0FA3A3, 0xFFF2B705),
    p("Paper", false, 0xFFF3EAD8, 0xFFFBF7EE, 0xFFFFFFFF, 0xFF33291A, 0xFF85755C, 0xFFB7860B, 0xFFE8A33D),
    p("Sand", false, 0xFFC89B6A, 0xFFFAF3E8, 0xFFFFFFFF, 0xFF3B2A18, 0xFF8A7256, 0xFFB4762A, 0xFFE0A458),
    p("Coffee", true, 0xFF241610, 0xFF2E1D14, 0xFF3D281B, 0xFFF3E7DA, 0xFFB89B84, 0xFFE8A33D, 0xFFD98E4A),
    p("Mint", false, 0xFFBFEAD8, 0xFFF2FBF6, 0xFFFFFFFF, 0xFF123528, 0xFF5E7D6E, 0xFF12B981, 0xFFF2B705),
    p("Sky", false, 0xFFBFE0F7, 0xFFF2F9FE, 0xFFFFFFFF, 0xFF14304A, 0xFF5E7A94, 0xFF2196F3, 0xFFF2B705),
    p("Lavender", false, 0xFFD9CFF7, 0xFFF8F5FF, 0xFFFFFFFF, 0xFF2B2145, 0xFF72679B, 0xFF7C5CFC, 0xFFF2A60D),
    p("Peach", false, 0xFFFFD9C2, 0xFFFFF7F0, 0xFFFFFFFF, 0xFF40241A, 0xFF8A6A5E, 0xFFF0764A, 0xFFF2B705),
    p("Slate", false, 0xFF3C4A5E, 0xFFF4F6F9, 0xFFFFFFFF, 0xFF1C2733, 0xFF64748B, 0xFF3D7BD6, 0xFFF2B705),
    p("Carbon", true, 0xFF17191D, 0xFF1E2126, 0xFF2A2E35, 0xFFEDEFF2, 0xFF9AA3AF, 0xFFF2B705, 0xFFF2B705),
    p("Neon Lime", true, 0xFF101A05, 0xFF16220A, 0xFF203010, 0xFFEFF9E0, 0xFFA9C48A, 0xFFA6E22E, 0xFFD4F542),
    p("Cyber Pink", true, 0xFF1A0A24, 0xFF240E33, 0xFF321647, 0xFFF7E9FF, 0xFFB79BD1, 0xFFFF2E9E, 0xFF00E5FF),
    p("Royal Gold", true, 0xFF1C1608, 0xFF26200F, 0xFF352D17, 0xFFF7EFD2, 0xFFBFAE7E, 0xFFD4AF37, 0xFFE8C766),
    p("Arctic", false, 0xFFDCEEF5, 0xFFF5FAFC, 0xFFFFFFFF, 0xFF16303E, 0xFF5F7E8F, 0xFF0E9BB5, 0xFFF2B705),
    p("Desert", false, 0xFFB5522A, 0xFFFBF1E6, 0xFFFFFFFF, 0xFF3D2114, 0xFF8A6A55, 0xFFD96C33, 0xFFE8A33D),
    p("Berry", false, 0xFF7A1E4F, 0xFFFDF2F7, 0xFFFFFFFF, 0xFF38102A, 0xFF85607A, 0xFFC2187A, 0xFFF2A60D),
    p("Indigo Night", true, 0xFF141B45, 0xFF1B2358, 0xFF262F70, 0xFFE9ECFF, 0xFF9AA3D9, 0xFF6C7CFF, 0xFFF2C14E),
    p("Crimson", false, 0xFFB71C1C, 0xFFFFF5F5, 0xFFFFFFFF, 0xFF3D0F0F, 0xFF8A5A5A, 0xFFD32F2F, 0xFFF2B705),
    p("Aqua Deep", true, 0xFF04222B, 0xFF06303D, 0xFF0A4254, 0xFFE0F7FA, 0xFF8AB8C4, 0xFF00BCD4, 0xFFF2C14E),
    p("Olive", false, 0xFF556B2F, 0xFFF7F9EE, 0xFFFFFFFF, 0xFF2A3318, 0xFF707A55, 0xFF7A9A2E, 0xFFE8A33D)
)

/** One style variant applied to every palette: folder art, rows, icons, density, corners. */
private data class FxVariant(
    val suffix: String, val folderStyle: FxFolderStyle, val rowStyle: FxRowStyle,
    val iconStyle: FxIconStyle, val density: FxDensity, val corner: Dp, val monoFolder: Boolean = false
)

private val FxVariants = listOf(
    FxVariant("", FxFolderStyle.CLASSIC, FxRowStyle.FLAT, FxIconStyle.BADGE, FxDensity.COZY, 10.dp),
    FxVariant("Cards", FxFolderStyle.ROUNDED, FxRowStyle.CARD, FxIconStyle.COLORED, FxDensity.COZY, 16.dp),
    FxVariant("Compact", FxFolderStyle.SQUARE, FxRowStyle.FLAT, FxIconStyle.BADGE, FxDensity.COMPACT, 4.dp),
    FxVariant("Stripes", FxFolderStyle.CLASSIC, FxRowStyle.STRIPED, FxIconStyle.COLORED, FxDensity.COZY, 8.dp),
    FxVariant("Tiles", FxFolderStyle.TILE, FxRowStyle.CARD, FxIconStyle.MONO, FxDensity.ROOMY, 20.dp),
    FxVariant("Outline", FxFolderStyle.OUTLINE, FxRowStyle.OUTLINED, FxIconStyle.PLAIN, FxDensity.COZY, 12.dp),
    FxVariant("Gradient", FxFolderStyle.GRADIENT, FxRowStyle.CARD, FxIconStyle.COLORED, FxDensity.COZY, 18.dp),
    FxVariant("Mono", FxFolderStyle.ROUNDED, FxRowStyle.FLAT, FxIconStyle.MONO, FxDensity.COMPACT, 14.dp, monoFolder = true)
)

object ExplorerThemes {
    /** 32 palettes x 8 variants = 256 themes. */
    val all: List<FxTheme> by lazy {
        FxPalettes.flatMap { pal ->
            FxVariants.mapIndexed { vi, v ->
                FxTheme(
                    id = pal.name.lowercase().replace(' ', '-') + "-" + vi,
                    name = if (v.suffix.isEmpty()) pal.name else "${pal.name} ${v.suffix}",
                    family = pal.name,
                    dark = pal.dark,
                    header = Color(pal.header), bg = Color(pal.bg), surface = Color(pal.surface),
                    text = Color(pal.text), subText = Color(pal.sub), accent = Color(pal.accent),
                    folder = if (v.monoFolder) Color(pal.accent) else Color(pal.folder),
                    folderStyle = v.folderStyle, rowStyle = v.rowStyle, iconStyle = v.iconStyle,
                    density = v.density, corner = v.corner
                )
            }
        }
    }

    fun byId(id: String): FxTheme = all.firstOrNull { it.id == id } ?: all.first()

    /** A theme built from the app's current look, for "follow app theme" mode. */
    fun followApp(look: ThemeSpec): FxTheme = FxTheme(
        id = "follow-app", name = "Follow app theme", family = "App", dark = look.dark,
        header = if (look.dark) mix(look.solid, look.accent, 0.35f) else look.accent,
        bg = look.solid, surface = look.card, text = look.text, subText = look.subText,
        accent = look.accent, folder = Color(0xFFF2B705),
        folderStyle = FxFolderStyle.CLASSIC, rowStyle = FxRowStyle.CARD,
        iconStyle = FxIconStyle.COLORED, density = FxDensity.COZY, corner = 16.dp
    )

    /**
     * The theme to show right now. [mode] is fx.themeMode, [manualId] is fx.theme,
     * [openSeed] changes on every explorer open (random mode).
     */
    fun resolve(mode: String, manualId: String, look: ThemeSpec, openSeed: Int): FxTheme = when (mode) {
        "follow" -> followApp(look)
        "daily" -> {
            val day = System.currentTimeMillis() / 86_400_000L
            all[((day * 31 + 7) % all.size).toInt()]
        }
        "random" -> all[((openSeed % all.size) + all.size) % all.size]
        else -> byId(manualId)
    }
}

val FxThemeModes = listOf(
    "manual" to "Manual", "follow" to "Follow app", "daily" to "Daily rotate", "random" to "Random on open"
)

/**
 * Theme picker sheet: auto-mode chips, search, favourites and a live mini-preview of every
 * theme. Tapping a preview applies it instantly (the explorer behind the sheet restyles) and
 * switches to manual; the sheet stays up so several can be tried in a row.
 */
@Composable
fun ExplorerThemeSheet(
    prefs: Prefs,
    current: FxTheme,
    mode: String,
    onMode: (String) -> Unit,
    onPick: (FxTheme) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var favsOnly by remember { mutableStateOf(false) }
    var favs by remember {
        mutableStateOf(prefs.custom("fx.themeFavs", "").split(',').filter { it.isNotBlank() }.toSet())
    }
    val shown = remember(query, favsOnly, favs) {
        ExplorerThemes.all.filter { t ->
            (!favsOnly || t.id in favs) &&
                (query.isBlank() || t.name.contains(query, ignoreCase = true) || t.family.contains(query, ignoreCase = true))
        }
    }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(48.dp).clip(RoundedCornerShape(16.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFFD6336C), Color(0xFF8259DC), Color(0xFF2F6BD6)))),
                    contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Palette, null, tint = Color.White, modifier = Modifier.size(26.dp))
                }
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text("Explorer themes", fontWeight = FontWeight.ExtraBold, fontSize = 20.sp)
                    Text(
                        "${ExplorerThemes.all.size} themes · now: ${current.name}",
                        fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, "Close") }
            }
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FxThemeModes.forEach { (key, label) ->
                    ToolPill(selected = mode == key, onClick = { onMode(key) }, label = { Text(label) })
                }
                ToolPill(
                    selected = favsOnly, onClick = { favsOnly = !favsOnly },
                    label = { Text("Favourites (${favs.size})") },
                    leadingIcon = { Icon(Icons.Rounded.Star, null, Modifier.size(15.dp)) }
                )
            }
            Text(
                when (mode) {
                    "follow" -> "The explorer follows your app theme and colours."
                    "daily" -> "A new theme every day, picked for you automatically."
                    "random" -> "A surprise theme each time you open the explorer. Tap again to reshuffle."
                    else -> "Tap any preview to use it right away. Star the ones you love."
                },
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            com.blacklabs.linkbin.ui.settings.AutoChangeBar(
                prefs, "explorer", Modifier.padding(top = 8.dp),
                onApplied = { onPick(ExplorerThemes.byId(prefs.custom("fx.theme", "mt-graphite-0"))) },
                onChanged = {
                    if (prefs.custom("rotate.fx.theme.interval", "0") != "0") onMode("manual")
                }
            )
            OutlinedTextField(
                value = query, onValueChange = { query = it }, singleLine = true,
                placeholder = { Text("Search ${ExplorerThemes.all.size} themes, e.g. ocean, compact, mono") },
                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                trailingIcon = {
                    if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Rounded.Close, "Clear") }
                },
                shape = RoundedCornerShape(28.dp),
                modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp)
            )
            if (shown.isEmpty()) Box(Modifier.fillMaxWidth().height(180.dp), contentAlignment = Alignment.Center) {
                Text(
                    if (favsOnly) "No favourites yet · tap a star to add one" else "No theme matches \"$query\"",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else LazyVerticalGrid(
                GridCells.Fixed(2), Modifier.fillMaxWidth().heightIn(max = 300.dp),
                contentPadding = PaddingValues(bottom = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(shown, key = { it.id }) { t ->
                    ThemePreview(
                        theme = t,
                        selected = t.id == current.id,
                        favourite = t.id in favs,
                        onPick = { onPick(t) },
                        onFavourite = {
                            favs = if (t.id in favs) favs - t.id else favs + t.id
                            prefs.saveCustom("fx.themeFavs", favs.joinToString(","))
                        }
                    )
                }
            }
            TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End).padding(bottom = 14.dp)) {
                Text("Done")
            }
        }
    }
}

/** Miniature of the explorer in [theme]: header bar, folder rows, name and star. */
@Composable
private fun ThemePreview(
    theme: FxTheme, selected: Boolean, favourite: Boolean,
    onPick: () -> Unit, onFavourite: () -> Unit
) {
    Column(
        Modifier.clip(RoundedCornerShape(20.dp))
            .border(if (selected) 2.5.dp else 1.dp, if (selected) theme.accent else theme.subText.copy(alpha = 0.35f), RoundedCornerShape(20.dp))
            .background(theme.bg).clickable(onClick = onPick)
    ) {
        Row(
            Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(theme.header, mix(theme.header, theme.accent, 0.45f)))).padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("/storage/emulated/0/", color = theme.onHeader, fontSize = 10.sp, fontWeight = FontWeight.Bold,
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            if (selected) Box(
                Modifier.size(18.dp).clip(CircleShape).background(theme.accent),
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Rounded.Check, "In use", Modifier.size(12.dp), tint = theme.onAccent) }
        }
        Column(Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            listOf("Download", "DCIM", "Documents").forEachIndexed { i, label ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(theme.corner.coerceAtMost(12.dp)))
                        .background(theme.rowColor(i, selected = false))
                        .then(
                            if (theme.rowStyle == FxRowStyle.OUTLINED)
                                Modifier.border(1.dp, theme.subText.copy(alpha = 0.4f), RoundedCornerShape(theme.corner.coerceAtMost(12.dp)))
                            else Modifier
                        )
                        .padding(horizontal = 6.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FxFolderShape(theme, 24.dp, fxFolderGlyph(label))
                    Column(Modifier.padding(start = 8.dp)) {
                        Text(label, color = theme.text, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        Text("26-12-26 08:07", color = theme.subText, fontSize = 8.sp, maxLines = 1)
                    }
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(start = 10.dp, end = 2.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(theme.name, color = theme.text, fontSize = 12.5.sp, fontWeight = FontWeight.ExtraBold,
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            IconButton(onClick = onFavourite, modifier = Modifier.size(32.dp)) {
                Icon(
                    if (favourite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                    if (favourite) "Remove favourite" else "Add favourite",
                    Modifier.size(18.dp), tint = if (favourite) Color(0xFFF2B705) else theme.subText
                )
            }
        }
    }
}
