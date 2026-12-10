package com.expensetracker.autofetch.data.local

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object KhataBillAttachmentHelper {

    fun resolveBillFile(billUri: String?): File? {
        if (billUri.isNullOrBlank()) return null
        val path = if (billUri.startsWith("file://", ignoreCase = true)) {
            Uri.parse(billUri).path
        } else {
            billUri
        } ?: return null
        val file = File(path)
        return if (file.exists() && file.length() > 0L) file else null
    }

    fun isPdfBill(file: File): Boolean = file.extension.equals("pdf", ignoreCase = true)

    fun copyUriToInternalBill(context: Context, sourceUri: Uri): String? {
        return try {
            val billsDir = File(context.filesDir, "khata_bills").apply {
                if (!exists()) mkdirs()
            }
            val ext = inferExtension(context, sourceUri)
            val destFile = File(billsDir, "bill_${System.currentTimeMillis()}.$ext")
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                destFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            } ?: return null
            if (destFile.exists() && destFile.length() > 0L) destFile.absolutePath else null
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    fun copyTempFileToInternalBill(context: Context, tempFile: File): String? {
        return try {
            if (!tempFile.exists() || tempFile.length() <= 0L) return null
            val billsDir = File(context.filesDir, "khata_bills").apply {
                if (!exists()) mkdirs()
            }
            val destFile = File(billsDir, "bill_${System.currentTimeMillis()}.jpg")
            tempFile.inputStream().use { input ->
                destFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
            runCatching { tempFile.delete() }
            if (destFile.exists() && destFile.length() > 0L) destFile.absolutePath else null
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    suspend fun saveBillFilesToDownloads(
        context: Context,
        billFiles: List<File>
    ): Int = withContext(Dispatchers.IO) {
        val uniqueFiles = billFiles
            .filter { it.exists() && it.length() > 0L }
            .distinctBy { it.absolutePath }
        var savedCount = 0
        for (file in uniqueFiles) {
            val mimeType = when (file.extension.lowercase()) {
                "pdf" -> "application/pdf"
                "png" -> "image/png"
                "webp" -> "image/webp"
                else -> "image/jpeg"
            }
            val ok = saveSingleBillToDownloads(context, file.name, mimeType, file.readBytes())
            if (ok) savedCount++
        }
        savedCount
    }

    private fun saveSingleBillToDownloads(
        context: Context,
        fileName: String,
        mimeType: String,
        bytes: ByteArray
    ): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = context.contentResolver
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                    put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                    put(
                        MediaStore.MediaColumns.RELATIVE_PATH,
                        "${Environment.DIRECTORY_DOWNLOADS}/HandyBook_Bills"
                    )
                }
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                if (uri != null) {
                    resolver.openOutputStream(uri)?.use { it.write(bytes) }
                    true
                } else {
                    false
                }
            } else {
                @Suppress("DEPRECATION")
                val baseDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                val billsDir = File(baseDir, "HandyBook_Bills").apply {
                    if (!exists()) mkdirs()
                }
                val outFile = File(billsDir, fileName)
                outFile.writeBytes(bytes)
                true
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun inferExtension(context: Context, uri: Uri): String {
        val mime = context.contentResolver.getType(uri).orEmpty().lowercase()
        when {
            mime.contains("pdf") -> return "pdf"
            mime.contains("png") -> return "png"
            mime.contains("webp") -> return "webp"
            mime.contains("jpeg") || mime.contains("jpg") -> return "jpg"
        }
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val name = cursor.getString(0).orEmpty()
                        val ext = name.substringAfterLast('.', "").lowercase()
                        if (ext in listOf("pdf", "png", "webp", "jpg", "jpeg")) {
                            return if (ext == "jpeg") "jpg" else ext
                        }
                    }
                }
        }
        return "jpg"
    }
}
