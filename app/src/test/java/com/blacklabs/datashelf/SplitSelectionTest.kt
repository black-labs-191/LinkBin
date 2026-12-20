package com.blacklabs.datashelf

import com.blacklabs.datashelf.apps.selectParts
import org.junit.Assert.assertEquals
import org.junit.Test

class SplitSelectionTest {
    @Test fun backupIncludesBaseFeatureAndLanguage() {
        val parts = listOf("base.apk", "split_feature.apk", "split_config.en.apk", "split_config.arm64_v8a.apk")
        assertEquals(parts, selectParts(parts + "meta.json", listOf("arm64-v8a"), 480))
    }

    @Test fun bundletoolDoesNotMixStandaloneAndDeviceSplits() {
        val parts = listOf("splits/base-master.apk", "splits/base-arm64_v8a.apk", "splits/base-xxhdpi.apk")
        val extras = listOf("standalones/standalone.apk", "splits/base-armeabi_v7a.apk", "splits/base-mdpi.apk")
        assertEquals(parts, selectParts(parts + extras, listOf("arm64-v8a", "armeabi-v7a"), 440))
    }

    @Test fun configNamesAndLooseParts() {
        assertEquals(listOf("base.apk","config.x86.apk"), selectParts(
            listOf("config.x86.apk", "base.apk", "config.arm64_v8a.apk"), listOf("x86"), 320))
    }

    @Test(expected = IllegalArgumentException::class)
    fun wrongArchitectureIsRejected() {
        selectParts(listOf("base.apk","split_config.x86.apk"), listOf("arm64-v8a"), 320)
    }
}
