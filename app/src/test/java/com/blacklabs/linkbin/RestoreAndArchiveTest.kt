package com.blacklabs.linkbin

import com.blacklabs.linkbin.backup.RestorePolicy
import com.blacklabs.linkbin.archive.Archives
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class RestoreAndArchiveTest {
    @Test fun neverRestoreSetupOrWorkerState() {
        for (key in listOf("onboarded", "last_auto_backup", "last_drive_backup", "c.restore.done",
            "c.restore.error", "c.backup.resume", "c.backup.setup", "c.theme.welcome"))
            assertFalse(key, RestorePolicy.portable(key))
        assertTrue(RestorePolicy.portable("c.backup.localEvery"))
        assertTrue(RestorePolicy.portable("theme"))
    }

    @Test fun waitForFullIntervalAfterRestore() {
        val restored = 1_800_000_000_000L
        assertFalse(RestorePolicy.due(restored, 24, 0, restored))
        assertFalse(RestorePolicy.due(restored + 86_399_999, 24, 0, restored))
        assertTrue(RestorePolicy.due(restored + 86_400_000, 24, 0, restored))
        assertFalse(RestorePolicy.due(restored + 86_400_000, 0, 0, restored))
    }

    @Test fun allPackFormatsPreservePathsAndContent() {
        val dir = kotlin.io.path.createTempDirectory().toFile()
        try {
            val input = File(dir, "notes.txt").apply { writeText("LinkBin • café") }
            for ((fmt, _) in Archives.makeFormats) {
                val out = File(dir, "bundle.$fmt")
                Archives.create(out, fmt, listOf(input to "sub/notes.txt"))
                val result = mutableMapOf<String,String>()
                Archives.forEach(out, null) { path, _, stream -> result[path] = stream!!.readBytes().decodeToString() }
                assertEquals(fmt, mapOf("sub/notes.txt" to input.readText()), result)
            }
        } finally { dir.deleteRecursively() }
    }
}
