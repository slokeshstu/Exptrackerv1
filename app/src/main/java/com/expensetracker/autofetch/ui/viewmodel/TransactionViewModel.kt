package com.expensetracker.autofetch.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.expensetracker.autofetch.data.local.CategorySpend
import com.expensetracker.autofetch.data.repository.TransactionRepository
import com.expensetracker.autofetch.model.TransactionEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar

enum class DateFilter(val label: String) {
    THIS_MONTH("This Month"),
    LAST_MONTH("Last Month"),
    LAST_3_MONTHS("Last 3 Months"),
    ALL_TIME("All Time"),
    CUSTOM("Custom Range")
}

data class Quadruple<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

data class DashboardUiState(
    val transactions: List<TransactionEntity> = emptyList(),
    val totalExpenseMonth: Double = 0.0,
    val totalIncomeMonth: Double = 0.0,
    val categoryBreakdown: List<CategorySpend> = emptyList(),
    val isNotificationListenerEnabled: Boolean = false,
    val isSmsPermissionGranted: Boolean = false,
    val selectedFilter: DateFilter = DateFilter.THIS_MONTH
)

class TransactionViewModel(
    private val repository: TransactionRepository
) : ViewModel() {

    init {
        viewModelScope.launch {
            val cal = Calendar.getInstance().apply {
                set(Calendar.YEAR, 2026)
                set(Calendar.MONTH, Calendar.NOVEMBER)
                set(Calendar.DAY_OF_MONTH, 1)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            repository.deleteTransactionsBefore(cal.timeInMillis)

            // Ensure last_sync_timestamp is initialized so historical SMS are never fetched
            val prefs = com.expensetracker.autofetch.ExpenseApplication.instance.getSharedPreferences("sms_sync_prefs", android.content.Context.MODE_PRIVATE)
            if (!prefs.contains("last_sync_timestamp")) {
                prefs.edit().putLong("last_sync_timestamp", System.currentTimeMillis()).apply()
            }
        }
    }

    val selectedDateFilter = MutableStateFlow(DateFilter.THIS_MONTH)

    private val permissionState = MutableStateFlow(Pair(false, false)) // (SMS, NotificationListener)

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<DashboardUiState> = combine(
        selectedDateFilter.flatMapLatest { filter ->
            val (start, end) = getDateRange(filter)
            combine(
                repository.getTransactionsBetween(start, end),
                repository.getNetExpenseBetween(start, end),
                repository.getTotalCreditsSince(start),
                repository.getCategorySpendBetween(start, end)
            ) { txList, debits, credits, categories ->
                Quadruple(txList, debits, credits, categories)
            }
        },
        permissionState
    ) { quad, permissions ->
        DashboardUiState(
            transactions = quad.first,
            totalExpenseMonth = quad.second,
            totalIncomeMonth = quad.third,
            categoryBreakdown = quad.fourth,
            isSmsPermissionGranted = permissions.first,
            isNotificationListenerEnabled = permissions.second,
            selectedFilter = selectedDateFilter.value
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = DashboardUiState()
    )

    val customDateRange = MutableStateFlow<Pair<Long, Long>?>(null)

    fun setDateFilter(filter: DateFilter) {
        selectedDateFilter.value = filter
    }

    fun setCustomDateRange(start: Long, end: Long) {
        customDateRange.value = Pair(start, end)
        selectedDateFilter.value = DateFilter.CUSTOM
    }

    private fun getDateRange(filter: DateFilter): Pair<Long, Long> {
        val cal = Calendar.getInstance()

        return when (filter) {
            DateFilter.THIS_MONTH -> {
                cal.set(Calendar.DAY_OF_MONTH, 1)
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                Pair(cal.timeInMillis, Long.MAX_VALUE)
            }
            DateFilter.LAST_MONTH -> {
                cal.add(Calendar.MONTH, -1)
                cal.set(Calendar.DAY_OF_MONTH, 1)
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                val start = cal.timeInMillis

                cal.set(Calendar.DAY_OF_MONTH, cal.getActualMaximum(Calendar.DAY_OF_MONTH))
                cal.set(Calendar.HOUR_OF_DAY, 23)
                cal.set(Calendar.MINUTE, 59)
                cal.set(Calendar.SECOND, 59)
                cal.set(Calendar.MILLISECOND, 999)
                val end = cal.timeInMillis
                Pair(start, end)
            }
            DateFilter.LAST_3_MONTHS -> {
                cal.add(Calendar.MONTH, -3)
                cal.set(Calendar.DAY_OF_MONTH, 1)
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                Pair(cal.timeInMillis, Long.MAX_VALUE)
            }
            DateFilter.ALL_TIME -> Pair(0L, Long.MAX_VALUE)
            DateFilter.CUSTOM -> customDateRange.value ?: Pair(0L, Long.MAX_VALUE)
        }
    }

    fun updatePermissions(hasSms: Boolean, hasNotificationAccess: Boolean) {
        permissionState.value = Pair(hasSms, hasNotificationAccess)
    }

    fun addTransaction(
        amount: Double,
        merchant: String,
        category: String,
        subCategory: String,
        description: String,
        type: com.expensetracker.autofetch.model.TransactionType,
        accountOrCard: String?,
        timestamp: Long = System.currentTimeMillis()
    ) {
        viewModelScope.launch {
            val cleanMerchant = merchant.ifEmpty { 
                when (type) {
                    com.expensetracker.autofetch.model.TransactionType.DEBIT -> "Manual Expense"
                    com.expensetracker.autofetch.model.TransactionType.CREDIT -> "Manual Income"
                    com.expensetracker.autofetch.model.TransactionType.REFUND -> "Manual Refund"
                }
            }

            if (type == com.expensetracker.autofetch.model.TransactionType.REFUND) {
                repository.applyRefund(amount, cleanMerchant, description)
                return@launch
            }

            val textForCat = description.ifBlank { cleanMerchant }
            val (deducedCat, deducedSubCat) = com.expensetracker.autofetch.parser.CategorizationEngine.categorize(textForCat)
            val finalCat = category.ifEmpty { deducedCat }
            val finalSubCat = subCategory.ifEmpty { deducedSubCat }
            val dedupHash = com.expensetracker.autofetch.parser.DeduplicationEngine.generateHash(amount, accountOrCard, timestamp)

            val entity = TransactionEntity(
                amount = amount,
                currency = "INR",
                merchant = cleanMerchant,
                category = finalCat,
                subCategory = finalSubCat,
                description = description,
                accountOrCard = accountOrCard?.takeIf { it.isNotBlank() },
                type = type,
                source = com.expensetracker.autofetch.model.TransactionSource.MANUAL,
                rawText = "Manual Entry by User",
                timestamp = timestamp,
                dedupHash = dedupHash
            )
            repository.insertTransaction(entity)
        }
    }

    fun updateTransaction(
        id: Long,
        amount: Double,
        merchant: String,
        category: String,
        subCategory: String,
        description: String,
        type: com.expensetracker.autofetch.model.TransactionType,
        accountOrCard: String?,
        timestamp: Long,
        source: com.expensetracker.autofetch.model.TransactionSource,
        rawText: String,
        dedupHash: String
    ) {
        viewModelScope.launch {
            val cleanMerchant = merchant.ifEmpty { 
                when (type) {
                    com.expensetracker.autofetch.model.TransactionType.DEBIT -> "Expense"
                    com.expensetracker.autofetch.model.TransactionType.CREDIT -> "Income"
                    com.expensetracker.autofetch.model.TransactionType.REFUND -> "Refund"
                }
            }

            if (type == com.expensetracker.autofetch.model.TransactionType.REFUND) {
                repository.applyRefund(amount, cleanMerchant, description, targetTxId = id)
                return@launch
            }
            val textForCat = description.ifBlank { cleanMerchant }
            val (deducedCat, deducedSubCat) = com.expensetracker.autofetch.parser.CategorizationEngine.categorize(textForCat)
            val finalCat = category.ifEmpty { deducedCat }
            val finalSubCat = subCategory.ifEmpty { deducedSubCat }

            val entity = TransactionEntity(
                id = id,
                amount = amount,
                currency = "INR",
                merchant = cleanMerchant,
                category = finalCat,
                subCategory = finalSubCat,
                description = description,
                accountOrCard = accountOrCard?.takeIf { it.isNotBlank() },
                type = type,
                source = source,
                rawText = rawText,
                timestamp = timestamp,
                dedupHash = dedupHash
            )
            repository.updateTransaction(entity)
        }
    }

    fun deleteTransaction(id: Long) {
        viewModelScope.launch {
            repository.delete(id)
        }
    }

    fun syncToGoogleSheets(context: android.content.Context, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val success = repository.syncAllTransactions(context)
            onResult(success)
        }
    }

    fun syncSmsInbox(context: android.content.Context, onComplete: ((Int) -> Unit)? = null) {
        viewModelScope.launch {
            val count = com.expensetracker.autofetch.receiver.SmsInboxScanner.syncInbox(context.applicationContext, repository)
            onComplete?.invoke(count)
        }
    }
}

class TransactionViewModelFactory(
    private val repository: TransactionRepository
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(TransactionViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return TransactionViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
