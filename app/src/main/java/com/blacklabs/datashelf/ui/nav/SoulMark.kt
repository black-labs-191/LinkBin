package com.blacklabs.datashelf.ui.nav

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.Image
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import com.blacklabs.datashelf.R

@Composable
fun SoulMark(modifier: Modifier, label: String = "LinkSouls") {
    Image(painterResource(R.drawable.souls_heart), label, modifier.scale(1.23f))
}

internal fun alternateIcon(key: String, set: String): ImageVector? {
    if (set != "play" && set != "studio") return null
    val play = set == "play"
    return when (key) {
        "home" -> if (play) Icons.Rounded.Cottage else Icons.Rounded.Dashboard
        "vault" -> if (play) Icons.Rounded.Bookmarks else Icons.Rounded.Language
        "files" -> if (play) Icons.Rounded.SnippetFolder else Icons.Rounded.FolderOpen
        "apps" -> if (play) Icons.Rounded.Games else Icons.Rounded.Apps
        "tools" -> if (play) Icons.Rounded.AutoAwesome else Icons.Rounded.Construction
        "office" -> if (play) Icons.Rounded.EditNote else Icons.Rounded.Article
        "media" -> if (play) Icons.Rounded.Movie else Icons.Rounded.Collections
        "bins" -> if (play) Icons.Rounded.ShoppingBasket else Icons.Rounded.Inventory2
        "tags" -> if (play) Icons.Rounded.Sell else Icons.Rounded.Label
        "backup" -> if (play) Icons.Rounded.CloudDone else Icons.Rounded.CloudUpload
        "settings" -> if (play) Icons.Rounded.Palette else Icons.Rounded.Tune
        else -> null
    }
}
