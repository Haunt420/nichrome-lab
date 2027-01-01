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
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.haunt.nichrome.R
import com.haunt.nichrome.physics.Level

// Colour tokens, same names as the Subframe theme.
val Ink = Color(0xFF05070D)
val Deck = Color(0xFF0B1122)
val Raised = Color(0xFF131C36)
val Edge = Color(0xFF25365F)
val Arc = Color(0xFF3DD6FF)
val Surge = Color(0xFF2563FF)
val Corona = Color(0xFFA77BFF)
val Volt = Color(0xFFFFD60A)
val Bright = Color(0xFFEAF4FF)
val Dim = Color(0xFF93A5C9)
val Safe = Color(0xFF3DF0A0)
val Hot = Color(0xFFFF7A1A)
val Crit = Color(0xFFFF2E63)

val Sharp = RoundedCornerShape(3.dp)

fun levelColor(level: Level): Color = when (level) {
    Level.SAFE -> Safe
    Level.CAUTION -> Volt
    Level.DANGER -> Hot
    Level.CRITICAL -> Crit
}

private val Chakra = FontFamily(
    Font(R.font.chakra_petch_medium, FontWeight.Medium),
    Font(R.font.chakra_petch_semibold, FontWeight.SemiBold),
    Font(R.font.chakra_petch_bold, FontWeight.Bold)
)

private val Saira = FontFamily(
    Font(R.font.saira_condensed_extrabold, FontWeight.ExtraBold),
    Font(R.font.saira_condensed_black, FontWeight.Black)
)

private fun style(
    family: FontFamily,
    size: Int,
    line: Int,
    weight: FontWeight,
    spacing: Double = 0.0,
    italic: Boolean = false
) = TextStyle(
    fontFamily = family,
    fontSize = size.sp,
    lineHeight = line.sp,
    fontWeight = weight,
    letterSpacing = spacing.em,
    // Saira Condensed has no italic face, so Android slants it.
    fontStyle = if (italic) FontStyle.Italic else FontStyle.Normal,
    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)
)

object Type {
    val mark = style(Saira, 22, 24, FontWeight.Black, 0.02, italic = true)
    val temp = style(Saira, 76, 76, FontWeight.Black, -0.01, italic = true)
    val section = style(Saira, 18, 22, FontWeight.ExtraBold, 0.04, italic = true)
    val readout = style(Chakra, 20, 24, FontWeight.Bold)
    val body = style(Chakra, 14, 18, FontWeight.Medium)
    val small = style(Chakra, 12, 16, FontWeight.Medium, 0.01)
}

private val Scheme = darkColorScheme(
    primary = Surge,
    onPrimary = Bright,
    background = Ink,
    onBackground = Bright,
    surface = Deck,
    onSurface = Bright,
    surfaceVariant = Raised,
    onSurfaceVariant = Dim,
    outline = Edge
)

@Composable
fun NichromeTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Scheme) {
        CompositionLocalProvider(LocalContentColor provides Bright, content = content)
    }
}
