package com.expensetracker.autofetch.ui.screens.splitwise

import android.content.Context
import android.net.Uri
import java.io.File
import java.text.NumberFormat
import java.util.Locale

fun formatInr(amount: Double): String {
    val formatter = NumberFormat.getCurrencyInstance(Locale("en", "IN"))
    return formatter.format(amount)
}

fun saveReceiptImageToInternalStorage(context: Context, sourceUri: Uri): String? {
    return try {
        val receiptsDir = File(context.filesDir, "receipts")
        if (!receiptsDir.exists()) {
            receiptsDir.mkdirs()
        }
        val fileName = "receipt_${System.currentTimeMillis()}.jpg"
        val destFile = File(receiptsDir, fileName)
        context.contentResolver.openInputStream(sourceUri)?.use { input ->
            destFile.outputStream().use { output ->
                input.copyTo(output)
            }
        }
        Uri.fromFile(destFile).toString()
    } catch (e: Exception) {
        e.printStackTrace()
        null
    }
}
