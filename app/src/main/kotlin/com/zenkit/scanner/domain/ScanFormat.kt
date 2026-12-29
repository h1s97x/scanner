package com.zenkit.scanner.domain

/** 可识别的码制；名称用于结果页展示，kindLabel 用于区分二维码与条形码。 */
enum class ScanFormat(val displayName: String, val kindLabel: String) {
    QR_CODE("二维码", "二维码"),
    AZTEC("Aztec", "二维码"),
    DATA_MATRIX("Data Matrix", "二维码"),
    PDF_417("PDF417", "条形码"),
    CODE_128("Code 128", "条形码"),
    CODE_39("Code 39", "条形码"),
    CODE_93("Code 93", "条形码"),
    EAN_13("EAN-13", "条形码"),
    EAN_8("EAN-8", "条形码"),
    UPC_A("UPC-A", "条形码"),
    UPC_E("UPC-E", "条形码"),
    ITF("ITF", "条形码"),
    CODABAR("Codabar", "条形码"),
    RSS_14("RSS-14", "条形码"),
    UNKNOWN("未知格式", "码"),
    ;

    companion object {
        fun fromZxing(name: String?): ScanFormat =
            entries.firstOrNull { it.name == name } ?: UNKNOWN
    }
}
