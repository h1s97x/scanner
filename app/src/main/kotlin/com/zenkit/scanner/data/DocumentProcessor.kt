package com.zenkit.scanner.data

import com.zenkit.scanner.domain.DocumentPage
import com.zenkit.scanner.domain.DocumentQuad

/** 应用私有目录下存放文档拍摄源图的子目录名（filesDir/doc_scans）。 */
const val DOCUMENT_SCAN_DIR = "doc_scans"

/** 单页渲染结果：JPEG 字节与像素尺寸（写入 PDF 用）。 */
class RenderedDocumentPage(val jpeg: ByteArray, val width: Int, val height: Int)

/** 文档图像处理抽象：负责位图编解码，便于 ViewModel 在 JVM 单测中替换。 */
interface DocumentProcessor {
    /** 按页面的四角、旋转与增强渲染为 JPEG；源图缺失或四角退化时返回 null。 */
    fun renderJpeg(
        page: DocumentPage,
        maxSide: Int = DocumentImageProcessor.DEFAULT_OUTPUT_SIDE,
        quality: Int = DocumentImageProcessor.JPEG_QUALITY,
    ): RenderedDocumentPage?

    /** 生成用于缩略图列表的 JPEG 字节；失败返回 null。 */
    fun renderThumbnail(page: DocumentPage): ByteArray?

    /** 检测源图文档边缘（轴对齐外接矩形近似）；失败返回 null。 */
    fun detectCorners(sourcePath: String): DocumentQuad?
}
