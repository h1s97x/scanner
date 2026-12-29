package com.zenkit.scanner.data

import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.ReaderException
import com.google.zxing.common.GlobalHistogramBinarizer
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.multi.GenericMultipleBarcodeReader
import com.google.zxing.multi.qrcode.QRCodeMultiReader
import com.zenkit.scanner.domain.LuminanceFrame
import com.zenkit.scanner.domain.ScanFormat
import com.zenkit.scanner.domain.ScanResult
import com.google.zxing.Result as ZxingResult

/**
 * 本地 ZXing 解码器：只依赖 com.google.zxing:core，不依赖 Google Play 服务或网络。
 * 同时覆盖二维码（QR / Aztec / Data Matrix）与常见一维条码（EAN / UPC / Code 128 等）。
 */
class ZxingDecoder {

    private val hints: Map<DecodeHintType, Any> = mapOf(
        DecodeHintType.TRY_HARDER to true,
        DecodeHintType.CHARACTER_SET to "UTF-8",
        DecodeHintType.POSSIBLE_FORMATS to listOf(
            BarcodeFormat.QR_CODE,
            BarcodeFormat.AZTEC,
            BarcodeFormat.DATA_MATRIX,
            BarcodeFormat.PDF_417,
            BarcodeFormat.CODE_128,
            BarcodeFormat.CODE_39,
            BarcodeFormat.CODE_93,
            BarcodeFormat.EAN_13,
            BarcodeFormat.EAN_8,
            BarcodeFormat.UPC_A,
            BarcodeFormat.UPC_E,
            BarcodeFormat.ITF,
            BarcodeFormat.CODABAR,
            BarcodeFormat.RSS_14,
        ),
    )

    /** 解码相机预览的亮度帧（通常已旋转到正向并按取景框裁切）。 */
    fun decode(frame: LuminanceFrame): ScanResult? {
        val source = PlanarYUVLuminanceSource(
            frame.data,
            frame.width,
            frame.height,
            0,
            0,
            frame.width,
            frame.height,
            false,
        )
        return decodeSource(source)
    }

    /** 解码相册图片的 ARGB 像素数组。 */
    fun decodeRgb(pixels: IntArray, width: Int, height: Int): ScanResult? {
        require(width > 0 && height > 0) { "图片尺寸必须为正数" }
        require(pixels.size == width * height) { "像素数量与尺寸不匹配" }
        return decodeSource(RGBLuminanceSource(width, height, pixels))
    }

    /**
     * 识别一张图片中的全部条码：先尝试多码识别（通用多码 + 多二维码），
     * 结果按「格式 + 内容」去重；多码模式无结果时回退到单码解码。
     */
    fun decodeAllRgb(pixels: IntArray, width: Int, height: Int): List<ScanResult> {
        require(width > 0 && height > 0) { "图片尺寸必须为正数" }
        require(pixels.size == width * height) { "像素数量与尺寸不匹配" }
        val source = RGBLuminanceSource(width, height, pixels)
        val binarizers = listOf(HybridBinarizer(source), GlobalHistogramBinarizer(source))
        for (binarizer in binarizers) {
            val bitmap = BinaryBitmap(binarizer)
            val collected = mutableListOf<ScanResult>()
            collectMulti(collected) {
                GenericMultipleBarcodeReader(MultiFormatReader().apply { setHints(hints) })
                    .decodeMultiple(bitmap, hints)
            }
            collectMulti(collected) { QRCodeMultiReader().decodeMultiple(bitmap, hints) }
            if (collected.isNotEmpty()) return collected
        }
        return listOfNotNull(decodeSource(source))
    }

    private fun collectMulti(target: MutableList<ScanResult>, decode: () -> Array<ZxingResult>?) {
        try {
            decode()?.forEach { decoded ->
                val text = decoded.text
                if (text.isNullOrBlank()) return@forEach
                val candidate = ScanResult(text, ScanFormat.fromZxing(decoded.barcodeFormat?.name))
                if (target.none { it.rawText == candidate.rawText && it.format == candidate.format }) {
                    target += candidate
                }
            }
        } catch (_: ReaderException) {
            // 当前策略没有识别到多码，继续尝试下一种
        }
    }

    private fun decodeSource(source: com.google.zxing.LuminanceSource): ScanResult? {
        // 混合二值化对光照均匀的屏幕码更稳，全局直方图作为低对比度场景兜底
        val binarizers = listOf(HybridBinarizer(source), GlobalHistogramBinarizer(source))
        for (binarizer in binarizers) {
            val reader = MultiFormatReader()
            reader.setHints(hints)
            try {
                val decoded = reader.decodeWithState(BinaryBitmap(binarizer))
                val text = decoded.text
                if (!text.isNullOrBlank()) {
                    return ScanResult(
                        rawText = text,
                        format = ScanFormat.fromZxing(decoded.barcodeFormat?.name),
                    )
                }
            } catch (_: ReaderException) {
                // 当前二值化策略未识别到有效码，继续尝试下一种
            } finally {
                reader.reset()
            }
        }
        return null
    }
}
