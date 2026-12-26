package com.blacklabs.linkbin.ui.settings

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.blacklabs.linkbin.R
import com.blacklabs.linkbin.VaultViewModel
import com.blacklabs.linkbin.ui.common.softShadow

/** The launcher icon styles. Each one is an <activity-alias> in the manifest. */
object AppIcons {
    val shapes = listOf(
        "system" to "Phone's shape", "circle" to "Circle", "rounded" to "Rounded", "soft" to "Extra round",
        "squircle" to "Squircle", "teardrop" to "Teardrop", "leaf" to "Leaf", "pebble" to "Pebble", "square" to "Square",
        "hexagon" to "Hexagon", "octagon" to "Octagon", "shield" to "Shield", "flower" to "Flower", "clover" to "Clover",
        "pill" to "Pill", "arch" to "Arch", "none" to "No border", "nonelight" to "No border, light"
    )

    /** key, label, top colour, bottom colour */
    private val palette = listOf(
        Triple("cream", "Cream", 0xFFFBF8F1 to 0xFFEDE5D4), Triple("white", "White", 0xFFFFFFFF to 0xFFF1F3F6),
        Triple("teal", "Teal", 0xFF3CC8B6 to 0xFF0F7A71), Triple("night", "Night", 0xFF2C3560 to 0xFF0D1120),
        Triple("sunset", "Sunset", 0xFFFFB25E to 0xFFE8561A), Triple("rose", "Rose", 0xFFFF9DB5 to 0xFFE5476F),
        Triple("berry", "Berry", 0xFFC2185B to 0xFF6E0D35), Triple("purple", "Purple", 0xFF9B6BFF to 0xFF5B2DBE),
        Triple("lavender", "Lavender", 0xFFEEE7FF to 0xFFC7B8F5), Triple("ocean", "Ocean", 0xFF3B82F6 to 0xFF1E3A8A),
        Triple("sky", "Sky", 0xFFD8F2FF to 0xFF8BD3F7), Triple("mint", "Mint", 0xFFDFFBEE to 0xFF9BE7C4),
        Triple("forest", "Forest", 0xFF2F6B4F to 0xFF123524), Triple("gold", "Gold", 0xFFFFE38F to 0xFFF2B705),
        Triple("coral", "Coral", 0xFFFFA48C to 0xFFF2643D), Triple("graphite", "Graphite", 0xFF5A6070 to 0xFF2A2E38),
        Triple("black", "Black", 0xFF2A2A2A to 0xFF000000)
    )
    val colors: List<Pair<String, String>> = palette.map { it.first to it.second }

    /** A soft white glow separates the navy basket from dark backgrounds. */
    val darkColors = setOf("night", "berry", "purple", "ocean", "forest", "graphite", "black")

    private fun cap(s: String) = s.replaceFirstChar { it.uppercaseChar() }

    private fun noColor(shape: String) = shape == "none" || shape == "nonelight"

    fun aliasClass(shape: String, color: String): String =
        "com.blacklabs.datashelf.Icon" + cap(shape) + (if (noColor(shape)) "" else cap(color))

    private fun all(): List<String> =
        shapes.flatMap { (s, _) -> if (noColor(s)) listOf(aliasClass(s, "")) else colors.map { (c, _) -> aliasClass(s, c) } }

    /** Turns on the chosen icon and turns every other one off (only touching the ones that need it). */
    fun apply(ctx: Context, shape: String, color: String): Boolean = try {
        val pm = ctx.packageManager
        val target = aliasClass(shape, color)
        pm.setComponentEnabledSetting(ComponentName(ctx.packageName, target), PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP)
        all().filter { it != target }.forEach { cls ->
            val cn = ComponentName(ctx.packageName, cls)
            val state = try { pm.getComponentEnabledSetting(cn) } catch (e: Exception) { -1 }
            if (state != PackageManager.COMPONENT_ENABLED_STATE_DISABLED && (state != PackageManager.COMPONENT_ENABLED_STATE_DEFAULT || (cls.endsWith("IconSystemCream") || cls.endsWith("IconSoftCream")))) {
                pm.setComponentEnabledSetting(cn, PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP)
            }
        }
        true
    } catch (e: Exception) { false }

    fun brushOf(key: String): Brush {
        val c = palette.firstOrNull { it.first == key }?.third ?: palette[0].third
        return Brush.verticalGradient(listOf(Color(c.first), Color(c.second)))
    }

    /** The exact border drawing used on the launcher (a vector in res/drawable). */
    fun shapeDrawable(ctx: Context, shape: String, color: String): Int =
        ctx.resources.getIdentifier("ics_${shape}_$color", "drawable", ctx.packageName)
}

/** A drawing of how the launcher icon will look. */
@Composable
fun IconSample(shape: String, color: String, size: Dp, selected: Boolean = false, onClick: (() -> Unit)? = null) {
    val ctx = LocalContext.current
    val glow = if (color in AppIcons.darkColors || shape == "nonelight") {
        Modifier.drawBehind {
            drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.7f), Color.Transparent)))
        }
    } else Modifier
    Box(
        Modifier.size(size + 12.dp)
            .then(if (onClick != null) Modifier.clip(RoundedCornerShape(18.dp)).clickable(onClick = onClick) else Modifier)
            .then(if (selected) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(18.dp)) else Modifier),
        contentAlignment = Alignment.Center
    ) {
        // Preview geometry matches the real icon: [size] is the masked 72dp
        // launcher view of the 108dp canvas, and the logo bitmap box is
        // 54dp there (artwork ~50.6dp tall = 70% of the mask) or 48dp over
        // a shape tile. The old 0.88-0.92 previews promised a far bigger
        // logo than the drawer ever showed.
        when {
            // Opaque backdrop, exactly like the launcher icon: cream, or night for the glow variant.
            shape == "none" || shape == "nonelight" -> Box(
                Modifier.size(size).softShadow(RoundedCornerShape(30), 5.dp).clip(RoundedCornerShape(30))
                    .background(if (shape == "nonelight") AppIcons.brushOf("night") else AppIcons.brushOf("cream")),
                contentAlignment = Alignment.Center
            ) {
                Image(painterResource(R.drawable.linkbin_logo), null, Modifier.size(size * 0.75f).then(glow))
            }
            // "Extra round + Cream" is the default icon itself (no inner tile).
            shape == "system" || (shape == "soft" && color == "cream") -> Box(
                Modifier.size(size).softShadow(RoundedCornerShape(30), 5.dp).clip(RoundedCornerShape(30)).background(AppIcons.brushOf(color))
                    .then(if (color == "white" || color == "cream") Modifier.border(0.5.dp, Color.Black.copy(alpha = 0.12f), RoundedCornerShape(30)) else Modifier),
                contentAlignment = Alignment.Center
            ) {
                Image(painterResource(R.drawable.linkbin_logo), null, Modifier.size(size * 0.75f).then(glow))
            }
            else -> {
                // Cream tile behind the shape (night/black/graphite keep their dark tile),
                // matching the adaptive icon so no black ring shows in the drawer or recents.
                val backdrop = when (color) { "black", "night", "graphite" -> color; else -> "cream" }
                Box(
                    Modifier.size(size).softShadow(RoundedCornerShape(30), 5.dp).clip(RoundedCornerShape(30))
                        .background(AppIcons.brushOf(backdrop)),
                    contentAlignment = Alignment.Center
                ) {
                    // The vector is the full 108dp canvas and [size] is the masked
                    // 72dp view, so draw it 108/72 times bigger; the logo bitmap
                    // box is 48 of those 108dp over the tile.
                    val id = remember(shape, color) { AppIcons.shapeDrawable(ctx, shape, color) }
                    Box(Modifier.requiredSize(size * 1.5f), contentAlignment = Alignment.Center) {
                        if (id != 0) Image(painterResource(id), null, Modifier.fillMaxSize())
                        Image(painterResource(R.drawable.linkbin_logo), null, Modifier.fillMaxSize(0.444f).then(glow))
                    }
                }
            }
        }
    }
}

@Composable
fun AppIconScreen(vm: VaultViewModel) {
    val prefs = vm.prefs
    val ctx = LocalContext.current
    var shape by remember { mutableStateOf(prefs.custom("app.icon.shape", "soft")) }
    var color by remember { mutableStateOf(prefs.custom("app.icon.color", "cream")) }
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("all") }
    val combo = "$shape:$color"
    val favKey = prefs.custom("cat.fav.appicon", "")
    val recentKey = prefs.custom("cat.recent.appicon", "")
    val shownShapes = remember(query, filter, favKey, recentKey) {
        val marked = when (filter) {
            "fav" -> com.blacklabs.linkbin.ui.common.CatalogPrefs.favourites(prefs, "appicon")
            "recent" -> com.blacklabs.linkbin.ui.common.CatalogPrefs.recent(prefs, "appicon")
            else -> null
        }
        AppIcons.shapes.filter { (k, label) ->
            (query.isBlank() || label.contains(query.trim(), true)) &&
                (marked == null || marked.any { it.substringBefore(':') == k })
        }
    }
    val applied = prefs.custom("app.icon.shape", "soft") == shape && prefs.custom("app.icon.color", "cream") == color
    SettingsPage("App icon", "Shape and colour of the LinkBin icon", onBack = { vm.page = com.blacklabs.linkbin.Page.CUSTOMS }, preview = {
        Box(Modifier.fillMaxWidth().height(170.dp).clip(RoundedCornerShape(24.dp)).background(Brush.linearGradient(listOf(Color(0xFF3B3240), Color(0xFF1E2A2A)))), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconSample(shape, color, 98.dp)
                Text("LinkBin", color = Color.White, fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp))
            }
        }
    }) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Text(
                "${AppIcons.shapes.size} shapes × ${AppIcons.colors.size} colours",
                Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium
            )
            com.blacklabs.linkbin.ui.common.CatalogFavButton(prefs, "appicon", combo)
        }
        com.blacklabs.linkbin.ui.common.CatalogTools(query, { query = it }, filter, { filter = it },
            onShuffle = {
                shape = AppIcons.shapes.random().first
                color = AppIcons.colors.random().first
            }, placeholder = "Search icon shapes")
        AutoChangeBar(prefs, "appicon", onApplied = {
            shape = prefs.custom("app.icon.shape", "soft")
            color = prefs.custom("app.icon.color", "cream")
            vm.say("Icon changed. Your launcher may take a few seconds to show it.")
        })
        Group("Border shape (${shownShapes.size} of ${AppIcons.shapes.size})") {
            if (shownShapes.isEmpty()) Text(
                "No shapes match. Clear the search or shuffle for a surprise.",
                fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            shownShapes.chunked(3).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    row.forEach { (k, label) ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(4.dp)) {
                            IconSample(k, color, 58.dp, selected = shape == k) { shape = k }
                            Text(label, fontSize = 12.sp, textAlign = TextAlign.Center, fontWeight = if (shape == k) FontWeight.Bold else FontWeight.Normal)
                        }
                    }
                }
            }
            Text(
                "\"Extra round\" is the default border. \"Phone's shape\" lets your launcher cut the icon (on Samsung that is a rounded square). The other shapes keep their own border on any phone. \"No border, light\" suits dark wallpapers.",
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (shape != "none" && shape != "nonelight") Group("Colour (${AppIcons.colors.size})") {
            AppIcons.colors.chunked(5).forEach { row ->
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    row.forEach { (k, label) ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                            Box(
                                Modifier.size(40.dp).clip(CircleShape).background(AppIcons.brushOf(k))
                                    .border(if (color == k) 3.dp else 1.dp, if (color == k) MaterialTheme.colorScheme.primary else Color.Black.copy(alpha = 0.12f), CircleShape)
                                    .clickable { color = k }
                            )
                            Text(label, fontSize = 11.sp, maxLines = 1, modifier = Modifier.padding(top = 4.dp))
                        }
                    }
                    repeat(5 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
        Button(
            onClick = {
                if (AppIcons.apply(ctx, shape, color)) {
                    prefs.saveCustom("app.icon.shape", shape); prefs.saveCustom("app.icon.color", color)
                    com.blacklabs.linkbin.ui.common.CatalogPrefs.pushRecent(prefs, "appicon", combo)
                    vm.say("Icon changed. Your launcher may take a few seconds to show it.")
                } else vm.say("This phone did not allow the icon change")
            },
            enabled = !applied,
            modifier = Modifier.fillMaxWidth().height(52.dp)
        ) { Text(if (applied) "This icon is in use" else "Use this icon") }
        Text(
            "Some launchers remove the home-screen shortcut when the icon changes; add LinkBin to your home screen again from the app drawer if that happens.",
            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
