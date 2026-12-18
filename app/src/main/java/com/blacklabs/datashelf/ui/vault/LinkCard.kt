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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.AddToHomeScreen
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Unarchive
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.blacklabs.datashelf.data.LinkEntity
import com.blacklabs.datashelf.ui.common.Favicon

class CardActions(
    val onOpen: () -> Unit,
    val onCopy: () -> Unit,
    val onShare: () -> Unit,
    val onPin: () -> Unit,
    val onArchive: () -> Unit,
    val onEdit: () -> Unit,
    val onFavorite: () -> Unit,
    val onRead: () -> Unit,
    val onRefresh: () -> Unit,
    val onReader: () -> Unit,
    val onDelete: () -> Unit,
    val onClick: () -> Unit,
    val onLongClick: () -> Unit
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LinkCard(
    link: LinkEntity,
    folderName: String?,
    selected: Boolean,
    actions: CardActions,
    onTagClick: (String) -> Unit,
    onDomainClick: (String) -> Unit,
    showThumb: Boolean = true,
    showDesc: Boolean = true,
    showTags: Boolean = true
) {
    var menu by remember { mutableStateOf(false) }
    val container = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer
    Card(
        shape = itemShape(),
        colors = CardDefaults.cardColors(containerColor = itemContainer(selected)),
        border = itemBorder(),
        modifier = Modifier
            .fillMaxWidth()
            .clip(itemShape())
            .combinedClickable(onClick = actions.onClick, onLongClick = actions.onLongClick)
    ) {
        Column(Modifier.padding(start = 12.dp, end = 4.dp, top = 12.dp, bottom = 2.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Favicon(link.faviconUrl, link.domain, 36.dp)
                Column(Modifier.weight(1f).padding(start = 12.dp, end = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.secondaryContainer)
                                .combinedClickable(onClick = { onDomainClick(link.domain) })
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(link.domain.ifBlank { "link" }, fontSize = 11.sp, maxLines = 1, color = MaterialTheme.colorScheme.onSurface)
                        }
                        if (link.pinned) Icon(Icons.Rounded.PushPin, null, Modifier.padding(start = 6.dp).size(14.dp), tint = MaterialTheme.colorScheme.primary)
                        if (link.favorite) Icon(Icons.Rounded.Star, null, Modifier.padding(start = 4.dp).size(14.dp), tint = MaterialTheme.colorScheme.tertiary)
                        if (link.hasSnapshot) Icon(Icons.Rounded.CloudOff, null, Modifier.padding(start = 4.dp).size(14.dp), tint = MaterialTheme.colorScheme.outline)
                        if (!link.read) Box(Modifier.padding(start = 6.dp).size(7.dp).clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.primary))
                    }
                    Text(
                        link.displayTitle(),
                        fontWeight = if (link.read) FontWeight.Medium else FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                    if (showDesc && link.description.isNotBlank()) {
                        Text(
                            link.description,
                            fontSize = 12.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (link.notes.isNotBlank()) {
                        Text(
                            link.notes,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                }
                if (showThumb && link.imageUrl.isNotBlank()) {
                    AsyncImage(
                        model = link.imageUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.padding(end = 8.dp).size(68.dp).clip(RoundedCornerShape(12.dp))
                    )
                }
            }
            val tags = link.tagList()
            if (showTags && (tags.isNotEmpty() || folderName != null)) {
                Row(Modifier.padding(top = 8.dp, start = 48.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (folderName != null) {
                        Text(
                            folderName, fontSize = 11.sp, maxLines = 1,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.primaryContainer)
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                    tags.take(3).forEach { t ->
                        Text(
                            "#$t", fontSize = 11.sp, maxLines = 1,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                .combinedClickable(onClick = { onTagClick(t) })
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                    if (tags.size > 3) Text("+${tags.size - 3}", fontSize = 11.sp, color = MaterialTheme.colorScheme.outline)
                }
            }
            Row(Modifier.fillMaxWidth().height(40.dp), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                SmallAction(Icons.Rounded.OpenInNew, "Open", actions.onOpen)
                SmallAction(Icons.Rounded.ContentCopy, "Copy link", actions.onCopy)
                SmallAction(Icons.Rounded.Share, "Share", actions.onShare)
                SmallAction(Icons.Rounded.PushPin, if (link.pinned) "Unpin" else "Pin", actions.onPin)
                SmallAction(if (link.archived) Icons.Rounded.Unarchive else Icons.Rounded.Archive, if (link.archived) "Unarchive" else "Archive", actions.onArchive)
                Box {
                    SmallAction(Icons.Rounded.MoreVert, "More", { menu = true })
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text("Edit") }, leadingIcon = { Icon(Icons.Rounded.Edit, null) }, onClick = { menu = false; actions.onEdit() })
                        DropdownMenuItem(
                            text = { Text(if (link.favorite) "Remove favorite" else "Favorite") },
                            leadingIcon = { Icon(if (link.favorite) Icons.Rounded.StarBorder else Icons.Rounded.Star, null) },
                            onClick = { menu = false; actions.onFavorite() }
                        )
                        DropdownMenuItem(
                            text = { Text(if (link.read) "Mark unread" else "Mark read") },
                            leadingIcon = { Icon(Icons.Rounded.DoneAll, null) },
                            onClick = { menu = false; actions.onRead() }
                        )
                        DropdownMenuItem(text = { Text("Reader / preview") }, leadingIcon = { Icon(Icons.Rounded.MenuBook, null) }, onClick = { menu = false; actions.onReader() })
                        DropdownMenuItem(text = { Text("Refresh details") }, leadingIcon = { Icon(Icons.Rounded.Refresh, null) }, onClick = { menu = false; actions.onRefresh() })
                        val pctx = androidx.compose.ui.platform.LocalContext.current
                        DropdownMenuItem(text = { Text("Add to home screen") }, leadingIcon = { Icon(Icons.Rounded.AddToHomeScreen, null) }, onClick = {
                            menu = false
                            val ok = com.blacklabs.datashelf.services.HomeShortcuts.pin(pctx, "link:" + link.id, link.title.ifBlank { link.domain }, 0xFF14A196, null)
                            android.widget.Toast.makeText(pctx, if (ok) "Shortcut sent to your home screen" else "Your launcher does not allow shortcuts", android.widget.Toast.LENGTH_SHORT).show()
                        })
                        DropdownMenuItem(text = { Text("Delete") }, leadingIcon = { Icon(Icons.Rounded.Delete, null) }, onClick = { menu = false; actions.onDelete() })
                    }
                }
            }
        }
    }
}

@Composable
private fun SmallAction(icon: androidx.compose.ui.graphics.vector.ImageVector, desc: String, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(38.dp)) {
        Icon(icon, contentDescription = desc, modifier = Modifier.size(19.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
