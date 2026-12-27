package com.tenli.oneview.ui.features.event.detail

import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import android.view.OrientationEventListener
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.Coil
import coil.compose.AsyncImage
import coil.compose.AsyncImagePainter
import coil.compose.rememberAsyncImagePainter
import coil.memory.MemoryCache
import coil.request.ImageRequest
import coil.size.Precision
import com.tenli.oneview.R
import com.tenli.oneview.data.local.MonitorCacheManager
import com.tenli.oneview.data.local.UserSession
import com.tenli.oneview.model.network.EventData
import com.tenli.oneview.ui.component.AnchoredFilterDropdownMenu
import com.tenli.oneview.ui.component.AppConfirmDialog
import com.tenli.oneview.ui.component.CommonEmptyState
import com.tenli.oneview.ui.component.CustomDatePickerDialogModal
import com.tenli.oneview.ui.component.CustomRangePickerDialogModal
import com.tenli.oneview.ui.component.EventCardSkeletonList
import com.tenli.oneview.ui.component.FilterCellRow
import com.tenli.oneview.ui.component.LiveStreamPlayer
import com.tenli.oneview.ui.component.MediaStageEmptyState
import com.tenli.oneview.ui.component.MobileEventCard
import com.tenli.oneview.ui.component.MobileSectionHeader
import com.tenli.oneview.ui.component.MobileTopPopupManager
import com.tenli.oneview.ui.component.SheetCloseButton
import com.tenli.oneview.ui.component.VideoFrameImage
import com.tenli.oneview.ui.component.VideoPlayer
import com.tenli.oneview.ui.component.WaveDotsLoading
import com.tenli.oneview.ui.component.ZoomableMediaBox
import com.tenli.oneview.ui.component.rememberIsEnglish
import com.tenli.oneview.ui.features.event.buildCameraNameMap
import com.tenli.oneview.ui.features.event.cameraUuidOrNull
import com.tenli.oneview.ui.features.event.formatEventTimeOnly
import com.tenli.oneview.ui.features.event.isPlateBlacklisted
import com.tenli.oneview.ui.features.event.uniqueKey
import com.tenli.oneview.ui.theme.BrandActiveNavDark
import com.tenli.oneview.ui.theme.BrandLight
import com.tenli.oneview.ui.theme.LucideIcons
import com.tenli.oneview.ui.theme.OrangeDeep
import com.tenli.oneview.ui.theme.Slate900
import com.tenli.oneview.ui.theme.WarningAmberDeep
import com.tenli.oneview.ui.theme.WarningOrange
import com.tenli.oneview.ui.theme.appColors
import com.tenli.oneview.ui.theme.caption
import com.tenli.oneview.ui.theme.spacing
import com.tenli.oneview.ui.utils.AiTypeHelper
import com.tenli.oneview.ui.utils.MediaActionHelper
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

enum class EventMediaTab(val titleVi: String, val titleEn: String) {
    LIVE_CAMERA("Live Camera", "Live Camera"),
    EVENT_IMAGE("Ảnh sự kiện", "Event photo"),
    EVENT_VIDEO("Video sự kiện", "Event video")
}

internal val MediaTabs = EventMediaTab.entries

// ---------------------------------------------------------------------------------------------
// Ngưỡng cử chỉ: kéo xuống để đóng & vuốt ngang để đổi tab media (khớp bottom-sheet của PWA)
// ---------------------------------------------------------------------------------------------
/** Quãng đường sheet trượt xuống khi đóng */
private val DismissTravelDistance = 950.dp
private val HorizontalLockSlop = 16.dp
private val PreConsumeVerticalSlop = 5.dp
private val VerticalLockSlop = 14.dp
/** Vùng thanh điều khiển (seekbar) dưới đáy video – không bắt cử chỉ vuốt */
private val VideoControllerZoneHeight = 50.dp
private const val SHEET_DRAG_RESISTANCE = 0.9f
private const val SHEET_DRAGGED_THRESHOLD_PX = 2f
private const val TAB_SWIPE_DISTANCE_DP = 42f
private const val TAB_FLICK_DISTANCE_DP = 26f
private const val TAB_FLICK_MAX_MS = 300L
private const val TAB_SWIPE_COOLDOWN_MS = 250L
private const val DISMISS_DISTANCE_DP = 85f
private const val DISMISS_FLICK_DISTANCE_DP = 42f
private const val DISMISS_FLICK_VELOCITY_DP_PER_MS = 0.45f
private const val DISMISS_FLICK_MAX_MS = 400L

private const val DISMISS_SCRIM_MAX_ALPHA = 0.45f
private val DismissScrimColor = Color.Black

// ---------------------------------------------------------------------------------------------
// Animation specs (khởi tạo 1 lần)
// ---------------------------------------------------------------------------------------------
internal val StandardEasing = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)
internal val SlideEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
internal val PopupInEasing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)

// ---------------------------------------------------------------------------------------------
// Màu & kích thước đặc thù
// ---------------------------------------------------------------------------------------------
/** Màu bounding box trên ảnh sự kiện (khớp palette của PWA) */
internal val BoundingBoxPalette = listOf(
    Color(0xFFFF4D4F),
    Color(0xFF38DD0F),
    Color(0xFF1890FF),
    Color(0xFFFAAD14),
    Color(0xFF13C2C2),
    Color(0xFFEB2F96)
)
internal val BoundingBoxStroke = Stroke(width = 4f)

internal val LocationMaxWidth = 230.dp
internal val CropPopupMaxWidth = 280.dp
internal val CropPopupMaxHeight = 180.dp
internal val CropPopupFallbackSize = 156.dp
internal val RelatedPlateCardWidth = 148.dp
internal val PlatesLoadingHeight = 110.dp

internal val PlateLetterSpacing = 0.8.sp

/**
 * Tọa độ các vùng trên màn hình – chỉ đọc trong bộ xử lý cử chỉ nên dùng biến thường
 * (không phải snapshot state) để cập nhật liên tục khi cuộn mà không gây recomposition.
 */
internal class GestureBounds {
    var rootTopY = 0f
    var pinnedTopBottomY = 0f
    var dataBoardCoords: LayoutCoordinates? = null
    var lastTabSwipeTimeMs = 0L
    var inlineMediaSlotRect: Rect? = null
    var lastRootWidthPx = 0
    var lastRootHeightPx = 0
    var lastFittedLandWidthPx = 0
    var lastFittedLandHeightPx = 0
    var sheetRootCoords: LayoutCoordinates? = null
    var periodRowCoords: LayoutCoordinates? = null
}

@Composable
fun EventDetailScreen(
    eventId: Int,
    onBack: () -> Unit,
    isClosing: Boolean = false,
    onSwipeDismissed: () -> Unit = onBack,
    viewModel: EventDetailViewModel = viewModel(
        key = "event_detail_$eventId",
        factory = EventDetailViewModel.provideFactory(
            eventId = eventId,
            fallbackApplication = LocalContext.current.applicationContext as android.app.Application
        )
    )
) {
    var isDismissing by remember(eventId) { mutableStateOf(false) }
    val handleBack: () -> Unit = {
        if (!isDismissing) {
            isDismissing = true
            viewModel.stopLiveStream()
            onBack()
        }
    }
    BackHandler(onBack = handleBack)

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val currentHandleBack by rememberUpdatedState(handleBack)
    LaunchedEffect(viewModel) {
        viewModel.uiEvents.collect { uiEvent ->
            when (uiEvent) {
                EventDetailUiEvent.ReportedFalse -> currentHandleBack()
            }
        }
    }
    val isEn = rememberIsEnglish()
    val colors = MaterialTheme.appColors
    val spacing = MaterialTheme.spacing
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current

    var selectedTab by remember(eventId) { mutableStateOf(EventMediaTab.EVENT_IMAGE) }

    // 1. Fullscreen cho Live Camera & Video sự kiện: Hero-Rotation 120Hz xoay ngang mượt 0° <-> ±90°
    //    trực tiếp trên khung video ngay trong cửa sổ Portrait (không xoay cửa sổ Activity, không bao giờ
    //    làm lộ hay xoay 3 tab media lúc phóng to cũng như lúc thu nhỏ, và giữ nguyên ExoPlayer 0ms reload).
    var isVideoFullscreenOpen by remember(eventId) { mutableStateOf(false) }
    var inlineMediaResetTrigger by remember(eventId) { mutableIntStateOf(0) }
    val videoFullscreenProgress = remember(eventId) { Animatable(0f) }
    val isVideoOverlayActive by remember(videoFullscreenProgress) {
        derivedStateOf { isVideoFullscreenOpen || videoFullscreenProgress.value > 0.001f }
    }

    // 2. Fullscreen cho Ảnh sự kiện: Hero-Rotation 120Hz xoay ngang mượt 0° <-> ±90° ngay trong cửa sổ Portrait
    //    (không bao giờ hiển thị dọc trước rồi mới giật ngang, và khi thu nhỏ xoay thẳng ảnh về đúng khung cũ)
    var isImageFullscreenOpen by remember(eventId) { mutableStateOf(false) }
    var imageInlineOriginRect by remember(eventId) { mutableStateOf<Rect?>(null) }
    var inlineImageResetTrigger by remember(eventId) { mutableIntStateOf(0) }
    var overlayImageResetTrigger by remember(eventId) { mutableIntStateOf(0) }
    val imageFullscreenProgress = remember(eventId) { Animatable(0f) }
    val isImageOverlayActive by remember(imageFullscreenProgress) {
        derivedStateOf { isImageFullscreenOpen || imageFullscreenProgress.value > 0.001f }
    }

    var isMediaZoomed by remember(eventId) { mutableStateOf(false) }
    var expandedCropUrl by remember(eventId) { mutableStateOf<String?>(null) }
    var showConfirmReportDialog by remember(eventId) { mutableStateOf(false) }
    var showRelatedEventsSheet by remember(eventId) { mutableStateOf(false) }
    var showPeriodMenu by remember(eventId) { mutableStateOf(false) }
    var periodAnchorRect by remember(eventId) { mutableStateOf<Rect?>(null) }
    var showCustomDateModal by remember(eventId) { mutableStateOf(false) }
    var showCustomRangeModal by remember(eventId) { mutableStateOf(false) }

    val currentIsMediaFullscreen by rememberUpdatedState(isVideoOverlayActive || isImageOverlayActive)
    val currentIsMediaZoomed by rememberUpdatedState(isMediaZoomed)
    val currentIsRelatedSheetOpen by rememberUpdatedState(showRelatedEventsSheet)
    val currentIsPeriodMenuOpen by rememberUpdatedState(showPeriodMenu)
    val currentOnSwipeDismissed by rememberUpdatedState(onSwipeDismissed)

    LaunchedEffect(selectedTab, uiState.event?.id) {
        isMediaZoomed = false
    }

    LaunchedEffect(isVideoFullscreenOpen) {
        val activity = context.findActivity()
        val insetsController = activity?.window?.let { win ->
            WindowCompat.getInsetsController(win, win.decorView)
        }
        if (isVideoFullscreenOpen) {
            if (insetsController != null) {
                insetsController.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                insetsController.hide(WindowInsetsCompat.Type.systemBars())
            }
            videoFullscreenProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = 300,
                    easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
                )
            )
        } else {
            if (!isImageFullscreenOpen) {
                insetsController?.show(WindowInsetsCompat.Type.systemBars())
            }
            if (videoFullscreenProgress.value > 0f) {
                videoFullscreenProgress.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(
                        durationMillis = 280,
                        easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
                    )
                )
            }
        }
    }

    LaunchedEffect(isImageFullscreenOpen) {
        val activity = context.findActivity()
        val insetsController = activity?.window?.let { win ->
            WindowCompat.getInsetsController(win, win.decorView)
        }
        if (isImageFullscreenOpen) {
            if (insetsController != null) {
                insetsController.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                insetsController.hide(WindowInsetsCompat.Type.systemBars())
            }
            imageFullscreenProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = 300,
                    easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
                )
            )
        } else {
            if (!isVideoFullscreenOpen) {
                insetsController?.show(WindowInsetsCompat.Type.systemBars())
            }
            if (imageFullscreenProgress.value > 0f) {
                imageFullscreenProgress.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(
                        durationMillis = 280,
                        easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
                    )
                )
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            val activity = context.findActivity() ?: return@onDispose
            val controller = WindowCompat.getInsetsController(activity.window, activity.window.decorView)
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    val listState = rememberLazyListState()

    // Drag-to-dismiss vertical offset (matching PWA bottom-sheet swipe down to dismiss)
    val sheetOffsetY = remember(eventId) { Animatable(0f) }
    var activeDragOffsetY by remember(eventId) { mutableFloatStateOf(0f) }
    var isDraggingSheet by remember(eventId) { mutableStateOf(false) }
    val settleJobHolder = remember(eventId) { arrayOfNulls<Job>(1) }
    val screenHeightPx = remember(density) { with(density) { DismissTravelDistance.toPx() } }
    val horizontalLockSlopPx = remember(density) { with(density) { HorizontalLockSlop.toPx() } }
    val preConsumeVerticalSlopPx = remember(density) { with(density) { PreConsumeVerticalSlop.toPx() } }
    val verticalLockSlopPx = remember(density) { with(density) { VerticalLockSlop.toPx() } }
    val videoControllerZoneHeightPx = remember(density) { with(density) { VideoControllerZoneHeight.toPx() } }
    val bounds = remember(eventId) { GestureBounds() }

    fun captureInlineMediaViewportRect(): Rect? = bounds.inlineMediaSlotRect

    fun openVideoFullscreen() {
        inlineMediaResetTrigger++
        isVideoFullscreenOpen = true
    }

    fun closeVideoFullscreen() {
        inlineMediaResetTrigger++
        isVideoFullscreenOpen = false
    }

    fun openImageFullscreen() {
        captureInlineMediaViewportRect()?.let { imageInlineOriginRect = it }
        inlineImageResetTrigger++
        isImageFullscreenOpen = true
    }

    fun closeImageFullscreen() {
        captureInlineMediaViewportRect()?.let { imageInlineOriginRect = it }
        overlayImageResetTrigger++
        isImageFullscreenOpen = false
    }

    fun openRelatedEventsSheet() {
        showRelatedEventsSheet = true
        viewModel.ensureRelatedEventsLoaded()
    }

    fun closeRelatedEventsSheet() {
        showPeriodMenu = false
        showRelatedEventsSheet = false
    }

    BackHandler(enabled = showRelatedEventsSheet) {
        closeRelatedEventsSheet()
    }

    BackHandler(enabled = showPeriodMenu) {
        showPeriodMenu = false
    }

    BackHandler(enabled = isVideoFullscreenOpen) {
        closeVideoFullscreen()
    }

    BackHandler(enabled = isImageFullscreenOpen) {
        closeImageFullscreen()
    }

    fun triggerSmoothDismiss(startOffsetY: Float? = null) {
        if (isDismissing) return
        isDismissing = true
        showPeriodMenu = false
        showRelatedEventsSheet = false
        isImageFullscreenOpen = false
        isVideoFullscreenOpen = false
        viewModel.stopLiveStream()
        settleJobHolder[0]?.cancel()
        settleJobHolder[0] = scope.launch {
            if (startOffsetY != null) {
                sheetOffsetY.snapTo(startOffsetY)
                isDraggingSheet = false
                activeDragOffsetY = 0f
            }
            sheetOffsetY.animateTo(
                targetValue = screenHeightPx,
                animationSpec = tween(durationMillis = 300, easing = StandardEasing)
            )
            currentOnSwipeDismissed()
        }
    }

    // Chỉ đổi shape khi sheet bắt đầu/kết thúc bị kéo – không recompose theo từng pixel kéo
    val isSheetDragged by remember(eventId, sheetOffsetY) {
        derivedStateOf {
            val offset = if (isDraggingSheet) activeDragOffsetY else sheetOffsetY.value
            offset > SHEET_DRAGGED_THRESHOLD_PX
        }
    }
    val draggedSheetShape = remember(spacing.radiusLarge) {
        RoundedCornerShape(topStart = spacing.radiusLarge, topEnd = spacing.radiusLarge)
    }
    val sheetShape = if (isSheetDragged) draggedSheetShape else RectangleShape

    /** Chuyển sang xem 1 sự kiện khác: về tab ảnh & đóng popup ảnh minh chứng */
    fun resetMediaState() {
        selectedTab = EventMediaTab.EVENT_IMAGE
        isMediaZoomed = false
        isImageFullscreenOpen = false
        isVideoFullscreenOpen = false
        expandedCropUrl = null
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawBehind {
                // Đọc offset trong pha draw → kéo sheet chỉ vẽ lại lớp scrim, không recompose
                val effectiveOffsetY = if (isDraggingSheet) activeDragOffsetY else sheetOffsetY.value
                val dragProgress = (effectiveOffsetY / screenHeightPx).coerceIn(0f, 1f)
                drawRect(DismissScrimColor, alpha = DISMISS_SCRIM_MAX_ALPHA * (1f - dragProgress))
            }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val effectiveOffsetY = if (isDraggingSheet) activeDragOffsetY else sheetOffsetY.value
                    translationY = if (isVideoOverlayActive || isImageOverlayActive) 0f else effectiveOffsetY
                }
                .clip(if (isVideoOverlayActive || isImageOverlayActive) RectangleShape else sheetShape)
                .background(colors.pageBg),
            contentAlignment = Alignment.TopCenter
        ) {
            val event = uiState.event
            if (uiState.isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    WaveDotsLoading()
                }
            } else if (uiState.error != null || event == null) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CommonEmptyState(text = uiState.error ?: if (isEn) "Event not found" else "Không tìm thấy sự kiện")
                    // Close button even on error state
                    SheetCloseButton(
                        onClick = handleBack,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .statusBarsPadding()
                            .padding(top = spacing.space12, end = spacing.space14)
                    )
                }
            } else {
                val camera = uiState.camera
                val cameraMap = remember(uiState.cameraNameMap, uiState.cameraList) {
                    uiState.cameraNameMap.ifEmpty { buildCameraNameMap(uiState.cameraList) }
                }
                val periodDisplayLabel = remember(
                    uiState.selectedJourneyPeriod,
                    uiState.customDateStartMs,
                    uiState.customRangeFromMs,
                    uiState.customRangeToMs,
                    isEn
                ) {
                    uiState.selectedJourneyPeriod.formatDisplayLabel(
                        isEn = isEn,
                        customDateStartMs = uiState.customDateStartMs,
                        customRangeFromMs = uiState.customRangeFromMs,
                        customRangeToMs = uiState.customRangeToMs
                    )
                }
                val aiService = remember(uiState.aiServices, event.serviceId) {
                    uiState.aiServices.find { it.id == event.serviceId }
                }
                val display = remember(event, camera, aiService, uiState.profileList, uiState.profileGroupList, isEn) {
                    buildEventDetailDisplay(
                        event = event,
                        camera = camera,
                        aiService = aiService,
                        profiles = uiState.profileList,
                        groups = uiState.profileGroupList,
                        isEn = isEn
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .onGloballyPositioned { coords ->
                            bounds.rootTopY = coords.positionInRoot().y
                            bounds.sheetRootCoords = coords
                        }
                        .pointerInput(eventId) {
                            awaitEachGesture {
                                val down = awaitFirstDown(
                                    requireUnconsumed = false,
                                    pass = PointerEventPass.Initial
                                )
                                if (currentIsMediaFullscreen || currentIsPeriodMenuOpen) {
                                    return@awaitEachGesture
                                }

                                val startX = down.position.x
                                val startY = down.position.y
                                val downRootY = bounds.rootTopY + startY
                                val startTimeMs = SystemClock.uptimeMillis()
                                val pinnedBottomY = bounds.pinnedTopBottomY
                                val dataBoardBottomY = bounds.dataBoardCoords
                                    ?.takeIf { it.isAttached }
                                    ?.let { it.positionInRoot().y + it.size.height }
                                    ?: 0f

                                val isInsidePinnedTop =
                                    pinnedBottomY > 0f && downRootY <= pinnedBottomY
                                // Khi bottom sheet Sự kiện liên quan đang mở đè lên vùng dưới khung media,
                                // nhường hoàn toàn cử chỉ chạm/cuộn bên trong sheet cho sheet xử lý.
                                if (currentIsRelatedSheetOpen && !isInsidePinnedTop) {
                                    return@awaitEachGesture
                                }
                                val hasVideoSeekbar =
                                    selectedTab == EventMediaTab.EVENT_VIDEO
                                val isInsideVideoSeekbarZone =
                                    hasVideoSeekbar &&
                                        pinnedBottomY > 0f &&
                                        downRootY in (pinnedBottomY - videoControllerZoneHeightPx)..pinnedBottomY
                                val isDataBoardVisible =
                                    listState.layoutInfo.visibleItemsInfo.any {
                                        it.key == KEY_MEDIA_TABS || it.key == KEY_DATA_BOARD || it.key == KEY_INFO_HEADER
                                    }
                                val isInsideDataBoard =
                                    isDataBoardVisible &&
                                        pinnedBottomY > 0f &&
                                        dataBoardBottomY > pinnedBottomY &&
                                        downRootY > pinnedBottomY &&
                                        downRootY <= dataBoardBottomY

                                val isBlockedByMediaZoom = currentIsMediaZoomed && isInsidePinnedTop

                                // Horizontal swipe to switch media tabs: works across the screen except the video player seekbar or zoomed media
                                var canSwipeTab = !isInsideVideoSeekbarZone && !isBlockedByMediaZoom

                                // Vertical swipe-down to dismiss:
                                // - Allowed on Pinned Top Section (Header + Tabs + 16:9 Media area) unless zoomed in
                                // - Allowed on THÔNG TIN SỰ KIỆN section or anywhere when the list is at top
                                val isListAtTop =
                                    listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0
                                var canSwipeDismiss =
                                    !isInsideVideoSeekbarZone &&
                                        !isBlockedByMediaZoom &&
                                        (isInsidePinnedTop || isInsideDataBoard || isListAtTop)

                                var lockedMode = 0 // 0 = NONE, 1 = HORIZONTAL_TAB, 2 = VERTICAL_DISMISS
                                var lastDx = 0f
                                var lastDy = 0f
                                val pointerId = down.id

                                while (true) {
                                    val ptrEvent = awaitPointerEvent(PointerEventPass.Initial)
                                    // Ngay khi người dùng chạm ngón thứ 2 (Pinch-to-Zoom), hủy ngay cử chỉ 1 ngón
                                    if (ptrEvent.changes.count { it.pressed } > 1 || currentIsMediaFullscreen) {
                                        val wasDragging = isDraggingSheet
                                        val finalDrag = activeDragOffsetY
                                        lockedMode = 0
                                        if (wasDragging && finalDrag > 0f) {
                                            settleJobHolder[0]?.cancel()
                                            settleJobHolder[0] = scope.launch {
                                                sheetOffsetY.snapTo(finalDrag)
                                                isDraggingSheet = false
                                                activeDragOffsetY = 0f
                                                sheetOffsetY.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow))
                                            }
                                        } else {
                                            isDraggingSheet = false
                                            activeDragOffsetY = 0f
                                            if (sheetOffsetY.value > 0f) {
                                                settleJobHolder[0]?.cancel()
                                                settleJobHolder[0] = scope.launch {
                                                    sheetOffsetY.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow))
                                                }
                                            }
                                        }
                                        break
                                    }
                                    val change = ptrEvent.changes.firstOrNull { it.id == pointerId }
                                        ?: ptrEvent.changes.firstOrNull()
                                        ?: break
                                    if (!change.pressed) {
                                        break
                                    }

                                    val dx = change.position.x - startX
                                    val dy = change.position.y - startY
                                    val absX = abs(dx)
                                    val absY = abs(dy)
                                    lastDx = dx
                                    lastDy = dy

                                    // If user drags finger upward (scrolling down the page), disable swipe-to-dismiss
                                    // so LazyColumn can scroll down to LỊCH SỬ XUẤT HIỆN normally
                                    if (lockedMode == 0 && dy < -preConsumeVerticalSlopPx) {
                                        canSwipeDismiss = false
                                    }

                                    if (lockedMode == 0) {
                                        if (canSwipeTab && absX > horizontalLockSlopPx && absX > absY * 1.3f) {
                                            lockedMode = 1 // HORIZONTAL_TAB
                                            canSwipeDismiss = false
                                            change.consume()
                                        } else if (canSwipeDismiss && dy > verticalLockSlopPx && dy > absX * 1.35f) {
                                            lockedMode = 2 // VERTICAL_DISMISS
                                            canSwipeTab = false
                                            change.consume()
                                            settleJobHolder[0]?.cancel()
                                            val dragOffset = ((dy - verticalLockSlopPx) * SHEET_DRAG_RESISTANCE).coerceAtLeast(0f)
                                            isDraggingSheet = true
                                            activeDragOffsetY = dragOffset
                                        } else if (canSwipeDismiss && dy > preConsumeVerticalSlopPx && dy > absX * 1.25f) {
                                            // Pre-consume downward drag in Initial pass before LazyColumn's 8dp touchSlop
                                            // on Main pass can intercept the gesture inside THÔNG TIN SỰ KIỆN
                                            change.consume()
                                        }
                                    } else if (lockedMode == 1) {
                                        change.consume()
                                    } else if (lockedMode == 2) {
                                        change.consume()
                                        val dragOffset = ((dy - verticalLockSlopPx) * SHEET_DRAG_RESISTANCE).coerceAtLeast(0f)
                                        activeDragOffsetY = dragOffset
                                    }
                                }

                                val elapsedMs = (SystemClock.uptimeMillis() - startTimeMs).coerceAtLeast(1L)

                                if (lockedMode == 1) {
                                    val absXDp = abs(lastDx).toDp().value
                                    val isThresholdMet = absXDp >= TAB_SWIPE_DISTANCE_DP ||
                                        (absXDp >= TAB_FLICK_DISTANCE_DP && elapsedMs < TAB_FLICK_MAX_MS)
                                    val now = SystemClock.uptimeMillis()
                                    if (isThresholdMet && (now - bounds.lastTabSwipeTimeMs >= TAB_SWIPE_COOLDOWN_MS)) {
                                        bounds.lastTabSwipeTimeMs = now
                                        val curIdx = MediaTabs.indexOf(selectedTab)
                                        val nextIdx = when {
                                            lastDx < 0f && curIdx < MediaTabs.lastIndex -> curIdx + 1
                                            lastDx > 0f && curIdx > 0 -> curIdx - 1
                                            else -> -1
                                        }
                                        if (nextIdx >= 0) {
                                            runCatching { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
                                            selectedTab = MediaTabs[nextIdx]
                                        }
                                    }
                                } else if (lockedMode == 2) {
                                    val finalDrag = activeDragOffsetY
                                    val pulledDp = finalDrag.toDp().value
                                    val totalDyDp = lastDy.toDp().value
                                    val velocityDpPerMs = totalDyDp / elapsedMs.toFloat()
                                    val shouldDismiss = pulledDp >= DISMISS_DISTANCE_DP ||
                                        (pulledDp >= DISMISS_FLICK_DISTANCE_DP &&
                                            velocityDpPerMs >= DISMISS_FLICK_VELOCITY_DP_PER_MS &&
                                            elapsedMs < DISMISS_FLICK_MAX_MS)
                                    if (shouldDismiss) {
                                        triggerSmoothDismiss(startOffsetY = finalDrag)
                                    } else {
                                        settleJobHolder[0]?.cancel()
                                        settleJobHolder[0] = scope.launch {
                                            sheetOffsetY.snapTo(finalDrag)
                                            isDraggingSheet = false
                                            activeDragOffsetY = 0f
                                            sheetOffsetY.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow))
                                        }
                                    }
                                } else if (isDraggingSheet || sheetOffsetY.value > 0f) {
                                    val wasDragging = isDraggingSheet
                                    val finalDrag = activeDragOffsetY
                                    settleJobHolder[0]?.cancel()
                                    settleJobHolder[0] = scope.launch {
                                        if (wasDragging) {
                                            sheetOffsetY.snapTo(finalDrag)
                                            isDraggingSheet = false
                                            activeDragOffsetY = 0f
                                        }
                                        sheetOffsetY.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow))
                                    }
                                }
                            }
                        }
                ) {
                    val liveStatusBarTopPx = WindowInsets.statusBars.getTop(density)
                    val lockedStatusBarTopPxHolder = remember { intArrayOf(liveStatusBarTopPx) }
                    if (!isVideoOverlayActive && !isImageOverlayActive && liveStatusBarTopPx > 0) {
                        lockedStatusBarTopPxHolder[0] = liveStatusBarTopPx
                    }
                    val effectiveStatusBarTopDp = with(density) {
                        (if (isVideoOverlayActive || isImageOverlayActive) lockedStatusBarTopPxHolder[0] else liveStatusBarTopPx)
                            .coerceAtLeast(0)
                            .toDp()
                    }

                    EventDetailBodyLayout(
                        isVideoOverlayActive = isVideoOverlayActive,
                        isVideoFullscreenOpen = isVideoFullscreenOpen,
                        videoProgressProvider = { videoFullscreenProgress.value },
                        bounds = bounds,
                        pinnedHeader = {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(colors.pageBg)
                                    .padding(top = effectiveStatusBarTopDp)
                            ) {
                                // Header: Centered AI Task Title + Top-right Circular X Button (.dashboard-header)
                                DetailHeader(
                                    title = display.aiTaskTitle,
                                    onClose = handleBack
                                )
                            }
                        },
                        bottomContent = {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(colors.pageBg)
                            ) {
                                // =========================================================================
                                // 2. SCROLLABLE BOTTOM CONTAINER (.event-info-scroll-container in PWA)
                                // =========================================================================
                                LazyColumn(
                                    state = listState,
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(
                                        top = spacing.space12,
                                        bottom = spacing.space32 + spacing.space4
                                    )
                                ) {
                                    // Cụm 3 nút chọn chế độ xem (Live Camera / Ảnh sự kiện / Video sự kiện) ngay dưới khung 16:9
                                    // đồng bộ phong cách cụm nút thao tác nhanh trên màn hình Trực tiếp
                                    item(key = KEY_MEDIA_TABS) {
                                        EventMediaTabCard(
                                            selectedTab = selectedTab,
                                            isEn = isEn,
                                            onSelect = { tab ->
                                                if (selectedTab != tab) {
                                                    runCatching { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
                                                    selectedTab = tab
                                                }
                                            }
                                        )
                                    }

                                    // Section Title: Thông tin sự kiện + Icon mở bottom sheet Sự kiện liên quan bên phải
                                    item(key = KEY_INFO_HEADER, contentType = CONTENT_TYPE_SECTION_HEADER) {
                                        MobileSectionHeader(
                                            title = stringResource(id = R.string.detail_header_info),
                                            modifier = Modifier.padding(top = spacing.space18),
                                            trailingContent = {
                                                RelatedEventsHeaderButton(
                                                    isEn = isEn,
                                                    onClick = ::openRelatedEventsSheet
                                                )
                                            }
                                        )
                                    }

                                    // Card: .event-data-board
                                    item(key = KEY_DATA_BOARD) {
                                        SectionCard(
                                            modifier = Modifier.onPlaced { coords ->
                                                bounds.dataBoardCoords = coords
                                            }
                                        ) {
                                            EventInfoBoard(
                                                display = display,
                                                isEn = isEn,
                                                isDownloading = uiState.isDownloadingMedia,
                                                isSharing = uiState.isSharingMedia,
                                                isRelatedPlatesOpen = uiState.showRelatedPlates,
                                                expandedCropUrl = expandedCropUrl,
                                                onCropClick = { url -> expandedCropUrl = if (expandedCropUrl == url) null else url },
                                                onCropDismiss = { expandedCropUrl = null },
                                                onDownload = { viewModel.downloadEventMedia(event.id, selectedTab, display, isEn) },
                                                onShare = { viewModel.shareEventMedia(event.id, display, isEn) },
                                                onToggleRelatedPlates = viewModel::toggleRelatedLicensePlates,
                                                onReport = { showConfirmReportDialog = true }
                                            )
                                        }
                                    }

                                    // =====================================================================
                                    // Optional Section: BIỂN SỐ LIÊN QUAN (.related-plates-section in PWA)
                                    // =====================================================================
                                    if (uiState.showRelatedPlates) {
                                        item(key = KEY_RELATED_PLATES) {
                                            RelatedPlatesSection(
                                                plates = uiState.licensePlateEvents,
                                                isLoading = uiState.relatedPlatesLoading,
                                                activeEventId = event.id,
                                                isEn = isEn,
                                                onClose = viewModel::closeRelatedLicensePlates,
                                                onSelect = { plateEv ->
                                                    viewModel.selectEvent(plateEv)
                                                    resetMediaState()
                                                }
                                            )
                                        }
                                    }
                                }

                                // Bottom sheet Sự kiện liên quan đè lên toàn bộ phần nội dung ngay bên dưới khung media 16:9
                                RelatedEventsBottomSheetOverlay(
                                    visible = showRelatedEventsSheet,
                                    events = uiState.relatedEvents,
                                    activeEventId = event.id,
                                    isLoading = uiState.isJourneyLoading,
                                    cameraNameMap = cameraMap,
                                    fallbackCameraName = camera?.name,
                                    periodLabel = periodDisplayLabel,
                                    isPeriodMenuExpanded = showPeriodMenu,
                                    isEn = isEn,
                                    periodAnchorModifier = Modifier.onGloballyPositioned { coords ->
                                        bounds.periodRowCoords = coords
                                        if (showPeriodMenu) {
                                            val root = bounds.sheetRootCoords
                                            if (root != null && root.isAttached && coords.isAttached) {
                                                val rect = root.localBoundingBoxOf(coords, clipBounds = false)
                                                if (periodAnchorRect != rect) periodAnchorRect = rect
                                            }
                                        }
                                    },
                                    onTogglePeriodMenu = {
                                        val nextOpen = !showPeriodMenu
                                        if (nextOpen) {
                                            val root = bounds.sheetRootCoords
                                            val row = bounds.periodRowCoords
                                            periodAnchorRect = if (root != null && row != null && root.isAttached && row.isAttached) {
                                                root.localBoundingBoxOf(row, clipBounds = false)
                                            } else {
                                                null
                                            }
                                        }
                                        showPeriodMenu = nextOpen && periodAnchorRect != null
                                    },
                                    onSelectEvent = { relEv ->
                                        showPeriodMenu = false
                                        if (relEv.id != event.id) {
                                            viewModel.selectRelatedEvent(relEv)
                                            resetMediaState()
                                        }
                                    },
                                    onDismiss = ::closeRelatedEventsSheet
                                )
                            }
                        },
                        scrimContent = {
                            if (isVideoOverlayActive) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .drawBehind {
                                            drawRect(Color.Black, alpha = videoFullscreenProgress.value.coerceIn(0f, 1f))
                                        }
                                        .then(
                                            if (isVideoFullscreenOpen) {
                                                Modifier.clickable(
                                                    interactionSource = remember { MutableInteractionSource() },
                                                    indication = null,
                                                    onClick = {}
                                                )
                                            } else {
                                                Modifier
                                            }
                                        )
                                )
                            }
                        },
                        mediaContent = {
                            MediaViewport(
                                selectedTab = selectedTab,
                                isScreenActive = !isClosing && !isDismissing,
                                isFullscreen = isVideoFullscreenOpen,
                                isOverlayExpandingOrOpen = isVideoOverlayActive,
                                isImageHiddenForOverlay = isImageOverlayActive,
                                inlineImageResetTrigger = inlineImageResetTrigger,
                                inlineMediaResetTrigger = inlineMediaResetTrigger,
                                eventId = event.id,
                                cameraId = camera?.id ?: 0,
                                hasSubStream = camera?.sub?.isNotBlank() == true,
                                display = display,
                                liveStreamLoading = uiState.liveStreamLoading,
                                liveStreamError = uiState.liveStreamError,
                                liveStreamUrl = uiState.liveStreamUrl,
                                liveStreamChannel = uiState.liveStreamChannel,
                                liveCameraSnapshotUrl = uiState.liveCameraSnapshotUrl,
                                isEn = isEn,
                                onToggleFullscreen = {
                                    if (selectedTab == EventMediaTab.EVENT_IMAGE) {
                                        if (isImageFullscreenOpen) {
                                            closeImageFullscreen()
                                        } else {
                                            openImageFullscreen()
                                        }
                                    } else {
                                        if (isVideoFullscreenOpen) {
                                            closeVideoFullscreen()
                                        } else {
                                            openVideoFullscreen()
                                        }
                                    }
                                },
                                onZoomChanged = { zoomed -> isMediaZoomed = zoomed },
                                onLoadLiveStream = viewModel::loadLiveStream,
                                onSwitchLiveChannel = viewModel::switchLiveChannel,
                                onLiveStreamFirstFrame = viewModel::onLiveStreamFirstFrame,
                                onRetryLiveStream = viewModel::retryLiveStream,
                                onStopLiveStream = viewModel::stopLiveStream
                            )
                        }
                    )
                }

                // Menu chọn khoảng thời gian cho bottom sheet Sự kiện liên quan (neo chính xác dưới ô chọn)
                val currentAnchorRect = periodAnchorRect
                val rawRootHeightPx = bounds.sheetRootCoords?.size?.height?.toFloat() ?: 0f
                val navBarBottomPx = WindowInsets.navigationBars.getBottom(density).toFloat()
                val usableRootHeightPx = (rawRootHeightPx - navBarBottomPx).coerceAtLeast(0f)
                if (showRelatedEventsSheet && showPeriodMenu && currentAnchorRect != null && usableRootHeightPx > 0f) {
                    val periodOptions = remember(isEn) {
                        JourneyPeriod.entries.map { period -> period to period.label(isEn) }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = { showPeriodMenu = false }
                            )
                    ) {
                        AnchoredFilterDropdownMenu(
                            anchorRect = currentAnchorRect,
                            rootHeightPx = usableRootHeightPx,
                            options = periodOptions,
                            selectedKey = uiState.selectedJourneyPeriod,
                            onSelect = { period ->
                                showPeriodMenu = false
                                when (period) {
                                    JourneyPeriod.CUSTOM_DATE -> showCustomDateModal = true
                                    JourneyPeriod.CUSTOM_RANGE -> showCustomRangeModal = true
                                    else -> viewModel.setJourneyPeriod(period)
                                }
                            }
                        )
                    }
                }

                // Lớp phủ phóng to ngang mượt 120Hz cho Ảnh sự kiện (xoay trực tiếp từ khung 16:9 và thu thẳng về chỗ cũ)
                if (isImageOverlayActive && !display.imageUrl.isNullOrEmpty()) {
                    FullscreenEventImageOverlay(
                        imageUrl = display.imageUrl,
                        boxes = display.boxes,
                        isOpen = isImageFullscreenOpen,
                        progressProvider = { imageFullscreenProgress.value },
                        originRect = imageInlineOriginRect,
                        smoothResetTrigger = overlayImageResetTrigger,
                        isEn = isEn,
                        onRequestClose = ::closeImageFullscreen
                    )
                }
            }
        }
    }

    if (showCustomDateModal) {
        CustomDatePickerDialogModal(
            initialMillis = uiState.customDateStartMs,
            isEn = isEn,
            isDark = colors.isDark,
            onDismiss = { showCustomDateModal = false },
            onConfirm = { pickedMillis ->
                showCustomDateModal = false
                viewModel.setJourneyCustomDate(pickedMillis)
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
                showCustomRangeModal = false
                viewModel.setJourneyCustomRange(fromMillis, toMillis)
            }
        )
    }

    if (showConfirmReportDialog) {
        AppConfirmDialog(
            title = if (isEn) "Report event" else "Báo cáo sự kiện",
            headline = if (isEn) "Report this event as false?" else "Báo cáo sự kiện sai?",
            message = if (isEn) "Are you sure you want to report this event as false?" else "Bạn có chắc chắn muốn báo cáo sự kiện này là sai?",
            confirmText = if (isEn) "Report" else "Báo cáo",
            cancelText = stringResource(id = R.string.dialog_btn_cancel),
            onDismiss = { showConfirmReportDialog = false },
            onConfirm = {
                showConfirmReportDialog = false
                val targetId = uiState.event?.id ?: eventId
                viewModel.reportEventAsFalse(eventId = targetId)
            }
        )
    }
}

// LazyColumn keys & content types
private const val KEY_MEDIA_TABS = "section_event_media_tabs"
private const val KEY_INFO_HEADER = "section_event_info_header"
private const val KEY_DATA_BOARD = "section_event_data_board"
private const val KEY_RELATED_PLATES = "section_related_plates"
internal const val KEY_HISTORY_END = "section_history_end_msg"
private const val CONTENT_TYPE_SECTION_HEADER = "section_header"
internal const val CONTENT_TYPE_HISTORY_CARD = "history_event_card"

// =============================================================================================
// Pinned top section
// =============================================================================================

@Composable
private fun DetailHeader(
    title: String,
    onClose: () -> Unit
) {
    val spacing = MaterialTheme.spacing
    val colors = MaterialTheme.appColors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = spacing.space12, bottom = spacing.space10, start = spacing.space14, end = spacing.space14)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = colors.textStrong,
            textAlign = TextAlign.Center,
            maxLines = 1,
            modifier = Modifier
                .fillMaxWidth()
                // Chừa đều 2 bên theo kích thước nút đóng (avatarSmall) bên phải để tiêu đề luôn căn chính giữa màn hình
                .padding(horizontal = spacing.avatarSmall + spacing.space6)
                .align(Alignment.Center)
                .basicMarquee(
                    iterations = 2,
                    initialDelayMillis = 1200,
                    repeatDelayMillis = 1600,
                    velocity = 28.dp
                )
        )

        // Circular Close Button chuẩn hóa giống nút đóng trong bottom sheet
        SheetCloseButton(onClick = onClose, modifier = Modifier.align(Alignment.CenterEnd))
    }
}

/**
 * Cụm 3 nút chọn chế độ xem (Live Camera / Ảnh sự kiện / Video sự kiện) nằm ngay dưới khung 16:9,
 * đồng bộ trực quan với cụm nút thao tác nhanh (icon + nhãn trong ô bo góc) của màn hình Trực tiếp.
 */
@Composable
private fun EventMediaTabCard(
    selectedTab: EventMediaTab,
    isEn: Boolean,
    onSelect: (EventMediaTab) -> Unit
) {
    val spacing = MaterialTheme.spacing
    val colors = MaterialTheme.appColors
    val cardShape = remember(spacing.radiusMedium) { RoundedCornerShape(spacing.radiusMedium) }
    val currentDensity = LocalDensity.current
    val clampedDensity = remember(currentDensity) {
        Density(
            density = currentDensity.density,
            fontScale = currentDensity.fontScale.coerceAtMost(1.05f)
        )
    }

    CompositionLocalProvider(LocalDensity provides clampedDensity) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.space10)
                .clip(cardShape)
                .background(colors.surface)
                .padding(spacing.space12),
            horizontalArrangement = Arrangement.spacedBy(spacing.space8)
        ) {
            MediaTabs.forEach { tab ->
                val icon = when (tab) {
                    EventMediaTab.LIVE_CAMERA -> LucideIcons.Video
                    EventMediaTab.EVENT_IMAGE -> LucideIcons.Image
                    EventMediaTab.EVENT_VIDEO -> LucideIcons.PlayCircle
                }
                EventMediaTabTile(
                    icon = icon,
                    label = if (isEn) tab.titleEn else tab.titleVi,
                    isSelected = selectedTab == tab,
                    onClick = { onSelect(tab) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun EventMediaTabTile(
    icon: ImageVector,
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.appColors
    val spacing = MaterialTheme.spacing
    val tileShape = remember(spacing.radiusSmallMedium) { RoundedCornerShape(spacing.radiusSmallMedium) }

    val targetBg = if (isSelected) {
        colors.accent.copy(alpha = if (colors.isDark) 0.22f else 0.11f)
    } else {
        colors.controlBg
    }
    val targetIconTint = if (isSelected) colors.activeContent else colors.iconDefault
    val targetLabelColor = if (isSelected) colors.activeContent else colors.textTitle

    val bgColor by animateColorAsState(
        targetValue = targetBg,
        animationSpec = tween(durationMillis = 180),
        label = "eventMediaTileBg"
    )
    val iconTint by animateColorAsState(
        targetValue = targetIconTint,
        animationSpec = tween(durationMillis = 180),
        label = "eventMediaTileIconTint"
    )
    val labelColor by animateColorAsState(
        targetValue = targetLabelColor,
        animationSpec = tween(durationMillis = 180),
        label = "eventMediaTileLabelColor"
    )

    Column(
        modifier = modifier
            .heightIn(min = spacing.space56)
            .clip(tileShape)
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

internal fun Context.findActivity(): Activity? {
    var ctx = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

@Composable
private fun EventDetailBodyLayout(
    isVideoOverlayActive: Boolean,
    isVideoFullscreenOpen: Boolean,
    videoProgressProvider: () -> Float,
    bounds: GestureBounds,
    pinnedHeader: @Composable () -> Unit,
    bottomContent: @Composable () -> Unit,
    scrimContent: @Composable () -> Unit,
    mediaContent: @Composable () -> Unit
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val spacing = MaterialTheme.spacing
    val maxContentWidthPx = with(density) { spacing.contentMaxWidth.roundToPx() }
    val space6Px = with(density) { spacing.space6.toPx() }

    var targetLandscapeAngle by remember { mutableStateOf(90f) }
    LaunchedEffect(isVideoFullscreenOpen) {
        if (!isVideoFullscreenOpen) {
            delay(300L)
            targetLandscapeAngle = 90f
        }
    }
    DisposableEffect(context, isVideoFullscreenOpen) {
        if (!isVideoFullscreenOpen) {
            onDispose { }
        } else {
            val listener = object : OrientationEventListener(context) {
                override fun onOrientationChanged(orientation: Int) {
                    if (orientation == ORIENTATION_UNKNOWN) return
                    when (orientation) {
                        in 235..305 -> if (targetLandscapeAngle != 90f) targetLandscapeAngle = 90f
                        in 55..125 -> if (targetLandscapeAngle != -90f) targetLandscapeAngle = -90f
                    }
                }
            }
            if (listener.canDetectOrientation()) {
                listener.enable()
            }
            onDispose {
                listener.disable()
            }
        }
    }

    val animatedLandscapeAngleState = animateFloatAsState(
        targetValue = targetLandscapeAngle,
        animationSpec = tween(durationMillis = 260, easing = StandardEasing),
        label = "heroVideoLandscapeAngle"
    )
    val hideBehindFullscreenVideo by remember(isVideoFullscreenOpen) {
        derivedStateOf { isVideoFullscreenOpen && videoProgressProvider() >= 0.999f }
    }

    Layout(
        content = {
            Box { pinnedHeader() }
            Box { bottomContent() }
            Box { scrimContent() }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        if (!isVideoOverlayActive) {
                            scaleX = 1f
                            scaleY = 1f
                            rotationZ = 0f
                            translationX = 0f
                            translationY = 0f
                        } else {
                            val p = videoProgressProvider().coerceIn(0f, 1f)
                            val slotRect = bounds.inlineMediaSlotRect
                            val rootW = bounds.lastRootWidthPx.toFloat().coerceAtLeast(1f)
                            val rootH = bounds.lastRootHeightPx.toFloat().coerceAtLeast(1f)
                            val fitW = bounds.lastFittedLandWidthPx.toFloat().coerceAtLeast(1f)
                            val fitH = bounds.lastFittedLandHeightPx.toFloat().coerceAtLeast(1f)

                            val startW = slotRect?.width?.takeIf { it > 1f } ?: rootW
                            val startH = slotRect?.height?.takeIf { it > 1f } ?: (startW * 9f / 16f)
                            val startCx = slotRect?.center?.x ?: (rootW * 0.5f)
                            val startCy = slotRect?.center?.y ?: (rootH * 0.5f)

                            val startScaleX = startW / fitW
                            val startScaleY = startH / fitH
                            val startTx = startCx - rootW * 0.5f
                            val startTy = startCy - rootH * 0.5f

                            scaleX = startScaleX + (1f - startScaleX) * p
                            scaleY = startScaleY + (1f - startScaleY) * p
                            rotationZ = animatedLandscapeAngleState.value * p
                            translationX = startTx * (1f - p)
                            translationY = startTy * (1f - p)
                        }
                    }
            ) {
                mediaContent()
            }
        },
        modifier = Modifier.fillMaxSize()
    ) { measurables, constraints ->
        val rootW = constraints.maxWidth.coerceAtLeast(1)
        val rootH = constraints.maxHeight.coerceAtLeast(1)
        val contentW = minOf(rootW, maxContentWidthPx).coerceAtLeast(1)
        val contentLeft = (rootW - contentW) / 2

        val headerPlaceable = measurables[0].measure(
            Constraints(minWidth = contentW, maxWidth = contentW, minHeight = 0, maxHeight = rootH)
        )
        val slotTop = headerPlaceable.height
        val slotW = contentW
        val slotH = (slotW * 9f / 16f).roundToInt().coerceAtLeast(1)

        bounds.inlineMediaSlotRect = Rect(
            left = contentLeft.toFloat(),
            top = slotTop.toFloat(),
            right = (contentLeft + slotW).toFloat(),
            bottom = (slotTop + slotH).toFloat()
        )
        bounds.pinnedTopBottomY = bounds.rootTopY + slotTop + slotH + space6Px
        bounds.lastRootWidthPx = rootW
        bounds.lastRootHeightPx = rootH

        val remainingH = (rootH - slotTop - slotH).coerceAtLeast(0)
        val bottomPlaceable = measurables[1].measure(Constraints.fixed(contentW, remainingH))
        val scrimPlaceable = measurables[2].measure(Constraints.fixed(rootW, rootH))

        val landW = rootH
        val landH = rootW
        val targetAspect = 16f / 9f
        val fittedW: Float
        val fittedH: Float
        if (landW.toFloat() / landH.toFloat() >= targetAspect) {
            fittedH = landH.toFloat()
            fittedW = fittedH * targetAspect
        } else {
            fittedW = landW.toFloat()
            fittedH = fittedW / targetAspect
        }
        val fittedWidthPx = fittedW.roundToInt().coerceAtLeast(1)
        val fittedHeightPx = fittedH.roundToInt().coerceAtLeast(1)
        bounds.lastFittedLandWidthPx = fittedWidthPx
        bounds.lastFittedLandHeightPx = fittedHeightPx

        val mediaPlaceable = if (isVideoOverlayActive) {
            measurables[3].measure(Constraints.fixed(fittedWidthPx, fittedHeightPx))
        } else {
            measurables[3].measure(Constraints.fixed(slotW, slotH))
        }

        layout(rootW, rootH) {
            if (!hideBehindFullscreenVideo) {
                headerPlaceable.place(contentLeft, 0)
                bottomPlaceable.place(contentLeft, slotTop + slotH)
            }
            if (isVideoOverlayActive) {
                scrimPlaceable.place(0, 0)
                mediaPlaceable.place((rootW - fittedWidthPx) / 2, (rootH - fittedHeightPx) / 2)
            } else {
                mediaPlaceable.place(contentLeft, slotTop)
            }
        }
    }
}

