package com.zenkit.scanner.domain

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 导出 PDF 的文件名清洗、默认命名与重名规避（纯 Kotlin，JVM 单测覆盖）。 */
object DocumentFileName {
    const val EXTENSION = "pdf"
    const val DEFAULT_STEM = "扫描文档"
    const val MAX_LENGTH = 100
    private const val ILLEGAL = "\\/:*?\"<>|"

    /** 去掉非法字符与控制字符、压缩首尾空白与末尾点，空名回退为「扫描文档」。 */
    fun sanitize(raw: String?): String {
        val cleaned = buildString {
            for (ch in (raw ?: "").trim()) {
                append(
                    when {
                        ch.code < 32 || ch.code == 127 -> ' '
                        ch in ILLEGAL -> '_'
                        else -> ch
                    },
                )
            }
        }.trim().trimEnd('.').trim()
        return if (cleaned.isEmpty() || cleaned.all { it == '_' }) DEFAULT_STEM else cleaned
    }

    /** 默认文件名：`扫描文档_yyyyMMdd_HHmmss.pdf`。 */
    fun defaultName(timestamp: Long = System.currentTimeMillis()): String {
        val format = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US)
        return "${DEFAULT_STEM}_${format.format(Date(timestamp))}.$EXTENSION"
    }

    /**
     * 规范化为带 `.pdf` 后缀的文件名：清洗非法字符；去掉用户重复输入的多余 `.pdf`；
     * 超长时截断主名但保留扩展名。
     */
    fun ensurePdfName(raw: String?): String {
        var stem = sanitize(raw)
        while (stem.lowercase().endsWith(".$EXTENSION")) {
            stem = stem.dropLast(EXTENSION.length + 1).trimEnd('.', ' ')
        }
        if (stem.isEmpty()) stem = DEFAULT_STEM
        val budget = MAX_LENGTH - EXTENSION.length - 1
        val cut = if (stem.length > budget) stem.take(budget).trimEnd('.', ' ') else stem
        return "${cut.ifEmpty { DEFAULT_STEM }}.$EXTENSION"
    }

    /** 重名规避：忽略大小写比较，冲突时依次尝试「主名 (1).pdf」「主名 (2).pdf」。 */
    fun uniqueName(desired: String, existing: Collection<String>): String {
        val wanted = ensurePdfName(desired)
        val taken = existing.mapTo(HashSet()) { it.lowercase(Locale.ROOT) }
        if (wanted.lowercase(Locale.ROOT) !in taken) return wanted
        val stem = wanted.dropLast(EXTENSION.length + 1)
        var index = 1
        while (true) {
            val suffix = " ($index)"
            val allowed = (MAX_LENGTH - EXTENSION.length - 1 - suffix.length).coerceAtLeast(1)
            val candidateStem = stem.take(allowed).trimEnd('.', ' ') + suffix
            val candidate = "$candidateStem.$EXTENSION"
            if (candidate.lowercase(Locale.ROOT) !in taken) return candidate
            index++
        }
    }
}
