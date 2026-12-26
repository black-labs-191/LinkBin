package com.blacklabs.linkbin.ui.share

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.blacklabs.linkbin.R
import com.blacklabs.linkbin.share.LinkShare
import com.blacklabs.linkbin.ui.chat.qrBitmap
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** LinkShare brand colours, matching ic_linkshare. */
object LinkShareColors {
    val Teal = Color(0xFF009E8C)
    val Sky = Color(0xFF35C4E8)
    val DeepBlue = Color(0xFF0B4F8A)
    val Coral = Color(0xFFFF5C7A)
    val Amber = Color(0xFFFFC857)
    val HeroGradient = Brush.linearGradient(listOf(Teal, Color(0xFF0077B6), DeepBlue))
    val Violet = Color(0xFF7B2FF7)
    val SendGradient = Brush.linearGradient(listOf(Teal, Sky))
    val ReceiveGradient = Brush.linearGradient(listOf(Coral, Color(0xFFFF8A3D)))
}

@Composable
fun LinkShareLogo(size: Int = 56, modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(R.drawable.ic_linkshare),
        contentDescription = "LinkShare",
        modifier = modifier.size(size.dp).shadow(10.dp, RoundedCornerShape((size * 0.28f).dp)),
    )
}

@Composable
fun LinkShareHero(title: String, subtitle: String) {
    val transition = rememberInfiniteTransition(label = "hero")
    val glow by transition.animateFloat(
        initialValue = 0.55f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1600), RepeatMode.Reverse),
        label = "glow",
    )
    Box(
        Modifier
            .fillMaxWidth()
            .shadow(12.dp, RoundedCornerShape(32.dp))
            .clip(RoundedCornerShape(32.dp))
            .background(LinkShareColors.HeroGradient)
            .padding(22.dp),
    ) {
        // Orbit rings + constellation dots, echoing the logo.
        Canvas(Modifier.matchParentSize()) {
            drawCircle(Color.White.copy(alpha = 0.10f), radius = size.width * 0.30f,
                center = Offset(size.width * 1.04f, -size.height * 0.25f))
            drawCircle(Color.White.copy(alpha = 0.16f), radius = size.width * 0.30f,
                center = Offset(size.width * 1.04f, -size.height * 0.25f), style = Stroke(2f))
            drawCircle(Color.White.copy(alpha = 0.07f), radius = size.width * 0.20f,
                center = Offset(size.width * 0.92f, size.height * 1.12f))
            val dots = listOf(
                Offset(size.width * 0.86f, size.height * 0.18f) to LinkShareColors.Coral,
                Offset(size.width * 0.94f, size.height * 0.55f) to LinkShareColors.Sky,
                Offset(size.width * 0.78f, size.height * 0.82f) to LinkShareColors.Amber,
            )
            drawLine(Color.White.copy(alpha = 0.35f), dots[0].first, dots[1].first, strokeWidth = 3f, cap = StrokeCap.Round)
            drawLine(Color.White.copy(alpha = 0.35f), dots[1].first, dots[2].first, strokeWidth = 3f, cap = StrokeCap.Round)
            dots.forEach { (center, color) ->
                drawCircle(color.copy(alpha = 0.35f * glow), radius = 28f, center = center)
                drawCircle(color, radius = 7.5f, center = center)
                drawCircle(Color.White, radius = 2.6f, center = center)
            }
        }
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(88.dp).clip(RoundedCornerShape(26.dp))
                        .background(Color.White.copy(alpha = 0.16f))
                        .border(1.dp, Color.White.copy(alpha = 0.30f), RoundedCornerShape(26.dp)),
                    contentAlignment = Alignment.Center,
                ) { LinkShareLogo(72) }
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(title, color = Color.White, fontSize = 31.sp, fontWeight = FontWeight.ExtraBold)
                    Text(subtitle, color = Color.White.copy(alpha = 0.90f), fontSize = 13.sp, lineHeight = 18.sp)
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    Icons.Rounded.Speed to "Full Wi-Fi speed",
                    Icons.Rounded.Lock to "No internet needed",
                    Icons.Rounded.Check to "Private & direct",
                ).forEach { (icon, label) ->
                    Row(
                        Modifier.clip(RoundedCornerShape(50))
                            .background(Color.White.copy(alpha = 0.16f))
                            .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(50))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                        Text("  $label", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            }
        }
    }
}

/** Animated radar with peers plotted around the centre. */
@Composable
fun RadarView(peerNames: List<String>, modifier: Modifier = Modifier, active: Boolean = true) {
    val transition = rememberInfiniteTransition(label = "radar")
    val sweep by transition.animateFloat(
        initialValue = 0f, targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(3200, easing = LinearEasing)),
        label = "sweep",
    )
    val pulse by transition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1800, easing = LinearEasing)),
        label = "pulse",
    )
    val ringColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
    val sweepColor = MaterialTheme.colorScheme.primary
    Box(
        modifier.clip(CircleShape).background(
            Brush.radialGradient(listOf(
                LinkShareColors.Sky.copy(alpha = 0.20f),
                LinkShareColors.Teal.copy(alpha = 0.08f),
                Color.Transparent,
            ))
        ),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2, size.height / 2)
            val maxRadius = minOf(size.width, size.height) / 2 - 6f
            for (i in 1..3) {
                drawCircle(ringColor, radius = maxRadius * i / 3, center = center, style = Stroke(2f))
            }
            if (active) {
                // Expanding pulse ring.
                drawCircle(
                    sweepColor.copy(alpha = (1f - pulse) * 0.5f),
                    radius = maxRadius * pulse, center = center, style = Stroke(3f),
                )
                // Sweep wedge.
                drawArc(
                    brush = Brush.sweepGradient(
                        listOf(Color.Transparent, sweepColor.copy(alpha = 0.35f), Color.Transparent),
                        center = center,
                    ),
                    startAngle = sweep, sweepAngle = 70f, useCenter = true,
                    topLeft = Offset(center.x - maxRadius, center.y - maxRadius),
                    size = Size(maxRadius * 2, maxRadius * 2),
                )
                val rad = sweep * PI / 180.0
                drawLine(
                    sweepColor.copy(alpha = 0.8f), center,
                    Offset(center.x + (maxRadius * cos(rad)).toFloat(), center.y + (maxRadius * sin(rad)).toFloat()),
                    strokeWidth = 3f, cap = StrokeCap.Round,
                )
            }
            // Peers as dots at stable pseudo-random positions.
            peerNames.forEachIndexed { index, name ->
                val hash = (name.hashCode() and 0xFFFF) / 65535f
                val angle = hash * 2 * PI
                val radius = maxRadius * (0.42f + 0.5f * ((index * 37 % 10) / 10f))
                val dotCenter = Offset(
                    center.x + (radius * cos(angle)).toFloat(),
                    center.y + (radius * sin(angle)).toFloat(),
                )
                val color = when (index % 3) {
                    0 -> LinkShareColors.Coral
                    1 -> LinkShareColors.Sky
                    else -> LinkShareColors.Amber
                }
                drawCircle(color.copy(alpha = 0.35f), radius = 16f, center = dotCenter)
                drawCircle(color, radius = 8f, center = dotCenter)
                drawCircle(Color.White, radius = 3f, center = dotCenter)
            }
        }
        Box(
            Modifier.size(68.dp).clip(CircleShape)
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, LinkShareColors.Teal.copy(alpha = 0.35f), CircleShape),
            contentAlignment = Alignment.Center,
        ) { LinkShareLogo(52) }
    }
}

/**
 * Transfer ring: outer ring = overall progress, inner arc = live speed gauge
 * (full scale 125 MB/s, roughly gigabit Wi-Fi), centre = measured speed + ETA.
 */
@Composable
fun SpeedRing(
    fraction: Float,
    speedBps: Double,
    etaSeconds: Long,
    paused: Boolean,
    modifier: Modifier = Modifier,
) {
    val animatedFraction by animateFloatAsState(fraction, tween(250), label = "fraction")
    val speedFraction = (speedBps / (125.0 * 1024 * 1024)).coerceIn(0.0, 1.0).toFloat()
    val animatedSpeed by animateFloatAsState(speedFraction, tween(300), label = "speed")
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 20f
            val inset = stroke / 2 + 4f
            val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
            drawArc(
                trackColor, -90f, 360f, false,
                topLeft = Offset(inset, inset), size = arcSize,
                style = Stroke(stroke, cap = StrokeCap.Round),
            )
            drawArc(
                LinkShareColors.Sky.copy(alpha = 0.22f), -90f, 360f * animatedFraction, false,
                topLeft = Offset(inset, inset), size = arcSize,
                style = Stroke(stroke + 10f, cap = StrokeCap.Round),
            )
            drawArc(
                brush = Brush.sweepGradient(
                    listOf(LinkShareColors.Teal, LinkShareColors.Sky, LinkShareColors.Amber, LinkShareColors.Teal),
                ),
                startAngle = -90f, sweepAngle = 360f * animatedFraction, useCenter = false,
                topLeft = Offset(inset, inset), size = arcSize,
                style = Stroke(stroke, cap = StrokeCap.Round),
            )
            val innerInset = inset + 26f
            val innerSize = Size(size.width - innerInset * 2, size.height - innerInset * 2)
            drawArc(
                trackColor.copy(alpha = 0.6f), 135f, 270f, false,
                topLeft = Offset(innerInset, innerInset), size = innerSize,
                style = Stroke(9f, cap = StrokeCap.Round),
            )
            drawArc(
                LinkShareColors.Amber, 135f, 270f * animatedSpeed, false,
                topLeft = Offset(innerInset, innerInset), size = innerSize,
                style = Stroke(9f, cap = StrokeCap.Round),
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                if (paused) "Paused" else LinkShare.fmtSpeed(speedBps),
                fontSize = 32.sp, fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                "${(fraction * 100).toInt()}%  ·  ${LinkShare.fmtEta(etaSeconds)}",
                fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** QR card reusing LinkBin's existing ZXing QR generator. */
@Composable
fun QrCard(content: String, caption: String, size: Int = 196) {
    val bitmap = remember(content) { qrBitmap(content, 720) }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(shape = RoundedCornerShape(24.dp), color = Color.White, shadowElevation = 6.dp,
            modifier = Modifier.border(2.dp, Brush.linearGradient(listOf(LinkShareColors.Teal, LinkShareColors.Sky, LinkShareColors.Coral)), RoundedCornerShape(24.dp))) {
            if (bitmap != null) {
                Image(
                    bitmap.asImageBitmap(), contentDescription = "QR code",
                    modifier = Modifier.size(size.dp).padding(14.dp),
                )
            } else {
                Box(Modifier.size(size.dp), contentAlignment = Alignment.Center) {
                    Text("QR unavailable", color = Color.DarkGray, textAlign = TextAlign.Center)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            caption, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

fun iconForMime(mime: String, name: String): ImageVector = when {
    mime.startsWith("image/") -> Icons.Rounded.Image
    mime.startsWith("video/") -> Icons.Rounded.Movie
    mime.startsWith("audio/") -> Icons.Rounded.MusicNote
    mime == "application/pdf" -> Icons.Rounded.PictureAsPdf
    name.endsWith(".apk", ignoreCase = true) ||
        mime == "application/vnd.android.package-archive" -> Icons.Rounded.Android
    mime.startsWith("text/") || mime.contains("document") || mime.contains("sheet") ||
        mime.contains("presentation") -> Icons.Rounded.Description
    else -> Icons.Rounded.InsertDriveFile
}

fun tintForMime(mime: String, name: String): Color = when {
    mime.startsWith("image/") -> LinkShareColors.Coral
    mime.startsWith("video/") -> Color(0xFF7B2FF7)
    mime.startsWith("audio/") -> Color(0xFFFF8A00)
    name.endsWith(".apk", ignoreCase = true) -> Color(0xFF3DDC84)
    mime == "application/pdf" -> Color(0xFFE53935)
    else -> LinkShareColors.Sky
}

@Composable
fun FileTypeBadge(mime: String, name: String, size: Int = 44) {
    val tint = tintForMime(mime, name)
    Box(
        Modifier.size(size.dp).shadow(4.dp, RoundedCornerShape((size * 0.32f).dp))
            .clip(RoundedCornerShape((size * 0.32f).dp))
            .background(Brush.linearGradient(listOf(tint, tint.copy(alpha = 0.72f)))),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.fillMaxSize().background(
            Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.32f), Color.Transparent, Color.Black.copy(alpha = 0.14f)))
        ))
        Icon(iconForMime(mime, name), contentDescription = null, tint = Color.White, modifier = Modifier.size((size * 0.55f).dp))
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Row(
        modifier.padding(top = 20.dp, bottom = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(width = 4.dp, height = 20.dp).clip(RoundedCornerShape(50))
                .background(Brush.verticalGradient(listOf(LinkShareColors.Teal, LinkShareColors.Sky)))
        )
        Text(
            text, modifier = Modifier.padding(start = 9.dp),
            fontSize = 16.5.sp, fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

/** Numbered step header for the send/receive flow. */
@Composable
fun ShareStepHeader(step: Int, title: String, subtitle: String, modifier: Modifier = Modifier) {
    Row(modifier.padding(top = 20.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(34.dp).shadow(5.dp, CircleShape).clip(CircleShape)
                .background(LinkShareColors.SendGradient),
            contentAlignment = Alignment.Center,
        ) {
            Text("$step", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
        }
        Column(Modifier.padding(start = 11.dp)) {
            Text(title, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Header row used inside the connection-mode cards. */
@Composable
fun ShareCardHeader(icon: ImageVector, title: String, subtitle: String, tint: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(46.dp).shadow(5.dp, RoundedCornerShape(15.dp))
                .clip(RoundedCornerShape(15.dp))
                .background(Brush.linearGradient(listOf(tint, tint.copy(alpha = 0.70f)))),
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.fillMaxSize().background(
                Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.30f), Color.Transparent))
            ))
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
        }
        Column(Modifier.padding(start = 12.dp)) {
            Text(title, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
            Text(subtitle, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 16.sp)
        }
    }
}

/** Big selectable connection-mode card (2 x 2 grid on the share home). */
@Composable
fun ShareModeCard(
    label: String,
    subtitle: String,
    icon: ImageVector,
    tint: Color,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = if (selected) tint.copy(alpha = 0.13f)
            .compositeOver(MaterialTheme.colorScheme.surfaceContainerHigh)
        else MaterialTheme.colorScheme.surfaceContainerHigh,
        shadowElevation = if (selected) 5.dp else 1.dp,
        modifier = modifier
            .border(
                if (selected) 2.dp else 1.dp,
                if (selected) tint else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                RoundedCornerShape(22.dp),
            )
            .clip(RoundedCornerShape(22.dp))
            .clickable { onClick() },
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(44.dp).clip(RoundedCornerShape(14.dp))
                        .background(Brush.linearGradient(listOf(tint, tint.copy(alpha = 0.68f)))),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(23.dp))
                }
                Spacer(Modifier.weight(1f))
                if (selected) Box(
                    Modifier.size(22.dp).clip(CircleShape).background(tint),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = Color.White, modifier = Modifier.size(14.dp)) }
            }
            Spacer(Modifier.height(10.dp))
            Text(label, fontWeight = FontWeight.ExtraBold, fontSize = 14.5.sp, maxLines = 1)
            Text(subtitle, fontSize = 11.sp, lineHeight = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
        }
    }
}

@Composable
fun NoteCard(text: String, modifier: Modifier = Modifier) {
    Card(
        modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = LinkShareColors.Teal.copy(alpha = 0.10f)),
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.Top) {
            Icon(Icons.Rounded.Info, contentDescription = null, tint = LinkShareColors.Teal,
                modifier = Modifier.size(18.dp).padding(top = 1.dp))
            Text(
                text, Modifier.padding(start = 9.dp), fontSize = 12.5.sp, lineHeight = 17.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun ModeChip(label: String, icon: ImageVector, selected: Boolean, onClick: () -> Unit) {
    val container = if (selected) LinkShareColors.Teal else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
    val content = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
    Surface(
        shape = RoundedCornerShape(50),
        color = container,
        shadowElevation = if (selected) 5.dp else 0.dp,
        modifier = Modifier.clip(RoundedCornerShape(50)).clickable { onClick() },
    ) {
        Row(
            Modifier.padding(horizontal = 15.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(6.dp))
            Text(label, color = content, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            if (selected) {
                Spacer(Modifier.width(5.dp))
                Icon(Icons.Rounded.Check, contentDescription = null, tint = content, modifier = Modifier.size(15.dp))
            }
        }
    }
}

@Composable
fun PeerRow(
    name: String,
    subtitle: String,
    actionLabel: String,
    onClick: () -> Unit,
) {
    val avatarColors = listOf(
        LinkShareColors.Teal to LinkShareColors.Sky,
        LinkShareColors.Coral to Color(0xFFFF8A3D),
        LinkShareColors.Violet to LinkShareColors.Coral,
        Color(0xFF2E9E5B) to LinkShareColors.Teal,
    )
    val (c1, c2) = avatarColors[((name.hashCode() % avatarColors.size) + avatarColors.size) % avatarColors.size]
    Card(
        Modifier.fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(22.dp))
            .clip(RoundedCornerShape(22.dp))
            .clickable { onClick() },
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(52.dp).shadow(5.dp, CircleShape).clip(CircleShape)
                    .background(Brush.linearGradient(listOf(c1, c2))),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    name.trim().firstOrNull()?.uppercase() ?: "?",
                    color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp,
                )
                Box(
                    Modifier.align(Alignment.BottomEnd).size(13.dp).clip(CircleShape)
                        .background(Color(0xFF2ECC71))
                        .border(2.dp, MaterialTheme.colorScheme.surfaceContainerHigh, CircleShape)
                )
            }
            Spacer(Modifier.width(13.dp))
            Column(Modifier.weight(1f)) {
                Text(name, fontWeight = FontWeight.Bold, fontSize = 15.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    subtitle, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Surface(shape = RoundedCornerShape(50), color = LinkShareColors.Teal, shadowElevation = 4.dp) {
                Text(
                    actionLabel,
                    Modifier.padding(horizontal = 15.dp, vertical = 8.dp),
                    fontSize = 12.5.sp, fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                )
            }
        }
    }
}
