package com.blacklabs.linkbin.ui.web

import androidx.compose.material.icons.rounded.Link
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
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import com.blacklabs.linkbin.ui.common.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
    remember(req.url) { WebTabs.open(vm.prefs, req.url, req.title); 0 }
    var showTabs by remember { mutableStateOf(false) }
    var linkMenu by remember { mutableStateOf<String?>(null) }
    var progress by remember { mutableFloatStateOf(0f) }
    var canBack by remember { mutableStateOf(false) }
    var canForward by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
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
        WebTabs.current = i; WebTabs.save(vm.prefs); showTabs = false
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
    val adblock = prefs.custom("web.adblock", "1") == "1"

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
            override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) { if (!editing) address = url ?: address }
            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): android.webkit.WebResourceResponse? {
                if (adblock && !request.isForMainFrame && WebAddons.isAd(request.url.toString()))
                    return android.webkit.WebResourceResponse("text/plain", "utf-8", java.io.ByteArrayInputStream(ByteArray(0)))
                return null
            }
            override fun onPageFinished(view: WebView, url: String?) {
                applyAddons(view, url)
                canBack = view.canGoBack(); canForward = view.canGoForward()
                if (!editing) address = url ?: address
                CookieManager.getInstance().flush()
            }
        }
        web.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView, newProgress: Int) { progress = newProgress / 100f }
            override fun onReceivedTitle(view: WebView, t: String?) { title = t ?: "" }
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

    BackHandler {
        when {
            fullView != null -> { fullCallback?.onCustomViewHidden(); fullView = null }
            editing -> editing = false
            web.canGoBack() -> web.goBack()
            else -> onClose()
        }
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
            androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides barInk) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 5.dp).clip(RoundedCornerShape(23.dp))
                .background(androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(barBg, androidx.compose.ui.graphics.lerp(barBg, barInk, .09f)))).padding(horizontal = 2.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) { Icon(Icons.Rounded.Close, "Close") }
                TextField(
                    value = if (editing) address else (title.ifBlank { address }),
                    onValueChange = { address = it },
                    singleLine = true,
                    leadingIcon = { Icon(if (address.startsWith("https")) Icons.Rounded.Lock else Icons.Rounded.Home, null, Modifier.size(16.dp)) },
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = { editing = false; web.loadUrl(toUrl(address)) }),
                    colors = TextFieldDefaults.colors(
                        focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh, unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                    ),
                    modifier = Modifier.weight(1f).height(50.dp).clip(RoundedCornerShape(25.dp))
                        .onFocusChanged { f -> editing = f.isFocused; if (f.isFocused) address = web.url ?: address }
                )
                Box(
                    Modifier.padding(horizontal = 6.dp).size(26.dp).border(2.dp, barInk, RoundedCornerShape(7.dp)).clip(RoundedCornerShape(7.dp)).clickable { showTabs = true },
                    contentAlignment = Alignment.Center
                ) { Text("${WebTabs.list.size.coerceAtLeast(1)}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = barInk) }
                Box {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, "More") }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text("New tab") }, leadingIcon = { Icon(Icons.Rounded.Add, null) }, onClick = { menu = false; newTab() })
                        DropdownMenuItem(text = { Text("Reload") }, leadingIcon = { Icon(Icons.Rounded.Refresh, null) }, onClick = { menu = false; web.reload() })
                        DropdownMenuItem(text = { Text("Downloads") }, onClick = {
                            menu = false
                            runCatching { ctx.startActivity(android.content.Intent(DownloadManager.ACTION_VIEW_DOWNLOADS)) }
                                .onFailure { vm.say("Open Downloads in File explorer") }
                        })
                        DropdownMenuItem(text = { Text(if (prefs.custom("web.unmetered", "") == "1") "Allow mobile downloads" else "Unmetered downloads only") }, onClick = {
                            menu = false
                            prefs.saveCustom("web.unmetered", if (prefs.custom("web.unmetered", "") == "1") "0" else "1")
                        })
                        DropdownMenuItem(text = { Text(if (web.settings.loadsImagesAutomatically) "Hide images" else "Load images") }, onClick = {
                            menu = false
                            val load = !web.settings.loadsImagesAutomatically
                            prefs.saveCustom("web.images", if (load) "1" else "0")
                            web.settings.loadsImagesAutomatically = load
                            web.reload()
                        })
                        DropdownMenuItem(text = { Text("Print or save as PDF") }, onClick = {
                            menu = false
                            val job = web.title?.take(80)?.ifBlank { null } ?: "LinkBin page"
                            runCatching { (ctx.getSystemService(Context.PRINT_SERVICE) as android.print.PrintManager)
                                .print(job, web.createPrintDocumentAdapter(job), null) }
                                .onFailure { vm.say("Printing is unavailable") }
                        })
                        DropdownMenuItem(text = { Text("Browser bar colour") }, leadingIcon = { Icon(Icons.Rounded.Palette, null) }, onClick = {
                            menu = false
                            val order = listOf("theme", "dark", "light", "accent", "glass")
                            val next = order[(order.indexOf(barStyle) + 1) % order.size]
                            prefs.saveCustom("web.bar", next); vm.say("Browser bar: " + next.replaceFirstChar { it.uppercase() })
                        })
                        DropdownMenuItem(
                            text = { Text(if (desktop) "Mobile site" else "Desktop site") },
                            leadingIcon = { Icon(if (desktop) Icons.Rounded.Smartphone else Icons.Rounded.Computer, null) },
                            onClick = { menu = false; desktop = !desktop; applyMode(true) }
                        )
                        DropdownMenuItem(text = { Text("Add-ons (ad blocker, dark pages, scripts…)") }, leadingIcon = { Icon(Icons.Rounded.Extension, null) },
                            onClick = { menu = false; addons = true })
                        DropdownMenuItem(text = { Text("Copy clean link") }, leadingIcon = { Icon(Icons.Rounded.Link, null) }, onClick = {
                            menu = false
                            val page = web.url ?: address
                            val clean = com.blacklabs.linkbin.ui.common.cleanWebLink(page)
                            (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager)
                                .setPrimaryClip(android.content.ClipData.newPlainText("Link", clean))
                            vm.say(if (page == clean) "Link copied" else "Copied without tracking parameters")
                        })
                        DropdownMenuItem(text = { Text("Find in page") }, leadingIcon = { Icon(Icons.Rounded.Search, null) }, onClick = { menu = false; finding = true })
                        DropdownMenuItem(text = { Text("Translate page") }, leadingIcon = { Icon(Icons.Rounded.Translate, null) },
                            onClick = { menu = false; web.loadUrl(WebAddons.translateUrl(web.url ?: address)) })
                        DropdownMenuItem(text = { Text("Open in Chrome tab (Google sign-in)") }, leadingIcon = { Icon(Icons.Rounded.Lock, null) },
                            onClick = { menu = false; WebAddons.openChromeTab(ctx, web.url ?: address) })
                        DropdownMenuItem(text = { Text("Save link to LinkBin") }, leadingIcon = { Icon(Icons.Rounded.BookmarkAdd, null) },
                            onClick = { menu = false; vm.openEditor(null, web.url ?: address) })
                        DropdownMenuItem(text = { Text("Share") }, leadingIcon = { Icon(Icons.Rounded.Share, null) }, onClick = {
                            menu = false
                            ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, web.url ?: address), "Share"))
                        })
                        DropdownMenuItem(text = { Text("Add to home screen") }, leadingIcon = { Icon(Icons.Rounded.AddToHomeScreen, null) }, onClick = {
                            menu = false
                            val ok = HomeShortcuts.pin(ctx, "web:" + (web.url ?: address), title.ifBlank { "Web page" }, 0xFF12857A, web.favicon)
                            vm.say(if (ok) "Shortcut sent to your home screen" else "Your launcher does not allow shortcuts")
                        })
                        DropdownMenuItem(text = { Text("Open in phone browser") }, leadingIcon = { Icon(Icons.Rounded.OpenInBrowser, null) }, onClick = {
                            menu = false
                            try { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(web.url ?: address))) } catch (_: Exception) { }
                        })
                    }
                }
            }
            }
            if (progress in 0.01f..0.99f) LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().height(2.dp))
            if (finding) Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                TextField(
                    findText, { findText = it; web.findAllAsync(it) }, singleLine = true, placeholder = { Text("Find in page") },
                    modifier = Modifier.weight(1f).height(52.dp)
                )
                IconButton(onClick = { web.findNext(false) }) { Icon(Icons.Rounded.KeyboardArrowUp, "Previous") }
                IconButton(onClick = { web.findNext(true) }) { Icon(Icons.Rounded.KeyboardArrowDown, "Next") }
                IconButton(onClick = { finding = false; findText = ""; web.clearMatches() }) { Icon(Icons.Rounded.Close, "Close") }
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                AndroidView(factory = { web }, modifier = Modifier.fillMaxSize())
            }
            androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides barInk) {
            Row(Modifier.fillMaxWidth().background(barBg).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { if (web.canGoBack()) web.goBack() }, enabled = canBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
                IconButton(onClick = { if (web.canGoForward()) web.goForward() }, enabled = canForward) { Icon(Icons.AutoMirrored.Rounded.ArrowForward, "Forward") }
                IconButton(onClick = { web.loadUrl(req.url) }) { Icon(Icons.Rounded.Home, "Start page") }
                Text(Uri.parse(web.url ?: address).host ?: if (desktop) "Desktop site" else "Mobile site", maxLines = 1, fontSize = 12.sp, color = barInk.copy(alpha = 0.7f), modifier = Modifier.weight(1f).padding(start = 8.dp))
                IconButton(onClick = { newTab() }) { Icon(Icons.Rounded.Add, "New tab") }
                IconButton(onClick = { desktop = !desktop; applyMode(true) }) { Icon(if (desktop) Icons.Rounded.Smartphone else Icons.Rounded.Computer, "Switch site") }
            }
            }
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
                title = { Text(link, maxLines = 3, fontSize = 14.sp) },
                text = {
                    Column {
                        listOf("Open in new tab", "Open here", "Save to LinkBin", "Copy link", "Share link").forEach { a ->
                            Text(a, Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable {
                                linkMenu = null
                                when (a) {
                                    "Open in new tab" -> newTab(link)
                                    "Open here" -> web.loadUrl(link)
                                    "Save to LinkBin" -> vm.openEditor(null, link)
                                    "Copy link" -> { (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager).setPrimaryClip(android.content.ClipData.newPlainText("link", link)); vm.say("Link copied") }
                                    else -> ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, link), "Share"))
                                }
                            }.padding(vertical = 12.dp, horizontal = 4.dp))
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
                fun Toggle(label: String, key: String, def: String) {
                    var on by remember { mutableStateOf(prefs.custom(key, def) == "1") }
                    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(label, Modifier.weight(1f), fontSize = 14.sp)
                        Switch(checked = on, onCheckedChange = { on = it; prefs.saveCustom(key, if (it) "1" else "0") })
                    }
                }
                Toggle("Block ads and trackers", "web.adblock", "1")
                Toggle("Dark pages (every site)", "web.dark", "")
                Toggle("Allow pop-up windows", "web.popups", "")
                Text("Text size", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp))
                var zoom by remember { mutableStateOf(prefs.custom("web.zoom", "100").toFloatOrNull() ?: 100f) }
                Slider(value = zoom, onValueChange = { zoom = it; prefs.saveCustom("web.zoom", it.toInt().toString()) }, valueRange = 60f..200f)
                Text("${zoom.toInt()}%", fontSize = 12.sp)
                Text("Scripts (like extensions)", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp))
                if (scripts.isEmpty()) Text("No scripts yet. Find one on Greasy Fork and tap Install — LinkBin adds it here.", fontSize = 12.sp)
                scripts.forEach { sc ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(sc.name, fontSize = 14.sp, maxLines = 1)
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

@Composable
private fun TabSwitcher(onPick: (Int) -> Unit, onCloseTab: (Int) -> Unit, onNew: () -> Unit, onCloseAll: () -> Unit, onDismiss: () -> Unit) {
    BackHandler { onDismiss() }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, "Close") }
                Text("${WebTabs.list.size} tabs", fontWeight = FontWeight.Bold, fontSize = 18.sp, modifier = Modifier.weight(1f))
                TextButton(onClick = onCloseAll) { Text("Close all") }
                androidx.compose.material3.FilledTonalButton(onClick = onNew) { Text("+ New tab") }
            }
            androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
                androidx.compose.foundation.lazy.grid.GridCells.Fixed(2), Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(WebTabs.list.size) { i ->
                    val t = WebTabs.list[i]
                    val on = i == WebTabs.current
                    val host = try { Uri.parse(t.url).host?.removePrefix("www.") ?: t.url } catch (e: Exception) { t.url }
                    Column(
                        Modifier.clip(RoundedCornerShape(18.dp))
                            .background(if (on) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer)
                            .then(if (on) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(18.dp)) else Modifier)
                            .clickable { onPick(i) }.padding(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            com.blacklabs.linkbin.ui.common.Favicon("https://www.google.com/s2/favicons?sz=64&domain=" + host, host, 20.dp)
                            Text(" " + t.title.ifBlank { host }, Modifier.weight(1f), maxLines = 1, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Icon(Icons.Rounded.Close, "Close tab", Modifier.size(20.dp).clickable { onCloseTab(i) })
                        }
                        Box(Modifier.fillMaxWidth().height(90.dp).padding(top = 8.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surface), contentAlignment = Alignment.Center) {
                            Text(host, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                        }
                    }
                }
            }
        }
    }
}
