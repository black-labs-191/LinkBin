package com.blacklabs.datashelf

import androidx.compose.ui.graphics.vector.PathParser
import com.blacklabs.datashelf.ui.common.PopupStyles
import com.blacklabs.datashelf.ui.common.customGlyph
import com.blacklabs.datashelf.ui.common.packNames
import com.blacklabs.datashelf.ui.nav.BarConfig
import com.blacklabs.datashelf.ui.nav.BarKit
import com.blacklabs.datashelf.ui.theme.*
import org.junit.Assert.*
import org.junit.Test

class CustomizationTest {
    @Test fun galleryKeysAreUniqueAndEveryNewDesignHasBothModes() {
        assertEquals(20, ThemePalettes.map { it.key }.distinct().size)
        assertEquals(ThemeFamilies.size, ThemeFamilies.map { it.key }.distinct().size)
        assertEquals(ThemeFamilies.size * 20, ThemeEngine.count)
        assertTrue(ThemeFamilies.all { f -> ThemeGroups.any { it.first == f.group } })
        val pairs = Studio.families.groupBy { it.design }
        assertTrue(pairs.size > 200)
        pairs.values.forEach { pair ->
            assertEquals(2, pair.size)
            assertEquals(setOf(true, false), pair.map { it.dark }.toSet())
            assertEquals(1, pair.map { it.key.dropLast(1) }.distinct().size)
        }
    }

    @Test fun surfacesUseDistinctShapesAndFinishes() {
        val arts = Studio.choices.map { Studio.parse(it.first)!! }
        assertTrue(arts.size > 100)
        assertEquals(arts.size, arts.toSet().size)
        assertNull(Studio.parse("theme"))
        assertNull(Studio.parse("art99-1"))
        assertNull(Studio.parse("art2-99"))
        assertTrue(PopupStyles.list.mapNotNull { Studio.parse(it.first) }.distinct().size > 50)
        assertEquals(PopupStyles.list.size, PopupStyles.list.map { it.first }.distinct().size)
    }

    @Test fun iconPacksHaveDistinctNamesAndParseableGlyphs() {
        assertTrue(packNames.distinct().size > 100)
        assertEquals(packNames.size, packNames.distinct().size)
        val keys = listOf("Home", "Link", "AddLink", "Folder", "Apps", "Widgets", "Settings", "Forum", "Search")
        for (family in 0 until 12) {
            keys.forEach { key ->
                val path = requireNotNull(customGlyph(key, family))
                assertTrue(PathParser().parsePathString(path).toNodes().isNotEmpty())
            }
        }
    }

    @Test fun presetBarsCoverAllShapesAndRoundTrip() {
        assertEquals(BarKit.presets.size, BarKit.presets.map { it.first }.distinct().size)
        val presets = BarKit.presets.map { it.second }
        assertEquals(presets.size, presets.distinct().size)
        assertTrue(presets.size > 168)
        assertTrue(BarKit.shapes.all { option -> presets.any { it.shape == option.key } })
        presets.forEach { config -> assertEquals(config, BarConfig.decode(config.encode())) }
    }
}
