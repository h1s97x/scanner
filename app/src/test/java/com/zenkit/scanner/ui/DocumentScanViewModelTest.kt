package com.zenkit.scanner.ui

import androidx.camera.view.PreviewView
import androidx.lifecycle.LifecycleOwner
import com.zenkit.scanner.camera.DocumentCameraController
import com.zenkit.scanner.data.DocumentProcessor
import com.zenkit.scanner.data.RenderedDocumentPage
import com.zenkit.scanner.domain.DocumentEnhancement
import com.zenkit.scanner.domain.DocumentPage
import com.zenkit.scanner.domain.DocumentPageList
import com.zenkit.scanner.domain.DocumentPoint
import com.zenkit.scanner.domain.DocumentQuad
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DocumentScanViewModelTest {

    private class Harness {
        val controller = FakeDocumentCameraController()
        val processor = FakeDocumentProcessor()
        val deleted = mutableListOf<String>()
        private var now = 1000L
        val vm = DocumentScanViewModel(
            controller = controller,
            processor = processor,
            ioDispatcher = Dispatchers.Unconfined,
            clock = { now },
            fileDeleter = { path -> deleted += path },
            scope = CoroutineScope(Dispatchers.Unconfined),
        )

        fun bind(hasFlash: Boolean = true) = controller.bind(hasFlash)

        /** 模拟拍摄一张照片并确认加入列表，返回加入后的页面。 */
        fun addCapturedPage(path: String, corners: DocumentQuad = DocumentQuad.full()): DocumentPage {
            vm.consumeMessage()
            controller.captureCount = 0
            vm.capturePage()
            controller.completeCapture(path)
            val pending = assertNotNull(vm.state.value.pending)
            assertEquals(path, pending.sourcePath)
            vm.updatePendingCorner(0, corners.topLeft)
            vm.updatePendingCorner(1, corners.topRight)
            vm.updatePendingCorner(2, corners.bottomRight)
            vm.updatePendingCorner(3, corners.bottomLeft)
            vm.confirmPending()
            vm.consumeMessage()
            return assertNotNull(vm.state.value.pages.lastOrNull())
        }
    }

    @Test
    fun captureOpensPendingWithAutoDetectedCorners() {
        val h = Harness()
        h.bind()
        val detected = DocumentQuad(
            topLeft = DocumentPoint(0.1f, 0.12f),
            topRight = DocumentPoint(0.9f, 0.1f),
            bottomRight = DocumentPoint(0.88f, 0.9f),
            bottomLeft = DocumentPoint(0.12f, 0.92f),
        )
        h.processor.detectResult = detected

        h.vm.capturePage()
        assertEquals(1, h.controller.captureCount)
        assertTrue(h.vm.state.value.capturing)

        h.controller.completeCapture("/scans/a.jpg")
        val state = h.vm.state.value
        assertFalse(state.capturing)
        val pending = assertNotNull(state.pending)
        assertEquals("/scans/a.jpg", pending.sourcePath)
        assertEquals(detected, pending.corners)
        assertTrue(pending.autoDetected)
        assertNull(pending.replacingId)
        assertEquals("已自动识别边缘，可拖动四角微调", state.message)
    }

    @Test
    fun captureWithoutDetectedEdgeKeepsFullQuadAndNotifies() {
        val h = Harness()
        h.bind()
        h.vm.capturePage()
        h.controller.completeCapture("/scans/a.jpg")
        val pending = assertNotNull(h.vm.state.value.pending)
        assertEquals(DocumentQuad.full(), pending.corners)
        assertEquals("未识别到明显边缘，请手动拖动四角", h.vm.state.value.message)
    }

    @Test
    fun confirmAddsPageWithGlobalEnhancementAndPendingRotation() {
        val h = Harness()
        h.bind()
        h.vm.applyEnhancement(DocumentEnhancement.BLACK_WHITE)
        h.vm.capturePage()
        h.controller.completeCapture("/scans/a.jpg")
        h.vm.rotatePending()
        h.vm.confirmPending()

        val state = h.vm.state.value
        assertNull(state.pending)
        assertEquals(1, state.pages.size)
        val page = state.pages.single()
        assertEquals("/scans/a.jpg", page.sourcePath)
        assertEquals(DocumentQuad.full(), page.corners)
        assertEquals(1, page.rotationQuarterTurns)
        assertEquals(DocumentEnhancement.BLACK_WHITE, page.enhancement)
        assertEquals(page.id, state.selectedId)
        assertTrue(state.thumbnails.containsKey(page.id))
    }

    @Test
    fun confirmRejectsDegenerateCorners() {
        val h = Harness()
        h.bind()
        h.vm.capturePage()
        h.controller.completeCapture("/scans/a.jpg")
        for (index in 0..3) h.vm.updatePendingCorner(index, DocumentPoint(0.5f, 0.5f))
        h.vm.confirmPending()

        val state = h.vm.state.value
        assertNotNull(state.pending)
        assertTrue(state.pages.isEmpty())
        assertEquals("裁剪区域太小或四角重合，请调整四角", state.message)
    }

    @Test
    fun resetPendingCornersRestoresFullQuad() {
        val h = Harness()
        h.bind()
        h.vm.capturePage()
        h.controller.completeCapture("/scans/a.jpg")
        h.vm.updatePendingCorner(0, DocumentPoint(0.3f, 0.3f))
        assertFalse(h.vm.state.value.pending!!.corners.topLeft == DocumentPoint(0f, 0f))
        h.vm.resetPendingCorners()
        val pending = assertNotNull(h.vm.state.value.pending)
        assertEquals(DocumentQuad.full(), pending.corners)
        assertFalse(pending.autoDetected)
    }

    @Test
    fun cancelPendingDeletesUnreferencedSource() {
        val h = Harness()
        h.bind()
        h.vm.capturePage()
        h.controller.completeCapture("/scans/temp.jpg")
        h.vm.cancelPending()

        val state = h.vm.state.value
        assertNull(state.pending)
        assertTrue(state.pages.isEmpty())
        assertEquals(listOf("/scans/temp.jpg"), h.deleted)
    }

    @Test
    fun editSelectedKeepsSourceWhenCancelled() {
        val h = Harness()
        h.bind()
        h.addCapturedPage("/scans/a.jpg")
        h.vm.editSelected()
        val pending = assertNotNull(h.vm.state.value.pending)
        assertEquals("/scans/a.jpg", pending.sourcePath)
        assertEquals("page_1000_1", pending.replacingId)
        assertFalse(pending.retake)
        h.vm.cancelPending()
        assertTrue(h.deleted.isEmpty())
        assertEquals(1, h.vm.state.value.pages.size)
    }

    @Test
    fun editSelectedUpdatesCornersAndRotationWithoutReplacingSource() {
        val h = Harness()
        h.bind()
        val added = h.addCapturedPage("/scans/a.jpg")
        h.vm.editSelected()
        h.vm.updatePendingCorner(0, DocumentPoint(0.2f, 0.25f))
        h.vm.rotatePending()
        h.vm.confirmPending()

        val state = h.vm.state.value
        val page = state.pages.single()
        assertEquals(added.id, page.id)
        assertEquals("/scans/a.jpg", page.sourcePath)
        assertEquals(DocumentPoint(0.2f, 0.25f), page.corners.topLeft)
        assertEquals(1, page.rotationQuarterTurns)
        assertTrue(h.deleted.isEmpty())
    }

    @Test
    fun retakeReplacesPageInPlaceAndDeletesOldSource() {
        val h = Harness()
        h.bind()
        val first = h.addCapturedPage("/scans/a.jpg")
        val second = h.addCapturedPage("/scans/b.jpg")
        h.vm.selectPage(first.id)
        h.controller.captureCount = 0
        h.vm.retakeSelected()
        assertEquals(1, h.controller.captureCount)
        h.controller.completeCapture("/scans/c.jpg")

        val pending = assertNotNull(h.vm.state.value.pending)
        assertEquals(first.id, pending.replacingId)
        assertTrue(pending.retake)
        assertEquals("/scans/c.jpg", pending.sourcePath)
        assertEquals(DocumentQuad.full(), pending.corners)

        h.vm.confirmPending()
        val state = h.vm.state.value
        assertEquals(listOf(first.id, second.id), state.pages.map { it.id })
        val replaced = state.pages[0]
        assertEquals("/scans/c.jpg", replaced.sourcePath)
        assertEquals(first.id, state.selectedId)
        assertEquals(listOf("/scans/a.jpg"), h.deleted)
        assertNotNull(state.thumbnails[first.id])
    }

    @Test
    fun cancellingRetakeDeletesNewCaptureAndKeepsPage() {
        val h = Harness()
        h.bind()
        val page = h.addCapturedPage("/scans/a.jpg")
        h.vm.retakeSelected()
        h.controller.completeCapture("/scans/temp.jpg")
        h.vm.cancelPending()
        assertEquals(listOf("/scans/temp.jpg"), h.deleted)
        assertEquals("/scans/a.jpg", h.vm.state.value.pages.single().sourcePath)
        assertEquals(page.id, h.vm.state.value.selectedId)
    }

    @Test
    fun moveSelectedReordersPagesAndKeepsSelection() {
        val h = Harness()
        h.bind()
        val a = h.addCapturedPage("/scans/a.jpg")
        val b = h.addCapturedPage("/scans/b.jpg")
        val c = h.addCapturedPage("/scans/c.jpg")
        assertEquals(listOf(a.id, b.id, c.id), h.vm.state.value.pages.map { it.id })

        h.vm.selectPage(a.id)
        h.vm.moveSelected(-1)
        assertEquals(listOf(a.id, b.id, c.id), h.vm.state.value.pages.map { it.id })

        h.vm.moveSelected(1)
        assertEquals(listOf(b.id, a.id, c.id), h.vm.state.value.pages.map { it.id })
        assertEquals(a.id, h.vm.state.value.selectedId)

        h.vm.moveSelected(1)
        assertEquals(listOf(b.id, c.id, a.id), h.vm.state.value.pages.map { it.id })
        h.vm.moveSelected(1)
        assertEquals(listOf(b.id, c.id, a.id), h.vm.state.value.pages.map { it.id })
    }

    @Test
    fun removeSelectedSelectsNeighborAndDeletesSource() {
        val h = Harness()
        h.bind()
        val a = h.addCapturedPage("/scans/a.jpg")
        val b = h.addCapturedPage("/scans/b.jpg")
        val c = h.addCapturedPage("/scans/c.jpg")

        h.vm.selectPage(b.id)
        h.vm.removeSelected()
        var state = h.vm.state.value
        assertEquals(listOf(a.id, c.id), state.pages.map { it.id })
        assertEquals(c.id, state.selectedId)
        assertFalse(state.thumbnails.containsKey(b.id))
        assertEquals(listOf("/scans/b.jpg"), h.deleted)

        h.vm.removeSelected()
        state = h.vm.state.value
        assertEquals(listOf(a.id), state.pages.map { it.id })
        assertEquals(a.id, state.selectedId)
        assertEquals(listOf("/scans/b.jpg", "/scans/c.jpg"), h.deleted)

        h.vm.removeSelected()
        state = h.vm.state.value
        assertTrue(state.pages.isEmpty())
        assertNull(state.selectedId)
        assertTrue(state.thumbnails.isEmpty())
    }

    @Test
    fun maxPagesRejectsAdditionalCapture() {
        val h = Harness()
        h.bind()
        repeat(DocumentPageList.DEFAULT_MAX_PAGES) { index ->
            h.addCapturedPage("/scans/page_$index.jpg")
        }
        assertEquals(DocumentPageList.DEFAULT_MAX_PAGES, h.vm.state.value.pages.size)
        h.controller.captureCount = 0
        h.vm.capturePage()
        assertEquals(0, h.controller.captureCount)
        assertTrue(h.vm.state.value.message!!.contains("最多添加"))
    }

    @Test
    fun applyEnhancementAppliesToAllPagesAndFutureCaptures() {
        val h = Harness()
        h.bind()
        h.addCapturedPage("/scans/a.jpg")
        h.addCapturedPage("/scans/b.jpg")
        assertTrue(h.vm.state.value.pages.all { it.enhancement == DocumentEnhancement.ORIGINAL })

        h.vm.applyEnhancement(DocumentEnhancement.GRAYSCALE)
        assertEquals(DocumentEnhancement.GRAYSCALE, h.vm.state.value.enhancement)
        assertTrue(h.vm.state.value.pages.all { it.enhancement == DocumentEnhancement.GRAYSCALE })

        val third = h.addCapturedPage("/scans/c.jpg")
        assertEquals(DocumentEnhancement.GRAYSCALE, third.enhancement)
        assertTrue(h.vm.state.value.pages.all { it.enhancement == DocumentEnhancement.GRAYSCALE })
    }

    @Test
    fun rotateSelectedOnlyRotatesSelectedPage() {
        val h = Harness()
        h.bind()
        val a = h.addCapturedPage("/scans/a.jpg")
        val b = h.addCapturedPage("/scans/b.jpg")
        h.vm.selectPage(a.id)
        h.vm.rotateSelected()
        val state = h.vm.state.value
        assertEquals(1, state.pages.first { it.id == a.id }.rotationQuarterTurns)
        assertEquals(0, state.pages.first { it.id == b.id }.rotationQuarterTurns)
    }

    @Test
    fun rotateAllRotatesEveryPage() {
        val h = Harness()
        h.bind()
        h.addCapturedPage("/scans/a.jpg")
        h.addCapturedPage("/scans/b.jpg")
        h.vm.rotateAll()
        assertTrue(h.vm.state.value.pages.all { it.normalizedRotation == 1 })
        h.vm.rotateAll()
        assertTrue(h.vm.state.value.pages.all { it.normalizedRotation == 2 })
    }

    @Test
    fun autoCropAllUpdatesDetectedPagesAndReportsPartial() {
        val h = Harness()
        h.bind()
        val detected = DocumentQuad(
            topLeft = DocumentPoint(0.08f, 0.1f),
            topRight = DocumentPoint(0.92f, 0.09f),
            bottomRight = DocumentPoint(0.9f, 0.93f),
            bottomLeft = DocumentPoint(0.1f, 0.9f),
        )
        h.addCapturedPage("/scans/a.jpg")
        h.addCapturedPage("/scans/b.jpg")
        h.processor.detectByPath = mapOf("/scans/a.jpg" to detected, "/scans/b.jpg" to null)

        h.vm.autoCropAll()
        val state = h.vm.state.value
        assertFalse(state.busy)
        assertEquals(detected, state.pages[0].corners)
        assertEquals(DocumentQuad.full(), state.pages[1].corners)
        assertEquals("已自动裁边 1 页，其余 1 页未识别到边缘", state.message)
    }

    @Test
    fun autoCropAllReportsWhenNothingDetected() {
        val h = Harness()
        h.bind()
        h.addCapturedPage("/scans/a.jpg")
        h.processor.detectResult = null
        h.vm.autoCropAll()
        assertEquals("未识别到明显边缘，可点「编辑」手动拖动四角", h.vm.state.value.message)
        assertEquals(DocumentQuad.full(), h.vm.state.value.pages.single().corners)
    }

    @Test
    fun autoCropSelectedOnlyTouchesSelectedPage() {
        val h = Harness()
        h.bind()
        val a = h.addCapturedPage("/scans/a.jpg")
        h.addCapturedPage("/scans/b.jpg")
        val detected = DocumentQuad(
            topLeft = DocumentPoint(0.15f, 0.15f),
            topRight = DocumentPoint(0.85f, 0.15f),
            bottomRight = DocumentPoint(0.85f, 0.85f),
            bottomLeft = DocumentPoint(0.15f, 0.85f),
        )
        h.processor.detectByPath = mapOf("/scans/a.jpg" to detected, "/scans/b.jpg" to detected)
        h.vm.selectPage(a.id)
        h.vm.autoCropSelected()
        val state = h.vm.state.value
        assertEquals(detected, state.pages[0].corners)
        assertEquals(DocumentQuad.full(), state.pages[1].corners)
        assertEquals("已自动裁边 1 页", state.message)
    }

    @Test
    fun pendingCornerUpdateClampsToUnitSquare() {
        val h = Harness()
        h.bind()
        h.vm.capturePage()
        h.controller.completeCapture("/scans/a.jpg")
        h.vm.updatePendingCorner(2, DocumentPoint(-0.4f, 1.8f))
        val pending = assertNotNull(h.vm.state.value.pending)
        assertEquals(DocumentPoint(0f, 1f), pending.corners.bottomRight)
        assertFalse(pending.autoDetected)
    }

    @Test
    fun torchOnlyTogglesWhenFlashUnitPresent() {
        val h = Harness()
        h.bind(hasFlash = false)
        h.vm.toggleTorch()
        assertFalse(h.vm.state.value.torchOn)
        assertTrue(h.controller.torchCalls.isEmpty())

        h.controller.bind(hasFlash = true)
        h.vm.toggleTorch()
        assertTrue(h.vm.state.value.torchOn)
        assertContentEquals(listOf(true), h.controller.torchCalls)
        h.vm.toggleTorch()
        assertFalse(h.vm.state.value.torchOn)
        assertContentEquals(listOf(true, false), h.controller.torchCalls)
    }

    @Test
    fun cameraUnavailableShowsErrorAndRetryClearsIt() {
        val h = Harness()
        h.controller.unavailable("无法打开相机：权限被拒绝")
        var state = h.vm.state.value
        assertEquals("无法打开相机：权限被拒绝", state.cameraError)
        assertFalse(state.cameraReady)

        h.vm.capturePage()
        assertEquals("相机不可用，请点击重试", h.vm.state.value.message)
        assertEquals(0, h.controller.captureCount)

        h.vm.retryCamera()
        state = h.vm.state.value
        assertNull(state.cameraError)
        assertFalse(state.cameraReady)
        assertEquals(1, h.controller.retryCount)
    }

    @Test
    fun captureBeforeReadyNotifiesAndDoesNotCallController() {
        val h = Harness()
        h.vm.capturePage()
        assertEquals("相机正在启动，请稍候", h.vm.state.value.message)
        assertEquals(0, h.controller.captureCount)
    }

    @Test
    fun captureFailureClearsCapturingAndShowsMessage() {
        val h = Harness()
        h.bind()
        h.vm.capturePage()
        assertTrue(h.vm.state.value.capturing)
        h.controller.failCapture("拍照失败：镜头被占用")
        val state = h.vm.state.value
        assertFalse(state.capturing)
        assertNull(state.pending)
        assertEquals("拍照失败：镜头被占用", state.message)
    }

    @Test
    fun retakeRequiresCameraReady() {
        val h = Harness()
        h.bind()
        h.addCapturedPage("/scans/a.jpg")
        h.controller.unavailable("相机断开")
        h.vm.retakeSelected()
        assertEquals("相机不可用，请先重试", h.vm.state.value.message)
        assertNull(h.vm.state.value.pending)
    }

    private class FakeDocumentCameraController : DocumentCameraController {
        override var listener: DocumentCameraController.Listener? = null
        var captureCount = 0
        var retryCount = 0
        var attached = false
        val torchCalls = mutableListOf<Boolean>()

        override fun attach(owner: LifecycleOwner, view: PreviewView) {
            attached = true
        }

        override fun detach() {
            attached = false
        }

        override fun retry() {
            retryCount += 1
        }

        override fun setTorch(enabled: Boolean) {
            torchCalls += enabled
        }

        override fun capture() {
            captureCount += 1
        }

        override fun release() {
            listener = null
        }

        fun bind(hasFlash: Boolean) {
            listener?.onDocumentCameraBound(hasFlash)
        }

        fun unavailable(message: String) {
            listener?.onDocumentCameraUnavailable(message)
        }

        fun completeCapture(path: String) {
            listener?.onDocumentCaptureSaved(path)
        }

        fun failCapture(message: String) {
            listener?.onDocumentCaptureFailed(message)
        }
    }

    private class FakeDocumentProcessor : DocumentProcessor {
        var detectResult: DocumentQuad? = null
        var detectByPath: Map<String, DocumentQuad?> = emptyMap()
        var thumbnailCount = 0

        override fun renderJpeg(page: DocumentPage, maxSide: Int, quality: Int): RenderedDocumentPage? =
            RenderedDocumentPage(jpeg = byteArrayOf(1, 2, 3, 4), width = 120, height = 160)

        override fun renderThumbnail(page: DocumentPage): ByteArray? {
            thumbnailCount += 1
            return byteArrayOf(9, 9, 9)
        }

        override fun detectCorners(sourcePath: String): DocumentQuad? =
            if (detectByPath.containsKey(sourcePath)) detectByPath[sourcePath] else detectResult
    }
}
