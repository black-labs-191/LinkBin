package com.blacklabs.linkbin

import com.blacklabs.linkbin.backup.*
import com.blacklabs.linkbin.ui.account.recentBackups
import com.blacklabs.linkbin.ui.nav.BarKit
import java.io.File
import org.junit.Assert.*
import org.junit.Test

class WelcomeTest {
    @Test fun restorePicksNewestFiveAcrossSources() {
        val phone = (1..6).map { LocalBackup(File("$it.zip"), it * 1000L, 20) }
        val drive = DriveBackup("a", "cloud.zip", "1970-01-01T00:00:05.000Z", 100)
        val recent = recentBackups(phone, listOf(drive))
        assertEquals(listOf(6000L, 5000L, 5000L, 4000L, 3000L), recent.map { it.time })
        assertSame(drive, recent.single { it.drive != null }.drive)
        assertTrue(recentBackups(emptyList(), emptyList()).isEmpty())
    }

    @Test fun navigationOptionsHaveStableKeys() {
        for (options in listOf(BarKit.shapes, BarKit.baskets, BarKit.pills, BarKit.frames, BarKit.iconSets)) {
            assertTrue(options.size >= 25)
            assertEquals(options.size, options.distinctBy { it.key }.size)
        }
    }
}
