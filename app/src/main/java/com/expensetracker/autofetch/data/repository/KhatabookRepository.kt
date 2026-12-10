package com.expensetracker.autofetch.data.repository

import com.expensetracker.autofetch.data.local.KhatabookDao
import com.expensetracker.autofetch.model.KhataCustomerEntity
import com.expensetracker.autofetch.model.KhataEntryEntity
import kotlinx.coroutines.flow.Flow

class KhatabookRepository(private val dao: KhatabookDao) {

    val allCustomers: Flow<List<KhataCustomerEntity>> = dao.getAllCustomers()
    val allEntries: Flow<List<KhataEntryEntity>> = dao.getAllEntries()

    suspend fun insertCustomer(customer: KhataCustomerEntity): Long = dao.insertCustomer(customer)

    suspend fun updateCustomer(customer: KhataCustomerEntity) = dao.updateCustomer(customer)

    suspend fun deleteCustomer(customerId: Long) = dao.deleteCustomer(customerId)

    suspend fun insertEntry(entry: KhataEntryEntity): Long = dao.insertEntry(entry)

    suspend fun updateEntry(entry: KhataEntryEntity) = dao.updateEntry(entry)

    suspend fun deleteEntry(entryId: Long) = dao.deleteEntry(entryId)
}
