package com.expensetracker.autofetch

import android.Manifest
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import com.expensetracker.autofetch.service.BankNotificationListener
import com.expensetracker.autofetch.ui.screens.DashboardScreen
import com.expensetracker.autofetch.ui.screens.TaskScreen
import com.expensetracker.autofetch.ui.screens.splitwise.SplitwiseScreen
import com.expensetracker.autofetch.ui.theme.ExpenseTrackerTheme
import com.expensetracker.autofetch.ui.viewmodel.SplitwiseViewModel
import com.expensetracker.autofetch.ui.viewmodel.SplitwiseViewModelFactory
import com.expensetracker.autofetch.ui.viewmodel.TaskViewModel
import com.expensetracker.autofetch.ui.viewmodel.TaskViewModelFactory
import com.expensetracker.autofetch.ui.viewmodel.TransactionViewModel
import com.expensetracker.autofetch.ui.viewmodel.TransactionViewModelFactory

class MainActivity : ComponentActivity() {

    private val transactionViewModel: TransactionViewModel by viewModels {
        TransactionViewModelFactory((application as ExpenseApplication).repository)
    }

    private val taskViewModel: TaskViewModel by viewModels {
        TaskViewModelFactory((application as ExpenseApplication).taskRepository)
    }

    private val splitwiseViewModel: SplitwiseViewModel by viewModels {
        SplitwiseViewModelFactory((application as ExpenseApplication).splitwiseRepository)
    }

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        checkPermissionStates()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        androidx.core.view.WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = true

        setContent {
            ExpenseTrackerTheme {
                val transactionState by transactionViewModel.uiState.collectAsState()
                val taskState by taskViewModel.uiState.collectAsState()
                var selectedTab by rememberSaveable { mutableIntStateOf(0) }

                Scaffold(
                    bottomBar = {
                        NavigationBar {
                            NavigationBarItem(
                                selected = selectedTab == 0,
                                onClick = { selectedTab = 0 },
                                icon = { Icon(Icons.Default.ReceiptLong, contentDescription = "Expenses") },
                                label = { Text("Expenses") }
                            )
                            NavigationBarItem(
                                selected = selectedTab == 1,
                                onClick = { selectedTab = 1 },
                                icon = { Icon(Icons.Default.CheckCircle, contentDescription = "Tasks") },
                                label = { Text("Tasks") }
                            )
                            NavigationBarItem(
                                selected = selectedTab == 2,
                                onClick = { selectedTab = 2 },
                                icon = { Icon(Icons.Default.Group, contentDescription = "Splitwise") },
                                label = { Text("Splitwise") }
                            )
                        }
                    }
                ) { paddingValues ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(paddingValues)
                    ) {
                        when (selectedTab) {
                            0 -> DashboardScreen(
                                state = transactionState,
                                onRequestSmsPermission = { requestSmsPermissions() },
                                onOpenNotificationSettings = { openNotificationListenerSettings() },
                                onDeleteTransaction = { id -> transactionViewModel.deleteTransaction(id) },
                                onAddTransaction = { amount, merchant, category, subCategory, description, type, account, timestamp ->
                                    transactionViewModel.addTransaction(amount, merchant, category, subCategory, description, type, account, timestamp)
                                },
                                onUpdateTransaction = { tx, amount, merchant, category, subCategory, description, type, account, newTimestamp ->
                                    transactionViewModel.updateTransaction(
                                        id = tx.id,
                                        amount = amount,
                                        merchant = merchant,
                                        category = category,
                                        subCategory = subCategory,
                                        description = description,
                                        type = type,
                                        accountOrCard = account,
                                        timestamp = newTimestamp,
                                        source = tx.source,
                                        rawText = tx.rawText,
                                        dedupHash = tx.dedupHash
                                    )
                                },
                                onExportToSheets = { exportToGoogleSheets() },
                                onEmailCsv = { emailCsvReport() },
                                onSyncToSheets = { ctx, callback ->
                                    transactionViewModel.syncToGoogleSheets(ctx, callback)
                                },
                                onDateFilterSelected = { filter ->
                                    transactionViewModel.setDateFilter(filter)
                                },
                                onCustomDateRangeSelected = { start, end ->
                                    transactionViewModel.setCustomDateRange(start, end)
                                },
                                onSyncSmsInbox = {
                                    transactionViewModel.syncSmsInbox(this@MainActivity)
                                }
                            )
                            1 -> TaskScreen(
                                state = taskState,
                                onFilterChanged = { filter -> taskViewModel.setFilter(filter) },
                                onSearchQueryChanged = { query -> taskViewModel.setSearchQuery(query) },
                                onAddTask = { title, desc, dueTime, priority ->
                                    taskViewModel.addTask(title, desc, dueTime, priority)
                                },
                                onUpdateCompletion = { task, completed ->
                                    taskViewModel.updateTaskCompletion(task, completed)
                                },
                                onPostponeTask = { task, newDue ->
                                    taskViewModel.postponeTask(task, newDue)
                                },
                                onDeleteTask = { id -> taskViewModel.deleteTask(id) }
                            )
                            2 -> SplitwiseScreen(splitwiseViewModel)
                        }
                    }
                }
            }
        }
    }

    private fun exportToGoogleSheets() {
        val transactions = transactionViewModel.uiState.value.transactions
        if (transactions.isEmpty()) {
            android.widget.Toast.makeText(this, "No transactions to export", android.widget.Toast.LENGTH_SHORT).show()
            return
        }
        try {
            val csvHeader = "ID,Timestamp,Description,Amount (INR),Type,Merchant,Category,SubCategory,Account/Card,Source\n"
            val dateFormat = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.getDefault())
            val csvRows = transactions.joinToString("\n") { tx ->
                val dateStr = dateFormat.format(java.util.Date(tx.timestamp))
                "${tx.id},\"$dateStr\",\"${tx.description.replace("\"", "\"\"")}\",${tx.amount},${tx.type},\"${tx.merchant.replace("\"", "\"\"")}\",\"${tx.category}\",\"${tx.subCategory}\",\"${tx.accountOrCard ?: ""}\",${tx.source}"
            }
            val csvContent = csvHeader + csvRows

            val file = java.io.File(cacheDir, "HandyBook_Export_${System.currentTimeMillis()}.csv")
            file.writeText(csvContent)

            val uri = androidx.core.content.FileProvider.getUriForFile(
                this,
                "$packageName.fileprovider",
                file
            )

            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/csv"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(intent, "Open / Save CSV Report"))
        } catch (e: Exception) {
            e.printStackTrace()
            android.widget.Toast.makeText(this, "Export failed: ${e.message}", android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    private fun emailCsvReport() {
        val transactions = transactionViewModel.uiState.value.transactions
        if (transactions.isEmpty()) {
            android.widget.Toast.makeText(this, "No transactions to email", android.widget.Toast.LENGTH_SHORT).show()
            return
        }
        try {
            val csvHeader = "ID,Timestamp,Description,Amount (INR),Type,Merchant,Category,SubCategory,Account/Card,Source\n"
            val dateFormat = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.getDefault())
            val csvRows = transactions.joinToString("\n") { tx ->
                val dateStr = dateFormat.format(java.util.Date(tx.timestamp))
                "${tx.id},\"$dateStr\",\"${tx.description.replace("\"", "\"\"")}\",${tx.amount},${tx.type},\"${tx.merchant.replace("\"", "\"\"")}\",\"${tx.category}\",\"${tx.subCategory}\",\"${tx.accountOrCard ?: ""}\",${tx.source}"
            }
            val csvContent = csvHeader + csvRows

            val file = java.io.File(cacheDir, "expense_report_${System.currentTimeMillis()}.csv")
            file.writeText(csvContent)

            val uri = androidx.core.content.FileProvider.getUriForFile(
                this,
                "${packageName}.fileprovider",
                file
            )

            val intent = Intent(Intent.ACTION_SEND).apply {
                setPackage("com.google.android.gm")
                type = "message/rfc822"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Expense Report - Handy Book")
                putExtra(Intent.EXTRA_TEXT, "Please find attached your latest expense report CSV.")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            try {
                startActivity(intent)
            } catch (_: Exception) {
                val fallbackIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "message/rfc822"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_SUBJECT, "Expense Report - Handy Book")
                    putExtra(Intent.EXTRA_TEXT, "Please find attached your latest expense report CSV.")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                startActivity(fallbackIntent)
            }
        } catch (e: Exception) {
            e.printStackTrace()
            android.widget.Toast.makeText(this, "Email export failed: ${e.message}", android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    override fun onResume() {
        super.onResume()
        checkPermissionStates()
    }

    private fun checkPermissionStates() {
        val hasSms = ContextCompat.checkSelfPermission(
            this, Manifest.permission.RECEIVE_SMS
        ) == PackageManager.PERMISSION_GRANTED

        val hasNotificationAccess = isNotificationListenerEnabled()
        transactionViewModel.updatePermissions(hasSms, hasNotificationAccess)

        val hasReadSms = ContextCompat.checkSelfPermission(
            this, Manifest.permission.READ_SMS
        ) == PackageManager.PERMISSION_GRANTED
        if (hasReadSms) {
            transactionViewModel.syncSmsInbox(this)
        }
    }

    private fun requestSmsPermissions() {
        val permissions = mutableListOf(
            Manifest.permission.RECEIVE_SMS,
            Manifest.permission.READ_SMS
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissions.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            permissions.add(Manifest.permission.SCHEDULE_EXACT_ALARM)
        }
        requestPermissionLauncher.launch(permissions.toTypedArray())
    }

    private fun openNotificationListenerSettings() {
        startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
    }

    private fun isNotificationListenerEnabled(): Boolean {
        val cn = ComponentName(this, BankNotificationListener::class.java)
        val flat = Settings.Secure.getString(contentResolver, "enabled_notification_listeners")
        return flat != null && flat.contains(cn.flattenToString())
    }
}
