package com.zenkit.scanner.domain

import java.io.ByteArrayOutputStream
import java.util.Locale

/** PDF 页面尺寸策略：固定 A4 纵向（图片等比居中缩放）或按每张图像素比例。 */
enum class DocumentPdfLayout(val label: String) {
    A4("A4"),
    IMAGE_RATIO("按图像比例"),
}

/** 一页 PDF 图片：已编码的 JPEG 字节与像素尺寸（决定展示比例）。 */
data class DocumentPdfImagePage(
    val jpeg: ByteArray,
    val width: Int,
    val height: Int,
)

/**
 * 纯 Kotlin 的极简 PDF 生成器：把每页 JPEG 作为 DCTDecode XObject 嵌入，避免引入第三方 PDF 库。
 * 只依赖 java.io，可在 JVM 单测中直接校验页数、MediaBox、对象偏移与 xref。
 */
object DocumentPdfWriter {
    const val A4_WIDTH = 595.28f
    const val A4_HEIGHT = 841.89f
    private const val MAX_IMAGE_PAGE_SIDE = 842f
    private const val PIXEL_TO_POINT = 0.75f

    /** 空页或图片参数非法时返回 null；否则返回完整 PDF 字节（PDF 1.4）。 */
    fun build(pages: List<DocumentPdfImagePage>, layout: DocumentPdfLayout): ByteArray? {
        if (pages.isEmpty()) return null
        if (pages.any { it.jpeg.isEmpty() || it.width <= 0 || it.height <= 0 }) return null

        val out = ByteArrayOutputStream()
        fun writeAscii(text: String) {
            out.write(text.toByteArray(Charsets.ISO_8859_1))
        }

        // 对象编号：1 Catalog，2 Pages，之后每页 3 个对象（Page / Image / Content）
        val pageIds = pages.indices.map { 3 + it * 3 }
        val objectCount = 2 + pages.size * 3
        val offsets = IntArray(objectCount + 1)

        writeAscii("%PDF-1.4\n")
        // 二进制标记注释，提示工具按二进制处理
        out.write(byteArrayOf(0x25, 0xE2.toByte(), 0xE3.toByte(), 0xCF.toByte(), 0xD3.toByte(), 0x0A))

        fun beginObject(id: Int) {
            offsets[id] = out.size()
            writeAscii("$id 0 obj\n")
        }
        fun endObject() {
            writeAscii("endobj\n")
        }

        // 1: Catalog
        beginObject(1)
        writeAscii("<< /Type /Catalog /Pages 2 0 R >>\n")
        endObject()

        // 2: Pages
        beginObject(2)
        val kids = pageIds.joinToString(" ") { "$it 0 R" }
        writeAscii("<< /Type /Pages /Kids [$kids] /Count ${pages.size} >>\n")
        endObject()

        pages.forEachIndexed { index, page ->
            val pageId = pageIds[index]
            val imageId = pageId + 1
            val contentId = pageId + 2
            val (pageWidth, pageHeight) = pageSize(page.width, page.height, layout)
            val (drawWidth, drawHeight, offsetX, offsetY) = imagePlacement(page, pageWidth, pageHeight, layout)

            // Page
            beginObject(pageId)
            writeAscii(
                "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 ${number(pageWidth)} ${number(pageHeight)}] " +
                    "/Resources << /XObject << /Im0 $imageId 0 R >> >> /Contents $contentId 0 R >>\n",
            )
            endObject()

            // Image XObject（直接嵌入 JPEG 原始字节）
            beginObject(imageId)
            writeAscii(
                "<< /Type /XObject /Subtype /Image /Width ${page.width} /Height ${page.height} " +
                    "/ColorSpace /DeviceRGB /BitsPerComponent 8 /Filter /DCTDecode /Length ${page.jpeg.size} >>\nstream\n",
            )
            out.write(page.jpeg)
            writeAscii("\nendstream\n")
            endObject()

            // Content stream：把图片绘制到页面指定区域
            val content = "q ${number(drawWidth)} 0 0 ${number(drawHeight)} ${number(offsetX)} ${number(offsetY)} cm /Im0 Do Q\n"
            beginObject(contentId)
            writeAscii("<< /Length ${content.length} >>\nstream\n$content")
            writeAscii("endstream\n")
            endObject()
        }

        val xrefOffset = out.size()
        writeAscii("xref\n0 ${objectCount + 1}\n")
        writeAscii("0000000000 65535 f \n")
        for (id in 1..objectCount) {
            writeAscii(String.format(Locale.US, "%010d 00000 n \n", offsets[id]))
        }
        writeAscii("trailer\n<< /Size ${objectCount + 1} /Root 1 0 R >>\nstartxref\n$xrefOffset\n%%EOF\n")
        return out.toByteArray()
    }

    /** 页面尺寸（PDF 点，1/72 英寸）：A4 固定纵向；按图像比例时按 96dpi 换算并限制最长边。 */
    fun pageSize(width: Int, height: Int, layout: DocumentPdfLayout): Pair<Float, Float> = when (layout) {
        DocumentPdfLayout.A4 -> A4_WIDTH to A4_HEIGHT
        DocumentPdfLayout.IMAGE_RATIO -> {
            val w = width * PIXEL_TO_POINT
            val h = height * PIXEL_TO_POINT
            val longest = maxOf(w, h)
            val scale = if (longest > MAX_IMAGE_PAGE_SIDE) MAX_IMAGE_PAGE_SIDE / longest else 1f
            (w * scale) to (h * scale)
        }
    }

    /** 图片在页面内的绘制区域 (宽, 高, x, y)：A4 等比居中留白，按图像比例时铺满整页。 */
    private fun imagePlacement(
        page: DocumentPdfImagePage,
        pageWidth: Float,
        pageHeight: Float,
        layout: DocumentPdfLayout,
    ): FloatArray = if (layout == DocumentPdfLayout.IMAGE_RATIO) {
        floatArrayOf(pageWidth, pageHeight, 0f, 0f)
    } else {
        val scale = minOf(pageWidth / page.width, pageHeight / page.height)
        val drawWidth = page.width * scale
        val drawHeight = page.height * scale
        floatArrayOf(drawWidth, drawHeight, (pageWidth - drawWidth) / 2f, (pageHeight - drawHeight) / 2f)
    }

    /** 数字格式化：最多两位小数并去掉多余的 0，保证 PDF 语法简洁稳定。 */
    private fun number(value: Float): String {
        val text = String.format(Locale.US, "%.2f", value)
        return text.trimEnd('0').trimEnd('.')
    }
}
