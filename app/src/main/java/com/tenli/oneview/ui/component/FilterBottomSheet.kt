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

// =====================================================================================
// Bottom sheet bộ lọc
// =====================================================================================

/** Các ô chọn trong bộ lọc – mỗi ô có 1 dropdown neo ngay bên dưới/bên trên. */
private enum class FilterPicker { SCOPE, TIME, STREAM_CHANNEL, CAMERA, EVENT }

/**
 * Cloned from `MobileFilterBottomSheet.vue`
 */
@Composable
fun MobileFilterBottomSheet(
    title: String = "Bộ lọc",
    showScope: Boolean = true,
    aiServices: List<AIServiceModel> = emptyList(),
    selectedServiceId: Int? = null,
    showTime: Boolean = true,
    selectedTimeFilter: TimeFilter = TimeFilter.TODAY,
    customDateStartMs: Long = TimeFilter.customDateStartMs,
    customDateEndMs: Long = TimeFilter.customDateEndMs,
    customRangeFromMs: Long = TimeFilter.customRangeFromMs,
    customRangeToMs: Long = TimeFilter.customRangeToMs,
    showPlaybackChannel: Boolean = false,
    selectedPlaybackChannel: String = "main",
    defaultPlaybackChannel: String = "main",
    onApplyPlayback: ((timeFilter: TimeFilter, playbackChannel: String) -> Unit)? = null,
    showCamera: Boolean = false,
    cameras: List<CameraModel> = emptyList(),
    selectedCameraUuid: String? = null,
    showEventType: Boolean = false,
    activeModules: List<AiModuleOption>? = null,
    permissionState: UserPermissionState? = null,
    selectedAiType: String? = null,
    allowAllEventTypes: Boolean = true,
    onDismiss: () -> Unit,
    onApply: (serviceId: Int?, timeFilter: TimeFilter, cameraUuid: String?, aiType: String?) -> Unit = { _, _, _, _ -> },
    onApplyWithCustomDates: ((
        serviceId: Int?,
        timeFilter: TimeFilter,
        cameraUuid: String?,
        aiType: String?,
        customDateStartMs: Long,
        customDateEndMs: Long,
        customRangeFromMs: Long,
        customRangeToMs: Long
    ) -> Unit)? = null,
    onReset: () -> Unit
) {
    val isEn = rememberIsEnglish()
    val isDark = rememberIsDarkTheme()
    val spacing = MaterialTheme.spacing
    val colors = MaterialTheme.appColors
    val resolvedActiveModules: List<AiModuleOption> = activeModules ?: if (showEventType) {
        (permissionState ?: UserPermissionManager.permissionState.collectAsStateWithLifecycle().value).activeAiModules
    } else {
        emptyList()
    }
    val sheetShape = remember(spacing.radiusLarge) {
        RoundedCornerShape(topStart = spacing.radiusLarge, topEnd = spacing.radiusLarge)
    }
    val cardShape = remember(spacing.radiusMedium) { RoundedCornerShape(spacing.radiusMedium) }

    var draftServiceId by remember(selectedServiceId) { mutableStateOf(selectedServiceId) }
    var draftTimeFilter by remember(selectedTimeFilter) { mutableStateOf(selectedTimeFilter) }
    var draftCustomDateStartMs by remember(customDateStartMs) { mutableLongStateOf(customDateStartMs) }
    var draftCustomDateEndMs by remember(customDateEndMs) { mutableLongStateOf(customDateEndMs) }
    var draftCustomRangeFromMs by remember(customRangeFromMs) { mutableLongStateOf(customRangeFromMs) }
    var draftCustomRangeToMs by remember(customRangeToMs) { mutableLongStateOf(customRangeToMs) }
    var draftPlaybackChannel by remember(selectedPlaybackChannel) {
        mutableStateOf(if (selectedPlaybackChannel == "sub") "sub" else "main")
    }
    var draftCameraUuid by remember(selectedCameraUuid) { mutableStateOf(selectedCameraUuid) }
    var draftAiType by remember(selectedAiType) { mutableStateOf(selectedAiType) }
    var showCustomDateModal by remember { mutableStateOf(false) }
    var showCustomRangeModal by remember { mutableStateOf(false) }

    // Dropdown đang mở (null = không có)
    var activePicker by remember { mutableStateOf<FilterPicker?>(null) }
    var rootCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val rowRects = remember { mutableStateMapOf<FilterPicker, Rect>() }

    val textColor = colors.textTitle
    val secondaryColor = MaterialTheme.colorScheme.onSurfaceVariant

    val allSystemsLabel = if (isEn) "All systems" else "Tất cả hệ thống"
    val allCamerasLabel = if (isEn) "All cameras" else "Tất cả camera"
    val allEventsLabel = if (isEn) "All events" else "Tất cả sự kiện"

    val dismissPickerOrSheet: () -> Unit = {
        if (activePicker != null) activePicker = null else onDismiss()
    }
    val togglePicker: (FilterPicker) -> Unit = { picker ->
        activePicker = if (activePicker == picker) null else picker
    }

    /** Ghi lại vị trí ô (so với root) để neo dropdown; chỉ ghi khi thay đổi để tránh recompose thừa. */
    fun anchorOf(picker: FilterPicker): Modifier = Modifier.onGloballyPositioned { coords ->
        val root = rootCoords
        if (root != null && root.isAttached && coords.isAttached) {
            val rect = root.localBoundingBoxOf(coords, clipBounds = false)
            if (rowRects[picker] != rect) rowRects[picker] = rect
        }
    }

    MobileFullScreenOverlay(onDismissRequest = dismissPickerOrSheet) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .onGloballyPositioned { rootCoords = it }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = dismissPickerOrSheet
                )
        ) {
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .widthIn(max = spacing.contentMaxWidth)
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { activePicker = null }
                    ),
                shape = sheetShape,
                color = colors.surfaceGrouped
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = spacing.space16)
                        .padding(top = spacing.space10, bottom = spacing.space20),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Drag handle
                    Box(
                        modifier = Modifier
                            .width(spacing.sheetHandleWidth)
                            .height(spacing.sheetHandleHeight)
                            .clip(CircleShape)
                            .background(colors.handle)
                    )

                    Spacer(modifier = Modifier.height(spacing.space10))

                    // Header: Icon ở giữa trên cùng, nút đóng (X) ở góc phải trên
                    Box(modifier = Modifier.fillMaxWidth()) {
                        IconBadge(
                            icon = LucideIcons.ListFilter,
                            backgroundColor = colors.accent,
                            size = spacing.avatarLarge,
                            iconSize = spacing.space28,
                            cornerRadius = spacing.radiusMedium,
                            tint = Color.White,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = spacing.space4)
                        )

                        SheetCloseButton(
                            onClick = {
                                activePicker = null
                                onDismiss()
                            },
                            modifier = Modifier.align(Alignment.TopEnd)
                        )
                    }

                    Spacer(modifier = Modifier.height(spacing.space14))

                    Text(
                        text = if (isEn && title == "Bộ lọc") "Filter" else title,
                        color = colors.textStrong,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = spacing.space8)
                            .padding(bottom = spacing.space16)
                    )

                    // Unified Filter Card
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(cardShape)
                            .background(colors.surfaceRaised)
                            .padding(vertical = spacing.space4)
                    ) {
                        // 1. Scope / Chi nhánh
                        if (showScope && aiServices.isNotEmpty()) {
                            val scopeLabel = remember(aiServices, draftServiceId, allSystemsLabel) {
                                aiServices.find { it.id == draftServiceId }?.name ?: allSystemsLabel
                            }
                            FilterCellRow(
                                icon = LucideIcons.MapPin,
                                badgeColor = BrandAccent,
                                label = scopeLabel,
                                textColor = textColor,
                                secondaryColor = secondaryColor,
                                isExpanded = activePicker == FilterPicker.SCOPE,
                                onClick = { togglePicker(FilterPicker.SCOPE) },
                                modifier = anchorOf(FilterPicker.SCOPE)
                            )
                        }

                        // 2. Time Range
                        if (showTime) {
                            val timeLabel = remember(
                                draftTimeFilter,
                                draftCustomDateStartMs,
                                draftCustomRangeFromMs,
                                draftCustomRangeToMs,
                                isEn
                            ) {
                                TimeFilter.formatDisplayLabel(
                                    filter = draftTimeFilter,
                                    isEn = isEn,
                                    customDateStartMs = draftCustomDateStartMs,
                                    customRangeFromMs = draftCustomRangeFromMs,
                                    customRangeToMs = draftCustomRangeToMs
                                )
                            }
                            FilterCellRow(
                                icon = LucideIcons.Clock,
                                badgeColor = WarningOrange,
                                label = timeLabel,
                                textColor = textColor,
                                secondaryColor = secondaryColor,
                                isExpanded = activePicker == FilterPicker.TIME,
                                onClick = { togglePicker(FilterPicker.TIME) },
                                modifier = anchorOf(FilterPicker.TIME)
                            )
                        }

                        // 2b. Stream Channel (Luồng chính / Luồng phụ - dùng ở tab Xem lại)
                        if (showPlaybackChannel) {
                            val channelLabel = if (draftPlaybackChannel == "sub") {
                                if (isEn) "Sub Stream" else "Luồng phụ"
                            } else {
                                if (isEn) "Main Stream" else "Luồng chính"
                            }
                            FilterCellRow(
                                icon = LucideIcons.Video,
                                badgeColor = BrandAccent,
                                label = channelLabel,
                                textColor = textColor,
                                secondaryColor = secondaryColor,
                                isExpanded = activePicker == FilterPicker.STREAM_CHANNEL,
                                onClick = { togglePicker(FilterPicker.STREAM_CHANNEL) },
                                modifier = anchorOf(FilterPicker.STREAM_CHANNEL)
                            )
                        }

                        // 3. Camera
                        if (showCamera) {
                            val cameraLabel = remember(cameras, draftCameraUuid) {
                                cameras.find { cameraKey(it) == draftCameraUuid }?.name
                            } ?: allCamerasLabel
                            FilterCellRow(
                                icon = LucideIcons.Video,
                                badgeColor = SuccessGreen,
                                label = cameraLabel,
                                textColor = textColor,
                                secondaryColor = secondaryColor,
                                isExpanded = activePicker == FilterPicker.CAMERA,
                                onClick = { togglePicker(FilterPicker.CAMERA) },
                                modifier = anchorOf(FilterPicker.CAMERA)
                            )
                        }

                        // 4. AI Event Type
                        if (showEventType) {
                            val moduleLabel = remember(resolvedActiveModules, draftAiType, isEn, allEventsLabel) {
                                draftAiType?.let { selected ->
                                    resolvedActiveModules.find { it.sensorType == selected }?.let {
                                        if (isEn) it.labelEn else it.labelVi
                                    } ?: AiTypeHelper.getTypeName(selected, isEn)
                                } ?: allEventsLabel
                            }
                            FilterCellRow(
                                icon = LucideIcons.ListFilter,
                                badgeColor = VioletAccent,
                                label = moduleLabel,
                                textColor = textColor,
                                secondaryColor = secondaryColor,
                                isExpanded = activePicker == FilterPicker.EVENT,
                                onClick = { togglePicker(FilterPicker.EVENT) },
                                modifier = anchorOf(FilterPicker.EVENT)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(spacing.space16))

                    // Footer Buttons: Reset & Apply
                    FilterFooterButtons(
                        resetText = if (isEn) "Reset" else "Đặt lại",
                        applyText = if (isEn) "Apply" else "Áp dụng",
                        onReset = {
                            activePicker = null
                            draftServiceId = null
                            draftTimeFilter = TimeFilter.TODAY
                            draftPlaybackChannel = if (defaultPlaybackChannel == "sub") "sub" else "main"
                            draftCameraUuid = null
                            if (allowAllEventTypes) {
                                draftAiType = null
                            }
                            onReset()
                            onDismiss()
                        },
                        onApply = {
                            activePicker = null
                            when {
                                onApplyPlayback != null -> {
                                    when (draftTimeFilter) {
                                        TimeFilter.CUSTOM_DATE -> TimeFilter.setCustomDate(draftCustomDateStartMs)
                                        TimeFilter.CUSTOM_RANGE -> TimeFilter.setCustomRange(draftCustomRangeFromMs, draftCustomRangeToMs)
                                        else -> Unit
                                    }
                                    onApplyPlayback(draftTimeFilter, draftPlaybackChannel)
                                }
                                onApplyWithCustomDates != null -> {
                                    onApplyWithCustomDates(
                                        draftServiceId,
                                        draftTimeFilter,
                                        draftCameraUuid,
                                        draftAiType,
                                        draftCustomDateStartMs,
                                        draftCustomDateEndMs,
                                        draftCustomRangeFromMs,
                                        draftCustomRangeToMs
                                    )
                                }
                                else -> {
                                    when (draftTimeFilter) {
                                        TimeFilter.CUSTOM_DATE -> TimeFilter.setCustomDate(draftCustomDateStartMs)
                                        TimeFilter.CUSTOM_RANGE -> TimeFilter.setCustomRange(draftCustomRangeFromMs, draftCustomRangeToMs)
                                        else -> Unit
                                    }
                                    onApply(draftServiceId, draftTimeFilter, draftCameraUuid, draftAiType)
                                }
                            }
                            onDismiss()
                        }
                    )
                }
            }

            // Anchored Dropdown Menu right at the clicked filter cell (matching BaseSelect in MobileFilterBottomSheet.vue)
            val currentPicker = activePicker
            val anchorRect = if (currentPicker != null) rowRects[currentPicker] else null
            val rootHeightPx = rootCoords?.size?.height?.toFloat() ?: 0f

            if (currentPicker != null && anchorRect != null && rootHeightPx > 0f) {
                when (currentPicker) {
                    FilterPicker.SCOPE -> {
                        val options = remember(aiServices, allSystemsLabel) {
                            buildList<Pair<Int?, String>> {
                                add(null to allSystemsLabel)
                                aiServices.forEach { add(it.id to it.name) }
                            }
                        }
                        AnchoredFilterDropdownMenu(
                            anchorRect = anchorRect,
                            rootHeightPx = rootHeightPx,
                            options = options,
                            selectedKey = draftServiceId,
                            onSelect = {
                                draftServiceId = it
                                draftCameraUuid = null
                                activePicker = null
                            }
                        )
                    }
                    FilterPicker.TIME -> {
                        val options = remember(isEn) {
                            listOf(
                                TimeFilter.TODAY to (if (isEn) "Today" else "Hôm nay"),
                                TimeFilter.YESTERDAY to (if (isEn) "Yesterday" else "Hôm qua"),
                                TimeFilter.LAST_7_DAYS to (if (isEn) "Last 7 days" else "7 ngày qua"),
                                TimeFilter.CUSTOM_DATE to (if (isEn) "Select date" else "Tùy chọn ngày"),
                                TimeFilter.CUSTOM_RANGE to (if (isEn) "Custom" else "Tùy chỉnh")
                            )
                        }
                        AnchoredFilterDropdownMenu(
                            anchorRect = anchorRect,
                            rootHeightPx = rootHeightPx,
                            options = options,
                            selectedKey = draftTimeFilter,
                            onSelect = { selected ->
                                activePicker = null
                                when (selected) {
                                    TimeFilter.CUSTOM_DATE -> showCustomDateModal = true
                                    TimeFilter.CUSTOM_RANGE -> showCustomRangeModal = true
                                    else -> draftTimeFilter = selected
                                }
                            }
                        )
                    }
                    FilterPicker.STREAM_CHANNEL -> {
                        val options = remember(isEn) {
                            listOf(
                                "main" to (if (isEn) "Main Stream" else "Luồng chính"),
                                "sub" to (if (isEn) "Sub Stream" else "Luồng phụ")
                            )
                        }
                        AnchoredFilterDropdownMenu(
                            anchorRect = anchorRect,
                            rootHeightPx = rootHeightPx,
                            options = options,
                            selectedKey = draftPlaybackChannel,
                            onSelect = { selected ->
                                draftPlaybackChannel = selected
                                activePicker = null
                            }
                        )
                    }
                    FilterPicker.CAMERA -> {
                        val options = remember(cameras, allCamerasLabel) {
                            buildList<Pair<String?, String>> {
                                add(null to allCamerasLabel)
                                cameras.forEach { cam -> add(cameraKey(cam) to cam.name) }
                            }
                        }
                        AnchoredFilterDropdownMenu(
                            anchorRect = anchorRect,
                            rootHeightPx = rootHeightPx,
                            options = options,
                            selectedKey = draftCameraUuid,
                            onSelect = {
                                draftCameraUuid = it
                                activePicker = null
                            }
                        )
                    }
                    FilterPicker.EVENT -> {
                        val options = remember(resolvedActiveModules, draftAiType, isEn, allowAllEventTypes) {
                            buildList<Pair<String?, String>> {
                                val addedKeys = HashSet<String>()
                                if (allowAllEventTypes) {
                                    add(null to allEventsLabel)
                                }
                                resolvedActiveModules.forEach { mod ->
                                    if (addedKeys.add(mod.sensorType.lowercase())) {
                                        add(mod.sensorType to (if (isEn) mod.labelEn else mod.labelVi))
                                    }
                                }
                                if (allowAllEventTypes) {
                                    // Bổ sung các eventType riêng bật theo cấu hình dự án (vd. sensor-absence-tracking-camera, sensor-person-in, sensor-person-out, sensor-gesture-camera),
                                    // loại trừ các type chỉ là bài AI chứ không phải type sự kiện (vd. sensor-person-in-out)
                                    val coveredEventTypes = resolvedActiveModules.flatMap { it.eventTypes }.map { it.lowercase() }.toSet()
                                    AiTypeHelper.currentModulesConfig?.enabledSensorTypes?.forEach { rawType ->
                                        val clean = rawType.trim()
                                        val lower = clean.lowercase()
                                        if (clean.isNotEmpty() &&
                                            AiTypeHelper.isAiTypeEnabled(clean) &&
                                            !AiTypeHelper.isNonEventTaskType(clean) &&
                                            lower !in coveredEventTypes &&
                                            addedKeys.add(lower)
                                        ) {
                                            add(clean to AiTypeHelper.getTypeName(clean, isEn))
                                        }
                                    }
                                    val selectedExtra = draftAiType?.trim()
                                    if (!selectedExtra.isNullOrEmpty() &&
                                        !AiTypeHelper.isNonEventTaskType(selectedExtra) &&
                                        addedKeys.add(selectedExtra.lowercase())
                                    ) {
                                        add(selectedExtra to AiTypeHelper.getTypeName(selectedExtra, isEn))
                                    }
                                }
                            }
                        }
                        AnchoredFilterDropdownMenu(
                            anchorRect = anchorRect,
                            rootHeightPx = rootHeightPx,
                            options = options,
                            selectedKey = draftAiType,
                            onSelect = {
                                draftAiType = it
                                activePicker = null
                            }
                        )
                    }
                }
            }

            if (showCustomDateModal) {
                CustomDatePickerDialogModal(
                    initialMillis = draftCustomDateStartMs,
                    isEn = isEn,
                    isDark = isDark,
                    onDismiss = { showCustomDateModal = false },
                    onConfirm = { pickedMillis ->
                        val (dayStart, dayEnd) = TimeFilter.dayBounds(pickedMillis)
                        draftCustomDateStartMs = dayStart
                        draftCustomDateEndMs = dayEnd
                        draftTimeFilter = TimeFilter.CUSTOM_DATE
                        showCustomDateModal = false
                    }
                )
            }

            if (showCustomRangeModal) {
                CustomRangePickerDialogModal(
                    initialFromMillis = draftCustomRangeFromMs,
                    initialToMillis = draftCustomRangeToMs,
                    isEn = isEn,
                    isDark = isDark,
                    onDismiss = { showCustomRangeModal = false },
                    onConfirm = { fromMillis, toMillis ->
                        if (fromMillis <= toMillis) {
                            draftCustomRangeFromMs = fromMillis
                            draftCustomRangeToMs = toMillis
                        } else {
                            draftCustomRangeFromMs = toMillis
                            draftCustomRangeToMs = fromMillis
                        }
                        draftTimeFilter = TimeFilter.CUSTOM_RANGE
                        showCustomRangeModal = false
                    }
                )
            }
        }
    }
}

/** Khóa định danh camera dùng trong bộ lọc (uuid nếu có, ngược lại id) */
private fun cameraKey(camera: CameraModel): String = camera.extra?.uuid ?: camera.id.toString()

/** Hàng 2 nút [Đặt lại] (nền thẻ) + [Áp dụng] (nền chính) ở cuối bộ lọc */
@Composable
private fun FilterFooterButtons(
    resetText: String,
    applyText: String,
    onReset: () -> Unit,
    onApply: () -> Unit
) {
    val spacing = MaterialTheme.spacing
    val colors = MaterialTheme.appColors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(spacing.space10)
    ) {
        FilterFooterButton(
            text = resetText,
            containerColor = colors.buttonSecondaryBg,
            contentColor = colors.textStrong,
            fontWeight = FontWeight.SemiBold,
            onClick = onReset
        )
        FilterFooterButton(
            text = applyText,
            containerColor = colors.accent,
            contentColor = colors.onAccent,
            fontWeight = FontWeight.Bold,
            onClick = onApply
        )
    }
}

@Composable
private fun RowScope.FilterFooterButton(
    text: String,
    containerColor: Color,
    contentColor: Color,
    fontWeight: FontWeight,
    onClick: () -> Unit
) {
    val spacing = MaterialTheme.spacing
    Box(
        modifier = Modifier
            .weight(1f)
            .heightIn(min = spacing.iconButtonLarge)
            .clip(RoundedCornerShape(spacing.radiusCompact))
            .background(containerColor)
            .clickable(onClick = onClick)
            .padding(horizontal = spacing.space8),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = contentColor,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = fontWeight,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun FilterCellRow(
    icon: ImageVector,
    badgeColor: Color,
    label: String,
    textColor: Color,
    secondaryColor: Color,
    isExpanded: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val spacing = MaterialTheme.spacing
    val colors = MaterialTheme.appColors
    val activeRowBg = if (isExpanded) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.04f) else Color.Transparent

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(spacing.listItemHeight)
            .background(activeRowBg)
            .clickable(onClick = onClick)
            .padding(horizontal = spacing.space14),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconBadge(
            icon = icon,
            backgroundColor = badgeColor
        )
        Spacer(modifier = Modifier.width(spacing.space12))
        Text(
            text = label,
            color = textColor,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(spacing.space8))
        Icon(
            imageVector = LucideIcons.ChevronDown,
            contentDescription = null,
            tint = if (isExpanded) colors.accent else secondaryColor,
            modifier = Modifier
                .size(spacing.iconSmall)
                .rotate(if (isExpanded) 180f else 0f)
        )
    }
}

@Composable
internal fun <K> AnchoredFilterDropdownMenu(
    anchorRect: Rect,
    rootHeightPx: Float,
    options: List<Pair<K, String>>,
    selectedKey: K,
    onSelect: (K) -> Unit
) {
    val density = LocalDensity.current
    val spacing = MaterialTheme.spacing
    val colors = MaterialTheme.appColors
    val accent = colors.accent
    val itemTextColor = colors.textTitle
    val selectedItemBg = accent.copy(alpha = if (colors.isDark) 0.16f else 0.09f)
    val menuShape = remember(spacing.radiusCompact) { RoundedCornerShape(spacing.radiusCompact) }
    val itemShape = remember(spacing.radiusSmall) { RoundedCornerShape(spacing.radiusSmall) }

    val itemHeightDp = spacing.buttonHeightSmall
    val verticalPaddingDp = spacing.space8
    val maxDropdownHeightDp = itemHeightDp * DROPDOWN_MAX_VISIBLE_ITEMS
    val gapPx = with(density) { spacing.space4.toPx() }
    val screenEdgeMarginPx = with(density) { spacing.space14.toPx() }

    val naturalHeightDp = (itemHeightDp * options.size + verticalPaddingDp).coerceAtMost(maxDropdownHeightDp)
    val naturalHeightPx = with(density) { naturalHeightDp.toPx() }

    val spaceBelowPx = (rootHeightPx - anchorRect.bottom - gapPx - screenEdgeMarginPx).coerceAtLeast(0f)
    val spaceAbovePx = (anchorRect.top - gapPx - screenEdgeMarginPx).coerceAtLeast(0f)

    val openDownward = spaceBelowPx >= naturalHeightPx || spaceBelowPx >= spaceAbovePx

    val maxAllowedHeightPx = if (openDownward) {
        spaceBelowPx.coerceAtMost(naturalHeightPx)
    } else {
        spaceAbovePx.coerceAtMost(naturalHeightPx)
    }

    val topOffsetPx = if (openDownward) {
        anchorRect.bottom + gapPx
    } else {
        (anchorRect.top - gapPx - maxAllowedHeightPx).coerceAtLeast(screenEdgeMarginPx)
    }

    val widthDp = with(density) { anchorRect.width.toDp() }
    val maxHeightDp = with(density) { maxAllowedHeightPx.toDp() }.coerceAtLeast(itemHeightDp + verticalPaddingDp)

    Surface(
        shape = menuShape,
        color = colors.surfaceMenu,
        shadowElevation = spacing.space12,
        border = BorderStroke(spacing.borderMedium, colors.border),
        modifier = Modifier
            .offset {
                IntOffset(
                    x = anchorRect.left.roundToInt(),
                    y = topOffsetPx.roundToInt()
                )
            }
            .width(widthDp)
            .heightIn(max = maxHeightDp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.space4)
        ) {
            itemsIndexed(
                items = options,
                key = { index, (optionKey, _) -> "${optionKey ?: "__all__"}#$index" }
            ) { _, (key, label) ->
                val isSelected = key == selectedKey
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(itemHeightDp)
                        .clip(itemShape)
                        .background(if (isSelected) selectedItemBg else Color.Transparent)
                        .clickable { onSelect(key) }
                        .padding(horizontal = spacing.space12),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = label,
                        color = if (isSelected) accent else itemTextColor,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (isSelected) {
                        Spacer(modifier = Modifier.width(spacing.space8))
                        Icon(
                            imageVector = LucideIcons.Check,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(spacing.iconSmall)
                        )
                    }
                }
            }
        }
    }
}

// =====================================================================================
// Chọn ngày / khoảng thời gian tùy chỉnh (Compose Popup đồng bộ style hệ thống)
// =====================================================================================

