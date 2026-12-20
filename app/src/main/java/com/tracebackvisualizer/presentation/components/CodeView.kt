package com.tracebackvisualizer.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tracebackvisualizer.presentation.theme.AppPalette
import com.tracebackvisualizer.presentation.theme.CodeFontFamily
import com.tracebackvisualizer.presentation.theme.LocalAppPalette

private val Mint: Color
    @Composable get() = LocalAppPalette.current.mint

private val Coral: Color
    @Composable get() = LocalAppPalette.current.coral

private val keywords = setOf(
    "and", "as", "assert", "async", "await", "break", "class", "continue", "def",
    "del", "elif", "else", "except", "False", "finally", "for", "from", "global",
    "if", "import", "in", "is", "lambda", "None", "nonlocal", "not", "or", "pass",
    "raise", "return", "True", "try", "while", "with", "yield", "match", "case",
)

private val builtins = setOf(
    "print", "len", "int", "float", "str", "list", "dict", "set", "tuple", "range",
    "enumerate", "zip", "sum", "min", "max", "sorted", "input", "open", "type",
)

/** A compact, syntax-coloured code panel with failing-line emphasis. */
@Composable
fun CodeView(
    code: String,
    modifier: Modifier = Modifier,
    highlightLines: Set<Int> = emptySet(),
    failingLine: Int? = null,
    accent: Color = Mint,
    maxVisibleLines: Int = 46,
) {
    val palette = LocalAppPalette.current
    val lines = rememberExcerpt(code, highlightLines, failingLine, maxVisibleLines)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(palette.codeBackground, RoundedCornerShape(14.dp))
            .border(1.dp, palette.outline, RoundedCornerShape(14.dp))
            .semantics {
                contentDescription = buildString {
                    append("Python source excerpt")
                    failingLine?.let { append(", error at line $it") }
                }
            }
            .horizontalScroll(rememberScrollState())
            .padding(vertical = 10.dp),
    ) {
        lines.forEach { item ->
            when (item) {
                is CodeLine.Gap -> {
                    Text(
                        text = "…",
                        modifier = Modifier.padding(start = 54.dp, top = 2.dp, bottom = 2.dp),
                        color = palette.outline,
                        fontFamily = CodeFontFamily,
                        fontSize = 12.sp,
                    )
                }

                is CodeLine.Source -> {
                    val isFailing = item.number == failingLine
                    val isHighlighted = item.number in highlightLines
                    val background = when {
                        isFailing -> Coral.copy(alpha = 0.14f)
                        isHighlighted -> accent.copy(alpha = 0.09f)
                        else -> Color.Transparent
                    }
                    Row(
                        modifier = Modifier
                            .background(background)
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = item.number.toString(),
                            modifier = Modifier.width(30.dp),
                            textAlign = TextAlign.End,
                            color = if (isFailing) Coral else palette.outline,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = CodeFontFamily,
                                fontSize = 12.sp,
                            ),
                        )
                        Text(
                            text = highlightPython(item.text.ifEmpty { " " }, palette),
                            color = palette.text,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = CodeFontFamily,
                                fontSize = 13.sp,
                                lineHeight = 20.sp,
                            ),
                            softWrap = false,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun rememberExcerpt(
    code: String,
    highlightLines: Set<Int>,
    failingLine: Int?,
    maxVisibleLines: Int,
): List<CodeLine> {
    // `remember` would need a key on every argument; deriving is cheap here and
    // keeps the preview stable when it is recomposed by a pager.
    val all = code.lines()
    if (all.size <= maxVisibleLines) {
        return all.mapIndexed { index, line -> CodeLine.Source(index + 1, line) }
    }
    val focus = failingLine ?: highlightLines.minOrNull() ?: 1
    val half = maxVisibleLines / 2
    var start = (focus - half).coerceAtLeast(0)
    var end = (start + maxVisibleLines).coerceAtMost(all.size)
    start = (end - maxVisibleLines).coerceAtLeast(0)
    val result = mutableListOf<CodeLine>()
    if (start > 0) result += CodeLine.Gap
    for (index in start until end) {
        result += CodeLine.Source(index + 1, all[index])
    }
    if (end < all.size) result += CodeLine.Gap
    return result
}

private sealed interface CodeLine {
    data class Source(val number: Int, val text: String) : CodeLine
    data object Gap : CodeLine
}

private fun highlightPython(source: String, palette: AppPalette): AnnotatedString = buildAnnotatedString {
    var index = 0
    while (index < source.length) {
        val char = source[index]
        when {
            char == '#' -> {
                withStyle(SpanStyle(color = palette.muted)) { append(source.substring(index)) }
                return@buildAnnotatedString
            }

            char == '"' || char == '\'' -> {
                val quote = char
                var end = index + 1
                while (end < source.length) {
                    if (source[end] == '\\') {
                        end += 2
                        continue
                    }
                    if (source[end] == quote) {
                        end++
                        break
                    }
                    end++
                }
                withStyle(SpanStyle(color = palette.syntaxString)) {
                    append(source.substring(index, end.coerceAtMost(source.length)))
                }
                index = end.coerceAtMost(source.length)
            }

            char.isDigit() -> {
                var end = index + 1
                while (end < source.length && (source[end].isDigit() || source[end] == '.')) end++
                withStyle(SpanStyle(color = palette.syntaxNumber)) { append(source.substring(index, end)) }
                index = end
            }

            char.isLetter() || char == '_' -> {
                var end = index + 1
                while (end < source.length && (source[end].isLetterOrDigit() || source[end] == '_')) end++
                val word = source.substring(index, end)
                val color = when {
                    word in keywords -> palette.syntaxKeyword
                    word in builtins -> palette.syntaxBuiltin
                    word.firstOrNull()?.isUpperCase() == true -> palette.syntaxNumber
                    else -> palette.text
                }
                withStyle(
                    SpanStyle(
                        color = color,
                        fontWeight = if (word in keywords) FontWeight.Medium else FontWeight.Normal,
                    ),
                ) {
                    append(word)
                }
                index = end
            }

            else -> {
                append(char)
                index++
            }
        }
    }
}
