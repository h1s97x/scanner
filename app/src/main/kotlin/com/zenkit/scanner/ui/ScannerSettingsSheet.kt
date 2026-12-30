package com.zenkit.scanner.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.zenkit.scanner.domain.FrameResolution
import com.zenkit.scanner.domain.ScanSettings
import com.zenkit.scanner.ui.components.PreviewColors
import com.zenkit.scanner.ui.components.ScannerIcons
import com.zenkit.scanner.ui.components.ScannerPillButton
import com.zenkit.scanner.ui.components.pressClickable
import com.zenkit.scanner.ui.theme.ScannerShapes

/**
 * 扫描设置底部面板：帧分辨率、识别间隔与取景区域，修改后立即生效并持久化。
 * 覆盖在固定深色取景页上，因此独立使用深色配色，不随系统浅色模式变化。
 */
@Composable
fun ScannerSettingsSheet(
    settings: ScanSettings,
    onSettingsChange: (ScanSettings) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val normalized = settings.normalized()
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0x99000000))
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
                .background(Color(0xFF1F1F22))
                .border(1.dp, PreviewColors.CardHairline, ScannerShapes.Sheet)
                // 面板内部消费点击，避免穿透到遮罩关闭
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                )
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(start = 22.dp, end = 22.dp, top = 12.dp, bottom = 22.dp),
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .size(width = 40.dp, height = 4.dp)
                    .clip(ScannerShapes.Pill)
                    .background(Color.White.copy(alpha = 0.22f)),
            )
            Spacer(Modifier.height(16.dp))
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "扫描设置",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "调整取景参数，修改后立即生效",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.68f),
                    )
                }
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.10f))
                        .pressClickable(pressedScale = 0.92f, onClick = onDismiss),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = ScannerIcons.Close,
                        contentDescription = "关闭设置",
                        modifier = Modifier.size(18.dp),
                        tint = Color.White.copy(alpha = 0.88f),
                    )
                }
            }
            Spacer(Modifier.height(20.dp))

            SettingSection(
                title = "帧分辨率",
                hint = "当前 ${normalized.frameWidth} × ${normalized.frameHeight}，分辨率越高识别越稳、耗电也越高",
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp)) {
                    ScanSettings.FRAME_PRESETS.forEach { preset: FrameResolution ->
                        SettingChip(
                            label = preset.label,
                            selected = normalized.frameWidth == preset.width && normalized.frameHeight == preset.height,
                            onClick = {
                                onSettingsChange(
                                    normalized.copy(frameWidth = preset.width, frameHeight = preset.height),
                                )
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
            Spacer(Modifier.height(18.dp))

            SettingSection(
                title = "识别间隔",
                hint = "两次解码之间的最短间隔，间隔越短越灵敏，也越耗电",
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp)) {
                    ScanSettings.INTERVAL_OPTIONS_MS.forEach { interval: Long ->
                        SettingChip(
                            label = "$interval ms",
                            selected = normalized.minIntervalMs == interval,
                            onClick = { onSettingsChange(normalized.copy(minIntervalMs = interval)) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
            Spacer(Modifier.height(18.dp))

            SettingSection(
                title = "取景区域",
                hint = "只解码取景框中心区域，比例越小识别越快，但离框太远的码可能识别不到",
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp)) {
                    ScanSettings.CROP_OPTIONS.forEach { crop: Float ->
                        SettingChip(
                            label = "${(crop * 100).toInt()}%",
                            selected = normalized.viewfinderCrop == crop,
                            onClick = { onSettingsChange(normalized.copy(viewfinderCrop = crop)) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
            SettingSection(
                title = "连续 / 批量扫码",
                hint = "识别成功后轻提示并自动回到取景，结果累积到批量列表，适合一次连续扫描多个码",
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SettingChip(
                        label = if (normalized.continuousMode) "已开启" else "未开启",
                        selected = normalized.continuousMode,
                        onClick = {
                            onSettingsChange(normalized.copy(continuousMode = !normalized.continuousMode))
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            Spacer(Modifier.height(22.dp))

            ScannerPillButton(
                text = "完成",
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun SettingSection(
    title: String,
    hint: String,
    content: @Composable () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = Color.White,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = hint,
            style = MaterialTheme.typography.bodySmall,
            color = Color.White.copy(alpha = 0.60f),
        )
        Spacer(Modifier.height(10.dp))
        content()
    }
}

@Composable
private fun SettingChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = ScannerShapes.Control
    val background = if (selected) PreviewColors.Accent else Color.White.copy(alpha = 0.08f)
    val border = if (selected) PreviewColors.Accent else Color.White.copy(alpha = 0.16f)
    val contentColor = if (selected) PreviewColors.OnAccent else Color.White.copy(alpha = 0.86f)
    Box(
        modifier = modifier
            .height(44.dp)
            .clip(shape)
            .pressClickable(pressedScale = 0.95f, onClick = onClick)
            .background(background)
            .border(1.dp, border, shape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = contentColor,
            maxLines = 1,
        )
    }
}
