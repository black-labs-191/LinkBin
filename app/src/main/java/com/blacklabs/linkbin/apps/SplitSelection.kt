package com.blacklabs.linkbin.apps

/** What a split APK inside a bundle is for, judged from its name and manifest split name. */
enum class SplitKind { BASE, ABI, DENSITY, LANGUAGE, FEATURE, CONFIG, OTHER }

internal val ABI_TOKENS = listOf("arm64_v8a", "armeabi_v7a", "armeabi", "x86_64", "x86", "mips64", "mips", "riscv64")

internal val DENSITY_TOKENS = mapOf(
    "ldpi" to 120, "mdpi" to 160, "tvdpi" to 213, "hdpi" to 240,
    "xhdpi" to 320, "xxhdpi" to 480, "xxxhdpi" to 640
)

/** Language qualifiers seen in config splits (config.en, split_config.pt_rBR, config.b+zh+Hans …). */
private val LANGUAGE_TOKENS = setOf(
    "af", "am", "ar", "as", "az", "be", "bg", "bn", "bs", "ca", "cs", "da", "de", "el", "en", "es",
    "et", "eu", "fa", "fi", "fil", "fr", "gl", "gu", "hi", "hr", "hu", "hy", "in", "id", "is", "it",
    "iw", "he", "ja", "ka", "kk", "km", "kn", "ko", "ky", "lo", "lt", "lv", "mk", "ml", "mn", "mr",
    "ms", "my", "nb", "ne", "nl", "no", "or", "pa", "pl", "pt", "ro", "ru", "si", "sk", "sl", "sq",
    "sr", "sv", "sw", "ta", "te", "th", "tl", "tr", "uk", "ur", "uz", "vi", "zh", "zu"
)

/** The last qualifier of a split file name: config.arm64_v8a.apk -> arm64_v8a, split_config.en.apk -> en. */
internal fun splitQualifier(path: String): String =
    path.substringAfterLast('/').lowercase().removeSuffix(".apk")
        .substringAfterLast('.')
        .replace("arm64-v8a", "arm64_v8a").replace("armeabi-v7a", "armeabi_v7a")
        .substringAfterLast('-')

private fun isLanguageQualifier(q: String): Boolean {
    val base = q.substringBefore('_').substringBefore('+')
    return base in LANGUAGE_TOKENS || q.startsWith("b+")
}

/**
 * Classifies one APK entry. [splitName] is the manifest split name when the APK was parsed
 * (null/blank for a base APK, "config.arm64_v8a" style for config splits, the feature name
 * for dynamic-feature splits); the file name is the fallback when parsing failed.
 */
fun classifySplit(entryName: String, splitName: String?): Pair<SplitKind, String?> {
    val file = entryName.substringAfterLast('/').lowercase()
    val q = splitQualifier(entryName)
    val sn = splitName?.lowercase()?.trim().orEmpty()
    return when {
        file in setOf("base.apk", "base-master.apk", "master.apk") -> SplitKind.BASE to null
        q in ABI_TOKENS || sn.substringAfterLast('.') in ABI_TOKENS ->
            SplitKind.ABI to (if (q in ABI_TOKENS) q else sn.substringAfterLast('.'))
        q in DENSITY_TOKENS || sn.substringAfterLast('.') in DENSITY_TOKENS ->
            SplitKind.DENSITY to (if (q in DENSITY_TOKENS) q else sn.substringAfterLast('.'))
        isLanguageQualifier(q) && (file.contains("config") || sn.startsWith("config.")) ->
            SplitKind.LANGUAGE to q
        sn.isNotEmpty() && !sn.startsWith("config.") -> SplitKind.FEATURE to splitName
        file.startsWith("split_") && !file.startsWith("split_config") ->
            SplitKind.FEATURE to file.removePrefix("split_").removeSuffix(".apk").substringBefore('.')
        file.contains("config") || sn.startsWith("config.") -> SplitKind.CONFIG to q
        sn.isEmpty() && splitName != null -> SplitKind.BASE to null
        else -> SplitKind.OTHER to q.ifBlank { null }
    }
}

/** Human label for a split kind + qualifier, e.g. "Processor · arm64-v8a". */
fun splitKindLabel(kind: SplitKind, qualifier: String?): String = when (kind) {
    SplitKind.BASE -> "Base app"
    SplitKind.ABI -> "Processor · " + (qualifier?.replace('_', '-') ?: "native code")
    SplitKind.DENSITY -> "Screen density · " + (qualifier?.uppercase() ?: "")
    SplitKind.LANGUAGE -> "Language · " + (qualifier?.uppercase() ?: "")
    SplitKind.FEATURE -> "Feature · " + (qualifier ?: "")
    SplitKind.CONFIG -> "Configuration" + (qualifier?.let { " · $it" } ?: "")
    SplitKind.OTHER -> "Split" + (qualifier?.let { " · $it" } ?: "")
}

/** Select one CPU and density variant per module. Android validates manifests and signers. */
internal fun selectParts(entries: List<String>, supported: List<String>, dpi: Int): List<String> {
    val apks = entries.filter { it.endsWith(".apk", true) }
    require(apks.isNotEmpty()) { "No APK files in this archive" }
    val splits = apks.filter { it.startsWith("splits/") }
    val candidates = if (splits.isNotEmpty()) splits else apks
    require(candidates.distinct().size == candidates.size) { "Duplicate APK entries in archive" }
    val groups = candidates.groupBy {
        val name = it.substringAfterLast('/').lowercase().removeSuffix(".apk")
        when {
            ".config." in name -> name.substringBefore(".config.")
            name.startsWith("config.") -> "base"
            else -> name.substringBeforeLast('-')
        }
    }
    val chosen = mutableSetOf<String>()
    for (group in groups.values) {
        val variants = group.map(::splitQualifier)
        val cpu = supported.map { it.replace('-', '_') }.firstOrNull { it in variants }
        require(cpu != null || variants.none { it in ABI_TOKENS }) { "No matching processor split for this phone" }
        val density = variants.filter { it in DENSITY_TOKENS }.minByOrNull { kotlin.math.abs(DENSITY_TOKENS.getValue(it) - dpi) }
        chosen += group.filter { path ->
            val key = splitQualifier(path)
            when (key) {
                in ABI_TOKENS -> key == cpu
                in DENSITY_TOKENS -> key == density
                else -> true
            }
        }
    }
    return candidates.filter { it in chosen }
        .sortedBy { if (it.substringAfterLast('/') in listOf("base.apk", "base-master.apk")) 0 else 1 }
}

/**
 * Like [selectParts] but never throws: on a bundle this phone cannot fully match it returns a
 * best-effort selection (base + language/feature/config + closest density, no wrong-ABI split)
 * plus the reason, so the installer can show the parts and explain instead of just failing.
 */
internal fun autoSelectParts(entries: List<String>, supported: List<String>, dpi: Int): Pair<List<String>, String?> {
    return try {
        selectParts(entries, supported, dpi) to null
    } catch (e: Exception) {
        val apks = entries.filter { it.endsWith(".apk", true) }
        val splits = apks.filter { it.startsWith("splits/") }
        val candidates = (if (splits.isNotEmpty()) splits else apks).distinct()
        val cpu = supported.map { it.replace('-', '_') }.toSet()
        val density = candidates.map(::splitQualifier).filter { it in DENSITY_TOKENS }
            .minByOrNull { kotlin.math.abs(DENSITY_TOKENS.getValue(it) - dpi) }
        val chosen = candidates.filter { path ->
            val key = splitQualifier(path)
            when (key) {
                in ABI_TOKENS -> key in cpu
                in DENSITY_TOKENS -> key == density
                else -> true
            }
        }.sortedBy { if (it.substringAfterLast('/') in listOf("base.apk", "base-master.apk")) 0 else 1 }
        chosen to (e.message ?: "This bundle does not fully match this phone")
    }
}
