package com.blacklabs.linkbin.keyboard

/** One key on the keyboard surface. [action] is a stable code the service understands. */
data class LkKey(
    val label: String,
    val action: String,              // char:<text> or a named action: shift, delete, space, enter, lang, sym, sym2, abc, emoji, clip, gif, voice, translate, vault, settings, hide, left, right, up, down, incognito, onehand
    val weight: Float = 1f,
    val hint: String = "",           // small corner hint (e.g. number on a letter key)
    val alternates: String = ""      // long-press popup characters, space separated
)

object LinkKeysLayouts {
    fun langName(code: String): String = when (code) {
        "en" -> "English"; "ur" -> "اردو"; "ar" -> "العربية"; "hi" -> "हिन्दी"; else -> code
    }
    fun isRtl(code: String): Boolean = code == "ur" || code == "ar"

    private fun chars(row: String, alternates: Map<Char, String> = emptyMap()): List<LkKey> =
        row.map { c -> LkKey(c.toString(), "char:$c", alternates = alternates[c] ?: "") }

    private val EN_ALT = mapOf(
        'a' to "à á â ä æ ã å ā", 'e' to "è é ê ë ē ė ę", 'i' to "ì í î ï ī", 'o' to "ò ó ô ö õ ø ō œ",
        'u' to "ù ú û ü ū", 'y' to "ý ÿ", 'n' to "ñ ń", 'c' to "ç ć č", 's' to "ß ś š ş",
        'z' to "ź ż ž", 'l' to "ł", 'd' to "ð", 'g' to "ğ", 'r' to "ř", 't' to "ţ ť"
    )

    /** Main letter rows for a language (without number/symbol/toolbar rows, added by the view). */
    fun letterRows(lang: String): List<List<LkKey>> = when (lang) {
        "ur" -> listOf(
            chars("قفغعہحجچ"),
            chars("شسیبلاتنمکگ"),
            listOf(LkKey("⇧", "shift", 1.4f)) + chars("ظطزرڑدڈؤژے") + listOf(LkKey("⌫", "delete", 1.4f))
        )
        "ar" -> listOf(
            chars("ضصثقفغعهخحجد"),
            chars("شسيبلاتنمكط"),
            listOf(LkKey("⇧", "shift", 1.4f)) + chars("ئءؤرلاىةوزظ") + listOf(LkKey("⌫", "delete", 1.4f))
        )
        "hi" -> listOf(
            chars("ौैाीूबहगदजड"),
            chars("ोे् िु परकतचट".replace(" ", "")),
            listOf(LkKey("⇧", "shift", 1.4f)) + chars("ँंःॆॊम नव ल स , .".replace(" ", "")) + listOf(LkKey("⌫", "delete", 1.4f))
        )
        else -> listOf(
            "qwertyuiop".mapIndexed { i, c -> LkKey(c.toString(), "char:$c", hint = ((i + 1) % 10).toString(), alternates = EN_ALT[c] ?: "") },
            chars("asdfghjkl", EN_ALT),
            listOf(LkKey("⇧", "shift", 1.5f)) + chars("zxcvbnm", EN_ALT) + listOf(LkKey("⌫", "delete", 1.5f))
        )
    }

    /** Shift layer for Urdu/Arabic/Hindi extra letters (English just uppercases). */
    fun shiftedRows(lang: String): List<List<LkKey>>? = when (lang) {
        "ur" -> listOf(
            chars("ٰٖٓٔٗ٘ٙٚٛ"),
            chars("ّْٰٖٓٔٗ٘ٙٚ"),
            listOf(LkKey("⇧", "shift", 1.4f)) + chars("ٰٖٓٔٗ٘ٙٚٛ") + listOf(LkKey("⌫", "delete", 1.4f))
        )
        "ar" -> listOf(
            chars("ًٌٍَُِّْٰٓ"),
            chars("ٱٲٳٴٵٶٷٸٺٻ"),
            listOf(LkKey("⇧", "shift", 1.4f)) + chars("ٹپچڃڄڅځڇڈ") + listOf(LkKey("⌫", "delete", 1.4f))
        )
        "hi" -> listOf(
            chars("ऑऐआ ई ऊ भ ङ घ ध झ ढ".replace(" ", "")),
            chars("ओएअइउ फ ऱ ख थ छ ठ".replace(" ", "")),
            listOf(LkKey("⇧", "shift", 1.4f)) + chars("ॐ ण  ळ  श  ष  ।".replace(" ", "")) + listOf(LkKey("⌫", "delete", 1.4f))
        )
        else -> null
    }

    fun symbolRows(page: Int): List<List<LkKey>> = if (page == 1) listOf(
        chars("1234567890"),
        listOf("@", "#", "$", "%", "&", "-", "+", "(", ")", "/").map { LkKey(it, "char:$it") },
        listOf(LkKey("=\\<", "sym2", 1.5f)) + listOf("*", "\"", "'", ":", ";", "!", "?").map { LkKey(it, "char:$it") } +
            listOf(LkKey("⌫", "delete", 1.5f))
    ) else listOf(
        chars("~`|^•√π÷×§∆"),
        listOf("€", "£", "¥", "₹", "₨", "¢", "°", "©", "®", "™").map { LkKey(it, "char:$it") },
        listOf(LkKey("?123", "sym", 1.5f)) + listOf("[", "]", "{", "}", "\\", "<", ">", "_", "=").map { LkKey(it, "char:$it") } +
            listOf(LkKey("⌫", "delete", 1.5f))
    )

    fun numberRow(): List<LkKey> = chars("1234567890")
    fun quickSymbolRow(): List<LkKey> =
        listOf("!", "?", ".", ",", "'", "\"", "-", ":", ";", "(", ")", "@", "#").map { LkKey(it, "char:$it") }
    fun arrowRow(): List<LkKey> = listOf(
        LkKey("⇤", "home"), LkKey("◀", "left"), LkKey("▲", "up"), LkKey("▼", "down"), LkKey("▶", "right"), LkKey("⇥", "end")
    )

    /** Bottom row. [mode] is abc|sym; space label shows the language like Gboard. */
    fun bottomRow(lang: String, mode: String, showLangKey: Boolean, enterLabel: String): List<LkKey> {
        val row = mutableListOf<LkKey>()
        row += if (mode == "sym") LkKey("ABC", "abc", 1.6f) else LkKey("?123", "sym", 1.6f)
        if (showLangKey) row += LkKey("🌐", "lang", 1f)
        row += LkKey(",", "char:,", 0.8f, alternates = "! ? ; :")
        row += LkKey(langName(lang), "space", 4.2f)
        row += LkKey(".", "char:.", 0.8f, alternates = "… · •")
        row += LkKey(enterLabel, "enter", 1.6f)
        return row
    }

    val EMOJI_CATEGORIES: List<Pair<String, String>> = listOf(
        "😀" to "😀 😁 😂 🤣 😊 😍 😘 😎 🤩 😇 🙂 🙃 😉 😌 😴 🤤 😷 🤒 🤕 🥳 😏 😬 🙄 😳 🥺 😢 😭 😱 😡 🤬 🤯 🥵 🥶 😈 👻 💀 🤖 🎃 😺 😸 😹 😻 😼 😽 🙀 😿 😾",
        "👍" to "👍 👎 👌 ✌️ 🤞 🤟 🤘 👊 ✊ 👏 🙌 👐 🤲 🙏 💪 🖐️ ✋ 🤚 👈 👉 👆 👇 ☝️ ✍️ 💅 🤳 👀 👁️ 👂 👃 👄 👅 🧠 🫀",
        "❤️" to "❤️ 🧡 💛 💚 💙 💜 🖤 🤍 🤎 💔 ❣️ 💕 💞 💓 💗 💖 💘 💝 💟 ☮️ ✝️ ☪️ 🕉️ ☸️ ✡️ 🔯 🪯 ☦️ 🛐 ⛎ ♈ ♉ ♊ ♋ ♌ ♍ ♎ ♏ ♐ ♑ ♒ ♓",
        "🐶" to "🐶 🐱 🐭 🐹 🐰 🦊 🐻 🐼 🐨 🐯 🦁 🐮 🐷 🐸 🐵 🙈 🙉 🙊 🐒 🐔 🐧 🐦 🦆 🦅 🦉 🦇 🐺 🐗 🐴 🦄 🐝 🐛 🦋 🐌 🐞 🐜 🦟 🦗 🕷️ 🐢 🐍 🦎 🐙 🦑 🦐 🦞 🦀 🐡 🐠 🐟 🐬 🐳 🐋 🦈 🐊 🐅 🐆 🦓 🦍 🐘 🦛 🦏 🐪 🐫 🦒 🦘 🐃 🐂 🐄 🐎 🐖 🐏 🐑 🦙 🐐 🦌 🐕 🐩 🐈 🐓 🦃 🦚 🦜 🦢 🦩 🕊️ 🐇 🦝 🦨 🦡 🦦 🦥 🐁 🐀 🐿️ 🦔 🌵 🎄 🌲 🌳 🌴 🌱 🌿 ☘️ 🍀 🎍 🎋 🍃 🍂 🍁 🍄 🌾 💐 🌷 🌹 🥀 🌺 🌸 🌼 🌻 🌞 🌝 🌛 🌜 🌚 🌕 🌖 🌗 🌘 🌑 🌒 🌓 🌔 🌙 🌎 🌍 🌏 🪐 💫 ⭐ 🌟 ✨ ⚡ ☄️ 💥 🔥 🌪️ 🌈 ☀️ 🌤️ ⛅ 🌥️ ☁️ 🌦️ 🌧️ ⛈️ 🌩️ 🌨️ ❄️ ☃️ ⛄ 🌬️ 💨 💧 💦 ☔ ☂️ 🌊 🌫️",
        "🍔" to "🍏 🍎 🍐 🍊 🍋 🍌 🍉 🍇 🍓 🫐 🍈 🍒 🍑 🥭 🍍 🥥 🥝 🍅 🍆 🥑 🥦 🥬 🥒 🌶️ 🫑 🌽 🥕 🫒 🧄 🧅 🥔 🍠 🥐 🥯 🍞 🥖 🥨 🧀 🥚 🍳 🧈 🥞 🧇 🥓 🥩 🍗 🍖 🦴 🌭 🍔 🍟 🍕 🫓 🥪 🥙 🧆 🌮 🌯 🫔 🥗 🥘 🫕 🥫 🍝 🍜 🍲 🍛 🍣 🍱 🥟 🦪 🍤 🍙 🍚 🍘 🍥 🥠 🥮 🍢 🍡 🍧 🍨 🍦 🥧 🧁 🍰 🎂 🍮 🍭 🍬 🍫 🍿 🍩 🍪 🌰 🥜 🍯 🥛 🍼 ☕ 🍵 🧃 🥤 🧋 🍶 🍺 🍻 🥂 🍷 🥃 🍸 🍹 🧉 🍾 🧊 🥄 🍴 🍽️ 🥣 🥡 🥢 🧂",
        "⚽" to "⚽ 🏀 🏈 ⚾ 🥎 🎾 🏐 🏉 🥏 🎱 🪀 🏓 🏸 🏒 🏑 🥍 🏏 🪃 🥅 ⛳ 🪁 🏹 🎣 🤿 🥊 🥋 🎽 🛹 🛼 🛷 ⛸️ 🥌 🎿 ⛷️ 🏂 🪂 🏋️ 🤼 🤸 ⛹️ 🤺 🤾 🏌️ 🏇 🧘 🏄 🏊 🤽 🚣 🧗 🚵 🚴 🏆 🥇 🥈 🥉 🏅 🎖️ 🏵️ 🎗️ 🎫 🎟️ 🎪 🤹 🎭 🩰 🎨 🎬 🎤 🎧 🎼 🎹 🥁 🪘 🎷 🎺 🪗 🎸 🪕 🎻 🎲 ♟️ 🎯 🎳 🎮 🎰 🧩",
        "🚗" to "🚗 🚕 🚙 🚌 🚎 🏎️ 🚓 🚑 🚒 🚐 🛻 🚚 🚛 🚜 🦯 🦽 🦼 🛴 🚲 🛵 🏍️ 🛺 🚨 🚔 🚍 🚘 🚖 🚡 🚠 🚟 🚃 🚋 🚞 🚝 🚄 🚅 🚈 🚂 🚆 🚇 🚊 🚉 ✈️ 🛫 🛬 🛩️ 💺 🛰️ 🚀 🛸 🚁 🛶 ⛵ 🚤 🛥️ 🛳️ ⛴️ 🚢 ⚓ 🪝 ⛽ 🚧 🚦 🚥 🗺️ 🗿 🗽 🗼 🏰 🏯 🏟️ 🎡 🎢 🎠 ⛲ ⛱️ 🏖️ 🏝️ 🏜️ 🌋 ⛰️ 🏔️ 🗻 🏕️ ⛺ 🏠 🏡 🏘️ 🏚️ 🏗️ 🏭 🏢 🏬 🏣 🏤 🏥 🏦 🏨 🏪 🏫 🏩 💒 🏛️ ⛪ 🕌 🕍 🛕 🕋 ⛩️",
        "💡" to "⌚ 📱 📲 💻 ⌨️ 🖥️ 🖨️ 🖱️ 🖲️ 🕹️ 🗜️ 💽 💾 💿 📀 📼 📷 📸 📹 🎥 📽️ 🎞️ 📞 ☎️ 📟 📠 📺 📻 🎙️ 🎚️ 🎛️ 🧭 ⏱️ ⏲️ ⏰ 🕰️ ⌛ ⏳ 📡 🔋 🪫 🔌 💡 🔦 🕯️ 🪔 🧯 🛢️ 💸 💵 💴 💶 💷 🪙 💰 💳 💎 ⚖️ 🪜 🧰 🔧 🔨 ⚒️ 🛠️ ⛏️ 🪚 🔩 ⚙️ 🪤 🧱 ⛓️ 🧲 🔫 💣 🧨 🪓 🔪 🗡️ ⚔️ 🛡️ 🚬 ⚰️ 🪦 ⚱️ 🏺 🔮 📿 🧿 💈 ⚗️ 🔭 🔬 🕳️ 🩹 🩺 💊 💉 🩸 🧬 🦠 🧫 🧪 🌡️ 🧹 🪠 🧺 🧻 🚽 🚰 🚿 🛁 🛀 🧼 🪥 🪒 🧽 🪣 🧴 🛎️ 🔑 🗝️ 🚪 🪑 🛋️ 🛏️ 🧸 🪆 🖼️ 🪞 🪟 🛍️ 🛒 🎁 🎈 🎏 🎀 🪄 🪅 🎊 🎉 🎎 🏮 🎐 🧧 ✉️ 📩 📨 📧 💌 📥 📤 📦 🏷️ 📪 📫 📬 📭 📮 📯 📜 📃 📄 📑 🧾 📊 📈 📉 🗒️ 🗓️ 📆 📅 🗑️ 📇 🗃️ 🗳️ 🗄️ 📋 📁 📂 🗂️ 🗞️ 📰 📓 📔 📒 📕 📗 📘 📙 📚 📖 🔖 🧷 🔗 📎 🖇️ 📐 📏 🧮 📌 📍 ✂️ 🖊️ 🖋️ ✒️ 🖌️ 🖍️ 📝 ✏️ 🔍 🔎 🔏 🔐 🔒 🔓"
    )

    /** Kaomoji / text-art stickers (the honest offline alternative to a GIF service). */
    val KAOMOJI = listOf(
        "¯\\_(ツ)_/¯", "(╯°□°)╯︵ ┻━┻", "┬─┬ ノ( ゜-゜ノ)", "( ͡° ͜ʖ ͡°)", "ʕ•ᴥ•ʔ", "(◕‿◕)",
        "(≧◡≦)", "(✿◠‿◠)", "(─‿‿─)", "(◡‿◡✿)", "ヽ(・∀・)ﾉ", "(ﾉ◕ヮ◕)ﾉ*:･ﾟ✧",
        "(づ｡◕‿‿◕｡)づ", "(っ˘ڡ˘ς)", "(¬_¬)", "(ಠ_ಠ)", "(¬‿¬)", "(ᵔᴥᵔ)",
        "ʕ•́ᴥ•̀ʔっ", "(=^･ω･^=)", "ฅ^•ﻌ•^ฅ", "(•_•)", "( •_•)>⌐■-■", "(⌐■_■)",
        "ᕙ(⇀‸↼‶)ᕗ", "(ง'̀-'́)ง", "(╬ಠ益ಠ)", "(；一_一)", "(눈_눈)", "(◣_◢)",
        "♪┏(・o･)┛♪", "ヾ(⌐■_■)ノ♪", "(~˘▾˘)~", "〜(꒪꒳꒪)〜", "( ˘ ³˘)♥", "(´ε｀ )♡",
        "(づ￣ ³￣)づ", "♡( ◡‿◡ )", "(◕‿◕)♡", "✧･ﾟ: *✧･ﾟ:*", "☆*:.｡.o(≧▽≦)o.｡.:*☆", "٩(◕‿◕｡)۶"
    )
}
