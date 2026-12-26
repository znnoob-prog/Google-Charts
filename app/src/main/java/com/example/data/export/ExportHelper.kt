package com.example.data.export

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.data.ChartDataFormatter
import com.example.data.sheets.SheetsRepository
import com.example.model.ChartDocument
import com.example.model.ExportFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object ExportHelper {

    fun buildTextPayload(
        document: ChartDocument,
        format: ExportFormat,
        sheetsRepository: SheetsRepository,
        transparentBg: Boolean,
        bgColorHex: Long,
    ): String = when (format) {
        ExportFormat.SVG -> ChartSvgExporter.generateSvg(document, transparentBg = transparentBg, bgColorHex = bgColorHex)
        ExportFormat.CSV -> ChartDataFormatter.toCsv(document.data)
        ExportFormat.JSON -> ChartSvgExporter.generateJson(document, sheetsRepository)
        ExportFormat.HTML -> ChartSvgExporter.generateHtml(document, bgColorHex = bgColorHex)
        else -> ""
    }

    suspend fun buildBytes(
        document: ChartDocument,
        format: ExportFormat,
        sheetsRepository: SheetsRepository,
        scale: Int,
        transparentBg: Boolean,
        includePdfTable: Boolean,
        bgColorHex: Long,
    ): ByteArray = withContext(Dispatchers.Default) {
        when (format) {
            ExportFormat.PNG -> ChartBitmapRenderer.renderPngBytes(document, scale, transparentBg, bgColorHex)
            ExportFormat.JPG -> ChartBitmapRenderer.renderJpgBytes(document, scale, bgColorHex)
            ExportFormat.PDF -> ChartBitmapRenderer.renderPdfBytes(document, includePdfTable, bgColorHex)
            ExportFormat.SVG, ExportFormat.CSV, ExportFormat.JSON, ExportFormat.HTML ->
                buildTextPayload(document, format, sheetsRepository, transparentBg, bgColorHex).toByteArray(Charsets.UTF_8)
        }
    }

    fun suggestedFileName(document: ChartDocument, format: ExportFormat): String {
        val base = document.config.title
            .lowercase()
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .ifBlank { "google_chart" }
        return "${base}.${format.extension}"
    }

    suspend fun shareExport(
        context: Context,
        document: ChartDocument,
        format: ExportFormat,
        bytes: ByteArray,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val file = File(exportDir, suggestedFileName(document, format))
            file.writeBytes(bytes)
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = format.mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, document.config.title)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, "Share ${format.label}").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        }
    }

    suspend fun writeToUri(context: Context, uri: Uri, bytes: ByteArray): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { stream ->
                    stream.write(bytes)
                    stream.flush()
                } ?: throw IllegalStateException("Could not open destination file.")
            }
        }

    fun copyText(context: Context, label: String, text: String) {
        val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cb.setPrimaryClip(ClipData.newPlainText(label, text))
    }
}
