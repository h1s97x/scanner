package com.zenkit.scanner.ui

import com.zenkit.scanner.domain.ScanResult

data class ScannerUiState(
    val result: ScanResult? = null,
    val torchOn: Boolean = false,
    val hasFlashUnit: Boolean = false,
    val cameraReady: Boolean = false,
    val cameraError: String? = null,
    val scanningImage: Boolean = false,
    val message: String? = null,
)
