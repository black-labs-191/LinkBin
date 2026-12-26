package com.blacklabs.linkbin.ui.splash

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform

/**
 * Layout math for the LinkBin first-screen artwork.
 *
 * The hero scene (soft halo, dashed rings and floating feature tiles around
 * the basket artwork) is drawn as vectors in one fixed design space of
 * [SCENE_W] x [HERO_H] units and then fitted into whatever box it is given,
 * so it stays crisp at every resolution and on every screen shape. The first
 * screen, the login hero and the tour all reuse the same space.
 */
internal const val SCENE_W = 864f
internal const val SCENE_H = 1536f

/** Height of the sky + basket part of the scene (used by the login hero). */
internal const val HERO_H = 800f

/** How the design space maps into a concrete canvas. */
internal data class SceneFit(val scale: Float, val dx: Float, val dy: Float)

/**
 * Fits a [sceneW] x [sceneH] slice of the design space into a [w] x [h]
 * canvas. With [cover] the slice fills the canvas and the overflow is
 * cropped symmetrically; otherwise the whole slice is visible (letterboxed).
 */
internal fun sceneFit(w: Float, h: Float, sceneW: Float, sceneH: Float, cover: Boolean): SceneFit {
    if (w <= 0f || h <= 0f) return SceneFit(1f, 0f, 0f)
    val sx = w / sceneW
    val sy = h / sceneH
    val scale = if (cover) maxOf(sx, sy) else minOf(sx, sy)
    return SceneFit(scale, (w - sceneW * scale) / 2f, (h - sceneH * scale) / 2f)
}

/** Runs [content] inside the design space, fitted to this canvas. */
internal fun DrawScope.inScene(sceneW: Float, sceneH: Float, cover: Boolean, content: DrawScope.() -> Unit) {
    val fit = sceneFit(size.width, size.height, sceneW, sceneH, cover)
    withTransform({
        translate(fit.dx, fit.dy)
        scale(fit.scale, fit.scale, Offset.Zero)
    }) { content() }
}
