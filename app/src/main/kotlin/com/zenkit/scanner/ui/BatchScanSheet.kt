package com.zenkit.scanner.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zenkit.scanner.domain.ScanContentRisk
import com.zenkit.scanner.domain.ScanResult
import com.zenkit.scanner.ui.components.ScannerIcons
import com.zenkit.scanner.ui.components.pressClickable
import com.zenkit.scanner.ui.theme.LocalScannerPalette
import com.zenkit.scanner.ui.theme.ScannerShapes

/** 批量扫描结果面板：展示当前连续扫码会话累积的结果，支持快捷操作、点按回看与清空。 */
@Composable
fun BatchScanSheet(
    items: List<ScanResult>,
    onSelect: (ScanResult) -> Unit,
    onCopy: (ScanResult) -> Unit,
    onOpenLink: (ScanResult) -> Unit,
    onShare: (ScanResult) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalScannerPalette.current
    // 打开外部链接前的二次确认，确认前不跳转
    var pendingLink by remember { mutableStateOf<ScanResult?>(null) }
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.scrim)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            ),
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .clip(ScannerShapes.Sheet)
                .background(palette.surfaceHigh)
                .border(1.dp, palette.hairline, ScannerShapes.Sheet)
                // 面板内部消费点击，避免穿透到遮罩关闭
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                )
                .navigationBarsPadding()
                .padding(start = 22.dp, end = 22.dp, top = 12.dp, bottom = 20.dp),
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .size(width = 40.dp, height = 4.dp)
                    .clip(ScannerShapes.Pill)
                    .background(palette.muted.copy(alpha = 0.35f)),
            )
            Spacer(Modifier.height(16.dp))
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "批量扫描结果",
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.text,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (items.isEmpty()) "仅保存在当前会话" else "已收集 ${items.size} 条 · 仅保存在当前会话",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.muted,
                    )
                }
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(palette.surfaceAlt)
                        .pressClickable(pressedScale = 0.92f, onClick = onDismiss),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = ScannerIcons.Close,
                        contentDescription = "关闭批量结果",
                        modifier = Modifier.size(18.dp),
                        tint = palette.text,
                    )
                }
            }
            Spacer(Modifier.height(16.dp))

            if (items.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(palette.accentSoft),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = ScannerIcons.Copy,
                            contentDescription = null,
                            modifier = Modifier.size(26.dp),
                            tint = palette.onAccentSoft,
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = "暂无批量结果",
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.text,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "开启连续扫码后，识别结果会累积在这里",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.muted,
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = "清空列表",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.accentText,
                        modifier = Modifier
                            .clip(ScannerShapes.Pill)
                            .pressClickable(pressedScale = 0.94f, onClick = onClear)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
                Spacer(Modifier.height(6.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items.forEachIndexed { index, item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(ScannerShapes.Row)
                                .pressClickable(pressedScale = 0.98f, onClick = { onSelect(item) })
                                .background(palette.surface)
                                .border(1.dp, palette.hairline, ScannerShapes.Row)
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${index + 1}. ${item.badgeText}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.accentText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = item.rawText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.text,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    BatchQuickAction(
                                        label = "复制",
                                        enabled = true,
                                        onClick = { onCopy(item) },
                                    )
                                    BatchQuickAction(
                                        label = "打开链接",
                                        enabled = item.canOpenLink,
                                        onClick = { pendingLink = item },
                                    )
                                    BatchQuickAction(
                                        label = "分享",
                                        enabled = true,
                                        onClick = { onShare(item) },
                                    )
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            Icon(
                                imageVector = ScannerIcons.Back,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = palette.muted,
                            )
                        }
                    }
                }
            }
        }

        pendingLink?.let { item ->
            ExternalConfirmDialog(
                prompt = ScanContentRisk.linkPromptFor(item.rawText),
                onConfirm = {
                    pendingLink = null
                    onOpenLink(item)
                },
                onDismiss = { pendingLink = null },
            )
        }
    }
}

@Composable
private fun BatchQuickAction(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val palette = LocalScannerPalette.current
    Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = if (enabled) palette.accentText else palette.muted.copy(alpha = 0.55f),
        modifier = Modifier
            .clip(ScannerShapes.Pill)
            .pressClickable(enabled = enabled, pressedScale = 0.94f, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
    )
}
