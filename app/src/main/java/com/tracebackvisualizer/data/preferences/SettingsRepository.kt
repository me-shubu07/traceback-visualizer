package com.tracebackvisualizer.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "traceback_settings",
)

@Singleton
class SettingsRepository @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val dataStore = context.settingsDataStore

    val settings: Flow<AppSettings> = dataStore.data
        .catch { error ->
            if (error is IOException) emit(androidx.datastore.preferences.core.emptyPreferences())
            else throw error
        }
        .map(::toSettings)

    suspend fun setOnboardingSeen() = update { it.copy(hasSeenOnboarding = true) }

    suspend fun setThemeMode(mode: ThemeMode) = update { it.copy(themeMode = mode) }

    suspend fun setSaveHistory(enabled: Boolean) = update { it.copy(saveHistory = enabled) }

    suspend fun setLlmEnabled(enabled: Boolean) = update { it.copy(llmEnabled = enabled) }

    suspend fun setApiKey(key: String) = update { it.copy(llmApiKey = key.trim()) }

    suspend fun setBaseUrl(url: String) = update { it.copy(llmBaseUrl = url.trim()) }

    suspend fun setModel(model: String) = update { it.copy(llmModel = model.trim()) }

    private suspend fun update(transform: (AppSettings) -> AppSettings) {
        dataStore.edit { preferences ->
            val current = toSettings(preferences)
            val updated = transform(current)
            preferences[Keys.onboardingSeen] = updated.hasSeenOnboarding
            preferences[Keys.themeMode] = updated.themeMode.name
            preferences[Keys.saveHistory] = updated.saveHistory
            preferences[Keys.llmEnabled] = updated.llmEnabled
            preferences[Keys.llmApiKey] = updated.llmApiKey
            preferences[Keys.llmBaseUrl] = updated.llmBaseUrl
            preferences[Keys.llmModel] = updated.llmModel
        }
    }

    private fun toSettings(preferences: Preferences): AppSettings {
        val defaults = AppSettings()
        return AppSettings(
            hasSeenOnboarding = preferences[Keys.onboardingSeen] ?: defaults.hasSeenOnboarding,
            themeMode = runCatching {
                ThemeMode.valueOf(preferences[Keys.themeMode] ?: defaults.themeMode.name)
            }.getOrDefault(defaults.themeMode),
            saveHistory = preferences[Keys.saveHistory] ?: defaults.saveHistory,
            llmEnabled = preferences[Keys.llmEnabled] ?: defaults.llmEnabled,
            llmApiKey = preferences[Keys.llmApiKey] ?: defaults.llmApiKey,
            llmBaseUrl = preferences[Keys.llmBaseUrl] ?: defaults.llmBaseUrl,
            llmModel = preferences[Keys.llmModel] ?: defaults.llmModel,
        )
    }

    private object Keys {
        val onboardingSeen = booleanPreferencesKey("onboarding_seen")
        val themeMode = stringPreferencesKey("theme_mode")
        val saveHistory = booleanPreferencesKey("save_history")
        val llmEnabled = booleanPreferencesKey("llm_enabled")
        val llmApiKey = stringPreferencesKey("llm_api_key")
        val llmBaseUrl = stringPreferencesKey("llm_base_url")
        val llmModel = stringPreferencesKey("llm_model")
    }
}
