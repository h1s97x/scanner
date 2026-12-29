package com.zenkit.scanner.domain

import java.util.Base64

/** 扫描历史：最近识别结果去重保留，仅保存在本机。 */
interface ScanHistoryStore {
    fun load(): List<ScanResult>
    fun save(items: List<ScanResult>)
}

class InMemoryScanHistoryStore(initial: List<ScanResult> = emptyList()) : ScanHistoryStore {
    private var items: List<ScanResult> = initial.take(ScanHistory.MAX_ITEMS)

    override fun load(): List<ScanResult> = items

    override fun save(items: List<ScanResult>) {
        this.items = items.take(ScanHistory.MAX_ITEMS)
    }
}

object ScanHistory {
    const val MAX_ITEMS = 30

    /** 新结果插到最前，相同内容与码制的旧记录去重后整体截断到上限。 */
    fun prepend(current: List<ScanResult>, result: ScanResult): List<ScanResult> =
        (listOf(result) + current.filterNot { it.rawText == result.rawText && it.format == result.format })
            .take(MAX_ITEMS)

    /** 行格式：`格式枚举名:Base64(rawText)`，避免原文中的换行与分隔符破坏存储。 */
    fun encode(items: List<ScanResult>): String = items.joinToString("\n") { item ->
        val encoded = Base64.getEncoder().encodeToString(item.rawText.toByteArray(Charsets.UTF_8))
        "${item.format.name}:$encoded"
    }

    fun decode(text: String): List<ScanResult> {
        if (text.isBlank()) return emptyList()
        return text.lineSequence().mapNotNull { line ->
            val split = line.indexOf(':')
            if (split <= 0) return@mapNotNull null
            val formatName = line.substring(0, split)
            val payload = line.substring(split + 1)
            val rawText = runCatching {
                String(Base64.getDecoder().decode(payload), Charsets.UTF_8)
            }.getOrNull() ?: return@mapNotNull null
            if (rawText.isEmpty()) return@mapNotNull null
            val format = ScanFormat.entries.firstOrNull { it.name == formatName } ?: ScanFormat.UNKNOWN
            ScanResult(rawText, format)
        }.toList()
    }
}
