package com.tracebackvisualizer.data.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface AnalysisDao {
    @Insert
    suspend fun insert(record: AnalysisRecord): Long

    @Query("SELECT * FROM analyses ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<AnalysisRecord>>

    @Query("SELECT * FROM analyses WHERE id = :id LIMIT 1")
    suspend fun findById(id: Long): AnalysisRecord?

    @Query("UPDATE analyses SET resultJson = :resultJson, source = :source, confidence = :confidence WHERE id = :id")
    suspend fun updateResult(id: Long, resultJson: String, source: String, confidence: String)

    @Query("DELETE FROM analyses WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM analyses")
    suspend fun deleteAll()
}
