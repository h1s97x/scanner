package com.zenkit.scanner.domain

import java.net.URI

/** 按内容前缀与格式粗分类；只有严格合法的 http / https 链接才允许调用浏览器打开。 */
object ScanContentClassifier {

    private val webUrlPattern = Regex("^https?://[^\\s\\u0000-\\u001F\\u007F]+$", RegexOption.IGNORE_CASE)
    private val emailPattern = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

    fun httpUrl(rawText: String): String? {
        val text = rawText.trim()
        if (!webUrlPattern.matches(text)) return null
        val uri = runCatching { URI(text) }.getOrNull() ?: return null
        val scheme = uri.scheme?.lowercase()
        if (scheme != "http" && scheme != "https") return null
        if (uri.rawAuthority.isNullOrBlank()) return null
        return text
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
        if (format == ScanFormat.WIFI) return ScanContentType.WIFI
        return ScanContentType.TEXT
    }
}
