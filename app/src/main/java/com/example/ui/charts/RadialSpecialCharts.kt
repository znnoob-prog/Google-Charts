package com.example.ui.charts

import android.graphics.Paint
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.example.data.ChartDataFormatter
import com.example.model.ChartConfig
import com.example.model.ChartDataTable
import com.example.model.TooltipInfo
import com.example.model.TooltipLine
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

fun DrawScope.drawPieOrDonutChart(
    plot: ChartPlotArea,
    data: ChartDataTable,
    config: ChartConfig,
    colors: List<Long>,
    isDonut: Boolean,
    progress: Float,
    labelColor: Color,
    surfaceColor: Color,
    selectedIndex: Int?,
    mini: Boolean,
    labelSizePx: Float,
) {
    val labels = ChartDataFormatter.extractCategories(data)
    val values = data.rows.map { ChartDataFormatter.parseNumber(it.getOrNull(1), 0.0).coerceAtLeast(0.0) }
    val total = values.sum().coerceAtLeast(1e-6)
    if (values.isEmpty()) return

    val diameter = min(plot.width, plot.height) * if (mini) 0.9f else 0.86f
    val radius = diameter * 0.5f
    val center = Offset(plot.left + plot.width * 0.5f, plot.top + plot.height * 0.5f)
    val sweepTotal = 360f * progress
    var startAngle = -90f

    values.forEachIndexed { idx, value ->
        val sweep = ((value / total).toFloat() * sweepTotal)
        val color = Color(colors[idx % colors.size])
        val isSelected = !mini && selectedIndex == idx
        val midAngleRad = ((startAngle + sweep * 0.5f) * PI / 180.0)
        val offsetDist = if (isSelected) 12f else 0f
        val sliceCenter = Offset(
            center.x + (cos(midAngleRad) * offsetDist).toFloat(),
            center.y + (sin(midAngleRad) * offsetDist).toFloat(),
        )
        drawArc(
            color = color,
            startAngle = startAngle,
            sweepAngle = (sweep - if (values.size > 1) 1.4f else 0f).coerceAtLeast(0.5f),
            useCenter = true,
            topLeft = Offset(sliceCenter.x - radius, sliceCenter.y - radius),
            size = Size(diameter, diameter),
        )
        if (!mini && config.showDataLabels && sweep > 18f) {
            val lblRadius = if (isDonut) radius * (config.donutHoleRatio + 1f) * 0.5f else radius * 0.64f
            val tx = sliceCenter.x + (cos(midAngleRad) * lblRadius).toFloat()
            val ty = sliceCenter.y + (sin(midAngleRad) * lblRadius).toFloat()
            val pct = "${((value / total) * 100).toInt()}%"
            val paint = createTextPaint(Color.White, labelSizePx * 0.95f, Paint.Align.CENTER, bold = true)
            drawCanvasText(pct, tx, ty + labelSizePx * 0.3f, paint)
        }
        startAngle += sweep
    }

    if (isDonut) {
        val innerR = radius * config.donutHoleRatio.coerceIn(0.32f, 0.78f)
        drawCircle(surfaceColor, radius = innerR, center = center)
        if (!mini) {
            val activeIdx = selectedIndex?.takeIf { it in values.indices }
            val bigText = if (activeIdx != null) {
                "${String.format(Locale.US, "%.1f", (values[activeIdx] / total) * 100)}%"
            } else {
                ChartDataFormatter.formatValue(total, config.valuePrefix, config.valueSuffix)
            }
            val subText = if (activeIdx != null) {
                labels[activeIdx].take(12)
            } else "Total"
            val bigPaint = createTextPaint(labelColor, (innerR * 0.36f).coerceIn(22f, 44f), Paint.Align.CENTER, bold = true)
            val subPaint = createTextPaint(labelColor.copy(alpha = 0.72f), (innerR * 0.21f).coerceIn(14f, 22f), Paint.Align.CENTER)
            drawCanvasText(bigText, center.x, center.y + 4f, bigPaint)
            drawCanvasText(subText, center.x, center.y + (innerR * 0.30f).coerceAtLeast(22f), subPaint)
        }
    }
}

fun hitTestPieSlice(
    touch: Offset,
    plot: ChartPlotArea,
    data: ChartDataTable,
): Int? {
    val values = data.rows.map { ChartDataFormatter.parseNumber(it.getOrNull(1), 0.0).coerceAtLeast(0.0) }
    val total = values.sum().takeIf { it > 0 } ?: return null
    val center = Offset(plot.left + plot.width * 0.5f, plot.top + plot.height * 0.5f)
    val dx = touch.x - center.x
    val dy = touch.y - center.y
    val maxR = min(plot.width, plot.height) * 0.5f
    if (dx * dx + dy * dy > maxR * maxR * 1.15f) return null
    var angle = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat() + 90f
    if (angle < 0f) angle += 360f
    var acc = 0f
    values.forEachIndexed { idx, v ->
        val sweep = (v / total).toFloat() * 360f
        if (angle >= acc && angle <= acc + sweep) return idx
        acc += sweep
    }
    return values.lastIndex
}

/**
 * Perspective 3D pie chart with ambient shadow, shaded curved outer skirts,
 * inner cut walls on exploded slices, and crisp elliptical top faces.
 */
fun DrawScope.draw3DPieChart(
    plot: ChartPlotArea,
    data: ChartDataTable,
    config: ChartConfig,
    colors: List<Long>,
    progress: Float,
    labelColor: Color,
    selectedIndex: Int?,
    mini: Boolean,
    labelSizePx: Float,
) {
    val values = data.rows.map { ChartDataFormatter.parseNumber(it.getOrNull(1), 0.0).coerceAtLeast(0.0) }
    val total = values.sum().coerceAtLeast(1e-6)
    if (values.isEmpty()) return

    val depthFactor = config.pieDepth3D.coerceIn(0.25f, 0.85f)
    val tiltRatio = (0.70f - depthFactor * 0.22f).coerceIn(0.46f, 0.66f)
    val rx = min(plot.width * 0.44f, plot.height * 0.48f / tiltRatio)
    val ry = rx * tiltRatio
    val extrusion = if (mini) ry * 0.34f else (ry * (0.24f + depthFactor * 0.24f))
    val cx = plot.left + plot.width * 0.5f
    val cy = plot.top + plot.height * 0.5f - extrusion * 0.42f

    // Subtle grounded shadow underneath the 3D disc
    drawOval(
        color = Color.Black.copy(alpha = if (mini) 0.10f else 0.14f),
        topLeft = Offset(cx - rx * 1.02f, cy - ry * 0.94f + extrusion * 1.18f),
        size = Size(rx * 2.04f, ry * 1.98f),
    )

    val sweepTotal = 360f * progress
    data class Slice(val idx: Int, val start: Float, val sweep: Float, val color: Color, val cx: Float, val cy: Float)

    val slices = mutableListOf<Slice>()
    var angle = -90f
    values.forEachIndexed { idx, value ->
        val sweep = (value / total).toFloat() * sweepTotal
        val midRad = ((angle + sweep * 0.5f) * PI / 180.0)
        val explode = if (!mini && selectedIndex == idx) 14f else 0f
        slices.add(
            Slice(
                idx = idx,
                start = angle,
                sweep = sweep,
                color = Color(colors[idx % colors.size]),
                cx = cx + (cos(midRad) * explode).toFloat(),
                cy = cy + (sin(midRad) * explode * tiltRatio).toFloat(),
            ),
        )
        angle += sweep
    }

    // 1. Draw shaded cylindrical outer side walls in small angular strips sorted back-to-front by Y
    data class SideStrip(val path: androidx.compose.ui.graphics.Path, val color: Color, val depthY: Float)
    val strips = mutableListOf<SideStrip>()
    val stepDeg = 3f
    slices.forEach { s ->
        if (s.sweep <= 0.1f) return@forEach
        val steps = kotlin.math.max(1, (s.sweep / stepDeg).toInt())
        val dAngle = s.sweep / steps
        for (k in 0 until steps) {
            val a0 = s.start + k * dAngle
            val a1 = a0 + dAngle
            val r0 = a0 * PI / 180.0
            val r1 = a1 * PI / 180.0
            val sinMid = sin((r0 + r1) * 0.5).toFloat()
            // Only the front-facing arc (sin > 0) is prominently visible, render all sorted for cleanliness
            val x0 = s.cx + rx * cos(r0).toFloat()
            val y0 = s.cy + ry * sin(r0).toFloat()
            val x1 = s.cx + rx * cos(r1).toFloat()
            val y1 = s.cy + ry * sin(r1).toFloat()
            val shade = if (sinMid >= 0f) 0.24f + (1f - sinMid) * 0.14f else 0.40f
            val path = androidx.compose.ui.graphics.Path().apply {
                moveTo(x0, y0)
                lineTo(x1, y1)
                lineTo(x1, y1 + extrusion)
                lineTo(x0, y0 + extrusion)
                close()
            }
            strips.add(SideStrip(path, s.color.darken(shade), (y0 + y1) * 0.5f))
        }
        // Render cut inner radial walls if this slice is exploded
        if (!mini && selectedIndex == s.idx) {
            val rStart = s.start * PI / 180.0
            val rEnd = (s.start + s.sweep) * PI / 180.0
            listOf(rStart to 0.30f, rEnd to 0.20f).forEach { (rad, shade) ->
                val wx = s.cx + rx * cos(rad).toFloat()
                val wy = s.cy + ry * sin(rad).toFloat()
                val wall = androidx.compose.ui.graphics.Path().apply {
                    moveTo(s.cx, s.cy)
                    lineTo(wx, wy)
                    lineTo(wx, wy + extrusion)
                    lineTo(s.cx, s.cy + extrusion)
                    close()
                }
                strips.add(SideStrip(wall, s.color.darken(shade), (s.cy + wy) * 0.5f - 1f))
            }
        }
    }
    strips.sortedBy { it.depthY }.forEach { strip ->
        drawPath(strip.path, strip.color)
    }

    // 2. Draw crisp elliptical top faces
    slices.forEach { s ->
        val safeSweep = (s.sweep - if (slices.size > 1) 0.8f else 0f).coerceAtLeast(0.5f)
        drawArc(
            color = if (!mini && selectedIndex == s.idx) s.color.lighten(0.08f) else s.color,
            startAngle = s.start,
            sweepAngle = safeSweep,
            useCenter = true,
            topLeft = Offset(s.cx - rx, s.cy - ry),
            size = Size(rx * 2f, ry * 2f),
        )
        drawArc(
            color = Color.White.copy(alpha = 0.26f),
            startAngle = s.start,
            sweepAngle = safeSweep,
            useCenter = true,
            topLeft = Offset(s.cx - rx, s.cy - ry),
            size = Size(rx * 2f, ry * 2f),
            style = Stroke(width = if (mini) 1f else 1.4f),
        )
    }

    // 3. Top-face percentage labels
    if (!mini && config.showDataLabels) {
        val paint = createTextPaint(Color.White, labelSizePx * 0.92f, Paint.Align.CENTER, bold = true)
        slices.forEach { s ->
            if (s.sweep > 22f) {
                val midRad = ((s.start + s.sweep * 0.5f) * PI / 180.0)
                val tx = s.cx + (cos(midRad) * rx * 0.62f).toFloat()
                val ty = s.cy + (sin(midRad) * ry * 0.62f).toFloat()
                val pct = "${((values[s.idx] / total) * 100).toInt()}%"
                drawCanvasText(pct, tx, ty + labelSizePx * 0.3f, paint)
            }
        }
    }
}

fun hitTest3DPieSlice(
    touch: Offset,
    plot: ChartPlotArea,
    data: ChartDataTable,
    config: ChartConfig,
): Int? {
    val values = data.rows.map { ChartDataFormatter.parseNumber(it.getOrNull(1), 0.0).coerceAtLeast(0.0) }
    val total = values.sum().takeIf { it > 0 } ?: return null
    val depthFactor = config.pieDepth3D.coerceIn(0.25f, 0.85f)
    val tiltRatio = (0.70f - depthFactor * 0.22f).coerceIn(0.46f, 0.66f)
    val rx = min(plot.width * 0.44f, plot.height * 0.48f / tiltRatio)
    val ry = rx * tiltRatio
    val extrusion = ry * (0.24f + depthFactor * 0.24f)
    val cx = plot.left + plot.width * 0.5f
    val cy = plot.top + plot.height * 0.5f - extrusion * 0.42f

    val dx = touch.x - cx
    val dy = (touch.y - cy) / tiltRatio
    if (dx * dx + dy * dy > rx * rx * 1.25f) return null
    var angle = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat() + 90f
    if (angle < 0f) angle += 360f
    var acc = 0f
    values.forEachIndexed { idx, v ->
        val sweep = (v / total).toFloat() * 360f
        if (angle >= acc && angle <= acc + sweep) return idx
        acc += sweep
    }
    return values.lastIndex
}

fun DrawScope.drawScatterChart(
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
    val points = ChartDataFormatter.extractScatter(data)
    if (points.isEmpty()) return
    val (xMin, xMax) = ChartDataFormatter.niceMinMax(points.minOf { it.x }, points.maxOf { it.x })
    val (yMin, yMax) = ChartDataFormatter.niceMinMax(points.minOf { it.y }, points.maxOf { it.y })
    val xSpan = (xMax - xMin).coerceAtLeast(1e-6)
    val ySpan = (yMax - yMin).coerceAtLeast(1e-6)

    if (!mini) {
        drawHorizontalGrid(
            plot, yMin, yMax, config.gridLinesCount, gridColor, labelColor,
            config.showGridLines, { ChartDataFormatter.formatCompact(it) }, labelSizePx,
        )
        val xPaint = createTextPaint(labelColor, labelSizePx, Paint.Align.CENTER)
        for (k in 0..4) {
            val f = k / 4f
            val x = plot.left + f * plot.width
            if (config.showGridLines) {
                drawLine(gridColor.copy(alpha = 0.25f), Offset(x, plot.top), Offset(x, plot.bottom), 1f)
            }
            drawCanvasText(ChartDataFormatter.formatCompact(xMin + f * xSpan), x, plot.bottom + labelSizePx + 10f, xPaint)
        }
    }

    fun px(x: Double): Float = plot.left + ((x - xMin) / xSpan).toFloat() * plot.width
    fun py(y: Double): Float = plot.bottom - ((y - yMin) / ySpan).toFloat() * plot.height

    val dotColor = Color(colors.firstOrNull() ?: 0xFF0B57D0)

    if (config.showTrendline && points.size >= 2) {
        val trend = computeLinearTrendline(points.map { it.x }, points.map { it.y })
        if (trend != null) {
            val (slope, intercept) = trend
            val startY = slope * xMin + intercept
            val endY = slope * xMax + intercept
            drawLine(
                color = Color(colors.getOrElse(1) { 0xFFEA4335 }).copy(alpha = 0.78f * progress),
                start = Offset(px(xMin), py(startY).coerceIn(plot.top, plot.bottom)),
                end = Offset(px(xMax), py(endY).coerceIn(plot.top, plot.bottom)),
                strokeWidth = if (mini) 2f else 3f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f),
            )
        }
    }

    points.forEachIndexed { idx, pt ->
        val cx = px(pt.x)
        val cy = py(pt.y)
        val active = !mini && selectedIndex == idx
        val r = (if (mini) 4.5f else if (active) 12f else 8f) * progress
        if (active) {
            drawCircle(dotColor.copy(alpha = 0.22f), r + 8f, Offset(cx, cy))
        }
        drawCircle(dotColor.copy(alpha = 0.85f), r, Offset(cx, cy))
        drawCircle(surfaceColor, r * 0.35f, Offset(cx, cy), style = Stroke(width = if (mini) 1f else 2f))
    }
}

fun DrawScope.drawBubbleChart(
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
    val bubbles = ChartDataFormatter.extractBubbles(data)
    if (bubbles.isEmpty()) return
    val groups = bubbles.map { it.group }.distinct()
    val (xMin, xMax) = ChartDataFormatter.niceMinMax(bubbles.minOf { it.x }, bubbles.maxOf { it.x })
    val (yMin, yMax) = ChartDataFormatter.niceMinMax(bubbles.minOf { it.y }, bubbles.maxOf { it.y })
    val maxSize = bubbles.maxOf { it.size }.coerceAtLeast(1.0)
    val xSpan = (xMax - xMin).coerceAtLeast(1e-6)
    val ySpan = (yMax - yMin).coerceAtLeast(1e-6)

    if (!mini) {
        drawHorizontalGrid(
            plot, yMin, yMax, config.gridLinesCount, gridColor, labelColor,
            config.showGridLines, { ChartDataFormatter.formatCompact(it) }, labelSizePx,
        )
        val xPaint = createTextPaint(labelColor, labelSizePx, Paint.Align.CENTER)
        for (k in 0..4) {
            val f = k / 4f
            val x = plot.left + f * plot.width
            if (config.showGridLines) {
                drawLine(gridColor.copy(alpha = 0.22f), Offset(x, plot.top), Offset(x, plot.bottom), 1f)
            }
            drawCanvasText(ChartDataFormatter.formatCompact(xMin + f * xSpan), x, plot.bottom + labelSizePx + 10f, xPaint)
        }
    }

    val maxBubbleR = min(plot.width, plot.height) * if (mini) 0.16f else 0.125f
    val minBubbleR = if (mini) 4f else 10f
    val labelPaint = createTextPaint(Color.White, labelSizePx * 0.82f, Paint.Align.CENTER, bold = true)

    bubbles.sortedByDescending { it.size }.forEach { b ->
        val origIdx = bubbles.indexOf(b)
        val grpIdx = groups.indexOf(b.group).coerceAtLeast(0)
        val color = Color(colors[grpIdx % colors.size])
        val cx = plot.left + ((b.x - xMin) / xSpan).toFloat() * plot.width
        val cy = plot.bottom - ((b.y - yMin) / ySpan).toFloat() * plot.height
        val r = (minBubbleR + (sqrt(b.size / maxSize).toFloat() * (maxBubbleR - minBubbleR))) * progress
        val active = !mini && selectedIndex == origIdx

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(color.lighten(0.28f).copy(alpha = 0.86f), color.copy(alpha = if (active) 0.92f else 0.68f)),
                center = Offset(cx - r * 0.28f, cy - r * 0.28f),
                radius = r.coerceAtLeast(1f) * 1.2f,
            ),
            radius = r,
            center = Offset(cx, cy),
        )
        drawCircle(
            color = if (active) labelColor else color.darken(0.15f),
            radius = r,
            center = Offset(cx, cy),
            style = Stroke(width = if (active) 3.5f else 1.5f),
        )
        if (!mini && r > 22f) {
            val short = if (b.label.length > 7) b.label.take(6) + "…" else b.label
            drawCanvasText(short, cx, cy + labelSizePx * 0.28f, labelPaint)
        }
    }
}

fun DrawScope.drawCandlestickChart(
    plot: ChartPlotArea,
    data: ChartDataTable,
    config: ChartConfig,
    progress: Float,
    gridColor: Color,
    labelColor: Color,
    selectedIndex: Int?,
    mini: Boolean,
    labelSizePx: Float,
) {
    val candles = ChartDataFormatter.extractOhlc(data)
    if (candles.isEmpty()) return
    val (yMin, yMax) = ChartDataFormatter.niceMinMax(candles.minOf { it.low }, candles.maxOf { it.high })
    val ySpan = (yMax - yMin).coerceAtLeast(1e-6)

    if (!mini) {
        drawHorizontalGrid(
            plot, yMin, yMax, config.gridLinesCount, gridColor, labelColor,
            config.showGridLines,
            { ChartDataFormatter.formatValue(it, config.valuePrefix, config.valueSuffix) },
            labelSizePx,
        )
        drawXAxisCategories(plot, candles.map { it.label }, labelColor, labelSizePx, pointMode = false)
    }

    fun py(v: Double): Float = plot.bottom - ((v - yMin) / ySpan).toFloat() * plot.height

    val slotW = plot.width / candles.size
    val bodyW = (slotW * 0.56f).coerceIn(5f, 34f)
    val bullColor = Color(config.bullishColorHex)
    val bearColor = Color(config.bearishColorHex)

    candles.forEachIndexed { i, c ->
        val cx = plot.left + (i + 0.5f) * slotW
        if (!mini && selectedIndex == i) {
            drawRect(
                color = gridColor.copy(alpha = 0.16f),
                topLeft = Offset(plot.left + i * slotW, plot.top),
                size = Size(slotW, plot.height),
            )
        }
        val bullish = c.close >= c.open
        val color = if (bullish) bullColor else bearColor
        val yHigh = py(c.high)
        val yLow = py(c.low)
        val yOpen = py(c.open)
        val yClose = py(c.close)
        val midY = (yOpen + yClose) * 0.5f

        val animHigh = midY + (yHigh - midY) * progress
        val animLow = midY + (yLow - midY) * progress
        drawLine(color, Offset(cx, animHigh), Offset(cx, animLow), strokeWidth = if (mini) 1.8f else 2.8f, cap = StrokeCap.Round)

        val rawTop = min(yOpen, yClose)
        val rawBottom = kotlin.math.max(yOpen, yClose)
        val halfH = ((rawBottom - rawTop) * 0.5f * progress).coerceAtLeast(2f)
        drawRoundRect(
            color = color,
            topLeft = Offset(cx - bodyW / 2f, midY - halfH),
            size = Size(bodyW, halfH * 2f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(3f, 3f),
        )
    }
}

fun hitTestScatterPoint(touch: Offset, plot: ChartPlotArea, data: ChartDataTable): Int? {
    val points = ChartDataFormatter.extractScatter(data)
    if (points.isEmpty()) return null
    val (xMin, xMax) = ChartDataFormatter.niceMinMax(points.minOf { it.x }, points.maxOf { it.x })
    val (yMin, yMax) = ChartDataFormatter.niceMinMax(points.minOf { it.y }, points.maxOf { it.y })
    val xSpan = (xMax - xMin).coerceAtLeast(1e-6)
    val ySpan = (yMax - yMin).coerceAtLeast(1e-6)
    var bestIdx: Int? = null
    var bestDist = Float.MAX_VALUE
    points.forEachIndexed { i, pt ->
        val cx = plot.left + ((pt.x - xMin) / xSpan).toFloat() * plot.width
        val cy = plot.bottom - ((pt.y - yMin) / ySpan).toFloat() * plot.height
        val d = distSq(touch, Offset(cx, cy))
        if (d < bestDist) {
            bestDist = d
            bestIdx = i
        }
    }
    return bestIdx
}

fun hitTestBubblePoint(touch: Offset, plot: ChartPlotArea, data: ChartDataTable): Int? {
    val bubbles = ChartDataFormatter.extractBubbles(data)
    if (bubbles.isEmpty()) return null
    val (xMin, xMax) = ChartDataFormatter.niceMinMax(bubbles.minOf { it.x }, bubbles.maxOf { it.x })
    val (yMin, yMax) = ChartDataFormatter.niceMinMax(bubbles.minOf { it.y }, bubbles.maxOf { it.y })
    val xSpan = (xMax - xMin).coerceAtLeast(1e-6)
    val ySpan = (yMax - yMin).coerceAtLeast(1e-6)
    var bestIdx: Int? = null
    var bestDist = Float.MAX_VALUE
    bubbles.forEachIndexed { i, b ->
        val cx = plot.left + ((b.x - xMin) / xSpan).toFloat() * plot.width
        val cy = plot.bottom - ((b.y - yMin) / ySpan).toFloat() * plot.height
        val d = distSq(touch, Offset(cx, cy))
        if (d < bestDist) {
            bestDist = d
            bestIdx = i
        }
    }
    return bestIdx
}

fun buildPieTooltip(data: ChartDataTable, config: ChartConfig, colors: List<Long>, index: Int): TooltipInfo? {
    val labels = ChartDataFormatter.extractCategories(data)
    val values = data.rows.map { ChartDataFormatter.parseNumber(it.getOrNull(1), 0.0).coerceAtLeast(0.0) }
    val v = values.getOrNull(index) ?: return null
    val total = values.sum().coerceAtLeast(1e-6)
    val pct = (v / total) * 100.0
    return TooltipInfo(
        title = labels.getOrElse(index) { "Slice" },
        lines = listOf(
            TooltipLine("Value", ChartDataFormatter.formatValue(v, config.valuePrefix, config.valueSuffix), colors.getOrElse(index) { 0xFF0B57D0 }),
            TooltipLine("Share", String.format(Locale.US, "%.1f%%", pct), 0xFF444746),
        ),
        anchorXFraction = 0.5f,
        anchorYFraction = 0.16f,
    )
}

fun buildOhlcTooltip(data: ChartDataTable, config: ChartConfig, index: Int): TooltipInfo? {
    val c = ChartDataFormatter.extractOhlc(data).getOrNull(index) ?: return null
    val delta = c.close - c.open
    val pct = if (abs(c.open) > 1e-6) (delta / c.open) * 100.0 else 0.0
    val clr = if (delta >= 0) config.bullishColorHex else config.bearishColorHex
    val sign = if (delta >= 0) "+" else ""
    return TooltipInfo(
        title = c.label,
        lines = listOf(
            TooltipLine("Open / Close", "${ChartDataFormatter.formatValue(c.open, config.valuePrefix)} → ${ChartDataFormatter.formatValue(c.close, config.valuePrefix)}", clr),
            TooltipLine("High / Low", "${ChartDataFormatter.formatValue(c.high, config.valuePrefix)} / ${ChartDataFormatter.formatValue(c.low, config.valuePrefix)}", 0xFF5F6368),
            TooltipLine("Change", "$sign${String.format(Locale.US, "%.2f%%", pct)}", clr),
        ),
        anchorXFraction = (index + 0.5f) / ChartDataFormatter.extractOhlc(data).size.coerceAtLeast(1),
        anchorYFraction = 0.18f,
    )
}
