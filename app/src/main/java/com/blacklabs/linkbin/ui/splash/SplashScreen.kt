package com.blacklabs.linkbin.ui.splash

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Password
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.blacklabs.linkbin.R
import kotlin.math.sin

/**
 * LinkBin first screen: the clean cream/paper design.
 *
 * Warm cream backdrop, the LinkBin basket artwork floating gently inside a
 * soft halo ringed by small feature tiles, the wordmark, three rows of
 * feature pills and the BLACK LABS TECH pill. The same artwork, pills and
 * palette back the login screen and the first-run tour, so the whole opening
 * flow speaks one visual language.
 */

// ---- palette ---------------------------------------------------------------
internal val InkNavy = Color(0xFF14213D)
internal val DeepNavy = Color(0xFF0E1830)
internal val TealLink = Color(0xFF0E7C74)
internal val TealBright = Color(0xFF17A398)
internal val GoldLink = Color(0xFFF2B33D)
internal val BadgeOrange = Color(0xFFFF6A00)

/** Warm cream paper used across the first screen, tour and login. */
internal val PaperWhite = Color(0xFFFFF8EC)
internal val CreamDeep = Color(0xFFFFEFD6)
internal val WarmBorder = Color(0xFFE9DCC0)
internal val MutedInk = Color(0xFF5A6577)

private fun smooth(e0: Float, e1: Float, x: Float): Float {
    val t = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

// ---- hero artwork (shared with login + tour) --------------------------------

private data class HeroTile(
    val cx: Float, val cy: Float, val s: Float,
    val tint: Color, val glyph: Int, val phase: Float
)

private val HERO_TILES = listOf(
    HeroTile(148f, 178f, 104f, Color(0xFF1D8FBF), 0, 0.0f),
    HeroTile(716f, 168f, 104f, Color(0xFFE6396B), 3, 1.3f),
    HeroTile(104f, 428f, 96f, Color(0xFF2B9E5B), 2, 2.6f),
    HeroTile(760f, 438f, 96f, Color(0xFFF5A623), 1, 0.7f),
    HeroTile(206f, 652f, 92f, Color(0xFF7B4FD0), 4, 1.9f),
    HeroTile(658f, 656f, 92f, Color(0xFF0E7C74), 5, 3.2f)
)

private val HERO_DOTS = listOf(
    Offset(262f, 110f), Offset(600f, 96f), Offset(432f, 72f),
    Offset(88f, 300f), Offset(782f, 306f), Offset(150f, 566f),
    Offset(722f, 572f), Offset(330f, 726f), Offset(540f, 730f)
)

private fun DrawScope.heroTile(tile: HeroTile, t: Float, alpha: Float, drift: Float) {
    val centre = Offset(432f, 400f)
    val away = Offset(tile.cx - centre.x, tile.cy - centre.y)
    val bob = sin(t * 1.25f + tile.phase) * 9f
    val c = Offset(
        tile.cx + away.x * drift,
        tile.cy + away.y * drift + bob
    )
    val s = tile.s
    val topLeft = Offset(c.x - s / 2f, c.y - s / 2f)
    // soft shadow, then the white tile with a warm edge
    drawRoundRect(
        Color(0xFF8A6D3B).copy(alpha = 0.14f * alpha),
        topLeft + Offset(0f, 10f), Size(s, s), CornerRadius(s * 0.30f)
    )
    drawRoundRect(Color.White.copy(alpha = 0.96f * alpha), topLeft, Size(s, s), CornerRadius(s * 0.30f))
    drawRoundRect(
        WarmBorder.copy(alpha = alpha), topLeft, Size(s, s), CornerRadius(s * 0.30f),
        style = Stroke(2.5f)
    )
    // tinted inner square
    val inner = s * 0.68f
    drawRoundRect(
        Brush.linearGradient(
            listOf(tile.tint.copy(alpha = alpha), tile.tint.copy(alpha = 0.72f * alpha)),
            topLeft, topLeft + Offset(s, s)
        ),
        Offset(c.x - inner / 2f, c.y - inner / 2f), Size(inner, inner),
        CornerRadius(inner * 0.30f)
    )
    val white = Color.White.copy(alpha = alpha)
    when (tile.glyph) {
        0 -> { // document
            val w = s * 0.30f; val h = s * 0.40f
            drawRoundRect(white, Offset(c.x - w / 2f, c.y - h / 2f), Size(w, h), CornerRadius(5f))
            for (i in 0..2) {
                val y = c.y - h * 0.26f + i * h * 0.26f
                drawLine(
                    tile.tint.copy(alpha = alpha),
                    Offset(c.x - w * 0.30f, y), Offset(c.x + w * 0.30f, y),
                    4.5f, StrokeCap.Round
                )
            }
        }
        1 -> { // play
            val r = s * 0.20f
            drawPath(Path().apply {
                moveTo(c.x - r * 0.75f, c.y - r)
                lineTo(c.x + r * 1.05f, c.y)
                lineTo(c.x - r * 0.75f, c.y + r)
                close()
            }, white)
        }
        2 -> { // chain link
            val r = s * 0.17f
            drawArc(
                white, 100f, 250f, false,
                Offset(c.x - r * 1.55f, c.y - r), Size(r * 2f, r * 2f),
                style = Stroke(s * 0.085f, cap = StrokeCap.Round)
            )
            drawArc(
                white, -80f, 250f, false,
                Offset(c.x - r * 0.45f, c.y - r), Size(r * 2f, r * 2f),
                style = Stroke(s * 0.085f, cap = StrokeCap.Round)
            )
        }
        3 -> { // chat bubble
            val w = s * 0.46f; val h = s * 0.34f
            drawRoundRect(
                white, Offset(c.x - w / 2f, c.y - h / 2f - 3f),
                Size(w, h), CornerRadius(h * 0.42f)
            )
            drawPath(Path().apply {
                moveTo(c.x - w * 0.18f, c.y + h * 0.32f)
                lineTo(c.x - w * 0.34f, c.y + h * 0.78f)
                lineTo(c.x + w * 0.10f, c.y + h * 0.36f)
                close()
            }, white)
            for (i in -1..1) {
                drawCircle(
                    tile.tint.copy(alpha = alpha), s * 0.038f,
                    Offset(c.x + i * s * 0.13f, c.y - 3f)
                )
            }
        }
        4 -> { // key
            drawCircle(
                white, s * 0.15f, Offset(c.x - s * 0.10f, c.y - s * 0.08f),
                style = Stroke(s * 0.085f)
            )
            drawLine(
                white, Offset(c.x + s * 0.01f, c.y + s * 0.03f),
                Offset(c.x + s * 0.22f, c.y + s * 0.24f), s * 0.085f, StrokeCap.Round
            )
            drawLine(
                white, Offset(c.x + s * 0.13f, c.y + s * 0.15f),
                Offset(c.x + s * 0.24f, c.y + s * 0.06f), s * 0.075f, StrokeCap.Round
            )
        }
        else -> { // sparkle
            val r = s * 0.24f
            drawPath(Path().apply {
                moveTo(c.x, c.y - r)
                quadraticBezierTo(c.x, c.y, c.x + r, c.y)
                quadraticBezierTo(c.x, c.y, c.x, c.y + r)
                quadraticBezierTo(c.x, c.y, c.x - r, c.y)
                quadraticBezierTo(c.x, c.y, c.x, c.y - r)
                close()
            }, white)
        }
    }
}

/**
 * The cream hero scene in the 864 x 800 design space: a soft white halo for
 * the basket artwork (drawn by the caller as an image on top), a dashed
 * teal ring, gentle dots and six floating feature tiles. [gather] eases the
 * tiles in from a little further out during the opening seconds.
 */
internal fun DrawScope.drawHeroArt(t: Float, gather: Float = 0f) {
    val centre = Offset(432f, 400f)
    val ease = smooth(0f, 0.6f, gather)
    val alpha = 0.55f + 0.45f * ease
    val drift = (1f - ease) * 0.10f

    // halo + rings behind the basket
    drawCircle(
        Brush.radialGradient(
            listOf(Color.White.copy(alpha = 0.95f), Color.White.copy(alpha = 0f)),
            centre, 300f
        ),
        300f, centre
    )
    drawCircle(Color.White.copy(alpha = 0.55f * alpha), 238f, centre)
    drawCircle(
        TealBright.copy(alpha = 0.30f * alpha), 262f, centre,
        style = Stroke(3f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f, 14f), t * 12f))
    )
    drawCircle(
        GoldLink.copy(alpha = 0.35f * alpha), 286f, centre,
        style = Stroke(2.5f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(2f, 18f), -t * 9f))
    )

    HERO_DOTS.forEachIndexed { i, dot ->
        val twinkle = 0.35f + 0.30f * (0.5f + 0.5f * sin(t * 1.6f + i * 1.7f))
        drawCircle(
            (if (i % 3 == 0) GoldLink else TealBright).copy(alpha = twinkle * alpha),
            if (i % 3 == 0) 7f else 5.5f,
            dot + Offset(0f, sin(t * 1.1f + i) * 6f)
        )
    }

    HERO_TILES.forEach { heroTile(it, t, alpha, drift) }
}

/** Full-screen warm cream backdrop with soft colour blobs in the corners. */
private fun DrawScope.drawCreamBackdrop(t: Float) {
    drawRect(
        Brush.verticalGradient(
            listOf(Color(0xFFFFFBF2), PaperWhite, CreamDeep)
        )
    )
    val w = size.width; val h = size.height
    fun blob(cx: Float, cy: Float, r: Float, color: Color, a: Float) {
        drawCircle(
            Brush.radialGradient(
                listOf(color.copy(alpha = a), Color.Transparent), Offset(cx, cy), r
            ),
            r, Offset(cx, cy)
        )
    }
    val sway = sin(t * 0.45f) * w * 0.015f
    blob(w * 0.08f + sway, h * 0.05f, w * 0.62f, Color(0xFFFFD9A8), 0.55f)
    blob(w * 0.96f - sway, h * 0.16f, w * 0.55f, Color(0xFFBDEBE2), 0.50f)
    blob(w * 0.04f, h * 0.88f, w * 0.58f, Color(0xFFD8F0E4), 0.45f)
    blob(w * 0.98f, h * 0.96f, w * 0.60f, Color(0xFFFFE3C2), 0.55f)
}

// ---- feature pills (shared with login + tour) ----------------------------------

internal data class FeaturePill(val label: String, val icon: ImageVector, val tint: Color)

internal val FEATURE_PILLS = listOf(
    listOf(
        FeaturePill("Chat", Icons.Rounded.Forum, Color(0xFFE6396B)),
        FeaturePill("Office & PDFs", Icons.Rounded.Description, Color(0xFF2B579A)),
        FeaturePill("Backup & Vault", Icons.Rounded.CloudSync, Color(0xFF1D8FBF))
    ),
    listOf(
        FeaturePill("Web & AI", Icons.Rounded.Public, Color(0xFF1D6FD1)),
        FeaturePill("Media editors", Icons.Rounded.Movie, Color(0xFFE85D26)),
        FeaturePill("APKs & Apps", Icons.Rounded.Android, Color(0xFF2B9E5B))
    ),
    listOf(
        FeaturePill("Phone care", Icons.Rounded.CleaningServices, Color(0xFF17A398)),
        FeaturePill("Passwords & 2FA", Icons.Rounded.Password, Color(0xFF7B4FD0)),
        FeaturePill("Themes", Icons.Rounded.Palette, Color(0xFFE6396B))
    )
)

/** The three rows of feature pills from the first screen. [u] = dp per design unit. */
@Composable
internal fun FeaturePillRows(u: Float, modifier: Modifier = Modifier, reveal: Float = 1f) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy((13f * u).dp)) {
        FEATURE_PILLS.forEachIndexed { row, pills ->
            val rowReveal = smooth(row * 0.16f, row * 0.16f + 0.4f, reveal)
            Row(
                Modifier.fillMaxWidth().offset(y = ((1f - rowReveal) * 22f * u).dp),
                horizontalArrangement = Arrangement.spacedBy((11f * u).dp, Alignment.CenterHorizontally)
            ) {
                pills.forEach { pill ->
                    Row(
                        Modifier.weight(pill.label.length.toFloat() + 7f)
                            .shadow((4f * u).dp, RoundedCornerShape(50), clip = false)
                            .clip(RoundedCornerShape(50))
                            .background(Color.White.copy(alpha = 0.94f * rowReveal))
                            .border(1.dp, WarmBorder.copy(alpha = rowReveal), RoundedCornerShape(50))
                            .padding(horizontal = (7f * u).dp, vertical = (8f * u).dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Box(
                            Modifier.size((30f * u).dp).clip(CircleShape)
                                .background(pill.tint.copy(alpha = 0.14f * rowReveal)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                pill.icon, null, Modifier.size((18f * u).dp),
                                tint = pill.tint.copy(alpha = rowReveal)
                            )
                        }
                        Spacer(Modifier.width((7f * u).dp))
                        Text(
                            pill.label, color = InkNavy.copy(alpha = rowReveal),
                            fontSize = (23f * u).sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}

/** "BLACK LABS TECH" pill, drawn for the cream backdrop. */
@Composable
internal fun BlackLabsPill(u: Float, modifier: Modifier = Modifier) {
    Row(
        modifier
            .shadow((4f * u).dp, RoundedCornerShape(50), clip = false)
            .clip(RoundedCornerShape(50))
            .background(Color.White.copy(alpha = 0.92f))
            .border(1.dp, WarmBorder, RoundedCornerShape(50))
            .padding(horizontal = (30f * u).dp, vertical = (12f * u).dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size((11f * u).dp).clip(CircleShape)
                .background(Brush.linearGradient(listOf(TealBright, BadgeOrange)))
        )
        Spacer(Modifier.width((12f * u).dp))
        Text(
            "BLACK LABS TECH", color = InkNavy, fontSize = (25f * u).sp,
            fontWeight = FontWeight.Bold, letterSpacing = (3f * u).sp, maxLines = 1
        )
    }
}

// ---- the first screen --------------------------------------------------------------

/**
 * @param seconds how long the opening plays (set in Settings; the first-ever
 *   launch passes 5).
 * @param tapToSkip lets a tap jump straight into the app.
 * @param poster kept for call-site compatibility; the basket artwork is the
 *   bundled logo image, so no poster bitmap is needed.
 */
@Composable
fun SplashScreen(
    seconds: Float = 4f,
    tapToSkip: Boolean = true,
    poster: ImageBitmap? = null,
    onFinished: () -> Unit
) {
    @Suppress("UNUSED_EXPRESSION") poster
    val duration = seconds.coerceIn(2f, 20f)
    var clockT by remember { mutableFloatStateOf(0f) }
    var done by remember { mutableStateOf(false) }
    LaunchedEffect(duration) {
        // Real time, so the opening always lasts the chosen seconds even when
        // the phone's animation speed is changed in developer options.
        val start = withFrameNanos { it }
        while (clockT < duration) {
            val now = withFrameNanos { it }
            clockT = ((now - start) / 1_000_000_000f).coerceAtMost(duration)
        }
        if (!done) { done = true; onFinished() }
    }
    val progress = (clockT / duration).coerceIn(0f, 1f)
    val reveal = smooth(0.03f, 0.42f, progress)
    val floatY = sin(clockT * 1.35f) * 6f

    BoxWithConstraints(
        Modifier.fillMaxSize().background(PaperWhite)
            .pointerInput(tapToSkip) {
                if (tapToSkip) detectTapGestures(onTap = {
                    if (!done && clockT > 0.6f) { done = true; onFinished() }
                })
            }
    ) {
        Canvas(Modifier.fillMaxSize()) { drawCreamBackdrop(clockT) }

        val contentW = minOf(maxWidth.value, 560f)
        val u = contentW / SCENE_W
        val stage = (maxHeight.value * 0.335f).coerceIn(185f, 305f)

        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
                .padding(horizontal = 26.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.weight(0.55f))

            // basket artwork floating in its halo, feature tiles around it
            Box(
                Modifier.size(stage.dp).graphicsLayer { alpha = reveal },
                contentAlignment = Alignment.Center
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    inScene(SCENE_W, HERO_H, cover = false) {
                        drawHeroArt(clockT, gather = progress)
                    }
                }
                Image(
                    painterResource(R.drawable.linkbin_logo),
                    contentDescription = "LinkBin",
                    modifier = Modifier.size((stage * 0.66f).dp)
                        .offset(y = floatY.dp)
                        .graphicsLayer {
                            val s = 0.94f + 0.06f * reveal
                            scaleX = s; scaleY = s
                        }
                )
            }

            Spacer(Modifier.height(6.dp))
            Text(
                "LinkBin", color = InkNavy.copy(alpha = reveal),
                fontSize = 54.sp, fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-1).sp, maxLines = 1,
                modifier = Modifier.offset(y = ((1f - reveal) * 14f).dp)
            )
            Text(
                "Links, files, apps & tools — one calm home for your phone.",
                color = MutedInk.copy(alpha = reveal), fontSize = 14.5.sp,
                lineHeight = 20.sp, textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 340.dp).padding(top = 2.dp)
            )

            Spacer(Modifier.height(20.dp))
            FeaturePillRows(
                u,
                Modifier.widthIn(max = 560.dp).fillMaxWidth(),
                reveal = reveal
            )

            Spacer(Modifier.weight(1f))

            // quiet progress line, then the company pill
            Box(
                Modifier.width(168.dp).height(6.dp).clip(RoundedCornerShape(50))
                    .background(WarmBorder.copy(alpha = 0.65f))
            ) {
                Box(
                    Modifier.fillMaxWidth(progress.coerceIn(0.02f, 1f)).fillMaxHeight()
                        .clip(RoundedCornerShape(50))
                        .background(
                            Brush.horizontalGradient(
                                listOf(TealBright, GoldLink, BadgeOrange)
                            )
                        )
                )
            }
            Spacer(Modifier.height(18.dp))
            BlackLabsPill(0.52f)
        }
    }
}
