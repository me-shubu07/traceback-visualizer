package com.tracebackvisualizer.presentation.history

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tracebackvisualizer.data.repository.HistoryEntry
import com.tracebackvisualizer.presentation.components.AppBackground
import com.tracebackvisualizer.presentation.components.AppBottomBar
import com.tracebackvisualizer.presentation.components.EmptyState
import com.tracebackvisualizer.presentation.components.InfoPill
import com.tracebackvisualizer.presentation.components.SectionLabel
import com.tracebackvisualizer.presentation.components.SurfaceCard
import com.tracebackvisualizer.presentation.components.TopDestination
import com.tracebackvisualizer.presentation.components.Wordmark
import com.tracebackvisualizer.presentation.components.accentColor
import com.tracebackvisualizer.presentation.components.displayName
import com.tracebackvisualizer.presentation.components.formatTimestamp
import com.tracebackvisualizer.presentation.components.shortLabel
import com.tracebackvisualizer.presentation.theme.LocalAppPalette

private val Mint: Color
    @Composable get() = LocalAppPalette.current.mint

private val Coral: Color
    @Composable get() = LocalAppPalette.current.coral

private val Periwinkle: Color
    @Composable get() = LocalAppPalette.current.periwinkle

@Composable
fun HistoryScreen(
    onOpenAnalysis: (Long) -> Unit,
    onNavigate: (TopDestination) -> Unit,
    viewModel: HistoryViewModel = hiltViewModel(),
) {
    val entries by viewModel.entries.collectAsStateWithLifecycle()
    val palette = LocalAppPalette.current
    var confirmClear by remember { mutableStateOf(false) }

    AppBackground {
        Scaffold(
            containerColor = Color.Transparent,
            bottomBar = { AppBottomBar(current = TopDestination.HISTORY, onNavigate = onNavigate) },
        ) { padding ->
            LazyColumn(
                modifier = Modifier.padding(padding),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Wordmark(modifier = Modifier.weight(1f), compact = true)
                        if (entries.isNotEmpty()) {
                            TextButton(onClick = { confirmClear = true }) {
                                Text("Clear all", color = Coral)
                            }
                        }
                    }
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "History",
                            style = MaterialTheme.typography.headlineMedium,
                            color = palette.text,
                        )
                        Text(
                            text = if (entries.isEmpty()) {
                                "Saved analyses will appear here."
                            } else {
                                "${entries.size} saved analysis" + if (entries.size == 1) "" else "es"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.muted,
                        )
                    }
                }

                if (entries.isEmpty()) {
                    item {
                        SurfaceCard(modifier = Modifier.fillMaxWidth()) {
                            EmptyState(
                                title = "Nothing saved yet",
                                message = "Run an analysis with history enabled and it will be kept here.",
                                action = {
                                    Icon(
                                        imageVector = Icons.Outlined.History,
                                        contentDescription = null,
                                        tint = Periwinkle,
                                        modifier = Modifier.size(28.dp),
                                    )
                                },
                            )
                        }
                    }
                    item {
                        SectionLabel(text = "Privacy")
                        Text(
                            text = "History stays in a local Room database on this device. " +
                                "Clearing it removes every saved code paste and story.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.muted,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                } else {
                    items(entries, key = { it.id }) { entry ->
                        HistoryCard(
                            entry = entry,
                            onOpen = { onOpenAnalysis(entry.id) },
                            onDelete = { viewModel.delete(entry.id) },
                        )
                    }
                }
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Clear all history?") },
            text = {
                Text(
                    "This permanently deletes ${entries.size} saved analys" +
                        if (entries.size == 1) "is." else "es.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.clearAll()
                        confirmClear = false
                    },
                ) {
                    Text("Delete everything", color = Coral)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun HistoryCard(
    entry: HistoryEntry,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
) {
    val result = entry.result
    val palette = LocalAppPalette.current

    SurfaceCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBadge(label = result.errorType.shortLabel.take(1), color = result.errorType.accentColor)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = result.errorType.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.text,
                    )
                    Text(
                        text = formatTimestamp(entry.createdAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.muted,
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = "Delete this ${result.errorType.displayName} analysis",
                        tint = palette.muted,
                    )
                }
            }
            Text(
                text = result.errorMessage.ifBlank { result.exceptionName },
                style = MaterialTheme.typography.bodyMedium,
                color = palette.softText,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            result.failingLine?.let { line ->
                Text(
                    text = "line $line · ${result.failingLineText?.trim().orEmpty()}",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                InfoPill(
                    text = if (result.source.name == "LLM") "AI ASSISTED" else "ON-DEVICE RULES",
                    color = if (result.source.name == "LLM") Periwinkle else Mint,
                )
                InfoPill(
                    text = result.confidence.name,
                    color = when (result.confidence) {
                        com.tracebackvisualizer.domain.model.Confidence.HIGH -> Mint
                        com.tracebackvisualizer.domain.model.Confidence.MEDIUM -> {
                            LocalAppPalette.current.amber
                        }
                        com.tracebackvisualizer.domain.model.Confidence.LOW -> Coral
                    },
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = "Open story →",
                    style = MaterialTheme.typography.labelSmall,
                    color = Mint,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
private fun IconBadge(label: String, color: Color) {
    androidx.compose.foundation.layout.Box(
        modifier = Modifier
            .size(42.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(color.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = color,
            fontWeight = FontWeight.Bold,
        )
    }
}
