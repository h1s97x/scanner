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

    /** 隐私盾牌：盾形轮廓 + 对勾。 */
    val Shield: ImageVector by lazy {
        strokeIcon("Shield") {
            moveTo(12f, 3f)
            lineTo(19f, 6f)
            lineTo(19f, 11.5f)
            curveTo(19f, 16f, 16f, 19.2f, 12f, 21f)
            curveTo(8f, 19.2f, 5f, 16f, 5f, 11.5f)
            lineTo(5f, 6f)
            close()
            moveTo(8.8f, 12f)
            lineTo(11f, 14.2f)
            lineTo(15.4f, 9.6f)
        }
    }

    /** 设置：两条滑轨与滑块。 */
    val Settings: ImageVector by lazy {
        strokeIcon("Settings") {
            moveTo(4f, 8f)
            lineTo(20f, 8f)
            moveTo(4f, 16f)
            lineTo(20f, 16f)
            moveTo(9f, 5.5f)
            lineTo(9f, 10.5f)
            moveTo(15f, 13.5f)
            lineTo(15f, 18.5f)
        }
    }

    /** 警告：三角感叹号。 */
    val Alert: ImageVector by lazy {
        strokeIcon("Alert") {
            moveTo(12f, 4f)
            lineTo(21f, 19.5f)
            lineTo(3f, 19.5f)
            close()
            moveTo(12f, 9.5f)
            lineTo(12f, 14f)
            moveTo(12f, 16.8f)
            lineTo(12f, 17.2f)
        }
    }

    /** 历史记录：时钟轮廓 + 指针。 */
    val History: ImageVector by lazy {
        strokeIcon("History") {
            moveTo(4f, 12f)
            arcTo(8f, 8f, 0f, true, true, 20f, 12f)
            arcTo(8f, 8f, 0f, true, true, 4f, 12f)
            moveTo(12f, 8f)
            lineTo(12f, 12f)
            lineTo(15f, 13.8f)
        }
    }

    /** Wi-Fi：三层信号弧 + 圆点。 */
    val Wifi: ImageVector by lazy {
        strokeIcon("Wifi") {
            moveTo(3.5f, 9.2f)
            curveTo(8.2f, 4.8f, 15.8f, 4.8f, 20.5f, 9.2f)
            moveTo(6.6f, 12.6f)
            curveTo(9.6f, 9.8f, 14.4f, 9.8f, 17.4f, 12.6f)
            moveTo(9.7f, 16f)
            curveTo(11f, 14.8f, 13f, 14.8f, 14.3f, 16f)
            moveTo(12f, 19f)
            lineTo(12f, 19.2f)
        }
    }

    /** 密码 / 钥匙：圆环加钥身。 */
    val Key: ImageVector by lazy {
        strokeIcon("Key") {
            moveTo(8f, 12f)
            arcTo(3.2f, 3.2f, 0f, true, true, 14.4f, 12f)
            arcTo(3.2f, 3.2f, 0f, true, true, 8f, 12f)
            moveTo(14.4f, 12f)
            lineTo(20.5f, 12f)
            moveTo(18f, 12f)
            lineTo(18f, 15f)
            moveTo(20.5f, 12f)
            lineTo(20.5f, 14.2f)
        }
    }

    /** 联系人：头像轮廓 + 肩线。 */
    val Person: ImageVector by lazy {
        strokeIcon("Person") {
            moveTo(8.5f, 8f)
            arcTo(3.5f, 3.5f, 0f, true, true, 15.5f, 8f)
            arcTo(3.5f, 3.5f, 0f, true, true, 8.5f, 8f)
            moveTo(5f, 20f)
            curveTo(5f, 16.2f, 8f, 14f, 12f, 14f)
            curveTo(16f, 14f, 19f, 16.2f, 19f, 20f)
        }
    }

    /** 电话：听筒。 */
    val Phone: ImageVector by lazy {
        strokeIcon("Phone") {
            moveTo(7f, 4f)
            lineTo(10f, 4f)
            lineTo(11f, 8f)
            lineTo(8.6f, 9.8f)
            curveTo(9.6f, 12.6f, 11.4f, 14.4f, 14.2f, 15.4f)
            lineTo(16f, 13f)
            lineTo(20f, 14f)
            lineTo(20f, 17f)
            curveTo(20f, 18.6f, 18.7f, 20f, 17f, 19.9f)
            curveTo(10f, 19.3f, 4.7f, 14f, 4.1f, 7f)
            curveTo(4f, 5.3f, 5.4f, 4f, 7f, 4f)
            close()
        }
    }

    /** 短信：对话气泡。 */
    val Message: ImageVector by lazy {
        strokeIcon("Message") {
            moveTo(4f, 5.5f)
            lineTo(20f, 5.5f)
            lineTo(20f, 16.5f)
            lineTo(11f, 16.5f)
            lineTo(7f, 20f)
            lineTo(7f, 16.5f)
            lineTo(4f, 16.5f)
            close()
            moveTo(8f, 9.5f)
            lineTo(16f, 9.5f)
            moveTo(8f, 12.8f)
            lineTo(13.5f, 12.8f)
        }
    }

    /** 邮件：信封。 */
    val Mail: ImageVector by lazy {
        strokeIcon("Mail") {
            moveTo(4f, 6f)
            lineTo(20f, 6f)
            lineTo(20f, 18f)
            lineTo(4f, 18f)
            close()
            moveTo(4f, 7f)
            lineTo(12f, 12.8f)
            lineTo(20f, 7f)
        }
    }

    /** 重试 / 刷新：环形箭头。 */
    val Refresh: ImageVector by lazy {
        strokeIcon("Refresh") {
            moveTo(20.5f, 15f)
            arcTo(9f, 9f, 0f, true, true, 18.4f, 5.7f)
            lineTo(21f, 9.2f)
            lineTo(14.4f, 9.2f)
        }
    }

    /** 保存 / 下载：向下箭头落入托盘底线。 */
    val Download: ImageVector by lazy {
        strokeIcon("Download") {
            moveTo(12f, 4f)
            lineTo(12f, 15f)
            moveTo(8f, 11f)
            lineTo(12f, 15f)
            lineTo(16f, 11f)
            moveTo(5f, 19.5f)
            lineTo(19f, 19.5f)
        }
    }

    /** 文档扫描：带折角的页面 + 文字行。 */
    val Document: ImageVector by lazy {
        strokeIcon("Document") {
            moveTo(6f, 3.5f)
            lineTo(14f, 3.5f)
            lineTo(19f, 8.5f)
            lineTo(19f, 20.5f)
            lineTo(6f, 20.5f)
            close()
            moveTo(14f, 3.5f)
            lineTo(14f, 8.5f)
            lineTo(19f, 8.5f)
            moveTo(9f, 12.5f)
            lineTo(16f, 12.5f)
            moveTo(9f, 16f)
            lineTo(14f, 16f)
        }
    }
}
