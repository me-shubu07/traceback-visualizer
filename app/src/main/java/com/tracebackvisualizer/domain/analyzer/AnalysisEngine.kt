package com.tracebackvisualizer.domain.analyzer

import com.tracebackvisualizer.domain.model.AnalysisResult

/**
 * Boundary between the Android app and the static analyzer.
 *
 * Keeping this an interface means the UI does not care whether the answer came
 * from Chaquopy, an LLM, or a fake used in tests.
 */
interface AnalysisEngine {
    suspend fun analyze(code: String, tracebackText: String): AnalysisResult
}
