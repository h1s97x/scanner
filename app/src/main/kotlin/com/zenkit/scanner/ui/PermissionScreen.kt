package com.zenkit.scanner.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.zenkit.scanner.ui.components.RevealOnEnter
import com.zenkit.scanner.ui.components.ScannerBackdrop
import com.zenkit.scanner.ui.components.ScannerIcons
import com.zenkit.scanner.ui.components.ScannerPillButton
import com.zenkit.scanner.ui.theme.LocalScannerPalette
import com.zenkit.scanner.ui.theme.ScannerShapes

/** 未授权相机时的引导页：说明用途、申请权限、被拒后引导到系统设置，同时允许直接从相册选图。 */
@Composable
fun PermissionScreen(
    denied: Boolean,
    onRequest: () -> Unit,
    onOpenSettings: () -> Unit,
    onPickImage: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalScannerPalette.current
    val revealKey = "permission:$denied"
    ScannerBackdrop(modifier = modifier) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
                    .systemBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(Modifier.height(28.dp))
                RevealOnEnter(key = revealKey, index = 0, offsetY = 18.dp) {
                    PermissionHeroBadge()
                }
                Spacer(Modifier.height(20.dp))
                RevealOnEnter(key = revealKey, index = 1) {
                    Text(
                        text = "需要相机权限",
                        style = MaterialTheme.typography.headlineSmall,
                        color = palette.text,
                        textAlign = TextAlign.Center,
                    )
                }
                Spacer(Modifier.height(10.dp))
                RevealOnEnter(key = revealKey, index = 2) {
                    Text(
                        text = "「扫一扫」需要相机权限来扫描二维码和条形码。识别在本机完成，不上传图片；相册选图使用系统照片选择器，无需额外存储权限。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.body,
                        textAlign = TextAlign.Center,
                    )
                }
                Spacer(Modifier.height(24.dp))
                RevealOnEnter(key = revealKey, index = 3, modifier = Modifier.fillMaxWidth()) {
                    PermissionInfoCard()
                }
                Spacer(Modifier.height(24.dp))
                RevealOnEnter(key = revealKey, index = 4, modifier = Modifier.fillMaxWidth()) {
                    ScannerPillButton(
                        text = if (denied) "重新授权" else "允许使用相机",
                        icon = if (denied) ScannerIcons.Refresh else ScannerIcons.Scan,
                        onClick = onRequest,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (denied) {
                    Spacer(Modifier.height(10.dp))
                    RevealOnEnter(key = revealKey, index = 5, modifier = Modifier.fillMaxWidth()) {
                        ScannerPillButton(
                            text = "前往系统设置开启权限",
                            icon = ScannerIcons.Settings,
                            onClick = onOpenSettings,
                            primary = false,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    RevealOnEnter(key = revealKey, index = 6) {
                        Text(
                            text = "如果系统不再弹出授权窗口，请到系统设置 → 应用 → 扫一扫 → 权限中开启。",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.muted,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                RevealOnEnter(
                    key = revealKey,
                    index = if (denied) 7 else 5,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    ScannerPillButton(
                        text = "从相册选择图片",
                        icon = ScannerIcons.Album,
                        onClick = onPickImage,
                        primary = false,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Spacer(Modifier.height(22.dp))
                RevealOnEnter(key = revealKey, index = if (denied) 8 else 6) {
                    Row(
                        modifier = Modifier
                            .clip(ScannerShapes.Pill)
                            .background(palette.surfaceAlt)
                            .border(1.dp, palette.hairline, ScannerShapes.Pill)
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = ScannerIcons.Shield,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = palette.onAccentSoft,
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "本地识别 · 无网络权限 · 不收集任何数据",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.muted,
                        )
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun PermissionHeroBadge(modifier: Modifier = Modifier) {
    val palette = LocalScannerPalette.current
    Box(
        modifier = modifier.size(148.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(148.dp)
                .clip(CircleShape)
                .background(palette.accentSoft.copy(alpha = 0.32f)),
        )
        Box(
            modifier = Modifier
                .size(118.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(palette.accentSoft, palette.accentSoftEnd))),
        )
        Box(
            modifier = Modifier
                .size(84.dp)
                .shadow(
                    elevation = 12.dp,
                    shape = CircleShape,
                    ambientColor = palette.accent.copy(alpha = 0.35f),
                    spotColor = palette.accent.copy(alpha = 0.45f),
                )
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(palette.accent, palette.accentDeep))),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = ScannerIcons.Scan,
                contentDescription = null,
                modifier = Modifier.size(38.dp),
                tint = palette.onAccent,
            )
        }
    }
}

@Composable
private fun PermissionInfoCard(modifier: Modifier = Modifier) {
    val palette = LocalScannerPalette.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(ScannerShapes.Panel)
            .background(palette.surface)
            .border(1.dp, palette.hairline, ScannerShapes.Panel)
            .padding(18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(palette.accentSoft),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = ScannerIcons.Shield,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp),
                    tint = palette.onAccentSoft,
                )
            }
            Spacer(Modifier.width(10.dp))
            Text(
                text = "权限说明",
                style = MaterialTheme.typography.titleSmall,
                color = palette.text,
            )
        }
        Spacer(Modifier.height(14.dp))
        PermissionPoint(
            icon = ScannerIcons.Scan,
            title = "实时扫码",
            description = "相机画面仅用于本机识别二维码与条形码。",
        )
        Spacer(Modifier.height(12.dp))
        PermissionPoint(
            icon = ScannerIcons.Album,
            title = "相册选图",
            description = "通过系统照片选择器选图，无需存储权限。",
        )
        Spacer(Modifier.height(12.dp))
        PermissionPoint(
            icon = ScannerIcons.Shield,
            title = "完全离线",
            description = "不申请网络权限，不收集或上传任何内容。",
        )
    }
}

@Composable
private fun PermissionPoint(
    icon: ImageVector,
    title: String,
    description: String,
) {
    val palette = LocalScannerPalette.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(palette.accentSoft),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(17.dp),
                tint = palette.onAccentSoft,
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = palette.text,
            )
            Spacer(Modifier.height(1.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = palette.body,
            )
        }
    }
}
