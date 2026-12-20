package com.tracebackvisualizer.domain.model

import com.tracebackvisualizer.data.analyzer.AnalysisJson
import com.tracebackvisualizer.domain.analyzer.AnalysisValidator
import kotlinx.serialization.decodeFromString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Verifies that the real Python JSON is accepted by the typed Kotlin models. */
class AnalysisModelsTest {

    private val json = AnalysisJson.instance

    private fun fixture(name: String): String {
        val stream = checkNotNull(javaClass.classLoader?.getResourceAsStream("fixtures/$name")) {
            "Missing test fixture: $name"
        }
        return stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
    }

    @Test
    fun `decodes a real KeyError analysis`() {
        val result = json.decodeFromString<AnalysisResult>(fixture("key_error_result.json"))

        assertEquals(ErrorType.KEY_ERROR, result.errorType)
        assertEquals("KeyError", result.exceptionName)
        assertEquals(AnalysisSource.RULES, result.source)
        assertEquals(Confidence.HIGH, result.confidence)
        assertEquals(3, result.failingLine)
        assertEquals(7L, result.latencyMs)
        assertNull(result.fix)
        assertEquals("STATIC_ONLY", result.analysisMode)
        assertTrue(result.steps.isNotEmpty())

        val variables = result.steps.flatMap { it.variableState }.associateBy { it.name }
        assertEquals("dict", variables["student"]?.typeName)
        assertTrue(variables["student"]?.isKnown == true)
        assertTrue(variables["student"]?.value.orEmpty().contains("Aarav"))

        val failingFrame = result.callStack.single { it.isFailingFrame }
        assertEquals(3, failingFrame.line)
        assertEquals("<module>", failingFrame.function)
    }

    @Test
    fun `decoded fixture passes structural validation`() {
        val code = """
            student = {"name": "Aarav", "marks": 91}
            subject = "Maths"
            print(student["score"])
        """.trimIndent()
        val result = json.decodeFromString<AnalysisResult>(fixture("key_error_result.json"))

        val validated = AnalysisValidator.validate(result, code)

        assertEquals(result, validated)
    }

    @Test
    fun `unknown JSON fields are ignored for forward compatibility`() {
        val payload = """
            {
              "schemaVersion": 1,
              "errorType": "VALUE_ERROR",
              "plainEnglish": "The value was not accepted.",
              "steps": [
                {
                  "title": "Step",
                  "explanation": "Explanation",
                  "highlightLines": [1],
                  "variableState": [],
                  "focus": "CODE",
                  "futureField": "ignored"
                }
              ],
              "confidence": "LOW",
              "source": "RULES",
              "futureTopLevelField": {"nested": true}
            }
        """.trimIndent()

        val result = json.decodeFromString<AnalysisResult>(payload)

        assertEquals(ErrorType.VALUE_ERROR, result.errorType)
        assertEquals("Step", result.steps.single().title)
        assertFalse(result.steps.single().variableState.isNotEmpty())
    }
}
