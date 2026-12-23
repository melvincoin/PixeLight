package nl.linkedtoday.pixellight

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Pixel-flavoured Material 3.
 *
 * Two things carry most of the "this is a Pixel app" feeling: wallpaper-derived dynamic colour
 * (Material You, API 31+), and shapes that are rounder than stock Material. Everything else — the
 * springy motion, the tonal card stack, the pill navigation — is in PixelUi.kt.
 */

/** Used when the user turns wallpaper colours off, or on a device without dynamic colour. */
private val FallbackDark = darkColorScheme(
    primary = Color(0xFFADC6FF),
    onPrimary = Color(0xFF002F65),
    primaryContainer = Color(0xFF174681),
    onPrimaryContainer = Color(0xFFD9E5FF),
    secondary = Color(0xFF7FD8E8),
    onSecondary = Color(0xFF00363F),
    secondaryContainer = Color(0xFF004E5A),
    onSecondaryContainer = Color(0xFFB0EDFB),
    tertiary = Color(0xFFFFB1C8),
    background = Color(0xFF101418),
    onBackground = Color(0xFFE6E1E9),
    surface = Color(0xFF101418),
    onSurface = Color(0xFFE6E1E9),
    surfaceVariant = Color(0xFF48454E),
    onSurfaceVariant = Color(0xFFC9C5D0),
    surfaceContainer = Color(0xFF1A2028),
    surfaceContainerHigh = Color(0xFF222A35),
    surfaceContainerHighest = Color(0xFF303944),
    outline = Color(0xFF938F99),
    outlineVariant = Color(0xFF48454E),
)

private val FallbackLight = lightColorScheme(
    primary = Color(0xFF275B9F),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD9E5FF),
    onPrimaryContainer = Color(0xFF21005D),
    secondary = Color(0xFF006876),
    secondaryContainer = Color(0xFFB0EDFB),
    background = Color(0xFFF7F9FE),
    surface = Color(0xFFF7F9FE),
    surfaceContainer = Color(0xFFEBF0F7),
    surfaceContainerHigh = Color(0xFFE3EAF4),
    surfaceContainerHighest = Color(0xFFDCE4EF),
)

/** Rounder than stock Material 3 — Pixel's system surfaces sit around 28-32dp. */
private val PixelShapes = Shapes(
    extraSmall = androidx.compose.foundation.shape.RoundedCornerShape(10.dp),
    small = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
    medium = androidx.compose.foundation.shape.RoundedCornerShape(22.dp),
    large = androidx.compose.foundation.shape.RoundedCornerShape(28.dp),
    extraLarge = androidx.compose.foundation.shape.RoundedCornerShape(36.dp),
)

/** Slightly tighter tracking and heavier headlines, closer to Pixel's system typography. */
private val PixelTypography = Typography().let { base ->
    base.copy(
        displaySmall = base.displaySmall.copy(fontWeight = FontWeight.Normal, letterSpacing = (-0.5).sp),
        headlineLarge = base.headlineLarge.copy(fontWeight = FontWeight.Normal, letterSpacing = (-0.4).sp),
        headlineMedium = base.headlineMedium.copy(fontWeight = FontWeight.Medium, letterSpacing = (-0.2).sp),
        headlineSmall = base.headlineSmall.copy(fontWeight = FontWeight.Medium),
        titleLarge = base.titleLarge.copy(fontWeight = FontWeight.Medium, letterSpacing = 0.sp),
        titleMedium = base.titleMedium.copy(fontWeight = FontWeight.Medium),
        titleSmall = base.titleSmall.copy(fontWeight = FontWeight.Medium),
        labelLarge = TextStyle(fontWeight = FontWeight.Medium, fontSize = 14.sp, letterSpacing = 0.1.sp),
        bodyMedium = base.bodyMedium.copy(lineHeight = 21.sp),
    )
}

@Composable
fun HiLightTheme(
    dynamicColor: Boolean = false,
    black: Boolean = false,
    dark: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val ctx = LocalContext.current
    val scheme: ColorScheme = when {
        dynamicColor ->
            if (dark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        dark -> FallbackDark
        else -> FallbackLight
    }
    MaterialTheme(
        colorScheme = if (black) scheme.copy(
            background = Color.Black, surface = Color.Black, surfaceContainerLow = Color(0xFF0B0B0D),
            surfaceContainer = Color(0xFF131316), surfaceContainerHigh = Color(0xFF1C1C20),
        ) else scheme,
        shapes = PixelShapes,
        typography = PixelTypography,
        content = content,
    )
}

val LocalMotion = compositionLocalOf { true }
