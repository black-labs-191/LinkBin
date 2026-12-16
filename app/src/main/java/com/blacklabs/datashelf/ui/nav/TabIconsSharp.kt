package com.blacklabs.datashelf.ui.nav

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.sharp.Forum
import androidx.compose.material.icons.sharp.Home
import androidx.compose.material.icons.sharp.Link
import androidx.compose.material.icons.sharp.Folder
import androidx.compose.material.icons.sharp.Android
import androidx.compose.material.icons.sharp.Widgets
import androidx.compose.material.icons.sharp.Description
import androidx.compose.material.icons.sharp.PhotoLibrary
import androidx.compose.material.icons.sharp.FolderSpecial
import androidx.compose.material.icons.sharp.Tag
import androidx.compose.material.icons.sharp.CloudSync
import androidx.compose.material.icons.sharp.Settings
import androidx.compose.ui.graphics.vector.ImageVector

/** Bottom bar icons from the Material "Sharp" set. */
internal fun sharpTabIcon(key: String): ImageVector? = when (key) {
    "home" -> Icons.Sharp.Home
    "vault" -> Icons.Sharp.Link
    "files" -> Icons.Sharp.Folder
    "apps" -> Icons.Sharp.Android
    "tools" -> Icons.Sharp.Widgets
    "office" -> Icons.Sharp.Description
    "media" -> Icons.Sharp.PhotoLibrary
    "souls" -> Icons.Sharp.Forum
    "bins" -> Icons.Sharp.FolderSpecial
    "tags" -> Icons.Sharp.Tag
    "backup" -> Icons.Sharp.CloudSync
    "settings" -> Icons.Sharp.Settings
    else -> null
}
