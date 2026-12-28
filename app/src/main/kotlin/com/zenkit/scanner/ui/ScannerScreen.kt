package com.zenkit.scanner.ui

import androidx.camera.view.PreviewView
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.zenkit.scanner.camera.ScanCameraController
import com.zenkit.scanner.ui.components.ScannerIcons
import com.zenkit.scanner.ui.theme.ScannerShapes

private val ScannerBackdrop = Color(0xFF0B0B0C)
private val ScannerAccent = Color(0xFFFF9A45)
private val ScannerOnAccent = Color(0xFF1D1D1D)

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
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val previewView = remember { PreviewView(context) }

    DisposableEffect(lifecycleOwner, previewView, controller) {
        controller.attach(lifecycleOwner, previewView)
        onDispose { controller.detach() }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(ScannerBackdrop),
    ) {
        val side = minOf(maxWidth * 0.74f, 280.dp)
        val scanningActive = state.cameraReady && state.result == null && !state.scanningImage

        AndroidView(
            factory = { previewView },
            modifier = Modifier.fillMaxSize(),
        )

        ScanOverlay(
            side = side,
            active = scanningActive,
            modifier = Modifier.fillMaxSize(),
        )

        // 顶部标题区
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xD9000000), Color(0x66000000), Color.Transparent),
                    ),
                )
                .statusBarsPadding()
                .padding(start = 22.dp, end = 22.dp, top = 14.dp, bottom = 24.dp),
        ) {
            Text(
                text = "扫一扫",
                style = MaterialTheme.typography.headlineLarge,
                color = Color.White,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "扫描二维码或条形码，也支持从相册选图识别",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.76f),
            )
        }

        // 取景框下方提示 / 相机启动中
        val hintText = when {
            state.cameraError != null -> null
            !state.cameraReady -> "正在打开相机…"
            else -> "将二维码或条形码放入框内，即可自动识别"
        }
        if (hintText != null) {
            Text(
                text = hintText,
                modifier = Modifier
                    .align(Alignment.Center)
                    .offset(y = side / 2 + 32.dp)
                    .padding(horizontal = 24.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.9f),
                textAlign = TextAlign.Center,
            )
        }

        // 底部操作：相册 / 手电筒
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 44.dp, vertical = 30.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RoundControl(
                icon = ScannerIcons.Album,
                label = "相册",
                active = false,
                enabled = !state.scanningImage,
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
                enabled = state.cameraReady && state.hasFlashUnit,
                onClick = viewModel::toggleTorch,
            )
        }

        // 相机不可用错误卡片
        val error = state.cameraError
        if (error != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xCC000000)),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    modifier = Modifier
                        .padding(horizontal = 28.dp)
                        .widthIn(max = 320.dp)
                        .clip(ScannerShapes.Card)
                        .background(Color(0xF22A2A2D))
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = "相机暂时不可用",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFFB8B8BC),
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(18.dp))
                    Button(
                        onClick = viewModel::retryCamera,
                        shape = ScannerShapes.Pill,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ScannerAccent,
                            contentColor = ScannerOnAccent,
                        ),
                    ) {
                        Text(
                            text = "重试",
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 18.dp),
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    TextButton(onClick = onPickImage) {
                        Text(
                            text = "从相册选择图片",
                            style = MaterialTheme.typography.labelLarge,
                            color = ScannerAccent,
                        )
                    }
                }
            }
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
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(58.dp)
                .clip(CircleShape)
                .background(
                    when {
                        active -> ScannerAccent
                        else -> Color.White.copy(alpha = 0.16f)
                    },
                )
                .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                modifier = Modifier.size(27.dp),
                tint = when {
                    active -> ScannerOnAccent
                    enabled -> Color.White
                    else -> Color.White.copy(alpha = 0.38f)
                },
            )
        }
        Spacer(Modifier.height(8.dp))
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
        drawPath(dim, Color(0x99000000))

        // 取景框细边线
        drawPath(
            path = framePath,
            color = Color(0x33FFFFFF),
            style = Stroke(width = 1.dp.toPx()),
        )

        // 四角橙色圆角括号
        val corner = 30.dp.toPx()
        val stroke = 4.dp.toPx()
        val cap = StrokeCap.Round
        val right = left + frameSide
        val bottom = top + frameSide
        drawLine(ScannerAccent, Offset(left, top + corner), Offset(left, top), stroke, cap = cap)
        drawLine(ScannerAccent, Offset(left, top), Offset(left + corner, top), stroke, cap = cap)
        drawLine(ScannerAccent, Offset(right - corner, top), Offset(right, top), stroke, cap = cap)
        drawLine(ScannerAccent, Offset(right, top), Offset(right, top + corner), stroke, cap = cap)
        drawLine(ScannerAccent, Offset(right, bottom - corner), Offset(right, bottom), stroke, cap = cap)
        drawLine(ScannerAccent, Offset(right, bottom), Offset(right - corner, bottom), stroke, cap = cap)
        drawLine(ScannerAccent, Offset(left + corner, bottom), Offset(left, bottom), stroke, cap = cap)
        drawLine(ScannerAccent, Offset(left, bottom), Offset(left, bottom - corner), stroke, cap = cap)

        // 往返扫描线 + 上方拖尾光晕
        val lineY = top + 14.dp.toPx() + (frameSide - 28.dp.toPx()) * progress
        val glowHeight = 34.dp.toPx()
        val glowInset = 18.dp.toPx()
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(ScannerAccent.copy(alpha = 0f), ScannerAccent.copy(alpha = 0.22f)),
                startY = lineY - glowHeight,
                endY = lineY,
            ),
            topLeft = Offset(left + glowInset, lineY - glowHeight),
            size = Size(frameSide - glowInset * 2, glowHeight),
        )
        drawLine(
            color = ScannerAccent,
            start = Offset(left + 20.dp.toPx(), lineY),
            end = Offset(right - 20.dp.toPx(), lineY),
            strokeWidth = 2.5.dp.toPx(),
            cap = cap,
        )
    }
}
