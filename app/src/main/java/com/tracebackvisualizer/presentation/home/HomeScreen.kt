package com.tracebackvisualizer.presentation.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tracebackvisualizer.data.repository.HistoryEntry
import com.tracebackvisualizer.presentation.components.AppBackground
import com.tracebackvisualizer.presentation.components.AppBottomBar
import com.tracebackvisualizer.presentation.components.InfoPill
import com.tracebackvisualizer.presentation.components.SectionLabel
import com.tracebackvisualizer.presentation.components.SettingsButton
import com.tracebackvisualizer.presentation.components.SurfaceCard
import com.tracebackvisualizer.presentation.components.TopDestination
import com.tracebackvisualizer.presentation.components.Wordmark
import com.tracebackvisualizer.presentation.components.accentColor
import com.tracebackvisualizer.presentation.components.coachLine
import com.tracebackvisualizer.presentation.components.displayName
import com.tracebackvisualizer.presentation.components.formatTimestamp
import com.tracebackvisualizer.presentation.components.shortLabel
import com.tracebackvisualizer.presentation.input.ErrorExamples
import com.tracebackvisualizer.presentation.theme.LocalAppPalette

private val Mint: Color
    @Composable get() = LocalAppPalette.current.mint

private val Periwinkle: Color
    @Composable get() = LocalAppPalette.current.periwinkle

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
fun HomeScreen(
    onNewAnalysis: () -> Unit,
    onOpenExample: (String) -> Unit,
    onOpenAnalysis: (Long) -> Unit,
    onOpenHistory: () -> Unit,
    onOpenSettings: () -> Unit,
    onNavigate: (TopDestination) -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val recent by viewModel.recent.collectAsStateWithLifecycle()

    AppBackground {
        Scaffold(
            containerColor = Color.Transparent,
            bottomBar = { AppBottomBar(current = TopDestination.HOME, onNavigate = onNavigate) },
        ) { padding ->
            LazyColumn(
                modifier = Modifier.padding(padding),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(22.dp),
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Wordmark(modifier = Modifier.weight(1f), compact = true)
                        SettingsButton(onClick = onOpenSettings)
                    }
                }
                item { HeroCard(onNewAnalysis) }
                item {
                    SectionLabel(
                        text = "Try a real example",
                        trailing = {
                            Text(
                                text = "${ErrorExamples.all.size} errors",
                                color = Mint,
                                style = MaterialTheme.typography.labelSmall,
                            )
                        },
                    )
                }
                item {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(end = 4.dp),
                    ) {
                        items(ErrorExamples.all, key = { it.id }) { example ->
                            ExampleCard(
                                title = example.errorType.displayName,
                                subtitle = example.errorType.coachLine,
                                accent = example.errorType.accentColor,
                                onClick = { onOpenExample(example.id) },
                            )
                        }
                    }
                }
                item {
                    SectionLabel(
                        text = "Recent analyses",
                        trailing = {
                            if (recent.isNotEmpty()) {
                                Row(
                                    modifier = Modifier.clickable(onClick = onOpenHistory),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "View all",
                                        color = Mint,
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                    Icon(
                                        Icons.AutoMirrored.Outlined.ArrowForward,
                                        contentDescription = "View all history",
                                        tint = Mint,
                                        modifier = Modifier.size(14.dp),
                                    )
                                }
                            }
                        },
                    )
                }
                if (recent.isEmpty()) {
                    item { EmptyHistoryCard(onNewAnalysis) }
                } else {
                    items(recent, key = { it.id }) { entry ->
                        RecentCard(entry = entry, onClick = { onOpenAnalysis(entry.id) })
                    }
                }
                item { TrustRow() }
            }
        }
    }
}

@Composable
private fun HeroCard(onNewAnalysis: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(
                Brush.linearGradient(
                    colors = LocalAppPalette.current.heroGradient,
                ),
            )
            .border(1.dp, Mint.copy(alpha = 0.18f), RoundedCornerShape(28.dp)),
    ) {
        Column(
            modifier = Modifier.padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                InfoPill("10 ERROR TYPES", Mint)
                InfoPill("ON DEVICE", Periwinkle)
            }
            Text(
                text = "Red text in.\nClear story out.",
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.Black,
                ),
                color = Ice,
            )
            Text(
                text = "Paste your code and the traceback. TraceBack finds the failing line, " +
                    "explains the error and shows what Python knew at that moment.",
                style = MaterialTheme.typography.bodyMedium,
                color = BodyText,
            )
            Button(
                onClick = onNewAnalysis,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(15.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Mint,
                    contentColor = Color(0xFF07121F),
                ),
            ) {
                Icon(Icons.Outlined.Search, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Analyze a traceback", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun ExampleCard(
    title: String,
    subtitle: String,
    accent: Color,
    onClick: () -> Unit,
) {
    SurfaceCard(
        modifier = Modifier
            .width(228.dp)
            .clickable(onClick = onClick),
        color = CardSlate,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Bolt,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(19.dp),
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = Ice,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = Muted,
                minLines = 2,
            )
        }
    }
}

@Composable
private fun RecentCard(entry: HistoryEntry, onClick: () -> Unit) {
    val result = entry.result
    SurfaceCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(result.errorType.accentColor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = result.errorType.shortLabel.take(1),
                    color = result.errorType.accentColor,
                    fontWeight = FontWeight.Bold,
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = result.errorType.displayName,
                    color = Ice,
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = result.errorMessage.ifBlank { result.exceptionName },
                    color = Muted,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                )
                Text(
                    text = formatTimestamp(entry.createdAt),
                    color = OutlineSlate,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
            InfoPill(
                text = if (result.source.name == "LLM") "AI" else "RULES",
                color = if (result.source.name == "LLM") Periwinkle else Mint,
            )
        }
    }
}

@Composable
private fun EmptyHistoryCard(onNewAnalysis: () -> Unit) {
    SurfaceCard(
        modifier = Modifier.fillMaxWidth(),
        color = ElevatedSlate.copy(alpha = 0.55f),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.History,
                contentDescription = null,
                tint = Periwinkle,
                modifier = Modifier.size(26.dp),
            )
            Text(
                text = "Your debugging story starts here",
                color = Ice,
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = "Saved analyses will appear here so you can revisit a fix later.",
                color = Muted,
                style = MaterialTheme.typography.bodySmall,
            )
            androidx.compose.material3.TextButton(
                onClick = onNewAnalysis,
                contentPadding = PaddingValues(0.dp),
            ) {
                Text("Run your first analysis", color = Mint)
            }
        }
    }
}

@Composable
private fun TrustRow() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(DeepSlate.copy(alpha = 0.7f))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = Icons.Outlined.Lock,
            contentDescription = null,
            tint = Mint,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = "Static analysis only · code is parsed, never executed",
            color = Muted,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}
