package com.blacklabs.linkbin.ui.common

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import kotlinx.coroutines.launch
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Dialog
import com.blacklabs.linkbin.data.Prefs

val LocalPack = compositionLocalOf { -1 }
private val families = listOf("Cottage","Loft","Cabin","City","Courtyard","Studio","Dome","Terrace","Duplex","Chalet","Gallery","Harbor","Halo","Stamp","Prism","Focus","Orbit","Underline")
private val pens = listOf("Monoline","Block","Twin","Stitch","Brush","Echo","Draft","Beads","Chisel")
internal val packNames = families.flatMap { family -> pens.map { pen -> "$family · $pen" } }

private val homes = listOf(
"M3 11L12 3L21 11M5 10V21H19V10M10 21V14H14V21",
"M3 21H21V8L3 4ZM8 21V12H15V21",
"M2 21L12 3L22 21ZM10 21V15H14V21",
"M3 21V9H10V3H21V21ZM7 13V16M14 8H17M14 13H17",
"M3 20V5H21V20H16V14Q12 8 8 14V20Z",
"M3 11L12 3L21 11V20H3ZM8 14H16",
"M3 20V12A9 9 0 0 1 21 12V20ZM12 20V14",
"M3 21V11H8V6H21V21ZM12 11H17M12 16H17",
"M3 10L8 5L13 10L17 6L21 10V20H3ZM12 10V20",
"M2 13L12 3L22 13M6 10V20H18V10M16 6V3M9 16H15",
"M3 9L12 3L21 9ZM5 13V19M12 13V19M19 13V19M3 21H21",
"M3 13L12 4L21 13V19Q16 22 12 19Q8 22 3 19ZM12 10V14")
private val links = listOf(
"M9 14L15 8M6 11L4 13A5 5 0 0 0 11 20L14 17M10 7L13 4A5 5 0 0 1 20 11L18 13",
"M9 7H6A5 5 0 0 0 6 17H9M15 7H18A5 5 0 0 1 18 17H15M8 12H16",
"M5 3H19V21L12 16L5 21ZM9 8H15",
"M3 7H12V16H3ZM12 8H21V17H12ZM8 12H16",
"M12 3A9 9 0 1 0 12.1 3M3 12H21M12 3Q4 12 12 21Q20 12 12 3",
"M4 5H20V19H4ZM4 10H20M8 14H13",
"M4 3H15V18L9 14L4 18ZM19 6V21L15 19",
"M3 13V21H11L21 11L13 3ZM14 10L15 11",
"M3 3H12V12H3ZM12 12H21V21H12ZM8 8L16 16",
"M4 4H20V20H4ZM8 16L16 8M10 8H16V14",
"M7 3H17V12H7ZM7 12V21H17V12M12 8V16",
"M3 18L8 6L13 12L21 4M14 4H21V11")
private fun circle(x:Int,y:Int,r:Int)="M"+(x-r)+" "+y+"a$r $r 0 1 0 "+(r*2)+" 0a$r $r 0 1 0 "+(-2*r)+" 0"
internal fun customGlyph(key:String,f:Int):String? {
    val mark=listOf("","M8 14H16","M9 16L15 11","M8 12H16M8 16H13","M9 14L11 16L16 11","M12 11V17M9 14H15","M9 11V16M15 11V16","M8 15L12 11L16 15",circle(12,14,2),"M10 11V16L15 14Z","M8 13H16","M8 15H16")[f]
    return when(key) {
        "Home","OtherHouses","House","Dashboard" -> homes[f]
        "Link" -> links[f]
        "AddLink" -> when (f % 3) {
            0 -> "M9 6H7A5 5 0 0 0 7 16H9M14 6H17A5 5 0 0 1 22 11M8 11H16M18 14V22M14 18H22"
            1 -> "M9 6H2V16H9M14 6H21V11M7 11H16M18 14V22M14 18H22"
            else -> "M5 12L3 14A4 4 0 0 0 9 20L11 18M10 7L14 3A4 4 0 0 1 20 9L17 12M8 15L15 8M18 14V22M14 18H22"
        }
        "Folder","FolderOpen","FolderSpecial","Topic","FolderCopy" -> listOf("M3 5H10L13 8H21V20H3Z","M3 19V4H10L13 7H20V19ZM3 9H20","M3 7H12L15 4H21V20H3Z")[f%3]+mark
        "Apps","Android","GridView","Category" -> buildString {
            val n=if(f%3==1) 3 else 2
            for(i in 0 until n*n) {
                val x=12+(2*(i%n)-n+1)*(if(n==2) 5 else 3)
                val y=12+(2*(i/n)-n+1)*(if(n==2) 5 else 3)
                val r=if(n==2) 3 else 2
                append(when((f/3+i*(f%3))%4) {
                    0 -> circle(x,y,r)
                    1 -> "M"+(x-r)+" "+(y-r)+"h"+2*r+"v"+2*r+"h"+(-2*r)+"Z"
                    2 -> "M$x "+(y-r)+"l$r $r -$r $r -$r -$r Z"
                    else -> "M"+(x-r)+" $y h"+(r*2)
                })
            }
        }
        "Settings","Tune","ManageAccounts","Palette" -> if(f%2==0) buildString {
            append(circle(12,12,3))
            val n=4+f/2
            for(i in 0 until n) {
                val a=i*2*Math.PI/n
                append("M"+(12+6*Math.cos(a))+" "+(12+6*Math.sin(a))+"L"+(12+10*Math.cos(a))+" "+(12+10*Math.sin(a)))
            }
        } else buildString {
            for(i in 0..2) {
                val y=5+7*i
                val x=6+(i*5+f)%12
                append("M3 $y H"+(x-2)+"M"+(x+2)+" $y H21"+circle(x,y,2))
            }
        }
        "Widgets","Construction","AutoAwesome","Handyman" -> listOf(
            "M4 4L20 20M4 20L20 4M4 9V4H9M15 4H20V9",
            "M3 8H21V20H3ZM8 8V4H16V8M3 13H21M12 13V16",
            "M4 20L15 9M14 4L20 10M12 6L18 12M4 20H10",
            "M3 21L13 11Q12 3 18 3L16 8L20 10L22 6Q22 14 15 14L8 21Z",
            "M12 3L15 9L21 12L15 15L12 21L9 15L3 12L9 9Z",
            "M3 4H10V11H3ZM14 14H21V21H14ZM3 17H10M17 3V10")[f%6]
        "Forum","Chat","ChatBubble","ChatBubbleOutline","Message","QuestionAnswer" -> (if(f%2==0)"M3 4H21V18H10L4 21Z" else "M3 12Q3 4 12 4Q21 4 21 12Q21 19 12 19L5 21L6 17Q3 16 3 12Z")+listOf("","M8 11H16","M8 9H16M8 13H13","M9 11L11 13L15 9","M8 11H9M12 11H13M16 11H17","M10 9L15 11L10 14Z")[f/2]
        "Search" -> circle(10,10,6+f%3)+"M15 15L21 21"+listOf("","M7 10Q7 7 10 7","M8 10H12","M9 8L12 11")[f/3]
        else -> null
    }
}

@Composable
fun Icon(imageVector:ImageVector,contentDescription:String?,modifier:Modifier=Modifier,tint:Color=LocalContentColor.current) {
    val pack=LocalPack.current
    if(pack !in packNames.indices) {
        androidx.compose.material3.Icon(imageVector,contentDescription,modifier,tint)
        return
    }
    val drawing=pack / pens.size
    val family=drawing % 12
    val pen=pack % pens.size
    val paths=remember(imageVector,family) {
        val svg=customGlyph(imageVector.name.substringAfterLast('.'),family)
        if(svg!=null) listOf(PathParser().parsePathString(svg).toPath() to false)
        else buildList<Pair<Path,Boolean>> {
            for(i in 0 until imageVector.root.size) {
                val v=imageVector.root[i] as? VectorPath ?: continue
                add(PathParser().addPathNodes(v.pathData).toPath().apply {fillType=v.pathFillType} to true)
            }
        }
    }
    if(paths.isEmpty()) { androidx.compose.material3.Icon(imageVector,contentDescription,modifier,tint);return }
    val ink=if(tint==Color.Unspecified) LocalContentColor.current else tint
    val rtl=imageVector.autoMirror && androidx.compose.ui.platform.LocalLayoutDirection.current==LayoutDirection.Rtl
    Canvas(modifier.size(24.dp).then(if(contentDescription==null) Modifier else Modifier.semantics { this.contentDescription=contentDescription;role=Role.Image })) {
        val unit=size.minDimension/24f
        withTransform({
            translate(size.width/2,size.height/2)
            scale(if(rtl) -unit else unit,unit,androidx.compose.ui.geometry.Offset.Zero)
            translate(-12f,-12f)
        }) {
            // The first 108 IDs retain their original glyphs and pen weights.
            if (drawing >= 12) {
                val rim = Stroke(width = 1.45f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                val center = androidx.compose.ui.geometry.Offset(12f,12f)
                when (drawing) {
                    12 -> drawCircle(ink,11f,center,style=rim)
                    13 -> drawRoundRect(ink,androidx.compose.ui.geometry.Offset(1f,1f),
                        androidx.compose.ui.geometry.Size(22f,22f),androidx.compose.ui.geometry.CornerRadius(5f),style=rim)
                    14 -> drawPath(Path().apply {
                        moveTo(12f,1f); lineTo(22f,6f); lineTo(22f,18f)
                        lineTo(12f,23f); lineTo(2f,18f); lineTo(2f,6f); close()
                    },ink,style=rim)
                    15 -> rotate(0f,center) {
                        repeat(4) { i -> rotate(i*90f,center) {
                            drawPath(Path().apply { moveTo(1f,7f); lineTo(1f,1f); lineTo(7f,1f) },ink,style=rim)
                        } }
                    }
                    16 -> repeat(2) { drawArc(ink,15f+180f*it,135f,false,
                        androidx.compose.ui.geometry.Offset(1f,1f),androidx.compose.ui.geometry.Size(22f,22f),style=rim) }
                    17 -> drawLine(ink,androidx.compose.ui.geometry.Offset(4f,22f),
                        androidx.compose.ui.geometry.Offset(20f,22f),2f,StrokeCap.Round)
                }
            }
            paths.forEach { (path,stock) ->
                val width=when(pen){1->2.8f;2->3f;4->2.6f;6->1.35f;7->1.95f;8->2.3f;else->1.85f}
                val cap=when(pen){1,8->StrokeCap.Butt;else->StrokeCap.Round}
                val dash=when(pen){3->PathEffect.dashPathEffect(floatArrayOf(3.8f,2.3f));7->PathEffect.dashPathEffect(floatArrayOf(.1f,2.65f));else->null}
                fun line(w:Float,alpha:Float=1f) {
                    drawPath(path,ink,alpha=alpha,style=Stroke(w,cap=cap,join=if(pen==1 || pen==8) StrokeJoin.Bevel else StrokeJoin.Round,pathEffect=dash))
                }
                fun render() {
                    if(pen==5) translate(1.55f,1.55f) {line(if(stock) 1f else 2f,.38f)}
                    if(stock) drawPath(path,ink,alpha=when(pen){2,3,7->.25f;6->.42f;else->1f})
                    if(pen==2 && !stock) {
                        drawContext.canvas.saveLayer(androidx.compose.ui.geometry.Rect(0f,0f,24f,24f),Paint())
                        line(width)
                        drawPath(path,Color.Black,style=Stroke(1f,cap=StrokeCap.Round,join=StrokeJoin.Round),blendMode=BlendMode.Clear)
                        drawContext.canvas.restore()
                    } else line(if(stock) when(pen){1->1.1f;2->.82f;3,7->1.1f;6->.65f;else->.28f} else width)
                }
                val sx=if(stock) listOf(1f,.83f,1.02f,.93f)[family%4] else 1f
                val sy=if(stock) listOf(1f,.86f,.94f)[family/4] else 1f
                withTransform({
                    if(drawing >= 12) {
                        if(drawing == 17) translate(0f,-1.6f)
                        val factor=if(drawing==17) .86f else .67f
                        scale(factor,factor,androidx.compose.ui.geometry.Offset(12f,12f))
                    }
                    scale(sx,sy,androidx.compose.ui.geometry.Offset(12f,12f))
                    if(pen==4 || pen==8 || (stock && family>=8)) {
                        val skew=if(pen==8) .18f else -.17f
                        transform(Matrix().apply {this[1,0]=skew;this[3,0]=-12*skew})
                    }
                }) {render()}
            }
        }
    }
}

@Composable
fun PackPicker(prefs:Prefs,close:()->Unit) {
    val current=LocalPack.current.takeIf { it in packNames.indices } ?: -1
    val scroll=rememberLazyListState(current.coerceAtLeast(0))
    Dialog(onDismissRequest=close,properties=androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth=false)) {
        Surface(Modifier.fillMaxSize().systemBarsPadding().padding(10.dp),shape=RoundedCornerShape(24.dp)) {
            Column(Modifier.padding(16.dp)) {
                Text("App-wide icons",style=MaterialTheme.typography.headlineSmall)
                Text("${families.size} drawing families × ${pens.size} pen styles • tap to apply",style=MaterialTheme.typography.bodySmall)
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
                    TextButton({prefs.saveCustom("glyph.pack","-1")}) {Text(if(current<0) "✓ Original" else "Original")}
                    Button(close) {Text("Done")}
                }
                Surface(shape=RoundedCornerShape(18.dp),color=MaterialTheme.colorScheme.primaryContainer) {
                    Row(Modifier.fillMaxWidth().padding(14.dp),horizontalArrangement=Arrangement.SpaceBetween) {
                        listOf(Icons.Rounded.Home,Icons.Rounded.Link,Icons.Rounded.Folder,Icons.Rounded.Apps,Icons.Rounded.Widgets,Icons.Rounded.Settings).forEach { Icon(it,null,Modifier.size(26.dp)) }
                    }
                }
                val scope=rememberCoroutineScope()
                LazyRow(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                    itemsIndexed(families) { i,name -> FilterChip(current / pens.size == i && current>=0,{scope.launch {scroll.scrollToItem(i * pens.size)}},label={Text(name)}) }
                }
                LazyColumn(Modifier.weight(1f),state=scroll,verticalArrangement=Arrangement.spacedBy(7.dp)) {
                    items(packNames.size) { i ->
                        val cs=MaterialTheme.colorScheme
                        Surface(onClick={prefs.saveCustom("glyph.pack",i.toString())},shape=RoundedCornerShape(16.dp),color=if(current==i) cs.primaryContainer else cs.surfaceVariant.copy(alpha=.38f)) {
                            Column(Modifier.padding(12.dp)) {
                                Text((if(current==i)"✓ " else "")+packNames[i],style=MaterialTheme.typography.titleSmall)
                                CompositionLocalProvider(LocalPack provides i) {
                                    Row(Modifier.fillMaxWidth().padding(top=9.dp),horizontalArrangement=Arrangement.SpaceBetween) {
                                        listOf(Icons.Rounded.Home,Icons.Rounded.Link,Icons.Rounded.Folder,Icons.Rounded.Apps,Icons.Rounded.Widgets,Icons.Rounded.Settings,Icons.Rounded.Forum,Icons.Rounded.Search).forEach {Icon(it,null,Modifier.size(23.dp))}
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
