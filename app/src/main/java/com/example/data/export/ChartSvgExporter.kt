package com.example.data.export

import com.example.data.ChartDataFormatter
import com.example.data.sheets.SheetsRepository
import com.example.model.ChartDocument
import com.example.model.ChartType
import com.example.model.LegendPosition
import com.example.model.ShapedAreaMode
import com.example.ui.charts.buildLegendEntries
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

object ChartSvgExporter {

    private fun hex(argb: Long): String = String.format(Locale.US, "#%06X", argb and 0xFFFFFFL)

    private fun esc(s: String): String = s
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")

    fun generateSvg(
        document: ChartDocument,
        width: Int = 800,
        height: Int = 520,
        transparentBg: Boolean = false,
        bgColorHex: Long = 0xFFFFFFFF,
    ): String {
        val cfg = document.config
        val data = document.data
        val type = document.chartType
        val isDark = !transparentBg && isDarkColor(bgColorHex)
        val textColor = if (isDark) "#E2E2E6" else "#1F1F1F"
        val subColor = if (isDark) "#C4C7C5" else "#5F6368"
        val gridColor = if (isDark) "#444746" else "#DADCE0"

        val padL = if (type == ChartType.BAR || type == ChartType.STACKED_BAR) 96f else 64f
        val padR = 32f
        val padT = if (cfg.subtitle.isNotBlank()) 86f else 64f
        val padB = if (cfg.legendPosition == LegendPosition.BOTTOM) 86f else 52f
        val pw = (width - padL - padR).coerceAtLeast(100f)
        val ph = (height - padT - padB).coerceAtLeast(100f)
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
        }

        val sb = StringBuilder()
        sb.appendLine("""<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 $width $height" width="$width" height="$height" font-family="Plus Jakarta Sans, Roboto, Arial, sans-serif">""")
        if (!transparentBg) {
            sb.appendLine("""  <rect width="$width" height="$height" rx="18" fill="${hex(bgColorHex)}"/>""")
        }
        sb.appendLine("""  <text x="32" y="38" font-size="20" font-weight="700" fill="$textColor">${esc(cfg.title)}</text>""")
        if (cfg.subtitle.isNotBlank()) {
            sb.appendLine("""  <text x="32" y="60" font-size="13" fill="$subColor">${esc(cfg.subtitle)}</text>""")
        }

        val categories = ChartDataFormatter.extractCategories(data)
        val series = ChartDataFormatter.extractNumericSeries(data)

        when (type) {
            ChartType.LINE, ChartType.SMOOTH_LINE, ChartType.AREA, ChartType.STACKED_AREA -> {
                val stacked = type == ChartType.STACKED_AREA
                val filled = type == ChartType.AREA || stacked
                val n = categories.size.coerceAtLeast(1)
                val maxVal = ChartDataFormatter.niceMax(
                    if (stacked) {
                        if (cfg.normalizeStacked) 100.0
                        else (0 until n).maxOfOrNull { i -> series.sumOf { (it.getOrNull(i) ?: 0.0).coerceAtLeast(0.0) } } ?: 10.0
                    } else series.flatten().maxOrNull()?.coerceAtLeast(1.0) ?: 10.0,
                )
                appendGrid(sb, padL, padT, pw, ph, maxVal, gridColor, subColor, cfg.showGridLines, cfg.valuePrefix, cfg.valueSuffix)
                fun xOf(i: Int) = if (n == 1) padL + pw / 2f else padL + pw * (i.toFloat() / (n - 1))
                fun yOf(v: Double) = bottom - ((v / maxVal).toFloat().coerceIn(0f, 1f)) * ph

                if (stacked) {
                    val cum = Array(series.size) { DoubleArray(n) }
                    for (i in 0 until n) {
                        val tot = if (cfg.normalizeStacked) series.sumOf { (it.getOrNull(i) ?: 0.0).coerceAtLeast(0.0) }.coerceAtLeast(1e-6) else 1.0
                        var acc = 0.0
                        for (s in series.indices) {
                            val raw = (series[s].getOrNull(i) ?: 0.0).coerceAtLeast(0.0)
                            acc += if (cfg.normalizeStacked) (raw / tot) * 100.0 else raw
                            cum[s][i] = acc
                        }
                    }
                    for (s in series.indices.reversed()) {
                        val topPts = (0 until n).map { i -> xOf(i) to yOf(cum[s][i]) }
                        val basePts = (0 until n).map { i -> xOf(i) to yOf(if (s == 0) 0.0 else cum[s - 1][i]) }
                        val dTop = polylinePathD(topPts)
                        val dFill = dTop + " " + basePts.reversed().joinToString(" ") { "L${f(it.first)},${f(it.second)}" } + " Z"
                        val c = hex(colors[s % colors.size])
                        sb.appendLine("""  <path d="$dFill" fill="$c" fill-opacity="0.45"/>""")
                        sb.appendLine("""  <path d="$dTop" fill="none" stroke="$c" stroke-width="2.6" stroke-linecap="round"/>""")
                    }
                } else {
                    series.forEachIndexed { sIdx, vals ->
                        val pts = vals.mapIndexed { i, v -> xOf(i) to yOf(v) }
                        val dLine = if (type == ChartType.SMOOTH_LINE || filled) smoothPathD(pts) else polylinePathD(pts)
                        val c = hex(colors[sIdx % colors.size])
                        if (filled && pts.isNotEmpty()) {
                            val dFill = "$dLine L${f(pts.last().first)},${f(bottom)} L${f(pts.first().first)},${f(bottom)} Z"
                            sb.appendLine("""  <path d="$dFill" fill="$c" fill-opacity="0.24"/>""")
                        }
                        sb.appendLine("""  <path d="$dLine" fill="none" stroke="$c" stroke-width="3" stroke-linecap="round" stroke-linejoin="round"/>""")
                        if (cfg.showMarkers) {
                            pts.forEach { (px, py) ->
                                sb.appendLine("""  <circle cx="${f(px)}" cy="${f(py)}" r="4" fill="$c" stroke="${hex(bgColorHex)}" stroke-width="1.5"/>""")
                            }
                        }
                    }
                }
                appendXLabels(sb, categories, padL, pw, bottom, subColor, pointMode = true)
            }
            ChartType.SHAPED_AREA -> {
                val n = categories.size.coerceAtLeast(1)
                val totals = (0 until n).map { i -> series.sumOf { (it.getOrNull(i) ?: 0.0).coerceAtLeast(0.0) } }
                val maxT = (totals.maxOrNull() ?: 10.0).coerceAtLeast(1.0)
                fun xOf(i: Int) = if (n == 1) padL + pw / 2f else padL + pw * (i.toFloat() / (n - 1))
                val cy = padT + ph * 0.5f
                val maxH = ph * 0.85f
                series.forEachIndexed { sIdx, _ ->
                    val c = hex(colors[sIdx % colors.size])
                    val upper = mutableListOf<Pair<Float, Float>>()
                    val lower = mutableListOf<Pair<Float, Float>>()
                    for (i in 0 until n) {
                        val tot = totals[i].coerceAtLeast(1e-6)
                        val start = (0 until sIdx).sumOf { (series[it].getOrNull(i) ?: 0.0).coerceAtLeast(0.0) }
                        val v = (series[sIdx].getOrNull(i) ?: 0.0).coerceAtLeast(0.0)
                        val bh = maxH * (if (cfg.shapedAreaMode == ShapedAreaMode.RIBBON) (tot / maxT).toFloat().coerceIn(0.35f, 1f) else (tot / maxT).toFloat())
                        val yb = cy + bh * 0.5f
                        upper.add(xOf(i) to (yb - ((start + v) / tot).toFloat() * bh))
                        lower.add(xOf(i) to (yb - (start / tot).toFloat() * bh))
                    }
                    val d = polylinePathD(upper) + " " + lower.reversed().joinToString(" ") { "L${f(it.first)},${f(it.second)}" } + " Z"
                    sb.appendLine("""  <path d="$d" fill="$c" fill-opacity="0.8"/>""")
                }
                appendXLabels(sb, categories, padL, pw, bottom, subColor, pointMode = true)
            }
            ChartType.PIE_3D -> {
                val vals = data.rows.map { ChartDataFormatter.parseNumber(it.getOrNull(1), 0.0).coerceAtLeast(0.0) }
                val total = vals.sum().coerceAtLeast(1e-6)
                val depthFactor = cfg.pieDepth3D.coerceIn(0.25f, 0.85f)
                val tiltRatio = (0.70f - depthFactor * 0.22f).coerceIn(0.46f, 0.66f)
                val rx = min(pw * 0.42f, ph * 0.46f / tiltRatio)
                val ry = rx * tiltRatio
                val extr = ry * (0.24f + depthFactor * 0.22f)
                val cx = padL + pw * 0.5f
                val cy = padT + ph * 0.5f - extr * 0.4f
                sb.appendLine("""  <ellipse cx="${f(cx)}" cy="${f(cy + extr * 1.05f)}" rx="${f(rx)}" ry="${f(ry)}" fill="#000000" fill-opacity="0.12"/>""")
                // Shaded lower skirt
                var ang = -90.0
                vals.forEachIndexed { i, v ->
                    val sweep = (v / total) * 360.0
                    val sr = ang * PI / 180.0
                    val er = (ang + sweep) * PI / 180.0
                    val x1 = cx + rx * cos(sr).toFloat()
                    val y1 = cy + ry * sin(sr).toFloat()
                    val x2 = cx + rx * cos(er).toFloat()
                    val y2 = cy + ry * sin(er).toFloat()
                    val large = if (sweep > 180.0) 1 else 0
                    val baseClr = colors[i % colors.size]
                    val r = (((baseClr shr 16) and 0xFF) * 0.68).toInt().coerceIn(0, 255)
                    val g = (((baseClr shr 8) and 0xFF) * 0.68).toInt().coerceIn(0, 255)
                    val b = ((baseClr and 0xFF) * 0.68).toInt().coerceIn(0, 255)
                    val skirtHex = String.format(Locale.US, "#%02X%02X%02X", r, g, b)
                    val dSkirt = "M${f(x1)},${f(y1)} A${f(rx)},${f(ry)} 0 $large,1 ${f(x2)},${f(y2)} L${f(x2)},${f(y2 + extr)} A${f(rx)},${f(ry)} 0 $large,0 ${f(x1)},${f(y1 + extr)} Z"
                    sb.appendLine("""  <path d="$dSkirt" fill="$skirtHex"/>""")
                    ang += sweep
                }
                // Elliptical top faces
                ang = -90.0
                vals.forEachIndexed { i, v ->
                    val sweep = (v / total) * 360.0
                    val sr = ang * PI / 180.0
                    val er = (ang + sweep) * PI / 180.0
                    val x1 = cx + rx * cos(sr).toFloat()
                    val y1 = cy + ry * sin(sr).toFloat()
                    val x2 = cx + rx * cos(er).toFloat()
                    val y2 = cy + ry * sin(er).toFloat()
                    val large = if (sweep > 180.0) 1 else 0
                    val dTop = "M${f(cx)},${f(cy)} L${f(x1)},${f(y1)} A${f(rx)},${f(ry)} 0 $large,1 ${f(x2)},${f(y2)} Z"
                    sb.appendLine("""  <path d="$dTop" fill="${hex(colors[i % colors.size])}" stroke="#FFFFFF" stroke-opacity="0.35" stroke-width="1.2"/>""")
                    ang += sweep
                }
            }
            ChartType.COLUMN, ChartType.STACKED_COLUMN, ChartType.COMBO -> {
                val stacked = type == ChartType.STACKED_COLUMN
                val n = categories.size.coerceAtLeast(1)
                val maxVal = ChartDataFormatter.niceMax(
                    if (stacked) (0 until n).maxOfOrNull { i -> series.sumOf { (it.getOrNull(i) ?: 0.0).coerceAtLeast(0.0) } } ?: 10.0
                    else series.flatten().maxOrNull()?.coerceAtLeast(1.0) ?: 10.0,
                )
                appendGrid(sb, padL, padT, pw, ph, maxVal, gridColor, subColor, cfg.showGridLines, cfg.valuePrefix, cfg.valueSuffix)
                val slotW = pw / n
                val grpW = slotW * 0.68f
                val isCombo = type == ChartType.COMBO
                val lineIdx = if (isCombo && series.size > 1) series.lastIndex else -1
                val barSeries = series.indices.filter { it != lineIdx }
                for (i in 0 until n) {
                    val gl = padL + i * slotW + (slotW - grpW) * 0.5f
                    if (stacked) {
                        var yc = bottom
                        barSeries.forEach { sIdx ->
                            val v = (series[sIdx].getOrNull(i) ?: 0.0).coerceAtLeast(0.0)
                            val bh = (v / maxVal).toFloat() * ph
                            yc -= bh
                            sb.appendLine("""  <rect x="${f(gl)}" y="${f(yc)}" width="${f(grpW)}" height="${f(bh)}" rx="4" fill="${hex(colors[sIdx % colors.size])}"/>""")
                        }
                    } else {
                        val sw = (grpW / barSeries.size.coerceAtLeast(1))
                        barSeries.forEachIndexed { bi, sIdx ->
                            val v = (series[sIdx].getOrNull(i) ?: 0.0).coerceAtLeast(0.0)
                            val bh = (v / maxVal).toFloat() * ph
                            val bx = gl + bi * sw + 1f
                            sb.appendLine("""  <rect x="${f(bx)}" y="${f(bottom - bh)}" width="${f((sw - 2f).coerceAtLeast(2f))}" height="${f(bh)}" rx="4" fill="${hex(colors[sIdx % colors.size])}"/>""")
                        }
                    }
                }
                if (lineIdx >= 0) {
                    val pts = (0 until n).map { i ->
                        val v = (series[lineIdx].getOrNull(i) ?: 0.0).coerceAtLeast(0.0)
                        (padL + (i + 0.5f) * slotW) to (bottom - (v / maxVal).toFloat() * ph)
                    }
                    sb.appendLine("""  <path d="${smoothPathD(pts)}" fill="none" stroke="${hex(colors[lineIdx % colors.size])}" stroke-width="3"/>""")
                }
                appendXLabels(sb, categories, padL, pw, bottom, subColor, pointMode = false)
            }
            ChartType.BAR, ChartType.STACKED_BAR -> {
                val stacked = type == ChartType.STACKED_BAR
                val n = categories.size.coerceAtLeast(1)
                val maxVal = ChartDataFormatter.niceMax(
                    if (stacked) (0 until n).maxOfOrNull { i -> series.sumOf { (it.getOrNull(i) ?: 0.0).coerceAtLeast(0.0) } } ?: 10.0
                    else series.flatten().maxOrNull()?.coerceAtLeast(1.0) ?: 10.0,
                )
                val slotH = ph / n
                val grpH = slotH * 0.68f
                for (i in 0 until n) {
                    val gt = padT + i * slotH + (slotH - grpH) * 0.5f
                    sb.appendLine("""  <text x="${f(padL - 8f)}" y="${f(gt + grpH * 0.6f)}" text-anchor="end" font-size="11" fill="$subColor">${esc(categories[i].take(10))}</text>""")
                    if (stacked) {
                        var xc = padL
                        series.forEachIndexed { sIdx, vals ->
                            val v = (vals.getOrNull(i) ?: 0.0).coerceAtLeast(0.0)
                            val bw = (v / maxVal).toFloat() * pw
                            sb.appendLine("""  <rect x="${f(xc)}" y="${f(gt)}" width="${f(bw)}" height="${f(grpH)}" rx="4" fill="${hex(colors[sIdx % colors.size])}"/>""")
                            xc += bw
                        }
                    } else {
                        val sh = grpH / series.size.coerceAtLeast(1)
                        series.forEachIndexed { sIdx, vals ->
                            val v = (vals.getOrNull(i) ?: 0.0).coerceAtLeast(0.0)
                            val bw = (v / maxVal).toFloat() * pw
                            sb.appendLine("""  <rect x="${f(padL)}" y="${f(gt + sIdx * sh + 1f)}" width="${f(bw)}" height="${f((sh - 2f).coerceAtLeast(2f))}" rx="4" fill="${hex(colors[sIdx % colors.size])}"/>""")
                        }
                    }
                }
            }
            ChartType.HISTOGRAM -> {
                val bins = ChartDataFormatter.buildHistogramBins(data, cfg.histogramBins)
                val maxC = ChartDataFormatter.niceMax(bins.maxOfOrNull { it.count }?.toDouble()?.coerceAtLeast(1.0) ?: 1.0)
                appendGrid(sb, padL, padT, pw, ph, maxC, gridColor, subColor, cfg.showGridLines, "", "")
                val bw = pw / bins.size.coerceAtLeast(1)
                val c = hex(colors.firstOrNull() ?: 0xFF0B57D0)
                bins.forEachIndexed { i, b ->
                    val bh = (b.count / maxC).toFloat() * ph
                    sb.appendLine("""  <rect x="${f(padL + i * bw + 1f)}" y="${f(bottom - bh)}" width="${f((bw - 2f).coerceAtLeast(2f))}" height="${f(bh)}" rx="3" fill="$c"/>""")
                }
            }
            ChartType.PIE, ChartType.DONUT -> {
                val vals = data.rows.map { ChartDataFormatter.parseNumber(it.getOrNull(1), 0.0).coerceAtLeast(0.0) }
                val total = vals.sum().coerceAtLeast(1e-6)
                val cx = padL + pw * 0.5f
                val cy = padT + ph * 0.5f
                val r = min(pw, ph) * 0.44f
                var angle = -90.0
                vals.forEachIndexed { i, v ->
                    val sweep = (v / total) * 360.0
                    val startRad = angle * PI / 180.0
                    val endRad = (angle + sweep) * PI / 180.0
                    val x1 = cx + r * cos(startRad).toFloat()
                    val y1 = cy + r * sin(startRad).toFloat()
                    val x2 = cx + r * cos(endRad).toFloat()
                    val y2 = cy + r * sin(endRad).toFloat()
                    val large = if (sweep > 180.0) 1 else 0
                    val d = "M${f(cx)},${f(cy)} L${f(x1)},${f(y1)} A${f(r)},${f(r)} 0 $large,1 ${f(x2)},${f(y2)} Z"
                    sb.appendLine("""  <path d="$d" fill="${hex(colors[i % colors.size])}" stroke="${hex(bgColorHex)}" stroke-width="2"/>""")
                    angle += sweep
                }
                if (type == ChartType.DONUT) {
                    val ir = r * cfg.donutHoleRatio.coerceIn(0.3f, 0.78f)
                    sb.appendLine("""  <circle cx="${f(cx)}" cy="${f(cy)}" r="${f(ir)}" fill="${hex(bgColorHex)}"/>""")
                    sb.appendLine("""  <text x="${f(cx)}" y="${f(cy + 6f)}" text-anchor="middle" font-size="22" font-weight="700" fill="$textColor">${esc(ChartDataFormatter.formatValue(total, cfg.valuePrefix, cfg.valueSuffix))}</text>""")
                }
            }
            ChartType.SCATTER -> {
                val pts = ChartDataFormatter.extractScatter(data)
                if (pts.isNotEmpty()) {
                    val (xMin, xMax) = ChartDataFormatter.niceMinMax(pts.minOf { it.x }, pts.maxOf { it.x })
                    val (yMin, yMax) = ChartDataFormatter.niceMinMax(pts.minOf { it.y }, pts.maxOf { it.y })
                    val c = hex(colors.firstOrNull() ?: 0xFF0B57D0)
                    pts.forEach { pt ->
                        val px = padL + ((pt.x - xMin) / (xMax - xMin).coerceAtLeast(1e-6)).toFloat() * pw
                        val py = bottom - ((pt.y - yMin) / (yMax - yMin).coerceAtLeast(1e-6)).toFloat() * ph
                        sb.appendLine("""  <circle cx="${f(px)}" cy="${f(py)}" r="6" fill="$c" fill-opacity="0.86" stroke="${hex(bgColorHex)}" stroke-width="1.5"/>""")
                    }
                }
            }
            ChartType.BUBBLE -> {
                val bs = ChartDataFormatter.extractBubbles(data)
                if (bs.isNotEmpty()) {
                    val groups = bs.map { it.group }.distinct()
                    val (xMin, xMax) = ChartDataFormatter.niceMinMax(bs.minOf { it.x }, bs.maxOf { it.x })
                    val (yMin, yMax) = ChartDataFormatter.niceMinMax(bs.minOf { it.y }, bs.maxOf { it.y })
                    val maxS = bs.maxOf { it.size }.coerceAtLeast(1.0)
                    val maxR = min(pw, ph) * 0.12f
                    bs.sortedByDescending { it.size }.forEach { b ->
                        val px = padL + ((b.x - xMin) / (xMax - xMin).coerceAtLeast(1e-6)).toFloat() * pw
                        val py = bottom - ((b.y - yMin) / (yMax - yMin).coerceAtLeast(1e-6)).toFloat() * ph
                        val r = 10f + sqrt(b.size / maxS).toFloat() * (maxR - 10f)
                        val gi = groups.indexOf(b.group).coerceAtLeast(0)
                        sb.appendLine("""  <circle cx="${f(px)}" cy="${f(py)}" r="${f(r)}" fill="${hex(colors[gi % colors.size])}" fill-opacity="0.72"/>""")
                    }
                }
            }
            ChartType.CANDLESTICK -> {
                val cs = ChartDataFormatter.extractOhlc(data)
                if (cs.isNotEmpty()) {
                    val (yMin, yMax) = ChartDataFormatter.niceMinMax(cs.minOf { it.low }, cs.maxOf { it.high })
                    val span = (yMax - yMin).coerceAtLeast(1e-6)
                    val slotW = pw / cs.size
                    val bw = (slotW * 0.56f).coerceIn(6f, 28f)
                    fun py(v: Double) = bottom - ((v - yMin) / span).toFloat() * ph
                    cs.forEachIndexed { i, c ->
                        val cx = padL + (i + 0.5f) * slotW
                        val clr = hex(if (c.close >= c.open) cfg.bullishColorHex else cfg.bearishColorHex)
                        sb.appendLine("""  <line x1="${f(cx)}" y1="${f(py(c.high))}" x2="${f(cx)}" y2="${f(py(c.low))}" stroke="$clr" stroke-width="2"/>""")
                        val top = min(py(c.open), py(c.close))
                        val h = max(3f, kotlin.math.abs(py(c.close) - py(c.open)))
                        sb.appendLine("""  <rect x="${f(cx - bw / 2f)}" y="${f(top)}" width="${f(bw)}" height="${f(h)}" rx="2" fill="$clr"/>""")
                    }
                    appendXLabels(sb, cs.map { it.label }, padL, pw, bottom, subColor, pointMode = false)
                }
            }
        }

        if (cfg.legendPosition != LegendPosition.HIDDEN) {
            val entries = buildLegendEntries(document)
            var lx = 32f
            val ly = (height - 22f)
            entries.take(6).forEach { e ->
                sb.appendLine("""  <rect x="${f(lx)}" y="${f(ly - 10f)}" width="11" height="11" rx="3" fill="${hex(e.colorHex)}"/>""")
                val label = if (e.detail.isNotBlank()) "${e.label} (${e.detail})" else e.label
                sb.appendLine("""  <text x="${f(lx + 16f)}" y="${f(ly)}" font-size="11.5" fill="$subColor">${esc(label)}</text>""")
                lx += (label.length * 7.2f + 36f).coerceAtLeast(80f)
            }
        }

        sb.appendLine("</svg>")
        return sb.toString()
    }

    fun generateHtml(document: ChartDocument, bgColorHex: Long = 0xFFFFFFFF): String {
        val svg = generateSvg(document, 860, 540, transparentBg = false, bgColorHex = bgColorHex)
        val headers = document.data.headers.joinToString("") { "<th>${esc(it)}</th>" }
        val rows = document.data.rows.joinToString("\n") { row ->
            "<tr>${row.joinToString("") { "<td>${esc(it)}</td>" }}</tr>"
        }
        return """<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="UTF-8">
<meta name="viewport" content="width=device-width, initial-scale=1.0">
<title>${esc(document.config.title)}</title>
<style>
  body { font-family: system-ui, -apple-system, sans-serif; margin: 24px; background: #F8FAFD; color: #1F1F1F; }
  .card { max-width: 900px; margin: 0 auto; background: #FFF; border-radius: 20px; padding: 20px; box-shadow: 0 2px 12px rgba(0,0,0,0.08); }
  svg { width: 100%; height: auto; display: block; }
  table { width: 100%; border-collapse: collapse; margin-top: 20px; font-size: 13px; }
  th, td { border-bottom: 1px solid #E0E3E7; padding: 8px 10px; text-align: left; }
  th { background: #F0F4F9; font-weight: 600; }
</style>
</head>
<body>
<div class="card">
$svg
<table>
<thead><tr>$headers</tr></thead>
<tbody>
$rows
</tbody>
</table>
</div>
</body>
</html>"""
    }

    fun generateJson(document: ChartDocument, sheetsRepo: SheetsRepository): String {
        val root = JSONObject()
        root.put("chartType", document.chartType.name)
        root.put("displayName", document.chartType.displayName)
        root.put("title", document.config.title)
        root.put("subtitle", document.config.subtitle)
        root.put("legendPosition", document.config.legendPosition.name)
        root.put("legendFormat", document.config.legendFormat.name)
        root.put("googleSheetsSpec", sheetsRepo.buildSheetsChartSpecJson(0, document))
        val headersArr = JSONArray().apply { document.data.headers.forEach { put(it) } }
        val rowsArr = JSONArray().apply {
            document.data.rows.forEach { r -> put(JSONArray().apply { r.forEach { put(it) } }) }
        }
        root.put("data", JSONObject().put("headers", headersArr).put("rows", rowsArr))
        return root.toString(2)
    }

    private fun appendGrid(
        sb: StringBuilder,
        padL: Float,
        padT: Float,
        pw: Float,
        ph: Float,
        maxVal: Double,
        gridColor: String,
        subColor: String,
        showGrid: Boolean,
        prefix: String,
        suffix: String,
    ) {
        val steps = 4
        for (i in 0..steps) {
            val frac = i.toFloat() / steps
            val y = padT + ph - frac * ph
            if (showGrid || i == 0) {
                val dash = if (i == 0) "" else """ stroke-dasharray="4 4""""
                sb.appendLine("""  <line x1="${f(padL)}" y1="${f(y)}" x2="${f(padL + pw)}" y2="${f(y)}" stroke="$gridColor" stroke-width="1"$dash/>""")
            }
            val lbl = ChartDataFormatter.formatValue(maxVal * frac, prefix, suffix)
            sb.appendLine("""  <text x="${f(padL - 8f)}" y="${f(y + 4f)}" text-anchor="end" font-size="11" fill="$subColor">${esc(lbl)}</text>""")
        }
    }

    private fun appendXLabels(
        sb: StringBuilder,
        categories: List<String>,
        padL: Float,
        pw: Float,
        bottom: Float,
        subColor: String,
        pointMode: Boolean,
    ) {
        categories.forEachIndexed { i, lbl ->
            val x = if (pointMode) {
                if (categories.size <= 1) padL + pw * 0.5f else padL + pw * (i.toFloat() / (categories.size - 1))
            } else {
                padL + pw * ((i + 0.5f) / categories.size.coerceAtLeast(1))
            }
            sb.appendLine("""  <text x="${f(x)}" y="${f(bottom + 20f)}" text-anchor="middle" font-size="11" fill="$subColor">${esc(lbl.take(8))}</text>""")
        }
    }

    private fun polylinePathD(pts: List<Pair<Float, Float>>): String {
        if (pts.isEmpty()) return ""
        return "M${f(pts[0].first)},${f(pts[0].second)} " + pts.drop(1).joinToString(" ") { "L${f(it.first)},${f(it.second)}" }
    }

    private fun smoothPathD(pts: List<Pair<Float, Float>>): String {
        if (pts.isEmpty()) return ""
        if (pts.size < 3) return polylinePathD(pts)
        val sb = StringBuilder("M${f(pts[0].first)},${f(pts[0].second)}")
        for (i in 0 until pts.size - 1) {
            val p0 = pts[max(0, i - 1)]
            val p1 = pts[i]
            val p2 = pts[i + 1]
            val p3 = pts[min(pts.lastIndex, i + 2)]
            val c1x = p1.first + (p2.first - p0.first) * 0.2f
            val c1y = p1.second + (p2.second - p0.second) * 0.2f
            val c2x = p2.first - (p3.first - p1.first) * 0.2f
            val c2y = p2.second - (p3.second - p1.second) * 0.2f
            sb.append(" C${f(c1x)},${f(c1y)} ${f(c2x)},${f(c2y)} ${f(p2.first)},${f(p2.second)}")
        }
        return sb.toString()
    }

    private fun f(v: Float): String = String.format(Locale.US, "%.1f", v)

    private fun isDarkColor(argb: Long): Boolean {
        val r = ((argb shr 16) and 0xFF) / 255f
        val g = ((argb shr 8) and 0xFF) / 255f
        val b = (argb and 0xFF) / 255f
        return (0.299f * r + 0.587f * g + 0.114f * b) < 0.45f
    }
}
