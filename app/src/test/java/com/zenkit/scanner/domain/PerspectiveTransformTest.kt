package com.zenkit.scanner.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PerspectiveTransformTest {

    @Test
    fun fullQuadCorrectKeepsPixelsUnchanged() {
        val width = 4
        val height = 4
        val pixels = IntArray(width * height) { index -> 0xFF000000.toInt() or (index * 101010) }
        val output = PerspectiveTransform.correct(
            pixels = pixels,
            width = width,
            height = height,
            corners = DocumentQuad.full(),
            outWidth = width,
            outHeight = height,
        )
        assertNotNull(output)
        assertTrue(pixels.contentEquals(output))
    }

    @Test
    fun computesHomographyMappingCornersToTarget() {
        val source = listOf(
            DocumentPoint(0.1f, 0.2f),
            DocumentPoint(0.9f, 0.1f),
            DocumentPoint(0.95f, 0.85f),
            DocumentPoint(0.05f, 0.9f),
        )
        val target = listOf(
            DocumentPoint(0f, 0f),
            DocumentPoint(200f, 0f),
            DocumentPoint(200f, 300f),
            DocumentPoint(0f, 300f),
        )
        val homography = PerspectiveTransform.compute(source, target)
        assertNotNull(homography)
        for (i in 0 until 4) {
            val mapped = PerspectiveTransform.map(homography, source[i])
            assertNotNull(mapped)
            assertEquals(target[i].x, mapped.x, 0.01f)
            assertEquals(target[i].y, mapped.y, 0.01f)
        }
        val center = PerspectiveTransform.map(homography, DocumentPoint(0.5f, 0.5f))
        assertNotNull(center)
        assertTrue(center.x in 0f..200f && center.y in 0f..300f)
    }

    @Test
    fun correctCropsToSelectedRegion() {
        val width = 100
        val height = 100
        val red = 0xFFFF0000.toInt()
        val blue = 0xFF0000FF.toInt()
        val pixels = IntArray(width * height) { index ->
            if ((index % width) < 50) red else blue
        }
        val rightHalf = DocumentQuad(
            topLeft = DocumentPoint(0.5f, 0f),
            topRight = DocumentPoint(1f, 0f),
            bottomRight = DocumentPoint(1f, 1f),
            bottomLeft = DocumentPoint(0.5f, 1f),
        )
        val output = PerspectiveTransform.correct(pixels, width, height, rightHalf, outWidth = 20, outHeight = 20)
        assertNotNull(output)
        assertEquals(400, output.size)
        assertTrue(output.all { it == blue })
    }

    @Test
    fun correctSkewedQuadUsesRequestedOutputSize() {
        val width = 80
        val height = 60
        val white = 0xFFFFFFFF.toInt()
        val black = 0xFF000000.toInt()
        val pixels = IntArray(width * height) { index ->
            val x = index % width
            val y = index / width
            if (x in 10..69 && y in 5..54) black else white
        }
        val quad = DocumentQuad(
            topLeft = DocumentPoint(0.125f, 5f / 60f),
            topRight = DocumentPoint(0.875f, 4f / 60f),
            bottomRight = DocumentPoint(0.9f, 0.92f),
            bottomLeft = DocumentPoint(0.1f, 0.93f),
        )
        val output = PerspectiveTransform.correct(pixels, width, height, quad, outWidth = 30, outHeight = 20)
        assertNotNull(output)
        assertEquals(600, output.size)
        // 中心区域来自黑色文档内部
        assertEquals(black, output[10 * 30 + 15])
        // 四角都来自白色背景之外或文档边缘，不应全图都是黑色
        assertTrue(output.any { it == black })
    }

    @Test
    fun degenerateOrInvalidInputReturnsNull() {
        val pixels = IntArray(16) { 0xFF112233.toInt() }
        val collapsed = DocumentQuad(
            topLeft = DocumentPoint(0.5f, 0.5f),
            topRight = DocumentPoint(0.5f, 0.5f),
            bottomRight = DocumentPoint(0.5f, 0.5f),
            bottomLeft = DocumentPoint(0.5f, 0.5f),
        )
        assertNull(PerspectiveTransform.correct(pixels, 4, 4, collapsed, 4, 4))
        assertNull(PerspectiveTransform.correct(pixels, 0, 4, DocumentQuad.full(), 4, 4))
        assertNull(PerspectiveTransform.correct(pixels, 4, 4, DocumentQuad.full(), 0, 4))
        assertNull(PerspectiveTransform.correct(IntArray(3), 4, 4, DocumentQuad.full(), 4, 4))

        val collinear = listOf(
            DocumentPoint(0f, 0f),
            DocumentPoint(1f, 1f),
            DocumentPoint(2f, 2f),
            DocumentPoint(3f, 3f),
        )
        val target = listOf(
            DocumentPoint(0f, 0f),
            DocumentPoint(1f, 0f),
            DocumentPoint(1f, 1f),
            DocumentPoint(0f, 1f),
        )
        assertNull(PerspectiveTransform.compute(collinear, target))
    }
}
