package com.blacklabs.datashelf.ui.nav

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.FolderSpecial
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.ui.graphics.vector.ImageVector

/** Bottom bar icons from the Material "Rounded" set. */
internal fun roundedTabIcon(key: String): ImageVector? = when (key) {
    "home" -> Icons.Rounded.Home
    "vault" -> Icons.Rounded.Link
    "files" -> Icons.Rounded.Folder
    "apps" -> Icons.Rounded.Android
    "tools" -> Icons.Rounded.Widgets
    "office" -> Icons.Rounded.Description
    "media" -> Icons.Rounded.PhotoLibrary
    "souls" -> Icons.Rounded.Forum
    "bins" -> Icons.Rounded.FolderSpecial
    "tags" -> Icons.Rounded.Tag
    "backup" -> Icons.Rounded.CloudSync
    "settings" -> Icons.Rounded.Settings
    else -> null
}
