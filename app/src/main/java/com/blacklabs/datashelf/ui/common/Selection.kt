package com.blacklabs.datashelf.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Deselect
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material3.DropdownMenu
import com.blacklabs.datashelf.ui.common.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.max

/**
 * Hold an item, then drag across others to select them all (like a photo gallery). Dragging back
 * shrinks the selection again. If the first item was already selected, dragging unselects.
 */
class DragSelector(
    private val keysInOrder: () -> List<Any>,
    private val current: () -> Set<Any>,
    private val update: (Set<Any>) -> Unit
) {
    private var anchor: Any? = null
    private var base: Set<Any> = emptySet()
    private var adding = true

    fun start(key: Any) {
        anchor = key; base = current(); adding = key !in base
        update(rangeTo(key))
    }

    fun over(key: Any) { if (anchor != null) update(rangeTo(key)) }

    fun end() { anchor = null }

    private fun rangeTo(to: Any): Set<Any> {
        val keys = keysInOrder()
        val a = keys.indexOf(anchor)
        val b = keys.indexOf(to)
        if (a < 0 || b < 0) return current()
        val range = keys.subList(minOf(a, b), maxOf(a, b) + 1).toSet()
        return if (adding) base + range else base - range
    }
}

/** Key of the list item under a point (point relative to the list). */
fun LazyListState.keyAt(p: Offset): Any? {
    val y = p.y.toInt() + layoutInfo.viewportStartOffset
    return layoutInfo.visibleItemsInfo.firstOrNull { y >= it.offset && y < it.offset + it.size }?.key
}

/** Key of the grid cell under (or nearest to) a point. */
fun LazyGridState.keyAt(p: Offset): Any? {
    val x = p.x
    val y = p.y + layoutInfo.viewportStartOffset
    var best: Any? = null
    var bestD = Float.MAX_VALUE
    for (it in layoutInfo.visibleItemsInfo) {
        val dx = max(0f, max(it.offset.x - x, x - (it.offset.x + it.size.width)))
        val dy = max(0f, max(it.offset.y - y, y - (it.offset.y + it.size.height)))
        val d = dx * dx + dy * dy
        if (d < bestD) { bestD = d; best = it.key }
    }
    return if (bestD < 60f * 60f) best else null
}

/**
 * Long-press then drag to select. Works on top of normal taps and scrolling: until the long press
 * happens nothing is taken from the list, so tapping and scrolling behave as usual.
 */
fun Modifier.dragToSelect(
    selector: DragSelector,
    hitTest: (Offset) -> Any?,
    onEdge: (Float) -> Unit,
    onStart: () -> Unit = {}
): Modifier = this.pointerInput(selector) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        val slop = viewConfiguration.touchSlop
        var cancelled = false
        val finishedEarly = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
            var waiting = true
            while (waiting) {
                val ev = awaitPointerEvent(PointerEventPass.Initial)
                val ch = ev.changes.firstOrNull { it.id == down.id }
                if (ch == null || !ch.pressed || ev.changes.size > 1 || (ch.position - down.position).getDistance() > slop) {
                    cancelled = true
                    waiting = false
                }
            }
            true
        }
        if (finishedEarly != null || cancelled) return@awaitEachGesture
        val first = hitTest(down.position) ?: return@awaitEachGesture
        down.consume()
        selector.start(first)
        onStart()
        val edge = 72.dp.toPx()
        var active = true
        while (active) {
            val ev = awaitPointerEvent(PointerEventPass.Initial)
            val ch = ev.changes.firstOrNull { it.id == down.id }
            if (ch == null) {
                active = false
            } else {
                ch.consume()
                if (!ch.pressed) active = false else {
                    val y = ch.position.y
                    val h = size.height.toFloat()
                    onEdge(
                        when {
                            y < edge -> -(edge - y) / 4f
                            y > h - edge -> (y - (h - edge)) / 4f
                            else -> 0f
                        }
                    )
                    hitTest(ch.position)?.let { selector.over(it) }
                }
            }
        }
        onEdge(0f)
        selector.end()
    }
}

/** Scrolls a list while the finger rests near its top or bottom edge during drag-select. */
@Composable
fun EdgeScroll(speed: Float, scroll: suspend (Float) -> Unit) {
    LaunchedEffect(speed) {
        if (abs(speed) > 0.5f) {
            while (true) {
                scroll(speed)
                delay(16)
            }
        }
    }
}

@Composable
fun rememberEdgeSpeed() = remember { mutableFloatStateOf(0f) }

suspend fun LazyListState.edgeScroll(speed: Float) { scrollBy(speed) }
suspend fun LazyGridState.edgeScroll(speed: Float) { scrollBy(speed) }

/**
 * Top bar shown while items are selected: count, select all / none, the main actions and a
 * menu for the rest.
 */
@Composable
fun SelectionBar(
    count: Int,
    total: Int,
    onClose: () -> Unit,
    onSelectAll: () -> Unit,
    onSelectNone: () -> Unit,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
    menu: (@Composable ColumnScope.(close: () -> Unit) -> Unit)? = null
) {
    val cs = MaterialTheme.colorScheme
    var open by remember { mutableStateOf(false) }
    val all = count >= total && total > 0
    Row(
        modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp).clip(RoundedCornerShape(20.dp))
            .background(cs.primaryContainer).padding(horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onClose) { Icon(Icons.Rounded.Close, "Stop selecting", tint = cs.onPrimaryContainer) }
        Text("$count of $total", color = cs.onPrimaryContainer, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, modifier = Modifier.weight(1f))
        IconButton(onClick = { if (all) onSelectNone() else onSelectAll() }) {
            Icon(if (all) Icons.Rounded.Deselect else Icons.Rounded.SelectAll, if (all) "Select none" else "Select all", tint = cs.onPrimaryContainer)
        }
        actions()
        if (menu != null) {
            Box {
                IconButton(onClick = { open = true }) { Icon(Icons.Rounded.MoreVert, "More actions", tint = cs.onPrimaryContainer) }
                DropdownMenu(expanded = open, onDismissRequest = { open = false }) { menu { open = false } }
            }
        }
    }
}

/** Round tick shown on an item while selecting. */
@Composable
fun SelectTick(selected: Boolean, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    Box(
        modifier.size(24.dp).clip(CircleShape)
            .background(if (selected) cs.primary else Color.White.copy(alpha = 0.85f))
            .border(2.dp, if (selected) cs.primary else cs.outline, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (selected) Icon(Icons.Rounded.Check, "Selected", tint = cs.onPrimary, modifier = Modifier.size(16.dp))
    }
}

/** Highlight around a selected item. */
@Composable
fun Modifier.selectedFrame(selected: Boolean, corner: Int = 18): Modifier {
    val cs = MaterialTheme.colorScheme
    return if (!selected) this else this.border(2.dp, cs.primary, RoundedCornerShape(corner.dp)).clip(RoundedCornerShape(corner.dp)).background(cs.primary.copy(alpha = 0.10f))
}
