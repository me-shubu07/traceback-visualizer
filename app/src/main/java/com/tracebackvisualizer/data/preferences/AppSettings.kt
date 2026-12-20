package com.tracebackvisualizer.data.preferences

enum class ThemeMode {
    SYSTEM,
    DARK,
    LIGHT,
}

data class AppSettings(
    val hasSeenOnboarding: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val saveHistory: Boolean = true,
    val llmEnabled: Boolean = false,
    val llmApiKey: String = "",
    val llmBaseUrl: String = "https://api.openai.com/v1/",
    val llmModel: String = "gpt-4o-mini",
) {
    val llmConfigured: Boolean
        get() = llmEnabled && llmApiKey.isNotBlank() && llmModel.isNotBlank()
}
