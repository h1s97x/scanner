package com.zenkit.scanner.domain

import java.nio.ByteBuffer
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class LuminanceFrameTest {

    private fun frame(width: Int, height: Int, values: IntArray): LuminanceFrame =
        LuminanceFrame(width, height, ByteArray(values.size) { values[it].toByte() })

    private fun LuminanceFrame.values(): List<Int> = data.map { it.toInt() and 0xFF }

    @Test
    fun clockwiseRotationsMapPixelsCorrectly() {
        // 2x3：1 2 3 / 4 5 6
        val source = frame(3, 2, intArrayOf(1, 2, 3, 4, 5, 6))

        val r90 = source.rotated(90)
        assertEquals(2, r90.width)
        assertEquals(3, r90.height)
        assertEquals(listOf(4, 1, 5, 2, 6, 3), r90.values())

        val r180 = source.rotated(180)
        assertEquals(3, r180.width)
        assertEquals(2, r180.height)
        assertEquals(listOf(6, 5, 4, 3, 2, 1), r180.values())

        val r270 = source.rotated(270)
        assertEquals(2, r270.width)
        assertEquals(3, r270.height)
        assertEquals(listOf(3, 6, 2, 5, 1, 4), r270.values())

        assertEquals(listOf(3, 6, 2, 5, 1, 4), source.rotated(-90).values())
        assertEquals(listOf(1, 2, 3, 4, 5, 6), source.rotated(360).values())
        assertTrue(source.rotated(0) === source)
    }

    @Test
    fun rotationRejectsNonRightAngles() {
        val source = frame(2, 2, intArrayOf(1, 2, 3, 4))
        assertFailsWith<IllegalArgumentException> { source.rotated(45) }
    }

    @Test
    fun centerSquareCropsFromMiddleAndKeepsDataConsistent() {
        // 6x4，值 = y * 10 + x
        val values = IntArray(24) { index -> (index / 6) * 10 + index % 6 }
        val source = frame(6, 4, values)

        val half = source.centerSquare(0.5f)
        assertEquals(2, half.width)
        assertEquals(2, half.height)
        // 居中取 x=2..3, y=1..2
        assertEquals(listOf(12, 13, 22, 23), half.values())

        val full = source.centerSquare(1f)
        assertEquals(4, full.width)
        assertEquals(4, full.height)
        assertEquals(listOf(1, 2, 3, 4, 11, 12, 13, 14, 21, 22, 23, 24, 31, 32, 33, 34), full.values())
        val square = frame(3, 3, IntArray(9) { it })
        assertTrue(square.centerSquare(1f) === square)
        assertFailsWith<IllegalArgumentException> { source.centerCrop(0f) }
        assertFailsWith<IllegalArgumentException> { source.centerCrop(1.1f) }
    }

    @Test
    fun centerCropKeepsRequestedAspect() {
        val values = IntArray(24) { index -> index }
        val source = frame(6, 4, values)
        val cropped = source.centerCrop(0.5f)
        assertEquals(3, cropped.width)
        assertEquals(2, cropped.height)
        // x=1..3, y=1..2
        assertEquals(listOf(7, 8, 9, 13, 14, 15), cropped.values())
    }

    @Test
    fun copiesYPlaneWithRowAndPixelStride() {
        // 2x2 有效像素，rowStride=6（每行尾部 2 字节填充），pixelStride=2
        val buffer = ByteBuffer.wrap(
            byteArrayOf(10, 0, 20, 0, 99, 99, 30, 0, 40, 0, 99, 99),
        )
        val plane = LuminanceFrame.fromPlane(buffer, width = 2, height = 2, rowStride = 6, pixelStride = 2)
        assertEquals(2, plane.width)
        assertEquals(2, plane.height)
        assertContentEquals(byteArrayOf(10, 20, 30, 40), plane.data)
    }

    @Test
    fun validatesFrameDimensions() {
        assertFailsWith<IllegalArgumentException> { LuminanceFrame(0, 2, ByteArray(0)) }
        assertFailsWith<IllegalArgumentException> { LuminanceFrame(2, 2, ByteArray(3)) }
    }

    @Test
    fun fromPlaneFillsZerosPastBufferLimitAndRejectsInvalidStrides() {
        val full = ByteBuffer.wrap(byteArrayOf(7, 8, 9, 10, 11, 12))
        val plane = LuminanceFrame.fromPlane(full, width = 3, height = 2, rowStride = 3, pixelStride = 1)
        assertContentEquals(byteArrayOf(7, 8, 9, 10, 11, 12), plane.data)

        val short = ByteBuffer.wrap(byteArrayOf(1, 2, 3, 4))
        val partial = LuminanceFrame.fromPlane(short, width = 3, height = 2, rowStride = 3, pixelStride = 1)
        assertContentEquals(byteArrayOf(1, 2, 3, 4, 0, 0), partial.data)

        assertFailsWith<IllegalArgumentException> {
            LuminanceFrame.fromPlane(short, width = 2, height = 2, rowStride = 0, pixelStride = 1)
        }
        assertFailsWith<IllegalArgumentException> {
            LuminanceFrame.fromPlane(short, width = 2, height = 2, rowStride = 2, pixelStride = 0)
        }
        assertFailsWith<IllegalArgumentException> {
            LuminanceFrame.fromPlane(short, width = 0, height = 2, rowStride = 2, pixelStride = 1)
        }
    }

    @Test
    fun centerSquareAndCropSupportTinyFractionsAndRejectInvalidOnes() {
        val source = frame(5, 3, IntArray(15) { it })
        val tiny = source.centerSquare(0.01f)
        assertEquals(1, tiny.width)
        assertEquals(1, tiny.height)
        // 居中 1x1：left=(5-1)/2=2, top=(3-1)/2=1 -> 1*5+2=7
        assertEquals(listOf(7), tiny.values())

        val tinyCrop = source.centerCrop(0.01f)
        assertEquals(1, tinyCrop.width)
        assertEquals(1, tinyCrop.height)

        assertFailsWith<IllegalArgumentException> { source.centerSquare(0f) }
        assertFailsWith<IllegalArgumentException> { source.centerSquare(1.01f) }
        assertFailsWith<IllegalArgumentException> { source.centerCrop(Float.NaN) }
    }
}
