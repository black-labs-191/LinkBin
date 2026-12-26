package com.blacklabs.linkbin.ui.account

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.blacklabs.linkbin.ui.splash.HERO_H
import com.blacklabs.linkbin.ui.splash.PaperWhite
import com.blacklabs.linkbin.ui.splash.SCENE_W
import com.blacklabs.linkbin.ui.splash.drawHeroArt
import com.blacklabs.linkbin.ui.splash.inScene

/**
 * Login hero: the same cosmic first-screen artwork (sky, planets, rocket,
 * floating file icons on ropes, giant teal-and-gold chain link and the
 * LinkBin basket), drawn as vectors and gently animated so the login screen
 * speaks the same visual language as the opening screen.
 */
@Composable
fun LinkBinHero(modifier: Modifier = Modifier, animated: Boolean = true) {
    var t by remember { mutableFloatStateOf(1.6f) }
    LaunchedEffect(animated) {
        if (!animated) return@LaunchedEffect
        val start = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            t = 1.6f + ((now - start) / 1_000_000_000f) % 3600f
        }
    }
    Canvas(modifier.aspectRatio(SCENE_W / HERO_H)) {
        inScene(SCENE_W, HERO_H, cover = false) {
            drawHeroArt(t, gather = 0.25f)
        }
        // melt the bottom edge into the page below
        drawRect(
            Brush.verticalGradient(
                0.82f to Color.Transparent, 1f to PaperWhite,
                startY = 0f, endY = size.height
            ),
            Offset.Zero, size
        )
    }
}
