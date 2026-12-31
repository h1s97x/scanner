package com.zenkit.scanner.ui

import com.zenkit.scanner.domain.DocumentEnhancement
import com.zenkit.scanner.domain.DocumentPage
import com.zenkit.scanner.domain.DocumentPdfLayout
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

/** API 26–28 保存到下载目录的回退请求：界面拉起 SAF CreateDocument 并把 [pdf] 写入用户选定的位置。 */
class SafExportRequest(val suggestedName: String, val pdf: ByteArray)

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
    /** 导出对话框是否打开。 */
    val showExport: Boolean = false,
    /** 导出文件名输入框内容（可带不带 .pdf，导出时统一清洗）。 */
    val exportName: String = "",
    val exportLayout: DocumentPdfLayout = DocumentPdfLayout.A4,
    /** 本次导出最近一次保存到应用目录的文件名；分享 / 外部打开复用它，改动名称或版式后失效。 */
    val exportedFile: String? = null,
    /** 非空时界面需要拉起 SAF CreateDocument 保存 PDF（API 26–28 下载目录回退）。 */
    val safRequest: SafExportRequest? = null,
) {
    val selectedPage: DocumentPage? get() = pages.firstOrNull { it.id == selectedId } ?: pages.firstOrNull()

    val selectedIndex: Int get() = pages.indexOfFirst { it.id == selectedPage?.id }.coerceAtLeast(0)
}
