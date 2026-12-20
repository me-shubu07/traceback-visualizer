package com.tracebackvisualizer.domain.model

import kotlinx.serialization.Serializable

/**
 * A variable visible near the failing line.
 *
 * [isKnown] is false whenever the value can only be produced by running the
 * program. The analyzer never executes user code, so those entries are marked
 * explicitly instead of being guessed.
 */
@Serializable
data class VariableState(
    val name: String,
    val value: String,
    val typeName: String? = null,
    val isKnown: Boolean = true,
    val note: String? = null,
)

/** One frame of the Python call stack, ordered from outermost to innermost. */
@Serializable
data class StackFrame(
    val file: String,
    val line: Int? = null,
    val function: String = "<module>",
    val codeLine: String? = null,
    val isFailingFrame: Boolean = false,
)

/**
 * A suggested correction. [verified] must stay false: suggestions are static
 * hypotheses, never guaranteed fixes.
 */
@Serializable
data class CodeFix(
    val before: String,
    val after: String,
    val why: String,
    val verified: Boolean = false,
    val disclaimer: String =
        "This suggestion is not guaranteed to work. Review it and run the corrected code yourself.",
)

/** One narrated scene in the story player. */
@Serializable
data class StoryStep(
    val title: String,
    val explanation: String,
    val highlightLines: List<Int> = emptyList(),
    val variableState: List<VariableState> = emptyList(),
    val focus: StepFocus = StepFocus.CODE,
)

/**
 * Complete, typed result of one static analysis.
 *
 * Field names mirror the JSON produced by the Python analyzer. [latencyMs] is
 * overwritten by the Kotlin bridge with a measured wall-clock value.
 */
@Serializable
data class AnalysisResult(
    val schemaVersion: Int = 1,
    val errorType: ErrorType = ErrorType.UNKNOWN_ERROR,
    val exceptionName: String = "",
    val errorMessage: String = "",
    val plainEnglish: String = "",
    val failingLine: Int? = null,
    val failingLineText: String? = null,
    val callStack: List<StackFrame> = emptyList(),
    val steps: List<StoryStep> = emptyList(),
    val fix: CodeFix? = null,
    val confidence: Confidence = Confidence.LOW,
    val source: AnalysisSource = AnalysisSource.RULES,
    val latencyMs: Long = 0,
    val warnings: List<String> = emptyList(),
    val analysisMode: String = "STATIC_ONLY",
)
