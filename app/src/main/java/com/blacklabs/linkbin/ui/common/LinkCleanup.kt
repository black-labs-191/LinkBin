package com.blacklabs.linkbin.ui.common

/** Preserve the encoded path, fragment, ordering and repeated non-tracking parameters. */
internal fun cleanWebLink(input: String): String {
    val body = input.substringBefore('#')
    if ('?' !in body) return input
    val query = body.substringAfter('?').split('&')
    val kept = query.filterNot {
        val key = it.substringBefore('=').lowercase()
        key.startsWith("utm_") || key == "fbclid" || key == "gclid" || key == "msclkid"
    }
    if (kept.size == query.size) return input
    return body.substringBefore('?') + (if (kept.isEmpty()) "" else "?" + kept.joinToString("&")) + input.drop(body.length)
}
