package com.zenkit.scanner.domain

/** 文档增强模式：原图 / 灰度 / 黑白增强（自动阈值二值化）。 */
enum class DocumentEnhancement(val key: String, val label: String) {
    ORIGINAL("original", "原图"),
    GRAYSCALE("gray", "灰度"),
    BLACK_WHITE("bw", "黑白增强"),
    ;

    companion object {
        fun fromKey(key: String?): DocumentEnhancement = entries.firstOrNull { it.key == key } ?: ORIGINAL
    }
}

/** 像素级文档增强（纯 Kotlin，JVM 单测覆盖）。 */
object DocumentEnhancer {
    /**
     * 对 ARGB 像素应用增强并返回新数组，不修改入参。
     * 黑白增强使用大津法阈值，适合纸面文字与深色笔迹的对比增强。
     */
    fun apply(pixels: IntArray, width: Int, height: Int, mode: DocumentEnhancement): IntArray {
        if (width <= 0 || height <= 0) return pixels.copyOf()
        val count = minOf(pixels.size, width * height)
        return when (mode) {
            DocumentEnhancement.ORIGINAL -> pixels.copyOf()
            DocumentEnhancement.GRAYSCALE -> IntArray(pixels.size) { index ->
                if (index >= count) {
                    pixels[index]
                } else {
                    val luma = DocumentLuminance.gray(pixels[index])
                    argb(0xFF, luma, luma, luma)
                }
            }
            DocumentEnhancement.BLACK_WHITE -> {
                val gray = IntArray(count) { DocumentLuminance.gray(pixels[it]) }
                val threshold = DocumentLuminance.otsuThreshold(gray)
                IntArray(pixels.size) { index ->
                    if (index >= count) {
                        pixels[index]
                    } else {
                        if (gray[index] > threshold) 0xFFFFFFFF.toInt() else 0xFF000000.toInt()
                    }
                }
            }
        }
    }

    private fun argb(alpha: Int, r: Int, g: Int, b: Int): Int =
        (alpha shl 24) or (r shl 16) or (g shl 8) or b
}
