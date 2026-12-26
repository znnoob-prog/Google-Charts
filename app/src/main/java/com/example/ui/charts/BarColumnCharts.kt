package com.example.ui.charts

import android.graphics.Paint
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.example.data.ChartDataFormatter
import com.example.model.ChartConfig
import com.example.model.ChartDataTable
import com.example.model.TooltipInfo
import com.example.model.TooltipLine

fun DrawScope.drawColumnChart(
    plot: ChartPlotArea,
    data: ChartDataTable,
    config: ChartConfig,
    colors: List<Long>,
    stacked: Boolean,
    progress: Float,
    gridColor: Color,
    labelColor: Color,
    selectedIndex: Int?,
    mini: Boolean,
    labelSizePx: Float,
) {
    val categories = ChartDataFormatter.extractCategories(data)
    val series = ChartDataFormatter.extractNumericSeries(data)
    if (categories.isEmpty() || series.isEmpty()) return
    val n = categories.size

    val rawMax = if (stacked) {
        if (config.normalizeStacked) 100.0
        else (0 until n).maxOfOrNull { i -> series.sumOf { (it.getOrNull(i) ?: 0.0).coerceAtLeast(0.0) } } ?: 10.0
    } else {
        series.flatten().maxOrNull()?.coerceAtLeast(1.0) ?: 10.0
    }
    val maxVal = if (stacked && config.normalizeStacked) 100.0 else ChartDataFormatter.niceMax(rawMax)

    if (!mini) {
        drawHorizontalGrid(
            plot = plot,
            minVal = 0.0,
            maxVal = maxVal,
            steps = config.gridLinesCount,
            gridColor = gridColor,
            labelColor = labelColor,
            showGridLines = config.showGridLines,
            formatLabel = {
                if (stacked && config.normalizeStacked) "${it.toInt()}%"
                else ChartDataFormatter.formatValue(it, config.valuePrefix, config.valueSuffix)
            },
            labelSizePx = labelSizePx,
        )
        drawXAxisCategories(plot, categories, labelColor, labelSizePx, pointMode = false)
    }

    val slotW = plot.width / n
    val groupW = slotW * if (stacked) 0.62f else 0.74f
    val labelPaint = createTextPaint(labelColor, labelSizePx * 0.85f, Paint.Align.CENTER, bold = true)

    for (i in 0 until n) {
        val groupLeft = plot.left + i * slotW + (slotW - groupW) * 0.5f
        if (!mini && selectedIndex == i) {
            drawRect(
                color = gridColor.copy(alpha = 0.16f),
                topLeft = Offset(plot.left + i * slotW, plot.top),
                size = Size(slotW, plot.height),
            )
        }
        if (stacked) {
            val total = if (config.normalizeStacked) {
                series.sumOf { (it.getOrNull(i) ?: 0.0).coerceAtLeast(0.0) }.coerceAtLeast(1e-6)
            } else 1.0
            var yCursor = plot.bottom
            var lastTop = plot.bottom
            series.forEachIndexed { sIdx, values ->
                val raw = (values.getOrNull(i) ?: 0.0).coerceAtLeast(0.0)
                val v = if (config.normalizeStacked) (raw / total) * 100.0 else raw
                val h = ((v / maxVal).toFloat() * plot.height * progress).coerceAtLeast(0f)
                val top = yCursor - h
                val color = Color(colors[sIdx % colors.size])
                val isTopSeg = sIdx == series.lastIndex
                val radius = if (isTopSeg) (config.cornerRadiusDp * 1.1f).coerceAtMost(groupW / 2f) else 0f
                drawRoundRect(
                    color = color,
                    topLeft = Offset(groupLeft, top),
                    size = Size(groupW, (h - if (isTopSeg) 0f else 1.5f).coerceAtLeast(1f)),
                    cornerRadius = CornerRadius(radius, radius),
                )
                yCursor = top
                lastTop = top
            }
            if (!mini && config.showDataLabels) {
                val sum = series.sumOf { (it.getOrNull(i) ?: 0.0).coerceAtLeast(0.0) }
                val txt = if (config.normalizeStacked) "100%" else ChartDataFormatter.formatValue(sum, config.valuePrefix, config.valueSuffix)
                drawCanvasText(txt, groupLeft + groupW / 2f, lastTop - 8f, labelPaint)
            }
        } else {
            val singleW = (groupW / series.size).coerceAtLeast(3f)
            val gap = if (series.size > 1) 3f else 0f
            series.forEachIndexed { sIdx, values ->
                val v = (values.getOrNull(i) ?: 0.0).coerceAtLeast(0.0)
                val h = ((v / maxVal).toFloat() * plot.height * progress).coerceAtLeast(0f)
                val top = plot.bottom - h
                val x = groupLeft + sIdx * singleW + gap * 0.5f
                val w = (singleW - gap).coerceAtLeast(2f)
                val color = Color(colors[sIdx % colors.size])
                val radius = (config.cornerRadiusDp * 1.0f).coerceAtMost(w / 2f)
                drawRoundRect(
                    color = color,
                    topLeft = Offset(x, top),
                    size = Size(w, h),
                    cornerRadius = CornerRadius(radius, radius),
                )
                if (!mini && config.showDataLabels && series.size <= 2) {
                    drawCanvasText(
                        ChartDataFormatter.formatValue(v, config.valuePrefix, config.valueSuffix),
                        x + w / 2f,
                        top - 6f,
                        labelPaint,
                    )
                }
            }
        }
    }
}

fun DrawScope.drawBarChart(
    plot: ChartPlotArea,
    data: ChartDataTable,
    config: ChartConfig,
    colors: List<Long>,
    stacked: Boolean,
    progress: Float,
    gridColor: Color,
    labelColor: Color,
    selectedIndex: Int?,
    mini: Boolean,
    labelSizePx: Float,
) {
    val categories = ChartDataFormatter.extractCategories(data)
    val series = ChartDataFormatter.extractNumericSeries(data)
    if (categories.isEmpty() || series.isEmpty()) return
    val n = categories.size

    val rawMax = if (stacked) {
        if (config.normalizeStacked) 100.0
        else (0 until n).maxOfOrNull { i -> series.sumOf { (it.getOrNull(i) ?: 0.0).coerceAtLeast(0.0) } } ?: 10.0
    } else {
        series.flatten().maxOrNull()?.coerceAtLeast(1.0) ?: 10.0
    }
    val maxVal = if (stacked && config.normalizeStacked) 100.0 else ChartDataFormatter.niceMax(rawMax)

    if (!mini) {
        val steps = config.gridLinesCount.coerceIn(2, 5)
        val xPaint = createTextPaint(labelColor, labelSizePx, Paint.Align.CENTER)
        for (k in 0..steps) {
            val frac = k.toFloat() / steps
            val x = plot.left + frac * plot.width
            if (config.showGridLines || k == 0) {
                drawLine(
                    color = gridColor.copy(alpha = if (k == 0) 0.7f else 0.35f),
                    start = Offset(x, plot.top),
                    end = Offset(x, plot.bottom),
                    strokeWidth = if (k == 0) 1.6f else 1f,
                )
            }
            val v = maxVal * frac
            val lbl = if (stacked && config.normalizeStacked) "${v.toInt()}%"
            else ChartDataFormatter.formatValue(v, config.valuePrefix, config.valueSuffix)
            drawCanvasText(lbl, x, plot.bottom + labelSizePx + 10f, xPaint)
        }
    }

    val slotH = plot.height / n
    val groupH = slotH * if (stacked) 0.64f else 0.72f
    val yPaint = createTextPaint(labelColor, labelSizePx, Paint.Align.RIGHT)

    for (i in 0 until n) {
        val groupTop = plot.top + i * slotH + (slotH - groupH) * 0.5f
        if (!mini) {
            if (selectedIndex == i) {
                drawRect(
                    color = gridColor.copy(alpha = 0.16f),
                    topLeft = Offset(plot.left, plot.top + i * slotH),
                    size = Size(plot.width, slotH),
                )
            }
            val short = if (categories[i].length > 9) categories[i].take(8) + "…" else categories[i]
            drawCanvasText(short, plot.left - 10f, groupTop + groupH / 2f + labelSizePx * 0.34f, yPaint)
        }

        if (stacked) {
            val total = if (config.normalizeStacked) {
                series.sumOf { (it.getOrNull(i) ?: 0.0).coerceAtLeast(0.0) }.coerceAtLeast(1e-6)
            } else 1.0
            var xCursor = plot.left
            series.forEachIndexed { sIdx, values ->
                val raw = (values.getOrNull(i) ?: 0.0).coerceAtLeast(0.0)
                val v = if (config.normalizeStacked) (raw / total) * 100.0 else raw
                val w = ((v / maxVal).toFloat() * plot.width * progress).coerceAtLeast(0f)
                val color = Color(colors[sIdx % colors.size])
                val radius = if (sIdx == series.lastIndex) (config.cornerRadiusDp * 0.9f).coerceAtMost(groupH / 2f) else 0f
                drawRoundRect(
                    color = color,
                    topLeft = Offset(xCursor, groupTop),
                    size = Size((w - if (sIdx == series.lastIndex) 0f else 1.5f).coerceAtLeast(1f), groupH),
                    cornerRadius = CornerRadius(radius, radius),
                )
                xCursor += w
            }
        } else {
            val singleH = (groupH / series.size).coerceAtLeast(3f)
            val gap = if (series.size > 1) 2.5f else 0f
            series.forEachIndexed { sIdx, values ->
                val v = (values.getOrNull(i) ?: 0.0).coerceAtLeast(0.0)
                val w = ((v / maxVal).toFloat() * plot.width * progress).coerceAtLeast(0f)
                val y = groupTop + sIdx * singleH + gap * 0.5f
                val h = (singleH - gap).coerceAtLeast(2f)
                val color = Color(colors[sIdx % colors.size])
                val radius = (config.cornerRadiusDp * 0.9f).coerceAtMost(h / 2f)
                drawRoundRect(
                    color = color,
                    topLeft = Offset(plot.left, y),
                    size = Size(w, h),
                    cornerRadius = CornerRadius(radius, radius),
                )
            }
        }
    }
}

fun DrawScope.drawHistogramChart(
    plot: ChartPlotArea,
    data: ChartDataTable,
    config: ChartConfig,
    colors: List<Long>,
    progress: Float,
    gridColor: Color,
    labelColor: Color,
    selectedIndex: Int?,
    mini: Boolean,
    labelSizePx: Float,
) {
    val bins = ChartDataFormatter.buildHistogramBins(data, config.histogramBins)
    if (bins.isEmpty()) return
    val maxCount = ChartDataFormatter.niceMax(bins.maxOf { it.count }.toDouble().coerceAtLeast(1.0))

    if (!mini) {
        drawHorizontalGrid(
            plot = plot,
            minVal = 0.0,
            maxVal = maxCount,
            steps = config.gridLinesCount,
            gridColor = gridColor,
            labelColor = labelColor,
            showGridLines = config.showGridLines,
            formatLabel = { it.toInt().toString() },
            labelSizePx = labelSizePx,
        )
    }

    val binW = plot.width / bins.size
    val baseColor = Color(colors.firstOrNull() ?: 0xFF0B57D0)
    val labelPaint = createTextPaint(labelColor, labelSizePx * 0.85f, Paint.Align.CENTER)
    val countPaint = createTextPaint(labelColor, labelSizePx * 0.82f, Paint.Align.CENTER, bold = true)

    bins.forEachIndexed { idx, bin ->
        val h = ((bin.count / maxCount).toFloat() * plot.height * progress).coerceAtLeast(0f)
        val x = plot.left + idx * binW
        val top = plot.bottom - h
        val active = !mini && selectedIndex == idx
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    if (active) baseColor.lighten(0.12f) else baseColor,
                    baseColor.copy(alpha = 0.78f),
                ),
                startY = top,
                endY = plot.bottom,
            ),
            topLeft = Offset(x + 1f, top),
            size = Size((binW - 2f).coerceAtLeast(2f), h),
            cornerRadius = CornerRadius(4f, 4f),
        )
        if (!mini && config.showDataLabels && bin.count > 0) {
            drawCanvasText(bin.count.toString(), x + binW / 2f, top - 6f, countPaint)
        }
        if (!mini && (idx % 2 == 0 || bins.size <= 6)) {
            drawCanvasText(
                ChartDataFormatter.formatCompact(bin.start),
                x,
                plot.bottom + labelSizePx + 10f,
                labelPaint,
            )
        }
    }
    if (!mini) {
        drawCanvasText(
            ChartDataFormatter.formatCompact(bins.last().end),
            plot.right,
            plot.bottom + labelSizePx + 10f,
            labelPaint,
        )
    }
}

fun buildHistogramTooltip(
    data: ChartDataTable,
    config: ChartConfig,
    colors: List<Long>,
    index: Int,
): TooltipInfo? {
    val bins = ChartDataFormatter.buildHistogramBins(data, config.histogramBins)
    val bin = bins.getOrNull(index) ?: return null
    val total = bins.sumOf { it.count }.coerceAtLeast(1)
    val pct = (bin.count * 100.0) / total
    return TooltipInfo(
        title = "Range ${bin.label}",
        lines = listOf(
            TooltipLine("Count", "${bin.count} samples", colors.firstOrNull() ?: 0xFF0B57D0),
            TooltipLine("Share", String.format(java.util.Locale.US, "%.1f%%", pct), 0xFF444746),
        ),
        anchorXFraction = (index + 0.5f) / bins.size,
        anchorYFraction = 0.25f,
    )
}
