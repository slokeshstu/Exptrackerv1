package com.expensetracker.autofetch.service

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.expensetracker.autofetch.ExpenseApplication
import com.expensetracker.autofetch.model.TransactionEntity
import com.expensetracker.autofetch.model.TransactionSource
import com.expensetracker.autofetch.parser.TransactionParser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BankNotificationListener : NotificationListenerService() {

    private val scope = CoroutineScope(Dispatchers.IO)

    // Recognized financial packages
    private val financialPackages = setOf(
        "com.google.android.apps.nbu.paisa.user", // Google Pay
        "com.phonepe.app",                       // PhonePe
        "net.one97.paytm",                        // Paytm
        "com.dreamplug.androidapp",               // CRED
        "com.snapwork.hdfc",                      // HDFC Bank
        "com.csam.icici.bank.imobile",            // ICICI Bank
        "com.axis.mobile",                        // Axis Bank
        "com.sbi.lotusintouch",                   // SBI YONO
        "com.kotak.mbanking",                     // Kotak 811
        "com.amazon.mShop.android.shopping"       // Amazon Pay
    )

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        // Completely disabled per user request to prevent push notification duplicates. Only SMS ingestion is used.
        return
    }
}
