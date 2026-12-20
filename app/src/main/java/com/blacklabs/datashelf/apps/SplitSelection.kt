package com.blacklabs.datashelf.apps

/** Select one CPU and density variant per module. Android validates manifests and signers. */
internal fun selectParts(entries: List<String>, supported: List<String>, dpi: Int): List<String> {
    val apks = entries.filter { it.endsWith(".apk", true) }
    require(apks.isNotEmpty()) { "No APK files in this archive" }
    val splits = apks.filter { it.startsWith("splits/") }
    val candidates = if (splits.isNotEmpty()) splits else apks
    require(candidates.distinct().size == candidates.size) { "Duplicate APK entries in archive" }
    val abis = listOf("arm64_v8a", "armeabi_v7a", "armeabi", "x86_64", "x86", "mips64", "mips", "riscv64")
    val densities = mapOf("ldpi" to 120, "mdpi" to 160, "tvdpi" to 213, "hdpi" to 240,
        "xhdpi" to 320, "xxhdpi" to 480, "xxxhdpi" to 640)
    fun qualifier(path: String) = path.substringAfterLast('/').lowercase().removeSuffix(".apk")
        .substringAfterLast('.').replace("arm64-v8a", "arm64_v8a").replace("armeabi-v7a", "armeabi_v7a").substringAfterLast('-')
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
        val variants = group.map(::qualifier)
        val cpu = supported.map { it.replace('-', '_') }.firstOrNull { it in variants }
        require(cpu != null || variants.none { it in abis }) { "No matching processor split for this phone" }
        val density = variants.filter { it in densities }.minByOrNull { kotlin.math.abs(densities.getValue(it) - dpi) }
        chosen += group.filter { path ->
            val key = qualifier(path)
            when (key) {
                in abis -> key == cpu
                in densities -> key == density
                else -> true
            }
        }
    }
    return candidates.filter { it in chosen }.sortedBy { if (it.substringAfterLast('/') in listOf("base.apk","base-master.apk")) 0 else 1 }
}
