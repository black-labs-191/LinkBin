package com.blacklabs.linkbin.wallpapers

import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Architecture
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Forest
import androidx.compose.material.icons.rounded.Gradient
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.HorizontalRule
import androidx.compose.material.icons.rounded.LocalFlorist
import androidx.compose.material.icons.rounded.LocationCity
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mosque
import androidx.compose.material.icons.rounded.Nature
import androidx.compose.material.icons.rounded.Nightlight
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Terrain
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.blacklabs.linkbin.R
import com.blacklabs.linkbin.ui.common.Icon
import com.blacklabs.linkbin.ui.common.ToolPill
import com.blacklabs.linkbin.ui.hub.ToolCard
import com.blacklabs.linkbin.ui.hub.ToolEmpty
import com.blacklabs.linkbin.ui.hub.ToolGradientButton
import com.blacklabs.linkbin.ui.hub.ToolSearch
import com.blacklabs.linkbin.ui.hub.ToolSection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Wallpapers: unlimited home/lock wallpapers for the Android launcher.
 * Browse endless categories/search, preview in a phone frame with crop,
 * blur and dim, apply to home / lock / both, download, favourite, share,
 * use your own photo — or let auto-change rotate them on a schedule.
 * (LinkBin's own in-app background lives in Themes; this is the phone's.)
 */

private enum class WpTab(val label: String, val icon: ImageVector) {
    BROWSE("Browse", Icons.Rounded.GridView),
    FAVORITES("Favorites", Icons.Rounded.Favorite),
    DOWNLOADS("Downloads", Icons.Rounded.Download),
    AUTO("Auto change", Icons.Rounded.Schedule)
}

private fun categoryIcon(key: String): ImageVector = when (key) {
    "nature" -> Icons.Rounded.Nature
    "abstract" -> Icons.Rounded.AutoAwesome
    "amoled" -> Icons.Rounded.DarkMode
    "space" -> Icons.Rounded.RocketLaunch
    "architecture" -> Icons.Rounded.Architecture
    "minimal" -> Icons.Rounded.HorizontalRule
    "islamic" -> Icons.Rounded.Mosque
    "mountains" -> Icons.Rounded.Terrain
    "ocean" -> Icons.Rounded.Waves
    "forest" -> Icons.Rounded.Forest
    "sunset" -> Icons.Rounded.WbSunny
    "night" -> Icons.Rounded.Nightlight
    "city" -> Icons.Rounded.LocationCity
    "gradient" -> Icons.Rounded.Gradient
    "neon" -> Icons.Rounded.Bolt
    "flowers" -> Icons.Rounded.LocalFlorist
    "animals" -> Icons.Rounded.Pets
    "cars" -> Icons.Rounded.DirectionsCar
    "picsum" -> Icons.Rounded.PhotoLibrary
    "generated" -> Icons.Rounded.Brush
    else -> Icons.Rounded.Wallpaper
}

private val Accent = Color(0xFF6C47E0)
private val Accent2 = Color(0xFFD6336C)

// Light premium palette: cream paper, white cards, ink text, violet/rose accent.
private val WpInk = Color(0xFF1B2436)
private val WpMuted = Color(0xFF667085)
private val WpHairline = Color(0xFFE9E0D2)
private val WpCream = Brush.verticalGradient(
    listOf(Color(0xFFFFFBF1), Color(0xFFFAF5EC), Color(0xFFF4EFFA))
)

/**
 * Wallpapers is always a light cream surface — gallery, preview and auto
 * change alike — even when the rest of LinkBin uses a dark look.
 */
private val WallpapersLightScheme = lightColorScheme(
    primary = Accent, onPrimary = Color.White,
    primaryContainer = Color(0xFFEBE4FF), onPrimaryContainer = Color(0xFF2E1065),
    secondary = Accent2, onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFE0EA), onSecondaryContainer = Color(0xFF5C0A26),
    tertiary = Color(0xFF0B7A75), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD6F0EC), onTertiaryContainer = Color(0xFF0A3F39),
    background = Color(0xFFFBF7ED), onBackground = WpInk,
    surface = Color(0xFFFBF7ED), onSurface = WpInk,
    surfaceVariant = Color(0xFFF1EBDC), onSurfaceVariant = Color(0xFF55607A),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFFFFDF8),
    surfaceContainer = Color.White, surfaceContainerHigh = Color(0xFFFAF5E9),
    surfaceContainerHighest = Color(0xFFF3EDE0),
    outline = Color(0xFFB9AE97), outlineVariant = WpHairline
)

@Composable
fun WallpapersScreen(onBack: () -> Unit = {}) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { WallpaperPrefs(ctx) }

    fun toast(msg: String) {
        Toast.makeText(ctx, msg, Toast.LENGTH_LONG).show()
    }

    var tab by remember { mutableStateOf(WpTab.BROWSE) }
    var categoryKey by remember { mutableStateOf(prefs.lastCategory) }
    var queryText by remember { mutableStateOf("") }
    var submittedQuery by remember { mutableStateOf("") }
    var columns by remember { mutableIntStateOf(prefs.gridColumns) }
    var online by remember { mutableStateOf(WallpaperEngine.isOnline(ctx)) }

    // ---- feed state ----
    val items = remember { mutableStateListOf<WallpaperItem>() }
    var page by remember { mutableIntStateOf(1) }
    var loading by remember { mutableStateOf(true) }
    var loadingMore by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf("") }
    var feedSeed by remember { mutableStateOf<String?>(null) }
    var reloadTick by remember { mutableIntStateOf(0) }

    suspend fun loadPage(p: Int, replace: Boolean) {
        val cat = WallpaperEngine.category(categoryKey)
        val result = runCatching {
            WallpaperEngine.fetchPage(cat, submittedQuery, p, feedSeed)
        }.getOrNull()
        if (replace) items.clear()
        if (result != null) {
            val known = items.map { it.id }.toHashSet()
            items.addAll(result.items.filter { it.id !in known })
            if (result.note.isNotBlank()) note = result.note else if (replace) note = ""
            feedSeed = result.seed ?: feedSeed
        } else if (replace) {
            note = "Could not load wallpapers. Online wallpapers need internet — " +
                "Generated, Favorites and Downloads work offline."
            items.addAll(WallpaperEngine.generatedPage(1).items)
        }
    }

    LaunchedEffect(categoryKey, submittedQuery, reloadTick) {
        loading = true
        page = 1
        feedSeed = null
        online = WallpaperEngine.isOnline(ctx)
        loadPage(1, replace = true)
        loading = false
    }

    // ---- favourites / downloads ----
    var favTick by remember { mutableIntStateOf(0) }
    val favorites = remember(favTick) { prefs.favorites() }
    val favoriteIds = remember(favorites) { favorites.map { it.id }.toSet() }
    var dlTick by remember { mutableIntStateOf(0) }
    val downloads = remember(dlTick) { WallpaperEngine.listDownloads(ctx) }

    // ---- preview (declared early: favourite-caching uses the own-photo bitmap) ----
    var previewItem by remember { mutableStateOf<WallpaperItem?>(null) }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }

    fun toggleFavorite(item: WallpaperItem) {
        val nowFavorite = prefs.toggleFavorite(item)
        favTick++
        toast(if (nowFavorite) "Added to favorites" else "Removed from favorites")
        if (nowFavorite && item.localPath == null && item.generatedSeed == null) {
            // Cache a local copy so the favourite works offline / in auto-change.
            val ownBitmap = if (item.id == previewItem?.id) previewBitmap else null
            scope.launch {
                val bmp = ownBitmap ?: WallpaperEngine.loadBitmap(ctx, item) ?: return@launch
                val cached = withContext(Dispatchers.IO) {
                    WallpaperEngine.cacheDownload(ctx, item, bmp)
                }
                prefs.updateFavorite(cached)
                favTick++
                dlTick++
            }
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val bmp = WallpaperEngine.loadUriBitmap(ctx, uri)
                if (bmp == null) {
                    toast("That photo could not be read")
                } else {
                    previewBitmap = bmp
                    previewItem = WallpaperItem(
                        id = "own-" + System.currentTimeMillis(),
                        title = "Your photo",
                        thumbUrl = "", fullUrl = "",
                        source = "Your photo",
                        width = bmp.width, height = bmp.height
                    )
                }
            }
        }
    }

    com.blacklabs.linkbin.InnerBackHandler(previewItem != null) {
        previewItem = null
        previewBitmap = null
    }

    val parentTypography = MaterialTheme.typography
    val parentShapes = MaterialTheme.shapes
    MaterialTheme(colorScheme = WallpapersLightScheme, typography = parentTypography, shapes = parentShapes) {
    // Top inset with a floor: status-bar / cutout height when reported, but
    // never less than 14dp — with hidden (immersive) bars the inset can read
    // zero, which used to push the header against the top edge and clip the
    // title. The header always clears the edge now.
    val density = LocalDensity.current
    val topInset = with(density) {
        maxOf(
            WindowInsets.statusBars.getTop(this),
            WindowInsets.displayCutout.getTop(this)
        ).toDp()
    }
    Box(Modifier.fillMaxSize().background(WpCream)) {
        Column(
            Modifier.fillMaxSize()
                .padding(top = maxOf(topInset, 14.dp))
                .navigationBarsPadding()
        ) {
            // ---- header: compact light bar, logo + title fully visible ----
            Row(
                Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    Modifier.size(40.dp).shadow(3.dp, CircleShape).clip(CircleShape).background(Color.White)
                        .border(1.dp, WpHairline, CircleShape).clickable(onClick = onBack),
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Rounded.ArrowBack, "Back", tint = WpInk, modifier = Modifier.size(22.dp)) }
                Image(
                    painterResource(R.drawable.ic_wallpapers), "Wallpapers logo",
                    Modifier.size(44.dp).shadow(4.dp, RoundedCornerShape(14.dp))
                        .clip(RoundedCornerShape(14.dp))
                )
                Column(Modifier.weight(1f)) {
                    Text(
                        "Wallpapers", color = WpInk, fontWeight = FontWeight.ExtraBold,
                        fontSize = 21.sp, lineHeight = 25.sp, maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "Unlimited home & lock wallpapers",
                        fontSize = 12.sp, lineHeight = 15.sp, color = WpMuted, maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Box(
                    Modifier.size(40.dp).shadow(3.dp, CircleShape).clip(CircleShape)
                        .background(Color(0xFFEBE4FF))
                        .border(1.dp, Accent.copy(alpha = 0.25f), CircleShape)
                        .clickable {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Rounded.PhotoLibrary, "Use your own photo", tint = Accent, modifier = Modifier.size(21.dp)) }
                Box(
                    Modifier.size(40.dp).shadow(3.dp, CircleShape).clip(CircleShape)
                        .background(Color.White)
                        .border(1.dp, WpHairline, CircleShape)
                        .clickable {
                            columns = if (columns == 3) 2 else 3
                            prefs.gridColumns = columns
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        if (columns == 3) "2" else "3", color = WpInk,
                        fontWeight = FontWeight.ExtraBold, fontSize = 16.sp
                    )
                }
            }

            // ---- tabs: compact pills, scrollable with edge breathing room ----
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                    .padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                WpTab.values().forEach { t ->
                    ToolPill(
                        tab == t, { tab = t },
                        label = { Text(t.label, fontSize = 13.sp, maxLines = 1) },
                        leadingIcon = { Icon(t.icon, null, modifier = Modifier.size(15.dp)) }
                    )
                }
                if (prefs.autoEnabled && tab != WpTab.AUTO) {
                    ToolPill(false, { tab = WpTab.AUTO }, label = {
                        Text(
                            "Auto on · every ${intervalLabel(prefs.autoIntervalMinutes)}",
                            fontSize = 13.sp, maxLines = 1
                        )
                    })
                }
            }

            when (tab) {
                WpTab.BROWSE -> BrowseTab(
                    categoryKey = categoryKey,
                    onCategory = {
                        categoryKey = it
                        prefs.lastCategory = it
                        submittedQuery = ""
                        queryText = ""
                    },
                    queryText = queryText,
                    onQueryText = { queryText = it },
                    onSearch = { submittedQuery = queryText.trim() },
                    submittedQuery = submittedQuery,
                    onClearSearch = { submittedQuery = ""; queryText = "" },
                    items = items,
                    loading = loading,
                    loadingMore = loadingMore,
                    note = note,
                    online = online,
                    columns = columns,
                    favoriteIds = favoriteIds,
                    onFavorite = { toggleFavorite(it) },
                    onOpen = { previewBitmap = null; previewItem = it },
                    onLoadMore = {
                        if (!loading && !loadingMore) {
                            loadingMore = true
                            scope.launch {
                                page += 1
                                loadPage(page, replace = false)
                                loadingMore = false
                            }
                        }
                    },
                    onRefresh = { reloadTick++ },
                    onGenerated = {
                        categoryKey = "generated"
                        prefs.lastCategory = "generated"
                        submittedQuery = ""
                        queryText = ""
                    }
                )
                WpTab.FAVORITES -> ItemGridTab(
                    items = favorites,
                    columns = columns,
                    favoriteIds = favoriteIds,
                    onFavorite = { toggleFavorite(it) },
                    onOpen = { previewBitmap = null; previewItem = it },
                    emptyTitle = "No favorites yet",
                    emptyDetail = "Tap the heart on any wallpaper and it will live here — cached on your phone, so it works offline too.",
                    onBrowse = { tab = WpTab.BROWSE }
                )
                WpTab.DOWNLOADS -> ItemGridTab(
                    items = downloads,
                    columns = columns,
                    favoriteIds = favoriteIds,
                    onFavorite = { toggleFavorite(it) },
                    onOpen = { previewBitmap = null; previewItem = it },
                    onDelete = { item ->
                        if (WallpaperEngine.deleteDownload(item)) {
                            dlTick++
                            toast("Download deleted")
                        }
                    },
                    emptyTitle = "Nothing downloaded yet",
                    emptyDetail = "Downloaded wallpapers are kept here and in Pictures/LinkBin Wallpapers, ready to apply offline.",
                    onBrowse = { tab = WpTab.BROWSE }
                )
                WpTab.AUTO -> AutoTab(
                    prefs = prefs,
                    onToast = { toast(it) },
                    onPreviewApplied = { item ->
                        previewBitmap = null
                        previewItem = item
                    }
                )
            }
        }

        // ---- full-screen preview ----
        previewItem?.let { item ->
            WallpaperPreview(
                item = item,
                preloaded = previewBitmap,
                prefs = prefs,
                isFavorite = item.id in favoriteIds,
                onFavorite = { toggleFavorite(it) },
                onDownloaded = { dlTick++ },
                onToast = { toast(it) },
                onClose = {
                    previewItem = null
                    previewBitmap = null
                }
            )
        }
    }
    }
}

internal fun intervalLabel(minutes: Int): String = when {
    minutes < 60 -> "$minutes min"
    minutes % (24 * 60) == 0 -> "${minutes / (24 * 60)} day" + if (minutes > 24 * 60) "s" else ""
    minutes % 60 == 0 -> "${minutes / 60} hour" + if (minutes > 60) "s" else ""
    else -> "${minutes / 60}h ${minutes % 60}m"
}

internal fun timeLabel(epochMs: Long): String {
    if (epochMs <= 0L) return "—"
    val now = System.currentTimeMillis()
    val fmt = SimpleDateFormat("EEE d MMM, h:mm a", Locale.getDefault())
    val dayFmt = SimpleDateFormat("yyyyMMdd", Locale.getDefault())
    val sameDay = dayFmt.format(Date(epochMs)) == dayFmt.format(Date(now))
    val timeFmt = SimpleDateFormat("h:mm a", Locale.getDefault())
    return if (sameDay) "today " + timeFmt.format(Date(epochMs)) else fmt.format(Date(epochMs))
}

/** Light premium hero: white card, ink text, soft colour wash. With
 *  [logo] the tile is the Wallpapers logo itself; otherwise a gradient
 *  tile with [icon]. Compact so the gallery starts high on screen. */
@Composable
private fun LightHero(icon: ImageVector, title: String, subtitle: String, logo: Boolean = false) {
    Row(
        Modifier.fillMaxWidth().shadow(5.dp, RoundedCornerShape(24.dp)).clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(listOf(Color.White, Color(0xFFF6F0FF), Color(0xFFFFF3E8))))
            .border(1.dp, WpHairline, RoundedCornerShape(24.dp))
            .drawBehind {
                drawCircle(Accent.copy(alpha = 0.10f), size.height * 0.85f, Offset(size.width * 0.96f, -size.height * 0.25f))
                drawCircle(Accent2.copy(alpha = 0.08f), size.height * 0.55f, Offset(size.width * 0.82f, size.height * 1.15f))
            }
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (logo) {
            Image(
                painterResource(R.drawable.ic_wallpapers), "Wallpapers logo",
                Modifier.size(50.dp).shadow(4.dp, RoundedCornerShape(16.dp))
                    .clip(RoundedCornerShape(16.dp))
            )
        } else {
            Box(
                Modifier.size(50.dp).clip(RoundedCornerShape(16.dp))
                    .background(Brush.linearGradient(listOf(Accent, Accent2))),
                contentAlignment = Alignment.Center
            ) { Icon(icon, null, tint = Color.White, modifier = Modifier.size(26.dp)) }
        }
        Column(Modifier.weight(1f).padding(start = 13.dp)) {
            Text(title, color = WpInk, fontSize = 18.sp, lineHeight = 22.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, color = WpMuted, fontSize = 12.sp, lineHeight = 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Compact light search bar for the browse header: white pill, short
 *  placeholder that ellipsises instead of sliding under the Search action,
 *  clear button when typing, keyboard Search key submits too. */
@Composable
private fun WpSearch(
    value: String,
    onChange: (String) -> Unit,
    onSearch: () -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        singleLine = true,
        shape = RoundedCornerShape(26.dp),
        textStyle = androidx.compose.ui.text.TextStyle(color = WpInk, fontSize = 14.sp),
        placeholder = {
            Text(
                "Search wallpapers — nature, space…",
                color = WpMuted, fontSize = 14.sp, maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        leadingIcon = { Icon(Icons.Rounded.Search, null, tint = Accent, modifier = Modifier.size(21.dp)) },
        trailingIcon = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (value.isNotEmpty()) {
                    Box(
                        Modifier.size(30.dp).clip(CircleShape)
                            .background(Color(0xFFF1EBDC))
                            .clickable { onChange("") },
                        contentAlignment = Alignment.Center
                    ) { Icon(Icons.Rounded.Close, "Clear search", tint = WpMuted, modifier = Modifier.size(16.dp)) }
                }
                TextButton(onClick = onSearch) {
                    Text("Search", color = Accent, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
            }
        },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSearch() }),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = Color.White,
            unfocusedContainerColor = Color.White,
            focusedBorderColor = Accent.copy(alpha = 0.55f),
            unfocusedBorderColor = WpHairline,
            cursorColor = Accent
        )
    )
}

// ------------------------------------------------------------------ browse

@Composable
private fun BrowseTab(
    categoryKey: String,
    onCategory: (String) -> Unit,
    queryText: String,
    onQueryText: (String) -> Unit,
    onSearch: () -> Unit,
    submittedQuery: String,
    onClearSearch: () -> Unit,
    items: List<WallpaperItem>,
    loading: Boolean,
    loadingMore: Boolean,
    note: String,
    online: Boolean,
    columns: Int,
    favoriteIds: Set<String>,
    onFavorite: (WallpaperItem) -> Unit,
    onOpen: (WallpaperItem) -> Unit,
    onLoadMore: () -> Unit,
    onRefresh: () -> Unit,
    onGenerated: () -> Unit
) {
    val gridState = rememberLazyGridState()
    val nearEnd by remember {
        derivedStateOf {
            val info = gridState.layoutInfo
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            info.totalItemsCount > 0 && lastVisible >= info.totalItemsCount - 9
        }
    }
    LaunchedEffect(nearEnd, items.size) {
        if (nearEnd && items.isNotEmpty()) onLoadMore()
    }

    LazyVerticalGrid(
        columns = GridCells.Fixed(columns),
        state = gridState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 22.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                LightHero(
                    Icons.Rounded.Wallpaper,
                    "Unlimited wallpapers",
                    "Family-safe categories, search and generated art — set home, lock or both, or auto-change.",
                    logo = true
                )
                WpSearch(queryText, onQueryText, onSearch)
                Row(
                    Modifier.horizontalScroll(rememberScrollState())
                        .padding(vertical = 2.dp, horizontal = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    WallpaperEngine.categories.forEach { cat ->
                        val selected = submittedQuery.isEmpty() && categoryKey == cat.key
                        ToolPill(
                            selected, { onCategory(cat.key) },
                            label = { Text(cat.label, fontSize = 12.5.sp, maxLines = 1) },
                            leadingIcon = {
                                Icon(
                                    categoryIcon(cat.key), null,
                                    tint = if (selected) MaterialTheme.colorScheme.onPrimary else Color(cat.color),
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        )
                    }
                }
                if (submittedQuery.isNotEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Results for “$submittedQuery”",
                            fontWeight = FontWeight.Bold, fontSize = 14.sp,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onClearSearch) { Text("Clear") }
                    }
                }
                if (!online && categoryKey != "generated") {
                    NoteBanner(
                        "You're offline. Online wallpapers need internet — " +
                            "Generated art, Favorites and Downloads work without it."
                    ) { TextButton(onClick = onGenerated) { Text("Open Generated") } }
                } else if (note.isNotBlank()) {
                    NoteBanner(note) { TextButton(onClick = onRefresh) { Text("Retry") } }
                }
                if (loading) {
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 26.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(Modifier.size(26.dp), color = Accent, strokeWidth = 3.dp)
                        Text("  Loading wallpapers…", fontSize = 14.sp)
                    }
                } else if (items.isEmpty()) {
                    ToolEmpty(
                        Icons.Rounded.Wallpaper,
                        "Nothing here yet",
                        "Try another category or search — or open Generated for endless offline art.",
                        Accent
                    ) {
                        Row {
                            TextButton(onClick = onRefresh) { Text("Retry") }
                            TextButton(onClick = onGenerated) { Text("Generated") }
                        }
                    }
                }
            }
        }
        items(items, key = { it.id }) { item ->
            WallpaperCard(
                item = item,
                isFavorite = item.id in favoriteIds,
                onFavorite = { onFavorite(item) },
                onClick = { onOpen(item) }
            )
        }
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(
                Modifier.fillMaxWidth().padding(vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (loadingMore) {
                    CircularProgressIndicator(Modifier.size(24.dp), color = Accent, strokeWidth = 3.dp)
                    Text("Loading more — the feed never ends…", fontSize = 12.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else if (items.isNotEmpty()) {
                    TextButton(onClick = onLoadMore) { Text("Load more wallpapers") }
                    Text(
                        "Sources: Wallhaven (SFW, general only — no people, no anime) · " +
                            "Generated on-device. Online wallpapers need internet.",
                        fontSize = 11.sp, textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun NoteBanner(text: String, action: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
            .background(Accent.copy(alpha = 0.12f))
            .border(1.dp, Accent.copy(alpha = 0.30f), RoundedCornerShape(18.dp))
            .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text, color = WpInk, fontSize = 12.5.sp, lineHeight = 17.sp, modifier = Modifier.weight(1f))
        action()
    }
}

@Composable
private fun ItemGridTab(
    items: List<WallpaperItem>,
    columns: Int,
    favoriteIds: Set<String>,
    onFavorite: (WallpaperItem) -> Unit,
    onOpen: (WallpaperItem) -> Unit,
    onDelete: ((WallpaperItem) -> Unit)? = null,
    emptyTitle: String,
    emptyDetail: String,
    onBrowse: () -> Unit
) {
    if (items.isEmpty()) {
        Column(Modifier.fillMaxSize().padding(14.dp)) {
            ToolEmpty(Icons.Rounded.Favorite, emptyTitle, emptyDetail, Accent) {
                TextButton(onClick = onBrowse) { Text("Browse wallpapers") }
            }
        }
        return
    }
    LazyVerticalGrid(
        columns = GridCells.Fixed(columns),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 2.dp, bottom = 22.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            ToolSection(
                if (onDelete != null) "Downloaded wallpapers" else "Your favorites",
                "${items.size} saved on this phone · works offline"
            )
        }
        items(items, key = { it.id }) { item ->
            WallpaperCard(
                item = item,
                isFavorite = item.id in favoriteIds,
                onFavorite = { onFavorite(item) },
                onClick = { onOpen(item) },
                onDelete = onDelete?.let { { it(item) } }
            )
        }
    }
}

/** Thumbnail that understands every source: generated art, local file, URL. */
@Composable
internal fun WallpaperThumb(item: WallpaperItem, modifier: Modifier = Modifier, full: Boolean = false) {
    val ctx = LocalContext.current
    when {
        item.generatedSeed != null -> {
            val seed = item.generatedSeed
            val bmp = remember(seed, full) {
                if (full) WallpaperArt.render(seed, 720, 1280)
                else WallpaperArt.render(seed, 360, 640)
            }
            Image(
                bmp.asImageBitmap(), item.title,
                modifier, contentScale = ContentScale.Crop
            )
        }
        item.localPath != null -> AsyncImage(
            model = File(item.localPath),
            contentDescription = item.title,
            modifier = modifier,
            contentScale = ContentScale.Crop
        )
        else -> AsyncImage(
            model = coil.request.ImageRequest.Builder(ctx)
                .data(if (full) item.fullUrl.ifBlank { item.thumbUrl } else item.thumbUrl)
                .crossfade(true)
                .build(),
            contentDescription = item.title,
            modifier = modifier,
            contentScale = ContentScale.Crop
        )
    }
}

@Composable
private fun WallpaperCard(
    item: WallpaperItem,
    isFavorite: Boolean,
    onFavorite: () -> Unit,
    onClick: () -> Unit,
    onDelete: (() -> Unit)? = null
) {
    Box(
        Modifier.aspectRatio(0.52f).shadow(4.dp, RoundedCornerShape(22.dp)).clip(RoundedCornerShape(22.dp))
            .background(Color(0xFFEEE8F7))
            .border(1.dp, WpHairline, RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
    ) {
        WallpaperThumb(item, Modifier.fillMaxSize())
        // bottom gradient + labels
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    listOf(Color.Transparent, Color.Transparent, Color.Black.copy(alpha = 0.62f))
                )
            )
        )
        Column(Modifier.align(Alignment.BottomStart).padding(10.dp)) {
            Text(
                item.title, color = Color.White, fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis
            )
            Text(
                listOf(item.source, item.resolutionLabel).filter { it.isNotBlank() }.joinToString(" · "),
                color = Color.White.copy(alpha = 0.85f), fontSize = 10.sp, maxLines = 1
            )
        }
        Box(
            Modifier.align(Alignment.TopEnd).padding(8.dp).size(34.dp).shadow(3.dp, CircleShape).clip(CircleShape)
                .background(Color.White.copy(alpha = 0.94f))
                .clickable(onClick = onFavorite),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                if (isFavorite) "Remove from favorites" else "Add to favorites",
                tint = if (isFavorite) Color(0xFFE5486C) else WpInk,
                modifier = Modifier.size(19.dp)
            )
        }
        if (onDelete != null) {
            Box(
                Modifier.align(Alignment.TopStart).padding(8.dp).size(34.dp).shadow(3.dp, CircleShape).clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.94f))
                    .clickable(onClick = onDelete),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Delete, "Delete download", tint = WpInk, modifier = Modifier.size(18.dp))
            }
        }
    }
}

// ----------------------------------------------------------------- preview

@Composable
private fun WallpaperPreview(
    item: WallpaperItem,
    preloaded: Bitmap?,
    prefs: WallpaperPrefs,
    isFavorite: Boolean,
    onFavorite: (WallpaperItem) -> Unit,
    onDownloaded: () -> Unit,
    onToast: (String) -> Unit,
    onClose: () -> Unit
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var zoom by remember(item.id) { mutableStateOf(1f) }
    var pan by remember(item.id) { mutableStateOf(Offset.Zero) }
    var blur by remember(item.id) { mutableStateOf(prefs.applyBlur) }
    var dim by remember(item.id) { mutableStateOf(prefs.applyDim) }
    var mockLock by remember(item.id) { mutableStateOf(false) }
    var busy by remember(item.id) { mutableStateOf<String?>(null) }

    suspend fun sourceBitmap(): Bitmap? =
        preloaded ?: WallpaperEngine.loadBitmap(ctx, item)

    suspend fun renderedBitmap(): Bitmap? {
        val src = sourceBitmap() ?: return null
        val (w, h) = WallpaperEngine.desiredSize(ctx)
        return withContext(Dispatchers.Default) {
            WallpaperEngine.renderAdjusted(src, w, h, zoom, pan.x, pan.y, blur, dim)
        }
    }

    fun apply(target: String) {
        if (busy != null) return
        busy = "Applying…"
        scope.launch {
            val bmp = renderedBitmap()
            if (bmp == null) {
                busy = null
                onToast("Could not load this wallpaper — check your internet and try again")
                return@launch
            }
            val result = withContext(Dispatchers.IO) {
                WallpaperEngine.applyWallpaper(ctx, bmp, target)
            }
            busy = null
            result.onSuccess { msg ->
                prefs.applyBlur = blur
                prefs.applyDim = dim
                prefs.recordApplied(item)
                onToast(msg)
            }.onFailure { e ->
                onToast(e.message ?: "Could not set the wallpaper")
            }
        }
    }

    fun download() {
        if (busy != null) return
        busy = "Downloading…"
        scope.launch {
            val bmp = renderedBitmap()
            if (bmp == null) {
                busy = null
                onToast("Could not load this wallpaper — check your internet and try again")
                return@launch
            }
            val result = withContext(Dispatchers.IO) {
                WallpaperEngine.cacheDownload(ctx, item, bmp)
                WallpaperEngine.saveToGallery(ctx, item, bmp)
            }
            busy = null
            onDownloaded()
            result.onSuccess { onToast(it) }
                .onFailure { onToast(it.message ?: "Download failed") }
        }
    }

    fun share() {
        if (busy != null) return
        busy = "Preparing…"
        scope.launch {
            val bmp = renderedBitmap()
            busy = null
            if (bmp == null) {
                onToast("Could not load this wallpaper — check your internet and try again")
            } else {
                runCatching { WallpaperEngine.shareBitmap(ctx, item, bmp) }
                    .onFailure { onToast(it.message ?: "Share failed") }
            }
        }
    }

    Box(Modifier.fillMaxSize().background(WpCream)) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // header
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(42.dp).shadow(3.dp, CircleShape).clip(CircleShape).background(Color.White)
                        .border(1.dp, WpHairline, CircleShape)
                        .clickable(onClick = onClose),
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Rounded.Close, "Close preview", tint = WpInk, modifier = Modifier.size(22.dp)) }
                Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                    Text(
                        item.title, color = WpInk, fontWeight = FontWeight.ExtraBold,
                        fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        listOf(
                            item.source,
                            item.author.takeIf { it.isNotBlank() }?.let { "by $it" } ?: "",
                            item.resolutionLabel
                        ).filter { it.isNotBlank() }.joinToString(" · "),
                        color = WpMuted, fontSize = 12.sp, maxLines = 1
                    )
                }
                Box(
                    Modifier.size(42.dp).shadow(3.dp, CircleShape).clip(CircleShape).background(Color.White)
                        .border(1.dp, WpHairline, CircleShape)
                        .clickable { onFavorite(item) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        "Favorite",
                        tint = if (isFavorite) Color(0xFFE5486C) else WpInk,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            // home / lock mock toggle
            Row(
                Modifier.shadow(3.dp, RoundedCornerShape(50)).clip(RoundedCornerShape(50)).background(Color.White)
                    .border(1.dp, WpHairline, RoundedCornerShape(50)).padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                MockToggle("Home screen", Icons.Rounded.Home, !mockLock) { mockLock = false }
                MockToggle("Lock screen", Icons.Rounded.Lock, mockLock) { mockLock = true }
            }

            // phone frame
            PhoneMockup(
                item = item,
                preloaded = preloaded,
                zoom = zoom,
                pan = pan,
                blur = blur,
                dim = dim,
                lock = mockLock,
                onTransform = { zoomDelta, panDelta ->
                    zoom = (zoom * zoomDelta).coerceIn(1f, 4f)
                    pan = Offset(
                        (pan.x + panDelta.x).coerceIn(-1f, 1f),
                        (pan.y + panDelta.y).coerceIn(-1f, 1f)
                    )
                }
            )
            Text(
                "Pinch to zoom · drag to position",
                color = WpMuted, fontSize = 11.5.sp
            )

            // adjustments
            Column(
                Modifier.fillMaxWidth().shadow(4.dp, RoundedCornerShape(24.dp)).clip(RoundedCornerShape(24.dp))
                    .background(Color.White)
                    .border(1.dp, WpHairline, RoundedCornerShape(24.dp))
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                AdjustSlider("Zoom", zoom, 1f..4f) { zoom = it }
                AdjustSlider("Blur", blur, 0f..1f) { blur = it }
                AdjustSlider("Dim", dim, 0f..0.85f) { dim = it }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = {
                        zoom = 1f; pan = Offset.Zero; blur = 0f; dim = 0f
                    }) { Text("Reset crop & effects", color = Accent, fontWeight = FontWeight.Bold) }
                }
            }

            // apply targets
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ApplyButton("Home", Icons.Rounded.Home, Modifier.weight(1f), busy == null) { apply("home") }
                ApplyButton("Lock", Icons.Rounded.Lock, Modifier.weight(1f), busy == null) { apply("lock") }
                ApplyButton("Both", Icons.Rounded.Smartphone, Modifier.weight(1f), busy == null) { apply("both") }
            }
            ToolGradientButton(
                text = busy ?: "Set wallpaper (home + lock)",
                icon = Icons.Rounded.Check,
                color = Accent, color2 = Accent2,
                enabled = busy == null
            ) { apply("both") }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PreviewAction("Download", Icons.Rounded.Download, Modifier.weight(1f)) { download() }
                PreviewAction("Share", Icons.Rounded.Share, Modifier.weight(1f)) { share() }
                PreviewAction(
                    if (isFavorite) "Favorited" else "Favorite",
                    if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    Modifier.weight(1f)
                ) { onFavorite(item) }
            }
            Text(
                "Applied exactly as previewed, at your phone's wallpaper size. " +
                    "Blur preview needs Android 12+; the applied wallpaper is always blurred as set.",
                color = WpMuted, fontSize = 11.sp,
                textAlign = TextAlign.Center, lineHeight = 15.sp
            )
            Spacer(Modifier.height(10.dp))
        }
        if (busy != null) {
            Box(
                Modifier.align(Alignment.Center).shadow(8.dp, RoundedCornerShape(20.dp)).clip(RoundedCornerShape(20.dp))
                    .background(Color.White)
                    .border(1.dp, WpHairline, RoundedCornerShape(20.dp))
                    .padding(horizontal = 20.dp, vertical = 14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(22.dp), color = Accent, strokeWidth = 3.dp)
                    Text("  $busy", color = WpInk, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun MockToggle(label: String, icon: ImageVector, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.clip(RoundedCornerShape(50))
            .background(
                if (selected) Brush.horizontalGradient(listOf(Accent, Accent2))
                else Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = if (selected) Color.White else Accent, modifier = Modifier.size(17.dp))
        Text("  $label", color = if (selected) Color.White else WpInk, fontWeight = FontWeight.Bold, fontSize = 13.sp)
    }
}

@Composable
private fun AdjustSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = WpInk, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.width(52.dp))
        Slider(
            value = value, onValueChange = onChange, valueRange = range,
            modifier = Modifier.weight(1f),
            colors = SliderDefaults.colors(
                thumbColor = Accent, activeTrackColor = Accent,
                inactiveTrackColor = Color(0xFFE4DEF2)
            )
        )
        Text(
            when (label) {
                "Zoom" -> String.format(Locale.US, "%.1f×", value)
                else -> "${(value * 100).toInt()}%"
            },
            color = WpMuted, fontWeight = FontWeight.Bold, fontSize = 12.sp, modifier = Modifier.width(44.dp),
            textAlign = TextAlign.End
        )
    }
}

@Composable
private fun ApplyButton(label: String, icon: ImageVector, modifier: Modifier, enabled: Boolean, onClick: () -> Unit) {
    Column(
        modifier.shadow(3.dp, RoundedCornerShape(18.dp)).clip(RoundedCornerShape(18.dp))
            .background(if (enabled) Color.White else Color.White.copy(alpha = 0.55f))
            .border(1.dp, WpHairline, RoundedCornerShape(18.dp))
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            Modifier.size(40.dp).clip(CircleShape)
                .background(if (enabled) Color(0xFFEBE4FF) else Color(0xFFF1EBDC)),
            contentAlignment = Alignment.Center
        ) { Icon(icon, null, tint = if (enabled) Accent else WpMuted, modifier = Modifier.size(21.dp)) }
        Text(label, color = if (enabled) WpInk else WpMuted, fontWeight = FontWeight.Bold, fontSize = 13.sp)
    }
}

@Composable
private fun PreviewAction(label: String, icon: ImageVector, modifier: Modifier, onClick: () -> Unit) {
    Row(
        modifier.shadow(3.dp, RoundedCornerShape(16.dp)).clip(RoundedCornerShape(16.dp))
            .background(Color.White)
            .border(1.dp, WpHairline, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = Accent, modifier = Modifier.size(18.dp))
        Text("  $label", color = WpInk, fontWeight = FontWeight.Bold, fontSize = 13.sp)
    }
}

/** Phone-frame mockup: wallpaper + clock / icons exactly as the launcher shows. */
@Composable
private fun PhoneMockup(
    item: WallpaperItem,
    preloaded: Bitmap?,
    zoom: Float,
    pan: Offset,
    blur: Float,
    dim: Float,
    lock: Boolean,
    onTransform: (Float, Offset) -> Unit
) {
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(20_000)
        }
    }
    val time = SimpleDateFormat("h:mm", Locale.getDefault()).format(Date(now))
    val date = SimpleDateFormat("EEE, d MMM", Locale.getDefault()).format(Date(now))

    Box(
        Modifier.width(268.dp).aspectRatio(9f / 19.2f)
            .shadow(14.dp, RoundedCornerShape(38.dp))
            .clip(RoundedCornerShape(38.dp))
            .background(Color.Black)
            .border(3.dp, Color(0xFF3A334D), RoundedCornerShape(38.dp))
            .pointerInput(item.id) {
                detectTransformGestures { _, panChange, zoomChange, _ ->
                    onTransform(
                        zoomChange,
                        Offset(
                            panChange.x / size.width * 1.6f,
                            panChange.y / size.height * 1.6f
                        )
                    )
                }
            }
    ) {
        Box(
            Modifier.fillMaxSize().graphicsLayer {
                scaleX = zoom
                scaleY = zoom
                translationX = pan.x * size.width * 0.28f
                translationY = pan.y * size.height * 0.28f
            }.then(if (blur > 0.01f) Modifier.blur((blur * 28).dp) else Modifier)
        ) {
            if (preloaded != null) {
                Image(
                    preloaded.asImageBitmap(), item.title,
                    Modifier.fillMaxSize(), contentScale = ContentScale.Crop
                )
            } else {
                WallpaperThumb(item, Modifier.fillMaxSize(), full = true)
            }
        }
        if (dim > 0.01f) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = dim)))
        }
        // punch-hole camera
        Box(
            Modifier.align(Alignment.TopCenter).padding(top = 10.dp).size(13.dp)
                .clip(CircleShape).background(Color.Black.copy(alpha = 0.85f))
                .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape)
        )
        if (lock) {
            Column(
                Modifier.fillMaxSize().padding(top = 52.dp, bottom = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(Icons.Rounded.Lock, null, tint = Color.White, modifier = Modifier.size(20.dp))
                Spacer(Modifier.height(14.dp))
                Text(date, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                Text(time, color = Color.White, fontSize = 58.sp, fontWeight = FontWeight.Light)
                Spacer(Modifier.weight(1f))
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 26.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    MockRoundButton(Icons.Rounded.FlashlightOn)
                    MockRoundButton(Icons.Rounded.PhotoCamera)
                }
                Spacer(Modifier.height(16.dp))
                Box(
                    Modifier.width(110.dp).height(4.dp).clip(RoundedCornerShape(2.dp))
                        .background(Color.White.copy(alpha = 0.9f))
                )
            }
        } else {
            Column(
                Modifier.fillMaxSize().padding(top = 44.dp, bottom = 14.dp, start = 16.dp, end = 16.dp)
            ) {
                Text(time, color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Light)
                Text(date, color = Color.White.copy(alpha = 0.9f), fontSize = 12.5.sp)
                Spacer(Modifier.height(18.dp))
                val iconColors = listOf(
                    Color(0xFF2E9E5B), Color(0xFF1E6BD6), Color(0xFFE5484D), Color(0xFFF2A60D),
                    Color(0xFF7B2FF7), Color(0xFF0BA5C4), Color(0xFFD6336C), Color(0xFF0B7A75),
                    Color(0xFF3949AB), Color(0xFFF2762E), Color(0xFF8259DC), Color(0xFF12857A)
                )
                for (row in 0 until 3) {
                    Row(
                        Modifier.fillMaxWidth().padding(bottom = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        for (col in 0 until 4) {
                            val color = iconColors[row * 4 + col]
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(
                                    Modifier.size(44.dp).clip(RoundedCornerShape(13.dp))
                                        .background(Brush.linearGradient(listOf(color, color.copy(alpha = 0.72f)))),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        Modifier.size(15.dp).clip(CircleShape)
                                            .background(Color.White.copy(alpha = 0.9f))
                                    )
                                }
                                Box(
                                    Modifier.padding(top = 4.dp).width(30.dp).height(4.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(Color.White.copy(alpha = 0.75f))
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.weight(1f))
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
                        .background(Color.White.copy(alpha = 0.20f)).padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    repeat(4) { i ->
                        Box(
                            Modifier.size(44.dp).clip(RoundedCornerShape(13.dp))
                                .background(iconColors[i * 3]),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                Modifier.size(15.dp).clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.9f))
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MockRoundButton(icon: ImageVector) {
    Box(
        Modifier.size(46.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.42f)),
        contentAlignment = Alignment.Center
    ) { Icon(icon, null, tint = Color.White, modifier = Modifier.size(21.dp)) }
}

// ------------------------------------------------------------- auto change

@Composable
private fun AutoTab(
    prefs: WallpaperPrefs,
    onToast: (String) -> Unit,
    onPreviewApplied: (WallpaperItem) -> Unit
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var tick by remember { mutableIntStateOf(0) }
    // Re-read prefs whenever tick changes (after every edit / change-now).
    val enabled = remember(tick) { prefs.autoEnabled }
    val interval = remember(tick) { prefs.autoIntervalMinutes }
    val source = remember(tick) { prefs.autoSource }
    val category = remember(tick) { prefs.autoCategory }
    val target = remember(tick) { prefs.autoTarget }
    val wifiOnly = remember(tick) { prefs.autoWifiOnly }
    val chargingOnly = remember(tick) { prefs.autoChargingOnly }
    var blur by remember(tick) { mutableStateOf(prefs.autoBlur) }
    var dim by remember(tick) { mutableStateOf(prefs.autoDim) }
    var query by remember(tick) { mutableStateOf(prefs.autoQuery) }
    var customValue by remember { mutableStateOf("") }
    var customHours by remember { mutableStateOf(true) }
    var changingNow by remember { mutableStateOf(false) }
    val history = remember(tick) { prefs.history() }
    val downloadsEmpty = remember(tick) { WallpaperEngine.listDownloads(ctx).isEmpty() }

    fun update(block: () -> Unit) {
        block()
        WallpaperWorker.schedule(ctx)
        tick++
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(start = 14.dp, end = 14.dp, top = 2.dp, bottom = 26.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        LightHero(
            Icons.Rounded.Schedule,
            if (enabled) "Auto change is ON" else "Auto change",
            if (enabled) {
                "New wallpaper every ${intervalLabel(interval)} · next around ${timeLabel(prefs.autoNextChange())}"
            } else {
                "A fresh home/lock wallpaper on your schedule — even when LinkBin is closed."
            }
        )

        // master switch + status
        ToolCard(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        if (enabled) "Auto change on" else "Auto change off",
                        fontWeight = FontWeight.ExtraBold, fontSize = 16.sp
                    )
                    Text(
                        "Runs in the background with WorkManager. Android may delay it a little to save battery.",
                        fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 16.sp
                    )
                }
                Switch(
                    checked = enabled,
                    onCheckedChange = { on ->
                        update { prefs.autoEnabled = on }
                        onToast(
                            if (on) "Auto change on — every ${intervalLabel(prefs.autoIntervalMinutes)}"
                            else "Auto change stopped"
                        )
                    }
                )
            }
            if (prefs.autoLastChanged > 0L || prefs.autoLastError.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                if (prefs.autoLastChanged > 0L) {
                    StatusLine("Last changed", timeLabel(prefs.autoLastChanged))
                    if (prefs.autoLastTitle.isNotBlank()) {
                        StatusLine("Last wallpaper", prefs.autoLastTitle)
                    }
                }
                if (enabled) StatusLine("Next change", "around " + timeLabel(prefs.autoNextChange()))
                if (prefs.autoLastError.isNotBlank()) {
                    Text(
                        "Last problem: ${prefs.autoLastError}",
                        fontSize = 12.sp, color = MaterialTheme.colorScheme.error
                    )
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.weight(1f)) {
                    ToolGradientButton(
                        text = if (changingNow) "Changing…" else "Change now",
                        icon = Icons.Rounded.Shuffle,
                        color = Accent, color2 = Accent2,
                        enabled = !changingNow
                    ) {
                        changingNow = true
                        scope.launch {
                            val result = runCatching {
                                WallpaperWorker.changeOnce(ctx, prefs)
                            }
                            changingNow = false
                            tick++
                            result.onSuccess { onToast("Wallpaper changed: ${it.title}") }
                                .onFailure { onToast(it.message ?: "Change failed") }
                        }
                    }
                }
                if (enabled) {
                    Box(
                        Modifier.height(54.dp).clip(RoundedCornerShape(18.dp))
                            .background(MaterialTheme.colorScheme.errorContainer)
                            .clickable {
                                update { prefs.autoEnabled = false }
                                onToast("Auto change stopped")
                            }
                            .padding(horizontal = 18.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Stop, null, tint = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.size(19.dp))
                            Text(
                                "  Stop", fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }
            }
        }

        // interval
        ToolSection("How often", "Minimum 15 minutes — that's Android's background limit")
        Row(
            Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(15, 30, 60, 180, 360, 720, 1440).forEach { mins ->
                ToolPill(interval == mins, {
                    update { prefs.autoIntervalMinutes = mins }
                }, label = { Text(intervalLabel(mins)) })
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = customValue,
                onValueChange = { customValue = it.filter { ch -> ch.isDigit() }.take(4) },
                label = { Text("Custom") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.weight(1f)
            )
            ToolPill(!customHours, { customHours = false }, label = { Text("minutes") })
            ToolPill(customHours, { customHours = true }, label = { Text("hours") })
            TextButton(onClick = {
                val n = customValue.toIntOrNull()
                if (n == null || n <= 0) {
                    onToast("Type a number first")
                } else {
                    val mins = if (customHours) n * 60 else n
                    update { prefs.autoIntervalMinutes = mins }
                    onToast("Every ${intervalLabel(prefs.autoIntervalMinutes)}")
                }
            }) { Text("Set") }
        }

        // source
        ToolSection("Wallpapers from", "Online sources need internet at change time; the rest work offline")
        Row(
            Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                "category" to "Category",
                "favorites" to "Favorites",
                "downloads" to "Downloads",
                "generated" to "Generated"
            ).forEach { (key, label) ->
                ToolPill(source == key, {
                    update { prefs.autoSource = key }
                }, label = { Text(label) })
            }
        }
        if (source == "category") {
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                WallpaperEngine.categories
                    .filter { it.key != "generated" }
                    .forEach { cat ->
                        ToolPill(category == cat.key && query.isBlank(), {
                            update {
                                prefs.autoCategory = cat.key
                                prefs.autoQuery = ""
                            }
                            query = ""
                        }, label = { Text(cat.label) })
                    }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.weight(1f)) {
                    ToolSearch(query, { query = it }, "Or auto-change from a search — e.g. islamic, neon cars")
                }
                TextButton(onClick = {
                    update { prefs.autoQuery = query.trim() }
                    onToast(
                        if (query.isBlank()) "Using the category above"
                        else "Auto-changing from “${query.trim()}”"
                    )
                }) { Text("Use") }
            }
        }
        if (source == "favorites" && prefs.favorites().isEmpty()) {
            NoteBanner("No favorites yet — auto change will use generated art until you heart some wallpapers.") {}
        }
        if (source == "downloads" && downloadsEmpty) {
            NoteBanner("No downloads yet — auto change will use favorites or generated art until you download some.") {}
        }

        // target
        ToolSection("Apply to")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("home" to "Home", "lock" to "Lock", "both" to "Home + lock").forEach { (key, label) ->
                ToolPill(target == key, {
                    update { prefs.autoTarget = key }
                }, label = { Text(label) })
            }
        }

        // constraints + effects
        ToolCard(Modifier.fillMaxWidth()) {
            ConstraintRow(
                Icons.Rounded.Wifi, "Only on Wi-Fi",
                "Wait for an unmetered connection (online sources)",
                wifiOnly
            ) { on -> update { prefs.autoWifiOnly = on } }
            ConstraintRow(
                Icons.Rounded.Bolt, "Only while charging",
                "Change only when the phone is plugged in",
                chargingOnly
            ) { on -> update { prefs.autoChargingOnly = on } }
            Spacer(Modifier.height(4.dp))
            Text("Effects on every auto wallpaper", fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
            AutoSlider("Blur", blur) {
                blur = it
                prefs.autoBlur = it
            }
            AutoSlider("Dim", dim) {
                dim = it
                prefs.autoDim = it
            }
        }

        // history
        if (history.isNotEmpty()) {
            ToolSection("Recently applied", "Tap one to preview and set it again")
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                history.take(12).forEach { item ->
                    Box(
                        Modifier.width(84.dp).aspectRatio(0.52f).shadow(3.dp, RoundedCornerShape(16.dp))
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xFFEEE8F7))
                            .border(1.dp, WpHairline, RoundedCornerShape(16.dp))
                            .clickable { onPreviewApplied(item) }
                    ) {
                        WallpaperThumb(item, Modifier.fillMaxSize())
                    }
                }
            }
        }

        Text(
            "Settings, favorites and downloads are included in LinkBin backup. " +
                "If an online pick can't download, generated art is used so your wallpaper still changes.",
            fontSize = 11.5.sp, lineHeight = 16.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun StatusLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Text(
            label, fontSize = 12.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(118.dp)
        )
        Text(value, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun ConstraintRow(
    icon: ImageVector,
    title: String,
    detail: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit
) {
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(Accent.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) { Icon(icon, null, tint = Accent, modifier = Modifier.size(20.dp)) }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Text(detail, fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun AutoSlider(label: String, value: Float, onChange: (Float) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.width(44.dp))
        Slider(
            value = value, onValueChange = onChange,
            valueRange = if (label == "Dim") 0f..0.85f else 0f..1f,
            modifier = Modifier.weight(1f),
            colors = SliderDefaults.colors(
                thumbColor = Accent, activeTrackColor = Accent,
                inactiveTrackColor = Color(0xFFE4DEF2)
            )
        )
        Text("${(value * 100).toInt()}%", fontSize = 12.sp, modifier = Modifier.width(42.dp), textAlign = TextAlign.End)
    }
}
