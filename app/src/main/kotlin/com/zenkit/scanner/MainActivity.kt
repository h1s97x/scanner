package com.zenkit.scanner

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.mutableIntStateOf
import com.zenkit.scanner.camera.ScanCameraController
import com.zenkit.scanner.ui.ScannerApp
import com.zenkit.scanner.ui.ScannerViewModel

class MainActivity : ComponentActivity() {

    /** 快捷方式/小组件请求打开相册选图的次数，递增触发界面拉起照片选择器。 */
    private val pickImageRequests = mutableIntStateOf(0)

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
        if (savedInstanceState == null) {
            consumeShareIntent(intent)
            consumeActionIntent(intent)
        }
        setContent {
            ScannerApp(
                viewModel = viewModel,
                controller = controller,
                pickImageRequest = pickImageRequests.intValue,
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        consumeShareIntent(intent)
        consumeActionIntent(intent)
    }

    /** 处理系统分享面板送来的图片（ACTION_SEND）。 */
    private fun consumeShareIntent(intent: Intent?) {
        if (intent?.action != Intent.ACTION_SEND) return
        val uri = sharedImageUri(intent) ?: return
        viewModel.scanSharedImage(uri)
    }

    /** 处理快捷方式与小组件动作：PICK_IMAGE 拉起相册选图，SCAN 收起结果回到取景。 */
    private fun consumeActionIntent(intent: Intent?) {
        when (intent?.action) {
            ACTION_PICK_IMAGE -> pickImageRequests.intValue += 1
            ACTION_SCAN -> viewModel.resetToScanning()
        }
    }

    @Suppress("DEPRECATION")
    private fun sharedImageUri(intent: Intent): String? {
        val stream = intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)
        val fallback = intent.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.uri
        return (stream ?: fallback)?.toString()
    }

    companion object {
        const val ACTION_SCAN = "com.zenkit.scanner.action.SCAN"
        const val ACTION_PICK_IMAGE = "com.zenkit.scanner.action.PICK_IMAGE"
    }
}
