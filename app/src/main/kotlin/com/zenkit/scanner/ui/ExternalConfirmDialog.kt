package com.zenkit.scanner.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.zenkit.scanner.domain.ExternalActionPrompt
import com.zenkit.scanner.ui.components.ScannerIcons
import com.zenkit.scanner.ui.theme.LocalScannerPalette
import com.zenkit.scanner.ui.theme.ScannerShapes

/** 外部动作二次确认弹窗：先说明风险，再由用户确认是否离开应用或跳转系统页面。 */
@Composable
fun ExternalConfirmDialog(
    prompt: ExternalActionPrompt,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalScannerPalette.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surfaceHigh,
        shape = ScannerShapes.Panel,
        icon = {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(palette.accentSoft)
                    .border(1.dp, palette.hairline, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = ScannerIcons.Shield,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = palette.onAccentSoft,
                )
            }
        },
        title = {
            Text(
                text = prompt.title,
                style = MaterialTheme.typography.titleMedium,
                color = palette.text,
            )
        },
        text = {
            Text(
                text = prompt.message,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.body,
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(
                    text = prompt.confirmLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.accentText,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = "取消",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.muted,
                )
            }
        },
    )
}
