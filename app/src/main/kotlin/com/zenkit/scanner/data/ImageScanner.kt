package com.zenkit.scanner.data

sealed interface ImageScanOutcome {
    data class Found(val result: com.zenkit.scanner.domain.ScanResult) : ImageScanOutcome

    /** 同一张图片中识别到多个码，交由用户选择。 */
    data class Multiple(val results: List<com.zenkit.scanner.domain.ScanResult>) : ImageScanOutcome
    data object NotFound : ImageScanOutcome
    data class Failed(val message: String) : ImageScanOutcome
}

/** 相册选图识别入口；入参为内容 URI 字符串，便于 ViewModel 在 JVM 上单测。 */
interface ImageScanner {
    suspend fun scan(uri: String): ImageScanOutcome
}
