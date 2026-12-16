package com.blacklabs.datashelf.ui.nav

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.FolderSpecial
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Settings
import androidx.compose.ui.graphics.vector.ImageVector

/** Bottom bar icons from the Material "Filled" set. */
internal fun filledTabIcon(key: String): ImageVector? = when (key) {
    "home" -> Icons.Filled.Home
    "vault" -> Icons.Filled.Link
    "files" -> Icons.Filled.Folder
    "apps" -> Icons.Filled.Android
    "tools" -> Icons.Filled.Widgets
    "office" -> Icons.Filled.Description
    "media" -> Icons.Filled.PhotoLibrary
    "souls" -> Icons.Filled.Forum
    "bins" -> Icons.Filled.FolderSpecial
    "tags" -> Icons.Filled.Tag
    "backup" -> Icons.Filled.CloudSync
    "settings" -> Icons.Filled.Settings
    else -> null
}
