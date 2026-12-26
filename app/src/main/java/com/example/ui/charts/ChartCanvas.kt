package com.example.ui.charts

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ChartDataFormatter
import com.example.model.ChartConfig
import com.example.model.ChartDataTable
import com.example.model.ChartDocument
import com.example.model.ChartType
import com.example.model.LegendFormat
import com.example.model.LegendPosition
import com.example.model.TooltipInfo
import com.example.model.TooltipLine
import java.util.Locale

data class LegendEntry(
    val label: String,
    val detail: String,
    val colorHex: Long,
)

fun buildLegendEntries(document: ChartDocument): List<LegendEntry> {
    val type = document.chartType
    val cfg = document.config
    val data = document.data
    return when (type) {
        ChartType.PIE, ChartType.DONUT, ChartType.PIE_3D -> {
            val labels = ChartDataFormatter.extractCategories(data)
            val vals = data.rows.map { ChartDataFormatter.parseNumber(it.getOrNull(1), 0.0).coerceAtLeast(0.0) }
            val total = vals.sum().coerceAtLeast(1e-6)
            val colors = ChartDataFormatter.resolveSliceColors(labels, cfg, type)
            labels.mapIndexed { i, label ->
                val v = vals.getOrElse(i) { 0.0 }
                val pct = String.format(Locale.US, "%.0f%%", (v / total) * 100)
                val detail = when (cfg.legendFormat) {
                    LegendFormat.NAME -> ""
                    LegendFormat.NAME_VALUE -> ChartDataFormatter.formatValue(v, cfg.valuePrefix, cfg.valueSuffix)
                    LegendFormat.NAME_PERCENT -> pct
                    LegendFormat.COMPACT -> ""
                }
                LegendEntry(label, detail, colors.getOrElse(i) { 0xFF0B57D0 })
            }
        }
        ChartType.BUBBLE -> {
            val groups = ChartDataFormatter.extractBubbles(data).map { it.group }.distinct()
            val colors = ChartDataFormatter.resolveSeriesColors(groups, cfg, type)
            groups.mapIndexed { i, g ->
                val count = ChartDataFormatter.extractBubbles(data).count { it.group == g }
                val detail = when (cfg.legendFormat) {
                    LegendFormat.NAME_VALUE -> "$count items"
                    LegendFormat.NAME_PERCENT -> {
                        val total = ChartDataFormatter.extractBubbles(data).size.coerceAtLeast(1)
                        "${(count * 100) / total}%"
                    }
                    else -> ""
                }
                LegendEntry(g, detail, colors.getOrElse(i) { 0xFF0B57D0 })
            }
        }
        ChartType.CANDLESTICK -> listOf(
            LegendEntry("Bullish", if (cfg.legendFormat == LegendFormat.NAME_VALUE) "Close ≥ Open" else "", cfg.bullishColorHex),
            LegendEntry("Bearish", if (cfg.legendFormat == LegendFormat.NAME_VALUE) "Close < Open" else "", cfg.bearishColorHex),
        )
        ChartType.HISTOGRAM -> {
            val bins = ChartDataFormatter.buildHistogramBins(data, cfg.histogramBins)
            val total = bins.sumOf { it.count }
            val clr = cfg.seriesStyles.firstOrNull()?.colorHex ?: type.defaultPalette.first()
            listOf(
                LegendEntry(
                    label = data.headers.getOrNull(1) ?: "Frequency",
                    detail = if (cfg.legendFormat == LegendFormat.NAME_VALUE) "$total samples" else "",
                    colorHex = clr,
                ),
            )
        }
        ChartType.SCATTER -> {
            val clr = cfg.seriesStyles.firstOrNull()?.colorHex ?: type.defaultPalette.first()
            val pts = ChartDataFormatter.extractScatter(data)
            listOf(
                LegendEntry(
                    label = data.headers.getOrNull(2) ?: "Values",
                    detail = if (cfg.legendFormat == LegendFormat.NAME_VALUE) "${pts.size} pts" else "",
                    colorHex = clr,
                ),
            )
        }
        else -> {
            val names = ChartDataFormatter.extractSeriesNames(data)
            val series = ChartDataFormatter.extractNumericSeries(data)
            val colors = ChartDataFormatter.resolveSeriesColors(names, cfg, type)
            val grandTotal = series.flatten().sum().coerceAtLeast(1e-6)
            names.mapIndexed { i, name ->
                val sum = series.getOrNull(i)?.sum() ?: 0.0
                val detail = when (cfg.legendFormat) {
                    LegendFormat.NAME -> ""
                    LegendFormat.NAME_VALUE -> ChartDataFormatter.formatValue(sum, cfg.valuePrefix, cfg.valueSuffix)
                    LegendFormat.NAME_PERCENT -> "${((sum / grandTotal) * 100).toInt()}%"
                    LegendFormat.COMPACT -> ""
                }
                LegendEntry(name, detail, colors.getOrElse(i) { 0xFF0B57D0 })
            }
        }
    }
}

@Composable
fun InteractiveChartView(
    document: ChartDocument,
    modifier: Modifier = Modifier,
    chartHeight: Dp = 260.dp,
    mini: Boolean = false,
    showHeader: Boolean = !mini,
    animateKey: Any = document.chartType,
) {
    val cfg = document.config
    val chartBg = cfg.backgroundColorHex?.let { Color(it) } ?: MaterialTheme.colorScheme.surfaceContainerLowest
    val isDarkBg = remember(chartBg) {
        (0.299f * chartBg.red + 0.587f * chartBg.green + 0.114f * chartBg.blue) < 0.45f
    }
    val labelColor = if (isDarkBg) Color(0xFFE2E2E6) else Color(0xFF3C4043)
    val gridColor = if (isDarkBg) Color(0xFF5F6368) else Color(0xFF9AA0A6)

    val animProgress = remember(animateKey, document.data) { Animatable(if (mini) 1f else 0f) }
    LaunchedEffect(animateKey, document.data) {
        if (!mini) {
            animProgress.snapTo(0.05f)
            animProgress.animateTo(1f, tween(durationMillis = 520, easing = FastOutSlowInEasing))
        } else {
            animProgress.snapTo(1f)
        }
    }

    var selectedIndex by remember(document.id, document.chartType) { mutableStateOf<Int?>(null) }
    var tooltip by remember(document.id, document.chartType) { mutableStateOf<TooltipInfo?>(null) }

    val legendEntries = remember(document) { buildLegendEntries(document) }
    val showLegend = !mini && cfg.legendPosition != LegendPosition.HIDDEN && legendEntries.isNotEmpty()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (mini) Modifier else Modifier.semantics {
                    contentDescription = "${cfg.title}, ${document.chartType.displayName}"
                },
            ),
    ) {
        if (showHeader && (cfg.title.isNotBlank() || cfg.subtitle.isNotBlank())) {
            Column(modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)) {
                if (cfg.title.isNotBlank()) {
                    Text(
                        text = cfg.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = labelColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (cfg.subtitle.isNotBlank()) {
                    Text(
                        text = cfg.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = labelColor.copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
        }

        if (showLegend && (cfg.legendPosition == LegendPosition.TOP || cfg.legendPosition == LegendPosition.INLINE)) {
            ChartLegendFlow(
                entries = legendEntries,
                compact = cfg.legendFormat == LegendFormat.COMPACT || cfg.legendPosition == LegendPosition.INLINE,
                textColor = labelColor,
                modifier = Modifier.padding(bottom = 8.dp),
            )
        }

        if (showLegend && (cfg.legendPosition == LegendPosition.LEFT || cfg.legendPosition == LegendPosition.RIGHT)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(chartHeight),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (cfg.legendPosition == LegendPosition.LEFT) {
                    ChartLegendColumn(
                        entries = legendEntries,
                        compact = cfg.legendFormat == LegendFormat.COMPACT,
                        textColor = labelColor,
                        modifier = Modifier
                            .widthIn(max = 112.dp)
                            .padding(end = 8.dp),
                    )
                }
                ChartPlotBox(
                    document = document,
                    progress = animProgress.value,
                    gridColor = gridColor,
                    labelColor = labelColor,
                    surfaceColor = chartBg,
                    selectedIndex = selectedIndex,
                    tooltip = tooltip,
                    mini = mini,
                    onSelect = { idx, tip ->
                        selectedIndex = idx
                        tooltip = tip
                    },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                )
                if (cfg.legendPosition == LegendPosition.RIGHT) {
                    ChartLegendColumn(
                        entries = legendEntries,
                        compact = cfg.legendFormat == LegendFormat.COMPACT,
                        textColor = labelColor,
                        modifier = Modifier
                            .widthIn(max = 116.dp)
                            .padding(start = 8.dp),
                    )
                }
            }
        } else {
            ChartPlotBox(
                document = document,
                progress = animProgress.value,
                gridColor = gridColor,
                labelColor = labelColor,
                surfaceColor = chartBg,
                selectedIndex = selectedIndex,
                tooltip = tooltip,
                mini = mini,
                onSelect = { idx, tip ->
                    selectedIndex = idx
                    tooltip = tip
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(chartHeight),
            )
        }

        if (showLegend && cfg.legendPosition == LegendPosition.BOTTOM) {
            ChartLegendFlow(
                entries = legendEntries,
                compact = cfg.legendFormat == LegendFormat.COMPACT,
                textColor = labelColor,
                modifier = Modifier.padding(top = 10.dp),
            )
        }

        if (!mini && (cfg.xAxisTitle.isNotBlank() || cfg.yAxisTitle.isNotBlank())) {
            val isHorizontal = document.chartType == ChartType.BAR || document.chartType == ChartType.STACKED_BAR
            val axisCaption = buildString {
                if (cfg.xAxisTitle.isNotBlank()) append("X: ${cfg.xAxisTitle}")
                if (cfg.xAxisTitle.isNotBlank() && cfg.yAxisTitle.isNotBlank()) append("  ·  ")
                if (cfg.yAxisTitle.isNotBlank()) append("Y: ${cfg.yAxisTitle}")
                if (isHorizontal) append(" (horizontal)")
            }
            Text(
                text = axisCaption,
                style = MaterialTheme.typography.labelSmall,
                color = labelColor.copy(alpha = 0.56f),
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(top = 4.dp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ChartPlotBox(
    document: ChartDocument,
    progress: Float,
    gridColor: Color,
    labelColor: Color,
    surfaceColor: Color,
    selectedIndex: Int?,
    tooltip: TooltipInfo?,
    mini: Boolean,
    onSelect: (Int?, TooltipInfo?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val labelSizePx = with(density) { (if (mini) 8.sp else 10.5.sp).toPx() }
    val type = document.chartType
    val cfg = document.config
    val data = document.data

    val resolvedColors = remember(document) {
        when (type) {
            ChartType.PIE, ChartType.DONUT, ChartType.PIE_3D -> ChartDataFormatter.resolveSliceColors(
                ChartDataFormatter.extractCategories(data), cfg, type,
            )
            ChartType.BUBBLE -> ChartDataFormatter.resolveSeriesColors(
                ChartDataFormatter.extractBubbles(data).map { it.group }.distinct(), cfg, type,
            )
            else -> ChartDataFormatter.resolveSeriesColors(
                ChartDataFormatter.extractSeriesNames(data), cfg, type,
            )
        }
    }

    var latestPlot by remember { mutableStateOf(ChartPlotArea(0f, 0f, 100f, 100f)) }

    fun handlePointer(offset: Offset) {
        if (mini) return
        val plot = latestPlot
        val hit = computeChartTooltip(type, data, cfg, resolvedColors, offset, plot)
        onSelect(hit.first, hit.second)
    }

    Box(modifier = modifier) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .testTag(if (mini) "mini_chart_${document.id}" else "chart_canvas_${type.name.lowercase()}")
                .then(
                    if (mini) Modifier else Modifier
                        .pointerInput(document) {
                            detectTapGestures { offset ->
                                val hit = computeChartTooltip(type, data, cfg, resolvedColors, offset, latestPlot)
                                if (hit.first == selectedIndex && hit.first != null) {
                                    onSelect(null, null)
                                } else {
                                    onSelect(hit.first, hit.second)
                                }
                            }
                        }
                        .pointerInput(document) {
                            detectHorizontalDragGestures(
                                onDragEnd = {},
                                onHorizontalDrag = { change, _ ->
                                    change.consume()
                                    handlePointer(change.position)
                                },
                            )
                        },
                ),
        ) {
            val isRadial = type == ChartType.PIE || type == ChartType.DONUT || type == ChartType.PIE_3D
            val isHorizontal = type == ChartType.BAR || type == ChartType.STACKED_BAR
            val padLeft = when {
                mini -> 6f
                isRadial -> 12f
                isHorizontal -> with(density) { 64.dp.toPx() }
                else -> with(density) { 46.dp.toPx() }
            }
            val padBottom = when {
                mini -> 6f
                isRadial -> 12f
                else -> with(density) { 28.dp.toPx() }
            }
            val padTop = if (mini) 6f else with(density) { 14.dp.toPx() }
            val padRight = if (mini) 6f else with(density) { 14.dp.toPx() }

            val plot = ChartPlotArea(
                left = padLeft,
                top = padTop,
                right = (size.width - padRight).coerceAtLeast(padLeft + 10f),
                bottom = (size.height - padBottom).coerceAtLeast(padTop + 10f),
            )
            latestPlot = plot

            when (type) {
                ChartType.LINE -> drawLineOrAreaChart(
                    plot, data, cfg, resolvedColors, smooth = false, filledArea = false, stacked = false,
                    progress, gridColor, labelColor, surfaceColor, selectedIndex, mini, labelSizePx,
                )
                ChartType.SMOOTH_LINE -> drawLineOrAreaChart(
                    plot, data, cfg, resolvedColors, smooth = true, filledArea = false, stacked = false,
                    progress, gridColor, labelColor, surfaceColor, selectedIndex, mini, labelSizePx,
                )
                ChartType.AREA -> drawLineOrAreaChart(
                    plot, data, cfg, resolvedColors, smooth = true, filledArea = true, stacked = false,
                    progress, gridColor, labelColor, surfaceColor, selectedIndex, mini, labelSizePx,
                )
                ChartType.STACKED_AREA -> drawLineOrAreaChart(
                    plot, data, cfg, resolvedColors, smooth = true, filledArea = true, stacked = true,
                    progress, gridColor, labelColor, surfaceColor, selectedIndex, mini, labelSizePx,
                )
                ChartType.COMBO -> drawComboChart(
                    plot, data, cfg, resolvedColors, progress, gridColor, labelColor, surfaceColor,
                    selectedIndex, mini, labelSizePx,
                )
                ChartType.SHAPED_AREA -> drawShapedAreaChart(
                    plot, data, cfg, resolvedColors, progress, gridColor, labelColor, selectedIndex, mini, labelSizePx,
                )
                ChartType.PIE_3D -> draw3DPieChart(
                    plot, data, cfg, resolvedColors, progress, labelColor, selectedIndex, mini, labelSizePx,
                )
                ChartType.COLUMN -> drawColumnChart(
                    plot, data, cfg, resolvedColors, stacked = false, progress, gridColor, labelColor,
                    selectedIndex, mini, labelSizePx,
                )
                ChartType.STACKED_COLUMN -> drawColumnChart(
                    plot, data, cfg, resolvedColors, stacked = true, progress, gridColor, labelColor,
                    selectedIndex, mini, labelSizePx,
                )
                ChartType.BAR -> drawBarChart(
                    plot, data, cfg, resolvedColors, stacked = false, progress, gridColor, labelColor,
                    selectedIndex, mini, labelSizePx,
                )
                ChartType.STACKED_BAR -> drawBarChart(
                    plot, data, cfg, resolvedColors, stacked = true, progress, gridColor, labelColor,
                    selectedIndex, mini, labelSizePx,
                )
                ChartType.HISTOGRAM -> drawHistogramChart(
                    plot, data, cfg, resolvedColors, progress, gridColor, labelColor, selectedIndex, mini, labelSizePx,
                )
                ChartType.PIE -> drawPieOrDonutChart(
                    plot, data, cfg, resolvedColors, isDonut = false, progress, labelColor, surfaceColor,
                    selectedIndex, mini, labelSizePx,
                )
                ChartType.DONUT -> drawPieOrDonutChart(
                    plot, data, cfg, resolvedColors, isDonut = true, progress, labelColor, surfaceColor,
                    selectedIndex, mini, labelSizePx,
                )
                ChartType.SCATTER -> drawScatterChart(
                    plot, data, cfg, resolvedColors, progress, gridColor, labelColor, surfaceColor,
                    selectedIndex, mini, labelSizePx,
                )
                ChartType.BUBBLE -> drawBubbleChart(
                    plot, data, cfg, resolvedColors, progress, gridColor, labelColor, selectedIndex, mini, labelSizePx,
                )
                ChartType.CANDLESTICK -> drawCandlestickChart(
                    plot, data, cfg, progress, gridColor, labelColor, selectedIndex, mini, labelSizePx,
                )
            }
        }

        // Interactive Tooltip Overlay anchored cleanly inside container bounds
        AnimatedVisibility(
            visible = !mini && tooltip != null,
            enter = fadeIn() + scaleIn(initialScale = 0.9f),
            exit = fadeOut() + scaleOut(targetScale = 0.92f),
            modifier = Modifier
                .align(
                    when {
                        (tooltip?.anchorXFraction ?: 0.5f) < 0.35f -> Alignment.TopStart
                        (tooltip?.anchorXFraction ?: 0.5f) > 0.65f -> Alignment.TopEnd
                        else -> Alignment.TopCenter
                    },
                )
                .padding(horizontal = 8.dp, vertical = 4.dp),
        ) {
            tooltip?.let { tip ->
                TooltipCard(tip)
            }
        }
    }
}

private fun computeChartTooltip(
    type: ChartType,
    data: ChartDataTable,
    cfg: ChartConfig,
    colors: List<Long>,
    offset: Offset,
    plot: ChartPlotArea,
): Pair<Int?, TooltipInfo?> {
    return when (type) {
        ChartType.LINE, ChartType.SMOOTH_LINE, ChartType.AREA, ChartType.SHAPED_AREA -> {
            val count = ChartDataFormatter.extractCategories(data).size
            val idx = nearestCategoryIndex(offset.x, plot, count, pointMode = true)
            idx to buildCategoryTooltip(data, cfg, colors, idx, pointMode = true)
        }
        ChartType.STACKED_AREA -> {
            val count = ChartDataFormatter.extractCategories(data).size
            val idx = nearestCategoryIndex(offset.x, plot, count, pointMode = true)
            idx to buildCategoryTooltip(data, cfg, colors, idx, pointMode = true, showTotal = true)
        }
        ChartType.COMBO, ChartType.COLUMN -> {
            val count = ChartDataFormatter.extractCategories(data).size
            val idx = nearestCategoryIndex(offset.x, plot, count, pointMode = false)
            idx to buildCategoryTooltip(data, cfg, colors, idx, pointMode = false)
        }
        ChartType.STACKED_COLUMN -> {
            val count = ChartDataFormatter.extractCategories(data).size
            val idx = nearestCategoryIndex(offset.x, plot, count, pointMode = false)
            idx to buildCategoryTooltip(data, cfg, colors, idx, pointMode = false, showTotal = true)
        }
        ChartType.BAR, ChartType.STACKED_BAR -> {
            val count = ChartDataFormatter.extractCategories(data).size.coerceAtLeast(1)
            val frac = ((offset.y - plot.top) / plot.height).coerceIn(0f, 1f)
            val idx = (frac * count).toInt().coerceIn(0, count - 1)
            idx to buildCategoryTooltip(data, cfg, colors, idx, pointMode = false, showTotal = type == ChartType.STACKED_BAR)
        }
        ChartType.HISTOGRAM -> {
            val bins = ChartDataFormatter.buildHistogramBins(data, cfg.histogramBins)
            val idx = nearestCategoryIndex(offset.x, plot, bins.size, pointMode = false)
            idx to buildHistogramTooltip(data, cfg, colors, idx)
        }
        ChartType.PIE, ChartType.DONUT -> {
            val idx = hitTestPieSlice(offset, plot, data)
            idx to (idx?.let { buildPieTooltip(data, cfg, colors, it) })
        }
        ChartType.PIE_3D -> {
            val idx = hitTest3DPieSlice(offset, plot, data, cfg)
            idx to (idx?.let { buildPieTooltip(data, cfg, colors, it) })
        }
        ChartType.SCATTER -> {
            val idx = hitTestScatterPoint(offset, plot, data)
            val pt = idx?.let { ChartDataFormatter.extractScatter(data).getOrNull(it) }
            val tip = pt?.let {
                TooltipInfo(
                    title = it.label,
                    lines = listOf(
                        TooltipLine(data.headers.getOrNull(1) ?: "X", ChartDataFormatter.formatCompact(it.x), colors.firstOrNull() ?: 0xFF0B57D0),
                        TooltipLine(data.headers.getOrNull(2) ?: "Y", ChartDataFormatter.formatCompact(it.y), 0xFF34A853),
                    ),
                    anchorXFraction = ((offset.x - plot.left) / plot.width).coerceIn(0f, 1f),
                    anchorYFraction = 0.2f,
                )
            }
            idx to tip
        }
        ChartType.BUBBLE -> {
            val idx = hitTestBubblePoint(offset, plot, data)
            val b = idx?.let { ChartDataFormatter.extractBubbles(data).getOrNull(it) }
            val groups = ChartDataFormatter.extractBubbles(data).map { it.group }.distinct()
            val tip = b?.let {
                val gClr = colors.getOrElse(groups.indexOf(it.group).coerceAtLeast(0)) { 0xFF0B57D0 }
                TooltipInfo(
                    title = "${it.label} · ${it.group}",
                    lines = listOf(
                        TooltipLine(data.headers.getOrNull(1) ?: "X", ChartDataFormatter.formatCompact(it.x), gClr),
                        TooltipLine(data.headers.getOrNull(2) ?: "Y", ChartDataFormatter.formatCompact(it.y), gClr),
                        TooltipLine(data.headers.getOrNull(3) ?: "Size", ChartDataFormatter.formatCompact(it.size), 0xFF5F6368),
                    ),
                    anchorXFraction = ((offset.x - plot.left) / plot.width).coerceIn(0f, 1f),
                    anchorYFraction = 0.2f,
                )
            }
            idx to tip
        }
        ChartType.CANDLESTICK -> {
            val count = ChartDataFormatter.extractOhlc(data).size
            val idx = nearestCategoryIndex(offset.x, plot, count, pointMode = false)
            idx to buildOhlcTooltip(data, cfg, idx)
        }
    }
}

@Composable
private fun TooltipCard(tooltip: TooltipInfo) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.94f),
        tonalElevation = 6.dp,
        shadowElevation = 6.dp,
        modifier = Modifier
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f), RoundedCornerShape(14.dp)),
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text(
                text = tooltip.title,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.inverseOnSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(3.dp))
            tooltip.lines.forEach { line ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(vertical = 1.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(Color(line.colorHex)),
                    )
                    Text(
                        text = line.label,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.inverseOnSurface.copy(alpha = 0.8f),
                        maxLines = 1,
                    )
                    Text(
                        text = line.value,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.inverseOnSurface,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChartLegendFlow(
    entries: List<LegendEntry>,
    compact: Boolean,
    textColor: Color,
    modifier: Modifier = Modifier,
) {
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(if (compact) 10.dp else 14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        entries.forEach { entry ->
            LegendItem(entry, compact, textColor)
        }
    }
}

@Composable
private fun ChartLegendColumn(
    entries: List<LegendEntry>,
    compact: Boolean,
    textColor: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        entries.take(7).forEach { entry ->
            LegendItem(entry, compact, textColor)
        }
    }
}

@Composable
private fun LegendItem(entry: LegendEntry, compact: Boolean, textColor: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(if (compact) 8.dp else 10.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(Color(entry.colorHex)),
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = if (entry.detail.isNotBlank()) "${entry.label} (${entry.detail})" else entry.label,
            style = MaterialTheme.typography.labelSmall,
            color = textColor.copy(alpha = 0.86f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
