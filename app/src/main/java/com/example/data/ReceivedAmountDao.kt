package com.example.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface ReceivedAmountDao {
    @Query("SELECT * FROM received_amounts ORDER BY date DESC, id DESC")
    fun getAllReceivedFlow(): Flow<List<ReceivedAmountEntity>>

    @Query("SELECT * FROM received_amounts")
    suspend fun getAllReceived(): List<ReceivedAmountEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReceived(amount: ReceivedAmountEntity): Long

    @Update
    suspend fun updateReceived(amount: ReceivedAmountEntity)

    @Delete
    suspend fun deleteReceived(amount: ReceivedAmountEntity)

    @Query("DELETE FROM received_amounts WHERE id = :id")
    suspend fun deleteReceivedById(id: Int)
}
