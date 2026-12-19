package com.blacklabs.datashelf.ui.vault

import com.blacklabs.datashelf.ui.common.itemBorder
import com.blacklabs.datashelf.ui.common.itemContainer
import com.blacklabs.datashelf.ui.common.itemShape

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import com.blacklabs.datashelf.ui.common.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.blacklabs.datashelf.data.LinkEntity
import com.blacklabs.datashelf.ui.common.Favicon

@Composable
private fun LinkMenu(link: LinkEntity, a: CardActions, open: Boolean, dismiss: () -> Unit) {
    DropdownMenu(expanded = open, onDismissRequest = dismiss) {
        DropdownMenuItem(text = { Text("Open") }, onClick = { dismiss(); a.onOpen() })
        DropdownMenuItem(text = { Text("Copy link") }, onClick = { dismiss(); a.onCopy() })
        DropdownMenuItem(text = { Text("Share") }, onClick = { dismiss(); a.onShare() })
        DropdownMenuItem(text = { Text(if (link.pinned) "Unpin" else "Pin") }, onClick = { dismiss(); a.onPin() })
        DropdownMenuItem(text = { Text(if (link.favorite) "Remove favorite" else "Favorite") }, onClick = { dismiss(); a.onFavorite() })
        DropdownMenuItem(text = { Text(if (link.archived) "Unarchive" else "Archive") }, onClick = { dismiss(); a.onArchive() })
        DropdownMenuItem(text = { Text("Edit") }, onClick = { dismiss(); a.onEdit() })
        DropdownMenuItem(text = { Text("Reader / preview") }, onClick = { dismiss(); a.onReader() })
        val pctx = androidx.compose.ui.platform.LocalContext.current
        DropdownMenuItem(text = { Text("Add to home screen") }, onClick = {
            dismiss()
            val ok = com.blacklabs.datashelf.services.HomeShortcuts.pin(pctx, "link:" + link.id, link.title.ifBlank { link.domain }, 0xFF14A196, null)
            android.widget.Toast.makeText(pctx, if (ok) "Shortcut sent to your home screen" else "Your launcher does not allow shortcuts", android.widget.Toast.LENGTH_SHORT).show()
        })
        DropdownMenuItem(text = { Text("Delete") }, onClick = { dismiss(); a.onDelete() })
    }
}

/** One line per link: icon, title and domain. Fits the most links on screen. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LinkCompactRow(link: LinkEntity, folderName: String?, selected: Boolean, actions: CardActions) {
    var menu by remember { mutableStateOf(false) }
    Card(
        shape = itemShape(),
        colors = CardDefaults.cardColors(containerColor = itemContainer(selected)),
        border = itemBorder(),
        modifier = Modifier.fillMaxWidth().clip(itemShape()).combinedClickable(onClick = actions.onClick, onLongClick = actions.onLongClick)
    ) {
        Row(Modifier.padding(start = 12.dp, top = 6.dp, bottom = 6.dp, end = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Favicon(link.faviconUrl, link.domain, 30.dp)
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(link.displayTitle(), fontWeight = if (link.read) FontWeight.Medium else FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    link.domain.ifBlank { link.url } + (folderName?.let { " · $it" } ?: ""),
                    fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (link.pinned) Icon(Icons.Rounded.PushPin, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
            if (link.favorite) Icon(Icons.Rounded.Star, null, Modifier.padding(start = 4.dp).size(14.dp), tint = MaterialTheme.colorScheme.tertiary)
            Box {
                IconButton(onClick = { menu = true }, modifier = Modifier.size(40.dp)) { Icon(Icons.Rounded.MoreVert, "More") }
                LinkMenu(link, actions, menu) { menu = false }
            }
        }
    }
}

/** Big picture on top, title below. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LinkLargeCard(link: LinkEntity, folderName: String?, selected: Boolean, actions: CardActions, showThumb: Boolean, showDesc: Boolean) {
    var menu by remember { mutableStateOf(false) }
    Card(
        shape = itemShape(),
        colors = CardDefaults.cardColors(containerColor = itemContainer(selected)),
        border = itemBorder(),
        modifier = Modifier.fillMaxWidth().clip(itemShape()).combinedClickable(onClick = actions.onClick, onLongClick = actions.onLongClick)
    ) {
        Column {
            if (showThumb) {
                if (link.imageUrl.isNotBlank()) {
                    AsyncImage(link.imageUrl, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f))
                } else {
                    Box(Modifier.fillMaxWidth().aspectRatio(16f / 7f).background(MaterialTheme.colorScheme.secondaryContainer), contentAlignment = Alignment.Center) {
                        Favicon(link.faviconUrl, link.domain, 44.dp)
                    }
                }
            }
            Row(Modifier.padding(start = 14.dp, top = 10.dp, bottom = 8.dp, end = 4.dp), verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Text(link.displayTitle(), fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (showDesc && link.description.isNotBlank()) {
                        Text(link.description, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(link.domain + (folderName?.let { " · $it" } ?: ""), fontSize = 11.sp, color = MaterialTheme.colorScheme.primary, maxLines = 1, modifier = Modifier.padding(top = 2.dp))
                }
                Box {
                    IconButton(onClick = { menu = true }, modifier = Modifier.size(40.dp)) { Icon(Icons.Rounded.MoreVert, "More") }
                    LinkMenu(link, actions, menu) { menu = false }
                }
            }
        }
    }
}

/** Grid tile. [big] = 2 columns with picture; otherwise a small icon tile for 3 columns. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LinkGridTile(link: LinkEntity, selected: Boolean, actions: CardActions, big: Boolean, showThumb: Boolean) {
    var menu by remember { mutableStateOf(false) }
    Card(
        shape = itemShape(),
        colors = CardDefaults.cardColors(containerColor = itemContainer(selected)),
        border = itemBorder(),
        modifier = Modifier.fillMaxWidth().clip(itemShape()).combinedClickable(onClick = actions.onClick, onLongClick = actions.onLongClick)
    ) {
        Box {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                if (big && showThumb) {
                    if (link.imageUrl.isNotBlank()) {
                        AsyncImage(link.imageUrl, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxWidth().aspectRatio(16f / 10f))
                    } else {
                        Box(Modifier.fillMaxWidth().aspectRatio(16f / 10f).background(MaterialTheme.colorScheme.secondaryContainer), contentAlignment = Alignment.Center) {
                            Favicon(link.faviconUrl, link.domain, 40.dp)
                        }
                    }
                } else {
                    Box(Modifier.padding(top = 14.dp)) { Favicon(link.faviconUrl, link.domain, if (big) 40.dp else 44.dp) }
                }
                Text(
                    link.displayTitle(), fontWeight = FontWeight.Medium, fontSize = if (big) 13.sp else 12.sp,
                    maxLines = if (big) 2 else 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
                )
            }
            Box(Modifier.align(Alignment.TopEnd)) {
                IconButton(onClick = { menu = true }, modifier = Modifier.size(32.dp)) { Icon(Icons.Rounded.MoreVert, "More", Modifier.size(18.dp)) }
                LinkMenu(link, actions, menu) { menu = false }
            }
        }
    }
}
