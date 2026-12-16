package com.blacklabs.datashelf.data

import java.net.URI

object UrlUtils {
    private val urlRegex = Regex("""https?://[^\s<>"'\])]+""", RegexOption.IGNORE_CASE)
    private val trackingPrefixes = listOf("utm_", "fbclid", "gclid", "mc_eid", "igshid", "ref_src")

    /** Finds the first http(s) link inside arbitrary shared text. */
    fun extractUrl(text: String?): String? {
        if (text.isNullOrBlank()) return null
        val m = urlRegex.find(text)
        if (m != null) return m.value.trimEnd('.', ',', ';', ':', '!', '?')
        val t = text.trim()
        return if (!t.contains(' ') && t.contains('.') && t.length > 3 && looksLikeHost(t)) t else null
    }

    private fun looksLikeHost(t: String): Boolean {
        val host = t.substringBefore('/')
        return Regex("""^[A-Za-z0-9-]+(\.[A-Za-z0-9-]+)+$""").matches(host)
    }

    /** Adds a scheme when missing. Returns null for unusable input. */
    fun clean(raw: String): String? {
        var u = raw.trim()
        if (u.isEmpty() || u.contains(' ')) return null
        if (!u.contains("://")) u = "https://$u"
        return try {
            val uri = URI(u)
            val scheme = uri.scheme?.lowercase()
            if ((scheme != "http" && scheme != "https") || uri.host.isNullOrBlank()) null else u
        } catch (e: Exception) {
            null
        }
    }

    /** Canonical form used for duplicate detection. */
    fun normalize(raw: String): String? {
        val cleaned = clean(raw) ?: return null
        return try {
            val uri = URI(cleaned)
            val host = uri.host.lowercase().removePrefix("www.")
            val port = if (uri.port == -1 || uri.port == 80 || uri.port == 443) "" else ":${uri.port}"
            var path = uri.rawPath ?: ""
            if (path.endsWith("/")) path = path.trimEnd('/')
            val query = uri.rawQuery
                ?.split('&')
                ?.filter { p -> p.isNotBlank() && trackingPrefixes.none { p.lowercase().startsWith(it) } }
                ?.joinToString("&")
                ?.takeIf { it.isNotEmpty() }
            val q = if (query != null) "?$query" else ""
            "$host$port$path$q"
        } catch (e: Exception) {
            null
        }
    }

    fun domainOf(url: String): String {
        return try {
            URI(clean(url) ?: url).host?.lowercase()?.removePrefix("www.") ?: ""
        } catch (e: Exception) {
            ""
        }
    }

    fun hostMatches(host: String, ruleDomain: String): Boolean {
        val h = host.lowercase().removePrefix("www.")
        val r = ruleDomain.lowercase().trim().removePrefix("www.")
        return r.isNotEmpty() && (h == r || h.endsWith(".$r"))
    }
}
