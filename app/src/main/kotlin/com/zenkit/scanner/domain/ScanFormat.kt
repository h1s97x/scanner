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
        /** 可识别的码制列表（不含 UNKNOWN），顺序与界面选项一致。 */
        val supported: List<ScanFormat> = entries.filter { it != UNKNOWN }

        /** 默认启用全部支持的码制。 */
        val defaultSelection: Set<ScanFormat> = LinkedHashSet(supported)

        /** 过滤掉不支持的项并保持固定顺序；空集合回退为全部码制，避免完全无法识别。 */
        fun normalizeSelection(formats: Set<ScanFormat>): Set<ScanFormat> {
            val filtered = supported.filter { it in formats }
            return LinkedHashSet(if (filtered.isEmpty()) supported else filtered)
        }

        /** 将码制选择编码为名称集合，供本机持久化使用。 */
        fun encodeSelection(formats: Set<ScanFormat>): Set<String> =
            normalizeSelection(formats).mapTo(LinkedHashSet()) { it.name }

        /** 从持久化的名称集合还原码制选择；空值、空集合或无效名称回退为全部码制。 */
        fun decodeSelection(names: Set<String>?): Set<ScanFormat> {
            if (names == null) return defaultSelection
            return normalizeSelection(supported.filter { it.name in names }.toSet())
        }

        fun fromZxing(name: String?): ScanFormat =
            entries.firstOrNull { it.name == name } ?: UNKNOWN
    }
}
