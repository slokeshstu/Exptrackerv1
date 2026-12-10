package com.expensetracker.autofetch.receiver

import android.content.Context
import android.content.pm.PackageManager
import android.provider.Telephony
import android.util.Log
import androidx.core.content.ContextCompat
import com.expensetracker.autofetch.data.repository.TransactionRepository
import com.expensetracker.autofetch.model.TransactionEntity
import com.expensetracker.autofetch.model.TransactionSource
import com.expensetracker.autofetch.parser.BankSenderValidator
import com.expensetracker.autofetch.parser.TransactionParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object SmsInboxScanner {
    private const val TAG = "SmsInboxScanner"
    private const val PREFS_NAME = "sms_sync_prefs"
    private const val KEY_LAST_SYNC_TIME = "last_sync_timestamp"

    suspend fun syncInbox(context: Context, repository: TransactionRepository): Int = withContext(Dispatchers.IO) {
        // Remove any previously auto-fetched SMS entries that were actually credit card payment credits
        try {
            repository.getAllTransactionsList()
                .filter {
                    it.source == TransactionSource.SMS &&
                        TransactionParser.isCreditCardPaymentCreditMessage(it.rawText)
                }
                .forEach { staleTx ->
                    repository.delete(staleTx.id)
                    Log.i(TAG, "Removed falsely recorded credit-card payment credit SMS: ${staleTx.amount}")
                }
        } catch (e: Exception) {
            Log.e(TAG, "Error cleaning stale credit-card payment credit entries: ${e.message}", e)
        }

        if (ContextCompat.checkSelfPermission(context, android.Manifest.permission.READ_SMS) != PackageManager.PERMISSION_GRANTED) {
            Log.d(TAG, "READ_SMS permission not granted, skipping inbox sync.")
            return@withContext 0
        }

        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val lastSyncTime = prefs.getLong(KEY_LAST_SYNC_TIME, 0L)

        // Look back 30 days (720 hours) so any delayed, missed, or unparsed SMS are reliably captured.
        // Built-in duplicate and user-deleted checks prevent any duplicate entries.
        val thirtyDaysAgo = System.currentTimeMillis() - 30L * 24 * 60 * 60 * 1000L
        val queryStartTime = thirtyDaysAgo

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
            // Query messages received at or after queryStartTime
            val selection = "${Telephony.Sms.DATE} >= ?"
            val selectionArgs = arrayOf(queryStartTime.toString())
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

                    // Strictly verify that the sender is a legitimate bank / financial institution
                    if (!BankSenderValidator.isBankSender(sender)) {
                        continue
                    }

                    // Strict check: must be a legitimate bank transaction message
                    if (!isLikelyBankSms(sender, body)) {
                        continue
                    }

                    val parsed = TransactionParser.parse(
                        rawText = body,
                        source = TransactionSource.SMS,
                        timestamp = date,
                        sender = sender
                    ) ?: continue

                    // Check if duplicate or user-deleted
                    if (repository.isDuplicateOrDeleted(parsed.amount, parsed.timestamp, parsed.dedupHash)) {
                        continue
                    }

                    val entity = TransactionEntity(
                        amount = parsed.amount,
                        currency = parsed.currency,
                        merchant = parsed.merchant,
                        category = parsed.category,
                        subCategory = "",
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

    private fun isLikelyBankSms(sender: String, body: String): Boolean {
        // Must be a verified bank sender
        if (!BankSenderValidator.isBankSender(sender)) {
            return false
        }

        val lower = body.lowercase()

        // Ignore OTPs, authentication messages, etc.
        if (TransactionParser.isOtpMessage(body)) {
            return false
        }

        // Ignore future debit reminders, scheduled mandates, credit card statements, and bills
        if (TransactionParser.isFutureOrStatementMessage(lower)) {
            return false
        }

        // Ignore credit card payment credited / received acknowledgments
        if (TransactionParser.isCreditCardPaymentCreditMessage(body)) {
            return false
        }

        // Ignore merchant receipts, order confirmations, policy receipts (e.g. PolicyBazaar)
        if (TransactionParser.isMerchantConfirmationMessage(lower)) {
            return false
        }

        // Must have debit/spent indicators (excluding future verbs)
        if (!TransactionParser.hasDebitIndicator(lower)) {
            return false
        }

        // Must have financial/account indicators or verified bank sender
        val hasFinancialIndicator = lower.contains("a/c") || lower.contains("acct") ||
                lower.contains("account") || lower.contains("card") || lower.contains("crd") ||
                lower.contains("upi") || lower.contains("vpa") || lower.contains("bal") ||
                lower.contains("txn") || lower.contains("ref") ||
                lower.contains("bank") || lower.contains("hdfc") ||
                lower.contains("icici") || lower.contains("sbi") ||
                lower.contains("axis") || lower.contains("kotak") ||
                BankSenderValidator.isBankSender(sender)

        if (!hasFinancialIndicator) return false

        // Must have currency indicators
        val hasCurrency = lower.contains("rs") || lower.contains("inr") || lower.contains("₹")
        return hasCurrency
    }
}
