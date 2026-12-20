package com.tracebackvisualizer.domain.model

import kotlinx.serialization.Serializable

/**
 * The ten error families supported by the local rule engine, plus an explicit
 * fallback for everything else. The serialized names are part of the contract
 * between Python and Kotlin, so do not rename them without updating both sides.
 */
@Serializable
enum class ErrorType {
    NAME_ERROR,
    TYPE_ERROR,
    INDEX_ERROR,
    KEY_ERROR,
    VALUE_ERROR,
    ATTRIBUTE_ERROR,
    ZERO_DIVISION_ERROR,
    INDENTATION_ERROR,
    SYNTAX_ERROR,
    MODULE_NOT_FOUND_ERROR,
    UNKNOWN_ERROR,
}
