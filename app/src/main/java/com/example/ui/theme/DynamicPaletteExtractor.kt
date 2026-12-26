package com.example.ui.theme

import android.graphics.Bitmap
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

@Immutable
data class ExtractedThemePalette(
    val sourceLabel: String,
    val seedColorHex: Long,
    val secondarySeedHex: Long,
    val tertiarySeedHex: Long,
    val chartColors: List<Long>,
)

/**
 * Pure-Kotlin Material You dynamic color extractor and tonal palette synthesizer.
 * Extracts dominant chromatic hues from a Bitmap (e.g., picked via Photo Picker)
 * or derives harmonized Light/Dark ColorSchemes from any seed color.
 */
object DynamicPaletteExtractor {

    fun extractFromBitmap(bitmap: Bitmap, sourceLabel: String = "Extracted image"): ExtractedThemePalette {
        val scaled = Bitmap.createScaledBitmap(bitmap, 48, 48, true)
        val hueBuckets = IntArray(24) // 15-degree hue bins
        val hueSatSum = DoubleArray(24)
        val hueColorSum = Array(24) { DoubleArray(3) }

        val pixels = IntArray(scaled.width * scaled.height)
        scaled.getPixels(pixels, 0, scaled.width, 0, 0, scaled.width, scaled.height)
        val hsv = FloatArray(3)

        for (px in pixels) {
            val alpha = (px ushr 24) and 0xFF
            if (alpha < 128) continue
            android.graphics.Color.colorToHSV(px, hsv)
            val sat = hsv[1]
            val valBr = hsv[2]
            if (sat < 0.14f || valBr < 0.14f || valBr > 0.96f) continue
            val bin = ((hsv[0] / 15f).toInt()).coerceIn(0, 23)
            val weight = (sat * 1.4f + valBr * 0.6f).toDouble()
            hueBuckets[bin]++
            hueSatSum[bin] += weight
            hueColorSum[bin][0] += ((px shr 16) and 0xFF) * weight
            hueColorSum[bin][1] += ((px shr 8) and 0xFF) * weight
            hueColorSum[bin][2] += (px and 0xFF) * weight
        }
        if (scaled !== bitmap) scaled.recycle()

        // Rank bins by weighted chromatic presence
        val rankedBins = (0 until 24)
            .filter { hueBuckets[it] > 0 }
            .sortedByDescending { hueSatSum[it] }

        if (rankedBins.isEmpty()) {
            return fromSeedColor(0xFF0B57D0, "$sourceLabel (neutral)")
        }

        fun binToColorHex(bin: Int): Long {
            val w = hueSatSum[bin].coerceAtLeast(1e-6)
            val r = (hueColorSum[bin][0] / w).toInt().coerceIn(0, 255)
            val g = (hueColorSum[bin][1] / w).toInt().coerceIn(0, 255)
            val b = (hueColorSum[bin][2] / w).toInt().coerceIn(0, 255)
            return (0xFFL shl 24) or (r.toLong() shl 16) or (g.toLong() shl 8) or b.toLong()
        }

        val primaryBin = rankedBins.first()
        val primaryHex = binToColorHex(primaryBin)
        val secondaryBin = rankedBins.firstOrNull { angularDistance(it, primaryBin) >= 3 }
        val tertiaryBin = rankedBins.firstOrNull {
            angularDistance(it, primaryBin) >= 5 && (secondaryBin == null || angularDistance(it, secondaryBin) >= 3)
        }

        val baseHsv = FloatArray(3)
        android.graphics.Color.colorToHSV(primaryHex.toInt(), baseHsv)
        val secondaryHex = secondaryBin?.let { binToColorHex(it) }
            ?: hsvToHex((baseHsv[0] + 38f) % 360f, (baseHsv[1] * 0.72f).coerceIn(0.32f, 0.75f), 0.62f)
        val tertiaryHex = tertiaryBin?.let { binToColorHex(it) }
            ?: hsvToHex((baseHsv[0] + 132f) % 360f, (baseHsv[1] * 0.85f).coerceIn(0.45f, 0.85f), 0.56f)

        val chartColors = mutableListOf(primaryHex, secondaryHex, tertiaryHex)
        rankedBins.drop(1).forEach { bin ->
            val hex = binToColorHex(bin)
            if (chartColors.size < 8 && chartColors.none { colorDistance(it, hex) < 42 }) {
                chartColors.add(hex)
            }
        }
        // Fill out a full 8-color harmonious chart series palette if the image has few distinct hues
        var step = 1
        while (chartColors.size < 8) {
            val h = (baseHsv[0] + step * 47f) % 360f
            val s = (0.62f + (step % 2) * 0.16f).coerceIn(0.48f, 0.86f)
            val v = (0.72f - (step % 3) * 0.12f).coerceIn(0.46f, 0.88f)
            chartColors.add(hsvToHex(h, s, v))
            step++
        }

        return ExtractedThemePalette(
            sourceLabel = sourceLabel,
            seedColorHex = primaryHex,
            secondarySeedHex = secondaryHex,
            tertiarySeedHex = tertiaryHex,
            chartColors = chartColors.take(8),
        )
    }

    fun fromSeedColor(seedHex: Long, label: String = "Custom seed"): ExtractedThemePalette {
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(seedHex.toInt(), hsv)
        val h = hsv[0]
        val s = hsv[1].coerceIn(0.45f, 0.88f)
        val sec = hsvToHex((h + 34f) % 360f, (s * 0.72f).coerceIn(0.38f, 0.78f), 0.62f)
        val ter = hsvToHex((h + 128f) % 360f, (s * 0.82f).coerceIn(0.45f, 0.84f), 0.56f)
        val series = (0 until 8).map { i ->
            val sh = (h + i * 43f) % 360f
            val ss = (0.62f + (i % 2) * 0.18f).coerceIn(0.45f, 0.88f)
            val sv = (0.78f - (i % 3) * 0.12f).coerceIn(0.46f, 0.86f)
            hsvToHex(sh, ss, sv)
        }
        return ExtractedThemePalette(
            sourceLabel = label,
            seedColorHex = seedHex,
            secondarySeedHex = sec,
            tertiarySeedHex = ter,
            chartColors = series,
        )
    }

    fun buildColorScheme(palette: ExtractedThemePalette, darkTheme: Boolean): ColorScheme {
        val p = palette.seedColorHex
        val s = palette.secondarySeedHex
        val t = palette.tertiarySeedHex

        return if (darkTheme) {
            darkColorScheme(
                primary = tone(p, 0.80f, 0.58f),
                onPrimary = tone(p, 0.20f, 0.75f),
                primaryContainer = tone(p, 0.30f, 0.66f),
                onPrimaryContainer = tone(p, 0.92f, 0.34f),
                secondary = tone(s, 0.80f, 0.42f),
                onSecondary = tone(s, 0.20f, 0.60f),
                secondaryContainer = tone(s, 0.30f, 0.50f),
                onSecondaryContainer = tone(s, 0.92f, 0.24f),
                tertiary = tone(t, 0.80f, 0.48f),
                onTertiary = tone(t, 0.20f, 0.65f),
                tertiaryContainer = tone(t, 0.30f, 0.55f),
                onTertiaryContainer = tone(t, 0.92f, 0.26f),
                background = tone(p, 0.07f, 0.16f),
                onBackground = tone(p, 0.92f, 0.08f),
                surface = tone(p, 0.07f, 0.16f),
                onSurface = tone(p, 0.92f, 0.08f),
                surfaceVariant = tone(p, 0.22f, 0.14f),
                onSurfaceVariant = tone(p, 0.79f, 0.12f),
                surfaceContainerLowest = tone(p, 0.04f, 0.14f),
                surfaceContainerLow = tone(p, 0.11f, 0.14f),
                surfaceContainer = tone(p, 0.13f, 0.14f),
                surfaceContainerHigh = tone(p, 0.17f, 0.13f),
                surfaceContainerHighest = tone(p, 0.22f, 0.12f),
                outline = tone(p, 0.56f, 0.12f),
                outlineVariant = tone(p, 0.28f, 0.14f),
            )
        } else {
            lightColorScheme(
                primary = tone(p, 0.40f, 0.76f),
                onPrimary = Color.White,
                primaryContainer = tone(p, 0.91f, 0.36f),
                onPrimaryContainer = tone(p, 0.14f, 0.80f),
                secondary = tone(s, 0.40f, 0.56f),
                onSecondary = Color.White,
                secondaryContainer = tone(s, 0.91f, 0.26f),
                onSecondaryContainer = tone(s, 0.14f, 0.62f),
                tertiary = tone(t, 0.40f, 0.62f),
                onTertiary = Color.White,
                tertiaryContainer = tone(t, 0.91f, 0.28f),
                onTertiaryContainer = tone(t, 0.14f, 0.65f),
                background = tone(p, 0.98f, 0.08f),
                onBackground = tone(p, 0.12f, 0.14f),
                surface = tone(p, 0.98f, 0.08f),
                onSurface = tone(p, 0.12f, 0.14f),
                surfaceVariant = tone(p, 0.91f, 0.14f),
                onSurfaceVariant = tone(p, 0.30f, 0.14f),
                surfaceContainerLowest = Color.White,
                surfaceContainerLow = tone(p, 0.96f, 0.10f),
                surfaceContainer = tone(p, 0.93f, 0.12f),
                surfaceContainerHigh = tone(p, 0.90f, 0.13f),
                surfaceContainerHighest = tone(p, 0.87f, 0.14f),
                outline = tone(p, 0.46f, 0.12f),
                outlineVariant = tone(p, 0.78f, 0.10f),
            )
        }
    }

    /**
     * Generates a tonal swatch matching the seed hue at a given lightness/saturation target.
     */
    private fun tone(seedHex: Long, lightness: Float, saturationCap: Float): Color {
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(seedHex.toInt(), hsv)
        val hue = hsv[0]
        val s = min(hsv[1].coerceAtLeast(0.10f), saturationCap)
        val l = lightness.coerceIn(0f, 1f)
        return hslToColor(hue, s, l)
    }

    private fun hslToColor(h: Float, s: Float, l: Float): Color {
        val c = (1f - abs(2f * l - 1f)) * s
        val x = c * (1f - abs((h / 60f) % 2f - 1f))
        val m = l - c / 2f
        val (r1, g1, b1) = when {
            h < 60f -> Triple(c, x, 0f)
            h < 120f -> Triple(x, c, 0f)
            h < 180f -> Triple(0f, c, x)
            h < 240f -> Triple(0f, x, c)
            h < 300f -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        return Color(
            red = (r1 + m).coerceIn(0f, 1f),
            green = (g1 + m).coerceIn(0f, 1f),
            blue = (b1 + m).coerceIn(0f, 1f),
        )
    }

    private fun hsvToHex(h: Float, s: Float, v: Float): Long {
        val argb = android.graphics.Color.HSVToColor(floatArrayOf(h, s, v))
        return argb.toLong() and 0xFFFFFFFFL
    }

    private fun angularDistance(binA: Int, binB: Int): Int {
        val diff = abs(binA - binB)
        return min(diff, 24 - diff)
    }

    private fun colorDistance(a: Long, b: Long): Int {
        val dr = ((a shr 16) and 0xFF) - ((b shr 16) and 0xFF)
        val dg = ((a shr 8) and 0xFF) - ((b shr 8) and 0xFF)
        val db = (a and 0xFF) - (b and 0xFF)
        return kotlin.math.sqrt((dr * dr + dg * dg + db * db).toDouble()).toInt()
    }

    fun extractChartColorsFromScheme(scheme: ColorScheme): List<Long> = listOf(
        scheme.primary.toArgb().toLong() and 0xFFFFFFFFL,
        scheme.tertiary.toArgb().toLong() and 0xFFFFFFFFL,
        scheme.secondary.toArgb().toLong() and 0xFFFFFFFFL,
        scheme.error.toArgb().toLong() and 0xFFFFFFFFL,
        scheme.primaryContainer.toArgb().toLong() and 0xFFFFFFFFL,
        scheme.tertiaryContainer.toArgb().toLong() and 0xFFFFFFFFL,
        scheme.secondaryContainer.toArgb().toLong() and 0xFFFFFFFFL,
        scheme.onSurfaceVariant.toArgb().toLong() and 0xFFFFFFFFL,
    )
}
