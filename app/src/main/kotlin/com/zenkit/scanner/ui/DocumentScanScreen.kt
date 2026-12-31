package com.zenkit.scanner.ui

import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.zenkit.scanner.camera.DocumentCameraController
import com.zenkit.scanner.data.DocumentImageProcessor
import com.zenkit.scanner.data.DocumentPdfSafWriter
import com.zenkit.scanner.data.PDF_MIME_TYPE
import com.zenkit.scanner.domain.DocumentEnhancement
import com.zenkit.scanner.domain.DocumentPdfLayout
import com.zenkit.scanner.domain.DocumentPoint
import com.zenkit.scanner.domain.DocumentQuad
import com.zenkit.scanner.ui.components.PreviewColors
import com.zenkit.scanner.ui.components.ScannerIcons
import com.zenkit.scanner.ui.components.ScannerMotion
import com.zenkit.scanner.ui.components.ScannerPillButton
import com.zenkit.scanner.ui.components.pressClickable
import com.zenkit.scanner.ui.theme.LocalScannerPalette
import com.zenkit.scanner.ui.theme.ScannerShapes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * 文档扫描页：CameraX 取景连续拍摄，拍完进入四角拖拽校正（可自动识别边缘近似），
 * 确认后加入页面列表；底部支持缩略图选择、前移/后移/删除/重拍/编辑、旋转与批量增强。
 * 页面固定深色相机底色，不随系统深浅色变化。
 */
@Composable
fun DocumentScanScreen(
    state: DocumentScanUiState,
    controller: DocumentCameraController,
    viewModel: DocumentScanViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val previewView = remember { PreviewView(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    DisposableEffect(lifecycleOwner, previewView, controller) {
        controller.attach(lifecycleOwner, previewView)
        onDispose { controller.detach() }
    }

    // API 26–28 下载目录回退：SAF CreateDocument 写入 PDF 字节
    var activeSafRequest by remember { mutableStateOf<SafExportRequest?>(null) }
    val safLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(PDF_MIME_TYPE),
    ) { uri ->
        val request = activeSafRequest
        activeSafRequest = null
        if (request != null) {
            val written = uri != null && DocumentPdfSafWriter.writeToUri(context, uri, request.pdf)
            viewModel.finishSafExport(written, request.suggestedName)
        }
    }
    LaunchedEffect(state.safRequest) {
        val request = state.safRequest
        if (request != null && activeSafRequest == null) {
            activeSafRequest = request
            val launched = runCatching { safLauncher.launch(request.suggestedName) }.isSuccess
            if (!launched) {
                activeSafRequest = null
                viewModel.finishSafExport(false, request.suggestedName)
            }
        }
    }

    // 导出对话框是独立窗口，打开期间提示信息改为在对话框内展示，避免 Snackbar 被遮挡
    LaunchedEffect(state.message, state.showExport) {
        val message = state.message
        if (message != null && !state.showExport) {
            viewModel.consumeMessage()
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message)
        }
    }

    BackHandler(enabled = true) {
        when {
            state.pending != null && !state.busy -> viewModel.cancelPending()
            state.pending == null && !state.busy -> onBack()
        }
    }

    val previewAlpha = if (state.cameraReady) 1f else 0f
    val pending = state.pending

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(PreviewColors.Backdrop),
    ) {
        AndroidView(
            factory = { previewView },
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = previewAlpha },
        )

        // 顶部标题栏
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(listOf(Color(0xE6000000), Color(0x80000000), Color.Transparent)),
                )
                .statusBarsPadding()
                .padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CircleIconButton(
                icon = ScannerIcons.Back,
                contentDescription = "返回扫一扫",
                enabled = pending == null && !state.busy,
                onClick = onBack,
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "文档扫描",
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                )
                Text(
                    text = if (state.pages.isEmpty()) "连续拍摄，多页合成 PDF" else "已拍 ${state.pages.size} 页 · 可继续加页",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.75f),
                )
            }
            CircleIconButton(
                icon = if (state.torchOn) ScannerIcons.FlashOn else ScannerIcons.FlashOff,
                contentDescription = if (state.torchOn) "关闭手电筒" else "打开手电筒",
                enabled = state.cameraReady && state.hasFlashUnit && state.cameraError == null,
                active = state.torchOn,
                onClick = viewModel::toggleTorch,
            )
        }

        // 相机状态提示
        if (pending == null && state.cameraError == null) {
            if (state.cameraReady) {
                if (state.pages.isEmpty()) {
                    CenterHintPill(
                        icon = ScannerIcons.Document,
                        text = "将文档放入画面，点击快门开始拍摄",
                        modifier = Modifier.align(Alignment.Center),
                    )
                }
            } else {
                Row(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .clip(ScannerShapes.Pill)
                        .background(Color(0x59000000))
                        .border(1.dp, Color.White.copy(alpha = 0.10f), ScannerShapes.Pill)
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(13.dp),
                        color = PreviewColors.Accent,
                        strokeWidth = 2.dp,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "正在打开相机…",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.9f),
                    )
                }
            }
        }

        // 底部操作区（四角编辑时不显示）
        if (pending == null) {
            DocumentBottomPanel(
                state = state,
                viewModel = viewModel,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }

        // 相机不可用错误卡片
        AnimatedVisibility(
            visible = state.cameraError != null && pending == null,
            enter = fadeIn(tween(ScannerMotion.MEDIUM_MS)),
            exit = fadeOut(tween(ScannerMotion.FAST_MS)),
            modifier = Modifier.fillMaxSize(),
        ) {
            val message = state.cameraError ?: "无法打开相机"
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
                            .pressClickable(pressedScale = 0.94f, onClick = onBack)
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "返回扫一扫",
                            style = MaterialTheme.typography.labelLarge,
                            color = PreviewColors.Accent,
                        )
                    }
                }
            }
        }

        // 四角编辑覆盖层
        if (pending != null) {
            PendingEditor(
                pending = pending,
                totalPages = state.pages.size,
                busy = state.busy,
                onCornerChange = viewModel::updatePendingCorner,
                onAutoDetect = viewModel::autoDetectPending,
                onReset = viewModel::resetPendingCorners,
                onRotate = viewModel::rotatePending,
                onCancel = viewModel::cancelPending,
                onConfirm = viewModel::confirmPending,
                modifier = Modifier.fillMaxSize(),
            )
        }

        // 批量处理遮罩
        if (state.busy && pending == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x66000000))
                    .pointerInput(Unit) { detectTapGestures { } },
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    modifier = Modifier
                        .clip(ScannerShapes.Pill)
                        .background(Color(0xEE1D1D1F))
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        color = PreviewColors.Accent,
                        strokeWidth = 2.dp,
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = state.busyLabel ?: "处理中…",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                    )
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    bottom = if (pending != null) 104.dp else if (state.pages.isEmpty()) 132.dp else 236.dp,
                ),
        ) { data ->
            Snackbar(
                snackbarData = data,
                shape = ScannerShapes.Snackbar,
                containerColor = Color(0xF226282B),
                contentColor = Color.White,
                actionColor = PreviewColors.Accent,
                dismissActionContentColor = Color.White.copy(alpha = 0.6f),
            )
        }

        if (state.showExport) {
            ExportPdfDialog(state = state, viewModel = viewModel)
        }
    }
}

@Composable
private fun DocumentBottomPanel(
    state: DocumentScanUiState,
    viewModel: DocumentScanViewModel,
    modifier: Modifier = Modifier,
) {
    val selected = state.selectedPage
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC000000), Color(0xF2000000))),
            )
            .navigationBarsPadding()
            .padding(start = 12.dp, end = 12.dp, top = 22.dp, bottom = 14.dp),
    ) {
        if (state.pages.isNotEmpty()) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(horizontal = 4.dp),
            ) {
                itemsIndexed(state.pages, key = { _, page -> page.id }) { index, page ->
                    PageThumbnail(
                        index = index,
                        thumbnail = state.thumbnails[page.id],
                        selected = page.id == selected?.id,
                        onClick = { viewModel.selectPage(page.id) },
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
        }
        if (selected != null) {
            val index = state.selectedIndex
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ActionChip("前移", enabled = index > 0 && !state.busy) { viewModel.moveSelected(-1) }
                ActionChip("后移", enabled = index < state.pages.lastIndex && !state.busy) { viewModel.moveSelected(1) }
                ActionChip("旋转", enabled = !state.busy) { viewModel.rotateSelected() }
                ActionChip("自动裁边", enabled = !state.busy) { viewModel.autoCropSelected() }
                ActionChip("编辑", enabled = !state.busy) { viewModel.editSelected() }
                ActionChip("重拍", enabled = state.cameraReady && !state.capturing && !state.busy) {
                    viewModel.retakeSelected()
                }
                ActionChip("删除", enabled = !state.busy, danger = true) { viewModel.removeSelected() }
            }
            Spacer(Modifier.height(8.dp))
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "增强",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.7f),
            )
            DocumentEnhancement.entries.forEach { mode ->
                ActionChip(
                    label = mode.label,
                    enabled = !state.busy,
                    selected = state.enhancement == mode,
                    onClick = { viewModel.applyEnhancement(mode) },
                )
            }
            ActionChip("全部旋转", enabled = state.pages.isNotEmpty() && !state.busy) { viewModel.rotateAll() }
            ActionChip("全部裁边", enabled = state.pages.isNotEmpty() && !state.busy) { viewModel.autoCropAll() }
        }
        Spacer(Modifier.height(14.dp))
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            DocumentShutterButton(
                enabled = state.cameraReady && state.cameraError == null && !state.capturing && !state.busy,
                capturing = state.capturing,
                onClick = viewModel::capturePage,
            )
            if (state.pages.isNotEmpty()) {
                ActionChip(
                    label = "导出 PDF",
                    enabled = !state.busy && !state.capturing,
                    selected = true,
                    onClick = viewModel::openExportDialog,
                    modifier = Modifier.align(Alignment.CenterEnd),
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = if (state.capturing) "正在拍摄…" else "点击拍摄并加页",
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.72f),
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun CenterHintPill(
    icon: ImageVector,
    text: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(ScannerShapes.Pill)
            .background(Color(0x66000000))
            .border(1.dp, Color.White.copy(alpha = 0.12f), ScannerShapes.Pill)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
            tint = PreviewColors.Accent,
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = Color.White.copy(alpha = 0.9f),
        )
    }
}

@Composable
private fun CircleIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    active: Boolean = false,
) {
    val background = if (active) PreviewColors.Accent else Color.White.copy(alpha = 0.12f)
    val tint = when {
        active -> PreviewColors.OnAccent
        enabled -> Color.White.copy(alpha = 0.92f)
        else -> Color.White.copy(alpha = 0.38f)
    }
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .pressClickable(enabled = enabled, pressedScale = 0.92f, onClick = onClick)
            .background(background)
            .border(1.dp, if (active) PreviewColors.Accent else Color.White.copy(alpha = 0.16f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            modifier = Modifier.size(20.dp),
            tint = tint,
        )
    }
}

@Composable
private fun ActionChip(
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    selected: Boolean = false,
    danger: Boolean = false,
    onClick: () -> Unit,
) {
    val background = when {
        selected -> PreviewColors.Accent
        danger -> Color(0x33FF6B61)
        else -> Color.White.copy(alpha = 0.14f)
    }
    val content = when {
        !enabled -> Color.White.copy(alpha = 0.35f)
        selected -> PreviewColors.OnAccent
        danger -> Color(0xFFFFA199)
        else -> Color.White.copy(alpha = 0.92f)
    }
    val border = if (selected) PreviewColors.Accent else Color.White.copy(alpha = 0.18f)
    Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        color = content,
        maxLines = 1,
        modifier = modifier
            .clip(ScannerShapes.Pill)
            .pressClickable(enabled = enabled, pressedScale = 0.92f, onClick = onClick)
            .background(background)
            .border(1.dp, border, ScannerShapes.Pill)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    )
}

@Composable
private fun ExportPdfDialog(
    state: DocumentScanUiState,
    viewModel: DocumentScanViewModel,
) {
    val palette = LocalScannerPalette.current
    Dialog(
        onDismissRequest = viewModel::dismissExportDialog,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 22.dp)
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .clip(ScannerShapes.Panel)
                .background(palette.surfaceHigh)
                .border(1.dp, palette.hairline, ScannerShapes.Panel)
                .verticalScroll(rememberScrollState())
                .padding(22.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "导出 PDF",
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.text,
                    )
                    Text(
                        text = "共 ${state.pages.size} 页 · 重名会自动加序号",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.muted,
                    )
                }
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .pressClickable(enabled = !state.busy, pressedScale = 0.92f, onClick = viewModel::dismissExportDialog)
                        .background(palette.surfaceAlt),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = ScannerIcons.Close,
                        contentDescription = "关闭导出面板",
                        modifier = Modifier.size(18.dp),
                        tint = palette.muted,
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Text(
                text = "文件名",
                style = MaterialTheme.typography.labelMedium,
                color = palette.muted,
            )
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = state.exportName,
                onValueChange = viewModel::updateExportName,
                singleLine = true,
                enabled = !state.busy,
                textStyle = MaterialTheme.typography.bodyMedium,
                shape = ScannerShapes.Control,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(14.dp))
            Text(
                text = "页面尺寸",
                style = MaterialTheme.typography.labelMedium,
                color = palette.muted,
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DocumentPdfLayout.entries.forEach { layout ->
                    ExportOptionChip(
                        label = layout.label,
                        selected = state.exportLayout == layout,
                        enabled = !state.busy,
                        onClick = { viewModel.setExportLayout(layout) },
                    )
                }
            }
            if (state.exportedFile != null) {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "当前文件：${state.exportedFile}",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.muted,
                )
            }
            if (state.busy || state.message != null) {
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(ScannerShapes.Row)
                        .background(palette.accentSoft)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (state.busy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            color = palette.accent,
                            strokeWidth = 2.dp,
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(
                        text = if (state.busy) state.busyLabel ?: "处理中…" else state.message.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.onAccentSoft,
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            ScannerPillButton(
                text = "保存到应用目录",
                icon = ScannerIcons.Document,
                enabled = !state.busy,
                onClick = viewModel::exportToAppDir,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            ScannerPillButton(
                text = "保存到下载目录",
                icon = ScannerIcons.Download,
                primary = false,
                enabled = !state.busy,
                onClick = viewModel::exportToDownloads,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            ScannerPillButton(
                text = "分享 PDF",
                icon = ScannerIcons.Share,
                primary = false,
                enabled = !state.busy,
                onClick = viewModel::shareExportedPdf,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            ScannerPillButton(
                text = "用其他应用打开",
                icon = ScannerIcons.OpenLink,
                primary = false,
                enabled = !state.busy,
                onClick = viewModel::openExportedPdf,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(14.dp))
            Text(
                text = "保存到下载目录后，documents 可在「内部存储 / Download」中检索到该 PDF。" +
                    "「用其他应用打开」通过 FileProvider 把文件交给系统 PDF 阅读器或分享目标；" +
                    "documents 未注册 PDF 外部打开入口。",
                style = MaterialTheme.typography.bodySmall,
                color = palette.muted,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "关闭",
                style = MaterialTheme.typography.labelLarge,
                color = palette.accentText,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .clip(ScannerShapes.Pill)
                    .pressClickable(enabled = !state.busy, pressedScale = 0.94f, onClick = viewModel::dismissExportDialog)
                    .padding(horizontal = 20.dp, vertical = 10.dp),
            )
        }
    }
}

@Composable
private fun ExportOptionChip(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val palette = LocalScannerPalette.current
    val background = if (selected) palette.accent else palette.surfaceAlt
    val content = when {
        !enabled -> palette.muted
        selected -> palette.onAccent
        else -> palette.text
    }
    Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        color = content,
        maxLines = 1,
        modifier = Modifier
            .clip(ScannerShapes.Pill)
            .pressClickable(enabled = enabled, pressedScale = 0.92f, onClick = onClick)
            .background(background)
            .border(1.dp, if (selected) palette.accent else palette.hairline, ScannerShapes.Pill)
            .padding(horizontal = 14.dp, vertical = 9.dp),
    )
}

@Composable
private fun DocumentShutterButton(
    enabled: Boolean,
    capturing: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(76.dp)
            .clip(CircleShape)
            .pressClickable(enabled = enabled, pressedScale = 0.92f, onClick = onClick)
            .background(Color.White.copy(alpha = if (enabled) 0.22f else 0.08f))
            .border(3.dp, Color.White.copy(alpha = if (enabled) 0.92f else 0.3f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (capturing) {
            CircularProgressIndicator(
                modifier = Modifier.size(30.dp),
                color = PreviewColors.Accent,
                strokeWidth = 3.dp,
            )
        } else {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(if (enabled) PreviewColors.Accent else Color.White.copy(alpha = 0.3f)),
            )
        }
    }
}

@Composable
private fun PageThumbnail(
    index: Int,
    thumbnail: ByteArray?,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val bitmap = remember(thumbnail) {
        thumbnail?.let { bytes ->
            runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap() }.getOrNull()
        }
    }
    val shape = ScannerShapes.Tile
    Box(
        modifier = Modifier
            .size(width = 58.dp, height = 76.dp)
            .clip(shape)
            .pressClickable(pressedScale = 0.94f, onClick = onClick)
            .background(Color(0xFF2A2A2D))
            .border(if (selected) 2.dp else 1.dp, if (selected) PreviewColors.Accent else Color.White.copy(alpha = 0.18f), shape),
        contentAlignment = Alignment.Center,
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = "第 ${index + 1} 页",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(3.dp)
                    .clip(RoundedCornerShape(10.dp)),
            )
        } else {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                color = PreviewColors.Accent,
                strokeWidth = 2.dp,
            )
        }
        Text(
            text = "${index + 1}",
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) PreviewColors.OnAccent else Color.White,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(4.dp)
                .clip(CircleShape)
                .background(if (selected) PreviewColors.Accent else Color(0xB3000000))
                .padding(horizontal = 6.dp, vertical = 1.dp),
        )
    }
}

@Composable
private fun PendingEditor(
    pending: PendingDocumentCapture,
    totalPages: Int,
    busy: Boolean,
    onCornerChange: (Int, DocumentPoint) -> Unit,
    onAutoDetect: () -> Unit,
    onReset: () -> Unit,
    onRotate: () -> Unit,
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val title = when {
        pending.replacingId == null -> "调整边缘 · 第 ${totalPages + 1} 页"
        pending.retake -> "重拍 · 调整边缘"
        else -> "编辑 · 调整边缘"
    }
    val confirmLabel = when {
        pending.replacingId == null -> "添加此页"
        pending.retake -> "替换此页"
        else -> "保存修改"
    }
    val usable = pending.corners.isUsable
    Column(modifier = modifier.background(Color(0xF00B0B0C))) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CircleIconButton(
                icon = ScannerIcons.Close,
                contentDescription = "取消",
                enabled = !busy,
                onClick = onCancel,
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (pending.autoDetected) "已自动识别边缘，拖动四角可微调" else "拖动四角圆点贴合文档边缘",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.7f),
                )
            }
            ActionChip("重置", enabled = !busy, onClick = onReset)
        }
        DocumentCropEditor(
            imagePath = pending.sourcePath,
            corners = pending.corners,
            onCornerChange = onCornerChange,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
        )
        if (!usable) {
            Text(
                text = "四角重合或区域过小，请拉开四角",
                style = MaterialTheme.typography.labelMedium,
                color = Color(0xFFFFA199),
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ActionChip(
                label = if (pending.normalizedRotation == 0) "旋转" else "已旋 ${pending.normalizedRotation * 90}°",
                enabled = !busy,
                onClick = onRotate,
            )
            ActionChip("自动识别", enabled = !busy, onClick = onAutoDetect)
            Spacer(Modifier.weight(1f))
            ScannerPillButton(
                text = if (busy) "处理中…" else confirmLabel,
                icon = ScannerIcons.Check,
                enabled = usable && !busy,
                onClick = onConfirm,
                modifier = Modifier.widthIn(min = 124.dp),
            )
        }
    }
}

/**
 * 四角拖拽编辑器：底层按 ContentScale.Fit 绘制源图，上层 Canvas 画半透明遮罩、
 * 四边形边线与四个可拖动圆点；坐标始终以源图归一化 [0,1] 输出给调用方。
 */
@Composable
private fun DocumentCropEditor(
    imagePath: String,
    corners: DocumentQuad,
    onCornerChange: (Int, DocumentPoint) -> Unit,
    modifier: Modifier = Modifier,
) {
    val image by produceState<ImageBitmap?>(null, imagePath) {
        value = withContext(Dispatchers.IO) {
            DocumentImageProcessor.decodePreview(imagePath)?.asImageBitmap()
        }
    }
    val bitmap = image
    if (bitmap == null) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = PreviewColors.Accent, strokeWidth = 2.dp)
        }
        return
    }
    val imageWidth = bitmap.width.toFloat()
    val imageHeight = bitmap.height.toFloat()
    val latestCorners by rememberUpdatedState(corners)
    val latestOnCornerChange by rememberUpdatedState(onCornerChange)
    var activeCorner by remember { mutableIntStateOf(-1) }
    val accent = PreviewColors.Accent

    Canvas(
        modifier = modifier
            .pointerInput(imagePath, imageWidth, imageHeight) {
                detectDragGestures(
                    onDragStart = { position ->
                        val box = fitRect(size.width.toFloat(), size.height.toFloat(), imageWidth, imageHeight)
                        activeCorner = nearestCorner(latestCorners, box, position, CORNER_TOUCH_RADIUS.toPx())
                    },
                    onDragEnd = { activeCorner = -1 },
                    onDragCancel = { activeCorner = -1 },
                    onDrag = { change, _ ->
                        change.consume()
                        val index = activeCorner
                        if (index >= 0) {
                            val box = fitRect(size.width.toFloat(), size.height.toFloat(), imageWidth, imageHeight)
                            if (box.width > 0f && box.height > 0f) {
                                val nx = ((change.position.x - box.left) / box.width).coerceIn(0f, 1f)
                                val ny = ((change.position.y - box.top) / box.height).coerceIn(0f, 1f)
                                latestOnCornerChange(index, DocumentPoint(nx, ny))
                            }
                        }
                    },
                )
            },
    ) {
        val box = fitRect(size.width, size.height, imageWidth, imageHeight)
        if (box.width <= 0f || box.height <= 0f) return@Canvas
        drawImage(
            image = bitmap,
            dstOffset = IntOffset(box.left.roundToInt(), box.top.roundToInt()),
            dstSize = IntSize(box.width.roundToInt(), box.height.roundToInt()),
        )

        val points = corners.corners().map { point ->
            Offset(box.left + point.x * box.width, box.top + point.y * box.height)
        }
        val quadPath = Path().apply {
            moveTo(points[0].x, points[0].y)
            lineTo(points[1].x, points[1].y)
            lineTo(points[2].x, points[2].y)
            lineTo(points[3].x, points[3].y)
            close()
        }
        // 四边形外部压暗（EvenOdd 挖空裁剪区域）
        val dim = Path().apply {
            fillType = PathFillType.EvenOdd
            addRect(Rect(0f, 0f, size.width, size.height))
            addPath(quadPath)
        }
        drawPath(dim, Color(0xB3000000))
        drawPath(quadPath, accent, style = Stroke(width = 2.dp.toPx()))

        // 四角圆点：外层白底 + 内层强调色，当前拖动角放大
        val outerRadius = 11.dp.toPx()
        val innerRadius = 5.dp.toPx()
        points.forEachIndexed { index, point ->
            val scale = if (index == activeCorner) 1.25f else 1f
            drawCircle(Color.White, radius = outerRadius * scale, center = point)
            drawCircle(accent, radius = innerRadius * scale, center = point)
        }
    }
}

private val CORNER_TOUCH_RADIUS = 44.dp

/** 在容器内按 ContentScale.Fit 计算图片绘制矩形。 */
private fun fitRect(containerWidth: Float, containerHeight: Float, imageWidth: Float, imageHeight: Float): Rect {
    if (containerWidth <= 0f || containerHeight <= 0f || imageWidth <= 0f || imageHeight <= 0f) return Rect.Zero
    val scale = minOf(containerWidth / imageWidth, containerHeight / imageHeight)
    val width = imageWidth * scale
    val height = imageHeight * scale
    val left = (containerWidth - width) / 2f
    val top = (containerHeight - height) / 2f
    return Rect(left, top, left + width, top + height)
}

/** 找到距离触点最近且在 [radius] 内的角点下标（0..3），没有则返回 -1。 */
private fun nearestCorner(corners: DocumentQuad, box: Rect, position: Offset, radius: Float): Int {
    var best = -1
    var bestDistance = radius
    corners.corners().forEachIndexed { index, point ->
        val centerX = box.left + point.x * box.width
        val centerY = box.top + point.y * box.height
        val distance = hypot(position.x - centerX, position.y - centerY)
        if (distance <= bestDistance) {
            bestDistance = distance
            best = index
        }
    }
    return best
}
