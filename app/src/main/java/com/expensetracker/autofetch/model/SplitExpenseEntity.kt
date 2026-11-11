package com.expensetracker.autofetch.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "split_expenses")
data class SplitExpenseEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val groupId: Long?, // null if between friends directly
    val title: String,
    val amount: Double,
    val paidByMemberId: Long,
    val date: Long = System.currentTimeMillis(),
    val splitType: String = "EQUALLY", // "EQUALLY", "EXACT", "PERCENTAGE"
    val receiptImageUri: String? = null
)
