package com.expensetracker.autofetch.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.expensetracker.autofetch.model.ExpenseSplitEntity
import com.expensetracker.autofetch.model.GroupEntity
import com.expensetracker.autofetch.model.GroupMemberCrossRef
import com.expensetracker.autofetch.model.MemberEntity
import com.expensetracker.autofetch.model.SettlementEntity
import com.expensetracker.autofetch.model.SplitExpenseEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SplitwiseDao {

    // Groups
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGroup(group: GroupEntity): Long

    @Update
    suspend fun updateGroup(group: GroupEntity)

    @Query("DELETE FROM split_groups WHERE id = :groupId")
    suspend fun deleteGroup(groupId: Long)

    @Query("SELECT * FROM split_groups ORDER BY createdAt DESC")
    fun getAllGroups(): Flow<List<GroupEntity>>

    @Query("SELECT * FROM split_groups WHERE id = :groupId")
    suspend fun getGroupById(groupId: Long): GroupEntity?

    // Members
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMember(member: MemberEntity): Long

    @Update
    suspend fun updateMember(member: MemberEntity)

    @Query("DELETE FROM split_members WHERE id = :memberId")
    suspend fun deleteMember(memberId: Long)

    @Query("SELECT * FROM split_members ORDER BY name ASC")
    fun getAllMembers(): Flow<List<MemberEntity>>

    @Query("SELECT * FROM split_members WHERE id = :memberId")
    suspend fun getMemberById(memberId: Long): MemberEntity?

    @Query("SELECT m.* FROM split_members m INNER JOIN group_member_cross_ref ref ON m.id = ref.memberId WHERE ref.groupId = :groupId")
    fun getMembersForGroup(groupId: Long): Flow<List<MemberEntity>>

    @Query("SELECT m.* FROM split_members m INNER JOIN group_member_cross_ref ref ON m.id = ref.memberId WHERE ref.groupId = :groupId")
    suspend fun getMembersForGroupSync(groupId: Long): List<MemberEntity>

    // Cross Ref
    @Query("SELECT * FROM group_member_cross_ref")
    fun getAllGroupMemberCrossRefs(): Flow<List<GroupMemberCrossRef>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGroupMemberCrossRef(crossRef: GroupMemberCrossRef)

    @Query("DELETE FROM group_member_cross_ref WHERE groupId = :groupId")
    suspend fun clearMembersForGroup(groupId: Long)

    @Query("DELETE FROM group_member_cross_ref WHERE groupId = :groupId AND memberId = :memberId")
    suspend fun removeMemberFromGroup(groupId: Long, memberId: Long)

    // Expenses
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExpense(expense: SplitExpenseEntity): Long

    @Update
    suspend fun updateExpense(expense: SplitExpenseEntity)

    @Query("DELETE FROM split_expenses WHERE id = :expenseId")
    suspend fun deleteExpense(expenseId: Long)

    @Query("SELECT * FROM split_expenses ORDER BY date DESC")
    fun getAllExpenses(): Flow<List<SplitExpenseEntity>>

    @Query("SELECT * FROM split_expenses WHERE groupId = :groupId ORDER BY date DESC")
    fun getExpensesForGroup(groupId: Long): Flow<List<SplitExpenseEntity>>

    // Splits
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSplits(splits: List<ExpenseSplitEntity>)

    @Query("SELECT * FROM expense_splits WHERE expenseId = :expenseId")
    suspend fun getSplitsForExpense(expenseId: Long): List<ExpenseSplitEntity>

    @Query("DELETE FROM expense_splits WHERE expenseId = :expenseId")
    suspend fun deleteSplitsForExpense(expenseId: Long)

    // Settlements
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSettlement(settlement: SettlementEntity): Long

    @Query("DELETE FROM split_settlements WHERE id = :settlementId")
    suspend fun deleteSettlement(settlementId: Long)

    @Query("DELETE FROM split_settlements WHERE payerMemberId = :memberId OR payeeMemberId = :memberId")
    suspend fun deleteSettlementsForMember(memberId: Long)

    @Query("SELECT * FROM split_settlements ORDER BY date DESC")
    fun getAllSettlements(): Flow<List<SettlementEntity>>

    @Query("SELECT * FROM split_settlements WHERE groupId = :groupId ORDER BY date DESC")
    fun getSettlementsForGroup(groupId: Long): Flow<List<SettlementEntity>>

    @Query("DELETE FROM group_member_cross_ref WHERE memberId = :memberId")
    suspend fun removeMemberFromAllGroups(memberId: Long)

    @Query("SELECT * FROM split_expenses WHERE paidByMemberId = :memberId")
    suspend fun getExpensesPaidByMember(memberId: Long): List<SplitExpenseEntity>

    @Query("SELECT * FROM expense_splits WHERE memberId = :memberId")
    suspend fun getSplitsForMember(memberId: Long): List<ExpenseSplitEntity>

    @Query("DELETE FROM expense_splits WHERE id = :splitId")
    suspend fun deleteSplitById(splitId: Long)

    @Query("SELECT * FROM split_expenses WHERE id = :expenseId")
    suspend fun getExpenseById(expenseId: Long): SplitExpenseEntity?

    @Transaction
    suspend fun deleteMemberSafely(memberId: Long) {
        removeMemberFromAllGroups(memberId)
        deleteSettlementsForMember(memberId)

        // Delete all expenses paid by this member along with their splits
        val paidExpenses = getExpensesPaidByMember(memberId)
        for (expense in paidExpenses) {
            deleteSplitsForExpense(expense.id)
            deleteExpense(expense.id)
        }

        // Remove this member's splits from remaining expenses and adjust totals consistently
        val memberSplits = getSplitsForMember(memberId)
        for (split in memberSplits) {
            deleteSplitById(split.id)
            val expense = getExpenseById(split.expenseId) ?: continue
            val remainingSplits = getSplitsForExpense(expense.id)
            val updatedAmount = (expense.amount - split.amountOwed).coerceAtLeast(0.0)
            if (remainingSplits.isEmpty() || updatedAmount <= 0.01) {
                deleteSplitsForExpense(expense.id)
                deleteExpense(expense.id)
            } else {
                updateExpense(expense.copy(amount = updatedAmount))
            }
        }

        deleteMember(memberId)
    }
}
