package com.zenkit.scanner.domain

import java.net.URI

/** 打开外部链接前的地址体检结果：目标主机、是否加密以及需要提醒的风险点。 */
data class LinkInspection(
    val host: String,
    val secure: Boolean,
    val warnings: List<String>,
) {
    /** 供确认弹窗展示的目标摘要，例如 `example.com · HTTPS`。 */
    val targetLabel: String
        get() = "$host · ${if (secure) "HTTPS" else "HTTP 明文"}"
}

/** 对外部网页链接做本地静态检查：识别明文传输、IP 直连、`@` 伪装与 punycode 域名等常见钓鱼手法。 */
object ScanLinkInspector {

    private val ipv4Pattern = Regex("^\\d{1,3}(\\.\\d{1,3}){3}$")
    private val punycodeLabelPattern = Regex("(^|\\.)xn--", RegexOption.IGNORE_CASE)

    fun inspect(rawText: String): LinkInspection? {
        val url = ScanContentClassifier.httpUrl(rawText) ?: return null
        val uri = runCatching { URI(url) }.getOrNull() ?: return null
        val rawAuthority = uri.rawAuthority?.trim().orEmpty()
        if (rawAuthority.isEmpty()) return null
        val host = resolveHost(uri, rawAuthority) ?: return null
        val secure = uri.scheme.equals("https", ignoreCase = true)
        val warnings = buildList {
            if (rawAuthority.contains('@')) {
                add("地址包含 @ 符号，实际访问的是 @ 之后的 $host，请确认不是伪装链接。")
            }
            if (punycodeLabelPattern.containsMatchIn(host)) {
                add("域名包含 punycode 编码（xn--），可能是用相似字符伪装的站点。")
            }
            if (isIpLiteral(host)) {
                add("目标为 IP 地址直连，无法通过域名核验站点身份。")
            }
            if (!secure) {
                add("使用 HTTP 明文传输，内容可能被监听或篡改。")
            }
            val port = uri.port
            if (port > 0 && port != defaultPort(secure)) {
                add("使用非标准端口 $port，请确认来源可信。")
            }
        }
        return LinkInspection(host = host, secure = secure, warnings = warnings)
    }

    private fun resolveHost(uri: URI, rawAuthority: String): String? {
        val parsed = uri.host?.trim()?.trimEnd('.')?.lowercase()
        if (!parsed.isNullOrEmpty()) return parsed
        val fallback = rawAuthority.substringAfterLast('@').substringBefore(':')
            .trim()
            .trimEnd('.')
            .lowercase()
        return fallback.takeIf { it.isNotEmpty() }
    }

    private fun isIpLiteral(host: String): Boolean =
        host.startsWith("[") || ipv4Pattern.matches(host)

    private fun defaultPort(secure: Boolean): Int = if (secure) 443 else 80
}
