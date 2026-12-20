package com.tracebackvisualizer.domain.analyzer

import com.tracebackvisualizer.domain.model.AnalysisResult
import com.tracebackvisualizer.domain.model.AnalysisSource
import com.tracebackvisualizer.domain.model.CodeFix
import com.tracebackvisualizer.domain.model.Confidence
import com.tracebackvisualizer.domain.model.ErrorType
import com.tracebackvisualizer.domain.model.StepFocus
import com.tracebackvisualizer.domain.model.StoryStep
import com.tracebackvisualizer.domain.model.VariableState
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class AnalysisValidatorTest {

    private val code = "a = 1\nb = 2\nprint(a + b)"

    private fun validResult(
        source: AnalysisSource = AnalysisSource.RULES,
        confidence: Confidence = Confidence.HIGH,
        failingLine: Int? = 3,
        steps: List<StoryStep> = listOf(
            StoryStep(
                title = "Python stopped here",
                explanation = "Line 3 raised the error.",
                highlightLines = listOf(3),
                focus = StepFocus.CODE,
            ),
        ),
        fix: CodeFix? = null,
        warnings: List<String> = emptyList(),
        schemaVersion: Int = 1,
    ) = AnalysisResult(
        schemaVersion = schemaVersion,
        errorType = ErrorType.TYPE_ERROR,
        exceptionName = "TypeError",
        errorMessage = "unsupported operand type(s)",
        plainEnglish = "The operation received incompatible types.",
        failingLine = failingLine,
        failingLineText = "print(a + b)",
        steps = steps,
        fix = fix,
        confidence = confidence,
        source = source,
        latencyMs = 12,
        warnings = warnings,
    )

    @Test
    fun `accepts a well-formed rule result`() {
        val validated = AnalysisValidator.validate(validResult(), code)

        assertEquals(1, validated.schemaVersion)
        assertEquals(AnalysisSource.RULES, validated.source)
    }

    @Test
    fun `rejects blank explanations`() {
        val result = validResult(
            steps = listOf(
                StoryStep(
                    title = "Step",
                    explanation = " ",
                    focus = StepFocus.CODE,
                ),
            ),
        )

        assertFailsWith<AnalysisValidationException> {
            AnalysisValidator.validate(result, code)
        }
    }

    @Test
    fun `rejects empty stories`() {
        assertFailsWith<AnalysisValidationException> {
            AnalysisValidator.validate(validResult(steps = emptyList()), code)
        }
    }

    @Test
    fun `rejects unsupported schema versions`() {
        assertFailsWith<AnalysisValidationException> {
            AnalysisValidator.validate(validResult(schemaVersion = 99), code)
        }
    }

    @Test
    fun `rejects non-positive line numbers`() {
        assertFailsWith<AnalysisValidationException> {
            AnalysisValidator.validate(validResult(failingLine = 0), code)
        }
    }

    @Test
    fun `warns when the traceback line is outside the pasted code`() {
        val validated = AnalysisValidator.validate(validResult(failingLine = 99), code)

        assertContains(
            validated.warnings.joinToString(" "),
            "has only 3 lines",
        )
    }

    @Test
    fun `rejects an LLM result claiming high confidence`() {
        assertFailsWith<AnalysisValidationException> {
            AnalysisValidator.validate(
                validResult(source = AnalysisSource.LLM, confidence = Confidence.HIGH),
                code,
            )
        }
    }

    @Test
    fun `rejects an LLM fix marked as verified`() {
        val fix = CodeFix(
            before = "print(a + b)",
            after = "print(str(a) + str(b))",
            why = "Both sides must be text.",
            verified = true,
        )

        assertFailsWith<AnalysisValidationException> {
            AnalysisValidator.validate(
                validResult(
                    source = AnalysisSource.LLM,
                    confidence = Confidence.MEDIUM,
                    fix = fix,
                ),
                code,
            )
        }
    }

    @Test
    fun `rejects blank variable values`() {
        val result = validResult(
            steps = listOf(
                StoryStep(
                    title = "Variables",
                    explanation = "Snapshot",
                    variableState = listOf(
                        VariableState(name = "a", value = " ", isKnown = false),
                    ),
                    focus = StepFocus.VARIABLES,
                ),
            ),
        )

        assertFailsWith<AnalysisValidationException> {
            AnalysisValidator.validate(result, code)
        }
    }

    @Test
    fun `warns when no step highlights the failing line`() {
        val result = validResult(
            steps = listOf(
                StoryStep(
                    title = "Overview",
                    explanation = "No highlight.",
                    focus = StepFocus.OVERVIEW,
                ),
            ),
        )

        val validated = AnalysisValidator.validate(result, code)

        assertContains(validated.warnings.joinToString(" "), "No story step highlights")
    }
}
