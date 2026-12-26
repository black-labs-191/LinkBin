package com.blacklabs.linkbin.clone

import java.io.ByteArrayOutputStream

/**
 * Patches a binary AndroidManifest.xml (AXML) so the same APK can install
 * side by side under a different package name. Used for the base APK and for
 * every split APK of a split app: base and splits must all move to the clone
 * package together, while each split keeps its own split name.
 *
 * How it works: the file is a header chunk followed by a string pool chunk,
 * an optional resource map, then namespace / element chunks. Attribute values
 * that are strings point into the pool by index. Instead of editing pool
 * entries in place (an entry can be shared by unrelated attributes, and a
 * longer replacement would not fit), new values are appended to the pool,
 * the pool is rebuilt from scratch (UTF-8 and UTF-16 pools both handled,
 * style spans preserved), and only the attributes that must change are
 * repointed at the new entries. Everything else is copied byte for byte, so
 * a longer or shorter clone package name is equally safe.
 *
 * Attributes rewritten:
 *  - manifest/@package                     -> the clone package (required,
 *                                             in the base and in every split)
 *  - manifest/@sharedUserId (+ label)      -> removed; a clone has its own
 *                                             uid and a different signature,
 *                                             so keeping it would fail install
 *  - application/@label, launcher          -> the clone name, but only when the
 *    activity/@label                          label is a literal string and a
 *                                             label was passed (base only). A
 *                                             resource reference (@string/...)
 *                                             is left alone and reported; the
 *                                             launcher activity's label is the
 *                                             one Android shows, so it decides
 *                                             whether the rename applied.
 *  - component class names                 -> relative names (".MainActivity"
 *    (activity/service/receiver/provider/     or "MainActivity") are expanded
 *     application/@name, @targetActivity,     against the ORIGINAL package.
 *     @backupAgent, ...)                      Android resolves them against
 *                                             manifest/@package, so leaving
 *                                             them relative would point the
 *                                             clone at classes that do not
 *                                             exist under its new package.
 *  - provider/@authorities                 -> every authority the app defines
 *                                             moves: one equal to, or under,
 *                                             the old package moves under the
 *                                             clone package keeping its suffix;
 *                                             any other authority (for example
 *                                             com.facebook.app.FacebookContent-
 *                                             Provider<id>) is prefixed with
 *                                             the clone package. Android allows
 *                                             an authority to be owned by one
 *                                             app only, so keeping any of them
 *                                             would fail with a conflicting-
 *                                             provider error next to the original.
 *  - permission definitions                -> every permission, permission-tree
 *    (permission, permission-tree/group)     and permission-group the app
 *                                             defines moves the same way;
 *                                             defining the same permission as
 *                                             the original under a different
 *                                             signature fails the install.
 *  - permission references                 -> uses-permission[-sdk-23/-m]/@name,
 *    (@permission/@readPermission/           @permission/@readPermission/
 *     @writePermission/@permissionGroup)     @writePermission/@permissionGroup
 *                                             follow the definitions above when
 *                                             they name a permission this app
 *                                             defines, or one under the old
 *                                             package. Permissions belonging to
 *                                             Android or other apps are untouched.
 *  - meta-data/@value, property/@value     -> an exact match with a renamed
 *                                             authority/permission (passed in
 *                                             via extraValueRenames, collected
 *                                             across the whole split set), or
 *                                             with the old package itself, moves.
 *  - @targetPackage, @taskAffinity,
 *    @process (absolute forms)            -> moved under the clone package
 *
 * Elements removed:
 *  - meta-data com.android.stamp.source / com.android.stamp.type /
 *    com.android.vending.derived.apk.id   -> Play distribution stamps. The
 *                                             stamp certificate file is stripped
 *                                             and the clone is re-signed, so
 *                                             keeping a stamp that no longer
 *                                             matches would be a false claim.
 *  - original-package, adopt-permissions  -> package-rename history of the
 *                                             original; a clone must not adopt
 *                                             the original's permissions or name.
 *
 * Deliberately preserved (multi-split clone):
 *  - manifest/@split, @splitTypes, @requiredSplitTypes and
 *    application/@isSplitRequired         -> they describe which splits exist
 *                                             and which are required. The clone
 *                                             installs exactly the split set the
 *                                             original uses on this phone, in one
 *                                             session, so they stay accurate.
 *  - meta-data com.android.vending.splits -> points at the split list resource;
 *                                             split names are unchanged, so the
 *                                             list is still correct and split
 *                                             loading code may read it.
 *
 * Merged single-APK clone (stripSplits = true, see SplitMerger): the base
 * manifest must stop claiming splits exist, or Android would demand the
 * missing split set at install time. So manifest/@split, @splitTypes and
 * @requiredSplitTypes, application/@isSplitRequired (typed boolean
 * included), <uses-split> elements and the com.android.vending.splits /
 * com.android.dynamic.apk.fused.modules meta-data are removed. Everything
 * else above still applies.
 *  - class names (activity/@name, application/@name, meta-data/@name keys,
 *    intent action/category names)        -> the dex code still lives under the
 *                                             original names and looks these up
 *                                             by the original strings.
 *  - queries/package/@name                -> still names the original/companion
 *                                             apps the clone may need to see.
 */
object AxmlPatch {

    class PatchException(message: String) : Exception(message)

    data class Result(
        val bytes: ByteArray,
        /** True when application/@label was a literal string and now shows the clone name. */
        val labelApplied: Boolean,
        /** How many provider authorities were moved under the clone package. */
        val authoritiesPatched: Int,
        /** True when a sharedUserId attribute was dropped. */
        val sharedUserIdRemoved: Boolean,
        /** Split name from manifest/@split, or null for a base APK. */
        val splitName: String? = null,
        /** How many defined permissions / permission references were renamed. */
        val permissionsPatched: Int = 0,
        /** Meta-data elements removed (Play stamps), by name. */
        val metaDataRemoved: List<String> = emptyList(),
        /** How many meta-data/property values were moved to a renamed authority/permission. */
        val metaValuesPatched: Int = 0,
        /** application/@isSplitRequired when present. */
        val isSplitRequired: Boolean? = null,
        /** manifest/@requiredSplitTypes when present. */
        val requiredSplitTypes: String? = null,
        /** Split attributes/elements removed in stripSplits (merged) mode. */
        val strippedSplitAttrs: List<String> = emptyList()
    )

    /** What [inspect] reads out of a manifest without changing it. */
    data class Info(
        val packageName: String?,
        /** Normalised split name: null for a base APK (no @split, blank, or "base"). */
        val splitName: String?,
        val splitTypes: String?,
        val requiredSplitTypes: String?,
        val isSplitRequired: Boolean?,
        /** Every provider authority defined in this manifest. */
        val authorities: Set<String>,
        /** Every permission / permission-tree / permission-group defined here. */
        val definedPermissions: Set<String>,
        val metaDataNames: Set<String>,
        val hasSharedUserId: Boolean
    )

    private const val CHUNK_STRING_POOL = 0x0001
    private const val CHUNK_START_ELEMENT = 0x0102
    private const val CHUNK_END_ELEMENT = 0x0103
    private const val TYPE_STRING = 0x03
    private const val TYPE_BOOLEAN = 0x12
    private const val POOL_UTF8_FLAG = 0x100

    private val DEFINED_PERMISSION_ELEMENTS = setOf(
        "permission", "permission-tree", "permission-group"
    )
    private val USES_PERMISSION_ELEMENTS = setOf(
        "uses-permission", "uses-permission-sdk-23", "uses-permission-sdk-m"
    )
    private val PERMISSION_ATTRIBUTES = setOf(
        "permission", "readPermission", "writePermission", "permissionGroup"
    )
    /** Play distribution stamp meta-data; see the class doc. */
    private val DROP_META_DATA = setOf(
        "com.android.stamp.source",
        "com.android.stamp.type",
        "com.android.vending.derived.apk.id"
    )
    /** Package-rename history elements; see the class doc. */
    private val DROP_ELEMENTS = setOf("original-package", "adopt-permissions")
    /** Split meta-data removed only in stripSplits (merged) mode. */
    private val DROP_META_DATA_SPLIT = setOf(
        "com.android.vending.splits",
        "com.android.dynamic.apk.fused.modules"
    )
    /** manifest attributes removed only in stripSplits (merged) mode. */
    private val SPLIT_MANIFEST_ATTRIBUTES = setOf(
        "split", "splitTypes", "requiredSplitTypes"
    )
    /** (element, attribute) pairs whose value is a component class name. */
    private val CLASS_NAME_ATTRIBUTES = setOf(
        "application" to "name",
        "application" to "backupAgent",
        "application" to "manageSpaceActivity",
        "application" to "zygotePreloadName",
        "application" to "appComponentFactory",
        "activity" to "name",
        "activity" to "parentActivityName",
        "activity-alias" to "name",
        "activity-alias" to "targetActivity",
        "service" to "name",
        "receiver" to "name",
        "provider" to "name",
        "instrumentation" to "name"
    )
    private const val ACTION_MAIN = "android.intent.action.MAIN"
    private const val CATEGORY_LAUNCHER = "android.intent.category.LAUNCHER"

    /** Expands a relative class name against [oldPackage]; null when already qualified. */
    internal fun expandClassName(value: String, oldPackage: String): String? = when {
        value.startsWith(".") -> oldPackage + value
        value.isNotEmpty() && '.' !in value -> "$oldPackage.$value"
        else -> null
    }

    private class Chunk(val offset: Int, val type: Int, val headerSize: Int, val size: Int)

    private class Pool(
        val strings: List<String>,
        val utf8: Boolean,
        val styleOffsets: List<Int>,
        val styleBytes: ByteArray
    )

    private class Parsed(val chunks: List<Chunk>, val pool: Pool)

    private class Attr(
        val index: Int,
        val name: String,
        /** String value (raw, else typed string), or null for resource/typed values. */
        val value: String?,
        val dataType: Int,
        val data: Int
    )

    /** Reads package, split name, authorities and defined permissions out of a manifest. */
    fun inspect(manifest: ByteArray): Info {
        val parsed = parse(manifest)
        var packageName: String? = null
        var rawSplit: String? = null
        var splitTypes: String? = null
        var requiredSplitTypes: String? = null
        var isSplitRequired: Boolean? = null
        var hasSharedUserId = false
        val authorities = LinkedHashSet<String>()
        val definedPermissions = LinkedHashSet<String>()
        val metaDataNames = LinkedHashSet<String>()
        for (chunk in parsed.chunks) {
            if (chunk.type != CHUNK_START_ELEMENT) continue
            val element = elementName(manifest, parsed.pool.strings, chunk) ?: continue
            for (attr in attributes(manifest, parsed.pool.strings, chunk)) {
                when {
                    element == "manifest" && attr.name == "package" -> packageName = attr.value
                    element == "manifest" && attr.name == "split" -> rawSplit = attr.value
                    element == "manifest" && attr.name == "splitTypes" -> splitTypes = attr.value
                    element == "manifest" && attr.name == "requiredSplitTypes" ->
                        requiredSplitTypes = attr.value
                    element == "manifest" && attr.name == "sharedUserId" -> hasSharedUserId = true
                    element == "application" && attr.name == "isSplitRequired" ->
                        isSplitRequired = booleanValue(attr)
                    element == "provider" && attr.name == "authorities" ->
                        attr.value?.split(';')?.map { it.trim() }
                            ?.filter { it.isNotEmpty() }?.let { authorities.addAll(it) }
                    element in DEFINED_PERMISSION_ELEMENTS && attr.name == "name" ->
                        attr.value?.let { definedPermissions.add(it) }
                    element == "meta-data" && attr.name == "name" ->
                        attr.value?.let { metaDataNames.add(it) }
                }
            }
        }
        return Info(
            packageName = packageName,
            splitName = normaliseSplitName(rawSplit),
            splitTypes = splitTypes,
            requiredSplitTypes = requiredSplitTypes,
            isSplitRequired = isSplitRequired,
            authorities = authorities,
            definedPermissions = definedPermissions,
            metaDataNames = metaDataNames,
            hasSharedUserId = hasSharedUserId
        )
    }

    /**
     * Renames [oldPackage] to [newPackage] in one manifest (base or split).
     *
     * [newLabel] is applied to a literal application label; pass null for
     * splits so only the base carries the clone name.
     * [extraValueRenames] maps exact authority/permission strings collected
     * across the whole split set to their clone names, so references in a
     * different split (meta-data values, uses-permission, ...) follow the
     * definition even when the name is not under the old package.
     * [expectedSplitName] when non-null is the split name this file must
     * declare ("" for the base); a mismatch means the set changed under us
     * and is refused instead of installing a mismatched set.
     * [stripSplits] is for the merged single-APK path: split attributes,
     * <uses-split> and split meta-data are removed from the (base) manifest
     * so Android installs it as one ordinary APK. The expected-split check
     * still runs against the manifest as found, before stripping.
     */
    fun patch(
        manifest: ByteArray,
        oldPackage: String,
        newPackage: String,
        newLabel: String?,
        extraValueRenames: Map<String, String> = emptyMap(),
        expectedSplitName: String? = null,
        stripSplits: Boolean = false
    ): Result {
        if (oldPackage == newPackage) {
            throw PatchException("The clone package is the same as the original package")
        }
        val parsed = parse(manifest)
        val chunks = parsed.chunks
        val pool = parsed.pool
        val strings = pool.strings

        fun moved(value: String): String? = when {
            value == oldPackage -> newPackage
            value.startsWith("$oldPackage.") -> newPackage + value.substring(oldPackage.length)
            else -> null
        }
        // A name the app itself defines must move even when it is not under
        // the old package, or it would collide with the original's definition.
        fun movedDefined(value: String): String =
            extraValueRenames[value] ?: moved(value) ?: "$newPackage.$value"

        // Elements removed wholesale (Play stamps, package-rename history):
        // mark the start chunk through its matching end chunk.
        val droppedChunks = HashSet<Int>()
        val metaDataRemoved = ArrayList<String>()
        val strippedSplitAttrs = ArrayList<String>()
        for ((index, chunk) in chunks.withIndex()) {
            if (chunk.type != CHUNK_START_ELEMENT || index in droppedChunks) continue
            val element = elementName(manifest, strings, chunk) ?: continue
            val dropName = when {
                element in DROP_ELEMENTS -> element
                stripSplits && element == "uses-split" -> element
                element == "meta-data" -> attributes(manifest, strings, chunk)
                    .firstOrNull { it.name == "name" }?.value
                    ?.takeIf {
                        it in DROP_META_DATA || (stripSplits && it in DROP_META_DATA_SPLIT)
                    }
                else -> null
            } ?: continue
            if (stripSplits && (element == "uses-split" || dropName in DROP_META_DATA_SPLIT)) {
                strippedSplitAttrs.add(
                    if (element == "uses-split") "<uses-split>" else "meta-data $dropName"
                )
            }
            var depth = 0
            var end = -1
            for (j in index until chunks.size) {
                when (chunks[j].type) {
                    CHUNK_START_ELEMENT -> depth++
                    CHUNK_END_ELEMENT -> {
                        depth--
                        if (depth == 0) {
                            end = j
                            break
                        }
                    }
                }
            }
            if (end < 0) {
                throw PatchException("AndroidManifest.xml has an unclosed <$element> element")
            }
            for (j in index..end) droppedChunks.add(j)
            if (element == "meta-data") metaDataRemoved.add(dropName)
        }

        // Pre-pass: which activities are launcher entries, and whether the
        // labels Android would show are literal strings (patchable) or
        // resource references (not patchable here). The launcher activity's
        // label wins over the application's, so it decides labelApplied.
        class Frame(
            val chunkIndex: Int,
            val element: String,
            val labelPresent: Boolean,
            val labelLiteral: Boolean
        ) {
            var hasMainAction = false
            var hasLauncherCategory = false
            var isLauncher = false
        }
        val frames = ArrayList<Frame>()
        val stack = ArrayList<Frame>()
        for ((index, chunk) in chunks.withIndex()) {
            if (index in droppedChunks) continue
            when (chunk.type) {
                CHUNK_START_ELEMENT -> {
                    val element = elementName(manifest, strings, chunk) ?: continue
                    val attrs = attributes(manifest, strings, chunk)
                    val label = attrs.firstOrNull { it.name == "label" }
                    val frame = Frame(
                        index, element,
                        labelPresent = label != null,
                        labelLiteral = label?.value != null
                    )
                    val parent = stack.lastOrNull()
                    if (parent?.element == "intent-filter") {
                        val nameValue = attrs.firstOrNull { it.name == "name" }?.value
                        if (element == "action" && nameValue == ACTION_MAIN) {
                            parent.hasMainAction = true
                        }
                        if (element == "category" && nameValue == CATEGORY_LAUNCHER) {
                            parent.hasLauncherCategory = true
                        }
                    }
                    frames.add(frame)
                    stack.add(frame)
                }
                CHUNK_END_ELEMENT -> {
                    if (stack.isEmpty()) continue
                    val frame = stack.removeAt(stack.size - 1)
                    if (frame.element == "intent-filter" &&
                        frame.hasMainAction && frame.hasLauncherCategory
                    ) {
                        stack.lastOrNull()
                            ?.takeIf { it.element == "activity" || it.element == "activity-alias" }
                            ?.isLauncher = true
                    }
                }
            }
        }
        val launcherFrames = frames.filter { it.isLauncher }
        val launcherChunks = launcherFrames.map { it.chunkIndex }.toSet()
        val applicationFrame = frames.firstOrNull { it.element == "application" }

        // chunk offset -> list of (attribute index, new value); null value = drop the attribute
        val attrPatches = HashMap<Int, MutableList<Pair<Int, String?>>>()
        var packageDone = false
        var foundPackage: String? = null
        var rawSplit: String? = null
        var requiredSplitTypes: String? = null
        var isSplitRequired: Boolean? = null
        var authoritiesPatched = 0
        var permissionsPatched = 0
        var metaValuesPatched = 0
        var sharedUserIdRemoved = false

        for ((chunkIndex, chunk) in chunks.withIndex()) {
            if (chunk.type != CHUNK_START_ELEMENT || chunkIndex in droppedChunks) continue
            val element = elementName(manifest, strings, chunk) ?: continue
            for (attr in attributes(manifest, strings, chunk)) {
                val name = attr.name
                // Typed values that carry split information, read before the
                // string-only rewriting below skips them.
                if (element == "application" && name == "isSplitRequired") {
                    isSplitRequired = booleanValue(attr)
                }
                if (element == "manifest" && name == "split") rawSplit = attr.value
                if (element == "manifest" && name == "requiredSplitTypes") {
                    requiredSplitTypes = attr.value
                }
                // Attribute removals happen regardless of value type:
                // isSplitRequired is a typed boolean with no string value.
                val dropAttr = when {
                    element == "manifest" &&
                        (name == "sharedUserId" || name == "sharedUserLabel") -> true
                    stripSplits && element == "manifest" &&
                        name in SPLIT_MANIFEST_ATTRIBUTES -> true
                    stripSplits && element == "application" &&
                        name == "isSplitRequired" -> true
                    else -> false
                }
                if (dropAttr) {
                    attrPatches.getOrPut(chunk.offset) { ArrayList() }
                        .add(attr.index to null)
                    if (name == "sharedUserId") sharedUserIdRemoved = true
                    if (stripSplits && name != "sharedUserId" &&
                        name != "sharedUserLabel"
                    ) {
                        strippedSplitAttrs.add("$element/@$name")
                    }
                    continue
                }
                val value = attr.value ?: continue

                var replacement: String? = null
                when {
                    element == "manifest" && name == "package" -> {
                        foundPackage = value
                        if (value == oldPackage) {
                            replacement = newPackage
                            packageDone = true
                        }
                    }
                    element == "manifest" && name == "split" -> rawSplit = value
                    element == "manifest" && name == "requiredSplitTypes" ->
                        requiredSplitTypes = value
                    element == "manifest" && name == "splitTypes" -> Unit // preserved as-is
                    name == "label" && !newLabel.isNullOrBlank() &&
                        (element == "application" || chunkIndex in launcherChunks) -> {
                        replacement = newLabel
                    }
                    (element to name) in CLASS_NAME_ATTRIBUTES -> {
                        replacement = expandClassName(value, oldPackage)
                    }
                    name == "authorities" -> {
                        val parts = value.split(';')
                        val out = parts.map { part ->
                            val trimmed = part.trim()
                            when {
                                trimmed.isEmpty() -> part
                                // A provider definition always moves; a query for
                                // someone else's provider only moves when it names
                                // one of this app's own (renamed) authorities.
                                element == "provider" -> movedDefined(trimmed)
                                else -> extraValueRenames[trimmed] ?: moved(trimmed) ?: part
                            }
                        }
                        if (out != parts) {
                            replacement = out.joinToString(";")
                            authoritiesPatched += parts.indices.count { out[it] != parts[it] }
                        }
                    }
                    name in PERMISSION_ATTRIBUTES -> {
                        replacement = extraValueRenames[value] ?: moved(value)
                        if (replacement != null && replacement != value) permissionsPatched++
                    }
                    name == "name" && element in DEFINED_PERMISSION_ELEMENTS -> {
                        replacement = movedDefined(value)
                        if (replacement != value) permissionsPatched++
                    }
                    name == "name" && element in USES_PERMISSION_ELEMENTS -> {
                        replacement = extraValueRenames[value] ?: moved(value)
                        if (replacement != null && replacement != value) permissionsPatched++
                    }
                    name == "targetPackage" && value == oldPackage -> replacement = newPackage
                    name == "taskAffinity" -> replacement = moved(value)
                    name == "process" -> replacement = when {
                        value == oldPackage -> newPackage
                        value.startsWith("$oldPackage:") ->
                            newPackage + value.substring(oldPackage.length)
                        value.startsWith("$oldPackage.") ->
                            newPackage + value.substring(oldPackage.length)
                        else -> null
                    }
                    (element == "meta-data" || element == "property") && name == "value" -> {
                        // Exact match first, then substring: values like
                        // "com.whatsapp.provider;com.whatsapp.other" or a
                        // file-provider authority with a suffix must follow
                        // the rename or the clone points at the original.
                        var out = extraValueRenames[value] ?: value
                        if (out == value) {
                            for ((from, to) in extraValueRenames) {
                                if (from.isNotEmpty() && out.contains(from)) {
                                    out = out.replace(from, to)
                                }
                            }
                        }
                        if (out.contains(oldPackage)) {
                            out = out.replace(oldPackage, newPackage)
                        }
                        replacement = if (out != value) out else null
                        if (replacement != null) metaValuesPatched++
                    }
                }
                if (replacement != null && replacement != value) {
                    attrPatches.getOrPut(chunk.offset) { ArrayList() }.add(attr.index to replacement)
                }
            }
        }
        val labelApplied = when {
            newLabel.isNullOrBlank() -> false
            launcherFrames.isNotEmpty() -> launcherFrames.all { frame ->
                frame.labelLiteral ||
                    (!frame.labelPresent && applicationFrame?.labelLiteral == true)
            }
            else -> applicationFrame?.labelLiteral == true
        }
        if (!packageDone) {
            throw PatchException(
                if (foundPackage == null) {
                    "Could not find the package name inside AndroidManifest.xml"
                } else {
                    "This APK belongs to $foundPackage, not $oldPackage, so it is not " +
                        "part of the same app set"
                }
            )
        }
        val splitName = normaliseSplitName(rawSplit)
        if (expectedSplitName != null) {
            val expected = normaliseSplitName(expectedSplitName)
            if (splitName != expected) {
                throw PatchException(
                    "Split mismatch: expected " +
                        (expected?.let { "split \"$it\"" } ?: "the base APK") +
                        " but this file declares " +
                        (splitName?.let { "split \"$it\"" } ?: "no split name") +
                        ". The app may have updated while cloning; try again."
                )
            }
        }

        // Append every new value to the pool first so attribute indices are known.
        val newStrings = ArrayList(strings)
        val indexByString = HashMap<String, Int>()
        for ((i, s) in strings.withIndex()) indexByString.putIfAbsent(s, i)
        fun intern(s: String): Int = indexByString.getOrPut(s) {
            newStrings.add(s)
            newStrings.size - 1
        }
        for ((_, list) in attrPatches) for ((_, v) in list) if (v != null) intern(v)

        val out = ByteArrayOutputStream(manifest.size + 1024)
        out.write(ByteArray(8)) // file header, filled in at the end
        for ((chunkIndex, chunk) in chunks.withIndex()) {
            if (chunkIndex in droppedChunks) continue
            if (chunk.type == CHUNK_STRING_POOL) {
                out.write(encodePool(newStrings, pool.utf8, pool.styleOffsets, pool.styleBytes))
                continue
            }
            var bytes = manifest.copyOfRange(chunk.offset, chunk.offset + chunk.size)
            val list = attrPatches[chunk.offset]
            if (list != null) {
                val attributeStart = u16(manifest, chunk.offset + 24)
                val attributeSize = u16(manifest, chunk.offset + 26)
                val attributeCount = u16(manifest, chunk.offset + 28)
                val base = 16 + attributeStart
                for ((index, v) in list) {
                    if (v == null) continue
                    val a = base + index * attributeSize
                    val ni = intern(v)
                    putI32(bytes, a + 8, ni)          // raw value
                    bytes[a + 15] = TYPE_STRING.toByte() // typed value: string
                    putI32(bytes, a + 16, ni)         // typed value: pool index
                }
                val drops = list.filter { it.second == null }.map { it.first }.toSet()
                if (drops.isNotEmpty()) {
                    val kept = ByteArrayOutputStream(bytes.size)
                    kept.write(bytes, 0, base)
                    for (i in 0 until attributeCount) {
                        if (i in drops) continue
                        kept.write(bytes, base + i * attributeSize, attributeSize)
                    }
                    val tailStart = base + attributeCount * attributeSize
                    if (tailStart < bytes.size) kept.write(bytes, tailStart, bytes.size - tailStart)
                    bytes = kept.toByteArray()
                    putU16(bytes, 28, attributeCount - drops.size)
                    // idIndex/classIndex/styleIndex (offsets 30/32/34) point
                    // into the attribute list; dropping an attribute before
                    // them shifts what they point at.
                    for (indexOffset in intArrayOf(30, 32, 34)) {
                        val idx = u16(bytes, indexOffset)
                        if (idx == 0xFFFF) continue
                        putU16(
                            bytes, indexOffset,
                            if (idx in drops) 0xFFFF
                            else idx - drops.count { it < idx }
                        )
                    }
                    putI32(bytes, 4, bytes.size)
                }
            }
            out.write(bytes)
        }
        val result = out.toByteArray()
        putU16(result, 0, 0x0003)
        putU16(result, 2, 8)
        putI32(result, 4, result.size)
        return Result(
            bytes = result,
            labelApplied = labelApplied,
            authoritiesPatched = authoritiesPatched,
            sharedUserIdRemoved = sharedUserIdRemoved,
            // After stripping, the manifest declares no split at all.
            splitName = if (stripSplits) null else splitName,
            permissionsPatched = permissionsPatched,
            metaDataRemoved = metaDataRemoved,
            metaValuesPatched = metaValuesPatched,
            isSplitRequired = isSplitRequired,
            requiredSplitTypes = requiredSplitTypes,
            strippedSplitAttrs = strippedSplitAttrs
        )
    }

    private fun normaliseSplitName(raw: String?): String? =
        raw?.trim()?.takeIf { it.isNotEmpty() && it != "base" }

    private fun booleanValue(attr: Attr): Boolean? = when {
        attr.dataType == TYPE_BOOLEAN -> attr.data != 0
        attr.value != null -> attr.value.equals("true", ignoreCase = true)
        else -> null
    }

    // ---------- chunk / attribute walking ----------

    private fun parse(manifest: ByteArray): Parsed {
        if (manifest.size < 8 || u16(manifest, 0) != 0x0003) {
            throw PatchException("AndroidManifest.xml is not in binary XML format")
        }
        val chunks = ArrayList<Chunk>()
        var off = 8
        while (off + 8 <= manifest.size) {
            val type = u16(manifest, off)
            val headerSize = u16(manifest, off + 2)
            val size = u32(manifest, off + 4)
            if (size < 8 || off + size > manifest.size) {
                throw PatchException("AndroidManifest.xml has a damaged chunk table")
            }
            chunks.add(Chunk(off, type, headerSize, size))
            off += size
        }
        val poolChunk = chunks.firstOrNull { it.type == CHUNK_STRING_POOL }
            ?: throw PatchException("AndroidManifest.xml has no string pool")
        return Parsed(chunks, decodePool(manifest, poolChunk))
    }

    private fun elementName(manifest: ByteArray, strings: List<String>, chunk: Chunk): String? {
        val index = i32(manifest, chunk.offset + 20)
        return if (index in strings.indices) strings[index] else null
    }

    private fun attributes(manifest: ByteArray, strings: List<String>, chunk: Chunk): List<Attr> {
        fun str(index: Int): String? = if (index in strings.indices) strings[index] else null
        val attributeStart = u16(manifest, chunk.offset + 24)
        val attributeSize = u16(manifest, chunk.offset + 26)
        val attributeCount = u16(manifest, chunk.offset + 28)
        if (attributeSize < 20) return emptyList()
        val base = chunk.offset + 16 + attributeStart
        val out = ArrayList<Attr>(attributeCount)
        for (i in 0 until attributeCount) {
            val a = base + i * attributeSize
            if (a + 20 > chunk.offset + chunk.size) break
            val name = str(i32(manifest, a + 4)) ?: continue
            val raw = i32(manifest, a + 8)
            val dataType = manifest[a + 15].toInt() and 0xFF
            val data = u32(manifest, a + 16)
            // String value: the raw value when present, else a typed string.
            // Resource references and other typed values give null here.
            val value = when {
                raw >= 0 -> str(raw)
                dataType == TYPE_STRING -> str(data)
                else -> null
            }
            out.add(Attr(i, name, value, dataType, data))
        }
        return out
    }

    // ---------- string pool ----------

    private fun decodePool(b: ByteArray, chunk: Chunk): Pool {
        val off = chunk.offset
        if (chunk.size < 28) throw PatchException("AndroidManifest.xml string pool is damaged")
        val stringCount = u32(b, off + 8)
        val styleCount = u32(b, off + 12)
        val flags = u32(b, off + 16)
        val stringsStart = u32(b, off + 20)
        val stylesStart = u32(b, off + 24)
        val utf8 = flags and POOL_UTF8_FLAG != 0
        if (stringCount < 0 || stringCount > 1_000_000) {
            throw PatchException("AndroidManifest.xml string pool is damaged")
        }
        val offsetsBase = off + maxOf(28, chunk.headerSize)
        val strings = ArrayList<String>(stringCount)
        for (i in 0 until stringCount) {
            val rel = u32(b, offsetsBase + 4 * i)
            var p = off + stringsStart + rel
            if (p < off || p >= off + chunk.size) {
                throw PatchException("AndroidManifest.xml string pool is damaged")
            }
            if (utf8) {
                val charLen = readLen8(b, p); p = charLen.second
                val byteLen = readLen8(b, p); p = byteLen.second
                val len = byteLen.first
                if (len < 0 || p + len > off + chunk.size) {
                    throw PatchException("AndroidManifest.xml string pool is damaged")
                }
                strings.add(String(b, p, len, Charsets.UTF_8))
            } else {
                var len = u16(b, p); p += 2
                if (len and 0x8000 != 0) {
                    len = ((len and 0x7FFF) shl 16) or u16(b, p); p += 2
                }
                if (p + len * 2 > off + chunk.size) {
                    throw PatchException("AndroidManifest.xml string pool is damaged")
                }
                strings.add(String(b, p, len * 2, Charsets.UTF_16LE))
            }
        }
        val styleOffsets = ArrayList<Int>()
        for (i in 0 until styleCount) styleOffsets.add(u32(b, offsetsBase + 4 * stringCount + 4 * i))
        val styleBytes = if (styleCount > 0 && stylesStart in 1 until chunk.size) {
            b.copyOfRange(off + stylesStart, off + chunk.size)
        } else ByteArray(0)
        return Pool(strings, utf8, styleOffsets, styleBytes)
    }

    private fun encodePool(
        strings: List<String>,
        utf8: Boolean,
        styleOffsets: List<Int>,
        styleBytes: ByteArray
    ): ByteArray {
        val data = ByteArrayOutputStream()
        val offsets = IntArray(strings.size)
        for ((index, s) in strings.withIndex()) {
            offsets[index] = data.size()
            if (utf8) {
                val bytes = s.toByteArray(Charsets.UTF_8)
                if (s.length > 0x7FFF || bytes.size > 0x7FFF) {
                    throw PatchException(
                        "A name in AndroidManifest.xml is too long to rewrite safely"
                    )
                }
                writeLen8(data, s.length)
                writeLen8(data, bytes.size)
                data.write(bytes)
                data.write(0)
            } else {
                if (s.length < 0x8000) {
                    writeU16(data, s.length)
                } else {
                    writeU16(data, 0x8000 or (s.length ushr 16))
                    writeU16(data, s.length and 0xFFFF)
                }
                data.write(s.toByteArray(Charsets.UTF_16LE))
                data.write(0); data.write(0)
            }
        }
        val stringsStart = 28 + 4 * (strings.size + styleOffsets.size)
        while ((stringsStart + data.size()) % 4 != 0) data.write(0)
        val stylesStart = if (styleOffsets.isNotEmpty()) stringsStart + data.size() else 0
        var size = stringsStart + data.size() + if (styleOffsets.isNotEmpty()) styleBytes.size else 0
        while (size % 4 != 0) size++

        val out = ByteArrayOutputStream(size)
        writeU16(out, CHUNK_STRING_POOL)
        writeU16(out, 28)
        writeI32(out, size)
        writeI32(out, strings.size)
        writeI32(out, styleOffsets.size)
        writeI32(out, if (utf8) POOL_UTF8_FLAG else 0)
        writeI32(out, stringsStart)
        writeI32(out, stylesStart)
        for (o in offsets) writeI32(out, o)
        for (o in styleOffsets) writeI32(out, o)
        out.write(data.toByteArray())
        if (styleOffsets.isNotEmpty()) out.write(styleBytes)
        while (out.size() < size) out.write(0)
        return out.toByteArray()
    }

    /** UTF-8 pool length: one byte under 0x80, otherwise two with the high bit set. */
    private fun readLen8(b: ByteArray, p: Int): Pair<Int, Int> {
        val first = b[p].toInt() and 0xFF
        return if (first and 0x80 != 0) {
            (((first and 0x7F) shl 8) or (b[p + 1].toInt() and 0xFF)) to p + 2
        } else {
            first to p + 1
        }
    }

    private fun writeLen8(out: ByteArrayOutputStream, len: Int) {
        if (len < 0x80) {
            out.write(len)
        } else {
            out.write(0x80 or (len ushr 8))
            out.write(len and 0xFF)
        }
    }

    // ---------- little-endian helpers ----------

    private fun u16(b: ByteArray, off: Int): Int =
        (b[off].toInt() and 0xFF) or ((b[off + 1].toInt() and 0xFF) shl 8)

    private fun u32(b: ByteArray, off: Int): Int =
        (b[off].toInt() and 0xFF) or
            ((b[off + 1].toInt() and 0xFF) shl 8) or
            ((b[off + 2].toInt() and 0xFF) shl 16) or
            ((b[off + 3].toInt() and 0xFF) shl 24)

    private fun i32(b: ByteArray, off: Int): Int = u32(b, off)

    private fun putU16(b: ByteArray, off: Int, v: Int) {
        b[off] = (v and 0xFF).toByte()
        b[off + 1] = ((v ushr 8) and 0xFF).toByte()
    }

    private fun putI32(b: ByteArray, off: Int, v: Int) {
        b[off] = (v and 0xFF).toByte()
        b[off + 1] = ((v ushr 8) and 0xFF).toByte()
        b[off + 2] = ((v ushr 16) and 0xFF).toByte()
        b[off + 3] = ((v ushr 24) and 0xFF).toByte()
    }

    private fun writeU16(out: ByteArrayOutputStream, v: Int) {
        out.write(v and 0xFF)
        out.write((v ushr 8) and 0xFF)
    }

    private fun writeI32(out: ByteArrayOutputStream, v: Int) {
        out.write(v and 0xFF)
        out.write((v ushr 8) and 0xFF)
        out.write((v ushr 16) and 0xFF)
        out.write((v ushr 24) and 0xFF)
    }
}
