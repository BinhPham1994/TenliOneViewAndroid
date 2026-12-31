package com.tenli.oneview.ui.features.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tenli.oneview.R
import com.tenli.oneview.model.network.EventData
import com.tenli.oneview.ui.component.CustomDatePickerDialogModal
import com.tenli.oneview.ui.component.CustomRangePickerDialogModal
import com.tenli.oneview.ui.component.IconBadge
import com.tenli.oneview.ui.component.MobileEventCard
import com.tenli.oneview.ui.component.MobileNativeBottomSheet
import com.tenli.oneview.ui.component.MobileSectionHeader
import com.tenli.oneview.ui.component.MobileTopBar
import com.tenli.oneview.ui.component.rememberIsEnglish
import com.tenli.oneview.ui.component.rememberShimmerProgressState
import com.tenli.oneview.ui.component.shimmerBackground
import com.tenli.oneview.ui.features.event.cameraUuidOrNull
import com.tenli.oneview.ui.features.home.CustomTimeBounds
import com.tenli.oneview.ui.features.home.MobileStatCard
import com.tenli.oneview.ui.features.home.TimeFilter
import com.tenli.oneview.ui.theme.LucideIcons
import com.tenli.oneview.ui.theme.appColors
import com.tenli.oneview.ui.theme.spacing
import com.tenli.oneview.ui.utils.AiModuleOption
import com.tenli.oneview.ui.utils.AiTypeHelper

/**
 * Màn hình "Điều hành" (AI Module Dashboard):
 * - Mặc định hiển thị bảng điều hành + biểu đồ của 1 bài AI đang bật.
 * - Hỗ trợ chuyển nhanh bài AI khác (1 chạm ở thanh chọn bài AI hoặc qua Bộ lọc) kèm lọc thời gian & chi nhánh.
 * - Bám sát bố cục và biểu đồ của các bảng điều hành module AI trong `tenli-oneview`.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiDashboardScreen(
    viewModel: AiDashboardViewModel = viewModel(factory = AiDashboardViewModel.Factory),
    listState: LazyListState,
    isTabActive: Boolean = true,
    onEventClick: (Int) -> Unit,
    onNavigateToEvents: (TimeFilter, Int?, String?, String?, CustomTimeBounds?) -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isEn = rememberIsEnglish()
    val colors = MaterialTheme.appColors
    val spacing = MaterialTheme.spacing
    val haptic = LocalHapticFeedback.current

    var showModulePicker by remember { mutableStateOf(false) }
    var showTimePickerSheet by remember { mutableStateOf(false) }
    var showCustomDateModal by remember { mutableStateOf(false) }
    var showCustomRangeModal by remember { mutableStateOf(false) }

    val currentOnEventClick by rememberUpdatedState(onEventClick)
    val currentOnNavigateToEvents by rememberUpdatedState(onNavigateToEvents)

    LaunchedEffect(isTabActive) {
        if (isTabActive) {
            viewModel.onTabBecameActive()
        } else {
            viewModel.onTabBecameInactive()
        }
    }

    val selectedModule = uiState.selectedModule
    var lastScrolledModuleKey by remember { mutableStateOf(selectedModule?.key) }
    LaunchedEffect(selectedModule?.key) {
        val currentKey = selectedModule?.key
        if (currentKey != null && currentKey != lastScrolledModuleKey) {
            lastScrolledModuleKey = currentKey
            if (listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0) {
                listState.scrollToItem(0)
            }
        }
    }
    val sharedShimmerProgress = rememberShimmerProgressState(enabled = isTabActive && uiState.isLoading)

    val handleOpenModuleEvents: (String?) -> Unit = remember(
        uiState.selectedTimeFilter,
        uiState.selectedServiceId,
        selectedModule?.sensorType
    ) {
        { cameraUuid: String? ->
            val sensorType = selectedModule?.sensorType
            if (!sensorType.isNullOrBlank()) {
                currentOnNavigateToEvents(
                    uiState.selectedTimeFilter,
                    uiState.selectedServiceId,
                    sensorType,
                    cameraUuid,
                    CustomTimeBounds(
                        dateStartMs = uiState.customDateStartMs,
                        dateEndMs = uiState.customDateEndMs,
                        rangeFromMs = uiState.customRangeFromMs,
                        rangeToMs = uiState.customRangeToMs
                    )
                )
            }
        }
    }

    val handleRecentEventClick: (EventData) -> Unit = remember(viewModel) {
        { event ->
            viewModel.cacheClickedEvent(event)
            currentOnEventClick(event.id)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.pageBg)
    ) {
        MobileTopBar(
            title = stringResource(id = R.string.tab_dashboard)
        )

        // Thanh chọn nhanh Bài AI (mặc định 1 bài AI, bấm vào để chuyển sang bài AI khác ngay) + chip Thời gian
        if (selectedModule != null) {
            DashboardQuickSelectorBar(
                selectedModule = selectedModule,
                timeLabel = TimeFilter.formatDisplayLabel(
                    filter = uiState.selectedTimeFilter,
                    isEn = isEn,
                    customDateStartMs = uiState.customDateStartMs,
                    customRangeFromMs = uiState.customRangeFromMs,
                    customRangeToMs = uiState.customRangeToMs
                ),
                isEn = isEn,
                onModuleClick = {
                    try {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    } catch (_: Exception) {
                    }
                    showModulePicker = true
                },
                onTimeClick = {
                    try {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    } catch (_: Exception) {
                    }
                    showTimePickerSheet = true
                }
            )
        }

        PullToRefreshBox(
            isRefreshing = uiState.isRefreshing,
            onRefresh = viewModel::refresh,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            if (selectedModule == null && !uiState.isLoading) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    DashboardChartEmptyPlaceholder(isEn = isEn)
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        top = spacing.space8,
                        bottom = spacing.bottomNavHeight + spacing.space56
                    ),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // 1. Lỗi tải dữ liệu (nếu có)
                    uiState.error?.let { errMsg ->
                        item(key = "dash_error", contentType = "error_banner") {
                            DashboardErrorBanner(
                                message = errMsg,
                                isEn = isEn,
                                onRetry = viewModel::refresh
                            )
                        }
                    }

                    // 2. Lưới 2x2 thẻ KPI
                    item(key = "dash_kpi_grid", contentType = "kpi_grid") {
                        Box(
                            modifier = Modifier
                                .widthIn(max = spacing.contentMaxWidth)
                                .fillMaxWidth()
                                .padding(horizontal = spacing.space10)
                        ) {
                            if (uiState.isKpiLoading && uiState.kpiCards.isEmpty()) {
                                DashboardKpiSkeletonGrid(shimmerProgress = sharedShimmerProgress)
                            } else if (uiState.kpiCards.isNotEmpty()) {
                                DashboardKpiGrid(
                                    cards = uiState.kpiCards,
                                    isEn = isEn,
                                    onCardClick = { handleOpenModuleEvents(null) }
                                )
                            }
                        }
                    }

                    // 3. Biểu đồ xu hướng theo thời gian (Line/Area hoặc Cột đôi Vào/Ra)
                    item(key = "dash_trend_chart", contentType = "trend_chart") {
                        DashboardChartCard(
                            title = if (isEn) uiState.trendTitleEn.ifEmpty { "Event Distribution Over Time" }
                            else uiState.trendTitleVi.ifEmpty { "Phân bổ sự kiện theo thời gian" },
                            isLoading = uiState.isTrendLoading && uiState.trendLabels.isEmpty(),
                            shimmerProgress = sharedShimmerProgress,
                            modifier = Modifier.padding(top = spacing.space12)
                        ) {
                            when (uiState.trendMode) {
                                DashboardTrendMode.DUAL_IN_OUT_BAR -> {
                                    DashboardDualBarChart(
                                        labels = uiState.trendLabels,
                                        primaryValues = uiState.primaryTrendValues,
                                        secondaryValues = uiState.secondaryTrendValues,
                                        isHourly = uiState.isHourlyTrend,
                                        primaryColor = uiState.primaryTrendColor,
                                        secondaryColor = uiState.secondaryTrendColor,
                                        primaryLegend = if (isEn) "Person In" else "Người vào",
                                        secondaryLegend = if (isEn) "Person Out" else "Người ra",
                                        isEn = isEn
                                    )
                                }

                                DashboardTrendMode.SINGLE_AREA_LINE -> {
                                    DashboardAreaLineChart(
                                        labels = uiState.trendLabels,
                                        values = uiState.primaryTrendValues,
                                        isHourly = uiState.isHourlyTrend,
                                        lineColor = uiState.primaryTrendColor,
                                        isEn = isEn
                                    )
                                }
                            }
                        }
                    }

                    // 4a. Biểu đồ đặc thù đặt TRƯỚC biểu đồ Camera (Tỉnh thành LPR / Loại phương tiện VehicleRecognition)
                    if (uiState.secondaryChartType != DashboardSecondaryChartType.NONE &&
                        uiState.secondaryChartPlacement == DashboardSecondaryChartPlacement.BEFORE_CAMERA
                    ) {
                        item(key = "dash_secondary_chart_before", contentType = "secondary_chart") {
                            DashboardSecondaryChartCard(
                                uiState = uiState,
                                isEn = isEn,
                                shimmerProgress = sharedShimmerProgress,
                                modifier = Modifier.padding(top = spacing.space12)
                            )
                        }
                    }

                    // 5. Biểu đồ phân bổ theo Camera (Top 10 - chạm để mở danh sách sự kiện lọc đúng camera & bài AI)
                    item(key = "dash_camera_chart", contentType = "camera_chart") {
                        DashboardChartCard(
                            title = if (isEn) uiState.cameraChartTitleEn.ifEmpty { "Event Distribution by Camera" }
                            else uiState.cameraChartTitleVi.ifEmpty { "Phân bổ sự kiện theo camera" },
                            isLoading = uiState.isCameraChartLoading && uiState.cameraChartBars.isEmpty(),
                            shimmerProgress = sharedShimmerProgress,
                            modifier = Modifier.padding(top = spacing.space12)
                        ) {
                            DashboardHorizontalBarChart(
                                bars = uiState.cameraChartBars,
                                isDual = uiState.cameraChartIsDual,
                                isEn = isEn,
                                onBarClick = { entry ->
                                    handleOpenModuleEvents(entry.clickableCameraUuid)
                                }
                            )
                        }
                    }

                    // 4b. Biểu đồ đặc thù đặt SAU biểu đồ Camera (Tỉ lệ nhận diện theo nhóm của FaceID - khớp face-recognition/DashboardPage.vue)
                    if (uiState.secondaryChartType != DashboardSecondaryChartType.NONE &&
                        uiState.secondaryChartPlacement == DashboardSecondaryChartPlacement.AFTER_CAMERA
                    ) {
                        item(key = "dash_secondary_chart_after", contentType = "secondary_chart") {
                            DashboardSecondaryChartCard(
                                uiState = uiState,
                                isEn = isEn,
                                shimmerProgress = sharedShimmerProgress,
                                modifier = Modifier.padding(top = spacing.space12)
                            )
                        }
                    }

                    // 6. Sự kiện gần đây của bài AI đang chọn
                    if (uiState.recentEvents.isNotEmpty()) {
                        item(key = "dash_recent_header", contentType = "recent_header") {
                            Box(
                                modifier = Modifier
                                    .widthIn(max = spacing.contentMaxWidth)
                                    .fillMaxWidth()
                                    .padding(top = spacing.space28)
                            ) {
                                MobileSectionHeader(
                                    title = if (isEn) "Recent Events" else "Sự kiện gần đây",
                                    actionText = if (isEn) "All" else "Tất cả",
                                    actionColor = colors.textMuted,
                                    onActionClick = { handleOpenModuleEvents(null) }
                                )
                            }
                        }

                        itemsIndexed(
                            items = uiState.recentEvents,
                            key = { _, ev -> "dash_ev_${ev.serviceId}_${ev.id}_${ev.time}" },
                            contentType = { _, _ -> "recent_event_card" }
                        ) { index, event ->
                            val cameraName = event.cameraUuidOrNull?.let { uiState.cameraNameMap[it] }.orEmpty()
                            val onClick = remember(event) { { handleRecentEventClick(event) } }
                            Box(
                                modifier = Modifier
                                    .widthIn(max = spacing.contentMaxWidth)
                                    .fillMaxWidth()
                                    .padding(
                                        start = spacing.space10,
                                        end = spacing.space10,
                                        top = if (index == 0) 0.dp else spacing.space8
                                    )
                            ) {
                                MobileEventCard(
                                    event = event,
                                    cameraName = cameraName,
                                    isListView = true,
                                    enableSharedElement = false,
                                    onClick = onClick
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Bottom sheet chọn bài AI nhanh (1 chạm từ thanh chọn trên đầu màn hình)
    if (showModulePicker && uiState.availableModules.isNotEmpty()) {
        AiModulePickerBottomSheet(
            modules = uiState.availableModules,
            selectedModuleKey = selectedModule?.key,
            isEn = isEn,
            onSelect = { mod ->
                showModulePicker = false
                viewModel.selectModule(mod)
            },
            onDismiss = { showModulePicker = false }
        )
    }

    // Bottom sheet chọn khoảng thời gian trực tiếp khi bấm vào chip thời gian
    if (showTimePickerSheet) {
        DashboardTimeFilterBottomSheet(
            selectedTimeFilter = uiState.selectedTimeFilter,
            customDateStartMs = uiState.customDateStartMs,
            customRangeFromMs = uiState.customRangeFromMs,
            customRangeToMs = uiState.customRangeToMs,
            isEn = isEn,
            onSelect = { filter ->
                showTimePickerSheet = false
                when (filter) {
                    TimeFilter.CUSTOM_DATE -> showCustomDateModal = true
                    TimeFilter.CUSTOM_RANGE -> showCustomRangeModal = true
                    else -> viewModel.setTimeFilter(filter)
                }
            },
            onDismiss = { showTimePickerSheet = false }
        )
    }

    if (showCustomDateModal) {
        CustomDatePickerDialogModal(
            initialMillis = uiState.customDateStartMs,
            isEn = isEn,
            isDark = colors.isDark,
            onDismiss = { showCustomDateModal = false },
            onConfirm = { pickedMillis ->
                val (dayStart, dayEnd) = TimeFilter.dayBounds(pickedMillis)
                showCustomDateModal = false
                viewModel.setTimeFilter(
                    timeFilter = TimeFilter.CUSTOM_DATE,
                    customDateStartMs = dayStart,
                    customDateEndMs = dayEnd
                )
            }
        )
    }

    if (showCustomRangeModal) {
        CustomRangePickerDialogModal(
            initialFromMillis = uiState.customRangeFromMs,
            initialToMillis = uiState.customRangeToMs,
            isEn = isEn,
            isDark = colors.isDark,
            onDismiss = { showCustomRangeModal = false },
            onConfirm = { fromMillis, toMillis ->
                val (startMs, endMs) = if (fromMillis <= toMillis) fromMillis to toMillis else toMillis to fromMillis
                showCustomRangeModal = false
                viewModel.setTimeFilter(
                    timeFilter = TimeFilter.CUSTOM_RANGE,
                    customRangeFromMs = startMs,
                    customRangeToMs = endMs
                )
            }
        )
    }
}

@Composable
private fun DashboardQuickSelectorBar(
    selectedModule: AiModuleOption,
    timeLabel: String,
    isEn: Boolean,
    onModuleClick: () -> Unit,
    onTimeClick: () -> Unit
) {
    val colors = MaterialTheme.appColors
    val spacing = MaterialTheme.spacing
    val pillShape = remember(spacing.radiusCompact) { RoundedCornerShape(spacing.radiusCompact) }
    val modColor = remember(selectedModule.sensorType) { AiTypeHelper.getAiColor(selectedModule.sensorType) }
    val modIcon = remember(selectedModule.key) { aiModuleIcon(selectedModule.key) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.space10, vertical = spacing.space6),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .widthIn(max = spacing.contentMaxWidth)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing.space8),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Nút chọn bài AI có icon badge nền màu + chiều rộng vừa đủ nội dung, căn phải sát chip thời gian
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterEnd
            ) {
                Row(
                    modifier = Modifier
                        .heightIn(min = 40.dp)
                        .clip(pillShape)
                        .background(colors.surface)
                        .clickable(onClick = onModuleClick)
                        .padding(
                            start = spacing.space8,
                            end = spacing.space10,
                            top = spacing.space8,
                            bottom = spacing.space8
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.space8)
                ) {
                    IconBadge(
                        icon = modIcon,
                        backgroundColor = modColor,
                        size = 24.dp,
                        iconSize = 14.dp,
                        cornerRadius = spacing.radiusTiny
                    )
                    Text(
                        text = if (isEn) selectedModule.labelEn else selectedModule.labelVi,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textStrong,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Icon(
                        imageVector = LucideIcons.ChevronDown,
                        contentDescription = null,
                        tint = colors.textMuted,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            // Chip chọn nhanh khoảng thời gian đồng bộ chiều cao & style phẳng
            Row(
                modifier = Modifier
                    .heightIn(min = 40.dp)
                    .clip(pillShape)
                    .background(colors.surface)
                    .clickable(onClick = onTimeClick)
                    .padding(horizontal = spacing.space12, vertical = spacing.space8),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.space6)
            ) {
                Icon(
                    imageVector = LucideIcons.Clock,
                    contentDescription = null,
                    tint = colors.textMuted,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = timeLabel,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textStrong,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun DashboardKpiGrid(
    cards: List<DashboardKpiCardModel>,
    isEn: Boolean,
    onCardClick: () -> Unit
) {
    val spacing = MaterialTheme.spacing
    Column(verticalArrangement = Arrangement.spacedBy(spacing.space10)) {
        val rows = remember(cards) { cards.chunked(2) }
        rows.forEach { rowCards ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.space10)
            ) {
                rowCards.forEach { card ->
                    DashboardKpiCard(
                        card = card,
                        isEn = isEn,
                        onClick = onCardClick,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (rowCards.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun DashboardKpiCard(
    card: DashboardKpiCardModel,
    isEn: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val iconVector: ImageVector = when (card.icon) {
        DashboardKpiIcon.TOTAL -> LucideIcons.BarChart2
        DashboardKpiIcon.MORNING_PEAK -> LucideIcons.Sunrise
        DashboardKpiIcon.AFTERNOON_PEAK -> LucideIcons.Sunset
        DashboardKpiIcon.EVENING_PEAK -> LucideIcons.Moon
        DashboardKpiIcon.ACTIVE_CAMERAS -> LucideIcons.Video
        DashboardKpiIcon.CAR, DashboardKpiIcon.TRUCK, DashboardKpiIcon.MOTORBIKE -> LucideIcons.Car
        DashboardKpiIcon.USERS -> LucideIcons.Users
        DashboardKpiIcon.STRANGER -> LucideIcons.User
        DashboardKpiIcon.PERSON_IN -> LucideIcons.LogIn
        DashboardKpiIcon.PERSON_OUT -> LucideIcons.LogOut
        DashboardKpiIcon.BALANCE -> LucideIcons.ArrowLeftRight
        DashboardKpiIcon.ALERT -> LucideIcons.AlertTriangle
        DashboardKpiIcon.FLAME -> LucideIcons.Flame
        DashboardKpiIcon.SHIELD_CHECK -> LucideIcons.ShieldCheck
        DashboardKpiIcon.SHIELD_ALERT -> LucideIcons.ShieldAlert
    }
    val gradient = remember(card.accentColor) {
        listOf(
            card.accentColor.copy(alpha = 0.88f),
            card.accentColor
        )
    }

    MobileStatCard(
        label = if (isEn) card.labelEn else card.labelVi,
        mainValue = if (isEn) card.valueEn else card.valueVi,
        subValue = null,
        accentColor = card.accentColor,
        iconGradient = gradient,
        icon = iconVector,
        onClick = onClick,
        modifier = modifier
    )
}

@Composable
private fun DashboardKpiSkeletonGrid(
    shimmerProgress: androidx.compose.runtime.State<Float>
) {
    val colors = MaterialTheme.appColors
    val spacing = MaterialTheme.spacing
    val cardShape = remember(spacing.radiusCompact) { RoundedCornerShape(spacing.radiusCompact) }

    Column(verticalArrangement = Arrangement.spacedBy(spacing.space10)) {
        repeat(2) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.space10)
            ) {
                repeat(2) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(124.dp)
                            .clip(cardShape)
                            .shimmerBackground(shimmerProgress, colors.isDark, isSurfaceCard = true)
                    )
                }
            }
        }
    }
}

@Composable
private fun DashboardSecondaryChartCard(
    uiState: AiDashboardUiState,
    isEn: Boolean,
    shimmerProgress: androidx.compose.runtime.State<Float>,
    modifier: Modifier = Modifier
) {
    val isLoading = when (uiState.secondaryChartType) {
        DashboardSecondaryChartType.HORIZONTAL_BAR ->
            uiState.isSecondaryChartLoading && uiState.secondaryChartBars.isEmpty()

        DashboardSecondaryChartType.GROUP_RECOGNITION ->
            uiState.isSecondaryChartLoading && uiState.faceGroupRecognitionEntries.isEmpty()

        DashboardSecondaryChartType.NONE -> false
    }

    DashboardChartCard(
        title = if (isEn) uiState.secondaryChartTitleEn else uiState.secondaryChartTitleVi,
        isLoading = isLoading,
        shimmerProgress = shimmerProgress,
        modifier = modifier
    ) {
        when (uiState.secondaryChartType) {
            DashboardSecondaryChartType.HORIZONTAL_BAR -> {
                DashboardHorizontalBarChart(
                    bars = uiState.secondaryChartBars,
                    isDual = false,
                    isEn = isEn
                )
            }

            DashboardSecondaryChartType.GROUP_RECOGNITION -> {
                DashboardGroupRecognitionChart(
                    groups = uiState.faceGroupRecognitionEntries,
                    isEn = isEn
                )
            }

            DashboardSecondaryChartType.NONE -> Unit
        }
    }
}

@Composable
private fun DashboardChartCard(
    title: String,
    isLoading: Boolean,
    shimmerProgress: androidx.compose.runtime.State<Float>,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val colors = MaterialTheme.appColors
    val spacing = MaterialTheme.spacing
    val cardShape = remember(spacing.radiusCompact) { RoundedCornerShape(spacing.radiusCompact) }

    Box(
        modifier = modifier
            .widthIn(max = spacing.contentMaxWidth)
            .fillMaxWidth()
            .padding(horizontal = spacing.space10)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(colors.surface)
                .padding(spacing.space14),
            verticalArrangement = Arrangement.spacedBy(spacing.space12)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = colors.textStrong,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            if (isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                        .clip(RoundedCornerShape(spacing.radiusSmall))
                        .shimmerBackground(shimmerProgress, colors.isDark, isSurfaceCard = false)
                )
            } else {
                content()
            }
        }
    }
}

@Composable
private fun DashboardErrorBanner(
    message: String,
    isEn: Boolean,
    onRetry: () -> Unit
) {
    val colors = MaterialTheme.appColors
    val spacing = MaterialTheme.spacing
    val shape = remember(spacing.radiusSmall) { RoundedCornerShape(spacing.radiusSmall) }

    Box(
        modifier = Modifier
            .widthIn(max = spacing.contentMaxWidth)
            .fillMaxWidth()
            .padding(horizontal = spacing.space10)
            .padding(bottom = spacing.space10)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(colors.error.copy(alpha = 0.12f))
                .border(spacing.borderThin, colors.error.copy(alpha = 0.30f), shape)
                .padding(horizontal = spacing.space12, vertical = spacing.space10),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.space8)
            ) {
                Icon(
                    imageVector = LucideIcons.AlertTriangle,
                    contentDescription = null,
                    tint = colors.error,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textStrong,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(spacing.space8))
            Text(
                text = if (isEn) "Retry" else "Thử lại",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = colors.accent,
                modifier = Modifier
                    .clip(RoundedCornerShape(spacing.radiusTiny))
                    .clickable(onClick = onRetry)
                    .padding(horizontal = spacing.space6, vertical = spacing.space4)
            )
        }
    }
}

private fun aiModuleIcon(moduleKey: String): ImageVector = when (moduleKey) {
    "FaceID", "NoMaskDetection" -> LucideIcons.User
    "Uniform", "GlovesDetection" -> LucideIcons.ShieldCheck
    "Crowd" -> LucideIcons.Users
    "Heatmap" -> LucideIcons.BarChart2
    "LPR", "Parking", "VehicleRecognition" -> LucideIcons.Car
    "FireSmoke", "Smoking" -> LucideIcons.Flame
    "Helmet", "HairnetDetection" -> LucideIcons.Shield
    "Garbage" -> LucideIcons.Inbox
    "Intrusion", "Violence" -> LucideIcons.ShieldAlert
    "SidewalkEncroachment" -> LucideIcons.MapPin
    "Phone" -> LucideIcons.PhoneCall
    "ObjectTracking" -> LucideIcons.Layers
    "PersonInOut" -> LucideIcons.ArrowLeftRight
    "GestureRecognition" -> LucideIcons.Eye
    "AbsenceDetection" -> LucideIcons.LogOut
    "OrderRecognition" -> LucideIcons.QrCode
    "ContainerManagement" -> LucideIcons.Barcode
    "ConstructionDetection", "WrongWayDetection", "FallDetection", "FloodingDetection" -> LucideIcons.AlertTriangle
    else -> LucideIcons.LayoutDashboard
}

@Composable
private fun AiModulePickerBottomSheet(
    modules: List<AiModuleOption>,
    selectedModuleKey: String?,
    isEn: Boolean,
    onSelect: (AiModuleOption) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = MaterialTheme.appColors
    val spacing = MaterialTheme.spacing
    val rowShape = remember(spacing.radiusSmall) { RoundedCornerShape(spacing.radiusSmall) }

    MobileNativeBottomSheet(
        title = if (isEn) "Select AI Module" else "Chọn bài AI",
        icon = LucideIcons.LayoutDashboard,
        iconColor = colors.accent,
        onDismiss = onDismiss
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 420.dp),
            verticalArrangement = Arrangement.spacedBy(spacing.space2)
        ) {
            items(
                items = modules,
                key = { it.key }
            ) { mod ->
                val isSelected = mod.key == selectedModuleKey
                val modColor = remember(mod.sensorType) { AiTypeHelper.getAiColor(mod.sensorType) }
                val modIcon = remember(mod.key) { aiModuleIcon(mod.key) }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(rowShape)
                        .background(
                            if (isSelected) modColor.copy(alpha = if (colors.isDark) 0.18f else 0.09f)
                            else Color.Transparent
                        )
                        .clickable { onSelect(mod) }
                        .padding(horizontal = spacing.space10, vertical = spacing.space10),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.space12)
                    ) {
                        IconBadge(
                            icon = modIcon,
                            backgroundColor = modColor,
                            size = spacing.iconLarge,
                            iconSize = spacing.iconSmallMedium
                        )
                        Text(
                            text = if (isEn) mod.labelEn else mod.labelVi,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (isSelected) colors.textStrong else colors.textTitle,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (isSelected) {
                        Spacer(modifier = Modifier.width(spacing.space8))
                        Icon(
                            imageVector = LucideIcons.Check,
                            contentDescription = null,
                            tint = modColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DashboardTimeFilterBottomSheet(
    selectedTimeFilter: TimeFilter,
    customDateStartMs: Long,
    customRangeFromMs: Long,
    customRangeToMs: Long,
    isEn: Boolean,
    onSelect: (TimeFilter) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = MaterialTheme.appColors
    val spacing = MaterialTheme.spacing
    val rowShape = remember(spacing.radiusSmall) { RoundedCornerShape(spacing.radiusSmall) }

    val options = remember(isEn) {
        listOf(
            TimeFilter.TODAY to (if (isEn) "Today" else "Hôm nay"),
            TimeFilter.YESTERDAY to (if (isEn) "Yesterday" else "Hôm qua"),
            TimeFilter.LAST_7_DAYS to (if (isEn) "Last 7 days" else "7 ngày qua"),
            TimeFilter.CUSTOM_DATE to (if (isEn) "Select date" else "Tùy chọn ngày"),
            TimeFilter.CUSTOM_RANGE to (if (isEn) "Custom" else "Tùy chỉnh")
        )
    }

    MobileNativeBottomSheet(
        title = if (isEn) "Select Time Range" else "Chọn khoảng thời gian",
        icon = LucideIcons.Clock,
        iconColor = colors.accent,
        onDismiss = onDismiss
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(spacing.space4)
        ) {
            options.forEach { (filter, label) ->
                val isSelected = filter == selectedTimeFilter
                val isCustom = filter == TimeFilter.CUSTOM_DATE || filter == TimeFilter.CUSTOM_RANGE
                val activeCustomDetail = if (isSelected && isCustom) {
                    TimeFilter.formatDisplayLabel(
                        filter = filter,
                        isEn = isEn,
                        customDateStartMs = customDateStartMs,
                        customRangeFromMs = customRangeFromMs,
                        customRangeToMs = customRangeToMs
                    )
                } else {
                    null
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(rowShape)
                        .background(
                            if (isSelected) colors.accent.copy(alpha = if (colors.isDark) 0.18f else 0.09f)
                            else Color.Transparent
                        )
                        .clickable { onSelect(filter) }
                        .padding(horizontal = spacing.space12, vertical = spacing.space12),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.space10)
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (isSelected) colors.textStrong else colors.textTitle,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!activeCustomDetail.isNullOrEmpty() && activeCustomDetail != label) {
                            Text(
                                text = activeCustomDetail,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.accent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(spacing.space8))
                    if (isSelected && !isCustom) {
                        Icon(
                            imageVector = LucideIcons.Check,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(18.dp)
                        )
                    } else if (isCustom) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(spacing.space6)
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = LucideIcons.Check,
                                    contentDescription = null,
                                    tint = colors.accent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Icon(
                                imageVector = LucideIcons.ChevronRight,
                                contentDescription = null,
                                tint = colors.textMuted,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
