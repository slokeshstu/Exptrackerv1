package com.expensetracker.autofetch.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "expense_splits")
data class ExpenseSplitEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val expenseId: Long,
    val memberId: Long,
    val amountOwed: Double,
    val percentage: Double = 0.0
)
