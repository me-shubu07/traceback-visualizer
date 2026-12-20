package com.tracebackvisualizer.data.database

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [AnalysisRecord::class],
    version = 1,
    exportSchema = true,
)
abstract class TraceBackDatabase : RoomDatabase() {
    abstract fun analysisDao(): AnalysisDao
}
