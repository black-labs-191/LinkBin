package com.blacklabs.linkbin.ui.splash

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.blacklabs.linkbin.R
import com.blacklabs.linkbin.data.Prefs
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sin

/**
 * First-run tour: five sliding tiles in the first screen's clean cream
 * design — four that cover everything LinkBin does, then the founder tile.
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
            TourTile(Icons.Rounded.Folder, Color(0xFF0E7C74), "LinkFiles bins", "Unlimited bins inside bins for links and uploads, with 4,000+ icons and colours, tags, pins and favourites."),
            TourTile(Icons.Rounded.FolderOpen, Color(0xFF1D6FD1), "Dual-pane Explorer", "Browse the whole phone in two panes with quick folders and 256 themes. Cut, copy, paste and drag like a computer."),
            TourTile(Icons.Rounded.Search, Color(0xFFE6396B), "Search everything", "One search across links, files, documents, photos and APKs — with voice search when your hands are busy."),
            TourTile(Icons.Rounded.Archive, Color(0xFFF5A623), "Archives", "Create ZIP, 7z and TAR; open ZIP, 7z, RAR, TAR, GZ, BZ2 and XZ without another app."),
            TourTile(Icons.Rounded.Public, Color(0xFF1D6FD1), "Web & AI hub", "A private browser for mobile and desktop sites with ad blocking, dark pages and translate, plus your web & AI services in folders."),
            TourTile(Icons.Rounded.CloudSync, Color(0xFF1D8FBF), "Backup & Vault", "One backup holds the whole app — on the phone, as a file, or in your own Google Drive, on a schedule.")
        )
    ),
    TourPage(
        "CLONE, SHARE & SOULS", "A second copy of any app",
        "Two accounts side by side, chat with other LinkBin users, and send files straight to a nearby phone.",
        listOf(
            TourTile(Icons.Rounded.ContentCopy, Color(0xFF2B9E5B), "AppClone", "A second WhatsApp, a work account or a test login inside LinkBin's own clone space — no work profile needed."),
            TourTile(Icons.Rounded.CloudDone, Color(0xFF1D8FBF), "microG inside the clone", "Cloned apps get their own Play Store and Google sign-in, so restores and second logins just work."),
            TourTile(Icons.Rounded.InstallMobile, Color(0xFFE85D26), "APK installer & extractor", "Install APK, APKS, XAPK and APKM bundles in a queue, and back up installed apps to share or keep."),
            TourTile(Icons.Rounded.Forum, Color(0xFFE6396B), "LinkSouls chat", "One-to-one and group chats by code or email, with photos, files up to 15 MB and whole folders of links."),
            TourTile(Icons.Rounded.Person, Color(0xFF7B4FD0), "Soul ID", "Your profile and picture, seen ticks, 12 chat themes and new-message alerts."),
            TourTile(Icons.Rounded.Share, Color(0xFF0E7C74), "LinkShare", "Send files, apps, folders and whole bins over your local network — fast, direct and account-free.")
        )
    ),
    TourPage(
        "OFFICE, EDITORS & PASSWORDS", "Create, edit, keep safe",
        "A real office, full media editors and a vault for your sign-ins — no need to leave LinkBin.",
        listOf(
            TourTile(Icons.Rounded.Description, Color(0xFF2B579A), "Word editor", ".docx, .txt and .md with fonts, colours, headings, lists, find & replace, print and PDF export."),
            TourTile(Icons.Rounded.TableChart, Color(0xFF1E8A5A), "Excel editor", ".xlsx and .csv with 70+ formulas, formatting, several sheets, sort, freeze panes and export."),
            TourTile(Icons.Rounded.PictureAsPdf, Color(0xFFE63946), "PDF reader & tools", "Zoom, annotate, rotate, reorder and delete pages, merge PDFs and turn photos into PDF."),
            TourTile(Icons.Rounded.PhotoLibrary, Color(0xFFE85D26), "Photo editor & gallery", "Crop, straighten, adjust light and colour, 16 filters, draw and add text — plus a fast photo viewer."),
            TourTile(Icons.Rounded.Movie, Color(0xFFE6396B), "Video & music", "Join, trim, split and speed video 0.25×–4× with filters and titles; players for video and music, and ringtones per app."),
            TourTile(Icons.Rounded.Password, Color(0xFF7B4FD0), "Passwords & 2FA", "Foldered password vault with authenticator codes and autofill across apps and browser, guarded by app lock.")
        )
    ),
    TourPage(
        "KEYBOARD, TOOLS & THEMES", "Make it unmistakably yours",
        "Type, tidy and theme every corner of the phone, with 95 everyday tools always within reach.",
        listOf(
            TourTile(Icons.Rounded.Keyboard, Color(0xFF5B6B82), "LinkKeys keyboard", "1,728 themes, layouts and languages, clipboard history, quick phrases and your links one tap away."),
            TourTile(Icons.Rounded.Build, Color(0xFFE85D26), "LinkSolution — 95 tools", "Converters, calculators, QR tools, timers, compass, level, mirror and much more, all offline."),
            TourTile(Icons.Rounded.CleaningServices, Color(0xFF17A398), "Phone care", "Cleaner and hibernator keep the phone quick — with a mini game while you wait — plus a connection speed test."),
            TourTile(Icons.Rounded.Palette, Color(0xFFE6396B), "Themes & icons", "Patterned light and dark themes in 20 colour schemes, icon packs, and 18 app-icon shapes in 17 colours."),
            TourTile(Icons.Rounded.Wallpaper, Color(0xFF1D8FBF), "Wallpapers & bars", "Theme backgrounds, your colour or photo, imported fonts, a bottom-bar studio, widgets and your own shortcuts."),
            TourTile(Icons.Rounded.Tune, Color(0xFF0E7C74), "Cleaner & phone care", "Safe cache cleaning, storage care and speed tools that never remove your apps.")
        )
    )
)

/** Medallion icon + tint for each of the four feature tiles. */
private val PAGE_MARKS = listOf(
    Icons.Rounded.FolderOpen to Color(0xFF0E7C74),
    Icons.Rounded.ContentCopy to Color(0xFF2B9E5B),
    Icons.Rounded.Description to Color(0xFF2B579A),
    Icons.Rounded.Keyboard to Color(0xFF7B4FD0)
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
    val scope = rememberCoroutineScope()
    val pageCount = TOUR_PAGES.size + 1 // + founder tile
    val pager = rememberPagerState(pageCount = { pageCount })
    var t by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        val start = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            t = ((now - start) / 1_000_000_000f) % 3600f
        }
    }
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
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    painterResource(R.drawable.linkbin_logo), null,
                    Modifier.size(38.dp)
                )
                Spacer(Modifier.width(9.dp))
                Text(
                    "LinkBin", color = InkNavy, fontSize = 21.sp,
                    fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.5).sp
                )
                Spacer(Modifier.weight(1f))
                if (!last) {
                    Text(
                        "Skip", color = InkNavy, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.shadow(3.dp, RoundedCornerShape(50), clip = false)
                            .clip(RoundedCornerShape(50))
                            .background(Color.White.copy(alpha = 0.94f))
                            .border(1.dp, WarmBorder, RoundedCornerShape(50))
                            .clickable { finish() }
                            .padding(horizontal = 18.dp, vertical = 8.dp)
                    )
                }
            }

            HorizontalPager(pager, Modifier.weight(1f)) { page ->
                val offset = (pager.currentPage - page) + pager.currentPageOffsetFraction
                Box(
                    Modifier.fillMaxSize().graphicsLayer {
                        alpha = 1f - abs(offset).coerceIn(0f, 1f) * 0.55f
                        scaleX = 1f - abs(offset).coerceIn(0f, 1f) * 0.05f
                        scaleY = scaleX
                    }
                ) {
                    if (page < TOUR_PAGES.size) TourPageContent(page, TOUR_PAGES[page], t)
                    else FounderPage(t)
                }
            }

            // dots + navigation
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    repeat(pageCount) { i ->
                        val selected = i == pager.currentPage
                        val w by animateFloatAsState(if (selected) 30f else 9f, label = "dot")
                        Box(
                            Modifier.height(9.dp).width(w.dp).clip(RoundedCornerShape(50))
                                .background(
                                    if (selected) Brush.horizontalGradient(listOf(TealBright, BadgeOrange))
                                    else Brush.horizontalGradient(listOf(WarmBorder, WarmBorder))
                                )
                                .clickable { scope.launch { pager.animateScrollToPage(i) } }
                        )
                    }
                }
                Spacer(Modifier.height(15.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    if (pager.currentPage > 0) {
                        Box(
                            Modifier.size(56.dp)
                                .shadow(4.dp, CircleShape, clip = false)
                                .clip(CircleShape).background(Color.White)
                                .border(1.dp, WarmBorder, CircleShape)
                                .clickable { scope.launch { pager.animateScrollToPage(pager.currentPage - 1) } },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = InkNavy)
                        }
                        Spacer(Modifier.width(14.dp))
                    }
                    Box(
                        Modifier.weight(1f).height(58.dp)
                            .shadow(10.dp, RoundedCornerShape(20.dp), clip = false)
                            .clip(RoundedCornerShape(20.dp))
                            .background(
                                Brush.horizontalGradient(
                                    if (last) listOf(BadgeOrange, Color(0xFFF04E00))
                                    else listOf(TealBright, TealLink)
                                )
                            )
                            .clickable {
                                if (last) finish()
                                else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                if (last) "Get started" else "Next", color = Color.White,
                                fontSize = 18.sp, fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.width(8.dp))
                            Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, tint = Color.White)
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                BlackLabsPill(0.42f)
            }
        }
    }
}

@Composable
private fun TourPageContent(index: Int, page: TourPage, t: Float) {
    val (markIcon, markTint) = PAGE_MARKS[index % PAGE_MARKS.size]
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(8.dp))
        Box(
            Modifier.size(78.dp)
                .offset(y = (sin(t * 1.35f + index * 1.4f) * 4f).dp)
                .shadow(10.dp, RoundedCornerShape(26.dp), clip = false)
                .clip(RoundedCornerShape(26.dp))
                .background(
                    Brush.linearGradient(listOf(markTint, markTint.copy(alpha = 0.72f)))
                )
                .border(1.dp, Color.White.copy(alpha = 0.55f), RoundedCornerShape(26.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(markIcon, null, Modifier.size(40.dp), tint = Color.White)
        }
        Spacer(Modifier.height(16.dp))
        Text(
            page.kicker, color = TealLink, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold,
            letterSpacing = 2.4.sp, textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(6.dp))
        Text(
            page.title, color = InkNavy, fontSize = 30.sp, lineHeight = 36.sp,
            fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Text(
            page.subtitle, color = MutedInk, fontSize = 15.sp, lineHeight = 21.sp,
            textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 6.dp)
        )
        Spacer(Modifier.height(18.dp))

        Column(
            Modifier.fillMaxWidth()
                .shadow(8.dp, RoundedCornerShape(28.dp), clip = false)
                .clip(RoundedCornerShape(28.dp))
                .background(Color.White.copy(alpha = 0.96f))
                .border(1.dp, WarmBorder, RoundedCornerShape(28.dp))
                .padding(vertical = 6.dp)
        ) {
            page.tiles.forEachIndexed { i, tile ->
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier.size(46.dp).clip(RoundedCornerShape(15.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(tile.tint, tile.tint.copy(alpha = 0.72f))
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(tile.icon, null, Modifier.size(25.dp), tint = Color.White)
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            tile.title, color = InkNavy, fontSize = 15.5.sp,
                            fontWeight = FontWeight.Bold, lineHeight = 19.sp
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(tile.body, color = MutedInk, fontSize = 13.sp, lineHeight = 18.sp)
                    }
                }
                if (i < page.tiles.lastIndex) {
                    Box(
                        Modifier.fillMaxWidth().padding(start = 76.dp, end = 16.dp)
                            .height(1.dp).background(WarmBorder.copy(alpha = 0.55f))
                    )
                }
            }
        }
        Spacer(Modifier.height(14.dp))
    }
}

/** Final tile: the founder and the company behind LinkBin. */
@Composable
private fun FounderPage(t: Float) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(8.dp))
        Text(
            "BLACK LABS TECH", color = TealLink, fontSize = 12.sp,
            fontWeight = FontWeight.ExtraBold, letterSpacing = 2.8.sp,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(6.dp))
        Text(
            "Crafted with passion", color = InkNavy, fontSize = 30.sp, lineHeight = 36.sp,
            fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(18.dp))

        Column(
            Modifier.fillMaxWidth()
                .shadow(10.dp, RoundedCornerShape(30.dp), clip = false)
                .clip(RoundedCornerShape(30.dp))
                .background(Color.White.copy(alpha = 0.97f))
                .border(1.dp, WarmBorder, RoundedCornerShape(30.dp))
                .padding(horizontal = 24.dp, vertical = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            FounderPortrait(
                Modifier.offset(y = (sin(t * 1.35f) * 3f).dp)
            )
            Spacer(Modifier.height(16.dp))
            Text(
                "Mr Malic Muneeb", color = InkNavy, fontSize = 25.sp,
                fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(3.dp))
            Text(
                "FOUNDER, BLACK LABS TECH", color = TealLink, fontSize = 12.sp,
                fontWeight = FontWeight.Bold, letterSpacing = 1.8.sp,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(14.dp))
            Text(
                "Black Labs Tech designs and builds apps for every platform — turning " +
                    "everyday problems into fast, private and beautifully simple software. " +
                    "LinkBin is our flagship: one calm, capable home for everything on your phone.",
                color = MutedInk, fontSize = 14.5.sp, lineHeight = 21.sp,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(16.dp))
            Text(
                "At your service.", color = BadgeOrange, fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center
            )
        }

        Spacer(Modifier.height(18.dp))
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            FeaturePillRows(minOf(maxWidth.value, 560f) / SCENE_W, Modifier.fillMaxWidth())
        }
        Spacer(Modifier.height(14.dp))
    }
}

/**
 * Replay entry point for Settings / About: a tappable row that opens the
 * tour again. Wire it to a page/overlay that shows [TourScreen] with
 * onFinished returning to the previous screen.
 */
@Composable
fun ReplayTourRow(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth()
            .shadow(4.dp, RoundedCornerShape(20.dp), clip = false)
            .clip(RoundedCornerShape(20.dp))
            .background(Color.White.copy(alpha = 0.96f))
            .border(1.dp, WarmBorder, RoundedCornerShape(20.dp))
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(44.dp).clip(RoundedCornerShape(14.dp))
                .background(Brush.linearGradient(listOf(TealBright, BadgeOrange))),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.AutoAwesome, null, Modifier.size(24.dp), tint = Color.White)
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text("Replay the LinkBin tour", color = InkNavy, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text(
                "Five tiles through every feature, by Black Labs Tech",
                color = MutedInk, fontSize = 13.sp
            )
        }
        Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, tint = InkNavy.copy(alpha = 0.6f))
    }
}

/** Framed founder portrait, shared by the tour finale and About credits. */
@Composable
fun FounderPortrait(modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    Box(
        modifier
            .shadow(14.dp, RoundedCornerShape(30.dp), clip = false)
            .clip(RoundedCornerShape(30.dp))
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFFF6C453), Color(0xFF17A398), Color(0xFFF2762E))
                )
            )
            .padding(4.dp)
    ) {
        Box(
            Modifier.clip(RoundedCornerShape(27.dp))
                .border(1.5.dp, Color(0xFFFFE9B8), RoundedCornerShape(27.dp))
                .padding(3.dp)
        ) {
            val portrait = remember {
                try {
                    val b64 = ctx.assets.open("founder_portrait.b64").bufferedReader().readText()
                    val bytes = android.util.Base64.decode(b64, android.util.Base64.DEFAULT)
                    android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                        ?.asImageBitmap()
                } catch (_: Throwable) { null }
            }
            if (portrait != null) Image(
                bitmap = portrait,
                contentDescription = "Mr Malic Muneeb, Founder of Black Labs Tech",
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(width = 164.dp, height = 218.dp)
                    .clip(RoundedCornerShape(24.dp))
            )
        }
    }
}
