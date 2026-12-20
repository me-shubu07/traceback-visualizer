package com.tracebackvisualizer.domain.analyzer

/** A user-facing failure from the analysis pipeline. */
open class AnalysisException(
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause)
