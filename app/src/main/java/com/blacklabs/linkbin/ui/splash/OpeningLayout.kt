package com.blacklabs.linkbin.ui.splash

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** The seam lies in the paper between the basket and wordmark. Keep all crops
 * inside the decorative margins, even when resizing a multi-window activity. */
internal data class OpeningPanel(
    val left: Float, val top: Float, val right: Float, val bottom: Float,
    val sourceTop: Float, val sourceBottom: Float, val zoom: Float
) {
    val sx = (right - left) * zoom / 864f
    val sy = (bottom - top) / (sourceBottom - sourceTop)
    val x = left - (right - left) * (zoom - 1f) / 2f
    val y = top - sourceTop * sy
}

internal fun openingLayout(w: Float, h: Float): List<OpeningPanel> {
    val ratio = w / h
    if (ratio >= 1.15f) {
        val split = kotlin.math.round(w / 2f)
        return listOf(
            OpeningPanel(0f, 0f, split, h, 0f, 760f, (2.2f / ratio).coerceIn(1f, 1.15f)),
            OpeningPanel(split, 0f, w, h, 760f, 1536f, (2.2f / ratio).coerceIn(1f, 1.055f))
        )
    }
    val zoom = (864f / (ratio * 1536f)).coerceAtLeast(1f)
    val split = kotlin.math.round(h * (760f / 1536f + (zoom - 1f).coerceAtMost(.25f) * .09f))
    return listOf(
        OpeningPanel(0f, 0f, w, split, 0f, 760f, zoom.coerceAtMost(1.13f)),
        OpeningPanel(0f, split, w, h, 760f, 1536f, zoom.coerceAtMost(1.055f))
    )
}

// ---- tour compatibility ------------------------------------------------------
// The first screen and login above are main's originals verbatim. The
// first-run tour (TourScreen.kt, shown between them) still uses the cream
// palette and BLACK LABS TECH pill from the previous round, so those two
// pieces are kept here unchanged for it.

internal val InkNavy = Color(0xFF14213D)
internal val DeepNavy = Color(0xFF0E1830)
internal val TealLink = Color(0xFF0E7C74)
internal val TealBright = Color(0xFF17A398)
internal val GoldLink = Color(0xFFF2B33D)
internal val BadgeOrange = Color(0xFFFF6A00)

/** Warm cream paper used across the tour. */
internal val PaperWhite = Color(0xFFFFF8EC)
internal val CreamDeep = Color(0xFFFFEFD6)
internal val WarmBorder = Color(0xFFE9DCC0)
internal val MutedInk = Color(0xFF5A6577)

/** "BLACK LABS TECH" pill, drawn for the cream backdrop. */
@Composable
internal fun BlackLabsPill(u: Float, modifier: Modifier = Modifier) {
    Row(
        modifier
            .shadow((4f * u).dp, RoundedCornerShape(50), clip = false)
            .clip(RoundedCornerShape(50))
            .background(Color.White.copy(alpha = 0.92f))
            .border(1.dp, WarmBorder, RoundedCornerShape(50))
            .padding(horizontal = (30f * u).dp, vertical = (12f * u).dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size((11f * u).dp).clip(CircleShape)
                .background(Brush.linearGradient(listOf(TealBright, BadgeOrange)))
        )
        Spacer(Modifier.width((12f * u).dp))
        Text(
            "BLACK LABS TECH", color = InkNavy, fontSize = (25f * u).sp,
            fontWeight = FontWeight.Bold, letterSpacing = (3f * u).sp, maxLines = 1
        )
    }
}
