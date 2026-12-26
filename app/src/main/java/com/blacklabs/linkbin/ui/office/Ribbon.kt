package com.blacklabs.linkbin.ui.office

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.blacklabs.linkbin.ui.common.Icon

/**
 * LinkBin's own desktop-office chrome: an accent title bar, a tabbed ribbon of
 * grouped icon+label commands, and (in ZoomKit) an accent status bar. The
 * layout follows the familiar Windows office pattern — title bar, ribbon tabs,
 * command groups with captions underneath, grey canvas, status bar — while the
 * colours, icons and shapes are LinkBin's, not any vendor's artwork.
 */
object OfficePalette {
    val Word = Color(0xFF3B5BDB)
    val Excel = Color(0xFF1F7A4D)
    val Pdf = Color(0xFFB23A48)
    val Canvas = Color(0xFFD8DCE2)
    val CanvasDark = Color(0xFF565B63)
    val Chrome = Color(0xFFF1F2F4)
    val ChromeBorder = Color(0xFFD2D6DC)
    val RibbonBody = Color(0xFFFFFFFF)
    val Ink = Color(0xFF24272E)
    val Muted = Color(0xFF6A7078)
    val Hover = Color(0xFFE9EDF5)
}

/** Accent title bar: back, app badge, document name + save state, quick actions. */
@Composable
fun OfficeTitleBar(
    accent: Color,
    badge: ImageVector,
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    onTitleClick: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit
) {
    CompositionLocalProvider(LocalContentColor provides Color.White) {
        Row(
            Modifier.fillMaxWidth().background(accent).padding(horizontal = 2.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
            Box(
                Modifier.size(30.dp).clip(RoundedCornerShape(7.dp)).background(Color.White.copy(alpha = 0.20f)),
                contentAlignment = Alignment.Center
            ) { Icon(badge, null, Modifier.size(18.dp), tint = Color.White) }
            Spacer(Modifier.width(8.dp))
            Column(
                Modifier.weight(1f).then(
                    if (onTitleClick != null) Modifier.clickable(onClick = onTitleClick) else Modifier
                )
            ) {
                Text(title, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, color = Color.White.copy(alpha = 0.85f), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            actions()
        }
    }
}

/**
 * Tabbed ribbon. The first tab may be "File" (accent-filled, like a backstage
 * entry). Tapping the active tab collapses/expands the command strip; the
 * chevron at the right of the tab row does the same, so on a phone the ribbon
 * never has to cover half the screen.
 */
@Composable
fun Ribbon(
    tabs: List<String>,
    selected: String,
    onSelect: (String) -> Unit,
    accent: Color,
    collapsed: Boolean,
    onCollapsedChange: (Boolean) -> Unit,
    tools: @Composable RowScope.() -> Unit
) {
    Column(Modifier.fillMaxWidth().background(OfficePalette.Chrome)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier.weight(1f).horizontalScroll(rememberScrollState()).padding(start = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.forEach { tab ->
                    val active = tab == selected
                    val isFile = tab == "File"
                    Box(
                        Modifier
                            .background(if (isFile) accent else if (active && !collapsed) OfficePalette.RibbonBody else Color.Transparent)
                            .clickable {
                                if (active && !isFile) onCollapsedChange(!collapsed)
                                else { onSelect(tab); onCollapsedChange(false) }
                            }
                            .padding(horizontal = 14.dp, vertical = 7.dp)
                    ) {
                        Text(
                            tab, fontSize = 13.sp,
                            fontWeight = if (active || isFile) FontWeight.SemiBold else FontWeight.Normal,
                            color = when {
                                isFile -> Color.White
                                active -> accent
                                else -> OfficePalette.Ink
                            }
                        )
                    }
                }
            }
            IconButton(onClick = { onCollapsedChange(!collapsed) }, modifier = Modifier.size(36.dp)) {
                Icon(
                    if (collapsed) Icons.Rounded.ExpandMore else Icons.Rounded.ExpandLess,
                    if (collapsed) "Show ribbon" else "Hide ribbon",
                    tint = OfficePalette.Muted
                )
            }
        }
        if (!collapsed) {
            Row(
                Modifier.fillMaxWidth().background(OfficePalette.RibbonBody)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 4.dp, vertical = 3.dp),
                verticalAlignment = Alignment.Top
            ) { tools() }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(OfficePalette.ChromeBorder))
    }
}

/** A named command group: commands on top, caption underneath, divider after. */
@Composable
fun RowScope.RibbonGroup(label: String, content: @Composable RowScope.() -> Unit) {
    Column(Modifier.height(74.dp).padding(horizontal = 3.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(1.dp)) { content() }
        Text(label, fontSize = 10.sp, color = OfficePalette.Muted, maxLines = 1, modifier = Modifier.padding(top = 1.dp))
    }
    Box(Modifier.width(1.dp).height(62.dp).background(OfficePalette.ChromeBorder))
}

/** Vertical stack of small commands inside a group (Cut/Copy next to Paste). */
@Composable
fun RibbonStack(content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) { content() }
}

/** Big ribbon command: icon or glyph over a label, desktop-office style. */
@Composable
fun RibbonButton(
    label: String,
    accent: Color,
    icon: ImageVector? = null,
    glyph: String? = null,
    active: Boolean = false,
    enabled: Boolean = true,
    bold: Boolean = false,
    italic: Boolean = false,
    underline: Boolean = false,
    strike: Boolean = false,
    glyphColor: Color? = null,
    onClick: () -> Unit
) {
    Column(
        Modifier.widthIn(min = 46.dp, max = 68.dp).height(56.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(if (active) accent.copy(alpha = 0.16f) else Color.Transparent)
            .then(if (active) Modifier.border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(4.dp)) else Modifier)
            .clickable(enabled = enabled, onClick = onClick)
            .alpha(if (enabled) 1f else 0.38f)
            .padding(horizontal = 3.dp, vertical = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (icon != null) Icon(icon, label, Modifier.size(22.dp), tint = glyphColor ?: accent)
        else Text(
            glyph ?: label.take(1), fontSize = 19.sp, lineHeight = 22.sp,
            fontWeight = if (bold) FontWeight.ExtraBold else FontWeight.SemiBold,
            fontStyle = if (italic) FontStyle.Italic else FontStyle.Normal,
            textDecoration = when {
                underline -> TextDecoration.Underline
                strike -> TextDecoration.LineThrough
                else -> null
            },
            color = glyphColor ?: OfficePalette.Ink
        )
        if (glyphColor != null && icon == null) Box(Modifier.width(18.dp).height(3.dp).background(glyphColor))
        Text(label, fontSize = 10.sp, lineHeight = 11.sp, color = OfficePalette.Ink, textAlign = TextAlign.Center, maxLines = 2)
    }
}

/** Small ribbon command: icon/glyph beside its label (stacked two or three high). */
@Composable
fun RibbonSmallButton(
    label: String,
    accent: Color,
    icon: ImageVector? = null,
    glyph: String? = null,
    active: Boolean = false,
    enabled: Boolean = true,
    bold: Boolean = false,
    italic: Boolean = false,
    underline: Boolean = false,
    strike: Boolean = false,
    glyphColor: Color? = null,
    onClick: () -> Unit
) {
    Row(
        Modifier.height(26.dp).clip(RoundedCornerShape(4.dp))
            .background(if (active) accent.copy(alpha = 0.16f) else Color.Transparent)
            .then(if (active) Modifier.border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(4.dp)) else Modifier)
            .clickable(enabled = enabled, onClick = onClick)
            .alpha(if (enabled) 1f else 0.38f)
            .padding(horizontal = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (icon != null) Icon(icon, label, Modifier.size(16.dp), tint = glyphColor ?: accent)
        else Text(
            glyph ?: label.take(1), fontSize = 14.sp,
            fontWeight = if (bold) FontWeight.ExtraBold else FontWeight.SemiBold,
            fontStyle = if (italic) FontStyle.Italic else FontStyle.Normal,
            textDecoration = when {
                underline -> TextDecoration.Underline
                strike -> TextDecoration.LineThrough
                else -> null
            },
            color = glyphColor ?: OfficePalette.Ink
        )
        Text(label, fontSize = 11.sp, color = OfficePalette.Ink, maxLines = 1)
    }
}

/** Styles-gallery tile with a live "Aa" preview, as in a desktop word processor. */
@Composable
fun StyleTile(
    name: String,
    accent: Color,
    active: Boolean,
    previewSp: Int,
    bold: Boolean = false,
    previewColor: Color = OfficePalette.Ink,
    onClick: () -> Unit
) {
    Column(
        Modifier.width(62.dp).height(56.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(if (active) accent.copy(alpha = 0.12f) else Color.White)
            .border(1.dp, if (active) accent else OfficePalette.ChromeBorder, RoundedCornerShape(3.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("Aa", fontSize = previewSp.sp, lineHeight = (previewSp + 2).sp, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal, color = previewColor)
        Text(name, fontSize = 9.sp, lineHeight = 10.sp, color = OfficePalette.Muted, maxLines = 1, textAlign = TextAlign.Center)
    }
}
