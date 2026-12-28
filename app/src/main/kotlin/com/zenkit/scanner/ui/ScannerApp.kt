package com.zenkit.scanner.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zenkit.scanner.camera.ScanCameraController
import com.zenkit.scanner.domain.PermissionPolicy
import com.zenkit.scanner.ui.theme.LocalScannerPalette
import com.zenkit.scanner.ui.theme.ScannerShapes
import com.zenkit.scanner.ui.theme.ScannerTheme

/** 应用根界面：主题 + 相机权限闸门 + 取景页 + 结果页覆盖层 + 图片识别加载遮罩 + Snackbar。 */
@Composable
fun ScannerApp(
    viewModel: ScannerViewModel,
    controller: ScanCameraController,
) {
    ScannerTheme {
        ScannerContent(viewModel = viewModel, controller = controller)
    }
}

@Composable
private fun ScannerContent(
    viewModel: ScannerViewModel,
    controller: ScanCameraController,
) {
    val palette = LocalScannerPalette.current
    val context = LocalContext.current
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var grants by remember { mutableStateOf(readGrants(context)) }
    var denied by remember { mutableStateOf(false) }

    val permissions = remember { PermissionPolicy.requested().toTypedArray() }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        val now = readGrants(context)
        grants = now
        denied = !PermissionPolicy.hasCameraAccess(now)
    }

    val imagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) viewModel.scanImage(uri.toString())
    }
    val launchImagePicker = {
        imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    // 从系统设置返回时重新检查权限（用户可能手动开启 / 关闭）
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val now = readGrants(context)
                grants = now
                if (PermissionPolicy.hasCameraAccess(now)) denied = false
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // 复制 / 识别失败等一次性提示统一走 Snackbar
    LaunchedEffect(state.message) {
        val message = state.message
        if (message != null) {
            viewModel.consumeMessage()
            snackbarHostState.showSnackbar(message)
        }
    }

    BackHandler(enabled = state.result != null) {
        viewModel.closeResult()
    }

    val cameraAccess = PermissionPolicy.hasCameraAccess(grants)

    Box(modifier = Modifier.fillMaxSize().background(palette.background)) {
        if (!cameraAccess) {
            PermissionScreen(
                denied = denied,
                onRequest = { permissionLauncher.launch(permissions) },
                onOpenSettings = { openAppSettings(context) },
                onPickImage = { launchImagePicker() },
            )
        } else {
            ScannerScreen(
                state = state,
                controller = controller,
                viewModel = viewModel,
                onPickImage = { launchImagePicker() },
            )
        }

        val result = state.result
        if (result != null) {
            ResultScreen(
                result = result,
                onBack = viewModel::closeResult,
                onCopy = {
                    if (copyToClipboard(context, result.rawText)) {
                        viewModel.notify("已复制到剪贴板")
                    } else {
                        viewModel.notify("复制失败，请长按内容手动复制")
                    }
                },
                onOpenLink = {
                    val url = result.webUrl
                    when {
                        url == null -> viewModel.notify("当前内容不是网页链接")
                        !openLink(context, url) -> viewModel.notify("没有可用的浏览器打开此链接")
                    }
                },
                onShare = {
                    if (!shareText(context, result.shareText)) viewModel.notify("无法分享此内容")
                },
                onScanAgain = viewModel::closeResult,
            )
        }

        if (state.scanningImage) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(palette.scrim),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    modifier = Modifier
                        .clip(ScannerShapes.Card)
                        .background(palette.surfaceHigh)
                        .padding(horizontal = 28.dp, vertical = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    CircularProgressIndicator(
                        color = palette.accent,
                        strokeWidth = 3.dp,
                        modifier = Modifier.size(32.dp),
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "正在识别图片…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.text,
                    )
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(16.dp),
        ) { data ->
            Snackbar(
                snackbarData = data,
                containerColor = palette.text,
                contentColor = palette.background,
                shape = RoundedCornerShape(12.dp),
            )
        }
    }
}

private fun readGrants(context: Context): Set<String> =
    PermissionPolicy.requested().filter { permission ->
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
    }.toSet()

private fun openAppSettings(context: Context) {
    val intent = Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.fromParts("package", context.packageName, null),
    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
}

private fun copyToClipboard(context: Context, text: String): Boolean {
    val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return false
    return runCatching {
        manager.setPrimaryClip(ClipData.newPlainText("扫描结果", text))
    }.isSuccess
}

private fun openLink(context: Context, url: String): Boolean {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
    return runCatching { context.startActivity(intent) }.isSuccess
}

private fun shareText(context: Context, text: String): Boolean {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    val chooser = Intent.createChooser(send, "分享扫描结果")
    return runCatching { context.startActivity(chooser) }.isSuccess
}
