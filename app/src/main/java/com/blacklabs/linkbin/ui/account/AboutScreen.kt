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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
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

/** About LinkBin 1.0.2: the complete feature guide, grouped by area. */
@Composable
fun AboutScreen(vm: VaultViewModel) {
    val shellBack = com.blacklabs.linkbin.ui.nav.LocalShellBack.current
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val version = androidx.compose.runtime.remember(ctx) {
        ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName?.takeIf { it.isNotBlank() } ?: "1.0.2"
    }
    var replayTour by rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    com.blacklabs.linkbin.InnerBackHandler(replayTour) { replayTour = false }
    if (replayTour) {
        com.blacklabs.linkbin.ui.splash.TourScreen(vm.prefs) { replayTour = false }
        return
    }
    PageScaffold("About", onBack = { shellBack?.invoke() }) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Image(painterResource(R.drawable.linkbin_logo), "LinkBin logo", Modifier.height(152.dp))
            Text("LinkBin", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(top = 10.dp))
            Text("Version $version", color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.SemiBold)
            Text(
                "One bin for your whole phone — links, files, documents, apps, chats and tools, " +
                    "beautifully organised and private by design.",
                textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp)
            )
        }
        Spacer(Modifier.height(18.dp))
        com.blacklabs.linkbin.ui.splash.ReplayTourRow(onClick = { replayTour = true })
        Spacer(Modifier.height(18.dp))

        Block("What's new in 1.0.2") {
            Feature(Icons.Rounded.AutoAwesome, "A bigger, cleaner logo", "The LinkBin basket now fills its tile in the app drawer, recents and home screen — no black ring, on a warm cream backdrop. It is bigger in the header, bottom bar and opening screen too.")
            Feature(Icons.Rounded.ArrowBack, "Back goes back — properly", "The back gesture now steps back inside each tool first (wizard steps, sub-pages, folders), then to the page you came from. It only returns Home at the very root.")
            Feature(Icons.Rounded.Settings, "Settings, redesigned", "Searchable settings with clear sections, a friendly Guest card, and a new Shortcuts option to choose your home-screen tools any time.")
            Feature(Icons.Rounded.PushPin, "Home-screen shortcuts, your pick", "Seven everyday tools are pre-picked on first open; change the selection whenever you like in Settings → Shortcuts.")
        }

        Block("Links & LinkFiles") {
            Feature(Icons.Rounded.Link, "Save links from anywhere", "Share from any app, paste into Quick Create, use the quick-save notification, the quick-settings tile or a home-screen shortcut — then pick the bin, just like Google Drive.")
            Feature(Icons.Rounded.Folder, "LinkFiles: bins inside bins", "Unlimited nesting with 4,000+ icons and colours. Upload any file into any bin (or outside bins), then move, rename, share or save it back to the phone.")
            Feature(Icons.Rounded.AutoAwesome, "Titles, descriptions & icons", "Fetched automatically in the background, with an offline reader copy if you want one.")
            Feature(Icons.Rounded.Sell, "Tags, pins, favourites, archive", "Filters for unread, pinned, favourites and archived, batch actions on many links, and per-website domain rules for how a site opens, its auto-tag and its auto-bin.")
            Feature(Icons.Rounded.Bookmarks, "Import & export", "Chrome bookmarks (HTML export or Takeout JSON) with every folder kept, plus JSON, CSV and HTML import and export.")
            Feature(Icons.Rounded.Search, "Search everything", "One search across links, files, documents, photos and APKs, with voice search and filters.")
            Feature(Icons.Rounded.SelectAll, "Select many at once", "Hold an item, slide to select more, then share, move, delete, archive, tag, install or make a PDF in one go. Cut, copy, paste and drag-and-drop work like on a computer.")
        }

        Block("AppClone & apps") {
            Feature(Icons.Rounded.ContentCopy, "AppClone", "Run a second copy of an app — a second WhatsApp, a work account, a test login — inside LinkBin's own clone space. No work profile needed.")
            Feature(Icons.Rounded.CloudDone, "microG inside the clone", "Cloned apps get their own Play Store and Google sign-in through microG, so restores and second logins work inside the clone space.")
            Feature(Icons.Rounded.Android, "App extractor", "Installed, system and all apps with version, size, dates and Android versions. Back up one or many apps to APK (split apps to .apks), launch, uninstall, open Play Store or app info, and share.")
            Feature(Icons.Rounded.InstallMobile, "Split-APK installer", "Install APK, APKS, XAPK and APKM bundles from your phone or your backups, in a queue or one by one — no Shizuku, no computer. Android shows its own Install button for each app.")
        }

        Block("LinkSouls, LinkShare & browser") {
            Feature({ ChatMark(Modifier.size(28.dp)) }, "LinkSouls", "Chat with other LinkBin users by code or email: one-to-one and groups, links, photos, files up to 15 MB, whole folders of links, seen ticks, 12 chat themes, a Soul ID profile and new-message alerts.")
            Feature(Icons.Rounded.Share, "LinkShare", "Send files, apps and folders straight to a nearby phone over your local network — fast, direct and account-free.")
            Feature(Icons.Rounded.Public, "Built-in browser", "Mobile and desktop sites, uploads and downloads, ad and tracker blocking, dark pages, text size, pop-up control, find in page, translate and user scripts. Google sign-in continues in a secure Chrome tab.")
            Feature(Icons.Rounded.Apps, "Apps & services", "Attach Canva, Adobe, Figma, Google apps, Gemini, ChatGPT, Claude, YouTube, news and Islamic reminder pages in folders; they open in their own app or in LinkBin's browser.")
            Feature(Icons.Rounded.Speed, "Speed test & network lab", "Measure download and upload, use Data saver for a light 5 MB test, see the estimated time for 1 GB and compare your best runs in History.")
        }

        Block("LinkSolution & LinkKeys") {
            Feature(Icons.Rounded.Build, "LinkSolution — 95 tools", "A toolbox for everyday jobs: converters, calculators, QR and barcode tools, text and colour tools, timers, a compass, a level, a mirror, unit and currency conversion and much more — all offline, all in one place.")
            Feature(Icons.Rounded.Keyboard, "LinkKeys keyboard", "LinkBin's own keyboard with 1,728 themes, layouts and languages, clipboard history, quick phrases and your saved links one tap away while you type.")
        }

        Block("Office & editors") {
            Feature(Icons.Rounded.TableChart, "Excel editor", "Create and edit .xlsx and .csv: 70+ formulas (SUM, IF, VLOOKUP, SUMIF, COUNTIF, XLOOKUP, ROUND, TEXT, dates…), formatting, colours, fills, borders, number formats (Rs, $, %, dates), several sheets, insert/delete rows and columns, sort, AutoSum, freeze panes, find & replace, undo/redo, zoom and export to CSV, Excel and PDF.")
            Feature(Icons.Rounded.Description, "Word editor", "Create and edit .docx, .txt and .md: bold, italic, underline, strike, sizes, fonts, colours, highlight, headings, bullets and numbered lists, alignment, find & replace, undo/redo, word count and export to PDF.")
            Feature(Icons.Rounded.PictureAsPdf, "PDF reader & tools", "Pinch zoom and page jump, draw and write on pages, rotate, reorder, duplicate and delete pages, save pages as pictures, merge PDFs, turn photos into PDF, print or save as PDF.")
            Feature(Icons.Rounded.AutoFixHigh, "Photo editor", "Crop with aspect ratios, rotate, flip, straighten, brightness, contrast, saturation, warmth, tint, highlights, shadows, vignette, 16 filters, draw, highlight and text. Save a copy or replace the original.")
            Feature(Icons.Rounded.Movie, "Video editor", "Join clips, trim, split, reorder, speed 0.25×–4×, mute, rotate, filters, titles and Reels / Shorts / YouTube / square sizes. Exports MP4.")
            Feature(Icons.Rounded.PhotoLibrary, "Gallery & players", "Photo viewer with zoom, swipe, set-as-wallpaper and make-PDF; video player with speed control; music player with artwork, queue and repeat.")
        }

        Block("Explorer, cleaner & passwords") {
            Feature(Icons.Rounded.FolderOpen, "File explorer", "Browse your whole storage with dual panes, quick folders and 256 explorer themes. Create ZIP, 7z, TAR, TAR.GZ, TAR.BZ2 and TAR.XZ archives; open and unpack ZIP, 7z, RAR, TAR, GZ, BZ2 and XZ; resume the last folder; find recent files, archives and files over 100 MiB.")
            Feature(Icons.Rounded.CleaningServices, "Cleaner & hibernator", "Clear caches and stop apps running in the background, one after another behind a LinkBin loading screen, using the LinkBin Cleaner accessibility helper you switch on. There's a mini game while you wait.")
            Feature(Icons.Rounded.Password, "Passwords & autofill", "A foldered password vault with an authenticator, plus LinkBin autofill that fills sign-ins across your apps and browser.")
            Feature(Icons.Rounded.MusicNote, "Ringtones & sounds", "Set any song as ringtone, notification or alarm sound, or as a tone for WhatsApp and other apps.")
        }

        Block("Make it yours") {
            Feature(Icons.Rounded.Palette, "Themes & catalogs", "Patterned light and dark themes in 20 colour schemes, 256 explorer themes, 1,728 LinkKeys themes and browsable catalogs with search, favourites and recents. Let LinkBin switch themes by itself every few minutes, hours or days.")
            Feature(Icons.Rounded.Dashboard, "Bottom bar studio", "${com.blacklabs.linkbin.ui.nav.BarKit.presets.size} presets, a large centre basket, selectable shortcuts and your own saved bars — shape, basket, selected tab and icons styled independently.")
            Feature(Icons.Rounded.Apps, "App icon", "18 icon shapes (phone's shape, circle, squircle, hexagon, shield, flower, clover, pill, arch and more) in 17 colours, drawn large on a clean cream tile. Dark colours add a soft glow behind the logo.")
            Feature(Icons.Rounded.ViewAgenda, "Every tab your way", "Each tab gets its own name, header style, background, accent colour, card style and corners. Home sections can be shown, hidden and reordered; fonts can be chosen or imported (.ttf); popups, tiles and chat bubbles are all customisable.")
            Feature(Icons.Rounded.Widgets, "Widgets & shortcuts", "Add LinkBin widgets from the widget list, hold any tool or service to pin it to your home screen, and pick your shortcut tools in Settings → Shortcuts.")
            Feature(Icons.Rounded.Wallpaper, "Wallpapers & opening screen", "Theme backgrounds, your own colour or photo, text size, corner style and the animated opening screen on first launch.")
        }

        Block("Safety & backup") {
            Feature(Icons.Rounded.Lock, "Private by design", "Everything stays on your phone, with an optional PIN and fingerprint/face lock. Guest mode needs no account at all.")
            Feature(Icons.Rounded.CloudDone, "Backup & restore everything", "One backup holds the whole app: links, folders, notes, offline pages, every file, APK backups, themes, bottom bar, app icon, tab looks, wallpaper and all settings. Keep it on the phone, as a file, or in your own Google Drive; keep the newest 1 to 10, restore any of them, and schedule automatic backups from every 6 hours to monthly.")
            Feature(Icons.Rounded.Person, "Optional account", "Log in with Google, email and more; your profile picture and Soul ID show across LinkBin and LinkSouls.")
        }

        Block("Black Labs Tech") {
            Text("Technology, built with care.", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Text(
                "Black Labs Tech is a technology company that designs and builds apps for every platform. " +
                    "We turn everyday problems into fast, private and beautifully simple software that people enjoy using. " +
                    "LinkBin is our flagship: one calm, capable home for everything on your phone.",
                fontSize = 15.sp, lineHeight = 22.sp
            )
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                com.blacklabs.linkbin.ui.splash.FounderPortrait()
            }
            Text("Mr Malic Muneeb", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
            Text(
                "Crafted with passion by Mr Malic Muneeb — Black Labs Tech. At your service.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Block("Open-source licenses") {
            Text(
                "LinkBin is built with open-source software. We thank their authors; each library remains under its own license.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            License("AndroidX & Jetpack Compose", "Apache License 2.0 — Google")
            License("Material Symbols / Material Icons", "Apache License 2.0 — Google")
            License("Kotlin & kotlinx.coroutines", "Apache License 2.0 — JetBrains")
            License("Coil", "Apache License 2.0 — Coil Contributors")
            License("Room", "Apache License 2.0 — Google")
            License("Media3 (ExoPlayer)", "Apache License 2.0 — Google")
            License("Firebase Auth & Firestore", "Apache License 2.0 — Google")
            License("Apache Commons Compress", "Apache License 2.0 — The Apache Software Foundation")
            License("XZ for Java (org.tukaani)", "Public domain")
            License("Junrar", "Unlicense / public domain")
            License("ZXing", "Apache License 2.0 — ZXing Authors")
            License("microG (used by AppClone)", "Apache License 2.0 — microG Project")
            Text(
                "Full license texts are available from each project's repository. " +
                    "LinkBin, LinkFiles, AppClone, LinkSouls, LinkShare, LinkSolution and LinkKeys are trademarks of Black Labs Tech.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Text(
            "LinkBin $version · © Black Labs Tech · Mr Malic Muneeb", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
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

@Composable
private fun License(name: String, license: String) {
    Row(verticalAlignment = Alignment.Top) {
        Icon(Icons.Rounded.Description, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 2.dp).size(20.dp))
        Column(Modifier.padding(start = 12.dp)) {
            Text(name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(license, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
