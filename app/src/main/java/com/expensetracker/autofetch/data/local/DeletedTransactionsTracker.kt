package com.expensetracker.autofetch.data.local

import android.content.Context
import android.util.Log
import java.util.Locale

/**
 * Tracks transactions that were manually deleted by the user so that background
 * SMS scans and real-time SMS listeners never restore or re-import them.
 */
object DeletedTransactionsTracker {
    private const val TAG = "DeletedTxTracker"
    private const val PREFS_NAME = "deleted_transactions_tracker"
    private const val KEY_HASHES = "deleted_dedup_hashes"
    private const val KEY_AMOUNT_TIME_KEYS = "deleted_amount_time_keys"

    /**
     * Records a transaction as deleted by the user.
     */
    fun markDeleted(context: Context, dedupHash: String, amount: Double, timestamp: Long) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val hashes = prefs.getStringSet(KEY_HASHES, emptySet())?.toMutableSet() ?: mutableSetOf()
        val amountTimeKeys = prefs.getStringSet(KEY_AMOUNT_TIME_KEYS, emptySet())?.toMutableSet() ?: mutableSetOf()

        if (dedupHash.isNotEmpty()) {
            hashes.add(dedupHash)
        }

        // 3-minute sliding window bucket key: amount_bucket
        val timeBucket = timestamp / 180000L
        val amountTimeKey = "%.2f_%d".format(Locale.US, amount, timeBucket)
        amountTimeKeys.add(amountTimeKey)

        prefs.edit()
            .putStringSet(KEY_HASHES, hashes)
            .putStringSet(KEY_AMOUNT_TIME_KEYS, amountTimeKeys)
            .apply()

        Log.i(TAG, "Marked transaction as user-deleted: hash=$dedupHash, key=$amountTimeKey")
    }

    /**
     * Unmarks a transaction so it can be restored.
     */
    fun unmarkDeleted(context: Context, amount: Double, timestamp: Long, dedupHash: String? = null) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val amountTimeKeys = prefs.getStringSet(KEY_AMOUNT_TIME_KEYS, emptySet())?.toMutableSet() ?: mutableSetOf()
        val hashes = prefs.getStringSet(KEY_HASHES, emptySet())?.toMutableSet() ?: mutableSetOf()

        if (!dedupHash.isNullOrEmpty()) {
            hashes.remove(dedupHash)
        }

        val timeBucket = timestamp / 180000L
        for (offset in -3L..3L) {
            val key = "%.2f_%d".format(Locale.US, amount, timeBucket + offset)
            amountTimeKeys.remove(key)
        }

        prefs.edit()
            .putStringSet(KEY_HASHES, hashes)
            .putStringSet(KEY_AMOUNT_TIME_KEYS, amountTimeKeys)
            .apply()
    }

    /**
     * Checks if a transaction has previously been deleted by the user.
     */
    fun isDeleted(context: Context, dedupHash: String, amount: Double, timestamp: Long): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val hashes = prefs.getStringSet(KEY_HASHES, emptySet()) ?: emptySet()
        if (dedupHash.isNotEmpty() && hashes.contains(dedupHash)) {
            return true
        }

        val amountTimeKeys = prefs.getStringSet(KEY_AMOUNT_TIME_KEYS, emptySet()) ?: emptySet()
        val timeBucket = timestamp / 180000L
        // Check current bucket, previous bucket, and next bucket (to handle sliding ±3 min window)
        for (offset in -1L..1L) {
            val key = "%.2f_%d".format(Locale.US, amount, timeBucket + offset)
            if (amountTimeKeys.contains(key)) {
                return true
            }
        }

        return false
    }
}
