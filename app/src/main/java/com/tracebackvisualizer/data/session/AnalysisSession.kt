package com.tracebackvisualizer.data.session

import com.tracebackvisualizer.domain.model.AnalysisResult
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** The analysis currently being viewed. Kept in memory so navigation stays cheap. */
data class AnalysisBundle(
    val code: String,
    val traceback: String,
    val result: AnalysisResult,
    val recordId: Long? = null,
)

@Singleton
class AnalysisSession @Inject constructor() {
    private val _current = MutableStateFlow<AnalysisBundle?>(null)
    val current: StateFlow<AnalysisBundle?> = _current.asStateFlow()

    fun start(code: String, traceback: String, result: AnalysisResult, recordId: Long? = null) {
        _current.value = AnalysisBundle(code, traceback, result, recordId)
    }

    fun restore(bundle: AnalysisBundle) {
        _current.value = bundle
    }

    fun updateResult(result: AnalysisResult) {
        val bundle = _current.value ?: return
        _current.value = bundle.copy(result = result)
    }

    fun updateRecordId(id: Long) {
        val bundle = _current.value ?: return
        _current.value = bundle.copy(recordId = id)
    }

    fun clear() {
        _current.value = null
    }
}
