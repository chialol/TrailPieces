package com.trailpieces.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DeepPine = Color(0xFF101C18)
private val Forest = Color(0xFF293D32)
private val Lichen = Color(0xFFA7BA96)
private val Sunlight = Color(0xFFE9C38A)
private val Parchment = Color(0xFFF0EBE0)
private val Mist = Color(0xFFD4CFC3)

private val ForestColorScheme = darkColorScheme(
    primary = Lichen,
    onPrimary = DeepPine,
    primaryContainer = Forest,
    onPrimaryContainer = Parchment,
    secondary = Sunlight,
    onSecondary = DeepPine,
    secondaryContainer = Forest,
    onSecondaryContainer = Sunlight,
    background = DeepPine,
    onBackground = Parchment,
    surface = Forest,
    onSurface = Parchment,
    surfaceVariant = Forest,
    onSurfaceVariant = Mist,
    outline = Color(0xFF3E5348),
    outlineVariant = Color(0xFF31463C),
)

@Composable
fun TrailPiecesTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = ForestColorScheme,
        typography = Typography,
        content = content,
    )
}
