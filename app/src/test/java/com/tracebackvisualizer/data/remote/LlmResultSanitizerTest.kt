package com.tracebackvisualizer.data.remote

import com.tracebackvisualizer.domain.model.AnalysisResult
import com.tracebackvisualizer.domain.model.AnalysisSource
import com.tracebackvisualizer.domain.model.CodeFix
import com.tracebackvisualizer.domain.model.Confidence
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LlmResultSanitizerTest {

    @Test
    fun `high confidence is always capped and provenance is forced`() {
        val result = AnalysisResult(
            source = AnalysisSource.RULES,
            confidence = Confidence.HIGH,
            latencyMs = 1,
            fix = CodeFix(before = "a", after = "b", why = "why", verified = true),
        )

        val sanitized = LlmResultSanitizer.sanitize(result, latencyMs = 321, model = "test-model")

        assertEquals(AnalysisSource.LLM, sanitized.source)
        assertEquals(Confidence.MEDIUM, sanitized.confidence)
        assertEquals(321, sanitized.latencyMs)
        assertEquals("LLM_ASSISTED", sanitized.analysisMode)
        assertFalse(sanitized.fix!!.verified)
        assertTrue(sanitized.warnings.any { it.contains("AI-assisted") })
        assertTrue(sanitized.warnings.any { it.contains("test-model") })
    }

    @Test
    fun `medium and low confidence are preserved`() {
        listOf(Confidence.MEDIUM, Confidence.LOW).forEach { confidence ->
            val sanitized = LlmResultSanitizer.sanitize(
                AnalysisResult(confidence = confidence),
                latencyMs = 5,
                model = "",
            )
            assertEquals(confidence, sanitized.confidence)
        }
    }

    @Test
    fun `warnings are de-duplicated`() {
        val sanitized = LlmResultSanitizer.sanitize(
            AnalysisResult(warnings = listOf("AI-assisted explanation. Review every claim before relying on it.")),
            latencyMs = 0,
            model = "",
        )
        assertEquals(1, sanitized.warnings.count { it.startsWith("AI-assisted") })
    }
}
