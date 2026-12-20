package com.blacklabs.linkbin

import com.blacklabs.linkbin.ui.common.cleanWebLink
import com.blacklabs.linkbin.ui.theme.*
import org.junit.Assert.*
import org.junit.Test

class ToolUpdateTest {
    @Test fun stylesPrecedePalettes() {
        for (dark in listOf(false, true)) {
            val gallery = styleGallery(dark)
            assertTrue(gallery.all { it.dark == dark })
            val designs = gallery.mapNotNull { it.design }
            assertEquals(324, designs.distinct().size)
            assertEquals(designs.size, designs.map { it.label }.distinct().size)
            assertEquals(20, ThemePalettes.distinctBy { it.key }.size)
            assertEquals(18, styleGallery(dark, "Observatory").size)
        }
    }

    @Test fun linkCleanupPreservesMeaningfulParameters() {
        assertEquals("https://site.io/a?q=a%20b&q=c#test", cleanWebLink("https://site.io/a?utm_source=x&q=a%20b&FBCLID=y&q=c#test"))
        assertEquals("https://site.io/#top", cleanWebLink("https://site.io/?gclid=z#top"))
        val original = "https://site.io/#/app?utm_source=x"
        assertEquals(original, cleanWebLink(original))
    }
}
