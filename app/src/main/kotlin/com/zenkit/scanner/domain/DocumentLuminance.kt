package com.zenkit.scanner.domain

/** 灰度亮度计算与大津法阈值（自动裁边与黑白增强共用）。 */
internal object DocumentLuminance {
    /** BT.601 亮度，输入任意 ARGB 像素。 */
    fun gray(pixel: Int): Int {
        val r = (pixel shr 16) and 0xFF
        val g = (pixel shr 8) and 0xFF
        val b = pixel and 0xFF
        return (r * 299 + g * 587 + b * 114 + 500) / 1000
    }

    /** 大津法计算全局阈值；全图亮度一致时返回该亮度值。 */
    fun otsuThreshold(gray: IntArray): Int {
        val histogram = IntArray(256)
        for (value in gray) histogram[value.coerceIn(0, 255)]++
        val total = gray.size
        if (total == 0) return 127
        var sum = 0.0
        for (i in 0 until 256) sum += i.toDouble() * histogram[i]
        var sumBackground = 0.0
        var weightBackground = 0
        var bestVariance = -1.0
        var threshold = 127
        for (i in 0 until 256) {
            weightBackground += histogram[i]
            if (weightBackground == 0) continue
            val weightForeground = total - weightBackground
            if (weightForeground == 0) break
            sumBackground += i.toDouble() * histogram[i]
            val meanBackground = sumBackground / weightBackground
            val meanForeground = (sum - sumBackground) / weightForeground
            val diff = meanBackground - meanForeground
            val variance = weightBackground.toDouble() * weightForeground * diff * diff
            if (variance > bestVariance) {
                bestVariance = variance
                threshold = i
            }
        }
        return threshold
    }
}
