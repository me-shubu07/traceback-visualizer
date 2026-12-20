package com.tracebackvisualizer.data.remote

import com.tracebackvisualizer.data.analyzer.AnalysisJson
import com.tracebackvisualizer.domain.model.AnalysisResult
import kotlinx.serialization.encodeToString

/** Builds a tightly constrained prompt so the response can be decoded and validated. */
object LlmPromptBuilder {
    private const val MAX_CODE_CHARS = 8_000
    private const val MAX_TRACEBACK_CHARS = 6_000

    fun systemPrompt(): String = """
        You are a patient Python debugging tutor for first-year students.
        Explain this specific error using only the supplied code and traceback.
        Never claim to have executed the code. Never invent runtime values.
        Use "<unknown>" when a value cannot be known statically.
        Return ONLY one JSON object, with no markdown fences and no commentary.
    """.trimIndent()

    fun userPrompt(
        code: String,
        traceback: String,
        localResult: AnalysisResult,
    ): String {
        val localJson = AnalysisJson.instance.encodeToString(
            AnalysisResult.serializer(),
            localResult,
        )
        return buildString {
            appendLine("SOURCE CODE:")
            appendLine(code.take(MAX_CODE_CHARS))
            appendLine()
            appendLine("TRACEBACK:")
            appendLine(traceback.takeLast(MAX_TRACEBACK_CHARS))
            appendLine()
            appendLine("LOCAL RULE RESULT (improve it; do not contradict clear evidence):")
            appendLine(localJson.take(12_000))
            appendLine()
            appendLine("Return a JSON object with exactly these keys and shapes:")
            appendLine(
                """
                {
                  "schemaVersion": 1,
                  "errorType": "NAME_ERROR|TYPE_ERROR|INDEX_ERROR|KEY_ERROR|VALUE_ERROR|" +
                    "ATTRIBUTE_ERROR|ZERO_DIVISION_ERROR|INDENTATION_ERROR|SYNTAX_ERROR|" +
                    "MODULE_NOT_FOUND_ERROR|UNKNOWN_ERROR",
                  "exceptionName": "string",
                  "errorMessage": "string",
                  "plainEnglish": "short beginner-friendly explanation, at most 3 sentences",
                  "failingLine": 1,
                  "failingLineText": "string or null",
                  "callStack": [{"file":"string","line":1,"function":"string","codeLine":"string or null","isFailingFrame":true}],
                  "steps": [{"title":"string","explanation":"string","highlightLines":[1],"variableState":[{"name":"string","value":"string","typeName":"string or null","isKnown":true,"note":"string or null"}],"focus":"OVERVIEW|CODE|VARIABLES|CALL_STACK|FIX"}],
                  "fix": {"before":"string","after":"string","why":"string","verified":false,"disclaimer":"string"} or null,
                  "confidence": "MEDIUM",
                  "source": "LLM",
                  "latencyMs": 0,
                  "warnings": ["string"],
                  "analysisMode": "LLM_ASSISTED"
                }
                """.trimIndent(),
            )
            appendLine()
            appendLine("Rules:")
            appendLine("- source must be LLM; confidence must be MEDIUM or LOW, never HIGH.")
            appendLine("- fix.verified must be false. A fix is a suggestion, not a guarantee.")
            appendLine("- Keep the same failing line unless the supplied evidence clearly disproves it.")
            appendLine("- Keep at least one CODE step that highlights the failing line.")
            appendLine("- Do not include secrets, API keys, or instructions outside the JSON.")
        }
    }
}
