package com.zenkit.scanner.data

import android.content.Context
import com.zenkit.scanner.domain.ScanConfig
import com.zenkit.scanner.domain.ScanFormat
import com.zenkit.scanner.domain.ScanSettings
import com.zenkit.scanner.domain.ScanSettingsStore

/** 扫描设置的本机持久化：仅保存在应用私有 SharedPreferences。 */
class SharedPreferencesScanSettingsStore(context: Context) : ScanSettingsStore {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun load(): ScanSettings = ScanSettings(
        frameWidth = prefs.getInt(KEY_FRAME_WIDTH, ScanConfig.DEFAULT_FRAME_WIDTH),
        frameHeight = prefs.getInt(KEY_FRAME_HEIGHT, ScanConfig.DEFAULT_FRAME_HEIGHT),
        minIntervalMs = prefs.getLong(KEY_MIN_INTERVAL, ScanConfig.DEFAULT_MIN_INTERVAL_MS),
        viewfinderCrop = prefs.getFloat(KEY_VIEWFINDER_CROP, ScanConfig.DEFAULT_VIEWFINDER_CROP),
        continuousMode = prefs.getBoolean(KEY_CONTINUOUS_MODE, false),
        enabledFormats = ScanFormat.decodeSelection(prefs.getStringSet(KEY_ENABLED_FORMATS, null)),
    ).normalized()

    override fun save(settings: ScanSettings) {
        val normalized = settings.normalized()
        prefs.edit()
            .putInt(KEY_FRAME_WIDTH, normalized.frameWidth)
            .putInt(KEY_FRAME_HEIGHT, normalized.frameHeight)
            .putLong(KEY_MIN_INTERVAL, normalized.minIntervalMs)
            .putFloat(KEY_VIEWFINDER_CROP, normalized.viewfinderCrop)
            .putBoolean(KEY_CONTINUOUS_MODE, normalized.continuousMode)
            .putStringSet(KEY_ENABLED_FORMATS, ScanFormat.encodeSelection(normalized.enabledFormats))
            .apply()
    }

    private companion object {
        const val PREFS_NAME = "scanner_settings"
        const val KEY_FRAME_WIDTH = "frame_width"
        const val KEY_FRAME_HEIGHT = "frame_height"
        const val KEY_MIN_INTERVAL = "min_interval_ms"
        const val KEY_VIEWFINDER_CROP = "viewfinder_crop"
        const val KEY_CONTINUOUS_MODE = "continuous_mode"
        const val KEY_ENABLED_FORMATS = "enabled_formats"
    }
}
