package com.haunt.nichrome.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haunt.nichrome.R
import com.haunt.nichrome.physics.Level

// Copper and Pine. Same colours as the Subframe pages.
val Pine = Color(0xFF10231D)
val Needle = Color(0xFF1A332A)
val Bough = Color(0xFF365247)
val Cream = Color(0xFFF4EBDD)
val Sage = Color(0xFFB4C4B8)
val Copper = Color(0xFFE08F5A)
val Safe = Color(0xFF8FD3A0)
val Amber = Color(0xFFF2C14E)
val Ember = Color(0xFFFF7A66)

val Corner = RoundedCornerShape(6.dp)
val SmallCorner = RoundedCornerShape(4.dp)

/** Safety colours. Always shown with an icon and the word, never on their own. */
fun levelColor(level: Level): Color = when (level) {
    Level.SAFE -> Safe
    Level.CAUTION -> Amber
    Level.DANGER -> Ember
    Level.CRITICAL -> Ember
}

private val Barlow = FontFamily(
    Font(R.font.barlow_semibold, FontWeight.SemiBold),
    Font(R.font.barlow_bold, FontWeight.Bold)
)

private val Plex = FontFamily(
    Font(R.font.plex_sans_regular, FontWeight.Normal),
    Font(R.font.plex_sans_medium, FontWeight.Medium)
)

private fun style(family: FontFamily, size: Int, line: Int, weight: FontWeight) = TextStyle(
    fontFamily = family,
    fontSize = size.sp,
    lineHeight = line.sp,
    fontWeight = weight,
    // Tabular figures, so numbers don't shuffle sideways while scrubbing.
    fontFeatureSettings = if (family == Barlow) "tnum" else null,
    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)
)

/** Barlow for numbers and headings, Plex Sans for words. Nothing below 12 sp. */
object Type {
    val temp = style(Barlow, 80, 72, FontWeight.SemiBold)
    val big = style(Barlow, 26, 30, FontWeight.SemiBold)
    val rating = style(Barlow, 24, 28, FontWeight.SemiBold)
    val value = style(Barlow, 22, 26, FontWeight.SemiBold)
    val title = style(Barlow, 18, 24, FontWeight.SemiBold)
    val label = style(Plex, 15, 20, FontWeight.Medium)
    val action = style(Plex, 14, 20, FontWeight.Medium)
    val body = style(Plex, 14, 20, FontWeight.Normal)
    val small = style(Plex, 12, 16, FontWeight.Normal)
}

private val Scheme = darkColorScheme(
    primary = Copper,
    onPrimary = Pine,
    background = Pine,
    onBackground = Cream,
    surface = Needle,
    onSurface = Cream,
    surfaceVariant = Needle,
    onSurfaceVariant = Sage,
    outline = Bough
)

@Composable
fun NichromeTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Scheme) {
        CompositionLocalProvider(LocalContentColor provides Cream, content = content)
    }
}
