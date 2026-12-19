package com.blacklabs.datashelf.ui.splash

import android.graphics.Bitmap
import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.blacklabs.datashelf.R
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * The opening screen is the LinkBin artwork itself (splash_base + the pieces cut out of it), so
 * it looks exactly like the picture. On top of it everything moves: the waves flow, the pulse
 * line runs, stars twinkle, clouds, planets and the rocket float, energy runs down the ropes,
 * and at the end every file is pulled into the basket before LinkBin opens.
 *
 * All coordinates below are pixels of splash_base (756 x 1640).
 */
private const val IW = 756f
private const val IH = 1640f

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
private const val RIM_Y = 652f

/** Everything below this line is the wave area that flows. */
private const val BAND_TOP = 1290
private val PILL_PROTECT = floatArrayOf(250f, 1430f, 505f, 1490f)
private val PULSE_PROTECT = floatArrayOf(196f, 1312f, 566f, 1416f)
private val GATHER_PILL = floatArrayOf(76f, 1156f, 688f, 1292f)

private val PULSE_KEYS = listOf(
    210f to 1367.7f, 286.7f to 1369.3f, 301.7f to 1360f, 321.7f to 1380f, 340f to 1347.7f,
    358.3f to 1395.3f, 378.3f to 1324.3f, 396.7f to 1406f, 416.7f to 1342.7f, 435f to 1384.3f,
    453.3f to 1359.3f, 471.7f to 1371f, 490f to 1367.7f, 553.3f to 1367.7f
)

private val TWINKLES = listOf(
    Triple(427f, 228f, 1.0f), Triple(607f, 226f, 1.0f), Triple(363f, 299f, 0.9f), Triple(43f, 369f, 0.9f),
    Triple(52f, 501f, 0.8f), Triple(650f, 529f, 0.8f), Triple(649f, 202f, 0.6f), Triple(76f, 218f, 0.6f),
    Triple(720f, 284f, 0.6f), Triple(395f, 265f, 0.5f), Triple(510f, 330f, 0.5f), Triple(220f, 266f, 0.45f),
    Triple(32f, 259f, 0.45f), Triple(475f, 257f, 0.4f), Triple(334f, 209f, 0.4f), Triple(141f, 355f, 0.45f),
    Triple(717f, 355f, 0.45f), Triple(663f, 371f, 0.4f), Triple(109f, 375f, 0.4f), Triple(89f, 472f, 0.45f),
    Triple(732f, 442f, 0.45f), Triple(222f, 406f, 0.4f), Triple(105f, 501f, 0.5f), Triple(165f, 564f, 0.45f),
    Triple(300f, 120f, 0.5f), Triple(520f, 90f, 0.5f), Triple(120f, 60f, 0.45f), Triple(690f, 130f, 0.5f)
)

private fun smooth(e0: Float, e1: Float, x: Float): Float {
    val t = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

private fun cubic(a: Offset, b: Offset, c: Offset, d: Offset, t: Float): Offset {
    val u = 1f - t
    return Offset(
        u * u * u * a.x + 3f * u * u * t * b.x + 3f * u * t * t * c.x + t * t * t * d.x,
        u * u * u * a.y + 3f * u * u * t * b.y + 3f * u * t * t * c.y + t * t * t * d.y
    )
}

/** Catmull-Rom through the key points, sampled densely, with running length. */
private class Curve(keys: List<Pair<Float, Float>>) {
    val pts = ArrayList<Offset>()
    val len = ArrayList<Float>()
    init {
        val k = keys.map { Offset(it.first, it.second) }
        for (i in 0 until k.size - 1) {
            val p0 = k[maxOf(i - 1, 0)]; val p1 = k[i]; val p2 = k[i + 1]; val p3 = k[minOf(i + 2, k.size - 1)]
            for (s in 0 until 10) {
                val t = s / 10f
                val t2 = t * t; val t3 = t2 * t
                val x = 0.5f * ((2 * p1.x) + (-p0.x + p2.x) * t + (2 * p0.x - 5 * p1.x + 4 * p2.x - p3.x) * t2 + (-p0.x + 3 * p1.x - 3 * p2.x + p3.x) * t3)
                val y = 0.5f * ((2 * p1.y) + (-p0.y + p2.y) * t + (2 * p0.y - 5 * p1.y + 4 * p2.y - p3.y) * t2 + (-p0.y + 3 * p1.y - 3 * p2.y + p3.y) * t3)
                pts.add(Offset(x, y))
            }
        }
        pts.add(k.last())
        var acc = 0f
        len.add(0f)
        for (i in 1 until pts.size) { acc += (pts[i] - pts[i - 1]).getDistance(); len.add(acc) }
    }
    val total get() = len.last()
}

private val PULSE = Curve(PULSE_KEYS)

private fun pulseColor(x: Float): Color {
    val u = ((x - 210f) / 345f).coerceIn(0f, 1f)
    return when {
        u < 0.5f -> lerpColor(Color(0xFFFF7A3D), Color(0xFFFFC857), u / 0.5f)
        else -> lerpColor(Color(0xFFFFC857), Color(0xFF5EE6D6), (u - 0.5f) / 0.5f)
    }
}

private fun lerpColor(a: Color, b: Color, t: Float) = Color(
    a.red + (b.red - a.red) * t, a.green + (b.green - a.green) * t, a.blue + (b.blue - a.blue) * t, 1f
)

/**
 * @param seconds how long the opening animation runs (7 by default, set in Settings).
 * @param tapToSkip lets a tap jump straight into the app.
 */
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

@Composable
fun SplashScreen(seconds: Float = 7f, tapToSkip: Boolean = true, onFinished: () -> Unit) {
    val total = seconds.coerceIn(2f, 20f)
    var clockT by remember { mutableFloatStateOf(0f) }
    var done by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        // Real time, so the opening always lasts the chosen seconds even when the phone's
        // animation speed is changed in developer options.
        val start = withFrameNanos { it }
        while (clockT < total) {
            val now = withFrameNanos { it }
            clockT = ((now - start) / 1_000_000_000f).coerceAtMost(total)
        }
        if (!done) { done = true; onFinished() }
    }
    val base = ImageBitmap.imageResource(R.drawable.splash_base)
    val flyers = FLYERS.map { ImageBitmap.imageResource(it.piece.res) }
    val logo = ImageBitmap.imageResource(LOGO.res)
    val rocket = ImageBitmap.imageResource(ROCKET.res)
    val cloud = ImageBitmap.imageResource(CLOUD.res)
    val moon = ImageBitmap.imageResource(MOON.res)
    val saturn = ImageBitmap.imageResource(SATURN.res)
    val planetB = ImageBitmap.imageResource(PLANET_B.res)
    val planetO = ImageBitmap.imageResource(PLANET_O.res)
    val band = remember(base) {
        val b = base.asAndroidBitmap()
        Bitmap.createBitmap(b, 0, BAND_TOP, b.width, b.height - BAND_TOP)
    }
    val meshPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG) }
    val mesh = remember { FloatArray((MESH_W + 1) * (MESH_H + 1) * 2) }

    val t = clockT
    val fadeIn = (t / 0.25f).coerceIn(0f, 1f)

    Box(
        Modifier.fillMaxSize().background(Color(0xFFF6F3EC))
            .pointerInput(tapToSkip) {
                if (tapToSkip) detectTapGestures(onTap = { if (!done && clockT > 0.6f) { done = true; onFinished() } })
            }
    ) {
        Canvas(Modifier.fillMaxSize().graphicsLayer { alpha = fadeIn }) {
            val s = max(size.width / IW, size.height / IH)
            val ox = (size.width - IW * s) / 2f
            val oy = (size.height - IH * s) / 2f
            withTransform({
                translate(ox, oy)
                scale(s, s, Offset.Zero)
            }) {
                drawImage(base)
                drawBrandSky(logo)
                drawWaves(band, mesh, meshPaint, t)
                drawSky(t, cloud, rocket, moon, saturn, planetB, planetO)
                drawRopesAndFiles(t, total, flyers)
                drawPulse(t)
                // Match the small badge at the end of the progress strip.
                drawCircle(Color(0xFFFFA040), 77f, Offset(592f, 1210f))
                drawCircle(Color(0xFFFFF8E9), 73f, Offset(592f, 1210f))
                drawImage(logo, dstOffset = IntOffset(535, 1153), dstSize = IntSize(114, 114))
                drawGatherPill(t, total)
                drawFinale(t, total)
            }
        }
    }
}

private const val MESH_W = 36
private const val MESH_H = 14

/** The wave area is drawn again through a bending mesh so the real waves of the picture flow. */
private fun DrawScope.drawWaves(band: Bitmap, verts: FloatArray, paint: Paint, t: Float) {
    val bw = band.width.toFloat()
    val bh = band.height.toFloat()
    var k = 0
    for (j in 0..MESH_H) {
        val y0 = BAND_TOP + bh * j / MESH_H
        for (i in 0..MESH_W) {
            val x0 = bw * i / MESH_W
            var w = smooth(0f, 70f, y0 - BAND_TOP)
            w *= 1f - protect(x0, y0, PILL_PROTECT, 46f)
            w *= 1f - protect(x0, y0, PULSE_PROTECT, 40f)
            val dy = (7.5f * sin(x0 * 0.012f - t * 1.6f + y0 * 0.010f) + 3.5f * sin(x0 * 0.027f + t * 1.1f)) * w
            val dx = (5f * sin(y0 * 0.02f + t * 1.3f)) * w
            verts[k++] = x0 + dx
            verts[k++] = y0 + dy
        }
    }
    drawIntoCanvas { c -> c.nativeCanvas.drawBitmapMesh(band, MESH_W, MESH_H, verts, 0, null, 0, paint) }
}

/** 1 inside the rectangle, fading to 0 at `feather` pixels outside it. */
private fun protect(x: Float, y: Float, r: FloatArray, feather: Float): Float {
    val dx = maxOf(r[0] - x, 0f, x - r[2])
    val dy = maxOf(r[1] - y, 0f, y - r[3])
    val d = sqrt(dx * dx + dy * dy)
    return 1f - smooth(0f, feather, d)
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

private fun DrawScope.glint(x: Float, y: Float, r: Float, a: Float, color: Color = Color.White) {
    if (a <= 0.01f) return
    drawCircle(Brush.radialGradient(listOf(color.copy(alpha = (0.55f * a).coerceIn(0f, 1f)), Color.Transparent), Offset(x, y), r * 2.2f), r * 2.2f, Offset(x, y), blendMode = BlendMode.Plus)
    drawLine(color.copy(alpha = (a).coerceIn(0f, 1f)), Offset(x - r * 1.8f, y), Offset(x + r * 1.8f, y), r * 0.28f, StrokeCap.Round, blendMode = BlendMode.Plus)
    drawLine(color.copy(alpha = (a).coerceIn(0f, 1f)), Offset(x, y - r * 1.8f), Offset(x, y + r * 1.8f), r * 0.28f, StrokeCap.Round, blendMode = BlendMode.Plus)
    drawCircle(color.copy(alpha = (a).coerceIn(0f, 1f)), r * 0.35f, Offset(x, y))
}

private fun DrawScope.softCloud(cx: Float, cy: Float, s: Float, a: Float) {
    val c = Color.White.copy(alpha = (a).coerceIn(0f, 1f))
    drawRoundRect(c, Offset(cx - s * 1.1f, cy), Size(s * 2.2f, s * 0.7f), CornerRadius(s * 0.35f))
    drawCircle(c, s * 0.62f, Offset(cx - s * 0.45f, cy + s * 0.05f))
    drawCircle(c, s * 0.8f, Offset(cx + s * 0.12f, cy - s * 0.12f))
    drawCircle(c, s * 0.55f, Offset(cx + s * 0.7f, cy + s * 0.08f))
}

private fun DrawScope.drawSky(
    t: Float, cloud: ImageBitmap, rocket: ImageBitmap, moon: ImageBitmap,
    saturn: ImageBitmap, planetB: ImageBitmap, planetO: ImageBitmap
) {
    // extra soft clouds drifting through the top of the sky
    val span = IW + 360f
    softCloud(-180f + ((t * 22f + 120f) % span), 110f, 46f, 0.16f)
    softCloud(-180f + ((t * 14f + 620f) % span), 175f, 34f, 0.12f)
    softCloud(-180f + ((t * 30f + 380f) % span), 60f, 28f, 0.10f)

    // twinkling stars on top of the painted ones
    TWINKLES.forEachIndexed { i, (x, y, big) ->
        val tw = sin(t * (1.6f + (i % 5) * 0.35f) + i * 1.7f)
        val a = (tw * tw * tw).coerceAtLeast(0f) * big
        glint(x, y, 5f + 6f * big, a, if (i % 4 == 0) Color(0xFFFFE6A0) else Color.White)
    }

    // comet every few seconds
    val cyc = (t % 3.6f) / 1.3f
    if (cyc in 0f..1f) {
        val hx = -40f + 560f * cyc
        val hy = 150f + 120f * cyc
        val tail = Offset(hx - 120f, hy - 28f)
        drawLine(
            Brush.linearGradient(listOf(Color.White.copy(alpha = (0.9f).coerceIn(0f, 1f)), Color.Transparent), start = Offset(hx, hy), end = tail),
            Offset(hx, hy), tail, 4f, StrokeCap.Round, blendMode = BlendMode.Plus
        )
        glint(hx, hy, 6f, 1f - abs(cyc - 0.5f))
    }

    // floating pieces of the picture
    piece(cloud, CLOUD, dx = 6f * sin(t * 0.55f), dy = 3f * sin(t * 0.9f))
    piece(moon, MOON, dy = 2f * sin(t * 0.8f), rot = 6f * sin(t * 0.7f))
    piece(saturn, SATURN, dy = 3.5f * sin(t * 1.1f + 0.4f), rot = 3f * sin(t * 0.6f))
    piece(planetB, PLANET_B, dy = 3f * sin(t * 1.3f + 1.4f))
    piece(planetO, PLANET_O, dy = 3f * sin(t * 1.2f + 2.2f), rot = 8f * sin(t * 0.5f))

    // rocket: gentle flight plus a flickering flame
    val rdx = 3f * sin(t * 2.0f)
    val rdy = -4f * sin(t * 2.0f + 0.5f)
    val flame = Offset(ROCKET.x + 14f + rdx, ROCKET.y + ROCKET.h - 12f + rdy)
    val fl = 0.75f + 0.25f * sin(t * 23f) * sin(t * 7f)
    drawCircle(
        Brush.radialGradient(listOf(Color(0xFFFFE08A).copy(alpha = (0.85f * fl).coerceIn(0f, 1f)), Color(0xFFFF7A2E).copy(alpha = (0.35f * fl).coerceIn(0f, 1f)), Color.Transparent), flame, 30f * fl),
        30f * fl, flame, blendMode = BlendMode.Plus
    )
    piece(rocket, ROCKET, dx = rdx, dy = rdy)

    // bubbles rising
    for (i in 0 until 9) {
        val bx = 40f + ((i * 0.37f + 0.11f) % 1f) * (IW - 80f) + 10f * sin(t * 1.3f + i)
        val by = 720f - ((t * 26f + i * 61f) % 560f)
        val r = 7f + (i % 3) * 4f
        val a = smooth(160f, 260f, by) * (1f - smooth(640f, 720f, by))
        drawCircle(Color.White.copy(alpha = (0.10f * a).coerceIn(0f, 1f)), r, Offset(bx, by))
        drawCircle(Color.White.copy(alpha = (0.55f * a).coerceIn(0f, 1f)), r, Offset(bx, by), style = Stroke(1.4f))
        drawCircle(Color.White.copy(alpha = (0.8f * a).coerceIn(0f, 1f)), r * 0.22f, Offset(bx - r * 0.38f, by - r * 0.38f))
    }
}

private class FlyState(val pos: Offset, val scale: Float, val rot: Float, val k: Float)

private fun flyState(f: Flyer, t: Float, total: Float): FlyState {
    val p = f.piece
    val bob = 4.5f * sin(t * 1.6f + f.phase)
    val start = Offset(p.cx, p.cy + bob)
    val begin = total * (0.55f + 0.05f * f.order)
    val travel = total * 0.12f
    val k = ((t - begin) / travel).coerceIn(0f, 1f)
    if (k <= 0f) return FlyState(start, 1f, 3f * sin(t * 1.2f + f.phase), 0f)
    val e = k * k * (3f - 2f * k)
    val end = Offset(MOUTH.x, MOUTH.y + 110f)
    val c1 = Offset(start.x, start.y - 60f)
    val c2 = Offset(MOUTH.x + (start.x - MOUTH.x) * 0.25f, MOUTH.y - 170f)
    val pos = cubic(start, c1, c2, end, e)
    return FlyState(pos, 1f - 0.55f * e, (if (start.x < MOUTH.x) 1f else -1f) * 200f * e, k)
}

private fun ropePath(from: Offset, color: Color): Pair<Path, List<Offset>> {
    val c1 = Offset(from.x, from.y + 90f)
    val c2 = Offset(MOUTH.x + (from.x - MOUTH.x) * 0.35f, MOUTH.y - 100f)
    val path = Path()
    val pts = ArrayList<Offset>()
    for (s in 0..24) {
        val p = cubic(from, c1, c2, MOUTH, s / 24f)
        pts.add(p)
        if (s == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
    }
    return path to pts
}

private fun DrawScope.drawRopesAndFiles(t: Float, total: Float, imgs: List<ImageBitmap>) {
    val ropeIn = smooth(0.2f, 1.2f, t)
    // ropes first so the files sit on top
    FLYERS.forEach { f ->
        val st = flyState(f, t, total)
        if (st.k >= 0.62f) return@forEach
        val from = Offset(st.pos.x, st.pos.y + f.piece.h * 0.42f * st.scale)
        val (path, pts) = ropePath(from, f.rope)
        val a = ropeIn * (1f - smooth(0.35f, 0.62f, st.k))
        drawPath(path, f.rope.copy(alpha = (0.16f * a).coerceIn(0f, 1f)), style = Stroke(12f, cap = StrokeCap.Round))
        drawPath(path, f.rope.copy(alpha = (0.38f * a).coerceIn(0f, 1f)), style = Stroke(5f, cap = StrokeCap.Round))
        drawPath(path, Color.White.copy(alpha = (0.75f * a).coerceIn(0f, 1f)), style = Stroke(1.6f, cap = StrokeCap.Round), blendMode = BlendMode.Plus)
        // energy beads running down into the basket
        for (b in 0 until 3) {
            val u = ((t * 0.42f + f.phase * 0.21f + b / 3f) % 1f)
            val p = pts[(u * (pts.size - 1)).toInt().coerceIn(0, pts.size - 1)]
            glint(p.x, p.y, 4.2f, a * (0.6f + 0.4f * sin(u * PI.toFloat())), f.rope)
        }
    }
    // the files, clipped at the front rim so they drop inside the basket
    clipRect(0f, 0f, IW, RIM_Y) {
        FLYERS.forEachIndexed { i, f ->
            val st = flyState(f, t, total)
            if (st.k >= 1f) return@forEachIndexed
            val p = f.piece
            val appear = 1f
            piece(
                imgs[i], p,
                dx = st.pos.x - p.cx, dy = st.pos.y - p.cy,
                rot = st.rot, sc = st.scale, alpha = appear
            )
            if (st.k > 0f && st.k < 0.9f) {
                // motion trail while flying
                glint(st.pos.x, st.pos.y, 10f * st.scale, 0.35f * (1f - st.k), f.rope)
            }
        }
    }
    // sparkle bursts where each file lands
    FLYERS.forEach { f ->
        val begin = total * (0.55f + 0.05f * f.order)
        val land = begin + total * 0.12f * 0.72f
        val u = (t - land) / 0.55f
        if (u in 0f..1f) {
            val c = Offset(MOUTH.x, MOUTH.y + 38f)
            drawCircle(
                Brush.radialGradient(listOf(f.rope.copy(alpha = (0.7f * (1f - u)).coerceIn(0f, 1f)), Color.Transparent), c, 120f * (0.4f + u)),
                120f * (0.4f + u), c, blendMode = BlendMode.Plus
            )
            for (j in 0 until 10) {
                val ang = j * (2f * PI.toFloat() / 10f) + f.phase
                val d = 26f + 90f * u
                glint(c.x + kotlin.math.cos(ang) * d * 1.3f, c.y + sin(ang) * d * 0.7f - 30f * u, 5f * (1f - u) + 1f, 1f - u, f.rope)
            }
        }
    }
}

private fun DrawScope.drawPulse(t: Float) {
    // a bright head runs along the painted heartbeat line, leaving a glowing trail
    val cycle = 1.9f
    val u = (t % cycle) / 1.45f
    if (u > 1.15f) return
    val head = u * PULSE.total
    val trail = 170f
    val pts = PULSE.pts
    val len = PULSE.len
    for (i in 1 until pts.size) {
        val d = len[i]
        if (d > head || d < head - trail) continue
        val f = 1f - (head - d) / trail
        val c = pulseColor(pts[i].x)
        drawLine(c.copy(alpha = (0.55f * f).coerceIn(0f, 1f)), pts[i - 1], pts[i], 4.5f + 4f * f, StrokeCap.Round, blendMode = BlendMode.Plus)
        drawLine(Color.White.copy(alpha = (0.5f * f * f).coerceIn(0f, 1f)), pts[i - 1], pts[i], 1.6f, StrokeCap.Round, blendMode = BlendMode.Plus)
    }
    if (u <= 1f) {
        var idx = 0
        while (idx < len.size - 1 && len[idx] < head) idx++
        val p = pts[idx]
        val c = pulseColor(p.x)
        drawCircle(Brush.radialGradient(listOf(c.copy(alpha = (0.9f).coerceIn(0f, 1f)), Color.Transparent), p, 26f), 26f, p, blendMode = BlendMode.Plus)
        drawCircle(Color.White, 3.2f, p)
    }
}

private fun DrawScope.drawGatherPill(t: Float, total: Float) {
    val (l, tp, r, b) = GATHER_PILL.let { listOf(it[0], it[1], it[2], it[3]) }
    val rad = (b - tp) / 2f
    val pill = Path().apply {
        addRoundRect(androidx.compose.ui.geometry.RoundRect(l, tp, r, b, CornerRadius(rad, rad)))
    }
    clipPath(pill) {
        // light sweep
        val sweep = ((t % 2.6f) / 2.6f) * (r - l + 300f) + l - 150f
        drawRect(
            Brush.linearGradient(
                listOf(Color.Transparent, Color.White.copy(alpha = (0.16f).coerceIn(0f, 1f)), Color.Transparent),
                start = Offset(sweep - 90f, tp), end = Offset(sweep + 90f, b)
            ),
            topLeft = Offset(l, tp), size = Size(r - l, b - tp), blendMode = BlendMode.Plus
        )
        // progress line along the bottom of the pill
        val prog = (t / total).coerceIn(0f, 1f)
        val y = b - 14f
        val x0 = l + rad * 0.9f
        val x1 = r - rad * 0.9f
        drawRoundRect(Color.White.copy(alpha = (0.14f).coerceIn(0f, 1f)), Offset(x0, y - 2f), Size(x1 - x0, 4f), CornerRadius(2f))
        drawRoundRect(
            Brush.horizontalGradient(listOf(Color(0xFF3FD8C4), Color(0xFFFFC857), Color(0xFFFF8A3D)), x0, x1),
            Offset(x0, y - 2f), Size((x1 - x0) * prog, 4f), CornerRadius(2f)
        )
        glint(x0 + (x1 - x0) * prog, y, 4f, 0.9f, Color(0xFFFFE6A0))
    }
}

private fun DrawScope.drawFinale(t: Float, total: Float) {
    val last = total * (0.55f + 0.05f * 5) + total * 0.12f * 0.72f
    val u = (t - last) / (total - last).coerceAtLeast(0.3f)
    if (u <= 0f) return
    val c = Offset(MOUTH.x, MOUTH.y + 40f)
    val a = sin(u.coerceIn(0f, 1f) * PI.toFloat()).coerceIn(0f, 1f)
    drawCircle(
        Brush.radialGradient(listOf(Color(0xFFFFE6A0).copy(alpha = (0.75f * a).coerceIn(0f, 1f)), Color(0xFFFF8A3D).copy(alpha = (0.25f * a).coerceIn(0f, 1f)), Color.Transparent), c, 300f),
        300f, c, blendMode = BlendMode.Plus
    )
    drawCircle(Color.White.copy(alpha = (0.5f * (1f - u).coerceIn(0f, 1f)).coerceIn(0f, 1f)), 60f + 260f * u, c, style = Stroke(4f * (1f - u).coerceIn(0f, 1f) + 0.5f))
}
