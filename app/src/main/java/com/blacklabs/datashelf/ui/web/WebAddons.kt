package com.blacklabs.datashelf.ui.web

import android.content.Context
import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent
import com.blacklabs.datashelf.data.Prefs
import org.json.JSONArray
import org.json.JSONObject

/** A user script (like Tampermonkey / Greasy Fork): runs its JavaScript on matching sites. */
data class UserScript(val id: String, val name: String, val match: String, val code: String, val on: Boolean = true) {
    fun matches(url: String): Boolean {
        val host = try { Uri.parse(url).host ?: "" } catch (e: Exception) { "" }
        return match.split(',', ' ', '\n').map { it.trim() }.filter { it.isNotBlank() }.any { m ->
            m == "*" || m == "<all_urls>" || host.endsWith(m.removePrefix("*.").removePrefix("https://").removePrefix("http://").substringBefore('/').removePrefix("*."))
        }
    }
}

/** Built-in browser add-ons, the in-app answer to Chrome extensions. */
object WebAddons {
    private val adHosts = listOf(
        "doubleclick.net", "googlesyndication.com", "googleadservices.com", "adservice.google.com", "pagead2.googlesyndication.com",
        "adnxs.com", "adsrvr.org", "taboola.com", "outbrain.com", "criteo.com", "criteo.net", "pubmatic.com", "rubiconproject.com",
        "openx.net", "advertising.com", "moatads.com", "scorecardresearch.com", "zedo.com", "adform.net", "amazon-adsystem.com",
        "popads.net", "popcash.net", "propellerads.com", "mgid.com", "revcontent.com", "adcolony.com", "applovin.com", "unityads.unity3d.com",
        "inmobi.com", "yieldmo.com", "smartadserver.com", "33across.com", "sharethrough.com", "media.net", "adsterra.com", "exoclick.com",
        "hotjar.com", "quantserve.com", "facebook.net/tr", "analytics.tiktok.com", "ads-twitter.com", "static.ads-twitter.com"
    )

    fun isAd(url: String): Boolean {
        val u = url.lowercase()
        val host = try { Uri.parse(u).host ?: return false } catch (e: Exception) { return false }
        return adHosts.any { host == it || host.endsWith(".$it") || u.contains(it) && it.contains('/') }
    }

    const val DARK_CSS = "html{filter:invert(1) hue-rotate(180deg)!important;background:#111!important}img,video,picture,canvas,iframe,svg,[style*='background-image']{filter:invert(1) hue-rotate(180deg)!important}"

    fun injectCss(css: String): String =
        "(function(){var s=document.getElementById('lb-css');if(!s){s=document.createElement('style');s.id='lb-css';(document.head||document.documentElement).appendChild(s);}s.textContent=" +
            JSONObject.quote(css) + ";})();"

    const val REMOVE_CSS = "(function(){var s=document.getElementById('lb-css');if(s)s.remove();})();"

    /** Hides common cookie banners and sticky ad boxes. */
    const val CLEAN_CSS = "[id*='cookie-banner'],[class*='cookie-banner'],[id*='cookieConsent'],[class*='cookie-consent'],[class*='adsbygoogle'],ins.adsbygoogle,[id^='google_ads'],[class*='ad-container'],[class*='sticky-ad']{display:none!important}"

    fun scripts(prefs: Prefs): List<UserScript> = try {
        val a = JSONArray(prefs.custom("web.scripts", "[]"))
        (0 until a.length()).map { a.getJSONObject(it) }.map { UserScript(it.optString("id"), it.optString("name"), it.optString("match"), it.optString("code"), it.optBoolean("on", true)) }
    } catch (e: Exception) { emptyList() }

    fun saveScripts(prefs: Prefs, list: List<UserScript>) {
        val a = JSONArray()
        list.forEach { a.put(JSONObject().put("id", it.id).put("name", it.name).put("match", it.match).put("code", it.code).put("on", it.on)) }
        prefs.saveCustom("web.scripts", a.toString())
    }

    /** Reads the ==UserScript== header (name and @match / @include lines). */
    fun parseUserScript(code: String, fallbackName: String): UserScript {
        val name = Regex("@name\\s+(.+)").find(code)?.groupValues?.get(1)?.trim() ?: fallbackName
        val matches = Regex("@(?:match|include)\\s+(\\S+)").findAll(code).map { m ->
            val v = m.groupValues[1]
            if (v == "*" || v.contains("<all_urls>") || v.startsWith("*://*/")) "*" else try { Uri.parse(v.replace("*://", "https://")).host?.removePrefix("*.") ?: "*" } catch (e: Exception) { "*" }
        }.toList().distinct().ifEmpty { listOf("*") }
        return UserScript("s" + System.currentTimeMillis(), name, matches.joinToString(", "), code)
    }

    /** Google's sign-in refuses app browsers, so Google pages open in a secure Chrome tab (your signed-in Google account). */
    fun isGoogleSignIn(url: String): Boolean = try { Uri.parse(url).host?.let { it == "accounts.google.com" || it.endsWith(".accounts.google.com") } == true } catch (e: Exception) { false }

    fun openChromeTab(ctx: Context, url: String): Boolean = try {
        CustomTabsIntent.Builder().setShowTitle(true).setShareState(CustomTabsIntent.SHARE_STATE_ON).build().launchUrl(ctx, Uri.parse(url)); true
    } catch (e: Exception) { false }

    fun translateUrl(url: String, to: String = "en"): String =
        "https://translate.google.com/translate?sl=auto&tl=$to&u=" + Uri.encode(url)
}
