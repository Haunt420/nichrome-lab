package com.haunt.nichrome.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.haunt.nichrome.physics.Level

val Ink = Color(0xFF050505)
val Glass = Color(0xFF140B0D)
val Edge = Color(0x33FF5A66)
val Crimson = Color(0xFFC8213A)
val Maroon = Color(0xFF4A0E18)
val Bright = Color(0xFFF4ECEC)
val Dim = Color(0xFF9C8B8E)

fun levelColor(level: Level): Color = when (level) {
    Level.SAFE -> Color(0xFF3DD68C)
    Level.CAUTION -> Color(0xFFFFC53D)
    Level.DANGER -> Color(0xFFFF6B2C)
    Level.CRITICAL -> Color(0xFFFF1F4B)
}

private val Scheme = darkColorScheme(
    primary = Crimson,
    onPrimary = Bright,
    background = Ink,
    onBackground = Bright,
    surface = Glass,
    onSurface = Bright,
    surfaceVariant = Maroon,
    onSurfaceVariant = Dim,
    surfaceContainerHigh = Glass
)

@Composable
fun NichromeTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Scheme, content = content)
}
