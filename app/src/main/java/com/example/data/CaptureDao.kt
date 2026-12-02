package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface CaptureDao {
    @Query("SELECT * FROM capture_records ORDER BY capturedAtEpochMs DESC")
    fun observeAllRecords(): Flow<List<CaptureRecord>>

    @Query("SELECT * FROM capture_records ORDER BY capturedAtEpochMs DESC")
    suspend fun getAllRecordsSnapshot(): List<CaptureRecord>

    @Query("SELECT * FROM capture_records WHERE verificationId = :id LIMIT 1")
    suspend fun getByVerificationId(id: String): CaptureRecord?

    @Query("SELECT * FROM capture_records WHERE tokenInt = :token LIMIT 1")
    suspend fun findByToken(token: Int): CaptureRecord?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecord(record: CaptureRecord)

    @Query("DELETE FROM capture_records WHERE verificationId = :id")
    suspend fun deleteByVerificationId(id: String)
}
