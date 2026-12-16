package com.blacklabs.datashelf.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.Charset

data class PageMeta(
    val title: String?,
    val description: String?,
    val image: String?,
    val favicon: String?,
    val text: String?
)

object MetadataFetcher {
    private const val UA =
        "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Mobile Safari/537.36"
    private const val MAX_BYTES = 1_500_000

    suspend fun fetch(url: String, wantText: Boolean): PageMeta? = withContext(Dispatchers.IO) {
        var conn: HttpURLConnection? = null
        try {
            conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8000
                readTimeout = 10000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", UA)
                setRequestProperty("Accept", "text/html,application/xhtml+xml")
                setRequestProperty("Accept-Language", "en")
            }
            val code = conn.responseCode
            if (code !in 200..299) return@withContext null
            val type = conn.contentType ?: ""
            val base = conn.url.toString()
            if (type.isNotEmpty() && !type.contains("html", true) && !type.contains("xml", true)) {
                return@withContext PageMeta(null, null, null, defaultFavicon(base), null)
            }
            val bytes = conn.inputStream.use { ins ->
                val out = java.io.ByteArrayOutputStream()
                val buf = ByteArray(16 * 1024)
                var total = 0
                while (total < MAX_BYTES) {
                    val n = ins.read(buf)
                    if (n < 0) break
                    out.write(buf, 0, n)
                    total += n
                }
                out.toByteArray()
            }
            val html = decode(bytes, type)
            parse(html, base, wantText)
        } catch (e: Exception) {
            null
        } finally {
            try { conn?.disconnect() } catch (e: Exception) { /* ignore */ }
        }
    }

    private fun decode(bytes: ByteArray, contentType: String): String {
        var cs: Charset? = null
        Regex("charset=([\\w-]+)", RegexOption.IGNORE_CASE).find(contentType)?.let {
            cs = try { Charset.forName(it.groupValues[1]) } catch (e: Exception) { null }
        }
        if (cs == null) {
            val head = String(bytes, 0, minOf(bytes.size, 3000), Charsets.ISO_8859_1)
            Regex("charset=[\"']?([\\w-]+)", RegexOption.IGNORE_CASE).find(head)?.let {
                cs = try { Charset.forName(it.groupValues[1]) } catch (e: Exception) { null }
            }
        }
        return String(bytes, cs ?: Charsets.UTF_8)
    }

    private fun defaultFavicon(base: String): String = try {
        val u = URL(base)
        "${u.protocol}://${u.host}/favicon.ico"
    } catch (e: Exception) {
        ""
    }

    private fun attr(tag: String, name: String): String? {
        val m = Regex("""\b$name\s*=\s*("([^"]*)"|'([^']*)')""", RegexOption.IGNORE_CASE).find(tag) ?: return null
        return m.groupValues[2].ifEmpty { m.groupValues[3] }
    }

    private fun resolve(base: String, ref: String?): String? {
        if (ref.isNullOrBlank()) return null
        return try { URL(URL(base), ref.trim()).toString() } catch (e: Exception) { null }
    }

    private fun parse(html: String, base: String, wantText: Boolean): PageMeta {
        val meta = HashMap<String, String>()
        Regex("<meta\\s[^>]*>", RegexOption.IGNORE_CASE).findAll(html).forEach { m ->
            val tag = m.value
            val key = (attr(tag, "property") ?: attr(tag, "name"))?.lowercase()
            val content = attr(tag, "content")
            if (key != null && content != null && !meta.containsKey(key)) meta[key] = content
        }
        val titleTag = Regex("<title[^>]*>(.*?)</title>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
            .find(html)?.groupValues?.get(1)
        val title = decodeEntities((meta["og:title"] ?: meta["twitter:title"] ?: titleTag ?: "").trim())
            .replace(Regex("\\s+"), " ")
        val desc = decodeEntities((meta["og:description"] ?: meta["description"] ?: meta["twitter:description"] ?: "").trim())
            .replace(Regex("\\s+"), " ")
        val image = resolve(base, meta["og:image"] ?: meta["twitter:image"])

        var favicon: String? = null
        for (m in Regex("<link\\s[^>]*>", RegexOption.IGNORE_CASE).findAll(html)) {
            val rel = attr(m.value, "rel")?.lowercase() ?: continue
            if (rel.contains("icon")) {
                favicon = resolve(base, attr(m.value, "href"))
                if (favicon != null && !rel.contains("mask")) break
            }
        }
        if (favicon == null) favicon = defaultFavicon(base)

        val text = if (wantText) extractReadableText(html) else null
        return PageMeta(title.ifBlank { null }, desc.ifBlank { null }, image, favicon, text)
    }

    private fun extractReadableText(html: String): String {
        val opts = setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
        var body = html
        for (tag in listOf("script", "style", "noscript", "svg", "iframe", "nav", "footer", "header", "form")) {
            body = body.replace(Regex("<$tag[\\s>].*?</$tag>", opts), " ")
        }
        body = body.replace(Regex("<!--.*?-->", opts), " ")
        val article = Regex("<article[^>]*>(.*?)</article>", opts).find(body)?.groupValues?.get(1)
            ?: Regex("<main[^>]*>(.*?)</main>", opts).find(body)?.groupValues?.get(1)
            ?: body
        var t = article.replace(Regex("<(br|/p|/div|/li|/h[1-6]|/tr|/blockquote)[^>]*>", RegexOption.IGNORE_CASE), "\n")
        t = t.replace(Regex("<[^>]+>"), " ")
        t = decodeEntities(t)
        val lines = t.lines().map { it.replace(Regex("[ \\t\\u00A0]+"), " ").trim() }.filter { it.isNotEmpty() }
        val joined = lines.joinToString("\n\n")
        return if (joined.length > 120_000) joined.substring(0, 120_000) else joined
    }

    fun decodeEntities(s: String): String {
        var r = s.replace("&nbsp;", " ").replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">")
            .replace("&quot;", "\"").replace("&#39;", "'").replace("&apos;", "'")
            .replace("&rsquo;", "\u2019").replace("&lsquo;", "\u2018").replace("&ndash;", "\u2013").replace("&mdash;", "\u2014")
        r = Regex("&#(\\d+);").replace(r) { m ->
            val code = m.groupValues[1].toIntOrNull()
            if (code != null && code in 1..0x10FFFF) String(Character.toChars(code)) else m.value
        }
        r = Regex("&#x([0-9a-fA-F]+);").replace(r) { m ->
            val code = m.groupValues[1].toIntOrNull(16)
            if (code != null && code in 1..0x10FFFF) String(Character.toChars(code)) else m.value
        }
        return r
    }
}
