package com.zenkit.scanner.domain

import java.nio.ByteBuffer

/**
 * 单通道亮度帧（每像素 1 字节，行优先）。
 * 纯 JVM 结构，便于在单测中验证旋转、裁切与 Y 平面拷贝。
 */
class LuminanceFrame(
    val width: Int,
    val height: Int,
    val data: ByteArray,
) {
    init {
        require(width > 0 && height > 0) { "帧尺寸必须为正数" }
        require(data.size == width * height) { "亮度数据长度与尺寸不匹配" }
    }

    /** 顺时针旋转 0 / 90 / 180 / 270 度；负角度按 360 取模处理。 */
    fun rotated(clockwiseDegrees: Int): LuminanceFrame {
        val degrees = ((clockwiseDegrees % 360) + 360) % 360
        require(degrees % 90 == 0) { "旋转角度必须是 90 的整数倍" }
        if (degrees == 0) return this
        val newWidth = if (degrees == 180) width else height
        val newHeight = if (degrees == 180) height else width
        val out = ByteArray(data.size)
        for (y in 0 until height) {
            for (x in 0 until width) {
                val value = data[y * width + x]
                val (nx, ny) = when (degrees) {
                    90 -> (height - 1 - y) to x
                    180 -> (width - 1 - x) to (height - 1 - y)
                    else -> y to (width - 1 - x)
                }
                out[ny * newWidth + nx] = value
            }
        }
        return LuminanceFrame(newWidth, newHeight, out)
    }

    /** 从中心裁出占原帧宽高各 [fraction] 的矩形区域。 */
    fun centerCrop(fraction: Float): LuminanceFrame {
        require(fraction > 0f && fraction <= 1f) { "裁切比例必须在 (0, 1] 内" }
        val cropWidth = (width * fraction).toInt().coerceIn(1, width)
        val cropHeight = (height * fraction).toInt().coerceIn(1, height)
        if (cropWidth == width && cropHeight == height) return this
        return crop(width, height, cropWidth, cropHeight)
    }

    /** 从中心裁出边长 = 短边 × [fraction] 的正方形区域，对应取景框。 */
    fun centerSquare(fraction: Float): LuminanceFrame {
        require(fraction > 0f && fraction <= 1f) { "裁切比例必须在 (0, 1] 内" }
        val side = (minOf(width, height) * fraction).toInt().coerceIn(1, minOf(width, height))
        if (side == width && side == height) return this
        return crop(width, height, side, side)
    }

    private fun crop(sourceWidth: Int, sourceHeight: Int, cropWidth: Int, cropHeight: Int): LuminanceFrame {
        val left = (sourceWidth - cropWidth) / 2
        val top = (sourceHeight - cropHeight) / 2
        val out = ByteArray(cropWidth * cropHeight)
        for (y in 0 until cropHeight) {
            System.arraycopy(data, (top + y) * sourceWidth + left, out, y * cropWidth, cropWidth)
        }
        return LuminanceFrame(cropWidth, cropHeight, out)
    }

    companion object {
        /** 按 rowStride / pixelStride 从 YUV_420_888 的 Y 平面拷贝有效像素。 */
        fun fromPlane(
            buffer: ByteBuffer,
            width: Int,
            height: Int,
            rowStride: Int,
            pixelStride: Int,
        ): LuminanceFrame {
            require(width > 0 && height > 0) { "帧尺寸必须为正数" }
            require(rowStride > 0 && pixelStride > 0) { "步长必须为正数" }
            val source = buffer.duplicate()
            val out = ByteArray(width * height)
            for (y in 0 until height) {
                val rowStart = y * rowStride
                for (x in 0 until width) {
                    val index = rowStart + x * pixelStride
                    out[y * width + x] = if (index < source.limit()) source.get(index) else 0
                }
            }
            return LuminanceFrame(width, height, out)
        }
    }
}
