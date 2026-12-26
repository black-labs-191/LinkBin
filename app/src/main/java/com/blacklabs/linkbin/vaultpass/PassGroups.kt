package com.blacklabs.linkbin.vaultpass

/**
 * How logins are grouped on screen and matched during autofill.
 *
 * Grouping is worked out at display time from the data already in the vault (website,
 * app package, title), so passwords imported before grouping existed — e.g. a Google
 * CSV where every row was stamped "Imported" — regroup themselves with no re-import
 * and no change to the stored format. The only thing stored is a custom folder name
 * in the item's existing `folder` field, and that always wins over the automatic group.
 */
object PassGroups {

    /** Folder labels older versions stamped automatically; they are not user folders. */
    private val LEGACY_FOLDERS = setOf("imported", "saved by autofill", "2fa")

    fun isLegacyFolder(name: String): Boolean = name.trim().lowercase() in LEGACY_FOLDERS

    /** The user-chosen folder of an item, or "" when it should group by site/app. */
    fun customFolderOf(item: PassItem): String = item.folder.trim().takeUnless { isLegacyFolder(it) } ?: ""

    /** Every custom folder name in use, plus any remembered empty ones, de-duplicated. */
    fun folderNames(items: List<PassItem>, remembered: List<String> = emptyList()): List<String> {
        val byKey = LinkedHashMap<String, String>()
        (remembered + items.map { customFolderOf(it) }).forEach { name ->
            val clean = name.trim()
            if (clean.isNotBlank() && !isLegacyFolder(clean)) byKey.putIfAbsent(clean.lowercase(), clean)
        }
        return byKey.values.sortedBy { it.lowercase() }
    }

    // ---------------- domains

    /** Second-level suffixes where the registrable domain has three labels (bbc.co.uk). */
    private val TWO_LEVEL_SUFFIXES = setOf(
        "co.uk", "org.uk", "ac.uk", "gov.uk", "me.uk", "net.uk",
        "com.au", "net.au", "org.au", "edu.au", "gov.au", "co.nz", "org.nz", "net.nz",
        "com.br", "com.mx", "com.ar", "com.co", "com.pe", "com.ve", "com.ec", "com.py", "com.uy",
        "co.in", "com.pk", "org.pk", "net.pk", "gov.pk", "com.bd", "com.np", "com.lk", "co.id",
        "com.my", "com.sg", "com.hk", "com.tw", "com.cn", "co.jp", "co.kr", "com.ph", "com.vn",
        "com.kh", "com.mm", "com.eg", "com.ng", "com.gh", "co.ke", "co.za", "com.tr", "com.ua",
        "com.pl", "com.ru", "com.sa", "com.ae", "com.qa", "com.kw", "co.il", "com.lb", "com.jo",
        // Shared hosting suffixes: each subdomain is really its own site.
        "github.io", "gitlab.io", "herokuapp.com", "netlify.app", "vercel.app", "appspot.com",
        "firebaseapp.com", "web.app", "blogspot.com", "wordpress.com", "tumblr.com", "squarespace.com",
        "wixsite.com", "weebly.com", "azurewebsites.net", "cloudfront.net", "amazonaws.com"
    )

    /**
     * The registrable domain of a host: m.facebook.com and login.facebook.com both give
     * facebook.com; mail.bbc.co.uk gives bbc.co.uk. IPs and single labels pass through.
     */
    fun registrableDomain(hostOrUrl: String): String {
        val host = hostOrUrl.trim().lowercase()
            .substringAfter("://").substringBefore('/').substringBefore('?').substringBefore(':')
            .trim('.').removePrefix("www.")
        if (host.isBlank()) return ""
        val labels = host.split('.').filter { it.isNotBlank() }
        if (labels.size <= 2) return host
        if (labels.all { it.all { c -> c.isDigit() } }) return host // IP address
        val lastTwo = labels.takeLast(2).joinToString(".")
        return if (lastTwo in TWO_LEVEL_SUFFIXES) labels.takeLast(3).joinToString(".") else lastTwo
    }

    // ---------------- brands

    private data class Brand(val pretty: String, val domain: String)

    /** Known brands by domain label, so google.com / google.co.uk / gmail.com share one tile. */
    private val BRANDS: Map<String, Brand> = mapOf(
        "google" to Brand("Google", "google.com"), "youtube" to Brand("YouTube", "youtube.com"),
        "facebook" to Brand("Facebook", "facebook.com"), "messenger" to Brand("Messenger", "messenger.com"),
        "instagram" to Brand("Instagram", "instagram.com"), "threads" to Brand("Threads", "threads.net"),
        "whatsapp" to Brand("WhatsApp", "whatsapp.com"), "telegram" to Brand("Telegram", "telegram.org"),
        "twitter" to Brand("X", "x.com"), "snapchat" to Brand("Snapchat", "snapchat.com"),
        "tiktok" to Brand("TikTok", "tiktok.com"), "spotify" to Brand("Spotify", "spotify.com"),
        "netflix" to Brand("Netflix", "netflix.com"), "amazon" to Brand("Amazon", "amazon.com"),
        "apple" to Brand("Apple", "apple.com"), "icloud" to Brand("iCloud", "icloud.com"),
        "microsoft" to Brand("Microsoft", "microsoft.com"), "outlook" to Brand("Outlook", "outlook.com"),
        "teams" to Brand("Microsoft Teams", "teams.microsoft.com"), "skype" to Brand("Skype", "skype.com"),
        "github" to Brand("GitHub", "github.com"), "gitlab" to Brand("GitLab", "gitlab.com"),
        "paypal" to Brand("PayPal", "paypal.com"), "ebay" to Brand("eBay", "ebay.com"),
        "aliexpress" to Brand("AliExpress", "aliexpress.com"), "alibaba" to Brand("Alibaba", "alibaba.com"),
        "discord" to Brand("Discord", "discord.com"), "reddit" to Brand("Reddit", "reddit.com"),
        "linkedin" to Brand("LinkedIn", "linkedin.com"), "pinterest" to Brand("Pinterest", "pinterest.com"),
        "twitch" to Brand("Twitch", "twitch.tv"), "zoom" to Brand("Zoom", "zoom.us"),
        "dropbox" to Brand("Dropbox", "dropbox.com"), "notion" to Brand("Notion", "notion.so"),
        "figma" to Brand("Figma", "figma.com"), "canva" to Brand("Canva", "canva.com"),
        "adobe" to Brand("Adobe", "adobe.com"), "samsung" to Brand("Samsung", "samsung.com"),
        "yahoo" to Brand("Yahoo", "yahoo.com"), "bing" to Brand("Bing", "bing.com"),
        "duckduckgo" to Brand("DuckDuckGo", "duckduckgo.com"), "wikipedia" to Brand("Wikipedia", "wikipedia.org"),
        "wordpress" to Brand("WordPress", "wordpress.com"), "shopify" to Brand("Shopify", "shopify.com"),
        "booking" to Brand("Booking.com", "booking.com"), "airbnb" to Brand("Airbnb", "airbnb.com"),
        "uber" to Brand("Uber", "uber.com"), "lyft" to Brand("Lyft", "lyft.com"),
        "signal" to Brand("Signal", "signal.org"), "viber" to Brand("Viber", "viber.com"),
        "wechat" to Brand("WeChat", "wechat.com"), "line" to Brand("LINE", "line.me"),
        "quora" to Brand("Quora", "quora.com"), "medium" to Brand("Medium", "medium.com"),
        "steam" to Brand("Steam", "steampowered.com"), "steampowered" to Brand("Steam", "steampowered.com"),
        "playstation" to Brand("PlayStation", "playstation.com"), "xbox" to Brand("Xbox", "xbox.com"),
        "nintendo" to Brand("Nintendo", "nintendo.com"), "roblox" to Brand("Roblox", "roblox.com"),
        "daraz" to Brand("Daraz", "daraz.pk"), "foodpanda" to Brand("foodpanda", "foodpanda.pk"),
        "careem" to Brand("Careem", "careem.com"), "olx" to Brand("OLX", "olx.com.pk"),
        "easypaisa" to Brand("Easypaisa", "easypaisa.com.pk"), "jazzcash" to Brand("JazzCash", "jazzcash.com.pk"),
        "zameen" to Brand("Zameen", "zameen.com"), "pakwheels" to Brand("PakWheels", "pakwheels.com"),
        "bykea" to Brand("Bykea", "bykea.com"), "jazz" to Brand("Jazz", "jazz.com.pk"),
        "telenor" to Brand("Telenor", "telenor.com.pk"), "zong" to Brand("Zong", "zong.com.pk"),
        "ufone" to Brand("Ufone", "ufone.com"), "ptcl" to Brand("PTCL", "ptcl.com.pk"),
        "binance" to Brand("Binance", "binance.com"), "coinbase" to Brand("Coinbase", "coinbase.com"),
        "wise" to Brand("Wise", "wise.com"), "revolut" to Brand("Revolut", "revolut.com"),
        "chatgpt" to Brand("ChatGPT", "chatgpt.com"), "openai" to Brand("OpenAI", "openai.com"),
        "claude" to Brand("Claude", "claude.ai"), "gemini" to Brand("Gemini", "gemini.google.com")
    )

    /** Domains that belong to another brand's tile. */
    private val DOMAIN_ALIASES: Map<String, String> = mapOf(
        "gmail.com" to "google", "googlemail.com" to "google", "fb.com" to "facebook",
        "fb.watch" to "facebook", "instagr.am" to "instagram", "x.com" to "twitter",
        "wa.me" to "whatsapp", "t.me" to "telegram", "youtu.be" to "youtube",
        "live.com" to "outlook", "hotmail.com" to "outlook", "msn.com" to "microsoft",
        "office.com" to "microsoft", "lnkd.in" to "linkedin", "pin.it" to "pinterest",
        "redd.it" to "reddit", "discord.gg" to "discord", "tiktokv.com" to "tiktok"
    )

    /** App packages that belong to a brand tile, so app + website logins sit together. */
    private val PACKAGE_BRANDS: Map<String, String> = mapOf(
        "com.facebook.katana" to "facebook", "com.facebook.lite" to "facebook",
        "com.facebook.orca" to "messenger", "com.instagram.android" to "instagram",
        "com.instagram.barcelona" to "threads", "com.whatsapp" to "whatsapp",
        "com.whatsapp.w4b" to "whatsapp", "org.telegram.messenger" to "telegram",
        "org.telegram.messenger.web" to "telegram", "com.twitter.android" to "twitter",
        "com.snapchat.android" to "snapchat", "com.zhiliaoapp.musically" to "tiktok",
        "com.ss.android.ugc.trill" to "tiktok", "com.google.android.gm" to "google",
        "com.google.android.youtube" to "youtube", "com.google.android.apps.youtube.music" to "youtube",
        "com.spotify.music" to "spotify", "com.netflix.mediaclient" to "netflix",
        "com.amazon.mshop.android.shopping" to "amazon", "in.amazon.mshop.android.shopping" to "amazon",
        "com.microsoft.office.outlook" to "outlook", "com.microsoft.teams" to "teams",
        "com.skype.raider" to "skype", "com.discord" to "discord",
        "com.reddit.frontpage" to "reddit", "com.linkedin.android" to "linkedin",
        "com.pinterest" to "pinterest", "com.paypal.android.p2pmobile" to "paypal",
        "com.ebay.mobile" to "ebay", "com.alibaba.aliexpresshd" to "aliexpress",
        "org.thoughtcrime.securesms" to "signal", "com.viber.voip" to "viber",
        "jp.naver.line.android" to "line", "com.tencent.mm" to "wechat",
        "com.booking" to "booking", "com.airbnb.android" to "airbnb", "com.ubercab" to "uber",
        "com.careem.acma" to "careem", "com.global.foodpanda.android" to "foodpanda",
        "com.daraz.android" to "daraz", "com.github.android" to "github",
        "com.dropbox.android" to "dropbox", "com.twitch.android.app" to "twitch",
        "us.zoom.videomeetings" to "zoom", "com.adobe.reader" to "adobe",
        "com.samsung.android.samsungpass" to "samsung", "com.valvesoftware.android.steam.community" to "steam"
    )

    private fun brandLabelForDomain(registrable: String): String? {
        if (registrable.isBlank()) return null
        DOMAIN_ALIASES[registrable]?.let { return it }
        val label = registrable.substringBefore('.')
        return label.takeIf { it in BRANDS }
    }

    private fun brandLabelForPackage(pkg: String): String? {
        val clean = pkg.trim().lowercase()
        if (clean.isBlank()) return null
        PACKAGE_BRANDS[clean]?.let { return it }
        // e.g. com.facebook.somethingelse, org.telegram.plus — a brand segment in the package.
        return clean.split('.').firstOrNull { it in BRANDS && it.length > 3 }
    }

    /** Pretty name for an app package ("com.instagram.android" → "Instagram"), "" if none. */
    fun appName(pkg: String): String {
        val clean = pkg.trim().lowercase()
        if (clean.isBlank()) return ""
        brandLabelForPackage(clean)?.let { BRANDS[it]?.let { b -> return b.pretty } }
        val skip = setOf("com", "org", "net", "io", "co", "app", "apps", "android", "mobile", "lite", "free", "client", "www", "me", "ai", "inc", "llc", "ltd", "pk")
        val parts = clean.split('.').filter { it.isNotBlank() && it !in skip }
        val pick = parts.maxByOrNull { it.length } ?: clean.substringAfterLast('.')
        return pick.replace('-', ' ').replace('_', ' ').split(' ')
            .joinToString(" ") { w -> w.replaceFirstChar { it.uppercase() } }
    }

    private fun prettyDomain(registrable: String): String {
        val label = registrable.substringBefore('.')
        if (label.isBlank() || label.all { it.isDigit() }) return registrable
        return label.replace('-', ' ').replace('_', ' ').split(' ')
            .joinToString(" ") { w -> w.replaceFirstChar { it.uppercase() } }
    }

    // ---------------- grouping

    /** Identity of one tile: a custom folder, a site/app group, or the misc bucket. */
    data class GroupId(
        val key: String,
        val name: String,
        /** Domain to fetch a favicon for, "" when there is none. */
        val domain: String = "",
        /** App package to take an icon from, "" when there is none. */
        val app: String = "",
        val customFolder: Boolean = false
    )

    data class PassGroup(val id: GroupId, val items: List<PassItem>) {
        val count: Int get() = items.size
    }

    private fun brandGroup(label: String): GroupId {
        val brand = BRANDS.getValue(label)
        return GroupId("brand:$label", brand.pretty, domain = brand.domain)
    }

    private fun domainGroup(hostOrDomain: String): GroupId? {
        val reg = registrableDomain(hostOrDomain)
        if (reg.isBlank() || !reg.contains('.')) return null
        brandLabelForDomain(reg)?.let { return brandGroup(it) }
        return GroupId("site:$reg", prettyDomain(reg), domain = reg)
    }

    private fun appGroup(pkg: String): GroupId? {
        val clean = pkg.trim().lowercase()
        if (clean.isBlank()) return null
        brandLabelForPackage(clean)?.let { return brandGroup(it).copy(app = clean) }
        return GroupId("app:$clean", appName(clean).ifBlank { clean }, app = clean)
    }

    private val DOMAIN_LIKE = Regex("""^[a-z0-9-]+(\.[a-z0-9-]+)+$""")

    /** Which tile an item belongs on. Custom folder first, then site, app, title, misc. */
    fun groupOf(item: PassItem): GroupId {
        customFolderOf(item).takeIf { it.isNotBlank() }?.let {
            return GroupId("folder:" + it.lowercase(), it, customFolder = true)
        }
        if (item.host.isNotBlank()) domainGroup(item.host)?.let { return it }
        if (item.appPackage.isNotBlank()) appGroup(item.appPackage)?.let { return it }
        val title = item.title.trim()
        if (title.isNotBlank()) {
            val lower = title.lowercase()
            if (DOMAIN_LIKE.matches(lower)) domainGroup(lower)?.let { return it }
            // "Facebook", "Google · me@gmail.com", "Instagram - login" → the brand tile.
            val head = lower.split(" - ", " | ", " · ", " – ", ":").first().trim()
            val label = BRANDS.keys.firstOrNull { it == head || BRANDS[it]?.pretty?.lowercase() == head }
            if (label != null) return brandGroup(label)
            return GroupId("title:" + lower.replace(Regex("\\s+"), " "), title)
        }
        return GroupId("misc", "Other logins")
    }

    /**
     * All tiles for a list of logins: custom folders first (including remembered empty
     * ones), then sites/apps A–Z, misc last. Entries inside a tile: favourites first.
     */
    fun groups(items: List<PassItem>, rememberedFolders: List<String> = emptyList()): List<PassGroup> {
        val ids = LinkedHashMap<String, GroupId>()
        val buckets = LinkedHashMap<String, MutableList<PassItem>>()
        folderNames(items, rememberedFolders).forEach { name ->
            val id = GroupId("folder:" + name.lowercase(), name, customFolder = true)
            ids[id.key] = id; buckets[id.key] = ArrayList()
        }
        items.forEach { item ->
            val id = groupOf(item)
            // Keep the first-seen display name (folder casing, title casing).
            if (id.key !in ids) ids[id.key] = id
            buckets.getOrPut(id.key) { ArrayList() }.add(item)
        }
        val order = compareBy<PassGroup> { g ->
            when { g.id.customFolder -> 0; g.id.key == "misc" -> 2; else -> 1 }
        }.thenBy { it.id.name.lowercase() }
        return buckets.entries.map { (key, list) ->
            PassGroup(ids.getValue(key), list.sortedWith(
                compareByDescending<PassItem> { it.favorite }
                    .thenBy { it.username.lowercase().ifBlank { it.title.lowercase() } }
            ))
        }.sortedWith(order)
    }

    // ---------------- security warnings

    /** Ids of weak (strength ≤ 1) and reused passwords, for warning dots and chips. */
    fun warnings(items: List<PassItem>): Pair<Set<String>, Set<String>> {
        val withPass = items.filter { it.password.isNotBlank() }
        val weak = withPass.filter { PassVault.strength(it.password) <= 1 }.map { it.id }.toSet()
        val reused = withPass.groupBy { it.password }.values.filter { it.size > 1 }
            .flatten().map { it.id }.toSet()
        return weak to reused
    }

    // ---------------- autofill matching

    /**
     * How well an item matches a login screen (0 = no match). Exact app and exact host
     * beat registrable-domain and brand matches, which beat title/package heuristics.
     */
    fun matchScore(item: PassItem, domain: String, pkg: String): Int {
        val cleanPkg = pkg.trim().lowercase()
        val reg = registrableDomain(domain)
        var score = 0
        if (cleanPkg.isNotBlank() && item.appPackage.equals(cleanPkg, true)) score = maxOf(score, 100)
        if (reg.isNotBlank() && item.host.isNotBlank()) {
            if (item.host.equals(domain.trim().lowercase().removePrefix("www."), true)) score = maxOf(score, 95)
            else if (registrableDomain(item.host) == reg) score = maxOf(score, 90)
        }
        // A custom folder must not hide an item from autofill, so match on the auto group.
        val itemGroup = groupOf(item.copy(folder = ""))
        if (itemGroup.key.startsWith("brand:")) {
            val screenBrand = brandLabelForDomain(reg) ?: brandLabelForPackage(cleanPkg)
            if (screenBrand != null && itemGroup.key == "brand:$screenBrand") score = maxOf(score, 85)
        }
        if (reg.isNotBlank()) {
            val label = reg.substringBefore('.')
            val title = item.title.trim().lowercase()
            if (title == label || title == reg) score = maxOf(score, 65)
        }
        if (cleanPkg.isNotBlank() && item.host.isNotBlank()) {
            val label = registrableDomain(item.host).substringBefore('.')
            val skip = setOf("com", "android", "app", "apps", "mobile", "google", "org", "net", "www", "lite", "free")
            if (label.length > 3 && cleanPkg.split('.').any { it == label && it !in skip }) score = maxOf(score, 55)
        }
        return score
    }
}
