package com.expensetracker.autofetch.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.expensetracker.autofetch.data.repository.KhatabookRepository
import com.expensetracker.autofetch.model.KhataCustomerEntity
import com.expensetracker.autofetch.model.KhataEntryEntity
import com.expensetracker.autofetch.model.KhataEntryType
import com.expensetracker.autofetch.model.KhataPartyType
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class KhataCustomerSummary(
    val customer: KhataCustomerEntity,
    val totalGave: Double,
    val totalGot: Double,
    val netBalance: Double, // Positive = You will get; Negative = You will give
    val lastEntry: KhataEntryEntity?,
    val entryCount: Int
)

data class KhatabookUiState(
    val customers: List<KhataCustomerSummary> = emptyList(),
    val entriesByCustomer: Map<Long, List<KhataEntryEntity>> = emptyMap(),
    val allEntries: List<KhataEntryEntity> = emptyList(),
    val totalYouWillGet: Double = 0.0,
    val totalYouWillGive: Double = 0.0
)

class KhatabookViewModel(
    private val repository: KhatabookRepository
) : ViewModel() {

    val uiState: StateFlow<KhatabookUiState> = combine(
        repository.allCustomers,
        repository.allEntries
    ) { customers, entries ->
        val grouped = entries.groupBy { it.customerId }
        val summaries = customers.map { customer ->
            val customerEntries = grouped[customer.id].orEmpty()
            val gave = customerEntries.filter { it.type == KhataEntryType.GAVE }.sumOf { it.amount }
            val got = customerEntries.filter { it.type == KhataEntryType.GOT }.sumOf { it.amount }
            val net = gave - got
            val latest = customerEntries.maxWithOrNull(
                compareBy<KhataEntryEntity> { it.timestamp }.thenBy { it.id }
            )
            KhataCustomerSummary(
                customer = customer,
                totalGave = gave,
                totalGot = got,
                netBalance = net,
                lastEntry = latest,
                entryCount = customerEntries.size
            )
        }.sortedWith(
            compareByDescending<KhataCustomerSummary> { it.lastEntry?.timestamp ?: it.customer.createdAt }
                .thenBy { it.customer.name.lowercase() }
        )

        val totalGet = summaries.filter { it.netBalance > 0.01 }.sumOf { it.netBalance }
        val totalGive = summaries.filter { it.netBalance < -0.01 }.sumOf { -it.netBalance }

        KhatabookUiState(
            customers = summaries,
            entriesByCustomer = grouped,
            allEntries = entries,
            totalYouWillGet = totalGet,
            totalYouWillGive = totalGive
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = KhatabookUiState()
    )

    fun addCustomer(
        name: String,
        phoneNumber: String,
        partyType: KhataPartyType,
        notes: String,
        onCreated: ((Long) -> Unit)? = null
    ) {
        viewModelScope.launch {
            val id = repository.insertCustomer(
                KhataCustomerEntity(
                    name = name.trim(),
                    phoneNumber = phoneNumber.trim(),
                    partyType = partyType,
                    notes = notes.trim()
                )
            )
            onCreated?.invoke(id)
        }
    }

    fun updateCustomer(customer: KhataCustomerEntity) {
        viewModelScope.launch {
            repository.updateCustomer(customer)
        }
    }

    fun deleteCustomer(customerId: Long) {
        viewModelScope.launch {
            repository.deleteCustomer(customerId)
        }
    }

    fun addEntry(
        customerId: Long,
        amount: Double,
        type: KhataEntryType,
        note: String,
        timestamp: Long,
        billUri: String? = null
    ) {
        viewModelScope.launch {
            repository.insertEntry(
                KhataEntryEntity(
                    customerId = customerId,
                    amount = amount,
                    type = type,
                    note = note.trim(),
                    timestamp = timestamp,
                    billUri = billUri
                )
            )
        }
    }

    fun updateEntry(entry: KhataEntryEntity) {
        viewModelScope.launch {
            repository.updateEntry(entry)
        }
    }

    fun deleteEntry(entryId: Long) {
        viewModelScope.launch {
            repository.deleteEntry(entryId)
        }
    }
}

class KhatabookViewModelFactory(
    private val repository: KhatabookRepository
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(KhatabookViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return KhatabookViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
