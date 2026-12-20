package com.tracebackvisualizer.presentation.story

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tracebackvisualizer.data.preferences.SettingsRepository
import com.tracebackvisualizer.data.remote.LlmEnhancer
import com.tracebackvisualizer.data.repository.HistoryRepository
import com.tracebackvisualizer.data.session.AnalysisBundle
import com.tracebackvisualizer.data.session.AnalysisSession
import com.tracebackvisualizer.domain.analyzer.AnalysisException
import com.tracebackvisualizer.domain.model.AnalysisSource
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class StoryUiState(
    val bundle: AnalysisBundle? = null,
    val isLoading: Boolean = true,
    val isEnhancing: Boolean = false,
    val aiError: String? = null,
    val llmConfigured: Boolean = false,
)

@HiltViewModel
class StoryViewModel @Inject constructor(
    private val session: AnalysisSession,
    private val historyRepository: HistoryRepository,
    private val settingsRepository: SettingsRepository,
    private val llmEnhancer: LlmEnhancer,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val recordId = savedStateHandle.get<String>("recordId")?.toLongOrNull() ?: -1L
    private val _uiState = MutableStateFlow(StoryUiState())
    val uiState: StateFlow<StoryUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            settingsRepository.settings.collect { settings ->
                _uiState.update { it.copy(llmConfigured = settings.llmConfigured) }
            }
        }
        viewModelScope.launch {
            if (recordId > 0) {
                historyRepository.get(recordId)?.let { entry ->
                    session.restore(
                        AnalysisBundle(
                            code = entry.record.code,
                            traceback = entry.record.traceback,
                            result = entry.result,
                            recordId = entry.id,
                        ),
                    )
                }
            }
            session.current.collect { bundle ->
                _uiState.update { it.copy(bundle = bundle, isLoading = false) }
            }
        }
    }

    fun enhance() {
        val bundle = _uiState.value.bundle ?: return
        if (_uiState.value.isEnhancing) return
        if (!_uiState.value.llmConfigured) {
            _uiState.update {
                it.copy(aiError = "Turn on the AI assistant in Settings and add an API key first.")
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isEnhancing = true, aiError = null) }
            try {
                val enhanced = llmEnhancer.enhance(bundle)
                session.updateResult(enhanced)
                bundle.recordId?.let { historyRepository.updateResult(it, enhanced) }
                _uiState.update { it.copy(isEnhancing = false) }
            } catch (exception: AnalysisException) {
                _uiState.update {
                    it.copy(
                        isEnhancing = false,
                        aiError = exception.message ?: "The AI request failed.",
                    )
                }
            } catch (exception: Exception) {
                _uiState.update {
                    it.copy(
                        isEnhancing = false,
                        aiError = "The AI request failed. Your local analysis is unchanged.",
                    )
                }
            }
        }
    }

    fun dismissAiError() {
        _uiState.update { it.copy(aiError = null) }
    }

    val isAiResult: Boolean
        get() = _uiState.value.bundle?.result?.source == AnalysisSource.LLM
}
