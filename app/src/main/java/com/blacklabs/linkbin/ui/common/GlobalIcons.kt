package com.blacklabs.linkbin.ui.common

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shortcut
import androidx.compose.material3.Button
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.vector.VectorPath
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.blacklabs.linkbin.data.Prefs
import com.blacklabs.linkbin.ui.theme.LocalLook
import kotlin.math.cos
import kotlin.math.sin

val LocalPack = compositionLocalOf { -1 }

/** Drawing families. The first 18 are the originals; new families are appended only. */
internal val packFamilies = listOf(
    "Cottage", "Loft", "Cabin", "City", "Courtyard", "Studio", "Dome", "Terrace", "Duplex",
    "Chalet", "Gallery", "Harbor", "Halo", "Stamp", "Prism", "Focus", "Orbit", "Underline",
    "Neon", "Glass", "Gradient", "Duotone", "Soft 3D", "Bold Outline", "Pixel", "Hand-drawn",
    "Minimal", "Royal", "Nature", "Space", "Gaming", "Anime Soft", "Material You", "Monochrome",
    "Sunset", "Ocean", "Forest", "Cyber", "Pastel", "Candy", "Vintage", "Blueprint", "Chalk",
    "Ink", "Gold", "Ice", "Fire", "Bubble"
)

/** Pen styles. The first 9 are the originals; new pens are appended only. */
internal val packPens = listOf(
    "Monoline", "Block", "Twin", "Stitch", "Brush", "Echo", "Draft", "Beads", "Chisel",
    "Neon", "Glass", "Gradient", "Duotone", "Soft 3D", "Bold", "Pixel", "Sketch", "Hairline",
    "Ribbon", "Hollow", "Sparkle", "Wave", "Double Line", "Stamped"
)

// Saved pack ids are stable: ids 0..161 keep their original family/pen (18 families x 9 pens
// in family-major order). Every other family x pen combination is appended after them, so an
// old saved pack still loads as exactly the same style.
private val packOrder: List<Pair<Int, Int>> = buildList {
    for (family in 0 until 18) for (pen in 0 until 9) add(family to pen)
    for (family in packFamilies.indices) for (pen in packPens.indices) {
        if (family >= 18 || pen >= 9) add(family to pen)
    }
}
internal val packNames: List<String> = packOrder.map { (family, pen) -> "${packFamilies[family]} · ${packPens[pen]}" }
internal fun packFamilyOf(id: Int): Int = packOrder.getOrNull(id)?.first ?: 0
internal fun packPenOf(id: Int): Int = packOrder.getOrNull(id)?.second ?: 0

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

/**
 * Hand-drawn glyph for an icon name in one of the 12 base drawing variants, or null when the
 * stock Material path should be restyled instead (so no icon ever renders blank).
 */
internal fun customGlyph(key:String,f:Int):String? {
    val mark=listOf("","M8 14H16","M9 16L15 11","M8 12H16M8 16H13","M9 14L11 16L16 11","M12 11V17M9 14H15","M9 11V16M15 11V16","M8 15L12 11L16 15",circle(12,14,2),"M10 11V16L15 14Z","M8 13H16","M8 15H16")[f]
    val doc = "M6 3H15L19 7V21H6Z" + mark
    return when(key) {
        "Home","OtherHouses","House","Dashboard" -> homes[f]
        "Link" -> links[f]
        "AddLink" -> when (f % 3) {
            0 -> "M9 6H7A5 5 0 0 0 7 16H9M14 6H17A5 5 0 0 1 22 11M8 11H16M18 14V22M14 18H22"
            1 -> "M9 6H2V16H9M14 6H21V11M7 11H16M18 14V22M14 18H22"
            else -> "M5 12L3 14A4 4 0 0 0 9 20L11 18M10 7L14 3A4 4 0 0 1 20 9L17 12M8 15L15 8M18 14V22M14 18H22"
        }
        "Folder","FolderOpen","FolderSpecial","Topic","FolderCopy","CreateNewFolder" -> listOf("M3 5H10L13 8H21V20H3Z","M3 19V4H10L13 7H20V19ZM3 9H20","M3 7H12L15 4H21V20H3Z")[f%3]+mark
        // LinkFiles: archive / storage boxes with zip teeth
        "FolderZip","Archive","Unarchive","Storage","SdStorage","DriveFileMove" ->
            "M3 5H21V9H3ZM5 9V20H19V9M10 5V8M14 5V8M10 11H14" + if (key == "Unarchive") "M12 17V12M9 14L12 11L15 14" else mark
        // AppClone: two overlapping copies
        "ContentCopy","CallSplit","CallMerge" ->
            "M8 8H20V20H8ZM4 16V4H16" + listOf("", "M12 11V17M9 14H15", "M11 17L17 11", "M11 12H17M11 16H15")[f % 4]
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
        // LinkSouls
        "Forum","Chat","ChatBubble","ChatBubbleOutline","Message","QuestionAnswer" -> (if(f%2==0)"M3 4H21V18H10L4 21Z" else "M3 12Q3 4 12 4Q21 4 21 12Q21 19 12 19L5 21L6 17Q3 16 3 12Z")+listOf("","M8 11H16","M8 9H16M8 13H13","M9 11L11 13L15 9","M8 11H9M12 11H13M16 11H17","M10 9L15 11L10 14Z")[f/2]
        "Send" -> "M3 11L21 3L14 21L11 14ZM11 14L21 3"
        "Reply","Forward" -> if (key == "Reply") "M9 6L4 11L9 16M4 11H15Q20 11 20 18" else "M15 6L20 11L15 16M20 11H9Q4 11 4 18"
        "EmojiEmotions" -> circle(12,12,9) + "M8 10H9M15 10H16M8 15Q12 18 16 15"
        "DoneAll" -> "M2 13L6 17L13 6M10 17L12 19L22 6"
        "Call" -> "M5 3H9L11 9L8 11Q10 15 13 16L15 13L21 15V19Q21 21 19 21Q5 20 3 5Q3 3 5 3Z"
        "Mic" -> "M9 3H15V14Q15 17 12 17Q9 17 9 14ZM5 11Q5 19 12 19Q19 19 19 11M12 19V22"
        "Person","PersonAdd","GroupAdd","AccountCircle" ->
            circle(12,8,4) + "M4 21Q4 15 12 15Q20 15 20 21" + if (key.endsWith("Add")) "M18 3V9M15 6H21" else ""
        "Search" -> circle(10,10,6+f%3)+"M15 15L21 21"+listOf("","M7 10Q7 7 10 7","M8 10H12","M9 8L12 11")[f/3]
        // Installer / downloads
        "InstallMobile","Smartphone" -> "M7 2H17V22H7ZM10 19H14" + if (key == "InstallMobile") "M12 6V13M9 10L12 13L15 10" else mark
        "Download","FileDownload" -> "M12 3V15M7 10L12 15L17 10M4 19H20V21H4Z"
        "Upload","FileUpload","UploadFile" -> "M12 15V3M7 8L12 3L17 8M4 19H20V21H4Z"
        "Extension" -> "M9 3H15V7Q19 7 19 11Q19 15 15 15V21H9V15Q5 15 5 11Q5 7 9 7Z"
        "Shortcut","AddToHomeScreen","OpenInNew","OpenInBrowser" ->
            "M5 19V5H19M5 19L19 5M13 5H19V11" + if (key == "AddToHomeScreen") "M5 13H11" else ""
        // Cleaner
        "CleaningServices","AutoFixHigh" -> "M12 3L14 9L20 11L14 13L12 19L10 13L4 11L10 9ZM19 16L20 19L22 20L20 21L19 22" 
        "Delete","DeleteForever" -> "M4 7H20M9 7V4H15V7M6 7L7 21H17L18 7M10 11V17M14 11V17"
        "Brush" -> "M20 3Q14 4 11 9L7 13L11 17L15 13Q20 10 21 4ZM7 13L3 21Q8 21 11 17"
        // Editors and office
        "Edit","Create" -> "M4 20L5 15L16 4L20 8L9 19ZM14 6L18 10"
        "Description","InsertDriveFile","Notes","NoteAdd","MenuBook","Newspaper" -> doc
        "TableChart" -> "M3 4H21V20H3ZM3 9H21M3 15H21M9 4V20M15 4V20"
        "PictureAsPdf" -> "M6 3H15L19 7V21H6ZM9 17Q12 11 15 17M9 14H15"
        "TextFields","Title","FontDownload" -> "M4 6H20M12 6V20M8 20H16"
        "ContentCut" -> circle(6,7,3) + circle(6,17,3) + "M8 9L20 19M8 15L20 5"
        "ContentPaste" -> "M6 4H18V21H6ZM9 2H15V6H9Z" + mark
        "Image","Photo","PhotoLibrary","PermMedia","Wallpaper" ->
            "M3 5H21V19H3Z" + circle(9,10,2) + "M3 17L9 12L13 15L16 13L21 17"
        "Movie","Videocam","Slideshow","SmartDisplay" ->
            "M3 6H17V18H3ZM17 10L21 7V17L17 14" + if (key == "Movie") "M7 6V18M12 6V18" else ""
        "MusicNote","AudioFile" -> "M9 18V5L20 3V16" + circle(6,18,3) + circle(17,16,3)
        "VideoFile" -> doc + "M10 11L16 14L10 17Z"
        "CameraAlt" -> "M3 8H7L9 5H15L17 8H21V20H3Z" + circle(12,14,4)
        // Shortcuts, pins and marks
        "PushPin","OfflinePin" -> "M9 3H15V9L18 13H6L9 9ZM12 13V21"
        "Star","StarBorder" -> "M12 3L15 9L21 10L17 14L18 21L12 18L6 21L7 14L3 10L9 9Z"
        "Bookmark","Bookmarks","BookmarkAdd" -> "M6 3H18V21L12 16L6 21Z" + if (key == "BookmarkAdd") "M12 7V13M9 10H15" else mark
        "Label","Sell" -> "M3 3H12L21 12L12 21L3 12Z" + circle(8,8,2)
        "Tab" -> "M3 6H21V20H3ZM3 10H10"
        // Everyday actions
        "Add" -> "M12 4V20M4 12H20"
        "Check","Done" -> "M4 13L9 18L20 6"
        "CheckCircle" -> circle(12,12,9) + "M8 12L11 15L16 9"
        "Close","Cancel","Block" -> if (key == "Block") circle(12,12,9) + "M6 6L18 18" else "M5 5L19 19M19 5L5 19"
        "ArrowBack" -> "M20 12H5M10 6L4 12L10 18"
        "ArrowForward" -> "M4 12H19M14 6L20 12L14 18"
        "ArrowUpward" -> "M12 20V5M6 10L12 4L18 10"
        "ArrowDownward" -> "M12 4V19M6 14L12 20L18 14"
        "ChevronRight" -> "M9 5L16 12L9 19"
        "KeyboardArrowDown","ExpandMore" -> "M5 9L12 16L19 9"
        "KeyboardArrowUp","ExpandLess" -> "M5 15L12 8L19 15"
        "Share" -> circle(6,12,3) + circle(18,5,3) + circle(18,19,3) + "M8 10L16 6M8 14L16 18"
        "Cloud","CloudUpload","CloudDownload","CloudSync","CloudDone","CloudOff" ->
            "M7 19H17Q21 19 21 15Q21 11 17 10Q16 5 11 5Q6 5 5 10Q2 11 3 15Q3 19 7 19Z" +
                when (key) { "CloudUpload" -> "M12 16V10M9 12L12 9L15 12"; "CloudDownload" -> "M12 9V15M9 13L12 16L15 13"; "CloudDone" -> "M9 13L11 15L15 10"; else -> "" }
        "Backup","Restore","RestartAlt","Refresh","Sync","Autorenew","Repeat","RepeatOne" ->
            "M20 12A8 8 0 1 1 17 5M20 3V8H15" + if (key == "RepeatOne") "M12 9V15" else ""
        "Lock" -> "M6 11H18V21H6ZM9 11V7Q9 3 12 3Q15 3 15 7V11" + circle(12,16,2)
        "LockOpen" -> "M6 11H18V21H6ZM9 11V7Q9 3 12 3Q15 3 16 6" + circle(12,16,2)
        "Key","VpnKey","Password" -> circle(8,15,5) + "M12 11L20 3M17 6L20 9M14 9L17 12"
        "Fingerprint" -> "M12 4Q19 4 19 12Q19 18 16 21M12 8Q15 8 15 12Q15 17 13 20M8 10Q8 16 6 19M12 12V16"
        "Shield" -> "M12 3L20 5V12Q20 19 12 21Q4 19 4 12V5Z" + mark
        "Notifications","NotificationsActive","NotificationsNone" ->
            "M6 16V10Q6 4 12 4Q18 4 18 10V16L20 19H4ZM10 21Q12 22 14 21"
        "NotificationsOff" -> "M6 16V10Q6 4 12 4Q18 4 18 10V13M4 4L20 20M10 21Q12 22 14 21"
        "Language","Public" -> circle(12,12,9) + "M3 12H21M12 3Q7 12 12 21Q17 12 12 3"
        "Wifi","NetworkWifi1Bar","NetworkWifi2Bar","NetworkWifi3Bar","SignalWifi4Bar","WifiFind","WifiTethering","SettingsInputAntenna","Dns","Hub","NetworkPing","SignalCellularAlt","SignalCellularConnectedNoInternet4Bar" ->
            "M3 10Q12 3 21 10M6 14Q12 9 18 14M9 17Q12 15 15 17" + circle(12,20,1)
        "DataUsage","Speed" -> "M4 19Q4 6 12 5Q20 6 20 19M12 15L16 9" + circle(12,15,1)
        "Schedule","History","HourglassTop" ->
            if (key == "HourglassTop") "M6 3H18M6 21H18M8 3Q8 9 12 12Q16 9 16 3M8 21Q8 15 12 12Q16 15 16 21"
            else circle(12,12,9) + "M12 7V12L16 14"
        "Info" -> circle(12,12,9) + "M12 11V16M12 8H12"
        "Warning","Error","ErrorOutline" ->
            if (key == "Warning") "M12 3L22 20H2ZM12 10V15M12 18H12" else circle(12,12,9) + "M12 7V13M12 16H12"
        "Visibility" -> "M2 12Q6 5 12 5Q18 5 22 12Q18 19 12 19Q6 19 2 12Z" + circle(12,12,3)
        "VisibilityOff" -> "M3 3L21 21M6 7Q3 10 2 12Q6 19 12 19Q15 19 17 18M10 6Q12 5 12 5Q18 5 22 12"
        "MoreVert","DragIndicator" -> circle(12,5,1) + circle(12,12,1) + circle(12,19,1)
        "QrCodeScanner" -> "M4 8V4H8M16 4H20V8M20 16V20H16M8 20H4V16M7 7H11V11H7ZM14 7H17V10H14ZM7 14H10V17H7ZM14 14H17V17H14Z"
        "Computer" -> "M3 5H21V16H3ZM9 20H15M12 16V20"
        "Email" -> "M3 6H21V18H3ZM3 7L12 13L21 7"
        "Login" -> "M10 4H5V20H10M14 8L19 12L14 16M19 12H9"
        "Logout" -> "M14 4H19V20H14M10 8L5 12L10 16M5 12H15"
        "Save" -> "M5 3H17L20 6V21H5ZM8 3V9H16V3M8 21V14H16V21"
        "SelectAll","Deselect","Checkbox","RadioButtonUnchecked" ->
            "M4 4H20V20H4Z" + if (key == "RadioButtonUnchecked") circle(12,12,4) else "M8 12L11 15L16 9"
        "PlayArrow","PlayCircle" -> if (key == "PlayCircle") circle(12,12,9) + "M10 8L16 12L10 16Z" else "M7 4L20 12L7 20Z"
        "Pause" -> "M7 4V20M17 4V20"
        "SkipNext" -> "M5 5L15 12L5 19ZM18 5V19"
        "SkipPrevious" -> "M19 5L9 12L19 19ZM6 5V19"
        "ZoomIn","ZoomOut" -> circle(10,10,6) + "M15 15L21 21M7 10H13" + if (key == "ZoomIn") "M10 7V13" else ""
        "Sort" -> "M5 6H19M8 12H16M10 18H14"
        "SwapVert" -> "M8 4V20M5 7L8 4L11 7M16 20V4M13 17L16 20L19 17"
        "Layers" -> "M12 3L22 8L12 13L2 8ZM3 13L12 18L21 13M3 17L12 22L21 17"
        "Code" -> "M8 7L3 12L8 17M16 7L21 12L16 17M14 4L10 20"
        "Shop" -> "M4 8L6 3H18L20 8Q20 12 16 12Q12 12 12 8Q12 12 8 12Q4 12 4 8ZM6 12V21H18V12"
        "TouchApp" -> "M9 11V5Q9 3 11 3Q13 3 13 5V10M13 8Q15 6 16 8Q18 6 19 9L20 15Q20 21 14 21Q9 21 6 16L4 12Q3 10 5 9Q7 8 9 11"
        "Lightbulb","Psychology" -> circle(12,10,6) + "M9 19H15M10 22H14"
        "Bedtime" -> "M20 14Q16 20 9 19Q3 17 4 10Q5 4 11 3Q7 7 9 12Q11 17 20 14Z"
        "AirplanemodeActive" -> "M3 12L21 4L14 21L11 14ZM11 14L21 4"
        "AttachFile" -> "M20 12L12 20Q8 22 5 19Q2 16 5 13L14 4Q17 2 19 4Q21 7 18 10L10 18Q8 19 7 17"
        "Undo" -> "M8 6L4 10L8 14M4 10H15Q20 10 20 17"
        "Redo" -> "M16 6L20 10L16 14M20 10H9Q4 10 4 17"
        "ViewAgenda","ViewList","ViewModule","ViewCompact" ->
            "M4 5H20V10H4ZM4 14H20V19H4Z" + if (key == "ViewModule") "M12 5V19" else mark
        "Translate" -> "M4 5H13M8 3V5Q8 11 4 14M6 8Q9 12 13 14M13 21L17 11L21 21M15 17H19"
        else -> null
    }
}

private fun hueShift(color: Color, degrees: Float, lighten: Float = 0f): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(color.toArgb(), hsv)
    if (hsv[1] < 0.08f) return color
    hsv[0] = (hsv[0] + degrees + 360f) % 360f
    if (lighten != 0f) hsv[2] = (hsv[2] + lighten).coerceIn(0.15f, 1f)
    return Color(android.graphics.Color.HSVToColor((color.alpha * 255).toInt(), hsv))
}

private fun hexPath(cx: Float, cy: Float, r: Float): Path = Path().apply {
    for (i in 0 until 6) {
        val a = Math.PI / 3 * i - Math.PI / 2
        val x = cx + (r * cos(a)).toFloat()
        val y = cy + (r * sin(a)).toFloat()
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

@Composable
fun Icon(imageVector:ImageVector,contentDescription:String?,modifier:Modifier=Modifier,tint:Color=LocalContentColor.current) {
    val pack=LocalPack.current
    if(pack !in packNames.indices) {
        androidx.compose.material3.Icon(imageVector,contentDescription,modifier,tint)
        return
    }
    val drawing=packFamilyOf(pack)
    val family=drawing % 12
    val pen=packPenOf(pack)
    val look=LocalLook.current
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
    // Second ink for the colour families/pens, derived from the tint so white-on-colour
    // icons stay readable; Material You follows the theme accents instead.
    val second=when(drawing){
        18,37 -> hueShift(ink,150f)          // Neon / Cyber
        20,34 -> hueShift(ink,-55f)          // Gradient / Sunset
        21 -> hueShift(ink,120f)             // Duotone
        27,44 -> Color(0xFFC9930A)           // Royal / Gold
        28,36 -> hueShift(ink,70f)           // Nature / Forest
        29 -> hueShift(ink,190f)             // Space
        32 -> look.accent2                   // Material You
        35 -> hueShift(ink,45f)              // Ocean
        38,31 -> hueShift(ink,35f,0.12f)     // Pastel / Anime Soft
        39 -> hueShift(ink,160f)             // Candy
        40 -> hueShift(ink,-25f,-0.08f)      // Vintage
        45 -> hueShift(ink,25f,0.25f)        // Ice
        46 -> hueShift(ink,-35f)             // Fire
        else -> when(pen){9->hueShift(ink,150f);11,12,22->hueShift(ink,120f);else->ink}
    }
    val gradientBrush=Brush.linearGradient(listOf(ink,second),Offset(2f,2f),Offset(22f,22f))
    val useGradient=drawing==20||drawing==34||drawing==44||pen==11
    val rtl=imageVector.autoMirror && androidx.compose.ui.platform.LocalLayoutDirection.current==LayoutDirection.Rtl
    Canvas(modifier.size(24.dp).then(if(contentDescription==null) Modifier else Modifier.semantics { this.contentDescription=contentDescription;role=Role.Image })) {
        val unit=size.minDimension/24f
        withTransform({
            translate(size.width/2,size.height/2)
            scale(if(rtl) -unit else unit,unit,Offset.Zero)
            translate(-12f,-12f)
        }) {
            // The first 18 families retain their original glyphs, frames and pen weights.
            if (drawing in 12..17) {
                val rim = Stroke(width = 1.45f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                val center = Offset(12f,12f)
                when (drawing) {
                    12 -> drawCircle(ink,11f,center,style=rim)
                    13 -> drawRoundRect(ink,Offset(1f,1f),Size(22f,22f),CornerRadius(5f),style=rim)
                    14 -> drawPath(Path().apply {
                        moveTo(12f,1f); lineTo(22f,6f); lineTo(22f,18f)
                        lineTo(12f,23f); lineTo(2f,18f); lineTo(2f,6f); close()
                    },ink,style=rim)
                    15 -> repeat(4) { i -> rotate(i*90f,center) {
                        drawPath(Path().apply { moveTo(1f,7f); lineTo(1f,1f); lineTo(7f,1f) },ink,style=rim)
                    } }
                    16 -> repeat(2) { drawArc(ink,15f+180f*it,135f,false,Offset(1f,1f),Size(22f,22f),style=rim) }
                    17 -> drawLine(ink,Offset(4f,22f),Offset(20f,22f),2f,StrokeCap.Round)
                }
            }
            if (drawing >= 18) drawFamilyBackdrop(drawing, ink, second, gradientBrush)
            paths.forEach { (path,stock) ->
                val width=when(pen){1->2.8f;2->3f;4->2.6f;6->1.35f;7->1.95f;8->2.3f;9->2f;10->1.7f;11,12->2.1f;13->2f;14->3.1f;15->2.2f;16->1.8f;17->1.15f;18->3.3f;19->2.4f;20->1.9f;21->1.9f;22->2.5f;23->2.2f;else->1.85f}
                val cap=when(pen){1,8,15->StrokeCap.Butt;else->StrokeCap.Round}
                val dash=when(pen){
                    3->PathEffect.dashPathEffect(floatArrayOf(3.8f,2.3f))
                    7->PathEffect.dashPathEffect(floatArrayOf(.1f,2.65f))
                    15->PathEffect.dashPathEffect(floatArrayOf(2.2f,1.15f))
                    else->null
                }
                fun line(w:Float,alpha:Float=1f,color:Color=ink,brush:Brush?=null,effect:PathEffect?=dash) {
                    val style=Stroke(w,cap=cap,join=if(pen==1 || pen==8 || pen==15) StrokeJoin.Bevel else StrokeJoin.Round,pathEffect=effect)
                    if(brush!=null) drawPath(path,brush,alpha=alpha,style=style)
                    else drawPath(path,color,alpha=alpha,style=style)
                }
                fun fill(alpha:Float,color:Color=ink,brush:Brush?=null) {
                    if(brush!=null) drawPath(path,brush,alpha=alpha) else drawPath(path,color,alpha=alpha)
                }
                fun render() {
                    // Soft shadow (Soft 3D family/pen) and neon glow sit under everything.
                    if(drawing==22||pen==13) translate(1.15f,1.35f) {
                        if(stock) fill(.20f,Color.Black) else line(width,.20f,Color.Black)
                    }
                    if(drawing==18||drawing==37||pen==9) {
                        line(width+2.7f,.30f,second); line(width+1.25f,.45f,second)
                    }
                    if(pen==5) translate(1.55f,1.55f) {line(if(stock) 1f else 2f,.38f)}
                    if(pen==16||drawing==25||drawing==42) translate(.55f,-.45f) {line(width*.8f,.35f)}
                    if(stock) {
                        when {
                            useGradient -> fill(1f,brush=gradientBrush)
                            pen==12||drawing==21 -> { fill(.45f,second); }
                            pen==10||drawing==19 -> fill(.34f)
                            pen==19 -> fill(.12f)
                            pen==23 -> fill(1f)
                            else -> fill(when(pen){2,3,7->.25f;6,17->.42f;else->1f})
                        }
                    } else {
                        when {
                            pen==23 -> fill(.92f)
                            pen==12||drawing==21 -> fill(.30f,second)
                            pen==10||drawing==19 -> fill(.16f,Color.White)
                            drawing==31||drawing==38 -> fill(.14f,second)
                        }
                    }
                    if(pen==2 && !stock) {
                        drawContext.canvas.saveLayer(Rect(0f,0f,24f,24f),Paint())
                        line(width)
                        drawPath(path,Color.Black,style=Stroke(1f,cap=StrokeCap.Round,join=StrokeJoin.Round),blendMode=BlendMode.Clear)
                        drawContext.canvas.restore()
                    } else if(pen==19||pen==22) {
                        // Hollow / Double Line: two thin rails instead of one stroke.
                        line(width,1f)
                        drawContext.canvas.saveLayer(Rect(0f,0f,24f,24f),Paint())
                        line(width*.45f,1f,Color.Black,effect=null)
                        drawContext.canvas.restore()
                    } else if(pen==18) {
                        line(width,.50f); line(1.15f,1f)
                    } else {
                        line(
                            if(stock) when(pen){1->1.1f;2->.82f;3,7->1.1f;6,17->.65f;14->1.3f;else->.28f} else width,
                            brush=if(useGradient && !stock) gradientBrush else null
                        )
                    }
                    if(pen==20||drawing==29||drawing==39) {
                        listOf(Offset(19.5f,4.5f),Offset(4.5f,19.5f)).forEach { c ->
                            drawLine(second,Offset(c.x,c.y-1.8f),Offset(c.x,c.y+1.8f),1.1f,StrokeCap.Round)
                            drawLine(second,Offset(c.x-1.8f,c.y),Offset(c.x+1.8f,c.y),1.1f,StrokeCap.Round)
                        }
                    }
                }
                val sx=if(stock) listOf(1f,.83f,1.02f,.93f)[family%4] else 1f
                val sy=if(stock) listOf(1f,.86f,.94f)[family/4] else 1f
                withTransform({
                    when {
                        drawing in 12..17 -> {
                            if(drawing == 17) translate(0f,-1.6f)
                            val factor=if(drawing==17) .86f else .67f
                            scale(factor,factor,Offset(12f,12f))
                        }
                        drawing==26||drawing==33 -> scale(.94f,.94f,Offset(12f,12f))
                        drawing>=18 -> scale(.72f,.72f,Offset(12f,12f))
                    }
                    scale(sx,sy,Offset(12f,12f))
                    if(pen==4 || pen==8 || pen==21 || (stock && family>=8 && drawing<18)) {
                        val skew=when(pen){8->.18f;21->-.12f;else->-.17f}
                        transform(Matrix().apply {this[1,0]=skew;this[3,0]=-12*skew})
                    }
                    if(drawing==25||pen==16) rotate(-2.5f,Offset(12f,12f))
                }) {render()}
            }
        }
    }
}

/** Procedural backdrop for the appended drawing families (index 18 and up). */
private fun DrawScope.drawFamilyBackdrop(drawing: Int, ink: Color, second: Color, gradient: Brush) {
    val center = Offset(12f, 12f)
    val rim = Stroke(1.45f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    fun ring(color: Color, r: Float = 11f, w: Float = 1.45f, alpha: Float = 1f) =
        drawCircle(color, r, center, alpha = alpha, style = Stroke(w, cap = StrokeCap.Round))
    fun box(color: Color, alpha: Float = 1f, w: Float = 1.45f, corner: Float = 6f) =
        drawRoundRect(color, Offset(1f, 1f), Size(22f, 22f), CornerRadius(corner), alpha = alpha, style = Stroke(w, cap = StrokeCap.Round, join = StrokeJoin.Round))
    fun boxFill(color: Color, alpha: Float, corner: Float = 6f) =
        drawRoundRect(color, Offset(1f, 1f), Size(22f, 22f), CornerRadius(corner), alpha = alpha)
    when (drawing) {
        18 -> { box(second, .35f, 3.2f); box(second, 1f, 1.4f) }                       // Neon
        19 -> { boxFill(Color.White, .20f); box(Color.White, .65f, 1.2f) }              // Glass
        20 -> drawCircle(gradient, 11f, center, alpha = .28f)                           // Gradient
        21 -> {                                                                          // Duotone
            drawCircle(second, 8.5f, Offset(9f, 9f), alpha = .35f)
            drawCircle(ink, 8.5f, Offset(15f, 15f), alpha = .22f)
        }
        22 -> {                                                                          // Soft 3D
            drawRoundRect(Color.Black, Offset(2.4f, 3f), Size(20f, 20f), CornerRadius(7f), alpha = .16f)
            boxFill(ink, .10f, 7f); box(ink, .35f, 1.1f, 7f)
        }
        23 -> box(ink, 1f, 2.4f, 3f)                                                     // Bold Outline
        24 -> {                                                                          // Pixel
            drawRect(ink, Offset(1.5f, 1.5f), Size(21f, 21f), style = Stroke(1.8f, cap = StrokeCap.Butt, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f, 2f))))
            listOf(Offset(1.5f, 1.5f), Offset(19.5f, 1.5f), Offset(1.5f, 19.5f), Offset(19.5f, 19.5f))
                .forEach { drawRect(second, it, Size(3f, 3f)) }
        }
        25, 42 -> {                                                                      // Hand-drawn / Chalk
            ring(ink, 11f, 1.5f, .85f)
            drawArc(ink, 20f, 300f, false, Offset(2.2f, 1.6f), Size(20f, 20.6f), alpha = .4f, style = rim)
        }
        26, 33 -> Unit                                                                   // Minimal / Monochrome
        27 -> {                                                                          // Royal
            ring(second, 11f, 1.6f); ring(second, 9.4f, .9f, .8f)
            repeat(3) { i ->
                val x = 8.5f + i * 3.5f
                drawLine(second, Offset(x, 2.6f), Offset(x, .6f), 1.5f, StrokeCap.Round)
            }
        }
        28 -> {                                                                          // Nature
            ring(second, 11f, 1.3f, .8f)
            drawPath(Path().apply {
                moveTo(17f, 2f); quadraticBezierTo(22f, 3f, 21f, 8f); quadraticBezierTo(16f, 8f, 17f, 2f); close()
            }, second, alpha = .75f)
        }
        29 -> {                                                                          // Space
            rotate(-22f, center) {
                drawOval(second, Offset(1f, 6.5f), Size(22f, 11f), alpha = .8f, style = Stroke(1.2f))
            }
            drawCircle(second, 1.5f, Offset(20f, 5f))
        }
        30 -> repeat(4) { i -> rotate(i * 90f, center) {                                 // Gaming
            drawPath(Path().apply { moveTo(1f, 7f); lineTo(1f, 1f); lineTo(7f, 1f) }, second, style = Stroke(2f, cap = StrokeCap.Butt))
        } }
        31 -> {                                                                          // Anime Soft
            drawCircle(second, 11f, center, alpha = .22f); ring(second, 11f, 1.2f, .7f)
            drawCircle(Color.White, 1.7f, Offset(7.5f, 6.5f), alpha = .85f)
        }
        32 -> { boxFill(second, .22f, 8f); box(second, .45f, 1.1f, 8f) }                // Material You
        34 -> drawCircle(gradient, 11f, center, alpha = .34f)                           // Sunset
        35 -> {                                                                          // Ocean
            ring(second, 11f, 1.2f, .65f)
            repeat(2) { row ->
                val y = 18.5f + row * 2.6f
                drawPath(Path().apply {
                    moveTo(3f, y); cubicTo(7f, y - 2.4f, 10f, y + 2.4f, 13f, y)
                    cubicTo(16f, y - 2.4f, 18f, y + 2f, 21f, y)
                }, second, alpha = .8f, style = Stroke(1.3f, cap = StrokeCap.Round))
            }
        }
        36 -> {                                                                          // Forest
            drawPath(Path().apply {
                moveTo(12f, 1.5f); lineTo(19f, 12f); lineTo(15.5f, 12f); lineTo(20.5f, 20f)
                lineTo(3.5f, 20f); lineTo(8.5f, 12f); lineTo(5f, 12f); close()
            }, second, alpha = .28f)
        }
        37 -> {                                                                          // Cyber
            drawPath(hexPath(12f, 12f, 11f), second, alpha = .35f, style = Stroke(3f, join = StrokeJoin.Round))
            drawPath(hexPath(12f, 12f, 11f), second, style = Stroke(1.3f, join = StrokeJoin.Round))
            drawLine(second, Offset(3f, 12f), Offset(21f, 12f), .8f, alpha = .45f)
        }
        38 -> drawCircle(second, 11f, center, alpha = .30f)                             // Pastel
        39 -> {                                                                          // Candy
            drawCircle(second, 10.5f, center, alpha = .26f); ring(second, 10.5f, 1.4f, .9f)
            repeat(6) { i ->
                val a = i * Math.PI / 3
                drawCircle(ink, 1f, Offset(12f + (11.6f * cos(a)).toFloat(), 12f + (11.6f * sin(a)).toFloat()), alpha = .8f)
            }
        }
        40 -> { box(second, .8f, 1.2f, 2f); drawRoundRect(second, Offset(3f, 3f), Size(18f, 18f), CornerRadius(2f), alpha = .5f, style = Stroke(.9f)) } // Vintage
        41 -> {                                                                          // Blueprint
            box(second, .9f, 1.2f, 2f)
            repeat(3) { i ->
                val p = 6.5f + i * 5.5f
                drawLine(second, Offset(p, 1f), Offset(p, 23f), .7f, alpha = .30f)
                drawLine(second, Offset(1f, p), Offset(23f, p), .7f, alpha = .30f)
            }
        }
        43 -> {                                                                          // Ink
            drawArc(ink, -30f, 250f, false, Offset(1f, 1f), Size(22f, 22f), style = Stroke(2.6f, cap = StrokeCap.Round))
            drawArc(ink, 150f, 120f, false, Offset(2.6f, 2.6f), Size(18.8f, 18.8f), alpha = .45f, style = Stroke(1.2f, cap = StrokeCap.Round))
        }
        44 -> {                                                                          // Gold
            drawCircle(gradient, 10.8f, center, style = Stroke(2.1f))
            ring(second, 8.9f, .8f, .75f)
        }
        45 -> {                                                                          // Ice
            drawPath(hexPath(12f, 12f, 11f), second, style = Stroke(1.4f, join = StrokeJoin.Round))
            repeat(3) { i -> rotate(i * 60f, center) {
                drawLine(second, Offset(12f, 1.5f), Offset(12f, 4.5f), 1.2f, StrokeCap.Round)
            } }
        }
        46 -> drawPath(Path().apply {                                                    // Fire
            moveTo(12f, 1f); quadraticBezierTo(19f, 8f, 18f, 14f); quadraticBezierTo(17f, 21f, 12f, 22f)
            quadraticBezierTo(7f, 21f, 6f, 14f); quadraticBezierTo(6f, 8f, 9f, 5f); quadraticBezierTo(10f, 9f, 12f, 10f)
            quadraticBezierTo(12f, 5f, 12f, 1f); close()
        }, second, alpha = .30f)
        47 -> {                                                                          // Bubble
            ring(ink, 11f, 1.3f, .75f)
            drawArc(Color.White, 130f, 80f, false, Offset(3.5f, 3.5f), Size(17f, 17f), alpha = .9f, style = Stroke(1.8f, cap = StrokeCap.Round))
        }
        else -> ring(ink, 11f, 1.3f, .6f)
    }
}

private val previewIcons = listOf(
    Icons.Rounded.Home to "Home", Icons.Rounded.ContentCopy to "AppClone",
    Icons.Rounded.FolderZip to "LinkFiles", Icons.Rounded.Forum to "LinkSouls",
    Icons.Rounded.InstallMobile to "Installer", Icons.Rounded.CleaningServices to "Cleaner",
    Icons.Rounded.Edit to "Editor", Icons.Rounded.Description to "Office",
    Icons.Rounded.Shortcut to "Shortcut", Icons.Rounded.Link to "Links",
    Icons.Rounded.Folder to "Folders", Icons.Rounded.Settings to "Settings",
    Icons.Rounded.Search to "Search"
)

@Composable
fun PackPicker(prefs:Prefs,close:()->Unit) {
    val current=LocalPack.current.takeIf { it in packNames.indices } ?: -1
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("all") }
    var family by remember { mutableStateOf(-1) }
    fun apply(id: Int) {
        prefs.saveCustom("glyph.pack", id.toString())
        if (id >= 0) CatalogPrefs.pushRecent(prefs, "icon", id.toString())
    }
    val shown = remember(query, filter, family, prefs.custom("cat.fav.icon", ""), prefs.custom("cat.recent.icon", "")) {
        val base = packNames.indices.filter { family < 0 || packFamilyOf(it) == family }
        CatalogPrefs.filter(prefs, "icon", filter, query, base, { it.toString() }, { packNames[it] })
    }
    Dialog(onDismissRequest=close,properties=DialogProperties(usePlatformDefaultWidth=false)) {
        Surface(Modifier.fillMaxSize().systemBarsPadding().padding(10.dp),shape=RoundedCornerShape(24.dp)) {
            Column(Modifier.padding(16.dp)) {
                Text("App-wide icons",style=MaterialTheme.typography.headlineSmall)
                Text("${packFamilies.size} drawing families × ${packPens.size} pen styles = ${packNames.size} packs • tap to apply everywhere",
                    style=MaterialTheme.typography.bodySmall)
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
                    TextButton({apply(-1)}) {Text(if(current<0) "✓ Original" else "Original")}
                    Text(if (current >= 0) packNames[current] else "Original icons", style=MaterialTheme.typography.labelLarge)
                    Button(close) {Text("Done")}
                }
                // Live preview on the real feature icons, in the pack now in use.
                Surface(shape=RoundedCornerShape(18.dp),color=MaterialTheme.colorScheme.primaryContainer) {
                    Row(Modifier.fillMaxWidth().padding(horizontal=10.dp,vertical=10.dp),horizontalArrangement=Arrangement.SpaceBetween) {
                        previewIcons.take(7).forEach { (icon, label) ->
                            Column(horizontalAlignment=Alignment.CenterHorizontally) {
                                Icon(icon,label,Modifier.size(25.dp))
                                Text(label,fontSize=8.sp,maxLines=1)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                CatalogTools(query,{query=it},filter,{filter=it},
                    onShuffle={ apply(packNames.indices.random()) }, placeholder="Search family or pen")
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                    item { ToolPill(family < 0, { family = -1 }, label = { Text("All families") }) }
                    itemsIndexed(packFamilies) { i,name ->
                        ToolPill(family == i,{ family = if (family == i) -1 else i },label={Text(name)})
                    }
                }
                if (shown.isEmpty()) {
                    Text("No packs match. Clear the search or pick another family.",
                        Modifier.padding(vertical=16.dp), style=MaterialTheme.typography.bodyMedium)
                }
                LazyVerticalGrid(
                    GridCells.Adaptive(158.dp), Modifier.weight(1f),
                    contentPadding=PaddingValues(vertical=10.dp),
                    horizontalArrangement=Arrangement.spacedBy(10.dp),
                    verticalArrangement=Arrangement.spacedBy(10.dp)
                ) {
                    items(shown, key = { it }) { i ->
                        val cs=MaterialTheme.colorScheme
                        Box(
                            Modifier.clip(RoundedCornerShape(16.dp))
                                .background(if(current==i) cs.primaryContainer else cs.surfaceVariant.copy(alpha=.38f))
                                .border(if(current==i) 2.dp else 0.dp, if(current==i) cs.primary else Color.Transparent, RoundedCornerShape(16.dp))
                                .clickable{apply(i)}.padding(12.dp)
                        ) {
                            Column {
                                Text((if(current==i)"✓ " else "")+packNames[i],
                                    style=MaterialTheme.typography.titleSmall, fontWeight=FontWeight.SemiBold,
                                    modifier=Modifier.padding(end=28.dp))
                                CompositionLocalProvider(LocalPack provides i) {
                                    Row(Modifier.fillMaxWidth().padding(top=9.dp),horizontalArrangement=Arrangement.SpaceBetween) {
                                        previewIcons.take(6).forEach {(icon,_)->Icon(icon,null,Modifier.size(22.dp))}
                                    }
                                    Row(Modifier.fillMaxWidth().padding(top=6.dp),horizontalArrangement=Arrangement.SpaceBetween) {
                                        previewIcons.drop(6).take(6).forEach {(icon,_)->Icon(icon,null,Modifier.size(22.dp))}
                                    }
                                }
                            }
                            CatalogFavButton(prefs,"icon",i.toString(),Modifier.align(Alignment.TopEnd))
                        }
                    }
                }
            }
        }
    }
}
