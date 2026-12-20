package com.tracebackvisualizer.domain.analyzer

import com.tracebackvisualizer.domain.model.AnalysisResult
import com.tracebackvisualizer.domain.model.AnalysisSource
import com.tracebackvisualizer.domain.model.Confidence
import com.tracebackvisualizer.domain.model.StepFocus
import com.tracebackvisualizer.domain.model.StoryStep
import com.tracebackvisualizer.domain.model.VariableState

/** Raised when a result is structurally unsafe or incomplete. */
class AnalysisValidationException(message: String) : AnalysisException(message)

/**
 * Structural validation applied to every result before the UI sees it. The same
 * checks will guard the optional LLM path in Phase 5, where malformed or
 * overconfident responses must never reach the screen.
 */
object AnalysisValidator {
    const val SUPPORTED_SCHEMA_VERSION: Int = 1

    fun validate(result: AnalysisResult, code: String): AnalysisResult {
        if (result.schemaVersion != SUPPORTED_SCHEMA_VERSION) {
            fail("Unsupported analysis schema version ${result.schemaVersion}.")
        }
        if (result.plainEnglish.isBlank()) fail("plainEnglish must not be blank.")
        if (result.steps.isEmpty()) fail("An analysis must contain at least one story step.")
        if (result.latencyMs < 0) fail("latencyMs must not be negative.")
        if (result.source == AnalysisSource.LLM && result.confidence == Confidence.HIGH) {
            fail("An LLM fallback result must not claim HIGH confidence.")
        }
        if (result.fix?.verified == true && result.source == AnalysisSource.LLM) {
            fail("An LLM suggestion can never be marked as verified.")
        }

        result.steps.forEachIndexed { index, step -> validateStep(step, index) }
        result.failingLine?.let { line ->
            if (line < 1) fail("failingLine must be a positive line number.")
        }

        val generatedWarnings = buildList {
            if (result.failingLine != null && code.isNotBlank() && result.failingLine > code.lines().size) {
                add(
                    "The traceback points to line ${result.failingLine}, but the pasted code " +
                        "has only ${code.lines().size} lines. Check that the code matches the traceback.",
                )
            }
            if (result.failingLine != null &&
                result.steps.none { it.focus == StepFocus.CODE && it.highlightLines.isNotEmpty() }
            ) {
                add("No story step highlights the failing line; the story may be incomplete.")
            }
        }

        return result.copy(warnings = (result.warnings + generatedWarnings).distinct())
    }

    private fun validateStep(step: StoryStep, index: Int) {
        if (step.title.isBlank()) fail("Story step ${index + 1} has a blank title.")
        if (step.explanation.isBlank()) fail("Story step ${index + 1} has a blank explanation.")
        if (step.highlightLines.any { it < 1 }) {
            fail("Story step ${index + 1} contains a non-positive line number.")
        }
        step.variableState.forEach { variable -> validateVariable(variable, index) }
    }

    private fun validateVariable(variable: VariableState, stepIndex: Int) {
        if (variable.name.isBlank()) {
            fail("A variable in story step ${stepIndex + 1} has a blank name.")
        }
        if (variable.value.isBlank()) {
            fail("Variable '${variable.name}' in story step ${stepIndex + 1} has a blank value.")
        }
    }

    private fun fail(message: String): Nothing = throw AnalysisValidationException(message)
}
