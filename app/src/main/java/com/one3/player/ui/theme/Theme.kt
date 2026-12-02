package com.one3.player.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val AmoledBlack = Color(0xFF000000)
val GlassSurface = Color(0x14FFFFFF)
val GlassSurfaceElevated = Color(0x1FFFFFFF)
val GlassBorder = Color(0x28FFFFFF)
val GlassBorderBright = Color(0x45FFFFFF)
val AccentCyan = Color(0xFF38BDF8)
val AccentGold = Color(0xFFFBBF24)
val AccentMint = Color(0xFF34D399)
val AccentCoral = Color(0xFFFB7185)
val TextPrimary = Color(0xFFFFFFFF)
val TextSecondary = Color(0xB3FFFFFF)
val TextMuted = Color(0x66FFFFFF)

private val One3DarkScheme = darkColorScheme(
    primary = AccentCyan,
    secondary = AccentMint,
    tertiary = AccentGold,
    background = AmoledBlack,
    surface = AmoledBlack,
    surfaceVariant = Color(0xFF0D1117),
    onPrimary = Color.Black,
    onSecondary = Color.Black,
    onBackground = TextPrimary,
    onSurface = TextPrimary,
    onSurfaceVariant = TextSecondary
)

@Composable
fun One3PlayerTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = One3DarkScheme,
        content = content
    )
}
