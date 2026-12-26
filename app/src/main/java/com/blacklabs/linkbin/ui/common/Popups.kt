package com.blacklabs.linkbin.ui.common

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.blacklabs.linkbin.ui.theme.LocalLook
import com.blacklabs.linkbin.ui.theme.LocalPopupStyle
import com.blacklabs.linkbin.ui.theme.Studio
import com.blacklabs.linkbin.ui.theme.mix
import com.blacklabs.linkbin.ui.theme.ornament

/**
 * Popup (dialog) looks the user can pick in Settings → Customizations → Popups.
 * The original 195 ids keep their order and meaning; named sheet/floating styles and the
 * procedural shape × finish set (see SurfaceStyles2) are appended after them.
 */
object PopupStyles {
    private val original = listOf(
        "classic" to "Classic", "soft" to "Soft round", "bubble" to "Bubble", "square" to "Square",
        "glass" to "Glass", "tinted" to "Tinted", "accent" to "Bold colour", "gradient" to "Gradient",
        "light" to "Always light", "dark" to "Always dark", "outline" to "Outline", "neon" to "Neon edge",
        "paper" to "Paper", "amoled" to "Black", "card" to "Floating card"
    )
    private val named = listOf(
        "sheet" to "Bottom sheet", "sheetglass" to "Glass bottom sheet",
        "sheetgradient" to "Gradient bottom sheet", "floating" to "Floating card · lift",
        "floatglass" to "Floating glass", "playful" to "Playful pop",
        "minimalpop" to "Minimal", "royalpop" to "Royal gold", "neonpop" to "Neon night",
        "amoledpop" to "AMOLED outline", "paperpop" to "Warm paper", "bubblepop" to "Bubble pop"
    )
    val list: List<Pair<String, String>> = original + Studio.choices + named + SurfaceStyles2.popupChoices

    fun label(id: String): String? = list.firstOrNull { it.first == id }?.second
}

// Entry animation kinds: 0 fade, 1 scale, 2 slide up (sheet), 3 playful overshoot.
private class PopupLook(
    val shape: Shape,
    val container: Color,
    val background: Brush?,
    val border: Pair<Dp, Brush>?,
    val title: Color,
    val text: Color,
    val button: Color,
    val elevation: Dp,
    val glow: Color?,
    val animation: Int = 1,
    val sheet: Boolean = false
)

@Composable
private fun popupLook(style: String): PopupLook {
    val cs = MaterialTheme.colorScheme
    val look = LocalLook.current
    val a = look.accent
    val a2 = look.accent2
    SurfaceStyles2.parse(style)?.let { s ->
        val material = SurfaceStyles2.materials[s.finish]
        val title = SurfaceStyles2.textColor(style, cs.onSurface, a) ?: cs.onSurface
        val special = material in setOf("gradient", "duotone", "neon", "amoled", "royal", "playful", "paper")
        return PopupLook(
            shape = SurfaceStyles2.shape(style) ?: RoundedCornerShape(28.dp),
            container = look.solid,
            background = SurfaceStyles2.brush(style, a, a2, look.solid, look.dark, base = a),
            border = SurfaceStyles2.border(style, a, a2, look.dark),
            title = title,
            text = if (special) title.copy(alpha = 0.82f) else cs.onSurfaceVariant,
            button = if (special) title else cs.primary,
            elevation = 0.dp,
            glow = when (material) {
                "neon", "amoled" -> a
                "royal", "gradient", "playful" -> Color.Black
                else -> null
            },
            animation = when (material) {
                "playful" -> 3
                "glass", "frost", "minimal", "paper", "outline" -> 0
                else -> 1
            }
        )
    }
    Studio.parse(style)?.let { art ->
        val rim = Brush.linearGradient(listOf(a.copy(.60f), a2.copy(.45f)))
        val base = mix(look.solid, a, .045f)
        return PopupLook(art.shape, base, null, (if (art.finish == 1) .5.dp else 1.dp) to rim,
            look.text, look.subText, cs.primary, 0.dp, Color.Black)
    }
    val sheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp, bottomStart = 4.dp, bottomEnd = 4.dp)
    when (style) {
        "sheet" -> return PopupLook(sheetShape, look.solid, null, null, cs.onSurface, cs.onSurfaceVariant, cs.primary, 6.dp, null, animation = 2, sheet = true)
        "sheetglass" -> return PopupLook(sheetShape,
            if (look.dark) Color(0xFF1A1F2B).copy(alpha = 0.90f) else Color.White.copy(alpha = 0.88f), null,
            1.dp to Brush.linearGradient(listOf(Color.White.copy(alpha = 0.7f), Color.White.copy(alpha = 0.15f))),
            cs.onSurface, cs.onSurfaceVariant, cs.primary, 0.dp, null, animation = 2, sheet = true)
        "sheetgradient" -> return PopupLook(sheetShape, Color.Transparent,
            Brush.linearGradient(listOf(mix(a, Color.White, if (look.dark) 0.1f else 0.72f), mix(a2, Color.White, if (look.dark) 0.15f else 0.78f))),
            null, if (look.dark) Color.White else Color(0xFF151C2C),
            if (look.dark) Color.White.copy(alpha = 0.85f) else Color(0xFF3D4558),
            if (look.dark) Color.White else mix(a, Color.Black, 0.2f), 0.dp, null, animation = 2, sheet = true)
        "floating" -> return PopupLook(RoundedCornerShape(24.dp), cs.surface, null, null,
            cs.onSurface, cs.onSurfaceVariant, cs.primary, 0.dp, Color.Black, animation = 1)
        "floatglass" -> return PopupLook(RoundedCornerShape(26.dp),
            if (look.dark) Color(0xFF1A1F2B).copy(alpha = 0.86f) else Color.White.copy(alpha = 0.84f), null,
            1.dp to Brush.linearGradient(listOf(Color.White.copy(alpha = 0.8f), Color.White.copy(alpha = 0.15f))),
            cs.onSurface, cs.onSurfaceVariant, cs.primary, 0.dp, Color.Black, animation = 1)
        "playful" -> return PopupLook(RoundedCornerShape(32.dp, 32.dp, 32.dp, 8.dp), Color.Transparent,
            Brush.linearGradient(listOf(mix(a, Color.White, 0.4f), mix(a2, Color.White, 0.35f))),
            null, Color(0xFF2B2110), Color(0xFF2B2110).copy(alpha = 0.8f), Color(0xFF2B2110),
            0.dp, Color.Black, animation = 3)
        "minimalpop" -> return PopupLook(RoundedCornerShape(14.dp), cs.surface, null,
            1.dp to Brush.linearGradient(listOf(cs.outline.copy(alpha = 0.35f), cs.outline.copy(alpha = 0.35f))),
            cs.onSurface, cs.onSurfaceVariant, cs.primary, 0.dp, null, animation = 0)
        "royalpop" -> return PopupLook(RoundedCornerShape(22.dp), Color.Transparent,
            Brush.linearGradient(listOf(Color(0xFFFFE9A8), Color(0xFFF2C14E))),
            1.4.dp to Brush.linearGradient(listOf(Color(0xFFB7860B), Color(0xFFF2C14E))),
            Color(0xFF2B2110), Color(0xFF2B2110).copy(alpha = 0.8f), Color(0xFF6B4E00),
            0.dp, Color.Black, animation = 1)
        "neonpop" -> return PopupLook(RoundedCornerShape(22.dp), Color(0xFF0B1020), null,
            1.5.dp to Brush.linearGradient(listOf(a, a2)),
            Color(0xFFEFF3FF), Color(0xFFA9B4CC), mix(a, Color.White, 0.3f), 0.dp, a, animation = 1)
        "amoledpop" -> return PopupLook(RoundedCornerShape(22.dp), Color.Black, null,
            1.dp to Brush.linearGradient(listOf(a.copy(alpha = 0.7f), a2.copy(alpha = 0.45f))),
            Color(0xFFF2F2F2), Color(0xFFA3A3A3), mix(a, Color.White, 0.3f), 0.dp, a, animation = 0)
        "paperpop" -> return PopupLook(RoundedCornerShape(12.dp), Color(0xFFFFFBF2), null,
            1.dp to Brush.linearGradient(listOf(Color(0xFFD9D1C1), Color(0xFFD9D1C1))),
            Color(0xFF2B2722), Color(0xFF6E665A), mix(a, Color.Black, 0.15f), 0.dp, null, animation = 0)
        "bubblepop" -> return PopupLook(RoundedCornerShape(36.dp, 36.dp, 36.dp, 10.dp), look.solid, null, null,
            cs.onSurface, cs.onSurfaceVariant, cs.primary, 0.dp, Color.Black, animation = 3)
    }
    val r = when (style) { "square" -> 6.dp; "bubble" -> 40.dp; "soft" -> 34.dp; "paper" -> 10.dp; "card" -> 22.dp; else -> 28.dp }
    val shape = RoundedCornerShape(r)
    val def = PopupLook(shape, cs.surfaceContainerHigh, null, null, cs.onSurface, cs.onSurfaceVariant, cs.primary, 6.dp, null)
    return when (style) {
        "soft", "bubble" -> PopupLook(shape, look.solid, null, null, cs.onSurface, cs.onSurfaceVariant, cs.primary, 0.dp, null)
        "square" -> def.copyWith(shape = shape)
        "glass" -> PopupLook(shape, if (look.dark) Color(0xFF1A1F2B).copy(alpha = 0.88f) else Color.White.copy(alpha = 0.86f), null,
            1.dp to Brush.linearGradient(listOf(Color.White.copy(alpha = if (look.dark) 0.3f else 1f), Color.White.copy(alpha = 0.15f))),
            cs.onSurface, cs.onSurfaceVariant, cs.primary, 0.dp, null)
        "tinted" -> PopupLook(shape, mix(a, cs.surface, if (look.dark) 0.8f else 0.88f), null, null, cs.onSurface, cs.onSurfaceVariant, cs.primary, 2.dp, null)
        "accent" -> PopupLook(shape, mix(a, Color.Black, 0.1f), null, null, Color.White, Color.White.copy(alpha = 0.85f), Color.White, 6.dp, null)
        "gradient" -> PopupLook(shape, Color.Transparent, Brush.linearGradient(listOf(mix(a, Color.White, if (look.dark) 0.1f else 0.78f), mix(a2, Color.White, if (look.dark) 0.15f else 0.82f))),
            null, if (look.dark) Color.White else Color(0xFF151C2C), if (look.dark) Color.White.copy(alpha = 0.85f) else Color(0xFF3D4558), if (look.dark) Color.White else mix(a, Color.Black, 0.2f), 0.dp, null)
        "light" -> PopupLook(shape, Color.White, null, null, Color(0xFF151C2C), Color(0xFF4F586B), mix(a, Color.Black, 0.1f), 6.dp, null)
        "dark" -> PopupLook(shape, Color(0xFF1C1F26), null, null, Color(0xFFF1F3F6), Color(0xFFB3BAC6), mix(a, Color.White, 0.35f), 6.dp, null)
        "outline" -> PopupLook(shape, cs.background, null, 1.5.dp to Brush.linearGradient(listOf(a, a)), cs.onSurface, cs.onSurfaceVariant, cs.primary, 0.dp, null)
        "neon" -> PopupLook(shape, Color(0xFF0B1020), null, 1.5.dp to Brush.linearGradient(listOf(a, a2)), Color(0xFFEFF3FF), Color(0xFFA9B4CC), mix(a, Color.White, 0.3f), 0.dp, a)
        "paper" -> PopupLook(shape, Color(0xFFFFFDF8), null, 1.dp to Brush.linearGradient(listOf(Color(0xFFD9D1C1), Color(0xFFD9D1C1))), Color(0xFF2B2722), Color(0xFF6E665A), mix(a, Color.Black, 0.15f), 0.dp, null)
        "amoled" -> PopupLook(shape, Color.Black, null, 1.dp to Brush.linearGradient(listOf(Color(0xFF2A2A2A), Color(0xFF2A2A2A))), Color(0xFFF2F2F2), Color(0xFFA3A3A3), mix(a, Color.White, 0.3f), 0.dp, null)
        "card" -> PopupLook(shape, cs.surface, null, null, cs.onSurface, cs.onSurfaceVariant, cs.primary, 0.dp, Color.Black)
        else -> def
    }
}

private fun PopupLook.copyWith(shape: Shape) =
    PopupLook(shape, container, background, border, title, text, button, elevation, glow, animation, sheet)

/**
 * LinkBin's popup. Same as Material's AlertDialog, drawn in the popup style picked by the user.
 * Every screen imports this one instead of androidx.compose.material3.AlertDialog, so the
 * chosen style (including its entry animation) applies in the installer, AppClone, cleaner
 * and everywhere else a question is asked.
 *
 * The text slot is capped at 55% of the screen height and scrolls: Material's dialog does
 * not scroll its text, so a long message (clone warnings, crash report, a list of options)
 * used to be clipped mid-line above the buttons, worst at large font scale or in a short
 * window. Title and buttons stay fixed; only the text area moves. Contract for callers:
 * text-slot content must NOT scroll vertically itself (verticalScroll/LazyColumn/
 * LazyVerticalGrid) unless it carries its own height/heightIn bound — this wrapper
 * measures content with infinite max height, and a nested unbounded scrollable crashes
 * on open. Plain Columns are capped and scrolled by this wrapper.
 */
@Composable
fun AlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: (@Composable () -> Unit)? = null,
    icon: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null
) {
    val style = LocalPopupStyle.current
    val art = Studio.parse(style)
    val p = popupLook(style)
    val textMaxHeight = (LocalConfiguration.current.screenHeightDp * 0.55f).dp
    val cs = MaterialTheme.colorScheme
    val enter = remember(style) { Animatable(0f) }
    LaunchedEffect(style) {
        enter.animateTo(
            1f,
            when (p.animation) {
                3 -> spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow)
                2 -> tween(durationMillis = 260)
                0 -> tween(durationMillis = 180)
                else -> spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium)
            }
        )
    }
    val t = enter.value.coerceIn(0f, 1.15f)
    val deco = Modifier
        .then(if (p.sheet) Modifier.fillMaxWidth().padding(top = 150.dp) else Modifier)
        .graphicsLayer {
            alpha = t.coerceIn(0f, 1f)
            when (p.animation) {
                2 -> translationY = (1f - t) * 140f
                3 -> { scaleX = 0.82f + 0.18f * t; scaleY = 0.82f + 0.18f * t }
                1 -> { scaleX = 0.94f + 0.06f * t; scaleY = 0.94f + 0.06f * t }
                else -> Unit
            }
        }
        .then(if (p.glow != null) Modifier.softShadow(p.shape, 16.dp, p.glow, if (p.glow == Color.Black) 0.22f else 0.45f) else Modifier)
        .then(if (p.background != null) Modifier.background(p.background, p.shape) else Modifier)
        .then(if (p.border != null) Modifier.border(p.border.first, p.border.second, p.shape) else Modifier)
        .then(
            when {
                art != null -> Modifier.clip(p.shape).background(p.container).ornament(art, p.button)
                SurfaceStyles2.parse(style) != null -> Modifier.clip(p.shape)
                    .then(with(SurfaceStyles2) { Modifier.ornament2(style, p.title) })
                else -> Modifier
            }
        )
    // buttons inside the popup use the colour that suits its background
    MaterialTheme(colorScheme = cs.copy(primary = p.button), typography = MaterialTheme.typography, shapes = MaterialTheme.shapes) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = onDismissRequest,
            confirmButton = confirmButton,
            modifier = deco.then(modifier),
            dismissButton = dismissButton,
            icon = icon,
            title = title,
            text = text?.let { content ->
                {
                    Column(
                        Modifier.heightIn(max = textMaxHeight)
                            .verticalScroll(rememberScrollState())
                    ) { content() }
                }
            },
            shape = p.shape,
            containerColor = if (art == null) p.container else Color.Transparent,
            titleContentColor = p.title,
            textContentColor = p.text,
            iconContentColor = p.button,
            tonalElevation = p.elevation
        )
    }
}


/** A small still picture of a popup style, for the chooser. */
@Composable
fun PopupPreview(style: String, modifier: Modifier = Modifier) {
    val p = popupLook(style)
    Column(
        modifier
            .then(if (p.glow != null) Modifier.softShadow(p.shape, 10.dp, p.glow, if (p.glow == Color.Black) 0.2f else 0.4f) else if (p.elevation > 0.dp) Modifier.softShadow(p.shape, 6.dp) else Modifier)
            .clip(p.shape)
            .background(p.container)
            .then(if (p.background != null) Modifier.background(p.background) else Modifier)
            .then(if (p.border != null) Modifier.border(p.border.first, p.border.second, p.shape) else Modifier)
            .ornament(Studio.parse(style), p.button)
            .then(
                if (SurfaceStyles2.parse(style) != null) {
                    with(SurfaceStyles2) { Modifier.ornament2(style, p.title) }
                } else Modifier
            )
            .padding(14.dp)
    ) {
        Text("Delete link?", color = p.title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        Text("It goes to the bin.", color = p.text, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.End)) {
            Text("Cancel", color = p.button, fontSize = 13.sp)
            Text("Delete", color = p.button, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
    }
}
