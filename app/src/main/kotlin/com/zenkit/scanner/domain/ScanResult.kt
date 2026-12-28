package com.zenkit.scanner.domain

/** 一次成功识别的结果；rawText 原样保留，展示与分享前不做裁剪或改写。 */
data class ScanResult(
    val rawText: String,
    val format: ScanFormat = ScanFormat.UNKNOWN,
) {
    val contentType: ScanContentType
        get() = ScanContentClassifier.classify(rawText, format)

    /** 可直接交给浏览器打开的链接；非 http / https 内容为 null。 */
    val webUrl: String?
        get() = ScanContentClassifier.httpUrl(rawText)

    val canOpenLink: Boolean
        get() = webUrl != null

    val badgeText: String
        get() = "${format.displayName} · ${contentType.label}"

    val shareText: String
        get() = rawText
}
