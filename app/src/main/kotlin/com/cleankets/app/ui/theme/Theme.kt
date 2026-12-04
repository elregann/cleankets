package com.cleankets.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/*
 * Violet, not eggplant: a soft lavender-violet key color with a pink lean.
 * Every "on" role is black on purpose, including muted and error text, so the
 * light theme stays readable without white-on-lavender contrast problems.
 */
private val Violet = Color(0xFFD6B4FC)
private val Ink = Color(0xFF000000)
private val VioletContainer = Color(0xFFEAD9FF)
private val VioletSecondary = Color(0xFFBE9BE8)
private val VioletSecondaryContainer = Color(0xFFF1E7FF)
private val VioletTertiary = Color(0xFFF3CBE6)
private val VioletTertiaryContainer = Color(0xFFFFE4F2)
private val Canvas = Color(0xFFFBFAFF)
private val SurfaceTint = Color(0xFFFFFFFF)
private val SurfaceVariant = Color(0xFFF1EBF8)
private val Outline = Color(0xFFC7B6D8)
private val ErrorContainer = Color(0xFFFFD9E2)

private val CleanketsColors = lightColorScheme(
    primary = Violet,
    onPrimary = Ink,
    primaryContainer = VioletContainer,
    onPrimaryContainer = Ink,
    secondary = VioletSecondary,
    onSecondary = Ink,
    secondaryContainer = VioletSecondaryContainer,
    onSecondaryContainer = Ink,
    tertiary = VioletTertiary,
    onTertiary = Ink,
    tertiaryContainer = VioletTertiaryContainer,
    onTertiaryContainer = Ink,
    background = Canvas,
    onBackground = Ink,
    surface = SurfaceTint,
    onSurface = Ink,
    surfaceVariant = SurfaceVariant,
    onSurfaceVariant = Ink,
    outline = Outline,
    error = Color(0xFFB3265A),
    onError = Ink,
    errorContainer = ErrorContainer,
    onErrorContainer = Ink,
)

@Composable
fun CleanketsTheme(content: @Composable () -> Unit) {
    // Light only, by product decision. System dark mode is intentionally ignored.
    MaterialTheme(colorScheme = CleanketsColors, content = content)
}
