package com.zenkit.scanner.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.zenkit.scanner.camera.ScanCameraCapabilities
import com.zenkit.scanner.camera.ScanCameraController
import com.zenkit.scanner.data.ImageScanOutcome
import com.zenkit.scanner.data.ImageScanner
import com.zenkit.scanner.domain.ScanResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * 扫一扫 ViewModel：归并相机引擎回调与相册识别结果，输出 [ScannerUiState]。
 * [scope] 可注入测试用调度器；默认使用主线程作用域并在 onCleared 取消。
 */
class ScannerViewModel(
    private val controller: ScanCameraController,
    private val imageScanner: ImageScanner,
    scope: CoroutineScope? = null,
) : ViewModel(), ScanCameraController.Listener {

    private val _state = MutableStateFlow(ScannerUiState())
    val state: StateFlow<ScannerUiState> = _state.asStateFlow()

    private val ownScope: CoroutineScope? =
        if (scope == null) CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate) else null
    private val workScope: CoroutineScope = scope ?: ownScope!!
    private var imageJob: Job? = null
    /** 展示结果前手电筒是否开启，关闭结果页时据此恢复。 */
    private var torchBeforeResult = false

    init {
        controller.listener = this
    }

    override fun onCleared() {
        imageJob?.cancel()
        ownScope?.cancel()
        controller.release()
    }

    // ---------- 用户操作 ----------

    fun toggleTorch() {
        val current = _state.value
        if (!current.cameraReady || !current.hasFlashUnit || current.result != null) return
        val next = !current.torchOn
        _state.update { it.copy(torchOn = next) }
        controller.setTorch(next)
    }

    fun retryCamera() {
        torchBeforeResult = false
        _state.update { it.copy(cameraError = null, cameraReady = false, hasFlashUnit = false, torchOn = false) }
        // 先同步关闭引擎内的手电筒请求，避免重试绑定相机时又按旧请求点亮
        controller.setTorch(false)
        controller.retry()
    }

    /** 相册选图识别；识别中或已有结果时忽略重复请求。 */
    fun scanImage(uri: String) {
        val current = _state.value
        if (current.scanningImage || current.result != null) return
        _state.update { it.copy(scanningImage = true) }
        imageJob = workScope.launch {
            val outcome = runCatching { imageScanner.scan(uri) }
                .getOrElse { ImageScanOutcome.Failed("图片识别失败，请更换一张重试") }
            when (outcome) {
                is ImageScanOutcome.Found -> showResult(outcome.result)
                ImageScanOutcome.NotFound -> _state.update {
                    it.copy(scanningImage = false, message = "未在图片中识别到二维码或条形码")
                }
                is ImageScanOutcome.Failed -> _state.update {
                    it.copy(scanningImage = false, message = outcome.message)
                }
            }
        }
    }

    fun closeResult() {
        val current = _state.value
        if (current.result == null) return
        val restoreTorch = torchBeforeResult && current.hasFlashUnit && current.cameraReady
        torchBeforeResult = false
        _state.update { it.copy(result = null, torchOn = restoreTorch) }
        if (restoreTorch) controller.setTorch(true)
        controller.setScanningEnabled(true)
    }

    fun notify(message: String) {
        _state.update { it.copy(message = message) }
    }

    fun consumeMessage() {
        _state.update { it.copy(message = null) }
    }

    // ---------- 相机引擎回调 ----------

    override fun onCameraBound(capabilities: ScanCameraCapabilities) {
        val hasFlash = capabilities.hasFlashUnit
        val wasTorchOn = _state.value.torchOn
        _state.update {
            it.copy(
                cameraReady = true,
                cameraError = null,
                hasFlashUnit = hasFlash,
                torchOn = if (hasFlash) it.torchOn else false,
            )
        }
        if (!hasFlash && wasTorchOn) controller.setTorch(false)
    }

    override fun onCameraUnavailable(message: String) {
        _state.update {
            it.copy(
                cameraReady = false,
                hasFlashUnit = false,
                torchOn = false,
                cameraError = message,
            )
        }
    }

    override fun onBarcodeScanned(result: ScanResult) {
        val current = _state.value
        if (current.result != null || current.scanningImage) return
        showResult(result)
    }

    private fun showResult(result: ScanResult) {
        torchBeforeResult = _state.value.torchOn
        controller.setTorch(false)
        controller.setScanningEnabled(false)
        _state.update {
            it.copy(
                result = result,
                torchOn = false,
                scanningImage = false,
                cameraError = null,
            )
        }
    }

    companion object {
        fun factory(controller: ScanCameraController, imageScanner: ImageScanner): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { ScannerViewModel(controller, imageScanner) }
            }
    }
}
