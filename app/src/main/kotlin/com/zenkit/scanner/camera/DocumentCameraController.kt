package com.zenkit.scanner.camera

import androidx.camera.view.PreviewView
import androidx.lifecycle.LifecycleOwner

/** 文档扫描相机抽象：预览 + 单张拍照落盘，界面与 ViewModel 通过它驱动 CameraX。 */
interface DocumentCameraController {
    interface Listener {
        fun onDocumentCameraBound(hasFlashUnit: Boolean)

        fun onDocumentCameraUnavailable(message: String)

        /** 拍照并写入应用私有目录成功，返回 JPEG 绝对路径。 */
        fun onDocumentCaptureSaved(path: String)

        fun onDocumentCaptureFailed(message: String)
    }

    var listener: Listener?

    /** 绑定预览并准备拍照；需在主线程调用。 */
    fun attach(owner: LifecycleOwner, view: PreviewView)

    /** 解绑预览与拍照用例，不清理 listener。 */
    fun detach()

    /** 相机打开失败后由界面「重试」触发。 */
    fun retry()

    fun setTorch(enabled: Boolean)

    /** 触发一次拍照，结果通过 listener 回调（主线程）。 */
    fun capture()

    /** ViewModel 销毁时调用：解绑并清空会话状态。 */
    fun release()
}
