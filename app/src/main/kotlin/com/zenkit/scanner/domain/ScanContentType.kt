package com.zenkit.scanner.domain

enum class ScanContentType(val label: String) {
    WEB_LINK("网页链接"),
    WIFI("Wi-Fi"),
    CONTACT("联系人"),
    EMAIL("邮箱"),
    PHONE("电话"),
    SMS("短信"),
    TEXT("文本"),
}
