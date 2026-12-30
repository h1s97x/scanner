package com.zenkit.scanner.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

class ScanBatchTest {
    @Test
    fun addAppendsNewResultsInScanOrder() {
        val first = ScanResult("first", ScanFormat.QR_CODE)
        val second = ScanResult("second", ScanFormat.CODE_128)

        val afterFirst = ScanBatch.add(emptyList(), first)
        val afterSecond = ScanBatch.add(afterFirst, second)

        assertEquals(listOf(first, second), afterSecond)
    }

    @Test
    fun addIgnoresDuplicateContentAndFormat() {
        val first = ScanResult("same", ScanFormat.QR_CODE)
        val current = listOf(first, ScanResult("other", ScanFormat.CODE_128))

        val result = ScanBatch.add(current, ScanResult("same", ScanFormat.QR_CODE))

        assertSame(current, result)
    }

    @Test
    fun sameContentWithDifferentFormatIsKeptSeparately() {
        val qr = ScanResult("same", ScanFormat.QR_CODE)
        val code128 = ScanResult("same", ScanFormat.CODE_128)

        assertEquals(listOf(qr, code128), ScanBatch.add(listOf(qr), code128))
    }

    @Test
    fun addCapsItemsToLimitAndDropsOldest() {
        val existing = (0 until ScanBatch.MAX_ITEMS).map { ScanResult("item-$it", ScanFormat.QR_CODE) }
        val newest = ScanResult("newest", ScanFormat.QR_CODE)

        val result = ScanBatch.add(existing, newest)

        assertEquals(ScanBatch.MAX_ITEMS, result.size)
        assertEquals(ScanResult("item-1", ScanFormat.QR_CODE), result.first())
        assertEquals(newest, result.last())
    }
}
