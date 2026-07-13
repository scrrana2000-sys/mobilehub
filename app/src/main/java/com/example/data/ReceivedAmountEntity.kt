package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "received_amounts")
data class ReceivedAmountEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val date: String,
    val amountReceived: Double,
    val description: String = "",
    val firebaseId: String? = null
)
