package com.blacklabs.linkbin.ui.nav

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.FolderSpecial
import androidx.compose.material.icons.outlined.Tag
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.ui.graphics.vector.ImageVector

/** Bottom bar icons from the Material "Outlined" set. */
internal fun outlinedTabIcon(key: String): ImageVector? = when (key) {
    "home" -> Icons.Outlined.Home
    "clone" -> Icons.Outlined.ContentCopy
    "files" -> Icons.Outlined.Folder
    "apps" -> Icons.Outlined.Android
    "tools" -> Icons.Outlined.Widgets
    "office" -> Icons.Outlined.Description
    "media" -> Icons.Outlined.PhotoLibrary
    "bins" -> Icons.Outlined.FolderSpecial
    "tags" -> Icons.Outlined.Tag
    "backup" -> Icons.Outlined.CloudSync
    "settings" -> Icons.Outlined.Settings
    else -> null
}
