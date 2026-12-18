package com.blacklabs.datashelf.ui.nav

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.blacklabs.datashelf.R
import com.blacklabs.datashelf.ui.theme.LocalLook

object SoulsBarIcon {
    var style by mutableStateOf("logo")
    val options = listOf("heart" to "Heart", "duo" to "Duo", "orbit" to "Orbit", "bolt" to "Spark",
        "send" to "Plane", "icon" to "Chat", "logo" to "Selected logo")
}

@Composable
fun SoulMark(modifier: Modifier, style: String = SoulsBarIcon.style, tint: Color = MaterialTheme.colorScheme.primary,
             tile: Boolean = false, label: String = "LinkSouls") {
    val look = LocalLook.current
    if (style == "logo") {
        Image(painterResource(com.blacklabs.datashelf.ui.souls.currentSoulLogo()), label, modifier.clip(RoundedCornerShape(28)))
        return
    }
    val ink = if (tile) Color.White else tint
    val bg = if (tile) Modifier.clip(RoundedCornerShape(32)).background(
        Brush.linearGradient(listOf(look.accent2, look.accent, lerp(look.accent, Color.Black, .25f)))) else Modifier
    Box(modifier.then(bg).semantics { contentDescription = label }, contentAlignment = Alignment.Center) {
        val inner = Modifier.fillMaxSize(if (tile) .74f else 1f)
        when (style) {
            "icon" -> Icon(Icons.Rounded.Forum, null, inner, ink)
            "send" -> Icon(Icons.Rounded.NearMe, null, inner, ink)
            "bolt" -> Icon(Icons.Rounded.Bolt, null, inner, ink)
            "orbit" -> Icon(Icons.Rounded.AllInclusive, null, inner, ink)
            "duo" -> {
                Icon(Icons.Rounded.ChatBubble, null, Modifier.fillMaxSize(.69f).align(Alignment.TopStart), ink.copy(alpha=.56f))
                Icon(Icons.Rounded.Favorite, null, Modifier.fillMaxSize(.69f).align(Alignment.BottomEnd), ink)
            }
            else -> Canvas(inner) {
                val d = size.minDimension
                val bubble = Path().apply {
                    moveTo(.25f*d,.79f*d)
                    cubicTo(-.12f*d,.53f*d,.09f*d,.07f*d,.50f*d,.07f*d)
                    cubicTo(1.13f*d,.07f*d,1.03f*d,.94f*d,.43f*d,.85f*d)
                    lineTo(.17f*d,.95f*d); close()
                }
                drawPath(bubble,ink,style=Stroke(.083f*d,join=StrokeJoin.Round))
                val heart = Path().apply {
                    moveTo(.50f*d,.68f*d)
                    cubicTo(.04f*d,.38f*d,.38f*d,.18f*d,.50f*d,.36f*d)
                    cubicTo(.62f*d,.18f*d,.96f*d,.38f*d,.50f*d,.68f*d)
                    close()
                }
                drawPath(heart,ink)
            }
        }
    }
}

internal fun alternateIcon(key: String, set: String): ImageVector? {
    if (set != "play" && set != "studio") return null
    val play = set == "play"
    return when (key) {
        "home" -> if (play) Icons.Rounded.Cottage else Icons.Rounded.Dashboard
        "vault" -> if (play) Icons.Rounded.Bookmarks else Icons.Rounded.Language
        "files" -> if (play) Icons.Rounded.SnippetFolder else Icons.Rounded.FolderOpen
        "apps" -> if (play) Icons.Rounded.Games else Icons.Rounded.Apps
        "tools" -> if (play) Icons.Rounded.AutoAwesome else Icons.Rounded.Construction
        "office" -> if (play) Icons.Rounded.EditNote else Icons.Rounded.Article
        "media" -> if (play) Icons.Rounded.Movie else Icons.Rounded.Collections
        "bins" -> if (play) Icons.Rounded.ShoppingBasket else Icons.Rounded.Inventory2
        "tags" -> if (play) Icons.Rounded.Sell else Icons.Rounded.Label
        "backup" -> if (play) Icons.Rounded.CloudDone else Icons.Rounded.CloudUpload
        "settings" -> if (play) Icons.Rounded.Palette else Icons.Rounded.Tune
        else -> null
    }
}
