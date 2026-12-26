package com.blacklabs.linkbin.ui.theme

import android.content.Context
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.Shapes
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.core.graphics.ColorUtils
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.isSpecified

data class AccentPreset(val key: String, val label: String, val color: Long)

val AccentPresets = listOf(
    AccentPreset("teal", "Teal", 0xFF0B7A75),
    AccentPreset("ocean", "Ocean", 0xFF1E6BD6),
    AccentPreset("violet", "Violet", 0xFF6C47E0),
    AccentPreset("rose", "Rose", 0xFFD6336C),
    AccentPreset("sunset", "Sunset", 0xFFE8590C),
    AccentPreset("emerald", "Emerald", 0xFF2B9348),
    AccentPreset("gold", "Gold", 0xFFB7860B),
    AccentPreset("crimson", "Crimson", 0xFFC92A2A),
    AccentPreset("indigo", "Indigo", 0xFF3B4CC0),
    AccentPreset("slate", "Slate", 0xFF475569),
    AccentPreset("mint", "Mint", 0xFF12A594),
    AccentPreset("magenta", "Magenta", 0xFFAE3EC9)
)

// Every palette colour is also offered as a custom accent; the original twelve stay first.
val AllAccentPresets: List<AccentPreset> = AccentPresets + Palettes
    .filter { palette -> AccentPresets.none { it.key == palette.key } }
    .map { AccentPreset(it.key, it.name, it.accent) }

fun accentColor(key: String, custom: Long): Color =
    Color(if (key == "custom") custom else (AllAccentPresets.firstOrNull { it.key == key }?.color ?: AccentPresets[0].color))

// mix() and onColor() live in ThemeEngine.kt and are shared by every theme.

/** Palette taken from the LinkBin artwork: cream paper, teal links, orange label, navy wire, yellow link. */
private fun brandScheme(dark: Boolean): ColorScheme = if (!dark) lightColorScheme(
    primary = Color(0xFF12857A), onPrimary = Color.White,
    primaryContainer = Color(0xFFD6F0EC), onPrimaryContainer = Color(0xFF0A3F39),
    secondary = Color(0xFFD9561A), onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFE4D3), onSecondaryContainer = Color(0xFF6B2A0B),
    tertiary = Color(0xFFE0A100), onTertiary = Color(0xFF1C2438),
    tertiaryContainer = Color(0xFFFFEFB8), onTertiaryContainer = Color(0xFF4A3600),
    background = Color(0xFFFAF9F5), onBackground = Color(0xFF1C2438),
    surface = Color(0xFFFAF9F5), onSurface = Color(0xFF1C2438),
    surfaceVariant = Color(0xFFECE8DE), onSurfaceVariant = Color(0xFF55607A),
    surfaceContainer = Color(0xFFFFFFFF), surfaceContainerHigh = Color(0xFFFBF8F2), surfaceContainerHighest = Color(0xFFF3EFE6),
    outline = Color(0xFF8C93A3)
) else darkColorScheme(
    primary = Color(0xFF3FC4B2), onPrimary = Color(0xFF06332D),
    primaryContainer = Color(0xFF0F5E55), onPrimaryContainer = Color(0xFFD6F5F0),
    secondary = Color(0xFFFF8A4C), onSecondary = Color(0xFF3A1500),
    secondaryContainer = Color(0xFF6B2D0E), onSecondaryContainer = Color(0xFFFFE0CC),
    tertiary = Color(0xFFFFD257), onTertiary = Color(0xFF2E2200),
    tertiaryContainer = Color(0xFF5A4300), onTertiaryContainer = Color(0xFFFFEFB8),
    background = Color(0xFF0B1624), onBackground = Color(0xFFEAF0F7),
    surface = Color(0xFF0B1624), onSurface = Color(0xFFEAF0F7),
    surfaceVariant = Color(0xFF1C2D3F), onSurfaceVariant = Color(0xFFB4C0D0),
    surfaceContainer = Color(0xFF14243A), surfaceContainerHigh = Color(0xFF192C45), surfaceContainerHighest = Color(0xFF1F3552),
    outline = Color(0xFF7D8BA0)
)

private fun schemeFor(accent: Color, dark: Boolean, amoled: Boolean): ColorScheme {
    val white = Color.White
    val black = Color.Black
    if (!dark) {
        return lightColorScheme(
            primary = accent,
            onPrimary = onColor(accent),
            primaryContainer = mix(accent, white, 0.82f),
            onPrimaryContainer = mix(accent, black, 0.7f),
            secondary = mix(accent, Color(0xFF55606B), 0.55f),
            secondaryContainer = mix(accent, white, 0.88f),
            onSecondaryContainer = mix(accent, black, 0.75f),
            tertiary = Color(0xFFC4573C),
            background = mix(accent, white, 0.96f),
            onBackground = Color(0xFF161D1C),
            surface = mix(accent, white, 0.96f),
            onSurface = Color(0xFF161D1C),
            surfaceVariant = mix(accent, white, 0.86f),
            onSurfaceVariant = Color(0xFF3F4948),
            surfaceContainer = mix(accent, white, 0.92f),
            surfaceContainerHigh = mix(accent, white, 0.89f),
            surfaceContainerHighest = mix(accent, white, 0.86f),
            outline = Color(0xFF6F7978)
        )
    }
    val p = mix(accent, white, 0.45f)
    val base = if (amoled) black else mix(accent, black, 0.93f)
    return darkColorScheme(
        primary = p,
        onPrimary = onColor(p),
        primaryContainer = mix(accent, black, 0.42f),
        onPrimaryContainer = Color.White,
        secondary = mix(accent, white, 0.7f),
        secondaryContainer = mix(accent, black, 0.45f),
        onSecondaryContainer = Color.White,
        tertiary = Color(0xFFFFB4A1),
        background = base,
        onBackground = Color(0xFFDDE4E2),
        surface = base,
        onSurface = Color(0xFFDDE4E2),
        surfaceVariant = mix(accent, black, 0.78f),
        onSurfaceVariant = Color(0xFFBEC9C7),
        surfaceContainer = if (amoled) Color(0xFF0B0F0F) else mix(accent, black, 0.88f),
        surfaceContainerHigh = if (amoled) Color(0xFF141919) else mix(accent, black, 0.84f),
        surfaceContainerHighest = if (amoled) Color(0xFF1B2020) else mix(accent, black, 0.8f),
        outline = Color(0xFF899392)
    )
}

private fun shapesFor(style: String): Shapes = when (style) {
    "sharp" -> Shapes(
        extraSmall = RoundedCornerShape(2.dp), small = RoundedCornerShape(4.dp), medium = RoundedCornerShape(6.dp),
        large = RoundedCornerShape(8.dp), extraLarge = RoundedCornerShape(10.dp)
    )
    "soft" -> Shapes(
        extraSmall = RoundedCornerShape(10.dp), small = RoundedCornerShape(16.dp), medium = RoundedCornerShape(22.dp),
        large = RoundedCornerShape(28.dp), extraLarge = RoundedCornerShape(36.dp)
    )
    else -> Shapes()
}

fun isDarkMode(mode: String, system: Boolean): Boolean = when (mode) {
    "dark", "amoled" -> true
    "light" -> false
    else -> system
}

private fun assetFont(context: Context, names: List<String>, weight: FontWeight): Font? {
    for (n in names) {
        try {
            context.assets.open(n).close()
            return Font(n, context.assets, weight)
        } catch (e: Exception) {
            // try next
        }
    }
    return null
}

/** Fonts the whole app can use (Settings → Customizations → Fonts). */
object AppFonts {
    val list = listOf(
        "app" to "LinkBin (Poppins)", "system" to "Phone's font", "sans" to "Sans", "condensed" to "Condensed",
        "light" to "Light", "thin" to "Thin", "medium" to "Medium", "black" to "Heavy", "smallcaps" to "Small caps",
        "serif" to "Serif", "mono" to "Monospace", "serifmono" to "Typewriter", "casual" to "Casual",
        "cursive" to "Handwriting", "grotesk" to "Space Grotesk", "custom" to "My own font (.ttf)"
    )

    fun customFile(context: Context) = java.io.File(context.filesDir, "fonts/custom.ttf")

    private fun system(name: String): FontFamily =
        try { FontFamily(androidx.compose.ui.text.font.Typeface(android.graphics.Typeface.create(name, android.graphics.Typeface.NORMAL))) } catch (e: Exception) { FontFamily.Default }

    fun family(context: Context, key: String): FontFamily = when (key) {
        "system" -> FontFamily.Default
        "sans" -> FontFamily.SansSerif
        "serif" -> FontFamily.Serif
        "mono" -> FontFamily.Monospace
        "cursive" -> FontFamily.Cursive
        "condensed" -> system("sans-serif-condensed")
        "light" -> system("sans-serif-light")
        "thin" -> system("sans-serif-thin")
        "medium" -> system("sans-serif-medium")
        "black" -> system("sans-serif-black")
        "smallcaps" -> system("sans-serif-smallcaps")
        "serifmono" -> system("serif-monospace")
        "casual" -> system("casual")
        "grotesk" -> splashFontFamily(context)
        "custom" -> {
            val f = customFile(context)
            try { if (f.exists()) FontFamily(androidx.compose.ui.text.font.Typeface(android.graphics.Typeface.createFromFile(f))) else fontFamily(context) } catch (e: Exception) { fontFamily(context) }
        }
        else -> fontFamily(context)
    }
}

/** The chosen app font and popup style, handed down to every screen. */
val LocalFontKey = androidx.compose.runtime.staticCompositionLocalOf { "serif" }
val LocalPopupStyle = androidx.compose.runtime.staticCompositionLocalOf { "classic" }

private fun fontFamily(context: Context): FontFamily {
    val fonts = listOfNotNull(
        assetFont(context, listOf("Poppins-Regular.ttf", "fonts/Poppins-Regular.ttf"), FontWeight.Normal),
        assetFont(context, listOf("Poppins-Medium.ttf", "fonts/Poppins-Medium.ttf"), FontWeight.Medium),
        assetFont(context, listOf("Poppins-Bold.ttf", "fonts/Poppins-Bold.ttf"), FontWeight.Bold)
    )
    return if (fonts.isEmpty()) FontFamily.Default else FontFamily(fonts)
}

private fun typographyFor(ff: FontFamily, scale: Float = 1f): Typography {
    val b = Typography()
    fun TextStyle.f(): TextStyle {
        var st = this.copy(fontFamily = ff)
        if (scale != 1f) {
            if (st.fontSize.isSpecified) st = st.copy(fontSize = st.fontSize * scale)
            if (st.lineHeight.isSpecified) st = st.copy(lineHeight = st.lineHeight * scale)
        }
        return st
    }
    return Typography(
        displayLarge = b.displayLarge.f(), displayMedium = b.displayMedium.f(), displaySmall = b.displaySmall.f(),
        headlineLarge = b.headlineLarge.f(), headlineMedium = b.headlineMedium.f(), headlineSmall = b.headlineSmall.f(),
        titleLarge = b.titleLarge.f(), titleMedium = b.titleMedium.f(), titleSmall = b.titleSmall.f(),
        bodyLarge = b.bodyLarge.f(), bodyMedium = b.bodyMedium.f(), bodySmall = b.bodySmall.f(),
        labelLarge = b.labelLarge.f(), labelMedium = b.labelMedium.f(), labelSmall = b.labelSmall.f()
    )
}

@Composable
fun AppTheme(dark: Boolean, amoled: Boolean, accent: Color, corners: String, brand: Boolean = false, content: @Composable () -> Unit) {
    val ctx = LocalContext.current
    val typo = remember { typographyFor(fontFamily(ctx)) }
    val scheme = remember(dark, amoled, accent, brand) { if (brand) brandScheme(dark) else schemeFor(accent, dark, amoled) }
    MaterialTheme(colorScheme = scheme, typography = typo, shapes = shapesFor(corners), content = content)
}

/**
 * The theme picked in the gallery, adjusted for a photo / colour wallpaper and a custom accent.
 * Resolves old and new catalog ids alike; a photo/colour wallpaper flips a new family to its
 * day/night pair instead of dropping it, and dynamic families follow the wallpaper colour.
 */
fun currentSpec(prefs: com.blacklabs.linkbin.data.Prefs): ThemeSpec {
    var spec = com.blacklabs.linkbin.ui.common.ThemeCatalog2.resolve(prefs.themeId)
    val darkNeeded = when (prefs.wallpaper) {
        "theme", "linkbin" -> spec.dark
        else -> Wallpapers.isDark(prefs)
    }
    spec = com.blacklabs.linkbin.ui.common.ThemeCatalog2.counterpart(spec, darkNeeded)
    spec = com.blacklabs.linkbin.ui.common.ThemeCatalog2.applyDynamic(spec, prefs)
    if (prefs.accent != "theme") spec = ThemeEngine.withAccent(spec, accentColor(prefs.accent, prefs.customAccent))
    return spec
}

@Composable
fun LinkBinTheme(prefs: com.blacklabs.linkbin.data.Prefs, content: @Composable () -> Unit) {
    androidx.compose.runtime.CompositionLocalProvider(
        LocalFontKey provides prefs.custom("font.family", "serif") + "#" + prefs.custom("font.version", "0"),
        com.blacklabs.linkbin.ui.common.LocalPack provides (prefs.custom("glyph.pack", "203").toIntOrNull() ?: -1),
        com.blacklabs.linkbin.ui.common.LocalPill provides prefs.custom("tool.pills", "theme"),
        LocalPopupStyle provides prefs.custom("popup.style", "classic")
    ) {
        ThemeProvider(currentSpec(prefs), prefs.corners, prefs.fontScale, content)
    }
}

/** Applies a theme (also used by the theme gallery to preview themes before applying them). */
@Composable
fun ThemeProvider(spec: ThemeSpec, corners: String = "round", fontScale: Float = 1f, content: @Composable () -> Unit) {
    val ctx = LocalContext.current
    val font = LocalFontKey.current
    val typo = remember(fontScale, font) { typographyFor(AppFonts.family(ctx, font.substringBefore('#')), fontScale) }
    val scheme = remember(spec) { ThemeEngine.scheme(spec) }
    val shapes = remember(spec.design, corners) {
        val base = shapesFor(corners)
        val card = spec.design?.art?.shape
        if (card != null && corners == "round") base.copy(medium = card, large = card) else base
    }
    androidx.compose.runtime.CompositionLocalProvider(LocalLook provides spec) {
        MaterialTheme(colorScheme = scheme, typography = typo, shapes = shapes, content = content)
    }
}

/** Space Grotesk for the splash and brand text; falls back to the app font if the .ttf was not added. */
fun splashFontFamily(context: Context): FontFamily {
    val fonts = listOfNotNull(
        assetFont(context, listOf("SpaceGrotesk-Medium.ttf", "fonts/SpaceGrotesk-Medium.ttf"), FontWeight.Medium),
        assetFont(context, listOf("SpaceGrotesk-Bold.ttf", "fonts/SpaceGrotesk-Bold.ttf"), FontWeight.Bold)
    )
    return if (fonts.isEmpty()) fontFamily(context) else FontFamily(fonts)
}
