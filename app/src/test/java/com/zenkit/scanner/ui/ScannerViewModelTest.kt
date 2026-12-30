package com.zenkit.scanner.ui

import androidx.camera.view.PreviewView
import androidx.lifecycle.LifecycleOwner
import com.zenkit.scanner.camera.ScanCameraCapabilities
import com.zenkit.scanner.camera.ScanCameraController
import com.zenkit.scanner.data.ImageScanOutcome
import com.zenkit.scanner.data.ImageScanner
import com.zenkit.scanner.domain.ImageScanBatch
import com.zenkit.scanner.domain.InMemoryScanHistoryStore
import com.zenkit.scanner.domain.InMemoryScanSettingsStore
import com.zenkit.scanner.domain.ScanFormat
import com.zenkit.scanner.domain.ScanHistory
import com.zenkit.scanner.domain.ScanHistoryStore
import com.zenkit.scanner.domain.ScanResult
import com.zenkit.scanner.domain.ScanSettings
import com.zenkit.scanner.domain.ScanSettingsStore
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private class FakeCameraController : ScanCameraController {
    override var listener: ScanCameraController.Listener? = null
    val calls = mutableListOf<String>()
    var lastConfig: com.zenkit.scanner.domain.ScanConfig? = null

    override fun attach(owner: LifecycleOwner, view: PreviewView) {
        calls += "attach"
    }

    override fun detach() {
        calls += "detach"
    }

    override fun retry() {
        calls += "retry"
    }

    override fun setTorch(enabled: Boolean) {
        calls += "setTorch:$enabled"
    }

    override fun setScanningEnabled(enabled: Boolean) {
        calls += "setScanningEnabled:$enabled"
    }

    override fun setScanConfig(config: com.zenkit.scanner.domain.ScanConfig) {
        lastConfig = config
        calls += "setScanConfig:${config.frameWidth}x${config.frameHeight}/${config.minIntervalMs}/${config.viewfinderCrop}"
    }

    override fun setZoomRatio(ratio: Float) {
        calls += "setZoomRatio:$ratio"
    }

    override fun focusAt(normalizedX: Float, normalizedY: Float) {
        calls += "focusAt:$normalizedX,$normalizedY"
    }

    override fun lockFocusAt(normalizedX: Float, normalizedY: Float) {
        calls += "lockFocusAt:$normalizedX,$normalizedY"
    }

    override fun unlockFocus() {
        calls += "unlockFocus"
    }

    override fun release() {
        calls += "release"
        listener = null
    }
}

private class ManualScheduler : ScanScheduler {
    private class Task(val delayMs: Long, val action: () -> Unit) : ScanCancellable {
        var cancelled = false
        override fun cancel() {
            cancelled = true
        }
    }

    private val tasks = mutableListOf<Task>()
    val pending: List<Pair<Long, () -> Unit>> get() = tasks.filter { !it.cancelled }.map { it.delayMs to it.action }
    val actions: List<() -> Unit> get() = tasks.map { it.action }
    val lastDelayMs: Long get() = tasks.last().delayMs

    override fun schedule(delayMs: Long, action: () -> Unit): ScanCancellable =
        Task(delayMs, action).also { tasks += it }

    /** 触发最早一个未取消的延时任务。 */
    fun runNext(): Boolean {
        val task = tasks.firstOrNull { !it.cancelled } ?: return false
        task.cancelled = true
        task.action()
        return true
    }
}

private class FakeImageScanner : ImageScanner {
    val sources = mutableListOf<String>()
    val receivedFormats = mutableListOf<Set<ScanFormat>>()
    var outcome: ImageScanOutcome = ImageScanOutcome.NotFound
    val outcomes = mutableMapOf<String, ImageScanOutcome>()
    var gate: CompletableDeferred<ImageScanOutcome>? = null
    var error: Throwable? = null

    override suspend fun scan(uri: String, formats: Set<ScanFormat>): ImageScanOutcome {
        sources += uri
        receivedFormats += formats
        gate?.let { return it.await() }
        error?.let { throw it }
        return outcomes[uri] ?: outcome
    }
}

class ScannerViewModelTest {

    private val controller = FakeCameraController()
    private val scanner = FakeImageScanner()

    private fun newViewModel(
        scheduler: ScanScheduler? = null,
        settingsStore: ScanSettingsStore? = null,
        historyStore: ScanHistoryStore? = null,
    ) = ScannerViewModel(
        controller = controller,
        imageScanner = scanner,
        settingsStore = settingsStore,
        historyStore = historyStore,
        scope = CoroutineScope(Dispatchers.Unconfined),
        scheduler = scheduler,
    )

    private fun bindCamera(hasFlashUnit: Boolean = true) {
        controller.listener?.onCameraBound(ScanCameraCapabilities(hasFlashUnit = hasFlashUnit))
    }

    @Test
    fun initialStateRegistersListener() {
        val viewModel = newViewModel()
        val state = viewModel.state.value

        assertNull(state.result)
        assertFalse(state.continuousPreview)
        assertFalse(state.torchOn)
        assertFalse(state.hasFlashUnit)
        assertFalse(state.cameraReady)
        assertNull(state.cameraError)
        assertFalse(state.scanningImage)
        assertNull(state.message)
        assertTrue(state.batchItems.isEmpty())
        assertTrue(controller.listener === viewModel)
    }

    @Test
    fun cameraBoundReportsFlashCapability() {
        val viewModel = newViewModel()

        bindCamera(hasFlashUnit = true)
        assertTrue(viewModel.state.value.cameraReady)
        assertTrue(viewModel.state.value.hasFlashUnit)
        assertNull(viewModel.state.value.cameraError)

        bindCamera(hasFlashUnit = false)
        assertFalse(viewModel.state.value.hasFlashUnit)
    }

    @Test
    fun cameraRebindWithoutFlashTurnsOffTorchAndCancelsTimeout() {
        val scheduler = ManualScheduler()
        val viewModel = newViewModel(scheduler)
        bindCamera(hasFlashUnit = true)
        viewModel.toggleTorch()
        assertEquals(1, scheduler.pending.size)
        controller.calls.clear()

        bindCamera(hasFlashUnit = false)
        val state = viewModel.state.value
        assertTrue(state.cameraReady)
        assertFalse(state.hasFlashUnit)
        assertFalse(state.torchOn)
        assertEquals(listOf("setTorch:false"), controller.calls)
        assertTrue(scheduler.pending.isEmpty())
    }

    @Test
    fun defaultInMemoryStoresAreUsedWhenNotProvided() {
        val viewModel = ScannerViewModel(
            controller = controller,
            imageScanner = scanner,
            scope = CoroutineScope(Dispatchers.Unconfined),
        )
        bindCamera()
        val result = ScanResult("default-store", ScanFormat.QR_CODE)
        scanner.outcome = ImageScanOutcome.Found(result)

        viewModel.scanImage("content://media/picker/21")

        assertEquals(result, viewModel.state.value.result)
        assertEquals(listOf(result), viewModel.state.value.history)
    }

    @Test
    fun torchTogglesOnlyWhenReadyWithFlash() {
        val viewModel = newViewModel()
        controller.calls.clear()

        // 尚未绑定相机
        viewModel.toggleTorch()
        assertFalse(viewModel.state.value.torchOn)
        assertTrue(controller.calls.isEmpty())

        bindCamera(hasFlashUnit = true)
        viewModel.toggleTorch()
        assertTrue(viewModel.state.value.torchOn)
        assertEquals(listOf("setTorch:true"), controller.calls)

        viewModel.toggleTorch()
        assertFalse(viewModel.state.value.torchOn)
        assertEquals(listOf("setTorch:true", "setTorch:false"), controller.calls)

        // 无闪光灯设备忽略开关
        controller.calls.clear()
        bindCamera(hasFlashUnit = false)
        viewModel.toggleTorch()
        assertFalse(viewModel.state.value.torchOn)
        assertTrue(controller.calls.isEmpty())
    }

    @Test
    fun barcodeScanShowsResultStopsScanningAndTurnsOffTorch() {
        val viewModel = newViewModel()
        bindCamera(hasFlashUnit = true)
        viewModel.toggleTorch()
        controller.calls.clear()

        val result = ScanResult("https://example.com/scan", ScanFormat.QR_CODE)
        controller.listener!!.onBarcodeScanned(result)

        val state = viewModel.state.value
        assertEquals(result, state.result)
        assertFalse(state.torchOn)
        assertEquals(listOf("setTorch:false", "setScanningEnabled:false"), controller.calls)

        // 结果展示中忽略后续重复扫描
        controller.calls.clear()
        controller.listener!!.onBarcodeScanned(ScanResult("other", ScanFormat.CODE_128))
        assertEquals(result, viewModel.state.value.result)
        assertTrue(controller.calls.isEmpty())
    }

    @Test
    fun closeResultResumesScanning() {
        val viewModel = newViewModel()
        bindCamera()
        controller.listener!!.onBarcodeScanned(ScanResult("hello", ScanFormat.QR_CODE))
        controller.calls.clear()

        viewModel.closeResult()
        assertNull(viewModel.state.value.result)
        assertEquals(listOf("setScanningEnabled:true"), controller.calls)

        // 无结果时重复关闭不产生副作用
        controller.calls.clear()
        viewModel.closeResult()
        assertTrue(controller.calls.isEmpty())
    }

    @Test
    fun closeResultRestoresTorchThatWasOnBeforeScan() {
        val viewModel = newViewModel()
        bindCamera(hasFlashUnit = true)
        viewModel.toggleTorch()
        controller.calls.clear()

        controller.listener!!.onBarcodeScanned(ScanResult("https://example.com/scan", ScanFormat.QR_CODE))
        assertFalse(viewModel.state.value.torchOn)
        assertEquals(listOf("setTorch:false", "setScanningEnabled:false"), controller.calls)

        controller.calls.clear()
        viewModel.closeResult()
        assertNull(viewModel.state.value.result)
        assertTrue(viewModel.state.value.torchOn)
        assertEquals(listOf("setTorch:true", "setScanningEnabled:true"), controller.calls)

        // 恢复只发生一次
        controller.calls.clear()
        viewModel.closeResult()
        assertTrue(controller.calls.isEmpty())
    }

    @Test
    fun closeResultRestoresTorchAfterAlbumScan() {
        val viewModel = newViewModel()
        bindCamera(hasFlashUnit = true)
        viewModel.toggleTorch()
        controller.calls.clear()
        scanner.outcome = ImageScanOutcome.Found(ScanResult("album", ScanFormat.CODE_128))

        viewModel.scanImage("content://media/picker/8")
        assertFalse(viewModel.state.value.torchOn)
        assertNotNull(viewModel.state.value.result)

        controller.calls.clear()
        viewModel.closeResult()
        assertNull(viewModel.state.value.result)
        assertTrue(viewModel.state.value.torchOn)
        assertEquals(listOf("setTorch:true", "setScanningEnabled:true"), controller.calls)
    }

    @Test
    fun closeResultSkipsTorchRestoreWhenCameraLostFlash() {
        val viewModel = newViewModel()
        bindCamera(hasFlashUnit = true)
        viewModel.toggleTorch()
        controller.listener!!.onBarcodeScanned(ScanResult("hello", ScanFormat.QR_CODE))
        controller.listener!!.onCameraUnavailable("相机已断开")
        controller.calls.clear()

        viewModel.closeResult()
        assertNull(viewModel.state.value.result)
        assertFalse(viewModel.state.value.torchOn)
        assertEquals(listOf("setScanningEnabled:true"), controller.calls)
    }

    @Test
    fun torchToggleIgnoredWhileResultVisible() {
        val viewModel = newViewModel()
        bindCamera(hasFlashUnit = true)
        controller.listener!!.onBarcodeScanned(ScanResult("hello", ScanFormat.QR_CODE))
        controller.calls.clear()

        viewModel.toggleTorch()
        assertFalse(viewModel.state.value.torchOn)
        assertTrue(controller.calls.isEmpty())
    }

    @Test
    fun torchAutoOffAfterTimeout() {
        val scheduler = ManualScheduler()
        val viewModel = newViewModel(scheduler)
        bindCamera(hasFlashUnit = true)
        viewModel.toggleTorch()
        assertEquals(ScannerViewModel.TORCH_TIMEOUT_MS, scheduler.lastDelayMs)

        controller.calls.clear()
        assertTrue(scheduler.runNext())
        assertFalse(viewModel.state.value.torchOn)
        assertEquals("手电筒已自动关闭", viewModel.state.value.message)
        assertEquals(listOf("setTorch:false"), controller.calls)
    }

    @Test
    fun staleTorchTimeoutIgnoredAfterManualOff() {
        val scheduler = ManualScheduler()
        val viewModel = newViewModel(scheduler)
        bindCamera(hasFlashUnit = true)
        viewModel.toggleTorch()
        viewModel.toggleTorch()
        controller.calls.clear()

        // 模拟调度器取消与执行并发交错：已取消任务的迟到回调不得改写状态
        scheduler.actions.last().invoke()
        assertFalse(viewModel.state.value.torchOn)
        assertNull(viewModel.state.value.message)
        assertTrue(controller.calls.isEmpty())
    }

    @Test
    fun torchManualOffAndResultCancelTimeout() {
        val scheduler = ManualScheduler()
        val viewModel = newViewModel(scheduler)
        bindCamera(hasFlashUnit = true)
        viewModel.toggleTorch()
        viewModel.toggleTorch()
        assertTrue(scheduler.pending.isEmpty())
        assertFalse(scheduler.runNext())

        viewModel.toggleTorch()
        controller.listener!!.onBarcodeScanned(ScanResult("hello", ScanFormat.QR_CODE))
        assertTrue(scheduler.pending.isEmpty())

        // 关闭结果页恢复手电筒后重新计时
        viewModel.closeResult()
        assertEquals(1, scheduler.pending.size)
        assertTrue(scheduler.runNext())
        assertFalse(viewModel.state.value.torchOn)
    }

    @Test
    fun cameraUnavailableAndRetryCancelTimeout() {
        val scheduler = ManualScheduler()
        val viewModel = newViewModel(scheduler)
        bindCamera(hasFlashUnit = true)
        viewModel.toggleTorch()
        controller.listener!!.onCameraUnavailable("相机已断开")
        assertTrue(scheduler.pending.isEmpty())

        viewModel.retryCamera()
        bindCamera(hasFlashUnit = true)
        viewModel.toggleTorch()
        assertEquals(1, scheduler.pending.size)
    }

    @Test
    fun cameraUnavailableShowsErrorAndRetryClearsIt() {
        val viewModel = newViewModel()
        bindCamera(hasFlashUnit = true)
        viewModel.toggleTorch()

        controller.listener!!.onCameraUnavailable("无法打开相机：设备被占用")
        val failed = viewModel.state.value
        assertFalse(failed.cameraReady)
        assertFalse(failed.hasFlashUnit)
        assertFalse(failed.torchOn)
        assertEquals("无法打开相机：设备被占用", failed.cameraError)

        controller.calls.clear()
        viewModel.retryCamera()
        assertEquals(listOf("setZoomRatio:1.0", "setTorch:false", "retry"), controller.calls)
        assertNull(viewModel.state.value.cameraError)
        assertFalse(viewModel.state.value.cameraReady)
    }

    @Test
    fun scanImageFoundShowsResultAndStopsLiveScanning() {
        val viewModel = newViewModel()
        bindCamera(hasFlashUnit = true)
        viewModel.toggleTorch()
        controller.calls.clear()
        val result = ScanResult("https://example.com/from-album", ScanFormat.QR_CODE)
        scanner.outcome = ImageScanOutcome.Found(result)

        viewModel.scanImage("content://media/picker/1")

        assertEquals(listOf("content://media/picker/1"), scanner.sources)
        assertEquals(result, viewModel.state.value.result)
        assertFalse(viewModel.state.value.scanningImage)
        assertFalse(viewModel.state.value.torchOn)
        assertEquals(listOf("setTorch:false", "setScanningEnabled:false"), controller.calls)
    }

    @Test
    fun scanImageNotFoundAndFailedSurfaceMessages() {
        val viewModel = newViewModel()

        scanner.outcome = ImageScanOutcome.NotFound
        viewModel.scanImage("content://media/picker/2")
        assertNull(viewModel.state.value.result)
        assertFalse(viewModel.state.value.scanningImage)
        assertEquals("未在图片中识别到二维码或条形码", viewModel.state.value.message)

        viewModel.consumeMessage()
        scanner.outcome = ImageScanOutcome.Failed("无法读取所选图片，请更换一张重试")
        viewModel.scanImage("content://media/picker/3")
        assertNull(viewModel.state.value.result)
        assertFalse(viewModel.state.value.scanningImage)
        assertEquals("无法读取所选图片，请更换一张重试", viewModel.state.value.message)
    }

    @Test
    fun scanImageExceptionBecomesGenericFailureMessage() {
        val viewModel = newViewModel()
        scanner.error = IllegalStateException("boom")

        viewModel.scanImage("content://media/picker/4")

        assertNull(viewModel.state.value.result)
        assertFalse(viewModel.state.value.scanningImage)
        assertEquals("图片识别失败，请更换一张重试", viewModel.state.value.message)
    }

    @Test
    fun scanImageShowsLoadingAndIgnoresConcurrentRequests() {
        val viewModel = newViewModel()
        val gate = CompletableDeferred<ImageScanOutcome>()
        scanner.gate = gate

        viewModel.scanImage("content://media/picker/5")
        assertTrue(viewModel.state.value.scanningImage)

        // 识别进行中忽略第二次请求与实时扫码回调
        viewModel.scanImage("content://media/picker/6")
        controller.listener!!.onBarcodeScanned(ScanResult("live", ScanFormat.QR_CODE))
        assertEquals(listOf("content://media/picker/5"), scanner.sources)
        assertNull(viewModel.state.value.result)

        val result = ScanResult("album-only", ScanFormat.CODE_128)
        gate.complete(ImageScanOutcome.Found(result))
        assertFalse(viewModel.state.value.scanningImage)
        assertEquals(result, viewModel.state.value.result)

        // 已有结果时忽略新的相册识别请求
        viewModel.scanImage("content://media/picker/7")
        assertEquals(1, scanner.sources.size)
    }

    @Test
    fun messagesCanBeNotifiedAndConsumed() {
        val viewModel = newViewModel()

        viewModel.notify("已复制到剪贴板")
        assertEquals("已复制到剪贴板", viewModel.state.value.message)
        assertNotNull(viewModel.state.value.message)

        viewModel.consumeMessage()
        assertNull(viewModel.state.value.message)
    }

    @Test
    fun storedSettingsLoadedAndAppliedToController() {
        controller.calls.clear()
        val store = InMemoryScanSettingsStore(ScanSettings(960, 540, 100L, 0.70f))
        val viewModel = newViewModel(settingsStore = store)

        assertEquals(ScanSettings(960, 540, 100L, 0.70f), viewModel.state.value.settings)
        assertEquals(listOf("setScanConfig:960x540/100/0.7"), controller.calls)
    }

    @Test
    fun updateSettingsNormalizesPersistsAndAppliesToController() {
        val store = InMemoryScanSettingsStore()
        val viewModel = newViewModel(settingsStore = store)
        controller.calls.clear()

        // 越界值会被钳制到合法范围
        viewModel.updateSettings(ScanSettings(100, 9999, 10L, 2f))
        val expected = ScanSettings(480, 2160, 80L, 1f)
        assertEquals(expected, viewModel.state.value.settings)
        assertEquals(expected, store.load())
        assertEquals(listOf("setScanConfig:480x2160/80/1.0"), controller.calls)

        // 归一化后相同的设置不重复保存或下发
        controller.calls.clear()
        viewModel.updateSettings(ScanSettings(480, 2160, 80L, 1f))
        assertTrue(controller.calls.isEmpty())
    }

    @Test
    fun continuousModeAutoResumesAfterResultDelay() {
        val scheduler = ManualScheduler()
        val viewModel = newViewModel(scheduler)
        bindCamera(hasFlashUnit = true)
        viewModel.updateSettings(ScanSettings(continuousMode = true))
        viewModel.toggleTorch()
        assertTrue(scheduler.pending.isNotEmpty())

        controller.calls.clear()
        val result = ScanResult("https://example.com/1", ScanFormat.QR_CODE)
        controller.listener!!.onBarcodeScanned(result)
        assertEquals(result, viewModel.state.value.result)
        assertTrue(viewModel.state.value.continuousPreview)
        assertFalse(viewModel.state.value.torchOn)
        val resume = scheduler.pending.last()
        assertEquals(ScannerViewModel.CONTINUOUS_RESUME_DELAY_MS, resume.first)

        assertTrue(scheduler.runNext())
        assertNull(viewModel.state.value.result)
        assertFalse(viewModel.state.value.continuousPreview)
        assertTrue(viewModel.state.value.torchOn)
        assertEquals(listOf("setTorch:false", "setScanningEnabled:false", "setTorch:true", "setScanningEnabled:true"), controller.calls)
    }

    @Test
    fun continuousModeAccumulatesUniqueBatchItemsAndClearsWhenDisabled() {
        val scheduler = ManualScheduler()
        val viewModel = newViewModel(scheduler)
        bindCamera(hasFlashUnit = true)
        viewModel.updateSettings(ScanSettings(continuousMode = true))
        val first = ScanResult("batch-1", ScanFormat.QR_CODE)
        val second = ScanResult("batch-2", ScanFormat.CODE_128)
        val third = ScanResult("batch-3", ScanFormat.EAN_13)

        controller.listener!!.onBarcodeScanned(first)
        assertEquals(listOf(first), viewModel.state.value.batchItems)
        viewModel.closeResult()
        controller.listener!!.onBarcodeScanned(second)
        assertEquals(listOf(first, second), viewModel.state.value.batchItems)
        viewModel.closeResult()

        // 相同内容与码制不重复累积，但仍展示识别结果
        controller.listener!!.onBarcodeScanned(first)
        assertEquals(listOf(first, second), viewModel.state.value.batchItems)
        assertEquals(first, viewModel.state.value.result)
        viewModel.closeResult()

        // 从历史打开记录不写入批量列表
        viewModel.openHistory(third)
        assertEquals(listOf(first, second), viewModel.state.value.batchItems)
        viewModel.closeResult()

        // 连续模式下相册识别结果同样累积
        scanner.outcome = ImageScanOutcome.Found(third)
        viewModel.scanImage("content://media/picker/30")
        assertEquals(listOf(first, second, third), viewModel.state.value.batchItems)
        viewModel.closeResult()

        viewModel.clearBatch()
        assertTrue(viewModel.state.value.batchItems.isEmpty())
        viewModel.scanImage("content://media/picker/31")
        assertEquals(listOf(third), viewModel.state.value.batchItems)
        viewModel.closeResult()

        // 关闭连续模式结束当前批量会话
        viewModel.updateSettings(ScanSettings(continuousMode = false))
        assertTrue(viewModel.state.value.batchItems.isEmpty())
    }

    @Test
    fun continuousResumeCancelledByManualCloseOrDisabling() {
        val scheduler = ManualScheduler()
        val viewModel = newViewModel(scheduler)
        bindCamera(hasFlashUnit = true)
        viewModel.updateSettings(ScanSettings(continuousMode = true))
        controller.listener!!.onBarcodeScanned(ScanResult("a", ScanFormat.QR_CODE))

        // 手动关闭结果页后不再残留计时
        viewModel.closeResult()
        assertTrue(scheduler.pending.isEmpty())

        // 出现结果后关闭连续模式会取消自动恢复并转为完整结果页
        controller.listener!!.onBarcodeScanned(ScanResult("b", ScanFormat.QR_CODE))
        assertEquals(1, scheduler.pending.size)
        assertTrue(viewModel.state.value.continuousPreview)
        viewModel.updateSettings(ScanSettings(continuousMode = false))
        assertTrue(scheduler.pending.isEmpty())
        assertNotNull(viewModel.state.value.result)
        assertFalse(viewModel.state.value.continuousPreview)
    }

    @Test
    fun cameraUnavailableDuringContinuousPreviewStillAutoClosesBanner() {
        val scheduler = ManualScheduler()
        val viewModel = newViewModel(scheduler)
        bindCamera(hasFlashUnit = true)
        viewModel.updateSettings(ScanSettings(continuousMode = true))
        controller.listener!!.onBarcodeScanned(ScanResult("live", ScanFormat.QR_CODE))
        assertTrue(viewModel.state.value.continuousPreview)
        val resume = scheduler.pending.single()

        controller.listener!!.onCameraUnavailable("相机已断开")
        assertEquals(resume, scheduler.pending.single())
        assertFalse(viewModel.state.value.cameraReady)
        assertEquals("相机已断开", viewModel.state.value.cameraError)

        assertTrue(scheduler.runNext())
        assertNull(viewModel.state.value.result)
        assertFalse(viewModel.state.value.continuousPreview)
        assertEquals("相机已断开", viewModel.state.value.cameraError)
    }

    @Test
    fun zoomRatioClampedToDeviceRangeAndIgnoredBeforeReady() {
        val viewModel = newViewModel()
        controller.calls.clear()

        // 相机未就绪时忽略
        viewModel.setZoomRatio(2f)
        assertEquals(1f, viewModel.state.value.zoomRatio)
        assertTrue(controller.calls.isEmpty())

        controller.listener!!.onCameraBound(ScanCameraCapabilities(hasFlashUnit = true, minZoomRatio = 1f, maxZoomRatio = 4f))
        assertEquals(4f, viewModel.state.value.maxZoomRatio)
        controller.calls.clear()

        viewModel.setZoomRatio(2f)
        assertEquals(2f, viewModel.state.value.zoomRatio)
        assertEquals(listOf("setZoomRatio:2.0"), controller.calls)

        viewModel.setZoomRatio(9f)
        assertEquals(4f, viewModel.state.value.zoomRatio)
        assertEquals("setZoomRatio:4.0", controller.calls.last())

        viewModel.setZoomRatio(0.5f)
        assertEquals(1f, viewModel.state.value.zoomRatio)
        assertEquals("setZoomRatio:1.0", controller.calls.last())

        // 相机断开后倍率复位
        controller.listener!!.onCameraUnavailable("断开")
        assertEquals(1f, viewModel.state.value.zoomRatio)
        assertEquals(1f, viewModel.state.value.maxZoomRatio)
    }

    @Test
    fun focusAtClampsCoordinatesAndRequiresCamera() {
        val viewModel = newViewModel()
        controller.calls.clear()
        viewModel.focusAt(0.5f, 0.5f)
        assertTrue(controller.calls.isEmpty())

        bindCamera()
        controller.calls.clear()
        viewModel.focusAt(1.4f, -0.2f)
        assertEquals(listOf("focusAt:1.0,0.0"), controller.calls)

        // 展示结果时不再触发对焦
        controller.listener!!.onBarcodeScanned(ScanResult("x", ScanFormat.QR_CODE))
        controller.calls.clear()
        viewModel.focusAt(0.5f, 0.5f)
        assertTrue(controller.calls.isEmpty())
    }

    @Test
    fun lockFocusAtClampsCoordinatesAndRequiresCamera() {
        val viewModel = newViewModel()
        controller.calls.clear()
        viewModel.lockFocusAt(0.4f, 0.6f)
        assertTrue(controller.calls.isEmpty())
        assertFalse(viewModel.state.value.focusLocked)

        bindCamera()
        controller.calls.clear()
        viewModel.lockFocusAt(1.4f, -0.2f)
        assertEquals(listOf("lockFocusAt:1.0,0.0"), controller.calls)
        assertTrue(viewModel.state.value.focusLocked)

        // 展示结果时忽略锁定请求并解除已有锁定
        controller.listener!!.onBarcodeScanned(ScanResult("x", ScanFormat.QR_CODE))
        assertFalse(viewModel.state.value.focusLocked)
        assertTrue(controller.calls.contains("unlockFocus"))
        controller.calls.clear()
        viewModel.lockFocusAt(0.5f, 0.5f)
        assertTrue(controller.calls.isEmpty())
        assertFalse(viewModel.state.value.focusLocked)
    }

    @Test
    fun tapFocusReleasesLockBeforeRefocusing() {
        val viewModel = newViewModel()
        bindCamera()
        controller.calls.clear()

        viewModel.lockFocusAt(0.2f, 0.3f)
        assertTrue(viewModel.state.value.focusLocked)
        assertEquals(listOf("lockFocusAt:0.2,0.3"), controller.calls)

        viewModel.focusAt(0.6f, 0.7f)
        assertFalse(viewModel.state.value.focusLocked)
        assertEquals(listOf("lockFocusAt:0.2,0.3", "unlockFocus", "focusAt:0.6,0.7"), controller.calls)

        // 未锁定时点击不会额外调用解锁
        controller.calls.clear()
        viewModel.focusAt(0.1f, 0.1f)
        assertEquals(listOf("focusAt:0.1,0.1"), controller.calls)
    }

    @Test
    fun focusLockClearsOnCameraLostRetryAndRebind() {
        val viewModel = newViewModel()
        bindCamera()
        viewModel.lockFocusAt(0.5f, 0.5f)
        assertTrue(viewModel.state.value.focusLocked)

        controller.listener!!.onCameraUnavailable("相机已断开")
        assertFalse(viewModel.state.value.focusLocked)

        controller.calls.clear()
        viewModel.retryCamera()
        assertEquals(listOf("setZoomRatio:1.0", "setTorch:false", "retry"), controller.calls)
        bindCamera()
        assertFalse(viewModel.state.value.focusLocked)

        // 重新绑定相机后锁定状态重置
        viewModel.lockFocusAt(0.4f, 0.4f)
        assertTrue(viewModel.state.value.focusLocked)
        bindCamera()
        assertFalse(viewModel.state.value.focusLocked)
    }

    @Test
    fun resultsAreRecordedToHistoryAndPersisted() {
        val store = InMemoryScanHistoryStore()
        val viewModel = newViewModel(historyStore = store)
        bindCamera()
        val first = ScanResult("first", ScanFormat.QR_CODE)
        val second = ScanResult("second", ScanFormat.CODE_128)

        controller.listener!!.onBarcodeScanned(first)
        assertEquals(listOf(first), viewModel.state.value.history)
        assertEquals(listOf(first), store.load())

        viewModel.openHistory(first)
        assertEquals(listOf(first), viewModel.state.value.history)

        viewModel.closeResult()
        scanner.outcome = ImageScanOutcome.Found(second)
        viewModel.scanImage("content://media/picker/1")
        assertEquals(listOf(second, first), viewModel.state.value.history)
        assertEquals(listOf(second, first), store.load())
    }

    @Test
    fun historyLoadsOnInitCapsLimitAndCanBeCleared() {
        val stored = (0 until ScanHistory.MAX_ITEMS + 4).map { ScanResult("item-$it", ScanFormat.QR_CODE) }
        val store = InMemoryScanHistoryStore(stored)
        val viewModel = newViewModel(historyStore = store)

        assertEquals(ScanHistory.MAX_ITEMS, viewModel.state.value.history.size)
        assertEquals(stored.take(ScanHistory.MAX_ITEMS), viewModel.state.value.history)

        viewModel.clearHistory()
        assertTrue(viewModel.state.value.history.isEmpty())
        assertTrue(store.load().isEmpty())
    }

    @Test
    fun openHistoryShowsResultWithoutCountingDownContinuousMode() {
        val scheduler = ManualScheduler()
        val viewModel = newViewModel(scheduler)
        bindCamera(hasFlashUnit = true)
        viewModel.updateSettings(ScanSettings(continuousMode = true))
        scheduler.pending.toList() // 当前没有计时任务
        val saved = ScanResult("saved", ScanFormat.QR_CODE)

        viewModel.openHistory(saved)
        assertEquals(saved, viewModel.state.value.result)
        assertFalse(viewModel.state.value.continuousPreview)
        assertTrue(scheduler.pending.isEmpty())

        // 历史打开后手动关闭依然恢复手电筒状态
        viewModel.closeResult()
        assertNull(viewModel.state.value.result)
        assertTrue(scheduler.pending.isEmpty())
    }

    @Test
    fun multipleImageResultsWithZeroOrOneItemAreHandled() {
        val store = InMemoryScanHistoryStore()
        val viewModel = newViewModel(historyStore = store)

        scanner.outcome = ImageScanOutcome.Multiple(emptyList())
        viewModel.scanImage("content://media/picker/14")
        assertNull(viewModel.state.value.result)
        assertTrue(viewModel.state.value.resultOptions.isEmpty())
        assertFalse(viewModel.state.value.scanningImage)
        assertEquals("未在图片中识别到二维码或条形码", viewModel.state.value.message)
        assertTrue(store.load().isEmpty())
        viewModel.consumeMessage()

        val single = ScanResult("single", ScanFormat.QR_CODE)
        scanner.outcome = ImageScanOutcome.Multiple(listOf(single))
        viewModel.scanImage("content://media/picker/15")
        assertEquals(single, viewModel.state.value.result)
        assertTrue(viewModel.state.value.resultOptions.isEmpty())
        assertFalse(viewModel.state.value.scanningImage)
        assertEquals(listOf(single), viewModel.state.value.history)
        assertEquals(listOf(single), store.load())
    }

    @Test
    fun onClearedCancelsPendingWorkAndReleasesController() {
        val scheduler = ManualScheduler()
        val viewModel = newViewModel(scheduler)
        bindCamera(hasFlashUnit = true)
        viewModel.toggleTorch()
        val gate = CompletableDeferred<ImageScanOutcome>()
        scanner.gate = gate
        viewModel.scanImage("content://media/picker/16")
        assertTrue(viewModel.state.value.scanningImage)
        assertTrue(scheduler.pending.isNotEmpty())

        val onCleared = ScannerViewModel::class.java.getDeclaredMethod("onCleared")
        onCleared.isAccessible = true
        onCleared.invoke(viewModel)

        assertTrue(scheduler.pending.isEmpty())
        assertEquals("release", controller.calls.last())
        assertNull(controller.listener)
        // 已取消的识别任务即使迟完成也不再回写结果
        gate.complete(ImageScanOutcome.Found(ScanResult("late", ScanFormat.QR_CODE)))
        assertNull(viewModel.state.value.result)
        assertTrue(viewModel.state.value.history.isEmpty())
    }

    @Test
    fun multipleImageResultsRequireSelectionAndRecordChosenOne() {
        val store = InMemoryScanHistoryStore()
        val viewModel = newViewModel(historyStore = store)
        bindCamera(hasFlashUnit = true)
        viewModel.toggleTorch()
        controller.calls.clear()
        val first = ScanResult("first", ScanFormat.QR_CODE)
        val second = ScanResult("second", ScanFormat.CODE_128)
        scanner.outcome = ImageScanOutcome.Multiple(listOf(first, second))

        viewModel.scanImage("content://media/picker/9")
        assertEquals(listOf(first, second), viewModel.state.value.resultOptions)
        assertNull(viewModel.state.value.result)
        assertFalse(viewModel.state.value.scanningImage)
        assertFalse(viewModel.state.value.torchOn)
        assertEquals(listOf("setTorch:false", "setScanningEnabled:false"), controller.calls)
        assertTrue(store.load().isEmpty())

        viewModel.selectImageResult(first)
        assertTrue(viewModel.state.value.resultOptions.isEmpty())
        assertEquals(first, viewModel.state.value.result)
        assertEquals(listOf(first), viewModel.state.value.history)
        assertEquals(listOf(first), store.load())

        controller.calls.clear()
        viewModel.closeResult()
        assertNull(viewModel.state.value.result)
        assertTrue(viewModel.state.value.torchOn)
        assertEquals(listOf("setTorch:true", "setScanningEnabled:true"), controller.calls)
    }

    @Test
    fun sharedImageClosesCurrentOverlaysAndScansImmediately() {
        val viewModel = newViewModel()
        bindCamera(hasFlashUnit = true)
        val previous = ScanResult("previous", ScanFormat.QR_CODE)
        controller.listener!!.onBarcodeScanned(previous)
        assertEquals(previous, viewModel.state.value.result)

        val shared = ScanResult("shared", ScanFormat.CODE_128)
        scanner.outcome = ImageScanOutcome.Found(shared)
        viewModel.scanSharedImage("content://media/external/images/1")
        assertEquals(shared, viewModel.state.value.result)
        assertEquals("content://media/external/images/1", scanner.sources.last())

        // 处于一图多码选择面板时，分享进来的图片同样直接识别并收起面板
        val first = ScanResult("first", ScanFormat.QR_CODE)
        val second = ScanResult("second", ScanFormat.QR_CODE)
        viewModel.closeResult()
        scanner.outcome = ImageScanOutcome.Multiple(listOf(first, second))
        viewModel.scanImage("content://media/picker/11")
        assertTrue(viewModel.state.value.resultOptions.isNotEmpty())

        val sharedAgain = ScanResult("shared-again", ScanFormat.QR_CODE)
        scanner.outcome = ImageScanOutcome.Found(sharedAgain)
        viewModel.scanSharedImage("content://media/external/images/2")
        assertTrue(viewModel.state.value.resultOptions.isEmpty())
        assertEquals(sharedAgain, viewModel.state.value.result)
        assertEquals("content://media/external/images/2", scanner.sources.last())

        // 空地址不触发识别
        val count = scanner.sources.size
        viewModel.scanSharedImage("  ")
        assertEquals(count, scanner.sources.size)
    }

    @Test
    fun sharedMultipleImagesCloseOverlaysAndScanAsBatch() {
        val viewModel = newViewModel()
        bindCamera(hasFlashUnit = true)
        val previous = ScanResult("previous", ScanFormat.QR_CODE)
        controller.listener!!.onBarcodeScanned(previous)
        assertEquals(previous, viewModel.state.value.result)

        val first = ScanResult("first", ScanFormat.QR_CODE)
        val second = ScanResult("second", ScanFormat.CODE_128)
        scanner.outcomes["shared-1"] = ImageScanOutcome.Found(first)
        scanner.outcomes["shared-2"] = ImageScanOutcome.Found(second)

        viewModel.scanSharedImages(listOf("shared-1", "shared-2"))

        val state = viewModel.state.value
        assertNull(state.result)
        assertFalse(state.scanningImage)
        assertEquals(0, state.imageScanTotal)
        assertEquals(2, state.imageScanGroups.size)
        assertEquals(listOf(first, second), state.imageScanGroups.flatMap { it.results })
        assertEquals(listOf("shared-1", "shared-2"), scanner.sources)
        // 多图结果在选定后才写入历史
        assertEquals(listOf(previous), state.history)
        viewModel.selectImageGroupResult(second)
        assertEquals(second, viewModel.state.value.result)
        assertEquals(listOf(second, previous), viewModel.state.value.history)
    }

    @Test
    fun sharedMultipleImagesSkipBlanksDeduplicateCapAndIgnoreWhileScanning() {
        val viewModel = newViewModel()
        bindCamera(hasFlashUnit = true)

        // 空白地址不触发识别
        viewModel.scanSharedImages(listOf(" ", ""))
        assertTrue(scanner.sources.isEmpty())
        assertNull(viewModel.state.value.message)

        // 去重并按上限截断，超出时给出提示
        scanner.outcome = ImageScanOutcome.Found(ScanResult("x", ScanFormat.QR_CODE))
        val many = (1..25).map { "shared-$it" }
        viewModel.scanSharedImages(listOf(" ", "shared-1", "shared-1", "shared-2") + many)
        assertEquals(ImageScanBatch.MAX_IMAGES, scanner.sources.size)
        assertEquals(1, scanner.sources.count { it == "shared-1" })
        assertEquals(
            "单次最多识别 ${ImageScanBatch.MAX_IMAGES} 张，已取前 ${ImageScanBatch.MAX_IMAGES} 张",
            viewModel.state.value.message,
        )
        assertEquals(ImageScanBatch.MAX_IMAGES, viewModel.state.value.imageScanGroups.size)

        // 识别进行中忽略新的分享请求
        val gate = CompletableDeferred<ImageScanOutcome>()
        scanner.gate = gate
        scanner.sources.clear()
        viewModel.consumeMessage()
        viewModel.scanSharedImages(listOf("shared-a", "shared-b"))
        assertTrue(viewModel.state.value.scanningImage)
        assertEquals(listOf("shared-a"), scanner.sources)
        viewModel.scanSharedImages(listOf("shared-c"))
        assertEquals(listOf("shared-a"), scanner.sources)
        assertTrue(viewModel.state.value.scanningImage)
        assertEquals(2, viewModel.state.value.imageScanTotal)
        viewModel.cancelImageScan()
    }

    @Test
    fun dismissingMultipleImageResultsRestoresScanningAndIgnoresLiveBarcodes() {
        val scheduler = ManualScheduler()
        val viewModel = newViewModel(scheduler)
        bindCamera(hasFlashUnit = true)
        viewModel.toggleTorch()
        scanner.outcome = ImageScanOutcome.Multiple(
            listOf(ScanResult("a", ScanFormat.QR_CODE), ScanResult("b", ScanFormat.QR_CODE)),
        )
        viewModel.scanImage("content://media/picker/10")
        assertTrue(viewModel.state.value.resultOptions.isNotEmpty())

        // 选择面板展示期间忽略相机扫码回调
        controller.listener!!.onBarcodeScanned(ScanResult("live", ScanFormat.QR_CODE))
        assertNull(viewModel.state.value.result)

        controller.calls.clear()
        viewModel.dismissImageResults()
        assertTrue(viewModel.state.value.resultOptions.isEmpty())
        assertNull(viewModel.state.value.result)
        assertTrue(viewModel.state.value.torchOn)
        assertEquals(listOf("setTorch:true", "setScanningEnabled:true"), controller.calls)
        assertTrue(scheduler.pending.isNotEmpty())

        // 面板已关闭后再调用关闭无副作用
        controller.calls.clear()
        viewModel.dismissImageResults()
        assertTrue(controller.calls.isEmpty())
    }

    @Test
    fun cameraErrorPersistsAcrossAlbumSharedRecognitionAndCloseResult() {
        val viewModel = newViewModel()
        controller.listener!!.onCameraUnavailable("相机被占用")

        val album = ScanResult("album", ScanFormat.QR_CODE)
        scanner.outcome = ImageScanOutcome.Found(album)
        viewModel.scanImage("content://media/picker/13")
        assertEquals(album, viewModel.state.value.result)
        assertEquals("相机被占用", viewModel.state.value.cameraError)
        assertFalse(viewModel.state.value.cameraReady)

        viewModel.closeResult()
        assertEquals("相机被占用", viewModel.state.value.cameraError)

        scanner.outcome = ImageScanOutcome.Found(ScanResult("shared", ScanFormat.CODE_128))
        viewModel.scanSharedImage("content://media/external/images/3")
        assertNotNull(viewModel.state.value.result)
        assertEquals("相机被占用", viewModel.state.value.cameraError)
        assertFalse(viewModel.state.value.cameraReady)

        viewModel.retryCamera()
        assertNull(viewModel.state.value.cameraError)
    }

    @Test
    fun sheetsPauseScanningAndIgnoreLiveResults() {
        val viewModel = newViewModel()
        bindCamera(hasFlashUnit = true)
        controller.calls.clear()

        viewModel.setSheetsOpen(true)
        assertEquals(listOf("setScanningEnabled:false"), controller.calls)

        // 面板打开期间忽略相机回调
        controller.listener!!.onBarcodeScanned(ScanResult("behind-sheet", ScanFormat.QR_CODE))
        assertNull(viewModel.state.value.result)

        // 重复设置不重复下发
        controller.calls.clear()
        viewModel.setSheetsOpen(true)
        assertTrue(controller.calls.isEmpty())

        // 面板打开期间出现的分享结果关闭后仍保持暂停，直到面板收起
        val shared = ScanResult("shared", ScanFormat.CODE_128)
        scanner.outcome = ImageScanOutcome.Found(shared)
        viewModel.scanImage("content://media/picker/20")
        assertEquals(shared, viewModel.state.value.result)
        controller.calls.clear()
        viewModel.setSheetsOpen(false)
        assertEquals(listOf("setScanningEnabled:false"), controller.calls)
        assertNotNull(viewModel.state.value.result)
        controller.calls.clear()
        viewModel.closeResult()
        assertEquals(listOf("setScanningEnabled:true"), controller.calls)
    }

    @Test
    fun resetToScanningClosesResultAndSelectionButIgnoresIdleState() {
        val viewModel = newViewModel()
        bindCamera(hasFlashUnit = true)
        controller.listener!!.onBarcodeScanned(ScanResult("live", ScanFormat.QR_CODE))
        controller.calls.clear()

        viewModel.resetToScanning()
        assertNull(viewModel.state.value.result)
        assertEquals(listOf("setScanningEnabled:true"), controller.calls)

        scanner.outcome = ImageScanOutcome.Multiple(
            listOf(ScanResult("a", ScanFormat.QR_CODE), ScanResult("b", ScanFormat.QR_CODE)),
        )
        viewModel.scanImage("content://media/picker/12")
        assertTrue(viewModel.state.value.resultOptions.isNotEmpty())
        controller.calls.clear()

        viewModel.resetToScanning()
        assertTrue(viewModel.state.value.resultOptions.isEmpty())
        assertNull(viewModel.state.value.result)
        assertEquals(listOf("setScanningEnabled:true"), controller.calls)

        controller.calls.clear()
        viewModel.resetToScanning()
        assertTrue(controller.calls.isEmpty())
    }

    @Test
    fun formatFilterPersistsAppliesToControllerAndPassesToImageScanner() {
        val store = InMemoryScanSettingsStore()
        val viewModel = newViewModel(settingsStore = store)
        val selected = setOf(ScanFormat.QR_CODE, ScanFormat.EAN_13)

        viewModel.updateSettings(ScanSettings(enabledFormats = selected))

        assertEquals(selected, viewModel.state.value.settings.enabledFormats)
        assertEquals(selected, store.load().enabledFormats)
        assertEquals(selected, controller.lastConfig?.enabledFormats)

        scanner.outcome = ImageScanOutcome.Found(ScanResult("IMAGE-FILTER", ScanFormat.QR_CODE))
        viewModel.scanImage("content://demo/image")
        assertEquals(listOf(selected), scanner.receivedFormats)

        // 保存的设置重新加载后仍保持码制选择
        val reloaded = newViewModel(settingsStore = store)
        assertEquals(selected, reloaded.state.value.settings.enabledFormats)
        assertEquals(selected, controller.lastConfig?.enabledFormats)
    }

    @Test
    fun clearingAllFormatsFallsBackToDefaultSelectionAndNotifiesController() {
        val store = InMemoryScanSettingsStore()
        val viewModel = newViewModel(settingsStore = store)
        viewModel.updateSettings(ScanSettings(enabledFormats = setOf(ScanFormat.CODE_128)))
        assertEquals(setOf(ScanFormat.CODE_128), controller.lastConfig?.enabledFormats)

        viewModel.updateSettings(ScanSettings(enabledFormats = emptySet()))

        assertEquals(ScanFormat.defaultSelection, viewModel.state.value.settings.enabledFormats)
        assertEquals(ScanFormat.defaultSelection, store.load().enabledFormats)
        assertEquals(ScanFormat.defaultSelection, controller.lastConfig?.enabledFormats)
    }

    @Test
    fun multiImageScanGroupsResultsByImageAndPausesLiveScanning() {
        val viewModel = newViewModel()
        bindCamera(hasFlashUnit = true)
        viewModel.toggleTorch()
        controller.calls.clear()
        val first = ScanResult("first", ScanFormat.QR_CODE)
        val second = ScanResult("second", ScanFormat.CODE_128)
        val third = ScanResult("third", ScanFormat.EAN_13)
        scanner.outcomes["uri-1"] = ImageScanOutcome.Multiple(listOf(first, second))
        scanner.outcomes["uri-2"] = ImageScanOutcome.NotFound
        scanner.outcomes["uri-3"] = ImageScanOutcome.Failed("无法读取所选图片，请更换一张重试")
        scanner.outcomes["uri-4"] = ImageScanOutcome.Found(third)

        viewModel.scanImages(listOf("uri-1", "uri-2", "uri-3", "uri-4"))

        val state = viewModel.state.value
        assertEquals(listOf("uri-1", "uri-2", "uri-3", "uri-4"), scanner.sources)
        assertEquals(4, state.imageScanGroups.size)
        assertEquals(listOf(first, second), state.imageScanGroups[0].results)
        assertTrue(state.imageScanGroups[1].results.isEmpty())
        assertNull(state.imageScanGroups[1].error)
        assertEquals("无法读取所选图片，请更换一张重试", state.imageScanGroups[2].error)
        assertEquals(listOf(third), state.imageScanGroups[3].results)
        assertEquals(0, state.imageScanCompleted)
        assertEquals(0, state.imageScanTotal)
        assertNull(state.result)
        assertFalse(state.scanningImage)
        assertFalse(state.torchOn)
        assertEquals(listOf("setTorch:false", "setScanningEnabled:false"), controller.calls)

        // 多图结果面板展示期间忽略实时扫码回调
        controller.listener!!.onBarcodeScanned(ScanResult("live", ScanFormat.QR_CODE))
        assertNull(viewModel.state.value.result)
    }

    @Test
    fun multiImageScanUsesEnabledFormatsForEveryImage() {
        val viewModel = newViewModel()
        val selected = setOf(ScanFormat.QR_CODE)
        viewModel.updateSettings(ScanSettings(enabledFormats = selected))
        scanner.outcomes["uri-1"] = ImageScanOutcome.NotFound
        scanner.outcomes["uri-2"] = ImageScanOutcome.NotFound

        viewModel.scanImages(listOf("uri-1", "uri-2"))

        assertEquals(listOf(selected, selected), scanner.receivedFormats)
    }

    @Test
    fun multiImageWithoutAnyResultExplainsFailures() {
        val viewModel = newViewModel()
        scanner.outcomes["uri-1"] = ImageScanOutcome.NotFound
        scanner.outcomes["uri-2"] = ImageScanOutcome.Failed("图片过大，无法识别，请更换一张重试")

        viewModel.scanImages(listOf("uri-1", "uri-2"))

        assertNull(viewModel.state.value.result)
        assertTrue(viewModel.state.value.imageScanGroups.isEmpty())
        assertFalse(viewModel.state.value.scanningImage)
        assertEquals("1 张图片识别失败，其余 1 张未识别到二维码或条形码", viewModel.state.value.message)
    }

    @Test
    fun multiImageWithSingleTotalResultOpensResultPageWithSameImageAlternatives() {
        val viewModel = newViewModel()
        val only = ScanResult("only", ScanFormat.QR_CODE)
        scanner.outcomes["uri-1"] = ImageScanOutcome.NotFound
        scanner.outcomes["uri-2"] = ImageScanOutcome.Multiple(listOf(only))

        viewModel.scanImages(listOf("uri-1", "uri-2"))

        assertEquals(only, viewModel.state.value.result)
        assertTrue(viewModel.state.value.imageScanGroups.isEmpty())
        assertEquals(listOf(only), viewModel.state.value.resultAlternatives)
    }

    @Test
    fun selectingGroupResultKeepsSameImageAlternativesAndSwitchingRecordsHistory() {
        val store = InMemoryScanHistoryStore()
        val viewModel = newViewModel(historyStore = store)
        val first = ScanResult("first", ScanFormat.QR_CODE)
        val second = ScanResult("second", ScanFormat.CODE_128)
        val other = ScanResult("other", ScanFormat.EAN_13)
        scanner.outcomes["uri-1"] = ImageScanOutcome.Multiple(listOf(first, second))
        scanner.outcomes["uri-2"] = ImageScanOutcome.Found(other)
        viewModel.scanImages(listOf("uri-1", "uri-2"))

        viewModel.selectImageGroupResult(second)
        assertEquals(second, viewModel.state.value.result)
        assertEquals(listOf(first, second), viewModel.state.value.resultAlternatives)
        assertTrue(viewModel.state.value.imageScanGroups.isEmpty())
        assertEquals(listOf(second), store.load())

        // 切换同图其他结果并写入历史
        viewModel.switchResultAlternative(first)
        assertEquals(first, viewModel.state.value.result)
        assertEquals(listOf(first, second), store.load())

        // 不在候选内的结果不触发切换
        viewModel.switchResultAlternative(other)
        assertEquals(first, viewModel.state.value.result)

        viewModel.closeResult()
        assertTrue(viewModel.state.value.resultAlternatives.isEmpty())
    }

    @Test
    fun selectingOneOfMultipleImageResultsKeepsAlternativesForSwitching() {
        val viewModel = newViewModel()
        val first = ScanResult("first", ScanFormat.QR_CODE)
        val second = ScanResult("second", ScanFormat.CODE_128)
        scanner.outcome = ImageScanOutcome.Multiple(listOf(first, second))
        viewModel.scanImage("content://media/picker/40")

        viewModel.selectImageResult(second)
        assertEquals(second, viewModel.state.value.result)
        assertEquals(listOf(first, second), viewModel.state.value.resultAlternatives)

        // 不在候选内的结果不触发切换
        viewModel.switchResultAlternative(ScanResult("nope", ScanFormat.QR_CODE))
        assertEquals(second, viewModel.state.value.result)
    }

    @Test
    fun dismissingImageGroupsRestoresTorchAndScanning() {
        val scheduler = ManualScheduler()
        val viewModel = newViewModel(scheduler)
        bindCamera(hasFlashUnit = true)
        viewModel.toggleTorch()
        scanner.outcomes["uri-1"] = ImageScanOutcome.Found(ScanResult("a", ScanFormat.QR_CODE))
        scanner.outcomes["uri-2"] = ImageScanOutcome.Found(ScanResult("b", ScanFormat.QR_CODE))
        viewModel.scanImages(listOf("uri-1", "uri-2"))
        assertEquals(2, viewModel.state.value.imageScanGroups.size)

        controller.calls.clear()
        viewModel.dismissImageGroups()
        assertTrue(viewModel.state.value.imageScanGroups.isEmpty())
        assertTrue(viewModel.state.value.torchOn)
        assertEquals(listOf("setTorch:true", "setScanningEnabled:true"), controller.calls)

        // 面板已关闭后重复关闭无副作用
        controller.calls.clear()
        viewModel.dismissImageGroups()
        assertTrue(controller.calls.isEmpty())

        // 快捷方式重置同样会收起多图结果面板
        viewModel.scanImages(listOf("uri-1", "uri-2"))
        assertEquals(2, viewModel.state.value.imageScanGroups.size)
        controller.calls.clear()
        viewModel.resetToScanning()
        assertTrue(viewModel.state.value.imageScanGroups.isEmpty())
    }

    @Test
    fun multiImageScanSkipsBlanksDeduplicatesAndCapsAtLimit() {
        val viewModel = newViewModel()
        scanner.outcome = ImageScanOutcome.Found(ScanResult("x", ScanFormat.QR_CODE))
        val many = (1..25).map { "uri-$it" }

        viewModel.scanImages(listOf("uri-1", "  ", "uri-1", "uri-2") + many)

        assertEquals(ImageScanBatch.MAX_IMAGES, scanner.sources.size)
        assertEquals("uri-1", scanner.sources.first())
        assertEquals(1, scanner.sources.count { it == "uri-1" })
        assertEquals(ImageScanBatch.MAX_IMAGES, viewModel.state.value.imageScanGroups.size)
    }

    @Test
    fun cancelImageScanAbortsBatchAndIgnoresLateResults() {
        val viewModel = newViewModel()
        bindCamera(hasFlashUnit = true)
        val gate = CompletableDeferred<ImageScanOutcome>()
        scanner.gate = gate

        viewModel.scanImages(listOf("uri-1", "uri-2"))
        assertTrue(viewModel.state.value.scanningImage)
        assertEquals(2, viewModel.state.value.imageScanTotal)
        assertEquals(0, viewModel.state.value.imageScanCompleted)
        assertEquals(listOf("uri-1"), scanner.sources)

        viewModel.cancelImageScan()
        val cancelled = viewModel.state.value
        assertFalse(cancelled.scanningImage)
        assertEquals(0, cancelled.imageScanTotal)
        assertEquals(0, cancelled.imageScanCompleted)
        assertEquals("已取消识别", cancelled.message)
        assertTrue(cancelled.imageScanGroups.isEmpty())
        assertNull(cancelled.result)

        // 取消后迟到的解码结果不再回写，也不会继续识别剩余图片
        gate.complete(ImageScanOutcome.Found(ScanResult("late", ScanFormat.QR_CODE)))
        assertEquals(listOf("uri-1"), scanner.sources)
        val after = viewModel.state.value
        assertFalse(after.scanningImage)
        assertNull(after.result)
        assertTrue(after.imageScanGroups.isEmpty())
        assertTrue(after.history.isEmpty())
        assertTrue(after.resultOptions.isEmpty())
    }

    @Test
    fun cancelImageScanIsIgnoredWhenIdleAndAllowsNewScan() {
        val viewModel = newViewModel()
        bindCamera(hasFlashUnit = true)

        // 空闲时取消不产生提示
        viewModel.cancelImageScan()
        assertNull(viewModel.state.value.message)
        assertFalse(viewModel.state.value.scanningImage)

        // 取消后可重新发起相册识别
        val gate = CompletableDeferred<ImageScanOutcome>()
        scanner.gate = gate
        viewModel.scanImages(listOf("uri-1", "uri-2"))
        assertTrue(viewModel.state.value.scanningImage)
        viewModel.cancelImageScan()
        assertFalse(viewModel.state.value.scanningImage)

        scanner.gate = null
        val found = ScanResult("again", ScanFormat.QR_CODE)
        scanner.outcomes["uri-3"] = ImageScanOutcome.Found(found)
        viewModel.consumeMessage()
        viewModel.scanImages(listOf("uri-3"))
        assertEquals(found, viewModel.state.value.result)
        assertEquals(listOf(found), viewModel.state.value.history)

        // 已有结果时取消不会清掉结果
        viewModel.cancelImageScan()
        assertEquals(found, viewModel.state.value.result)
        assertFalse(viewModel.state.value.scanningImage)
    }

    @Test
    fun focusFailureShowsHintOnlyWhileScanning() {
        val viewModel = newViewModel()

        // 相机未就绪时不提示
        controller.listener!!.onFocusCompleted(false)
        assertNull(viewModel.state.value.message)

        bindCamera()
        controller.listener!!.onFocusCompleted(true)
        assertNull(viewModel.state.value.message)

        controller.listener!!.onFocusCompleted(false)
        assertEquals("对焦失败，请调整距离后重试", viewModel.state.value.message)

        // 结果页展示期间不打扰
        viewModel.consumeMessage()
        controller.listener!!.onBarcodeScanned(ScanResult("x", ScanFormat.QR_CODE))
        controller.listener!!.onFocusCompleted(false)
        assertNull(viewModel.state.value.message)
    }
}
