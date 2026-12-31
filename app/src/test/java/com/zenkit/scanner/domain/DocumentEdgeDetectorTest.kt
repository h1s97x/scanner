package com.zenkit.scanner.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class DocumentEdgeDetectorTest {

    @Test
    fun detectsBrightPageOnDarkBackground() {
        val width = 100
        val height = 100
        val dark = 0xFF202020.toInt()
        val bright = 0xFFF0F0F0.toInt()
        val pixels = IntArray(width * height) { index ->
            val x = index % width
            val y = index / width
            if (x in 20..79 && y in 10..89) bright else dark
        }
        val quad = DocumentEdgeDetector.detect(pixels, width, height)
        assertNotNull(quad)
        assertEquals(0.20f, quad.topLeft.x, 0.02f)
        assertEquals(0.10f, quad.topLeft.y, 0.02f)
        assertEquals(0.80f, quad.topRight.x, 0.02f)
        assertEquals(0.10f, quad.topRight.y, 0.02f)
        assertEquals(0.80f, quad.bottomRight.x, 0.02f)
        assertEquals(0.90f, quad.bottomRight.y, 0.02f)
        assertEquals(0.20f, quad.bottomLeft.x, 0.02f)
        assertEquals(0.90f, quad.bottomLeft.y, 0.02f)
    }

    @Test
    fun uniformImageReturnsNull() {
        val white = IntArray(40 * 40) { 0xFFFFFFFF.toInt() }
        assertNull(DocumentEdgeDetector.detect(white, 40, 40))
        val black = IntArray(40 * 40) { 0xFF000000.toInt() }
        assertNull(DocumentEdgeDetector.detect(black, 40, 40))
        val gray = IntArray(40 * 40) { 0xFF808080.toInt() }
        assertNull(DocumentEdgeDetector.detect(gray, 40, 40))
    }

    @Test
    fun tinyOrInvalidInputsReturnNull() {
        assertNull(DocumentEdgeDetector.detect(IntArray(16), 4, 4))
        assertNull(DocumentEdgeDetector.detect(IntArray(10), 10, 10))
    }

    @Test
    fun fullBrightFrameWithoutContrastReturnsNull() {
        val width = 40
        val height = 40
        // 几乎铺满的白色页面 + 极暗边角：边框几乎全亮，判定无对比不裁边
        val pixels = IntArray(width * height) { 0xFFFFFFFF.toInt() }
        for (y in 0 until height) {
            for (x in 0 until width) {
                if (x == 0 && y == 0) pixels[y * width + x] = 0xFF101010.toInt()
            }
        }
        assertNull(DocumentEdgeDetector.detect(pixels, width, height))
    }
}
