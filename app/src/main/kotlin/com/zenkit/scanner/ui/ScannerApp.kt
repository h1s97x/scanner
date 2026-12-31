package com.zenkit.scanner.ui

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.ContactsContract
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zenkit.scanner.camera.DocumentCameraController
import com.zenkit.scanner.camera.ScanCameraController
import com.zenkit.scanner.domain.ContactInfo
import com.zenkit.scanner.domain.EmailInfo
import com.zenkit.scanner.domain.ImageScanBatch
import com.zenkit.scanner.domain.PermissionPolicy
import com.zenkit.scanner.domain.ScanResult
import com.zenkit.scanner.domain.SmsInfo
import com.zenkit.scanner.ui.components.PreviewColors
import com.zenkit.scanner.ui.components.ScannerIcons
import com.zenkit.scanner.ui.components.ScannerLoadingBar
import com.zenkit.scanner.ui.components.ScannerMotion
import com.zenkit.scanner.ui.components.ScannerPillButton
import com.zenkit.scanner.ui.components.pressClickable
import com.zenkit.scanner.ui.components.rememberScannerHaptics
import com.zenkit.scanner.ui.theme.LocalScannerPalette
import com.zenkit.scanner.ui.theme.ScannerShapes
import com.zenkit.scanner.ui.theme.ScannerTheme

/** 应用根界面：主题 + 相机权限闸门 + 取景页 + 结果页覆盖层 + 图片识别加载遮罩 + Snackbar。 */
@Composable
fun ScannerApp(
    viewModel: ScannerViewModel,
    controller: ScanCameraController,
    documentViewModel: DocumentScanViewModel,
    documentController: DocumentCameraController,
    pickImageRequest: Int = 0,
) {
    ScannerTheme {
        ScannerContent(
            viewModel = viewModel,
            controller = controller,
            documentViewModel = documentViewModel,
            documentController = documentController,
            pickImageRequest = pickImageRequest,
        )
    }
}

@Composable
private fun ScannerContent(
    viewModel: ScannerViewModel,
    controller: ScanCameraController,
    documentViewModel: DocumentScanViewModel,
    documentController: DocumentCameraController,
    pickImageRequest: Int = 0,
) {
    val palette = LocalScannerPalette.current
    val context = LocalContext.current
    val compactHeight = LocalConfiguration.current.screenHeightDp < 520
    val state by viewModel.state.collectAsStateWithLifecycle()
    val documentState by documentViewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val haptics = rememberScannerHaptics()
    var documentMode by remember { mutableStateOf(false) }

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
        ActivityResultContracts.PickMultipleVisualMedia(),
    ) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        val selected = uris.map { it.toString() }
        if (selected.size > ImageScanBatch.MAX_IMAGES) {
            viewModel.notify("单次最多识别 ${ImageScanBatch.MAX_IMAGES} 张，已取前 ${ImageScanBatch.MAX_IMAGES} 张")
        }
        viewModel.scanImages(selected)
    }
    val launchImagePicker = {
        imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    // 快捷方式/小组件请求相册识图时自动拉起照片选择器
    LaunchedEffect(pickImageRequest) {
        if (pickImageRequest > 0) launchImagePicker()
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
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message)
        }
    }

    val result = state.result
    // 识别成功反馈：系统确认触感 + 短提示音（失败时静默忽略，不影响结果展示）
    LaunchedEffect(result) {
        if (result != null) {
            haptics.confirm()
            playSuccessBeep()
        }
    }

    // 结果页退场动画期间保留最后一条结果
    var lastResult by remember { mutableStateOf<ScanResult?>(null) }
    SideEffect { if (result != null) lastResult = result }
    val shownResult = result ?: lastResult

    BackHandler(enabled = result != null) {
        viewModel.closeResult()
    }
    BackHandler(enabled = state.resultOptions.isNotEmpty()) {
        viewModel.dismissImageResults()
    }
    BackHandler(enabled = state.imageScanGroups.isNotEmpty()) {
        viewModel.dismissImageGroups()
    }
    BackHandler(enabled = state.scanningImage) {
        viewModel.cancelImageScan()
    }

    val cameraAccess = PermissionPolicy.hasCameraAccess(grants)
    val snackbarBottom by animateDpAsState(
        targetValue = when {
            result != null -> 92.dp
            compactHeight -> 88.dp
            else -> 132.dp
        },
        animationSpec = tween(ScannerMotion.MEDIUM_MS, easing = ScannerMotion.StandardEasing),
        label = "snackbarBottom",
    )

    Box(modifier = Modifier.fillMaxSize().background(palette.background)) {
        AnimatedContent(
            targetState = cameraAccess,
            transitionSpec = {
                (
                    fadeIn(tween(ScannerMotion.MEDIUM_MS, easing = ScannerMotion.StandardEasing)) +
                        scaleIn(
                            initialScale = 0.985f,
                            animationSpec = tween(ScannerMotion.SLOW_MS, easing = ScannerMotion.StandardEasing),
                        )
                    ) togetherWith
                    (
                        fadeOut(tween(ScannerMotion.FAST_MS, easing = ScannerMotion.StandardEasing)) +
                            scaleOut(
                                targetScale = 0.985f,
                                animationSpec = tween(ScannerMotion.FAST_MS, easing = ScannerMotion.StandardEasing),
                            )
                        )
            },
            label = "accessGate",
        ) { hasCamera ->
            if (!hasCamera) {
                PermissionScreen(
                    denied = denied,
                    onRequest = { permissionLauncher.launch(permissions) },
                    onOpenSettings = { openAppSettings(context) },
                    onPickImage = { launchImagePicker() },
                )
            } else if (documentMode) {
                DocumentScanScreen(
                    state = documentState,
                    controller = documentController,
                    viewModel = documentViewModel,
                    onBack = { documentMode = false },
                )
            } else {
                ScannerScreen(
                    state = state,
                    controller = controller,
                    viewModel = viewModel,
                    onPickImage = { launchImagePicker() },
                    onOpenDocumentScan = { documentMode = true },
                )
            }
        }

        AnimatedVisibility(
            visible = result != null && !state.continuousPreview && !documentMode,
            enter = fadeIn(tween(220, easing = ScannerMotion.StandardEasing)) +
                slideInVertically(tween(340, easing = ScannerMotion.EmphasizedEasing)) { full -> full / 12 },
            exit = fadeOut(tween(180, easing = ScannerMotion.StandardEasing)) +
                slideOutVertically(tween(260, easing = ScannerMotion.StandardEasing)) { full -> full / 16 },
            modifier = Modifier.fillMaxSize(),
        ) {
            val current = shownResult
            if (current != null) {
                ResultScreen(
                    result = current,
                    onBack = viewModel::closeResult,
                    onCopy = {
                        if (copyScanText(context, current.rawText)) {
                            viewModel.notify("已复制到剪贴板")
                        } else {
                            viewModel.notify("复制失败，请长按内容手动复制")
                        }
                    },
                    onCopyPassword = { password ->
                        if (copyScanText(context, password)) {
                            viewModel.notify("已复制 Wi-Fi 密码")
                        } else {
                            viewModel.notify("复制失败，请长按内容手动复制")
                        }
                    },
                    onOpenWifiSettings = {
                        if (!openWifiSettings(context)) viewModel.notify("无法打开 Wi-Fi 设置")
                    },
                    onSaveContact = { info ->
                        if (!saveContact(context, info)) viewModel.notify("没有可用的联系人应用")
                    },
                    onDial = { number ->
                        if (!dialNumber(context, number)) viewModel.notify("没有可用的拨号应用")
                    },
                    onSendSms = { info ->
                        if (!sendSms(context, info)) viewModel.notify("没有可用的短信应用")
                    },
                    onSendEmail = { info ->
                        if (!sendEmail(context, info)) viewModel.notify("没有可用的邮件应用")
                    },
                    onOpenLink = {
                        val url = current.webUrl
                        when {
                            url == null -> viewModel.notify("当前内容不是网页链接")
                            !openScanUrl(context, url) -> viewModel.notify("没有可用的浏览器打开此链接")
                        }
                    },
                    onShare = {
                        if (!shareScanText(context, current.shareText)) viewModel.notify("无法分享此内容")
                    },
                    onScanAgain = viewModel::closeResult,
                    alternatives = state.resultAlternatives,
                    onSelectAlternative = viewModel::switchResultAlternative,
                )
            }
        }

        // 连续扫码模式：轻提示，不遮挡取景，定时自动回到扫描
        AnimatedVisibility(
            visible = result != null && state.continuousPreview && !documentMode,
            enter = fadeIn(tween(180, easing = ScannerMotion.StandardEasing)) +
                slideInVertically(tween(300, easing = ScannerMotion.EmphasizedEasing)) { full -> full / 4 },
            exit = fadeOut(tween(140, easing = ScannerMotion.StandardEasing)) +
                slideOutVertically(tween(220, easing = ScannerMotion.StandardEasing)) { full -> full / 6 },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    bottom = if (compactHeight) 96.dp else 148.dp,
                ),
        ) {
            val current = shownResult
            if (current != null) {
                ContinuousResultBanner(
                    rawText = current.rawText,
                    batchCount = state.batchItems.size,
                    onDismiss = viewModel::closeResult,
                )
            }
        }

        // 一图多码：从候选结果中选择一条查看
        AnimatedVisibility(
            visible = state.resultOptions.isNotEmpty() && !documentMode,
            enter = fadeIn(tween(200, easing = ScannerMotion.StandardEasing)),
            exit = fadeOut(tween(ScannerMotion.FAST_MS, easing = ScannerMotion.StandardEasing)),
            modifier = Modifier.fillMaxSize(),
        ) {
            ResultSelectionSheet(
                options = state.resultOptions,
                onSelect = viewModel::selectImageResult,
                onDismiss = viewModel::dismissImageResults,
            )
        }

        // 多图识别结果：按图片分组展示，点选任意结果查看
        AnimatedVisibility(
            visible = state.imageScanGroups.isNotEmpty() && !documentMode,
            enter = fadeIn(tween(200, easing = ScannerMotion.StandardEasing)),
            exit = fadeOut(tween(ScannerMotion.FAST_MS, easing = ScannerMotion.StandardEasing)),
            modifier = Modifier.fillMaxSize(),
        ) {
            ImageScanBatchSheet(
                groups = state.imageScanGroups,
                onSelect = viewModel::selectImageGroupResult,
                onDismiss = viewModel::dismissImageGroups,
            )
        }

        AnimatedVisibility(
            visible = state.scanningImage && !documentMode,
            enter = fadeIn(tween(200, easing = ScannerMotion.StandardEasing)),
            exit = fadeOut(tween(ScannerMotion.FAST_MS)),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(palette.scrim),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    modifier = Modifier
                        .padding(horizontal = 32.dp)
                        .widthIn(max = 300.dp)
                        .fillMaxWidth()
                        .animateEnterExit(
                            enter = fadeIn(tween(220)) + scaleIn(
                                initialScale = 0.92f,
                                animationSpec = tween(280, easing = ScannerMotion.EmphasizedEasing),
                            ),
                            exit = fadeOut(tween(140)) + scaleOut(
                                targetScale = 0.96f,
                                animationSpec = tween(ScannerMotion.FAST_MS),
                            ),
                        )
                        .clip(ScannerShapes.Panel)
                        .background(palette.surfaceHigh)
                        .border(1.dp, palette.hairline, ScannerShapes.Panel)
                        .padding(horizontal = 24.dp, vertical = 26.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val transition = rememberInfiniteTransition(label = "imageScanPulse")
                    val pulse by transition.animateFloat(
                        initialValue = 0.92f,
                        targetValue = 1.05f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
                            repeatMode = RepeatMode.Reverse,
                        ),
                        label = "imageScanPulseValue",
                    )
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .graphicsLayer {
                                scaleX = pulse
                                scaleY = pulse
                            }
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(listOf(palette.accentSoft, palette.accentSoftEnd)),
                            )
                            .border(1.dp, palette.accent.copy(alpha = 0.16f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = ScannerIcons.Scan,
                            contentDescription = null,
                            modifier = Modifier.size(28.dp),
                            tint = palette.onAccentSoft,
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = if (state.imageScanTotal > 1) {
                            "正在识别图片 ${state.imageScanCompleted.coerceAtLeast(1)}/${state.imageScanTotal}"
                        } else {
                            "正在识别图片…"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.text,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "正在本机解码，请稍候",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.muted,
                    )
                    Spacer(Modifier.height(18.dp))
                    ScannerLoadingBar(
                        track = palette.track,
                        color = palette.accent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp),
                    )
                    Spacer(Modifier.height(16.dp))
                    ScannerPillButton(
                        text = "取消识别",
                        onClick = viewModel::cancelImageScan,
                        primary = false,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        if (!documentMode) {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(start = 16.dp, end = 16.dp, bottom = snackbarBottom),
            ) { data ->
                Snackbar(
                    snackbarData = data,
                    shape = ScannerShapes.Snackbar,
                    containerColor = palette.snackbar,
                    contentColor = palette.onSnackbar,
                    actionColor = palette.snackbarAction,
                    dismissActionContentColor = palette.muted,
                )
            }
        }
    }
}

@Composable
private fun ContinuousResultBanner(
    rawText: String,
    batchCount: Int,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .widthIn(max = 460.dp)
            .fillMaxWidth()
            .clip(ScannerShapes.Row)
            .pressClickable(pressedScale = 0.97f, onClick = onDismiss)
            .background(Color(0xF2242427))
            .border(1.dp, Color.White.copy(alpha = 0.16f), ScannerShapes.Row)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(PreviewColors.Accent),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = ScannerIcons.Check,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = PreviewColors.OnAccent,
            )
        }
        Spacer(Modifier.width(11.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "识别成功 · 已收集 $batchCount 个 · 即将继续扫码",
                style = MaterialTheme.typography.labelLarge,
                color = Color.White,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = rawText,
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.74f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = "点按继续",
            style = MaterialTheme.typography.labelSmall,
            color = PreviewColors.Accent,
        )
    }
}

private fun playSuccessBeep() {
    val tone = runCatching { ToneGenerator(AudioManager.STREAM_NOTIFICATION, 60) }.getOrNull() ?: return
    runCatching { tone.startTone(ToneGenerator.TONE_PROP_BEEP, 90) }
    Handler(Looper.getMainLooper()).postDelayed({ runCatching { tone.release() } }, 220)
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

/** 打开系统 Wi-Fi 面板（Android 10+）或 Wi-Fi 设置页；应用无权静默连接网络。 */
private fun openWifiSettings(context: Context): Boolean {
    val intents = buildList {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            add(Intent(Settings.Panel.ACTION_WIFI).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
        add(Intent(Settings.ACTION_WIFI_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
    return intents.any { intent -> runCatching { context.startActivity(intent) }.isSuccess }
}

/** 将解析出的联系人字段填入系统新建联系人页面（不直接写通讯录，无需额外权限）。 */
private fun saveContact(context: Context, info: ContactInfo): Boolean {
    val intent = Intent(ContactsContract.Intents.Insert.ACTION).apply {
        type = ContactsContract.RawContacts.CONTENT_TYPE
        info.name?.let { putExtra(ContactsContract.Intents.Insert.NAME, it) }
        info.primaryPhone?.let { putExtra(ContactsContract.Intents.Insert.PHONE, it) }
        info.primaryEmail?.let { putExtra(ContactsContract.Intents.Insert.EMAIL, it) }
        info.org?.let { putExtra(ContactsContract.Intents.Insert.COMPANY, it) }
        info.title?.let { putExtra(ContactsContract.Intents.Insert.JOB_TITLE, it) }
    }
    return runCatching { context.startActivity(intent) }.isSuccess
}

private fun dialNumber(context: Context, number: String): Boolean {
    val intent = Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", number, null))
    return runCatching { context.startActivity(intent) }.isSuccess
}

private fun sendSms(context: Context, info: SmsInfo): Boolean {
    val intent = Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", info.number, null)).apply {
        info.body?.let { putExtra("sms_body", it) }
    }
    return runCatching { context.startActivity(intent) }.isSuccess
}

private fun sendEmail(context: Context, info: EmailInfo): Boolean {
    val intent = Intent(Intent.ACTION_SENDTO, Uri.fromParts("mailto", info.address, null)).apply {
        info.subject?.let { putExtra(Intent.EXTRA_SUBJECT, it) }
        info.body?.let { putExtra(Intent.EXTRA_TEXT, it) }
    }
    return runCatching { context.startActivity(intent) }.isSuccess
}
