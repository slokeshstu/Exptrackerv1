package com.expensetracker.autofetch.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.expensetracker.autofetch.data.local.AppPreferences
import com.expensetracker.autofetch.data.local.CategorySpend
import com.expensetracker.autofetch.data.repository.TransactionRepository
import com.expensetracker.autofetch.model.TransactionEntity
import com.expensetracker.autofetch.model.TransactionType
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
    val allTransactions: List<TransactionEntity> = emptyList(),
    val totalExpenseMonth: Double = 0.0,
    val totalIncomeMonth: Double = 0.0,
    val pivotTransactionCount: Int = 0,
    val categoryBreakdown: List<CategorySpend> = emptyList(),
    val isNotificationListenerEnabled: Boolean = false,
    val isSmsPermissionGranted: Boolean = false,
    val selectedFilter: DateFilter = DateFilter.THIS_MONTH,
    val selectedCategories: Set<String> = emptySet(),
    val pivotExcludedCategories: Set<String> = AppPreferences.DEFAULT_PIVOT_EXCLUDED_CATEGORIES,
    val minAmount: Double? = null,
    val maxAmount: Double? = null
)

class TransactionViewModel(
    private val repository: TransactionRepository
) : ViewModel() {

    init {
        viewModelScope.launch {
            // Run inbox sync to capture recent SMS if permission is granted
            com.expensetracker.autofetch.receiver.SmsInboxScanner.syncInbox(
                com.expensetracker.autofetch.ExpenseApplication.instance,
                repository
            )

            // Ensure last_sync_timestamp is initialized
            val prefs = com.expensetracker.autofetch.ExpenseApplication.instance.getSharedPreferences("sms_sync_prefs", android.content.Context.MODE_PRIVATE)
            if (!prefs.contains("last_sync_timestamp")) {
                prefs.edit().putLong("last_sync_timestamp", System.currentTimeMillis()).apply()
            }
        }
    }

    val selectedDateFilter = MutableStateFlow(DateFilter.THIS_MONTH)
    val customDateRange = MutableStateFlow<Pair<Long, Long>?>(null)
    val selectedCategories = MutableStateFlow<Set<String>>(emptySet())
    val pivotExcludedCategories = MutableStateFlow(
        AppPreferences.getPivotExcludedCategories(com.expensetracker.autofetch.ExpenseApplication.instance)
    )
    val minAmount = MutableStateFlow<Double?>(null)
    val maxAmount = MutableStateFlow<Double?>(null)

    private val permissionState = MutableStateFlow(Pair(false, false)) // (SMS, NotificationListener)

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<DashboardUiState> = combine(
        combine(selectedDateFilter, customDateRange) { filter, _ -> filter }.flatMapLatest { filter ->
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
        repository.allTransactions,
        permissionState,
        combine(selectedCategories, pivotExcludedCategories) { selected, excluded -> selected to excluded },
        combine(minAmount, maxAmount) { min, max -> min to max }
    ) { quad, allTxList, permissions, categoryPair, amountRange ->
        val categories = categoryPair.first
        val excludedCategories = categoryPair.second
        val minAmt = amountRange.first
        val maxAmt = amountRange.second
        val rawTxList = quad.first

        // Filter transactions by Categories (if any selected) and Amount Range (from / to)
        val filteredTxList = rawTxList.filter { tx ->
            val matchesCategory = categories.isEmpty() || categories.any { it.equals(tx.category, ignoreCase = true) }
            val matchesMin = minAmt == null || tx.amount >= minAmt
            val matchesMax = maxAmt == null || tx.amount <= maxAmt
            matchesCategory && matchesMin && matchesMax
        }

        // Expense Pivot excludes unselected pivot categories (by default Monthly Commitment & Bill Payment)
        // unless the user has explicitly selected specific categories via the Category filter chip.
        val pivotTxList = if (categories.isNotEmpty()) {
            filteredTxList
        } else {
            filteredTxList.filter { tx ->
                !AppPreferences.isPivotCategoryExcluded(tx.category, excludedCategories)
            }
        }

        val hasCustomFilter = categories.isNotEmpty() || minAmt != null || maxAmt != null
        val pivotExpenseTxList = pivotTxList.filter {
            it.type == TransactionType.DEBIT || it.type == TransactionType.REFUND
        }

        val totalExpense = run {
            val debits = pivotExpenseTxList.filter { it.type == TransactionType.DEBIT }.sumOf { it.amount }
            val refunds = pivotExpenseTxList.filter { it.type == TransactionType.REFUND }.sumOf { it.amount }
            (debits - refunds).coerceAtLeast(0.0)
        }

        val totalIncome = if (hasCustomFilter) {
            filteredTxList.filter { it.type == TransactionType.CREDIT }.sumOf { it.amount }
        } else {
            quad.third
        }

        val categoryBreakdown = pivotExpenseTxList
            .groupBy { it.category.trim().ifBlank { "Other" } }
            .map { (c, list) ->
                val d = list.filter { it.type == TransactionType.DEBIT }.sumOf { it.amount }
                val r = list.filter { it.type == TransactionType.REFUND }.sumOf { it.amount }
                CategorySpend(c, (d - r).coerceAtLeast(0.0))
            }
            .filter { it.totalAmount > 0 }
            .sortedByDescending { it.totalAmount }

        DashboardUiState(
            transactions = filteredTxList,
            allTransactions = allTxList,
            totalExpenseMonth = totalExpense,
            totalIncomeMonth = totalIncome,
            pivotTransactionCount = pivotTxList.size,
            categoryBreakdown = categoryBreakdown,
            isSmsPermissionGranted = permissions.first,
            isNotificationListenerEnabled = permissions.second,
            selectedFilter = selectedDateFilter.value,
            selectedCategories = categories,
            pivotExcludedCategories = excludedCategories,
            minAmount = minAmt,
            maxAmount = maxAmt
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = DashboardUiState()
    )

    fun setDateFilter(filter: DateFilter) {
        selectedDateFilter.value = filter
    }

    fun setCustomDateRange(start: Long, end: Long) {
        customDateRange.value = Pair(start, end)
        selectedDateFilter.value = DateFilter.CUSTOM
    }

    fun setCategoryFilter(categories: Set<String>) {
        selectedCategories.value = categories
    }

    fun setPivotExcludedCategories(excluded: Set<String>) {
        pivotExcludedCategories.value = excluded
        AppPreferences.setPivotExcludedCategories(
            com.expensetracker.autofetch.ExpenseApplication.instance,
            excluded
        )
    }

    fun setAmountRangeFilter(min: Double?, max: Double?) {
        minAmount.value = min
        maxAmount.value = max
    }

    fun clearAllFilters() {
        selectedDateFilter.value = DateFilter.THIS_MONTH
        customDateRange.value = null
        selectedCategories.value = emptySet()
        minAmount.value = null
        maxAmount.value = null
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
            val deducedCat = com.expensetracker.autofetch.parser.CategorizationEngine.categorize(textForCat)
            val finalCat = category.ifEmpty { deducedCat }
            val dedupHash = com.expensetracker.autofetch.parser.DeduplicationEngine.generateHash(amount, accountOrCard, timestamp)

            val entity = TransactionEntity(
                amount = amount,
                currency = "INR",
                merchant = cleanMerchant,
                category = finalCat,
                subCategory = "",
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
            val deducedCat = com.expensetracker.autofetch.parser.CategorizationEngine.categorize(textForCat)
            val finalCat = category.ifEmpty { deducedCat }

            val entity = TransactionEntity(
                id = id,
                amount = amount,
                currency = "INR",
                merchant = cleanMerchant,
                category = finalCat,
                subCategory = "",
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

    suspend fun getAllTransactionsList(): List<TransactionEntity> = repository.getAllTransactionsList()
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
