package com.amarhisab.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Amar Hisab design colours (see AMAR-HISAB-UI-DESIGN-SPEC.md).
 * Deep green primary (#065F3A family), light green cards, light background,
 * rounded corners everywhere.
 */
object AmarHisabColors {
    val Green900 = Color(0xFF04402A)
    val Green800 = Color(0xFF065F3A)
    val Green700 = Color(0xFF087A45)
    val Green600 = Color(0xFF0E9F5A)
    val Green100 = Color(0xFFD9F2E3)
    val Green50 = Color(0xFFEAF7EF)
    val PageBackground = Color(0xFFF4F8F5)
    val Ink = Color(0xFF17231B)
    val MutedInk = Color(0xFF5A6B60)
    val Red = Color(0xFFD32F2F)
    val RedContainer = Color(0xFFFDECEA)
    val Amber = Color(0xFFB26A00)
    val AmberContainer = Color(0xFFFFF3E0)
    val Teal = Color(0xFF00796B)
    val TealContainer = Color(0xFFE0F2F1)
}

private val LightColorScheme = lightColorScheme(
    primary = AmarHisabColors.Green800,
    onPrimary = Color.White,
    primaryContainer = AmarHisabColors.Green100,
    onPrimaryContainer = AmarHisabColors.Green900,
    secondary = AmarHisabColors.Green700,
    onSecondary = Color.White,
    secondaryContainer = AmarHisabColors.Green50,
    onSecondaryContainer = AmarHisabColors.Green900,
    tertiary = AmarHisabColors.Teal,
    onTertiary = Color.White,
    tertiaryContainer = AmarHisabColors.TealContainer,
    onTertiaryContainer = Color(0xFF004D40),
    background = AmarHisabColors.PageBackground,
    onBackground = AmarHisabColors.Ink,
    surface = Color.White,
    onSurface = AmarHisabColors.Ink,
    surfaceVariant = AmarHisabColors.Green50,
    onSurfaceVariant = AmarHisabColors.MutedInk,
    outline = Color(0xFF8AA294),
    outlineVariant = Color(0xFFD5E4DA),
    error = Color(0xFFBA1A1A),
    onError = Color.White,
    errorContainer = AmarHisabColors.RedContainer,
    onErrorContainer = Color(0xFF7A0C0C)
)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF6FD598),
    onPrimary = Color(0xFF00391F),
    primaryContainer = Color(0xFF065F3A),
    onPrimaryContainer = Color(0xFFD9F2E3),
    secondary = Color(0xFF8FD6AC),
    onSecondary = Color(0xFF063D20),
    secondaryContainer = Color(0xFF14452B),
    onSecondaryContainer = Color(0xFFD9F2E3),
    tertiary = Color(0xFF80CBC4),
    onTertiary = Color(0xFF00332E),
    tertiaryContainer = Color(0xFF004D40),
    onTertiaryContainer = Color(0xFFE0F2F1),
    background = Color(0xFF0E1511),
    onBackground = Color(0xFFE3EDE6),
    surface = Color(0xFF16211A),
    onSurface = Color(0xFFE3EDE6),
    surfaceVariant = Color(0xFF1E2E24),
    onSurfaceVariant = Color(0xFFA9BDB0),
    outline = Color(0xFF6E8577),
    outlineVariant = Color(0xFF2C3E33),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF5A1414),
    onErrorContainer = Color(0xFFFFDAD6)
)

private val AmarHisabShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

/**
 * App theme. Follows the system dark-mode setting so dark mode keeps working;
 * screens should read colours from [MaterialTheme.colorScheme] instead of
 * hard-coding white/black, so both modes stay readable.
 */
@Composable
fun AmarHisabTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
        shapes = AmarHisabShapes,
        content = content
    )
}
