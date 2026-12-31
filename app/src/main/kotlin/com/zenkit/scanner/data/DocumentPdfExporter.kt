package com.zenkit.scanner.data

import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.zenkit.scanner.domain.DocumentFileName
import com.zenkit.scanner.domain.DocumentPage
import com.zenkit.scanner.domain.DocumentPdfImagePage
import com.zenkit.scanner.domain.DocumentPdfLayout
import com.zenkit.scanner.domain.DocumentPdfWriter
import java.io.File
import java.io.FileOutputStream

/** 应用私有目录下存放导出 PDF 的子目录名（filesDir/doc_exports，同时暴露给 FileProvider）。 */
const val DOCUMENT_EXPORT_DIR = "doc_exports"

const val PDF_MIME_TYPE = "application/pdf"

/** 保存到系统下载目录的结果。 */
sealed interface DownloadSaveResult {
    /** 已写入下载目录（MediaStore.Downloads，API 29+）。 */
    data class Saved(val name: String) : DownloadSaveResult

    /** 当前系统版本不支持 MediaStore.Downloads，需要界面通过 SAF CreateDocument 让用户选择位置。 */
    data object NeedsSaf : DownloadSaveResult

    data object Failed : DownloadSaveResult
}

/** 文档 PDF 导出抽象：便于 ViewModel 在 JVM 单测中替换。 */
interface DocumentPdfExporter {
    /** 渲染全部页面并生成 PDF 字节；无页面或渲染失败返回 null。 */
    fun buildPdf(pages: List<DocumentPage>, layout: DocumentPdfLayout): ByteArray?

    /** 生成 PDF 保存到应用目录（重名自动加序号），返回最终文件名；失败返回 null。 */
    fun saveToAppStorage(desiredName: String, pages: List<DocumentPage>, layout: DocumentPdfLayout): String?

    /** 生成 PDF 保存到系统下载目录；API 29+ 走 MediaStore，更低版本返回 [DownloadSaveResult.NeedsSaf]。 */
    fun saveToDownloads(desiredName: String, pages: List<DocumentPage>, layout: DocumentPdfLayout): DownloadSaveResult

    /** 通过 FileProvider 把应用目录中的 PDF 交给系统分享面板。 */
    fun share(fileName: String): Boolean

    /** 通过 FileProvider + ACTION_VIEW 把应用目录中的 PDF 交给外部应用打开。 */
    fun open(fileName: String): Boolean
}

/** Android 实现：页面渲染用 [DocumentImageProcessor]，PDF 写入应用目录 / 下载目录 / FileProvider。 */
class AndroidDocumentPdfExporter(
    context: Context,
    private val processor: DocumentProcessor = DocumentImageProcessor,
) : DocumentPdfExporter {

    private val appContext = context.applicationContext
    private val resolver get() = appContext.contentResolver
    private val exportDir: File get() = File(appContext.filesDir, DOCUMENT_EXPORT_DIR)

    override fun buildPdf(pages: List<DocumentPage>, layout: DocumentPdfLayout): ByteArray? {
        if (pages.isEmpty()) return null
        val images = ArrayList<DocumentPdfImagePage>(pages.size)
        for (page in pages) {
            val rendered = processor.renderJpeg(page) ?: return null
            images += DocumentPdfImagePage(jpeg = rendered.jpeg, width = rendered.width, height = rendered.height)
        }
        return DocumentPdfWriter.build(images, layout)
    }

    override fun saveToAppStorage(desiredName: String, pages: List<DocumentPage>, layout: DocumentPdfLayout): String? {
        val bytes = buildPdf(pages, layout) ?: return null
        val dir = exportDir
        if (!dir.isDirectory && !dir.mkdirs()) return null
        val name = DocumentFileName.uniqueName(desiredName, dir.list()?.toList().orEmpty())
        val file = File(dir, name)
        return try {
            FileOutputStream(file).use { out -> out.write(bytes) }
            if (file.length() > 0L) {
                name
            } else {
                runCatching { file.delete() }
                null
            }
        } catch (error: Exception) {
            runCatching { file.delete() }
            null
        }
    }

    override fun saveToDownloads(
        desiredName: String,
        pages: List<DocumentPage>,
        layout: DocumentPdfLayout,
    ): DownloadSaveResult {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return DownloadSaveResult.NeedsSaf
        val bytes = buildPdf(pages, layout) ?: return DownloadSaveResult.Failed
        return runCatching {
            val collection = MediaStore.Downloads.EXTERNAL_CONTENT_URI
            val existing = existingDownloadNames(collection)
            val name = DocumentFileName.uniqueName(desiredName, existing)
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, name)
                put(MediaStore.Downloads.MIME_TYPE, PDF_MIME_TYPE)
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = resolver.insert(collection, values) ?: return@runCatching DownloadSaveResult.Failed
            val written = runCatching {
                val stream = resolver.openOutputStream(uri) ?: error("无法打开输出流")
                stream.use { out -> out.write(bytes) }
            }.isSuccess
            if (!written) {
                runCatching { resolver.delete(uri, null, null) }
                return@runCatching DownloadSaveResult.Failed
            }
            val done = ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }
            runCatching { resolver.update(uri, done, null, null) }
            DownloadSaveResult.Saved(name)
        }.getOrDefault(DownloadSaveResult.Failed)
    }

    override fun share(fileName: String): Boolean {
        val uri = fileUri(fileName) ?: return false
        return runCatching {
            val send = Intent(Intent.ACTION_SEND).apply {
                type = PDF_MIME_TYPE
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, fileName)
                clipData = ClipData.newUri(resolver, fileName, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(send, "分享 PDF").apply {
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            appContext.startActivity(chooser)
            true
        }.getOrDefault(false)
    }

    override fun open(fileName: String): Boolean {
        val uri = fileUri(fileName) ?: return false
        return runCatching {
            val view = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, PDF_MIME_TYPE)
                clipData = ClipData.newUri(resolver, fileName, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(view, "用其他应用打开").apply {
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            appContext.startActivity(chooser)
            true
        }.getOrDefault(false)
    }

    private fun fileUri(fileName: String): Uri? {
        val file = File(exportDir, fileName)
        if (!file.isFile || file.length() <= 0L) return null
        return runCatching {
            FileProvider.getUriForFile(appContext, "${appContext.packageName}.fileprovider", file)
        }.getOrNull()
    }

    /** 查询下载目录顶层已有的文件名，避免重名覆盖（API 29+）。 */
    private fun existingDownloadNames(collection: Uri): List<String> {
        val names = mutableListOf<String>()
        runCatching {
            val projection = arrayOf(MediaStore.Downloads.DISPLAY_NAME)
            val selection = "${MediaStore.Downloads.RELATIVE_PATH} LIKE ?"
            val args = arrayOf("${Environment.DIRECTORY_DOWNLOADS}/%")
            resolver.query(collection, projection, selection, args, null)?.use { cursor ->
                while (cursor.moveToNext()) {
                    cursor.getString(0)?.let { names += it }
                }
            }
        }
        return names
    }
}

/** SAF 写入工具：API 26–28 的下载目录回退，把 PDF 字节写入用户通过 CreateDocument 选择的位置。 */
object DocumentPdfSafWriter {
    fun writeToUri(context: Context, uri: Uri, pdf: ByteArray): Boolean = runCatching {
        val stream = context.contentResolver.openOutputStream(uri) ?: return false
        stream.use { out -> out.write(pdf) }
        true
    }.getOrDefault(false)
}
