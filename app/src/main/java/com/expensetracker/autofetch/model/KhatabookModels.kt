package com.expensetracker.autofetch.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class KhataPartyType(val label: String) {
    CUSTOMER("Customer"),
    SUPPLIER("Supplier")
}

enum class KhataEntryType(val label: String) {
    GAVE("You Gave"),
    GOT("You Got")
}

@Entity(tableName = "khata_customers")
data class KhataCustomerEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    val phoneNumber: String = "",
    val partyType: KhataPartyType = KhataPartyType.CUSTOMER,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "khata_entries",
    foreignKeys = [
        ForeignKey(
            entity = KhataCustomerEntity::class,
            parentColumns = ["id"],
            childColumns = ["customerId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["customerId"])]
)
data class KhataEntryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val customerId: Long,
    val amount: Double,
    val type: KhataEntryType,
    val note: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val dueDate: Long? = null,
    val billUri: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)
