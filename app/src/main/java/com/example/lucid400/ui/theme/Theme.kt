package com.example.lucid400.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LucidColors = darkColorScheme(
    primary = Amber,
    onPrimary = Ink,
    primaryContainer = AmberDeep,
    onPrimaryContainer = Paper,
    secondary = PaperDim,
    onSecondary = Ink,
    tertiary = Moss,
    onTertiary = Ink,
    background = Ink,
    onBackground = Paper,
    surface = InkRaised,
    onSurface = Paper,
    surfaceVariant = InkSoft,
    onSurfaceVariant = PaperDim,
    outline = InkLine,
    outlineVariant = Color(0xFF3A342D),
    error = ErrorRed,
    onError = Ink,
    scrim = Color(0xB3000000),
)

@Composable
fun Lucid400Theme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LucidColors,
        typography = Typography,
        content = content,
    )
}
