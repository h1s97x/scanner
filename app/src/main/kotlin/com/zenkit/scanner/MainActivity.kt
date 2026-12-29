package com.zenkit.scanner

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.zenkit.scanner.camera.CameraXScanController
import com.zenkit.scanner.camera.ScanCameraController
import com.zenkit.scanner.ui.ScannerApp
import com.zenkit.scanner.ui.ScannerViewModel

class MainActivity : ComponentActivity() {

    private val container get() = (application as ScannerApplication).container

    private val controller: ScanCameraController by lazy {
        CameraXScanController(
            context = applicationContext,
            decoder = container.zxingDecoder,
        )
    }

    private val viewModel: ScannerViewModel by viewModels {
        ScannerViewModel.factory(
            controller,
            container.imageScanner,
            container.scanSettingsStore,
            container.scanHistoryStore,
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ScannerApp(
                viewModel = viewModel,
                controller = controller,
            )
        }
    }
}
