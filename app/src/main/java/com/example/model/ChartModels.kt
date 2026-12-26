package com.example.model

import androidx.compose.runtime.Immutable
import com.example.ui.theme.ChartPalettes
import com.squareup.moshi.JsonClass

enum class ChartCategory(val label: String) {
    ALL("All"),
    LINE_AREA("Line & Area"),
    BAR_COLUMN("Bar & Column"),
    PART_TO_WHOLE("Pie & Donut"),
    STATISTICAL("Statistical"),
}

enum class ChartType(
    val displayName: String,
    val shortName: String,
    val category: ChartCategory,
    val description: String,
    val sheetsBasicType: String,
    val defaultPalette: List<Long>,
) {
    LINE(
        displayName = "Line chart",
        shortName = "Line",
        category = ChartCategory.LINE_AREA,
        description = "Crisp multi-series trend lines over ordered categories",
        sheetsBasicType = "LINE",
        defaultPalette = ChartPalettes.GoogleClassic,
    ),
    SMOOTH_LINE(
        displayName = "Smooth line chart",
        shortName = "Smooth",
        category = ChartCategory.LINE_AREA,
        description = "Flowing cubic curves for continuous signals and forecasts",
        sheetsBasicType = "LINE",
        defaultPalette = ChartPalettes.MaterialYou,
    ),
    COMBO(
        displayName = "Combo chart",
        shortName = "Combo",
        category = ChartCategory.LINE_AREA,
        description = "Vertical columns paired with a line overlay series",
        sheetsBasicType = "COMBO",
        defaultPalette = ChartPalettes.GoogleClassic,
    ),
    AREA(
        displayName = "Area chart",
        shortName = "Area",
        category = ChartCategory.LINE_AREA,
        description = "Translucent gradient fills emphasizing magnitude over time",
        sheetsBasicType = "AREA",
        defaultPalette = ChartPalettes.OceanMint,
    ),
    STACKED_AREA(
        displayName = "Stacked area chart",
        shortName = "Stack Area",
        category = ChartCategory.LINE_AREA,
        description = "Cumulative layered bands showing total and part growth",
        sheetsBasicType = "AREA",
        defaultPalette = ChartPalettes.MaterialYou,
    ),
    SHAPED_AREA(
        displayName = "Shaped area chart",
        shortName = "Shaped",
        category = ChartCategory.LINE_AREA,
        description = "Sculpted streamgraph & stepped ribbon area geometry",
        sheetsBasicType = "STEPPED_AREA",
        defaultPalette = ChartPalettes.SunsetWarm,
    ),
    COLUMN(
        displayName = "Column chart",
        shortName = "Column",
        category = ChartCategory.BAR_COLUMN,
        description = "Vertical grouped columns for side-by-side comparison",
        sheetsBasicType = "COLUMN",
        defaultPalette = ChartPalettes.GoogleClassic,
    ),
    STACKED_COLUMN(
        displayName = "Stacked column chart",
        shortName = "Stack Col",
        category = ChartCategory.BAR_COLUMN,
        description = "Vertical segmented columns summing each category",
        sheetsBasicType = "COLUMN",
        defaultPalette = ChartPalettes.OceanMint,
    ),
    HISTOGRAM(
        displayName = "Histogram",
        shortName = "Histogram",
        category = ChartCategory.STATISTICAL,
        description = "Continuous frequency distribution across numeric bins",
        sheetsBasicType = "HISTOGRAM",
        defaultPalette = ChartPalettes.MaterialYou,
    ),
    BAR(
        displayName = "Bar chart",
        shortName = "Bar",
        category = ChartCategory.BAR_COLUMN,
        description = "Horizontal grouped bars ideal for long category names",
        sheetsBasicType = "BAR",
        defaultPalette = ChartPalettes.GoogleClassic,
    ),
    STACKED_BAR(
        displayName = "Stacked bar chart",
        shortName = "Stack Bar",
        category = ChartCategory.BAR_COLUMN,
        description = "Horizontal stacked bars for cumulative row totals",
        sheetsBasicType = "BAR",
        defaultPalette = ChartPalettes.SunsetWarm,
    ),
    PIE(
        displayName = "Pie chart",
        shortName = "Pie",
        category = ChartCategory.PART_TO_WHOLE,
        description = "Proportional circular slices with tap-to-explode callouts",
        sheetsBasicType = "PIE",
        defaultPalette = ChartPalettes.GoogleClassic,
    ),
    DONUT(
        displayName = "Donut chart",
        shortName = "Donut",
        category = ChartCategory.PART_TO_WHOLE,
        description = "Modern ring chart with dynamic center KPI summary",
        sheetsBasicType = "PIE",
        defaultPalette = ChartPalettes.MaterialYou,
    ),
    PIE_3D(
        displayName = "3D pie chart",
        shortName = "3D Pie",
        category = ChartCategory.PART_TO_WHOLE,
        description = "Perspective extruded 3D slices with depth & tap-to-explode",
        sheetsBasicType = "PIE",
        defaultPalette = ChartPalettes.OceanMint,
    ),
    SCATTER(
        displayName = "Scatter chart",
        shortName = "Scatter",
        category = ChartCategory.STATISTICAL,
        description = "Cartesian X/Y point cloud with optional linear trendline",
        sheetsBasicType = "SCATTER",
        defaultPalette = ChartPalettes.GoogleClassic,
    ),
    BUBBLE(
        displayName = "Bubble chart",
        shortName = "Bubble",
        category = ChartCategory.STATISTICAL,
        description = "Four-dimensional X, Y, size, and group bubble map",
        sheetsBasicType = "BUBBLE",
        defaultPalette = ChartPalettes.GoogleClassic,
    ),
    CANDLESTICK(
        displayName = "Candlestick chart",
        shortName = "Candle",
        category = ChartCategory.STATISTICAL,
        description = "Financial OHLC range candles with bullish/bearish coloring",
        sheetsBasicType = "CANDLESTICK",
        defaultPalette = ChartPalettes.Financial,
    ),
}

enum class LegendPosition(val label: String, val sheetsValue: String) {
    TOP("Top", "TOP_LEGEND"),
    BOTTOM("Bottom", "BOTTOM_LEGEND"),
    LEFT("Left", "LEFT_LEGEND"),
    RIGHT("Right", "RIGHT_LEGEND"),
    INLINE("Inline", "LABELED_LEGEND"),
    HIDDEN("Hidden", "NO_LEGEND"),
}

enum class LegendFormat(val label: String) {
    NAME("Name"),
    NAME_VALUE("Name + Value"),
    NAME_PERCENT("Name + %"),
    COMPACT("Dot + Key"),
}

enum class ShapedAreaMode(val label: String) {
    STREAM("Stream"),
    STEPPED("Stepped"),
    RIBBON("Ribbon"),
}

enum class SeriesGeneratorPreset(val label: String, val subtitle: String) {
    MONTHLY_REVENUE("Monthly Revenue", "12-month dual product growth"),
    GROWTH_EXPONENTIAL("Exponential Growth", "Compounding adoption curve"),
    SEASONAL_WAVE("Seasonal Wave", "Smooth sine & cosine cycles"),
    MARKET_SHARE("Product Mix", "Balanced part-to-whole shares"),
    NORMAL_DISTRIBUTION("Bell Distribution", "60-sample histogram scores"),
    CORRELATION_CLUSTER("XY Correlation", "Positive linear scatter cloud"),
    PORTFOLIO_BUBBLES("Bubble Market", "Revenue, margin & market size"),
    STOCK_OHLC("Stock OHLC", "10-day candlestick trading"),
    RANDOM_WALK("Random Series", "Fresh stochastic comparison"),
}

enum class ExportFormat(
    val label: String,
    val extension: String,
    val mimeType: String,
    val isBinary: Boolean,
    val description: String,
) {
    PNG("PNG", "png", "image/png", true, "Crisp lossless high-res image"),
    JPG("JPG", "jpg", "image/jpeg", true, "Compact shareable photo format"),
    SVG("SVG", "svg", "image/svg+xml", false, "Scalable vector graphic markup"),
    PDF("PDF", "pdf", "application/pdf", true, "Print-ready chart & data report"),
    CSV("CSV", "csv", "text/csv", false, "RFC 4180 Google Sheets data"),
    JSON("JSON", "json", "application/json", false, "Chart spec & Sheets API JSON"),
    HTML("HTML", "html", "text/html", false, "Standalone embeddable SVG page"),
}

@Immutable
@JsonClass(generateAdapter = true)
data class SeriesStyle(
    val name: String,
    val colorHex: Long,
    val isLineInCombo: Boolean = false,
)

@Immutable
@JsonClass(generateAdapter = true)
data class ChartDataTable(
    val headers: List<String>,
    val rows: List<List<String>>,
) {
    fun columnCount(): Int = headers.size
    fun rowCount(): Int = rows.size
}

@Immutable
@JsonClass(generateAdapter = true)
data class ChartConfig(
    val title: String = "Untitled chart",
    val subtitle: String = "",
    val xAxisTitle: String = "",
    val yAxisTitle: String = "",
    val legendPosition: LegendPosition = LegendPosition.BOTTOM,
    val legendFormat: LegendFormat = LegendFormat.NAME,
    val showGridLines: Boolean = true,
    val showDataLabels: Boolean = false,
    val showMarkers: Boolean = true,
    val showTrendline: Boolean = false,
    val smoothTension: Float = 0.4f,
    val donutHoleRatio: Float = 0.56f,
    val histogramBins: Int = 7,
    val pieDepth3D: Float = 0.55f,
    val shapedAreaMode: ShapedAreaMode = ShapedAreaMode.STREAM,
    val normalizeStacked: Boolean = false,
    val seriesStyles: List<SeriesStyle> = emptyList(),
    val backgroundColorHex: Long? = null, // null = follow Material You surface
    val bullishColorHex: Long = 0xFF137333,
    val bearishColorHex: Long = 0xFFC5221F,
    val paletteName: String = "Google",
    val gridLinesCount: Int = 4,
    val cornerRadiusDp: Float = 8f,
    val valuePrefix: String = "",
    val valueSuffix: String = "",
)

@Immutable
@JsonClass(generateAdapter = true)
data class ChartDocument(
    val id: String,
    val chartType: ChartType,
    val config: ChartConfig,
    val data: ChartDataTable,
    val spreadsheetId: String? = null,
    val spreadsheetName: String? = null,
    val sheetTabName: String? = null,
    val sheetRange: String? = null,
    val embeddedChartId: Int? = null,
    val updatedAtMillis: Long = System.currentTimeMillis(),
)

@Immutable
data class SpreadsheetSummary(
    val id: String,
    val name: String,
    val modifiedTime: String = "",
)

@Immutable
data class SheetTabInfo(
    val sheetId: Int,
    val title: String,
    val rowCount: Int,
    val columnCount: Int,
)

@Immutable
data class EmbeddedSheetChart(
    val chartId: Int,
    val title: String,
    val chartType: ChartType,
    val sheetId: Int,
    val rawType: String,
)

@Immutable
data class TooltipInfo(
    val title: String,
    val lines: List<TooltipLine>,
    val anchorXFraction: Float,
    val anchorYFraction: Float,
)

@Immutable
data class TooltipLine(
    val label: String,
    val value: String,
    val colorHex: Long,
)

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark"),
}

enum class AppTab(val label: String) {
    GALLERY("Charts"),
    STUDIO("Studio"),
    SHEETS("Sheets"),
    EXPORT("Export"),
}
