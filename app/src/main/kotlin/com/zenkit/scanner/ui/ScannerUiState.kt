package com.zenkit.scanner.ui

import com.zenkit.scanner.domain.ScanResult
import com.zenkit.scanner.domain.ScanSettings

data class ScannerUiState(
    val result: ScanResult? = null,
    val torchOn: Boolean = false,
    val hasFlashUnit: Boolean = false,
    val cameraReady: Boolean = false,
    val cameraError: String? = null,
    val scanningImage: Boolean = false,
    val message: String? = null,
    val settings: ScanSettings = ScanSettings(),
    val zoomRatio: Float = 1f,
    val maxZoomRatio: Float = 1f,
    val history: List<ScanResult> = emptyList(),
)
