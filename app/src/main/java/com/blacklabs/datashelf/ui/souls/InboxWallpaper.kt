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
private const val DEFAULT_PAPER = "Iris doodles"
private val mintPaper=Paper("Mint leaves",0xFFF4FFFB,0xFFE9FAF5,0xFF397D73,320,
    "M17 96 Q11 78 36 72 Q36 96 17 96 Z M12 102 L29 82 M271 247 Q263 226 290 222 Q288 246 271 247 Z M266 252 L283 232")
private val papers=listOf(
    mintPaper,
    Paper(DEFAULT_PAPER,0xFFE2DCFF,0xFFFFE6EF,0xFF7142BE,126,"M9 15 Q8 6 20 7 L33 9 Q44 11 41 23 Q40 33 26 31 L16 37 L17 30 Q7 28 9 15 Z M17 17 L33 19 M17 22 L28 24 M67 9 L71 18 80 21 71 24 67 33 64 24 55 21 64 18 Z M94 17 L119 7 110 33 104 23 Z M104 23 L119 7 M53 54 C45 43 33 56 53 68 C73 53 61 43 53 54 Z M11 62 Q17 51 24 62 T36 62 M87 53 C64 65 102 87 109 65 C115 46 90 43 87 53 Z M86 63 Q94 72 101 63 M89 57 L89 58 M100 57 L100 58 M18 83 L19 97 Q5 96 10 103 Q19 108 19 97 M18 83 L34 79 35 94 Q22 94 26 101 Q35 104 35 94 M53 96 L64 86 77 99 64 112 Z M64 86 L64 112 M53 96 L77 99 M98 93 L101 101 111 104 101 107 98 116 95 107 86 104 95 101 Z M114 42 L116 43 M44 114 L45 116"),
    Paper("Tidal silk",0xFFCCF5E9,0xFFCAE4FF,0xFF087F91,96,"M0 24 C32 -8 64 56 96 24 M0 30 C32 -2 64 62 96 30 M0 36 C32 4 64 68 96 36 M0 42 C32 10 64 74 96 42 M0 66 C32 98 64 34 96 66 M0 72 C32 104 64 40 96 72 M0 78 C32 110 64 46 96 78 M0 84 C32 116 64 52 96 84"),
    Paper("Peach blossom",0xFFFFE8CD,0xFFFFD8E7,0xFFB75552,100,"M0 100 Q45 69 50 50 T100 0 M16 87 Q8 61 22 48 Q32 73 16 87 Z M32 72 Q54 68 62 79 Q43 91 32 72 Z M58 33 Q74 10 94 19 Q75 39 58 33 Z M26 24 C-5 21 13 3 26 24 C20 -6 43 1 26 24 C49 4 53 30 26 24 C52 35 31 47 26 24 C20 54 1 35 26 24 Z M77 58 C48 52 64 33 77 58 C71 33 96 31 77 58 C98 34 108 64 77 58 C102 69 85 82 77 58 C69 83 52 69 77 58 Z M81 87 L85 91 81 95 77 91 Z"),
    Paper("Star atlas",0xFFD3E3FF,0xFFEDDBFF,0xFF4B50AC,150,"M0 24 L32 35 56 12 90 47 119 34 150 24 M32 35 L19 83 65 108 90 47 M65 108 L116 120 150 98 M0 98 L19 83 M116 120 L119 150 M119 0 L119 34 M32 26 L34 33 41 35 34 37 32 44 30 37 23 35 30 33 Z M65 95 L68 105 78 108 68 111 65 121 62 111 52 108 62 105 Z M110 65 Q105 90 132 84 C114 108 90 76 110 65 Z M47 62 L49 68 55 70 49 72 47 78 45 72 39 70 45 68 Z M15 119 L18 128 27 131 18 134 15 143 12 134 3 131 12 128 Z M90 43 L94 47 90 51 86 47 Z M116 115 L121 120 116 125 111 120 Z"),
    Paper("Jade mosaic",0xFFD5F4EB,0xFFF5EEC6,0xFF087962,80,"M0 0 L24 0 40 16 56 0 80 0 M0 24 L16 40 0 56 M80 24 L64 40 80 56 M24 80 L40 64 56 80 M16 16 L30 16 40 6 50 16 64 16 64 30 74 40 64 50 64 64 50 64 40 74 30 64 16 64 16 50 6 40 16 30 Z M16 16 L64 64 M16 64 L64 16 M40 16 L64 40 40 64 16 40 Z M30 30 L50 30 50 50 30 50 Z M0 10 L10 0 M70 0 L80 10 M0 70 L10 80 M70 80 L80 70"),
    Paper("Sunset arches",0xFFFFE2B8,0xFFEFD8FF,0xFFAC526E,96,"M0 48 C0 -14 96 -14 96 48 M8 48 C8 -4 88 -4 88 48 M16 48 C16 6 80 6 80 48 M24 48 C24 16 72 16 72 48 M32 48 C32 26 64 26 64 48 M0 48 Q48 48 48 96 Q48 48 96 48 M0 56 Q40 56 40 96 M0 64 Q32 64 32 96 M0 72 Q24 72 24 96 M0 80 Q16 80 16 96 M96 56 Q56 56 56 96 M96 64 Q64 64 64 96 M96 72 Q72 72 72 96 M96 80 Q80 80 80 96"),
    Paper("Always close",0xFFFCE3E2,0xFFE7DFFF,0xFF994B82,144,"M10 23 Q10 9 25 9 L46 9 Q61 9 61 24 Q61 40 47 40 L34 40 20 50 22 39 Q10 38 10 23Z M35 20 C27 11 19 24 35 33 C51 24 43 11 35 20Z M85 17 L125 11 129 38 89 44 Z M85 17 L108 30 125 11 M72 52 L76 60 84 63 76 66 72 74 68 66 60 63 68 60 Z M10 93 L49 78 38 117 28 101 Z M28 101 L49 78 M18 114 Q5 125 22 130 M32 130 Q54 128 59 110 M64 100 L64 101 M80 104 Q80 87 97 87 H115 Q132 87 132 104 Q132 118 122 119 L124 131 110 120 H97 Q80 120 80 104Z M92 100 H119 M92 107 H109"),
    Paper("Chai for two",0xFFFFF0D2,0xFFFFD8CD,0xFFAB5837,144,"M12 26 H49 Q48 51 31 52 Q13 51 12 26 Z M49 30 C64 21 65 42 45 42 M8 55 Q31 62 55 55 M25 21 C31 16 19 13 27 7 M36 20 C42 15 30 12 38 6 M102 18 C87 2 71 27 102 43 C133 27 117 2 102 18Z M75 83 Q82 77 90 82 M106 81 Q116 76 124 82 M82 98 H123 Q121 123 103 123 Q84 123 82 98 Z M82 101 C66 93 68 116 86 113 M77 127 Q98 133 131 127 M22 87 C36 85 50 95 45 111 C39 131 8 125 9 105 Q10 90 22 87 Z M20 96 L24 100 M31 111 L36 114 M33 97 L33 99 M19 110 L19 113 M66 51 L69 59 77 62 69 65 66 73 63 65 55 62 63 59 Z"),
    Paper("Side by side",0xFFD6F5EB,0xFFFFF1C6,0xFF167C73,144,"M10 42 Q22 43 26 24 Q37 5 52 22 L59 26 51 29 Q48 54 23 49Z M19 42 Q37 45 39 32 M42 23 L43 23 M66 26 L73 22 Q88 5 99 24 Q103 43 115 42 L102 49 Q77 54 74 29Z M82 23 L83 23 M87 32 Q89 45 106 42 M5 56 Q69 50 137 62 M110 56 Q122 30 135 38 Q133 54 110 56 Z M64 10 C56 2 51 12 64 18 C77 12 72 2 64 10 Z M20 118 Q42 94 57 84 M36 102 Q18 103 24 83 Q39 83 36 102 M40 98 Q55 116 70 98 Q59 90 40 98 M89 108 C87 79 134 79 132 108 Q130 125 114 124 L102 133 104 123 Q89 121 89 108 Z M101 101 L101 103 M119 101 L119 103 M103 110 Q109 117 117 110"),
    Paper("Same sky",0xFFD7E3FF,0xFFE5D7FC,0xFF5454AF,144,"M39 8 C-7 15 12 70 54 46 Q25 43 39 8 Z M89 16 L93 26 104 29 93 32 89 42 85 32 74 29 85 26Z M111 53 L117 57 122 52 M118 8 L121 13 127 14 121 17 118 23 115 17 110 14 115 13 Z M15 94 C3 93 5 76 18 77 C21 59 47 61 48 79 C63 77 67 94 51 94 Z M88 87 C77 70 58 91 88 105 C118 91 99 70 88 87Z M23 114 Q58 120 68 105 M30 127 Q73 139 112 84 M118 76 L134 69 128 87 125 78Z M125 78 L134 69 M114 118 L119 125 128 128 119 131 114 139 111 131 102 128 111 125 Z"),
    Paper("Voice notes",0xFFC4F1F3,0xFFE4E2FF,0xFF306E9B,144,"M11 28 Q11 11 28 11 H58 Q73 11 73 28 V35 Q73 51 56 51 H36 L21 60 23 50 Q11 48 11 34Z M22 29 V34 M29 24 V39 M36 19 V44 M43 26 V37 M50 22 V41 M57 29 V34 M110 24 C96 9 85 32 110 45 C135 32 124 9 110 24 Z M105 22 L109 29 116 26 M14 110 Q10 82 39 82 Q66 82 63 110 M15 106 Q6 116 15 124 H24 V106Z M62 106 Q71 116 62 124 H53 V106Z M97 90 V119 Q79 112 82 125 Q91 135 97 119 M97 90 L125 84 V112 Q108 108 110 119 Q119 128 125 112 M98 96 L124 90 M79 57 L82 65 90 68 82 71 79 79 76 71 68 68 76 65 Z"),
    Paper("Across town",0xFFFFE3CE,0xFFF8D7F5,0xFF975475,144,"M10 33 L33 12 57 33 M17 28 V54 H50 V28 M27 54 V38 H39 V54 M96 28 C88 19 81 30 96 39 C111 30 104 19 96 28Z M96 55 Q62 22 96 14 Q130 22 96 55 Z M96 60 L93 65 M85 69 Q74 72 65 71 M55 70 L43 72 M33 75 L26 80 M24 87 Q22 90 23 94 M15 110 C8 92 3 121 27 128 C50 112 28 98 15 110 Z M73 103 L101 79 132 103 M81 98 V129 H123 V98 M94 129 V111 H109 V129 M112 90 V79 H120 V95 M56 8 L59 15 66 18 59 21 56 28 53 21 46 18 53 15 Z")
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
internal fun MintLeaves(modifier:Modifier) = Pattern(mintPaper,.26f,1f,modifier)

@Composable
internal fun InboxBackground(local:SoulsLocal) {
    val key=local.prefs.custom("souls.paper.home",if(local.mint) "Mint leaves" else DEFAULT_PAPER)
    val p=papers.find {it.name==key} ?: return
    Pattern(p,local.strength(),local.zoom(),Modifier.fillMaxSize())
}

@Composable
internal fun WallpaperPicker(local:SoulsLocal) {
    val key="souls.paper.home"
    val current=local.prefs.custom(key,if(local.mint) "Mint leaves" else DEFAULT_PAPER)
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
