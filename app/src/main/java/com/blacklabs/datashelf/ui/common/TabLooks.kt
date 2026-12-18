package com.blacklabs.datashelf.ui.common

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.blacklabs.datashelf.R
import com.blacklabs.datashelf.data.Prefs
import com.blacklabs.datashelf.ui.theme.LocalLook
import com.blacklabs.datashelf.ui.theme.Palettes
import com.blacklabs.datashelf.ui.theme.ThemeEngine
import com.blacklabs.datashelf.ui.theme.ThemeProvider
import com.blacklabs.datashelf.ui.theme.ThemeSpec
import com.blacklabs.datashelf.ui.theme.mix

/** What the top of a tab shows. Set per tab in Settings → Customizations → Tabs. */
data class TabHead(val header: String = "default", val title: String = "", val subtitle: String = "")

val LocalTabHead = staticCompositionLocalOf { TabHead() }

object TabLooks {
    val tabs = listOf(
        "home" to "Home", "vault" to "Links", "souls" to "LinkSouls", "files" to "Files", "apps" to "Apps", "tools" to "Tools",
        "office" to "Office", "media" to "Media", "bins" to "Bins", "tags" to "Tags", "settings" to "Settings"
    )
    val headers = listOf(
        "default" to "Standard", "large" to "Large title", "compact" to "Compact", "centered" to "Centred",
        "banner" to "Colour banner", "logo" to "With logo", "underline" to "Underlined", "hidden" to "Hidden"
    )
    val backgrounds = listOf(
        "theme" to "Theme", "plain" to "Plain", "mist" to "Accent mist", "paper" to "Paper", "sunrise" to "Sunrise",
        "ocean" to "Ocean", "forest" to "Forest", "lavender" to "Lavender", "night" to "Night", "aurora" to "Aurora"
    )
    val cards = listOf("theme" to "Theme", "glass" to "Glass", "solid" to "Solid", "outline" to "Outline", "tinted" to "Tinted")
    val corners = listOf("theme" to "Theme", "sharp" to "Sharp", "round" to "Rounded", "soft" to "Extra soft")
    val accents: List<Pair<String, String>> = listOf("theme" to "Theme") + Palettes.map { it.key to it.name }

    private val lightBgs = setOf("paper", "sunrise", "ocean", "forest", "lavender")
    private val darkBgs = setOf("night", "aurora")

    fun brush(key: String, look: ThemeSpec): Brush? = when (key) {
        "plain" -> Brush.verticalGradient(listOf(look.bg.first(), look.bg.first()))
        "mist" -> if (look.dark) Brush.verticalGradient(listOf(mix(look.solid, look.accent, 0.22f), mix(look.solid, look.accent2, 0.10f)))
        else Brush.verticalGradient(listOf(mix(Color.White, look.accent, 0.16f), mix(Color.White, look.accent2, 0.10f)))
        "paper" -> Brush.verticalGradient(listOf(Color(0xFFFBF8F1), Color(0xFFF2ECDF)))
        "sunrise" -> Brush.verticalGradient(listOf(Color(0xFFFFF1E4), Color(0xFFFFDDE6)))
        "ocean" -> Brush.verticalGradient(listOf(Color(0xFFE3F4FF), Color(0xFFD6F3EC)))
        "forest" -> Brush.verticalGradient(listOf(Color(0xFFE7F5E3), Color(0xFFF4F0DA)))
        "lavender" -> Brush.verticalGradient(listOf(Color(0xFFEFE9FF), Color(0xFFFBE8F4)))
        "night" -> Brush.verticalGradient(listOf(Color(0xFF161C31), Color(0xFF0B0F1C)))
        "aurora" -> Brush.linearGradient(listOf(Color(0xFF1C1442), Color(0xFF0F2C38), Color(0xFF0B1020)))
        else -> null
    }

    /** The theme a tab really uses: its own accent, and light or dark text to suit its background. */
    fun specFor(base: ThemeSpec, bg: String, accent: String): ThemeSpec {
        var spec = base
        if (bg in darkBgs && !spec.dark) spec = ThemeEngine.counterpart(spec, true)
        if (bg in lightBgs && spec.dark) spec = ThemeEngine.counterpart(spec, false)
        val pal = Palettes.firstOrNull { it.key == accent }
        if (pal != null) spec = ThemeEngine.withAccent(spec, Color(pal.accent))
        return spec
    }
}

fun Prefs.tabValue(tab: String, prop: String, def: String = "theme"): String = custom("tab.$tab.$prop", def)
fun Prefs.saveTabValue(tab: String, prop: String, v: String) = saveCustom("tab.$tab.$prop", v)

/**
 * Wraps one tab with that tab's own look: header style, title, background, accent colour,
 * card style and corner roundness.
 */
@Composable
fun TabFrame(prefs: Prefs, tab: String, content: @Composable () -> Unit) {
    val base = LocalLook.current
    val bg = prefs.tabValue(tab, "bg")
    val accent = prefs.tabValue(tab, "accent")
    val card = prefs.tabValue(tab, "card")
    val corners = prefs.tabValue(tab, "corners")
    val head = TabHead(prefs.tabValue(tab, "header", "default"), prefs.tabValue(tab, "title", ""), prefs.tabValue(tab, "subtitle", ""))
    val spec = TabLooks.specFor(base, bg, accent)
    val item = LocalItemLook.current.let { if (card == "theme") it else it.copy(card = card) }
    val body: @Composable () -> Unit = {
        CompositionLocalProvider(
            LocalTabHead provides head,
            LocalItemLook provides item,
            LocalContentColor provides MaterialTheme.colorScheme.onBackground
        ) {
            Box(Modifier.fillMaxSize()) {
                val brush = TabLooks.brush(bg, LocalLook.current)
                if (brush != null) Box(Modifier.fillMaxSize().background(brush))
                content()
            }
        }
    }
    if (spec != base || corners != "theme") ThemeProvider(spec, if (corners == "theme") prefs.corners else corners, prefs.fontScale, body)
    else body()
}

/**
 * A tab's title, drawn in the header style chosen for that tab. [default] is the normal name;
 * a custom name set by the user replaces it when [allowCustom] is true.
 */
@Composable
fun TabTitle(
    default: String,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.headlineMedium,
    allowCustom: Boolean = true
) {
    val head = LocalTabHead.current
    val look = LocalLook.current
    val title = if (allowCustom && head.title.isNotBlank()) head.title else default
    val sub = if (allowCustom) head.subtitle.takeIf { it.isNotBlank() } else null
    val subColor = MaterialTheme.colorScheme.onSurfaceVariant
    when (head.header) {
        "hidden" -> Spacer(modifier)
        "large" -> Column(modifier) {
            Text(title, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (sub != null) Text(sub, fontSize = 13.sp, color = subColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        "compact" -> Column(modifier) {
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (sub != null) Text(sub, fontSize = 12.sp, color = subColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        "centered" -> Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, style = style, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            if (sub != null) Text(sub, fontSize = 12.sp, color = subColor, maxLines = 1, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        }
        "banner" -> Box(
            modifier.clip(RoundedCornerShape(18.dp)).background(Brush.horizontalGradient(listOf(look.accent, look.accent2)))
                .padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            Column {
                Text(title, color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (sub != null) Text(sub, color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        "logo" -> Row(modifier, verticalAlignment = Alignment.CenterVertically) {
            Image(painterResource(R.drawable.bin_clean_pearl), null, Modifier.size(32.dp))
            Spacer(Modifier.width(8.dp))
            Column {
                Text(title, style = style, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (sub != null) Text(sub, fontSize = 12.sp, color = subColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        "underline" -> Column(modifier) {
            Text(title, style = style, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Box(Modifier.padding(top = 3.dp).size(34.dp, 4.dp).clip(CircleShape).background(Brush.horizontalGradient(listOf(look.accent, look.accent2))))
            if (sub != null) Text(sub, fontSize = 12.sp, color = subColor, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 3.dp))
        }
        else -> Column(modifier) {
            Text(title, style = style, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (sub != null) Text(sub, fontSize = 12.sp, color = subColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
