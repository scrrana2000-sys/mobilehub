package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "repair_records")
data class RepairRecord(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val date: String,
    val brand: String = "",
    val modelName: String,
    val problem: String,
    val customerAmount: Double,
    val wholesalerAmount: Double,
    val firebaseId: String? = null
) {
    val netProfit: Double
        get() = customerAmount - wholesalerAmount

    val myProfit: Double
        get() = netProfit / 2.0
}
