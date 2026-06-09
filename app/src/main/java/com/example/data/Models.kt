package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Index

@Entity(
    tableName = "customers",
    indices = [Index(value = ["mobileNumber"], unique = true)]
)
data class Customer(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val mobileNumber: String
)

@Entity(
    tableName = "transactions",
    indices = [Index(value = ["customerId"])]
)
data class TransactionEntry(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val customerId: Int,
    val amount: Double,
    val type: String, // "UDHAAR" (Credit/Udhaar Diya) or "PAISE_MILE" (Debit/Paid)
    val date: Long = System.currentTimeMillis(),
    val notes: String = ""
)
