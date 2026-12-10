package com.expensetracker.autofetch.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import android.util.Log
import com.expensetracker.autofetch.ExpenseApplication
import com.expensetracker.autofetch.model.TransactionEntity
import com.expensetracker.autofetch.model.TransactionSource
import com.expensetracker.autofetch.parser.BankSenderValidator
import com.expensetracker.autofetch.parser.TransactionParser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class SmsReceiver : BroadcastReceiver() {

    private val scope = CoroutineScope(Dispatchers.IO)

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return

        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        if (messages.isNullOrEmpty()) return

        // Concatenate multi-part messages
        val fullBody = messages.joinToString("") { it.messageBody ?: "" }
        val sender = messages[0].originatingAddress ?: "Unknown"
        val timestamp = messages[0].timestampMillis

        // Strictly verify that the sender is a legitimate bank / financial institution
        if (!BankSenderValidator.isBankSender(sender)) {
            Log.d("SmsReceiver", "Rejected SMS from non-bank sender: $sender")
            return
        }

        Log.d("SmsReceiver", "Received SMS from bank $sender: $fullBody")

        val parsed = TransactionParser.parse(
            rawText = fullBody,
            source = TransactionSource.SMS,
            timestamp = timestamp,
            sender = sender
        ) ?: return

        val pendingResult = goAsync()
        scope.launch {
            try {
                val repository = ExpenseApplication.instance.repository
                if (repository.isDuplicateOrDeleted(parsed.amount, parsed.timestamp, parsed.dedupHash)) {
                    Log.d("SmsReceiver", "Duplicate or user-deleted transaction skipped: ${parsed.amount}")
                    return@launch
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
                    Log.i("SmsReceiver", "Auto-saved transaction: ${parsed.amount} at ${parsed.merchant}")
                } else {
                    Log.d("SmsReceiver", "Duplicate transaction skipped: ${parsed.dedupHash}")
                }
            } catch (e: Exception) {
                Log.e("SmsReceiver", "Error saving SMS transaction: ${e.message}", e)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
