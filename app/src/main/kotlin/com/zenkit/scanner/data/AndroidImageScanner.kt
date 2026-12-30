package com.zenkit.scanner.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import com.zenkit.scanner.domain.ScanFormat
import com.zenkit.scanner.domain.ScanResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max

/**
 * 相册图片识别：按最长边降采样到 2048 以内，在 IO 线程尝试 0 / 90 / 270 / 180 度旋转后交给 ZXing。
 * API 28+ 用 ImageDecoder（自动处理 EXIF 方向），API 26/27 用 BitmapFactory + ExifInterface 手动旋转。
 */
class AndroidImageScanner(
    context: Context,
    private val decoder: ZxingDecoder,
) : ImageScanner {

    private val appContext = context.applicationContext

    override suspend fun scan(uri: String, formats: Set<ScanFormat>): ImageScanOutcome = withContext(Dispatchers.IO) {
        try {
            val bitmap = decodeBitmap(Uri.parse(uri))
                ?: return@withContext ImageScanOutcome.Failed("无法读取所选图片，请更换一张重试")
            try {
                val results = decodeWithRotations(bitmap, formats)
                when {
                    results.isEmpty() -> ImageScanOutcome.NotFound
                    results.size == 1 -> ImageScanOutcome.Found(results.first())
                    else -> ImageScanOutcome.Multiple(results)
                }
            } finally {
                bitmap.recycle()
            }
        } catch (_: OutOfMemoryError) {
            ImageScanOutcome.Failed("图片过大，无法识别，请更换一张重试")
        } catch (_: Exception) {
            ImageScanOutcome.Failed("图片识别失败，请更换一张重试")
        }
    }

    private fun decodeWithRotations(bitmap: Bitmap, formats: Set<ScanFormat>): List<ScanResult> {
        val argb = if (bitmap.config == Bitmap.Config.ARGB_8888) {
            bitmap
        } else {
            bitmap.copy(Bitmap.Config.ARGB_8888, false) ?: bitmap
        }
        try {
            for (degrees in intArrayOf(0, 90, 270, 180)) {
                val candidate = if (degrees == 0) {
                    argb
                } else {
                    Bitmap.createBitmap(
                        argb,
                        0,
                        0,
                        argb.width,
                        argb.height,
                        Matrix().apply { postRotate(degrees.toFloat()) },
                        true,
                    )
                }
                val results = decodeBitmap(candidate, formats)
                if (candidate !== argb) candidate.recycle()
                if (results.isNotEmpty()) return results
            }
            return emptyList()
        } finally {
            if (argb !== bitmap) argb.recycle()
        }
    }

    private fun decodeBitmap(bitmap: Bitmap, formats: Set<ScanFormat>): List<ScanResult> {
        val width = bitmap.width
        val height = bitmap.height
        if (width <= 0 || height <= 0) return emptyList()
        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
        return decoder.decodeAllRgb(pixels, width, height, formats)
    }

    private fun decodeBitmap(uri: Uri): Bitmap? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) decodeModern(uri) else decodeLegacy(uri)

    private fun decodeModern(uri: Uri): Bitmap? {
        val source = ImageDecoder.createSource(appContext.contentResolver, uri)
        return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            val maxSide = max(info.size.width, info.size.height)
            val sample = ((maxSide + MAX_SIDE - 1) / MAX_SIDE).coerceAtLeast(1)
            decoder.setTargetSampleSize(sample)
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
    }

    private fun decodeLegacy(uri: Uri): Bitmap? {
        val resolver = appContext.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        val maxSide = max(bounds.outWidth, bounds.outHeight)
        if (maxSide <= 0) return null
        var sample = 1
        // 逐级翻倍采样，保证解码后的最长边不超过 MAX_SIDE，避免大图占满内存
        while (maxSide / sample > MAX_SIDE) sample *= 2
        val options = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = resolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, options)
        } ?: return null

        val orientation = runCatching {
            resolver.openInputStream(uri)?.use {
                ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
            } ?: ExifInterface.ORIENTATION_NORMAL
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
        val degrees = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90
            ExifInterface.ORIENTATION_ROTATE_180 -> 180
            ExifInterface.ORIENTATION_ROTATE_270 -> 270
            else -> 0
        }
        if (degrees == 0) return decoded
        val rotated = Bitmap.createBitmap(
            decoded,
            0,
            0,
            decoded.width,
            decoded.height,
            Matrix().apply { postRotate(degrees.toFloat()) },
            true,
        )
        if (rotated !== decoded) decoded.recycle()
        return rotated
    }

    private companion object {
        const val MAX_SIDE = 2048
    }
}
