package com.blacklabs.linkbin.ui.account

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import com.blacklabs.linkbin.ui.common.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.blacklabs.linkbin.R
import com.blacklabs.linkbin.VaultViewModel
import com.blacklabs.linkbin.ui.common.ChatMark

/** About LinkBin: every feature in version 0.1, grouped. */
@Composable
fun AboutScreen(vm: VaultViewModel) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val version = androidx.compose.runtime.remember(ctx) { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName.orEmpty() }
    PageScaffold("About", onBack = { vm.page = null }) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Image(painterResource(R.drawable.linkbin_logo), null, Modifier.height(120.dp))
            Text("LinkBin", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(top = 12.dp))
            Text("Version $version", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Your all-in-one secure bin for links, files, documents, media and apps.", textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp))
        }
        Spacer(Modifier.height(18.dp))
        Block("What’s new in $version") {
            Feature(Icons.Rounded.Backup, "Welcome and restore", "Choose daily themes on Home after signing in. Restoring keeps setup complete and pauses automatic backups. After login, review the five newest available phone and Drive backups before restoring.")
            Feature(Icons.Rounded.Widgets, "Navigation and controls", "Shape the bottom bar, basket, selected tab and icons independently. Preview Settings rows and tool pills as you change them.")
            Feature(Icons.Rounded.Speed, "Network lab", "Use Data saver for a 5 MB download target without an upload. See the estimated time for 1 GB and compare your best download in History.")
            Feature(Icons.Rounded.Folder, "File explorer", "Browse storage and quick folders. Create ZIP, 7z, TAR, TAR.GZ, TAR.BZ2 and TAR.XZ archives. Resume the last folder, check storage use and find folders, files from the last seven days, archives or files of at least 100 MiB.")
            Feature(Icons.Rounded.Description, "Office workspace", "Change selected text to upper, lower or title case. Summarize a spreadsheet range. Rotate all PDF pages or reverse the page order.")
            Feature(Icons.Rounded.Movie, "Media studio", "Save and recall photo looks during editing. Duplicate a clip or reset its trim. Match video filters or speed across clips, view timeline duration and adjust music playback speed.")
            Feature(Icons.Rounded.Public, "Web and links", "Print pages, hide images or limit downloads to unmetered connections. Copy a clean browser URL or remove tracking parameters before saving. Filter links by offline copies, notes and missing tags. Search and sort attached services.")
            Feature(Icons.Rounded.Forum, "Chat and vault", "Filter chats by unread, direct and group messages. Search authenticator accounts by service or username. Open lock controls directly, confirm a new PIN and lock immediately.")
            Feature(Icons.Rounded.Android, "Apps and phone care", "Find split, large or disabled apps. Review pending or failed installs, filter cleaner selections and sort local backups by size.")
            Feature(Icons.Rounded.Widgets, "Tools and library", "Star tools and switch between list and grid. Sort files, find tags and domains, expand folders together and filter unread notifications.")
            Feature(Icons.Rounded.Palette, "Personalization", "Serif is the default. Preview styles before choosing one of 20 colours. Schedule different looks for tools, tabs, icons and popups. The Chat shortcut has a white tile. The sign-in screen shows all nine feature groups.")
        }
        Block("Links") {
            Feature(Icons.Rounded.Link, "Save links from anywhere", "Share from any app, paste into Quick Create, the quick-save notification, the quick-settings tile or the home screen shortcut. Pick the bin like in Google Drive.")
            Feature(Icons.Rounded.Bookmarks, "Chrome bookmarks import", "Import Chrome's bookmarks file (HTML export or Takeout JSON) with every folder kept. Also JSON, CSV and HTML import and export.")
            Feature(Icons.Rounded.AutoAwesome, "Titles, descriptions and icons", "Fetched automatically, with an offline reader copy if you want one.")
            Feature(Icons.Rounded.Sell, "Tags, pins, favourites, archive", "Filters for unread, pinned, favourites and archived, and batch actions on many links.")
            Feature(Icons.Rounded.Language, "Domain rules", "Per website: how it opens, an automatic tag and an automatic bin.")
        }
        Block("Files and bins") {
            Feature(Icons.Rounded.Folder, "Bins inside bins", "Unlimited nesting with 4,000+ icons and colours. Upload any file from your phone into any bin or outside bins; move, rename, share or save it back to the phone.")
            Feature(Icons.Rounded.Search, "Search everything", "One search for links, files, documents, photos and APKs, with voice search and filters.")
        }
        Block("Office") {
            Feature(Icons.Rounded.TableChart, "Excel editor", "Create and edit .xlsx and .csv: 70+ formulas (SUM, IF, VLOOKUP, SUMIF, COUNTIF, XLOOKUP, ROUND, TEXT, dates…), bold / italic / underline, colours, fills, borders, alignment, number formats (Rs, $, %, dates), several sheets, insert / delete rows and columns, sort, fill down, AutoSum, freeze panes, column widths, find & replace, undo / redo, zoom, export to CSV, Excel and PDF.")
            Feature(Icons.Rounded.Description, "Word editor", "Create and edit .docx, .txt and .md: bold, italic, underline, strike, sizes, fonts, colours, highlight, headings and title, bullets and numbered lists, alignment, find & replace, undo / redo, word count, export to PDF.")
            Feature(Icons.Rounded.PictureAsPdf, "PDF reader and tools", "Read with pinch zoom and page jump, draw and write notes on pages, rotate, reorder, duplicate and delete pages, save pages as pictures, merge PDFs, photos to PDF, print or save as PDF.")
        }
        Block("Photos, videos and music") {
            Feature(Icons.Rounded.AutoFixHigh, "Photo editor", "Crop with aspect ratios, rotate, flip, straighten, brightness, contrast, saturation, warmth, tint, highlights, shadows, vignette, 16 filters, draw, highlight and text. Save a copy or replace the original.")
            Feature(Icons.Rounded.Movie, "Video editor", "Join several clips, trim, split, reorder, speed 0.25×–4×, mute, rotate, filters, brightness / contrast / saturation, titles, and Reels / Shorts / YouTube / square sizes. Exports MP4.")
            Feature(Icons.Rounded.PhotoLibrary, "Gallery and players", "Photo viewer with zoom, swipe, set as wallpaper and make PDF; video player with speed control; music player with artwork, queue and repeat.")
        }
        Block("Apps") {
            Feature(Icons.Rounded.Android, "App extractor", "Installed, system and all apps with version, size, dates, minimum and target Android. Back up one or many apps to APK (split apps to .apks) into LinkBin and Download/LinkBin. Launch, uninstall, Play Store, app info and share.")
            Feature(Icons.Rounded.InstallMobile, "Install and restore", "Install APK, APKS, XAPK and APKM files from your phone or your backups, all at once in a row or one by one, without Shizuku. Android shows its own Install button for each app; the permission is asked only once.")
        }
        Block("Look and feel") {
            Feature(Icons.Rounded.Palette, "Style gallery", "Choose a light or dark design, then preview its 20 colours. Serif is the default font.")
            Feature(Icons.Rounded.Dashboard, "Bottom bar studio", "${com.blacklabs.linkbin.ui.nav.BarKit.presets.size} presets, a large centre basket and your own saved bars.")
            Feature(Icons.Rounded.Android, "App icon", "18 icon shapes (phone's shape, circle, squircle, hexagon, shield, flower, clover, pill, arch and more) in 17 colours. Dark colours add a soft glow behind the logo.")
            Feature(Icons.Rounded.SelectAll, "Move and copy like a computer", "Cut, copy and paste folders, links and files. Drag the ⋮⋮ handle of selected items onto any folder, or onto the bar at the top to move them up a level, then choose Move or Copy.")
            Feature(Icons.Rounded.ViewAgenda, "Themes that change by themselves", "Choose from patterned light and dark themes in 20 colour schemes each. Let LinkBin switch theme every few minutes, hours or days, inside one type or completely random.")
            Feature(Icons.Rounded.ViewAgenda, "Fonts, popups and bottom bars", "Choose a font or import a .ttf, then customize icons, popups, individual tiles, chat bubbles and the bottom bar.")
            Feature(Icons.Rounded.Android, "Apps & services, browser and AI", "Attach Canva, Adobe, Figma, Google apps, Gemini, ChatGPT, Claude, YouTube, news and Islamic reminder pages in folders. They open in their own app or in LinkBin's browser with mobile and desktop sites, uploads and downloads.")
            Feature(Icons.Rounded.Android, "Home screen", "Hold any tool, service or customization to add it to your phone's home screen, and add the LinkBin widgets from the widget list.")
            Feature(Icons.Rounded.Android, "Archives, ringtones and more", "Open and unpack ZIP, 7z, RAR, TAR, GZ, BZ2, XZ and more into bins; pack files as ZIP, 7z or TAR.GZ; set any song as ringtone, notification or alarm sound, or as a tone for WhatsApp and other apps.")
            Feature({ ChatMark(Modifier.size(28.dp)) }, "Chat", "Chat with other LinkBin users by code or email: one-to-one and groups, links, photos, files up to 15 MB, whole folders of links, seen ticks, 12 chat themes and new-message alerts.")
            Feature(Icons.Rounded.Android, "Cleaner & hibernator", "Stop apps running in the background and clear their cache one after another behind a LinkBin loading screen, using the LinkBin Cleaner accessibility helper you switch on.")
            Feature(Icons.Rounded.Android, "Browser add-ons", "Ad and tracker blocker, dark pages, text size, pop-up control, find in page, translate, and user scripts from Greasy Fork (like extensions). Google sign-in continues in a secure Chrome tab.")
            Feature(Icons.Rounded.SelectAll, "Select many at once", "Hold a link, file, photo or folder, then slide your finger to select more. Select all, then share, move, delete, archive, tag, install or make a PDF in one go.")
            Feature(Icons.Rounded.ViewAgenda, "Every tab your way", "Give each tab its own name, header style (large, compact, centred, colour banner, with logo, underlined or hidden), background, accent colour, card style and corners. Home sections can be shown, hidden and reordered.")
            Feature(Icons.Rounded.ViewAgenda, "Links, folders and home", "Link layouts, card styles, corner roundness, icon shapes, folder icon styles and sizes, home tile styles and which home sections show.")
            Feature(Icons.Rounded.Wallpaper, "Wallpapers and text", "Theme backgrounds, your own colour or photo, text size, corner style and the animated opening screen (7 s, adjustable).")
        }
        Block("Safety") {
            Feature(Icons.Rounded.Lock, "Private by design", "Everything stays on your phone, with an optional PIN and fingerprint lock.")
            Feature(Icons.Rounded.CloudDone, "Backup and restore everything", "One backup holds the whole app: links, folders, notes, offline pages, every file, APK backups of your apps, themes, bottom bar, app icon, tab looks, wallpaper and all settings. Keep it on the phone, as a file, or in your own Google Drive; keep the newest 1 to 10, pick which one to restore, and choose how often it runs by itself (every 6 or 12 hours, daily, every 3 days, weekly or monthly).")
            Feature(Icons.Rounded.Person, "Optional account", "Log in with Google, email and more; your profile picture shows across LinkBin.")
        }
        Block("Black Labs Tech") {
            Text("Technology, built with care.", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Text(
                "Black Labs Tech is a technology company that designs and builds apps for every platform. We turn everyday problems into fast, private and beautifully simple software that people enjoy using.",
                fontSize = 15.sp, lineHeight = 22.sp
            )
            Text("Founded by Mr. Malic Muneeb.", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        }
        Text(
            "LinkBin $version · © Black Labs Tech", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 16.dp)
        )
    }
}

@Composable
private fun Block(title: String, content: @Composable () -> Unit) {
    Text(title.uppercase(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 6.dp, top = 8.dp, bottom = 6.dp))
    Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { content() }
    }
}

@Composable
private fun Feature(icon: ImageVector, title: String, body: String) {
    Feature({ Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 2.dp).size(22.dp)) }, title, body)
}

@Composable
private fun Feature(leading: @Composable () -> Unit, title: String, body: String) {
    Row(verticalAlignment = Alignment.Top) {
        leading()
        Column(Modifier.padding(start = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
