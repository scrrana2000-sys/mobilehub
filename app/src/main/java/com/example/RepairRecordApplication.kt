package com.example

import android.app.Application
import androidx.room.Room
import com.example.data.AppDatabase
import com.example.data.RepairRecordRepository

class RepairRecordApplication : Application() {
    val database by lazy {
        Room.databaseBuilder(
            this,
            AppDatabase::class.java,
            "repair_record_database"
        )
        .fallbackToDestructiveMigration()
        .build()
    }

    val repository by lazy {
        RepairRecordRepository(database.repairRecordDao(), database.receivedAmountDao())
    }
}
