package com.blacklabs.linkbin.ui.theme

import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

/** Saved IDs are independent of display labels. New entries go at the end. */
object Studio {
    val silhouettes = listOf("Soft", "Chisel", "Petal", "Arch", "Ticket", "Sail", "Chat", "Shield", "Pillow", "Facet", "Tab", "Ledger", "Flag", "Dune", "Fold", "Bridge", "Pebble", "Arrow")
    val finishes = listOf("Rail", "Seam", "Orbit", "Corner", "Inset", "Crown", "Rays", "Dotted", "Underline", "Ribbon")
    val patterns = listOf("Tides", "Observatory", "Graph", "Terrazzo", "Scales", "Prism", "Bloom", "Steps", "Ripple",
        "Lattice", "Vinyl", "Capsules", "Weave", "Kites", "Confetti", "Orbit", "Sunrise", "Windows")
    val groups = patterns.mapIndexed { i, name -> "studio$i" to name }
    val families = groups.flatMapIndexed { pattern, (group, name) ->
        silhouettes.flatMapIndexed { form, label ->
            listOf(false, true).map { dark ->
                val mode = if (dark) "Night" else "Day"
                val design = Design(pattern, form)
                ThemeFamily(group + "f" + form + if (dark) "n" else "d", "$label · $mode", group,
                    design.style(dark), dark, "$name · $label · $mode", design)
            }
        }
    }
    val choices = silhouettes.flatMapIndexed { i, name ->
        finishes.mapIndexed { j, finish -> "art$i-$j" to "$name · $finish" }
    }
    fun parse(key: String): SurfaceArt? {
        if (!key.startsWith("art")) return null
        val form = key.substringAfter("art").substringBefore('-').toIntOrNull() ?: return null
        val finish = key.substringAfter('-').toIntOrNull() ?: return null
        return if (form in silhouettes.indices && finish in finishes.indices) SurfaceArt(form, finish) else null
    }
}

data class Design(val pattern: Int, val form: Int) {
    val label get() = Studio.patterns[pattern] + " · " + Studio.silhouettes[form]
    val art by lazy { SurfaceArt(form, (pattern + form) % Studio.finishes.size) }
    fun style(dark: Boolean): LookStyle = if (dark) {
        when (form % 5) {
            0 -> LookStyle.FROST
            1 -> LookStyle.NEON
            2 -> LookStyle.GRAPHITE
            3 -> LookStyle.AURORA
            else -> LookStyle.AMOLED
        }
    } else when (form % 6) {
        0 -> LookStyle.GLASS
        1 -> LookStyle.PAPER
        2 -> LookStyle.CLAY
        3 -> LookStyle.SUNSET
        4 -> LookStyle.VIVID
        else -> LookStyle.MONO
    }
}

data class SurfaceArt(val form: Int, val finish: Int) {
    val shape: androidx.compose.foundation.shape.CornerBasedShape = when (form) {
        1 -> CutCornerShape(12.dp)
        2 -> RoundedCornerShape(26.dp, 5.dp, 26.dp, 5.dp)
        3 -> RoundedCornerShape(30.dp, 30.dp, 5.dp, 5.dp)
        4 -> CutCornerShape(0.dp, 14.dp, 0.dp, 14.dp)
        5 -> RoundedCornerShape(4.dp, 30.dp, 4.dp, 30.dp)
        6 -> RoundedCornerShape(16.dp, 16.dp, 16.dp, 0.dp)
        7 -> CutCornerShape(2.dp, 2.dp, 16.dp, 16.dp)
        8 -> RoundedCornerShape(32.dp)
        9 -> CutCornerShape(18.dp, 0.dp, 18.dp, 0.dp)
        10 -> RoundedCornerShape(0.dp, 19.dp, 19.dp, 0.dp)
        11 -> RoundedCornerShape(4.dp)
        12 -> CutCornerShape(18.dp, 0.dp, 0.dp, 0.dp)
        13 -> RoundedCornerShape(6.dp, 26.dp, 26.dp, 6.dp)
        14 -> CutCornerShape(0.dp, 22.dp, 0.dp, 0.dp)
        15 -> CutCornerShape(15.dp, 15.dp, 0.dp, 0.dp)
        16 -> RoundedCornerShape(26.dp, 26.dp, 26.dp, 4.dp)
        17 -> CutCornerShape(0.dp, 16.dp, 16.dp, 0.dp)
        else -> RoundedCornerShape(17.dp)
    }
}

/** Draw inside an already clipped surface. Ornaments stay behind labels, images and controls. */
fun Modifier.ornament(art: SurfaceArt?, ink: Color): Modifier {
    if (art == null) return this
    return drawWithCache {
        val w = size.width
        val h = size.height
        val u = minOf(1.dp.toPx(), size.minDimension / 30f).coerceAtLeast(.01f)
        val pale = ink.copy(alpha = .12f)
        val strong = ink.copy(alpha = .76f)
        val stitch = PathEffect.dashPathEffect(floatArrayOf(4*u, 3*u))
        onDrawBehind {
            when (art.finish) {
                0 -> drawRect(strong, Offset(0f, h*.16f), Size(4*u, h*.68f))
                1 -> {
                    drawLine(strong, Offset(0f,6*u), Offset(w,6*u), 1.5f*u, pathEffect = stitch)
                    drawLine(strong, Offset(0f,h-6*u), Offset(w,h-6*u), 1.5f*u, pathEffect = stitch)
                }
                2 -> repeat(3) { drawCircle(pale, (14+it*9)*u, Offset(w-3*u, 3*u), style=Stroke(4*u)) }
                3 -> drawLine(ink.copy(alpha=.38f), Offset(w-22*u,-2*u), Offset(w+2*u,22*u), 10*u)
                4 -> drawRoundRect(ink.copy(alpha=.5f), Offset(5*u,5*u), Size(w-10*u,h-10*u), CornerRadius(10*u), Stroke(u))
                5 -> drawRoundRect(strong, Offset(w*.29f,3*u), Size(w*.42f,4*u), CornerRadius(2*u))
                6 -> repeat(8) { drawLine(pale, Offset(w, h), Offset(w - (it+1)*10*u, 0f), 2*u) }
                7 -> repeat(12) { drawCircle(ink.copy(alpha=.4f), 1.4f*u, Offset(w-(it%4*6+9)*u, (it/4*6+9)*u)) }
                8 -> {
                    drawRect(pale, Offset(0f,h*.68f), Size(w,h*.32f))
                    drawLine(strong,Offset(w*.2f,h-3*u),Offset(w*.8f,h-3*u),2*u)
                }
                9 -> repeat(3) { drawLine(ink.copy(alpha=.22f), Offset(-2*u,(it*8+3)*u),Offset((it*8+3)*u,-2*u),4*u) }
            }
        }
    }
}

/** Repeat the pattern at a density-independent scale, in the gallery and on the live page. */
fun DrawScope.drawPattern(s: ThemeSpec, design: Design) {
    val cell = (58 + (design.form % 5) * 14).dp.toPx()
    val pen = 1.6.dp.toPx()
    val stroke = Stroke(pen)
    val path = Path()
    for (row in -1..(size.height/cell).toInt()+1) for (col in -1..(size.width/cell).toInt()+1) {
        val x = col*cell
        val y = row*cell
        val p = Offset(x,y)
        val mid = p + Offset(cell/2,cell/2)
        val color = if ((row + col) % 2 == 0) s.accent else s.accent2
        val c = color.copy(alpha = if (s.dark) .25f else .21f)
        fun line(x1: Float,y1: Float,x2: Float,y2: Float, width: Float = pen) =
            drawLine(c,p+Offset(x1*cell,y1*cell),p+Offset(x2*cell,y2*cell),width)
        when (design.pattern) {
            0 -> repeat(4) {
                val a = y + it*cell/4
                path.reset(); path.moveTo(x,a)
                path.cubicTo(x+cell*.33f,a-cell*.32f,x+cell*.67f,a+cell*.32f,x+cell,a)
                drawPath(path,c,style=stroke)
            }
            1 -> {
                drawCircle(c,pen*3,mid); drawCircle(c,pen*1.6f,p)
                line(0f,0f,.5f,.5f); line(.5f,.5f,1f,0f); line(.5f,.5f,.2f,.8f)
                drawCircle(c,pen*2,p+Offset(.2f*cell,.8f*cell))
            }
            2 -> { line(0f,0f,1f,0f); line(0f,0f,0f,1f); drawCircle(c,pen*2,p) }
            3 -> repeat(7) {
                val point = p + Offset(((it*37+row*7+230)%83)/83f, ((it*17+col*13+230)%89)/89f)*cell
                drawArc(c, it*73f, 110f+it*20, true, point, Size(pen*(it+4),pen*9))
            }
            4 -> repeat(4) { drawArc(c,180f,180f,false,p+Offset(0f,it*cell/4),Size(cell,cell),style=stroke) }
            5 -> {
                path.reset(); path.moveTo(x,y); path.lineTo(x+cell,y); path.lineTo(x,y+cell); path.close()
                drawPath(path,c)
            }
            6 -> repeat(6) {
                val a = it * Math.PI/3
                drawCircle(c,cell*.16f,mid+Offset(kotlin.math.cos(a).toFloat(),kotlin.math.sin(a).toFloat())*cell*.25f,style=stroke)
            }
            7 -> { line(0f,1f,0f,.5f,pen*4); line(0f,.5f,.5f,.5f,pen*4); line(.5f,.5f,.5f,0f,pen*4); line(.5f,0f,1f,0f,pen*4) }
            8 -> repeat(3) { drawCircle(c,cell*(it+1)*.13f,mid,style=stroke) }
            9 -> { line(0f,0f,1f,1f); line(0f,1f,1f,0f) }
            10 -> { drawCircle(c,cell*.44f,mid); drawCircle(c,cell*.12f,mid,style=Stroke(4*pen)) }
            11 -> drawRoundRect(c,p+Offset(cell*.12f,cell*.26f),Size(cell*.76f,cell*.48f), CornerRadius(cell*.24f),stroke)
            12 -> repeat(3) {
                val z = .28f + .22f*it
                if ((row+col)%2==0) line(.05f,z,.95f,z,pen*6) else line(z,.05f,z,.95f,pen*6)
            }
            13 -> { line(.5f,0f,1f,.3f); line(1f,.3f,.5f,1f); line(.5f,1f,0f,.3f); line(0f,.3f,.5f,0f) }
            14 -> { line(.2f,.12f,.43f,.35f,pen*4); line(.83f,.53f,.68f,.85f,pen*3); drawCircle(c,pen*3,p+Offset(cell*.2f,cell*.8f)) }
            15 -> { drawOval(c,p+Offset(0f,cell*.3f),Size(cell,cell*.4f),style=stroke); drawCircle(c,cell*.24f,mid,style=stroke) }
            16 -> { drawArc(c,180f,180f,true,p+Offset(0f,cell*.33f),Size(cell,cell)); line(0f,.9f,1f,.9f) }
            17 -> repeat(4) {
                drawRoundRect(c,p+Offset((it%2)*cell*.5f,(it/2)*cell*.5f),Size(cell*.41f,cell*.41f),CornerRadius(6*pen),stroke)
            }
        }
    }
}


// Interleave patterns so adjacent previews differ in both silhouette and backdrop.
fun styleGallery(dark: Boolean, search: String = ""): List<ThemeFamily> {
    val term = search.trim()
    val matching = ThemeFamilies.filter { f ->
        f.dark == dark && (f.design?.label ?: f.label).contains(term, ignoreCase = true)
    }
    val n = Studio.silhouettes.size
    val studio = matching.filter { it.design != null }.sortedBy {
        val d = requireNotNull(it.design)
        ((d.form - d.pattern + n) % n) * Studio.patterns.size + d.pattern
    }
    val classic = matching.filter { it.design == null }
    return classic.take(1) + studio + classic.drop(1)
}
