package com.zenkit.scanner.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DocumentEnhancerTest {

    private fun argb(r: Int, g: Int, b: Int): Int = (0xFF shl 24) or (r shl 16) or (g shl 8) or b

    @Test
    fun originalReturnsUnaffectedCopy() {
        val pixels = intArrayOf(argb(10, 20, 30), argb(200, 100, 50))
        val output = DocumentEnhancer.apply(pixels, 2, 1, DocumentEnhancement.ORIGINAL)
        assertTrue(pixels.contentEquals(output))
        assertTrue(pixels !== output)
    }

    @Test
    fun grayscalePreservesLuminanceInAllChannels() {
        val red = argb(255, 0, 0)
        val output = DocumentEnhancer.apply(intArrayOf(red), 1, 1, DocumentEnhancement.GRAYSCALE)
        val expectedLuma = (255 * 299 + 500) / 1000
        assertEquals(argb(expectedLuma, expectedLuma, expectedLuma), output[0])
    }

    @Test
    fun blackWhiteSeparatesDarkAndBrightRegions() {
        val dark = argb(30, 30, 30)
        val bright = argb(220, 220, 220)
        val pixels = IntArray(16) { index -> if (index < 8) dark else bright }
        val output = DocumentEnhancer.apply(pixels, 4, 4, DocumentEnhancement.BLACK_WHITE)
        for (i in 0 until 8) assertEquals(0xFF000000.toInt(), output[i])
        for (i in 8 until 16) assertEquals(0xFFFFFFFF.toInt(), output[i])
    }

    @Test
    fun blackWhiteHandlesUniformImageWithoutCrashing() {
        val white = IntArray(9) { 0xFFFFFFFF.toInt() }
        val output = DocumentEnhancer.apply(white, 3, 3, DocumentEnhancement.BLACK_WHITE)
        assertEquals(9, output.size)
        assertTrue(output.all { it == 0xFFFFFFFF.toInt() || it == 0xFF000000.toInt() })
    }

    @Test
    fun enhancementEnumFallsBackToOriginalForUnknownKey() {
        assertEquals(DocumentEnhancement.ORIGINAL, DocumentEnhancement.fromKey(null))
        assertEquals(DocumentEnhancement.ORIGINAL, DocumentEnhancement.fromKey("unknown"))
        assertEquals(DocumentEnhancement.GRAYSCALE, DocumentEnhancement.fromKey("gray"))
        assertEquals(DocumentEnhancement.BLACK_WHITE, DocumentEnhancement.fromKey("bw"))
    }
}
