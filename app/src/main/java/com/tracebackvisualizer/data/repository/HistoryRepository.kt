package com.tracebackvisualizer.data.repository

import com.tracebackvisualizer.data.analyzer.AnalysisJson
import com.tracebackvisualizer.data.database.AnalysisDao
import com.tracebackvisualizer.data.database.AnalysisRecord
import com.tracebackvisualizer.domain.model.AnalysisResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.SerializationException
import kotlinx.serialization.encodeToString
import javax.inject.Inject
import javax.inject.Singleton

/** A decoded history item. Records that fail to decode are hidden, not crashed on. */
data class HistoryEntry(
    val record: AnalysisRecord,
    val result: AnalysisResult,
) {
    val id: Long get() = record.id
    val createdAt: Long get() = record.createdAt
}

@Singleton
class HistoryRepository @Inject constructor(
    private val dao: AnalysisDao,
) {
    val entries: Flow<List<HistoryEntry>> = dao.observeAll().map { records ->
        records.mapNotNull(::decode)
    }

    suspend fun save(
        code: String,
        traceback: String,
        result: AnalysisResult,
    ): Long {
        val record = AnalysisRecord(
            createdAt = System.currentTimeMillis(),
            title = result.errorType.historyTitle(result.errorMessage),
            errorType = result.errorType.name,
            exceptionName = result.exceptionName,
            errorMessage = result.errorMessage,
            source = result.source.name,
            confidence = result.confidence.name,
            code = code,
            traceback = traceback,
            resultJson = AnalysisJson.instance.encodeToString(AnalysisResult.serializer(), result),
        )
        return dao.insert(record)
    }

    suspend fun get(id: Long): HistoryEntry? = decode(dao.findById(id))

    suspend fun updateResult(id: Long, result: AnalysisResult) {
        dao.updateResult(
            id = id,
            resultJson = AnalysisJson.instance.encodeToString(AnalysisResult.serializer(), result),
            source = result.source.name,
            confidence = result.confidence.name,
        )
    }

    suspend fun delete(id: Long) = dao.deleteById(id)

    suspend fun clear() = dao.deleteAll()

    private fun decode(record: AnalysisRecord?): HistoryEntry? {
        if (record == null) return null
        return try {
            HistoryEntry(
                record = record,
                result = AnalysisJson.instance.decodeFromString(
                    AnalysisResult.serializer(),
                    record.resultJson,
                ),
            )
        } catch (_: SerializationException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
    }
}

private fun com.tracebackvisualizer.domain.model.ErrorType.historyTitle(message: String): String {
    val label = name.lowercase().split('_').joinToString(" ") { word ->
        word.replaceFirstChar { it.uppercase() }
    }
    val detail = message.trim().take(70)
    return if (detail.isBlank()) label else "$label · $detail"
}
