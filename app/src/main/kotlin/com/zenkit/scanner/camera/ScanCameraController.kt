package com.zenkit.scanner.camera

import com.zenkit.scanner.domain.ScanConfig
import com.zenkit.scanner.domain.ScanResult

data class ScanCameraCapabilities(
    val hasFlashUnit: Boolean,
)

/** 相机扫描引擎抽象：界面与 ViewModel 通过它驱动 CameraX，便于单测替换。 */
interface ScanCameraController {
    interface Listener {
        fun onCameraBound(capabilities: ScanCameraCapabilities)
        fun onCameraUnavailable(message: String)
        fun onBarcodeScanned(result: ScanResult)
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

    /** ViewModel 销毁时调用：释放相机与分析线程，之后不再使用该实例。 */
    fun release()
}
