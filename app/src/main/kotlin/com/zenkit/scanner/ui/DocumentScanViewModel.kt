package com.zenkit.scanner.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.zenkit.scanner.camera.DocumentCameraController
import com.zenkit.scanner.data.DocumentProcessor
import com.zenkit.scanner.domain.DocumentEnhancement
import com.zenkit.scanner.domain.DocumentPage
import com.zenkit.scanner.domain.DocumentPageList
import com.zenkit.scanner.domain.DocumentPoint
import com.zenkit.scanner.domain.DocumentQuad
import kotlinx.coroutines.CoroutineDispatcher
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
import kotlinx.coroutines.withContext
import java.io.File

/**
 * 文档扫描 ViewModel：管理拍摄 → 四角确认 → 页面列表（重排 / 删除 / 重拍 / 编辑）→
 * 批量旋转与增强，并异步生成缩略图。图像像素运算交给 [DocumentProcessor]，便于 JVM 单测替换。
 */
class DocumentScanViewModel(
    private val controller: DocumentCameraController,
    private val processor: DocumentProcessor,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val clock: () -> Long = { System.currentTimeMillis() },
    private val fileDeleter: (String) -> Unit = { path ->
        runCatching { File(path).delete() }
        Unit
    },
    sourceDir: File? = null,
    scope: CoroutineScope? = null,
) : ViewModel(), DocumentCameraController.Listener {

    private val _state = MutableStateFlow(DocumentScanUiState())
    val state: StateFlow<DocumentScanUiState> = _state.asStateFlow()

    private val ownScope: CoroutineScope? =
        if (scope == null) CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate) else null
    private val workScope: CoroutineScope = scope ?: ownScope!!

    /** 页面 id → 缩略图对应的页面特征键，用于跳过未变化页面的重复渲染。 */
    private val thumbKeys = mutableMapOf<String, String>()
    private var thumbnailJob: Job? = null
    private var idSeq = 0

    /** 进行中的拍照目标页 id：null 表示新增页面，非空表示重拍该页。 */
    private var captureTargetId: String? = null

    init {
        controller.listener = this
        // 页面仅存在于本次会话，启动时清理上次遗留的临时源图
        sourceDir?.listFiles()?.forEach { file -> if (file.isFile) runCatching { file.delete() } }
    }

    override fun onCleared() {
        thumbnailJob?.cancel()
        ownScope?.cancel()
        controller.release()
    }

    // ---------- 相机回调 ----------

    override fun onDocumentCameraBound(hasFlashUnit: Boolean) {
        _state.update {
            it.copy(
                cameraReady = true,
                cameraError = null,
                hasFlashUnit = hasFlashUnit,
                torchOn = if (hasFlashUnit) it.torchOn else false,
            )
        }
    }

    override fun onDocumentCameraUnavailable(message: String) {
        captureTargetId = null
        _state.update {
            it.copy(cameraReady = false, cameraError = message, capturing = false, torchOn = false)
        }
    }

    override fun onDocumentCaptureSaved(path: String) {
        val targetId = captureTargetId
        captureTargetId = null
        _state.update { it.copy(capturing = false) }
        openPending(sourcePath = path, replacingId = targetId, retake = targetId != null)
    }

    override fun onDocumentCaptureFailed(message: String) {
        captureTargetId = null
        _state.update { it.copy(capturing = false, message = message) }
    }

    // ---------- 拍摄与相机控制 ----------

    fun capturePage() {
        val current = _state.value
        if (current.busy || current.pending != null) return
        if (current.cameraError != null) {
            notify("相机不可用，请点击重试")
            return
        }
        if (!current.cameraReady) {
            notify("相机正在启动，请稍候")
            return
        }
        if (current.pages.size >= DocumentPageList.DEFAULT_MAX_PAGES) {
            notify("最多添加 ${DocumentPageList.DEFAULT_MAX_PAGES} 页，请先删除不需要的页面")
            return
        }
        captureTargetId = null
        startCapture()
    }

    /** 重拍当前选中页：拍完后以新源图替换该页，保留原位置与顺序。 */
    fun retakeSelected() {
        val current = _state.value
        if (current.busy || current.pending != null) return
        val page = current.selectedPage ?: return
        if (current.cameraError != null) {
            notify("相机不可用，请先重试")
            return
        }
        if (!current.cameraReady) {
            notify("相机正在启动，请稍候")
            return
        }
        captureTargetId = page.id
        startCapture()
    }

    fun toggleTorch() {
        val current = _state.value
        if (!current.cameraReady || !current.hasFlashUnit || current.cameraError != null) return
        val next = !current.torchOn
        _state.update { it.copy(torchOn = next) }
        controller.setTorch(next)
    }

    fun retryCamera() {
        _state.update { it.copy(cameraError = null, cameraReady = false, capturing = false, torchOn = false) }
        controller.setTorch(false)
        controller.retry()
    }

    private fun startCapture() {
        if (_state.value.capturing) return
        _state.update { it.copy(capturing = true) }
        controller.capture()
    }

    // ---------- 待确认页（四角编辑） ----------

    private fun openPending(sourcePath: String, replacingId: String?, retake: Boolean) {
        val existing = replacingId?.let { id -> _state.value.pages.firstOrNull { it.id == id } }
        val keepExisting = existing?.takeIf { !retake }
        _state.update { current ->
            current.copy(
                pending = PendingDocumentCapture(
                    sourcePath = sourcePath,
                    corners = keepExisting?.corners ?: DocumentQuad.full(),
                    rotationQuarterTurns = keepExisting?.normalizedRotation ?: 0,
                    replacingId = replacingId,
                    retake = retake,
                ),
            )
        }
        if (keepExisting == null) autoDetectPending()
    }

    fun updatePendingCorner(index: Int, point: DocumentPoint) {
        _state.update { current ->
            val pending = current.pending ?: return@update current
            current.copy(pending = pending.copy(corners = pending.corners.withCorner(index, point), autoDetected = false))
        }
    }

    fun resetPendingCorners() {
        _state.update { current ->
            val pending = current.pending ?: return@update current
            current.copy(pending = pending.copy(corners = DocumentQuad.full(), autoDetected = false))
        }
    }

    fun rotatePending() {
        _state.update { current ->
            val pending = current.pending ?: return@update current
            current.copy(pending = pending.copy(rotationQuarterTurns = (pending.normalizedRotation + 1) % 4))
        }
    }

    /** 对当前待确认页执行自动裁边；结果不可用或未识别时保留原四角并提示手动调整。 */
    fun autoDetectPending() {
        val pending = _state.value.pending ?: return
        workScope.launch {
            val corners = withContext(ioDispatcher) { processor.detectCorners(pending.sourcePath) }
            val active = _state.value.pending
            if (active == null || active.sourcePath != pending.sourcePath) return@launch
            if (corners != null && corners.isUsable) {
                _state.update { current ->
                    val currentPending = current.pending
                    if (currentPending != null && currentPending.sourcePath == pending.sourcePath) {
                        current.copy(pending = currentPending.copy(corners = corners, autoDetected = true))
                    } else {
                        current
                    }
                }
                notify("已自动识别边缘，可拖动四角微调")
            } else {
                notify("未识别到明显边缘，请手动拖动四角")
            }
        }
    }

    fun confirmPending() {
        val current = _state.value
        val pending = current.pending ?: return
        if (current.busy) return
        val corners = pending.corners.clamped()
        if (!corners.isUsable) {
            notify("裁剪区域太小或四角重合，请调整四角")
            return
        }
        val existing = pending.replacingId?.let { id -> current.pages.firstOrNull { it.id == id } }
        val rotation = pending.normalizedRotation
        val page = when {
            existing != null && pending.retake -> existing.copy(
                sourcePath = pending.sourcePath,
                corners = corners,
                rotationQuarterTurns = rotation,
                enhancement = current.enhancement,
            )
            existing != null -> existing.copy(corners = corners, rotationQuarterTurns = rotation)
            else -> DocumentPage(
                id = nextPageId(),
                sourcePath = pending.sourcePath,
                corners = corners,
                rotationQuarterTurns = rotation,
                enhancement = current.enhancement,
            )
        }
        val pages = if (existing != null) {
            DocumentPageList.replace(current.pages, page)
        } else {
            val added = DocumentPageList.add(current.pages, page)
            if (added.size == current.pages.size) {
                notify("最多添加 ${DocumentPageList.DEFAULT_MAX_PAGES} 页，请先删除不需要的页面")
                return
            }
            added
        }
        val abandonedSource = if (existing != null && pending.retake && existing.sourcePath != pending.sourcePath) {
            existing.sourcePath
        } else {
            null
        }
        _state.update { it.copy(pages = pages, selectedId = page.id, pending = null) }
        if (abandonedSource != null) deleteSourceAsync(abandonedSource)
        refreshThumbnails()
    }

    fun cancelPending() {
        val pending = _state.value.pending ?: return
        _state.update { it.copy(pending = null) }
        // 新增与重拍产生的新源图未被引用，取消时删除；编辑已有页面时源图仍被页面引用，保留
        if (pending.replacingId == null || pending.retake) deleteSourceAsync(pending.sourcePath)
    }

    // ---------- 页面列表操作 ----------

    fun selectPage(id: String) {
        if (_state.value.pages.any { it.id == id }) _state.update { it.copy(selectedId = id) }
    }

    fun moveSelected(delta: Int) {
        val current = _state.value
        if (current.busy) return
        val id = current.selectedPage?.id ?: return
        val pages = DocumentPageList.move(current.pages, id, delta)
        if (pages != current.pages) {
            _state.update { it.copy(pages = pages, selectedId = id) }
        }
    }

    fun removeSelected() {
        val current = _state.value
        if (current.busy) return
        val id = current.selectedPage?.id ?: return
        val index = current.pages.indexOfFirst { it.id == id }
        val page = current.pages.getOrNull(index) ?: return
        val remaining = DocumentPageList.remove(current.pages, id)
        val nextSelected = remaining.getOrNull(index.coerceIn(0, (remaining.size - 1).coerceAtLeast(0)))?.id
        thumbKeys.remove(id)
        _state.update { it.copy(pages = remaining, selectedId = nextSelected, thumbnails = it.thumbnails - id) }
        deleteSourceAsync(page.sourcePath)
    }

    /** 打开当前选中页的四角编辑（仅修改四角与旋转，不重新拍摄）。 */
    fun editSelected() {
        val current = _state.value
        if (current.busy || current.pending != null) return
        val page = current.selectedPage ?: return
        _state.update {
            it.copy(
                pending = PendingDocumentCapture(
                    sourcePath = page.sourcePath,
                    corners = page.corners,
                    rotationQuarterTurns = page.normalizedRotation,
                    replacingId = page.id,
                    retake = false,
                ),
            )
        }
    }

    fun rotateSelected() {
        val current = _state.value
        if (current.busy) return
        val page = current.selectedPage ?: return
        val rotated = page.copy(rotationQuarterTurns = page.normalizedRotation + 1)
        _state.update { it.copy(pages = DocumentPageList.replace(it.pages, rotated)) }
        refreshThumbnails()
    }

    /** 全部页面顺时针旋转 90°。 */
    fun rotateAll() {
        val current = _state.value
        if (current.busy || current.pages.isEmpty()) return
        _state.update { it.copy(pages = DocumentPageList.rotateAll(it.pages)) }
        refreshThumbnails()
    }

    /** 全局增强模式：批量应用到全部页面，并对之后新拍的页面生效。 */
    fun applyEnhancement(mode: DocumentEnhancement) {
        val current = _state.value
        if (current.busy || current.enhancement == mode) return
        _state.update { it.copy(enhancement = mode, pages = DocumentPageList.setEnhancement(it.pages, mode)) }
        refreshThumbnails()
    }

    fun autoCropSelected() {
        val page = _state.value.selectedPage ?: return
        autoCrop(listOf(page))
    }

    fun autoCropAll() {
        val pages = _state.value.pages
        if (pages.isEmpty()) return
        autoCrop(pages)
    }

    private fun autoCrop(targets: List<DocumentPage>) {
        val current = _state.value
        if (current.busy || current.pending != null) return
        workScope.launch {
            _state.update { it.copy(busy = true, busyLabel = "正在自动裁边…") }
            val results = withContext(ioDispatcher) {
                targets.map { page ->
                    val corners = processor.detectCorners(page.sourcePath)
                    if (corners != null && corners.isUsable) page.copy(corners = corners) else page
                }
            }
            val changed = results.zip(targets).count { (updated, original) -> updated.corners != original.corners }
            if (changed > 0) {
                val byId = results.associateBy { it.id }
                _state.update { state -> state.copy(pages = state.pages.map { byId[it.id] ?: it }) }
            }
            _state.update { it.copy(busy = false, busyLabel = null) }
            val failed = targets.size - changed
            notify(
                when {
                    changed == 0 -> "未识别到明显边缘，可点「编辑」手动拖动四角"
                    failed == 0 -> "已自动裁边 $changed 页"
                    else -> "已自动裁边 $changed 页，其余 $failed 页未识别到边缘"
                },
            )
            if (changed > 0) refreshThumbnails()
        }
    }

    // ---------- 提示 ----------

    fun notify(message: String) {
        _state.update { it.copy(message = message) }
    }

    fun consumeMessage() {
        _state.update { it.copy(message = null) }
    }

    // ---------- 内部工具 ----------

    private fun nextPageId(): String = "page_${clock()}_${++idSeq}"

    private fun deleteSourceAsync(path: String) {
        workScope.launch { withContext(ioDispatcher) { fileDeleter(path) } }
    }

    private fun thumbKey(page: DocumentPage): String =
        "${page.sourcePath}|${page.corners}|${page.normalizedRotation}|${page.enhancement.key}"

    /** 按页序生成缩略图：仅重新渲染特征键发生变化的页面，已删除页面的缩略图随状态移除。 */
    private fun refreshThumbnails() {
        val pages = _state.value.pages
        val alive = pages.map { it.id }.toSet()
        thumbKeys.keys.retainAll(alive)
        thumbnailJob?.cancel()
        thumbnailJob = workScope.launch {
            for (page in pages) {
                val key = thumbKey(page)
                if (thumbKeys[page.id] == key) continue
                val bytes = withContext(ioDispatcher) { processor.renderThumbnail(page) }
                if (bytes == null || bytes.isEmpty()) continue
                thumbKeys[page.id] = key
                _state.update { current ->
                    if (current.pages.any { it.id == page.id }) {
                        current.copy(thumbnails = current.thumbnails + (page.id to bytes))
                    } else {
                        current
                    }
                }
            }
        }
    }

    companion object {
        fun factory(
            controller: DocumentCameraController,
            processor: DocumentProcessor,
            sourceDir: File? = null,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer { DocumentScanViewModel(controller, processor, sourceDir = sourceDir) }
        }
    }
}
