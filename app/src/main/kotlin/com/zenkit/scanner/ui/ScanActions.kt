package com.zenkit.scanner.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri

/** 复制文本到系统剪贴板；失败时返回 false，由调用方给出提示。 */
internal fun copyScanText(context: Context, text: String): Boolean {
    val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return false
    return runCatching {
        manager.setPrimaryClip(ClipData.newPlainText("扫描结果", text))
    }.isSuccess
}

/** 调起系统浏览器打开经校验的 http / https 链接。 */
internal fun openScanUrl(context: Context, url: String): Boolean {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
    return runCatching { context.startActivity(intent) }.isSuccess
}

/** 通过系统分享面板分享扫描结果文本。 */
internal fun shareScanText(context: Context, text: String): Boolean {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    val chooser = Intent.createChooser(send, "分享扫描结果")
    return runCatching { context.startActivity(chooser) }.isSuccess
}
