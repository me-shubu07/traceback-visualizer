package com.tracebackvisualizer.presentation.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color

private val DarkColors = darkColorScheme(
    primary = Mint,
    onPrimary = Color(0xFF00382E),
    primaryContainer = MintDeep,
    onPrimaryContainer = Mint,
    secondary = Periwinkle,
    onSecondary = Midnight,
    tertiary = Amber,
    onTertiary = Midnight,
    background = Midnight,
    onBackground = Ice,
    surface = CardSlate,
    onSurface = Ice,
    surfaceVariant = ElevatedSlate,
    onSurfaceVariant = Muted,
    outline = OutlineSlate,
    error = Coral,
    onError = Midnight,
    errorContainer = Color(0xFF5A1E22),
    onErrorContainer = Color(0xFFFFD9D9),
)

private val LightColors = lightColorScheme(
    primary = Teal,
    onPrimary = PaperSurface,
    secondary = Color(0xFF4053C7),
    tertiary = Color(0xFF9A5B00),
    background = Paper,
    onBackground = Ink,
    surface = PaperSurface,
    onSurface = Ink,
    surfaceVariant = Color(0xFFEDF0F7),
    onSurfaceVariant = InkMuted,
    outline = Color(0xFFC9D0DE),
    error = Color(0xFFB3261E),
)

/**
 * Dark is the default because this is a developer tool, but the user can pick
 * System, Dark or Light in Settings. The custom palette travels through a
 * CompositionLocal so the hand-drawn surfaces switch with the Material theme.
 */
@Composable
fun TraceBackTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalAppPalette provides if (darkTheme) DarkPalette else LightPalette) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            typography = TraceBackTypography,
            content = content,
        )
    }
}
