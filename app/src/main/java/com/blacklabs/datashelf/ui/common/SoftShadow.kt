package com.blacklabs.datashelf.ui.common

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * A soft shadow drawn only OUTSIDE the shape.
 *
 * Android's normal elevation shadow shows through see-through (glass) cards as a lighter
 * square inside the card. This one never paints under the card, so glass stays clean.
 */
fun Modifier.softShadow(
    shape: Shape,
    elevation: Dp = 8.dp,
    color: Color = Color.Black,
    alpha: Float = 0.10f,
    offsetY: Dp = 3.dp
): Modifier = this.drawBehind {
    if (alpha <= 0f || elevation.value <= 0f) return@drawBehind
    val outline = shape.createOutline(size, layoutDirection, this)
    val path = Path().apply { addOutline(outline) }
    val spread = elevation.toPx()
    val dy = offsetY.toPx()
    val steps = 7
    val each = (alpha / steps).coerceIn(0f, 1f)
    clipPath(path, ClipOp.Difference) {
        translate(0f, dy) {
            for (i in 1..steps) {
                drawPath(path, color.copy(alpha = each), style = Stroke(width = spread * 2f * i / steps, join = StrokeJoin.Round))
            }
        }
    }
}
