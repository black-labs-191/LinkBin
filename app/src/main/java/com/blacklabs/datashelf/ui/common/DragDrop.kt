package com.blacklabs.datashelf.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.DriveFileMove
import com.blacklabs.datashelf.ui.common.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.material3.TextButton
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.blacklabs.datashelf.DragPayload
import kotlin.math.roundToInt

/** Folder id used as a drop target for "the top level" (no parent). */
const val ROOT_TARGET = -1L

/**
 * Drag and drop between folders, like a computer: drag the ⋮⋮ handle of selected items
 * and drop them on a folder (or on the "up" bar).
 */
class DropZone {
    var dragging by mutableStateOf<DragPayload?>(null)
    var pointer by mutableStateOf(Offset.Zero)
    var hover by mutableStateOf<Long?>(null)
    internal val targets = HashMap<Long, Rect>()

    internal fun update(p: Offset) {
        pointer = p
        val d = dragging ?: return
        hover = targets.entries.firstOrNull { it.value.contains(p) && it.key !in d.folders }?.key
    }
}

@Composable
fun rememberDropZone(): DropZone = remember { DropZone() }

/** Marks a folder row as a place things can be dropped on. */
fun Modifier.dropTarget(zone: DropZone, folderId: Long): Modifier = composed {
    DisposableEffect(zone, folderId) { onDispose { zone.targets.remove(folderId) } }
    Modifier.onGloballyPositioned { zone.targets[folderId] = it.boundsInRoot() }
}

/** Highlights a folder while something is dragged over it. */
fun Modifier.dropHighlight(zone: DropZone, folderId: Long, shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(18.dp)): Modifier = composed {
    if (zone.dragging != null && zone.hover == folderId)
        Modifier.border(2.5.dp, MaterialTheme.colorScheme.primary, shape).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f), shape)
    else Modifier
}

/** The ⋮⋮ handle: drag it to carry [payload] to another folder; [onDrop] gets the folder id. */
@Composable
fun DragHandle(zone: DropZone, payload: () -> DragPayload?, onDrop: (DragPayload, Long) -> Unit, modifier: Modifier = Modifier) {
    var coords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    Box(
        modifier
            .size(36.dp)
            .clip(RoundedCornerShape(10.dp))
            .onGloballyPositioned { coords = it }
            .pointerInput(zone) {
                detectDragGestures(
                    onDragStart = { o ->
                        val p = payload()
                        if (p != null) { zone.dragging = p; zone.update(coords?.localToRoot(o) ?: o) }
                    },
                    onDrag = { change, _ ->
                        if (zone.dragging != null) {
                            change.consume()
                            coords?.let { zone.update(it.localToRoot(change.position)) }
                        }
                    },
                    onDragEnd = {
                        val p = zone.dragging
                        val h = zone.hover
                        zone.dragging = null; zone.hover = null
                        if (p != null && h != null) onDrop(p, h)
                    },
                    onDragCancel = { zone.dragging = null; zone.hover = null }
                )
            },
        contentAlignment = Alignment.Center
    ) { Icon(Icons.Rounded.DragIndicator, "Drag to a folder", tint = MaterialTheme.colorScheme.primary) }
}

/** The little label that follows the finger while dragging. Put it last inside a full-screen Box. */
@Composable
fun DragGhost(zone: DropZone) {
    val d = zone.dragging ?: return
    var origin by remember { mutableStateOf(Offset.Zero) }
    val density = LocalDensity.current
    Box(Modifier.onGloballyPositioned { origin = it.positionInRoot() }) {
        val local = zone.pointer - origin
        Surface(
            shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.primary, shadowElevation = 8.dp,
            modifier = Modifier.offset { IntOffset((local.x + with(density) { 12.dp.toPx() }).roundToInt(), (local.y - with(density) { 44.dp.toPx() }).roundToInt()) }
        ) {
            Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.DriveFileMove, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(18.dp))
                Text(
                    "  " + d.label + if (zone.hover != null) "  → drop" else "",
                    color = MaterialTheme.colorScheme.onPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

/** "3 items cut · Paste here" bar shown while something waits on the clipboard. */
@Composable
fun PasteBar(vm: com.blacklabs.datashelf.VaultViewModel, target: Long?, targetName: String, modifier: Modifier = Modifier) {
    val c = vm.clip ?: return
    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.inverseSurface, shadowElevation = 8.dp, modifier = modifier) {
        Row(Modifier.padding(start = 16.dp, end = 6.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${c.items.count} ${if (c.copy) "copied" else "cut"} · into $targetName",
                color = MaterialTheme.colorScheme.inverseOnSurface, fontSize = 13.sp, maxLines = 1, modifier = Modifier.weight(1f)
            )
            TextButton(onClick = { vm.clip = null }) { Text("Cancel", color = MaterialTheme.colorScheme.inverseOnSurface.copy(alpha = 0.7f)) }
            TextButton(onClick = { vm.paste(target) }) { Text("Paste here", color = MaterialTheme.colorScheme.inversePrimary, fontWeight = FontWeight.Bold) }
        }
    }
}

/** While dragging inside a folder: a bar to drop things one level up. */
@Composable
fun DropUpBar(zone: DropZone, parentId: Long?, parentName: String, modifier: Modifier = Modifier) {
    if (zone.dragging == null) return
    val id = parentId ?: ROOT_TARGET
    Surface(
        shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = modifier.dropTarget(zone, id).dropHighlight(zone, id, RoundedCornerShape(16.dp))
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.DriveFileMove, null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
            Text("  Drop here to move up to $parentName", color = MaterialTheme.colorScheme.onSecondaryContainer, fontSize = 14.sp)
        }
    }
}
