package com.zenkit.scanner.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenkit.scanner.ui.components.ScannerIcons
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
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
            .systemBarsPadding()
            .padding(horizontal = 32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(vertical = 24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(92.dp)
                    .background(palette.accentSoft, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = ScannerIcons.Scan,
                    contentDescription = null,
                    modifier = Modifier.size(44.dp),
                    tint = palette.onAccentSoft,
                )
            }
            Spacer(Modifier.height(24.dp))
            Text(
                text = "需要相机权限",
                style = MaterialTheme.typography.titleLarge,
                color = palette.text,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "「扫一扫」需要相机权限来扫描二维码和条形码。识别在本机完成，不上传图片；相册选图使用系统照片选择器，无需额外存储权限。",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.muted,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(28.dp))
            Button(
                onClick = onRequest,
                shape = ScannerShapes.Pill,
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.onAccent,
                ),
                contentPadding = PaddingValues(horizontal = 38.dp, vertical = 13.dp),
            ) {
                Text(
                    text = if (denied) "重新授权" else "允许使用相机",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            if (denied) {
                Spacer(Modifier.height(10.dp))
                TextButton(onClick = onOpenSettings) {
                    Text(
                        text = "前往系统设置开启权限",
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.onAccentSoft,
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "如果系统不再弹出授权窗口，请到系统设置 → 应用 → 扫一扫 → 权限中开启。",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.muted,
                    textAlign = TextAlign.Center,
                )
            }
            Spacer(Modifier.height(20.dp))
            OutlinedButton(
                onClick = onPickImage,
                shape = ScannerShapes.Pill,
                border = BorderStroke(1.dp, palette.hairline),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.text),
                contentPadding = PaddingValues(horizontal = 28.dp, vertical = 12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = ScannerIcons.Album,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.size(8.dp))
                    Text(
                        text = "从相册选择图片",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
            Spacer(Modifier.height(22.dp))
            Text(
                text = "本地识别 · 无网络权限 · 不收集任何数据",
                style = MaterialTheme.typography.labelSmall,
                color = palette.muted.copy(alpha = 0.85f),
                fontWeight = FontWeight.Medium,
            )
        }
    }
}
