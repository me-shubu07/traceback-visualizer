package com.tracebackvisualizer.domain.analyzer

/**
 * Input sizes are capped before crossing the Kotlin/Python bridge. This keeps
 * malformed or hostile pastes from freezing the UI thread or exhausting memory.
 */
object InputLimits {
    const val MAX_CODE_CHARS: Int = 100_000
    const val MAX_TRACEBACK_CHARS: Int = 50_000

    data class Prepared(
        val code: String,
        val tracebackText: String,
        val warning: String?,
    )

    fun prepare(code: String, tracebackText: String): Prepared {
        val truncatedCode = code.take(MAX_CODE_CHARS)
        // The useful part of a traceback is at the end: the exception line and
        // the deepest frames. Keep the tail rather than the header.
        val truncatedTraceback =
            if (tracebackText.length > MAX_TRACEBACK_CHARS) {
                tracebackText.takeLast(MAX_TRACEBACK_CHARS)
            } else {
                tracebackText
            }
        val warning = when {
            code.length > MAX_CODE_CHARS && tracebackText.length > MAX_TRACEBACK_CHARS ->
                "Input was too large. Only the first $MAX_CODE_CHARS code characters and " +
                    "the last $MAX_TRACEBACK_CHARS traceback characters were analyzed."

            code.length > MAX_CODE_CHARS ->
                "Code was too large. Only the first $MAX_CODE_CHARS characters were analyzed."

            tracebackText.length > MAX_TRACEBACK_CHARS ->
                "Traceback was too large. Only the last $MAX_TRACEBACK_CHARS characters were analyzed."

            else -> null
        }
        return Prepared(truncatedCode, truncatedTraceback, warning)
    }
}
