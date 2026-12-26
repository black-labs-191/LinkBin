package com.blacklabs.linkbin

import com.blacklabs.linkbin.clone.AxmlPatch
import com.blacklabs.linkbin.clone.CloneNames
import java.io.ByteArrayOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/** Builds a minimal binary AndroidManifest.xml for AxmlPatch tests. */
private class AxmlBuilder {
    data class Attr(val name: String, val value: String?, val resource: Boolean = false)
    data class Node(val name: String, val attrs: List<Attr>, val children: List<Node>)

    private val strings = ArrayList<String>()
    private fun intern(s: String): Int {
        val i = strings.indexOf(s)
        if (i >= 0) return i
        strings.add(s)
        return strings.size - 1
    }

    private fun collect(node: Node) {
        intern(node.name)
        for (a in node.attrs) {
            intern(a.name)
            a.value?.let { intern(it) }
        }
        node.children.forEach { collect(it) }
    }

    private fun u16(out: ByteArrayOutputStream, v: Int) {
        out.write(v and 0xFF); out.write((v ushr 8) and 0xFF)
    }

    private fun i32(out: ByteArrayOutputStream, v: Int) {
        out.write(v and 0xFF); out.write((v ushr 8) and 0xFF)
        out.write((v ushr 16) and 0xFF); out.write((v ushr 24) and 0xFF)
    }

    private fun len8(out: ByteArrayOutputStream, len: Int) {
        if (len < 0x80) out.write(len)
        else {
            out.write(0x80 or (len ushr 8)); out.write(len and 0xFF)
        }
    }

    private fun pool(): ByteArray {
        val data = ByteArrayOutputStream()
        val offsets = IntArray(strings.size)
        for ((index, s) in strings.withIndex()) {
            offsets[index] = data.size()
            val bytes = s.toByteArray(Charsets.UTF_8)
            len8(data, s.length); len8(data, bytes.size)
            data.write(bytes); data.write(0)
        }
        val stringsStart = 28 + 4 * strings.size
        while ((stringsStart + data.size()) % 4 != 0) data.write(0)
        val size = stringsStart + data.size()
        val out = ByteArrayOutputStream()
        u16(out, 0x0001); u16(out, 28); i32(out, size)
        i32(out, strings.size); i32(out, 0); i32(out, 0x100)
        i32(out, stringsStart); i32(out, 0)
        for (o in offsets) i32(out, o)
        out.write(data.toByteArray())
        return out.toByteArray()
    }

    private fun element(out: ByteArrayOutputStream, node: Node) {
        val size = 36 + 20 * node.attrs.size
        u16(out, 0x0102); u16(out, 16); i32(out, size)
        i32(out, 0); i32(out, -1) // line, comment
        i32(out, -1); i32(out, intern(node.name)) // ns, name
        u16(out, 20); u16(out, 20); u16(out, node.attrs.size)
        u16(out, 0xFFFF); u16(out, 0xFFFF); u16(out, 0xFFFF)
        for (a in node.attrs) {
            i32(out, -1); i32(out, intern(a.name))
            if (a.resource) {
                i32(out, -1)
                u16(out, 8); out.write(0); out.write(0x01) // TYPE_REFERENCE
                i32(out, 0x7F010001)
            } else {
                val idx = intern(a.value ?: "")
                i32(out, idx)
                u16(out, 8); out.write(0); out.write(0x03) // TYPE_STRING
                i32(out, idx)
            }
        }
        node.children.forEach { element(out, it) }
        u16(out, 0x0103); u16(out, 16); i32(out, 24)
        i32(out, 0); i32(out, -1)
        i32(out, -1); i32(out, intern(node.name))
    }

    fun build(root: Node): ByteArray {
        collect(root)
        val body = ByteArrayOutputStream()
        body.write(pool())
        element(body, root)
        val out = ByteArrayOutputStream()
        u16(out, 0x0003); u16(out, 8); i32(out, body.size() + 8)
        out.write(body.toByteArray())
        return out.toByteArray()
    }
}

private fun attr(name: String, value: String) = AxmlBuilder.Attr(name, value)
private fun resAttr(name: String) = AxmlBuilder.Attr(name, null, resource = true)
private fun node(
    name: String,
    attrs: List<AxmlBuilder.Attr> = emptyList(),
    children: List<AxmlBuilder.Node> = emptyList()
) = AxmlBuilder.Node(name, attrs, children)

private fun manifest(
    split: String? = null,
    appLabel: AxmlBuilder.Attr = attr("label", "Original"),
    launcherLabel: AxmlBuilder.Attr? = null
): ByteArray {
    val manifestAttrs = ArrayList<AxmlBuilder.Attr>()
    manifestAttrs.add(attr("package", "com.example.app"))
    if (split != null) manifestAttrs.add(attr("split", split))
    manifestAttrs.add(attr("sharedUserId", "com.example.shared"))
    val activityAttrs = ArrayList<AxmlBuilder.Attr>()
    activityAttrs.add(attr("name", ".MainActivity"))
    if (launcherLabel != null) activityAttrs.add(launcherLabel)
    return AxmlBuilder().build(
        node(
            "manifest", manifestAttrs,
            listOf(
                node(
                    "uses-permission",
                    listOf(attr("name", "com.example.app.permission.SYNC"))
                ),
                node(
                    "permission",
                    listOf(attr("name", "com.example.app.permission.SYNC"))
                ),
                node(
                    "application",
                    listOf(attr("name", ".App"), appLabel),
                    listOf(
                        node(
                            "activity", activityAttrs,
                            listOf(
                                node(
                                    "intent-filter", emptyList(),
                                    listOf(
                                        node(
                                            "action",
                                            listOf(attr("name", "android.intent.action.MAIN"))
                                        ),
                                        node(
                                            "category",
                                            listOf(
                                                attr(
                                                    "name",
                                                    "android.intent.category.LAUNCHER"
                                                )
                                            )
                                        )
                                    )
                                )
                            )
                        ),
                        node(
                            "provider",
                            listOf(
                                attr("name", "androidx.core.content.FileProvider"),
                                attr("authorities", "com.example.app.fileprovider")
                            )
                        )
                    )
                )
            )
        )
    )
}

class ClonePatchTest {

    @Test fun packageClassAuthorityAndPermissionMove() {
        val result = AxmlPatch.patch(
            manifest(), "com.example.app", "com.example.app.clone1", "App 2",
            expectedSplitName = ""
        )
        val info = AxmlPatch.inspect(result.bytes)
        assertEquals("com.example.app.clone1", info.packageName)
        assertNull(info.splitName)
        assertEquals(setOf("com.example.app.clone1.fileprovider"), info.authorities)
        assertEquals(
            setOf("com.example.app.clone1.permission.SYNC"), info.definedPermissions
        )
        assertFalse(info.hasSharedUserId)
        assertTrue(result.sharedUserIdRemoved)
        assertTrue(result.labelApplied)
        // Relative class names expand against the original package, so the
        // clone still points at the classes inside its dex.
        val text = String(result.bytes, Charsets.UTF_8)
        assertTrue(text.contains("com.example.app.MainActivity"))
        assertTrue(text.contains("com.example.app.App"))
        assertTrue(text.contains("App 2"))
    }

    @Test fun splitNamePreservedAndMismatchRefused() {
        val splitManifest = manifest(split = "config.arm64_v8a")
        val result = AxmlPatch.patch(
            splitManifest, "com.example.app", "com.example.app.clone1", null,
            expectedSplitName = "config.arm64_v8a"
        )
        assertEquals("config.arm64_v8a", result.splitName)
        assertEquals(
            "com.example.app.clone1", AxmlPatch.inspect(result.bytes).packageName
        )
        try {
            AxmlPatch.patch(
                splitManifest, "com.example.app", "com.example.app.clone1", null,
                expectedSplitName = ""
            )
            fail("expected split mismatch to be refused")
        } catch (expected: AxmlPatch.PatchException) {
            assertTrue(expected.message!!.contains("Split mismatch"))
        }
    }

    @Test fun resourceLauncherLabelIsNotReportedAsRenamed() {
        // Application label is literal but the launcher activity shows a
        // string resource: Android displays the activity label, so the
        // clone keeps the original launcher name and must say so.
        val result = AxmlPatch.patch(
            manifest(launcherLabel = resAttr("label")),
            "com.example.app", "com.example.app.clone1", "App 2"
        )
        assertFalse(result.labelApplied)
    }

    @Test fun literalLauncherLabelIsRenamed() {
        val result = AxmlPatch.patch(
            manifest(
                appLabel = resAttr("label"),
                launcherLabel = attr("label", "Original")
            ),
            "com.example.app", "com.example.app.clone1", "App 2"
        )
        assertTrue(result.labelApplied)
        assertTrue(String(result.bytes, Charsets.UTF_8).contains("App 2"))
    }

    @Test fun expandClassName() {
        assertEquals(
            "com.example.app.Main",
            AxmlPatch.expandClassName(".Main", "com.example.app")
        )
        assertEquals(
            "com.example.app.Main",
            AxmlPatch.expandClassName("Main", "com.example.app")
        )
        assertNull(AxmlPatch.expandClassName("com.other.Main", "com.example.app"))
    }
}

class CloneNamesTest {

    @Test fun splitDisplayNamesKeepWholeSetSelected() {
        val used = hashSetOf("base.apk")
        assertEquals(
            "split_config.arm64_v8a.apk",
            CloneNames.displayNameForSplit("config.arm64_v8a", used)
        )
        // ".config." becomes "_config." so auto-selection cannot drop the
        // feature's density/language variants from the installed set.
        assertEquals(
            "split_feature_config.xxhdpi.apk",
            CloneNames.displayNameForSplit("feature.config.xxhdpi", used)
        )
        assertEquals(
            "split_feature.apk",
            CloneNames.displayNameForSplit("feature", used)
        )
        // Collisions get a suffix instead of overwriting a part.
        assertEquals(
            "split_feature_2.apk",
            CloneNames.displayNameForSplit("feature", used)
        )
    }

    @Test fun renamedDefinedNames() {
        assertEquals(
            "com.a.clone1.fileprovider",
            CloneNames.renamedDefined("com.a.fileprovider", "com.a", "com.a.clone1")
        )
        assertEquals(
            "com.a.clone1",
            CloneNames.renamedDefined("com.a", "com.a", "com.a.clone1")
        )
        assertEquals(
            "com.a.clone1.com.facebook.app.FacebookContentProvider123",
            CloneNames.renamedDefined(
                "com.facebook.app.FacebookContentProvider123", "com.a", "com.a.clone1"
            )
        )
    }

    @Test fun updatedSystemAppsInDataCanClonePureSystemCannot() {
        assertNull(
            CloneNames.blockedReason(
                ownPackage = "app.blacklabs.linkbin",
                pkg = "com.whatsapp",
                system = true,
                apkPath = "/data/app/~~x/com.whatsapp-y/base.apk",
                enabled = true,
                splitCount = 3,
                sizeBytes = 100_000_000,
                hasLauncher = true
            )
        )
        val pure = CloneNames.blockedReason(
            ownPackage = "app.blacklabs.linkbin",
            pkg = "com.example.systemapp",
            system = true,
            apkPath = "/system/app/Example/Example.apk",
            enabled = true,
            splitCount = 0,
            sizeBytes = 1_000_000,
            hasLauncher = true
        )
        assertTrue(pure!!.contains("System apps can't be cloned"))
        val google = CloneNames.blockedReason(
            ownPackage = "app.blacklabs.linkbin",
            pkg = "com.google.android.gms",
            system = true,
            apkPath = "/data/app/~~x/com.google.android.gms-y/base.apk",
            enabled = true,
            splitCount = 0,
            sizeBytes = 1_000_000,
            hasLauncher = true
        )
        assertTrue(google!!.contains("Google core app"))
    }
}
