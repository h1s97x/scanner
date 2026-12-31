package com.zenkit.scanner.domain

/**
 * 低成本自动裁边：按亮度大津法分出亮色纸面与深色背景，取亮色区域外接矩形作为四角。
 * 只做轴对齐矩形近似，不做任意四边形轮廓拟合；背景与纸面亮度接近或画面已铺满时返回 null，
 * 由用户手动拖动四角。
 */
object DocumentEdgeDetector {
    private const val MIN_COVERAGE = 0.08
    private const val MAX_COVERAGE = 0.96
    private const val MIN_SIDE = 0.12
    private const val MAX_SIDE = 0.98
    private const val BORDER_BRIGHT_LIMIT = 0.55

    fun detect(pixels: IntArray, width: Int, height: Int): DocumentQuad? {
        if (width < 8 || height < 8 || pixels.size < width * height) return null
        val count = width * height
        val gray = IntArray(count) { DocumentLuminance.gray(pixels[it]) }
        val threshold = DocumentLuminance.otsuThreshold(gray)

        var minX = width
        var minY = height
        var maxX = -1
        var maxY = -1
        var brightCount = 0
        for (y in 0 until height) {
            val row = y * width
            for (x in 0 until width) {
                if (gray[row + x] > threshold) {
                    brightCount++
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
            }
        }
        if (maxX < minX || maxY < minY) return null
        val coverage = brightCount.toFloat() / count
        if (coverage < MIN_COVERAGE || coverage > MAX_COVERAGE) return null

        val left = minX.toFloat() / width
        val top = minY.toFloat() / height
        val right = (maxX + 1).toFloat() / width
        val bottom = (maxY + 1).toFloat() / height
        val quadWidth = right - left
        val quadHeight = bottom - top
        if (quadWidth < MIN_SIDE || quadHeight < MIN_SIDE) return null
        if (quadWidth > MAX_SIDE && quadHeight > MAX_SIDE) return null

        // 四边边缘大多是亮色说明没有明显深色背景对比，不做自动裁边
        val borderBright = countBrightBorder(gray, width, height, threshold)
        if (borderBright > BORDER_BRIGHT_LIMIT) return null

        return DocumentQuad(
            topLeft = DocumentPoint(left, top),
            topRight = DocumentPoint(right, top),
            bottomRight = DocumentPoint(right, bottom),
            bottomLeft = DocumentPoint(left, bottom),
        )
    }

    private fun countBrightBorder(gray: IntArray, width: Int, height: Int, threshold: Int): Float {
        var bright = 0
        var total = 0
        for (x in 0 until width) {
            if (gray[x] > threshold) bright++
            total++
            if (gray[(height - 1) * width + x] > threshold) bright++
            total++
        }
        for (y in 1 until height - 1) {
            if (gray[y * width] > threshold) bright++
            total++
            if (gray[y * width + width - 1] > threshold) bright++
            total++
        }
        return if (total == 0) 0f else bright.toFloat() / total
    }
}
