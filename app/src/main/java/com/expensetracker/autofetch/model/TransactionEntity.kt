package com.expensetracker.autofetch.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "transactions",
    indices = [
        Index(value = ["dedupHash"], unique = true),
        Index(value = ["timestamp"])
    ]
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val amount: Double,
    val currency: String = "INR",
    val merchant: String,
    val category: String,
    val subCategory: String = "General",
    val description: String = "",
    val accountOrCard: String?,
    val type: TransactionType,
    val source: TransactionSource,
    val rawText: String,
    val timestamp: Long,
    val dedupHash: String
)
