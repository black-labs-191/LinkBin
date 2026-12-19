package com.blacklabs.datashelf.ui.common

import androidx.compose.foundation.background
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Alignment
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.blacklabs.datashelf.ui.theme.LocalLook
import com.blacklabs.datashelf.ui.theme.LocalPopupStyle
import com.blacklabs.datashelf.ui.theme.mix
import com.blacklabs.datashelf.ui.theme.Studio
import com.blacklabs.datashelf.ui.theme.ornament

/** Popup (dialog) looks the user can pick in Settings → Customizations → Popups. */
object PopupStyles {
    val list = listOf(
        "classic" to "Classic", "soft" to "Soft round", "bubble" to "Bubble", "square" to "Square",
        "glass" to "Glass", "tinted" to "Tinted", "accent" to "Bold colour", "gradient" to "Gradient",
        "light" to "Always light", "dark" to "Always dark", "outline" to "Outline", "neon" to "Neon edge",
        "paper" to "Paper", "amoled" to "Black", "card" to "Floating card"
    ) + Studio.choices.filter { Studio.parse(it.first)!!.finish < 5 }
}

private class PopupLook(
    val shape: Shape,
    val container: Color,
    val background: Brush?,
    val border: Pair<Dp, Brush>?,
    val title: Color,
    val text: Color,
    val button: Color,
    val elevation: Dp,
    val glow: Color?
)

@Composable
private fun popupLook(style: String): PopupLook {
    val cs = MaterialTheme.colorScheme
    val look = LocalLook.current
    val a = look.accent
    val a2 = look.accent2
    Studio.parse(style)?.let { art ->
        val rim = Brush.linearGradient(listOf(a.copy(.60f), a2.copy(.45f)))
        val base = mix(look.solid, a, .045f)
        return PopupLook(art.shape, base, null, (if (art.finish == 1) .5.dp else 1.dp) to rim,
            look.text, look.subText, cs.primary, 0.dp, Color.Black)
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

private fun PopupLook.copyWith(shape: Shape) = PopupLook(shape, container, background, border, title, text, button, elevation, glow)

/**
 * LinkBin's popup. Same as Material's AlertDialog, drawn in the popup style picked by the user.
 * Every screen imports this one instead of androidx.compose.material3.AlertDialog.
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
    val art = Studio.parse(LocalPopupStyle.current)
    val p = popupLook(LocalPopupStyle.current)
    val cs = MaterialTheme.colorScheme
    val deco = Modifier
        .then(if (p.glow != null) Modifier.softShadow(p.shape, 16.dp, p.glow, if (p.glow == Color.Black) 0.22f else 0.45f) else Modifier)
        .then(if (p.background != null) Modifier.background(p.background, p.shape) else Modifier)
        .then(if (p.border != null) Modifier.border(p.border.first, p.border.second, p.shape) else Modifier)
        .then(if (art == null) Modifier else Modifier.clip(p.shape).background(p.container).ornament(art, p.button))
    // buttons inside the popup use the colour that suits its background
    MaterialTheme(colorScheme = cs.copy(primary = p.button), typography = MaterialTheme.typography, shapes = MaterialTheme.shapes) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = onDismissRequest,
            confirmButton = confirmButton,
            modifier = deco.then(modifier),
            dismissButton = dismissButton,
            icon = icon,
            title = title,
            text = text,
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
