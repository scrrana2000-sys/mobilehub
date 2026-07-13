package com.example.data

import kotlinx.coroutines.flow.Flow

class RepairRecordRepository(
    private val repairRecordDao: RepairRecordDao,
    private val receivedAmountDao: ReceivedAmountDao
) {
    val allRecords: Flow<List<RepairRecord>> = repairRecordDao.getAllRecordsFlow()
    val allReceivedAmounts: Flow<List<ReceivedAmountEntity>> = receivedAmountDao.getAllReceivedFlow()

    suspend fun getAllRecords(): List<RepairRecord> {
        return repairRecordDao.getAllRecords()
    }

    suspend fun insert(record: RepairRecord): Long {
        return repairRecordDao.insertRecord(record)
    }

    suspend fun update(record: RepairRecord) {
        repairRecordDao.updateRecord(record)
    }

    suspend fun delete(record: RepairRecord) {
        repairRecordDao.deleteRecord(record)
    }

    suspend fun deleteById(id: Int) {
        repairRecordDao.deleteRecordById(id)
    }

    // Received Amounts Actions
    suspend fun getAllReceived(): List<ReceivedAmountEntity> {
        return receivedAmountDao.getAllReceived()
    }

    suspend fun insertReceived(amount: ReceivedAmountEntity): Long {
        return receivedAmountDao.insertReceived(amount)
    }

    suspend fun updateReceived(amount: ReceivedAmountEntity) {
        receivedAmountDao.updateReceived(amount)
    }

    suspend fun deleteReceived(amount: ReceivedAmountEntity) {
        receivedAmountDao.deleteReceived(amount)
    }

    suspend fun deleteReceivedById(id: Int) {
        receivedAmountDao.deleteReceivedById(id)
    }
}
