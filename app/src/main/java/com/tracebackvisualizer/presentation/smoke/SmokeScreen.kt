package com.tracebackvisualizer.presentation.smoke

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tracebackvisualizer.domain.model.AnalysisResult
import com.tracebackvisualizer.domain.model.AnalysisSource
import com.tracebackvisualizer.domain.model.Confidence
import com.tracebackvisualizer.domain.model.ErrorType
import com.tracebackvisualizer.domain.model.StoryStep
import com.tracebackvisualizer.domain.model.VariableState
import com.tracebackvisualizer.presentation.theme.Amber
import com.tracebackvisualizer.presentation.theme.CardSlate
import com.tracebackvisualizer.presentation.theme.CodeFontFamily
import com.tracebackvisualizer.presentation.theme.Coral
import com.tracebackvisualizer.presentation.theme.DeepSlate
import com.tracebackvisualizer.presentation.theme.Ice
import com.tracebackvisualizer.presentation.theme.Midnight
import com.tracebackvisualizer.presentation.theme.Mint
import com.tracebackvisualizer.presentation.theme.Muted
import com.tracebackvisualizer.presentation.theme.OutlineSlate
import com.tracebackvisualizer.presentation.theme.Periwinkle

/**
 * Phase 1 diagnostic screen. It is intentionally focused on proving the real
 * analysis pipeline; the polished onboarding and story player arrive in later
 * phases.
 */
@Composable
fun SmokeScreen(
    modifier: Modifier = Modifier,
    viewModel: SmokeViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    SmokeContent(
        state = state,
        onAnalyze = viewModel::analyzeSample,
        modifier = modifier,
    )
}

@Composable
private fun SmokeContent(
    state: SmokeUiState,
    onAnalyze: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val background = Brush.verticalGradient(
        colors = listOf(Midnight, Color(0xFF0E1730), Midnight),
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(background),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Header()
            Intro()
            CodeCard(title = "main.py", code = SmokeSample.CODE)
            CodeCard(title = "traceback.txt", code = SmokeSample.TRACEBACK, accent = Coral)
            AnalyzeButton(isLoading = state.isAnalyzing, onClick = onAnalyze)

            state.errorMessage?.let { message -> ErrorCard(message) }
            state.result?.let { result -> ResultSection(result) }

            Text(
                text = "Static analysis only. Your code is parsed, never executed.",
                style = MaterialTheme.typography.bodySmall,
                color = Muted,
                modifier = Modifier.padding(bottom = 12.dp),
            )
        }
    }
}

@Composable
private fun Header() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Brush.linearGradient(listOf(Mint, Periwinkle))),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "TB",
                color = Midnight,
                fontWeight = FontWeight.Black,
                fontSize = 17.sp,
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "TraceBack Visualizer",
                style = MaterialTheme.typography.titleLarge,
                color = Ice,
            )
            Text(
                text = "Python errors, told as a story",
                style = MaterialTheme.typography.bodySmall,
                color = Muted,
            )
        }
        Badge(text = "PHASE 1", color = Mint)
    }
}

@Composable
private fun Intro() {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Analysis engine check",
            style = MaterialTheme.typography.headlineMedium,
            color = Ice,
        )
        Text(
            text = "Run the embedded Python 3.10 analyzer on a real traceback. " +
                "This screen verifies the AST parser, traceback parser, typed models " +
                "and the Kotlin–Python bridge before the app UI is built.",
            style = MaterialTheme.typography.bodyMedium,
            color = Muted,
        )
    }
}

@Composable
private fun AnalyzeButton(isLoading: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = !isLoading,
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = Mint,
            contentColor = Midnight,
        ),
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                strokeWidth = 2.dp,
                color = Midnight,
            )
            Spacer(Modifier.width(10.dp))
            Text("Analyzing…", fontWeight = FontWeight.SemiBold)
        } else {
            Text("Run static analysis", fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun ResultSection(result: AnalysisResult) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = CardSlate),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, OutlineSlate, RoundedCornerShape(20.dp)),
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "Result",
                    style = MaterialTheme.typography.titleMedium,
                    color = Ice,
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Badge(text = result.errorType.prettyLabel(), color = Coral)
                    Badge(
                        text = if (result.source == AnalysisSource.RULES) "RULES" else "LLM",
                        color = if (result.source == AnalysisSource.RULES) Mint else Amber,
                    )
                    Badge(
                        text = "${result.confidence.name} confidence",
                        color = result.confidence.color(),
                    )
                    Badge(text = "${result.latencyMs} ms", color = Periwinkle)
                }
                if (result.errorMessage.isNotBlank()) {
                    Text(
                        text = "${result.exceptionName}: ${result.errorMessage}",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = CodeFontFamily,
                            fontSize = 13.sp,
                        ),
                        color = Coral,
                    )
                }
                Text(
                    text = result.plainEnglish,
                    style = MaterialTheme.typography.bodyLarge,
                    color = Ice,
                )
                result.failingLine?.let { line ->
                    Text(
                        text = "Failing line: $line" +
                            (result.failingLineText?.let { "  ·  ${it.trim()}" } ?: ""),
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = CodeFontFamily),
                        color = Muted,
                    )
                }
            }
        }

        if (result.steps.isNotEmpty()) {
            SectionLabel("Debugging story · ${result.steps.size} steps")
            result.steps.forEachIndexed { index, step ->
                StoryStepCard(index = index, step = step)
            }
        }

        if (result.callStack.isNotEmpty()) {
            SectionLabel("Call stack")
            CallStackCard(result)
        }

        result.fix?.let { fix ->
            SectionLabel("Suggested correction")
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = CardSlate),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, OutlineSlate, RoundedCornerShape(18.dp)),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    CodeCard(title = "before.py", code = fix.before, accent = Coral)
                    CodeCard(title = "after.py", code = fix.after, accent = Mint)
                    Text(fix.why, style = MaterialTheme.typography.bodyMedium, color = Ice)
                    Text(
                        text = fix.disclaimer,
                        style = MaterialTheme.typography.bodySmall,
                        color = Amber,
                    )
                }
            }
        }

        if (result.warnings.isNotEmpty()) {
            WarningsCard(result.warnings)
        }
    }
}

@Composable
private fun StoryStepCard(index: Int, step: StoryStep) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = CardSlate),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, OutlineSlate, RoundedCornerShape(18.dp)),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Mint.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "${index + 1}",
                        color = Mint,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    text = step.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = Ice,
                )
            }
            Text(
                text = step.explanation,
                style = MaterialTheme.typography.bodyMedium,
                color = Muted,
            )
            if (step.highlightLines.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    step.highlightLines.forEach { line ->
                        Badge(text = "line $line", color = Amber)
                    }
                }
            }
            if (step.variableState.isNotEmpty()) {
                HorizontalDivider(color = OutlineSlate.copy(alpha = 0.7f))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    step.variableState.forEach { variable ->
                        VariableRow(variable)
                    }
                }
            }
        }
    }
}

@Composable
private fun VariableRow(variable: VariableState) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = variable.name,
                color = Mint,
                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = CodeFontFamily),
            )
            Text(
                text = " = ",
                color = Muted,
                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = CodeFontFamily),
            )
            Text(
                text = variable.value,
                color = Ice,
                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = CodeFontFamily),
            )
            if (!variable.isKnown) {
                Spacer(Modifier.width(8.dp))
                Badge(text = "UNKNOWN", color = Amber)
            }
        }
        Text(
            text = listOfNotNull(variable.typeName, variable.note).joinToString(" · "),
            style = MaterialTheme.typography.bodySmall,
            color = Muted,
        )
    }
}

@Composable
private fun CallStackCard(result: AnalysisResult) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = CardSlate),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, OutlineSlate, RoundedCornerShape(18.dp)),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            result.callStack.forEachIndexed { index, frame ->
                val isFailing = frame.isFailingFrame
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            if (isFailing) Coral.copy(alpha = 0.10f) else Color.Transparent,
                        )
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .background(
                                if (isFailing) Coral.copy(alpha = 0.18f) else OutlineSlate,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "${index + 1}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isFailing) Coral else Muted,
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${frame.file}:${frame.line ?: "?"} · ${frame.function}",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = CodeFontFamily,
                            ),
                            color = if (isFailing) Coral else Ice,
                        )
                        frame.codeLine?.let { codeLine ->
                            Text(
                                text = codeLine.trim(),
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = CodeFontFamily,
                                    fontSize = 11.sp,
                                ),
                                color = Muted,
                            )
                        }
                    }
                    if (isFailing) {
                        Badge(text = "FAILURE", color = Coral)
                    }
                }
            }
        }
    }
}

@Composable
private fun WarningsCard(warnings: List<String>) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Amber.copy(alpha = 0.08f)),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, Amber.copy(alpha = 0.35f), RoundedCornerShape(18.dp)),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = "Notes",
                style = MaterialTheme.typography.titleMedium,
                color = Amber,
            )
            warnings.forEach { warning ->
                Text(
                    text = "• $warning",
                    style = MaterialTheme.typography.bodySmall,
                    color = Ice,
                )
            }
        }
    }
}

@Composable
private fun ErrorCard(message: String) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Coral.copy(alpha = 0.10f)),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, Coral.copy(alpha = 0.4f), RoundedCornerShape(18.dp)),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = "Analysis failed",
                style = MaterialTheme.typography.titleMedium,
                color = Coral,
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = Ice,
            )
        }
    }
}

@Composable
private fun CodeCard(
    title: String,
    code: String,
    accent: Color = Mint,
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = DeepSlate),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, OutlineSlate, RoundedCornerShape(18.dp)),
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Dot(Coral.copy(alpha = 0.75f))
                    Dot(Amber.copy(alpha = 0.75f))
                    Dot(Mint.copy(alpha = 0.75f))
                }
                Spacer(Modifier.width(12.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = CodeFontFamily),
                    color = accent,
                )
            }
            HorizontalDivider(color = OutlineSlate.copy(alpha = 0.7f))
            Column(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(vertical = 10.dp),
            ) {
                code.lines().forEachIndexed { index, line ->
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = "${index + 1}",
                            modifier = Modifier.width(26.dp),
                            textAlign = TextAlign.End,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = CodeFontFamily,
                                fontSize = 12.sp,
                            ),
                            color = OutlineSlate,
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = line.ifEmpty { " " },
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = CodeFontFamily,
                                fontSize = 13.sp,
                                lineHeight = 20.sp,
                            ),
                            color = Ice,
                            softWrap = false,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Dot(color: Color) {
    Box(
        modifier = Modifier
            .size(8.dp)
            .clip(RoundedCornerShape(99.dp))
            .background(color),
    )
}

@Composable
private fun Badge(
    text: String,
    color: Color,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(color.copy(alpha = 0.10f))
            .border(1.dp, color.copy(alpha = 0.30f), RoundedCornerShape(999.dp))
            .padding(horizontal = 10.dp, vertical = 5.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = Muted,
        modifier = Modifier.padding(top = 6.dp),
    )
}

private fun ErrorType.prettyLabel(): String =
    name.lowercase()
        .split('_')
        .joinToString(" ") { word -> word.replaceFirstChar { it.uppercase() } }

private fun Confidence.color(): Color = when (this) {
    Confidence.HIGH -> Mint
    Confidence.MEDIUM -> Amber
    Confidence.LOW -> Coral
}
