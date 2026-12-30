package com.zenkit.scanner.data

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.zenkit.scanner.domain.ScanHistoryExport
import com.zenkit.scanner.domain.ScanResult
import java.io.File

/** 扫描历史本地导出：写入用户选择的文件，或生成缓存文件后通过系统分享面板发送。 */
object ScanHistoryExporter {
    private const val EXPORT_DIR = "exports"
    private const val FILE_PREFIX = "scanner-history-"

    /** 将历史记录以 UTF-8 CSV 写入 SAF 返回的目标 Uri。 */
    fun writeToUri(context: Context, uri: Uri, items: List<ScanResult>): Boolean {
        if (items.isEmpty()) return false
        return runCatching {
            val stream = context.contentResolver.openOutputStream(uri) ?: return false
            stream.use { output ->
                output.write(ScanHistoryExport.csv(items).toByteArray(Charsets.UTF_8))
            }
            true
        }.getOrDefault(false)
    }

    /** 在应用缓存目录生成 CSV 并通过 FileProvider 调起系统分享面板，不申请存储权限。 */
    fun shareCsv(context: Context, items: List<ScanResult>): Boolean {
        if (items.isEmpty()) return false
        return runCatching {
            val dir = File(context.cacheDir, EXPORT_DIR).apply { mkdirs() }
            val file = File(dir, ScanHistoryExport.fileName(System.currentTimeMillis()))
            file.writeText(ScanHistoryExport.csv(items), Charsets.UTF_8)
            pruneOldExports(dir, keep = file)

            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val send = Intent(Intent.ACTION_SEND).apply {
                type = ScanHistoryExport.MIME_TYPE
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "扫描历史")
                clipData = ClipData.newUri(context.contentResolver, "扫描历史", uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(send, "分享扫描历史").apply {
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(chooser)
            true
        }.getOrDefault(false)
    }

    private fun pruneOldExports(dir: File, keep: File) {
        dir.listFiles()
            ?.filter { it.isFile && it.name.startsWith(FILE_PREFIX) && it.name.endsWith(".csv") && it != keep }
            ?.forEach { it.delete() }
    }
}
