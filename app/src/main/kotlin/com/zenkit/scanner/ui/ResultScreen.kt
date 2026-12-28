package com.zenkit.scanner.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenkit.scanner.domain.ScanResult
import com.zenkit.scanner.ui.components.ScannerIcons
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
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
            .systemBarsPadding(),
    ) {
        // 顶部栏
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 6.dp, end = 20.dp, top = 6.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = ScannerIcons.Back,
                    contentDescription = "返回",
                    tint = palette.text,
                )
            }
            Spacer(Modifier.width(2.dp))
            Text(
                text = "扫描结果",
                style = MaterialTheme.typography.titleLarge,
                color = palette.text,
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
        ) {
            Spacer(Modifier.height(8.dp))

            // 码制与内容类型胶囊
            Box(
                modifier = Modifier
                    .clip(ScannerShapes.Pill)
                    .background(palette.accentSoft)
                    .padding(horizontal = 14.dp, vertical = 7.dp),
            ) {
                Text(
                    text = result.badgeText,
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.onAccentSoft,
                )
            }

            Spacer(Modifier.height(16.dp))

            // 识别内容卡片
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(ScannerShapes.Card)
                    .background(palette.surface)
                    .padding(20.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = ScannerIcons.Scan,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = palette.muted,
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "识别内容",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.muted,
                    )
                }
                Spacer(Modifier.height(12.dp))
                SelectionContainer {
                    Text(
                        text = result.rawText,
                        style = MaterialTheme.typography.bodyLarge,
                        color = palette.text,
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            // 链接提示
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(ScannerShapes.Tile)
                    .background(palette.surfaceAlt)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = if (result.canOpenLink) ScannerIcons.OpenLink else ScannerIcons.Scan,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = if (result.canOpenLink) palette.onAccentSoft else palette.muted,
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = if (result.canOpenLink) {
                        "这是一个网页链接，可在浏览器中打开访问。"
                    } else {
                        "当前内容不是网页链接，无法直接打开；可以复制或分享。"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.muted,
                )
            }

            Spacer(Modifier.height(22.dp))

            Text(
                text = "快捷操作",
                style = MaterialTheme.typography.labelMedium,
                color = palette.muted,
                modifier = Modifier.padding(start = 4.dp),
            )
            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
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

            Spacer(Modifier.height(24.dp))
        }

        // 底部主按钮
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 18.dp),
        ) {
            Button(
                onClick = onScanAgain,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = ScannerShapes.Pill,
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.onAccent,
                ),
            ) {
                Text(
                    text = "继续扫描",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                )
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
            .clip(ScannerShapes.Tile)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(CircleShape)
                .background(if (enabled) palette.accentSoft else palette.surfaceAlt),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(24.dp),
                tint = if (enabled) palette.onAccentSoft else palette.muted.copy(alpha = 0.6f),
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (enabled) palette.text else palette.muted.copy(alpha = 0.6f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
