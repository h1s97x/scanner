package com.zenkit.scanner.camera

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.view.Surface
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.zenkit.scanner.data.DOCUMENT_SCAN_DIR
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/**
 * 基于 CameraX 的文档拍摄引擎：Preview + ImageCapture 绑定到后置摄像头（无后置时回退前置）。
 * 拍照走内存回调，按 sensor 旋转角把像素转正后以 JPEG 写入应用私有目录 doc_scans/，
 * 不依赖 EXIF 方向标记，后续透视校正直接读像素即可。
 */
class CameraXDocumentCameraController(
    context: Context,
    private val clock: () -> Long = { System.currentTimeMillis() },
) : DocumentCameraController {

    override var listener: DocumentCameraController.Listener? = null

    private val appContext = context.applicationContext
    private val mainExecutor = ContextCompat.getMainExecutor(appContext)
    private val saveExecutor = Executors.newSingleThreadExecutor()
    private val capturing = AtomicBoolean(false)
    private val captureSeq = AtomicInteger(0)

    @Volatile
    private var attached = false

    @Volatile
    private var torchRequested = false

    @Volatile
    private var mirrorOutput = false

    private var lifecycleOwner: LifecycleOwner? = null
    private var previewView: PreviewView? = null
    private var cameraProvider: ProcessCameraProvider? = null
    private var camera: Camera? = null
    private var imageCapture: ImageCapture? = null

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
                listener?.onDocumentCameraUnavailable("相机服务初始化失败，请重启应用后重试")
                return@addListener
            }
            cameraProvider = provider
            if (attached && lifecycleOwner != null && previewView != null) bindCamera(provider)
        }, mainExecutor)
    }

    override fun detach() {
        attached = false
        val provider = cameraProvider
        if (provider != null) runCatching { provider.unbindAll() }
        camera = null
        imageCapture = null
        lifecycleOwner = null
        previewView = null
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
        val target = camera
        if (target == null || !target.cameraInfo.hasFlashUnit()) return
        runCatching { target.cameraControl.enableTorch(torchRequested) }
    }

    override fun capture() {
        val target = imageCapture
        if (!attached || target == null) {
            listener?.onDocumentCaptureFailed("相机尚未就绪，请稍后重试")
            return
        }
        if (!capturing.compareAndSet(false, true)) return
        val callback = object : ImageCapture.OnImageCapturedCallback() {
            override fun onCaptureSuccess(image: ImageProxy) {
                saveExecutor.execute {
                    val path = runCatching { saveCaptured(image) }.getOrNull()
                    runCatching { image.close() }
                    capturing.set(false)
                    mainExecutor.execute {
                        if (!attached) {
                            if (path != null) runCatching { File(path).delete() }
                            return@execute
                        }
                        if (path != null) {
                            listener?.onDocumentCaptureSaved(path)
                        } else {
                            listener?.onDocumentCaptureFailed("拍照失败，请重试")
                        }
                    }
                }
            }

            override fun onError(exception: ImageCaptureException) {
                capturing.set(false)
                if (attached) listener?.onDocumentCaptureFailed("拍照失败：${exception.message ?: "未知错误"}")
            }
        }
        runCatching { target.takePicture(mainExecutor, callback) }.onFailure { error ->
            capturing.set(false)
            listener?.onDocumentCaptureFailed("拍照失败：${error.message ?: "未知错误"}")
        }
    }

    override fun release() {
        detach()
        torchRequested = false
        capturing.set(false)
        listener = null
    }

    private fun saveCaptured(image: ImageProxy): String? {
        val raw = image.toBitmap()
        val upright = transformCaptured(raw, image.imageInfo.rotationDegrees, mirrorOutput)
        val dir = File(appContext.filesDir, DOCUMENT_SCAN_DIR).apply { mkdirs() }
        val file = File(dir, "src_${clock()}_${captureSeq.incrementAndGet()}.jpg")
        val saved = runCatching {
            FileOutputStream(file).use { out -> upright.compress(Bitmap.CompressFormat.JPEG, SAVE_QUALITY, out) }
        }.getOrDefault(false)
        upright.recycle()
        if (!saved || file.length() <= 0L) {
            runCatching { file.delete() }
            return null
        }
        return file.absolutePath
    }

    /** 按 sensor 旋转角把像素转正；前置摄像头输出再做水平镜像，与预览画面方向一致。 */
    private fun transformCaptured(raw: Bitmap, degrees: Int, mirror: Boolean): Bitmap {
        if (degrees == 0 && !mirror) return raw
        val matrix = Matrix()
        if (degrees != 0) matrix.postRotate(degrees.toFloat())
        if (mirror) matrix.postScale(-1f, 1f)
        val transformed = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
        if (transformed !== raw) raw.recycle()
        return transformed
    }

    @Suppress("DEPRECATION")
    private fun bindCamera(provider: ProcessCameraProvider) {
        val owner = lifecycleOwner ?: return
        val view = previewView ?: return
        try {
            provider.unbindAll()
            camera = null
            imageCapture = null
            val hasBack = provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)
            val hasFront = provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)
            if (!hasBack && !hasFront) {
                listener?.onDocumentCameraUnavailable("未检测到可用摄像头，无法拍摄文档")
                return
            }
            mirrorOutput = !hasBack && hasFront
            val selector = if (hasBack) CameraSelector.DEFAULT_BACK_CAMERA else CameraSelector.DEFAULT_FRONT_CAMERA
            val preview = Preview.Builder().build().also { it.setSurfaceProvider(view.surfaceProvider) }
            val capture = ImageCapture.Builder()
                .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                .setTargetRotation(view.display?.rotation ?: Surface.ROTATION_0)
                .build()
            val bound = provider.bindToLifecycle(owner, selector, preview, capture)
            camera = bound
            imageCapture = capture
            val target = bound
            if (target.cameraInfo.hasFlashUnit()) {
                runCatching { target.cameraControl.enableTorch(torchRequested) }
            }
            listener?.onDocumentCameraBound(hasFlashUnit = target.cameraInfo.hasFlashUnit())
        } catch (error: Exception) {
            camera = null
            imageCapture = null
            listener?.onDocumentCameraUnavailable("无法打开相机：${error.message ?: "未知错误"}")
        }
    }

    private companion object {
        const val SAVE_QUALITY = 92
    }
}
