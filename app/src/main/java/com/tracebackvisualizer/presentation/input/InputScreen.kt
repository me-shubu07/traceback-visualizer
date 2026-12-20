@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.tracebackvisualizer.presentation.input

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.KeyboardOptions
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tracebackvisualizer.presentation.components.AppBackground
import com.tracebackvisualizer.presentation.components.BackButton
import com.tracebackvisualizer.presentation.components.InfoPill
import com.tracebackvisualizer.presentation.components.SectionLabel
import com.tracebackvisualizer.presentation.components.accentColor
import com.tracebackvisualizer.presentation.components.displayName
import com.tracebackvisualizer.presentation.components.shortLabel
import com.tracebackvisualizer.presentation.theme.CodeFontFamily
import com.tracebackvisualizer.presentation.theme.LocalAppPalette

private val Mint: Color
    @Composable get() = LocalAppPalette.current.mint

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

private val OutlineSlate: Color
    @Composable get() = LocalAppPalette.current.outline

@Composable
fun InputScreen(
    onBack: () -> Unit,
    onAnalyzed: () -> Unit,
    viewModel: InputViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.openStory.collect { onAnalyzed() }
    }

    AppBackground {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = "New analysis",
                                style = MaterialTheme.typography.titleLarge,
                                color = Ice,
                            )
                            Text(
                                text = "Paste code + the red error text",
                                style = MaterialTheme.typography.bodySmall,
                                color = Muted,
                            )
                        }
                    },
                    navigationIcon = { BackButton(onClick = onBack) },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                    ),
                )
            },
        ) { padding ->
            LazyColumn(
                modifier = Modifier.padding(padding),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                item {
                    ExamplePicker(
                        selectedId = state.selectedExampleId,
                        onSelect = viewModel::selectExample,
                    )
                }
                item {
                    SectionLabel(
                        text = "1 · Python source",
                        trailing = {
                            Text(
                                text = "${state.code.lines().size} lines",
                                color = if (state.code.isBlank()) OutlineSlate else Mint,
                                style = MaterialTheme.typography.labelSmall,
                            )
                        },
                    )
                }
                item {
                    CodeInput(
                        value = state.code,
                        onValueChange = viewModel::setCode,
                        label = "Your .py file",
                        placeholder = "Paste the whole file here.\n\nTip: line numbers in the traceback refer to this file.",
                        accent = Mint,
                    )
                }
                item {
                    SectionLabel(
                        text = "2 · Traceback",
                        trailing = {
                            Text(
                                text = "${state.traceback.lines().size} lines",
                                color = if (state.traceback.isBlank()) OutlineSlate else Coral,
                                style = MaterialTheme.typography.labelSmall,
                            )
                        },
                    )
                }
                item {
                    CodeInput(
                        value = state.traceback,
                        onValueChange = viewModel::setTraceback,
                        label = "The red error message",
                        placeholder = "Traceback (most recent call last):\n  File \"main.py\", line 3\n    ...\nKeyError: 'score'",
                        accent = Coral,
                    )
                }
                state.errorMessage?.let { message ->
                    item { ErrorBanner(message) }
                }
                item {
                    AnalyzeButton(
                        isAnalyzing = state.isAnalyzing,
                        onClick = viewModel::analyze,
                    )
                }
                item {
                    PrivacyNote()
                }
            }
        }
    }
}

@Composable
private fun ExamplePicker(
    selectedId: String?,
    onSelect: (ErrorExample) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Need a starting point?",
                style = MaterialTheme.typography.titleMedium,
                color = Ice,
                modifier = Modifier.weight(1f),
            )
            if (selectedId != null) {
                InfoPill("EXAMPLE LOADED", Mint)
            }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(ErrorExamples.all, key = { it.id }) { example ->
                FilterChip(
                    selected = example.id == selectedId,
                    onClick = { onSelect(example) },
                    label = {
                        Text(
                            text = example.errorType.shortLabel,
                            style = MaterialTheme.typography.labelSmall,
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = CardSlate,
                        labelColor = Muted,
                        selectedContainerColor = example.errorType.accentColor.copy(alpha = 0.18f),
                        selectedLabelColor = example.errorType.accentColor,
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = example.id == selectedId,
                        borderColor = OutlineSlate,
                        selectedBorderColor = example.errorType.accentColor.copy(alpha = 0.45f),
                    ),
                )
            }
        }
        if (selectedId != null) {
            val example = ErrorExamples.byId(selectedId)
            if (example != null) {
                Text(
                    text = "${example.errorType.displayName} · ${example.title}",
                    color = Muted,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

@Composable
private fun CodeInput(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    accent: Color,
) {
    val clipboard = LocalClipboardManager.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            TextButton(
                onClick = {
                    clipboard.getText()?.text?.takeIf { it.isNotBlank() }?.let(onValueChange)
                },
            ) {
                Icon(
                    imageVector = Icons.Outlined.ContentPaste,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = accent,
                )
                Spacer(Modifier.width(6.dp))
                Text("Paste", color = accent)
            }
        }
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier
                .fillMaxWidth()
                .height(230.dp),
            textStyle = MaterialTheme.typography.bodySmall.copy(
                fontFamily = CodeFontFamily,
                fontSize = 13.sp,
                lineHeight = 20.sp,
            ),
            label = { Text(label) },
            placeholder = {
                Text(
                    text = placeholder,
                    color = OutlineSlate,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = CodeFontFamily),
                )
            },
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = accent.copy(alpha = 0.7f),
                unfocusedBorderColor = OutlineSlate,
                focusedContainerColor = DeepSlate,
                unfocusedContainerColor = DeepSlate,
                cursorColor = accent,
                focusedLabelColor = accent,
                unfocusedLabelColor = Muted,
                focusedTextColor = Ice,
                unfocusedTextColor = Ice,
            ),
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.None,
                keyboardType = KeyboardType.Text,
            ),
            supportingText = {
                Text(
                    text = "${value.length} / 100,000 characters",
                    color = if (value.length > 100_000) Coral else OutlineSlate,
                    style = MaterialTheme.typography.labelSmall,
                )
            },
            isError = value.length > 100_000,
        )
    }
}

@Composable
private fun AnalyzeButton(isAnalyzing: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = !isAnalyzing,
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = Mint,
            contentColor = Color(0xFF07121F),
            disabledContainerColor = Mint.copy(alpha = 0.45f),
        ),
    ) {
        if (isAnalyzing) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                strokeWidth = 2.dp,
                color = Color(0xFF07121F),
            )
            Spacer(Modifier.width(10.dp))
            Text("Reading your code…", fontWeight = FontWeight.Bold)
        } else {
            Icon(Icons.Outlined.Search, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text("Build my debugging story", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun ErrorBanner(message: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Coral.copy(alpha = 0.10f))
            .border(1.dp, Coral.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = message,
            color = Ice,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
private fun PrivacyNote() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(CardSlate.copy(alpha = 0.7f))
            .padding(14.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = Icons.Outlined.Lock,
            contentDescription = null,
            tint = Mint,
            modifier = Modifier.size(18.dp),
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "Private by default",
                color = Ice,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "Your code is parsed by the embedded Python analyzer and is never executed. " +
                    "It leaves the device only if you explicitly enable the optional AI assistant.",
                color = Muted,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}
