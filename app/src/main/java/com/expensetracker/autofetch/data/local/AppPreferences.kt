package com.expensetracker.autofetch.data.local

import android.accounts.AccountManager
import android.content.Context
import android.net.Uri
import androidx.core.content.edit
import com.expensetracker.autofetch.data.sync.GoogleSheetsSyncManager
import java.io.File
import java.util.Locale

object AppPreferences {
    private const val HOME_PREFS = "home_ui_prefs"
    private const val KEY_DISPLAY_NAME = "display_name"
    private const val KEY_HAS_PROFILE_AVATAR = "has_profile_avatar"
    private const val KEY_PROFILE_AVATAR_VERSION = "profile_avatar_version"
    private const val AVATAR_FILE_NAME = "profile_avatar.jpg"

    private const val SETTINGS_PREFS = "app_settings_prefs"
    private const val KEY_TASK_REMINDERS_ENABLED = "task_reminders_enabled"
    private const val KEY_BIOMETRIC_LOCK_ENABLED = "biometric_lock_enabled"
    private const val KEY_LOCK_ON_BACKGROUND = "lock_on_background"
    private const val KEY_PIVOT_EXCLUDED_CATEGORIES = "pivot_excluded_categories"

    val DEFAULT_PIVOT_EXCLUDED_CATEGORIES = setOf("Monthly Commitment", "Bill Payment")

    fun getPivotExcludedCategories(context: Context): Set<String> {
        val prefs = context.getSharedPreferences(SETTINGS_PREFS, Context.MODE_PRIVATE)
        if (!prefs.contains(KEY_PIVOT_EXCLUDED_CATEGORIES)) {
            return DEFAULT_PIVOT_EXCLUDED_CATEGORIES
        }
        val stored = prefs.getStringSet(KEY_PIVOT_EXCLUDED_CATEGORIES, null)
            ?: return DEFAULT_PIVOT_EXCLUDED_CATEGORIES
        return stored.map { it.trim() }.filter { it.isNotEmpty() }.toSet()
    }

    fun setPivotExcludedCategories(context: Context, excluded: Set<String>) {
        val prefs = context.getSharedPreferences(SETTINGS_PREFS, Context.MODE_PRIVATE)
        prefs.edit {
            putStringSet(
                KEY_PIVOT_EXCLUDED_CATEGORIES,
                HashSet(excluded.map { it.trim() }.filter { it.isNotEmpty() })
            )
        }
    }

    fun isPivotCategoryExcluded(category: String, excludedCategories: Set<String>): Boolean {
        val normalized = category.trim().lowercase(Locale.getDefault())
        if (normalized.isEmpty()) return false
        return excludedCategories.any { excl ->
            val normExcl = excl.trim().lowercase(Locale.getDefault())
            normalized == normExcl ||
                (normExcl == "monthly commitment" && normalized == "monthly commitments") ||
                (normExcl == "bill payment" && normalized == "bill payments")
        }
    }

    @Volatile
    private var externalLaunchTimestamp: Long = 0L

    fun markExternalActivityLaunch() {
        externalLaunchTimestamp = System.currentTimeMillis()
    }

    fun consumeRecentExternalLaunch(): Boolean {
        val ts = externalLaunchTimestamp
        externalLaunchTimestamp = 0L
        return ts > 0L && (System.currentTimeMillis() - ts) < 10_000L
    }

    fun getCustomDisplayName(context: Context): String {
        val prefs = context.getSharedPreferences(HOME_PREFS, Context.MODE_PRIVATE)
        return prefs.getString(KEY_DISPLAY_NAME, "") ?: ""
    }

    fun setCustomDisplayName(context: Context, name: String) {
        val prefs = context.getSharedPreferences(HOME_PREFS, Context.MODE_PRIVATE)
        prefs.edit { putString(KEY_DISPLAY_NAME, name.trim()) }
    }

    fun resolveDisplayName(context: Context): String {
        val custom = getCustomDisplayName(context)
        if (custom.isNotBlank()) return custom
        val savedName = GoogleSheetsSyncManager.getSavedName(context)
        if (savedName.isNotBlank()) return savedName
        val savedEmail = GoogleSheetsSyncManager.getSavedEmail(context)
        if (savedEmail.isNotBlank()) return formatUsernameFromEmail(savedEmail)
        val deviceEmail = try {
            AccountManager.get(context).getAccountsByType("com.google").firstOrNull()?.name ?: ""
        } catch (_: Exception) {
            ""
        }
        return if (deviceEmail.isNotBlank()) formatUsernameFromEmail(deviceEmail) else "User"
    }

    fun formatUsernameFromEmail(email: String): String {
        val raw = email.substringBefore("@")
            .replace(Regex("[._-]+"), " ")
            .trim()
        if (raw.isBlank()) return "User"
        return raw.split(Regex("\\s+"))
            .filter { it.isNotBlank() }
            .joinToString(" ") { part ->
                part.replaceFirstChar { ch ->
                    if (ch.isLowerCase()) ch.titlecase(Locale.getDefault()) else ch.toString()
                }
            }
    }

    fun isTaskRemindersEnabled(context: Context): Boolean {
        val prefs = context.getSharedPreferences(SETTINGS_PREFS, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_TASK_REMINDERS_ENABLED, true)
    }

    fun setTaskRemindersEnabled(context: Context, enabled: Boolean) {
        val prefs = context.getSharedPreferences(SETTINGS_PREFS, Context.MODE_PRIVATE)
        prefs.edit { putBoolean(KEY_TASK_REMINDERS_ENABLED, enabled) }
    }

    fun isBiometricLockEnabled(context: Context): Boolean {
        val prefs = context.getSharedPreferences(SETTINGS_PREFS, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_BIOMETRIC_LOCK_ENABLED, false)
    }

    fun setBiometricLockEnabled(context: Context, enabled: Boolean) {
        val prefs = context.getSharedPreferences(SETTINGS_PREFS, Context.MODE_PRIVATE)
        prefs.edit { putBoolean(KEY_BIOMETRIC_LOCK_ENABLED, enabled) }
    }

    fun isLockOnBackgroundEnabled(context: Context): Boolean {
        val prefs = context.getSharedPreferences(SETTINGS_PREFS, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_LOCK_ON_BACKGROUND, false)
    }

    fun setLockOnBackgroundEnabled(context: Context, enabled: Boolean) {
        val prefs = context.getSharedPreferences(SETTINGS_PREFS, Context.MODE_PRIVATE)
        prefs.edit { putBoolean(KEY_LOCK_ON_BACKGROUND, enabled) }
    }

    fun getProfileAvatarFile(context: Context): File? {
        val prefs = context.getSharedPreferences(HOME_PREFS, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(KEY_HAS_PROFILE_AVATAR, false)) return null
        val file = File(context.filesDir, AVATAR_FILE_NAME)
        return if (file.exists() && file.length() > 0L) file else null
    }

    fun getProfileAvatarVersion(context: Context): Long {
        val prefs = context.getSharedPreferences(HOME_PREFS, Context.MODE_PRIVATE)
        return prefs.getLong(KEY_PROFILE_AVATAR_VERSION, 0L)
    }

    fun saveProfileAvatarFromUri(context: Context, uri: Uri): Boolean {
        return try {
            val destFile = File(context.filesDir, AVATAR_FILE_NAME)
            val tempFile = File(context.filesDir, "$AVATAR_FILE_NAME.tmp")
            context.contentResolver.openInputStream(uri)?.use { input ->
                tempFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            } ?: return false

            if (!tempFile.exists() || tempFile.length() == 0L) {
                tempFile.delete()
                return false
            }
            if (destFile.exists()) destFile.delete()
            if (!tempFile.renameTo(destFile)) {
                tempFile.copyTo(destFile, overwrite = true)
                tempFile.delete()
            }

            val prefs = context.getSharedPreferences(HOME_PREFS, Context.MODE_PRIVATE)
            prefs.edit {
                putBoolean(KEY_HAS_PROFILE_AVATAR, true)
                putLong(KEY_PROFILE_AVATAR_VERSION, System.currentTimeMillis())
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    fun clearProfileAvatar(context: Context) {
        try {
            File(context.filesDir, AVATAR_FILE_NAME).delete()
        } catch (_: Exception) {}
        val prefs = context.getSharedPreferences(HOME_PREFS, Context.MODE_PRIVATE)
        prefs.edit {
            putBoolean(KEY_HAS_PROFILE_AVATAR, false)
            putLong(KEY_PROFILE_AVATAR_VERSION, System.currentTimeMillis())
        }
    }
}
