package com.blacklabs.datashelf.ui.souls

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.blacklabs.datashelf.souls.SoulsLocal

private class Paper(val name:String,val start:Long,val end:Long,val ink:Long,val tile:Int,val path:String)
private val papers=listOf(
    Paper("Iris doodles",0xFFE2DCFF,0xFFFFE6EF,0xFF7142BE,126,"M9 15 Q8 6 20 7 L33 9 Q44 11 41 23 Q40 33 26 31 L16 37 L17 30 Q7 28 9 15 Z M17 17 L33 19 M17 22 L28 24 M67 9 L71 18 80 21 71 24 67 33 64 24 55 21 64 18 Z M94 17 L119 7 110 33 104 23 Z M104 23 L119 7 M53 54 C45 43 33 56 53 68 C73 53 61 43 53 54 Z M11 62 Q17 51 24 62 T36 62 M87 53 C64 65 102 87 109 65 C115 46 90 43 87 53 Z M86 63 Q94 72 101 63 M89 57 L89 58 M100 57 L100 58 M18 83 L19 97 Q5 96 10 103 Q19 108 19 97 M18 83 L34 79 35 94 Q22 94 26 101 Q35 104 35 94 M53 96 L64 86 77 99 64 112 Z M64 86 L64 112 M53 96 L77 99 M98 93 L101 101 111 104 101 107 98 116 95 107 86 104 95 101 Z M114 42 L116 43 M44 114 L45 116"),
    Paper("Tidal silk",0xFFCCF5E9,0xFFCAE4FF,0xFF087F91,96,"M0 24 C32 -8 64 56 96 24 M0 30 C32 -2 64 62 96 30 M0 36 C32 4 64 68 96 36 M0 42 C32 10 64 74 96 42 M0 66 C32 98 64 34 96 66 M0 72 C32 104 64 40 96 72 M0 78 C32 110 64 46 96 78 M0 84 C32 116 64 52 96 84"),
    Paper("Peach blossom",0xFFFFE8CD,0xFFFFD8E7,0xFFB75552,100,"M0 100 Q45 69 50 50 T100 0 M16 87 Q8 61 22 48 Q32 73 16 87 Z M32 72 Q54 68 62 79 Q43 91 32 72 Z M58 33 Q74 10 94 19 Q75 39 58 33 Z M26 24 C-5 21 13 3 26 24 C20 -6 43 1 26 24 C49 4 53 30 26 24 C52 35 31 47 26 24 C20 54 1 35 26 24 Z M77 58 C48 52 64 33 77 58 C71 33 96 31 77 58 C98 34 108 64 77 58 C102 69 85 82 77 58 C69 83 52 69 77 58 Z M81 87 L85 91 81 95 77 91 Z"),
    Paper("Star atlas",0xFFD3E3FF,0xFFEDDBFF,0xFF4B50AC,150,"M0 24 L32 35 56 12 90 47 119 34 150 24 M32 35 L19 83 65 108 90 47 M65 108 L116 120 150 98 M0 98 L19 83 M116 120 L119 150 M119 0 L119 34 M32 26 L34 33 41 35 34 37 32 44 30 37 23 35 30 33 Z M65 95 L68 105 78 108 68 111 65 121 62 111 52 108 62 105 Z M110 65 Q105 90 132 84 C114 108 90 76 110 65 Z M47 62 L49 68 55 70 49 72 47 78 45 72 39 70 45 68 Z M15 119 L18 128 27 131 18 134 15 143 12 134 3 131 12 128 Z M90 43 L94 47 90 51 86 47 Z M116 115 L121 120 116 125 111 120 Z"),
    Paper("Jade mosaic",0xFFD5F4EB,0xFFF5EEC6,0xFF087962,80,"M0 0 L24 0 40 16 56 0 80 0 M0 24 L16 40 0 56 M80 24 L64 40 80 56 M24 80 L40 64 56 80 M16 16 L30 16 40 6 50 16 64 16 64 30 74 40 64 50 64 64 50 64 40 74 30 64 16 64 16 50 6 40 16 30 Z M16 16 L64 64 M16 64 L64 16 M40 16 L64 40 40 64 16 40 Z M30 30 L50 30 50 50 30 50 Z M0 10 L10 0 M70 0 L80 10 M0 70 L10 80 M70 80 L80 70"),
    Paper("Sunset arches",0xFFFFE2B8,0xFFEFD8FF,0xFFAC526E,96,"M0 48 C0 -14 96 -14 96 48 M8 48 C8 -4 88 -4 88 48 M16 48 C16 6 80 6 80 48 M24 48 C24 16 72 16 72 48 M32 48 C32 26 64 26 64 48 M0 48 Q48 48 48 96 Q48 48 96 48 M0 56 Q40 56 40 96 M0 64 Q32 64 32 96 M0 72 Q24 72 24 96 M0 80 Q16 80 16 96 M96 56 Q56 56 56 96 M96 64 Q64 64 64 96 M96 72 Q72 72 72 96 M96 80 Q80 80 80 96")
)

@Composable
private fun Pattern(p:Paper, strength:Float, zoom:Float, modifier:Modifier) {
    val path=remember(p) { PathParser().parsePathString(p.path).toPath() }
    val dark=MaterialTheme.colorScheme.onSurface.luminance()>.5f
    val colors=listOf(Color(p.start),Color(p.end)).map { if(dark) lerp(it,Color(0xFF091224),.88f) else it }
    val line=(if(dark) Color(p.start) else Color(p.ink)).copy(alpha=strength)
    Canvas(modifier.background(Brush.linearGradient(colors))) {
        val factor=density*zoom
        val step=p.tile*factor
        val stroke=Stroke(1.45f,cap=StrokeCap.Round,join=StrokeJoin.Round)
        for(y in 0..(size.height/step).toInt()) for(x in 0..(size.width/step).toInt()) {
            translate(x*step,y*step) {
                scale(factor,factor,androidx.compose.ui.geometry.Offset.Zero) {
                    drawPath(path,line,style=stroke)
                }
            }
        }
    }
}

private fun SoulsLocal.strength()=prefs.custom("souls.paper.alpha","0.28").toFloatOrNull()?.coerceIn(.08f,.55f) ?: .28f
private fun SoulsLocal.zoom()=prefs.custom("souls.paper.zoom","1").toFloatOrNull()?.coerceIn(.6f,1.6f) ?: 1f

@Composable
internal fun InboxBackground(local:SoulsLocal) {
    val key=local.prefs.custom("souls.paper.home","")
    val p=papers.find {it.name==key} ?: return
    Pattern(p,local.strength(),local.zoom(),Modifier.fillMaxSize())
}

@Composable
internal fun WallpaperPicker(local:SoulsLocal) {
    val key="souls.paper.home"
    val current=local.prefs.custom(key,"")
    SoulsCard {
        Text("Homepage background",style=MaterialTheme.typography.titleMedium)
        FilterChip(current.isEmpty(),{local.prefs.saveCustom(key,"")},label={Text("Use theme background")})
        papers.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                pair.forEach { p ->
                    val shape=RoundedCornerShape(16.dp)
                    Column(Modifier.weight(1f).clip(shape).clickable {local.prefs.saveCustom(key,p.name)}
                        .then(if(current==p.name) Modifier.border(2.dp,MaterialTheme.colorScheme.primary,shape) else Modifier)
                        .padding(5.dp)) {
                        Pattern(p,local.strength(),local.zoom()*.64f,Modifier.fillMaxWidth().height(90.dp).clip(shape))
                        Text(p.name,Modifier.padding(4.dp),fontSize=12.sp)
                    }
                }
            }
        }
        if(current.isNotBlank()) {
            Text("Pattern intensity")
            Slider(local.strength(),{local.prefs.saveCustom("souls.paper.alpha",it.toString())},valueRange=.08f.. .55f,steps=8)
            Text("Pattern size")
            Slider(local.zoom(),{local.prefs.saveCustom("souls.paper.zoom",it.toString())},valueRange=.6f..1.6f,steps=9)
        }
    }
}
