package com.expensetracker.autofetch.data.local

import com.expensetracker.autofetch.model.TransactionEntity
import com.expensetracker.autofetch.model.TransactionSource
import com.expensetracker.autofetch.model.TransactionType
import com.expensetracker.autofetch.parser.DeduplicationEngine
import java.text.SimpleDateFormat
import java.util.Locale

object CsvDataImporter {

    fun parseCsv(csvText: String): List<TransactionEntity> {
        val dateFormat = SimpleDateFormat("yyyy-MM-dd H:mm", Locale.getDefault())
        val lines = csvText.trim().lines()
        if (lines.isEmpty()) return emptyList()
        val result = mutableListOf<TransactionEntity>()

        val headerTokens = splitCsvLine(lines.first().trim()).map { it.trim().lowercase() }
        val hasSubCategory = headerTokens.contains("subcategory") || headerTokens.contains("sub category") || headerTokens.contains("sub_category")

        for (line in lines.drop(1)) {
            val trimmed = line.trim()
            if (trimmed.isEmpty()) continue
            val tokens = splitCsvLine(trimmed)
            if (tokens.size < 9) continue
            val id = tokens[0].toLongOrNull() ?: 0L
            val timestampStr = tokens[1]
            val timestamp = try {
                dateFormat.parse(timestampStr)?.time ?: System.currentTimeMillis()
            } catch (_: Exception) {
                System.currentTimeMillis()
            }
            val description = tokens[2]
            val amount = tokens[3].toDoubleOrNull() ?: 0.0
            val type = try {
                TransactionType.valueOf(tokens[4].uppercase().trim())
            } catch (_: Exception) {
                TransactionType.DEBIT
            }
            val merchant = tokens[5]
            var category = tokens[6].trim()
            if (category.equals("Dry Frits", ignoreCase = true)) {
                category = "Dry Fruits"
            }
            val accountOrCard = if (tokens.size >= 10 && hasSubCategory) {
                tokens[8].trim().ifBlank { null }
            } else {
                tokens[7].trim().ifBlank { null }
            }
            val sourceStr = if (tokens.size >= 10 && hasSubCategory) {
                tokens[9]
            } else {
                tokens[8]
            }
            val source = try {
                TransactionSource.valueOf(sourceStr.uppercase().trim())
            } catch (_: Exception) {
                TransactionSource.SMS
            }
            val dedupHash = DeduplicationEngine.generateHash(amount, accountOrCard, timestamp)

            result.add(
                TransactionEntity(
                    id = id,
                    amount = amount,
                    currency = "INR",
                    merchant = merchant,
                    category = category,
                    subCategory = "",
                    description = description,
                    accountOrCard = accountOrCard,
                    type = type,
                    source = source,
                    rawText = "CSV: $description",
                    timestamp = timestamp,
                    dedupHash = dedupHash
                )
            )
        }
        return result
    }

    private fun splitCsvLine(line: String): List<String> {
        val tokens = mutableListOf<String>()
        val sb = StringBuilder()
        var inQuotes = false
        for (c in line) {
            when {
                c == '\"' -> inQuotes = !inQuotes
                c == ',' && !inQuotes -> {
                    tokens.add(sb.toString().trim())
                    sb.clear()
                }
                else -> sb.append(c)
            }
        }
        tokens.add(sb.toString().trim())
        return tokens
    }
}
