package com.zenkit.scanner.domain

/** 一张相册图片的识别结果；同一张图片可包含多个码，error 非空表示该图读取或解码失败。 */
data class ImageScanGroup(
    val index: Int,
    val uri: String,
    val results: List<ScanResult> = emptyList(),
    val error: String? = null,
) {
    val label: String get() = "图片 $index"

    val hasResults: Boolean get() = results.isNotEmpty()
}

/** 相册多选批量识别的汇总规则与提示文案。 */
object ImageScanBatch {
    /** 单次相册多选最多处理的图片数，避免一次解码过多大图导致内存压力。 */
    const val MAX_IMAGES = 20

    fun emptyMessage(groups: List<ImageScanGroup>): String {
        if (groups.isEmpty()) return "未在图片中识别到二维码或条形码"
        if (groups.size == 1) {
            return groups.first().error ?: "未在图片中识别到二维码或条形码"
        }
        val failed = groups.filter { it.error != null }
        return when {
            failed.size == groups.size ->
                "已选 ${groups.size} 张图片，均无法读取：${failed.first().error}"
            failed.isNotEmpty() ->
                "${failed.size} 张图片识别失败，其余 ${groups.size - failed.size} 张未识别到二维码或条形码"
            else -> "已识别 ${groups.size} 张图片，未识别到二维码或条形码"
        }
    }
}
