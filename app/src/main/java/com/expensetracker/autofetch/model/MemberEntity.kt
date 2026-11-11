package com.expensetracker.autofetch.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "split_members")
data class MemberEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val email: String = "",
    val phoneNumber: String = ""
)
