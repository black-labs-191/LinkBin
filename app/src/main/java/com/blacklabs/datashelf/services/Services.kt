package com.blacklabs.datashelf.services

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import com.blacklabs.datashelf.data.Prefs
import org.json.JSONArray
import org.json.JSONObject

/** A service (website or app) the user attached to LinkBin. */
data class Service(
    val id: String,
    val name: String,
    val url: String,
    val pkg: String = "",
    val color: Long = 0xFF12857A,
    val folder: String = "",
    /** app = its phone app when installed · inside = LinkBin's browser · tab = Chrome tab inside LinkBin · browser = phone browser */
    val open: String = "app",
    val desktop: Boolean = false
) {
    val host: String get() = try { Uri.parse(url).host?.removePrefix("www.") ?: url } catch (e: Exception) { url }
    val iconUrl: String get() = "https://www.google.com/s2/favicons?sz=128&domain=" + host

    fun toJson(): JSONObject = JSONObject().put("id", id).put("name", name).put("url", url).put("pkg", pkg)
        .put("color", color).put("folder", folder).put("open", open).put("desktop", desktop)

    companion object {
        fun from(o: JSONObject) = Service(
            o.optString("id"), o.optString("name"), o.optString("url"), o.optString("pkg"),
            o.optLong("color", 0xFF12857A), o.optString("folder"), o.optString("open", "app"), o.optBoolean("desktop", false)
        )
    }
}

data class CatalogGroup(val title: String, val items: List<Service>)

/** Famous services ready to attach with one tap. */
object ServiceCatalog {
    private fun s(name: String, url: String, pkg: String, color: Long, desktop: Boolean = false) =
        Service(name.lowercase().replace(Regex("[^a-z0-9]+"), "-"), name, url, pkg, color, desktop = desktop)

    val groups = listOf(
        CatalogGroup("Design & photo", listOf(
            s("Canva", "https://www.canva.com", "com.canva.editor", 0xFF00C4CC),
            s("Adobe Express", "https://new.express.adobe.com", "com.adobe.spark.post", 0xFFEB1000),
            s("Photoshop", "https://www.photoshop.com", "com.adobe.psmobile", 0xFF31A8FF),
            s("Lightroom", "https://lightroom.adobe.com", "com.adobe.lrmobile", 0xFF31A8FF),
            s("Adobe Acrobat", "https://acrobat.adobe.com", "com.adobe.reader", 0xFFEC1C24),
            s("Adobe Firefly", "https://firefly.adobe.com", "", 0xFFE34850),
            s("Figma", "https://www.figma.com", "com.figma.mirror", 0xFFA259FF, desktop = true),
            s("CapCut", "https://www.capcut.com", "com.lemon.lvoverseas", 0xFF111111),
            s("Picsart", "https://picsart.com", "com.picsart.studio", 0xFFC209C1),
            s("Remove.bg", "https://www.remove.bg", "", 0xFF2C5BE7),
            s("Pinterest", "https://www.pinterest.com", "com.pinterest", 0xFFE60023)
        )),
        CatalogGroup("AI chat", listOf(
            s("Gemini", "https://gemini.google.com", "com.google.android.apps.bard", 0xFF4F7CFF),
            s("ChatGPT", "https://chatgpt.com", "com.openai.chatgpt", 0xFF10A37F),
            s("Claude", "https://claude.ai", "com.anthropic.claude", 0xFFD97757),
            s("Copilot", "https://copilot.microsoft.com", "com.microsoft.copilot", 0xFF0078D4),
            s("Perplexity", "https://www.perplexity.ai", "ai.perplexity.app.android", 0xFF20808D),
            s("DeepSeek", "https://chat.deepseek.com", "com.deepseek.chat", 0xFF4D6BFE),
            s("Meta AI", "https://www.meta.ai", "", 0xFF0866FF)
        )),
        CatalogGroup("Google", listOf(
            s("Gmail", "https://mail.google.com", "com.google.android.gm", 0xFFEA4335),
            s("Google Drive", "https://drive.google.com", "com.google.android.apps.docs", 0xFF1FA463),
            s("Google Docs", "https://docs.google.com/document", "com.google.android.apps.docs.editors.docs", 0xFF4285F4),
            s("Google Sheets", "https://docs.google.com/spreadsheets", "com.google.android.apps.docs.editors.sheets", 0xFF0F9D58),
            s("Google Slides", "https://docs.google.com/presentation", "com.google.android.apps.docs.editors.slides", 0xFFF4B400),
            s("Google Photos", "https://photos.google.com", "com.google.android.apps.photos", 0xFFFBBC04),
            s("Google Maps", "https://maps.google.com", "com.google.android.apps.maps", 0xFF34A853),
            s("Translate", "https://translate.google.com", "com.google.android.apps.translate", 0xFF4285F4),
            s("Calendar", "https://calendar.google.com", "com.google.android.calendar", 0xFF4285F4),
            s("Keep", "https://keep.google.com", "com.google.android.keep", 0xFFFBBC04),
            s("Passwords", "https://passwords.google.com", "", 0xFF4285F4)
        )),
        CatalogGroup("Video & social", listOf(
            s("YouTube", "https://m.youtube.com", "com.google.android.youtube", 0xFFFF0000),
            s("YouTube Music", "https://music.youtube.com", "com.google.android.apps.youtube.music", 0xFFFF0000),
            s("Facebook", "https://m.facebook.com", "com.facebook.katana", 0xFF1877F2),
            s("Instagram", "https://www.instagram.com", "com.instagram.android", 0xFFE1306C),
            s("TikTok", "https://www.tiktok.com", "com.zhiliaoapp.musically", 0xFF111111),
            s("X", "https://x.com", "com.twitter.android", 0xFF111111),
            s("WhatsApp Web", "https://web.whatsapp.com", "", 0xFF25D366, desktop = true),
            s("Telegram Web", "https://web.telegram.org", "org.telegram.messenger", 0xFF229ED9),
            s("Reddit", "https://www.reddit.com", "com.reddit.frontpage", 0xFFFF4500),
            s("LinkedIn", "https://www.linkedin.com", "com.linkedin.android", 0xFF0A66C2),
            s("Snapchat", "https://www.snapchat.com", "com.snapchat.android", 0xFFFFFC00)
        )),
        CatalogGroup("Islamic", listOf(
            s("Quran.com", "https://quran.com", "com.quran.labs.androidquran", 0xFF1E7E6B),
            s("Sunnah.com", "https://sunnah.com", "", 0xFF2E7D32),
            s("Islamic reels · YouTube", "https://m.youtube.com/results?search_query=islamic+reminder+shorts", "", 0xFFFF0000),
            s("Islamic reels · Instagram", "https://www.instagram.com/explore/tags/islamicreminders/", "", 0xFFE1306C),
            s("Islamic reels · TikTok", "https://www.tiktok.com/tag/islamicreminder", "", 0xFF111111),
            s("Islamic reels · Facebook", "https://m.facebook.com/search/videos/?q=islamic%20reminder", "", 0xFF1877F2),
            s("Prayer times", "https://www.islamicfinder.org", "", 0xFF0B7A75)
        )),
        CatalogGroup("News & reading", listOf(
            s("Wikipedia", "https://www.wikipedia.org", "org.wikipedia", 0xFF333333),
            s("Google News", "https://news.google.com", "com.google.android.apps.magazines", 0xFF4285F4),
            s("BBC News", "https://www.bbc.com/news", "bbc.mobile.news.ww", 0xFFBB1919),
            s("Al Jazeera", "https://www.aljazeera.com", "net.aljazeera.english", 0xFFFA9000),
            s("Dawn", "https://www.dawn.com", "com.dawn.newspaper", 0xFF1B4F8A),
            s("Reuters", "https://www.reuters.com", "com.thomsonreuters.reuters", 0xFFFF8000),
            s("Medium", "https://medium.com", "com.medium.reader", 0xFF111111),
            s("Quora", "https://www.quora.com", "com.quora.android", 0xFFB92B27)
        )),
        CatalogGroup("Work & money", listOf(
            s("Fiverr", "https://www.fiverr.com", "com.fiverr.fiverr", 0xFF1DBF73),
            s("Upwork", "https://www.upwork.com", "com.upwork.android.apps.main", 0xFF14A800),
            s("Seller Central", "https://sellercentral.amazon.com", "com.amazon.sellermobile.android", 0xFFFF9900),
            s("Shopify", "https://admin.shopify.com", "com.shopify.mobile", 0xFF95BF47),
            s("Notion", "https://www.notion.so", "notion.id", 0xFF111111),
            s("Trello", "https://trello.com", "com.trello", 0xFF0079BF),
            s("Slack", "https://app.slack.com", "com.Slack", 0xFF4A154B),
            s("Microsoft 365", "https://www.office.com", "com.microsoft.office.officehubrow", 0xFFD83B01),
            s("Outlook", "https://outlook.live.com", "com.microsoft.office.outlook", 0xFF0078D4),
            s("Zoom", "https://zoom.us", "us.zoom.videomeetings", 0xFF2D8CFF),
            s("Google Meet", "https://meet.google.com", "com.google.android.apps.tachyon", 0xFF00897B),
            s("GitHub", "https://github.com", "com.github.android", 0xFF24292F)
        ))
    )

    val all: List<Service> get() = groups.flatMap { it.items }
}

/** Saved services and folders (kept in settings, so backups include them). */
object ServiceStore {
    fun list(prefs: Prefs): List<Service> = try {
        val a = JSONArray(prefs.custom("services.items", "[]"))
        (0 until a.length()).map { Service.from(a.getJSONObject(it)) }
    } catch (e: Exception) { emptyList() }

    fun save(prefs: Prefs, list: List<Service>) {
        val a = JSONArray(); list.forEach { a.put(it.toJson()) }
        prefs.saveCustom("services.items", a.toString())
    }

    fun folders(prefs: Prefs): List<String> = prefs.custom("services.folders", "").split('\n').filter { it.isNotBlank() }

    fun saveFolders(prefs: Prefs, list: List<String>) = prefs.saveCustom("services.folders", list.distinct().joinToString("\n"))

    fun add(prefs: Prefs, s: Service, folder: String = "") {
        val cur = list(prefs)
        if (cur.any { it.url == s.url }) return
        val id = if (cur.any { it.id == s.id } || s.id.isBlank()) s.id + "-" + System.currentTimeMillis() else s.id
        save(prefs, cur + s.copy(id = id, folder = folder))
    }

    fun update(prefs: Prefs, s: Service) = save(prefs, list(prefs).map { if (it.id == s.id) s else it })

    fun remove(prefs: Prefs, id: String) = save(prefs, list(prefs).filter { it.id != id })

    fun byId(prefs: Prefs, id: String): Service? = list(prefs).firstOrNull { it.id == id }
}

object ServiceOpener {
    fun installed(ctx: Context, pkg: String): Boolean {
        if (pkg.isBlank()) return false
        return try {
            @Suppress("DEPRECATION")
            if (Build.VERSION.SDK_INT >= 33) ctx.packageManager.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0))
            else ctx.packageManager.getPackageInfo(pkg, 0)
            true
        } catch (e: Exception) { false }
    }

    /** Opens the phone app when wanted and installed; returns false when LinkBin's own browser should open it. */
    private fun needsGoogleSignIn(url: String): Boolean = try {
        val h = Uri.parse(url).host ?: ""
        h.endsWith("google.com") || h == "gemini.google.com" || h.endsWith("youtube.com")
    } catch (e: Exception) { false }

    fun openOutside(ctx: Context, s: Service): Boolean {
        if (s.open == "tab") return com.blacklabs.datashelf.ui.web.WebAddons.openChromeTab(ctx, s.url)
        if (s.open == "app" && installed(ctx, s.pkg)) {
            // first try the link inside the app (deep link), then just launch the app
            val view = Intent(Intent.ACTION_VIEW, Uri.parse(s.url)).setPackage(s.pkg).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            try { ctx.startActivity(view); return true } catch (e: ActivityNotFoundException) { } catch (e: Exception) { }
            val launch = ctx.packageManager.getLaunchIntentForPackage(s.pkg)?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (launch != null) try { ctx.startActivity(launch); return true } catch (e: Exception) { }
        }
        // Google pages without their app: a Chrome tab keeps your Google sign-in working
        if (s.open == "app" && needsGoogleSignIn(s.url) && com.blacklabs.datashelf.ui.web.WebAddons.openChromeTab(ctx, s.url)) return true
        if (s.open == "browser") {
            try { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(s.url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return true } catch (e: Exception) { }
        }
        return false
    }
}
