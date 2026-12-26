package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Google Material You fallback palette (used when Dynamic Color is unavailable or custom preset picked)
val GoogleBluePrimary = Color(0xFF0B57D0)
val GoogleBlueOnPrimary = Color(0xFFFFFFFF)
val GoogleBluePrimaryContainer = Color(0xFFD3E3FD)
val GoogleBlueOnPrimaryContainer = Color(0xFF041E49)

val OceanSecondary = Color(0xFF00639B)
val OceanOnSecondary = Color(0xFFFFFFFF)
val OceanSecondaryContainer = Color(0xFFC2E7FF)
val OceanOnSecondaryContainer = Color(0xFF001D35)

val SheetsGreenTertiary = Color(0xFF146C2E)
val SheetsGreenOnTertiary = Color(0xFFFFFFFF)
val SheetsGreenTertiaryContainer = Color(0xFFC4EED0)
val SheetsGreenOnTertiaryContainer = Color(0xFF072711)

val LightBackground = Color(0xFFF8FAFD)
val LightSurface = Color(0xFFF8FAFD)
val LightSurfaceContainerLowest = Color(0xFFFFFFFF)
val LightSurfaceContainerLow = Color(0xFFF0F4F9)
val LightSurfaceContainer = Color(0xFFE9EEF6)
val LightSurfaceContainerHigh = Color(0xFFE1E8F2)
val LightSurfaceContainerHighest = Color(0xFFD8E2EE)
val LightOnSurface = Color(0xFF1F1F1F)
val LightOnSurfaceVariant = Color(0xFF444746)
val LightOutline = Color(0xFF747775)
val LightOutlineVariant = Color(0xFFC4C7C5)

// Dark Material You tokens
val GoogleBlueDarkPrimary = Color(0xFFA8C7FA)
val GoogleBlueDarkOnPrimary = Color(0xFF062E6F)
val GoogleBlueDarkPrimaryContainer = Color(0xFF0842A0)
val GoogleBlueDarkOnPrimaryContainer = Color(0xFFD3E3FD)

val OceanDarkSecondary = Color(0xFF7FCFFF)
val OceanDarkOnSecondary = Color(0xFF003355)
val OceanDarkSecondaryContainer = Color(0xFF004A77)
val OceanDarkOnSecondaryContainer = Color(0xFFC2E7FF)

val SheetsGreenDarkTertiary = Color(0xFF6DD58C)
val SheetsGreenDarkOnTertiary = Color(0xFF0A3818)
val SheetsGreenDarkTertiaryContainer = Color(0xFF0F5223)
val SheetsGreenDarkOnTertiaryContainer = Color(0xFFC4EED0)

val DarkBackground = Color(0xFF111318)
val DarkSurface = Color(0xFF111318)
val DarkSurfaceContainerLowest = Color(0xFF0C0E13)
val DarkSurfaceContainerLow = Color(0xFF191C20)
val DarkSurfaceContainer = Color(0xFF1D2024)
val DarkSurfaceContainerHigh = Color(0xFF282A2F)
val DarkSurfaceContainerHighest = Color(0xFF33353A)
val DarkOnSurface = Color(0xFFE2E2E6)
val DarkOnSurfaceVariant = Color(0xFFC4C7C5)
val DarkOutline = Color(0xFF8E918F)
val DarkOutlineVariant = Color(0xFF444746)

// Additional curated Material You accent seeds
val SheetsEmeraldSeed = Color(0xFF188038)
val CoralSunsetSeed = Color(0xFFC5221F)
val IrisVioletSeed = Color(0xFF7627BB)

// Curated chart series palettes
object ChartPalettes {
    val GoogleClassic = listOf(
        0xFF4285F4, // Blue
        0xFF34A853, // Green
        0xFFFBBC04, // Yellow/Amber
        0xFFEA4335, // Red
        0xFF9334E6, // Purple
        0xFF24C1E0, // Cyan
        0xFFFA7B17, // Orange
        0xFFF538A0, // Pink
    )

    val MaterialYou = listOf(
        0xFF0B57D0,
        0xFF00897B,
        0xFF6750A4,
        0xFFE37400,
        0xFFB3261E,
        0xFF0288D1,
        0xFF43A047,
        0xFF8E24AA,
    )

    val OceanMint = listOf(
        0xFF005A8D,
        0xFF009688,
        0xFF26C6DA,
        0xFF66BB6A,
        0xFF9CCC65,
        0xFF26A69A,
        0xFF5C6BC0,
        0xFF80DEEA,
    )

    val SunsetWarm = listOf(
        0xFFD93025,
        0xFFEA8600,
        0xFFF9AB00,
        0xFFAD1457,
        0xFFE8710A,
        0xFF8E24AA,
        0xFFF06292,
        0xFFFFB74D,
    )

    val Financial = listOf(
        0xFF137333, // Bullish green
        0xFFC5221F, // Bearish red
        0xFF1A73E8, // Benchmark blue
        0xFF5F6368, // Slate
        0xFFE37400, // Gold
        0xFF00897B, // Teal
    )

    val SoftPastel = listOf(
        0xFF7CACF8,
        0xFF81C995,
        0xFFFDD663,
        0xFFF28B82,
        0xFFC58AF9,
        0xFF78D9EC,
        0xFFFCAD70,
        0xFFFF8BCB,
    )

    val MonochromeBlue = listOf(
        0xFF041E49,
        0xFF0842A0,
        0xFF0B57D0,
        0xFF4C8DF6,
        0xFF7CACF8,
        0xFFA8C7FA,
        0xFFD3E3FD,
        0xFF1F3B6E,
    )

    val AllNamed: List<Pair<String, List<Long>>> = listOf(
        "Google" to GoogleClassic,
        "Material" to MaterialYou,
        "Ocean" to OceanMint,
        "Sunset" to SunsetWarm,
        "Finance" to Financial,
        "Pastel" to SoftPastel,
        "Mono Blue" to MonochromeBlue,
    )
}
