package com.tracebackvisualizer.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tracebackvisualizer.data.preferences.AppSettings
import com.tracebackvisualizer.data.preferences.SettingsRepository
import com.tracebackvisualizer.data.preferences.ThemeMode
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SettingsUiState(
    val settings: AppSettings = AppSettings(),
    val apiKeyDraft: String = "",
    val baseUrlDraft: String = AppSettings().llmBaseUrl,
    val modelDraft: String = AppSettings().llmModel,
    val statusMessage: String? = null,
    val isError: Boolean = false,
    val hasLocalEdits: Boolean = false,
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            settingsRepository.settings.collect { settings ->
                _uiState.update { state ->
                    if (state.hasLocalEdits) {
                        state.copy(settings = settings)
                    } else {
                        state.copy(
                            settings = settings,
                            apiKeyDraft = settings.llmApiKey,
                            baseUrlDraft = settings.llmBaseUrl,
                            modelDraft = settings.llmModel,
                        )
                    }
                }
            }
        }
    }

    fun setTheme(mode: ThemeMode) {
        viewModelScope.launch { settingsRepository.setThemeMode(mode) }
    }

    fun setSaveHistory(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setSaveHistory(enabled) }
    }

    fun setAiEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setLlmEnabled(enabled) }
    }

    fun setApiKey(value: String) {
        _uiState.update {
            it.copy(apiKeyDraft = value, hasLocalEdits = true, statusMessage = null)
        }
    }

    fun setBaseUrl(value: String) {
        _uiState.update {
            it.copy(baseUrlDraft = value, hasLocalEdits = true, statusMessage = null)
        }
    }

    fun setModel(value: String) {
        _uiState.update {
            it.copy(modelDraft = value, hasLocalEdits = true, statusMessage = null)
        }
    }

    fun saveAiSettings() {
        val state = _uiState.value
        val url = state.baseUrlDraft.trim()
        val model = state.modelDraft.trim()
        when {
            !url.startsWith("https://") && !url.startsWith("http://") -> {
                _uiState.update {
                    it.copy(
                        statusMessage = "The base URL must start with https:// or http://.",
                        isError = true,
                    )
                }
                return
            }

            model.isBlank() -> {
                _uiState.update {
                    it.copy(statusMessage = "Enter the model name your provider expects.", isError = true)
                }
                return
            }

            state.settings.llmEnabled && state.apiKeyDraft.isBlank() -> {
                _uiState.update {
                    it.copy(
                        statusMessage = "Add an API key or turn the AI assistant off.",
                        isError = true,
                    )
                }
                return
            }
        }

        viewModelScope.launch {
            settingsRepository.setApiKey(state.apiKeyDraft)
            settingsRepository.setBaseUrl(url)
            settingsRepository.setModel(model)
            _uiState.update {
                it.copy(
                    hasLocalEdits = false,
                    statusMessage = "AI settings saved on this device.",
                    isError = false,
                )
            }
        }
    }

    fun clearStatus() {
        _uiState.update { it.copy(statusMessage = null) }
    }
}
