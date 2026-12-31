package com.zenkit.scanner.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.zenkit.scanner.domain.DocumentEdgeDetector
import com.zenkit.scanner.domain.DocumentEnhancer
import com.zenkit.scanner.domain.DocumentImageOps
import com.zenkit.scanner.domain.DocumentPage
import com.zenkit.scanner.domain.DocumentQuad
import com.zenkit.scanner.domain.PerspectiveTransform
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.roundToInt

/**
 * 文档图像处理：解码源图 → 四角透视校正 → 旋转 → 增强 → 编码 JPEG / 缩略图 / 自动裁边。
 * 像素算法在 domain 层（纯 Kotlin 可单测），这里只负责 Android 位图编解码。
 */
object DocumentImageProcessor : DocumentProcessor {
    const val MAX_SOURCE_SIDE = 2200
    const val DEFAULT_OUTPUT_SIDE = 2000
    const val JPEG_QUALITY = 88
    private const val PREVIEW_SIDE = 1400
    private const val THUMBNAIL_SIDE = 220
    private const val DETECT_SIDE = 640
    private const val THUMBNAIL_QUALITY = 80

    override fun renderJpeg(page: DocumentPage, maxSide: Int, quality: Int): RenderedDocumentPage? {
        val bitmap = render(page, maxSide) ?: return null
        val width = bitmap.width
        val height = bitmap.height
        val out = ByteArrayOutputStream()
        val ok = bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
        bitmap.recycle()
        if (!ok || out.size() == 0) return null
        return RenderedDocumentPage(out.toByteArray(), width, height)
    }

    override fun renderThumbnail(page: DocumentPage): ByteArray? {
        val bitmap = render(page, THUMBNAIL_SIDE) ?: return null
        val out = ByteArrayOutputStream()
        val ok = bitmap.compress(Bitmap.CompressFormat.JPEG, THUMBNAIL_QUALITY, out)
        bitmap.recycle()
        if (!ok || out.size() == 0) return null
        return out.toByteArray()
    }

    override fun detectCorners(sourcePath: String): DocumentQuad? {
        val source = decodeScaled(sourcePath, DETECT_SIDE) ?: return null
        return try {
            val width = source.width
            val height = source.height
            val pixels = IntArray(width * height)
            source.getPixels(pixels, 0, width, 0, 0, width, height)
            DocumentEdgeDetector.detect(pixels, width, height)
        } finally {
            source.recycle()
        }
    }

    /** 为四角编辑页解码预览位图（最长边不超过 1400px，调用方负责 recycle）。 */
    fun decodePreview(sourcePath: String): Bitmap? = decodeScaled(sourcePath, PREVIEW_SIDE)

    /** 渲染单页为位图（调用方负责 recycle）；源图缺失或四角退化时返回 null。 */
    fun render(page: DocumentPage, maxSide: Int = DEFAULT_OUTPUT_SIDE): Bitmap? {
        val source = decodeScaled(page.sourcePath, MAX_SOURCE_SIDE) ?: return null
        return try {
            val width = source.width
            val height = source.height
            val pixels = IntArray(width * height)
            source.getPixels(pixels, 0, width, 0, 0, width, height)
            renderFromPixels(pixels, width, height, page, maxSide)
        } finally {
            source.recycle()
        }
    }

    private fun renderFromPixels(pixels: IntArray, width: Int, height: Int, page: DocumentPage, maxSide: Int): Bitmap? {
        val corners = page.corners.clamped()
        if (!corners.isUsable) return null
        val (outWidth, outHeight) = DocumentImageOps.perspectiveOutputSize(corners, width, height, maxSide)
        val corrected = PerspectiveTransform.correct(pixels, width, height, corners, outWidth, outHeight) ?: return null
        val rotated = DocumentImageOps.rotateClockwise(corrected, outWidth, outHeight, page.normalizedRotation)
        val enhanced = DocumentEnhancer.apply(rotated.pixels, rotated.width, rotated.height, page.enhancement)
        return Bitmap.createBitmap(enhanced, rotated.width, rotated.height, Bitmap.Config.ARGB_8888)
    }

    /** 按最长边采样解码，避免整张原图进入内存。 */
    private fun decodeScaled(sourcePath: String, maxSide: Int): Bitmap? {
        if (!File(sourcePath).isFile) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(sourcePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        var longest = maxOf(bounds.outWidth, bounds.outHeight)
        while (longest / 2 >= maxSide) {
            sample *= 2
            longest /= 2
        }
        val options = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = runCatching { BitmapFactory.decodeFile(sourcePath, options) }.getOrNull() ?: return null
        val decodedLongest = maxOf(decoded.width, decoded.height)
        if (decodedLongest <= maxSide) return decoded
        val scale = maxSide.toFloat() / decodedLongest
        val scaled = Bitmap.createScaledBitmap(
            decoded,
            (decoded.width * scale).roundToInt().coerceAtLeast(1),
            (decoded.height * scale).roundToInt().coerceAtLeast(1),
            true,
        )
        if (scaled !== decoded) decoded.recycle()
        return scaled
    }
}
