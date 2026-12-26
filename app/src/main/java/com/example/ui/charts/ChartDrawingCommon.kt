package com.example.ui.charts

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import kotlin.math.abs

data class ChartPlotArea(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
) {
    val width: Float get() = (right - left).coerceAtLeast(1f)
    val height: Float get() = (bottom - top).coerceAtLeast(1f)
    val rect: Rect get() = Rect(left, top, right, bottom)
    val size: Size get() = Size(width, height)
}

fun Color.darken(factor: Float = 0.2f): Color = Color(
    red = (red * (1f - factor)).coerceIn(0f, 1f),
    green = (green * (1f - factor)).coerceIn(0f, 1f),
    blue = (blue * (1f - factor)).coerceIn(0f, 1f),
    alpha = alpha,
)

fun Color.lighten(factor: Float = 0.2f): Color = Color(
    red = (red + (1f - red) * factor).coerceIn(0f, 1f),
    green = (green + (1f - green) * factor).coerceIn(0f, 1f),
    blue = (blue + (1f - blue) * factor).coerceIn(0f, 1f),
    alpha = alpha,
)

fun createTextPaint(
    color: Color,
    textSizePx: Float,
    align: Paint.Align = Paint.Align.LEFT,
    bold: Boolean = false,
): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    this.color = color.toArgb()
    this.textSize = textSizePx
    this.textAlign = align
    this.typeface = if (bold) Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    else Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
}

fun DrawScope.drawCanvasText(
    text: String,
    x: Float,
    y: Float,
    paint: Paint,
) {
    drawIntoCanvas { canvas ->
        canvas.nativeCanvas.drawText(text, x, y, paint)
    }
}

fun DrawScope.drawHorizontalGrid(
    plot: ChartPlotArea,
    minVal: Double,
    maxVal: Double,
    steps: Int,
    gridColor: Color,
    labelColor: Color,
    showGridLines: Boolean,
    formatLabel: (Double) -> String,
    labelSizePx: Float,
    drawLabels: Boolean = true,
) {
    val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
    val paint = createTextPaint(labelColor, labelSizePx, Paint.Align.RIGHT)
    val safeSteps = steps.coerceIn(2, 6)
    for (i in 0..safeSteps) {
        val frac = i.toFloat() / safeSteps
        val y = plot.bottom - frac * plot.height
        val value = minVal + (maxVal - minVal) * frac
        if (showGridLines || i == 0) {
            drawLine(
                color = if (i == 0) gridColor.copy(alpha = 0.7f) else gridColor.copy(alpha = 0.42f),
                start = Offset(plot.left, y),
                end = Offset(plot.right, y),
                strokeWidth = if (i == 0) 1.6f else 1.1f,
                pathEffect = if (i == 0) null else dash,
            )
        }
        if (drawLabels) {
            drawCanvasText(
                text = formatLabel(value),
                x = plot.left - 10f,
                y = y + labelSizePx * 0.35f,
                paint = paint,
            )
        }
    }
}

fun DrawScope.drawXAxisCategories(
    plot: ChartPlotArea,
    categories: List<String>,
    labelColor: Color,
    labelSizePx: Float,
    pointMode: Boolean = false,
) {
    if (categories.isEmpty()) return
    val paint = createTextPaint(labelColor, labelSizePx, Paint.Align.CENTER)
    val maxLabels = ((plot.width / (labelSizePx * 3.8f)).toInt()).coerceIn(2, categories.size)
    val stride = if (categories.size <= maxLabels) 1 else (categories.size + maxLabels - 1) / maxLabels
    categories.forEachIndexed { i, label ->
        if (i % stride != 0 && i != categories.lastIndex) return@forEachIndexed
        val x = if (pointMode) {
            if (categories.size == 1) plot.left + plot.width / 2f
            else plot.left + plot.width * (i.toFloat() / (categories.size - 1))
        } else {
            plot.left + plot.width * ((i + 0.5f) / categories.size)
        }
        val short = if (label.length > 8) label.take(7) + "…" else label
        drawCanvasText(short, x, plot.bottom + labelSizePx + 10f, paint)
    }
}

fun buildSmoothPath(points: List<Offset>, tension: Float = 0.4f): Path {
    val path = Path()
    if (points.isEmpty()) return path
    path.moveTo(points.first().x, points.first().y)
    if (points.size == 1) return path
    val t = tension.coerceIn(0.05f, 0.8f)
    for (i in 0 until points.size - 1) {
        val p0 = points[if (i > 0) i - 1 else i]
        val p1 = points[i]
        val p2 = points[i + 1]
        val p3 = points[if (i + 2 < points.size) i + 2 else i + 1]

        val cp1x = p1.x + (p2.x - p0.x) * t * 0.5f
        val cp1y = p1.y + (p2.y - p0.y) * t * 0.5f
        val cp2x = p2.x - (p3.x - p1.x) * t * 0.5f
        val cp2y = p2.y - (p3.y - p1.y) * t * 0.5f
        path.cubicTo(cp1x, cp1y, cp2x, cp2y, p2.x, p2.y)
    }
    return path
}

fun buildPolylinePath(points: List<Offset>): Path {
    val path = Path()
    if (points.isEmpty()) return path
    path.moveTo(points.first().x, points.first().y)
    for (i in 1 until points.size) {
        path.lineTo(points[i].x, points[i].y)
    }
    return path
}

fun buildSteppedPath(points: List<Offset>): Path {
    val path = Path()
    if (points.isEmpty()) return path
    path.moveTo(points.first().x, points.first().y)
    for (i in 1 until points.size) {
        val midX = (points[i - 1].x + points[i].x) * 0.5f
        path.lineTo(midX, points[i - 1].y)
        path.lineTo(midX, points[i].y)
        path.lineTo(points[i].x, points[i].y)
    }
    return path
}

fun nearestCategoryIndex(
    touchX: Float,
    plot: ChartPlotArea,
    count: Int,
    pointMode: Boolean,
): Int {
    if (count <= 1) return 0
    val frac = ((touchX - plot.left) / plot.width).coerceIn(0f, 1f)
    return if (pointMode) {
        (frac * (count - 1) + 0.5f).toInt().coerceIn(0, count - 1)
    } else {
        (frac * count).toInt().coerceIn(0, count - 1)
    }
}

fun distSq(a: Offset, b: Offset): Float {
    val dx = a.x - b.x
    val dy = a.y - b.y
    return dx * dx + dy * dy
}

fun computeLinearTrendline(xs: List<Double>, ys: List<Double>): Pair<Double, Double>? {
    if (xs.size < 2 || xs.size != ys.size) return null
    val meanX = xs.average()
    val meanY = ys.average()
    var num = 0.0
    var den = 0.0
    for (i in xs.indices) {
        val dx = xs[i] - meanX
        num += dx * (ys[i] - meanY)
        den += dx * dx
    }
    if (abs(den) < 1e-9) return null
    val slope = num / den
    val intercept = meanY - slope * meanX
    return slope to intercept
}
