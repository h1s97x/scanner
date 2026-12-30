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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zenkit.scanner.domain.ImageScanGroup
import com.zenkit.scanner.domain.ScanResult
import com.zenkit.scanner.ui.components.ScannerIcons
import com.zenkit.scanner.ui.components.pressClickable
import com.zenkit.scanner.ui.theme.LocalScannerPalette
import com.zenkit.scanner.ui.theme.ScannerShapes

/** 多图识别结果面板：按所选图片分组展示识别到的码，点选任意结果查看详情。 */
@Composable
fun ImageScanBatchSheet(
    groups: List<ImageScanGroup>,
    onSelect: (ScanResult) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalScannerPalette.current
    val total = groups.sumOf { it.results.size }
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
                        text = "图片识别结果",
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.text,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "共 ${groups.size} 张图片，识别到 $total 个结果，点选查看",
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
                        contentDescription = "关闭图片结果",
                        modifier = Modifier.size(18.dp),
                        tint = palette.text,
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 440.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                groups.forEach { group ->
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "${group.label} · ${group.summary()}",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.muted,
                            modifier = Modifier.padding(start = 4.dp),
                        )
                        if (group.hasResults) {
                            group.results.forEach { item ->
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
                                            text = item.badgeText,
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
                        } else {
                            val message = group.error ?: "未识别到二维码或条形码"
                            Text(
                                text = message,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (group.error != null) palette.danger else palette.muted,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(ScannerShapes.Row)
                                    .background(palette.surfaceAlt)
                                    .border(1.dp, palette.hairline, ScannerShapes.Row)
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun ImageScanGroup.summary(): String = when {
    error != null -> error
    results.isNotEmpty() -> "识别到 ${results.size} 个结果"
    else -> "未识别到二维码或条形码"
}
