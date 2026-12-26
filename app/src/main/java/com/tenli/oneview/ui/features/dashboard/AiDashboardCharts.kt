package com.tenli.oneview.ui.features.dashboard

import android.graphics.Paint as FrameworkPaint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tenli.oneview.ui.theme.LucideIcons
import com.tenli.oneview.ui.theme.appColors
import com.tenli.oneview.ui.theme.spacing
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt

/** Tính cận trên "tròn đẹp" cho trục Y (vd: 7 -> 8, 23 -> 25, 134 -> 150) */
internal fun niceAxisCeiling(maxValue: Int): Int {
    if (maxValue <= 0) return 4
    if (maxValue <= 4) return 4
    val exp = floor(log10(maxValue.toDouble())).toInt()
    val base = 10.0.pow(exp)
    val frac = maxValue / base
    val niceFrac = when {
        frac <= 1.2 -> 1.2
        frac <= 1.5 -> 1.5
        frac <= 2.0 -> 2.0
        frac <= 2.5 -> 2.5
        frac <= 3.0 -> 3.0
        frac <= 4.0 -> 4.0
        frac <= 5.0 -> 5.0
        frac <= 6.0 -> 6.0
        frac <= 8.0 -> 8.0
        else -> 10.0
    }
    return ceil(niceFrac * base).toInt().coerceAtLeast(4)
}

/** Chọn các chỉ số trục X hiển thị gọn gàng, không bao giờ chồng chữ. */
private fun computeVisibleXIndices(size: Int, isHourly: Boolean): Set<Int> {
    if (size <= 0) return emptySet()
    if (isHourly && size == 24) return setOf(0, 4, 8, 12, 16, 20, 23)
    if (size <= 6) return (0 until size).toSet()
    val maxLabels = 5
    val step = ((size - 1).toFloat() / (maxLabels - 1)).coerceAtLeast(1f)
    val out = LinkedHashSet<Int>(maxLabels)
    for (i in 0 until maxLabels - 1) {
        out.add((i * step).roundToInt().coerceIn(0, size - 1))
    }
    out.add(size - 1)
    return out
}

/**
 * Biểu đồ đường mượt + vùng gradient (khớp `TrafficLineChart.vue` trong `tenli-oneview`).
 * Chạm vào biểu đồ để soi giá trị chính xác theo từng mốc giờ/ngày mà không cản trở cuộn dọc.
 */
@Composable
internal fun DashboardAreaLineChart(
    labels: List<String>,
    values: List<Int>,
    isHourly: Boolean,
    lineColor: Color,
    isEn: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.appColors
    val spacing = MaterialTheme.spacing
    val density = LocalDensity.current

    var selectedIndex by remember(labels, values) { mutableIntStateOf(-1) }
    val safeSize = minOf(labels.size, values.size)
    val maxVal = remember(values) { values.maxOrNull() ?: 0 }
    val yCeil = remember(maxVal) { niceAxisCeiling(maxVal) }
    val visibleXIndices = remember(safeSize, isHourly) { computeVisibleXIndices(safeSize, isHourly) }

    val labelColorArgb = colors.textMuted.toArgb()
    val gridColor = colors.border.copy(alpha = if (colors.isDark) 0.55f else 0.85f)
    val surfaceColor = colors.surface
    val yAxisWidthPx = with(density) { 34.dp.toPx() }
    val rightPadPx = with(density) { 10.dp.toPx() }
    val topPadPx = with(density) { 12.dp.toPx() }
    val bottomPadPx = with(density) { 24.dp.toPx() }
    val textSizePx = with(density) { 10.sp.toPx() }

    val yAxisPaint = remember(labelColorArgb, textSizePx) {
        FrameworkPaint(FrameworkPaint.ANTI_ALIAS_FLAG).apply {
            color = labelColorArgb
            textSize = textSizePx
            textAlign = FrameworkPaint.Align.RIGHT
        }
    }
    val xAxisPaint = remember(labelColorArgb, textSizePx) {
        FrameworkPaint(FrameworkPaint.ANTI_ALIAS_FLAG).apply {
            color = labelColorArgb
            textSize = textSizePx
            textAlign = FrameworkPaint.Align.CENTER
        }
    }
    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f) }

    Column(modifier = modifier.fillMaxWidth()) {
        // Tooltip hàng trên khi người dùng chạm chọn 1 điểm trên biểu đồ
        if (selectedIndex in 0 until safeSize) {
            val pickedLabel = labels[selectedIndex]
            val pickedVal = values[selectedIndex]
            val unitText = if (isEn) {
                if (pickedVal == 1) "event" else "events"
            } else {
                "sự kiện"
            }
            Row(
                modifier = Modifier
                    .padding(bottom = spacing.space6)
                    .clip(RoundedCornerShape(spacing.radiusSmall))
                    .background(lineColor.copy(alpha = if (colors.isDark) 0.22f else 0.10f))
                    .border(
                        width = spacing.borderThin,
                        color = lineColor.copy(alpha = 0.35f),
                        shape = RoundedCornerShape(spacing.radiusSmall)
                    )
                    .padding(horizontal = spacing.space10, vertical = spacing.space4),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.space6)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(lineColor)
                )
                Text(
                    text = "$pickedLabel  ·  ${AiDashboardDataUtils.formatGroupedNumber(pickedVal.toLong(), isEn)} $unitText",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textStrong
                )
            }
        }

        if (safeSize == 0) {
            DashboardChartEmptyPlaceholder(isEn = isEn)
            return
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(196.dp)
                .pointerInput(safeSize) {
                    detectTapGestures { offset ->
                        val chartW = (size.width - yAxisWidthPx - rightPadPx).coerceAtLeast(1f)
                        val relX = (offset.x - yAxisWidthPx).coerceIn(0f, chartW)
                        val idx = if (safeSize <= 1) {
                            0
                        } else {
                            ((relX / chartW) * (safeSize - 1)).roundToInt().coerceIn(0, safeSize - 1)
                        }
                        selectedIndex = if (selectedIndex == idx) -1 else idx
                    }
                }
        ) {
            val chartLeft = yAxisWidthPx
            val chartRight = (size.width - rightPadPx).coerceAtLeast(chartLeft + 1f)
            val chartTop = topPadPx
            val chartBottom = (size.height - bottomPadPx).coerceAtLeast(chartTop + 1f)
            val chartW = chartRight - chartLeft
            val chartH = chartBottom - chartTop

            // 1. Lưới ngang & nhãn trục Y (4 mức: 0, 1/3, 2/3, max)
            val ySteps = 3
            for (step in 0..ySteps) {
                val frac = step.toFloat() / ySteps
                val y = chartBottom - frac * chartH
                val tickVal = (yCeil * frac).roundToInt()
                drawLine(
                    color = gridColor,
                    start = Offset(chartLeft, y),
                    end = Offset(chartRight, y),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = if (step == 0) null else dashEffect
                )
                drawIntoCanvas { canvas ->
                    canvas.nativeCanvas.drawText(
                        formatCompactAxisTick(tickVal),
                        chartLeft - 6.dp.toPx(),
                        y + textSizePx * 0.35f,
                        yAxisPaint
                    )
                }
            }

            // 2. Tính tọa độ các điểm dữ liệu
            val pts = Array(safeSize) { i ->
                val x = if (safeSize == 1) {
                    chartLeft + chartW / 2f
                } else {
                    chartLeft + (i.toFloat() / (safeSize - 1)) * chartW
                }
                val ratio = (values[i].toFloat() / yCeil.toFloat()).coerceIn(0f, 1f)
                val y = chartBottom - ratio * chartH
                Offset(x, y)
            }

            // 3. Đường cong mượt (cubic Bézier ngang giữ đơn điệu không lọt âm dưới 0)
            val linePath = Path().apply {
                moveTo(pts[0].x, pts[0].y)
                for (i in 0 until safeSize - 1) {
                    val p0 = pts[i]
                    val p1 = pts[i + 1]
                    val midX = (p0.x + p1.x) * 0.5f
                    cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
                }
            }

            val areaPath = Path().apply {
                addPath(linePath)
                lineTo(pts.last().x, chartBottom)
                lineTo(pts.first().x, chartBottom)
                close()
            }

            drawPath(
                path = areaPath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        lineColor.copy(alpha = if (colors.isDark) 0.34f else 0.22f),
                        lineColor.copy(alpha = 0.02f)
                    ),
                    startY = chartTop,
                    endY = chartBottom
                )
            )

            drawPath(
                path = linePath,
                color = lineColor,
                style = Stroke(
                    width = 2.4.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )

            // 4. Điểm nhấn tại mốc đỉnh (nếu chưa chạm chọn điểm nào) hoặc điểm đang chọn
            val highlightIdx = if (selectedIndex in 0 until safeSize) {
                selectedIndex
            } else if (maxVal > 0) {
                values.indexOfFirst { it == maxVal }
            } else {
                -1
            }

            if (highlightIdx in 0 until safeSize) {
                val pt = pts[highlightIdx]
                if (selectedIndex == highlightIdx) {
                    drawLine(
                        color = lineColor.copy(alpha = 0.45f),
                        start = Offset(pt.x, chartTop),
                        end = Offset(pt.x, chartBottom),
                        strokeWidth = 1.2.dp.toPx(),
                        pathEffect = dashEffect
                    )
                }
                drawCircle(
                    color = lineColor.copy(alpha = 0.22f),
                    radius = 8.dp.toPx(),
                    center = pt
                )
                drawCircle(
                    color = lineColor,
                    radius = 4.5.dp.toPx(),
                    center = pt
                )
                drawCircle(
                    color = surfaceColor,
                    radius = 2.2.dp.toPx(),
                    center = pt
                )
            }

            // 5. Nhãn trục X
            drawIntoCanvas { canvas ->
                for (i in visibleXIndices) {
                    val x = pts[i].x.coerceIn(chartLeft + 14.dp.toPx(), chartRight - 14.dp.toPx())
                    canvas.nativeCanvas.drawText(
                        labels[i],
                        x,
                        size.height - 4.dp.toPx(),
                        xAxisPaint
                    )
                }
            }
        }
    }
}

/**
 * Biểu đồ cột đôi theo thời gian cho bài AI Đếm người vào ra (`PersonInOut`),
 * khớp `TrafficBarChart.vue` trong `tenli-oneview` (xanh lá = Người vào, cam = Người ra).
 */
@Composable
internal fun DashboardDualBarChart(
    labels: List<String>,
    primaryValues: List<Int>,
    secondaryValues: List<Int>,
    isHourly: Boolean,
    primaryColor: Color,
    secondaryColor: Color,
    primaryLegend: String,
    secondaryLegend: String,
    isEn: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.appColors
    val spacing = MaterialTheme.spacing
    val density = LocalDensity.current

    val safeSize = minOf(labels.size, primaryValues.size, secondaryValues.size)
    var selectedIndex by remember(labels, primaryValues, secondaryValues) { mutableIntStateOf(-1) }
    val maxVal = remember(primaryValues, secondaryValues) {
        max(primaryValues.maxOrNull() ?: 0, secondaryValues.maxOrNull() ?: 0)
    }
    val yCeil = remember(maxVal) { niceAxisCeiling(maxVal) }
    val visibleXIndices = remember(safeSize, isHourly) { computeVisibleXIndices(safeSize, isHourly) }

    val labelColorArgb = colors.textMuted.toArgb()
    val gridColor = colors.border.copy(alpha = if (colors.isDark) 0.55f else 0.85f)
    val yAxisWidthPx = with(density) { 34.dp.toPx() }
    val rightPadPx = with(density) { 8.dp.toPx() }
    val topPadPx = with(density) { 10.dp.toPx() }
    val bottomPadPx = with(density) { 24.dp.toPx() }
    val textSizePx = with(density) { 10.sp.toPx() }

    val yAxisPaint = remember(labelColorArgb, textSizePx) {
        FrameworkPaint(FrameworkPaint.ANTI_ALIAS_FLAG).apply {
            color = labelColorArgb
            textSize = textSizePx
            textAlign = FrameworkPaint.Align.RIGHT
        }
    }
    val xAxisPaint = remember(labelColorArgb, textSizePx) {
        FrameworkPaint(FrameworkPaint.ANTI_ALIAS_FLAG).apply {
            color = labelColorArgb
            textSize = textSizePx
            textAlign = FrameworkPaint.Align.CENTER
        }
    }
    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f) }

    Column(modifier = modifier.fillMaxWidth()) {
        // Chú giải 2 màu + giá trị đang chọn nếu chạm vào 1 nhóm cột
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = spacing.space8),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(spacing.space12),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LegendChip(color = primaryColor, text = primaryLegend)
                LegendChip(color = secondaryColor, text = secondaryLegend)
            }
            if (selectedIndex in 0 until safeSize) {
                Text(
                    text = "${labels[selectedIndex]} · ${primaryValues[selectedIndex]} / ${secondaryValues[selectedIndex]}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textStrong
                )
            }
        }

        if (safeSize == 0) {
            DashboardChartEmptyPlaceholder(isEn = isEn)
            return
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(196.dp)
                .pointerInput(safeSize) {
                    detectTapGestures { offset ->
                        val chartW = (size.width - yAxisWidthPx - rightPadPx).coerceAtLeast(1f)
                        val relX = (offset.x - yAxisWidthPx).coerceIn(0f, chartW)
                        val idx = ((relX / chartW) * safeSize).toInt().coerceIn(0, safeSize - 1)
                        selectedIndex = if (selectedIndex == idx) -1 else idx
                    }
                }
        ) {
            val chartLeft = yAxisWidthPx
            val chartRight = (size.width - rightPadPx).coerceAtLeast(chartLeft + 1f)
            val chartTop = topPadPx
            val chartBottom = (size.height - bottomPadPx).coerceAtLeast(chartTop + 1f)
            val chartW = chartRight - chartLeft
            val chartH = chartBottom - chartTop

            val ySteps = 3
            for (step in 0..ySteps) {
                val frac = step.toFloat() / ySteps
                val y = chartBottom - frac * chartH
                val tickVal = (yCeil * frac).roundToInt()
                drawLine(
                    color = gridColor,
                    start = Offset(chartLeft, y),
                    end = Offset(chartRight, y),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = if (step == 0) null else dashEffect
                )
                drawIntoCanvas { canvas ->
                    canvas.nativeCanvas.drawText(
                        formatCompactAxisTick(tickVal),
                        chartLeft - 6.dp.toPx(),
                        y + textSizePx * 0.35f,
                        yAxisPaint
                    )
                }
            }

            val groupW = chartW / safeSize
            val barGap = (groupW * 0.08f).coerceIn(1.dp.toPx(), 3.dp.toPx())
            val barW = ((groupW * 0.72f - barGap) / 2f).coerceIn(2.dp.toPx(), 14.dp.toPx())
            val cornerR = CornerRadius(barW * 0.4f, barW * 0.4f)

            for (i in 0 until safeSize) {
                val centerX = chartLeft + (i + 0.5f) * groupW
                val isSelected = selectedIndex == i
                val dimAlpha = if (selectedIndex in 0 until safeSize && !isSelected) 0.40f else 1f

                if (isSelected) {
                    drawRect(
                        color = colors.accent.copy(alpha = 0.08f),
                        topLeft = Offset(chartLeft + i * groupW, chartTop),
                        size = Size(groupW, chartH)
                    )
                }

                val v1 = primaryValues[i]
                if (v1 > 0) {
                    val h1 = ((v1.toFloat() / yCeil) * chartH).coerceAtLeast(2.dp.toPx())
                    drawRoundRect(
                        color = primaryColor.copy(alpha = dimAlpha),
                        topLeft = Offset(centerX - barGap * 0.5f - barW, chartBottom - h1),
                        size = Size(barW, h1),
                        cornerRadius = cornerR
                    )
                }

                val v2 = secondaryValues[i]
                if (v2 > 0) {
                    val h2 = ((v2.toFloat() / yCeil) * chartH).coerceAtLeast(2.dp.toPx())
                    drawRoundRect(
                        color = secondaryColor.copy(alpha = dimAlpha),
                        topLeft = Offset(centerX + barGap * 0.5f, chartBottom - h2),
                        size = Size(barW, h2),
                        cornerRadius = cornerR
                    )
                }
            }

            drawIntoCanvas { canvas ->
                for (i in visibleXIndices) {
                    val centerX = (chartLeft + (i + 0.5f) * groupW)
                        .coerceIn(chartLeft + 14.dp.toPx(), chartRight - 14.dp.toPx())
                    canvas.nativeCanvas.drawText(
                        labels[i],
                        centerX,
                        size.height - 4.dp.toPx(),
                        xAxisPaint
                    )
                }
            }
        }
    }
}

@Composable
private fun LegendChip(color: Color, text: String) {
    val colors = MaterialTheme.appColors
    val spacing = MaterialTheme.spacing
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.space4)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = colors.textMuted,
            fontWeight = FontWeight.Medium
        )
    }
}

/**
 * Biểu đồ cột ngang xếp hạng Top 10 (Camera / Tỉnh thành LPR / Nhóm khuôn mặt / Nhãn đồng phục),
 * khớp `AlertBarChart.vue`, `ProvinceLPRChart.vue` và `GroupRecognitionChart.vue` trong `tenli-oneview`.
 */
@Composable
internal fun DashboardHorizontalBarChart(
    bars: List<DashboardBarEntry>,
    isDual: Boolean,
    isEn: Boolean,
    onBarClick: ((DashboardBarEntry) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.appColors
    val spacing = MaterialTheme.spacing

    if (bars.isEmpty()) {
        DashboardChartEmptyPlaceholder(isEn = isEn)
        return
    }

    val maxBarValue = remember(bars, isDual) {
        bars.maxOfOrNull { entry ->
            if (isDual) maxOf(entry.value, entry.secondaryValue) else entry.value
        }?.coerceAtLeast(1L) ?: 1L
    }
    val totalValue = remember(bars, isDual) {
        if (isDual) 0L else bars.sumOf { it.value }.coerceAtLeast(1L)
    }
    val trackColor = if (colors.isDark) Color.White.copy(alpha = 0.08f) else colors.border.copy(alpha = 0.55f)
    val trackShape = remember { RoundedCornerShape(999.dp) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing.space10)
    ) {
        if (isDual) {
            val first = bars.first()
            Row(
                horizontalArrangement = Arrangement.spacedBy(spacing.space12),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LegendChip(color = first.color, text = if (isEn) "Person In" else "Người vào")
                LegendChip(color = first.secondaryColor, text = if (isEn) "Person Out" else "Người ra")
            }
        }

        bars.forEach { entry ->
            val localizedLabel = when (entry.key) {
                "stranger" -> if (isEn) "Stranger" else "Người lạ"
                "__unknown__" -> if (isEn) "Unknown" else "Không rõ"
                else -> entry.label
            }
            val clickable = onBarClick != null && entry.clickableCameraUuid != null
            val rowModifier = if (clickable) {
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(spacing.radiusSmall))
                    .clickable { onBarClick?.invoke(entry) }
                    .padding(vertical = spacing.space2)
            } else {
                Modifier.fillMaxWidth()
            }

            Column(
                modifier = rowModifier,
                verticalArrangement = Arrangement.spacedBy(spacing.space4)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.space6)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(entry.color)
                        )
                        Text(
                            text = localizedLabel,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = colors.textStrong,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(spacing.space8))
                    if (isDual) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(spacing.space6),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = AiDashboardDataUtils.formatGroupedNumber(entry.value, isEn),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = entry.color
                            )
                            Text(
                                text = "/",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textPlaceholder
                            )
                            Text(
                                text = AiDashboardDataUtils.formatGroupedNumber(entry.secondaryValue, isEn),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = entry.secondaryColor
                            )
                        }
                    } else {
                        val pct = ((entry.value * 100.0) / totalValue.toDouble()).roundToInt()
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(spacing.space4)
                        ) {
                            Text(
                                text = AiDashboardDataUtils.formatGroupedNumber(entry.value, isEn),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = colors.textStrong
                            )
                            Text(
                                text = "($pct%)",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textMuted
                            )
                            if (clickable) {
                                Icon(
                                    imageVector = LucideIcons.ChevronRight,
                                    contentDescription = null,
                                    tint = colors.textPlaceholder,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }
                }

                if (isDual) {
                    val primaryFraction = (entry.value.toFloat() / maxBarValue.toFloat()).coerceIn(0f, 1f)
                    val secondaryFraction = (entry.secondaryValue.toFloat() / maxBarValue.toFloat()).coerceIn(0f, 1f)
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(trackShape)
                                .background(trackColor)
                        ) {
                            if (primaryFraction > 0f) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(primaryFraction.coerceAtLeast(0.02f))
                                        .height(6.dp)
                                        .clip(trackShape)
                                        .background(entry.color)
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(trackShape)
                                .background(trackColor)
                        ) {
                            if (secondaryFraction > 0f) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(secondaryFraction.coerceAtLeast(0.02f))
                                        .height(6.dp)
                                        .clip(trackShape)
                                        .background(entry.secondaryColor)
                                )
                            }
                        }
                    }
                } else {
                    val fraction = (entry.value.toFloat() / maxBarValue.toFloat()).coerceIn(0f, 1f)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(trackShape)
                            .background(trackColor)
                    ) {
                        if (fraction > 0f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(fraction.coerceAtLeast(0.025f))
                                    .height(8.dp)
                                    .clip(trackShape)
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(entry.color.copy(alpha = 0.85f), entry.color)
                                        )
                                    )
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun DashboardChartEmptyPlaceholder(
    isEn: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.appColors
    val spacing = MaterialTheme.spacing
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = spacing.space24),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(spacing.space6)
    ) {
        Icon(
            imageVector = LucideIcons.BarChart2,
            contentDescription = null,
            tint = colors.textPlaceholder,
            modifier = Modifier.size(28.dp)
        )
        Text(
            text = if (isEn) "No data in this time range" else "Chưa có dữ liệu trong khoảng thời gian này",
            style = MaterialTheme.typography.bodySmall,
            color = colors.textMuted
        )
    }
}

private fun formatCompactAxisTick(value: Int): String = when {
    value >= 1_000_000 -> "${value / 1_000_000}M"
    value >= 10_000 -> "${value / 1_000}k"
    value >= 1_000 -> String.format("%.1fk", value / 1000f).removeSuffix(".0k").let { if (it.endsWith("k")) it else "${it}k" }
    else -> value.toString()
}
