package com.example.ui.charts

import android.graphics.Paint
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import com.example.data.ChartDataFormatter
import com.example.model.ChartConfig
import com.example.model.ChartDataTable
import com.example.model.ShapedAreaMode
import com.example.model.TooltipInfo
import com.example.model.TooltipLine
import kotlin.math.max

fun DrawScope.drawLineOrAreaChart(
    plot: ChartPlotArea,
    data: ChartDataTable,
    config: ChartConfig,
    colors: List<Long>,
    smooth: Boolean,
    filledArea: Boolean,
    stacked: Boolean,
    progress: Float,
    gridColor: Color,
    labelColor: Color,
    surfaceColor: Color,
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
        else (0 until n).maxOfOrNull { idx -> series.sumOf { it.getOrNull(idx)?.coerceAtLeast(0.0) ?: 0.0 } } ?: 10.0
    } else {
        series.flatten().maxOrNull()?.coerceAtLeast(1.0) ?: 10.0
    }
    val rawMin = if (stacked) 0.0 else (series.flatten().minOrNull()?.coerceAtMost(0.0) ?: 0.0)
    val maxVal = if (stacked && config.normalizeStacked) 100.0 else ChartDataFormatter.niceMax(rawMax)
    val minVal = rawMin
    val span = (maxVal - minVal).coerceAtLeast(1e-6)

    if (!mini) {
        drawHorizontalGrid(
            plot = plot,
            minVal = minVal,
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
        drawXAxisCategories(plot, categories, labelColor, labelSizePx, pointMode = true)
    }

    fun xFor(i: Int): Float = if (n == 1) plot.left + plot.width / 2f
    else plot.left + plot.width * (i.toFloat() / (n - 1))

    fun yFor(v: Double): Float {
        val norm = ((v - minVal) / span).toFloat().coerceIn(0f, 1f)
        return plot.bottom - norm * plot.height
    }

    clipRect(
        left = plot.left - 8f,
        top = plot.top - 18f,
        right = plot.left + plot.width * progress + 12f,
        bottom = plot.bottom + 8f,
    ) {
        if (stacked) {
            val cumulative = Array(series.size) { DoubleArray(n) }
            for (i in 0 until n) {
                val total = if (config.normalizeStacked) {
                    series.sumOf { (it.getOrNull(i) ?: 0.0).coerceAtLeast(0.0) }.coerceAtLeast(1e-6)
                } else 1.0
                var acc = 0.0
                for (s in series.indices) {
                    val v = (series[s].getOrNull(i) ?: 0.0).coerceAtLeast(0.0)
                    acc += if (config.normalizeStacked) (v / total) * 100.0 else v
                    cumulative[s][i] = acc
                }
            }

            // Draw back-to-front so lower bands sit cleanly over higher fills
            for (s in series.indices.reversed()) {
                val color = Color(colors[s % colors.size])
                val topPts = (0 until n).map { i -> Offset(xFor(i), yFor(cumulative[s][i])) }
                val basePts = (0 until n).map { i ->
                    val b = if (s == 0) 0.0 else cumulative[s - 1][i]
                    Offset(xFor(i), yFor(b))
                }
                val topPath = if (smooth) buildSmoothPath(topPts, config.smoothTension) else buildPolylinePath(topPts)
                val fillPath = Path().apply {
                    addPath(topPath)
                    for (i in basePts.indices.reversed()) {
                        lineTo(basePts[i].x, basePts[i].y)
                    }
                    close()
                }
                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(color.copy(alpha = 0.72f), color.copy(alpha = 0.30f)),
                        startY = plot.top,
                        endY = plot.bottom,
                    ),
                )
                drawPath(
                    path = topPath,
                    color = color,
                    style = Stroke(width = if (mini) 2.2f else 3.2f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
                if (!mini && config.showMarkers) {
                    topPts.forEachIndexed { idx, pt ->
                        val active = selectedIndex == idx
                        drawCircle(surfaceColor, if (active) 7f else 4.2f, pt)
                        drawCircle(color, if (active) 5f else 3f, pt)
                    }
                }
            }
        } else {
            series.forEachIndexed { sIdx, values ->
                val color = Color(colors[sIdx % colors.size])
                val pts = values.mapIndexed { i, v -> Offset(xFor(i), yFor(v)) }
                val path = if (smooth || (filledArea && config.smoothTension > 0.05f)) {
                    buildSmoothPath(pts, config.smoothTension)
                } else {
                    buildPolylinePath(pts)
                }

                if (filledArea && pts.isNotEmpty()) {
                    val areaPath = Path().apply {
                        addPath(path)
                        lineTo(pts.last().x, plot.bottom)
                        lineTo(pts.first().x, plot.bottom)
                        close()
                    }
                    drawPath(
                        path = areaPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(color.copy(alpha = 0.38f), color.copy(alpha = 0.03f)),
                            startY = plot.top,
                            endY = plot.bottom,
                        ),
                    )
                }

                drawPath(
                    path = path,
                    color = color,
                    style = Stroke(
                        width = if (mini) 2.4f else 4f,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                    ),
                )

                if (!mini && config.showMarkers) {
                    pts.forEachIndexed { idx, pt ->
                        val active = selectedIndex == idx
                        drawCircle(surfaceColor, radius = if (active) 8.5f else 5f, center = pt)
                        drawCircle(color, radius = if (active) 6f else 3.4f, center = pt)
                    }
                }
                if (!mini && config.showDataLabels && sIdx == 0) {
                    val paint = createTextPaint(labelColor, labelSizePx * 0.9f, Paint.Align.CENTER, bold = true)
                    pts.forEachIndexed { idx, pt ->
                        val txt = ChartDataFormatter.formatValue(values[idx], config.valuePrefix, config.valueSuffix)
                        drawCanvasText(txt, pt.x, pt.y - 10f, paint)
                    }
                }
            }
        }
    }

    if (!mini && selectedIndex != null && selectedIndex in 0 until n) {
        val sx = xFor(selectedIndex)
        drawLine(
            color = labelColor.copy(alpha = 0.45f),
            start = Offset(sx, plot.top),
            end = Offset(sx, plot.bottom),
            strokeWidth = 2f,
        )
    }
}

fun DrawScope.drawComboChart(
    plot: ChartPlotArea,
    data: ChartDataTable,
    config: ChartConfig,
    colors: List<Long>,
    progress: Float,
    gridColor: Color,
    labelColor: Color,
    surfaceColor: Color,
    selectedIndex: Int?,
    mini: Boolean,
    labelSizePx: Float,
) {
    val categories = ChartDataFormatter.extractCategories(data)
    val series = ChartDataFormatter.extractNumericSeries(data)
    if (categories.isEmpty() || series.isEmpty()) return
    val n = categories.size

    val maxVal = ChartDataFormatter.niceMax(series.flatten().maxOrNull()?.coerceAtLeast(1.0) ?: 10.0)
    if (!mini) {
        drawHorizontalGrid(
            plot = plot,
            minVal = 0.0,
            maxVal = maxVal,
            steps = config.gridLinesCount,
            gridColor = gridColor,
            labelColor = labelColor,
            showGridLines = config.showGridLines,
            formatLabel = { ChartDataFormatter.formatValue(it, config.valuePrefix, config.valueSuffix) },
            labelSizePx = labelSizePx,
        )
        drawXAxisCategories(plot, categories, labelColor, labelSizePx, pointMode = false)
    }

    // Decide which series are bars vs lines (last series is line by default)
    val isLine = series.indices.map { idx ->
        config.seriesStyles.getOrNull(idx)?.isLineInCombo
            ?: (idx == series.lastIndex && series.size > 1)
    }
    val barIndices = series.indices.filter { !isLine[it] }.ifEmpty { listOf(0) }
    val lineIndices = series.indices.filter { isLine[it] }

    val slotWidth = plot.width / n
    val barGroupWidth = slotWidth * 0.66f
    val singleBarWidth = (barGroupWidth / barIndices.size).coerceAtLeast(4f)

    for (i in 0 until n) {
        val groupLeft = plot.left + i * slotWidth + (slotWidth - barGroupWidth) * 0.5f
        if (!mini && selectedIndex == i) {
            drawRect(
                color = gridColor.copy(alpha = 0.16f),
                topLeft = Offset(plot.left + i * slotWidth, plot.top),
                size = Size(slotWidth, plot.height),
            )
        }
        barIndices.forEachIndexed { bi, sIdx ->
            val v = (series[sIdx].getOrNull(i) ?: 0.0).coerceAtLeast(0.0)
            val h = ((v / maxVal).toFloat() * plot.height * progress).coerceAtLeast(0f)
            val top = plot.bottom - h
            val color = Color(colors[sIdx % colors.size])
            val radius = (config.cornerRadiusDp * 0.9f).coerceAtMost(singleBarWidth / 2f)
            drawRoundRect(
                color = color,
                topLeft = Offset(groupLeft + bi * singleBarWidth + 2f, top),
                size = Size((singleBarWidth - 4f).coerceAtLeast(2f), h),
                cornerRadius = CornerRadius(radius, radius),
            )
        }
    }

    lineIndices.forEach { sIdx ->
        val color = Color(colors[sIdx % colors.size])
        val pts = (0 until n).map { i ->
            val v = (series[sIdx].getOrNull(i) ?: 0.0).coerceAtLeast(0.0)
            val x = plot.left + (i + 0.5f) * slotWidth
            val y = plot.bottom - (v / maxVal).toFloat() * plot.height
            Offset(x, y)
        }
        val path = buildSmoothPath(pts, 0.35f)
        clipRect(
            left = plot.left,
            top = plot.top - 12f,
            right = plot.left + plot.width * progress + 12f,
            bottom = plot.bottom,
        ) {
            drawPath(path, color, style = Stroke(width = if (mini) 2.5f else 4.2f, cap = StrokeCap.Round))
            if (!mini) {
                pts.forEachIndexed { idx, pt ->
                    val active = selectedIndex == idx
                    drawCircle(surfaceColor, if (active) 8f else 5f, pt)
                    drawCircle(color, if (active) 5.5f else 3.2f, pt)
                }
            }
        }
    }
}

/**
 * Shaped area chart supporting sculpted Streamgraph, Stepped Area, and tapered Ribbon bands.
 */
fun DrawScope.drawShapedAreaChart(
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
    val categories = ChartDataFormatter.extractCategories(data)
    val series = ChartDataFormatter.extractNumericSeries(data)
    if (categories.isEmpty() || series.isEmpty()) return
    val n = categories.size
    val totals = (0 until n).map { i -> series.sumOf { (it.getOrNull(i) ?: 0.0).coerceAtLeast(0.0) } }
    val maxTotal = (totals.maxOrNull() ?: 10.0).coerceAtLeast(1.0)

    if (!mini) {
        if (config.showGridLines) {
            val steps = 4
            for (k in 0..steps) {
                val y = plot.bottom - plot.height * (k.toFloat() / steps)
                drawLine(gridColor.copy(alpha = 0.25f), Offset(plot.left, y), Offset(plot.right, y), 1f)
            }
        }
        drawXAxisCategories(plot, categories, labelColor, labelSizePx, pointMode = true)
    }

    fun xFor(i: Int): Float = if (n == 1) plot.left + plot.width / 2f
    else plot.left + plot.width * (i.toFloat() / (n - 1))

    clipRect(
        left = plot.left - 8f,
        top = plot.top - 12f,
        right = plot.left + plot.width * progress + 8f,
        bottom = plot.bottom + 8f,
    ) {
        when (config.shapedAreaMode) {
            ShapedAreaMode.STEPPED -> {
                val cumulative = Array(series.size) { DoubleArray(n) }
                for (i in 0 until n) {
                    var acc = 0.0
                    for (s in series.indices) {
                        acc += (series[s].getOrNull(i) ?: 0.0).coerceAtLeast(0.0)
                        cumulative[s][i] = acc
                    }
                }
                val niceMax = ChartDataFormatter.niceMax(maxTotal)
                for (s in series.indices.reversed()) {
                    val color = Color(colors[s % colors.size])
                    val topPts = (0 until n).map { i ->
                        Offset(xFor(i), plot.bottom - (cumulative[s][i] / niceMax).toFloat() * plot.height)
                    }
                    val stepPath = buildSteppedPath(topPts)
                    val fillPath = Path().apply {
                        addPath(stepPath)
                        lineTo(topPts.last().x, plot.bottom)
                        lineTo(topPts.first().x, plot.bottom)
                        close()
                    }
                    drawPath(
                        fillPath,
                        Brush.verticalGradient(listOf(color.copy(alpha = 0.80f), color.copy(alpha = 0.42f)), plot.top, plot.bottom),
                    )
                    drawPath(stepPath, color.darken(0.18f), style = Stroke(width = if (mini) 1.5f else 2.6f))
                }
            }
            ShapedAreaMode.STREAM, ShapedAreaMode.RIBBON -> {
                val centerY = plot.top + plot.height * 0.5f
                val maxBandHeight = plot.height * 0.86f
                val isRibbon = config.shapedAreaMode == ShapedAreaMode.RIBBON
                for (s in series.indices) {
                    val color = Color(colors[s % colors.size])
                    val upperPts = mutableListOf<Offset>()
                    val lowerPts = mutableListOf<Offset>()
                    for (i in 0 until n) {
                        val total = totals[i].coerceAtLeast(1e-6)
                        val startSum = (0 until s).sumOf { (series[it].getOrNull(i) ?: 0.0).coerceAtLeast(0.0) }
                        val valS = (series[s].getOrNull(i) ?: 0.0).coerceAtLeast(0.0)
                        val scale = if (isRibbon) {
                            (total / maxTotal).toFloat().coerceIn(0.32f, 1f)
                        } else {
                            (total / maxTotal).toFloat()
                        }
                        val bandH = maxBandHeight * scale
                        val yBase = centerY + bandH * 0.5f
                        val y0 = yBase - (startSum / total).toFloat() * bandH
                        val y1 = yBase - ((startSum + valS) / total).toFloat() * bandH
                        upperPts.add(Offset(xFor(i), y1))
                        lowerPts.add(Offset(xFor(i), y0))
                    }
                    val upperPath = buildSmoothPath(upperPts, 0.48f)
                    val lowerRevPath = buildSmoothPath(lowerPts.reversed(), 0.48f)
                    val shapePath = Path().apply {
                        addPath(upperPath)
                        lineTo(lowerPts.last().x, lowerPts.last().y)
                        addPath(lowerRevPath)
                        close()
                    }
                    drawPath(
                        shapePath,
                        Brush.horizontalGradient(
                            colors = listOf(color.copy(alpha = 0.86f), color.lighten(0.12f).copy(alpha = 0.78f)),
                            startX = plot.left,
                            endX = plot.right,
                        ),
                    )
                    drawPath(upperPath, color.darken(0.16f).copy(alpha = 0.7f), style = Stroke(width = if (mini) 1f else 1.8f))
                }
            }
        }
    }

    if (!mini && selectedIndex != null && selectedIndex in 0 until n) {
        val sx = xFor(selectedIndex)
        drawLine(labelColor.copy(alpha = 0.55f), Offset(sx, plot.top), Offset(sx, plot.bottom), 2.2f)
    }
}

fun buildCategoryTooltip(
    data: ChartDataTable,
    config: ChartConfig,
    colors: List<Long>,
    index: Int,
    pointMode: Boolean,
    showTotal: Boolean = false,
): TooltipInfo? {
    val categories = ChartDataFormatter.extractCategories(data)
    if (index !in categories.indices) return null
    val names = ChartDataFormatter.extractSeriesNames(data)
    val series = ChartDataFormatter.extractNumericSeries(data)
    val lines = names.mapIndexed { sIdx, name ->
        val value = series.getOrNull(sIdx)?.getOrNull(index) ?: 0.0
        TooltipLine(
            label = name,
            value = ChartDataFormatter.formatValue(value, config.valuePrefix, config.valueSuffix),
            colorHex = colors.getOrElse(sIdx) { 0xFF0B57D0 },
        )
    }.toMutableList()
    if (showTotal && series.size > 1) {
        val total = series.sumOf { it.getOrNull(index) ?: 0.0 }
        lines.add(
            TooltipLine(
                label = "Total",
                value = ChartDataFormatter.formatValue(total, config.valuePrefix, config.valueSuffix),
                colorHex = 0xFF444746,
            ),
        )
    }
    val xFrac = if (pointMode) {
        if (categories.size <= 1) 0.5f else index.toFloat() / (categories.size - 1)
    } else {
        (index + 0.5f) / categories.size
    }
    return TooltipInfo(
        title = categories[index],
        lines = lines,
        anchorXFraction = xFrac,
        anchorYFraction = 0.25f,
    )
}
