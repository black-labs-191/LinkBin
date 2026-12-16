package com.blacklabs.datashelf.ui.common

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.blacklabs.datashelf.data.Prefs

val LinkViews = listOf(
    "cards" to "Detailed cards",
    "compact" to "Compact list",
    "large" to "Large picture cards",
    "grid2" to "Grid, 2 columns",
    "grid3" to "Icon grid, 3 columns"
)

val FolderViews = listOf(
    "tree" to "Expandable tree",
    "list" to "Cards list",
    "grid2" to "Grid, 2 columns",
    "icons" to "Icon grid, 3 columns"
)

/** Pick how links or folders are laid out, and what each item shows. */
@Composable
fun ViewOptionsDialog(prefs: Prefs, forFolders: Boolean, onDismiss: () -> Unit) {
    val options = if (forFolders) FolderViews else LinkViews
    val current = if (forFolders) prefs.folderView else prefs.linkView
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (forFolders) "Folder view" else "Link view") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                options.forEach { (key, label) ->
                    Row(
                        Modifier.fillMaxWidth().clickable { if (forFolders) prefs.saveFolderView(key) else prefs.saveLinkView(key) },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = current == key, onClick = { if (forFolders) prefs.saveFolderView(key) else prefs.saveLinkView(key) })
                        Text(label, style = MaterialTheme.typography.bodyLarge)
                    }
                }
                if (!forFolders) {
                    HorizontalDivider(Modifier.padding(vertical = 8.dp))
                    ToggleRow("Show pictures", prefs.showThumbs) { prefs.saveShowThumbs(it) }
                    ToggleRow("Show descriptions", prefs.showDesc) { prefs.saveShowDesc(it) }
                    ToggleRow("Show tags and folder", prefs.showTags) { prefs.saveShowTags(it) }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } }
    )
}

@Composable
private fun ToggleRow(label: String, value: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onChange(!value) }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Switch(checked = value, onCheckedChange = onChange)
    }
}
