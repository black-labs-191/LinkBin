package com.blacklabs.linkbin.ui.nav

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.twotone.Home
import androidx.compose.material.icons.twotone.ContentCopy
import androidx.compose.material.icons.twotone.Folder
import androidx.compose.material.icons.twotone.Android
import androidx.compose.material.icons.twotone.Widgets
import androidx.compose.material.icons.twotone.Description
import androidx.compose.material.icons.twotone.PhotoLibrary
import androidx.compose.material.icons.twotone.FolderSpecial
import androidx.compose.material.icons.twotone.Tag
import androidx.compose.material.icons.twotone.CloudSync
import androidx.compose.material.icons.twotone.Settings
import androidx.compose.ui.graphics.vector.ImageVector

/** Bottom bar icons from the Material "TwoTone" set. */
internal fun twotoneTabIcon(key: String): ImageVector? = when (key) {
    "home" -> Icons.TwoTone.Home
    "clone" -> Icons.TwoTone.ContentCopy
    "files" -> Icons.TwoTone.Folder
    "apps" -> Icons.TwoTone.Android
    "tools" -> Icons.TwoTone.Widgets
    "office" -> Icons.TwoTone.Description
    "media" -> Icons.TwoTone.PhotoLibrary
    "bins" -> Icons.TwoTone.FolderSpecial
    "tags" -> Icons.TwoTone.Tag
    "backup" -> Icons.TwoTone.CloudSync
    "settings" -> Icons.TwoTone.Settings
    else -> null
}
