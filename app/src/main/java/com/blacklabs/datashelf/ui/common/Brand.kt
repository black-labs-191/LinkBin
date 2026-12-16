package com.blacklabs.datashelf.ui.common

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.blacklabs.datashelf.R
import com.blacklabs.datashelf.auth.Account

/**
 * LinkBin logo with the name beside it. The basket sits in the lower part of the logo, so the
 * text is centred on the basket (not on the whole picture) to look aligned.
 */
@Composable
fun LogoTitle(
    modifier: Modifier = Modifier,
    logo: Dp = 38.dp,
    title: String = "LinkBin",
    subtitle: String = "BLACK LABS TECH",
    titleSize: Int = 24
) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Image(painterResource(R.drawable.linkbin_logo), "LinkBin logo", Modifier.size(logo))
        Column(Modifier.padding(start = 9.dp).offset(y = logo * 0.12f)) {
            Text(
                title,
                style = TextStyle(fontSize = titleSize.sp, lineHeight = (titleSize + 2).sp, fontWeight = FontWeight.ExtraBold),
                fontFamily = MaterialTheme.typography.titleLarge.fontFamily,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1
            )
            if (subtitle.isNotEmpty()) {
                Text(
                    subtitle,
                    style = TextStyle(fontSize = 9.5.sp, lineHeight = 11.sp, letterSpacing = 1.6.sp, fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

/** Round profile picture from the signed-in account, with the first letter while it loads or when there is none. */
@Composable
fun ProfileAvatar(account: Account?, size: Dp = 40.dp, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    Box(
        modifier.size(size).clip(CircleShape)
            .background(Brush.linearGradient(listOf(cs.primaryContainer, cs.secondaryContainer)))
            .border(1.5.dp, Color.White.copy(alpha = 0.8f), CircleShape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center
    ) {
        if (account == null) {
            Icon(Icons.Rounded.Person, "Account", tint = cs.onPrimaryContainer, modifier = Modifier.size(size * 0.55f))
        } else {
            Text(account.name.take(1).uppercase(), color = cs.onPrimaryContainer, fontWeight = FontWeight.Bold, fontSize = (size.value * 0.42f).sp)
            if (account.photo.isNotBlank()) {
                AsyncImage(
                    model = ImageRequest.Builder(ctx).data(bigPhoto(account.photo)).crossfade(true).build(),
                    contentDescription = "Profile picture",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(size).clip(CircleShape)
                )
            }
        }
    }
}

/** Google gives tiny 96 px pictures by default; ask for a sharper one. */
fun bigPhoto(url: String): String =
    if (url.contains("googleusercontent.com") && url.contains("=s")) url.replace(Regex("=s\\d+(-c)?"), "=s256-c") else url

/** Orange "+" disc used on the basket. */
@Composable
fun PlusBadge(size: Dp, modifier: Modifier = Modifier) {
    Box(
        modifier.size(size).shadow(4.dp, CircleShape).clip(CircleShape)
            .background(Brush.verticalGradient(listOf(Color(0xFFFF8A3D), Color(0xFFE8561A))))
            .border(size * 0.07f, Color.White, CircleShape),
        contentAlignment = Alignment.Center
    ) { Icon(Icons.Rounded.Add, "Add", tint = Color.White, modifier = Modifier.size(size * 0.66f)) }
}

/**
 * The empty LinkBin basket (from the logo, without the chain) with a plus on it.
 * plus = "top" puts the plus on the rim, "center" on the orange label.
 */
@Composable
fun BasketButton(width: Dp, plus: String = "top", modifier: Modifier = Modifier, onClick: () -> Unit) {
    val press = remember { MutableInteractionSource() }
    val pressed by press.collectIsPressedAsState()
    val s by animateFloatAsState(if (pressed) 0.86f else 1f, spring(dampingRatio = 0.45f, stiffness = 520f), label = "basket")
    val bh = width * (248f / 378f)
    val badge = width * 0.40f
    val total = if (plus == "top") bh + badge * 0.5f else bh
    Box(
        modifier.size(width, total)
            .graphicsLayer { scaleX = s; scaleY = s }
            .clickable(interactionSource = press, indication = null, onClick = onClick)
    ) {
        Image(
            painterResource(R.drawable.basket_empty), "Add to LinkBin",
            Modifier.align(Alignment.BottomCenter).size(width, bh)
        )
        if (plus == "top") PlusBadge(badge, Modifier.align(Alignment.TopCenter))
        else PlusBadge(badge * 0.92f, Modifier.align(Alignment.Center).offset(y = -bh * 0.08f))
    }
}

fun basketWidth(size: String): Dp = when (size) { "s" -> 50.dp; "l" -> 66.dp; else -> 58.dp }
