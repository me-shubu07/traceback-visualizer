package com.tracebackvisualizer.data.database

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * One saved analysis. The full typed result is stored as JSON so the story can
 * be reopened exactly as it was shown, without re-running the analyzer.
 */
@Entity(tableName = "analyses")
data class AnalysisRecord(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val createdAt: Long,
    val title: String,
    val errorType: String,
    val exceptionName: String,
    val errorMessage: String,
    val source: String,
    val confidence: String,
    val code: String,
    val traceback: String,
    val resultJson: String,
)
