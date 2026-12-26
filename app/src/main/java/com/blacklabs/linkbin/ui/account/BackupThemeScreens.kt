package com.blacklabs.linkbin.ui.account

import com.blacklabs.linkbin.ui.common.ToolPill
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Backup
import com.blacklabs.linkbin.ui.common.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import com.blacklabs.linkbin.ui.common.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.blacklabs.linkbin.Page
import com.blacklabs.linkbin.SnackEvent
import com.blacklabs.linkbin.VaultViewModel
import com.blacklabs.linkbin.backup.BackupManager
import com.blacklabs.linkbin.backup.LocalBackup
import com.blacklabs.linkbin.ui.common.rememberExporter
import com.blacklabs.linkbin.ui.theme.AccentPresets
import com.blacklabs.linkbin.ui.theme.accentColor
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import java.text.DateFormat
import java.util.Date

@Composable
private fun SectionCard(title: String, content: @Composable () -> Unit) {
    Text(title.uppercase(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 6.dp, top = 14.dp, bottom = 6.dp))
    Surface(
        shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.10f)), modifier = Modifier.fillMaxWidth()
    ) { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { content() } }
}

private fun fmt(t: Long): String = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(t))

@Composable
fun ThemeScreen(vm: VaultViewModel) {
    val shellBack = com.blacklabs.linkbin.ui.nav.LocalShellBack.current
    val prefs = vm.prefs
    var hex by remember { mutableStateOf("") }
    PageScaffold("Themes and colours", onBack = { shellBack?.invoke() }) {
        SectionCard("Theme packs") {
            Text("One tap sets the background and accent colour together, with readable text.", style = MaterialTheme.typography.bodySmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                com.blacklabs.linkbin.ui.theme.Wallpapers.packs.forEach { pk ->
                    val wp = com.blacklabs.linkbin.ui.theme.Wallpapers.presets.first { it.key == pk.wallpaper }
                    val sel = prefs.wallpaper == pk.wallpaper && prefs.accent == "custom" && prefs.customAccent == (0xFF000000L or (pk.accent and 0xFFFFFF))
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable {
                        prefs.saveWallpaperPreset(pk.wallpaper); prefs.saveCustomAccent(0xFF000000L or (pk.accent and 0xFFFFFF))
                    }) {
                        Box(
                            Modifier.size(width = 78.dp, height = 100.dp).clip(RoundedCornerShape(16.dp))
                                .background(com.blacklabs.linkbin.ui.theme.Wallpapers.brush(wp))
                                .border(if (sel) 3.dp else 1.dp, if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f), RoundedCornerShape(16.dp))
                        ) {
                            Text("Aa", color = if (wp.dark) Color.White else Color(0xFF1B1F2A), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(8.dp))
                            Box(Modifier.align(Alignment.BottomStart).padding(8.dp).size(18.dp).clip(CircleShape).background(Color(0xFF000000L or (pk.accent and 0xFFFFFF))))
                            if (sel) Icon(Icons.Rounded.Check, null, tint = if (wp.dark) Color.White else Color.Black, modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).size(16.dp))
                        }
                        Text(pk.label, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 3.dp).size(width = 78.dp, height = 28.dp), maxLines = 2, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    }
                }
            }
        }
        SectionCard("Background") {
            Text("Pick a preset, your own colour or a photo. Text colours follow the background automatically. Tip: long-press empty space on the Vault or Folders screen.", style = MaterialTheme.typography.bodySmall)
            Button(onClick = { vm.wallpaperSheet = true }, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().height(48.dp)) { Text("Change background") }
        }
        SectionCard("Accent colour") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                AccentPresets.forEach { p ->
                    val sel = prefs.accent == p.key
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { prefs.saveAccent(p.key) }) {
                        Box(
                            Modifier.size(46.dp).clip(CircleShape).background(Color(p.color))
                                .border(if (sel) 3.dp else 0.dp, MaterialTheme.colorScheme.onSurface, CircleShape),
                            contentAlignment = Alignment.Center
                        ) { if (sel) Icon(Icons.Rounded.Check, null, tint = Color.White) }
                        Text(p.label, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 3.dp))
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(hex, { hex = it.filter { c -> c.isLetterOrDigit() }.take(6) }, label = { Text("Custom hex, e.g. FF5722") }, singleLine = true, modifier = Modifier.weight(1f))
                Button(onClick = {
                    val v = hex.toLongOrNull(16)
                    if (hex.length == 6 && v != null) prefs.saveCustomAccent(0xFF000000L or v) else vm.snack = SnackEvent("Enter 6 hex digits")
                }) { Text("Apply") }
            }
        }
        SectionCard("Corners") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("sharp" to "Sharp", "round" to "Rounded", "soft" to "Extra soft").forEach { (k, l) ->
                    ToolPill(selected = prefs.corners == k, onClick = { prefs.saveCorners(k) }, label = { Text(l) })
                }
            }
        }
        SectionCard("Preview") {
            Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("LinkBin", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("Black Labs Tech", style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(10.dp))
                    Button(onClick = {}) { Text("Primary button") }
                }
            }
        }
    }
}
