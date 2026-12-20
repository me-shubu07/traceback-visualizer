package com.tracebackvisualizer.presentation.smoke

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tracebackvisualizer.domain.analyzer.AnalysisEngine
import com.tracebackvisualizer.domain.analyzer.AnalysisException
import com.tracebackvisualizer.domain.model.AnalysisResult
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SmokeUiState(
    val isAnalyzing: Boolean = false,
    val result: AnalysisResult? = null,
    val errorMessage: String? = null,
)

/**
 * Phase 1 diagnostic ViewModel. It proves the Chaquopy bridge end to end and
 * establishes the StateFlow + ViewModel pattern that later screens reuse.
 */
@HiltViewModel
class SmokeViewModel @Inject constructor(
    private val analysisEngine: AnalysisEngine,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SmokeUiState())
    val uiState: StateFlow<SmokeUiState> = _uiState.asStateFlow()

    fun analyzeSample() {
        if (_uiState.value.isAnalyzing) return

        viewModelScope.launch {
            _uiState.update { it.copy(isAnalyzing = true, errorMessage = null) }
            try {
                val result = analysisEngine.analyze(
                    code = SmokeSample.CODE,
                    tracebackText = SmokeSample.TRACEBACK,
                )
                _uiState.update { it.copy(isAnalyzing = false, result = result) }
            } catch (exception: AnalysisException) {
                _uiState.update {
                    it.copy(
                        isAnalyzing = false,
                        errorMessage = exception.message ?: "Analysis failed.",
                    )
                }
            } catch (exception: Exception) {
                _uiState.update {
                    it.copy(
                        isAnalyzing = false,
                        errorMessage = "Unexpected failure while running the local analyzer.",
                    )
                }
            }
        }
    }
}
