package com.tracebackvisualizer.domain.model

import kotlinx.serialization.Serializable

/** Where an explanation came from. The UI must always show this to the user. */
@Serializable
enum class AnalysisSource {
    RULES,
    LLM,
}

/** How sure the analyzer is, based on how much information was available. */
@Serializable
enum class Confidence {
    HIGH,
    MEDIUM,
    LOW,
}

/** Tells the story player which panel should be in focus for a step. */
@Serializable
enum class StepFocus {
    OVERVIEW,
    CODE,
    VARIABLES,
    CALL_STACK,
    FIX,
}
