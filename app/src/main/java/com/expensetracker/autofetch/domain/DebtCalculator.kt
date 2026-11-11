package com.expensetracker.autofetch.domain

import com.expensetracker.autofetch.model.ExpenseSplitEntity
import com.expensetracker.autofetch.model.MemberEntity
import com.expensetracker.autofetch.model.SettlementEntity
import com.expensetracker.autofetch.model.SplitExpenseEntity

data class DebtPair(
    val fromMemberId: Long,
    val fromMemberName: String,
    val toMemberId: Long,
    val toMemberName: String,
    val amount: Double
)

class DebtCalculator {
    companion object {
        fun computeNetBalances(
            members: List<MemberEntity>,
            expenses: List<SplitExpenseEntity>,
            splitsMap: Map<Long, List<ExpenseSplitEntity>>,
            settlements: List<SettlementEntity>
        ): Map<Long, Double> {
            val balances = mutableMapOf<Long, Double>()
            for (member in members) {
                balances[member.id] = 0.0
            }

            for (expense in expenses) {
                val payerId = expense.paidByMemberId
                balances[payerId] = (balances[payerId] ?: 0.0) + expense.amount

                val splits = splitsMap[expense.id] ?: emptyList()
                for (split in splits) {
                    val debtorId = split.memberId
                    balances[debtorId] = (balances[debtorId] ?: 0.0) - split.amountOwed
                }
            }

            for (settlement in settlements) {
                val payerId = settlement.payerMemberId
                val payeeId = settlement.payeeMemberId
                val amt = settlement.amount
                balances[payerId] = (balances[payerId] ?: 0.0) + amt
                balances[payeeId] = (balances[payeeId] ?: 0.0) - amt
            }

            return balances
        }

        fun getSimplifiedDebts(
            members: List<MemberEntity>,
            expenses: List<SplitExpenseEntity>,
            splitsMap: Map<Long, List<ExpenseSplitEntity>>,
            settlements: List<SettlementEntity>,
            groupId: Long? = null
        ): List<DebtPair> {
            val filteredExpenses = if (groupId != null) expenses.filter { it.groupId == groupId } else expenses
            val filteredSettlements = if (groupId != null) settlements.filter { it.groupId == groupId } else settlements

            val memberMap = members.associateBy { id -> id.id }
            val netBalances = computeNetBalances(members, filteredExpenses, splitsMap, filteredSettlements)

            val debtors = mutableMapOf<Long, Double>()
            val creditors = mutableMapOf<Long, Double>()

            for ((memberId, balance) in netBalances) {
                if (balance < -0.01) {
                    debtors[memberId] = -balance
                } else if (balance > 0.01) {
                    creditors[memberId] = balance
                }
            }

            val debtorList = debtors.entries.map { mutableMapOf("id" to it.key, "amount" to it.value) }.sortedByDescending { it["amount"] as Double }.toMutableList()
            val creditorList = creditors.entries.map { mutableMapOf("id" to it.key, "amount" to it.value) }.sortedByDescending { it["amount"] as Double }.toMutableList()

            val debtPairs = mutableListOf<DebtPair>()
            var dIdx = 0
            var cIdx = 0

            while (dIdx < debtorList.size && cIdx < creditorList.size) {
                val debtor = debtorList[dIdx]
                val creditor = creditorList[cIdx]

                val debtorId = debtor["id"] as Long
                var debtorAmt = debtor["amount"] as Double

                val creditorId = creditor["id"] as Long
                var creditorAmt = creditor["amount"] as Double

                val settledAmt = minOf(debtorAmt, creditorAmt)

                if (settledAmt > 0.01) {
                    val fromName = memberMap[debtorId]?.name ?: "Unknown"
                    val toName = memberMap[creditorId]?.name ?: "Unknown"
                    debtPairs.add(
                        DebtPair(
                            fromMemberId = debtorId,
                            fromMemberName = fromName,
                            toMemberId = creditorId,
                            toMemberName = toName,
                            amount = settledAmt
                        )
                    )
                }

                debtorAmt -= settledAmt
                creditorAmt -= settledAmt

                debtor["amount"] = debtorAmt
                creditor["amount"] = creditorAmt

                if (debtorAmt < 0.01) dIdx++
                if (creditorAmt < 0.01) cIdx++
            }

            return debtPairs
        }
    }
}
