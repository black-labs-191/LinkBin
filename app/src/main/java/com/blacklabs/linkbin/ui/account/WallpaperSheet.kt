package com.blacklabs.linkbin.ui.account

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.ExperimentalMaterial3Api
import com.blacklabs.linkbin.ui.common.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.blacklabs.linkbin.SnackEvent
import com.blacklabs.linkbin.VaultViewModel
import com.blacklabs.linkbin.ui.theme.Wallpapers
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val SolidChoices = listOf(
    0xFFFFFFFFL, 0xFFFFF5E9L, 0xFFF3F4F8L, 0xFFFFF1F5L, 0xFFE4F6EAL, 0xFFDCEBFAL,
    0xFF0B7A75L, 0xFF1E6BD6L, 0xFF6C47E0L, 0xFFD6336CL, 0xFFE8590CL, 0xFF2B9348L,
    0xFF475569L, 0xFF1B1F2AL, 0xFF3A1D5CL, 0xFF5A1230L
)

/** Opens on a long-press of empty space: preset wallpapers, a plain colour, or a gallery photo. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun WallpaperSheet(vm: VaultViewModel, onDismiss: () -> Unit) {
    val prefs = vm.prefs
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch {
            val lum = withContext(Dispatchers.IO) { Wallpapers.importPhoto(ctx, uri) }
            if (lum != null) prefs.saveWallpaperPhoto(lum) else vm.snack = SnackEvent("Could not use that picture")
        }
    }
    // Always a light cream sheet, matching the Wallpapers screens.
    val parentTypography = MaterialTheme.typography
    val parentShapes = MaterialTheme.shapes
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Color(0xFF12857A), onPrimary = Color.White,
            primaryContainer = Color(0xFFD6F0EC), onPrimaryContainer = Color(0xFF0A3F39),
            secondary = Color(0xFFD9561A), onSecondary = Color.White,
            background = Color(0xFFFBF7ED), onBackground = Color(0xFF1B2436),
            surface = Color(0xFFFBF7ED), onSurface = Color(0xFF1B2436),
            surfaceVariant = Color(0xFFF1EBDC), onSurfaceVariant = Color(0xFF55607A),
            surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFFFFDF8),
            surfaceContainer = Color.White, surfaceContainerHigh = Color(0xFFFAF5E9),
            surfaceContainerHighest = Color(0xFFF3EDE0),
            outline = Color(0xFFB9AE97), outlineVariant = Color(0xFFE7DFCE)
        ),
        typography = parentTypography, shapes = parentShapes
    ) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFFFBF7ED), contentColor = Color(0xFF1B2436)
    ) {
        Box(Modifier.fillMaxWidth().height(92.dp).padding(horizontal = 18.dp).clip(RoundedCornerShape(20.dp)), contentAlignment = Alignment.Center) {
            Wallpapers.Background(prefs)
            androidx.compose.material3.Surface(shape = RoundedCornerShape(16.dp)) {
                Text("LinkBin", Modifier.padding(horizontal = 20.dp, vertical = 8.dp), style = MaterialTheme.typography.titleMedium)
            }
        }
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 20.dp, vertical = 4.dp)) {
            Text("Customize background", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text("Text colours switch automatically so everything stays readable.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(14.dp))
            Text("Presets", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Wallpapers.presets.forEach { p ->
                    val sel = prefs.wallpaper == p.key
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { prefs.saveWallpaperPreset(p.key) }) {
                        Box(
                            Modifier.size(width = 72.dp, height = 96.dp).clip(RoundedCornerShape(14.dp))
                                .background(Wallpapers.brush(p))
                                .border(if (sel) 3.dp else 1.dp, if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f), RoundedCornerShape(14.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Aa", color = if (p.dark) Color.White else Color(0xFF1B1F2A), style = MaterialTheme.typography.titleMedium)
                            if (sel) Icon(Icons.Rounded.Check, null, tint = if (p.dark) Color.White else Color.Black, modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).size(16.dp))
                        }
                        Text(p.label, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 3.dp))
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Text("Your own colour", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SolidChoices.forEach { c ->
                    val sel = prefs.wallpaper == "color" && prefs.wallpaperColor == (0xFF000000L or (c and 0xFFFFFF))
                    Box(
                        Modifier.size(38.dp).clip(CircleShape).background(Color(0xFF000000L or (c and 0xFFFFFF)))
                            .border(if (sel) 3.dp else 1.dp, if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f), CircleShape)
                            .clickable { val argb = 0xFF000000L or (c and 0xFFFFFF); prefs.saveWallpaperColor(argb, Wallpapers.luminance(argb)) }
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Text("Your own picture", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = { picker.launch("image/*") }, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().height(48.dp)) {
                Icon(Icons.Rounded.Image, null); Text("  Choose from gallery")
            }
            if (prefs.wallpaper == "photo") {
                Spacer(Modifier.height(8.dp))
                Text("Darken picture", style = MaterialTheme.typography.bodySmall)
                Slider(value = prefs.wallpaperDim, onValueChange = { prefs.saveWallpaperDim(it) }, valueRange = 0f..0.7f)
            }
            Spacer(Modifier.height(10.dp))
            OutlinedButton(onClick = { prefs.saveWallpaperPreset("linkbin") }, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().height(46.dp)) {
                Icon(Icons.Rounded.RestartAlt, null); Text("  Reset to LinkBin")
            }
            Spacer(Modifier.height(16.dp))
        }
    }
    }
}
