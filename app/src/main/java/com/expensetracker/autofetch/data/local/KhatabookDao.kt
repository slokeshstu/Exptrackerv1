package com.expensetracker.autofetch.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.expensetracker.autofetch.model.KhataCustomerEntity
import com.expensetracker.autofetch.model.KhataEntryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface KhatabookDao {

    @Query("SELECT * FROM khata_customers ORDER BY name COLLATE NOCASE ASC")
    fun getAllCustomers(): Flow<List<KhataCustomerEntity>>

    @Query("SELECT * FROM khata_customers ORDER BY name COLLATE NOCASE ASC")
    suspend fun getAllCustomersList(): List<KhataCustomerEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCustomer(customer: KhataCustomerEntity): Long

    @Update
    suspend fun updateCustomer(customer: KhataCustomerEntity)

    @Query("DELETE FROM khata_customers WHERE id = :customerId")
    suspend fun deleteCustomer(customerId: Long)

    @Query("SELECT * FROM khata_entries ORDER BY timestamp DESC, id DESC")
    fun getAllEntries(): Flow<List<KhataEntryEntity>>

    @Query("SELECT * FROM khata_entries ORDER BY timestamp DESC, id DESC")
    suspend fun getAllEntriesList(): List<KhataEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEntry(entry: KhataEntryEntity): Long

    @Update
    suspend fun updateEntry(entry: KhataEntryEntity)

    @Query("DELETE FROM khata_entries WHERE id = :entryId")
    suspend fun deleteEntry(entryId: Long)
}
