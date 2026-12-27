package com.tenli.oneview.ui.features.monitor

import android.app.Activity
import android.content.Context
import android.content.pm.ActivityInfo
import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import kotlin.math.abs
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.tenli.oneview.R
import com.tenli.oneview.data.local.MonitorCacheManager
import com.tenli.oneview.data.local.UserPermissionManager
import com.tenli.oneview.data.local.UserSession
import com.tenli.oneview.model.network.CameraModel
import com.tenli.oneview.model.network.EventData
import com.tenli.oneview.model.network.VideoModel
import com.tenli.oneview.ui.component.ActiveFilterChipItem
import com.tenli.oneview.ui.component.ActiveFilterChipsRow
import com.tenli.oneview.ui.component.CameraGridSkeleton
import com.tenli.oneview.ui.component.CardPressIndication
import com.tenli.oneview.ui.component.CommonEmptyState
import com.tenli.oneview.ui.component.EventCardSkeletonList
import com.tenli.oneview.ui.component.IconBadge
import com.tenli.oneview.ui.component.LiveStreamPlayer
import com.tenli.oneview.ui.component.MediaStageEmptyState
import com.tenli.oneview.ui.component.MobileEventCard
import com.tenli.oneview.ui.component.MobileFilterBottomSheet
import com.tenli.oneview.ui.component.MobileFullScreenOverlay
import com.tenli.oneview.ui.component.MobileSectionHeader
import com.tenli.oneview.ui.component.MobileTopActionButton
import com.tenli.oneview.ui.component.MobileTopBar
import com.tenli.oneview.ui.component.MobileTopPopupManager
import com.tenli.oneview.ui.component.SheetCloseButton
import com.tenli.oneview.ui.component.VideoPlayer
import com.tenli.oneview.ui.component.WaveDotsLoading
import com.tenli.oneview.ui.component.ZoomableMediaBox
import com.tenli.oneview.ui.component.rememberIsEnglish
import com.tenli.oneview.ui.features.event.parseVideoQueryTime
import com.tenli.oneview.ui.features.event.uniqueKey
import com.tenli.oneview.ui.features.home.TimeFilter
import com.tenli.oneview.ui.features.main.CameraDetailBottomNavigation
import com.tenli.oneview.ui.features.main.CameraDetailTab
import com.tenli.oneview.ui.theme.BrandActiveNavDark
import com.tenli.oneview.ui.theme.BrandLight
import com.tenli.oneview.ui.theme.ErrorRed
import com.tenli.oneview.ui.theme.LucideIcons
import com.tenli.oneview.ui.theme.appColors
import com.tenli.oneview.ui.theme.caption
import com.tenli.oneview.ui.theme.micro
import com.tenli.oneview.ui.theme.spacing
import com.tenli.oneview.ui.utils.AiTypeHelper
import com.tenli.oneview.ui.utils.PlaybackVideoClipper
import com.tenli.oneview.ui.utils.TrackTopItemSizesEffect
import com.tenli.oneview.ui.utils.createTopItemSizeCache
import com.tenli.oneview.ui.utils.smoothScrollToTop
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CameraEventsTabContent(
    uiState: MonitorUiState,
    cameraName: String,
    isTabVisible: Boolean,
    listState: LazyListState,
    bottomClearance: androidx.compose.ui.unit.Dp,
    onApplyEventFilters: (TimeFilter, String?) -> Unit,
    onResetEventFilters: () -> Unit,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onEventClick: (EventData) -> Unit,
    modifier: Modifier = Modifier
) {
    val isEn = rememberIsEnglish()
    val spacing = MaterialTheme.spacing

    val cameraEventFilterChips = remember(
        uiState.cameraEventTimeFilter,
        uiState.cameraEventCustomStartMs,
        uiState.cameraEventCustomEndMs,
        uiState.cameraEventCustomRangeFromMs,
        uiState.cameraEventCustomRangeToMs,
        uiState.cameraEventAiType,
        isEn
    ) {
        buildList {
            if (uiState.cameraEventTimeFilter != TimeFilter.TODAY) {
                add(
                    ActiveFilterChipItem(
                        key = "cam_time_${uiState.cameraEventTimeFilter.name}_${uiState.cameraEventCustomStartMs}_${uiState.cameraEventCustomRangeFromMs}_${uiState.cameraEventCustomRangeToMs}",
                        label = formatCameraEventTimeFilterLabel(uiState, isEn),
                        onRemove = { onApplyEventFilters(TimeFilter.TODAY, uiState.cameraEventAiType) }
                    )
                )
            }
            uiState.cameraEventAiType?.let { aiType ->
                val aiLabel = AiTypeHelper.activeModules.find { it.sensorType == aiType }?.let {
                    if (isEn) it.labelEn else it.labelVi
                } ?: AiTypeHelper.getTypeName(aiType, isEn)
                add(
                    ActiveFilterChipItem(
                        key = "cam_ai_$aiType",
                        label = aiLabel,
                        onRemove = { onApplyEventFilters(uiState.cameraEventTimeFilter, null) }
                    )
                )
            }
        }
    }

    val shouldLoadMore by remember(listState) {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val totalItems = layoutInfo.totalItemsCount
            val lastVisibleIndex = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            totalItems > 1 && lastVisibleIndex >= totalItems - CAMERA_EVENT_LOAD_MORE_THRESHOLD
        }
    }

    LaunchedEffect(
        isTabVisible,
        shouldLoadMore,
        uiState.cameraEvents.size,
        uiState.hasMoreCameraEvents,
        uiState.cameraEventsPaginationVersion
    ) {
        if (isTabVisible &&
            (shouldLoadMore || uiState.cameraEvents.size in 1..CAMERA_EVENT_AUTO_FILL_MAX) &&
            uiState.hasMoreCameraEvents &&
            !uiState.isLoadingCameraEvents &&
            !uiState.isPaginatingCameraEvents
        ) {
            onLoadMore()
        }
    }

    Column(modifier = modifier) {
        ActiveFilterChipsRow(
            chips = cameraEventFilterChips,
            onClearAll = onResetEventFilters,
            modifier = Modifier.padding(top = spacing.space6)
        )

        PullToRefreshBox(
            isRefreshing = uiState.isRefreshingCameraEvents,
            onRefresh = onRefresh,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = spacing.space8, bottom = bottomClearance),
                verticalArrangement = Arrangement.spacedBy(spacing.space10)
            ) {
                if (uiState.isLoadingCameraEvents && uiState.cameraEvents.isEmpty()) {
                    item(key = "cam_event_loading", contentType = "state") {
                        EventCardSkeletonList(
                            isListView = true,
                            count = 4,
                            animate = isTabVisible
                        )
                    }
                } else if (uiState.cameraEvents.isEmpty()) {
                    item(key = "cam_event_empty", contentType = "state") {
                        Box(
                            modifier = Modifier.fillParentMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            CommonEmptyState(
                                text = stringResource(id = R.string.event_empty_state),
                                subtitle = if (uiState.hasActiveCameraEventFilter) {
                                    if (isEn) "Try clearing the active filters" else "Thử xóa bộ lọc đang áp dụng"
                                } else {
                                    null
                                },
                                actionLabel = if (uiState.hasActiveCameraEventFilter) {
                                    if (isEn) "Clear filters" else "Xóa bộ lọc"
                                } else {
                                    null
                                },
                                onAction = if (uiState.hasActiveCameraEventFilter) onResetEventFilters else null
                            )
                        }
                    }
                } else {
                    items(
                        items = uiState.cameraEvents,
                        key = { event -> "cam_ev_${event.uniqueKey()}" },
                        contentType = { "cam_event_card" }
                    ) { event ->
                        Box(modifier = Modifier.padding(horizontal = spacing.space10)) {
                            MobileEventCard(
                                event = event,
                                cameraName = cameraName,
                                isListView = true,
                                enableSharedElement = false,
                                onClick = { onEventClick(event) }
                            )
                        }
                    }

                    if (uiState.isPaginatingCameraEvents) {
                        item(key = "cam_event_paging", contentType = "paging") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(spacing.space16),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isTabVisible) {
                                    WaveDotsLoading(
                                        dotSize = spacing.space6,
                                        dotColor = MaterialTheme.appColors.accent,
                                        maxOffset = spacing.space6
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private val DayDisplayFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.getDefault())
internal val DateTimeFormatterFull: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss dd/MM/yyyy", Locale.getDefault())
private val ShortDateTimeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM HH:mm", Locale.getDefault())

private fun formatCameraEventTimeFilterLabel(uiState: MonitorUiState, isEn: Boolean): String {
    return when (val filter = uiState.cameraEventTimeFilter) {
        TimeFilter.CUSTOM_DATE -> {
            val prefix = if (isEn) filter.titleEn else filter.title
            val startMs = uiState.cameraEventCustomStartMs.takeIf { it > 0L } ?: TimeFilter.customDateStartMs
            val formatted = Instant.ofEpochMilli(startMs).atZone(ZoneId.systemDefault()).format(DayDisplayFormatter)
            "$prefix ($formatted)"
        }
        TimeFilter.CUSTOM_RANGE -> {
            val fromMs = uiState.cameraEventCustomRangeFromMs.takeIf { it > 0L } ?: TimeFilter.customRangeFromMs
            val toMs = uiState.cameraEventCustomRangeToMs.takeIf { it > 0L } ?: TimeFilter.customRangeToMs
            val zone = ZoneId.systemDefault()
            val fromStr = Instant.ofEpochMilli(fromMs).atZone(zone).format(ShortDateTimeFormatter)
            val toStr = Instant.ofEpochMilli(toMs).atZone(zone).format(ShortDateTimeFormatter)
            "$fromStr - $toStr"
        }
        else -> TimeFilter.formatDisplayLabel(filter, isEn)
    }
}

