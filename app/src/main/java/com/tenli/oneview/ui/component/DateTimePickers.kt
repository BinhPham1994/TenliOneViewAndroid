package com.tenli.oneview.ui.component

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.State
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.tenli.oneview.data.local.UserPermissionManager
import com.tenli.oneview.data.local.UserPermissionState
import com.tenli.oneview.data.local.UserSession
import com.tenli.oneview.model.network.AIServiceModel
import com.tenli.oneview.model.network.CameraModel
import com.tenli.oneview.model.network.EventData
import com.tenli.oneview.ui.features.home.TimeFilter
import com.tenli.oneview.ui.features.home.findAllBoxes
import com.tenli.oneview.ui.theme.BrandAccent
import com.tenli.oneview.ui.theme.BrandContainer
import com.tenli.oneview.ui.theme.BrandPrimary
import com.tenli.oneview.ui.theme.ErrorRed
import com.tenli.oneview.ui.theme.LocalAppColors
import com.tenli.oneview.ui.theme.LucideIcons
import com.tenli.oneview.ui.theme.SuccessGreen
import com.tenli.oneview.ui.theme.SuccessGreenDeep
import com.tenli.oneview.ui.theme.VioletAccent
import com.tenli.oneview.ui.theme.WarningOrange
import com.tenli.oneview.ui.theme.appColors
import com.tenli.oneview.ui.theme.spacing
import com.tenli.oneview.ui.utils.AiModuleOption
import com.tenli.oneview.ui.utils.AiTypeHelper
import com.tenli.oneview.ui.utils.LocaleManager
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle as JavaTextStyle
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

private fun formatSelectedDateSubtitle(date: LocalDate, isEn: Boolean): String {
    val formattedDate = DayMonthYearFormatter.format(date)
    val dayOfWeekLabel = if (isEn) {
        date.dayOfWeek.getDisplayName(JavaTextStyle.SHORT, Locale.ENGLISH)
    } else {
        when (date.dayOfWeek.value) {
            1 -> "Thứ 2"
            2 -> "Thứ 3"
            3 -> "Thứ 4"
            4 -> "Thứ 5"
            5 -> "Thứ 6"
            6 -> "Thứ 7"
            else -> "Chủ nhật"
        }
    }
    return "$dayOfWeekLabel, $formattedDate"
}

private fun formatMonthYearTitle(yearMonth: YearMonth, isEn: Boolean): String {
    return if (isEn) {
        val monthName = yearMonth.month.getDisplayName(JavaTextStyle.FULL, Locale.ENGLISH)
        "$monthName ${yearMonth.year}"
    } else {
        "Tháng ${yearMonth.monthValue}, ${yearMonth.year}"
    }
}

@Composable
fun AppDatePickerPopup(
    initialMillis: Long,
    preserveTimeOfDay: Boolean,
    isEn: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit
) {
    val spacing = MaterialTheme.spacing
    val colors = MaterialTheme.appColors
    val typography = MaterialTheme.typography
    val zone = remember { ZoneId.systemDefault() }
    val initialDate = remember(initialMillis, zone) {
        Instant.ofEpochMilli(initialMillis).atZone(zone).toLocalDate()
    }
    var selectedDate by remember(initialDate) { mutableStateOf(initialDate) }
    var displayedMonth by remember(initialDate) { mutableStateOf(YearMonth.from(initialDate)) }
    val today = remember(zone) { LocalDate.now(zone) }
    val weekDays = remember(isEn) {
        if (isEn) listOf("Mo", "Tu", "We", "Th", "Fr", "Sa", "Su")
        else listOf("T2", "T3", "T4", "T5", "T6", "T7", "CN")
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = spacing.space16)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                ),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier
                    .widthIn(max = spacing.dialogMaxWidth)
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    ),
                shape = RoundedCornerShape(spacing.radiusLarge),
                color = colors.surfaceGrouped,
                shadowElevation = spacing.space16,
                border = BorderStroke(spacing.borderThin, colors.border)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(spacing.space16)
                ) {
                    // Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(spacing.space10),
                            modifier = Modifier.weight(1f)
                        ) {
                            IconBadge(
                                icon = LucideIcons.Calendar,
                                backgroundColor = WarningOrange,
                                size = spacing.iconButton,
                                iconSize = spacing.iconRegular,
                                cornerRadius = spacing.radiusSmall,
                                tint = Color.White
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(spacing.space2)) {
                                Text(
                                    text = if (isEn) "Select Date" else "Chọn ngày",
                                    style = typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textStrong,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = formatSelectedDateSubtitle(selectedDate, isEn),
                                    style = typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.activeContent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        SheetCloseButton(onClick = onDismiss)
                    }

                    Spacer(modifier = Modifier.height(spacing.space14))

                    // Calendar Card
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(spacing.radiusMedium))
                            .background(colors.surfaceRaised)
                            .padding(spacing.space12)
                    ) {
                        // Month navigation
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(spacing.iconButtonSmall)
                                    .clip(RoundedCornerShape(spacing.radiusSmall))
                                    .background(colors.controlBg)
                                    .clickable { displayedMonth = displayedMonth.minusMonths(1) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = LucideIcons.ChevronLeft,
                                    contentDescription = if (isEn) "Previous month" else "Tháng trước",
                                    tint = colors.textStrong,
                                    modifier = Modifier.size(spacing.iconSmallMedium)
                                )
                            }

                            Text(
                                text = formatMonthYearTitle(displayedMonth, isEn),
                                style = typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = colors.textStrong,
                                textAlign = TextAlign.Center
                            )

                            Box(
                                modifier = Modifier
                                    .size(spacing.iconButtonSmall)
                                    .clip(RoundedCornerShape(spacing.radiusSmall))
                                    .background(colors.controlBg)
                                    .clickable { displayedMonth = displayedMonth.plusMonths(1) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = LucideIcons.ChevronRight,
                                    contentDescription = if (isEn) "Next month" else "Tháng sau",
                                    tint = colors.textStrong,
                                    modifier = Modifier.size(spacing.iconSmallMedium)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(spacing.space12))

                        // Weekday labels
                        Row(modifier = Modifier.fillMaxWidth()) {
                            weekDays.forEachIndexed { index, dayLabel ->
                                Text(
                                    text = dayLabel,
                                    style = typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (index >= 5) colors.activeContent.copy(alpha = 0.85f) else colors.textMuted,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(spacing.space6))

                        // 6x7 Calendar Grid (Monday first)
                        val firstOfMonth = remember(displayedMonth) { displayedMonth.atDay(1) }
                        val gridStartDate = remember(firstOfMonth) {
                            firstOfMonth.minusDays((firstOfMonth.dayOfWeek.value - 1).toLong())
                        }
                        val dayCellShape = RoundedCornerShape(spacing.radiusSmall)

                        for (row in 0 until 6) {
                            Row(modifier = Modifier.fillMaxWidth()) {
                                for (col in 0 until 7) {
                                    val cellDate = gridStartDate.plusDays((row * 7 + col).toLong())
                                    val isCurrentMonth =
                                        cellDate.month == displayedMonth.month && cellDate.year == displayedMonth.year
                                    val isSelected = cellDate == selectedDate
                                    val isToday = cellDate == today

                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .aspectRatio(1f)
                                            .padding(spacing.space2)
                                            .clip(dayCellShape)
                                            .background(
                                                when {
                                                    isSelected -> BrandPrimary
                                                    isToday -> BrandPrimary.copy(alpha = if (colors.isDark) 0.18f else 0.10f)
                                                    else -> Color.Transparent
                                                }
                                            )
                                            .then(
                                                if (isToday && !isSelected) {
                                                    Modifier.border(
                                                        width = spacing.borderThin,
                                                        color = BrandPrimary.copy(alpha = 0.45f),
                                                        shape = dayCellShape
                                                    )
                                                } else {
                                                    Modifier
                                                }
                                            )
                                            .clickable {
                                                selectedDate = cellDate
                                                if (!isCurrentMonth) {
                                                    displayedMonth = YearMonth.from(cellDate)
                                                }
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = cellDate.dayOfMonth.toString(),
                                            style = typography.bodyMedium,
                                            fontWeight = when {
                                                isSelected || isToday -> FontWeight.Bold
                                                isCurrentMonth -> FontWeight.Medium
                                                else -> FontWeight.Normal
                                            },
                                            color = when {
                                                isSelected -> Color.White
                                                isToday -> colors.activeContent
                                                isCurrentMonth -> colors.textStrong
                                                else -> colors.textPlaceholder.copy(alpha = 0.45f)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(spacing.space16))

                    SheetActionButtons(
                        cancelText = if (isEn) "Cancel" else "Hủy",
                        confirmText = if (isEn) "Confirm" else "Xác nhận",
                        onCancel = onDismiss,
                        onConfirm = {
                            val c = Calendar.getInstance().apply {
                                if (preserveTimeOfDay) timeInMillis = initialMillis
                                set(Calendar.YEAR, selectedDate.year)
                                set(Calendar.MONTH, selectedDate.monthValue - 1)
                                set(Calendar.DAY_OF_MONTH, selectedDate.dayOfMonth)
                            }
                            onConfirm(c.timeInMillis)
                        },
                        confirmColor = BrandPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun AppTimePickerPopup(
    initialMillis: Long,
    isEn: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit
) {
    val spacing = MaterialTheme.spacing
    val colors = MaterialTheme.appColors
    val typography = MaterialTheme.typography
    val initialCal = remember(initialMillis) {
        Calendar.getInstance().apply { timeInMillis = initialMillis }
    }
    var selectedHour by remember(initialMillis) { mutableIntStateOf(initialCal.get(Calendar.HOUR_OF_DAY)) }
    var selectedMinute by remember(initialMillis) { mutableIntStateOf(initialCal.get(Calendar.MINUTE)) }

    val hourListState = rememberLazyListState(
        initialFirstVisibleItemIndex = (selectedHour - 2).coerceAtLeast(0)
    )
    val minuteListState = rememberLazyListState(
        initialFirstVisibleItemIndex = (selectedMinute - 2).coerceAtLeast(0)
    )
    val hours = remember { (0..23).toList() }
    val minutes = remember { (0..59).toList() }
    val timeItemShape = remember(spacing.radiusSmall) { RoundedCornerShape(spacing.radiusSmall) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = spacing.space16)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                ),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier
                    .widthIn(max = spacing.dialogMaxWidth)
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    ),
                shape = RoundedCornerShape(spacing.radiusLarge),
                color = colors.surfaceGrouped,
                shadowElevation = spacing.space16,
                border = BorderStroke(spacing.borderThin, colors.border)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(spacing.space16)
                ) {
                    // Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(spacing.space10),
                            modifier = Modifier.weight(1f)
                        ) {
                            IconBadge(
                                icon = LucideIcons.Clock,
                                backgroundColor = WarningOrange,
                                size = spacing.iconButton,
                                iconSize = spacing.iconRegular,
                                cornerRadius = spacing.radiusSmall,
                                tint = Color.White
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(spacing.space2)) {
                                Text(
                                    text = if (isEn) "Select Time" else "Chọn thời gian",
                                    style = typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textStrong,
                                    maxLines = 1
                                )
                                Text(
                                    text = "${TwoDigitNumbers[selectedHour.coerceIn(0, 23)]}:${TwoDigitNumbers[selectedMinute.coerceIn(0, 59)]}",
                                    style = typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.activeContent,
                                    maxLines = 1
                                )
                            }
                        }
                        SheetCloseButton(onClick = onDismiss)
                    }

                    Spacer(modifier = Modifier.height(spacing.space14))

                    // Time columns card
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(spacing.radiusMedium))
                            .background(colors.surfaceRaised)
                            .padding(spacing.space12),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.space8)
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = if (isEn) "Hour" else "Giờ",
                                style = typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.textMuted
                            )
                            Spacer(modifier = Modifier.height(spacing.space6))
                            LazyColumn(
                                state = hourListState,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(spacing.buttonHeightSmall * 5),
                                verticalArrangement = Arrangement.spacedBy(spacing.space4)
                            ) {
                                items(hours, key = { it }) { hour ->
                                    val isSelected = hour == selectedHour
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(spacing.buttonHeightSmall)
                                            .clip(timeItemShape)
                                            .background(if (isSelected) BrandPrimary else Color.Transparent)
                                            .clickable { selectedHour = hour },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = TwoDigitNumbers[hour],
                                            style = typography.bodyMedium,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isSelected) Color.White else colors.textStrong
                                        )
                                    }
                                }
                            }
                        }

                        Text(
                            text = ":",
                            style = typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = colors.textStrong
                        )

                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = if (isEn) "Minute" else "Phút",
                                style = typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.textMuted
                            )
                            Spacer(modifier = Modifier.height(spacing.space6))
                            LazyColumn(
                                state = minuteListState,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(spacing.buttonHeightSmall * 5),
                                verticalArrangement = Arrangement.spacedBy(spacing.space4)
                            ) {
                                items(minutes, key = { it }) { minute ->
                                    val isSelected = minute == selectedMinute
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(spacing.buttonHeightSmall)
                                            .clip(timeItemShape)
                                            .background(if (isSelected) BrandPrimary else Color.Transparent)
                                            .clickable { selectedMinute = minute },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = TwoDigitNumbers[minute],
                                            style = typography.bodyMedium,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isSelected) Color.White else colors.textStrong
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(spacing.space16))

                    SheetActionButtons(
                        cancelText = if (isEn) "Cancel" else "Hủy",
                        confirmText = if (isEn) "Confirm" else "Xác nhận",
                        onCancel = onDismiss,
                        onConfirm = {
                            val c = Calendar.getInstance().apply {
                                timeInMillis = initialMillis
                                set(Calendar.HOUR_OF_DAY, selectedHour)
                                set(Calendar.MINUTE, selectedMinute)
                                set(Calendar.SECOND, 0)
                            }
                            onConfirm(c.timeInMillis)
                        },
                        confirmColor = BrandPrimary
                    )
                }
            }
        }
    }
}

@Composable
fun CustomDatePickerDialogModal(
    initialMillis: Long,
    isEn: Boolean,
    @Suppress("UNUSED_PARAMETER") isDark: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit
) {
    val spacing = MaterialTheme.spacing
    val colors = MaterialTheme.appColors
    val typography = MaterialTheme.typography
    var selectedMillis by remember(initialMillis) { mutableLongStateOf(initialMillis) }
    var showDatePopup by remember { mutableStateOf(false) }

    MobileNativeBottomSheet(
        title = if (isEn) "Select Date" else "Tùy chọn ngày",
        icon = LucideIcons.Clock,
        iconColor = WarningOrange,
        onDismiss = onDismiss
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = spacing.inputHeight)
                .clip(RoundedCornerShape(spacing.radiusCompact))
                .background(colors.surfaceRaised)
                .clickable { showDatePopup = true }
                .padding(horizontal = spacing.space14),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.space10)
        ) {
            Icon(
                imageVector = LucideIcons.Clock,
                contentDescription = null,
                tint = colors.accent,
                modifier = Modifier.size(spacing.iconSmallMedium)
            )
            Text(
                text = formatMillis(selectedMillis, DayMonthYearFormatter),
                color = MaterialTheme.colorScheme.onBackground,
                style = typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(spacing.space20))

        SheetActionButtons(
            cancelText = if (isEn) "Cancel" else "Hủy",
            confirmText = if (isEn) "Confirm" else "Xác nhận",
            onCancel = onDismiss,
            onConfirm = { onConfirm(selectedMillis) },
            confirmColor = BrandPrimary
        )
    }

    if (showDatePopup) {
        AppDatePickerPopup(
            initialMillis = selectedMillis,
            preserveTimeOfDay = false,
            isEn = isEn,
            onDismiss = { showDatePopup = false },
            onConfirm = { pickedMillis ->
                selectedMillis = pickedMillis
                showDatePopup = false
            }
        )
    }
}

private enum class RangePickerModalTarget {
    FROM_DATE,
    FROM_TIME,
    TO_DATE,
    TO_TIME
}

@Composable
fun CustomRangePickerDialogModal(
    initialFromMillis: Long,
    initialToMillis: Long,
    isEn: Boolean,
    @Suppress("UNUSED_PARAMETER") isDark: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (Long, Long) -> Unit
) {
    val spacing = MaterialTheme.spacing
    var fromMillis by remember(initialFromMillis) { mutableLongStateOf(initialFromMillis) }
    var toMillis by remember(initialToMillis) { mutableLongStateOf(initialToMillis) }
    var activePopupTarget by remember { mutableStateOf<RangePickerModalTarget?>(null) }

    MobileNativeBottomSheet(
        title = if (isEn) "Custom Time Range" else "Tùy chỉnh thời gian",
        icon = LucideIcons.Clock,
        iconColor = WarningOrange,
        onDismiss = onDismiss
    ) {
        RangeDateTimeRow(
            label = if (isEn) "From" else "Từ thời gian",
            millis = fromMillis,
            onPickDate = { activePopupTarget = RangePickerModalTarget.FROM_DATE },
            onPickTime = { activePopupTarget = RangePickerModalTarget.FROM_TIME }
        )

        Spacer(modifier = Modifier.height(spacing.space12))

        RangeDateTimeRow(
            label = if (isEn) "To" else "Đến thời gian",
            millis = toMillis,
            onPickDate = { activePopupTarget = RangePickerModalTarget.TO_DATE },
            onPickTime = { activePopupTarget = RangePickerModalTarget.TO_TIME }
        )

        Spacer(modifier = Modifier.height(spacing.space20))

        SheetActionButtons(
            cancelText = if (isEn) "Cancel" else "Hủy",
            confirmText = if (isEn) "Confirm" else "Xác nhận",
            onCancel = onDismiss,
            onConfirm = { onConfirm(fromMillis, toMillis) },
            confirmColor = BrandPrimary
        )
    }

    when (activePopupTarget) {
        RangePickerModalTarget.FROM_DATE -> {
            AppDatePickerPopup(
                initialMillis = fromMillis,
                preserveTimeOfDay = true,
                isEn = isEn,
                onDismiss = { activePopupTarget = null },
                onConfirm = { pickedMillis ->
                    fromMillis = pickedMillis
                    activePopupTarget = null
                }
            )
        }
        RangePickerModalTarget.FROM_TIME -> {
            AppTimePickerPopup(
                initialMillis = fromMillis,
                isEn = isEn,
                onDismiss = { activePopupTarget = null },
                onConfirm = { pickedMillis ->
                    fromMillis = pickedMillis
                    activePopupTarget = null
                }
            )
        }
        RangePickerModalTarget.TO_DATE -> {
            AppDatePickerPopup(
                initialMillis = toMillis,
                preserveTimeOfDay = true,
                isEn = isEn,
                onDismiss = { activePopupTarget = null },
                onConfirm = { pickedMillis ->
                    toMillis = pickedMillis
                    activePopupTarget = null
                }
            )
        }
        RangePickerModalTarget.TO_TIME -> {
            AppTimePickerPopup(
                initialMillis = toMillis,
                isEn = isEn,
                onDismiss = { activePopupTarget = null },
                onConfirm = { pickedMillis ->
                    toMillis = pickedMillis
                    activePopupTarget = null
                }
            )
        }
        null -> Unit
    }
}

/** Nhãn + 2 ô chọn [ngày | giờ] (chia theo weight để vừa cả màn hình 320dp) */
@Composable
private fun RangeDateTimeRow(
    label: String,
    millis: Long,
    onPickDate: () -> Unit,
    onPickTime: () -> Unit
) {
    val spacing = MaterialTheme.spacing
    Text(
        text = label,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.labelMedium
    )
    Spacer(modifier = Modifier.height(spacing.space6))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(spacing.space8)
    ) {
        PickerField(
            text = formatMillis(millis, DayMonthYearFormatter),
            onClick = onPickDate,
            modifier = Modifier.weight(1.4f)
        )
        PickerField(
            text = formatMillis(millis, HourMinuteFormatter),
            onClick = onPickTime,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun PickerField(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val spacing = MaterialTheme.spacing
    Box(
        modifier = modifier
            .heightIn(min = spacing.iconButtonLarge)
            .clip(RoundedCornerShape(spacing.radiusCompact))
            .background(MaterialTheme.appColors.surfaceRaised)
            .clickable(onClick = onClick)
            .padding(horizontal = spacing.space12),
        contentAlignment = Alignment.CenterStart
    ) {
        Text(
            text = text,
            color = MaterialTheme.colorScheme.onBackground,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
