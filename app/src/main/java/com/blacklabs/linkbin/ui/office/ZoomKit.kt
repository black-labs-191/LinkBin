package com.blacklabs.linkbin.ui.office

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.blacklabs.linkbin.ui.common.Icon
import kotlin.math.abs

/**
 * Shared zoom controls for the document, sheet and PDF views: a slider with a
 * percent label plus Fit page / Fit width / 100% shortcuts.
 */
@Composable
fun ZoomBar(
    zoom: Float,
    minZoom: Float = 0.4f,
    maxZoom: Float = 4f,
    onZoom: (Float) -> Unit,
    onFitPage: (() -> Unit)? = null,
    onFitWidth: (() -> Unit)? = null,
    onActualSize: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier.fillMaxWidth().background(cs.surfaceContainer).padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        IconButton(onClick = { onZoom((zoom / 1.25f).coerceIn(minZoom, maxZoom)) }) {
            Icon(Icons.Rounded.Remove, "Zoom out")
        }
        Slider(
            value = zoom.coerceIn(minZoom, maxZoom),
            onValueChange = { onZoom(it) },
            valueRange = minZoom..maxZoom,
            modifier = Modifier.weight(1f)
        )
        IconButton(onClick = { onZoom((zoom * 1.25f).coerceIn(minZoom, maxZoom)) }) {
            Icon(Icons.Rounded.Add, "Zoom in")
        }
        Text("${(zoom * 100).toInt()}%", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.width(48.dp))
        if (onFitPage != null) ZoomShortcut("Fit page", onFitPage)
        if (onFitWidth != null) ZoomShortcut("Fit width", onFitWidth)
        if (onActualSize != null) ZoomShortcut("100%", onActualSize)
    }
}

@Composable
private fun ZoomShortcut(label: String, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Box(
        Modifier.clip(RoundedCornerShape(10.dp)).background(cs.surfaceContainerHigh)
            .clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 6.dp)
    ) { Text(label, fontSize = 12.sp, color = cs.onSurface) }
}

/**
 * Two-finger pinch zoom that does not steal single-finger touches, so scrolling,
 * text selection and cell taps keep working underneath. [onPinch] receives the
 * zoom factor for this move and the pinch centroid, so callers can keep the
 * reading position anchored under the fingers.
 */
fun Modifier.pinchZoom(onPinch: (factor: Float, centroid: Offset) -> Unit): Modifier =
    pointerInput(Unit) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false)
            do {
                val ev = awaitPointerEvent()
                if (ev.changes.count { it.pressed } >= 2) {
                    val z = ev.calculateZoom()
                    if (z != 1f && z.isFinite()) {
                        onPinch(z, ev.calculateCentroid())
                        ev.changes.forEach { it.consume() }
                    }
                }
            } while (ev.changes.any { it.pressed })
        }
    }

/**
 * Double-tap detector that only observes: it never consumes the taps, so the
 * view underneath still gets them (word selection in a document, cell taps in
 * a sheet). [onDoubleTap] fires with the tap position.
 */
fun Modifier.observeDoubleTap(onDoubleTap: (Offset) -> Unit): Modifier =
    pointerInput(Unit) {
        var lastUp = 0L
        var lastPos = Offset.Zero
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val start = down.position
            var moved = false
            var upTime = 0L
            do {
                val ev = awaitPointerEvent()
                val change = ev.changes.firstOrNull { it.id == down.id }
                if (change != null) {
                    if (abs(change.position.x - start.x) > 40f || abs(change.position.y - start.y) > 40f) moved = true
                    if (!change.pressed && upTime == 0L) upTime = change.uptimeMillis
                }
            } while (ev.changes.any { it.pressed })
            if (!moved && upTime > 0L) {
                val near = abs(start.x - lastPos.x) < 120f && abs(start.y - lastPos.y) < 120f
                if (near && upTime - lastUp in 1..350L) {
                    onDoubleTap(start)
                    lastUp = 0L
                } else {
                    lastUp = upTime
                    lastPos = start
                }
            }
        }
    }

/** Toggles between fit (1x) and a closer reading zoom. */
fun toggledZoom(current: Float, close: Float = 2f): Float = if (current > 1.15f) 1f else close
