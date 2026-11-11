package com.expensetracker.autofetch.data.sync

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import com.expensetracker.autofetch.model.TransactionEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.TimeUnit

object GoogleSheetsSyncManager {
    private const val TAG = "GoogleSheetsSync"
    private const val PREFS_NAME = "sheets_sync_prefs"
    private const val KEY_WEB_URL = "web_app_url"
    private const val KEY_USER_NAME = "user_name"
    private const val KEY_USER_EMAIL = "user_email"

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val JSON = "application/json; charset=utf-8".toMediaType()

    fun getWebUrl(context: Context): String {
        val prefs: SharedPreferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_WEB_URL, "") ?: ""
    }

    fun saveWebUrl(context: Context, url: String) {
        val prefs: SharedPreferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_WEB_URL, url.trim()).apply()
        Log.d(TAG, "Saved Web URL: ${url.trim()}")
    }

    fun getSavedName(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_USER_NAME, "") ?: ""
    }

    fun getSavedEmail(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_USER_EMAIL, "") ?: ""
    }

    fun saveAccount(context: Context, name: String, email: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_USER_NAME, name).putString(KEY_USER_EMAIL, email).apply()
    }

    fun clearAccount(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().remove(KEY_USER_NAME).remove(KEY_USER_EMAIL).apply()
    }

    suspend fun syncAllTransactions(context: Context, transactions: List<TransactionEntity>): Boolean = withContext(Dispatchers.IO) {
        val urlStr = getWebUrl(context)
        if (urlStr.isBlank()) {
            Log.w(TAG, "Sync skipped: Web URL is blank.")
            return@withContext false
        }

        try {
            Log.d(TAG, "Syncing all ${transactions.size} transactions to Google Sheet using OkHttp...")

            val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())

            val txJsonList = transactions.joinToString(",") { tx ->
                val dateStr = dateFormat.format(Date(tx.timestamp))
                """
                {
                    "id": ${tx.id},
                    "timestamp": ${tx.timestamp},
                    "date": "$dateStr",
                    "type": "${tx.type}",
                    "amount": ${tx.amount},
                    "merchant": "${tx.merchant.replace("\"", "\\\"")}",
                    "category": "${tx.category}",
                    "subCategory": "${tx.subCategory}",
                    "accountOrCard": "${tx.accountOrCard ?: ""}",
                    "source": "${tx.source}"
                }
                """.trimIndent()
            }

            val jsonBody = """
                {
                    "batch": true,
                    "transactions": [$txJsonList]
                }
            """.trimIndent()

            val request = Request.Builder()
                .url(urlStr)
                .post(jsonBody.toRequestBody(JSON))
                .build()

            client.newCall(request).execute().use { response ->
                val responseText = response.body?.string() ?: "No body"
                Log.d(TAG, "Google Sheets Batch Response Code: ${response.code}, Body: $responseText")
                return@withContext response.isSuccessful
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error batch syncing to Google Sheets: ${e.message}", e)
            false
        }
    }

    suspend fun syncTransaction(context: Context, tx: TransactionEntity, action: String = "INSERT"): Boolean = withContext(Dispatchers.IO) {
        val urlStr = getWebUrl(context)
        if (urlStr.isBlank()) {
            Log.w(TAG, "Sync skipped: Web URL is blank.")
            return@withContext false
        }

        try {
            Log.d(TAG, "Syncing transaction ID ${tx.id} ($action) to Google Sheet using OkHttp...")

            val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
            val dateStr = dateFormat.format(Date(tx.timestamp))

            val jsonBody = """
                {
                    "action": "$action",
                    "id": ${tx.id},
                    "timestamp": ${tx.timestamp},
                    "date": "$dateStr",
                    "type": "${tx.type}",
                    "amount": ${tx.amount},
                    "merchant": "${tx.merchant.replace("\"", "\\\"")}",
                    "category": "${tx.category}",
                    "subCategory": "${tx.subCategory}",
                    "accountOrCard": "${tx.accountOrCard ?: ""}",
                    "source": "${tx.source}"
                }
            """.trimIndent()

            val request = Request.Builder()
                .url(urlStr)
                .post(jsonBody.toRequestBody(JSON))
                .build()

            client.newCall(request).execute().use { response ->
                val responseText = response.body?.string() ?: "No body"
                Log.d(TAG, "Google Sheets Response Code: ${response.code}, Body: $responseText")
                return@withContext response.isSuccessful
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error syncing to Google Sheets: ${e.message}", e)
            false
        }
    }

    suspend fun syncTransactionById(context: Context, txId: Long, action: String = "DELETE"): Boolean = withContext(Dispatchers.IO) {
        val urlStr = getWebUrl(context)
        if (urlStr.isBlank()) {
            Log.w(TAG, "Sync skipped: Web URL is blank.")
            return@withContext false
        }

        try {
            Log.d(TAG, "Syncing transaction ID $txId ($action) to Google Sheet using OkHttp...")

            val jsonBody = """
                {
                    "action": "$action",
                    "id": $txId
                }
            """.trimIndent()

            val request = Request.Builder()
                .url(urlStr)
                .post(jsonBody.toRequestBody(JSON))
                .build()

            client.newCall(request).execute().use { response ->
                val responseText = response.body?.string() ?: "No body"
                Log.d(TAG, "Google Sheets Response Code: ${response.code}, Body: $responseText")
                return@withContext response.isSuccessful
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error syncing to Google Sheets: ${e.message}", e)
            false
        }
    }
}
