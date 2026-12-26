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
import androidx.compose.ui.graphics.drawscope.clipPath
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

/**
 * Default app-wide icon pack for fresh installs: "Cabin · Sparkle"
 * (family 2 "Cabin" × pen 20 "Sparkle" = pack id 203). Only used when no
 * "glyph.pack" preference has been saved; any saved selection (including
 * -1 = Original) is preserved exactly.
 */
internal const val DEFAULT_PACK_ID = 203

/**
 * Smallest icon size (dp) at which family/pen decoration motifs are drawn.
 *
 * Badges and textures (a corner star, sun, sprinkles, a wave, …) are the
 * large-size identity of a pack. At everyday UI sizes — bottom bar, tiles,
 * search, list rows, all roughly 13–26dp — the same marks shrink into stray
 * specks on every unrelated icon, so below this size only the clean parts of
 * a pack render: silhouette shape, fill, rim and the glyph's pen treatment.
 * The pack picker previews above this size so a choice still shows the full
 * decorated look before it is applied.
 */
internal const val DECOR_MIN_DP = 30f

val LocalPack = compositionLocalOf { DEFAULT_PACK_ID }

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

// ---------------------------------------------------------------------------
// Pack design system (round-5 redesign).
//
// Every family is a distinct combination of silhouette shape, fill treatment,
// accent palette, badge motif, glyph scale and stroke weight; every pen is a
// distinct combination of stroke weight/cap/dash, fill treatment, layering
// effect and colour treatment. No two families (or pens) share the same
// combination, so neighbouring packs in the picker no longer look alike.
// Names, counts and saved pack ids are unchanged.
// ---------------------------------------------------------------------------

/** Shape ids for [shapePath]. */
private object Shape {
    const val OPEN = 0; const val ARCH = 1; const val SHARP = 2; const val SQUIRCLE = 3
    const val CIRCLE = 4; const val HEX = 5; const val DIAMOND = 6; const val SHIELD = 7
    const val BLOB = 8; const val OCTAGON = 9; const val LEAF = 10; const val HOUSE = 11
    const val DOME = 12; const val TRAPEZOID = 13; const val TICKET = 14; const val SCALLOP = 15
    const val FLAME = 16; const val PINE = 17; const val PILL = 18; const val STEPPED = 19
    const val WAVE = 20; const val TRIANGLE = 21; const val FRAME = 22; const val TALL = 23
}

/** Fill modes: 0 none, 1 accent tint, 2 accent gradient, 3 split halves, 4 glass white, 5 ink tint, 6 dark tile. */
private data class FamilySpec(
    val shape: Int,
    val accent: Color,
    val accent2: Color,
    val fillMode: Int = 1,
    val fillAlpha: Float = 0.16f,
    val rimMode: Int = 1,           // 0 none, 1 accent, 2 ink, 3 gradient, 4 dashed accent, 5 double accent, 6 white, 7 glow accent, 8 dashed white
    val rimWidth: Float = 1.4f,
    val badge: Int = 0,
    val scale: Float = 0.72f,
    val strokeMul: Float = 1f,
    val rotate: Float = 0f,
    val bevel: Boolean = false,
    val darkColor: Color = Color(0xFF0F172A)
)

private fun c(hex: Long) = Color(hex)

/** One spec per family, in [packFamilies] order. */
private val familySpecs = listOf(
    // 0 Cottage — warm arch, sun badge
    FamilySpec(Shape.ARCH, c(0xFFD97706), c(0xFFF59E0B), badge = 4, scale = 0.70f),
    // 1 Loft — sharp slate square, riveted corners, bevelled joins
    FamilySpec(Shape.SHARP, c(0xFF475569), c(0xFF94A3B8), fillAlpha = 0.12f, rimMode = 2, badge = 37, bevel = true, strokeMul = 1.05f),
    // 2 Cabin — open and undecorated (the chosen default look): no tile, no badge motif,
    // just a larger clean glyph; the green accent arrives through the pen treatment.
    FamilySpec(Shape.OPEN, c(0xFF15803D), c(0xFF84CC16), fillMode = 0, rimMode = 0, scale = 0.92f, strokeMul = 1.05f),
    // 3 City — tall tower slab, window dots
    FamilySpec(Shape.TALL, c(0xFF0284C7), c(0xFF38BDF8), fillAlpha = 0.15f, badge = 5, scale = 0.68f, bevel = true),
    // 4 Courtyard — double terracotta ring
    FamilySpec(Shape.CIRCLE, c(0xFFC2410C), c(0xFFF97316), fillAlpha = 0.12f, rimMode = 5, badge = 1, scale = 0.70f),
    // 5 Studio — violet→pink gradient squircle, play badge
    FamilySpec(Shape.SQUIRCLE, c(0xFF7C3AED), c(0xFFEC4899), fillMode = 2, fillAlpha = 0.30f, rimMode = 0, badge = 36),
    // 6 Dome — teal dome, crescent badge
    FamilySpec(Shape.DOME, c(0xFF0F766E), c(0xFF2DD4BF), badge = 6, scale = 0.70f),
    // 7 Terrace — sage trapezoid, step lines
    FamilySpec(Shape.TRAPEZOID, c(0xFF65A30D), c(0xFFA3E635), fillAlpha = 0.15f, badge = 7, scale = 0.70f),
    // 8 Duplex — split indigo/amber halves
    FamilySpec(Shape.SQUIRCLE, c(0xFF4F46E5), c(0xFFF59E0B), fillMode = 3, fillAlpha = 0.30f, badge = 8),
    // 9 Chalet — rust peaked triangle, snow cap
    FamilySpec(Shape.TRIANGLE, c(0xFFB45309), c(0xFFDC2626), fillAlpha = 0.13f, badge = 9, scale = 0.66f),
    // 10 Gallery — double gold frame, corner ticks
    FamilySpec(Shape.FRAME, c(0xFFA16207), c(0xFFEAB308), fillAlpha = 0.08f, rimMode = 5, badge = 10, scale = 0.68f, bevel = true),
    // 11 Harbor — navy wave-bottom tile, anchor badge
    FamilySpec(Shape.WAVE, c(0xFF1E40AF), c(0xFF06B6D4), fillAlpha = 0.14f, badge = 11, scale = 0.70f),
    // 12 Halo — glowing amber ring, sparkle
    FamilySpec(Shape.CIRCLE, c(0xFFF59E0B), c(0xFFFDE68A), fillAlpha = 0.10f, rimMode = 7, rimWidth = 2.2f, badge = 2, scale = 0.68f),
    // 13 Stamp — scalloped rose seal, postmark arc, slight tilt
    FamilySpec(Shape.SCALLOP, c(0xFFE11D48), c(0xFFFB7185), fillAlpha = 0.12f, rimMode = 4, badge = 38, scale = 0.68f, rotate = -2f),
    // 14 Prism — gradient hexagon with facet lines
    FamilySpec(Shape.HEX, c(0xFF8B5CF6), c(0xFF06B6D4), fillMode = 2, fillAlpha = 0.38f, badge = 16, scale = 0.68f),
    // 15 Focus — open corner brackets + dashed reticle
    FamilySpec(Shape.OPEN, c(0xFF0891B2), c(0xFF22D3EE), fillMode = 0, rimMode = 0, badge = 17, scale = 0.66f),
    // 16 Orbit — open, tilted orbit ring with planet
    FamilySpec(Shape.OPEN, c(0xFF6366F1), c(0xFFA5B4FC), fillMode = 0, rimMode = 0, badge = 12, scale = 0.68f),
    // 17 Underline — open, raised glyph over a brush underline
    FamilySpec(Shape.OPEN, c(0xFF059669), c(0xFF34D399), fillMode = 0, rimMode = 0, badge = 13, scale = 0.80f),
    // 18 Neon — near-black tile, magenta glow rim, bolt badge, white glyph
    FamilySpec(Shape.SQUIRCLE, c(0xFFFF2E88), c(0xFF00E5FF), fillMode = 6, fillAlpha = 0.94f, rimMode = 7, rimWidth = 1.8f, badge = 14, scale = 0.70f, darkColor = c(0xFF111827)),
    // 19 Glass — frosted white squircle, diagonal shine
    FamilySpec(Shape.SQUIRCLE, c(0xFF38BDF8), c(0xFFE0F2FE), fillMode = 4, fillAlpha = 0.42f, rimMode = 1, badge = 15),
    // 20 Gradient — full violet→pink disc, gradient glyph
    FamilySpec(Shape.CIRCLE, c(0xFF7C3AED), c(0xFFEC4899), fillMode = 2, fillAlpha = 0.50f, rimMode = 0),
    // 21 Duotone — blue/orange split disc
    FamilySpec(Shape.CIRCLE, c(0xFF2563EB), c(0xFFF97316), fillMode = 3, fillAlpha = 0.38f, rimMode = 0),
    // 22 Soft 3D — lifted squircle with drop shadow + top highlight
    FamilySpec(Shape.SQUIRCLE, c(0xFF64748B), c(0xFFA5B4FC), fillAlpha = 0.18f),
    // 23 Bold Outline — heavy ink frame, square stud
    FamilySpec(Shape.FRAME, c(0xFF111827), c(0xFF6B7280), fillMode = 0, rimMode = 2, rimWidth = 3f, badge = 40, scale = 0.66f, strokeMul = 1.15f, bevel = true),
    // 24 Pixel — stepped green tile, dashed rim, corner pixels
    FamilySpec(Shape.STEPPED, c(0xFF16A34A), c(0xFF84CC16), fillAlpha = 0.12f, rimMode = 4, badge = 41, scale = 0.68f, bevel = true, strokeMul = 1.05f),
    // 25 Hand-drawn — wobbly brown blob, double offset rim, squiggle
    FamilySpec(Shape.BLOB, c(0xFF92400E), c(0xFFF59E0B), fillAlpha = 0.10f, badge = 42, scale = 0.70f, rotate = -2f, strokeMul = 0.95f),
    // 26 Minimal — open, hairline-weight glyph, single dot
    FamilySpec(Shape.OPEN, c(0xFF6B7280), c(0xFF9CA3AF), fillMode = 0, rimMode = 0, badge = 43, scale = 0.94f, strokeMul = 0.72f),
    // 27 Royal — double gold ring, crown ticks
    FamilySpec(Shape.CIRCLE, c(0xFFB8860B), c(0xFFFDE68A), fillAlpha = 0.14f, rimMode = 5, badge = 18, scale = 0.66f),
    // 28 Nature — green leaf with vein
    FamilySpec(Shape.LEAF, c(0xFF16A34A), c(0xFF4ADE80), fillAlpha = 0.20f, badge = 19, scale = 0.66f),
    // 29 Space — deep-navy disc, stars + orbit, white glyph
    FamilySpec(Shape.CIRCLE, c(0xFF818CF8), c(0xFFF472B6), fillMode = 6, fillAlpha = 0.94f, badge = 20, scale = 0.70f, darkColor = c(0xFF0B1026)),
    // 30 Gaming — magenta octagon, corner plus marks
    FamilySpec(Shape.OCTAGON, c(0xFFD946EF), c(0xFF22D3EE), fillAlpha = 0.14f, rimWidth = 2f, badge = 21, scale = 0.68f, bevel = true),
    // 31 Anime Soft — pink blob, heart badge, soft highlight
    FamilySpec(Shape.BLOB, c(0xFFEC4899), c(0xFFFBCFE8), fillAlpha = 0.28f, badge = 3, scale = 0.70f),
    // 32 Material You — theme-accent squircle (accent overridden from the look)
    FamilySpec(Shape.SQUIRCLE, c(0xFF6750A4), c(0xFFE8DEF8), fillAlpha = 0.34f, rimMode = 0, badge = 45),
    // 33 Monochrome — ink-tinted sharp tile, checker stud, no colour at all
    FamilySpec(Shape.SHARP, c(0xFF111827), c(0xFF6B7280), fillMode = 5, fillAlpha = 0.16f, rimMode = 2, badge = 33, strokeMul = 1.1f),
    // 34 Sunset — orange→pink disc, horizon line + sun arc
    FamilySpec(Shape.CIRCLE, c(0xFFF97316), c(0xFFEC4899), fillMode = 2, fillAlpha = 0.52f, rimMode = 0, badge = 23),
    // 35 Ocean — blue gradient wave tile, white wave lines
    FamilySpec(Shape.WAVE, c(0xFF0369A1), c(0xFF22D3EE), fillMode = 2, fillAlpha = 0.42f, rimMode = 0, badge = 24, scale = 0.70f),
    // 36 Forest — pine-tree silhouette
    FamilySpec(Shape.PINE, c(0xFF166534), c(0xFF4ADE80), fillMode = 1, fillAlpha = 0.30f, scale = 0.62f),
    // 37 Cyber — dark hexagon, cyan glow, scanline, white glyph
    FamilySpec(Shape.HEX, c(0xFF00E5FF), c(0xFFFF2E88), fillMode = 6, fillAlpha = 0.94f, rimMode = 7, rimWidth = 1.6f, badge = 34, scale = 0.68f, bevel = true, darkColor = c(0xFF0A0F1E)),
    // 38 Pastel — lavender disc, thick soft rim, light stroke
    FamilySpec(Shape.CIRCLE, c(0xFFA78BFA), c(0xFFF9A8D4), fillAlpha = 0.34f, rimWidth = 2.4f, badge = 44, strokeMul = 0.9f),
    // 39 Candy — pink blob, sprinkles, playful tilt
    FamilySpec(Shape.BLOB, c(0xFFDB2777), c(0xFF38BDF8), fillAlpha = 0.24f, badge = 25, scale = 0.70f, rotate = 2f),
    // 40 Vintage — sepia double frame, corner ornaments
    FamilySpec(Shape.FRAME, c(0xFF92400E), c(0xFFD6C7A8), fillAlpha = 0.18f, rimMode = 5, badge = 26, scale = 0.68f),
    // 41 Blueprint — blue tile, white grid, dashed white rim, white glyph
    FamilySpec(Shape.SHARP, c(0xFF93C5FD), c(0xFFFFFFFF), fillMode = 6, fillAlpha = 0.94f, rimMode = 8, badge = 22, scale = 0.70f, bevel = true, darkColor = c(0xFF1E40AF)),
    // 42 Chalk — slate board, dashed chalk rim, dust, white glyph
    FamilySpec(Shape.SHARP, c(0xFFFDE68A), c(0xFFFFFFFF), fillMode = 6, fillAlpha = 0.94f, rimMode = 8, badge = 35, scale = 0.70f, rotate = -1f, darkColor = c(0xFF263238)),
    // 43 Ink — open, heavy glyph inside a brush arc with splatter
    FamilySpec(Shape.OPEN, c(0xFF312E81), c(0xFF6366F1), fillMode = 0, rimMode = 0, badge = 27, scale = 0.78f, strokeMul = 1.2f, rotate = -1f),
    // 44 Gold — gradient gold ring, gem badge
    FamilySpec(Shape.CIRCLE, c(0xFFD4AF37), c(0xFFF59E0B), fillAlpha = 0.16f, rimMode = 3, rimWidth = 2.6f, badge = 28, scale = 0.68f),
    // 45 Ice — pale hexagon, snow ticks
    FamilySpec(Shape.HEX, c(0xFF38BDF8), c(0xFFE0F2FE), fillAlpha = 0.22f, badge = 29, scale = 0.68f),
    // 46 Fire — flame silhouette, inner flame
    FamilySpec(Shape.FLAME, c(0xFFEA580C), c(0xFFFACC15), fillAlpha = 0.32f, badge = 30, scale = 0.62f),
    // 47 Bubble — clear ring, big highlight arc, baby bubble
    FamilySpec(Shape.CIRCLE, c(0xFF0EA5E9), c(0xFFA5F3FC), fillAlpha = 0.10f, badge = 31, scale = 0.70f)
)

/** Pen stroke widths in [packPens] order; caps/dashes/effects are applied per pen in [Icon]. */
private val penWidths = floatArrayOf(
    1.85f, 2.9f, 2.0f, 1.9f, 2.7f, 1.9f, 1.25f, 2.15f, 2.4f,   // Monoline..Chisel
    1.9f, 1.6f, 2.2f, 1.9f, 2.0f, 3.4f, 2.3f, 1.7f, 0.95f,      // Neon..Hairline
    3.4f, 2.7f, 1.9f, 1.9f, 3.2f, 2.2f                            // Ribbon..Stamped
)

private fun rrPath(l: Float, t: Float, r: Float, b: Float, rad: Float): Path = Path().apply {
    moveTo(l + rad, t); lineTo(r - rad, t)
    arcTo(Rect(r - 2 * rad, t, r, t + 2 * rad), -90f, 90f, false)
    lineTo(r, b - rad)
    arcTo(Rect(r - 2 * rad, b - 2 * rad, r, b), 0f, 90f, false)
    lineTo(l + rad, b)
    arcTo(Rect(l, b - 2 * rad, l + 2 * rad, b), 90f, 90f, false)
    lineTo(l, t + rad)
    arcTo(Rect(l, t, l + 2 * rad, t + 2 * rad), 180f, 90f, false)
    close()
}

private fun polyPath(points: List<Pair<Float, Float>>): Path = Path().apply {
    points.forEachIndexed { i, (x, y) -> if (i == 0) moveTo(x, y) else lineTo(x, y) }
    close()
}

/** Silhouette for a family shape id, drawn in the 24×24 icon box. Null for open families. */
private fun shapePath(shape: Int): Path? = when (shape) {
    Shape.OPEN -> null
    Shape.ARCH -> Path().apply {
        moveTo(3.5f, 22.5f); lineTo(3.5f, 12f)
        arcTo(Rect(3.5f, 3.5f, 20.5f, 20.5f), 180f, 180f, false)
        lineTo(20.5f, 22.5f); close()
    }
    Shape.SHARP -> rrPath(1.5f, 1.5f, 22.5f, 22.5f, 2.5f)
    Shape.SQUIRCLE -> rrPath(1.2f, 1.2f, 22.8f, 22.8f, 7.5f)
    Shape.CIRCLE -> Path().apply { addOval(Rect(1.2f, 1.2f, 22.8f, 22.8f)) }
    Shape.HEX -> hexPath(12f, 12f, 11f)
    Shape.DIAMOND -> polyPath(listOf(12f to 1f, 23f to 12f, 12f to 23f, 1f to 12f))
    Shape.SHIELD -> Path().apply {
        moveTo(12f, 1.5f); lineTo(21f, 4f); lineTo(21f, 12f)
        quadraticBezierTo(21f, 19f, 12f, 22.5f); quadraticBezierTo(3f, 19f, 3f, 12f)
        lineTo(3f, 4f); close()
    }
    Shape.BLOB -> Path().apply {
        moveTo(12f, 1.6f)
        cubicTo(18.5f, 1.2f, 22.8f, 6f, 22.4f, 12f)
        cubicTo(22f, 18.5f, 17.5f, 22.6f, 11.5f, 22.3f)
        cubicTo(5.5f, 22f, 1.4f, 18f, 1.8f, 11.5f)
        cubicTo(2.2f, 5.5f, 6f, 2f, 12f, 1.6f); close()
    }
    Shape.OCTAGON -> polyPath(listOf(
        7.5f to 1.5f, 16.5f to 1.5f, 22.5f to 7.5f, 22.5f to 16.5f,
        16.5f to 22.5f, 7.5f to 22.5f, 1.5f to 16.5f, 1.5f to 7.5f))
    Shape.LEAF -> Path().apply {
        moveTo(20.5f, 3.5f)
        quadraticBezierTo(21f, 15f, 12f, 20f); quadraticBezierTo(6f, 22.5f, 3.5f, 20.5f)
        quadraticBezierTo(3f, 9f, 12f, 4f); quadraticBezierTo(17f, 2f, 20.5f, 3.5f); close()
    }
    Shape.HOUSE -> polyPath(listOf(12f to 1.5f, 22f to 10f, 20.5f to 22.5f, 3.5f to 22.5f, 2f to 10f))
    Shape.DOME -> Path().apply {
        moveTo(2.5f, 21.5f); lineTo(2.5f, 13f)
        arcTo(Rect(2.5f, 3.5f, 21.5f, 22.5f), 180f, 180f, false)
        lineTo(21.5f, 21.5f); close()
    }
    Shape.TRAPEZOID -> polyPath(listOf(5.5f to 3.5f, 18.5f to 3.5f, 22.5f to 20.5f, 1.5f to 20.5f))
    Shape.TICKET -> Path().apply {
        moveTo(3f, 3f); lineTo(21f, 3f); lineTo(21f, 9.5f)
        arcTo(Rect(18.5f, 9.5f, 23.5f, 14.5f), -90f, -180f, false)
        lineTo(21f, 21f); lineTo(3f, 21f); lineTo(3f, 14.5f)
        arcTo(Rect(0.5f, 9.5f, 5.5f, 14.5f), 90f, -180f, false)
        close()
    }
    Shape.SCALLOP -> Path().apply {
        for (i in 0..60) {
            val a = i * Math.PI / 30
            val r = 10.4 + 0.75 * cos(12 * a)
            val x = 12f + (r * cos(a)).toFloat(); val y = 12f + (r * sin(a)).toFloat()
            if (i == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }
    Shape.FLAME -> Path().apply {
        moveTo(12f, 1f); quadraticBezierTo(19f, 8f, 18f, 14f); quadraticBezierTo(17f, 21f, 12f, 22.5f)
        quadraticBezierTo(7f, 21f, 6f, 14f); quadraticBezierTo(6f, 8f, 9f, 5f); quadraticBezierTo(10f, 9f, 12f, 10f)
        quadraticBezierTo(12f, 5f, 12f, 1f); close()
    }
    Shape.PINE -> polyPath(listOf(
        12f to 1.5f, 18.5f to 11f, 15.5f to 11f, 20.5f to 19f, 13.8f to 19f,
        13.8f to 22.5f, 10.2f to 22.5f, 10.2f to 19f, 3.5f to 19f, 8.5f to 11f, 5.5f to 11f))
    Shape.PILL -> rrPath(4f, 1.2f, 20f, 22.8f, 8f)
    Shape.STEPPED -> polyPath(listOf(
        6f to 1.5f, 18f to 1.5f, 18f to 4.5f, 21f to 4.5f, 21f to 7.5f, 22.5f to 7.5f,
        22.5f to 16.5f, 21f to 16.5f, 21f to 19.5f, 18f to 19.5f, 18f to 22.5f, 6f to 22.5f,
        6f to 19.5f, 3f to 19.5f, 3f to 16.5f, 1.5f to 16.5f, 1.5f to 7.5f, 3f to 7.5f,
        3f to 4.5f, 6f to 4.5f))
    Shape.WAVE -> Path().apply {
        moveTo(4.5f, 2f); lineTo(19.5f, 2f)
        quadraticBezierTo(22f, 2f, 22f, 5f); lineTo(22f, 18f)
        cubicTo(18f, 21.5f, 15f, 17.5f, 12f, 20.5f)
        cubicTo(9f, 23.5f, 6f, 19.5f, 2f, 21f)
        lineTo(2f, 5f); quadraticBezierTo(2f, 2f, 4.5f, 2f); close()
    }
    Shape.TRIANGLE -> polyPath(listOf(12f to 2f, 22.5f to 21.5f, 1.5f to 21.5f))
    Shape.FRAME -> rrPath(1.5f, 1.5f, 22.5f, 22.5f, 4f)
    Shape.TALL -> rrPath(4.5f, 1.5f, 19.5f, 22.5f, 3f)
    else -> null
}

private fun star4(cx: Float, cy: Float, r: Float): Path = Path().apply {
    moveTo(cx, cy - r); quadraticBezierTo(cx, cy, cx + r, cy)
    quadraticBezierTo(cx, cy, cx, cy + r); quadraticBezierTo(cx, cy, cx - r, cy)
    quadraticBezierTo(cx, cy, cx, cy - r); close()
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
    val spec=familySpecs[drawing]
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
    // Dark-tile families carry a white glyph so the tile itself can be the colour statement;
    // every other family keeps the caller's tint as the glyph ink (selection/semantic colour).
    val darkTile=spec.fillMode==6
    val glyphInk=if(darkTile) Color.White else ink
    val accent=when(drawing){
        32 -> look.accent2                       // Material You follows the theme
        33 -> ink                                // Monochrome: no colour, ever
        else -> spec.accent
    }
    val accent2=when(drawing){
        32 -> look.accent
        33 -> ink
        else -> spec.accent2
    }
    val familyGradient=Brush.linearGradient(listOf(accent,accent2),Offset(2f,2f),Offset(22f,22f))
    val penGradient=Brush.linearGradient(listOf(glyphInk,accent,hueShift(accent,55f)),Offset(3f,3f),Offset(21f,21f))
    val glyphGradient=pen==11 || drawing==20   // Gradient pen / Gradient family
    val rtl=imageVector.autoMirror && androidx.compose.ui.platform.LocalLayoutDirection.current==LayoutDirection.Rtl
    Canvas(modifier.size(24.dp).then(if(contentDescription==null) Modifier else Modifier.semantics { this.contentDescription=contentDescription;role=Role.Image })) {
        val unit=size.minDimension/24f
        // Decoration motifs only where they can read as design, not specks (see DECOR_MIN_DP).
        val decorated=size.minDimension/density>=DECOR_MIN_DP
        // Offset ghost layers (echo/twin/sketch/…) pull in at small sizes so the glyph
        // stays crisp instead of doubling into a blur.
        val ghost=if(decorated) 1f else .55f
        withTransform({
            translate(size.width/2,size.height/2)
            scale(if(rtl) -unit else unit,unit,Offset.Zero)
            translate(-12f,-12f)
        }) {
            drawFamilyBackdrop(drawing,spec,ink,accent,accent2,familyGradient,decorated)
            paths.forEachIndexed { pathIndex,(path,stock) ->
                val width=penWidths[pen]*spec.strokeMul
                val cap=when(pen){1,8,15->StrokeCap.Butt;else->StrokeCap.Round}
                val join=if(spec.bevel || pen==1 || pen==8 || pen==15) StrokeJoin.Bevel else StrokeJoin.Round
                val dash=when(pen){
                    3->PathEffect.dashPathEffect(floatArrayOf(3.8f,2.3f))       // Stitch
                    7->PathEffect.dashPathEffect(floatArrayOf(.1f,2.65f))       // Beads
                    15->PathEffect.dashPathEffect(floatArrayOf(2.2f,1.15f))     // Pixel
                    else->null
                }
                fun line(w:Float,alpha:Float=1f,color:Color=glyphInk,brush:Brush?=null,effect:PathEffect?=dash) {
                    val style=Stroke(w,cap=cap,join=join,pathEffect=effect)
                    if(brush!=null) drawPath(path,brush,alpha=alpha,style=style)
                    else drawPath(path,color,alpha=alpha,style=style)
                }
                fun fill(alpha:Float,color:Color=glyphInk,brush:Brush?=null) {
                    if(brush!=null) drawPath(path,brush,alpha=alpha) else drawPath(path,color,alpha=alpha)
                }
                fun hollow(w:Float,clearW:Float,color:Color) {
                    drawContext.canvas.saveLayer(Rect(0f,0f,24f,24f),Paint())
                    line(w,1f,color,effect=null)
                    drawPath(path,Color.Black,style=Stroke(clearW,cap=StrokeCap.Round,join=StrokeJoin.Round),blendMode=BlendMode.Clear)
                    drawContext.canvas.restore()
                }
                fun render() {
                    // --- under-layers: shadow / glow / echo / twin / sketch ghosts ---
                    if(pen==13) { // Soft 3D pen: drop shadow + top-left highlight
                        translate(1.15f*ghost,1.35f*ghost) { if(stock) fill(.22f,Color.Black) else line(width,.22f,Color.Black) }
                        if(decorated) translate(-.55f,-.55f) { line(width*.55f,.45f,Color.White,effect=null) }
                    }
                    if(pen==9) { // Neon glow, tighter at small sizes so it stays a halo, not a blob
                        line(width+2.8f*ghost,.28f,accent,effect=null); line(width+1.3f*ghost,.45f,accent,effect=null)
                    }
                    if(pen==5) translate(1.6f*ghost,1.6f*ghost) { if(stock) fill(.40f,accent) else line(width*.85f,.45f,accent) }   // Echo
                    if(pen==2) translate(1.05f*ghost,1.05f*ghost) { line(width*.8f,.55f,accent,effect=null) }                        // Twin parallel copy
                    if(pen==16) { // Sketch: two jittered ghost strokes
                        translate(.5f*ghost,-.4f*ghost) { line(width*.85f,.40f,effect=null) }
                        translate(-.45f*ghost,.4f*ghost) { line(width*.85f,.30f,accent,effect=null) }
                    }
                    if(pen==4) translate(-.55f*ghost,.55f*ghost) { line(width*1.12f,.32f,accent,effect=null) }  // Brush under-stroke
                    if(pen==8) translate(.75f*ghost,-.75f*ghost) { line(width*.7f,.55f,accent,effect=null) }    // Chisel edge light
                    if(pen==6 && decorated && pathIndex==0) { // Draft: dashed construction circle behind the glyph
                        drawCircle(accent,10.6f,Offset(12f,12f),alpha=.45f,
                            style=Stroke(.8f,cap=StrokeCap.Round,pathEffect=PathEffect.dashPathEffect(floatArrayOf(2.4f,1.8f))))
                    }
                    // --- fill treatment ---
                    if(stock) {
                        when {
                            glyphGradient -> fill(1f,brush=penGradient)
                            pen==12||drawing==21 -> fill(.55f,accent)               // Duotone
                            pen==10 -> fill(.32f,Color.White)                       // Glass
                            pen==18 -> { fill(.45f,accent); fill(.88f) }            // Ribbon tint under ink
                            pen==19||pen==22 -> fill(.08f)                          // Hollow / Double Line
                            pen==3||pen==7||pen==17 -> fill(.30f)                   // Stitch / Beads / Hairline
                            pen==6||pen==16 -> fill(.38f)                           // Draft / Sketch
                            pen==15 -> fill(.60f)                                   // Pixel
                            else -> fill(.94f)
                        }
                    } else {
                        when {
                            glyphGradient -> fill(.30f,brush=penGradient)
                            pen==23 -> fill(.92f)                                   // Stamped solid
                            pen==1 -> fill(.55f)                                    // Block
                            pen==14 -> fill(.35f)                                   // Bold
                            pen==8 -> fill(.45f)                                    // Chisel
                            pen==12||drawing==21 -> fill(.38f,accent)               // Duotone
                            pen==10 -> fill(.30f,Color.White)                       // Glass
                            pen==18 -> fill(.20f,accent)                            // Ribbon wash
                            pen==15 -> fill(.32f)                                   // Pixel
                            pen==4||pen==13 -> fill(.20f)                           // Brush / Soft 3D
                            pen==3||pen==7||pen==16||pen==20||pen==21 -> fill(.14f)
                            pen==6 -> fill(.12f)
                            drawing==31||drawing==38 -> fill(.16f,accent)
                        }
                    }
                    // --- main stroke ---
                    val stockW=when(pen){1->1.2f;14->1.5f;17->.6f;6->.7f;else->.95f}
                    when(pen) {
                        19 -> if(stock) line(1.5f) else hollow(width,width*.52f,glyphInk)          // Hollow rails
                        22 -> if(stock) { line(1.6f,1f,accent,effect=null); line(.8f) }            // Double Line: accent outer, ink inner
                              else { hollow(width,width*.68f,accent); line(1.05f) }
                        18 -> { line(width,.48f,accent,effect=null); line(1.25f) }                  // Ribbon band + ink core
                        else -> line(
                            if(stock) stockW else width,
                            brush=if(glyphGradient && !stock) penGradient else null
                        )
                    }
                    // --- pen badge over the glyph: large sizes only, once per icon
                    // (not once per path), so it never reads as a stray mark ---
                    if(decorated && pathIndex==0) when(pen) {
                        20 -> drawPath(star4(19.8f,4.2f,2.2f),accent) // Sparkle: one four-point star
                        21 -> { // Wave: accent wave sweeping under the glyph
                            drawPath(Path().apply {
                                moveTo(3f,21f); cubicTo(6.5f,18.6f,9.5f,23.4f,13f,21f)
                                cubicTo(16.5f,18.6f,19f,22.6f,21.5f,20.6f)
                            },accent,style=Stroke(1.5f,cap=StrokeCap.Round))
                        }
                        15 -> listOf(Offset(1.6f,1.6f),Offset(19.6f,1.6f),Offset(1.6f,19.6f),Offset(19.6f,19.6f))
                            .forEach { drawRect(accent,it,Size(2.8f,2.8f)) }                        // Pixel corners
                        10 -> drawLine(Color.White,Offset(5f,8f),Offset(9f,4f),1.3f,StrokeCap.Round,alpha=.75f) // Glass shine
                        23 -> drawCircle(accent,1.15f,Offset(20f,20f),alpha=.9f)                    // Stamped ink blot
                    }
                }
                val sx=if(stock) listOf(1f,.9f,1.02f,.95f)[family%4] else 1f
                val sy=if(stock) listOf(1f,.92f,.96f)[family/4] else 1f
                withTransform({
                    if(drawing==17) translate(0f,-1.7f)
                    scale(spec.scale*sx,spec.scale*sy,Offset(12f,12f))
                    val rot=spec.rotate+when(pen){16->-2.5f;23->1.5f;else->0f}
                    if(rot!=0f) rotate(rot,Offset(12f,12f))
                    val skew=when(pen){4->-.17f;8->.18f;21->-.06f;else->0f}
                    if(skew!=0f) transform(Matrix().apply {this[1,0]=skew;this[3,0]=-12*skew})
                }) {render()}
            }
            if(decorated) drawFamilyBadge(drawing,spec,ink,accent,accent2)
        }
    }
}

/**
 * Silhouette, fill, rim and under-glyph motifs for a family. The silhouette,
 * fill and rim are the family's identity at every size; the under-glyph
 * texture motifs and offset second rims only draw when [decorated] (large
 * icons), where they read as texture instead of noise behind the glyph.
 */
private fun DrawScope.drawFamilyBackdrop(drawing: Int, spec: FamilySpec, ink: Color, accent: Color, accent2: Color, gradient: Brush, decorated: Boolean) {
    val center=Offset(12f,12f)
    val shape=shapePath(spec.shape)
    if(shape!=null) {
        if(drawing==22 && decorated) translate(1.1f,1.5f) { drawPath(shape,Color.Black,alpha=.18f) } // Soft 3D lift
        when(spec.fillMode) {
            1 -> drawPath(shape,accent,alpha=spec.fillAlpha)
            2 -> drawPath(shape,gradient,alpha=spec.fillAlpha)
            3 -> { // split halves, clipped to the silhouette
                clipPath(shape) {
                    drawRect(accent,Offset(0f,0f),Size(12f,24f),alpha=spec.fillAlpha)
                    drawRect(accent2,Offset(12f,0f),Size(12f,24f),alpha=spec.fillAlpha)
                }
            }
            4 -> drawPath(shape,Color.White,alpha=spec.fillAlpha)
            5 -> drawPath(shape,ink,alpha=spec.fillAlpha)
            6 -> drawPath(shape,spec.darkColor,alpha=spec.fillAlpha)
        }
        if(drawing==22 && decorated) drawArc(Color.White,180f,120f,false,Offset(3f,3f),Size(18f,18f),alpha=.55f,style=Stroke(1.4f,cap=StrokeCap.Round))
        if(drawing==25 && decorated) translate(.65f,-.55f) { // Hand-drawn second wobbly rim
            drawPath(shape,accent,alpha=.40f,style=Stroke(1.1f,cap=StrokeCap.Round,join=StrokeJoin.Round))
        }
        val rimStyle=Stroke(spec.rimWidth,cap=StrokeCap.Round,
            join=if(spec.bevel) StrokeJoin.Bevel else StrokeJoin.Round,
            pathEffect=when(spec.rimMode){4,8->PathEffect.dashPathEffect(floatArrayOf(3f,2f));else->null})
        when(spec.rimMode) {
            1 -> drawPath(shape,accent,style=rimStyle)
            2 -> drawPath(shape,ink,style=rimStyle)
            3 -> drawPath(shape,gradient,style=rimStyle)
            4 -> drawPath(shape,accent,style=rimStyle)
            5 -> { drawPath(shape,accent,style=rimStyle)
                   withTransform({ scale(.84f,.84f,center) }) {
                       drawPath(shape,accent,alpha=.65f,style=Stroke(.9f,cap=StrokeCap.Round,join=StrokeJoin.Round))
                   } }
            6 -> drawPath(shape,Color.White,alpha=.85f,style=rimStyle)
            7 -> { drawPath(shape,accent,alpha=.30f,style=Stroke(spec.rimWidth+2.6f,cap=StrokeCap.Round,join=StrokeJoin.Round))
                   drawPath(shape,accent,style=rimStyle) }
            8 -> drawPath(shape,Color.White,alpha=.80f,style=rimStyle)
        }
    }
    // Under-glyph motifs (clipped to the silhouette where one exists), large sizes only.
    if(!decorated) return
    fun motif(block: DrawScope.() -> Unit) { if(shape!=null) clipPath(shape) { block() } else this.block() }
    when(spec.badge) {
        7 -> motif { repeat(3) { i -> // Terrace steps
            val y=17.5f+i*2.2f; drawLine(accent,Offset(3f+i*2.5f,y),Offset(21f-i*2.5f,y),1.2f,StrokeCap.Round,alpha=.75f) } }
        8 -> motif { drawLine(Color.White,Offset(12f,1f),Offset(12f,23f),1.1f,alpha=.55f) } // Duplex divider
        9 -> motif { drawPath(Path().apply { // Chalet snow cap
            moveTo(8.5f,8.6f); lineTo(12f,2.4f); lineTo(15.5f,8.6f)
            quadraticBezierTo(13.8f,7.2f,12f,8.6f); quadraticBezierTo(10.2f,7.2f,8.5f,8.6f); close()
        },Color.White,alpha=.85f) }
        15 -> motif { drawPath(polyPath(listOf(2f to 14f,14f to 2f,19f to 2f,2f to 19f)),Color.White,alpha=.38f) } // Glass shine
        16 -> motif { // Prism facets
            drawLine(Color.White,Offset(12f,1f),Offset(12f,23f),1f,alpha=.55f)
            drawLine(Color.White,Offset(2f,7f),Offset(22f,17f),1f,alpha=.40f)
            drawLine(Color.White,Offset(22f,7f),Offset(2f,17f),1f,alpha=.40f) }
        19 -> motif { drawPath(Path().apply { moveTo(5f,19f); quadraticBezierTo(11f,11f,19f,5f) },
            accent,alpha=.80f,style=Stroke(1.3f,cap=StrokeCap.Round)) } // Nature vein
        22 -> motif { repeat(3) { i -> val p=6.5f+i*5.5f // Blueprint grid
            drawLine(Color.White,Offset(p,1f),Offset(p,23f),.7f,alpha=.32f)
            drawLine(Color.White,Offset(1f,p),Offset(23f,p),.7f,alpha=.32f) } }
        23 -> motif { // Sunset horizon + sun
            drawArc(Color.White,180f,180f,false,Offset(6.5f,10.5f),Size(11f,11f),alpha=.80f,style=Stroke(1.5f,cap=StrokeCap.Round))
            drawLine(Color.White,Offset(2f,16f),Offset(22f,16f),1.3f,StrokeCap.Round,alpha=.70f) }
        24 -> motif { repeat(2) { row -> val y=17.5f+row*3f // Ocean waves
            drawPath(Path().apply { moveTo(2f,y); cubicTo(6f,y-2.6f,9f,y+2.6f,13f,y); cubicTo(17f,y-2.6f,19f,y+2.2f,22f,y) },
                Color.White,alpha=.85f,style=Stroke(1.4f,cap=StrokeCap.Round)) } }
        30 -> motif { drawPath(Path().apply { // Fire inner flame
            moveTo(12f,10f); quadraticBezierTo(16f,14f,15f,18f); quadraticBezierTo(14f,21.5f,12f,22f)
            quadraticBezierTo(10f,21.5f,9f,18f); quadraticBezierTo(9f,14f,12f,10f); close()
        },accent2,alpha=.55f) }
        33 -> motif { repeat(2) { r -> repeat(2) { col -> // Monochrome checker stud
            if((r+col)%2==0) drawRect(ink,Offset(17.5f+col*2.4f,17.5f+r*2.4f),Size(2.4f,2.4f),alpha=.75f) } } }
        34 -> motif { drawLine(accent,Offset(2f,12f),Offset(22f,12f),.9f,alpha=.50f) } // Cyber scanline
    }
}

/** Over-glyph badge motif for a family. Only called for large icons (see [DECOR_MIN_DP]). */
private fun DrawScope.drawFamilyBadge(drawing: Int, spec: FamilySpec, ink: Color, accent: Color, accent2: Color) {
    val center=Offset(12f,12f)
    when(spec.badge) {
        1 -> drawCircle(accent,1.6f,Offset(19.8f,4.2f))
        2 -> drawPath(star4(19.8f,4.2f,2.4f),accent)
        3 -> { drawPath(Path().apply { // Anime heart
                moveTo(19.6f,7.6f); cubicTo(16.8f,5.2f,17.2f,2.2f,19.6f,3.8f)
                cubicTo(22f,2.2f,22.4f,5.2f,19.6f,7.6f); close() },accent)
               drawCircle(Color.White,1.5f,Offset(6.8f,5.8f),alpha=.80f) }
        4 -> { drawCircle(accent,1.9f,Offset(19.5f,4.5f)) // Cottage sun + rays
               repeat(4) { i -> val a=i*Math.PI/2+Math.PI/4
                   drawLine(accent,Offset(19.5f+(2.7f*cos(a)).toFloat(),4.5f+(2.7f*sin(a)).toFloat()),
                       Offset(19.5f+(3.7f*cos(a)).toFloat(),4.5f+(3.7f*sin(a)).toFloat()),1.1f,StrokeCap.Round) } }
        5 -> repeat(3) { i -> drawCircle(accent,1.05f,Offset(17.2f,5.5f+i*3.4f),alpha=.90f) } // City windows
        6 -> drawPath(Path().apply { // Dome crescent
                moveTo(20.6f,2.6f); quadraticBezierTo(16.8f,3.4f,17.4f,7f)
                quadraticBezierTo(19.4f,5.6f,20.6f,2.6f); close() },accent)
        10 -> repeat(4) { i -> rotate(i*90f,center) { // Gallery corner ticks
                drawPath(Path().apply { moveTo(2.2f,6.5f); lineTo(2.2f,2.2f); lineTo(6.5f,2.2f) },
                    accent,style=Stroke(1.7f,cap=StrokeCap.Butt)) } }
        11 -> { drawCircle(accent,1.5f,Offset(19.6f,4.4f),style=Stroke(1.3f)) // Harbor anchor ring + stem
                drawLine(accent,Offset(19.6f,5.9f),Offset(19.6f,9.2f),1.3f,StrokeCap.Round)
                drawPath(Path().apply { moveTo(17.4f,7.6f); quadraticBezierTo(19.6f,10.4f,21.8f,7.6f) },
                    accent,style=Stroke(1.3f,cap=StrokeCap.Round)) }
        12 -> { rotate(-22f,center) { drawOval(accent,Offset(1f,6.5f),Size(22f,11f),alpha=.85f,style=Stroke(1.25f)) } // Orbit
                drawCircle(accent2,1.9f,Offset(20.2f,4.6f)) }
        13 -> { drawPath(Path().apply { moveTo(4f,21.6f); quadraticBezierTo(12f,23.2f,20f,21.2f) },
                    accent,style=Stroke(2.4f,cap=StrokeCap.Round)) // Underline brush stroke
                drawCircle(accent2,1.2f,Offset(20.8f,20.4f)) }
        14 -> drawPath(polyPath(listOf(20.5f to 1.8f,17.6f to 6.4f,19.8f to 6.4f,17.9f to 10.6f,22.2f to 5.4f,19.9f to 5.4f)),accent2) // Neon bolt
        17 -> { repeat(4) { i -> rotate(i*90f,center) { // Focus brackets
                    drawPath(Path().apply { moveTo(1.4f,7.5f); lineTo(1.4f,1.4f); lineTo(7.5f,1.4f) },
                        accent,style=Stroke(2f,cap=StrokeCap.Butt)) } }
                drawCircle(accent,10.9f,center,alpha=.45f,style=Stroke(.9f,pathEffect=PathEffect.dashPathEffect(floatArrayOf(2.2f,2.2f)))) }
        18 -> repeat(3) { i -> val x=8.2f+i*3.8f // Royal crown ticks, kept inside the icon box
                drawLine(accent,Offset(x,4.2f),Offset(x,1.7f),1.8f,StrokeCap.Round)
                drawCircle(accent,1.05f,Offset(x,1.7f)) }
        20 -> { drawPath(star4(5.2f,4.8f,1.7f),Color.White) // Space stars
                drawPath(star4(19.4f,7.5f,1.3f),accent2)
                drawCircle(Color.White,.8f,Offset(18.6f,17.8f))
                rotate(-22f,center) { drawOval(accent,Offset(2.5f,7.5f),Size(19f,9f),alpha=.70f,style=Stroke(1.1f)) } }
        21 -> repeat(4) { i -> val x=if(i%2==0) 3.6f else 20.4f; val y=if(i<2) 3.6f else 20.4f // Gaming plus marks
                drawLine(accent2,Offset(x-1.6f,y),Offset(x+1.6f,y),1.4f,StrokeCap.Butt)
                drawLine(accent2,Offset(x,y-1.6f),Offset(x,y+1.6f),1.4f,StrokeCap.Butt) }
        25 -> listOf(Offset(4.5f,5f),Offset(19.5f,4.5f),Offset(21f,13f),Offset(4f,16f),Offset(9f,21f),Offset(17f,20f))
            .forEachIndexed { i,p -> drawLine(if(i%2==0) accent else accent2, // Candy sprinkles
                Offset(p.x-1.3f,p.y-1.3f),Offset(p.x+1.3f,p.y+1.3f),1.5f,StrokeCap.Round) }
        26 -> repeat(4) { i -> rotate(i*90f,center) { // Vintage corner ornament
                drawCircle(accent,1.25f,Offset(3.6f,3.6f))
                drawArc(accent,0f,90f,false,Offset(2.4f,2.4f),Size(4.6f,4.6f),alpha=.75f,style=Stroke(1f,cap=StrokeCap.Round)) } }
        27 -> { drawArc(accent,-35f,245f,false,Offset(1f,1f),Size(22f,22f),style=Stroke(2.7f,cap=StrokeCap.Round)) // Ink brush arc
                drawArc(accent2,150f,115f,false,Offset(2.8f,2.8f),Size(18.4f,18.4f),alpha=.55f,style=Stroke(1.2f,cap=StrokeCap.Round))
                listOf(Offset(21f,17f),Offset(19.4f,20.6f),Offset(22.2f,13.8f))
                    .forEach { drawCircle(accent,1f,it,alpha=.85f) } }
        28 -> drawPath(polyPath(listOf(19.8f to 1.6f,22.2f to 4.6f,19.8f to 8f,17.4f to 4.6f)),accent) // Gold gem
        29 -> repeat(3) { i -> rotate(i*60f,center) { // Ice snow ticks
                drawLine(accent,Offset(12f,1.2f),Offset(12f,4.6f),1.3f,StrokeCap.Round)
                drawLine(accent,Offset(10.8f,2.2f),Offset(12f,3.4f),1.1f,StrokeCap.Round)
                drawLine(accent,Offset(13.2f,2.2f),Offset(12f,3.4f),1.1f,StrokeCap.Round) } }
        31 -> { drawArc(Color.White,125f,85f,false,Offset(3.6f,3.6f),Size(16.8f,16.8f),alpha=.95f,style=Stroke(1.9f,cap=StrokeCap.Round)) // Bubble highlight
                drawCircle(accent,2.5f,Offset(20.2f,3.8f),alpha=.55f,style=Stroke(1.2f)) }
        35 -> listOf(Offset(4.6f,5.2f),Offset(19.8f,4.6f),Offset(5.4f,19.6f),Offset(19.2f,19.8f),Offset(12f,3.4f))
            .forEach { drawCircle(Color.White,.75f,it,alpha=.75f) } // Chalk dust
        36 -> drawPath(polyPath(listOf(18.2f to 2.6f,22.2f to 5.2f,18.2f to 7.8f)),Color.White,alpha=.95f) // Studio play
        37 -> listOf(Offset(3.8f,3.8f),Offset(20.2f,3.8f),Offset(3.8f,20.2f),Offset(20.2f,20.2f))
            .forEach { drawCircle(accent,1.05f,it) } // Loft rivets
        38 -> drawArc(accent,-20f,190f,false,Offset(13.5f,1f),Size(9.5f,9.5f),alpha=.85f,style=Stroke(1.2f,cap=StrokeCap.Round)) // Stamp postmark
        40 -> drawRect(ink,Offset(18.6f,2.2f),Size(3f,3f)) // Bold Outline stud
        41 -> listOf(Offset(2.2f,2.2f),Offset(19f,2.2f),Offset(2.2f,19f),Offset(19f,19f))
            .forEach { drawRect(accent,it,Size(2.8f,2.8f)) } // Pixel corners
        42 -> drawPath(Path().apply { moveTo(15f,21.6f); quadraticBezierTo(17f,19.8f,19f,21.6f)
                quadraticBezierTo(20.6f,23f,22f,21.4f) },accent,style=Stroke(1.4f,cap=StrokeCap.Round)) // Hand-drawn squiggle
        43 -> drawCircle(accent,1.35f,Offset(12f,21.8f)) // Minimal dot
        44 -> repeat(3) { i -> drawCircle(accent2,1.15f,Offset(16.8f+i*2.4f,3.4f+i*1.1f),alpha=.95f) } // Pastel soft dots
        45 -> { drawCircle(accent2,3.1f,Offset(19.6f,19.6f)) // Material You corner disc
                drawCircle(accent,1.25f,Offset(19.6f,19.6f)) }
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
                // Sized above DECOR_MIN_DP so the pack's decoration motifs show here,
                // even though everyday UI sizes render the same pack clean.
                Surface(shape=RoundedCornerShape(18.dp),color=MaterialTheme.colorScheme.primaryContainer) {
                    Row(Modifier.fillMaxWidth().padding(horizontal=10.dp,vertical=10.dp),horizontalArrangement=Arrangement.SpaceBetween) {
                        previewIcons.take(7).forEach { (icon, label) ->
                            Column(horizontalAlignment=Alignment.CenterHorizontally) {
                                Icon(icon,label,Modifier.size(34.dp))
                                Text(label,fontSize=8.sp,maxLines=1)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                com.blacklabs.linkbin.ui.settings.AutoChangeBar(prefs,"icons")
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
                                // Fewer, larger previews (above DECOR_MIN_DP) so each card
                                // shows the pack's real decorated look, motifs included.
                                CompositionLocalProvider(LocalPack provides i) {
                                    Row(Modifier.fillMaxWidth().padding(top=9.dp),horizontalArrangement=Arrangement.SpaceBetween) {
                                        previewIcons.take(4).forEach {(icon,_)->Icon(icon,null,Modifier.size(32.dp))}
                                    }
                                    Row(Modifier.fillMaxWidth().padding(top=6.dp),horizontalArrangement=Arrangement.SpaceBetween) {
                                        previewIcons.drop(4).take(4).forEach {(icon,_)->Icon(icon,null,Modifier.size(32.dp))}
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
