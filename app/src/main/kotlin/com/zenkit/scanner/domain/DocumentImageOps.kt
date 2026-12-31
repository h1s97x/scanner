package com.zenkit.scanner.domain

import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt

/** 旋转后的 ARGB 像素与尺寸。 */
class PixelBuffer(val pixels: IntArray, val width: Int, val height: Int)

/** 文档图像的纯像素运算：透视输出尺寸推导与 90° 旋转（JVM 单测覆盖）。 */
object DocumentImageOps {

    /**
     * 按四角在源图中的实际边长推导透视校正后的输出尺寸：
     * 宽取上下边均值、高取左右边均值，再按比例缩放使最长边不超过 [maxSide]，最小为 1。
     */
    fun perspectiveOutputSize(
        quad: DocumentQuad,
        sourceWidth: Int,
        sourceHeight: Int,
        maxSide: Int,
    ): Pair<Int, Int> {
        if (sourceWidth <= 0 || sourceHeight <= 0 || maxSide <= 0) return 1 to 1
        val c = quad.corners().map { DocumentPoint(it.x * sourceWidth, it.y * sourceHeight) }
        val top = distance(c[0], c[1])
        val bottom = distance(c[3], c[2])
        val left = distance(c[0], c[3])
        val right = distance(c[1], c[2])
        val rawWidth = (top + bottom) / 2f
        val rawHeight = (left + right) / 2f
        val longest = max(rawWidth, rawHeight).coerceAtLeast(1f)
        val scale = if (longest > maxSide) maxSide / longest else 1f
        val outWidth = (rawWidth * scale).roundToInt().coerceAtLeast(1)
        val outHeight = (rawHeight * scale).roundToInt().coerceAtLeast(1)
        return outWidth to outHeight
    }

    /** 顺时针旋转 [quarterTurns] 个 90°（负数等价逆时针），返回新数组，不修改入参；宽高非正时返回空缓冲。 */
    fun rotateClockwise(pixels: IntArray, width: Int, height: Int, quarterTurns: Int): PixelBuffer {
        if (width <= 0 || height <= 0) return PixelBuffer(IntArray(0), 0, 0)
        val turns = ((quarterTurns % 4) + 4) % 4
        val count = width * height
        if (turns == 0) return PixelBuffer(pixels.copyOf(count), width, height)
        val out = IntArray(count)
        for (y in 0 until height) {
            for (x in 0 until width) {
                val index = y * width + x
                val value = if (index < pixels.size) pixels[index] else 0
                when (turns) {
                    1 -> {
                        // 顺时针 90°：(x, y) -> (height - 1 - y, x)，新宽 = height，新高 = width
                        out[x * height + (height - 1 - y)] = value
                    }
                    2 -> {
                        out[(height - 1 - y) * width + (width - 1 - x)] = value
                    }
                    else -> {
                        // 顺时针 270°（等价逆时针 90°）：(x, y) -> (y, width - 1 - x)
                        out[(width - 1 - x) * height + y] = value
                    }
                }
            }
        }
        return if (turns == 2) PixelBuffer(out, width, height) else PixelBuffer(out, height, width)
    }

    private fun distance(a: DocumentPoint, b: DocumentPoint): Float {
        val dx = a.x - b.x
        val dy = a.y - b.y
        return hypot(dx, dy)
    }
}
