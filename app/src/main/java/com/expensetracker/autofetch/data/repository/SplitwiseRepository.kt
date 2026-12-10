package com.expensetracker.autofetch.data.repository

import com.expensetracker.autofetch.data.local.SplitwiseDao
import com.expensetracker.autofetch.model.ExpenseSplitEntity
import com.expensetracker.autofetch.model.GroupEntity
import com.expensetracker.autofetch.model.GroupMemberCrossRef
import com.expensetracker.autofetch.model.MemberEntity
import com.expensetracker.autofetch.model.SettlementEntity
import com.expensetracker.autofetch.model.SplitExpenseEntity
import kotlinx.coroutines.flow.Flow

class SplitwiseRepository(private val dao: SplitwiseDao) {

    val allGroups: Flow<List<GroupEntity>> = dao.getAllGroups()
    val allMembers: Flow<List<MemberEntity>> = dao.getAllMembers()
    val allGroupMembers: Flow<List<GroupMemberCrossRef>> = dao.getAllGroupMemberCrossRefs()
    val allExpenses: Flow<List<SplitExpenseEntity>> = dao.getAllExpenses()
    val allSettlements: Flow<List<SettlementEntity>> = dao.getAllSettlements()

    suspend fun insertGroup(group: GroupEntity): Long = dao.insertGroup(group)
    suspend fun updateGroup(group: GroupEntity) = dao.updateGroup(group)
    suspend fun deleteGroup(groupId: Long) = dao.deleteGroup(groupId)
    suspend fun getGroupById(groupId: Long): GroupEntity? = dao.getGroupById(groupId)

    suspend fun insertMember(member: MemberEntity): Long = dao.insertMember(member)
    suspend fun updateMember(member: MemberEntity) = dao.updateMember(member)
    suspend fun deleteMember(memberId: Long) = dao.deleteMemberSafely(memberId)
    suspend fun getMemberById(memberId: Long): MemberEntity? = dao.getMemberById(memberId)

    fun getMembersForGroup(groupId: Long): Flow<List<MemberEntity>> = dao.getMembersForGroup(groupId)
    suspend fun getMembersForGroupSync(groupId: Long): List<MemberEntity> = dao.getMembersForGroupSync(groupId)

    suspend fun addMemberToGroup(groupId: Long, memberId: Long) {
        dao.insertGroupMemberCrossRef(GroupMemberCrossRef(groupId, memberId))
    }

    suspend fun setMembersForGroup(groupId: Long, memberIds: List<Long>) {
        dao.clearMembersForGroup(groupId)
        for (memberId in memberIds.distinct()) {
            dao.insertGroupMemberCrossRef(GroupMemberCrossRef(groupId, memberId))
        }
    }

    suspend fun removeMemberFromGroup(groupId: Long, memberId: Long) {
        dao.removeMemberFromGroup(groupId, memberId)
    }

    suspend fun addExpenseWithSplits(expense: SplitExpenseEntity, splits: List<ExpenseSplitEntity>): Long {
        val expenseId = dao.insertExpense(expense)
        val expenseSplits = splits.map { it.copy(expenseId = expenseId) }
        dao.insertSplits(expenseSplits)
        return expenseId
    }

    suspend fun getSplitsForExpense(expenseId: Long): List<ExpenseSplitEntity> = dao.getSplitsForExpense(expenseId)

    fun getExpensesForGroup(groupId: Long): Flow<List<SplitExpenseEntity>> = dao.getExpensesForGroup(groupId)

    suspend fun deleteExpense(expenseId: Long) {
        dao.deleteSplitsForExpense(expenseId)
        dao.deleteExpense(expenseId)
    }

    suspend fun insertSettlement(settlement: SettlementEntity): Long = dao.insertSettlement(settlement)
    suspend fun deleteSettlement(settlementId: Long) = dao.deleteSettlement(settlementId)
    fun getSettlementsForGroup(groupId: Long): Flow<List<SettlementEntity>> = dao.getSettlementsForGroup(groupId)
}
