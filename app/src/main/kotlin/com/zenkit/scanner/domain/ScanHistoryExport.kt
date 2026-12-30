package com.zenkit.scanner.domain

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** 扫描历史的本地导出格式：带 BOM 的 UTF-8 CSV，便于表格软件直接打开中文与换行。 */
object ScanHistoryExport {
    const val MIME_TYPE = "text/csv"
    private const val BOM = "\uFEFF"
    private const val HEADER = "序号,码制,类型,内容"

    fun csv(items: List<ScanResult>): String = buildString {
        append(BOM)
        append(HEADER)
        append("\r\n")
        items.forEachIndexed { index, item ->
            append(index + 1)
            append(',')
            append(escape(item.format.displayName))
            append(',')
            append(escape(item.contentType.label))
            append(',')
            append(escape(item.rawText))
            append("\r\n")
        }
    }

    fun fileName(
        timestampMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault(),
    ): String {
        val formatter = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US)
        formatter.timeZone = timeZone
        return "scanner-history-${formatter.format(Date(timestampMillis))}.csv"
    }

    private fun escape(value: String): String {
        // 避免表格软件把以公式触发字符开头的内容当作公式执行，前置单引号按文本展示
        val guarded = if (value.isNotEmpty() && value[0] in "=+-@\t\r") "'$value" else value
        val needsQuote = guarded.any { it == ',' || it == '"' || it == '\n' || it == '\r' }
        if (!needsQuote) return guarded
        return buildString {
            append('"')
            guarded.forEach { ch ->
                if (ch == '"') append("\"\"") else append(ch)
            }
            append('"')
        }
    }
}
