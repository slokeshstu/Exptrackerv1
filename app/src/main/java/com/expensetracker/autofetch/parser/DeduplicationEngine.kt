package com.expensetracker.autofetch.parser

import java.security.MessageDigest
import java.util.Locale

object DeduplicationEngine {

    /**
     * Generates a deterministic hash for an incoming transaction.
     * Uses a 3-minute sliding window (180,000 ms) so that an SMS and a push notification
     * for the same swipe/payment resolve to the identical hash key.
     */
    fun generateHash(amount: Double, accountOrCard: String?, timestamp: Long): String {
        val normalizedAmount = String.format(Locale.US, "%.2f", amount)
        val normalizedAccount = accountOrCard?.takeLast(4)?.uppercase() ?: "UNKNOWN"
        val timeBucket = timestamp / 180000L // 3-minute bucket

        val rawKey = "${normalizedAmount}_${normalizedAccount}_$timeBucket"
        return sha256(rawKey)
    }

    private fun sha256(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }
}
