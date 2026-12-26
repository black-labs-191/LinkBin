package com.blacklabs.linkbin.ui.hub

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.blacklabs.linkbin.ui.common.Icon
import com.blacklabs.linkbin.ui.theme.mix

/**
 * Shared premium design kit for every LinkBin tool (speed test, browser,
 * cleaner, passwords, hubs). One visual language: deep-navy gradient heroes,
 * 24dp rounded cards, colourful gradient icon tiles, pill search fields and
 * friendly empty states. Pure UI — no state or logic lives here.
 */

val ToolNavy = Color(0xFF0E1E3A)
val ToolNavyDeep = Color(0xFF081426)

/** Gradient hero header with decorative rings, icon tile, title and subtitle. */
@Composable
fun ToolHero(
    icon: ImageVector,
    title: String,
    subtitle: String,
    color: Color,
    modifier: Modifier = Modifier,
    trailing: @Composable (() -> Unit)? = null
) {
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))
            .background(Brush.linearGradient(listOf(ToolNavy, mix(ToolNavy, color, 0.55f), color)))
            .drawBehind {
                repeat(4) { i ->
                    drawCircle(Color.White.copy(alpha = 0.07f), (34 + i * 26).dp.toPx(),
                        Offset(size.width - 10.dp.toPx(), -6.dp.toPx()), style = Stroke(2.dp.toPx()))
                }
                drawCircle(color.copy(alpha = 0.35f), 54.dp.toPx(), Offset(size.width * 0.82f, size.height * 1.15f))
            }
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(54.dp).clip(RoundedCornerShape(18.dp)).background(Color.White.copy(alpha = 0.16f))
                .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(18.dp)),
            contentAlignment = Alignment.Center
        ) { Icon(icon, null, tint = Color.White, modifier = Modifier.size(28.dp)) }
        Column(Modifier.weight(1f).padding(start = 14.dp)) {
            Text(title, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, color = Color(0xFFD6E6F5), fontSize = 12.5.sp, lineHeight = 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        trailing?.invoke()
    }
}

/** Colourful gradient icon tile used by tool grids, rows and stat cards. */
@Composable
fun ToolIconTile(icon: ImageVector, color: Color, size: Dp = 48.dp, modifier: Modifier = Modifier) {
    Box(
        modifier.size(size).clip(RoundedCornerShape(size * 0.32f))
            .background(Brush.linearGradient(listOf(mix(color, Color.White, 0.28f), color, mix(color, Color.Black, 0.18f)))),
        contentAlignment = Alignment.Center
    ) { Icon(icon, null, tint = Color.White, modifier = Modifier.size(size * 0.55f)) }
}

/** Standard tool card: soft surface, hairline border, 24dp corners. */
@Composable
fun ToolCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f), RoundedCornerShape(24.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        content = content
    )
}

/** Section header with a small accent bar. */
@Composable
fun ToolSection(title: String, detail: String? = null, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().padding(top = 6.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(width = 4.dp, height = 20.dp).clip(RoundedCornerShape(2.dp))
            .background(Brush.verticalGradient(listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.tertiary))))
        Column(Modifier.padding(start = 10.dp)) {
            Text(title, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, color = MaterialTheme.colorScheme.onSurface)
            if (detail != null) Text(detail, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Friendly empty state: glowing icon disc, title, detail and optional action. */
@Composable
fun ToolEmpty(
    icon: ImageVector,
    title: String,
    detail: String,
    color: Color,
    modifier: Modifier = Modifier,
    action: @Composable (() -> Unit)? = null
) {
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))
            .background(Brush.linearGradient(listOf(color.copy(alpha = 0.14f), MaterialTheme.colorScheme.surfaceContainer)))
            .border(1.dp, color.copy(alpha = 0.25f), RoundedCornerShape(28.dp))
            .padding(horizontal = 24.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Box(Modifier.size(84.dp).clip(CircleShape).background(color.copy(alpha = 0.14f)))
            ToolIconTile(icon, color, 58.dp)
        }
        Text(title, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurface)
        Text(detail, fontSize = 13.sp, lineHeight = 18.sp, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
        action?.invoke()
    }
}

/** Pill search field with leading icon and a clear button. */
@Composable
fun ToolSearch(
    value: String,
    onChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    trailing: @Composable (() -> Unit)? = null
) {
    OutlinedTextField(
        value, onChange, modifier.fillMaxWidth(), singleLine = true,
        shape = RoundedCornerShape(24.dp),
        placeholder = { Text(placeholder, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        leadingIcon = { Icon(Icons.Rounded.Search, null, tint = MaterialTheme.colorScheme.primary) },
        trailingIcon = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (value.isNotEmpty()) IconButton(onClick = { onChange("") }) {
                    Icon(Icons.Rounded.Close, "Clear search", modifier = Modifier.size(18.dp))
                }
                trailing?.invoke()
            }
        },
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
            focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
        )
    )
}

/** Big gradient call-to-action button with a pressed/disabled look. */
@Composable
fun ToolGradientButton(
    text: String,
    icon: ImageVector? = null,
    color: Color,
    color2: Color,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Row(
        modifier.fillMaxWidth().height(54.dp).clip(RoundedCornerShape(18.dp))
            .background(
                if (enabled) Brush.horizontalGradient(listOf(color, color2))
                else Brush.horizontalGradient(listOf(color.copy(alpha = 0.35f), color2.copy(alpha = 0.35f)))
            )
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) Icon(icon, null, tint = Color.White, modifier = Modifier.size(21.dp).padding(end = 2.dp))
        Text(text, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp,
            modifier = Modifier.padding(start = if (icon != null) 6.dp else 0.dp))
    }
}

/** Animated progress ring with a centred value — storage, health, signal… */
@Composable
fun ToolRing(
    fraction: Float,
    color: Color,
    value: String,
    label: String,
    modifier: Modifier = Modifier,
    size: Dp = 132.dp,
    dark: Boolean = false
) {
    val animated by animateFloatAsState(fraction.coerceIn(0f, 1f), tween(700), label = "ring")
    val track = if (dark) Color.White.copy(alpha = 0.16f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = this.size.minDimension * 0.095f
            val d = this.size.minDimension - stroke
            val tl = Offset((this.size.width - d) / 2, (this.size.height - d) / 2)
            drawArc(track, -90f, 360f, false, tl, Size(d, d), style = Stroke(stroke, cap = StrokeCap.Round))
            if (animated > 0.003f) drawArc(
                Brush.sweepGradient(0f to mix(color, Color.White, 0.35f), 0.75f to color, 1f to mix(color, Color.White, 0.35f)),
                -90f, 360f * animated, false, tl, Size(d, d), style = Stroke(stroke, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 14.dp)) {
            Text(value, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1,
                color = if (dark) Color.White else MaterialTheme.colorScheme.onSurface)
            Text(label, fontSize = 11.sp, maxLines = 2, textAlign = TextAlign.Center,
                color = if (dark) Color(0xFFC9DDF2) else MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Label/value stat card with a tinted icon chip. */
@Composable
fun ToolStat(
    icon: ImageVector,
    label: String,
    value: String,
    unit: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier.clip(RoundedCornerShape(22.dp))
            .background(Brush.linearGradient(listOf(color.copy(alpha = 0.16f), MaterialTheme.colorScheme.surfaceContainer)))
            .border(1.dp, color.copy(alpha = 0.28f), RoundedCornerShape(22.dp))
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(28.dp).clip(RoundedCornerShape(9.dp)).background(color), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = Color.White, modifier = Modifier.size(16.dp))
            }
            Text("  $label", fontSize = 11.5.sp, color = color, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.padding(top = 7.dp)) {
            Text(value, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, color = MaterialTheme.colorScheme.onSurface)
            if (unit.isNotBlank()) Text(" $unit", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 3.dp))
        }
    }
}

/** Segmented strength meter (0..4) with a label — passwords and vault health. */
@Composable
fun ToolStrength(level: Int, modifier: Modifier = Modifier) {
    val (label, color) = when (level) {
        0, 1 -> "Weak" to Color(0xFFE5484D)
        2 -> "OK" to Color(0xFFF2A60D)
        3 -> "Strong" to Color(0xFF2E9E5B)
        else -> "Very strong" to Color(0xFF12857A)
    }
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            repeat(5) { i ->
                val filled by animateFloatAsState(if (i <= level) 1f else 0f, tween(350 + i * 70), label = "seg$i")
                Box(
                    Modifier.weight(1f).height(7.dp).clip(RoundedCornerShape(4.dp))
                        .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                ) {
                    Box(Modifier.fillMaxWidth(filled).height(7.dp).clip(RoundedCornerShape(4.dp))
                        .background(Brush.horizontalGradient(listOf(mix(color, Color.White, 0.3f), color))))
                }
            }
        }
        Text("  $label", fontSize = 12.sp, color = color, fontWeight = FontWeight.Bold)
    }
}

private val AvatarPalette = listOf(
    Color(0xFF6C47E0), Color(0xFF1E6BD6), Color(0xFF0B7A75), Color(0xFFD6336C),
    Color(0xFFF76B15), Color(0xFF2E9E5B), Color(0xFF8259DC), Color(0xFF0BA5C4)
)

/** Deterministic colour for a name, so avatars/tiles stay colourful but stable. */
fun toolColorFor(name: String): Color =
    AvatarPalette[(name.lowercase().hashCode().let { if (it < 0) -it else it }) % AvatarPalette.size]

/** Initial-letter avatar tile (favicon fallback for credentials and sites). */
@Composable
fun ToolAvatar(name: String, modifier: Modifier = Modifier, size: Dp = 46.dp) {
    val color = toolColorFor(name.ifBlank { "?" })
    Box(
        modifier.size(size).clip(RoundedCornerShape(size * 0.32f))
            .background(Brush.linearGradient(listOf(mix(color, Color.White, 0.3f), color))),
        contentAlignment = Alignment.Center
    ) {
        Text(name.trim().take(1).uppercase().ifBlank { "?" }, color = Color.White,
            fontWeight = FontWeight.ExtraBold, fontSize = (size.value * 0.42f).sp)
    }
}
