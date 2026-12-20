package com.tracebackvisualizer.presentation.settings

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.HistoryToggleOff
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.SettingsSuggest
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tracebackvisualizer.data.preferences.ThemeMode
import com.tracebackvisualizer.presentation.components.AppBackground
import com.tracebackvisualizer.presentation.components.AppBottomBar
import com.tracebackvisualizer.presentation.components.InfoPill
import com.tracebackvisualizer.presentation.components.SectionLabel
import com.tracebackvisualizer.presentation.components.SurfaceCard
import com.tracebackvisualizer.presentation.components.TopDestination
import com.tracebackvisualizer.presentation.components.Wordmark
import com.tracebackvisualizer.presentation.theme.DeepSlate
import com.tracebackvisualizer.presentation.theme.LocalAppPalette

private val Mint: Color
    @Composable get() = LocalAppPalette.current.mint

private val Coral: Color
    @Composable get() = LocalAppPalette.current.coral

private val Periwinkle: Color
    @Composable get() = LocalAppPalette.current.periwinkle

@Composable
fun SettingsScreen(
    onNavigate: (TopDestination) -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val palette = LocalAppPalette.current
    val settings = state.settings

    AppBackground {
        Scaffold(
            containerColor = Color.Transparent,
            bottomBar = { AppBottomBar(current = TopDestination.SETTINGS, onNavigate = onNavigate) },
        ) { padding ->
            LazyColumn(
                modifier = Modifier.padding(padding),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Wordmark(modifier = Modifier.weight(1f), compact = true)
                    }
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Settings",
                            style = MaterialTheme.typography.headlineMedium,
                            color = palette.text,
                        )
                        Text(
                            text = "Appearance, saved history and the optional AI assistant.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.muted,
                        )
                    }
                }

                item { SectionLabel(text = "Appearance") }
                item {
                    SurfaceCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                SettingIcon(Icons.Outlined.Palette, Mint)
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Theme",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = palette.text,
                                    )
                                    Text(
                                        text = "Follow the system or force dark or light.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.muted,
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ThemeMode.entries.forEach { mode ->
                                    FilterChip(
                                        selected = settings.themeMode == mode,
                                        onClick = { viewModel.setTheme(mode) },
                                        label = {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    imageVector = when (mode) {
                                                        ThemeMode.SYSTEM -> Icons.Outlined.SettingsSuggest
                                                        ThemeMode.DARK -> Icons.Outlined.DarkMode
                                                        ThemeMode.LIGHT -> Icons.Outlined.LightMode
                                                    },
                                                    contentDescription = null,
                                                    modifier = Modifier.size(15.dp),
                                                )
                                                Spacer(Modifier.width(6.dp))
                                                Text(mode.label())
                                            }
                                        },
                                        modifier = Modifier.weight(1f),
                                        colors = FilterChipDefaults.filterChipColors(
                                            containerColor = palette.elevated,
                                            labelColor = palette.muted,
                                            selectedContainerColor = Mint.copy(alpha = 0.18f),
                                            selectedLabelColor = Mint,
                                            selectedLeadingIconColor = Mint,
                                        ),
                                    )
                                }
                            }
                        }
                    }
                }

                item { SectionLabel(text = "History") }
                item {
                    SurfaceCard(modifier = Modifier.fillMaxWidth()) {
                        SettingSwitchRow(
                            icon = Icons.Outlined.HistoryToggleOff,
                            title = "Save analyses",
                            body = "Store each code paste and its story in a local database. " +
                                "Turn this off to keep nothing after you leave the app.",
                            checked = settings.saveHistory,
                            onCheckedChange = viewModel::setSaveHistory,
                        )
                    }
                }

                item { SectionLabel(text = "AI assistant") }
                item {
                    SurfaceCard(modifier = Modifier.fillMaxWidth()) {
                        Column {
                            SettingSwitchRow(
                                icon = Icons.Outlined.AutoAwesome,
                                title = "Enable AI-assisted explanations",
                                body = "Off by default. When enabled, your code and traceback are sent " +
                                    "to the provider you configure, using your own API key.",
                                checked = settings.llmEnabled,
                                onCheckedChange = viewModel::setAiEnabled,
                                accent = Periwinkle,
                            )
                            if (settings.llmEnabled) {
                                Column(
                                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    AiField(
                                        value = state.apiKeyDraft,
                                        onValueChange = viewModel::setApiKey,
                                        label = "API key",
                                        placeholder = "sk-…",
                                        secret = true,
                                        accent = Periwinkle,
                                    )
                                    AiField(
                                        value = state.baseUrlDraft,
                                        onValueChange = viewModel::setBaseUrl,
                                        label = "Base URL",
                                        placeholder = "https://api.openai.com/v1/",
                                        accent = Periwinkle,
                                        keyboardType = KeyboardType.Uri,
                                    )
                                    AiField(
                                        value = state.modelDraft,
                                        onValueChange = viewModel::setModel,
                                        label = "Model",
                                        placeholder = "gpt-4o-mini",
                                        accent = Periwinkle,
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Button(
                                            onClick = viewModel::saveAiSettings,
                                            enabled = state.hasLocalEdits,
                                            modifier = Modifier.height(46.dp),
                                            shape = RoundedCornerShape(13.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = Periwinkle,
                                                contentColor = Color(0xFF0B1020),
                                                disabledContainerColor = Periwinkle.copy(alpha = 0.35f),
                                                disabledContentColor = Color(0xFF0B1020).copy(alpha = 0.6f),
                                            ),
                                        ) {
                                            Text(
                                                text = if (state.hasLocalEdits) "Save AI settings" else "Saved",
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                        }
                                        if (state.hasLocalEdits) {
                                            InfoPill("UNSAVED", Color(0xFFFFB86B))
                                        }
                                    }
                                    state.statusMessage?.let { message ->
                                        Text(
                                            text = message,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (state.isError) Coral else Mint,
                                        )
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(DeepSlate)
                                            .padding(10.dp),
                                        verticalAlignment = Alignment.Top,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Lock,
                                            contentDescription = null,
                                            tint = Mint,
                                            modifier = Modifier.size(15.dp),
                                        )
                                        Spacer(Modifier.width(7.dp))
                                        Text(
                                            text = "The key is stored only in this app's private settings. " +
                                                "It is sent to your chosen provider with each request and is " +
                                                "never logged. AI results are marked AI-assisted, never verified.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.muted,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                item { SectionLabel(text = "About") }
                item {
                    SurfaceCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            AboutRow("Version", appVersion())
                            AboutRow("Analysis engine", "Python 3.10 · static AST only")
                            AboutRow("Error families", "10 + explicit UNKNOWN")
                            AboutRow("AI", "Optional · user key · never verified")
                            Text(
                                text = "TraceBack never runs your code. The traceback and source are " +
                                    "parsed on device; unknown values are labelled, not guessed.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.muted,
                                modifier = Modifier.padding(top = 4.dp),
                            )
                        }
                    }
                }

                item {
                    Text(
                        text = "Evaluation: 50/50 error classification · 50/50 failing-line " +
                            "accuracy · 45/50 safe fix coverage on the bundled fixture.",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.muted,
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingIcon(icon: ImageVector, color: Color) {
    androidx.compose.foundation.layout.Box(
        modifier = Modifier
            .size(38.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(color.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun SettingSwitchRow(
    icon: ImageVector,
    title: String,
    body: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    accent: Color = Mint,
) {
    val palette = LocalAppPalette.current
    Row(
        modifier = Modifier.padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SettingIcon(icon, accent)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = palette.text,
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = palette.muted,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.semantics { contentDescription = title },
        )
    }
}

@Composable
private fun AiField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    accent: Color,
    secret: Boolean = false,
    keyboardType: KeyboardType = KeyboardType.Text,
) {
    val palette = LocalAppPalette.current
    var revealed by remember { mutableStateOf(false) }
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(label) },
        placeholder = { Text(placeholder, color = palette.outline) },
        singleLine = true,
        shape = RoundedCornerShape(13.dp),
        visualTransformation = if (secret && !revealed) {
            PasswordVisualTransformation()
        } else {
            VisualTransformation.None
        },
        trailingIcon = if (secret) {
            {
                IconButton(onClick = { revealed = !revealed }) {
                    Icon(
                        imageVector = if (revealed) {
                            Icons.Outlined.VisibilityOff
                        } else {
                            Icons.Outlined.Visibility
                        },
                        contentDescription = if (revealed) "Hide API key" else "Show API key",
                        tint = palette.muted,
                    )
                }
            }
        } else {
            null
        },
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = accent.copy(alpha = 0.75f),
            unfocusedBorderColor = palette.outline,
            focusedContainerColor = palette.elevated,
            unfocusedContainerColor = palette.elevated,
            focusedTextColor = palette.text,
            unfocusedTextColor = palette.text,
            cursorColor = accent,
            focusedLabelColor = accent,
            unfocusedLabelColor = palette.muted,
        ),
    )
}

@Composable
private fun AboutRow(label: String, value: String) {
    val palette = LocalAppPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = palette.muted,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = palette.text,
        )
    }
}

@Composable
private fun appVersion(): String {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull() ?: "1.0"
    }
}

private fun ThemeMode.label(): String = when (this) {
    ThemeMode.SYSTEM -> "System"
    ThemeMode.DARK -> "Dark"
    ThemeMode.LIGHT -> "Light"
}
