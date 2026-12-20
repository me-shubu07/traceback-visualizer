package com.tracebackvisualizer.data.remote

import com.tracebackvisualizer.domain.model.AnalysisResult
import com.tracebackvisualizer.domain.model.AnalysisSource
import com.tracebackvisualizer.domain.model.Confidence

/**
 * LLM output is untrusted. This is the single place where provenance and
 * confidence are enforced, independently of what the model returned.
 */
object LlmResultSanitizer {
    fun sanitize(result: AnalysisResult, latencyMs: Long, model: String): AnalysisResult {
        val confidence = if (result.confidence == Confidence.HIGH) {
            Confidence.MEDIUM
        } else {
            result.confidence
        }
        val warnings = buildList {
            addAll(result.warnings)
            add("AI-assisted explanation. Review every claim before relying on it.")
            add("The model was asked to mark unknown runtime values explicitly.")
            if (model.isNotBlank()) add("Model: $model")
        }.distinct()

        return result.copy(
            source = AnalysisSource.LLM,
            confidence = confidence,
            latencyMs = latencyMs,
            fix = result.fix?.copy(verified = false),
            warnings = warnings,
            analysisMode = "LLM_ASSISTED",
        )
    }
}
