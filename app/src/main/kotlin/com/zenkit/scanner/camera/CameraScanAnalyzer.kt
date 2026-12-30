package com.zenkit.scanner.camera

import android.os.SystemClock
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.zenkit.scanner.data.ZxingDecoder
import com.zenkit.scanner.domain.LuminanceFrame
import com.zenkit.scanner.domain.ScanConfig
import com.zenkit.scanner.domain.ScanResult

/**
 * CameraX 帧分析器：从 Y 平面提取亮度 → 按传感器方向旋正 → 裁切取景框区域 → ZXing 解码。
 * 在分析线程执行，限频减少无效功耗；运行参数每帧从 [config] 读取，修改后无需重建分析器。
 */
class CameraScanAnalyzer(
    private val decoder: ZxingDecoder,
    private val enabled: () -> Boolean,
    private val onResult: (ScanResult) -> Unit,
    private val config: () -> ScanConfig = { ScanConfig() },
    private val clock: () -> Long = { SystemClock.elapsedRealtime() },
) : ImageAnalysis.Analyzer {

    private var lastScanAt: Long? = null

    override fun analyze(image: ImageProxy) {
        if (!enabled()) {
            image.close()
            return
        }
        val currentConfig = config().normalized()
        val now = clock()
        val previous = lastScanAt
        if (previous != null && now - previous < currentConfig.minIntervalMs) {
            image.close()
            return
        }
        lastScanAt = now
        try {
            val plane = image.planes.firstOrNull()
            if (plane != null) {
                val frame = LuminanceFrame.fromPlane(
                    buffer = plane.buffer,
                    width = image.width,
                    height = image.height,
                    rowStride = plane.rowStride,
                    pixelStride = plane.pixelStride,
                )
                    .rotated(image.imageInfo.rotationDegrees)
                    .centerSquare(currentConfig.viewfinderCrop)
                val result = decoder.decode(frame, currentConfig.enabledFormats)
                if (result != null && enabled()) onResult(result)
            }
        } catch (_: Exception) {
            // 单帧解码异常按未识别处理，等待下一帧
        } finally {
            image.close()
        }
    }
}
