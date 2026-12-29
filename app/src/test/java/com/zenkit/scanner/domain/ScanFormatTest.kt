package com.zenkit.scanner.domain

import kotlin.test.Test
import kotlin.test.assertEquals

class ScanFormatTest {

    @Test
    fun mapsZxingNamesToSupportedFormats() {
        assertEquals(ScanFormat.QR_CODE, ScanFormat.fromZxing("QR_CODE"))
        assertEquals(ScanFormat.EAN_13, ScanFormat.fromZxing("EAN_13"))
        assertEquals(ScanFormat.CODE_128, ScanFormat.fromZxing("CODE_128"))
        assertEquals(ScanFormat.PDF_417, ScanFormat.fromZxing("PDF_417"))
        assertEquals(ScanFormat.DATA_MATRIX, ScanFormat.fromZxing("DATA_MATRIX"))
    }

    @Test
    fun unknownOrMissingNamesFallBackSafely() {
        assertEquals(ScanFormat.UNKNOWN, ScanFormat.fromZxing(null))
        assertEquals(ScanFormat.UNKNOWN, ScanFormat.fromZxing(""))
        assertEquals(ScanFormat.UNKNOWN, ScanFormat.fromZxing("MAXICODE"))
        assertEquals("未知格式", ScanFormat.UNKNOWN.displayName)
    }

    @Test
    fun labelsAreChineseKindLabels() {
        assertEquals("二维码", ScanFormat.QR_CODE.kindLabel)
        assertEquals("条形码", ScanFormat.EAN_13.kindLabel)
        assertEquals("二维码", ScanFormat.AZTEC.kindLabel)
        assertEquals("Data Matrix", ScanFormat.DATA_MATRIX.displayName)
    }

    @Test
    fun everySupportedFormatRoundTripsAndHasUniqueDisplayName() {
        val supported = ScanFormat.entries.filter { it != ScanFormat.UNKNOWN }
        assertEquals(supported.size, supported.map { it.displayName }.distinct().size)
        supported.forEach { format ->
            assertEquals(format, ScanFormat.fromZxing(format.name))
        }
    }
}
