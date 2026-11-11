package com.expensetracker.autofetch.data.local

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.core.content.FileProvider
import com.expensetracker.autofetch.model.TransactionEntity
import com.expensetracker.autofetch.model.TransactionSource
import com.expensetracker.autofetch.model.TransactionType
import com.expensetracker.autofetch.parser.DeduplicationEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object DatabaseBackupManager {
    private const val TAG = "DatabaseBackupManager"

    suspend fun exportTransactions(context: Context, transactionDao: TransactionDao): Boolean = withContext(Dispatchers.IO) {
        try {
            val transactions = transactionDao.getAllTransactionsList()
            val jsonArray = JSONArray()

            for (tx in transactions) {
                val obj = JSONObject().apply {
                    put("id", tx.id)
                    put("amount", tx.amount)
                    put("currency", tx.currency)
                    put("merchant", tx.merchant)
                    put("category", tx.category)
                    put("subCategory", tx.subCategory)
                    put("description", tx.description)
                    put("accountOrCard", tx.accountOrCard ?: JSONObject.NULL)
                    put("type", tx.type.name)
                    put("source", tx.source.name)
                    put("rawText", tx.rawText)
                    put("timestamp", tx.timestamp)
                    put("dedupHash", tx.dedupHash)
                }
                jsonArray.put(obj)
            }

            val timestampStr = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
            val fileName = "HandyBook_Backup_$timestampStr.json"
            val file = File(context.cacheDir, fileName)
            file.writeText(jsonArray.toString(2))

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )

            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/json"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Handy Book Database Backup ($timestampStr)")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            val chooser = Intent.createChooser(intent, "Backup to Google Drive / File").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to export transactions: ${e.message}", e)
            false
        }
    }

    suspend fun exportTransactionsLocally(context: Context, transactionDao: TransactionDao): Boolean = withContext(Dispatchers.IO) {
        try {
            val transactions = transactionDao.getAllTransactionsList()
            val jsonArray = JSONArray()

            for (tx in transactions) {
                val obj = JSONObject().apply {
                    put("id", tx.id)
                    put("amount", tx.amount)
                    put("currency", tx.currency)
                    put("merchant", tx.merchant)
                    put("category", tx.category)
                    put("subCategory", tx.subCategory)
                    put("description", tx.description)
                    put("accountOrCard", tx.accountOrCard ?: JSONObject.NULL)
                    put("type", tx.type.name)
                    put("source", tx.source.name)
                    put("rawText", tx.rawText)
                    put("timestamp", tx.timestamp)
                    put("dedupHash", tx.dedupHash)
                }
                jsonArray.put(obj)
            }

            val timestampStr = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
            val fileName = "HandyBook_Backup_$timestampStr.json"
            val jsonContent = jsonArray.toString(2)

            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                val resolver = context.contentResolver
                val contentValues = android.content.ContentValues().apply {
                    put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                    put(android.provider.MediaStore.MediaColumns.MIME_TYPE, "application/json")
                    put(android.provider.MediaStore.MediaColumns.RELATIVE_PATH, android.os.Environment.DIRECTORY_DOWNLOADS)
                }
                val uri = resolver.insert(android.provider.MediaStore.Files.getContentUri("external"), contentValues)
                if (uri != null) {
                    resolver.openOutputStream(uri)?.use { outputStream ->
                        outputStream.write(jsonContent.toByteArray())
                    }
                    withContext(Dispatchers.Main) {
                        android.widget.Toast.makeText(context, "Saved locally to Downloads folder!", android.widget.Toast.LENGTH_LONG).show()
                    }
                    true
                } else {
                    false
                }
            } else {
                val downloadsDir = android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS)
                if (!downloadsDir.exists()) downloadsDir.mkdirs()
                val file = File(downloadsDir, fileName)
                file.writeText(jsonContent)
                withContext(Dispatchers.Main) {
                    android.widget.Toast.makeText(context, "Saved locally to: ${file.absolutePath}", android.widget.Toast.LENGTH_LONG).show()
                }
                true
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to export transactions locally: ${e.message}", e)
            withContext(Dispatchers.Main) {
                android.widget.Toast.makeText(context, "Local backup failed: ${e.message}", android.widget.Toast.LENGTH_SHORT).show()
            }
            false
        }
    }

    suspend fun importTransactions(context: Context, uri: Uri, transactionDao: TransactionDao): Int = withContext(Dispatchers.IO) {
        var importedCount = 0
        try {
            val fileContent = context.contentResolver.openInputStream(uri)?.use { inputStream ->
                inputStream.bufferedReader().use { it.readText() }
            } ?: return@withContext 0

            if (fileContent.trim().startsWith("ID,") || fileContent.contains("Amount (INR)")) {
                val csvList = CsvDataImporter.parseCsv(fileContent)
                val existingList = transactionDao.getAllTransactionsList()
                for (item in csvList) {
                    val match = existingList.firstOrNull { it.id == item.id }
                        ?: existingList.firstOrNull {
                            Math.abs(it.timestamp - item.timestamp) <= 180000 && Math.abs(it.amount - item.amount) < 0.01
                        }
                        ?: existingList.firstOrNull { it.dedupHash == item.dedupHash }
                    if (match != null) {
                        transactionDao.updateTransaction(
                            match.copy(
                                amount = item.amount,
                                currency = item.currency,
                                merchant = item.merchant,
                                category = item.category,
                                subCategory = item.subCategory,
                                description = item.description,
                                accountOrCard = item.accountOrCard,
                                type = item.type,
                                source = item.source,
                                timestamp = item.timestamp
                            )
                        )
                    } else {
                        transactionDao.insertTransaction(item.copy(id = 0))
                    }
                    importedCount++
                }
                return@withContext importedCount
            }

            val jsonArray = JSONArray(fileContent)
            for (i in 0 until jsonArray.length()) {
                try {
                    val obj = jsonArray.getJSONObject(i)
                    val amount = obj.optDouble("amount", 0.0)
                    val currency = obj.optString("currency", "INR")
                    val merchant = obj.optString("merchant", "Unknown")
                    val category = obj.optString("category", "General")
                    val subCategory = obj.optString("subCategory", "General")
                    val description = obj.optString("description", "")
                    val accountOrCard = if (obj.has("accountOrCard") && !obj.isNull("accountOrCard")) {
                        obj.optString("accountOrCard")
                    } else {
                        null
                    }
                    val typeStr = obj.optString("type", "DEBIT")
                    val type = try {
                        TransactionType.valueOf(typeStr)
                    } catch (_: Exception) {
                        TransactionType.DEBIT
                    }

                    val sourceStr = obj.optString("source", "MANUAL")
                    val source = try {
                        TransactionSource.valueOf(sourceStr)
                    } catch (_: Exception) {
                        TransactionSource.MANUAL
                    }

                    val rawText = obj.optString("rawText", "")
                    val timestamp = obj.optLong("timestamp", System.currentTimeMillis())
                    var dedupHash = obj.optString("dedupHash", "")
                    if (dedupHash.isBlank()) {
                        dedupHash = DeduplicationEngine.generateHash(amount, accountOrCard, timestamp)
                    }

                    // Duplicate check / upsert
                    val existing = transactionDao.getByHash(dedupHash)
                    if (existing != null) {
                        val updated = existing.copy(
                            amount = amount,
                            currency = currency,
                            merchant = merchant,
                            category = category,
                            subCategory = subCategory,
                            description = description,
                            accountOrCard = accountOrCard,
                            type = type,
                            source = source,
                            rawText = rawText,
                            timestamp = timestamp
                        )
                        transactionDao.updateTransaction(updated)
                        importedCount++
                    } else {
                        val newEntity = TransactionEntity(
                            id = 0,
                            amount = amount,
                            currency = currency,
                            merchant = merchant,
                            category = category,
                            subCategory = subCategory,
                            description = description,
                            accountOrCard = accountOrCard,
                            type = type,
                            source = source,
                            rawText = rawText,
                            timestamp = timestamp,
                            dedupHash = dedupHash
                        )
                        val rowId = transactionDao.insertTransaction(newEntity)
                        if (rowId != -1L) {
                            importedCount++
                        }
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Error parsing transaction at index $i: ${e.message}", e)
                }
            }
            Log.d(TAG, "Successfully imported $importedCount transactions from backup.")
            importedCount
        } catch (e: Exception) {
            Log.e(TAG, "Failed to import transactions: ${e.message}", e)
            -1
        }
    }
}
