package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

enum class ThemeAccent(val label: String, val seedHex: Long?) {
    DYNAMIC("Wallpaper", null),
    EXTRACTED("Photo Seed", null),
    GOOGLE_BLUE("Blue", 0xFF0B57D0),
    SHEETS_GREEN("Green", 0xFF146C2E),
    CORAL("Coral", 0xFFB3261E),
    VIOLET("Violet", 0xFF6750A4),
    AMBER("Amber", 0xFF9C6B00),
}

val LocalExtractedPalette = staticCompositionLocalOf<ExtractedThemePalette?> { null }

private val GoogleLightScheme = lightColorScheme(
    primary = GoogleBluePrimary,
    onPrimary = GoogleBlueOnPrimary,
    primaryContainer = GoogleBluePrimaryContainer,
    onPrimaryContainer = GoogleBlueOnPrimaryContainer,
    secondary = OceanSecondary,
    onSecondary = OceanOnSecondary,
    secondaryContainer = OceanSecondaryContainer,
    onSecondaryContainer = OceanOnSecondaryContainer,
    tertiary = SheetsGreenTertiary,
    onTertiary = SheetsGreenOnTertiary,
    tertiaryContainer = SheetsGreenTertiaryContainer,
    onTertiaryContainer = SheetsGreenOnTertiaryContainer,
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceContainer,
    onSurfaceVariant = LightOnSurfaceVariant,
    surfaceContainerLowest = LightSurfaceContainerLowest,
    surfaceContainerLow = LightSurfaceContainerLow,
    surfaceContainer = LightSurfaceContainer,
    surfaceContainerHigh = LightSurfaceContainerHigh,
    surfaceContainerHighest = LightSurfaceContainerHighest,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
)

private val GoogleDarkScheme = darkColorScheme(
    primary = GoogleBlueDarkPrimary,
    onPrimary = GoogleBlueDarkOnPrimary,
    primaryContainer = GoogleBlueDarkPrimaryContainer,
    onPrimaryContainer = GoogleBlueDarkOnPrimaryContainer,
    secondary = OceanDarkSecondary,
    onSecondary = OceanDarkOnSecondary,
    secondaryContainer = OceanDarkSecondaryContainer,
    onSecondaryContainer = OceanDarkOnSecondaryContainer,
    tertiary = SheetsGreenDarkTertiary,
    onTertiary = SheetsGreenDarkOnTertiary,
    tertiaryContainer = SheetsGreenDarkTertiaryContainer,
    onTertiaryContainer = SheetsGreenDarkOnTertiaryContainer,
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceContainerHigh,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainerLowest = DarkSurfaceContainerLowest,
    surfaceContainerLow = DarkSurfaceContainerLow,
    surfaceContainer = DarkSurfaceContainer,
    surfaceContainerHigh = DarkSurfaceContainerHigh,
    surfaceContainerHighest = DarkSurfaceContainerHighest,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
)

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun GoogleChartsTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    accent: ThemeAccent = ThemeAccent.DYNAMIC,
    extractedPalette: ExtractedThemePalette? = null,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val colorScheme: ColorScheme = when (accent) {
        ThemeAccent.DYNAMIC -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            } else {
                if (darkTheme) GoogleDarkScheme else GoogleLightScheme
            }
        }
        ThemeAccent.EXTRACTED -> {
            if (extractedPalette != null) {
                DynamicPaletteExtractor.buildColorScheme(extractedPalette, darkTheme)
            } else {
                if (darkTheme) GoogleDarkScheme else GoogleLightScheme
            }
        }
        ThemeAccent.GOOGLE_BLUE -> if (darkTheme) GoogleDarkScheme else GoogleLightScheme
        else -> {
            val seed = accent.seedHex ?: 0xFF0B57D0
            DynamicPaletteExtractor.buildColorScheme(
                DynamicPaletteExtractor.fromSeedColor(seed, accent.label),
                darkTheme,
            )
        }
    }

    val effectivePalette = extractedPalette ?: DynamicPaletteExtractor.fromSeedColor(
        seedHex = accent.seedHex ?: 0xFF0B57D0,
        label = accent.label,
    ).copy(chartColors = DynamicPaletteExtractor.extractChartColorsFromScheme(colorScheme))

    CompositionLocalProvider(LocalExtractedPalette provides effectivePalette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content,
        )
    }
}
