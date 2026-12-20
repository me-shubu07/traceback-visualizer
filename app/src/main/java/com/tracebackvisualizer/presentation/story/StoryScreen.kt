@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.tracebackvisualizer.presentation.story

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.DataObject
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tracebackvisualizer.data.session.AnalysisBundle
import com.tracebackvisualizer.domain.model.AnalysisResult
import com.tracebackvisualizer.domain.model.CodeFix
import com.tracebackvisualizer.domain.model.StackFrame
import com.tracebackvisualizer.domain.model.StepFocus
import com.tracebackvisualizer.domain.model.StoryStep
import com.tracebackvisualizer.domain.model.VariableState
import com.tracebackvisualizer.presentation.components.AppBackground
import com.tracebackvisualizer.presentation.components.BackButton
import com.tracebackvisualizer.presentation.components.CodeView
import com.tracebackvisualizer.presentation.components.InfoPill
import com.tracebackvisualizer.presentation.components.SurfaceCard
import com.tracebackvisualizer.presentation.components.accentColor
import com.tracebackvisualizer.presentation.components.displayName
import com.tracebackvisualizer.presentation.components.label
import com.tracebackvisualizer.presentation.theme.CodeFontFamily
import com.tracebackvisualizer.presentation.theme.LocalAppPalette
import kotlinx.coroutines.launch

private val Mint: Color
    @Composable get() = LocalAppPalette.current.mint

private val Periwinkle: Color
    @Composable get() = LocalAppPalette.current.periwinkle

private val Amber: Color
    @Composable get() = LocalAppPalette.current.amber

private val Coral: Color
    @Composable get() = LocalAppPalette.current.coral

private val Ice: Color
    @Composable get() = LocalAppPalette.current.text

private val Muted: Color
    @Composable get() = LocalAppPalette.current.muted

private val CardSlate: Color
    @Composable get() = LocalAppPalette.current.card

private val DeepSlate: Color
    @Composable get() = LocalAppPalette.current.surface

private val ElevatedSlate: Color
    @Composable get() = LocalAppPalette.current.elevated

private val OutlineSlate: Color
    @Composable get() = LocalAppPalette.current.outline

private val BodyText: Color
    @Composable get() = LocalAppPalette.current.softText

@Composable
fun StoryScreen(
    onBack: () -> Unit,
    onDone: () -> Unit,
    viewModel: StoryViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    AppBackground {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = "Debugging story",
                            style = MaterialTheme.typography.titleLarge,
                            color = Ice,
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(
                                Icons.AutoMirrored.Outlined.ArrowBack,
                                contentDescription = "Go back",
                                tint = Ice,
                            )
                        }
                    },
                    actions = {
                        state.bundle?.result?.let { result ->
                            InfoPill(
                                text = if (result.source.name == "LLM") "AI" else "LOCAL",
                                color = if (result.source.name == "LLM") Periwinkle else Mint,
                                modifier = Modifier.padding(end = 12.dp),
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                    ),
                )
            },
        ) { padding ->
            val bundle = state.bundle
            when {
                state.isLoading -> LoadingStory(Modifier.padding(padding))
                bundle == null -> MissingStory(
                    modifier = Modifier.padding(padding),
                    onBack = onBack,
                )
                else -> StoryBody(
                    bundle = bundle,
                    state = state,
                    onBack = onBack,
                    onDone = onDone,
                    onEnhance = viewModel::enhance,
                    onDismissAiError = viewModel::dismissAiError,
                    modifier = Modifier.padding(padding),
                )
            }
        }
    }
}

@Composable
private fun StoryBody(
    bundle: AnalysisBundle,
    state: StoryUiState,
    onBack: () -> Unit,
    onDone: () -> Unit,
    onEnhance: () -> Unit,
    onDismissAiError: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val result = bundle.result
    val steps = result.steps
    val pagerState = rememberPagerState(pageCount = { steps.size })
    val scope = rememberCoroutineScope()

    LaunchedEffect(steps.size) {
        if (steps.isNotEmpty() && pagerState.currentPage > steps.lastIndex) {
            pagerState.scrollToPage(steps.lastIndex)
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ResultHeader(result)
            if (state.llmConfigured && result.source.name != "LLM") {
                OutlinedButton(
                    onClick = onEnhance,
                    enabled = !state.isEnhancing,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp,
                        Periwinkle.copy(alpha = 0.45f),
                    ),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Periwinkle),
                ) {
                    if (state.isEnhancing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = Periwinkle,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Asking the AI assistant…")
                    } else {
                        Icon(
                            Icons.Outlined.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Enhance this story with AI")
                    }
                }
            }
            state.aiError?.let { message ->
                AiErrorBanner(message = message, onDismiss = onDismissAiError)
            }
            if (result.source.name == "LLM") {
                AiNotice()
            }
            StepProgress(current = pagerState.currentPage, total = steps.size)
        }

        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            pageSpacing = 16.dp,
        ) { page ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                val step = steps[page]
                StepHeading(step = step, index = page, total = steps.size)
                StepPanel(
                    step = step,
                    bundle = bundle,
                    result = result,
                )
                Spacer(Modifier.height(4.dp))
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedButton(
                onClick = { scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) } },
                enabled = pagerState.currentPage > 0,
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, OutlineSlate),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = Ice,
                    disabledContentColor = OutlineSlate,
                ),
            ) {
                Icon(
                    Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = null,
                    modifier = Modifier.size(17.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text("Back")
            }
            Button(
                onClick = {
                    if (pagerState.currentPage == steps.lastIndex) {
                        onDone()
                    } else {
                        scope.launch {
                            pagerState.animateScrollToPage(pagerState.currentPage + 1)
                        }
                    }
                },
                modifier = Modifier
                    .weight(1.4f)
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Mint,
                    contentColor = Color(0xFF07121F),
                ),
            ) {
                Text(
                    text = if (pagerState.currentPage == steps.lastIndex) "Done" else "Next step",
                    fontWeight = FontWeight.Bold,
                )
                if (pagerState.currentPage != steps.lastIndex) {
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        Icons.AutoMirrored.Outlined.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ResultHeader(result: AnalysisResult) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        result.errorType.accentColor.copy(alpha = 0.18f),
                        CardSlate,
                    ),
                ),
            )
            .border(1.dp, OutlineSlate, RoundedCornerShape(22.dp)),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(result.errorType.accentColor.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.WarningAmber,
                        contentDescription = null,
                        tint = result.errorType.accentColor,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = result.errorType.displayName,
                        style = MaterialTheme.typography.titleLarge,
                        color = Ice,
                    )
                    Text(
                        text = result.exceptionName.ifBlank { "Python exception" },
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = CodeFontFamily),
                        color = result.errorType.accentColor,
                    )
                }
            }
            if (result.errorMessage.isNotBlank()) {
                Text(
                    text = result.errorMessage,
                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = CodeFontFamily),
                    color = Ice,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                InfoPill(
                    text = result.source.label,
                    color = if (result.source.name == "LLM") Periwinkle else Mint,
                )
                InfoPill(text = result.confidence.label, color = result.confidence.accentColor)
                InfoPill(text = "${result.latencyMs} ms", color = OutlineSlate)
            }
            result.failingLine?.let { line ->
                Text(
                    text = "Stopped at line $line" +
                        (result.failingLineText?.takeIf { it.isNotBlank() }?.let { " · ${it.trim()}" } ?: ""),
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = CodeFontFamily),
                    color = Muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun StepProgress(current: Int, total: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        LinearProgressIndicator(
            progress = { if (total == 0) 0f else (current + 1f) / total },
            modifier = Modifier
                .weight(1f)
                .height(4.dp)
                .clip(RoundedCornerShape(99.dp)),
            color = Mint,
            trackColor = OutlineSlate,
        )
        Text(
            text = "STEP ${current + 1} / $total",
            color = Muted,
            style = MaterialTheme.typography.labelSmall,
        )
    }
}

@Composable
private fun StepHeading(step: StoryStep, index: Int, total: Int) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(step.focus.color.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "${index + 1}",
                color = step.focus.color,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = step.focus.label,
                style = MaterialTheme.typography.labelSmall,
                color = step.focus.color,
            )
            Text(
                text = step.title,
                style = MaterialTheme.typography.titleLarge,
                color = Ice,
            )
        }
        Text(
            text = "$index/$total",
            style = MaterialTheme.typography.labelSmall,
            color = OutlineSlate,
        )
    }
}

@Composable
private fun StepPanel(
    step: StoryStep,
    bundle: AnalysisBundle,
    result: AnalysisResult,
) {
    Text(
        text = step.explanation,
        style = MaterialTheme.typography.bodyLarge,
        color = BodyText,
    )
    when (step.focus) {
        StepFocus.CODE -> CodePanel(step, bundle, result)
        StepFocus.VARIABLES -> VariablesPanel(step)
        StepFocus.CALL_STACK -> CallStackPanel(result, step)
        StepFocus.FIX -> FixPanel(result)
        StepFocus.OVERVIEW -> OverviewPanel(result)
    }
}

@Composable
private fun CodePanel(
    step: StoryStep,
    bundle: AnalysisBundle,
    result: AnalysisResult,
) {
    val highlights = (step.highlightLines + listOfNotNull(result.failingLine)).toSet()
    CodeView(
        code = bundle.code,
        highlightLines = highlights,
        failingLine = result.failingLine,
    )
    result.failingLine?.let { line ->
        Text(
            text = "Line $line is highlighted in coral. Other clues from this step use mint.",
            color = Muted,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
private fun VariablesPanel(step: StoryStep) {
    if (step.variableState.isEmpty()) {
        NoteCard(
            title = "No static values here",
            body = "No names were visible before this line, or the analyzer could not read them " +
                "without running the program. Unknown values are never guessed.",
            color = Periwinkle,
        )
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        step.variableState.forEach { variable ->
            VariableCard(variable)
        }
        Text(
            text = "Values are read from the source only. Anything computed at runtime is marked UNKNOWN.",
            color = Muted,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
private fun VariableCard(variable: VariableState) {
    SurfaceCard(
        modifier = Modifier.fillMaxWidth(),
        color = ElevatedSlate.copy(alpha = 0.55f),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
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
                    modifier = Modifier.weight(1f),
                )
                if (!variable.isKnown) {
                    InfoPill(text = "UNKNOWN", color = Amber)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                variable.typeName?.let { type ->
                    InfoPill(text = type, color = Periwinkle)
                }
                variable.note?.let { note ->
                    Text(
                        text = note,
                        color = Muted,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
    }
}

@Composable
private fun CallStackPanel(result: AnalysisResult, step: StoryStep) {
    if (result.callStack.isEmpty()) {
        NoteCard(
            title = "No call stack",
            body = "This traceback did not include usable File lines. Paste the complete red message " +
                "to see every function call.",
            color = Amber,
        )
        return
    }
    SurfaceCard(modifier = Modifier.fillMaxWidth(), color = DeepSlate) {
        Column(modifier = Modifier.padding(vertical = 12.dp)) {
            result.callStack.forEachIndexed { index, frame ->
                StackFrameRow(index, frame)
            }
        }
    }
    Text(
        text = "Read from the last frame upward: that is where execution actually stopped.",
        color = Muted,
        style = MaterialTheme.typography.bodySmall,
    )
}

@Composable
private fun StackFrameRow(index: Int, frame: StackFrame) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                if (frame.isFailingFrame) Coral.copy(alpha = 0.10f) else Color.Transparent,
            )
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(
                    if (frame.isFailingFrame) Coral.copy(alpha = 0.18f) else OutlineSlate,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "${index + 1}",
                style = MaterialTheme.typography.labelSmall,
                color = if (frame.isFailingFrame) Coral else Muted,
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "${frame.file}:${frame.line ?: "?"}",
                    color = if (frame.isFailingFrame) Coral else Ice,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = CodeFontFamily),
                    modifier = Modifier.weight(1f),
                )
                if (frame.isFailingFrame) {
                    InfoPill(text = "FAILURE", color = Coral)
                }
            }
            Text(
                text = frame.function,
                color = Muted,
                style = MaterialTheme.typography.bodySmall,
            )
            frame.codeLine?.takeIf { it.isNotBlank() }?.let { line ->
                Text(
                    text = line.trim(),
                    color = Muted,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = CodeFontFamily,
                        fontSize = 11.sp,
                    ),
                )
            }
        }
    }
}

@Composable
private fun FixPanel(result: AnalysisResult) {
    val fix = result.fix
    if (fix == null) {
        NoteCard(
            title = "No safe code edit",
            body = "The analyzer could not change this line without guessing. The hint above is " +
                "still useful: make one small change and run again.",
            color = Amber,
        )
    } else {
        FixCard(fix)
    }
    if (result.source.name == "LLM") {
        AiNotice()
    }
}

@Composable
private fun FixCard(fix: CodeFix) {
    SurfaceCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = fix.why,
                color = Ice,
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                text = "BEFORE",
                style = MaterialTheme.typography.labelSmall,
                color = Coral,
            )
            CodeView(code = fix.before, accent = Coral, maxVisibleLines = 20)
            Text(
                text = "ONE POSSIBLE FIX",
                style = MaterialTheme.typography.labelSmall,
                color = Mint,
            )
            CodeView(code = fix.after, accent = Mint, maxVisibleLines = 30)
            HorizontalDivider(color = OutlineSlate)
            Row(verticalAlignment = Alignment.Top) {
                Icon(
                    Icons.Outlined.WarningAmber,
                    contentDescription = null,
                    tint = Amber,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = fix.disclaimer,
                    color = Amber,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

@Composable
private fun OverviewPanel(result: AnalysisResult) {
    SurfaceCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            FactRow("Failing line", result.failingLine?.toString() ?: "not found", Mint)
            FactRow("Confidence", result.confidence.label, result.confidence.accentColor)
            FactRow("Source", result.source.label, if (result.source.name == "LLM") Periwinkle else Mint)
            FactRow("Call stack", "${result.callStack.size} frame(s)", Periwinkle)
            FactRow("Story steps", "${result.steps.size}", Amber)
            if (result.warnings.isNotEmpty()) {
                HorizontalDivider(color = OutlineSlate)
                Text(
                    text = "Notes from the analyzer",
                    style = MaterialTheme.typography.titleMedium,
                    color = Amber,
                )
                result.warnings.forEach { warning ->
                    Text(
                        text = "• $warning",
                        style = MaterialTheme.typography.bodySmall,
                        color = Muted,
                    )
                }
            }
        }
    }
}

@Composable
private fun FactRow(label: String, value: String, color: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            color = Muted,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.weight(1f),
        )
        InfoPill(text = value, color = color)
    }
}

@Composable
private fun NoteCard(title: String, body: String, color: Color) {
    SurfaceCard(
        modifier = Modifier.fillMaxWidth(),
        color = color.copy(alpha = 0.08f),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.DataObject,
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = color,
                )
            }
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = Ice,
            )
        }
    }
}

@Composable
private fun AiNotice() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Periwinkle.copy(alpha = 0.10f))
            .padding(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(
            Icons.Outlined.AutoAwesome,
            contentDescription = null,
            tint = Periwinkle,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = "AI-assisted story. The local analyzer ran first, but this explanation is " +
                "model-generated and may be incomplete. Verify suggestions before using them.",
            color = Ice,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
private fun AiErrorBanner(message: String, onDismiss: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Coral.copy(alpha = 0.12f))
            .border(1.dp, Coral.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = message,
            color = Ice,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = onDismiss) {
            Text("Dismiss", color = Coral)
        }
    }
}

@Composable
private fun LoadingStory(modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = Mint)
    }
}

@Composable
private fun MissingStory(modifier: Modifier = Modifier, onBack: () -> Unit) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            Icons.Outlined.Layers,
            contentDescription = null,
            tint = Amber,
            modifier = Modifier.size(42.dp),
        )
        Spacer(Modifier.height(12.dp))
        Text("This analysis is not in memory", style = MaterialTheme.typography.titleLarge, color = Ice)
        Text(
            "Open a saved analysis from History, or start a new one.",
            color = Muted,
            style = MaterialTheme.typography.bodyMedium,
        )
        Spacer(Modifier.height(18.dp))
        Button(
            onClick = onBack,
            colors = ButtonDefaults.buttonColors(containerColor = Mint, contentColor = Color(0xFF07121F)),
        ) {
            Text("Go back")
        }
    }
}

private val StepFocus.label: String
    get() = when (this) {
        StepFocus.OVERVIEW -> "OVERVIEW"
        StepFocus.CODE -> "THE CODE"
        StepFocus.VARIABLES -> "VARIABLES"
        StepFocus.CALL_STACK -> "CALL STACK"
        StepFocus.FIX -> "THE FIX"
    }

private val StepFocus.color: Color
    @Composable get() = when (this) {
        StepFocus.OVERVIEW -> Mint
        StepFocus.CODE -> Periwinkle
        StepFocus.VARIABLES -> Amber
        StepFocus.CALL_STACK -> Periwinkle
        StepFocus.FIX -> Coral
    }
