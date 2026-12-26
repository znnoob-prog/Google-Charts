package com.example.data

import com.example.model.ChartConfig
import com.example.model.ChartDataTable
import com.example.model.ChartDocument
import com.example.model.ChartType
import com.example.model.LegendFormat
import com.example.model.LegendPosition
import com.example.model.SeriesGeneratorPreset
import com.example.model.SeriesStyle
import com.example.model.ShapedAreaMode
import com.example.ui.theme.ChartPalettes
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.cos
import kotlin.random.Random
import java.util.Locale
import java.util.UUID

data class HistogramBin(
    val label: String,
    val start: Double,
    val end: Double,
    val count: Int,
)

data class OhlcPoint(
    val label: String,
    val low: Double,
    val open: Double,
    val close: Double,
    val high: Double,
)

data class ScatterPoint(
    val label: String,
    val x: Double,
    val y: Double,
)

data class BubblePoint(
    val label: String,
    val x: Double,
    val y: Double,
    val size: Double,
    val group: String,
)

object ChartDataFormatter {

    fun parseNumber(raw: String?, fallback: Double = 0.0): Double {
        if (raw.isNullOrBlank()) return fallback
        val cleaned = raw
            .trim()
            .replace("$", "")
            .replace("€", "")
            .replace("£", "")
            .replace("%", "")
            .replace(",", "")
        return cleaned.toDoubleOrNull() ?: fallback
    }

    fun formatValue(value: Double, prefix: String = "", suffix: String = ""): String {
        val abs = kotlin.math.abs(value)
        val formatted = when {
            abs >= 1_000_000 -> String.format(Locale.US, "%.1fM", value / 1_000_000.0)
            abs >= 10_000 -> String.format(Locale.US, "%.1fk", value / 1_000.0)
            abs == floor(abs) && abs < 10_000 -> String.format(Locale.US, "%.0f", value)
            abs >= 100 -> String.format(Locale.US, "%.1f", value)
            else -> String.format(Locale.US, "%.2f", value).trimEnd('0').trimEnd('.')
        }
        return "$prefix$formatted$suffix"
    }

    fun formatCompact(value: Double): String = formatValue(value)

    fun extractCategories(data: ChartDataTable): List<String> =
        data.rows.mapIndexed { i, row -> row.firstOrNull()?.takeIf { it.isNotBlank() } ?: "Item ${i + 1}" }

    fun extractSeriesNames(data: ChartDataTable): List<String> =
        if (data.headers.size > 1) data.headers.drop(1) else listOf("Series 1")

    fun extractNumericSeries(data: ChartDataTable): List<List<Double>> {
        val colCount = max(1, data.headers.size - 1)
        return (1..colCount).map { colIdx ->
            data.rows.map { row -> parseNumber(row.getOrNull(colIdx)) }
        }
    }

    fun resolveSeriesColors(
        names: List<String>,
        config: ChartConfig,
        chartType: ChartType,
    ): List<Long> {
        val fallbackPalette = chartType.defaultPalette
        return names.mapIndexed { idx, name ->
            config.seriesStyles.find { it.name == name }?.colorHex
                ?: config.seriesStyles.getOrNull(idx)?.colorHex
                ?: fallbackPalette[idx % fallbackPalette.size]
        }
    }

    fun resolveSliceColors(
        labels: List<String>,
        config: ChartConfig,
        chartType: ChartType,
    ): List<Long> {
        val fallbackPalette = chartType.defaultPalette
        return labels.mapIndexed { idx, label ->
            config.seriesStyles.find { it.name == label }?.colorHex
                ?: config.seriesStyles.getOrNull(idx)?.colorHex
                ?: fallbackPalette[idx % fallbackPalette.size]
        }
    }

    fun buildHistogramBins(data: ChartDataTable, requestedBins: Int): List<HistogramBin> {
        val values = data.rows.mapNotNull { row ->
            val raw = if (row.size >= 2) row[1] else row.firstOrNull()
            val cleaned = raw?.trim()?.replace(",", "")?.replace("$", "")?.replace("%", "")
            cleaned?.toDoubleOrNull()
        }
        if (values.isEmpty()) return emptyList()
        val minVal = values.minOrNull() ?: 0.0
        val maxVal = values.maxOrNull() ?: 1.0
        val bins = requestedBins.coerceIn(3, 14)
        if (maxVal <= minVal) {
            return listOf(
                HistogramBin(
                    label = formatCompact(minVal),
                    start = minVal,
                    end = minVal + 1.0,
                    count = values.size,
                ),
            )
        }
        val span = maxVal - minVal
        val step = span / bins.toDouble()
        return (0 until bins).map { i ->
            val start = minVal + i * step
            val end = if (i == bins - 1) maxVal else minVal + (i + 1) * step
            val count = values.count { v ->
                if (i == bins - 1) v >= start && v <= end else v >= start && v < end
            }
            HistogramBin(
                label = "${formatCompact(start)}–${formatCompact(end)}",
                start = start,
                end = end,
                count = count,
            )
        }
    }

    fun extractOhlc(data: ChartDataTable): List<OhlcPoint> =
        data.rows.mapIndexed { i, row ->
            val label = row.firstOrNull()?.takeIf { it.isNotBlank() } ?: "D${i + 1}"
            val v1 = parseNumber(row.getOrNull(1), 100.0)
            val v2 = parseNumber(row.getOrNull(2), v1 + 2.0)
            val v3 = parseNumber(row.getOrNull(3), v2 + 1.0)
            val v4 = parseNumber(row.getOrNull(4), max(v2, v3) + 2.0)
            val low = minOf(v1, v2, v3, v4)
            val high = maxOf(v1, v2, v3, v4)
            OhlcPoint(label = label, low = low, open = v2, close = v3, high = high)
        }

    fun extractScatter(data: ChartDataTable): List<ScatterPoint> =
        data.rows.mapIndexed { i, row ->
            if (row.size >= 3) {
                ScatterPoint(
                    label = row[0].ifBlank { "P${i + 1}" },
                    x = parseNumber(row[1], i.toDouble()),
                    y = parseNumber(row[2], 0.0),
                )
            } else {
                ScatterPoint(
                    label = "P${i + 1}",
                    x = parseNumber(row.getOrNull(0), i.toDouble()),
                    y = parseNumber(row.getOrNull(1), 0.0),
                )
            }
        }

    fun extractBubbles(data: ChartDataTable): List<BubblePoint> =
        data.rows.mapIndexed { i, row ->
            BubblePoint(
                label = row.getOrNull(0)?.ifBlank { "B${i + 1}" } ?: "B${i + 1}",
                x = parseNumber(row.getOrNull(1), i.toDouble() * 10),
                y = parseNumber(row.getOrNull(2), 50.0),
                size = max(1.0, parseNumber(row.getOrNull(3), 20.0)),
                group = row.getOrNull(4)?.ifBlank { "Group A" } ?: "Group A",
            )
        }

    fun syncSeriesStyles(
        chartType: ChartType,
        data: ChartDataTable,
        current: List<SeriesStyle>,
        palette: List<Long> = chartType.defaultPalette,
    ): List<SeriesStyle> {
        val names = when (chartType) {
            ChartType.PIE, ChartType.DONUT, ChartType.PIE_3D -> extractCategories(data)
            ChartType.BUBBLE -> extractBubbles(data).map { it.group }.distinct()
            ChartType.CANDLESTICK -> listOf("Bullish", "Bearish")
            ChartType.HISTOGRAM -> listOf("Frequency")
            ChartType.SCATTER -> listOf(data.headers.getOrNull(2) ?: "Values")
            else -> extractSeriesNames(data)
        }
        return names.mapIndexed { i, name ->
            val existing = current.find { it.name == name }
            SeriesStyle(
                name = name,
                colorHex = existing?.colorHex ?: palette[i % palette.size],
                isLineInCombo = existing?.isLineInCombo ?: (chartType == ChartType.COMBO && i == names.lastIndex && names.size > 1),
            )
        }
    }

    /**
     * Converts existing chart data safely when switching chart types so every chart
     * renders accurately without broken columns.
     */
    fun adaptDataForType(
        existing: ChartDataTable,
        targetType: ChartType,
        fromType: ChartType,
    ): ChartDataTable {
        if (targetType == fromType) return existing
        val sameStandardFamily = isStandardMultiSeries(fromType) && isStandardMultiSeries(targetType)
        if (sameStandardFamily) return existing
        return defaultDataForType(targetType)
    }

    private fun isStandardMultiSeries(type: ChartType): Boolean = type in setOf(
        ChartType.LINE,
        ChartType.SMOOTH_LINE,
        ChartType.COMBO,
        ChartType.AREA,
        ChartType.STACKED_AREA,
        ChartType.SHAPED_AREA,
        ChartType.COLUMN,
        ChartType.STACKED_COLUMN,
        ChartType.BAR,
        ChartType.STACKED_BAR,
    )

    fun toCsv(data: ChartDataTable): String {
        fun escape(cell: String): String {
            return if (cell.contains(',') || cell.contains('"') || cell.contains('\n')) {
                "\"${cell.replace("\"", "\"\"")}\""
            } else cell
        }
        val sb = StringBuilder()
        sb.appendLine(data.headers.joinToString(",") { escape(it) })
        data.rows.forEach { row ->
            sb.appendLine(row.joinToString(",") { escape(it) })
        }
        return sb.toString().trimEnd()
    }

    fun parseCsv(raw: String): ChartDataTable {
        val lines = raw
            .replace("\r\n", "\n")
            .replace("\r", "\n")
            .split("\n")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        if (lines.isEmpty()) {
            return defaultDataForType(ChartType.LINE)
        }
        fun parseLine(line: String): List<String> {
            val out = mutableListOf<String>()
            val cur = StringBuilder()
            var inQuotes = false
            var i = 0
            while (i < line.length) {
                val ch = line[i]
                when {
                    ch == '"' && inQuotes && i + 1 < line.length && line[i + 1] == '"' -> {
                        cur.append('"')
                        i++
                    }
                    ch == '"' -> inQuotes = !inQuotes
                    ch == ',' && !inQuotes -> {
                        out.add(cur.toString().trim())
                        cur.clear()
                    }
                    ch == '\t' && !inQuotes && !line.contains(',') -> {
                        out.add(cur.toString().trim())
                        cur.clear()
                    }
                    else -> cur.append(ch)
                }
                i++
            }
            out.add(cur.toString().trim())
            return out
        }

        val parsed = lines.map(::parseLine)
        val headers = parsed.first()
        val width = max(2, headers.size)
        val normalizedHeaders = (0 until width).map { idx ->
            headers.getOrNull(idx)?.ifBlank { if (idx == 0) "Category" else "Series $idx" }
                ?: if (idx == 0) "Category" else "Series $idx"
        }
        val rows = parsed.drop(1).map { row ->
            (0 until width).map { idx -> row.getOrNull(idx) ?: "0" }
        }
        return ChartDataTable(headers = normalizedHeaders, rows = rows.ifEmpty { listOf(List(width) { if (it == 0) "Row 1" else "0" }) })
    }

    fun generatePreset(preset: SeriesGeneratorPreset, targetType: ChartType): ChartDataTable {
        return when (preset) {
            SeriesGeneratorPreset.MONTHLY_REVENUE -> ChartDataTable(
                headers = listOf("Month", "Direct", "Partner", "Target"),
                rows = listOf(
                    listOf("Jan", "42", "24", "60"),
                    listOf("Feb", "49", "28", "64"),
                    listOf("Mar", "58", "31", "70"),
                    listOf("Apr", "54", "35", "74"),
                    listOf("May", "68", "40", "80"),
                    listOf("Jun", "74", "45", "86"),
                    listOf("Jul", "81", "48", "92"),
                    listOf("Aug", "79", "52", "96"),
                ),
            )
            SeriesGeneratorPreset.GROWTH_EXPONENTIAL -> ChartDataTable(
                headers = listOf("Quarter", "Organic", "Paid", "Goal"),
                rows = (1..8).map { q ->
                    val organic = (12 * 1.32.pow(q - 1)).roundToInt()
                    val paid = (8 * 1.24.pow(q - 1)).roundToInt()
                    val goal = (18 * 1.28.pow(q - 1)).roundToInt()
                    listOf("Q$q", organic.toString(), paid.toString(), goal.toString())
                },
            )
            SeriesGeneratorPreset.SEASONAL_WAVE -> ChartDataTable(
                headers = listOf("Week", "North", "South", "Coastal"),
                rows = (0 until 12).map { i ->
                    val t = i * PI / 3.0
                    val a = (50 + 28 * sin(t)).roundToInt()
                    val b = (44 + 22 * cos(t - 0.6)).roundToInt()
                    val c = (38 + 18 * sin(t + 1.2)).roundToInt()
                    listOf("W${i + 1}", a.toString(), b.toString(), c.toString())
                },
            )
            SeriesGeneratorPreset.MARKET_SHARE -> ChartDataTable(
                headers = listOf("Segment", "Share"),
                rows = listOf(
                    listOf("Cloud", "36"),
                    listOf("Mobile", "27"),
                    listOf("Web", "19"),
                    listOf("Desktop", "11"),
                    listOf("Other", "7"),
                ),
            )
            SeriesGeneratorPreset.NORMAL_DISTRIBUTION -> {
                val rng = Random(42)
                val rows = (1..60).map { i ->
                    val u1 = rng.nextDouble(0.01, 0.99)
                    val u2 = rng.nextDouble(0.01, 0.99)
                    val z = kotlin.math.sqrt(-2.0 * kotlin.math.ln(u1)) * cos(2.0 * PI * u2)
                    val score = (72 + z * 12).coerceIn(30.0, 100.0)
                    listOf("S$i", String.format(Locale.US, "%.1f", score))
                }
                ChartDataTable(headers = listOf("Sample", "Score"), rows = rows)
            }
            SeriesGeneratorPreset.CORRELATION_CLUSTER -> {
                val rng = Random(17)
                val rows = (1..18).map { i ->
                    val x = (i * 5.0 + rng.nextDouble(-2.0, 2.0)).coerceAtLeast(1.0)
                    val y = (14.0 + x * 0.85 + rng.nextDouble(-10.0, 10.0)).coerceAtLeast(2.0)
                    listOf("Pt $i", String.format(Locale.US, "%.1f", x), String.format(Locale.US, "%.1f", y))
                }
                ChartDataTable(headers = listOf("Label", "Ad Spend", "Signups"), rows = rows)
            }
            SeriesGeneratorPreset.PORTFOLIO_BUBBLES -> ChartDataTable(
                headers = listOf("Product", "Reach", "Margin", "Revenue", "Tier"),
                rows = listOf(
                    listOf("Docs", "82", "74", "95", "Core"),
                    listOf("Sheets", "76", "81", "110", "Core"),
                    listOf("Slides", "64", "62", "68", "Core"),
                    listOf("Forms", "48", "86", "42", "Growth"),
                    listOf("Sites", "34", "55", "28", "Growth"),
                    listOf("Meet", "88", "68", "124", "Scale"),
                    listOf("Vault", "28", "92", "54", "Enterprise"),
                    listOf("Chat", "58", "46", "60", "Scale"),
                ),
            )
            SeriesGeneratorPreset.STOCK_OHLC -> ChartDataTable(
                headers = listOf("Day", "Low", "Open", "Close", "High"),
                rows = listOf(
                    listOf("Mon", "142", "145", "151", "154"),
                    listOf("Tue", "148", "151", "149", "156"),
                    listOf("Wed", "146", "149", "157", "159"),
                    listOf("Thu", "154", "157", "163", "166"),
                    listOf("Fri", "158", "163", "160", "168"),
                    listOf("Mon 2", "156", "160", "167", "170"),
                    listOf("Tue 2", "164", "167", "172", "175"),
                    listOf("Wed 2", "165", "172", "168", "176"),
                    listOf("Thu 2", "166", "168", "174", "179"),
                    listOf("Fri 2", "171", "174", "181", "184"),
                ),
            )
            SeriesGeneratorPreset.RANDOM_WALK -> {
                val rng = Random(System.currentTimeMillis())
                when (targetType) {
                    ChartType.PIE, ChartType.DONUT, ChartType.PIE_3D -> ChartDataTable(
                        headers = listOf("Slice", "Value"),
                        rows = listOf("Alpha", "Beta", "Gamma", "Delta", "Epsilon").map {
                            listOf(it, rng.nextInt(12, 48).toString())
                        },
                    )
                    ChartType.CANDLESTICK -> {
                        var price = rng.nextDouble(120.0, 180.0)
                        val rows = (1..8).map { d ->
                            val open = price
                            val delta = rng.nextDouble(-10.0, 11.0)
                            val close = max(20.0, open + delta)
                            val high = max(open, close) + rng.nextDouble(2.0, 7.0)
                            val low = max(10.0, min(open, close) - rng.nextDouble(2.0, 7.0))
                            price = close
                            listOf(
                                "D$d",
                                String.format(Locale.US, "%.1f", low),
                                String.format(Locale.US, "%.1f", open),
                                String.format(Locale.US, "%.1f", close),
                                String.format(Locale.US, "%.1f", high),
                            )
                        }
                        ChartDataTable(headers = listOf("Day", "Low", "Open", "Close", "High"), rows = rows)
                    }
                    ChartType.SCATTER -> ChartDataTable(
                        headers = listOf("Point", "X", "Y"),
                        rows = (1..16).map { i ->
                            val x = rng.nextDouble(5.0, 95.0)
                            val y = (x * rng.nextDouble(0.5, 1.1) + rng.nextDouble(-12.0, 18.0)).coerceIn(4.0, 100.0)
                            listOf("P$i", String.format(Locale.US, "%.1f", x), String.format(Locale.US, "%.1f", y))
                        },
                    )
                    ChartType.BUBBLE -> ChartDataTable(
                        headers = listOf("Item", "X", "Y", "Size", "Group"),
                        rows = (1..8).map { i ->
                            val grp = listOf("Core", "Growth", "Scale")[i % 3]
                            listOf(
                                "B$i",
                                rng.nextInt(15, 90).toString(),
                                rng.nextInt(20, 92).toString(),
                                rng.nextInt(25, 120).toString(),
                                grp,
                            )
                        },
                    )
                    ChartType.HISTOGRAM -> ChartDataTable(
                        headers = listOf("Sample", "Value"),
                        rows = (1..48).map { i ->
                            val v = (rng.nextInt(20, 50) + rng.nextInt(20, 50))
                            listOf("S$i", v.toString())
                        },
                    )
                    else -> {
                        var s1 = rng.nextInt(30, 55)
                        var s2 = rng.nextInt(20, 45)
                        var s3 = rng.nextInt(18, 38)
                        val labels = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug")
                        ChartDataTable(
                            headers = listOf("Month", "North", "South", "West"),
                            rows = labels.map { m ->
                                s1 = (s1 + rng.nextInt(-8, 16)).coerceIn(10, 120)
                                s2 = (s2 + rng.nextInt(-8, 14)).coerceIn(8, 110)
                                s3 = (s3 + rng.nextInt(-6, 12)).coerceIn(6, 95)
                                listOf(m, s1.toString(), s2.toString(), s3.toString())
                            },
                        )
                    }
                }
            }
        }
    }

    fun defaultDataForType(type: ChartType): ChartDataTable = when (type) {
        ChartType.PIE, ChartType.DONUT, ChartType.PIE_3D -> generatePreset(SeriesGeneratorPreset.MARKET_SHARE, type)
        ChartType.HISTOGRAM -> generatePreset(SeriesGeneratorPreset.NORMAL_DISTRIBUTION, type)
        ChartType.SCATTER -> generatePreset(SeriesGeneratorPreset.CORRELATION_CLUSTER, type)
        ChartType.BUBBLE -> generatePreset(SeriesGeneratorPreset.PORTFOLIO_BUBBLES, type)
        ChartType.CANDLESTICK -> generatePreset(SeriesGeneratorPreset.STOCK_OHLC, type)
        ChartType.SHAPED_AREA -> generatePreset(SeriesGeneratorPreset.SEASONAL_WAVE, type)
        ChartType.COMBO -> ChartDataTable(
            headers = listOf("Month", "Revenue", "Orders", "Forecast"),
            rows = listOf(
                listOf("Jan", "48", "34", "44"),
                listOf("Feb", "56", "38", "51"),
                listOf("Mar", "63", "45", "60"),
                listOf("Apr", "59", "42", "65"),
                listOf("May", "74", "52", "71"),
                listOf("Jun", "82", "58", "78"),
            ),
        )
        else -> generatePreset(SeriesGeneratorPreset.MONTHLY_REVENUE, type)
    }

    fun createNewChart(type: ChartType, title: String = "New ${type.displayName}"): ChartDocument {
        val data = defaultDataForType(type)
        val styles = syncSeriesStyles(type, data, emptyList(), type.defaultPalette)
        return ChartDocument(
            id = UUID.randomUUID().toString(),
            chartType = type,
            config = ChartConfig(
                title = title,
                subtitle = type.description,
                xAxisTitle = data.headers.firstOrNull().orEmpty(),
                yAxisTitle = if (type == ChartType.HISTOGRAM) "Count" else "Value",
                legendPosition = if (type == ChartType.PIE || type == ChartType.DONUT || type == ChartType.PIE_3D) LegendPosition.RIGHT else LegendPosition.BOTTOM,
                legendFormat = if (type == ChartType.PIE || type == ChartType.DONUT || type == ChartType.PIE_3D) LegendFormat.NAME_PERCENT else LegendFormat.NAME,
                showTrendline = type == ChartType.SCATTER,
                seriesStyles = styles,
                paletteName = ChartPalettes.AllNamed.firstOrNull { it.second == type.defaultPalette }?.first ?: "Google",
            ),
            data = data,
        )
    }

    /**
     * Initial curated workspace showcasing all 17 requested chart types so the user
     * can immediately inspect, edit, export, or push any of them to Google Sheets.
     */
    fun createStarterLibrary(): List<ChartDocument> {
        val now = System.currentTimeMillis()
        fun doc(
            index: Int,
            type: ChartType,
            title: String,
            subtitle: String,
            yTitle: String = "Value",
            prefix: String = "",
            suffix: String = "",
            legendPos: LegendPosition = LegendPosition.BOTTOM,
            legendFmt: LegendFormat = LegendFormat.NAME,
            paletteName: String = "Google",
            palette: List<Long> = type.defaultPalette,
            shapedMode: ShapedAreaMode = ShapedAreaMode.STREAM,
            showTrendline: Boolean = false,
            data: ChartDataTable = defaultDataForType(type),
        ): ChartDocument {
            val styles = syncSeriesStyles(type, data, emptyList(), palette)
            return ChartDocument(
                id = "starter_${type.name.lowercase()}",
                chartType = type,
                config = ChartConfig(
                    title = title,
                    subtitle = subtitle,
                    xAxisTitle = data.headers.firstOrNull().orEmpty(),
                    yAxisTitle = yTitle,
                    legendPosition = legendPos,
                    legendFormat = legendFmt,
                    showTrendline = showTrendline,
                    shapedAreaMode = shapedMode,
                    seriesStyles = styles,
                    paletteName = paletteName,
                    valuePrefix = prefix,
                    valueSuffix = suffix,
                ),
                data = data,
                updatedAtMillis = now - index * 60_000L,
            )
        }

        return listOf(
            doc(0, ChartType.COMBO, "Monthly Revenue & Forecast", "Columns with forecast trend line", "USD (k)", "$", "k"),
            doc(1, ChartType.SMOOTH_LINE, "Quarterly Growth Curves", "Smooth cubic adoption trends", "Users (k)", "", "k", paletteName = "Material"),
            doc(2, ChartType.DONUT, "Platform Revenue Mix", "Share of total annual sales", "Share", "", "%", LegendPosition.RIGHT, LegendFormat.NAME_PERCENT, "Material"),
            doc(3, ChartType.CANDLESTICK, "Daily Stock OHLC", "10-session open/high/low/close", "Price", "$", "", LegendPosition.TOP, LegendFormat.NAME, "Finance"),
            doc(4, ChartType.PIE_3D, "Regional Share (3D Pie)", "Extruded 3D slice breakdown", "Share", "", "%", LegendPosition.RIGHT, LegendFormat.NAME_PERCENT, "Ocean"),
            doc(5, ChartType.BUBBLE, "Product Portfolio Map", "Reach vs. margin sized by revenue", "Margin %", "", "%"),
            doc(6, ChartType.SHAPED_AREA, "Seasonal Flow Stream", "Organic sculpted multi-region wave", "Volume", "", "", paletteName = "Sunset", shapedMode = ShapedAreaMode.STREAM),
            doc(7, ChartType.STACKED_COLUMN, "Channel Contribution", "Cumulative vertical monthly sales", "Sales (k)", "$", "k", paletteName = "Ocean"),
            doc(8, ChartType.HISTOGRAM, "Score Distribution", "60-sample binned frequency", "Count", "", "", LegendPosition.TOP, LegendFormat.NAME, "Material"),
            doc(9, ChartType.SCATTER, "Ad Spend vs. Signups", "Linear correlation with trendline", "Signups", "", "", showTrendline = true),
            doc(10, ChartType.LINE, "Active Sessions Trend", "Direct vs. partner channels", "Sessions", "", "k"),
            doc(11, ChartType.AREA, "Cloud Traffic Volume", "Gradient-filled throughput area", "Req/s", "", "", paletteName = "Ocean"),
            doc(12, ChartType.STACKED_AREA, "Cumulative User Tiers", "Layered growth by plan tier", "Accounts", "", "k", paletteName = "Material"),
            doc(13, ChartType.COLUMN, "Monthly Sales Comparison", "Grouped vertical columns", "Sales (k)", "$", "k"),
            doc(14, ChartType.BAR, "Regional Performance", "Horizontal grouped comparison", "Score", "", ""),
            doc(15, ChartType.STACKED_BAR, "Team Workload Breakdown", "Cumulative horizontal totals", "Points", "", "", paletteName = "Sunset"),
            doc(16, ChartType.PIE, "Market Segment Share", "Proportional slice breakdown", "Share", "", "%", LegendPosition.RIGHT, LegendFormat.NAME_PERCENT),
        )
    }

    fun niceMax(rawMax: Double): Double {
        if (rawMax <= 0.0) return 10.0
        val exp = floor(kotlin.math.log10(rawMax))
        val fraction = rawMax / 10.0.pow(exp)
        val niceFraction = when {
            fraction <= 1.0 -> 1.0
            fraction <= 1.5 -> 1.5
            fraction <= 2.0 -> 2.0
            fraction <= 2.5 -> 2.5
            fraction <= 3.0 -> 3.0
            fraction <= 4.0 -> 4.0
            fraction <= 5.0 -> 5.0
            fraction <= 6.0 -> 6.0
            fraction <= 8.0 -> 8.0
            else -> 10.0
        }
        return niceFraction * 10.0.pow(exp)
    }

    fun niceMinMax(rawMin: Double, rawMax: Double): Pair<Double, Double> {
        val lo = min(rawMin, rawMax)
        val hi = max(rawMin, rawMax)
        if (lo == hi) return Pair(lo - 5.0, hi + 5.0)
        val pad = (hi - lo) * 0.1
        return Pair(floor(lo - pad), ceil(hi + pad))
    }
}
