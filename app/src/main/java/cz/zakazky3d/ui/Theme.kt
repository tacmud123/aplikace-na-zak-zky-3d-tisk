package cz.zakazky3d.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cz.zakazky3d.R
import cz.zakazky3d.ThemeMode

val BambuGreen = Color(0xFF00AE42)

private val Dark = darkColorScheme(
    primary = BambuGreen, onPrimary = Color(0xFF03170A),
    primaryContainer = Color(0xFF123D22), onPrimaryContainer = Color(0xFF7BE3A0),
    secondary = Color(0xFF9FB3A6), onSecondary = Color(0xFF17191A),
    secondaryContainer = Color(0xFF123D22), onSecondaryContainer = Color(0xFF7BE3A0),
    tertiary = Color(0xFFF5A742), onTertiary = Color(0xFF2B1700),
    background = Color(0xFF17191A), onBackground = Color(0xFFF1F3F2),
    surface = Color(0xFF17191A), onSurface = Color(0xFFF1F3F2),
    surfaceVariant = Color(0xFF34383A), onSurfaceVariant = Color(0xFFA7ADAA),
    surfaceContainerLowest = Color(0xFF111314), surfaceContainerLow = Color(0xFF1E2122),
    surfaceContainer = Color(0xFF232627), surfaceContainerHigh = Color(0xFF2B2F30),
    surfaceContainerHighest = Color(0xFF34383A),
    outline = Color(0xFF6A716D), outlineVariant = Color(0xFF3A3F41),
    error = Color(0xFFFF7A70), onError = Color(0xFF3A0500),
    surfaceTint = Color.Transparent,
)

private val Light = lightColorScheme(
    primary = Color(0xFF00823A), onPrimary = Color.White,
    primaryContainer = Color(0xFFD3F3DE), onPrimaryContainer = Color(0xFF00501F),
    secondary = Color(0xFF50635A), onSecondary = Color.White,
    secondaryContainer = Color(0xFFD3F3DE), onSecondaryContainer = Color(0xFF00501F),
    tertiary = Color(0xFF9A5B00), onTertiary = Color.White,
    background = Color(0xFFF1F3F2), onBackground = Color(0xFF1B1E1F),
    surface = Color(0xFFF1F3F2), onSurface = Color(0xFF1B1E1F),
    surfaceVariant = Color(0xFFE1E5E3), onSurfaceVariant = Color(0xFF59615D),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color.White,
    surfaceContainer = Color.White, surfaceContainerHigh = Color(0xFFE9EDEB),
    surfaceContainerHighest = Color(0xFFDFE4E1),
    outline = Color(0xFF7C8580), outlineVariant = Color(0xFFD2D8D5),
    error = Color(0xFFBA1A1A), surfaceTint = Color.Transparent,
)

@OptIn(ExperimentalTextApi::class)
private fun manrope(w: Int) =
    Font(R.font.manrope, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))

private val Manrope = FontFamily(manrope(400), manrope(500), manrope(600), manrope(700), manrope(800))

private fun style(size: Int, line: Int, weight: Int, spacing: Double = 0.0) = TextStyle(
    fontFamily = Manrope, fontWeight = FontWeight(weight), fontSize = size.sp, lineHeight = line.sp,
    letterSpacing = spacing.sp, fontFeatureSettings = "tnum",
)

private val Type = Typography(
    displaySmall = style(36, 42, 800, -0.8),
    headlineMedium = style(28, 34, 800, -0.5),
    headlineSmall = style(24, 30, 800, -0.4),
    titleLarge = style(20, 26, 700, -0.2),
    titleMedium = style(16, 22, 700),
    titleSmall = style(14, 20, 700),
    bodyLarge = style(16, 24, 500),
    bodyMedium = style(14, 20, 500),
    bodySmall = style(12, 17, 500),
    labelLarge = style(14, 20, 700),
    labelMedium = style(12, 16, 600),
    labelSmall = style(11, 14, 600),
)

@Composable
fun isDark(mode: ThemeMode) = when (mode) {
    ThemeMode.DARK -> true
    ThemeMode.LIGHT -> false
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
}

@Composable
fun AppTheme(mode: ThemeMode, content: @Composable () -> Unit) = MaterialTheme(
    colorScheme = if (isDark(mode)) Dark else Light,
    typography = Type,
    shapes = Shapes(
        extraSmall = RoundedCornerShape(8.dp), small = RoundedCornerShape(8.dp),
        medium = RoundedCornerShape(12.dp), large = RoundedCornerShape(16.dp),
        extraLarge = RoundedCornerShape(24.dp),
    ),
    content = content,
)
