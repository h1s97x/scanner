package com.zenkit.scanner.data

import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatWriter
import com.google.zxing.common.BitMatrix
import com.zenkit.scanner.domain.LuminanceFrame
import com.zenkit.scanner.domain.ScanContentType
import com.zenkit.scanner.domain.ScanFormat
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ZxingDecoderTest {

    private val decoder = ZxingDecoder()

    private fun BitMatrix.toLuminanceFrame(scale: Int = 2, quiet: Int = 8): LuminanceFrame {
        val width = (this.width + quiet * 2) * scale
        val height = (this.height + quiet * 2) * scale
        val data = ByteArray(width * height) { 0xFF.toByte() }
        for (y in 0 until this.height) {
            for (x in 0 until this.width) {
                if (get(x, y)) {
                    for (dy in 0 until scale) {
                        for (dx in 0 until scale) {
                            data[((y + quiet) * scale + dy) * width + (x + quiet) * scale + dx] = 0
                        }
                    }
                }
            }
        }
        return LuminanceFrame(width, height, data)
    }

    private fun BitMatrix.toArgbPixels(quiet: Int = 8): Triple<IntArray, Int, Int> {
        val width = this.width + quiet * 2
        val height = this.height + quiet * 2
        val pixels = IntArray(width * height) { -1 }
        for (y in 0 until this.height) {
            for (x in 0 until this.width) {
                if (get(x, y)) pixels[(y + quiet) * width + (x + quiet)] = 0xFF000000.toInt()
            }
        }
        return Triple(pixels, width, height)
    }

    private fun encode(
        content: String,
        format: BarcodeFormat,
        width: Int = 320,
        height: Int = 320,
    ): BitMatrix = MultiFormatWriter().encode(
        content,
        format,
        width,
        height,
        mapOf(
            EncodeHintType.MARGIN to 4,
            EncodeHintType.CHARACTER_SET to "UTF-8",
        ),
    )

    @Test
    fun decodesQrCodeWithUnicodePayload() {
        val text = "https://example.com/扫一扫?from=zenkit"
        val frame = encode(text, BarcodeFormat.QR_CODE).toLuminanceFrame(scale = 2, quiet = 4)

        val result = decoder.decode(frame)

        assertNotNull(result)
        assertEquals(text, result.rawText)
        assertEquals(ScanFormat.QR_CODE, result.format)
        assertEquals(ScanContentType.WEB_LINK, result.contentType)
        assertTrue(result.canOpenLink)
    }

    @Test
    fun decodesQrCodeFromArgbPixelsAndRotatedFrame() {
        val matrix = encode("ZENKIT-SCANNER-2026", BarcodeFormat.QR_CODE)
        val (pixels, width, height) = matrix.toArgbPixels(quiet = 4)

        val fromRgb = decoder.decodeRgb(pixels, width, height)
        assertNotNull(fromRgb)
        assertEquals("ZENKIT-SCANNER-2026", fromRgb.rawText)
        assertEquals(ScanFormat.QR_CODE, fromRgb.format)

        val frame = matrix.toLuminanceFrame(scale = 2, quiet = 4)
        val rotated = decoder.decode(frame.rotated(90))
        assertNotNull(rotated)
        assertEquals("ZENKIT-SCANNER-2026", rotated.rawText)
    }

    @Test
    fun decodesCode128Barcode() {
        val matrix = encode("6901234567892", BarcodeFormat.CODE_128, width = 420, height = 160)
        val frame = matrix.toLuminanceFrame(scale = 2, quiet = 10)

        val result = decoder.decode(frame)

        assertNotNull(result)
        assertEquals("6901234567892", result.rawText)
        assertEquals(ScanFormat.CODE_128, result.format)
        assertEquals(ScanFormat.CODE_128.kindLabel, "条形码")
    }

    @Test
    fun returnsNullForBlankOrUnexpectedInput() {
        assertNull(decoder.decode(LuminanceFrame(32, 32, ByteArray(32 * 32) { 0xFF.toByte() })))
        assertNull(decoder.decodeRgb(IntArray(16 * 16), 16, 16))
        assertNull(decoder.decodeRgb(IntArray(16 * 16) { 0xFF000000.toInt() }, 16, 16))
        assertTrue(decoder.decodeAllRgb(IntArray(16 * 16) { -1 }, 16, 16).isEmpty())
    }

    @Test
    fun decodesMultipleQrCodesFromSingleImage() {
        val size = 260
        val gap = 24
        val contents = listOf("FIRST-CODE", "SECOND-CODE")
        val matrices = contents.map { encode(it, BarcodeFormat.QR_CODE, width = size, height = size) }
        val width = size * matrices.size + gap * (matrices.size + 1)
        val height = size + gap * 2
        val pixels = IntArray(width * height) { -1 }
        matrices.forEachIndexed { index, matrix ->
            val offsetX = gap + index * (size + gap)
            for (y in 0 until matrix.height) {
                for (x in 0 until matrix.width) {
                    if (matrix.get(x, y)) pixels[(y + gap) * width + offsetX + x] = 0xFF000000.toInt()
                }
            }
        }

        val results = decoder.decodeAllRgb(pixels, width, height)
        assertEquals(contents.toSet(), results.map { it.rawText }.toSet())
        assertTrue(results.all { it.format == ScanFormat.QR_CODE })
        assertTrue(decoder.decodeAllRgb(pixels, width, height, setOf(ScanFormat.EAN_13)).isEmpty())
        assertEquals(
            contents.toSet(),
            decoder.decodeAllRgb(pixels, width, height, setOf(ScanFormat.QR_CODE)).map { it.rawText }.toSet(),
        )

        // 单码图片也走多码入口时返回唯一结果
        val (singlePixels, singleWidth, singleHeight) =
            encode("ONLY-ONE", BarcodeFormat.QR_CODE).toArgbPixels(quiet = 4)
        assertEquals(
            listOf("ONLY-ONE"),
            decoder.decodeAllRgb(singlePixels, singleWidth, singleHeight).map { it.rawText },
        )
        assertTrue(decoder.decodeAllRgb(singlePixels, singleWidth, singleHeight, setOf(ScanFormat.CODE_128)).isEmpty())
    }

    @Test
    fun formatSelectionRestrictsDecodedFormatsForCameraAndAlbum() {
        val qrText = "QR-FILTER-2026"
        val qrFrame = encode(qrText, BarcodeFormat.QR_CODE).toLuminanceFrame(scale = 2, quiet = 4)
        assertNull(decoder.decode(qrFrame, setOf(ScanFormat.EAN_13)))
        assertEquals(ScanFormat.QR_CODE, decoder.decode(qrFrame, setOf(ScanFormat.QR_CODE))?.format)

        val barText = "6901234567892"
        val barFrame = encode(barText, BarcodeFormat.CODE_128, width = 420, height = 160)
            .toLuminanceFrame(scale = 2, quiet = 10)
        assertNull(decoder.decode(barFrame, setOf(ScanFormat.QR_CODE)))
        assertEquals(ScanFormat.CODE_128, decoder.decode(barFrame, setOf(ScanFormat.CODE_128))?.format)

        val (pixels, width, height) = encode(qrText, BarcodeFormat.QR_CODE).toArgbPixels(quiet = 4)
        assertNull(decoder.decodeRgb(pixels, width, height, setOf(ScanFormat.CODE_128)))
        assertEquals(ScanFormat.QR_CODE, decoder.decodeRgb(pixels, width, height, setOf(ScanFormat.QR_CODE))?.format)

        // 空选择自动回退为全部码制，不会出现无法识别任何码的情况
        assertEquals(ScanFormat.QR_CODE, decoder.decode(qrFrame, emptySet())?.format)
    }

    @Test
    fun validatesRgbDimensionsAndBufferSize() {
        assertFailsWith<IllegalArgumentException> { decoder.decodeRgb(IntArray(4), width = 0, height = 2) }
        assertFailsWith<IllegalArgumentException> { decoder.decodeRgb(IntArray(4), width = 2, height = -1) }
        assertFailsWith<IllegalArgumentException> { decoder.decodeRgb(IntArray(3), width = 2, height = 2) }
        assertFailsWith<IllegalArgumentException> { decoder.decodeAllRgb(IntArray(5), width = 2, height = 2) }
        assertFailsWith<IllegalArgumentException> { decoder.decodeAllRgb(IntArray(4), width = 2, height = 0) }
    }
}
