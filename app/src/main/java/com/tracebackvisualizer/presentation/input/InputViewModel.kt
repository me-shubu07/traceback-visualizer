package com.tracebackvisualizer.presentation.input

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tracebackvisualizer.data.preferences.SettingsRepository
import com.tracebackvisualizer.data.repository.HistoryRepository
import com.tracebackvisualizer.data.session.AnalysisSession
import com.tracebackvisualizer.domain.analyzer.AnalysisEngine
import com.tracebackvisualizer.domain.analyzer.AnalysisException
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class InputUiState(
    val code: String = "",
    val traceback: String = "",
    val selectedExampleId: String? = null,
    val isAnalyzing: Boolean = false,
    val errorMessage: String? = null,
)

@HiltViewModel
class InputViewModel @Inject constructor(
    private val analysisEngine: AnalysisEngine,
    private val historyRepository: HistoryRepository,
    private val settingsRepository: SettingsRepository,
    private val session: AnalysisSession,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val initialExample = ErrorExamples.byId(savedStateHandle.get<String>("example"))
    private val _uiState = MutableStateFlow(
        InputUiState(
            code = initialExample?.code.orEmpty(),
            traceback = initialExample?.traceback.orEmpty(),
            selectedExampleId = initialExample?.id,
        ),
    )
    val uiState: StateFlow<InputUiState> = _uiState.asStateFlow()

    private val _openStory = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val openStory: SharedFlow<Unit> = _openStory.asSharedFlow()

    fun setCode(value: String) {
        _uiState.update {
            it.copy(code = value, selectedExampleId = null, errorMessage = null)
        }
    }

    fun setTraceback(value: String) {
        _uiState.update {
            it.copy(traceback = value, selectedExampleId = null, errorMessage = null)
        }
    }

    fun selectExample(example: ErrorExample) {
        _uiState.update {
            it.copy(
                code = example.code,
                traceback = example.traceback,
                selectedExampleId = example.id,
                errorMessage = null,
            )
        }
    }

    fun analyze() {
        val state = _uiState.value
        if (state.isAnalyzing) return
        if (state.traceback.isBlank()) {
            _uiState.update {
                it.copy(errorMessage = "Paste the Python traceback before running the analysis.")
            }
            return
        }
        if (state.code.isBlank()) {
            _uiState.update {
                it.copy(errorMessage = "Paste the Python file that produced this traceback.")
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isAnalyzing = true, errorMessage = null) }
            try {
                val result = analysisEngine.analyze(state.code, state.traceback)
                val settings = settingsRepository.settings.first()
                val recordId = if (settings.saveHistory) {
                    historyRepository.save(state.code, state.traceback, result)
                } else {
                    null
                }
                session.start(state.code, state.traceback, result, recordId)
                _uiState.update { it.copy(isAnalyzing = false) }
                _openStory.emit(Unit)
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
