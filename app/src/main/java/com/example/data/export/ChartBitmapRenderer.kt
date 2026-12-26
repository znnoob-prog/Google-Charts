package com.example.data.export

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.example.data.ChartDataFormatter
import com.example.model.ChartDocument
import com.example.model.ChartType
import com.example.model.LegendPosition
import com.example.model.ShapedAreaMode
import com.example.ui.charts.buildLegendEntries
import java.io.ByteArrayOutputStream
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

object ChartBitmapRenderer {

    fun renderBitmap(
        document: ChartDocument,
        width: Int = 1440,
        height: Int = 960,
        transparentBg: Boolean = false,
        bgColorHex: Long = 0xFFFFFFFF,
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawChartToAndroidCanvas(canvas, document, width.toFloat(), height.toFloat(), transparentBg, bgColorHex)
        return bitmap
    }

    fun renderPngBytes(
        document: ChartDocument,
        scale: Int = 2,
        transparentBg: Boolean = false,
        bgColorHex: Long = 0xFFFFFFFF,
    ): ByteArray {
        val w = 720 * scale.coerceIn(1, 3)
        val h = 480 * scale.coerceIn(1, 3)
        val bmp = renderBitmap(document, w, h, transparentBg, bgColorHex)
        return ByteArrayOutputStream().use { out ->
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
            bmp.recycle()
            out.toByteArray()
        }
    }

    fun renderJpgBytes(
        document: ChartDocument,
        scale: Int = 2,
        bgColorHex: Long = 0xFFFFFFFF,
    ): ByteArray {
        val w = 720 * scale.coerceIn(1, 3)
        val h = 480 * scale.coerceIn(1, 3)
        val bmp = renderBitmap(document, w, h, transparentBg = false, bgColorHex = bgColorHex)
        return ByteArrayOutputStream().use { out ->
            bmp.compress(Bitmap.CompressFormat.JPEG, 92, out)
            bmp.recycle()
            out.toByteArray()
        }
    }

    fun renderPdfBytes(
        document: ChartDocument,
        includeTable: Boolean = true,
        bgColorHex: Long = 0xFFFFFFFF,
    ): ByteArray {
        val pdf = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create() // A4 points
        val page = pdf.startPage(pageInfo)
        val canvas = page.canvas
        canvas.drawColor(Color.WHITE)

        // Draw chart card in upper region
        canvas.save()
        canvas.translate(28f, 36f)
        drawChartToAndroidCanvas(canvas, document, 539f, 350f, transparentBg = false, bgColorHex = bgColorHex)
        canvas.restore()

        if (includeTable) {
            val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#1F1F1F")
                textSize = 11f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#444746")
                textSize = 10f
            }
            val linePaint = Paint().apply {
                color = Color.parseColor("#DADCE0")
                strokeWidth = 0.8f
            }
            val bgRow = Paint().apply { color = Color.parseColor("#F0F4F9") }

            var y = 418f
            val xStart = 36f
            val colCount = document.data.columnCount().coerceAtLeast(1)
            val colW = (523f / colCount)

            canvas.drawRect(xStart, y - 14f, xStart + 523f, y + 6f, bgRow)
            document.data.headers.forEachIndexed { idx, h ->
                canvas.drawText(h.take(14), xStart + idx * colW + 4f, y, headerPaint)
            }
            y += 18f
            document.data.rows.take(18).forEach { row ->
                row.forEachIndexed { idx, cell ->
                    canvas.drawText(cell.take(16), xStart + idx * colW + 4f, y, cellPaint)
                }
                canvas.drawLine(xStart, y + 5f, xStart + 523f, y + 5f, linePaint)
                y += 19f
            }
        }

        pdf.finishPage(page)
        return ByteArrayOutputStream().use { out ->
            pdf.writeTo(out)
            pdf.close()
            out.toByteArray()
        }
    }

    private fun drawChartToAndroidCanvas(
        canvas: Canvas,
        document: ChartDocument,
        width: Float,
        height: Float,
        transparentBg: Boolean,
        bgColorHex: Long,
    ) {
        val cfg = document.config
        val data = document.data
        val type = document.chartType
        val bgInt = bgColorHex.toInt()
        val isDark = !transparentBg &&
            (0.299f * Color.red(bgInt) + 0.587f * Color.green(bgInt) + 0.114f * Color.blue(bgInt)) < 115f

        val textColor = if (isDark) Color.parseColor("#E2E2E6") else Color.parseColor("#1F1F1F")
        val subColor = if (isDark) Color.parseColor("#C4C7C5") else Color.parseColor("#5F6368")
        val gridColor = if (isDark) Color.parseColor("#444746") else Color.parseColor("#DADCE0")

        if (!transparentBg) {
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bgInt }
            canvas.drawRoundRect(RectF(0f, 0f, width, height), height * 0.035f, height * 0.035f, bgPaint)
        }

        val titleSize = (height * 0.044f).coerceIn(14f, 44f)
        val subSize = (height * 0.026f).coerceIn(9f, 26f)
        val tickSize = (height * 0.022f).coerceIn(8f, 22f)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor
            textSize = titleSize
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = subColor
            textSize = subSize
        }
        val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = subColor
            textSize = tickSize
            textAlign = Paint.Align.RIGHT
        }
        val xTickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = subColor
            textSize = tickSize
            textAlign = Paint.Align.CENTER
        }
        val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = gridColor
            strokeWidth = max(1f, height * 0.002f)
            pathEffect = DashPathEffect(floatArrayOf(8f, 6f), 0f)
        }

        val padH = width * 0.05f
        canvas.drawText(cfg.title, padH, titleSize * 1.35f, titlePaint)
        if (cfg.subtitle.isNotBlank()) {
            canvas.drawText(cfg.subtitle, padH, titleSize * 1.35f + subSize * 1.35f, subPaint)
        }

        val padL = if (type == ChartType.BAR || type == ChartType.STACKED_BAR) width * 0.14f else width * 0.095f
        val padR = width * 0.045f
        val padT = titleSize * 1.35f + (if (cfg.subtitle.isNotBlank()) subSize * 2.1f else subSize * 1.2f)
        val padB = if (cfg.legendPosition != LegendPosition.HIDDEN) height * 0.16f else height * 0.09f
        val pw = (width - padL - padR).coerceAtLeast(40f)
        val ph = (height - padT - padB).coerceAtLeast(40f)
        val bottom = padT + ph

        val colors = when (type) {
            ChartType.PIE, ChartType.DONUT, ChartType.PIE_3D -> ChartDataFormatter.resolveSliceColors(
                ChartDataFormatter.extractCategories(data), cfg, type,
            )
            ChartType.BUBBLE -> ChartDataFormatter.resolveSeriesColors(
                ChartDataFormatter.extractBubbles(data).map { it.group }.distinct(), cfg, type,
            )
            else -> ChartDataFormatter.resolveSeriesColors(
                ChartDataFormatter.extractSeriesNames(data), cfg, type,
            )
        }.map { it.toInt() }

        val categories = ChartDataFormatter.extractCategories(data)
        val series = ChartDataFormatter.extractNumericSeries(data)

        fun drawGrid(maxV: Double) {
            for (i in 0..4) {
                val frac = i / 4f
                val y = bottom - frac * ph
                if (cfg.showGridLines || i == 0) canvas.drawLine(padL, y, padL + pw, y, gridPaint)
                canvas.drawText(
                    ChartDataFormatter.formatValue(maxV * frac, cfg.valuePrefix, cfg.valueSuffix),
                    padL - 8f,
                    y + tickSize * 0.35f,
                    tickPaint,
                )
            }
        }

        when (type) {
            ChartType.PIE, ChartType.DONUT -> {
                val vals = data.rows.map { ChartDataFormatter.parseNumber(it.getOrNull(1), 0.0).coerceAtLeast(0.0) }
                val tot = vals.sum().coerceAtLeast(1e-6)
                val rad = min(pw, ph) * 0.44f
                val cx = padL + pw * 0.5f
                val cy = padT + ph * 0.5f
                val oval = RectF(cx - rad, cy - rad, cx + rad, cy + rad)
                var start = -90f
                val p = Paint(Paint.ANTI_ALIAS_FLAG)
                vals.forEachIndexed { idx, v ->
                    val sw = (v / tot).toFloat() * 360f
                    p.color = colors[idx % colors.size]
                    canvas.drawArc(oval, start, max(0.5f, sw - 1.2f), true, p)
                    start += sw
                }
                if (type == ChartType.DONUT) {
                    p.color = if (transparentBg) Color.TRANSPARENT else bgInt
                    val ir = rad * cfg.donutHoleRatio.coerceIn(0.32f, 0.78f)
                    canvas.drawCircle(cx, cy, ir, p)
                    val kp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = textColor
                        textSize = ir * 0.36f
                        textAlign = Paint.Align.CENTER
                        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    }
                    canvas.drawText(
                        ChartDataFormatter.formatValue(tot, cfg.valuePrefix, cfg.valueSuffix),
                        cx, cy + kp.textSize * 0.3f, kp,
                    )
                }
            }
            ChartType.COLUMN, ChartType.STACKED_COLUMN, ChartType.COMBO -> {
                val stacked = type == ChartType.STACKED_COLUMN
                val n = categories.size.coerceAtLeast(1)
                val maxV = ChartDataFormatter.niceMax(
                    if (stacked) (0 until n).maxOfOrNull { i -> series.sumOf { (it.getOrNull(i) ?: 0.0).coerceAtLeast(0.0) } } ?: 10.0
                    else series.flatten().maxOrNull()?.coerceAtLeast(1.0) ?: 10.0,
                )
                drawGrid(maxV)
                val slotW = pw / n
                val grpW = slotW * 0.68f
                val lineIdx = if (type == ChartType.COMBO && series.size > 1) series.lastIndex else -1
                val barSeries = series.indices.filter { it != lineIdx }
                val bp = Paint(Paint.ANTI_ALIAS_FLAG)
                for (i in 0 until n) {
                    val gl = padL + i * slotW + (slotW - grpW) * 0.5f
                    if (stacked) {
                        var yc = bottom
                        barSeries.forEach { sIdx ->
                            val bh = ((series[sIdx].getOrNull(i) ?: 0.0).coerceAtLeast(0.0) / maxV).toFloat() * ph
                            bp.color = colors[sIdx % colors.size]
                            canvas.drawRoundRect(RectF(gl, yc - bh, gl + grpW, yc), 6f, 6f, bp)
                            yc -= bh
                        }
                    } else {
                        val sw = grpW / barSeries.size.coerceAtLeast(1)
                        barSeries.forEachIndexed { bi, sIdx ->
                            val bh = ((series[sIdx].getOrNull(i) ?: 0.0).coerceAtLeast(0.0) / maxV).toFloat() * ph
                            bp.color = colors[sIdx % colors.size]
                            canvas.drawRoundRect(RectF(gl + bi * sw + 2f, bottom - bh, gl + (bi + 1) * sw - 2f, bottom), 6f, 6f, bp)
                        }
                    }
                    canvas.drawText(categories[i].take(8), padL + (i + 0.5f) * slotW, bottom + tickSize * 1.4f, xTickPaint)
                }
                if (lineIdx >= 0) {
                    val lp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = colors[lineIdx % colors.size]
                        strokeWidth = max(3f, height * 0.005f)
                        style = Paint.Style.STROKE
                        strokeCap = Paint.Cap.ROUND
                    }
                    val path = Path()
                    for (i in 0 until n) {
                        val x = padL + (i + 0.5f) * slotW
                        val y = bottom - ((series[lineIdx].getOrNull(i) ?: 0.0) / maxV).toFloat() * ph
                        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    canvas.drawPath(path, lp)
                }
            }
            ChartType.BAR, ChartType.STACKED_BAR -> {
                val stacked = type == ChartType.STACKED_BAR
                val n = categories.size.coerceAtLeast(1)
                val maxV = ChartDataFormatter.niceMax(
                    if (stacked) (0 until n).maxOfOrNull { i -> series.sumOf { (it.getOrNull(i) ?: 0.0).coerceAtLeast(0.0) } } ?: 10.0
                    else series.flatten().maxOrNull()?.coerceAtLeast(1.0) ?: 10.0,
                )
                val slotH = ph / n
                val grpH = slotH * 0.68f
                val bp = Paint(Paint.ANTI_ALIAS_FLAG)
                for (i in 0 until n) {
                    val gt = padT + i * slotH + (slotH - grpH) * 0.5f
                    canvas.drawText(categories[i].take(10), padL - 10f, gt + grpH * 0.65f, tickPaint)
                    if (stacked) {
                        var xc = padL
                        series.forEachIndexed { sIdx, vals ->
                            val bw = ((vals.getOrNull(i) ?: 0.0).coerceAtLeast(0.0) / maxV).toFloat() * pw
                            bp.color = colors[sIdx % colors.size]
                            canvas.drawRoundRect(RectF(xc, gt, xc + bw, gt + grpH), 6f, 6f, bp)
                            xc += bw
                        }
                    } else {
                        val sh = grpH / series.size.coerceAtLeast(1)
                        series.forEachIndexed { sIdx, vals ->
                            val bw = ((vals.getOrNull(i) ?: 0.0).coerceAtLeast(0.0) / maxV).toFloat() * pw
                            bp.color = colors[sIdx % colors.size]
                            canvas.drawRoundRect(RectF(padL, gt + sIdx * sh + 2f, padL + bw, gt + (sIdx + 1) * sh - 2f), 6f, 6f, bp)
                        }
                    }
                }
            }
            ChartType.HISTOGRAM -> {
                val bins = ChartDataFormatter.buildHistogramBins(data, cfg.histogramBins)
                val maxC = ChartDataFormatter.niceMax(bins.maxOfOrNull { it.count }?.toDouble()?.coerceAtLeast(1.0) ?: 1.0)
                drawGrid(maxC)
                val bw = pw / bins.size.coerceAtLeast(1)
                val bp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colors.firstOrNull() ?: Color.BLUE }
                bins.forEachIndexed { i, b ->
                    val bh = (b.count / maxC).toFloat() * ph
                    canvas.drawRoundRect(RectF(padL + i * bw + 1f, bottom - bh, padL + (i + 1) * bw - 1f, bottom), 4f, 4f, bp)
                }
            }
            ChartType.SCATTER -> {
                val pts = ChartDataFormatter.extractScatter(data)
                if (pts.isNotEmpty()) {
                    val (xMin, xMax) = ChartDataFormatter.niceMinMax(pts.minOf { it.x }, pts.maxOf { it.x })
                    val (yMin, yMax) = ChartDataFormatter.niceMinMax(pts.minOf { it.y }, pts.maxOf { it.y })
                    drawGrid(yMax)
                    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colors.firstOrNull() ?: Color.BLUE }
                    pts.forEach { pt ->
                        val cx = padL + ((pt.x - xMin) / (xMax - xMin).coerceAtLeast(1e-6)).toFloat() * pw
                        val cy = bottom - ((pt.y - yMin) / (yMax - yMin).coerceAtLeast(1e-6)).toFloat() * ph
                        canvas.drawCircle(cx, cy, max(6f, height * 0.013f), p)
                    }
                }
            }
            ChartType.BUBBLE -> {
                val bs = ChartDataFormatter.extractBubbles(data)
                if (bs.isNotEmpty()) {
                    val groups = bs.map { it.group }.distinct()
                    val (xMin, xMax) = ChartDataFormatter.niceMinMax(bs.minOf { it.x }, bs.maxOf { it.x })
                    val (yMin, yMax) = ChartDataFormatter.niceMinMax(bs.minOf { it.y }, bs.maxOf { it.y })
                    drawGrid(yMax)
                    val maxS = bs.maxOf { it.size }.coerceAtLeast(1.0)
                    val maxR = min(pw, ph) * 0.12f
                    val p = Paint(Paint.ANTI_ALIAS_FLAG)
                    bs.sortedByDescending { it.size }.forEach { b ->
                        val cx = padL + ((b.x - xMin) / (xMax - xMin).coerceAtLeast(1e-6)).toFloat() * pw
                        val cy = bottom - ((b.y - yMin) / (yMax - yMin).coerceAtLeast(1e-6)).toFloat() * ph
                        val r = maxR * 0.25f + sqrt(b.size / maxS).toFloat() * maxR * 0.75f
                        val c = colors[groups.indexOf(b.group).coerceAtLeast(0) % colors.size]
                        p.color = Color.argb(185, Color.red(c), Color.green(c), Color.blue(c))
                        canvas.drawCircle(cx, cy, r, p)
                    }
                }
            }
            ChartType.CANDLESTICK -> {
                val cs = ChartDataFormatter.extractOhlc(data)
                if (cs.isNotEmpty()) {
                    val (yMin, yMax) = ChartDataFormatter.niceMinMax(cs.minOf { it.low }, cs.maxOf { it.high })
                    val span = (yMax - yMin).coerceAtLeast(1e-6)
                    drawGrid(yMax)
                    val slotW = pw / cs.size
                    val bw = (slotW * 0.54f).coerceIn(6f, 40f)
                    val p = Paint(Paint.ANTI_ALIAS_FLAG)
                    cs.forEachIndexed { i, c ->
                        val cx = padL + (i + 0.5f) * slotW
                        val clr = (if (c.close >= c.open) cfg.bullishColorHex else cfg.bearishColorHex).toInt()
                        p.color = clr
                        p.strokeWidth = max(2f, height * 0.004f)
                        val pyH = bottom - ((c.high - yMin) / span).toFloat() * ph
                        val pyL = bottom - ((c.low - yMin) / span).toFloat() * ph
                        val pyO = bottom - ((c.open - yMin) / span).toFloat() * ph
                        val pyC = bottom - ((c.close - yMin) / span).toFloat() * ph
                        canvas.drawLine(cx, pyH, cx, pyL, p)
                        canvas.drawRoundRect(RectF(cx - bw / 2f, min(pyO, pyC), cx + bw / 2f, max(pyO, pyC).coerceAtLeast(min(pyO, pyC) + 3f)), 3f, 3f, p)
                        canvas.drawText(c.label.take(6), cx, bottom + tickSize * 1.4f, xTickPaint)
                    }
                }
            }
            ChartType.PIE_3D -> {
                val vals = data.rows.map { ChartDataFormatter.parseNumber(it.getOrNull(1), 0.0).coerceAtLeast(0.0) }
                val tot = vals.sum().coerceAtLeast(1e-6)
                val depthFactor = cfg.pieDepth3D.coerceIn(0.25f, 0.85f)
                val tiltRatio = (0.70f - depthFactor * 0.22f).coerceIn(0.46f, 0.66f)
                val rx = min(pw * 0.42f, ph * 0.46f / tiltRatio)
                val ry = rx * tiltRatio
                val extr = ry * (0.24f + depthFactor * 0.24f)
                val cx = padL + pw * 0.5f
                val cy = padT + ph * 0.5f - extr * 0.4f
                val p = Paint(Paint.ANTI_ALIAS_FLAG)

                // Ground shadow
                p.color = Color.argb(34, 0, 0, 0)
                canvas.drawOval(RectF(cx - rx * 1.02f, cy - ry * 0.94f + extr * 1.15f, cx + rx * 1.02f, cy + ry * 0.98f + extr * 1.15f), p)

                // Extruded dark side skirt
                var start = -90f
                vals.forEachIndexed { idx, v ->
                    val sw = (v / tot).toFloat() * 360f
                    val base = colors[idx % colors.size]
                    val dark = Color.rgb(
                        (Color.red(base) * 0.68f).toInt(),
                        (Color.green(base) * 0.68f).toInt(),
                        (Color.blue(base) * 0.68f).toInt(),
                    )
                    val steps = max(1, (sw / 3f).toInt())
                    val da = sw / steps
                    p.color = dark
                    for (k in 0 until steps) {
                        val r0 = (start + k * da) * PI / 180.0
                        val r1 = (start + (k + 1) * da) * PI / 180.0
                        val path = Path().apply {
                            moveTo(cx + rx * cos(r0).toFloat(), cy + ry * sin(r0).toFloat())
                            lineTo(cx + rx * cos(r1).toFloat(), cy + ry * sin(r1).toFloat())
                            lineTo(cx + rx * cos(r1).toFloat(), cy + ry * sin(r1).toFloat() + extr)
                            lineTo(cx + rx * cos(r0).toFloat(), cy + ry * sin(r0).toFloat() + extr)
                            close()
                        }
                        canvas.drawPath(path, p)
                    }
                    start += sw
                }

                // Elliptical top faces
                val oval = RectF(cx - rx, cy - ry, cx + rx, cy + ry)
                val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(80, 255, 255, 255)
                    style = Paint.Style.STROKE
                    strokeWidth = max(1f, height * 0.002f)
                }
                start = -90f
                vals.forEachIndexed { idx, v ->
                    val sw = (v / tot).toFloat() * 360f
                    p.color = colors[idx % colors.size]
                    canvas.drawArc(oval, start, max(0.5f, sw - 0.8f), true, p)
                    canvas.drawArc(oval, start, max(0.5f, sw - 0.8f), true, strokePaint)
                    start += sw
                }
            }
            else -> {
                val stacked = type == ChartType.STACKED_AREA
                val filled = type == ChartType.AREA || stacked || type == ChartType.SHAPED_AREA
                val n = categories.size.coerceAtLeast(1)
                val maxV = ChartDataFormatter.niceMax(
                    if (stacked || type == ChartType.SHAPED_AREA) {
                        (0 until n).maxOfOrNull { i -> series.sumOf { (it.getOrNull(i) ?: 0.0).coerceAtLeast(0.0) } } ?: 10.0
                    } else series.flatten().maxOrNull()?.coerceAtLeast(1.0) ?: 10.0,
                )
                drawGrid(maxV)
                val lp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = max(3f, height * 0.005f)
                    strokeCap = Paint.Cap.ROUND
                    strokeJoin = Paint.Join.ROUND
                }
                val fp = Paint(Paint.ANTI_ALIAS_FLAG)
                series.forEachIndexed { sIdx, vals ->
                    val c = colors[sIdx % colors.size]
                    val path = Path()
                    val fillPath = Path()
                    for (i in 0 until n) {
                        val v = if (stacked || type == ChartType.SHAPED_AREA) {
                            (0..sIdx).sumOf { (series[it].getOrNull(i) ?: 0.0).coerceAtLeast(0.0) }
                        } else (vals.getOrNull(i) ?: 0.0)
                        val x = if (n == 1) padL + pw / 2f else padL + pw * (i.toFloat() / (n - 1))
                        val y = bottom - ((v / maxV).toFloat().coerceIn(0f, 1f)) * ph
                        if (i == 0) { path.moveTo(x, y); fillPath.moveTo(x, bottom); fillPath.lineTo(x, y) }
                        else { path.lineTo(x, y); fillPath.lineTo(x, y) }
                    }
                    fillPath.lineTo(padL + pw, bottom)
                    fillPath.close()
                    if (filled) {
                        val alpha = if (type == ChartType.SHAPED_AREA && cfg.shapedAreaMode != ShapedAreaMode.STEPPED) 180 else 92
                        fp.shader = LinearGradient(
                            0f, padT, 0f, bottom,
                            Color.argb(alpha, Color.red(c), Color.green(c), Color.blue(c)),
                            Color.argb(18, Color.red(c), Color.green(c), Color.blue(c)),
                            Shader.TileMode.CLAMP,
                        )
                        canvas.drawPath(fillPath, fp)
                        fp.shader = null
                    }
                    lp.color = c
                    canvas.drawPath(path, lp)
                }
                categories.forEachIndexed { i, lbl ->
                    val x = if (n == 1) padL + pw / 2f else padL + pw * (i.toFloat() / (n - 1))
                    canvas.drawText(lbl.take(8), x, bottom + tickSize * 1.4f, xTickPaint)
                }
            }
        }

        if (cfg.legendPosition != LegendPosition.HIDDEN) {
            val entries = buildLegendEntries(document)
            val legendPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = subColor
                textSize = tickSize * 1.05f
            }
            val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG)
            var lx = padH
            val ly = height - height * 0.042f
            entries.take(6).forEach { e ->
                dotPaint.color = e.colorHex.toInt()
                val sz = tickSize * 0.9f
                canvas.drawRoundRect(RectF(lx, ly - sz, lx + sz, ly), 3f, 3f, dotPaint)
                val txt = if (e.detail.isNotBlank()) "${e.label} (${e.detail})" else e.label
                canvas.drawText(txt, lx + sz + 6f, ly - 1f, legendPaint)
                lx += legendPaint.measureText(txt) + sz + 26f
            }
        }
    }
}
