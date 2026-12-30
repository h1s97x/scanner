package com.zenkit.scanner.domain

import java.net.URI

/** 按内容前缀与格式粗分类；只有严格合法的 http / https 链接才允许调用浏览器打开。 */
object ScanContentClassifier {

    private val webUrlPattern = Regex("^https?://[^\\s\\u0000-\\u001F\\u007F]+$", RegexOption.IGNORE_CASE)
    private val wwwUrlPattern = Regex("^www\\.[^\\s\\u0000-\\u001F\\u007F]+$", RegexOption.IGNORE_CASE)
    private val emailPattern = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

    /** 提取可交给浏览器打开的 http / https 链接；以 www. 开头的文本补齐 https:// 后直接打开。 */
    fun httpUrl(rawText: String): String? {
        val text = rawText.trim()
        val candidate = when {
            webUrlPattern.matches(text) -> text
            wwwUrlPattern.matches(text) -> "https://$text"
            else -> return null
        }
        val uri = runCatching { URI(candidate) }.getOrNull() ?: return null
        val scheme = uri.scheme?.lowercase()
        if (scheme != "http" && scheme != "https") return null
        if (uri.rawAuthority.isNullOrBlank()) return null
        return candidate
    }

    fun classify(rawText: String, format: ScanFormat = ScanFormat.UNKNOWN): ScanContentType {
        val text = rawText.trim()
        if (httpUrl(text) != null) return ScanContentType.WEB_LINK
        val upper = text.uppercase()
        if (upper.startsWith("WIFI:")) return ScanContentType.WIFI
        if (upper.startsWith("BEGIN:VCARD")) return ScanContentType.CONTACT
        if (upper.startsWith("MAILTO:") || emailPattern.matches(text)) return ScanContentType.EMAIL
        if (upper.startsWith("TEL:")) return ScanContentType.PHONE
        if (upper.startsWith("SMSTO:") || upper.startsWith("SMS:")) return ScanContentType.SMS
        return ScanContentType.TEXT
    }
}
