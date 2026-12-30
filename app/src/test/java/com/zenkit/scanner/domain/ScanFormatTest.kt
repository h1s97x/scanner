package com.zenkit.scanner.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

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

    @Test
    fun selectionHelpersNormalizeAndRoundTripNames() {
        val qrOnly = setOf(ScanFormat.QR_CODE)
        assertEquals(qrOnly, ScanFormat.normalizeSelection(qrOnly))
        assertEquals(ScanFormat.defaultSelection, ScanFormat.normalizeSelection(emptySet()))
        assertEquals(
            ScanFormat.defaultSelection,
            ScanFormat.normalizeSelection(setOf(ScanFormat.UNKNOWN)),
        )

        val mixed = setOf(ScanFormat.EAN_13, ScanFormat.UNKNOWN, ScanFormat.QR_CODE)
        val normalized = ScanFormat.normalizeSelection(mixed)
        assertEquals(listOf(ScanFormat.QR_CODE, ScanFormat.EAN_13), normalized.toList())
        assertEquals("QR_CODE", normalized.first().name)

        val encoded = ScanFormat.encodeSelection(mixed)
        assertEquals(setOf("QR_CODE", "EAN_13"), encoded)
        assertEquals(normalized, ScanFormat.decodeSelection(encoded))
        assertEquals(ScanFormat.defaultSelection, ScanFormat.decodeSelection(null))
        assertEquals(ScanFormat.defaultSelection, ScanFormat.decodeSelection(emptySet()))
        assertEquals(ScanFormat.defaultSelection, ScanFormat.decodeSelection(setOf("NOT_A_FORMAT")))
        assertTrue(ScanFormat.supported.none { it == ScanFormat.UNKNOWN })
        assertEquals(14, ScanFormat.supported.size)
    }
}
