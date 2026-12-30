package com.zenkit.scanner.camera

import com.zenkit.scanner.domain.ScanConfig
import com.zenkit.scanner.domain.ScanResult

data class ScanCameraCapabilities(
    val hasFlashUnit: Boolean,
    val minZoomRatio: Float = 1f,
    val maxZoomRatio: Float = 1f,
)

/** 相机扫描引擎抽象：界面与 ViewModel 通过它驱动 CameraX，便于单测替换。 */
interface ScanCameraController {
    interface Listener {
        fun onCameraBound(capabilities: ScanCameraCapabilities)
        fun onCameraUnavailable(message: String)
        fun onBarcodeScanned(result: ScanResult)
        fun onFocusCompleted(success: Boolean) {}
    }

    var listener: Listener?

    /** 绑定预览并开始取帧；需在主线程调用。 */
    fun attach(owner: androidx.lifecycle.LifecycleOwner, view: androidx.camera.view.PreviewView)

    /** 解绑预览并停止分析，不清理 listener。 */
    fun detach()

    /** 相机打开失败后由界面「重试」触发。 */
    fun retry()

    fun setTorch(enabled: Boolean)

    fun setScanningEnabled(enabled: Boolean)

    /** 应用帧分辨率、分析间隔与取景裁切比例；已绑定时立即生效。 */
    fun setScanConfig(config: ScanConfig)

    /** 设置变焦倍率（以 1x 为基准，超出设备能力范围时由引擎钳制）。 */
    fun setZoomRatio(ratio: Float)

    /** 在预览画面归一化坐标 [0,1] 处触发自动对焦/测光。 */
    fun focusAt(normalizedX: Float, normalizedY: Float)

    /** 在预览画面归一化坐标 [0,1] 处锁定对焦与曝光（长按画面触发），锁定后不再自动取消。 */
    fun lockFocusAt(normalizedX: Float, normalizedY: Float)

    /** 解除对焦与曝光锁定，恢复连续自动对焦测光。 */
    fun unlockFocus()

    /** ViewModel 销毁时调用：释放相机与分析线程，之后不再使用该实例。 */
    fun release()
}
