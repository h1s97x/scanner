package com.zenkit.scanner.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ScanHistoryTest {

    @Test
    fun encodeDecodeRoundTripsUnicodeAndSpecialChars() {
        val items = listOf(
            ScanResult("https://example.com/a?x=1&y=2", ScanFormat.QR_CODE),
            ScanResult("第一行\n第二行:带冒号|管道", ScanFormat.CODE_128),
            ScanResult("plain", ScanFormat.UNKNOWN),
        )
        val encoded = ScanHistory.encode(items)
        assertEquals(items, ScanHistory.decode(encoded))
    }

    @Test
    fun decodeSkipsMalformedLinesAndHandlesBlank() {
        assertTrue(ScanHistory.decode("").isEmpty())
        assertTrue(ScanHistory.decode("   ").isEmpty())
        val valid = ScanHistory.encode(listOf(ScanResult("ok", ScanFormat.QR_CODE)))
        val decoded = ScanHistory.decode("broken-line\n:emptyformat\nQR_CODE:%%%\n$valid")
        assertEquals(listOf(ScanResult("ok", ScanFormat.QR_CODE)), decoded)
    }

    @Test
    fun prependDeduplicatesMovesToFrontAndCapsLimit() {
        val first = ScanResult("same", ScanFormat.QR_CODE)
        val second = ScanResult("same", ScanFormat.CODE_128)
        var list = listOf(first, second)
        list = ScanHistory.prepend(list, first)
        assertEquals(listOf(first, second), list)

        var capped = emptyList<ScanResult>()
        repeat(ScanHistory.MAX_ITEMS + 5) { index ->
            capped = ScanHistory.prepend(capped, ScanResult("item-$index", ScanFormat.QR_CODE))
        }
        assertEquals(ScanHistory.MAX_ITEMS, capped.size)
        assertEquals("item-${ScanHistory.MAX_ITEMS + 4}", capped.first().rawText)
    }
}
