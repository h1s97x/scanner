package com.zenkit.scanner.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * 手写矢量图标（24dp 视口，1.9 描边 / 纯填充两种风格）。
 * 不依赖 material-icons 扩展包，保持依赖精简；着色统一走 Icon(tint = ...)。
 */
object ScannerIcons {

    private fun strokeIcon(name: String, block: PathBuilder.() -> Unit): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
                pathBuilder = block,
            )
        }.build()

    private fun fillIcon(name: String, block: PathBuilder.() -> Unit): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                fill = SolidColor(Color.Black),
                pathBuilder = block,
            )
        }.build()

    val Back: ImageVector by lazy {
        strokeIcon("Back") {
            moveTo(15f, 5f)
            lineTo(8f, 12f)
            lineTo(15f, 19f)
        }
    }

    val Close: ImageVector by lazy {
        strokeIcon("Close") {
            moveTo(6f, 6f)
            lineTo(18f, 18f)
            moveTo(18f, 6f)
            lineTo(6f, 18f)
        }
    }

    val Check: ImageVector by lazy {
        strokeIcon("Check") {
            moveTo(5f, 12.5f)
            lineTo(10f, 17.5f)
            lineTo(19f, 7f)
        }
    }

    /** 扫码：四角取景框 + 中线。 */
    val Scan: ImageVector by lazy {
        strokeIcon("Scan") {
            moveTo(4f, 9f)
            lineTo(4f, 4f)
            lineTo(9f, 4f)
            moveTo(15f, 4f)
            lineTo(20f, 4f)
            lineTo(20f, 9f)
            moveTo(20f, 15f)
            lineTo(20f, 20f)
            lineTo(15f, 20f)
            moveTo(9f, 20f)
            lineTo(4f, 20f)
            lineTo(4f, 15f)
            moveTo(7f, 12f)
            lineTo(17f, 12f)
        }
    }

    /** 闪光灯开启：实心闪电。 */
    val FlashOn: ImageVector by lazy {
        fillIcon("FlashOn") {
            moveTo(13f, 2f)
            lineTo(5f, 13.5f)
            lineTo(11f, 13.5f)
            lineTo(10f, 22f)
            lineTo(19f, 10.5f)
            lineTo(13f, 10.5f)
            close()
        }
    }

    /** 闪光灯关闭：空心闪电 + 斜杠。 */
    val FlashOff: ImageVector by lazy {
        strokeIcon("FlashOff") {
            moveTo(13f, 3f)
            lineTo(6.5f, 13f)
            lineTo(11.5f, 13f)
            lineTo(10.5f, 21f)
            lineTo(17.5f, 11f)
            lineTo(12.5f, 11f)
            close()
            moveTo(4f, 4f)
            lineTo(20f, 20f)
        }
    }

    /** 相册：照片边框 + 山峰。 */
    val Album: ImageVector by lazy {
        strokeIcon("Album") {
            moveTo(4f, 5.5f)
            lineTo(20f, 5.5f)
            lineTo(20f, 18.5f)
            lineTo(4f, 18.5f)
            close()
            moveTo(4f, 15.5f)
            lineTo(9f, 11f)
            lineTo(13f, 15f)
            lineTo(15.5f, 13f)
            lineTo(20f, 16.8f)
        }
    }

    /** 复制：前后两张文档。 */
    val Copy: ImageVector by lazy {
        strokeIcon("Copy") {
            moveTo(9f, 9f)
            lineTo(19f, 9f)
            lineTo(19f, 20f)
            lineTo(9f, 20f)
            close()
            moveTo(5f, 15f)
            lineTo(5f, 4f)
            lineTo(15f, 4f)
        }
    }

    /** 打开链接：外跳箭头。 */
    val OpenLink: ImageVector by lazy {
        strokeIcon("OpenLink") {
            moveTo(14f, 4f)
            lineTo(20f, 4f)
            lineTo(20f, 10f)
            moveTo(20f, 4f)
            lineTo(11f, 13f)
            moveTo(10f, 6f)
            lineTo(6f, 6f)
            lineTo(6f, 18f)
            lineTo(18f, 18f)
            lineTo(18f, 14f)
        }
    }

    /** 分享：向上箭头出托盘。 */
    val Share: ImageVector by lazy {
        strokeIcon("Share") {
            moveTo(12f, 15f)
            lineTo(12f, 3f)
            moveTo(8f, 7f)
            lineTo(12f, 3f)
            lineTo(16f, 7f)
            moveTo(5f, 12f)
            lineTo(5f, 20f)
            lineTo(19f, 20f)
            lineTo(19f, 12f)
        }
    }
}
