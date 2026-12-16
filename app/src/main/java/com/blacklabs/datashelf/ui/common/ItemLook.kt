package com.blacklabs.datashelf.ui.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.blacklabs.datashelf.data.Prefs
import com.blacklabs.datashelf.ui.theme.LocalLook

/** How link cards, favicons and folders look (Settings → Links & folders look). */
data class ItemLook(
    val corner: Dp = 20.dp,
    val card: String = "theme",          // theme, glass, solid, outline, tinted
    val compact: Boolean = false,
    val favicon: String = "rounded",     // rounded, circle, square
    val folderStyle: String = "colorful", // colorful, mono, outline
    val folderIcon: Dp = 40.dp
)

val LocalItemLook = staticCompositionLocalOf { ItemLook() }

fun itemLookFrom(p: Prefs) = ItemLook(p.linkCorner.dp, p.linkCardStyle, p.linkDensity == "compact", p.faviconShape, p.folderStyle, p.folderIconSize.dp)

@Composable
fun itemShape(): Shape = RoundedCornerShape(LocalItemLook.current.corner)

@Composable
fun itemContainer(selected: Boolean): Color {
    val cs = MaterialTheme.colorScheme
    val look = LocalLook.current
    if (selected) return cs.primaryContainer
    return when (LocalItemLook.current.card) {
        "glass" -> if (look.dark) Color.White.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.62f)
        "outline" -> Color.Transparent
        "tinted" -> cs.primaryContainer.copy(alpha = 0.45f)
        "solid" -> cs.surfaceContainer
        else -> if (look.style.name == "GLASS" || look.style.name == "SUNSET") Color.White.copy(alpha = 0.72f) else cs.surfaceContainer
    }
}

@Composable
fun itemBorder(): BorderStroke? {
    val cs = MaterialTheme.colorScheme
    return when (LocalItemLook.current.card) {
        "outline" -> BorderStroke(1.2.dp, cs.outline.copy(alpha = 0.5f))
        "glass" -> BorderStroke(1.dp, Color.White.copy(alpha = if (LocalLook.current.dark) 0.15f else 0.9f))
        else -> BorderStroke(1.dp, cs.outline.copy(alpha = 0.12f))
    }
}

@Composable
fun faviconShape(size: Dp): Shape = when (LocalItemLook.current.favicon) {
    "circle" -> CircleShape
    "square" -> RoundedCornerShape(size / 10)
    else -> RoundedCornerShape(size / 4)
}
