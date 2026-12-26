package com.example.ui.charts

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import com.example.model.ChartType

@Composable
fun ChartMiniIcon(
    type: ChartType,
    primaryColor: Color,
    secondaryColor: Color,
    tertiaryColor: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val pad = w * 0.1f
        val left = pad
        val right = w - pad
        val top = pad
        val bottom = h - pad
        val pw = right - left
        val ph = bottom - top

        when (type) {
            ChartType.LINE -> {
                val p1 = Path().apply {
                    moveTo(left, bottom - ph * 0.2f)
                    lineTo(left + pw * 0.35f, bottom - ph * 0.65f)
                    lineTo(left + pw * 0.68f, bottom - ph * 0.42f)
                    lineTo(right, top + ph * 0.12f)
                }
                val p2 = Path().apply {
                    moveTo(left, bottom - ph * 0.1f)
                    lineTo(left + pw * 0.38f, bottom - ph * 0.32f)
                    lineTo(left + pw * 0.7f, bottom - ph * 0.2f)
                    lineTo(right, bottom - ph * 0.55f)
                }
                drawPath(p2, secondaryColor, style = Stroke(2.6f, cap = StrokeCap.Round))
                drawPath(p1, primaryColor, style = Stroke(3.2f, cap = StrokeCap.Round))
            }
            ChartType.SMOOTH_LINE -> {
                val pts = listOf(
                    Offset(left, bottom - ph * 0.22f),
                    Offset(left + pw * 0.33f, bottom - ph * 0.72f),
                    Offset(left + pw * 0.66f, bottom - ph * 0.38f),
                    Offset(right, top + ph * 0.12f),
                )
                drawPath(buildSmoothPath(pts, 0.48f), primaryColor, style = Stroke(3.4f, cap = StrokeCap.Round))
                drawCircle(secondaryColor, 3.8f, pts[1])
                drawCircle(tertiaryColor, 3.8f, pts[3])
            }
            ChartType.COMBO -> {
                val bw = pw * 0.18f
                val vals = listOf(0.45f, 0.75f, 0.58f, 0.88f)
                vals.forEachIndexed { i, v ->
                    val x = left + i * pw * 0.25f + pw * 0.03f
                    drawRoundRect(
                        primaryColor.copy(alpha = 0.82f),
                        Offset(x, bottom - ph * v),
                        Size(bw, ph * v),
                        CornerRadius(3f, 3f),
                    )
                }
                val pts = listOf(0.32f, 0.52f, 0.66f, 0.90f).mapIndexed { i, v ->
                    Offset(left + i * pw * 0.25f + bw * 0.5f + pw * 0.03f, bottom - ph * v)
                }
                drawPath(buildSmoothPath(pts, 0.35f), tertiaryColor, style = Stroke(3f, cap = StrokeCap.Round))
            }
            ChartType.AREA -> {
                val pts = listOf(
                    Offset(left, bottom - ph * 0.3f),
                    Offset(left + pw * 0.35f, bottom - ph * 0.72f),
                    Offset(left + pw * 0.68f, bottom - ph * 0.52f),
                    Offset(right, top + ph * 0.12f),
                )
                val line = buildSmoothPath(pts, 0.42f)
                val fill = Path().apply {
                    addPath(line); lineTo(right, bottom); lineTo(left, bottom); close()
                }
                drawPath(fill, primaryColor.copy(alpha = 0.32f))
                drawPath(line, primaryColor, style = Stroke(3f, cap = StrokeCap.Round))
            }
            ChartType.STACKED_AREA -> {
                val pTop = Path().apply {
                    moveTo(left, bottom - ph * 0.52f); lineTo(left + pw * 0.5f, top + ph * 0.12f); lineTo(right, top + ph * 0.22f)
                    lineTo(right, bottom); lineTo(left, bottom); close()
                }
                val pMid = Path().apply {
                    moveTo(left, bottom - ph * 0.25f); lineTo(left + pw * 0.5f, bottom - ph * 0.48f); lineTo(right, bottom - ph * 0.35f)
                    lineTo(right, bottom); lineTo(left, bottom); close()
                }
                drawPath(pTop, secondaryColor.copy(alpha = 0.62f))
                drawPath(pMid, primaryColor.copy(alpha = 0.85f))
            }
            ChartType.SHAPED_AREA -> {
                val mid = top + ph * 0.5f
                val band = Path().apply {
                    moveTo(left, mid - ph * 0.14f)
                    cubicTo(left + pw * 0.35f, top, left + pw * 0.65f, mid - ph * 0.08f, right, top + ph * 0.24f)
                    lineTo(right, bottom - ph * 0.24f)
                    cubicTo(left + pw * 0.65f, mid + ph * 0.08f, left + pw * 0.35f, bottom, left, mid + ph * 0.14f)
                    close()
                }
                drawPath(band, primaryColor.copy(alpha = 0.72f))
                val core = Path().apply {
                    moveTo(left, mid - ph * 0.06f)
                    cubicTo(left + pw * 0.4f, mid - ph * 0.22f, left + pw * 0.65f, mid + ph * 0.05f, right, mid - ph * 0.1f)
                    lineTo(right, mid + ph * 0.1f)
                    cubicTo(left + pw * 0.65f, mid + ph * 0.22f, left + pw * 0.4f, mid + ph * 0.05f, left, mid + ph * 0.06f)
                    close()
                }
                drawPath(core, secondaryColor.copy(alpha = 0.82f))
            }
            ChartType.PIE_3D -> {
                val topTl = Offset(left, top + ph * 0.14f)
                val sz = Size(pw, ph * 0.56f)
                val skirtH = ph * 0.22f
                val botTl = Offset(left, top + ph * 0.14f + skirtH)
                // Shaded extruded bottom skirt
                drawArc(secondaryColor.darken(0.28f), 0f, 110f, true, botTl, sz)
                drawArc(primaryColor.darken(0.32f), 110f, 70f, true, botTl, sz)
                drawRect(secondaryColor.darken(0.28f), Offset(left + pw * 0.5f, top + ph * 0.42f), Size(pw * 0.5f, skirtH))
                drawRect(primaryColor.darken(0.32f), Offset(left, top + ph * 0.42f), Size(pw * 0.5f, skirtH))
                // Tilted elliptical top slices
                drawArc(primaryColor, -90f, 145f, true, topTl, sz)
                drawArc(secondaryColor, 55f, 125f, true, topTl, sz)
                drawArc(tertiaryColor, 180f, 90f, true, topTl, sz)
            }
            ChartType.COLUMN -> {
                listOf(0.45f, 0.85f, 0.62f, 0.92f).forEachIndexed { i, v ->
                    val x = left + i * pw * 0.25f + pw * 0.03f
                    drawRoundRect(
                        if (i % 2 == 0) primaryColor else secondaryColor,
                        Offset(x, bottom - ph * v),
                        Size(pw * 0.18f, ph * v),
                        CornerRadius(3f, 3f),
                    )
                }
            }
            ChartType.STACKED_COLUMN -> {
                listOf(0.4f to 0.35f, 0.55f to 0.35f, 0.32f to 0.45f).forEachIndexed { i, (a, b) ->
                    val x = left + i * pw * 0.34f + pw * 0.04f
                    val bw = pw * 0.24f
                    drawRect(primaryColor, Offset(x, bottom - ph * a), Size(bw, ph * a))
                    drawRoundRect(secondaryColor, Offset(x, bottom - ph * (a + b)), Size(bw, ph * b - 1.5f), CornerRadius(3f, 3f))
                }
            }
            ChartType.HISTOGRAM -> {
                listOf(0.24f, 0.52f, 0.92f, 0.74f, 0.38f).forEachIndexed { i, v ->
                    val bw = pw / 5f
                    drawRect(primaryColor.copy(alpha = 0.85f), Offset(left + i * bw + 0.8f, bottom - ph * v), Size(bw - 1.6f, ph * v))
                }
            }
            ChartType.BAR -> {
                listOf(0.86f, 0.54f, 0.72f, 0.38f).forEachIndexed { i, v ->
                    val y = top + i * ph * 0.25f + ph * 0.03f
                    drawRoundRect(
                        if (i % 2 == 0) primaryColor else secondaryColor,
                        Offset(left, y),
                        Size(pw * v, ph * 0.18f),
                        CornerRadius(3f, 3f),
                    )
                }
            }
            ChartType.STACKED_BAR -> {
                listOf(0.45f to 0.42f, 0.35f to 0.38f, 0.52f to 0.35f).forEachIndexed { i, (a, b) ->
                    val y = top + i * ph * 0.34f + ph * 0.05f
                    val bh = ph * 0.22f
                    drawRect(primaryColor, Offset(left, y), Size(pw * a, bh))
                    drawRoundRect(secondaryColor, Offset(left + pw * a + 1.5f, y), Size(pw * b, bh), CornerRadius(3f, 3f))
                }
            }
            ChartType.PIE -> {
                val tl = Offset(left, top)
                val sz = Size(pw, ph)
                drawArc(primaryColor, -90f, 155f, true, tl, sz)
                drawArc(secondaryColor, 65f, 115f, true, tl, sz)
                drawArc(tertiaryColor, 180f, 90f, true, tl, sz)
            }
            ChartType.DONUT -> {
                val tl = Offset(left + pw * 0.08f, top + ph * 0.08f)
                val sz = Size(pw * 0.84f, ph * 0.84f)
                val st = Stroke(width = pw * 0.22f)
                drawArc(primaryColor, -90f, 145f, false, tl, sz, style = st)
                drawArc(secondaryColor, 62f, 110f, false, tl, sz, style = st)
                drawArc(tertiaryColor, 180f, 82f, false, tl, sz, style = st)
            }
            ChartType.SCATTER -> {
                listOf(
                    0.18f to 0.78f, 0.32f to 0.62f, 0.46f to 0.58f,
                    0.60f to 0.35f, 0.74f to 0.42f, 0.86f to 0.20f,
                ).forEach { (fx, fy) ->
                    drawCircle(primaryColor, 3.8f, Offset(left + pw * fx, top + ph * fy))
                }
                drawLine(tertiaryColor, Offset(left, bottom - ph * 0.1f), Offset(right, top + ph * 0.12f), 2f)
            }
            ChartType.BUBBLE -> {
                drawCircle(primaryColor.copy(alpha = 0.78f), pw * 0.22f, Offset(left + pw * 0.34f, top + ph * 0.55f))
                drawCircle(secondaryColor.copy(alpha = 0.80f), pw * 0.16f, Offset(left + pw * 0.68f, top + ph * 0.32f))
                drawCircle(tertiaryColor.copy(alpha = 0.80f), pw * 0.12f, Offset(left + pw * 0.74f, bottom - ph * 0.22f))
            }
            ChartType.CANDLESTICK -> {
                val data = listOf(
                    Triple(0.18f, 0.55f to 0.32f, primaryColor),
                    Triple(0.50f, 0.35f to 0.68f, tertiaryColor),
                    Triple(0.82f, 0.62f to 0.24f, primaryColor),
                )
                data.forEach { (fx, range, clr) ->
                    val cx = left + pw * fx
                    drawLine(clr, Offset(cx, top + ph * 0.08f), Offset(cx, bottom - ph * 0.08f), 2.2f)
                    val t = top + ph * minOf(range.first, range.second)
                    val b = top + ph * maxOf(range.first, range.second)
                    drawRoundRect(clr, Offset(cx - pw * 0.1f, t), Size(pw * 0.2f, b - t), CornerRadius(2f, 2f))
                }
            }
        }
    }
}
