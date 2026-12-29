package com.zenkit.scanner.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.zenkit.scanner.ui.theme.LocalScannerPalette
import com.zenkit.scanner.ui.theme.ScannerShapes

/** 页面背景：顶部暖色晕染向下过渡到标准背景色（深色下为低饱和暖棕）。 */
@Composable
fun ScannerBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val palette = LocalScannerPalette.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0f to palette.backgroundTop,
                    0.32f to palette.background,
                    1f to palette.background,
                ),
            ),
        content = content,
    )
}

/** 全宽胶囊按钮：主按钮为暖橙渐变加柔光阴影，次按钮为浅色描边。 */
@Composable
fun ScannerPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    primary: Boolean = true,
) {
    val palette = LocalScannerPalette.current
    val shape = ScannerShapes.Pill
    val contentColor = when {
        primary && enabled -> palette.onAccent
        primary -> palette.muted
        enabled -> palette.text
        else -> palette.muted
    }
    val backgroundModifier = if (primary) {
        val brush = if (enabled) {
            Brush.horizontalGradient(listOf(palette.accent, palette.accentDeep))
        } else {
            Brush.horizontalGradient(
                listOf(palette.muted.copy(alpha = 0.4f), palette.muted.copy(alpha = 0.4f)),
            )
        }
        Modifier.background(brush, shape)
    } else {
        Modifier
            .background(palette.surfaceHigh, shape)
            .border(1.dp, palette.hairline, shape)
    }
    Row(
        modifier = modifier
            .heightIn(min = if (primary) 52.dp else 48.dp)
            .then(
                if (primary) {
                    Modifier.shadow(
                        elevation = if (enabled) 10.dp else 0.dp,
                        shape = shape,
                        ambientColor = palette.accent.copy(alpha = 0.35f),
                        spotColor = palette.accent.copy(alpha = 0.45f),
                    )
                } else {
                    Modifier
                },
            )
            .clip(shape)
            .pressClickable(enabled = enabled, role = Role.Button, pressedScale = 0.96f, onClick = onClick)
            .then(backgroundModifier)
            .padding(horizontal = 22.dp, vertical = if (primary) 14.dp else 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = contentColor,
            )
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = contentColor,
            maxLines = 1,
            textAlign = TextAlign.Center,
        )
    }
}

/** 把固定深色取景区上的强调色暴露给错误卡片等子区域复用。 */
object PreviewColors {
    val Backdrop = Color(0xFF0B0B0C)
    val Accent = Color(0xFFFF9A45)
    val OnAccent = Color(0xFF1D1D1D)
    val Card = Color(0xF22A2A2D)
    val CardHairline = Color(0x1FFFFFFF)
}
