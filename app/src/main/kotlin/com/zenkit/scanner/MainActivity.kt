package com.zenkit.scanner

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.zenkit.scanner.camera.ScanCameraController
import com.zenkit.scanner.ui.ScannerApp
import com.zenkit.scanner.ui.ScannerViewModel

class MainActivity : ComponentActivity() {

    private val container get() = (application as ScannerApplication).container

    private val controller: ScanCameraController get() = container.scanCameraController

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
        if (savedInstanceState == null) consumeShareIntent(intent)
        setContent {
            ScannerApp(
                viewModel = viewModel,
                controller = controller,
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        consumeShareIntent(intent)
    }

    /** 处理系统分享面板送来的图片（ACTION_SEND）。 */
    private fun consumeShareIntent(intent: Intent?) {
        if (intent?.action != Intent.ACTION_SEND) return
        val uri = sharedImageUri(intent) ?: return
        viewModel.scanSharedImage(uri)
    }

    @Suppress("DEPRECATION")
    private fun sharedImageUri(intent: Intent): String? {
        val stream = intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)
        val fallback = intent.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.uri
        return (stream ?: fallback)?.toString()
    }
}
