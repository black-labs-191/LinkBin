# LinkBin — project memory (read this first)

> **For Claude in a new chat:** this file is the full history and current state of the LinkBin app,
> built with the user over several chats. Read Parts 1–6 before changing anything. The user writes
> short messages on a phone; deliver a complete project zip called **LinkBin.zip** after every change.
> Last updated: 16 Dec 2026.

---

## Part 1 — What LinkBin is

- **App:** LinkBin by **Black Labs Tech**, an Android app (Kotlin + Jetpack Compose) that keeps
  web links, files, PDFs, Excel/Word documents, photos, videos, music and APKs in one place, with
  built-in editors, backup and a lot of customization.
- **Owner:** Muhammad Irfan Amir (GitHub `black-labs-191`, repo `LinkBin`; earlier `malic-4u/LinkBin`).
- **Version:** set by git tags since 16 Dec 2026: tag `v0.2.0` → versionName `0.2.0`, versionCode `200`
  (major*10000 + minor*100 + patch). Untagged builds are 0.1 / 1.
- **IDs:** namespace / Kotlin package `com.blacklabs.datashelf`, applicationId `app.blacklabs.linkbin`
  (the project grew out of an older app called "DataShelf", so many names still say DataShelf / Vault).

## Part 2 — How the user builds it (important)

- **Since 16 Dec 2026 the source lives in the GitHub repo `black-labs-191/LinkBin` (public) as normal
  files** — no more LinkBin.zip uploads. Claude has push access through the linked GitHub account.
  Workflow: Claude works on a branch, pushes, opens a pull request; the user merges it on GitHub.
- **GitHub Actions** `.github/workflows/android.yml`: Java 17, Gradle 8.7. Builds every push to `main`,
  every pull request, every published release and the manual "Run workflow" button (input `version`). With signing secrets present it runs `assembleRelease`,
  else `assembleDebug`. Prints errors with `grep -E "^e: |error:|What went wrong" -A6 build.log`.
  Uploads the APK as a run artifact; a version (Run workflow input, or a published release) also
  creates tag `vX.Y.Z` and publishes a GitHub Release with
  `LinkBin-vX.Y.Z.apk` (softprops/action-gh-release); its text comes from `docs/releases/vX.Y.Z.md`
  (write that file before releasing; CHANGELOG.md gets one line per version). The Claude session's
  git proxy refuses tag pushes and ref/release API writes, so the USER presses Run workflow (Actions →
  Build LinkBin → Run workflow → version) to publish; Claude pushes branches and opens PRs, and the
  USER merges them (auto mode blocks Claude merging into main). Input "0.2" becomes "0.2.0".
- **Commit identity:** at the owner's request (16 Dec 2026), Claude makes every commit under the owner's
  own GitHub identity (the same name and email as their uploads, account black-labs-191), so only they
  appear as a contributor from now on. Three earlier commits by "Claude" stay in main's history.
- **v0.1.0 released 16 Dec 2026 19:17 PKT**: github.com/black-labs-191/LinkBin/releases/tag/v0.1.0,
  LinkBin-v0.1.0.apk 33.4 MB, signed SHA-1 BF:DB:CD:B1…. Permanent newest-APK link (from the next release
  on): github.com/black-labs-191/LinkBin/releases/latest/download/LinkBin.apk README shows
  `docs/images/linkbin-promo.png`. First build of this layout passed on 16 Dec 2026 (debug, no secrets).
- **Secrets (repo Settings → Secrets and variables → Actions)**, never in the repo:
  `GOOGLE_SERVICES_JSON` (file text), `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`.
  The workflow writes `app/google-services.json` and `app/release.keystore` and deletes them after.
  `app/build.gradle.kts` reads `KEYSTORE_PASSWORD` / `KEY_ALIAS` / `KEY_PASSWORD` / `LINKBIN_VERSION`
  from the environment and has no passwords in it. `.gitignore` blocks keystores, google-services.json,
  build output and local.properties.
- **Signing key:** a NEW key (alias `linkbin`, RSA 4096, PKCS12) was made on 16 Dec 2026 because the old
  `shelf.keystore` and its password had been public in the repo. New key SHA-1
  `BF:DB:CD:B1:E6:3E:2F:16:9D:A8:3F:67:31:15:0A:78:45:37:5F:A4`. The user keeps the keystore file and
  password (Claude does not keep them). Phones with v0.1 (old key) must uninstall once and install
  the new build. The new SHA-1/SHA-256 must be added in Firebase → Project settings → Your apps.
- Claude's workspace **cannot download from Google Maven**, so Claude cannot compile the APK.
  The first real compile is the CI run on the pull request. When it fails, read the run's log and fix.
- **How Claude checked code without compiling:** Gradle's bundled
  `kotlin-compiler-embeddable` was used for syntax-only checks (library references come out
  "unresolved", which is expected), plus small Python scripts that check missing imports, wrong
  named arguments, `vm.` / `prefs.` members that don't exist, duplicate top-level declarations in a
  package, broken resource references and invalid XML.

## Part 3 — Tool versions

AGP 8.5.2 · Kotlin 1.9.24 · KSP 1.9.24-1.0.20 · Compose compiler extension 1.5.14 ·
Compose BOM 2024.06.00 (material3 1.2.x, foundation 1.6.x) · compileSdk/targetSdk 34 · minSdk 24 ·
Room 2.6.1 · Coil 2.6.0 (+ coil-video) · Media3 1.4.1 (exoplayer, ui, transformer, effect, common) ·
exifinterface 1.3.7 · Firebase Auth (applied only when google-services.json exists) ·
material-icons-extended. Release: minify **off**, lint `checkReleaseBuilds = false`.
Kotlin compiler flags opt in to ExperimentalMaterial3Api, ExperimentalFoundationApi,
ExperimentalLayoutApi, ExperimentalComposeUiApi, ExperimentalAnimationApi.

## Part 4 — Everything the user asked for (in order), and how it was done

1. **Apply all earlier requests** from a previous chat (on another account) that never got applied.
2. **Profile picture** in the home header when signed in → `ProfileAvatar` (Coil, sharper Google
   photo via `=s256-c`).
3. **No dark-blue flash** when the app opens → cream `windowBackground`; later the user asked for
   **no logo screen at all** → Android 12+ system splash uses a transparent icon
   (`drawable/splash_none.xml`) on cream `#F6F3EC`, so it looks like the app opens straight into
   the animation.
4. **Opening animation = the user's own splash image, fully animated:** clouds, twinkling stars,
   comet, rocket flame, moving waves (bitmap mesh), heartbeat pulse, the six file icons (Excel,
   PDF, Word, APK, image, music) pulled on light ropes into the basket, final glow, then the app
   opens. Pieces were cut from the image (`splash_base.jpg` + `spl_*.png`). Length was **10 s, now
   7 s** (Settings → Customizations → Text, motion & opening; 7/10/5/3/off; tap to skip).
   Uses a real-time clock (`withFrameNanos`) so the phone's animation-speed setting can't shorten it.
5. **Header:** logo a little smaller; "LinkBin" text lined up with the basket (`LogoTitle`).
6. **Home page** like the user's mockups; main theme = soft pastel glass ("glass_teal"); search,
   category chips, Quick Create & Import, six category tiles, tools strip, recently added.
7. **100+ themes with preview** → 11 looks × 12 colours = **132 themes**, light and dark
   (`ThemeEngine`, gallery with full preview before applying).
8. **APK tools** like the user's reference app: Installed / System / All / Backups, version, size,
   dates, details sheet (type, version, min/target SDK, installed/updated), backup, launch,
   uninstall, Play Store, app info; backup to `Download/LinkBin/APK Backups`; install single or many
   APK / APKS / XAPK / APKM with `PackageInstaller` sessions. **Limit (told to the user):** without
   root or Shizuku Android still asks for one "Install" tap per app; the unknown-sources permission
   is asked once.
9. **Office inside the app:** own XLSX reader/writer + formula engine (~70 functions), sheet editor;
   DOCX reader/writer + rich text editor; PDF viewer (read/pages, rotate, move, delete, merge,
   annotate, print); export to PDF/CSV; create **New Excel / New Doc inside any folder**.
10. **Media:** photo viewer + editor (crop, rotate, straighten, adjust, 16 filters, markup),
    video player, **video editor** (trim, split, join, speed, mute, rotate, filters, text, aspect;
    Media3 Transformer), music player.
11. **Files:** upload any file, keep inside LinkBin folders or save back to the phone, open with
    another app, share; "Open with LinkBin" and "Share to LinkBin" from other apps.
12. **Import Chrome bookmarks** (HTML or JSON, keeps folders under "Chrome bookmarks"). Told the
    user: Chrome on Android can't export bookmarks; use desktop Chrome or Google Takeout.
13. **Login screen** restyled to match the opening screen and home theme (artwork on top, feature
    chips, glass sign-in card, Google + email, "Continue without an account").
14. **About page** lists every feature; version 0.1.
15. **Build error fix:** duplicate `mix()` / `onColor()` in `Theme.kt` and `ThemeEngine.kt`
    (only the ThemeEngine ones remain).
16. **Crash at the end of the opening animation:** `sin(PI)` gave a tiny negative alpha and
    Compose `Color` throws on alpha < 0 → every alpha in the splash is clamped. Added a **crash
    report**: uncaught errors are saved to `files/last_crash.txt` and shown on the next start with
    Copy / Share buttons.
17. **App icon:** logo made smaller, then the **basket centred** in the icon; **9 border shapes ×
    5 colours** the user can choose in the app (see Part 5).
18. **White square inside glass cards** (Android's elevation shadow showing through see-through
    cards) → replaced with `Modifier.softShadow` that draws only outside the shape; the colour line
    on top of glass cards was removed.
19. **Bottom bar:** basket (empty, with a plus) always in the centre; the user complained the
    basket sat too low → the basket's body is now centred with the tab icons and the plus sticks up.
    The user wanted many bar types, baskets, pills, icons, plus custom → **Bottom bar studio**.
20. **Customization on every tab + a Customizations section in Settings** holding all of it.
21. **Back up and restore EVERYTHING** (links, folders, files, apps, themes, settings, "app current
    stage") to the phone, to a file and to Google Drive; keep the newest 5 (adjustable 1–10) and
    choose which to restore; choose how often automatic backups run, separately for phone and Drive.
22. **Multi-select everywhere:** hold an item then slide to select more, select all / none, then
    delete, share, move and other bulk actions (Links, Files, Bins, Media; Apps already had it).
23. **16 Dec 2026 big request** (with screenshots of the bar studio, Customizations, Settings dialog and
    Account page). Done this round: dark-bar baskets fixed (no more flat green/white blobs), 100+
    bottom bars, many more icon shapes and colours, ~50 theme types × many colours in tabs with
    automatic theme switching, Customizations renamed and grouped by type, popup styles, fonts, a
    full Account page, Apps & services hub with folders (Canva, Adobe, Gemini, YouTube…), in-app
    browser (mobile/desktop), hold-to-add-to-home-screen, 2 launcher widgets, ringtone/notification/
    per-app sound, zip unpack/pack. Still to do from that request (later rounds): full file explorer
    (Basic/Advanced, all phone files), password manager + 2FA authenticator + autofill + import,
    browser tabs/extensions/themes, chat between users, CapCut-level video editor and pro photo
    editor, app-wide icon packs, RAR/7z, cache cleaner/app hibernator. Declined: downloading videos
    from YouTube/Facebook/Instagram/TikTok (Vidmate/1DM-style) — only plain direct-link downloads.
    Silent cache cleaning / hibernating other apps needs root, Shizuku or accessibility; WebView
    cannot run real Chrome extensions; Google may refuse sign-in inside the in-app browser.
24. **Android 7 to latest, fast:** minSdk stays 24; new code guards newer APIs by version; Android 7–9
    get a one-time storage permission ask; `androidx.profileinstaller` added for faster start.
25. **Move/copy folders like Windows/Android, and drag and drop a folder into a folder** — cut, copy,
    paste, copy-to, and drag the ⋮⋮ handle of selected items onto a folder (or the "move up" bar).
26. **"Complete all these and chat on free Firebase"** (16 Dec, 02:08): cleaner/hibernator one by one
    behind a loading screen (like Hibernator), browser "extensions" (how desktop browsers on Play
    Store do it — they are whole Chromium forks; LinkBin gives add-ons + user scripts instead), a
    Google sign-in solution (Chrome tab), all archive types, and chat on the FREE Spark plan.
    Done: all of these. Still declined: YouTube/Facebook/Instagram/TikTok video downloading.
    Still to come: file explorer, password manager + authenticator, editors, icon packs, browser tabs.
27. **Round 4 (16 Dec, 03:05–03:24, after the round-3 build ran on the phone):** "Nothing in chat
    options", "cleaning screen too basic — best UI with animated loading", "Services page glitchy and
    transparent; Add services bottom transparent", "dark-bar baskets distorted, LinkBin can't be read",
    "only 2 widgets, logo too small", "home customisation too minimum, no preview — live preview,
    adjust pinned tiles, change home look fully", "the 5 rows outside Customizations → all inside",
    "Settings menu style (tiles/pills) customisable", "notifications too basic, no colours/icons",
    "zip opened UI too bad — like ZArchiver Pro, customisable", "complete all remaining features".
    Then (03:18): "network speed test, default and custom (download size, different servers), network
    modes, signal strength of mobile data and Wi-Fi and much more". Then (03:24): "on the home page
    combine PDF, photos, Excel, Word, videos into ONE tile so there is space for new features; choose
    the best top features for the home page by default".
    Done: all of these (see Part 5 round 4). Still declined: video downloader.
28. **Round 4 ran on the phone (16 Dec, 04:09).** Fixes asked: home-editor preview cut off (now a whole
    phone screen shrunk to fit, drag to scroll, Bigger/Smaller); "why chat setup error" — the screen
    said "Failed to get document because the client is offline" (Firebase's message when the
    Firestore database was never created): `ChatRepo.check()` now asks Firestore's REST address and
    explains in steps (create database / API off / wrong key / rules / VPN), Open Firebase goes to
    `console.firebase.google.com/project/<id>/firestore` in a Chrome tab; speed test needle covered the
    number (now a knob + short pointer on the ring, number in the middle) and the number changed too
    fast (now averaged over 2.5 s, animated, update every 0.7 s by default, choice 0.3/0.7/1/2 s
    `c.net.tick`). Home sections default is now `Prefs.HOME_DEFAULT`
    (pinned, chips, tiles, quick, services, tools, recent); the old default is moved over once.

## Part 5 — Current features in detail (state at 16 Dec 2026)

**Settings → Customizations** (`ui/settings/Customizations.kt`, page `Page.CUSTOMS`):
- Themes (132) · Bottom bar studio · App icon · Background · Home page · Every tab ·
  Links & folders · Text, motion & opening · Reset all customizations.

**Bottom bar studio** (`ui/nav/BottomBars.kt`, page `Page.NAVBAR`):
- Recipe `BarConfig(shape, basket, pill, icons, frame, labels, color, size)`; saved under
  prefs keys `c.bar.*`; user-named bars in `c.bar.saved` (lines `name=recipe`).
- 13 shapes: split, floating, island, capsule, squircle, docked, sheet, tray, classic, notch,
  curve (hill), segmented, minimal.
- 17 baskets: logo, label, plain, corner, tilted, glow, circle, ring, raised, orange, accent,
  squircle, mono, neon, outline (dashed), mini, plus.
- 15 selected-tab pills: pill, capsule, bubble, gradient, outline, shadow, blob, square, ring,
  glow, dot, underline, topline, lift, tint.
- 5 icon sets (rounded, outlined, filled, sharp, two-tone; one file each `TabIcons*.kt`),
  5 icon frames (plain, colourful, soft circles, soft squares, colour discs),
  3 name modes (all / selected / none), 11 colours (glass, theme, white, tinted, pastel,
  outlined, accent, gradient, dark, black, neon), 3 basket sizes.
- **58 ready-made presets** + "Save as my bar" + "Surprise me" + tab picker (2–6 tabs, ordered).
- Screens pad their bottom with `barSpace(cfg)`.

**App icon** (`ui/settings/AppIconScreen.kt`, page `Page.ICONS`):
- 41 `<activity-alias>` entries in the manifest (the launcher entry lives on the aliases, not on
  MainActivity). Exactly one is enabled; default `.IconSystemCream`.
- Shapes: system (phone's own mask), circle, rounded, soft (extra round), teardrop, leaf, pebble,
  square, none (borderless). Colours: cream, white, teal, night, sunset.
- Resources (generated): `drawable/icbg_<color>.xml`, `drawable/ics_<shape>_<color>.xml`
  (vector shape with gradient), `drawable/icfg_<shape>_<color>.xml` (shape + logo layer-list),
  `mipmap-anydpi-v26/ic_lb_*.xml` (adaptive, transparent background) and `mipmap-anydpi/ic_lb_*.xml`
  (layer-list fallback for Android 7). Logo layers: `ic_launcher_foreground.png`,
  `ic_launcher_logo.png` (for shapes), `ic_launcher_logo_big.png` (no border),
  `ic_launcher_monochrome.png` — all with the **basket body centred**.
- Switching uses `PackageManager.setComponentEnabledSetting(..., DONT_KILL_APP)`; launchers can take
  a few seconds and some remove the home-screen shortcut.

**Every tab** (`ui/common/TabLooks.kt` + `TabsCustomScreen`, page `Page.TABS`):
- Per tab (home, vault/Links, files, apps, tools, office, media, bins, tags, settings) under
  `c.tab.<tab>.<prop>`: `title`, `subtitle`, `header` (default, large, compact, centered, banner,
  logo, underline, hidden), `bg` (theme, plain, mist, paper, sunrise, ocean, forest, lavender, night,
  aurora), `accent` (theme or one of 12 palettes), `card` (theme, glass, solid, outline, tinted),
  `corners` (theme, sharp, round, soft). "Use on all tabs" and "Reset" buttons.
- `TabFrame(prefs, tab)` wraps each tab in `MainActivity`; screens draw their title with
  `TabTitle(...)`. The Links tab keeps its own search header (`HomeHeader`, `prefs.headerStyle`).

**Full backup & restore** (`backup/FullBackup.kt`, `backup/BackupManager.kt`, `backup/BackupWorker.kt`,
`ui/account/BackupScreen.kt`, page `Page.BACKUP`):
- One zip `LinkBin-backup-<date>.zip`: `db/datashelf.db` (Room DB after a WAL checkpoint), `files/files/**`
  (every stored file incl. APK backups), `files/wallpaper.jpg`, `prefs.json` (every SharedPreferences
  entry with its type: theme, bar, icon, tab looks, lock, last tab `c.state.tab`), `linkbin-backup.json`
  (manifest: date, device, counts, old filesDir).
- Restore = unpack into `files/restore_staging` (zip-slip checked) → app restarts → `DataShelfApp.onCreate`
  calls `FullBackup.applyPending` BEFORE Room opens: today's data is moved to `files/restore_old`, the
  backup is moved in, prefs written with commit(); on any error everything is put back and
  `c.restore.error` is shown. After restore: file paths are re-pointed if the backup came from another
  phone (`repo.fixFilePaths`), the app icon alias is re-applied, the app opens on the saved tab, and a
  dialog offers to reinstall apps from the restored APK backups.
- Places: phone (`Android/data/app.blacklabs.linkbin/files/backups`, newest N kept), a backup file
  anywhere (SAF), Google Drive appDataFolder (resumable upload, newest N kept, list + pick + delete).
  Older links-only `.json` backups still restore (Merge/Replace).
- Automatic: WorkManager (`work-runtime-ktx 2.9.1`) checks hourly; prefs `c.backup.localEvery` /
  `c.backup.driveEvery` in hours (0 off, 6, 12, 24, 72, 168, 720), `c.backup.keepLocal` / `keepDrive`,
  `c.backup.driveWifiOnly`. Drive in the background uses a silent token (works after the user allowed
  Drive once); problems are shown from `c.backup.driveNote`.
- "Erase everything" (type ERASE) deletes all links, folders and files; settings stay.

**Multi-select** (`ui/common/Selection.kt`): `DragSelector` + `Modifier.dragToSelect` (long-press detected in
the Initial pointer pass, then drag selects a range, auto-scroll near edges), `SelectionBar` (count,
select all/none, actions, menu), `SelectTick`, `selectedFrame`. Used in Links (`vm.selected`), Files
(keys `d<id>`/`f<id>`), Bins (folder ids, all 3 views) and Media. Bulk VM functions: `shareFiles`,
`deleteFiles`, `moveFiles`, `exportFilesToTree`, `moveFolders`, `deleteFolders(deep)`, `shareFolderLinks`.

**Home page** (`HomePageScreen`, page `Page.HOMEPAGE`): show/hide and **reorder** sections
(`prefs.homeSections` order is used by `HomeScreen`), tile style, recent count, header style.

**16 Dec additions (round 2):**
- Bottom bar (`ui/nav/BottomBars.kt`): `BarConfig` gained `iconSize` (9th field of the recipe string);
  18 shapes (new: wide, compact, sharp, dockline, bubbleisland), 26 baskets (new: light, line, halo,
  sticker, glassdisc, duo, pillbtn, shadowbox, bottomplus), 22 pills (new: frame, cornerdot, glowline,
  chip, scale, softsquare, double), 7 icon frames (+ring, chips), 19 colours (+frost, sunset, ocean,
  forest, candy, midnight, sand, clear), 5 basket sizes (xs–xl), 3 icon sizes. Presets: 78 hand-made
  + 90 generated = ~168. Basket images: `basket_empty.png` (light bars), `basket_light.png` (light
  wires for dark bars), `basket_line.png` (one-colour line art, tinted; label translucent, text cut out).
- App icon (`ui/settings/AppIconScreen.kt`): 18 shapes × 17 colours = 274 `<activity-alias>`
  (`.Icon<Shape><Colour>`, `.IconNone`, `.IconNoneLight`), generated by a script (shape paths for
  squircle/hexagon/octagon/shield/flower/clover/pill/arch). Dark colours (night, berry, purple, ocean,
  forest, graphite, black) use `ic_launcher_logo_light.png` / `ic_launcher_foreground_light.png`.
  `AppIcons.apply` only touches components whose state must change. Preview draws the real vector.
- Themes (`ui/theme/ThemeEngine.kt`): `ThemeFamily` (56 types, `group` = gallery tab, `style` =
  LookStyle render path) × 62 `Palettes` = 3,472 themes; id `<family>_<palette>` (old ids still
  valid); built on demand and cached. `ThemeSpec.family`. Gallery tabs = `ThemeGroups` (12).
  `ThemeAuto.kt`: keys `c.theme.auto.every` (minutes / "open"), `.scope`, `.order`, `.last`;
  ticked every 30 s in `Shell` and on open.
- Fonts: `AppFonts` in `Theme.kt` (16 choices + own .ttf at files/fonts/custom.ttf), keys
  `c.font.family`, `c.font.version`; `LocalFontKey`. Popups: `ui/common/Popups.kt` — app-wide
  `AlertDialog` wrapper (every screen imports `com.blacklabs.datashelf.ui.common.AlertDialog`),
  15 styles, key `c.popup.style`, `LocalPopupStyle`, `PopupPreview`.
- Customizations hub regrouped: Colours & style / Navigation / Icon & home screen / Lists & text /
  Apps & services; pages `Page.FONTS`, `Page.POPUPS`, `Page.SERVICES`.
- Account page (`ui/account/AccountPage.kt`): profile card with stats, display name and photo
  (`c.profile.name`, files/profile/photo.jpg), data, security, looks, apps & web, share LinkBin APK,
  feedback, about, sign out.
- Services (`services/Services.kt`, `ui/web/ServicesScreen.kt`): catalog of ~70 services in 7 groups
  (incl. AI chat, Islamic reels pages, news, work & money); saved in `c.services.items` (JSON) and
  `c.services.folders`; open in app / inside / phone browser; desktop flag.
- Browser (`ui/web/WebScreen.kt`, `vm.web`/`vm.openWeb`): WebView, desktop/mobile UA, uploads,
  downloads to Downloads/LinkBin, full-screen video, share, save link, add to home screen.
- Home-screen shortcuts (`services/HomeShortcuts.kt`): action `com.blacklabs.datashelf.OPEN`, extra
  `target` = page:X / tab:X / web:url / service:id / action:add|upload|editPhoto…; `vm.openTarget`,
  `vm.pinAsk` dialog in `Shell`; long-press rows in Customizations, Tools, Account, Services.
- Widgets (`widgets/Widgets.kt`): `QuickWidget` (add link, save copied, files, browser, services),
  `SearchWidget`; layouts `widget_quick.xml`, `widget_search.xml`.
- Ringtones (`media/Ringtones.kt`): music player bell button → phone ringtone / notification /
  alarm / sound for an installed messaging app (saves into Ringtones/Notifications/Alarms/LinkBin).
- Zip: `vm.extractZip` (into a new bin, sub-folders → sub-bins), `vm.compressFiles`; `ArchiveView`
  in `Viewers.kt`; Files selection menu "Compress…/Unpack…".
- Move/copy: `DragPayload`, `Clip`, `DropAsk` in `VaultViewModel.kt`; `vm.cutOrCopy`, `vm.paste`,
  `vm.transfer(items, target, copy)`, `vm.askDrop`; repository `copyLinks` (copies get
  `normalizedUrl + "#lbcopy=<n>"` because links are unique by address), `copyFile`,
  `copyFolderDeep`. UI helpers `ui/common/DragDrop.kt` (`DropZone`, `dropTarget`, `dropHighlight`,
  `DragHandle`, `DragGhost`, `PasteBar`, `DropUpBar`, `ROOT_TARGET`).

**16 Dec additions (round 3):**
- Chat (`chat/ChatRepo.kt`, `chat/ChatWorker.kt`, `ui/chat/ChatsScreen.kt`, page `Page.CHATS`,
  `vm.openChat`): Firestore only (free Spark plan). `users/{uid}` (name, emailLower, photo, `code` =
  7-letter friend code from `ChatRepo.codeFor`), `chats/{id}` (members, names, photos, group, title,
  lastText/lastFrom/lastAt, `read.<uid>`), `chats/{id}/messages/{mid}` (kind text/link/image/file/
  folder, `at` ms), files split into `parts/{00000…}` Blobs of 700 KB (max 15 MB; photos shrunk to
  ~2200 px JPEG). Direct chat id = sorted uids joined by "_". No composite indexes needed (chat list
  sorted on the phone). Alerts: `ChatWorker` every ~15 min (pref `c.chat.notify`), notification
  opens `chat:<id>`. 12 chat themes (`c.chat.theme`, per chat `c.chat.theme.<id>`). Share links or a
  whole folder of links; receiver can save all as a bin (`vm.saveLinks`), files go to the
  "Chat downloads" bin (`vm.saveChatFile`). **Firestore rules** are in `ChatRepo.RULES` and
  `firestore.rules` (Chat ⋮ → Copy Firestore rules); the user must turn on Firestore Database and
  paste them. Public web links need Firebase Hosting (not done).
- Cleaner & hibernator (`cleaner/AutoService.kt` accessibility service "LinkBin Cleaner",
  `ui/hub/CleanerScreen.kt`, page `Page.CLEANER`): opens each app's App info, taps Force stop → OK
  (hibernate) or Storage → Clear cache, behind a full-screen LinkBin overlay
  (TYPE_ACCESSIBILITY_OVERLAY) with Cancel; result shown when LinkBin comes back. Saved list
  `c.cleaner.list`; shortcut `action:hibernate`. Cache sizes need Usage access (Android 8+).
  Android 13+ sideloaded apps: "Allow restricted settings" first.
- Archives (`archive/Archives.kt`): commons-compress 1.21 + xz 1.9 + junrar 7.5.5 — ZIP/JAR/APK,
  7z, RAR (RAR4; RAR5 shows a clear message), TAR, TAR.GZ/BZ2/XZ, GZ, BZ2, XZ, LZMA, AR, ARJ, CPIO…;
  make ZIP, 7z, TAR.GZ. Uses RandomAccessFile channels (no java.nio.file) so it works on Android 7.
- Browser (`ui/web/WebAddons.kt`): ad/tracker blocker (`c.web.adblock`, default on), dark pages
  (`c.web.dark`), pop-ups, text size (`c.web.zoom`), find in page, translate, user scripts
  (`c.web.scripts`, install by opening any `.user.js`, e.g. Greasy Fork). Google sign-in pages →
  dialog → Chrome Custom Tab; services get open mode "tab"; Google services without their app open
  in a Chrome tab automatically.

### Round 4 additions (16 Dec 2026, 03:05–03:30)
- Glitch fixes: Services page and "Add services" now solid full pages (no transparency); dark bottom
  bars use `basket_white.png` (white wires, orange LinkBin) or `basket_light.png` — no colour tint.
- Chat: New chat/group buttons always show when signed in (`ChatRepo.localMe`); setup check card
  (`ChatRepo.check()`: timeout / rules / database missing); chat settings: name, default theme,
  bubble shape (`c.chat.bubble`), text size (`c.chat.text`), Enter sends, seen ticks, unblock all,
  copy rules; room menu: clear on this phone, members, block.
- Cleaner overlay: `cleaner/CleanerView.kt` — animated gradient, bubbles, glowing progress ring,
  bouncing current app icon, count, Cancel.
- Widgets: 5 now — Quick, Search (bigger logo `ic_widget_logo`), Tools 4×2 (`ToolsWidget`), AI
  (`AiWidget`: Gemini, ChatGPT, Claude, YouTube, Chat), Basket (`BasketWidget`).
- Customizations: Settings page has ONE "Customizations" row; new "Settings page" style (cards,
  pills, grouped, tiles, compact, glass, outline, plain; icon shapes) `c.settings.style/icons`.
- Home editor (`HomePageScreen`, Page.HOMEEDIT/HOMEPAGE): live scaled preview of the real home page,
  sections order, pinned shortcuts (`ui/home/HomePins.kt`, `c.home.pins`, per row, shape, labels,
  colours, picker with features/services/bins/links), category tiles (`HomeTiles`, `c.home.tiles`,
  per row, height, style), greeting text, header, background.
- Home tiles: **"My files"** wide tile (`AllFilesTile` in HomeParts) holds PDF, Word, Excel, photos,
  videos and music with counts; default tiles `HomeTiles.DEFAULT` =
  files, links, speed, passwords, explorer, cleaner, chat (old default is migrated).
- Notifications: `notify/Inbox.kt` (own prefs "linkbin_inbox") + `ui/home/InboxScreen.kt`
  (Page.INBOX, colourful by type, filters, unread dots); backups, chat, cleaner, archives, speed
  tests and autofill saves add entries; system notifications use `ic_stat_basket` + logo + colour.
- Archives: `ui/viewer/ArchiveBrowser.kt` — ZArchiver-style folders, breadcrumbs, search, list/grid,
  sort, select, open one file, unpack all/selected, unpack to any phone folder (`vm.extractToTree`).
- File explorer (`explorer/FileOps.kt`, `ui/explorer/ExplorerScreen.kt`, Page.FILEMANAGER): Basic
  (storage cards, categories by MediaStore, quick folders, bookmarks) and Advanced (tabs, breadcrumbs,
  hidden files, sort, list/grid, search, multi-select copy/cut/paste/delete/rename/compress/unpack/
  share/details+MD5, new folder/file, bookmark, add folder to home screen `fx:<path>`). Needs
  MANAGE_EXTERNAL_STORAGE (Android 11+) or storage permission (7–10).
- Passwords & 2FA (`vaultpass/PassVault.kt`, `ui/vaultpass/PasswordsScreen.kt`, Page.PASSWORDS):
  AES-256-GCM with an Android Keystore key (`filesDir/vault/vault.bin`), fingerprint/screen-lock
  unlock, folders, favourites, notes, generator, strength, security check (weak/reused/old), CSV
  import (Google Passwords, Chrome, Samsung Pass, Bitwarden, 1Password, LastPass, Firefox), CSV
  export, TOTP codes (RFC 6238, QR scan via zxing-android-embedded 4.3.0, otpauth links), clipboard
  wiped after 30 s. **Backup password**: a PBKDF2-locked copy `filesDir/vault-transfer.lbv` goes into
  every full backup (KEEP list) so the vault opens on a new phone (⋮ → Open vault from last restore).
  Autofill service `vaultpass/LinkBinAutofill.kt` (+ `AutofillAuthActivity`, `xml/autofill_service`)
  fills apps and websites after fingerprint and offers to save new logins (Android 8+).
- Speed test & network (`net/NetTools.kt`, `ui/hub/NetworkScreen.kt`, Page.NETWORK): Default mode
  (best of 6 servers by ping, 40 MB down / 15 MB up, 4 connections), Custom mode (any of 13 servers —
  Cloudflare, Hetzner SG/DE/FI/US, OVH, Leaseweb NL/SG/US, Tele2, ThinkBroadband — or your own URL;
  download 5 MB–1 GB, upload 1–100 MB, 1–8 connections, 5–60 s, ping tries, units Mbps/MB/s/Kbps),
  Compare servers mode; animated gauge, live graph, ping/jitter/loss/data used, "good enough for",
  history (`c.net.history`). Network tab: connection, public IP/country (Cloudflare trace), Wi-Fi
  (name, dBm, link speed, band/channel, Wi-Fi standard, BSSID, IP), mobile (operator, 4G/5G, dBm,
  bars). Signal tab: live Wi-Fi and mobile meters with 60 s graphs, nearby Wi-Fi scan + best channel.
  Tools tab: live whole-phone speed meter, ping (system ping or TCP), DNS lookup, network modes
  (hidden Phone info menu to force 4G/5G/3G, preferred network type, internet panel, data usage,
  hotspot, airplane, VPN, private DNS). New permissions: Wi-Fi state, location (Wi-Fi name/scan),
  phone state (4G/5G type) — asked only when used.
- Browser: tabs (`WebTabs`, saved in `c.web.tabs`, tab switcher grid, new tab, close all), long-press
  a link → open in new tab / save / copy / share, browser bar colour `c.web.bar`
  (theme/dark/light/accent/glass).
- "Add to home screen" on single links (`link:<id>`), bins (`bin:<id>`), files (`file:<id>`) and
  explorer folders (`fx:<path>`); all handled in `vm.openTarget`.

## Part 6 — Code map

- `MainActivity.kt` — single activity; intents (add link, open/share files, APKs); `Root`
  (theme, splash, crash report, lock/auth/shell); `Shell` (tabs in `TabFrame`, bottom bar, overlays,
  pages, add sheet).
- `VaultViewModel.kt` — all UI state: `Tab` enum, `Page` enum (AUTH, ACCOUNT, BACKUP, THEME, ABOUT,
  NAVBAR, LOOKS, CHROME, CUSTOMIZE, CUSTOMS, ICONS, TABS, HOMEPAGE, FONTS, POPUPS, SERVICES, CLEANER, CHATS, INBOX,
  FILEMANAGER, PASSWORDS, HOMEEDIT, NETWORK), `Overlay` (Editor, Reader,
  Viewer, ImageEdit, VideoEdit), file/link actions, office creation, imports.
- `DataShelfApp.kt` — Room DB + migrations, Coil with video frames, crash-report handler.
- `data/` — `Prefs` (settings + `custom(key, default)` store), Room entities/DAOs, `Repository`,
  `ImportExport` (backups, Chrome bookmarks), metadata fetcher.
- `apps/AppTools.kt` — app scanner, icons, APK backup, `InstallQueue` + `InstallReceiver`.
- `office/` — `Workbook`/`Xlsx`/`Csv`, `Formula`, `Docx`, `DocSpans`, `OfficePdf`.
- `media/ImageOps.kt` — photo filters and edits.
- `ui/splash/SplashScreen.kt` — the animated opening (image coordinates in a 756×1640 space).
- `ui/theme/` — `ThemeEngine` (ThemeFamilies × Palettes, `LocalLook`), `ThemeAuto`, `Theme` (`LinkBinTheme`,
  `ThemeProvider`), `Wallpapers` (`ThemeBackground`).
- `ui/nav/` — bottom bar studio engine + icon sets.
- `ui/common/` — `Brand` (logo title, avatar, plus badge), `TabLooks`, `SoftShadow`, `ItemLook`,
  `FolderIcons`, `Markup`, `Common`.
- `ui/home/` — `HomeScreen`, `HomeParts` (GlassCard, tiles, chips, quick create, tools strip).
- `ui/settings/` — `SettingsScreen`, `Appearance` (theme gallery, looks, text & motion, Chrome
  import, shared `SettingsPage`/`Group`/`Choices`/`Toggle`), `Customizations`, `AppIconScreen`.
- `ui/office/` (SheetEditor, DocEditor, PdfViewer), `ui/media/` (ImageEditor, Players,
  VideoEditor), `ui/viewer/Viewers.kt`, `ui/apps/AppsScreen.kt`, `ui/hub/Hubs.kt` (Tools, Office,
  Media tabs), `ui/files`, `ui/vault` (links), `ui/collections` (bins), `ui/tags`, `ui/account`
  (login, account, backup, about, wallpaper), `ui/lock`, `ui/reader`, `ui/save` (share target).
- Images (binary, only inside LinkBin.zip): `res/drawable-nodpi/` splash pieces `splash_base.jpg`,
  `spl_*.png`, `basket_empty.png`, `login_hero.jpg`, `linkbin_logo.png`, launcher logo PNGs;
  `assets/icons/` folder icons.

## Part 7 — Status and next steps

- Round 3 built and ran on the user's phone (their 03:05 screenshots). The last zip (16 Dec 2026,
  round 4) adds everything in "Round 4 additions" above. **Round 4 has not been through CI yet** —
  the next message may be build errors. New library this round: com.journeyapps:zxing-android-embedded
  4.3.0. New manifest entries: autofill service + auth activity, Wi-Fi/location/phone permissions,
  MANAGE_EXTERNAL_STORAGE, camera (optional), requestLegacyExternalStorage.
- Still to do (honest list): CapCut-level video editor upgrade (multi-track timeline, transitions,
  music, text animation), pro photo editor upgrade (layers, curves, healing), app-wide icon packs,
  public share links (Firebase Hosting), Wi-Fi phone-to-phone transfer ("share by IP"), chat icon
  customisation + typing indicator + instant alerts (instant needs Blaze/Cloud Functions), dedicated
  Islamic reels and YouTube sections, RAR5 unpacking, PPTX/ePub viewers.
- Google Drive backup needs the user's Google Cloud setup: Drive API on, `drive.appdata` scope on the
  consent screen, Android OAuth client for `app.blacklabs.linkbin` with the signing SHA-1.
- Known honest limits to repeat if asked: per-app install tap (no root/Shizuku); Chrome Android
  can't export bookmarks; the launcher may drop the home-screen shortcut when the icon changes;
  Android 12+ always shows a system splash for a moment (now an empty cream page).
- Working style the user expects: apply every request fully, don't silently change things the user
  designed (they once asked "why did you change the basket without asking"), give options when they
  ask for choices, keep LinkBin.zip compatible with their workflow, version 0.1.
