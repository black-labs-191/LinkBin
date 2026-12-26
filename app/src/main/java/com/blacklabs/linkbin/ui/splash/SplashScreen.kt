package com.blacklabs.linkbin.ui.splash

import android.graphics.Bitmap
import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.blacklabs.linkbin.R
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

// Artwork coordinates. Keep the same five-second timeline at every playback speed.
private const val IW = 864f
private const val IH = 1536f
private const val TIMELINE = 5f

private class Piece(val res: Int, val x: Float, val y: Float, val w: Float, val h: Float) {
    val cx get() = x + w / 2f
    val cy get() = y + h / 2f
}

private class Flyer(val piece: Piece, val rope: Color, val order: Int, val phase: Float)

private val FLYERS = listOf(
    Flyer(Piece(R.drawable.opening_spl_image, 138f, 270f, 110f, 110f), Color(0xFFFFBD64), 4, 2.8f),
    Flyer(Piece(R.drawable.opening_spl_chat, 189f, 152f, 105f, 85f), Color(0xFF5CF2C0), 0, 0f),
    Flyer(Piece(R.drawable.opening_spl_pdf, 315f, 165f, 105f, 121f), Color(0xFFFFAE5C), 2, 2.1f),
    Flyer(Piece(R.drawable.opening_spl_word, 458f, 112f, 95f, 102f), Color(0xFF8AD8FF), 1, 1.3f),
    Flyer(Piece(R.drawable.opening_spl_web, 599f, 150f, 108f, 109f), Color(0xFF70F8DF), 3, .7f),
    Flyer(Piece(R.drawable.opening_spl_lock, 625f, 296f, 102f, 103f), Color(0xFFFFD866), 5, 1.9f)
)
private val ROCKET = Piece(R.drawable.opening_spl_rocket,314f,42f,94f,95f)
private val CLOUD = Piece(R.drawable.opening_spl_cloud,50f,75f,132f,84f)
private val RIGHT = Piece(R.drawable.opening_spl_right,690f,70f,120f,76f)
private val MOON = Piece(R.drawable.opening_spl_moon,584f,49f,75f,74f)
private val SATURN = Piece(R.drawable.opening_spl_saturn,29f,253f,100f,62f)
private val PLANET_B = Piece(R.drawable.opening_spl_planet_b,64f,407f,52f,52f)
private val PLANET_O = Piece(R.drawable.opening_spl_planet_o,758f,304f,58f,58f)
private const val BAND_TOP = 1307
private val PILL_PROTECT = floatArrayOf(292f,1437f,572f,1500f)
private val PULSE_PROTECT = floatArrayOf(232f,1316f,631f,1427f)
private val GATHER_PILL = floatArrayOf(87f,1163f,778f,1304f)
private val PULSE_KEYS = listOf(
    241f to 1374f, 304f to 1374f, 326f to 1375f, 345f to 1365f, 368f to 1388f,
    388f to 1351f, 408f to 1404f, 431f to 1325f, 452f to 1418f, 475f to 1347f,
    495f to 1392f, 516f to 1365f, 536f to 1377f, 555f to 1374f, 618f to 1374f
)
private val TWINKLES = listOf(
    Triple(487f,62f,1f),Triple(694f,59f,1f),Triple(416f,142f,1f),Triple(51f,222f,.9f),
    Triple(59f,372f,.8f),Triple(746f,406f,.8f),Triple(97f,49f,.6f),Triple(279f,92f,.65f),
    Triple(826f,265f,.8f),Triple(782f,38f,.7f),Triple(152f,259f,.48f),Triple(751f,313f,.5f),
    Triple(54f,485f,.7f),Triple(708f,486f,.65f),Triple(613f,178f,.6f),Triple(380f,40f,.6f),
    Triple(598f,1194f,.72f),Triple(736f,1152f,.9f),Triple(154f,1194f,.65f),Triple(480f,1237f,.7f)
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
    val u = ((x - 241f) / 377f).coerceIn(0f, 1f)
    return when {
        u < 0.5f -> lerpColor(Color(0xFFFF7A3D), Color(0xFFFFC857), u / 0.5f)
        else -> lerpColor(Color(0xFFFFC857), Color(0xFF5EE6D6), (u - 0.5f) / 0.5f)
    }
}

private fun lerpColor(a: Color, b: Color, t: Float) = Color(
    a.red + (b.red - a.red) * t, a.green + (b.green - a.green) * t, a.blue + (b.blue - a.blue) * t, 1f
)

private fun DrawScope.artwork(image: ImageBitmap, alpha: Float = 1f) {
    drawImage(image, dstSize = IntSize(IW.toInt(), IH.toInt()), alpha = alpha,
        filterQuality = androidx.compose.ui.graphics.FilterQuality.High)
}

private inline fun DrawScope.openingFrame(content: DrawScope.(Boolean) -> Unit) {
    if (size.isEmpty()) return
    for (panel in openingLayout(size.width, size.height)) {
        clipRect(panel.left, panel.top, panel.right, panel.bottom) {
            withTransform({
                translate(panel.x, panel.y)
                scale(panel.sx, panel.sy, Offset.Zero)
            }) {
                // The basket logo is baked into the artwork; a gentle extra zoom of the
                // sky panel (seam sits in the blank paper below the basket) makes the
                // logo noticeably bigger while ropes, flyers and poster stay aligned.
                if (panel.sourceTop == 0f) {
                    withTransform({ scale(1.1f, 1.1f, Offset(432f, 685f)) }) { content(true) }
                } else content(false)
            }
        }
    }
}

/**
 * @param seconds how long the opening animation runs (4 by default, set in Settings).
 * @param tapToSkip lets a tap jump straight into the app.
 */
@Composable
fun SplashScreen(
    seconds: Float = 4f,
    tapToSkip: Boolean = true,
    poster: ImageBitmap = ImageBitmap.imageResource(R.drawable.opening_poster),
    onFinished: () -> Unit
) {
    val duration = seconds.coerceIn(2f, 20f)
    val total = TIMELINE
    var clockT by remember { mutableFloatStateOf(0f) }
    var done by remember { mutableStateOf(false) }
    LaunchedEffect(duration) {
        // Real time, so the opening always lasts the chosen seconds even when the phone's
        // animation speed is changed in developer options.
        val start = withFrameNanos { it }
        while (clockT < duration) {
            val now = withFrameNanos { it }
            clockT = ((now - start) / 1_000_000_000f).coerceAtMost(duration)
        }
        if (!done) { done = true; onFinished() }
    }
    val base = ImageBitmap.imageResource(R.drawable.opening_splash_base)
    val flyers = FLYERS.map { ImageBitmap.imageResource(it.piece.res) }
    val rocket = ImageBitmap.imageResource(ROCKET.res)
    val cloud = ImageBitmap.imageResource(CLOUD.res)
    val right = ImageBitmap.imageResource(RIGHT.res)
    val moon = ImageBitmap.imageResource(MOON.res)
    val saturn = ImageBitmap.imageResource(SATURN.res)
    val planetB = ImageBitmap.imageResource(PLANET_B.res)
    val planetO = ImageBitmap.imageResource(PLANET_O.res)
    val band = remember(base) {
        val b = base.asAndroidBitmap()
        Bitmap.createBitmap(b, 0, BAND_TOP, b.width, b.height - BAND_TOP)
    }
    val cords = remember { listOf(Cord(false),Cord(true)) }
    val lettering = remember { OpeningLettering() }
    val meshPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG) }
    val mesh = remember { FloatArray((MESH_W + 1) * (MESH_H + 1) * 2) }

    Box(
        Modifier.fillMaxSize().background(Color(0xFF12213D))
            .pointerInput(tapToSkip) {
                if (tapToSkip) detectTapGestures(onTap = { if (!done && clockT > 0.6f) { done = true; onFinished() } })
            }
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val t = total * (clockT / duration).coerceIn(0f,1f)
            openingFrame { sky ->
                fun label() {
                    if (!sky) drawIntoCanvas { lettering.draw(it.nativeCanvas) }
                }
                if (t <= .10f) {
                    artwork(poster)
                    label()
                    return@openingFrame
                }
                artwork(base)
                if (sky) {
                    drawSky(t, cloud, right, rocket, moon, saturn, planetB, planetO)
                    drawRopesAndFiles(t, flyers, base, cords)
                    drawFinale(t, total)
                } else {
                    drawWaves(band, mesh, meshPaint, t)
                    drawPulse(t)
                    drawGatherPill(t, total)
                }
                // Start on the supplied poster, then hand off to its moving layers.
                if (t < .42f) artwork(poster, alpha = 1f - smooth(.10f, .42f, t))
                label()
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
            var w = smooth(0f, 52f, y0 - BAND_TOP) * smooth(0f,32f,IH-y0) * smooth(0f,30f,minOf(x0,IW-x0))
            w *= 1f - protect(x0, y0, PILL_PROTECT, 46f)
            w *= 1f - protect(x0, y0, PULSE_PROTECT, 40f)
            val dy = (10f * sin(x0 * 0.012f - t * 2.1f + y0 * 0.010f) + 3.5f * sin(x0 * 0.027f + t * 1.1f)) * w
            val dx = 12f * sin(y0 * .024f + x0 * .009f - t * 1.85f) * w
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
        drawImage(img, filterQuality = androidx.compose.ui.graphics.FilterQuality.High, dstOffset = IntOffset.Zero, dstSize = IntSize(p.w.toInt(), p.h.toInt()), alpha = alpha.coerceIn(0f, 1f))
    }
}

private fun DrawScope.glint(x: Float, y: Float, r: Float, a: Float, color: Color = Color.White) {
    if (a <= 0.01f) return
    drawCircle(Brush.radialGradient(listOf(color.copy(alpha = (0.55f * a).coerceIn(0f, 1f)), Color.Transparent), Offset(x, y), r * 2.2f), r * 2.2f, Offset(x, y), blendMode = BlendMode.Plus)
    drawLine(color.copy(alpha = (a).coerceIn(0f, 1f)), Offset(x - r * 1.8f, y), Offset(x + r * 1.8f, y), r * 0.28f, StrokeCap.Round, blendMode = BlendMode.Plus)
    drawLine(color.copy(alpha = (a).coerceIn(0f, 1f)), Offset(x, y - r * 1.8f), Offset(x, y + r * 1.8f), r * 0.28f, StrokeCap.Round, blendMode = BlendMode.Plus)
    drawCircle(color.copy(alpha = (a).coerceIn(0f, 1f)), r * 0.35f, Offset(x, y))
}

private fun DrawScope.drawSky(
    t: Float, cloud: ImageBitmap, right: ImageBitmap, rocket: ImageBitmap, moon: ImageBitmap,
    saturn: ImageBitmap, planetB: ImageBitmap, planetO: ImageBitmap
) {
    // Faint distant stars drift more slowly than the clouds.
    for(i in 0 until 34) {
        val x=(i*193f + t*(1.5f+i%4))%IW
        val y=16f+(i*71%285)+2f*sin(.52f*t+i)
        glint(x,y,1.4f+i%3,.32f+.22f*sin(t*1.4f+i))
    }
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
        val hy = 18f + 116f * cyc
        val tail = Offset(hx - 120f, hy - 28f)
        drawLine(
            Brush.linearGradient(listOf(Color.White.copy(alpha = (0.9f).coerceIn(0f, 1f)), Color.Transparent), start = Offset(hx, hy), end = tail),
            Offset(hx, hy), tail, 4f, StrokeCap.Round, blendMode = BlendMode.Plus
        )
        glint(hx, hy, 6f, 1f - abs(cyc - 0.5f))
    }

    // floating pieces of the picture
    piece(right, RIGHT, dx = -51f * smooth(0f,5.4f,t), dy = 3.5f * sin(t*1.1f))
    piece(cloud, CLOUD, dx = -39f * smooth(0f,5.6f,t), dy = 3f * sin(t * 0.9f))
    piece(moon, MOON, dy = 2f * sin(t * 0.8f), rot = 6f * sin(t * 0.7f))
    piece(saturn, SATURN, dy = 7f * sin(t * 1.1f + 0.4f), rot = 3f * sin(t * 0.6f))
    piece(planetB, PLANET_B, dy = 7f * sin(t * 1.3f + 1.4f))
    piece(planetO, PLANET_O, dy = 7f * sin(t * 1.2f + 2.2f), rot = 8f * sin(t * 0.5f))

    // rocket: gentle flight plus a flickering flame
    val flight = smooth(0f,5.5f,t)
    val rdx = 124f * flight
    val rdy = -16f * flight - 7f*sin(t*1.4f)
    val flame = Offset(ROCKET.x + 28f + rdx, ROCKET.y + ROCKET.h - 25f + rdy)
    val fl = 0.75f + 0.25f * sin(t * 23f) * sin(t * 7f)
    drawCircle(
        Brush.radialGradient(listOf(Color(0xFFFFE08A).copy(alpha = (0.85f * fl).coerceIn(0f, 1f)), Color(0xFFFF7A2E).copy(alpha = (0.35f * fl).coerceIn(0f, 1f)), Color.Transparent), flame, 30f * fl),
        30f * fl, flame, blendMode = BlendMode.Plus
    )
    val tail = flame + Offset(-69f-26f*flight, 69f-18f*flight) * fl
    drawLine(Brush.linearGradient(listOf(Color(0xFFFFDC83),Color.Transparent),flame,tail),
        flame,tail,9f*fl,StrokeCap.Round,blendMode=BlendMode.Plus)
    piece(rocket, ROCKET, dx = rdx, dy = rdy, rot = 14f*flight)

    // bubbles rising
    for (i in 0 until 9) {
        val bx = 40f + ((i * 0.37f + 0.11f) % 1f) * (IW - 80f) + 10f * sin(t * 1.3f + i)
        val by = 466f - ((t * 26f + i * 61f) % 452f)
        val r = 7f + (i % 3) * 4f
        val a = smooth(14f, 70f, by) * (1f - smooth(390f, 466f, by))
        drawCircle(Color.White.copy(alpha = (0.10f * a).coerceIn(0f, 1f)), r, Offset(bx, by))
        drawCircle(Color.White.copy(alpha = (0.55f * a).coerceIn(0f, 1f)), r, Offset(bx, by), style = Stroke(1.4f))
        drawCircle(Color.White.copy(alpha = (0.8f * a).coerceIn(0f, 1f)), r * 0.22f, Offset(bx - r * 0.38f, by - r * 0.38f))
    }
}

// Follow the six attachment points in the supplied artwork, including the knots.
// The rope shortens from the basket while its free end follows the moving tile.
private class Tether(
    val start: Offset, val bend1: Offset, val bend2: Offset,
    val seat: Offset, val angle: Float, val gold: Boolean
)
private val tethers = listOf(
    Tether(Offset(205f,354f),Offset(232f,447f),Offset(366f,405f),Offset(345f,539f),-5f,true),
    Tether(Offset(250f,216f),Offset(251f,338f),Offset(405f,380f),Offset(405f,542f),-8f,false),
    Tether(Offset(374f,269f),Offset(385f,339f),Offset(426f,398f),Offset(282f,497f),-4f,true),
    Tether(Offset(505f,195f),Offset(475f,295f),Offset(459f,388f),Offset(582f,494f),4f,false),
    Tether(Offset(644f,232f),Offset(611f,324f),Offset(483f,375f),Offset(466f,538f),5f,false),
    Tether(Offset(677f,372f),Offset(627f,443f),Offset(506f,427f),Offset(522f,532f),-3f,true)
)
private class TileState(val center: Offset, val attach: Offset, val scale: Float, val rot: Float, val progress: Float)
private fun tileState(i:Int, t:Float):TileState {
    val f=FLYERS[i]
    val a=tethers[i]
    val home=Offset(f.piece.cx,f.piece.cy)
    val k=((t/TIMELINE - (.32f + .073f*f.order))/.235f).coerceIn(0f,1f)
    val free=1f-smooth(.03f,.76f,k)
    val pull=smooth(0f,.91f,k)
    val swing=sin(k*PI.toFloat())
    val lift=Offset(4.5f*sin(t*1.46f+f.phase),4f*sin(t*1.87f+f.phase))*free
    val target=a.seat+Offset(0f,6f*sin(smooth(.79f,1f,k)*PI.toFloat()))
    val center=cubic(home,home+Offset(0f,64f),Offset(a.seat.x+(home.x-a.seat.x)*.29f,a.seat.y-95f),target,pull)+lift
    val rot=3f*sin(t*1.4f+f.phase)*free+a.angle*pull+(if(home.x<432f) -10f else 10f)*swing
    val scale=1f-.385f*pull
    val off=(a.start-home)*scale
    val r=rot*PI.toFloat()/180f
    val attach=center+Offset(off.x*kotlin.math.cos(r)-off.y*sin(r), off.x*sin(r)+off.y*kotlin.math.cos(r))
    return TileState(center,attach,scale,rot,k)
}

// Each strand wraps around the cord. Offset the highlight to keep the lay of the braid visible.
private class Cord(val gold:Boolean) {
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val path=android.graphics.Path()
    private val measure=android.graphics.PathMeasure()
    private val pos=FloatArray(2)
    private val tan=FloatArray(2)
    private val verts=FloatArray(4*97)
    private val texture=Bitmap.createBitmap(40, 1536, Bitmap.Config.ARGB_8888).apply {
        val palette=if(gold) intArrayOf(0xFF925A27.toInt(),0xFFEEAF52.toInt(),0xFFFFEDAD.toInt())
                    else intArrayOf(0xFF12606D.toInt(),0xFF53C4C4.toInt(),0xFFBBFAE6.toInt())
        val data=IntArray(width*height)
        for(y in 0 until height) for(x in 0 until width){
            val nx=(x+.5)/20.0-1.0
            val theta=kotlin.math.asin(nx)
            val twist=2.0*Math.PI*y/32.0+(if(gold) -1 else 1)*2.8*theta
            val strand=(.5+.5*kotlin.math.cos(twist))
            val shine=((.19+.81*kotlin.math.cos(theta+.24).coerceAtLeast(0.0))*(.21+.68*strand+.11*kotlin.math.sin(twist*3))).coerceIn(0.0,1.0)
            val left=if(shine<.48) 0 else 1
            val u=if(left==0) shine/.48 else (shine-.48)/.52
            var rgb=0xFF000000.toInt()
            for(shift in 0..16 step 8) {
                val l=(palette[left] ushr shift) and 255
                val h=(palette[left+1] ushr shift) and 255
                rgb=rgb or ((l+(h-l)*u).toInt() shl shift)
            }
            data[y*width+x]=rgb
        }
        setPixels(data,0,width,0,0,width,height)
    }
    fun draw(canvas:android.graphics.Canvas,a:Tether,st:TileState) {
        val p=st.attach
        val end=Offset(a.bend2.x, 552f) + (a.seat - Offset(a.bend2.x, 552f)) * smooth(.05f,.79f,st.progress)
        val remain=1f-smooth(0f,.79f,st.progress)
        if(remain<.01f) return
        val b=p+(a.bend1-a.start)*remain
        val c=end+(a.bend2-end)*remain
        path.reset()
        path.moveTo(p.x,p.y)
        path.cubicTo(b.x,b.y,c.x,c.y,end.x,end.y)
        measure.setPath(path,false)
        val len=measure.length
        val radius=5.3f*st.scale
        val rows=96
        for (j in 0..rows) {
            measure.getPosTan(len * j / rows,pos,tan)
            val dx=tan[1]*radius
            val dy=-tan[0]*radius
            val m=j*4
            verts[m]=pos[0]-dx; verts[m+1]=pos[1]-dy
            verts[m+2]=pos[0]+dx; verts[m+3]=pos[1]+dy
        }
        paint.alpha=(255f*(1f-smooth(.63f,.79f,st.progress))).toInt()
        canvas.drawBitmapMesh(texture,1,rows,verts,0,null,0,paint)
        canvas.save()
        measure.getPosTan(minOf(17f*st.scale,len),pos,tan)
        canvas.translate(pos[0],pos[1])
        canvas.rotate(Math.toDegrees(kotlin.math.atan2(tan[1],tan[0]).toDouble()).toFloat())
        val knot=android.graphics.RectF(-radius,-radius*1.65f,radius,radius*1.65f)
        canvas.drawBitmap(texture,android.graphics.Rect(0,0,40,58),knot,paint)
        canvas.restore()
    }
}


private val linkMask = Path().apply {
    fillType = androidx.compose.ui.graphics.PathFillType.EvenOdd
    moveTo(282f,448f)
    cubicTo(225f,380f,312f,294f,373f,358f)
    lineTo(419f,405f); lineTo(434f,389f)
    cubicTo(417f,358f,423f,334f,444f,312f)
    lineTo(492f,264f)
    cubicTo(551f,210f,637f,298f,583f,357f)
    lineTo(532f,408f)
    quadraticBezierTo(500f,438f,459f,411f)
    lineTo(444f,427f)
    cubicTo(485f,502f,398f,558f,348f,508f)
    close()
    moveTo(303f,425f);cubicTo(273f,390f,315f,349f,348f,378f)
    lineTo(394f,427f);quadraticBezierTo(378f,464f,418f,450f)
    cubicTo(430f,481f,392f,504f,369f,481f);close()
    moveTo(459f,364f);quadraticBezierTo(453f,348f,467f,333f)
    lineTo(513f,288f);cubicTo(542f,263f,588f,303f,558f,336f)
    lineTo(509f,384f);quadraticBezierTo(495f,395f,480f,386f)
    quadraticBezierTo(503f,349f,472f,350f);close()
}
private val insideRim = Path().apply {
    moveTo(0f,0f);lineTo(864f,0f);lineTo(864f,521f)
    lineTo(559f,521f);cubicTo(532f,521f,526f,571f,500f,571f)
    lineTo(368f,571f);cubicTo(340f,570f,338f,522f,306f,522f)
    lineTo(0f,522f);close()
}
private fun DrawScope.drawRopesAndFiles(t:Float, imgs:List<ImageBitmap>,base:ImageBitmap,cords:List<Cord>){
    val states=FLYERS.indices.map { tileState(it,t) }
    clipPath(insideRim) { drawIntoCanvas { canvas ->
        tethers.forEachIndexed { i,a ->
            cords[if(a.gold) 1 else 0].draw(canvas.nativeCanvas,a,states[i])
        }
    }
    }
    clipPath(linkMask) { artwork(base) }
    clipPath(insideRim) {
        states.forEachIndexed { i,st ->
            val p=FLYERS[i].piece
            piece(imgs[i],p,st.center.x-p.cx,st.center.y-p.cy,st.rot,st.scale)
            val landing=(st.progress-.80f)/.20f
            if(landing in 0f..1f){
                val a=sin(landing*PI.toFloat()).coerceAtLeast(0f)
                glint(st.center.x-24f,st.center.y-15f,7f,a,Color(0xFFFFD887))
                glint(st.center.x+25f,st.center.y-23f,5f,a)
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
        val j = maxOf(0, idx-1)
        val p = pts[j] + (pts[idx]-pts[j])*((head-len[j])/(len[idx]-len[j]).coerceAtLeast(.001f))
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
        val y = b - 10f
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

private fun DrawScope.drawFinale(t:Float,total:Float) {
    val u=smooth(.90f,1f,t/total)
    if (u<=0f) return
    val alpha=sin(PI.toFloat()*u).coerceAtLeast(0f)
    glint(290f,612f,10f,alpha,Color(0xFFFFDE89))
    glint(574f,686f,8f,alpha)
}

// Draw at device resolution while retaining the artwork's icon and rope positions.
private class OpeningLettering {
    private val type = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
        typeface = android.graphics.Typeface.DEFAULT_BOLD
        textAlign = Paint.Align.CENTER
    }
    private val paper = Paint()
    private val labels = listOf(
        listOf("Chat", "Web & AI", "Office & PDFs"),
        listOf("Media Editors", "Phone Care", "Passwords & 2FA"),
        listOf("APKs & Apps", "Theme studio", "Backup & Vault")
    )
    private val bounds = arrayOf(intArrayOf(180, 293, 380, 490, 576, 733),
        intArrayOf(130, 283, 372, 504, 591, 782), intArrayOf(130, 278, 367, 520, 609, 781))

    fun draw(canvas: android.graphics.Canvas) {
        paper.color = 0xfff1f4f9.toInt()
        canvas.drawRect(220f, 780f, 644f, 903f, paper)
        type.color = 0xff101e38.toInt()
        type.textSize = 96f
        canvas.drawText("LinkBin", 432f, 856f, type)
        type.textSize = 22f
        canvas.drawText("BLACK LABS TECH", 432f, 891f, type)
        paper.color = 0xfff8fafd.toInt()
        type.color = 0xff151924.toInt()
        for (row in labels.indices) for (col in labels[row].indices) {
            val left = bounds[row][col*2].toFloat()
            val right = bounds[row][col*2+1].toFloat()
            val y = 950f + row * 75f
            val text = labels[row][col]
            canvas.drawRect(left, y-18f, right, y+18f, paper)
            type.textSize = 23f
            type.textSize *= minOf(1f, (right-left-3f)/type.measureText(text))
            canvas.drawText(text, (left+right)/2f, y+8f, type)
        }
    }
}
