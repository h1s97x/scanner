package com.zenkit.scanner.domain

/** Wi-Fi 二维码内容（WIFI:T:WPA;S:ssid;P:password;H:true;;）。 */
data class WifiCredentials(
    val ssid: String,
    val password: String?,
    val security: String?,
    val hidden: Boolean,
) {
    val hasPassword: Boolean
        get() = !password.isNullOrEmpty()

    val securityLabel: String
        get() = when {
            security.isNullOrBlank() || security.equals("nopass", ignoreCase = true) -> "开放网络"
            else -> security.uppercase()
        }

    /** 仅复制密码；开放网络没有可复制的密码。 */
    val copyablePassword: String?
        get() = password?.takeIf { it.isNotEmpty() }
}

/** 解析标准 Wi-Fi 分享二维码文本，支持 `\;` `\:` `\\` `\,` 转义。 */
object WifiQrParser {

    fun parse(rawText: String): WifiCredentials? {
        val text = rawText.trim()
        if (!text.startsWith("WIFI:", ignoreCase = true)) return null
        val fields = LinkedHashMap<Char, String>()
        for (token in tokenize(text.substring(5))) {
            val separator = token.indexOf(':')
            if (separator <= 0) continue
            val key = token.substring(0, separator).trim().uppercase().firstOrNull() ?: continue
            fields[key] = token.substring(separator + 1)
        }
        val ssid = fields['S']?.takeIf { it.isNotBlank() } ?: return null
        val password = fields['P']?.takeIf { it.isNotEmpty() }
        val security = fields['T']?.trim()?.takeIf { it.isNotEmpty() }
        val hidden = fields['H']?.trim()?.equals("true", ignoreCase = true) == true
        return WifiCredentials(ssid = ssid, password = password, security = security, hidden = hidden)
    }

    private fun tokenize(body: String): List<String> {
        val tokens = mutableListOf<String>()
        val current = StringBuilder()
        var index = 0
        while (index < body.length) {
            val char = body[index]
            when {
                char == '\\' && index + 1 < body.length -> {
                    current.append(body[index + 1])
                    index += 2
                }
                char == ';' -> {
                    tokens += current.toString()
                    current.clear()
                    index++
                }
                else -> {
                    current.append(char)
                    index++
                }
            }
        }
        if (current.isNotEmpty()) tokens += current.toString()
        return tokens
    }
}
