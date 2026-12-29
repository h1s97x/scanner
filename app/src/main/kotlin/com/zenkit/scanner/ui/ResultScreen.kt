package com.zenkit.scanner.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zenkit.scanner.domain.ScanResult
import com.zenkit.scanner.ui.components.RevealOnEnter
import com.zenkit.scanner.ui.components.ScannerBackdrop
import com.zenkit.scanner.ui.components.ScannerIcons
import com.zenkit.scanner.ui.components.ScannerPillButton
import com.zenkit.scanner.ui.components.pressClickable
import com.zenkit.scanner.ui.theme.LocalScannerPalette
import com.zenkit.scanner.ui.theme.ScannerShapes

/** 扫描结果页：展示码制/类型与原始内容，提供复制、打开链接、分享与继续扫描。 */
@Composable
fun ResultScreen(
    result: ScanResult,
    onBack: () -> Unit,
    onCopy: () -> Unit,
    onOpenLink: () -> Unit,
    onShare: () -> Unit,
    onScanAgain: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalScannerPalette.current
    val revealKey = result
    ScannerBackdrop(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding(),
        ) {
            // 顶部栏
            RevealOnEnter(key = revealKey, index = 0, offsetY = 14.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 10.dp, end = 20.dp, top = 8.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .pressClickable(pressedScale = 0.90f, onClick = onBack)
                            .background(palette.surface)
                            .border(1.dp, palette.hairline, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = ScannerIcons.Back,
                            contentDescription = "返回",
                            modifier = Modifier.size(20.dp),
                            tint = palette.text,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "扫描结果",
                            style = MaterialTheme.typography.titleLarge,
                            color = palette.text,
                        )
                        Text(
                            text = "本机识别 · 未上传",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.muted,
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
            ) {
                Spacer(Modifier.height(6.dp))

                // 码制与内容类型胶囊
                RevealOnEnter(key = revealKey, index = 1, offsetY = 18.dp) {
                    Box(
                        modifier = Modifier
                            .clip(ScannerShapes.Badge)
                            .background(
                                Brush.horizontalGradient(listOf(palette.accentSoft, palette.accentSoftEnd)),
                            )
                            .border(1.dp, palette.accent.copy(alpha = 0.14f), ScannerShapes.Badge)
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                    ) {
                        Text(
                            text = result.badgeText,
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.onAccentSoft,
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                // 识别内容卡片
                RevealOnEnter(key = revealKey, index = 2, modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(ScannerShapes.Panel)
                            .background(palette.surface)
                            .border(1.dp, palette.hairline, ScannerShapes.Panel)
                            .padding(18.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(palette.accentSoft),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = ScannerIcons.Scan,
                                    contentDescription = null,
                                    modifier = Modifier.size(17.dp),
                                    tint = palette.onAccentSoft,
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "识别内容",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = palette.text,
                                )
                                Text(
                                    text = "长按可选择部分文字",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.muted,
                                )
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(ScannerShapes.Tile)
                                .background(palette.surfaceAlt)
                                .border(1.dp, palette.hairline, ScannerShapes.Tile)
                                .padding(14.dp),
                        ) {
                            SelectionContainer {
                                Text(
                                    text = result.rawText,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = palette.text,
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                // 链接提示
                RevealOnEnter(key = revealKey, index = 3, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(ScannerShapes.Control)
                            .background(palette.surfaceAlt)
                            .border(1.dp, palette.hairline, ScannerShapes.Control)
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(if (result.canOpenLink) palette.accentSoft else palette.surfaceHigh)
                                .border(1.dp, palette.hairline, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (result.canOpenLink) ScannerIcons.OpenLink else ScannerIcons.Scan,
                                contentDescription = null,
                                modifier = Modifier.size(17.dp),
                                tint = if (result.canOpenLink) palette.onAccentSoft else palette.muted,
                            )
                        }
                        Spacer(Modifier.width(11.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (result.canOpenLink) "网页链接" else "非网页链接",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (result.canOpenLink) palette.accentText else palette.text,
                            )
                            Spacer(Modifier.height(1.dp))
                            Text(
                                text = if (result.canOpenLink) {
                                    "可在浏览器中打开访问。"
                                } else {
                                    "无法直接打开，可以复制或分享。"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.body,
                            )
                        }
                    }
                }

                Spacer(Modifier.height(22.dp))

                // 快捷操作
                RevealOnEnter(key = revealKey, index = 4, modifier = Modifier.fillMaxWidth()) {
                    Column {
                        Text(
                            text = "快捷操作",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.muted,
                            modifier = Modifier.padding(start = 4.dp),
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            ResultAction(
                                icon = ScannerIcons.Copy,
                                label = "复制",
                                enabled = true,
                                onClick = onCopy,
                                modifier = Modifier.weight(1f),
                            )
                            ResultAction(
                                icon = ScannerIcons.OpenLink,
                                label = "打开链接",
                                enabled = result.canOpenLink,
                                onClick = onOpenLink,
                                modifier = Modifier.weight(1f),
                            )
                            ResultAction(
                                icon = ScannerIcons.Share,
                                label = "分享",
                                enabled = true,
                                onClick = onShare,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }

                Spacer(Modifier.height(24.dp))
            }

            // 底部主按钮
            RevealOnEnter(
                key = revealKey,
                index = 5,
                offsetY = 16.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 18.dp),
                ) {
                    ScannerPillButton(
                        text = "继续扫描",
                        icon = ScannerIcons.Scan,
                        onClick = onScanAgain,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
private fun ResultAction(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalScannerPalette.current
    Column(
        modifier = modifier
            .clip(ScannerShapes.Row)
            .pressClickable(enabled = enabled, pressedScale = 0.94f, onClick = onClick)
            .background(palette.surface)
            .border(1.dp, palette.hairline, ScannerShapes.Row)
            .padding(horizontal = 6.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(CircleShape)
                .background(
                    if (enabled) {
                        Brush.linearGradient(listOf(palette.accentSoft, palette.accentSoftEnd))
                    } else {
                        SolidColor(palette.surfaceAlt)
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(22.dp),
                tint = if (enabled) palette.onAccentSoft else palette.muted.copy(alpha = 0.55f),
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (enabled) palette.text else palette.muted.copy(alpha = 0.55f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
