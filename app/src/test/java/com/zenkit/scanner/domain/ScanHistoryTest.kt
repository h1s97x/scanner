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

    @Test
    fun decodeFallsBackToUnknownFormatAndDropsEmptyPayloads() {
        val encoded = ScanHistory.encode(listOf(ScanResult("payload", ScanFormat.EAN_13)))
        val unknownFormat = encoded.replace("EAN_13", "MAXICODE")
        val emptyPayload = "QR_CODE:" + java.util.Base64.getEncoder().encodeToString(ByteArray(0))
        assertEquals(
            listOf(ScanResult("payload", ScanFormat.UNKNOWN)),
            ScanHistory.decode("$unknownFormat\n$emptyPayload"),
        )
    }

    @Test
    fun inMemoryHistoryStoreCapsInitialAndSavedItems() {
        val initial = (0 until ScanHistory.MAX_ITEMS + 10).map { ScanResult("init-$it", ScanFormat.QR_CODE) }
        val store = InMemoryScanHistoryStore(initial)
        assertEquals(ScanHistory.MAX_ITEMS, store.load().size)
        assertEquals("init-0", store.load().first().rawText)

        val saved = (0 until ScanHistory.MAX_ITEMS + 20).map { ScanResult("save-$it", ScanFormat.CODE_128) }
        store.save(saved)
        assertEquals(ScanHistory.MAX_ITEMS, store.load().size)
        assertEquals("save-0", store.load().first().rawText)
        assertEquals("save-${ScanHistory.MAX_ITEMS - 1}", store.load().last().rawText)
    }
}
