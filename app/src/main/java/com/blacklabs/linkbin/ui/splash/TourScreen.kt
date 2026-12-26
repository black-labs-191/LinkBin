package com.blacklabs.linkbin.ui.splash

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Password
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.blacklabs.linkbin.R
import com.blacklabs.linkbin.data.Prefs
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * First-run tour: five premium sliding tiles in the first screen's own design
 * language — the cosmic basket sky (deep navy melting into teal, floating
 * file artwork, stars and orbit rings) over the login screen's cream scallop
 * paper, with pastel feature tiles like the ones under the login hero.
 *
 * Four feature tiles cover everything LinkBin does, then the founder tile.
 * Shown once after the opening screen (first screen -> tour -> login) and
 * replayable any time from Settings / About via [TourScreen] again.
 */

data class TourTile(val icon: ImageVector, val tint: Color, val title: String, val body: String)

data class TourPage(
    val kicker: String,
    val title: String,
    val subtitle: String,
    val tiles: List<TourTile>
)

val TOUR_PAGES: List<TourPage> = listOf(
    TourPage(
        "FILES, LINKS & EXPLORER", "Everything, in its bin",
        "Save anything from any app, then find it again in seconds — links, files, documents and photos in one calm home.",
        listOf(
            TourTile(Icons.Rounded.Folder, Color(0xFF0E7C74), "LinkFiles bins", "Unlimited bins inside bins for links and uploads — 4,000+ icons and colours, tags, pins, favourites."),
            TourTile(Icons.Rounded.FolderOpen, Color(0xFF1D6FD1), "Dual-pane Explorer", "Browse the whole phone in two panes, 256 themes. Cut, copy, paste and drag like a computer."),
            TourTile(Icons.Rounded.Search, Color(0xFFE6396B), "Search everything", "One search across links, files, documents, photos and APKs — voice search included."),
            TourTile(Icons.Rounded.Archive, Color(0xFFF5A623), "Archives", "Create ZIP, 7z and TAR; open ZIP, 7z, RAR, TAR, GZ, BZ2 and XZ in place."),
            TourTile(Icons.Rounded.Public, Color(0xFF1D6FD1), "Web & AI hub", "Private browser with ad blocking, dark pages and translate, plus your web & AI services in folders."),
            TourTile(Icons.Rounded.CloudSync, Color(0xFF1D8FBF), "Backup & Vault", "One backup holds the whole app — on the phone, as a file, or in your own Google Drive.")
        )
    ),
    TourPage(
        "CLONE, SHARE & SOULS", "A second copy of any app",
        "Two accounts side by side, chat with other LinkBin users, and send files straight to a nearby phone.",
        listOf(
            TourTile(Icons.Rounded.ContentCopy, Color(0xFF2B9E5B), "AppClone", "A second WhatsApp or a work login inside LinkBin's own clone space — no work profile."),
            TourTile(Icons.Rounded.CloudDone, Color(0xFF1D8FBF), "microG in the clone", "Cloned apps get their own Play Store and Google sign-in, so restores just work."),
            TourTile(Icons.Rounded.InstallMobile, Color(0xFFE85D26), "APK tools", "Install APK, APKS, XAPK and APKM bundles in a queue; extract and back up installed apps."),
            TourTile(Icons.Rounded.Forum, Color(0xFFE6396B), "LinkSouls chat", "One-to-one and group chats by code or email — photos, files to 15 MB, whole link folders."),
            TourTile(Icons.Rounded.Person, Color(0xFF7B4FD0), "Soul ID", "Your profile and picture, seen ticks, 12 chat themes and new-message alerts."),
            TourTile(Icons.Rounded.Share, Color(0xFF0E7C74), "LinkShare", "Send files, apps, folders and whole bins over your local network — fast and account-free.")
        )
    ),
    TourPage(
        "OFFICE, EDITORS & PASSWORDS", "Create, edit, keep safe",
        "A real office, full media editors and a vault for your sign-ins — no need to leave LinkBin.",
        listOf(
            TourTile(Icons.Rounded.Description, Color(0xFF2B579A), "Word editor", ".docx, .txt and .md with fonts, headings, lists, find & replace, print and PDF export."),
            TourTile(Icons.Rounded.TableChart, Color(0xFF1E8A5A), "Excel editor", ".xlsx and .csv with 70+ formulas, formatting, many sheets, sort and freeze panes."),
            TourTile(Icons.Rounded.PictureAsPdf, Color(0xFFE63946), "PDF reader & tools", "Zoom, annotate, rotate, reorder and delete pages, merge PDFs, photos to PDF."),
            TourTile(Icons.Rounded.PhotoLibrary, Color(0xFFE85D26), "Photo editor", "Crop, straighten, light and colour, 16 filters, draw and text — plus a fast gallery."),
            TourTile(Icons.Rounded.Movie, Color(0xFFE6396B), "Video & music", "Join, trim, split and speed video 0.25×–4×; players for video and music, per-app ringtones."),
            TourTile(Icons.Rounded.Password, Color(0xFF7B4FD0), "Passwords & 2FA", "Foldered vault with authenticator codes and autofill, guarded by app lock.")
        )
    ),
    TourPage(
        "KEYBOARD, TOOLS & THEMES", "Make it unmistakably yours",
        "Type, tidy and theme every corner of the phone, with 95 everyday tools always within reach.",
        listOf(
            TourTile(Icons.Rounded.Keyboard, Color(0xFF5B6B82), "LinkKeys keyboard", "1,728 themes, layouts and languages, clipboard history, quick phrases, links one tap away."),
            TourTile(Icons.Rounded.Build, Color(0xFFE85D26), "LinkSolution — 95 tools", "Converters, calculators, QR tools, timers, compass, level, mirror — all offline."),
            TourTile(Icons.Rounded.CleaningServices, Color(0xFF17A398), "Phone care", "Cleaner and hibernator keep the phone quick and roomy, plus a connection speed test."),
            TourTile(Icons.Rounded.Palette, Color(0xFFE6396B), "Themes & icons", "Patterned light and dark themes, 20 colour schemes, icon packs, 18 icon shapes in 17 colours."),
            TourTile(Icons.Rounded.Wallpaper, Color(0xFF1D8FBF), "Wallpapers & fonts", "Theme backgrounds, your colour or photo, imported fonts and a bottom-bar studio."),
            TourTile(Icons.Rounded.Widgets, Color(0xFF7B4FD0), "Shortcuts & widgets", "Your own home-screen shortcuts and widgets, straight into the corners you use most.")
        )
    )
)

/** Floating artwork for each tile's cosmic hero, borrowed from the opening
 *  screen and login hero so the tour sits between them seamlessly. */
private val PAGE_SPRITES: List<List<Int>> = listOf(
    listOf(R.drawable.opening_spl_image, R.drawable.opening_spl_web, R.drawable.spl_saturn, R.drawable.spl_pdf),
    listOf(R.drawable.opening_spl_chat, R.drawable.spl_apk, R.drawable.spl_cloud, R.drawable.opening_spl_lock),
    listOf(R.drawable.spl_word, R.drawable.spl_excel, R.drawable.spl_music, R.drawable.spl_pdf),
    listOf(R.drawable.spl_cloud, R.drawable.opening_spl_image, R.drawable.spl_moon, R.drawable.spl_music),
    listOf(R.drawable.spl_rocket, R.drawable.spl_moon, R.drawable.spl_saturn, R.drawable.spl_planet_o)
)

/** True while the first-run tour still has to be shown. */
fun shouldShowTour(prefs: Prefs): Boolean = !prefs.tourSeen && !prefs.onboarded

/**
 * The sliding-tile tour: [TOUR_PAGES] plus the founder tile, five in all.
 * [onFinished] runs on "Get started" (last tile) and on Skip; the caller
 * decides what comes next (login on first run, back to Settings / About when
 * replayed). Marks the tour as seen when [prefs] is given.
 */
@Composable
fun TourScreen(prefs: Prefs? = null, onFinished: () -> Unit) {
    // The tour is fixed chrome around scrolling cards. Capping the effective
    // font scale keeps the header, dots, buttons and pill fully on screen —
    // nothing clips or overflows — at any system font size, while the card
    // bodies scroll for whatever room the text needs.
    val density = LocalDensity.current
    CompositionLocalProvider(
        LocalDensity provides Density(density.density, density.fontScale.coerceAtMost(1.35f))
    ) {
        TourContent(prefs, onFinished)
    }
}

@Composable
private fun TourContent(prefs: Prefs?, onFinished: () -> Unit) {
    val scope = rememberCoroutineScope()
    val pageCount = TOUR_PAGES.size + 1 // + founder tile
    val pager = rememberPagerState(pageCount = { pageCount })
    val transition = rememberInfiniteTransition(label = "tourFloat")
    val phase by transition.animateFloat(
        initialValue = 0f, targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(7000, easing = LinearEasing), RepeatMode.Restart),
        label = "tourPhase"
    )
    fun finish() {
        prefs?.saveTourSeen(true)
        onFinished()
    }
    val last = pager.currentPage == pageCount - 1

    Box(
        Modifier.fillMaxSize().background(
            Brush.verticalGradient(listOf(Color(0xFFFFFBF2), PaperWhite, CreamDeep))
        )
    ) {
        ScallopPaper(Modifier.matchParentSize())
        // soft colour glows echoing the sky, kept behind the cards
        Box(
            Modifier.align(Alignment.TopStart).offset(x = (-70).dp, y = (-50).dp).size(230.dp)
                .clip(CircleShape)
                .background(Brush.radialGradient(listOf(TealBright.copy(alpha = 0.20f), Color.Transparent)))
        )
        Box(
            Modifier.align(Alignment.BottomEnd).offset(x = 70.dp, y = 60.dp).size(250.dp)
                .clip(CircleShape)
                .background(Brush.radialGradient(listOf(BadgeOrange.copy(alpha = 0.18f), Color.Transparent)))
        )

        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
        ) {
            TourHeader(pager.currentPage, pageCount, last) { finish() }

            HorizontalPager(
                state = pager,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 20.dp),
                pageSpacing = 14.dp,
                beyondBoundsPageCount = 1 // foundation 1.6 name (BOM 2024.06)
            ) { page ->
                val offset = (pager.currentPage - page) + pager.currentPageOffsetFraction
                val settled = 1f - abs(offset).coerceIn(0f, 1f)
                Box(
                    Modifier.fillMaxSize().padding(vertical = 6.dp).graphicsLayer {
                        alpha = 0.45f + 0.55f * settled
                        scaleX = 0.94f + 0.06f * settled
                        scaleY = scaleX
                        rotationY = offset.coerceIn(-1f, 1f) * -9f
                        cameraDistance = 18f * density
                        translationY = (1f - settled) * 14f * density
                    }
                ) {
                    if (page < TOUR_PAGES.size) TourCard(page, TOUR_PAGES[page], phase)
                    else FounderCard(phase)
                }
            }

            TourControls(
                page = pager.currentPage, pageCount = pageCount, last = last,
                onBack = { scope.launch { pager.animateScrollToPage(pager.currentPage - 1) } },
                onDot = { i -> scope.launch { pager.animateScrollToPage(i) } },
                onNext = {
                    if (last) finish()
                    else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
                }
            )
        }
    }
}

/** Cream scallop (fan) pattern from the login screen, drawn faintly. */
@Composable
private fun ScallopPaper(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val r = 30.dp.toPx()
        val stepX = r * 2f
        val stepY = r * 0.92f
        var row = 0
        var y = -r * 0.4f
        while (y < size.height + r) {
            var x = if (row % 2 == 0) -r else 0f
            while (x < size.width + r) {
                drawArc(
                    color = WarmBorder.copy(alpha = 0.42f),
                    startAngle = 180f, sweepAngle = 180f, useCenter = false,
                    topLeft = Offset(x, y), size = Size(stepX, stepX),
                    style = Stroke(width = 1.1.dp.toPx())
                )
                x += stepX
            }
            y += stepY
            row++
        }
    }
}

@Composable
private fun TourHeader(page: Int, pageCount: Int, last: Boolean, onSkip: () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
    val showCounter = maxWidth >= 352.dp
    Row(
        Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Image(painterResource(R.drawable.linkbin_logo), null, Modifier.size(42.dp))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                "LinkBin", color = InkNavy, fontSize = 20.sp, lineHeight = 22.sp,
                fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.5).sp, maxLines = 1
            )
            Text(
                "BLACK LABS TECH", color = MutedInk, fontSize = 8.5.sp, lineHeight = 11.sp,
                fontWeight = FontWeight.Bold, letterSpacing = 2.1.sp, maxLines = 1
            )
        }
        if (showCounter) Text(
            "${page + 1} / $pageCount", color = InkNavy, fontSize = 12.sp,
            fontWeight = FontWeight.Bold, maxLines = 1,
            modifier = Modifier.clip(RoundedCornerShape(50))
                .background(Color.White.copy(alpha = 0.85f))
                .border(1.dp, WarmBorder, RoundedCornerShape(50))
                .padding(horizontal = 12.dp, vertical = 6.dp)
        )
        Spacer(Modifier.width(8.dp))
        // Fixed-width slot so the header never shifts on the last tile.
        Box(Modifier.width(68.dp), contentAlignment = Alignment.CenterEnd) {
            if (!last) {
                Text(
                    "Skip", color = InkNavy, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    modifier = Modifier.shadow(3.dp, RoundedCornerShape(50), clip = false)
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.94f))
                        .border(1.dp, WarmBorder, RoundedCornerShape(50))
                        .clickable(role = Role.Button) { onSkip() }
                        .padding(horizontal = 18.dp, vertical = 8.dp)
                )
            }
        }
    }
    }
}

/** One sliding tile: cosmic hero, title, then pastel feature tiles. */
@Composable
private fun TourCard(index: Int, page: TourPage, phase: Float) {
    Column(
        Modifier.fillMaxSize()
            .shadow(16.dp, RoundedCornerShape(34.dp), clip = false)
            .clip(RoundedCornerShape(34.dp))
            .background(Brush.verticalGradient(listOf(Color.White, PaperWhite)))
            .border(1.dp, WarmBorder, RoundedCornerShape(34.dp))
            .verticalScroll(rememberScrollState())
    ) {
        CosmicHero(index, page.kicker, phase, height = 198)
        Spacer(Modifier.height(20.dp))
        Text(
            page.title, color = InkNavy, fontSize = 29.sp, lineHeight = 34.sp,
            fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp)
        )
        Spacer(Modifier.height(8.dp))
        Text(
            page.subtitle, color = MutedInk, fontSize = 14.5.sp, lineHeight = 20.5.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 28.dp)
        )
        Spacer(Modifier.height(18.dp))
        FeatureGrid(page.tiles)
        Spacer(Modifier.height(20.dp))
    }
}

/**
 * The opening screen's sky in miniature: navy-to-teal gradient, twinkling
 * stars, orbit rings, the basket logo glowing at the centre and the page's
 * file artwork floating around it, over soft waves like the splash finale.
 */
@Composable
private fun CosmicHero(index: Int, kicker: String?, phase: Float, height: Int, showLogo: Boolean = true) {
    Box(
        Modifier.fillMaxWidth().height(height.dp)
            .background(
                Brush.verticalGradient(
                    listOf(DeepNavy, Color(0xFF35245E), Color(0xFF14586B), TealLink)
                )
            )
    ) {
        Canvas(Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            // orbit rings
            rotate(-13f, Offset(w / 2f, h * 0.46f)) {
                drawOval(
                    TealBright.copy(alpha = 0.38f),
                    topLeft = Offset(w * 0.04f, h * 0.10f),
                    size = Size(w * 0.92f, h * 0.72f),
                    style = Stroke(width = 1.6.dp.toPx())
                )
            }
            rotate(9f, Offset(w / 2f, h * 0.46f)) {
                drawOval(
                    GoldLink.copy(alpha = 0.26f),
                    topLeft = Offset(w * 0.13f, h * 0.16f),
                    size = Size(w * 0.74f, h * 0.60f),
                    style = Stroke(width = 1.3.dp.toPx())
                )
            }
            // twinkling stars
            for (i in 0 until 44) {
                val x = ((i * 97 + index * 31) % 100) / 100f * w
                val y = ((i * 57 + index * 17) % 82) / 100f * h
                val tw = abs(sin(phase * 1.4f + i * 1.7f))
                drawCircle(
                    color = (if (i % 5 == 0) GoldLink else Color.White)
                        .copy(alpha = 0.18f + 0.62f * tw),
                    radius = (0.9f + (i % 3) * 0.55f).dp.toPx(),
                    center = Offset(x, y)
                )
            }
            // splash waves along the bottom edge
            for (layer in 0..1) {
                val baseY = h - (14 - layer * 9).dp.toPx()
                val amp = (7 - layer * 2).dp.toPx()
                val path = Path().apply {
                    moveTo(0f, h)
                    var x = 0f
                    while (x <= w) {
                        lineTo(x, baseY + sin(x / w * 4.4f + phase * 0.7f + layer * 1.6f) * amp)
                        x += w / 36f
                    }
                    lineTo(w, h)
                    close()
                }
                drawPath(
                    path,
                    if (layer == 0) PaperWhite.copy(alpha = 0.16f)
                    else Color.White.copy(alpha = 0.10f)
                )
            }
        }
        // glow behind the basket / portrait
        Box(
            Modifier.align(Alignment.TopCenter).offset(y = 2.dp).size(176.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        listOf(Color.White.copy(alpha = 0.50f), Color.Transparent)
                    )
                )
        )
        if (showLogo) {
            Image(
                painterResource(R.drawable.linkbin_logo), null,
                Modifier.align(Alignment.TopCenter)
                    .offset(y = (14f + sin(phase + index) * 4f).dp)
                    .size(122.dp)
            )
        }
        val sprites = PAGE_SPRITES[index % PAGE_SPRITES.size]
        val slots = listOf(
            Alignment.TopStart to 54, Alignment.TopEnd to 56,
            Alignment.CenterStart to 46, Alignment.CenterEnd to 48
        )
        sprites.forEachIndexed { i, res ->
            val (align, size) = slots[i % slots.size]
            Image(
                painterResource(res), null,
                Modifier.align(align)
                    .offset(
                        x = when (align) {
                            Alignment.TopStart, Alignment.CenterStart -> 14.dp
                            else -> (-14).dp
                        },
                        y = (when (align) {
                            Alignment.TopStart, Alignment.TopEnd -> 12f
                            else -> 30f
                        } + sin(phase * 1.15f + i * 1.9f + index) * 5f).dp
                    )
                    .size(size.dp)
                    .graphicsLayer { rotationZ = sin(phase + i * 2.1f) * 5f }
            )
        }
        if (kicker != null) {
            BoxWithConstraints(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 13.dp),
                contentAlignment = Alignment.Center
            ) {
                val fit = ((maxWidth.value - 34f) /
                    (kicker.length * 0.88f * LocalDensity.current.fontScale))
                    .coerceIn(7.5f, 10.5f)
                Text(
                    kicker, color = TealLink, fontSize = fit.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (fit * 0.19f).sp, textAlign = TextAlign.Center,
                    maxLines = 1, softWrap = false,
                    modifier = Modifier
                        .shadow(5.dp, RoundedCornerShape(50), clip = false)
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.95f))
                        .border(1.dp, WarmBorder, RoundedCornerShape(50))
                        .padding(horizontal = 16.dp, vertical = 7.dp)
                )
            }
        }
    }
}

/** Pastel feature tiles in the login screen's tile style. Column count
 *  follows the width actually available per unit of font scale, so tiles
 *  never squeeze text at large font sizes — they stack instead. */
@Composable
private fun FeatureGrid(tiles: List<TourTile>) {
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        val effective = maxWidth.value / LocalDensity.current.fontScale
        val columns = when {
            effective >= 560f -> 3
            effective >= 272f -> 2
            else -> 1
        }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            tiles.chunked(columns).forEach { rowTiles ->
                Row(
                    Modifier.fillMaxWidth().height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    rowTiles.forEach { tile ->
                        FeatureTile(tile, Modifier.weight(1f).fillMaxHeight())
                    }
                    repeat(columns - rowTiles.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun FeatureTile(tile: TourTile, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(20.dp, 20.dp, 20.dp, 8.dp)
    Column(
        modifier
            .shadow(3.dp, shape, clip = false)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(lerp(Color.White, tile.tint, 0.15f), Color.White.copy(alpha = 0.92f))
                )
            )
            .border(1.dp, tile.tint.copy(alpha = 0.28f), shape)
            .padding(13.dp)
    ) {
        Box(
            Modifier.size(40.dp)
                .shadow(4.dp, RoundedCornerShape(13.dp, 13.dp, 13.dp, 5.dp), clip = false)
                .clip(RoundedCornerShape(13.dp, 13.dp, 13.dp, 5.dp))
                .background(
                    Brush.linearGradient(listOf(tile.tint, tile.tint.copy(alpha = 0.72f)))
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(tile.icon, null, Modifier.size(22.dp), tint = Color.White)
        }
        Spacer(Modifier.height(10.dp))
        Text(
            tile.title, color = InkNavy, fontSize = 14.sp, lineHeight = 17.5.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(4.dp))
        Text(tile.body, color = MutedInk, fontSize = 12.sp, lineHeight = 16.5.sp)
    }
}

/** Final tile: the founder and the company behind LinkBin. No feature
 *  pills — just the portrait, the name, and the company in full. */
@Composable
private fun FounderCard(phase: Float) {
    Column(
        Modifier.fillMaxSize()
            .shadow(16.dp, RoundedCornerShape(34.dp), clip = false)
            .clip(RoundedCornerShape(34.dp))
            .background(Brush.verticalGradient(listOf(Color.White, PaperWhite)))
            .border(1.dp, WarmBorder, RoundedCornerShape(34.dp))
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(Modifier.fillMaxWidth().height(308.dp)) {
            CosmicHero(TOUR_PAGES.size, null, phase, height = 196, showLogo = false)
            FounderPortrait(
                Modifier.align(Alignment.BottomCenter)
                    .offset(y = (sin(phase) * 3f).dp)
            )
        }
        Spacer(Modifier.height(18.dp))
        Text(
            "Mr Malic Muneeb", color = InkNavy, fontSize = 27.sp, lineHeight = 32.sp,
            fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp)
        )
        Spacer(Modifier.height(5.dp))
        Text(
            "FOUNDER", color = TealLink, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold,
            letterSpacing = 3.4.sp, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp)
        )
        Spacer(Modifier.height(12.dp))
        // Big company name, sized to the card so it always fits on one line.
        BoxWithConstraints(
            Modifier.fillMaxWidth().padding(horizontal = 18.dp),
            contentAlignment = Alignment.Center
        ) {
            val fit = (maxWidth.value / (11.4f * LocalDensity.current.fontScale))
                .coerceIn(17f, 36f)
            Text(
                "BLACK LABS TECH", color = InkNavy, fontSize = fit.sp,
                fontWeight = FontWeight.ExtraBold, letterSpacing = (fit * 0.12f).sp,
                textAlign = TextAlign.Center, maxLines = 1, softWrap = false
            )
        }
        Spacer(Modifier.height(12.dp))
        Box(
            Modifier.width(124.dp).height(5.dp).clip(RoundedCornerShape(50))
                .background(
                    Brush.horizontalGradient(listOf(TealBright, GoldLink, BadgeOrange))
                )
        )
        Spacer(Modifier.height(16.dp))
        Text(
            "Black Labs Tech designs and builds apps for every platform — turning " +
                "everyday problems into fast, private and beautifully simple software. " +
                "LinkBin is our flagship: one calm, capable home for everything on your phone.",
            color = MutedInk, fontSize = 14.5.sp, lineHeight = 21.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 28.dp)
        )
        Spacer(Modifier.height(18.dp))
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 72.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.weight(1f).height(1.dp).background(WarmBorder))
            Box(
                Modifier.padding(horizontal = 10.dp).size(7.dp).clip(CircleShape)
                    .background(Brush.linearGradient(listOf(TealBright, BadgeOrange)))
            )
            Box(Modifier.weight(1f).height(1.dp).background(WarmBorder))
        }
        Spacer(Modifier.height(14.dp))
        Text(
            "At your service.", color = BadgeOrange, fontSize = 20.sp, lineHeight = 25.sp,
            fontWeight = FontWeight.ExtraBold, fontStyle = FontStyle.Italic,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp)
        )
        Spacer(Modifier.height(22.dp))
    }
}

/** Dots, back, Next / Get started and the company pill — all inside the
 *  screen with margins, in space reserved outside the pager. */
@Composable
private fun TourControls(
    page: Int, pageCount: Int, last: Boolean,
    onBack: () -> Unit, onDot: (Int) -> Unit, onNext: () -> Unit
) {
    Column(
        Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            repeat(pageCount) { i ->
                val selected = i == page
                val dotWidth by animateDpAsState(if (selected) 30.dp else 9.dp, label = "tourDot")
                Box(
                    Modifier.size(width = 36.dp, height = 26.dp)
                        .clickable(role = Role.Button) { onDot(i) },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        Modifier.height(9.dp).width(dotWidth).clip(RoundedCornerShape(50))
                            .background(
                                if (selected) Brush.horizontalGradient(
                                    listOf(TealBright, GoldLink, BadgeOrange)
                                )
                                else Brush.horizontalGradient(
                                    listOf(MutedInk.copy(alpha = 0.32f), MutedInk.copy(alpha = 0.32f))
                                )
                            )
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            // Reserved slot: Next keeps its width on the first tile too.
            Box(Modifier.size(56.dp), contentAlignment = Alignment.Center) {
                if (page > 0) {
                    Box(
                        Modifier.size(56.dp)
                            .shadow(5.dp, CircleShape, clip = false)
                            .clip(CircleShape).background(Color.White)
                            .border(1.dp, WarmBorder, CircleShape)
                            .clickable(role = Role.Button) { onBack() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = InkNavy)
                    }
                }
            }
            Spacer(Modifier.width(12.dp))
            Box(
                Modifier.weight(1f).heightIn(min = 58.dp)
                    .shadow(11.dp, RoundedCornerShape(20.dp), clip = false)
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        Brush.horizontalGradient(
                            if (last) listOf(Color(0xFFFF8A2A), BadgeOrange, Color(0xFFF04E00))
                            else listOf(TealBright, TealLink)
                        )
                    )
                    .clickable(role = Role.Button) { onNext() }
                    .padding(horizontal = 18.dp, vertical = 13.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (last) "Get started" else "Next", color = Color.White,
                        fontSize = 18.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                    Spacer(Modifier.width(8.dp))
                    Icon(
                        Icons.AutoMirrored.Rounded.ArrowForward, null,
                        Modifier.size(22.dp), tint = Color.White
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            BlackLabsPill((maxWidth.value / 700f).coerceIn(0.36f, 0.48f))
        }
    }
}

/**
 * Replay entry point for Settings / About: a tappable row that opens the
 * tour again. Wire it to a page/overlay that shows [TourScreen] with
 * onFinished returning to the previous screen.
 */
@Composable
fun ReplayTourRow(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(20.dp, 20.dp, 20.dp, 8.dp)
    Row(
        modifier.fillMaxWidth()
            .shadow(4.dp, shape, clip = false)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(lerp(Color.White, TealLink, 0.13f), Color.White.copy(alpha = 0.94f))
                )
            )
            .border(1.dp, TealLink.copy(alpha = 0.26f), shape)
            .clickable(role = Role.Button) { onClick() }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(44.dp).clip(RoundedCornerShape(14.dp, 14.dp, 14.dp, 5.dp))
                .background(Brush.linearGradient(listOf(TealBright, BadgeOrange))),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.AutoAwesome, null, Modifier.size(24.dp), tint = Color.White)
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                "Replay the LinkBin tour", color = InkNavy, fontSize = 16.sp,
                lineHeight = 20.sp, fontWeight = FontWeight.Bold
            )
            Text(
                "Five tiles through every feature, by Black Labs Tech",
                color = MutedInk, fontSize = 13.sp, lineHeight = 17.sp
            )
        }
        Spacer(Modifier.width(8.dp))
        Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, tint = InkNavy.copy(alpha = 0.6f))
    }
}

/** Framed founder portrait, shared by the tour finale and About credits.
 *  The portrait ships in the app as assets/founder_portrait.b64. */
@Composable
fun FounderPortrait(modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    Box(
        modifier
            .shadow(16.dp, RoundedCornerShape(30.dp), clip = false)
            .clip(RoundedCornerShape(30.dp))
            .background(Brush.linearGradient(listOf(GoldLink, TealBright, BadgeOrange)))
            .padding(4.dp)
    ) {
        Box(
            Modifier.clip(RoundedCornerShape(27.dp))
                .border(1.5.dp, Color(0xFFFFE9B8), RoundedCornerShape(27.dp))
                .padding(3.dp)
        ) {
            val portrait = remember(ctx) {
                try {
                    val b64 = ctx.assets.open("founder_portrait.b64").bufferedReader().readText()
                    val bytes = android.util.Base64.decode(b64, android.util.Base64.DEFAULT)
                    android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                        ?.asImageBitmap()
                } catch (_: Throwable) { null }
            }
            if (portrait != null) {
                Image(
                    bitmap = portrait,
                    contentDescription = "Mr Malic Muneeb, Founder of Black Labs Tech",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(width = 164.dp, height = 218.dp)
                        .clip(RoundedCornerShape(24.dp))
                )
            } else {
                Box(
                    Modifier.size(width = 164.dp, height = 218.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(
                            Brush.verticalGradient(listOf(DeepNavy, TealLink))
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.Person, "Mr Malic Muneeb, Founder of Black Labs Tech",
                        Modifier.size(72.dp), tint = Color.White.copy(alpha = 0.85f)
                    )
                }
            }
        }
    }
}
