package com.zenkit.scanner.data

import android.content.Context
import com.zenkit.scanner.camera.CameraXScanController
import com.zenkit.scanner.camera.ScanCameraController

/** 手动依赖注入容器。 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val zxingDecoder: ZxingDecoder by lazy { ZxingDecoder() }
    val imageScanner: ImageScanner by lazy { AndroidImageScanner(appContext, zxingDecoder) }
    val scanCameraController: ScanCameraController by lazy {
        CameraXScanController(appContext, zxingDecoder)
    }
    val scanSettingsStore: com.zenkit.scanner.domain.ScanSettingsStore by lazy {
        SharedPreferencesScanSettingsStore(appContext)
    }
    val scanHistoryStore: com.zenkit.scanner.domain.ScanHistoryStore by lazy {
        SharedPreferencesScanHistoryStore(appContext)
    }
}
