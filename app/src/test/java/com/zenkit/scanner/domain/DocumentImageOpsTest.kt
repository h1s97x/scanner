package com.zenkit.scanner.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DocumentImageOpsTest {

    @Test
    fun fullQuadOutputMatchesSourceAspectWhenWithinLimit() {
        val (w, h) = DocumentImageOps.perspectiveOutputSize(DocumentQuad.full(), 1000, 500, 2000)
        assertEquals(1000 to 500, w to h)
    }

    @Test
    fun perspectiveOutputScalesLongestSideToLimit() {
        val (w, h) = DocumentImageOps.perspectiveOutputSize(DocumentQuad.full(), 4000, 2000, 1000)
        assertEquals(1000, w)
        assertEquals(500, h)
    }

    @Test
    fun perspectiveOutputUsesQuadEdgeLengths() {
        // 源图 1000x1000，取中间 (0.25,0.25)-(0.75,0.75) 矩形：宽 500、高 500
        val quad = DocumentQuad(
            topLeft = DocumentPoint(0.25f, 0.25f),
            topRight = DocumentPoint(0.75f, 0.25f),
            bottomRight = DocumentPoint(0.75f, 0.75f),
            bottomLeft = DocumentPoint(0.25f, 0.75f),
        )
        val (w, h) = DocumentImageOps.perspectiveOutputSize(quad, 1000, 1000, 2000)
        assertEquals(500, w)
        assertEquals(500, h)
    }

    @Test
    fun perspectiveOutputRejectsNonPositiveInput() {
        assertEquals(1 to 1, DocumentImageOps.perspectiveOutputSize(DocumentQuad.full(), 0, 100, 100))
        assertEquals(1 to 1, DocumentImageOps.perspectiveOutputSize(DocumentQuad.full(), 100, 100, 0))
    }

    @Test
    fun rotateClockwiseOnceSwapsDimensionsAndMovesPixels() {
        // 2 宽 3 高：
        // 1 2
        // 3 4
        // 5 6
        val pixels = intArrayOf(1, 2, 3, 4, 5, 6)
        val rotated = DocumentImageOps.rotateClockwise(pixels, 2, 3, 1)
        assertEquals(3, rotated.width)
        assertEquals(2, rotated.height)
        // 顺时针 90° 后：
        // 5 3 1
        // 6 4 2
        assertEquals(listOf(5, 3, 1, 6, 4, 2), rotated.pixels.toList())
    }

    @Test
    fun rotateTwiceFlipsBothAxes() {
        val pixels = intArrayOf(1, 2, 3, 4, 5, 6)
        val rotated = DocumentImageOps.rotateClockwise(pixels, 2, 3, 2)
        assertEquals(2, rotated.width)
        assertEquals(3, rotated.height)
        assertEquals(listOf(6, 5, 4, 3, 2, 1), rotated.pixels.toList())
    }

    @Test
    fun rotateThreeTimesIsCounterClockwiseOnce() {
        val pixels = intArrayOf(1, 2, 3, 4, 5, 6)
        val rotated = DocumentImageOps.rotateClockwise(pixels, 2, 3, 3)
        assertEquals(3, rotated.width)
        assertEquals(2, rotated.height)
        // 逆时针 90°：2 4 6 / 1 3 5
        assertEquals(listOf(2, 4, 6, 1, 3, 5), rotated.pixels.toList())
    }

    @Test
    fun rotateByNegativeOneEqualsThreeTurns() {
        val pixels = intArrayOf(1, 2, 3, 4, 5, 6)
        val negative = DocumentImageOps.rotateClockwise(pixels, 2, 3, -1)
        val three = DocumentImageOps.rotateClockwise(pixels, 2, 3, 3)
        assertEquals(three.pixels.toList(), negative.pixels.toList())
        assertEquals(three.width to three.height, negative.width to negative.height)
    }

    @Test
    fun rotateZeroOrFourTurnsKeepsCopy() {
        val pixels = intArrayOf(1, 2, 3, 4)
        val zero = DocumentImageOps.rotateClockwise(pixels, 2, 2, 0)
        val four = DocumentImageOps.rotateClockwise(pixels, 2, 2, 4)
        assertEquals(listOf(1, 2, 3, 4), zero.pixels.toList())
        assertEquals(listOf(1, 2, 3, 4), four.pixels.toList())
        assertTrue(zero.pixels !== pixels)
    }

    @Test
    fun rotateBlankInputReturnsEmptyBuffer() {
        val rotated = DocumentImageOps.rotateClockwise(intArrayOf(), 0, 5, 1)
        assertEquals(0, rotated.width)
        assertEquals(0, rotated.height)
        assertTrue(rotated.pixels.isEmpty())
    }
}
