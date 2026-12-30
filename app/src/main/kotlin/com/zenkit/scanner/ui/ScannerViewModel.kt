package com.zenkit.scanner.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.zenkit.scanner.camera.ScanCameraCapabilities
import com.zenkit.scanner.camera.ScanCameraController
import com.zenkit.scanner.data.ImageScanOutcome
import com.zenkit.scanner.data.ImageScanner
import com.zenkit.scanner.domain.ImageScanBatch
import com.zenkit.scanner.domain.ImageScanGroup
import com.zenkit.scanner.domain.InMemoryScanHistoryStore
import com.zenkit.scanner.domain.InMemoryScanSettingsStore
import com.zenkit.scanner.domain.ScanBatch
import com.zenkit.scanner.domain.ScanHistory
import com.zenkit.scanner.domain.ScanHistoryStore
import com.zenkit.scanner.domain.ScanResult
import com.zenkit.scanner.domain.ScanSettings
import com.zenkit.scanner.domain.ScanSettingsStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.ensureActive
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
    historyStore: ScanHistoryStore? = null,
    scope: CoroutineScope? = null,
    scheduler: ScanScheduler? = null,
) : ViewModel(), ScanCameraController.Listener {

    private val settingsStore: ScanSettingsStore = settingsStore ?: InMemoryScanSettingsStore()
    private val historyStore: ScanHistoryStore = historyStore ?: InMemoryScanHistoryStore()
    private val _state = MutableStateFlow(
        ScannerUiState(
            settings = this.settingsStore.load().normalized(),
            history = this.historyStore.load().take(ScanHistory.MAX_ITEMS),
        ),
    )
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

    /** 连续扫码模式下自动回到取景的定时任务。 */
    private var continuousResume: ScanCancellable? = null

    /** 设置 / 历史底部面板是否打开；打开期间暂停实时扫描并忽略扫码回调。 */
    private var sheetsOpen = false

    init {
        controller.listener = this
        controller.setScanConfig(_state.value.settings.toScanConfig())
    }

    override fun onCleared() {
        imageJob?.cancel()
        cancelTorchTimeout()
        cancelContinuousResume()
        ownScope?.cancel()
        controller.release()
    }

    // ---------- 用户操作 ----------

    fun toggleTorch() {
        val current = _state.value
        if (
            !current.cameraReady ||
            !current.hasFlashUnit ||
            current.result != null ||
            current.resultOptions.isNotEmpty() ||
            current.imageScanGroups.isNotEmpty()
        ) {
            return
        }
        val next = !current.torchOn
        _state.update { it.copy(torchOn = next) }
        controller.setTorch(next)
        if (next) scheduleTorchTimeout() else cancelTorchTimeout()
    }

    fun retryCamera() {
        torchBeforeResult = false
        cancelTorchTimeout()
        cancelContinuousResume()
        _state.update {
            it.copy(
                cameraError = null,
                cameraReady = false,
                hasFlashUnit = false,
                torchOn = false,
                zoomRatio = 1f,
                maxZoomRatio = 1f,
                focusLocked = false,
            )
        }
        controller.setZoomRatio(1f)
        // 先同步关闭引擎内的手电筒请求，避免重试绑定相机时又按旧请求点亮
        controller.setTorch(false)
        controller.retry()
    }

    /** 相册选图识别；识别中或已有结果时忽略重复请求。 */
    fun scanImage(uri: String) {
        if (uri.isBlank()) return
        scanImages(listOf(uri))
    }

    /** 相册多选批量识别：逐张解码并按图片分组，完成后按结果数量展示结果页、单图选择面板或多图结果面板。 */
    fun scanImages(uris: List<String>) {
        val targets = uris.asSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(ImageScanBatch.MAX_IMAGES)
            .toList()
        if (targets.isEmpty()) return
        val current = _state.value
        if (
            current.scanningImage ||
            current.result != null ||
            current.resultOptions.isNotEmpty() ||
            current.imageScanGroups.isNotEmpty()
        ) {
            return
        }
        val formats = current.settings.enabledFormats
        _state.update { it.copy(scanningImage = true, imageScanCompleted = 0, imageScanTotal = targets.size) }
        imageJob = workScope.launch {
            val groups = mutableListOf<ImageScanGroup>()
            targets.forEachIndexed { index, uri ->
                ensureActive()
                val outcome = try {
                    imageScanner.scan(uri, formats)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Throwable) {
                    ImageScanOutcome.Failed("图片识别失败，请更换一张重试")
                }
                // 识别过程中被用户取消时丢弃本轮结果，不再更新进度或展示面板
                ensureActive()
                val group = when (outcome) {
                    is ImageScanOutcome.Found -> ImageScanGroup(index + 1, uri, results = listOf(outcome.result))
                    is ImageScanOutcome.Multiple -> ImageScanGroup(index + 1, uri, results = outcome.results)
                    ImageScanOutcome.NotFound -> ImageScanGroup(index + 1, uri)
                    is ImageScanOutcome.Failed -> ImageScanGroup(index + 1, uri, error = outcome.message)
                }
                groups += group
                _state.update { it.copy(imageScanCompleted = index + 1) }
            }
            ensureActive()
            finishImageScan(groups)
        }
    }

    /** 取消正在进行的相册批量识别，回到取景并提示已取消；没有识别任务时忽略。 */
    fun cancelImageScan() {
        if (!_state.value.scanningImage) return
        imageJob?.cancel()
        imageJob = null
        _state.update {
            it.copy(
                scanningImage = false,
                imageScanCompleted = 0,
                imageScanTotal = 0,
                message = "已取消识别",
            )
        }
    }

    /** 接收系统分享面板或快捷方式传入的图片：先收起当前结果或选择面板，再立即识别。 */
    fun scanSharedImage(uri: String) {
        if (uri.isBlank()) return
        scanSharedImages(listOf(uri))
    }

    /** 接收系统分享面板传入的多张图片：先收起当前结果或选择面板，再按相册批量流程逐张识别。 */
    fun scanSharedImages(uris: List<String>) {
        val targets = uris.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (targets.isEmpty()) return
        if (_state.value.scanningImage) return
        resetToScanning()
        if (targets.size > ImageScanBatch.MAX_IMAGES) {
            notify("单次最多识别 ${ImageScanBatch.MAX_IMAGES} 张，已取前 ${ImageScanBatch.MAX_IMAGES} 张")
        }
        scanImages(targets)
    }

    /** 设置或历史面板开合时暂停 / 恢复实时扫描，避免面板操作期间被扫码结果打断。 */
    fun setSheetsOpen(open: Boolean) {
        if (sheetsOpen == open) return
        sheetsOpen = open
        updateScanningEnabled()
    }

    /** 收起结果页、一图多码选择面板与多图结果面板，回到取景扫描状态（供快捷方式/小组件重新打开使用）。 */
    fun resetToScanning() {
        if (_state.value.result != null) closeResult()
        if (_state.value.resultOptions.isNotEmpty()) dismissImageResults()
        if (_state.value.imageScanGroups.isNotEmpty()) dismissImageGroups()
    }

    private fun finishImageScan(groups: List<ImageScanGroup>) {
        val nonEmpty = groups.filter { it.results.isNotEmpty() }
        val allResults = nonEmpty.flatMap { it.results }
        when {
            allResults.isEmpty() -> _state.update {
                it.copy(
                    scanningImage = false,
                    imageScanCompleted = 0,
                    imageScanTotal = 0,
                    message = ImageScanBatch.emptyMessage(groups),
                )
            }
            allResults.size == 1 -> showResult(allResults.first(), alternatives = nonEmpty.first().results)
            groups.size == 1 -> {
                torchBeforeResult = _state.value.torchOn
                pauseScanning()
                _state.update {
                    it.copy(
                        scanningImage = false,
                        imageScanCompleted = 0,
                        imageScanTotal = 0,
                        torchOn = false,
                        resultOptions = groups.first().results,
                    )
                }
            }
            else -> {
                torchBeforeResult = _state.value.torchOn
                pauseScanning()
                _state.update {
                    it.copy(
                        scanningImage = false,
                        imageScanCompleted = 0,
                        imageScanTotal = 0,
                        torchOn = false,
                        imageScanGroups = groups,
                    )
                }
            }
        }
    }

    /** 从一图多码候选里选定一条结果并展示，同时保留同图候选以便在结果页切换。 */
    fun selectImageResult(result: ScanResult) {
        val options = _state.value.resultOptions
        if (options.isEmpty() || result !in options) return
        presentResult(result, alternatives = options)
    }

    /** 从多图结果面板选定某张图片中的一条结果并展示，可在结果页切换该图的其他码。 */
    fun selectImageGroupResult(result: ScanResult) {
        val groups = _state.value.imageScanGroups
        if (groups.isEmpty()) return
        val group = groups.firstOrNull { result in it.results } ?: return
        presentResult(result, autoResume = false, alternatives = group.results)
    }

    /** 在结果页切换同一张图片中识别到的其他码，并写入历史。 */
    fun switchResultAlternative(result: ScanResult) {
        val current = _state.value
        if (current.result == null || result == current.result) return
        if (result !in current.resultAlternatives) return
        val nextHistory = ScanHistory.prepend(current.history, result)
        historyStore.save(nextHistory)
        _state.update { it.copy(result = result, history = nextHistory) }
    }

    /** 关闭一图多码选择面板，回到取景。 */
    fun dismissImageResults() {
        val current = _state.value
        if (current.resultOptions.isEmpty()) return
        val restoreTorch = torchBeforeResult && current.hasFlashUnit && current.cameraReady
        torchBeforeResult = false
        cancelContinuousResume()
        _state.update { it.copy(resultOptions = emptyList(), torchOn = restoreTorch) }
        if (restoreTorch) {
            controller.setTorch(true)
            scheduleTorchTimeout()
        }
        updateScanningEnabled()
    }

    /** 关闭多图结果面板，回到取景并恢复手电筒。 */
    fun dismissImageGroups() {
        val current = _state.value
        if (current.imageScanGroups.isEmpty()) return
        val restoreTorch = torchBeforeResult && current.hasFlashUnit && current.cameraReady
        torchBeforeResult = false
        cancelContinuousResume()
        _state.update { it.copy(imageScanGroups = emptyList(), torchOn = restoreTorch) }
        if (restoreTorch) {
            controller.setTorch(true)
            scheduleTorchTimeout()
        }
        updateScanningEnabled()
    }

    fun closeResult() {
        val current = _state.value
        cancelContinuousResume()
        if (current.result == null) return
        val restoreTorch = torchBeforeResult && current.hasFlashUnit && current.cameraReady
        torchBeforeResult = false
        _state.update {
            it.copy(
                result = null,
                resultAlternatives = emptyList(),
                torchOn = restoreTorch,
                continuousPreview = false,
            )
        }
        if (restoreTorch) {
            controller.setTorch(true)
            scheduleTorchTimeout()
        }
        updateScanningEnabled()
    }

    fun notify(message: String) {
        _state.update { it.copy(message = message) }
    }

    /** 从历史列表打开某条结果：不触发连续模式的自动恢复倒计时。 */
    fun openHistory(result: ScanResult) {
        val current = _state.value
        if (current.scanningImage || current.resultOptions.isNotEmpty() || current.imageScanGroups.isNotEmpty()) return
        showResult(result, autoResume = false)
    }

    fun clearHistory() {
        if (_state.value.history.isEmpty()) return
        historyStore.save(emptyList())
        _state.update { it.copy(history = emptyList()) }
    }

    /** 清空当前批量扫描会话累积的结果。 */
    fun clearBatch() {
        if (_state.value.batchItems.isEmpty()) return
        _state.update { it.copy(batchItems = emptyList()) }
    }

    fun updateSettings(settings: ScanSettings) {
        val normalized = settings.normalized()
        val current = _state.value.settings
        if (normalized == current) return
        val disableContinuous = !normalized.continuousMode
        if (disableContinuous) cancelContinuousResume()
        _state.update {
            it.copy(
                settings = normalized,
                // 轻提示期间关闭连续扫码时转为完整结果页，避免横幅停留在不会自动关闭的状态
                continuousPreview = if (disableContinuous) false else it.continuousPreview,
                // 关闭连续扫码后结束当前批量会话，避免下次开启时残留旧结果
                batchItems = if (normalized.continuousMode) it.batchItems else emptyList(),
            )
        }
        settingsStore.save(normalized)
        controller.setScanConfig(normalized.toScanConfig())
    }

    /** 双指或滑块变焦：限制在设备支持的倍率区间内。 */
    fun setZoomRatio(ratio: Float) {
        val current = _state.value
        if (
            !current.cameraReady ||
            current.result != null ||
            current.resultOptions.isNotEmpty() ||
            current.imageScanGroups.isNotEmpty()
        ) {
            return
        }
        val max = current.maxZoomRatio.coerceAtLeast(1f)
        val clamped = ratio.coerceIn(1f, max)
        if (kotlin.math.abs(clamped - current.zoomRatio) < ZOOM_EPSILON) return
        _state.update { it.copy(zoomRatio = clamped) }
        controller.setZoomRatio(clamped)
    }

    /** 点击取景画面触发自动对焦/测光；若此前已锁定对焦与曝光则先解除锁定。 */
    fun focusAt(normalizedX: Float, normalizedY: Float) {
        val current = _state.value
        if (
            !current.cameraReady ||
            current.result != null ||
            current.resultOptions.isNotEmpty() ||
            current.imageScanGroups.isNotEmpty()
        ) {
            return
        }
        if (current.focusLocked) {
            controller.unlockFocus()
            _state.update { it.copy(focusLocked = false) }
        }
        controller.focusAt(normalizedX.coerceIn(0f, 1f), normalizedY.coerceIn(0f, 1f))
    }

    /** 长按取景画面：在指定位置锁定对焦与曝光，锁定后点击画面解除。 */
    fun lockFocusAt(normalizedX: Float, normalizedY: Float) {
        val current = _state.value
        if (
            !current.cameraReady ||
            current.result != null ||
            current.resultOptions.isNotEmpty() ||
            current.imageScanGroups.isNotEmpty()
        ) {
            return
        }
        controller.lockFocusAt(normalizedX.coerceIn(0f, 1f), normalizedY.coerceIn(0f, 1f))
        _state.update { it.copy(focusLocked = true) }
    }

    fun consumeMessage() {
        _state.update { it.copy(message = null) }
    }

    // ---------- 相机引擎回调 ----------

    override fun onCameraBound(capabilities: ScanCameraCapabilities) {
        val hasFlash = capabilities.hasFlashUnit
        val wasTorchOn = _state.value.torchOn
        val maxZoom = capabilities.maxZoomRatio.coerceAtLeast(1f)
        _state.update {
            it.copy(
                cameraReady = true,
                cameraError = null,
                hasFlashUnit = hasFlash,
                torchOn = if (hasFlash) it.torchOn else false,
                maxZoomRatio = maxZoom,
                zoomRatio = it.zoomRatio.coerceIn(1f, maxZoom),
                focusLocked = false,
            )
        }
        if (!hasFlash && wasTorchOn) {
            cancelTorchTimeout()
            controller.setTorch(false)
        }
    }

    override fun onCameraUnavailable(message: String) {
        cancelTorchTimeout()
        // 连续扫码轻提示仍由原定时任务自动收起，避免相机异常时横幅永久停留
        _state.update {
            it.copy(
                cameraReady = false,
                hasFlashUnit = false,
                torchOn = false,
                cameraError = message,
                zoomRatio = 1f,
                maxZoomRatio = 1f,
                focusLocked = false,
            )
        }
    }

    override fun onBarcodeScanned(result: ScanResult) {
        val current = _state.value
        if (
            sheetsOpen ||
            current.result != null ||
            current.scanningImage ||
            current.resultOptions.isNotEmpty() ||
            current.imageScanGroups.isNotEmpty()
        ) {
            return
        }
        showResult(result)
    }

    override fun onFocusCompleted(success: Boolean) {
        if (success) return
        val current = _state.value
        if (
            !current.cameraReady ||
            current.result != null ||
            current.resultOptions.isNotEmpty() ||
            current.imageScanGroups.isNotEmpty()
        ) {
            return
        }
        _state.update { it.copy(message = "对焦失败，请调整距离后重试") }
    }

    private fun updateScanningEnabled() {
        val current = _state.value
        val enabled = !sheetsOpen &&
            current.result == null &&
            current.resultOptions.isEmpty() &&
            current.imageScanGroups.isEmpty()
        controller.setScanningEnabled(enabled)
    }

    private fun pauseScanning() {
        cancelTorchTimeout()
        cancelContinuousResume()
        controller.setTorch(false)
        controller.setScanningEnabled(false)
        if (_state.value.focusLocked) {
            controller.unlockFocus()
            _state.update { it.copy(focusLocked = false) }
        }
    }

    private fun presentResult(
        result: ScanResult,
        autoResume: Boolean = true,
        alternatives: List<ScanResult> = emptyList(),
    ) {
        val nextHistory = ScanHistory.prepend(_state.value.history, result)
        historyStore.save(nextHistory)
        val continuousPreview = autoResume && _state.value.settings.continuousMode
        val batchItems = if (continuousPreview) ScanBatch.add(_state.value.batchItems, result) else _state.value.batchItems
        _state.update {
            it.copy(
                result = result,
                continuousPreview = continuousPreview,
                resultOptions = emptyList(),
                resultAlternatives = alternatives,
                imageScanGroups = emptyList(),
                imageScanCompleted = 0,
                imageScanTotal = 0,
                torchOn = false,
                scanningImage = false,
                history = nextHistory,
                batchItems = batchItems,
            )
        }
        if (continuousPreview) {
            continuousResume = timer.schedule(CONTINUOUS_RESUME_DELAY_MS) {
                continuousResume = null
                if (_state.value.result != null) closeResult()
            }
        }
    }

    private fun showResult(
        result: ScanResult,
        autoResume: Boolean = true,
        alternatives: List<ScanResult> = emptyList(),
    ) {
        torchBeforeResult = _state.value.torchOn
        pauseScanning()
        presentResult(result, autoResume, alternatives)
    }

    private fun cancelContinuousResume() {
        continuousResume?.cancel()
        continuousResume = null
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

        /** 连续扫码模式下结果轻提示的停留时长，之后自动回到取景。 */
        const val CONTINUOUS_RESUME_DELAY_MS = 1_800L
        private const val ZOOM_EPSILON = 0.01f

        fun factory(
            controller: ScanCameraController,
            imageScanner: ImageScanner,
            settingsStore: ScanSettingsStore? = null,
            historyStore: ScanHistoryStore? = null,
        ): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { ScannerViewModel(controller, imageScanner, settingsStore, historyStore) }
            }
    }
}
