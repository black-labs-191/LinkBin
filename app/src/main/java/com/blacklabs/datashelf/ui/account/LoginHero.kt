package com.blacklabs.datashelf.ui.account

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.blacklabs.datashelf.R

private const val IW = 756f

private class Piece(val res: Int, val x: Float, val y: Float, val w: Float, val h: Float) {
    val cx get() = x + w / 2f
    val cy get() = y + h / 2f
}

private class Flyer(val piece: Piece, val rope: Color, val order: Int, val phase: Float)

private val FLYERS = listOf(
    Flyer(Piece(R.drawable.spl_excel, 172f, 305f, 79f, 83f), Color(0xFF5CF2C0), 0, 0.0f),
    Flyer(Piece(R.drawable.spl_word, 403f, 276f, 78f, 83f), Color(0xFF8AD8FF), 1, 1.3f),
    Flyer(Piece(R.drawable.spl_pdf, 279f, 324f, 85f, 98f), Color(0xFFFFAE5C), 2, 2.1f),
    Flyer(Piece(R.drawable.spl_apk, 523f, 311f, 96f, 92f), Color(0xFFFFD866), 3, 0.7f),
    Flyer(Piece(R.drawable.spl_image, 122f, 413f, 93f, 93f), Color(0xFFFF9CC4), 4, 2.8f),
    Flyer(Piece(R.drawable.spl_music, 552f, 435f, 83f, 83f), Color(0xFFCBA6FF), 5, 1.9f)
)

private val ROCKET = Piece(R.drawable.spl_rocket, 623f, 225f, 82f, 87f)
private val CLOUD = Piece(R.drawable.spl_cloud, 47f, 234f, 112f, 111f)
private val MOON = Piece(R.drawable.spl_moon, 517f, 223f, 53f, 56f)
private val SATURN = Piece(R.drawable.spl_saturn, 28f, 400f, 81f, 47f)
private val PLANET_B = Piece(R.drawable.spl_planet_b, 61f, 536f, 38f, 39f)
private val PLANET_O = Piece(R.drawable.spl_planet_o, 668f, 447f, 44f, 44f)

/** Where the ropes meet the basket, and the front rim the files drop behind. */
private val MOUTH = Offset(378f, 598f)
// The original poster has a basket baked into the sky. Keep its stars and footer,
// and render the logo separately so the opening and sign-in art stay in sync.
private val LOGO = Piece(R.drawable.linkbin_logo, 153f, 390f, 450f, 450f)

private fun DrawScope.drawBrandSky(logo: ImageBitmap) {
    drawRect(
        Brush.verticalGradient(
            0f to Color.Transparent, 0.24f to Color(0xFF314B71),
            0.48f to Color(0xFF6EAFBB), 0.86f to Color(0xFFF9F8F3),
            0.97f to Color(0xFFF9F8F3), 1f to Color.Transparent,
            startY = 230f, endY = 870f
        ), Offset(0f, 230f), Size(IW, 640f)
    )
    val center = Offset(MOUTH.x, MOUTH.y)
    drawCircle(Brush.radialGradient(listOf(Color.White, Color.Transparent), center, 320f), 320f, center)
    piece(logo, LOGO)
}

@Composable
fun LinkBinHero(modifier: Modifier = Modifier) {
    val base = ImageBitmap.imageResource(R.drawable.splash_base)
    val logo = ImageBitmap.imageResource(LOGO.res)
    val flyers = FLYERS.map { ImageBitmap.imageResource(it.piece.res) }
    val sky = listOf(CLOUD, ROCKET, MOON, SATURN, PLANET_B, PLANET_O)
    val sprites = sky.map { ImageBitmap.imageResource(it.res) }
    Canvas(modifier.aspectRatio(IW / 670f)) {
        val scale = size.width / IW
        withTransform({
            scale(scale, scale, Offset.Zero)
            translate(0f, -182f)
        }) {
            drawImage(base)
            drawBrandSky(logo)
            sky.forEachIndexed { i, item -> piece(sprites[i], item) }
            FLYERS.forEachIndexed { i, f -> piece(flyers[i], f.piece) }
        }
    }
}

private fun DrawScope.piece(img: ImageBitmap, p: Piece, dx: Float = 0f, dy: Float = 0f, rot: Float = 0f, sc: Float = 1f, alpha: Float = 1f) {
    withTransform({
        translate(p.x + dx, p.y + dy)
        rotate(rot, Offset(p.w / 2f, p.h / 2f))
        scale(sc, sc, Offset(p.w / 2f, p.h / 2f))
    }) {
        drawImage(img, dstOffset = IntOffset.Zero, dstSize = IntSize(p.w.toInt(), p.h.toInt()), alpha = alpha.coerceIn(0f, 1f))
    }
}
