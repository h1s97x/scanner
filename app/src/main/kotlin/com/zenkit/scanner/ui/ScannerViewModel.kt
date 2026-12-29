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
import com.zenkit.scanner.domain.ScanSettings
import com.zenkit.scanner.domain.ScanSettingsStore
import com.zenkit.scanner.domain.InMemoryScanSettingsStore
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
    settingsStore: ScanSettingsStore? = null,
    scope: CoroutineScope? = null,
    scheduler: ScanScheduler? = null,
) : ViewModel(), ScanCameraController.Listener {

    private val settingsStore: ScanSettingsStore = settingsStore ?: InMemoryScanSettingsStore()
    private val _state = MutableStateFlow(ScannerUiState(settings = this.settingsStore.load().normalized()))
    val state: StateFlow<ScannerUiState> = _state.asStateFlow()

    private val ownScope: CoroutineScope? =
        if (scope == null) CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate) else null
    private val workScope: CoroutineScope = scope ?: ownScope!!
    private val timer: ScanScheduler = scheduler ?: CoroutineScanScheduler(workScope)
    private var imageJob: Job? = null
    /** 展示结果前手电筒是否开启，关闭结果页时据此恢复。 */
    private var torchBeforeResult = false
    /** 手电筒自动关闭的定时任务。 */
    private var torchTimeout: ScanCancellable? = null

    init {
        controller.listener = this
        controller.setScanConfig(_state.value.settings.toScanConfig())
    }

    override fun onCleared() {
        imageJob?.cancel()
        cancelTorchTimeout()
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
        if (next) scheduleTorchTimeout() else cancelTorchTimeout()
    }

    fun retryCamera() {
        torchBeforeResult = false
        cancelTorchTimeout()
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
        if (restoreTorch) {
            controller.setTorch(true)
            scheduleTorchTimeout()
        }
        controller.setScanningEnabled(true)
    }

    fun notify(message: String) {
        _state.update { it.copy(message = message) }
    }

    fun updateSettings(settings: ScanSettings) {
        val normalized = settings.normalized()
        val current = _state.value.settings
        if (normalized == current) return
        _state.update { it.copy(settings = normalized) }
        settingsStore.save(normalized)
        controller.setScanConfig(normalized.toScanConfig())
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
        if (!hasFlash && wasTorchOn) {
            cancelTorchTimeout()
            controller.setTorch(false)
        }
    }

    override fun onCameraUnavailable(message: String) {
        cancelTorchTimeout()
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
        cancelTorchTimeout()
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

    private fun scheduleTorchTimeout() {
        cancelTorchTimeout()
        torchTimeout = timer.schedule(TORCH_TIMEOUT_MS) {
            torchTimeout = null
            val current = _state.value
            if (!current.torchOn || current.result != null) return@schedule
            _state.update { it.copy(torchOn = false, message = "手电筒已自动关闭") }
            controller.setTorch(false)
        }
    }

    private fun cancelTorchTimeout() {
        torchTimeout?.cancel()
        torchTimeout = null
    }

    companion object {
        /** 手电筒持续开启的默认上限，避免忘记关闭导致耗电与发热。 */
        const val TORCH_TIMEOUT_MS = 60_000L

        fun factory(
            controller: ScanCameraController,
            imageScanner: ImageScanner,
            settingsStore: ScanSettingsStore? = null,
        ): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { ScannerViewModel(controller, imageScanner, settingsStore) }
            }
    }
}
