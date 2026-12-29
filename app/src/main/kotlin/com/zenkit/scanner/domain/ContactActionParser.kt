package com.zenkit.scanner.domain

import java.net.URLDecoder

/** 从 vCard 提取的联系人信息（只保留展示与写入通讯录所需字段）。 */
data class ContactInfo(
    val name: String? = null,
    val phones: List<String> = emptyList(),
    val emails: List<String> = emptyList(),
    val org: String? = null,
    val title: String? = null,
) {
    val primaryPhone: String? get() = phones.firstOrNull()
    val primaryEmail: String? get() = emails.firstOrNull()
    val isEmpty: Boolean
        get() = name.isNullOrBlank() && phones.isEmpty() && emails.isEmpty() && org.isNullOrBlank() && title.isNullOrBlank()
}

/** 短信码内容：SMSTO:number:body 或 SMS:number?body=...。 */
data class SmsInfo(val number: String, val body: String? = null)

/** 邮件码内容：MAILTO:addr?subject=...&body=... 或纯邮箱地址。 */
data class EmailInfo(val address: String, val subject: String? = null, val body: String? = null)

/** 联系人 / 电话 / 短信 / 邮箱四类码内容的本地解析器。 */
object ContactActionParser {

    private val emailPattern = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

    fun parseVCard(rawText: String): ContactInfo? {
        val text = rawText.trim()
        if (!text.startsWith("BEGIN:VCARD", ignoreCase = true)) return null
        val lines = mutableListOf<String>()
        for (line in text.lines()) {
            if ((line.startsWith(" ") || line.startsWith("\t")) && lines.isNotEmpty()) {
                lines[lines.lastIndex] = lines.last() + line.substring(1)
            } else if (line.isNotBlank()) {
                lines += line
            }
        }
        val phones = mutableListOf<String>()
        val emails = mutableListOf<String>()
        var name: String? = null
        var structuredName: String? = null
        var org: String? = null
        var title: String? = null
        for (line in lines) {
            val colon = line.indexOf(':')
            if (colon <= 0) continue
            val rawKey = line.substring(0, colon)
            val value = line.substring(colon + 1).trim()
            if (value.isEmpty()) continue
            val key = rawKey.substringAfterLast('.').substringBefore(';').trim().uppercase()
            when (key) {
                "FN" -> if (name.isNullOrBlank()) name = unescape(value)
                "N" -> if (structuredName == null) {
                    val parts = value.split(';').map { unescape(it.trim()) }
                    val family = parts.getOrNull(0).orEmpty()
                    val given = parts.getOrNull(1).orEmpty()
                    val middle = parts.getOrNull(2).orEmpty()
                    structuredName = listOf(given, middle, family)
                        .filter { it.isNotBlank() }
                        .joinToString(" ")
                        .takeIf { it.isNotBlank() }
                }
                "TEL" -> normalizePhone(value)
                    ?.let { if (it !in phones) phones += it }
                "EMAIL" -> value.takeIf { emailPattern.matches(it) }
                    ?.let { if (it !in emails) emails += it }
                "ORG" -> if (org.isNullOrBlank()) org = unescape(value).takeIf { it.isNotBlank() }
                "TITLE" -> if (title.isNullOrBlank()) title = unescape(value).takeIf { it.isNotBlank() }
            }
        }
        val info = ContactInfo(
            name = name ?: structuredName,
            phones = phones.toList(),
            emails = emails.toList(),
            org = org,
            title = title,
        )
        return info.takeUnless { it.isEmpty }
    }

    /** 解析 TEL: 电话号码。 */
    fun parsePhone(rawText: String): String? {
        val text = rawText.trim()
        if (!text.startsWith("TEL:", ignoreCase = true)) return null
        val body = text.substring(4).substringBefore(';')
        return normalizePhone(body)
    }

    fun parseSms(rawText: String): SmsInfo? {
        val text = rawText.trim()
        if (text.startsWith("SMSTO:", ignoreCase = true)) {
            val rest = text.substring(6)
            val separator = rest.indexOf(':')
            val number = (if (separator >= 0) rest.substring(0, separator) else rest).trim()
            val body = if (separator >= 0) rest.substring(separator + 1).takeIf { it.isNotBlank() } else null
            return number.takeIf { it.isNotBlank() }?.let { SmsInfo(it, body) }
        }
        if (text.startsWith("SMS:", ignoreCase = true)) {
            val rest = text.substring(4)
            val queryIndex = rest.indexOf('?')
            val number = (if (queryIndex >= 0) rest.substring(0, queryIndex) else rest).trim()
            var body: String? = null
            if (queryIndex >= 0) {
                for (pair in rest.substring(queryIndex + 1).split('&')) {
                    val eq = pair.indexOf('=')
                    if (eq <= 0) continue
                    if (pair.substring(0, eq).equals("body", ignoreCase = true)) {
                        body = decodeComponent(pair.substring(eq + 1)).takeIf { it.isNotBlank() }
                    }
                }
            }
            return number.takeIf { it.isNotBlank() }?.let { SmsInfo(it, body) }
        }
        return null
    }

    fun parseEmail(rawText: String): EmailInfo? {
        val text = rawText.trim()
        if (text.startsWith("MAILTO:", ignoreCase = true)) {
            val rest = text.substring(7)
            val queryIndex = rest.indexOf('?')
            val addressPart = (if (queryIndex >= 0) rest.substring(0, queryIndex) else rest).trim()
            val address = addressPart.split(',').map { it.trim() }.firstOrNull { emailPattern.matches(it) }
                ?: return null
            var subject: String? = null
            var body: String? = null
            if (queryIndex >= 0) {
                for (pair in rest.substring(queryIndex + 1).split('&')) {
                    val eq = pair.indexOf('=')
                    if (eq <= 0) continue
                    val value = decodeComponent(pair.substring(eq + 1)).takeIf { it.isNotBlank() }
                    when (pair.substring(0, eq).lowercase()) {
                        "subject" -> subject = value
                        "body" -> body = value
                    }
                }
            }
            return EmailInfo(address, subject, body)
        }
        return if (emailPattern.matches(text)) EmailInfo(text) else null
    }

    private fun normalizePhone(raw: String): String? {
        val trimmed = raw.trim().let { if (it.startsWith("tel:", ignoreCase = true)) it.substring(4) else it }
        val cleaned = trimmed.filterNot { it.isWhitespace() }
        return cleaned.takeIf { it.isNotEmpty() && it.any(Char::isDigit) }
    }

    private fun unescape(value: String): String {
        if (!value.contains('\\')) return value
        val out = StringBuilder(value.length)
        var index = 0
        while (index < value.length) {
            val ch = value[index]
            if (ch == '\\' && index + 1 < value.length) {
                val next = value[index + 1]
                when (next) {
                    'n', 'N' -> out.append('\n')
                    ',', ';', '\\' -> out.append(next)
                    else -> {
                        out.append('\\')
                        out.append(next)
                    }
                }
                index += 2
            } else {
                out.append(ch)
                index++
            }
        }
        return out.toString()
    }

    private fun decodeComponent(value: String): String =
        runCatching { URLDecoder.decode(value, "UTF-8") }.getOrDefault(value)
}
