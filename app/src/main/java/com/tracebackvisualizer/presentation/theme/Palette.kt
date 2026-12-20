package com.tracebackvisualizer.presentation.theme

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Semantic colours for the bespoke surfaces in the app. Material 3 supplies
 * the component palette, but the terminal cards, code panels and gradients are
 * drawn by hand, so they need their own light/dark values.
 */
data class AppPalette(
    val background: Color,
    val backgroundMid: Color,
    val surface: Color,
    val card: Color,
    val elevated: Color,
    val outline: Color,
    val text: Color,
    val softText: Color,
    val muted: Color,
    val codeBackground: Color,
    val heroGradient: List<Color>,
    val syntaxKeyword: Color,
    val syntaxBuiltin: Color,
    val syntaxString: Color,
    val syntaxNumber: Color,
    val mint: Color,
    val periwinkle: Color,
    val amber: Color,
    val coral: Color,
    val isDark: Boolean,
)

val DarkPalette = AppPalette(
    background = Midnight,
    backgroundMid = Color(0xFF0E1730),
    surface = DeepSlate,
    card = CardSlate,
    elevated = ElevatedSlate,
    outline = OutlineSlate,
    text = Ice,
    softText = Color(0xFFD5DEEE),
    muted = Muted,
    codeBackground = Color(0xFF0D1529),
    heroGradient = listOf(MintDeep, Color(0xFF193258), Color(0xFF241C45)),
    syntaxKeyword = Coral,
    syntaxBuiltin = Mint,
    syntaxString = Amber,
    syntaxNumber = Periwinkle,
    mint = Mint,
    periwinkle = Periwinkle,
    amber = Amber,
    coral = Coral,
    isDark = true,
)

val LightPalette = AppPalette(
    background = Paper,
    backgroundMid = Color(0xFFEDF1F9),
    surface = PaperSurface,
    card = PaperSurface,
    elevated = Color(0xFFF1F4FB),
    outline = Color(0xFFD2DAE8),
    text = Ink,
    softText = Color(0xFF2C3850),
    muted = InkMuted,
    codeBackground = Color(0xFFF1F4FB),
    heroGradient = listOf(Color(0xFFD6F5EB), Color(0xFFE3E9FF), Color(0xFFF7E9FF)),
    syntaxKeyword = Color(0xFFB3261E),
    syntaxBuiltin = Color(0xFF00695C),
    syntaxString = Color(0xFF8A4B00),
    syntaxNumber = Color(0xFF3B4CC0),
    mint = Teal,
    periwinkle = Color(0xFF3B4CC0),
    amber = Color(0xFF8A4B00),
    coral = Color(0xFFB3261E),
    isDark = false,
)

val LocalAppPalette = staticCompositionLocalOf { DarkPalette }
