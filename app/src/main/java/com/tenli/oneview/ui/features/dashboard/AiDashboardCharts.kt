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
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tenli.oneview.ui.theme.LucideIcons
import com.tenli.oneview.ui.theme.appColors
import com.tenli.oneview.ui.theme.spacing
import java.util.Locale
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

            // 1. Nhãn trục Y (4 mức: 0, 1/3, 2/3, max) — giữ bề mặt phẳng, không vẽ đường lưới ngang hay trục X
            val ySteps = 3
            for (step in 0..ySteps) {
                val frac = step.toFloat() / ySteps
                val y = chartBottom - frac * chartH
                val tickVal = (yCeil * frac).roundToInt()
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
                        color = lineColor.copy(alpha = 0.25f),
                        start = Offset(pt.x, chartTop),
                        end = Offset(pt.x, chartBottom),
                        strokeWidth = 1.dp.toPx()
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
    val trackColor = colors.pageBg
    val trackShape = remember { RoundedCornerShape(6.dp) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing.space12)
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
                "__unknown__" -> if (isEn) entry.labelEn.ifEmpty { "Unknown" } else entry.label.ifEmpty { "Không rõ" }
                else -> if (isEn) entry.labelEn else entry.label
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
                verticalArrangement = Arrangement.spacedBy(spacing.space6)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = localizedLabel,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = colors.textStrong,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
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
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(9.dp)
                                .clip(trackShape)
                                .background(trackColor)
                        ) {
                            if (primaryFraction > 0f) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(primaryFraction.coerceAtLeast(0.02f))
                                        .height(9.dp)
                                        .clip(trackShape)
                                        .background(entry.color)
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(9.dp)
                                .clip(trackShape)
                                .background(trackColor)
                        ) {
                            if (secondaryFraction > 0f) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(secondaryFraction.coerceAtLeast(0.02f))
                                        .height(9.dp)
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
                            .height(14.dp)
                            .clip(trackShape)
                            .background(trackColor)
                    ) {
                        if (fraction > 0f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(fraction.coerceAtLeast(0.025f))
                                    .height(14.dp)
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

/**
 * Biểu đồ "Tỉ lệ nhận diện theo nhóm" của bài AI Nhận diện khuôn mặt (`FaceID`),
 * khớp `GroupRecognitionChart.vue` trong `tenli-oneview`:
 * - 1 nhóm: Biểu đồ Donut (`Nhận diện được` / `Không nhận diện được`).
 * - ≥ 2 nhóm: Biểu đồ cột dọc xếp chồng theo từng nhóm (`Nhận diện được` theo màu nhóm + `Không nhận diện được` màu xám trung tính).
 */
@Composable
internal fun DashboardGroupRecognitionChart(
    groups: List<DashboardGroupRecognitionEntry>,
    isEn: Boolean,
    modifier: Modifier = Modifier
) {
    val allZero = remember(groups) { groups.isEmpty() || groups.all { it.total <= 0 } }
    if (allZero) {
        DashboardChartEmptyPlaceholder(isEn = isEn, modifier = modifier)
        return
    }

    if (groups.size == 1) {
        DashboardGroupRecognitionDonut(
            entry = groups.first(),
            isEn = isEn,
            modifier = modifier
        )
    } else {
        DashboardGroupRecognitionStackedBar(
            groups = groups,
            isEn = isEn,
            modifier = modifier
        )
    }
}

@Composable
private fun DashboardGroupRecognitionDonut(
    entry: DashboardGroupRecognitionEntry,
    isEn: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.appColors
    val spacing = MaterialTheme.spacing
    val unidentifiedColor = if (colors.isDark) Color(0xFF4B5563) else Color(0xFFCBD5E1)
    val identifiedPct = if (entry.total > 0) (entry.identified * 100.0) / entry.total else 0.0
    val unidentifiedPct = if (entry.total > 0) (entry.unidentified * 100.0) / entry.total else 0.0
    val identifiedLabel = if (isEn) "Identified" else "Nhận diện được"
    val unidentifiedLabel = if (isEn) "Unidentified" else "Không nhận diện được"

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(spacing.space14)
    ) {
        Box(
            modifier = Modifier.size(164.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(164.dp)) {
                val strokeWidth = 22.dp.toPx()
                val pad = strokeWidth * 0.5f + 2.dp.toPx()
                val arcSize = Size(size.width - pad * 2f, size.height - pad * 2f)
                val topLeft = Offset(pad, pad)
                val total = entry.total.coerceAtLeast(1).toFloat()
                val idFrac = (entry.identified / total).coerceIn(0f, 1f)
                val unidFrac = (entry.unidentified / total).coerceIn(0f, 1f)
                val gapDeg = if (entry.identified > 0 && entry.unidentified > 0) 2.5f else 0f

                if (entry.identified > 0) {
                    val sweep = (360f * idFrac - gapDeg).coerceAtLeast(1f)
                    drawArc(
                        color = entry.color,
                        startAngle = -90f + gapDeg * 0.5f,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                    )
                }
                if (entry.unidentified > 0) {
                    val start = -90f + 360f * idFrac + gapDeg * 0.5f
                    val sweep = (360f * unidFrac - gapDeg).coerceAtLeast(1f)
                    drawArc(
                        color = unidentifiedColor,
                        startAngle = start,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                    )
                }
            }

            Column(
                modifier = Modifier.padding(horizontal = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "${formatOneDecimal(identifiedPct)}%",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.textStrong
                )
                Text(
                    text = entry.name,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(spacing.space6)
        ) {
            GroupRecognitionBreakdownRow(
                color = entry.color,
                label = identifiedLabel,
                count = entry.identified,
                percent = identifiedPct,
                isEn = isEn
            )
            GroupRecognitionBreakdownRow(
                color = unidentifiedColor,
                label = unidentifiedLabel,
                count = entry.unidentified,
                percent = unidentifiedPct,
                isEn = isEn
            )
        }
    }
}

@Composable
private fun GroupRecognitionBreakdownRow(
    color: Color,
    label: String,
    count: Int,
    percent: Double,
    isEn: Boolean
) {
    val colors = MaterialTheme.appColors
    val spacing = MaterialTheme.spacing
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        LegendChip(color = color, text = label)
        Row(
            horizontalArrangement = Arrangement.spacedBy(spacing.space4),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = AiDashboardDataUtils.formatGroupedNumber(count.toLong(), isEn),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = colors.textStrong
            )
            Text(
                text = "(${formatOneDecimal(percent)}%)",
                style = MaterialTheme.typography.labelSmall,
                color = colors.textMuted
            )
        }
    }
}

@Composable
private fun DashboardGroupRecognitionStackedBar(
    groups: List<DashboardGroupRecognitionEntry>,
    isEn: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.appColors
    val spacing = MaterialTheme.spacing
    val density = LocalDensity.current

    var selectedIndex by remember(groups) { mutableIntStateOf(-1) }
    val maxTotal = remember(groups) { groups.maxOfOrNull { it.total } ?: 0 }
    val yCeil = remember(maxTotal) { niceAxisCeiling(maxTotal) }
    val unidentifiedColor = if (colors.isDark) Color(0xFF4B5563) else Color(0xFFCBD5E1)
    val identifiedLabel = if (isEn) "Identified" else "Nhận diện được"
    val unidentifiedLabel = if (isEn) "Unidentified" else "Không nhận diện được"

    val labelColorArgb = colors.textMuted.toArgb()
    val yAxisWidthPx = with(density) { 34.dp.toPx() }
    val rightPadPx = with(density) { 8.dp.toPx() }
    val topPadPx = with(density) { 10.dp.toPx() }
    val bottomPadPx = with(density) { 26.dp.toPx() }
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

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = spacing.space8),
            horizontalArrangement = Arrangement.spacedBy(spacing.space12),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LegendChip(color = colors.accent, text = identifiedLabel)
            LegendChip(color = unidentifiedColor, text = unidentifiedLabel)
        }

        if (selectedIndex in groups.indices) {
            val picked = groups[selectedIndex]
            val idPct = if (picked.total > 0) (picked.identified * 100.0) / picked.total else 0.0
            val unidPct = if (picked.total > 0) (picked.unidentified * 100.0) / picked.total else 0.0
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = spacing.space8)
                    .clip(RoundedCornerShape(spacing.radiusSmall))
                    .background(picked.color.copy(alpha = if (colors.isDark) 0.18f else 0.08f))
                    .border(
                        width = spacing.borderThin,
                        color = picked.color.copy(alpha = 0.32f),
                        shape = RoundedCornerShape(spacing.radiusSmall)
                    )
                    .padding(horizontal = spacing.space10, vertical = spacing.space6),
                verticalArrangement = Arrangement.spacedBy(spacing.space4)
            ) {
                Text(
                    text = picked.name,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = colors.textStrong,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                GroupRecognitionBreakdownRow(
                    color = picked.color,
                    label = identifiedLabel,
                    count = picked.identified,
                    percent = idPct,
                    isEn = isEn
                )
                GroupRecognitionBreakdownRow(
                    color = unidentifiedColor,
                    label = unidentifiedLabel,
                    count = picked.unidentified,
                    percent = unidPct,
                    isEn = isEn
                )
            }
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(206.dp)
                .pointerInput(groups.size) {
                    detectTapGestures { offset ->
                        val chartW = (size.width - yAxisWidthPx - rightPadPx).coerceAtLeast(1f)
                        val relX = (offset.x - yAxisWidthPx).coerceIn(0f, chartW)
                        val idx = ((relX / chartW) * groups.size).toInt().coerceIn(0, groups.size - 1)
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
                drawIntoCanvas { canvas ->
                    canvas.nativeCanvas.drawText(
                        formatCompactAxisTick(tickVal),
                        chartLeft - 6.dp.toPx(),
                        y + textSizePx * 0.35f,
                        yAxisPaint
                    )
                }
            }

            val colW = chartW / groups.size
            val barW = (colW * 0.44f).coerceIn(8.dp.toPx(), 34.dp.toPx())
            val topRadiusPx = 4.dp.toPx().coerceAtMost(barW * 0.45f)
            val maxLabelW = (colW - 6.dp.toPx()).coerceAtLeast(24.dp.toPx())

            for (i in groups.indices) {
                val g = groups[i]
                val centerX = chartLeft + (i + 0.5f) * colW
                val barLeft = centerX - barW * 0.5f
                val barRight = centerX + barW * 0.5f
                val isSelected = selectedIndex == i
                val dimAlpha = if (selectedIndex in groups.indices && !isSelected) 0.38f else 1f

                if (isSelected) {
                    drawRect(
                        color = colors.accent.copy(alpha = 0.08f),
                        topLeft = Offset(chartLeft + i * colW, chartTop),
                        size = Size(colW, chartH)
                    )
                }

                val idH = if (g.identified > 0) {
                    ((g.identified.toFloat() / yCeil) * chartH).coerceAtLeast(2.dp.toPx())
                } else 0f
                val unidH = if (g.unidentified > 0) {
                    ((g.unidentified.toFloat() / yCeil) * chartH).coerceAtLeast(2.dp.toPx())
                } else 0f

                val idTop = (chartBottom - idH).coerceAtLeast(chartTop)
                if (idH > 0f) {
                    if (unidH > 0f) {
                        drawRect(
                            color = g.color.copy(alpha = dimAlpha),
                            topLeft = Offset(barLeft, idTop),
                            size = Size(barW, chartBottom - idTop)
                        )
                    } else {
                        val r = topRadiusPx.coerceAtMost((chartBottom - idTop) * 0.5f)
                        val p = Path().apply {
                            addRoundRect(
                                RoundRect(
                                    left = barLeft,
                                    top = idTop,
                                    right = barRight,
                                    bottom = chartBottom,
                                    topLeftCornerRadius = CornerRadius(r, r),
                                    topRightCornerRadius = CornerRadius(r, r),
                                    bottomRightCornerRadius = CornerRadius.Zero,
                                    bottomLeftCornerRadius = CornerRadius.Zero
                                )
                            )
                        }
                        drawPath(path = p, color = g.color.copy(alpha = dimAlpha))
                    }
                }

                if (unidH > 0f) {
                    val unidBottom = idTop
                    val unidTop = (unidBottom - unidH).coerceAtLeast(chartTop)
                    val segH = (unidBottom - unidTop).coerceAtLeast(0f)
                    if (segH > 0f) {
                        val r = topRadiusPx.coerceAtMost(segH * 0.5f)
                        val p = Path().apply {
                            addRoundRect(
                                RoundRect(
                                    left = barLeft,
                                    top = unidTop,
                                    right = barRight,
                                    bottom = unidBottom,
                                    topLeftCornerRadius = CornerRadius(r, r),
                                    topRightCornerRadius = CornerRadius(r, r),
                                    bottomRightCornerRadius = CornerRadius.Zero,
                                    bottomLeftCornerRadius = CornerRadius.Zero
                                )
                            )
                        }
                        drawPath(path = p, color = unidentifiedColor.copy(alpha = dimAlpha))
                    }
                }

                val truncatedName = truncateAxisLabel(g.name, maxLabelW, xAxisPaint)
                drawIntoCanvas { canvas ->
                    canvas.nativeCanvas.drawText(
                        truncatedName,
                        centerX.coerceIn(chartLeft + 14.dp.toPx(), chartRight - 14.dp.toPx()),
                        size.height - 5.dp.toPx(),
                        xAxisPaint
                    )
                }
            }
        }
    }
}

private fun formatOneDecimal(value: Double): String =
    String.format(Locale.US, "%.1f", value)

private fun truncateAxisLabel(text: String, maxWidthPx: Float, paint: FrameworkPaint): String {
    if (text.isEmpty() || paint.measureText(text) <= maxWidthPx) return text
    val ellipsis = "…"
    val ellipsisW = paint.measureText(ellipsis)
    if (ellipsisW >= maxWidthPx) return ellipsis
    var end = text.length
    while (end > 1 && paint.measureText(text, 0, end) + ellipsisW > maxWidthPx) {
        end--
    }
    return text.substring(0, end).trimEnd() + ellipsis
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

internal fun formatCompactAxisTick(value: Int): String = when {
    value >= 10_000_000 -> "${value / 1_000_000}M"
    value >= 1_000_000 -> String.format(Locale.US, "%.1fM", value / 1_000_000f)
        .removeSuffix(".0M")
        .let { if (it.endsWith("M")) it else "${it}M" }
    value >= 10_000 -> "${value / 1_000}k"
    value >= 1_000 -> String.format(Locale.US, "%.1fk", value / 1000f)
        .removeSuffix(".0k")
        .let { if (it.endsWith("k")) it else "${it}k" }
    else -> value.toString()
}
