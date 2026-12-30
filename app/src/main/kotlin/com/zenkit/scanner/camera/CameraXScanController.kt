package com.zenkit.scanner.camera

import android.content.Context
import android.os.SystemClock
import android.util.Size
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.zenkit.scanner.data.ZxingDecoder
import com.zenkit.scanner.domain.ScanConfig
import com.zenkit.scanner.domain.ScanResult
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * 基于 CameraX 的扫码引擎：Preview + ImageAnalysis 绑定到后置摄像头（无后置时回退前置）。
 * 所有公开方法与 CameraX 回调在主线程执行；解码在单线程分析器上执行，命中后切回主线程通知。
 */
class CameraXScanController(
    context: Context,
    private val decoder: ZxingDecoder,
    private val clock: () -> Long = { SystemClock.elapsedRealtime() },
) : ScanCameraController {

    override var listener: ScanCameraController.Listener? = null

    private val appContext = context.applicationContext
    private val mainExecutor = ContextCompat.getMainExecutor(appContext)
    private val analysisExecutor = Executors.newSingleThreadExecutor()
    private val scanningEnabled = AtomicBoolean(true)

    @Volatile
    private var attached = false

    @Volatile
    private var torchRequested = false

    @Volatile
    private var scanConfig: ScanConfig = ScanConfig()

    @Volatile
    private var zoomRatio: Float = 1f

    private var lifecycleOwner: LifecycleOwner? = null
    private var previewView: PreviewView? = null
    private var cameraProvider: ProcessCameraProvider? = null
    private var camera: Camera? = null
    private var analysis: ImageAnalysis? = null

    override fun attach(owner: LifecycleOwner, view: PreviewView) {
        lifecycleOwner = owner
        previewView = view
        attached = true
        view.implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        view.scaleType = PreviewView.ScaleType.FILL_CENTER
        val existing = cameraProvider
        if (existing != null) {
            bindCamera(existing)
            return
        }
        val future = ProcessCameraProvider.getInstance(appContext)
        future.addListener({
            val provider = runCatching { future.get() }.getOrNull()
            if (provider == null) {
                listener?.onCameraUnavailable("相机服务初始化失败，请重启应用后重试")
                return@addListener
            }
            cameraProvider = provider
            if (attached && lifecycleOwner != null && previewView != null) bindCamera(provider)
        }, mainExecutor)
    }

    override fun detach() {
        attached = false
        analysis?.clearAnalyzer()
        val provider = cameraProvider
        if (provider != null) runCatching { provider.unbindAll() }
        camera = null
        analysis = null
        lifecycleOwner = null
        previewView = null
    }

    override fun release() {
        // 控制器由 AppContainer 共享，释放时解绑并清空会话状态，避免下个 ViewModel 继承旧手电筒、倍率或暂停开关
        detach()
        torchRequested = false
        zoomRatio = 1f
        scanningEnabled.set(true)
        listener = null
    }

    override fun retry() {
        val owner = lifecycleOwner ?: return
        val view = previewView ?: return
        attached = true
        val provider = cameraProvider
        if (provider != null) bindCamera(provider) else attach(owner, view)
    }

    override fun setTorch(enabled: Boolean) {
        torchRequested = enabled
        applyTorch(camera)
    }

    override fun setScanningEnabled(enabled: Boolean) {
        scanningEnabled.set(enabled)
    }

    override fun setScanConfig(config: ScanConfig) {
        val normalized = config.normalized()
        val previous = scanConfig
        scanConfig = normalized
        val resolutionChanged =
            previous.frameWidth != normalized.frameWidth || previous.frameHeight != normalized.frameHeight
        if (!resolutionChanged) return
        val provider = cameraProvider ?: return
        if (attached && lifecycleOwner != null && previewView != null) bindCamera(provider)
    }

    override fun setZoomRatio(ratio: Float) {
        zoomRatio = ratio
        applyZoom(camera)
    }

    override fun focusAt(normalizedX: Float, normalizedY: Float) {
        startFocusMetering(normalizedX, normalizedY, lock = false)
    }

    override fun lockFocusAt(normalizedX: Float, normalizedY: Float) {
        startFocusMetering(normalizedX, normalizedY, lock = true)
    }

    override fun unlockFocus() {
        val target = camera ?: return
        runCatching { target.cameraControl.cancelFocusAndMetering() }
    }

    /** [lock] 为 true 时使用 disableAutoCancel 持续锁定 AF / AE，否则 3 秒后自动恢复连续对焦。 */
    private fun startFocusMetering(normalizedX: Float, normalizedY: Float, lock: Boolean) {
        val target = camera ?: run {
            listener?.onFocusCompleted(false)
            return
        }
        val view = previewView ?: run {
            listener?.onFocusCompleted(false)
            return
        }
        if (view.width <= 0 || view.height <= 0) return
        val x = normalizedX.coerceIn(0f, 1f) * view.width
        val y = normalizedY.coerceIn(0f, 1f) * view.height
        runCatching {
            val point = view.meteringPointFactory.createPoint(x, y)
            val builder = FocusMeteringAction.Builder(
                point,
                FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE,
            )
            if (lock) {
                builder.disableAutoCancel()
            } else {
                builder.setAutoCancelDuration(3, TimeUnit.SECONDS)
            }
            val future = target.cameraControl.startFocusAndMetering(builder.build())
            future.addListener(
                {
                    val success = runCatching { future.get().isFocusSuccessful }.getOrDefault(false)
                    if (attached) listener?.onFocusCompleted(success)
                },
                mainExecutor,
            )
        }.onFailure {
            listener?.onFocusCompleted(false)
        }
    }

    @Suppress("DEPRECATION")
    private fun bindCamera(provider: ProcessCameraProvider) {
        val owner = lifecycleOwner ?: return
        val view = previewView ?: return
        try {
            provider.unbindAll()
            camera = null
            analysis = null
            val hasBack = provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)
            val hasFront = provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)
            if (!hasBack && !hasFront) {
                listener?.onCameraUnavailable("未检测到可用摄像头，可从相册选择图片识别")
                return
            }
            val selector = if (hasBack) CameraSelector.DEFAULT_BACK_CAMERA else CameraSelector.DEFAULT_FRONT_CAMERA
            val activeConfig = scanConfig
            val preview = Preview.Builder().build().also { it.setSurfaceProvider(view.surfaceProvider) }
            val imageAnalysis = ImageAnalysis.Builder()
                .setTargetResolution(Size(activeConfig.frameWidth, activeConfig.frameHeight))
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_YUV_420_888)
                .build()
            val analyzer = CameraScanAnalyzer(
                decoder = decoder,
                enabled = { attached && scanningEnabled.get() && listener != null },
                onResult = { result: ScanResult ->
                    mainExecutor.execute {
                        if (attached && scanningEnabled.get()) listener?.onBarcodeScanned(result)
                    }
                },
                config = { scanConfig },
                clock = clock,
            )
            imageAnalysis.setAnalyzer(analysisExecutor, analyzer)
            val bound = provider.bindToLifecycle(owner, selector, preview, imageAnalysis)
            camera = bound
            analysis = imageAnalysis
            applyTorch(bound)
            applyZoom(bound)
            val zoomState = bound.cameraInfo.zoomState.value
            listener?.onCameraBound(
                ScanCameraCapabilities(
                    hasFlashUnit = bound.cameraInfo.hasFlashUnit(),
                    minZoomRatio = zoomState?.minZoomRatio ?: 1f,
                    maxZoomRatio = zoomState?.maxZoomRatio ?: 1f,
                ),
            )
        } catch (error: Exception) {
            camera = null
            analysis = null
            listener?.onCameraUnavailable("无法打开相机：${error.message ?: "未知错误"}")
        }
    }

    private fun applyTorch(target: Camera?) {
        if (target == null || !target.cameraInfo.hasFlashUnit()) return
        runCatching { target.cameraControl.enableTorch(torchRequested) }
    }

    private fun applyZoom(target: Camera?) {
        if (target == null) return
        val state = target.cameraInfo.zoomState.value
        val min = state?.minZoomRatio ?: 1f
        val max = state?.maxZoomRatio ?: 1f
        val clamped = zoomRatio.coerceIn(min, max)
        runCatching { target.cameraControl.setZoomRatio(clamped) }
    }
}
