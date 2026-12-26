package com.blacklabs.linkbin.ui.office

import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.blacklabs.linkbin.ui.common.Icon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun PdfAssembly(files: List<Uri>, merging: Boolean, change: (List<Uri>) -> Unit, add: () -> Unit, create: () -> Unit) {
    val resolver = LocalContext.current.contentResolver
    fun move(from: Int, to: Int) {
        if (from in files.indices && to in files.indices) change(files.toMutableList().apply { add(to, removeAt(from)) })
    }
    com.blacklabs.linkbin.ui.common.AlertDialog(
        onDismissRequest = { change(emptyList()) },
        title = {
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Icon(Icons.Rounded.PictureAsPdf, null, tint = OfficePalette.Pdf)
                Text(if (merging) "  Merge PDFs" else "  Images to PDF")
            }
        },
        text = {
            Column {
                Text("${files.size} selected · Saved in this order", style = MaterialTheme.typography.labelLarge)
                Row {
                    TextButton(add) { Text("Add files") }
                    TextButton({ change(files.reversed()) }, enabled = files.size > 1) { Text("Reverse") }
                }
                LazyColumn(Modifier.heightIn(max = 310.dp)) {
                    itemsIndexed(files, key = { _, uri -> uri.toString() }) { i, uri ->
                        val name by produceState(uri.lastPathSegment.orEmpty(), uri) {
                            value = withContext(Dispatchers.IO) {
                                runCatching {
                                    resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                                        if (it.moveToFirst()) it.getString(0) else null
                                    }
                                }.getOrNull() ?: uri.lastPathSegment.orEmpty()
                            }
                        }
                        ListItem(
                            headlineContent = { Text("${i+1}. $name", maxLines = 2, overflow = TextOverflow.Ellipsis) },
                            supportingContent = {
                                Row {
                                    IconButton({ move(i, i-1) }, enabled = i > 0) { Icon(Icons.Rounded.ArrowUpward, "Move up") }
                                    IconButton({ move(i, i+1) }, enabled = i < files.lastIndex) { Icon(Icons.Rounded.ArrowDownward, "Move down") }
                                    IconButton({ change(files - uri) }) { Icon(Icons.Rounded.Close, "Remove") }
                                }
                            }
                        )
                    }
                }
                if (merging && files.size < 2) Text("Add another PDF to merge.", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton({ change(emptyList()) }) { Text("Cancel") } },
        confirmButton = { Button(create, enabled = !merging || files.size > 1, colors = ButtonDefaults.buttonColors(containerColor = OfficePalette.Pdf)) { Text("Create PDF") } }
    )
}
