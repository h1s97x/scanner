package com.zenkit.scanner.data

import android.net.Uri
import com.zenkit.scanner.domain.ScanResult

sealed interface ImageScanOutcome {
    data class Found(val result: ScanResult) : ImageScanOutcome
    data object NotFound : ImageScanOutcome
    data class Failed(val message: String) : ImageScanOutcome
}

/** 相册选图识别入口；界面层只依赖该接口，便于 ViewModel 在 JVM 上单测。 */
interface ImageScanner {
    suspend fun scan(uri: Uri): ImageScanOutcome
}
