package com.expensetracker.autofetch.data.auth

import android.accounts.AccountManager
import android.content.Intent

object GoogleSignInHelper {
    fun createAccountPickerIntent(): Intent {
        return AccountManager.newChooseAccountIntent(
            null,
            null,
            arrayOf("com.google"),
            null,
            null,
            null,
            null
        )
    }
}
