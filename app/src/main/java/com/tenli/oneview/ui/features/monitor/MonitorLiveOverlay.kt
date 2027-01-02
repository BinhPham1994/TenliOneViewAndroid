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
import androidx.compose.ui.input.nestedscroll.nestedScroll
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
import com.tenli.oneview.ui.features.main.ScrollHideBottomBarContainer
import com.tenli.oneview.ui.features.main.rememberScrollHideBottomBarState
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

/**
 * Lớp phủ toàn màn hình cho trang Xem trực tiếp 1x1 (đặt ở zIndex(30f) trong MainScreen,
 * phía trên thanh điều hướng dưới cùng giống hệt màn hình Cấu hình thông báo).
 * Nhờ đó khi trượt vào hoặc bấm Back trượt ra, toàn bộ chiều cao từ đỉnh xuống đáy màn hình
 * (bao gồm phần đè lên menu bottom) cùng di chuyển mượt mà.
 */
@Composable
fun MonitorLiveCameraOverlay(
    viewModel: MonitorViewModel,
    isTabActive: Boolean,
    modifier: Modifier = Modifier,
    onFullscreenChange: (Boolean) -> Unit = {},
    onLiveScreenOpenChange: (Boolean) -> Unit = {},
    onSheetRevealingChange: (Boolean) -> Unit = {},
    onEventClick: (Int) -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val activePlaybackVideo = viewModel.activePlaybackVideo ?: uiState.selectedPlaybackVideo
    val isPlaybackPlaying = if (viewModel.activePlaybackVideo != null) {
        viewModel.activePlaybackPlaying
    } else {
        uiState.isPlaybackPlaying
    }
    val activePlaybackInitialSeekMs = if (viewModel.activePlaybackVideo != null) {
        viewModel.activePlaybackInitialSeekMs
    } else {
        uiState.playbackInitialSeekMs
    }
    val activity = LocalContext.current as? Activity

    // fullscreenIndex != null: 1x1 single-camera landscape fullscreen
    var fullscreenIndex by remember { mutableStateOf<Int?>(null) }

    val activeLiveCamera = uiState.selectedCameras.getOrNull(0)
    val isLiveScreenOpen = activeLiveCamera != null

    // Giữ lại thông tin camera cuối cùng trong lúc hiệu ứng trượt đóng từ trên xuống dưới đang chạy
    var displayedLiveCamera by remember { mutableStateOf<SelectedCamera?>(activeLiveCamera) }
    var skipExitAnimation by remember { mutableStateOf(false) }
    var isSlideAnimating by remember { mutableStateOf(false) }
    var animatedForCamId by remember { mutableStateOf(activeLiveCamera?.camera?.id) }
    // Trượt mở/đóng từ dưới lên trên trực tiếp trên GPU RenderThread (khớp 100% với EventDetailScreen)
    val slideFraction = remember { Animatable(if (isLiveScreenOpen) 0f else 1f) }

    LaunchedEffect(activeLiveCamera) {
        if (activeLiveCamera != null) {
            displayedLiveCamera = activeLiveCamera
        }
    }

    LaunchedEffect(isLiveScreenOpen, activeLiveCamera?.camera?.id) {
        val targetCam = activeLiveCamera
        if (targetCam != null) {
            skipExitAnimation = false
            displayedLiveCamera = targetCam
            if (animatedForCamId != targetCam.camera.id) {
                animatedForCamId = targetCam.camera.id
                slideFraction.snapTo(1f)
            }
            if (slideFraction.value > 0f) {
                isSlideAnimating = true
                try {
                    slideFraction.animateTo(
                        targetValue = 0f,
                        animationSpec = tween(
                            durationMillis = LIVE_PAGE_ENTER_DURATION_MS,
                            easing = LivePageEnterEasing
                        )
                    )
                } finally {
                    isSlideAnimating = false
                }
            }
        } else if (displayedLiveCamera != null) {
            animatedForCamId = null
            if (skipExitAnimation) {
                slideFraction.snapTo(1f)
                isSlideAnimating = false
            } else {
                isSlideAnimating = true
                try {
                    slideFraction.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(
                            durationMillis = LIVE_PAGE_EXIT_DURATION_MS,
                            easing = LivePageExitEasing
                        )
                    )
                } finally {
                    isSlideAnimating = false
                }
            }
            if (uiState.selectedCameras.getOrNull(0) == null) {
                displayedLiveCamera = null
            }
        }
    }

    val canUseDetailFullscreen = uiState.cameraStageMode != CameraDetailTab.PLAYBACK ||
        activePlaybackVideo != null
    val isSingleFullscreen =
        fullscreenIndex == 0 && isLiveScreenOpen && canUseDetailFullscreen

    LaunchedEffect(isTabActive, canUseDetailFullscreen) {
        if ((!isTabActive || !canUseDetailFullscreen) && fullscreenIndex != null) {
            restoreSystemOrientationAndBars(activity)
            fullscreenIndex = null
        }
    }

    LaunchedEffect(isLiveScreenOpen) {
        onLiveScreenOpenChange(isLiveScreenOpen)
    }

    LaunchedEffect(isLiveScreenOpen, isSingleFullscreen) {
        if (!isLiveScreenOpen && fullscreenIndex != null) {
            restoreSystemOrientationAndBars(activity)
            fullscreenIndex = null
        }
        onFullscreenChange(isSingleFullscreen)
    }

    val handleCameraDetailBack: () -> Unit = {
        when {
            isSingleFullscreen -> {
                restoreSystemOrientationAndBars(activity)
                fullscreenIndex = null
            }
            uiState.cameraDetailTab != CameraDetailTab.LIVE -> {
                viewModel.selectCameraDetailTab(CameraDetailTab.LIVE)
            }
            else -> {
                skipExitAnimation = false
                viewModel.closeLiveCamera()
            }
        }
    }

    val handleSwipeDismissed: () -> Unit = {
        skipExitAnimation = true
        if (isSingleFullscreen) {
            restoreSystemOrientationAndBars(activity)
            fullscreenIndex = null
        }
        viewModel.closeLiveCamera()
    }

    if (isSingleFullscreen) {
        LandscapeFullscreenHandler(
            activity = activity,
            onExit = {
                restoreSystemOrientationAndBars(activity)
                fullscreenIndex = null
            }
        )
    } else if (isLiveScreenOpen && isTabActive) {
        BackHandler(onBack = handleCameraDetailBack)
    }

    val currentCam = activeLiveCamera ?: displayedLiveCamera
    if (currentCam != null) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationY = slideFraction.value * size.height
                }
        ) {
            MobileLiveCameraScreen(
                uiState = uiState,
                activePlaybackVideo = activePlaybackVideo,
                isPlaybackPlaying = isPlaybackPlaying,
                activePlaybackInitialSeekMs = activePlaybackInitialSeekMs,
                liveCursorMsProvider = { viewModel.livePlaybackCursorMs },
                liveRecordingEndMsProvider = { viewModel.livePlaybackRecordingEndMs },
                selectedCamera = currentCam,
                isFavorite = currentCam.camera.id in uiState.favoriteCameraIds,
                onToggleFavorite = { viewModel.toggleFavoriteCamera(currentCam.camera.id) },
                isTabActive = isTabActive && isLiveScreenOpen,
                isFullscreen = isSingleFullscreen,
                isSliding = isSlideAnimating,
                isClosing = !isLiveScreenOpen,
                onBackClick = handleCameraDetailBack,
                onSwipeDismissed = handleSwipeDismissed,
                onSheetRevealingChange = onSheetRevealingChange,
                onToggleFullscreen = {
                    if (isSingleFullscreen) {
                        restoreSystemOrientationAndBars(activity)
                        fullscreenIndex = null
                    } else {
                        fullscreenIndex = 0
                    }
                },
                onRetryClick = { viewModel.retryCameraStream(0) },
                onSuccess = { viewModel.resetRetryCount(0) },
                onSnapshotError = { viewModel.onSnapshotLoadError(0) },
                onReloadClick = { viewModel.reloadLiveCamera() },
                onSwitchChannel = { channel -> viewModel.switchLiveChannel(channel) },
                onToggleOriginalRatio = { viewModel.toggleLiveCameraOriginalRatio(currentCam.camera.id) },
                onSelectDetailTab = { tab -> viewModel.selectCameraDetailTab(tab) },
                onSetPlaybackPlaying = { isPlaying -> viewModel.setPlaybackPlaying(isPlaying) },
                onSelectPlaybackDate = { dayMs -> viewModel.selectPlaybackDate(dayMs) },
                onStepPlaybackDate = { delta -> viewModel.stepPlaybackDate(delta) },
                onSeekPlaybackToTime = { targetMs -> viewModel.seekPlaybackToTime(targetMs) },
                onSelectPlaybackClip = { clip -> viewModel.selectPlaybackClip(clip) },
                onJumpPlaybackBy = { deltaMs -> viewModel.jumpPlaybackBy(deltaMs) },
                onCyclePlaybackSpeed = { viewModel.cyclePlaybackSpeed() },
                onTogglePlaybackMute = { viewModel.togglePlaybackMute() },
                onStartPlaybackRecording = { viewModel.startPlaybackRecording() },
                onStopPlaybackRecording = { viewModel.stopAndExportPlaybackRecording() },
                onCancelPlaybackRecording = { viewModel.cancelPlaybackRecording(silent = false) },
                onLoadOlderPlaybackClipsInDay = { viewModel.loadOlderClipsForSelectedDay() },
                onPlaybackTimeUpdate = { posMs -> viewModel.onPlaybackTimeUpdate(posMs) },
                onPlaybackClipEnded = { viewModel.onPlaybackClipEnded() },
                onApplyEventFilters = { filter, aiType -> viewModel.applyCameraEventFilters(filter, aiType) },
                onApplyEventFiltersWithDates = { filter, aiType, dateStart, dateEnd, rangeFrom, rangeTo ->
                    viewModel.applyCameraEventFilters(
                        filter = filter,
                        aiType = aiType,
                        customDateStartMs = dateStart,
                        customDateEndMs = dateEnd,
                        customRangeFromMs = rangeFrom,
                        customRangeToMs = rangeTo
                    )
                },
                onResetEventFilters = { viewModel.resetCameraEventFilters() },
                onRefreshEvents = { viewModel.refreshCameraEvents() },
                onLoadMoreEvents = { viewModel.loadMoreCameraEvents() },
                onEventItemClick = { event ->
                    viewModel.cacheClickedCameraEvent(event)
                    onEventClick(event.id)
                }
            )
        }
    }
}

internal const val CAMERA_EVENT_LOAD_MORE_THRESHOLD = 5
internal const val CAMERA_EVENT_AUTO_FILL_MAX = 12

private val OrderedCameraDetailTabs = listOf(
    CameraDetailTab.LIVE,
    CameraDetailTab.PLAYBACK,
    CameraDetailTab.EVENTS
)

private const val DETAIL_TAB_SWITCH_DURATION_MS = 250
private val DetailTabSwitchEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
private val DetailTabSwitchAnimSpec = tween<Float>(durationMillis = DETAIL_TAB_SWITCH_DURATION_MS, easing = DetailTabSwitchEasing)

private val DetailSwipeEdgeBuffer = 20.dp
private val DetailSwipeBottomNavExclusion = 96.dp
private val DetailSwipeDirectionLockThreshold = 8.dp
private val DetailSwipeMinFlickDistance = 26.dp
private val DetailSwipeSeekbarZoneHeight = 76.dp
private const val DETAIL_SWIPE_MIN_FLICK_VELOCITY_DP_PER_MS = 0.25f
private const val DETAIL_SWIPE_HORIZONTAL_DOMINANCE = 1.2f

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MobileLiveCameraScreen(
    uiState: MonitorUiState,
    activePlaybackVideo: VideoModel?,
    isPlaybackPlaying: Boolean,
    activePlaybackInitialSeekMs: Long,
    liveCursorMsProvider: () -> Long,
    liveRecordingEndMsProvider: () -> Long,
    selectedCamera: SelectedCamera,
    isFavorite: Boolean = false,
    onToggleFavorite: () -> Unit = {},
    isTabActive: Boolean,
    isFullscreen: Boolean,
    isSliding: Boolean = false,
    isClosing: Boolean = false,
    onBackClick: () -> Unit,
    onSwipeDismissed: () -> Unit = onBackClick,
    onSheetRevealingChange: (Boolean) -> Unit = {},
    onToggleFullscreen: () -> Unit,
    onRetryClick: () -> Unit,
    onSuccess: () -> Unit,
    onSnapshotError: () -> Unit,
    onReloadClick: () -> Unit,
    onSwitchChannel: (Int) -> Unit,
    onToggleOriginalRatio: () -> Unit = {},
    onSelectDetailTab: (CameraDetailTab) -> Unit,
    onSetPlaybackPlaying: (Boolean) -> Unit,
    onSelectPlaybackDate: (Long) -> Unit,
    onStepPlaybackDate: (Int) -> Unit,
    onSeekPlaybackToTime: (Long) -> Unit,
    onSelectPlaybackClip: (PlaybackClipInterval) -> Unit,
    onJumpPlaybackBy: (Long) -> Unit,
    onCyclePlaybackSpeed: () -> Unit,
    onTogglePlaybackMute: () -> Unit,
    onStartPlaybackRecording: () -> Unit,
    onStopPlaybackRecording: () -> Unit,
    onCancelPlaybackRecording: () -> Unit,
    onLoadOlderPlaybackClipsInDay: () -> Unit,
    onPlaybackTimeUpdate: (Long) -> Unit,
    onPlaybackClipEnded: () -> Unit,
    onApplyEventFilters: (TimeFilter, String?) -> Unit,
    onApplyEventFiltersWithDates: (TimeFilter, String?, Long, Long, Long, Long) -> Unit,
    onResetEventFilters: () -> Unit,
    onRefreshEvents: () -> Unit,
    onLoadMoreEvents: () -> Unit,
    onEventItemClick: (EventData) -> Unit
) {
    val isEn = rememberIsEnglish()
    val colors = MaterialTheme.appColors
    val spacing = MaterialTheme.spacing
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val permissionState by UserPermissionManager.permissionState.collectAsStateWithLifecycle()

    val visibleDetailTabs = remember(permissionState.canAccessPlayback, permissionState.canAccessEvents) {
        buildList {
            add(CameraDetailTab.LIVE)
            if (permissionState.canAccessPlayback) add(CameraDetailTab.PLAYBACK)
            if (permissionState.canAccessEvents) add(CameraDetailTab.EVENTS)
        }
    }
    val visibleDetailTabsState by rememberUpdatedState(visibleDetailTabs)

    LaunchedEffect(visibleDetailTabs, uiState.cameraDetailTab) {
        if (uiState.cameraDetailTab !in visibleDetailTabs) {
            onSelectDetailTab(CameraDetailTab.LIVE)
        }
    }

    val liveInfoScrollState = rememberScrollState()
    val playbackListState = rememberLazyListState()
    val eventListState = rememberLazyListState()
    val playbackTopSizes = remember { createTopItemSizeCache() }
    val eventTopSizes = remember { createTopItemSizeCache() }
    TrackTopItemSizesEffect(playbackListState, playbackTopSizes)
    TrackTopItemSizesEffect(eventListState, eventTopSizes)

    // Drag-down-to-dismiss giống hệt màn hình Chi tiết sự kiện (EventDetailScreen)
    val sheetOffsetY = remember(selectedCamera.camera.id) { Animatable(0f) }
    var activeDragOffsetY by remember(selectedCamera.camera.id) { mutableFloatStateOf(0f) }
    var isDraggingSheet by remember(selectedCamera.camera.id) { mutableStateOf(false) }
    var isDismissing by remember(selectedCamera.camera.id) { mutableStateOf(false) }
    LaunchedEffect(selectedCamera.camera.id, isClosing) {
        if (!isClosing && (isDismissing || isDraggingSheet || activeDragOffsetY > 0f || sheetOffsetY.value > 0f)) {
            isDismissing = false
            isDraggingSheet = false
            activeDragOffsetY = 0f
            sheetOffsetY.snapTo(0f)
        }
    }
    val dismissTravelPx = remember(density) { with(density) { LiveSheetDismissTravelDistance.toPx() } }
    val preConsumeVerticalSlopPx = remember(density) { with(density) { LiveSheetPreConsumeVerticalSlop.toPx() } }
    val verticalLockSlopPx = remember(density) { with(density) { LiveSheetVerticalLockSlop.toPx() } }
    val statusBarTopPx = WindowInsets.statusBars.getTop(density).toFloat()
    val statusBarTopPxState by rememberUpdatedState(statusBarTopPx)
    val currentOnSwipeDismissed by rememberUpdatedState(onSwipeDismissed)
    val currentOnSheetRevealingChange by rememberUpdatedState(onSheetRevealingChange)
    val isClosingState by rememberUpdatedState(isClosing || isDismissing)
    val isSheetDragged by remember(selectedCamera.camera.id, sheetOffsetY) {
        derivedStateOf {
            val effective = if (isDraggingSheet) activeDragOffsetY else sheetOffsetY.value
            effective > LIVE_SHEET_DRAGGED_THRESHOLD_PX
        }
    }
    LaunchedEffect(isSheetDragged, isDismissing) {
        currentOnSheetRevealingChange(isSheetDragged || isDismissing)
    }
    DisposableEffect(Unit) {
        onDispose { currentOnSheetRevealingChange(false) }
    }
    val sheetShape = if (!isFullscreen && isSheetDragged) {
        RoundedCornerShape(topStart = spacing.radiusLarge, topEnd = spacing.radiusLarge)
    } else {
        RectangleShape
    }

    fun triggerSmoothDismiss(startOffsetY: Float) {
        if (isDismissing) return
        isDismissing = true
        scope.launch {
            sheetOffsetY.snapTo(startOffsetY)
            isDraggingSheet = false
            activeDragOffsetY = 0f
            sheetOffsetY.animateTo(
                targetValue = dismissTravelPx,
                animationSpec = tween(durationMillis = 300, easing = LivePageExitEasing)
            )
            currentOnSwipeDismissed()
        }
    }

    val effectiveClosing = isClosing || isDismissing

    var showEventFilterSheet by remember { mutableStateOf(false) }

    val bottomClearance = spacing.bottomNavHeight + spacing.space28

    // Keep-Alive + Simultaneous Edge-to-Edge Slide Transition cho 3 tab chi tiết camera (Trực tiếp / Xem lại / Sự kiện)
    var mountedDetailTabs by remember(selectedCamera.camera.id) { mutableStateOf(setOf(uiState.cameraDetailTab)) }
    var activeDetailTab by remember(selectedCamera.camera.id) { mutableStateOf(uiState.cameraDetailTab) }
    var outgoingDetailTab by remember(selectedCamera.camera.id) { mutableStateOf<CameraDetailTab?>(null) }
    var detailPartnerSide by remember(selectedCamera.camera.id) { mutableIntStateOf(1) }
    var isDraggingDetailTab by remember(selectedCamera.camera.id) { mutableStateOf(false) }
    var detailDragOffsetFraction by remember(selectedCamera.camera.id) { mutableFloatStateOf(0f) }
    val detailActiveOffsetFraction = remember(selectedCamera.camera.id) { Animatable(0f) }

    LaunchedEffect(selectedCamera.camera.id, uiState.cameraDetailTab, visibleDetailTabs) {
        val targetTab = uiState.cameraDetailTab
        if (targetTab !in mountedDetailTabs) {
            mountedDetailTabs = mountedDetailTabs + targetTab
        }
        if (targetTab != activeDetailTab) {
            val fromIdx = OrderedCameraDetailTabs.indexOf(activeDetailTab)
            val toIdx = OrderedCameraDetailTabs.indexOf(targetTab)
            val dir = if (toIdx >= fromIdx) 1 else -1
            outgoingDetailTab = activeDetailTab
            activeDetailTab = targetTab
            detailPartnerSide = -dir
            isDraggingDetailTab = false
            detailActiveOffsetFraction.snapTo(dir.toFloat())
            detailActiveOffsetFraction.animateTo(targetValue = 0f, animationSpec = DetailTabSwitchAnimSpec)
            if (!isDraggingDetailTab) {
                outgoingDetailTab = null
            }
        }

        // Pre-mount & pre-measure toàn bộ 3 tab chi tiết camera khi màn hình nghỉ để vuốt ngang qua lại đạt 0ms measure hitch
        val currIdx = visibleDetailTabs.indexOf(targetTab)
        if (currIdx != -1) {
            val neighbors = buildSet {
                visibleDetailTabs.getOrNull(currIdx - 1)?.let { add(it) }
                visibleDetailTabs.getOrNull(currIdx + 1)?.let { add(it) }
            }
            if (!mountedDetailTabs.containsAll(neighbors)) {
                delay(100L)
                mountedDetailTabs = mountedDetailTabs + neighbors
            }
        }
        if (!mountedDetailTabs.containsAll(visibleDetailTabs)) {
            delay(140L)
            mountedDetailTabs = mountedDetailTabs + visibleDetailTabs
        }
    }

    var isStageZoomed by remember(selectedCamera.camera.id, uiState.cameraStageMode, isFullscreen) {
        mutableStateOf(false)
    }
    val isStageZoomedState by rememberUpdatedState(isStageZoomed)
    val playbackHorizontalExclusionRects = remember(selectedCamera.camera.id) { HashMap<String, Rect>() }
    val detailBoxOriginHolder = remember(selectedCamera.camera.id) { arrayOf(Offset.Zero) }
    val onPlaybackHorizontalExclusionChanged: (String, Rect?) -> Unit = remember(playbackHorizontalExclusionRects) {
        { key, rect ->
            if (rect == null) playbackHorizontalExclusionRects.remove(key)
            else playbackHorizontalExclusionRects[key] = rect
        }
    }

    val currentDetailTabState by rememberUpdatedState(uiState.cameraDetailTab)
    val isPlaybackStageState by rememberUpdatedState(uiState.cameraStageMode == CameraDetailTab.PLAYBACK)
    val isFullscreenState by rememberUpdatedState(isFullscreen)
    val isFilterSheetOpenState by rememberUpdatedState(showEventFilterSheet)
    val hasActivePlaybackVideoState by rememberUpdatedState(activePlaybackVideo != null)
    val isPlaybackPlayingState by rememberUpdatedState(isPlaybackPlaying)
    val currentOnSelectDetailTab by rememberUpdatedState(onSelectDetailTab)
    val currentOnSetPlaybackPlaying by rememberUpdatedState(onSetPlaybackPlaying)
    val topBarHeightDp = spacing.topBarHeight

    val detailBottomBarScrollState = rememberScrollHideBottomBarState(
        minDepthFromTop = 280.dp,
        hideThreshold = 240.dp
    )
    val isDetailBottomBarVisibleState by rememberUpdatedState(detailBottomBarScrollState.isVisible)

    LaunchedEffect(activeDetailTab, selectedCamera.camera.id, isFullscreen) {
        detailBottomBarScrollState.show(resetDepth = true)
    }
    // Khi màn Chi tiết sự kiện mở phủ lên chi tiết Camera, hiện sẵn lại menu bottom để khi đóng sẽ thấy ngay
    LaunchedEffect(isTabActive) {
        if (!isTabActive) {
            detailBottomBarScrollState.show()
        }
    }
    LaunchedEffect(isDraggingDetailTab) {
        if (isDraggingDetailTab) {
            detailBottomBarScrollState.show()
        }
    }
    LaunchedEffect(activeDetailTab, selectedCamera.camera.id) {
        snapshotFlow {
            when (activeDetailTab) {
                CameraDetailTab.LIVE -> liveInfoScrollState.canScrollBackward
                CameraDetailTab.PLAYBACK -> playbackListState.canScrollBackward
                CameraDetailTab.EVENTS -> eventListState.canScrollBackward
            }
        }
            .distinctUntilChanged()
            .collect { canScrollBackward ->
                if (!canScrollBackward) {
                    detailBottomBarScrollState.show(resetDepth = true)
                }
            }
    }

    val onBottomDetailTabClick: (CameraDetailTab) -> Unit = remember(scope, selectedCamera.camera.id) {
        { targetTab: CameraDetailTab ->
            if (targetTab != activeDetailTab) {
                if (targetTab == CameraDetailTab.LIVE && isPlaybackPlayingState) {
                    currentOnSetPlaybackPlaying(false)
                }
                val fromIdx = OrderedCameraDetailTabs.indexOf(activeDetailTab)
                val toIdx = OrderedCameraDetailTabs.indexOf(targetTab)
                val dir = if (toIdx >= fromIdx) 1 else -1
                if (targetTab !in mountedDetailTabs) {
                    mountedDetailTabs = mountedDetailTabs + targetTab
                }
                outgoingDetailTab = activeDetailTab
                activeDetailTab = targetTab
                detailPartnerSide = -dir
                isDraggingDetailTab = false
                if (activeDetailTab != currentDetailTabState) {
                    currentOnSelectDetailTab(activeDetailTab)
                }
                scope.launch {
                    detailActiveOffsetFraction.snapTo(dir.toFloat())
                    detailActiveOffsetFraction.animateTo(targetValue = 0f, animationSpec = DetailTabSwitchAnimSpec)
                    if (!isDraggingDetailTab) {
                        outgoingDetailTab = null
                        if (activeDetailTab != currentDetailTabState) {
                            currentOnSelectDetailTab(activeDetailTab)
                        }
                    }
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawBehind {
                val effectiveOffsetY = if (isDraggingSheet) activeDragOffsetY else sheetOffsetY.value
                if (!isFullscreen && (effectiveOffsetY > 0f || isDismissing)) {
                    val dragProgress = (effectiveOffsetY / dismissTravelPx).coerceIn(0f, 1f)
                    drawRect(Color.Black, alpha = LIVE_SHEET_SCRIM_MAX_ALPHA * (1f - dragProgress))
                }
            }
    ) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { coords ->
                detailBoxOriginHolder[0] = coords.positionInWindow()
            }
            .graphicsLayer {
                val effectiveOffsetY = if (isDraggingSheet) activeDragOffsetY else sheetOffsetY.value
                translationY = if (isFullscreen) 0f else effectiveOffsetY
            }
            .clip(sheetShape)
            .background(if (isFullscreen) colors.mediaBg else MaterialTheme.colorScheme.background)
            .pointerInput(selectedCamera.camera.id) {
                val edgeBufferPx = DetailSwipeEdgeBuffer.toPx()
                val bottomNavExclusionPx = DetailSwipeBottomNavExclusion.toPx()
                val lockThresholdPx = DetailSwipeDirectionLockThreshold.toPx()
                val minFlickDistPx = DetailSwipeMinFlickDistance.toPx()
                val topBarHeightPx = topBarHeightDp.toPx()
                val seekbarZoneHeightPx = DetailSwipeSeekbarZoneHeight.toPx()

                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    val widthPx = size.width.toFloat()
                    val heightPx = size.height.toFloat()
                    val startX = down.position.x
                    val startY = down.position.y

                    val originInWindow = detailBoxOriginHolder[0]
                    val downInWindow = Offset(originInWindow.x + startX, originInWindow.y + startY)
                    val isTouchInTimelineControl = activeDetailTab == CameraDetailTab.PLAYBACK &&
                        playbackHorizontalExclusionRects.values.any { it.contains(downInWindow) }

                    val topHeaderBottomY = statusBarTopPxState + topBarHeightPx
                    val playerStageBottomY = topHeaderBottomY + (widthPx / LIVE_STAGE_ASPECT_RATIO)
                    val isTouchInPlaybackSeekbar =
                        isPlaybackStageState &&
                            hasActivePlaybackVideoState &&
                            startY >= (playerStageBottomY - seekbarZoneHeightPx) &&
                            startY <= playerStageBottomY
                    val isTouchInZoomedStage =
                        isStageZoomedState &&
                            startY >= topHeaderBottomY &&
                            startY <= playerStageBottomY

                    if (isFullscreenState ||
                        isFilterSheetOpenState ||
                        isClosingState ||
                        isTouchInTimelineControl ||
                        isTouchInPlaybackSeekbar ||
                        isTouchInZoomedStage
                    ) {
                        return@awaitEachGesture
                    }

                    val isInsideBottomNav = isDetailBottomBarVisibleState &&
                        visibleDetailTabsState.size > 1 &&
                        startY > heightPx - bottomNavExclusionPx
                    val isInsideEdgeBuffer = startX < edgeBufferPx || startX > widthPx - edgeBufferPx
                    val canSwipeHorizontal = !isInsideEdgeBuffer && !isInsideBottomNav && visibleDetailTabsState.size > 1
                    val isInsidePinnedTop = startY <= playerStageBottomY
                    val isLiveBodyAtTop = activeDetailTab == CameraDetailTab.LIVE &&
                        liveInfoScrollState.value == 0 &&
                        startY > playerStageBottomY &&
                        !isInsideBottomNav
                    var canSwipeDismiss = isInsidePinnedTop || isLiveBodyAtTop

                    if (!canSwipeHorizontal && !canSwipeDismiss) {
                        return@awaitEachGesture
                    }

                    val startTime = down.uptimeMillis
                    val startUptimeMs = SystemClock.uptimeMillis()
                    var endTime = startTime
                    var gestureDirection = 0 // 0 = undecided, 1 = horizontal tab, 2 = vertical child scroll, 3 = vertical dismiss
                    var didRevealForCurrentGesture = false
                    var lastX = startX
                    var lastY = startY
                    var dragAnchorX = startX
                    var recentX = startX
                    var recentTime = startTime
                    var prevRecentX = startX
                    var prevRecentTime = startTime

                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        if (event.changes.count { it.pressed } > 1) {
                            if (isDraggingDetailTab) {
                                val startFrom = detailDragOffsetFraction
                                isDraggingDetailTab = false
                                scope.launch {
                                    detailActiveOffsetFraction.snapTo(startFrom)
                                    detailActiveOffsetFraction.animateTo(0f, DetailTabSwitchAnimSpec)
                                    if (!isDraggingDetailTab) {
                                        outgoingDetailTab = null
                                    }
                                }
                            }
                            val currentOffset = if (isDraggingSheet) activeDragOffsetY else sheetOffsetY.value
                            if (currentOffset > 0f || isDraggingSheet) {
                                scope.launch {
                                    sheetOffsetY.snapTo(currentOffset)
                                    isDraggingSheet = false
                                    activeDragOffsetY = 0f
                                    sheetOffsetY.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow))
                                    if (!isDismissing && !isDraggingSheet && sheetOffsetY.value <= LIVE_SHEET_DRAGGED_THRESHOLD_PX) {
                                        currentOnSheetRevealingChange(false)
                                    }
                                }
                            } else if (didRevealForCurrentGesture && !isDismissing) {
                                currentOnSheetRevealingChange(false)
                            }
                            didRevealForCurrentGesture = false
                            gestureDirection = 2
                            break
                        }
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        endTime = change.uptimeMillis

                        if (change.changedToUpIgnoreConsumed()) {
                            lastX = change.position.x
                            lastY = change.position.y
                            if (gestureDirection == 1 || gestureDirection == 3) {
                                change.consume()
                            }
                            break
                        }

                        if (!change.pressed) break

                        if (endTime - recentTime >= 40L) {
                            prevRecentX = recentX
                            prevRecentTime = recentTime
                            recentX = lastX
                            recentTime = endTime
                        }

                        lastX = change.position.x
                        lastY = change.position.y
                        val dx = lastX - startX
                        val dy = lastY - startY
                        val absX = abs(dx)
                        val absY = abs(dy)

                        // Nếu người dùng kéo ngón tay đi lên (cuộn xuống trang), hủy quyền kéo đóng để danh sách bên dưới cuộn bình thường
                        if (gestureDirection == 0 && dy < -preConsumeVerticalSlopPx) {
                            canSwipeDismiss = false
                        }

                        if (gestureDirection == 0) {
                            if (canSwipeHorizontal && absX >= lockThresholdPx && absX > absY * DETAIL_SWIPE_HORIZONTAL_DOMINANCE) {
                                gestureDirection = 1
                                canSwipeDismiss = false
                                val currentVisibleTabs = visibleDetailTabsState
                                val currIdx = currentVisibleTabs.indexOf(activeDetailTab)
                                val inFlightOffset =
                                    if (!isDraggingDetailTab && outgoingDetailTab != null) detailActiveOffsetFraction.value else 0f
                                val canCatchInFlight =
                                    (inFlightOffset > 0.002f && outgoingDetailTab == currentVisibleTabs.getOrNull(currIdx - 1)) ||
                                        (inFlightOffset < -0.002f && outgoingDetailTab == currentVisibleTabs.getOrNull(currIdx + 1))
                                dragAnchorX = if (canCatchInFlight) lastX - inFlightOffset * widthPx else lastX
                                if (canCatchInFlight) {
                                    detailDragOffsetFraction = inFlightOffset
                                    isDraggingDetailTab = true
                                    scope.launch { detailActiveOffsetFraction.stop() }
                                }
                                recentX = lastX
                                recentTime = endTime
                                prevRecentX = lastX
                                prevRecentTime = endTime
                            } else if (canSwipeDismiss && dy > verticalLockSlopPx && dy > absX * 1.35f) {
                                gestureDirection = 3
                                if (!didRevealForCurrentGesture) {
                                    didRevealForCurrentGesture = true
                                    currentOnSheetRevealingChange(true)
                                }
                            } else if (canSwipeDismiss && dy > preConsumeVerticalSlopPx && dy > absX * 1.25f) {
                                if (!didRevealForCurrentGesture) {
                                    didRevealForCurrentGesture = true
                                    currentOnSheetRevealingChange(true)
                                }
                                change.consume()
                            } else if (absY >= lockThresholdPx && (!canSwipeDismiss || dy < 0f)) {
                                gestureDirection = 2
                            }
                        }

                        if (gestureDirection == 2) {
                            break
                        } else if (gestureDirection == 3) {
                            change.consume()
                            activeDragOffsetY = ((dy - verticalLockSlopPx) * LIVE_SHEET_DRAG_RESISTANCE).coerceAtLeast(0f)
                            isDraggingSheet = true
                        } else if (gestureDirection == 1) {
                            change.consume()
                            val currentVisibleTabs = visibleDetailTabsState
                            val currIdx = currentVisibleTabs.indexOf(activeDetailTab)
                            val effectiveDx = lastX - dragAnchorX
                            val rawFraction = if (widthPx > 0f) effectiveDx / widthPx else 0f

                            if (rawFraction < 0f) {
                                val nextTab = currentVisibleTabs.getOrNull(currIdx + 1)
                                if (nextTab != null) {
                                    if (nextTab !in mountedDetailTabs) mountedDetailTabs = mountedDetailTabs + nextTab
                                    outgoingDetailTab = nextTab
                                    detailPartnerSide = 1
                                    detailDragOffsetFraction = rawFraction.coerceIn(-1f, 0f)
                                    isDraggingDetailTab = true
                                } else {
                                    outgoingDetailTab = null
                                    detailDragOffsetFraction = 0f
                                    isDraggingDetailTab = false
                                }
                            } else if (rawFraction > 0f) {
                                val prevTab = currentVisibleTabs.getOrNull(currIdx - 1)
                                if (prevTab != null) {
                                    if (prevTab !in mountedDetailTabs) mountedDetailTabs = mountedDetailTabs + prevTab
                                    outgoingDetailTab = prevTab
                                    detailPartnerSide = -1
                                    detailDragOffsetFraction = rawFraction.coerceIn(0f, 1f)
                                    isDraggingDetailTab = true
                                } else {
                                    outgoingDetailTab = null
                                    detailDragOffsetFraction = 0f
                                    isDraggingDetailTab = false
                                }
                            } else {
                                detailDragOffsetFraction = 0f
                            }
                        }
                    }

                    if (gestureDirection == 3) {
                        val releaseOffsetY = activeDragOffsetY
                        val elapsedMs = (SystemClock.uptimeMillis() - startUptimeMs).coerceAtLeast(1L)
                        val pulledDp = releaseOffsetY.toDp().value
                        val totalDyDp = (lastY - startY).toDp().value
                        val velocityDpPerMs = totalDyDp / elapsedMs.toFloat()
                        val shouldDismiss = pulledDp >= LIVE_SHEET_DISMISS_DISTANCE_DP ||
                            (pulledDp >= LIVE_SHEET_DISMISS_FLICK_DISTANCE_DP &&
                                velocityDpPerMs >= LIVE_SHEET_DISMISS_FLICK_VELOCITY_DP_PER_MS &&
                                elapsedMs < LIVE_SHEET_DISMISS_FLICK_MAX_MS)
                        if (shouldDismiss) {
                            triggerSmoothDismiss(releaseOffsetY)
                        } else {
                            scope.launch {
                                sheetOffsetY.snapTo(releaseOffsetY)
                                isDraggingSheet = false
                                activeDragOffsetY = 0f
                                sheetOffsetY.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow))
                                if (!isDismissing && !isDraggingSheet && sheetOffsetY.value <= LIVE_SHEET_DRAGGED_THRESHOLD_PX) {
                                    currentOnSheetRevealingChange(false)
                                }
                            }
                        }
                    } else if (gestureDirection == 1 && isDraggingDetailTab) {
                        val neighborTab = outgoingDetailTab
                        val side = detailPartnerSide
                        val draggedProgress = (-detailDragOffsetFraction * side).coerceIn(0f, 1f)
                        val usePrevWindow = (endTime - recentTime) < 20L && prevRecentTime < recentTime
                        val refX = if (usePrevWindow) prevRecentX else recentX
                        val refTime = if (usePrevWindow) prevRecentTime else recentTime
                        val dt = (endTime - refTime).coerceAtLeast(1L).toFloat()
                        val velocityX = (lastX - refX).toDp().value / dt
                        val velocityTowardPartner = -velocityX * side
                        val totalAbsX = abs(lastX - startX)

                        val isFlickTowardPartner =
                            velocityTowardPartner >= DETAIL_SWIPE_MIN_FLICK_VELOCITY_DP_PER_MS &&
                                totalAbsX >= minFlickDistPx &&
                                draggedProgress >= 0.03f
                        val isFlickBack = velocityTowardPartner <= -DETAIL_SWIPE_MIN_FLICK_VELOCITY_DP_PER_MS
                        val isDraggedPastThreshold = !isFlickBack && draggedProgress >= 0.26f

                        if (neighborTab != null && (isFlickTowardPartner || isDraggedPastThreshold)) {
                            if (neighborTab == CameraDetailTab.LIVE && isPlaybackPlayingState) {
                                currentOnSetPlaybackPlaying(false)
                            }
                            try {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            } catch (_: Exception) {
                            }
                            val newStartOffset = (detailDragOffsetFraction + side).coerceIn(-1f, 1f)
                            val settleDurationMs = (140 + (abs(newStartOffset) * 115f).toInt()).coerceIn(140, 250)
                            outgoingDetailTab = activeDetailTab
                            activeDetailTab = neighborTab
                            detailPartnerSide = -side
                            detailDragOffsetFraction = newStartOffset
                            if (activeDetailTab != currentDetailTabState) {
                                currentOnSelectDetailTab(activeDetailTab)
                            }
                            scope.launch {
                                detailActiveOffsetFraction.snapTo(newStartOffset)
                                isDraggingDetailTab = false
                                detailActiveOffsetFraction.animateTo(
                                    targetValue = 0f,
                                    animationSpec = tween(durationMillis = settleDurationMs, easing = DetailTabSwitchEasing)
                                )
                                if (!isDraggingDetailTab) {
                                    outgoingDetailTab = null
                                    if (activeDetailTab != currentDetailTabState) {
                                        currentOnSelectDetailTab(activeDetailTab)
                                    }
                                }
                            }
                        } else {
                            val startFrom = detailDragOffsetFraction
                            val settleDurationMs = (130 + (abs(startFrom) * 120f).toInt()).coerceIn(130, 230)
                            scope.launch {
                                detailActiveOffsetFraction.snapTo(startFrom)
                                isDraggingDetailTab = false
                                detailActiveOffsetFraction.animateTo(
                                    targetValue = 0f,
                                    animationSpec = tween(durationMillis = settleDurationMs, easing = DetailTabSwitchEasing)
                                )
                                if (!isDraggingDetailTab) {
                                    outgoingDetailTab = null
                                    if (activeDetailTab != currentDetailTabState) {
                                        currentOnSelectDetailTab(activeDetailTab)
                                    }
                                }
                            }
                        }
                    } else {
                        val currentOffset = if (isDraggingSheet) activeDragOffsetY else sheetOffsetY.value
                        if (currentOffset > 0f || isDraggingSheet) {
                            scope.launch {
                                sheetOffsetY.snapTo(currentOffset)
                                isDraggingSheet = false
                                activeDragOffsetY = 0f
                                sheetOffsetY.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow))
                                if (!isDismissing && !isDraggingSheet && sheetOffsetY.value <= LIVE_SHEET_DRAGGED_THRESHOLD_PX) {
                                    currentOnSheetRevealingChange(false)
                                }
                            }
                        }
                    }

                    val currentEffectiveOffset = if (isDraggingSheet) activeDragOffsetY else sheetOffsetY.value
                    if (didRevealForCurrentGesture &&
                        gestureDirection != 3 &&
                        !isDismissing &&
                        currentEffectiveOffset <= LIVE_SHEET_DRAGGED_THRESHOLD_PX
                    ) {
                        currentOnSheetRevealingChange(false)
                    }
                }
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (!isFullscreen) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.pageBg)
                        .statusBarsPadding()
                ) {
                    MobileTopBar(
                        title = selectedCamera.camera.name,
                        leftAction = if (activeDetailTab == CameraDetailTab.LIVE) {
                            {
                                com.tenli.oneview.ui.component.SheetBackButton(
                                    onClick = onBackClick,
                                    icon = LucideIcons.ChevronDown
                                )
                            }
                        } else {
                            null
                        },
                        rightAction = {
                            when (activeDetailTab) {
                                CameraDetailTab.LIVE -> {
                                    MobileTopActionButton(
                                        icon = if (isFavorite) LucideIcons.StarFilled else LucideIcons.Star,
                                        contentDescription = if (isEn) "Favorite camera" else "Camera yêu thích",
                                        iconTint = if (isFavorite) Color(0xFFF59E0B) else colors.iconDefault,
                                        onClick = {
                                            try {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            } catch (_: Exception) {
                                            }
                                            onToggleFavorite()
                                        }
                                    )
                                }
                                CameraDetailTab.PLAYBACK -> Unit
                                CameraDetailTab.EVENTS -> {
                                    MobileTopActionButton(
                                        icon = LucideIcons.ListFilter,
                                        contentDescription = stringResource(id = R.string.filter_title),
                                        hasActiveDot = uiState.hasActiveCameraEventFilter,
                                        onClick = { showEventFilterSheet = true }
                                    )
                                }
                            }
                        }
                    )
                }
            }

            val effectiveMountedDetailTabs = remember(mountedDetailTabs, uiState.cameraDetailTab) {
                mountedDetailTabs + uiState.cameraDetailTab
            }
            val isEnteringLivePage = isSliding && !effectiveClosing
            val isLiveStageMode = uiState.cameraStageMode == CameraDetailTab.LIVE

            // 1. Khung trình phát 16:9 cố định ở đầu màn hình (giữ nguyên vị trí khi chuyển giữa Trực tiếp / Xem lại / Sự kiện)
            Box(
                modifier = if (isFullscreen) {
                    Modifier
                        .fillMaxSize()
                        .background(colors.mediaBg)
                } else {
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(LIVE_STAGE_ASPECT_RATIO)
                        .background(colors.mediaBg)
                }
            ) {
                if (isLiveStageMode) {
                    CameraGridItem(
                        selectedCamera = selectedCamera,
                        isTabActive = isTabActive && isLiveStageMode,
                        isEntering = isEnteringLivePage,
                        isClosing = effectiveClosing,
                        onClick = {},
                        onRetryClick = onRetryClick,
                        onSuccess = onSuccess,
                        onSnapshotError = onSnapshotError,
                        onFullscreenClick = onToggleFullscreen,
                        onBackToLiveClick = onReloadClick,
                        onSwitchChannel = onSwitchChannel,
                        onRemoveClick = onBackClick,
                        onZoomChanged = { isStageZoomed = it },
                        isOriginalRatio = uiState.isLiveCameraOriginalRatio,
                        onToggleOriginalRatio = onToggleOriginalRatio,
                        isFullscreen = isFullscreen,
                        isCompact = false,
                        showOverlayControls = isFullscreen,
                        showFullscreenButton = isFullscreen,
                        showCloseButton = false
                    )
                } else {
                    CameraPlaybackStage(
                        activePlaybackVideo = activePlaybackVideo,
                        isPlaybackPlaying = isPlaybackPlaying,
                        initialSeekPositionMs = activePlaybackInitialSeekMs,
                        seekRequest = uiState.playbackSeekRequest,
                        playbackSpeed = uiState.playbackSpeed,
                        isMuted = uiState.isPlaybackMuted,
                        liveCursorMsProvider = liveCursorMsProvider,
                        isPlaybackRecording = uiState.isPlaybackRecording,
                        playbackRecordingStartMs = uiState.playbackRecordingStartMs,
                        liveRecordingEndMsProvider = liveRecordingEndMsProvider,
                        isLoadingPlaybacks = uiState.isLoadingPlaybacks,
                        selectedCamera = selectedCamera,
                        isTabActive = isTabActive && !isLiveStageMode && activeDetailTab != CameraDetailTab.LIVE && !effectiveClosing,
                        isFullscreen = isFullscreen,
                        onSnapshotError = onSnapshotError,
                        onToggleFullscreen = onToggleFullscreen,
                        onSetPlaybackPlaying = onSetPlaybackPlaying,
                        onTimeUpdate = onPlaybackTimeUpdate,
                        onVideoEnded = onPlaybackClipEnded,
                        onZoomChanged = { isStageZoomed = it }
                    )
                }
            }

            // 2. Phần danh sách bên dưới khung 16:9 trượt ngang mượt mà giữa 3 tab
            if (!isFullscreen) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .nestedScroll(detailBottomBarScrollState.nestedScrollConnection)
                        .clipToBounds()
                ) {
                    OrderedCameraDetailTabs.forEach { tab ->
                        if (tab in effectiveMountedDetailTabs) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .layout { measurable, constraints ->
                                        val placeable = measurable.measure(constraints)
                                        layout(placeable.width, placeable.height) {
                                            val currentActive = activeDetailTab
                                            val currentOutgoing = outgoingDetailTab
                                            if (tab == currentActive || tab == currentOutgoing) {
                                                val offsetFraction =
                                                    if (isDraggingDetailTab) detailDragOffsetFraction else detailActiveOffsetFraction.value
                                                val tabFraction = when (tab) {
                                                    currentActive -> if (currentOutgoing != null) offsetFraction else 0f
                                                    else -> offsetFraction + detailPartnerSide
                                                }
                                                val offsetX = (tabFraction * placeable.width).toInt()
                                                placeable.placeRelative(
                                                    x = offsetX,
                                                    y = 0,
                                                    zIndex = if (tab == currentActive) 2f else 1f
                                                )
                                            }
                                        }
                                    }
                            ) {
                                when (tab) {
                                    CameraDetailTab.LIVE -> {
                                        CameraLiveTabInfoContent(
                                            uiState = uiState,
                                            selectedCamera = selectedCamera,
                                            isTabVisible = isTabActive && uiState.cameraDetailTab == CameraDetailTab.LIVE,
                                            canAccessPlayback = permissionState.canAccessPlayback,
                                            canAccessEvents = permissionState.canAccessEvents,
                                            bottomClearance = bottomClearance,
                                            onSwitchChannel = onSwitchChannel,
                                            onReloadClick = onReloadClick,
                                            onToggleFullscreen = onToggleFullscreen,
                                            onOpenPlaybackTab = { onBottomDetailTabClick(CameraDetailTab.PLAYBACK) },
                                            onOpenEventsTab = { onBottomDetailTabClick(CameraDetailTab.EVENTS) },
                                            onEventClick = onEventItemClick,
                                            scrollState = liveInfoScrollState,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }

                                    CameraDetailTab.PLAYBACK -> {
                                        CameraPlaybackTimelineContent(
                                            uiState = uiState,
                                            activePlaybackVideo = activePlaybackVideo,
                                            isPlaybackPlaying = isPlaybackPlaying,
                                            liveCursorMsProvider = liveCursorMsProvider,
                                            liveRecordingEndMsProvider = liveRecordingEndMsProvider,
                                            selectedCamera = selectedCamera,
                                            isTabVisible = isTabActive && uiState.cameraDetailTab == CameraDetailTab.PLAYBACK,
                                            listState = playbackListState,
                                            bottomClearance = bottomClearance,
                                            onSelectDate = onSelectPlaybackDate,
                                            onStepDate = onStepPlaybackDate,
                                            onSeekToTime = onSeekPlaybackToTime,
                                            onSelectClip = onSelectPlaybackClip,
                                            onSetPlaying = onSetPlaybackPlaying,
                                            onJumpBy = onJumpPlaybackBy,
                                            onCycleSpeed = onCyclePlaybackSpeed,
                                            onToggleMute = onTogglePlaybackMute,
                                            onStartRecording = onStartPlaybackRecording,
                                            onStopRecording = onStopPlaybackRecording,
                                            onCancelRecording = onCancelPlaybackRecording,
                                            onLoadOlderClipsInDay = onLoadOlderPlaybackClipsInDay,
                                            onHorizontalTouchExclusionChanged = onPlaybackHorizontalExclusionChanged,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }

                                    CameraDetailTab.EVENTS -> {
                                        CameraEventsTabContent(
                                            uiState = uiState,
                                            cameraName = selectedCamera.camera.name,
                                            isTabVisible = isTabActive && uiState.cameraDetailTab == CameraDetailTab.EVENTS,
                                            listState = eventListState,
                                            bottomClearance = bottomClearance,
                                            onApplyEventFilters = onApplyEventFilters,
                                            onResetEventFilters = onResetEventFilters,
                                            onRefresh = onRefreshEvents,
                                            onLoadMore = onLoadMoreEvents,
                                            onEventClick = onEventItemClick,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Menu bottom 3 tính năng của Camera: Trực tiếp | Xem lại | Sự kiện (ẩn khi cuộn sâu, hiện lại khi cuộn lên)
        ScrollHideBottomBarContainer(
            visible = !isFullscreen && visibleDetailTabs.size > 1 && detailBottomBarScrollState.isVisible,
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            CameraDetailBottomNavigation(
                currentTab = activeDetailTab,
                onTabClick = onBottomDetailTabClick,
                onScrollToTop = { tab ->
                    scope.launch {
                        when (tab) {
                            CameraDetailTab.PLAYBACK -> playbackListState.smoothScrollToTop(playbackTopSizes)
                            CameraDetailTab.EVENTS -> eventListState.smoothScrollToTop(eventTopSizes)
                            CameraDetailTab.LIVE -> Unit
                        }
                    }
                },
                visibleTabs = visibleDetailTabs
            )
        }

        if (showEventFilterSheet) {
            MobileFilterBottomSheet(
                showScope = false,
                showTime = true,
                showCamera = false,
                showEventType = true,
                selectedTimeFilter = uiState.cameraEventTimeFilter,
                customDateStartMs = uiState.cameraEventCustomStartMs,
                customDateEndMs = uiState.cameraEventCustomEndMs,
                customRangeFromMs = uiState.cameraEventCustomRangeFromMs,
                customRangeToMs = uiState.cameraEventCustomRangeToMs,
                selectedAiType = uiState.cameraEventAiType,
                onApplyWithCustomDates = { _, timeFilter, _, aiType, dateStart, dateEnd, rangeFrom, rangeTo ->
                    onApplyEventFiltersWithDates(timeFilter, aiType, dateStart, dateEnd, rangeFrom, rangeTo)
                },
                onReset = onResetEventFilters,
                onDismiss = { showEventFilterSheet = false }
            )
        }
    }
    }
}

/**
 * Khung trình phát 16:9 cố định cho chế độ Xem lại (Playback):
 * - Trong lúc đang tải danh sách video hoặc đang nạp luồng video phát lại, hiển thị ngay ảnh snapshot có sẵn của camera
 *   kèm hiệu ứng loading để chuyển đổi từ ô Live sang Playback hoàn toàn liền mạch.
 */
@Composable
private fun CameraPlaybackStage(
    activePlaybackVideo: VideoModel?,
    isPlaybackPlaying: Boolean,
    initialSeekPositionMs: Long,
    seekRequest: Pair<Long, Long>?,
    playbackSpeed: Float,
    isMuted: Boolean,
    liveCursorMsProvider: () -> Long,
    isPlaybackRecording: Boolean,
    playbackRecordingStartMs: Long,
    liveRecordingEndMsProvider: () -> Long,
    isLoadingPlaybacks: Boolean,
    selectedCamera: SelectedCamera,
    isTabActive: Boolean,
    isFullscreen: Boolean,
    onSnapshotError: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onSetPlaybackPlaying: (Boolean) -> Unit,
    onTimeUpdate: (Long) -> Unit,
    onVideoEnded: () -> Unit,
    onZoomChanged: (Boolean) -> Unit = {}
) {
    val context = LocalContext.current
    val colors = MaterialTheme.appColors
    val spacing = MaterialTheme.spacing
    val activeVideo = activePlaybackVideo
    val videoLink = activeVideo?.videoLink.orEmpty()

    var isPlaybackVideoReady by remember(videoLink) { mutableStateOf(false) }
    var isPlaybackError by remember(videoLink) { mutableStateOf(false) }
    var isControllerVisible by remember(videoLink) { mutableStateOf(false) }
    var snapshotFailed by remember(selectedCamera.camera.id, selectedCamera.fallbackImageUrl) { mutableStateOf(false) }

    val camId = selectedCamera.camera.id
    val fallbackUrl = selectedCamera.fallbackImageUrl
    val lastFallbackKeyHolder = remember(camId) { CacheKeyHolder() }
    val targetFallbackMemKey = remember(camId, fallbackUrl) {
        if (fallbackUrl.isEmpty()) null else MonitorCacheManager.liveStageMemCacheKey(camId, fallbackUrl)
    }
    val cardFallbackMemKey = remember(camId, fallbackUrl) {
        if (fallbackUrl.isEmpty()) null else MonitorCacheManager.cardMemCacheKey(camId, fallbackUrl)
    }
    val fallbackImageRequest = remember(camId, fallbackUrl) {
        if (fallbackUrl.isEmpty()) {
            null
        } else {
            ImageRequest.Builder(context)
                .data(MonitorCacheManager.coilDataModel(fallbackUrl))
                .size(LIVE_STAGE_SNAPSHOT_WIDTH_PX, LIVE_STAGE_SNAPSHOT_HEIGHT_PX)
                .precision(Precision.INEXACT)
                .allowHardware(true)
                .allowRgb565(true)
                .crossfade(false)
                .memoryCacheKey(targetFallbackMemKey)
                .diskCacheKey(MonitorCacheManager.diskCacheKey(camId, fallbackUrl))
                .placeholderMemoryCacheKey(lastFallbackKeyHolder.key ?: cardFallbackMemKey)
                .build()
        }
    }

    val stateOverlayBg = if (isFullscreen) colors.mediaBg else colors.surface
    val showSnapshotOverlay = activeVideo == null || (!isPlaybackVideoReady && !isPlaybackError)
    val showLoadingDots = isTabActive && (
        (activeVideo == null && isLoadingPlaybacks) ||
            (activeVideo != null && isPlaybackPlaying && !isPlaybackVideoReady && !isPlaybackError)
        )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(stateOverlayBg)
    ) {
        if (activeVideo != null) {
            VideoPlayer(
                videoUrl = activeVideo.videoLink,
                thumbnailUrl = null,
                deviceKey = UserSession.accessToken,
                isOriginalRatio = false,
                isFullscreen = isFullscreen,
                playWhenReady = isPlaybackPlaying && isTabActive,
                isActive = isTabActive,
                showLoadingOverlay = false,
                initialSeekPositionMs = initialSeekPositionMs.takeIf { it > 0L },
                seekRequest = seekRequest,
                playbackSpeed = playbackSpeed,
                isMuted = isMuted,
                enableZoom = true,
                onZoomChanged = onZoomChanged,
                onPlayingChange = { isPlaybackVideoReady = it },
                onPlayWhenReadyChange = onSetPlaybackPlaying,
                onErrorChange = { isPlaybackError = it },
                onControllerVisibilityChange = { isControllerVisible = it },
                onFullscreenToggle = onToggleFullscreen,
                onTimeUpdate = onTimeUpdate,
                onVideoEnded = onVideoEnded
            )
        }

        // Ảnh snapshot có sẵn của camera hiển thị trong suốt quá trình tải danh sách / nạp video playback
        AnimatedVisibility(
            visible = showSnapshotOverlay,
            enter = fadeIn(animationSpec = tween(150)),
            exit = fadeOut(animationSpec = tween(350)),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(stateOverlayBg),
                contentAlignment = Alignment.Center
            ) {
                if (fallbackImageRequest != null && !snapshotFailed) {
                    AsyncImage(
                        model = fallbackImageRequest,
                        contentDescription = selectedCamera.camera.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                        onSuccess = {
                            lastFallbackKeyHolder.key = targetFallbackMemKey
                        },
                        onError = {
                            if (lastFallbackKeyHolder.key == null) {
                                snapshotFailed = true
                            }
                            onSnapshotError()
                        }
                    )
                }
                if (showLoadingDots) {
                    WaveDotsLoading(dotColor = colors.accent)
                }
            }
        }

        if (activeVideo != null) {
            val fallbackDateTimeText = remember(activeVideo.displayDateTime, activeVideo.time) {
                activeVideo.displayDateTime.ifEmpty {
                    formatPlaybackDateTime(activeVideo.time)
                }
            }
            val pillShape = remember(spacing.radiusSmall) { RoundedCornerShape(spacing.radiusSmall) }
            val overlayPillBg = colors.mediaBg.copy(alpha = 0.42f)
            val overlayPillBorder = colors.onMedia.copy(alpha = 0.12f)
            val pillHeight = spacing.iconButtonSmall
            val actionIconSize = spacing.iconSmall

            AnimatedVisibility(
                visible = isPlaybackVideoReady && !isPlaybackError && isControllerVisible,
                enter = fadeIn(animationSpec = tween(200)),
                exit = fadeOut(animationSpec = tween(200)),
                modifier = Modifier.fillMaxSize()
            ) {
                val liveMs = liveCursorMsProvider()
                val activeDateTimeText = if (liveMs > 0L) {
                    formatTimelineClock(liveMs)
                } else {
                    fallbackDateTimeText
                }
                Box(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(spacing.space8)
                            .height(pillHeight)
                            .clip(pillShape)
                            .background(overlayPillBg)
                            .border(spacing.borderMedium, overlayPillBorder, pillShape)
                            .padding(horizontal = spacing.space8),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.space6)
                    ) {
                        Icon(
                            imageVector = LucideIcons.Clock,
                            contentDescription = null,
                            tint = colors.onMedia,
                            modifier = Modifier.size(actionIconSize)
                        )
                        Text(
                            text = activeDateTimeText,
                            color = colors.onMedia,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        if (isPlaybackRecording && playbackRecordingStartMs > 0L) {
            PlaybackRecViewportBadge(
                recordingStartMs = playbackRecordingStartMs,
                liveRecordingEndMsProvider = liveRecordingEndMsProvider,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(spacing.space8)
            )
        }
    }
}

@Composable
private fun PlaybackRecViewportBadge(
    recordingStartMs: Long,
    liveRecordingEndMsProvider: () -> Long,
    modifier: Modifier = Modifier
) {
    val spacing = MaterialTheme.spacing
    val badgeShape = remember(spacing.radiusSmall) { RoundedCornerShape(spacing.radiusSmall) }
    val pulseTransition = rememberInfiniteTransition(label = "playbackRecPulse")
    val dotAlphaState = pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.3f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 650),
            repeatMode = RepeatMode.Reverse
        ),
        label = "playbackRecDotAlpha"
    )
    val recEndSec by remember(recordingStartMs) {
        derivedStateOf {
            liveRecordingEndMsProvider().coerceAtLeast(recordingStartMs) / 1000L
        }
    }
    val recEndMs = recEndSec * 1000L
    val startClock = remember(recordingStartMs) { formatTimelineClock(recordingStartMs) }
    val endClock = formatTimelineClock(recEndMs)
    val durText = PlaybackVideoClipper.formatRecordingDuration((recEndMs - recordingStartMs).coerceAtLeast(0L))

    Row(
        modifier = modifier
            .clip(badgeShape)
            .background(Color.Black.copy(alpha = 0.64f))
            .border(1.dp, ErrorRed.copy(alpha = 0.55f), badgeShape)
            .padding(horizontal = spacing.space8, vertical = spacing.space4),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.space6)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .graphicsLayer { alpha = dotAlphaState.value }
                .clip(CircleShape)
                .background(ErrorRed)
        )
        Text(
            text = "REC",
            style = MaterialTheme.typography.micro,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            maxLines = 1
        )
        Text(
            text = "$startClock → $endClock",
            style = MaterialTheme.typography.micro.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.Medium,
            color = Color.White.copy(alpha = 0.88f),
            maxLines = 1
        )
        Text(
            text = durText,
            style = MaterialTheme.typography.micro.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.Bold,
            color = Color.White,
            maxLines = 1
        )
    }
}

@Composable
private fun CameraLiveTabInfoContent(
    uiState: MonitorUiState,
    selectedCamera: SelectedCamera,
    isTabVisible: Boolean,
    canAccessPlayback: Boolean,
    canAccessEvents: Boolean,
    bottomClearance: androidx.compose.ui.unit.Dp,
    onSwitchChannel: (Int) -> Unit,
    onReloadClick: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onOpenPlaybackTab: () -> Unit,
    onOpenEventsTab: () -> Unit,
    onEventClick: (EventData) -> Unit,
    scrollState: ScrollState = rememberScrollState(),
    modifier: Modifier = Modifier
) {
    val isEn = rememberIsEnglish()
    val colors = MaterialTheme.appColors
    val spacing = MaterialTheme.spacing
    val haptic = LocalHapticFeedback.current
    val camera = selectedCamera.camera
    val isOffline = camera.id in uiState.offlineCameraIds
    val isRecording = remember(camera) {
        val mainSched = camera.recordSchedule?.repeat?.any { day -> day.any { it.to > it.from } } == true
        val subSched = camera.subRecordSchedule?.repeat?.any { day -> day.any { it.to > it.from } } == true
        camera.enableRecord || camera.enableSubRecord || mainSched || subSched || camera.extra?.recording == true
    }
    val hasSubStream = camera.sub.isNotBlank()
    val isHdStream = selectedCamera.channel == 0
    val cardShape = remember(spacing.radiusCompact) { RoundedCornerShape(spacing.radiusCompact) }
    val pillShape = remember(spacing.radiusSmall) { RoundedCornerShape(spacing.radiusSmall) }
    val recentCameraEvents = remember(uiState.cameraEvents) { uiState.cameraEvents.take(3) }

    Column(
        modifier = modifier
            .verticalScroll(scrollState)
            .padding(top = spacing.space12, bottom = bottomClearance),
        verticalArrangement = Arrangement.spacedBy(spacing.space18)
    ) {
        // 1. Thẻ trạng thái camera & thanh thao tác nhanh (lấp đầy hợp lý khoảng trống bên dưới luồng trực tiếp)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.space10)
                .clip(cardShape)
                .background(colors.surface)
                .padding(spacing.space14),
            verticalArrangement = Arrangement.spacedBy(spacing.space12)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.space8),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val statusColor = if (isOffline) colors.error else colors.success
                Row(
                    modifier = Modifier
                        .clip(pillShape)
                        .background(statusColor)
                        .padding(horizontal = spacing.space10, vertical = spacing.space5),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.space6)
                ) {
                    Box(
                        modifier = Modifier
                            .size(spacing.statusDot)
                            .clip(CircleShape)
                            .background(colors.onAccent)
                    )
                    Text(
                        text = if (isOffline) {
                            if (isEn) "Offline" else "Mất kết nối"
                        } else {
                            if (isEn) "Online" else "Trực tuyến"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onAccent,
                        maxLines = 1
                    )
                }

                val recBg = if (isRecording) colors.orange else colors.controlBg
                val recFg = if (isRecording) colors.onAccent else colors.textMuted
                Row(
                    modifier = Modifier
                        .clip(pillShape)
                        .background(recBg)
                        .padding(horizontal = spacing.space10, vertical = spacing.space5),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.space5)
                ) {
                    Icon(
                        imageVector = LucideIcons.Disc,
                        contentDescription = null,
                        tint = recFg,
                        modifier = Modifier.size(spacing.iconXSmall)
                    )
                    Text(
                        text = if (isRecording) {
                            if (isEn) "Recording" else "Đang ghi hình"
                        } else {
                            if (isEn) "No recording" else "Không ghi hình"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isRecording) FontWeight.SemiBold else FontWeight.Medium,
                        color = recFg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.weight(1f))

                val qualityBadgeShape = remember(spacing.radiusTiny) { RoundedCornerShape(spacing.radiusTiny) }
                val qualityBadgeBgState = animateColorAsState(
                    targetValue = if (isHdStream) {
                        colors.accent.copy(alpha = if (colors.isDark) 0.22f else 0.11f)
                    } else {
                        colors.controlBg
                    },
                    animationSpec = tween(durationMillis = 180),
                    label = "liveQualityBadgeBg"
                )
                Box(
                    modifier = Modifier
                        .clip(qualityBadgeShape)
                        .drawBehind { drawRect(qualityBadgeBgState.value) }
                        .padding(horizontal = spacing.space8, vertical = spacing.space4),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isHdStream) "HD" else "SD",
                        style = MaterialTheme.typography.caption,
                        fontWeight = FontWeight.Bold,
                        color = if (isHdStream) colors.activeContent else colors.textSubtle
                    )
                }
            }

            HorizontalDivider(
                thickness = spacing.borderThin,
                color = colors.divider
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.space8)
            ) {
                if (hasSubStream) {
                    CameraLiveQuickActionTile(
                        icon = LucideIcons.Layers,
                        label = if (isHdStream) {
                            if (isEn) "Quality: HD" else "Luồng HD"
                        } else {
                            if (isEn) "Quality: SD" else "Luồng SD"
                        },
                        isSelected = isHdStream,
                        onClick = {
                            try {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            } catch (_: Exception) {
                            }
                            onSwitchChannel(if (isHdStream) 1 else 0)
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
                CameraLiveQuickActionTile(
                    icon = LucideIcons.RefreshCw,
                    label = if (isEn) "Reload" else "Tải lại",
                    tint = colors.iconDefault,
                    onClick = {
                        try {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        } catch (_: Exception) {
                        }
                        onReloadClick()
                    },
                    modifier = Modifier.weight(1f)
                )
                CameraLiveQuickActionTile(
                    icon = LucideIcons.Maximize,
                    label = if (isEn) "Fullscreen" else "Phóng to",
                    tint = colors.iconDefault,
                    onClick = {
                        try {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        } catch (_: Exception) {
                        }
                        onToggleFullscreen()
                    },
                    modifier = Modifier.weight(1f)
                )
                if (canAccessPlayback) {
                    CameraLiveQuickActionTile(
                        icon = LucideIcons.History,
                        label = if (isEn) "Playback" else "Xem lại",
                        tint = colors.iconDefault,
                        onClick = {
                            try {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            } catch (_: Exception) {
                            }
                            onOpenPlaybackTab()
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 2. Danh sách sự kiện gần đây của camera này (tận dụng dữ liệu đã pre-warm sẵn 0ms)
        if (canAccessEvents) {
            Column(modifier = Modifier.fillMaxWidth()) {
                MobileSectionHeader(
                    title = if (isEn) "Recent events" else "Sự kiện gần đây",
                    actionText = if (isEn) "All" else "Tất cả",
                    actionColor = colors.textMuted,
                    onActionClick = onOpenEventsTab
                )

                if (uiState.isLoadingCameraEvents && recentCameraEvents.isEmpty()) {
                    EventCardSkeletonList(
                        isListView = true,
                        count = 2,
                        animate = isTabVisible
                    )
                } else if (recentCameraEvents.isEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = spacing.space10)
                            .clip(cardShape)
                            .background(colors.surface)
                            .padding(horizontal = spacing.space14, vertical = spacing.space14),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.space12)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(spacing.avatarMedium)
                                .clip(CircleShape)
                                .background(colors.success.copy(alpha = if (colors.isDark) 0.16f else 0.11f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = LucideIcons.CheckCircle,
                                contentDescription = null,
                                tint = colors.success,
                                modifier = Modifier.size(spacing.iconRegular)
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(spacing.space2)
                        ) {
                            Text(
                                text = if (isEn) "No events detected today" else "Chưa ghi nhận sự kiện nào hôm nay",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.textTitle
                            )
                            Text(
                                text = if (isEn) {
                                    "New AI alerts for this camera will appear here"
                                } else {
                                    "Các cảnh báo AI mới của camera này sẽ hiển thị tại đây"
                                },
                                style = MaterialTheme.typography.caption,
                                color = colors.textMuted
                            )
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = spacing.space10),
                        verticalArrangement = Arrangement.spacedBy(spacing.space10)
                    ) {
                        recentCameraEvents.forEach { event ->
                            androidx.compose.runtime.key("live_cam_ev_${event.uniqueKey()}") {
                                MobileEventCard(
                                    event = event,
                                    cameraName = camera.name,
                                    isListView = true,
                                    enableSharedElement = false,
                                    onClick = { onEventClick(event) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CameraLiveQuickActionTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color = MaterialTheme.appColors.iconDefault,
    isSelected: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.appColors
    val spacing = MaterialTheme.spacing
    val shape = remember(spacing.radiusSmallMedium) { RoundedCornerShape(spacing.radiusSmallMedium) }

    val targetBg = if (isSelected) {
        colors.accent.copy(alpha = if (colors.isDark) 0.22f else 0.11f)
    } else {
        colors.controlBg
    }
    val targetIconTint = if (isSelected) colors.activeContent else tint
    val targetLabelColor = if (isSelected) colors.activeContent else colors.textTitle

    val bgColor by animateColorAsState(
        targetValue = targetBg,
        animationSpec = tween(durationMillis = 180),
        label = "liveQuickActionTileBg"
    )
    val iconTint by animateColorAsState(
        targetValue = targetIconTint,
        animationSpec = tween(durationMillis = 180),
        label = "liveQuickActionTileIconTint"
    )
    val labelColor by animateColorAsState(
        targetValue = targetLabelColor,
        animationSpec = tween(durationMillis = 180),
        label = "liveQuickActionTileLabelColor"
    )

    Column(
        modifier = modifier
            .heightIn(min = spacing.space56)
            .clip(shape)
            .background(bgColor)
            .clickable(onClick = onClick)
            .padding(horizontal = spacing.space6, vertical = spacing.space8),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = iconTint,
            modifier = Modifier.size(spacing.iconSmallMedium)
        )
        Spacer(modifier = Modifier.height(spacing.space5))
        Text(
            text = label,
            style = MaterialTheme.typography.caption,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
            color = labelColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}


private fun formatPlaybackDateTime(timeStr: String): String {
    val millis = parseVideoQueryTime(timeStr) ?: return timeStr
    return Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).format(DateTimeFormatterFull)
}

@Composable
private fun LandscapeFullscreenHandler(
    activity: Activity?,
    onExit: () -> Unit
) {
    DisposableEffect(Unit) {
        val originalOrientation = activity?.requestedOrientation
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE

        val window = activity?.window
        val insetsController = window?.let {
            WindowCompat.getInsetsController(it, it.decorView)
        }

        if (insetsController != null) {
            insetsController.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            insetsController.hide(WindowInsetsCompat.Type.systemBars())
        }

        onDispose {
            activity?.requestedOrientation =
                originalOrientation ?: ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            insetsController?.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    BackHandler {
        onExit()
    }
}

private fun restoreSystemOrientationAndBars(activity: Activity?) {
    val window = activity?.window
    val insetsController = window?.let {
        WindowCompat.getInsetsController(it, it.decorView)
    }
    insetsController?.show(WindowInsetsCompat.Type.systemBars())
}

