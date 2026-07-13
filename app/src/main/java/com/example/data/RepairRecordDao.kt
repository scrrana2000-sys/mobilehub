package com.example.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface RepairRecordDao {
    @Query("SELECT * FROM repair_records ORDER BY date DESC, id DESC")
    fun getAllRecordsFlow(): Flow<List<RepairRecord>>

    @Query("SELECT * FROM repair_records")
    suspend fun getAllRecords(): List<RepairRecord>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecord(record: RepairRecord): Long

    @Update
    suspend fun updateRecord(record: RepairRecord)

    @Delete
    suspend fun deleteRecord(record: RepairRecord)

    @Query("DELETE FROM repair_records WHERE id = :id")
    suspend fun deleteRecordById(id: Int)
}
