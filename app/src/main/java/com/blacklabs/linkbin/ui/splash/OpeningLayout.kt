package com.blacklabs.linkbin.ui.splash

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
