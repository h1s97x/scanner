package com.zenkit.scanner.domain

/** 连续 / 批量扫描会话内累积的结果：按内容与码制去重，保留首次扫描顺序。 */
object ScanBatch {
    /** 单个批量会话最多保留的结果数，避免长时间连续扫描占用过多内存。 */
    const val MAX_ITEMS = 100

    fun add(current: List<ScanResult>, result: ScanResult): List<ScanResult> {
        if (current.any { it.rawText == result.rawText && it.format == result.format }) return current
        return (current + result).takeLast(MAX_ITEMS)
    }
}
