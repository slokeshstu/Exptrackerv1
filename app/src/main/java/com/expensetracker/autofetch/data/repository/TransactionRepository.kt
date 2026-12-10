package com.expensetracker.autofetch.data.repository

import android.content.Context
import com.expensetracker.autofetch.ExpenseApplication
import com.expensetracker.autofetch.data.local.CategorySpend
import com.expensetracker.autofetch.data.local.DeletedTransactionsTracker
import com.expensetracker.autofetch.data.local.TransactionDao
import com.expensetracker.autofetch.data.sync.GoogleSheetsSyncManager
import com.expensetracker.autofetch.model.TransactionEntity
import com.expensetracker.autofetch.model.TransactionSource
import com.expensetracker.autofetch.model.TransactionType
import kotlinx.coroutines.flow.Flow

class TransactionRepository(private val dao: TransactionDao) {

    val allTransactions: Flow<List<TransactionEntity>> = dao.getAllTransactions()

    suspend fun insertTransaction(transaction: TransactionEntity): Boolean {
        if (DeletedTransactionsTracker.isDeleted(
                context = ExpenseApplication.instance,
                dedupHash = transaction.dedupHash,
                amount = transaction.amount,
                timestamp = transaction.timestamp
            )
        ) {
            return false
        }
        val insertedRowId = dao.insertTransaction(transaction)
        return insertedRowId != -1L
    }

    suspend fun updateTransaction(transaction: TransactionEntity) {
        dao.updateTransaction(transaction)
    }

    suspend fun getAllTransactionsList(): List<TransactionEntity> = dao.getAllTransactionsList()

    suspend fun getLatestTransactionTimestamp(): Long? = dao.getLatestTransactionTimestamp()

    suspend fun syncAllTransactions(context: Context): Boolean {
        val list = dao.getAllTransactionsList()
        return GoogleSheetsSyncManager.syncAllTransactions(context, list)
    }

    suspend fun exists(hash: String): Boolean {
        return dao.getByHash(hash) != null
    }

    fun getTotalDebitsSince(startTime: Long): Flow<Double> =
        dao.getNetExpenseSince(startTime)

    fun getTotalCreditsSince(startTime: Long): Flow<Double> =
        dao.getTotalByTypeSince(TransactionType.CREDIT, startTime)

    fun getCategorySpendSince(startTime: Long): Flow<List<CategorySpend>> =
        dao.getCategorySpendSince(startTime)

    suspend fun delete(id: Long) {
        val entity = dao.getById(id)
        if (entity != null) {
            DeletedTransactionsTracker.markDeleted(
                context = ExpenseApplication.instance,
                dedupHash = entity.dedupHash,
                amount = entity.amount,
                timestamp = entity.timestamp
            )
        }
        dao.deleteById(id)
    }

    suspend fun deleteTransactionsBefore(timestamp: Long) = dao.deleteTransactionsBefore(timestamp)

    suspend fun deleteAllTransactions() = dao.deleteAllTransactions()

    suspend fun clearAllSubCategories() = dao.clearAllSubCategories()



    suspend fun isDuplicate(amount: Double, timestamp: Long): Boolean {
        return dao.findRecentDuplicate(amount, timestamp) != null
    }

    suspend fun isDuplicateOrDeleted(amount: Double, timestamp: Long, dedupHash: String): Boolean {
        if (DeletedTransactionsTracker.isDeleted(
                context = ExpenseApplication.instance,
                dedupHash = dedupHash,
                amount = amount,
                timestamp = timestamp
            )
        ) {
            return true
        }
        if (dao.getByHash(dedupHash) != null) {
            return true
        }
        return dao.findRecentDuplicate(amount, timestamp) != null
    }

    fun getTransactionsBetween(startTime: Long, endTime: Long): Flow<List<TransactionEntity>> =
        dao.getTransactionsBetween(startTime, endTime)

    fun getNetExpenseBetween(startTime: Long, endTime: Long): Flow<Double> =
        dao.getNetExpenseBetween(startTime, endTime)

    fun getCategorySpendBetween(startTime: Long, endTime: Long): Flow<List<CategorySpend>> =
        dao.getCategorySpendBetween(startTime, endTime)

    suspend fun applyRefund(amount: Double, merchant: String, description: String, targetTxId: Long? = null) {
        val debits = dao.getAllDebits()
        var match: TransactionEntity? = null

        if (targetTxId != null) {
            match = debits.firstOrNull { it.id == targetTxId }
        }
        if (match == null) {
            match = debits.firstOrNull { 
                it.merchant.equals(merchant, ignoreCase = true) || 
                (description.isNotBlank() && it.description.equals(description, ignoreCase = true))
            }
        }
        if (match == null && debits.isNotEmpty()) {
            match = debits.maxByOrNull { it.timestamp }
        }

        val refundNote = if (description.isNotBlank()) "(Refund: $description)" else "(Refunded)"

        if (match != null) {
            val newAmount = (match.amount - amount).coerceAtLeast(0.0)
            val updatedDesc = if (match.description.contains(refundNote, ignoreCase = true)) {
                match.description
            } else {
                "${match.description} $refundNote".trim()
            }
            dao.updateTransaction(match.copy(amount = newAmount, description = updatedDesc))
        } else {
            val newEntity = TransactionEntity(
                amount = 0.0,
                currency = "INR",
                merchant = merchant.ifBlank { "Refund" },
                category = "General",
                subCategory = "",
                description = "${description.ifBlank { "Refund / Reversal" }} $refundNote".trim(),
                accountOrCard = null,
                type = TransactionType.DEBIT,
                source = TransactionSource.MANUAL,
                rawText = "Manual Refund Entry",
                timestamp = System.currentTimeMillis(),
                dedupHash = "refund_${System.currentTimeMillis()}_${java.util.UUID.randomUUID()}"
            )
            dao.insertTransaction(newEntity)
        }
    }
}
