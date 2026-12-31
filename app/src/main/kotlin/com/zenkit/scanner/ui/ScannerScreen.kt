package com.zenkit.scanner.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.zenkit.scanner.camera.ScanCameraController
import com.zenkit.scanner.data.ScanHistoryExporter
import com.zenkit.scanner.domain.ScanHistoryExport
import com.zenkit.scanner.domain.ScanResult
import com.zenkit.scanner.ui.components.PreviewColors
import com.zenkit.scanner.ui.components.ScannerIcons
import com.zenkit.scanner.ui.components.ScannerMotion
import com.zenkit.scanner.ui.components.ScannerPillButton
import com.zenkit.scanner.ui.components.pressClickable
import com.zenkit.scanner.ui.theme.ScannerShapes
import kotlinx.coroutines.delay
import java.util.Locale

/**
 * 取景扫码页：CameraX 预览 + 中央取景框与往返扫描线 + 相册/手电筒操作。
 * 页面固定深色底（相机画面场景），不随系统浅色模式变化。
 */
@Composable
fun ScannerScreen(
    state: ScannerUiState,
    controller: ScanCameraController,
    viewModel: ScannerViewModel,
    onPickImage: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenDocumentScan: () -> Unit = {},
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val previewView = remember { PreviewView(context) }

    DisposableEffect(lifecycleOwner, previewView, controller) {
        controller.attach(lifecycleOwner, previewView)
        onDispose { controller.detach() }
    }

    // 错误卡片退场动画期间保留最后一条错误信息
    var lastError by remember { mutableStateOf<String?>(null) }
    SideEffect { state.cameraError?.let { lastError = it } }
    var showSettings by remember { mutableStateOf(false) }
    var showHistory by remember { mutableStateOf(false) }
    var showBatch by remember { mutableStateOf(false) }
    val sheetOpen = showSettings || showHistory || showBatch
    LaunchedEffect(sheetOpen) { viewModel.setSheetsOpen(sheetOpen) }
    DisposableEffect(Unit) { onDispose { viewModel.setSheetsOpen(false) } }
    BackHandler(enabled = showSettings) { showSettings = false }
    BackHandler(enabled = !showSettings && showHistory) { showHistory = false }
    BackHandler(enabled = !showSettings && !showHistory && showBatch) { showBatch = false }

    var pendingExport by remember { mutableStateOf<List<ScanResult>?>(null) }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(ScanHistoryExport.MIME_TYPE)) { uri ->
        val items = pendingExport
        pendingExport = null
        if (uri != null && items != null && items.isNotEmpty()) {
            val ok = ScanHistoryExporter.writeToUri(context, uri, items)
            viewModel.notify(if (ok) "已导出 ${items.size} 条历史记录" else "导出失败，请重试")
        }
    }

    // 点击对焦提示圈（锁定对焦与曝光期间保持显示，解除锁定时清除）
    var focusPoint by remember { mutableStateOf<Offset?>(null) }
    var focusNonce by remember { mutableIntStateOf(0) }
    LaunchedEffect(focusNonce) {
        if (focusPoint != null) {
            delay(720)
            if (!viewModel.state.value.focusLocked) focusPoint = null
        }
    }
    LaunchedEffect(state.focusLocked) {
        if (!state.focusLocked) focusPoint = null
    }
    val focusRingAlpha by animateFloatAsState(
        targetValue = if (focusPoint != null) 1f else 0f,
        animationSpec = tween(ScannerMotion.MEDIUM_MS),
        label = "focusRingAlpha",
    )

    val previewAlpha by animateFloatAsState(
        targetValue = if (state.cameraReady) 1f else 0f,
        animationSpec = tween(ScannerMotion.SLOW_MS, easing = ScannerMotion.StandardEasing),
        label = "previewAlpha",
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(PreviewColors.Backdrop),
    ) {
        val compact = maxHeight < 520.dp
        val side = if (compact) {
            minOf(maxWidth * 0.50f, maxHeight * 0.44f, 220.dp)
        } else {
            minOf(maxWidth * 0.74f, maxHeight * 0.46f, 280.dp)
        }
        val overlayOpen = state.result != null ||
            state.resultOptions.isNotEmpty() ||
            state.imageScanGroups.isNotEmpty()
        val scanningActive = state.cameraReady && !overlayOpen && !state.scanningImage && !sheetOpen
        val controlsEnabled = state.cameraError == null && !overlayOpen && !state.scanningImage
        val gestureEnabled = state.cameraReady && !overlayOpen && !state.scanningImage
        val zoomSliderVisible = state.cameraReady &&
            state.maxZoomRatio > 1.01f &&
            state.cameraError == null &&
            !overlayOpen &&
            !state.scanningImage &&
            !sheetOpen

        AndroidView(
            factory = { previewView },
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = previewAlpha }
                .pointerInput(gestureEnabled) {
                    if (!gestureEnabled) return@pointerInput
                    detectTransformGestures { _, _, zoom, _ ->
                        viewModel.setZoomRatio(viewModel.state.value.zoomRatio * zoom)
                    }
                }
                .pointerInput(gestureEnabled) {
                    if (!gestureEnabled) return@pointerInput
                    detectTapGestures(
                        onTap = { offset ->
                            if (size.width > 0 && size.height > 0) {
                                val wasLocked = viewModel.state.value.focusLocked
                                viewModel.focusAt(offset.x / size.width, offset.y / size.height)
                                if (!wasLocked) {
                                    focusPoint = offset
                                    focusNonce += 1
                                }
                            }
                        },
                        onLongPress = { offset ->
                            if (size.width > 0 && size.height > 0) {
                                viewModel.lockFocusAt(offset.x / size.width, offset.y / size.height)
                                focusPoint = offset
                                focusNonce += 1
                            }
                        },
                    )
                },
        )

        // 点击对焦 / 长按锁定提示圈
        focusPoint?.let { point ->
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                    color = PreviewColors.Accent.copy(alpha = focusRingAlpha),
                    radius = 26.dp.toPx(),
                    center = point,
                    style = Stroke(width = 2.dp.toPx()),
                )
                drawCircle(
                    color = PreviewColors.Accent.copy(alpha = focusRingAlpha * 0.5f),
                    radius = 4.dp.toPx(),
                    center = point,
                )
            }
        }

        ScanOverlay(
            side = side,
            active = scanningActive,
            modifier = Modifier.fillMaxSize(),
        )

        // 顶部标题区
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xE6000000), Color(0x80000000), Color.Transparent),
                    ),
                )
                .statusBarsPadding()
                .padding(
                    start = 22.dp,
                    end = 22.dp,
                    top = if (compact) 6.dp else 14.dp,
                    bottom = if (compact) 12.dp else 24.dp,
                ),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "扫一扫",
                    style = if (compact) {
                        MaterialTheme.typography.titleLarge
                    } else {
                        MaterialTheme.typography.headlineLarge
                    },
                    color = Color.White,
                )
                Spacer(Modifier.weight(1f))
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.12f))
                        .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                        .pressClickable(pressedScale = 0.92f, onClick = { showHistory = true }),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = ScannerIcons.History,
                        contentDescription = "扫描历史",
                        modifier = Modifier.size(19.dp),
                        tint = Color.White.copy(alpha = 0.92f),
                    )
                }
                Spacer(Modifier.width(10.dp))
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.12f))
                        .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                        .pressClickable(pressedScale = 0.92f, onClick = { showSettings = true }),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = ScannerIcons.Settings,
                        contentDescription = "扫描设置",
                        modifier = Modifier.size(19.dp),
                        tint = Color.White.copy(alpha = 0.92f),
                    )
                }
                Spacer(Modifier.width(10.dp))
                AnimatedVisibility(
                    visible = state.cameraError == null,
                    enter = fadeIn(tween(ScannerMotion.MEDIUM_MS, easing = ScannerMotion.StandardEasing)),
                    exit = fadeOut(tween(ScannerMotion.FAST_MS)),
                ) {
                    ScannerStatusChip(ready = state.cameraReady, scanning = scanningActive)
                }
            }
            if (!compact) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "扫描二维码或条形码，也支持从相册选图识别",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.78f),
                )
            }
        }

        // 变焦倍率提示
        AnimatedVisibility(
            visible = state.zoomRatio > 1.01f,
            enter = fadeIn(tween(ScannerMotion.FAST_MS)),
            exit = fadeOut(tween(ScannerMotion.FAST_MS)),
            modifier = Modifier
                .align(Alignment.Center)
                .offset(y = -(side / 2) - if (compact) 16.dp else 30.dp),
        ) {
            Text(
                text = String.format(Locale.US, "%.1f×", state.zoomRatio),
                style = MaterialTheme.typography.labelMedium,
                color = Color.White,
                modifier = Modifier
                    .clip(ScannerShapes.Pill)
                    .background(Color(0x99000000))
                    .border(1.dp, Color.White.copy(alpha = 0.14f), ScannerShapes.Pill)
                    .padding(horizontal = 11.dp, vertical = 5.dp),
            )
        }

        // 取景框下方提示 / 相机启动中
        AnimatedVisibility(
            visible = state.cameraError == null,
            enter = fadeIn(tween(ScannerMotion.MEDIUM_MS, easing = ScannerMotion.StandardEasing)),
            exit = fadeOut(tween(ScannerMotion.FAST_MS)),
            modifier = Modifier
                .align(Alignment.Center)
                .offset(y = side / 2 + if (compact) 16.dp else 30.dp),
        ) {
            AnimatedContent(
                targetState = state.cameraReady,
                transitionSpec = {
                    fadeIn(tween(ScannerMotion.MEDIUM_MS, easing = ScannerMotion.StandardEasing)) togetherWith
                        fadeOut(tween(ScannerMotion.FAST_MS))
                },
                label = "hint",
            ) { ready ->
                Row(
                    modifier = Modifier
                        .clip(ScannerShapes.Pill)
                        .background(Color(0x59000000))
                        .border(1.dp, Color.White.copy(alpha = 0.10f), ScannerShapes.Pill)
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (ready) {
                        Icon(
                            imageVector = ScannerIcons.Scan,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = PreviewColors.Accent,
                        )
                    } else {
                        CircularProgressIndicator(
                            modifier = Modifier.size(13.dp),
                            color = PreviewColors.Accent,
                            strokeWidth = 2.dp,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = when {
                            !ready -> "正在打开相机…"
                            state.focusLocked -> "已锁定对焦与曝光，点击画面解除"
                            else -> "将二维码或条形码放入框内，长按锁定对焦"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.9f),
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }

        // 底部操作区渐变衬底
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(if (compact) 116.dp else 180.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color(0x99000000), Color(0xD9000000)),
                    ),
                ),
        )

        // 底部操作：变焦滑块 + 相册 / 手电筒
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(
                    horizontal = if (compact) 18.dp else 26.dp,
                    vertical = if (compact) 12.dp else 30.dp,
                ),
        ) {
            AnimatedVisibility(
                visible = zoomSliderVisible,
                enter = fadeIn(tween(ScannerMotion.MEDIUM_MS, easing = ScannerMotion.StandardEasing)),
                exit = fadeOut(tween(ScannerMotion.FAST_MS)),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(ScannerShapes.Pill)
                        .background(Color(0x66000000))
                        .border(1.dp, Color.White.copy(alpha = 0.12f), ScannerShapes.Pill)
                        .padding(horizontal = 12.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "1×",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.78f),
                    )
                    Slider(
                        value = state.zoomRatio.coerceIn(1f, state.maxZoomRatio.coerceAtLeast(1f)),
                        onValueChange = viewModel::setZoomRatio,
                        valueRange = 1f..state.maxZoomRatio.coerceAtLeast(1f),
                        colors = SliderDefaults.colors(
                            thumbColor = PreviewColors.Accent,
                            activeTrackColor = PreviewColors.Accent,
                            inactiveTrackColor = Color.White.copy(alpha = 0.26f),
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 8.dp),
                    )
                    Text(
                        text = String.format(Locale.US, "%.1f×", state.maxZoomRatio.coerceAtLeast(1f)),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.78f),
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RoundControl(
                    icon = ScannerIcons.Document,
                    label = "文档扫描",
                    active = false,
                    enabled = controlsEnabled,
                    compact = compact,
                    onClick = onOpenDocumentScan,
                )
                RoundControl(
                    icon = ScannerIcons.Album,
                    label = "相册",
                    active = false,
                    enabled = controlsEnabled,
                    compact = compact,
                    onClick = onPickImage,
                )
                RoundControl(
                    icon = if (state.torchOn) ScannerIcons.FlashOn else ScannerIcons.FlashOff,
                    label = when {
                        !state.hasFlashUnit -> "无闪光灯"
                        state.torchOn -> "手电筒 · 开"
                        else -> "手电筒"
                    },
                    active = state.torchOn,
                    enabled = controlsEnabled && state.cameraReady && state.hasFlashUnit,
                    compact = compact,
                    onClick = viewModel::toggleTorch,
                )
                if (state.batchItems.isNotEmpty()) {
                    RoundControl(
                        icon = ScannerIcons.Copy,
                        label = "批量 ${state.batchItems.size}",
                        active = false,
                        enabled = controlsEnabled,
                        compact = compact,
                        onClick = { showBatch = true },
                    )
                }
            }
            if (state.cameraReady && !state.hasFlashUnit) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "当前设备无闪光灯，手电筒不可用",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.62f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        // 相机不可用错误卡片
        AnimatedVisibility(
            visible = state.cameraError != null,
            enter = fadeIn(tween(ScannerMotion.MEDIUM_MS, easing = ScannerMotion.StandardEasing)),
            exit = fadeOut(tween(ScannerMotion.FAST_MS)),
            modifier = Modifier.fillMaxSize(),
        ) {
            val message = state.cameraError ?: lastError ?: "无法打开相机"
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xD9000000)),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    modifier = Modifier
                        .padding(horizontal = 28.dp)
                        .widthIn(max = 320.dp)
                        .fillMaxWidth()
                        .animateEnterExit(
                            enter = fadeIn(tween(ScannerMotion.MEDIUM_MS)) + scaleIn(
                                initialScale = 0.92f,
                                animationSpec = tween(
                                    durationMillis = ScannerMotion.MEDIUM_MS,
                                    easing = ScannerMotion.EmphasizedEasing,
                                ),
                            ),
                            exit = fadeOut(tween(ScannerMotion.FAST_MS)) + scaleOut(
                                targetScale = 0.96f,
                                animationSpec = tween(ScannerMotion.FAST_MS),
                            ),
                        )
                        .clip(ScannerShapes.Panel)
                        .background(PreviewColors.Card)
                        .border(1.dp, PreviewColors.CardHairline, ScannerShapes.Panel)
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF3D2523)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = ScannerIcons.Alert,
                            contentDescription = null,
                            modifier = Modifier.size(30.dp),
                            tint = Color(0xFFFFA199),
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = "相机暂时不可用",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFFC7C7CC),
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(20.dp))
                    ScannerPillButton(
                        text = "重试",
                        icon = ScannerIcons.Refresh,
                        onClick = viewModel::retryCamera,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .clip(ScannerShapes.Pill)
                            .pressClickable(pressedScale = 0.94f, onClick = onPickImage)
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = ScannerIcons.Album,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = PreviewColors.Accent,
                        )
                        Spacer(Modifier.width(7.dp))
                        Text(
                            text = "从相册选择图片",
                            style = MaterialTheme.typography.labelLarge,
                            color = PreviewColors.Accent,
                        )
                    }
                }
            }
        }

        // 扫描设置面板
        AnimatedVisibility(
            visible = showSettings,
            enter = fadeIn(tween(200, easing = ScannerMotion.StandardEasing)) +
                slideInVertically(tween(320, easing = ScannerMotion.EmphasizedEasing)) { full -> full / 8 },
            exit = fadeOut(tween(160, easing = ScannerMotion.StandardEasing)) +
                slideOutVertically(tween(240, easing = ScannerMotion.StandardEasing)) { full -> full / 10 },
        ) {
            ScannerSettingsSheet(
                settings = state.settings,
                onSettingsChange = viewModel::updateSettings,
                onDismiss = { showSettings = false },
            )
        }

        // 扫描历史面板
        AnimatedVisibility(
            visible = showHistory,
            enter = fadeIn(tween(200, easing = ScannerMotion.StandardEasing)) +
                slideInVertically(tween(320, easing = ScannerMotion.EmphasizedEasing)) { full -> full / 8 },
            exit = fadeOut(tween(160, easing = ScannerMotion.StandardEasing)) +
                slideOutVertically(tween(240, easing = ScannerMotion.StandardEasing)) { full -> full / 10 },
        ) {
            ScanHistorySheet(
                history = state.history,
                onSelect = { item ->
                    showHistory = false
                    viewModel.openHistory(item)
                },
                onExport = {
                    if (state.history.isNotEmpty()) {
                        pendingExport = state.history
                        val launched = runCatching {
                            exportLauncher.launch(ScanHistoryExport.fileName(System.currentTimeMillis()))
                        }.isSuccess
                        if (!launched) {
                            pendingExport = null
                            viewModel.notify("无法打开文件保存位置")
                        }
                    }
                },
                onShare = {
                    if (!ScanHistoryExporter.shareCsv(context, state.history)) {
                        viewModel.notify("无法分享历史记录")
                    }
                },
                onClear = viewModel::clearHistory,
                onDismiss = { showHistory = false },
            )
        }

        // 批量扫描结果面板
        AnimatedVisibility(
            visible = showBatch,
            enter = fadeIn(tween(200, easing = ScannerMotion.StandardEasing)) +
                slideInVertically(tween(320, easing = ScannerMotion.EmphasizedEasing)) { full -> full / 8 },
            exit = fadeOut(tween(160, easing = ScannerMotion.StandardEasing)) +
                slideOutVertically(tween(240, easing = ScannerMotion.StandardEasing)) { full -> full / 10 },
        ) {
            BatchScanSheet(
                items = state.batchItems,
                onSelect = { item ->
                    showBatch = false
                    viewModel.openHistory(item)
                },
                onCopy = { item ->
                    if (copyScanText(context, item.rawText)) {
                        viewModel.notify("已复制到剪贴板")
                    } else {
                        viewModel.notify("复制失败，请长按内容手动复制")
                    }
                },
                onOpenLink = { item ->
                    val url = item.webUrl
                    when {
                        url == null -> viewModel.notify("当前内容不是网页链接")
                        !openScanUrl(context, url) -> viewModel.notify("没有可用的浏览器打开此链接")
                    }
                },
                onShare = { item ->
                    if (!shareScanText(context, item.shareText)) viewModel.notify("无法分享此内容")
                },
                onClear = viewModel::clearBatch,
                onDismiss = { showBatch = false },
            )
        }
    }
}

@Composable
private fun ScannerStatusChip(
    ready: Boolean,
    scanning: Boolean,
    modifier: Modifier = Modifier,
) {
    val label = when {
        !ready -> "启动中"
        scanning -> "扫描中"
        else -> "已暂停"
    }
    val transition = rememberInfiniteTransition(label = "statusPulse")
    val pulse by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "statusPulseAlpha",
    )
    val dotAlpha = if (scanning) pulse else if (ready) 0.55f else 0.8f
    Row(
        modifier = modifier
            .clip(ScannerShapes.Pill)
            .background(if (scanning) Color(0x33FF9A45) else Color.White.copy(alpha = 0.12f))
            .border(1.dp, Color.White.copy(alpha = 0.16f), ScannerShapes.Pill)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .graphicsLayer { alpha = dotAlpha }
                .clip(CircleShape)
                .background(if (scanning) PreviewColors.Accent else Color.White),
        )
        Spacer(Modifier.width(6.dp))
        AnimatedContent(
            targetState = label,
            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
            label = "statusLabel",
        ) { text ->
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.92f),
            )
        }
    }
}

@Composable
private fun RoundControl(
    icon: ImageVector,
    label: String,
    active: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    compact: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val background by animateColorAsState(
        targetValue = if (active) PreviewColors.Accent else Color.White.copy(alpha = 0.16f),
        animationSpec = tween(ScannerMotion.MEDIUM_MS, easing = ScannerMotion.StandardEasing),
        label = "roundControlBg",
    )
    val borderColor by animateColorAsState(
        targetValue = if (active) PreviewColors.Accent else Color.White.copy(alpha = 0.22f),
        animationSpec = tween(ScannerMotion.MEDIUM_MS, easing = ScannerMotion.StandardEasing),
        label = "roundControlBorder",
    )
    val iconTint = when {
        active -> PreviewColors.OnAccent
        enabled -> Color.White
        else -> Color.White.copy(alpha = 0.38f)
    }
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        val buttonSize = if (compact) 46.dp else 58.dp
        Box(
            modifier = Modifier
                .size(buttonSize)
                .clip(CircleShape)
                .pressClickable(enabled = enabled, pressedScale = 0.90f, onClick = onClick)
                .background(background)
                .border(1.dp, borderColor, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                modifier = Modifier.size(if (compact) 22.dp else 27.dp),
                tint = iconTint,
            )
        }
        Spacer(Modifier.height(if (compact) 4.dp else 8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = if (enabled) 0.9f else 0.45f),
        )
    }
}

@Composable
private fun ScanOverlay(
    side: androidx.compose.ui.unit.Dp,
    active: Boolean,
    modifier: Modifier = Modifier,
) {
    val progress = if (active) {
        val transition = rememberInfiniteTransition(label = "scanLine")
        val animated by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2000, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "scanLineProgress",
        )
        animated
    } else {
        0.5f
    }

    Canvas(modifier = modifier) {
        val frameSide = side.toPx()
        val left = (size.width - frameSide) / 2f
        val top = (size.height - frameSide) / 2f
        val radius = 24.dp.toPx()
        val framePath = Path().apply {
            addRoundRect(RoundRect(Rect(left, top, left + frameSide, top + frameSide), CornerRadius(radius)))
        }

        // 框外暗色遮罩（EvenOdd 挖空取景框）
        val dim = Path().apply {
            fillType = PathFillType.EvenOdd
            addRect(Rect(0f, 0f, size.width, size.height))
            addPath(framePath)
        }
        drawPath(dim, Color(0xA6000000))

        // 取景框细边线
        drawPath(
            path = framePath,
            color = Color(0x38FFFFFF),
            style = Stroke(width = 1.dp.toPx()),
        )

        // 四角橙色圆角括号
        val corner = 30.dp.toPx()
        val stroke = 4.dp.toPx()
        val cap = StrokeCap.Round
        val right = left + frameSide
        val bottom = top + frameSide
        drawLine(PreviewColors.Accent, Offset(left, top + corner), Offset(left, top), stroke, cap = cap)
        drawLine(PreviewColors.Accent, Offset(left, top), Offset(left + corner, top), stroke, cap = cap)
        drawLine(PreviewColors.Accent, Offset(right - corner, top), Offset(right, top), stroke, cap = cap)
        drawLine(PreviewColors.Accent, Offset(right, top), Offset(right, top + corner), stroke, cap = cap)
        drawLine(PreviewColors.Accent, Offset(right, bottom - corner), Offset(right, bottom), stroke, cap = cap)
        drawLine(PreviewColors.Accent, Offset(right, bottom), Offset(right - corner, bottom), stroke, cap = cap)
        drawLine(PreviewColors.Accent, Offset(left + corner, bottom), Offset(left, bottom), stroke, cap = cap)
        drawLine(PreviewColors.Accent, Offset(left, bottom), Offset(left, bottom - corner), stroke, cap = cap)

        // 往返扫描线 + 上方拖尾光晕
        val lineY = top + 14.dp.toPx() + (frameSide - 28.dp.toPx()) * progress
        val glowHeight = 34.dp.toPx()
        val glowInset = 18.dp.toPx()
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(PreviewColors.Accent.copy(alpha = 0f), PreviewColors.Accent.copy(alpha = 0.24f)),
                startY = lineY - glowHeight,
                endY = lineY,
            ),
            topLeft = Offset(left + glowInset, lineY - glowHeight),
            size = Size(frameSide - glowInset * 2, glowHeight),
        )
        drawLine(
            color = PreviewColors.Accent,
            start = Offset(left + 20.dp.toPx(), lineY),
            end = Offset(right - 20.dp.toPx(), lineY),
            strokeWidth = 2.5.dp.toPx(),
            cap = cap,
        )
    }
}
