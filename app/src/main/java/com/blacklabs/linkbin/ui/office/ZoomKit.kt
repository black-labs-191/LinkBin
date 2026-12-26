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
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.blacklabs.linkbin.ui.common.Icon
import kotlin.math.abs

/**
 * Accent status bar along the bottom, desktop-office style: document state on
 * the left (page, words, Ready, selection totals), zoom on the right —
 * Fit page / Fit width / 100%, a slider and a percent readout.
 */
@Composable
fun OfficeStatusBar(
    accent: Color,
    zoom: Float,
    minZoom: Float = 0.4f,
    maxZoom: Float = 4f,
    onZoom: (Float) -> Unit,
    onFitPage: (() -> Unit)? = null,
    onFitWidth: (() -> Unit)? = null,
    onActualSize: (() -> Unit)? = null,
    left: @Composable RowScope.() -> Unit
) {
    Row(
        Modifier.fillMaxWidth().height(38.dp).background(accent).padding(start = 6.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        left()
        if (onFitPage != null) StatusShortcut("Fit page", onFitPage)
        if (onFitWidth != null) StatusShortcut("Fit width", onFitWidth)
        if (onActualSize != null) StatusShortcut("100%", onActualSize)
        IconButton(onClick = { onZoom((zoom / 1.25f).coerceIn(minZoom, maxZoom)) }, modifier = Modifier.size(28.dp)) {
            Icon(Icons.Rounded.Remove, "Zoom out", tint = Color.White)
        }
        Slider(
            value = zoom.coerceIn(minZoom, maxZoom),
            onValueChange = { onZoom(it) },
            valueRange = minZoom..maxZoom,
            colors = SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = Color.White,
                inactiveTrackColor = Color.White.copy(alpha = 0.4f)
            ),
            modifier = Modifier.weight(1f, fill = false).widthIn(min = 26.dp, max = 110.dp)
        )
        IconButton(onClick = { onZoom((zoom * 1.25f).coerceIn(minZoom, maxZoom)) }, modifier = Modifier.size(28.dp)) {
            Icon(Icons.Rounded.Add, "Zoom in", tint = Color.White)
        }
        Text("${(zoom * 100).toInt()}%", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Color.White, modifier = Modifier.width(36.dp))
    }
}

/** One piece of status text on the accent bar; tappable when [onClick] is given. */
@Composable
fun StatusText(text: String, onClick: (() -> Unit)? = null) {
    Text(
        text, fontSize = 12.sp, color = Color.White, maxLines = 1,
        modifier = Modifier
            .then(if (onClick != null) Modifier.clip(RoundedCornerShape(4.dp)).clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 4.dp, vertical = 4.dp)
    )
}

@Composable
private fun StatusShortcut(label: String, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(4.dp)).clickable(onClick = onClick).padding(horizontal = 3.dp, vertical = 5.dp)
    ) { Text(label, fontSize = 10.sp, color = Color.White, maxLines = 1) }
}

/**
 * Plain zoom strip (kept for any surface that is not a full office screen):
 * slider, percent, Fit page / Fit width / 100%.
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
    Row(
        modifier.fillMaxWidth().background(OfficePalette.Chrome).padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        IconButton(onClick = { onZoom((zoom / 1.25f).coerceIn(minZoom, maxZoom)) }) {
            Icon(Icons.Rounded.Remove, "Zoom out", tint = OfficePalette.Ink)
        }
        Slider(
            value = zoom.coerceIn(minZoom, maxZoom),
            onValueChange = { onZoom(it) },
            valueRange = minZoom..maxZoom,
            modifier = Modifier.weight(1f)
        )
        IconButton(onClick = { onZoom((zoom * 1.25f).coerceIn(minZoom, maxZoom)) }) {
            Icon(Icons.Rounded.Add, "Zoom in", tint = OfficePalette.Ink)
        }
        Text("${(zoom * 100).toInt()}%", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = OfficePalette.Ink, modifier = Modifier.width(48.dp))
        if (onFitPage != null) ZoomShortcut("Fit page", onFitPage)
        if (onFitWidth != null) ZoomShortcut("Fit width", onFitWidth)
        if (onActualSize != null) ZoomShortcut("100%", onActualSize)
    }
}

@Composable
private fun ZoomShortcut(label: String, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(4.dp)).background(Color.White)
            .clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 6.dp)
    ) { Text(label, fontSize = 12.sp, color = OfficePalette.Ink) }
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
