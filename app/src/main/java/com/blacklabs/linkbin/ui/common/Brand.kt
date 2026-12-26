package com.blacklabs.linkbin.ui.common

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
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
import com.blacklabs.linkbin.R
import com.blacklabs.linkbin.auth.Account

/**
 * LinkBin logo with the name beside it. The basket sits in the lower part of the logo, so the
 * text is centred on the basket (not on the whole picture) to look aligned.
 */
@Composable
fun LogoTitle(
    modifier: Modifier = Modifier,
    logo: Dp = 50.dp,
    title: String = "LinkBin",
    subtitle: String = "BLACK LABS TECH",
    titleSize: Int = 27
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
                    style = TextStyle(fontSize = 10.5.sp, lineHeight = 12.sp, letterSpacing = 1.6.sp, fontWeight = FontWeight.Medium),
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

/**
 * The LinkSouls mark: two interlocked speech bubbles with a heart where they link.
 * Kept in full colour, including on tinted tiles. Every LinkSouls surface (header,
 * home tile, pins, account) draws through here, so the icon stays the same everywhere.
 */
@Composable
fun ChatMark(modifier: Modifier = Modifier, description: String? = null) {
    Image(
        painterResource(R.drawable.ic_linksouls), description,
        modifier
    )
}

/** Same mark under its LinkSouls name, for new call sites. */
@Composable
fun LinkSoulsMark(modifier: Modifier = Modifier, description: String? = null) =
    ChatMark(modifier, description)
