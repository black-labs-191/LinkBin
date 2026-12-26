package com.blacklabs.linkbin.ui.web

import androidx.compose.material.icons.rounded.Link
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Tab
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Shield
import com.blacklabs.linkbin.ui.hub.ToolAvatar
import com.blacklabs.linkbin.ui.hub.ToolEmpty
import com.blacklabs.linkbin.ui.hub.ToolGradientButton
import com.blacklabs.linkbin.ui.hub.ToolHero
import com.blacklabs.linkbin.ui.hub.ToolIconTile
import com.blacklabs.linkbin.ui.hub.ToolNavy
import com.blacklabs.linkbin.ui.hub.ToolSearch
import com.blacklabs.linkbin.ui.hub.ToolSection
import com.blacklabs.linkbin.ui.hub.toolColorFor
import android.annotation.SuppressLint
import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Environment
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.URLUtil
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.AddToHomeScreen
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items as lazyItems
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Wifi
import com.blacklabs.linkbin.ui.common.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import kotlinx.coroutines.launch
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.blacklabs.linkbin.VaultViewModel
import com.blacklabs.linkbin.services.HomeShortcuts

/** What LinkBin's browser should open: a web address and whether to ask for the desktop site. */
data class WebRequest(val url: String, val desktop: Boolean = false, val title: String = "")

private const val DESKTOP_UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"

/** Turns typed text into an address, or a Google search. */
fun toUrl(text: String): String {
    val t = text.trim()
    if (t.isEmpty()) return "https://www.google.com"
    if (t.startsWith("http://") || t.startsWith("https://")) return t
    if (!t.contains(' ') && t.contains('.')) return "https://$t"
    return "https://www.google.com/search?q=" + Uri.encode(t)
}

/** Host of [url] without "www.", or the raw text when it does not parse. */
fun hostOf(url: String): String =
    try { Uri.parse(url).host?.removePrefix("www.")?.ifBlank { null } ?: url } catch (_: Exception) { url }

/** Omnibox display form: host + path, no scheme or tracking query clutter. */
fun prettyUrl(url: String): String {
    val host = hostOf(url)
    if (host == url) return url
    val path = try { Uri.parse(url).path?.trimEnd('/') ?: "" } catch (_: Exception) { "" }
    return if (path.isBlank() || path == "/") host else host + path
}

/** Mobile user agent without the "wv" mark, so sites treat it like a normal phone browser. */
private fun mobileUa(base: String): String = base.replace("; wv", "").replace(Regex("Version/\\d+\\.\\d+ "), "")

/**
 * LinkBin's own browser: mobile and desktop sites, uploads, downloads, full-screen video,
 * share, save to LinkBin and add to home screen.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebScreen(vm: VaultViewModel, req: WebRequest, onClose: () -> Unit) {
    val ctx = LocalContext.current
    var desktop by remember(req.url) { mutableStateOf(req.desktop) }
    var address by remember(req.url) { mutableStateOf(req.url) }
    var editing by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf(req.title) }
    remember(req.url) { WebTabs.open(vm.prefs, req.url, req.title); WebHistory.load(vm.prefs); 0 }
    var showTabs by remember { mutableStateOf(false) }
    var tabsShownByBack by remember { mutableStateOf(false) }
    var showStart by remember { mutableStateOf(false) }
    var linkMenu by remember { mutableStateOf<String?>(null) }
    var progress by remember { mutableFloatStateOf(0f) }
    var canBack by remember { mutableStateOf(false) }
    var canForward by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var panel by remember { mutableStateOf<String?>(null) } // history | bookmarks | settings
    val savedLinks by vm.allLinks.collectAsStateWithLifecycle()
    val pageUrl = address
    val bookmarked = savedLinks.any { it.url.trimEnd('/') == pageUrl.trimEnd('/') }
    var fullView by remember { mutableStateOf<View?>(null) }
    var fullCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }
    var fileCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }
    val prefs = vm.prefs
    var addons by remember { mutableStateOf(false) }
    var finding by remember { mutableStateOf(false) }
    var findText by remember { mutableStateOf("") }
    var googleAsk by remember { mutableStateOf<String?>(null) }
    var installAsk by remember { mutableStateOf<UserScript?>(null) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    fun applyAddons(view: WebView, url: String?) {
        val u = url ?: return
        val css = StringBuilder()
        if (prefs.custom("web.dark", "") == "1") css.append(WebAddons.DARK_CSS)
        if (prefs.custom("web.adblock", "1") == "1") css.append(WebAddons.CLEAN_CSS)
        view.evaluateJavascript(if (css.isEmpty()) WebAddons.REMOVE_CSS else WebAddons.injectCss(css.toString()), null)
        WebAddons.scripts(prefs).filter { it.on && it.matches(u) }.forEach { sc ->
            view.evaluateJavascript("(function(){try{" + sc.code + "\n}catch(e){console.log('LinkBin script: '+e)}})();", null)
        }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        fileCallback?.onReceiveValue(uris.toTypedArray()); fileCallback = null
    }
    val web = remember {
        WebView(ctx).apply {
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.databaseEnabled = true
            settings.loadWithOverviewMode = true
            settings.useWideViewPort = true
            settings.builtInZoomControls = true
            settings.displayZoomControls = false
            settings.setSupportMultipleWindows(false)
            settings.mediaPlaybackRequiresUserGesture = false
            settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            settings.userAgentString = mobileUa(settings.userAgentString)
            settings.loadsImagesAutomatically = prefs.custom("web.images", "1") == "1"
            settings.textZoom = prefs.custom("web.zoom", "100").toIntOrNull() ?: 100
            settings.javaScriptCanOpenWindowsAutomatically = prefs.custom("web.popups", "") == "1"
            CookieManager.getInstance().setAcceptCookie(true)
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
        }
    }
    val mobileUaString = remember { web.settings.userAgentString }
    DisposableEffect(web) {
        web.setOnLongClickListener {
            val h = web.hitTestResult
            if (h.type == WebView.HitTestResult.SRC_ANCHOR_TYPE || h.type == WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE) { linkMenu = h.extra; true } else false
        }
        onDispose { web.setOnLongClickListener(null) }
    }
    androidx.compose.runtime.LaunchedEffect(title, canBack, canForward, progress >= 1f) {
        if (!editing) web.url?.takeIf { it.startsWith("http") }?.let { WebTabs.update(vm.prefs, it, title) }
    }
    fun switchTab(i: Int) {
        WebTabs.current = i; WebTabs.save(vm.prefs); showTabs = false; tabsShownByBack = false
        showStart = false
        WebTabs.list.getOrNull(i)?.let { t -> title = t.title; address = t.url; web.loadUrl(t.url) }
    }
    fun newTab(url: String = "https://www.google.com") {
        WebTabs.list.add(WebTabs.T(url, "")); switchTab(WebTabs.list.lastIndex)
    }
    val barStyle = prefs.custom("web.bar", "theme")
    val look = com.blacklabs.linkbin.ui.theme.LocalLook.current
    val barBg = when (barStyle) {
        "dark" -> Color(0xFF17181C); "light" -> Color.White; "accent" -> look.accent; "glass" -> MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.75f)
        else -> MaterialTheme.colorScheme.surfaceContainer
    }
    val barInk = when (barStyle) { "dark", "accent" -> Color.White; "light" -> Color(0xFF17181C); else -> MaterialTheme.colorScheme.onSurface }

    fun applyMode(reload: Boolean) {
        web.settings.userAgentString = if (desktop) DESKTOP_UA else mobileUaString
        web.settings.useWideViewPort = true
        web.settings.loadWithOverviewMode = true
        if (reload) web.reload()
    }

    DisposableEffect(web) {
        web.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val u = request.url
                val scheme = u.scheme ?: return false
                val str = u.toString()
                if (WebAddons.isGoogleSignIn(str)) {
                    // Google blocks sign-in inside app browsers: continue in a secure Chrome tab
                    googleAsk = view.url?.takeIf { it.isNotBlank() && !WebAddons.isGoogleSignIn(it) } ?: req.url
                    return true
                }
                if ((scheme == "http" || scheme == "https") && str.substringBefore('?').endsWith(".user.js")) {
                    scope.launch {
                        val code = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                            try { java.net.URL(str).readText() } catch (e: Exception) { null }
                        }
                        if (code != null) installAsk = WebAddons.parseUserScript(code, str.substringAfterLast('/'))
                        else vm.say("Could not download the script")
                    }
                    return true
                }
                if (scheme == "http" || scheme == "https") return false
                // intent:, market:, whatsapp:, mailto:, tel: … go to the phone's apps
                return try {
                    val i = if (scheme == "intent") Intent.parseUri(u.toString(), Intent.URI_INTENT_SCHEME) else Intent(Intent.ACTION_VIEW, u)
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    ctx.startActivity(i); true
                } catch (e: Exception) {
                    if (scheme == "intent") {
                        val fallback = try { Intent.parseUri(u.toString(), Intent.URI_INTENT_SCHEME).getStringExtra("browser_fallback_url") } catch (_: Exception) { null }
                        if (fallback != null) view.loadUrl(fallback)
                    }
                    true
                }
            }
            override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
                progress = 0.08f; canBack = view.canGoBack(); canForward = view.canGoForward()
                if (!editing) address = url ?: address
            }
            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): android.webkit.WebResourceResponse? {
                if (prefs.custom("web.adblock", "1") == "1" && !request.isForMainFrame && WebAddons.isAd(request.url.toString()))
                    return android.webkit.WebResourceResponse("text/plain", "utf-8", java.io.ByteArrayInputStream(ByteArray(0)))
                return null
            }
            override fun onPageFinished(view: WebView, url: String?) {
                progress = 1f
                if (url != null && url.startsWith("http")) WebHistory.record(prefs, url, view.title ?: title)
                applyAddons(view, url)
                canBack = view.canGoBack(); canForward = view.canGoForward()
                if (!editing) address = url ?: address
                CookieManager.getInstance().flush()
            }
        }
        web.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView, newProgress: Int) { progress = newProgress / 100f }
            override fun onReceivedTitle(view: WebView, t: String?) { title = t ?: ""; view.url?.takeIf { it.startsWith("http") }?.let { WebHistory.retitle(prefs, it, title) } }
            override fun onShowCustomView(view: View, callback: WebChromeClient.CustomViewCallback) { fullView = view; fullCallback = callback }
            override fun onHideCustomView() { fullView = null; fullCallback = null }
            override fun onShowFileChooser(webView: WebView, filePathCallback: ValueCallback<Array<Uri>>, fileChooserParams: WebChromeClient.FileChooserParams): Boolean {
                fileCallback?.onReceiveValue(null)
                fileCallback = filePathCallback
                val type = fileChooserParams.acceptTypes?.firstOrNull { it.isNotBlank() } ?: "*/*"
                return try { picker.launch(if (type.contains('/')) type else "*/*"); true } catch (e: Exception) { fileCallback = null; false }
            }
        }
        web.setDownloadListener { url, userAgent, contentDisposition, mimeType, _ ->
            try {
                val name = URLUtil.guessFileName(url, contentDisposition, mimeType)
                val r = DownloadManager.Request(Uri.parse(url))
                    .setAllowedOverMetered(prefs.custom("web.unmetered", "") != "1")
                    .setMimeType(mimeType)
                    .addRequestHeader("User-Agent", userAgent)
                    .addRequestHeader("Cookie", CookieManager.getInstance().getCookie(url) ?: "")
                    .setTitle(name)
                    .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                    .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "LinkBin/$name")
                (ctx.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager).enqueue(r)
                vm.say("Downloading $name to Downloads/LinkBin")
            } catch (e: Exception) {
                vm.say("Could not download this file")
            }
        }
        applyMode(false)
        web.loadUrl(req.url)
        onDispose {
            fileCallback?.onReceiveValue(null)
            web.stopLoading()
            (web.parent as? ViewGroup)?.removeView(web)
            web.destroy()
        }
    }

    // One level per Back: fullscreen, find bar, address editing, start page,
    // web history, tabs overview (once history runs out), then close.
    com.blacklabs.linkbin.InnerBackHandler {
        when (com.blacklabs.linkbin.ui.nav.webBackAction(
            fullscreen = fullView != null, finding = finding, editing = editing,
            startShown = showStart, canGoBack = web.canGoBack(),
            multipleTabs = WebTabs.list.size > 1, tabsAlreadyShownForThisRoot = tabsShownByBack
        )) {
            com.blacklabs.linkbin.ui.nav.WebBackAction.EXIT_FULLSCREEN -> { fullCallback?.onCustomViewHidden(); fullView = null }
            com.blacklabs.linkbin.ui.nav.WebBackAction.CLOSE_FIND -> { finding = false; findText = ""; web.clearMatches() }
            com.blacklabs.linkbin.ui.nav.WebBackAction.CANCEL_EDITING -> editing = false
            com.blacklabs.linkbin.ui.nav.WebBackAction.CLOSE_START -> showStart = false
            com.blacklabs.linkbin.ui.nav.WebBackAction.HISTORY_BACK -> web.goBack()
            com.blacklabs.linkbin.ui.nav.WebBackAction.SHOW_TABS -> { tabsShownByBack = true; showTabs = true }
            com.blacklabs.linkbin.ui.nav.WebBackAction.CLOSE -> onClose()
        }
    }


    // ---- Shared browser actions (menu sheet, quick row and panels all call these) ----
    fun actDownloads() {
        runCatching { ctx.startActivity(Intent(DownloadManager.ACTION_VIEW_DOWNLOADS)) }
            .onFailure { vm.say("Open Downloads in File explorer") }
    }
    fun actShare() {
        runCatching {
            ctx.startActivity(Intent.createChooser(
                Intent(Intent.ACTION_SEND).setType("text/plain")
                    .putExtra(Intent.EXTRA_SUBJECT, title).putExtra(Intent.EXTRA_TEXT, web.url ?: address), "Share"))
        }.onFailure { vm.say("No app available to share with") }
    }
    fun actCopyClean() {
        val page = web.url ?: address
        val clean = com.blacklabs.linkbin.ui.common.cleanWebLink(page)
        (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager)
            .setPrimaryClip(android.content.ClipData.newPlainText("Link", clean))
        vm.say(if (page == clean) "Link copied" else "Copied without tracking parameters")
    }
    fun actBookmark() {
        if (bookmarked) panel = "bookmarks" else vm.openEditor(null, web.url ?: address)
    }
    fun actShortcut() {
        val ok = HomeShortcuts.pin(ctx, "web:" + (web.url ?: address), title.ifBlank { hostOf(address) }, 0xFF12857A, web.favicon)
        vm.say(if (ok) "Shortcut sent to your home screen" else "Your launcher does not allow shortcuts")
    }
    fun actPrint() {
        val job = web.title?.take(80)?.ifBlank { null } ?: title.ifBlank { "LinkBin page" }
        runCatching {
            (ctx.getSystemService(Context.PRINT_SERVICE) as android.print.PrintManager)
                .print(job, web.createPrintDocumentAdapter(job), null)
        }.onFailure { vm.say("Printing is unavailable") }
    }
    fun actExternal() {
        runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(web.url ?: address))) }
            .onFailure { vm.say("No other browser on this phone") }
    }
    fun setImages(load: Boolean) {
        prefs.saveCustom("web.images", if (load) "1" else "0")
        web.settings.loadsImagesAutomatically = load
        web.reload()
    }
    fun setDesktop(on: Boolean) { desktop = on; applyMode(true) }

    /**
     * Premium grouped menu sheet (replaces the old plain square dropdown):
     * page header, quick-action discs, then titled sections in rounded cards.
     * Toggle rows stay open so their state is visible; every other row
     * dismisses first, then runs its real action.
     */
    @Composable
    fun BrowserMenuSheet() {
        val look2 = look
        data class Act(
            val icon: androidx.compose.ui.graphics.vector.ImageVector, val label: String,
            val detail: String, val color: Color, val checked: Boolean? = null,
            val keepOpen: Boolean = false, val run: () -> Unit
        )
        val loading = progress in 0.01f..0.99f
        val sections: List<Pair<String, List<Act>>> = listOf(
            "Browse" to listOf(
                Act(Icons.Rounded.Add, "New tab", "Open a fresh tab", Color(0xFF1E6BD6)) { newTab() },
                Act(Icons.Rounded.History, "History", "${WebHistory.list.size} page${if (WebHistory.list.size == 1) "" else "s"} visited", Color(0xFF8259DC)) { panel = "history" },
                Act(Icons.Rounded.Bookmarks, "Bookmarks", "${savedLinks.size} saved in LinkBin", Color(0xFFF2A60D)) { panel = "bookmarks" },
                Act(Icons.Rounded.Download, "Downloads", "Files saved to Downloads/LinkBin", Color(0xFF12857A)) { actDownloads() },
                Act(Icons.Rounded.Search, "Find in page", "Search the text on this page", Color(0xFF3D5AFE)) { finding = true }
            ),
            "This page" to listOf(
                Act(if (desktop) Icons.Rounded.Smartphone else Icons.Rounded.Computer,
                    "Desktop site", if (desktop) "On — showing the desktop layout" else "Off — showing the mobile layout",
                    Color(0xFF546E7A), checked = desktop, keepOpen = true) { setDesktop(!desktop) },
                Act(Icons.Rounded.Translate, "Translate page", "Read this page in English", Color(0xFF1E88E5)) {
                    web.loadUrl(WebAddons.translateUrl(web.url ?: address))
                },
                Act(Icons.Rounded.Print, "Print or save as PDF", "Send this page to a printer or PDF", Color(0xFF6D4C41)) { actPrint() },
                Act(Icons.Rounded.VisibilityOff, "Hide images", "Faster loading, less data",
                    Color(0xFF00897B), checked = !web.settings.loadsImagesAutomatically, keepOpen = true) {
                    setImages(!web.settings.loadsImagesAutomatically)
                },
                Act(Icons.Rounded.Wifi, "Unmetered downloads only", "Wait for Wi-Fi before downloading",
                    Color(0xFF3949AB), checked = prefs.custom("web.unmetered", "") == "1", keepOpen = true) {
                    prefs.saveCustom("web.unmetered", if (prefs.custom("web.unmetered", "") == "1") "0" else "1")
                }
            ),
            "Save & share" to listOf(
                Act(if (bookmarked) Icons.Rounded.Star else Icons.Rounded.BookmarkAdd,
                    if (bookmarked) "Bookmarked" else "Bookmark this page",
                    if (bookmarked) "Saved in LinkBin — tap to view bookmarks" else "Keep it in your LinkBin library",
                    Color(0xFFF2B705)) { actBookmark() },
                Act(Icons.Rounded.Share, "Share", "Send this link to another app", Color(0xFF12857A)) { actShare() },
                Act(Icons.Rounded.ContentCopy, "Copy clean link", "Without tracking parameters", Color(0xFF5E35B1)) { actCopyClean() },
                Act(Icons.Rounded.AddToHomeScreen, "Add shortcut", "Pin this page to your home screen", Color(0xFFD81B60)) { actShortcut() }
            ),
            "Open elsewhere" to listOf(
                Act(Icons.Rounded.Lock, "Open in Chrome tab", "For Google sign-in, in a secure tab", Color(0xFF2E9E5B)) {
                    if (!WebAddons.openChromeTab(ctx, web.url ?: address)) vm.say("Chrome is not available on this phone")
                },
                Act(Icons.Rounded.OpenInBrowser, "Open in phone browser", "Continue in your default browser", Color(0xFFF76B15)) { actExternal() }
            ),
            "Browser" to listOf(
                Act(Icons.Rounded.Extension, "Add-ons", "Ad blocker, dark pages, scripts…", Color(0xFF8259DC)) { addons = true },
                Act(Icons.Rounded.Palette, "Browser bar colour", "Now: ${barStyle.replaceFirstChar { it.uppercase() }} — tap to change",
                    Color(0xFFEC407A), keepOpen = true) {
                    val order = listOf("theme", "dark", "light", "accent", "glass")
                    val next = order[(order.indexOf(barStyle) + 1) % order.size]
                    prefs.saveCustom("web.bar", next); vm.say("Browser bar: " + next.replaceFirstChar { it.uppercase() })
                },
                Act(Icons.Rounded.Settings, "Browser settings", "Privacy, text size, site data…", Color(0xFF455A64)) { panel = "settings" }
            )
        )
        ModalBottomSheet(
            onDismissRequest = { menu = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            dragHandle = {
                Box(Modifier.padding(top = 10.dp, bottom = 2.dp).width(42.dp).height(5.dp)
                    .clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)))
            }
        ) {
            Column(Modifier.fillMaxWidth().heightIn(max = 680.dp).navigationBarsPadding()) {
                // Page header
                Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 12.dp, top = 8.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(46.dp).clip(RoundedCornerShape(15.dp))
                        .background(look2.accent.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
                        com.blacklabs.linkbin.ui.common.Favicon(
                            "https://www.google.com/s2/favicons?sz=64&domain=" + hostOf(address), hostOf(address), 28.dp)
                    }
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text(title.ifBlank { hostOf(address) }, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold,
                            maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(if (address.startsWith("https")) Icons.Rounded.Lock else Icons.Rounded.Language, null,
                                Modifier.size(12.dp),
                                tint = if (address.startsWith("https")) Color(0xFF2E9E5B) else Color(0xFFF76B15))
                            Text(" " + prettyUrl(address), fontSize = 12.sp, maxLines = 1,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                        }
                    }
                    Box(Modifier.size(36.dp).clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .clickable { menu = false }, contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Close, "Close menu", Modifier.size(18.dp))
                    }
                }
                // Quick actions
                Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween) {
                    @Composable
                    fun Quick(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.width(72.dp).clip(RoundedCornerShape(18.dp)).clickable(onClick = onClick)
                                .padding(vertical = 6.dp)) {
                            Box(Modifier.size(50.dp).clip(CircleShape)
                                .background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(look2.accent, look2.accent2))),
                                contentAlignment = Alignment.Center) {
                                Icon(icon, label, tint = Color.White, modifier = Modifier.size(23.dp))
                            }
                            Text(label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 5.dp))
                        }
                    }
                    Quick(Icons.Rounded.Add, "New tab") { menu = false; newTab() }
                    Quick(if (loading) Icons.Rounded.Close else Icons.Rounded.Refresh, if (loading) "Stop" else "Reload") {
                        menu = false; if (loading) web.stopLoading() else web.reload()
                    }
                    Quick(if (bookmarked) Icons.Rounded.Star else Icons.Rounded.BookmarkAdd,
                        if (bookmarked) "Saved" else "Bookmark") { menu = false; actBookmark() }
                    Quick(Icons.Rounded.Share, "Share") { menu = false; actShare() }
                }
                LazyColumn(
                    Modifier.fillMaxWidth().weight(1f, fill = false)
                        .padding(horizontal = 16.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    sections.forEach { (sectionTitle, acts) ->
                        item(key = "h-$sectionTitle") {
                            Text(sectionTitle.uppercase(), fontSize = 11.sp, fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.2.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = 6.dp, bottom = 6.dp))
                            Column(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainer)
                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f), RoundedCornerShape(22.dp))
                            ) {
                                acts.forEachIndexed { idx, act ->
                                    if (idx > 0) Box(Modifier.fillMaxWidth().padding(start = 64.dp).height(1.dp)
                                        .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)))
                                    Row(
                                        Modifier.fillMaxWidth()
                                            .clickable { if (!act.keepOpen) menu = false; act.run() }
                                            .padding(horizontal = 13.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(Modifier.size(38.dp).clip(CircleShape)
                                            .background(act.color.copy(alpha = 0.15f)), contentAlignment = Alignment.Center) {
                                            Icon(act.icon, null, Modifier.size(19.dp), tint = act.color)
                                        }
                                        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                                            Text(act.label, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                            Text(act.detail, fontSize = 12.sp, lineHeight = 15.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        if (act.checked != null) Switch(checked = act.checked, onCheckedChange = { act.run() })
                                        else Icon(Icons.Rounded.ChevronRight, null, Modifier.size(19.dp),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
            // Omnibox bar: same chrome surface as the bottom toolbar, one pill inside.
            Column(Modifier.fillMaxWidth().background(barBg)) {
                androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides barInk) {
                    Row(
                        Modifier.fillMaxWidth().padding(start = 2.dp, end = 6.dp, top = 7.dp, bottom = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onClose, modifier = Modifier.size(38.dp)) {
                            Icon(Icons.Rounded.Close, "Close browser", Modifier.size(20.dp))
                        }
                        TextField(
                            value = if (editing) address else prettyUrl(address),
                            onValueChange = { if (editing) address = it },
                            singleLine = true,
                            placeholder = { Text("Search or type an address", fontSize = 14.sp) },
                            leadingIcon = {
                                val secure = address.startsWith("https")
                                Row(
                                    Modifier.clip(RoundedCornerShape(50))
                                        .background(if (secure) Color(0xFF2E9E5B).copy(alpha = 0.16f) else Color(0xFFF76B15).copy(alpha = 0.16f))
                                        .padding(horizontal = 7.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        if (editing) Icons.Rounded.Search else if (secure) Icons.Rounded.Lock else Icons.Rounded.Language,
                                        if (secure) "Secure connection" else "Not secure",
                                        tint = if (secure) Color(0xFF2E9E5B) else Color(0xFFF76B15),
                                        modifier = Modifier.size(14.dp)
                                    )
                                    if (!editing) Text(if (secure) " Secure" else " Not secure", fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (secure) Color(0xFF2E9E5B) else Color(0xFFF76B15), maxLines = 1)
                                }
                            },
                            trailingIcon = {
                                when {
                                    editing && address.isNotEmpty() -> IconButton(onClick = { address = "" }) {
                                        Icon(Icons.Rounded.Close, "Clear address", Modifier.size(18.dp))
                                    }
                                    progress in 0.01f..0.99f -> IconButton(onClick = { web.stopLoading() }) {
                                        Icon(Icons.Rounded.Close, "Stop loading", Modifier.size(18.dp))
                                    }
                                    else -> IconButton(onClick = { web.reload() }) {
                                        Icon(Icons.Rounded.Refresh, "Reload", Modifier.size(18.dp))
                                    }
                                }
                            },
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 14.sp,
                                fontWeight = if (editing) FontWeight.Normal else FontWeight.SemiBold
                            ),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
                            keyboardActions = KeyboardActions(onGo = { editing = false; showStart = false; web.loadUrl(toUrl(address)) }),
                            colors = TextFieldDefaults.colors(
                                focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                cursorColor = look.accent
                            ),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).clip(RoundedCornerShape(24.dp))
                                .onFocusChanged { f -> editing = f.isFocused; if (f.isFocused) address = web.url ?: address }
                        )
                        Box(
                            Modifier.padding(start = 7.dp).size(36.dp).clip(RoundedCornerShape(11.dp))
                                .background(barInk.copy(alpha = 0.08f))
                                .border(1.5.dp, barInk.copy(alpha = 0.55f), RoundedCornerShape(11.dp))
                                .clickable { showTabs = true },
                            contentAlignment = Alignment.Center
                        ) {
                            Text("${WebTabs.list.size.coerceAtLeast(1)}", fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold, color = barInk)
                        }
                        IconButton(onClick = { menu = true }, modifier = Modifier.size(38.dp)) {
                            Icon(Icons.Rounded.MoreVert, "Browser menu", Modifier.size(20.dp))
                        }
                    }
                }
                // Load progress: a reserved 3dp track so the page never jumps.
                Box(Modifier.fillMaxWidth().height(3.dp).background(barInk.copy(alpha = 0.10f))) {
                    if (progress in 0.01f..0.99f) Box(
                        Modifier.fillMaxWidth(progress.coerceIn(0.03f, 1f)).height(3.dp)
                            .clip(RoundedCornerShape(50))
                            .background(androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(look.accent, look.accent2)))
                    )
                }
            }
            if (finding) Row(
                Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp).clip(RoundedCornerShape(24.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f), RoundedCornerShape(24.dp))
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextField(
                    findText, { findText = it; web.findAllAsync(it) }, singleLine = true, placeholder = { Text("Find in page") },
                    leadingIcon = { Icon(Icons.Rounded.Search, null, Modifier.size(18.dp)) },
                    colors = TextFieldDefaults.colors(focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                        focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent),
                    modifier = Modifier.weight(1f).heightIn(min = 52.dp)
                )
                IconButton(onClick = { web.findNext(false) }) { Icon(Icons.Rounded.KeyboardArrowUp, "Previous") }
                IconButton(onClick = { web.findNext(true) }) { Icon(Icons.Rounded.KeyboardArrowDown, "Next") }
                IconButton(onClick = { finding = false; findText = ""; web.clearMatches() }) { Icon(Icons.Rounded.Close, "Close") }
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                AndroidView(factory = { web }, modifier = Modifier.fillMaxSize())
                if (showStart) StartPage(
                    onOpen = { url -> showStart = false; address = url; web.loadUrl(url) },
                    onTabs = { showStart = false; showTabs = true },
                    onHistory = { showStart = false; panel = "history" },
                    onBookmarks = { showStart = false; panel = "bookmarks" },
                    bookmarks = savedLinks,
                    tabCount = WebTabs.list.size.coerceAtLeast(1)
                )
            }
            // Bottom toolbar on the same chrome surface as the omnibox bar.
            Column(Modifier.fillMaxWidth().background(barBg)) {
                Box(Modifier.fillMaxWidth().height(1.dp).background(barInk.copy(alpha = 0.14f)))
                androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides barInk) {
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 62.dp).padding(horizontal = 4.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        @Composable
                        fun BarButton(
                            icon: androidx.compose.ui.graphics.vector.ImageVector, label: String,
                            enabled: Boolean = true, active: Boolean = false,
                            modifier: Modifier, onClick: () -> Unit
                        ) {
                            val ink = barInk.copy(alpha = if (enabled) 1f else 0.34f)
                            Column(
                                modifier.clip(RoundedCornerShape(16.dp))
                                    .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier)
                                    .padding(vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                if (active) Box(
                                    Modifier.width(46.dp).height(27.dp).clip(RoundedCornerShape(50))
                                        .background(androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(look.accent, look.accent2))),
                                    contentAlignment = Alignment.Center
                                ) { Icon(icon, label, tint = Color.White, modifier = Modifier.size(19.dp)) }
                                else Icon(icon, label, tint = ink, modifier = Modifier.size(22.dp).height(27.dp))
                                Text(label, fontSize = 10.sp, maxLines = 1, softWrap = false,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                    color = ink.copy(alpha = if (enabled) 0.80f else 0.34f),
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(top = 2.dp))
                            }
                        }
                        BarButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back", canBack, modifier = Modifier.weight(1f)) {
                            if (web.canGoBack()) web.goBack()
                        }
                        BarButton(Icons.AutoMirrored.Rounded.ArrowForward, "Forward", canForward, modifier = Modifier.weight(1f)) {
                            if (web.canGoForward()) web.goForward()
                        }
                        BarButton(Icons.Rounded.Home, "Home", active = showStart, modifier = Modifier.weight(1f)) {
                            showStart = true
                        }
                        Box(Modifier.weight(1f), contentAlignment = Alignment.TopEnd) {
                            BarButton(Icons.Rounded.Tab, "Tabs", modifier = Modifier.fillMaxWidth()) { showTabs = true }
                            Box(
                                Modifier.padding(top = 3.dp, end = 14.dp).clip(RoundedCornerShape(50))
                                    .background(look.accent).padding(horizontal = 6.dp, vertical = 1.dp)
                            ) {
                                Text("${WebTabs.list.size.coerceAtLeast(1)}", color = Color.White,
                                    fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
                            }
                        }
                        BarButton(Icons.Rounded.MoreVert, "Menu", modifier = Modifier.weight(1f)) { menu = true }
                    }
                }
            }
        }
        if (menu) BrowserMenuSheet()
        when (panel) {
            "history" -> HistoryPanel(
                onOpen = { url -> panel = null; showStart = false; address = url; web.loadUrl(url) },
                onOpenNewTab = { url -> panel = null; newTab(url) },
                onClearAll = { WebHistory.clear(prefs); vm.say("History cleared") },
                onRemove = { WebHistory.remove(prefs, it) },
                onDismiss = { panel = null }
            )
            "bookmarks" -> BookmarksPanel(
                links = savedLinks,
                currentBookmarked = bookmarked,
                onOpen = { url -> panel = null; showStart = false; address = url; web.loadUrl(url) },
                onOpenNewTab = { url -> panel = null; newTab(url) },
                onSaveCurrent = { panel = null; vm.openEditor(null, web.url ?: address) },
                onDismiss = { panel = null }
            )
            "settings" -> BrowserSettingsPanel(
                vm = vm, desktop = desktop, imagesOn = web.settings.loadsImagesAutomatically,
                barStyle = barStyle, historyCount = WebHistory.list.size,
                onDesktop = { setDesktop(it) }, onImages = { setImages(it) },
                onBarStyle = { prefs.saveCustom("web.bar", it) },
                onTextZoom = { web.settings.textZoom = it },
                onDownloads = { actDownloads() },
                onAddons = { panel = null; addons = true },
                onClearHistory = { WebHistory.clear(prefs); vm.say("History cleared") },
                onClearSiteData = {
                    CookieManager.getInstance().removeAllCookies(null); CookieManager.getInstance().flush()
                    web.clearCache(true); web.clearHistory(); web.clearFormData()
                    vm.say("Cookies, cache and site data cleared")
                },
                onDismiss = { panel = null; web.reload() }
            )
        }
        if (showTabs) TabSwitcher(
            onPick = { switchTab(it) },
            onCloseTab = { i ->
                WebTabs.list.removeAt(i)
                if (WebTabs.list.isEmpty()) { WebTabs.current = 0; WebTabs.save(vm.prefs); onClose() }
                else if (i == WebTabs.current) switchTab(i.coerceAtMost(WebTabs.list.lastIndex))
                else { if (i < WebTabs.current) WebTabs.current--; WebTabs.save(vm.prefs) }
            },
            onNew = { newTab() },
            onCloseAll = { WebTabs.list.clear(); WebTabs.current = 0; WebTabs.save(vm.prefs); showTabs = false; onClose() },
            onDismiss = { showTabs = false }
        )
        linkMenu?.let { link ->
            com.blacklabs.linkbin.ui.common.AlertDialog(
                onDismissRequest = { linkMenu = null },
                title = {
                    Column {
                        Text(hostOf(link), fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                        Text(prettyUrl(link), fontSize = 12.sp, maxLines = 2,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf(
                            Triple(Icons.Rounded.Add, "Open in new tab", Color(0xFF1E6BD6)),
                            Triple(Icons.Rounded.OpenInBrowser, "Open here", Color(0xFF12857A)),
                            Triple(Icons.Rounded.BookmarkAdd, "Save to LinkBin", Color(0xFFF2A60D)),
                            Triple(Icons.Rounded.ContentCopy, "Copy link", Color(0xFF5E35B1)),
                            Triple(Icons.Rounded.Share, "Share link", Color(0xFFD81B60))
                        ).forEach { (icon, label, color) ->
                            Row(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainer)
                                    .clickable {
                                        linkMenu = null
                                        when (label) {
                                            "Open in new tab" -> newTab(link)
                                            "Open here" -> web.loadUrl(link)
                                            "Save to LinkBin" -> vm.openEditor(null, link)
                                            "Copy link" -> {
                                                (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager)
                                                    .setPrimaryClip(android.content.ClipData.newPlainText("link", link))
                                                vm.say("Link copied")
                                            }
                                            else -> runCatching {
                                                ctx.startActivity(Intent.createChooser(
                                                    Intent(Intent.ACTION_SEND).setType("text/plain")
                                                        .putExtra(Intent.EXTRA_TEXT, link), "Share"))
                                            }.onFailure { vm.say("No app available to share with") }
                                        }
                                    }.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(Modifier.size(36.dp).clip(CircleShape)
                                    .background(color.copy(alpha = 0.15f)), contentAlignment = Alignment.Center) {
                                    Icon(icon, null, Modifier.size(18.dp), tint = color)
                                }
                                Text(label, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(start = 12.dp))
                            }
                        }
                    }
                },
                confirmButton = { TextButton(onClick = { linkMenu = null }) { Text("Cancel") } }
            )
        }
        googleAsk?.let { page ->
            com.blacklabs.linkbin.ui.common.AlertDialog(
                onDismissRequest = { googleAsk = null },
                title = { Text("Sign in with Google") },
                text = { Text("Google doesn't allow signing in inside app browsers. Continue in a secure Chrome tab inside LinkBin — it uses the Google account already on your phone.") },
                confirmButton = { TextButton(onClick = { googleAsk = null; if (!WebAddons.openChromeTab(ctx, page)) vm.say("Chrome is not available on this phone") }) { Text("Continue") } },
                dismissButton = { TextButton(onClick = { googleAsk = null }) { Text("Stay here") } }
            )
        }
        installAsk?.let { sc ->
            com.blacklabs.linkbin.ui.common.AlertDialog(
                onDismissRequest = { installAsk = null },
                title = { Text("Install add-on script?") },
                text = { Text("\"${sc.name}\" runs on: ${sc.match}\n\nOnly install scripts you trust.") },
                confirmButton = { TextButton(onClick = { WebAddons.saveScripts(prefs, WebAddons.scripts(prefs) + sc); installAsk = null; vm.say("Script installed"); web.reload() }) { Text("Install") } },
                dismissButton = { TextButton(onClick = { installAsk = null }) { Text("Cancel") } }
            )
        }
        if (addons) AddonsDialog(vm, onClose = { addons = false; web.settings.textZoom = prefs.custom("web.zoom", "100").toIntOrNull() ?: 100; web.reload() }) { addons = false; web.loadUrl("https://greasyfork.org") }
        fullView?.let { v ->
            AndroidView(
                factory = { c -> FrameLayout(c).apply { setBackgroundColor(android.graphics.Color.BLACK); (v.parent as? ViewGroup)?.removeView(v); addView(v, FrameLayout.LayoutParams(-1, -1)) } },
                modifier = Modifier.fillMaxSize().background(Color.Black)
            )
        }
    }
}



/**
 * Browser start page: search pill, shortcut grid with real site icons, recent
 * pages from real browsing history and saved LinkBin bookmarks. Heights are
 * content-driven (no fixed grid height) so large font scales never clip.
 */
@Composable
private fun StartPage(
    onOpen: (String) -> Unit, onTabs: () -> Unit, onHistory: () -> Unit,
    onBookmarks: () -> Unit, bookmarks: List<com.blacklabs.linkbin.data.LinkEntity>, tabCount: Int
) {
    var query by remember { mutableStateOf("") }
    val look = com.blacklabs.linkbin.ui.theme.LocalLook.current
    val shortcuts = listOf(
        "Google" to "https://www.google.com", "YouTube" to "https://m.youtube.com",
        "ChatGPT" to "https://chatgpt.com", "Gemini" to "https://gemini.google.com",
        "Wikipedia" to "https://www.wikipedia.org", "News" to "https://news.google.com",
        "Reddit" to "https://www.reddit.com", "Facebook" to "https://m.facebook.com",
        "Instagram" to "https://www.instagram.com", "X" to "https://x.com",
        "WhatsApp Web" to "https://web.whatsapp.com", "Gmail" to "https://mail.google.com"
    )
    val recent = WebHistory.list.take(5)
    val saved = bookmarks.filter { it.url.startsWith("http") }
        .sortedWith(compareByDescending<com.blacklabs.linkbin.data.LinkEntity> { it.pinned }
            .thenByDescending { it.favorite }.thenByDescending { it.createdAt }).take(5)
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))
                    .background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(look.accent, look.accent2)))
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(13.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(44.dp).clip(RoundedCornerShape(14.dp))
                            .background(Color.White.copy(alpha = 0.20f)),
                        contentAlignment = Alignment.Center
                    ) { Icon(Icons.Rounded.Public, null, tint = Color.White, modifier = Modifier.size(25.dp)) }
                    Column(Modifier.weight(1f).padding(start = 12.dp)) {
                        Text("LinkBin Browser", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold)
                        Text("Fast browsing · ads blocked · tabs kept", color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
                    }
                    Box(
                        Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.20f))
                            .clickable(onClick = onTabs).padding(horizontal = 11.dp, vertical = 6.dp)
                    ) {
                        Text("$tabCount tab${if (tabCount == 1) "" else "s"}", color = Color.White,
                            fontSize = 11.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(50)).background(Color.White)
                        .padding(start = 4.dp, end = 5.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextField(
                        query, { query = it }, singleLine = true,
                        placeholder = { Text("Search or type an address", fontSize = 14.sp, maxLines = 1) },
                        leadingIcon = { Icon(Icons.Rounded.Search, null, tint = look.accent, modifier = Modifier.size(20.dp)) },
                        trailingIcon = if (query.isNotEmpty()) {
                            { IconButton(onClick = { query = "" }) { Icon(Icons.Rounded.Close, "Clear search", Modifier.size(18.dp)) } }
                        } else null,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(onGo = { onOpen(toUrl(query)) }),
                        colors = TextFieldDefaults.colors(
                            focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                            focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
                            focusedTextColor = Color(0xFF14213D), unfocusedTextColor = Color(0xFF14213D),
                            cursorColor = look.accent
                        ),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    )
                    Box(
                        Modifier.size(40.dp).clip(CircleShape)
                            .background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(look.accent, look.accent2)))
                            .clickable { onOpen(toUrl(query)) },
                        contentAlignment = Alignment.Center
                    ) { Icon(Icons.AutoMirrored.Rounded.ArrowForward, "Go", tint = Color.White, modifier = Modifier.size(20.dp)) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(Icons.Rounded.History to ("History" to onHistory),
                        Icons.Rounded.Bookmarks to ("Bookmarks" to onBookmarks),
                        Icons.Rounded.Tab to ("Tabs" to onTabs)).forEach { (icon, pair) ->
                        Row(
                            Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.20f))
                                .clickable { pair.second() }.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(icon, null, tint = Color.White, modifier = Modifier.size(15.dp))
                            Text(" " + pair.first, color = Color.White, fontSize = 12.sp,
                                fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                }
            }

            ToolSection("Shortcuts", "Your favourite places, one tap away")
            shortcuts.chunked(4).forEach { rowItems ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    rowItems.forEach { (name, url) ->
                        Column(
                            Modifier.weight(1f).clip(RoundedCornerShape(20.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainer)
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
                                .clickable { onOpen(url) }.padding(vertical = 11.dp, horizontal = 2.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            com.blacklabs.linkbin.ui.common.Favicon(
                                "https://www.google.com/s2/favicons?sz=64&domain=" + hostOf(url), name, 40.dp
                            )
                            Text(name, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 2,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 7.dp, start = 2.dp, end = 2.dp))
                        }
                    }
                    repeat(4 - rowItems.size) { Spacer(Modifier.weight(1f)) }
                }
            }

            if (recent.isNotEmpty()) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { ToolSection("Recent", "From your browsing history") }
                    TextButton(onClick = onHistory) { Text("See all", fontWeight = FontWeight.Bold) }
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    recent.forEach { entry ->
                        StartRow(entry.title.ifBlank { hostOf(entry.url) }, prettyUrl(entry.url),
                            Icons.Rounded.History) { onOpen(entry.url) }
                    }
                }
            }

            if (saved.isNotEmpty()) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { ToolSection("Bookmarks", "Saved in your LinkBin library") }
                    TextButton(onClick = onBookmarks) { Text("See all", fontWeight = FontWeight.Bold) }
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    saved.forEach { link ->
                        StartRow(link.displayTitle(), prettyUrl(link.url),
                            if (link.favorite) Icons.Rounded.Star else Icons.Rounded.Bookmarks) { onOpen(link.url) }
                    }
                }
            }

            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                    .padding(horizontal = 13.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ToolIconTile(Icons.Rounded.Extension, Color(0xFF8259DC), 38.dp)
                Column(Modifier.weight(1f).padding(start = 11.dp)) {
                    Text("Add-ons built in", fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                    Text("Ad blocker, dark pages, text size and user scripts — Menu → Add-ons.",
                        fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
private fun StartRow(title: String, subtitle: String, trailing: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        com.blacklabs.linkbin.ui.common.Favicon(
            "https://www.google.com/s2/favicons?sz=64&domain=" + subtitle.substringBefore('/'),
            subtitle, 34.dp
        )
        Column(Modifier.weight(1f).padding(horizontal = 11.dp)) {
            Text(title, fontSize = 13.5.sp, fontWeight = FontWeight.Bold, maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            Text(subtitle, fontSize = 11.5.sp, maxLines = 1,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        }
        Icon(trailing, null, Modifier.size(17.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Icon(Icons.Rounded.ChevronRight, null, Modifier.size(18.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Browser add-ons: ad blocker, dark pages, pop-ups, text size and user scripts. */
@Composable
private fun AddonsDialog(vm: VaultViewModel, onClose: () -> Unit, onFindScripts: () -> Unit) {
    val prefs = vm.prefs
    var scripts by remember { mutableStateOf(WebAddons.scripts(prefs)) }
    var adding by remember { mutableStateOf(false) }
    com.blacklabs.linkbin.ui.common.AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Browser add-ons") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                @Composable
                fun Toggle(label: String, detail: String, icon: androidx.compose.ui.graphics.vector.ImageVector, color: Color, key: String, def: String) {
                    var on by remember { mutableStateOf(prefs.custom(key, def) == "1") }
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(18.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ToolIconTile(icon, color, 38.dp)
                        Column(Modifier.weight(1f).padding(horizontal = 11.dp)) {
                            Text(label, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            Text(detail, fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = on, onCheckedChange = { on = it; prefs.saveCustom(key, if (it) "1" else "0") })
                    }
                }
                Toggle("Block ads and trackers", "Hides banners and stops known ad servers", Icons.Rounded.Shield, Color(0xFF2E9E5B), "web.adblock", "1")
                Toggle("Dark pages", "Every site in a comfortable dark theme", Icons.Rounded.DarkMode, Color(0xFF3D5AFE), "web.dark", "")
                Toggle("Allow pop-up windows", "Sites may open new windows by themselves", Icons.Rounded.OpenInBrowser, Color(0xFFF76B15), "web.popups", "")
                Text("Text size", fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(top = 12.dp))
                var zoom by remember { mutableStateOf(prefs.custom("web.zoom", "100").toFloatOrNull() ?: 100f) }
                Slider(value = zoom, onValueChange = { zoom = it; prefs.saveCustom("web.zoom", it.toInt().toString()) }, valueRange = 60f..200f)
                Text("${zoom.toInt()}%", fontSize = 12.sp)
                Text("Scripts (like extensions)", fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(top = 12.dp))
                if (scripts.isEmpty()) ToolEmpty(Icons.Rounded.Extension, "No scripts yet",
                    "Find one on Greasy Fork and tap Install — LinkBin adds it here.", Color(0xFF8259DC), Modifier.padding(top = 6.dp))
                scripts.forEach { sc ->
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(18.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainer).padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ToolAvatar(sc.name, size = 38.dp)
                        Column(Modifier.weight(1f).padding(horizontal = 11.dp)) {
                            Text(sc.name, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                            Text(sc.match, fontSize = 11.sp, maxLines = 1, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = sc.on, onCheckedChange = { v -> scripts = scripts.map { if (it.id == sc.id) it.copy(on = v) else it }; WebAddons.saveScripts(prefs, scripts) })
                        IconButton(onClick = { scripts = scripts.filter { it.id != sc.id }; WebAddons.saveScripts(prefs, scripts) }) { Icon(Icons.Rounded.Close, "Remove") }
                    }
                }
                Row {
                    TextButton(onClick = onFindScripts) { Text("Find scripts") }
                    TextButton(onClick = { adding = true }) { Text("Write my own") }
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Done") } }
    )
    if (adding) {
        var name by remember { mutableStateOf("") }
        var site by remember { mutableStateOf("*") }
        var code by remember { mutableStateOf("") }
        com.blacklabs.linkbin.ui.common.AlertDialog(
            onDismissRequest = { adding = false },
            title = { Text("New script") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true)
                    OutlinedTextField(site, { site = it }, label = { Text("Sites (e.g. youtube.com, or * for all)") }, singleLine = true)
                    OutlinedTextField(code, { code = it }, label = { Text("JavaScript") }, minLines = 4, maxLines = 8)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (code.isNotBlank()) { scripts = scripts + UserScript("s" + System.currentTimeMillis(), name.ifBlank { "My script" }, site.ifBlank { "*" }, code); WebAddons.saveScripts(prefs, scripts) }
                    adding = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { adding = false }) { Text("Cancel") } }
        )
    }
}


/** Open browser tabs (kept while LinkBin runs and saved for next time). */
object WebTabs {
    data class T(val url: String, val title: String)
    val list = androidx.compose.runtime.mutableStateListOf<T>()
    var current by androidx.compose.runtime.mutableIntStateOf(0)
    private var loaded = false

    fun load(prefs: com.blacklabs.linkbin.data.Prefs) {
        if (loaded) return
        loaded = true
        try {
            val a = org.json.JSONArray(prefs.custom("web.tabs", "[]"))
            for (i in 0 until a.length()) a.getJSONObject(i).let { list.add(T(it.optString("u"), it.optString("t"))) }
        } catch (_: Exception) { }
        current = (prefs.custom("web.tab", "0").toIntOrNull() ?: 0).coerceIn(0, (list.size - 1).coerceAtLeast(0))
    }

    fun save(prefs: com.blacklabs.linkbin.data.Prefs) {
        val a = org.json.JSONArray()
        list.forEach { a.put(org.json.JSONObject().put("u", it.url).put("t", it.title)) }
        prefs.saveCustom("web.tabs", a.toString()); prefs.saveCustom("web.tab", current.toString())
    }

    /** Opens [url] in a new tab, or switches to it if it is already the current tab. */
    fun open(prefs: com.blacklabs.linkbin.data.Prefs, url: String, title: String) {
        load(prefs)
        if (list.getOrNull(current)?.url == url) return
        list.add(T(url, title)); while (list.size > 30) list.removeAt(0)
        current = list.lastIndex; save(prefs)
    }

    fun update(prefs: com.blacklabs.linkbin.data.Prefs, url: String, title: String) {
        if (current !in list.indices) { list.add(T(url, title)); current = list.lastIndex }
        else if (list[current].url != url || list[current].title != title) list[current] = T(url, title)
        save(prefs)
    }
}

/** Real browsing history, persisted in prefs (newest first, capped). */
object WebHistory {
    data class E(val url: String, val title: String, val at: Long)
    val list = androidx.compose.runtime.mutableStateListOf<E>()
    private var loaded = false

    fun load(prefs: com.blacklabs.linkbin.data.Prefs) {
        if (loaded) return
        loaded = true
        try {
            val a = org.json.JSONArray(prefs.custom("web.history", "[]"))
            for (i in 0 until a.length()) a.getJSONObject(i).let {
                val u = it.optString("u"); if (u.startsWith("http")) list.add(E(u, it.optString("t"), it.optLong("at")))
            }
        } catch (_: Exception) { }
    }

    private fun save(prefs: com.blacklabs.linkbin.data.Prefs) {
        val a = org.json.JSONArray()
        list.forEach { a.put(org.json.JSONObject().put("u", it.url).put("t", it.title).put("at", it.at)) }
        prefs.saveCustom("web.history", a.toString())
    }

    /** Records a visit; revisiting a page moves it to the top instead of duplicating it. */
    fun record(prefs: com.blacklabs.linkbin.data.Prefs, url: String, title: String) {
        if (!url.startsWith("http")) return
        load(prefs)
        val existing = list.firstOrNull { it.url == url }
        if (existing != null && list.firstOrNull() == existing && title.isBlank()) return
        list.removeAll { it.url == url }
        list.add(0, E(url, title.ifBlank { existing?.title ?: "" }, System.currentTimeMillis()))
        while (list.size > 200) list.removeAt(list.lastIndex)
        save(prefs)
    }

    /** Fills in the title of an already-recorded page (titles arrive after load). */
    fun retitle(prefs: com.blacklabs.linkbin.data.Prefs, url: String, title: String) {
        if (title.isBlank()) return
        load(prefs)
        val i = list.indexOfFirst { it.url == url }
        if (i >= 0 && list[i].title != title) { list[i] = list[i].copy(title = title); save(prefs) }
    }

    fun remove(prefs: com.blacklabs.linkbin.data.Prefs, url: String) {
        load(prefs); list.removeAll { it.url == url }; save(prefs)
    }

    fun clear(prefs: com.blacklabs.linkbin.data.Prefs) {
        load(prefs); list.clear(); save(prefs)
    }
}

private fun historyWhen(at: Long): String {
    if (at <= 0L) return ""
    val cal = java.util.Calendar.getInstance()
    val then = java.util.Calendar.getInstance().apply { timeInMillis = at }
    val time = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()).format(java.util.Date(at))
    return when {
        cal.get(java.util.Calendar.YEAR) == then.get(java.util.Calendar.YEAR) &&
            cal.get(java.util.Calendar.DAY_OF_YEAR) == then.get(java.util.Calendar.DAY_OF_YEAR) -> "Today $time"
        cal.get(java.util.Calendar.YEAR) == then.get(java.util.Calendar.YEAR) &&
            cal.get(java.util.Calendar.DAY_OF_YEAR) - then.get(java.util.Calendar.DAY_OF_YEAR) == 1 -> "Yesterday $time"
        else -> java.text.SimpleDateFormat("d MMM, HH:mm", java.util.Locale.getDefault()).format(java.util.Date(at))
    }
}

/** Shared chrome for the browser's full-screen panels (history / bookmarks / settings). */
@Composable
private fun BrowserPanel(
    title: String, subtitle: String, onDismiss: () -> Unit,
    action: @Composable () -> Unit = {}, content: @Composable () -> Unit
) {
    com.blacklabs.linkbin.InnerBackHandler { onDismiss() }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 10.dp, top = 10.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(40.dp).clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .clickable(onClick = onDismiss), contentAlignment = Alignment.Center) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back to page", Modifier.size(20.dp))
                }
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text(title, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp, maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    Text(subtitle, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                action()
            }
            content()
        }
    }
}

@Composable
private fun PanelSearch(query: String, placeholder: String, onQuery: (String) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp).clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(50))
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TextField(
            query, onQuery, singleLine = true, placeholder = { Text(placeholder, maxLines = 1) },
            leadingIcon = { Icon(Icons.Rounded.Search, null, Modifier.size(19.dp)) },
            trailingIcon = if (query.isNotEmpty()) {
                { IconButton(onClick = { onQuery("") }) { Icon(Icons.Rounded.Close, "Clear search", Modifier.size(18.dp)) } }
            } else null,
            colors = TextFieldDefaults.colors(focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent, focusedContainerColor = Color.Transparent,
                unfocusedContainerColor = Color.Transparent),
            modifier = Modifier.weight(1f).heightIn(min = 50.dp)
        )
    }
}

@Composable
private fun PageRow(
    title: String, subtitle: String, host: String, badge: String = "",
    onOpen: () -> Unit, onOpenNewTab: () -> Unit, onDelete: (() -> Unit)? = null
) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
            .clickable(onClick = onOpen).padding(start = 13.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        com.blacklabs.linkbin.ui.common.Favicon(
            "https://www.google.com/s2/favicons?sz=64&domain=" + host, host, 36.dp)
        Column(Modifier.weight(1f).padding(horizontal = 11.dp)) {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            Text(if (badge.isBlank()) subtitle else "$subtitle · $badge", fontSize = 11.5.sp, maxLines = 1,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        }
        IconButton(onClick = onOpenNewTab, modifier = Modifier.size(38.dp)) {
            Icon(Icons.Rounded.Add, "Open in new tab", Modifier.size(19.dp))
        }
        if (onDelete != null) IconButton(onClick = onDelete, modifier = Modifier.size(38.dp)) {
            Icon(Icons.Rounded.Delete, "Remove", Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun HistoryPanel(
    onOpen: (String) -> Unit, onOpenNewTab: (String) -> Unit,
    onClearAll: () -> Unit, onRemove: (String) -> Unit, onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val entries = WebHistory.list.filter {
        query.isBlank() || it.title.contains(query, true) || it.url.contains(query, true)
    }
    BrowserPanel("History", "${WebHistory.list.size} page${if (WebHistory.list.size == 1) "" else "s"} · tap to revisit · + opens a new tab",
        onDismiss,
        action = {
            if (WebHistory.list.isNotEmpty()) TextButton(onClick = onClearAll) {
                Icon(Icons.Rounded.DeleteSweep, null, Modifier.size(17.dp))
                Text(" Clear all", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
            }
        }) {
        PanelSearch(query, "Search history") { query = it }
        if (entries.isEmpty()) ToolEmpty(Icons.Rounded.History,
            if (query.isBlank()) "No history yet" else "Nothing matches",
            if (query.isBlank()) "Pages you visit in the LinkBin browser will appear here."
            else "Try a different search.", Color(0xFF8259DC),
            Modifier.padding(horizontal = 16.dp, vertical = 10.dp))
        else LazyColumn(
            Modifier.fillMaxSize().padding(horizontal = 16.dp),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            lazyItems(entries, key = { it.url + it.at }) { e ->
                PageRow(e.title.ifBlank { hostOf(e.url) }, prettyUrl(e.url), hostOf(e.url),
                    badge = historyWhen(e.at),
                    onOpen = { onOpen(e.url) }, onOpenNewTab = { onOpenNewTab(e.url) },
                    onDelete = { onRemove(e.url) })
            }
        }
    }
}

@Composable
private fun BookmarksPanel(
    links: List<com.blacklabs.linkbin.data.LinkEntity>, currentBookmarked: Boolean,
    onOpen: (String) -> Unit, onOpenNewTab: (String) -> Unit,
    onSaveCurrent: () -> Unit, onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val saved = links.filter { it.url.startsWith("http") }
        .sortedWith(compareByDescending<com.blacklabs.linkbin.data.LinkEntity> { it.pinned }
            .thenByDescending { it.favorite }.thenByDescending { it.createdAt })
        .filter { query.isBlank() || it.displayTitle().contains(query, true) || it.url.contains(query, true) }
    BrowserPanel("Bookmarks", "${links.count { it.url.startsWith("http") }} saved in LinkBin · tap to open · + opens a new tab",
        onDismiss,
        action = {
            if (!currentBookmarked) TextButton(onClick = onSaveCurrent) {
                Icon(Icons.Rounded.BookmarkAdd, null, Modifier.size(17.dp))
                Text(" Save page", fontWeight = FontWeight.Bold)
            }
        }) {
        PanelSearch(query, "Search bookmarks") { query = it }
        if (saved.isEmpty()) Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ToolEmpty(Icons.Rounded.Bookmarks,
                if (query.isBlank()) "No bookmarks yet" else "Nothing matches",
                if (query.isBlank()) "Bookmark a page from the browser menu and it is kept in your LinkBin library."
                else "Try a different search.", Color(0xFFF2A60D))
            if (query.isBlank() && !currentBookmarked)
                ToolGradientButton("Bookmark this page", Icons.Rounded.BookmarkAdd,
                    Color(0xFFF2A60D), Color(0xFFF76B15)) { onSaveCurrent() }
        }
        else LazyColumn(
            Modifier.fillMaxSize().padding(horizontal = 16.dp),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            lazyItems(saved, key = { it.id }) { link ->
                PageRow(link.displayTitle(), prettyUrl(link.url), hostOf(link.url),
                    badge = when { link.pinned -> "Pinned"; link.favorite -> "Favourite"; else -> "" },
                    onOpen = { onOpen(link.url) }, onOpenNewTab = { onOpenNewTab(link.url) })
            }
        }
    }
}

@Composable
private fun BrowserSettingsPanel(
    vm: VaultViewModel, desktop: Boolean, imagesOn: Boolean, barStyle: String, historyCount: Int,
    onDesktop: (Boolean) -> Unit, onImages: (Boolean) -> Unit, onBarStyle: (String) -> Unit,
    onTextZoom: (Int) -> Unit, onDownloads: () -> Unit, onAddons: () -> Unit,
    onClearHistory: () -> Unit, onClearSiteData: () -> Unit, onDismiss: () -> Unit
) {
    val prefs = vm.prefs
    var confirmClear by remember { mutableStateOf<String?>(null) }
    BrowserPanel("Browser settings", "Changes apply to this page straight away", onDismiss) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            @Composable
            fun Section(title: String, body: @Composable () -> Unit) {
                Column {
                    Text(title.uppercase(), fontSize = 11.sp, fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.2.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 6.dp, bottom = 6.dp))
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f), RoundedCornerShape(22.dp))
                            .padding(vertical = 4.dp)
                    ) { body() }
                }
            }
            @Composable
            fun ToggleRow(
                icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, detail: String,
                color: Color, checked: Boolean, onChange: (Boolean) -> Unit
            ) {
                Row(Modifier.fillMaxWidth().clickable { onChange(!checked) }
                    .padding(horizontal = 13.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(38.dp).clip(CircleShape).background(color.copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center) {
                        Icon(icon, null, Modifier.size(19.dp), tint = color)
                    }
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text(label, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        Text(detail, fontSize = 12.sp, lineHeight = 15.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = checked, onCheckedChange = onChange)
                }
            }
            @Composable
            fun ActionRow(
                icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, detail: String,
                color: Color, danger: Boolean = false, onClick: () -> Unit
            ) {
                Row(Modifier.fillMaxWidth().clickable(onClick = onClick)
                    .padding(horizontal = 13.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(38.dp).clip(CircleShape).background(color.copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center) {
                        Icon(icon, null, Modifier.size(19.dp), tint = color)
                    }
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text(label, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                            color = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                        Text(detail, fontSize = 12.sp, lineHeight = 15.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Icon(Icons.Rounded.ChevronRight, null, Modifier.size(19.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f))
                }
            }
            Section("Privacy & content") {
                var adblock by remember { mutableStateOf(prefs.custom("web.adblock", "1") == "1") }
                ToggleRow(Icons.Rounded.Shield, "Block ads and trackers",
                    "Stops known ad servers and hides banners", Color(0xFF2E9E5B), adblock) {
                    adblock = it; prefs.saveCustom("web.adblock", if (it) "1" else "0")
                }
                var dark by remember { mutableStateOf(prefs.custom("web.dark", "") == "1") }
                ToggleRow(Icons.Rounded.DarkMode, "Dark pages",
                    "Every site in a comfortable dark theme", Color(0xFF3D5AFE), dark) {
                    dark = it; prefs.saveCustom("web.dark", if (it) "1" else "0")
                }
                var popups by remember { mutableStateOf(prefs.custom("web.popups", "") == "1") }
                ToggleRow(Icons.Rounded.OpenInBrowser, "Allow pop-up windows",
                    "Sites may open new windows by themselves", Color(0xFFF76B15), popups) {
                    popups = it; prefs.saveCustom("web.popups", if (it) "1" else "0")
                    vm.say("Pop-up setting applies to new tabs")
                }
                ToggleRow(Icons.Rounded.Image, "Load images",
                    "Turn off for faster loading and less data", Color(0xFF00897B), imagesOn) { onImages(it) }
                var unmetered by remember { mutableStateOf(prefs.custom("web.unmetered", "") == "1") }
                ToggleRow(Icons.Rounded.Wifi, "Unmetered downloads only",
                    "Wait for Wi-Fi before downloading", Color(0xFF3949AB), unmetered) {
                    unmetered = it; prefs.saveCustom("web.unmetered", if (it) "1" else "0")
                }
            }
            Section("Page") {
                ToggleRow(Icons.Rounded.Computer, "Desktop site",
                    "Ask sites for their desktop layout", Color(0xFF546E7A), desktop) { onDesktop(it) }
                var zoom by remember { mutableStateOf(prefs.custom("web.zoom", "100").toFloatOrNull() ?: 100f) }
                Column(Modifier.padding(horizontal = 13.dp, vertical = 9.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(38.dp).clip(CircleShape)
                            .background(Color(0xFF5E35B1).copy(alpha = 0.15f)), contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Search, null, Modifier.size(19.dp), tint = Color(0xFF5E35B1))
                        }
                        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                            Text("Text size", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            Text("${zoom.toInt()}% of the site's own size", fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (zoom.toInt() != 100) TextButton(onClick = {
                            zoom = 100f; prefs.saveCustom("web.zoom", "100"); onTextZoom(100)
                        }) { Text("Reset", fontWeight = FontWeight.Bold) }
                    }
                    Slider(value = zoom, valueRange = 60f..200f, onValueChange = {
                        zoom = it; prefs.saveCustom("web.zoom", it.toInt().toString()); onTextZoom(it.toInt())
                    })
                }
                Column(Modifier.padding(horizontal = 13.dp, vertical = 9.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(38.dp).clip(CircleShape)
                            .background(Color(0xFFEC407A).copy(alpha = 0.15f)), contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Palette, null, Modifier.size(19.dp), tint = Color(0xFFEC407A))
                        }
                        Column(Modifier.padding(horizontal = 12.dp)) {
                            Text("Browser bar colour", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            Text("Top and bottom bars", fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                        .padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("theme" to "Theme", "dark" to "Dark", "light" to "Light",
                            "accent" to "Accent", "glass" to "Glass").forEach { (key, label) ->
                            val on = barStyle == key
                            Row(
                                Modifier.clip(RoundedCornerShape(50))
                                    .background(if (on) MaterialTheme.colorScheme.primaryContainer
                                        else MaterialTheme.colorScheme.surfaceContainerHigh)
                                    .border(1.dp, if (on) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(50))
                                    .clickable { onBarStyle(key) }
                                    .padding(horizontal = 13.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (on) Icon(Icons.Rounded.Check, null, Modifier.size(15.dp))
                                Text((if (on) " " else "") + label, fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                        }
                    }
                }
            }
            Section("Data & downloads") {
                ActionRow(Icons.Rounded.Download, "Downloads",
                    "Files saved to Downloads/LinkBin", Color(0xFF12857A)) { onDownloads() }
                ActionRow(Icons.Rounded.History, "Clear history",
                    "$historyCount page${if (historyCount == 1) "" else "s"} in history",
                    Color(0xFF8259DC), danger = true) { confirmClear = "history" }
                ActionRow(Icons.Rounded.DeleteSweep, "Clear cookies & site data",
                    "Signs you out of sites in this browser", Color(0xFFC62828), danger = true) {
                    confirmClear = "site"
                }
            }
            Section("More") {
                ActionRow(Icons.Rounded.Extension, "Add-ons",
                    "Ad blocker, dark pages, text size and user scripts", Color(0xFF8259DC)) { onAddons() }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
    confirmClear?.let { what ->
        com.blacklabs.linkbin.ui.common.AlertDialog(
            onDismissRequest = { confirmClear = null },
            title = { Text(if (what == "history") "Clear history?" else "Clear cookies & site data?") },
            text = {
                Text(if (what == "history") "Every page in your LinkBin browser history will be removed. Bookmarks and open tabs stay."
                else "Cookies, cache and form data for sites in this browser will be removed, signing you out of them.")
            },
            confirmButton = {
                TextButton(onClick = {
                    if (what == "history") onClearHistory() else onClearSiteData()
                    confirmClear = null
                }) { Text("Clear", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { confirmClear = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun TabSwitcher(onPick: (Int) -> Unit, onCloseTab: (Int) -> Unit, onNew: () -> Unit, onCloseAll: () -> Unit, onDismiss: () -> Unit) {
    com.blacklabs.linkbin.InnerBackHandler { onDismiss() }
    var query by remember { mutableStateOf("") }
    var confirmCloseAll by remember { mutableStateOf(false) }
    val look = com.blacklabs.linkbin.ui.theme.LocalLook.current
    val shown = WebTabs.list.withIndex().filter { (_, t) ->
        query.isBlank() || t.title.contains(query, true) || t.url.contains(query, true)
    }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 14.dp)) {
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainer).clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Rounded.Close, "Close tabs overview", modifier = Modifier.size(20.dp)) }
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text("Your tabs", fontWeight = FontWeight.ExtraBold, fontSize = 20.sp)
                    Text("${WebTabs.list.size} open · tap a card to jump in · ✕ closes one",
                        fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (WebTabs.list.size > 1) Box(
                    Modifier.clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.errorContainer)
                        .clickable { confirmCloseAll = true }
                        .padding(horizontal = 13.dp, vertical = 8.dp)
                ) {
                    Text("Close all", color = MaterialTheme.colorScheme.onErrorContainer,
                        fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1)
                }
            }
            Box(Modifier.padding(bottom = 10.dp)) {
                ToolGradientButton("New tab", Icons.Rounded.Add, Color(0xFF1E6BD6), Color(0xFF56B8F5)) { onNew() }
            }
            if (WebTabs.list.size > 4) PanelSearch(query, "Search tabs") { query = it }
            if (WebTabs.list.isEmpty()) ToolEmpty(Icons.Rounded.Tab, "No tabs open",
                "Tap New tab above to start browsing.", Color(0xFF1E6BD6))
            else if (shown.isEmpty()) ToolEmpty(Icons.Rounded.Search, "No tab matches",
                "Try a different search.", Color(0xFF1E6BD6),
                Modifier.padding(vertical = 10.dp))
            androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
                androidx.compose.foundation.lazy.grid.GridCells.Adaptive(158.dp), Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(11.dp), verticalArrangement = Arrangement.spacedBy(11.dp)
            ) {
                items(shown.size, key = { shown[it].index }) { pos ->
                    val i = shown[pos].index
                    val t = shown[pos].value
                    val on = i == WebTabs.current
                    val host = hostOf(t.url)
                    val color = toolColorFor(host)
                    Column(
                        Modifier.clip(RoundedCornerShape(22.dp))
                            .background(
                                if (on) androidx.compose.ui.graphics.Brush.linearGradient(listOf(color.copy(alpha = 0.22f), MaterialTheme.colorScheme.surfaceContainer))
                                else androidx.compose.ui.graphics.Brush.linearGradient(listOf(MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.colorScheme.surfaceContainer))
                            )
                            .border(
                                width = if (on) 2.dp else 1.dp,
                                brush = if (on) androidx.compose.ui.graphics.Brush.linearGradient(listOf(look.accent, look.accent2))
                                    else androidx.compose.ui.graphics.Brush.linearGradient(listOf(
                                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))),
                                shape = RoundedCornerShape(22.dp)
                            )
                            .clickable { onPick(i) }.padding(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            com.blacklabs.linkbin.ui.common.Favicon("https://www.google.com/s2/favicons?sz=64&domain=" + host, host, 22.dp)
                            Text(t.title.ifBlank { host }, Modifier.weight(1f).padding(horizontal = 7.dp),
                                maxLines = 2, fontWeight = FontWeight.Bold, fontSize = 13.sp, lineHeight = 16.sp,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                            Box(
                                Modifier.size(32.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                    .clickable { onCloseTab(i) },
                                contentAlignment = Alignment.Center
                            ) { Icon(Icons.Rounded.Close, "Close tab", Modifier.size(16.dp)) }
                        }
                        Box(
                            Modifier.fillMaxWidth().height(96.dp).padding(top = 10.dp).clip(RoundedCornerShape(16.dp))
                                .background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(ToolNavy, color))),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 8.dp)) {
                                com.blacklabs.linkbin.ui.common.Favicon(
                                    "https://www.google.com/s2/favicons?sz=64&domain=" + host, host, 42.dp
                                )
                                Text(host, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(top = 6.dp))
                            }
                            if (on) Box(
                                Modifier.align(Alignment.TopStart).padding(8.dp).clip(RoundedCornerShape(50))
                                    .background(Color.White.copy(alpha = 0.22f)).padding(horizontal = 8.dp, vertical = 3.dp)
                            ) { Text("● OPEN", color = Color.White, fontSize = 9.5.sp, fontWeight = FontWeight.ExtraBold) }
                        }
                        Text(prettyUrl(t.url), fontSize = 10.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 8.dp))
                    }
                }
            }
        }
    }
    if (confirmCloseAll) com.blacklabs.linkbin.ui.common.AlertDialog(
        onDismissRequest = { confirmCloseAll = false },
        title = { Text("Close all ${WebTabs.list.size} tabs?") },
        text = { Text("Every open tab will close and the browser will exit. History and bookmarks stay.") },
        confirmButton = {
            TextButton(onClick = { confirmCloseAll = false; onCloseAll() }) {
                Text("Close all", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = { confirmCloseAll = false }) { Text("Keep tabs") } }
    )
}
