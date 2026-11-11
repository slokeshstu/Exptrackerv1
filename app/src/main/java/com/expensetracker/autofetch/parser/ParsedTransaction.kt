package com.expensetracker.autofetch.parser

import com.expensetracker.autofetch.model.TransactionSource
import com.expensetracker.autofetch.model.TransactionType

data class ParsedTransaction(
    val amount: Double,
    val currency: String = "INR",
    val merchant: String,
    val category: String,
    val subCategory: String = "General",
    val accountOrCard: String?,
    val type: TransactionType,
    val source: TransactionSource,
    val rawText: String,
    val timestamp: Long,
    val dedupHash: String
)
