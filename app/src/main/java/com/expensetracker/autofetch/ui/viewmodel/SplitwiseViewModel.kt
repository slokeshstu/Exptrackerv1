package com.expensetracker.autofetch.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.expensetracker.autofetch.data.repository.SplitwiseRepository
import com.expensetracker.autofetch.domain.DebtCalculator
import com.expensetracker.autofetch.domain.DebtPair
import com.expensetracker.autofetch.model.ExpenseSplitEntity
import com.expensetracker.autofetch.model.GroupEntity
import com.expensetracker.autofetch.model.MemberEntity
import com.expensetracker.autofetch.model.SettlementEntity
import com.expensetracker.autofetch.model.SplitExpenseEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SplitwiseUiState(
    val groups: List<GroupEntity> = emptyList(),
    val members: List<MemberEntity> = emptyList(),
    val expenses: List<SplitExpenseEntity> = emptyList(),
    val settlements: List<SettlementEntity> = emptyList(),
    val splitsMap: Map<Long, List<ExpenseSplitEntity>> = emptyMap(),
    val totalOwed: Double = 0.0,
    val totalOwing: Double = 0.0,
    val simplifiedDebts: List<DebtPair> = emptyList()
)

class SplitwiseViewModel(
    private val repository: SplitwiseRepository
) : ViewModel() {

    private val _splitsMap = MutableStateFlow<Map<Long, List<ExpenseSplitEntity>>>(emptyMap())
    val splitsMap: StateFlow<Map<Long, List<ExpenseSplitEntity>>> = _splitsMap

    val uiState: StateFlow<SplitwiseUiState> = combine(
        repository.allGroups,
        repository.allMembers,
        repository.allExpenses,
        repository.allSettlements,
        _splitsMap
    ) { groups, members, expenses, settlements, splitsMap ->
        val currentUserId = members.firstOrNull()?.id ?: 1L
        val netBalances = DebtCalculator.computeNetBalances(members, expenses, splitsMap, settlements)
        val myBalance = netBalances[currentUserId] ?: 0.0

        val totalOwed = if (myBalance > 0) myBalance else 0.0
        val totalOwing = if (myBalance < 0) -myBalance else 0.0

        val simplifiedDebts = DebtCalculator.getSimplifiedDebts(members, expenses, splitsMap, settlements, null)

        SplitwiseUiState(
            groups = groups,
            members = members,
            expenses = expenses,
            settlements = settlements,
            splitsMap = splitsMap,
            totalOwed = totalOwed,
            totalOwing = totalOwing,
            simplifiedDebts = simplifiedDebts
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = SplitwiseUiState()
    )

    init {
        viewModelScope.launch {
            // Ensure default "You" member exists if members list is empty
            // We can check members collection via repository or collect first
            repository.allMembers.collect { members ->
                if (members.isEmpty()) {
                    repository.insertMember(MemberEntity(name = "You"))
                }
            }
        }
        viewModelScope.launch {
            repository.allExpenses.collect { expenses ->
                val map = mutableMapOf<Long, List<ExpenseSplitEntity>>()
                for (exp in expenses) {
                    map[exp.id] = repository.getSplitsForExpense(exp.id)
                }
                _splitsMap.value = map
            }
        }
    }

    fun createGroup(name: String, description: String, memberIds: List<Long>) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val groupId = repository.insertGroup(GroupEntity(name = name, description = description))
            for (memberId in memberIds) {
                repository.addMemberToGroup(groupId, memberId)
            }
        }
    }

    fun addMember(name: String, email: String = "", phoneNumber: String = "") {
        if (name.isBlank()) return
        viewModelScope.launch {
            repository.insertMember(MemberEntity(name = name, email = email, phoneNumber = phoneNumber))
        }
    }

    fun addExpense(
        groupId: Long?,
        title: String,
        amount: Double,
        paidByMemberId: Long,
        splitType: String,
        splitDetails: List<Pair<Long, Double>>,
        receiptUri: String?
    ) {
        if (title.isBlank() || amount <= 0) return
        viewModelScope.launch {
            val expense = SplitExpenseEntity(
                groupId = groupId,
                title = title,
                amount = amount,
                paidByMemberId = paidByMemberId,
                splitType = splitType,
                receiptImageUri = receiptUri
            )
            val splits = splitDetails.map { (memberId, value) ->
                if (splitType == "PERCENTAGE") {
                    val amtOwed = amount * (value / 100.0)
                    ExpenseSplitEntity(expenseId = 0, memberId = memberId, amountOwed = amtOwed, percentage = value)
                } else {
                    ExpenseSplitEntity(expenseId = 0, memberId = memberId, amountOwed = value, percentage = 0.0)
                }
            }
            repository.addExpenseWithSplits(expense, splits)
        }
    }

    fun addSettlement(groupId: Long?, payerId: Long, payeeId: Long, amount: Double) {
        if (amount <= 0) return
        viewModelScope.launch {
            repository.insertSettlement(
                SettlementEntity(
                    groupId = groupId,
                    payerMemberId = payerId,
                    payeeMemberId = payeeId,
                    amount = amount
                )
            )
        }
    }

    fun deleteExpense(expenseId: Long) {
        viewModelScope.launch {
            repository.deleteExpense(expenseId)
        }
    }
}

class SplitwiseViewModelFactory(
    private val repository: SplitwiseRepository
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(SplitwiseViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return SplitwiseViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
