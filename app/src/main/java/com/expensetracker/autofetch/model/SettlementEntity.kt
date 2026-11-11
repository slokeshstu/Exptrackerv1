package com.expensetracker.autofetch.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "split_settlements")
data class SettlementEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val groupId: Long?,
    val payerMemberId: Long,
    val payeeMemberId: Long,
    val amount: Double,
    val date: Long = System.currentTimeMillis()
)
