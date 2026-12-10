package com.expensetracker.autofetch.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.expensetracker.autofetch.model.TransactionEntity
import com.expensetracker.autofetch.model.TransactionType
import kotlinx.coroutines.flow.Flow

data class CategorySpend(
    val category: String,
    val totalAmount: Double
)

@Dao
interface TransactionDao {

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTransaction(transaction: TransactionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun updateTransaction(transaction: TransactionEntity)

    @Query("SELECT * FROM transactions ORDER BY timestamp DESC")
    fun getAllTransactions(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions ORDER BY timestamp DESC")
    suspend fun getAllTransactionsList(): List<TransactionEntity>

    @Query("SELECT MAX(timestamp) FROM transactions")
    suspend fun getLatestTransactionTimestamp(): Long?

    @Query("SELECT * FROM transactions WHERE dedupHash = :hash LIMIT 1")
    suspend fun getByHash(hash: String): TransactionEntity?

    @Query("SELECT * FROM transactions WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): TransactionEntity?

    @Query("""
        SELECT COALESCE(SUM(amount), 0.0) 
        FROM transactions 
        WHERE type = :type AND timestamp >= :startTime
    """)
    fun getTotalByTypeSince(type: TransactionType, startTime: Long): Flow<Double>

    @Query("""
        SELECT COALESCE(
            (SELECT SUM(amount) FROM transactions WHERE type = 'DEBIT' AND timestamp >= :startTime), 0.0
        ) - COALESCE(
            (SELECT SUM(amount) FROM transactions WHERE type = 'REFUND' AND timestamp >= :startTime), 0.0
        )
    """)
    fun getNetExpenseSince(startTime: Long): Flow<Double>

    @Query("""
        SELECT category, 
               COALESCE(SUM(CASE WHEN type = 'DEBIT' THEN amount ELSE 0.0 END), 0.0) - 
               COALESCE(SUM(CASE WHEN type = 'REFUND' THEN amount ELSE 0.0 END), 0.0) as totalAmount 
        FROM transactions 
        WHERE type IN ('DEBIT', 'REFUND') AND timestamp >= :startTime 
        GROUP BY category 
        ORDER BY totalAmount DESC
    """)
    fun getCategorySpendSince(startTime: Long): Flow<List<CategorySpend>>

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM transactions WHERE timestamp < :timestamp")
    suspend fun deleteTransactionsBefore(timestamp: Long)

    @Query("DELETE FROM transactions")
    suspend fun deleteAllTransactions()

    @Query("UPDATE transactions SET subCategory = 'General'")
    suspend fun clearAllSubCategories()

    @Query("""
        SELECT * FROM transactions 
        WHERE ABS(timestamp - :timestamp) <= 180000 AND ABS(amount - :amount) < 0.01 
        LIMIT 1
    """)
    suspend fun findRecentDuplicate(amount: Double, timestamp: Long): TransactionEntity?

    @Query("SELECT * FROM transactions WHERE type = 'DEBIT'")
    suspend fun getAllDebits(): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE timestamp >= :startTime AND timestamp <= :endTime ORDER BY timestamp DESC")
    fun getTransactionsBetween(startTime: Long, endTime: Long): Flow<List<TransactionEntity>>

    @Query("""
        SELECT COALESCE(
            (SELECT SUM(amount) FROM transactions WHERE type = 'DEBIT' AND timestamp >= :startTime AND timestamp <= :endTime), 0.0
        ) - COALESCE(
            (SELECT SUM(amount) FROM transactions WHERE type = 'REFUND' AND timestamp >= :startTime AND timestamp <= :endTime), 0.0
        )
    """)
    fun getNetExpenseBetween(startTime: Long, endTime: Long): Flow<Double>

    @Query("""
        SELECT category, 
               COALESCE(SUM(CASE WHEN type = 'DEBIT' THEN amount ELSE 0.0 END), 0.0) - 
               COALESCE(SUM(CASE WHEN type = 'REFUND' THEN amount ELSE 0.0 END), 0.0) as totalAmount 
        FROM transactions 
        WHERE type IN ('DEBIT', 'REFUND') AND timestamp >= :startTime AND timestamp <= :endTime 
        GROUP BY category 
        ORDER BY totalAmount DESC
    """)
    fun getCategorySpendBetween(startTime: Long, endTime: Long): Flow<List<CategorySpend>>
}
