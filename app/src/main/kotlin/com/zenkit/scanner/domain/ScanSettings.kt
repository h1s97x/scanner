package com.zenkit.scanner.domain

/** 传给相机引擎的运行参数：帧分辨率、分析限频、取景裁切比例与启用的码制。 */
data class ScanConfig(
    val frameWidth: Int = DEFAULT_FRAME_WIDTH,
    val frameHeight: Int = DEFAULT_FRAME_HEIGHT,
    val minIntervalMs: Long = DEFAULT_MIN_INTERVAL_MS,
    val viewfinderCrop: Float = DEFAULT_VIEWFINDER_CROP,
    val enabledFormats: Set<ScanFormat> = ScanFormat.defaultSelection,
) {
    fun normalized(): ScanConfig = copy(
        frameWidth = frameWidth.coerceIn(480, 3840),
        frameHeight = frameHeight.coerceIn(480, 2160),
        minIntervalMs = minIntervalMs.coerceIn(80L, 1000L),
        viewfinderCrop = normalizeCrop(viewfinderCrop, DEFAULT_VIEWFINDER_CROP),
        enabledFormats = ScanFormat.normalizeSelection(enabledFormats),
    )

    companion object {
        const val DEFAULT_FRAME_WIDTH = 1280
        const val DEFAULT_FRAME_HEIGHT = 720
        const val DEFAULT_MIN_INTERVAL_MS = 180L
        const val DEFAULT_VIEWFINDER_CROP = 0.82f
    }
}

data class FrameResolution(val label: String, val width: Int, val height: Int)

/** 用户可调扫描设置，保存在本机 SharedPreferences，不涉及网络。 */
data class ScanSettings(
    val frameWidth: Int = ScanConfig.DEFAULT_FRAME_WIDTH,
    val frameHeight: Int = ScanConfig.DEFAULT_FRAME_HEIGHT,
    val minIntervalMs: Long = ScanConfig.DEFAULT_MIN_INTERVAL_MS,
    val viewfinderCrop: Float = ScanConfig.DEFAULT_VIEWFINDER_CROP,
    val continuousMode: Boolean = false,
    val enabledFormats: Set<ScanFormat> = ScanFormat.defaultSelection,
) {
    fun normalized(): ScanSettings = copy(
        frameWidth = frameWidth.coerceIn(480, 3840),
        frameHeight = frameHeight.coerceIn(480, 2160),
        minIntervalMs = minIntervalMs.coerceIn(80L, 1000L),
        viewfinderCrop = normalizeCrop(viewfinderCrop, ScanConfig.DEFAULT_VIEWFINDER_CROP),
        enabledFormats = ScanFormat.normalizeSelection(enabledFormats),
    )

    fun toScanConfig(): ScanConfig =
        ScanConfig(frameWidth, frameHeight, minIntervalMs, viewfinderCrop, enabledFormats).normalized()

    companion object {
        val FRAME_PRESETS = listOf(
            FrameResolution("540p", 960, 540),
            FrameResolution("720p", 1280, 720),
            FrameResolution("1080p", 1920, 1080),
        )
        val INTERVAL_OPTIONS_MS = listOf(100L, 180L, 300L)
        val CROP_OPTIONS = listOf(0.70f, 0.82f, 0.92f)
    }
}

/** 非有限值（NaN / Infinite）回退默认值，避免裁切尺寸计算出错导致整帧无法解码。 */
private fun normalizeCrop(value: Float, fallback: Float): Float =
    if (value.isFinite()) value.coerceIn(0.4f, 1f) else fallback

/** 扫描设置存储抽象；默认实现走 SharedPreferences，单测使用内存实现。 */
interface ScanSettingsStore {
    fun load(): ScanSettings
    fun save(settings: ScanSettings)
}

class InMemoryScanSettingsStore(initial: ScanSettings = ScanSettings()) : ScanSettingsStore {
    private var settings: ScanSettings = initial.normalized()
    override fun load(): ScanSettings = settings
    override fun save(settings: ScanSettings) {
        this.settings = settings.normalized()
    }
}
