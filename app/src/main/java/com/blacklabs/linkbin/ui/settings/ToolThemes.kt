package com.blacklabs.linkbin.ui.settings

import androidx.compose.runtime.Composable
import com.blacklabs.linkbin.Page
import com.blacklabs.linkbin.data.Prefs
import com.blacklabs.linkbin.ui.theme.*

internal val toolScreens = listOf(
    "Editor" to "Add link", "Reader" to "Reader", "Viewer" to "File viewer",
    "ImageEdit" to "Photo editor", "VideoEdit" to "Video editor", "Web" to "Browser",
    Page.BACKUP.name to "Backups", Page.CHROME.name to "Bookmarks",
    Page.SERVICES.name to "Services", Page.CLEANER.name to "Cleaner",
    Page.CHATS.name to "LinkSouls", Page.INBOX.name to "Inbox",
    Page.FILEMANAGER.name to "File explorer", Page.PASSWORDS.name to "Passwords and 2FA",
    Page.NETWORK.name to "Speed test", Page.ACCOUNT.name to "Account"
)

@Composable
internal fun ToolTheme(prefs: Prefs, screen: String?, content: @Composable () -> Unit) {
    val key = screen?.let { prefs.custom("tool.$it", "") }.orEmpty()
    if (key.isEmpty()) content()
    else ThemeProvider(ThemeEngine.byId(key), prefs.corners, prefs.fontScale, content)
}
