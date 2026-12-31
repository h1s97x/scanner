package com.zenkit.scanner.ui

import com.zenkit.scanner.domain.DocumentEnhancement
import com.zenkit.scanner.domain.DocumentPage
import com.zenkit.scanner.domain.DocumentQuad

/**
 * 拍摄后待确认的页面（四角编辑中）。
 * [replacingId] 为空表示新增页面；非空表示替换已有页面（[retake] 为 true 时替换源图，否则仅修改四角与旋转）。
 */
data class PendingDocumentCapture(
    val sourcePath: String,
    val corners: DocumentQuad = DocumentQuad.full(),
    val rotationQuarterTurns: Int = 0,
    val replacingId: String? = null,
    val retake: Boolean = false,
    val autoDetected: Boolean = false,
) {
    val normalizedRotation: Int get() = ((rotationQuarterTurns % 4) + 4) % 4
}

/** 文档扫描界面状态。 */
data class DocumentScanUiState(
    val pages: List<DocumentPage> = emptyList(),
    val selectedId: String? = null,
    val pending: PendingDocumentCapture? = null,
    /** 全局增强模式：批量应用到全部页面，新拍页面也使用该模式。 */
    val enhancement: DocumentEnhancement = DocumentEnhancement.ORIGINAL,
    val cameraReady: Boolean = false,
    val cameraError: String? = null,
    val torchOn: Boolean = false,
    val hasFlashUnit: Boolean = false,
    val capturing: Boolean = false,
    val busy: Boolean = false,
    val busyLabel: String? = null,
    val message: String? = null,
    /** 页面 id → 缩略图 JPEG 字节；渲染完成后异步填充。 */
    val thumbnails: Map<String, ByteArray> = emptyMap(),
) {
    val selectedPage: DocumentPage? get() = pages.firstOrNull { it.id == selectedId } ?: pages.firstOrNull()

    val selectedIndex: Int get() = pages.indexOfFirst { it.id == selectedPage?.id }.coerceAtLeast(0)
}
