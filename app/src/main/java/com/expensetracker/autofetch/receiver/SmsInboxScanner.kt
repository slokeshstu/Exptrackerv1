package com.expensetracker.autofetch.receiver

import android.content.Context
import android.content.pm.PackageManager
import android.provider.Telephony
import android.util.Log
import androidx.core.content.ContextCompat
import com.expensetracker.autofetch.data.repository.TransactionRepository
import com.expensetracker.autofetch.model.TransactionEntity
import com.expensetracker.autofetch.model.TransactionSource
import com.expensetracker.autofetch.parser.TransactionParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object SmsInboxScanner {
    private const val TAG = "SmsInboxScanner"
    private const val PREFS_NAME = "sms_sync_prefs"
    private const val KEY_LAST_SYNC_TIME = "last_sync_timestamp"

    suspend fun syncInbox(context: Context, repository: TransactionRepository): Int = withContext(Dispatchers.IO) {
        if (ContextCompat.checkSelfPermission(context, android.Manifest.permission.READ_SMS) != PackageManager.PERMISSION_GRANTED) {
            Log.d(TAG, "READ_SMS permission not granted, skipping inbox sync.")
            return@withContext 0
        }

        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val lastSyncTime = prefs.getLong(KEY_LAST_SYNC_TIME, 0L)

        // If last sync time was never set, initialize it to now so past inbox history is never fetched
        if (lastSyncTime <= 0L) {
            val now = System.currentTimeMillis()
            prefs.edit().putLong(KEY_LAST_SYNC_TIME, now).apply()
            Log.d(TAG, "Initialized last SMS sync time to $now. Skipping past messages.")
            return@withContext 0
        }

        var importedCount = 0
        val syncStartTime = System.currentTimeMillis()
        var newestSmsTime = lastSyncTime

        try {
            val projection = arrayOf(
                Telephony.Sms._ID,
                Telephony.Sms.BODY,
                Telephony.Sms.DATE,
                Telephony.Sms.ADDRESS
            )
            // Query ONLY messages received strictly after the last sync time
            val selection = "${Telephony.Sms.DATE} > ?"
            val selectionArgs = arrayOf(lastSyncTime.toString())
            val sortOrder = "${Telephony.Sms.DATE} ASC"

            val cursor = context.contentResolver.query(
                Telephony.Sms.Inbox.CONTENT_URI,
                projection,
                selection,
                selectionArgs,
                sortOrder
            )

            cursor?.use {
                val bodyIdx = it.getColumnIndexOrThrow(Telephony.Sms.BODY)
                val dateIdx = it.getColumnIndexOrThrow(Telephony.Sms.DATE)
                val addressIdx = it.getColumnIndexOrThrow(Telephony.Sms.ADDRESS)

                while (it.moveToNext()) {
                    val body = it.getString(bodyIdx) ?: continue
                    val date = it.getLong(dateIdx)
                    val sender = it.getString(addressIdx) ?: ""

                    if (date > newestSmsTime) {
                        newestSmsTime = date
                    }

                    // Strict check: must be a legitimate bank transaction message
                    if (!isLikelyBankSms(body)) {
                        continue
                    }

                    val parsed = TransactionParser.parse(
                        rawText = body,
                        source = TransactionSource.SMS,
                        timestamp = date
                    ) ?: continue

                    // Check if duplicate
                    if (repository.isDuplicate(parsed.amount, parsed.timestamp)) {
                        continue
                    }

                    val entity = TransactionEntity(
                        amount = parsed.amount,
                        currency = parsed.currency,
                        merchant = parsed.merchant,
                        category = parsed.category,
                        subCategory = parsed.subCategory,
                        description = "",
                        accountOrCard = parsed.accountOrCard,
                        type = parsed.type,
                        source = parsed.source,
                        rawText = parsed.rawText,
                        timestamp = parsed.timestamp,
                        dedupHash = parsed.dedupHash
                    )

                    val inserted = repository.insertTransaction(entity)
                    if (inserted) {
                        importedCount++
                        Log.i(TAG, "Imported inbox SMS transaction from $sender: ${parsed.amount} at ${parsed.merchant}")
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error syncing SMS inbox: ${e.message}", e)
        } finally {
            // Update lastSyncTime to now so subsequent syncs only query messages received after this point
            val updatedSyncTime = maxOf(syncStartTime, newestSmsTime)
            prefs.edit().putLong(KEY_LAST_SYNC_TIME, updatedSyncTime).apply()
            Log.d(TAG, "Updated last SMS sync time to $updatedSyncTime. Imported: $importedCount")
        }

        importedCount
    }

    private fun isLikelyBankSms(body: String): Boolean {
        val lower = body.lowercase()

        // Ignore OTPs, promo, recharge notifications, service reminders, etc.
        if (lower.contains("otp") || lower.contains("verification code") || lower.contains("secret code")) {
            return false
        }

        // Must have debit/spent indicators
        val hasDebitWord = lower.contains("debited") || lower.contains("spent") ||
                lower.contains("paid") || lower.contains("transferred") ||
                lower.contains("charged") || lower.contains("withdrawn") ||
                lower.contains("deducted") || lower.contains("sent rs") ||
                lower.contains("sent inr") || lower.contains("sent ₹") ||
                lower.contains("upi mandate")

        if (!hasDebitWord) return false

        // Must have financial/account indicators
        val hasFinancialIndicator = lower.contains("a/c") || lower.contains("acct") ||
                lower.contains("account") || lower.contains("card") ||
                lower.contains("upi") || lower.contains("vpa") ||
                lower.contains("bank") || lower.contains("hdfc") ||
                lower.contains("icici") || lower.contains("sbi") ||
                lower.contains("axis") || lower.contains("kotak")

        if (!hasFinancialIndicator) return false

        // Must have currency indicators
        val hasCurrency = lower.contains("rs") || lower.contains("inr") || lower.contains("₹")
        return hasCurrency
    }
}
