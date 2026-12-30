package com.zenkit.scanner.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ScanSettingsTest {

    @Test
    fun defaultsMatchConfigAndOptionsStayInRange() {
        val settings = ScanSettings()
        assertEquals(ScanConfig(), settings.toScanConfig())
        assertEquals(settings, settings.normalized())
        assertFalse(settings.continuousMode)
        assertTrue(ScanSettings.FRAME_PRESETS.any { it.width == settings.frameWidth && it.height == settings.frameHeight })
        assertTrue(settings.minIntervalMs in ScanSettings.INTERVAL_OPTIONS_MS)
        assertTrue(settings.viewfinderCrop in ScanSettings.CROP_OPTIONS)
        ScanSettings.FRAME_PRESETS.forEach { preset ->
            assertTrue(preset.width in 480..3840, "${preset.label} 宽度越界")
            assertTrue(preset.height in 480..2160, "${preset.label} 高度越界")
        }
    }

    @Test
    fun normalizeClampsBoundsAndKeepsContinuousMode() {
        val low = ScanSettings(0, 99999, -5L, 0f, continuousMode = true).normalized()
        assertEquals(480, low.frameWidth)
        assertEquals(2160, low.frameHeight)
        assertEquals(80L, low.minIntervalMs)
        assertEquals(0.4f, low.viewfinderCrop)
        assertTrue(low.continuousMode)

        val high = ScanSettings(9999, 0, 99999L, 1.5f).normalized()
        assertEquals(3840, high.frameWidth)
        assertEquals(480, high.frameHeight)
        assertEquals(1000L, high.minIntervalMs)
        assertEquals(1f, high.viewfinderCrop)
        val config = high.toScanConfig()
        assertEquals(high.frameWidth, config.frameWidth)
        assertEquals(high.frameHeight, config.frameHeight)
        assertEquals(high.minIntervalMs, config.minIntervalMs)
        assertEquals(high.viewfinderCrop, config.viewfinderCrop)
    }

    @Test
    fun enabledFormatsDefaultToAllSupportedAndNormalizeInSettingsAndConfig() {
        val settings = ScanSettings()
        assertEquals(ScanFormat.defaultSelection, settings.enabledFormats)
        assertEquals(ScanFormat.supported.toSet(), settings.enabledFormats)
        assertEquals(ScanFormat.defaultSelection, settings.toScanConfig().enabledFormats)

        val selected = setOf(ScanFormat.EAN_13, ScanFormat.QR_CODE, ScanFormat.UNKNOWN)
        val filtered = ScanSettings(enabledFormats = selected).normalized()
        assertEquals(listOf(ScanFormat.QR_CODE, ScanFormat.EAN_13), filtered.enabledFormats.toList())
        assertEquals(filtered.enabledFormats, filtered.toScanConfig().enabledFormats)

        // 空选择回退为全部码制，避免用户取消全部勾选后无法识别
        assertEquals(ScanFormat.defaultSelection, ScanSettings(enabledFormats = emptySet()).normalized().enabledFormats)
        assertEquals(ScanFormat.defaultSelection, ScanConfig(enabledFormats = emptySet()).normalized().enabledFormats)
    }

    @Test
    fun nonFiniteCropFallsBackToDefaultInsteadOfPropagatingNaN() {
        listOf(Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY).forEach { bad ->
            assertEquals(ScanConfig.DEFAULT_VIEWFINDER_CROP, ScanSettings(viewfinderCrop = bad).normalized().viewfinderCrop)
            assertEquals(ScanConfig.DEFAULT_VIEWFINDER_CROP, ScanConfig(viewfinderCrop = bad).normalized().viewfinderCrop)
        }
        val config = ScanConfig(-1, 0, 1L, 2f).normalized()
        assertEquals(480, config.frameWidth)
        assertEquals(480, config.frameHeight)
        assertEquals(80L, config.minIntervalMs)
        assertEquals(1f, config.viewfinderCrop)
    }

    @Test
    fun inMemorySettingsStoreNormalizesOnInitAndSave() {
        val store = InMemoryScanSettingsStore(
            ScanSettings(frameWidth = 10, viewfinderCrop = Float.NaN, continuousMode = true),
        )
        assertEquals(480, store.load().frameWidth)
        assertEquals(ScanConfig.DEFAULT_VIEWFINDER_CROP, store.load().viewfinderCrop)
        assertTrue(store.load().continuousMode)

        store.save(ScanSettings(minIntervalMs = 5000L, viewfinderCrop = 0.1f))
        assertEquals(1000L, store.load().minIntervalMs)
        assertEquals(0.4f, store.load().viewfinderCrop)
        assertFalse(store.load().continuousMode)

        store.save(ScanSettings(enabledFormats = setOf(ScanFormat.CODE_128, ScanFormat.QR_CODE)))
        assertEquals(setOf(ScanFormat.QR_CODE, ScanFormat.CODE_128), store.load().enabledFormats)
    }
}
