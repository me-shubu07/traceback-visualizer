package com.tracebackvisualizer.presentation.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.tracebackvisualizer.domain.model.AnalysisSource
import com.tracebackvisualizer.domain.model.Confidence
import com.tracebackvisualizer.domain.model.ErrorType
import com.tracebackvisualizer.presentation.theme.LocalAppPalette
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

val ErrorType.displayName: String
    get() = when (this) {
        ErrorType.NAME_ERROR -> "NameError"
        ErrorType.TYPE_ERROR -> "TypeError"
        ErrorType.INDEX_ERROR -> "IndexError"
        ErrorType.KEY_ERROR -> "KeyError"
        ErrorType.VALUE_ERROR -> "ValueError"
        ErrorType.ATTRIBUTE_ERROR -> "AttributeError"
        ErrorType.ZERO_DIVISION_ERROR -> "ZeroDivisionError"
        ErrorType.INDENTATION_ERROR -> "IndentationError"
        ErrorType.SYNTAX_ERROR -> "SyntaxError"
        ErrorType.MODULE_NOT_FOUND_ERROR -> "ModuleNotFoundError"
        ErrorType.UNKNOWN_ERROR -> "Unknown error"
    }

val ErrorType.shortLabel: String
    get() = when (this) {
        ErrorType.NAME_ERROR -> "Name"
        ErrorType.TYPE_ERROR -> "Type"
        ErrorType.INDEX_ERROR -> "Index"
        ErrorType.KEY_ERROR -> "Key"
        ErrorType.VALUE_ERROR -> "Value"
        ErrorType.ATTRIBUTE_ERROR -> "Attribute"
        ErrorType.ZERO_DIVISION_ERROR -> "Zero division"
        ErrorType.INDENTATION_ERROR -> "Indentation"
        ErrorType.SYNTAX_ERROR -> "Syntax"
        ErrorType.MODULE_NOT_FOUND_ERROR -> "Module"
        ErrorType.UNKNOWN_ERROR -> "Unknown"
    }

val ErrorType.accentColor: Color
    @Composable get() = when (this) {
        ErrorType.NAME_ERROR -> LocalAppPalette.current.coral
        ErrorType.TYPE_ERROR -> LocalAppPalette.current.amber
        ErrorType.INDEX_ERROR -> LocalAppPalette.current.periwinkle
        ErrorType.KEY_ERROR -> LocalAppPalette.current.coral
        ErrorType.VALUE_ERROR -> LocalAppPalette.current.mint
        ErrorType.ATTRIBUTE_ERROR -> LocalAppPalette.current.amber
        ErrorType.ZERO_DIVISION_ERROR -> LocalAppPalette.current.coral
        ErrorType.INDENTATION_ERROR -> LocalAppPalette.current.periwinkle
        ErrorType.SYNTAX_ERROR -> LocalAppPalette.current.coral
        ErrorType.MODULE_NOT_FOUND_ERROR -> LocalAppPalette.current.amber
        ErrorType.UNKNOWN_ERROR -> LocalAppPalette.current.periwinkle
    }

val ErrorType.coachLine: String
    get() = when (this) {
        ErrorType.NAME_ERROR -> "A name was used before it existed."
        ErrorType.TYPE_ERROR -> "Two values had incompatible types."
        ErrorType.INDEX_ERROR -> "A position outside the sequence was requested."
        ErrorType.KEY_ERROR -> "A dictionary key was missing."
        ErrorType.VALUE_ERROR -> "A value was the right type but not acceptable."
        ErrorType.ATTRIBUTE_ERROR -> "An attribute does not exist on this object."
        ErrorType.ZERO_DIVISION_ERROR -> "A calculation divided by zero."
        ErrorType.INDENTATION_ERROR -> "Python could not read the block structure."
        ErrorType.SYNTAX_ERROR -> "Python's grammar rejected the file."
        ErrorType.MODULE_NOT_FOUND_ERROR -> "An import could not be found."
        ErrorType.UNKNOWN_ERROR -> "The local rules do not cover this exception yet."
    }

val Confidence.accentColor: Color
    @Composable get() = when (this) {
        Confidence.HIGH -> LocalAppPalette.current.mint
        Confidence.MEDIUM -> LocalAppPalette.current.amber
        Confidence.LOW -> LocalAppPalette.current.coral
    }

val Confidence.label: String
    get() = when (this) {
        Confidence.HIGH -> "High confidence"
        Confidence.MEDIUM -> "Medium confidence"
        Confidence.LOW -> "Low confidence"
    }

val AnalysisSource.label: String
    get() = when (this) {
        AnalysisSource.RULES -> "On-device rules"
        AnalysisSource.LLM -> "AI assisted"
    }

fun formatTimestamp(epochMillis: Long): String =
    SimpleDateFormat("d MMM · HH:mm", Locale.getDefault()).format(Date(epochMillis))
