package com.tiltfold.privacy.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val TiltFoldColorScheme = darkColorScheme(
    primary = Mint,
    onPrimary = Color(0xFF002019),
    primaryContainer = MintDeep,
    onPrimaryContainer = Color(0xFFB8FFE9),
    secondary = Ice,
    onSecondary = Color(0xFF00243F),
    secondaryContainer = Color(0xFF153247),
    onSecondaryContainer = Color(0xFFD4E9FF),
    tertiary = Amber,
    onTertiary = Color(0xFF261A00),
    background = Ink,
    onBackground = Mist,
    surface = InkRaised,
    onSurface = Mist,
    surfaceVariant = InkCard,
    onSurfaceVariant = MistDim,
    outline = InkBorder,
    outlineVariant = Color(0xFF1A252E),
    error = Coral,
    onError = Color(0xFF2B0000),
)

@Composable
fun TiltFoldTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = TiltFoldColorScheme,
        typography = TiltFoldTypography,
        content = content,
    )
}
