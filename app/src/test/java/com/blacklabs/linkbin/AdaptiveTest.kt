package com.blacklabs.linkbin

import com.blacklabs.linkbin.ui.settings.rotationDue
import com.blacklabs.linkbin.ui.splash.openingLayout
import org.junit.Assert.*
import org.junit.Test

class AdaptiveTest {
    @Test fun fullBleedAcrossWindowSizes() {
        for (width in listOf(320, 480, 597, 720, 1080, 1600, 2208)) {
            for (height in listOf(360, 600, 854, 1280, 1536, 2400)) {
                val panels = openingLayout(width.toFloat(), height.toFloat())
                assertEquals((width * height).toFloat(), panels.sumOf {
                    ((it.right - it.left) * (it.bottom - it.top)).toDouble()
                }.toFloat(), 0.1f)
                for (panel in panels) {
                    assertTrue(panel.x <= panel.left)
                    assertTrue(panel.x + 864f * panel.sx >= panel.right - .01f)
                    assertEquals(panel.top, panel.y + panel.sourceTop * panel.sy, .01f)
                    assertEquals(panel.bottom, panel.y + panel.sourceBottom * panel.sy, .01f)
                }
            }
        }
    }

    @Test fun independentSchedules() {
        assertFalse(rotationDue("0", 0, 999999, true))
        assertFalse(rotationDue("open", 0, 999999, false))
        assertTrue(rotationDue("open", 0, 999999, true))
        assertFalse(rotationDue("15", 100, 900099, true))
        assertTrue(rotationDue("15", 100, 900100, false))
        assertFalse(rotationDue("broken", 0, 123, true))
    }
}
