package com.tracebackvisualizer.data.analyzer

import kotlinx.serialization.json.Json

/**
 * JSON contract shared by the Python analyzer and the future LLM client.
 * Unknown keys are ignored so Python can add fields without breaking old app
 * versions, while missing fields fall back to the typed Kotlin defaults.
 */
object AnalysisJson {
    val instance: Json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
        encodeDefaults = true
    }
}
